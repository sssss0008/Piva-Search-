package com.example.data

/**
 * Implements Mozilla Firefox (mozilla-firefox/firefox) core search & browser engine architecture:
 *  1. AwesomeBar (Urlbar) Restriction Tokens:
 *     - `*` (Search Pinned Bookmarks/Vault)
 *     - `%` (Search & Switch Open Tabs)
 *     - `#` (Match Page Titles Only)
 *     - `@` (Match Domains/URLs Only)
 *     - `^` (Search Local Room SQLite BM25 Corpus)
 *  2. One-Off `@engine` Search Shortcuts (@wikipedia, @britannica, @commons, @scholar, @github, @archive, @ddg, @news)
 *  3. AwesomeBar Quick Actions (modeled after Firefox UrlbarProviderQuickActions.sys.mjs)
 *  4. Direct URL / Domain Navigation Detection & `about:` Internal Protocol Pages
 *     (about:config, about:protections, about:performance, about:containers, about:robots)
 *  5. Enhanced Tracking Protection (ETP) & Total Cookie Protection (dFPI) Engine
 */
object FirefoxBrowserFeaturesEngine {

    val ONE_OFF_ENGINE_ALIASES: List<AwesomeBarEngineAlias> = listOf(
        AwesomeBarEngineAlias(
            alias = "@wikipedia",
            engineName = "Wikipedia",
            queryPrefixOrOperator = "site:wikipedia.org",
            targetSection = SearchSection.WEBSITES,
            badgeColorHex = 0xFF38BDF8
        ),
        AwesomeBarEngineAlias(
            alias = "@britannica",
            engineName = "Britannica",
            queryPrefixOrOperator = "site:britannica.com",
            targetSection = SearchSection.WEBSITES,
            badgeColorHex = 0xFFF59E0B
        ),
        AwesomeBarEngineAlias(
            alias = "@commons",
            engineName = "Wikimedia Media",
            queryPrefixOrOperator = "!img",
            targetSection = SearchSection.IMAGES,
            badgeColorHex = 0xFF10B981
        ),
        AwesomeBarEngineAlias(
            alias = "@scholar",
            engineName = "Academic DOI",
            queryPrefixOrOperator = "!scholar",
            targetSection = SearchSection.SCHOLAR,
            badgeColorHex = 0xFFA855F7
        ),
        AwesomeBarEngineAlias(
            alias = "@github",
            engineName = "GitHub Code",
            queryPrefixOrOperator = "!gh",
            targetSection = SearchSection.CODE,
            badgeColorHex = 0xFFEC4899
        ),
        AwesomeBarEngineAlias(
            alias = "@archive",
            engineName = "Internet Archive",
            queryPrefixOrOperator = "site:archive.org",
            targetSection = SearchSection.WEBSITES,
            badgeColorHex = 0xFF06B6D4
        ),
        AwesomeBarEngineAlias(
            alias = "@videos",
            engineName = "Open Videos",
            queryPrefixOrOperator = "!vid",
            targetSection = SearchSection.VIDEOS,
            badgeColorHex = 0xFFF43F5E
        ),
        AwesomeBarEngineAlias(
            alias = "@news",
            engineName = "Live News",
            queryPrefixOrOperator = "!news",
            targetSection = SearchSection.NEWS,
            badgeColorHex = 0xFF22C55E
        )
    )

    data class AwesomeBarQuickAction(
        val id: String,
        val label: String,
        val subtitle: String,
        val triggerKeywords: List<String>,
        val actionCommand: String
    )

