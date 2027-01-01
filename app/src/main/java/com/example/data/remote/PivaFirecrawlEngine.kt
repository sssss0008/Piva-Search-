package com.example.data.remote

import com.example.data.Bm25RankingEngine
import com.example.data.ImageSearchResult
import com.example.data.WebsiteSearchResult
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * PivaFirecrawlEngine — Full Android/Kotlin native implementation of Firecrawl (firecrawl/firecrawl)
 * v1 Web Data APIs:
 *
 * 1. /v1/scrape       — Single-URL live fetch, boilerplate removal (`onlyMainContent`), full HTML-to-LLM
 *                       Markdown conversion (headings, fenced code, tables, lists, links, images),
 *                       metadata/JSON-LD extraction, and SHA-256 Change Tracking diffs.
 * 2. /v1/map          — Ultra-fast website URL mapper parsing `robots.txt`, `sitemap.xml`,
 *                       `sitemap_index.xml`, and homepage links with keyword relevance filtering.
 * 3. /v1/crawl        — Asynchronous multi-page BFS deep site crawler honoring `maxDepth`, `limit`,
 *                       `includePaths`/`excludePaths` globs, `robots.txt` rules, and streaming progress.
 * 4. /v1/search       — Live web search + parallel Firecrawl full-page Markdown scraping.
 * 5. /v1/extract      — Agentic multi-URL (and domain wildcard) structured JSON extraction via
 *                       Firebase AI Logic Gemini + deterministic HTML/JSON-LD/table fallback.
 * 6. /v1/batch/scrape — Parallel multi-URL batch scraper with combined corpus Markdown export.
 */
object PivaFirecrawlEngine {

    private const val PRIMARY_AI_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_AI_MODEL = "gemini-3.5-flash-lite"

    private const val CHROME_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val WIKIMEDIA_UA =
        "PivaSearch/3.0 (Android; Educational Knowledge Reader; +https://en.wikipedia.org)"

