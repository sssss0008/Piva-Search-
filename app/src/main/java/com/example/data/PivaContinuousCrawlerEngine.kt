package com.example.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.CrawlQueueEntity
import com.example.data.local.CrawledPageEntity
import com.example.data.local.DomainEntity
import com.example.data.local.DomainPreferenceEntity
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.LinkGraphEntity
import com.example.data.local.PivaEcosystemDao
import com.example.data.local.SearchIndexDatabase
import com.example.data.remote.PivaHybridLinkRanker
import com.example.data.remote.SimHash64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlin.math.exp
import kotlin.math.ln

data class ExtractedPagePayload(
    val requestedUrl: String,
    val canonicalUrl: String,
    val domainHost: String,
    val title: String,
    val metaDescription: String,
    val bodyText: String,
    val headingsH1H3: List<String>,
    val publishedAtMs: Long,
    val modifiedAtMs: Long,
    val language: String,
    val schemaEntities: List<String>,
    val outboundLinks: List<Pair<String, String>>, // Pair(targetUrl, anchorText)
    val contentHashSha256: String,
    val simHash64: Long,
    val adSpamDensity: Double,
    val loadTimeMs: Long
)

data class CrawlerRobotsPolicy(
    val domainHost: String,
    val crawlDelayMs: Long = 1000L,
    val disallowPrefixes: List<String> = emptyList(),
    val allowPrefixes: List<String> = emptyList(),
    val sitemapUrls: List<String> = emptyList()
) {
    fun isPathAllowed(rawPath: String): Boolean {
        val path = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
        val bestAllow = allowPrefixes.filter { path.startsWith(it) }.maxByOrNull { it.length }?.length ?: -1
        val bestDisallow = disallowPrefixes.filter { path.startsWith(it) }.maxByOrNull { it.length }?.length ?: -1
        if (bestDisallow < 0) return true
        return bestAllow >= bestDisallow
    }
}

data class HybridRankedPage(
    val page: CrawledPageEntity,
    val compositeScore: Double,
    val bm25Normalized: Double,
    val semanticNormalized: Double,
    val authorityNormalized: Double,
    val freshnessNormalized: Double,
    val qualityNormalized: Double,
    val localDomainDelta: Double
)

data class ContinuousCrawlerTelemetry(
    val isRunning: Boolean = false,
    val pagesCrawledTotal: Int = 0,
    val pagesPerHour: Int = 0,
    val queueDepth: Int = 0,
    val activeDomainsCount: Int = 0,
    val indexSize: Int = 0,
    val duplicatePagesSkipped: Int = 0,
    val failedRequestsCount: Int = 0,
    val errorRatePercent: Double = 0.0,
    val lastCrawledUrl: String = "",
    val recentLog: List<String> = emptyList()
)

/**
 * Fully Functional 24/7 Continuous Polite Web Crawler & Hybrid Ranking Core.
 *
 * Implements:
 * 1. Priority Frontier Queue (`crawl_queue`) with per-host rate limiting (politeness delay),
 *    robots.txt parsing, and sitemap.xml discovery (`domains`).
 * 2. Smart Fetcher & Content Extractor with clean timeouts, retry backoff, canonical URL resolution,
 *    nav/footer/ad boilerplate removal, SHA-256 + 64-bit SimHash duplicate skipping (`pages`).
 * 3. Continuous Recrawl Scheduler (news/markets: 3h, tech/docs: 168h, evergreen: 720h) and
 *    inbound link authority tracking (`link_graph`).
 * 4. Normalized Hybrid Search Ranking Function combining BM25, Semantic relevance, Link Authority,
 *    Freshness decay, Page Quality, and local `domain_preferences` Boost/Block.
 */
object PivaContinuousCrawlerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var dao: PivaEcosystemDao? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var loopJob: Job? = null

    private val isCrawlCycleRunning = java.util.concurrent.atomic.AtomicBoolean(false)
    private val activeCrawlJobRef = java.util.concurrent.atomic.AtomicReference<Job?>(null)
    private val pauseCrawlUntilMs = java.util.concurrent.atomic.AtomicLong(0L)

    /**
     * Immediately yields background 24/7 crawling for [durationMs] whenever the user runs a search,
     * freeing 100% of network sockets, CPU threads, and DB write locks so live search stays instant and lag-free.
     */
    fun yieldForActiveSearch(durationMs: Long = 4_500L) {
        val targetUntil = System.currentTimeMillis() + durationMs.coerceIn(500L, 15_000L)
        pauseCrawlUntilMs.updateAndGet { prev -> maxOf(prev, targetUntil) }
        runCatching { httpClient.dispatcher.cancelAll() }
    }

    fun isPausedForActiveSearch(): Boolean = System.currentTimeMillis() < pauseCrawlUntilMs.get()

    private fun shouldPauseBackgroundCrawl(): Boolean =
        com.example.ui.SafeWebViewSupport.isLiveBrowserActive() || isPausedForActiveSearch()

    private val hostLastFetchMs = ConcurrentHashMap<String, Long>()
    private val robotsCache = ConcurrentHashMap<String, CrawlerRobotsPolicy>()
    private val inMemoryQueue = ConcurrentHashMap<String, CrawlQueueEntity>()
    private val inMemoryPages = ConcurrentHashMap<String, CrawledPageEntity>()
    private val crawledTokenIndex = ConcurrentHashMap<String, MutableSet<String>>()
    private val inMemoryCrawledImages = ConcurrentHashMap<String, ImageSearchResult>()
    private val crawledImageTokenIndex = ConcurrentHashMap<String, MutableSet<String>>()
    private val inMemoryCrawledVideos = ConcurrentHashMap<String, VideoSearchResult>()
    private val crawledVideoTokenIndex = ConcurrentHashMap<String, MutableSet<String>>()
    private val seenContentHashes = ConcurrentHashMap.newKeySet<String>()
    private val seenSimHashes = java.util.concurrent.CopyOnWriteArrayList<Long>()
    private val crawlTimestampsWindow = java.util.concurrent.CopyOnWriteArrayList<Long>()

    private val _telemetry = MutableStateFlow(ContinuousCrawlerTelemetry())
    val telemetry: StateFlow<ContinuousCrawlerTelemetry> = _telemetry.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "PivaBot/2.0 (+https://piva.search/bot; polite-local-crawler)")
                    .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9")
                    .header("DNT", "1")
                    .build()
                chain.proceed(req)
            }
        PivaCdnAndCrashShieldEngine
            .applyCdnAndResilience(builder, enableDiskCache = true)
            .build()
    }

    private val HIGH_FREQ_NEWS_MARKETS_MARKERS = listOf(
        "news", "reuters", "bbc", "apnews", "aljazeera", "cnbc", "bloomberg", "market", "finance",
        "techcrunch", "theverge", "onlinekhabar", "ekantipur", "setopati", "ratopati", "kathmandupost",
        "myrepublica", "thehimalayantimes", "theguardian", "nytimes", "wsj", "ft.com", "cnn",
        "wired", "ndtv", "thehindu", "scmp", "nhk", "dw.com", "france24", "npr.org", "euronews"
    )
    private val newsroomRotationCursor = java.util.concurrent.atomic.AtomicInteger(0)
    private val EVERGREEN_MARKERS = listOf(
        "wikipedia.org", "britannica.com", "archive.org", "edu", "gov", "ietf.org", "w3.org"
    )

    fun initialize(context: Context) {
        if (appContext != null) return
        val ctx = context.applicationContext
        appContext = ctx
        val db = SearchIndexDatabase.getInstance(ctx)
        dao = db.ecosystemDao()

        PivaMasterDirectoryEngine.initialize(ctx)
        PivaGlobalTopSitesRegistry.initialize(ctx)
        scope.launch {
            val savedQueue = dao?.getAllCrawlQueue().orEmpty()
            savedQueue.forEach { inMemoryQueue[it.url] = it }
            val savedPages = dao?.getAllCrawledPages().orEmpty()
            savedPages.forEach {
                inMemoryPages[it.canonicalUrl] = it
                indexCrawledPageTokens(it)
                if (it.contentHashSha256.isNotBlank()) seenContentHashes.add(it.contentHashSha256)
                if (it.simHash64 != 0L) seenSimHashes.add(it.simHash64)
            }
            // Seed initial rotating batch from all 120 Master Directory categories + Global Top Sites
            val pendingNow = inMemoryQueue.values.count { it.status == "pending" }
            if (pendingNow < 16 && (PivaMasterDirectoryEngine.totalEntriesCount() > 0 || PivaGlobalTopSitesRegistry.totalIndexedSiteCount() > 0)) {
                enqueueNextGlobalTopSitesBatch(batchSize = 24, crawlImmediately = false)
            }
            refreshTelemetry()
            schedulePeriodic24x7Work(ctx)
            startContinuousDaemon()
        }
    }

    /**
     * Indexes a crawled page into the sub-millisecond in-memory inverted token index so
     * freshly crawled content is immediately displayed when the user searches.
     */
    fun indexCrawledPageTokens(page: CrawledPageEntity) {
        inMemoryPages[page.canonicalUrl] = page
        val urlPathHint = page.canonicalUrl.substringAfter("://", "").substringAfter("/", "")
        val combined = "${page.title} ${page.domainHost} $urlPathHint ${page.headingsH1H3} ${page.schemaEntitiesJson} ${page.metaDescription} ${page.bodyText.take(6000)}"
        val tokens = combined.lowercase(Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .distinct()
        for (tok in tokens) {
            crawledTokenIndex.computeIfAbsent(tok) { ConcurrentHashMap.newKeySet() }.add(page.canonicalUrl)
        }
    }

    /**
     * Fast in-memory lookup of a 24/7 crawled page by canonical or raw URL so the multi-doc
     * summarizer can read full extracted page text without waiting for another network round-trip.
     */
    fun getCachedCrawledPage(url: String): CrawledPageEntity? {
        val clean = url.trim().trimEnd('/')
        if (clean.isBlank()) return null
        return inMemoryPages[clean]
            ?: inMemoryPages["$clean/"]
            ?: inMemoryPages.values.firstOrNull {
                it.canonicalUrl.trimEnd('/').equals(clean, ignoreCase = true) ||
                    it.url.trimEnd('/').equals(clean, ignoreCase = true)
            }
    }

    /**
     * Returns all crawled & indexed sites/posts (including their real extracted HTML <title>,
     * <meta name="description">, H1 headings, and post URLs) sorted by recency & authority
     * for the Indexed Sites & Posts viewer UI.
     */
    fun getAllIndexedPagesSnapshot(
        queryFilter: String = "",
        limit: Int = 250
    ): List<CrawledPageEntity> {
        val q = queryFilter.trim().lowercase(Locale.US)
        val filtered = if (q.isBlank()) {
            inMemoryPages.values.toList()
        } else {
            val tokens = q.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
            inMemoryPages.values.filter { p ->
                val hay = "${p.title} ${p.metaDescription} ${p.domainHost} ${p.canonicalUrl} ${p.headingsH1H3}".lowercase(Locale.US)
                if (tokens.isEmpty()) hay.contains(q) else tokens.all { hay.contains(it) }
            }
        }
        return filtered
            .sortedWith(
                compareByDescending<CrawledPageEntity> { it.metaDescription.length >= 24 }
                    .thenByDescending { it.crawledAt }
                    .thenByDescending { it.inboundLinkCount }
            )
            .take(limit)
    }

    /**
     * Returns all indexed posts/pages belonging to a specific domain so users can inspect
     * every crawled post and its <title> + <meta description> for a given site.
     */
    fun getIndexedPostsForDomain(domainHost: String, limit: Int = 30): List<CrawledPageEntity> {
        val cleanDom = domainHost.trim().lowercase(Locale.US).removePrefix("www.")
        if (cleanDom.isBlank()) return emptyList()
        return inMemoryPages.values
            .filter { p ->
                val host = p.domainHost.lowercase(Locale.US).removePrefix("www.")
                host == cleanDom || host.endsWith(".$cleanDom")
            }
            .sortedWith(
                compareByDescending<CrawledPageEntity> { it.crawledAt }
                    .thenByDescending { it.metaDescription.length }
            )
            .take(limit)
    }

    /**
     * Ultra-fast <head>-only streaming metadata reader: fetches just the first ~32 KB (stopping right
     * after </head> or </h1>) to capture a site's authentic HTML <title>, <meta name="description">,
     * OpenGraph/Twitter/JSON-LD metadata, and primary H1 heading, then indexes it permanently.
     */
    suspend fun fetchFastTitleAndMetaDescription(
        rawUrl: String,
        categoryHint: String = ""
    ): CrawledPageEntity? = withContext(Dispatchers.IO) {
        val normalized = normalizeUrl(rawUrl) ?: return@withContext null
        val existing = getCachedCrawledPage(normalized)
        if (existing != null && existing.title.length >= 4 && existing.metaDescription.length >= 28) {
            return@withContext existing
        }
        val threat = PivaDeviceCyberShieldEngine.inspectUrlThreat(normalized)
        if (threat.isBlocked || PivaDeviceCyberShieldEngine.isPrivateOrLocalSsrfAddress(normalized)) {
            return@withContext null
        }

        val started = System.currentTimeMillis()
        val headHtml = runCatching {
            val fastClient = httpClient.newBuilder()
                .connectTimeout(1800, TimeUnit.MILLISECONDS)
                .readTimeout(2200, TimeUnit.MILLISECONDS)
                .build()
            val req = Request.Builder()
                .url(normalized)
                .header("Accept", "text/html,application/xhtml+xml;q=0.9")
                .get()
                .build()
            fastClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                if (ct.isNotBlank() && !ct.contains("text/html") && !ct.contains("xhtml")) return@use null
                val stream = resp.body?.byteStream() ?: return@use null
                val out = java.io.ByteArrayOutputStream(16_384)
                val buf = ByteArray(4_096)
                var total = 0
                while (total < 36_000) {
                    val n = stream.read(buf, 0, minOf(buf.size, 36_000 - total))
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    total += n
                    if (total >= 8_192) {
                        val partial = String(out.toByteArray(), Charsets.UTF_8)
                        val lowerPartial = partial.lowercase(Locale.US)
                        if (lowerPartial.contains("</head>") && (lowerPartial.contains("</h1>") || total >= 20_000)) {
                            break
                        }
                    }
                }
                val bytes = out.toByteArray()
                if (bytes.isEmpty()) null else String(bytes, Charsets.UTF_8)
            }
        }.getOrNull() ?: return@withContext null

        val loadMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        val extracted = extractCleanContentFromHtml(normalized, headHtml, loadMs)
        if (extracted.title.length < 3 && extracted.metaDescription.length < 16) return@withContext null

        val curated = PivaMasterDirectoryEngine.lookupByDomain(extracted.domainHost)
        val resolvedCat = categoryHint.ifBlank { curated?.categoryName.orEmpty() }
        val pageEntity = CrawledPageEntity(
            url = extracted.requestedUrl,
            canonicalUrl = extracted.canonicalUrl,
            domainHost = extracted.domainHost,
            title = extracted.title,
            metaDescription = extracted.metaDescription,
            bodyText = extracted.bodyText.ifBlank { extracted.metaDescription },
            headingsH1H3 = extracted.headingsH1H3.joinToString(" | ").ifBlank { resolvedCat },
            publishedAt = extracted.publishedAtMs,
            modifiedAt = extracted.modifiedAtMs,
            language = extracted.language,
            schemaEntitiesJson = (extracted.schemaEntities + "TitleMetaFast").distinct().joinToString(","),
            contentHashSha256 = extracted.contentHashSha256,
            simHash64 = extracted.simHash64,
            inboundLinkCount = 1,
            adSpamDensity = extracted.adSpamDensity,
            loadTimeMs = loadMs,
            crawledAt = System.currentTimeMillis()
        )
        indexCrawledPageTokens(pageEntity)
        dao?.upsertPage(pageEntity)
        appContext?.let { ctx ->
            val da = curated?.let { (0.96 - (it.rankInCategory * 0.002)).coerceIn(0.84, 0.97) } ?: 0.84
            runCatching {
                SearchIndexDatabase.getInstance(ctx).searchIndexDao().upsertDocument(
                    IndexedDocumentEntity(
                        url = pageEntity.canonicalUrl,
                        title = pageEntity.title,
                        domain = pageEntity.domainHost,
                        snippet = pageEntity.metaDescription.ifBlank { pageEntity.bodyText.take(240) },
                        keywords = listOfNotNull(resolvedCat.takeIf { it.isNotBlank() }, pageEntity.domainHost).joinToString(", "),
                        category = "WEBSITE",
                        sourceNode = if (resolvedCat.isNotBlank()) "Title+Meta Indexer • $resolvedCat" else "Title+Meta Indexer",
                        domainAuthority = da
                    )
                )
            }
        }
        refreshTelemetry()
        pageEntity
    }

    /**
     * Parallel fast <head> Title & Meta-Description batch enricher bounded by a tight latency budget
     * so live search ranking gets authentic HTML <title> + <meta name="description"> without slowing down SERP.
     */
    suspend fun crawlBatchReferenceTitlesAndMetaFast(
        sites: List<MasterDirectorySite>,
        budgetMs: Long = 1350L
    ): Map<String, CrawledPageEntity> = withContext(Dispatchers.IO) {
        if (sites.isEmpty()) return@withContext emptyMap()
        val resultMap = ConcurrentHashMap<String, CrawledPageEntity>()
        val uncached = mutableListOf<MasterDirectorySite>()
        for (site in sites) {
            val cached = getCachedCrawledPage(site.url)
            if (cached != null && cached.metaDescription.length >= 24) {
                resultMap[site.domain.lowercase(Locale.US)] = cached
            } else {
                uncached.add(site)
            }
        }
        if (uncached.isNotEmpty() && !com.example.ui.SafeWebViewSupport.isLiveBrowserActive()) {
            withTimeoutOrNull(budgetMs) {
                coroutineScope {
                    uncached.take(6).map { site ->
                        async {
                            val fetched = runCatching {
                                fetchFastTitleAndMetaDescription(site.url, site.categoryName)
                            }.getOrNull()
                            if (fetched != null) {
                                resultMap[site.domain.lowercase(Locale.US)] = fetched
                            }
                        }
                    }.awaitAll()
                }
            }
        }
        resultMap
    }

    /**
     * On-demand live site & post indexer invoked from the Indexed Sites Explorer UI:
     * fetches authentic <title>, <meta description>, body text, and discovers & indexes the site's
     * sitemap / RSS / WP-JSON / llms.txt posts immediately.
     */
    suspend fun crawlSiteTitleMetaAndPostsNow(rawUrl: String): Int = withContext(Dispatchers.IO) {
        val normalized = normalizeUrl(rawUrl) ?: return@withContext 0
        val host = extractHost(normalized)
        val curated = PivaMasterDirectoryEngine.lookupByDomain(host)
        val curatedDa = curated?.let { (0.96 - (it.rankInCategory * 0.002)).coerceIn(0.84, 0.97) } ?: 0.85
        var indexed = 0
        val fetched = fetchWithBackoff(normalized)
        if (fetched != null) {
            val (html, loadMs) = fetched
            val extracted = extractCleanContentFromHtml(normalized, html, loadMs)
            val pageEntity = CrawledPageEntity(
                url = extracted.requestedUrl,
                canonicalUrl = extracted.canonicalUrl,
                domainHost = extracted.domainHost,
                title = extracted.title,
                metaDescription = extracted.metaDescription,
                bodyText = extracted.bodyText,
                headingsH1H3 = extracted.headingsH1H3.joinToString(" | "),
                publishedAt = extracted.publishedAtMs,
                modifiedAt = extracted.modifiedAtMs,
                language = extracted.language,
                schemaEntitiesJson = extracted.schemaEntities.joinToString(","),
                contentHashSha256 = extracted.contentHashSha256,
                simHash64 = extracted.simHash64,
                inboundLinkCount = 2,
                adSpamDensity = extracted.adSpamDensity,
                loadTimeMs = loadMs,
                crawledAt = System.currentTimeMillis()
            )
            indexCrawledPageTokens(pageEntity)
            dao?.upsertPage(pageEntity)
            extractAndIndexMediaFromHtml(pageEntity.canonicalUrl, pageEntity.title, pageEntity.domainHost, html, curated?.categoryName.orEmpty())
            indexed++
            val policy = fetchOrLoadRobotsPolicy(host)
            indexed += runCatching {
                discoverAndIndexWholeSitePosts(
                    pageUrl = pageEntity.canonicalUrl,
                    domainHost = host,
                    rawHtml = html,
                    policy = policy,
                    categoryHint = curated?.categoryName.orEmpty(),
                    curatedDa = curatedDa
                )
            }.getOrDefault(0)
            appendLog("Indexed $indexed page(s)/post(s) with <title> & <meta> from $host")
            refreshTelemetry()
        } else {
            val headOnly = fetchFastTitleAndMetaDescription(normalized, curated?.categoryName.orEmpty())
            if (headOnly != null) indexed++
        }
        indexed
    }

    /**
     * Extracts high-signal images (og:image, twitter:image, inline <img>) and embedded videos
     * (YouTube, Vimeo, Dailymotion, og:video, <video>) from any crawled HTML page and indexes them
     * into the 24/7 media index so Searches immediately return rich multi-source media from all categories.
     */
    internal fun extractAndIndexMediaFromHtml(
        pageUrl: String,
        title: String,
        domainHost: String,
        rawHtml: String,
        categoryHint: String = ""
    ): Pair<Int, Int> {
        val cleanDomain = domainHost.lowercase(Locale.US).removePrefix("www.")
        if (cleanDomain.isBlank()) return 0 to 0
        val metaTokens = "$title $cleanDomain $categoryHint"
            .lowercase(Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .distinct()

        var imagesAdded = 0
        var videosAdded = 0
        val seenImgs = HashSet<String>()
        val seenVids = HashSet<String>()
        val skipImgMarkers = listOf(
            "favicon", "sprite", "pixel", "spacer", "1x1", "blank.gif",
            "doubleclick", "adservice", "gravatar", "emoji", ".svg", "data:image"
        )

        fun recordImage(rawImgUrl: String, altText: String, baseScore: Double) {
            if (imagesAdded >= 24 || inMemoryCrawledImages.size >= 15_000) return
            val resolved = resolveHref(pageUrl, rawImgUrl) ?: return
            val lower = resolved.lowercase(Locale.US)
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) return
            if (skipImgMarkers.any { lower.contains(it) }) return
            if (!seenImgs.add(lower)) return
            val imgTitle = altText.takeIf { it.length >= 6 } ?: title.ifBlank { cleanDomain }
            val item = ImageSearchResult(
                id = "c247_img_${resolved.hashCode()}",
                title = imgTitle.take(120),
                imageUrl = resolved,
                thumbnailUrl = resolved,
                sourcePageUrl = pageUrl,
                domain = cleanDomain,
                width = 920,
                height = 620,
                mimeType = "image/jpeg",
                authorOrLicense = if (categoryHint.isNotBlank()) "24/7 Indexed Post • $cleanDomain ($categoryHint)" else "24/7 Indexed Post • $cleanDomain",
                sourceNode = cleanDomain,
                score = baseScore
            )
            inMemoryCrawledImages[lower] = item
            val tokSet = (metaTokens + imgTitle.lowercase(Locale.US).split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }).distinct()
            for (t in tokSet) {
                crawledImageTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(lower)
            }
            imagesAdded++
        }

        // 1. OpenGraph, Twitter Card & <link rel="image_src"> hero images (both attribute orders)
        val metaImgRegexA = Regex(
            """<meta\b[^>]+(?:property|name)=["'](?:og:image|twitter:image|twitter:image:src|og:image:secure_url)["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        val metaImgRegexB = Regex(
            """<meta\b[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:image|twitter:image|twitter:image:src|og:image:secure_url)["']""",
            RegexOption.IGNORE_CASE
        )
        for (m in metaImgRegexA.findAll(rawHtml)) recordImage(m.groupValues[1], title, 95.0)
        for (m in metaImgRegexB.findAll(rawHtml)) recordImage(m.groupValues[1], title, 94.5)

        val linkImgSrcRegex = Regex("""<link\b[^>]+rel=["']image_src["'][^>]+href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        for (m in linkImgSrcRegex.findAll(rawHtml)) recordImage(m.groupValues[1], title, 93.0)

        // 1B. JSON-LD image & thumbnailUrl entries
        val jsonLdImgRegex = Regex(""""(?:thumbnailUrl|image)"\s*:\s*"(https?://[^"\\]+)"""", RegexOption.IGNORE_CASE)
        for (m in jsonLdImgRegex.findAll(rawHtml)) {
            if (imagesAdded >= 18) break
            recordImage(m.groupValues[1].replace("\\/", "/"), title, 92.5)
        }

        // 2. Content <img> & <picture><source srcset> tags (supports lazy-loaded data-src / srcset)
        val imgTagRegex = Regex("""<(?:img|source)\b[^>]*>""", RegexOption.IGNORE_CASE)
        val srcAttrRegex = Regex("""(?:data-src|data-lazy-src|data-original|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val srcsetAttrRegex = Regex("""(?:data-srcset|srcset)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val altAttrRegex = Regex("""alt=["']([^"']{4,140})["']""", RegexOption.IGNORE_CASE)
        for (m in imgTagRegex.findAll(rawHtml)) {
            if (imagesAdded >= 18) break
            val tag = m.value
            val directSrc = srcAttrRegex.find(tag)?.groupValues?.getOrNull(1)
            val srcsetBest = srcsetAttrRegex.find(tag)?.groupValues?.getOrNull(1)
                ?.split(',')
                ?.map { it.trim().substringBefore(' ') }
                ?.lastOrNull { it.startsWith("http") || it.startsWith("/") }
            val chosen = directSrc ?: srcsetBest ?: continue
            val alt = altAttrRegex.find(tag)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
            recordImage(chosen, alt, 89.5 - imagesAdded * 0.65)
        }

        fun recordVideo(videoUrl: String, thumbUrl: String, creator: String, format: String, baseScore: Double, videoTitle: String = title) {
            if (videosAdded >= 18 || inMemoryCrawledVideos.size >= 8_000) return
            val lower = videoUrl.lowercase(Locale.US)
            if (!lower.startsWith("http") || !seenVids.add(lower)) return
            val cleanVidTitle = videoTitle.ifBlank { title.ifBlank { cleanDomain } }.take(120)
            val item = VideoSearchResult(
                id = "c247_vid_${videoUrl.hashCode()}",
                title = cleanVidTitle,
                description = "Indexed from $cleanDomain • $cleanVidTitle",
                thumbnailUrl = thumbUrl,
                videoPageUrl = videoUrl,
                directStreamUrl = if (lower.endsWith(".mp4") || lower.endsWith(".m3u8")) videoUrl else null,
                creator = creator,
                durationOrFormat = format,
                viewsOrDownloads = "24/7 Indexed Post",
                publishedDate = "Live",
                sourceNode = extractHost(videoUrl).ifBlank { cleanDomain },
                score = baseScore
            )
            inMemoryCrawledVideos[lower] = item
            val vidToks = (metaTokens + cleanVidTitle.lowercase(Locale.US).split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }).distinct()
            for (t in vidToks) {
                crawledVideoTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(lower)
            }
            videosAdded++
        }

        val heroThumb = inMemoryCrawledImages.values.firstOrNull { it.sourcePageUrl == pageUrl }?.thumbnailUrl.orEmpty()
        // 3. Embedded YouTube videos (watch, embed, shorts, youtu.be)
        val ytRegex = Regex("""(?:youtube\.com/(?:embed/|watch\?v=|shorts/)|youtu\.be/)([A-Za-z0-9_-]{11})""", RegexOption.IGNORE_CASE)
        for (m in ytRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            val ytId = m.groupValues[1]
            recordVideo(
                videoUrl = "https://www.youtube.com/watch?v=$ytId",
                thumbUrl = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                creator = "$cleanDomain (youtube.com)",
                format = "YouTube Video",
                baseScore = 94.5
            )
        }
        // 4. Embedded Vimeo & Dailymotion videos
        val vimeoRegex = Regex("""(?:player\.vimeo\.com/video/|vimeo\.com/)(\d{6,12})""", RegexOption.IGNORE_CASE)
        for (m in vimeoRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            val vidId = m.groupValues[1]
            recordVideo(
                videoUrl = "https://vimeo.com/$vidId",
                thumbUrl = heroThumb,
                creator = "$cleanDomain (vimeo.com)",
                format = "Vimeo Video",
                baseScore = 91.5
            )
        }
        val dmRegex = Regex("""(?:dailymotion\.com/(?:embed/)?video/|dai\.ly/)([A-Za-z0-9]{5,12})""", RegexOption.IGNORE_CASE)
        for (m in dmRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            val dmId = m.groupValues[1]
            recordVideo(
                videoUrl = "https://www.dailymotion.com/video/$dmId",
                thumbUrl = "https://www.dailymotion.com/thumbnail/video/$dmId",
                creator = "$cleanDomain (dailymotion.com)",
                format = "Dailymotion Video",
                baseScore = 90.5
            )
        }
        // 5. Facebook, TikTok, Instagram Reels & Twitch embedded video links
        val fbVidRegex = Regex("""https?://(?:www\.|m\.)?facebook\.com/[^"'<\s]+/(?:videos|reel)/\d+""", RegexOption.IGNORE_CASE)
        for (m in fbVidRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            recordVideo(m.value, heroThumb, "$cleanDomain (facebook.com)", "Facebook Video", 89.5)
        }
        val tiktokVidRegex = Regex("""https?://(?:www\.)?tiktok\.com/@[A-Za-z0-9_.-]+/video/\d+""", RegexOption.IGNORE_CASE)
        for (m in tiktokVidRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            recordVideo(m.value, heroThumb, "$cleanDomain (tiktok.com)", "TikTok Video", 89.0)
        }
        val igReelRegex = Regex("""https?://(?:www\.)?instagram\.com/(?:reel|p)/[A-Za-z0-9_-]+/?""", RegexOption.IGNORE_CASE)
        for (m in igReelRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            recordVideo(m.value, heroThumb, "$cleanDomain (instagram.com)", "Instagram Reel", 88.5)
        }
        // 6. OpenGraph og:video, JSON-LD VideoObject, and HTML5 <video>/<source>
        val ogVidRegex = Regex(
            """<meta\b[^>]+property=["']og:video(?::url|:secure_url)?["'][^>]+content=["'](https?://[^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        for (m in ogVidRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            recordVideo(m.groupValues[1], heroThumb, cleanDomain, "Embedded Video", 88.5)
        }
        val jsonLdVidRegex = Regex(""""(?:embedUrl|contentUrl)"\s*:\s*"(https?://[^"\\]+)"""", RegexOption.IGNORE_CASE)
        for (m in jsonLdVidRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            val vUrl = m.groupValues[1].replace("\\/", "/")
            if (vUrl.contains("youtube", true) || vUrl.contains("vimeo", true) || vUrl.contains(".mp4", true) || vUrl.contains(".m3u8", true) || vUrl.contains("video", true)) {
                recordVideo(vUrl, heroThumb, cleanDomain, "VideoObject", 89.0)
            }
        }
        val html5VidRegex = Regex("""<(?:video|source)\b[^>]+src=["']([^"']+\.(?:mp4|webm|m3u8)[^"']*)["']""", RegexOption.IGNORE_CASE)
        for (m in html5VidRegex.findAll(rawHtml)) {
            if (videosAdded >= 14) break
            val abs = resolveHref(pageUrl, m.groupValues[1]) ?: continue
            recordVideo(abs, heroThumb, cleanDomain, "HTML5 Video", 88.0)
        }

        return imagesAdded to videosAdded
    }

    /**
     * Discovers official social media pages and posts (X/Twitter, YouTube, Instagram, Facebook,
     * LinkedIn, TikTok, Threads) embedded in crawled pages and indexes them into the 24/7 token index.
     */
    internal fun extractAndIndexSocialProfilesFromHtml(
        pageUrl: String,
        title: String,
        domainHost: String,
        rawHtml: String,
        categoryHint: String = ""
    ): Int {
        val cleanDomain = domainHost.lowercase(Locale.US).removePrefix("www.")
        if (cleanDomain.isBlank() || rawHtml.isBlank()) return 0
        val brandLabel = title.substringBefore(" — ").substringBefore(" | ").substringBefore(" - ").trim()
            .ifBlank { cleanDomain.substringBefore('.') }
            .take(64)
        val socialLinkRegex = Regex(
            """https?://(?:www\.|m\.)?(x\.com|twitter\.com|youtube\.com|instagram\.com|facebook\.com|linkedin\.com|tiktok\.com|threads\.net)/([A-Za-z0-9_@./-]{2,80})""",
            RegexOption.IGNORE_CASE
        )
        val skipPaths = setOf(
            "share", "sharer", "intent", "home", "login", "signup", "privacy", "terms",
            "help", "about", "hashtag", "search", "watch", "embed", "dialog", "plugins", "tr"
        )
        val now = System.currentTimeMillis()
        val seen = HashSet<String>()
        var added = 0
        for (m in socialLinkRegex.findAll(rawHtml)) {
            if (added >= 6) break
            val host = m.groupValues[1].lowercase(Locale.US).let { if (it == "twitter.com") "x.com" else it }
            val pathSeg = m.groupValues[2].trimEnd('/', '.', ',', ';', ')', ']', '"', '\'')
            val firstSeg = pathSeg.substringBefore('/').lowercase(Locale.US)
            if (firstSeg.isBlank() || firstSeg in skipPaths || pathSeg.contains("?")) continue
            val cleanSocialUrl = "https://$host/$pathSeg"
            if (!seen.add(cleanSocialUrl.lowercase(Locale.US))) continue
            if (inMemoryPages.containsKey(cleanSocialUrl)) continue
            val platformName = when (host) {
                "x.com" -> "X (Twitter)"
                "youtube.com" -> "YouTube"
                "instagram.com" -> "Instagram"
                "facebook.com" -> "Facebook"
                "linkedin.com" -> "LinkedIn"
                "tiktok.com" -> "TikTok"
                "threads.net" -> "Threads"
                else -> host
            }
            val isPost = pathSeg.contains("/status/") || pathSeg.contains("/posts/") ||
                pathSeg.contains("/reel/") || pathSeg.contains("/video/") || pathSeg.contains("/p/")
            val socialTitle = if (isPost) {
                "$brandLabel — $platformName Post"
            } else {
                "$brandLabel — Official $platformName Page"
            }
            val desc = "Official $platformName ${if (isPost) "post" else "profile"} for $brandLabel ($cleanDomain)${if (categoryHint.isNotBlank()) " • $categoryHint" else ""}."
            val entity = CrawledPageEntity(
                url = cleanSocialUrl,
                canonicalUrl = cleanSocialUrl,
                domainHost = host,
                title = socialTitle.take(140),
                metaDescription = desc.take(260),
                bodyText = "$desc Linked from $pageUrl",
                headingsH1H3 = "$brandLabel | $cleanDomain | $platformName | $categoryHint",
                publishedAt = now,
                modifiedAt = now,
                language = "en",
                schemaEntitiesJson = "SocialProfile",
                contentHashSha256 = sha256Hex(cleanSocialUrl.lowercase(Locale.US)),
                simHash64 = SimHash64.computeFingerprint("$socialTitle $desc"),
                inboundLinkCount = 2,
                adSpamDensity = 0.0,
                loadTimeMs = 100L,
                crawledAt = now
            )
            indexCrawledPageTokens(entity)
            added++
        }
        return added
    }

    internal fun isPublishedTodayHint(rawDateHint: String): Boolean {
        val hint = rawDateHint.trim()
        if (hint.isBlank()) return false
        val lower = hint.lowercase(Locale.US)
        if (lower.contains("today") || lower.contains("just now") || lower.contains("min ago") || lower.contains("hour")) {
            return true
        }
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        val yyyy = cal.get(java.util.Calendar.YEAR)
        val mm = cal.get(java.util.Calendar.MONTH) + 1
        val dd = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val isoToday = String.format(Locale.US, "%04d-%02d-%02d", yyyy, mm, dd)
        if (hint.contains(isoToday)) return true
        val monthShort = arrayOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")[mm - 1]
        val rfcDay = String.format(Locale.US, "%02d %s %04d", dd, monthShort, yyyy)
        val rfcDayNoPad = "$dd $monthShort $yyyy"
        return lower.contains(rfcDay) || lower.contains(rfcDayNoPad)
    }

    data class ParsedSitemapVideo(
        val title: String,
        val description: String,
        val thumbnailUrl: String,
        val contentOrPlayerUrl: String
    )

    data class ParsedSitemapEntry(
        val url: String,
        val lastMod: String,
        val titleHint: String,
        val descriptionHint: String,
        val images: List<Pair<String, String>>, // (imageUrl, captionOrTitle)
        val videos: List<ParsedSitemapVideo>
    )

    /**
     * Converts a deep post/asset URL slug (e.g. `/vectors/minimal-mountain-logo-2026`) into a
     * readable title fallback when explicit `<news:title>`/`<image:title>` tags are absent.
     */
    internal fun humanizeUrlSlug(rawUrl: String): String {
        val path = runCatching { URI(rawUrl).path.orEmpty() }.getOrDefault("")
        val seg = path.trim('/').split('/')
            .filter { s ->
                s.length >= 3 &&
                    !s.all { it.isDigit() } &&
                    s.lowercase(Locale.US) !in setOf("post", "posts", "blog", "article", "articles", "news", "page", "pages", "en", "us", "uk")
            }
            .lastOrNull()
            .orEmpty()
            .substringBeforeLast('.')
            .replace(Regex("[-_+]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (seg.length < 4) return ""
        return seg.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(Locale.US) } }
            .take(120)
    }

    /**
     * Detailed Sitemap XML parser supporting:
     * - `<sitemapindex>` (child post, article, news, image, video, vector, icon, logo, template sitemaps)
     * - `<urlset>` with Google Image Sitemap (`<image:image>`), Video Sitemap (`<video:video>`),
     *   and News Sitemap (`<news:news><news:title>`) extensions so every post, image, graphic,
     *   logo, and video from all listed sites is indexed accurately.
     */
    fun parseDetailedSitemapXml(
        rawXml: String,
        maxEntries: Int = 40
    ): Pair<List<String>, List<ParsedSitemapEntry>> {
        if (rawXml.isBlank()) return emptyList<String>() to emptyList()
        val isIndex = rawXml.contains("<sitemapindex", ignoreCase = true)
        val locRegex = Regex("""<loc\b[^>]*>\s*(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?\s*</loc>""", RegexOption.IGNORE_CASE)
        if (isIndex) {
            val smBlockRegex = Regex("""<sitemap\b[^>]*>([\s\S]*?)</sitemap>""", RegexOption.IGNORE_CASE)
            val preferred = mutableListOf<String>()
            val others = mutableListOf<String>()
            val priorityHints = listOf(
                "post", "article", "news", "blog", "page", "photo", "image", "video",
                "vector", "icon", "logo", "template", "asset", "font", "3d", "sound", "design"
            )
            for (m in smBlockRegex.findAll(rawXml)) {
                val loc = locRegex.find(m.groupValues[1])?.groupValues?.getOrNull(1)?.trim().orEmpty()
                if (!loc.startsWith("http", ignoreCase = true)) continue
                val lower = loc.lowercase(Locale.US)
                if (priorityHints.any { lower.contains(it) }) {
                    preferred.add(loc)
                } else {
                    others.add(loc)
                }
                if (preferred.size + others.size >= 16) break
            }
            return (preferred + others).distinct().take(6) to emptyList()
        }

        val urlBlockRegex = Regex("""<url\b[^>]*>([\s\S]*?)</url>""", RegexOption.IGNORE_CASE)
        val lastModRegex = Regex("""<lastmod\b[^>]*>(.*?)</lastmod>""", RegexOption.IGNORE_CASE)
        val newsTitleRegex = Regex("""<news:title\b[^>]*>\s*(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?\s*</news:title>""", RegexOption.IGNORE_CASE)
        val imageBlockRegex = Regex("""<image:image\b[^>]*>([\s\S]*?)</image:image>""", RegexOption.IGNORE_CASE)
        val imageLocRegex = Regex("""<image:loc\b[^>]*>\s*(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?\s*</image:loc>""", RegexOption.IGNORE_CASE)
        val imageTitleRegex = Regex("""<image:(?:title|caption)\b[^>]*>\s*(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?\s*</image:(?:title|caption)>""", RegexOption.IGNORE_CASE)
        val videoBlockRegex = Regex("""<video:video\b[^>]*>([\s\S]*?)</video:video>""", RegexOption.IGNORE_CASE)
        val videoThumbRegex = Regex("""<video:thumbnail_loc\b[^>]*>\s*(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?\s*</video:thumbnail_loc>""", RegexOption.IGNORE_CASE)
        val videoTitleRegex = Regex("""<video:title\b[^>]*>\s*(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?\s*</video:title>""", RegexOption.IGNORE_CASE)
        val videoDescRegex = Regex("""<video:description\b[^>]*>\s*(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?\s*</video:description>""", RegexOption.IGNORE_CASE)
        val videoContentRegex = Regex("""<video:(?:content_loc|player_loc)\b[^>]*>\s*(?:<!\[CDATA\[)?(.*?)(?:\]\]>)?\s*</video:(?:content_loc|player_loc)>""", RegexOption.IGNORE_CASE)

        val entries = mutableListOf<ParsedSitemapEntry>()
        for (m in urlBlockRegex.findAll(rawXml)) {
            val block = m.groupValues[1]
            val loc = locRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (!loc.startsWith("http", ignoreCase = true)) continue
            if (!isIndexablePostUrl(loc)) continue
            val lastMod = lastModRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty().take(24)
            val newsTitle = newsTitleRegex.find(block)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()

            val imgs = mutableListOf<Pair<String, String>>()
            for (im in imageBlockRegex.findAll(block)) {
                val iBlock = im.groupValues[1]
                val iLoc = imageLocRegex.find(iBlock)?.groupValues?.getOrNull(1)?.replace("&amp;", "&")?.trim().orEmpty()
                if (!iLoc.startsWith("http", ignoreCase = true)) continue
                val iTitle = imageTitleRegex.find(iBlock)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
                imgs.add(iLoc to iTitle)
                if (imgs.size >= 5) break
            }

            val vids = mutableListOf<ParsedSitemapVideo>()
            for (vm in videoBlockRegex.findAll(block)) {
                val vBlock = vm.groupValues[1]
                val vThumb = videoThumbRegex.find(vBlock)?.groupValues?.getOrNull(1)?.replace("&amp;", "&")?.trim().orEmpty()
                val vTitle = videoTitleRegex.find(vBlock)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
                val vDesc = videoDescRegex.find(vBlock)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
                val vContent = videoContentRegex.find(vBlock)?.groupValues?.getOrNull(1)?.replace("&amp;", "&")?.trim().orEmpty()
                if (vThumb.startsWith("http", true) || vContent.startsWith("http", true)) {
                    vids.add(
                        ParsedSitemapVideo(
                            title = vTitle.ifBlank { newsTitle.ifBlank { humanizeUrlSlug(loc) } }.take(130),
                            description = vDesc.take(240),
                            thumbnailUrl = vThumb,
                            contentOrPlayerUrl = vContent.ifBlank { loc }
                        )
                    )
                    if (vids.size >= 3) break
                }
            }

            val bestTitle = newsTitle
                .ifBlank { vids.firstOrNull()?.title.orEmpty() }
                .ifBlank { imgs.firstOrNull { it.second.length >= 4 }?.second.orEmpty() }
                .ifBlank { humanizeUrlSlug(loc) }
            val bestDesc = vids.firstOrNull { it.description.length >= 24 }?.description
                ?: imgs.firstOrNull { it.second.length >= 28 }?.second
                ?: ""

            entries.add(
                ParsedSitemapEntry(
                    url = loc,
                    lastMod = lastMod,
                    titleHint = bestTitle.take(140),
                    descriptionHint = bestDesc.take(260),
                    images = imgs,
                    videos = vids
                )
            )
            if (entries.size >= maxEntries * 4) break
        }

        val sorted = entries
            .sortedWith(
                compareByDescending<ParsedSitemapEntry> { it.images.isNotEmpty() || it.videos.isNotEmpty() }
                    .thenByDescending { it.lastMod }
            )
            .distinctBy { it.url.lowercase(Locale.US) }
            .take(maxEntries)
        return emptyList<String>() to sorted
    }

    /**
     * Pure sitemap XML parser supporting both `<urlset>` (returns post/page URLs prioritized by newest `<lastmod>`)
     * and `<sitemapindex>` (returns child post/news sitemap URLs prefixed with `"SITEMAP:"`).
     */
    fun parseSitemapXml(rawXml: String, maxUrls: Int = 24): List<String> {
        val (childMaps, entries) = parseDetailedSitemapXml(rawXml, maxEntries = maxUrls)
        if (childMaps.isNotEmpty()) {
            return childMaps.take(4).map { "SITEMAP:$it" }
        }
        return entries.map { it.url }.take(maxUrls)
    }

    data class ParsedFeedPost(
        val url: String,
        val title: String,
        val description: String,
        val publishedHint: String,
        val imageUrls: List<String>,
        val videoUrls: List<String>
    )

    /**
     * Pure RSS 2.0 & Atom XML feed parser: extracts whole posts (title, clean meta description/summary,
     * canonical post URL, media images, and embedded videos) from any site's RSS/Atom feed.
     */
    fun parseRssOrAtomFeedPosts(rawXml: String, maxPosts: Int = 20): List<ParsedFeedPost> {
        if (rawXml.isBlank()) return emptyList()
        val itemRegex = Regex("""<(?:item|entry)\b[^>]*>([\s\S]*?)</(?:item|entry)>""", RegexOption.IGNORE_CASE)
        val titleRegex = Regex("""<title\b[^>]*>\s*(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?\s*</title>""", RegexOption.IGNORE_CASE)
        val linkTextRegex = Regex("""<link\b[^>]*>\s*(?:<!\[CDATA\[)?(https?://[^<\s]+)(?:\]\]>)?\s*</link>""", RegexOption.IGNORE_CASE)
        val atomLinkHrefRegex = Regex("""<link\b[^>]+href=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        val descRegex = Regex("""<(?:description|summary|content:encoded|content)\b[^>]*>\s*(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?\s*</(?:description|summary|content:encoded|content)>""", RegexOption.IGNORE_CASE)
        val pubDateRegex = Regex("""<(?:pubDate|published|updated)\b[^>]*>(.*?)</(?:pubDate|published|updated)>""", RegexOption.IGNORE_CASE)
        val mediaImgRegex = Regex("""<(?:media:content|media:thumbnail|enclosure)\b[^>]+url=["'](https?://[^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
        val inlineImgRegex = Regex("""<img\b[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        val ytRegex = Regex("""(?:youtube\.com/(?:embed/|watch\?v=)|youtu\.be/)([A-Za-z0-9_-]{11})""", RegexOption.IGNORE_CASE)

        val posts = mutableListOf<ParsedFeedPost>()
        val seen = HashSet<String>()
        for (m in itemRegex.findAll(rawXml)) {
            if (posts.size >= maxPosts) break
            val block = m.groupValues[1]
            val rawLink = linkTextRegex.find(block)?.groupValues?.getOrNull(1)
                ?: atomLinkHrefRegex.find(block)?.groupValues?.getOrNull(1)
                ?: continue
            val cleanUrl = normalizeUrl(rawLink.trim()) ?: continue
            if (!seen.add(cleanUrl.lowercase(Locale.US))) continue

            val title = titleRegex.find(block)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
            if (title.length < 4) continue
            val rawDesc = descRegex.find(block)?.groupValues?.getOrNull(1).orEmpty()
            val cleanDesc = cleanText(rawDesc).take(320)
            val pubHint = pubDateRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty().take(24)

            val imgs = LinkedHashSet<String>()
            val vids = LinkedHashSet<String>()
            for (mm in mediaImgRegex.findAll(block)) {
                val u = mm.groupValues[1].replace("&amp;", "&").trim()
                val lowerU = u.lowercase(Locale.US)
                if (lowerU.contains(".mp4") || lowerU.contains(".m3u8") || mm.value.contains("video/", true)) {
                    vids.add(u)
                } else if (!lowerU.contains("pixel") && !lowerU.contains("spacer") && !lowerU.contains(".svg")) {
                    imgs.add(u)
                }
            }
            for (im in inlineImgRegex.findAll(rawDesc)) {
                val u = im.groupValues[1].replace("&amp;", "&").trim()
                if (!u.lowercase(Locale.US).contains("pixel") && !u.lowercase(Locale.US).contains(".svg")) {
                    imgs.add(u)
                }
            }
            for (ym in ytRegex.findAll(block)) {
                vids.add("https://www.youtube.com/watch?v=${ym.groupValues[1]}")
            }

            posts.add(
                ParsedFeedPost(
                    url = cleanUrl,
                    title = title.take(150),
                    description = cleanDesc,
                    publishedHint = pubHint,
                    imageUrls = imgs.take(4),
                    videoUrls = vids.take(3)
                )
            )
        }
        return posts
    }

    private val moshiAnyAdapter by lazy {
        com.squareup.moshi.Moshi.Builder().build().adapter(Any::class.java)
    }

    /**
     * Modern Discovery Protocol 1: WordPress REST API (`/wp-json/wp/v2/posts?_embed&per_page=15`).
     * Powers >43% of websites globally — returns structured post titles, clean excerpts, canonical URLs,
     * and featured hero images in a single JSON request even when sites use heavy JS or massive sitemaps.
     */
    fun parseWordPressRestPosts(rawJson: String, maxPosts: Int = 15): List<ParsedFeedPost> {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        return runCatching {
            val parsed = moshiAnyAdapter.fromJson(trimmed) as? List<*> ?: return@runCatching emptyList()
            val posts = mutableListOf<ParsedFeedPost>()
            val seen = HashSet<String>()
            for (entry in parsed) {
                if (posts.size >= maxPosts) break
                val obj = entry as? Map<*, *> ?: continue
                val link = normalizeUrl((obj["link"] as? String).orEmpty().trim()) ?: continue
                if (!seen.add(link.lowercase(Locale.US))) continue
                val titleRendered = ((obj["title"] as? Map<*, *>)?.get("rendered") as? String).orEmpty()
                val title = cleanText(titleRendered).take(150)
                if (title.length < 4) continue
                val rawExcerpt = ((obj["excerpt"] as? Map<*, *>)?.get("rendered") as? String).orEmpty()
                val rawContent = ((obj["content"] as? Map<*, *>)?.get("rendered") as? String).orEmpty()
                val cleanDesc = cleanText(rawExcerpt.ifBlank { rawContent }).take(340)
                val pubDate = (obj["date"] as? String).orEmpty().take(10)
                val imgs = LinkedHashSet<String>()
                val vids = LinkedHashSet<String>()
                val embedded = obj["_embedded"] as? Map<*, *>
                val featuredMedia = embedded?.get("wp:featuredmedia") as? List<*>
                val firstMedia = featuredMedia?.firstOrNull() as? Map<*, *>
                val mediaUrl = (firstMedia?.get("source_url") as? String).orEmpty().trim()
                if (mediaUrl.startsWith("http", ignoreCase = true)) imgs.add(mediaUrl)

                val inlineImgRegex = Regex("""<img\b[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                for (m in inlineImgRegex.findAll(rawContent)) {
                    val u = m.groupValues[1].replace("&amp;", "&").trim()
                    if (!u.lowercase(Locale.US).contains(".svg") && !u.lowercase(Locale.US).contains("pixel")) {
                        imgs.add(u)
                        if (imgs.size >= 4) break
                    }
                }
                val ytRegex = Regex("""(?:youtube\.com/(?:embed/|watch\?v=)|youtu\.be/)([A-Za-z0-9_-]{11})""", RegexOption.IGNORE_CASE)
                for (m in ytRegex.findAll(rawContent)) {
                    vids.add("https://www.youtube.com/watch?v=${m.groupValues[1]}")
                    if (vids.size >= 3) break
                }
                posts.add(
                    ParsedFeedPost(
                        url = link,
                        title = title,
                        description = cleanDesc,
                        publishedHint = pubDate,
                        imageUrls = imgs.take(4),
                        videoUrls = vids.take(3)
                    )
                )
            }
            posts
        }.getOrDefault(emptyList())
    }

    /**
     * Modern Discovery Protocol 2: JSON Feed 1.1 (`/feed.json`, `/index.json`) used by Hugo, Astro,
     * Ghost, Micro.blog, and headless publishing stacks. Extracts posts, cover images, and video attachments.
     */
    fun parseJsonFeedPosts(rawJson: String, maxPosts: Int = 18): List<ParsedFeedPost> {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return emptyList()
        return runCatching {
            val root = moshiAnyAdapter.fromJson(trimmed) as? Map<*, *> ?: return@runCatching emptyList()
            val items = root["items"] as? List<*> ?: return@runCatching emptyList()
            val posts = mutableListOf<ParsedFeedPost>()
            val seen = HashSet<String>()
            for (rawItem in items) {
                if (posts.size >= maxPosts) break
                val item = rawItem as? Map<*, *> ?: continue
                val rawUrl = (item["url"] as? String).orEmpty().ifBlank { (item["external_url"] as? String).orEmpty() }.trim()
                val url = normalizeUrl(rawUrl) ?: continue
                if (!seen.add(url.lowercase(Locale.US))) continue
                val title = cleanText((item["title"] as? String).orEmpty()).take(150)
                if (title.length < 4) continue
                val rawBody = (item["summary"] as? String).orEmpty()
                    .ifBlank { (item["content_text"] as? String).orEmpty() }
                    .ifBlank { (item["content_html"] as? String).orEmpty() }
                val cleanDesc = cleanText(rawBody).take(340)
                val pubDate = (item["date_published"] as? String).orEmpty()
                    .ifBlank { (item["date_modified"] as? String).orEmpty() }.take(10)
                val imgs = LinkedHashSet<String>()
                val vids = LinkedHashSet<String>()
                listOf((item["image"] as? String).orEmpty(), (item["banner_image"] as? String).orEmpty()).forEach { u ->
                    if (u.startsWith("http", ignoreCase = true)) imgs.add(u.trim())
                }
                val attachments = item["attachments"] as? List<*>
                if (attachments != null) {
                    for (rawAtt in attachments) {
                        val att = rawAtt as? Map<*, *> ?: continue
                        val attUrl = (att["url"] as? String).orEmpty().trim()
                        val mime = (att["mime_type"] as? String).orEmpty().lowercase(Locale.US)
                        if (attUrl.startsWith("http", ignoreCase = true)) {
                            when {
                                mime.startsWith("video/") || attUrl.endsWith(".mp4", true) || attUrl.endsWith(".m3u8", true) -> vids.add(attUrl)
                                mime.startsWith("image/") -> imgs.add(attUrl)
                            }
                        }
                    }
                }
                posts.add(
                    ParsedFeedPost(
                        url = url,
                        title = title,
                        description = cleanDesc,
                        publishedHint = pubDate,
                        imageUrls = imgs.take(4),
                        videoUrls = vids.take(3)
                    )
                )
            }
            posts
        }.getOrDefault(emptyList())
    }

    /**
     * Modern Discovery Protocol 3: AI-native `/llms.txt` site-map parser (`- [Title](URL): Description`).
     * Extracts canonical documentation, guides, and post pages directly from modern AI-indexed websites.
     */
    fun parseLlmsTxtLinks(rawText: String, baseOrigin: String, maxLinks: Int = 40): List<Triple<String, String, String>> {
        if (rawText.isBlank()) return emptyList()
        val linkRegex = Regex("""\[([^\]]{3,140})]\((https?://[^)\s]+|/[^)\s]+)\)(?:\s*[:\-–—]\s*(.+))?""")
        val out = mutableListOf<Triple<String, String, String>>()
        val seen = HashSet<String>()
        for (line in rawText.lineSequence()) {
            if (out.size >= maxLinks) break
            val m = linkRegex.find(line) ?: continue
            val title = cleanText(m.groupValues[1]).take(140)
            val rawUrl = m.groupValues[2].trim()
            val resolved = if (rawUrl.startsWith("/")) "${baseOrigin.trimEnd('/')}$rawUrl" else rawUrl
            val norm = normalizeUrl(resolved) ?: continue
            if (!isIndexablePostUrl(norm) || !seen.add(norm.lowercase(Locale.US))) continue
            val desc = cleanText(m.groupValues.getOrNull(3).orEmpty()).take(260)
            if (title.length >= 3) {
                out.add(Triple(norm, title, desc))
            }
        }
        return out
    }

    /**
     * Modern Discovery Protocol 4: Global Web Archive / Wayback CDX Index JSON parser
     * (Internet Archive CDX API returning JSON rows of archived HTML 200 pages per domain).
     * Discovers deep post pages across any global website even when direct sitemaps are absent or blocked.
     */
    fun parseWaybackCdxPostUrls(rawJson: String, maxUrls: Int = 25): List<String> {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        return runCatching {
            val rows = moshiAnyAdapter.fromJson(trimmed) as? List<*> ?: return@runCatching emptyList()
            if (rows.size <= 1) return@runCatching emptyList()
            val header = rows.firstOrNull() as? List<*> ?: return@runCatching emptyList()
            var origIdx = header.indexOfFirst { (it as? String).equals("original", ignoreCase = true) }
            if (origIdx < 0) origIdx = 2
            val out = mutableListOf<String>()
            val seen = HashSet<String>()
            for (r in 1 until rows.size) {
                if (out.size >= maxUrls) break
                val row = rows[r] as? List<*> ?: continue
                val rawOrig = (row.getOrNull(origIdx) as? String).orEmpty().trim()
                val candidate = normalizeUrl(rawOrig) ?: continue
                if (!isIndexablePostUrl(candidate)) continue
                val path = runCatching { URI(candidate).path.orEmpty().trim('/') }.getOrDefault("")
                if (path.isBlank()) continue
                if (seen.add(candidate.lowercase(Locale.US))) {
                    out.add(candidate)
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    /**
     * Continuously feeds high-resolution images and videos discovered during live searches into the
     * 24/7 in-memory inverted media index so future searches get even richer instant visual coverage.
     */
    fun indexExternalMediaBatch(
        query: String,
        images: List<ImageSearchResult>,
        videos: List<VideoSearchResult>
    ) {
        val queryTokens = query.lowercase(Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .distinct()
        for (img in images.take(80)) {
            if (inMemoryCrawledImages.size >= 15_000) break
            val key = img.imageUrl.lowercase(Locale.US)
            if (!key.startsWith("http")) continue
            if (inMemoryCrawledImages.putIfAbsent(key, img) == null) {
                val toks = (queryTokens + "${img.title} ${img.domain}".lowercase(Locale.US).split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }).distinct()
                for (t in toks) {
                    crawledImageTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                }
            }
        }
        for (vid in videos.take(60)) {
            if (inMemoryCrawledVideos.size >= 8_000) break
            val key = (vid.directStreamUrl ?: vid.videoPageUrl).lowercase(Locale.US)
            if (!key.startsWith("http")) continue
            if (inMemoryCrawledVideos.putIfAbsent(key, vid) == null) {
                val toks = (queryTokens + "${vid.title} ${vid.creator}".lowercase(Locale.US).split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }).distinct()
                for (t in toks) {
                    crawledVideoTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                }
            }
        }
    }

    private val domainPostDiscoveryLastMs = ConcurrentHashMap<String, Long>()

    /**
     * Discovers and indexes whole posts, articles, images, and videos from a listed website via:
     * 1. RSS/Atom feeds linked in HTML `<link rel="alternate">` or common `/feed` endpoints (indexes up to 20 posts immediately!)
     * 2. Sitemap.xml / Sitemap Index from `robots.txt` or `/sitemap.xml` (queues up to 20 deep post URLs!)
     */
    private suspend fun discoverAndIndexWholeSitePosts(
        pageUrl: String,
        domainHost: String,
        rawHtml: String,
        policy: CrawlerRobotsPolicy,
        categoryHint: String,
        curatedDa: Double
    ): Int {
        val now = System.currentTimeMillis()
        val lastDisc = domainPostDiscoveryLastMs[domainHost] ?: 0L
        if (now - lastDisc < 3 * 3_600_000L) return 0
        domainPostDiscoveryLastMs[domainHost] = now

        var indexedPostsCount = 0
        val feedUrls = LinkedHashSet<String>()
        val altFeedRegex = Regex(
            """<link\b[^>]+type=["']application/(?:rss|atom)\+xml["'][^>]+href=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        for (m in altFeedRegex.findAll(rawHtml)) {
            resolveHref(pageUrl, m.groupValues[1])?.let { feedUrls.add(it) }
        }
        if (feedUrls.isEmpty()) {
            feedUrls.add("https://$domainHost/feed")
            feedUrls.add("https://$domainHost/rss.xml")
        }

        // 1. Fetch first reachable RSS/Atom feed and index every post + its images + videos immediately
        for (feedUrl in feedUrls.take(2)) {
            val xml = fetchXmlTextFast(feedUrl) ?: continue
            val posts = parseRssOrAtomFeedPosts(xml, maxPosts = 20)
            if (posts.isEmpty()) continue
            val roomDocs = mutableListOf<IndexedDocumentEntity>()
            for (post in posts) {
                val aiMeta = PivaOpenSourceAiSearchEngine.extractAiEnrichedMetadata(
                    url = post.url,
                    candidateTitles = listOf(post.title),
                    candidateDescriptions = listOf(post.description),
                    bodyText = post.description
                )
                val postEntity = CrawledPageEntity(
                    url = post.url,
                    canonicalUrl = post.url,
                    domainHost = extractHost(post.url).ifBlank { domainHost },
                    title = aiMeta.bestTitle,
                    metaDescription = aiMeta.bestMetaDescription,
                    bodyText = post.description,
                    headingsH1H3 = aiMeta.extractedKeywords.joinToString(" | "),
                    publishedAt = now,
                    modifiedAt = now,
                    language = "en",
                    schemaEntitiesJson = if (isPublishedTodayHint(post.publishedHint)) "TodayPost,Article" else "Article",
                    contentHashSha256 = sha256Hex("${post.url}|${post.title}".lowercase(Locale.US)),
                    simHash64 = SimHash64.computeFingerprint("${post.title} ${post.description}"),
                    inboundLinkCount = 2,
                    adSpamDensity = 0.0,
                    loadTimeMs = 150L,
                    crawledAt = now
                )
                indexCrawledPageTokens(postEntity)
                dao?.upsertPage(postEntity)
                indexedPostsCount++

                val postTokens = "${post.title} $domainHost $categoryHint ${aiMeta.extractedKeywords.joinToString(" ")}"
                    .lowercase(Locale.US)
                    .split(Regex("[^a-z0-9]+"))
                    .filter { it.length >= 2 }
                    .distinct()
                post.imageUrls.forEachIndexed { idx, imgUrl ->
                    if (inMemoryCrawledImages.size < 15_000) {
                        val key = imgUrl.lowercase(Locale.US)
                        inMemoryCrawledImages[key] = ImageSearchResult(
                            id = "rss_post_img_${imgUrl.hashCode()}_$idx",
                            title = post.title.take(120),
                            imageUrl = imgUrl,
                            thumbnailUrl = imgUrl,
                            sourcePageUrl = post.url,
                            domain = domainHost,
                            width = 960,
                            height = 640,
                            mimeType = "image/jpeg",
                            authorOrLicense = if (categoryHint.isNotBlank()) "Live Post • $domainHost ($categoryHint)" else "Live Post • $domainHost",
                            sourceNode = domainHost,
                            score = 93.5 - idx
                        )
                        postTokens.forEach { t ->
                            crawledImageTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                        }
                    }
                }
                post.videoUrls.forEachIndexed { idx, vidUrl ->
                    if (inMemoryCrawledVideos.size < 8_000) {
                        val key = vidUrl.lowercase(Locale.US)
                        val ytId = Regex("""v=([A-Za-z0-9_-]{11})""").find(vidUrl)?.groupValues?.getOrNull(1)
                        val thumb = ytId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                            ?: post.imageUrls.firstOrNull().orEmpty()
                        inMemoryCrawledVideos[key] = VideoSearchResult(
                            id = "rss_post_vid_${vidUrl.hashCode()}_$idx",
                            title = post.title.take(120),
                            description = post.description.ifBlank { "Video post from $domainHost" }.take(220),
                            thumbnailUrl = thumb,
                            videoPageUrl = if (ytId != null) vidUrl else post.url,
                            directStreamUrl = if (vidUrl.endsWith(".mp4", true) || vidUrl.endsWith(".m3u8", true)) vidUrl else null,
                            creator = "$domainHost (Live Post)",
                            durationOrFormat = if (ytId != null) "YouTube Video" else "Embedded Video",
                            viewsOrDownloads = "Indexed Post",
                            publishedDate = post.publishedHint.ifBlank { "Live" },
                            sourceNode = if (ytId != null) "youtube.com" else domainHost,
                            score = 92.0 - idx
                        )
                        postTokens.forEach { t ->
                            crawledVideoTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                        }
                    }
                }

                roomDocs.add(
                    IndexedDocumentEntity(
                        url = post.url,
                        title = aiMeta.bestTitle,
                        domain = postEntity.domainHost,
                        snippet = aiMeta.bestMetaDescription.ifBlank { post.description.take(240) },
                        keywords = (listOfNotNull(categoryHint.takeIf { it.isNotBlank() }) + aiMeta.extractedKeywords.take(6)).joinToString(", "),
                        category = "WEBSITE",
                        sourceNode = if (categoryHint.isNotBlank()) "Live Post • $categoryHint" else "Piva 24/7 Post Indexer",
                        domainAuthority = curatedDa,
                        thumbnailUrl = post.imageUrls.firstOrNull()
                    )
                )
            }
            if (roomDocs.isNotEmpty()) {
                appContext?.let { ctx ->
                    runCatching { SearchIndexDatabase.getInstance(ctx).searchIndexDao().upsertDocuments(roomDocs) }
                }
            }
            break
        }

        // 2. Discover & parse ALL XML Sitemaps (robots.txt Sitemap:, sitemap.xml, sitemap_index.xml,
        //    news-sitemap.xml, wp-sitemap.xml, post-sitemap.xml, image-sitemap.xml, video-sitemap.xml)
        val sitemapCandidates = (
            policy.sitemapUrls + listOf(
                "https://$domainHost/sitemap.xml",
                "https://$domainHost/sitemap_index.xml",
                "https://$domainHost/news-sitemap.xml",
                "https://$domainHost/sitemap-news.xml",
                "https://$domainHost/wp-sitemap.xml",
                "https://$domainHost/post-sitemap.xml",
                "https://$domainHost/sitemap-posts.xml",
                "https://$domainHost/video-sitemap.xml",
                "https://$domainHost/image-sitemap.xml"
            )
            ).distinct().take(7)

        for (smUrl in sitemapCandidates) {
            val smXml = fetchXmlTextFast(smUrl) ?: continue
            val (childSitemaps, directEntries) = parseDetailedSitemapXml(smXml, maxEntries = 55)
            val allEntries = mutableListOf<ParsedSitemapEntry>()
            allEntries.addAll(directEntries)

            if (childSitemaps.isNotEmpty()) {
                for (childUrl in childSitemaps.take(4)) {
                    val childXml = fetchXmlTextFast(childUrl) ?: continue
                    val (_, childEntries) = parseDetailedSitemapXml(childXml, maxEntries = 30)
                    allEntries.addAll(childEntries)
                    if (allEntries.size >= 60) break
                }
            }
            if (allEntries.isEmpty()) continue

            val uniqueEntries = allEntries.distinctBy { it.url.lowercase(Locale.US) }.take(60)
            var queuedFromSitemap = 0
            val sitemapRoomDocs = mutableListOf<IndexedDocumentEntity>()

            for (entry in uniqueEntries) {
                val normPost = normalizeUrl(entry.url) ?: continue
                val postHost = extractHost(normPost).ifBlank { domainHost }
                val entryTitle = entry.titleHint.ifBlank { humanizeUrlSlug(normPost) }
                val entryTokens = "$entryTitle ${entry.descriptionHint} $postHost $categoryHint"
                    .lowercase(Locale.US)
                    .split(Regex("[^a-z0-9]+"))
                    .filter { it.length >= 2 }
                    .distinct()

                // Immediately index <image:image> assets from Google Image Sitemaps
                entry.images.forEachIndexed { idx, (imgUrl, caption) ->
                    if (inMemoryCrawledImages.size < 15_000) {
                        val key = imgUrl.lowercase(Locale.US)
                        val imgTitle = caption.ifBlank { entryTitle.ifBlank { "$postHost Visual Asset" } }.take(120)
                        inMemoryCrawledImages[key] = ImageSearchResult(
                            id = "sitemap_img_${imgUrl.hashCode()}_$idx",
                            title = imgTitle,
                            imageUrl = imgUrl,
                            thumbnailUrl = imgUrl,
                            sourcePageUrl = normPost,
                            domain = postHost,
                            width = 1024,
                            height = 680,
                            mimeType = "image/jpeg",
                            authorOrLicense = if (categoryHint.isNotBlank()) "Sitemap Asset • $postHost ($categoryHint)" else "Sitemap Asset • $postHost",
                            sourceNode = postHost,
                            score = 94.0 - idx
                        )
                        entryTokens.forEach { t ->
                            crawledImageTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                        }
                    }
                }

                // Immediately index <video:video> assets from Google Video Sitemaps
                entry.videos.forEachIndexed { idx, vid ->
                    if (inMemoryCrawledVideos.size < 8_000) {
                        val key = vid.contentOrPlayerUrl.lowercase(Locale.US)
                        inMemoryCrawledVideos[key] = VideoSearchResult(
                            id = "sitemap_vid_${key.hashCode()}_$idx",
                            title = vid.title.ifBlank { entryTitle }.take(120),
                            description = vid.description.ifBlank { "Video from $postHost ($categoryHint)" }.take(220),
                            thumbnailUrl = vid.thumbnailUrl,
                            videoPageUrl = normPost,
                            directStreamUrl = vid.contentOrPlayerUrl.takeIf { it.endsWith(".mp4", true) || it.endsWith(".m3u8", true) },
                            creator = "$postHost ($categoryHint)".trim(),
                            durationOrFormat = "Sitemap Video",
                            viewsOrDownloads = "Indexed Media",
                            publishedDate = if (isPublishedTodayHint(entry.lastMod)) "Today" else entry.lastMod.ifBlank { "Live" },
                            sourceNode = postHost,
                            score = 93.5 - idx
                        )
                        entryTokens.forEach { t ->
                            crawledVideoTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                        }
                    }
                }

                // Index sitemap post entry immediately into in-memory & Room index while also queuing full HTML crawl
                val isTodayPost = isPublishedTodayHint(entry.lastMod)
                if (entryTitle.length >= 6 && !inMemoryPages.containsKey(normPost)) {
                    val desc = entry.descriptionHint.ifBlank {
                        if (categoryHint.isNotBlank()) "$entryTitle — indexed page from $postHost ($categoryHint)."
                        else "$entryTitle — indexed post from $postHost."
                    }
                    val sitemapPage = CrawledPageEntity(
                        url = normPost,
                        canonicalUrl = normPost,
                        domainHost = postHost,
                        title = entryTitle,
                        metaDescription = desc.take(260),
                        bodyText = desc,
                        headingsH1H3 = categoryHint,
                        publishedAt = now,
                        modifiedAt = now,
                        language = "en",
                        schemaEntitiesJson = when {
                            isTodayPost && entry.videos.isNotEmpty() -> "TodayPost,VideoObject"
                            isTodayPost -> "TodayPost,Article"
                            entry.videos.isNotEmpty() -> "VideoObject"
                            else -> "WebPage"
                        },
                        contentHashSha256 = sha256Hex("$normPost|$entryTitle".lowercase(Locale.US)),
                        simHash64 = SimHash64.computeFingerprint("$entryTitle $desc"),
                        inboundLinkCount = if (isTodayPost) 2 else 1,
                        adSpamDensity = 0.0,
                        loadTimeMs = 100L,
                        crawledAt = now
                    )
                    indexCrawledPageTokens(sitemapPage)
                    indexedPostsCount++
                    sitemapRoomDocs.add(
                        IndexedDocumentEntity(
                            url = normPost,
                            title = entryTitle,
                            domain = postHost,
                            snippet = desc.take(240),
                            keywords = listOfNotNull(categoryHint.takeIf { it.isNotBlank() }, postHost).joinToString(", "),
                            category = "WEBSITE",
                            sourceNode = if (categoryHint.isNotBlank()) "Sitemap Post • $categoryHint" else "Sitemap Post Indexer",
                            domainAuthority = curatedDa,
                            thumbnailUrl = entry.images.firstOrNull()?.first ?: entry.videos.firstOrNull()?.thumbnailUrl?.takeIf { it.startsWith("http") }
                        )
                    )
                }

                if (queuedFromSitemap < 32 && !inMemoryQueue.containsKey(normPost) && inMemoryQueue.size < 25_000) {
                    val postTask = CrawlQueueEntity(
                        url = normPost,
                        priorityScore = (curatedDa * 93.0).coerceIn(74.0, 95.0),
                        domainHost = postHost,
                        lastCrawledAt = 0L,
                        nextCrawlAt = now + (queuedFromSitemap * 900L),
                        status = "pending",
                        retryCount = 0,
                        recrawlIntervalHours = computeRecrawlIntervalHours(postHost)
                    )
                    inMemoryQueue[normPost] = postTask
                    dao?.upsertCrawlQueueItem(postTask)
                    queuedFromSitemap++
                }
            }
            if (sitemapRoomDocs.isNotEmpty()) {
                appContext?.let { ctx ->
                    runCatching { SearchIndexDatabase.getInstance(ctx).searchIndexDao().upsertDocuments(sitemapRoomDocs) }
                }
            }
            if (queuedFromSitemap > 0 || sitemapRoomDocs.isNotEmpty()) {
                appendLog("Sitemap Indexer: ${sitemapRoomDocs.size} posts & $queuedFromSitemap deep URLs queued from $domainHost")
                break
            }
        }

        // 3. Modern Discovery Fallbacks when RSS/Sitemaps yielded sparse posts:
        //    (a) WordPress REST API (/wp-json/wp/v2/posts?_embed), (b) JSON Feed 1.1 (/feed.json),
        //    (c) AI-native /llms.txt site map, (d) Internet Archive Global Wayback CDX post URL index
        if (indexedPostsCount < 4) {
            val modernPosts = mutableListOf<ParsedFeedPost>()
            val wpJson = fetchXmlTextFast("https://$domainHost/wp-json/wp/v2/posts?_embed&per_page=15")
            if (wpJson != null) modernPosts.addAll(parseWordPressRestPosts(wpJson, maxPosts = 15))
            if (modernPosts.isEmpty()) {
                val jfJson = fetchXmlTextFast("https://$domainHost/feed.json")
                    ?: fetchXmlTextFast("https://$domainHost/index.json")
                if (jfJson != null) modernPosts.addAll(parseJsonFeedPosts(jfJson, maxPosts = 15))
            }
            for (post in modernPosts.distinctBy { it.url.lowercase(Locale.US) }) {
                if (inMemoryPages.containsKey(post.url)) continue
                val entity = CrawledPageEntity(
                    url = post.url,
                    canonicalUrl = post.url,
                    domainHost = extractHost(post.url).ifBlank { domainHost },
                    title = post.title,
                    metaDescription = post.description.take(260),
                    bodyText = post.description,
                    headingsH1H3 = categoryHint,
                    publishedAt = now,
                    modifiedAt = now,
                    language = "en",
                    schemaEntitiesJson = "ModernApiPost,Article",
                    contentHashSha256 = sha256Hex("${post.url}|${post.title}".lowercase(Locale.US)),
                    simHash64 = SimHash64.computeFingerprint("${post.title} ${post.description}"),
                    inboundLinkCount = 2,
                    adSpamDensity = 0.0,
                    loadTimeMs = 120L,
                    crawledAt = now
                )
                indexCrawledPageTokens(entity)
                dao?.upsertPage(entity)
                indexedPostsCount++
                val postTokens = "${post.title} $domainHost $categoryHint".lowercase(Locale.US)
                    .split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.distinct()
                post.imageUrls.forEachIndexed { idx, imgUrl ->
                    if (inMemoryCrawledImages.size < 15_000) {
                        val key = imgUrl.lowercase(Locale.US)
                        inMemoryCrawledImages[key] = ImageSearchResult(
                            id = "modern_post_img_${imgUrl.hashCode()}_$idx",
                            title = post.title.take(120),
                            imageUrl = imgUrl,
                            thumbnailUrl = imgUrl,
                            sourcePageUrl = post.url,
                            domain = domainHost,
                            width = 1024,
                            height = 680,
                            mimeType = "image/jpeg",
                            authorOrLicense = "Modern API Post • $domainHost",
                            sourceNode = domainHost,
                            score = 94.0 - idx
                        )
                        postTokens.forEach { t ->
                            crawledImageTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                        }
                    }
                }
            }

            // (c) /llms.txt AI-native site map discovery
            val llmsText = fetchXmlTextFast("https://$domainHost/llms.txt")
            if (llmsText != null) {
                val llmsLinks = parseLlmsTxtLinks(llmsText, "https://$domainHost", maxLinks = 25)
                for ((lUrl, lTitle, lDesc) in llmsLinks) {
                    if (!inMemoryPages.containsKey(lUrl)) {
                        val entity = CrawledPageEntity(
                            url = lUrl,
                            canonicalUrl = lUrl,
                            domainHost = extractHost(lUrl).ifBlank { domainHost },
                            title = lTitle,
                            metaDescription = lDesc.ifBlank { "$lTitle — $domainHost" }.take(260),
                            bodyText = lDesc.ifBlank { lTitle },
                            headingsH1H3 = categoryHint,
                            publishedAt = now,
                            modifiedAt = now,
                            language = "en",
                            schemaEntitiesJson = "LlmsTxtPost",
                            contentHashSha256 = sha256Hex("$lUrl|$lTitle".lowercase(Locale.US)),
                            simHash64 = SimHash64.computeFingerprint("$lTitle $lDesc"),
                            inboundLinkCount = 2,
                            adSpamDensity = 0.0,
                            loadTimeMs = 100L,
                            crawledAt = now
                        )
                        indexCrawledPageTokens(entity)
                        indexedPostsCount++
                    }
                    if (!inMemoryQueue.containsKey(lUrl) && inMemoryQueue.size < 25_000) {
                        val task = CrawlQueueEntity(
                            url = lUrl,
                            priorityScore = (curatedDa * 92.0).coerceIn(74.0, 94.0),
                            domainHost = extractHost(lUrl).ifBlank { domainHost },
                            lastCrawledAt = 0L,
                            nextCrawlAt = now + 1200L,
                            status = "pending",
                            retryCount = 0,
                            recrawlIntervalHours = computeRecrawlIntervalHours(domainHost)
                        )
                        inMemoryQueue[lUrl] = task
                    }
                }
            }

            // (d) Wayback Global CDX Index fallback when a site blocks direct sitemap/API probing
            if (indexedPostsCount == 0) {
                val cdxJson = fetchXmlTextFast(
                    "https://web.archive.org/cdx/search/cdx?url=$domainHost/*&output=json&filter=statuscode:200&filter=mimetype:text/html&collapse=urlkey&limit=18"
                )
                if (cdxJson != null) {
                    val cdxUrls = parseWaybackCdxPostUrls(cdxJson, maxUrls = 15)
                    cdxUrls.forEachIndexed { idx, postUrl ->
                        if (!inMemoryQueue.containsKey(postUrl) && inMemoryQueue.size < 25_000) {
                            val task = CrawlQueueEntity(
                                url = postUrl,
                                priorityScore = (curatedDa * 88.0).coerceIn(72.0, 92.0),
                                domainHost = extractHost(postUrl).ifBlank { domainHost },
                                lastCrawledAt = 0L,
                                nextCrawlAt = now + (idx * 1000L),
                                status = "pending",
                                retryCount = 0,
                                recrawlIntervalHours = computeRecrawlIntervalHours(domainHost)
                            )
                            inMemoryQueue[postUrl] = task
                            dao?.upsertCrawlQueueItem(task)
                        }
                    }
                    if (cdxUrls.isNotEmpty()) {
                        appendLog("Wayback CDX Global Discovery: queued ${cdxUrls.size} deep post pages from $domainHost")
                    }
                }
            }
        }
        return indexedPostsCount
    }

    private fun readBoundedStreamBytes(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(minOf(maxBytes, 32_768))
        val buf = ByteArray(8_192)
        var total = 0
        while (total < maxBytes) {
            val remaining = maxBytes - total
            val read = input.read(buf, 0, minOf(buf.size, remaining))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun fetchXmlTextFast(url: String): String? = runCatching {
        if (com.example.ui.SafeWebViewSupport.isLiveBrowserActive()) return null
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.5")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val stream = resp.body?.byteStream() ?: return@use null
            val bytes = readBoundedStreamBytes(stream, maxBytes = 160_000)
            if (bytes.isEmpty()) return@use null
            val isGzip = url.endsWith(".gz", ignoreCase = true) ||
                resp.header("Content-Type").orEmpty().contains("gzip", ignoreCase = true) ||
                (bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte())
            val text = if (isGzip) {
                GZIPInputStream(ByteArrayInputStream(bytes)).use { gz ->
                    String(readBoundedStreamBytes(gz, maxBytes = 160_000), Charsets.UTF_8)
                }
            } else {
                String(bytes, Charsets.UTF_8)
            }
            text.take(160_000)
        }
    }.getOrNull()

    private val liveListedSiteDiscoveryCache =
        ConcurrentHashMap<String, Pair<Long, Triple<List<WebsiteSearchResult>, List<ImageSearchResult>, List<VideoSearchResult>>>>()

    /**
     * Fast, cached on-demand live post, image & video discovery from the top matching sites in the
     * user's 315-category Master Directory & 55,000+ Global Sites during a search — probes BOTH
     * RSS/Atom feeds AND XML Sitemaps (with Google Image & Video Sitemap extensions).
     */
    suspend fun discoverLivePostsFromMatchingListedSites(
        rawQuery: String,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        maxSitesToProbe: Int = 5
    ): Triple<List<WebsiteSearchResult>, List<ImageSearchResult>, List<VideoSearchResult>> = withContext(Dispatchers.IO) {
        val cacheKey = "${rawQuery.trim().lowercase(Locale.US)}|${regionFilter.name}"
        val now = System.currentTimeMillis()
        liveListedSiteDiscoveryCache[cacheKey]?.let { (ts, cached) ->
            if (now - ts < 10 * 60_000L) return@withContext cached
        }

        val expanded = PivaOpenSourceAiSearchEngine.expandQueryForHighRecall(rawQuery)
        val qTokens = (expanded.coreTerms + expanded.semanticExpansionTerms.take(3)).distinct()
        if (qTokens.isEmpty()) return@withContext Triple(emptyList(), emptyList(), emptyList())

        val matchedMaster = PivaMasterDirectoryEngine.searchDirectory(rawQuery, regionFilter, maxResults = 8)
            .map { Triple(it.domain, it.url, it.categoryName) }
        val matchedGlobal = PivaGlobalTopSitesRegistry.searchIndexedSites(rawQuery, regionFilter, maxResults = 4)
            .map { Triple(it.domain, it.url, it.category) }
        val targets = (matchedMaster + matchedGlobal)
            .distinctBy { it.first.lowercase(Locale.US) }
            .filter { (dom, _, _) ->
                !dom.contains("wikipedia.org") && !dom.contains("youtube.com") && !dom.contains("facebook.com")
            }
            .take(maxSitesToProbe)

        if (targets.isEmpty()) return@withContext Triple(emptyList(), emptyList(), emptyList())

        val discoveredWebs = java.util.Collections.synchronizedList(mutableListOf<WebsiteSearchResult>())
        val discoveredImgs = java.util.Collections.synchronizedList(mutableListOf<ImageSearchResult>())
        val discoveredVids = java.util.Collections.synchronizedList(mutableListOf<VideoSearchResult>())

        coroutineScope {
            targets.map { (domain, siteUrl, catName) ->
                async {
                    var foundPostsForSite = false
                    // 1. Try RSS/Atom feeds first (fastest full-post metadata + media across news, blogs, science & docs)
                    val feedCandidates = listOf(
                        "https://$domain/feed",
                        "https://$domain/rss.xml",
                        "https://$domain/atom.xml",
                        "https://$domain/rss"
                    )
                    for (feedUrl in feedCandidates) {
                        val xml = fetchXmlTextFast(feedUrl) ?: continue
                        val posts = parseRssOrAtomFeedPosts(xml, maxPosts = 14)
                        if (posts.isEmpty()) continue
                        foundPostsForSite = true
                        for (post in posts) {
                            val combined = "${post.title} ${post.description} $domain $catName".lowercase(Locale.US)
                            val tokenHits = qTokens.count { combined.contains(it) }
                            if (tokenHits == 0) continue
                            indexCrawledPageTokens(
                                CrawledPageEntity(
                                    url = post.url,
                                    canonicalUrl = normalizeUrl(post.url) ?: post.url,
                                    domainHost = domain,
                                    title = post.title,
                                    metaDescription = post.description.take(280),
                                    bodyText = post.description.take(2400),
                                    headingsH1H3 = catName,
                                    publishedAt = System.currentTimeMillis(),
                                    crawledAt = System.currentTimeMillis()
                                )
                            )
                            val bm = Bm25RankingEngine.scoreDocument(
                                rawQuery = rawQuery,
                                title = post.title,
                                snippet = post.description,
                                urlOrDomain = post.url,
                                keywords = "$catName $domain live post",
                                baseDomainAuthority = 0.91,
                                nodeWeight = 1.24
                            )
                            discoveredWebs.add(
                                WebsiteSearchResult(
                                    id = "listed_post_${post.url.hashCode()}",
                                    title = post.title,
                                    url = post.url,
                                    domain = domain,
                                    snippet = post.description.ifBlank { "Live article from $domain ($catName)" },
                                    sourceNode = "Listed Site Live Post ($catName)",
                                    faviconUrl = "https://$domain/favicon.ico",
                                    thumbnailUrl = post.imageUrls.firstOrNull(),
                                    publishedHint = post.publishedHint.ifBlank { "Live Post" },
                                    tags = listOf("Live Post", "Meta Verified", catName).distinct().take(4),
                                    score = bm
                                )
                            )
                            post.imageUrls.take(3).forEachIndexed { i, imgUrl ->
                                discoveredImgs.add(
                                    ImageSearchResult(
                                        id = "listed_post_img_${imgUrl.hashCode()}_$i",
                                        title = post.title,
                                        imageUrl = imgUrl,
                                        thumbnailUrl = imgUrl,
                                        sourcePageUrl = post.url,
                                        domain = domain,
                                        width = 960,
                                        height = 640,
                                        mimeType = "image/jpeg",
                                        authorOrLicense = "Live Post • $domain ($catName)",
                                        sourceNode = domain,
                                        score = 93.0 + tokenHits * 3.0 - i
                                    )
                                )
                            }
                            post.videoUrls.take(2).forEachIndexed { i, vidUrl ->
                                val ytId = Regex("""v=([A-Za-z0-9_-]{11})""").find(vidUrl)?.groupValues?.getOrNull(1)
                                discoveredVids.add(
                                    VideoSearchResult(
                                        id = "listed_post_vid_${vidUrl.hashCode()}_$i",
                                        title = post.title,
                                        description = post.description.take(220),
                                        thumbnailUrl = ytId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                                            ?: post.imageUrls.firstOrNull().orEmpty(),
                                        videoPageUrl = if (ytId != null) vidUrl else post.url,
                                        directStreamUrl = if (vidUrl.endsWith(".mp4", true)) vidUrl else null,
                                        creator = "$domain ($catName)",
                                        durationOrFormat = if (ytId != null) "YouTube Video" else "Embedded Video",
                                        viewsOrDownloads = "Listed Site Post",
                                        publishedDate = post.publishedHint.ifBlank { "Live" },
                                        sourceNode = if (ytId != null) "youtube.com" else domain,
                                        score = 92.0 + tokenHits * 2.5 - i
                                    )
                                )
                            }
                        }
                        break
                    }

                    // 2. Also probe XML Sitemaps (sitemap.xml, sitemap_index.xml, post-sitemap.xml, news-sitemap.xml)
                    //    and immediately read real <title>, <meta name="description">, og:image & body passages of matching posts!
                    if (!foundPostsForSite || discoveredWebs.size < 4) {
                        val smXml = fetchXmlTextFast("https://$domain/sitemap.xml")
                            ?: fetchXmlTextFast("https://$domain/sitemap_index.xml")
                            ?: fetchXmlTextFast("https://$domain/post-sitemap.xml")
                            ?: fetchXmlTextFast("https://$domain/news-sitemap.xml")
                        if (smXml != null) {
                            val (children, direct) = parseDetailedSitemapXml(smXml, maxEntries = 24)
                            val entries = if (direct.isNotEmpty()) {
                                direct
                            } else if (children.isNotEmpty()) {
                                children.take(2).flatMap { childUrl ->
                                    fetchXmlTextFast(childUrl)?.let { parseDetailedSitemapXml(it, maxEntries = 18).second }.orEmpty()
                                }
                            } else {
                                emptyList()
                            }
                            var liveReadCount = 0
                            for (entry in entries) {
                                val combined = "${entry.titleHint} ${entry.descriptionHint} ${entry.url} $domain $catName".lowercase(Locale.US)
                                val tokenHits = qTokens.count { combined.contains(it) }
                                if (tokenHits == 0) continue

                                var resolvedTitle = entry.titleHint.ifBlank { humanizeUrlSlug(entry.url).ifBlank { "$domain — $catName" } }
                                var resolvedDesc = entry.descriptionHint.trim()
                                var resolvedThumb = entry.images.firstOrNull()?.first
                                var wasLiveRead = false

                                // Live-read the actual sitemap post HTML to extract real <meta name="description">, body text & embedded media!
                                if (resolvedDesc.length < 55 && liveReadCount < 3) {
                                    liveReadCount++
                                    val fetchedHtml = withTimeoutOrNull(750L) {
                                        runCatching { fetchWithBackoff(entry.url) }.getOrNull()
                                    }
                                    if (fetchedHtml != null) {
                                        val (rawHtml, elapsedMs) = fetchedHtml
                                        val extracted = extractCleanContentFromHtml(entry.url, rawHtml, elapsedMs)
                                        wasLiveRead = true
                                        if (extracted.title.length >= 6 &&
                                            !com.example.data.remote.PivaLiveWebSearchCrawler.isBotWallOrGenericTitle(extracted.title)
                                        ) {
                                            resolvedTitle = extracted.title
                                        }
                                        val bestText = extracted.metaDescription.ifBlank { extracted.bodyText.take(280) }.trim()
                                        if (bestText.length >= 42) {
                                            resolvedDesc = bestText.take(280)
                                        }
                                        // Extract og:image / embedded images & videos right from the crawled sitemap post!
                                        val ogImg = Regex(
                                            """<meta\b[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""",
                                            RegexOption.IGNORE_CASE
                                        ).find(rawHtml)?.groupValues?.getOrNull(1)?.takeIf { it.startsWith("http") }
                                        if (resolvedThumb.isNullOrBlank() && ogImg != null) {
                                            resolvedThumb = ogImg
                                        }
                                        runCatching {
                                            extractAndIndexMediaFromHtml(
                                                pageUrl = extracted.canonicalUrl,
                                                title = resolvedTitle,
                                                domainHost = domain,
                                                rawHtml = rawHtml,
                                                categoryHint = catName
                                            )
                                        }
                                        val crawledEntity = CrawledPageEntity(
                                            url = extracted.requestedUrl,
                                            canonicalUrl = extracted.canonicalUrl,
                                            domainHost = extracted.domainHost.ifBlank { domain },
                                            title = resolvedTitle,
                                            metaDescription = extracted.metaDescription.ifBlank { resolvedDesc },
                                            bodyText = extracted.bodyText,
                                            headingsH1H3 = extracted.headingsH1H3.joinToString(" | "),
                                            publishedAt = extracted.publishedAtMs,
                                            modifiedAt = extracted.modifiedAtMs,
                                            language = extracted.language,
                                            contentHashSha256 = extracted.contentHashSha256,
                                            simHash64 = extracted.simHash64,
                                            adSpamDensity = extracted.adSpamDensity,
                                            loadTimeMs = extracted.loadTimeMs
                                        )
                                        indexCrawledPageTokens(crawledEntity)
                                    } else {
                                        val headMeta = withTimeoutOrNull(450L) {
                                            runCatching {
                                                com.example.data.remote.PivaLiveWebSearchCrawler.fetchHeadMetadataFast(entry.url)
                                            }.getOrNull()
                                        }
                                        if (headMeta != null) {
                                            wasLiveRead = true
                                            if (headMeta.title.length >= 6 &&
                                                !com.example.data.remote.PivaLiveWebSearchCrawler.isBotWallOrGenericTitle(headMeta.title)
                                            ) {
                                                resolvedTitle = headMeta.title
                                            }
                                            if (headMeta.metaDescription.length >= 42) {
                                                resolvedDesc = headMeta.metaDescription.take(280)
                                            }
                                            if (resolvedThumb.isNullOrBlank() && !headMeta.ogImageUrl.isNullOrBlank()) {
                                                resolvedThumb = headMeta.ogImageUrl
                                            }
                                        }
                                    }
                                }

                                val finalSnippet = resolvedDesc.ifBlank { "$resolvedTitle — article on $domain ($catName)." }
                                val bm = Bm25RankingEngine.scoreDocument(
                                    rawQuery = rawQuery,
                                    title = resolvedTitle,
                                    snippet = finalSnippet,
                                    urlOrDomain = entry.url,
                                    keywords = "$catName $domain sitemap post",
                                    baseDomainAuthority = 0.91,
                                    nodeWeight = if (wasLiveRead) 1.28 else 1.20
                                )
                                discoveredWebs.add(
                                    WebsiteSearchResult(
                                        id = "listed_sm_${entry.url.hashCode()}",
                                        title = resolvedTitle,
                                        url = entry.url,
                                        domain = domain,
                                        snippet = finalSnippet,
                                        sourceNode = "Listed Site Live Post ($catName)",
                                        faviconUrl = "https://$domain/favicon.ico",
                                        thumbnailUrl = resolvedThumb,
                                        publishedHint = entry.lastMod.ifBlank { "Sitemap" },
                                        tags = buildList {
                                            add("Sitemap Post")
                                            if (wasLiveRead) {
                                                add("Live Crawled")
                                                add("Meta Verified")
                                            }
                                            add(catName)
                                        }.distinct().take(4),
                                        score = bm
                                    )
                                )
                                val title = resolvedTitle
                                entry.images.take(2).forEachIndexed { idx, (imgUrl, cap) ->
                                    discoveredImgs.add(
                                        ImageSearchResult(
                                            id = "listed_sm_img_${imgUrl.hashCode()}_$idx",
                                            title = cap.ifBlank { title },
                                            imageUrl = imgUrl,
                                            thumbnailUrl = imgUrl,
                                            sourcePageUrl = entry.url,
                                            domain = domain,
                                            width = 1024,
                                            height = 680,
                                            mimeType = "image/jpeg",
                                            authorOrLicense = "Sitemap Media • $domain ($catName)",
                                            sourceNode = domain,
                                            score = 93.0 + tokenHits * 2.5 - idx
                                        )
                                    )
                                }
                                entry.videos.take(2).forEachIndexed { idx, vid ->
                                    discoveredVids.add(
                                        VideoSearchResult(
                                            id = "listed_sm_vid_${vid.contentOrPlayerUrl.hashCode()}_$idx",
                                            title = vid.title.ifBlank { title },
                                            description = vid.description.take(220),
                                            thumbnailUrl = vid.thumbnailUrl,
                                            videoPageUrl = entry.url,
                                            directStreamUrl = vid.contentOrPlayerUrl.takeIf { it.endsWith(".mp4", true) },
                                            creator = "$domain ($catName)",
                                            durationOrFormat = "Sitemap Video",
                                            viewsOrDownloads = "Listed Site Media",
                                            publishedDate = entry.lastMod.ifBlank { "Live" },
                                            sourceNode = domain,
                                            score = 92.0 + tokenHits * 2.5 - idx
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 3. Modern Discovery Probe (WordPress REST /wp-json/wp/v2/posts + /llms.txt) when RSS & Sitemaps yielded sparse matches
                    if (!foundPostsForSite) {
                        val wpJson = fetchXmlTextFast("https://$domain/wp-json/wp/v2/posts?_embed&per_page=10&search=${java.net.URLEncoder.encode(rawQuery.take(40), "UTF-8")}")
                        val wpPosts = if (wpJson != null) parseWordPressRestPosts(wpJson, maxPosts = 10) else emptyList()
                        for (post in wpPosts) {
                            val combined = "${post.title} ${post.description} $domain $catName".lowercase(Locale.US)
                            val tokenHits = qTokens.count { combined.contains(it) }
                            if (tokenHits == 0) continue
                            foundPostsForSite = true
                            indexCrawledPageTokens(
                                CrawledPageEntity(
                                    url = post.url,
                                    canonicalUrl = normalizeUrl(post.url) ?: post.url,
                                    domainHost = domain,
                                    title = post.title,
                                    metaDescription = post.description.take(280),
                                    bodyText = post.description.take(2400),
                                    headingsH1H3 = catName,
                                    publishedAt = System.currentTimeMillis(),
                                    crawledAt = System.currentTimeMillis()
                                )
                            )
                            val bm = Bm25RankingEngine.scoreDocument(
                                rawQuery = rawQuery,
                                title = post.title,
                                snippet = post.description,
                                urlOrDomain = post.url,
                                keywords = "$catName $domain wp-json post",
                                baseDomainAuthority = 0.91,
                                nodeWeight = 1.25
                            )
                            discoveredWebs.add(
                                WebsiteSearchResult(
                                    id = "listed_wp_${post.url.hashCode()}",
                                    title = post.title,
                                    url = post.url,
                                    domain = domain,
                                    snippet = post.description.ifBlank { "Live post from $domain ($catName)" },
                                    sourceNode = "Listed Site WP-JSON ($catName)",
                                    faviconUrl = "https://$domain/favicon.ico",
                                    thumbnailUrl = post.imageUrls.firstOrNull(),
                                    publishedHint = post.publishedHint.ifBlank { "Live Post" },
                                    tags = listOf("Live Post", "WP-JSON", catName).distinct().take(4),
                                    score = bm
                                )
                            )
                            post.imageUrls.take(3).forEachIndexed { idx, imgUrl ->
                                discoveredImgs.add(
                                    ImageSearchResult(
                                        id = "listed_wp_img_${imgUrl.hashCode()}_$idx",
                                        title = post.title,
                                        imageUrl = imgUrl,
                                        thumbnailUrl = imgUrl,
                                        sourcePageUrl = post.url,
                                        domain = domain,
                                        width = 1024,
                                        height = 680,
                                        mimeType = "image/jpeg",
                                        authorOrLicense = "Live WP-JSON Post • $domain ($catName)",
                                        sourceNode = domain,
                                        score = 93.5 + tokenHits * 3.0 - idx
                                    )
                                )
                            }
                        }
                    }

                    // 4. Universal Full-Page Live Crawl Fallback across ALL 650 categories:
                    //    When RSS, XML sitemaps, and WP-JSON don't expose matching posts, directly crawl the
                    //    authoritative site page to harvest full clean text, headings, meta, images & videos.
                    if (!foundPostsForSite && siteUrl.startsWith("http")) {
                        val snap = com.example.data.remote.PivaLiveWebSearchCrawler.crawlSingleUrlForLiveSnapshot(
                            rawUrl = siteUrl,
                            rawQuery = rawQuery,
                            timeoutMs = 1150L
                        )
                        if (snap != null && (snap.fullCleanText.length >= 120 || snap.metaDescription.length >= 42)) {
                            val combined = "${snap.title} ${snap.metaDescription} ${snap.bestQueryPassage} ${snap.fullCleanText.take(1600)} $domain $catName".lowercase(Locale.US)
                            val tokenHits = qTokens.count { combined.contains(it) }
                            if (tokenHits > 0) {
                                val snippetText = snap.bestQueryPassage
                                    .ifBlank { snap.metaDescription }
                                    .ifBlank { snap.fullCleanText.take(280) }
                                    .take(280)
                                val bm = Bm25RankingEngine.scoreDocument(
                                    rawQuery = rawQuery,
                                    title = snap.title,
                                    snippet = snippetText,
                                    urlOrDomain = snap.canonicalUrl,
                                    keywords = "$catName $domain ${snap.headings.take(5).joinToString(" ")}",
                                    baseDomainAuthority = 0.93,
                                    nodeWeight = 1.28
                                )
                                discoveredWebs.add(
                                    WebsiteSearchResult(
                                        id = "listed_fullcrawl_${snap.canonicalUrl.hashCode()}",
                                        title = snap.title.ifBlank { "$domain — $catName" },
                                        url = snap.canonicalUrl,
                                        domain = domain,
                                        snippet = snippetText,
                                        sourceNode = "Listed Site Live Post ($catName)",
                                        faviconUrl = "https://$domain/favicon.ico",
                                        thumbnailUrl = snap.ogImageUrl ?: snap.inlineImageUrls.firstOrNull(),
                                        publishedHint = snap.publishedHint ?: "Live Crawled",
                                        tags = listOf("Live Crawled", "Title+Meta Indexed", catName).distinct().take(4),
                                        score = bm
                                    )
                                )
                                (listOfNotNull(snap.ogImageUrl) + snap.inlineImageUrls).distinct().take(3).forEachIndexed { idx, imgUrl ->
                                    discoveredImgs.add(
                                        ImageSearchResult(
                                            id = "listed_fc_img_${imgUrl.hashCode()}_$idx",
                                            title = snap.title.ifBlank { rawQuery },
                                            imageUrl = imgUrl,
                                            thumbnailUrl = imgUrl,
                                            sourcePageUrl = snap.canonicalUrl,
                                            domain = domain,
                                            width = 1024,
                                            height = 680,
                                            mimeType = "image/jpeg",
                                            authorOrLicense = "Crawled Page • $domain ($catName)",
                                            sourceNode = domain,
                                            score = 92.5 + tokenHits * 2.5 - idx
                                        )
                                    )
                                }
                                snap.videoEmbedUrls.take(2).forEachIndexed { idx, vidUrl ->
                                    discoveredVids.add(
                                        VideoSearchResult(
                                            id = "listed_fc_vid_${vidUrl.hashCode()}_$idx",
                                            title = snap.title.ifBlank { rawQuery },
                                            description = snippetText.take(220),
                                            thumbnailUrl = snap.ogImageUrl.orEmpty(),
                                            videoPageUrl = snap.canonicalUrl,
                                            directStreamUrl = vidUrl,
                                            creator = "$domain ($catName)",
                                            durationOrFormat = "Embedded Video",
                                            viewsOrDownloads = "Crawled Page Media",
                                            publishedDate = snap.publishedHint ?: "Live",
                                            sourceNode = domain,
                                            score = 91.5 + tokenHits * 2.0 - idx
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        val bundle = Triple(
            discoveredWebs.distinctBy { it.url.lowercase(Locale.US) }.take(36),
            discoveredImgs.distinctBy { it.imageUrl.lowercase(Locale.US) }.take(40),
            discoveredVids.distinctBy { it.videoPageUrl.lowercase(Locale.US) }.take(24)
        )
        if (liveListedSiteDiscoveryCache.size >= 48) liveListedSiteDiscoveryCache.clear()
        liveListedSiteDiscoveryCache[cacheKey] = now to bundle
        bundle
    }

    fun searchCrawledImagesFast(rawQuery: String, maxResults: Int = 60): List<ImageSearchResult> {
        if (inMemoryCrawledImages.isEmpty()) return emptyList()
        val expanded = PivaOpenSourceAiSearchEngine.expandQueryForHighRecall(rawQuery)
        val qTokens = (expanded.coreTerms + expanded.semanticExpansionTerms.take(4))
            .map { it.lowercase(Locale.US) }
            .filter { it.length >= 2 }
            .distinct()
        if (qTokens.isEmpty()) return emptyList()
        val keys = LinkedHashSet<String>(128)
        for (tok in qTokens) {
            crawledImageTokenIndex[tok]?.let { keys.addAll(it) }
        }
        return keys.mapNotNull { key ->
            val img = inMemoryCrawledImages[key] ?: return@mapNotNull null
            val text = "${img.title} ${img.domain} ${img.authorOrLicense}".lowercase(Locale.US)
            val coreHits = expanded.coreTerms.count { text.contains(it) }
            val expHits = qTokens.count { text.contains(it) }
            if (expHits == 0) return@mapNotNull null
            img.copy(score = img.score + coreHits * 9.0 + expHits * 3.5)
        }.sortedByDescending { it.score }.take(maxResults)
    }

    fun searchCrawledVideosFast(rawQuery: String, maxResults: Int = 45): List<VideoSearchResult> {
        if (inMemoryCrawledVideos.isEmpty()) return emptyList()
        val expanded = PivaOpenSourceAiSearchEngine.expandQueryForHighRecall(rawQuery)
        val qTokens = (expanded.coreTerms + expanded.semanticExpansionTerms.take(4))
            .map { it.lowercase(Locale.US) }
            .filter { it.length >= 2 }
            .distinct()
        if (qTokens.isEmpty()) return emptyList()
        val keys = LinkedHashSet<String>(96)
        for (tok in qTokens) {
            crawledVideoTokenIndex[tok]?.let { keys.addAll(it) }
        }
        return keys.mapNotNull { key ->
            val vid = inMemoryCrawledVideos[key] ?: return@mapNotNull null
            val text = "${vid.title} ${vid.description} ${vid.creator}".lowercase(Locale.US)
            val coreHits = expanded.coreTerms.count { text.contains(it) }
            val expHits = qTokens.count { text.contains(it) }
            if (expHits == 0) return@mapNotNull null
            vid.copy(score = vid.score + coreHits * 9.0 + expHits * 3.5)
        }.sortedByDescending { it.score }.take(maxResults)
    }

    /**
     * Sub-millisecond (< 1ms) inverted-index search across all pages crawled 24/7 by PivaBot.
     * Returns rich WebsiteSearchResults with real query-focused snippets extracted from the crawled page body.
     */
    fun searchCrawledPagesFast(
        rawQuery: String,
        maxResults: Int = 60
    ): List<WebsiteSearchResult> {
        if (inMemoryPages.isEmpty()) return emptyList()
        val nlpQuery = PivaQueryUnderstandingEngine.understandQuery(rawQuery).correctedQuery.ifBlank { rawQuery.trim() }
        val q = nlpQuery.trim().lowercase(Locale.US)
        if (q.length < 2) return emptyList()
        val expanded = PivaOpenSourceAiSearchEngine.expandQueryForHighRecall(nlpQuery)
        val qTokens = (expanded.coreTerms + expanded.semanticExpansionTerms.take(3))
            .map { it.lowercase(Locale.US) }
            .filter { it.length >= 2 }
            .distinct()
            .ifEmpty { q.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.distinct() }
        if (qTokens.isEmpty()) return emptyList()

        val candidateUrls = LinkedHashSet<String>(160)
        for (tok in qTokens) {
            crawledTokenIndex[tok]?.let { candidateUrls.addAll(it) }
        }
        if (candidateUrls.isEmpty()) return emptyList()

        val scored = ArrayList<Pair<WebsiteSearchResult, Double>>(candidateUrls.size)
        val now = System.currentTimeMillis()
        for (url in candidateUrls) {
            val page = inMemoryPages[url] ?: continue
            val titleLower = page.title.lowercase(Locale.US)
            val metaLower = page.metaDescription.lowercase(Locale.US)
            val domainLower = page.domainHost.lowercase(Locale.US)
            val bodyLower = "${page.metaDescription} ${page.headingsH1H3} ${page.bodyText}".lowercase(Locale.US)

            var score = 0.0
            var matched = 0
            if (titleLower.contains(q)) score += 36.0
            if (metaLower.contains(q)) score += 24.0
            if (bodyLower.contains(q)) score += 14.0
            for (tok in qTokens) {
                val inTitle = titleLower.contains(tok)
                val inMeta = metaLower.contains(tok)
                val inDom = domainLower.contains(tok)
                val inBody = bodyLower.contains(tok)
                if (inTitle || inMeta || inDom || inBody) {
                    matched++
                    if (inTitle) score += 16.0
                    if (inMeta) score += 11.0
                    if (inDom) score += 10.0
                    if (inBody) score += 5.0
                }
            }
            if (matched == 0) continue
            val coverage = matched.toDouble() / qTokens.size.toDouble()
            score *= (0.4 + 0.6 * coverage)

            // Reward pages with real extracted HTML <title> & <meta name="description">
            val hasRichTitleAndMeta = page.title.length >= 8 && page.metaDescription.length >= 36
            if (hasRichTitleAndMeta) score *= 1.15

            // Freshness bonus for pages crawled within last 24h
            val ageHours = ((now - page.crawledAt).coerceAtLeast(0L) / 3_600_000.0)
            val freshnessLift = (1.0 + 0.20 * exp(-ageHours / 24.0))
            score *= freshnessLift

            val bestSnippet = buildQueryFocusedCrawledSnippet(page, qTokens)
            val isTodayPost = page.schemaEntitiesJson.contains("TodayPost", ignoreCase = true)
            val isSocialProfile = page.schemaEntitiesJson.contains("SocialProfile", ignoreCase = true)
            val ageLabel = when {
                isTodayPost -> "Today's Post"
                isSocialProfile -> "Official Social"
                ageHours < 1.0 -> "Today • Just crawled"
                ageHours < 24.0 -> "Today • ${ageHours.toInt()}h ago"
                else -> "Crawled ${(ageHours / 24.0).toInt()}d ago"
            }
            val resultTags = buildList {
                when {
                    isSocialProfile -> {
                        add("Official Social")
                        add("Social Page")
                    }
                    isTodayPost -> {
                        add("Today's Post")
                        add("Live Post")
                    }
                    else -> {
                        add("24/7 Live Crawled")
                        add("Live Post")
                    }
                }
                if (hasRichTitleAndMeta) add("Title+Meta Indexed")
                add(page.domainHost)
            }.distinct()
            val resultSourceNode = when {
                isSocialProfile -> "24/7 Social Page Indexer"
                isTodayPost -> "Today's Post • 24/7 Crawler"
                else -> "Piva 24/7 Live Crawler"
            }
            val result = WebsiteSearchResult(
                id = "crawled24x7_${page.canonicalUrl.hashCode()}",
                title = page.title.ifBlank { page.domainHost },
                url = page.canonicalUrl,
                domain = page.domainHost,
                snippet = bestSnippet,
                sourceNode = resultSourceNode,
                faviconUrl = "https://${page.domainHost}/favicon.ico",
                publishedHint = ageLabel,
                tags = resultTags,
                score = ScoreBreakdown(
                    bm25Score = (score / 4.5).coerceIn(3.5, 14.5),
                    titleMatchBoost = if (titleLower.contains(q)) 2.4 else 1.2,
                    domainAuthority = 0.91,
                    matchedTerms = qTokens.filter { titleLower.contains(it) || metaLower.contains(it) || bodyLower.contains(it) },
                    trustScorePercent = 94,
                    accuracyConfidencePercent = 95,
                    searchIntent = if (isTodayPost) "Today's Post" else "24/7 Crawled Knowledge",
                    totalScore = (score / 4.0).coerceIn(4.0, 16.5)
                )
            )
            scored.add(result to score)
        }

        return scored
            .sortedByDescending { it.second }
            .take(maxResults)
            .map { it.first }
    }

    private fun buildQueryFocusedCrawledSnippet(page: CrawledPageEntity, qTokens: List<String>): String {
        val body = page.bodyText.trim()
        if (body.length >= 80) {
            val sentences = body.split(Regex("(?<=[.!?])\\s+")).filter { it.length in 35..320 }
            val bestSentence = sentences.maxByOrNull { s ->
                val lower = s.lowercase(Locale.US)
                qTokens.count { lower.contains(it) } * 10 + (s.length / 40).coerceAtMost(4)
            }
            if (!bestSentence.isNullOrBlank()) {
                return bestSentence.take(260)
            }
        }
        return page.metaDescription.ifBlank { page.bodyText.take(240) }.ifBlank {
            "Indexed by Piva 24/7 Crawler from ${page.domainHost} • ${page.headingsH1H3.take(140)}"
        }
    }

    /**
     * Enqueues the next rotating batch of websites from all 490 Master Web Directory categories
     * (including high-frequency verified global, Nepal, specialist & social-indexed outlets in Categories 421–490)
     * and the Global Top Sites Registry so the 24/7 crawler continuously indexes today's posts,
     * XML sitemaps, social pages, images, and videos around the clock.
     */
    fun enqueueNextGlobalTopSitesBatch(
        batchSize: Int = 24,
        crawlImmediately: Boolean = true
    ): Int {
        val newsroomShare = (batchSize / 4).coerceIn(4, 10)
        val masterHalf = ((batchSize - newsroomShare) * 3 / 5).coerceIn(5, 14)
        val globalHalf = (batchSize - newsroomShare - masterHalf).coerceAtLeast(3)
        val masterBatch = PivaMasterDirectoryEngine.getNextMasterDirectoryCrawlBatch(batchSize = masterHalf)
        val batch = PivaGlobalTopSitesRegistry.getNextGlobalCrawlBatch(batchSize = globalHalf)
        val maxCatId = PivaMasterDirectoryEngine.getAllCategories().maxOfOrNull { it.id } ?: 700
        val highFreqCategoryIds = (421..minOf(618, maxCatId)).toList() +
            listOf(628, 630, 632).filter { it <= maxCatId } +
            (651..minOf(700, maxCatId)).toList()
        val newsroomPool = highFreqCategoryIds.flatMap { PivaMasterDirectoryEngine.getSitesInCategory(it) }
        val rotatingNewsrooms = if (newsroomPool.isNotEmpty()) {
            val startIdx = Math.floorMod(newsroomRotationCursor.getAndAdd(newsroomShare), newsroomPool.size)
            List(newsroomShare.coerceAtMost(newsroomPool.size)) { offset ->
                newsroomPool[(startIdx + offset) % newsroomPool.size]
            }
        } else {
            emptyList()
        }
        val cycleSeedIdx = newsroomRotationCursor.get()
        val taxonomy100kSeeds = PivaGlobalTaxonomyEngine.getRotatingCrawlerSeedsForCycle(cycleSeedIdx, batchSize = 6)
        val missingSocialAndSiteSeeds = com.example.data.remote.PivaGlobalScaleIndexConnector
            .getRotatingMissingSitesAndSocialSeeds(cycleSeedIdx, batchSize = 6)
        val world195Seeds = PivaWorldCountriesEngine.getRotating195CountryCrawlerSeeds(cycleSeedIdx, batchSize = 8)
        val highDaPool = PivaHighAuthorityCategoryIndex.HIGH_DA_GLOBAL_SITES
        val highDaBatch = if (highDaPool.isNotEmpty()) {
            val start = Math.floorMod(cycleSeedIdx * 6, highDaPool.size)
            List(minOf(6, highDaPool.size)) { off -> highDaPool[(start + off) % highDaPool.size] }
        } else {
            emptyList()
        }

        if (batch.isEmpty() && masterBatch.isEmpty() && rotatingNewsrooms.isEmpty() && taxonomy100kSeeds.isEmpty() && world195Seeds.isEmpty() && highDaBatch.isEmpty()) return 0
        val now = System.currentTimeMillis()
        var added = 0
        val combinedUrls = buildList {
            highDaBatch.forEachIndexed { idx, h ->
                val dom = extractHost(h.url)
                if (dom.isNotBlank()) add(Triple(h.url, dom, (97.0 - idx * 0.25).coerceIn(88.0, 98.0)))
            }
            rotatingNewsrooms.forEachIndexed { idx, s -> add(Triple(s.url, s.domain, (96.0 - idx * 0.3).coerceIn(85.0, 97.0))) }
            world195Seeds.forEachIndexed { idx, (url, _) ->
                val dom = extractHost(url)
                if (dom.isNotBlank()) add(Triple(url, dom, (95.5 - idx * 0.35).coerceIn(84.0, 96.5)))
            }
            missingSocialAndSiteSeeds.forEachIndexed { idx, (url, _) ->
                val dom = extractHost(url)
                if (dom.isNotBlank()) add(Triple(url, dom, (95.0 - idx * 0.4).coerceIn(84.0, 96.0)))
            }
            taxonomy100kSeeds.forEachIndexed { idx, (url, _) ->
                val dom = extractHost(url)
                if (dom.isNotBlank()) add(Triple(url, dom, (94.0 - idx * 0.4).coerceIn(82.0, 95.0)))
            }
            masterBatch.forEachIndexed { idx, s -> add(Triple(s.url, s.domain, (93.0 - idx * 0.4).coerceIn(75.0, 95.0))) }
            batch.forEachIndexed { idx, site -> add(Triple(site.url, site.domain, (88.0 - (idx * 0.8)).coerceIn(60.0, 92.0))) }
        }
        combinedUrls.forEachIndexed { idx, (rawUrl, domain, priority) ->
            val normalized = normalizeUrl(rawUrl) ?: return@forEachIndexed
            if (inMemoryQueue.containsKey(normalized)) return@forEachIndexed
            val interval = computeRecrawlIntervalHours(domain)
            val item = CrawlQueueEntity(
                url = normalized,
                priorityScore = priority,
                domainHost = domain,
                lastCrawledAt = 0L,
                nextCrawlAt = now + (idx * 400L),
                status = "pending",
                retryCount = 0,
                recrawlIntervalHours = interval
            )
            inMemoryQueue[item.url] = item
            added++
            scope.launch { dao?.upsertCrawlQueueItem(item) }
        }
        if (added > 0) {
            appendLog("24/7 Global Indexer: queued $added sites across 195 countries & popular categories")
            refreshTelemetry()
            if (crawlImmediately) {
                scope.launch { runSingleCrawlCycle(maxBatchSize = 8) }
            }
        }
        return added
    }

    /**
     * Immediately queues a selected country's popular Government, News, Finance, Education/Student,
     * and Information websites into the 24/7 crawler frontier so local search results stay rich and fresh.
     */
    fun enqueueCountryPopularSitesFor24x7Crawl(
        country: PivaWorldCountriesEngine.WorldCountrySpec,
        crawlImmediately: Boolean = true
    ): Int {
        if (country.isGlobal) return 0
        val now = System.currentTimeMillis()
        var added = 0
        country.localPortals
            .filter { !it.domain.contains("news.google.com") }
            .forEachIndexed { idx, portal ->
                val normalized = normalizeUrl(portal.url) ?: return@forEachIndexed
                if (inMemoryQueue.containsKey(normalized)) return@forEachIndexed
                val dom = extractHost(normalized).ifBlank { portal.domain }
                val item = CrawlQueueEntity(
                    url = normalized,
                    priorityScore = (96.0 - idx * 0.4).coerceIn(85.0, 97.0),
                    domainHost = dom,
                    lastCrawledAt = 0L,
                    nextCrawlAt = now + (idx * 350L),
                    status = "pending",
                    retryCount = 0,
                    recrawlIntervalHours = computeRecrawlIntervalHours(dom)
                )
                inMemoryQueue[item.url] = item
                added++
                scope.launch { dao?.upsertCrawlQueueItem(item) }
            }
        if (added > 0) {
            appendLog("${country.flagEmoji} ${country.name}: queued $added popular sites for 24/7 crawl")
            refreshTelemetry()
            if (crawlImmediately) {
                scope.launch { runSingleCrawlCycle(maxBatchSize = 6) }
            }
        }
        return added
    }

    /**
     * Enqueues the top curated websites from any of the 120 Master Web Directory categories
     * for immediate live crawling and indexing.
     */
    fun enqueueMasterDirectoryCategoryBatch(
        categoryId: Int,
        maxSites: Int = 16,
        crawlImmediately: Boolean = true
    ): Int {
        val sites = PivaMasterDirectoryEngine.getSitesInCategory(categoryId).take(maxSites)
        if (sites.isEmpty()) return 0
        val now = System.currentTimeMillis()
        var added = 0
        sites.forEachIndexed { idx, site ->
            val normalized = normalizeUrl(site.url) ?: return@forEachIndexed
            val item = CrawlQueueEntity(
                url = normalized,
                priorityScore = (96.0 - idx * 0.5).coerceIn(78.0, 96.0),
                domainHost = site.domain,
                lastCrawledAt = 0L,
                nextCrawlAt = now + (idx * 300L),
                status = "pending",
                retryCount = 0,
                recrawlIntervalHours = computeRecrawlIntervalHours(site.domain)
            )
            inMemoryQueue[item.url] = item
            added++
            scope.launch { dao?.upsertCrawlQueueItem(item) }
        }
        if (added > 0) {
            val catName = sites.first().categoryName
            appendLog("Master Directory Crawl: queued $added sites in $catName")
            refreshTelemetry()
            if (crawlImmediately) {
                scope.launch { runSingleCrawlCycle(maxBatchSize = 8) }
            }
        }
        return added
    }

    fun startContinuousDaemon() {
        if (loopJob?.isActive == true) return
        _telemetry.update { it.copy(isRunning = true) }
        loopJob = scope.launch {
            delay(5_000L)
            while (isActive) {
                if (!shouldPauseBackgroundCrawl()) {
                    val isLowRamEnv = runCatching { com.example.ui.SafeWebViewSupport.shouldUseSoftwareLayer() }.getOrDefault(false)
                    runCatching { runSingleCrawlCycle(maxBatchSize = if (isLowRamEnv) 6 else 12) }
                }
                delay(15_000L)
            }
        }
    }

    /**
     * Immediately aborts any in-flight background crawl HTTP requests and trims crawler caches
     * so Chromium's sandboxed WebView renderer process never gets OOM-killed (code -1).
     */
    fun pauseForLiveBrowserAndTrimMemory(aggressive: Boolean = true) {
        activeCrawlJobRef.getAndSet(null)?.cancel()
        runCatching { httpClient.dispatcher.cancelAll() }
        runCatching { httpClient.connectionPool.evictAll() }
        trimMemoryForLowRam(aggressive = aggressive)
    }

    fun trimMemoryForLowRam(aggressive: Boolean = false) {
        robotsCache.clear()
        val maxImages = if (aggressive) 48 else 320
        val maxVideos = if (aggressive) 32 else 200
        val maxPages = if (aggressive) 80 else 450
        if (inMemoryCrawledImages.size > maxImages) {
            val keepImgs = inMemoryCrawledImages.entries
                .sortedByDescending { it.value.score }
                .take(maxImages)
                .map { it.key }
                .toHashSet()
            inMemoryCrawledImages.keys.retainAll(keepImgs)
        }
        if (inMemoryCrawledVideos.size > maxVideos) {
            val keepVids = inMemoryCrawledVideos.entries
                .sortedByDescending { it.value.score }
                .take(maxVideos)
                .map { it.key }
                .toHashSet()
            inMemoryCrawledVideos.keys.retainAll(keepVids)
        }
        if (inMemoryPages.size > maxPages) {
            val newestKeys = inMemoryPages.values
                .sortedByDescending { it.crawledAt }
                .take(maxPages)
                .map { it.canonicalUrl }
                .toHashSet()
            inMemoryPages.keys.retainAll(newestKeys)
            crawledTokenIndex.clear()
            inMemoryPages.values.forEach { indexCrawledPageTokens(it) }
        }
    }

    fun stopContinuousDaemon() {
        loopJob?.cancel()
        loopJob = null
        _telemetry.update { it.copy(isRunning = false) }
    }

    fun schedulePeriodic24x7Work(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val workReq = PeriodicWorkRequestBuilder<PivaContinuousCrawlerWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                "piva_24x7_continuous_crawler",
                ExistingPeriodicWorkPolicy.KEEP,
                workReq
            )
        }
    }

    /**
     * Manual or automatic "Submit URL to Crawl" entrypoint.
     * Queues the URL cleanly without spawning concurrent crawl storms; the single-flight 24/7 daemon
     * processes queued targets smoothly while yielding immediately whenever a live WebView is open.
     */
    fun submitUrlToCrawl(
        rawUrl: String,
        priorityScore: Double = 95.0,
        triggerImmediateCrawl: Boolean = false
    ): Result<CrawlQueueEntity> {
        val normalized = normalizeUrl(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Enter a valid http:// or https:// URL"))
        val threat = PivaDeviceCyberShieldEngine.inspectUrlThreat(normalized)
        if (threat.isBlocked || PivaDeviceCyberShieldEngine.isPrivateOrLocalSsrfAddress(normalized)) {
            return Result.failure(SecurityException("Blocked unsafe or local SSRF target: $normalized"))
        }
        val host = extractHost(normalized)
        val interval = computeRecrawlIntervalHours(host)
        val item = CrawlQueueEntity(
            url = normalized,
            priorityScore = priorityScore,
            domainHost = host,
            lastCrawledAt = 0L,
            nextCrawlAt = System.currentTimeMillis(),
            status = "pending",
            retryCount = 0,
            recrawlIntervalHours = interval
        )
        inMemoryQueue[item.url] = item
        scope.launch {
            dao?.upsertCrawlQueueItem(item)
            appendLog("Queued $normalized (priority=${priorityScore.toInt()}, recrawl=${interval}h)")
            refreshTelemetry()
            if (triggerImmediateCrawl &&
                !isCrawlCycleRunning.get() &&
                !shouldPauseBackgroundCrawl()
            ) {
                runSingleCrawlCycle(maxBatchSize = 2)
            }
        }
        return Result.success(item)
    }

    fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val host = uri.host?.lowercase(Locale.US)?.takeIf { it.contains(".") } ?: return null
            val scheme = if (uri.scheme.equals("http", true)) "http" else "https"
            val path = uri.rawPath.orEmpty().ifBlank { "/" }
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()
            val cleaned = PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord("$scheme://$host$path$query").first
            cleaned.trimEnd('/')
        }.getOrNull()
    }

    fun extractHost(url: String): String =
        runCatching { URI(url).host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty() }
            .getOrDefault(url.substringAfter("://").substringBefore("/").lowercase(Locale.US).removePrefix("www."))

    fun computeRecrawlIntervalHours(domainHost: String): Int {
        val lower = domainHost.lowercase(Locale.US)
        val curatedCat = PivaMasterDirectoryEngine.lookupByDomain(lower)?.categoryId ?: 0
        return when {
            curatedCat in 421..610 || HIGH_FREQ_NEWS_MARKETS_MARKERS.any { lower.contains(it) } -> 3
            EVERGREEN_MARKERS.any { lower.endsWith(it) || lower.contains(it) } -> 720
            else -> 168
        }
    }

    fun parseRobotsTxt(domainHost: String, rawRobots: String): CrawlerRobotsPolicy {
        var inMatchingAgent = false
        var sawSpecificPiva = false
        val disallow = mutableListOf<String>()
        val allow = mutableListOf<String>()
        val sitemaps = mutableListOf<String>()
        var crawlDelayMs = 1000L

        for (rawLine in rawRobots.lines()) {
            val line = rawLine.substringBefore("#").trim()
            if (line.isBlank()) continue
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).trim().lowercase(Locale.US)
            val value = line.substring(idx + 1).trim()
            when (key) {
                "user-agent" -> {
                    val agent = value.lowercase(Locale.US)
                    if (agent.contains("pivabot")) {
                        if (!sawSpecificPiva) {
                            disallow.clear()
                            allow.clear()
                            sawSpecificPiva = true
                        }
                        inMatchingAgent = true
                    } else if (agent == "*" && !sawSpecificPiva) {
                        inMatchingAgent = true
                    } else {
                        inMatchingAgent = false
                    }
                }
                "disallow" -> if (inMatchingAgent && value.isNotBlank()) disallow.add(value)
                "allow" -> if (inMatchingAgent && value.isNotBlank()) allow.add(value)
                "crawl-delay" -> if (inMatchingAgent) {
                    val sec = value.toDoubleOrNull()
                    if (sec != null && sec > 0.0) {
                        crawlDelayMs = (sec * 1000.0).toLong().coerceIn(500L, 15_000L)
                    }
                }
                "sitemap" -> if (value.startsWith("http://") || value.startsWith("https://")) {
                    sitemaps.add(value)
                }
            }
        }
        return CrawlerRobotsPolicy(
            domainHost = domainHost,
            crawlDelayMs = crawlDelayMs,
            disallowPrefixes = disallow.distinct(),
            allowPrefixes = allow.distinct(),
            sitemapUrls = sitemaps.distinct()
        )
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Strips navigation menus, footers, scripts, styles, and ad blocks to extract structured page content,
     * canonical URL, headings (H1-H3), dates, JSON-LD schema entities, outbound links, and duplicate hashes.
     */
    fun extractCleanContentFromHtml(
        requestedUrl: String,
        rawHtml: String,
        loadTimeMs: Long = 200L
    ): ExtractedPagePayload {
        val host = extractHost(requestedUrl)

        val canonical = Regex(
            """<link[^>]+rel=["']canonical["'][^>]+href=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        ).find(rawHtml)?.groupValues?.getOrNull(1)?.let { resolveHref(requestedUrl, it) } ?: requestedUrl

        fun extractMetaTagBothOrders(attrName: String, attrValue: String): String {
            val a = Regex(
                """<meta\b[^>]+$attrName=["']$attrValue["'][^>]+content=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            ).find(rawHtml)?.groupValues?.getOrNull(1)
            if (!a.isNullOrBlank()) return cleanText(a)
            val b = Regex(
                """<meta\b[^>]+content=["']([^"']+)["'][^>]+$attrName=["']$attrValue["']""",
                RegexOption.IGNORE_CASE
            ).find(rawHtml)?.groupValues?.getOrNull(1)
            return b?.let { cleanText(it) }.orEmpty()
        }

        val htmlTitle = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(rawHtml)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
        val ogTitle = extractMetaTagBothOrders("property", "og:title")
        val twTitle = extractMetaTagBothOrders("name", "twitter:title")
        val dcTitle = extractMetaTagBothOrders("name", "DC\\.title")
        val ldHeadline = Regex(""""headline"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(rawHtml)?.groupValues?.getOrNull(1)
            ?.replace("\\\"", "\"")?.trim().orEmpty()

        val nameDesc = extractMetaTagBothOrders("name", "description")
        val ogDesc = extractMetaTagBothOrders("property", "og:description")
        val twDesc = extractMetaTagBothOrders("name", "twitter:description")
        val dcDesc = extractMetaTagBothOrders("name", "DC\\.description")
        val ldDesc = Regex(""""description"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(rawHtml)?.groupValues?.getOrNull(1)
            ?.replace("\\\"", "\"")?.trim().orEmpty()

        val title = listOf(htmlTitle, ogTitle, twTitle, ldHeadline, dcTitle)
            .firstOrNull { it.length >= 4 } ?: host
        val metaDesc = listOf(nameDesc, ogDesc, twDesc, ldDesc, dcDesc)
            .firstOrNull { it.length >= 24 }.orEmpty()

        val language = Regex("""<html[^>]+lang=["']([a-zA-Z-]{2,10})["']""", RegexOption.IGNORE_CASE)
            .find(rawHtml)?.groupValues?.getOrNull(1)?.lowercase(Locale.US) ?: "en"

        val schemaEntities = Regex(
            """<script[^>]+type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(rawHtml)
            .mapNotNull { m ->
                Regex(""""@type"\s*:\s*"([^"]+)"""").find(m.groupValues[1])?.groupValues?.getOrNull(1)
            }
            .distinct()
            .take(5)
            .toList()

        val headings = Regex("""<h[1-3][^>]*>(.*?)</h[1-3]>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(rawHtml)
            .map { cleanText(it.groupValues[1]) }
            .filter { it.length in 3..180 }
            .distinct()
            .take(15)
            .toList()

        // Measure ad/spam density before stripping
        val adMatches = Regex("""(adsbygoogle|doubleclick|sponsored|taboola|outbrain|ad-banner)""", RegexOption.IGNORE_CASE)
            .findAll(rawHtml).count()
        val adDensity = (adMatches / 12.0).coerceIn(0.0, 1.0)

        // Extract outbound links before stripping body tags
        val outboundLinks = Regex("""<a[^>]+href=["']([^"'#]+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(rawHtml)
            .mapNotNull { m ->
                val resolved = resolveHref(canonical, m.groupValues[1]) ?: return@mapNotNull null
                if (SearchRepository.isSyntheticSearchPortalUrl(resolved)) return@mapNotNull null
                val anchor = cleanText(m.groupValues[2]).take(90)
                resolved to anchor
            }
            .distinctBy { it.first }
            .take(30)
            .toList()

        // Strip scripts, styles, nav, footer, aside, header boilerplate
        val strippedHtml = rawHtml
            .replace(Regex("""<(script|style|noscript|nav|footer|aside|iframe|svg)[^>]*>.*?</\1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL), " ")

        val bodyText = cleanText(strippedHtml).take(12_000)
        val fingerprintSource = "$title $bodyText".trim()
        val sha256 = sha256Hex(fingerprintSource.lowercase(Locale.US))
        val simHash = SimHash64.computeFingerprint(fingerprintSource)
        val now = System.currentTimeMillis()

        val aiMeta = PivaOpenSourceAiSearchEngine.extractAiEnrichedMetadata(
            url = canonical,
            candidateTitles = listOf(title),
            candidateDescriptions = listOf(metaDesc),
            headings = headings,
            bodyText = bodyText
        )

        return ExtractedPagePayload(
            requestedUrl = requestedUrl,
            canonicalUrl = canonical,
            domainHost = extractHost(canonical).ifBlank { host },
            title = aiMeta.bestTitle.ifBlank { title },
            metaDescription = aiMeta.bestMetaDescription.ifBlank { metaDesc.ifBlank { bodyText.take(240) } },
            bodyText = bodyText,
            headingsH1H3 = headings,
            publishedAtMs = now,
            modifiedAtMs = now,
            language = language,
            schemaEntities = schemaEntities,
            outboundLinks = outboundLinks,
            contentHashSha256 = sha256,
            simHash64 = simHash,
            adSpamDensity = adDensity,
            loadTimeMs = loadTimeMs
        )
    }

    private fun resolveHref(baseUrl: String, href: String): String? {
        val cleanHref = href.trim()
        if (cleanHref.isBlank() || cleanHref.startsWith("javascript:", true) || cleanHref.startsWith("mailto:", true)) {
            return null
        }
        return runCatching {
            val resolved = URI(baseUrl).resolve(cleanHref).toString()
            if (resolved.startsWith("http://") || resolved.startsWith("https://")) {
                PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(resolved).first.trimEnd('/')
            } else null
        }.getOrNull()
    }

    private fun cleanText(htmlFragment: String): String =
        htmlFragment
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    suspend fun runSingleCrawlCycle(maxBatchSize: Int = 12): Int = withContext(Dispatchers.IO) {
        if (shouldPauseBackgroundCrawl()) {
            return@withContext 0
        }
        if (!isCrawlCycleRunning.compareAndSet(false, true)) {
            return@withContext 0
        }
        val currentJob = coroutineContext[Job]
        activeCrawlJobRef.set(currentJob)
        try {
            val now = System.currentTimeMillis()
            // Always rotate in a fresh slice of Master Directory (all 490 categories)
            // & Global Top Sites every cycle so NO site is ever starved.
            if (PivaMasterDirectoryEngine.totalEntriesCount() > 0 || PivaGlobalTopSitesRegistry.totalIndexedSiteCount() > 0) {
                enqueueNextGlobalTopSitesBatch(batchSize = 16, crawlImmediately = false)
            }

            fun selectDueBalanced(limit: Int): List<CrawlQueueEntity> {
                val perHostCount = HashMap<String, Int>()
                return inMemoryQueue.values
                    .filter { it.status == "pending" && it.nextCrawlAt <= now + 10_000L }
                    .sortedWith(compareByDescending<CrawlQueueEntity> { it.priorityScore }.thenBy { it.nextCrawlAt })
                    .filter { item ->
                        val c = perHostCount[item.domainHost] ?: 0
                        if (c < 2) {
                            perHostCount[item.domainHost] = c + 1
                            true
                        } else false
                    }
                    .take(limit)
            }
            val dueTasks = selectDueBalanced(maxBatchSize)

            if (dueTasks.isEmpty()) {
                refreshTelemetry()
                return@withContext 0
            }

            // Crawl at most 2 hosts concurrently to keep RAM headroom generous for WebView renderer processes
            var crawledCount = 0
            for (chunk in dueTasks.chunked(2)) {
                if (shouldPauseBackgroundCrawl()) break
                val chunkResults = coroutineScope {
                    chunk.map { task ->
                        async {
                            if (shouldPauseBackgroundCrawl()) false
                            else crawlSingleTask(task)
                        }
                    }.awaitAll()
                }
                crawledCount += chunkResults.count { it }
            }

            // Fast parallel <head> Title + Meta-Description sweep across 8 additional reference sites each cycle
            // so the entire 650-category Master Directory continuously builds rich real <title> & <meta description> metadata
            if (!shouldPauseBackgroundCrawl() && PivaMasterDirectoryEngine.totalEntriesCount() > 0) {
                val fastMetaBatch = PivaMasterDirectoryEngine.getNextMasterDirectoryCrawlBatch(batchSize = 8)
                val metaIndexed = crawlBatchReferenceTitlesAndMetaFast(fastMetaBatch, budgetMs = 2400L)
                if (metaIndexed.isNotEmpty()) {
                    crawledCount += metaIndexed.size
                    appendLog("Title+Meta Sweep: indexed real <title> & <meta> for ${metaIndexed.size} global reference sites")
                }
            }

            // 24/7 Live Global Freshness & Media RSS Sweeper: continuously pulls latest worldwide articles,
            // images & videos across News, Science, Tech, Finance, Health, Universities & Sports so fresh facts are instant (<1ms)
            if (!shouldPauseBackgroundCrawl()) {
                val freshSwept = runCatching { sweepRotatingGlobalLiveFeeds24x7(feedsPerCycle = 6) }.getOrDefault(0)
                if (freshSwept > 0) {
                    crawledCount += freshSwept
                    appendLog("24/7 Global Fresh Feed Sweeper: indexed $freshSwept latest posts & media worldwide")
                }
            }

            refreshTelemetry()
            crawledCount
        } finally {
            activeCrawlJobRef.compareAndSet(currentJob, null)
            isCrawlCycleRunning.set(false)
        }
    }

    private val globalFeedSweepCursor = java.util.concurrent.atomic.AtomicInteger(0)

    private val GLOBAL_24X7_LIVE_FEEDS: List<Triple<String, String, String>> = listOf(
        // Global & Regional News Portals
        Triple("https://feeds.bbci.co.uk/news/world/rss.xml", "bbc.com", "Global World News"),
        Triple("https://www.aljazeera.com/xml/rss/all.xml", "aljazeera.com", "Global World News"),
        Triple("https://feeds.npr.org/1001/rss.xml", "npr.org", "Global World News"),
        Triple("https://www.theguardian.com/world/rss", "theguardian.com", "Global World News"),
        Triple("https://rss.dw.com/xml/rss-en-all", "dw.com", "European & World News"),
        Triple("https://www.france24.com/en/rss", "france24.com", "Global World News"),
        Triple("https://news.un.org/feed/subscribe/en/news/all/rss.xml", "news.un.org", "United Nations & Policy"),
        Triple("https://www.onlinekhabar.com/feed", "onlinekhabar.com", "Nepal & South Asia News"),
        Triple("https://kathmandupost.com/rss", "kathmandupost.com", "Nepal News & Economy"),
        Triple("https://www.setopati.com/feed", "setopati.com", "Nepal Digital News"),
        Triple("https://www.thehindu.com/news/international/feeder/default.rss", "thehindu.com", "South Asia & World News"),
        Triple("https://www3.nhk.or.jp/rss/news/cat0.xml", "nhk.or.jp", "Asia-Pacific & Japan News"),
        Triple("https://www.abc.net.au/news/feed/51120/rss.xml", "abc.net.au", "Oceania & World News"),
        Triple("https://www.cbc.ca/webfeed/rss/rss-world", "cbc.ca", "Canada & World News"),
        Triple("https://www.straitstimes.com/news/world/rss.xml", "straitstimes.com", "Southeast Asia & World News"),
        Triple("https://www.dawn.com/feeds/home", "dawn.com", "Pakistan & South Asia News"),
        Triple("https://www.thedailystar.net/frontpage/rss.xml", "thedailystar.net", "Bangladesh & Regional News"),
        Triple("https://english.elpais.com/arc/outboundfeeds/rss/?outputType=xml", "elpais.com", "Spain, LatAm & World News"),
        Triple("https://www.lemonde.fr/en/rss/une.xml", "lemonde.fr", "France & Europe News"),
        // Finance, Investing, Markets & Economics
        Triple("https://www.investing.com/rss/news.rss", "investing.com", "Global Investing & Markets"),
        Triple("https://finance.yahoo.com/news/rssindex", "finance.yahoo.com", "Stock Markets & Finance"),
        Triple("https://www.cnbc.com/id/100003114/device/rss/rss.html", "cnbc.com", "Global Finance & Markets"),
        Triple("https://feeds.marketwatch.com/marketwatch/topstories/", "marketwatch.com", "Markets & Economy"),
        Triple("https://www.ft.com/rss/home", "ft.com", "Financial Times Global Markets"),
        Triple("https://www.imf.org/en/News/rss", "imf.org", "Global Macroeconomics"),
        Triple("https://blogs.worldbank.org/en/rss.xml", "worldbank.org", "World Bank Economic Research"),
        Triple("https://www.federalreserve.gov/feeds/press_all.xml", "federalreserve.gov", "Central Banking & Monetary Policy"),
        Triple("https://economictimes.indiatimes.com/markets/rssfeeds/1977021501.cms", "economictimes.indiatimes.com", "South Asia Markets & Finance"),
        Triple("https://www.sharesansar.com/rss", "sharesansar.com", "NEPSE & Nepal Capital Markets"),
        // Health & Medicine
        Triple("https://newsnetwork.mayoclinic.org/feed/", "mayoclinic.org", "Mayo Clinic Medical News"),
        Triple("https://www.who.int/rss-feeds/news-english.xml", "who.int", "Global Health & Medicine"),
        Triple("https://www.nih.gov/news-events/feed.xml", "nih.gov", "NIH Medical Research"),
        Triple("https://tools.cdc.gov/api/v2/resources/media/132608.rss", "cdc.gov", "CDC Public Health"),
        Triple("https://www.health.harvard.edu/blog/feed", "health.harvard.edu", "Harvard Medical Health Guides"),
        Triple("https://medlineplus.gov/feeds/news_en.xml", "medlineplus.gov", "MedlinePlus Clinical Information"),
        // Coding, Software Engineering & Developer Docs
        Triple("https://hacks.mozilla.org/feed/", "developer.mozilla.org", "Mozilla Web Platform & MDN"),
        Triple("https://blog.jetbrains.com/kotlin/feed/", "kotlinlang.org", "Kotlin & Mobile Engineering"),
        Triple("https://android-developers.googleblog.com/feeds/posts/default?alt=rss", "developer.android.com", "Android Official Engineering"),
        Triple("https://blog.python.org/feeds/posts/default?alt=rss", "python.org", "Python Official Releases"),
        Triple("https://stackoverflow.blog/feed/", "stackoverflow.com", "Developer Engineering & Coding"),
        Triple("https://css-tricks.com/feed/", "css-tricks.com", "Web Development & Coding"),
        Triple("https://dev.to/feed", "dev.to", "Software Engineering & Coding"),
        Triple("https://github.blog/feed/", "github.blog", "Open-Source Software Engineering"),
        Triple("https://www.smashingmagazine.com/feed/", "smashingmagazine.com", "Web Design & Frontend Docs"),
        // Science, Space, Education & General Knowledge
        Triple("https://www.nasa.gov/rss/dyn/breaking_news.rss", "nasa.gov", "Space & Science"),
        Triple("https://www.esa.int/rssfeed/Our_Activities/Space_News", "esa.int", "European Space & Science"),
        Triple("https://www.nature.com/nature.rss", "nature.com", "Science & Research"),
        Triple("https://phys.org/rss-feed/", "phys.org", "Science & Physics"),
        Triple("https://www.sciencedaily.com/rss/top/science.xml", "sciencedaily.com", "Science Discoveries"),
        Triple("https://www.smithsonianmag.com/rss/latest_articles/", "smithsonianmag.com", "History, Culture & Science"),
        Triple("https://news.mit.edu/rss/feed", "news.mit.edu", "MIT Research & Innovation"),
        Triple("https://www.unesco.org/en/rss.xml", "unesco.org", "Global Education & Culture"),
        // Technology, AI & Cybersecurity
        Triple("https://techcrunch.com/feed/", "techcrunch.com", "Technology & Startups"),
        Triple("https://www.theverge.com/rss/index.xml", "theverge.com", "Technology & Reviews"),
        Triple("https://feeds.arstechnica.com/arstechnica/index", "arstechnica.com", "Technology & Engineering"),
        Triple("https://www.wired.com/feed/rss", "wired.com", "Technology, Science & Culture"),
        Triple("https://www.technologyreview.com/feed/", "technologyreview.com", "MIT Tech Review & AI"),
        Triple("https://blog.google/rss/", "blog.google", "Google & AI Updates"),
        Triple("https://huggingface.co/blog/feed.xml", "huggingface.co", "Open-Source AI & NLP"),
        Triple("https://www.cisa.gov/cybersecurity-advisories/all.xml", "cisa.gov", "Global Cybersecurity Alerts"),
        Triple("https://www.bleepingcomputer.com/feed/", "bleepingcomputer.com", "Cybersecurity & Tech"),
        // Sports
        Triple("https://www.espn.com/espn/rss/news", "espn.com", "Global Sports"),
        Triple("https://feeds.bbci.co.uk/sport/rss.xml", "bbc.com", "Global Sports"),
        Triple("https://www.espncricinfo.com/rss/content/story/feeds/0.xml", "espncricinfo.com", "Global Cricket")
    )

    /**
     * Continuously sweeps rotating worldwide RSS/Atom feeds across News, Science, Technology,
     * Finance, Sports, Health, Coding, Universities, and Global Affairs so breaking & latest posts,
     * images, and videos are already indexed in RAM + Room for sub-millisecond search and summarization.
     */
    suspend fun sweepRotatingGlobalLiveFeeds24x7(feedsPerCycle: Int = 6): Int = withContext(Dispatchers.IO) {
        if (GLOBAL_24X7_LIVE_FEEDS.isEmpty() || shouldPauseBackgroundCrawl()) return@withContext 0
        val count = feedsPerCycle.coerceIn(1, GLOBAL_24X7_LIVE_FEEDS.size)
        val startIdx = Math.floorMod(globalFeedSweepCursor.getAndAdd(count), GLOBAL_24X7_LIVE_FEEDS.size)
        val batch = List(count) { offset ->
            GLOBAL_24X7_LIVE_FEEDS[(startIdx + offset) % GLOBAL_24X7_LIVE_FEEDS.size]
        }
        val indexedCounter = java.util.concurrent.atomic.AtomicInteger(0)
        val now = System.currentTimeMillis()
        coroutineScope {
            batch.map { (feedUrl, domain, categoryLabel) ->
                async {
                    if (shouldPauseBackgroundCrawl()) return@async
                    val xml = withTimeoutOrNull(1800L) { fetchXmlTextFast(feedUrl) } ?: return@async
                    val posts = parseRssOrAtomFeedPosts(xml, maxPosts = 10)
                    for (post in posts) {
                        val normUrl = normalizeUrl(post.url) ?: continue
                        val entity = CrawledPageEntity(
                            url = normUrl,
                            canonicalUrl = normUrl,
                            domainHost = extractHost(normUrl).ifBlank { domain },
                            title = post.title.take(180),
                            metaDescription = post.description.take(280),
                            bodyText = post.description.take(2600),
                            headingsH1H3 = categoryLabel,
                            publishedAt = now,
                            modifiedAt = now,
                            crawledAt = now
                        )
                        indexCrawledPageTokens(entity)
                        indexedCounter.incrementAndGet()
                        val tokens = "${post.title} $categoryLabel $domain".lowercase(Locale.US)
                            .split(Regex("[^a-z0-9]+"))
                            .filter { it.length >= 2 }
                            .distinct()
                        post.imageUrls.take(2).forEachIndexed { idx, imgUrl ->
                            if (inMemoryCrawledImages.size < 15_000) {
                                val key = imgUrl.lowercase(Locale.US)
                                inMemoryCrawledImages[key] = ImageSearchResult(
                                    id = "feed24x7_img_${key.hashCode()}_$idx",
                                    title = post.title.take(120),
                                    imageUrl = imgUrl,
                                    thumbnailUrl = imgUrl,
                                    sourcePageUrl = normUrl,
                                    domain = entity.domainHost,
                                    width = 1024,
                                    height = 680,
                                    mimeType = "image/jpeg",
                                    authorOrLicense = "24/7 Live Feed • ${entity.domainHost} ($categoryLabel)",
                                    sourceNode = entity.domainHost,
                                    score = 94.0 - idx
                                )
                                tokens.forEach { t ->
                                    crawledImageTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                                }
                            }
                        }
                        post.videoUrls.take(2).forEachIndexed { idx, vidUrl ->
                            if (inMemoryCrawledVideos.size < 8_000) {
                                val key = vidUrl.lowercase(Locale.US)
                                inMemoryCrawledVideos[key] = VideoSearchResult(
                                    id = "feed24x7_vid_${key.hashCode()}_$idx",
                                    title = post.title.take(120),
                                    description = post.description.take(220),
                                    thumbnailUrl = post.imageUrls.firstOrNull().orEmpty(),
                                    videoPageUrl = normUrl,
                                    directStreamUrl = vidUrl.takeIf { it.endsWith(".mp4", true) || it.endsWith(".m3u8", true) },
                                    creator = "${entity.domainHost} ($categoryLabel)",
                                    durationOrFormat = "Live Feed Video",
                                    viewsOrDownloads = "24/7 Indexed",
                                    publishedDate = post.publishedHint.ifBlank { "Today" },
                                    sourceNode = entity.domainHost,
                                    score = 93.0 - idx
                                )
                                tokens.forEach { t ->
                                    crawledVideoTokenIndex.computeIfAbsent(t) { ConcurrentHashMap.newKeySet() }.add(key)
                                }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        indexedCounter.get()
    }

    private suspend fun crawlSingleTask(task: CrawlQueueEntity): Boolean {
        if (shouldPauseBackgroundCrawl()) return false
        val now = System.currentTimeMillis()
        val policy = fetchOrLoadRobotsPolicy(task.domainHost)
        val path = runCatching { URI(task.url).rawPath.orEmpty().ifBlank { "/" } }.getOrDefault("/")
        if (!policy.isPathAllowed(path)) {
            val blockedItem = task.copy(status = "done", lastCrawledAt = now, lastError = "Disallowed by robots.txt")
            inMemoryQueue[task.url] = blockedItem
            dao?.upsertCrawlQueueItem(blockedItem)
            appendLog("Skipped (robots.txt): ${task.url}")
            return false
        }

        // Strict per-host politeness delay
        val lastHit = hostLastFetchMs[task.domainHost] ?: 0L
        val waitMs = (policy.crawlDelayMs - (System.currentTimeMillis() - lastHit)).coerceAtLeast(0L)
        if (waitMs in 1..4000L) delay(waitMs)
        hostLastFetchMs[task.domainHost] = System.currentTimeMillis()

        val crawlingItem = task.copy(status = "crawling")
        inMemoryQueue[task.url] = crawlingItem
        dao?.upsertCrawlQueueItem(crawlingItem)

        val fetched = fetchWithBackoff(task.url)
        if (fetched == null) {
            val nextRetries = task.retryCount + 1
            val failed = task.copy(
                status = if (nextRetries >= 3) "failed" else "pending",
                retryCount = nextRetries,
                nextCrawlAt = System.currentTimeMillis() + (nextRetries * 10 * 60_000L),
                lastError = "Fetch timeout or non-200 status"
            )
            inMemoryQueue[task.url] = failed
            dao?.upsertCrawlQueueItem(failed)
            _telemetry.update { it.copy(failedRequestsCount = it.failedRequestsCount + 1) }
            appendLog("Failed (${failed.retryCount}/3): ${task.url}")
            return false
        }

        val (html, loadMs) = fetched
        val extracted = extractCleanContentFromHtml(task.url, html, loadMs)

        // Duplicate / near-duplicate check via SHA-256 + SimHash64
        val isExactDup = seenContentHashes.contains(extracted.contentHashSha256)
        val isNearDup = !isExactDup && SimHash64.isNearDuplicate(extracted.simHash64, seenSimHashes, maxHammingThreshold = 3)
        if (isExactDup || isNearDup) {
            val doneDup = task.copy(
                status = "done",
                lastCrawledAt = System.currentTimeMillis(),
                nextCrawlAt = System.currentTimeMillis() + task.recrawlIntervalHours * 3_600_000L
            )
            inMemoryQueue[task.url] = doneDup
            dao?.upsertCrawlQueueItem(doneDup)
            _telemetry.update { it.copy(duplicatePagesSkipped = it.duplicatePagesSkipped + 1) }
            appendLog("Duplicate skipped (hash match): ${extracted.canonicalUrl}")
            return false
        }

        seenContentHashes.add(extracted.contentHashSha256)
        seenSimHashes.add(extracted.simHash64)

        val existingInbound = dao?.countInboundLinksForUrl(extracted.canonicalUrl) ?: 0
        val pageEntity = CrawledPageEntity(
            url = extracted.requestedUrl,
            canonicalUrl = extracted.canonicalUrl,
            domainHost = extracted.domainHost,
            title = extracted.title,
            metaDescription = extracted.metaDescription,
            bodyText = extracted.bodyText,
            headingsH1H3 = extracted.headingsH1H3.joinToString(" | "),
            publishedAt = extracted.publishedAtMs,
            modifiedAt = extracted.modifiedAtMs,
            language = extracted.language,
            schemaEntitiesJson = extracted.schemaEntities.joinToString(","),
            contentHashSha256 = extracted.contentHashSha256,
            simHash64 = extracted.simHash64,
            inboundLinkCount = existingInbound,
            adSpamDensity = extracted.adSpamDensity,
            loadTimeMs = extracted.loadTimeMs,
            crawledAt = System.currentTimeMillis()
        )
        indexCrawledPageTokens(pageEntity)
        dao?.upsertPage(pageEntity)

        // Also index straight into the main SearchIndexDao + 24/7 media index so Room BM25 & media stay live-synced
        val curatedSite = PivaMasterDirectoryEngine.lookupByDomain(pageEntity.domainHost)
        val totalCats = PivaMasterDirectoryEngine.getAllCategories().size.coerceAtLeast(230)
        val curatedDa = if (curatedSite != null) {
            (0.96 - (curatedSite.rankInCategory * 0.002)).coerceIn(0.84, 0.97)
        } else {
            (0.78 + (existingInbound * 0.01)).coerceIn(0.75, 0.96)
        }
        extractAndIndexMediaFromHtml(
            pageUrl = pageEntity.canonicalUrl,
            title = pageEntity.title,
            domainHost = pageEntity.domainHost,
            rawHtml = html,
            categoryHint = curatedSite?.categoryName.orEmpty()
        )
        extractAndIndexSocialProfilesFromHtml(
            pageUrl = pageEntity.canonicalUrl,
            title = pageEntity.title,
            domainHost = pageEntity.domainHost,
            rawHtml = html,
            categoryHint = curatedSite?.categoryName.orEmpty()
        )
        appContext?.let { ctx ->
            val searchDao = SearchIndexDatabase.getInstance(ctx).searchIndexDao()
            searchDao.upsertDocument(
                IndexedDocumentEntity(
                    url = pageEntity.canonicalUrl,
                    title = pageEntity.title,
                    domain = pageEntity.domainHost,
                    snippet = pageEntity.metaDescription.ifBlank { pageEntity.bodyText.take(240) },
                    keywords = (listOfNotNull(curatedSite?.categoryName) + extracted.headingsH1H3.take(5)).joinToString(", "),
                    category = "WEBSITE",
                    sourceNode = curatedSite?.let { "$totalCats-Cat Live Post • ${it.categoryName}" } ?: "Piva 24/7 Local Crawler",
                    domainAuthority = curatedDa
                )
            )
        }

        // Discover & index whole site posts via RSS/Atom feeds + sitemap.xml (up to 20 posts/site)
        runCatching {
            discoverAndIndexWholeSitePosts(
                pageUrl = pageEntity.canonicalUrl,
                domainHost = pageEntity.domainHost,
                rawHtml = html,
                policy = policy,
                categoryHint = curatedSite?.categoryName.orEmpty(),
                curatedDa = curatedDa
            )
        }

        // Record outbound links into `link_graph`, increment target inbound counts,
        // and enqueue up to 12 same-domain article/post URLs so whole posts & pages from every listed site get indexed!
        val linkEdges = extracted.outboundLinks.map { (targetUrl, anchor) ->
            LinkGraphEntity(
                sourceUrl = pageEntity.canonicalUrl,
                targetUrl = targetUrl,
                targetDomain = extractHost(targetUrl),
                anchorText = anchor
            )
        }
        if (linkEdges.isNotEmpty()) {
            dao?.insertLinkEdges(linkEdges)
            var enqueuedPosts = 0
            val postNow = System.currentTimeMillis()
            linkEdges.forEach { edge ->
                dao?.incrementPageInboundLinks(edge.targetUrl)
                dao?.incrementDomainInboundLinks(edge.targetDomain)
                if (enqueuedPosts < 12 &&
                    edge.targetDomain == pageEntity.domainHost &&
                    isIndexablePostUrl(edge.targetUrl)
                ) {
                    val normPost = normalizeUrl(edge.targetUrl)
                    if (normPost != null && !inMemoryQueue.containsKey(normPost) && inMemoryQueue.size < 10_000) {
                        val postTask = CrawlQueueEntity(
                            url = normPost,
                            priorityScore = (curatedDa * 92.0).coerceIn(72.0, 94.0),
                            domainHost = edge.targetDomain,
                            lastCrawledAt = 0L,
                            nextCrawlAt = postNow + ((enqueuedPosts + 1) * 1200L),
                            status = "pending",
                            retryCount = 0,
                            recrawlIntervalHours = task.recrawlIntervalHours
                        )
                        inMemoryQueue[normPost] = postTask
                        dao?.upsertCrawlQueueItem(postTask)
                        enqueuedPosts++
                    }
                }
            }
        }

        // Schedule next recrawl cleanly
        val nextCrawl = System.currentTimeMillis() + (task.recrawlIntervalHours * 3_600_000L)
        val doneItem = task.copy(
            status = "done",
            lastCrawledAt = System.currentTimeMillis(),
            nextCrawlAt = nextCrawl,
            lastError = ""
        )
        inMemoryQueue[task.url] = doneItem
        dao?.upsertCrawlQueueItem(doneItem)

        crawlTimestampsWindow.add(System.currentTimeMillis())
        appendLog("Indexed: ${pageEntity.title.take(42)} (${pageEntity.domainHost})")
        return true
    }

    internal fun isIndexablePostUrl(rawUrl: String): Boolean {
        val lower = rawUrl.lowercase(Locale.US)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        val path = runCatching { URI(rawUrl).rawPath.orEmpty().trim('/') }.getOrDefault("")
        if (path.length < 4 || !path.contains("/") && path.length < 8) return false
        val skipMarkers = listOf(
            "/login", "/signin", "/sign-in", "/signup", "/register", "/cart", "/checkout",
            "/account", "/privacy", "/terms", "/cookie", "/contact", "/about-us",
            "/search", "/subscribe", "/newsletter", "/wp-admin", "/feed",
            ".pdf", ".zip", ".jpg", ".jpeg", ".png", ".gif", ".svg", ".mp4", ".mp3", ".css", ".js"
        )
        return skipMarkers.none { lower.contains(it) }
    }

    private suspend fun fetchOrLoadRobotsPolicy(domainHost: String): CrawlerRobotsPolicy {
        robotsCache[domainHost]?.let { return it }
        val existing = dao?.getDomain(domainHost)
        if (existing != null && (System.currentTimeMillis() - existing.lastRobotsCheckedAt) < 86_400_000L) {
            val parsed = parseRobotsTxt(domainHost, existing.robotsTxtRaw)
            robotsCache[domainHost] = parsed
            return parsed
        }
        val rawRobots = runCatching {
            val req = Request.Builder().url("https://$domainHost/robots.txt").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty().take(32_000) else ""
            }
        }.getOrDefault("")

        val parsed = parseRobotsTxt(domainHost, rawRobots)
        robotsCache[domainHost] = parsed
        dao?.upsertDomain(
            DomainEntity(
                domainHost = domainHost,
                robotsTxtRaw = rawRobots,
                crawlDelayMs = parsed.crawlDelayMs,
                sitemapsJson = parsed.sitemapUrls.joinToString(","),
                trustScore = if (domainHost.endsWith(".edu") || domainHost.endsWith(".gov")) 0.94 else 0.78,
                inboundDomainLinks = existing?.inboundDomainLinks ?: 0,
                lastRobotsCheckedAt = System.currentTimeMillis(),
                pagesCrawledCount = (existing?.pagesCrawledCount ?: 0) + 1
            )
        )
        return parsed
    }

    private suspend fun fetchWithBackoff(url: String): Pair<String, Long>? {
        for (attempt in 0..1) {
            if (com.example.ui.SafeWebViewSupport.isLiveBrowserActive()) return null
            val started = System.currentTimeMillis()
            val html = runCatching {
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.US)
                    if (contentType.isNotBlank() && !contentType.contains("text/html") && !contentType.contains("xhtml")) {
                        return@use null
                    }
                    val stream = resp.body?.byteStream() ?: return@use null
                    val bytes = readBoundedStreamBytes(stream, maxBytes = 180_000)
                    if (bytes.isEmpty()) null else String(bytes, Charsets.UTF_8)
                }
            }.getOrNull()
            if (!html.isNullOrBlank()) {
                return html to (System.currentTimeMillis() - started).coerceAtLeast(1L)
            }
            if (attempt == 0) delay(400L)
        }
        return null
    }

    private fun appendLog(entry: String) {
        _telemetry.update { cur ->
            cur.copy(
                lastCrawledUrl = entry,
                recentLog = (listOf(entry) + cur.recentLog).take(12)
            )
        }
    }

    private fun refreshTelemetry() {
        val now = System.currentTimeMillis()
        val oneHourAgo = now - 3_600_000L
        crawlTimestampsWindow.removeAll { it < oneHourAgo }
        val pendingCount = inMemoryQueue.values.count { it.status == "pending" || it.status == "crawling" }
        val doneCount = inMemoryPages.size
        val domainsCount = (inMemoryPages.values.map { it.domainHost } + inMemoryQueue.values.map { it.domainHost })
            .filter { it.isNotBlank() }
            .distinct()
            .size
        _telemetry.update { cur ->
            val totalAttempts = (doneCount + cur.failedRequestsCount).coerceAtLeast(1)
            val errRate = ((cur.failedRequestsCount.toDouble() / totalAttempts) * 100.0 * 10.0).toInt() / 10.0
            cur.copy(
                pagesCrawledTotal = doneCount,
                pagesPerHour = crawlTimestampsWindow.size,
                queueDepth = pendingCount,
                activeDomainsCount = domainsCount,
                indexSize = doneCount,
                errorRatePercent = errRate
            )
        }
    }

    /**
     * PART 2: Modern Hybrid Search Ranking Function
     * Normalized composite score combining:
     * - Lexical BM25 over Title, Headings, URL, Body (0.35)
     * - Semantic / Intent Relevance via 128-dim cosine similarity (0.20)
     * - Authority Signal via inbound link graph weight + domain trust (0.20)
     * - Freshness Decay for time-sensitive queries (0.15)
     * - Page Quality Signal: clean structure, fast load, low ad/spam density (0.10)
     * + Local user `domain_preferences`: Boost (+0.30) or Block (excluded).
     */
    fun rankPagesWithHybridFormula(
        query: String,
        pages: List<CrawledPageEntity>,
        domainPreferences: Map<String, DomainPreferenceEntity> = PivaBrowserEcosystemStore.getDomainPreferencesMap(),
        domainTrustMap: Map<String, Double> = emptyMap(),
        nowMs: Long = System.currentTimeMillis()
    ): List<HybridRankedPage> {
        val cleanedQuery = query.trim()
        if (cleanedQuery.isBlank() || pages.isEmpty()) return emptyList()

        val lowerQuery = cleanedQuery.lowercase(Locale.US)
        val isTimeSensitive = listOf("news", "today", "latest", "2026", "price", "update", "breaking", "score", "weather")
            .any { lowerQuery.contains(it) }
        val queryVec = PivaHybridLinkRanker.embedText128(cleanedQuery)

        // Filter out locally BLOCKED domains first
        val eligible = pages.filter { page ->
            val host = page.domainHost.lowercase(Locale.US).removePrefix("www.")
            val pref = domainPreferences.entries.firstOrNull { host == it.key || host.endsWith(".${it.key}") }?.value
            pref?.action != "BLOCK"
        }
        if (eligible.isEmpty()) return emptyList()

        val rawBm25Scores = eligible.associate { page ->
            val bm = Bm25RankingEngine.scoreDocument(
                rawQuery = cleanedQuery,
                title = page.title,
                snippet = "${page.headingsH1H3} ${page.metaDescription} ${page.bodyText.take(600)}",
                urlOrDomain = "${page.domainHost} ${page.canonicalUrl}",
                baseDomainAuthority = domainTrustMap[page.domainHost] ?: 0.80
            )
            page.canonicalUrl to bm.bm25Score
        }
        val maxBm25 = rawBm25Scores.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

        return eligible.map { page ->
            val host = page.domainHost.lowercase(Locale.US).removePrefix("www.")
            val bm25Norm = ((rawBm25Scores[page.canonicalUrl] ?: 0.0) / maxBm25).coerceIn(0.0, 1.0)

            val docVec = PivaHybridLinkRanker.embedText128("${page.title} ${page.headingsH1H3} ${page.metaDescription}")
            val semanticNorm = PivaHybridLinkRanker.cosineSimilarity(queryVec, docVec).coerceIn(0.0, 1.0)

            val linkAuth = (ln(1.0 + page.inboundLinkCount.coerceAtLeast(0)) / ln(101.0)).coerceIn(0.0, 1.0)
            val trustAuth = (domainTrustMap[host] ?: 0.78).coerceIn(0.0, 1.0)
            val authorityNorm = (linkAuth * 0.55 + trustAuth * 0.45).coerceIn(0.0, 1.0)

            val ageDays = ((nowMs - page.modifiedAt.coerceAtLeast(page.crawledAt)).coerceAtLeast(0L) / 86_400_000.0)
            val halfLifeDays = if (isTimeSensitive) 3.0 else 90.0
            val freshnessNorm = exp(-0.693 * (ageDays / halfLifeDays)).coerceIn(0.0, 1.0)

            val speedQuality = (1.0 - (page.loadTimeMs.coerceAtMost(4000L) / 4000.0)).coerceIn(0.1, 1.0)
            val structureQuality = if (page.headingsH1H3.isNotBlank() && page.bodyText.length >= 200) 1.0 else 0.55
            val lowSpamQuality = (1.0 - page.adSpamDensity).coerceIn(0.0, 1.0)
            val qualityNorm = (speedQuality * 0.35 + structureQuality * 0.30 + lowSpamQuality * 0.35).coerceIn(0.0, 1.0)

            val pref = domainPreferences.entries.firstOrNull { host == it.key || host.endsWith(".${it.key}") }?.value
            val localDelta = if (pref?.action == "BOOST") pref.weightDelta.coerceIn(0.10, 0.50) else 0.0

            val composite = (
                bm25Norm * 0.35 +
                    semanticNorm * 0.20 +
                    authorityNorm * 0.20 +
                    freshnessNorm * 0.15 +
                    qualityNorm * 0.10 +
                    localDelta
                )
            HybridRankedPage(
                page = page,
                compositeScore = (composite * 1000.0).toInt() / 1000.0,
                bm25Normalized = bm25Norm,
                semanticNormalized = semanticNorm,
                authorityNormalized = authorityNorm,
                freshnessNormalized = freshnessNorm,
                qualityNormalized = qualityNorm,
                localDomainDelta = localDelta
            )
        }.sortedByDescending { it.compositeScore }
    }
}

/**
 * WorkManager periodic background worker for 24/7 polite crawling while connected & battery is healthy.
 */
class PivaContinuousCrawlerWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        if (com.example.ui.SafeWebViewSupport.isLiveBrowserActive()) {
            return Result.success()
        }
        PivaContinuousCrawlerEngine.initialize(applicationContext)
        return runCatching {
            PivaContinuousCrawlerEngine.runSingleCrawlCycle(maxBatchSize = 6)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
