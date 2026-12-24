package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-Knowledge Encrypted Bookmark Sync Envelope.
 * Only opaque authenticated ciphertext, KDF parameters, random salt/IV, and a SHA-256
 * integrity digest ever leave the device. Neither Firestore nor any server ever sees
 * plaintext URLs, page titles, folders, or the user's sync passphrase.
 */
data class ZeroKnowledgeEncryptedEnvelope(
    val vaultVersion: Int = 1,
    val kdfAlgorithm: String = "PBKDF2WithHmacSHA256",
    val kdfIterations: Int = DEFAULT_KDF_ITERATIONS,
    val saltHex: String,
    val ivHex: String,
    val ciphertextHex: String,
    val payloadSha256: String,
    val bookmarkCountCipherMeta: Int,
    val deviceLabel: String = "Android Device"
) {
    companion object {
        const val DEFAULT_KDF_ITERATIONS: Int = 100_000
    }
}

data class ServerBlindnessAuditReport(
    val isServerBlind: Boolean,
    val ciphertextPreview: String,
    val checkedPlaintextTokens: Int,
    val leakedTokensFound: Int,
    val integrityHash: String,
    val summary: String
)

data class ZeroKnowledgeSyncUiStatus(
    val lastSyncedAtMs: Long? = null,
    val lastOperationSummary: String = "Ready — bookmarks stay encrypted end-to-end on this device.",
    val lastEnvelope: ZeroKnowledgeEncryptedEnvelope? = null,
    val serverBlindnessReport: ServerBlindnessAuditReport? = null,
    val lastMergedBookmarkCount: Int = 0,
    val isSyncing: Boolean = false
)

/**
 * Client-side Zero-Knowledge Bookmark Sync Engine:
 * - Derives a 256-bit AES key purely on-device via PBKDF2-HMAC-SHA256 (100,000 rounds + 128-bit random salt).
 * - Encrypts sanitized bookmark JSON using AES-256-GCM (96-bit random IV, 128-bit authentication tag)
 *   bound with Additional Authenticated Data (AAD) scoped to the vault version & user scope.
 * - Supports both Cloud Firestore encrypted vault sync AND offline copy/paste encrypted bundles.
 */
object PivaZeroKnowledgeBookmarkSyncEngine {

    private const val OFFLINE_BUNDLE_PREFIX = "PIVA-ZK-SYNC-V1:"
    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val AES_GCM_TRANSFORM = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256

    private val secureRandom = SecureRandom()

    private val _syncStatus = MutableStateFlow(ZeroKnowledgeSyncUiStatus())
    val syncStatus: StateFlow<ZeroKnowledgeSyncUiStatus> = _syncStatus.asStateFlow()

    // 128 distinct, easy-to-read English recovery words (84 bits of entropy across 12 words)
    private val recoveryWordlist: List<String> = listOf(
        "amber", "anchor", "apple", "arctic", "arrow", "aspen", "atlas", "aurora",
        "bamboo", "beacon", "birch", "blossom", "breeze", "bridge", "brook", "canyon",
        "cedar", "cipher", "citadel", "cloud", "clover", "cobalt", "comet", "compass",
        "copper", "coral", "crane", "crest", "crystal", "cypress", "dawn", "delta",
        "desert", "diamond", "dolphin", "dune", "echo", "elm", "ember", "emerald",
        "falcon", "fern", "fjord", "flint", "forest", "fossil", "frost", "galaxy",
        "garden", "garnet", "glacier", "granite", "grove", "harbor", "hazel", "horizon",
        "indigo", "iris", "island", "ivory", "jade", "jasmine", "juniper", "kestrel",
        "lagoon", "lantern", "larch", "laurel", "lichen", "linden", "lotus", "lunar",
        "maple", "marble", "meadow", "mercury", "meteor", "mist", "monarch", "moss",
        "nebula", "nectar", "nimbus", "north", "oak", "obsidian", "ocean", "olive",
        "onyx", "opal", "orbit", "orchid", "osprey", "otter", "palm", "pebble",
        "pelican", "pepper", "phoenix", "pine", "planet", "plume", "polar", "prairie",
        "prism", "quartz", "quiver", "rain", "raven", "reef", "ridge", "river",
        "robin", "saffron", "sage", "sapphire", "sequoia", "shadow", "shell", "silver",
        "sky", "slate", "solar", "sparrow", "spruce", "star", "stone", "summit"
    )

    fun generateSyncPassphrase12Words(): String {
        return (1..12).joinToString(" ") {
            recoveryWordlist[secureRandom.nextInt(recoveryWordlist.size)]
        }
    }

    fun normalizePassphrase(rawPassphrase: String): String =
        rawPassphrase.trim().lowercase().replace(Regex("\\s+"), " ")

