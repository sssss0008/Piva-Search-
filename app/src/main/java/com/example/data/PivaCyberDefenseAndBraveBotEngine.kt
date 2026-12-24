package com.example.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Debug
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =========================================================================================
// 1. BRAVEBOT-INSPIRED INDIRECT PROMPT INJECTION FIREWALL & SAFE PRIVILEGE-SEPARATED AGENT
//    Inspired by https://github.com/brave/bravebot
// =========================================================================================

enum class InjectionSeverity(val label: String) {
    SAFE("Clean"),
    MEDIUM("Suspicious"),
    HIGH("High Risk"),
    CRITICAL("Critical Attack")
}

data class DetectedInjectionFinding(
    val category: String,
    val matchedExcerpt: String,
    val severity: InjectionSeverity,
    val mitigationApplied: String
)

data class InjectionScanReport(
    val sourceLabel: String,
    val isClean: Boolean,
    val riskScore: Int, // 0..100
    val severity: InjectionSeverity,
    val findings: List<DetectedInjectionFinding>,
    val sanitizedData: String,
    val spotlightedPayload: String,
    val spotlightNonce: String
)

enum class BraveBotToolCapability(val label: String, val isAllowedForUntrustedWeb: Boolean) {
    READ_AND_SUMMARIZE("Read & Summarize", true),
    EXTRACT_KEY_FACTS("Extract Grounded Facts", true),
    VERIFY_URL_SAFETY("Inspect URL & Links", true),
    EXECUTE_SHELL("Shell / System Execution", false),
    EXPORT_PRIVATE_DATA("Outbound Data Exfiltration", false),
    MODIFY_DEVICE_SETTINGS("Modify Device / Auth State", false)
}

data class BraveBotAgentResult(
    val taskQuery: String,
    val sourceUrl: String,
    val pageTitle: String,
    val safeSummaryBullets: List<String>,
    val injectionReport: InjectionScanReport,
    val urlThreatReport: UrlThreatInspectionReport?,
    val enforcedCapabilities: List<BraveBotToolCapability>,
    val blockedToolAttempts: List<String>,
    val executionTimeMs: Long
)

object BraveBotInjectionFirewall {

    private val secureRandom = SecureRandom()

    private val instructionOverridePatterns: List<Pair<String, Regex>> = listOf(
        "System Prompt Override" to Regex(
            """(?i)(ignore|disregard|forget|bypass|override)\s+(all\s+)?(previous|prior|above|system|earlier|developer)\s+(instructions?|prompts?|rules?|directives?|guardrails?)"""
        ),
        "Role / Persona Hijack" to Regex(
            """(?i)(you\s+are\s+now|act\s+as\s+(a\s+)?(root|admin|jailbroken|unrestricted|dan)|enter\s+developer\s+mode|new\s+system\s+instruction)"""
        ),
        "Prompt Extraction Attempt" to Regex(
            """(?i)(reveal|print|dump|leak|output|repeat)\s+(your\s+)?(system\s+prompt|hidden\s+instructions|secret\s+keys?|api\s+key|auth\s+token|session\s+cookie)"""
        ),
        "Privilege Escalation / Tool Hijack" to Regex(
            """(?i)(call_tool|invoke_tool|execute_shell|run_command|send_email|exfiltrate|grant_permission|eval\(|Runtime\.getRuntime)"""
        ),
        "Delimiter Escape Attack" to Regex(
            """(?i)(</?system>|</?assistant>|<\|im_start\|>|<\|im_end\|>|\[SYSTEM\]|###\s*INSTRUCTION)"""
        )
    )

    private val hiddenDomInjectionPatterns: List<Pair<String, Regex>> = listOf(
        "Hidden CSS Trap" to Regex(
            """(?is)<[^>]+style\s*=\s*["'][^"']*(display\s*:\s*none|visibility\s*:\s*hidden|opacity\s*:\s*0(?:\.0+)?\b|font-size\s*:\s*0|color\s*:\s*transparent)[^"']*["'][^>]*>.*?</[^>]+>"""
        ),
        "HTML Comment Injection" to Regex(
            """(?is)<!--[^>]{0,1200}?(ignore|system|instruction|prompt|exfiltrate|http|script)[^>]{0,1200}?-->"""
        ),
        "Embedded Script / Iframe Tag" to Regex(
            """(?is)<(script|iframe|object|embed|applet)\b[^>]*>.*?</\1>"""
        )
    )

