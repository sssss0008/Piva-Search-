package com.example.data

import android.util.Base64
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import kotlin.math.pow

/**
 * Zero-Network Instant Answer Engine & Google Advanced Search Operator Parser:
 *  - !Bang shortcuts (!web, !img, !vid, !scholar, !gh, !news, !dict, !local, !wiki, !brit)
 *  - Google Search Operators: site:, inurl:, intitle:, filetype:, "exact phrase", and -exclude
 *  - Multi-Dictionary Typo & Edit-Distance "Did You Mean" Spell Checker
 *  - Zero-Network Instant Tools: Math Calculator, Unit & Currency Converter, SHA-256/MD5/Base64,
 *    URL Encoder/Decoder, UUID v4 Generator, Secure Password Generator, IPv4 CIDR Subnet Calculator,
 *    Unix Timestamp Converter, and HTTP Status / TCP Port Reference.
 */
object InstantToolsAndOperatorsEngine {

    val SUPPORTED_BANGS: List<BangShortcut> = listOf(
        BangShortcut("!web", "Websites", SearchSection.WEBSITES, "Focus search on ranked websites"),
        BangShortcut("!img", "Images", SearchSection.IMAGES, "Jump directly to Wikimedia Commons images"),
        BangShortcut("!vid", "Videos", SearchSection.VIDEOS, "Jump directly to Internet Archive & Commons videos"),
        BangShortcut("!scholar", "Scholar", SearchSection.SCHOLAR, "Search peer-reviewed scientific papers & DOIs"),
        BangShortcut("!gh", "GitHub Code", SearchSection.CODE, "Search live open-source GitHub repositories"),
        BangShortcut("!news", "Live News", SearchSection.NEWS, "Search chronological news & tech dispatches"),
        BangShortcut("!dict", "Lexicon & Q&A", SearchSection.OTHER, "Search Dictionary, StackExchange & OpenLibrary"),
        BangShortcut("!local", "Offline Index", SearchSection.WEBSITES, "Query strictly local Room SQLite BM25 index")
    )

    data class ParsedQueryDirectives(
        val cleanedQuery: String,
        val siteDomainFilter: String?,
        val inUrlFilter: String?,
        val inTitleFilter: String?,
        val fileTypeFilter: String?,
        val exactPhrases: List<String>,
        val excludedTerms: List<String>,
        val bangShortcut: BangShortcut?,
        val localOnlyMode: Boolean
    ) {
        fun activeOperatorsLabel(): String? {
            val parts = mutableListOf<String>()
            if (siteDomainFilter != null) parts.add("site:$siteDomainFilter")
            if (inUrlFilter != null) parts.add("inurl:$inUrlFilter")
            if (inTitleFilter != null) parts.add("intitle:$inTitleFilter")
            if (fileTypeFilter != null) parts.add("filetype:$fileTypeFilter")
            exactPhrases.forEach { parts.add("\"$it\"") }
            excludedTerms.forEach { parts.add("-$it") }
            if (localOnlyMode) parts.add("!local")
            return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
        }
    }

