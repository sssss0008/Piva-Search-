package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.ZeroKnowledgeEncryptedEnvelope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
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

@Keep
@IgnoreExtraProperties
data class CloudIndexedCrawledPage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val url: String = "",
    val canonicalUrl: String = "",
    val domain: String = "",
    val title: String = "",
    val description: String = "",
    val h1: String = "",
    val cleanText: String = "",
    val readerHtml: String = "",
    val tokens: List<String> = emptyList(),
    val outboundLinks: List<String> = emptyList(),
    val inboundAnchorText: List<String> = emptyList(),
    val pageRankScore: Double = 85.0,
    val trustScore: Int = 94,
    val wordCount: Int = 350,
    val language: String = "en",
    val contentType: String = "web",
    val faviconUrl: String = "",
    val thumbnailUrl: String = "",
    val datePublished: String = "2026-12-09T00:00:00Z",
    @ServerTimestamp val lastCrawledAt: Timestamp? = null,
    val contentHash: String = ""
)

@Keep
@IgnoreExtraProperties
data class CloudDomainGraphNode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val domain: String = "",
    val inboundLinkCount: Int = 12,
    val outboundLinkCount: Int = 8,
    val pageRankScore: Double = 88.0,
    val robotsTxtRules: String = "User-agent: *\nAllow: /",
    val crawlDelayMs: Int = 500,
    @ServerTimestamp val lastRobotsFetchAt: Timestamp? = null,
    val isVerifiedHttps: Boolean = true,
    val trustTier: String = "VERIFIED_AUTHORITY"
)

@Keep
@IgnoreExtraProperties
data class CloudKnowledgeEntityRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entityName: String = "",
    val category: String = "Entity & Knowledge",
    val summary: String = "",
    val thumbnailUrl: String = "",
    val officialUrl: String = "",
    val quickFacts: List<String> = emptyList(),
    val relatedQueries: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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

