package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.firestore.toObjects
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
): Exception {
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfo = JSONArray().apply {
        currentUser?.providerData?.forEach { userInfo ->
            put(
                JSONObject().apply {
                    put("providerId", userInfo.providerId)
                    put("displayName", userInfo.displayName ?: JSONObject.NULL)
                    put("email", userInfo.email ?: JSONObject.NULL)
                    put("photoUrl", userInfo.photoUrl?.toString() ?: JSONObject.NULL)
                }
            )
        }
    }

    val errInfo = JSONObject().apply {
        put("error", error.message ?: "Unknown Firestore error")
        put("operationType", operationType.name.lowercase())
        put("path", path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", currentUser?.uid ?: JSONObject.NULL)
                put("email", currentUser?.email ?: JSONObject.NULL)
                put("emailVerified", currentUser?.isEmailVerified ?: JSONObject.NULL)
                put("isAnonymous", currentUser?.isAnonymous ?: JSONObject.NULL)
                put("tenantId", currentUser?.tenantId ?: JSONObject.NULL)
                put("providerInfo", providerInfo)
            }
        )
    }

    val jsonString = errInfo.toString()
    Log.e("FirestoreError", jsonString, error)
    return RuntimeException(jsonString, error)
}

@Keep
@IgnoreExtraProperties
data class PlaceMeta(
    val address: String = "",
    val rating: Double = 4.8,
    val category: String = "",
    val hours: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "address" to address,
        "rating" to rating,
        "category" to category,
        "hours" to hours,
        "lat" to lat,
        "lng" to lng
    )
}

@Keep
@IgnoreExtraProperties
data class PreviewMeta(
    val siteName: String = "",
    val faviconUrl: String = "",
    val imageUrl: String = "",
    val liveExcerpt: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "siteName" to siteName,
        "faviconUrl" to faviconUrl,
        "imageUrl" to imageUrl,
        "liveExcerpt" to liveExcerpt
    )
}

@Keep
@IgnoreExtraProperties
data class DocumentScores(
    val relevance: Int = 90,
    val authority: Int = 90,
    val freshness: Int = 88,
    val trustScore: Int = 92,
    val finalRankScore: Int = 91
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "relevance" to relevance.coerceIn(0, 100),
        "authority" to authority.coerceIn(0, 100),
        "freshness" to freshness.coerceIn(0, 100),
        "trustScore" to trustScore.coerceIn(0, 100),
        "finalRankScore" to finalRankScore.coerceIn(0, 100)
    )
}

/**
 * Cloud Firestore `search_documents` collection model matching the TypeScript SearchDocument interface:
 * - sourceType: "web" | "encyclopedia" | "social" | "map"
 * - platform: "website" | "wikipedia" | "britannica" | "youtube" | "facebook" | "x" | "linkedin" | "maps"
 */
@Keep
@IgnoreExtraProperties
data class CloudSearchDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val url: String = "",
    val canonicalUrl: String = "",
    val title: String = "",
    val snippet: String = "",
    val summaryPoints: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val sourceType: String = "web",
    val platform: String = "website",
    val domain: String = "",
    val authorOrHandle: String = "",
    val publishedAt: String = "2026-12-08T00:00:00Z",
    @ServerTimestamp val fetchedAt: Timestamp? = null,
    val contentHash: String = "",
    val placeMeta: PlaceMeta? = null,
    val previewMeta: PreviewMeta? = null,
    val scores: DocumentScores = DocumentScores()
)

/**
 * Cloud Firestore `crawl_queue` collection model:
 * - status: "pending" | "crawled" | "blocked" | "error"
 */
@Keep
@IgnoreExtraProperties
data class CloudCrawlQueueItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val url: String = "",
    val domain: String = "",
    val sourceType: String = "web",
    val status: String = "crawled",
    val priority: Int = 90,
    val nextCrawlAt: String = "2026-12-09T00:00:00Z",
    val retryCount: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Cloud Firestore `users/{userId}/user_history` collection model.
 */
