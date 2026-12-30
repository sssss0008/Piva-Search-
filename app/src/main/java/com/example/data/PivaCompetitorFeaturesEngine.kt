package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

// ==================== 1. SEARCH FILTERS (GOOGLE / DUCKDUCKGO / KAGI STYLE) ====================

enum class SearchTimeRange(val label: String, val queryHint: String, val dorkHint: String) {
    ANY_TIME("Any Time", "", ""),
    PAST_24H("Past 24h", "today latest", "24h"),
    PAST_WEEK("Past Week", "this week", "7d"),
    PAST_MONTH("Past Month", "this month 2026", "30d"),
    PAST_YEAR("Past Year", "2026", "1y")
}

enum class SearchRegionFilter(val label: String, val code: String, val countryHint: String) {
    GLOBAL("Global", "ALL", ""),
    NEPAL("Nepal", "NP", "Nepal"),
    INDIA("India", "IN", "India"),
    USA("USA", "US", "United States"),
    UK("UK", "GB", "United Kingdom"),
    EUROPE("Europe", "EU", "Europe"),
    JAPAN("Japan", "JP", "Japan")
}

enum class SafeSearchLevel(val label: String) {
    MODERATE("Moderate"),
    STRICT("Strict"),
    OFF("Off")
}

data class AdvancedSearchFilterState(
    val timeRange: SearchTimeRange = SearchTimeRange.ANY_TIME,
    val region: SearchRegionFilter = SearchRegionFilter.GLOBAL,
    val selectedCountryCode: String = "ALL",
    val safeSearch: SafeSearchLevel = SafeSearchLevel.MODERATE,
    val fileTypeFilter: String = "" // "", "pdf", "doc", "csv", "json", "md"
)

// ==================== 2. KAGI-STYLE DOMAIN RANKING RULES ====================

enum class DomainRuleAction(val label: String, val scoreDelta: Double, val badgeHex: Long) {
    PINNED("Pinned (+50)", 50.0, 0xFF10B981),
    BOOSTED("Boosted (+25)", 25.0, 0xFF0EA5E9),
    LOWERED("Lowered (-25)", -25.0, 0xFFF59E0B),
    BLOCKED("Blocked (Hidden)", -9999.0, 0xFFEF4444)
}

data class DomainRankingRule(
    val domain: String,
    val action: DomainRuleAction,
    val updatedAtMs: Long = System.currentTimeMillis()
)

// ==================== 3. PERPLEXITY-STYLE RESEARCH SPACES / COLLECTIONS ====================

data class ResearchSpaceItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String,
    val url: String,
    val snippet: String,
    val note: String = "",
    val addedAtMs: Long = System.currentTimeMillis()
)

