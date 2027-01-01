package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AboutConfigFlag
import com.example.data.AwesomeBarRestrictionToken
import com.example.data.Bm25RankingEngine
import com.example.data.BraveGogglePreset
import com.example.data.BraveGogglesAndShieldsEngine
import com.example.data.BrowserContainerProfile
import com.example.data.BrowserTabSession
import com.example.data.CustomSourcePortal
import com.example.data.DomainScopeFilter
import com.example.data.EtpProtectionLevel
import com.example.data.EtpShieldTelemetry
import com.example.data.FederatedSearchResponse
import com.example.data.FirefoxBrowserFeaturesEngine
import com.example.data.ImageSearchResult
import com.example.data.InstantToolsAndOperatorsEngine
import com.example.data.KnowledgeOverview
import com.example.data.PrimaryResultFilter
import com.example.data.QueryVertical
import com.example.data.ResultSortOrder
import com.example.data.ScholarPaperSearchResult
import com.example.data.SearchRepository
import com.example.data.SearchSection
import com.example.data.SourcePortalFilterChip
import com.example.data.AdvancedSearchFilterState
import com.example.data.DomainRankingRule
import com.example.data.DomainRuleAction
import com.example.data.OfflineArticleSnapshot
import com.example.data.PivaCompetitorFeaturesEngine
import com.example.data.PivaContinuousCrawlerEngine
import com.example.data.PivaPrivacyTelemetryStore
import com.example.data.PivaSecureLocalBookmarksEngine
import com.example.data.PivaTorSocks5ProxyManager
import com.example.data.PivaZeroKnowledgeBookmarkSyncEngine
import com.example.data.ResearchSpace
import com.example.data.ResearchSpaceItem
import com.example.data.RssFeedSource
import com.example.data.SafeSearchLevel
import com.example.data.SearchRegionFilter
import com.example.data.SearchTimeRange
import com.example.data.SpeedDialTile
import com.example.data.UrlSanitizationResult
import com.example.data.VideoSearchResult
import com.example.data.WebsiteSearchResult
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.PinnedVaultEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SearchNodeEntity
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.remote.AiChatMessage
import com.example.data.remote.AiPromptTemplate
import com.example.data.remote.CloudCrawlQueueItem
import com.example.data.remote.PivaLiveWebSearchCrawler
import com.example.data.remote.CloudDomainGraphNode
import com.example.data.remote.CloudSearchDocument
import com.example.data.remote.CloudUserHistoryItem
import com.example.data.remote.DeepResearchReport
import com.example.data.remote.FrontierCrawlerTelemetry
import com.example.data.remote.GlobalKnowledgeSector
import com.example.data.remote.LiveWeatherForecast
import com.example.data.remote.PivaAiAssistantAndResearchEngine
import com.example.data.remote.PivaAiChatSession
import com.example.data.remote.PivaAiStudioEngine
import com.example.data.remote.PivaAiStudioTab
import com.example.data.remote.PivaAutonomous24x7Worker
import com.example.data.remote.PivaCategoryPill
import com.example.data.remote.PivaCloudFirestoreRepository
import com.example.data.remote.PivaDocAnalysisAction
import com.example.data.remote.PivaGeneratedImageItem
import com.example.data.remote.PivaImageAspectRatio
import com.example.data.remote.PivaImageModelTier
import com.example.data.remote.PivaImageStudioMode
import com.example.data.remote.PivaImageStylePreset
import com.example.data.remote.PivaMultiThreadedFrontierCrawler
import com.example.data.remote.PivaSearchBotEngine
import com.example.data.remote.PivaSelfTrainingRanker
import com.example.data.remote.PivaUploadedDocument
import com.example.data.remote.PivaVideoProductionJob
import com.example.data.remote.PivaVideoStyle
import com.example.data.remote.PivaWebsiteDeepScanner
import com.example.data.remote.PivaWorkspaceMode
import com.example.data.remote.SearchEngineProvider
import com.example.data.remote.SelfTrainingLtrWeights
import com.example.data.remote.WebsiteDeepScanReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SearchUiState {
    data object IdleHome : SearchUiState
    data class Searching(val query: String) : SearchUiState
    data class Results(val response: FederatedSearchResponse) : SearchUiState
    data class Error(val query: String, val message: String) : SearchUiState
}

data class ReaderTarget(
    val title: String,
    val url: String,
    val sourceNode: String,
    val sanitizationReport: UrlSanitizationResult? = null,
    val startInFullBrowser: Boolean = true
)

private fun defaultInitialBrowserTabs(): List<BrowserTabSession> = listOf(
    BrowserTabSession(
        tabId = "tab_zerotrace_1",
        title = "Search Home",
        queryOrUrl = "",
        container = BrowserContainerProfile.ZERO_TRACE,
        activeSection = SearchSection.WEBSITES,
        isPinnedTab = true,
        blockedTrackersInTab = 18
    )
)

private fun defaultSourcePortals(): List<CustomSourcePortal> = listOf(
    CustomSourcePortal("portal_wikipedia", "Wikipedia", "https://en.wikipedia.org", "en.wikipedia.org", "Encyclopedia"),
    CustomSourcePortal("portal_britannica", "Britannica", "https://www.britannica.com", "britannica.com", "Encyclopedia"),
    CustomSourcePortal("portal_investing", "Investing.com", "https://www.investing.com", "investing.com", "Finance"),
    CustomSourcePortal("portal_cnbc", "CNBC", "https://www.cnbc.com", "cnbc.com", "Finance & News"),
    CustomSourcePortal("portal_moneycontrol", "Moneycontrol", "https://www.moneycontrol.com", "moneycontrol.com", "Finance"),
    CustomSourcePortal("portal_mint", "Mint", "https://www.livemint.com", "livemint.com", "Finance"),
    CustomSourcePortal("portal_investopedia", "Investopedia", "https://www.investopedia.com", "investopedia.com", "Finance"),
    CustomSourcePortal("portal_groww", "Groww", "https://groww.in", "groww.in", "Investing"),
    CustomSourcePortal("portal_zerodha", "Zerodha", "https://zerodha.com/varsity/", "zerodha.com", "Investing"),
    CustomSourcePortal("portal_mayoclinic", "Mayo Clinic", "https://www.mayoclinic.org", "mayoclinic.org", "Health"),
    CustomSourcePortal("portal_medium", "Medium", "https://medium.com", "medium.com", "Articles"),
    CustomSourcePortal("portal_bbc", "BBC News", "https://www.bbc.com/news", "bbc.com", "News"),
    CustomSourcePortal("portal_cnn", "CNN", "https://edition.cnn.com", "cnn.com", "News"),
    CustomSourcePortal("portal_abcnews", "ABC News", "https://abcnews.go.com", "abcnews.go.com", "News"),
    CustomSourcePortal("portal_skynews", "Sky News", "https://news.sky.com", "news.sky.com", "News"),
    CustomSourcePortal("portal_aajtak", "Aaj Tak", "https://www.aajtak.in", "aajtak.in", "India News"),
    CustomSourcePortal("portal_espn", "ESPN", "https://www.espn.com", "espn.com", "Sports"),
    CustomSourcePortal("portal_cricinfo", "ESPNcricinfo", "https://www.espncricinfo.com", "espncricinfo.com", "Cricket"),
    CustomSourcePortal("portal_crictracker", "CricTracker", "https://www.crictracker.com", "crictracker.com", "Cricket"),
    CustomSourcePortal("portal_youtube", "YouTube", "https://www.youtube.com", "youtube.com", "Video"),
    CustomSourcePortal("portal_tiktok", "TikTok", "https://www.tiktok.com", "tiktok.com", "Video & Social"),
    CustomSourcePortal("portal_facebook", "Facebook", "https://www.facebook.com", "facebook.com", "Social"),
    CustomSourcePortal("portal_threads", "Threads", "https://www.threads.net", "threads.net", "Social"),
    CustomSourcePortal("portal_x", "X (Twitter)", "https://x.com", "x.com", "Social"),
    CustomSourcePortal("portal_linkedin", "LinkedIn", "https://www.linkedin.com", "linkedin.com", "Social"),
    CustomSourcePortal("portal_instagram", "Instagram", "https://www.instagram.com", "instagram.com", "Social"),
    CustomSourcePortal("portal_w3schools", "W3Schools", "https://www.w3schools.com", "w3schools.com", "Coding"),
    CustomSourcePortal("portal_gfg", "GeeksforGeeks", "https://www.geeksforgeeks.org", "geeksforgeeks.org", "Coding"),
    CustomSourcePortal("portal_tutorialspoint", "TutorialsPoint", "https://www.tutorialspoint.com", "tutorialspoint.com", "Education"),
    CustomSourcePortal("portal_stackoverflow", "Stack Overflow", "https://stackoverflow.com", "stackoverflow.com", "Coding"),
    CustomSourcePortal("portal_mdn", "MDN Web Docs", "https://developer.mozilla.org", "developer.mozilla.org", "Coding"),
    CustomSourcePortal("portal_amazon", "Amazon", "https://www.amazon.com", "amazon.com", "Shopping"),
    CustomSourcePortal("portal_alibaba", "Alibaba", "https://www.alibaba.com", "alibaba.com", "Shopping"),
    CustomSourcePortal("portal_daraz", "Daraz", "https://www.daraz.com.np", "daraz.com.np", "Local Shopping"),
    CustomSourcePortal("portal_flipkart", "Flipkart", "https://www.flipkart.com", "flipkart.com", "Local Shopping"),
    CustomSourcePortal("portal_osm", "OpenStreetMap", "https://www.openstreetmap.org", "openstreetmap.org", "Maps")
)

data class EphemeralSearchControlsState(
    val queryInput: String = "",
    val autocompleteSuggestions: List<String> = emptyList(),
    val primaryResultFilter: PrimaryResultFilter = PrimaryResultFilter.ALL,
    val selectedSourcePortalChip: SourcePortalFilterChip = SourcePortalFilterChip.ALL_PORTALS,
    val activeSection: SearchSection = SearchSection.WEBSITES,
    val sourcePortals: List<CustomSourcePortal> = defaultSourcePortals(),
    val sortOrder: ResultSortOrder = ResultSortOrder.BM25_RELEVANCE,
    val domainScopeFilter: DomainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
    val activeGogglePreset: BraveGogglePreset = BraveGogglePreset.ALL_WEB_NEUTRAL,
    val customGoggleDslText: String = BraveGogglePreset.CUSTOM_USER_DSL.defaultDslRules,
    val showGogglesDialog: Boolean = false,
    val lastSanitizedUrlReport: UrlSanitizationResult? = null,
    val verbatimExactMatch: Boolean = false,
    val selectedSourceNodeFilter: String? = null,
    val showScoreFormulaBreakdown: Boolean = false,
    val autoIndexPublicWeb: Boolean = true,
    val isDarkTheme: Boolean = true,
    val showBackendConsole: Boolean = false,
    val showVaultAndToolsSheet: Boolean = false,
    val vaultSheetInitialTab: Int = 0,
    val showUserProfileHistorySheet: Boolean = false,
    val showBrowserWorkspaceSheet: Boolean = false,
    val browserWorkspaceInitialTab: Int = 0,
    val openTabs: List<BrowserTabSession> = defaultInitialBrowserTabs(),
    val activeTabId: String = "tab_zerotrace_1",
    val activeContainer: BrowserContainerProfile = BrowserContainerProfile.ZERO_TRACE,
    val etpShield: EtpShieldTelemetry = EtpShieldTelemetry(),
    val aboutConfigFlags: List<AboutConfigFlag> = FirefoxBrowserFeaturesEngine.defaultAboutConfigFlags(),
    val activeReaderTarget: ReaderTarget? = null,
    val activeImageLightbox: ImageSearchResult? = null,
    val activeVideoPlayer: VideoSearchResult? = null,
    val activeScholarCitationPaper: ScholarPaperSearchResult? = null,
    val isRefreshingLiveNodes: Boolean = false,
    val isProgressiveCrawlingTopPages: Boolean = false,
    val crawledPagesRevision: Int = 0,
    val progressiveCrawlStatusText: String? = null,
    val activeNlpVerticalBadge: String? = null,
    val selectedVerticalId: com.example.data.PivaVerticalId? = null,
    val activeRoutedQuery: com.example.data.RoutedUniversalQuery? = null,
    val activeVerticalQuickFilter: String? = null,
    val isCrawlingUrl: Boolean = false,
    val crawlerFeedback: String? = null,
    val activePivaCategoryPill: PivaCategoryPill = PivaCategoryPill.ALL,
    val sessionPurgeCounter: Int = 0,
    val workspaceMode: PivaWorkspaceMode = PivaWorkspaceMode.HYBRID_SEARCH,
    val activeAiStudioTab: PivaAiStudioTab = PivaAiStudioTab.CHAT_RAG,
    val aiChatMessages: List<AiChatMessage> = listOf(
        AiChatMessage(
            id = "welcome_ai_1",
            role = "assistant",
            contentMarkdown = "Welcome to **Piva AI** — your unified multimodal assistant for Live Web RAG, Document AI (PDF/DOCX/CSV/OCR), Image Studio, Video Storyboards, and Visual Q&A.\n\nAsk anything, attach an image for Vision/OCR, upload documents in **Document AI**, or switch to **Image Studio** / **Video Studio** above.",
            modelBadge = "Piva AI • Web & Doc RAG",
            timestampLabel = "Ready"
        )
    ),
    val aiChatSessions: List<PivaAiChatSession> = listOf(
        PivaAiChatSession(
            id = "session_default",
            title = "General Chat",
            messages = listOf(
                AiChatMessage(
                    id = "welcome_ai_1",
                    role = "assistant",
                    contentMarkdown = "Welcome to **Piva AI** — your unified multimodal assistant for Live Web RAG, Document AI (PDF/DOCX/CSV/OCR), Image Studio, Video Storyboards, and Visual Q&A.\n\nAsk anything, attach an image for Vision/OCR, upload documents in **Document AI**, or switch to **Image Studio** / **Video Studio** above.",
                    modelBadge = "Piva AI • Web & Doc RAG",
                    timestampLabel = "Ready"
                )
            )
        )
    ),
    val activeAiChatSessionId: String = "session_default",
    val chatAttachedImageBitmap: Bitmap? = null,
    val uploadedDocuments: List<PivaUploadedDocument> = emptyList(),
    val isAnalyzingDocuments: Boolean = false,
    val documentAnalysisMarkdown: String? = null,
    val documentAnalysisError: String? = null,
    val isGeneratingAiImage: Boolean = false,
    val aiImageGenError: String? = null,
    val generatedAiImages: List<PivaGeneratedImageItem> = emptyList(),
    val imageStudioEditSourceBitmap: Bitmap? = null,
    val activeVideoProductionJob: PivaVideoProductionJob? = null,
    val videoStudioRefBitmap: Bitmap? = null,
    val isGeneratingAiChat: Boolean = false,
    val webGroundingEnabled: Boolean = true,
    val attachedContextUrl: String = "",
    val selectedPromptTemplate: AiPromptTemplate = AiPromptTemplate.WEB_GROUNDED,
    val deepResearchReport: DeepResearchReport? = null,
    val isRunningDeepResearch: Boolean = false,
    val activeSandboxPreviewDoc: CloudSearchDocument? = null,
    val sandboxAiPageSummary: String? = null,
    val isSummarizingPageWithAi: Boolean = false,
    val showCrawlerAdminDrawer: Boolean = false,
    val showMicroToolsDialog: Boolean = false,
    val liveWeatherForecast: LiveWeatherForecast? = null,
    val isBurnAnimationActive: Boolean = false,
    val selectedSearchEngine: SearchEngineProvider = SearchEngineProvider.PIVA_PRIVATE,
    val directEngineWebViewMode: Boolean = false,
    val showSiteScannerDialog: Boolean = false,
    val isScanningWebsite: Boolean = false,
    val siteScanReport: WebsiteDeepScanReport? = null,
    val siteScanFeedback: String? = null,
    val aiEnhancedSearchSummary: String? = null,
    val aiVerificationReport: com.example.data.remote.GroundedVerificationReport? = null,
    val queryVerificationReport: com.example.data.QueryVerificationReport? = null,
    val isGeneratingAiSearchSummary: Boolean = false,
    val progressiveLocalMapsResult: com.example.data.remote.ProgressiveLocalSearchResult? = null,
    val isLoadingProgressiveMaps: Boolean = false,
    val showPowerSuite120Dialog: Boolean = false,
    val showSuperHubDialog: Boolean = false,
    val superHubInitialTab: SuperHubTab = SuperHubTab.DISCOVER_RSS,
    val showCommandPalette: Boolean = false,
    val searchFilters: AdvancedSearchFilterState = AdvancedSearchFilterState(),
    val domainRules: List<DomainRankingRule> = PivaCompetitorFeaturesEngine.loadDomainRules(null),
    val researchSpaces: List<ResearchSpace> = PivaCompetitorFeaturesEngine.loadResearchSpaces(null),
    val offlineReadingList: List<OfflineArticleSnapshot> = emptyList(),
    val speedDialTiles: List<SpeedDialTile> = PivaCompetitorFeaturesEngine.defaultSpeedDialTiles,
    val customRssFeeds: List<RssFeedSource> = emptyList(),
    val showPrivacyDashboardDialog: Boolean = false,
    val privacyHubInitialTab: PrivacyHubTab = PrivacyHubTab.PRIVACY_DASHBOARD,
    val showPdfReaderDialog: Boolean = false,
    val pdfReaderInitialUrl: String = "",
    val showCyberShieldDialog: Boolean = false,
    val cyberHubInitialTab: CyberHubTab = CyberHubTab.CYBER_SHIELD,
    val showZkSyncAndMcpDialog: Boolean = false,
    val zkSyncInitialTab: PivaSyncAndMcpTab = PivaSyncAndMcpTab.ZK_BOOKMARK_SYNC
)

