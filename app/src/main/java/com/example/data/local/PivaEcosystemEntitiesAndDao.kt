package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// =====================================================================
// CRAWLER LOCAL SQLITE TABLES: crawl_queue, domains, pages, link_graph
// =====================================================================

@Entity(
    tableName = "crawl_queue",
    indices = [Index(value = ["status", "nextCrawlAt"]), Index(value = ["domainHost"])]
)
data class CrawlQueueEntity(
    @PrimaryKey val url: String,
    val priorityScore: Double = 50.0,
    val domainHost: String,
    val lastCrawledAt: Long = 0L,
    val nextCrawlAt: Long = System.currentTimeMillis(),
    val status: String = "pending", // pending, crawling, done, failed
    val retryCount: Int = 0,
    val recrawlIntervalHours: Int = 168, // 3h news/markets, 168h weekly, 720h evergreen monthly
    val lastError: String = ""
)

@Entity(tableName = "domains")
data class DomainEntity(
    @PrimaryKey val domainHost: String,
    val robotsTxtRaw: String = "",
    val crawlDelayMs: Long = 1000L,
    val sitemapsJson: String = "[]",
    val trustScore: Double = 0.75,
    val inboundDomainLinks: Int = 0,
    val lastRobotsCheckedAt: Long = 0L,
    val pagesCrawledCount: Int = 0
)

@Entity(
    tableName = "pages",
    indices = [Index(value = ["domainHost"]), Index(value = ["contentHashSha256"])]
)
data class CrawledPageEntity(
    @PrimaryKey val url: String,
    val canonicalUrl: String,
    val domainHost: String,
    val title: String,
    val metaDescription: String = "",
    val bodyText: String = "",
    val headingsH1H3: String = "",
    val publishedAt: Long = 0L,
    val modifiedAt: Long = 0L,
    val language: String = "en",
    val schemaEntitiesJson: String = "[]",
    val contentHashSha256: String = "",
    val simHash64: Long = 0L,
    val inboundLinkCount: Int = 0,
    val adSpamDensity: Double = 0.0,
    val loadTimeMs: Long = 250L,
    val crawledAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "link_graph",
    indices = [Index(value = ["targetUrl"]), Index(value = ["targetDomain"])]
)
data class LinkGraphEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceUrl: String,
    val targetUrl: String,
    val targetDomain: String,
    val anchorText: String = "",
    val discoveredAt: Long = System.currentTimeMillis()
)