@Keep
@IgnoreExtraProperties
data class CloudUserHistoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    val sourceFilter: String = "all",
    val savedUrl: String = "",
    val savedTitle: String = "",
    val resultCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCrawledPage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val url: String = "",
    val title: String = "",
    val domain: String = "",
    val snippet: String = "",
    val category: String = "",
    val crawlerAgent: String = "PivaSearchBot/1.0",
    val authorityScore: Int = 90,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSearchHistory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    val portalFilter: String = "All",
    val resultCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBookmark(
    @DocumentId val id: String = "",
    val userId: String = "",
    val url: String = "",
    val title: String = "",
    val domain: String = "",
    val snippet: String = "",
    val imageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

class PivaCloudFirestoreRepository(
    private val db: FirebaseFirestore,
    private val userId: String
) {
    companion object {
        fun create(context: Context, userId: String): PivaCloudFirestoreRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(databaseId)
            return PivaCloudFirestoreRepository(firestore, userId)
        }

        fun sanitizeDocId(rawKey: String): String {
            val cleaned = rawKey.lowercase()
                .replace(Regex("https?://"), "")
                .replace(Regex("[^a-z0-9_\\-]"), "_")
                .trim('_')
                .take(96)
            return cleaned.ifBlank { "doc_${System.currentTimeMillis()}" }
        }
    }

    private val searchDocumentsPath = "search_documents"
    private val crawlQueuePath = "crawl_queue"
    private val userHistoryPath = "users/$userId/user_history"
    private val crawledPagesPath = "users/$userId/crawled_pages"
    private val searchHistoryPath = "users/$userId/search_history"
    private val bookmarksPath = "users/$userId/bookmarks"

    // In-memory contentHash cache for fast SHA-256 deduplication prior to Firestore writes
    private val seenContentHashes = mutableSetOf<String>()

    fun observeSearchDocuments(): Flow<List<CloudSearchDocument>> =
        db.collection(searchDocumentsPath)
            .whereEqualTo("userId", userId)
            .limit(80)
            .snapshots()
            .map { snapshot ->
                val docs = snapshot.toObjects<CloudSearchDocument>()
                docs.forEach { doc ->
                    if (doc.contentHash.isNotBlank()) {
                        seenContentHashes.add(doc.contentHash)
                    }
                }
                docs.sortedByDescending { it.scores.finalRankScore }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, searchDocumentsPath)
                emit(emptyList())
            }

    fun observeCrawlQueue(): Flow<List<CloudCrawlQueueItem>> =
        db.collection(crawlQueuePath)
            .whereEqualTo("userId", userId)
            .limit(50)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects<CloudCrawlQueueItem>()
                    .sortedByDescending { it.priority }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, crawlQueuePath)
                emit(emptyList())
            }

    fun observeUserHistory(): Flow<List<CloudUserHistoryItem>> =
        db.collection(userHistoryPath)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snapshot -> snapshot.toObjects<CloudUserHistoryItem>() }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, userHistoryPath)
                emit(emptyList())
            }

    fun observeCrawledPages(): Flow<List<CloudCrawledPage>> =
        db.collection(crawledPagesPath)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snapshot -> snapshot.toObjects<CloudCrawledPage>() }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, crawledPagesPath)
                emit(emptyList())
            }

    fun observeSearchHistory(): Flow<List<CloudSearchHistory>> =
        db.collection(searchHistoryPath)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(35)
            .snapshots()
            .map { snapshot -> snapshot.toObjects<CloudSearchHistory>() }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, searchHistoryPath)
                emit(emptyList())
            }

    fun observeBookmarks(): Flow<List<CloudBookmark>> =
        db.collection(bookmarksPath)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snapshot -> snapshot.toObjects<CloudBookmark>() }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, bookmarksPath)
                emit(emptyList())
            }

    /**
     * Upserts a normalized, SHA-256 deduplicated `CloudSearchDocument` into `/search_documents/{docId}`
     * matching the exact `firestore.rules` schema.
     */
    suspend fun upsertSearchDocument(doc: CloudSearchDocument): Result<Boolean> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("User must be signed in to index search_documents"))
        }
        val hash = doc.contentHash.ifBlank {
            PivaSearchBotEngine.computeSha256ContentHash("${doc.canonicalUrl}|${doc.title}|${doc.snippet}")
        }
        // Content-hash deduplication check
        if (seenContentHashes.contains(hash)) {
            return Result.success(false)
        }

        val docId = sanitizeDocId(doc.canonicalUrl.ifBlank { doc.url })
        val docPath = "$searchDocumentsPath/$docId"
        val validSourceType = if (doc.sourceType in listOf("web", "encyclopedia", "news", "social", "map")) {
            doc.sourceType
        } else {
            "web"
        }
        val validPlatform = if (doc.platform in listOf("website", "wikipedia", "britannica", "youtube", "facebook", "x", "linkedin", "maps")) {
            doc.platform
        } else {
            "website"
        }

        val payload = mutableMapOf<String, Any>(
            "userId" to userId,
            "url" to doc.url.take(2040).ifBlank { "https://en.wikipedia.org" },
            "canonicalUrl" to doc.canonicalUrl.take(2040).ifBlank { doc.url.take(2040) },
            "title" to doc.title.take(490).ifBlank { doc.domain.ifBlank { "Indexed Web Document" } },
            "snippet" to doc.snippet.take(4900),
            "summaryPoints" to doc.summaryPoints.take(18).map { it.take(400) },
            "keywords" to doc.keywords.take(75).map { it.lowercase().take(64) },
            "sourceType" to validSourceType,
            "platform" to validPlatform,
            "domain" to doc.domain.take(250).ifBlank { "web.org" },
            "authorOrHandle" to doc.authorOrHandle.take(250),
            "publishedAt" to doc.publishedAt.take(60).ifBlank { "2026-12-08T00:00:00Z" },
            "fetchedAt" to FieldValue.serverTimestamp(),
            "contentHash" to hash.take(120),
            "scores" to doc.scores.toFirestoreMap()
        )
        doc.placeMeta?.let { payload["placeMeta"] = it.toFirestoreMap() }
        doc.previewMeta?.let { payload["previewMeta"] = it.toFirestoreMap() }

        return try {
            db.collection(searchDocumentsPath).document(docId).set(payload).await()
            seenContentHashes.add(hash)
            Result.success(true)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    /**
     * Adds or updates an entry in `/crawl_queue/{queueId}`.
     */
    suspend fun upsertCrawlQueueItem(
        url: String,
        domain: String,
        sourceType: String = "web",
        status: String = "crawled",
        priority: Int = 90,
        retryCount: Int = 0
    ): Result<Unit> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("User must be signed in to update crawl_queue"))
        }
        val normalizedUrl = PivaSearchBotEngine.normalizeCanonicalUrl(url)
        val queueId = sanitizeDocId(normalizedUrl)
        val docPath = "$crawlQueuePath/$queueId"
        val validSource = if (sourceType in listOf("web", "encyclopedia", "social", "map")) sourceType else "web"
        val validStatus = if (status in listOf("pending", "crawled", "blocked", "error")) status else "crawled"

        val payload = mapOf(
            "userId" to userId,
            "url" to normalizedUrl.take(2040),
            "domain" to domain.ifBlank { PivaSearchBotEngine.extractDomain(normalizedUrl) }.take(250),
            "sourceType" to validSource,
            "status" to validStatus,
            "priority" to priority.coerceIn(1, 100),
            "nextCrawlAt" to "2026-12-09T00:00:00Z",
            "retryCount" to retryCount.coerceIn(0, 50),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            db.collection(crawlQueuePath).document(queueId).set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    /**
     * Records a search query or saved result in `/users/{userId}/user_history/{historyId}`.
     */
    suspend fun recordUserHistoryItem(
        query: String,
        sourceFilter: String = "all",
        savedUrl: String = "",
        savedTitle: String = "",
        resultCount: Int = 0
    ): Result<Unit> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank() || userId.isBlank()) return Result.success(Unit)
        val docId = sanitizeDocId("${trimmedQuery}_${System.currentTimeMillis()}")
        val docPath = "$userHistoryPath/$docId"

        val payload = mapOf(
            "userId" to userId,
            "query" to trimmedQuery.take(490),
            "sourceFilter" to sourceFilter.ifBlank { "all" }.take(60),
            "savedUrl" to savedUrl.take(2040),
            "savedTitle" to savedTitle.take(490),
            "resultCount" to resultCount.coerceIn(0, 100000),
            "createdAt" to FieldValue.serverTimestamp()
        )

        return try {
            db.collection(userHistoryPath).document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.CREATE, docPath))
        }
    }

    suspend fun saveCrawledPage(
        url: String,
        title: String,
        domain: String,
        snippet: String,
        category: String,
        authorityScore: Int = 92
    ): Result<Unit> {
        val docId = sanitizeDocId(url)
        val docPath = "$crawledPagesPath/$docId"
        val entry = CloudCrawledPage(
            userId = userId,
            url = url.take(2040),
            title = title.ifBlank { domain }.take(490),
            domain = domain.ifBlank { "web.org" }.take(250),
            snippet = snippet.take(4900),
            category = category.ifBlank { "Web" }.take(110),
            crawlerAgent = "PivaSearchBot/1.0",
            authorityScore = authorityScore.coerceIn(0, 100)
        )
        return try {
            db.collection(crawledPagesPath).document(docId).set(entry).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.CREATE, docPath))
        }
    }

    suspend fun recordSearchHistory(
        query: String,
        portalFilter: String,
        resultCount: Int
    ): Result<Unit> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return Result.success(Unit)
        val docId = sanitizeDocId("${trimmed}_${System.currentTimeMillis()}")
        val docPath = "$searchHistoryPath/$docId"
        val entry = CloudSearchHistory(
            userId = userId,
            query = trimmed.take(490),
            portalFilter = portalFilter.ifBlank { "All" }.take(95),
            resultCount = resultCount.coerceIn(0, 100000)
        )
        return try {
            db.collection(searchHistoryPath).document(docId).set(entry).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.CREATE, docPath))
        }
    }

    suspend fun upsertBookmark(
        url: String,
        title: String,
        domain: String,
        snippet: String,
        imageUrl: String = ""
    ): Result<Unit> {
        val docId = sanitizeDocId(url)
        val docPath = "$bookmarksPath/$docId"
        val entry = CloudBookmark(
            userId = userId,
            url = url.take(2040),
            title = title.ifBlank { domain }.take(490),
            domain = domain.ifBlank { "web.org" }.take(250),
            snippet = snippet.take(3900),
            imageUrl = imageUrl.take(2040)
        )
        return try {
            db.collection(bookmarksPath).document(docId).set(entry, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    suspend fun deleteBookmark(urlOrId: String): Result<Unit> {
        val docId = if (urlOrId.startsWith("http")) sanitizeDocId(urlOrId) else urlOrId
        val docPath = "$bookmarksPath/$docId"
        return try {
            db.collection(bookmarksPath).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.DELETE, docPath))
        }
    }
}