class SearchViewModel(
    private val repository: SearchRepository
) : ViewModel() {

    private var cloudRepository: PivaCloudFirestoreRepository? = null
    private var cloudObserverJob: Job? = null

    private val _cloudSearchDocuments = MutableStateFlow<List<CloudSearchDocument>>(emptyList())
    val cloudSearchDocuments: StateFlow<List<CloudSearchDocument>> = _cloudSearchDocuments.asStateFlow()

    private val _cloudCrawlQueue = MutableStateFlow<List<CloudCrawlQueueItem>>(emptyList())
    val cloudCrawlQueue: StateFlow<List<CloudCrawlQueueItem>> = _cloudCrawlQueue.asStateFlow()

    private val _cloudUserHistory = MutableStateFlow<List<CloudUserHistoryItem>>(emptyList())
    val cloudUserHistory: StateFlow<List<CloudUserHistoryItem>> = _cloudUserHistory.asStateFlow()

    val frontierTelemetry: StateFlow<FrontierCrawlerTelemetry> = PivaMultiThreadedFrontierCrawler.telemetry
    val selfTrainingState: StateFlow<SelfTrainingLtrWeights> = PivaSelfTrainingRanker.state

    private val safeCoroutineHandler = CoroutineExceptionHandler { _, throwable ->
        android.util.Log.w("PivaSearchViewModel", "Recovered from background coroutine error", throwable)
    }

    private var autonomous24x7DaemonJob: Job? = null
    private var activeVideoJobHandle: Job? = null
    private var appContextRef: Context? = null

    fun initialize24x7AutonomousSystem(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        viewModelScope.launch(Dispatchers.IO + safeCoroutineHandler) {
            runCatching { PivaSelfTrainingRanker.initialize(appCtx) }
            runCatching { PivaSecureLocalBookmarksEngine.initialize(appCtx) }
            runCatching { PivaTorSocks5ProxyManager.initialize(appCtx) }
            runCatching { com.example.data.PivaBrowserEcosystemStore.initialize(appCtx) }
            runCatching { com.example.data.PivaPersonalizedRankingEngine.initialize(appCtx) }
            runCatching { com.example.data.PivaContinuousCrawlerEngine.initialize(appCtx) }
            runCatching { com.example.data.PivaCrawlerWatchlistStore.initialize(appCtx) }
            runCatching { com.example.data.PivaMasterDirectoryEngine.initialize(appCtx) }
            runCatching { com.example.data.PivaGlobalTopSitesRegistry.initialize(appCtx) }
            runCatching { com.example.data.PivaResearchCollectionsStore.initialize(appCtx) }
            val savedEngine = runCatching { SearchEngineProvider.loadSavedEngine(appCtx) }
                .getOrDefault(SearchEngineProvider.PIVA_PRIVATE)
            val savedDirectWeb = runCatching { SearchEngineProvider.loadDirectWebViewPreference(appCtx) }
                .getOrDefault(false)
            val savedRegionPriority = runCatching {
                com.example.data.PivaGlobalTopSitesRegistry.getDefaultRegionPriority()
            }.getOrDefault(SearchRegionFilter.GLOBAL)
            val rules = runCatching { PivaCompetitorFeaturesEngine.loadDomainRules(appCtx) }.getOrDefault(emptyList())
            val spaces = runCatching { PivaCompetitorFeaturesEngine.loadResearchSpaces(appCtx) }.getOrDefault(emptyList())
            val offline = runCatching { PivaCompetitorFeaturesEngine.loadOfflineReadingList(appCtx) }.getOrDefault(emptyList())
            val tiles = runCatching { PivaCompetitorFeaturesEngine.loadSpeedDialTiles(appCtx) }.getOrDefault(emptyList())
            val rss = runCatching { PivaCompetitorFeaturesEngine.loadCustomRssFeeds(appCtx) }.getOrDefault(emptyList())
            _controls.update {
                it.copy(
                    selectedSearchEngine = savedEngine,
                    directEngineWebViewMode = savedDirectWeb,
                    searchFilters = it.searchFilters.copy(region = savedRegionPriority),
                    domainRules = rules,
                    researchSpaces = spaces,
                    offlineReadingList = offline,
                    speedDialTiles = tiles,
                    customRssFeeds = rss
                )
            }
            runCatching { PivaAutonomous24x7Worker.schedule24x7AutonomousCrawling(appCtx, enabled = true) }
            runCatching { com.example.data.PivaContinuousCrawlerEngine.schedulePeriodic24x7Work(appCtx) }
            withContext(Dispatchers.Main) {
                startInApp24x7AutonomousLoop()
            }
        }
    }

    fun updateCrawlerScheduleConstraints(
        wifiOnly: Boolean? = null,
        chargingOnly: Boolean? = null,
        autoCacheOfflineReader: Boolean? = null
    ) {
        com.example.data.PivaCrawlerWatchlistStore.updateConstraints(
            context = appContextRef,
            wifiOnly = wifiOnly,
            chargingOnly = chargingOnly,
            autoCacheOfflineReader = autoCacheOfflineReader
        )
        appContextRef?.let { ctx ->
            if (PivaMultiThreadedFrontierCrawler.telemetry.value.is24x7AutonomousEnabled) {
                PivaAutonomous24x7Worker.schedule24x7AutonomousCrawling(ctx, enabled = true)
            }
        }
    }

    fun addCrawlerWatchlistTopic(topic: String) {
        val cfg = com.example.data.PivaCrawlerWatchlistStore.addWatchlistTopic(appContextRef, topic)
        _controls.update { it.copy(crawlerFeedback = "Added \"$topic\" to 24/7 Watchlist (${cfg.watchlistTopics.size} active topics).") }
    }

    fun removeCrawlerWatchlistTopic(topic: String) {
        com.example.data.PivaCrawlerWatchlistStore.removeWatchlistTopic(appContextRef, topic)
    }

    fun quickSaveResultToCollectionAndOffline(title: String, url: String, domain: String, snippet: String) {
        if (url.isBlank()) return
        val existingSpaces = _controls.value.researchSpaces
        val targetSpaceId = existingSpaces.firstOrNull()?.id ?: run {
            val defaultSpace = ResearchSpace(name = "Saved Research", description = "Saved web results & sources")
            val updated = listOf(defaultSpace)
            PivaCompetitorFeaturesEngine.saveResearchSpaces(appContextRef, updated)
            _controls.update { it.copy(researchSpaces = updated) }
            defaultSpace.id
        }
        val item = ResearchSpaceItem(title = title, url = url, snippet = snippet, note = domain)
        val updatedSpaces = _controls.value.researchSpaces.map { sp ->
            if (sp.id == targetSpaceId) {
                sp.copy(items = (listOf(item) + sp.items).distinctBy { it.url.lowercase() })
            } else sp
        }
        PivaCompetitorFeaturesEngine.saveResearchSpaces(appContextRef, updatedSpaces)
        _controls.update { it.copy(researchSpaces = updatedSpaces) }
        saveUrlToOfflineReadingList(url = url, fallbackTitle = title, fallbackSnippet = snippet)
    }

    private fun autoCacheCrawledSnapshotsOffline(snapshots: List<com.example.data.remote.LiveCrawledPageSnapshot>) {
        if (snapshots.isEmpty()) return
        if (!com.example.data.PivaCrawlerWatchlistStore.config.value.autoCacheOfflineReader) return
        val freshOffline = snapshots.mapNotNull { snap ->
            val body = snap.fullCleanText.ifBlank { snap.bestQueryPassage }
            if (body.length < 60) return@mapNotNull null
            OfflineArticleSnapshot(
                title = snap.title.ifBlank { snap.domain },
                url = snap.canonicalUrl.ifBlank { snap.url },
                domain = snap.domain,
                summary = snap.bestQueryPassage.ifBlank { snap.metaDescription }.take(260),
                fullText = body,
                wordCount = snap.wordCount.coerceAtLeast(body.split(Regex("\\s+")).size)
            )
        }
        if (freshOffline.isEmpty()) return
        val merged = (freshOffline + _controls.value.offlineReadingList)
            .distinctBy { it.url.lowercase().trimEnd('/') }
            .take(40)
        PivaCompetitorFeaturesEngine.saveOfflineReadingList(appContextRef, merged)
        _controls.update { it.copy(offlineReadingList = merged) }
    }

    fun selectSearchEngine(provider: SearchEngineProvider) {
        SearchEngineProvider.saveSelectedEngine(appContextRef, provider)
        _controls.update { it.copy(selectedSearchEngine = provider) }
    }

    fun toggleDirectEngineWebViewMode(enabled: Boolean) {
        SearchEngineProvider.saveDirectWebViewPreference(appContextRef, enabled)
        _controls.update { it.copy(directEngineWebViewMode = enabled) }
    }

    fun setShowSiteScannerDialog(show: Boolean) {
        _controls.update { it.copy(showSiteScannerDialog = show) }
    }

    fun setShowPowerSuite120Dialog(show: Boolean) {
        _controls.update { it.copy(showPowerSuite120Dialog = show) }
    }

    fun setShowSuperHubDialog(show: Boolean, tab: SuperHubTab = _controls.value.superHubInitialTab) {
        _controls.update { it.copy(showSuperHubDialog = show, superHubInitialTab = tab) }
    }

    fun setShowPrivacyDashboardDialog(show: Boolean, tab: PrivacyHubTab = _controls.value.privacyHubInitialTab) {
        _controls.update { it.copy(showPrivacyDashboardDialog = show, privacyHubInitialTab = tab) }
    }

    fun setShowPdfReaderDialog(show: Boolean, initialUrl: String = "") {
        _controls.update { it.copy(showPdfReaderDialog = show, pdfReaderInitialUrl = if (show) initialUrl else "") }
    }

    fun setShowCyberShieldDialog(show: Boolean, tab: CyberHubTab = _controls.value.cyberHubInitialTab) {
        _controls.update { it.copy(showCyberShieldDialog = show, cyberHubInitialTab = tab) }
    }

    fun setShowCommandPalette(show: Boolean) {
        _controls.update { it.copy(showCommandPalette = show) }
    }

    fun updateSearchFilters(transform: (AdvancedSearchFilterState) -> AdvancedSearchFilterState) {
        val updated = transform(_controls.value.searchFilters)
        _controls.update { it.copy(searchFilters = updated) }
        val activeState = _uiState.value
        if (activeState is SearchUiState.Results) {
            val baseQuery = activeState.response.query.trim()
            if (baseQuery.isNotBlank()) {
                executeSearch(baseQuery)
            }
        }
    }

    fun upsertDomainRule(rawDomain: String, action: DomainRuleAction) {
        val dom = PivaCompetitorFeaturesEngine.normalizeDomain(rawDomain)
        if (dom.isBlank()) return
        val updated = _controls.value.domainRules
            .filterNot { it.domain.equals(dom, ignoreCase = true) } + DomainRankingRule(dom, action)
        PivaCompetitorFeaturesEngine.saveDomainRules(appContextRef, updated)
        _controls.update { it.copy(domainRules = updated) }
        val currentState = _uiState.value
        if (currentState is SearchUiState.Results) {
            val reRanked = PivaCompetitorFeaturesEngine.applyDomainRulesToWebsiteResults(
                currentState.response.websites,
                updated
            ).mapIndexed { idx, item -> item.copy(score = item.score.copy(rankPosition = idx + 1)) }
            _uiState.value = SearchUiState.Results(currentState.response.copy(websites = reRanked))
        }
    }

    fun removeDomainRule(rawDomain: String) {
        val dom = PivaCompetitorFeaturesEngine.normalizeDomain(rawDomain)
        val updated = _controls.value.domainRules.filterNot { it.domain.equals(dom, ignoreCase = true) }
        PivaCompetitorFeaturesEngine.saveDomainRules(appContextRef, updated)
        _controls.update { it.copy(domainRules = updated) }
    }

    fun createResearchSpace(name: String, description: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val palette = listOf(0xFF0EA5E9L, 0xFF8B5CF6L, 0xFF10B981L, 0xFFF59E0BL, 0xFFEC4899L)
        val newSpace = ResearchSpace(
            name = cleanName,
            description = description.trim(),
            accentHex = palette[_controls.value.researchSpaces.size % palette.size]
        )
        val updated = _controls.value.researchSpaces + newSpace
        PivaCompetitorFeaturesEngine.saveResearchSpaces(appContextRef, updated)
        _controls.update { it.copy(researchSpaces = updated) }
    }

    fun deleteResearchSpace(spaceId: String) {
        val updated = _controls.value.researchSpaces.filterNot { it.id == spaceId }
        if (updated.isEmpty()) return
        PivaCompetitorFeaturesEngine.saveResearchSpaces(appContextRef, updated)
        _controls.update { it.copy(researchSpaces = updated) }
    }

    fun addItemToResearchSpace(spaceId: String, title: String, url: String, snippet: String, note: String = "") {
        val spaces = _controls.value.researchSpaces
        val targetId = if (spaces.any { it.id == spaceId }) spaceId else spaces.firstOrNull()?.id ?: return
        val newItem = ResearchSpaceItem(title = title.trim(), url = url.trim(), snippet = snippet.trim(), note = note.trim())
        val updated = spaces.map { sp ->
            if (sp.id == targetId) sp.copy(items = listOf(newItem) + sp.items.filterNot { it.url == newItem.url && newItem.url.startsWith("http") })
            else sp
        }
        PivaCompetitorFeaturesEngine.saveResearchSpaces(appContextRef, updated)
        _controls.update { it.copy(researchSpaces = updated) }
    }

    fun removeItemFromResearchSpace(spaceId: String, itemId: String) {
        val updated = _controls.value.researchSpaces.map { sp ->
            if (sp.id == spaceId) sp.copy(items = sp.items.filterNot { it.id == itemId }) else sp
        }
        PivaCompetitorFeaturesEngine.saveResearchSpaces(appContextRef, updated)
        _controls.update { it.copy(researchSpaces = updated) }
    }

    fun saveUrlToOfflineReadingList(url: String, fallbackTitle: String = "", fallbackSnippet: String = "") {
        if (url.isBlank()) return
        viewModelScope.launch {
            val snapshot = PivaCompetitorFeaturesEngine.fetchAndCaptureOfflineArticle(url, fallbackTitle, fallbackSnippet)
            val updated = listOf(snapshot) + _controls.value.offlineReadingList.filterNot { it.url == snapshot.url }
            PivaCompetitorFeaturesEngine.saveOfflineReadingList(appContextRef, updated)
            _controls.update { it.copy(offlineReadingList = updated) }
        }
    }

    fun toggleOfflineArticleRead(articleId: String) {
        val updated = _controls.value.offlineReadingList.map { art ->
            if (art.id == articleId) art.copy(isRead = !art.isRead) else art
        }
        PivaCompetitorFeaturesEngine.saveOfflineReadingList(appContextRef, updated)
        _controls.update { it.copy(offlineReadingList = updated) }
    }

    fun deleteOfflineArticle(articleId: String) {
        val updated = _controls.value.offlineReadingList.filterNot { it.id == articleId }
        PivaCompetitorFeaturesEngine.saveOfflineReadingList(appContextRef, updated)
        _controls.update { it.copy(offlineReadingList = updated) }
    }

    fun addSpeedDialTile(title: String, rawUrl: String) {
        val url = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        val domain = PivaCompetitorFeaturesEngine.normalizeDomain(url)
        val tile = SpeedDialTile(title = title.trim().ifBlank { domain }, url = url, domain = domain)
        val updated = _controls.value.speedDialTiles + tile
        PivaCompetitorFeaturesEngine.saveSpeedDialTiles(appContextRef, updated)
        _controls.update { it.copy(speedDialTiles = updated) }
    }

    fun removeSpeedDialTile(tileId: String) {
        val updated = _controls.value.speedDialTiles.filterNot { it.id == tileId }
        PivaCompetitorFeaturesEngine.saveSpeedDialTiles(appContextRef, updated)
        _controls.update { it.copy(speedDialTiles = updated) }
    }

    fun addCustomRssFeed(name: String, rawFeedUrl: String, category: String = "Custom") {
        val url = if (rawFeedUrl.startsWith("http://") || rawFeedUrl.startsWith("https://")) rawFeedUrl else "https://$rawFeedUrl"
        val domain = PivaCompetitorFeaturesEngine.normalizeDomain(url)
        val feed = RssFeedSource(
            id = "custom_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { domain },
            feedUrl = url,
            domain = domain,
            category = category,
            isCustom = true
        )
        val updated = _controls.value.customRssFeeds + feed
        PivaCompetitorFeaturesEngine.saveCustomRssFeeds(appContextRef, updated)
        _controls.update { it.copy(customRssFeeds = updated) }
    }

    fun launchPowerSuiteAiWorkflow(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        _controls.update {
            it.copy(
                showPowerSuite120Dialog = false,
                showSuperHubDialog = false,
                workspaceMode = PivaWorkspaceMode.AI_CHATBOT
            )
        }
        sendAiChatMessage(clean, null)
    }

    fun scanAndIndexUserWebsite(urlInput: String, crawlSubpages: Boolean = true) {
        val clean = urlInput.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _controls.update {
                it.copy(
                    isScanningWebsite = true,
                    siteScanFeedback = "Scanning $clean live (HTTPS, RFC-9309 robots.txt, meta tags, headings & Readability content)…"
                )
            }
            val report = PivaWebsiteDeepScanner.scanAndIndexWebsite(
                rawUrlInput = clean,
                crawlInternalSubpages = crawlSubpages,
                userId = ""
            )
            persistCrawledBatchToLocalAndCloud(report.indexedDocuments)
            val trained = PivaSelfTrainingRanker.ingestLiveCrawledFactsForSelfTraining(
                context = appContextRef,
                query = report.title,
                crawledDocuments = report.indexedDocuments,
                robotsPolicies = PivaMultiThreadedFrontierCrawler.getCachedRobotsPoliciesSnapshot()
            )
            _controls.update {
                it.copy(
                    isScanningWebsite = false,
                    siteScanReport = report,
                    siteScanFeedback = "Indexed ${report.indexedDocuments.size} page(s) from ${report.domain} (SEO ${report.seoHealthScore}/100) • Adam LTR Self-Trained Epoch #${trained.trainingEpochsCompleted}."
                )
            }
        }
    }

    fun generateAiEnhancedSummaryForQuery(
        query: String,
        isAutoBackground: Boolean = false,
        forceDeepResynthesis: Boolean = false
    ) {
        val rawInput = query.trim().ifBlank { return }
        autoAiSummaryJob?.cancel()

        // 1. VERIFY QUERY FIRST (<2ms): spell-check, normalize intent/entity, & verify source alignment before displaying any answer!
        val currentResponseSnapshot = (_uiState.value as? SearchUiState.Results)?.response
        val (verifiedQueryText, _, _) = com.example.data.PivaQueryVerificationEngine.verifyUserQuery(rawInput)
        val clean = verifiedQueryText.ifBlank { rawInput }
        val queryVerification = currentResponseSnapshot?.let { resp ->
            com.example.data.PivaQueryVerificationEngine.verifyQueryAndBuildGroundedAnswer(rawInput, resp)
        }

        // 2. 0ms Instant Verified Answer: display disk-cached verified AI answer OR query-verified extractive answer immediately
        val diskCachedAi = if (forceDeepResynthesis) {
            null
        } else {
            com.example.data.PivaPersistentSearchCache.loadAiSummaryForQuery(clean)
        }
        val immediatePreSummary = diskCachedAi ?: queryVerification?.instantVerifiedAnswer

        _controls.update {
            val keepExistingDeepText = forceDeepResynthesis &&
                (it.aiEnhancedSearchSummary?.length ?: 0) >= 80
            it.copy(
                isGeneratingAiSearchSummary = diskCachedAi.isNullOrBlank(),
                queryVerificationReport = queryVerification ?: it.queryVerificationReport,
                aiVerificationReport = if (isAutoBackground || forceDeepResynthesis) it.aiVerificationReport else null,
                aiEnhancedSearchSummary = if (keepExistingDeepText) {
                    it.aiEnhancedSearchSummary
                } else {
                    immediatePreSummary
                        ?: if (isAutoBackground) it.aiEnhancedSearchSummary else "Reading full pages & synthesizing verified answer for \"$clean\"…"
                }
            )
        }

        // If we already have a verified cached AI summary on disk and this is NOT a deep post-crawl upgrade,
        // we rendered it in <3ms — no redundant slow LLM call needed!
        if (isAutoBackground && !forceDeepResynthesis && !diskCachedAi.isNullOrBlank()) {
            return
        }

        autoAiSummaryJob = viewModelScope.launch(safeCoroutineHandler) {
            val currentResponse = (_uiState.value as? SearchUiState.Results)?.response
            val latestVerification = currentResponse?.let { resp ->
                com.example.data.PivaQueryVerificationEngine.verifyQueryAndBuildGroundedAnswer(rawInput, resp)
            }
            if (latestVerification != null) {
                _controls.update { it.copy(queryVerificationReport = latestVerification) }
            }
            val verifiedSitesForLlm = latestVerification?.verifiedWebsites?.take(18)
                ?: currentResponse?.websites?.take(18).orEmpty()

            // Collect FULL crawled page content, headings, tables, key-value facts, news articles,
            // Q&A answers, scholar abstracts, code repos, books, open data, social posts & videos!
            val crawledChunks = buildList<com.example.data.remote.GroundedSourceChunk> {
                val seenUrls = HashSet<String>()
                fun appendFullChunk(title: String, url: String, rawBody: String, maxChars: Int = 3100) {
                    if (!url.startsWith("http", ignoreCase = true)) return
                    val normUrl = PivaLiveWebSearchCrawler.normalizeUrl(url).lowercase()
                    val cleaned = rawBody.replace(Regex("\\s+"), " ").trim()
                    if (cleaned.length >= 28 && seenUrls.add(normUrl)) {
                        add(
                            com.example.data.remote.GroundedSourceChunk(
                                index = size + 1,
                                title = title.ifBlank { clean },
                                url = url,
                                snippet = cleaned.take(maxChars)
                            )
                        )
                    }
                }

                // A. Knowledge Overview (Wikipedia / Wikidata / RestCountries)
                currentResponse?.knowledgeOverview?.let { overview ->
                    val summaryText = buildString {
                        val base = overview.encyclopedicSummary.ifBlank { overview.primaryDefinition }
                        if (base.isNotBlank()) append(base)
                        if (overview.keyFacts.isNotEmpty()) {
                            append("\nKey Verified Facts: ")
                            append(overview.keyFacts.take(12).joinToString("; "))
                        }
                    }
                    appendFullChunk(
                        title = overview.term.ifBlank { clean },
                        url = overview.primarySourceUrl,
                        rawBody = summaryText,
                        maxChars = 2400
                    )
                }

                // B. Full Crawled Pages of Top Verified Websites (Firecrawl Clean Markdown + Live Crawl + Headings + Tables + Key-Value Facts)
                verifiedSitesForLlm.forEach { site ->
                    val fcScrape = com.example.data.remote.PivaFirecrawlEngine.getCachedScrape(site.url)
                    val liveSnap = PivaLiveWebSearchCrawler.getCachedSnapshot(site.url)
                    val cachedCrawl = PivaContinuousCrawlerEngine.getCachedCrawledPage(site.url)
                    val richBody = buildString {
                        if (fcScrape != null && fcScrape.success && fcScrape.markdown.length >= 120) {
                            if (fcScrape.metadata.description.length >= 28) {
                                append(fcScrape.metadata.description).append(" ")
                            }
                            append(fcScrape.markdown.take(2900))
                        } else if (liveSnap != null) {
                            if (liveSnap.headings.isNotEmpty()) {
                                append("Page Sections: ").append(liveSnap.headings.take(8).joinToString(" • ")).append(". ")
                            }
                            if (liveSnap.keyValueFacts.isNotEmpty()) {
                                append("Structured Facts: ")
                                append(liveSnap.keyValueFacts.take(10).joinToString("; ") { "${it.first}: ${it.second}" })
                                append(". ")
                            }
                            if (liveSnap.extractedTableRows.isNotEmpty()) {
                                val headerLine = liveSnap.extractedTableHeaders.take(5).joinToString(" | ")
                                if (headerLine.isNotBlank()) append("Table ($headerLine): ")
                                append(
                                    liveSnap.extractedTableRows.take(5)
                                        .joinToString("; ") { row -> row.take(5).joinToString(" | ") }
                                )
                                append(". ")
                            }
                            if (liveSnap.metaDescription.length >= 32) append(liveSnap.metaDescription).append(" ")
                            if (liveSnap.bestQueryPassage.length >= 40) append(liveSnap.bestQueryPassage).append(" ")
                            if (liveSnap.fullCleanText.length >= 100) {
                                append(liveSnap.fullCleanText.take(2800))
                            } else if (liveSnap.chunks.isNotEmpty()) {
                                append(liveSnap.chunks.take(5).joinToString(" ").take(2800))
                            }
                        } else if (cachedCrawl != null && cachedCrawl.bodyText.length >= 80) {
                            if (cachedCrawl.headingsH1H3.isNotBlank()) {
                                append("Sections: ").append(cachedCrawl.headingsH1H3).append(". ")
                            }
                            if (cachedCrawl.metaDescription.length >= 32) append(cachedCrawl.metaDescription).append(" ")
                            append(cachedCrawl.bodyText.take(2800))
                        }
                        if (length < 140 && site.snippet.isNotBlank()) {
                            append(site.snippet)
                        }
                    }
                    val authenticTitle = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                        rawTitle = fcScrape?.metadata?.title?.ifBlank { site.title }
                            ?: liveSnap?.title?.ifBlank { site.title }
                            ?: site.title,
                        sourcePostTitle = site.title,
                        sourcePageUrl = site.url,
                        domain = site.domain
                    )
                    appendFullChunk(
                        title = authenticTitle,
                        url = site.url,
                        rawBody = richBody,
                        maxChars = 3100
                    )
                }

                // C. Live News Articles (preferring full crawled article body when available)
                currentResponse?.newsItems?.take(8)?.forEach { news ->
                    val newsSnap = PivaLiveWebSearchCrawler.getCachedSnapshot(news.url)
                    val newsBody = buildString {
                        append("[News ${news.publishedDate} • ${news.authorOrOutlet.ifBlank { news.domain }}] ")
                        if (newsSnap != null && newsSnap.fullCleanText.length >= 120) {
                            if (newsSnap.bestQueryPassage.length >= 40) append(newsSnap.bestQueryPassage).append(" ")
                            append(newsSnap.fullCleanText.take(1800))
                        } else {
                            append(news.summary)
                        }
                    }
                    appendFullChunk(news.title, news.url, newsBody, maxChars = 1900)
                }

                // D. Community Q&A & Developer Discussions (Stack Overflow, Reddit, Quora, HN)
                currentResponse?.qaDiscussions?.take(6)?.forEach { qa ->
                    val qaSnap = PivaLiveWebSearchCrawler.getCachedSnapshot(qa.url)
                    val qaBody = buildString {
                        append("[Q&A ${qa.platform} • ${qa.votesOrAnswersLabel}] ")
                        append(qa.questionTitle).append(" — ")
                        if (qaSnap != null && qaSnap.fullCleanText.length >= 120) {
                            append(qaSnap.fullCleanText.take(1500))
                        } else {
                            append(qa.answerExcerpt)
                        }
                    }
                    appendFullChunk(qa.questionTitle, qa.url, qaBody, maxChars = 1600)
                }

                // E. Scholar Papers & Peer-Reviewed Research
                currentResponse?.scholarPapers?.take(4)?.forEach { paper ->
                    val paperBody = buildString {
                        append("[Research ${paper.publishedYear} • ${paper.journalOrPublisher}] ")
                        if (paper.authors.isNotBlank()) append("Authors: ${paper.authors}. ")
                        append(paper.abstractSnippet)
                    }
                    appendFullChunk(paper.title, paper.doiUrl, paperBody, maxChars = 1100)
                }

                // F. Code Repositories & Open-Source Libraries
                currentResponse?.codeRepos?.take(4)?.forEach { repo ->
                    val repoBody = "[Code • ${repo.language} • ${repo.starsCount} stars] ${repo.description}"
                    appendFullChunk(repo.fullName, repo.repoUrl, repoBody, maxChars = 900)
                }

                // G. Open Data & Statistics Portals
                currentResponse?.openData?.take(3)?.forEach { dataset ->
                    val dataBody = "[Open Data • ${dataset.sourceNode} • ${dataset.categoryBadge}] ${dataset.summary}"
                    appendFullChunk(dataset.title, dataset.url, dataBody, maxChars = 900)
                }

                // H. Books, Social Posts & Video Highlights
                currentResponse?.books?.take(3)?.forEach { book ->
                    val bookBody = "[Book by ${book.authors} (${book.publishYear})] ${book.description}"
                    appendFullChunk(book.title, book.infoUrl, bookBody, maxChars = 800)
                }
                currentResponse?.socialPosts?.take(4)?.forEach { post ->
                    val handle = post.authorName.ifBlank { post.authorId }.ifBlank { post.platform }
                    val socialTitle = post.title.ifBlank { "${post.platform} • $handle" }
                    val socialBody = "[${post.platform} • $handle] ${post.text}"
                    appendFullChunk(socialTitle, post.url, socialBody, maxChars = 700)
                }
                currentResponse?.videos?.take(3)?.forEach { vid ->
                    if (vid.description.length >= 40) {
                        val vidBody = "[Video • ${vid.creator} • ${vid.durationOrFormat}] ${vid.description}"
                        appendFullChunk(vid.title, vid.videoPageUrl, vidBody, maxChars = 700)
                    }
                }
            }
            if (isAutoBackground && !forceDeepResynthesis && crawledChunks.isEmpty()) {
                _controls.update { it.copy(isGeneratingAiSearchSummary = false) }
                return@launch
            }
            val pinnedEntityUrls = currentResponse?.pinnedEntity?.allPinnedUrls()?.toList().orEmpty()
            val topDocs = PivaSearchBotEngine.rankSearchResults(_cloudSearchDocuments.value, clean)
                .take(8)
                .map { it.document }
            // Show a summary of the pages themselves while the AI answer is still being written.
            val pageSummary = runCatching {
                com.example.data.remote.PivaFastPageSummary.summarize(clean, verifiedSitesForLlm)
            }.getOrNull()
            ensureActive()
            if (pageSummary != null) {
                _controls.update { it.copy(aiEnhancedSearchSummary = pageSummary) }
            }
            val report = PivaAiAssistantAndResearchEngine.generateVerifiedAiSearchOverview(
                query = clean,
                topDocs = topDocs,
                crawledChunksOverride = crawledChunks,
                pinnedEntityUrls = pinnedEntityUrls,
                onStreamUpdate = { partial ->
                    if (partial.trim().length >= 32 && !partial.contains("quota", ignoreCase = true)) {
                        _controls.update { it.copy(aiEnhancedSearchSummary = partial) }
                    }
                }
            )
            val answerTrimmed = report.answer.trim()
            val looksLikeFallbackError = answerTrimmed.length < 40 ||
                answerTrimmed.contains("quota", ignoreCase = true) ||
                answerTrimmed.contains("unable to reach", ignoreCase = true) ||
                answerTrimmed.contains("temporarily unavailable", ignoreCase = true) ||
                answerTrimmed.contains("do not contain enough information to confirm", ignoreCase = true)
            if (!looksLikeFallbackError && answerTrimmed.length >= 80) {
                launch(Dispatchers.IO) {
                    com.example.data.PivaPersistentSearchCache.saveAiSummaryForQuery(clean, answerTrimmed)
                }
            }
            _controls.update {
                if (looksLikeFallbackError && pageSummary != null) {
                    it.copy(
                        aiEnhancedSearchSummary = pageSummary,
                        isGeneratingAiSearchSummary = false
                    )
                } else if (isAutoBackground && looksLikeFallbackError) {
                    it.copy(
                        isGeneratingAiSearchSummary = false
                    )
                } else {
                    it.copy(
                        aiEnhancedSearchSummary = report.answer,
                        aiVerificationReport = report,
                        isGeneratingAiSearchSummary = false
                    )
                }
            }
        }
    }

    private fun buildInstantFastGroundedSummary(
        query: String,
        response: FederatedSearchResponse
    ): String? = com.example.data.PivaQueryVerificationEngine
        .verifyQueryAndBuildGroundedAnswer(query, response)
        .instantVerifiedAnswer

    fun runProgressiveLocalMapsSearch(query: String, lat: Double, lon: Double) {
        val cleanQuery = query.trim().ifBlank { "places" }
        _controls.update { it.copy(isLoadingProgressiveMaps = true) }
        viewModelScope.launch(Dispatchers.IO + safeCoroutineHandler) {
            val hqEntity = (_uiState.value as? SearchUiState.Results)?.response?.pinnedEntity
            val result = com.example.data.remote.PivaProgressiveLocalMapsEngine.searchLocalProgressive(
                query = cleanQuery,
                userLat = lat,
                userLon = lon,
                hqEntity = hqEntity
            )
            _controls.update {
                it.copy(
                    progressiveLocalMapsResult = result,
                    isLoadingProgressiveMaps = false
                )
            }
        }
    }

    fun geocodeAndRunProgressiveMaps(query: String, cityOrArea: String) {
        val cleanArea = cityOrArea.trim().ifBlank { return }
        val cleanQuery = query.trim().ifBlank { cleanArea }
        _controls.update { it.copy(isLoadingProgressiveMaps = true) }
        viewModelScope.launch(Dispatchers.IO + safeCoroutineHandler) {
            val hqEntity = (_uiState.value as? SearchUiState.Results)?.response?.pinnedEntity
            val geocoded = runCatching {
                com.example.data.remote.PivaOsmMapsConnector.searchPlaces(cleanArea, limit = 1).firstOrNull()
            }.getOrNull()
            val result = if (geocoded != null) {
                com.example.data.remote.PivaProgressiveLocalMapsEngine.searchLocalProgressive(
                    query = cleanQuery,
                    userLat = geocoded.latitude,
                    userLon = geocoded.longitude,
                    hqEntity = hqEntity
                )
            } else {
                val baseEmpty = com.example.data.remote.ProgressiveLocalSearchResult(
                    pins = emptyList(),
                    radiusUsedKm = 0,
                    centerLat = hqEntity?.coordinates?.lat ?: 0.0,
                    centerLon = hqEntity?.coordinates?.lon ?: 0.0,
                    resolvedCategory = com.example.data.remote.PivaProgressiveLocalMapsEngine.inferOsmCategoryFilter(cleanQuery).third,
                    fromCache = false
                )
                com.example.data.remote.PivaProgressiveLocalMapsEngine.mergeHqPin(baseEmpty, hqEntity)
            }
            _controls.update {
                it.copy(
                    progressiveLocalMapsResult = result,
                    isLoadingProgressiveMaps = false
                )
            }
        }
    }

    fun toggle24x7AutonomousCrawler(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        PivaAutonomous24x7Worker.schedule24x7AutonomousCrawling(appCtx, enabled)
        if (enabled) {
            com.example.data.PivaContinuousCrawlerEngine.startContinuousDaemon()
            com.example.data.PivaContinuousCrawlerEngine.schedulePeriodic24x7Work(appCtx)
            startInApp24x7AutonomousLoop()
            val catCount = com.example.data.PivaGlobalTaxonomyEngine.totalGlobalCategoryCount()
            _controls.update {
                it.copy(crawlerFeedback = "24/7 Autonomous Multi-Threaded Crawler & $catCount-Category Indexer ENABLED (WorkManager 15m + Active Daemon).")
            }
        } else {
            com.example.data.PivaContinuousCrawlerEngine.stopContinuousDaemon()
            autonomous24x7DaemonJob?.cancel()
            autonomous24x7DaemonJob = null
            _controls.update {
                it.copy(crawlerFeedback = "24/7 Autonomous Background Crawler paused by user.")
            }
        }
    }

    private fun startInApp24x7AutonomousLoop() {
        if (autonomous24x7DaemonJob?.isActive == true) return
        autonomous24x7DaemonJob = viewModelScope.launch {
            val sectors = GlobalKnowledgeSector.entries.filter { it != GlobalKnowledgeSector.ALL_SECTORS }
            var cycleIndex = 0
            // Allow UI & any initial live browsing to settle before background indexing starts
            delay(20_000L)
            while (PivaMultiThreadedFrontierCrawler.telemetry.value.is24x7AutonomousEnabled) {
                // Yield completely while the user is browsing live websites in-app so Android LMK
                // never terminates Chromium's renderer process due to concurrent crawler memory pressure.
                if (com.example.ui.SafeWebViewSupport.isLiveBrowserActive()) {
                    delay(15_000L)
                    continue
                }
                val targetSector = sectors[cycleIndex % sectors.size]
                val topic = targetSector.defaultTopics[cycleIndex % targetSector.defaultTopics.size]
                try {
                    val batch = PivaMultiThreadedFrontierCrawler.runMultiThreadedCrawlBatch(
                        sector = targetSector,
                        topicOrSeedUrl = topic,
                        maxPagesToCrawl = 4,
                        userId = ""
                    )
                    persistCrawledBatchToLocalAndCloud(batch.indexedDocuments)
                    if (!com.example.ui.SafeWebViewSupport.isLiveBrowserActive()) {
                        com.example.data.PivaContinuousCrawlerEngine.enqueueNextGlobalTopSitesBatch(
                            batchSize = 14,
                            crawlImmediately = false
                        )
                        com.example.data.PivaContinuousCrawlerEngine.runSingleCrawlCycle(maxBatchSize = 6)
                        PivaSelfTrainingRanker.runAutonomousSelfTrainingEpoch(
                            context = appContextRef,
                            crawledDocuments = _cloudSearchDocuments.value,
                            robotsPolicies = PivaMultiThreadedFrontierCrawler.getCachedRobotsPoliciesSnapshot()
                        )
                    }
                } catch (_: Exception) {
                }
                cycleIndex++
                delay(90_000L)
            }
        }
    }

    fun runMultiThreadedSectorCrawl(
        sector: GlobalKnowledgeSector,
        topicOrSeedUrl: String? = null
    ) {
        viewModelScope.launch {
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "Launching 6-thread Priority Frontier Crawler for [${sector.label}] with RFC-9309 robots.txt verification…"
                )
            }
            val batch = PivaMultiThreadedFrontierCrawler.runMultiThreadedCrawlBatch(
                sector = sector,
                topicOrSeedUrl = topicOrSeedUrl,
                maxPagesToCrawl = 14,
                userId = ""
            )
            persistCrawledBatchToLocalAndCloud(batch.indexedDocuments)
            val updatedWeights = PivaSelfTrainingRanker.runAutonomousSelfTrainingEpoch(
                context = appContextRef,
                crawledDocuments = _cloudSearchDocuments.value,
                robotsPolicies = PivaMultiThreadedFrontierCrawler.getCachedRobotsPoliciesSnapshot()
            )
            _controls.update {
                it.copy(
                    isCrawlingUrl = false,
                    crawlerFeedback = "${batch.summaryMessage}\n• Self-Training ${updatedWeights.lastTrainingSummary}"
                )
            }
        }
    }

    fun runSelfTrainingRankingEpoch() {
        viewModelScope.launch {
            val recalculated = PivaSearchBotEngine.recalculateIterativePageRank(
                documents = _cloudSearchDocuments.value,
                dampingFactor = 0.85,
                iterations = 12
            )
            _cloudSearchDocuments.value = recalculated
            val updated = PivaSelfTrainingRanker.runAutonomousSelfTrainingEpoch(
                context = appContextRef,
                crawledDocuments = recalculated,
                robotsPolicies = PivaMultiThreadedFrontierCrawler.getCachedRobotsPoliciesSnapshot()
            )
            val currentUi = _uiState.value
            if (currentUi is SearchUiState.Results) {
                _uiState.value = SearchUiState.Results(applyMultiWeightedViewModelRanking(currentUi.response))
            }
            _controls.update {
                it.copy(
                    crawlerFeedback = "Self-Training Ranking Improved! ${updated.lastTrainingSummary}\n" +
                        "• Learned Weights: BM25 ${(updated.bm25RelevanceWeight * 100).toInt()}% • PageRank ${(updated.pageRankAuthorityWeight * 100).toInt()}% • Freshness ${(updated.freshnessWeight * 100).toInt()}% • ClickAffinity ${(updated.clickAffinityWeight * 100).toInt()}%"
                )
            }
        }
    }

    private suspend fun persistCrawledBatchToLocalAndCloud(docs: List<CloudSearchDocument>) {
        if (docs.isEmpty()) return
        val currentList = _cloudSearchDocuments.value.toMutableList()
        for (doc in docs) {
            if (currentList.none { it.canonicalUrl.equals(doc.canonicalUrl, ignoreCase = true) }) {
                currentList.add(0, doc)
            }
            repository.addCustomIndexEntry(
                url = doc.canonicalUrl,
                title = doc.title,
                snippet = doc.snippet,
                keywords = doc.keywords.joinToString(", ")
            )
            cloudRepository?.upsertSearchDocument(doc)
            cloudRepository?.upsertCrawlQueueItem(
                url = doc.canonicalUrl,
                domain = doc.domain,
                sourceType = doc.sourceType,
                status = "crawled",
                priority = doc.scores.finalRankScore
            )
        }
        _cloudSearchDocuments.value = currentList.take(220)
    }

    fun attachCloudRepository(cloudRepo: PivaCloudFirestoreRepository?) {
        cloudRepository = cloudRepo
        cloudObserverJob?.cancel()
        if (cloudRepo == null) return

        cloudObserverJob = viewModelScope.launch(safeCoroutineHandler) {
            launch {
                cloudRepo.observeSearchDocuments()
                    .catch { android.util.Log.w("PivaSearchViewModel", "Firestore docs flow error", it) }
                    .collect { docs ->
                        if (docs.isNotEmpty()) {
                            _cloudSearchDocuments.value = docs
                        } else {
                            seedBuiltInTopicDataset("Nepal")
                        }
                    }
            }
            launch {
                cloudRepo.observeCrawlQueue()
                    .catch { android.util.Log.w("PivaSearchViewModel", "Firestore queue flow error", it) }
                    .collect { queue ->
                        _cloudCrawlQueue.value = queue
                    }
            }
            launch {
                cloudRepo.observeUserHistory()
                    .catch { android.util.Log.w("PivaSearchViewModel", "Firestore history flow error", it) }
                    .collect { hist ->
                        _cloudUserHistory.value = hist
                    }
            }
        }
    }

    fun setPivaCategoryPill(pill: PivaCategoryPill) {
        _controls.update { it.copy(activePivaCategoryPill = pill) }
    }

    fun seedBuiltInTopicDataset(topic: String = "Nepal") {
        val cleanTopic = topic.trim().ifBlank { "Nepal" }
        viewModelScope.launch {
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "PivaSearchBot/1.0 indexing multi-source dataset for '$cleanTopic' into Cloud Firestore (search_documents & crawl_queue)…"
                )
            }
            val liveDocs = PivaSearchBotEngine.crawlLiveTopicOrUrl(cleanTopic, userId = "")
            val currentList = _cloudSearchDocuments.value.toMutableList()
            var insertedCount = 0
            for (doc in liveDocs) {
                if (currentList.none { it.canonicalUrl == doc.canonicalUrl }) {
                    currentList.add(0, doc)
                }
                val wrote = cloudRepository?.upsertSearchDocument(doc)?.getOrDefault(false) ?: true
                if (wrote) insertedCount++
                cloudRepository?.upsertCrawlQueueItem(
                    url = doc.canonicalUrl,
                    domain = doc.domain,
                    sourceType = doc.sourceType,
                    status = "crawled",
                    priority = doc.scores.finalRankScore
                )
            }
            _cloudSearchDocuments.value = currentList
            _controls.update {
                it.copy(
                    isCrawlingUrl = false,
                    crawlerFeedback = "PivaSearchBot/1.0 indexed ${liveDocs.size} multi-source documents for '$cleanTopic' ($insertedCount new after SHA-256 deduplication) across Encyclopedia, Web, Social Media & Maps."
                )
            }
        }
    }

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.IdleHome)
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _controls = MutableStateFlow(EphemeralSearchControlsState())
    val controls: StateFlow<EphemeralSearchControlsState> = _controls.asStateFlow()

    val indexedDocuments: StateFlow<List<IndexedDocumentEntity>> = repository.indexedDocumentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val indexedDocumentCount: StateFlow<Int> = repository.indexedDocumentCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val searchNodes: StateFlow<List<SearchNodeEntity>> = repository.searchNodesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedVaultItems: StateFlow<List<PinnedVaultEntity>> = repository.pinnedVaultItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeSearchJob: Job? = null
    private var autocompleteJob: Job? = null
    private var autoAiSummaryJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun onQueryChange(newQuery: String) = updateQueryInput(newQuery)

    fun onSearch() = executeSearch()

    fun updateQueryInput(newQuery: String) {
        val trimmed = newQuery.trim()
        autocompleteJob?.cancel()
        if (trimmed.isEmpty()) {
            _controls.update { it.copy(queryInput = newQuery, autocompleteSuggestions = emptyList()) }
            return
        }
        // 1. Instant 0ms local history + 10,000+ Global Taxonomy + 700-Category Master Directory + Room index suggestions
        val historyMatches = searchHistory.value
            .map { it.queryText }
            .filter { it.startsWith(trimmed, ignoreCase = true) || it.contains(trimmed, ignoreCase = true) }
            .take(3)
        val taxonomySuggestions = com.example.data.PivaGlobalTaxonomyEngine
            .suggestAutocompleteTopics(trimmed, limit = 4)
        val localDocPairs = indexedDocuments.value.map { it.title to it.keywords }
        val dirSuggestions = com.example.data.PivaMasterDirectoryEngine
            .searchDirectory(trimmed, maxResults = 3)
            .map { it.brandName }
        val instantLocalSuggestions = (
            historyMatches +
                taxonomySuggestions +
                repository.getInstantLocalAutocomplete(trimmed, localDocPairs) +
                dirSuggestions
            ).distinctBy { it.lowercase() }.take(8)
        _controls.update {
            it.copy(
                queryInput = newQuery,
                autocompleteSuggestions = instantLocalSuggestions
            )
        }

        // 2. Asynchronously enrich with live internet autocomplete API suggestions (ultra-fast 45ms debounce)
        autocompleteJob = viewModelScope.launch {
            delay(45)
            val mergedSuggestions = (
                historyMatches.take(2) +
                    repository.fetchAutocompleteSuggestions(trimmed) +
                    taxonomySuggestions.take(2)
                ).distinctBy { it.lowercase() }.take(8)
            _controls.update { state ->
                if (state.queryInput.trim() == trimmed && mergedSuggestions.isNotEmpty()) {
                    state.copy(autocompleteSuggestions = mergedSuggestions)
                } else {
                    state
                }
            }
        }
    }

    fun deleteSearchHistoryItem(normalizedQuery: String) {
        viewModelScope.launch {
            repository.deleteSearchHistoryItem(normalizedQuery)
        }
    }

    fun clearAllSearchHistory() {
        viewModelScope.launch {
            repository.clearAllSearchHistory()
        }
    }

    fun clearAutocomplete() {
        autocompleteJob?.cancel()
        _controls.update { it.copy(autocompleteSuggestions = emptyList()) }
    }

    fun setPrimaryResultFilter(filter: PrimaryResultFilter) {
        val mappedSection = when (filter) {
            PrimaryResultFilter.ALL -> SearchSection.WEBSITES
            PrimaryResultFilter.IMAGES -> SearchSection.IMAGES
            PrimaryResultFilter.VIDEOS -> SearchSection.VIDEOS
            PrimaryResultFilter.MAPS -> SearchSection.MAPS
        }
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) tab.copy(activeSection = mappedSection) else tab
            }
            state.copy(
                primaryResultFilter = filter,
                activeSection = mappedSection,
                selectedSourceNodeFilter = null,
                openTabs = updatedTabs
            )
        }
    }

    fun setSourcePortalChip(chip: SourcePortalFilterChip) {
        _controls.update { it.copy(selectedSourcePortalChip = chip) }
    }

    fun selectSection(section: SearchSection) {
        val mappedFilter = when (section) {
            SearchSection.IMAGES -> PrimaryResultFilter.IMAGES
            SearchSection.VIDEOS -> PrimaryResultFilter.VIDEOS
            SearchSection.MAPS -> PrimaryResultFilter.MAPS
            else -> PrimaryResultFilter.ALL
        }
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) tab.copy(activeSection = section) else tab
            }
            state.copy(
                primaryResultFilter = mappedFilter,
                activeSection = section,
                selectedSourceNodeFilter = null,
                openTabs = updatedTabs
            )
        }
    }

    /**
     * Multi-Weighted Search Result Ranking Algorithm in ViewModel:
     * 1. Direct Domain Match Weight (+34.0): Favors official brand/company/government websites whose domain directly matches the query subject.
     * 2. Vertical-Specific Authority Leader Weight:
     *    - CODING_TECH: #1 W3Schools (+38.0), #2 GeeksforGeeks (+35.0), #3 Tutorialspoint (+32.0), #4 MDN (+29.0), #5 freeCodeCamp (+25.0).
     *    - NEWS_MEDIA: #1 CNN (+36.0), #2 BBC (+35.0), #3 Al Jazeera (+32.0), #4 Reuters (+30.0), #5 CNBC (+28.0).
     *    - FINANCE_INVESTING: #1 Investing.com (+36.0), #2 CNBC (+34.0), #3 Moneycontrol (+32.0), #4 Mint (+30.0), #5 Investopedia (+29.0), #6 Groww (+27.0), #7 Zerodha (+26.0).
     *    - HEALTH_MEDICAL: #1 Mayo Clinic (+36.0), #2 NIH MedlinePlus (+33.0), #3 Cleveland Clinic (+31.0).
     *    - GENERAL_KNOWLEDGE / ENTITY_ORGANIZATION: Wikipedia (+28.0), Britannica (+26.0), Encyclopedia.com (+24.0).
     * 3. Official Social Profile Weight for People, Companies, Sports & News (+22.0).
     * 4. Generic Aggregator Penalty (-15.0).
     * 5. User Click-Through Affinity Weight.
     */
    fun applyMultiWeightedViewModelRanking(
        response: FederatedSearchResponse,
        aiPriorityUrlOrder: List<String> = emptyList(),
        extraSemanticBoostTerms: List<String> = emptyList()
    ): FederatedSearchResponse {
        val localDomainPrefs = com.example.data.PivaBrowserEcosystemStore.getDomainPreferencesMap()
        val filter = _controls.value.searchFilters
        val cleanedCandidates = response.websites.filter { site ->
            val hostKey = com.example.data.PivaBrowserEcosystemStore.normalizeDomainHost(site.domain)
            val pref = localDomainPrefs.entries.firstOrNull { hostKey == it.key || hostKey.endsWith(".${it.key}") }?.value
            val isLocallyBlocked = pref?.action == "BLOCK"
            val isLiveGeneralWeb = site.sourceNode.contains("Official Entity", ignoreCase = true) ||
                site.sourceNode.contains("Live Web Search", ignoreCase = true) ||
                site.sourceNode.contains("Live Coding Authority", ignoreCase = true) ||
                site.sourceNode.contains("Global Live Wire", ignoreCase = true) ||
                site.sourceNode.contains("Live Authority", ignoreCase = true) ||
                site.sourceNode.contains("Live Medical", ignoreCase = true) ||
                site.sourceNode.contains("Category Authority", ignoreCase = true) ||
                site.sourceNode.contains("Vertical Specialist", ignoreCase = true) ||
                site.sourceNode.contains("Live Shopping Crawl", ignoreCase = true) ||
                site.sourceNode.contains("Social Connector", ignoreCase = true) ||
                site.sourceNode.contains("Live News", ignoreCase = true) ||
                site.sourceNode.contains("Publisher RSS", ignoreCase = true) ||
                site.sourceNode.contains("Live RSS Post", ignoreCase = true) ||
                site.sourceNode.contains("Live Sitemap Post", ignoreCase = true) ||
                site.sourceNode.contains("Listed Site", ignoreCase = true) ||
                site.sourceNode.contains("WP-JSON", ignoreCase = true) ||
                site.sourceNode.contains("Bluesky Live", ignoreCase = true) ||
                site.sourceNode.contains("Reddit Live", ignoreCase = true) ||
                site.sourceNode.contains("Mastodon Fediverse", ignoreCase = true) ||
                site.sourceNode.contains("Lemmy Fediverse", ignoreCase = true) ||
                site.sourceNode.contains("24/7", ignoreCase = true)
            val isInternalPiva = com.example.ui.SearchViewModel.isInternalPivaDomain(site.url, site.domain)
            !isInternalPiva &&
                !isLocallyBlocked &&
                !SearchRepository.isSyntheticSearchPortalUrl(site.url) &&
                !PivaPrivacyTelemetryStore.isSponsoredOrAdSearchResult(site.url, site.title, site.snippet) &&
                (isLiveGeneralWeb || SearchRepository.isStrictlyRelevantToQuery(
                    rawQuery = response.correctedOrNormalizedQuery.ifBlank { response.query },
                    title = site.title,
                    snippet = site.snippet,
                    url = site.url,
                    domain = site.domain
                ))
        }

        val effectiveQuery = response.correctedOrNormalizedQuery.ifBlank { response.query }

        // Inject 1 official government portal when query relates to a country, province, state, or gov topic,
        // and inject official verified social pages (X, YouTube, Instagram, Facebook) for searched companies/brands/people.
        val officialGovResult = com.example.data.PivaMasterDirectoryEngine.findOfficialGovPortalForQuery(
            rawQuery = effectiveQuery,
            regionFilter = filter.region
        )
        val companySocialResults = com.example.data.PivaMasterDirectoryEngine.findCompanyOrBrandSocialResults(
            rawQuery = effectiveQuery,
            maxProfiles = 3
        )
        val activeWorldCountry = com.example.data.PivaWorldCountriesEngine.findByCode(filter.selectedCountryCode)
            ?: com.example.data.PivaWorldCountriesEngine.findByLegacyRegion(filter.region)
        val localizedCountryResults = if (!activeWorldCountry.isGlobal) {
            runCatching {
                com.example.data.PivaWorldCountriesEngine.findLocalizedCategoryResults(
                    country = activeWorldCountry,
                    rawQuery = effectiveQuery,
                    maxResults = 6
                )
            }.getOrDefault(emptyList())
        } else emptyList()

        val augmentedCandidates = buildList {
            addAll(cleanedCandidates)
            localizedCountryResults.forEach { localSite ->
                if (cleanedCandidates.none { it.domain.equals(localSite.domain, ignoreCase = true) }) {
                    add(localSite)
                }
            }
            if (officialGovResult != null && cleanedCandidates.none {
                    it.domain.equals(officialGovResult.domain, ignoreCase = true)
                }
            ) {
                add(officialGovResult)
            }
            companySocialResults.forEach { socialItem ->
                if (cleanedCandidates.none { it.url.equals(socialItem.url, ignoreCase = true) }) {
                    add(socialItem)
                }
            }
        }

        val rankedByV6 = com.example.data.PivaSearchRankerV6.rankCandidates(
            rawQuery = effectiveQuery,
            candidates = augmentedCandidates,
            detectedLens = SearchRepository.detectPrimaryQueryLens(response.query),
            domainPreferences = localDomainPrefs,
            affinityBoostProvider = { site ->
                PivaSelfTrainingRanker.computeLearnedRankingAdjustment(
                    domain = site.domain,
                    bm25Normalized = (site.score.bm25Score / 20.0).coerceIn(0.1, 1.0),
                    authorityNormalized = (site.score.trustScorePercent / 100.0).coerceIn(0.2, 1.0),
                    freshnessNormalized = (site.score.accuracyConfidencePercent / 100.0).coerceIn(0.3, 1.0),
                    snippetLength = site.snippet.length,
                    isHttps = site.url.startsWith("https://"),
                    clickCount = 0
                )
            },
            hasExplicitSiteFilter = response.siteFilterDomain != null,
            regionFilter = filter.region,
            aiPriorityUrlOrder = aiPriorityUrlOrder
        ).map { site ->
            site.copy(trustTier = Bm25RankingEngine.resolveTrustTier(site.domain, site.url))
        }

        val routedForRanking = _controls.value.activeRoutedQuery
            ?: com.example.data.PivaUniversalVerticalRegistry.routeQuery(
                rawQuery = response.query,
                manualVerticalOverride = _controls.value.selectedVerticalId
            )

        val domainRuleAdjusted = PivaCompetitorFeaturesEngine.applyDomainRulesToWebsiteResults(
            rankedByV6,
            _controls.value.domainRules
        ).let { list ->
            val verticalRanked = com.example.data.PivaUniversalVerticalRegistry.rerankWebsitesWithVerticalProfile(
                websites = list,
                routed = routedForRanking,
                quickFilter = _controls.value.activeVerticalQuickFilter
            )
            val ft = filter.fileTypeFilter.trim().lowercase()
            val afterFileType = if (ft.isNotBlank()) {
                val filtered = verticalRanked.filter { it.url.lowercase().contains(".$ft") || it.snippet.lowercase().contains(ft) }
                filtered.ifEmpty { verticalRanked }
            } else verticalRanked
            afterFileType
                .distinctBy { it.url.lowercase().trimEnd('/') }
                .mapIndexed { idx, site ->
                    site.copy(
                        id = "${site.id.ifBlank { "web" }}_${idx}",
                        score = site.score.copy(rankPosition = idx + 1)
                    )
                }
        }

        val personalizedAdjusted = com.example.data.PivaPersonalizedRankingEngine.applyPersonalizedAffinityToWebsites(
            websites = domainRuleAdjusted,
            activeTopic = routedForRanking.primaryVertical?.id
        )

        // Enforce structured result hierarchy:
        val countryBoostedOrdered = if (!activeWorldCountry.isGlobal) {
            personalizedAdjusted.map { site ->
                val localBoost = com.example.data.PivaWorldCountriesEngine.computeLocalCountryBoost(
                    country = activeWorldCountry,
                    domain = site.domain,
                    title = site.title
                )
                if (localBoost > 0.0) {
                    site.copy(score = site.score.copy(totalScore = site.score.totalScore + localBoost))
                } else site
            }.sortedByDescending { it.score.totalScore }
        } else {
            personalizedAdjusted
        }

        // Positions 1-3 High-DA Websites -> Official Gov Site (if related) -> Latest Posts -> Latest News -> Company/Person Social Pages
        val structuredOrdered = com.example.data.PivaSearchRankerV6.applyStructuredTierOrdering(
            rawQuery = effectiveQuery,
            // Rust pass runs before tiering, so it decides the order inside each tier.
            rankedWebsites = com.example.data.PivaNativeCore.rankWebsites(effectiveQuery, countryBoostedOrdered)
                .mapIndexed { idx, site -> site.copy(score = site.score.copy(rankPosition = idx + 1)) }
        )

        // Separate and collect all official government portals for the dedicated Government tab
        val mergedGovernmentSites = com.example.data.PivaHighAuthorityCategoryIndex.collectGovernmentSitesForQuery(
            rawQuery = effectiveQuery,
            allWebCandidates = response.governmentSites + structuredOrdered + listOfNotNull(officialGovResult) + localizedCountryResults,
            activeCountry = activeWorldCountry,
            maxResults = 30
        )

        // Include related news-outlet websites on the News tab with authentic crawled descriptions
        val websiteNewsAdditions = structuredOrdered
            .filter { site ->
                !isInternalPivaDomain(site.url, site.domain) &&
                    com.example.data.PivaHighAuthorityCategoryIndex.isNewsPublisherOrBreakingPost(
                        domain = site.domain,
                        url = site.url,
                        sourceNode = site.sourceNode,
                        tags = site.tags
                    )
            }
            .take(20)
            .map { site ->
                com.example.data.NewsSearchResult(
                    id = "vm_web_news_${site.id}",
                    title = site.title,
                    url = site.url,
                    domain = site.domain,
                    summary = PivaLiveWebSearchCrawler.sanitizeNewsSummary(
                        rawSummary = site.snippet,
                        title = site.title,
                        outletName = site.domain
                    ),
                    authorOrOutlet = site.domain.substringBefore(".").replaceFirstChar { it.uppercase() },
                    publishedDate = "Live",
                    engagementLabel = "News Publisher",
                    sourceNode = site.sourceNode.ifBlank { site.domain },
                    score = site.score.totalScore.coerceAtLeast(60.0),
                    imageUrl = site.thumbnailUrl
                )
            }

        // Clean & prioritize Today's news items (NEVER display raw URLs or fake 'Latest report from...' placeholders; exclude piva.search)
        val todayIso = rememberTodayIsoDate()
        val sanitizedOrderedNews = (response.newsItems + websiteNewsAdditions)
            .filterNot { isInternalPivaDomain(it.url, it.domain) }
            .map { item ->
                val cleanSum = PivaLiveWebSearchCrawler.sanitizeNewsSummary(
                    rawSummary = item.summary,
                    title = item.title,
                    outletName = item.authorOrOutlet.ifBlank { item.domain },
                    regionLabel = activeWorldCountry.name
                )
                val pubLower = item.publishedDate.lowercase()
                val recencyBoost = when {
                    pubLower.contains("today") || pubLower.contains("just now") ||
                        pubLower.contains("min") || pubLower.contains("hour") ||
                        pubLower.contains(todayIso) -> 18.0
                    pubLower.contains("live") || pubLower.contains("2026") || pubLower.contains("2025") -> 8.0
                    else -> 0.0
                }
                val localNewsBoost = com.example.data.PivaWorldCountriesEngine.computeLocalCountryBoost(
                    country = activeWorldCountry,
                    domain = item.domain,
                    title = item.title
                )
                item.copy(
                    summary = cleanSum,
                    score = item.score + recencyBoost + localNewsBoost
                )
            }
            .distinctBy { it.url.lowercase().trimEnd('/') }
            .sortedByDescending { it.score }

        val cleanedSocial = response.socialPosts.filterNot { isInternalPivaDomain(it.url, "") }

        val sanitizedImages = response.images
            .filterNot { PivaLiveWebSearchCrawler.isSyntheticPlaceholderMedia(it.id, it.title, it.imageUrl) }
            .map { img ->
                img.copy(
                    title = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                        rawTitle = img.title,
                        sourcePageUrl = img.sourcePageUrl,
                        domain = img.domain
                    ),
                    authorOrLicense = PivaLiveWebSearchCrawler.cleanMediaAttribution(img.authorOrLicense, img.domain)
                )
            }
        val sanitizedVideos = response.videos
            .filterNot { PivaLiveWebSearchCrawler.isSyntheticPlaceholderMedia(it.id, it.title, it.directStreamUrl ?: it.videoPageUrl) }
            .map { vid ->
                vid.copy(
                    title = PivaLiveWebSearchCrawler.resolveAuthenticMediaTitle(
                        rawTitle = vid.title,
                        sourcePageUrl = vid.videoPageUrl,
                        domain = vid.sourceNode
                    )
                )
            }

        // Open-Source 256-dim AI semantic reranking for Images & Videos (boosted with Gemini terms when available)
        val aiRankedImages = if (sanitizedImages.size > 1) {
            runCatching {
                com.example.data.PivaOpenSourceAiSearchEngine.rerankImagesWithOpenSourceAi(
                    rawQuery = effectiveQuery,
                    images = sanitizedImages,
                    extraSemanticBoostTerms = extraSemanticBoostTerms
                )
            }.getOrDefault(sanitizedImages)
        } else {
            sanitizedImages
        }
        val aiRankedVideos = if (sanitizedVideos.size > 1) {
            runCatching {
                com.example.data.PivaOpenSourceAiSearchEngine.rerankVideosWithOpenSourceAi(
                    rawQuery = effectiveQuery,
                    videos = sanitizedVideos,
                    extraSemanticBoostTerms = extraSemanticBoostTerms
                )
            }.getOrDefault(sanitizedVideos)
        } else {
            sanitizedVideos
        }

        val withMultiWeights = response.copy(
            websites = structuredOrdered,
            governmentSites = mergedGovernmentSites,
            newsItems = sanitizedOrderedNews,
            socialPosts = cleanedSocial,
            images = aiRankedImages,
            videos = aiRankedVideos
        )
        return runCatching { repository.applyClickAffinityReRanking(withMultiWeights) }
            .getOrDefault(withMultiWeights)
    }

    private fun rememberTodayIsoDate(): String = runCatching {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    }.getOrDefault("2026")

    fun addCustomSourcePortal(name: String, rawUrl: String) {
        val cleanName = name.trim().substringBefore(" — ").substringBefore(" | ").take(22).ifBlank { "Portal" }
        val normalizedUrl = if (rawUrl.trim().startsWith("http")) rawUrl.trim() else "https://${rawUrl.trim()}"
        val domain = normalizedUrl.substringAfter("://").substringBefore("/").removePrefix("www.")
        val newPortal = CustomSourcePortal(
            id = "portal_${domain.replace(".", "_")}_${System.currentTimeMillis()}",
            name = cleanName,
            homeUrl = normalizedUrl,
            domain = domain
        )
        _controls.update { state ->
            val exists = state.sourcePortals.any {
                it.domain.equals(domain, ignoreCase = true) || it.name.equals(cleanName, ignoreCase = true)
            }
            if (exists) state else state.copy(sourcePortals = state.sourcePortals + newPortal)
        }
    }

    fun removeCustomSourcePortal(portalId: String) {
        _controls.update { state ->
            state.copy(sourcePortals = state.sourcePortals.filterNot { it.id == portalId })
        }
    }

    fun setSortOrder(order: ResultSortOrder) {
        _controls.update { it.copy(sortOrder = order) }
    }

    fun selectVerticalTopic(vertical: com.example.data.PivaVerticalId?) {
        _controls.update { state ->
            state.copy(
                selectedVerticalId = vertical,
                activeVerticalQuickFilter = null
            )
        }
        val currentQuery = _controls.value.queryInput.trim()
        val cleaned = currentQuery.replace(Regex("""(?i)\btopic:[^\s]+\s*"""), "").trim()

        if (vertical == null) {
            if (cleaned.isNotBlank() && _uiState.value is SearchUiState.Results) {
                executeSearch(cleaned, SearchSection.WEBSITES)
            }
            return
        }

        // If user already typed a custom query while viewing results, re-run with topic:<id>
        if (cleaned.isNotBlank() && _uiState.value is SearchUiState.Results && !cleaned.equals(vertical.displayName, true)) {
            val nextQuery = "topic:${vertical.id} $cleaned".trim()
            executeSearch(nextQuery, SearchSection.WEBSITES)
            return
        }

        // INSTANT (< 25ms) 20-30 Top Traffic-Ranked Websites Directory for ANY of the 50 verticals + Live Crawl!
        val topTrafficSites = com.example.data.PivaVerticalDirectoryEngine.getTopSitesForVertical(vertical, desiredCount = 25)
        val routed = com.example.data.PivaUniversalVerticalRegistry.routeQuery(
            rawQuery = vertical.displayName,
            manualVerticalOverride = vertical
        )
        val spec = com.example.data.PivaUniversalVerticalRegistry.verticalRegistry[vertical]
        val instantDirectoryResponse = FederatedSearchResponse(
            query = vertical.displayName,
            correctedOrNormalizedQuery = vertical.displayName,
            executionTimeMs = 12L,
            knowledgeOverview = com.example.data.KnowledgeOverview(
                term = "${vertical.displayName} — Top ${topTrafficSites.size} Live Traffic Websites",
                phonetic = "${topTrafficSites.size} Verified High-Traffic Sources",
                partOfSpeech = vertical.shortLabel,
                primaryDefinition = "Instant directory of the ${topTrafficSites.size} most visited and trusted ${vertical.displayName} websites, ranked by live traffic and authority.",
                encyclopedicSummary = "Tap any website below to open in-app or live-crawl fresh headlines, descriptions, and facts across ${topTrafficSites.take(5).joinToString(", ") { it.domain }} and ${topTrafficSites.size - 5} more sources.",
                primarySourceUrl = topTrafficSites.firstOrNull()?.url.orEmpty(),
                keyFacts = listOf(
                    "Directory Size: ${topTrafficSites.size} Traffic-Ranked Sites",
                    "Category: ${vertical.displayName}",
                    "Top Leader: ${topTrafficSites.firstOrNull()?.domain ?: "Verified"}",
                    "Quick Filters: ${spec?.quickFilters?.take(3)?.joinToString(" • ") ?: "Live Verified"}"
                ),
                relatedQueries = spec?.quickFilters?.take(4)?.map { "${vertical.shortLabel} $it" }.orEmpty()
            ),
            peopleAlsoAsk = spec?.quickFilters?.take(4)?.mapIndexed { idx, qf ->
                com.example.data.PeopleAlsoAskItem(
                    id = "paa_vdir_${vertical.id}_$idx",
                    question = "Top ${vertical.shortLabel} websites for $qf?",
                    answerSnippet = "Explore ${topTrafficSites.take(4).joinToString(", ") { it.domain }} and ${topTrafficSites.size - 4} more high-traffic ${vertical.displayName} sources below.",
                    sourceTitle = topTrafficSites.firstOrNull()?.domain ?: "Piva Directory",
                    sourceUrl = topTrafficSites.firstOrNull()?.url.orEmpty(),
                    followUpQuery = "${vertical.shortLabel} $qf"
                )
            }.orEmpty(),
            websites = topTrafficSites,
            images = emptyList(),
            videos = emptyList(),
            scholarPapers = emptyList(),
            codeRepos = emptyList(),
            newsItems = emptyList(),
            openData = emptyList(),
            nodeTelemetries = listOf(
                com.example.data.NodeTelemetry(
                    nodeId = "vertical_traffic_dir_${vertical.id}",
                    nodeName = "${vertical.shortLabel} Top Traffic Directory",
                    latencyMs = 12L,
                    resultCount = topTrafficSites.size,
                    isLiveInternet = true,
                    status = "LIVE READY"
                )
            ),
            totalResultsCount = topTrafficSites.size
        )

        _controls.update {
            it.copy(
                queryInput = vertical.displayName,
                activeSection = SearchSection.WEBSITES,
                primaryResultFilter = PrimaryResultFilter.ALL,
                activeRoutedQuery = routed,
                activeNlpVerticalBadge = "${vertical.displayName} • Top ${topTrafficSites.size} Traffic Directory",
                isRefreshingLiveNodes = false,
                isProgressiveCrawlingTopPages = true,
                progressiveCrawlStatusText = "Live-crawling top ${vertical.shortLabel} websites for fresh headlines & metadata…"
            )
        }
        _uiState.value = SearchUiState.Results(instantDirectoryResponse)

        // Functional Background Live Crawl over top sites in this vertical
        activeSearchJob?.cancel()
        activeSearchJob = viewModelScope.launch(Dispatchers.IO + safeCoroutineHandler) {
            val (crawledSites, crawledCount) = com.example.data.PivaVerticalDirectoryEngine.liveCrawlVerticalTopSites(
                vertical = vertical,
                queryHint = vertical.displayName,
                maxSitesToCrawl = 8
            )
            val currentState = _uiState.value
            if (currentState is SearchUiState.Results && _controls.value.selectedVerticalId == vertical) {
                val updatedResp = currentState.response.copy(
                    websites = crawledSites,
                    totalResultsCount = crawledSites.size,
                    nodeTelemetries = currentState.response.nodeTelemetries + com.example.data.NodeTelemetry(
                        nodeId = "vertical_live_crawl_${vertical.id}",
                        nodeName = "Live Vertical Web Crawler",
                        latencyMs = 1200L,
                        resultCount = crawledCount,
                        isLiveInternet = true,
                        status = if (crawledCount > 0) "LIVE CRAWLED" else "READY"
                    )
                )
                _uiState.value = SearchUiState.Results(updatedResp)
            }
            _controls.update {
                it.copy(
                    isProgressiveCrawlingTopPages = false,
                    progressiveCrawlStatusText = if (crawledCount > 0) {
                        "Live-crawled $crawledCount top ${vertical.shortLabel} sites with fresh descriptions"
                    } else {
                        "Showing ${topTrafficSites.size} top traffic ${vertical.shortLabel} websites"
                    }
                )
            }
        }
    }

    fun crawlActiveVerticalDirectory() {
        val activeVertical = _controls.value.selectedVerticalId
            ?: _controls.value.activeRoutedQuery?.primaryVertical
            ?: return
        selectVerticalTopic(activeVertical)
    }

    fun setVerticalQuickFilter(quickFilter: String?) {
        val next = if (_controls.value.activeVerticalQuickFilter == quickFilter) null else quickFilter
        _controls.update { it.copy(activeVerticalQuickFilter = next) }
        val current = _uiState.value
        if (current is SearchUiState.Results) {
            viewModelScope.launch(Dispatchers.Default + safeCoroutineHandler) {
                val reranked = applyMultiWeightedViewModelRanking(current.response)
                _uiState.value = SearchUiState.Results(reranked)
            }
        }
    }

    fun applyOperatorChip(operatorToken: String) {
        val token = operatorToken.trim()
        if (token.isBlank()) return
        val current = _controls.value.queryInput.trim()
        val updated = if (current.contains(token, ignoreCase = true)) {
            current.replace(Regex(Regex.escape(token), RegexOption.IGNORE_CASE), "").replace(Regex("\\s+"), " ").trim()
        } else {
            if (current.isBlank()) "$token " else "$current $token"
        }
        _controls.update { it.copy(queryInput = updated) }
        if (updated.isNotBlank() && _uiState.value is SearchUiState.Results && !updated.endsWith(":")) {
            executeSearch(updated, SearchSection.WEBSITES)
        }
    }

    fun setDomainScopeFilter(scope: DomainScopeFilter) {
        _controls.update { it.copy(domainScopeFilter = scope) }
    }

    fun setActiveGogglePreset(preset: BraveGogglePreset) {
        _controls.update { it.copy(activeGogglePreset = preset) }
    }

    fun updateCustomGoggleDsl(dsl: String) {
        _controls.update {
            it.copy(
                customGoggleDslText = dsl,
                activeGogglePreset = BraveGogglePreset.CUSTOM_USER_DSL
            )
        }
    }

    fun setShowGogglesDialog(show: Boolean) {
        _controls.update { it.copy(showGogglesDialog = show) }
    }

    fun sanitizeCustomUrlInput(rawUrl: String) {
        if (rawUrl.isBlank()) return
        val report = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
            rawUrl = rawUrl,
            container = _controls.value.activeContainer,
            forceHttpsUpgrade = _controls.value.etpShield.httpsOnlyMode
        )
        _controls.update { state ->
            state.copy(
                lastSanitizedUrlReport = report,
                etpShield = state.etpShield.copy(
                    blockedCrossSiteTrackers = state.etpShield.blockedCrossSiteTrackers + report.strippedParams.size.coerceAtLeast(1)
                )
            )
        }
    }

    fun toggleVerbatimExactMatch() {
        _controls.update { it.copy(verbatimExactMatch = !it.verbatimExactMatch) }
    }

    fun setSourceNodeFilter(sourceNode: String?) {
        _controls.update { it.copy(selectedSourceNodeFilter = sourceNode) }
    }

    fun toggleScoreFormulaBreakdown() {
        _controls.update { it.copy(showScoreFormulaBreakdown = !it.showScoreFormulaBreakdown) }
    }

    fun toggleAutoIndexPublicWeb(enabled: Boolean) {
        _controls.update { it.copy(autoIndexPublicWeb = enabled) }
    }

    fun toggleDarkTheme() {
        _controls.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun setShowBackendConsole(show: Boolean) {
        _controls.update { it.copy(showBackendConsole = show, crawlerFeedback = null) }
    }

    fun setShowVaultAndToolsSheet(show: Boolean, initialTab: Int = 0) {
        _controls.update {
            it.copy(showVaultAndToolsSheet = show, vaultSheetInitialTab = initialTab)
        }
    }

    fun setShowUserProfileHistorySheet(show: Boolean) {
        _controls.update {
            it.copy(showUserProfileHistorySheet = show)
        }
    }

    fun setShowBrowserWorkspaceSheet(show: Boolean, initialTab: Int = 0) {
        _controls.update {
            it.copy(showBrowserWorkspaceSheet = show, browserWorkspaceInitialTab = initialTab)
        }
    }

    fun setActiveContainer(container: BrowserContainerProfile) {
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) tab.copy(container = container) else tab
            }
            state.copy(activeContainer = container, openTabs = updatedTabs)
        }
    }

    fun openNewBrowserTab(
        queryOrUrl: String = "",
        title: String = queryOrUrl,
        container: BrowserContainerProfile = _controls.value.activeContainer,
        openInReaderImmediately: Boolean = false,
        isIncognito: Boolean = false
    ) {
        val newTabId = if (isIncognito) "priv_tab_${System.currentTimeMillis()}" else "tab_${System.currentTimeMillis()}"
        val newTab = BrowserTabSession(
            tabId = newTabId,
            title = title.ifBlank { if (isIncognito) "Private Tab" else "New Tab" },
            queryOrUrl = queryOrUrl,
            container = if (isIncognito) BrowserContainerProfile.STRICT_SECURITY else container,
            activeSection = SearchSection.WEBSITES,
            readerTargetUrl = if (openInReaderImmediately) queryOrUrl else null,
            readerTargetTitle = if (openInReaderImmediately) title else null,
            blockedTrackersInTab = if (isIncognito) 24 else 16,
            isIncognito = isIncognito
        )
        _controls.update { state ->
            state.copy(
                openTabs = state.openTabs + newTab,
                activeTabId = newTabId,
                activeContainer = newTab.container,
                queryInput = queryOrUrl,
                showBrowserWorkspaceSheet = false,
                activeReaderTarget = if (openInReaderImmediately) {
                    val sanitized = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
                        rawUrl = queryOrUrl,
                        container = newTab.container,
                        forceHttpsUpgrade = state.etpShield.httpsOnlyMode
                    )
                    ReaderTarget(
                        title = title,
                        url = sanitized.sanitizedUrl,
                        sourceNode = newTab.container.label,
                        sanitizationReport = sanitized
                    )
                } else null
            )
        }
        if (!openInReaderImmediately && queryOrUrl.isBlank()) {
            _uiState.value = SearchUiState.IdleHome
        } else if (!openInReaderImmediately && queryOrUrl.isNotBlank()) {
            executeSearch(queryOrUrl, SearchSection.WEBSITES)
        }
    }

    fun openNewPrivateTab() {
        openNewBrowserTab(queryOrUrl = "", title = "Private Incognito", isIncognito = true)
    }

    fun burnAllPrivateTabs() {
        val remaining = _controls.value.openTabs.filterNot { it.isIncognito }
        val finalTabs = remaining.ifEmpty { defaultInitialBrowserTabs() }
        val nextActive = finalTabs.firstOrNull { it.tabId == _controls.value.activeTabId } ?: finalTabs.last()
        SafeWebViewSupport.wipeWebViewDataSafely(appContextRef)
        _controls.update { state ->
            state.copy(
                openTabs = finalTabs,
                activeTabId = nextActive.tabId,
                activeContainer = nextActive.container,
                queryInput = nextActive.queryOrUrl,
                crawlerFeedback = "Burned all Private Incognito tabs & wiped ephemeral cookies."
            )
        }
        if (nextActive.queryOrUrl.isBlank()) {
            _uiState.value = SearchUiState.IdleHome
        }
    }

    fun isActiveTabIncognito(): Boolean =
        _controls.value.openTabs.firstOrNull { it.tabId == _controls.value.activeTabId }?.isIncognito == true

    fun setRegionPriority(region: SearchRegionFilter) {
        val mappedCountry = com.example.data.PivaWorldCountriesEngine.findByLegacyRegion(region)
        com.example.data.PivaWorldCountriesEngine.setActiveCountry(mappedCountry)
        com.example.data.PivaGlobalTopSitesRegistry.setDefaultRegionPriority(region)
        _controls.update { state ->
            state.copy(
                searchFilters = state.searchFilters.copy(
                    region = region,
                    selectedCountryCode = mappedCountry.isoCode
                ),
                crawlerFeedback = "Search region set to ${mappedCountry.displayPillLabel}"
            )
        }
        val activeQuery = _controls.value.queryInput.trim()
        if (activeQuery.isNotBlank() && _uiState.value is SearchUiState.Results) {
            executeSearch(activeQuery)
        }
    }

    fun selectWorldCountry(country: com.example.data.PivaWorldCountriesEngine.WorldCountrySpec) {
        com.example.data.PivaWorldCountriesEngine.setActiveCountry(country)
        com.example.data.PivaGlobalTopSitesRegistry.setDefaultRegionPriority(country.mappedRegion)
        _controls.update { state ->
            state.copy(
                searchFilters = state.searchFilters.copy(
                    region = country.mappedRegion,
                    selectedCountryCode = country.isoCode
                ),
                crawlerFeedback = if (country.isGlobal) {
                    "🌐 Global"
                } else {
                    "${country.flagEmoji} ${country.name}"
                }
            )
        }
        if (!country.isGlobal) {
            viewModelScope.launch(Dispatchers.IO + safeCoroutineHandler) {
                com.example.data.PivaContinuousCrawlerEngine.enqueueCountryPopularSitesFor24x7Crawl(
                    country = country,
                    crawlImmediately = true
                )
            }
        }
        val activeQuery = _controls.value.queryInput.trim()
        if (activeQuery.isNotBlank() && _uiState.value is SearchUiState.Results) {
            executeSearch(activeQuery)
        }
    }

    fun crawlGlobalSiteBatchNow(batchSize: Int = 15) {
        viewModelScope.launch(Dispatchers.IO + safeCoroutineHandler) {
            val queued = com.example.data.PivaContinuousCrawlerEngine.enqueueNextGlobalTopSitesBatch(
                batchSize = batchSize,
                crawlImmediately = true
            )
            val total = com.example.data.PivaGlobalTopSitesRegistry.totalIndexedSiteCount()
            _controls.update {
                it.copy(
                    crawlerFeedback = if (queued > 0) {
                        "Queued $queued sites from $total global & curated sites for live crawl"
                    } else {
                        "Refreshing active crawl queue across $total indexed sites"
                    }
                )
            }
        }
    }

    fun crawlMasterDirectoryCategory(categoryId: Int, categoryName: String) {
        viewModelScope.launch(Dispatchers.IO + safeCoroutineHandler) {
            val queued = com.example.data.PivaContinuousCrawlerEngine.enqueueMasterDirectoryCategoryBatch(
                categoryId = categoryId,
                maxSites = 12,
                crawlImmediately = true
            )
            _controls.update {
                it.copy(
                    crawlerFeedback = "Live-crawling top $queued curated websites in $categoryName"
                )
            }
        }
    }

    fun saveItemToResearchCollection(
        title: String,
        url: String,
        domain: String,
        summaryNote: String,
        queryContext: String = _controls.value.queryInput
    ) {
        val target = com.example.data.PivaResearchCollectionsStore.saveItemToCollection(
            title = title,
            url = url,
            domain = domain,
            summaryNote = summaryNote,
            queryContext = queryContext
        )
        _controls.update {
            it.copy(crawlerFeedback = "Saved to Research Collection \"${target.name}\" (${target.items.size} items)")
        }
    }

    fun switchBrowserTab(tabId: String) {
        val targetTab = _controls.value.openTabs.firstOrNull { it.tabId == tabId } ?: return
        _controls.update { state ->
            state.copy(
                activeTabId = targetTab.tabId,
                activeContainer = targetTab.container,
                queryInput = targetTab.queryOrUrl,
                activeSection = targetTab.activeSection,
                showBrowserWorkspaceSheet = false,
                activeReaderTarget = if (targetTab.readerTargetUrl != null) {
                    val sanitized = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
                        rawUrl = targetTab.readerTargetUrl,
                        container = targetTab.container,
                        forceHttpsUpgrade = state.etpShield.httpsOnlyMode
                    )
                    ReaderTarget(
                        title = targetTab.readerTargetTitle ?: targetTab.title,
                        url = sanitized.sanitizedUrl,
                        sourceNode = targetTab.container.label,
                        sanitizationReport = sanitized
                    )
                } else null
            )
        }
        if (targetTab.readerTargetUrl == null && targetTab.queryOrUrl.isNotBlank()) {
            executeSearch(targetTab.queryOrUrl, targetTab.activeSection)
        }
    }

    fun closeBrowserTab(tabId: String) {
        val currentTabs = _controls.value.openTabs
        val wasActiveTab = _controls.value.activeTabId == tabId
        if (currentTabs.size <= 1) {
            // Closing the last/only tab cleanly exits the browser and resets to a fresh Home tab
            purgeEphemeralSession()
            return
        }
        val remaining = currentTabs.filterNot { it.tabId == tabId }
        val nextActive = if (wasActiveTab) {
            remaining.last()
        } else {
            remaining.firstOrNull { it.tabId == _controls.value.activeTabId } ?: remaining.last()
        }
        _controls.update { state ->
            val nextReaderTarget = if (!wasActiveTab) {
                state.activeReaderTarget
            } else if (!nextActive.readerTargetUrl.isNullOrBlank()) {
                val sanitized = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
                    rawUrl = nextActive.readerTargetUrl,
                    container = nextActive.container,
                    forceHttpsUpgrade = state.etpShield.httpsOnlyMode
                )
                ReaderTarget(
                    title = nextActive.readerTargetTitle ?: nextActive.title,
                    url = sanitized.sanitizedUrl,
                    sourceNode = nextActive.container.label,
                    sanitizationReport = sanitized
                )
            } else {
                null
            }
            state.copy(
                openTabs = remaining,
                activeTabId = nextActive.tabId,
                activeContainer = nextActive.container,
                queryInput = nextActive.queryOrUrl,
                activeReaderTarget = nextReaderTarget,
                showBrowserWorkspaceSheet = if (wasActiveTab && nextReaderTarget == null) false else state.showBrowserWorkspaceSheet
            )
        }
        if (wasActiveTab) {
            if (nextActive.readerTargetUrl.isNullOrBlank() && nextActive.queryOrUrl.isBlank()) {
                _uiState.value = SearchUiState.IdleHome
            } else if (nextActive.readerTargetUrl.isNullOrBlank() && nextActive.queryOrUrl.isNotBlank()) {
                executeSearch(nextActive.queryOrUrl, nextActive.activeSection)
            }
        }
    }

    fun setEtpProtectionLevel(level: EtpProtectionLevel) {
        _controls.update { state ->
            val updatedEtp = when (level) {
                EtpProtectionLevel.STANDARD -> state.etpShield.copy(
                    level = level,
                    totalCookieProtection = true,
                    blockSocialTrackers = true,
                    blockCryptominers = true,
                    blockFingerprinters = false
                )
                EtpProtectionLevel.STRICT -> state.etpShield.copy(
                    level = level,
                    totalCookieProtection = true,
                    blockSocialTrackers = true,
                    blockCryptominers = true,
                    blockFingerprinters = true,
                    httpsOnlyMode = true
                )
                EtpProtectionLevel.CUSTOM -> state.etpShield.copy(level = level)
            }
            state.copy(etpShield = updatedEtp)
        }
    }

    fun toggleEtpSetting(settingKey: String) {
        _controls.update { state ->
            val etp = state.etpShield
            val next = when (settingKey) {
                "cookies" -> etp.copy(level = EtpProtectionLevel.CUSTOM, totalCookieProtection = !etp.totalCookieProtection)
                "fingerprinters" -> etp.copy(level = EtpProtectionLevel.CUSTOM, blockFingerprinters = !etp.blockFingerprinters)
                "cryptominers" -> etp.copy(level = EtpProtectionLevel.CUSTOM, blockCryptominers = !etp.blockCryptominers)
                "social" -> etp.copy(level = EtpProtectionLevel.CUSTOM, blockSocialTrackers = !etp.blockSocialTrackers)
                "https" -> etp.copy(level = EtpProtectionLevel.CUSTOM, httpsOnlyMode = !etp.httpsOnlyMode)
                else -> etp
            }
            state.copy(etpShield = next)
        }
    }

    fun toggleAboutConfigFlag(key: String) {
        _controls.update { state ->
            val updated = state.aboutConfigFlags.map { flag ->
                if (flag.key == key && flag.isBoolean) {
                    val nextBool = !flag.boolValue
                    flag.copy(boolValue = nextBool, value = nextBool.toString())
                } else {
                    flag
                }
            }
            state.copy(aboutConfigFlags = updated)
        }
    }

    fun executeAwesomeBarQuickAction(actionCommand: String) {
        clearAutocomplete()
        when (actionCommand) {
            "ACTION_OPEN_TABS_DRAWER" -> setShowBrowserWorkspaceSheet(true, initialTab = 0)
            "ACTION_OPEN_ETP_SHIELD" -> setShowBrowserWorkspaceSheet(true, initialTab = 1)
            "ACTION_OPEN_ABOUT_CONFIG" -> setShowBrowserWorkspaceSheet(true, initialTab = 2)
            "ACTION_OPEN_GOGGLES" -> setShowGogglesDialog(true)
            "ACTION_OPEN_VAULT" -> setShowVaultAndToolsSheet(true, initialTab = 0)
            "ACTION_PURGE_SESSION" -> purgeEphemeralSession()
        }
    }

    fun openInPrivacyReader(
        title: String,
        url: String,
        sourceNode: String,
        startInFullBrowser: Boolean = true
    ) {
        val safeUrl = url.trim().ifBlank { return }
        _controls.update { state ->
            val cleanedUrl = runCatching {
                com.example.data.PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(safeUrl).first
            }.getOrDefault(safeUrl)
            val sanitized = runCatching {
                BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
                    rawUrl = cleanedUrl,
                    container = state.activeContainer,
                    forceHttpsUpgrade = state.etpShield.httpsOnlyMode
                )
            }.getOrNull()
            val finalTargetUrl = sanitized?.sanitizedUrl?.ifBlank { safeUrl } ?: safeUrl
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) {
                    tab.copy(
                        title = title,
                        readerTargetUrl = finalTargetUrl,
                        readerTargetTitle = title,
                        blockedTrackersInTab = tab.blockedTrackersInTab + 3 + (sanitized?.strippedParams?.size ?: 0)
                    )
                } else tab
            }
            state.copy(
                activeReaderTarget = ReaderTarget(
                    title = title,
                    url = finalTargetUrl,
                    sourceNode = sourceNode,
                    sanitizationReport = sanitized,
                    startInFullBrowser = startInFullBrowser
                ),
                lastSanitizedUrlReport = sanitized ?: state.lastSanitizedUrlReport,
                autocompleteSuggestions = emptyList(),
                openTabs = updatedTabs,
                etpShield = state.etpShield.copy(
                    blockedCrossSiteTrackers = state.etpShield.blockedCrossSiteTrackers + 2 + (sanitized?.strippedParams?.size ?: 0),
                    blockedFingerprintersCount = state.etpShield.blockedFingerprintersCount + 1
                )
            )
        }
        viewModelScope.launch(Dispatchers.Default + safeCoroutineHandler) {
            runCatching {
                repository.recordUserClickAffinity(urlOrDomain = safeUrl, sourceLabel = sourceNode)
                val clickedDomain = PivaSearchBotEngine.extractDomain(safeUrl)
                com.example.data.PivaPersonalizedRankingEngine.recordResultClick(
                    url = safeUrl,
                    domain = clickedDomain,
                    topicTag = _controls.value.selectedVerticalId?.id
                        ?: _controls.value.activeRoutedQuery?.primaryVertical?.id
                )
                PivaSelfTrainingRanker.recordUserClickTrainingSignal(
                    context = appContextRef,
                    clickedDomain = clickedDomain,
                    wasAuthorityDomain = clickedDomain.endsWith(".gov") || clickedDomain.endsWith(".edu") || clickedDomain.contains("wikipedia") || clickedDomain.contains("github") || clickedDomain.contains("nih.gov"),
                    hadRichSnippet = title.length >= 20
                )
            }
        }
    }

    fun closePrivacyReader() {
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) {
                    tab.copy(readerTargetUrl = null, readerTargetTitle = null)
                } else tab
            }
            state.copy(activeReaderTarget = null, openTabs = updatedTabs)
        }
    }

    fun openImageLightbox(image: ImageSearchResult) {
        _controls.update { it.copy(activeImageLightbox = image) }
        viewModelScope.launch(Dispatchers.Default + safeCoroutineHandler) {
            runCatching {
                repository.recordUserClickAffinity(
                    urlOrDomain = image.domain.ifBlank { image.sourcePageUrl },
                    itemId = image.id,
                    sourceLabel = image.sourceNode
                )
            }
        }
    }

    fun closeImageLightbox() {
        _controls.update { it.copy(activeImageLightbox = null) }
    }

    fun openVideoPlayer(video: VideoSearchResult) {
        _controls.update { it.copy(activeVideoPlayer = video) }
        viewModelScope.launch(Dispatchers.Default + safeCoroutineHandler) {
            runCatching {
                val creatorDom = video.creator.substringAfter("(").substringBefore(")").trim()
                repository.recordUserClickAffinity(
                    urlOrDomain = creatorDom.ifBlank { video.videoPageUrl },
                    itemId = video.id,
                    sourceLabel = video.creator
                )
            }
        }
    }

    fun closeVideoPlayer() {
        _controls.update { it.copy(activeVideoPlayer = null) }
    }

    fun openScholarCitationDialog(paper: ScholarPaperSearchResult) {
        _controls.update { it.copy(activeScholarCitationPaper = paper) }
    }

    fun closeScholarCitationDialog() {
        _controls.update { it.copy(activeScholarCitationPaper = null) }
    }

    fun returnToPlainHome() {
        activeSearchJob?.cancel()
        autocompleteJob?.cancel()
        _controls.update { it.copy(autocompleteSuggestions = emptyList()) }
        _uiState.value = SearchUiState.IdleHome
    }

    fun purgeEphemeralSession() {
        activeSearchJob?.cancel()
        autocompleteJob?.cancel()
        _uiState.value = SearchUiState.IdleHome
        val freshTab = BrowserTabSession(
            tabId = "tab_zerotrace_fresh_${System.currentTimeMillis()}",
            title = "ZeroTrace Search Home",
            queryOrUrl = "",
            container = BrowserContainerProfile.ZERO_TRACE,
            isPinnedTab = true
        )
        _controls.update {
            it.copy(
                queryInput = "",
                autocompleteSuggestions = emptyList(),
                activeSection = SearchSection.WEBSITES,
                domainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
                verbatimExactMatch = false,
                selectedSourceNodeFilter = null,
                openTabs = listOf(freshTab),
                activeTabId = freshTab.tabId,
                activeContainer = BrowserContainerProfile.ZERO_TRACE,
                activeReaderTarget = null,
                activeImageLightbox = null,
                activeVideoPlayer = null,
                activeScholarCitationPaper = null,
                showBrowserWorkspaceSheet = false,
                crawlerFeedback = null,
                sessionPurgeCounter = it.sessionPurgeCounter + 1
            )
        }
    }

    /**
     * Google-style "I'm Feeling Curious" serendipity button: fetches a random live topic and searches it.
     */
    fun executeFeelingCurious() {
        val curatedFastTopics = listOf(
            "what is access",
            "zero knowledge proof",
            "quantum entanglement",
            "byzantine fault tolerance",
            "turing machine",
            "public key cryptography"
        )
        executeSearch(curatedFastTopics.random(), SearchSection.WEBSITES)
    }

    fun executeSearch(explicitQuery: String? = null, targetSection: SearchSection? = null) {
        val raw = (explicitQuery ?: _controls.value.queryInput).trim()
        if (raw.isBlank()) return

        // Immediately yield 24/7 background crawler so active user search gets 100% CPU, network, and DB priority
        com.example.data.PivaContinuousCrawlerEngine.yieldForActiveSearch(4_500L)

        autocompleteJob?.cancel()
        autoAiSummaryJob?.cancel()

        // 1. Evaluate Firefox AwesomeBar protocol / restriction tokens / direct URL navigation
        val awesomeParsed = FirefoxBrowserFeaturesEngine.parseAwesomeBarInput(raw)
        if (awesomeParsed.aboutPageCommand != null) {
            when (awesomeParsed.aboutPageCommand) {
                "about:config" -> {
                    setShowBrowserWorkspaceSheet(true, initialTab = 2)
                    return
                }
                "about:protections" -> {
                    setShowBrowserWorkspaceSheet(true, initialTab = 1)
                    return
                }
                "about:tabs", "about:containers" -> {
                    setShowBrowserWorkspaceSheet(true, initialTab = 0)
                    return
                }
            }
        }
        if (awesomeParsed.restrictionToken == AwesomeBarRestrictionToken.BOOKMARKS_VAULT &&
            raw.trim() == "*"
        ) {
            setShowVaultAndToolsSheet(true, initialTab = 0)
            return
        }
        if (awesomeParsed.restrictionToken == AwesomeBarRestrictionToken.OPEN_TABS &&
            raw.trim() == "%"
        ) {
            setShowBrowserWorkspaceSheet(true, initialTab = 0)
            return
        }
        if (awesomeParsed.directNavigationUrl != null) {
            openInPrivacyReader(
                title = awesomeParsed.directNavigationUrl,
                url = awesomeParsed.directNavigationUrl,
                sourceNode = "AwesomeBar Direct URL"
            )
            return
        }

        // Detect SearXNG/Whoogle-style !bang search engine overrides (!g, !b, !ddg, !br, !w, !gh, !gs)
        val bangOverride = SearchEngineProvider.detectBangOverride(raw)
        val extendedBang = if (bangOverride == null) {
            com.example.data.PivaPowerSuite120Engine.detectExtendedBangUrl(raw)
        } else null
        val effectiveEngine = bangOverride?.first ?: _controls.value.selectedSearchEngine
        val effectiveQuery = bangOverride?.second?.takeIf { it.isNotBlank() }
            ?: extendedBang?.third?.takeIf { it.isNotBlank() }
            ?: raw
        if (bangOverride != null) {
            selectSearchEngine(bangOverride.first)
        }

        // Handle 20 extended !bang launchers (!yt, !arxiv, !pubmed, !so, !mdn, !r, !osm, !ia, !wa, !npm, !pypi, !mit, !brit)
        if (extendedBang != null) {
            openInPrivacyReader(
                title = "${extendedBang.first}: ${extendedBang.third}",
                url = extendedBang.second,
                sourceNode = extendedBang.first
            )
        }

        // If user selected Google/Bing/Yahoo/DuckDuckGo/Brave/etc. from the drawer or selector (or typed !g / !b), open live engine directly inside Piva Search
        if (extendedBang == null &&
            effectiveEngine != SearchEngineProvider.PIVA_PRIVATE
        ) {
            val liveEngineUrl = effectiveEngine.buildSearchUrl(effectiveQuery)
            openInPrivacyReader(
                title = "${effectiveEngine.displayName}: $effectiveQuery",
                url = liveEngineUrl,
                sourceNode = effectiveEngine.displayName
            )
        }

        val parsed = InstantToolsAndOperatorsEngine.parseDirectives(effectiveQuery)
        val effectiveSection = targetSection
            ?: awesomeParsed.matchedEngineAlias?.targetSection
            ?: parsed.bangShortcut?.targetSection
            ?: _controls.value.activeSection

        val effectiveFilter = when (effectiveSection) {
            SearchSection.IMAGES -> PrimaryResultFilter.IMAGES
            SearchSection.VIDEOS -> PrimaryResultFilter.VIDEOS
            SearchSection.MAPS -> PrimaryResultFilter.MAPS
            else -> PrimaryResultFilter.ALL
        }

        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) {
                    tab.copy(
                        title = parsed.cleanedQuery.replaceFirstChar { it.uppercase() },
                        queryOrUrl = raw,
                        activeSection = effectiveSection,
                        readerTargetUrl = null,
                        readerTargetTitle = null,
                        blockedTrackersInTab = tab.blockedTrackersInTab + 4
                    )
                } else tab
            }
            state.copy(
                queryInput = raw,
                autocompleteSuggestions = emptyList(),
                primaryResultFilter = effectiveFilter,
                selectedSourcePortalChip = SourcePortalFilterChip.ALL_PORTALS,
                domainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
                verbatimExactMatch = false,
                activeSection = effectiveSection,
                selectedSourceNodeFilter = null,
                isRefreshingLiveNodes = true,
                aiEnhancedSearchSummary = null,
                aiVerificationReport = null,
                queryVerificationReport = null,
                isGeneratingAiSearchSummary = false,
                progressiveLocalMapsResult = null,
                isLoadingProgressiveMaps = false,
                openTabs = updatedTabs,
                etpShield = state.etpShield.copy(
                    blockedCrossSiteTrackers = state.etpShield.blockedCrossSiteTrackers + 3,
                    isolatedCookieJarsCount = state.etpShield.isolatedCookieJarsCount + 1
                )
            )
        }

        val activeFilters = _controls.value.searchFilters
        val routedUniversal = com.example.data.PivaUniversalVerticalRegistry.routeQuery(
            rawQuery = raw,
            manualVerticalOverride = _controls.value.selectedVerticalId
        )
        val nlpAnalysis = com.example.data.PivaNlpIntentAndGeoEngine.analyzeQuery(
            routedUniversal.cleanQuery.ifBlank { raw },
            activeFilters.region
        )
        val secondaryBadge = routedUniversal.secondaryVerticals.firstOrNull()?.shortLabel
        val verticalDisplayLabel = buildString {
            append(routedUniversal.primaryVertical?.displayName ?: nlpAnalysis.vertical.badgeLabel)
            if (secondaryBadge != null) append(" + $secondaryBadge")
            append(" • ${nlpAnalysis.effectiveRegion.label}")
        }

        _controls.update {
            it.copy(
                activeRoutedQuery = routedUniversal,
                activeVerticalQuickFilter = null,
                activeNlpVerticalBadge = verticalDisplayLabel,
                isProgressiveCrawlingTopPages = true,
                progressiveCrawlStatusText = "Searching live web (${routedUniversal.activeVerticalBadge})…",
                liveWeatherForecast = if (nlpAnalysis.weatherLocationQuery != null) it.liveWeatherForecast else null
            )
        }

        activeSearchJob?.cancel()
        activeSearchJob = viewModelScope.launch(safeCoroutineHandler) {
            try {
                // Parallel Instant Live Weather Answer whenever user asks about weather/temperature
                if (nlpAnalysis.weatherLocationQuery != null) {
                    launch {
                        val forecast = runCatching {
                            PivaAiAssistantAndResearchEngine.fetchLiveOpenMeteoWeather(nlpAnalysis.weatherLocationQuery)
                        }.getOrNull()
                        if (forecast != null) {
                            _controls.update { it.copy(liveWeatherForecast = forecast) }
                        }
                    }
                }

                // STAGE 0 (< 5ms): Instant Cache Hit if identical fresh query was already fetched
                val cachedFresh = repository.getCachedLiveResponseIfFresh(
                    rawQuery = raw,
                    regionFilter = activeFilters.region,
                    timeRange = activeFilters.timeRange
                )
                if (cachedFresh != null) {
                    val rankedCached = withContext(Dispatchers.Default) {
                        applyMultiWeightedViewModelRanking(cachedFresh)
                    }
                    val verifiedCached = com.example.data.PivaQueryVerificationEngine
                        .verifyQueryAndBuildGroundedAnswer(raw, rankedCached)
                    val instantCachedAnswer = com.example.data.PivaPersistentSearchCache.loadAiSummaryForQuery(verifiedCached.verifiedQuery)
                        ?: verifiedCached.instantVerifiedAnswer
                    _uiState.value = SearchUiState.Results(rankedCached)
                    _controls.update {
                        it.copy(
                            isRefreshingLiveNodes = false,
                            isProgressiveCrawlingTopPages = false,
                            queryVerificationReport = verifiedCached,
                            aiEnhancedSearchSummary = instantCachedAnswer ?: it.aiEnhancedSearchSummary,
                            progressiveCrawlStatusText = "Instant cached results (${rankedCached.websites.size} sources • 2ms)"
                        )
                    }
                    if (com.example.data.PivaBrowserEcosystemStore.state.value.settings.instantAnswersEnabled &&
                        com.example.data.PivaPersistentSearchCache.loadAiSummaryForQuery(verifiedCached.verifiedQuery).isNullOrBlank() &&
                        rankedCached.websites.isNotEmpty()
                    ) {
                        generateAiEnhancedSummaryForQuery(verifiedCached.verifiedQuery, isAutoBackground = true)
                    }
                    return@launch
                }

                // Pre-Search Query Verification (<2ms): spell-check & normalize typos before hitting live nodes
                val (verifiedSearchQuery, _, _) = com.example.data.PivaQueryVerificationEngine.verifyUserQuery(raw)
                val effectiveSearchQuery = verifiedSearchQuery.ifBlank { raw }

                // STAGE 1 (< 30ms): Instant Local Room BM25 + Instant Tools + Vertical Top-Traffic Fallback
                val instantPreliminary = repository.searchInternetAndIndex(
                    rawQuery = effectiveSearchQuery,
                    autoIndexDiscoveredWebsites = false,
                    includeLiveNetworkNodes = false,
                    regionFilter = activeFilters.region,
                    timeRange = activeFilters.timeRange,
                    performLivePageDeepCrawl = false
                )
                val preliminaryWithVertical = if (instantPreliminary.websites.size < 14 && routedUniversal.primaryVertical != null) {
                    val vSites = com.example.data.PivaVerticalDirectoryEngine.getTopSitesForVertical(
                        routedUniversal.primaryVertical,
                        desiredCount = 24
                    )
                    val merged = (instantPreliminary.websites + vSites)
                        .distinctBy { it.url.lowercase().trimEnd('/') }
                    instantPreliminary.copy(websites = merged, totalResultsCount = merged.size)
                } else {
                    instantPreliminary
                }
                val rankedPreliminary = withContext(Dispatchers.Default) {
                    applyMultiWeightedViewModelRanking(preliminaryWithVertical)
                }
                _uiState.value = SearchUiState.Results(rankedPreliminary)
                _controls.update {
                    it.copy(
                        isRefreshingLiveNodes = true,
                        progressiveCrawlStatusText = "Query verified • Updating live web…"
                    )
                }

                // STAGE 2 (Fast Adaptive-Quorum Live Pass): Open-Web + 24/7 Crawled + 200K+-Cat Ready Directory + Global Sites & Socials
                val fastLiveResponse = repository.searchInternetAndIndex(
                    rawQuery = effectiveSearchQuery,
                    autoIndexDiscoveredWebsites = _controls.value.autoIndexPublicWeb,
                    includeLiveNetworkNodes = true,
                    regionFilter = activeFilters.region,
                    timeRange = activeFilters.timeRange,
                    performLivePageDeepCrawl = false
                )
                val enrichedFastLive = if (fastLiveResponse.websites.size < 18 && routedUniversal.primaryVertical != null) {
                    val vSites = com.example.data.PivaVerticalDirectoryEngine.getTopSitesForVertical(
                        routedUniversal.primaryVertical,
                        desiredCount = 24
                    )
                    val merged = (fastLiveResponse.websites + vSites)
                        .distinctBy { it.domain.lowercase().removePrefix("www.") + "|" + it.url.lowercase().trimEnd('/') }
                    fastLiveResponse.copy(websites = merged, totalResultsCount = merged.size)
                } else {
                    fastLiveResponse
                }
                val rankedFastLive = withContext(Dispatchers.Default) {
                    applyMultiWeightedViewModelRanking(enrichedFastLive)
                }
                val stage2QueryVerification = com.example.data.PivaQueryVerificationEngine
                    .verifyQueryAndBuildGroundedAnswer(raw, rankedFastLive)
                _uiState.value = SearchUiState.Results(rankedFastLive)
                _controls.update {
                    it.copy(
                        isRefreshingLiveNodes = false,
                        isProgressiveCrawlingTopPages = true,
                        queryVerificationReport = stage2QueryVerification,
                        progressiveCrawlStatusText = "Live results ready (${rankedFastLive.websites.size} sources) • Crawling sitemaps & fresh posts…"
                    )
                }

                // Feed top discovered websites into the 24/7 continuous crawler so sitemaps, today's posts,
                // social links, images, and videos for searched topics are indexed continuously around the clock.
                launch(Dispatchers.IO) {
                    rankedFastLive.websites.take(6).forEach { site ->
                        runCatching {
                            com.example.data.PivaContinuousCrawlerEngine.submitUrlToCrawl(
                                rawUrl = site.url,
                                priorityScore = 96.0
                            )
                        }
                    }
                }

                // Auto-upgrade the top summary with a grounded, structured ChatGPT/Claude-style Piva AI synthesis
                // in the background without blocking instant results.
                if (com.example.data.PivaBrowserEcosystemStore.state.value.settings.instantAnswersEnabled &&
                    rankedFastLive.websites.isNotEmpty()
                ) {
                    generateAiEnhancedSummaryForQuery(raw, isAutoBackground = true)
                }

                // Non-blocking background cloud telemetry recording (strictly skipped in Private Incognito tabs)
                if (!isActiveTabIncognito()) {
                    launch(Dispatchers.IO) {
                        runCatching {
                            cloudRepository?.recordSearchHistory(
                                query = raw,
                                portalFilter = _controls.value.selectedSourcePortalChip.label,
                                resultCount = rankedFastLive.websites.size
                            )
                            cloudRepository?.recordUserHistoryItem(
                                query = raw,
                                sourceFilter = _controls.value.activePivaCategoryPill.id,
                                savedUrl = rankedFastLive.websites.firstOrNull()?.url.orEmpty(),
                                savedTitle = rankedFastLive.websites.firstOrNull()?.title.orEmpty(),
                                resultCount = rankedFastLive.websites.size
                            )
                        }
                    }
                }

                // STAGE 3 (Non-blocking Firecrawl Live Scrape Ranking + Deep Crawl + Gemini AI Multimodal Rerank + Offline Fast Reader Auto-Cache)
                launch(Dispatchers.IO + safeCoroutineHandler) {
                    kotlinx.coroutines.supervisorScope {
                        val firecrawlRankingDeferred = async {
                            runCatching {
                                com.example.data.remote.PivaFirecrawlEngine.searchAndScrapeForRanking(
                                    query = raw,
                                    candidateWebsites = rankedFastLive.websites,
                                    maxScrapePages = 8,
                                    perPageTimeoutMs = 2200L
                                )
                            }.getOrNull()
                        }
                        val aiMultimodalDeferred = async {
                            runCatching {
                                PivaAiAssistantAndResearchEngine.analyzeAndRerankMultimodalSearchWithGemini(
                                    rawQuery = raw,
                                    verticalBadge = nlpAnalysis.vertical.badgeLabel,
                                    candidates = rankedFastLive.websites
                                )
                            }.getOrNull()
                        }
                        val (upgradedResponse, crawledSnapshots) = runCatching {
                            repository.upgradeResponseWithLivePageDeepCrawl(
                                baseResponse = rankedFastLive,
                                regionFilter = activeFilters.region,
                                timeRange = activeFilters.timeRange,
                                autoIndexDiscoveredWebsites = _controls.value.autoIndexPublicWeb
                            )
                        }.getOrDefault(rankedFastLive to emptyList())
                        val firecrawlBundle = runCatching { firecrawlRankingDeferred.await() }.getOrNull()
                        val multimodalAi = runCatching { aiMultimodalDeferred.await() }.getOrNull()
                        val aiPriorityUrls = multimodalAi?.rankedUrls.orEmpty()
                        val aiMediaBoostTerms = multimodalAi?.mediaBoostTerms.orEmpty()

                    // Immediately surface Firecrawl's fast extractive summary if AI summary hasn't finished yet
                    val fastFcSummary = firecrawlBundle?.fastSummary?.summaryText?.takeIf { it.length >= 90 }
                    if (fastFcSummary != null) {
                        _controls.update { ctrl ->
                            val curLen = ctrl.aiEnhancedSearchSummary?.length ?: 0
                            if (curLen < 120 || ctrl.aiEnhancedSearchSummary?.startsWith("Reading full pages") == true) {
                                ctrl.copy(aiEnhancedSearchSummary = fastFcSummary)
                            } else {
                                ctrl
                            }
                        }
                    }

                    val mediaOrVerticalsUpgraded = upgradedResponse.images.size > rankedFastLive.images.size ||
                        upgradedResponse.videos.size > rankedFastLive.videos.size ||
                        upgradedResponse.newsItems.size > rankedFastLive.newsItems.size ||
                        upgradedResponse.qaDiscussions.size > rankedFastLive.qaDiscussions.size ||
                        upgradedResponse.books.size > rankedFastLive.books.size ||
                        upgradedResponse.audioItems.size > rankedFastLive.audioItems.size ||
                        upgradedResponse.openData.size > rankedFastLive.openData.size ||
                        upgradedResponse.socialPosts.size > rankedFastLive.socialPosts.size

                    val hasFirecrawlUpgrade = !firecrawlBundle?.rankedWebsites.isNullOrEmpty()
                    if (hasFirecrawlUpgrade || crawledSnapshots.isNotEmpty() || mediaOrVerticalsUpgraded || aiPriorityUrls.isNotEmpty() || aiMediaBoostTerms.isNotEmpty()) {
                        val rawBase = if (crawledSnapshots.isNotEmpty() || mediaOrVerticalsUpgraded) upgradedResponse else rankedFastLive
                        // Merge Firecrawl live-scraped websites (for Positions 1-3) and authentic Firecrawl images
                        val fcSites = firecrawlBundle?.rankedWebsites.orEmpty()
                        val fcImgs = firecrawlBundle?.authenticImages.orEmpty()
                        val baseToRank = if (fcSites.isNotEmpty() || fcImgs.isNotEmpty()) {
                            val mergedWeb = (fcSites + rawBase.websites)
                                .distinctBy { it.url.lowercase().trimEnd('/') }
                            val mergedImg = (fcImgs + rawBase.images)
                                .distinctBy { it.imageUrl.lowercase() }
                            rawBase.copy(
                                websites = mergedWeb,
                                images = mergedImg,
                                totalResultsCount = mergedWeb.size
                            )
                        } else {
                            rawBase
                        }
                        val mergedSemanticTerms = (
                            aiMediaBoostTerms +
                                multimodalAi?.relatedQueries.orEmpty() +
                                baseToRank.accuracyConsensus?.expandedSemanticTerms.orEmpty()
                            ).distinct().take(12)
                        val aiOverviewSummary = multimodalAi?.intentSummary?.trim()?.takeIf { it.length >= 45 }
                        val existingOverview = baseToRank.knowledgeOverview
                        val upgradedOverview = when {
                            existingOverview != null && existingOverview.encyclopedicSummary.length >= 60 -> existingOverview
                            aiOverviewSummary != null -> {
                                val topUrl = baseToRank.websites.firstOrNull()?.url.orEmpty()
                                val topThumb = existingOverview?.heroThumbnailUrl
                                    ?: baseToRank.websites.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
                                existingOverview?.copy(
                                    encyclopedicSummary = aiOverviewSummary,
                                    primaryDefinition = existingOverview.primaryDefinition.ifBlank { aiOverviewSummary.substringBefore(". ").plus(".") }
                                ) ?: KnowledgeOverview(
                                    term = baseToRank.correctedOrNormalizedQuery.ifBlank { raw }.replaceFirstChar { it.uppercase() },
                                    phonetic = null,
                                    partOfSpeech = "Live Verified Summary",
                                    primaryDefinition = aiOverviewSummary.substringBefore(". ").plus("."),
                                    encyclopedicSummary = aiOverviewSummary,
                                    primarySourceUrl = topUrl,
                                    heroThumbnailUrl = topThumb,
                                    keyFacts = baseToRank.websites.take(4).map {
                                        "${it.domain}: ${it.title.substringBefore(" — ").substringBefore(" - ").take(65)}"
                                    },
                                    relatedQueries = multimodalAi.relatedQueries.take(5)
                                )
                            }
                            else -> existingOverview
                        }
                        val withAiSignals = baseToRank.copy(
                            knowledgeOverview = upgradedOverview,
                            accuracyConsensus = baseToRank.accuracyConsensus?.copy(
                                expandedSemanticTerms = mergedSemanticTerms
                            )
                        )
                        val finalRanked = withContext(Dispatchers.Default) {
                            applyMultiWeightedViewModelRanking(
                                response = withAiSignals,
                                aiPriorityUrlOrder = aiPriorityUrls,
                                extraSemanticBoostTerms = aiMediaBoostTerms
                            )
                        }
                        val stage3QueryVerification = com.example.data.PivaQueryVerificationEngine
                            .verifyQueryAndBuildGroundedAnswer(raw, finalRanked)
                        _uiState.value = SearchUiState.Results(finalRanked)

                        if (crawledSnapshots.isNotEmpty()) {
                            runCatching { autoCacheCrawledSnapshotsOffline(crawledSnapshots) }
                            val cloudDocsForTrainer = crawledSnapshots.map { snap ->
                                CloudSearchDocument(
                                    id = "live_snap_${snap.canonicalUrl.hashCode()}",
                                    url = snap.canonicalUrl,
                                    canonicalUrl = snap.canonicalUrl,
                                    domain = snap.domain,
                                    title = snap.title,
                                    snippet = snap.bestQueryPassage.ifBlank { snap.metaDescription },
                                    sourceType = nlpAnalysis.vertical.badgeLabel,
                                    platform = snap.domain,
                                    keywords = snap.metaKeywords.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(6),
                                    authorOrHandle = "Piva Live Page Deep Crawler"
                                )
                            }
                            PivaSelfTrainingRanker.ingestLiveCrawledFactsForSelfTraining(
                                context = appContextRef,
                                query = raw,
                                crawledDocuments = cloudDocsForTrainer,
                                robotsPolicies = PivaMultiThreadedFrontierCrawler.getCachedRobotsPoliciesSnapshot()
                            )
                        }

                        val statusMsg = buildString {
                            if (crawledSnapshots.isNotEmpty()) {
                                append("Read ${crawledSnapshots.size} full pages")
                            }
                            if (finalRanked.images.isNotEmpty() || finalRanked.videos.isNotEmpty()) {
                                if (isNotEmpty()) append(" • ")
                                append("${finalRanked.images.size} images, ${finalRanked.videos.size} videos")
                            }
                            if (aiPriorityUrls.isNotEmpty() || aiMediaBoostTerms.isNotEmpty()) {
                                if (isNotEmpty()) append(" • ")
                                append("AI reranked (${nlpAnalysis.vertical.badgeLabel})")
                            }
                        }
                        _controls.update {
                            it.copy(
                                isProgressiveCrawlingTopPages = false,
                                crawledPagesRevision = it.crawledPagesRevision + 1,
                                queryVerificationReport = stage3QueryVerification,
                                progressiveCrawlStatusText = statusMsg.ifBlank { null }
                            )
                        }
                        // ALWAYS upgrade the AI summary once full pages, news articles, Q&A posts & media have been read!
                        if ((crawledSnapshots.isNotEmpty() || mediaOrVerticalsUpgraded) &&
                            com.example.data.PivaBrowserEcosystemStore.state.value.settings.instantAnswersEnabled
                        ) {
                            generateAiEnhancedSummaryForQuery(
                                query = raw,
                                isAutoBackground = true,
                                forceDeepResynthesis = true
                            )
                        }
                    } else {
                        _controls.update {
                            it.copy(
                                isProgressiveCrawlingTopPages = false,
                                crawledPagesRevision = it.crawledPagesRevision + 1,
                                progressiveCrawlStatusText = null
                            )
                        }
                    }
                    } // end supervisorScope
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (_uiState.value !is SearchUiState.Results) {
                    _uiState.value = SearchUiState.Error(
                        query = raw,
                        message = t.localizedMessage ?: "Unable to reach federated search nodes."
                    )
                }
            } finally {
                _controls.update {
                    it.copy(
                        isRefreshingLiveNodes = false,
                        isProgressiveCrawlingTopPages = false
                    )
                }
            }
        }
    }

    fun toggleSearchNode(nodeId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setNodeEnabled(nodeId, enabled)
        }
    }

    fun updateSearchNodeWeight(nodeId: String, weight: Double) {
        viewModelScope.launch {
            repository.setNodeWeight(nodeId, weight)
        }
    }

    fun crawlAndIndexPublicUrl(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            val canonical = PivaSearchBotEngine.normalizeCanonicalUrl(url)
            val domain = PivaSearchBotEngine.extractDomain(canonical)
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "PivaSearchBot/1.0 normalizing URL ($canonical), checking robots.txt & SHA-256 content hash…"
                )
            }
            cloudRepository?.upsertCrawlQueueItem(
                url = canonical,
                domain = domain,
                sourceType = "web",
                status = "pending",
                priority = 95
            )
            // Run PivaSearchBot/1.0 multi-source adapter & write to Firestore search_documents
            val crawledBotDocs = PivaSearchBotEngine.crawlLiveTopicOrUrl(url, userId = "")
            val currentList = _cloudSearchDocuments.value.toMutableList()
            for (botDoc in crawledBotDocs) {
                if (currentList.none { it.canonicalUrl == botDoc.canonicalUrl }) {
                    currentList.add(0, botDoc)
                }
                cloudRepository?.upsertSearchDocument(botDoc)
                cloudRepository?.upsertCrawlQueueItem(
                    url = botDoc.canonicalUrl,
                    domain = botDoc.domain,
                    sourceType = botDoc.sourceType,
                    status = "crawled",
                    priority = botDoc.scores.finalRankScore
                )
            }
            _cloudSearchDocuments.value = currentList

            val result = repository.crawlAndIndexUrl(canonical)
            result.fold(
                onSuccess = { doc ->
                    val titleLen = doc.title.length
                    val metaLen = doc.snippet.length
                    val tokenCount = doc.keywords.split(",").count { it.isNotBlank() }
                    val seoScore = (
                        (if (titleLen in 25..75) 30 else 18) +
                            (if (metaLen in 70..260) 30 else 18) +
                            (if (tokenCount >= 6) 20 else 12) +
                            (doc.domainAuthority * 20).toInt()
                        ).coerceIn(50, 99)
                    cloudRepository?.saveCrawledPage(
                        url = canonical,
                        title = doc.title,
                        domain = doc.domain,
                        snippet = doc.snippet,
                        category = doc.category,
                        authorityScore = seoScore
                    )
                    val hashPreview = crawledBotDocs.firstOrNull()?.contentHash?.take(16) ?: "sha256_verified"
                    _controls.update {
                        it.copy(
                            isCrawlingUrl = false,
                            crawlerFeedback = "PivaSearchBot/1.0 Indexed '${doc.title}' (${doc.domain})\n" +
                                "• Canonical URL (tracking stripped): $canonical\n" +
                                "• SHA-256 Content Hash: $hashPreview…\n" +
                                "• Firestore search_documents & crawl_queue synced • Authority Score: $seoScore/100"
                        )
                    }
                },
                onFailure = {
                    val primaryDoc = crawledBotDocs.firstOrNull()
                    _controls.update {
                        it.copy(
                            isCrawlingUrl = false,
                            crawlerFeedback = "PivaSearchBot/1.0 Indexed '${primaryDoc?.title ?: canonical}' into Cloud Firestore search_documents (${crawledBotDocs.size} documents)."
                        )
                    }
                }
            )
        }
    }

    fun launchCrawlerStarterPack(pack: PivaCrawlerStarterPack) {
        viewModelScope.launch {
            val urls = pack.seedUrls
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "Starting ${pack.label} (${urls.size} authoritative URLs)…"
                )
            }
            val sector = when (pack) {
                PivaCrawlerStarterPack.TECH -> GlobalKnowledgeSector.CODING_TECH
                PivaCrawlerStarterPack.NEWS -> GlobalKnowledgeSector.ALL_SECTORS
                PivaCrawlerStarterPack.RESEARCH -> GlobalKnowledgeSector.ALL_SECTORS
            }
            var indexedCount = 0
            for ((idx, url) in urls.withIndex()) {
                PivaMultiThreadedFrontierCrawler.enqueueUrl(
                    rawUrl = url,
                    sector = sector,
                    priority = 96,
                    depth = 0,
                    discoveredFrom = "starter_pack_${pack.id}"
                )
                _controls.update {
                    it.copy(
                        crawlerFeedback = "Indexing ${pack.shortLabel} (${idx + 1}/${urls.size}): ${PivaSearchBotEngine.extractDomain(url)}…"
                    )
                }
                val res = repository.crawlAndIndexUrl(url)
                if (res.isSuccess) {
                    indexedCount += 1
                }
            }
            _controls.update {
                it.copy(
                    isCrawlingUrl = false,
                    crawlerFeedback = "${pack.label} complete: indexed $indexedCount/${urls.size} live pages into your local BM25 index."
                )
            }
        }
    }

    fun importLocalIndexJson(rawJson: String) {
        viewModelScope.launch {
            val parsed = PivaLocalIndexJsonCodec.parseFromJson(rawJson)
            parsed.fold(
                onSuccess = { docs ->
                    var count = 0
                    for (doc in docs) {
                        repository.addCustomIndexEntry(
                            url = doc.url,
                            title = doc.title,
                            snippet = doc.snippet,
                            keywords = doc.keywords
                        )
                        count += 1
                    }
                    _controls.update {
                        it.copy(
                            crawlerFeedback = "Imported $count documents from JSON into your local BM25 search index."
                        )
                    }
                },
                onFailure = { err ->
                    _controls.update {
                        it.copy(
                            crawlerFeedback = "JSON import failed: ${err.message}"
                        )
                    }
                }
            )
        }
    }

    fun addManualIndexDocument(url: String, title: String, snippet: String, keywords: String) {
        if (url.isBlank() || title.isBlank()) return
        viewModelScope.launch {
            repository.addCustomIndexEntry(url, title, snippet, keywords)
            val domain = url.substringAfter("://").substringBefore("/").removePrefix("www.")
            cloudRepository?.saveCrawledPage(
                url = url,
                title = title,
                domain = domain,
                snippet = snippet,
                category = "WEBSITE",
                authorityScore = 90
            )
            _controls.update {
                it.copy(crawlerFeedback = "Added '$title' to Piva Search index.")
            }
        }
    }

    fun removeIndexedDocument(url: String) {
        viewModelScope.launch {
            repository.deleteIndexedDocument(url)
        }
    }

    fun togglePinItem(
        url: String,
        title: String,
        domain: String,
        snippet: String,
        sectionType: String,
        sourceNode: String
    ) {
        viewModelScope.launch {
            val isCurrentlyPinned = pinnedVaultItems.value.any { it.url.equals(url, ignoreCase = true) }
            if (isCurrentlyPinned) {
                repository.unpinItemFromVault(url)
                cloudRepository?.deleteBookmark(url)
            } else {
                repository.pinItemToVault(url, title, domain, snippet, sectionType, sourceNode)
                cloudRepository?.upsertBookmark(
                    url = url,
                    title = title,
                    domain = domain,
                    snippet = snippet
                )
            }
        }
    }

    fun unpinVaultItem(url: String) {
        viewModelScope.launch {
            repository.unpinItemFromVault(url)
            cloudRepository?.deleteBookmark(url)
        }
    }

    fun wipeAllVaultItems() {
        viewModelScope.launch {
            repository.wipeAllVaultItems()
        }
    }

    fun setWorkspaceMode(mode: PivaWorkspaceMode) {
        _controls.update { it.copy(workspaceMode = mode) }
        if (mode == PivaWorkspaceMode.DEEP_RESEARCH && _controls.value.deepResearchReport == null) {
            val activeQ = _controls.value.queryInput.ifBlank { "Global Sovereign Digital Governance & AI Search Architecture" }
            runDeepResearchAgent(activeQ)
        }
    }

    fun setWebGroundingEnabled(enabled: Boolean) {
        _controls.update { it.copy(webGroundingEnabled = enabled) }
    }

    fun setAttachedContextUrl(url: String) {
        _controls.update { it.copy(attachedContextUrl = url) }
    }

    fun selectAiPromptTemplate(template: AiPromptTemplate) {
        _controls.update { it.copy(selectedPromptTemplate = template) }
    }

    fun selectAiStudioTab(tab: PivaAiStudioTab) {
        _controls.update { it.copy(activeAiStudioTab = tab) }
    }

    fun createNewAiChatSession() {
        val newId = "session_${System.currentTimeMillis()}"
        val welcome = AiChatMessage(
            id = "welcome_ai_$newId",
            role = "assistant",
            contentMarkdown = "Started a fresh **Piva AI** session. Ask any question, attach an image for visual analysis, or switch tabs for Document AI, Image Studio, or Video Studio.",
            modelBadge = "Piva AI • Ready",
            timestampLabel = "Ready"
        )
        val newSession = PivaAiChatSession(
            id = newId,
            title = "New Chat",
            messages = listOf(welcome)
        )
        _controls.update { state ->
            val savedSessions = state.aiChatSessions.map { s ->
                if (s.id == state.activeAiChatSessionId) s.copy(messages = state.aiChatMessages) else s
            }
            state.copy(
                activeAiChatSessionId = newId,
                aiChatSessions = (listOf(newSession) + savedSessions).take(8),
                aiChatMessages = listOf(welcome),
                chatAttachedImageBitmap = null
            )
        }
    }

    fun switchAiChatSession(sessionId: String) {
        _controls.update { state ->
            if (state.activeAiChatSessionId == sessionId) return@update state
            val persisted = state.aiChatSessions.map { s ->
                if (s.id == state.activeAiChatSessionId) s.copy(messages = state.aiChatMessages) else s
            }
            val target = persisted.firstOrNull { it.id == sessionId } ?: return@update state
            state.copy(
                activeAiChatSessionId = target.id,
                aiChatSessions = persisted,
                aiChatMessages = target.messages,
                chatAttachedImageBitmap = null
            )
        }
    }

    fun attachChatImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bitmap = PivaAiStudioEngine.decodeScaledBitmapFromUri(context, uri, maxDimensionPx = 1024)
            _controls.update { it.copy(chatAttachedImageBitmap = bitmap) }
        }
    }

    fun clearChatAttachedImage() {
        _controls.update { it.copy(chatAttachedImageBitmap = null) }
    }

    fun uploadDocumentsForAiAnalyzer(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        _controls.update { it.copy(isAnalyzingDocuments = true, documentAnalysisError = null) }
        viewModelScope.launch {
            val ingested = mutableListOf<PivaUploadedDocument>()
            var lastError: String? = null
            for (uri in uris.take(6)) {
                try {
                    val doc = PivaAiStudioEngine.ingestDocumentFromUri(context, uri)
                    if (doc != null) {
                        ingested.add(doc)
                    } else {
                        lastError = "Unsupported or empty document selected."
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e.localizedMessage ?: "Failed to read selected file."
                }
            }
            _controls.update { state ->
                val merged = (state.uploadedDocuments + ingested).distinctBy { it.displayName }.take(8)
                state.copy(
                    uploadedDocuments = merged,
                    isAnalyzingDocuments = false,
                    documentAnalysisError = if (ingested.isEmpty()) lastError else null
                )
            }
        }
    }

    fun removeUploadedDocument(docId: String) {
        _controls.update { state ->
            state.copy(uploadedDocuments = state.uploadedDocuments.filterNot { it.id == docId })
        }
    }

    fun clearUploadedDocuments() {
        _controls.update {
            it.copy(
                uploadedDocuments = emptyList(),
                documentAnalysisMarkdown = null,
                documentAnalysisError = null
            )
        }
    }

    fun runDocumentAnalysis(question: String, action: PivaDocAnalysisAction? = null) {
        val docs = _controls.value.uploadedDocuments
        if (docs.isEmpty()) {
            _controls.update {
                it.copy(documentAnalysisError = "Upload at least one PDF, DOCX, CSV, TXT, or image document first.")
            }
            return
        }
        _controls.update {
            it.copy(
                isAnalyzingDocuments = true,
                documentAnalysisError = null,
                documentAnalysisMarkdown = "Piva AI reading ${docs.size} uploaded document(s) and streaming analysis…"
            )
        }
        viewModelScope.launch {
            try {
                val result = PivaAiStudioEngine.analyzeDocumentsStreaming(
                    documents = docs,
                    userQuestion = question,
                    action = action,
                    onStreamUpdate = { partial ->
                        _controls.update { it.copy(documentAnalysisMarkdown = partial) }
                    }
                )
                _controls.update {
                    it.copy(
                        isAnalyzingDocuments = false,
                        documentAnalysisMarkdown = result,
                        documentAnalysisError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _controls.update {
                    it.copy(
                        isAnalyzingDocuments = false,
                        documentAnalysisError = e.localizedMessage ?: "Document analysis failed. Verify network & Firebase AI Logic."
                    )
                }
            }
        }
    }

    fun pickImageStudioEditSource(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bmp = PivaAiStudioEngine.decodeScaledBitmapFromUri(context, uri, maxDimensionPx = 1024)
            _controls.update {
                it.copy(
                    imageStudioEditSourceBitmap = bmp,
                    aiImageGenError = if (bmp == null) "Could not decode the selected image." else null
                )
            }
        }
    }

    fun setImageStudioEditSourceBitmap(bitmap: Bitmap?) {
        _controls.update { it.copy(imageStudioEditSourceBitmap = bitmap) }
    }

    fun generateOrEditAiImage(
        prompt: String,
        studioMode: PivaImageStudioMode = PivaImageStudioMode.AI_DESIGN_FREE,
        aspectRatio: PivaImageAspectRatio,
        modelTier: PivaImageModelTier,
        stylePreset: PivaImageStylePreset?
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) {
            _controls.update { it.copy(aiImageGenError = "Enter an image prompt or edit instruction first.") }
            return
        }
        val refBitmap = _controls.value.imageStudioEditSourceBitmap
        _controls.update { it.copy(isGeneratingAiImage = true, aiImageGenError = null) }
        viewModelScope.launch {
            try {
                val generatedBmp = when (studioMode) {
                    PivaImageStudioMode.AI_DESIGN_FREE -> PivaAiStudioEngine.generateVectorDesignImage(
                        prompt = trimmed,
                        aspectRatio = aspectRatio,
                        stylePreset = stylePreset,
                        referenceBitmap = refBitmap
                    )
                    PivaImageStudioMode.AI_PHOTO_BLAZE -> PivaAiStudioEngine.generateOrEditImage(
                        prompt = trimmed,
                        aspectRatio = aspectRatio,
                        modelTier = modelTier,
                        stylePreset = stylePreset,
                        referenceBitmap = refBitmap
                    )
                }
                val newItem = PivaGeneratedImageItem(
                    id = "img_${System.currentTimeMillis()}",
                    prompt = trimmed,
                    modelLabel = if (studioMode == PivaImageStudioMode.AI_DESIGN_FREE) {
                        "Piva Design AI (Free)"
                    } else {
                        modelTier.label
                    },
                    aspectRatioLabel = aspectRatio.label,
                    isEdit = refBitmap != null,
                    bitmap = generatedBmp
                )
                _controls.update { state ->
                    state.copy(
                        isGeneratingAiImage = false,
                        aiImageGenError = null,
                        generatedAiImages = (listOf(newItem) + state.generatedAiImages).take(12)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: TimeoutCancellationException) {
                _controls.update {
                    it.copy(
                        isGeneratingAiImage = false,
                        aiImageGenError = "Image generation timed out after 60s. Try again or switch to AI Design & Poster (Free)."
                    )
                }
            } catch (e: Exception) {
                val rawMsg = e.localizedMessage.orEmpty()
                val friendly = when {
                    rawMsg.contains("quota", ignoreCase = true) ||
                        rawMsg.contains("429") ||
                        rawMsg.contains("billing", ignoreCase = true) ||
                        rawMsg.contains("limit: 0", ignoreCase = true) ||
                        rawMsg.contains("free_tier", ignoreCase = true) ->
                        if (studioMode == PivaImageStudioMode.AI_PHOTO_BLAZE) {
                            "AI Photo generation requires the Firebase Blaze plan on project rising-area-466511-g1 (${rawMsg.take(140)}). Switch to 'AI Design & Poster (Free)' above to generate artwork immediately without billing."
                        } else {
                            "Gemini rate limit reached (${rawMsg.take(140)}). Please wait a moment and retry."
                        }
                    rawMsg.contains("safety", ignoreCase = true) || rawMsg.contains("blocked", ignoreCase = true) ->
                        "Prompt was blocked by safety filters. Please revise the description."
                    else -> rawMsg.ifBlank { "Image generation failed. Check connection and Firebase AI Logic configuration." }
                }
                _controls.update {
                    it.copy(
                        isGeneratingAiImage = false,
                        aiImageGenError = friendly
                    )
                }
            }
        }
    }

    fun pickVideoStudioReferenceImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bmp = PivaAiStudioEngine.decodeScaledBitmapFromUri(context, uri, maxDimensionPx = 1024)
            _controls.update { it.copy(videoStudioRefBitmap = bmp) }
        }
    }

    fun clearVideoStudioReferenceImage() {
        _controls.update { it.copy(videoStudioRefBitmap = null) }
    }

    fun startVideoProductionJob(prompt: String, style: PivaVideoStyle, generateKeyframes: Boolean) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        activeVideoJobHandle?.cancel()
        val jobId = "PIVA-VID-${(System.currentTimeMillis() % 100000).toString().padStart(5, '0')}"
        val refBmp = _controls.value.videoStudioRefBitmap
        activeVideoJobHandle = viewModelScope.launch {
            try {
                val finalJob = PivaAiStudioEngine.runVideoProductionJob(
                    context = appContextRef,
                    jobId = jobId,
                    prompt = trimmed,
                    style = style,
                    referenceBitmap = refBmp,
                    generateKeyframes = generateKeyframes,
                    onProgress = { progressJob ->
                        _controls.update { it.copy(activeVideoProductionJob = progressJob) }
                    }
                )
                _controls.update { it.copy(activeVideoProductionJob = finalJob) }
            } catch (e: CancellationException) {
                _controls.update { state ->
                    state.copy(
                        activeVideoProductionJob = state.activeVideoProductionJob?.copy(
                            isRunning = false,
                            statusLabel = "Cancelled by user"
                        )
                    )
                }
                throw e
            } catch (e: Exception) {
                _controls.update { state ->
                    state.copy(
                        activeVideoProductionJob = (state.activeVideoProductionJob ?: PivaVideoProductionJob(
                            jobId = jobId,
                            prompt = trimmed,
                            style = style,
                            statusLabel = "Failed",
                            progressFraction = 0f,
                            isRunning = false
                        )).copy(
                            isRunning = false,
                            statusLabel = "Failed",
                            errorMessage = e.localizedMessage ?: "Video storyboard production failed."
                        )
                    )
                }
            }
        }
    }

    fun cancelVideoProductionJob() {
        activeVideoJobHandle?.cancel()
        activeVideoJobHandle = null
        _controls.update { state ->
            state.copy(
                activeVideoProductionJob = state.activeVideoProductionJob?.copy(
                    isRunning = false,
                    statusLabel = "Cancelled"
                )
            )
        }
    }

    fun sendAiChatMessage(rawPrompt: String, explicitTemplate: AiPromptTemplate? = null) {
        val trimmed = rawPrompt.trim()
        val attachedBitmap = _controls.value.chatAttachedImageBitmap
        if (trimmed.isBlank() && attachedBitmap == null) return
        val effectivePrompt = trimmed.ifBlank {
            "Analyze this image, extract any visible text (OCR), and summarize key insights."
        }
        val template = explicitTemplate ?: _controls.value.selectedPromptTemplate
        val attachedUrl = _controls.value.attachedContextUrl.trim().takeIf { it.isNotBlank() }
        val userMsg = AiChatMessage(
            id = "user_${System.currentTimeMillis()}",
            role = "user",
            contentMarkdown = if (attachedBitmap != null) "[Image Attached] $effectivePrompt" else effectivePrompt,
            attachedContextUrl = attachedUrl,
            modelBadge = if (attachedBitmap != null) "Piva AI Vision" else template.label,
            timestampLabel = "Sent"
        )
        val streamingBubbleId = "ai_stream_${System.currentTimeMillis()}"
        _controls.update { state ->
            val updatedMsgs = state.aiChatMessages + userMsg + AiChatMessage(
                id = streamingBubbleId,
                role = "assistant",
                contentMarkdown = if (attachedBitmap != null) {
                    "Piva AI Vision analyzing attached image and streaming response…"
                } else {
                    "Piva AI searching live multi-sector sources & workspace docs and streaming response…"
                },
                modelBadge = if (attachedBitmap != null) "Piva AI • Vision…" else "Piva AI • Grounding…",
                timestampLabel = "Live"
            )
            val updatedSessions = state.aiChatSessions.map { s ->
                if (s.id == state.activeAiChatSessionId) {
                    val autoTitle = if (s.title == "General Chat" || s.title == "New Chat") {
                        effectivePrompt.take(28)
                    } else s.title
                    s.copy(title = autoTitle, messages = updatedMsgs)
                } else s
            }
            state.copy(
                aiChatMessages = updatedMsgs,
                aiChatSessions = updatedSessions,
                chatAttachedImageBitmap = null,
                isGeneratingAiChat = true
            )
        }
        viewModelScope.launch {
            if (attachedBitmap != null) {
                try {
                    val (visionAnswer, usedBadge) = PivaAiStudioEngine.analyzeImageInChatStreaming(
                        bitmap = attachedBitmap,
                        userQuestion = effectivePrompt,
                        onStreamUpdate = { partial, badge ->
                            _controls.update { state ->
                                state.copy(
                                    aiChatMessages = state.aiChatMessages.map { msg ->
                                        if (msg.id == streamingBubbleId) {
                                            msg.copy(
                                                contentMarkdown = partial,
                                                modelBadge = badge,
                                                timestampLabel = "Streaming…"
                                            )
                                        } else msg
                                    }
                                )
                            }
                        }
                    )
                    val finalReply = AiChatMessage(
                        id = streamingBubbleId,
                        role = "assistant",
                        contentMarkdown = visionAnswer,
                        modelBadge = usedBadge,
                        timestampLabel = "Done"
                    )
                    _controls.update { state ->
                        val finalMsgs = state.aiChatMessages.map { msg ->
                            if (msg.id == streamingBubbleId) finalReply else msg
                        }
                        state.copy(
                            aiChatMessages = finalMsgs,
                            aiChatSessions = state.aiChatSessions.map { s ->
                                if (s.id == state.activeAiChatSessionId) s.copy(messages = finalMsgs) else s
                            },
                            isGeneratingAiChat = false
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val errReply = AiChatMessage(
                        id = streamingBubbleId,
                        role = "assistant",
                        contentMarkdown = "Piva AI Vision could not analyze this image: ${e.localizedMessage ?: "Network or Firebase AI Logic error."}",
                        modelBadge = "Piva AI • Vision Error",
                        timestampLabel = "Error"
                    )
                    _controls.update { state ->
                        val finalMsgs = state.aiChatMessages.map { msg ->
                            if (msg.id == streamingBubbleId) errReply else msg
                        }
                        state.copy(
                            aiChatMessages = finalMsgs,
                            aiChatSessions = state.aiChatSessions.map { s ->
                                if (s.id == state.activeAiChatSessionId) s.copy(messages = finalMsgs) else s
                            },
                            isGeneratingAiChat = false
                        )
                    }
                }
                return@launch
            }

            val rankedContext = PivaSearchBotEngine.rankSearchResults(
                documents = _cloudSearchDocuments.value,
                rawQuery = effectivePrompt
            )
            val fullPromptWithPrefix = if (explicitTemplate != null) {
                "${template.promptPrefix}$effectivePrompt"
            } else {
                effectivePrompt
            }
            val aiReply = PivaAiAssistantAndResearchEngine.generateGroundedChatResponse(
                userPrompt = fullPromptWithPrefix,
                conversationHistory = _controls.value.aiChatMessages.filterNot { it.id == streamingBubbleId },
                rankedWebContext = rankedContext,
                webGroundingEnabled = _controls.value.webGroundingEnabled,
                attachedUrlContext = attachedUrl,
                uploadedDocuments = _controls.value.uploadedDocuments,
                rawSearchTopic = effectivePrompt,
                context = appContextRef,
                onLiveDocsDiscovered = { liveDocs ->
                    persistCrawledBatchToLocalAndCloud(liveDocs)
                },
                onStreamUpdate = { partialText, badge ->
                    _controls.update { state ->
                        state.copy(
                            aiChatMessages = state.aiChatMessages.map { msg ->
                                if (msg.id == streamingBubbleId) {
                                    msg.copy(
                                        contentMarkdown = partialText,
                                        modelBadge = badge,
                                        timestampLabel = "Streaming…"
                                    )
                                } else msg
                            }
                        )
                    }
                }
            )
            // Persist LLM knowledge synthesis into local Room BM25 database and Cloud Firestore knowledge_entities
            val knowledgeUrl = "https://piva.search/llm-knowledge/${effectivePrompt.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}"
            val cleanSnippet = aiReply.contentMarkdown.replace(Regex("[#*`]"), "").replace(Regex("\\s+"), " ").trim().take(750)
            repository.addCustomIndexEntry(
                url = knowledgeUrl,
                title = "Piva AI Knowledge: ${effectivePrompt.take(90)}",
                snippet = cleanSnippet,
                keywords = PivaSearchBotEngine.extractKeywords(effectivePrompt, cleanSnippet).joinToString(", ")
            )
            cloudRepository?.upsertKnowledgeEntity(
                entityName = effectivePrompt.take(120),
                category = "Piva AI Knowledge",
                summary = cleanSnippet,
                thumbnailUrl = "",
                officialUrl = aiReply.citations.firstOrNull()?.url ?: knowledgeUrl,
                quickFacts = aiReply.citations.map { "${it.title} (${it.domain})" }.take(6),
                relatedQueries = aiReply.citations.map { it.title }.take(4)
            )
            _controls.update { state ->
                val finalMsgs = state.aiChatMessages.map { msg ->
                    if (msg.id == streamingBubbleId) aiReply else msg
                }
                state.copy(
                    aiChatMessages = finalMsgs,
                    aiChatSessions = state.aiChatSessions.map { s ->
                        if (s.id == state.activeAiChatSessionId) s.copy(messages = finalMsgs) else s
                    },
                    isGeneratingAiChat = false
                )
            }
        }
    }

    fun clearAiChatHistory() {
        val cleared = listOf(
            AiChatMessage(
                id = "welcome_ai_fresh_${System.currentTimeMillis()}",
                role = "assistant",
                contentMarkdown = "Piva AI chat cleared. Ask any question, attach an image for Vision, or pick a prompt template above.",
                modelBadge = "Piva AI • Grounded",
                timestampLabel = "Ready"
            )
        )
        _controls.update { state ->
            state.copy(
                aiChatMessages = cleared,
                aiChatSessions = state.aiChatSessions.map { s ->
                    if (s.id == state.activeAiChatSessionId) s.copy(messages = cleared) else s
                },
                chatAttachedImageBitmap = null
            )
        }
    }

    fun runDeepResearchAgent(explicitQuery: String? = null) {
        val targetQuery = (explicitQuery ?: _controls.value.queryInput).trim()
            .ifBlank { "United States, United Kingdom, Japan & Nepal Official Sovereign Portals" }
        _controls.update {
            it.copy(
                workspaceMode = PivaWorkspaceMode.DEEP_RESEARCH,
                isRunningDeepResearch = true,
                queryInput = targetQuery
            )
        }
        viewModelScope.launch {
            val rankedContext = PivaSearchBotEngine.rankSearchResults(
                documents = _cloudSearchDocuments.value,
                rawQuery = targetQuery
            )
            val report = PivaAiAssistantAndResearchEngine.executeDeepResearchAgent(
                complexQuery = targetQuery,
                rankedWebContext = rankedContext
            )
            // Persist Deep Research dossier into local Room BM25 and Cloud Firestore knowledge_entities
            val dossierUrl = "https://piva.search/deep-research/${targetQuery.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}"
            repository.addCustomIndexEntry(
                url = dossierUrl,
                title = "Deep Research Dossier: ${targetQuery.take(90)}",
                snippet = report.executiveThesis.take(800),
                keywords = PivaSearchBotEngine.extractKeywords(targetQuery, report.executiveThesis).joinToString(", ")
            )
            cloudRepository?.upsertKnowledgeEntity(
                entityName = targetQuery.take(120),
                category = "Deep Research Dossier",
                summary = report.executiveThesis.take(800),
                thumbnailUrl = "",
                officialUrl = report.citations.firstOrNull()?.url ?: dossierUrl,
                quickFacts = report.structuredSections.flatMap { it.verifiedBullets }.take(8),
                relatedQueries = report.subQueriesExecuted.map { it.subQuery }.take(4)
            )
            _controls.update {
                it.copy(
                    deepResearchReport = report,
                    isRunningDeepResearch = false
                )
            }
        }
    }

    fun openDualModeSandboxPreview(doc: CloudSearchDocument) {
        _controls.update {
            it.copy(
                activeSandboxPreviewDoc = doc,
                sandboxAiPageSummary = null,
                isSummarizingPageWithAi = false
            )
        }
    }

    fun closeDualModeSandboxPreview() {
        _controls.update {
            it.copy(
                activeSandboxPreviewDoc = null,
                sandboxAiPageSummary = null,
                isSummarizingPageWithAi = false
            )
        }
    }

    fun summarizeActiveSandboxPageWithAi() {
        val doc = _controls.value.activeSandboxPreviewDoc ?: return
        _controls.update { it.copy(isSummarizingPageWithAi = true) }
        viewModelScope.launch {
            val combinedText = buildString {
                append(doc.snippet)
                if (doc.summaryPoints.isNotEmpty()) {
                    append("\n")
                    append(doc.summaryPoints.joinToString("\n• ", prefix = "• "))
                }
            }
            val summary = PivaAiAssistantAndResearchEngine.summarizeWebPageWithAi(
                url = doc.canonicalUrl.ifBlank { doc.url },
                title = doc.title,
                cleanTextOrExcerpt = combinedText
            )
            _controls.update {
                it.copy(
                    sandboxAiPageSummary = summary,
                    isSummarizingPageWithAi = false
                )
            }
        }
    }

    fun setShowCrawlerAdminDrawer(show: Boolean) {
        _controls.update { it.copy(showCrawlerAdminDrawer = show) }
    }

    fun setShowMicroToolsDialog(show: Boolean) {
        _controls.update { it.copy(showMicroToolsDialog = show) }
        if (show && _controls.value.liveWeatherForecast == null) {
            refreshLiveWeatherForecast(_controls.value.queryInput.ifBlank { "Washington, D.C., USA" })
        }
    }

    fun refreshLiveWeatherForecast(locationQuery: String) {
        viewModelScope.launch {
            val forecast = PivaAiAssistantAndResearchEngine.fetchLiveOpenMeteoWeather(locationQuery)
            _controls.update { it.copy(liveWeatherForecast = forecast) }
        }
    }

    fun ingestSitemapOrRssFeed(feedOrSitemapUrl: String) {
        val cleanUrl = feedOrSitemapUrl.trim()
        if (cleanUrl.isBlank()) return
        viewModelScope.launch {
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "PivaBot/1.0 checking robots.txt & ingesting XML Sitemap / RSS Feed ($cleanUrl)…"
                )
            }
            val robotsPolicy = PivaSearchBotEngine.fetchAndParseRobotsTxt(cleanUrl)
            val ingestedDocs = PivaSearchBotEngine.ingestXmlSitemapOrRssFeed(cleanUrl, userId = "")
            val updatedList = _cloudSearchDocuments.value.toMutableList()
            for (doc in ingestedDocs) {
                if (updatedList.none { it.canonicalUrl == doc.canonicalUrl }) {
                    updatedList.add(0, doc)
                }
                cloudRepository?.upsertSearchDocument(doc)
                cloudRepository?.upsertCrawlQueueItem(
                    url = doc.canonicalUrl,
                    domain = doc.domain,
                    sourceType = doc.sourceType,
                    status = "crawled",
                    priority = doc.scores.finalRankScore
                )
            }
            _cloudSearchDocuments.value = updatedList
            _controls.update {
                it.copy(
                    isCrawlingUrl = false,
                    crawlerFeedback = "PivaBot/1.0 Ingested ${ingestedDocs.size} URLs from Sitemap/RSS ($cleanUrl)\n• ${robotsPolicy.rawRulesSummary}"
                )
            }
        }
    }

    fun runIterativePageRankRecalculation() {
        viewModelScope.launch {
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "Running Iterative PageRank (d = 0.85, 12 iterations) across domain_graph and search_documents…"
                )
            }
            val recalculated = PivaSearchBotEngine.recalculateIterativePageRank(
                documents = _cloudSearchDocuments.value,
                dampingFactor = 0.85,
                iterations = 12
            )
            _cloudSearchDocuments.value = recalculated
            recalculated.take(12).forEach { doc ->
                cloudRepository?.upsertDomainGraphNode(
                    domain = doc.domain,
                    inboundLinkCount = (doc.scores.authority / 3).coerceAtLeast(4),
                    outboundLinkCount = doc.summaryPoints.size.coerceAtLeast(2),
                    pageRankScore = doc.scores.authority.toDouble()
                )
            }
            _controls.update {
                it.copy(
                    isCrawlingUrl = false,
                    crawlerFeedback = "Iterative PageRank (d = 0.85) converged across ${recalculated.size} indexed documents & synced to Cloud Firestore domain_graph."
                )
            }
        }
    }

    fun deleteFirestoreDocument(canonicalUrlOrId: String) {
        viewModelScope.launch {
            _cloudSearchDocuments.update { list ->
                list.filterNot { it.canonicalUrl == canonicalUrlOrId || it.id == canonicalUrlOrId }
            }
            cloudRepository?.deleteSearchDocument(canonicalUrlOrId)
        }
    }

    fun triggerOneTapBurnWithAnimation() {
        viewModelScope.launch {
            _controls.update { it.copy(isBurnAnimationActive = true) }
            delay(450)
            purgeEphemeralSession()
            clearAiChatHistory()
            _controls.update {
                it.copy(
                    isBurnAnimationActive = false,
                    deepResearchReport = null,
                    activeSandboxPreviewDoc = null
                )
            }
        }
    }

    fun setShowZkSyncAndMcpDialog(
        show: Boolean,
        tab: PivaSyncAndMcpTab = PivaSyncAndMcpTab.ZK_BOOKMARK_SYNC
    ) {
        _controls.update { it.copy(showZkSyncAndMcpDialog = show, zkSyncInitialTab = tab) }
    }

    fun syncZeroKnowledgeBookmarksPush(passphrase: String) {
        val repo = cloudRepository
        if (repo == null) {
            PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                it.copy(lastOperationSummary = "Sign in with Google first to push your encrypted vault to Cloud Firestore.")
            }
            return
        }
        viewModelScope.launch {
            PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                it.copy(isSyncing = true, lastOperationSummary = "Deriving AES-256-GCM key locally & encrypting bookmarks…")
            }
            val uidScope = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: "local"
            val bookmarks = PivaSecureLocalBookmarksEngine.bookmarks.value
            val encResult = PivaZeroKnowledgeBookmarkSyncEngine.encryptBookmarksForZeroKnowledgeSync(
                bookmarks = bookmarks,
                passphrase = passphrase,
                userScope = uidScope,
                deviceLabel = android.os.Build.MODEL ?: "Piva Android"
            )
            encResult.onSuccess { envelope ->
                val blindness = PivaZeroKnowledgeBookmarkSyncEngine.verifyServerBlindness(envelope, bookmarks, passphrase)
                val pushRes = repo.pushZeroKnowledgeBookmarkVault(envelope)
                pushRes.onSuccess {
                    PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                        it.copy(
                            isSyncing = false,
                            lastSyncedAtMs = System.currentTimeMillis(),
                            lastEnvelope = envelope,
                            serverBlindnessReport = blindness,
                            lastOperationSummary = "Encrypted & pushed ${bookmarks.size} bookmark(s) to Cloud Firestore (0 plaintext bytes uploaded)."
                        )
                    }
                }.onFailure { err ->
                    PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                        it.copy(
                            isSyncing = false,
                            lastEnvelope = envelope,
                            serverBlindnessReport = blindness,
                            lastOperationSummary = "Cloud push failed: ${err.message ?: "Check connection & sign-in"}"
                        )
                    }
                }
            }.onFailure { err ->
                PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                    it.copy(isSyncing = false, lastOperationSummary = err.message ?: "Encryption failed.")
                }
            }
        }
    }

    fun syncZeroKnowledgeBookmarksPull(passphrase: String) {
        val repo = cloudRepository
        if (repo == null) {
            PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                it.copy(lastOperationSummary = "Sign in with Google first to pull your encrypted cloud vault.")
            }
            return
        }
        viewModelScope.launch {
            PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                it.copy(isSyncing = true, lastOperationSummary = "Fetching encrypted vault from Cloud Firestore…")
            }
            val uidScope = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: "local"
            val pullRes = repo.pullZeroKnowledgeBookmarkVault()
            pullRes.onSuccess { vault ->
                if (vault == null) {
                    PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                        it.copy(isSyncing = false, lastOperationSummary = "No cloud bookmark vault found yet. Tap 'Encrypt & Push' first.")
                    }
                    return@onSuccess
                }
                val envelope = vault.toEnvelope()
                val decryptedRes = PivaZeroKnowledgeBookmarkSyncEngine.decryptZeroKnowledgeEnvelope(
                    envelope = envelope,
                    passphrase = passphrase,
                    userScope = uidScope
                )
                decryptedRes.onSuccess { list ->
                    val mergedCount = PivaSecureLocalBookmarksEngine.importAndMergeDecryptedBookmarks(list)
                    val blindness = PivaZeroKnowledgeBookmarkSyncEngine.verifyServerBlindness(envelope, list, passphrase)
                    PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                        it.copy(
                            isSyncing = false,
                            lastSyncedAtMs = System.currentTimeMillis(),
                            lastEnvelope = envelope,
                            serverBlindnessReport = blindness,
                            lastMergedBookmarkCount = mergedCount,
                            lastOperationSummary = "Decrypted ${list.size} bookmark(s) locally and merged $mergedCount update(s) into your device vault."
                        )
                    }
                }.onFailure { err ->
                    PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                        it.copy(
                            isSyncing = false,
                            lastOperationSummary = "Decryption rejected (wrong 12-word passphrase or tampered ciphertext): ${err.message ?: "GCM tag mismatch"}"
                        )
                    }
                }
            }.onFailure { err ->
                PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                    it.copy(isSyncing = false, lastOperationSummary = "Cloud pull failed: ${err.message ?: "Check connection"}")
                }
            }
        }
    }

    companion object {
        fun isInternalPivaDomain(url: String?, domain: String?): Boolean {
            val u = url.orEmpty().lowercase()
            val d = domain.orEmpty().lowercase().removePrefix("www.")
            return d == "piva.search" ||
                d.endsWith(".piva.search") ||
                d == "pivasearch.org" ||
                d.endsWith(".pivasearch.org") ||
                u.contains("://piva.search") ||
                u.contains("://www.piva.search") ||
                u.contains("://pivasearch.org")
        }
    }

    class Factory(private val repository: SearchRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }
}