@Keep
@IgnoreExtraProperties
data class CloudZeroKnowledgeBookmarkVault(
    @DocumentId val id: String = "",
    val userId: String = "",
    val vaultVersion: Int = 1,
    val kdfAlgorithm: String = "PBKDF2WithHmacSHA256",
    val kdfIterations: Int = 100_000,
    val saltHex: String = "",
    val ivHex: String = "",
    val ciphertextHex: String = "",
    val payloadSha256: String = "",
    val deviceLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEnvelope(): ZeroKnowledgeEncryptedEnvelope = ZeroKnowledgeEncryptedEnvelope(
        vaultVersion = vaultVersion,
        kdfAlgorithm = kdfAlgorithm,
        kdfIterations = kdfIterations,
        saltHex = saltHex,
        ivHex = ivHex,
        ciphertextHex = ciphertextHex,
        payloadSha256 = payloadSha256,
        bookmarkCountCipherMeta = 0,
        deviceLabel = deviceLabel
    )
}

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
    private val indexedCrawledPagesPath = "crawled_pages"
    private val domainGraphPath = "domain_graph"
    private val knowledgeEntitiesPath = "knowledge_entities"
    private val crawlQueuePath = "crawl_queue"
    private val userHistoryPath = "users/$userId/user_history"
    private val crawledPagesPath = "users/$userId/crawled_pages"
    private val searchHistoryPath = "users/$userId/search_history"
    private val bookmarksPath = "users/$userId/bookmarks"
    private val zkBookmarkVaultsPath = "users/$userId/zk_bookmark_vaults"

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

    fun observeIndexedCrawledPages(): Flow<List<CloudIndexedCrawledPage>> =
        db.collection(indexedCrawledPagesPath)
            .whereEqualTo("userId", userId)
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects<CloudIndexedCrawledPage>()
                    .sortedByDescending { it.pageRankScore }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, indexedCrawledPagesPath)
                emit(emptyList())
            }

    fun observeDomainGraph(): Flow<List<CloudDomainGraphNode>> =
        db.collection(domainGraphPath)
            .whereEqualTo("userId", userId)
            .limit(60)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects<CloudDomainGraphNode>()
                    .sortedByDescending { it.pageRankScore }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, domainGraphPath)
                emit(emptyList())
            }

    fun observeKnowledgeEntities(): Flow<List<CloudKnowledgeEntityRecord>> =
        db.collection(knowledgeEntitiesPath)
            .whereEqualTo("userId", userId)
            .limit(40)
            .snapshots()
            .map { snapshot -> snapshot.toObjects<CloudKnowledgeEntityRecord>() }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e as Exception, OperationType.LIST, knowledgeEntitiesPath)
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

    suspend fun upsertSearchDocument(doc: CloudSearchDocument): Result<Boolean> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("User must be signed in to index search_documents"))
        }
        val hash = doc.contentHash.ifBlank {
            PivaSearchBotEngine.computeSha256ContentHash("${doc.canonicalUrl}|${doc.title}|${doc.snippet}")
        }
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
            // Mirror into standardized /crawled_pages and /domain_graph as well
            upsertIndexedCrawledPageFromDoc(doc, hash)
            upsertDomainGraphNode(
                domain = doc.domain.ifBlank { "web.org" },
                inboundLinkCount = (doc.scores.authority / 4).coerceAtLeast(3),
                outboundLinkCount = doc.summaryPoints.size.coerceAtLeast(2),
                pageRankScore = doc.scores.authority.toDouble().coerceIn(10.0, 100.0),
                isVerifiedHttps = doc.url.startsWith("https://"),
                trustTier = if (doc.scores.trustScore >= 90) "VERIFIED_AUTHORITY" else "ESTABLISHED_PORTAL"
            )
            Result.success(true)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    suspend fun upsertIndexedCrawledPageFromDoc(
        doc: CloudSearchDocument,
        hash: String
    ): Result<Unit> {
        if (userId.isBlank()) return Result.success(Unit)
        val canonical = doc.canonicalUrl.ifBlank { doc.url }.take(2040).ifBlank { "https://en.wikipedia.org" }
        val pageId = sanitizeDocId(canonical)
        val docPath = "$indexedCrawledPagesPath/$pageId"
        val cleanBody = buildString {
            append(doc.snippet)
            if (doc.summaryPoints.isNotEmpty()) {
                append("\n\n")
                append(doc.summaryPoints.joinToString("\n• ", prefix = "• "))
            }
        }.take(14000)
        val readerHtml = buildString {
            append("<article class=\"piva-reader\">")
            append("<h1>${doc.title.replace("<", "&lt;")}</h1>")
            append("<p class=\"lead\">${doc.snippet.replace("<", "&lt;")}</p>")
            if (doc.summaryPoints.isNotEmpty()) {
                append("<ul>")
                doc.summaryPoints.forEach { pt ->
                    append("<li>${pt.replace("<", "&lt;")}</li>")
                }
                append("</ul>")
            }
            append("</article>")
        }.take(19000)
        val mappedContentType = when (doc.sourceType) {
            "news" -> "news"
            "map" -> "place"
            else -> when (doc.platform) {
                "youtube" -> "video"
                else -> "web"
            }
        }
        val wordCount = cleanBody.split(Regex("\\s+")).count { it.isNotBlank() }.coerceAtLeast(150)
        val payload = mapOf(
            "userId" to userId,
            "url" to doc.url.take(2040).ifBlank { canonical },
            "canonicalUrl" to canonical,
            "domain" to doc.domain.take(250).ifBlank { "web.org" },
            "title" to doc.title.take(490).ifBlank { "Indexed Web Document" },
            "description" to doc.snippet.take(2900),
            "h1" to doc.title.take(490),
            "cleanText" to cleanBody,
            "readerHtml" to readerHtml,
            "tokens" to doc.keywords.take(100).map { it.lowercase().take(64) },
            "outboundLinks" to listOf(canonical),
            "inboundAnchorText" to listOf(doc.title.take(160), doc.domain.take(120)),
            "pageRankScore" to doc.scores.authority.toDouble().coerceIn(0.0, 100.0),
            "trustScore" to doc.scores.trustScore.coerceIn(0, 100),
            "wordCount" to wordCount.coerceIn(0, 500000),
            "language" to "en",
            "contentType" to mappedContentType,
            "faviconUrl" to (doc.previewMeta?.faviconUrl ?: "https://www.google.com/s2/favicons?domain=${doc.domain}&sz=64").take(2040),
            "thumbnailUrl" to (doc.previewMeta?.imageUrl ?: "").take(2040),
            "datePublished" to doc.publishedAt.take(60).ifBlank { "2026-12-08T00:00:00Z" },
            "lastCrawledAt" to FieldValue.serverTimestamp(),
            "contentHash" to hash.take(120)
        )
        return try {
            db.collection(indexedCrawledPagesPath).document(pageId).set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    suspend fun upsertDomainGraphNode(
        domain: String,
        inboundLinkCount: Int = 10,
        outboundLinkCount: Int = 6,
        pageRankScore: Double = 88.0,
        robotsTxtRules: String = "User-agent: *\nAllow: /",
        crawlDelayMs: Int = 500,
        isVerifiedHttps: Boolean = true,
        trustTier: String = "VERIFIED_AUTHORITY"
    ): Result<Unit> {
        if (userId.isBlank() || domain.isBlank()) return Result.success(Unit)
        val cleanDomain = domain.lowercase().trim().take(250)
        val domainId = sanitizeDocId(cleanDomain)
        val docPath = "$domainGraphPath/$domainId"
        val payload = mapOf(
            "userId" to userId,
            "domain" to cleanDomain,
            "inboundLinkCount" to inboundLinkCount.coerceIn(0, 10000000),
            "outboundLinkCount" to outboundLinkCount.coerceIn(0, 10000000),
            "pageRankScore" to pageRankScore.coerceIn(0.0, 100.0),
            "robotsTxtRules" to robotsTxtRules.take(3900),
            "crawlDelayMs" to crawlDelayMs.coerceIn(0, 120000),
            "lastRobotsFetchAt" to FieldValue.serverTimestamp(),
            "isVerifiedHttps" to isVerifiedHttps,
            "trustTier" to trustTier.take(60).ifBlank { "VERIFIED_AUTHORITY" }
        )
        return try {
            db.collection(domainGraphPath).document(domainId).set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    suspend fun upsertKnowledgeEntity(
        entityName: String,
        category: String,
        summary: String,
        thumbnailUrl: String,
        officialUrl: String,
        quickFacts: List<String>,
        relatedQueries: List<String>
    ): Result<Unit> {
        if (userId.isBlank() || entityName.isBlank()) return Result.success(Unit)
        val entityId = sanitizeDocId(entityName)
        val docPath = "$knowledgeEntitiesPath/$entityId"
        val payload = mapOf(
            "userId" to userId,
            "entityName" to entityName.take(290),
            "category" to category.take(110).ifBlank { "Entity & Knowledge" },
            "summary" to summary.take(4900),
            "thumbnailUrl" to thumbnailUrl.take(2040),
            "officialUrl" to officialUrl.take(2040),
            "quickFacts" to quickFacts.take(25).map { it.take(300) },
            "relatedQueries" to relatedQueries.take(18).map { it.take(180) },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(knowledgeEntitiesPath).document(entityId).set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    suspend fun deleteSearchDocument(docIdOrUrl: String): Result<Unit> {
        if (userId.isBlank()) return Result.success(Unit)
        val docId = if (docIdOrUrl.startsWith("http")) sanitizeDocId(docIdOrUrl) else docIdOrUrl
        val docPath = "$searchDocumentsPath/$docId"
        return try {
            db.collection(searchDocumentsPath).document(docId).delete().await()
            db.collection(indexedCrawledPagesPath).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.DELETE, docPath))
        }
    }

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
        val validSource = if (sourceType in listOf("web", "encyclopedia", "news", "social", "map")) sourceType else "web"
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

    /**
     * Pushes a client-side AES-256-GCM encrypted bookmark vault to Firestore.
     * Preserves immutable createdAt on updates (via .update) and sets both createdAt/updatedAt
     * server timestamps on initial creation. Plaintext bookmarks never leave the client.
     */
    suspend fun pushZeroKnowledgeBookmarkVault(
        envelope: ZeroKnowledgeEncryptedEnvelope,
        vaultId: String = "primary_vault"
    ): Result<Unit> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Sign in with Google to sync encrypted bookmark vaults across devices."))
        }
        val safeVaultId = sanitizeDocId(vaultId).ifBlank { "primary_vault" }
        val docPath = "$zkBookmarkVaultsPath/$safeVaultId"
        val docRef = db.collection(zkBookmarkVaultsPath).document(safeVaultId)

        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updatePayload = mapOf(
                    "vaultVersion" to envelope.vaultVersion.coerceIn(1, 10),
                    "kdfAlgorithm" to envelope.kdfAlgorithm,
                    "kdfIterations" to envelope.kdfIterations.coerceIn(10_000, 1_000_000),
                    "saltHex" to envelope.saltHex,
                    "ivHex" to envelope.ivHex,
                    "ciphertextHex" to envelope.ciphertextHex,
                    "payloadSha256" to envelope.payloadSha256,
                    "deviceLabel" to envelope.deviceLabel.take(120).ifBlank { "Piva Android" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to userId,
                    "vaultVersion" to envelope.vaultVersion.coerceIn(1, 10),
                    "kdfAlgorithm" to envelope.kdfAlgorithm,
                    "kdfIterations" to envelope.kdfIterations.coerceIn(10_000, 1_000_000),
                    "saltHex" to envelope.saltHex,
                    "ivHex" to envelope.ivHex,
                    "ciphertextHex" to envelope.ciphertextHex,
                    "payloadSha256" to envelope.payloadSha256,
                    "deviceLabel" to envelope.deviceLabel.take(120).ifBlank { "Piva Android" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.WRITE, docPath))
        }
    }

    /**
     * Pulls the user's opaque encrypted bookmark vault from Firestore for local decryption.
     */
    suspend fun pullZeroKnowledgeBookmarkVault(
        vaultId: String = "primary_vault"
    ): Result<CloudZeroKnowledgeBookmarkVault?> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Sign in with Google to pull your encrypted bookmark vault."))
        }
        val safeVaultId = sanitizeDocId(vaultId).ifBlank { "primary_vault" }
        val docPath = "$zkBookmarkVaultsPath/$safeVaultId"
        return try {
            val snap = db.collection(zkBookmarkVaultsPath).document(safeVaultId).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val vault = snap.toObject(
                    CloudZeroKnowledgeBookmarkVault::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(vault)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(handleFirestoreError(e, OperationType.GET, docPath))
        }
    }
}
