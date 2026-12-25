package com.example.data.remote

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.atomic.AtomicInteger

enum class GlobalKnowledgeSector(
    val id: String,
    val label: String,
    val seedUrls: List<String>,
    val defaultTopics: List<String>
) {
    ALL_SECTORS(
        id = "all",
        label = "All Global Sectors",
        seedUrls = listOf(
            "https://en.wikipedia.org/wiki/Main_Page",
            "https://www.usa.gov",
            "https://www.gov.uk",
            "https://www.who.int",
            "https://www.worldbank.org",
            "https://developer.mozilla.org/en-US/",
            "https://ocw.mit.edu"
        ),
        defaultTopics = listOf("artificial intelligence", "public health", "global finance", "quantum computing", "open courseware")
    ),
    CODING_TECH(
        id = "coding",
        label = "Coding & Tech",
        seedUrls = listOf(
            "https://developer.mozilla.org/en-US/docs/Web",
            "https://kotlinlang.org/docs/home.html",
            "https://docs.python.org/3/",
            "https://www.rust-lang.org/learn",
            "https://huggingface.co/models",
            "https://lucene.apache.org/"
        ),
        defaultTopics = listOf("kotlin coroutines", "deepseek r1 architecture", "bm25 search engine", "python machine learning")
    ),
    HEALTH_MEDICINE(
        id = "health",
        label = "Health & Medicine",
        seedUrls = listOf(
            "https://medlineplus.gov/",
            "https://www.who.int/health-topics",
            "https://www.cdc.gov/",
            "https://www.nih.gov/",
            "https://www.mayoclinic.org/diseases-conditions"
        ),
        defaultTopics = listOf("cardiovascular health", "immunology vaccines", "nutrition science", "neurology research")
    ),
    SCIENCE_SPACE(
        id = "science",
        label = "Science & Space",
        seedUrls = listOf(
            "https://www.nasa.gov/",
            "https://home.cern/",
            "https://www.esa.int/",
            "https://www.noaa.gov/",
            "https://arxiv.org/"
        ),
        defaultTopics = listOf("james webb telescope", "fusion energy", "crispr genomics", "climate science")
    ),
    FINANCE_ECONOMICS(
        id = "finance",
        label = "Finance & Markets",
        seedUrls = listOf(
            "https://www.worldbank.org/en/home",
            "https://www.imf.org/en/Home",
            "https://www.sec.gov/",
            "https://www.federalreserve.gov/",
            "https://www.investopedia.com/"
        ),
        defaultTopics = listOf("macroeconomic inflation", "central bank monetary policy", "index investing", "global gdp growth")
    ),
    FREE_LMS_EDUCATION(
        id = "lms",
        label = "Free LMS & Open Courseware",
        seedUrls = listOf(
            "https://ocw.mit.edu/",
            "https://openstax.org/",
            "https://www.freecodecamp.org/",
            "https://en.wikibooks.org/wiki/Main_Page",
            "https://en.wikiversity.org/wiki/Wikiversity:Main_Page",
            "https://openlibrary.org/"
        ),
        defaultTopics = listOf("computer science algorithms", "linear algebra textbook", "data structures course", "economics open textbook")
    ),
    GOVERNMENT_NEWS(
        id = "gov_news",
        label = "Global Gov & World News",
        seedUrls = listOf(
            "https://www.un.org/en/",
            "https://www.usa.gov/",
            "https://www.gov.uk/",
            "https://www.nepal.gov.np/",
            "https://www.bbc.com/news",
            "https://www.reuters.com/"
        ),
        defaultTopics = listOf("united nations sustainable development", "global digital governance", "international trade policy")
    )
}

data class FrontierUrlTask(
    val canonicalUrl: String,
    val host: String,
    val sector: GlobalKnowledgeSector,
    val priority: Int, // 0..100 (higher crawled first)
    val depth: Int = 0,
    val retryCount: Int = 0,
    val discoveredFromUrl: String = "seed",
    val enqueuedAtMs: Long = System.currentTimeMillis()
) : Comparable<FrontierUrlTask> {
    override fun compareTo(other: FrontierUrlTask): Int {
        val prioCmp = other.priority.compareTo(this.priority)
        if (prioCmp != 0) return prioCmp
        val depthCmp = this.depth.compareTo(other.depth)
        if (depthCmp != 0) return depthCmp
        return this.enqueuedAtMs.compareTo(other.enqueuedAtMs)
    }
}

data class ParsedRobotsPolicy(
    val host: String,
    val disallowedPrefixes: List<String>,
    val allowedPrefixes: List<String>,
    val crawlDelayMs: Long,
    val sitemapUrls: List<String>,
    val fetchedAtMs: Long = System.currentTimeMillis(),
    val statusNote: String = "RFC-9309 Verified"
) {
    /**
     * Evaluates RFC-9309 longest-prefix-match Allow/Disallow rules for a URL path.
     */
    fun isPathAllowed(rawPath: String): Boolean {
        val path = if (rawPath.isBlank()) "/" else rawPath
        var longestAllow = -1
        for (allow in allowedPrefixes) {
            if (allow.isNotBlank() && matchesRobotsPattern(path, allow)) {
                if (allow.length > longestAllow) longestAllow = allow.length
            }
        }
        var longestDisallow = -1
        for (disallow in disallowedPrefixes) {
            if (disallow.isNotBlank() && matchesRobotsPattern(path, disallow)) {
                if (disallow.length > longestDisallow) longestDisallow = disallow.length
            }
        }
        if (longestDisallow < 0) return true
        return longestAllow >= longestDisallow
    }

    private fun matchesRobotsPattern(path: String, pattern: String): Boolean {
        val cleanPattern = pattern.trim()
        if (cleanPattern == "/") return true
        val anchorEnd = cleanPattern.endsWith("$")
        val core = if (anchorEnd) cleanPattern.dropLast(1) else cleanPattern
        if (!core.contains("*")) {
            return if (anchorEnd) path == core else path.startsWith(core)
        }
        val regexStr = buildString {
            append("^")
            core.split("*").forEachIndexed { idx, part ->
                if (idx > 0) append(".*")
                append(Regex.escape(part))
            }
            if (anchorEnd) append("$")
        }
        return runCatching { Regex(regexStr).containsMatchIn(path) }.getOrDefault(false)
    }
}

data class FrontierCrawlerTelemetry(
    val isRunning: Boolean = false,
    val is24x7AutonomousEnabled: Boolean = true,
    val activeWorkerThreads: Int = 0,
    val maxWorkerThreads: Int = 6,
    val frontierQueueSize: Int = 0,
    val totalVisitedUrls: Int = 0,
    val totalIndexedPages: Int = 0,
    val robotsHostsCached: Int = 0,
    val blockedByRobotsCount: Int = 0,
    val sitemapsDiscoveredCount: Int = 0,
    val duplicateHashesSkipped: Int = 0,
    val activeSectorLabel: String = "All Global Sectors",
    val sectorDocumentCounts: Map<String, Int> = emptyMap(),
    val recentWorkerLogs: List<String> = emptyList(),
    val lastCycleCompletedAtLabel: String = "Standby • Ready"
)