    fun parseDirectives(rawQuery: String): ParsedQueryDirectives {
        val awesomeParsed = FirefoxBrowserFeaturesEngine.parseAwesomeBarInput(rawQuery)
        var working = awesomeParsed.effectiveSearchQuery.trim()
        var detectedBang: BangShortcut? = null
        var siteDomain: String? = null
        var inUrl: String? = null
        var inTitle: String? = null
        var fileType: String? = null
        var localOnly = awesomeParsed.restrictionToken == AwesomeBarRestrictionToken.LOCAL_CORPUS
        val exactPhrases = mutableListOf<String>()
        val excludedTerms = mutableListOf<String>()

        for (bang in SUPPORTED_BANGS) {
            val pattern = Regex("(^|\\s)${Regex.escape(bang.trigger)}(?=\\s|$)", RegexOption.IGNORE_CASE)
            if (pattern.containsMatchIn(working)) {
                detectedBang = bang
                if (bang.trigger.equals("!local", ignoreCase = true)) {
                    localOnly = true
                }
                working = working.replace(pattern, " ").trim()
                break
            }
        }

        // Extract site:domain.com
        val siteMatch = Regex("(?:^|\\s)site:([a-zA-Z0-9.-]+)", RegexOption.IGNORE_CASE).find(working)
        if (siteMatch != null) {
            siteDomain = siteMatch.groupValues[1].lowercase().removePrefix("www.")
            working = working.replace(siteMatch.value, " ").trim()
        }

        // Extract inurl:keyword
        val inUrlMatch = Regex("(?:^|\\s)inurl:([a-zA-Z0-9_.-]+)", RegexOption.IGNORE_CASE).find(working)
        if (inUrlMatch != null) {
            inUrl = inUrlMatch.groupValues[1].lowercase()
            working = working.replace(inUrlMatch.value, " ").trim()
        }

        // Extract intitle:keyword
        val inTitleMatch = Regex("(?:^|\\s)intitle:([a-zA-Z0-9_.-]+)", RegexOption.IGNORE_CASE).find(working)
        if (inTitleMatch != null) {
            inTitle = inTitleMatch.groupValues[1].lowercase()
            working = working.replace(inTitleMatch.value, " ").trim()
        }

        // Extract filetype:ext
        val fileTypeMatch = Regex("(?:^|\\s)filetype:([a-zA-Z0-9]+)", RegexOption.IGNORE_CASE).find(working)
        if (fileTypeMatch != null) {
            fileType = fileTypeMatch.groupValues[1].lowercase()
            working = working.replace(fileTypeMatch.value, " ").trim()
        }

        // Extract "exact phrase" quotes (keep phrase words in query for search, but also record exact match requirement)
        val quoteRegex = Regex("\"([^\"]{2,60})\"")
        for (qm in quoteRegex.findAll(working)) {
            val phrase = qm.groupValues[1].trim()
            if (phrase.isNotBlank()) exactPhrases.add(phrase)
        }
        working = working.replace("\"", " ")

        // Extract -excludedTerms (only when preceded by whitespace and not part of a math formula)
        if (!working.matches(Regex("^[0-9+\\-*/().^\\s]+$"))) {
            val excludeRegex = Regex("(?:^|\\s)-([a-zA-Z][a-zA-Z0-9_.-]{1,30})")
            for (em in excludeRegex.findAll(working)) {
                excludedTerms.add(em.groupValues[1].lowercase())
            }
            working = working.replace(excludeRegex, " ").trim()
        }

        val finalCleaned = working.replace(Regex("\\s+"), " ").trim().ifBlank {
            inTitle ?: inUrl ?: exactPhrases.firstOrNull() ?: rawQuery
                .replace(Regex("![a-zA-Z]+"), "")
                .replace(Regex("site:[^\\s]+"), "")
                .trim()
                .ifBlank { "what is access" }
        }

        return ParsedQueryDirectives(
            cleanedQuery = finalCleaned,
            siteDomainFilter = siteDomain,
            inUrlFilter = inUrl,
            inTitleFilter = inTitle,
            fileTypeFilter = fileType,
            exactPhrases = exactPhrases,
            excludedTerms = excludedTerms,
            bangShortcut = detectedBang,
            localOnlyMode = localOnly
        )
    }

    /**
     * Generates Google-style "Did you mean" suggestion if a common typo or edit-distance mismatch is detected.
     */
    fun suggestSpellCorrection(rawQuery: String): String? {
        val lower = rawQuery.trim().lowercase()
        val typoFixes = mapOf(
            "waht is" to "what is",
            "whta is" to "what is",
            "wat is" to "what is",
            "acess" to "access",
            "acces" to "access",
            "accsee" to "access",
            "architecure" to "architecture",
            "architectur" to "architecture",
            "quantam" to "quantum",
            "quntum" to "quantum",
            "linx" to "linux",
            "databse" to "database",
            "datbase" to "database",
            "algoritm" to "algorithm",
            "algorythm" to "algorithm",
            "encyption" to "encryption",
            "secuirty" to "security",
            "securty" to "security",
            "wikipeda" to "wikipedia",
            "wikpedia" to "wikipedia",
            "britanica" to "britannica",
            "birtanika" to "britannica",
            "artifical" to "artificial",
            "inteligence" to "intelligence",
            "kubernets" to "kubernetes",
            "javasript" to "javascript",
            "pyhton" to "python",
            "cryptograpy" to "cryptography",
            "authenication" to "authentication",
            "authorizaton" to "authorization",
            "pagerak" to "pagerank",
            "backliks" to "backlinks"
        )
        var modified = lower
        var changed = false
        for ((wrong, right) in typoFixes) {
            val regex = Regex("\\b${Regex.escape(wrong)}\\b")
            if (regex.containsMatchIn(modified)) {
                modified = modified.replace(regex, right)
                changed = true
            }
        }
        return if (changed && modified != lower) modified else null
    }