    val QUICK_ACTIONS: List<AwesomeBarQuickAction> = listOf(
        AwesomeBarQuickAction(
            id = "qa_new_container_tab",
            label = "New Multi-Account Container Tab",
            subtitle = "Open an isolated Zero-Trace, Research, or Work container tab",
            triggerKeywords = listOf("tab", "container", "new", "private", "isolate"),
            actionCommand = "ACTION_OPEN_TABS_DRAWER"
        ),
        AwesomeBarQuickAction(
            id = "qa_etp_shield",
            label = "Inspect ETP Shield & Cookie Protection",
            subtitle = "View blocked trackers, fingerprinters & Total Cookie Protection status",
            triggerKeywords = listOf("shield", "etp", "tracker", "cookie", "privacy", "protect", "about:protections"),
            actionCommand = "ACTION_OPEN_ETP_SHIELD"
        ),
        AwesomeBarQuickAction(
            id = "qa_about_config",
            label = "Open about:config Engine Flags",
            subtitle = "Tune BM25 k1/b math, DoH DNS, HTTPS-Only & Fingerprinting resistance",
            triggerKeywords = listOf("about:config", "config", "flags", "settings", "bm25", "dns", "doh"),
            actionCommand = "ACTION_OPEN_ABOUT_CONFIG"
        ),
        AwesomeBarQuickAction(
            id = "qa_vault_bookmarks",
            label = "Search Pinned Bookmarks & Collections (*)",
            subtitle = "Open local Research Pinboard Vault & SEO Trust Studio",
            triggerKeywords = listOf("bookmark", "vault", "pin", "collection", "*"),
            actionCommand = "ACTION_OPEN_VAULT"
        ),
        AwesomeBarQuickAction(
            id = "qa_fire_purge",
            label = "Purge Ephemeral Session Trace",
            subtitle = "Wipe all in-memory tabs, queries & temporary cache in 1 tap",
            triggerKeywords = listOf("clear", "wipe", "purge", "burn", "reset", "history"),
            actionCommand = "ACTION_PURGE_SESSION"
        )
    )

    data class ParsedAwesomeBarQuery(
        val effectiveSearchQuery: String,
        val restrictionToken: AwesomeBarRestrictionToken?,
        val matchedEngineAlias: AwesomeBarEngineAlias?,
        val directNavigationUrl: String?,
        val aboutPageCommand: String?
    )

    /**
     * Parses raw AwesomeBar input for Firefox restriction tokens (*, %, #, @, ^),
     * one-off @engine aliases, direct URLs, or internal `about:` pages.
     */
    fun parseAwesomeBarInput(rawInput: String): ParsedAwesomeBarQuery {
        var working = rawInput.trim()
        if (working.isEmpty()) {
            return ParsedAwesomeBarQuery(
                effectiveSearchQuery = "",
                restrictionToken = null,
                matchedEngineAlias = null,
                directNavigationUrl = null,
                aboutPageCommand = null
            )
        }

        val lower = working.lowercase()

        // 1. Check Firefox `about:` internal protocol commands
        if (lower.startsWith("about:")) {
            return ParsedAwesomeBarQuery(
                effectiveSearchQuery = working,
                restrictionToken = null,
                matchedEngineAlias = null,
                directNavigationUrl = null,
                aboutPageCommand = lower
            )
        }

        // 2. Check One-Off `@engine` Aliases (e.g., "@wikipedia what is access", "@britannica quantum")
        var matchedAlias: AwesomeBarEngineAlias? = null
        for (alias in ONE_OFF_ENGINE_ALIASES) {
            val regex = Regex("(^|\\s)${Regex.escape(alias.alias)}(?=\\s|$)", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(working)) {
                matchedAlias = alias
                val remainder = working.replace(regex, " ").trim().ifBlank { "what is access" }
                working = "${alias.queryPrefixOrOperator} $remainder".trim()
                break
            }
        }

        // 3. Check Firefox AwesomeBar Restriction Tokens (*, %, #, @, ^)
        var detectedToken: AwesomeBarRestrictionToken? = null
        for (token in AwesomeBarRestrictionToken.entries) {
            if (working.startsWith("${token.symbol} ") || working == token.symbol) {
                detectedToken = token
                working = working.removePrefix(token.symbol).trim()
                break
            } else if (working.endsWith(" ${token.symbol}")) {
                detectedToken = token
                working = working.removeSuffix(token.symbol).trim()
                break
            }
        }

        // Apply token transformation to search directives if needed
        val transformedQuery = when (detectedToken) {
            AwesomeBarRestrictionToken.PAGE_TITLES -> {
                val firstWord = Bm25RankingEngine.extractCoreSubject(working).substringBefore(" ")
                if (firstWord.isNotBlank() && !working.contains("intitle:")) {
                    "intitle:$firstWord $working"
                } else working
            }
            AwesomeBarRestrictionToken.DOMAINS_URLS -> {
                val firstWord = Bm25RankingEngine.extractCoreSubject(working).substringBefore(" ")
                if (firstWord.isNotBlank() && !working.contains("inurl:")) {
                    "inurl:$firstWord $working"
                } else working
            }
            AwesomeBarRestrictionToken.LOCAL_CORPUS -> {
                if (!working.contains("!local")) "!local $working" else working
            }
            else -> working
        }

        // 4. Detect direct URL navigation (e.g. "https://en.wikipedia.org/wiki/Access_control" or "britannica.com")
        val directUrl = if (
            matchedAlias == null &&
            detectedToken == null &&
            !working.contains(" ") &&
            (working.startsWith("https://", ignoreCase = true) ||
                working.startsWith("http://", ignoreCase = true) ||
                working.matches(Regex("^[a-zA-Z0-9-]+\\.(org|com|edu|gov|net|io)(/.*)?$")))
        ) {
            if (working.startsWith("http", ignoreCase = true)) working else "https://$working"
        } else {
            null
        }

        return ParsedAwesomeBarQuery(
            effectiveSearchQuery = transformedQuery.ifBlank { "what is access" },
            restrictionToken = detectedToken,
            matchedEngineAlias = matchedAlias,
            directNavigationUrl = directUrl,
            aboutPageCommand = null
        )
    }

