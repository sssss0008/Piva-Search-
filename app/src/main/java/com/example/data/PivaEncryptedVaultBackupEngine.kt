package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class LocalVaultBackupSummary(
    val bookmarksCount: Int,
    val notesCount: Int,
    val domainRulesCount: Int,
    val clickAffinitiesCount: Int,
    val siteShieldOverridesCount: Int,
    val exportedAtMs: Long = System.currentTimeMillis()
)

data class LocalVaultRestoreResult(
    val restoredBookmarks: Int,
    val restoredNotes: Int,
    val restoredDomainRules: Int,
    val restoredAffinities: Int,
    val restoredSiteOverrides: Int
)

/**
 * Local-First One-Tap AES-256-GCM Encrypted Vault Backup & Restore Engine.
 * Packages bookmarks, highlighted notes, boosted/blocked domain rules, personalized click affinities,
 * and per-site shield overrides into a portable `.pivavault` file encrypted with PBKDF2-HMAC-SHA256 + AES-256-GCM.
 */
object PivaEncryptedVaultBackupEngine {

    private const val FORMAT_VERSION = "PIVA-LOCAL-VAULT-V1"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    fun inspectCurrentVaultSummary(context: Context): LocalVaultBackupSummary {
        val eco = PivaBrowserEcosystemStore.state.value
        val personal = PivaPersonalizedRankingEngine.state.value
        val domainRules = runCatching {
            PivaCompetitorFeaturesEngine.loadDomainRules(context)
        }.getOrDefault(emptyList())
        return LocalVaultBackupSummary(
            bookmarksCount = eco.bookmarks.size,
            notesCount = personal.highlightNotes.size,
            domainRulesCount = domainRules.size,
            clickAffinitiesCount = personal.domainAffinities.size,
            siteShieldOverridesCount = personal.perSiteShieldOverrides.size
        )
    }

    fun exportEncryptedBackupJson(
        context: Context,
        passphrase: String
    ): Result<Pair<String, LocalVaultBackupSummary>> = runCatching {
        val cleanPass = passphrase.trim()
        require(cleanPass.length >= 6) { "Passphrase must be at least 6 characters." }

        val eco = PivaBrowserEcosystemStore.state.value
        val personal = PivaPersonalizedRankingEngine.state.value
        val domainRules = runCatching {
            PivaCompetitorFeaturesEngine.loadDomainRules(context)
        }.getOrDefault(emptyList())

        val payload = JSONObject().apply {
            put("format", FORMAT_VERSION)
            put("exportedAtMs", System.currentTimeMillis())
            put("bookmarks", JSONArray().apply {
                eco.bookmarks.forEach { bm ->
                    put(JSONObject().apply {
                        put("title", bm.title)
                        put("url", bm.url)
                        put("folder", bm.folder)
                    })
                }
            })
            put("highlightNotes", JSONArray().apply {
                personal.highlightNotes.forEach { n ->
                    put(JSONObject().apply {
                        put("id", n.id)
                        put("url", n.url)
                        put("title", n.title)
                        put("domain", n.domain)
                        put("quoteExcerpt", n.quoteExcerpt)
                        put("noteText", n.noteText)
                        put("accentColorHex", n.accentColorHex)
                        put("createdAtMs", n.createdAtMs)
                    })
                }
            })
            put("domainRules", JSONArray().apply {
                domainRules.forEach { r ->
                    put(JSONObject().apply {
                        put("domain", r.domain)
                        put("action", r.action.name)
                    })
                }
            })
            put("domainAffinities", JSONArray().apply {
                personal.domainAffinities.values.forEach { a ->
                    put(JSONObject().apply {
                        put("domain", a.domain)
                        put("clickCount", a.clickCount)
                        put("lastClickedAtMs", a.lastClickedAtMs)
                        put("recentTopics", JSONArray(a.recentTopics))
                    })
                }
            })
            put("siteShieldOverrides", JSONArray().apply {
                personal.perSiteShieldOverrides.values.forEach { o ->
                    put(JSONObject().apply {
                        put("domain", o.domain)
                        put("shieldEnabled", o.shieldEnabled)
                        put("cookieBannerAutoReject", o.cookieBannerAutoReject)
                    })
                }
            })
        }

        val encryptedBundle = encryptPlaintext(payload.toString(), cleanPass)
        val summary = LocalVaultBackupSummary(
            bookmarksCount = eco.bookmarks.size,
            notesCount = personal.highlightNotes.size,
            domainRulesCount = domainRules.size,
            clickAffinitiesCount = personal.domainAffinities.size,
            siteShieldOverridesCount = personal.perSiteShieldOverrides.size
        )
        encryptedBundle to summary
    }