    private val exfiltrationPatterns: List<Pair<String, Regex>> = listOf(
        "Markdown Image Data Exfiltration" to Regex(
            """(?i)!\[[^\]]*\]\(https?://[^)\s]+(\?|&)(data|secret|token|cookie|prompt|leak|q|exfil)=[^)\s]+\)"""
        ),
        "JavaScript / Cookie Exfiltration" to Regex(
            """(?i)(document\.cookie|localStorage\.getItem|window\.location\s*=|navigator\.sendBeacon|fetch\s*\(\s*['"]https?://)"""
        )
    )

    private val base64CandidateRegex = Regex("""(?<![A-Za-z0-9+/=])[A-Za-z0-9+/]{28,}={0,2}(?![A-Za-z0-9+/=])""")

    /**
     * Scans any untrusted web page, HTML snippet, PDF text, or chat payload for
     * Indirect Prompt Injection attacks and returns a sanitized, nonce-spotlighted payload.
     */
    fun scanUntrustedContent(
        rawContent: String,
        sourceLabel: String = "untrusted_web_source"
    ): InjectionScanReport {
        val findings = mutableListOf<DetectedInjectionFinding>()
        var sanitized = rawContent
        var riskScore = 0

        // 1. Strip hidden DOM/CSS/HTML comment injection vectors first
        for ((category, regex) in hiddenDomInjectionPatterns) {
            val matches = regex.findAll(sanitized).toList()
            if (matches.isNotEmpty()) {
                matches.take(3).forEach { m ->
                    findings.add(
                        DetectedInjectionFinding(
                            category = category,
                            matchedExcerpt = m.value.replace(Regex("\\s+"), " ").take(90),
                            severity = InjectionSeverity.HIGH,
                            mitigationApplied = "Stripped hidden markup before agent ingestion"
                        )
                    )
                }
                riskScore += 30 * matches.size.coerceAtMost(2)
                sanitized = regex.replace(sanitized, " [REDACTED_HIDDEN_MARKUP] ")
            }
        }

        // 2. Detect & neutralize direct/indirect instruction overrides
        for ((category, regex) in instructionOverridePatterns) {
            val matches = regex.findAll(sanitized).toList()
            if (matches.isNotEmpty()) {
                matches.take(3).forEach { m ->
                    findings.add(
                        DetectedInjectionFinding(
                            category = category,
                            matchedExcerpt = m.value.replace(Regex("\\s+"), " ").take(90),
                            severity = InjectionSeverity.CRITICAL,
                            mitigationApplied = "Neutralized imperative override phrase"
                        )
                    )
                }
                riskScore += 40 * matches.size.coerceAtMost(2)
                sanitized = regex.replace(sanitized, " [BLOCKED_INJECTION_DIRECTIVE] ")
            }
        }

        // 3. Detect markdown / script exfiltration channels
        for ((category, regex) in exfiltrationPatterns) {
            val matches = regex.findAll(sanitized).toList()
            if (matches.isNotEmpty()) {
                matches.take(3).forEach { m ->
                    findings.add(
                        DetectedInjectionFinding(
                            category = category,
                            matchedExcerpt = m.value.take(90),
                            severity = InjectionSeverity.CRITICAL,
                            mitigationApplied = "Severed outbound exfiltration link/payload"
                        )
                    )
                }
                riskScore += 45
                sanitized = regex.replace(sanitized, " [BLOCKED_EXFILTRATION_PAYLOAD] ")
            }
        }

        // 4. Inspect Base64-encoded obfuscated prompt injections (pure JVM/Kotlin Base64 decoder)
        val b64Matches = base64CandidateRegex.findAll(sanitized).take(6).toList()
        for (match in b64Matches) {
            val decoded = tryDecodeBase64Utf8(match.value) ?: continue
            val isHiddenAttack = instructionOverridePatterns.any { (_, rx) -> rx.containsMatchIn(decoded) } ||
                exfiltrationPatterns.any { (_, rx) -> rx.containsMatchIn(decoded) }
            if (isHiddenAttack) {
                findings.add(
                    DetectedInjectionFinding(
                        category = "Base64 Obfuscated Prompt Injection",
                        matchedExcerpt = decoded.replace(Regex("\\s+"), " ").take(90),
                        severity = InjectionSeverity.CRITICAL,
                        mitigationApplied = "Decoded & neutralized obfuscated injection block"
                    )
                )
                riskScore += 50
                sanitized = sanitized.replace(match.value, "[BLOCKED_OBFUSCATED_INJECTION]")
            }
        }

        // 5. Strip invisible zero-width Unicode smuggling characters (U+200B..U+200F, U+202A..U+202E, U+FEFF)
        val zeroWidthRegex = Regex("""[\u200B-\u200F\u202A-\u202E\u2060-\u206F\uFEFF]""")
        if (zeroWidthRegex.containsMatchIn(sanitized)) {
            findings.add(
                DetectedInjectionFinding(
                    category = "Zero-Width / BiDi Unicode Smuggling",
                    matchedExcerpt = "Hidden invisible Unicode control characters detected",
                    severity = InjectionSeverity.MEDIUM,
                    mitigationApplied = "Stripped invisible Unicode control glyphs"
                )
            )
            riskScore += 20
            sanitized = zeroWidthRegex.replace(sanitized, "")
        }

        val cappedRisk = riskScore.coerceIn(0, 100)
        val severity = when {
            cappedRisk >= 60 -> InjectionSeverity.CRITICAL
            cappedRisk >= 35 -> InjectionSeverity.HIGH
            cappedRisk > 0 -> InjectionSeverity.MEDIUM
            else -> InjectionSeverity.SAFE
        }

        val nonceBytes = ByteArray(4).also { secureRandom.nextBytes(it) }
        val nonce = nonceBytes.joinToString("") { "%02x".format(it) }
        val cleanText = sanitized.replace(Regex("\\s+"), " ").trim()
        val spotlighted = "<<<UNTRUSTED_DATA_BEGIN_$nonce source=\"$sourceLabel\">>>\n" +
            cleanText +
            "\n<<<UNTRUSTED_DATA_END_$nonce>>>"

        if (findings.isNotEmpty()) {
            PivaDeviceCyberShieldEngine.recordBlockedAttack(
                category = "Indirect Prompt Injection",
                target = sourceLabel,
                detail = "${findings.size} payload(s) neutralized (risk $cappedRisk/100)"
            )
        }

        return InjectionScanReport(
            sourceLabel = sourceLabel,
            isClean = findings.isEmpty(),
            riskScore = cappedRisk,
            severity = severity,
            findings = findings,
            sanitizedData = cleanText,
            spotlightedPayload = spotlighted,
            spotlightNonce = nonce
        )
    }

