package com.example.openstack

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class SearchCategory(val apiValue: String, val label: String) {
    ALL("web", "All"),
    NEWS("news", "News"),
    IMAGES("images", "Images")
}

@JsonClass(generateAdapter = true)
data class SearchResultItem(
    @Json(name = "id") val id: String = "",
    @Json(name = "url") val url: String = "",
    @Json(name = "domain") val domain: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "snippet") val snippet: String = "",
    @Json(name = "favicon_url") val faviconUrl: String = "",
    @Json(name = "thumbnail_url") val thumbnailUrl: String = "",
    @Json(name = "category") val category: String = "web",
    @Json(name = "source") val source: String = "Piva Index",
    @Json(name = "relevance_score") val relevanceScore: Double = 0.0,
    @Json(name = "inbound_links_count") val inboundLinksCount: Int = 0,
    @Json(name = "crawled_at") val crawledAt: Long = 0L
) {
    fun toDisplayBreadcrumb(): String {
        val cleaned = url
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .trimEnd('/')
        if (cleaned.length <= 44) return cleaned
        val segments = cleaned.split("/")
        return if (segments.size >= 2) {
            "${segments.first()} › ${segments.drop(1).joinToString(" › ").take(26)}…"
        } else {
            cleaned.take(44) + "…"
        }
    }
}

@JsonClass(generateAdapter = true)
data class SearchResponse(
    @Json(name = "query") val query: String = "",
    @Json(name = "page") val page: Int = 1,
    @Json(name = "category") val category: String = "web",
    @Json(name = "latency_ms") val latencyMs: Long = 0L,
    @Json(name = "total_results") val totalResults: Int = 0,
    @Json(name = "piva_index_hits") val pivaIndexHits: Int = 0,
    @Json(name = "live_web_hits") val liveWebHits: Int = 0,
    @Json(name = "flywheel_queued") val flywheelQueued: Int = 0,
    @Json(name = "results") val results: List<SearchResultItem> = emptyList(),
    @Transient val servedFromOfflineCache: Boolean = false,
    @Transient val servedFromOnDeviceFallback: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SuggestResponse(
    @Json(name = "query") val query: String = "",
    @Json(name = "suggestions") val suggestions: List<String> = emptyList(),
    @Json(name = "latency_ms") val latencyMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class BackendServiceStatus(
    @Json(name = "index_adapter") val indexAdapter: String = "typesense",
    @Json(name = "typesense_ok") val typesenseOk: Boolean = false,
    @Json(name = "searxng_ok") val searxngOk: Boolean = false,
    @Json(name = "firestore_connected") val firestoreConnected: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BackendHealthResponse(
    @Json(name = "status") val status: String = "offline",
    @Json(name = "services") val services: BackendServiceStatus = BackendServiceStatus(),
    @Json(name = "timestamp") val timestamp: String = ""
)

@JsonClass(generateAdapter = true)
data class CrawlEnqueueRequest(
    @Json(name = "url") val url: String
)

@JsonClass(generateAdapter = true)
data class CrawlEnqueueResponse(
    @Json(name = "accepted") val accepted: Boolean = false,
    @Json(name = "url") val url: String = "",
    @Json(name = "url_hash") val urlHash: String = "",
    @Json(name = "newly_enqueued") val newlyEnqueued: Boolean = false
)

sealed interface OpenStackSearchUiState {
    data object Idle : OpenStackSearchUiState
    data class Loading(val query: String, val category: SearchCategory) : OpenStackSearchUiState
    data class Success(
        val response: SearchResponse,
        val isLoadingMore: Boolean = false,
        val hasMorePages: Boolean = true
    ) : OpenStackSearchUiState
    data class Error(val query: String, val message: String) : OpenStackSearchUiState
}