    fun validatePassphraseStrength(rawPassphrase: String): Pair<Boolean, String> {
        val normalized = normalizePassphrase(rawPassphrase)
        return when {
            normalized.length < 12 -> false to "Use at least 12 characters or generate a 12-word recovery phrase."
            normalized.split(" ").size >= 6 || normalized.length >= 16 ->
                true to "Strong zero-knowledge key entropy (${normalized.length} chars)."
            else -> true to "Valid passphrase (${normalized.length} chars). A 12-word phrase is recommended."
        }
    }

    fun encryptBookmarksForZeroKnowledgeSync(
        bookmarks: List<SecureLocalBookmark>,
        passphrase: String,
        userScope: String = "local",
        deviceLabel: String = "Piva Android",
        kdfIterations: Int = ZeroKnowledgeEncryptedEnvelope.DEFAULT_KDF_ITERATIONS
    ): Result<ZeroKnowledgeEncryptedEnvelope> {
        return runCatching {
            val normalizedPass = normalizePassphrase(passphrase)
            require(normalizedPass.length >= 8) {
                "Sync passphrase must be at least 8 characters."
            }
            val safeIterations = kdfIterations.coerceAtLeast(10_000)
            val plaintextJson = PivaSecureLocalBookmarksEngine.exportSanitizedJson(bookmarks)
            val plaintextBytes = plaintextJson.toByteArray(Charsets.UTF_8)

            val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
            val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }

            val key = deriveAes256Key(normalizedPass, salt, safeIterations)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(buildAadBytes(vaultVersion = 1, userScope = userScope))

            val ciphertext = cipher.doFinal(plaintextBytes)
            val ciphertextHex = toHex(ciphertext)
            val saltHex = toHex(salt)
            val ivHex = toHex(iv)
            val payloadSha256 = sha256Hex("$saltHex:$ivHex:$ciphertextHex")

            ZeroKnowledgeEncryptedEnvelope(
                vaultVersion = 1,
                kdfAlgorithm = KDF_ALGORITHM,
                kdfIterations = safeIterations,
                saltHex = saltHex,
                ivHex = ivHex,
                ciphertextHex = ciphertextHex,
                payloadSha256 = payloadSha256,
                bookmarkCountCipherMeta = bookmarks.size,
                deviceLabel = deviceLabel.take(120).ifBlank { "Piva Android" }
            )
        }
    }

    fun decryptZeroKnowledgeEnvelope(
        envelope: ZeroKnowledgeEncryptedEnvelope,
        passphrase: String,
        userScope: String = "local"
    ): Result<List<SecureLocalBookmark>> {
        return runCatching {
            val normalizedPass = normalizePassphrase(passphrase)
            require(normalizedPass.isNotBlank()) { "Enter your 12-word sync passphrase to decrypt." }
            require(envelope.kdfAlgorithm == KDF_ALGORITHM) {
                "Unsupported KDF algorithm: ${envelope.kdfAlgorithm}"
            }
            val expectedHash = sha256Hex("${envelope.saltHex}:${envelope.ivHex}:${envelope.ciphertextHex}")
            require(expectedHash.equals(envelope.payloadSha256, ignoreCase = true)) {
                "Encrypted vault integrity check failed (ciphertext modified in transit)."
            }

            val salt = fromHex(envelope.saltHex)
            val iv = fromHex(envelope.ivHex)
            val ciphertext = fromHex(envelope.ciphertextHex)

            val key = deriveAes256Key(normalizedPass, salt, envelope.kdfIterations)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(buildAadBytes(envelope.vaultVersion, userScope))

            val decryptedBytes = cipher.doFinal(ciphertext)
            val decryptedJson = String(decryptedBytes, Charsets.UTF_8)
            PivaSecureLocalBookmarksEngine.parseDecryptedJson(decryptedJson)
        }
    }

    /**
     * Audits the serialized encrypted envelope to verify zero-knowledge server blindness:
     * neither plaintext URLs, domains, titles, nor passphrase words appear in the cloud payload.
     */
    fun verifyServerBlindness(
        envelope: ZeroKnowledgeEncryptedEnvelope,
        bookmarks: List<SecureLocalBookmark>,
        passphrase: String
    ): ServerBlindnessAuditReport {
        val cloudWireText = listOf(
            envelope.kdfAlgorithm,
            envelope.saltHex,
            envelope.ivHex,
            envelope.ciphertextHex,
            envelope.payloadSha256,
            envelope.deviceLabel
        ).joinToString(" ").lowercase()

        val sensitiveTokens = mutableSetOf<String>()
        bookmarks.forEach { bm ->
            if (bm.cleanUrl.length >= 6) sensitiveTokens.add(bm.cleanUrl.lowercase())
            if (bm.domain.length >= 4) sensitiveTokens.add(bm.domain.lowercase())
            if (bm.title.length >= 5) sensitiveTokens.add(bm.title.lowercase())
        }
        normalizePassphrase(passphrase)
            .split(" ")
            .filter { it.length >= 4 }
            .forEach { sensitiveTokens.add(it) }

        val leaks = sensitiveTokens.count { token -> cloudWireText.contains(token) }
        val isBlind = leaks == 0 && envelope.ciphertextHex.matches(Regex("^[0-9a-fA-F]+$"))
        val preview = envelope.ciphertextHex.take(48) + if (envelope.ciphertextHex.length > 48) "…" else ""

        return ServerBlindnessAuditReport(
            isServerBlind = isBlind,
            ciphertextPreview = preview,
            checkedPlaintextTokens = sensitiveTokens.size,
            leakedTokensFound = leaks,
            integrityHash = envelope.payloadSha256,
            summary = if (isBlind) {
                "Verified Zero-Knowledge: 0 of ${sensitiveTokens.size} plaintext tokens appear in cloud ciphertext (AES-256-GCM + PBKDF2-SHA256 ${envelope.kdfIterations}x)."
            } else {
                "Warning: $leaks plaintext tokens detected in payload."
            }
        )
    }

    /**
     * Exports an encrypted zero-knowledge bundle that can be copied or transferred offline
     * between devices without requiring any server or cloud account.
     */
    fun exportOfflineEncryptedSyncBundle(envelope: ZeroKnowledgeEncryptedEnvelope): String {
        val safeDevice = envelope.deviceLabel.replace("\"", "").replace("\\", "")
        val json = """{"v":${envelope.vaultVersion},"kdf":"${envelope.kdfAlgorithm}","iter":${envelope.kdfIterations},"salt":"${envelope.saltHex}","iv":"${envelope.ivHex}","ct":"${envelope.ciphertextHex}","sha256":"${envelope.payloadSha256}","dev":"$safeDevice"}"""
        return "$OFFLINE_BUNDLE_PREFIX$json"
    }

    fun importOfflineEncryptedSyncBundle(bundleText: String): Result<ZeroKnowledgeEncryptedEnvelope> {
        return runCatching {
            val trimmed = bundleText.trim()
            require(trimmed.startsWith(OFFLINE_BUNDLE_PREFIX)) {
                "Invalid sync bundle format (must start with $OFFLINE_BUNDLE_PREFIX)."
            }
            val json = trimmed.removePrefix(OFFLINE_BUNDLE_PREFIX).trim()
            fun strField(key: String): String =
                Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"").find(json)?.groupValues?.get(1) ?: ""
            fun intField(key: String, default: Int): Int =
                Regex("\"$key\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toIntOrNull() ?: default

            val saltHex = strField("salt")
            val ivHex = strField("iv")
            val ctHex = strField("ct")
            val sha256 = strField("sha256")
            require(saltHex.isNotBlank() && ivHex.isNotBlank() && ctHex.isNotBlank() && sha256.length == 64) {
                "Encrypted sync bundle is incomplete or corrupted."
            }
            ZeroKnowledgeEncryptedEnvelope(
                vaultVersion = intField("v", 1),
                kdfAlgorithm = strField("kdf").ifBlank { KDF_ALGORITHM },
                kdfIterations = intField("iter", ZeroKnowledgeEncryptedEnvelope.DEFAULT_KDF_ITERATIONS),
                saltHex = saltHex,
                ivHex = ivHex,
                ciphertextHex = ctHex,
                payloadSha256 = sha256,
                bookmarkCountCipherMeta = 0,
                deviceLabel = strField("dev").ifBlank { "Synced Device" }
            )
        }
    }

    fun updateSyncStatus(transform: (ZeroKnowledgeSyncUiStatus) -> ZeroKnowledgeSyncUiStatus) {
        _syncStatus.value = transform(_syncStatus.value)
    }

    private fun deriveAes256Key(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
        val rawBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(rawBytes, "AES")
    }

    private fun buildAadBytes(vaultVersion: Int, userScope: String): ByteArray {
        val normalizedScope = userScope.trim().ifBlank { "local" }
        return "piva-zk-bookmarks-v$vaultVersion:$normalizedScope".toByteArray(Charsets.UTF_8)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return toHex(digest)
    }

    private fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(hex: String): ByteArray {
        require(hex.length % 2 == 0 && hex.matches(Regex("^[0-9a-fA-F]+$"))) {
            "Malformed hex ciphertext payload."
        }
        val len = hex.length / 2
        return ByteArray(len) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }
}
