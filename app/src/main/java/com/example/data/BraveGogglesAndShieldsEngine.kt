package com.example.data

import android.net.Uri
import java.security.MessageDigest
import java.util.Locale

enum class BraveGogglePreset(
    val id: String,
    val label: String,
    val shortBadge: String,
    val accentHex: Long,
    val description: String,
    val defaultDslRules: String
) {
    ALL_WEB_NEUTRAL(
        id = "goggle_neutral",
        label = "All Web (Neutral BM25)",
        shortBadge = "All Web",
        accentHex = 0xFF00F5D4,
        description = "Unfiltered 12-node Okapi BM25 + PageRank + Multi-Engine Consensus.",
        defaultDslRules = """
            ! Neutral 12-Node Consensus (No domain bias)
            ${'$'}boost=2,site=wikipedia.org
            ${'$'}boost=2,site=britannica.com
        """.trimIndent()
    ),
    ACADEMIC_ENCYCLOPEDIA(
        id = "goggle_academic",
        label = "Academic & Encyclopedias",
        shortBadge = "Academic +4x",
        accentHex = 0xFFA855F7,
        description = "Boosts .edu, .gov, Wikipedia, Britannica, Stanford, MIT, NASA, Oxford & DOI papers.",
        defaultDslRules = """
            ${'$'}boost=5,site=wikipedia.org
            ${'$'}boost=5,site=britannica.com
            ${'$'}boost=5,site=.edu
            ${'$'}boost=4,site=.gov
            ${'$'}boost=4,site=doi.org
            ${'$'}boost=4,site=openalex.org
            ${'$'}boost=4,site=archive.org
            ${'$'}boost=3,site=gutenberg.org
            ${'$'}downrank=3,site=reddit.com
        """.trimIndent()
    ),
    TECH_OPEN_SOURCE(
        id = "goggle_tech_code",
        label = "Tech, Specs & Open Source",
        shortBadge = "Tech & Code",
        accentHex = 0xFF38BDF8,
        description = "Boosts GitHub, MDN Web Docs, StackExchange, W3C, IETF RFCs & engineering docs.",
        defaultDslRules = """
            ${'$'}boost=5,site=github.com
            ${'$'}boost=5,site=developer.mozilla.org
            ${'$'}boost=4,site=stackoverflow.com
            ${'$'}boost=4,site=stackexchange.com
            ${'$'}boost=4,site=ietf.org
            ${'$'}boost=3,site=w3.org
            ${'$'}boost=3,inurl=docs
        """.trimIndent()
    ),
    DE_SEO_PRIMARY_SOURCES(
        id = "goggle_deseo",
        label = "De-SEO & Anti-Content-Farm",
        shortBadge = "De-SEO Clean",
        accentHex = 0xFF10B981,
        description = "Discards SEO spam/aggregators and boosts primary encyclopedias, non-profits & archives.",
        defaultDslRules = """
            ${'$'}discard,site=pinterest.com
            ${'$'}discard,site=quora.com
            ${'$'}downrank=4,inurl=affiliate
            ${'$'}downrank=3,inurl=sponsored
            ${'$'}boost=4,site=.org
            ${'$'}boost=4,site=wikipedia.org
            ${'$'}boost=4,site=archive.org
            ${'$'}boost=4,site=commons.wikimedia.org
        """.trimIndent()
    ),
    DISCUSSIONS_FORUMS(
        id = "goggle_discussions",
        label = "Community Discussions",
        shortBadge = "Discussions",
        accentHex = 0xFFF59E0B,
        description = "Prioritizes human discussions on Reddit, Hacker News, StackExchange & open forums.",
        defaultDslRules = """
            ${'$'}boost=6,site=reddit.com
            ${'$'}boost=6,site=news.ycombinator.com
            ${'$'}boost=5,site=stackexchange.com
            ${'$'}boost=5,site=stackoverflow.com
            ${'$'}boost=3,inurl=discussion
            ${'$'}boost=3,inurl=forum
        """.trimIndent()
    ),
    CUSTOM_USER_DSL(
        id = "goggle_custom",
        label = "Custom Goggle DSL Rules",
        shortBadge = "Custom DSL",
        accentHex = 0xFFF43F5E,
        description = "Write your own Brave Goggles rules (\$boost, \$downrank, \$discard) to control rankings.",
        defaultDslRules = """
            ${'$'}boost=5,site=wikipedia.org
            ${'$'}boost=4,site=britannica.com
            ${'$'}boost=4,site=commons.wikimedia.org
            ${'$'}boost=3,site=.edu
            ${'$'}discard,site=pinterest.com
        """.trimIndent()
    )
}

enum class GoggleDirectiveType {
    BOOST,
    DOWNRANK,
    DISCARD
}

data class ParsedGoggleRule(
    val type: GoggleDirectiveType,
    val factor: Int,
    val sitePattern: String? = null,
    val inUrlPattern: String? = null,
    val inTitlePattern: String? = null,
    val rawRule: String
)