    /**
     * Returns matching Firefox AwesomeBar Quick Actions for the user's current query input.
     */
    fun matchQuickActions(rawQuery: String): List<AwesomeBarQuickAction> {
        val cleaned = rawQuery.trim().lowercase()
        if (cleaned.isEmpty()) return QUICK_ACTIONS.take(3)
        return QUICK_ACTIONS.filter { qa ->
            qa.triggerKeywords.any { kw ->
                kw.contains(cleaned) || cleaned.contains(kw)
            } || qa.label.lowercase().contains(cleaned)
        }.take(3)
    }

    /**
     * Default Firefox `about:config` engine preferences for ZeroTrace Search & Browser.
     */
    fun defaultAboutConfigFlags(): List<AboutConfigFlag> = listOf(
        AboutConfigFlag(
            key = "privacy.trackingprotection.enabled",
            value = "true",
            isBoolean = true,
            boolValue = true,
            category = "Enhanced Tracking Protection (ETP)",
            description = "Blocks cross-site tracking scripts, ad beacons, and analytics pixels inside the in-app reader."
        ),
        AboutConfigFlag(
            key = "privacy.firstparty.isolate",
            value = "true",
            isBoolean = true,
            boolValue = true,
            category = "Total Cookie Protection (dFPI)",
            description = "Isolates session state and requests per container tab and top-level domain."
        ),
        AboutConfigFlag(
            key = "privacy.resistFingerprinting",
            value = "true",
            isBoolean = true,
            boolValue = true,
            category = "Anti-Fingerprinting Guard",
            description = "Normalizes HTTP User-Agent headers and blocks Canvas/WebGL/AudioContext device fingerprinting."
        ),
        AboutConfigFlag(
            key = "dom.security.https_only_mode",
            value = "true",
            isBoolean = true,
            boolValue = true,
            category = "Transport Security",
            description = "Automatically upgrades all outbound search and reader requests to TLS 1.3 HTTPS."
        ),
        AboutConfigFlag(
            key = "network.trr.mode",
            value = "3 (Strict DNS-over-HTTPS)",
            isBoolean = false,
            boolValue = true,
            category = "Trusted Recursive Resolver (DoH)",
            description = "Encrypts DNS resolution metadata to prevent ISP snooping."
        ),
        AboutConfigFlag(
            key = "browser.urlbar.suggest.quicksuggest",
            value = "true",
            isBoolean = true,
            boolValue = true,
            category = "AwesomeBar & Local Trie",
            description = "Enables 0ms local Prefix-Trie & N-gram keyword suggestions + @engine shortcuts in the address bar."
        ),
        AboutConfigFlag(
            key = "zerotrace.bm25.corpus_idf_normalization",
            value = "k1=1.50, b=0.75 (Corpus TF-IDF)",
            isBoolean = false,
            boolValue = true,
            category = "BM25 + PageRank Algorithm",
            description = "Calculates document relevance using true corpus Document Frequency df(t), avgdl, and PageRank backlinks."
        ),
        AboutConfigFlag(
            key = "reader.parse-on-load.enabled",
            value = "true",
            isBoolean = true,
            boolValue = true,
            category = "Firefox Reader View Engine",
            description = "Enables customizable Sepia/Cyber/Daylight/AMOLED reader themes, font sizing, and voice narration."
        )
    )
}