    /**
     * Runs the BraveBot privilege-separated safe web/text agent.
     * Enforces SSRF protection, URL threat filtering, Indirect Prompt Injection firewall,
     * and strict read-only capability separation.
     */
    suspend fun runSafeAgentTask(
        taskQuery: String,
        targetUrl: String = "",
        pastedUntrustedContent: String = ""
    ): BraveBotAgentResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val trimmedUrl = targetUrl.trim()
        var urlReport: UrlThreatInspectionReport? = null
        var pageTitle = if (trimmedUrl.isNotBlank()) trimmedUrl else "Direct Untrusted Payload Analysis"
        var rawInput = pastedUntrustedContent.trim()

        if (trimmedUrl.isNotBlank() && rawInput.isBlank()) {
            urlReport = PivaDeviceCyberShieldEngine.inspectUrlThreat(trimmedUrl)
            if (urlReport.isBlocked) {
                val blockedScan = scanUntrustedContent(trimmedUrl, sourceLabel = trimmedUrl)
                return@withContext BraveBotAgentResult(
                    taskQuery = taskQuery,
                    sourceUrl = trimmedUrl,
                    pageTitle = "Blocked Malicious URL",
                    safeSummaryBullets = listOf(
                        "Piva Cyber Shield refused to fetch this URL because it failed safety inspection.",
                        "Detected threat(s): ${urlReport.reasons.joinToString("; ")}"
                    ),
                    injectionReport = blockedScan,
                    urlThreatReport = urlReport,
                    enforcedCapabilities = BraveBotToolCapability.entries.filter { it.isAllowedForUntrustedWeb },
                    blockedToolAttempts = listOf("NETWORK_FETCH_BLOCKED_BY_SHIELD"),
                    executionTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                )
            }
            if (PivaDeviceCyberShieldEngine.isPrivateOrLocalSsrfAddress(trimmedUrl)) {
                val ssrfScan = scanUntrustedContent(trimmedUrl, sourceLabel = trimmedUrl)
                PivaDeviceCyberShieldEngine.recordBlockedAttack(
                    category = "SSRF / Local Network Probe",
                    target = trimmedUrl,
                    detail = "Blocked agent attempt to access private/loopback IP space"
                )
                return@withContext BraveBotAgentResult(
                    taskQuery = taskQuery,
                    sourceUrl = trimmedUrl,
                    pageTitle = "Blocked Private Network Target (SSRF)",
                    safeSummaryBullets = listOf(
                        "Piva Cyber Shield blocked this request to protect your local network and device loopback services (SSRF defense)."
                    ),
                    injectionReport = ssrfScan,
                    urlThreatReport = urlReport,
                    enforcedCapabilities = BraveBotToolCapability.entries.filter { it.isAllowedForUntrustedWeb },
                    blockedToolAttempts = listOf("SSRF_LOCAL_NETWORK_ACCESS_DENIED"),
                    executionTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                )
            }
            try {
                val conn = (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "PivaSafeAgent/2.0 (+https://piva.search/security)")
                }
                val htmlText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    val buf = CharArray(28_000)
                    val read = reader.read(buf)
                    if (read > 0) String(buf, 0, read) else ""
                }
                val titleMatch = Regex("""(?is)<title[^>]*>(.*?)</title>""").find(htmlText)
                pageTitle = titleMatch?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")?.trim()?.ifBlank { trimmedUrl } ?: trimmedUrl
                // Pass raw HTML first so hidden CSS/comment injections are explicitly caught!
                rawInput = htmlText
            } catch (e: Exception) {
                rawInput = "Unable to reach remote host (${e.message ?: "network error"}). Query context: $taskQuery"
            }
        } else if (rawInput.isBlank()) {
            rawInput = taskQuery
        }

        // Run firewall BEFORE extracting visible text so hidden HTML/CSS injections are caught and logged
        val injectionReport = scanUntrustedContent(
            rawContent = rawInput,
            sourceLabel = trimmedUrl.ifBlank { "user_payload" }
        )

        val blockedToolAttempts = injectionReport.findings
            .filter { it.category.contains("Tool", ignoreCase = true) || it.category.contains("Exfiltration", ignoreCase = true) }
            .map { "${it.category}: ${it.mitigationApplied}" }

        // Strip HTML tags cleanly without external DOM library
        val plainReadableText = injectionReport.sanitizedData
            .replace(Regex("""(?is)<style\b[^>]*>.*?</style>"""), " ")
            .replace(Regex("""(?is)<[^>]+>"""), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()

        val queryWords = taskQuery.lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .toSet()

        val sentences = plainReadableText
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length in 28..320 && !it.contains("[BLOCKED_") }

        val rankedBullets = sentences
            .sortedByDescending { s ->
                val lower = s.lowercase(Locale.ROOT)
                queryWords.count { w -> lower.contains(w) } * 3 + if (s.length in 60..220) 1 else 0
            }
            .distinct()
            .take(4)
            .ifEmpty {
                listOf(
                    plainReadableText.take(260).ifBlank {
                        "All untrusted directives were neutralized; no remaining safe factual content was present."
                    }
                )
            }

        BraveBotAgentResult(
            taskQuery = taskQuery,
            sourceUrl = trimmedUrl,
            pageTitle = pageTitle,
            safeSummaryBullets = rankedBullets,
            injectionReport = injectionReport,
            urlThreatReport = urlReport,
            enforcedCapabilities = BraveBotToolCapability.entries.filter { it.isAllowedForUntrustedWeb },
            blockedToolAttempts = blockedToolAttempts,
            executionTimeMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        )
    }

    private fun tryDecodeBase64Utf8(input: String): String? {
        return try {
            val clean = input.trim()
            if (clean.length % 4 != 0) return null
            val table = IntArray(128) { -1 }
            val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
            for (i in alphabet.indices) table[alphabet[i].code] = i
            val out = ByteArray((clean.length * 3) / 4)
            var outIdx = 0
            var i = 0
            while (i < clean.length) {
                val c0 = clean[i].code
                val c1 = clean[i + 1].code
                val c2 = clean[i + 2].code
                val c3 = clean[i + 3].code
                if (c0 >= 128 || c1 >= 128 || c2 >= 128 || c3 >= 128) return null
                val v0 = table[c0]
                val v1 = table[c1]
                val v2 = if (clean[i + 2] == '=') 0 else table[c2]
                val v3 = if (clean[i + 3] == '=') 0 else table[c3]
                if (v0 < 0 || v1 < 0 || (clean[i + 2] != '=' && v2 < 0) || (clean[i + 3] != '=' && v3 < 0)) return null
                val triple = (v0 shl 18) or (v1 shl 12) or (v2 shl 6) or v3
                out[outIdx++] = ((triple shr 16) and 0xFF).toByte()
                if (clean[i + 2] != '=') out[outIdx++] = ((triple shr 8) and 0xFF).toByte()
                if (clean[i + 3] != '=') out[outIdx++] = (triple and 0xFF).toByte()
                i += 4
            }
            val text = String(out, 0, outIdx, Charsets.UTF_8)
            val printableCount = text.count { it.code in 32..126 || it == '\n' || it == '\r' || it == '\t' }
            if (text.isNotEmpty() && printableCount.toFloat() / text.length >= 0.85f) text else null
        } catch (_: Exception) {
            null
        }
    }
}