data class GoggleRankedWebsiteResult(
    val result: WebsiteSearchResult,
    val goggleMultiplier: Double,
    val goggleBadge: String?
)

data class UrlSanitizationResult(
    val originalUrl: String,
    val sanitizedUrl: String,
    val strippedParams: List<String>,
    val wasDeAmped: Boolean,
    val wasHttpsUpgraded: Boolean,
    val farblingFingerprintHash: String
)

object BraveGogglesAndShieldsEngine {

    private val KNOWN_TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "utm_id", "utm_name", "utm_reader", "utm_viz_id", "utm_pubreferrer",
        "fbclid", "gclid", "dclid", "msclkid", "twclid", "yclid", "gbraid", "wbraid",
        "mc_cid", "mc_eid", "oly_enc_id", "oly_anon_id", "_hsenc", "_hsmi",
        "vero_id", "mkt_tok", "igshid", "si", "ref_src", "ref_url", "spm",
        "scm", "_ga", "_gl", "rb_clickid", "s_kwcid", "zanpid", "guce_referrer"
    )

    /**
     * Parses authentic Brave Goggles DSL lines such as:
     * $boost=4,site=wikipedia.org
     * $downrank=3,inurl=sponsored
     * $discard,site=pinterest.com
     */
    fun parseGoggleDsl(dslText: String): List<ParsedGoggleRule> {
        val rules = mutableListOf<ParsedGoggleRule>()
        dslText.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isBlank() || line.startsWith("!") || line.startsWith("#")) return@forEach

            val segments = line.split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (segments.isEmpty()) return@forEach

            val actionSeg = segments.first().lowercase(Locale.US)
            val (type, factor) = when {
                actionSeg.startsWith("\$boost") -> {
                    val num = actionSeg.substringAfter("=", "3").toIntOrNull()?.coerceIn(1, 10) ?: 3
                    GoggleDirectiveType.BOOST to num
                }
                actionSeg.startsWith("\$downrank") -> {
                    val num = actionSeg.substringAfter("=", "2").toIntOrNull()?.coerceIn(1, 10) ?: 2
                    GoggleDirectiveType.DOWNRANK to num
                }
                actionSeg.startsWith("\$discard") -> {
                    GoggleDirectiveType.DISCARD to 0
                }
                else -> return@forEach
            }

            var sitePat: String? = null
            var inUrlPat: String? = null
            var inTitlePat: String? = null

            segments.drop(1).forEach { seg ->
                val lower = seg.lowercase(Locale.US)
                when {
                    lower.startsWith("site=") -> sitePat = lower.removePrefix("site=").trim()
                    lower.startsWith("inurl=") -> inUrlPat = lower.removePrefix("inurl=").trim()
                    lower.startsWith("intitle=") -> inTitlePat = lower.removePrefix("intitle=").trim()
                }
            }

            if (sitePat != null || inUrlPat != null || inTitlePat != null) {
                rules.add(
                    ParsedGoggleRule(
                        type = type,
                        factor = factor,
                        sitePattern = sitePat,
                        inUrlPattern = inUrlPat,
                        inTitlePattern = inTitlePat,
                        rawRule = line
                    )
                )
            }
        }
        return rules
    }

    /**
     * Applies the selected Brave Goggle preset (or custom DSL rules) to a list of WebsiteSearchResult,
     * discarding blocked domains and re-calculating finalRankScore with transparent Goggle boost badges.
     */
    fun applyGoggleToWebsites(
        results: List<WebsiteSearchResult>,
        preset: BraveGogglePreset,
        customDslText: String
    ): List<WebsiteSearchResult> {
        val activeDsl = if (preset == BraveGogglePreset.CUSTOM_USER_DSL) {
            customDslText.ifBlank { preset.defaultDslRules }
        } else {
            preset.defaultDslRules
        }
        val parsedRules = parseGoggleDsl(activeDsl)
        if (parsedRules.isEmpty()) return results

        val transformed = mutableListOf<WebsiteSearchResult>()
        for (item in results) {
            val domainLower = item.domain.lowercase(Locale.US)
            val urlLower = item.url.lowercase(Locale.US)
            val titleLower = item.title.lowercase(Locale.US)

            var discarded = false
            var multiplier = 1.0
            val matchedBadges = mutableListOf<String>()

            for (rule in parsedRules) {
                val siteMatch = rule.sitePattern?.let { pat ->
                    if (pat.startsWith(".")) {
                        domainLower.endsWith(pat)
                    } else {
                        domainLower == pat || domainLower.endsWith(".$pat") || domainLower.contains(pat)
                    }
                } ?: true

                val urlMatch = rule.inUrlPattern?.let { pat -> urlLower.contains(pat) } ?: true
                val titleMatch = rule.inTitlePattern?.let { pat -> titleLower.contains(pat) } ?: true

                if (siteMatch && urlMatch && titleMatch) {
                    when (rule.type) {
                        GoggleDirectiveType.DISCARD -> {
                            discarded = true
                            break
                        }
                        GoggleDirectiveType.BOOST -> {
                            val boostMult = 1.0 + (rule.factor * 0.28)
                            if (boostMult > multiplier) {
                                multiplier = boostMult
                            }
                            val targetLabel = rule.sitePattern ?: rule.inUrlPattern ?: rule.inTitlePattern ?: "rule"
                            matchedBadges.add("Goggle Boost +${rule.factor}x ($targetLabel)")
                        }
                        GoggleDirectiveType.DOWNRANK -> {
                            val downMult = (1.0 / (1.0 + rule.factor * 0.35)).coerceAtLeast(0.18)
                            multiplier = minOf(multiplier, downMult)
                            val targetLabel = rule.sitePattern ?: rule.inUrlPattern ?: rule.inTitlePattern ?: "rule"
                            matchedBadges.add("Goggle Downrank -${rule.factor}x ($targetLabel)")
                        }
                    }
                }
            }

            if (!discarded) {
                val newScore = ((item.score.totalScore * multiplier) * 100.0).toInt() / 100.0
                val updatedTags = if (matchedBadges.isNotEmpty()) {
                    (matchedBadges.take(1) + item.tags).distinct()
                } else {
                    item.tags
                }
                transformed.add(
                    item.copy(
                        tags = updatedTags,
                        score = item.score.copy(totalScore = newScore)
                    )
                )
            }
        }

        return transformed.sortedByDescending { it.score.totalScore }
    }

    /**
     * Brave Shields URL Sanitizer + De-AMP Unwrapper + HTTPS Upgrader.
     * Strips tracking parameters (utm_*, fbclid, gclid, msclkid, etc.) and unwraps AMP proxy URLs.
     */
    fun sanitizeAndDeAmpUrl(
        rawUrl: String,
        container: BrowserContainerProfile = BrowserContainerProfile.ZERO_TRACE,
        forceHttpsUpgrade: Boolean = true
    ): UrlSanitizationResult {
        var workingUrl = rawUrl.trim()
        var wasDeAmped = false
        var wasHttpsUpgraded = false
        val strippedParams = mutableListOf<String>()

        // 1. De-AMP Google AMP cache URLs
        val googleAmpRegex = Regex("https?://(?:www\\.)?google\\.[^/]+/amp/s/(.+)", RegexOption.IGNORE_CASE)
        val googleAmpMatch = googleAmpRegex.find(workingUrl)
        if (googleAmpMatch != null) {
            workingUrl = "https://" + googleAmpMatch.groupValues[1]
            wasDeAmped = true
        }

        if (workingUrl.endsWith("/amp", ignoreCase = true) || workingUrl.endsWith("/amp/", ignoreCase = true)) {
            workingUrl = workingUrl.replace(Regex("/amp/?$", RegexOption.IGNORE_CASE), "")
            wasDeAmped = true
        }

        // 2. HTTPS-Only Upgrade
        if (forceHttpsUpgrade && workingUrl.startsWith("http://", ignoreCase = true)) {
            workingUrl = "https://" + workingUrl.substring(7)
            wasHttpsUpgraded = true
        }

        // 3. Strip known tracking query parameters
        try {
            val uri = Uri.parse(workingUrl)
            val queryNames = uri.queryParameterNames
            if (queryNames.isNotEmpty()) {
                val cleanBuilder = uri.buildUpon().clearQuery()
                for (param in queryNames) {
                    val lowerParam = param.lowercase(Locale.US)
                    if (lowerParam in KNOWN_TRACKING_PARAMS || lowerParam.startsWith("utm_")) {
                        strippedParams.add(param)
                    } else if (lowerParam == "amp" || lowerParam == "amp_js_v") {
                        strippedParams.add(param)
                        wasDeAmped = true
                    } else {
                        uri.getQueryParameters(param).forEach { value ->
                            cleanBuilder.appendQueryParameter(param, value)
                        }
                    }
                }
                workingUrl = cleanBuilder.build().toString()
            }
        } catch (_: Exception) {
            // Keep workingUrl if Uri parsing fails on custom schemes
        }

        val domain = try {
            Uri.parse(workingUrl).host ?: "zerotrace.local"
        } catch (_: Exception) {
            "zerotrace.local"
        }

        return UrlSanitizationResult(
            originalUrl = rawUrl,
            sanitizedUrl = workingUrl,
            strippedParams = strippedParams,
            wasDeAmped = wasDeAmped,
            wasHttpsUpgraded = wasHttpsUpgraded,
            farblingFingerprintHash = computeFarblingSeedHash(domain, container)
        )
    }

    /**
     * Computes Brave-style "Farbling" randomized fingerprint seed per (eTLD+1, Container) pair
     * so Canvas, WebGL, and AudioContext readout cannot correlate users across sites.
     */
    fun computeFarblingSeedHash(domain: String, container: BrowserContainerProfile): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val input = "farble::${domain.lowercase(Locale.US)}::${container.id}::zerotrace-ephemeral"
            val bytes = digest.digest(input.toByteArray())
            bytes.take(6).joinToString("") { "%02X".format(it) }
        } catch (_: Exception) {
            "F9A40C2E81B7"
        }
    }
}