// =====================================================================
// BROWSER LOCAL-FIRST STORAGE TABLES:
// workspaces, tabs, bookmarks, domain_preferences, shield_stats, downloads
// =====================================================================

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val workspaceId: String,
    val name: String,
    val iconKey: String = "work", // work, study, shopping, personal
    val accentColorHex: Long = 0xFF3B82F6L,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tabs",
    indices = [Index(value = ["workspaceId"])]
)
data class BrowserTabEntity(
    @PrimaryKey val tabId: String,
    val workspaceId: String,
    val groupName: String = "General",
    val title: String,
    val url: String,
    val isSleeping: Boolean = false,
    val isPinned: Boolean = false,
    val lastActiveAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class LocalBookmarkEntity(
    @PrimaryKey val bookmarkId: String,
    val title: String,
    val url: String,
    val domainHost: String,
    val folder: String = "General",
    val isOfflineSaved: Boolean = false,
    val offlineHtmlSnapshot: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "domain_preferences")
data class DomainPreferenceEntity(
    @PrimaryKey val domainHost: String,
    val action: String, // "BOOST" or "BLOCK"
    val weightDelta: Double = 0.30,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shield_stats")
data class ShieldStatsEntity(
    @PrimaryKey val statKey: String = "global_local_shield",
    val adsBlocked: Long = 0L,
    val trackersBlocked: Long = 0L,
    val cookieBannersRejected: Long = 0L,
    val httpsUpgrades: Long = 0L,
    val bandwidthSavedKb: Long = 0L,
    val timeSavedMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadItemEntity(
    @PrimaryKey val downloadId: String,
    val fileName: String,
    val url: String,
    val fileType: String = "Document", // PDF, Image, Video, Archive, Document, Other
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val status: String = "DOWNLOADING", // DOWNLOADING, PAUSED, COMPLETED, FAILED
    val localPath: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface PivaEcosystemDao {
    // --- Crawler: crawl_queue ---
    @Query("SELECT * FROM crawl_queue ORDER BY priorityScore DESC, nextCrawlAt ASC LIMIT :limit")
    fun observeCrawlQueue(limit: Int = 100): Flow<List<CrawlQueueEntity>>

    @Query("SELECT * FROM crawl_queue WHERE status = 'pending' AND nextCrawlAt <= :nowMs ORDER BY priorityScore DESC, nextCrawlAt ASC LIMIT :limit")
    suspend fun getDueCrawlQueue(nowMs: Long, limit: Int = 12): List<CrawlQueueEntity>

    @Query("SELECT * FROM crawl_queue")
    suspend fun getAllCrawlQueue(): List<CrawlQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrawlQueue(items: List<CrawlQueueEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrawlQueueItem(item: CrawlQueueEntity)

    // --- Crawler: domains ---
    @Query("SELECT * FROM domains ORDER BY pagesCrawledCount DESC")
    fun observeDomains(): Flow<List<DomainEntity>>

    @Query("SELECT * FROM domains WHERE domainHost = :host LIMIT 1")
    suspend fun getDomain(host: String): DomainEntity?

    @Query("SELECT * FROM domains")
    suspend fun getAllDomains(): List<DomainEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDomain(domain: DomainEntity)

    @Query("UPDATE domains SET inboundDomainLinks = inboundDomainLinks + 1 WHERE domainHost = :host")
    suspend fun incrementDomainInboundLinks(host: String)

    // --- Crawler: pages ---
    @Query("SELECT * FROM pages ORDER BY crawledAt DESC LIMIT :limit")
    fun observeCrawledPages(limit: Int = 150): Flow<List<CrawledPageEntity>>

    @Query("SELECT * FROM pages")
    suspend fun getAllCrawledPages(): List<CrawledPageEntity>

    @Query("SELECT COUNT(*) FROM pages WHERE contentHashSha256 = :sha256")
    suspend fun countByContentHash(sha256: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPage(page: CrawledPageEntity)

    @Query("UPDATE pages SET inboundLinkCount = inboundLinkCount + 1 WHERE canonicalUrl = :targetUrl OR url = :targetUrl")
    suspend fun incrementPageInboundLinks(targetUrl: String)

    // --- Crawler: link_graph ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinkEdges(edges: List<LinkGraphEntity>)

    @Query("SELECT COUNT(*) FROM link_graph WHERE targetUrl = :targetUrl")
    suspend fun countInboundLinksForUrl(targetUrl: String): Int

    // --- Browser: workspaces ---
    @Query("SELECT * FROM workspaces ORDER BY isDefault DESC, createdAt ASC")
    fun observeWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces")
    suspend fun getAllWorkspaces(): List<WorkspaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaces(workspaces: List<WorkspaceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspace(workspace: WorkspaceEntity)

    @Query("DELETE FROM workspaces WHERE workspaceId = :workspaceId AND isDefault = 0")
    suspend fun deleteWorkspace(workspaceId: String)

    // --- Browser: tabs ---
    @Query("SELECT * FROM tabs ORDER BY isPinned DESC, lastActiveAt DESC")
    fun observeTabs(): Flow<List<BrowserTabEntity>>

    @Query("SELECT * FROM tabs")
    suspend fun getAllTabs(): List<BrowserTabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: BrowserTabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTabs(tabs: List<BrowserTabEntity>)

    @Query("DELETE FROM tabs WHERE tabId = :tabId")
    suspend fun deleteTab(tabId: String)

    @Query("DELETE FROM tabs")
    suspend fun clearAllTabs()

    // --- Browser: bookmarks ---
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<LocalBookmarkEntity>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllBookmarks(): List<LocalBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: LocalBookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE bookmarkId = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: String)

    // --- Browser: domain_preferences ---
    @Query("SELECT * FROM domain_preferences ORDER BY updatedAt DESC")
    fun observeDomainPreferences(): Flow<List<DomainPreferenceEntity>>

    @Query("SELECT * FROM domain_preferences")
    suspend fun getAllDomainPreferences(): List<DomainPreferenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDomainPreference(pref: DomainPreferenceEntity)

    @Query("DELETE FROM domain_preferences WHERE domainHost = :domainHost")
    suspend fun deleteDomainPreference(domainHost: String)

    // --- Browser: shield_stats ---
    @Query("SELECT * FROM shield_stats WHERE statKey = 'global_local_shield' LIMIT 1")
    fun observeShieldStats(): Flow<ShieldStatsEntity?>

    @Query("SELECT * FROM shield_stats WHERE statKey = 'global_local_shield' LIMIT 1")
    suspend fun getShieldStats(): ShieldStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShieldStats(stats: ShieldStatsEntity)

    // --- Browser: downloads ---
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads")
    suspend fun getAllDownloads(): List<DownloadItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadItemEntity)

    @Query("DELETE FROM downloads WHERE downloadId = :downloadId")
    suspend fun deleteDownload(downloadId: String)
}
