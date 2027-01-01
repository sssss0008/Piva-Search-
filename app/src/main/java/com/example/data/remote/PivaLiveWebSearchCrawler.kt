package com.example.data.remote

import com.example.data.Bm25RankingEngine
import com.example.data.HyperlinkAnchor
import com.example.data.KnowledgeOverview
import com.example.data.NodeTelemetry
import com.example.data.NewsSearchResult
import com.example.data.PivaContinuousCrawlerEngine
import com.example.data.PivaNlpIntentAndGeoEngine
import com.example.data.PivaNlpQueryAnalysis
import com.example.data.PivaOpenSourceAiSearchEngine
import com.example.data.PivaPrivacyTelemetryStore
import com.example.data.SearchRegionFilter
import com.example.data.SearchTimeRange
import com.example.data.VideoSearchResult
import com.example.data.WebsiteSearchResult
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class CrawledJsonLdEntity(
    val type: String,
    val name: String,
    val headline: String? = null,
    val datePublished: String? = null,
    val url: String? = null,
    val imageUrl: String? = null,
    val sameAs: List<String> = emptyList()
)

data class LiveCrawledPageSnapshot(
    val url: String,
    val canonicalUrl: String,
    val domain: String,
    val title: String,
    val metaDescription: String,
    val bestQueryPassage: String,
    val headings: List<String>,
    val ogImageUrl: String?,
    val publishedHint: String?,
    val wordCount: Int,
    val outboundUrls: List<Pair<String, String>>,
    val metaKeywords: String = "",
    val fullCleanText: String = "",
    val extractedTableHeaders: List<String> = emptyList(),
    val extractedTableRows: List<List<String>> = emptyList(),
    val keyValueFacts: List<Pair<String, String>> = emptyList(),
    val inlineImageUrls: List<String> = emptyList(),
    val docId: String = "",
    val simHash64: String = "",
    val chunks: List<String> = emptyList(),
    val jsonLdEntities: List<CrawledJsonLdEntity> = emptyList(),
    val videoEmbedUrls: List<String> = emptyList(),
    val rssFeedUrls: List<String> = emptyList(),
    val depth: Int = 0,
    val language: String = "en",
    val renderMode: String = "http",
    val needsJsRender: Boolean = false,
    val authorByline: String? = null,
    val readingTimeMinutes: Int = 1,
    val contentSha256: String = "",
    val discoveredDocumentUrls: List<Pair<String, String>> = emptyList(),
    val imageCaptions: List<Pair<String, String>> = emptyList()
)

data class PageHeadMetadata(
    val url: String,
    val canonicalUrl: String,
    val domain: String,
    val title: String,
    val metaDescription: String,
    val ogImageUrl: String? = null,
    val metaKeywords: String = "",
    val publishedHint: String? = null
)

/**
 * Real-Time Open-Web Search Discovery & Parallel Live Website Crawler.
 * 1. Discovers real general-web, vertical-authority, video, and social results in parallel.
 * 2. Fast-streams HTML `<head>` to gather real `<title>` and `<meta name="description">` tags
 *    for top candidates so SERP titles, descriptions, and ranking signals reflect real page metadata.
 * 3. Concurrently crawls top discovered websites live with a 5-minute TTL snapshot cache to gather
 *    real titles, meta descriptions, headings, deeper multi-sentence passages, tables, key facts,
 *    hero & inline images, publish dates, and outbound links.
 */
object PivaLiveWebSearchCrawler {

    private data class ConditionalHttpCacheEntry(
        val fetchedAtMs: Long,
        val etag: String?,
        val lastModified: String?,
        val html: String
    )

    private const val PAGE_CACHE_TTL_MS = 5 * 60 * 1000L
    private const val HEAD_META_CACHE_TTL_MS = 10 * 60 * 1000L
    private const val ROBOTS_CACHE_TTL_MS = 10 * 60 * 1000L
    private const val CONDITIONAL_HTTP_TTL_MS = 15 * 60 * 1000L
    private val livePageSnapshotCache = ConcurrentHashMap<String, Pair<Long, LiveCrawledPageSnapshot>>()
    private val headMetadataCache = ConcurrentHashMap<String, Pair<Long, PageHeadMetadata>>()
    private val robotsRulesCache = ConcurrentHashMap<String, Pair<Long, String>>()
    // StormCrawler-inspired conditional HTTP cache (ETag / Last-Modified -> 304 fast reuse)
    private val conditionalHttpCache = ConcurrentHashMap<String, ConditionalHttpCacheEntry>()
    // YaCy-inspired in-memory inverted keyword index over freshly crawled snapshots
    private val invertedPassageIndex = ConcurrentHashMap<String, MutableSet<String>>()
    // Firecrawl-inspired /llms.txt cache per origin
    private val llmsTxtCache = ConcurrentHashMap<String, Pair<Long, String>>()
    private val snapshotCacheVersionCounter = AtomicLong(0L)

    fun getSnapshotCacheVersion(): Long = snapshotCacheVersionCounter.get()

    fun clearPageCacheForTest() {
        livePageSnapshotCache.clear()
        headMetadataCache.clear()
        robotsRulesCache.clear()
        conditionalHttpCache.clear()
        invertedPassageIndex.clear()
        llmsTxtCache.clear()
    }

    fun trimMemoryAndConnections() {
        clearPageCacheForTest()
        runCatching { crawlerHttpClient.connectionPool.evictAll() }
        runCatching { fastHeadHttpClient.connectionPool.evictAll() }
    }

    // GhostSearch-inspired zero-tracker query parameter filter
    private val TRACKING_QUERY_KEY_REGEX = Regex(
        """^(utm_|fbclid|gclid|yclid|dclid|msclkid|mc_cid|mc_eid|igshid|spm|_hsenc|_hsmi|ref_src|ref_url|ref$|source$|si$)""",
        RegexOption.IGNORE_CASE
    )
    private val SIMHASH_TOKEN_REGEX = Regex("""[a-z0-9]{2,}""")
    private val VIDEO_EMBED_URL_REGEX = Regex("""(youtube|youtu\.be|vimeo|dailymotion|player|\.mp4|\.m3u8)""", RegexOption.IGNORE_CASE)