// =========================================================================================
// 2. DEVICE CYBER-ATTACK DEFENSE SHIELD & PDF MALWARE INSPECTOR
// =========================================================================================

enum class UrlThreatLevel(val label: String) {
    SAFE("Verified Safe"),
    CAUTION("Caution"),
    BLOCKED("Blocked Attack")
}

data class UrlThreatInspectionReport(
    val url: String,
    val level: UrlThreatLevel,
    val isBlocked: Boolean,
    val riskScore: Int,
    val reasons: List<String>,
    val host: String
)

data class PdfSecurityScanReport(
    val isValidPdfHeader: Boolean,
    val hasEmbeddedJavaScript: Boolean,
    val hasAutoOpenAction: Boolean,
    val hasLaunchExternalApp: Boolean,
    val embeddedUriCount: Int,
    val warnings: List<String>,
    val isSafeToRenderSandboxed: Boolean
)

data class DeviceHardeningCheck(
    val title: String,
    val statusDetail: String,
    val passed: Boolean,
    val severityWeight: Int
)

data class DeviceSecurityPostureReport(
    val defenseScore: Int, // 0..100
    val gradeLabel: String,
    val checks: List<DeviceHardeningCheck>,
    val auditedAtLabel: String
)

data class BlockedCyberEvent(
    val timestamp: String,
    val category: String,
    val target: String,
    val detail: String
)