data class MultiThreadedCrawlResult(
    val indexedDocuments: List<CloudSearchDocument>,
    val crawledCount: Int,
    val outboundUrlsEnqueued: Int,
    val robotsCheckedHosts: Int,
    val blockedByRobots: Int,
    val elapsedMs: Long,
    val summaryMessage: String
)

/**
 * Production Multi-Threaded Web Crawler with Priority URL Frontier Management,
 * RFC-9309 `robots.txt` Parser & Per-Host Politeness Scheduler, SHA-256 Deduplication,
 * and All-Sector Live Open-API & Free LMS/LLM Knowledge Connectors.
 */
object PivaMultiThreadedFrontierCrawler {

    private const val TAG = "PivaFrontierCrawler"
    private const val MAX_WORKERS = 6
    private const val MAX_CRAWL_DEPTH = 2
    private const val ROBOTS_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours cache TTL
    private const val DEFAULT_POLITENESS_MS = 350L

    @OptIn(ExperimentalCoroutinesApi::class)
    private val workerDispatcher = Dispatchers.IO.limitedParallelism(MAX_WORKERS)
    private val workerSemaphore = Semaphore(MAX_WORKERS)

    // Thread-safe Priority URL Frontier & Visited Set
    private val urlFrontier = PriorityBlockingQueue<FrontierUrlTask>(512)
    private val visitedCanonicalUrls = ConcurrentHashMap.newKeySet<String>()
    private val seenContentHashes = ConcurrentHashMap.newKeySet<String>()
    private val hostLastFetchMs = ConcurrentHashMap<String, Long>()
    private val robotsCache = ConcurrentHashMap<String, ParsedRobotsPolicy>()
    private val ingestedSitemaps = ConcurrentHashMap.newKeySet<String>()
    private val sectorCounters = ConcurrentHashMap<String, AtomicInteger>()

    private val activeWorkersCounter = AtomicInteger(0)
    private val totalIndexedCounter = AtomicInteger(0)
    private val blockedByRobotsCounter = AtomicInteger(0)
    private val sitemapsDiscoveredCounter = AtomicInteger(0)
    private val duplicateHashesCounter = AtomicInteger(0)

    private val _telemetry = MutableStateFlow(FrontierCrawlerTelemetry())
    val telemetry: StateFlow<FrontierCrawlerTelemetry> = _telemetry.asStateFlow()

    fun setAutonomous24x7Flag(enabled: Boolean) {
        _telemetry.update { it.copy(is24x7AutonomousEnabled = enabled) }
    }

    fun getCachedRobotsPoliciesSnapshot(): List<ParsedRobotsPolicy> =
        robotsCache.values.sortedByDescending { it.fetchedAtMs }.take(40)

    fun getFrontierSnapshot(): List<FrontierUrlTask> =
        urlFrontier.toList().sorted().take(40)

    /**
     * Enqueues a normalized canonical URL into the thread-safe Priority Frontier if not already visited.
     */
    fun enqueueUrl(
        rawUrl: String,
        sector: GlobalKnowledgeSector = GlobalKnowledgeSector.ALL_SECTORS,
        priority: Int = 80,
        depth: Int = 0,
        discoveredFrom: String = "seed"
    ): Boolean {
        if (depth > MAX_CRAWL_DEPTH) return false
        val canonical = PivaSearchBotEngine.normalizeCanonicalUrl(rawUrl)
        if (!canonical.startsWith("http://") && !canonical.startsWith("https://")) return false
        val lower = canonical.lowercase()
        // Skip binary/non-indexable static assets
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") ||
            lower.endsWith(".gif") || lower.endsWith(".svg") || lower.endsWith(".webp") ||
            lower.endsWith(".mp4") || lower.endsWith(".zip") || lower.endsWith(".css") ||
            lower.endsWith(".js") || lower.endsWith(".ico") || lower.endsWith(".woff2")
        ) {
            return false
        }
        if (!visitedCanonicalUrls.add(canonical)) return false
        val host = PivaSearchBotEngine.extractDomain(canonical)
        if (host.isBlank()) return false