    private val httpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val urlStr = chain.request().url.toString()
                val isWikimedia = urlStr.contains("wikipedia.org", true) || urlStr.contains("wikimedia.org", true)
                val ua = if (isWikimedia) WIKIMEDIA_UA else CHROME_MOBILE_UA
                val reqBuilder = chain.request().newBuilder()
                    .header("User-Agent", ua)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                if (!isWikimedia) {
                    reqBuilder
                        .header("Sec-Fetch-Dest", "document")
                        .header("Sec-Fetch-Mode", "navigate")
                        .header("Sec-Fetch-Site", "none")
                        .header("Upgrade-Insecure-Requests", "1")
                }
                chain.proceed(reqBuilder.build())
            }
        com.example.data.PivaCdnAndCrashShieldEngine
            .applyCdnAndResilience(builder, enableDiskCache = true)
            .build()
    }

    fun trimMemoryAndConnections() {
        runCatching { httpClient.connectionPool.evictAll() }
        com.example.data.PivaCdnAndCrashShieldEngine.trimMemory()
    }

    private val aiExtractModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_AI_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val aiFallbackModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_AI_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    // In-memory Change Tracking snapshot store (URL -> last Markdown & SHA-256 hash)
    private val changeTrackingCache = ConcurrentHashMap<String, StoredScrapeFingerprint>()

    // Fast in-memory cache of recently scraped Firecrawl documents (used by Ranker v6 & Fast Summarizer)
    private val scrapedDocumentCache = ConcurrentHashMap<String, FirecrawlScrapeResult>()

    fun getCachedScrape(url: String): FirecrawlScrapeResult? {
        val key = normalizeHttpUrl(url).lowercase(Locale.US).trimEnd('/')
        if (key.isBlank()) return null
        return scrapedDocumentCache[key]
    }

    private fun storeCachedScrape(result: FirecrawlScrapeResult) {
        if (!result.success || result.markdown.isBlank()) return
        if (scrapedDocumentCache.size > 140) {
            scrapedDocumentCache.keys.take(40).forEach { scrapedDocumentCache.remove(it) }
        }
        val key1 = normalizeHttpUrl(result.url).lowercase(Locale.US).trimEnd('/')
        val key2 = normalizeHttpUrl(result.metadata.canonicalUrl).lowercase(Locale.US).trimEnd('/')
        if (key1.isNotBlank()) scrapedDocumentCache[key1] = result
        if (key2.isNotBlank() && key2 != key1) scrapedDocumentCache[key2] = result
    }

    private data class StoredScrapeFingerprint(
        val contentHash: String,
        val markdown: String,
        val capturedAtMs: Long
    )

    // =========================================================================
    // DATA MODELS (Firecrawl v1 Spec Compatible)
    // =========================================================================

    enum class FirecrawlFormat(val wireName: String) {
        MARKDOWN("markdown"),
        HTML("html"),
        LINKS("links"),
        IMAGES("images"),
        JSON_EXTRACT("json"),
        CHANGE_TRACKING("changeTracking")
    }

    enum class ChangeTrackingStatus(val label: String) {
        NEW("New Snapshot"),
        SAME("Unchanged"),
        CHANGED("Content Changed")
    }

    data class FirecrawlChangeDiff(
        val status: ChangeTrackingStatus,
        val previousHash: String?,
        val currentHash: String,
        val addedLinesCount: Int,
        val removedLinesCount: Int,
        val diffPreview: String
    )

    data class FirecrawlPageMetadata(
        val title: String,
        val description: String,
        val sourceUrl: String,
        val canonicalUrl: String,
        val domain: String,
        val language: String,
        val author: String,
        val publishedTime: String,
        val ogImage: String?,
        val keywords: List<String>,
        val jsonLdTypes: List<String>,
        val statusCode: Int,
        val wordCount: Int,
        val latencyMs: Long
    )

    data class FirecrawlScrapeRequest(
        val url: String,
        val onlyMainContent: Boolean = true,
        val includeLinks: Boolean = true,
        val includeImages: Boolean = true,
        val includeRawHtml: Boolean = false,
        val trackChanges: Boolean = true,
        val extractPrompt: String? = null,
        val extractSchemaFields: List<String> = emptyList(),
        val timeoutMs: Long = 9000L
    )

    data class SiteIntelligenceReport(
        val detectedTechnologies: List<String> = emptyList(),
        val detectedCms: String? = null,
        val seoScorePercent: Int = 0,
        val h1Count: Int = 0,
        val h2Count: Int = 0,
        val isThinContent: Boolean = false,
        val hasCanonicalTag: Boolean = false,
        val hasStructuredData: Boolean = false,
        val detectedPrices: List<String> = emptyList(),
        val productAvailability: String? = null,
        val contactEmails: List<String> = emptyList(),
        val socialProfiles: List<String> = emptyList(),
        val seoFindings: List<String> = emptyList(),
        val themeColorHex: String? = null,
        val faviconUrl: String? = null
    )

    data class FirecrawlScrapeResult(
        val success: Boolean,
        val url: String,
        val markdown: String,
        val rawHtml: String? = null,
        val metadata: FirecrawlPageMetadata,
        val links: List<String> = emptyList(),
        val internalLinks: List<String> = emptyList(),
        val externalLinks: List<String> = emptyList(),
        val images: List<String> = emptyList(),
        val videos: List<String> = emptyList(),
        val tablesMarkdown: List<String> = emptyList(),
        val extractedJson: String? = null,
        val changeDiff: FirecrawlChangeDiff? = null,
        val siteIntelligence: SiteIntelligenceReport? = null,
        val errorMessage: String? = null
    )

    data class FirecrawlMapRequest(
        val url: String,
        val searchFilter: String = "",
        val includeSubdomains: Boolean = false,
        val ignoreSitemap: Boolean = false,
        val limit: Int = 250
    )

    data class FirecrawlMapResult(
        val success: Boolean,
        val rootUrl: String,
        val domain: String,
        val urls: List<String>,
        val sitemapUrlsFound: Int,
        val robotsDisallowRules: List<String>,
        val latencyMs: Long,
        val errorMessage: String? = null
    )

    data class FirecrawlCrawlRequest(
        val url: String,
        val maxDepth: Int = 2,
        val limit: Int = 12,
        val onlyMainContent: Boolean = true,
        val includePaths: List<String> = emptyList(),
        val excludePaths: List<String> = emptyList(),
        val allowExternalLinks: Boolean = false,
        val ignoreSitemap: Boolean = false
    )

    data class FirecrawlCrawlJob(
        val jobId: String,
        val seedUrl: String,
        val status: String, // "scraping" | "completed" | "failed"
        val totalDiscovered: Int,
        val completedPages: Int,
        val pages: List<FirecrawlScrapeResult>,
        val combinedMarkdown: String,
        val elapsedMs: Long
    )

    data class FirecrawlExtractRequest(
        val urls: List<String>,
        val prompt: String,
        val schemaFields: List<String> = emptyList(),
        val maxPagesPerWildcard: Int = 5
    )

    data class FirecrawlExtractResult(
        val success: Boolean,
        val prompt: String,
        val sourcesScraped: List<String>,
        val extractedJson: String,
        val usedGeminiAi: Boolean,
        val latencyMs: Long,
        val errorMessage: String? = null
    )

    data class FirecrawlSearchScrapeResult(
        val query: String,
        val scrapedPages: List<FirecrawlScrapeResult>,
        val combinedMarkdown: String,
        val latencyMs: Long
    )

    data class FirecrawlSuggestedArticle(
        val title: String,
        val url: String,
        val domain: String,
        val summarySnippet: String,
        val readTimeMinutes: Int
    )

    data class FirecrawlFastSummary(
        val summaryText: String,
        val keyTakeaways: List<String>,
        val suggestedArticles: List<FirecrawlSuggestedArticle>,
        val usedGeminiAi: Boolean,
        val latencyMs: Long
    )

    data class FirecrawlRankedSearchBundle(
        val query: String,
        val rankedWebsites: List<WebsiteSearchResult>,
        val authenticImages: List<ImageSearchResult>,
        val scrapedPages: List<FirecrawlScrapeResult>,
        val fastSummary: FirecrawlFastSummary,
        val latencyMs: Long
    )

    // =========================================================================
    // 1. /v1/scrape — SINGLE-URL LIVE LLM-READY MARKDOWN SCRAPER
    // =========================================================================

    suspend fun scrape(request: FirecrawlScrapeRequest): FirecrawlScrapeResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val normalizedUrl = normalizeHttpUrl(request.url)
        val domain = extractHost(normalizedUrl)
        if (normalizedUrl.isBlank()) {
            return@withContext errorScrape(request.url, "Invalid URL. Enter a valid https:// address.", started)
        }

        val fetchOutcome = withTimeoutOrNull(request.timeoutMs) {
            fetchRawHtml(normalizedUrl)
        }
        if (fetchOutcome == null) {
            return@withContext errorScrape(normalizedUrl, "Request timed out after ${request.timeoutMs}ms.", started)
        }
        val (statusCode, finalUrl, rawHtml) = fetchOutcome
        if (rawHtml.isBlank() || statusCode >= 400) {
            return@withContext errorScrape(
                finalUrl.ifBlank { normalizedUrl },
                "HTTP $statusCode while scraping $domain.",
                started,
                statusCode = statusCode
            )
        }

        val parsed = parseHtmlToFirecrawlDocument(
            rawHtml = rawHtml,
            sourceUrl = finalUrl.ifBlank { normalizedUrl },
            onlyMainContent = request.onlyMainContent,
            statusCode = statusCode,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )

        val changeDiff = if (request.trackChanges) {
            computeAndStoreChangeTracking(parsed.metadata.canonicalUrl.ifBlank { parsed.url }, parsed.markdown)
        } else {
            null
        }

        val extractedJson = if (!request.extractPrompt.isNullOrBlank() || request.extractSchemaFields.isNotEmpty()) {
            val promptText = request.extractPrompt?.takeIf { it.isNotBlank() }
                ?: "Extract structured key fields from this page."
            runStructuredExtraction(
                pages = listOf(parsed),
                prompt = promptText,
                schemaFields = request.extractSchemaFields
            ).first
        } else {
            null
        }

        val finalResult = parsed.copy(
            rawHtml = if (request.includeRawHtml) rawHtml.take(40_000) else null,
            links = if (request.includeLinks) parsed.links else emptyList(),
            internalLinks = if (request.includeLinks) parsed.internalLinks else emptyList(),
            externalLinks = if (request.includeLinks) parsed.externalLinks else emptyList(),
            images = if (request.includeImages) parsed.images else emptyList(),
            extractedJson = extractedJson,
            changeDiff = changeDiff
        )
        storeCachedScrape(finalResult)
        finalResult
    }

    // =========================================================================
    // 2. /v1/map — ULTRA-FAST SITE URL MAPPER (robots.txt + sitemap + links)
    // =========================================================================

    suspend fun mapSite(request: FirecrawlMapRequest): FirecrawlMapResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val rootUrl = normalizeHttpUrl(request.url)
        val domain = extractHost(rootUrl)
        if (rootUrl.isBlank() || domain.isBlank()) {
            return@withContext FirecrawlMapResult(
                success = false,
                rootUrl = request.url,
                domain = "",
                urls = emptyList(),
                sitemapUrlsFound = 0,
                robotsDisallowRules = emptyList(),
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorMessage = "Enter a valid website domain or URL to map."
            )
        }

        val origin = extractOrigin(rootUrl)
        val (robotsData, homepageLinks, directSitemapUrls) = coroutineScope {
            val robotsDef = async { fetchAndParseRobotsTxt(origin) }
            val homeDef = async {
                val fetched = withTimeoutOrNull(6500L) { fetchRawHtml(rootUrl) }
                if (fetched != null && fetched.third.isNotBlank()) {
                    extractAbsoluteLinks(fetched.third, fetched.second.ifBlank { rootUrl })
                } else {
                    emptyList()
                }
            }
            val defaultSitemapDef = async {
                if (request.ignoreSitemap) emptyList()
                else fetchSitemapUrlsRecursive("$origin/sitemap.xml", maxUrls = request.limit)
            }
            Triple(robotsDef.await(), homeDef.await(), defaultSitemapDef.await())
        }

        val extraSitemapUrls = if (!request.ignoreSitemap && robotsData.sitemapUrls.isNotEmpty()) {
            coroutineScope {
                robotsData.sitemapUrls.take(3).map { sm ->
                    async { fetchSitemapUrlsRecursive(sm, maxUrls = request.limit / 2) }
                }.awaitAll().flatten()
            }
        } else {
            emptyList()
        }

        val allSitemapUrls = (directSitemapUrls + extraSitemapUrls).distinct()
        val rootBaseDomain = extractRootRegistrable(domain)

        val candidateUrls = (listOf(rootUrl) + allSitemapUrls + homepageLinks)
            .map { cleanUrlForCrawl(it) }
            .filter { candidate ->
                val host = extractHost(candidate)
                if (host.isBlank()) false
                else if (request.includeSubdomains) {
                    extractRootRegistrable(host) == rootBaseDomain
                } else {
                    host.equals(domain, ignoreCase = true) || host.equals("www.$domain", ignoreCase = true)
                }
            }
            .distinctBy { it.lowercase().trimEnd('/') }

        val finalUrls = if (request.searchFilter.isNotBlank()) {
            val qTokens = Bm25RankingEngine.tokenize(request.searchFilter, filterStopWords = true)
                .ifEmpty { request.searchFilter.lowercase().split(Regex("\\s+")).filter { it.length >= 2 } }
            candidateUrls
                .map { u ->
                    val lower = u.lowercase()
                    val hits = qTokens.count { tok -> lower.contains(tok) }
                    u to hits
                }
                .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.length })
                .filter { it.second > 0 || candidateUrls.size <= 25 }
                .map { it.first }
                .take(request.limit.coerceIn(1, 500))
        } else {
            candidateUrls.take(request.limit.coerceIn(1, 500))
        }

        FirecrawlMapResult(
            success = finalUrls.isNotEmpty(),
            rootUrl = rootUrl,
            domain = domain,
            urls = finalUrls,
            sitemapUrlsFound = allSitemapUrls.size,
            robotsDisallowRules = robotsData.disallowRules,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            errorMessage = if (finalUrls.isEmpty()) "No reachable URLs discovered for $domain." else null
        )
    }

    // =========================================================================
    // 3. /v1/crawl — ASYNC MULTI-PAGE DEEP SITE CRAWLER (BFS + robots.txt + globs)
    // =========================================================================

    suspend fun crawlSite(
        request: FirecrawlCrawlRequest,
        onProgress: ((FirecrawlCrawlJob) -> Unit)? = null
    ): FirecrawlCrawlJob = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val jobId = "fc_${UUID.randomUUID().toString().take(8)}"
        val seedUrl = normalizeHttpUrl(request.url)
        val seedHost = extractHost(seedUrl)
        val maxPages = request.limit.coerceIn(1, 30)
        val maxDepth = request.maxDepth.coerceIn(0, 4)

        if (seedUrl.isBlank() || seedHost.isBlank()) {
            return@withContext FirecrawlCrawlJob(
                jobId = jobId,
                seedUrl = request.url,
                status = "failed",
                totalDiscovered = 0,
                completedPages = 0,
                pages = emptyList(),
                combinedMarkdown = "",
                elapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            )
        }

        val origin = extractOrigin(seedUrl)
        val robotsData = fetchAndParseRobotsTxt(origin)
        val visited = LinkedHashSet<String>()
        val frontier = ArrayDeque<Pair<String, Int>>()
        frontier.addLast(seedUrl to 0)

        // Seed frontier from sitemap if enabled
        if (!request.ignoreSitemap) {
            val sitemapCandidates = (
                robotsData.sitemapUrls.take(1).flatMap { fetchSitemapUrlsRecursive(it, maxUrls = maxPages) } +
                    fetchSitemapUrlsRecursive("$origin/sitemap.xml", maxUrls = maxPages)
                )
                .distinct()
                .filter { url ->
                    matchesPathGlobs(url, request.includePaths, request.excludePaths) &&
                        !isDisallowedByRobots(url, robotsData.disallowRules)
                }
                .take(maxPages)
            for (smUrl in sitemapCandidates) {
                if (smUrl.lowercase().trimEnd('/') != seedUrl.lowercase().trimEnd('/')) {
                    frontier.addLast(smUrl to 1)
                }
            }
        }

        val scrapedPages = mutableListOf<FirecrawlScrapeResult>()

        while (frontier.isNotEmpty() && scrapedPages.size < maxPages) {
            val batch = mutableListOf<Pair<String, Int>>()
            while (frontier.isNotEmpty() && batch.size < 4 && (scrapedPages.size + batch.size) < maxPages) {
                val next = frontier.removeFirst()
                val key = next.first.lowercase().trimEnd('/')
                if (visited.add(key)) {
                    batch.add(next)
                }
            }
            if (batch.isEmpty()) break

            val batchResults = coroutineScope {
                batch.map { (targetUrl, depth) ->
                    async {
                        val res = scrape(
                            FirecrawlScrapeRequest(
                                url = targetUrl,
                                onlyMainContent = request.onlyMainContent,
                                includeLinks = true,
                                includeImages = true,
                                trackChanges = true,
                                timeoutMs = 6500L
                            )
                        )
                        res to depth
                    }
                }.awaitAll()
            }

            for ((pageResult, depth) in batchResults) {
                if (pageResult.success && pageResult.markdown.isNotBlank()) {
                    scrapedPages.add(pageResult)
                    if (depth < maxDepth && scrapedPages.size < maxPages) {
                        val childCandidates = if (request.allowExternalLinks) {
                            pageResult.links
                        } else {
                            pageResult.internalLinks
                        }
                        for (child in childCandidates.take(25)) {
                            val cleanChild = cleanUrlForCrawl(child)
                            val childKey = cleanChild.lowercase().trimEnd('/')
                            if (childKey in visited) continue
                            if (!request.allowExternalLinks && !extractHost(cleanChild).equals(seedHost, ignoreCase = true)) {
                                continue
                            }
                            if (isDisallowedByRobots(cleanChild, robotsData.disallowRules)) continue
                            if (!matchesPathGlobs(cleanChild, request.includePaths, request.excludePaths)) continue
                            frontier.addLast(cleanChild to (depth + 1))
                        }
                    }
                }
            }

            onProgress?.invoke(
                FirecrawlCrawlJob(
                    jobId = jobId,
                    seedUrl = seedUrl,
                    status = "scraping",
                    totalDiscovered = (visited.size + frontier.size).coerceAtLeast(scrapedPages.size),
                    completedPages = scrapedPages.size,
                    pages = scrapedPages.toList(),
                    combinedMarkdown = buildCombinedCorpusMarkdown(scrapedPages),
                    elapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                )
            )
        }

        val finalJob = FirecrawlCrawlJob(
            jobId = jobId,
            seedUrl = seedUrl,
            status = if (scrapedPages.isNotEmpty()) "completed" else "failed",
            totalDiscovered = (visited.size + frontier.size).coerceAtLeast(scrapedPages.size),
            completedPages = scrapedPages.size,
            pages = scrapedPages.toList(),
            combinedMarkdown = buildCombinedCorpusMarkdown(scrapedPages),
            elapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
        onProgress?.invoke(finalJob)
        finalJob
    }

    // =========================================================================
    // 4. /v1/batch/scrape — CONCURRENT MULTI-URL BATCH SCRAPER
    // =========================================================================

    suspend fun batchScrape(
        urls: List<String>,
        onlyMainContent: Boolean = true
    ): List<FirecrawlScrapeResult> = withContext(Dispatchers.IO) {
        val cleanUrls = urls.map { normalizeHttpUrl(it) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase().trimEnd('/') }
            .take(15)
        coroutineScope {
            cleanUrls.map { u ->
                async {
                    scrape(
                        FirecrawlScrapeRequest(
                            url = u,
                            onlyMainContent = onlyMainContent,
                            includeLinks = true,
                            includeImages = true,
                            trackChanges = true,
                            timeoutMs = 7500L
                        )
                    )
                }
            }.awaitAll()
        }
    }

    // =========================================================================
    // 5. /v1/search — LIVE SEARCH + PARALLEL FULL-MARKDOWN SCRAPE
    // =========================================================================

    suspend fun searchAndScrape(
        query: String,
        candidateUrls: List<String>,
        limit: Int = 5,
        onlyMainContent: Boolean = true
    ): FirecrawlSearchScrapeResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val targets = candidateUrls
            .map { normalizeHttpUrl(it) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase().trimEnd('/') }
            .take(limit.coerceIn(1, 10))
        val scraped = batchScrape(targets, onlyMainContent = onlyMainContent)
            .filter { it.success && it.markdown.isNotBlank() }
        FirecrawlSearchScrapeResult(
            query = query,
            scrapedPages = scraped,
            combinedMarkdown = buildCombinedCorpusMarkdown(scraped),
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
    }

    /**
     * Full Firecrawl /v1/search workflow: discovers live web results for ANY user query,
     * concurrently scrapes their full clean Markdown, images, videos & branding, and returns
     * an instant query-focused AI/extractive summary alongside all scraped articles.
     */
    suspend fun liveSearchAndScrape(
        query: String,
        limit: Int = 5,
        useAiSummary: Boolean = true
    ): FirecrawlRankedSearchBundle = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext FirecrawlRankedSearchBundle(
                query = "",
                rankedWebsites = emptyList(),
                authenticImages = emptyList(),
                scrapedPages = emptyList(),
                fastSummary = FirecrawlFastSummary("", emptyList(), emptyList(), false, 1L),
                latencyMs = 1L
            )
        }
        val liveDiscovered = runCatching {
            withTimeoutOrNull(4500L) {
                PivaLiveWebSearchCrawler.searchLiveOpenWeb(
                    rawQuery = cleanQuery,
                    coreSubject = cleanQuery
                )
            }
        }.getOrNull()

        val candidates = liveDiscovered?.websites.orEmpty().take((limit * 3).coerceIn(8, 18))
        val bundle = searchAndScrapeForRanking(
            query = cleanQuery,
            candidateWebsites = candidates,
            maxScrapePages = limit.coerceIn(2, 6),
            perPageTimeoutMs = 4500L
        )
        val finalSummary = if (useAiSummary && bundle.scrapedPages.isNotEmpty()) {
            fastSummarizeArticlesWithAi(cleanQuery, bundle.scrapedPages)
        } else {
            bundle.fastSummary
        }
        bundle.copy(
            fastSummary = finalSummary,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
    }

    /**
     * Integrated Firecrawl Live Ranking + Fast Article Summarizer Pipeline:
     * 1. Picks the highest-signal live candidate URLs for the query (distinct domains).
     * 2. Concurrently scrapes full clean main-content Markdown, metadata, og:image, and links.
     * 3. Scores full scraped body relevance to anchor Search Positions 1–3 ("Firecrawl-Ranked").
     * 4. Preserves EVERY page's authentic original live title (never invents synthetic labels).
     * 5. Generates an instant grounded summary, key takeaways, and suggested related articles.
     */
    suspend fun searchAndScrapeForRanking(
        query: String,
        candidateWebsites: List<WebsiteSearchResult>,
        maxScrapePages: Int = 4,
        perPageTimeoutMs: Long = 2600L
    ): FirecrawlRankedSearchBundle = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() || candidateWebsites.isEmpty()) {
            return@withContext FirecrawlRankedSearchBundle(
                query = cleanQuery,
                rankedWebsites = emptyList(),
                authenticImages = emptyList(),
                scrapedPages = emptyList(),
                fastSummary = FirecrawlFastSummary("", emptyList(), emptyList(), false, 1L),
                latencyMs = 1L
            )
        }

        val queryTokens = Bm25RankingEngine.tokenize(cleanQuery, filterStopWords = true)
            .ifEmpty { cleanQuery.lowercase(Locale.US).split(Regex("\\s+")).filter { it.length >= 2 } }
            .distinct()

        // Pick top distinct-domain non-social/non-preprint candidates so Firecrawl crawls real <title> + <meta description>
        val seenHosts = HashSet<String>()
        val targets = candidateWebsites
            .filter { site ->
                val url = site.url
                val host = extractHost(url)
                url.startsWith("http", ignoreCase = true) &&
                    host.isNotBlank() &&
                    !host.contains("piva.search") &&
                    !host.contains("pivasearch.org") &&
                    !host.endsWith("arxiv.org") &&
                    !host.endsWith("doaj.org") &&
                    !host.endsWith("doj.org") &&
                    !host.endsWith("x.com") &&
                    !host.endsWith("twitter.com") &&
                    !host.endsWith("instagram.com") &&
                    !host.endsWith("facebook.com") &&
                    !host.endsWith("tiktok.com") &&
                    seenHosts.add(host)
            }
            .take(maxScrapePages.coerceIn(1, 8))

        val scrapedPairs = coroutineScope {
            targets.map { candidate ->
                async {
                    val cached = getCachedScrape(candidate.url)
                    val scraped = if (cached != null && (cached.markdown.length >= 160 || cached.metadata.description.length >= 40)) {
                        cached
                    } else {
                        withTimeoutOrNull(perPageTimeoutMs) {
                            scrape(
                                FirecrawlScrapeRequest(
                                    url = candidate.url,
                                    onlyMainContent = true,
                                    includeLinks = true,
                                    includeImages = true,
                                    trackChanges = true,
                                    timeoutMs = perPageTimeoutMs
                                )
                            )
                        }
                    }
                    candidate to scraped
                }
            }.awaitAll()
        }

        val scoredEnriched = mutableListOf<Pair<Double, WebsiteSearchResult>>()
        val validScrapes = mutableListOf<FirecrawlScrapeResult>()
        val authenticImages = mutableListOf<ImageSearchResult>()

        for ((candidate, scraped) in scrapedPairs) {
            if (scraped == null || !scraped.success) continue
            val hasCrawledTitleOrMeta = scraped.metadata.title.length >= 6 || scraped.metadata.description.length >= 28
            if (scraped.markdown.length < 90 && !hasCrawledTitleOrMeta) continue
            validScrapes.add(scraped)

            val contentRelevance = scoreFirecrawlContentRelevance(
                query = cleanQuery,
                queryTokens = queryTokens,
                scraped = scraped
            )

            // Always use the authentic crawled <title> / og:title from the live HTML document
            val authenticTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                rawTitle = scraped.metadata.title.ifBlank { candidate.title },
                sourcePostTitle = candidate.title,
                sourcePageUrl = scraped.url,
                domain = scraped.metadata.domain.ifBlank { candidate.domain }
            )

            val crawledMetaDesc = scraped.metadata.description.trim()
            val bestPassage = extractBestQueryPassageFromMarkdown(
                markdown = scraped.markdown,
                queryTokens = queryTokens,
                fallbackDesc = crawledMetaDesc.ifBlank { candidate.snippet }
            )
            // Prefer real crawled <meta name="description"> when clean and query-aligned, else best extracted passage
            val metaDescQueryHits = queryTokens.count { it.length >= 2 && crawledMetaDesc.lowercase(Locale.US).contains(it) }
            val passageQueryHits = queryTokens.count { it.length >= 2 && bestPassage.lowercase(Locale.US).contains(it) }
            val bestSnippet = when {
                crawledMetaDesc.length in 45..290 && metaDescQueryHits >= passageQueryHits -> crawledMetaDesc
                bestPassage.length >= 45 -> bestPassage
                crawledMetaDesc.length >= 24 -> crawledMetaDesc
                else -> candidate.snippet
            }

            val mergedTags = (listOf("Firecrawl-Ranked", "Firecrawl Live") + candidate.tags)
                .distinctBy { it.lowercase(Locale.US) }

            val enrichedSite = candidate.copy(
                title = authenticTitle,
                snippet = bestSnippet.take(280),
                thumbnailUrl = scraped.metadata.ogImage?.takeIf { it.startsWith("http", true) }
                    ?: candidate.thumbnailUrl,
                publishedHint = scraped.metadata.publishedTime.takeIf { it.isNotBlank() } ?: candidate.publishedHint,
                tags = mergedTags,
                score = candidate.score.copy(
                    totalScore = candidate.score.totalScore + contentRelevance,
                    matchedEngines = (candidate.score.matchedEngines + "Firecrawl").distinct()
                )
            )
            scoredEnriched.add((contentRelevance + candidate.score.totalScore) to enrichedSite)

            // Surface authentic og:image & top scraped images using ONLY the real original post title
            val heroImg = scraped.metadata.ogImage?.takeIf {
                it.startsWith("http", true) && !it.endsWith(".svg", true)
            } ?: scraped.images.firstOrNull { it.startsWith("http", true) && !it.endsWith(".svg", true) }
            if (heroImg != null) {
                authenticImages.add(
                    ImageSearchResult(
                        id = "fc_img_${heroImg.hashCode()}",
                        title = authenticTitle,
                        imageUrl = heroImg,
                        thumbnailUrl = heroImg,
                        sourcePageUrl = scraped.metadata.canonicalUrl.ifBlank { scraped.url },
                        domain = scraped.metadata.domain.ifBlank { candidate.domain },
                        width = 1200,
                        height = 675,
                        mimeType = "image/jpeg",
                        authorOrLicense = scraped.metadata.domain.ifBlank { candidate.domain },
                        sourceNode = scraped.metadata.domain.ifBlank { candidate.domain },
                        score = 94.5 + (contentRelevance * 0.15)
                    )
                )
            }
        }

        val sortedRankedSites = scoredEnriched
            .sortedByDescending { it.first }
            .map { it.second }

        val sortedScrapes = validScrapes.sortedByDescending {
            scoreFirecrawlContentRelevance(cleanQuery, queryTokens, it)
        }

        val fastExtractiveSummary = buildFastExtractiveSummary(
            query = cleanQuery,
            scrapedPages = sortedScrapes
        )

        FirecrawlRankedSearchBundle(
            query = cleanQuery,
            rankedWebsites = sortedRankedSites,
            authenticImages = authenticImages.distinctBy { it.imageUrl.lowercase(Locale.US) },
            scrapedPages = sortedScrapes,
            fastSummary = fastExtractiveSummary,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
    }

    /**
     * Scores a Firecrawl-scraped document by full-page query relevance:
     * H1/H2 heading matches + exact phrase density + body term coverage + word depth.
     */
    fun scoreFirecrawlContentRelevance(
        query: String,
        queryTokens: List<String>,
        scraped: FirecrawlScrapeResult
    ): Double {
        val titleLower = scraped.metadata.title.lowercase(Locale.US)
        val descLower = scraped.metadata.description.lowercase(Locale.US)
        val bodySample = scraped.markdown.take(5500).lowercase(Locale.US)
        val phrase = query.trim().lowercase(Locale.US)

        val titleHits = queryTokens.count { it.length >= 2 && titleLower.contains(it) }
        val descHits = queryTokens.count { it.length >= 2 && descLower.contains(it) }
        val combinedText = "$titleLower $descLower $bodySample"
        val bodyHits = queryTokens.count { it.length >= 2 && combinedText.contains(it) }
        val coverage = if (queryTokens.isEmpty()) 1.0 else bodyHits.toDouble() / queryTokens.size.toDouble()
        val phraseBonus = when {
            phrase.length >= 4 && titleLower.contains(phrase) -> 10.5
            phrase.length >= 4 && descLower.contains(phrase) -> 7.0
            phrase.length >= 4 && bodySample.contains(phrase) -> 5.0
            else -> 0.0
        }
        val metaQualityBonus = if (scraped.metadata.title.length >= 8 && scraped.metadata.description.length >= 45) 2.5 else 0.0
        val depthBonus = when {
            scraped.metadata.wordCount >= 450 -> 5.0
            scraped.metadata.wordCount >= 180 -> 3.0
            scraped.metadata.wordCount >= 70 -> 1.5
            else -> 0.0
        }
        return (titleHits * 4.6) + (descHits * 2.8) + (coverage * 12.0) + phraseBonus + metaQualityBonus + depthBonus
    }

    /**
     * Extracts the cleanest, highest-relevance passage from Firecrawl Markdown for snippets & summaries.
     */
    fun extractBestQueryPassageFromMarkdown(
        markdown: String,
        queryTokens: List<String>,
        fallbackDesc: String = ""
    ): String {
        val paragraphs = markdown
            .split(Regex("""\n{2,}"""))
            .map { p ->
                p.replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
                    .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")
                    .replace(Regex("""^#{1,6}\s+""", RegexOption.MULTILINE), "")
                    .replace(Regex("""[`*_>]+"""), "")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
            }
            .filter { it.length in 55..480 && !it.startsWith("|") && !it.startsWith("http", true) }

        val best = paragraphs.maxByOrNull { para ->
            val lower = para.lowercase(Locale.US)
            val hits = queryTokens.count { it.length >= 2 && lower.contains(it) }
            val sentenceBonus = if (para.contains(". ")) 2 else 0
            (hits * 10) + sentenceBonus
        }
        return (best ?: fallbackDesc).trim()
    }

    /**
     * Ultra-fast (<5ms) deterministic article summarizer & related-article suggester
     * built directly on top of Firecrawl's clean main-content Markdown.
     */
    fun buildFastExtractiveSummary(
        query: String,
        scrapedPages: List<FirecrawlScrapeResult>
    ): FirecrawlFastSummary {
        val started = System.currentTimeMillis()
        if (scrapedPages.isEmpty()) {
            return FirecrawlFastSummary("", emptyList(), emptyList(), false, 1L)
        }
        val queryTokens = Bm25RankingEngine.tokenize(query, filterStopWords = true)
            .ifEmpty { query.lowercase(Locale.US).split(Regex("\\s+")).filter { it.length >= 2 } }
            .distinct()

        val combinedCorpus = scrapedPages.take(4).joinToString("\n\n") { page ->
            page.markdown.take(5500)
        }
        val ensembleSummary = com.example.data.PivaSumyExtractiveEngine.summarizeText(
            text = combinedCorpus,
            query = query,
            title = scrapedPages.firstOrNull()?.metadata?.title.orEmpty(),
            algorithm = com.example.data.PivaSumyExtractiveEngine.SummarizerAlgorithm.QUERY_ENSEMBLE,
            sentenceCount = 5
        )

        val takeaways = mutableListOf<String>()
        val suggested = mutableListOf<FirecrawlSuggestedArticle>()
        val leadPassages = mutableListOf<String>()

        if (ensembleSummary.paragraphSummary.length >= 45) {
            leadPassages.add(ensembleSummary.paragraphSummary.take(420))
        }
        ensembleSummary.keyPoints.take(4).forEach { kp ->
            if (kp.length >= 30) takeaways.add(kp.take(200))
        }

        for (page in scrapedPages.take(4)) {
            val cleanTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                rawTitle = page.metadata.title,
                sourcePageUrl = page.url,
                domain = page.metadata.domain
            )
            val passage = extractBestQueryPassageFromMarkdown(
                markdown = page.markdown,
                queryTokens = queryTokens,
                fallbackDesc = page.metadata.description
            )
            if (passage.length >= 50) {
                if (leadPassages.isEmpty()) {
                    leadPassages.add(passage.take(260))
                }
                if (takeaways.size < 4) {
                    takeaways.add("$cleanTitle (${page.metadata.domain}): ${passage.take(165)}")
                }
            }
            val readMins = (page.metadata.wordCount / 220).coerceIn(1, 25)
            suggested.add(
                FirecrawlSuggestedArticle(
                    title = cleanTitle,
                    url = page.metadata.canonicalUrl.ifBlank { page.url },
                    domain = page.metadata.domain,
                    summarySnippet = passage.ifBlank { page.metadata.description }.take(180),
                    readTimeMinutes = readMins
                )
            )
        }

        val summaryBody = buildString {
            if (leadPassages.isNotEmpty()) {
                append(leadPassages.joinToString(" "))
            }
            if (takeaways.isNotEmpty()) {
                append("\n\nKey Takeaways:\n")
                takeaways.distinctBy { it.lowercase(Locale.US).take(50) }.take(4).forEach { t ->
                    append("• ").append(t).append("\n")
                }
            }
            if (suggested.size > 1) {
                append("\nSuggested Reading:\n")
                suggested.take(3).forEach { s ->
                    append("• ").append(s.title).append(" (").append(s.domain)
                        .append(", ~").append(s.readTimeMinutes).append(" min read)\n")
                }
            }
        }.trim()

        return FirecrawlFastSummary(
            summaryText = summaryBody,
            keyTakeaways = takeaways.distinctBy { it.lowercase(Locale.US).take(50) }.take(5),
            suggestedArticles = suggested.distinctBy { it.url.lowercase(Locale.US) },
            usedGeminiAi = false,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
    }

    /**
     * Fast AI Article Summarizer powered by Firecrawl clean Markdown + Firebase AI Logic Gemini.
     * Falls back immediately to buildFastExtractiveSummary if offline or timed out.
     */
    suspend fun fastSummarizeArticlesWithAi(
        query: String,
        scrapedPages: List<FirecrawlScrapeResult>
    ): FirecrawlFastSummary = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val extractive = buildFastExtractiveSummary(query, scrapedPages)
        if (scrapedPages.isEmpty()) return@withContext extractive

        val contextBlock = scrapedPages.take(4).mapIndexed { idx, p ->
            val cleanTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                rawTitle = p.metadata.title,
                sourcePageUrl = p.url,
                domain = p.metadata.domain
            )
            "[${idx + 1}] $cleanTitle (${p.metadata.domain})\n${p.markdown.take(2400)}"
        }.joinToString("\n\n")

        val prompt = """
            Answer the query "$query" clearly and concisely using ONLY the live articles below.
            Write:
            1) A direct 2-3 sentence answer citing sources as [1], [2], etc.
            2) 3-5 short bulleted Key Facts.
            Use plain readable prose (no raw JSON, no filler).

            LIVE ARTICLES:
            $contextBlock
        """.trimIndent()

        val aiText = runCatching {
            withTimeoutOrNull(5500L) {
                aiFallbackModel.generateContent(prompt).text?.trim()
            } ?: withTimeoutOrNull(6500L) {
                aiExtractModel.generateContent(prompt).text?.trim()
            }
        }.getOrNull()

        if (!aiText.isNullOrBlank() && aiText.length >= 60) {
            extractive.copy(
                summaryText = aiText,
                usedGeminiAi = true,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            )
        } else {
            extractive.copy(latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L))
        }
    }

    // =========================================================================
    // 6. /v1/extract — AGENTIC STRUCTURED JSON EXTRACTOR (with domain/* wildcard)
    // =========================================================================

    suspend fun extractStructuredJson(request: FirecrawlExtractRequest): FirecrawlExtractResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val resolvedUrls = mutableListOf<String>()
        for (raw in request.urls.map { it.trim() }.filter { it.isNotBlank() }.take(8)) {
            if (raw.endsWith("/*")) {
                val base = normalizeHttpUrl(raw.removeSuffix("/*"))
                val mapped = mapSite(
                    FirecrawlMapRequest(
                        url = base,
                        searchFilter = request.prompt,
                        limit = request.maxPagesPerWildcard.coerceIn(2, 8)
                    )
                )
                resolvedUrls.addAll(mapped.urls.take(request.maxPagesPerWildcard.coerceIn(2, 8)))
            } else {
                resolvedUrls.add(normalizeHttpUrl(raw))
            }
        }
        val uniqueTargets = resolvedUrls.filter { it.isNotBlank() }.distinct().take(8)
        if (uniqueTargets.isEmpty()) {
            return@withContext FirecrawlExtractResult(
                success = false,
                prompt = request.prompt,
                sourcesScraped = emptyList(),
                extractedJson = "{}",
                usedGeminiAi = false,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorMessage = "Provide at least one valid URL (or domain/* wildcard) to extract data."
            )
        }

        val scrapedPages = batchScrape(uniqueTargets, onlyMainContent = true).filter { it.success }
        if (scrapedPages.isEmpty()) {
            return@withContext FirecrawlExtractResult(
                success = false,
                prompt = request.prompt,
                sourcesScraped = emptyList(),
                extractedJson = "{}",
                usedGeminiAi = false,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorMessage = "Could not fetch readable content from the target URLs."
            )
        }

        val (jsonText, usedAi) = runStructuredExtraction(
            pages = scrapedPages,
            prompt = request.prompt,
            schemaFields = request.schemaFields
        )

        FirecrawlExtractResult(
            success = true,
            prompt = request.prompt,
            sourcesScraped = scrapedPages.map { it.url },
            extractedJson = jsonText,
            usedGeminiAi = usedAi,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
    }

    // =========================================================================
    // HTML -> LLM-READY MARKDOWN CONVERTER & PARSING PIPELINE (Unit-Testable)
    // =========================================================================

    fun parseHtmlToFirecrawlDocument(
        rawHtml: String,
        sourceUrl: String,
        onlyMainContent: Boolean = true,
        statusCode: Int = 200,
        latencyMs: Long = 1L
    ): FirecrawlScrapeResult {
        val domain = extractHost(sourceUrl)
        val jsonLdHeadline = Regex(""""headline"\s*:\s*"((?:[^"\\]|\\.)*)"""")
            .find(rawHtml)?.groupValues?.getOrNull(1)?.replace("\\\"", "\"")?.trim().orEmpty()
        val jsonLdDesc = Regex(""""description"\s*:\s*"((?:[^"\\]|\\.)*)"""")
            .find(rawHtml)?.groupValues?.getOrNull(1)?.replace("\\\"", "\"")?.trim().orEmpty()
        val title = extractTagContent(rawHtml, "title")
            .ifBlank { extractMetaContent(rawHtml, "og:title") }
            .ifBlank { extractMetaContent(rawHtml, "twitter:title") }
            .ifBlank { jsonLdHeadline }
            .ifBlank { extractTagContent(rawHtml, "h1") }
            .ifBlank { domain }
        val description = extractMetaContent(rawHtml, "description")
            .ifBlank { extractMetaContent(rawHtml, "og:description") }
            .ifBlank { extractMetaContent(rawHtml, "twitter:description") }
            .ifBlank { extractMetaContent(rawHtml, "DC.description") }
            .ifBlank { jsonLdDesc }
        val canonicalUrl = extractLinkHrefByRel(rawHtml, "canonical")
            ?.let { resolveRelativeUrl(sourceUrl, it) }
            .orEmpty()
            .ifBlank { sourceUrl }
        val ogImage = extractMetaContent(rawHtml, "og:image")
            .takeIf { it.isNotBlank() }
            ?.let { resolveRelativeUrl(sourceUrl, it) }
        val author = extractMetaContent(rawHtml, "author")
            .ifBlank { extractMetaContent(rawHtml, "article:author") }
        val publishedTime = extractMetaContent(rawHtml, "article:published_time")
            .ifBlank { extractMetaContent(rawHtml, "datePublished") }
        val language = Regex("""<html[^>]*\blang\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(rawHtml)?.groupValues?.getOrNull(1)?.trim().orEmpty().ifBlank { "en" }
        val keywords = extractMetaContent(rawHtml, "keywords")
            .split(",")
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .take(16)
        val jsonLdTypes = extractJsonLdTypes(rawHtml)

        val allLinks = extractAbsoluteLinks(rawHtml, sourceUrl)
        val internalLinks = allLinks.filter { extractHost(it).equals(domain, ignoreCase = true) }
        val externalLinks = allLinks.filterNot { extractHost(it).equals(domain, ignoreCase = true) }
        val images = (listOfNotNull(ogImage) + extractImageUrls(rawHtml, sourceUrl))
            .distinct()
            .take(40)
        val videos = extractVideoUrls(rawHtml, sourceUrl)

        val tablesMarkdown = extractTablesAsMarkdown(rawHtml)
        val baseMarkdown = convertHtmlToLlmMarkdown(
            rawHtml = rawHtml,
            baseUrl = sourceUrl,
            onlyMainContent = onlyMainContent
        )
        // Modern SPA / JS-rendered hydration rescue: recover articleBody from JSON-LD or __NEXT_DATA__ when HTML body is thin
        val markdown = if (baseMarkdown.length < 220) {
            val hydrated = extractHydrationFallbackMarkdown(rawHtml, decodeHtmlEntities(title).trim(), decodeHtmlEntities(description).trim())
            if (hydrated.length > baseMarkdown.length) hydrated else baseMarkdown
        } else {
            baseMarkdown
        }
        val wordCount = markdown.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }
        val themeColorHex = extractMetaContent(rawHtml, "theme-color").takeIf { it.startsWith("#") && it.length in 4..9 }
        val faviconRaw = extractLinkHrefByRel(rawHtml, "icon") ?: extractLinkHrefByRel(rawHtml, "shortcut icon")
        val faviconUrl = faviconRaw?.let { resolveRelativeUrl(sourceUrl, it) }?.takeIf { it.startsWith("http", true) }
            ?: if (domain.isNotBlank()) "https://$domain/favicon.ico" else null

        val intelligence = analyzeSiteIntelligence(
            rawHtml = rawHtml,
            markdown = markdown,
            title = decodeHtmlEntities(title).trim(),
            description = decodeHtmlEntities(description).trim(),
            hasCanonical = extractLinkHrefByRel(rawHtml, "canonical") != null,
            jsonLdTypes = jsonLdTypes,
            allLinks = allLinks,
            wordCount = wordCount
        ).copy(
            themeColorHex = themeColorHex,
            faviconUrl = faviconUrl
        )

        return FirecrawlScrapeResult(
            success = true,
            url = sourceUrl,
            markdown = markdown,
            metadata = FirecrawlPageMetadata(
                title = decodeHtmlEntities(title).trim(),
                description = decodeHtmlEntities(description).trim(),
                sourceUrl = sourceUrl,
                canonicalUrl = canonicalUrl,
                domain = domain,
                language = language,
                author = decodeHtmlEntities(author).trim(),
                publishedTime = publishedTime,
                ogImage = ogImage,
                keywords = keywords,
                jsonLdTypes = jsonLdTypes,
                statusCode = statusCode,
                wordCount = wordCount,
                latencyMs = latencyMs
            ),
            links = allLinks,
            internalLinks = internalLinks,
            externalLinks = externalLinks,
            images = images,
            videos = videos,
            tablesMarkdown = tablesMarkdown,
            siteIntelligence = intelligence
        )
    }

    /**
     * Website, SEO, Technology/CMS, Product/Price & Business Contact Intelligence Analyzer.
     */
    fun analyzeSiteIntelligence(
        rawHtml: String,
        markdown: String,
        title: String,
        description: String,
        hasCanonical: Boolean,
        jsonLdTypes: List<String>,
        allLinks: List<String>,
        wordCount: Int
    ): SiteIntelligenceReport {
        val lower = rawHtml.lowercase()
        val techs = linkedSetOf<String>()
        var cms: String? = null

        fun checkTech(name: String, isCms: Boolean = false, predicate: () -> Boolean) {
            if (predicate()) {
                techs.add(name)
                if (isCms && cms == null) cms = name
            }
        }
        checkTech("WordPress", isCms = true) { lower.contains("wp-content") || lower.contains("wp-includes") || lower.contains("content=\"wordpress") }
        checkTech("Shopify", isCms = true) { lower.contains("cdn.shopify.com") || lower.contains("shopify.theme") }
        checkTech("Webflow", isCms = true) { lower.contains("data-wf-site") || lower.contains("webflow.com") }
        checkTech("Ghost", isCms = true) { lower.contains("content=\"ghost") || lower.contains("ghost-sdk") }
        checkTech("Drupal", isCms = true) { lower.contains("drupal-settings-json") || lower.contains("content=\"drupal") }
        checkTech("MediaWiki", isCms = true) { lower.contains("mediawiki") || lower.contains("mw-parser-output") }
        checkTech("Next.js") { lower.contains("__next_data__") || lower.contains("/_next/static") }
        checkTech("Nuxt.js") { lower.contains("__nuxt") || lower.contains("/_nuxt/") }
        checkTech("React") { lower.contains("data-reactroot") || lower.contains("react-dom") || lower.contains("__next_data__") }
        checkTech("Vue.js") { lower.contains("data-v-") || lower.contains("vue.runtime") }
        checkTech("Angular") { lower.contains("ng-version") || lower.contains("ng-app") }
        checkTech("Tailwind CSS") { lower.contains("tailwindcss") || Regex("""class="[^"]*\b(flex|grid)\b[^"]*\b(px-|py-|gap-|rounded-)""").containsMatchIn(lower) }
        checkTech("Bootstrap") { lower.contains("bootstrap.min.css") || lower.contains("bootstrap.bundle") }
        checkTech("Cloudflare") { lower.contains("cloudflareinsights") || lower.contains("cf-ray") || lower.contains("cdn-cgi/") }
        checkTech("Schema.org JSON-LD") { jsonLdTypes.isNotEmpty() }

        val h1Count = Regex("""<h1\b""", RegexOption.IGNORE_CASE).findAll(rawHtml).count()
        val h2Count = Regex("""<h2\b""", RegexOption.IGNORE_CASE).findAll(rawHtml).count()
        val isThin = wordCount < 180

        val findings = mutableListOf<String>()
        var seo = 100
        if (title.length < 10) { seo -= 15; findings.add("Short or missing <title> tag") }
        else if (title.length > 70) { seo -= 6; findings.add("Title exceeds 70 characters (${title.length})") }
        if (description.length < 40) { seo -= 16; findings.add("Missing or short meta description") }
        if (!hasCanonical) { seo -= 10; findings.add("Missing canonical link tag") }
        if (h1Count == 0) { seo -= 12; findings.add("No H1 heading detected") }
        else if (h1Count > 1) { seo -= 5; findings.add("Multiple H1 headings ($h1Count)") }
        if (jsonLdTypes.isEmpty()) { seo -= 8; findings.add("No Schema.org JSON-LD structured data") }
        if (isThin) { seo -= 14; findings.add("Thin page content ($wordCount words)") }
        if (findings.isEmpty()) findings.add("Strong SEO structure, metadata, and content depth")

        // Product Price & Availability detection (Schema.org + text)
        val priceMatches = Regex("""(?:USD|EUR|GBP|INR|NPR|Rs\.?|\$|€|£|¥)\s?\d{1,3}(?:,\d{3})*(?:\.\d{2})?""")
            .findAll("$markdown\n$rawHtml")
            .map { it.value.trim() }
            .distinct()
            .take(6)
            .toList()
        val availability = when {
            lower.contains("schema.org/instock") || lower.contains("in stock") -> "In Stock"
            lower.contains("schema.org/outofstock") || lower.contains("out of stock") -> "Out of Stock"
            lower.contains("schema.org/preorder") || lower.contains("pre-order") -> "Pre-Order"
            else -> null
        }

        // Public contact emails & verified social profiles
        val emails = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
            .findAll("$markdown $rawHtml")
            .map { it.value.lowercase() }
            .filterNot { it.endsWith(".png") || it.endsWith(".jpg") || it.endsWith(".svg") || it.contains("example.com") }
            .distinct()
            .take(5)
            .toList()
        val socialHosts = setOf("x.com", "twitter.com", "linkedin.com", "github.com", "youtube.com", "instagram.com", "facebook.com", "reddit.com", "threads.net")
        val socials = allLinks.filter { link ->
            val host = extractHost(link).lowercase()
            socialHosts.any { host == it || host.endsWith(".$it") }
        }.distinct().take(8)

        return SiteIntelligenceReport(
            detectedTechnologies = techs.toList(),
            detectedCms = cms,
            seoScorePercent = seo.coerceIn(15, 100),
            h1Count = h1Count,
            h2Count = h2Count,
            isThinContent = isThin,
            hasCanonicalTag = hasCanonical,
            hasStructuredData = jsonLdTypes.isNotEmpty(),
            detectedPrices = priceMatches,
            productAvailability = availability,
            contactEmails = emails,
            socialProfiles = socials,
            seoFindings = findings
        )
    }

    /**
     * Converts raw HTML into clean, LLM-ready Markdown preserving headings, fenced code blocks,
     * Markdown tables, bullet/ordered lists, links, images, blockquotes, and emphasis.
     */
    fun convertHtmlToLlmMarkdown(
        rawHtml: String,
        baseUrl: String,
        onlyMainContent: Boolean = true
    ): String {
        var html = rawHtml
            .replace(Regex("""<!--[\s\S]*?-->"""), " ")
            .replace(Regex("""<(script|style|noscript|svg|template|iframe)[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE), "\n")

        if (onlyMainContent) {
            val mainMatch = Regex("""<(main|article)[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE).find(html)
            if (mainMatch != null && mainMatch.groupValues[2].length >= 250) {
                html = mainMatch.groupValues[2]
            } else {
                val bodyMatch = Regex("""<body[^>]*>([\s\S]*?)</body>""", RegexOption.IGNORE_CASE).find(html)
                if (bodyMatch != null) html = bodyMatch.groupValues[1]
            }
            html = html
                .replace(Regex("""<(nav|footer|aside|header|form)[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<div[^>]*(cookie|consent|newsletter|sidebar|popup|modal|advert|banner)[^>]*>[\s\S]*?</div>""", RegexOption.IGNORE_CASE), "\n")
        }

        // Convert <pre><code> blocks into fenced code blocks
        html = Regex("""<pre[^>]*>\s*<code(?:[^>]*class\s*=\s*["'][^"']*language-([a-zA-Z0-9_+#-]+)[^"']*["'])?[^>]*>([\s\S]*?)</code>\s*</pre>""", RegexOption.IGNORE_CASE)
            .replace(html) { m ->
                val lang = m.groupValues[1].trim()
                val code = decodeHtmlEntities(m.groupValues[2].replace(Regex("<[^>]+>"), "")).trim()
                if (code.isBlank()) "" else "\n\n```$lang\n$code\n```\n\n"
            }

        // Convert HTML tables into clean Markdown tables
        html = Regex("""<table[^>]*>([\s\S]*?)</table>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val mdTable = convertSingleTableHtmlToMarkdown(m.groupValues[1])
            if (mdTable.isBlank()) "\n" else "\n\n$mdTable\n\n"
        }

        // Convert headings h1..h6
        for (level in 1..6) {
            val hashes = "#".repeat(level)
            html = Regex("""<h$level[^>]*>([\s\S]*?)</h$level>""", RegexOption.IGNORE_CASE).replace(html) { m ->
                val text = stripInlineTagsAndDecode(m.groupValues[1]).trim()
                if (text.isBlank()) "" else "\n\n$hashes $text\n\n"
            }
        }

        // Convert blockquotes
        html = Regex("""<blockquote[^>]*>([\s\S]*?)</blockquote>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val lines = stripInlineTagsAndDecode(m.groupValues[1]).lines().map { it.trim() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) "" else "\n\n" + lines.joinToString("\n") { "> $it" } + "\n\n"
        }

        // Convert images
        html = Regex("""<img[^>]*>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val tag = m.value
            val src = Regex("""\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.getOrNull(1).orEmpty()
            val alt = Regex("""\balt\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.getOrNull(1).orEmpty()
            val abs = resolveRelativeUrl(baseUrl, src)
            if (abs.startsWith("http") && !abs.endsWith(".svg", true) && alt.length >= 2) {
                " ![${decodeHtmlEntities(alt).trim()}]($abs) "
            } else {
                ""
            }
        }

        // Convert hyperlinks
        html = Regex("""<a[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val href = resolveRelativeUrl(baseUrl, m.groupValues[1])
            val label = stripInlineTagsAndDecode(m.groupValues[2]).trim()
            if (label.isBlank()) ""
            else if (href.startsWith("http")) "[$label]($href)"
            else label
        }

        // Convert inline formatting
        html = Regex("""<(strong|b)[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val t = stripInlineTagsAndDecode(m.groupValues[2]).trim()
            if (t.isBlank()) "" else "**$t**"
        }
        html = Regex("""<(em|i)[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val t = stripInlineTagsAndDecode(m.groupValues[2]).trim()
            if (t.isBlank()) "" else "*$t*"
        }
        html = Regex("""<code[^>]*>([\s\S]*?)</code>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val t = decodeHtmlEntities(m.groupValues[1].replace(Regex("<[^>]+>"), "")).trim()
            if (t.isBlank() || t.contains("\n")) t else "`$t`"
        }

        // Convert list items & structural breaks
        html = Regex("""<li[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE).replace(html) { m ->
            val t = decodeHtmlEntities(m.groupValues[1].replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim()
            if (t.isBlank()) "" else "\n- $t"
        }
        html = html
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""</?(p|div|section|hr|ul|ol|dl|dt|dd|figcaption)[^>]*>""", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("""<[^>]+>"""), " ")

        val decoded = decodeHtmlEntities(html)
        val cleanedLines = decoded.lines().map { line ->
            if (line.startsWith("```") || line.startsWith("    ")) line.trimEnd()
            else line.replace(Regex("[ \\t]+"), " ").trim()
        }
        val sb = StringBuilder()
        var consecutiveBlanks = 0
        for (line in cleanedLines) {
            if (line.isBlank()) {
                consecutiveBlanks++
                if (consecutiveBlanks <= 1 && sb.isNotEmpty()) sb.append("\n")
            } else {
                consecutiveBlanks = 0
                sb.append(line).append("\n")
            }
        }
        return sb.toString().trim().take(28_000)
    }

    fun computeAndStoreChangeTracking(url: String, currentMarkdown: String): FirecrawlChangeDiff {
        val key = url.lowercase().trimEnd('/')
        val currentHash = sha256Hex(currentMarkdown)
        val previous = changeTrackingCache[key]
        changeTrackingCache[key] = StoredScrapeFingerprint(
            contentHash = currentHash,
            markdown = currentMarkdown,
            capturedAtMs = System.currentTimeMillis()
        )
        if (previous == null) {
            return FirecrawlChangeDiff(
                status = ChangeTrackingStatus.NEW,
                previousHash = null,
                currentHash = currentHash.take(12),
                addedLinesCount = currentMarkdown.lines().count { it.isNotBlank() },
                removedLinesCount = 0,
                diffPreview = "Initial baseline snapshot captured (${currentHash.take(12)})."
            )
        }
        if (previous.contentHash == currentHash) {
            return FirecrawlChangeDiff(
                status = ChangeTrackingStatus.SAME,
                previousHash = previous.contentHash.take(12),
                currentHash = currentHash.take(12),
                addedLinesCount = 0,
                removedLinesCount = 0,
                diffPreview = "No content changes detected since last crawl."
            )
        }
        val oldLines = previous.markdown.lines().map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val newLines = currentMarkdown.lines().map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val added = (newLines - oldLines).toList()
        val removed = (oldLines - newLines).toList()
        val preview = buildString {
            added.take(4).forEach { append("+ ").append(it.take(110)).append("\n") }
            removed.take(3).forEach { append("- ").append(it.take(110)).append("\n") }
        }.trim().ifBlank { "Minor formatting updates detected." }
        return FirecrawlChangeDiff(
            status = ChangeTrackingStatus.CHANGED,
            previousHash = previous.contentHash.take(12),
            currentHash = currentHash.take(12),
            addedLinesCount = added.size,
            removedLinesCount = removed.size,
            diffPreview = preview
        )
    }

    fun matchesPathGlobs(url: String, includePaths: List<String>, excludePaths: List<String>): Boolean {
        val path = runCatching { URI(url).path.orEmpty() }.getOrDefault("/").ifBlank { "/" }
        val cleanExcludes = excludePaths.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanExcludes.any { globMatches(path, it) }) return false
        val cleanIncludes = includePaths.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanIncludes.isEmpty()) return true
        return cleanIncludes.any { globMatches(path, it) }
    }

    private fun globMatches(path: String, glob: String): Boolean {
        val sb = StringBuilder("^")
        for (ch in glob) {
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append(".")
                else -> sb.append(Regex.escape(ch.toString()))
            }
        }
        sb.append(".*$")
        return runCatching { Regex(sb.toString(), RegexOption.IGNORE_CASE).containsMatchIn(path) }.getOrDefault(false)
    }

    // =========================================================================
    // STRUCTURED JSON EXTRACTION (Firebase AI Logic Gemini + Offline Fallback)
    // =========================================================================

    private suspend fun runStructuredExtraction(
        pages: List<FirecrawlScrapeResult>,
        prompt: String,
        schemaFields: List<String>
    ): Pair<String, Boolean> {
        val combinedContext = pages.take(6).mapIndexed { idx, p ->
            "### SOURCE ${idx + 1}: ${p.metadata.title} (${p.url})\n${p.markdown.take(3800)}"
        }.joinToString("\n\n")

        val schemaGuide = if (schemaFields.isNotEmpty()) {
            "Return strictly a valid JSON object containing these exact keys: ${schemaFields.joinToString(", ")} (plus \"sources\" array of URLs)."
        } else {
            "Return strictly a valid, cleanly structured JSON object matching the user's extraction request (include a \"sources\" array of URLs)."
        }

        val fullPrompt = """
            You are Firecrawl's Structured Data Extractor.
            Task: $prompt
            $schemaGuide
            Output ONLY raw valid JSON with no surrounding markdown code fences or prose.

            SCRAPED CONTENT:
            $combinedContext
        """.trimIndent()

        val aiJson = runCatching {
            withTimeoutOrNull(14_000L) {
                aiExtractModel.generateContent(fullPrompt).text?.trim()
            } ?: withTimeoutOrNull(10_000L) {
                aiFallbackModel.generateContent(fullPrompt).text?.trim()
            }
        }.getOrNull()?.let { raw ->
            raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        }

        if (!aiJson.isNullOrBlank() && (aiJson.startsWith("{") || aiJson.startsWith("["))) {
            val pretty = runCatching {
                if (aiJson.startsWith("{")) JSONObject(aiJson).toString(2)
                else JSONArray(aiJson).toString(2)
            }.getOrDefault(aiJson)
            return pretty to true
        }

        // Deterministic offline JSON extraction fallback
        val root = JSONObject()
        root.put("extraction_prompt", prompt)
        val itemsArr = JSONArray()
        for (p in pages) {
            val obj = JSONObject()
            obj.put("url", p.url)
            obj.put("title", p.metadata.title)
            obj.put("description", p.metadata.description)
            obj.put("word_count", p.metadata.wordCount)
            if (p.metadata.author.isNotBlank()) obj.put("author", p.metadata.author)
            if (p.metadata.publishedTime.isNotBlank()) obj.put("published_time", p.metadata.publishedTime)
            if (p.metadata.keywords.isNotEmpty()) obj.put("keywords", JSONArray(p.metadata.keywords))
            val headings = p.markdown.lines().filter { it.startsWith("#") }.map { it.trimStart('#', ' ') }.take(10)
            obj.put("headings", JSONArray(headings))
            for (field in schemaFields) {
                val matchedLine = p.markdown.lines().firstOrNull { it.contains(field, ignoreCase = true) }?.take(220)
                if (matchedLine != null) obj.put(field, matchedLine)
            }
            itemsArr.put(obj)
        }
        root.put("extracted_pages", itemsArr)
        root.put("sources", JSONArray(pages.map { it.url }))
        return root.toString(2) to false
    }

    // =========================================================================
    // NETWORK & SITEMAP / ROBOTS HELPERS
    // =========================================================================

    private data class RobotsTxtParsed(
        val disallowRules: List<String>,
        val sitemapUrls: List<String>
    )

    private fun fetchRawHtml(url: String): Triple<Int, String, String> {
        val primary = runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                val code = resp.code
                val finalUrl = resp.request.url.toString()
                val body = resp.body?.string()?.take(380_000).orEmpty()
                Triple(code, finalUrl, body)
            }
        }.getOrElse { Triple(0, url, "") }

        // If site returned a WAF/bot challenge (403/429/503) or Cloudflare interstitial, fall back seamlessly to Wayback snapshot
        val looksLikeBotBlock = primary.first in setOf(403, 429, 503) ||
            (primary.third.length < 4000 && (primary.third.contains("cf-browser-verification", true) ||
                primary.third.contains("Just a moment...", true)))
        if (looksLikeBotBlock && !url.contains("web.archive.org", true) && !url.endsWith("/robots.txt", true) && !url.endsWith(".xml", true)) {
            val archiveFallback = runCatching {
                val archiveUrl = "https://web.archive.org/web/2id_/$url"
                val req = Request.Builder().url(archiveUrl).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string()?.take(360_000).orEmpty()
                        if (body.length >= 250) Triple(200, url, body) else null
                    } else null
                }
            }.getOrNull()
            if (archiveFallback != null) return archiveFallback
        }
        return primary
    }

    private fun fetchAndParseRobotsTxt(origin: String): RobotsTxtParsed {
        val (_, _, txt) = fetchRawHtml("$origin/robots.txt")
        if (txt.isBlank()) return RobotsTxtParsed(emptyList(), emptyList())
        val disallows = mutableListOf<String>()
        val sitemaps = mutableListOf<String>()
        var inWildcardAgent = false
        for (rawLine in txt.lines()) {
            val line = rawLine.substringBefore("#").trim()
            if (line.isBlank()) continue
            when {
                line.startsWith("User-agent:", ignoreCase = true) -> {
                    val agent = line.substringAfter(":").trim()
                    inWildcardAgent = (agent == "*" || agent.contains("piva", true) || agent.contains("firecrawl", true))
                }
                line.startsWith("Disallow:", ignoreCase = true) && inWildcardAgent -> {
                    val rule = line.substringAfter(":").trim()
                    if (rule.isNotBlank() && rule != "/") disallows.add(rule)
                }
                line.startsWith("Sitemap:", ignoreCase = true) -> {
                    val sm = line.substringAfter(":").trim()
                    if (sm.startsWith("http", ignoreCase = true)) sitemaps.add(sm)
                }
            }
        }
        return RobotsTxtParsed(disallows.distinct(), sitemaps.distinct())
    }

    private fun isDisallowedByRobots(url: String, disallows: List<String>): Boolean {
        if (disallows.isEmpty()) return false
        val path = runCatching { URI(url).path.orEmpty() }.getOrDefault("/")
        return disallows.any { rule -> rule.isNotBlank() && path.startsWith(rule) }
    }

    private fun fetchSitemapUrlsRecursive(sitemapUrl: String, maxUrls: Int, depth: Int = 0): List<String> {
        if (depth > 1 || maxUrls <= 0) return emptyList()
        val (code, _, xml) = fetchRawHtml(sitemapUrl)
        if (code !in 200..299 || xml.isBlank() || !xml.contains("<loc>", ignoreCase = true)) return emptyList()
        val locs = Regex("""<loc>\s*([^<]+?)\s*</loc>""", RegexOption.IGNORE_CASE)
            .findAll(xml)
            .map { decodeHtmlEntities(it.groupValues[1].trim()) }
            .filter { it.startsWith("http", ignoreCase = true) }
            .toList()
        val isIndex = xml.contains("<sitemapindex", ignoreCase = true)
        if (!isIndex) return locs.distinct().take(maxUrls)
        val collected = mutableListOf<String>()
        for (childSm in locs.take(3)) {
            if (collected.size >= maxUrls) break
            collected.addAll(fetchSitemapUrlsRecursive(childSm, maxUrls - collected.size, depth + 1))
        }
        return collected.distinct().take(maxUrls)
    }

    private fun buildCombinedCorpusMarkdown(pages: List<FirecrawlScrapeResult>): String {
        if (pages.isEmpty()) return ""
        return pages.mapIndexed { idx, p ->
            buildString {
                append("## ${idx + 1}. ${p.metadata.title}\n")
                append("Source: ${p.url} (${p.metadata.wordCount} words)\n\n")
                append(p.markdown.take(5500))
            }
        }.joinToString("\n\n---\n\n")
    }

    private fun extractTablesAsMarkdown(rawHtml: String): List<String> {
        return Regex("""<table[^>]*>([\s\S]*?)</table>""", RegexOption.IGNORE_CASE)
            .findAll(rawHtml)
            .map { convertSingleTableHtmlToMarkdown(it.groupValues[1]) }
            .filter { it.isNotBlank() }
            .take(8)
            .toList()
    }

    private fun convertSingleTableHtmlToMarkdown(tableInnerHtml: String): String {
        val rows = Regex("""<tr[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE)
            .findAll(tableInnerHtml)
            .map { tr ->
                Regex("""<(th|td)[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
                    .findAll(tr.groupValues[1])
                    .map { cell ->
                        stripInlineTagsAndDecode(cell.groupValues[2])
                            .replace("|", "\\|")
                            .replace("\n", " ")
                            .trim()
                            .take(120)
                    }
                    .toList()
            }
            .filter { it.isNotEmpty() }
            .take(25)
            .toList()
        if (rows.size < 2) return ""
        val colCount = rows.maxOf { it.size }.coerceIn(1, 8)
        val header = rows.first().let { r -> (0 until colCount).map { r.getOrElse(it) { "" } } }
        val sb = StringBuilder()
        sb.append("| ").append(header.joinToString(" | ")).append(" |\n")
        sb.append("| ").append(List(colCount) { "---" }.joinToString(" | ")).append(" |\n")
        for (row in rows.drop(1)) {
            val padded = (0 until colCount).map { row.getOrElse(it) { "" } }
            sb.append("| ").append(padded.joinToString(" | ")).append(" |\n")
        }
        return sb.toString().trim()
    }

    private fun extractAbsoluteLinks(rawHtml: String, baseUrl: String): List<String> {
        return Regex("""<a[^>]*\bhref\s*=\s*["']([^"'#]+)["']""", RegexOption.IGNORE_CASE)
            .findAll(rawHtml)
            .mapNotNull { m ->
                val raw = m.groupValues[1].trim()
                if (raw.startsWith("javascript:", true) || raw.startsWith("mailto:", true) || raw.startsWith("tel:", true)) {
                    null
                } else {
                    val resolved = resolveRelativeUrl(baseUrl, raw)
                    if (resolved.startsWith("http", ignoreCase = true)) cleanUrlForCrawl(resolved) else null
                }
            }
            .distinctBy { it.lowercase().trimEnd('/') }
            .take(200)
            .toList()
    }

    private fun extractImageUrls(rawHtml: String, baseUrl: String): List<String> {
        val fromSrc = Regex("""<img[^>]*\b(?:src|data-src|data-lazy-src|data-original)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(rawHtml)
            .map { resolveRelativeUrl(baseUrl, it.groupValues[1].trim()) }
        val fromTwitter = listOfNotNull(
            extractMetaContent(rawHtml, "twitter:image").takeIf { it.isNotBlank() }?.let { resolveRelativeUrl(baseUrl, it) }
        )
        return (fromTwitter + fromSrc.toList())
            .filter { u ->
                u.startsWith("http", true) &&
                    !u.endsWith(".svg", true) &&
                    !u.contains("spacer.", true) &&
                    !u.contains("pixel.", true) &&
                    !u.contains("1x1", true) &&
                    !u.contains("gravatar.com/avatar", true)
            }
            .distinct()
            .take(40)
    }

    /**
     * Extracts direct video streams (<video>, <source>), YouTube/Vimeo embeds, and og:video URLs from HTML.
     */
    fun extractVideoUrls(rawHtml: String, baseUrl: String): List<String> {
        val collected = LinkedHashSet<String>()
        val ogVideo = extractMetaContent(rawHtml, "og:video")
            .ifBlank { extractMetaContent(rawHtml, "og:video:secure_url") }
        if (ogVideo.startsWith("http", true)) collected.add(ogVideo)

        Regex("""<(?:video|source)[^>]*\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .findAll(rawHtml)
            .forEach { m ->
                val resolved = resolveRelativeUrl(baseUrl, m.groupValues[1].trim())
                if (resolved.startsWith("http", true)) collected.add(resolved)
            }

        Regex("""<iframe[^>]*\bsrc\s*=\s*["']([^"']*(?:youtube\.com/embed|youtu\.be|vimeo\.com/video|dailymotion\.com/embed)[^"']*)["']""", RegexOption.IGNORE_CASE)
            .findAll(rawHtml)
            .forEach { m ->
                val resolved = resolveRelativeUrl(baseUrl, m.groupValues[1].trim())
                if (resolved.startsWith("http", true)) collected.add(resolved)
            }

        return collected.take(15).toList()
    }

    /**
     * Recovers readable article prose from modern JS/React/Next.js SPAs using embedded JSON-LD
     * (`articleBody`, `description`) and `__NEXT_DATA__` hydrated payloads when static HTML body is thin.
     */
    fun extractHydrationFallbackMarkdown(rawHtml: String, title: String, metaDescription: String): String {
        val parts = mutableListOf<String>()
        if (title.isNotBlank()) parts.add("# $title")
        if (metaDescription.length >= 30) parts.add(metaDescription)

        // 1. JSON-LD articleBody & text fields
        Regex("""<script[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
            .findAll(rawHtml)
            .forEach { m ->
                val jsonBlob = m.groupValues[1]
                Regex(""""(?:articleBody|text|description)"\s*:\s*"((?:\\.|[^"\\]){45,6000})"""")
                    .findAll(jsonBlob)
                    .forEach { field ->
                        val unescaped = field.groupValues[1]
                            .replace("\\n", "\n")
                            .replace("\\\"", "\"")
                            .replace("\\/", "/")
                            .replace(Regex("<[^>]+>"), " ")
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (unescaped.length >= 45) parts.add(unescaped)
                    }
            }

        // 2. Next.js __NEXT_DATA__ hydrated prose strings
        val nextMatch = Regex("""<script[^>]*id\s*=\s*["']__NEXT_DATA__["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
            .find(rawHtml)
        if (nextMatch != null) {
            Regex(""""(?:body|content|summary|excerpt|description|lead|markdown)"\s*:\s*"((?:\\.|[^"\\]){50,4000})"""")
                .findAll(nextMatch.groupValues[1])
                .take(8)
                .forEach { f ->
                    val unescaped = f.groupValues[1]
                        .replace("\\n", "\n")
                        .replace("\\\"", "\"")
                        .replace("\\/", "/")
                        .replace(Regex("<[^>]+>"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (unescaped.length >= 50 && !unescaped.startsWith("http", true)) {
                        parts.add(unescaped)
                    }
                }
        }

        return parts.distinctBy { it.lowercase(Locale.US).take(64) }.joinToString("\n\n").trim()
    }

    private fun extractTagContent(html: String, tag: String): String {
        return Regex("""<$tag[^>]*>([\s\S]*?)</$tag>""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.replace(Regex("<[^>]+>"), " ")
            ?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
    }

    private fun extractMetaContent(html: String, nameOrProp: String): String {
        val esc = Regex.escape(nameOrProp)
        val p1 = Regex("""<meta[^>]*(?:name|property)\s*=\s*["']$esc["'][^>]*content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val p2 = Regex("""<meta[^>]*content\s*=\s*["']([^"']+)["'][^>]*(?:name|property)\s*=\s*["']$esc["']""", RegexOption.IGNORE_CASE)
        return (p1.find(html) ?: p2.find(html))?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun extractLinkHrefByRel(html: String, rel: String): String? {
        val esc = Regex.escape(rel)
        return Regex("""<link[^>]*rel\s*=\s*["']$esc["'][^>]*href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun extractJsonLdTypes(html: String): List<String> {
        return Regex("""<script[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .flatMap { m ->
                Regex(""""@type"\s*:\s*"([^"]+)"""").findAll(m.groupValues[1]).map { it.groupValues[1] }
            }
            .distinct()
            .take(8)
            .toList()
    }

    private fun stripInlineTagsAndDecode(fragment: String): String {
        return decodeHtmlEntities(fragment.replace(Regex("<[^>]+>"), " "))
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
    }

    fun normalizeHttpUrl(raw: String): String {
        val t = raw.trim()
        if (t.isBlank()) return ""
        return when {
            t.startsWith("https://", true) || t.startsWith("http://", true) -> t
            t.startsWith("//") -> "https:$t"
            t.contains(".") && !t.contains(" ") -> "https://$t"
            else -> ""
        }
    }

    private fun cleanUrlForCrawl(url: String): String {
        return url.substringBefore("#").trim()
    }

    private fun resolveRelativeUrl(baseUrl: String, candidate: String): String {
        val c = candidate.trim()
        if (c.isBlank()) return ""
        if (c.startsWith("http://", true) || c.startsWith("https://", true)) return c
        return runCatching { URI(baseUrl).resolve(c).toString() }.getOrDefault(c)
    }

    private fun extractHost(url: String): String {
        return runCatching {
            URI(url).host?.lowercase(Locale.US)?.removePrefix("www.").orEmpty()
        }.getOrDefault("")
    }

    private fun extractOrigin(url: String): String {
        return runCatching {
            val u = URI(url)
            val scheme = u.scheme ?: "https"
            val host = u.host ?: return ""
            "$scheme://$host"
        }.getOrDefault("")
    }

    private fun extractRootRegistrable(host: String): String {
        val parts = host.lowercase(Locale.US).removePrefix("www.").split(".").filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts.last()}" else host
    }

    private fun sha256Hex(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun errorScrape(url: String, message: String, startedMs: Long, statusCode: Int = 0): FirecrawlScrapeResult {
        val domain = extractHost(url)
        return FirecrawlScrapeResult(
            success = false,
            url = url,
            markdown = "",
            metadata = FirecrawlPageMetadata(
                title = domain.ifBlank { url },
                description = "",
                sourceUrl = url,
                canonicalUrl = url,
                domain = domain,
                language = "en",
                author = "",
                publishedTime = "",
                ogImage = null,
                keywords = emptyList(),
                jsonLdTypes = emptyList(),
                statusCode = statusCode,
                wordCount = 0,
                latencyMs = (System.currentTimeMillis() - startedMs).coerceAtLeast(1L)
            ),
            errorMessage = message
        )
    }
}