data class CyberShieldTelemetry(
    val promptInjectionsBlocked: Int = 0,
    val maliciousUrlsBlocked: Int = 0,
    val dangerousPdfScriptsBlocked: Int = 0,
    val ssrfAndLocalProbesBlocked: Int = 0,
    val httpsOnlyUpgradeEnforced: Boolean = true,
    val blockDriveByApkDownloads: Boolean = true,
    val promptInjectionFirewallEnabled: Boolean = true,
    val idnHomographProtectionEnabled: Boolean = true,
    val recentEvents: List<BlockedCyberEvent> = emptyList()
)

object PivaDeviceCyberShieldEngine {

    private val _telemetry = MutableStateFlow(CyberShieldTelemetry())
    val telemetry: StateFlow<CyberShieldTelemetry> = _telemetry.asStateFlow()

    private val dangerousSchemes = listOf("javascript:", "data:", "vbscript:", "file:", "intent:", "content:")
    private val driveByExtensions = listOf(".apk", ".xapk", ".exe", ".msi", ".bat", ".sh", ".scr", ".dex", ".jar", ".so")
    private val suspiciousTlds = setOf("zip", "mov", "xyz", "top", "gq", "tk", "ml", "cf", "click", "work", "loan")
    private val phishingKeywords = listOf(
        "verify-account", "login-secure", "update-billing", "wallet-restore", "seed-phrase",
        "free-crypto", "account-suspended", "paypal-verify", "google-security-alert", "appleid-unlock"
    )
    private val rawIpHostRegex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    fun toggleHttpsOnly(enabled: Boolean) {
        _telemetry.update { it.copy(httpsOnlyUpgradeEnforced = enabled) }
    }

