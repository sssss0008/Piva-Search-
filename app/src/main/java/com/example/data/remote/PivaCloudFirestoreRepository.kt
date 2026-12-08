package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.firestore.toObjects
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
data class CloudCrawledPage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val url: String = "",
    val title: String = "",
    val domain: String = "",
    val snippet: String = "",
    val category: String = "",
    val crawlerAgent: String = "PivaBot/3.0",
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

    private val crawledPagesPath = "users/$userId/crawled_pages"
    private val searchHistoryPath = "users/$userId/search_history"
    private val bookmarksPath = "users/$userId/bookmarks"

    fun observeCrawledPages(): Flow<List<CloudCrawledPage>> =
        db.collection(crawledPagesPath)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snapshot -> snapshot.toObjects<CloudCrawledPage>() }
            .catch { e ->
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
                handleFirestoreError(e as Exception, OperationType.LIST, bookmarksPath)
                emit(emptyList())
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
            crawlerAgent = "PivaBot/3.0",
            authorityScore = authorityScore.coerceIn(0, 100)
        )
        return try {
            db.collection(crawledPagesPath).document(docId).set(entry).await()
            Result.success(Unit)
        } catch (e: Exception) {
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
            Result.failure(handleFirestoreError(e, OperationType.DELETE, docPath))
        }
    }
}