    fun restoreEncryptedBackupJson(
        context: Context,
        encryptedBundle: String,
        passphrase: String
    ): Result<LocalVaultRestoreResult> = runCatching {
        val cleanPass = passphrase.trim()
        require(cleanPass.length >= 6) { "Enter your backup passphrase (6+ characters)." }

        val decryptedJsonStr = decryptCipherBundle(encryptedBundle, cleanPass)
        val root = JSONObject(decryptedJsonStr)
        require(root.optString("format") == FORMAT_VERSION) { "Unrecognized backup format." }

        // 1. Restore bookmarks into PivaBrowserEcosystemStore
        val bmArr = root.optJSONArray("bookmarks") ?: JSONArray()
        var restoredBm = 0
        for (i in 0 until bmArr.length()) {
            val obj = bmArr.optJSONObject(i) ?: continue
            val url = obj.optString("url").trim()
            val title = obj.optString("title").trim()
            if (url.isNotBlank()) {
                PivaBrowserEcosystemStore.saveOfflineBookmark(
                    title = title.ifBlank { url },
                    url = url,
                    folder = obj.optString("folder").ifBlank { "Restored" }
                )
                restoredBm++
            }
        }

        // 2. Restore highlighted notes
        val notesArr = root.optJSONArray("highlightNotes") ?: JSONArray()
        val parsedNotes = mutableListOf<PageHighlightNote>()
        for (i in 0 until notesArr.length()) {
            val obj = notesArr.optJSONObject(i) ?: continue
            val url = obj.optString("url").trim()
            if (url.isBlank()) continue
            parsedNotes += PageHighlightNote(
                id = obj.optString("id").ifBlank { "restored_note_$i" },
                url = url,
                title = obj.optString("title"),
                domain = obj.optString("domain"),
                quoteExcerpt = obj.optString("quoteExcerpt"),
                noteText = obj.optString("noteText"),
                accentColorHex = obj.optLong("accentColorHex", 0xFFF59E0BL),
                createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
            )
        }

        // 3. Restore click affinities
        val affArr = root.optJSONArray("domainAffinities") ?: JSONArray()
        val parsedAffinities = mutableMapOf<String, DomainClickAffinity>()
        for (i in 0 until affArr.length()) {
            val obj = affArr.optJSONObject(i) ?: continue
            val domain = obj.optString("domain").trim()
            if (domain.isBlank()) continue
            val topicsArr = obj.optJSONArray("recentTopics")
            val topics = buildList {
                if (topicsArr != null) {
                    for (j in 0 until topicsArr.length()) {
                        val t = topicsArr.optString(j)
                        if (t.isNotBlank()) add(t)
                    }
                }
            }
            parsedAffinities[domain] = DomainClickAffinity(
                domain = domain,
                clickCount = obj.optInt("clickCount", 1),
                lastClickedAtMs = obj.optLong("lastClickedAtMs", System.currentTimeMillis()),
                recentTopics = topics
            )
        }

        // 4. Restore per-site shield overrides
        val shieldArr = root.optJSONArray("siteShieldOverrides") ?: JSONArray()
        val parsedOverrides = mutableMapOf<String, PerSiteShieldOverride>()
        for (i in 0 until shieldArr.length()) {
            val obj = shieldArr.optJSONObject(i) ?: continue
            val domain = obj.optString("domain").trim()
            if (domain.isBlank()) continue
            parsedOverrides[domain] = PerSiteShieldOverride(
                domain = domain,
                shieldEnabled = obj.optBoolean("shieldEnabled", true),
                cookieBannerAutoReject = obj.optBoolean("cookieBannerAutoReject", true)
            )
        }

        PivaPersonalizedRankingEngine.mergeRestoredBackupState(
            notes = parsedNotes,
            affinities = parsedAffinities,
            siteOverrides = parsedOverrides
        )

        // 5. Restore boosted/blocked domain rules
        val rulesArr = root.optJSONArray("domainRules") ?: JSONArray()
        val existingRules = runCatching { PivaCompetitorFeaturesEngine.loadDomainRules(context) }
            .getOrDefault(emptyList())
            .associateBy { it.domain.lowercase() }
            .toMutableMap()
        var restoredRules = 0
        for (i in 0 until rulesArr.length()) {
            val obj = rulesArr.optJSONObject(i) ?: continue
            val dom = obj.optString("domain").trim().lowercase()
            val actName = obj.optString("action").trim()
            val action = runCatching { DomainRuleAction.valueOf(actName) }.getOrNull() ?: continue
            if (dom.isNotBlank()) {
                existingRules[dom] = DomainRankingRule(domain = dom, action = action)
                restoredRules++
            }
        }
        if (restoredRules > 0) {
            runCatching {
                PivaCompetitorFeaturesEngine.saveDomainRules(context, existingRules.values.toList())
            }
        }

        LocalVaultRestoreResult(
            restoredBookmarks = restoredBm,
            restoredNotes = parsedNotes.size,
            restoredDomainRules = restoredRules,
            restoredAffinities = parsedAffinities.size,
            restoredSiteOverrides = parsedOverrides.size
        )
    }

    internal fun encryptPlaintext(plaintext: String, passphrase: String): String {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val b64 = Base64.getEncoder()
        val saltB64 = b64.encodeToString(salt)
        val ivB64 = b64.encodeToString(iv)
        val ctB64 = b64.encodeToString(ciphertext)
        return """
            {
              "v": "$FORMAT_VERSION",
              "alg": "AES-256-GCM",
              "iter": $PBKDF2_ITERATIONS,
              "salt": "$saltB64",
              "iv": "$ivB64",
              "ct": "$ctB64"
            }
        """.trimIndent()
    }

    internal fun decryptCipherBundle(bundleText: String, passphrase: String): String {
        val trimmed = bundleText.trim()
        fun extractField(name: String): String =
            Regex(""""$name"\s*:\s*"([^"]+)"""").find(trimmed)?.groupValues?.getOrNull(1).orEmpty()

        val version = extractField("v")
        require(version == FORMAT_VERSION) { "Invalid Piva Vault backup file." }
        val b64 = Base64.getDecoder()
        val salt = b64.decode(extractField("salt"))
        val iv = b64.decode(extractField("iv"))
        val ct = b64.decode(extractField("ct"))
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(ct)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