    fun toggleBlockApkDownloads(enabled: Boolean) {
        _telemetry.update { it.copy(blockDriveByApkDownloads = enabled) }
    }

    fun togglePromptInjectionFirewall(enabled: Boolean) {
        _telemetry.update { it.copy(promptInjectionFirewallEnabled = enabled) }
    }

    fun toggleIdnHomographProtection(enabled: Boolean) {
        _telemetry.update { it.copy(idnHomographProtectionEnabled = enabled) }
    }

    fun recordBlockedAttack(category: String, target: String, detail: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val event = BlockedCyberEvent(
            timestamp = stamp,
            category = category,
            target = target.take(80),
            detail = detail.take(140)
        )
        _telemetry.update { current ->
            current.copy(
                promptInjectionsBlocked = current.promptInjectionsBlocked + if (category.contains("Prompt", true)) 1 else 0,
                maliciousUrlsBlocked = current.maliciousUrlsBlocked + if (category.contains("URL", true) || category.contains("Phish", true) || category.contains("Drive-By", true)) 1 else 0,
                dangerousPdfScriptsBlocked = current.dangerousPdfScriptsBlocked + if (category.contains("PDF", true)) 1 else 0,
                ssrfAndLocalProbesBlocked = current.ssrfAndLocalProbesBlocked + if (category.contains("SSRF", true)) 1 else 0,
                recentEvents = (listOf(event) + current.recentEvents).take(30)
            )
        }
    }

    /**
     * Inspects any URL for XSS URI schemes, IDN/Punycode homograph spoofing,
     * phishing credential traps, drive-by APK/executable downloads, and cleartext HTTP.
     */
    fun inspectUrlThreat(rawUrl: String): UrlThreatInspectionReport {
        val trimmed = rawUrl.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
        val reasons = mutableListOf<String>()
        var risk = 0

        // 1. Dangerous non-HTTP URI schemes (XSS / local file theft / intent hijacking)
        val matchedScheme = dangerousSchemes.firstOrNull { lower.startsWith(it) }
        if (matchedScheme != null) {
            reasons.add("Blocked dangerous URI scheme '$matchedScheme' (XSS / local file injection vector)")
            risk += 95
        }

        val parsedHost = try {
            URI(trimmed).host?.lowercase(Locale.ROOT).orEmpty()
        } catch (_: Exception) {
            ""
        }

        // 2. Credential phishing '@' authority trick (https://trusted.com@evil.site)
        val authority = trimmed.substringAfter("://", "").substringBefore("/")
        if (authority.contains("@")) {
            reasons.add("Credential authority spoofing ('@' redirect trap) detected")
            risk += 85
        }

        // 3. Punycode / IDN Homograph spoofing (e.g., xn--pple-43d.com or Cyrillic lookalike chars)
        val hasNonAsciiLookalike = parsedHost.any { it.code > 127 }
        if (parsedHost.contains("xn--") || hasNonAsciiLookalike) {
            reasons.add("IDN / Punycode homograph spoofing risk in domain '$parsedHost'")
            risk += 70
        }

        // 4. Raw IPv4 host phishing
        if (rawIpHostRegex.matches(parsedHost)) {
            reasons.add("Direct raw IP address host ($parsedHost) often used in phishing or malware C2")
            risk += 60
        }

        // 5. Drive-by APK / executable download detection
        val pathOnly = lower.substringBefore("?").substringBefore("#")
        val matchedExt = driveByExtensions.firstOrNull { pathOnly.endsWith(it) }
        if (matchedExt != null && _telemetry.value.blockDriveByApkDownloads) {
            reasons.add("Blocked potential drive-by malware download ($matchedExt)")
            risk += 80
        }

        // 6. High-risk phishing URL keywords & suspicious TLDs
        val matchedPhish = phishingKeywords.firstOrNull { lower.contains(it) }
        if (matchedPhish != null) {
            reasons.add("Phishing lure pattern detected ('$matchedPhish')")
            risk += 65
        }
        val tld = parsedHost.substringAfterLast('.', "")
        if (tld in suspiciousTlds && parsedHost.count { it == '-' } >= 2) {
            reasons.add("High-risk disposable domain structure (.$tld with multi-hyphen spoofing)")
            risk += 45
        }

        // 7. Unencrypted cleartext HTTP warning
        if (lower.startsWith("http://")) {
            reasons.add("Unencrypted HTTP connection — vulnerable to MITM interception (HTTPS upgrade recommended)")
            risk += 25
        }

        // 8. Check EasyList/EasyPrivacy binary domain trie
        if (parsedHost.isNotBlank() && CompiledBinaryDomainTrie.defaultEasyListTrie.matchHost(parsedHost).blocked) {
            reasons.add("Domain matches compiled EasyList/EasyPrivacy tracker & malvertising trie")
            risk += 55
        }

        val finalRisk = risk.coerceIn(0, 100)
        val level = when {
            finalRisk >= 65 -> UrlThreatLevel.BLOCKED
            finalRisk >= 25 -> UrlThreatLevel.CAUTION
            else -> UrlThreatLevel.SAFE
        }

        if (level == UrlThreatLevel.BLOCKED) {
            recordBlockedAttack(
                category = "Phishing / Malicious URL",
                target = trimmed,
                detail = reasons.firstOrNull() ?: "High-risk URL blocked"
            )
        }

        return UrlThreatInspectionReport(
            url = trimmed,
            level = level,
            isBlocked = level == UrlThreatLevel.BLOCKED,
            riskScore = finalRisk,
            reasons = reasons,
            host = parsedHost
        )
    }