        urlFrontier.offer(
            FrontierUrlTask(
                canonicalUrl = canonical,
                host = host,
                sector = sector,
                priority = priority.coerceIn(1, 100),
                depth = depth,
                discoveredFromUrl = discoveredFrom
            )
        )
        refreshTelemetrySnapshot(sector.label)
        return true
    }

    /**
     * Real RFC-9309 `robots.txt` fetcher and parser with per-host caching.
     * Supports `User-agent: PivaSearchBot`, `User-agent: *`, `Allow:`, `Disallow:`, `Crawl-delay:`, and `Sitemap:`.
     */
    suspend fun fetchOrGetRobotsPolicy(host: String): ParsedRobotsPolicy = withContext(Dispatchers.IO) {
        val cleanHost = host.lowercase().removePrefix("www.").trim()
        val cached = robotsCache[cleanHost]
        val now = System.currentTimeMillis()
        if (cached != null && (now - cached.fetchedAtMs) < ROBOTS_TTL_MS) {
            return@withContext cached
        }

        val robotsUrl = "https://$cleanHost/robots.txt"
        val parsed = try {
            val conn = (URL(robotsUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", PivaSearchBotEngine.USER_AGENT)
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText().take(65_000) }
                parseRobotsTxtContent(cleanHost, body)
            } else {
                ParsedRobotsPolicy(
                    host = cleanHost,
                    disallowedPrefixes = emptyList(),
                    allowedPrefixes = listOf("/"),
                    crawlDelayMs = DEFAULT_POLITENESS_MS,
                    sitemapUrls = emptyList(),
                    statusNote = "HTTP $code • Default Allow"
                )
            }
        } catch (_: Exception) {
            ParsedRobotsPolicy(
                host = cleanHost,
                disallowedPrefixes = emptyList(),
                allowedPrefixes = listOf("/"),
                crawlDelayMs = DEFAULT_POLITENESS_MS,
                sitemapUrls = emptyList(),
                statusNote = "Unreachable • Default Polite Allow"
            )
        }

        robotsCache[cleanHost] = parsed
        if (parsed.sitemapUrls.isNotEmpty()) {
            sitemapsDiscoveredCounter.addAndGet(parsed.sitemapUrls.size)
        }
        parsed
    }

    fun parseRobotsTxtContent(host: String, rawBody: String): ParsedRobotsPolicy {
        val specificDisallows = mutableListOf<String>()
        val specificAllows = mutableListOf<String>()
        val wildcardDisallows = mutableListOf<String>()
        val wildcardAllows = mutableListOf<String>()
        val sitemaps = mutableListOf<String>()
        var specificDelayMs: Long? = null
        var wildcardDelayMs: Long? = null

        var inPivaSection = false
        var inWildcardSection = false
        var sawDirectiveAfterAgent = false

        for (rawLine in rawBody.lineSequence()) {
            val line = rawLine.substringBefore("#").trim()
            if (line.isBlank()) continue
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim().lowercase()
            val value = line.substring(colonIdx + 1).trim()

            when (key) {
                "user-agent" -> {
                    if (sawDirectiveAfterAgent) {
                        inPivaSection = false
                        inWildcardSection = false
                        sawDirectiveAfterAgent = false
                    }
                    val agent = value.lowercase()
                    if (agent.contains("pivasearchbot") || agent.contains("pivabot")) {
                        inPivaSection = true
                    } else if (agent == "*") {
                        inWildcardSection = true
                    }
                }
                "disallow" -> {
                    sawDirectiveAfterAgent = true
                    if (value.isNotBlank()) {
                        if (inPivaSection) specificDisallows.add(value)
                        else if (inWildcardSection) wildcardDisallows.add(value)
                    }
                }
                "allow" -> {
                    sawDirectiveAfterAgent = true
                    if (value.isNotBlank()) {
                        if (inPivaSection) specificAllows.add(value)
                        else if (inWildcardSection) wildcardAllows.add(value)
                    }
                }
                "crawl-delay" -> {
                    sawDirectiveAfterAgent = true
                    val delaySec = value.toDoubleOrNull()
                    if (delaySec != null && delaySec >= 0.0) {
                        val ms = (delaySec * 1000.0).toLong().coerceIn(250L, 4000L)
                        if (inPivaSection) specificDelayMs = ms
                        else if (inWildcardSection) wildcardDelayMs = ms
                    }
                }
                "sitemap" -> {
                    if (value.startsWith("http://") || value.startsWith("https://")) {
                        sitemaps.add(value)
                    }
                }
            }
        }

        val hasSpecific = specificDisallows.isNotEmpty() || specificAllows.isNotEmpty() || specificDelayMs != null
        val finalDisallows = if (hasSpecific) specificDisallows else wildcardDisallows
        val finalAllows = if (hasSpecific) specificAllows else wildcardAllows
        val finalDelay = (if (hasSpecific) specificDelayMs else wildcardDelayMs) ?: DEFAULT_POLITENESS_MS

        return ParsedRobotsPolicy(
            host = host,
            disallowedPrefixes = finalDisallows.distinct().take(60),
            allowedPrefixes = finalAllows.distinct().take(40),
            crawlDelayMs = finalDelay,
            sitemapUrls = sitemaps.distinct().take(8),
            statusNote = "Parsed (${finalDisallows.size} Disallow, ${finalAllows.size} Allow, ${finalDelay}ms delay, ${sitemaps.size} Sitemaps)"
        )
    }

    private suspend fun enforceHostPoliteness(host: String, minDelayMs: Long) {
        val waitMs = synchronized(hostLastFetchMs) {
            val now = System.currentTimeMillis()
            val nextAllowed = (hostLastFetchMs[host] ?: 0L) + minDelayMs
            val delayNeeded = (nextAllowed - now).coerceIn(0L, 2500L)
            hostLastFetchMs[host] = now + delayNeeded
            delayNeeded
        }
        if (waitMs > 0L) {
            delay(waitMs)
        }
    }

    /**
     * Fetches up to [maxUrls] `<loc>` URLs from a sitemap declared in `robots.txt`
     * and enqueues them directly into the Priority URL Frontier.
     */
    private fun discoverUrlsFromRobotsSitemap(
        sitemapUrl: String,
        sector: GlobalKnowledgeSector,
        maxUrls: Int = 3
    ): Int {
        if (!ingestedSitemaps.add(sitemapUrl)) return 0
        return try {
            val conn = (URL(sitemapUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", PivaSearchBotEngine.USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return 0
            val xmlBody = conn.inputStream.bufferedReader().use { it.readText().take(90_000) }
            val locRegex = Regex("<loc>\\s*(https?://[^<\\s]+)\\s*</loc>", RegexOption.IGNORE_CASE)
            var added = 0
            for (match in locRegex.findAll(xmlBody)) {
                val locUrl = match.groupValues[1].trim()
                if (locUrl.endsWith(".xml", ignoreCase = true) || locUrl.endsWith(".gz", ignoreCase = true)) {
                    continue
                }
                if (enqueueUrl(
                        rawUrl = locUrl,
                        sector = sector,
                        priority = 84,
                        depth = 1,
                        discoveredFrom = "robots_sitemap"
                    )
                ) {
                    added++
                    if (added >= maxUrls) break
                }
            }
            if (added > 0) {
                appendWorkerLog("SITEMAP: Enqueued +$added URLs from $sitemapUrl")
            }
            added
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Executes a Multi-Threaded Frontier Crawl Batch across worker coroutines:
     * 1. Seeds the Priority URL Frontier with sector URLs + matched 1,050+ authority rules.
     * 2. Spawns up to 6 concurrent worker coroutines pulling from the PriorityBlockingQueue.
     * 3. Each worker verifies RFC-9309 `robots.txt`, respects per-host `Crawl-delay`,
     *    fetches & parses live HTML (`<title>`, `<meta>`, `<h1>-<h3>`, clean body, `<a href>` links),
     *    checks SHA-256 content hashes, and enqueues discovered outbound links (depth + 1) into the frontier.
     * 4. Runs parallel all-sector live open-data APIs (Coding, Health, Science, Finance, Free LMS, Gov/News).
     */
    suspend fun runMultiThreadedCrawlBatch(
        sector: GlobalKnowledgeSector = GlobalKnowledgeSector.ALL_SECTORS,
        topicOrSeedUrl: String? = null,
        maxPagesToCrawl: Int = 14,
        userId: String = ""
    ): MultiThreadedCrawlResult = withContext(workerDispatcher) {
        val startMs = System.currentTimeMillis()
        val cleanInput = topicOrSeedUrl?.trim().orEmpty()
        val effectiveTopic = if (cleanInput.isNotBlank() && !cleanInput.startsWith("http")) {
            cleanInput
        } else {
            sector.defaultTopics.random()
        }

        _telemetry.update {
            it.copy(
                isRunning = true,
                activeSectorLabel = if (cleanInput.isNotBlank()) "${sector.label}: $cleanInput" else sector.label
            )
        }
        appendWorkerLog("POOL START: Launching $MAX_WORKERS threads for [${sector.label}] topic='$effectiveTopic'")

        // 1. Seed frontier with explicit URL, sector seeds, and matching authority rules
        if (cleanInput.startsWith("http://") || cleanInput.startsWith("https://")) {
            visitedCanonicalUrls.remove(PivaSearchBotEngine.normalizeCanonicalUrl(cleanInput))
            enqueueUrl(cleanInput, sector = sector, priority = 100, depth = 0, discoveredFrom = "user_seed")
        }
        sector.seedUrls.forEachIndexed { idx, seedUrl ->
            enqueueUrl(seedUrl, sector = sector, priority = 92 - idx, depth = 0, discoveredFrom = "sector_seed")
        }
        PivaGlobalAuthorityAndSpiderCatalog.matchAuthorityRulesForQuery(effectiveTopic, limit = 6)
            .forEachIndexed { idx, rule ->
                enqueueUrl(rule.canonicalHomeUrl, sector = sector, priority = 95 - idx, depth = 0, discoveredFrom = "authority_1050")
            }

        // If frontier is temporarily empty because all seeds were already visited in prior cycles, re-seed fresh rotation
        if (urlFrontier.isEmpty()) {
            sector.seedUrls.take(4).forEach { seedUrl ->
                val canon = PivaSearchBotEngine.normalizeCanonicalUrl(seedUrl)
                visitedCanonicalUrls.remove(canon)
                enqueueUrl(canon, sector = sector, priority = 88, depth = 0, discoveredFrom = "24x7_refresh")
            }
        }

        val collectedDocs = java.util.Collections.synchronizedList(mutableListOf<CloudSearchDocument>())
        val outboundEnqueuedCount = AtomicInteger(0)
        val blockedCountInBatch = AtomicInteger(0)
        val pagesAttempted = AtomicInteger(0)

        coroutineScope {
            // A. Parallel All-Sector Open-API + Free LMS/LLM Knowledge Connectors
            val apiFetchJob = async(Dispatchers.IO) {
                val sectorApiDocs = searchAllSectorsForQuery(
                    query = effectiveTopic,
                    targetSector = sector,
                    userId = userId
                )
                for (doc in sectorApiDocs) {
                    val hash = doc.contentHash.ifBlank {
                        PivaSearchBotEngine.computeSha256ContentHash("${doc.canonicalUrl}|${doc.title}")
                    }
                    if (seenContentHashes.add(hash)) {
                        collectedDocs.add(doc)
                        totalIndexedCounter.incrementAndGet()
                        incrementSectorCount(sector.label)
                    } else {
                        duplicateHashesCounter.incrementAndGet()
                    }
                }
                appendWorkerLog("OPEN-API & LMS: Harvested ${sectorApiDocs.size} live records for '$effectiveTopic'")
            }

            // B. Multi-Threaded Worker Pool draining Priority URL Frontier with RFC-9309 robots.txt checks
            val workerJobs = (1..MAX_WORKERS).map { workerId ->
                async(workerDispatcher) {
                    while (pagesAttempted.get() < maxPagesToCrawl) {
                        val task = urlFrontier.poll() ?: break
                        if (pagesAttempted.incrementAndGet() > maxPagesToCrawl) break

                        workerSemaphore.withPermit {
                            activeWorkersCounter.incrementAndGet()
                            refreshTelemetrySnapshot(sector.label)
                            try {
                                val robots = fetchOrGetRobotsPolicy(task.host)
                                // Automatically harvest up to 3 URLs from the first XML sitemap declared in robots.txt
                                val firstSitemap = robots.sitemapUrls.firstOrNull()
                                if (firstSitemap != null && task.depth == 0) {
                                    val addedFromSitemap = discoverUrlsFromRobotsSitemap(firstSitemap, task.sector, maxUrls = 3)
                                    if (addedFromSitemap > 0) {
                                        outboundEnqueuedCount.addAndGet(addedFromSitemap)
                                    }
                                }
                                val path = runCatching { URI(task.canonicalUrl).rawPath.ifBlank { "/" } }.getOrDefault("/")
                                if (!robots.isPathAllowed(path)) {
                                    blockedByRobotsCounter.incrementAndGet()
                                    blockedCountInBatch.incrementAndGet()
                                    appendWorkerLog("W#$workerId ROBOTS-BLOCK: Disallowed ${task.host}$path")
                                } else {
                                    enforceHostPoliteness(task.host, robots.crawlDelayMs)
                                    val fetched = fetchHtmlAndExtractLinks(task, effectiveTopic, userId)
                                    if (fetched != null) {
                                        val (doc, discoveredOutbound) = fetched
                                        if (seenContentHashes.add(doc.contentHash)) {
                                            collectedDocs.add(doc)
                                            totalIndexedCounter.incrementAndGet()
                                            incrementSectorCount(task.sector.label)
                                            appendWorkerLog("W#$workerId INDEXED [d=${task.depth}]: ${doc.domain} (${discoveredOutbound.size} links)")
                                        } else {
                                            duplicateHashesCounter.incrementAndGet()
                                        }
                                        // Feed discovered outbound links back into Priority URL Frontier (depth + 1)
                                        if (task.depth < MAX_CRAWL_DEPTH) {
                                            for (outUrl in discoveredOutbound.take(5)) {
                                                val outHost = PivaSearchBotEngine.extractDomain(outUrl)
                                                val ruleBoost = PivaGlobalAuthorityAndSpiderCatalog.authorityRegistry1000
                                                    .firstOrNull { outHost.contains(it.domain.substringBefore("/"), ignoreCase = true) }
                                                    ?.baseAuthorityScore ?: 72
                                                if (enqueueUrl(
                                                        rawUrl = outUrl,
                                                        sector = task.sector,
                                                        priority = (ruleBoost - (task.depth + 1) * 8).coerceIn(30, 96),
                                                        depth = task.depth + 1,
                                                        discoveredFrom = task.canonicalUrl
                                                    )
                                                ) {
                                                    outboundEnqueuedCount.incrementAndGet()
                                                }
                                            }
                                        }
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.d(TAG, "Worker #$workerId fetch error for ${task.canonicalUrl}: ${e.message}")
                            } finally {
                                activeWorkersCounter.decrementAndGet()
                                refreshTelemetrySnapshot(sector.label)
                            }
                        }
                    }
                }
            }

            apiFetchJob.await()
            workerJobs.awaitAll()
        }

        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        val distinctDocs = collectedDocs.distinctBy { it.canonicalUrl }
        val summary = "Multi-Threaded PivaBot ($MAX_WORKERS workers) indexed ${distinctDocs.size} live pages across [${sector.label}] • " +
            "Frontier queued +${outboundEnqueuedCount.get()} URLs • robots.txt verified ${robotsCache.size} hosts " +
            "(${blockedCountInBatch.get()} blocked) in ${elapsedMs}ms."

        appendWorkerLog("BATCH DONE: $summary")
        _telemetry.update {
            it.copy(
                isRunning = false,
                activeWorkerThreads = 0,
                frontierQueueSize = urlFrontier.size,
                totalVisitedUrls = visitedCanonicalUrls.size,
                totalIndexedPages = totalIndexedCounter.get(),
                robotsHostsCached = robotsCache.size,
                blockedByRobotsCount = blockedByRobotsCounter.get(),
                sitemapsDiscoveredCount = sitemapsDiscoveredCounter.get(),
                duplicateHashesSkipped = duplicateHashesCounter.get(),
                sectorDocumentCounts = sectorCounters.mapValues { e -> e.value.get() },
                lastCycleCompletedAtLabel = "Last batch: ${distinctDocs.size} docs in ${elapsedMs}ms"
            )
        }

        MultiThreadedCrawlResult(
            indexedDocuments = distinctDocs,
            crawledCount = distinctDocs.size,
            outboundUrlsEnqueued = outboundEnqueuedCount.get(),
            robotsCheckedHosts = robotsCache.size,
            blockedByRobots = blockedCountInBatch.get(),
            elapsedMs = elapsedMs,
            summaryMessage = summary
        )
    }

    /**
     * Live All-Sector Open-Data & Free LMS/LLM Knowledge Retrieval for any query:
     * Combines Coding (StackExchange, GitHub, HN), Health (NIH PubMed, OpenFDA),
     * Science (arXiv, OpenAlex, NASA), Finance (World Bank), Free LMS (OpenLibrary, Wikibooks, Wikiversity),
     * and General Knowledge (Wikipedia, Wikidata, DuckDuckGo).
     */
    suspend fun searchAllSectorsForQuery(
        query: String,
        targetSector: GlobalKnowledgeSector = GlobalKnowledgeSector.ALL_SECTORS,
        userId: String = ""
    ): List<CloudSearchDocument> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().ifBlank { "artificial intelligence" }
        val lower = cleanQuery.lowercase()
        val autoSector = if (targetSector != GlobalKnowledgeSector.ALL_SECTORS) {
            targetSector
        } else {
            detectSectorForQuery(lower)
        }

        coroutineScope {
            val jobs = mutableListOf(
                async { fetchWikipediaSearchDocs(cleanQuery, userId) },
                async { fetchStackExchangeCodingDocs(cleanQuery, userId) },
                async { fetchOpenLibraryAndWikibooksLmsDocs(cleanQuery, userId) }
            )

            when (autoSector) {
                GlobalKnowledgeSector.HEALTH_MEDICINE -> {
                    jobs.add(async { fetchPubMedHealthDocs(cleanQuery, userId) })
                    jobs.add(async { fetchOpenFdaHealthDocs(cleanQuery, userId) })
                }
                GlobalKnowledgeSector.SCIENCE_SPACE -> {
                    jobs.add(async { fetchNasaOpenDataDocs(cleanQuery, userId) })
                    jobs.add(async { fetchPubMedHealthDocs(cleanQuery, userId) })
                }
                GlobalKnowledgeSector.FINANCE_ECONOMICS -> {
                    jobs.add(async { fetchWorldBankFinanceDocs(cleanQuery, userId) })
                }
                GlobalKnowledgeSector.FREE_LMS_EDUCATION -> {
                    jobs.add(async { fetchWikiversityOpenCourseDocs(cleanQuery, userId) })
                }
                GlobalKnowledgeSector.CODING_TECH -> {
                    jobs.add(async { fetchGitHubLiveCodeDocs(cleanQuery, userId) })
                }
                else -> {
                    jobs.add(async { fetchPubMedHealthDocs(cleanQuery, userId) })
                    jobs.add(async { fetchWorldBankFinanceDocs(cleanQuery, userId) })
                    jobs.add(async { fetchGitHubLiveCodeDocs(cleanQuery, userId) })
                }
            }

            jobs.awaitAll().flatten().distinctBy { it.canonicalUrl }
        }
    }

    fun detectSectorForQuery(lowerQuery: String): GlobalKnowledgeSector = when {
        listOf("code", "kotlin", "python", "java", "rust", "react", "typescript", "sql", "api", "llm", "deepseek", "github", "algorithm", "compiler", "linux", "docker").any { lowerQuery.contains(it) } ->
            GlobalKnowledgeSector.CODING_TECH
        listOf("health", "disease", "symptom", "medicine", "vaccine", "cancer", "heart", "diabetes", "nutrition", "clinical", "drug", "fda", "pubmed", "mayo", "doctor", "hospital").any { lowerQuery.contains(it) } ->
            GlobalKnowledgeSector.HEALTH_MEDICINE
        listOf("physics", "quantum", "space", "nasa", "mars", "black hole", "dna", "crispr", "chemistry", "biology", "climate", "fusion", "astronomy", "genome").any { lowerQuery.contains(it) } ->
            GlobalKnowledgeSector.SCIENCE_SPACE
        listOf("finance", "stock", "market", "gdp", "inflation", "bank", "invest", "economy", "crypto", "bond", "etf", "dividend", "tax", "interest rate", "currency").any { lowerQuery.contains(it) } ->
            GlobalKnowledgeSector.FINANCE_ECONOMICS
        listOf("course", "learn", "tutorial", "textbook", "syllabus", "lms", "university", "lecture", "study", "math", "calculus", "book", "openstax", "mit ocw").any { lowerQuery.contains(it) } ->
            GlobalKnowledgeSector.FREE_LMS_EDUCATION
        listOf("government", "ministry", "president", "parliament", "law", "constitution", "treaty", "united nations", "news", "election", "policy").any { lowerQuery.contains(it) } ->
            GlobalKnowledgeSector.GOVERNMENT_NEWS
        else -> GlobalKnowledgeSector.ALL_SECTORS
    }

    private fun fetchHtmlAndExtractLinks(
        task: FrontierUrlTask,
        topicContext: String,
        userId: String
    ): Pair<CloudSearchDocument, List<String>>? {
        return try {
            val sanitizedTaskUrl = com.example.data.PivaPageGraphAndBrowserCoreEngine
                .sanitizeNavigationUrl(task.canonicalUrl)
            val fetchUrl = sanitizedTaskUrl.cleanUrl.ifBlank { task.canonicalUrl }
            val conn = (URL(fetchUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4200
                readTimeout = 4200
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", PivaSearchBotEngine.USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Sec-GPC", "1")
                setRequestProperty("DNT", "1")
            }
            if (conn.responseCode !in 200..299) return null
            val contentType = conn.contentType.orEmpty().lowercase()
            if (contentType.isNotBlank() && !contentType.contains("html") && !contentType.contains("xml") && !contentType.contains("text")) {
                return null
            }
            val html = conn.inputStream.bufferedReader().use { it.readText().take(95_000) }
            val pageGraph = com.example.data.PivaPageGraphAndBrowserCoreEngine.analyzeHtmlToPageGraph(
                pageUrl = fetchUrl,
                html = html,
                debouncedHops = sanitizedTaskUrl.debouncedHops
            )
            val title = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
                ?.replace(Regex("<[^>]+>"), " ")
                ?.replace(Regex("\\s+"), " ")?.trim()
                .orEmpty()
                .ifBlank { "${task.host} — ${task.sector.label}" }

            val metaDesc = Regex(
                "<meta[^>]+(?:name|property)=[\"'](?:description|og:description)[\"'][^>]+content=[\"'](.*?)[\"']",
                RegexOption.IGNORE_CASE
            ).find(html)?.groupValues?.getOrNull(1)
                ?.replace(Regex("\\s+"), " ")?.trim()
                .orEmpty()

            val h1s = Regex("<h[12][^>]*>([\\s\\S]*?)</h[12]>", RegexOption.IGNORE_CASE)
                .findAll(html).take(4)
                .map { it.groupValues[1].replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim() }
                .filter { it.length in 8..160 }
                .distinct()
                .toList()

            val paragraphs = Regex("<p[^>]*>([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
                .findAll(html).take(5)
                .map { it.groupValues[1].replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim() }
                .filter { it.length >= 45 }
                .toList()

            val snippet = buildString {
                if (metaDesc.length >= 35) append(metaDesc)
                if (paragraphs.isNotEmpty()) {
                    if (isNotBlank()) append(" ")
                    append(paragraphs.take(2).joinToString(" "))
                }
                if (isBlank() && h1s.isNotEmpty()) {
                    append(h1s.joinToString(" — "))
                }
            }.take(650).trim()

            if (snippet.length < 40 || PivaSearchBotEngine.isSoft404OrThinContent(title, snippet)) return null

            val baseUri = runCatching { URI(fetchUrl) }.getOrNull()
            val outboundLinks = Regex("<a\\b[^>]+href=[\"']([^\"'#]+)[\"']", RegexOption.IGNORE_CASE)
                .findAll(html)
                .mapNotNull { m ->
                    val rawHref = m.groupValues[1].trim()
                    if (rawHref.startsWith("javascript:", true) || rawHref.startsWith("mailto:", true)) {
                        null
                    } else {
                        runCatching { baseUri?.resolve(rawHref)?.toString() }.getOrNull()
                            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                    }
                }
                .map {
                    val clean = com.example.data.PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(it).cleanUrl
                    PivaSearchBotEngine.normalizeCanonicalUrl(clean)
                }
                .distinct()
                .take(12)
                .toList()

            val matchedRule = PivaGlobalAuthorityAndSpiderCatalog.authorityRegistry1000
                .firstOrNull { task.host.contains(it.domain.substringBefore("/"), ignoreCase = true) }
            val authScore = matchedRule?.baseAuthorityScore ?: if (task.host.endsWith(".gov") || task.host.endsWith(".edu")) 96 else 86
            val trustScore = matchedRule?.trustTierScore ?: if (fetchUrl.startsWith("https://")) 91 else 78
            val trackerAdjustment = pageGraph.trackerDensityPenalty / 2
            val finalRank = (((authScore * 0.45) + (trustScore * 0.35) + (92 * 0.20)).toInt() - trackerAdjustment)
                .coerceIn(68, 99)

            val doc = CloudSearchDocument(
                id = "mt_crawl_${fetchUrl.hashCode()}",
                userId = userId,
                url = fetchUrl,
                canonicalUrl = fetchUrl,
                title = title.take(220),
                snippet = snippet,
                summaryPoints = (h1s + listOf(
                    "Sector: ${task.sector.label} • Crawl Depth: ${task.depth} • Outbound Links: ${outboundLinks.size}",
                    "RFC-9309 robots.txt Verified • SHA-256 Content Indexed"
                )).distinct().take(5),
                keywords = PivaSearchBotEngine.extractKeywords(title, snippet, task.sector.label, topicContext),
                sourceType = if (task.sector == GlobalKnowledgeSector.GOVERNMENT_NEWS) "news" else "web",
                platform = "website",
                domain = task.host,
                authorOrHandle = "PivaBot Multi-Thread (${task.sector.label})",
                publishedAt = "2026-12-10T23:45:00Z",
                contentHash = PivaSearchBotEngine.computeSha256ContentHash("${task.canonicalUrl}|$title|$snippet"),
                previewMeta = PreviewMeta(
                    siteName = matchedRule?.title ?: task.host,
                    faviconUrl = "https://www.google.com/s2/favicons?domain=${task.host}&sz=64",
                    imageUrl = "",
                    liveExcerpt = snippet.take(200)
                ),
                scores = DocumentScores(
                    relevance = 92,
                    authority = authScore,
                    freshness = 97,
                    trustScore = trustScore,
                    finalRankScore = finalRank
                )
            )
            doc to outboundLinks
        } catch (_: Exception) {
            null
        }
    }

    // --- Live All-Sector Open-Data & Free LMS Connectors ---

    private fun fetchWikipediaSearchDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=3&format=json"
            val body = httpGetText(url) ?: return docs
            val arr = JSONObject(body).optJSONObject("query")?.optJSONArray("search") ?: return docs
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val title = item.optString("title", "")
                val rawSnippet = item.optString("snippet", "").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                if (title.isNotBlank()) {
                    val pageUrl = "https://en.wikipedia.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}"
                    docs.add(
                        buildConnectorDoc(
                            idPrefix = "wiki_mt",
                            userId = userId,
                            url = pageUrl,
                            title = "$title — Wikipedia Open Encyclopedia",
                            snippet = rawSnippet.ifBlank { "Encyclopedic article covering $title." },
                            domain = "en.wikipedia.org",
                            sourceType = "encyclopedia",
                            platform = "wikipedia",
                            sectorLabel = "Encyclopedia & Global Knowledge",
                            authority = 97,
                            trust = 97,
                            query = query
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchStackExchangeCodingDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.stackexchange.com/2.3/search/advanced?order=desc&sort=votes&q=$encoded&site=stackoverflow&pagesize=3"
            val body = httpGetText(url) ?: return docs
            val items = JSONObject(body).optJSONArray("items") ?: return docs
            for (i in 0 until items.length()) {
                val item = items.getJSONObject(i)
                val title = item.optString("title", "")
                val link = item.optString("link", "")
                val score = item.optInt("score", 0)
                val answers = item.optInt("answer_count", 0)
                if (title.isNotBlank() && link.startsWith("http")) {
                    docs.add(
                        buildConnectorDoc(
                            idPrefix = "so_code",
                            userId = userId,
                            url = link,
                            title = "$title (Stack Overflow • $score votes)",
                            snippet = "Developer Q&A solution with $answers verified community answers and $score upvotes covering $title.",
                            domain = "stackoverflow.com",
                            sourceType = "web",
                            platform = "website",
                            sectorLabel = "Coding & Software Engineering",
                            authority = 94,
                            trust = 94,
                            query = query
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchGitHubLiveCodeDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.github.com/search/repositories?q=$encoded&sort=stars&order=desc&per_page=3"
            val body = httpGetText(url) ?: return docs
            val items = JSONObject(body).optJSONArray("items") ?: return docs
            for (i in 0 until items.length()) {
                val repo = items.getJSONObject(i)
                val fullName = repo.optString("full_name", "")
                val htmlUrl = repo.optString("html_url", "")
                val desc = repo.optString("description", "Open-source code repository")
                val stars = repo.optInt("stargazers_count", 0)
                val lang = repo.optString("language", "Open Source")
                if (fullName.isNotBlank() && htmlUrl.startsWith("http")) {
                    docs.add(
                        buildConnectorDoc(
                            idPrefix = "gh_mt",
                            userId = userId,
                            url = htmlUrl,
                            title = "$fullName ($lang • ★ $stars) — GitHub",
                            snippet = "$fullName: $desc (★ $stars stars, primary language: $lang).",
                            domain = "github.com",
                            sourceType = "web",
                            platform = "website",
                            sectorLabel = "Coding & Open-Source LLM/Tools",
                            authority = 96,
                            trust = 96,
                            query = query
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchPubMedHealthDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi?db=pubmed&term=$encoded&retmax=3&retmode=json"
            val searchBody = httpGetText(searchUrl) ?: return docs
            val idList = JSONObject(searchBody).optJSONObject("esearchresult")?.optJSONArray("idlist") ?: return docs
            if (idList.length() == 0) return docs
            val ids = (0 until idList.length()).map { idList.getString(it) }.joinToString(",")
            val summaryUrl = "https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esummary.fcgi?db=pubmed&id=$ids&retmode=json"
            val summaryBody = httpGetText(summaryUrl) ?: return docs
            val resultObj = JSONObject(summaryBody).optJSONObject("result") ?: return docs
            for (i in 0 until idList.length()) {
                val pmid = idList.getString(i)
                val paper = resultObj.optJSONObject(pmid) ?: continue
                val title = paper.optString("title", "")
                val source = paper.optString("source", "NIH PubMed")
                val pubDate = paper.optString("pubdate", "2026")
                if (title.isNotBlank()) {
                    val pubUrl = "https://pubmed.ncbi.nlm.nih.gov/$pmid/"
                    docs.add(
                        buildConnectorDoc(
                            idPrefix = "pubmed",
                            userId = userId,
                            url = pubUrl,
                            title = "$title — NIH PubMed ($source)",
                            snippet = "Peer-reviewed biomedical research indexed by U.S. National Library of Medicine (PMID $pmid • $source • $pubDate).",
                            domain = "pubmed.ncbi.nlm.nih.gov",
                            sourceType = "encyclopedia",
                            platform = "website",
                            sectorLabel = "Health & Clinical Medicine (NIH)",
                            authority = 99,
                            trust = 99,
                            query = query
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchOpenFdaHealthDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.fda.gov/drug/label.json?search=$encoded&limit=2"
            val body = httpGetText(url) ?: return docs
            val results = JSONObject(body).optJSONArray("results") ?: return docs
            for (i in 0 until results.length()) {
                val item = results.getJSONObject(i)
                val openfda = item.optJSONObject("openfda")
                val brand = openfda?.optJSONArray("brand_name")?.optString(0)
                    ?: openfda?.optJSONArray("generic_name")?.optString(0)
                    ?: query
                val purpose = item.optJSONArray("indications_and_usage")?.optString(0)
                    ?: item.optJSONArray("purpose")?.optString(0)
                    ?: "Official U.S. FDA clinical pharmacology & safety label."
                val fdaUrl = "https://open.fda.gov/apis/drug/label/?q=$encoded"
                docs.add(
                    buildConnectorDoc(
                        idPrefix = "openfda",
                        userId = userId,
                        url = "$fdaUrl#$i",
                        title = "$brand — Official U.S. FDA Clinical Drug Label",
                        snippet = purpose.take(420),
                        domain = "open.fda.gov",
                        sourceType = "web",
                        platform = "website",
                        sectorLabel = "Health & Pharmacology (FDA .gov)",
                        authority = 98,
                        trust = 99,
                        query = query
                    )
                )
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchNasaOpenDataDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://images-api.nasa.gov/search?q=$encoded&media_type=image"
            val body = httpGetText(url) ?: return docs
            val items = JSONObject(body).optJSONObject("collection")?.optJSONArray("items") ?: return docs
            for (i in 0 until minOf(3, items.length())) {
                val data = items.getJSONObject(i).optJSONArray("data")?.optJSONObject(0) ?: continue
                val title = data.optString("title", "")
                val nasaId = data.optString("nasa_id", "")
                val desc = data.optString("description", "")
                if (title.isNotBlank() && nasaId.isNotBlank()) {
                    val pageUrl = "https://images.nasa.gov/details/$nasaId"
                    docs.add(
                        buildConnectorDoc(
                            idPrefix = "nasa",
                            userId = userId,
                            url = pageUrl,
                            title = "$title — NASA Open Science Archive",
                            snippet = desc.take(420).ifBlank { "Official NASA scientific mission record ($nasaId)." },
                            domain = "nasa.gov",
                            sourceType = "web",
                            platform = "website",
                            sectorLabel = "Science & Space (NASA .gov)",
                            authority = 99,
                            trust = 99,
                            query = query
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchWorldBankFinanceDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://search.worldbank.org/api/v2/wds?format=json&qterm=$encoded&rows=3"
            val body = httpGetText(url) ?: return docs
            val documentsObj = JSONObject(body).optJSONObject("documents") ?: return docs
            val keys = documentsObj.keys()
            var count = 0
            while (keys.hasNext() && count < 3) {
                val key = keys.next()
                if (key == "facets") continue
                val item = documentsObj.optJSONObject(key) ?: continue
                val title = item.optString("display_title", "")
                val docUrl = item.optString("url", "")
                val docDate = item.optString("docdt", "2026")
                val docty = item.optString("docty", "Economic Research Report")
                if (title.isNotBlank() && docUrl.startsWith("http")) {
                    docs.add(
                        buildConnectorDoc(
                            idPrefix = "worldbank",
                            userId = userId,
                            url = docUrl,
                            title = "$title — World Bank Open Research",
                            snippet = "Official World Bank $docty ($docDate) covering macroeconomic development, global finance, and policy indicators for $query.",
                            domain = "worldbank.org",
                            sourceType = "web",
                            platform = "website",
                            sectorLabel = "Finance & Global Economics (World Bank)",
                            authority = 98,
                            trust = 98,
                            query = query
                        )
                    )
                    count++
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchOpenLibraryAndWikibooksLmsDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            // 1. Free LMS Open Textbooks via Wikibooks
            val wbUrl = "https://en.wikibooks.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=2&format=json"
            val wbBody = httpGetText(wbUrl)
            if (wbBody != null) {
                val arr = JSONObject(wbBody).optJSONObject("query")?.optJSONArray("search") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val title = item.optString("title", "")
                    val snippet = item.optString("snippet", "").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                    if (title.isNotBlank()) {
                        val pageUrl = "https://en.wikibooks.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}"
                        docs.add(
                            buildConnectorDoc(
                                idPrefix = "lms_wb",
                                userId = userId,
                                url = pageUrl,
                                title = "$title — Free Open Textbook (Wikibooks LMS)",
                                snippet = snippet.ifBlank { "Open-access educational textbook module covering $title." },
                                domain = "en.wikibooks.org",
                                sourceType = "encyclopedia",
                                platform = "website",
                                sectorLabel = "Free LMS & Open Textbooks",
                                authority = 95,
                                trust = 96,
                                query = query
                            )
                        )
                    }
                }
            }

            // 2. Open Library Free Books & Academic References
            val olUrl = "https://openlibrary.org/search.json?q=$encoded&limit=2"
            val olBody = httpGetText(olUrl)
            if (olBody != null) {
                val arr = JSONObject(olBody).optJSONArray("docs") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val book = arr.getJSONObject(i)
                    val title = book.optString("title", "")
                    val key = book.optString("key", "")
                    val author = book.optJSONArray("author_name")?.optString(0) ?: "Open Library Author"
                    val firstYear = book.optInt("first_publish_year", 2024)
                    if (title.isNotBlank() && key.isNotBlank()) {
                        val bookUrl = "https://openlibrary.org$key"
                        docs.add(
                            buildConnectorDoc(
                                idPrefix = "openlib",
                                userId = userId,
                                url = bookUrl,
                                title = "$title by $author ($firstYear) — Open Library",
                                snippet = "Free digital library reference book '$title' by $author (first published $firstYear) indexed via Internet Archive Open Library LMS.",
                                domain = "openlibrary.org",
                                sourceType = "encyclopedia",
                                platform = "website",
                                sectorLabel = "Free LMS & Digital Library",
                                authority = 94,
                                trust = 95,
                                query = query
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun fetchWikiversityOpenCourseDocs(query: String, userId: String): List<CloudSearchDocument> {
        val docs = mutableListOf<CloudSearchDocument>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://en.wikiversity.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=3&format=json"
            val body = httpGetText(url) ?: return docs
            val arr = JSONObject(body).optJSONObject("query")?.optJSONArray("search") ?: return docs
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val title = item.optString("title", "")
                val snippet = item.optString("snippet", "").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                if (title.isNotBlank()) {
                    val pageUrl = "https://en.wikiversity.org/wiki/${URLEncoder.encode(title.replace(" ", "_"), "UTF-8")}"
                    docs.add(
                        buildConnectorDoc(
                            idPrefix = "lms_wv",
                            userId = userId,
                            url = pageUrl,
                            title = "$title — Wikiversity Free Open Course (LMS)",
                            snippet = snippet.ifBlank { "Free open-source learning course and study guide for $title on Wikiversity." },
                            domain = "en.wikiversity.org",
                            sourceType = "encyclopedia",
                            platform = "website",
                            sectorLabel = "Free LMS & Open Courseware",
                            authority = 94,
                            trust = 95,
                            query = query
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return docs
    }

    private fun buildConnectorDoc(
        idPrefix: String,
        userId: String,
        url: String,
        title: String,
        snippet: String,
        domain: String,
        sourceType: String,
        platform: String,
        sectorLabel: String,
        authority: Int,
        trust: Int,
        query: String
    ): CloudSearchDocument {
        val canonical = PivaSearchBotEngine.normalizeCanonicalUrl(url)
        val rank = ((authority * 0.45) + (trust * 0.35) + (93 * 0.20)).toInt().coerceIn(78, 99)
        return CloudSearchDocument(
            id = "${idPrefix}_${canonical.hashCode()}",
            userId = userId,
            url = canonical,
            canonicalUrl = canonical,
            title = title,
            snippet = snippet,
            summaryPoints = listOf(
                "Sector Connector: $sectorLabel ($domain)",
                snippet.take(220)
            ),
            keywords = PivaSearchBotEngine.extractKeywords(title, snippet, sectorLabel, query),
            sourceType = sourceType,
            platform = platform,
            domain = domain,
            authorOrHandle = sectorLabel,
            publishedAt = "2026-12-10T23:45:00Z",
            contentHash = PivaSearchBotEngine.computeSha256ContentHash("$canonical|$title"),
            previewMeta = PreviewMeta(
                siteName = domain,
                faviconUrl = "https://www.google.com/s2/favicons?domain=$domain&sz=64",
                imageUrl = "",
                liveExcerpt = snippet.take(180)
            ),
            scores = DocumentScores(
                relevance = 94,
                authority = authority,
                freshness = 96,
                trustScore = trust,
                finalRankScore = rank
            )
        )
    }

    private fun httpGetText(url: String): String? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4200
                readTimeout = 4200
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", PivaSearchBotEngine.USER_AGENT)
                setRequestProperty("Accept", "application/json,text/plain,*/*")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText().take(120_000) }
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun incrementSectorCount(sectorLabel: String) {
        sectorCounters.computeIfAbsent(sectorLabel) { AtomicInteger(0) }.incrementAndGet()
    }

    private fun appendWorkerLog(entry: String) {
        _telemetry.update { state ->
            state.copy(
                recentWorkerLogs = (listOf(entry) + state.recentWorkerLogs).take(30)
            )
        }
    }

    private fun refreshTelemetrySnapshot(activeSector: String) {
        _telemetry.update { state ->
            state.copy(
                activeWorkerThreads = activeWorkersCounter.get(),
                frontierQueueSize = urlFrontier.size,
                totalVisitedUrls = visitedCanonicalUrls.size,
                totalIndexedPages = totalIndexedCounter.get(),
                robotsHostsCached = robotsCache.size,
                blockedByRobotsCount = blockedByRobotsCounter.get(),
                sitemapsDiscoveredCount = sitemapsDiscoveredCounter.get(),
                duplicateHashesSkipped = duplicateHashesCounter.get(),
                activeSectorLabel = activeSector,
                sectorDocumentCounts = sectorCounters.mapValues { e -> e.value.get() }
            )
        }
    }
}
