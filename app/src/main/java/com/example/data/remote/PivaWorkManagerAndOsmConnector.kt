package com.example.data.remote

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.PivaTorSocks5ProxyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.min

// ==================== 1. WORKMANAGER BACKGROUND POLITE CRAWL WORKER ====================

/**
 * Real Android WorkManager CoroutineWorker that executes polite Piva Bot crawls in the background
 * respecting robots.txt, per-domain politeness delays, canonical URLs, and 64-bit SimHash dedup.
 */
class PivaBotBackgroundCrawlWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val seedUrl = inputData.getString(KEY_SEED_URL)
            ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: "https://en.wikipedia.org/wiki/Information_retrieval"
        val maxPages = inputData.getInt(KEY_MAX_PAGES, 3).coerceIn(1, 8)
        return runCatching {
            val summary = PivaBotPoliteCrawlerPipeline.runPoliteCrawlSession(seedUrl, maxPages)
            PivaWorkManagerCrawlScheduler.recordWorkerExecution(summary)
            Result.success(Data.Builder().putString(KEY_RESULT_SUMMARY, summary).build())
        }.getOrElse { ex ->
            PivaWorkManagerCrawlScheduler.recordWorkerExecution("Background crawl retry: ${ex.message ?: "network error"}")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_SEED_URL = "seed_url"
        const val KEY_MAX_PAGES = "max_pages"
        const val KEY_RESULT_SUMMARY = "result_summary"
        const val PERIODIC_WORK_NAME = "piva_bot_periodic_polite_crawl"
        const val ONE_TIME_WORK_NAME = "piva_bot_onetime_polite_crawl"
    }
}

data class BackgroundCrawlWorkerStatus(
    val periodicScheduled: Boolean = false,
    val lastRunSummary: String = "Idle — tap Schedule WorkManager to run background polite crawls.",
    val lastEnqueuedSeed: String = "https://en.wikipedia.org/wiki/Search_engine",
    val totalBackgroundRuns: Int = 0
)

object PivaWorkManagerCrawlScheduler {
    private val _status = MutableStateFlow(BackgroundCrawlWorkerStatus())
    val status: StateFlow<BackgroundCrawlWorkerStatus> = _status.asStateFlow()

    fun enqueueImmediateSeedCrawl(context: Context, seedUrl: String, maxPages: Int = 3): String {
        val normalized = if (seedUrl.trim().startsWith("http://") || seedUrl.trim().startsWith("https://")) {
            seedUrl.trim()
        } else {
            "https://${seedUrl.trim()}"
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val data = Data.Builder()
            .putString(PivaBotBackgroundCrawlWorker.KEY_SEED_URL, normalized)
            .putInt(PivaBotBackgroundCrawlWorker.KEY_MAX_PAGES, maxPages.coerceIn(1, 8))
            .build()
        val req = OneTimeWorkRequestBuilder<PivaBotBackgroundCrawlWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            PivaBotBackgroundCrawlWorker.ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req
        )
        val msg = "WorkManager enqueued background crawl for $normalized (max $maxPages pages)."
        _status.value = _status.value.copy(lastEnqueuedSeed = normalized, lastRunSummary = msg)
        return msg
    }

    fun togglePeriodicBackgroundCrawl(context: Context, enable: Boolean, seedUrl: String): String {
        val wm = WorkManager.getInstance(context)
        return if (enable) {
            val normalized = if (seedUrl.trim().startsWith("http")) seedUrl.trim() else "https://${seedUrl.trim()}"
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val data = Data.Builder()
                .putString(PivaBotBackgroundCrawlWorker.KEY_SEED_URL, normalized)
                .putInt(PivaBotBackgroundCrawlWorker.KEY_MAX_PAGES, 4)
                .build()
            val periodic = PeriodicWorkRequestBuilder<PivaBotBackgroundCrawlWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setInputData(data)
                .build()
            wm.enqueueUniquePeriodicWork(
                PivaBotBackgroundCrawlWorker.PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodic
            )
            val msg = "Scheduled 6-hour WorkManager background crawl for $normalized."
            _status.value = _status.value.copy(periodicScheduled = true, lastEnqueuedSeed = normalized, lastRunSummary = msg)
            msg
        } else {
            wm.cancelUniqueWork(PivaBotBackgroundCrawlWorker.PERIODIC_WORK_NAME)
            val msg = "Paused WorkManager periodic background crawling."
            _status.value = _status.value.copy(periodicScheduled = false, lastRunSummary = msg)
            msg
        }
    }

    fun recordWorkerExecution(summary: String) {
        val cur = _status.value
        _status.value = cur.copy(
            lastRunSummary = summary,
            totalBackgroundRuns = cur.totalBackgroundRuns + 1
        )
    }
}

