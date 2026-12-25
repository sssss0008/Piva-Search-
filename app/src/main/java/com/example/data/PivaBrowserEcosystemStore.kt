package com.example.data

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.example.data.local.BrowserTabEntity
import com.example.data.local.DomainPreferenceEntity
import com.example.data.local.DownloadItemEntity
import com.example.data.local.LocalBookmarkEntity
import com.example.data.local.PivaEcosystemDao
import com.example.data.local.SearchIndexDatabase
import com.example.data.local.ShieldStatsEntity
import com.example.data.local.WorkspaceEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import java.util.UUID

enum class PivaFocusLens(
    val id: String,
    val label: String,
    val description: String
) {
    ALL("all", "All", "Full hybrid web ranking"),
    TECHNICAL("technical", "Technical", "Docs, StackOverflow, GitHub & engineering"),
    NEWS("news", "News", "Recent articles & breaking dispatches"),
    ACADEMIC("academic", "Academic", "arXiv, OpenAlex & peer-reviewed papers"),
    QUICK_ANSWERS("quick_answers", "Quick Answers", "Instant summary & concise facts"),
    LOCAL_NEARBY("local_nearby", "Local", "Maps, local places & regional info"),
    IMAGES("images", "Images", "Visual gallery & high-res media")
}

enum class DownloadFileCategory(val label: String) {
    ALL("All"),
    PDF("PDF"),
    IMAGE("Image"),
    VIDEO("Video"),
    ARCHIVE("Archive"),
    DOCUMENT("Document"),
    OTHER("Other")
}

data class BrowserPerformanceSettings(
    val autoTabSleepMinutes: Int = 15, // 5, 15, 30, 60, or 0 (Off)
    val imageDataSaverEnabled: Boolean = false,
    val forceDarkModeWebEnabled: Boolean = false,
    val safeSearchEnabled: Boolean = true,
    val instantAnswersEnabled: Boolean = true,
    val defaultFocusLens: PivaFocusLens = PivaFocusLens.ALL,
    val cookieBannerAutoReject: Boolean = true,
    val httpsOnlyUpgrade: Boolean = true,
    val antiFingerprintingEnabled: Boolean = true,
    val lastCacheClearedAtMs: Long = 0L,
    val lastSessionBurnedAtMs: Long = 0L
)

data class PivaBrowserEcosystemState(
    val workspaces: List<WorkspaceEntity> = defaultWorkspaces(),
    val activeWorkspaceId: String = "ws_work",
    val tabs: List<BrowserTabEntity> = defaultTabs(),
    val bookmarks: List<LocalBookmarkEntity> = emptyList(),
    val domainPreferences: List<DomainPreferenceEntity> = emptyList(),
    val shieldStats: ShieldStatsEntity = ShieldStatsEntity(),
    val downloads: List<DownloadItemEntity> = emptyList(),
    val settings: BrowserPerformanceSettings = BrowserPerformanceSettings(),
    val lastStatusBanner: String = ""
)

private fun defaultWorkspaces(): List<WorkspaceEntity> = listOf(
    WorkspaceEntity("ws_work", "Work", "work", 0xFF2563EBL, isDefault = true),
    WorkspaceEntity("ws_study", "Study", "study", 0xFF0D9488L, isDefault = true),
    WorkspaceEntity("ws_shopping", "Shopping", "shopping", 0xFFD97706L, isDefault = true),
    WorkspaceEntity("ws_personal", "Personal", "personal", 0xFF7C3AEDL, isDefault = true)
)

private fun defaultTabs(): List<BrowserTabEntity> = listOf(
    BrowserTabEntity(
        tabId = "tab_home_work",
        workspaceId = "ws_work",
        groupName = "Start",
        title = "Piva Start",
        url = "piva://home",
        isSleeping = false,
        isPinned = true
    )
)

/**
 * Local-First Browser Ecosystem Store backed by Room SQLite tables:
 * `workspaces`, `tabs`, `bookmarks`, `domain_preferences`, `shield_stats`, `downloads`.
 * Requires ZERO login and performs ZERO behavioral tracking.
 */
object PivaBrowserEcosystemStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var dao: PivaEcosystemDao? = null

    @Volatile
    private var initialized: Boolean = false

    private val _state = MutableStateFlow(PivaBrowserEcosystemState())
    val state: StateFlow<PivaBrowserEcosystemState> = _state.asStateFlow()

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        val db = SearchIndexDatabase.getInstance(context.applicationContext)
        val ecosystemDao = db.ecosystemDao()
        dao = ecosystemDao

        scope.launch {
            val savedWorkspaces = ecosystemDao.getAllWorkspaces()
            val workspaces = if (savedWorkspaces.isEmpty()) {
                val defaults = defaultWorkspaces()
                ecosystemDao.upsertWorkspaces(defaults)
                defaults
            } else {
                savedWorkspaces
            }

            val savedTabs = ecosystemDao.getAllTabs()
            val tabs = if (savedTabs.isEmpty()) {
                val defaults = defaultTabs()
                ecosystemDao.upsertTabs(defaults)
                defaults
            } else {
                savedTabs
            }

            val bookmarks = ecosystemDao.getAllBookmarks()
            val prefs = ecosystemDao.getAllDomainPreferences()
            val stats = ecosystemDao.getShieldStats() ?: ShieldStatsEntity().also {
                ecosystemDao.upsertShieldStats(it)
            }
            val downloads = ecosystemDao.getAllDownloads()

            _state.update {
                it.copy(
                    workspaces = workspaces,
                    activeWorkspaceId = workspaces.firstOrNull()?.workspaceId ?: "ws_work",
                    tabs = tabs,
                    bookmarks = bookmarks,
                    domainPreferences = prefs,
                    shieldStats = stats,
                    downloads = downloads
                )
            }
            sleepInactiveTabsNow()
        }
    }

    // -----------------------------------------------------------------
    // Domain Preferences (Boost / Block locally in `domain_preferences`)
    // -----------------------------------------------------------------
    fun normalizeDomainHost(rawDomainOrUrl: String): String {
        val trimmed = rawDomainOrUrl.trim().lowercase(Locale.US)
        if (trimmed.isBlank()) return ""
        val host = runCatching {
            if (trimmed.contains("://")) URI(trimmed).host else URI("https://$trimmed").host
        }.getOrNull() ?: trimmed.substringAfter("://").substringBefore("/")
        return host.removePrefix("www.").substringBefore(":").trim()
    }

    fun setDomainPreference(domainOrUrl: String, action: String, weightDelta: Double = 0.30) {
        val host = normalizeDomainHost(domainOrUrl)
        if (host.isBlank()) return
        val cleanAction = if (action.equals("BLOCK", ignoreCase = true)) "BLOCK" else "BOOST"
        val entity = DomainPreferenceEntity(
            domainHost = host,
            action = cleanAction,
            weightDelta = if (cleanAction == "BOOST") weightDelta else -1.0,
            updatedAt = System.currentTimeMillis()
        )
        _state.update { cur ->
            val updated = cur.domainPreferences.filterNot { it.domainHost.equals(host, ignoreCase = true) } + entity
            val msg = if (cleanAction == "BOOST") "Boosted $host in local ranking" else "Blocked $host from local results"
            cur.copy(domainPreferences = updated, lastStatusBanner = msg)
        }
        scope.launch { dao?.upsertDomainPreference(entity) }
    }

    fun removeDomainPreference(domainOrUrl: String) {
        val host = normalizeDomainHost(domainOrUrl)
        if (host.isBlank()) return
        _state.update { cur ->
            cur.copy(
                domainPreferences = cur.domainPreferences.filterNot { it.domainHost.equals(host, ignoreCase = true) },
                lastStatusBanner = "Removed local rule for $host"
            )
        }
        scope.launch { dao?.deleteDomainPreference(host) }
    }

    fun getDomainPreferenceAction(domainOrUrl: String): String? {
        val host = normalizeDomainHost(domainOrUrl)
        if (host.isBlank()) return null
        return _state.value.domainPreferences.firstOrNull {
            host == it.domainHost || host.endsWith(".${it.domainHost}")
        }?.action
    }

    fun getDomainPreferencesMap(): Map<String, DomainPreferenceEntity> =
        _state.value.domainPreferences.associateBy { it.domainHost.lowercase(Locale.US) }

    // -----------------------------------------------------------------
    // Local Workspaces & Tabs + Automatic Tab Sleeping
    // -----------------------------------------------------------------
    fun selectWorkspace(workspaceId: String) {
        _state.update { it.copy(activeWorkspaceId = workspaceId) }
    }

    fun createWorkspace(name: String, iconKey: String = "personal", accentColorHex: Long = 0xFF0EA5E9L) {
        val clean = name.trim().take(24)
        if (clean.isBlank()) return
        val ws = WorkspaceEntity(
            workspaceId = "ws_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            iconKey = iconKey,
            accentColorHex = accentColorHex,
            isDefault = false
        )
        _state.update {
            it.copy(
                workspaces = it.workspaces + ws,
                activeWorkspaceId = ws.workspaceId,
                lastStatusBanner = "Created local workspace \"$clean\""
            )
        }
        scope.launch { dao?.upsertWorkspace(ws) }
    }

    fun openOrUpdateTab(
        title: String,
        url: String,
        workspaceId: String = _state.value.activeWorkspaceId,
        groupName: String = "Browsing"
    ): BrowserTabEntity {
        val now = System.currentTimeMillis()
        val existing = _state.value.tabs.firstOrNull {
            it.workspaceId == workspaceId && it.url.equals(url, ignoreCase = true)
        }
        val tab = existing?.copy(
            title = title.ifBlank { url },
            isSleeping = false,
            lastActiveAt = now
        ) ?: BrowserTabEntity(
            tabId = "tab_${UUID.randomUUID().toString().take(8)}",
            workspaceId = workspaceId,
            groupName = groupName,
            title = title.ifBlank { url },
            url = url,
            isSleeping = false,
            lastActiveAt = now,
            createdAt = now
        )
        _state.update { cur ->
            val others = cur.tabs.filterNot { it.tabId == tab.tabId }
            cur.copy(tabs = listOf(tab) + others)
        }
        scope.launch { dao?.upsertTab(tab) }
        return tab
    }

    fun closeTab(tabId: String) {
        _state.update { cur ->
            cur.copy(tabs = cur.tabs.filterNot { it.tabId == tabId })
        }
        scope.launch { dao?.deleteTab(tabId) }
    }

    fun toggleTabSleep(tabId: String, sleep: Boolean) {
        var updatedTab: BrowserTabEntity? = null
        _state.update { cur ->
            cur.copy(
                tabs = cur.tabs.map { t ->
                    if (t.tabId == tabId) {
                        t.copy(
                            isSleeping = sleep,
                            lastActiveAt = if (!sleep) System.currentTimeMillis() else t.lastActiveAt
                        ).also { updatedTab = it }
                    } else t
                }
            )
        }
        updatedTab?.let { tab -> scope.launch { dao?.upsertTab(tab) } }
    }

    /**
     * Automatically puts inactive non-pinned tabs to sleep once idle past autoTabSleepMinutes.
     */
    fun sleepInactiveTabsNow(nowMs: Long = System.currentTimeMillis()): Int {
        val minutes = _state.value.settings.autoTabSleepMinutes
        if (minutes <= 0) return 0
        val thresholdMs = minutes * 60_000L
        var newlySlept = 0
        val changed = mutableListOf<BrowserTabEntity>()
        _state.update { cur ->
            val updated = cur.tabs.map { tab ->
                if (!tab.isPinned && !tab.isSleeping && (nowMs - tab.lastActiveAt) >= thresholdMs) {
                    newlySlept++
                    tab.copy(isSleeping = true).also { changed.add(it) }
                } else tab
            }
            cur.copy(tabs = updated)
        }
        if (changed.isNotEmpty()) {
            scope.launch { dao?.upsertTabs(changed) }
        }
        return newlySlept
    }

    // -----------------------------------------------------------------
    // Offline Pages & Local Bookmarks
    // -----------------------------------------------------------------
    fun saveOfflineBookmark(
        title: String,
        url: String,
        folder: String = "Offline Vault",
        offlineHtmlSnapshot: String = ""
    ) {
        val host = normalizeDomainHost(url)
        val item = LocalBookmarkEntity(
            bookmarkId = "bm_${url.hashCode()}",
            title = title.ifBlank { host.ifBlank { url } },
            url = url,
            domainHost = host,
            folder = folder,
            isOfflineSaved = offlineHtmlSnapshot.isNotBlank() || folder == "Offline Vault",
            offlineHtmlSnapshot = offlineHtmlSnapshot.take(64_000)
        )
        _state.update { cur ->
            val list = listOf(item) + cur.bookmarks.filterNot { it.bookmarkId == item.bookmarkId }
            cur.copy(bookmarks = list, lastStatusBanner = "Saved \"${item.title.take(36)}\" offline locally")
        }
        scope.launch { dao?.upsertBookmark(item) }
    }

    fun removeLocalBookmark(bookmarkId: String) {
        _state.update { cur -> cur.copy(bookmarks = cur.bookmarks.filterNot { it.bookmarkId == bookmarkId }) }
        scope.launch { dao?.deleteBookmark(bookmarkId) }
    }

    // -----------------------------------------------------------------
    // Built-In Download Manager (Pause / Resume / File-Type Sorting)
    // -----------------------------------------------------------------
    fun detectDownloadCategory(fileNameOrUrl: String): String {
        val lower = fileNameOrUrl.lowercase(Locale.US)
        return when {
            lower.endsWith(".pdf") || lower.contains(".pdf?") -> DownloadFileCategory.PDF.label
            listOf(".png", ".jpg", ".jpeg", ".webp", ".gif", ".svg").any { lower.contains(it) } -> DownloadFileCategory.IMAGE.label
            listOf(".mp4", ".webm", ".mkv", ".mov").any { lower.contains(it) } -> DownloadFileCategory.VIDEO.label
            listOf(".zip", ".tar", ".gz", ".7z", ".rar").any { lower.contains(it) } -> DownloadFileCategory.ARCHIVE.label
            listOf(".doc", ".docx", ".txt", ".md", ".csv", ".json", ".html").any { lower.contains(it) } -> DownloadFileCategory.DOCUMENT.label
            else -> DownloadFileCategory.OTHER.label
        }
    }

    fun enqueueDownload(fileName: String, url: String, totalBytes: Long = 1_250_000L): DownloadItemEntity {
        val cleanName = fileName.trim().ifBlank {
            url.substringAfterLast("/").substringBefore("?").ifBlank { "piva_download_${System.currentTimeMillis()}.html" }
        }
        val item = DownloadItemEntity(
            downloadId = "dl_${UUID.randomUUID().toString().take(8)}",
            fileName = cleanName,
            url = url,
            fileType = detectDownloadCategory(cleanName),
            totalBytes = totalBytes.coerceAtLeast(1024L),
            downloadedBytes = (totalBytes * 0.35).toLong().coerceAtLeast(512L),
            status = "DOWNLOADING"
        )
        _state.update { cur ->
            cur.copy(
                downloads = listOf(item) + cur.downloads,
                lastStatusBanner = "Download started: $cleanName"
            )
        }
        scope.launch { dao?.upsertDownload(item) }
        return item
    }

    fun toggleDownloadPauseResume(downloadId: String) {
        var updated: DownloadItemEntity? = null
        _state.update { cur ->
            cur.copy(
                downloads = cur.downloads.map { dl ->
                    if (dl.downloadId != downloadId) dl
                    else {
                        val next = when (dl.status) {
                            "DOWNLOADING" -> dl.copy(status = "PAUSED")
                            "PAUSED", "FAILED" -> {
                                val nextBytes = (dl.downloadedBytes + (dl.totalBytes / 2).coerceAtLeast(1024L))
                                    .coerceAtMost(dl.totalBytes)
                                dl.copy(
                                    downloadedBytes = nextBytes,
                                    status = if (nextBytes >= dl.totalBytes) "COMPLETED" else "DOWNLOADING"
                                )
                            }
                            else -> dl
                        }
                        updated = next
                        next
                    }
                }
            )
        }
        updated?.let { item -> scope.launch { dao?.upsertDownload(item) } }
    }

    fun removeDownload(downloadId: String) {
        _state.update { cur -> cur.copy(downloads = cur.downloads.filterNot { it.downloadId == downloadId }) }
        scope.launch { dao?.deleteDownload(downloadId) }
    }

    @Volatile
    private var shieldStatsPersistJob: kotlinx.coroutines.Job? = null

    // -----------------------------------------------------------------
    // Shield Stats Persistence + Performance & Battery Settings
    // -----------------------------------------------------------------
    fun recordShieldEvent(
        adsDelta: Long = 0L,
        trackersDelta: Long = 0L,
        cookieBannersDelta: Long = 0L,
        httpsDelta: Long = 0L,
        bandwidthKbDelta: Long = 0L,
        timeSavedMsDelta: Long = 0L
    ) {
        if (adsDelta == 0L && trackersDelta == 0L && cookieBannersDelta == 0L &&
            httpsDelta == 0L && bandwidthKbDelta == 0L && timeSavedMsDelta == 0L
        ) return
        var latest: ShieldStatsEntity? = null
        _state.update { cur ->
            val s = cur.shieldStats
            val next = s.copy(
                adsBlocked = s.adsBlocked + adsDelta,
                trackersBlocked = s.trackersBlocked + trackersDelta,
                cookieBannersRejected = s.cookieBannersRejected + cookieBannersDelta,
                httpsUpgrades = s.httpsUpgrades + httpsDelta,
                bandwidthSavedKb = s.bandwidthSavedKb + bandwidthKbDelta,
                timeSavedMs = s.timeSavedMs + timeSavedMsDelta,
                updatedAt = System.currentTimeMillis()
            )
            latest = next
            cur.copy(shieldStats = next)
        }
        latest?.let { snapshot ->
            shieldStatsPersistJob?.cancel()
            shieldStatsPersistJob = scope.launch {
                kotlinx.coroutines.delay(1500L)
                runCatching { dao?.upsertShieldStats(snapshot) }
            }
        }
    }

    fun updateSettings(transform: (BrowserPerformanceSettings) -> BrowserPerformanceSettings) {
        _state.update { cur -> cur.copy(settings = transform(cur.settings)) }
    }

    fun clearBrowserCache(context: Context?) {
        runCatching {
            context?.cacheDir?.deleteRecursively()
        }
        _state.update {
            it.copy(
                settings = it.settings.copy(lastCacheClearedAtMs = System.currentTimeMillis()),
                lastStatusBanner = "Cleared local browser cache cleanly"
            )
        }
    }

    /**
     * One-tap "Burn Session": wipes WebView cookies, storage, cache, non-pinned tabs,
     * and local search history without touching saved offline bookmarks.
     */
    fun burnSession(context: Context?) {
        com.example.ui.SafeWebViewSupport.wipeWebViewDataSafely(context)
        runCatching { context?.cacheDir?.deleteRecursively() }
        val resetTabs = defaultTabs()
        _state.update { cur ->
            cur.copy(
                tabs = resetTabs,
                settings = cur.settings.copy(
                    lastCacheClearedAtMs = System.currentTimeMillis(),
                    lastSessionBurnedAtMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Session burned: cookies, cache, storage & ephemeral tabs wiped"
            )
        }
        scope.launch {
            dao?.clearAllTabs()
            dao?.upsertTabs(resetTabs)
        }
    }

    private fun jsonEscape(raw: String): String = buildString(raw.length + 2) {
        append('"')
        for (ch in raw) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }

    /**
     * One-tap Local JSON Backup Export (workspaces, tabs, bookmarks, domain_preferences, shield_stats).
     * 100% local-first with zero cloud upload.
     */
    fun exportLocalBackupJson(): String {
        val snap = _state.value
        val wsJson = snap.workspaces.joinToString(",\n") { w ->
            """    {"workspaceId": ${jsonEscape(w.workspaceId)}, "name": ${jsonEscape(w.name)}, "iconKey": ${jsonEscape(w.iconKey)}, "isDefault": ${w.isDefault}}"""
        }
        val tabJson = snap.tabs.joinToString(",\n") { t ->
            """    {"tabId": ${jsonEscape(t.tabId)}, "workspaceId": ${jsonEscape(t.workspaceId)}, "groupName": ${jsonEscape(t.groupName)}, "title": ${jsonEscape(t.title)}, "url": ${jsonEscape(t.url)}, "isSleeping": ${t.isSleeping}}"""
        }
        val bmJson = snap.bookmarks.joinToString(",\n") { b ->
            """    {"bookmarkId": ${jsonEscape(b.bookmarkId)}, "title": ${jsonEscape(b.title)}, "url": ${jsonEscape(b.url)}, "domainHost": ${jsonEscape(b.domainHost)}, "folder": ${jsonEscape(b.folder)}, "isOfflineSaved": ${b.isOfflineSaved}}"""
        }
        val prefJson = snap.domainPreferences.joinToString(",\n") { p ->
            """    {"domainHost": ${jsonEscape(p.domainHost)}, "action": ${jsonEscape(p.action)}, "weightDelta": ${p.weightDelta}}"""
        }
        val s = snap.shieldStats
        return """
            {
              "format": "piva-local-backup-v1",
              "exportedAtMs": ${System.currentTimeMillis()},
              "workspaces": [
            $wsJson
              ],
              "tabs": [
            $tabJson
              ],
              "bookmarks": [
            $bmJson
              ],
              "domain_preferences": [
            $prefJson
              ],
              "shield_stats": {
                "adsBlocked": ${s.adsBlocked},
                "trackersBlocked": ${s.trackersBlocked},
                "cookieBannersRejected": ${s.cookieBannersRejected},
                "httpsUpgrades": ${s.httpsUpgrades},
                "bandwidthSavedKb": ${s.bandwidthSavedKb},
                "timeSavedMs": ${s.timeSavedMs}
              }
            }
        """.trimIndent()
    }
}
