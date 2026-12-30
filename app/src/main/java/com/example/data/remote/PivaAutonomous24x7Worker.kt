package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.SearchRepository
import com.example.data.local.SearchIndexDatabase
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

/**
 * Google Play-Policy-compliant 24/7 Autonomous Crawler & Self-Training Background Worker.
 * Runs via AndroidX WorkManager (`PeriodicWorkRequest`, every 15 minutes when network is available):
 * 1. Rotates across Global Sectors (Coding, Health, Science, Finance, Free LMS, Gov & News).
 * 2. Executes the 6-thread Priority URL Frontier Crawler with RFC-9309 `robots.txt` validation.
 * 3. Persists newly crawled internet pages into local Room BM25 AND Cloud Firestore (if signed in).
 * 4. Runs a Self-Training Learning-to-Rank (LTR) optimization epoch to continuously improve rankings.
 */
class PivaAutonomous24x7Worker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (com.example.ui.SafeWebViewSupport.isLiveBrowserActive()) {
            return Result.success()
        }
        return try {
            PivaSelfTrainingRanker.initialize(applicationContext)
            com.example.data.PivaCrawlerWatchlistStore.initialize(applicationContext)
            val scheduleCfg = com.example.data.PivaCrawlerWatchlistStore.config.value

            val sectors = GlobalKnowledgeSector.entries.filter { it != GlobalKnowledgeSector.ALL_SECTORS }
            val epoch = PivaSelfTrainingRanker.state.value.trainingEpochsCompleted
            val watchlist = scheduleCfg.watchlistTopics
            val targetTopic = if (watchlist.isNotEmpty()) {
                watchlist[epoch % watchlist.size]
            } else {
                val sec = sectors[epoch % sectors.size]
                sec.defaultTopics[epoch % sec.defaultTopics.size]
            }
            val targetSector = PivaMultiThreadedFrontierCrawler.detectSectorForQuery(targetTopic.lowercase())
            val signedInUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()

            val batch = PivaMultiThreadedFrontierCrawler.runMultiThreadedCrawlBatch(
                sector = targetSector,
                topicOrSeedUrl = targetTopic,
                maxPagesToCrawl = 10,
                userId = signedInUid
            )

            // 0B. Also crawl a rotating High-Domain-Authority Global Seed every cycle (Wikipedia, World Bank, UN, WHO, NASA, NIH, Nature, Official .gov portals)
            val highDaSeedUrl = HIGH_AUTHORITY_GLOBAL_SEEDS[epoch % HIGH_AUTHORITY_GLOBAL_SEEDS.size]
            val authorityBatch = runCatching {
                PivaMultiThreadedFrontierCrawler.runMultiThreadedCrawlBatch(
                    sector = GlobalKnowledgeSector.ALL_SECTORS,
                    topicOrSeedUrl = highDaSeedUrl,
                    maxPagesToCrawl = 6,
                    userId = signedInUid
                )
            }.getOrNull()

            val combinedIndexedDocs = (batch.indexedDocuments + authorityBatch?.indexedDocuments.orEmpty())
                .distinctBy { it.canonicalUrl.lowercase().trimEnd('/') }

            // 0C. Rotate across ALL 111,100+ Global Categories + Missing Global Websites & Social Media Platforms 24/7
            val prefs = applicationContext.getSharedPreferences("piva_24x7_crawler_state", Context.MODE_PRIVATE)
            val rotatingCursor = prefs.getInt("global_100k_cursor", epoch)
            prefs.edit().putInt("global_100k_cursor", rotatingCursor + 1).apply()

            val taxonomySeeds = com.example.data.PivaGlobalTaxonomyEngine.getRotatingCrawlerSeedsForCycle(
                cycleIndex = rotatingCursor,
                batchSize = 6
            )
            val missingSocialAndSiteSeeds = PivaGlobalScaleIndexConnector.getRotatingMissingSitesAndSocialSeeds(
                cycleIndex = rotatingCursor,
                batchSize = 6
            )
            runCatching {
                com.example.data.PivaContinuousCrawlerEngine.initialize(applicationContext)
                (taxonomySeeds + missingSocialAndSiteSeeds).forEachIndexed { idx, (seedUrl, _) ->
                    com.example.data.PivaContinuousCrawlerEngine.submitUrlToCrawl(
                        rawUrl = seedUrl,
                        priorityScore = (95.0 - idx * 0.5).coerceAtLeast(80.0),
                        triggerImmediateCrawl = false
                    )
                }
                com.example.data.PivaContinuousCrawlerEngine.enqueueNextGlobalTopSitesBatch(
                    batchSize = 18,
                    crawlImmediately = false
                )
                com.example.data.PivaContinuousCrawlerEngine.runSingleCrawlCycle(maxBatchSize = 8)
            }

            // 1. Persist all newly crawled pages directly into local Room BM25 index
            val db = SearchIndexDatabase.getInstance(applicationContext)
            val repo = SearchRepository(db.searchIndexDao())
            for (doc in combinedIndexedDocs) {
                repo.addCustomIndexEntry(
                    url = doc.canonicalUrl,
                    title = doc.title,
                    snippet = doc.snippet,
                    keywords = doc.keywords.joinToString(", ")
                )
            }

            // 1B. Auto-cache top crawled pages for Offline Fast Reader Mode if enabled
            if (scheduleCfg.autoCacheOfflineReader && batch.indexedDocuments.isNotEmpty()) {
                runCatching {
                    val existingOffline = com.example.data.PivaCompetitorFeaturesEngine.loadOfflineReadingList(applicationContext)
                    val freshOffline = batch.indexedDocuments.take(3).map { doc ->
                        com.example.data.OfflineArticleSnapshot(
                            title = doc.title,
                            url = doc.canonicalUrl.ifBlank { doc.url },
                            domain = doc.domain,
                            summary = doc.snippet.take(260),
                            fullText = doc.snippet,
                            wordCount = doc.snippet.split(Regex("\\s+")).count { it.isNotBlank() }
                        )
                    }
                    val merged = (freshOffline + existingOffline)
                        .distinctBy { it.url.lowercase().trimEnd('/') }
                        .take(40)
                    com.example.data.PivaCompetitorFeaturesEngine.saveOfflineReadingList(applicationContext, merged)
                }
            }

            // 2. If signed in via Google Sign-In, sync newly crawled pages to Cloud Firestore
            if (signedInUid.isNotBlank() && batch.indexedDocuments.isNotEmpty()) {
                runCatching {
                    val cloudRepo = PivaCloudFirestoreRepository.create(applicationContext, signedInUid)
                    for (doc in batch.indexedDocuments.take(8)) {
                        cloudRepo.upsertSearchDocument(doc.copy(userId = signedInUid))
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Optional Cloud Firestore sync skipped in background worker: ${err.message}")
                }
            }

            // 3. Run autonomous self-training ranking epoch on newly discovered documents
            PivaSelfTrainingRanker.runAutonomousSelfTrainingEpoch(
                context = applicationContext,
                crawledDocuments = batch.indexedDocuments,
                robotsPolicies = PivaMultiThreadedFrontierCrawler.getCachedRobotsPoliciesSnapshot()
            )

            Log.d(
                TAG,
                "24/7 Autonomous Worker cycle #$rotatingCursor [${com.example.data.PivaGlobalTaxonomyEngine.totalGlobalCategoryCount()} cats] completed: ${combinedIndexedDocs.size} pages + ${taxonomySeeds.size + missingSocialAndSiteSeeds.size} global/social seeds queued."
            )
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "24/7 Autonomous Worker encountered transient error", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "Piva24x7Worker"
        private const val UNIQUE_PERIODIC_WORK_NAME = "piva_24x7_autonomous_crawler_and_trainer"

        private val HIGH_AUTHORITY_GLOBAL_SEEDS = listOf(
            "https://en.wikipedia.org/wiki/Main_Page",
            "https://www.britannica.com/",
            "https://data.worldbank.org/",
            "https://www.imf.org/en/Home",
            "https://www.un.org/en/",
            "https://www.who.int/",
            "https://www.oecd.org/",
            "https://ourworldindata.org/",
            "https://www.india.gov.in/",
            "https://www.usa.gov/",
            "https://www.gov.uk/",
            "https://european-union.europa.eu/",
            "https://www.nasa.gov/",
            "https://www.nih.gov/",
            "https://www.nature.com/",
            "https://arxiv.org/",
            "https://developer.mozilla.org/",
            "https://www.reuters.com/",
            "https://www.bbc.com/news"
        )

        fun schedule24x7AutonomousCrawling(context: Context, enabled: Boolean) {
            val workManager = WorkManager.getInstance(context.applicationContext)
            PivaMultiThreadedFrontierCrawler.setAutonomous24x7Flag(enabled)
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
                return
            }
            com.example.data.PivaCrawlerWatchlistStore.initialize(context)
            val cfg = com.example.data.PivaCrawlerWatchlistStore.config.value
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (cfg.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresCharging(cfg.chargingOnly)
                .setRequiresBatteryNotLow(true)
                .build()

            val periodicRequest = PeriodicWorkRequestBuilder<PivaAutonomous24x7Worker>(
                15L, TimeUnit.MINUTES
            )
                .setInitialDelay(3L, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        }

        fun triggerImmediateBackgroundCrawlBurst(context: Context) {
            val cfg = com.example.data.PivaCrawlerWatchlistStore.config.value
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (cfg.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresCharging(cfg.chargingOnly)
                .build()
            val oneTime = OneTimeWorkRequestBuilder<PivaAutonomous24x7Worker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueue(oneTime)
        }
    }
}
