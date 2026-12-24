package com.example.openstack

import com.example.data.remote.PivaBotPoliteCrawlerPipeline
import com.example.data.remote.PivaHybridLinkRanker
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

interface PivaOpenStackApiService {
    @GET("api/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1,
        @Query("category") category: String = "web",
        @Query("per_page") perPage: Int = 20
    ): SearchResponse

    @GET("api/suggest")
    suspend fun suggest(
        @Query("q") prefix: String
    ): SuggestResponse

    @GET("health")
    suspend fun health(): BackendHealthResponse

    @POST("api/crawl")
    suspend fun enqueueCrawl(
        @Body request: CrawlEnqueueRequest
    ): CrawlEnqueueResponse
}

/**
 * Production Retrofit + OkHttp repository for Piva Search's open-source backend
 * (Typesense + SearXNG + Crawlee + Firestore), featuring:
 * - Dynamic self-hosted base URL switching (default http://10.0.2.2:3000/ for Android Emulator)
 * - LRU in-memory offline cache for instant repeat queries
 * - Automatic graceful fallback to Piva's on-device hybrid ranker + live Wikipedia REST API
 *   when the Docker backend is unreachable.
 */
class PivaRepository(
    initialBaseUrl: String = DEFAULT_EMULATOR_BASE_URL
) {
    companion object {
        const val DEFAULT_EMULATOR_BASE_URL = "http://10.0.2.2:3000/"
        private const val MAX_CACHE_ENTRIES = 60
    }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("Accept", "application/json")
                .header("DNT", "1")
                .header("Sec-GPC", "1")
                .build()
            chain.proceed(req)
        }
        .build()

    @Volatile
    private var currentBaseUrl: String = normalizeBaseUrl(initialBaseUrl)

    @Volatile
    private var apiService: PivaOpenStackApiService = buildService(currentBaseUrl)

    private val responseCache = object : LinkedHashMap<String, SearchResponse>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SearchResponse>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    private val suggestCache = object : LinkedHashMap<String, List<String>>(80, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?): Boolean =
            size > 80
    }

    fun getBaseUrl(): String = currentBaseUrl

    fun updateBaseUrl(rawUrl: String): String {
        val normalized = normalizeBaseUrl(rawUrl)
        if (normalized != currentBaseUrl) {
            currentBaseUrl = normalized
            apiService = buildService(normalized)
        }
        return currentBaseUrl
    }

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().ifBlank { DEFAULT_EMULATOR_BASE_URL }
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
        return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
    }

    private fun buildService(baseUrl: String): PivaOpenStackApiService =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(httpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PivaOpenStackApiService::class.java)

    suspend fun checkBackendHealth(): Result<BackendHealthResponse> = withContext(Dispatchers.IO) {
        runCatching { apiService.health() }
    }

    suspend fun enqueueSeedUrl(url: String): Result<CrawlEnqueueResponse> = withContext(Dispatchers.IO) {
        runCatching { apiService.enqueueCrawl(CrawlEnqueueRequest(url = url.trim())) }
    }

    /**
     * Queries only the self-hosted Piva API (Typesense + SearXNG) and returns null immediately
     * if unreachable, allowing the main SearchRepository to blend live backend results without
     * duplicating on-device fallback work.
     */
    suspend fun searchRemoteBackendOnly(
        query: String,
        page: Int = 1,
        category: SearchCategory = SearchCategory.ALL
    ): SearchResponse? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext null
        runCatching {
            apiService.search(
                query = trimmed,
                page = page,
                category = category.apiValue,
                perPage = 20
            )
        }.getOrNull()
    }

    suspend fun search(
        query: String,
        page: Int = 1,
        category: SearchCategory = SearchCategory.ALL
    ): SearchResponse = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val cacheKey = "${trimmed.lowercase(Locale.US)}|${category.apiValue}|$page"

        // 1. Primary path: Live self-hosted Piva API (Typesense + SearXNG + Crawlee flywheel)
        val networkResult = runCatching {
            apiService.search(
                query = trimmed,
                page = page,
                category = category.apiValue,
                perPage = 20
            )
        }

        if (networkResult.isSuccess) {
            val response = networkResult.getOrThrow()
            synchronized(responseCache) {
                responseCache[cacheKey] = response
            }
            return@withContext response
        }

        // 2. Offline LRU cache hit
        synchronized(responseCache) { responseCache[cacheKey] }?.let { cached ->
            return@withContext cached.copy(servedFromOfflineCache = true)
        }

        // 3. On-device hybrid fallback (Piva local crawler index + live Wikipedia open REST endpoint)
        buildOnDeviceHybridFallback(trimmed, page, category)
    }

    suspend fun suggest(prefix: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = prefix.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        val key = trimmed.lowercase(Locale.US)

        val remote = runCatching { apiService.suggest(trimmed).suggestions }.getOrNull()
        if (!remote.isNullOrEmpty()) {
            synchronized(suggestCache) { suggestCache[key] = remote }
            return@withContext remote
        }

        synchronized(suggestCache) { suggestCache[key] }?.let { return@withContext it }

        // Local prefix suggestions from Piva's on-device indexed corpus + Wikipedia OpenSearch
        val localTitles = PivaBotPoliteCrawlerPipeline.crawledDocs.value
            .map { it.title }
            .filter { it.contains(trimmed, ignoreCase = true) }
            .take(4)

        val wikiSuggestions = fetchWikipediaOpenSearchSuggestions(trimmed)
        (localTitles + wikiSuggestions).distinctBy { it.lowercase(Locale.US) }.take(8)
    }

    private fun buildOnDeviceHybridFallback(
        query: String,
        page: Int,
        category: SearchCategory
    ): SearchResponse {
        val started = System.currentTimeMillis()
        val localDocs = PivaBotPoliteCrawlerPipeline.crawledDocs.value
        val edges = PivaBotPoliteCrawlerPipeline.linkGraphEdges.value

        val (ranked, _) = PivaHybridLinkRanker.rankHybrid(
            query = query,
            rawDocuments = localDocs,
            edges = edges
        )

        val localItems = ranked.take(8).map { r ->
            SearchResultItem(
                id = r.document.canonicalUrl.hashCode().toString(),
                url = r.document.canonicalUrl,
                domain = r.document.domain,
                title = r.document.title,
                snippet = r.groundedSnippet.ifBlank { r.document.bodyText.take(240) },
                faviconUrl = "https://www.google.com/s2/favicons?domain=${r.document.domain}&sz=64",
                thumbnailUrl = "",
                category = category.apiValue,
                source = "Piva Index",
                relevanceScore = r.breakdown.finalHybridScore,
                inboundLinksCount = r.document.incomingAnchorTexts.size.coerceAtLeast(1),
                crawledAt = (r.document.publishedAtMs ?: System.currentTimeMillis()) / 1000L
            )
        }

        val liveWikiItems = if (page == 1) fetchLiveWikipediaFallback(query, category) else emptyList()

        val merged = (localItems + liveWikiItems)
            .distinctBy { it.url.lowercase(Locale.US) }

        return SearchResponse(
            query = query,
            page = page,
            category = category.apiValue,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            totalResults = merged.size,
            pivaIndexHits = localItems.size,
            liveWebHits = liveWikiItems.size,
            flywheelQueued = 0,
            results = merged,
            servedFromOnDeviceFallback = true
        )
    }

    private fun fetchWikipediaOpenSearchSuggestions(prefix: String): List<String> {
        return runCatching {
            val encoded = URLEncoder.encode(prefix, "UTF-8")
            val endpoint = URL("https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=6&format=json")
            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3_500
                readTimeout = 3_500
                setRequestProperty("User-Agent", "PivaSearchAndroid/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching emptyList()
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val secondArray = Regex("\\[[^\\]]*\\]").findAll(raw).drop(1).firstOrNull()?.value ?: return@runCatching emptyList()
                Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(secondArray)
                    .map { it.groupValues[1].replace("\\\"", "\"") }
                    .toList()
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchLiveWikipediaFallback(query: String, category: SearchCategory): List<SearchResultItem> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val endpoint = URL(
                "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=6&utf8=&format=json"
            )
            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 4_000
                setRequestProperty("User-Agent", "PivaSearchAndroid/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching emptyList()
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val entryRegex = Regex("\\{\"ns\":0,\"title\":\"((?:[^\"\\\\]|\\\\.)*)\",\"pageid\":(\\d+).*?\"snippet\":\"((?:[^\"\\\\]|\\\\.)*)\"")
                entryRegex.findAll(raw).mapIndexed { idx, match ->
                    val title = match.groupValues[1].replace("\\\"", "\"")
                    val pageId = match.groupValues[2]
                    val snippet = match.groupValues[3]
                        .replace(Regex("<[^>]+>"), "")
                        .replace("&quot;", "\"")
                        .replace("&amp;", "&")
                        .replace("\\\"", "\"")
                    val slug = title.replace(" ", "_")
                    val url = "https://en.wikipedia.org/wiki/$slug"
                    SearchResultItem(
                        id = "wiki_$pageId",
                        url = url,
                        domain = "en.wikipedia.org",
                        title = title,
                        snippet = snippet.ifBlank { "Live Wikipedia reference article for $title." },
                        faviconUrl = "https://en.wikipedia.org/static/favicon/wikipedia.ico",
                        thumbnailUrl = "",
                        category = category.apiValue,
                        source = "Live Web",
                        relevanceScore = (84.0 - idx * 2.5),
                        inboundLinksCount = 12,
                        crawledAt = System.currentTimeMillis() / 1000L
                    )
                }.toList()
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())
    }
}
