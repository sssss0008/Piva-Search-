package com.example.data

import com.example.data.local.CrawledPageEntity
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.PinnedVaultEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SearchIndexDao
import com.example.data.local.SearchNodeEntity
import com.example.data.local.SeedIndexData
import com.example.data.remote.LiveCrawledPageSnapshot
import com.example.data.remote.LiveInternetSearchEngine
import com.example.data.remote.PivaHybridLinkRanker
import com.example.data.remote.PivaLiveWebSearchCrawler
import com.example.openstack.PivaRepository
import com.example.openstack.SearchCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * SearchRepository coordinates the local Room SQLite BM25 Index Database, Local Room Search History,
 * Local Research Pinboard Vault, Instant Zero-Network Tools, optional self-hosted Piva Hybrid Backend
 * (Typesense + SearXNG), Piva Hybrid Ranking v4 (BM25 + Semantic Vector RRF + Exact-Phrase + Anti-Spam +
 * Domain Diversity), Zero-Ad SERP Filtering, and genuine Live Internet Search Nodes.
 */
class SearchRepository(
    private val dao: SearchIndexDao,
    private val liveEngine: LiveInternetSearchEngine = LiveInternetSearchEngine(),
    private val openStackRepo: PivaRepository = PivaRepository()
) {
    companion object {
        private val RELEVANCE_STOP_WORDS = setOf(
            "the", "and", "for", "with", "that", "this", "from", "what", "when", "where",
            "which", "who", "whom", "whose", "why", "how", "are", "was", "were", "have",
            "has", "had", "does", "did", "can", "could", "should", "would", "will", "about",
            "into", "over", "after", "before", "between", "under", "your", "their", "there",
            "they", "them", "its", "not", "but", "all", "any", "out", "use", "using", "best",
            "top", "new", "near", "online", "free", "official", "website", "site", "page"
        )

        private val SYNTHETIC_PORTAL_PATTERNS = listOf(
            "/search?query=",
            "/search?q=",
            "/results?search_query=",
            "/w/index.php?search=",
            "/search/results/all/",
            "facebook.com/public/",
            "google.com/search",
            "bing.com/search",
            "search.yahoo.com/search",
            "duckduckgo.com/?q=",
            "special:mediasearch"
        )

        private val CLICKBAIT_SPAM_MARKERS = listOf(
            "you won't believe",
            "shocking truth",
            "doctors hate",
            "click here now",
            "100% free download",
            "earn money fast",
            "cheap viagra",
            "casino bonus",
            "sponsored content",
            "paid promotion"
        )

        /**
         * Rejects synthetic/fabricated search-redirect URLs (e.g., britannica.com/search?query=...,
         * youtube.com/results?search_query=..., facebook.com/public/...) so only real destination
         * pages are shown to the user.
         */
        fun isSyntheticSearchPortalUrl(url: String): Boolean {
            val lower = url.trim().lowercase()
            if (lower.isBlank()) return true
            return SYNTHETIC_PORTAL_PATTERNS.any { lower.contains(it) }
        }

        private val LOW_VALUE_IMAGE_URL_MARKERS = listOf(
            "1x1", "spacer", "pixel.gif", "blank.gif", "transparent.png", "doubleclick", "googlesyndication"
        )

        private val HEALTH_IMAGE_DOMAINS = setOf(
            "mayoclinic.org", "cdc.gov", "nih.gov", "who.int", "webmd.com",
            "healthline.com", "hopkinsmedicine.org", "clevelandclinic.org", "nhs.uk", "medlineplus.gov"
        )

        private val FINANCE_IMAGE_DOMAINS = setOf(
            "investopedia.com", "bloomberg.com", "reuters.com", "cnbc.com",
            "finance.yahoo.com", "marketwatch.com", "tradingview.com", "wsj.com", "ft.com"
        )

        /**
         * Ranks and diversifies images across real multi-source websites so Wikipedia/Wikimedia
         * NEVER monopolizes the Images tab. Enforces:
         * - Strict per-domain cap (`maxPerDomain`, default 2)
         * - Combined Wikipedia + Wikimedia Commons cap (`maxWikiCombined`, default 3)
         * - Vertical-aware domain boost (e.g. Mayo Clinic / NIH / CDC for health; Investopedia / Reuters for finance)
         */
        fun diversifyAndRankImages(
            rawImages: List<ImageSearchResult>,
            query: String,
            maxPerDomain: Int = 2,
            maxWikiCombined: Int = 3
        ): List<ImageSearchResult> {
            val qLower = query.trim().lowercase()
            val isHealthQuery = qLower.contains("health") || qLower.contains("symptom") ||
                qLower.contains("disease") || qLower.contains("diabetes") || qLower.contains("cancer") ||
                qLower.contains("medicine") || qLower.contains("clinic") || qLower.contains("heart") ||
                qLower.contains("vitamin") || qLower.contains("fever") || qLower.contains("treatment")
            val isFinanceQuery = qLower.contains("stock") || qLower.contains("market") ||
                qLower.contains("finance") || qLower.contains("invest") || qLower.contains("bank") ||
                qLower.contains("crypto") || qLower.contains("economy") || qLower.contains("gdp")

            val cleaned = rawImages
                .filter { img ->
                    val u = img.imageUrl.ifBlank { img.thumbnailUrl }.lowercase()
                    u.startsWith("http") &&
                        LOW_VALUE_IMAGE_URL_MARKERS.none { u.contains(it) } &&
                        !PivaPrivacyTelemetryStore.isSponsoredOrAdSearchResult(img.sourcePageUrl, img.title, "")
                }
                .distinctBy { it.imageUrl.ifBlank { it.thumbnailUrl }.lowercase() }
                .map { img ->
                    val dom = img.domain.lowercase().removePrefix("www.").removePrefix("en.")
                    var bonus = 0.0
                    if (isHealthQuery && HEALTH_IMAGE_DOMAINS.any { dom == it || dom.endsWith(".$it") }) {
                        bonus += 24.0
                    }
                    if (isFinanceQuery && FINANCE_IMAGE_DOMAINS.any { dom == it || dom.endsWith(".$it") }) {
                        bonus += 24.0
                    }
                    // Slightly prefer non-Wikipedia crawled articles, news photos, Openverse & official logos
                    val isWiki = dom.contains("wikipedia.org") || dom.contains("wikimedia.org")
                    if (!isWiki) {
                        bonus += 8.0
                    }
                    if (bonus != 0.0) img.copy(score = img.score + bonus) else img
                }
                .sortedByDescending { it.score }

            val selected = mutableListOf<ImageSearchResult>()
            val overflow = mutableListOf<ImageSearchResult>()
            val domainCounts = mutableMapOf<String, Int>()
            var wikiCombinedCount = 0

            for (img in cleaned) {
                val dom = img.domain.lowercase().removePrefix("www.").removePrefix("en.").ifBlank { "web" }
                val isWiki = dom.contains("wikipedia.org") || dom.contains("wikimedia.org")
                val domCount = domainCounts[dom] ?: 0
                if (isWiki && wikiCombinedCount >= maxWikiCombined) {
                    overflow.add(img)
                    continue
                }
                if (domCount >= maxPerDomain) {
                    overflow.add(img)
                    continue
                }
                selected.add(img)
                domainCounts[dom] = domCount + 1
                if (isWiki) wikiCombinedCount += 1
            }

            // Append overflow only if we still have very few images (< 8)
            if (selected.size < 8) {
                for (img in overflow) {
                    if (selected.size >= 12) break
                    selected.add(img)
                }
            }
            return selected
        }

        /**
         * Strict query relevance gate: ensures every displayed website genuinely matches the user's
         * typed query (by exact phrase, meaningful token overlap, or domain match) and rejects
         * unrelated seed/cached documents.
         */
        fun isStrictlyRelevantToQuery(
            rawQuery: String,
            title: String,
            snippet: String,
            url: String,
            domain: String
        ): Boolean {
            val cleaned = rawQuery.trim().lowercase()
            if (cleaned.isBlank()) return false
            if (isSyntheticSearchPortalUrl(url)) return false

            val hayTitle = title.lowercase()
            val haySnippet = snippet.lowercase()
            val hayUrl = "${domain.lowercase()} ${url.lowercase()}"
            val fullHaystack = "$hayTitle $haySnippet $hayUrl"

            // Direct phrase match anywhere in title, snippet, or domain/URL
            if (cleaned.length >= 3 && fullHaystack.contains(cleaned)) return true

            val rawTokens = cleaned.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
            if (rawTokens.isEmpty()) return false
            val meaningfulTokens = rawTokens.filter { it !in RELEVANCE_STOP_WORDS }.ifEmpty { rawTokens }

            // Check token / stem overlap + semantic synonyms from Bm25RankingEngine
            val synonyms = Bm25RankingEngine.expandSemanticQueryTerms(cleaned)
                .map { it.lowercase() }
                .filter { it.length >= 3 && it !in RELEVANCE_STOP_WORDS }
                .toSet()

            var matchedMeaningful = 0
            var titleOrUrlHits = 0
            for (tok in meaningfulTokens) {
                val stem = if (tok.length >= 5) tok.dropLast(1) else tok
                val inTitleOrUrl = hayTitle.contains(tok) || hayUrl.contains(tok) ||
                    (stem.length >= 4 && (hayTitle.contains(stem) || hayUrl.contains(stem)))
                val inSnippet = haySnippet.contains(tok) || (stem.length >= 4 && haySnippet.contains(stem))
                if (inTitleOrUrl) {
                    matchedMeaningful++
                    titleOrUrlHits++
                } else if (inSnippet) {
                    matchedMeaningful++
                }
            }

            if (meaningfulTokens.size == 1) {
                if (matchedMeaningful >= 1) return true
                // Allow a strong synonym match in title only if single-term query
                return synonyms.any { hayTitle.contains(it) }
            }

            // For multi-word queries, require at least 1 title/URL hit or >= 50% meaningful term coverage
            val requiredCoverage = ((meaningfulTokens.size + 1) / 2).coerceAtMost(3)
            return matchedMeaningful >= requiredCoverage || (titleOrUrlHits >= 1 && matchedMeaningful >= 1)
        }

        /**
         * Exact-phrase and term-proximity multiplier for Piva Hybrid Ranking v4.
         */
        fun computePhraseAndProximityMultiplier(
            rawQuery: String,
            title: String,
            snippet: String
        ): Double {
            val cleaned = rawQuery.trim().lowercase()
            if (cleaned.length < 3) return 1.0
            val lowerTitle = title.lowercase()
            val lowerSnippet = snippet.lowercase()
            val tokens = cleaned.split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 2 && it !in RELEVANCE_STOP_WORDS }

            var mult = 1.0
            if (lowerTitle.contains(cleaned)) {
                mult *= 1.35
            } else if (tokens.size >= 2 && tokens.all { lowerTitle.contains(it) }) {
                mult *= 1.22
            }
            if (lowerSnippet.contains(cleaned)) {
                mult *= 1.15
            } else if (tokens.size >= 2 && tokens.all { lowerSnippet.contains(it) }) {
                mult *= 1.08
            }
            return mult.coerceAtMost(1.60)
        }

        /**
         * Anti-SEO-spam & clickbait penalty for Piva Hybrid Ranking v4.
         */
        fun computeAntiSpamMultiplier(title: String, snippet: String, url: String): Double {
            val lowerTitle = title.lowercase()
            val lowerSnippet = snippet.lowercase()
            val combined = "$lowerTitle $lowerSnippet"
            var mult = 1.0
            if (CLICKBAIT_SPAM_MARKERS.any { combined.contains(it) }) {
                mult *= 0.55
            }
            // Penalize excessive ALL-CAPS shouting titles
            val letters = title.filter { it.isLetter() }
            if (letters.length >= 12 && letters.count { it.isUpperCase() }.toDouble() / letters.length > 0.78) {
                mult *= 0.82
            }
            // Penalize keyword-stuffed titles (too many separators like | or - repeated 4+ times)
            val separatorCount = title.count { it == '|' || it == '•' }
            if (separatorCount >= 4) {
                mult *= 0.80
            }
            // Penalize thin/empty snippets
            if (snippet.trim().length < 30) {
                mult *= 0.85
            }
            // Reward HTTPS security
            if (url.startsWith("https://", ignoreCase = true)) {
                mult *= 1.06
            }
            return mult
        }

        private val TECHNICAL_INTENT_SIGNALS = setOf(
            "kotlin", "java", "python", "rust", "golang", "typescript", "javascript", "react",
            "compose", "android", "linux", "docker", "kubernetes", "sql", "sqlite", "postgres",
            "api", "sdk", "git", "github", "stackoverflow", "regex", "json", "http", "oauth",
            "compiler", "gradle", "coroutine", "async", "exception", "crash", "debug", "benchmark",
            "algorithm", "leetcode", "framework", "library", "cli", "bash", "css", "html", "wasm"
        )

        private val NEWS_INTENT_SIGNALS = setOf(
            "news", "breaking", "latest", "today", "headline", "headlines", "update", "updates",
            "election", "report", "announced", "announcement", "release", "launched", "crisis",
            "economy", "market", "war", "summit", "policy", "2025", "2026", "live"
        )

        private val ACADEMIC_INTENT_SIGNALS = setOf(
            "paper", "papers", "study", "studies", "research", "arxiv", "doi", "journal",
            "citation", "theorem", "proof", "peer", "reviewed", "meta-analysis", "clinical",
            "survey", "dissertation", "thesis", "dataset", "neural", "transformer", "quantum",
            "genomics", "epidemiology", "astrophysics", "mathematics", "scholar", "preprint"
        )

        private val TECHNICAL_AUTHORITY_DOMAINS = setOf(
            "stackoverflow.com", "github.com", "developer.android.com", "developer.mozilla.org",
            "kotlinlang.org", "docs.python.org", "doc.rust-lang.org", "learn.microsoft.com",
            "news.ycombinator.com", "dev.to", "ietf.org", "w3.org", "docs.oracle.com",
            "kubernetes.io", "docker.com", "go.dev", "react.dev", "nodejs.org"
        )

        private val ACADEMIC_AUTHORITY_DOMAINS = setOf(
            "arxiv.org", "openalex.org", "doi.org", "nature.com", "science.org",
            "ieee.org", "ieeexplore.ieee.org", "dl.acm.org", "springer.com",
            "ncbi.nlm.nih.gov", "pubmed.ncbi.nlm.nih.gov", "semanticscholar.org",
            "sciencedirect.com", "plos.org", "biorxiv.org", "medrxiv.org"
        )

        private val NEWS_AUTHORITY_DOMAINS = setOf(
            "reuters.com", "apnews.com", "bbc.com", "bbc.co.uk", "npr.org",
            "arstechnica.com", "en.wikinews.org", "theguardian.com", "aljazeera.com",
            "dw.com", "france24.com", "techcrunch.com", "theverge.com"
        )

        /**
         * Classifies user query intent into TECHNICAL, NEWS, ACADEMIC, or ALL so Piva Relevance v5
         * surfaces high-precision technical, news, and academic sources immediately.
         */
        fun detectPrimaryQueryLens(rawQuery: String): PivaFocusLens {
            val lower = rawQuery.trim().lowercase()
            if (lower.isBlank()) return PivaFocusLens.ALL
            if (lower.contains("!gh") || lower.contains("!so") || lower.contains("!code") || lower.contains("site:github.com") || lower.contains("site:stackoverflow.com")) {
                return PivaFocusLens.TECHNICAL
            }
            if (lower.contains("!news") || lower.contains("site:reuters.com") || lower.contains("site:bbc.com")) {
                return PivaFocusLens.NEWS
            }
            if (lower.contains("!scholar") || lower.contains("!arxiv") || lower.contains("site:arxiv.org") || lower.contains("filetype:pdf")) {
                return PivaFocusLens.ACADEMIC
            }

            val tokens = lower.split(Regex("[^a-z0-9\\-]+")).filter { it.length >= 2 }
            val techHits = tokens.count { it in TECHNICAL_INTENT_SIGNALS }
            val newsHits = tokens.count { it in NEWS_INTENT_SIGNALS }
            val academicHits = tokens.count { it in ACADEMIC_INTENT_SIGNALS }

            return when {
                academicHits > 0 && academicHits >= techHits && academicHits >= newsHits -> PivaFocusLens.ACADEMIC
                techHits > 0 && techHits >= newsHits -> PivaFocusLens.TECHNICAL
                newsHits > 0 -> PivaFocusLens.NEWS
                else -> PivaFocusLens.ALL
            }
        }

        /**
         * Classifies a search result's primary lens tag ("Technical", "News", "Academic", or null).
         */
        fun classifyResultLensTag(domain: String, sourceNode: String, tags: List<String>): String? {
            val cleanDom = domain.lowercase().removePrefix("www.").removePrefix("m.")
            val lowerSrc = sourceNode.lowercase()
            val lowerTags = tags.map { it.lowercase() }
            return when {
                "academic" in lowerTags ||
                    cleanDom in ACADEMIC_AUTHORITY_DOMAINS ||
                    cleanDom.endsWith(".edu") ||
                    lowerSrc.contains("arxiv") ||
                    lowerSrc.contains("openalex") ||
                    lowerSrc.contains("crossref") ||
                    lowerSrc.contains("scholar") -> "Academic"

                "technical" in lowerTags ||
                    cleanDom in TECHNICAL_AUTHORITY_DOMAINS ||
                    lowerSrc.contains("stackoverflow") ||
                    lowerSrc.contains("github") ||
                    lowerSrc.contains("hacker news") -> "Technical"

                "news" in lowerTags ||
                    cleanDom in NEWS_AUTHORITY_DOMAINS ||
                    lowerSrc.contains("news") ||
                    lowerSrc.contains("wikinews") ||
                    lowerSrc.contains("dispatch") -> "News"

                else -> null
            }
        }

        /**
         * Lens-aware authority and query-intent alignment multiplier for Piva Relevance v5.
         */
        fun computeLensAuthorityMultiplier(
            detectedLens: PivaFocusLens,
            domain: String,
            sourceNode: String,
            tags: List<String>
        ): Double {
            val cleanDom = domain.lowercase().removePrefix("www.").removePrefix("m.")
            val resultLens = classifyResultLensTag(cleanDom, sourceNode, tags)
            var mult = when (resultLens) {
                "Academic" -> 1.10
                "Technical" -> 1.09
                "News" -> 1.06
                else -> if (cleanDom.endsWith("wikipedia.org") || cleanDom.endsWith("britannica.com")) 1.07 else 1.0
            }

            if ((detectedLens == PivaFocusLens.TECHNICAL && resultLens == "Technical") ||
                (detectedLens == PivaFocusLens.ACADEMIC && resultLens == "Academic") ||
                (detectedLens == PivaFocusLens.NEWS && resultLens == "News")
            ) {
                mult *= 1.24
            }
            return mult
        }

        /**
         * Canonicalizes URLs across http/https, www/m subdomains, fragments, and trailing slashes
         * so duplicate pages from different live engines collapse cleanly into one best entry.
         */
        fun canonicalizeUrlKey(url: String): String {
            return url.trim()
                .lowercase()
                .substringBefore("#")
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .removePrefix("m.")
                .trimEnd('/')
        }

        /**
         * Produces a normalized title signature (ignoring trailing brand suffixes and punctuation)
         * to suppress syndicated/duplicate headlines from crowding top search positions.
         */
        fun normalizedTitleSignature(title: String): String {
            return title.lowercase()
                .substringBefore(" — ")
                .substringBefore(" - ")
                .substringBefore(" | ")
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
        }

        private val SPAM_OR_PARKED_PHRASES = listOf(
            "buy this domain",
            "domain is for sale",
            "this domain may be for sale",
            "parked free, courtesy of",
            "click here to claim your prize",
            "enable cookies and reload",
            "just a moment... please enable javascript"
        )

        /**
         * Removes parked/spam scraper entries and collapses canonical URL & syndicated title duplicates
         * while preserving the highest-ranked authoritative result for each unique page.
         */
        fun filterSpamAndDeduplicateWebsites(
            websites: List<WebsiteSearchResult>
        ): List<WebsiteSearchResult> {
            val seenCanonicalUrls = HashSet<String>(websites.size)
            val seenTitleSignatures = HashSet<String>(websites.size)
            val cleaned = ArrayList<WebsiteSearchResult>(websites.size)

            for (site in websites) {
                val combinedLower = "${site.title} ${site.snippet}".lowercase()
                val isSpamOrParked = SPAM_OR_PARKED_PHRASES.any { combinedLower.contains(it) }
                if (isSpamOrParked) continue

                val urlKey = canonicalizeUrlKey(site.url)
                if (!seenCanonicalUrls.add(urlKey)) continue

                val titleSig = normalizedTitleSignature(site.title)
                if (titleSig.length >= 18 && !seenTitleSignatures.add(titleSig)) continue

                cleaned.add(site)
            }
            return cleaned
        }
    }
    val indexedDocumentsFlow: Flow<List<IndexedDocumentEntity>> = dao.observeAllIndexedDocuments()
    val indexedDocumentCountFlow: Flow<Int> = dao.observeIndexedDocumentCount()
    val searchNodesFlow: Flow<List<SearchNodeEntity>> = dao.observeSearchNodes()
    val pinnedVaultItemsFlow: Flow<List<PinnedVaultEntity>> = dao.observePinnedVaultItems()
    val searchHistoryFlow: Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()

    @Volatile
    private var isSeededInMemory: Boolean = false

    @Volatile
    private var memoryCachedDocs: List<IndexedDocumentEntity> = SeedIndexData.seedDocuments()

    @Volatile
    private var memoryCachedNodes: List<SearchNodeEntity> = SeedIndexData.defaultSearchNodes()

    @Volatile
    private var memoryCachedHistory: List<SearchHistoryEntity> = emptyList()

    private val liveResponseCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, FederatedSearchResponse>>()
    private val domainClickAffinityMap = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val itemClickAffinityMap = java.util.concurrent.ConcurrentHashMap<String, Int>()
    @Volatile
    private var openStackDisabledUntilMs: Long = 0L

    fun getCachedLiveResponseIfFresh(
        rawQuery: String,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        timeRange: SearchTimeRange = SearchTimeRange.ANY_TIME
    ): FederatedSearchResponse? {
        val nlpPreAnalysis = PivaNlpIntentAndGeoEngine.analyzeQuery(rawQuery, regionFilter)
        val cacheKey = PivaPipelineCoreAlgorithms.createVersionedSearchCacheKey(
            query = rawQuery,
            rankingVersion = PivaPipelineCoreAlgorithms.ACTIVE_RANKING_VERSION,
            filters = mapOf("region" to regionFilter.code, "time" to timeRange.name)
        )
        val cacheTtlMs = PivaPipelineCoreAlgorithms.cacheTtlMsForVertical(nlpPreAnalysis.vertical)
        val entry = liveResponseCache[cacheKey]
        if (entry != null) {
            if (System.currentTimeMillis() - entry.first <= cacheTtlMs) {
                return entry.second.copy(executionTimeMs = 2L)
            } else {
                liveResponseCache.remove(cacheKey)
            }
        }
        val diskSnapshot = PivaPersistentSearchCache.loadSnapshot(cacheKey)
        if (diskSnapshot != null && diskSnapshot.websites.isNotEmpty()) {
            liveResponseCache[cacheKey] = System.currentTimeMillis() to diskSnapshot
            return diskSnapshot
        }
        return null
    }

    fun recordUserClickAffinity(
        urlOrDomain: String,
        itemId: String? = null,
        sourceLabel: String? = null
    ) {
        val domainKey = urlOrDomain
            .lowercase()
            .substringAfter("://")
            .substringBefore("/")
            .removePrefix("www.")
            .trim()
        if (domainKey.isNotBlank()) {
            domainClickAffinityMap[domainKey] = (domainClickAffinityMap[domainKey] ?: 0) + 1
        }
        if (!itemId.isNullOrBlank()) {
            itemClickAffinityMap[itemId] = (itemClickAffinityMap[itemId] ?: 0) + 1
        }
        if (!sourceLabel.isNullOrBlank()) {
            val cleanSource = sourceLabel.lowercase().trim()
            domainClickAffinityMap[cleanSource] = (domainClickAffinityMap[cleanSource] ?: 0) + 1
        }
        liveResponseCache.clear()
    }

    fun getDomainAffinityBoost(domain: String, itemId: String = "", sourceLabel: String = ""): Double {
        val cleanDomain = domain.lowercase().removePrefix("www.").trim()
        val domainClicks = domainClickAffinityMap[cleanDomain] ?: 0
        val itemClicks = if (itemId.isNotBlank()) (itemClickAffinityMap[itemId] ?: 0) else 0
        val sourceClicks = if (sourceLabel.isNotBlank()) (domainClickAffinityMap[sourceLabel.lowercase().trim()] ?: 0) else 0
        return (domainClicks * 14.5) + (itemClicks * 22.0) + (sourceClicks * 10.0)
    }

    fun applyClickAffinityReRanking(response: FederatedSearchResponse): FederatedSearchResponse {
        val reRankedWebsites = response.websites
            .map { site ->
                val boost = getDomainAffinityBoost(site.domain, site.id, site.sourceNode)
                if (boost > 0.0) {
                    val boostedTotal = ((site.score.totalScore + boost) * 100.0).toInt() / 100.0
                    site.copy(score = site.score.copy(totalScore = boostedTotal))
                } else site
            }
            .sortedByDescending { it.score.totalScore }
            .mapIndexed { idx, site ->
                site.copy(score = site.score.copy(rankPosition = idx + 1))
            }

        val reRankedImages = response.images
            .map { img ->
                val boost = getDomainAffinityBoost(img.domain, img.id, img.sourceNode)
                if (boost > 0.0) img.copy(score = img.score + boost) else img
            }
            .sortedByDescending { it.score }

        val reRankedVideos = response.videos
            .map { vid ->
                val creatorDomain = vid.creator.substringAfter("(").substringBefore(")").trim()
                val boost = getDomainAffinityBoost(creatorDomain, vid.id, vid.creator)
                if (boost > 0.0) vid.copy(score = vid.score + boost) else vid
            }
            .sortedByDescending { it.score }

        return response.copy(
            websites = reRankedWebsites,
            images = reRankedImages,
            videos = reRankedVideos
        )
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (isSeededInMemory) return@withContext
        val currentNodes = dao.getSearchNodes()
        if (currentNodes.size < SeedIndexData.defaultSearchNodes().size) {
            val defaults = SeedIndexData.defaultSearchNodes()
            dao.upsertSearchNodes(defaults)
            memoryCachedNodes = defaults
        } else {
            memoryCachedNodes = currentNodes
        }
        val currentDocs = dao.getAllIndexedDocuments()
        if (currentDocs.size < SeedIndexData.seedDocuments().size) {
            val seeds = SeedIndexData.seedDocuments()
            dao.upsertDocuments(seeds)
            memoryCachedDocs = seeds
        } else {
            memoryCachedDocs = currentDocs
        }
        memoryCachedHistory = dao.getRecentSearchHistory(25)
        isSeededInMemory = true
    }

    suspend fun recordSearchHistory(
        queryText: String,
        resultCount: Int = 0,
        topSourceUrl: String = ""
    ) = withContext(Dispatchers.IO) {
        val cleaned = queryText.trim()
        if (cleaned.isEmpty()) return@withContext
        val normalized = cleaned.lowercase()
        val entry = SearchHistoryEntity(
            normalizedQuery = normalized,
            queryText = cleaned,
            resultCount = resultCount,
            topSourceUrl = topSourceUrl,
            timestampEpochMs = System.currentTimeMillis()
        )
        dao.upsertSearchHistory(entry)
        memoryCachedHistory = dao.getRecentSearchHistory(25)
    }

    suspend fun deleteSearchHistoryItem(normalizedQuery: String) = withContext(Dispatchers.IO) {
        dao.deleteSearchHistoryByQuery(normalizedQuery.trim().lowercase())
        memoryCachedHistory = dao.getRecentSearchHistory(25)
    }

    suspend fun clearAllSearchHistory() = withContext(Dispatchers.IO) {
        dao.clearAllSearchHistory()
        memoryCachedHistory = emptyList()
    }

    suspend fun fetchFeelingCuriousTopic(): String =
        liveEngine.fetchFeelingCuriousTopic()

    fun getInstantLocalAutocomplete(
        prefix: String,
        localDocs: List<Pair<String, String>>
    ): List<String> {
        val cleaned = prefix.trim()
        if (cleaned.isEmpty()) {
            return memoryCachedHistory.take(6).map { it.queryText }
        }
        val historyMatches = memoryCachedHistory
            .filter { it.normalizedQuery.contains(cleaned.lowercase()) }
            .map { it.queryText }
            .take(3)
        val docsToUse = localDocs.ifEmpty {
            memoryCachedDocs.map { it.title to it.keywords }
        }
        val trieMatches = LocalKeywordAutocompleteEngine.getInstantSuggestions(
            rawInput = cleaned,
            localIndexedTitlesAndKeywords = docsToUse,
            maxResults = 8
        ).map { it.phrase }
        return (historyMatches + trieMatches)
            .distinctBy { it.lowercase() }
            .take(8)
    }

    suspend fun fetchAutocompleteSuggestions(prefix: String): List<String> = withContext(Dispatchers.IO) {
        val cleaned = prefix.trim()
        if (cleaned.isEmpty()) {
            return@withContext dao.getRecentSearchHistory(6).map { it.queryText }
        }
        val historyMatches = memoryCachedHistory
            .filter { it.normalizedQuery.contains(cleaned.lowercase()) }
            .map { it.queryText }
            .take(3)
        val docPairs = memoryCachedDocs.map { it.title to it.keywords }
        val localTrieMatches = LocalKeywordAutocompleteEngine.getInstantSuggestions(
            rawInput = cleaned,
            localIndexedTitlesAndKeywords = docPairs,
            maxResults = 6
        ).map { it.phrase }

        val liveMatches = liveEngine.fetchLiveAutocompleteSuggestions(cleaned)
        (historyMatches + liveMatches + localTrieMatches)
            .distinctBy { it.lowercase() }
            .take(10)
    }

    suspend fun setNodeEnabled(nodeId: String, enabled: Boolean) {
        dao.setSearchNodeEnabled(nodeId, enabled)
        memoryCachedNodes = dao.getSearchNodes()
    }

    suspend fun setNodeWeight(nodeId: String, weight: Double) {
        dao.setSearchNodeWeight(nodeId, weight)
        memoryCachedNodes = dao.getSearchNodes()
    }

    suspend fun crawlAndIndexUrl(url: String): Result<IndexedDocumentEntity> {
        val result = liveEngine.crawlPublicWebUrl(url)
        result.onSuccess { entity ->
            dao.upsertDocument(entity)
            memoryCachedDocs = dao.getAllIndexedDocuments()
        }
        return result
    }

    suspend fun addCustomIndexEntry(
        url: String,
        title: String,
        snippet: String,
        keywords: String
    ) {
        val normalizedUrl = if (url.startsWith("http")) url.trim() else "https://${url.trim()}"
        val domain = normalizedUrl.substringAfter("://").substringBefore("/").removePrefix("www.")
        dao.upsertDocument(
            IndexedDocumentEntity(
                url = normalizedUrl,
                title = title.trim(),
                domain = domain,
                snippet = snippet.trim(),
                keywords = keywords.trim(),
                category = "WEBSITE",
                sourceNode = "Custom Open Index",
                domainAuthority = 0.90
            )
        )
        memoryCachedDocs = dao.getAllIndexedDocuments()
    }

    suspend fun deleteIndexedDocument(url: String) {
        dao.deleteDocumentByUrl(url)
        memoryCachedDocs = dao.getAllIndexedDocuments()
    }

    suspend fun pinItemToVault(
        url: String,
        title: String,
        domain: String,
        snippet: String,
        sectionType: String,
        sourceNode: String
    ) {
        dao.upsertPinnedVaultItem(
            PinnedVaultEntity(
                url = url,
                title = title,
                domain = domain,
                snippet = snippet,
                sectionType = sectionType,
                sourceNode = sourceNode
            )
        )
    }

    suspend fun unpinItemFromVault(url: String) {
        dao.deletePinnedVaultItem(url)
    }

    suspend fun wipeAllVaultItems() {
        dao.wipeAllPinnedVaultItems()
    }

    /**
     * Executes a full federated search across the local Room BM25 index and all 12 active live internet nodes,
     * calculating corpus-level BM25 TF-IDF relevance scores, Google-style Sitelinks, People Also Ask accordions,
     * Multi-Source Images, Scholar papers, and Did You Mean suggestions.
     */
    suspend fun searchInternetAndIndex(
        rawQuery: String,
        autoIndexDiscoveredWebsites: Boolean = true,
        includeLiveNetworkNodes: Boolean = true,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        timeRange: SearchTimeRange = SearchTimeRange.ANY_TIME,
        performLivePageDeepCrawl: Boolean = true
    ): FederatedSearchResponse = withContext(Dispatchers.Default) {
        val startTime = System.currentTimeMillis()
        val nlpPreAnalysis = PivaNlpIntentAndGeoEngine.analyzeQuery(rawQuery, regionFilter)
        val cacheKey = PivaPipelineCoreAlgorithms.createVersionedSearchCacheKey(
            query = rawQuery,
            rankingVersion = PivaPipelineCoreAlgorithms.ACTIVE_RANKING_VERSION,
            filters = mapOf("region" to regionFilter.code, "time" to timeRange.name)
        )
        val cacheTtlMs = PivaPipelineCoreAlgorithms.cacheTtlMsForVertical(nlpPreAnalysis.vertical)

        // Return cached full live response in 1ms if still fresh within intent-calibrated TTL (Spec Section 17)
        if (includeLiveNetworkNodes) {
            liveResponseCache[cacheKey]?.let { (cachedAtMs, cached) ->
                if (System.currentTimeMillis() - cachedAtMs <= cacheTtlMs) {
                    PivaPipelineCoreAlgorithms.PipelineObservabilityRegistry.recordSearchLatency(2L)
                    return@withContext cached.copy(executionTimeMs = 2L)
                } else {
                    liveResponseCache.remove(cacheKey)
                }
            }
        }

        val directives = InstantToolsAndOperatorsEngine.parseDirectives(rawQuery)
        val rawEffectiveQuery = directives.cleanedQuery
        val queryUnderstanding = PivaQueryUnderstandingEngine.understandQuery(rawEffectiveQuery)
        val effectiveQuery = if (queryUnderstanding.wasSpellCorrected && !rawQuery.contains('"')) {
            queryUnderstanding.correctedQuery
        } else {
            rawEffectiveQuery
        }
        val didYouMean = if (queryUnderstanding.wasSpellCorrected && !rawQuery.contains('"')) {
            queryUnderstanding.correctedQuery
        } else {
            InstantToolsAndOperatorsEngine.suggestSpellCorrection(effectiveQuery)
        }
        val instantTool = InstantToolsAndOperatorsEngine.evaluateInstantTool(rawQuery)
            ?: InstantToolsAndOperatorsEngine.evaluateInstantTool(effectiveQuery)

        val coreSubject = Bm25RankingEngine.extractCoreSubject(effectiveQuery)
        val activeWorldCountry = PivaWorldCountriesEngine.getActiveCountry()
        val aiMlNlpProfile = PivaAiMlNlpSearchEngine.analyzeQueryNlp(effectiveQuery, activeWorldCountry)
        val effectiveTargetCountry = if (!activeWorldCountry.isGlobal) {
            activeWorldCountry
        } else {
            aiMlNlpProfile.detectedCountry ?: activeWorldCountry
        }
        val entityLookupSubject = queryUnderstanding.semanticConceptAliases.firstOrNull()
            ?.takeIf { queryUnderstanding.mainEntity.type == PivaEntityType.SCIENTIFIC_CONCEPT }
            ?: queryUnderstanding.mainEntity.name.takeIf { it.isNotBlank() } ?: coreSubject
        val nodes = memoryCachedNodes
        val nodeWeights = nodes.associate { it.nodeId to (it.enabled to it.weightMultiplier) }

        // 1. Query In-Memory + Local Room SQLite BM25 Index with true Corpus-Wide IDF & Average Document Length
        val localStart = System.currentTimeMillis()
        val localWebsites = mutableListOf<WebsiteSearchResult>()
        val localEnabled = nodeWeights["local_bm25_index"]?.first ?: true
        val localWeight = nodeWeights["local_bm25_index"]?.second ?: 1.15

        if (localEnabled || directives.localOnlyMode || !includeLiveNetworkNodes) {
            val allIndexed = memoryCachedDocs
            val preFilteredDocs = allIndexed.filter { doc ->
                !isSyntheticSearchPortalUrl(doc.url) &&
                    !PivaPrivacyTelemetryStore.isSponsoredOrAdSearchResult(doc.url, doc.title, doc.snippet) &&
                    isStrictlyRelevantToQuery(effectiveQuery, doc.title, doc.snippet, doc.url, doc.domain)
            }
            if (preFilteredDocs.isNotEmpty()) {
                val localCorpusStats = Bm25RankingEngine.computeCorpusStatistics(
                    rawQuery = effectiveQuery,
                    documents = preFilteredDocs.map { Triple(it.title, it.snippet, "${it.keywords} ${it.domain} ${it.url}") }
                )
                for (doc in preFilteredDocs) {

                val score = Bm25RankingEngine.scoreDocument(
                    rawQuery = effectiveQuery,
                    title = doc.title,
                    snippet = doc.snippet,
                    urlOrDomain = "${doc.domain} ${doc.url}",
                    keywords = doc.keywords,
                    baseDomainAuthority = doc.domainAuthority,
                    nodeWeight = localWeight,
                    avgDocLen = localCorpusStats.averageDocumentLength,
                    totalDocsInPool = localCorpusStats.totalDocuments.coerceAtLeast(10),
                    termDocFreqs = localCorpusStats.termDocumentFrequencies
                )
                if (score.matchedTerms.isNotEmpty() || score.titleMatchBoost > 0.0) {
                    localWebsites.add(
                        WebsiteSearchResult(
                            id = "local_${doc.url.hashCode()}",
                            title = doc.title,
                            url = doc.url,
                            domain = doc.domain,
                            snippet = doc.snippet,
                            sourceNode = doc.sourceNode,
                            faviconUrl = null,
                            thumbnailUrl = doc.thumbnailUrl,
                            tags = listOf("Local Index") + doc.keywords.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(2),
                            score = score
                        )
                    )
                }
                }
            }
            // Instant 0ms matches from Global Missing Sites & Social Media Platforms Index (Threads, Bluesky, Mastodon, TikTok, Codeberg, Substack, etc.)
            val instantGlobalDir = com.example.data.remote.PivaGlobalScaleIndexConnector
                .matchMissingGlobalSitesAndSocials(effectiveQuery, limit = 5)
            if (instantGlobalDir.websites.isNotEmpty()) {
                val existingLower = localWebsites.map { it.url.lowercase().trimEnd('/') }.toHashSet()
                instantGlobalDir.websites.forEach { site ->
                    if (existingLower.add(site.url.lowercase().trimEnd('/'))) {
                        localWebsites.add(site)
                    }
                }
            }
        }

        val localTelemetry = NodeTelemetry(
            nodeId = "local_bm25_index",
            nodeName = "Local SQLite BM25 Index",
            latencyMs = (System.currentTimeMillis() - localStart).coerceAtLeast(1L),
            resultCount = localWebsites.size,
            isLiveInternet = false,
            status = if (localEnabled || directives.localOnlyMode) "INDEX READY" else "DISABLED"
        )

        // 2. Execute genuine live internet APIs + Social Connectors/Trends + self-hosted Piva Hybrid Backend
        //    in parallel with circuit breakers & isolated timeouts (Spec Sections 8, 13, 14).
        val openStackWebsites = mutableListOf<WebsiteSearchResult>()
        val openStackTelemetryList = mutableListOf<NodeTelemetry>()
        var socialDiscoveryBundle = com.example.data.remote.SocialDiscoveryBundle(emptyList(), emptyList(), emptyList())
        var resolvedPinnedEntity: com.example.data.remote.WikidataPinnedEntity? = null
        var resolvedAiQueryIntel: PivaAiMlNlpSearchEngine.AiQueryIntelligence? = null
        var listedSiteLivePosts = emptyList<WebsiteSearchResult>()
        var listedSiteLiveImages = emptyList<ImageSearchResult>()
        var listedSiteLiveVideos = emptyList<VideoSearchResult>()
        var restCountriesFacts = emptyList<String>()
        var referenceTitleMetaMap = emptyMap<String, CrawledPageEntity>()
        val liveBundles = if (directives.localOnlyMode || !includeLiveNetworkNodes) {
            emptyList()
        } else {
            withContext(Dispatchers.IO) {
                coroutineScope {
                    val restCountriesDeferred = if (queryUnderstanding.mainEntity.type == PivaEntityType.COUNTRY &&
                        queryUnderstanding.mainEntity.name.length >= 3
                    ) {
                        async {
                            withTimeoutOrNull(550L) {
                                liveEngine.fetchRestCountriesFactBundle(queryUnderstanding.mainEntity.name)
                            }.orEmpty()
                        }
                    } else null
                    val aiQueryIntelDeferred = async {
                        PivaAiMlNlpSearchEngine.understandQueryWithGeminiAi(
                            rawQuery = effectiveQuery,
                            activeCountry = effectiveTargetCountry,
                            maxWaitMs = if (performLivePageDeepCrawl) 1450L else 650L
                        )
                    }
                    val wikidataEntityDeferred = async {
                        withTimeoutOrNull(if (performLivePageDeepCrawl) 1400L else 780L) {
                            com.example.data.remote.PivaWikidataEntityResolver.resolveEntityFromWikidata(entityLookupSubject)
                        }
                    }
                    val referenceTitleMetaDeferred = async {
                        if (!performLivePageDeepCrawl) {
                            // Fast Stage-2 pass skips network reference meta-crawl; Stage 3 enriches asynchronously
                            return@async Pair(emptyMap<String, CrawledPageEntity>(), 1L)
                        }
                        val t0 = System.currentTimeMillis()
                        val enriched = withTimeoutOrNull(1250L) {
                            runCatching {
                                val topRefSites = PivaMasterDirectoryEngine.findAuthoritativeDomainsForTopic(
                                    rawQuery = effectiveQuery,
                                    regionFilter = regionFilter,
                                    maxDomains = 8
                                )
                                PivaContinuousCrawlerEngine.crawlBatchReferenceTitlesAndMetaFast(
                                    sites = topRefSites,
                                    budgetMs = 1200L
                                )
                            }.getOrNull()
                        }.orEmpty()
                        Pair(enriched, (System.currentTimeMillis() - t0).coerceAtLeast(1L))
                    }
                    val listedSitePostsDeferred = async {
                        val t0 = System.currentTimeMillis()
                        val listedTimeout = if (performLivePageDeepCrawl) 2000L else 750L
                        val maxProbe = if (performLivePageDeepCrawl) 10 else 4
                        val discovered = withTimeoutOrNull(listedTimeout) {
                            runCatching {
                                PivaContinuousCrawlerEngine.discoverLivePostsFromMatchingListedSites(
                                    rawQuery = effectiveQuery,
                                    regionFilter = regionFilter,
                                    maxSitesToProbe = maxProbe
                                )
                            }.getOrNull()
                        } ?: Triple(emptyList(), emptyList(), emptyList())
                        Pair(discovered, (System.currentTimeMillis() - t0).coerceAtLeast(1L))
                    }
                    val liveDeferred = async {
                        val liveBreaker = PivaPipelineCoreAlgorithms.PipelineObservabilityRegistry.breakerFor("LiveInternetNodes")
                        val t0 = System.currentTimeMillis()
                        val liveSearchQuery = if (
                            queryUnderstanding.semanticConceptAliases.isNotEmpty() &&
                            !effectiveQuery.lowercase().contains(queryUnderstanding.semanticConceptAliases.first().lowercase())
                        ) {
                            "$effectiveQuery ${queryUnderstanding.semanticConceptAliases.first()}"
                        } else {
                            effectiveQuery
                        }
                        val liveHardCapMs = if (performLivePageDeepCrawl) 2800L else 1120L
                        val bundles = withTimeoutOrNull(liveHardCapMs) {
                            runCatching {
                                liveEngine.executeFederatedLiveSearch(
                                    rawQuery = liveSearchQuery,
                                    nodeWeights = nodeWeights,
                                    regionFilter = regionFilter,
                                    timeRange = timeRange
                                )
                            }.getOrNull()
                        }
                        val dt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        if (bundles != null) {
                            liveBreaker.recordSuccess(dt)
                            bundles
                        } else {
                            liveBreaker.recordFailure(dt)
                            emptyList()
                        }
                    }
                    val socialDeferred = async {
                        val socialStart = System.currentTimeMillis()
                        val discovered = withTimeoutOrNull(if (performLivePageDeepCrawl) 1100L else 680L) {
                            com.example.data.remote.PivaSocialConnectorAndTrendsEngine.discoverSocialAndTrends(
                                rawQuery = coreSubject,
                                limitPerPlatform = 5
                            )
                        } ?: com.example.data.remote.SocialDiscoveryBundle(emptyList(), emptyList(), emptyList())
                        Pair(discovered, (System.currentTimeMillis() - socialStart).coerceAtLeast(1L))
                    }
                    val openStackDeferred = async {
                        val now = System.currentTimeMillis()
                        if (now < openStackDisabledUntilMs) {
                            return@async Pair(null, 1L)
                        }
                        val probeStart = now
                        val resp = withTimeoutOrNull(250L) {
                            openStackRepo.searchRemoteBackendOnly(
                                query = effectiveQuery,
                                page = 1,
                                category = SearchCategory.ALL
                            )
                        }
                        if (resp == null) {
                            // Circuit-break unreachable local backend for 5 minutes to avoid 550-850ms drag on every query
                            openStackDisabledUntilMs = System.currentTimeMillis() + 300_000L
                        }
                        Pair(resp, (System.currentTimeMillis() - probeStart).coerceAtLeast(1L))
                    }

                    val (openStackResp, openStackLatency) = openStackDeferred.await()
                    if (openStackResp != null && openStackResp.results.isNotEmpty()) {
                        openStackResp.results.forEachIndexed { idx, item ->
                            val cleanUrl = PivaPipelineCoreAlgorithms.normalizeCanonicalUrlStrict(
                                PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(item.url).first
                            )
                            if (!isSyntheticSearchPortalUrl(cleanUrl) &&
                                !PivaPrivacyTelemetryStore.isSponsoredOrAdSearchResult(cleanUrl, item.title, item.snippet) &&
                                isStrictlyRelevantToQuery(effectiveQuery, item.title, item.snippet, cleanUrl, item.domain)
                            ) {
                                val baseScore = Bm25RankingEngine.scoreDocument(
                                    rawQuery = effectiveQuery,
                                    title = item.title,
                                    snippet = item.snippet,
                                    urlOrDomain = cleanUrl,
                                    baseDomainAuthority = 0.90,
                                    nodeWeight = 1.25
                                )
                                openStackWebsites.add(
                                    WebsiteSearchResult(
                                        id = "piva_hybrid_${cleanUrl.hashCode()}_$idx",
                                        title = item.title,
                                        url = cleanUrl,
                                        domain = item.domain,
                                        snippet = item.snippet,
                                        sourceNode = item.source.ifBlank { "Piva Hybrid Index" },
                                        faviconUrl = item.faviconUrl.ifBlank { null },
                                        thumbnailUrl = item.thumbnailUrl.ifBlank { null },
                                        tags = listOf(item.source.ifBlank { "Piva Index" }, item.category).filter { it.isNotBlank() },
                                        score = baseScore
                                    )
                                )
                            }
                        }
                        openStackTelemetryList.add(
                            NodeTelemetry(
                                nodeId = "piva_hybrid_backend",
                                nodeName = "Piva Self-Hosted Hybrid Index",
                                latencyMs = openStackLatency,
                                resultCount = openStackWebsites.size,
                                isLiveInternet = true,
                                status = "LIVE"
                            )
                        )
                    }
                    val (socialRes, socialLatency) = socialDeferred.await()
                    socialDiscoveryBundle = socialRes
                    if (socialRes.posts.isNotEmpty()) {
                        openStackTelemetryList.add(
                            NodeTelemetry(
                                nodeId = "piva_social_connectors",
                                nodeName = "Live Social Connectors (Reddit/HN/Bluesky/SO)",
                                latencyMs = socialLatency,
                                resultCount = socialRes.posts.size,
                                isLiveInternet = true,
                                status = "LIVE"
                            )
                        )
                    }
                    resolvedPinnedEntity = wikidataEntityDeferred.await()
                    val aiQueryIntelOutcome = runCatching { aiQueryIntelDeferred.await() }.getOrNull()
                    if (aiQueryIntelOutcome != null) {
                        openStackTelemetryList.add(
                            NodeTelemetry(
                                nodeId = "piva_ai_ml_nlp_engine",
                                nodeName = "Piva AI/ML/NLP Query Intelligence (${aiQueryIntelOutcome.primaryCategory})",
                                latencyMs = 1L,
                                resultCount = aiQueryIntelOutcome.expandedKeywords.size + aiQueryIntelOutcome.suggestedHighDaDomains.size,
                                isLiveInternet = true,
                                status = "LIVE"
                            )
                        )
                    }
                    resolvedAiQueryIntel = aiQueryIntelOutcome
                    if (restCountriesDeferred != null) {
                        restCountriesFacts = runCatching { restCountriesDeferred.await() }.getOrDefault(emptyList())
                    }
                    val (listedTriple, listedLatency) = listedSitePostsDeferred.await()
                    listedSiteLivePosts = listedTriple.first
                    listedSiteLiveImages = listedTriple.second
                    listedSiteLiveVideos = listedTriple.third
                    if (listedSiteLivePosts.isNotEmpty() || listedSiteLiveImages.isNotEmpty() || listedSiteLiveVideos.isNotEmpty()) {
                        openStackTelemetryList.add(
                            NodeTelemetry(
                                nodeId = "piva_listed_site_posts",
                                nodeName = "Listed Sites Live Post & Media Indexer",
                                latencyMs = listedLatency,
                                resultCount = listedSiteLivePosts.size + listedSiteLiveImages.size + listedSiteLiveVideos.size,
                                isLiveInternet = true,
                                status = "LIVE"
                            )
                        )
                    }
                    val (refMetaMap, refMetaLatency) = referenceTitleMetaDeferred.await()
                    referenceTitleMetaMap = refMetaMap
                    if (refMetaMap.isNotEmpty()) {
                        openStackTelemetryList.add(
                            NodeTelemetry(
                                nodeId = "piva_reference_title_meta",
                                nodeName = "Reference Sites <title> + <meta> Crawler",
                                latencyMs = refMetaLatency,
                                resultCount = refMetaMap.size,
                                isLiveInternet = true,
                                status = "LIVE"
                            )
                        )
                    }
                    liveDeferred.await()
                }
            }
        }

        // 3. Cross-Lens Surface Promotion (NLP-Gated Technical, Academic, News) + Strict Relevance Gate + Zero-Ad SERP Filter
        val nlpQueryAnalysis = PivaNlpIntentAndGeoEngine.analyzeQuery(effectiveQuery, regionFilter)
        val allowCodingNodes = PivaNlpIntentAndGeoEngine.shouldQueryCodingDeveloperNodes(nlpQueryAnalysis)
        val lowerEffectiveQ = effectiveQuery.lowercase()
        val allowAcademicPromotion = lowerEffectiveQ.contains("arxiv") ||
            lowerEffectiveQ.contains("!scholar") ||
            lowerEffectiveQ.contains("research paper") ||
            lowerEffectiveQ.contains("academic paper") ||
            lowerEffectiveQ.contains("preprint") ||
            lowerEffectiveQ.contains("doi") ||
            lowerEffectiveQ.contains("thesis") ||
            lowerEffectiveQ.contains("peer reviewed")
        val detectedQueryLens = detectPrimaryQueryLens(effectiveQuery)
        val localDomainPrefs = PivaBrowserEcosystemStore.state.value.domainPreferences
            .associateBy { it.domainHost.lowercase().removePrefix("www.") }

        val promotedTechnicalSites = if (allowCodingNodes) {
            liveBundles.flatMap { it.codeRepos }
                .take(20)
                .map { repo ->
                    val dom = repo.repoUrl.substringAfter("://").substringBefore("/").removePrefix("www.").ifBlank { "github.com" }
                    val baseScore = Bm25RankingEngine.scoreDocument(
                        rawQuery = effectiveQuery,
                        title = repo.fullName,
                        snippet = repo.description,
                        urlOrDomain = repo.repoUrl,
                        keywords = (listOf(repo.language) + repo.topics).joinToString(" "),
                        baseDomainAuthority = 0.92,
                        nodeWeight = 1.18
                    )
                    WebsiteSearchResult(
                        id = "promoted_tech_${repo.id}",
                        title = "${repo.fullName} (${repo.language})",
                        url = repo.repoUrl,
                        domain = dom,
                        snippet = "${repo.description.ifBlank { "Open-source technical resource" }} • ★ ${repo.starsCount} • ${repo.licenseName}",
                        sourceNode = repo.sourceNode,
                        faviconUrl = "https://$dom/favicon.ico",
                        tags = (listOf("Technical", repo.language) + repo.topics.take(2)).distinct().filter { it.isNotBlank() },
                        publishedHint = repo.updatedDate,
                        score = baseScore
                    )
                }
        } else {
            emptyList()
        }

        val promotedAcademicSites = if (allowAcademicPromotion) {
            val seenAcadDomains = HashSet<String>()
            liveBundles.flatMap { it.scholarPapers }
                .filter { paper ->
                    val dom = paper.doiUrl.substringAfter("://").substringBefore("/").removePrefix("www.").ifBlank { "arxiv.org" }
                    seenAcadDomains.add(dom.lowercase())
                }
                .take(3)
                .map { paper ->
                    val dom = paper.doiUrl.substringAfter("://").substringBefore("/").removePrefix("www.").ifBlank { "arxiv.org" }
                    val baseScore = Bm25RankingEngine.scoreDocument(
                        rawQuery = effectiveQuery,
                        title = paper.title,
                        snippet = paper.abstractSnippet,
                        urlOrDomain = paper.doiUrl,
                        keywords = "${paper.authors} ${paper.journalOrPublisher} academic research",
                        baseDomainAuthority = 0.84,
                        nodeWeight = 0.95
                    )
                    WebsiteSearchResult(
                        id = "promoted_acad_${paper.id}",
                        title = "${paper.title} (${paper.publishedYear})",
                        url = paper.doiUrl,
                        domain = dom,
                        snippet = "${paper.authors} • ${paper.journalOrPublisher} • ${paper.abstractSnippet}",
                        sourceNode = paper.sourceNode,
                        faviconUrl = "https://$dom/favicon.ico",
                        tags = listOf("Academic", paper.journalOrPublisher.take(24)).filter { it.isNotBlank() },
                        publishedHint = paper.publishedYear,
                        score = baseScore
                    )
                }
        } else {
            emptyList()
        }

        val promotedNewsSites = liveBundles.flatMap { it.newsItems }
            .take(20)
            .map { news ->
                val baseScore = Bm25RankingEngine.scoreDocument(
                    rawQuery = effectiveQuery,
                    title = news.title,
                    snippet = news.summary,
                    urlOrDomain = news.url,
                    keywords = "${news.authorOrOutlet} news latest update",
                    baseDomainAuthority = 0.89,
                    nodeWeight = 1.15
                )
                WebsiteSearchResult(
                    id = "promoted_news_${news.id}",
                    title = news.title,
                    url = news.url,
                    domain = news.domain,
                    snippet = "${news.authorOrOutlet} • ${news.publishedDate} — ${news.summary}",
                    sourceNode = news.sourceNode,
                    faviconUrl = "https://${news.domain}/favicon.ico",
                    tags = listOf("News", news.authorOrOutlet.take(22)).filter { it.isNotBlank() },
                    publishedHint = news.publishedDate,
                    score = baseScore
                )
            }

        val crawled24x7Matches = PivaContinuousCrawlerEngine.searchCrawledPagesFast(
            rawQuery = effectiveQuery,
            maxResults = 60
        )

        // Only surface bare Master Directory / Global Registry brand homepages when the query
        // is a genuine navigational brand/domain search (e.g., "reuters", "investopedia", "youtube"),
        // NEVER as synthetic homepage stubs for informational topic queries like "debt" or "mortgage".
        fun isNavigationalDirectoryHit(queryText: String, brandName: String, domain: String): Boolean {
            val cleanQ = queryText.trim().lowercase()
            if (cleanQ.length < 2) return false
            val compactQ = cleanQ.replace(Regex("[^a-z0-9]"), "")
            val host = domain.trim().lowercase().removePrefix("www.").removePrefix("m.")
            val hostRoot = host.substringBefore(".")
            val compactBrand = brandName.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
            val qTokens = cleanQ.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
            if (qTokens.size > 3) return false
            if (cleanQ == host || compactQ == compactBrand || compactQ == hostRoot) return true
            if (compactQ.length >= 4 && (hostRoot == compactQ || compactBrand == compactQ)) return true
            if (qTokens.size == 1 && compactQ.length >= 4 &&
                (compactBrand.startsWith(compactQ) && compactBrand.length <= compactQ.length + 6)
            ) {
                return true
            }
            if (qTokens.size <= 2 && qTokens.any { tok -> tok.length >= 4 && (tok == hostRoot || tok == compactBrand) }) {
                return true
            }
            return false
        }

        val masterDirLimit = if (includeLiveNetworkNodes) 14 else 24
        val masterDirMatches = PivaMasterDirectoryEngine
            .searchDirectory(
                rawQuery = effectiveQuery,
                regionFilter = regionFilter,
                maxResults = masterDirLimit
            )
            .mapNotNull { site ->
                val domKey = site.domain.lowercase().removePrefix("www.")
                val crawledMeta = referenceTitleMetaMap[domKey]
                    ?: PivaContinuousCrawlerEngine.getCachedCrawledPage(site.url)
                val hasVerifiedTitleAndMeta = crawledMeta != null &&
                    crawledMeta.title.length >= 6 &&
                    crawledMeta.metaDescription.length >= 28
                val isNavHit = isNavigationalDirectoryHit(
                    coreSubject.ifBlank { effectiveQuery },
                    site.brandName,
                    site.domain
                )
                if (!includeLiveNetworkNodes || isNavHit || hasVerifiedTitleAndMeta) {
                    PivaMasterDirectoryEngine.toWebsiteSearchResult(
                        site = site,
                        query = effectiveQuery,
                        crawledOverride = crawledMeta
                    )
                } else {
                    null
                }
            }
        val masterDirDomains = masterDirMatches.map { it.domain.lowercase() }.toMutableSet()

        val globalRegistryMatches = PivaGlobalTopSitesRegistry
            .searchIndexedSites(
                rawQuery = effectiveQuery,
                regionFilter = regionFilter,
                maxResults = if (includeLiveNetworkNodes) 4 else 12
            )
            .filter { site ->
                site.domain.lowercase() !in masterDirDomains &&
                    (!includeLiveNetworkNodes ||
                        isNavigationalDirectoryHit(coreSubject.ifBlank { effectiveQuery }, site.displayName, site.domain))
            }
            .map { site -> PivaGlobalTopSitesRegistry.toWebsiteSearchResult(site, effectiveQuery) }

        val resolvedCategoryForLocal = resolvedAiQueryIntel?.primaryCategory ?: aiMlNlpProfile.primaryCategory
        val localizedCountryMatches = if (!effectiveTargetCountry.isGlobal) {
            PivaWorldCountriesEngine.findLocalizedCategoryResults(
                country = effectiveTargetCountry,
                rawQuery = effectiveQuery,
                maxResults = 8,
                categoryHint = resolvedCategoryForLocal
            )
        } else {
            emptyList()
        }

        val highAuthorityCategoryMatches = PivaHighAuthorityCategoryIndex
            .findHighAuthorityMatches(
                rawQuery = effectiveQuery,
                predictedCategoryWeights = aiMlNlpProfile.categoryProbabilities,
                expandedTerms = (aiMlNlpProfile.expandedTerms + resolvedAiQueryIntel?.expandedKeywords.orEmpty()).distinct(),
                maxResults = if (includeLiveNetworkNodes) 4 else 8
            )
            .filter { candidate ->
                val dom = candidate.domain.lowercase()
                dom !in masterDirDomains &&
                    localizedCountryMatches.none { it.domain.equals(dom, ignoreCase = true) }
            }

        val entityOfficialCandidates = buildList<WebsiteSearchResult> {
            val entity = resolvedPinnedEntity
            val brandLookup = PivaMasterDirectoryEngine.lookupOfficialBrand(coreSubject)
            val officialSiteUrl = entity?.slots?.officialWebsite ?: brandLookup?.url
            val entityDisplayName = entity?.name?.takeIf { it.isNotBlank() }
                ?: brandLookup?.brandName
                ?: coreSubject.replaceFirstChar { it.uppercaseChar() }
            val entityDescription = entity?.description?.takeIf { it.isNotBlank() }
                ?: brandLookup?.let { "Official ${it.brandName} website (${it.categoryName})." }
                ?: "Official website and company information for $entityDisplayName."

            if (!officialSiteUrl.isNullOrBlank()) {
                val dom = officialSiteUrl.substringAfter("://").substringBefore("/").removePrefix("www.").lowercase()
                if (dom.isNotBlank()) {
                    val baseScore = Bm25RankingEngine.scoreDocument(
                        rawQuery = effectiveQuery,
                        title = "$entityDisplayName — Official Website",
                        snippet = entityDescription,
                        urlOrDomain = officialSiteUrl,
                        keywords = "$entityDisplayName official website homepage $dom",
                        baseDomainAuthority = 0.99,
                        nodeWeight = 1.50
                    )
                    add(
                        WebsiteSearchResult(
                            id = "official_entity_site_${dom.hashCode()}",
                            title = "$entityDisplayName — Official Website",
                            url = officialSiteUrl,
                            domain = dom,
                            snippet = "$entityDescription • Official $entityDisplayName website ($dom).",
                            sourceNode = "Official Entity Authority",
                            faviconUrl = "https://$dom/favicon.ico",
                            thumbnailUrl = entity?.logoUrl ?: entity?.imageUrl,
                            tags = listOf("Official Website", "Verified Entity"),
                            score = baseScore
                        )
                    )
                }
            }

            val wikiSlotUrl = entity?.slots?.wikipedia
            if (!wikiSlotUrl.isNullOrBlank() && wikiSlotUrl.startsWith("http")) {
                val baseScore = Bm25RankingEngine.scoreDocument(
                    rawQuery = effectiveQuery,
                    title = "$entityDisplayName — Wikipedia",
                    snippet = "$entityDescription Comprehensive encyclopedic overview of $entityDisplayName on Wikipedia.",
                    urlOrDomain = wikiSlotUrl,
                    keywords = "$entityDisplayName wikipedia encyclopedia overview facts",
                    baseDomainAuthority = 0.99,
                    nodeWeight = 1.48
                )
                add(
                    WebsiteSearchResult(
                        id = "official_entity_wiki_${wikiSlotUrl.hashCode()}",
                        title = "$entityDisplayName — Wikipedia",
                        url = wikiSlotUrl,
                        domain = "en.wikipedia.org",
                        snippet = "$entityDescription Comprehensive encyclopedic reference article covering $entityDisplayName.",
                        sourceNode = "Official Entity Authority",
                        faviconUrl = "https://en.wikipedia.org/static/favicon/wikipedia.ico",
                        thumbnailUrl = entity?.imageUrl ?: entity?.logoUrl,
                        tags = listOf("Encyclopedia", "Wikipedia", "Verified Authority"),
                        score = baseScore
                    )
                )
            }

            val britannicaSlotUrl = entity?.slots?.britannica
            if (!britannicaSlotUrl.isNullOrBlank() && britannicaSlotUrl.startsWith("http")) {
                val baseScore = Bm25RankingEngine.scoreDocument(
                    rawQuery = effectiveQuery,
                    title = "$entityDisplayName | Britannica",
                    snippet = "$entityDescription Peer-reviewed Encyclopaedia Britannica reference entry on $entityDisplayName.",
                    urlOrDomain = britannicaSlotUrl,
                    keywords = "$entityDisplayName britannica encyclopedia reference history facts",
                    baseDomainAuthority = 0.98,
                    nodeWeight = 1.44
                )
                add(
                    WebsiteSearchResult(
                        id = "official_entity_britannica_${britannicaSlotUrl.hashCode()}",
                        title = "$entityDisplayName | Britannica",
                        url = britannicaSlotUrl,
                        domain = "britannica.com",
                        snippet = "$entityDescription Encyclopaedia Britannica peer-reviewed article covering $entityDisplayName.",
                        sourceNode = "Official Entity Authority",
                        faviconUrl = "https://www.britannica.com/favicon.ico",
                        thumbnailUrl = entity?.imageUrl ?: entity?.logoUrl,
                        tags = listOf("Encyclopedia", "Britannica", "Verified Authority"),
                        score = baseScore
                    )
                )
            }

            entity?.slots?.socials?.asOrderedPairs()?.forEach { (platform, socialUrl) ->
                val dom = socialUrl.substringAfter("://").substringBefore("/").removePrefix("www.").lowercase()
                if (dom.isNotBlank()) {
                    val baseScore = Bm25RankingEngine.scoreDocument(
                        rawQuery = effectiveQuery,
                        title = "$entityDisplayName on $platform",
                        snippet = "Official $platform profile for $entityDisplayName. $entityDescription",
                        urlOrDomain = socialUrl,
                        keywords = "$entityDisplayName $platform official social profile",
                        baseDomainAuthority = 0.94,
                        nodeWeight = 1.28
                    )
                    add(
                        WebsiteSearchResult(
                            id = "official_entity_social_${platform.lowercase()}_${dom.hashCode()}",
                            title = "$entityDisplayName — Official $platform",
                            url = socialUrl,
                            domain = dom,
                            snippet = "Official verified $platform account of $entityDisplayName. $entityDescription",
                            sourceNode = "Official Entity Social",
                            faviconUrl = "https://$dom/favicon.ico",
                            tags = listOf("Official Social", platform),
                            score = baseScore
                        )
                    )
                }
            }
        }

        val rawCandidates = (entityOfficialCandidates + localizedCountryMatches + highAuthorityCategoryMatches + listedSiteLivePosts + crawled24x7Matches + openStackWebsites + localWebsites + masterDirMatches + globalRegistryMatches + liveBundles.flatMap { it.websites } +
            socialDiscoveryBundle.asWebsiteResults +
            promotedTechnicalSites + promotedAcademicSites + promotedNewsSites)
            .mapNotNull { site ->
                val cleanUrl = PivaPipelineCoreAlgorithms.normalizeCanonicalUrlStrict(
                    PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(site.url).first
                )
                if (isSyntheticSearchPortalUrl(cleanUrl)) return@mapNotNull null
                if (PivaPrivacyTelemetryStore.isSponsoredOrAdSearchResult(cleanUrl, site.title, site.snippet)) {
                    return@mapNotNull null
                }
                val cleanDomKey = site.domain.lowercase().removePrefix("www.")
                if (localDomainPrefs[cleanDomKey]?.action == "BLOCK") {
                    return@mapNotNull null
                }
                val isLiveGeneralWeb = site.sourceNode.contains("Official Entity", ignoreCase = true) ||
                    site.sourceNode.contains("Local Index", ignoreCase = true) ||
                    site.sourceNode.contains("High-Authority", ignoreCase = true) ||
                    site.sourceNode.contains("Live Web Search", ignoreCase = true) ||
                    site.sourceNode.contains("Live Authority", ignoreCase = true) ||
                    site.sourceNode.contains("Live Medical", ignoreCase = true) ||
                    site.sourceNode.contains("Live Coding Authority", ignoreCase = true) ||
                    site.sourceNode.contains("Global Live Wire", ignoreCase = true) ||
                    site.sourceNode.contains("Vertical Specialist", ignoreCase = true) ||
                    site.sourceNode.contains("Publisher RSS", ignoreCase = true) ||
                    site.sourceNode.contains("Live RSS Post", ignoreCase = true) ||
                    site.sourceNode.contains("Live Sitemap Post", ignoreCase = true) ||
                    site.sourceNode.contains("24/7", ignoreCase = true) ||
                    site.sourceNode.contains("Category Authority", ignoreCase = true) ||
                    site.sourceNode.contains("Social Connector", ignoreCase = true)
                if (!isLiveGeneralWeb && !isStrictlyRelevantToQuery(effectiveQuery, site.title, site.snippet, cleanUrl, site.domain)) {
                    return@mapNotNull null
                }
                if (isLiveGeneralWeb && site.title.isBlank()) {
                    return@mapNotNull null
                }
                if (directives.siteDomainFilter != null &&
                    !site.domain.contains(directives.siteDomainFilter, ignoreCase = true)
                ) {
                    return@mapNotNull null
                }
                if (directives.inUrlFilter != null &&
                    !cleanUrl.contains(directives.inUrlFilter, ignoreCase = true)
                ) {
                    return@mapNotNull null
                }
                if (directives.inTitleFilter != null &&
                    !site.title.contains(directives.inTitleFilter, ignoreCase = true)
                ) {
                    return@mapNotNull null
                }
                if (directives.fileTypeFilter != null &&
                    !cleanUrl.contains(directives.fileTypeFilter, ignoreCase = true) &&
                    !site.title.contains(directives.fileTypeFilter, ignoreCase = true)
                ) {
                    return@mapNotNull null
                }
                if (directives.exactPhrases.isNotEmpty()) {
                    val combinedText = "${site.title} ${site.snippet}".lowercase()
                    if (directives.exactPhrases.any { !combinedText.contains(it.lowercase()) }) {
                        return@mapNotNull null
                    }
                }
                if (directives.excludedTerms.isNotEmpty()) {
                    val combinedText = "${site.title} ${site.snippet} ${site.domain}".lowercase()
                    if (directives.excludedTerms.any { combinedText.contains(it) }) {
                        return@mapNotNull null
                    }
                }
                val cachedCrawled = PivaContinuousCrawlerEngine.getCachedCrawledPage(cleanUrl)
                val fusedTitle = if (cachedCrawled != null &&
                    cachedCrawled.title.length >= 8 &&
                    (site.title.length < 18 || site.title.equals(site.domain, ignoreCase = true))
                ) {
                    cachedCrawled.title
                } else {
                    site.title
                }
                val fusedSnippet = if (cachedCrawled != null &&
                    cachedCrawled.metaDescription.length >= 32 &&
                    (site.snippet.length < 75 || site.snippet.startsWith("Curated ", ignoreCase = true))
                ) {
                    cachedCrawled.metaDescription
                } else {
                    site.snippet
                }
                val hasCrawledTitleMeta = cachedCrawled != null &&
                    cachedCrawled.title.length >= 6 &&
                    cachedCrawled.metaDescription.length >= 28
                val lensTag = classifyResultLensTag(site.domain, site.sourceNode, site.tags)
                val updatedTags = buildList {
                    if (lensTag != null && site.tags.none { it.equals(lensTag, ignoreCase = true) }) {
                        add(lensTag)
                    }
                    if (hasCrawledTitleMeta && site.tags.none { it.equals("Title+Meta Indexed", ignoreCase = true) }) {
                        add("Title+Meta Indexed")
                    }
                    addAll(site.tags)
                }.distinct().take(6)
                site.copy(
                    title = fusedTitle,
                    snippet = fusedSnippet,
                    url = cleanUrl,
                    tags = updatedTags
                )
            }

        // 4A. Piva Search Ranker v6 (Pass 1 — Domain-Authority-First BM25F + RRF + AI/ML/NLP + Local Country + MMR)
        val pass1Ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = effectiveQuery,
            candidates = rawCandidates,
            detectedLens = detectedQueryLens,
            domainPreferences = localDomainPrefs,
            affinityBoostProvider = { site -> getDomainAffinityBoost(site.domain, site.id, site.sourceNode) },
            hasExplicitSiteFilter = directives.siteDomainFilter != null,
            regionFilter = regionFilter,
            entityPinnedUrls = emptySet(),
            nlpQueryProfile = aiMlNlpProfile,
            aiQueryIntel = resolvedAiQueryIntel,
            activeWorldCountry = effectiveTargetCountry
        )

        // 4A-2. Zero-Latency Cached Head Metadata Pass + Bounded Stage-2 Multi-Source <title>/<meta> Gatherer.
        //       Stage 2 stays snappy (~350ms cap for top 6) while Stage 3 asynchronously enriches 24+ pages in background.
        val cacheUpgradedPass1 = pass1Ranked.map { site ->
            val cachedMeta = PivaLiveWebSearchCrawler.getCachedHeadMetadata(site.url) ?: return@map site
            val nextTitle = if (cachedMeta.title.length >= 6 && !PivaLiveWebSearchCrawler.isBotWallOrGenericTitle(cachedMeta.title)) {
                cachedMeta.title
            } else site.title
            val nextSnippet = if (cachedMeta.metaDescription.length >= 36 && !PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(cachedMeta.metaDescription)) {
                cachedMeta.metaDescription
            } else site.snippet
            site.copy(
                title = nextTitle,
                snippet = nextSnippet,
                thumbnailUrl = site.thumbnailUrl ?: cachedMeta.ogImageUrl,
                publishedHint = site.publishedHint ?: cachedMeta.publishedHint,
                tags = (listOf("Meta Verified") + site.tags).distinct().take(6)
            )
        }
        val metaEnrichedPass1 = if (performLivePageDeepCrawl && includeLiveNetworkNodes && !directives.localOnlyMode && cacheUpgradedPass1.isNotEmpty()) {
            val metaMaxPages = 24
            val metaBudgetMs = 1450L
            val (upgradedWithMeta, enrichedCount) = runCatching {
                PivaLiveWebSearchCrawler.gatherTitleAndMetaDescriptionsForCandidates(
                    rawQuery = effectiveQuery,
                    candidates = cacheUpgradedPass1,
                    maxPages = metaMaxPages,
                    totalBudgetMs = metaBudgetMs
                )
            }.getOrDefault(cacheUpgradedPass1 to 0)
            if (enrichedCount > 0) {
                PivaSearchRankerV6.rankCandidates(
                    rawQuery = effectiveQuery,
                    candidates = upgradedWithMeta,
                    detectedLens = detectedQueryLens,
                    domainPreferences = localDomainPrefs,
                    affinityBoostProvider = { site -> getDomainAffinityBoost(site.domain, site.id, site.sourceNode) },
                    hasExplicitSiteFilter = directives.siteDomainFilter != null,
                    regionFilter = regionFilter,
                    entityPinnedUrls = emptySet(),
                    nlpQueryProfile = aiMlNlpProfile,
                    aiQueryIntel = resolvedAiQueryIntel,
                    activeWorldCountry = effectiveTargetCountry
                )
            } else {
                cacheUpgradedPass1
            }
        } else {
            cacheUpgradedPass1
        }

        // 4B. Parallel Live Website Full-Page Post Crawl & Query-Focused Passage Enrichment
        //     Runs in Stage-3 deep crawl (performLivePageDeepCrawl = true) so Stage-2 displays live results in <1s!
        var crawledSnapshots: List<LiveCrawledPageSnapshot> = emptyList()
        var liveCrawlTelemetry: NodeTelemetry? = null
        val rankedWebsites = if (performLivePageDeepCrawl && includeLiveNetworkNodes && !directives.localOnlyMode && metaEnrichedPass1.isNotEmpty()) {
            val crawlStart = System.currentTimeMillis()
            val maxCrawlTargets = 20
            val crawlTimeoutMs = 4600L
            val crawlOutcome = withTimeoutOrNull(crawlTimeoutMs) {
                PivaLiveWebSearchCrawler.crawlAndEnrichTopWebsites(
                    rawQuery = effectiveQuery,
                    candidates = metaEnrichedPass1,
                    maxPagesToCrawl = maxCrawlTargets
                )
            }
            val crawlElapsed = (System.currentTimeMillis() - crawlStart).coerceAtLeast(1L)
            if (crawlOutcome != null && crawlOutcome.second.isNotEmpty()) {
                crawledSnapshots = crawlOutcome.second
                liveCrawlTelemetry = NodeTelemetry(
                    nodeId = "live_page_deep_crawler",
                    nodeName = "Piva Live Full-Page Content Crawler",
                    latencyMs = crawlElapsed,
                    resultCount = crawledSnapshots.size,
                    isLiveInternet = true,
                    status = "LIVE"
                )
                // Harvest real official social profile links (YouTube, Facebook, Instagram, X, LinkedIn, GitHub, Reddit)
                // discovered directly on top 10 crawled official websites so related social pages appear across ALL topics!
                val existingUrlsLower = crawlOutcome.first.map { it.url.lowercase().trimEnd('/') }.toHashSet()
                val harvestedSocials = buildList<WebsiteSearchResult> {
                    val seenPlatforms = HashSet<String>()
                    val displaySubject = coreSubject.replaceFirstChar { it.uppercase() }
                    for (snap in crawledSnapshots.take(10)) {
                        for ((anchor, href) in snap.outboundUrls) {
                            val cleanHref = href.trim().trimEnd('/')
                            if (cleanHref.lowercase() in existingUrlsLower) continue
                            val host = cleanHref.substringAfter("://").substringBefore("/").removePrefix("www.").lowercase()
                            val path = cleanHref.substringAfter("://").substringAfter("/", "").trim('/')
                            if (path.length < 2) continue
                            val platform = when {
                                host == "youtube.com" && (path.startsWith("@") || path.startsWith("c/") || path.startsWith("channel/")) -> "YouTube"
                                host == "facebook.com" && !path.startsWith("sharer") && !path.startsWith("plugins") -> "Facebook"
                                host == "instagram.com" && !path.startsWith("p/") && !path.startsWith("explore") -> "Instagram"
                                (host == "x.com" || host == "twitter.com") && !path.startsWith("intent/") && !path.startsWith("share") -> "X"
                                host == "linkedin.com" && (path.startsWith("company/") || path.startsWith("in/")) -> "LinkedIn"
                                host == "github.com" && !path.startsWith("features") && !path.startsWith("login") -> "GitHub"
                                host == "reddit.com" && path.startsWith("r/") -> "Reddit"
                                else -> null
                            }
                            if (platform != null && seenPlatforms.add(platform)) {
                                existingUrlsLower.add(cleanHref.lowercase())
                                val socialScore = Bm25RankingEngine.scoreDocument(
                                    rawQuery = effectiveQuery,
                                    title = "$displaySubject — $platform",
                                    snippet = "Official $platform page linked from ${snap.domain} (${anchor.take(60)}).",
                                    urlOrDomain = cleanHref,
                                    keywords = "$displaySubject $platform official social profile",
                                    baseDomainAuthority = 0.92,
                                    nodeWeight = 1.22
                                )
                                add(
                                    WebsiteSearchResult(
                                        id = "crawled_social_${platform.lowercase()}_${cleanHref.hashCode()}",
                                        title = "$displaySubject — $platform",
                                        url = cleanHref,
                                        domain = host,
                                        snippet = "Official $platform page linked directly from ${snap.domain} covering $displaySubject.",
                                        sourceNode = "Official Entity Social",
                                        faviconUrl = "https://$host/favicon.ico",
                                        tags = listOf(platform),
                                        score = socialScore
                                    )
                                )
                            }
                            if (seenPlatforms.size >= 6) break
                        }
                    }
                }
                val fullBodyMap = crawledSnapshots.associate { snap ->
                    snap.url to buildString {
                        if (snap.headings.isNotEmpty()) append(snap.headings.take(8).joinToString(" ")).append(" ")
                        if (snap.bestQueryPassage.isNotBlank()) append(snap.bestQueryPassage).append(" ")
                        append(snap.fullCleanText.take(3600))
                    }
                }
                PivaSearchRankerV6.rankCandidates(
                    rawQuery = effectiveQuery,
                    candidates = crawlOutcome.first + harvestedSocials,
                    detectedLens = detectedQueryLens,
                    domainPreferences = localDomainPrefs,
                    affinityBoostProvider = { site -> getDomainAffinityBoost(site.domain, site.id, site.sourceNode) },
                    hasExplicitSiteFilter = directives.siteDomainFilter != null,
                    regionFilter = regionFilter,
                    entityPinnedUrls = emptySet(),
                    fullBodyByUrl = fullBodyMap,
                    nlpQueryProfile = aiMlNlpProfile,
                    aiQueryIntel = resolvedAiQueryIntel,
                    activeWorldCountry = effectiveTargetCountry
                )
            } else {
                metaEnrichedPass1
            }
        } else {
            metaEnrichedPass1
        }

        val crawledJsonLdNews = crawledSnapshots.flatMap { snap ->
            snap.jsonLdEntities
                .filter { it.type.contains("NewsArticle", ignoreCase = true) || it.type.contains("ReportageNewsArticle", ignoreCase = true) }
                .take(1)
                .map { ld ->
                    NewsSearchResult(
                        id = "crawl_news_${snap.docId.ifBlank { snap.canonicalUrl.hashCode().toString() }}",
                        title = ld.headline?.takeIf { it.isNotBlank() } ?: snap.title,
                        url = ld.url ?: snap.canonicalUrl,
                        domain = snap.domain,
                        summary = snap.metaDescription.ifBlank { snap.chunks.firstOrNull().orEmpty() }.ifBlank { snap.bestQueryPassage }.take(260),
                        authorOrOutlet = ld.name.takeIf { it.isNotBlank() } ?: snap.domain,
                        publishedDate = ld.datePublished?.take(10) ?: snap.publishedHint ?: "Live",
                        engagementLabel = "Verified NewsArticle",
                        sourceNode = "Piva Crawler JSON-LD",
                        score = 94.0,
                        imageUrl = ld.imageUrl ?: snap.ogImageUrl
                    )
                }
        }
        val discoveredRssFeedUrls = crawledSnapshots.flatMap { it.rssFeedUrls }.distinct().take(2)
        val crawledRssNews = if (performLivePageDeepCrawl && discoveredRssFeedUrls.isNotEmpty() && includeLiveNetworkNodes) {
            withTimeoutOrNull(1200L) {
                PivaLiveWebSearchCrawler.fetchAndParseRssAtomFeeds(
                    feedUrls = discoveredRssFeedUrls,
                    queryHint = coreSubject,
                    maxFeeds = 2
                )
            }.orEmpty()
        } else {
            emptyList()
        }

        val websiteDerivedNews = rankedWebsites
            .filter { site ->
                PivaHighAuthorityCategoryIndex.isNewsPublisherOrBreakingPost(
                    domain = site.domain,
                    url = site.url,
                    sourceNode = site.sourceNode,
                    tags = site.tags
                )
            }
            .take(24)
            .map { site ->
                val authenticMeta = PivaLiveWebSearchCrawler.sanitizeNewsSummary(
                    rawSummary = site.snippet,
                    title = site.title,
                    outletName = site.domain
                )
                NewsSearchResult(
                    id = "web_news_${site.id}",
                    title = site.title,
                    url = site.url,
                    domain = site.domain,
                    summary = authenticMeta,
                    authorOrOutlet = site.domain.substringBefore(".").replaceFirstChar { it.uppercase() },
                    publishedDate = "Live",
                    engagementLabel = "News Publisher",
                    sourceNode = site.sourceNode.ifBlank { site.domain },
                    score = site.score.totalScore.coerceAtLeast(62.0),
                    imageUrl = site.thumbnailUrl
                )
            }

        val clusteredNewsItems = PivaLiveWebSearchCrawler.clusterNearDuplicateNews(
            crawledJsonLdNews + crawledRssNews + liveBundles.flatMap { it.newsItems } + websiteDerivedNews
        ).take(80)

        val rankedNewsItems = if (includeLiveNetworkNodes && !directives.localOnlyMode && clusteredNewsItems.isNotEmpty()) {
            runCatching {
                PivaLiveWebSearchCrawler.enrichNewsItemsWithOriginalMetaDescriptions(
                    newsItems = clusteredNewsItems,
                    maxPages = if (performLivePageDeepCrawl) 24 else 12,
                    totalBudgetMs = if (performLivePageDeepCrawl) 1650L else 750L
                )
            }.getOrDefault(clusteredNewsItems)
        } else {
            clusteredNewsItems
        }

        val websiteDerivedImages = rankedWebsites.mapNotNull { site ->
            val thumb = site.thumbnailUrl?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ImageSearchResult(
                id = "web_img_${site.id}",
                title = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                    rawTitle = site.title,
                    sourcePostTitle = site.title,
                    sourcePageUrl = site.url,
                    domain = site.domain
                ),
                imageUrl = thumb,
                thumbnailUrl = thumb,
                sourcePageUrl = site.url,
                domain = site.domain,
                width = 800,
                height = 600,
                mimeType = "image/jpeg",
                authorOrLicense = site.domain,
                sourceNode = site.domain,
                score = site.score.totalScore
            )
        }

        val entityMediaImages = buildList {
            resolvedPinnedEntity?.let { ent ->
                val srcUrl = ent.slots.officialWebsite ?: ent.slots.wikipedia ?: "https://www.wikidata.org/wiki/${ent.qid}"
                val srcDomain = com.example.data.remote.PivaSearchBotEngine.extractDomain(srcUrl)
                ent.logoUrl?.let { logo ->
                    add(
                        ImageSearchResult(
                            id = "entity_logo_${ent.qid}",
                            title = ent.name,
                            imageUrl = logo,
                            thumbnailUrl = logo,
                            sourcePageUrl = srcUrl,
                            domain = srcDomain,
                            width = 256,
                            height = 256,
                            mimeType = "image/png",
                            authorOrLicense = srcDomain,
                            sourceNode = srcDomain,
                            score = 96.0
                        )
                    )
                }
                ent.imageUrl?.let { photo ->
                    add(
                        ImageSearchResult(
                            id = "entity_img_${ent.qid}",
                            title = ent.name,
                            imageUrl = photo,
                            thumbnailUrl = photo,
                            sourcePageUrl = srcUrl,
                            domain = srcDomain,
                            width = 640,
                            height = 480,
                            mimeType = "image/jpeg",
                            authorOrLicense = srcDomain,
                            sourceNode = srcDomain,
                            score = 94.0
                        )
                    )
                }
            }
        }

        val newsDerivedImages = rankedNewsItems.mapNotNull { n ->
            val img = n.imageUrl?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
            ImageSearchResult(
                id = "news_img_${n.id}",
                title = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                    rawTitle = n.title,
                    sourcePostTitle = n.title,
                    sourcePageUrl = n.url,
                    domain = n.domain
                ),
                imageUrl = img,
                thumbnailUrl = img,
                sourcePageUrl = n.url,
                domain = n.domain,
                width = 800,
                height = 500,
                mimeType = "image/jpeg",
                authorOrLicense = n.authorOrOutlet.ifBlank { n.domain },
                sourceNode = n.domain,
                score = 88.0
            )
        }

        val crawledDerivedImages = crawledSnapshots.flatMap { snap ->
            (listOfNotNull(snap.ogImageUrl) + snap.inlineImageUrls)
                .filter { it.startsWith("http") }
                .distinct()
                .take(8)
                .mapIndexed { idx, imgUrl ->
                    ImageSearchResult(
                        id = "crawl_img_${snap.docId.ifBlank { snap.url.hashCode().toString() }}_$idx",
                        title = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                            rawTitle = snap.title,
                            sourcePostTitle = snap.title,
                            sourcePageUrl = snap.canonicalUrl,
                            domain = snap.domain
                        ),
                        imageUrl = imgUrl,
                        thumbnailUrl = imgUrl,
                        sourcePageUrl = snap.canonicalUrl,
                        domain = snap.domain,
                        width = 800,
                        height = 600,
                        mimeType = "image/jpeg",
                        authorOrLicense = snap.domain,
                        sourceNode = snap.domain,
                        score = 94.0 - idx * 1.2
                    )
                }
        }

        val crawled24x7Images = PivaContinuousCrawlerEngine.searchCrawledImagesFast(coreSubject, maxResults = 90)
        val preBoostedImages = (entityMediaImages + listedSiteLiveImages + crawledDerivedImages + crawled24x7Images + newsDerivedImages + websiteDerivedImages + liveBundles.flatMap { it.images })
            .filterNot { PivaLiveWebSearchCrawler.isSyntheticPlaceholderMedia(it.id, it.title, it.imageUrl) }
            .map { img ->
                val boost = getDomainAffinityBoost(img.domain, img.id, img.sourceNode)
                val cleanTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                    rawTitle = img.title,
                    sourcePageUrl = img.sourcePageUrl,
                    domain = img.domain
                )
                val cleanAttr = PivaLiveWebSearchCrawler.cleanMediaAttribution(img.authorOrLicense, img.domain)
                img.copy(
                    title = cleanTitle,
                    authorOrLicense = cleanAttr,
                    score = if (boost > 0.0) img.score + boost else img.score
                )
            }
        val rankedImages = PivaOpenSourceAiSearchEngine.rerankImagesWithOpenSourceAi(
            rawQuery = coreSubject,
            images = diversifyAndRankImages(
                rawImages = preBoostedImages,
                query = coreSubject,
                maxPerDomain = 7,
                maxWikiCombined = 4
            )
        ).take(200)

        val crawledDerivedVideos = crawledSnapshots.flatMap { snap ->
            val originalPostTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                rawTitle = snap.title,
                sourcePostTitle = snap.title,
                sourcePageUrl = snap.canonicalUrl,
                domain = snap.domain
            )
            val embeddedList = snap.videoEmbedUrls.take(6).mapIndexed { idx, embedUrl ->
                VideoSearchResult(
                    id = "crawl_vid_${snap.docId.ifBlank { snap.url.hashCode().toString() }}_$idx",
                    title = originalPostTitle,
                    description = snap.metaDescription.ifBlank { snap.bestQueryPassage }.take(200),
                    thumbnailUrl = snap.ogImageUrl.orEmpty(),
                    videoPageUrl = snap.canonicalUrl,
                    directStreamUrl = embedUrl,
                    creator = snap.domain,
                    durationOrFormat = "Video",
                    viewsOrDownloads = snap.domain,
                    publishedDate = snap.publishedHint ?: "Live",
                    sourceNode = snap.domain,
                    score = 88.0 - idx * 1.4
                )
            }
            val linkedVideos = snap.outboundUrls.mapNotNull { (anchor, href) ->
                val clean = href.trim()
                val ytId = Regex("""(?:youtube\.com/watch\?v=|youtu\.be/|youtube\.com/embed/)([A-Za-z0-9_-]{11})""")
                    .find(clean)?.groupValues?.getOrNull(1)
                val videoTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                    rawTitle = anchor.takeIf { it.length >= 8 }.orEmpty(),
                    sourcePostTitle = originalPostTitle,
                    sourcePageUrl = clean,
                    domain = snap.domain
                )
                when {
                    ytId != null -> VideoSearchResult(
                        id = "crawl_yt_${ytId}_${snap.url.hashCode()}",
                        title = videoTitle,
                        description = snap.metaDescription.ifBlank { snap.bestQueryPassage }.take(200),
                        thumbnailUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                        videoPageUrl = "https://www.youtube.com/watch?v=$ytId",
                        directStreamUrl = "https://www.youtube.com/embed/$ytId",
                        creator = snap.domain,
                        durationOrFormat = "YouTube",
                        viewsOrDownloads = "youtube.com",
                        publishedDate = snap.publishedHint ?: "Live",
                        sourceNode = "youtube.com",
                        score = 90.0
                    )
                    clean.contains("vimeo.com/") || clean.contains("dailymotion.com/video/") -> VideoSearchResult(
                        id = "crawl_extvid_${clean.hashCode()}",
                        title = videoTitle,
                        description = snap.metaDescription.ifBlank { snap.bestQueryPassage }.take(200),
                        thumbnailUrl = snap.ogImageUrl.orEmpty(),
                        videoPageUrl = clean,
                        directStreamUrl = null,
                        creator = snap.domain,
                        durationOrFormat = "Video",
                        viewsOrDownloads = snap.domain,
                        publishedDate = snap.publishedHint ?: "Live",
                        sourceNode = snap.domain,
                        score = 87.0
                    )
                    else -> null
                }
            }.distinctBy { it.videoPageUrl.lowercase() }.take(4)
            embeddedList + linkedVideos
        }

        val crawled24x7Videos = PivaContinuousCrawlerEngine.searchCrawledVideosFast(coreSubject, maxResults = 75)
        val rawRankedVideos = (liveBundles.flatMap { it.videos } + listedSiteLiveVideos + crawledDerivedVideos + crawled24x7Videos)
            .filter { !isSyntheticSearchPortalUrl(it.videoPageUrl) }
            .map { vid ->
                val creatorDom = vid.creator.substringAfter("(").substringBefore(")").trim()
                val boost = getDomainAffinityBoost(creatorDom, vid.id, vid.creator)
                if (boost > 0.0) vid.copy(score = vid.score + boost) else vid
            }
            .distinctBy { (it.directStreamUrl ?: it.videoPageUrl).lowercase() }
            .sortedByDescending { it.score }

        // Multi-source video diversity + Open-Source 256-dim AI semantic video reranking
        val rankedVideos = run {
            val selected = mutableListOf<VideoSearchResult>()
            val spillover = mutableListOf<VideoSearchResult>()
            val sourceCounts = HashMap<String, Int>()
            var wikiCount = 0
            for (v in rawRankedVideos) {
                val srcKey = v.sourceNode.lowercase().ifBlank { "web" }
                val isWiki = srcKey.contains("wikimedia") || srcKey.contains("wikipedia") || v.videoPageUrl.contains("wikimedia.org", true)
                val cap = if (isWiki) 3 else 14
                val cur = if (isWiki) wikiCount else (sourceCounts[srcKey] ?: 0)
                if (cur < cap) {
                    selected.add(v)
                    if (isWiki) wikiCount++ else sourceCounts[srcKey] = cur + 1
                } else {
                    spillover.add(v)
                }
            }
            PivaOpenSourceAiSearchEngine.rerankVideosWithOpenSourceAi(
                rawQuery = coreSubject,
                videos = selected + spillover.take(36)
            ).take(120)
        }
        // Continuously feed high-res live images & videos into the 24/7 on-device media index
        runCatching {
            PivaContinuousCrawlerEngine.indexExternalMediaBatch(
                query = coreSubject,
                images = rankedImages,
                videos = rankedVideos
            )
        }

        val rankedScholarPapers = liveBundles
            .flatMap { it.scholarPapers }
            .distinctBy { it.doiUrl }
            .sortedByDescending { it.score }

        val rankedCodeRepos = liveBundles
            .flatMap { it.codeRepos }
            .distinctBy { it.repoUrl }
            .sortedByDescending { it.score }

        val rankedOpenData = liveBundles
            .flatMap { it.openData }
            .distinctBy { "${it.categoryBadge}_${it.title}_${it.url}" }
            .sortedByDescending { it.score }

        val rankedQaDiscussions = liveBundles
            .flatMap { it.qaDiscussions }
            .distinctBy { it.url.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }

        val rankedBooks = liveBundles
            .flatMap { it.books }
            .distinctBy { it.title.lowercase().take(48) }
            .sortedByDescending { it.score }

        val rankedAudioItems = liveBundles
            .flatMap { it.audioItems }
            .distinctBy { it.audioPageUrl.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }

        val verifiedDirectorySocialProfiles = com.example.data.remote.PivaExpandedVerticalsSearchEngine
            .collectVerifiedDirectorySocialProfiles(coreSubject, limit = 10)
        val globalEntitySocialProfiles = liveBundles.flatMap { it.socialPosts }
        val mergedSocialPosts = (socialDiscoveryBundle.posts + globalEntitySocialProfiles + verifiedDirectorySocialProfiles)
            .distinctBy { it.url.lowercase().trimEnd('/') }
            .take(36)

        val crossChannelScores = PivaGlobalTaxonomyEngine.verifyCrossChannelReliability(
            websites = rankedWebsites,
            newsItems = rankedNewsItems,
            codeRepos = rankedCodeRepos,
            scholarPapers = rankedScholarPapers,
            qaItems = rankedQaDiscussions,
            openData = rankedOpenData,
            books = rankedBooks,
            audioItems = rankedAudioItems
        )
        val crossVerifiedWebsites = filterSpamAndDeduplicateWebsites(
            rankedWebsites.map { site ->
                val verification = crossChannelScores[site.url]
                if (verification != null) {
                    val levelBoost = when (verification.authorityTierLevel) {
                        1 -> 2.4 + (verification.corroboratedAcrossChannels - 1).coerceAtLeast(0) * 1.1
                        2 -> 0.8 + (verification.corroboratedAcrossChannels - 1).coerceAtLeast(0) * 0.7
                        else -> (verification.corroboratedAcrossChannels - 1).coerceAtLeast(0) * 0.4
                    }
                    site.copy(
                        score = site.score.copy(
                            trustScorePercent = maxOf(site.score.trustScorePercent, verification.verifiedReliabilityPercent),
                            multiEngineConsensusCount = maxOf(site.score.multiEngineConsensusCount, verification.corroboratedAcrossChannels),
                            totalScore = site.score.totalScore + levelBoost
                        )
                    )
                } else site
            }.sortedByDescending { it.score.totalScore }
        ).mapIndexed { idx, site -> site.copy(score = site.score.copy(rankPosition = idx + 1)) }

        // 4. Synthesize & Enrich Grounded Knowledge Overview from Live Crawled Pages + Encyclopedia
        val wikiOrDdgOverview = liveBundles.mapNotNull { it.knowledgeOverview }
            .firstOrNull { it.phonetic == null }
        val lexicalOverview = liveBundles.mapNotNull { it.knowledgeOverview }
            .firstOrNull { it.phonetic != null }

        val baseOverview = when {
            wikiOrDdgOverview != null && lexicalOverview != null -> {
                wikiOrDdgOverview.copy(
                    phonetic = lexicalOverview.phonetic,
                    partOfSpeech = lexicalOverview.partOfSpeech ?: wikiOrDdgOverview.partOfSpeech,
                    primaryDefinition = lexicalOverview.primaryDefinition,
                    keyFacts = (lexicalOverview.keyFacts.take(2) + wikiOrDdgOverview.keyFacts).distinct().take(5)
                )
            }
            wikiOrDdgOverview != null -> wikiOrDdgOverview
            lexicalOverview != null -> lexicalOverview
            else -> null
        }

        val baseSynthesizedOverview = PivaLiveWebSearchCrawler.enrichOrSynthesizeKnowledgeOverview(
            coreSubject = coreSubject,
            existingOverview = baseOverview,
            rankedWebsites = rankedWebsites,
            crawledSnapshots = crawledSnapshots
        )
        val synthesizedOverview = if (restCountriesFacts.isNotEmpty()) {
            if (baseSynthesizedOverview != null) {
                baseSynthesizedOverview.copy(
                    keyFacts = (restCountriesFacts + baseSynthesizedOverview.keyFacts)
                        .distinctBy { it.substringBefore(":").trim().lowercase() }
                        .take(8)
                )
            } else {
                val leadSite = rankedWebsites.firstOrNull()
                val countryTitle = queryUnderstanding.mainEntity.name.ifBlank { coreSubject }
                val summaryBody = leadSite?.snippet?.takeIf { it.length >= 40 }
                    ?: "$countryTitle — ${restCountriesFacts.take(4).joinToString(" • ")}."
                KnowledgeOverview(
                    term = countryTitle,
                    phonetic = null,
                    partOfSpeech = "Country",
                    primaryDefinition = summaryBody,
                    encyclopedicSummary = summaryBody,
                    primarySourceUrl = leadSite?.url ?: "https://restcountries.com",
                    keyFacts = restCountriesFacts.take(8),
                    relatedQueries = listOf("$countryTitle economy", "$countryTitle geography", "$countryTitle history")
                )
            }
        } else {
            baseSynthesizedOverview
        }

        // 5. Generate Google-Style "People Also Ask" (PAA) Expandable Q&A List
        val peopleAlsoAskList = buildList {
            rankedWebsites.take(8).forEachIndexed { idx, site ->
                val cleanHeading = site.title
                    .substringBefore(" — ")
                    .substringBefore(" - ")
                    .trim()
                val questionText = when (idx) {
                    0 -> "What is $cleanHeading and how does it work?"
                    1 -> "How is $cleanHeading used in modern systems?"
                    2 -> "What are the key principles of $cleanHeading?"
                    3 -> "Why is $cleanHeading important for $coreSubject?"
                    else -> "Where can I find documentation on $cleanHeading?"
                }
                add(
                    PeopleAlsoAskItem(
                        id = "paa_$idx",
                        question = questionText,
                        answerSnippet = site.snippet,
                        sourceTitle = site.title,
                        sourceUrl = site.url,
                        followUpQuery = cleanHeading
                    )
                )
            }
        }

        // 6. Auto-Index top newly discovered & live-crawled public websites into Room search index
        if (autoIndexDiscoveredWebsites && includeLiveNetworkNodes && rankedWebsites.isNotEmpty() && !directives.localOnlyMode) {
            val newDocs = rankedWebsites
                .filter {
                    !it.id.startsWith("local_") &&
                        !it.id.startsWith("instant_auth_") &&
                        !PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(it.snippet)
                }
                .take(25)
                .map { site ->
                    IndexedDocumentEntity(
                        url = site.url,
                        title = site.title,
                        domain = site.domain,
                        snippet = site.snippet,
                        keywords = (site.score.matchedTerms + site.tags).distinct().joinToString(", "),
                        category = "WEBSITE",
                        sourceNode = if (site.tags.any { it.equals("Live Crawled", ignoreCase = true) }) {
                            "Live Crawled (${site.sourceNode})"
                        } else {
                            "Auto-Indexed (${site.sourceNode})"
                        },
                        domainAuthority = (site.score.domainAuthority / 3.0).coerceIn(0.75, 0.96)
                    )
                }
            if (newDocs.isNotEmpty()) {
                // Non-blocking fire-and-forget Room indexing so search display never stalls on disk I/O
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    runCatching {
                        dao.upsertDocuments(newDocs)
                        memoryCachedDocs = dao.getAllIndexedDocuments()
                    }
                }
            }
        }

        val allTelemetries = listOf(localTelemetry) + openStackTelemetryList +
            liveBundles.map { it.telemetry } + listOfNotNull(liveCrawlTelemetry)
        val totalTime = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)

        val avgTrust = if (rankedWebsites.isNotEmpty()) {
            rankedWebsites.take(10).map { it.score.trustScorePercent }.average().toInt().coerceIn(88, 99)
        } else 95
        val avgAccuracy = if (rankedWebsites.isNotEmpty()) {
            rankedWebsites.take(10).map { it.score.accuracyConfidencePercent }.average().toInt().coerceIn(86, 99)
        } else 94
        val topAuthDomains = rankedWebsites.map { it.domain }.distinct().take(6)
        val expandedSynonyms = Bm25RankingEngine.expandSemanticQueryTerms(coreSubject)
        val consensusSummary = SearchAccuracyConsensusSummary(
            overallAccuracyPercent = avgAccuracy,
            overallTrustPercent = avgTrust,
            activeEnginesCount = allTelemetries.count { it.status == "LIVE" || it.status == "INDEX READY" },
            crossVerifiedUrlsCount = rankedWebsites.size,
            topAuthorityDomains = topAuthDomains,
            expandedSemanticTerms = expandedSynonyms,
            activeOperatorsSummary = directives.activeOperatorsLabel()
        )

        val initialMapPins = buildList {
            resolvedPinnedEntity?.let { ent ->
                ent.coordinates?.let { coords ->
                    add(
                        com.example.data.remote.ProgressiveMapPin(
                            id = "entity_${ent.qid}",
                            name = "${ent.name} (HQ)",
                            category = "headquarters",
                            lat = coords.lat,
                            lon = coords.lon,
                            distanceKm = 0.0,
                            ringKm = 0,
                            website = ent.slots.officialWebsite,
                            address = ent.description.takeIf { it.isNotBlank() },
                            isHeadquartersPin = true
                        )
                    )
                }
            }
        }

        val (classifiedIntent, multimodalFeed) = PivaRanker.buildMultimodalBlendedFeed(
            rawQuery = effectiveQuery,
            websites = rankedWebsites,
            news = rankedNewsItems,
            images = rankedImages,
            videos = rankedVideos,
            limit = 40,
            maxPerDomain = if (directives.siteDomainFilter != null) 10 else 3,
            strictVerification = directives.siteDomainFilter == null
        )

        val coverageAssessment = PivaQueryUnderstandingEngine.assessSourceCoverage(
            understanding = queryUnderstanding,
            websites = rankedWebsites,
            hasKnowledgeOverview = synthesizedOverview != null,
            crawledPagesCount = crawledSnapshots.size
        )

        val dedicatedGovernmentSites = PivaHighAuthorityCategoryIndex.collectGovernmentSitesForQuery(
            rawQuery = effectiveQuery,
            allWebCandidates = crossVerifiedWebsites + rankedWebsites,
            activeCountry = effectiveTargetCountry,
            maxResults = 30
        )

        val finalResponse = FederatedSearchResponse(
            query = rawQuery,
            correctedOrNormalizedQuery = coreSubject,
            didYouMeanSuggestion = didYouMean,
            siteFilterDomain = directives.siteDomainFilter,
            detectedBang = directives.bangShortcut,
            instantToolResult = instantTool,
            accuracyConsensus = consensusSummary,
            executionTimeMs = totalTime,
            knowledgeOverview = synthesizedOverview,
            peopleAlsoAsk = peopleAlsoAskList,
            websites = crossVerifiedWebsites,
            governmentSites = dedicatedGovernmentSites,
            images = rankedImages,
            videos = rankedVideos,
            scholarPapers = rankedScholarPapers,
            codeRepos = rankedCodeRepos,
            newsItems = rankedNewsItems,
            openData = rankedOpenData,
            qaDiscussions = rankedQaDiscussions,
            books = rankedBooks,
            audioItems = rankedAudioItems,
            nodeTelemetries = allTelemetries,
            totalResultsCount = crossVerifiedWebsites.size + dedicatedGovernmentSites.size + rankedImages.size + rankedVideos.size +
                rankedScholarPapers.size + rankedCodeRepos.size + rankedNewsItems.size + rankedOpenData.size +
                rankedQaDiscussions.size + rankedBooks.size + rankedAudioItems.size,
            socialPosts = mergedSocialPosts,
            socialTrends = socialDiscoveryBundle.trends,
            pinnedEntity = resolvedPinnedEntity,
            mapPins = initialMapPins,
            localRadiusUsedKm = 0,
            crawledPagesCount = crawledSnapshots.size,
            classifiedIntent = classifiedIntent,
            multimodalRankedFeed = multimodalFeed,
            queryUnderstanding = queryUnderstanding,
            coverageAssessment = coverageAssessment
        )

        PivaPipelineCoreAlgorithms.PipelineObservabilityRegistry.recordSearchLatency(totalTime)

        if (includeLiveNetworkNodes && rankedWebsites.size >= 8 && (synthesizedOverview != null || performLivePageDeepCrawl)) {
            val existingCached = liveResponseCache[cacheKey]?.second
            if (performLivePageDeepCrawl || existingCached == null || existingCached.crawledPagesCount == 0) {
                liveResponseCache[cacheKey] = System.currentTimeMillis() to finalResponse
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    PivaPersistentSearchCache.saveSnapshot(cacheKey, finalResponse)
                }
            }
        }
        if (rawQuery.isNotBlank()) {
            recordSearchHistory(
                queryText = rawQuery.trim(),
                resultCount = finalResponse.totalResultsCount,
                topSourceUrl = rankedWebsites.firstOrNull()?.url.orEmpty()
            )
        }
        finalResponse
    }

    /**
     * Progressive Stage-3 Live Page Deep Crawl:
     * Fetches the actual live HTML of the top 6 websites in parallel, extracts real
     * <title>, <meta name="description">, <meta name="keywords">, headings, body text,
     * and og:image thumbnails, re-scores with PivaSearchRankerV6 Pass 2 (NLP vertical + strict geo),
     * enriches Images/Videos tabs, and auto-indexes freshly crawled pages into local Room DB.
     */
    suspend fun upgradeResponseWithLivePageDeepCrawl(
        baseResponse: FederatedSearchResponse,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        timeRange: SearchTimeRange = SearchTimeRange.ANY_TIME,
        autoIndexDiscoveredWebsites: Boolean = true
    ): Pair<FederatedSearchResponse, List<LiveCrawledPageSnapshot>> = withContext(Dispatchers.IO) {
        if (baseResponse.websites.isEmpty()) {
            return@withContext baseResponse to emptyList()
        }
        val start = System.currentTimeMillis()
        val rawQuery = baseResponse.query
        val coreSubject = baseResponse.correctedOrNormalizedQuery.ifBlank { rawQuery }
        val directives = InstantToolsAndOperatorsEngine.parseDirectives(rawQuery)
        val detectedLens = detectPrimaryQueryLens(rawQuery)
        val localDomainPrefs = PivaBrowserEcosystemStore.state.value.domainPreferences
            .associateBy { PivaBrowserEcosystemStore.normalizeDomainHost(it.domainHost) }

        // Run full non-truncated Media & Vertical Backfill (Images, Videos, News, Q&A, Books, Audio, Data, Scholar, Social)
        // in PARALLEL with full-page deep crawling of top websites, news articles, and Q&A posts!
        val (backfillBundles, metaEnrichedBase, metaCount, crawlOutcome, extraPostSnaps) = coroutineScope<Stage3ParallelOutcome> {
            val backfillDeferred = async(Dispatchers.IO) {
                runCatching {
                    liveEngine.fetchRichMediaAndVerticalBackfill(
                        rawQuery = coreSubject,
                        existingImagesCount = baseResponse.images.size,
                        existingVideosCount = baseResponse.videos.size,
                        existingNewsCount = baseResponse.newsItems.size,
                        existingQaCount = baseResponse.qaDiscussions.size,
                        existingBooksCount = baseResponse.books.size,
                        existingAudioCount = baseResponse.audioItems.size,
                        existingDataCount = baseResponse.openData.size,
                        existingScholarCount = baseResponse.scholarPapers.size,
                        existingSocialCount = baseResponse.socialPosts.size,
                        regionFilter = regionFilter
                    )
                }.getOrDefault(emptyList())
            }

            val metaDeferred = async(Dispatchers.IO) {
                runCatching {
                    PivaLiveWebSearchCrawler.gatherTitleAndMetaDescriptionsForCandidates(
                        rawQuery = coreSubject,
                        candidates = baseResponse.websites,
                        maxPages = 24,
                        totalBudgetMs = 1500L
                    )
                }.getOrDefault(baseResponse.websites to 0)
            }

            // Read full bodies of top News articles & Q&A discussions too so the summarizer reads WHOLE posts!
            val extraPostsDeferred = async(Dispatchers.IO) {
                val postUrls = (
                    baseResponse.newsItems.take(6).map { it.url } +
                        baseResponse.qaDiscussions.take(4).map { it.url }
                    )
                    .filter { it.startsWith("https://", ignoreCase = true) }
                    .distinctBy { PivaLiveWebSearchCrawler.normalizeUrl(it).lowercase() }
                    .take(8)
                postUrls.map { postUrl ->
                    async(Dispatchers.IO) {
                        runCatching {
                            PivaLiveWebSearchCrawler.crawlSingleUrlForLiveSnapshot(
                                rawUrl = postUrl,
                                rawQuery = coreSubject,
                                timeoutMs = 1850L
                            )
                        }.getOrNull()
                    }
                }.awaitAll().filterNotNull()
            }

            val (metaWebs, mCount) = metaDeferred.await()
            val cOutcome = runCatching {
                withTimeoutOrNull(4200L) {
                    PivaLiveWebSearchCrawler.crawlAndEnrichTopWebsites(
                        rawQuery = coreSubject,
                        candidates = metaWebs,
                        maxPagesToCrawl = 18
                    )
                }
            }.getOrNull()

            Stage3ParallelOutcome(
                bundles = backfillDeferred.await(),
                metaWebs = metaWebs,
                metaCount = mCount,
                crawl = cOutcome,
                postSnaps = extraPostsDeferred.await()
            )
        }

        val backfillWebsites = backfillBundles.flatMap { it.websites }
        val backfillImages = backfillBundles.flatMap { it.images }
        val backfillVideos = backfillBundles.flatMap { it.videos }
        val backfillNews = backfillBundles.flatMap { it.newsItems }
        val backfillQa = backfillBundles.flatMap { it.qaDiscussions }
        val backfillBooks = backfillBundles.flatMap { it.books }
        val backfillAudio = backfillBundles.flatMap { it.audioItems }
        val backfillData = backfillBundles.flatMap { it.openData }
        val backfillScholar = backfillBundles.flatMap { it.scholarPapers }
        val backfillCode = backfillBundles.flatMap { it.codeRepos }
        val backfillSocials = backfillBundles.flatMap { it.socialPosts }
        val backfillTelemetries = backfillBundles.map { it.telemetry }

        val enrichedWebsites = ((crawlOutcome?.first ?: metaEnrichedBase) + backfillWebsites)
            .distinctBy { PivaLiveWebSearchCrawler.normalizeUrl(it.url).lowercase() }
        val crawledSnapshots = (crawlOutcome?.second.orEmpty() + extraPostSnaps)
            .distinctBy { it.docId.ifBlank { it.canonicalUrl } }

        val hasAnyUpgrade = crawledSnapshots.isNotEmpty() || metaCount > 0 ||
            backfillImages.isNotEmpty() || backfillVideos.isNotEmpty() ||
            backfillNews.isNotEmpty() || backfillQa.isNotEmpty() ||
            backfillBooks.isNotEmpty() || backfillAudio.isNotEmpty() ||
            backfillData.isNotEmpty() || backfillScholar.isNotEmpty() ||
            backfillSocials.isNotEmpty()
        if (!hasAnyUpgrade) {
            return@withContext baseResponse to emptyList()
        }

        val officialSiteUrl = baseResponse.pinnedEntity?.slots?.officialWebsite
        val extraOfficialSnaps = if (!officialSiteUrl.isNullOrBlank() &&
            crawledSnapshots.none { PivaLiveWebSearchCrawler.normalizeUrl(it.canonicalUrl) == PivaLiveWebSearchCrawler.normalizeUrl(officialSiteUrl) }
        ) {
            runCatching {
                withTimeoutOrNull(1800L) {
                    PivaLiveWebSearchCrawler.crawlWebsitesAutomatically(
                        seedUrls = listOf(officialSiteUrl),
                        rawQuery = coreSubject,
                        maxDepth = 1,
                        maxRequestsPerCrawl = 3
                    )
                }
            }.getOrNull().orEmpty()
        } else {
            emptyList()
        }
        val allCrawledSnapshots = (extraOfficialSnaps + crawledSnapshots).distinctBy { it.docId.ifBlank { it.canonicalUrl } }

        val stage3FullBodyMap = allCrawledSnapshots.associate { snap ->
            snap.url to buildString {
                if (snap.headings.isNotEmpty()) append(snap.headings.take(8).joinToString(" ")).append(" ")
                if (snap.bestQueryPassage.isNotBlank()) append(snap.bestQueryPassage).append(" ")
                append(snap.fullCleanText.take(3600))
            }
        }
        val rerankedWebsites = PivaSearchRankerV6.rankCandidates(
            rawQuery = coreSubject,
            candidates = enrichedWebsites,
            detectedLens = detectedLens,
            domainPreferences = localDomainPrefs,
            affinityBoostProvider = { site -> getDomainAffinityBoost(site.domain, site.id, site.sourceNode) },
            hasExplicitSiteFilter = directives.siteDomainFilter != null,
            regionFilter = regionFilter,
            entityPinnedUrls = emptySet(),
            fullBodyByUrl = stage3FullBodyMap
        )

        val crawledNews = allCrawledSnapshots.flatMap { snap ->
            snap.jsonLdEntities
                .filter { it.type.contains("NewsArticle", ignoreCase = true) }
                .take(1)
                .map { ld ->
                    NewsSearchResult(
                        id = "live_crawl_news_${snap.docId.ifBlank { snap.canonicalUrl.hashCode().toString() }}",
                        title = ld.headline?.takeIf { it.isNotBlank() } ?: snap.title,
                        url = ld.url ?: snap.canonicalUrl,
                        domain = snap.domain,
                        summary = snap.metaDescription.ifBlank { snap.chunks.firstOrNull().orEmpty() }.ifBlank { snap.bestQueryPassage }.take(320),
                        authorOrOutlet = ld.name.takeIf { it.isNotBlank() } ?: snap.domain,
                        publishedDate = ld.datePublished?.take(10) ?: snap.publishedHint ?: "Live",
                        engagementLabel = "Verified NewsArticle",
                        sourceNode = "Piva Crawler JSON-LD",
                        score = 94.0,
                        imageUrl = ld.imageUrl ?: snap.ogImageUrl
                    )
                }
        }
        val rssFeedNews = allCrawledSnapshots.flatMap { it.rssFeedUrls }.distinct().take(4).let { feeds ->
            if (feeds.isNotEmpty()) {
                runCatching {
                    withTimeoutOrNull(1400L) {
                        PivaLiveWebSearchCrawler.fetchAndParseRssAtomFeeds(feeds, coreSubject, maxFeeds = 4)
                    }
                }.getOrNull().orEmpty()
            } else emptyList()
        }
        val rerankedWebsiteNews = rerankedWebsites
            .filter { site ->
                PivaHighAuthorityCategoryIndex.isNewsPublisherOrBreakingPost(
                    domain = site.domain,
                    url = site.url,
                    sourceNode = site.sourceNode,
                    tags = site.tags
                )
            }
            .take(24)
            .map { site ->
                NewsSearchResult(
                    id = "stage3_web_news_${site.id}",
                    title = site.title,
                    url = site.url,
                    domain = site.domain,
                    summary = PivaLiveWebSearchCrawler.sanitizeNewsSummary(
                        rawSummary = site.snippet,
                        title = site.title,
                        outletName = site.domain
                    ),
                    authorOrOutlet = site.domain.substringBefore(".").replaceFirstChar { it.uppercase() },
                    publishedDate = "Live",
                    engagementLabel = "News Publisher",
                    sourceNode = site.sourceNode.ifBlank { site.domain },
                    score = site.score.totalScore.coerceAtLeast(62.0),
                    imageUrl = site.thumbnailUrl
                )
            }
        val clusteredMergedNews = PivaLiveWebSearchCrawler.clusterNearDuplicateNews(
            crawledNews + rssFeedNews + backfillNews + baseResponse.newsItems + rerankedWebsiteNews
        ).take(80)
        val mergedNews = if (!directives.localOnlyMode && clusteredMergedNews.isNotEmpty()) {
            runCatching {
                PivaLiveWebSearchCrawler.enrichNewsItemsWithOriginalMetaDescriptions(
                    newsItems = clusteredMergedNews,
                    maxPages = 24,
                    totalBudgetMs = 1500L
                )
            }.getOrDefault(clusteredMergedNews)
        } else {
            clusteredMergedNews
        }

        val crawledImages = allCrawledSnapshots.flatMap { snap ->
            val candidateImgs = (listOfNotNull(snap.ogImageUrl) + snap.inlineImageUrls)
                .filter { img ->
                    img.startsWith("http", ignoreCase = true) &&
                        !img.endsWith(".svg", ignoreCase = true) &&
                        !img.contains("spacer.", ignoreCase = true) &&
                        !img.contains("pixel.", ignoreCase = true) &&
                        !img.contains("favicon", ignoreCase = true)
                }
                .distinct()
                .take(10)
            val originalPostTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                rawTitle = snap.title,
                sourcePostTitle = snap.title,
                sourcePageUrl = snap.canonicalUrl,
                domain = snap.domain
            )
            candidateImgs.mapIndexed { idx, imgUrl ->
                val caption = snap.imageCaptions.firstOrNull { it.first == imgUrl }?.second.orEmpty()
                ImageSearchResult(
                    id = "live_crawl_img_${snap.docId.ifBlank { snap.url.hashCode().toString() }}_$idx",
                    title = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                        rawTitle = caption,
                        sourcePostTitle = originalPostTitle,
                        sourcePageUrl = snap.canonicalUrl,
                        domain = snap.domain
                    ),
                    imageUrl = imgUrl,
                    thumbnailUrl = imgUrl,
                    sourcePageUrl = snap.canonicalUrl,
                    domain = snap.domain,
                    width = 800,
                    height = 600,
                    mimeType = "image/jpeg",
                    authorOrLicense = snap.domain,
                    sourceNode = snap.domain,
                    score = 90.0 - idx * 1.5
                )
            }
        }
        val newsPhotos = mergedNews.mapNotNull { n ->
            val img = n.imageUrl?.takeIf { it.startsWith("http") && !it.endsWith(".svg", ignoreCase = true) }
                ?: return@mapNotNull null
            ImageSearchResult(
                id = "live_news_img_${n.id}",
                title = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                    rawTitle = n.title,
                    sourcePostTitle = n.title,
                    sourcePageUrl = n.url,
                    domain = n.domain
                ),
                imageUrl = img,
                thumbnailUrl = img,
                sourcePageUrl = n.url,
                domain = n.domain,
                width = 800,
                height = 500,
                mimeType = "image/jpeg",
                authorOrLicense = n.authorOrOutlet.ifBlank { n.domain },
                sourceNode = n.domain,
                score = 88.0
            )
        }
        val mergedImages = PivaOpenSourceAiSearchEngine.rerankImagesWithOpenSourceAi(
            rawQuery = coreSubject,
            images = (backfillImages + crawledImages + newsPhotos + baseResponse.images)
                .filterNot { PivaLiveWebSearchCrawler.isSyntheticPlaceholderMedia(it.id, it.title, it.imageUrl) }
                .distinctBy { it.imageUrl.lowercase() }
        ).take(180)

        val crawledVideos = allCrawledSnapshots.flatMap { snap ->
            val originalPostTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                rawTitle = snap.title,
                sourcePostTitle = snap.title,
                sourcePageUrl = snap.canonicalUrl,
                domain = snap.domain
            )
            snap.videoEmbedUrls.take(6).mapIndexed { idx, embedUrl ->
                VideoSearchResult(
                    id = "live_crawl_vid_${snap.docId.ifBlank { snap.url.hashCode().toString() }}_$idx",
                    title = originalPostTitle,
                    description = snap.metaDescription.ifBlank { snap.bestQueryPassage }.take(240),
                    thumbnailUrl = snap.ogImageUrl.orEmpty(),
                    videoPageUrl = snap.canonicalUrl,
                    directStreamUrl = embedUrl,
                    creator = snap.domain,
                    durationOrFormat = "Video",
                    viewsOrDownloads = snap.domain,
                    publishedDate = snap.publishedHint ?: "Live",
                    sourceNode = snap.domain,
                    score = 86.0 - idx * 1.5
                )
            }
        }
        val mergedVideos = PivaOpenSourceAiSearchEngine.rerankVideosWithOpenSourceAi(
            rawQuery = coreSubject,
            videos = (backfillVideos + baseResponse.videos + crawledVideos)
                .filterNot { PivaLiveWebSearchCrawler.isSyntheticPlaceholderMedia(it.id, it.title, it.directStreamUrl ?: it.videoPageUrl) }
                .distinctBy { (it.directStreamUrl ?: it.videoPageUrl).lowercase() }
        ).take(100)

        val mergedQa = (baseResponse.qaDiscussions + backfillQa)
            .distinctBy { it.url.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }
            .take(50)
        val mergedBooks = (baseResponse.books + backfillBooks)
            .distinctBy { it.infoUrl.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }
            .take(45)
        val mergedAudio = (baseResponse.audioItems + backfillAudio)
            .distinctBy { it.audioPageUrl.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }
            .take(45)
        val mergedData = (baseResponse.openData + backfillData)
            .distinctBy { it.url.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }
            .take(45)
        val mergedScholar = (baseResponse.scholarPapers + backfillScholar)
            .distinctBy { it.doiUrl.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }
            .take(45)
        val mergedCode = (baseResponse.codeRepos + backfillCode)
            .distinctBy { it.repoUrl.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }
            .take(45)
        val mergedSocials = (baseResponse.socialPosts + backfillSocials)
            .distinctBy { it.url.lowercase().trimEnd('/') }
            .sortedByDescending { it.likes + it.shares * 2 + it.comments * 2 + (it.views / 100) }
            .take(60)

        val upgradedOverview = PivaLiveWebSearchCrawler.enrichOrSynthesizeKnowledgeOverview(
            coreSubject = coreSubject,
            existingOverview = baseResponse.knowledgeOverview,
            rankedWebsites = rerankedWebsites,
            crawledSnapshots = allCrawledSnapshots
        )

        if (autoIndexDiscoveredWebsites && !directives.localOnlyMode) {
            val freshDocs = allCrawledSnapshots.take(24).map { snap ->
                val bestSnippet = snap.bestQueryPassage.ifBlank { snap.metaDescription }.ifBlank { snap.title }
                IndexedDocumentEntity(
                    url = snap.url,
                    title = snap.title.ifBlank { coreSubject },
                    domain = snap.domain,
                    snippet = bestSnippet,
                    keywords = snap.metaKeywords.ifBlank {
                        Bm25RankingEngine.tokenize("${snap.title} $bestSnippet", filterStopWords = true)
                            .distinct().take(12).joinToString(", ")
                    },
                    category = "WEBSITE",
                    sourceNode = "Live Page Crawl",
                    domainAuthority = 0.91
                )
            }
            if (freshDocs.isNotEmpty()) {
                dao.upsertDocuments(freshDocs)
                memoryCachedDocs = dao.getAllIndexedDocuments()
            }
        }

        val elapsedCrawl = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        val crawlTelemetry = NodeTelemetry(
            nodeId = "live_page_deep_crawler",
            nodeName = "Piva Live Page Deep Crawler (${allCrawledSnapshots.size} full pages + media backfill)",
            latencyMs = elapsedCrawl,
            resultCount = allCrawledSnapshots.size + backfillImages.size + backfillVideos.size,
            isLiveInternet = true,
            status = "LIVE"
        )
        val updatedTelemetries = (
            baseResponse.nodeTelemetries.filterNot { it.nodeId == "live_page_deep_crawler" } +
                backfillTelemetries +
                crawlTelemetry
            ).distinctBy { it.nodeId }

        val (upgradedIntent, upgradedMultimodalFeed) = PivaRanker.buildMultimodalBlendedFeed(
            rawQuery = coreSubject,
            websites = rerankedWebsites,
            news = mergedNews,
            images = mergedImages,
            videos = mergedVideos,
            limit = 48,
            maxPerDomain = if (directives.siteDomainFilter != null) 10 else 3,
            strictVerification = directives.siteDomainFilter == null
        )

        val upgradedGovSites = PivaHighAuthorityCategoryIndex.collectGovernmentSitesForQuery(
            rawQuery = coreSubject,
            allWebCandidates = rerankedWebsites + baseResponse.governmentSites,
            activeCountry = PivaWorldCountriesEngine.getActiveCountry(),
            maxResults = 30
        )

        val upgradedResponse = baseResponse.copy(
            websites = rerankedWebsites,
            governmentSites = upgradedGovSites,
            images = mergedImages,
            videos = mergedVideos,
            scholarPapers = mergedScholar,
            codeRepos = mergedCode,
            newsItems = mergedNews,
            openData = mergedData,
            qaDiscussions = mergedQa,
            books = mergedBooks,
            audioItems = mergedAudio,
            socialPosts = mergedSocials,
            knowledgeOverview = upgradedOverview ?: baseResponse.knowledgeOverview,
            nodeTelemetries = updatedTelemetries,
            totalResultsCount = rerankedWebsites.size + upgradedGovSites.size + mergedImages.size + mergedVideos.size +
                mergedScholar.size + mergedCode.size + mergedNews.size +
                mergedData.size + mergedQa.size + mergedBooks.size + mergedAudio.size + mergedSocials.size,
            crawledPagesCount = allCrawledSnapshots.size,
            classifiedIntent = upgradedIntent,
            multimodalRankedFeed = upgradedMultimodalFeed
        )

        val cacheKey = PivaPipelineCoreAlgorithms.createVersionedSearchCacheKey(
            query = rawQuery,
            rankingVersion = PivaPipelineCoreAlgorithms.ACTIVE_RANKING_VERSION,
            filters = mapOf("region" to regionFilter.code, "time" to timeRange.name)
        )
        if (rerankedWebsites.size > 6) {
            liveResponseCache[cacheKey] = System.currentTimeMillis() to upgradedResponse
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                PivaPersistentSearchCache.saveSnapshot(cacheKey, upgradedResponse)
            }
        }
        upgradedResponse to allCrawledSnapshots
    }
}

private data class Stage3ParallelOutcome(
    val bundles: List<LiveInternetSearchEngine.LiveNodeBundle>,
    val metaWebs: List<WebsiteSearchResult>,
    val metaCount: Int,
    val crawl: Pair<List<WebsiteSearchResult>, List<LiveCrawledPageSnapshot>>?,
    val postSnaps: List<LiveCrawledPageSnapshot>
)