// ==================== 2. PORTER STEMMER & LEVENSHTEIN SPELL-CHECKER ====================

object PivaTextIntelligenceEngine {

    private val stopwords = setOf(
        "the", "and", "for", "that", "this", "with", "from", "are", "was", "were",
        "have", "has", "had", "not", "but", "what", "when", "where", "which", "who",
        "will", "into", "about", "than", "then", "them", "they", "their", "your", "our"
    )

    /**
     * Lightweight deterministic Porter-style English stemmer for inverted index term normalization.
     */
    fun porterStem(rawWord: String): String {
        var w = rawWord.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
        if (w.length <= 3) return w
        w = when {
            w.endsWith("ational") -> w.dropLast(5) + "e"
            w.endsWith("tional") -> w.dropLast(2)
            w.endsWith("ization") -> w.dropLast(5) + "e"
            w.endsWith("fulness") -> w.dropLast(4)
            w.endsWith("ousness") -> w.dropLast(4)
            w.endsWith("iveness") -> w.dropLast(4)
            w.endsWith("biliti") -> w.dropLast(5) + "le"
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
            w.endsWith("sses") || w.endsWith("ches") || w.endsWith("shes") || w.endsWith("xes") || w.endsWith("zes") -> w.dropLast(2)
            w.endsWith("ing") && w.length > 5 -> w.dropLast(3)
            w.endsWith("ed") && w.length > 4 -> w.dropLast(2)
            w.endsWith("ly") && w.length > 4 -> w.dropLast(2)
            w.endsWith("ment") && w.length > 6 -> w.dropLast(4)
            w.endsWith("ness") && w.length > 6 -> w.dropLast(4)
            w.endsWith("s") && !w.endsWith("ss") && w.length > 3 -> w.dropLast(1)
            else -> w
        }
        return w
    }

    fun normalizeAndStemTerms(text: String): List<String> =
        text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopwords }
            .map { porterStem(it) }

    fun levenshteinDistance(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    /**
     * Generates a fuzzy Levenshtein "Did you mean...?" suggestion against indexed vocabulary.
     */
    fun suggestDidYouMean(query: String, vocabulary: Set<String>): String? {
        val rawTokens = query.trim().lowercase(Locale.US).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (rawTokens.isEmpty() || vocabulary.isEmpty()) return null
        var changed = false
        val corrected = rawTokens.map { tok ->
            if (tok.length < 4 || tok in vocabulary || tok.contains(":")) {
                tok
            } else {
                val best = vocabulary
                    .filter { kotlin.math.abs(it.length - tok.length) <= 2 }
                    .minByOrNull { levenshteinDistance(tok, it) }
                val dist = if (best != null) levenshteinDistance(tok, best) else Int.MAX_VALUE
                if (best != null && dist in 1..2 && best != tok) {
                    changed = true
                    best
                } else tok
            }
        }
        return if (changed) corrected.joinToString(" ") else null
    }
}

// ==================== 3. OPENSTREETMAP NOMINATIM LOCAL MAPS CONNECTOR ====================

data class OsmPlaceResult(
    val displayName: String,
    val latitude: Double,
    val longitude: Double,
    val placeType: String,
    val osmMapUrl: String
)

object PivaOsmMapsConnector {

    /**
     * Queries OpenStreetMap Nominatim free public geocoding API (routed through Tor SOCKS5 if enabled).
     */
    suspend fun searchPlaces(query: String, limit: Int = 5): List<OsmPlaceResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=${limit.coerceIn(1, 8)}&q=$encoded"
        runCatching {
            val client = PivaTorSocks5ProxyManager.buildTorAwareClient(
                connectTimeoutSec = 7,
                readTimeoutSec = 8,
                userAgent = "PivaSearchAndroid/3.0 (+https://piva.search; Open-Source Privacy Search)"
            )
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string() ?: return@use emptyList()
                parseNominatimJson(body)
            }
        }.getOrDefault(emptyList())
    }

    fun parseNominatimJson(rawJson: String): List<OsmPlaceResult> {
        return runCatching {
            val arr = JSONArray(rawJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("display_name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val lat = obj.optString("lat").toDoubleOrNull() ?: return@mapNotNull null
                val lon = obj.optString("lon").toDoubleOrNull() ?: return@mapNotNull null
                val type = obj.optString("type", "place").replace('_', ' ')
                OsmPlaceResult(
                    displayName = name,
                    latitude = lat,
                    longitude = lon,
                    placeType = type,
                    osmMapUrl = "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=14/$lat/$lon"
                )
            }
        }.getOrDefault(emptyList())
    }
}