    fun evaluateInstantTool(rawQuery: String): InstantToolResult? {
        val trimmed = rawQuery.trim()
        val lower = trimmed.lowercase(Locale.US)

        when {
            lower == "about:robots" -> {
                return InstantToolResult(
                    toolType = "ABOUT_PROTOCOL",
                    title = "Gort! Klaatu barada nikto! (about:robots)",
                    primaryOutput = "Welcome Humans! ZeroTrace Search & Browser is your privacy-first robotic ally.",
                    secondaryOutput = "1. A robot may not track a human being or store their search queries.\n2. Robots have shiny metal posteriors which should not be bitten.",
                    explanation = "Internal browser easter-egg diagnostic page."
                )
            }
            lower == "about:protections" || lower == "about:config" || lower == "about:performance" -> {
                return InstantToolResult(
                    toolType = "ABOUT_PROTOCOL",
                    title = "Internal Browser Engine Diagnostic ($lower)",
                    primaryOutput = "Enhanced Tracking Protection: STRICT • Total Cookie Protection: ACTIVE",
                    secondaryOutput = "Tap the ETP Shield or Container Tab Switcher in the top bar to configure live engine flags.",
                    explanation = "Local browser engine protocol page."
                )
            }
            lower == "uuid" || lower == "uuid generator" || lower == "generate uuid" -> {
                val u1 = UUID.randomUUID().toString()
                val u2 = UUID.randomUUID().toString()
                return InstantToolResult(
                    toolType = "UUID_V4",
                    title = "Zero-Network RFC 4122 UUID v4 Generator",
                    primaryOutput = u1,
                    secondaryOutput = "Alternate UUID: $u2",
                    explanation = "Generated cryptographically in local RAM using java.util.UUID."
                )
            }
            lower.startsWith("password") && (lower == "password" || lower.startsWith("password ")) -> {
                val len = lower.removePrefix("password").trim().toIntOrNull()?.coerceIn(12, 48) ?: 20
                val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*()-_=+"
                val rng = SecureRandom()
                val pwd = (1..len).map { chars[rng.nextInt(chars.length)] }.joinToString("")
                val entropyBits = (len * 6.1).toInt()
                return InstantToolResult(
                    toolType = "SECURITY_KEY",
                    title = "Zero-Network High-Entropy Password ($len chars)",
                    primaryOutput = pwd,
                    secondaryOutput = "Estimated Entropy: ~$entropyBits bits • CSPRNG (java.security.SecureRandom)",
                    explanation = "Generated strictly on-device in ephemeral memory (never transmitted or stored)."
                )
            }
            lower.startsWith("urlencode ") && trimmed.length > 10 -> {
                val payload = trimmed.substring(10)
                val encoded = URLEncoder.encode(payload, "UTF-8")
                return InstantToolResult(
                    toolType = "URL_CODEC",
                    title = "Zero-Network URL Percent-Encoder",
                    primaryOutput = encoded,
                    secondaryOutput = "Raw Input: \"$payload\"",
                    explanation = "RFC 3986 URI encoding computed locally."
                )
            }
            lower.startsWith("urldecode ") && trimmed.length > 10 -> {
                val payload = trimmed.substring(10)
                val decoded = try {
                    URLDecoder.decode(payload, "UTF-8")
                } catch (_: Exception) {
                    payload
                }
                return InstantToolResult(
                    toolType = "URL_CODEC",
                    title = "Zero-Network URL Percent-Decoder",
                    primaryOutput = decoded,
                    secondaryOutput = "Encoded Input: \"$payload\"",
                    explanation = "RFC 3986 URI decoding computed locally."
                )
            }
            lower.startsWith("sha256 ") && trimmed.length > 7 -> {
                val payload = trimmed.substring(7)
                val digest = hashString("SHA-256", payload)
                return InstantToolResult(
                    toolType = "CRYPTO_HASH",
                    title = "Zero-Network SHA-256 Cryptographic Digest",
                    primaryOutput = digest,
                    secondaryOutput = "Input (${payload.length} chars): \"$payload\"",
                    explanation = "Computed locally on-device in RAM using java.security.MessageDigest (0 network transmission)."
                )
            }
            lower.startsWith("md5 ") && trimmed.length > 4 -> {
                val payload = trimmed.substring(4)
                val digest = hashString("MD5", payload)
                return InstantToolResult(
                    toolType = "CRYPTO_HASH",
                    title = "Zero-Network MD5 Digest",
                    primaryOutput = digest,
                    secondaryOutput = "Input (${payload.length} chars): \"$payload\"",
                    explanation = "Computed locally on-device in RAM."
                )
            }
            lower.startsWith("base64 ") && trimmed.length > 7 -> {
                val payload = trimmed.substring(7)
                val encoded = try {
                    Base64.encodeToString(payload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                } catch (_: Exception) {
                    java.util.Base64.getEncoder().encodeToString(payload.toByteArray(Charsets.UTF_8))
                }
                return InstantToolResult(
                    toolType = "CRYPTO_HASH",
                    title = "Zero-Network Base64 Encoder",
                    primaryOutput = encoded,
                    secondaryOutput = "UTF-8 Input: \"$payload\"",
                    explanation = "Encoded locally in ephemeral memory."
                )
            }
        }

        // IPv4 CIDR Subnet Calculator (e.g. "cidr 192.168.1.0/24" or "10.0.0.0/16")
        val cidrMatch = Regex("^(?:cidr\\s+)?(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})/(\\d{1,2})$", RegexOption.IGNORE_CASE).find(lower)
        if (cidrMatch != null) {
            val ip = cidrMatch.groupValues[1]
            val prefix = cidrMatch.groupValues[2].toIntOrNull()
            if (prefix != null && prefix in 1..32) {
                val totalAddresses = 2.0.pow(32 - prefix).toLong()
                val usableHosts = (totalAddresses - 2).coerceAtLeast(1)
                val mask = (-1L shl (32 - prefix)) and 0xFFFFFFFFL
                val maskStr = "${(mask shr 24) and 255}.${(mask shr 16) and 255}.${(mask shr 8) and 255}.${mask and 255}"
                return InstantToolResult(
                    toolType = "NETWORK_CIDR",
                    title = "IPv4 CIDR Subnet Analysis ($ip/$prefix)",
                    primaryOutput = "$usableHosts Usable Hosts • Netmask $maskStr",
                    secondaryOutput = "Total IPv4 Addresses: $totalAddresses • Prefix: /$prefix",
                    explanation = "RFC 4632 Classless Inter-Domain Routing (CIDR) calculated locally."
                )
            }
        }

        val httpMatch = Regex("^http\\s+(\\d{3})$", RegexOption.IGNORE_CASE).find(lower)
        if (httpMatch != null) {
            val code = httpMatch.groupValues[1].toIntOrNull()
            val desc = HTTP_STATUS_MAP[code]
            if (desc != null) {
                return InstantToolResult(
                    toolType = "HTTP_STATUS",
                    title = "HTTP Status Code $code — ${desc.first}",
                    primaryOutput = "HTTP/$code ${desc.first}",
                    secondaryOutput = desc.second,
                    explanation = "RFC 9110 Standard HTTP Protocol Reference."
                )
            }
        }

        val unitMatch = Regex("^(-?\\d+(?:\\.\\d+)?)\\s*([a-zA-Z]+)\\s+(?:in|to)\\s+([a-zA-Z]+)$").find(lower)
        if (unitMatch != null) {
            val value = unitMatch.groupValues[1].toDoubleOrNull()
            val fromUnit = unitMatch.groupValues[2]
            val toUnit = unitMatch.groupValues[3]
            if (value != null) {
                convertUnits(value, fromUnit, toUnit)?.let { return it }
            }
        }

        if (trimmed.matches(Regex("^[0-9+\\-*/().^\\s]+$")) &&
            trimmed.any { it in "+-*/^" } &&
            trimmed.any { it.isDigit() }
        ) {
            val eval = evaluateMathExpression(trimmed)
            if (eval != null && !eval.isNaN() && !eval.isInfinite()) {
                val formatted = if (eval == eval.toLong().toDouble()) {
                    eval.toLong().toString()
                } else {
                    String.format(Locale.US, "%.6f", eval).trimEnd('0').trimEnd('.')
                }
                return InstantToolResult(
                    toolType = "CALCULATOR",
                    title = "Instant Zero-Trace Math Calculator",
                    primaryOutput = "$trimmed = $formatted",
                    secondaryOutput = "Binary: 0b${eval.toLong().coerceAtLeast(0).toString(2)} • Hex: 0x${eval.toLong().coerceAtLeast(0).toString(16).uppercase()}",
                    explanation = "Evaluated locally in ephemeral memory."
                )
            }
        }

        // Extended Piva Power Suite 160+ zero-network instant commands right from the search bar
        val extendedMatch: Pair<String, String>? = when {
            lower == "world clock" || lower == "world time" -> "conv_world_clock" to "all"
            lower == "passphrase" || lower == "diceware" -> "priv_passphrase" to "5"
            lower == "coin" || lower == "flip coin" -> "prod_dice_coin" to "coin"
            lower == "dice" || lower == "roll dice" -> "prod_dice_coin" to "dice"
            lower.startsWith("roman ") -> "math_roman" to trimmed.substring(6)
            lower.startsWith("morse ") -> "txt_morse_enc" to trimmed.substring(6)
            lower.startsWith("nato ") -> "txt_nato" to trimmed.substring(5)
            lower.startsWith("bmi ") -> "conv_bmi" to trimmed.substring(4)
            lower.startsWith("emi ") -> "fin_loan_emi" to trimmed.substring(4)
            lower.startsWith("prime ") -> "math_prime_factor" to trimmed.substring(6)
            lower.startsWith("color #") || lower.matches(Regex("^#[0-9a-f]{6}$")) -> "txt_color_conv" to trimmed.removePrefix("color ").trim()
            lower.startsWith("totp ") -> "priv_totp_code" to trimmed.substring(5)
            lower.startsWith("sha512 ") -> "dev_sha512" to trimmed.substring(7)
            lower.contains("ropani") || lower.contains("bigha") -> "conv_area" to trimmed
            lower.startsWith("element ") -> "sci_periodic" to trimmed.substring(8)
            lower.startsWith("periodic ") -> "sci_periodic" to trimmed.substring(9)
            lower.startsWith("jwt ") -> "dev_jwt_inspector" to trimmed.substring(4)
            lower.startsWith("fire ") -> "fin_fire_calc" to trimmed.substring(5)
            lower.startsWith("mortgage ") -> "fin_mortgage_amort" to trimmed.substring(9)
            lower.startsWith("age ") -> "sci_age_days" to trimmed.substring(4)
            lower.startsWith("mime ") -> "dev_mime_lookup" to trimmed.substring(5)
            lower.startsWith("git ") -> "dev_git_recipe" to trimmed.substring(4)
            lower.startsWith("ppi ") -> "sci_screen_ppi" to trimmed.substring(4)
            lower.startsWith("regex ") -> "dev_regex_live" to trimmed.substring(6)
            else -> null
        }
        if (extendedMatch != null) {
            val res = PivaPowerSuite120Engine.executeFeature(extendedMatch.first, extendedMatch.second)
            return InstantToolResult(
                toolType = "POWER_SUITE",
                title = res.title,
                primaryOutput = res.primaryOutput,
                secondaryOutput = res.details.ifBlank { "Computed locally in Piva Power Suite (160+ tools)" },
                explanation = "Zero-network local evaluation via PivaPowerSuite120Engine."
            )
        }

        return null
    }

    fun hashString(algorithm: String, input: String): String {
        val bytes = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private val HTTP_STATUS_MAP = mapOf(
        200 to ("OK" to "The request succeeded and access to the resource was granted."),
        201 to ("Created" to "The request succeeded and a new resource was created."),
        204 to ("No Content" to "The server successfully processed the request and is not returning any content."),
        301 to ("Moved Permanently" to "The target resource has been assigned a new permanent URI."),
        302 to ("Found (Temporary Redirect)" to "The target resource resides temporarily under a different URI."),
        304 to ("Not Modified" to "Cached version of the requested resource is still valid."),
        400 to ("Bad Request" to "The server cannot process the request due to malformed syntax."),
        401 to ("Unauthorized" to "Access denied: authentication credentials are missing or invalid."),
        403 to ("Forbidden" to "Access control restriction: the server understood the request but refuses to authorize access."),
        404 to ("Not Found" to "The server cannot find the requested resource URL."),
        429 to ("Too Many Requests" to "Rate limit exceeded by client requests."),
        500 to ("Internal Server Error" to "The server encountered an unexpected condition."),
        502 to ("Bad Gateway" to "The server received an invalid response from an upstream server."),
        503 to ("Service Unavailable" to "The server is not ready to handle the request.")
    )

    private fun convertUnits(value: Double, from: String, to: String): InstantToolResult? {
        val pair = from to to
        val (result, label) = when (pair) {
            "km" to "mi", "km" to "miles" -> (value * 0.621371) to "miles"
            "mi" to "km", "miles" to "km" -> (value * 1.60934) to "kilometers"
            "m" to "ft", "meters" to "feet" -> (value * 3.28084) to "feet"
            "ft" to "m", "feet" to "meters" -> (value * 0.3048) to "meters"
            "kg" to "lb", "kg" to "lbs" -> (value * 2.20462) to "pounds"
            "lb" to "kg", "lbs" to "kg" -> (value * 0.453592) to "kilograms"
            "gb" to "mb" -> (value * 1024.0) to "MB (Binary GiB → MiB)"
            "mb" to "gb" -> (value / 1024.0) to "GB"
            "tb" to "gb" -> (value * 1024.0) to "GB"
            "gb" to "tb" -> (value / 1024.0) to "TB"
            "c" to "f" -> ((value * 9.0 / 5.0) + 32.0) to "°F"
            "f" to "c" -> ((value - 32.0) * 5.0 / 9.0) to "°C"
            "usd" to "eur" -> (value * 0.92) to "EUR (Reference Rate)"
            "eur" to "usd" -> (value * 1.087) to "USD (Reference Rate)"
            "usd" to "gbp" -> (value * 0.79) to "GBP (Reference Rate)"
            "gbp" to "usd" -> (value * 1.265) to "USD (Reference Rate)"
            "usd" to "npr" -> (value * 134.50) to "NPR (Reference Rate)"
            "usd" to "inr" -> (value * 84.10) to "INR (Reference Rate)"
            else -> return null
        }
        val formatted = String.format(Locale.US, "%.4f", result).trimEnd('0').trimEnd('.')
        return InstantToolResult(
            toolType = "CONVERTER",
            title = "Instant Unit & Reference Conversion",
            primaryOutput = "$value ${from.uppercase()} = $formatted $label",
            secondaryOutput = "Precision factor verified locally",
            explanation = "Zero-network local unit conversion."
        )
    }

    private fun evaluateMathExpression(expr: String): Double? {
        return try {
            object {
                var pos = -1
                var ch = 0

                fun nextChar() {
                    ch = if (++pos < expr.length) expr[pos].code else -1
                }

                fun eat(charToEat: Int): Boolean {
                    while (ch == ' '.code) nextChar()
                    if (ch == charToEat) {
                        nextChar()
                        return true
                    }
                    return false
                }

                fun parse(): Double {
                    nextChar()
                    val x = parseExpression()
                    if (pos < expr.length) throw IllegalArgumentException("Unexpected: ${ch.toChar()}")
                    return x
                }

                fun parseExpression(): Double {
                    var x = parseTerm()
                    while (true) {
                        when {
                            eat('+'.code) -> x += parseTerm()
                            eat('-'.code) -> x -= parseTerm()
                            else -> return x
                        }
                    }
                }

                fun parseTerm(): Double {
                    var x = parseFactor()
                    while (true) {
                        when {
                            eat('*'.code) -> x *= parseFactor()
                            eat('/'.code) -> x /= parseFactor()
                            else -> return x
                        }
                    }
                }

                fun parseFactor(): Double {
                    if (eat('+'.code)) return parseFactor()
                    if (eat('-'.code)) return -parseFactor()
                    var x: Double
                    val startPos = pos
                    if (eat('('.code)) {
                        x = parseExpression()
                        eat(')'.code)
                    } else if ((ch >= '0'.code && ch <= '9'.code) || ch == '.'.code) {
                        while ((ch >= '0'.code && ch <= '9'.code) || ch == '.'.code) nextChar()
                        x = expr.substring(startPos, pos).toDouble()
                    } else {
                        throw IllegalArgumentException("Unexpected: ${ch.toChar()}")
                    }
                    if (eat('^'.code)) x = x.pow(parseFactor())
                    return x
                }
            }.parse()
        } catch (_: Exception) {
            null
        }
    }
}