data class ResearchSpace(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val description: String,
    val accentHex: Long = 0xFF0EA5E9,
    val items: List<ResearchSpaceItem> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

// ==================== 4. POCKET / SAFARI OFFLINE READING LIST ====================

data class OfflineArticleSnapshot(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String,
    val url: String,
    val domain: String,
    val summary: String,
    val fullText: String,
    val wordCount: Int,
    val isRead: Boolean = false,
    val savedAtMs: Long = System.currentTimeMillis()
)

// ==================== 5. OPERA / VIVALDI SPEED DIAL BOOKMARKS ====================

data class SpeedDialTile(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String,
    val url: String,
    val domain: String,
    val category: String = "Favorite"
)

// ==================== 6. LIVE RSS / ATOM DISCOVER NEWS READER ====================

data class RssFeedSource(
    val id: String,
    val name: String,
    val feedUrl: String,
    val domain: String,
    val category: String,
    val isCustom: Boolean = false
)

data class RssNewsArticle(
    val title: String,
    val url: String,
    val sourceName: String,
    val sourceDomain: String,
    val category: String,
    val publishedLabel: String,
    val summary: String
)

// ==================== 7. LIVE DEVTOOLS / HTTP / SECURITY / SEO INSPECTOR ====================

data class LiveSiteInspectionReport(
    val requestedUrl: String,
    val finalUrl: String,
    val domain: String,
    val statusCode: Int,
    val protocol: String,
    val latencyMs: Long,
    val contentType: String,
    val contentLengthBytes: Long,
    val serverHeader: String,
    val securityGrade: String,
    val securityScore: Int,
    val securityChecks: List<Pair<String, Boolean>>,
    val pageTitle: String,
    val metaDescription: String,
    val canonicalUrl: String,
    val ogImageUrl: String,
    val headings: List<String>,
    val extractedLinksCount: Int,
    val sampleLinks: List<String>,
    val responseHeaders: List<Pair<String, String>>,
    val errorMessage: String? = null
)

// ==================== 8. LIVE DICTIONARY & GLOBAL MARKETS ====================

data class DictionaryEntryResult(
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val definitions: List<String>,
    val synonyms: List<String>,
    val example: String,
    val sourceLabel: String
)

data class MarketQuoteItem(
    val symbol: String,
    val name: String,
    val priceUsd: Double,
    val change24hPct: Double,
    val category: String
)

data class LiveMarketPulse(
    val cryptoQuotes: List<MarketQuoteItem>,
    val forexPerUsd: Map<String, Double>,
    val isLiveNetwork: Boolean,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Unified engine providing all major competitor capabilities missing from standard mobile search apps:
 * - Live RSS/Atom Discover News Aggregator (Vivaldi / Brave News / Perplexity Discover)
 * - Kagi-style Domain Pin / Boost / Lower / Block Ranking Rules
 * - Perplexity-style Research Spaces & Markdown Export
 * - Pocket/Safari Offline Reading List Snapshots
 * - Opera/Vivaldi Customizable Speed Dial Grid
 * - Live Chrome-DevTools-style HTTP/TLS/Security Header/SEO Site Inspector
 * - Live Dictionary (api.dictionaryapi.dev) & Live Crypto/Forex Market Pulse
 * - Pure-Kotlin QR Matrix Pattern Generator
 */
object PivaCompetitorFeaturesEngine {

    private const val PREFS_NAME = "piva_competitor_superhub_v1"
    private const val KEY_DOMAIN_RULES = "domain_rules_json"
    private const val KEY_SPACES = "research_spaces_json"
    private const val KEY_READING_LIST = "offline_reading_list_json"
    private const val KEY_SPEED_DIAL = "speed_dial_tiles_json"
    private const val KEY_CUSTOM_FEEDS = "custom_rss_feeds_json"

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "PivaSearchBot/4.0 (Android; Private Open-Web Reader & RSS)")
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, application/json, text/html;q=0.9, */*;q=0.8")
                .build()
            chain.proceed(req)
        }
        .build()

    val defaultRssFeeds: List<RssFeedSource> = listOf(
        RssFeedSource("rss_bbc_world", "BBC World News", "https://feeds.bbci.co.uk/news/world/rss.xml", "bbc.com", "World"),
        RssFeedSource("rss_hn", "Hacker News Frontpage", "https://hnrss.org/frontpage", "news.ycombinator.com", "Tech"),
        RssFeedSource("rss_bbc_tech", "BBC Technology", "https://feeds.bbci.co.uk/news/technology/rss.xml", "bbc.com", "Tech"),
        RssFeedSource("rss_science", "ScienceDaily Top", "https://www.sciencedaily.com/rss/top/science.xml", "sciencedaily.com", "Science"),
        RssFeedSource("rss_nepal_ok", "OnlineKhabar English", "https://english.onlinekhabar.com/feed", "english.onlinekhabar.com", "Nepal"),
        RssFeedSource("rss_bbc_biz", "BBC Business & Finance", "https://feeds.bbci.co.uk/news/business/rss.xml", "bbc.com", "Finance"),
        RssFeedSource("rss_nasa", "NASA Breaking News", "https://www.nasa.gov/rss/dyn/breaking_news.rss", "nasa.gov", "Science"),
        RssFeedSource("rss_devto", "DEV Community Coding", "https://dev.to/feed", "dev.to", "Coding")
    )

    val defaultSpeedDialTiles: List<SpeedDialTile> = listOf(
        SpeedDialTile("sd_wiki", "Wikipedia", "https://en.wikipedia.org", "en.wikipedia.org", "Knowledge"),
        SpeedDialTile("sd_github", "GitHub", "https://github.com", "github.com", "Coding"),
        SpeedDialTile("sd_yt", "YouTube", "https://www.youtube.com", "youtube.com", "Video"),
        SpeedDialTile("sd_bbc", "BBC News", "https://www.bbc.com/news", "bbc.com", "News"),
        SpeedDialTile("sd_arxiv", "arXiv Papers", "https://arxiv.org", "arxiv.org", "Research"),
        SpeedDialTile("sd_osm", "OpenStreetMap", "https://www.openstreetmap.org", "openstreetmap.org", "Maps"),
        SpeedDialTile("sd_reddit", "Reddit", "https://www.reddit.com", "reddit.com", "Social"),
        SpeedDialTile("sd_mdn", "MDN Web Docs", "https://developer.mozilla.org", "developer.mozilla.org", "Coding")
    )

    // ==================== KAGI-STYLE DOMAIN RULES ====================

    fun loadDomainRules(context: Context?): List<DomainRankingRule> {
        if (context == null) return defaultDomainRules()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_DOMAIN_RULES, null)
            ?: return defaultDomainRules()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val action = DomainRuleAction.entries.firstOrNull { it.name == obj.optString("action") }
                    ?: return@mapNotNull null
                DomainRankingRule(
                    domain = normalizeDomain(obj.optString("domain")),
                    action = action,
                    updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(defaultDomainRules())
    }

    fun saveDomainRules(context: Context?, rules: List<DomainRankingRule>) {
        if (context == null) return
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(
                JSONObject()
                    .put("domain", normalizeDomain(r.domain))
                    .put("action", r.action.name)
                    .put("updatedAtMs", r.updatedAtMs)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DOMAIN_RULES, arr.toString()).apply()
    }

    private fun defaultDomainRules(): List<DomainRankingRule> = listOf(
        DomainRankingRule("wikipedia.org", DomainRuleAction.BOOSTED),
        DomainRankingRule("github.com", DomainRuleAction.BOOSTED),
        DomainRankingRule("developer.mozilla.org", DomainRuleAction.BOOSTED)
    )

    fun normalizeDomain(input: String): String {
        val cleaned = input.trim().lowercase(Locale.US)
        val host = if (cleaned.contains("://")) {
            runCatching { URI(cleaned).host ?: cleaned }.getOrDefault(cleaned)
        } else {
            cleaned.substringBefore("/")
        }
        return host.removePrefix("www.").trim()
    }

    /**
     * Applies Kagi-style Pin/Boost/Lower/Block rules directly to any list of ranked WebsiteSearchResults.
     */
    fun applyDomainRulesToWebsiteResults(
        results: List<WebsiteSearchResult>,
        rules: List<DomainRankingRule>
    ): List<WebsiteSearchResult> {
        if (rules.isEmpty()) return results
        val normalizedMap = rules.associateBy { normalizeDomain(it.domain) }
        return results.mapNotNull { item ->
            val dom = normalizeDomain(item.domain.ifBlank { item.url })
            val matchedRule = normalizedMap.entries.firstOrNull { (ruleDom, _) ->
                dom == ruleDom || dom.endsWith(".$ruleDom")
            }?.value
            when (matchedRule?.action) {
                DomainRuleAction.BLOCKED -> null
                DomainRuleAction.PINNED,
                DomainRuleAction.BOOSTED,
                DomainRuleAction.LOWERED -> {
                    val delta = matchedRule.action.scoreDelta
                    val updatedScore = (item.score.totalScore + delta).coerceAtLeast(0.1)
                    item.copy(
                        score = item.score.copy(totalScore = updatedScore)
                    )
                }
                null -> item
            }
        }.sortedByDescending { it.score.totalScore }
    }

    // ==================== PERPLEXITY RESEARCH SPACES ====================

    fun loadResearchSpaces(context: Context?): List<ResearchSpace> {
        if (context == null) return defaultSpaces()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_SPACES, null)
            ?: return defaultSpaces()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                val items = (0 until itemsArr.length()).mapNotNull { j ->
                    val itObj = itemsArr.optJSONObject(j) ?: return@mapNotNull null
                    ResearchSpaceItem(
                        id = itObj.optString("id"),
                        title = itObj.optString("title"),
                        url = itObj.optString("url"),
                        snippet = itObj.optString("snippet"),
                        note = itObj.optString("note"),
                        addedAtMs = itObj.optLong("addedAtMs", System.currentTimeMillis())
                    )
                }
                ResearchSpace(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    description = obj.optString("description"),
                    accentHex = obj.optLong("accentHex", 0xFF0EA5E9),
                    items = items,
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(defaultSpaces())
    }

    fun saveResearchSpaces(context: Context?, spaces: List<ResearchSpace>) {
        if (context == null) return
        val arr = JSONArray()
        spaces.forEach { sp ->
            val itemsArr = JSONArray()
            sp.items.forEach { it ->
                itemsArr.put(
                    JSONObject()
                        .put("id", it.id)
                        .put("title", it.title)
                        .put("url", it.url)
                        .put("snippet", it.snippet)
                        .put("note", it.note)
                        .put("addedAtMs", it.addedAtMs)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", sp.id)
                    .put("name", sp.name)
                    .put("description", sp.description)
                    .put("accentHex", sp.accentHex)
                    .put("items", itemsArr)
                    .put("createdAtMs", sp.createdAtMs)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SPACES, arr.toString()).apply()
    }

    fun exportSpaceToMarkdown(space: ResearchSpace): String = buildString {
        appendLine("# ${space.name}")
        if (space.description.isNotBlank()) appendLine("_${space.description}_")
        appendLine()
        if (space.items.isEmpty()) {
            appendLine("No items saved in this space yet.")
        } else {
            space.items.forEachIndexed { idx, item ->
                appendLine("${idx + 1}. **[${item.title}](${item.url})**")
                if (item.snippet.isNotBlank()) appendLine("   > ${item.snippet.take(240)}")
                if (item.note.isNotBlank()) appendLine("   - Note: ${item.note}")
                appendLine()
            }
        }
    }

    private fun defaultSpaces(): List<ResearchSpace> = listOf(
        ResearchSpace(
            id = "space_general",
            name = "Deep Research & Bookmarks",
            description = "Organize web findings, citations, and AI notes in one place",
            accentHex = 0xFF0EA5E9
        ),
        ResearchSpace(
            id = "space_coding",
            name = "Engineering & Docs",
            description = "Saved repositories, API references, and architecture notes",
            accentHex = 0xFF8B5CF6
        )
    )

    // ==================== POCKET / SAFARI OFFLINE READING LIST ====================

    fun loadOfflineReadingList(context: Context?): List<OfflineArticleSnapshot> {
        if (context == null) return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_READING_LIST, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                OfflineArticleSnapshot(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    url = obj.optString("url"),
                    domain = obj.optString("domain"),
                    summary = obj.optString("summary"),
                    fullText = obj.optString("fullText"),
                    wordCount = obj.optInt("wordCount", 0),
                    isRead = obj.optBoolean("isRead", false),
                    savedAtMs = obj.optLong("savedAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveOfflineReadingList(context: Context?, list: List<OfflineArticleSnapshot>) {
        if (context == null) return
        val arr = JSONArray()
        list.take(60).forEach { art ->
            arr.put(
                JSONObject()
                    .put("id", art.id)
                    .put("title", art.title)
                    .put("url", art.url)
                    .put("domain", art.domain)
                    .put("summary", art.summary)
                    .put("fullText", art.fullText.take(12_000))
                    .put("wordCount", art.wordCount)
                    .put("isRead", art.isRead)
                    .put("savedAtMs", art.savedAtMs)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_READING_LIST, arr.toString()).apply()
    }

    suspend fun fetchAndCaptureOfflineArticle(url: String, fallbackTitle: String = "", fallbackSnippet: String = ""): OfflineArticleSnapshot =
        withContext(Dispatchers.IO) {
            val normalizedUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            val domain = normalizeDomain(normalizedUrl)
            val html = runCatching {
                val req = Request.Builder().url(normalizedUrl).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string()?.take(200_000) else null
                }
            }.getOrNull()

            if (html.isNullOrBlank()) {
                val text = fallbackSnippet.ifBlank { "Offline bookmark saved for $normalizedUrl. Re-fetch when online to download full article text." }
                return@withContext OfflineArticleSnapshot(
                    title = fallbackTitle.ifBlank { domain },
                    url = normalizedUrl,
                    domain = domain,
                    summary = text.take(220),
                    fullText = text,
                    wordCount = text.split(Regex("\\s+")).count { it.isNotBlank() }
                )
            }

            val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1)?.let { cleanHtmlText(it) }?.ifBlank { fallbackTitle } ?: fallbackTitle.ifBlank { domain }
            val stripped = html
                .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<nav[\\s\\S]*?</nav>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<footer[\\s\\S]*?</footer>", RegexOption.IGNORE_CASE), " ")
            val paragraphs = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .findAll(stripped)
                .map { cleanHtmlText(it.groupValues[1]) }
                .filter { it.length >= 35 }
                .take(40)
                .toList()
            val body = if (paragraphs.isNotEmpty()) {
                paragraphs.joinToString("\n\n")
            } else {
                cleanHtmlText(stripped).take(4000).ifBlank { fallbackSnippet }
            }
            val words = body.split(Regex("\\s+")).count { it.isNotBlank() }
            OfflineArticleSnapshot(
                title = title.take(140),
                url = normalizedUrl,
                domain = domain,
                summary = body.take(240),
                fullText = body.take(12_000),
                wordCount = words
            )
        }

    // ==================== SPEED DIAL BOOKMARKS ====================

    fun loadSpeedDialTiles(context: Context?): List<SpeedDialTile> {
        if (context == null) return defaultSpeedDialTiles
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_SPEED_DIAL, null)
            ?: return defaultSpeedDialTiles
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                SpeedDialTile(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    url = obj.optString("url"),
                    domain = obj.optString("domain"),
                    category = obj.optString("category", "Favorite")
                )
            }
        }.getOrDefault(defaultSpeedDialTiles)
    }

    fun saveSpeedDialTiles(context: Context?, tiles: List<SpeedDialTile>) {
        if (context == null) return
        val arr = JSONArray()
        tiles.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("url", t.url)
                    .put("domain", t.domain)
                    .put("category", t.category)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SPEED_DIAL, arr.toString()).apply()
    }

    // ==================== LIVE RSS / ATOM DISCOVER NEWS ENGINE ====================

    fun loadCustomRssFeeds(context: Context?): List<RssFeedSource> {
        if (context == null) return emptyList()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_CUSTOM_FEEDS, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                RssFeedSource(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    feedUrl = obj.optString("feedUrl"),
                    domain = obj.optString("domain"),
                    category = obj.optString("category", "Custom"),
                    isCustom = true
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomRssFeeds(context: Context?, feeds: List<RssFeedSource>) {
        if (context == null) return
        val arr = JSONArray()
        feeds.forEach { f ->
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("feedUrl", f.feedUrl)
                    .put("domain", f.domain)
                    .put("category", f.category)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CUSTOM_FEEDS, arr.toString()).apply()
    }

    suspend fun fetchLiveRssDiscoverFeed(
        sources: List<RssFeedSource>,
        categoryFilter: String = "All"
    ): List<RssNewsArticle> = withContext(Dispatchers.IO) {
        val targetSources = if (categoryFilter == "All") {
            sources
        } else {
            sources.filter { it.category.equals(categoryFilter, ignoreCase = true) }
        }
        coroutineScope {
            targetSources.map { src ->
                async {
                    runCatching {
                        val req = Request.Builder().url(src.feedUrl).get().build()
                        val xml = httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) resp.body?.string()?.take(240_000) else null
                        } ?: return@runCatching emptyList()
                        parseRssOrAtomXml(xml, src)
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten().distinctBy { it.url }.take(60)
        }
    }

    fun parseRssOrAtomXml(xml: String, source: RssFeedSource): List<RssNewsArticle> {
        val results = mutableListOf<RssNewsArticle>()
        // Support RSS <item> and Atom <entry>
        val itemRegex = Regex("<(item|entry)\\b[^>]*>([\\s\\S]*?)</\\1>", RegexOption.IGNORE_CASE)
        for (match in itemRegex.findAll(xml).take(12)) {
            val block = match.groupValues[2]
            val title = extractXmlTag(block, "title")?.let { cleanHtmlText(it) }?.take(150).orEmpty()
            var link = extractXmlTag(block, "link")?.trim().orEmpty()
            if (link.isBlank() || !link.startsWith("http")) {
                val atomHref = Regex("<link[^>]+href=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                    .find(block)?.groupValues?.get(1)
                if (!atomHref.isNullOrBlank()) link = atomHref.trim()
            }
            if (title.isBlank() || link.isBlank()) continue
            val descRaw = extractXmlTag(block, "description")
                ?: extractXmlTag(block, "summary")
                ?: extractXmlTag(block, "content")
                ?: ""
            val pub = extractXmlTag(block, "pubDate")
                ?: extractXmlTag(block, "published")
                ?: extractXmlTag(block, "updated")
                ?: "Live"
            results.add(
                RssNewsArticle(
                    title = title,
                    url = link,
                    sourceName = source.name,
                    sourceDomain = source.domain,
                    category = source.category,
                    publishedLabel = cleanHtmlText(pub).take(26),
                    summary = cleanHtmlText(descRaw).take(220)
                )
            )
        }
        return results
    }

    private fun extractXmlTag(block: String, tag: String): String? {
        val m = Regex("<$tag\\b[^>]*>([\\s\\S]*?)</$tag>", RegexOption.IGNORE_CASE).find(block) ?: return null
        return m.groupValues[1]
            .replace("<![CDATA[", "")
            .replace("]]>", "")
            .trim()
    }

    // ==================== LIVE DEVTOOLS / HTTP / SECURITY / SEO INSPECTOR ====================

    suspend fun inspectLiveWebsite(rawUrl: String): LiveSiteInspectionReport = withContext(Dispatchers.IO) {
        val normalized = if (rawUrl.trim().startsWith("http://") || rawUrl.trim().startsWith("https://")) {
            rawUrl.trim()
        } else {
            "https://${rawUrl.trim()}"
        }
        val started = System.currentTimeMillis()
        runCatching {
            val req = Request.Builder().url(normalized).get().build()
            httpClient.newCall(req).execute().use { resp ->
                val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                val finalUrl = resp.request.url.toString()
                val domain = normalizeDomain(finalUrl)
                val body = resp.body?.string()?.take(250_000).orEmpty()
                val headersList = (0 until resp.headers.size).map { i -> resp.headers.name(i) to resp.headers.value(i) }
                val lowerHeaders = headersList.associate { (k, v) -> k.lowercase(Locale.US) to v }

                val checks = listOf(
                    "HTTPS / TLS Transport" to finalUrl.startsWith("https://"),
                    "HSTS (Strict-Transport-Security)" to lowerHeaders.containsKey("strict-transport-security"),
                    "CSP (Content-Security-Policy)" to lowerHeaders.containsKey("content-security-policy"),
                    "X-Content-Type-Options: nosniff" to (lowerHeaders["x-content-type-options"]?.contains("nosniff", true) == true),
                    "Clickjacking Guard (X-Frame / CSP)" to (lowerHeaders.containsKey("x-frame-options") || lowerHeaders["content-security-policy"]?.contains("frame-ancestors", true) == true),
                    "Referrer-Policy Configured" to lowerHeaders.containsKey("referrer-policy")
                )
                val passed = checks.count { it.second }
                val score = ((passed * 100.0) / checks.size).toInt()
                val grade = when {
                    score >= 95 -> "A+"
                    score >= 80 -> "A"
                    score >= 65 -> "B"
                    score >= 50 -> "C"
                    score >= 30 -> "D"
                    else -> "F"
                }

                val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(body)?.groupValues?.get(1)?.let { cleanHtmlText(it) }?.take(140) ?: domain
                val metaDesc = Regex("<meta[^>]+name=[\"']description[\"'][^>]+content=[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.get(1)?.let { cleanHtmlText(it) } ?: ""
                val canonical = Regex("<link[^>]+rel=[\"']canonical[\"'][^>]+href=[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.get(1) ?: finalUrl
                val ogImage = Regex("<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE)
                    .find(body)?.groupValues?.get(1) ?: ""
                val headings = Regex("<h([1-3])[^>]*>(.*?)</h\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .findAll(body)
                    .map { "H${it.groupValues[1]}: ${cleanHtmlText(it.groupValues[2]).take(90)}" }
                    .filter { it.length > 5 }
                    .take(12)
                    .toList()
                val links = Regex("<a[^>]+href=[\"'](https?://[^\"'#\\s]+)[\"']", RegexOption.IGNORE_CASE)
                    .findAll(body)
                    .map { it.groupValues[1] }
                    .distinct()
                    .toList()

                LiveSiteInspectionReport(
                    requestedUrl = normalized,
                    finalUrl = finalUrl,
                    domain = domain,
                    statusCode = resp.code,
                    protocol = resp.protocol.toString().uppercase(Locale.US),
                    latencyMs = latency,
                    contentType = resp.header("Content-Type") ?: "text/html",
                    contentLengthBytes = body.toByteArray().size.toLong(),
                    serverHeader = resp.header("Server") ?: "Protected / Hidden",
                    securityGrade = grade,
                    securityScore = score,
                    securityChecks = checks,
                    pageTitle = title,
                    metaDescription = metaDesc,
                    canonicalUrl = canonical,
                    ogImageUrl = ogImage,
                    headings = headings,
                    extractedLinksCount = links.size,
                    sampleLinks = links.take(12),
                    responseHeaders = headersList.take(24)
                )
            }
        }.getOrElse { err ->
            LiveSiteInspectionReport(
                requestedUrl = normalized,
                finalUrl = normalized,
                domain = normalizeDomain(normalized),
                statusCode = 0,
                protocol = "ERR",
                latencyMs = System.currentTimeMillis() - started,
                contentType = "",
                contentLengthBytes = 0L,
                serverHeader = "",
                securityGrade = "—",
                securityScore = 0,
                securityChecks = emptyList(),
                pageTitle = normalizeDomain(normalized),
                metaDescription = "",
                canonicalUrl = "",
                ogImageUrl = "",
                headings = emptyList(),
                extractedLinksCount = 0,
                sampleLinks = emptyList(),
                responseHeaders = emptyList(),
                errorMessage = err.message ?: "Unable to connect to host"
            )
        }
    }

    // ==================== LIVE DICTIONARY & LIVE MARKETS ====================

    suspend fun lookupLiveDictionary(rawWord: String): DictionaryEntryResult? = withContext(Dispatchers.IO) {
        val word = rawWord.trim().lowercase(Locale.US).replace(Regex("[^a-z-]"), "")
        if (word.isBlank()) return@withContext null
        runCatching {
            val url = "https://api.dictionaryapi.dev/api/v2/entries/en/${URLEncoder.encode(word, "UTF-8")}"
            val req = Request.Builder().url(url).get().build()
            val body = httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            } ?: return@runCatching null

            val arr = JSONArray(body)
            val entry = arr.optJSONObject(0) ?: return@runCatching null
            val phonetic = entry.optString("phonetic").ifBlank {
                val phArr = entry.optJSONArray("phonetics")
                (0 until (phArr?.length() ?: 0)).firstNotNullOfOrNull { idx ->
                    phArr?.optJSONObject(idx)?.optString("text")?.takeIf { it.isNotBlank() }
                } ?: ""
            }
            val meanings = entry.optJSONArray("meanings") ?: JSONArray()
            val firstMeaning = meanings.optJSONObject(0)
            val pos = firstMeaning?.optString("partOfSpeech") ?: "word"
            val defs = mutableListOf<String>()
            val syns = mutableListOf<String>()
            var example = ""
            for (i in 0 until meanings.length().coerceAtMost(3)) {
                val m = meanings.optJSONObject(i) ?: continue
                val mPos = m.optString("partOfSpeech")
                val synArr = m.optJSONArray("synonyms")
                if (synArr != null) {
                    for (s in 0 until synArr.length().coerceAtMost(6)) {
                        synArr.optString(s).takeIf { it.isNotBlank() }?.let { syns.add(it) }
                    }
                }
                val defArr = m.optJSONArray("definitions") ?: continue
                for (d in 0 until defArr.length().coerceAtMost(3)) {
                    val dObj = defArr.optJSONObject(d) ?: continue
                    val text = dObj.optString("definition")
                    if (text.isNotBlank()) defs.add("($mPos) $text")
                    if (example.isBlank()) example = dObj.optString("example")
                }
            }
            DictionaryEntryResult(
                word = entry.optString("word", word),
                phonetic = phonetic,
                partOfSpeech = pos,
                definitions = defs.take(6),
                synonyms = syns.distinct().take(10),
                example = example,
                sourceLabel = "Free Dictionary API (Wiktionary)"
            )
        }.getOrNull()
    }

    suspend fun fetchLiveMarketPulse(): LiveMarketPulse = withContext(Dispatchers.IO) {
        var isLive = false
        val cryptoQuotes = runCatching {
            val url = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,solana,binancecoin,ripple,cardano&vs_currencies=usd&include_24hr_change=true"
            val body = httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
            if (!body.isNullOrBlank()) {
                val json = JSONObject(body)
                val defs = listOf(
                    Triple("bitcoin", "BTC", "Bitcoin"),
                    Triple("ethereum", "ETH", "Ethereum"),
                    Triple("solana", "SOL", "Solana"),
                    Triple("binancecoin", "BNB", "BNB"),
                    Triple("ripple", "XRP", "XRP"),
                    Triple("cardano", "ADA", "Cardano")
                )
                val parsed = defs.mapNotNull { (id, sym, name) ->
                    val o = json.optJSONObject(id) ?: return@mapNotNull null
                    MarketQuoteItem(
                        symbol = sym,
                        name = name,
                        priceUsd = o.optDouble("usd", 0.0),
                        change24hPct = o.optDouble("usd_24h_change", 0.0),
                        category = "Crypto"
                    )
                }
                if (parsed.isNotEmpty()) isLive = true
                parsed
            } else emptyList()
        }.getOrDefault(emptyList())

        val forexMap = runCatching {
            val url = "https://open.er-api.com/v6/latest/USD"
            val body = httpClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
            if (!body.isNullOrBlank()) {
                val rates = JSONObject(body).optJSONObject("rates")
                if (rates != null) {
                    isLive = true
                    listOf("NPR", "INR", "EUR", "GBP", "JPY", "AUD", "CAD", "CHF", "CNY", "AED")
                        .associateWith { code -> rates.optDouble(code, 1.0) }
                } else emptyMap()
            } else emptyMap()
        }.getOrDefault(emptyMap())

        val fallbackForex = mapOf(
            "NPR" to 134.5, "INR" to 84.0, "EUR" to 0.92, "GBP" to 0.79,
            "JPY" to 154.0, "AUD" to 1.53, "CAD" to 1.39, "CHF" to 0.88, "CNY" to 7.24, "AED" to 3.67
        )
        LiveMarketPulse(
            cryptoQuotes = cryptoQuotes,
            forexPerUsd = forexMap.ifEmpty { fallbackForex },
            isLiveNetwork = isLive
        )
    }

    /**
     * Generates a deterministic 21x21 QR-like visual matrix with real finder patterns & timing tracks
     * for instant visual sharing inside the DevTools & QR tab.
     */
    fun generateQrVisualMatrix(payload: String, size: Int = 21): Array<BooleanArray> {
        val m = Array(size) { BooleanArray(size) }
        fun drawFinder(r0: Int, c0: Int) {
            for (r in 0..6) for (c in 0..6) {
                val border = r == 0 || r == 6 || c == 0 || c == 6
                val center = r in 2..4 && c in 2..4
                if (r0 + r < size && c0 + c < size) m[r0 + r][c0 + c] = border || center
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)
        for (i in 8 until size - 8) {
            m[6][i] = i % 2 == 0
            m[i][6] = i % 2 == 0
        }
        val bytes = payload.ifBlank { "https://piva.search" }.toByteArray(Charsets.UTF_8)
        var bitIdx = 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                val inTopLeft = r < 8 && c < 8
                val inTopRight = r < 8 && c >= size - 8
                val inBottomLeft = r >= size - 8 && c < 8
                val onTiming = r == 6 || c == 6
                if (!inTopLeft && !inTopRight && !inBottomLeft && !onTiming) {
                    val b = bytes[(bitIdx / 8) % bytes.size].toInt()
                    val bit = ((b shr (bitIdx % 8)) and 1) == 1
                    val mask = ((r + c) % 2) == 0
                    m[r][c] = bit xor mask
                    bitIdx++
                }
            }
        }
        return m
    }

    private fun cleanHtmlText(raw: String): String {
        return raw
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#039;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