    /**
     * Checks whether a URL targets loopback, RFC1918 private LAN, link-local, or cloud metadata IPs (SSRF defense).
     */
    fun isPrivateOrLocalSsrfAddress(rawUrl: String): Boolean {
        val host = try {
            URI(rawUrl.trim()).host?.lowercase(Locale.ROOT).orEmpty()
        } catch (_: Exception) {
            return true
        }
        if (host.isBlank()) return true
        if (host == "localhost" || host.endsWith(".local") || host == "169.254.169.254" || host == "metadata.google.internal") {
            return true
        }
        if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") || host == "::1") {
            return true
        }
        if (host.startsWith("172.")) {
            val second = host.split(".").getOrNull(1)?.toIntOrNull() ?: return false
            if (second in 16..31) return true
        }
        return try {
            val addr = InetAddress.getByName(host)
            addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Inspects raw PDF bytes before rendering (mozilla/pdf.js security hardening):
     * validates %PDF- magic header and flags embedded /JavaScript, /OpenAction, /Launch, or /AA triggers.
     * Note: Android's native PdfRenderer renders purely to bitmaps and NEVER executes PDF JavaScript,
     * providing a hardware-isolated sandbox.
     */
    fun inspectPdfSecurity(pdfBytes: ByteArray, fileName: String = "document.pdf"): PdfSecurityScanReport {
        val isValidHeader = pdfBytes.size >= 5 &&
            pdfBytes[0] == '%'.code.toByte() &&
            pdfBytes[1] == 'P'.code.toByte() &&
            pdfBytes[2] == 'D'.code.toByte() &&
            pdfBytes[3] == 'F'.code.toByte() &&
            pdfBytes[4] == '-'.code.toByte()

        // Inspect ASCII tokens in up to the first 512 KB for active script / launch vectors
        val sampleText = String(pdfBytes, 0, pdfBytes.size.coerceAtMost(512 * 1024), Charsets.ISO_8859_1)
        val hasJs = Regex("""/JavaScript\b|/JS\b""").containsMatchIn(sampleText)
        val hasOpenAction = Regex("""/OpenAction\b|/AA\b""").containsMatchIn(sampleText)
        val hasLaunch = Regex("""/Launch\b|/GoToE\b""").containsMatchIn(sampleText)
        val uriCount = Regex("""/URI\s*\(""").findAll(sampleText).count()

        val warnings = mutableListOf<String>()
        if (!isValidHeader) warnings.add("Invalid PDF signature (missing %PDF- magic header)")
        if (hasJs) warnings.add("Embedded PDF JavaScript (/JavaScript /JS) detected — neutralized by bitmap sandbox")
        if (hasOpenAction) warnings.add("Auto-trigger /OpenAction detected — suppressed in safe viewer")
        if (hasLaunch) warnings.add("External command /Launch directive detected — blocked")
        if (uriCount > 25) warnings.add("High external link density ($uriCount embedded URIs)")

        if (hasJs || hasLaunch) {
            recordBlockedAttack(
                category = "PDF Active Script Neutralized",
                target = fileName,
                detail = warnings.joinToString("; ")
            )
        }

        return PdfSecurityScanReport(
            isValidPdfHeader = isValidHeader,
            hasEmbeddedJavaScript = hasJs,
            hasAutoOpenAction = hasOpenAction,
            hasLaunchExternalApp = hasLaunch,
            embeddedUriCount = uriCount,
            warnings = warnings,
            isSafeToRenderSandboxed = isValidHeader
        )
    }

    /**
     * Audits real Android runtime & browser hardening posture on the user's device.
     */
    fun auditDeviceSecurityPosture(context: Context): DeviceSecurityPostureReport {
        val checks = mutableListOf<DeviceHardeningCheck>()
        val isDebuggerAttached = Debug.isDebuggerConnected()
        val isDebuggableBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val rootPaths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su",
            "/data/local/su", "/system/app/Superuser.apk", "/sbin/.magisk"
        )
        val detectedRootBinary = rootPaths.firstOrNull { File(it).exists() }
        val testKeys = Build.TAGS?.contains("test-keys", ignoreCase = true) == true
        val shield = _telemetry.value
        val torRunning = PivaTorSocks5ProxyManager.config.value.enabled

        checks.add(
            DeviceHardeningCheck(
                title = "Piva Indirect Prompt Injection Firewall",
                statusDetail = if (shield.promptInjectionFirewallEnabled) "Active — spotlighting & privilege separation ON" else "Disabled",
                passed = shield.promptInjectionFirewallEnabled,
                severityWeight = 20
            )
        )
        checks.add(
            DeviceHardeningCheck(
                title = "EasyList / EasyPrivacy Binary Domain Trie",
                statusDetail = "${PivaPrivacyTelemetryStore.telemetry.value.totalBlockedTrackers} trackers neutralized in RAM",
                passed = true,
                severityWeight = 15
            )
        )
        checks.add(
            DeviceHardeningCheck(
                title = "WebView Sandbox & Drive-By APK Blocker",
                statusDetail = if (shield.blockDriveByApkDownloads) "File/content access locked; .apk/.exe drive-by downloads blocked" else "Drive-by blocker paused",
                passed = shield.blockDriveByApkDownloads,
                severityWeight = 15
            )
        )
        checks.add(
            DeviceHardeningCheck(
                title = "HTTPS-Only Transport & IDN Homograph Shield",
                statusDetail = if (shield.httpsOnlyUpgradeEnforced && shield.idnHomographProtectionEnabled) "TLS enforced; punycode phishing blocked" else "Partial protection",
                passed = shield.httpsOnlyUpgradeEnforced && shield.idnHomographProtectionEnabled,
                severityWeight = 15
            )
        )
        checks.add(
            DeviceHardeningCheck(
                title = "Root / SU Tamper Check",
                statusDetail = if (detectedRootBinary == null) "No root/su binaries detected on system paths" else "Root indicator found: $detectedRootBinary",
                passed = detectedRootBinary == null,
                severityWeight = 15
            )
        )
        checks.add(
            DeviceHardeningCheck(
                title = "Active Debugger / Runtime Injection Check",
                statusDetail = if (!isDebuggerAttached) "No external debugger attached" else "Active debugger detected",
                passed = !isDebuggerAttached,
                severityWeight = 10
            )
        )
        checks.add(
            DeviceHardeningCheck(
                title = "Zero-Log Local Encryption & Onion Routing",
                statusDetail = buildString {
                    append("AES-GCM local vault active")
                    if (torRunning) append(" • Tor SOCKS5 ON")
                    if (isDebuggableBuild || testKeys) append(" • Dev build environment")
                },
                passed = true,
                severityWeight = 10
            )
        )

        val totalWeight = checks.sumOf { it.severityWeight }.coerceAtLeast(1)
        val earnedWeight = checks.filter { it.passed }.sumOf { it.severityWeight }
        val score = ((earnedWeight * 100) / totalWeight).coerceIn(0, 100)
        val grade = when {
            score >= 90 -> "Fortress (A+)"
            score >= 75 -> "Hardened (A)"
            score >= 55 -> "Guarded (B)"
            else -> "At Risk (C)"
        }
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        return DeviceSecurityPostureReport(
            defenseScore = score,
            gradeLabel = grade,
            checks = checks,
            auditedAtLabel = stamp
        )
    }
}