    /**
     * Canonicalizes a URL by removing fragments, stripping tracking parameters (`utm_*`, `fbclid`,
     * `gclid`, `ref`, `source`), lowercasing hostname without `www.`, and trimming trailing slash.
     */
    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return trimmed
        return try {
            val uri = URI(trimmed)
            val scheme = (uri.scheme ?: "https").lowercase()
            val host = (uri.host ?: return trimmed).lowercase().removePrefix("www.")
            val portPart = if (uri.port > 0 &&
                !((scheme == "http" && uri.port == 80) || (scheme == "https" && uri.port == 443))
            ) ":${uri.port}" else ""
            val rawPath = uri.rawPath.orEmpty().ifBlank { "/" }
            val cleanPath = if (rawPath.length > 1 && rawPath.endsWith('/')) rawPath.dropLast(1) else rawPath
            val cleanQuery = uri.rawQuery
                ?.split('&')
                ?.filter { param ->
                    val key = param.substringBefore('=').trim()
                    key.isNotBlank() && !TRACKING_QUERY_KEY_REGEX.containsMatchIn(key)
                }
                ?.joinToString("&")
                ?.takeIf { it.isNotBlank() }
            buildString {
                append(scheme).append("://").append(host).append(portPart).append(cleanPath)
                if (cleanQuery != null) append('?').append(cleanQuery)
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    /**
     * Generates a stable 32-character SHA-256 hex document ID for canonical URLs.
     */
    fun sha256Id(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(32)
        for (i in 0 until 16) {
            val b = digest[i].toInt() and 0xFF
            if (b < 16) sb.append('0')
            sb.append(Integer.toHexString(b))
        }
        return sb.toString()
    }

    /**
     * Computes a 64-bit SimHash fingerprint (16 lowercase hex chars) for fast near-duplicate detection.
     */
    fun computeSimHash64(text: String): String {
        val weights = IntArray(64)
        val md = MessageDigest.getInstance("SHA-256")
        val lower = text.lowercase()
        for (match in SIMHASH_TOKEN_REGEX.findAll(lower)) {
            md.reset()
            val hash = md.digest(match.value.toByteArray(Charsets.UTF_8))
            for (i in 0 until 64) {
                val byteVal = hash[i / 8].toInt() and 0xFF
                val bit = (byteVal ushr (i % 8)) and 1
                weights[i] += if (bit == 1) 1 else -1
            }
        }
        val sb = StringBuilder(16)
        var i = 0
        while (i < 64) {
            var nibble = 0
            for (b in 0 until 4) {
                if (weights[i + b] > 0) nibble = nibble or (1 shl b)
            }
            sb.append(Integer.toHexString(nibble))
            i += 4
        }
        return sb.toString()
    }

    /**
     * Returns Hamming distance (0..64) between two 16-hex-char SimHash64 fingerprints.
     */
    fun simHashHammingDistance(hexA: String, hexB: String): Int {
        if (hexA.length != 16 || hexB.length != 16) return 64
        val a = hexA.toULongOrNull(16) ?: return 64
        val b = hexB.toULongOrNull(16) ?: return 64
        return (a xor b).countOneBits()
    }

    /**
     * Splits cleaned page text into overlapping retrieval chunks (default 900 chars, 120 char overlap)
     * for grounded LLM synthesis and passage-level indexing.
     */
    fun chunkText(text: String, maxChars: Int = 900, overlap: Int = 120): List<String> {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        val safeMax = maxChars.coerceAtLeast(100)
        val safeOverlap = overlap.coerceIn(0, safeMax - 1)
        val chunks = mutableListOf<String>()
        var start = 0
        while (start < clean.length) {
            val end = (start + safeMax).coerceAtMost(clean.length)
            chunks.add(clean.substring(start, end))
            if (end == clean.length) break
            start = (end - safeOverlap).coerceAtLeast(0)
        }
        return chunks
    }

    /**
     * Pure evaluator for `robots.txt` directives against a target path and crawler user-agent.
     */
    fun evaluateRobotsRules(
        robotsBody: String,
        path: String,
        userAgent: String = "PivaSearchBot"
    ): Boolean {
        val normalizedPath = path.ifBlank { "/" }
        val uaLower = userAgent.lowercase()
        var applies = false
        val disallowed = mutableListOf<String>()
        val allowed = mutableListOf<String>()
        for (rawLine in robotsBody.lineSequence()) {
            val trimmed = rawLine.substringBefore('#').trim()
            if (trimmed.isEmpty()) continue
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx <= 0) continue
            val key = trimmed.substring(0, colonIdx).trim().lowercase()
            val value = trimmed.substring(colonIdx + 1).trim()
            when (key) {
                "user-agent" -> {
                    applies = value == "*" || uaLower.contains(value.lowercase())
                }
                "disallow" -> if (applies && value.isNotEmpty()) disallowed.add(value)
                "allow" -> if (applies && value.isNotEmpty()) allowed.add(value)
            }
        }
        val longestDisallow = disallowed.filter { normalizedPath.startsWith(it) }.maxOfOrNull { it.length } ?: 0
        if (longestDisallow == 0) return true
        val longestAllow = allowed.filter { normalizedPath.startsWith(it) }.maxOfOrNull { it.length } ?: 0
        return longestAllow >= longestDisallow
    }

    /**
     * Checks `robots.txt` for the target URL with a 10-minute per-origin cache and fast fail-open timeout.
     */
    fun isAllowedByRobots(targetUrl: String, userAgent: String = "PivaSearchBot"): Boolean {
        return try {
            val uri = URI(targetUrl)
            val scheme = uri.scheme ?: return true
            val host = uri.host ?: return true
            val origin = "$scheme://$host"
            val path = uri.rawPath.orEmpty().ifBlank { "/" }
            val now = System.currentTimeMillis()
            val cached = robotsRulesCache[origin]
            val body = if (cached != null && now - cached.first <= ROBOTS_CACHE_TTL_MS) {
                cached.second
            } else {
                val robotsUrl = "$origin/robots.txt"
                val fetched = fetchRobotsTxt(robotsUrl) ?: ""
                if (robotsRulesCache.size > 128) robotsRulesCache.clear()
                robotsRulesCache[origin] = now to fetched
                fetched
            }
            if (body.isBlank()) true else evaluateRobotsRules(body, path, userAgent)
        } catch (_: Exception) {
            true
        }
    }

    private fun fetchRobotsTxt(robotsUrl: String): String? {
        val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(robotsUrl)
        if (!safety.isSafePublicUrl) return null
        return try {
            val req = Request.Builder().url(safety.normalizedUrl).get().build()
            crawlerHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.source()?.let { src ->
                    src.request(40_000L)
                    src.buffer.clone().readUtf8().take(40_000)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private val JSONLD_SCRIPT_REGEX = Regex(
        """<script\b[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""",
        RegexOption.IGNORE_CASE
    )
    private val JSONLD_STRING_FIELD_CACHE = ConcurrentHashMap<String, Regex>()

    private fun extractJsonStringField(block: String, key: String): String {
        val regex = JSONLD_STRING_FIELD_CACHE.getOrPut(key) {
            Regex(""""${Regex.escape(key)}"\s*:\s*"((?:[^"\\]|\\.)*)"""")
        }
        val raw = regex.find(block)?.groupValues?.getOrNull(1) ?: return ""
        return unescapeJsonString(raw).trim()
    }

    private fun unescapeJsonString(raw: String): String =
        raw.replace("\\\"", "\"")
            .replace("\\/", "/")
            .replace("\\n", " ")
            .replace("\\t", " ")
            .replace("\\\\", "\\")

    /**
     * Parses `<script type="application/ld+json">` blocks into structured entities
     * (`NewsArticle`, `Organization`, `Person`, `LocalBusiness`, etc.) using a zero-dependency
     * pure-Kotlin parser that works identically on Android runtime and JVM unit tests.
     */
    fun extractJsonLdEntities(html: String, baseUrl: String): List<CrawledJsonLdEntity> {
        val out = mutableListOf<CrawledJsonLdEntity>()
        val typeArrayRegex = Regex(""""@type"\s*:\s*\[\s*"([^"]+)"""")
        val sameAsArrayRegex = Regex(""""sameAs"\s*:\s*\[([\s\S]*?)]""")
        val httpUrlInQuotesRegex = Regex(""""(https?://[^"]+)"""")

        fun parseObjectBlock(block: String) {
            val rawType = extractJsonStringField(block, "@type")
                .ifBlank { typeArrayRegex.find(block)?.groupValues?.getOrNull(1).orEmpty() }
                .ifBlank { extractJsonStringField(block, "type") }
            if (rawType.isBlank()) return

            val name = extractJsonStringField(block, "name")
            val headline = extractJsonStringField(block, "headline").takeIf { it.isNotBlank() }
            val datePublished = extractJsonStringField(block, "datePublished").takeIf { it.isNotBlank() }
            val entityUrl = extractJsonStringField(block, "url")
                .takeIf { it.isNotBlank() }
                ?.let { resolveAbsoluteUrl(baseUrl, it) ?: it }
            val imageUrl = extractJsonStringField(block, "image")
                .takeIf { it.isNotBlank() }
                ?.let { resolveAbsoluteUrl(baseUrl, it) }
            val sameAsSingle = extractJsonStringField(block, "sameAs").takeIf { it.startsWith("http") }
            val sameAsList = buildList {
                if (sameAsSingle != null) add(sameAsSingle)
                val arrBody = sameAsArrayRegex.find(block)?.groupValues?.getOrNull(1)
                if (arrBody != null) {
                    httpUrlInQuotesRegex.findAll(arrBody).forEach { m ->
                        add(unescapeJsonString(m.groupValues[1]))
                    }
                }
            }.distinct().take(8)

            out.add(
                CrawledJsonLdEntity(
                    type = rawType,
                    name = name.ifBlank { headline.orEmpty() },
                    headline = headline,
                    datePublished = datePublished,
                    url = entityUrl,
                    imageUrl = imageUrl,
                    sameAs = sameAsList
                )
            )
        }

        for (match in JSONLD_SCRIPT_REGEX.findAll(html)) {
            val rawJson = match.groupValues[1].trim()
            if (rawJson.isBlank()) continue
            // Split @graph or top-level arrays into individual JSON objects when multiple @type entries exist
            val typeOccurrences = Regex(""""@type"\s*:""").findAll(rawJson).map { it.range.first }.toList()
            if (typeOccurrences.size <= 1) {
                parseObjectBlock(rawJson)
            } else {
                for (i in typeOccurrences.indices) {
                    val start = (typeOccurrences[i] - 32).coerceAtLeast(0)
                    val end = if (i + 1 < typeOccurrences.size) typeOccurrences[i + 1] else rawJson.length
                    parseObjectBlock(rawJson.substring(start, end))
                    if (out.size >= 10) break
                }
            }
            if (out.size >= 10) break
        }
        return out
    }

    /**
     * Extracts embedded video URLs from `<video>`, `<source>`, and `<iframe>` tags.
     */
    fun extractVideoEmbedUrls(html: String, baseUrl: String): List<String> {
        val regex = Regex(
            """<(?:video|source|iframe)\b[^>]*src\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val urls = LinkedHashSet<String>()
        for (m in regex.findAll(html)) {
            val rawSrc = decodeHtmlEntities(m.groupValues[1].trim())
            if (rawSrc.isBlank() || !VIDEO_EMBED_URL_REGEX.containsMatchIn(rawSrc)) continue
            val abs = resolveAbsoluteUrl(baseUrl, rawSrc) ?: continue
            if (abs.startsWith("http")) {
                urls.add(abs)
                if (urls.size >= 10) break
            }
        }
        return urls.toList()
    }

    /**
     * Discovers RSS and Atom syndication feed URLs from `<link type="...rss/atom...">` tags.
     */
    fun extractRssAtomFeedUrls(html: String, baseUrl: String): List<String> {
        val linkTagRegex = Regex("""<link\b[^>]*>""", RegexOption.IGNORE_CASE)
        val typeRegex = Regex("""type\s*=\s*["']([^"']*(?:rss|atom)[^"']*)["']""", RegexOption.IGNORE_CASE)
        val hrefRegex = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val feeds = LinkedHashSet<String>()
        for (m in linkTagRegex.findAll(html)) {
            val tag = m.value
            if (!typeRegex.containsMatchIn(tag)) continue
            val rawHref = hrefRegex.find(tag)?.groupValues?.getOrNull(1)?.let { decodeHtmlEntities(it.trim()) } ?: continue
            val abs = resolveAbsoluteUrl(baseUrl, rawHref) ?: continue
            if (abs.startsWith("http")) {
                feeds.add(abs)
                if (feeds.size >= 5) break
            }
        }
        return feeds.toList()
    }

    fun getCachedSnapshot(url: String): LiveCrawledPageSnapshot? {
        val rawKey = url.trim().lowercase().trimEnd('/')
        val normKey = normalizeUrl(url).lowercase().trimEnd('/')
        val entry = livePageSnapshotCache[rawKey] ?: livePageSnapshotCache[normKey] ?: return null
        return if (System.currentTimeMillis() - entry.first <= PAGE_CACHE_TTL_MS) entry.second else null
    }

    fun putCachedSnapshot(snapshot: LiveCrawledPageSnapshot) {
        if (livePageSnapshotCache.size > 192) {
            val oldestKey = livePageSnapshotCache.entries.minByOrNull { it.value.first }?.key
            if (oldestKey != null) livePageSnapshotCache.remove(oldestKey)
        }
        val now = System.currentTimeMillis()
        val rawKey = snapshot.url.trim().lowercase().trimEnd('/')
        val canonKey = snapshot.canonicalUrl.trim().lowercase().trimEnd('/')
        val normKey = normalizeUrl(snapshot.url).lowercase().trimEnd('/')
        livePageSnapshotCache[rawKey] = now to snapshot
        livePageSnapshotCache[canonKey] = now to snapshot
        livePageSnapshotCache[normKey] = now to snapshot
        snapshotCacheVersionCounter.incrementAndGet()
        indexSnapshotInInvertedCache(canonKey, snapshot)
    }

    /**
     * YaCy-inspired live inverted passage index: indexes stemmed keywords from title, headings,
     * meta keywords, and anchor labels so multi-document synthesis & follow-up queries can
     * immediately retrieve deeply crawled pages without re-downloading.
     */
    private fun indexSnapshotInInvertedCache(canonicalKey: String, snapshot: LiveCrawledPageSnapshot) {
        if (invertedPassageIndex.size > 2400) {
            invertedPassageIndex.clear()
        }
        val indexText = buildString {
            append(snapshot.title).append(' ')
            append(snapshot.headings.joinToString(" ")).append(' ')
            append(snapshot.metaKeywords).append(' ')
            append(snapshot.metaDescription.take(240))
        }
        val stems = Bm25RankingEngine.tokenize(indexText, filterStopWords = true)
            .map { Bm25RankingEngine.stemWord(it) }
            .filter { it.length >= 3 }
            .distinct()
            .take(40)
        for (stem in stems) {
            val bucket = invertedPassageIndex.computeIfAbsent(stem) { ConcurrentHashMap.newKeySet() }
            if (bucket.size < 32) {
                bucket.add(canonicalKey)
            }
        }
    }

    /**
     * Retrieves top freshly crawled page snapshots matching the query via the YaCy-style
     * inverted passage index, ordered by stem overlap and text richness.
     */
    fun queryCrawledSnapshots(rawQuery: String, limit: Int = 8): List<LiveCrawledPageSnapshot> {
        val queryStems = Bm25RankingEngine.tokenize(rawQuery, filterStopWords = true)
            .map { Bm25RankingEngine.stemWord(it) }
            .filter { it.length >= 2 }
            .distinct()
        if (queryStems.isEmpty()) return emptyList()
        val urlHits = HashMap<String, Int>()
        for (stem in queryStems) {
            invertedPassageIndex[stem]?.forEach { urlKey ->
                urlHits[urlKey] = (urlHits[urlKey] ?: 0) + 1
            }
        }
        val now = System.currentTimeMillis()
        return urlHits.entries
            .sortedByDescending { it.value }
            .mapNotNull { (urlKey, hits) ->
                val entry = livePageSnapshotCache[urlKey] ?: return@mapNotNull null
                if (now - entry.first > PAGE_CACHE_TTL_MS) return@mapNotNull null
                entry.second to hits
            }
            .distinctBy { it.first.canonicalUrl }
            .sortedWith(
                compareByDescending<Pair<LiveCrawledPageSnapshot, Int>> { it.second }
                    .thenByDescending { it.first.fullCleanText.length }
            )
            .take(limit)
            .map { it.first }
    }

    /**
     * StormCrawler-style `Crawl-delay` parser from robots.txt directives.
     */
    fun parseRobotsCrawlDelayMs(robotsBody: String, userAgent: String = "PivaSearchBot"): Long? {
        val uaLower = userAgent.lowercase()
        var applies = false
        for (rawLine in robotsBody.lineSequence()) {
            val trimmed = rawLine.substringBefore('#').trim()
            if (trimmed.isEmpty()) continue
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx <= 0) continue
            val key = trimmed.substring(0, colonIdx).trim().lowercase()
            val value = trimmed.substring(colonIdx + 1).trim()
            when (key) {
                "user-agent" -> applies = value == "*" || uaLower.contains(value.lowercase())
                "crawl-delay" -> if (applies) {
                    val secs = value.toDoubleOrNull()
                    if (secs != null && secs in 0.0..10.0) {
                        return (secs * 1000.0).toLong().coerceIn(0L, 4000L)
                    }
                }
            }
        }
        return null
    }

    /**
     * Firecrawl-inspired `/llms.txt` discovery helper: derives the canonical origin `/llms.txt`
     * endpoint for AI-ready documentation sites.
     */
    fun discoverLlmsTxtUrl(rawUrl: String): String? {
        return try {
            val uri = URI(rawUrl)
            val scheme = uri.scheme?.lowercase() ?: "https"
            val host = uri.host ?: return null
            "$scheme://$host/llms.txt"
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fetches and caches `/llms.txt` (Firecrawl-style structured site guide) when present,
     * bounded to 24 KB and SSRF-validated.
     */
    fun fetchLlmsTxtIfPresent(rawUrl: String): String? {
        val llmsUrl = discoverLlmsTxtUrl(rawUrl) ?: return null
        val now = System.currentTimeMillis()
        val cached = llmsTxtCache[llmsUrl]
        if (cached != null && now - cached.first <= ROBOTS_CACHE_TTL_MS) {
            return cached.second.takeIf { it.isNotBlank() }
        }
        val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(llmsUrl)
        if (!safety.isSafePublicUrl) return null
        val content = try {
            val req = Request.Builder().url(safety.normalizedUrl).get().build()
            fastHeadHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                if (ct.isNotBlank() && !ct.contains("text/plain") && !ct.contains("text/markdown")) {
                    return@use ""
                }
                resp.body?.source()?.let { src ->
                    src.request(24_000L)
                    src.buffer.clone().readUtf8().take(24_000)
                }.orEmpty()
            }
        } catch (_: Exception) {
            ""
        }
        if (llmsTxtCache.size > 96) llmsTxtCache.clear()
        llmsTxtCache[llmsUrl] = now to content
        return content.takeIf { it.isNotBlank() }
    }

    private val crawlerHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(1350, TimeUnit.MILLISECONDS)
            .readTimeout(1750, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("DNT", "1")
                    .build()
                chain.proceed(req)
            }
        com.example.data.PivaCdnAndCrashShieldEngine
            .applyCdnAndResilience(builder, enableDiskCache = true)
            .build()
    }

    private val fastHeadHttpClient: OkHttpClient by lazy {
        crawlerHttpClient.newBuilder()
            .connectTimeout(900, TimeUnit.MILLISECONDS)
            .readTimeout(1050, TimeUnit.MILLISECONDS)
            .build()
    }

    private val BOT_WALL_TITLE_MARKERS = listOf(
        "just a moment",
        "attention required",
        "access denied",
        "403 forbidden",
        "404 not found",
        "page not found",
        "robot or human",
        "verify you are human",
        "pardon our interruption",
        "are you a robot",
        "cloudflare",
        "ddos-guard",
        "enable javascript",
        "please wait",
        "security check"
    )

    private val BOILERPLATE_SNIPPET_MARKERS = listOf(
        "external web resource at",
        "external web article on",
        "official web destination for",
        "official website result for",
        "live stack overflow technical discussion for",
        "curated #",
        "indexed in piva",
        "master web directory",
        "verified primary reference in piva",
        "live crawled page from",
        "live crawl page from",
        "live crawled webpage from",
        "indexed into local zerotrace",
        "cookies to improve your experience",
        "accept all cookies",
        "please enable javascript",
        "verify you are human",
        "checking if the site connection is secure",
        "enable javascript and cookies to continue"
    )

    fun isBoilerplateOrStubSnippet(snippet: String): Boolean {
        val trimmed = snippet.trim()
        if (trimmed.length < 44) return true
        val lower = trimmed.lowercase()
        if (BOILERPLATE_SNIPPET_MARKERS.any { lower.contains(it) }) return true
        return com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(trimmed)
    }

    fun isBotWallOrGenericTitle(title: String): Boolean {
        val trimmed = title.trim()
        if (trimmed.length < 4) return true
        val lower = trimmed.lowercase()
        if (lower in setOf("home", "index", "welcome", "sign in", "log in", "login", "untitled", "loading", "redirecting")) {
            return true
        }
        return BOT_WALL_TITLE_MARKERS.any { lower.contains(it) }
    }

    fun getCachedHeadMetadata(url: String): PageHeadMetadata? {
        val key = normalizeUrl(url).lowercase().trimEnd('/')
        val entry = headMetadataCache[key] ?: return null
        return if (System.currentTimeMillis() - entry.first <= HEAD_META_CACHE_TTL_MS) entry.second else null
    }

    fun putCachedHeadMetadata(meta: PageHeadMetadata) {
        if (headMetadataCache.size > 512) {
            val oldest = headMetadataCache.entries.minByOrNull { it.value.first }?.key
            if (oldest != null) headMetadataCache.remove(oldest)
        }
        val now = System.currentTimeMillis()
        headMetadataCache[normalizeUrl(meta.url).lowercase().trimEnd('/')] = now to meta
        headMetadataCache[normalizeUrl(meta.canonicalUrl).lowercase().trimEnd('/')] = now to meta
    }

    /**
     * Pure HTML `<head>` metadata extractor: gathers authentic `<title>` (with `og:title` /
     * `twitter:title` / `DC.title` / `itemprop="name"` / JSON-LD `headline` / `<h1>` fallbacks)
     * and `<meta name="description">` (with `og:description` / `twitter:description` / `DC.description` /
     * `abstract` / `itemprop="description"` / JSON-LD `description` fallbacks), plus open-source
     * AI metadata enrichment (KeyBERT/TextRank) for clean SERP display and ranking.
     */
    fun parseHeadTitleAndMetaDescription(url: String, headHtml: String): PageHeadMetadata {
        val canonicalRaw = extractCanonicalHref(headHtml)
        val canonical = normalizeUrl(
            resolveAbsoluteUrl(url, canonicalRaw)
                ?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: url
        )
        val domain = extractDomainHost(canonical)

        val rawHtmlTitle = Regex("""<title\b[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
            .find(headHtml)?.groupValues?.getOrNull(1)?.let { stripTagsAndDecode(it) }.orEmpty()
        val ogTitle = extractMetaContent(headHtml, "property", "og:title")
        val twitterTitle = extractMetaContent(headHtml, "name", "twitter:title")
        val dcTitle = extractMetaContent(headHtml, "name", "DC.title")
            .ifBlank { extractMetaContent(headHtml, "name", "dcterms.title") }
        val itempropTitle = extractMetaContent(headHtml, "itemprop", "name")
        val jsonLdHeadline = Regex(""""headline"\s*:\s*"((?:[^"\\]|\\.)*)"""")
            .find(headHtml)?.groupValues?.getOrNull(1)
            ?.let { unescapeJsonString(it).replace(Regex("\\s+"), " ").trim() }
            .orEmpty()
        val h1Title = Regex("""<h1\b[^>]*>([\s\S]*?)</h1>""", RegexOption.IGNORE_CASE)
            .find(headHtml)?.groupValues?.getOrNull(1)?.let { stripTagsAndDecode(it) }.orEmpty()

        val cleanTitle = listOf(
            rawHtmlTitle, ogTitle, twitterTitle, dcTitle, jsonLdHeadline, itempropTitle, h1Title
        )
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .firstOrNull { it.length in 5..160 && !isBotWallOrGenericTitle(it) }
            .orEmpty()

        val nameDesc = extractMetaContent(headHtml, "name", "description")
        val ogDesc = extractMetaContent(headHtml, "property", "og:description")
        val twitterDesc = extractMetaContent(headHtml, "name", "twitter:description")
        val dcDesc = extractMetaContent(headHtml, "name", "DC.description")
            .ifBlank { extractMetaContent(headHtml, "name", "dcterms.description") }
        val abstractDesc = extractMetaContent(headHtml, "name", "abstract")
        val itempropDesc = extractMetaContent(headHtml, "itemprop", "description")
        val jsonLdDesc = Regex(""""description"\s*:\s*"((?:[^"\\]|\\.)*)"""")
            .find(headHtml)?.groupValues?.getOrNull(1)
            ?.let { unescapeJsonString(it).replace(Regex("\\s+"), " ").trim() }
            .orEmpty()

        val rawBestMetaDesc = listOf(
            nameDesc, ogDesc, twitterDesc, dcDesc, abstractDesc, itempropDesc, jsonLdDesc
        )
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .firstOrNull { candidate ->
                candidate.length >= 36 &&
                    !isBoilerplateOrStubSnippet(candidate) &&
                    !candidate.equals(cleanTitle, ignoreCase = true)
            }
            ?.let { desc ->
                if (desc.length > 320) {
                    val cut = desc.take(316)
                    val lastSentence = cut.lastIndexOf(". ")
                    if (lastSentence >= 120) cut.substring(0, lastSentence + 1) else "$cut…"
                } else desc
            }
            .orEmpty()

        val aiEnriched = PivaOpenSourceAiSearchEngine.extractAiEnrichedMetadata(
            url = canonical,
            candidateTitles = listOf(rawHtmlTitle, ogTitle, twitterTitle, dcTitle, jsonLdHeadline, itempropTitle, h1Title),
            candidateDescriptions = listOf(nameDesc, ogDesc, twitterDesc, dcDesc, abstractDesc, itempropDesc, jsonLdDesc),
            headings = listOfNotNull(h1Title.takeIf { it.isNotBlank() }),
            bodyText = headHtml
                .replace(Regex("""<script[\s\S]*?</script>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
                .let { stripTagsAndDecode(it) }
                .take(1800)
        )
        val finalTitle = cleanTitle.ifBlank {
            aiEnriched.bestTitle.takeIf { !isBotWallOrGenericTitle(it) }.orEmpty()
        }
        val finalMetaDesc = rawBestMetaDesc.ifBlank {
            aiEnriched.bestMetaDescription.takeIf {
                it.length >= 36 && !isBoilerplateOrStubSnippet(it) && !it.equals(finalTitle, ignoreCase = true)
            }.orEmpty()
        }

        val linkImageSrc = Regex(
            """<link\b[^>]*rel\s*=\s*["']image_src["'][^>]*href\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        ).find(headHtml)?.groupValues?.getOrNull(1).orEmpty()
        val jsonLdImage = Regex(""""(?:thumbnailUrl|image)"\s*:\s*"(https?:[^"\\]+)"""")
            .find(headHtml)?.groupValues?.getOrNull(1)?.let { unescapeJsonString(it) }.orEmpty()

        val ogImage = listOf(
            resolveAbsoluteUrl(canonical, extractMetaContent(headHtml, "property", "og:image")).orEmpty(),
            resolveAbsoluteUrl(canonical, extractMetaContent(headHtml, "property", "og:image:secure_url")).orEmpty(),
            resolveAbsoluteUrl(canonical, extractMetaContent(headHtml, "name", "twitter:image")).orEmpty(),
            resolveAbsoluteUrl(canonical, extractMetaContent(headHtml, "name", "twitter:image:src")).orEmpty(),
            resolveAbsoluteUrl(canonical, linkImageSrc).orEmpty(),
            resolveAbsoluteUrl(canonical, jsonLdImage).orEmpty()
        ).firstOrNull {
            it.startsWith("http") &&
                !it.contains("spacer", ignoreCase = true) &&
                !it.contains("pixel", ignoreCase = true) &&
                !it.endsWith(".svg", ignoreCase = true)
        }

        val rawKeywords = listOf(
            extractMetaContent(headHtml, "name", "keywords"),
            extractMetaContent(headHtml, "property", "article:tag"),
            extractMetaContent(headHtml, "name", "news_keywords"),
            extractMetaContent(headHtml, "name", "DC.subject")
        ).filter { it.isNotBlank() }.joinToString(", ")
        val metaKeywords = rawKeywords
            .ifBlank { aiEnriched.extractedKeywords.joinToString(", ") }
            .take(240)

        val jsonLdPublished = Regex(""""datePublished"\s*:\s*"([0-9T:\-+.Z]{4,25})"""")
            .find(headHtml)?.groupValues?.getOrNull(1).orEmpty()
        val publishedHint = listOf(
            extractMetaContent(headHtml, "property", "article:published_time"),
            extractMetaContent(headHtml, "property", "og:updated_time"),
            extractMetaContent(headHtml, "name", "publish-date"),
            extractMetaContent(headHtml, "name", "DC.date"),
            extractMetaContent(headHtml, "name", "DC.date.issued"),
            extractMetaContent(headHtml, "name", "date"),
            jsonLdPublished
        ).firstOrNull { it.length >= 4 }?.take(10)

        return PageHeadMetadata(
            url = url,
            canonicalUrl = canonical,
            domain = domain,
            title = finalTitle,
            metaDescription = finalMetaDesc,
            ogImageUrl = ogImage,
            metaKeywords = metaKeywords,
            publishedHint = publishedHint
        )
    }

    /**
     * Multi-source external metadata reader (oEmbed / Open REST APIs):
     * When a site blocks direct HTML `<head>` streaming or serves a JS shell/bot-wall, reads authentic
     * titles, descriptions, keywords, and thumbnails from open endpoints:
     * - YouTube oEmbed (`youtube.com/oembed`)
     * - Vimeo oEmbed (`vimeo.com/api/oembed.json`)
     * - Wikipedia REST Summary API (`<lang>.wikipedia.org/api/rest_v1/page/summary/<slug>`)
     * - Reddit JSON API (`<url>.json?raw_json=1`)
     * - GitHub Public Repository REST API (`api.github.com/repos/<owner>/<repo>`)
     */
    fun fetchMultiSourceMetadataFallback(url: String): PageHeadMetadata? {
        val cleanUrl = normalizeUrl(url)
        val lower = cleanUrl.lowercase()
        val domain = extractDomainHost(cleanUrl)

        fun fetchJsonText(endpoint: String): String? = runCatching {
            val req = Request.Builder()
                .url(endpoint)
                .header("Accept", "application/json")
                .header("User-Agent", "PivaSearchBot/2.0 (+https://piva.search)")
                .get()
                .build()
            fastHeadHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()?.take(65_000)
            }
        }.getOrNull()

        return try {
            when {
                // 1. YouTube oEmbed
                lower.contains("youtube.com/watch") ||
                    lower.contains("youtube.com/shorts/") ||
                    lower.contains("youtu.be/") -> {
                    val encoded = URLEncoder.encode(cleanUrl, "UTF-8")
                    val body = fetchJsonText("https://www.youtube.com/oembed?url=$encoded&format=json")
                        ?: return null
                    val obj = JSONObject(body)
                    val title = obj.optString("title").trim()
                    val author = obj.optString("author_name").trim()
                    val thumb = obj.optString("thumbnail_url").trim().takeIf { it.startsWith("http") }
                    if (title.isBlank()) return null
                    val desc = if (author.isNotBlank()) {
                        "Watch \"$title\" by $author on YouTube."
                    } else {
                        "Watch \"$title\" on YouTube."
                    }
                    PageHeadMetadata(
                        url = cleanUrl,
                        canonicalUrl = cleanUrl,
                        domain = domain,
                        title = title,
                        metaDescription = desc,
                        ogImageUrl = thumb,
                        metaKeywords = listOf("YouTube", author).filter { it.isNotBlank() }.joinToString(", ")
                    )
                }

                // 2. Vimeo oEmbed
                lower.contains("vimeo.com/") && Regex("""vimeo\.com/\d+""").containsMatchIn(lower) -> {
                    val encoded = URLEncoder.encode(cleanUrl, "UTF-8")
                    val body = fetchJsonText("https://vimeo.com/api/oembed.json?url=$encoded")
                        ?: return null
                    val obj = JSONObject(body)
                    val title = obj.optString("title").trim()
                    val desc = obj.optString("description").replace(Regex("\\s+"), " ").trim().take(300)
                    val author = obj.optString("author_name").trim()
                    val thumb = obj.optString("thumbnail_url").trim().takeIf { it.startsWith("http") }
                    if (title.isBlank()) return null
                    PageHeadMetadata(
                        url = cleanUrl,
                        canonicalUrl = cleanUrl,
                        domain = domain,
                        title = title,
                        metaDescription = desc.ifBlank { "Watch \"$title\" by $author on Vimeo." },
                        ogImageUrl = thumb,
                        metaKeywords = listOf("Vimeo", author).filter { it.isNotBlank() }.joinToString(", ")
                    )
                }

                // 3. Wikipedia REST Page Summary
                lower.contains(".wikipedia.org/wiki/") -> {
                    val uri = URI(cleanUrl)
                    val host = uri.host ?: "en.wikipedia.org"
                    val slug = uri.rawPath.substringAfter("/wiki/", "").substringBefore("#")
                    if (slug.isBlank()) return null
                    val body = fetchJsonText("https://$host/api/rest_v1/page/summary/$slug")
                        ?: return null
                    val obj = JSONObject(body)
                    val title = obj.optString("title").trim()
                    val extract = obj.optString("extract").replace(Regex("\\s+"), " ").trim().take(320)
                    val shortDesc = obj.optString("description").trim()
                    val thumb = obj.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.startsWith("http") }
                    if (title.isBlank() && extract.isBlank()) return null
                    PageHeadMetadata(
                        url = cleanUrl,
                        canonicalUrl = cleanUrl,
                        domain = domain,
                        title = if (title.isNotBlank()) "$title - Wikipedia" else "",
                        metaDescription = extract.ifBlank { shortDesc },
                        ogImageUrl = thumb,
                        metaKeywords = shortDesc
                    )
                }

                // 4. GitHub Public Repository REST API
                lower.startsWith("https://github.com/") -> {
                    val parts = URI(cleanUrl).path.trim('/').split('/').filter { it.isNotBlank() }
                    if (parts.size < 2 || parts[0].lowercase() in setOf("search", "topics", "explore", "trending", "features", "pricing", "orgs")) {
                        return null
                    }
                    val owner = parts[0]
                    val repo = parts[1]
                    val body = fetchJsonText("https://api.github.com/repos/$owner/$repo") ?: return null
                    val obj = JSONObject(body)
                    val fullName = obj.optString("full_name").trim()
                    val description = obj.optString("description").trim()
                    val stars = obj.optInt("stargazers_count", 0)
                    val lang = obj.optString("language").trim()
                    val topicsArr = obj.optJSONArray("topics") ?: JSONArray()
                    val topics = (0 until topicsArr.length()).mapNotNull { i ->
                        topicsArr.optString(i).takeIf { it.isNotBlank() }
                    }.take(5)
                    val avatar = obj.optJSONObject("owner")?.optString("avatar_url")?.takeIf { it.startsWith("http") }
                    if (fullName.isBlank()) return null
                    val richDesc = buildString {
                        if (description.isNotBlank()) append(description)
                        if (lang.isNotBlank() || stars > 0) {
                            if (isNotEmpty()) append(" • ")
                            if (lang.isNotBlank()) append("$lang open-source repository")
                            if (stars > 0) append(" ($stars stars on GitHub)")
                        }
                    }.take(310)
                    PageHeadMetadata(
                        url = cleanUrl,
                        canonicalUrl = cleanUrl,
                        domain = domain,
                        title = "$fullName — GitHub",
                        metaDescription = richDesc,
                        ogImageUrl = avatar,
                        metaKeywords = (listOf(lang) + topics).filter { it.isNotBlank() }.joinToString(", ")
                    )
                }

                // 5. Reddit Post / Subreddit JSON API
                lower.contains("reddit.com/r/") -> {
                    val jsonEndpoint = cleanUrl.substringBefore("?").trimEnd('/') + ".json?raw_json=1"
                    val body = fetchJsonText(jsonEndpoint) ?: return null
                    val trimmed = body.trim()
                    if (trimmed.startsWith("[")) {
                        val arr = JSONArray(trimmed)
                        val postData = arr.optJSONObject(0)
                            ?.optJSONObject("data")
                            ?.optJSONArray("children")
                            ?.optJSONObject(0)
                            ?.optJSONObject("data") ?: return null
                        val title = postData.optString("title").trim()
                        val selfText = postData.optString("selftext").replace(Regex("\\s+"), " ").trim().take(280)
                        val sub = postData.optString("subreddit_name_prefixed").trim()
                        val thumb = postData.optString("thumbnail").takeIf { it.startsWith("http") }
                        if (title.isBlank()) return null
                        PageHeadMetadata(
                            url = cleanUrl,
                            canonicalUrl = cleanUrl,
                            domain = domain,
                            title = if (sub.isNotBlank()) "$title : $sub" else title,
                            metaDescription = selfText.ifBlank { "Community discussion on $sub: $title" },
                            ogImageUrl = thumb,
                            metaKeywords = sub
                        )
                    } else if (trimmed.startsWith("{")) {
                        val obj = JSONObject(trimmed).optJSONObject("data") ?: return null
                        val title = obj.optString("title").trim()
                        val desc = obj.optString("public_description").replace(Regex("\\s+"), " ").trim().take(280)
                        if (title.isBlank() && desc.isBlank()) return null
                        PageHeadMetadata(
                            url = cleanUrl,
                            canonicalUrl = cleanUrl,
                            domain = domain,
                            title = title,
                            metaDescription = desc
                        )
                    } else {
                        null
                    }
                }

                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Streams only the HTML `<head>` chunk (up to 48 KB, stopping early once `</head>` is found)
     * so gathering real `<title>` and `<meta name="description">` completes in ~150-350ms per site,
     * with automatic multi-source fallback (oEmbed / Wikipedia REST / GitHub API / Reddit JSON)
     * whenever a direct HTML fetch fails or encounters a JS shell / bot-wall.
     */
    fun fetchHeadMetadataFast(url: String): PageHeadMetadata? {
        getCachedHeadMetadata(url)?.let { return it }
        getCachedSnapshot(url)?.let { snap ->
            val fromSnap = PageHeadMetadata(
                url = snap.url,
                canonicalUrl = snap.canonicalUrl,
                domain = snap.domain,
                title = snap.title,
                metaDescription = snap.metaDescription,
                ogImageUrl = snap.ogImageUrl,
                metaKeywords = snap.metaKeywords,
                publishedHint = snap.publishedHint
            )
            putCachedHeadMetadata(fromSnap)
            return fromSnap
        }

        val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(url)
        if (!safety.isSafePublicUrl) return null

        val directParsed: PageHeadMetadata? = try {
            val req = Request.Builder().url(safety.normalizedUrl).get().build()
            fastHeadHttpClient.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                if (!com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(finalUrl).isSafePublicUrl) {
                    return@use null
                }
                if (!resp.isSuccessful) return@use null
                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.isNotBlank() &&
                    !contentType.contains("text/html") &&
                    !contentType.contains("application/xhtml")
                ) {
                    return@use null
                }
                val headChunk = resp.body?.source()?.let { source ->
                    source.request(48_000L)
                    val raw = source.buffer.clone().readUtf8().take(48_000)
                    val headEndIdx = raw.indexOf("</head>", ignoreCase = true)
                    if (headEndIdx > 0) raw.substring(0, (headEndIdx + 7).coerceAtMost(raw.length)) else raw
                } ?: return@use null

                val parsed = parseHeadTitleAndMetaDescription(finalUrl, headChunk)
                if (parsed.title.isNotBlank() || parsed.metaDescription.isNotBlank()) {
                    parsed
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }

        // If direct HTML fetch missed title or meta description (e.g., YouTube/GitHub/Reddit/JS shell),
        // enrich or replace from open multi-source oEmbed/REST metadata endpoints.
        val resolved = if (directParsed == null ||
            directParsed.title.isBlank() ||
            directParsed.metaDescription.length < 36
        ) {
            val fallback = fetchMultiSourceMetadataFallback(safety.normalizedUrl)
            when {
                directParsed == null -> fallback
                fallback == null -> directParsed
                else -> directParsed.copy(
                    title = directParsed.title.ifBlank { fallback.title },
                    metaDescription = if (directParsed.metaDescription.length >= 36) {
                        directParsed.metaDescription
                    } else {
                        fallback.metaDescription
                    },
                    ogImageUrl = directParsed.ogImageUrl ?: fallback.ogImageUrl,
                    metaKeywords = directParsed.metaKeywords.ifBlank { fallback.metaKeywords }
                )
            }
        } else {
            directParsed
        }

        if (resolved != null && (resolved.title.isNotBlank() || resolved.metaDescription.isNotBlank())) {
            putCachedHeadMetadata(resolved)
        }
        return resolved
    }

    /**
     * Picks the clearest display title: prioritizes the authentic gathered HTML `<title>` whenever
     * it is clean and informative, avoiding truncated ellipses, raw URLs, or bot-wall messages.
     */
    fun selectBestDisplayTitle(
        existingTitle: String,
        gatheredTitle: String,
        rawQuery: String = ""
    ): String {
        val cleanExisting = existingTitle.replace(Regex("\\s+"), " ").trim()
        val cleanGathered = gatheredTitle.replace(Regex("\\s+"), " ").trim()
        if (cleanGathered.isBlank() || isBotWallOrGenericTitle(cleanGathered)) {
            return cleanExisting
        }
        val existingLooksWeak = cleanExisting.length < 18 ||
            cleanExisting.startsWith("http", ignoreCase = true) ||
            cleanExisting.endsWith("...") ||
            cleanExisting.endsWith("…") ||
            isBotWallOrGenericTitle(cleanExisting)
        if (existingLooksWeak) return cleanGathered

        // Prefer real gathered HTML <title> when it is well-formed and preserves query relevance
        val queryTokens = Bm25RankingEngine.tokenize(rawQuery, filterStopWords = true)
            .filter { it.length >= 3 }
            .distinct()
        if (queryTokens.isEmpty()) return cleanGathered

        val gatheredLower = cleanGathered.lowercase()
        val existingLower = cleanExisting.lowercase()
        val gatheredHits = queryTokens.count { gatheredLower.contains(it) }
        val existingHits = queryTokens.count { existingLower.contains(it) }
        return if (gatheredHits >= existingHits || cleanGathered.length in 14..125) {
            cleanGathered
        } else {
            cleanExisting
        }
    }

    /**
     * Picks the clearest display description: prioritizes the authentic gathered
     * `<meta name="description">` first for crisp, editorial SERP readability, falling back to
     * a query-focused crawled passage or clean existing snippet only if meta description is absent.
     */
    fun selectBestDisplayDescription(
        existingSnippet: String,
        metaDescription: String,
        queryFocusedPassage: String = ""
    ): String {
        val cleanMeta = metaDescription.replace(Regex("\\s+"), " ").trim()
        val cleanPassage = queryFocusedPassage.replace(Regex("\\s+"), " ").trim()
        val cleanExisting = existingSnippet.replace(Regex("\\s+"), " ").trim()

        if (cleanMeta.length >= 42 && !isBoilerplateOrStubSnippet(cleanMeta)) {
            return cleanMeta
        }
        if (cleanPassage.length >= 55 && !isBoilerplateOrStubSnippet(cleanPassage)) {
            return cleanPassage
        }
        if (cleanExisting.isNotBlank() && !isBoilerplateOrStubSnippet(cleanExisting)) {
            return cleanExisting
        }
        return cleanMeta.ifBlank { cleanPassage.ifBlank { cleanExisting } }
    }

    /**
     * Concurrently gathers authentic HTML `<title>` and `<meta name="description">` tags for the
     * top candidate results within a strict latency budget, upgrading each result's display title,
     * meta description, thumbnail, and tagging `"Meta Verified"` for downstream ranker calibration.
     */
    suspend fun gatherTitleAndMetaDescriptionsForCandidates(
        rawQuery: String,
        candidates: List<WebsiteSearchResult>,
        maxPages: Int = 24,
        totalBudgetMs: Long = 1650L
    ): Pair<List<WebsiteSearchResult>, Int> = withContext(Dispatchers.IO) {
        if (candidates.isEmpty()) return@withContext candidates to 0

        val targets = candidates
            .take(36)
            .filter { site ->
                site.url.startsWith("https://", ignoreCase = true) &&
                    !site.url.substringBefore("?").endsWith(".pdf", ignoreCase = true) &&
                    site.tags.none { it.equals("Meta Verified", ignoreCase = true) }
            }
            .sortedByDescending { site ->
                val needsUpgradeBoost = if (
                    isBoilerplateOrStubSnippet(site.snippet) ||
                    site.title.endsWith("...") ||
                    site.title.endsWith("…") ||
                    site.title.length < 18
                ) 150.0 else 0.0
                needsUpgradeBoost + site.score.totalScore
            }
            .distinctBy { normalizeUrl(it.url).lowercase() }
            .take(maxPages)

        if (targets.isEmpty()) return@withContext candidates to 0

        val fetchedMap = ConcurrentHashMap<String, PageHeadMetadata>()
        withTimeoutOrNull(totalBudgetMs) {
            coroutineScope {
                targets.map { site ->
                    async {
                        val key = normalizeUrl(site.url).lowercase()
                        val meta = withTimeoutOrNull((totalBudgetMs - 80L).coerceAtLeast(500L)) {
                            fetchHeadMetadataFast(site.url)
                        }
                        if (meta != null) {
                            fetchedMap[key] = meta
                        }
                    }
                }.awaitAll()
            }
        }

        if (fetchedMap.isEmpty()) return@withContext candidates to 0

        var enrichedCount = 0
        val upgraded = candidates.map { site ->
            val key = normalizeUrl(site.url).lowercase()
            val meta = fetchedMap[key] ?: return@map site
            val nextTitle = selectBestDisplayTitle(site.title, meta.title, rawQuery)
            val nextSnippet = selectBestDisplayDescription(site.snippet, meta.metaDescription)
            val metaKeywordTags = meta.metaKeywords
                .split(",", ";")
                .map { it.trim() }
                .filter { it.length in 3..26 }
                .take(3)
            val nextTags = (listOf("Meta Verified") + site.tags + metaKeywordTags).distinct().take(6)
            enrichedCount++
            site.copy(
                title = nextTitle,
                snippet = nextSnippet,
                thumbnailUrl = site.thumbnailUrl ?: meta.ogImageUrl,
                publishedHint = site.publishedHint ?: meta.publishedHint,
                tags = nextTags
            )
        }
        upgraded to enrichedCount
    }

    /**
     * Detects synthetic/template news summaries so we never display fabricated copy like
     * "Latest report from Al Jazeera covering ..." in place of an article's authentic meta description.
     */
    fun isSyntheticNewsPlaceholder(text: String): Boolean {
        val t = text.trim().lowercase()
        if (t.isBlank()) return true
        return t.startsWith("latest report from ") ||
            t.startsWith("latest verified news coverage from ") ||
            t.startsWith("latest news report from ") ||
            t.startsWith("breaking news from ") && t.contains(" covering ")
    }

    /**
     * Concurrently fetches authentic `<meta name="description">` / `og:description` / `og:image`
     * from live news article URLs (plus local 24/7 crawler & Firecrawl caches) so the News tab
     * displays each publisher's real original meta description rather than fabricated filler.
     */
    suspend fun enrichNewsItemsWithOriginalMetaDescriptions(
        newsItems: List<NewsSearchResult>,
        maxPages: Int = 24,
        totalBudgetMs: Long = 1650L
    ): List<NewsSearchResult> = withContext(Dispatchers.IO) {
        if (newsItems.isEmpty()) return@withContext newsItems

        // 1. Zero-latency pass from existing head-metadata, Firecrawl, and 24/7 crawler caches
        val cacheUpgraded = newsItems.map { item ->
            val currentClean = sanitizeNewsSummary(
                rawSummary = item.summary,
                title = item.title,
                outletName = item.authorOrOutlet.ifBlank { item.domain }
            )
            if (currentClean.length >= 40 && !isSyntheticNewsPlaceholder(currentClean)) {
                return@map item.copy(summary = currentClean)
            }
            val cachedMeta = getCachedHeadMetadata(item.url)
            val cachedMetaDesc = cachedMeta?.metaDescription.orEmpty()
            val cachedClean = sanitizeNewsSummary(cachedMetaDesc, item.title, item.authorOrOutlet.ifBlank { item.domain })
            if (cachedClean.length >= 24) {
                return@map item.copy(
                    summary = cachedClean,
                    imageUrl = item.imageUrl ?: cachedMeta?.ogImageUrl
                )
            }
            val crawled = com.example.data.PivaContinuousCrawlerEngine.getCachedCrawledPage(item.url)
            val crawledClean = sanitizeNewsSummary(crawled?.metaDescription.orEmpty(), item.title, item.authorOrOutlet.ifBlank { item.domain })
            if (crawledClean.length >= 24) {
                return@map item.copy(summary = crawledClean)
            }
            val fc = PivaFirecrawlEngine.getCachedScrape(item.url)
            val fcClean = sanitizeNewsSummary(fc?.metadata?.description.orEmpty(), item.title, item.authorOrOutlet.ifBlank { item.domain })
            if (fcClean.length >= 24) {
                return@map item.copy(summary = fcClean, imageUrl = item.imageUrl ?: fc?.metadata?.ogImage)
            }
            item.copy(summary = currentClean)
        }

        // 2. Live concurrent <head> meta-description fetch for items still lacking an authentic description
        val targets = cacheUpgraded
            .filter { item ->
                item.url.startsWith("https://", ignoreCase = true) &&
                    (item.summary.length < 36 || isSyntheticNewsPlaceholder(item.summary))
            }
            .distinctBy { normalizeUrl(it.url).lowercase() }
            .take(maxPages)

        if (targets.isEmpty()) return@withContext cacheUpgraded

        val fetchedByKey = ConcurrentHashMap<String, PageHeadMetadata>()
        withTimeoutOrNull(totalBudgetMs) {
            coroutineScope {
                targets.map { item ->
                    async {
                        val key = normalizeUrl(item.url).lowercase()
                        val meta = withTimeoutOrNull((totalBudgetMs - 100L).coerceAtLeast(500L)) {
                            fetchHeadMetadataFast(item.url)
                        }
                        if (meta != null && meta.metaDescription.isNotBlank()) {
                            fetchedByKey[key] = meta
                        }
                    }
                }.awaitAll()
            }
        }

        if (fetchedByKey.isEmpty()) return@withContext cacheUpgraded

        cacheUpgraded.map { item ->
            val key = normalizeUrl(item.url).lowercase()
            val meta = fetchedByKey[key] ?: return@map item
            val authenticDesc = sanitizeNewsSummary(
                rawSummary = meta.metaDescription,
                title = item.title,
                outletName = item.authorOrOutlet.ifBlank { item.domain }
            )
            if (authenticDesc.length >= 20 && !isBoilerplateOrStubSnippet(authenticDesc)) {
                val resolvedUrl = meta.canonicalUrl.takeIf {
                    it.startsWith("https://", ignoreCase = true) && !it.contains("news.google.com", ignoreCase = true)
                } ?: item.url
                val resolvedDomain = if (item.domain.contains("news.google.com", ignoreCase = true) && meta.domain.isNotBlank()) {
                    meta.domain
                } else {
                    item.domain
                }
                item.copy(
                    url = resolvedUrl,
                    domain = resolvedDomain,
                    summary = authenticDesc,
                    imageUrl = item.imageUrl ?: meta.ogImageUrl
                )
            } else {
                item
            }
        }
    }

    /**
     * Decodes DuckDuckGo redirect links (`//duckduckgo.com/l/?uddg=https%3A%2F%2F...`) into clean
     * canonical destination URLs and rejects ad-click redirects (`y.js`, `ad_provider=`).
     */
    fun unwrapSearchResultUrl(rawHref: String): String? {
        val trimmed = rawHref.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        if (lower.contains("duckduckgo.com/y.js") ||
            lower.contains("ad_provider=") ||
            lower.contains("ad_domain=") ||
            lower.startsWith("javascript:") ||
            lower.startsWith("mailto:")
        ) {
            return null
        }

        val normalized = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> trimmed
        }

        val extracted = if (normalized.contains("uddg=")) {
            val encodedPart = normalized.substringAfter("uddg=").substringBefore("&")
            runCatching { URLDecoder.decode(encodedPart, "UTF-8") }.getOrNull() ?: return null
        } else {
            normalized
        }

        if (!extracted.startsWith("http://", ignoreCase = true) &&
            !extracted.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        return PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(extracted).first
    }

    /**
     * Parses DuckDuckGo HTML (`html.duckduckgo.com/html/`) and Lite (`lite.duckduckgo.com/lite/`)
     * search result pages cleanly into structured `WebsiteSearchResult` objects using a fast
     * zero-dependency pure-Kotlin HTML parser.
     */
    fun parseDuckDuckGoHtmlResults(
        html: String,
        rawQuery: String,
        nodeWeight: Double = 1.25
    ): List<WebsiteSearchResult> {
        val parsed = mutableListOf<WebsiteSearchResult>()
        val seenUrls = HashSet<String>()

        // Format A: html.duckduckgo.com/html/ — split into organic result chunks and skip .result--ad blocks
        val adBlockRegex = Regex(
            """<div\b[^>]*class\s*=\s*["'][^"']*result--ad[^"']*["'][^>]*>[\s\S]*?</div>\s*(?=<div\b[^>]*class\s*=\s*["'][^"']*result|</body|$)""",
            RegexOption.IGNORE_CASE
        )
        val cleanedHtml = adBlockRegex.replace(html, " ")

        val ddgLinkRegex = Regex(
            """<a\b[^>]*class\s*=\s*["'][^"']*result__a[^"']*["'][^>]*href\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</a>|<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*class\s*=\s*["'][^"']*result__a[^"']*["'][^>]*>([\s\S]*?)</a>""",
            RegexOption.IGNORE_CASE
        )
        val ddgSnippetRegex = Regex(
            """<(?:a|div|span)\b[^>]*class\s*=\s*["'][^"']*result__snippet[^"']*["'][^>]*>([\s\S]*?)</(?:a|div|span)>""",
            RegexOption.IGNORE_CASE
        )

        val linkMatches = ddgLinkRegex.findAll(cleanedHtml).toList()
        for ((idx, m) in linkMatches.withIndex()) {
            val rawHref = (m.groupValues[1].ifBlank { m.groupValues[3] }).trim()
            val rawTitleHtml = m.groupValues[2].ifBlank { m.groupValues[4] }
            val cleanUrl = unwrapSearchResultUrl(decodeHtmlEntities(rawHref)) ?: continue
            if (!seenUrls.add(cleanUrl.lowercase())) continue

            val title = stripTagsAndDecode(rawTitleHtml)
            if (title.isBlank()) continue

            val nextStart = linkMatches.getOrNull(idx + 1)?.range?.first ?: cleanedHtml.length
            val window = cleanedHtml.substring(m.range.last + 1, nextStart.coerceAtMost(cleanedHtml.length))
            val snippet = ddgSnippetRegex.find(window)?.groupValues?.getOrNull(1)?.let { stripTagsAndDecode(it) }.orEmpty()

            val domain = extractDomainHost(cleanUrl)
            if (domain.isBlank() || domain.contains("duckduckgo.com")) continue

            val positionAuthority = (0.94 - idx * 0.012).coerceIn(0.76, 0.94)
            val score = Bm25RankingEngine.scoreDocument(
                rawQuery = rawQuery,
                title = title,
                snippet = snippet,
                urlOrDomain = cleanUrl,
                baseDomainAuthority = positionAuthority,
                nodeWeight = nodeWeight
            )
            parsed.add(
                WebsiteSearchResult(
                    id = "ddg_web_${cleanUrl.hashCode()}_$idx",
                    title = title,
                    url = cleanUrl,
                    domain = domain,
                    snippet = snippet.ifBlank { "$title — $domain" },
                    sourceNode = "Live Web Search",
                    faviconUrl = "https://$domain/favicon.ico",
                    tags = listOf("Live Web", domain),
                    score = score
                )
            )
            if (parsed.size >= 30) break
        }

        // Format B: lite.duckduckgo.com/lite/ (a.result-link + td.result-snippet)
        if (parsed.isEmpty()) {
            val liteLinkRegex = Regex(
                """<a\b[^>]*class\s*=\s*["'][^"']*result-link[^"']*["'][^>]*href\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</a>|<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*class\s*=\s*["'][^"']*result-link[^"']*["'][^>]*>([\s\S]*?)</a>""",
                RegexOption.IGNORE_CASE
            )
            val liteSnippetRegex = Regex(
                """<td\b[^>]*class\s*=\s*["'][^"']*result-snippet[^"']*["'][^>]*>([\s\S]*?)</td>""",
                RegexOption.IGNORE_CASE
            )
            val liteLinks = liteLinkRegex.findAll(cleanedHtml).toList()
            val liteSnippets = liteSnippetRegex.findAll(cleanedHtml).map { stripTagsAndDecode(it.groupValues[1]) }.toList()
            for ((idx, m) in liteLinks.withIndex()) {
                val rawHref = (m.groupValues[1].ifBlank { m.groupValues[3] }).trim()
                val rawTitleHtml = m.groupValues[2].ifBlank { m.groupValues[4] }
                val cleanUrl = unwrapSearchResultUrl(decodeHtmlEntities(rawHref)) ?: continue
                if (!seenUrls.add(cleanUrl.lowercase())) continue
                val title = stripTagsAndDecode(rawTitleHtml)
                if (title.isBlank()) continue
                val snippet = liteSnippets.getOrNull(idx).orEmpty()
                val domain = extractDomainHost(cleanUrl)
                if (domain.isBlank() || domain.contains("duckduckgo.com")) continue

                val positionAuthority = (0.93 - idx * 0.012).coerceIn(0.76, 0.93)
                val score = Bm25RankingEngine.scoreDocument(
                    rawQuery = rawQuery,
                    title = title,
                    snippet = snippet,
                    urlOrDomain = cleanUrl,
                    baseDomainAuthority = positionAuthority,
                    nodeWeight = nodeWeight
                )
                parsed.add(
                    WebsiteSearchResult(
                        id = "ddg_lite_${cleanUrl.hashCode()}_$idx",
                        title = title,
                        url = cleanUrl,
                        domain = domain,
                        snippet = snippet.ifBlank { "$title — $domain" },
                        sourceNode = "Live Web Search",
                        faviconUrl = "https://$domain/favicon.ico",
                        tags = listOf("Live Web", domain),
                        score = score
                    )
                )
                if (parsed.size >= 30) break
            }
        }

        return parsed
    }

    fun urlEncodeUtf8(raw: String): String =
        runCatching { URLEncoder.encode(raw, "UTF-8") }.getOrDefault(raw.replace(" ", "+"))

    /**
     * Sanitizes news article summaries so raw URLs (e.g. `https://www.bbc.com/...` or Google News
     * redirect links), HTML tags, and redundant headline echoes NEVER appear as article descriptions.
     */
    fun sanitizeNewsSummary(
        rawSummary: String,
        title: String,
        outletName: String,
        regionLabel: String = ""
    ): String {
        val cleanTitle = stripTagsAndDecode(title)
            .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val stripped = stripTagsAndDecode(rawSummary)
            .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bwww\.[a-z0-9.-]+\.[a-z]{2,}\S*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b[a-z0-9.-]+\.(?:com|org|net|co\.uk|gov|edu|in|np)/\S*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+[-–—|•:]+\s*$"""), "")
            .replace(Regex("""^\s*[-–—|•:]+\s*"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (stripped.isBlank() || isSyntheticNewsPlaceholder(stripped)) {
            return ""
        }

        val cleanOutlet = outletName.trim().ifBlank { "" }
        val isRedundantWithTitle = stripped.equals(cleanTitle, ignoreCase = true) ||
            (cleanOutlet.isNotBlank() && stripped.equals("$cleanTitle $cleanOutlet", ignoreCase = true)) ||
            (cleanOutlet.isNotBlank() && stripped.equals("$cleanTitle - $cleanOutlet", ignoreCase = true)) ||
            (cleanTitle.length >= 16 && stripped.startsWith(cleanTitle, ignoreCase = true) && stripped.length <= cleanTitle.length + cleanOutlet.length + 10)

        if (stripped.length >= 20 && !isRedundantWithTitle && !isBoilerplateOrStubSnippet(stripped)) {
            return stripped.take(320)
        }
        // NEVER fabricate synthetic "Latest report from <Outlet> covering <Title>." text —
        // return empty so the live <meta name="description"> enricher or UI handles missing descriptions cleanly.
        return ""
    }

    /**
     * Parses live geo-aware News RSS XML (e.g., Google News RSS) into clean `NewsSearchResult`
     * entries with real publication timestamps and outlet names.
     */
    fun parseGeoNewsRssItems(
        xml: String,
        rawQuery: String,
        region: SearchRegionFilter
    ): List<NewsSearchResult> {
        val itemRegex = Regex("""<item\b[^>]*>([\s\S]*?)</item>""", RegexOption.IGNORE_CASE)
        val titleRegex = Regex("""<title\b[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
        val linkRegex = Regex("""<link\b[^>]*>([\s\S]*?)</link>""", RegexOption.IGNORE_CASE)
        val pubDateRegex = Regex("""<pubDate\b[^>]*>([\s\S]*?)</pubDate>""", RegexOption.IGNORE_CASE)
        val sourceRegex = Regex("""<source\b[^>]*url\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</source>""", RegexOption.IGNORE_CASE)
        val descRegex = Regex("""<description\b[^>]*>([\s\S]*?)</description>""", RegexOption.IGNORE_CASE)

        val results = mutableListOf<NewsSearchResult>()
        val seen = HashSet<String>()
        for ((idx, m) in itemRegex.findAll(xml).withIndex()) {
            val block = m.groupValues[1]
            val rawTitle = titleRegex.find(block)?.groupValues?.getOrNull(1)
                ?.removePrefix("<![CDATA[")?.removeSuffix("]]>")?.let { stripTagsAndDecode(it) }.orEmpty()
            val rawLink = linkRegex.find(block)?.groupValues?.getOrNull(1)
                ?.removePrefix("<![CDATA[")?.removeSuffix("]]>")?.trim().orEmpty()
            if (rawTitle.isBlank() || !rawLink.startsWith("http")) continue
            if (!seen.add(rawTitle.lowercase())) continue

            val sourceMatch = sourceRegex.find(block)
            val outletUrl = sourceMatch?.groupValues?.getOrNull(1).orEmpty()
            val outletName = sourceMatch?.groupValues?.getOrNull(2)?.let { stripTagsAndDecode(it) }
                ?.ifBlank { extractDomainHost(rawLink) } ?: extractDomainHost(rawLink)
            val cleanDomain = if (outletUrl.startsWith("http")) extractDomainHost(outletUrl) else extractDomainHost(rawLink)
            val pubDate = pubDateRegex.find(block)?.groupValues?.getOrNull(1)?.trim()?.take(22).orEmpty().ifBlank { "Today" }
            val descText = descRegex.find(block)?.groupValues?.getOrNull(1)
                ?.removePrefix("<![CDATA[")?.removeSuffix("]]>")?.let { stripTagsAndDecode(it) }.orEmpty()
            val cleanTitle = rawTitle.substringBeforeLast(" - $outletName").trim().ifBlank { rawTitle }
            val summary = sanitizeNewsSummary(
                rawSummary = descText,
                title = cleanTitle,
                outletName = outletName,
                regionLabel = region.label
            )

            val bm25 = Bm25RankingEngine.scoreDocument(
                rawQuery = rawQuery,
                title = cleanTitle,
                snippet = summary,
                urlOrDomain = outletUrl.ifBlank { rawLink },
                baseDomainAuthority = 0.90
            ).totalScore

            results.add(
                NewsSearchResult(
                    id = "geo_news_${cleanTitle.hashCode()}_$idx",
                    title = cleanTitle,
                    url = rawLink,
                    domain = cleanDomain.ifBlank { "news.google.com" },
                    summary = summary,
                    authorOrOutlet = outletName,
                    publishedDate = pubDate,
                    engagementLabel = "${region.label} Live News",
                    sourceNode = "Live Geo News (${region.label})",
                    score = bm25 + (10 - idx).coerceAtLeast(0) * 0.4
                )
            )
            if (results.size >= 30) break
        }
        return results
    }

    /**
     * Direct fast-crawl RSS endpoints for major global/Indian news, business, and sports publishers.
     */
    val DIRECT_PUBLISHER_RSS_FEEDS: Map<String, Pair<String, String>> = mapOf(
        "bbc" to ("BBC News" to "https://feeds.bbci.co.uk/news/world/rss.xml"),
        "cnn" to ("CNN" to "https://rss.cnn.com/rss/edition.rss"),
        "cnbc" to ("CNBC" to "https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114"),
        "abcnews" to ("ABC News" to "https://abcnews.go.com/abcnews/topstories"),
        "skynews" to ("Sky News" to "https://feeds.skynews.com/feeds/rss/world.xml"),
        "aajtak" to ("Aaj Tak" to "https://www.aajtak.in/rssfeeds/?id=home"),
        "moneycontrol" to ("Moneycontrol" to "https://www.moneycontrol.com/rss/latestnews.xml"),
        "livemint" to ("Mint" to "https://www.livemint.com/rss/news"),
        "espn" to ("ESPN" to "https://www.espn.com/espn/rss/news"),
        "espncricinfo" to ("ESPNcricinfo" to "https://www.espncricinfo.com/rss/content/story/feeds/0.xml")
    )

    /**
     * Selects the fastest, highest-signal direct publisher RSS feeds to crawl concurrently for a query.
     */
    fun selectPublisherFeedsForQuery(analysis: PivaNlpQueryAnalysis): List<Pair<String, String>> {
        val lower = analysis.rawQuery.lowercase()
        val chosenKeys = LinkedHashSet<String>()

        // Explicit publisher name triggers always crawl that outlet immediately
        if (lower.contains("bbc")) chosenKeys.add("bbc")
        if (lower.contains("cnn")) chosenKeys.add("cnn")
        if (lower.contains("cnbc")) chosenKeys.add("cnbc")
        if (lower.contains("abc news") || lower.contains("abcnews")) chosenKeys.add("abcnews")
        if (lower.contains("sky news") || lower.contains("sky sports")) chosenKeys.add("skynews")
        if (lower.contains("aaj tak") || lower.contains("aajtak")) chosenKeys.add("aajtak")
        if (lower.contains("moneycontrol")) chosenKeys.add("moneycontrol")
        if (lower.contains("mint") || lower.contains("livemint")) chosenKeys.add("livemint")
        if (lower.contains("espn")) chosenKeys.add("espn")
        if (lower.contains("cricinfo") || lower.contains("cricket")) chosenKeys.add("espncricinfo")

        when (analysis.vertical) {
            com.example.data.PivaNlpVertical.SPORTS_LIVE -> {
                chosenKeys.addAll(listOf("espncricinfo", "espn", "bbc", "skynews"))
            }
            com.example.data.PivaNlpVertical.FINANCE_INVESTING -> {
                when (analysis.effectiveRegion) {
                    SearchRegionFilter.INDIA, SearchRegionFilter.NEPAL ->
                        chosenKeys.addAll(listOf("moneycontrol", "livemint", "cnbc", "bbc"))
                    else ->
                        chosenKeys.addAll(listOf("cnbc", "moneycontrol", "livemint", "bbc"))
                }
            }
            com.example.data.PivaNlpVertical.NEWS_CURRENT -> {
                when (analysis.effectiveRegion) {
                    SearchRegionFilter.INDIA, SearchRegionFilter.NEPAL ->
                        chosenKeys.addAll(listOf("aajtak", "moneycontrol", "livemint", "bbc", "cnn"))
                    SearchRegionFilter.USA ->
                        chosenKeys.addAll(listOf("cnn", "cnbc", "abcnews", "bbc"))
                    SearchRegionFilter.UK ->
                        chosenKeys.addAll(listOf("bbc", "skynews", "cnn", "cnbc"))
                    else ->
                        chosenKeys.addAll(listOf("bbc", "cnn", "cnbc", "abcnews", "skynews"))
                }
            }
            else -> Unit
        }

        return chosenKeys.take(5).mapNotNull { DIRECT_PUBLISHER_RSS_FEEDS[it] }
    }

    /**
     * Parses a direct publisher RSS feed (BBC, CNN, CNBC, ABC News, Sky News, Aaj Tak, Moneycontrol,
     * Mint, ESPN, ESPNcricinfo) and filters items matching the user's query tokens (or returns top
     * headlines if the user searched directly for that publisher or general breaking news).
     */
    fun parseDirectPublisherRssItems(
        xml: String,
        outletName: String,
        rawQuery: String,
        nodeWeight: Double = 1.25
    ): Pair<List<WebsiteSearchResult>, List<NewsSearchResult>> {
        val itemRegex = Regex("""<item\b[^>]*>([\s\S]*?)</item>""", RegexOption.IGNORE_CASE)
        val titleRegex = Regex("""<title\b[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
        val linkRegex = Regex("""<link\b[^>]*>([\s\S]*?)</link>""", RegexOption.IGNORE_CASE)
        val pubDateRegex = Regex("""<pubDate\b[^>]*>([\s\S]*?)</pubDate>""", RegexOption.IGNORE_CASE)
        val descRegex = Regex("""<description\b[^>]*>([\s\S]*?)</description>""", RegexOption.IGNORE_CASE)

        val lowerQuery = rawQuery.lowercase()
        val outletLower = outletName.lowercase()
        val explicitOutletQuery = lowerQuery.contains(outletLower) ||
            lowerQuery.contains(outletLower.replace(" ", "")) ||
            lowerQuery.contains("today news") ||
            lowerQuery.contains("latest news") ||
            lowerQuery.contains("breaking news") ||
            lowerQuery.contains("headlines")

        val queryTokens = Bm25RankingEngine.tokenize(rawQuery)
            .filter { it.length >= 3 && it !in setOf("news", "today", "latest", "live", "breaking", "update", "updates") }
            .distinct()

        val webResults = mutableListOf<WebsiteSearchResult>()
        val newsResults = mutableListOf<NewsSearchResult>()
        val seenUrls = HashSet<String>()

        for ((idx, m) in itemRegex.findAll(xml).withIndex()) {
            val block = m.groupValues[1]
            val rawTitle = titleRegex.find(block)?.groupValues?.getOrNull(1)
                ?.removePrefix("<![CDATA[")?.removeSuffix("]]>")?.let { stripTagsAndDecode(it) }.orEmpty()
            val rawLink = linkRegex.find(block)?.groupValues?.getOrNull(1)
                ?.removePrefix("<![CDATA[")?.removeSuffix("]]>")?.trim().orEmpty()
            if (rawTitle.isBlank() || !rawLink.startsWith("http")) continue
            if (!seenUrls.add(rawLink.lowercase().trimEnd('/'))) continue

            val descText = descRegex.find(block)?.groupValues?.getOrNull(1)
                ?.removePrefix("<![CDATA[")?.removeSuffix("]]>")?.let { stripTagsAndDecode(it) }.orEmpty()
            val pubDate = pubDateRegex.find(block)?.groupValues?.getOrNull(1)?.trim()?.take(22).orEmpty().ifBlank { "Live" }
            val combinedLower = "$rawTitle $descText".lowercase()

            val tokenMatches = if (queryTokens.isEmpty()) 1 else queryTokens.count { combinedLower.contains(it) }
            if (!explicitOutletQuery && tokenMatches == 0) continue

            val domain = extractDomainHost(rawLink).ifBlank { outletLower.replace(" ", "") + ".com" }
            val snippet = sanitizeNewsSummary(
                rawSummary = descText,
                title = rawTitle,
                outletName = outletName
            )
            val bm25 = Bm25RankingEngine.scoreDocument(
                rawQuery = rawQuery,
                title = rawTitle,
                snippet = snippet,
                urlOrDomain = rawLink,
                baseDomainAuthority = 0.94,
                nodeWeight = nodeWeight
            )

            webResults.add(
                WebsiteSearchResult(
                    id = "pub_rss_${domain.hashCode()}_${rawLink.hashCode()}_$idx",
                    title = "$rawTitle — $outletName",
                    url = rawLink,
                    domain = domain,
                    faviconUrl = "https://www.google.com/s2/favicons?sz=64&domain=$domain",
                    snippet = snippet.take(280),
                    sourceNode = "Publisher RSS ($outletName)",
                    score = bm25,
                    tags = listOf("News", outletName, "Live RSS"),
                    publishedHint = pubDate,
                    waybackArchiveUrl = "https://web.archive.org/web/*/$rawLink"
                )
            )
            newsResults.add(
                NewsSearchResult(
                    id = "pub_news_${domain.hashCode()}_${rawLink.hashCode()}_$idx",
                    title = rawTitle,
                    url = rawLink,
                    domain = domain,
                    summary = snippet.take(260),
                    authorOrOutlet = outletName,
                    publishedDate = pubDate,
                    engagementLabel = "$outletName Live Feed",
                    sourceNode = "Publisher RSS ($outletName)",
                    score = bm25.totalScore + (6 - idx).coerceAtLeast(0) * 0.5
                )
            )
            if (webResults.size >= 4) break
        }
        return webResults to newsResults
    }

    /**
     * Fetches real general open-web search results, NLP vertical-authority results (W3Schools,
     * GeeksforGeeks, Investopedia, Mayo Clinic, ESPNcricinfo, Reddit, etc.), live geo-aware news,
     * and video links for ANY query in parallel.
     */
    suspend fun searchLiveOpenWeb(
        rawQuery: String,
        coreSubject: String,
        nodeWeight: Double = 1.25,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        timeRange: SearchTimeRange = SearchTimeRange.ANY_TIME
    ): LiveInternetSearchEngine.LiveNodeBundle = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val analysis: PivaNlpQueryAnalysis = PivaNlpIntentAndGeoEngine.analyzeQuery(rawQuery, regionFilter)
        val activeWorldCountry = com.example.data.PivaWorldCountriesEngine.getActiveCountry()
        val regionCode = if (!activeWorldCountry.isGlobal) {
            activeWorldCountry.ddgRegionCode
        } else {
            analysis.duckDuckGoRegionCode
        }
        val dfParam = when (timeRange) {
            SearchTimeRange.PAST_24H -> "&df=d"
            SearchTimeRange.PAST_WEEK -> "&df=w"
            SearchTimeRange.PAST_MONTH -> "&df=m"
            SearchTimeRange.PAST_YEAR -> "&df=y"
            SearchTimeRange.ANY_TIME -> ""
        }
        val queryWithGeoHint = when {
            !activeWorldCountry.isGlobal &&
                !rawQuery.contains(activeWorldCountry.name, ignoreCase = true) &&
                (analysis.vertical == com.example.data.PivaNlpVertical.NEWS_CURRENT ||
                    analysis.vertical == com.example.data.PivaNlpVertical.WEATHER_LIVE ||
                    analysis.vertical == com.example.data.PivaNlpVertical.TRAVEL_PLACES) -> {
                "${rawQuery.trim()} ${activeWorldCountry.name}".trim()
            }
            analysis.effectiveRegion != SearchRegionFilter.GLOBAL &&
                !analysis.isExplicitGeoQuery &&
                (analysis.vertical == com.example.data.PivaNlpVertical.NEWS_CURRENT ||
                    analysis.vertical == com.example.data.PivaNlpVertical.WEATHER_LIVE) -> {
                "${rawQuery.trim()} ${analysis.effectiveRegion.countryHint}".trim()
            }
            else -> rawQuery.trim().ifBlank { coreSubject }
        }
        val encodedQuery = urlEncodeUtf8(queryWithGeoHint)

        val (websites, geoNews, discoveredVideos) = kotlinx.coroutines.supervisorScope {
            val priorityAuthorityWebsites = java.util.concurrent.ConcurrentLinkedQueue<WebsiteSearchResult>()
            val generalWebsites = java.util.concurrent.ConcurrentLinkedQueue<WebsiteSearchResult>()
            val collectedNews = java.util.concurrent.ConcurrentLinkedQueue<NewsSearchResult>()
            val collectedVideoSites = java.util.concurrent.ConcurrentLinkedQueue<WebsiteSearchResult>()

            val subJobs = mutableListOf<kotlinx.coroutines.Job>()
            val quorumReady = CompletableDeferred<Unit>()
            val completedCount = java.util.concurrent.atomic.AtomicInteger(0)
            var expectedJobs = 0

            fun notifySubJobFinished() {
                val done = completedCount.incrementAndGet()
                val totalFound = priorityAuthorityWebsites.size + generalWebsites.size
                if ((totalFound >= 14 && priorityAuthorityWebsites.isNotEmpty()) ||
                    totalFound >= 22 ||
                    (expectedJobs > 0 && done >= expectedJobs)
                ) {
                    quorumReady.complete(Unit)
                }
            }

            fun launchSubJob(timeoutMs: Long, block: suspend () -> Unit) {
                subJobs.add(launch {
                    try {
                        withTimeoutOrNull(timeoutMs) {
                            runCatching { block() }
                        }
                    } finally {
                        notifySubJobFinished()
                    }
                })
            }

            // Yield 24/7 background crawler immediately so active user search has 100% network & CPU priority (zero lag!)
            com.example.data.PivaContinuousCrawlerEngine.yieldForActiveSearch(4500L)

            // 1. Highest priority: Targeted Vertical Authority Query (Mayo Clinic/NIH for Health, Investopedia for Finance, DPReview for Photography, etc.)
            val targeted = analysis.targetedAuthorityQuery
            if (!targeted.isNullOrBlank()) {
                launchSubJob(1150L) {
                        val encAuth = URLEncoder.encode(targeted, "UTF-8")
                        val body = fetchHtml("https://html.duckduckgo.com/html/?q=$encAuth&kl=$regionCode$dfParam")
                            ?: fetchHtml("https://lite.duckduckgo.com/lite/?q=$encAuth&kl=$regionCode$dfParam")
                        if (!body.isNullOrBlank()) {
                            parseDuckDuckGoHtmlResults(body, rawQuery, nodeWeight * 1.18).forEach { site ->
                                priorityAuthorityWebsites.add(
                                    site.copy(
                                        sourceNode = "Live Authority (${analysis.vertical.badgeLabel})",
                                        tags = (listOf(analysis.vertical.badgeLabel, "Live Authority") + site.tags).distinct().take(5)
                                    )
                                )
                            }
                        }
                }
            }

            // 1b. Guaranteed Encyclopedia (Britannica) & Category-Leader High-DA Live Lookup
            val categoryLeaderQuery = when (analysis.vertical) {
                com.example.data.PivaNlpVertical.FINANCE_INVESTING ->
                    "${analysis.coreSubject} (site:investopedia.com OR site:investing.com OR site:imf.org OR site:reuters.com)"
                com.example.data.PivaNlpVertical.HEALTH_MEDICAL ->
                    "${analysis.coreSubject} (site:mayoclinic.org OR site:who.int OR site:cdc.gov OR site:nhs.uk OR site:medlineplus.gov)"
                com.example.data.PivaNlpVertical.CODING_TUTORIAL ->
                    "${analysis.coreSubject} (site:developer.mozilla.org OR site:w3schools.com OR site:geeksforgeeks.org OR site:stackoverflow.com)"
                com.example.data.PivaNlpVertical.SCIENCE_SPACE,
                com.example.data.PivaNlpVertical.EDUCATION_LEARNING ->
                    "${analysis.coreSubject} (site:britannica.com OR site:nasa.gov OR site:nature.com OR site:khanacademy.org)"
                else ->
                    "${analysis.coreSubject} site:britannica.com"
            }
            if (analysis.coreSubject.length >= 2 && categoryLeaderQuery != targeted) {
                launchSubJob(1050L) {
                    val encCat = URLEncoder.encode(categoryLeaderQuery, "UTF-8")
                    val body = fetchHtml("https://lite.duckduckgo.com/lite/?q=$encCat&kl=$regionCode$dfParam")
                        ?: fetchHtml("https://html.duckduckgo.com/html/?q=$encCat&kl=$regionCode$dfParam")
                    if (!body.isNullOrBlank()) {
                        parseDuckDuckGoHtmlResults(body, rawQuery, nodeWeight * 1.22).take(4).forEach { site ->
                            val isBrit = site.domain.contains("britannica.com", ignoreCase = true)
                            priorityAuthorityWebsites.add(
                                site.copy(
                                    sourceNode = if (isBrit) "Britannica Live" else "Category Authority (${analysis.vertical.badgeLabel})",
                                    tags = (listOf(if (isBrit) "Encyclopedia" else "High Authority", analysis.vertical.badgeLabel) + site.tags).distinct().take(5)
                                )
                            )
                        }
                    }
                }
            }

            // 2. General Live Open-Web Search (HTML + Lite racing in parallel)
            launchSubJob(1150L) {
                val body = fetchHtml("https://html.duckduckgo.com/html/?q=$encodedQuery&kl=$regionCode$dfParam")
                if (!body.isNullOrBlank()) {
                    generalWebsites.addAll(parseDuckDuckGoHtmlResults(body, rawQuery, nodeWeight))
                }
            }
            launchSubJob(1100L) {
                val body = fetchHtml("https://lite.duckduckgo.com/lite/?q=$encodedQuery&kl=$regionCode$dfParam")
                if (!body.isNullOrBlank()) {
                    generalWebsites.addAll(parseDuckDuckGoHtmlResults(body, rawQuery, nodeWeight))
                }
            }

            // 3. Universal Vertical Specialist Discovery
            val routedUniversal = com.example.data.PivaUniversalVerticalRegistry.routeQuery(rawQuery)
            val discoveryQuery = com.example.data.PivaUniversalVerticalRegistry.buildVerticalDiscoveryQuery(routedUniversal)
            if (!discoveryQuery.isNullOrBlank() && discoveryQuery != targeted) {
                launchSubJob(1100L) {
                    val encVert = URLEncoder.encode(discoveryQuery, "UTF-8")
                    val body = fetchHtml("https://lite.duckduckgo.com/lite/?q=$encVert&kl=$regionCode$dfParam")
                        ?: fetchHtml("https://html.duckduckgo.com/html/?q=$encVert&kl=$regionCode$dfParam")
                    if (!body.isNullOrBlank()) {
                        parseDuckDuckGoHtmlResults(body, routedUniversal.cleanQuery, nodeWeight * 1.15).forEach { site ->
                            priorityAuthorityWebsites.add(
                                site.copy(
                                    sourceNode = "Vertical Specialist (${routedUniversal.activeVerticalBadge})",
                                    tags = (listOf(routedUniversal.primaryVertical?.shortLabel ?: "Specialist") + site.tags).distinct().take(5)
                                )
                            )
                        }
                    }
                }
            }

            // 4. Geo-Aware Google News RSS (supports all 195 world countries + Global)
            launchSubJob(1050L) {
                val rssUrl = if (!activeWorldCountry.isGlobal) {
                    com.example.data.PivaWorldCountriesEngine.buildLocalizedGoogleNewsRssUrl(rawQuery, activeWorldCountry)
                } else {
                    val (gl, ceid) = when (analysis.effectiveRegion) {
                        SearchRegionFilter.USA -> "US" to "US:en"
                        SearchRegionFilter.NEPAL -> "NP" to "NP:en"
                        SearchRegionFilter.INDIA -> "IN" to "IN:en"
                        SearchRegionFilter.UK -> "GB" to "GB:en"
                        SearchRegionFilter.JAPAN -> "JP" to "JP:en"
                        SearchRegionFilter.EUROPE -> "DE" to "DE:en"
                        SearchRegionFilter.GLOBAL -> "US" to "US:en"
                    }
                    val newsEnc = urlEncodeUtf8(queryWithGeoHint)
                    "https://news.google.com/rss/search?q=$newsEnc&hl=en-$gl&gl=$gl&ceid=$ceid"
                }
                val xml = fetchHtml(rssUrl)
                if (!xml.isNullOrBlank()) {
                    collectedNews.addAll(parseGeoNewsRssItems(xml, rawQuery, analysis.effectiveRegion))
                }
            }

            // 4b. Live Per-Country ccTLD Site Discovery (dynamically searches millions of real sites across any selected country)
            if (!activeWorldCountry.isGlobal) {
                val ccTldQuery = com.example.data.PivaWorldCountriesEngine.buildCountryLiveCcTldQuery(
                    country = activeWorldCountry,
                    coreQuery = analysis.coreSubject.ifBlank { rawQuery }
                )
                if (!ccTldQuery.isNullOrBlank()) {
                    launchSubJob(1150L) {
                        val encCc = URLEncoder.encode(ccTldQuery, "UTF-8")
                        val body = fetchHtml("https://lite.duckduckgo.com/lite/?q=$encCc&kl=${activeWorldCountry.ddgRegionCode}$dfParam")
                            ?: fetchHtml("https://html.duckduckgo.com/html/?q=$encCc&kl=${activeWorldCountry.ddgRegionCode}$dfParam")
                        if (!body.isNullOrBlank()) {
                            parseDuckDuckGoHtmlResults(body, rawQuery, nodeWeight * 1.18).forEach { site ->
                                priorityAuthorityWebsites.add(
                                    site.copy(
                                        sourceNode = "${activeWorldCountry.flagEmoji} ${activeWorldCountry.name}",
                                        tags = (listOf(activeWorldCountry.name, activeWorldCountry.ccTld) + site.tags).distinct().take(5)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 5. Direct Publisher RSS Feeds (only for News, Sports, Finance, or explicit publisher queries)
            val feeds = selectPublisherFeedsForQuery(analysis)
            if (feeds.isNotEmpty()) {
                feeds.forEach { (outlet, feedUrl) ->
                    launchSubJob(1050L) {
                        val xml = fetchHtml(feedUrl)
                        if (!xml.isNullOrBlank()) {
                            val (pubWeb, pubNews) = parseDirectPublisherRssItems(xml, outlet, rawQuery, nodeWeight * 1.15)
                            priorityAuthorityWebsites.addAll(pubWeb)
                            collectedNews.addAll(pubNews)
                        }
                    }
                }
            }

            // 6. Shopping / LinkedIn / Social Discovery (strictly intent-aware — never injects HN for Health/Finance!)
            val wantsShopping = analysis.vertical == com.example.data.PivaNlpVertical.SHOPPING_PRODUCTS
            val wantsSocialOrCareer = analysis.vertical == com.example.data.PivaNlpVertical.COMMUNITY_QA ||
                analysis.vertical == com.example.data.PivaNlpVertical.CAREER_BUSINESS ||
                analysis.rawQuery.contains("linkedin", ignoreCase = true)
            if (wantsShopping || wantsSocialOrCareer) {
                launchSubJob(1050L) {
                    val discQuery = if (wantsShopping) {
                        "${analysis.coreSubject} (site:amazon.com OR site:ebay.com OR site:flipkart.com OR site:daraz.com.np OR site:alibaba.com OR site:hamrobazaar.com)"
                    } else {
                        "${analysis.coreSubject} (site:linkedin.com/posts OR site:linkedin.com/pulse OR site:linkedin.com/company OR site:reddit.com OR site:youtube.com OR site:x.com)"
                    }
                    val encDisc = URLEncoder.encode(discQuery, "UTF-8")
                    val body = fetchHtml("https://lite.duckduckgo.com/lite/?q=$encDisc&kl=$regionCode$dfParam")
                        ?: fetchHtml("https://html.duckduckgo.com/html/?q=$encDisc&kl=$regionCode$dfParam")
                    if (!body.isNullOrBlank()) {
                        parseDuckDuckGoHtmlResults(body, rawQuery, nodeWeight * 1.12).forEach { site ->
                            val isLinkedIn = site.domain.contains("linkedin.com", true)
                            val extraTags = when {
                                isLinkedIn -> listOf("LinkedIn", "Trusted Source", "Social")
                                wantsShopping -> listOf("Shopping", "Live Store")
                                else -> listOf("Social")
                            }
                            generalWebsites.add(
                                site.copy(
                                    sourceNode = when {
                                        isLinkedIn -> "LinkedIn Trusted Index"
                                        wantsShopping -> "Live Shopping Crawl"
                                        else -> "Social Connector"
                                    },
                                    tags = (extraTags + site.tags).distinct().take(5),
                                    score = if (isLinkedIn) site.score.copy(totalScore = site.score.totalScore * 1.15) else site.score
                                )
                            )
                        }
                    }
                }
            }

            // 7. Video Discovery
            launchSubJob(1000L) {
                val videoQuery = "${analysis.coreSubject} (site:youtube.com/watch OR site:vimeo.com)"
                val encVid = URLEncoder.encode(videoQuery, "UTF-8")
                val body = fetchHtml("https://lite.duckduckgo.com/lite/?q=$encVid&kl=$regionCode$dfParam")
                if (!body.isNullOrBlank()) {
                    collectedVideoSites.addAll(parseDuckDuckGoHtmlResults(body, rawQuery, nodeWeight))
                }
            }

            expectedJobs = subJobs.size
            if (completedCount.get() >= expectedJobs) quorumReady.complete(Unit)

            // Adaptive Quorum Early-Flush: returns as soon as core authority + open-web results arrive (~320-550ms)
            // plus a brief 140ms grace window for simultaneous fast peers; hard ceiling 1150ms.
            val hitQuorumEarly = withTimeoutOrNull(1150L) {
                quorumReady.await()
                true
            } ?: false
            if (hitQuorumEarly && subJobs.any { it.isActive }) {
                val remainingBudget = (1150L - (System.currentTimeMillis() - start)).coerceIn(0L, 140L)
                if (remainingBudget > 15L) delay(remainingBudget)
            }
            subJobs.forEach { if (it.isActive) it.cancel() }

            val mergedWebsites = (priorityAuthorityWebsites.toList() + generalWebsites.toList())
                .distinctBy { it.url.lowercase().trimEnd('/') }
            val newsList = collectedNews.toList()
                .distinctBy { it.title.lowercase() }

            val videos = (collectedVideoSites.toList() + mergedWebsites)
                .distinctBy { it.url.lowercase().trimEnd('/') }
                .filter { site ->
                    val d = site.domain.lowercase()
                    d.contains("youtube.com") || d.contains("youtu.be") || d.contains("tiktok.com") || d.contains("vimeo.com") || d.contains("dailymotion.com")
                }
                .mapIndexed { idx, site ->
                    val ytId = Regex("""(?:v=|youtu\.be/|shorts/)([A-Za-z0-9_-]{11})""").find(site.url)?.groupValues?.getOrNull(1)
                    val thumb = if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else site.thumbnailUrl.orEmpty()
                    val platformLabel = when {
                        site.domain.contains("youtube", true) || site.domain.contains("youtu.be", true) -> "YouTube"
                        site.domain.contains("tiktok", true) -> "TikTok"
                        site.domain.contains("vimeo", true) -> "Vimeo"
                        else -> "Live Web Video"
                    }
                    VideoSearchResult(
                        id = "live_vid_${site.url.hashCode()}_$idx",
                        title = site.title.substringBefore(" - YouTube").trim().ifBlank { site.title },
                        description = site.snippet,
                        thumbnailUrl = thumb,
                        videoPageUrl = site.url,
                        directStreamUrl = null,
                        creator = site.domain,
                        durationOrFormat = platformLabel,
                        viewsOrDownloads = "Live Discovery",
                        publishedDate = site.publishedHint ?: "Live",
                        sourceNode = "Live $platformLabel Search",
                        score = site.score.totalScore + 5.0
                    )
                }
                .take(18)

            Triple(mergedWebsites, newsList, videos)
        }

        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        LiveInternetSearchEngine.LiveNodeBundle(
            websites = websites,
            newsItems = geoNews,
            videos = discoveredVideos,
            telemetry = NodeTelemetry(
                nodeId = "live_general_web_crawl",
                nodeName = "Piva Live Open-Web & Vertical Crawler (${analysis.vertical.badgeLabel})",
                latencyMs = elapsed,
                resultCount = websites.size + geoNews.size,
                isLiveInternet = true,
                status = if (websites.isNotEmpty() || geoNews.isNotEmpty()) "LIVE" else "STANDBY"
            )
        )
    }

    /**
     * Extracts structured content, metadata, hero image, headings, outbound links, and a
     * query-focused multi-sentence passage directly from raw webpage HTML with zero external DOM libraries.
     */
    fun extractLivePageSnapshot(
        url: String,
        html: String,
        rawQuery: String,
        depth: Int = 0
    ): LiveCrawledPageSnapshot {
        val canonicalRaw = extractCanonicalHref(html)
        val canonical = normalizeUrl(
            resolveAbsoluteUrl(url, canonicalRaw)
                ?.takeIf { it.startsWith("http") }
                ?: url
        )
        val domain = extractDomainHost(canonical)
        val htmlLanguage = Regex("""<html\b[^>]*\blang\s*=\s*["']([a-zA-Z\-]{2,10})["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.lowercase()?.substringBefore("-") ?: "en"

        // Extract structured JSON-LD, video embeds, and RSS/Atom feeds BEFORE stripping script/iframe tags
        val jsonLdEntities = extractJsonLdEntities(html, canonical)
        val videoEmbedUrls = extractVideoEmbedUrls(html, canonical)
        val rssFeedUrls = extractRssAtomFeedUrls(html, canonical)

        val ogTitle = extractMetaContent(html, "property", "og:title")
        val htmlTitle = Regex("""<title\b[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.let { stripTagsAndDecode(it) }.orEmpty()
        val h1Text = Regex("""<h1\b[^>]*>([\s\S]*?)</h1>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.let { stripTagsAndDecode(it) }.orEmpty()
        val bestTitle = listOf(ogTitle, htmlTitle, h1Text)
            .firstOrNull { it.length in 6..160 }
            ?: htmlTitle.ifBlank { h1Text.ifBlank { domain } }

        val metaDesc = listOf(
            extractMetaContent(html, "name", "description"),
            extractMetaContent(html, "property", "og:description"),
            extractMetaContent(html, "name", "twitter:description")
        ).firstOrNull { it.length >= 35 }.orEmpty()

        val metaKeywords = listOf(
            extractMetaContent(html, "name", "keywords"),
            extractMetaContent(html, "property", "article:tag"),
            extractMetaContent(html, "name", "news_keywords")
        ).filter { it.isNotBlank() }.joinToString(", ").take(240)

        val ogImage = listOf(
            resolveAbsoluteUrl(canonical, extractMetaContent(html, "property", "og:image")).orEmpty(),
            resolveAbsoluteUrl(canonical, extractMetaContent(html, "name", "twitter:image")).orEmpty(),
            jsonLdEntities.firstNotNullOfOrNull { it.imageUrl }.orEmpty()
        ).firstOrNull { it.startsWith("http") && !it.contains("spacer") && !it.contains("pixel") }

        val publishedHint = listOf(
            extractMetaContent(html, "property", "article:published_time"),
            extractMetaContent(html, "name", "publish-date"),
            extractMetaContent(html, "name", "date"),
            jsonLdEntities.firstNotNullOfOrNull { it.datePublished }.orEmpty(),
            Regex("""<time\b[^>]*datetime\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1).orEmpty()
        ).firstOrNull { it.length >= 4 }?.take(10)

        // Strip scripts, styles, nav, header, footer, aside, form boilerplate before body extraction
        val bodySource = Regex(
            """<(script|style|noscript|iframe|nav|footer|header|aside|form|svg)\b[^>]*>[\s\S]*?</\1>""",
            RegexOption.IGNORE_CASE
        ).replace(html, " ")

        // Discover clean, tracker-stripped outbound HTTPS links from readable body content (GhostSearch)
        val outboundUrls = mutableListOf<Pair<String, String>>()
        val seenOut = HashSet<String>()
        val anchorRegex = Regex(
            """<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</a>""",
            RegexOption.IGNORE_CASE
        )
        for (m in anchorRegex.findAll(bodySource)) {
            val rawAbs = resolveAbsoluteUrl(canonical, decodeHtmlEntities(m.groupValues[1].trim())) ?: continue
            val absHref = normalizeUrl(rawAbs)
            val anchor = stripTagsAndDecode(m.groupValues[2])
            if (absHref.startsWith("https://") &&
                anchor.length in 4..90 &&
                !absHref.contains("#") &&
                seenOut.add(absHref.lowercase())
            ) {
                outboundUrls.add(anchor to absHref)
                if (outboundUrls.size >= 12) break
            }
        }

        val headings = Regex("""<h[1-3]\b[^>]*>([\s\S]*?)</h[1-3]>""", RegexOption.IGNORE_CASE)
            .findAll(bodySource)
            .map { stripTagsAndDecode(it.groupValues[1]) }
            .filter { it.length in 4..120 }
            .distinct()
            .take(8)
            .toList()

        // Prefer <article> or <main> if present, otherwise use cleaned bodySource
        val articleRoot = Regex("""<(article|main)\b[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
            .find(bodySource)?.groupValues?.getOrNull(2) ?: bodySource

        // Crawl4AI-inspired PruningContentFilter: prune link-dense nav blocks while preserving rich prose,
        // quotes, and substantive factual bullet points from <li> / <dd>.
        fun anchorLinkDensity(rawBlockHtml: String, plainTextLen: Int): Double {
            if (plainTextLen <= 0) return 1.0
            var linkChars = 0
            for (am in anchorRegex.findAll(rawBlockHtml)) {
                linkChars += stripTagsAndDecode(am.groupValues[2]).length
            }
            return (linkChars.toDouble() / plainTextLen.toDouble()).coerceIn(0.0, 1.0)
        }

        val paragraphs = Regex("""<(?:p|blockquote)\b[^>]*>([\s\S]*?)</(?:p|blockquote)>""", RegexOption.IGNORE_CASE)
            .findAll(articleRoot)
            .mapNotNull { m ->
                val rawInner = m.groupValues[1]
                val text = stripTagsAndDecode(rawInner)
                if (text.length < 40 || isBoilerplateOrStubSnippet(text)) return@mapNotNull null
                val linkDensity = anchorLinkDensity(rawInner, text.length)
                // Allow inline citations (e.g. Wikipedia prose) up to 0.72, prune pure link lists
                if (linkDensity > 0.72 && text.length < 180) return@mapNotNull null
                text
            }
            .distinct()
            .take(28)
            .toList()

        val factualListItems = Regex("""<(?:li|dd)\b[^>]*>([\s\S]*?)</(?:li|dd)>""", RegexOption.IGNORE_CASE)
            .findAll(articleRoot)
            .mapNotNull { m ->
                val rawInner = m.groupValues[1]
                val text = stripTagsAndDecode(rawInner)
                if (text.length !in 48..420 || isBoilerplateOrStubSnippet(text)) return@mapNotNull null
                // Strict link-density filter on list items so nav menus & sidebars are pruned cleanly
                val linkDensity = anchorLinkDensity(rawInner, text.length)
                if (linkDensity > 0.45) return@mapNotNull null
                if (text.count { it == ' ' } < 6) return@mapNotNull null
                text
            }
            .distinct()
            .take(12)
            .toList()

        val combinedBlocks = (paragraphs + factualListItems).distinct()
        var fullBodyText = combinedBlocks.joinToString("\n\n")
        val lowerRawHtml = html.lowercase()
        val looksLikeJsShell = fullBodyText.length < 260 && (
            lowerRawHtml.contains("__next_data__") ||
                lowerRawHtml.contains("__nuxt__") ||
                lowerRawHtml.contains("id=\"root\"") ||
                lowerRawHtml.contains("id=\"app\"") ||
                lowerRawHtml.contains("enable javascript") ||
                lowerRawHtml.contains("window.__initial_state__") ||
                lowerRawHtml.contains("window.__preloaded_state__")
            )

        // Firecrawl-inspired JS-Rendered Page Fallback: extract hydrated Next.js/Nuxt/InitialState
        // payloads, JSON-LD articleBody & descriptions, or <noscript> blocks.
        var renderMode = "http"
        if (looksLikeJsShell || fullBodyText.length < 260) {
            val hydratedParts = extractJsHydrationFallbackText(html, jsonLdEntities)
            if (hydratedParts.isNotBlank() && hydratedParts.length > fullBodyText.length) {
                fullBodyText = hydratedParts
                renderMode = "js_fallback"
            } else if (looksLikeJsShell) {
                renderMode = "js_fallback"
            }
        }

        val wordCount = fullBodyText.split(Regex("\\s+")).count { it.isNotBlank() }
        val effectiveParagraphs = if (combinedBlocks.isNotEmpty()) {
            combinedBlocks
        } else {
            fullBodyText.split("\n\n").filter { it.length >= 40 }
        }
        val bestPassage = extractBestQueryFocusedPassage(
            rawQuery = rawQuery,
            paragraphs = effectiveParagraphs,
            metaDescription = metaDesc
        )
        val (tableHeaders, tableRows) = extractFirstStructuredTable(articleRoot)
        val keyValueFacts = extractKeyValueFacts(articleRoot, tableHeaders, tableRows)
        val inlineImages = extractInlineArticleImages(canonical, articleRoot, ogImage)

        val cleanFullText = buildString {
            if (metaDesc.isNotBlank()) {
                append(metaDesc)
                append("\n\n")
            }
            if (fullBodyText.isNotBlank()) {
                append(fullBodyText.take(8600))
            }
            if (keyValueFacts.isNotEmpty() && length < 8200) {
                append("\n\n")
                append(keyValueFacts.joinToString(". ") { "${it.first}: ${it.second}" })
            }
        }.trim()
        val pageChunks = chunkText(cleanFullText.ifBlank { bestPassage }, maxChars = 900, overlap = 120)
        val pageSimHash = computeSimHash64("$bestTitle ${cleanFullText.take(2000)}")
        val pageDocId = sha256Id(canonical)
        val contentSha256 = sha256Id("$bestTitle|$cleanFullText")
        val readingTimeMinutes = ((wordCount / 220.0).let { if (it < 1.0) 1 else kotlin.math.ceil(it).toInt() }).coerceIn(1, 60)
        val authorByline = extractAuthorByline(html, jsonLdEntities)
        val discoveredDocUrls = extractMultiFormatDocumentLinks(canonical, bodySource)
        val imageCaptions = extractFigureAndAltCaptions(canonical, articleRoot)

        val snap = LiveCrawledPageSnapshot(
            url = url,
            canonicalUrl = canonical,
            domain = domain,
            title = bestTitle,
            metaDescription = metaDesc,
            bestQueryPassage = bestPassage,
            headings = headings,
            ogImageUrl = ogImage,
            publishedHint = publishedHint,
            wordCount = wordCount,
            outboundUrls = outboundUrls,
            metaKeywords = metaKeywords,
            fullCleanText = cleanFullText,
            extractedTableHeaders = tableHeaders,
            extractedTableRows = tableRows,
            keyValueFacts = keyValueFacts,
            inlineImageUrls = inlineImages,
            docId = pageDocId,
            simHash64 = pageSimHash,
            chunks = pageChunks,
            jsonLdEntities = jsonLdEntities,
            videoEmbedUrls = videoEmbedUrls,
            rssFeedUrls = rssFeedUrls,
            depth = depth,
            language = htmlLanguage,
            renderMode = renderMode,
            needsJsRender = looksLikeJsShell,
            authorByline = authorByline,
            readingTimeMinutes = readingTimeMinutes,
            contentSha256 = contentSha256,
            discoveredDocumentUrls = discoveredDocUrls,
            imageCaptions = imageCaptions
        )
        putCachedSnapshot(snap)
        return snap
    }

    /**
     * Trafilatura / Mozilla Readability-inspired author byline extractor across meta tags,
     * JSON-LD Person/Author records, and `rel="author"` markup.
     */
    fun extractAuthorByline(html: String, jsonLdEntities: List<CrawledJsonLdEntity>): String? {
        val metaAuthor = listOf(
            extractMetaContent(html, "name", "author"),
            extractMetaContent(html, "property", "article:author"),
            extractMetaContent(html, "name", "byl"),
            extractMetaContent(html, "name", "dc.creator")
        ).firstOrNull { it.length in 3..80 && !it.startsWith("http", ignoreCase = true) }
        if (!metaAuthor.isNullOrBlank()) return metaAuthor.removePrefix("By ").removePrefix("by ").trim()

        val ldPerson = jsonLdEntities.firstOrNull {
            it.type.equals("Person", ignoreCase = true) && it.name.length in 3..70
        }?.name
        if (!ldPerson.isNullOrBlank()) return ldPerson

        val relAuthor = Regex("""<a\b[^>]*rel\s*=\s*["']author["'][^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.let { stripTagsAndDecode(it) }
            ?.takeIf { it.length in 3..70 }
        return relAuthor
    }

    /**
     * Scrapy / Apache Nutch / Tika multi-format document link classifier (PDF, DOCX, XLSX, PPTX, CSV).
     */
    fun classifyDocumentFormat(url: String): String? {
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            path.endsWith(".pdf") -> "PDF"
            path.endsWith(".docx") || path.endsWith(".doc") -> "DOCX"
            path.endsWith(".xlsx") || path.endsWith(".xls") -> "XLSX"
            path.endsWith(".pptx") || path.endsWith(".ppt") -> "PPTX"
            path.endsWith(".csv") -> "CSV"
            path.endsWith(".epub") -> "EPUB"
            else -> null
        }
    }

    private fun extractMultiFormatDocumentLinks(baseUrl: String, html: String): List<Pair<String, String>> {
        val hrefRegex = Regex("""<a\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
        val out = mutableListOf<Pair<String, String>>()
        val seen = HashSet<String>()
        for (m in hrefRegex.findAll(html)) {
            val raw = decodeHtmlEntities(m.groupValues[1].trim())
            val abs = resolveAbsoluteUrl(baseUrl, raw)?.let { normalizeUrl(it) } ?: continue
            val fmt = classifyDocumentFormat(abs) ?: continue
            if (abs.startsWith("https://") && seen.add(abs.lowercase())) {
                out.add(fmt to abs)
                if (out.size >= 8) break
            }
        }
        return out
    }

    /**
     * Scrapy Images Pipeline / Trafilatura caption & alt-text extractor from `<figure>` and `<img>`.
     */
    private fun extractFigureAndAltCaptions(baseUrl: String, articleHtml: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val seen = HashSet<String>()
        val imgTagRegex = Regex("""<img\b[^>]*>""", RegexOption.IGNORE_CASE)
        val srcRegex = Regex("""\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val altRegex = Regex("""\balt\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        for (m in imgTagRegex.findAll(articleHtml)) {
            val tag = m.value
            val alt = altRegex.find(tag)?.groupValues?.getOrNull(1)?.let { decodeHtmlEntities(it).trim() }.orEmpty()
            if (alt.length !in 10..180) continue
            val rawSrc = srcRegex.find(tag)?.groupValues?.getOrNull(1)?.let { decodeHtmlEntities(it).trim() } ?: continue
            val abs = resolveAbsoluteUrl(baseUrl, rawSrc) ?: continue
            if (abs.startsWith("https://") && !abs.endsWith(".svg", true) && seen.add(abs.lowercase())) {
                out.add(abs to alt)
                if (out.size >= 6) break
            }
        }
        return out
    }

    /**
     * Extracts readable article/state text from JS-rendered pages (`__NEXT_DATA__`, `__NUXT__`,
     * `window.__INITIAL_STATE__`, JSON-LD `articleBody`/descriptions, and `<noscript>` fallback
     * blocks) without launching a heavyweight browser.
     */
    internal fun extractJsHydrationFallbackText(
        html: String,
        jsonLdEntities: List<CrawledJsonLdEntity>
    ): String {
        val parts = mutableListOf<String>()
        // 1. Extract rich JSON-LD articleBody / description directly from ld+json script blocks
        val ldProseRegex = Regex(
            """"(?:articleBody|description|abstract|text)"\s*:\s*"((?:[^"\\]|\\.){40,2600})""""
        )
        for (ldMatch in JSONLD_SCRIPT_REGEX.findAll(html)) {
            val rawLd = ldMatch.groupValues[1].take(80_000)
            for (pm in ldProseRegex.findAll(rawLd)) {
                val clean = stripTagsAndDecode(unescapeJsonString(pm.groupValues[1])).trim()
                if (clean.length >= 40 && !clean.startsWith("http") && !isBoilerplateOrStubSnippet(clean)) {
                    parts.add(clean)
                    if (parts.size >= 6) break
                }
            }
        }
        jsonLdEntities.forEach { ld ->
            val piece = listOfNotNull(ld.headline, ld.name)
                .map { it.trim() }
                .filter { it.length >= 20 }
                .joinToString(". ")
            if (piece.isNotBlank()) parts.add(piece)
        }
        // 2. Hydrated SSR JSON payloads (__NEXT_DATA__, __NUXT_DATA__, __INITIAL_STATE__, __PRELOADED_STATE__)
        val hydrationScriptPatterns = listOf(
            Regex("""<script\b[^>]*id\s*=\s*["'](?:__NEXT_DATA__|__NUXT_DATA__)["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE),
            Regex("""window\.(?:__INITIAL_STATE__|__PRELOADED_STATE__|__NUXT__)\s*=\s*([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
        )
        val proseFieldRegex = Regex(
            """"(?:description|summary|excerpt|articleBody|headline|abstract|body|lead|standfirst)"\s*:\s*"((?:[^"\\]|\\.){35,1200})""""
        )
        for (pattern in hydrationScriptPatterns) {
            val match = pattern.find(html) ?: continue
            val rawJson = match.groupValues[1].take(80_000)
            val proseMatches = proseFieldRegex.findAll(rawJson)
                .map { stripTagsAndDecode(unescapeJsonString(it.groupValues[1])).trim() }
                .filter { !it.startsWith("http") && !isBoilerplateOrStubSnippet(it) && it.count { c -> c == ' ' } >= 5 }
                .distinct()
                .take(10)
                .toList()
            parts.addAll(proseMatches)
        }
        // 3. <noscript> progressive enhancement blocks
        val noscriptText = Regex("""<noscript\b[^>]*>([\s\S]*?)</noscript>""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .map { stripTagsAndDecode(it.groupValues[1]) }
            .filter { it.length >= 60 && !it.contains("enable javascript", ignoreCase = true) }
            .take(3)
            .toList()
        parts.addAll(noscriptText)
        return parts.distinct().joinToString("\n\n").take(6500)
    }

    /**
     * Autonomous Bounded-Depth Web Crawler (depth 0..2, HTTP-first with JS-hydration fallback):
     * Enforces robots.txt, canonical URL normalization, SHA-256 doc IDs, 64-bit SimHash near-duplicate
     * detection (Hamming <= 3), and automatically enqueues discovered RSS/Atom feeds + high-value
     * same-domain links for freshness updates.
     */
    suspend fun crawlWebsitesAutomatically(
        seedUrls: List<String>,
        rawQuery: String,
        maxDepth: Int = 1,
        maxRequestsPerCrawl: Int = 10
    ): List<LiveCrawledPageSnapshot> = withContext(Dispatchers.IO) {
        val boundedDepth = maxDepth.coerceIn(0, 2)
        val boundedMax = maxRequestsPerCrawl.coerceIn(1, 18)
        val results = mutableListOf<LiveCrawledPageSnapshot>()
        val seenUrls = HashSet<String>()
        val seenSimHashes = mutableListOf<String>()

        var frontier = seedUrls
            .map { normalizeUrl(it) }
            .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            .distinct()
            .take(boundedMax)
            .map { it to 0 }

        var requestsUsed = 0
        while (frontier.isNotEmpty() && requestsUsed < boundedMax) {
            val remaining = boundedMax - requestsUsed
            val currentBatch = frontier.filter { seenUrls.add(it.first.lowercase()) }.take(remaining.coerceAtMost(6))
            if (currentBatch.isEmpty()) break
            requestsUsed += currentBatch.size

            val crawledBatch = coroutineScope {
                currentBatch.map { (targetUrl, depth) ->
                    async {
                        val cached = getCachedSnapshot(targetUrl.lowercase().trimEnd('/'))
                        if (cached != null) return@async cached.copy(depth = depth)

                        val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(targetUrl)
                        if (!safety.isSafePublicUrl) return@async null

                        withTimeoutOrNull(2200L) {
                            if (!isAllowedByRobots(safety.normalizedUrl)) return@withTimeoutOrNull null
                            val host = extractDomainHost(safety.normalizedUrl)
                            runCatching {
                                com.example.data.PivaPipelineCoreAlgorithms.DomainPolitenessLimiter.awaitPermit(host)
                            }
                            val html = fetchHtml(safety.normalizedUrl) ?: return@withTimeoutOrNull null
                            extractLivePageSnapshot(safety.normalizedUrl, html, rawQuery, depth = depth)
                        }
                    }
                }.awaitAll().filterNotNull()
            }

            val nextFrontier = mutableListOf<Pair<String, Int>>()
            for (snap in crawledBatch) {
                val isNearDup = snap.simHash64.length == 16 &&
                    seenSimHashes.any { simHashHammingDistance(it, snap.simHash64) <= 3 }
                if (isNearDup) continue
                if (snap.simHash64.length == 16) seenSimHashes.add(snap.simHash64)
                results.add(snap)

                // Enqueue RSS/Atom feeds into 24/7 background freshness crawler
                snap.rssFeedUrls.take(2).forEach { feedUrl ->
                    PivaMultiThreadedFrontierCrawler.enqueueUrl(
                        rawUrl = feedUrl,
                        priority = 86,
                        depth = (snap.depth + 1).coerceAtMost(2),
                        discoveredFrom = "${snap.domain} (RSS)"
                    )
                }

                // Follow high-value same-domain links up to boundedDepth
                if (snap.depth < boundedDepth) {
                    val sameDomainLinks = snap.outboundUrls
                        .map { normalizeUrl(it.second) }
                        .filter { candidate ->
                            extractDomainHost(candidate) == snap.domain &&
                                !candidate.lowercase().endsWith(".pdf") &&
                                !seenUrls.contains(candidate.lowercase())
                        }
                        .distinct()
                        .take(3)
                    sameDomainLinks.forEach { link ->
                        nextFrontier.add(link to (snap.depth + 1))
                    }
                }
            }
            frontier = nextFrontier
        }
        results
    }

    /**
     * Pure RSS 2.0 & Atom XML parser converting feed entries into `NewsSearchResult` items.
     */
    fun parseRssOrAtomXml(
        xml: String,
        feedUrl: String,
        queryHint: String = ""
    ): List<NewsSearchResult> {
        val domain = extractDomainHost(feedUrl)
        val items = mutableListOf<NewsSearchResult>()
        val isAtom = xml.contains("<entry", ignoreCase = true) && !xml.contains("<item", ignoreCase = true)
        val blockRegex = if (isAtom) {
            Regex("""<entry\b[^>]*>([\s\S]*?)</entry>""", RegexOption.IGNORE_CASE)
        } else {
            Regex("""<item\b[^>]*>([\s\S]*?)</item>""", RegexOption.IGNORE_CASE)
        }
        val queryTokens = Bm25RankingEngine.tokenize(queryHint, filterStopWords = true).toSet()

        blockRegex.findAll(xml).take(12).forEachIndexed { idx, m ->
            val block = m.groupValues[1]
            val title = extractXmlTagText(block, "title")
            val link = if (isAtom) {
                Regex("""<link\b[^>]*href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(block)?.groupValues?.getOrNull(1)?.let { decodeHtmlEntities(it).trim() }.orEmpty()
            } else {
                extractXmlTagText(block, "link")
            }
            val cleanLink = normalizeUrl(resolveAbsoluteUrl(feedUrl, link).orEmpty())
            if (title.isBlank() || !cleanLink.startsWith("http")) return@forEachIndexed

            val desc = extractXmlTagText(block, "description")
                .ifBlank { extractXmlTagText(block, "summary") }
                .ifBlank { extractXmlTagText(block, "content") }
                .take(260)
            val pubDate = extractXmlTagText(block, "pubDate")
                .ifBlank { extractXmlTagText(block, "updated") }
                .ifBlank { extractXmlTagText(block, "published") }
                .take(24)
                .ifBlank { "Live Feed" }
            val imgUrl = Regex("""<(?:media:content|media:thumbnail|enclosure)\b[^>]*url\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.getOrNull(1)?.takeIf { it.startsWith("http") }

            val hay = "$title $desc".lowercase()
            val relevanceBonus = if (queryTokens.isNotEmpty() && queryTokens.any { hay.contains(it) }) 14.0 else 0.0
            val cleanSummary = sanitizeNewsSummary(
                rawSummary = desc,
                title = title,
                outletName = domain
            )
            items.add(
                NewsSearchResult(
                    id = "rss_${sha256Id(cleanLink)}_$idx",
                    title = title,
                    url = cleanLink,
                    domain = extractDomainHost(cleanLink).ifBlank { domain },
                    summary = cleanSummary,
                    authorOrOutlet = domain,
                    publishedDate = pubDate,
                    engagementLabel = "RSS/Atom Live",
                    sourceNode = "Crawled RSS/Atom Feed",
                    score = 82.0 + relevanceBonus - idx * 0.6,
                    imageUrl = imgUrl,
                    clusteredSourcesCount = 1
                )
            )
        }
        return items
    }

    private fun extractXmlTagText(block: String, tag: String): String {
        val match = Regex("""<$tag\b[^>]*>([\s\S]*?)</$tag>""", RegexOption.IGNORE_CASE).find(block)
            ?: return ""
        val raw = match.groupValues[1]
            .replace("<![CDATA[", "")
            .replace("]]>", "")
        return stripTagsAndDecode(raw)
    }

    /**
     * Fetches discovered RSS/Atom feed URLs in parallel (short timeout) for real-time Related News.
     */
    suspend fun fetchAndParseRssAtomFeeds(
        feedUrls: List<String>,
        queryHint: String,
        maxFeeds: Int = 3
    ): List<NewsSearchResult> = withContext(Dispatchers.IO) {
        val targets = feedUrls.distinct().filter { it.startsWith("https://", ignoreCase = true) }.take(maxFeeds)
        if (targets.isEmpty()) return@withContext emptyList()
        coroutineScope {
            targets.map { feedUrl ->
                async {
                    withTimeoutOrNull(1400L) {
                        val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(feedUrl)
                        if (!safety.isSafePublicUrl) return@withTimeoutOrNull emptyList()
                        val xml = runCatching {
                            val req = Request.Builder()
                                .url(safety.normalizedUrl)
                                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml")
                                .get()
                                .build()
                            crawlerHttpClient.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful) null else resp.body?.string()?.take(180_000)
                            }
                        }.getOrNull() ?: return@withTimeoutOrNull emptyList()
                        parseRssOrAtomXml(xml, safety.normalizedUrl, queryHint)
                    } ?: emptyList()
                }
            }.awaitAll().flatten()
        }
    }

    /**
     * Clusters near-duplicate news stories (wire syndication / repeated headlines) using title token
     * Jaccard similarity (>= 0.56) and 64-bit SimHash proximity (Hamming <= 6), keeping the highest-scored
     * representative and recording `clusteredSourcesCount`.
     */
    fun clusterNearDuplicateNews(items: List<NewsSearchResult>): List<NewsSearchResult> {
        if (items.size <= 1) return items
        val sorted = items
            .distinctBy { normalizeUrl(it.url).lowercase() }
            .sortedByDescending { it.score }

        data class NewsCluster(
            val representative: NewsSearchResult,
            val titleTokens: Set<String>,
            val simHash: String,
            var count: Int = 1,
            var bestImage: String? = representative.imageUrl
        )

        val clusters = mutableListOf<NewsCluster>()
        for (item in sorted) {
            val tokens = Bm25RankingEngine.tokenize(item.title, filterStopWords = true).toSet()
            val hash = computeSimHash64(item.title)
            val matched = clusters.firstOrNull { cluster ->
                val intersection = tokens.intersect(cluster.titleTokens).size
                val union = tokens.union(cluster.titleTokens).size
                val jaccard = if (union > 0) intersection.toDouble() / union.toDouble() else 0.0
                jaccard >= 0.56 || (tokens.size >= 4 && simHashHammingDistance(hash, cluster.simHash) <= 6)
            }
            if (matched != null) {
                matched.count += 1
                if (matched.bestImage.isNullOrBlank() && !item.imageUrl.isNullOrBlank()) {
                    matched.bestImage = item.imageUrl
                }
            } else {
                clusters.add(NewsCluster(item, tokens, hash))
            }
        }

        return clusters.map { cluster ->
            val label = if (cluster.count > 1) {
                "${cluster.representative.engagementLabel} • ${cluster.count} sources"
            } else {
                cluster.representative.engagementLabel
            }
            cluster.representative.copy(
                imageUrl = cluster.bestImage,
                engagementLabel = label,
                clusteredSourcesCount = cluster.count
            )
        }
    }

    /**
     * Extracts the first clean structured HTML <table> (up to 4 columns x 6 rows) from live crawled HTML
     * so Instant Answers can render real live data/comparison tables.
     */
    fun extractFirstStructuredTable(html: String): Pair<List<String>, List<List<String>>> {
        val tableMatch = Regex("""<table\b[^>]*>([\s\S]*?)</table>""", RegexOption.IGNORE_CASE).find(html)
            ?: return emptyList<String>() to emptyList()
        val tableBody = tableMatch.groupValues[1]
        val rowRegex = Regex("""<tr\b[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
        val cellRegex = Regex("""<(th|td)\b[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)

        val parsedRows = mutableListOf<Pair<Boolean, List<String>>>()
        for (rowMatch in rowRegex.findAll(tableBody)) {
            val rowHtml = rowMatch.groupValues[1]
            val cells = cellRegex.findAll(rowHtml)
                .map { it.groupValues[1].lowercase() to stripTagsAndDecode(it.groupValues[2]).take(64) }
                .filter { it.second.isNotBlank() }
                .take(4)
                .toList()
            if (cells.size >= 2) {
                val isHeader = cells.all { it.first == "th" }
                parsedRows.add(isHeader to cells.map { it.second })
            }
            if (parsedRows.size >= 8) break
        }
        if (parsedRows.size < 2) return emptyList<String>() to emptyList()

        val firstIsHeader = parsedRows.first().first || parsedRows.first().second.all { it.length <= 28 }
        val headers = if (firstIsHeader) parsedRows.first().second else (1..parsedRows.first().second.size).map { "Col $it" }
        val dataRows = (if (firstIsHeader) parsedRows.drop(1) else parsedRows)
            .map { (_, cols) ->
                if (cols.size == headers.size) cols
                else if (cols.size > headers.size) cols.take(headers.size)
                else cols + List(headers.size - cols.size) { "—" }
            }
            .take(6)

        return if (dataRows.isNotEmpty()) headers to dataRows else emptyList<String>() to emptyList()
    }

    /**
     * Extracts structured Key -> Value factual pairs from HTML <dl>/<dt>/<dd>, 2-column tables, and <li> items.
     */
    fun extractKeyValueFacts(
        html: String,
        tableHeaders: List<String> = emptyList(),
        tableRows: List<List<String>> = emptyList()
    ): List<Pair<String, String>> {
        val facts = LinkedHashMap<String, String>()
        // 1. Structured 2-to-4 column table rows make crisp key-value facts (infoboxes, spec tables & comparison matrices)
        if (tableHeaders.size in 2..4) {
            tableRows.forEach { row ->
                val k = row.getOrNull(0)?.trim().orEmpty()
                val v = row.drop(1).filter { it.isNotBlank() }.joinToString(" • ").trim()
                if (k.length in 2..36 && v.length in 2..95 && facts.size < 6) {
                    facts.putIfAbsent(k, v)
                }
            }
        }
        // 2. Definition lists <dt>Key</dt><dd>Value</dd>
        val dlRegex = Regex("""<dt\b[^>]*>([\s\S]*?)</dt>\s*<dd\b[^>]*>([\s\S]*?)</dd>""", RegexOption.IGNORE_CASE)
        for (m in dlRegex.findAll(html)) {
            val k = stripTagsAndDecode(m.groupValues[1]).trim()
            val v = stripTagsAndDecode(m.groupValues[2]).trim()
            if (k.length in 2..36 && v.length in 2..95 && facts.size < 6) {
                facts.putIfAbsent(k, v)
            }
        }
        // 3. Structured <li>Label: Value</li>
        val liRegex = Regex("""<li\b[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        for (m in liRegex.findAll(html)) {
            if (facts.size >= 6) break
            val text = stripTagsAndDecode(m.groupValues[1])
            val colonIdx = text.indexOf(':')
            if (colonIdx in 3..32 && colonIdx + 3 < text.length) {
                val k = text.substring(0, colonIdx).trim()
                val v = text.substring(colonIdx + 1).trim().take(95)
                if (k.count { it == ' ' } <= 3 && !k.contains("http", true) && v.length >= 3) {
                    facts.putIfAbsent(k, v)
                }
            }
        }
        return facts.entries.map { it.key to it.value }.take(6)
    }

    private fun extractInlineArticleImages(
        baseUrl: String,
        html: String,
        ogImage: String?
    ): List<String> {
        val imgRegex = Regex("""<img\b[^>]*src\s*=\s*["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
        val urls = LinkedHashSet<String>()
        if (!ogImage.isNullOrBlank()) urls.add(ogImage)
        for (m in imgRegex.findAll(html)) {
            val rawSrc = decodeHtmlEntities(m.groupValues[1].trim())
            val abs = resolveAbsoluteUrl(baseUrl, rawSrc) ?: continue
            val lower = abs.lowercase()
            if (abs.startsWith("https://") &&
                !lower.contains("sprite") &&
                !lower.contains("spacer") &&
                !lower.contains("pixel") &&
                !lower.contains("avatar") &&
                !lower.contains("icon") &&
                !lower.contains("logo") &&
                !lower.endsWith(".svg") &&
                !lower.endsWith(".gif")
            ) {
                urls.add(abs)
                if (urls.size >= 4) break
            }
        }
        return urls.toList()
    }

    private fun extractMetaContent(html: String, attrName: String, attrValue: String): String {
        val escaped = Regex.escape(attrValue)
        val patternA = Regex(
            """<meta\b[^>]*$attrName\s*=\s*["']$escaped["'][^>]*content\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val patternB = Regex(
            """<meta\b[^>]*content\s*=\s*["']([^"']+)["'][^>]*$attrName\s*=\s*["']$escaped["']""",
            RegexOption.IGNORE_CASE
        )
        val raw = patternA.find(html)?.groupValues?.getOrNull(1)
            ?: patternB.find(html)?.groupValues?.getOrNull(1)
            ?: return ""
        return decodeHtmlEntities(raw).replace(Regex("\\s+"), " ").trim()
    }

    private fun extractCanonicalHref(html: String): String {
        val patternA = Regex(
            """<link\b[^>]*rel\s*=\s*["']canonical["'][^>]*href\s*=\s*["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val patternB = Regex(
            """<link\b[^>]*href\s*=\s*["']([^"']+)["'][^>]*rel\s*=\s*["']canonical["']""",
            RegexOption.IGNORE_CASE
        )
        return decodeHtmlEntities(
            patternA.find(html)?.groupValues?.getOrNull(1)
                ?: patternB.find(html)?.groupValues?.getOrNull(1)
                ?: ""
        ).trim()
    }

    private fun resolveAbsoluteUrl(baseUrl: String, candidate: String): String? {
        val trimmed = candidate.trim()
        if (trimmed.isBlank()) return null
        return try {
            when {
                trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
                trimmed.startsWith("//") -> "https:$trimmed"
                else -> URI(baseUrl).resolve(trimmed).toString()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun stripTagsAndDecode(rawHtml: String): String {
        val noTags = rawHtml.replace(Regex("<[^>]+>"), " ")
        return decodeHtmlEntities(noTags).replace(Regex("\\s+"), " ").trim()
    }

    private fun decodeHtmlEntities(text: String): String {
        if (!text.contains('&')) return text
        val named = text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&rdquo;", "”")
            .replace("&ldquo;", "“")
        return Regex("&#(x?[0-9a-fA-F]+);").replace(named) { m ->
            val code = m.groupValues[1]
            val num = if (code.startsWith("x", ignoreCase = true)) {
                code.drop(1).toIntOrNull(16)
            } else {
                code.toIntOrNull(10)
            }
            if (num != null && num in 32..0xFFFF) num.toChar().toString() else " "
        }
    }

    /**
     * Query-Focused Passage Extraction (KWIC): picks the 1-2 highest-relevance sentences/paragraphs
     * from a live-crawled webpage that directly cover the user's query terms and exact phrase.
     */
    fun extractBestQueryFocusedPassage(
        rawQuery: String,
        paragraphs: List<String>,
        metaDescription: String
    ): String {
        val coreSubject = Bm25RankingEngine.extractCoreSubject(rawQuery).lowercase()
        val queryTokens = Bm25RankingEngine.tokenize(coreSubject, filterStopWords = true)
            .distinct()
            .ifEmpty { Bm25RankingEngine.tokenize(rawQuery, filterStopWords = false).distinct() }
        val queryStems = queryTokens.map { Bm25RankingEngine.stemWord(it) }.toSet()

        val candidates = buildList {
            if (metaDescription.length >= 45 && !isBoilerplateOrStubSnippet(metaDescription)) {
                add(metaDescription)
            }
            addAll(paragraphs)
        }
        if (candidates.isEmpty()) return metaDescription

        val scoredCandidates = candidates.mapIndexed { idx, para ->
            val lower = para.lowercase()
            val paraTokens = Bm25RankingEngine.tokenize(lower, filterStopWords = true)
            val paraStems = paraTokens.map { Bm25RankingEngine.stemWord(it) }.toSet()

            val matchedCount = queryStems.count { it in paraStems }
            val coverage = if (queryStems.isNotEmpty()) matchedCount.toDouble() / queryStems.size.toDouble() else 0.0
            val phraseBonus = if (coreSubject.length >= 3 && lower.contains(coreSubject)) 2.5 else 0.0
            val leadBonus = if (idx <= 2) 0.45 else 0.0
            val lengthBonus = when {
                para.length in 100..360 -> 0.65
                para.length in 60..520 -> 0.35
                else -> 0.0
            }
            val score = (coverage * 4.5) + phraseBonus + leadBonus + lengthBonus
            para.replace(Regex("\\s+"), " ").trim() to score
        }.sortedByDescending { it.second }

        val firstBest = scoredCandidates.first().first
        val secondBest = scoredCandidates
            .drop(1)
            .firstOrNull { (txt, sc) ->
                sc >= 1.5 && txt.length >= 55 && !firstBest.contains(txt.take(36), ignoreCase = true)
            }?.first

        val combined = if (firstBest.length < 240 && !secondBest.isNullOrBlank()) {
            "$firstBest $secondBest"
        } else {
            firstBest
        }

        return if (combined.length > 460) {
            val cut = combined.take(456)
            val lastPeriod = cut.lastIndexOf(". ")
            if (lastPeriod >= 180) cut.substring(0, lastPeriod + 1) else "$cut…"
        } else {
            combined
        }
    }

    /**
     * Concurrently live-crawls the top candidate websites (up to [maxPagesToCrawl]) during a search
     * with 5-minute TTL snapshot caching so repeat queries return instantly and stub snippets are
     * upgraded with deeper multi-sentence passages, tables, key facts, and inline images.
     */
    /**
     * Crawls a single public webpage live within [timeoutMs], extracts its full clean post body,
     * `<title>`, `<meta name="description">`, headings, and query-focused passage, caches it in
     * both `livePageSnapshotCache` and `PivaContinuousCrawlerEngine` for full-page ranking and summarization.
     */
    suspend fun crawlSingleUrlForLiveSnapshot(
        rawUrl: String,
        rawQuery: String,
        timeoutMs: Long = 1450L
    ): LiveCrawledPageSnapshot? = withContext(Dispatchers.IO) {
        val cached = getCachedSnapshot(rawUrl)
        if (cached != null) return@withContext cached
        val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(rawUrl)
        if (!safety.isSafePublicUrl) return@withContext null
        val snap = withTimeoutOrNull(timeoutMs) {
            val html = fetchHtml(safety.normalizedUrl) ?: return@withTimeoutOrNull null
            extractLivePageSnapshot(safety.normalizedUrl, html, rawQuery)
        } ?: return@withContext null
        putCachedHeadMetadata(
            PageHeadMetadata(
                url = snap.url,
                canonicalUrl = snap.canonicalUrl,
                domain = snap.domain,
                title = snap.title,
                metaDescription = snap.metaDescription,
                ogImageUrl = snap.ogImageUrl,
                metaKeywords = snap.metaKeywords,
                publishedHint = snap.publishedHint
            )
        )
        runCatching {
            PivaContinuousCrawlerEngine.indexCrawledPageTokens(
                com.example.data.local.CrawledPageEntity(
                    url = snap.url,
                    canonicalUrl = snap.canonicalUrl,
                    domainHost = snap.domain,
                    title = snap.title,
                    metaDescription = snap.metaDescription,
                    bodyText = snap.fullCleanText.take(6000),
                    headingsH1H3 = snap.headings.take(10).joinToString(" | "),
                    crawledAt = System.currentTimeMillis()
                )
            )
        }
        snap
    }

    suspend fun crawlAndEnrichTopWebsites(
        rawQuery: String,
        candidates: List<WebsiteSearchResult>,
        maxPagesToCrawl: Int = 18
    ): Pair<List<WebsiteSearchResult>, List<LiveCrawledPageSnapshot>> = withContext(Dispatchers.IO) {
        if (candidates.isEmpty()) return@withContext Pair(candidates, emptyList())

        // Prioritize top-ranked authoritative pages (for deep multi-doc summarization) + stub snippets
        val targetsToCrawl = candidates
            .take(28)
            .filter { site ->
                site.url.startsWith("https://", ignoreCase = true) &&
                    !site.url.endsWith(".pdf", ignoreCase = true) &&
                    !site.domain.contains("youtube.com", ignoreCase = true)
            }
            .mapIndexed { idx, site ->
                val topRankBonus = if (idx < 8) (8 - idx) * 35.0 else 0.0
                val stubBonus = if (isBoilerplateOrStubSnippet(site.snippet)) 180.0 else 0.0
                val encyclopedicBonus = if (site.domain.contains("wikipedia.org") ||
                    site.domain.contains("britannica.com") ||
                    site.domain.endsWith(".gov") ||
                    site.domain.endsWith(".edu")
                ) 95.0 else 0.0
                site to (site.score.totalScore + topRankBonus + stubBonus + encyclopedicBonus)
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { normalizeUrl(it.url).lowercase() }
            .take(maxPagesToCrawl)

        if (targetsToCrawl.isEmpty()) return@withContext Pair(candidates, emptyList())

        val snapshotByUrl = coroutineScope {
            targetsToCrawl.map { site ->
                async {
                    val cacheKey = site.url.lowercase().trimEnd('/')
                    val cached = getCachedSnapshot(site.url)
                    if (cached != null) {
                        return@async cacheKey to cached
                    }
                    val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(site.url)
                    if (!safety.isSafePublicUrl) {
                        return@async cacheKey to null
                    }
                    val snap = withTimeoutOrNull(2600L) {
                        if (!isAllowedByRobots(safety.normalizedUrl)) return@withTimeoutOrNull null
                        runCatching {
                            com.example.data.PivaPipelineCoreAlgorithms.DomainPolitenessLimiter.awaitPermit(site.domain)
                        }
                        val html = fetchHtml(safety.normalizedUrl) ?: return@withTimeoutOrNull null
                        extractLivePageSnapshot(safety.normalizedUrl, html, rawQuery)
                    }
                    cacheKey to snap
                }
            }.awaitAll().mapNotNull { (k, v) -> if (v != null) k to v else null }.toMap()
        }

        if (snapshotByUrl.isEmpty()) return@withContext Pair(candidates, emptyList())

        // Deduplicate near-identical crawled pages using 64-bit SimHash (Hamming distance <= 3)
        val uniqueSnapshots = mutableListOf<LiveCrawledPageSnapshot>()
        val seenSimHashes = mutableListOf<String>()
        for (snap in snapshotByUrl.values) {
            val hash = snap.simHash64
            val isNearDup = hash.length == 16 && seenSimHashes.any { simHashHammingDistance(it, hash) <= 3 }
            if (!isNearDup) {
                if (hash.length == 16) seenSimHashes.add(hash)
                uniqueSnapshots.add(snap)
            }
        }

        // Enqueue discovered RSS/Atom feeds & outbound post links into BOTH the frontier crawler
        // and the 24/7 whole-site post/media crawler so future searches grow deeper automatically,
        // and mirror every crawled page's full body text into the 24/7 indexed posts store.
        uniqueSnapshots.forEach { snap ->
            runCatching {
                PivaContinuousCrawlerEngine.indexCrawledPageTokens(
                    com.example.data.local.CrawledPageEntity(
                        url = snap.url,
                        canonicalUrl = snap.canonicalUrl,
                        domainHost = snap.domain,
                        title = snap.title,
                        metaDescription = snap.metaDescription,
                        bodyText = snap.fullCleanText.take(6000),
                        headingsH1H3 = snap.headings.take(10).joinToString(" | "),
                        crawledAt = System.currentTimeMillis()
                    )
                )
            }
            snap.rssFeedUrls.take(2).forEach { feedUrl ->
                PivaMultiThreadedFrontierCrawler.enqueueUrl(
                    rawUrl = feedUrl,
                    priority = 84,
                    depth = 1,
                    discoveredFrom = "${snap.domain} (RSS)"
                )
            }
            snap.outboundUrls.take(4).forEach { (_, outUrl) ->
                PivaMultiThreadedFrontierCrawler.enqueueUrl(
                    rawUrl = outUrl,
                    priority = 72,
                    depth = 1,
                    discoveredFrom = snap.domain
                )
                if (PivaContinuousCrawlerEngine.isIndexablePostUrl(outUrl)) {
                    PivaContinuousCrawlerEngine.submitUrlToCrawl(outUrl, priorityScore = 82.0)
                }
            }
        }

        val enrichedCandidates = candidates.map { site ->
            val key = site.url.lowercase().trimEnd('/')
            val snap = snapshotByUrl[key] ?: return@map site

            putCachedHeadMetadata(
                PageHeadMetadata(
                    url = snap.url,
                    canonicalUrl = snap.canonicalUrl,
                    domain = snap.domain,
                    title = snap.title,
                    metaDescription = snap.metaDescription,
                    ogImageUrl = snap.ogImageUrl,
                    metaKeywords = snap.metaKeywords,
                    publishedHint = snap.publishedHint
                )
            )

            val upgradedTitle = selectBestDisplayTitle(site.title, snap.title, rawQuery)
            val upgradedSnippet = selectBestDisplayDescription(
                existingSnippet = site.snippet,
                metaDescription = snap.metaDescription,
                queryFocusedPassage = snap.bestQueryPassage
            )
            val metaKeywordTags = snap.metaKeywords
                .split(",", ";")
                .map { it.trim() }
                .filter { it.length in 3..26 }
                .take(3)
            val verifiedMarkers = buildList {
                add("Live Crawled")
                if (snap.metaDescription.length >= 42 || !isBotWallOrGenericTitle(snap.title)) {
                    add("Meta Verified")
                }
            }
            val updatedTags = (verifiedMarkers + site.tags + metaKeywordTags).distinct().take(6)
            val outboundAnchors = snap.outboundUrls.take(3).map { (anchorText, targetUrl) ->
                HyperlinkAnchor(
                    anchorText = anchorText,
                    targetUrl = targetUrl,
                    targetDomain = extractDomainHost(targetUrl)
                )
            }

            site.copy(
                title = upgradedTitle,
                snippet = upgradedSnippet,
                thumbnailUrl = site.thumbnailUrl ?: snap.ogImageUrl,
                publishedHint = site.publishedHint ?: snap.publishedHint,
                tags = updatedTags,
                outboundHyperlinks = outboundAnchors
            )
        }

        Pair(enrichedCandidates, uniqueSnapshots)
    }

    /**
     * Synthesizes a rich, factual KnowledgeOverview directly from freshly crawled live websites
     * using NLP intent & entity-relevance scoring so broad entity queries (e.g., "Nepal")
     * always display authentic encyclopedic/general overviews rather than narrow niche crawls
     * (e.g., stock exchanges or boilerplate stubs).
     */
    fun enrichOrSynthesizeKnowledgeOverview(
        coreSubject: String,
        existingOverview: KnowledgeOverview?,
        rankedWebsites: List<WebsiteSearchResult>,
        crawledSnapshots: List<LiveCrawledPageSnapshot>
    ): KnowledgeOverview? {
        val crawledFacts = crawledSnapshots
            .flatMap { snap -> snap.headings.take(2) }
            .filter {
                it.length in 8..95 &&
                    !it.equals(coreSubject, ignoreCase = true) &&
                    !isBoilerplateOrStubSnippet("$it — factual section heading context") &&
                    !it.contains("portal update", ignoreCase = true) &&
                    !it.contains("notice", ignoreCase = true)
            }
            .distinct()
            .take(5)

        if (existingOverview != null &&
            !isBoilerplateOrStubSnippet(existingOverview.encyclopedicSummary) &&
            !com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(existingOverview.encyclopedicSummary)
        ) {
            val cleanExistingFacts = existingOverview.keyFacts.filterNot {
                it.contains("portal update", ignoreCase = true) ||
                    it.contains("Top #", ignoreCase = true)
            }
            val mergedFacts = (cleanExistingFacts + crawledFacts).distinct().take(6)
            val heroThumb = existingOverview.heroThumbnailUrl
                ?: crawledSnapshots.firstOrNull { !it.ogImageUrl.isNullOrBlank() }?.ogImageUrl
                ?: rankedWebsites.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            return existingOverview.copy(
                keyFacts = mergedFacts,
                heroThumbnailUrl = heroThumb
            )
        }

        val queryLower = coreSubject.trim().lowercase()
        val queryTokens = queryLower.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
        val isFinanceQuery = queryLower.contains("stock") ||
            queryLower.contains("nepse") ||
            queryLower.contains("share") ||
            queryLower.contains("market") ||
            queryLower.contains("bank") ||
            queryLower.contains("finance") ||
            queryLower.contains("exchange") ||
            queryLower.contains("price") ||
            queryLower.contains("crypto")

        val realArticleCandidates = rankedWebsites.filter { site ->
            !isBoilerplateOrStubSnippet(site.snippet) &&
                !com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(site.snippet) &&
                !site.title.contains("portal update", ignoreCase = true) &&
                !site.id.startsWith("master_dir_") &&
                !site.id.startsWith("cat_auth_") &&
                !site.sourceNode.contains("Master Directory", ignoreCase = true) &&
                !site.sourceNode.contains("Category Authority", ignoreCase = true)
        }

        fun nlpSummaryRelevanceScore(site: WebsiteSearchResult): Double {
            val domainLower = site.domain.lowercase()
            val titleLower = site.title.lowercase()
            val snippetLower = site.snippet.lowercase()
            var score = site.score.totalScore

            // Strongly prefer authentic encyclopedic, official, & matched open-source reference authorities
            if (domainLower.contains("wikipedia.org")) {
                score += 90.0
            } else if (domainLower.contains("britannica.com")) {
                score += 82.0
            } else if (domainLower == "github.com" && (titleLower.contains(queryLower) || site.url.lowercase().contains(queryLower.replace(" ", "")))) {
                score += 74.0
            } else if (domainLower.contains("cia.gov") ||
                domainLower.contains("worldhistory.org") ||
                domainLower.contains("nationalgeographic.com") ||
                domainLower.contains("who.int") ||
                domainLower.contains("un.org")
            ) {
                score += 62.0
            } else if (site.tags.any { it.equals("Official Website", ignoreCase = true) }) {
                score += 55.0
            }

            // Exact or leading entity title match (e.g. "Nepal - Wikipedia" or "DeepSeek | Official")
            val primaryTitleSegment = titleLower.substringBefore(" — ").substringBefore(" - ").substringBefore(" | ").trim()
            if (primaryTitleSegment == queryLower) {
                score += 50.0
            } else if (queryTokens.isNotEmpty() && queryTokens.all { primaryTitleSegment.contains(it) }) {
                score += 24.0
            }

            // Penalize narrow financial/stock/broker pages when the user did NOT ask a finance query
            if (!isFinanceQuery && (
                domainLower.contains("stock") ||
                domainLower.contains("nepse") ||
                domainLower.contains("sharesansar") ||
                domainLower.contains("merolagani") ||
                titleLower.contains("stock exchange") ||
                titleLower.contains("share market") ||
                snippetLower.contains("stock exchange")
            )) {
                score -= 95.0
            }

            // Reward rich multi-sentence natural prose in snippet
            if (site.snippet.length >= 110 && site.snippet.contains(". ")) {
                score += 16.0
            }
            return score
        }

        val scoredCandidates = realArticleCandidates.sortedByDescending { nlpSummaryRelevanceScore(it) }
        val bestSite = scoredCandidates.firstOrNull()
            ?: rankedWebsites.firstOrNull { !isBoilerplateOrStubSnippet(it.snippet) }
            ?: rankedWebsites.firstOrNull {
                it.snippet.trim().length >= 28 &&
                    !com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(it.snippet)
            }
            ?: return null

        // Pull both freshly crawled snapshots AND cached crawled snapshots for top candidates
        val allRelevantSnapshots = (
            crawledSnapshots +
                scoredCandidates.take(4).mapNotNull { getCachedSnapshot(it.url) }
            ).distinctBy { it.canonicalUrl }

        // Use Fit-Markdown BM25 pruner across top authoritative snippets, meta descriptions & crawled chunks
        val candidateBlocks = buildList {
            scoredCandidates.take(5).forEach { site ->
                if (site.snippet.isNotBlank()) add(site.snippet)
                getCachedHeadMetadata(site.url)?.metaDescription?.takeIf { it.length >= 36 }?.let { add(it) }
            }
            allRelevantSnapshots
                .filterNot { it.domain.endsWith(".gov") || it.domain.contains(".gov.") }
                .take(4)
                .forEach { snap ->
                    if (snap.bestQueryPassage.length >= 40) add(snap.bestQueryPassage)
                    if (snap.metaDescription.length >= 40) add(snap.metaDescription)
                    snap.chunks.take(2).forEach { add(it) }
                }
        }
        val fitSentences = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.pruneToFitSentences(
            query = coreSubject,
            blocks = candidateBlocks,
            maxSentences = 3
        )
        val combinedSummary = if (fitSentences.isNotEmpty()) {
            fitSentences.joinToString(" ")
        } else {
            val secondary = scoredCandidates.getOrNull(1)?.snippet?.takeIf {
                it.length >= 40 && !com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(it)
            }
            if (secondary != null && !bestSite.snippet.contains(secondary.take(28), ignoreCase = true)) {
                "${bestSite.snippet.trim().trimEnd('.')}. ${secondary.trim()}"
            } else {
                bestSite.snippet
            }
        }

        val keyFacts = (crawledFacts + scoredCandidates.take(5).map {
            "${it.domain}: ${it.title.substringBefore(" — ").substringBefore(" - ").take(65)}"
        }).distinct().take(6)

        return KnowledgeOverview(
            term = coreSubject.replaceFirstChar { it.uppercase() },
            phonetic = null,
            partOfSpeech = "Summary • ${bestSite.domain}",
            primaryDefinition = bestSite.snippet.substringBefore(". ").plus("."),
            encyclopedicSummary = combinedSummary,
            primarySourceUrl = bestSite.url,
            heroThumbnailUrl = bestSite.thumbnailUrl ?: crawledSnapshots.firstOrNull { !it.ogImageUrl.isNullOrBlank() }?.ogImageUrl,
            keyFacts = keyFacts,
            relatedQueries = listOf(
                "$coreSubject overview",
                "$coreSubject latest news",
                "$coreSubject history & facts",
                "$coreSubject guide",
                "$coreSubject official website"
            )
        )
    }

    private fun fetchHtml(url: String): String? {
        val safety = com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(url)
        if (!safety.isSafePublicUrl) return null

        val normCacheKey = normalizeUrl(safety.normalizedUrl).lowercase()
        val now = System.currentTimeMillis()
        val cachedHttp = conditionalHttpCache[normCacheKey]?.takeIf {
            now - it.fetchedAtMs <= CONDITIONAL_HTTP_TTL_MS
        }

        for (attempt in 0..1) {
            try {
                val reqBuilder = Request.Builder().url(safety.normalizedUrl).get()
                if (cachedHttp != null) {
                    cachedHttp.etag?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("If-None-Match", it) }
                    cachedHttp.lastModified?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("If-Modified-Since", it) }
                }
                crawlerHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    // Revalidate final redirected URL against SSRF private/loopback targets
                    val finalUrl = resp.request.url.toString()
                    if (!com.example.data.PivaPipelineCoreAlgorithms.validateSafePublicUrl(finalUrl).isSafePublicUrl) {
                        return null
                    }
                    // StormCrawler conditional HTTP 304 Not Modified fast-path reuse
                    if (resp.code == 304 && cachedHttp != null) {
                        conditionalHttpCache[normCacheKey] = cachedHttp.copy(fetchedAtMs = System.currentTimeMillis())
                        return cachedHttp.html
                    }
                    if ((resp.code == 429 || resp.code == 503) && attempt == 0) {
                        val retryAfter = resp.header("Retry-After")?.toLongOrNull()
                        val backoff = com.example.data.PivaPipelineCoreAlgorithms.calculateRetryDelayMs(
                            attempt = attempt,
                            baseMs = 250L,
                            maximumMs = 900L,
                            retryAfterSeconds = retryAfter?.coerceAtMost(1L)
                        )
                        Thread.sleep(backoff.coerceAtMost(900L))
                        return@use
                    }
                    if (!resp.isSuccessful) return null
                    val contentType = resp.header("Content-Type").orEmpty().lowercase()
                    if (contentType.isNotBlank() &&
                        !contentType.contains("text/html") &&
                        !contentType.contains("application/xhtml") &&
                        !contentType.contains("text/plain")
                    ) {
                        return null
                    }
                    // Cap download to 380 KB for fast mobile crawling
                    val html = resp.body?.source()?.let { source ->
                        source.request(380_000L)
                        source.buffer.clone().readUtf8().take(380_000)
                    } ?: return null

                    val etag = resp.header("ETag")
                    val lastMod = resp.header("Last-Modified")
                    if (!etag.isNullOrBlank() || !lastMod.isNullOrBlank()) {
                        if (conditionalHttpCache.size > 160) conditionalHttpCache.clear()
                        conditionalHttpCache[normCacheKey] = ConditionalHttpCacheEntry(
                            fetchedAtMs = System.currentTimeMillis(),
                            etag = etag,
                            lastModified = lastMod,
                            html = html
                        )
                    }
                    return html
                }
            } catch (_: Exception) {
                if (attempt == 1) return cachedHttp?.html
            }
        }
        return cachedHttp?.html
    }

    private fun extractDomainHost(url: String): String {
        return try {
            (URI(url).host ?: "").lowercase().removePrefix("www.").removePrefix("m.")
        } catch (_: Exception) {
            url.substringAfter("://").substringBefore("/").lowercase().removePrefix("www.").removePrefix("m.")
        }
    }

    /**
     * Resolves the authentic original live post/page/video title for media results.
     * Strips synthetic app-invented suffixes ("Wikipedia Visual", "Visual Reference",
     * "Official Brand Logo", "Editorial Photo", "Wealth Harvester", etc.) and avoids
     * raw camera filenames or URLs in favor of the actual source article/post headline.
     */
    fun resolveAuthenticMediaTitle(
        rawTitle: String,
        sourcePostTitle: String = "",
        sourcePageUrl: String = "",
        domain: String = ""
    ): String {
        val syntheticSuffixRegex = Regex(
            """\s*[—–|-]\s*(?:Wikipedia Visual|Visual Reference|Official Brand Logo|Official HD Video Broadcast.*|Global Reference & Historical Overview|International Field Report.*|Editorial Photo|Live Post Media|Verified Article Illustration|Site Photo|News Photo|Wealth Harvester.*|Mountain Peak & Cloud Horizon).*$""",
            RegexOption.IGNORE_CASE
        )
        val rawFileRegex = Regex(
            """^(?:IMG|DSC|DCIM|PXL|Screenshot|image|photo|pic|thumb|banner|cover|media|file)[_\-\s]*[0-9a-fA-F_-]*(?:\.(?:jpg|jpeg|png|webp|gif|svg|mp4))?$""",
            RegexOption.IGNORE_CASE
        )

        fun cleanCandidate(input: String): String {
            var s = decodeHtmlEntities(input)
                .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), " ")
                .replace(syntheticSuffixRegex, "")
                .replace(Regex("""\b(?:File|Image):\s*""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\.(?:jpe?g|png|webp|gif|svg|mp4|webm)$""", RegexOption.IGNORE_CASE), "")
                .replace('_', ' ')
                .replace(Regex("""\s+"""), " ")
                .trim(' ', '-', '—', '–', '|', ':', '•', '"', '\'')
            if (s.contains("wealth harvester", ignoreCase = true) ||
                s.contains("web harvester", ignoreCase = true) ||
                s.contains("harvester image", ignoreCase = true)
            ) {
                s = ""
            }
            return s
        }

        val cleanedRaw = cleanCandidate(rawTitle)
        val cleanedPost = cleanCandidate(sourcePostTitle)

        val rawLooksSyntheticOrFilename = cleanedRaw.length < 3 ||
            rawFileRegex.matches(cleanedRaw) ||
            cleanedRaw.equals("image", true) ||
            cleanedRaw.equals("photo", true) ||
            cleanedRaw.equals("video", true) ||
            cleanedRaw.equals("thumbnail", true) ||
            cleanedRaw.equals("picture", true) ||
            cleanedRaw.equals("untitled", true)

        if (cleanedPost.length >= 4 && (rawLooksSyntheticOrFilename || cleanedPost.length > cleanedRaw.length + 14)) {
            return cleanedPost.take(140)
        }
        if (!rawLooksSyntheticOrFilename) {
            return cleanedRaw.take(140)
        }
        if (cleanedPost.length >= 3) {
            return cleanedPost.take(140)
        }

        // Fallback: derive readable slug from the actual live post URL path (never invent fake titles)
        val slugFromUrl = runCatching {
            val path = URI(sourcePageUrl).path.orEmpty().trim('/')
            val lastSeg = path.substringAfterLast('/').substringBeforeLast('.')
            val decoded = java.net.URLDecoder.decode(lastSeg, "UTF-8")
                .replace(Regex("[-_]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (decoded.length >= 4 && !decoded.all { it.isDigit() }) {
                decoded.replaceFirstChar { it.uppercase() }
            } else {
                ""
            }
        }.getOrDefault("")

        if (slugFromUrl.isNotBlank()) return slugFromUrl.take(120)
        return domain.removePrefix("www.").ifBlank { "Live Post" }
    }

    /**
     * Cleans synthetic attribution labels like "Verified Article Illustration • domain"
     * or "Live Post Media • domain" into the authentic source domain or publisher name.
     */
    fun cleanMediaAttribution(rawAttribution: String, domain: String): String {
        val cleaned = rawAttribution
            .replace(Regex("""^(?:Verified Article Illustration|Live Post Media|Editorial Photo|Site Photo|News Photo|Related News Media|Crawled Media|Indexed Post|Linked Video|Embedded Video|Wikidata Brand Logo \(P154\)|Wikidata Entity Media \(P18\))\s*[•|-]?\s*""", RegexOption.IGNORE_CASE), "")
            .trim(' ', '•', '-', '|')
        return cleaned.ifBlank { domain.removePrefix("www.").ifBlank { "Web" } }
    }

    /**
     * Detects synthetic placeholder images/videos that should never appear in media results.
     */
    fun isSyntheticPlaceholderMedia(id: String, title: String, mediaUrl: String): Boolean {
        val idLower = id.lowercase()
        val titleLower = title.lowercase()
        val urlLower = mediaUrl.lowercase()
        return idLower.startsWith("vertical_img_") ||
            idLower.startsWith("vertical_vid_") ||
            urlLower.contains("/example.jpg") ||
            urlLower.contains("gtv-videos-bucket/sample/") ||
            titleLower.contains("wealth harvester") ||
            titleLower.contains("harvester image") ||
            titleLower.contains("mountain peak & cloud horizon")
    }
}

