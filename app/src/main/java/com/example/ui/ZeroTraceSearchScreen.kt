package com.example.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.icons.PivaIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ForkRight
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import com.example.R
import com.example.data.Bm25RankingEngine
import com.example.data.BraveAndFirefoxCoreEcosystemEngine
import com.example.data.BraveFirefoxGoogleExtendedReposEngine
import com.example.data.BraveGogglePreset
import com.example.data.BraveGogglesAndShieldsEngine
import com.example.data.BrowserContainerProfile
import com.example.data.BrowserTabSession
import com.example.data.CodeRepoSearchResult
import com.example.data.CustomSourcePortal
import com.example.data.DomainScopeFilter
import com.example.data.EtpProtectionLevel
import com.example.data.EtpShieldTelemetry
import com.example.data.FederatedSearchResponse
import com.example.data.FirefoxBrowserFeaturesEngine
import com.example.data.ImageSearchResult
import com.example.data.InstantToolResult
import com.example.data.InstantToolsAndOperatorsEngine
import com.example.data.KnowledgeOverview
import com.example.data.NewsSearchResult
import com.example.data.OpenDataSearchResult
import com.example.data.PeopleAlsoAskItem
import com.example.data.PrimaryResultFilter
import com.example.data.ResultSortOrder
import com.example.data.ScholarPaperSearchResult
import com.example.data.SearchSection
import com.example.data.SiteLinkItem
import com.example.data.SourcePortalFilterChip
import com.example.data.TopicPerspectiveItem
import com.example.data.TopicQuickSummary
import com.example.data.TrustTier
import com.example.data.VideoSearchResult
import com.example.data.WebsiteSearchResult
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.PinnedVaultEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SearchNodeEntity
import java.util.Locale

private val SUGGESTED_PRIVACY_QUERIES = listOf(
    "what is access",
    "zero trust architecture",
    "quantum computing",
    "open source software",
    "artificial intelligence",
    "computer security",
    "relational database"
)

@Composable
fun ZeroTraceSearchScreen(
    uiState: SearchUiState,
    controls: EphemeralSearchControlsState,
    indexedDocuments: List<IndexedDocumentEntity>,
    indexedDocumentCount: Int,
    searchNodes: List<SearchNodeEntity>,
    pinnedVaultItems: List<PinnedVaultEntity>,
    searchHistory: List<SearchHistoryEntity> = emptyList(),
    cloudSearchDocuments: List<com.example.data.remote.CloudSearchDocument> = emptyList(),
    cloudCrawlQueue: List<com.example.data.remote.CloudCrawlQueueItem> = emptyList(),
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onExecuteSearch: (String?, SearchSection?) -> Unit,
    onExecuteFeelingCurious: () -> Unit,
    onSetPivaCategoryPill: (com.example.data.remote.PivaCategoryPill) -> Unit = {},
    onSeedTopicDataset: (String) -> Unit = {},
    onDeleteSearchHistoryItem: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
    onSetPrimaryResultFilter: (PrimaryResultFilter) -> Unit = {},
    onSetSourcePortalChip: (SourcePortalFilterChip) -> Unit = {},
    onAddCustomSourcePortal: (String, String) -> Unit = { _, _ -> },
    onRemoveCustomSourcePortal: (String) -> Unit = {},
    onSelectSection: (SearchSection) -> Unit,
    onSetSortOrder: (ResultSortOrder) -> Unit,
    onSetDomainScopeFilter: (DomainScopeFilter) -> Unit,
    onToggleVerbatimExactMatch: () -> Unit,
    onSetSourceFilter: (String?) -> Unit,
    onToggleScoreFormula: () -> Unit,
    onToggleAutoIndex: (Boolean) -> Unit,
    onToggleDarkTheme: () -> Unit,
    onOpenBackendConsole: (Boolean) -> Unit,
    onOpenVaultAndTools: (Boolean, Int) -> Unit,
    onOpenUserProfileHistorySheet: (Boolean) -> Unit = {},
    onPurgeSession: () -> Unit,
    onReturnHome: () -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = { t, u, s -> onOpenReader(t, u, s) },
    onCloseReader: () -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onCloseImageLightbox: () -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onCloseVideoPlayer: () -> Unit,
    onOpenScholarCitation: (ScholarPaperSearchResult) -> Unit,
    onCloseScholarCitation: () -> Unit,
    onToggleNode: (String, Boolean) -> Unit,
    onUpdateNodeWeight: (String, Double) -> Unit,
    onCrawlUrl: (String) -> Unit,
    onAddManualDocument: (String, String, String, String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit,
    onUnpinVaultItem: (String) -> Unit,
    onWipeVault: () -> Unit,
    onOpenBrowserWorkspace: (Boolean, Int) -> Unit = { _, _ -> },
    onSwitchTab: (String) -> Unit = {},
    onCloseTab: (String) -> Unit = {},
    onOpenNewTab: (String, String, BrowserContainerProfile) -> Unit = { _, _, _ -> },
    onSelectContainer: (BrowserContainerProfile) -> Unit = {},
    onSetEtpLevel: (EtpProtectionLevel) -> Unit = {},
    onToggleEtpSetting: (String) -> Unit = {},
    onToggleAboutConfigFlag: (String) -> Unit = {},
    onExecuteQuickAction: (String) -> Unit = {},
    onSelectGogglePreset: (BraveGogglePreset) -> Unit = {},
    onUpdateCustomGoggleDsl: (String) -> Unit = {},
    onOpenGogglesDialog: (Boolean) -> Unit = {},
    onSanitizeUrl: (String) -> Unit = {},
    onSelectWorkspaceMode: (com.example.data.remote.PivaWorkspaceMode) -> Unit = {},
    onToggleWebGrounding: (Boolean) -> Unit = {},
    onUpdateAttachedUrl: (String) -> Unit = {},
    onSelectPromptTemplate: (com.example.data.remote.AiPromptTemplate) -> Unit = {},
    onSendAiChatMessage: (String, com.example.data.remote.AiPromptTemplate?) -> Unit = { _, _ -> },
    onClearAiChat: () -> Unit = {},
    onRunDeepResearch: (String?) -> Unit = {},
    onOpenSandboxPreview: (com.example.data.remote.CloudSearchDocument) -> Unit = {},
    onCloseSandboxPreview: () -> Unit = {},
    onSummarizeSandboxPageWithAi: () -> Unit = {},
    onSetShowCrawlerAdmin: (Boolean) -> Unit = {},
    onSetShowMicroTools: (Boolean) -> Unit = {},
    onRefreshLiveWeather: (String) -> Unit = {},
    onIngestSitemapOrRss: (String) -> Unit = {},
    onRecalculatePageRank: () -> Unit = {},
    onDeleteFirestoreDocument: (String) -> Unit = {},
    onTriggerBurnWithAnimation: () -> Unit = {},
    frontierTelemetry: com.example.data.remote.FrontierCrawlerTelemetry = com.example.data.remote.FrontierCrawlerTelemetry(),
    selfTrainingState: com.example.data.remote.SelfTrainingLtrWeights = com.example.data.remote.SelfTrainingLtrWeights(),
    onToggle24x7Crawler: (Boolean) -> Unit = {},
    onRunMultiThreadedSectorCrawl: (com.example.data.remote.GlobalKnowledgeSector, String?) -> Unit = { _, _ -> },
    onRunSelfTrainingEpoch: () -> Unit = {},
    signedInUserEmail: String? = null,
    onRequestGoogleSignIn: () -> Unit = {},
    onSignOutGoogle: () -> Unit = {},
    onSelectSearchEngine: (com.example.data.remote.SearchEngineProvider) -> Unit = {},
    onToggleDirectEngineWebViewMode: (Boolean) -> Unit = {},
    onSetShowSiteScanner: (Boolean) -> Unit = {},
    onScanAndIndexWebsite: (String, Boolean) -> Unit = { _, _ -> },
    onGenerateAiEnhancedSummary: (String) -> Unit = {},
    onSetShowPowerSuite: (Boolean) -> Unit = {},
    onLaunchPowerSuiteAiWorkflow: (String) -> Unit = {},
    onSetShowSuperHub: (Boolean, SuperHubTab) -> Unit = { _, _ -> },
    onSetShowCommandPalette: (Boolean) -> Unit = {},
    onUpdateSearchFilters: ((com.example.data.AdvancedSearchFilterState) -> com.example.data.AdvancedSearchFilterState) -> Unit = {},
    onUpsertDomainRule: (String, com.example.data.DomainRuleAction) -> Unit = { _, _ -> },
    onRemoveDomainRule: (String) -> Unit = {},
    onCreateResearchSpace: (String, String) -> Unit = { _, _ -> },
    onDeleteResearchSpace: (String) -> Unit = {},
    onAddItemToResearchSpace: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onRemoveItemFromSpace: (String, String) -> Unit = { _, _ -> },
    onSaveUrlOffline: (String, String, String) -> Unit = { _, _, _ -> },
    onToggleOfflineRead: (String) -> Unit = {},
    onDeleteOfflineArticle: (String) -> Unit = {},
    onAddSpeedDialTile: (String, String) -> Unit = { _, _ -> },
    onRemoveSpeedDialTile: (String) -> Unit = {},
    onAddCustomRssFeed: (String, String, String) -> Unit = { _, _, _ -> },
    onSetShowPrivacyDashboard: (Boolean, PrivacyHubTab) -> Unit = { _, _ -> },
    onSetShowPdfReader: (Boolean, String) -> Unit = { _, _ -> },
    onSetShowCyberShield: (Boolean, CyberHubTab) -> Unit = { _, _ -> },
    onSetShowZkSyncAndMcp: (Boolean, PivaSyncAndMcpTab) -> Unit = { _, _ -> },
    onCloudPushZkBookmarks: (String) -> Unit = {},
    onCloudPullZkBookmarks: (String) -> Unit = {},
    onLaunchStarterPack: (PivaCrawlerStarterPack) -> Unit = {},
    onImportIndexJson: (String) -> Unit = {},
    onQuickSaveToCollectionAndOffline: (String, String, String) -> Unit = { _, _, _ -> },
    onSelectVerticalTopic: (com.example.data.PivaVerticalId?) -> Unit = {},
    onSetVerticalQuickFilter: (String?) -> Unit = {},
    onApplyOperatorChip: (String) -> Unit = {},
    onSelectRegionPriority: (com.example.data.SearchRegionFilter) -> Unit = {},
    onSelectWorldCountry: (com.example.data.PivaWorldCountriesEngine.WorldCountrySpec) -> Unit = {},
    onCrawlGlobalBatchNow: () -> Unit = {},
    onCrawlMasterDirectoryCategory: (Int, String) -> Unit = { _, _ -> },
    onOpenNewPrivateTab: () -> Unit = {},
    onBurnAllPrivateTabs: () -> Unit = {},
    onSaveToResearchCollection: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onRunProgressiveLocalMaps: (String, Double, Double) -> Unit = { _, _, _ -> },
    onGeocodeAndRunProgressiveMaps: (String, String) -> Unit = { _, _ -> },
    pivaAiStudioCallbacks: PivaAiStudioCallbacks = PivaAiStudioCallbacks()
) {
    val focusManager = LocalFocusManager.current
    var showLocalIndexInspector by remember { mutableStateOf(false) }
    var showVisualTabGrid by remember { mutableStateOf(false) }
    var showResearchCollectionsDialog by remember { mutableStateOf(false) }
    var showFirecrawlStudio by remember { mutableStateOf(false) }
    var firecrawlInitialUrl by remember { mutableStateOf("") }
    var showOpenClawAgent by remember { mutableStateOf(false) }
    var openClawInitialPrompt by remember { mutableStateOf("") }
    var openClawAttachedUrl by remember { mutableStateOf<String?>(null) }
    val pinnedUrlsSet = remember(pinnedVaultItems) {
        pinnedVaultItems.map { it.url.lowercase() }.toSet()
    }

    // Android Native Voice Recognition Launcher for the Microphone button
    var voiceStatusHint by remember { mutableStateOf<String?>(null) }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                voiceStatusHint = null
                onExecuteSearch(spoken, null)
            }
        }
    }

    val launchVoiceSearch: () -> Unit = {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your search query…")
            }
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            voiceStatusHint = "Voice input hardware unavailable on emulator — running sample voice query \"what is access\"."
            onExecuteSearch("what is access", null)
        }
    }

    if (controls.workspaceMode != com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH && controls.activeReaderTarget == null) {
        BackHandler {
            onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH)
        }
    } else if (uiState !is SearchUiState.IdleHome && controls.activeReaderTarget == null) {
        BackHandler {
            onReturnHome()
        }
    }

    // Firecrawl Studio & OpenClaw AI Agent Sheets (overlay cleanly on top of BOTH live browser and search UI)
    if (showFirecrawlStudio) {
        FirecrawlStudioSheet(
            initialUrl = firecrawlInitialUrl,
            onIndexScrapedPage = { title, url, markdown ->
                val dom = runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault(url)
                onAddManualDocument(title, url, markdown.take(420), "firecrawl, $dom")
            },
            onSendToOpenClaw = { url, prompt ->
                showFirecrawlStudio = false
                openClawAttachedUrl = url
                openClawInitialPrompt = prompt
                showOpenClawAgent = true
            },
            onOpenUrlInBrowser = { title, url ->
                showFirecrawlStudio = false
                val dom = runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault(url)
                onOpenFullBrowser(title, url, dom)
            },
            onDismiss = { showFirecrawlStudio = false }
        )
    }

    if (showOpenClawAgent) {
        OpenClawAgentSheet(
            initialPrompt = openClawInitialPrompt,
            initialAttachedUrl = openClawAttachedUrl,
            onOpenUrlInBrowser = { title, url ->
                showOpenClawAgent = false
                val dom = runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault(url)
                onOpenFullBrowser(title, url, dom)
            },
            onOpenInFirecrawl = { url ->
                showOpenClawAgent = false
                firecrawlInitialUrl = url
                showFirecrawlStudio = true
            },
            onDismiss = {
                showOpenClawAgent = false
                openClawInitialPrompt = ""
                openClawAttachedUrl = null
            }
        )
    }

    // If Privacy Web Reader is open, show it full-screen
    if (controls.activeReaderTarget != null) {
        val target = controls.activeReaderTarget
        val isPinned = target.url.lowercase() in pinnedUrlsSet
        ZeroTracePrivacyWebReader(
            target = target,
            isPinnedInVault = isPinned,
            onTogglePinToVault = { url, title, dom, desc ->
                onTogglePinItem(url, title, dom, desc, "READER", target.sourceNode)
            },
            onIndexIntoBm25Db = { url ->
                onCrawlUrl(url)
            },
            onClose = onCloseReader,
            onReturnHome = {
                onCloseReader()
                onReturnHome()
            },
            onOpenInFirecrawl = { url ->
                firecrawlInitialUrl = url
                showFirecrawlStudio = true
            },
            onOpenInOpenClaw = { url, prompt ->
                openClawAttachedUrl = url
                openClawInitialPrompt = prompt
                showOpenClawAgent = true
            }
        )
        return
    }

    if (controls.activeImageLightbox != null) {
        ImageLightboxDialog(
            image = controls.activeImageLightbox,
            onDismiss = onCloseImageLightbox,
            onOpenSourcePage = onOpenReader
        )
    }

    if (controls.activeVideoPlayer != null) {
        VideoStreamModalDialog(
            video = controls.activeVideoPlayer,
            onDismiss = onCloseVideoPlayer,
            onOpenInPrivacyReader = onOpenReader
        )
    }

    if (controls.activeScholarCitationPaper != null) {
        ScholarCitationModalDialog(
            paper = controls.activeScholarCitationPaper,
            onDismiss = onCloseScholarCitation
        )
    }

    if (controls.showBackendConsole) {
        val latestTelemetries = (uiState as? SearchUiState.Results)?.response?.nodeTelemetries ?: emptyList()
        BackendIndexEngineSheet(
            nodes = searchNodes,
            indexedDocuments = indexedDocuments,
            latestTelemetries = latestTelemetries,
            autoIndexPublicWeb = controls.autoIndexPublicWeb,
            isCrawlingUrl = controls.isCrawlingUrl,
            crawlerFeedback = controls.crawlerFeedback,
            onToggleAutoIndex = onToggleAutoIndex,
            onToggleNode = onToggleNode,
            onUpdateNodeWeight = onUpdateNodeWeight,
            onCrawlUrl = onCrawlUrl,
            onAddManualDocument = onAddManualDocument,
            onDeleteDocument = onDeleteDocument,
            onOpenDocumentInReader = onOpenReader,
            onDismiss = { onOpenBackendConsole(false) }
        )
    }

    if (showLocalIndexInspector) {
        PivaLocalIndexInspectorDialog(
            indexedDocuments = indexedDocuments,
            frontierTelemetry = frontierTelemetry,
            isCrawlingUrl = controls.isCrawlingUrl,
            crawlerFeedback = controls.crawlerFeedback,
            onToggle24x7Crawler = onToggle24x7Crawler,
            onLaunchStarterPack = onLaunchStarterPack,
            onImportIndexJson = onImportIndexJson,
            onCrawlUrl = onCrawlUrl,
            onDeleteDocument = onDeleteDocument,
            onOpenInReader = onOpenReader,
            onDismiss = { showLocalIndexInspector = false }
        )
    }

    if (showVisualTabGrid) {
        PivaVisualTabGridDialog(
            openTabs = controls.openTabs,
            activeTabId = controls.activeTabId,
            onSwitchTab = onSwitchTab,
            onCloseTab = onCloseTab,
            onNewStandardTab = {
                onOpenNewTab("", "New Tab", controls.activeContainer)
            },
            onNewPrivateTab = onOpenNewPrivateTab,
            onBurnAllPrivateTabs = onBurnAllPrivateTabs,
            onDismiss = { showVisualTabGrid = false }
        )
    }

    if (showResearchCollectionsDialog) {
        PivaResearchCollectionsDialog(
            onOpenUrl = onOpenFullBrowser,
            onDismiss = { showResearchCollectionsDialog = false }
        )
    }

    if (controls.showVaultAndToolsSheet) {
        PinnedVaultAndToolsSheet(
            initialTab = controls.vaultSheetInitialTab,
            pinnedItems = pinnedVaultItems,
            onOpenInReader = onOpenReader,
            onUnpinItem = onUnpinVaultItem,
            onWipeAllPinned = onWipeVault,
            onExecuteToolOrBangQuery = { q, sec ->
                focusManager.clearFocus()
                onExecuteSearch(q, sec)
            },
            onDismiss = { onOpenVaultAndTools(false, 0) }
        )
    }

    if (controls.showUserProfileHistorySheet) {
        UserProfileAndHistorySheet(
            searchHistory = searchHistory,
            pinnedCount = pinnedVaultItems.size,
            indexedDocCount = indexedDocumentCount,
            activeContainer = controls.activeContainer,
            activeGogglePreset = controls.activeGogglePreset,
            onSelectHistoryQuery = { queryText ->
                focusManager.clearFocus()
                onOpenUserProfileHistorySheet(false)
                onExecuteSearch(queryText, null)
            },
            onInsertHistoryQuery = { queryText ->
                onQueryChange(queryText)
                onOpenUserProfileHistorySheet(false)
            },
            onDeleteSearchHistoryItem = onDeleteSearchHistoryItem,
            onClearAllSearchHistory = onClearSearchHistory,
            onDismiss = { onOpenUserProfileHistorySheet(false) }
        )
    }

    if (controls.showBrowserWorkspaceSheet) {
        FirefoxBrowserWorkspaceSheet(
            initialTab = controls.browserWorkspaceInitialTab,
            openTabs = controls.openTabs,
            activeTabId = controls.activeTabId,
            activeContainer = controls.activeContainer,
            etpShield = controls.etpShield,
            aboutConfigFlags = controls.aboutConfigFlags,
            onSwitchTab = onSwitchTab,
            onCloseTab = onCloseTab,
            onOpenNewTab = onOpenNewTab,
            onSelectContainer = onSelectContainer,
            onSetEtpLevel = onSetEtpLevel,
            onToggleEtpSetting = onToggleEtpSetting,
            onToggleAboutConfigFlag = onToggleAboutConfigFlag,
            onApplyAwesomeBarShortcut = { shortcutPrefix ->
                onQueryChange(shortcutPrefix)
                onOpenBrowserWorkspace(false, 0)
            },
            onPurgeAllTabs = onPurgeSession,
            onDismiss = { onOpenBrowserWorkspace(false, 0) }
        )
    }

    if (controls.showGogglesDialog) {
        BraveGogglesAndSanitizerDialog(
            activeGogglePreset = controls.activeGogglePreset,
            customGoggleDslText = controls.customGoggleDslText,
            lastSanitizedUrlReport = controls.lastSanitizedUrlReport,
            currentSearchResponse = (uiState as? SearchUiState.Results)?.response,
            onSelectGogglePreset = onSelectGogglePreset,
            onUpdateCustomGoggleDsl = onUpdateCustomGoggleDsl,
            onOpenSanitizedUrlInReader = { cleanUrl ->
                onOpenReader(cleanUrl, cleanUrl, "Sanitized Original URL")
            },
            onSanitizeUrl = onSanitizeUrl,
            onDismiss = { onOpenGogglesDialog(false) }
        )
    }

    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showAnalyticsDashboardDialog by remember { mutableStateOf(false) }

    if (showAnalyticsDashboardDialog) {
        Dialog(onDismissRequest = { showAnalyticsDashboardDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("analytics_dashboard_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Piva Search Telemetry & Charts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        IconButton(
                            onClick = { showAnalyticsDashboardDialog = false },
                            modifier = Modifier.testTag("close_analytics_dashboard_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close analytics dashboard")
                        }
                    }
                    PivaAnalyticsVisualizationDashboardCard(
                        documents = cloudSearchDocuments,
                        onTriggerLiveCrawlBurst = { topic ->
                            onRunMultiThreadedSectorCrawl(
                                com.example.data.remote.GlobalKnowledgeSector.ALL_SECTORS,
                                topic
                            )
                        }
                    )
                }
            }
        }
    }

    if (showAboutDialog) {
        AboutZeroTraceDialog(
            activeNodeCount = searchNodes.count { it.enabled },
            indexedDocCount = indexedDocumentCount,
            onOpenWebCrawler = {
                showAboutDialog = false
                onOpenBackendConsole(true)
            },
            onDismiss = { showAboutDialog = false }
        )
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyZeroTraceDialog(
            onClearHistoryNow = {
                onClearSearchHistory()
                showPrivacyPolicyDialog = false
            },
            onDismiss = { showPrivacyPolicyDialog = false }
        )
    }

    // Dual-Mode Live Web Preview & Reader-Mode Sandbox
    controls.activeSandboxPreviewDoc?.let { previewDoc ->
        PivaDualModeWebPreviewSandboxDialog(
            document = previewDoc,
            aiSummaryText = controls.sandboxAiPageSummary,
            isSummarizingWithAi = controls.isSummarizingPageWithAi,
            onSummarizeWithAi = onSummarizeSandboxPageWithAi,
            onOpenInNewTab = { url: String, title: String ->
                onCloseSandboxPreview()
                onOpenNewTab(url, title, controls.activeContainer)
            },
            onDismiss = onCloseSandboxPreview
        )
    }

    // Crawler Admin & Live Console Drawer (with robots.txt, XML Sitemap/RSS, SimHash, and Iterative PageRank)
    if (controls.showCrawlerAdminDrawer) {
        PivaCrawlerAdminLiveConsoleDialog(
            documents = cloudSearchDocuments,
            crawlQueue = cloudCrawlQueue,
            isCrawling = controls.isCrawlingUrl,
            crawlerFeedback = controls.crawlerFeedback,
            onCrawlSingleUrlOrTopic = onCrawlUrl,
            onIngestSitemapOrRss = onIngestSitemapOrRss,
            onRecalculatePageRank = onRecalculatePageRank,
            onDeleteDocument = onDeleteFirestoreDocument,
            onDismiss = { onSetShowCrawlerAdmin(false) },
            frontierTelemetry = frontierTelemetry,
            selfTrainingState = selfTrainingState,
            onToggle24x7Crawler = onToggle24x7Crawler,
            onRunMultiThreadedSectorCrawl = onRunMultiThreadedSectorCrawl,
            onRunSelfTrainingEpoch = onRunSelfTrainingEpoch
        )
    }

    // Built-In Instant Micro-Tools Modal (Calculator, Unit/Currency, Open-Meteo Live Weather, Translator, QR, JSON)
    if (controls.showMicroToolsDialog) {
        PivaBuiltInMicroToolsDialog(
            liveWeather = controls.liveWeatherForecast,
            onRefreshWeather = onRefreshLiveWeather,
            onDismiss = { onSetShowMicroTools(false) }
        )
    }

    // Website Deep Scanner & User Site Indexer Dialog
    if (controls.showSiteScannerDialog) {
        PivaWebsiteScannerAndIndexerDialog(
            report = controls.siteScanReport,
            isScanning = controls.isScanningWebsite,
            scanStatusFeedback = controls.siteScanFeedback,
            onScanAndIndexSite = onScanAndIndexWebsite,
            onOpenScannedSiteInReader = { title, url, domain ->
                onSetShowSiteScanner(false)
                onOpenReader(title, url, domain)
            },
            onDismiss = { onSetShowSiteScanner(false) }
        )
    }

    // 160+ Power Features Suite Hub Dialog (Crypto, Privacy, Math, Periodic Table, Finance, Converters, Text/SEO, 27 !Bangs, AI & Focus)
    if (controls.showPowerSuite120Dialog) {
        PivaPowerSuite120Dialog(
            onOpenLiveUrlInReader = { title, url, domain ->
                onSetShowPowerSuite(false)
                onOpenReader(title, url, domain)
            },
            onLaunchAiWorkflowPrompt = { prompt ->
                onLaunchPowerSuiteAiWorkflow(prompt)
            },
            onDismiss = { onSetShowPowerSuite(false) }
        )
    }

    // Competitor Super-Hub Dialog (Live Discover RSS, Split-Screen Browser, Research Spaces, Offline Reader, Kagi Domain Rules, DevTools & QR, Markets/Dictionary/Translator)
    if (controls.showSuperHubDialog) {
        PivaCompetitorSuperHubDialog(
            initialTab = controls.superHubInitialTab,
            domainRules = controls.domainRules,
            researchSpaces = controls.researchSpaces,
            offlineReadingList = controls.offlineReadingList,
            customRssFeeds = controls.customRssFeeds,
            onUpsertDomainRule = onUpsertDomainRule,
            onRemoveDomainRule = onRemoveDomainRule,
            onCreateResearchSpace = onCreateResearchSpace,
            onDeleteResearchSpace = onDeleteResearchSpace,
            onAddItemToResearchSpace = onAddItemToResearchSpace,
            onRemoveItemFromSpace = onRemoveItemFromSpace,
            onSaveUrlOffline = onSaveUrlOffline,
            onToggleOfflineRead = onToggleOfflineRead,
            onDeleteOfflineArticle = onDeleteOfflineArticle,
            onAddCustomRssFeed = onAddCustomRssFeed,
            onOpenUrlInReader = { title, url, domain ->
                onSetShowSuperHub(false, controls.superHubInitialTab)
                onOpenReader(title, url, domain)
            },
            onLaunchAiPrompt = { prompt ->
                onLaunchPowerSuiteAiWorkflow(prompt)
            },
            onDismiss = { onSetShowSuperHub(false, controls.superHubInitialTab) }
        )
    }

    // Spotlight Quick Command Palette (Arc / Raycast style instant jump across all 160+ tools & Super-Hub)
    if (controls.showCommandPalette) {
        PivaCommandPaletteDialog(
            onOpenSuperHub = { tab ->
                onSetShowCommandPalette(false)
                onSetShowSuperHub(true, tab)
            },
            onOpenPowerSuite = {
                onSetShowCommandPalette(false)
                onSetShowPowerSuite(true)
            },
            onRunSearch = { q ->
                onSetShowCommandPalette(false)
                onExecuteSearch(q, null)
            },
            onDismiss = { onSetShowCommandPalette(false) }
        )
    }

    // Privacy Dashboard, Local AES-GCM Encrypted Bookmarks, Piva Bot & Hybrid RRF, Split SERP + Reader, Domain-Grouped Tabs
    if (controls.showPrivacyDashboardDialog) {
        PivaPrivacyDashboardAndBrowserHubDialog(
            initialTab = controls.privacyHubInitialTab,
            openTabs = controls.openTabs,
            activeTabId = controls.activeTabId,
            activeContainer = controls.activeContainer,
            onSwitchTab = { tabId ->
                onSwitchTab(tabId)
                onSetShowPrivacyDashboard(false, controls.privacyHubInitialTab)
            },
            onCloseTab = onCloseTab,
            onOpenNewTab = onOpenNewTab,
            onOpenUrlInReader = { title, url, domain ->
                onSetShowPrivacyDashboard(false, controls.privacyHubInitialTab)
                onOpenReader(title, url, domain)
            },
            onDismiss = { onSetShowPrivacyDashboard(false, controls.privacyHubInitialTab) }
        )
    }

    // Mozilla PDF.js-style Sandboxed Native PDF Reader (zero storage permissions, OpenDocument + HTTPS PDF)
    if (controls.showPdfReaderDialog) {
        PivaPdfReaderDialog(
            initialPdfUrl = controls.pdfReaderInitialUrl,
            onDismiss = { onSetShowPdfReader(false, "") }
        )
    }

    // Piva Device Cyber-Attack Shield + Safe Agent + Piva Suite
    if (controls.showCyberShieldDialog) {
        PivaCyberShieldAndBraveBotDialog(
            initialTab = controls.cyberHubInitialTab,
            selectedSearchEngine = controls.selectedSearchEngine,
            activeGogglePreset = controls.activeGogglePreset,
            activeContainer = controls.activeContainer,
            onSelectSearchEngine = onSelectSearchEngine,
            onSelectGogglePreset = onSelectGogglePreset,
            onOpenPdfReader = { pdfUrl -> onSetShowPdfReader(true, pdfUrl) },
            onOpenPrivacyDashboard = { onSetShowPrivacyDashboard(true, PrivacyHubTab.PRIVACY_DASHBOARD) },
            onOpenGogglesDialog = { onOpenGogglesDialog(true) },
            onDismiss = { onSetShowCyberShield(false, controls.cyberHubInitialTab) }
        )
    }

    // Piva Zero-Knowledge Encrypted Bookmark Sync + MCP Search Server + Live Site Auditor
    if (controls.showZkSyncAndMcpDialog) {
        PivaZeroKnowledgeSyncAndMcpDialog(
            initialTab = controls.zkSyncInitialTab,
            isSignedIn = !signedInUserEmail.isNullOrBlank(),
            userEmail = signedInUserEmail,
            openTabsCount = controls.openTabs.size,
            onRequestSignIn = {
                onSetShowZkSyncAndMcp(false, controls.zkSyncInitialTab)
                onRequestGoogleSignIn()
            },
            onCloudPushVault = onCloudPushZkBookmarks,
            onCloudPullVault = onCloudPullZkBookmarks,
            onOpenLenses = { onOpenGogglesDialog(true) },
            onOpenContainers = { onOpenBrowserWorkspace(true, 1) },
            onDismiss = { onSetShowZkSyncAndMcp(false, controls.zkSyncInitialTab) }
        )
    }

    var showUnified5CardDashboard by remember { mutableStateOf(false) }
    var activeFocusLens by remember { mutableStateOf(com.example.data.PivaFocusLens.ALL) }
    if (showUnified5CardDashboard) {
        PivaUnified5CardDashboardDialog(
            onOpenUrlInReader = { title, url, domain ->
                showUnified5CardDashboard = false
                onOpenReader(title, url, domain)
            },
            onSelectFocusLens = { lens ->
                activeFocusLens = lens
                when (lens) {
                    com.example.data.PivaFocusLens.TECHNICAL -> onSelectSection(SearchSection.CODE)
                    com.example.data.PivaFocusLens.NEWS -> onSelectSection(SearchSection.NEWS)
                    com.example.data.PivaFocusLens.ACADEMIC -> onSelectSection(SearchSection.SCHOLAR)
                    com.example.data.PivaFocusLens.IMAGES -> onSelectSection(SearchSection.IMAGES)
                    com.example.data.PivaFocusLens.LOCAL_NEARBY -> onSelectSection(SearchSection.MAPS)
                    com.example.data.PivaFocusLens.ALL,
                    com.example.data.PivaFocusLens.QUICK_ANSWERS -> onSelectSection(SearchSection.WEBSITES)
                }
            },
            onBurnSessionComplete = {
                onClearSearchHistory()
                onWipeVault()
                onPurgeSession()
            },
            onDismiss = { showUnified5CardDashboard = false }
        )
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            androidx.compose.foundation.Image(
                                painter = painterResource(id = R.drawable.piva_app_logo),
                                contentDescription = "Piva Search logo",
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .testTag("drawer_piva_logo")
                            )
                            Text(
                                text = "Piva",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Private Search & Browser",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider()

                    // NAVIGATION
                    Text(
                        text = "NAVIGATION",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("Search Home") },
                        selected = uiState is SearchUiState.IdleHome && controls.workspaceMode == com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH,
                        icon = { Icon(PivaIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH)
                            onReturnHome()
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_home")
                    )
                    NavigationDrawerItem(
                        label = { Text("Piva AI Assistant") },
                        selected = controls.workspaceMode == com.example.data.remote.PivaWorkspaceMode.AI_CHATBOT,
                        icon = { Icon(PivaIcons.PivaAi, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.AI_CHATBOT)
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_ai_chat")
                    )
                    NavigationDrawerItem(
                        label = { Text("Deep Research") },
                        selected = controls.workspaceMode == com.example.data.remote.PivaWorkspaceMode.DEEP_RESEARCH,
                        icon = { Icon(PivaIcons.Compass, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.DEEP_RESEARCH)
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_deep_research")
                    )
                    NavigationDrawerItem(
                        label = { Text("Saved Bookmarks (${pinnedVaultItems.size})") },
                        selected = false,
                        icon = { Icon(PivaIcons.BookmarkRibbon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onOpenVaultAndTools(true, 0)
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_bookmarks")
                    )
                    NavigationDrawerItem(
                        label = { Text("Search History (${searchHistory.size})") },
                        selected = false,
                        icon = { Icon(Icons.Default.History, contentDescription = null) },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onOpenUserProfileHistorySheet(true)
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_history")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // SEARCH ENGINE SELECTOR
                    Text(
                        text = "SEARCH ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 4.dp)
                    )
                    val drawerEngines = listOf(
                        com.example.data.remote.SearchEngineProvider.PIVA_PRIVATE,
                        com.example.data.remote.SearchEngineProvider.GOOGLE,
                        com.example.data.remote.SearchEngineProvider.BING,
                        com.example.data.remote.SearchEngineProvider.YAHOO,
                        com.example.data.remote.SearchEngineProvider.DUCKDUCKGO,
                        com.example.data.remote.SearchEngineProvider.BRAVE_SEARCH,
                        com.example.data.remote.SearchEngineProvider.ECOSIA,
                        com.example.data.remote.SearchEngineProvider.WIKIPEDIA
                    )
                    drawerEngines.forEach { engine ->
                        val isSelectedEngine = controls.selectedSearchEngine == engine
                        NavigationDrawerItem(
                            label = {
                                Text(
                                    text = engine.displayName,
                                    fontWeight = if (isSelectedEngine) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            selected = isSelectedEngine,
                            icon = {
                                PivaBrandLogoBadge(
                                    domain = engine.domain,
                                    brandName = engine.displayName,
                                    size = 20.dp
                                )
                            },
                            badge = if (isSelectedEngine) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Selected search engine",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                coroutineScope.launch { drawerState.close() }
                                onSelectSearchEngine(engine)
                                val currentResults = uiState as? SearchUiState.Results
                                if (currentResults != null && currentResults.response.query.isNotBlank()) {
                                    if (engine == com.example.data.remote.SearchEngineProvider.PIVA_PRIVATE) {
                                        onExecuteSearch(currentResults.response.query, null)
                                    } else {
                                        onOpenFullBrowser(
                                            "${engine.displayName}: ${currentResults.response.query}",
                                            engine.buildSearchUrl(currentResults.response.query),
                                            engine.domain
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_search_engine_${engine.id}")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    // PRIVACY & PREFERENCES
                    Text(
                        text = "PRIVACY & PREFERENCES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 4.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("Clear Browsing Data") },
                        selected = false,
                        icon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null) },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onTriggerBurnWithAnimation()
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_burn_session")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    if (signedInUserEmail != null) {
                        NavigationDrawerItem(
                            label = {
                                Text(
                                    text = "$signedInUserEmail (Sign Out)",
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            selected = false,
                            icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                            onClick = {
                                coroutineScope.launch { drawerState.close() }
                                onSignOutGoogle()
                            },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_item_google_signout")
                        )
                    } else {
                        NavigationDrawerItem(
                            label = { Text("Sign in with Google") },
                            selected = false,
                            icon = { Icon(Icons.Default.VerifiedUser, contentDescription = null) },
                            onClick = {
                                coroutineScope.launch { drawerState.close() }
                                onRequestGoogleSignIn()
                            },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_item_google_signin")
                        )
                    }

                    NavigationDrawerItem(
                        label = { Text(if (controls.isDarkTheme) "Light Mode" else "Dark Mode") },
                        selected = false,
                        icon = {
                            Icon(
                                if (controls.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onToggleDarkTheme()
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_theme_toggle")
                    )
                    NavigationDrawerItem(
                        label = { Text("About & Privacy") },
                        selected = false,
                        icon = { Icon(Icons.Default.HelpOutline, contentDescription = null) },
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            showAboutDialog = true
                        },
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .testTag("drawer_item_about")
                    )
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedLayout = maxWidth >= 840.dp
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    ZeroTraceTopHeaderBar(
                        isHome = uiState is SearchUiState.IdleHome,
                        isDarkTheme = controls.isDarkTheme,
                        queryInput = controls.queryInput,
                        autocompleteSuggestions = controls.autocompleteSuggestions,
                        openTabs = controls.openTabs,
                        activeTabId = controls.activeTabId,
                        activeContainer = controls.activeContainer,
                        onOpenNavDrawer = {
                            coroutineScope.launch { drawerState.open() }
                        },
                        onBrandClick = {
                            onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH)
                            onReturnHome()
                        },
                        onQueryChange = onQueryChange,
                        onClearAutocomplete = onClearAutocomplete,
                        onLaunchVoiceSearch = launchVoiceSearch,
                        onSearchSubmit = { explicitQ ->
                            focusManager.clearFocus()
                            val q = (explicitQ ?: controls.queryInput).trim()
                            if (q.isNotEmpty()) {
                                onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH)
                                onExecuteSearch(q, null)
                            }
                        },
                        onOpenBrowserWorkspace = { tab -> onOpenBrowserWorkspace(true, tab) },
                        onOpenUserProfileHistory = { onOpenUserProfileHistorySheet(true) },
                        onOpenSavedBookmarks = { onOpenVaultAndTools(true, 0) },
                        onOpenRankingLenses = { onOpenGogglesDialog(true) },
                        onOpenEngineSettings = { onOpenBackendConsole(true) },
                        onOpenAbout = { showAboutDialog = true },
                        onOpenPrivacyPolicy = { showPrivacyPolicyDialog = true },
                        onOpenVisualTabGrid = { showVisualTabGrid = true },
                        onOpenResearchCollections = { showResearchCollectionsDialog = true },
                        onSwitchTab = onSwitchTab,
                        onOpenNewContainerTab = {
                            onOpenNewTab("", "New ${controls.activeContainer.shortBadge} Tab", controls.activeContainer)
                        },
                        onPurgeSession = onPurgeSession,
                        onToggleTheme = onToggleDarkTheme,
                        recentHistoryQueries = searchHistory.map { it.queryText },
                        onOpenDirectSite = { title, url, domain ->
                            focusManager.clearFocus()
                            onClearAutocomplete()
                            onOpenFullBrowser(title, url, domain)
                        },
                        onSelectVerticalTopic = { vertical ->
                            focusManager.clearFocus()
                            onClearAutocomplete()
                            onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH)
                            onSelectVerticalTopic(vertical)
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (controls.workspaceMode != com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (controls.workspaceMode == com.example.data.remote.PivaWorkspaceMode.AI_CHATBOT) PivaIcons.PivaAi else PivaIcons.Compass,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (controls.workspaceMode == com.example.data.remote.PivaWorkspaceMode.AI_CHATBOT) "Piva AI" else "Deep Research",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            openClawInitialPrompt = ""
                                            openClawAttachedUrl = controls.attachedContextUrl.takeIf { it.isNotBlank() }
                                            showOpenClawAgent = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("ai_workspace_modes_nlp_button")
                                    ) {
                                        Icon(PivaIcons.WorkflowPulse, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Modes & NLP", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            firecrawlInitialUrl = controls.attachedContextUrl
                                            showFirecrawlStudio = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("ai_workspace_site_crawler_button")
                                    ) {
                                        Icon(PivaIcons.SiteRadar, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Crawl", style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(
                                        onClick = { onSelectWorkspaceMode(com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Search", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                        when (controls.workspaceMode) {
                            com.example.data.remote.PivaWorkspaceMode.AI_CHATBOT -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    PivaAiChatbotWorkspacePanel(
                                        messages = controls.aiChatMessages,
                                        isGenerating = controls.isGeneratingAiChat,
                                        webGroundingEnabled = controls.webGroundingEnabled,
                                        attachedContextUrl = controls.attachedContextUrl,
                                        selectedTemplate = controls.selectedPromptTemplate,
                                        isDarkTheme = controls.isDarkTheme,
                                        onToggleWebGrounding = onToggleWebGrounding,
                                        onUpdateAttachedUrl = onUpdateAttachedUrl,
                                        onSelectTemplate = onSelectPromptTemplate,
                                        onSendMessage = onSendAiChatMessage,
                                        onClearChat = onClearAiChat,
                                        selfTrainingState = selfTrainingState,
                                        studioState = PivaAiStudioUiState(
                                            activeTab = controls.activeAiStudioTab,
                                            chatSessions = controls.aiChatSessions,
                                            activeSessionId = controls.activeAiChatSessionId,
                                            chatAttachedImageBitmap = controls.chatAttachedImageBitmap,
                                            uploadedDocuments = controls.uploadedDocuments,
                                            isAnalyzingDocuments = controls.isAnalyzingDocuments,
                                            documentAnalysisMarkdown = controls.documentAnalysisMarkdown,
                                            documentAnalysisError = controls.documentAnalysisError,
                                            isGeneratingImage = controls.isGeneratingAiImage,
                                            imageGenError = controls.aiImageGenError,
                                            generatedImages = controls.generatedAiImages,
                                            imageEditSourceBitmap = controls.imageStudioEditSourceBitmap,
                                            activeVideoJob = controls.activeVideoProductionJob,
                                            videoReferenceBitmap = controls.videoStudioRefBitmap
                                        ),
                                        studioCallbacks = pivaAiStudioCallbacks,
                                        onOpenCitationPreview = { cit ->
                                            val matchDoc = cloudSearchDocuments.firstOrNull {
                                                it.url.equals(cit.url, ignoreCase = true) ||
                                                    it.canonicalUrl.equals(cit.url, ignoreCase = true)
                                            } ?: com.example.data.remote.CloudSearchDocument(
                                                id = "ai_cite_${cit.url.hashCode()}",
                                                url = cit.url,
                                                canonicalUrl = cit.url,
                                                title = cit.title,
                                                snippet = "Grounded reference from ${cit.domain}",
                                                domain = cit.domain,
                                                platform = cit.domain
                                            )
                                            onOpenSandboxPreview(matchDoc)
                                        }
                                    )
                                }
                            }

                            com.example.data.remote.PivaWorkspaceMode.DEEP_RESEARCH -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    PivaDeepResearchWorkspacePanel(
                                        report = controls.deepResearchReport,
                                        isRunning = controls.isRunningDeepResearch,
                                        currentQuery = controls.queryInput,
                                        isDarkTheme = controls.isDarkTheme,
                                        onRunResearch = { q: String -> onRunDeepResearch(q) },
                                        onOpenCitationPreview = { cit ->
                                            val matchDoc = cloudSearchDocuments.firstOrNull {
                                                it.url.equals(cit.url, ignoreCase = true) ||
                                                    it.canonicalUrl.equals(cit.url, ignoreCase = true)
                                            } ?: com.example.data.remote.CloudSearchDocument(
                                                id = "dr_cite_${cit.url.hashCode()}",
                                                url = cit.url,
                                                canonicalUrl = cit.url,
                                                title = cit.title,
                                                snippet = "Deep Research verified source from ${cit.domain}",
                                                domain = cit.domain,
                                                platform = cit.domain
                                            )
                                            onOpenSandboxPreview(matchDoc)
                                        }
                                    )
                                }
                            }

                            com.example.data.remote.PivaWorkspaceMode.HYBRID_SEARCH -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    when (uiState) {
                                        is SearchUiState.IdleHome -> {
                                            PivaBalancedHomeView(
                                                queryInput = controls.queryInput,
                                                autocompleteSuggestions = controls.autocompleteSuggestions,
                                                searchHistory = searchHistory,
                                                voiceStatusHint = voiceStatusHint,
                                                selectedSearchEngine = controls.selectedSearchEngine,
                                                cloudSearchDocuments = cloudSearchDocuments,
                                                indexedDocumentCount = indexedDocumentCount,
                                                frontierTelemetry = frontierTelemetry,
                                                selfTrainingState = selfTrainingState,
                                                isCrawlingUrl = controls.isCrawlingUrl,
                                                crawlerFeedback = controls.crawlerFeedback,
                                                activeFocusLens = activeFocusLens,
                                                onSelectSearchEngine = onSelectSearchEngine,
                                                onQueryChange = onQueryChange,
                                                onClearAutocomplete = onClearAutocomplete,
                                                onLaunchVoiceSearch = launchVoiceSearch,
                                                onFeelingCurious = {
                                                    focusManager.clearFocus()
                                                    onExecuteFeelingCurious()
                                                },
                                                onSearchSubmit = { q, sec ->
                                                    focusManager.clearFocus()
                                                    val cleaned = q.trim()
                                                    if (cleaned.isNotEmpty()) {
                                                        onExecuteSearch(cleaned, sec)
                                                    }
                                                },
                                                onSelectFocusLens = { lens ->
                                                    activeFocusLens = lens
                                                    val targetSection = when (lens) {
                                                        com.example.data.PivaFocusLens.TECHNICAL -> SearchSection.CODE
                                                        com.example.data.PivaFocusLens.NEWS -> SearchSection.NEWS
                                                        com.example.data.PivaFocusLens.ACADEMIC -> SearchSection.SCHOLAR
                                                        com.example.data.PivaFocusLens.LOCAL_NEARBY -> SearchSection.MAPS
                                                        com.example.data.PivaFocusLens.IMAGES -> SearchSection.IMAGES
                                                        com.example.data.PivaFocusLens.ALL,
                                                        com.example.data.PivaFocusLens.QUICK_ANSWERS -> SearchSection.WEBSITES
                                                    }
                                                    val q = controls.queryInput.trim()
                                                    if (q.isNotEmpty()) {
                                                        focusManager.clearFocus()
                                                        onExecuteSearch(q, targetSection)
                                                    } else {
                                                        onSelectSection(targetSection)
                                                    }
                                                },
                                                onDeleteSearchHistoryItem = onDeleteSearchHistoryItem,
                                                onClearSearchHistory = onClearSearchHistory,
                                                onOpenPrivacyHub = { onSetShowPrivacyDashboard(true, PrivacyHubTab.PRIVACY_DASHBOARD) },
                                                onOpenZeroLogProof = { onSetShowPrivacyDashboard(true, PrivacyHubTab.CRYPTO_PROOF) },
                                                onToggle24x7Crawler = onToggle24x7Crawler,
                                                onLaunchStarterPack = onLaunchStarterPack,
                                                onCrawlUrl = onCrawlUrl,
                                                onOpenIndexInspector = { showLocalIndexInspector = true },
                                                onOpenCrawlerAdmin = { onSetShowCrawlerAdmin(true) },
                                                onOpenBackendConsole = { onOpenBackendConsole(true) },
                                                selectedVerticalId = controls.selectedVerticalId,
                                                onSelectVerticalTopic = onSelectVerticalTopic,
                                                onApplyOperatorChip = onApplyOperatorChip,
                                                onOpenFullBrowser = onOpenFullBrowser,
                                                activeRegionPriority = controls.searchFilters.region,
                                                onSelectRegionPriority = onSelectRegionPriority,
                                                selectedCountryCode = controls.searchFilters.selectedCountryCode,
                                                onSelectWorldCountry = onSelectWorldCountry,
                                                onCrawlGlobalBatchNow = onCrawlGlobalBatchNow,
                                                onCrawlMasterDirectoryCategory = onCrawlMasterDirectoryCategory,
                                                onOpenFirecrawlStudio = {
                                                    firecrawlInitialUrl = ""
                                                    showFirecrawlStudio = true
                                                },
                                                onOpenOpenClawAgent = {
                                                    openClawInitialPrompt = ""
                                                    openClawAttachedUrl = null
                                                    showOpenClawAgent = true
                                                },
                                                onOpenBrowserWorkspace = {
                                                    onOpenBrowserWorkspace(true, 0)
                                                }
                                            )
                                        }

                                        is SearchUiState.Searching -> {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .widthIn(max = 760.dp)
                                                    .padding(horizontal = 16.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Spacer(modifier = Modifier.height(64.dp))
                                                CircularProgressIndicator(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(48.dp)
                                                )
                                                Spacer(modifier = Modifier.height(18.dp))
                                                Text(
                                                    text = "Searching Multi-Source Index…",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "Fetching official websites, original articles, images, videos, and verified sources for \"${uiState.query}\".",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(horizontal = 24.dp)
                                                )
                                            }
                                        }

                                        is SearchUiState.Error -> {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .widthIn(max = 760.dp)
                                                    .padding(16.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Spacer(modifier = Modifier.height(48.dp))
                                                Text(
                                                    text = "Unable to complete search",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = uiState.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                Button(onClick = { onExecuteSearch(uiState.query, null) }) {
                                                    Text("Retry Search")
                                                }
                                            }
                                        }

                                        is SearchUiState.Results -> {
                                            SearchResultsContainerView(
                                                response = uiState.response,
                                                controls = controls,
                                                pinnedUrlsSet = pinnedUrlsSet,
                                                cloudSearchDocuments = cloudSearchDocuments,
                                                onSetPivaCategoryPill = onSetPivaCategoryPill,
                                                onSelectSearchEngine = onSelectSearchEngine,
                                                onToggleDirectEngineWebViewMode = onToggleDirectEngineWebViewMode,
                                                onGenerateAiEnhancedSummary = onGenerateAiEnhancedSummary,
                                                onSeedTopicDataset = onSeedTopicDataset,
                                                onQueryChange = onQueryChange,
                                                onClearAutocomplete = onClearAutocomplete,
                                                onLaunchVoiceSearch = launchVoiceSearch,
                                                onExecuteSearch = { q, sec ->
                                                    focusManager.clearFocus()
                                                    onExecuteSearch(q, sec)
                                                },
                                                onSetPrimaryResultFilter = onSetPrimaryResultFilter,
                                                onSetSourcePortalChip = onSetSourcePortalChip,
                                                onAddCustomSourcePortal = onAddCustomSourcePortal,
                                                onSelectSection = onSelectSection,
                                                onSetSortOrder = onSetSortOrder,
                                                onSetDomainScopeFilter = onSetDomainScopeFilter,
                                                onSelectGogglePreset = onSelectGogglePreset,
                                                onOpenGogglesDialog = { onOpenGogglesDialog(true) },
                                                onToggleVerbatimExactMatch = onToggleVerbatimExactMatch,
                                                onSetSourceFilter = onSetSourceFilter,
                                                onToggleScoreFormula = onToggleScoreFormula,
                                                onOpenBackendConsole = { onOpenBackendConsole(true) },
                                                onOpenReader = { title, url, domain ->
                                                    if (url.substringBefore("?").lowercase().endsWith(".pdf")) {
                                                        onSetShowPdfReader(true, url)
                                                    } else {
                                                        onOpenReader(title, url, domain)
                                                    }
                                                },
                                                onOpenFullBrowser = { title, url, domain ->
                                                    if (url.substringBefore("?").lowercase().endsWith(".pdf")) {
                                                        onSetShowPdfReader(true, url)
                                                    } else {
                                                        onOpenFullBrowser(title, url, domain)
                                                    }
                                                },
                                                onOpenInNewContainerTab = { url, title ->
                                                    onOpenNewTab(url, title, controls.activeContainer)
                                                },
                                                onOpenImageLightbox = onOpenImageLightbox,
                                                onOpenVideoPlayer = onOpenVideoPlayer,
                                                onOpenScholarCitation = onOpenScholarCitation,
                                                onTogglePinItem = onTogglePinItem,
                                                onOpenSandboxPreview = onOpenSandboxPreview,
                                                onUpdateSearchFilters = onUpdateSearchFilters,
                                                onOpenSuperHubTab = { tab -> onSetShowSuperHub(true, tab) },
                                                onOpenPrivacyHubTab = { tab -> onSetShowPrivacyDashboard(true, tab) },
                                                onOpenCyberShield = { onSetShowCyberShield(true, CyberHubTab.CYBER_SHIELD) },
                                                onRefreshLiveWeather = onRefreshLiveWeather,
                                                onQuickSaveToCollectionAndOffline = onQuickSaveToCollectionAndOffline,
                                                onSelectVerticalTopic = onSelectVerticalTopic,
                                                onSetVerticalQuickFilter = onSetVerticalQuickFilter,
                                                onApplyOperatorChip = onApplyOperatorChip,
                                                onRunProgressiveLocalMaps = onRunProgressiveLocalMaps,
                                                onGeocodeAndRunProgressiveMaps = onGeocodeAndRunProgressiveMaps
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
            }
        }
    }
}

@Composable
private fun ZeroTraceBottomCommandDock(
    isHome: Boolean,
    openTabCount: Int,
    activeGoggle: BraveGogglePreset,
    onHomeOmnibarClick: () -> Unit,
    onOpenTabsDrawer: () -> Unit,
    onOpenGogglesStudio: () -> Unit,
    onOpenShieldsHub: () -> Unit,
    onOpenVaultAndConfig: () -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        tonalElevation = 6.dp
    ) {
        NavigationBarItem(
            selected = isHome,
            onClick = onHomeOmnibarClick,
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_vector_omnibar_compass),
                    contentDescription = "Search Home",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
            },
            label = { Text("Search", style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.testTag("bottom_dock_omnibar")
        )
        NavigationBarItem(
            selected = false,
            onClick = onOpenTabsDrawer,
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_vector_container_cube),
                    contentDescription = "Browser Tabs",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
            },
            label = { Text("Tabs ($openTabCount)", style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.testTag("bottom_dock_tabs")
        )
        NavigationBarItem(
            selected = activeGoggle != BraveGogglePreset.ALL_WEB_NEUTRAL,
            onClick = onOpenGogglesStudio,
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_vector_goggles_lens),
                    contentDescription = "Ranking Lenses",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
            },
            label = { Text(activeGoggle.shortBadge, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
            modifier = Modifier.testTag("bottom_dock_goggles")
        )
        NavigationBarItem(
            selected = false,
            onClick = onOpenShieldsHub,
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_vector_shield_quantum),
                    contentDescription = "Privacy Protection",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
            },
            label = { Text("Privacy", style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.testTag("bottom_dock_shields")
        )
        NavigationBarItem(
            selected = false,
            onClick = onOpenVaultAndConfig,
            icon = {
                Icon(
                    imageVector = Icons.Default.Bookmark,
                    contentDescription = "Saved Bookmarks",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            },
            label = { Text("Saved", style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.testTag("bottom_dock_vault")
        )
    }
}

@Composable
private fun ZeroTraceTopHeaderBar(
    isHome: Boolean,
    isDarkTheme: Boolean,
    queryInput: String,
    autocompleteSuggestions: List<String>,
    openTabs: List<BrowserTabSession>,
    activeTabId: String,
    activeContainer: BrowserContainerProfile,
    onOpenNavDrawer: () -> Unit = {},
    onBrandClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onOpenBrowserWorkspace: (Int) -> Unit,
    onOpenUserProfileHistory: () -> Unit = {},
    onOpenSavedBookmarks: () -> Unit = {},
    onOpenRankingLenses: () -> Unit = {},
    onOpenEngineSettings: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenVisualTabGrid: () -> Unit = {},
    onOpenResearchCollections: () -> Unit = {},
    onSwitchTab: (String) -> Unit,
    onOpenNewContainerTab: () -> Unit,
    onPurgeSession: () -> Unit,
    onToggleTheme: () -> Unit,
    recentHistoryQueries: List<String> = emptyList(),
    onOpenDirectSite: (title: String, url: String, domain: String) -> Unit = { _, _, _ -> },
    onSelectVerticalTopic: (com.example.data.PivaVerticalId) -> Unit = {}
) {
    var showOverflowMenu by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Clean Minimal Top Bar: Unified Tools Drawer + Brand + Theme Toggle + Overflow Menu (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenNavDrawer,
                        modifier = Modifier.testTag("open_navigation_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Open Unified Tools Drawer",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clickable(onClick = onBrandClick)
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("brand_home_button")
                    ) {
                        androidx.compose.foundation.Image(
                            painter = painterResource(id = R.drawable.piva_app_logo),
                            contentDescription = "Piva Search",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                        )
                        Text(
                            text = "Piva Search",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeTabIsIncognito = openTabs.firstOrNull { it.tabId == activeTabId }?.isIncognito == true
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = onOpenVisualTabGrid)
                            .testTag("header_visual_tab_grid_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (activeTabIsIncognito) Color(0xFF9333EA).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.5.dp,
                                if (activeTabIsIncognito) Color(0xFF9333EA) else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (activeTabIsIncognito) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Private Incognito Tab Active",
                                        tint = Color(0xFF9333EA),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = "${openTabs.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (activeTabIsIncognito) Color(0xFF9333EA) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("toggle_theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle theme",
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("header_more_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options and settings",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Research Collections (MD / PDF)") },
                                leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenResearchCollections()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Visual Tab Grid & Private Tabs") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenVisualTabGrid()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Index & Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenEngineSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Search History") },
                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenUserProfileHistory()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Saved Bookmarks") },
                                leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSavedBookmarks()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Reset Session") },
                                leadingIcon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onPurgeSession()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("About") },
                                leadingIcon = { Icon(Icons.Default.HelpOutline, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenAbout()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Privacy Policy") },
                                leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenPrivacyPolicy()
                                }
                            )
                        }
                    }
                }
            }

            // On Results Screen (!isHome): Render a large, full-width, easily erasable Search Bar + Search Now Button
            if (!isHome) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Search technical docs, news, papers, or URL…",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            if (queryInput.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        onQueryChange("")
                                        onClearAutocomplete()
                                    },
                                    modifier = Modifier.testTag("clear_results_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Erase search bar",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onLaunchVoiceSearch,
                                modifier = Modifier.testTag("voice_search_results_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Voice search",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Button(
                                onClick = {
                                    val target = queryInput.trim()
                                    if (target.isNotEmpty()) {
                                        onSearchSubmit(target)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("results_search_now_button")
                            ) {
                                Text(
                                    text = "Search",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val target = queryInput.trim()
                            if (target.isNotEmpty()) {
                                onSearchSubmit(target)
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("results_search_input")
                )

                val richResultsSuggestions = remember(queryInput, autocompleteSuggestions, recentHistoryQueries) {
                    if (autocompleteSuggestions.isEmpty() && queryInput.trim().length < 2) {
                        emptyList()
                    } else if (autocompleteSuggestions.isEmpty()) {
                        emptyList()
                    } else {
                        com.example.data.PivaInstantAutocompleteEngine.buildRichSuggestions(
                            rawInput = queryInput,
                            liveQuerySuggestions = autocompleteSuggestions,
                            recentHistoryQueries = recentHistoryQueries
                        )
                    }
                }
                PivaRichAutocompleteDropdown(
                    items = richResultsSuggestions,
                    onRunSearch = { s -> onSearchSubmit(s) },
                    onFillQuery = { s ->
                        onQueryChange(s)
                        onClearAutocomplete()
                    },
                    onOpenDirectSite = onOpenDirectSite,
                    onSelectVertical = onSelectVerticalTopic,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveAutocompleteDropdownCard(
    suggestions: List<String>,
    onSelectSuggestion: (String) -> Unit,
    onFillSuggestion: (String) -> Unit
) {
    AnimatedVisibility(visible = suggestions.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .testTag("autocomplete_dropdown_card")
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "REAL-TIME SEARCH SUGGESTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Instant Autocomplete",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                suggestions.forEachIndexed { idx, suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSuggestion(suggestion) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onFillSuggestion(suggestion) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NorthWest,
                                contentDescription = "Insert suggestion into search bar",
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (idx < suggestions.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlainPrivacyHomeView(
    queryInput: String,
    autocompleteSuggestions: List<String>,
    searchHistory: List<SearchHistoryEntity>,
    sourcePortals: List<CustomSourcePortal>,
    voiceStatusHint: String?,
    activeContainer: BrowserContainerProfile,
    activeGogglePreset: BraveGogglePreset,
    activePivaCategoryPill: com.example.data.remote.PivaCategoryPill = com.example.data.remote.PivaCategoryPill.ALL,
    selectedSearchEngine: com.example.data.remote.SearchEngineProvider = com.example.data.remote.SearchEngineProvider.PIVA_PRIVATE,
    directEngineWebViewMode: Boolean = false,
    cloudSearchDocuments: List<com.example.data.remote.CloudSearchDocument> = emptyList(),
    pinnedUrlsSet: Set<String> = emptySet(),
    onSetPivaCategoryPill: (com.example.data.remote.PivaCategoryPill) -> Unit = {},
    onSelectSearchEngine: (com.example.data.remote.SearchEngineProvider) -> Unit = {},
    onToggleDirectEngineWebViewMode: (Boolean) -> Unit = {},
    onOpenSiteScanner: () -> Unit = {},
    onOpenPowerSuite: () -> Unit = {},
    speedDialTiles: List<com.example.data.SpeedDialTile> = emptyList(),
    onAddSpeedDialTile: (String, String) -> Unit = { _, _ -> },
    onRemoveSpeedDialTile: (String) -> Unit = {},
    onOpenSuperHub: (SuperHubTab) -> Unit = {},
    onOpenCrawlAndSeedModal: () -> Unit = {},
    onSeedTopicDataset: (String) -> Unit = {},
    onTogglePinItem: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onFeelingCurious: () -> Unit,
    onSearchSubmit: (String, SearchSection?) -> Unit,
    onOpenPortalWebsite: (String, String) -> Unit,
    onAddCustomSourcePortal: (String, String) -> Unit,
    onRemoveCustomSourcePortal: (String) -> Unit,
    onDeleteSearchHistoryItem: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenUserProfileHistory: () -> Unit = {},
    onSelectGogglePreset: (BraveGogglePreset) -> Unit,
    onOpenGogglesDialog: () -> Unit,
    onOpenBrowserWorkspace: (Int) -> Unit,
    onOpenPdfReader: () -> Unit = {},
    onOpenCyberShield: (CyberHubTab) -> Unit = {},
    onOpenPrivacyHub: () -> Unit = {},
    onOpenZkSyncAndMcp: (PivaSyncAndMcpTab) -> Unit = {}
) {
    val activeTopic = queryInput
        .replace(Regex("![a-zA-Z]+\\s*"), "")
        .replace(Regex("site:[^\\s]+\\s*"), "")
        .trim()
        .ifBlank { "Nepal" }

    var showEngineDropdown by remember { mutableStateOf(false) }
    var showIndexedPreview by remember { mutableStateOf(false) }
    var activeSortMode by remember { mutableStateOf(com.example.data.remote.PivaSortMode.RANKED) }
    var activePlatformFilter by remember { mutableStateOf(com.example.data.remote.PivaPlatformFilter.ALL) }
    var activeTimeRangeFilter by remember { mutableStateOf(com.example.data.remote.PivaTimeRangeFilter.ANY_TIME) }
    var activeSearchLens by remember { mutableStateOf(com.example.data.remote.PivaSearchLens.BALANCED) }
    var rankingWeights by remember { mutableStateOf(com.example.data.remote.PivaRankingWeights()) }

    val homeRankedResults = remember(
        showIndexedPreview,
        cloudSearchDocuments,
        activeTopic,
        activePivaCategoryPill,
        activeSortMode,
        activePlatformFilter,
        activeTimeRangeFilter,
        activeSearchLens,
        rankingWeights
    ) {
        if (!showIndexedPreview) emptyList() else {
            com.example.data.remote.PivaSearchBotEngine.rankSearchResults(
                documents = cloudSearchDocuments,
                rawQuery = activeTopic,
                categoryPill = activePivaCategoryPill,
                sortMode = activeSortMode,
                platformFilter = activePlatformFilter,
                timeRangeFilter = activeTimeRangeFilter,
                searchLens = activeSearchLens,
                rankingWeights = rankingWeights
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Clean Minimalist Hero Brand + Single-Tap Engine Selector + Pill Search Omnibox
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Piva",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box {
                        Surface(
                            onClick = { showEngineDropdown = true },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.testTag("home_engine_selector_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PivaBrandLogoBadge(
                                    domain = selectedSearchEngine.domain,
                                    brandName = selectedSearchEngine.displayName,
                                    size = 16.dp
                                )
                                Text(
                                    text = selectedSearchEngine.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Choose search engine",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showEngineDropdown,
                            onDismissRequest = { showEngineDropdown = false }
                        ) {
                            com.example.data.remote.SearchEngineProvider.entries.forEach { engine ->
                                DropdownMenuItem(
                                    text = { Text(engine.displayName) },
                                    leadingIcon = {
                                        PivaBrandLogoBadge(
                                            domain = engine.domain,
                                            brandName = engine.displayName,
                                            size = 18.dp
                                        )
                                    },
                                    onClick = {
                                        onSelectSearchEngine(engine)
                                        showEngineDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Clean Flagship Pill Search Bar (Omnibox) with inline Clear, Voice, & Go Button
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Search privately or enter URL…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            if (queryInput.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        onQueryChange("")
                                        onClearAutocomplete()
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("clear_home_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Erase search text",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onLaunchVoiceSearch,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("voice_search_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Voice search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    val targetQ = queryInput.trim().ifBlank { "Nepal" }
                                    onSearchSubmit(targetQ, null)
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("home_search_submit_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Search Now",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val target = queryInput.trim().ifBlank { "Nepal" }
                            onSearchSubmit(target, null)
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(28.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )

                // Live Autocomplete Dropdown
                LiveAutocompleteDropdownCard(
                    suggestions = autocompleteSuggestions,
                    onSelectSuggestion = { suggestion -> onSearchSubmit(suggestion, null) },
                    onFillSuggestion = { suggestion ->
                        onQueryChange(suggestion)
                        onClearAutocomplete()
                    }
                )

                if (!voiceStatusHint.isNullOrBlank()) {
                    Text(
                        text = voiceStatusHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                // Privacy Stats Pill directly on the Home Screen (zero-friction launch -> 5-Card Dashboard)
                val homePrivacyStats by com.example.data.PivaPrivacyTelemetryStore.telemetry.collectAsState()
                val homeEcoState by com.example.data.PivaBrowserEcosystemStore.state.collectAsState()
                val totalShielded = homePrivacyStats.totalBlockedTrackers +
                    homePrivacyStats.trackingParamsStripped +
                    homeEcoState.shieldStats.adsBlocked +
                    homeEcoState.shieldStats.trackersBlocked
                Surface(
                    onClick = onOpenPrivacyHub,
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF10B981).copy(alpha = 0.12f),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .border(1.dp, Color(0xFF10B981).copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                        .testTag("home_privacy_stats_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Privacy shield status",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Shield Active • $totalShielded Blocked • ${homeEcoState.workspaces.size} Local Workspaces",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 2. Clean 4-Column Quick Action Dock (Shield | PDF | ZK Sync | Privacy)
        item(key = "home_clean_quick_dock") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeQuickDockTile(
                    icon = Icons.Default.Shield,
                    label = "Shield",
                    accent = Color(0xFF10B981),
                    testTagName = "home_dock_cyber_shield",
                    onClick = { onOpenCyberShield(CyberHubTab.CYBER_SHIELD) },
                    modifier = Modifier.weight(1f)
                )
                HomeQuickDockTile(
                    icon = Icons.Default.PictureAsPdf,
                    label = "PDF",
                    accent = Color(0xFFEF4444),
                    testTagName = "home_dock_pdf_reader",
                    onClick = onOpenPdfReader,
                    modifier = Modifier.weight(1f)
                )
                HomeQuickDockTile(
                    icon = Icons.Default.Lock,
                    label = "ZK Sync",
                    accent = Color(0xFFA78BFA),
                    testTagName = "home_dock_zk_sync",
                    onClick = { onOpenZkSyncAndMcp(PivaSyncAndMcpTab.ZK_BOOKMARK_SYNC) },
                    modifier = Modifier.weight(1f)
                )
                HomeQuickDockTile(
                    icon = Icons.Default.VerifiedUser,
                    label = "Privacy",
                    accent = Color(0xFFA855F7),
                    testTagName = "home_dock_privacy_hub",
                    onClick = onOpenPrivacyHub,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Speed Dial Shortcuts Card
        item(key = "home_speed_dial_super_hub_card") {
            PivaSpeedDialHomeCard(
                tiles = speedDialTiles,
                onOpenTile = { tile -> onOpenPortalWebsite(tile.title, tile.url) },
                onAddTile = onAddSpeedDialTile,
                onRemoveTile = onRemoveSpeedDialTile,
                onOpenSuperHub = onOpenSuperHub
            )
        }

        // 4. Compact Optional Collapsible Indexed Web Preview (keeps Home spacious & uncluttered)
        item(key = "home_indexed_preview_toggle") {
            Surface(
                onClick = { showIndexedPreview = !showIndexedPreview },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_toggle_indexed_preview")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PivaBot Local Index (${cloudSearchDocuments.size} docs)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tap to ${if (showIndexedPreview) "hide" else "preview"} ranked index or crawl sites",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (showIndexedPreview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle index preview"
                    )
                }
            }
        }

        if (showIndexedPreview) {
            itemsIndexed(
                homeRankedResults.take(4),
                key = { idx, item -> "home_ranked_${idx}_${item.document.canonicalUrl}" }
            ) { idx, rankedItem ->
                val isPinned = rankedItem.document.canonicalUrl.lowercase() in pinnedUrlsSet ||
                    rankedItem.document.url.lowercase() in pinnedUrlsSet
                PivaLivePreviewResultCard(
                    rankedDoc = rankedItem,
                    rankPosition = idx,
                    isBookmarked = isPinned,
                    highlightQuery = activeTopic,
                    onFilterByDomain = { domain ->
                        rankingWeights = rankingWeights.copy(customBoostDomain = domain)
                    },
                    onOpenInReader = { title, url, _ ->
                        onOpenPortalWebsite(title, url)
                    },
                    onToggleBookmark = { doc ->
                        onTogglePinItem(
                            doc.canonicalUrl.ifBlank { doc.url },
                            doc.title,
                            doc.domain,
                            doc.snippet,
                            "WEBSITE",
                            doc.platform
                        )
                    }
                )
            }
        }

        // 2. Local Search History Feature (Room Database) with 1-Tap Clear Option for Privacy
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        RoundedCornerShape(18.dp)
                    )
                    .testTag("room_search_history_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recent Search History",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = onOpenUserProfileHistory,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("open_profile_history_sheet_button")
                            ) {
                                Text(
                                    text = "Profile & Full History (${searchHistory.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (searchHistory.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearSearchHistory,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("clear_search_history_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search history",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Clear All",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (searchHistory.isEmpty()) {
                        Text(
                            text = "No saved searches yet. Your previous search queries are stored locally on your device using Room Database and can be cleared anytime.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            searchHistory.take(8).forEach { historyItem ->
                                Surface(
                                    onClick = { onSearchSubmit(historyItem.queryText, null) },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("history_item_${historyItem.normalizedQuery.replace(" ", "_")}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = historyItem.queryText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (historyItem.resultCount > 0) {
                                                    Text(
                                                        text = "${historyItem.resultCount} indexed results",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onQueryChange(historyItem.queryText) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.NorthWest,
                                                    contentDescription = "Edit query in search bar",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onDeleteSearchHistoryItem(historyItem.normalizedQuery)
                                                },
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .testTag("delete_history_item_${historyItem.normalizedQuery.replace(" ", "_")}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove query from history",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Customizable Multi-Source Search Portals (Google, Wikipedia, Britannica, Investopedia, W3Schools, BBC, YouTube, GitHub + User-Added Portals)
        item {
            var showAddPortalForm by remember { mutableStateOf(false) }
            var newPortalName by remember { mutableStateOf("") }
            var newPortalUrl by remember { mutableStateOf("") }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Multi-Source Portals (Tap to Open Website or Search)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap any portal to view its website directly, or add Facebook, Microsoft, Nabil Bank & more",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        onClick = { showAddPortalForm = !showAddPortalForm },
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("toggle_add_source_portal_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add portal",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (showAddPortalForm) "Close" else "Add Portal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showAddPortalForm) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Add a Website or Platform to Your Multi-Source Portals",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newPortalName,
                                    onValueChange = { newPortalName = it },
                                    placeholder = { Text("Name (e.g. Facebook, Nabil Bank)", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_portal_name_input")
                                )
                                OutlinedTextField(
                                    value = newPortalUrl,
                                    onValueChange = { newPortalUrl = it },
                                    placeholder = { Text("URL (e.g. facebook.com)", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("new_portal_url_input")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AssistChip(
                                        onClick = {
                                            onAddCustomSourcePortal("Facebook", "https://www.facebook.com")
                                            showAddPortalForm = false
                                        },
                                        label = { Text("+ Facebook", style = MaterialTheme.typography.labelSmall) }
                                    )
                                    AssistChip(
                                        onClick = {
                                            onAddCustomSourcePortal("Microsoft", "https://www.microsoft.com")
                                            showAddPortalForm = false
                                        },
                                        label = { Text("+ Microsoft", style = MaterialTheme.typography.labelSmall) }
                                    )
                                    AssistChip(
                                        onClick = {
                                            onAddCustomSourcePortal("Nabil Bank", "https://www.nabilbank.com")
                                            showAddPortalForm = false
                                        },
                                        label = { Text("+ Nabil Bank", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (newPortalName.isNotBlank() && newPortalUrl.isNotBlank()) {
                                            onAddCustomSourcePortal(newPortalName, newPortalUrl)
                                            newPortalName = ""
                                            newPortalUrl = ""
                                            showAddPortalForm = false
                                        }
                                    },
                                    modifier = Modifier.testTag("confirm_add_portal_button")
                                ) {
                                    Text("Save Portal", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columnsCount = when {
                        maxWidth < 380.dp -> 3
                        maxWidth < 680.dp -> 4
                        else -> 6
                    }
                    val dialRows = sourcePortals.chunked(columnsCount)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        dialRows.forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowTiles.forEach { portal ->
                                    Surface(
                                        onClick = {
                                            if (queryInput.trim().isNotEmpty()) {
                                                onSearchSubmit("${queryInput.trim()} ${portal.name}", SearchSection.WEBSITES)
                                            } else {
                                                onOpenPortalWebsite(portal.name, portal.homeUrl)
                                            }
                                        },
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("source_portal_tile_${portal.name.lowercase().replace(" ", "_")}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            PivaBrandLogoBadge(
                                                domain = portal.domain,
                                                brandName = portal.name,
                                                size = 40.dp
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = portal.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = portal.domain,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (rowTiles.size < columnsCount) {
                                    repeat(columnsCount - rowTiles.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. One-Tap Popular Search Topics
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Popular Topics",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SUGGESTED_PRIVACY_QUERIES.forEach { suggestion ->
                        AssistChip(
                            onClick = { onSearchSubmit(suggestion, null) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("suggestion_chip_${suggestion.replace(" ", "_")}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleAdvancedSearchDialog(
    initialQuery: String,
    onDismiss: () -> Unit,
    onApplyAdvancedQuery: (String) -> Unit
) {
    var allWords by remember { mutableStateOf(initialQuery.replace(Regex("(site|inurl|intitle|filetype):[^\\s]+"), "").trim().ifBlank { "access control" }) }
    var exactPhrase by remember { mutableStateOf("") }
    var excludedWords by remember { mutableStateOf("") }
    var siteDomain by remember { mutableStateOf("") }
    var inTitleWord by remember { mutableStateOf("") }
    var inUrlWord by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Google-Style Advanced Search Builder",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close advanced search")
                    }
                }

                OutlinedTextField(
                    value = allWords,
                    onValueChange = { allWords = it },
                    label = { Text("All these words (Core Subject)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = exactPhrase,
                    onValueChange = { exactPhrase = it },
                    label = { Text("Exact word or phrase (\"...\")") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = excludedWords,
                    onValueChange = { excludedWords = it },
                    label = { Text("None of these words (-exclude)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = siteDomain,
                    onValueChange = { siteDomain = it },
                    label = { Text("Site or domain (e.g. wikipedia.org, britannica.com, .edu)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inTitleWord,
                        onValueChange = { inTitleWord = it },
                        label = { Text("intitle: keyword") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = inUrlWord,
                        onValueChange = { inUrlWord = it },
                        label = { Text("inurl: keyword") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        val built = buildString {
                            if (allWords.isNotBlank()) append(allWords.trim()).append(" ")
                            if (exactPhrase.isNotBlank()) append("\"${exactPhrase.trim()}\" ")
                            if (excludedWords.isNotBlank()) {
                                excludedWords.trim().split(Regex("\\s+")).forEach { w ->
                                    if (w.isNotBlank()) append("-${w.removePrefix("-")} ")
                                }
                            }
                            if (siteDomain.isNotBlank()) append("site:${siteDomain.trim().removePrefix("site:")} ")
                            if (inTitleWord.isNotBlank()) append("intitle:${inTitleWord.trim().removePrefix("intitle:")} ")
                            if (inUrlWord.isNotBlank()) append("inurl:${inUrlWord.trim().removePrefix("inurl:")} ")
                        }.trim().ifBlank { "what is access" }
                        onDismiss()
                        onApplyAdvancedQuery(built)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apply_advanced_search_button")
                ) {
                    Text("Run Verified Advanced Search")
                }
            }
        }
    }
}

@Composable
private fun SearchResultsContainerView(
    response: FederatedSearchResponse,
    controls: EphemeralSearchControlsState,
    pinnedUrlsSet: Set<String>,
    cloudSearchDocuments: List<com.example.data.remote.CloudSearchDocument> = emptyList(),
    onSetPivaCategoryPill: (com.example.data.remote.PivaCategoryPill) -> Unit = {},
    onSelectSearchEngine: (com.example.data.remote.SearchEngineProvider) -> Unit = {},
    onToggleDirectEngineWebViewMode: (Boolean) -> Unit = {},
    onGenerateAiEnhancedSummary: (String) -> Unit = {},
    onSeedTopicDataset: (String) -> Unit = {},
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onExecuteSearch: (String?, SearchSection?) -> Unit,
    onSetPrimaryResultFilter: (PrimaryResultFilter) -> Unit,
    onSetSourcePortalChip: (SourcePortalFilterChip) -> Unit,
    onAddCustomSourcePortal: (String, String) -> Unit,
    onSelectSection: (SearchSection) -> Unit,
    onSetSortOrder: (ResultSortOrder) -> Unit,
    onSetDomainScopeFilter: (DomainScopeFilter) -> Unit,
    onSelectGogglePreset: (BraveGogglePreset) -> Unit,
    onOpenGogglesDialog: () -> Unit,
    onToggleVerbatimExactMatch: () -> Unit,
    onSetSourceFilter: (String?) -> Unit,
    onToggleScoreFormula: () -> Unit,
    onOpenBackendConsole: () -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = { t, u, s -> onOpenReader(t, u, s) },
    onOpenInNewContainerTab: (String, String) -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onOpenScholarCitation: (ScholarPaperSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit,
    onOpenSandboxPreview: (com.example.data.remote.CloudSearchDocument) -> Unit = {},
    onUpdateSearchFilters: ((com.example.data.AdvancedSearchFilterState) -> com.example.data.AdvancedSearchFilterState) -> Unit = {},
    onOpenSuperHubTab: (SuperHubTab) -> Unit = {},
    onOpenPrivacyHubTab: (PrivacyHubTab) -> Unit = {},
    onOpenCyberShield: () -> Unit = {},
    onRefreshLiveWeather: (String) -> Unit = {},
    onQuickSaveToCollectionAndOffline: (String, String, String) -> Unit = { _, _, _ -> },
    onSelectVerticalTopic: (com.example.data.PivaVerticalId?) -> Unit = {},
    onSetVerticalQuickFilter: (String?) -> Unit = {},
    onApplyOperatorChip: (String) -> Unit = {},
    onRunProgressiveLocalMaps: (String, Double, Double) -> Unit = { _, _, _ -> },
    onGeocodeAndRunProgressiveMaps: (String, String) -> Unit = { _, _ -> }
) {
    var activeSortMode by remember { mutableStateOf(com.example.data.remote.PivaSortMode.RANKED) }
    var activePlatformFilter by remember { mutableStateOf(com.example.data.remote.PivaPlatformFilter.ALL) }
    var activeTimeRangeFilter by remember { mutableStateOf(com.example.data.remote.PivaTimeRangeFilter.ANY_TIME) }
    var activeSearchLens by remember { mutableStateOf(com.example.data.remote.PivaSearchLens.BALANCED) }
    var rankingWeights by remember { mutableStateOf(com.example.data.remote.PivaRankingWeights()) }
    var serpQuickPeekTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSerpFiltersPanel by remember { mutableStateOf(false) }
    var showSerpEngineMenu by remember { mutableStateOf(false) }
    var showSocialFeedTab by remember(response.query) { mutableStateOf(false) }
    // 0 = In-App Tabbed Browser (Default), 1 = Distraction-Free Reader, 2 = External System Browser
    var linkOpenModeIndex by remember { mutableStateOf(0) }
    val serpContext = LocalContext.current

    val openLinkExternally: (String) -> Unit = { url ->
        runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            serpContext.startActivity(viewIntent)
        }
    }
    val effectiveOpenReader: (String, String, String) -> Unit = { title, url, src ->
        when (linkOpenModeIndex) {
            2 -> openLinkExternally(url)
            else -> onOpenReader(title, url, src)
        }
    }
    val effectiveOpenBrowser: (String, String, String) -> Unit = { title, url, src ->
        when (linkOpenModeIndex) {
            1 -> onOpenReader(title, url, src)
            2 -> openLinkExternally(url)
            else -> onOpenFullBrowser(title, url, src)
        }
    }

    serpQuickPeekTarget?.let { (qpTitle, qpUrl) ->
        PivaQuickPeekBrowserBottomSheet(
            title = qpTitle,
            url = qpUrl,
            onOpenFullBrowser = { title, url, domain ->
                serpQuickPeekTarget = null
                effectiveOpenBrowser(title, url, domain)
            },
            onDismiss = { serpQuickPeekTarget = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 860.dp)
    ) {
        if (controls.isRefreshingLiveNodes) {
            LinearProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        val socialDomains = remember {
            setOf(
                "linkedin.com", "reddit.com", "old.reddit.com", "x.com", "twitter.com",
                "threads.net", "facebook.com", "m.facebook.com",
                "youtube.com", "youtu.be", "tiktok.com",
                "news.ycombinator.com", "stackoverflow.com", "mastodon.social", "bsky.app"
            )
        }
        val socialWebsiteMatches = remember(response.websites) {
            response.websites.filter { w ->
                val d = w.domain.lowercase().removePrefix("www.")
                socialDomains.any { s -> d == s || d.endsWith(".$s") } ||
                    com.example.data.PivaHighAuthorityCategoryIndex.isSocialMediaOrForumSite(
                        domain = w.domain,
                        sourceNode = w.sourceNode,
                        tags = w.tags
                    ) ||
                    w.sourceNode.contains("LinkedIn", ignoreCase = true) ||
                    w.sourceNode.contains("Reddit", ignoreCase = true) ||
                    w.sourceNode.contains("Social", ignoreCase = true) ||
                    w.sourceNode.contains("YouTube", ignoreCase = true) ||
                    w.sourceNode.contains("Hacker News", ignoreCase = true)
            }
        }
        val dedicatedGovernmentSites = remember(response.governmentSites, response.websites) {
            if (response.governmentSites.isNotEmpty()) {
                response.governmentSites
            } else {
                response.websites.filter { site ->
                    com.example.data.PivaHighAuthorityCategoryIndex.isGovernmentSite(
                        domain = site.domain,
                        url = site.url,
                        sourceNode = site.sourceNode,
                        tags = site.tags
                    )
                }
            }
        }
        val cleanWebTabCount = remember(response.websites) {
            val separated = response.websites.filterNot { site ->
                com.example.data.PivaHighAuthorityCategoryIndex.isSocialMediaOrForumSite(
                    domain = site.domain,
                    sourceNode = site.sourceNode,
                    tags = site.tags
                ) ||
                    com.example.data.PivaHighAuthorityCategoryIndex.isGovernmentSite(
                        domain = site.domain,
                        url = site.url,
                        sourceNode = site.sourceNode,
                        tags = site.tags
                    ) ||
                    com.example.data.PivaHighAuthorityCategoryIndex.isNewsPublisherOrBreakingPost(
                        domain = site.domain,
                        url = site.url,
                        sourceNode = site.sourceNode,
                        tags = site.tags
                    )
            }
            if (separated.size >= 2) separated.size else response.websites.size
        }
        val socialFeedCount = remember(response.socialPosts, socialWebsiteMatches, response.qaDiscussions) {
            val urls = LinkedHashSet<String>()
            response.socialPosts.forEach { urls.add(it.url.lowercase()) }
            socialWebsiteMatches.forEach { urls.add(it.url.lowercase()) }
            response.qaDiscussions.forEach { urls.add(it.url.lowercase()) }
            urls.size
        }

        val activeFilterCount = remember(
            controls.searchFilters,
            controls.selectedSearchEngine,
            controls.selectedSourcePortalChip,
            activeSortMode,
            activePlatformFilter
        ) {
            var count = 0
            val f = controls.searchFilters
            if (f.region != com.example.data.SearchRegionFilter.GLOBAL) count++
            if (f.timeRange != com.example.data.SearchTimeRange.ANY_TIME) count++
            if (f.fileTypeFilter.isNotBlank()) count++
            if (f.safeSearch != com.example.data.SafeSearchLevel.MODERATE) count++
            if (controls.selectedSearchEngine != com.example.data.remote.SearchEngineProvider.PIVA_PRIVATE) count++
            if (controls.selectedSourcePortalChip != SourcePortalFilterChip.ALL_PORTALS) count++
            if (activeSortMode != com.example.data.remote.PivaSortMode.RANKED) count++
            if (activePlatformFilter != com.example.data.remote.PivaPlatformFilter.ALL) count++
            count
        }

        val privacyTelemetry by com.example.data.PivaPrivacyTelemetryStore.telemetry.collectAsState()
        val blockedTotal = privacyTelemetry.totalBlockedTrackers + privacyTelemetry.trackingParamsStripped

        // Unified Clean Adaptive Navigation Header (Web | Images | Videos | Government | News | Social | Code | Scholar | Q&A | Books | Audio | Maps | Data)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryTabs = listOf(
                        Triple("all", "Web ($cleanWebTabCount)", Icons.Default.Language),
                        Triple("images", "Images (${response.images.size})", Icons.Default.Image),
                        Triple("videos", "Videos (${response.videos.size})", Icons.Default.OndemandVideo),
                        Triple("government", "Government (${dedicatedGovernmentSites.size})", Icons.Default.AccountBalance),
                        Triple("news", "News (${response.newsItems.size})", Icons.Default.Newspaper),
                        Triple("social", "Social ($socialFeedCount)", Icons.Default.Forum),
                        Triple("code", "Code (${response.codeRepos.size})", Icons.Default.Code),
                        Triple("scholar", "Scholar (${response.scholarPapers.size})", Icons.Default.School),
                        Triple("qa", "Q&A (${response.qaDiscussions.size})", Icons.Default.QuestionAnswer),
                        Triple("books", "Books (${response.books.size})", Icons.Default.AutoStories),
                        Triple("audio", "Audio (${response.audioItems.size})", Icons.Default.Headphones),
                        Triple("maps", "Maps", Icons.Default.Public),
                        Triple("other", "Data (${response.openData.size})", Icons.Default.LibraryBooks)
                    )

                    primaryTabs.forEach { (tabId, tabLabel, tabIcon) ->
                        val selected = when (tabId) {
                            "social" -> showSocialFeedTab
                            "all" -> !showSocialFeedTab && controls.activeSection == SearchSection.WEBSITES
                            "images" -> !showSocialFeedTab && controls.activeSection == SearchSection.IMAGES
                            "videos" -> !showSocialFeedTab && controls.activeSection == SearchSection.VIDEOS
                            "government" -> !showSocialFeedTab && controls.activeSection == SearchSection.GOVERNMENT
                            "news" -> !showSocialFeedTab && controls.activeSection == SearchSection.NEWS
                            "qa" -> !showSocialFeedTab && controls.activeSection == SearchSection.QA
                            "code" -> !showSocialFeedTab && controls.activeSection == SearchSection.CODE
                            "scholar" -> !showSocialFeedTab && controls.activeSection == SearchSection.SCHOLAR
                            "books" -> !showSocialFeedTab && controls.activeSection == SearchSection.BOOKS
                            "audio" -> !showSocialFeedTab && controls.activeSection == SearchSection.AUDIO
                            "maps" -> !showSocialFeedTab && controls.activeSection == SearchSection.MAPS
                            else -> !showSocialFeedTab && controls.activeSection == SearchSection.OTHER
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (tabId == "social") {
                                    showSocialFeedTab = true
                                } else {
                                    showSocialFeedTab = false
                                    val targetSection = when (tabId) {
                                        "images" -> SearchSection.IMAGES
                                        "videos" -> SearchSection.VIDEOS
                                        "government" -> SearchSection.GOVERNMENT
                                        "news" -> SearchSection.NEWS
                                        "qa" -> SearchSection.QA
                                        "code" -> SearchSection.CODE
                                        "scholar" -> SearchSection.SCHOLAR
                                        "books" -> SearchSection.BOOKS
                                        "audio" -> SearchSection.AUDIO
                                        "maps" -> SearchSection.MAPS
                                        "other" -> SearchSection.OTHER
                                        else -> SearchSection.WEBSITES
                                    }
                                    onSelectSection(targetSection)
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = tabIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tabLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag(
                                if (tabId == "all") "tab_websites" else "tab_$tabId"
                            )
                        )
                    }

                    FilterChip(
                        selected = showSerpFiltersPanel || activeFilterCount > 0,
                        onClick = { showSerpFiltersPanel = !showSerpFiltersPanel },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Toggle search filters and tools",
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier.testTag("results_toggle_filters_chip")
                    )

                    AssistChip(
                        onClick = onOpenCyberShield,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Privacy shield status",
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (blockedTotal > 0) "Shield ($blockedTotal)" else "Zero-Ad ON",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier.testTag("results_chip_privacy_shield")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
            }
        }

        // Collapsible Unified Filters & Power Tools Drawer (Engine, Region, Time, Filetype, Safe Search, Privacy Tools & Ranking)
        AnimatedVisibility(visible = showSerpFiltersPanel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Row 1: Engine Switcher + Region + Time Range + Filetype + Quick Answers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        AssistChip(
                            onClick = { showSerpEngineMenu = true },
                            leadingIcon = {
                                PivaBrandLogoBadge(
                                    domain = controls.selectedSearchEngine.domain,
                                    brandName = controls.selectedSearchEngine.displayName,
                                    size = 16.dp
                                )
                            },
                            label = { Text(controls.selectedSearchEngine.displayName, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.testTag("results_engine_dropdown_chip")
                        )
                        DropdownMenu(
                            expanded = showSerpEngineMenu,
                            onDismissRequest = { showSerpEngineMenu = false }
                        ) {
                            com.example.data.remote.SearchEngineProvider.entries.forEach { engine ->
                                DropdownMenuItem(
                                    text = { Text(engine.displayName) },
                                    leadingIcon = {
                                        PivaBrandLogoBadge(domain = engine.domain, brandName = engine.displayName, size = 18.dp)
                                    },
                                    onClick = {
                                        onSelectSearchEngine(engine)
                                        showSerpEngineMenu = false
                                    }
                                )
                            }
                        }
                    }

                    val f = controls.searchFilters
                    FilterChip(
                        selected = f.region != com.example.data.SearchRegionFilter.GLOBAL,
                        onClick = {
                            val entries = com.example.data.SearchRegionFilter.entries
                            val next = entries[(f.region.ordinal + 1) % entries.size]
                            onUpdateSearchFilters { it.copy(region = next) }
                            if (response.query.isNotBlank()) {
                                onExecuteSearch(response.query, null)
                            }
                        },
                        label = { Text("Region: ${f.region.label}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("inline_filter_region_chip")
                    )
                    FilterChip(
                        selected = f.timeRange != com.example.data.SearchTimeRange.ANY_TIME,
                        onClick = {
                            val entries = com.example.data.SearchTimeRange.entries
                            val next = entries[(f.timeRange.ordinal + 1) % entries.size]
                            onUpdateSearchFilters { it.copy(timeRange = next) }
                            if (response.query.isNotBlank()) {
                                onExecuteSearch(response.query, null)
                            }
                        },
                        label = { Text("Time: ${f.timeRange.label}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("inline_filter_time_chip")
                    )
                    FilterChip(
                        selected = f.fileTypeFilter.isNotBlank(),
                        onClick = {
                            val types = listOf("", "pdf", "doc", "csv", "json")
                            val next = types[(types.indexOf(f.fileTypeFilter) + 1) % types.size]
                            onUpdateSearchFilters { it.copy(fileTypeFilter = next) }
                        },
                        label = {
                            Text(
                                if (f.fileTypeFilter.isBlank()) "File: Any" else "File: .${f.fileTypeFilter.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier.testTag("inline_filter_filetype_chip")
                    )
                    FilterChip(
                        selected = controls.selectedSourcePortalChip == SourcePortalFilterChip.WIKIPEDIA_ENCYCLOPEDIA,
                        onClick = {
                            val nextPortal = if (controls.selectedSourcePortalChip == SourcePortalFilterChip.WIKIPEDIA_ENCYCLOPEDIA) {
                                SourcePortalFilterChip.ALL_PORTALS
                            } else {
                                SourcePortalFilterChip.WIKIPEDIA_ENCYCLOPEDIA
                            }
                            onSetSourcePortalChip(nextPortal)
                            showSocialFeedTab = false
                            onSelectSection(SearchSection.WEBSITES)
                        },
                        label = { Text("Encyclopedia Only", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("focus_lens_quick_answers")
                    )
                    if (activeFilterCount > 0) {
                        AssistChip(
                            onClick = {
                                onUpdateSearchFilters {
                                    it.copy(
                                        region = com.example.data.SearchRegionFilter.GLOBAL,
                                        timeRange = com.example.data.SearchTimeRange.ANY_TIME,
                                        fileTypeFilter = ""
                                    )
                                }
                                onSetSourcePortalChip(SourcePortalFilterChip.ALL_PORTALS)
                                if (response.query.isNotBlank()) {
                                    onExecuteSearch(response.query, null)
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Reset active filters",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text("Reset Filters", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("reset_serp_filters_chip")
                        )
                    }
                }

                // Row 2: Privacy Workspace & Advanced Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val f = controls.searchFilters
                    AssistChip(
                        onClick = { onOpenPrivacyHubTab(PrivacyHubTab.SPLIT_SERP_READER) },
                        label = { Text("Split View", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("results_chip_split_serp_reader")
                    )
                    AssistChip(
                        onClick = {
                            val entries = com.example.data.SafeSearchLevel.entries
                            val next = entries[(f.safeSearch.ordinal + 1) % entries.size]
                            onUpdateSearchFilters { it.copy(safeSearch = next) }
                        },
                        label = { Text("Safe: ${f.safeSearch.label}", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = { onOpenSuperHubTab(SuperHubTab.DOMAIN_RULES) },
                        label = { Text("Boost / Block (${controls.domainRules.size})", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = { onOpenPrivacyHubTab(PrivacyHubTab.CRYPTO_PROOF) },
                        label = { Text("Zero-Log Proof", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("results_chip_crypto_proof")
                    )
                    AssistChip(
                        onClick = { onOpenPrivacyHubTab(PrivacyHubTab.TOR_SOCKS5) },
                        label = { Text("Tor SOCKS5", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("results_chip_tor_socks5")
                    )
                    AssistChip(
                        onClick = { onOpenPrivacyHubTab(PrivacyHubTab.SECURE_BOOKMARKS) },
                        label = { Text("Saved & Offline", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.testTag("results_chip_local_bookmarks")
                    )
                    val linkModeLabels = listOf("Open: In-App Browser", "Open: Reader Mode", "Open: System Browser")
                    FilterChip(
                        selected = linkOpenModeIndex != 0,
                        onClick = { linkOpenModeIndex = (linkOpenModeIndex + 1) % linkModeLabels.size },
                        label = {
                            Text(
                                text = linkModeLabels[linkOpenModeIndex],
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier.testTag("results_chip_link_open_mode")
                    )
                }

                PivaCategoryFilterPillsBar(
                    activePill = controls.activePivaCategoryPill,
                    activeSortMode = activeSortMode,
                    activePlatformFilter = activePlatformFilter,
                    activeTimeRangeFilter = activeTimeRangeFilter,
                    activeSearchLens = activeSearchLens,
                    rankingWeights = rankingWeights,
                    cloudSearchDocuments = cloudSearchDocuments,
                    indexedDocCount = cloudSearchDocuments.size,
                    onSelectPill = onSetPivaCategoryPill,
                    onSelectSortMode = { activeSortMode = it },
                    onSelectPlatformFilter = { activePlatformFilter = it },
                    onSelectTimeRangeFilter = { activeTimeRangeFilter = it },
                    onSelectSearchLens = { activeSearchLens = it },
                    onUpdateRankingWeights = { rankingWeights = it },
                    onOpenCrawlAndSeedModal = onOpenBackendConsole,
                    onQuickSeedTopic = { topic ->
                        onSeedTopicDataset(topic)
                        onExecuteSearch(topic, SearchSection.WEBSITES)
                    },
                    onApplyOperatorShortcut = { op ->
                        val baseQ = response.correctedOrNormalizedQuery.ifBlank { response.query }.ifBlank { "Nepal" }
                        onExecuteSearch("$op $baseQ".trim(), SearchSection.WEBSITES)
                    },
                    onQuickSeedNepal = {
                        onSeedTopicDataset("Nepal")
                        onExecuteSearch("Nepal", SearchSection.WEBSITES)
                    }
                )
            }
        }

        if (controls.selectedSearchEngine != com.example.data.remote.SearchEngineProvider.PIVA_PRIVATE) {
            val activeEngine = controls.selectedSearchEngine
            val targetUrl = activeEngine.buildSearchUrl(response.query)
            Surface(
                onClick = {
                    onOpenFullBrowser(
                        "${activeEngine.displayName}: ${response.query}",
                        targetUrl,
                        activeEngine.domain
                    )
                },
                shape = RoundedCornerShape(12.dp),
                color = Color(activeEngine.brandColorHex).copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("open_live_selected_engine_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        PivaBrandLogoBadge(
                            domain = activeEngine.domain,
                            brandName = activeEngine.displayName,
                            size = 20.dp
                        )
                        Text(
                            text = "Open \"${response.query}\" on ${activeEngine.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open live search engine",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Main Section Content
        if (showSocialFeedTab) {
            SocialPostsResultsList(
                query = response.query,
                socialPosts = response.socialPosts,
                socialWebsites = socialWebsiteMatches,
                socialTrends = response.socialTrends,
                qaDiscussions = response.qaDiscussions,
                onOpenReader = effectiveOpenReader,
                onOpenFullBrowser = effectiveOpenBrowser
            )
        } else when (controls.activeSection) {
            SearchSection.WEBSITES -> {
                WebsitesResultsList(
                    response = response,
                    controls = controls,
                    pinnedUrlsSet = pinnedUrlsSet,
                    cloudSearchDocuments = cloudSearchDocuments,
                    activeSortMode = activeSortMode,
                    activePlatformFilter = activePlatformFilter,
                    activeTimeRangeFilter = activeTimeRangeFilter,
                    activeSearchLens = activeSearchLens,
                    rankingWeights = rankingWeights,
                    onFilterByDomain = { dom ->
                        rankingWeights = rankingWeights.copy(customBoostDomain = dom)
                    },
                    onGenerateAiEnhancedSummary = onGenerateAiEnhancedSummary,
                    onSetSortOrder = onSetSortOrder,
                    onSetDomainScopeFilter = onSetDomainScopeFilter,
                    onToggleVerbatimExactMatch = onToggleVerbatimExactMatch,
                    onSetSourceFilter = onSetSourceFilter,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser,
                    onOpenInNewContainerTab = onOpenInNewContainerTab,
                    onAddCustomSourcePortal = onAddCustomSourcePortal,
                    onQuickJumpSection = { sec ->
                        showSocialFeedTab = false
                        onSelectSection(sec)
                    },
                    onRelatedQueryClick = { q -> onExecuteSearch(q, null) },
                    onOpenImageLightbox = onOpenImageLightbox,
                    onOpenVideoPlayer = onOpenVideoPlayer,
                    onTogglePinItem = onTogglePinItem,
                    onOpenSandboxPreview = onOpenSandboxPreview,
                    onQuickPeekResult = { title, url -> serpQuickPeekTarget = title to url },
                    onRefreshLiveWeather = onRefreshLiveWeather,
                    onQuickSaveToCollectionAndOffline = onQuickSaveToCollectionAndOffline,
                    onSelectVerticalTopic = onSelectVerticalTopic,
                    onSetVerticalQuickFilter = onSetVerticalQuickFilter,
                    onApplyOperatorChip = onApplyOperatorChip
                )
            }

            SearchSection.IMAGES -> {
                ImagesResultsGrid(
                    images = response.images,
                    query = response.query,
                    onImageClick = onOpenImageLightbox,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser
                )
            }

            SearchSection.VIDEOS -> {
                VideosResultsList(
                    videos = response.videos,
                    query = response.query,
                    onVideoClick = onOpenVideoPlayer,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser
                )
            }

            SearchSection.GOVERNMENT -> {
                GovernmentResultsList(
                    governmentSites = dedicatedGovernmentSites,
                    query = response.query,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.MAPS -> {
                MapsResultsView(
                    query = response.correctedOrNormalizedQuery.ifBlank { response.query },
                    pinnedEntity = response.pinnedEntity,
                    initialHqPins = response.mapPins,
                    localResult = controls.progressiveLocalMapsResult,
                    isLoadingLocalMaps = controls.isLoadingProgressiveMaps,
                    onRunProgressiveLocalMaps = onRunProgressiveLocalMaps,
                    onGeocodeAndRunProgressiveMaps = onGeocodeAndRunProgressiveMaps,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser
                )
            }

            SearchSection.SCHOLAR -> {
                ScholarPapersResultsList(
                    papers = response.scholarPapers,
                    query = response.query,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = effectiveOpenReader,
                    onOpenCitationModal = onOpenScholarCitation,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.CODE -> {
                CodeRepositoriesResultsList(
                    repos = response.codeRepos,
                    query = response.query,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = effectiveOpenReader,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.NEWS -> {
                NewsFeedResultsList(
                    newsItems = response.newsItems,
                    query = response.query,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.QA -> {
                QaDiscussionsResultsList(
                    qaItems = response.qaDiscussions,
                    query = response.query,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser
                )
            }

            SearchSection.BOOKS -> {
                BooksResultsList(
                    books = response.books,
                    query = response.query,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser
                )
            }

            SearchSection.AUDIO -> {
                AudioResultsList(
                    audioItems = response.audioItems,
                    query = response.query,
                    onOpenReader = effectiveOpenReader,
                    onOpenFullBrowser = effectiveOpenBrowser
                )
            }

            SearchSection.OTHER -> {
                OpenDataResultsList(
                    openData = response.openData,
                    overview = response.knowledgeOverview,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = effectiveOpenReader,
                    onTogglePinItem = onTogglePinItem
                )
            }
        }
    }
}

@Composable
private fun InstantToolAnswerCard(tool: InstantToolResult) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag("instant_tool_result_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${tool.toolType} • ${tool.title.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tool.primaryOutput,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tool.secondaryOutput,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun TopTopicQuickSummaryCard(
    summary: TopicQuickSummary,
    onOpenSource: (String, String, String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("top_topic_quick_summary_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Summary • ${summary.primarySourceDomain}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    onClick = {
                        onOpenSource(
                            summary.primarySourceTitle,
                            summary.primarySourceUrl,
                            summary.primarySourceDomain
                        )
                    },
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "View Live Website →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = summary.queryTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = summary.plainLanguageSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
            )

            if (summary.multiPortalLinks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    summary.multiPortalLinks.forEach { portal ->
                        Surface(
                            onClick = {
                                onOpenSource(
                                    "${portal.portalName}: ${summary.queryTitle}",
                                    portal.liveUrl,
                                    portal.domain
                                )
                            },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                RoundedCornerShape(8.dp)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = portal.portalName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (summary.perspectives.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    summary.perspectives.forEach { perspective ->
                        Surface(
                            onClick = {
                                onOpenSource(
                                    "${perspective.categoryLabel}: ${summary.queryTitle}",
                                    perspective.targetUrl,
                                    perspective.trustedSources
                                )
                            },
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = perspective.categoryLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${perspective.trustedSources} →",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = perspective.shortExplanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebsitesResultsList(
    response: FederatedSearchResponse,
    controls: EphemeralSearchControlsState,
    pinnedUrlsSet: Set<String>,
    cloudSearchDocuments: List<com.example.data.remote.CloudSearchDocument> = emptyList(),
    activeSortMode: com.example.data.remote.PivaSortMode = com.example.data.remote.PivaSortMode.RANKED,
    activePlatformFilter: com.example.data.remote.PivaPlatformFilter = com.example.data.remote.PivaPlatformFilter.ALL,
    activeTimeRangeFilter: com.example.data.remote.PivaTimeRangeFilter = com.example.data.remote.PivaTimeRangeFilter.ANY_TIME,
    activeSearchLens: com.example.data.remote.PivaSearchLens = com.example.data.remote.PivaSearchLens.BALANCED,
    rankingWeights: com.example.data.remote.PivaRankingWeights = com.example.data.remote.PivaRankingWeights(),
    onFilterByDomain: (String) -> Unit = {},
    onGenerateAiEnhancedSummary: (String) -> Unit = {},
    onSetSortOrder: (ResultSortOrder) -> Unit,
    onSetDomainScopeFilter: (DomainScopeFilter) -> Unit,
    onToggleVerbatimExactMatch: () -> Unit,
    onSetSourceFilter: (String?) -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = { t, u, s -> onOpenReader(t, u, s) },
    onOpenInNewContainerTab: (String, String) -> Unit,
    onAddCustomSourcePortal: (String, String) -> Unit,
    onQuickJumpSection: (SearchSection) -> Unit,
    onRelatedQueryClick: (String) -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit,
    onOpenSandboxPreview: (com.example.data.remote.CloudSearchDocument) -> Unit = {},
    onQuickPeekResult: (String, String) -> Unit = { _, _ -> },
    onRefreshLiveWeather: (String) -> Unit = {},
    onQuickSaveToCollectionAndOffline: (String, String, String) -> Unit = { _, _, _ -> },
    onSelectVerticalTopic: (com.example.data.PivaVerticalId?) -> Unit = {},
    onSetVerticalQuickFilter: (String?) -> Unit = {},
    onApplyOperatorChip: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val ecoState by com.example.data.PivaBrowserEcosystemStore.state.collectAsState()
    val localDomainPrefs = ecoState.domainPreferences

    // Multi-Signal Ranked SearchDocuments with live local Boost/Block domain preferences applied
    val rankedPivaDocuments = remember(
        cloudSearchDocuments,
        response,
        controls.activePivaCategoryPill,
        activeSortMode,
        activePlatformFilter,
        activeTimeRangeFilter,
        activeSearchLens,
        rankingWeights,
        localDomainPrefs
    ) {
        val rawRanked = com.example.data.remote.PivaSearchBotEngine.rankSearchResults(
            documents = cloudSearchDocuments,
            rawQuery = response.correctedOrNormalizedQuery.ifBlank { response.query },
            categoryPill = controls.activePivaCategoryPill,
            sortMode = activeSortMode,
            platformFilter = activePlatformFilter,
            timeRangeFilter = activeTimeRangeFilter,
            searchLens = activeSearchLens,
            rankingWeights = rankingWeights,
            liveFederatedResponse = response
        )
        rawRanked
            .filter { item ->
                val host = com.example.data.PivaBrowserEcosystemStore.normalizeDomainHost(item.document.domain)
                localDomainPrefs.none { it.action == "BLOCK" && (host == it.domainHost || host.endsWith(".${it.domainHost}")) }
            }
            .sortedByDescending { item ->
                val host = com.example.data.PivaBrowserEcosystemStore.normalizeDomainHost(item.document.domain)
                val boosted = localDomainPrefs.any { it.action == "BOOST" && (host == it.domainHost || host.endsWith(".${it.domainHost}")) }
                if (boosted) 1 else 0
            }
    }

    val synthesizedTopSummary = remember(
        response.query,
        response.correctedOrNormalizedQuery,
        response.knowledgeOverview,
        response.newsItems,
        response.websites,
        rankedPivaDocuments,
        controls.crawledPagesRevision
    ) {
        com.example.data.remote.PivaSearchBotEngine.synthesizeTopSummaryCard(
            query = response.query.ifBlank { response.correctedOrNormalizedQuery },
            rankedResults = rankedPivaDocuments,
            knowledgeOverview = response.knowledgeOverview,
            latestNewsItems = response.newsItems
        )
    }

    val rankedUrlsLower = remember(rankedPivaDocuments) {
        rankedPivaDocuments.flatMap {
            listOf(
                it.document.url.trim().lowercase().trimEnd('/'),
                it.document.canonicalUrl.trim().lowercase().trimEnd('/')
            )
        }.filter { it.isNotBlank() }.toSet()
    }

    val displayedWebsites = remember(
        response.websites,
        rankedUrlsLower,
        controls.selectedSourcePortalChip,
        controls.selectedSourceNodeFilter,
        controls.domainScopeFilter,
        controls.verbatimExactMatch,
        controls.sortOrder,
        controls.activeGogglePreset,
        controls.customGoggleDslText
    ) {
        var list = BraveGogglesAndShieldsEngine.applyGoggleToWebsites(
            results = response.websites,
            preset = controls.activeGogglePreset,
            customDslText = controls.customGoggleDslText
        )
        // Strict vertical separation on default Web tab:
        // Keep high domain authority encyclopedias, official websites, and category leaders on Web,
        // while cleanly routing Social posts to Social, Government portals to Government, and News outlets to News.
        if (controls.selectedSourcePortalChip == SourcePortalFilterChip.ALL_PORTALS &&
            controls.domainScopeFilter == DomainScopeFilter.ALL_DOMAINS &&
            controls.selectedSourceNodeFilter == null
        ) {
            val cleanHighAuthorityWeb = list.filterNot { site ->
                com.example.data.PivaHighAuthorityCategoryIndex.isSocialMediaOrForumSite(
                    domain = site.domain,
                    sourceNode = site.sourceNode,
                    tags = site.tags
                ) ||
                    com.example.data.PivaHighAuthorityCategoryIndex.isGovernmentSite(
                        domain = site.domain,
                        url = site.url,
                        sourceNode = site.sourceNode,
                        tags = site.tags
                    ) ||
                    com.example.data.PivaHighAuthorityCategoryIndex.isNewsPublisherOrBreakingPost(
                        domain = site.domain,
                        url = site.url,
                        sourceNode = site.sourceNode,
                        tags = site.tags
                    )
            }
            if (cleanHighAuthorityWeb.size >= 2) {
                list = cleanHighAuthorityWeb
            }
        }
        if (controls.selectedSourcePortalChip != SourcePortalFilterChip.ALL_PORTALS) {
            val portalFiltered = list.filter { site ->
                val dom = site.domain.lowercase()
                val node = site.sourceNode.lowercase()
                when (controls.selectedSourcePortalChip) {
                    SourcePortalFilterChip.ALL_PORTALS -> true
                    SourcePortalFilterChip.WIKIPEDIA_ENCYCLOPEDIA ->
                        dom.contains("wikipedia.org") || dom.contains("britannica.com") ||
                            dom.contains("encyclopedia.com") || dom.contains("stanford.edu") ||
                            dom.contains("wikidata.org") || dom.contains("wiktionary.org")
                    SourcePortalFilterChip.OFFICIAL_DIRECT ->
                        node.contains("official") || site.title.lowercase().contains("official") ||
                            (!dom.contains("wikipedia.org") && !dom.contains("britannica.com") && !dom.contains("medium.com"))
                    SourcePortalFilterChip.SOCIAL_PROFILES ->
                        dom.contains("facebook.com") || dom.contains("x.com") || dom.contains("twitter.com") ||
                            dom.contains("linkedin.com") || dom.contains("instagram.com") || dom.contains("reddit.com")
                    SourcePortalFilterChip.YOUTUBE_VIDEO ->
                        dom.contains("youtube.com") || node.contains("youtube")
                    SourcePortalFilterChip.NEWS_PORTALS ->
                        dom.contains("bbc.com") || dom.contains("aljazeera.com") || dom.contains("reuters.com") ||
                            dom.contains("apnews.com") || dom.contains("cnn.com") || dom.contains("cnbc.com") ||
                            dom.contains("espn.com")
                    SourcePortalFilterChip.FINANCE_PORTALS ->
                        dom.contains("investing.com") || dom.contains("cnbc.com") || dom.contains("moneycontrol.com") ||
                            dom.contains("livemint.com") || dom.contains("investopedia.com") || dom.contains("groww.in") ||
                            dom.contains("zerodha.com")
                    SourcePortalFilterChip.HEALTH_PORTALS ->
                        dom.contains("mayoclinic.org") || dom.contains("medlineplus.gov") ||
                            dom.contains("clevelandclinic.org") || dom.contains("nih.gov")
                    SourcePortalFilterChip.MEDIUM_ARTICLES ->
                        dom.contains("medium.com") || node.contains("medium")
                }
            }
            if (portalFiltered.isNotEmpty()) {
                list = portalFiltered
            }
        }
        if (controls.selectedSourceNodeFilter != null) {
            val nodeFiltered = list.filter { it.sourceNode == controls.selectedSourceNodeFilter }
            if (nodeFiltered.isNotEmpty()) list = nodeFiltered
        }
        val scopeFiltered = when (controls.domainScopeFilter) {
            DomainScopeFilter.ALL_DOMAINS -> list
            DomainScopeFilter.WIKIPEDIA_WIKIMEDIA -> list.filter {
                it.domain.contains("wikipedia.org") ||
                    it.domain.contains("wikimedia.org") ||
                    it.domain.contains("wikidata.org") ||
                    it.domain.contains("wiktionary.org") ||
                    it.domain.contains("wikibooks.org") ||
                    it.domain.contains("wikiversity.org") ||
                    it.domain.contains("wikisource.org")
            }
            DomainScopeFilter.BRITANNICA_ENCYCLOPEDIAS -> list.filter {
                it.domain.contains("britannica.com") ||
                    it.domain.contains("stanford.edu") ||
                    it.domain.contains("worldhistory.org") ||
                    it.domain.contains("oxfordreference.com") ||
                    it.domain.contains("wikipedia.org") ||
                    it.domain.contains("wikidata.org") ||
                    it.sourceNode.contains("Britannica")
            }
            DomainScopeFilter.ARCHIVE_BOOKS -> list.filter {
                it.domain.contains("archive.org") ||
                    it.domain.contains("gutenberg.org") ||
                    it.domain.contains("wikibooks.org") ||
                    it.domain.contains("wikisource.org") ||
                    it.domain.contains("wiktionary.org") ||
                    it.domain.contains("openlibrary.org")
            }
            DomainScopeFilter.EDU_GOV -> list.filter {
                it.domain.endsWith(".edu") ||
                    it.domain.endsWith(".gov") ||
                    it.domain.contains(".gov.") ||
                    it.domain.contains("stanford.edu") ||
                    it.domain.contains("mit.edu") ||
                    it.domain.contains("si.edu") ||
                    it.domain.contains("nasa.gov") ||
                    it.domain.contains("nih.gov") ||
                    it.domain.contains("nist.gov")
            }
            DomainScopeFilter.TECH_DEV -> list.filter {
                it.domain.contains("mozilla") ||
                    it.domain.contains("github") ||
                    it.domain.contains("cloudflare") ||
                    it.domain.contains("microsoft") ||
                    it.domain.contains("w3.org") ||
                    it.domain.contains("w3schools") ||
                    it.domain.contains("geeksforgeeks") ||
                    it.sourceNode.contains("Algolia")
            }
        }
        if (scopeFiltered.isNotEmpty()) {
            list = scopeFiltered
        }
        if (controls.verbatimExactMatch) {
            val core = response.correctedOrNormalizedQuery.lowercase()
            val exactFiltered = list.filter {
                it.title.lowercase().contains(core) || it.snippet.lowercase().contains(core)
            }
            if (exactFiltered.isNotEmpty()) {
                list = exactFiltered
            }
        }
        // Apply user local BOOST/BLOCK domain preferences while preserving PivaSearchRankerV6 vertical & geo order
        val userFiltered = list.filter { site ->
            val host = com.example.data.PivaBrowserEcosystemStore.normalizeDomainHost(site.domain)
            localDomainPrefs.none { it.action == "BLOCK" && (host == it.domainHost || host.endsWith(".${it.domainHost}")) }
        }
        val sortedByMode = when (controls.sortOrder) {
            ResultSortOrder.BM25_RELEVANCE -> userFiltered.sortedByDescending { it.score.totalScore }
            ResultSortOrder.TRUST_VERIFICATION -> userFiltered.sortedByDescending {
                (it.score.trustScorePercent * 100.0) + (it.score.accuracyConfidencePercent * 10.0) + it.score.multiEngineConsensusCount
            }
            ResultSortOrder.BACKLINKS_CITATIONS -> userFiltered.sortedByDescending { it.score.backlinkCount + (it.score.citationCount * 5) }
            ResultSortOrder.SEO_MONETIZATION -> userFiltered.sortedByDescending { it.score.seoEfficiencyPercent * 100.0 + it.score.pageRankScore }
            ResultSortOrder.DOMAIN_AUTHORITY -> userFiltered.sortedByDescending { it.score.titleMatchBoost + it.score.metaDescriptionScore }
            ResultSortOrder.TITLE_AZ -> userFiltered.sortedBy { it.title.lowercase() }
        }
        sortedByMode.sortedByDescending { site ->
            val host = com.example.data.PivaBrowserEcosystemStore.normalizeDomainHost(site.domain)
            val boosted = localDomainPrefs.any { it.action == "BOOST" && (host == it.domainHost || host.endsWith(".${it.domainHost}")) }
            if (boosted) 1 else 0
        }
    }

    val displayedWebsiteUrlsLower = remember(displayedWebsites) {
        displayedWebsites.flatMap { site ->
            listOf(
                site.url.trim().lowercase().trimEnd('/'),
                com.example.data.remote.PivaSearchBotEngine.normalizeCanonicalUrl(site.url).lowercase().trimEnd('/')
            )
        }.filter { it.isNotBlank() }.toSet()
    }
    val extraCloudRankedDocs = remember(rankedPivaDocuments, displayedWebsiteUrlsLower) {
        rankedPivaDocuments.filter { item ->
            val u1 = item.document.url.trim().lowercase().trimEnd('/')
            val u2 = item.document.canonicalUrl.trim().lowercase().trimEnd('/')
            u1 !in displayedWebsiteUrlsLower && u2 !in displayedWebsiteUrlsLower
        }
    }

    var showAdvancedSearchModal by remember { mutableStateOf(false) }
    var showAll50TopicsDialog by remember { mutableStateOf(false) }
    var comparedItems by remember(response.query) {
        mutableStateOf<List<Pair<WebsiteSearchResult, com.example.data.VerticalCardMetadata>>>(emptyList())
    }
    var showCompareDialog by remember { mutableStateOf(false) }

    if (showAdvancedSearchModal) {
        GoogleAdvancedSearchDialog(
            initialQuery = response.query,
            onDismiss = { showAdvancedSearchModal = false },
            onApplyAdvancedQuery = { builtQuery -> onRelatedQueryClick(builtQuery) }
        )
    }

    if (showAll50TopicsDialog) {
        PivaAll50TopicsDialog(
            selectedVertical = controls.selectedVerticalId,
            onSelectVertical = { vertical ->
                onSelectVerticalTopic(vertical)
                showAll50TopicsDialog = false
            },
            onDismiss = { showAll50TopicsDialog = false }
        )
    }

    if (showCompareDialog && comparedItems.isNotEmpty()) {
        PivaSideBySideCompareDialog(
            items = comparedItems,
            onOpenLiveWebsite = { title, url, domain ->
                showCompareDialog = false
                onOpenFullBrowser(title, url, domain)
            },
            onRemoveItem = { urlToRemove ->
                comparedItems = comparedItems.filterNot { it.first.url == urlToRemove }
                if (comparedItems.isEmpty()) showCompareDialog = false
            },
            onClearAll = {
                comparedItems = emptyList()
                showCompareDialog = false
            },
            onDismiss = { showCompareDialog = false }
        )
    }

    val activeVerticalForCards = controls.selectedVerticalId ?: controls.activeRoutedQuery?.primaryVertical
    var currentWebPage by remember(
        response.query,
        controls.selectedSourcePortalChip,
        controls.domainScopeFilter,
        controls.sortOrder
    ) { mutableIntStateOf(1) }
    val webPagination = remember(displayedWebsites, currentWebPage) {
        com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(
            items = displayedWebsites,
            requestedPage = currentWebPage,
            pageSize = 10
        )
    }
    val visibleDisplayedWebsites = webPagination.items
    val resultsListState = rememberLazyListState()
    val paginationScrollScope = rememberCoroutineScope()
    val domainRuleByHost = remember(localDomainPrefs) {
        localDomainPrefs.associate { it.domainHost to it.action }
    }
    val specialistComparisonTable = remember(
        response.correctedOrNormalizedQuery,
        response.query,
        activeVerticalForCards,
        visibleDisplayedWebsites
    ) {
        com.example.data.PivaSpecialistComparisonEngine.buildComparisonTable(
            rawQuery = response.correctedOrNormalizedQuery.ifBlank { response.query },
            activeVertical = activeVerticalForCards,
            results = visibleDisplayedWebsites
        )
    }

    LazyColumn(
        state = resultsListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Clean Related Keywords Strip (no noisy vertical category or DIR badges)
        val topRelatedKeywords = (
            response.knowledgeOverview?.relatedQueries.orEmpty() +
                synthesizedTopSummary.relatedFollowUpQueries
            )
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("!") }
            .distinctBy { it.lowercase() }
            .take(6)
        if (topRelatedKeywords.isNotEmpty()) {
            item(key = "piva_related_keywords_top_strip") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("results_related_keywords_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Related:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    topRelatedKeywords.forEach { kw ->
                        AssistChip(
                            onClick = { onRelatedQueryClick(kw) },
                            label = {
                                Text(
                                    text = kw,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
        // 1. Spell Suggestion Banner ("Did You Mean")
        response.didYouMeanSuggestion?.let { suggestion ->
            item(key = "did_you_mean_banner") {
                Card(
                    onClick = { onRelatedQueryClick(suggestion) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("did_you_mean_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Spellcheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Did you mean: ", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 1A. Clean Live Progress Pill (Only visible while actively crawling top pages — disappears once ready)
        val nlpBadgeText = controls.activeNlpVerticalBadge.orEmpty()
        val crawlStatusText = controls.progressiveCrawlStatusText.orEmpty()
        if (controls.isProgressiveCrawlingTopPages) {
            item(key = "progressive_crawl_nlp_status") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("progressive_crawl_status_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (controls.isProgressiveCrawlingTopPages) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (nlpBadgeText.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = nlpBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = crawlStatusText.ifBlank {
                                "${displayedWebsites.size} verified web results • Ranker v6"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 1B. Live Current Weather & Temperature Card (Auto-triggered on weather/temperature queries)
        val liveWeather = controls.liveWeatherForecast
        if (liveWeather != null) {
            item(key = "inline_live_weather_card") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0EA5E9).copy(alpha = 0.14f)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inline_live_weather_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "LIVE WEATHER • ${liveWeather.locationName.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF6D28D9)
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", liveWeather.temperatureC)}°C",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "(${String.format(Locale.US, "%.0f", liveWeather.temperatureF)}°F) • ${liveWeather.conditionSummary}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRefreshLiveWeather(liveWeather.locationName) },
                                modifier = Modifier.testTag("refresh_inline_weather_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh live weather",
                                    tint = Color(0xFF6D28D9)
                                )
                            }
                        }
                        Text(
                            text = "Wind ${String.format(Locale.US, "%.1f", liveWeather.windSpeedKmh)} km/h • Humidity ~${liveWeather.humidityEstimatePercent}% • Source: Open-Meteo Live",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 2. Instant Zero-Network Tool Result Card (when triggered)
        response.instantToolResult?.let { tool ->
            item(key = "instant_tool_card") {
                InstantToolAnswerCard(tool = tool)
            }
        }

        // 2-MAP. Interactive OpenStreetMap Live Atlas Card when Maps & Places Pill is selected
        if (controls.activePivaCategoryPill == com.example.data.remote.PivaCategoryPill.MAPS_PLACES ||
            activePlatformFilter == com.example.data.remote.PivaPlatformFilter.MAPS
        ) {
            item(key = "inline_interactive_osm_atlas_card") {
                InteractiveOpenStreetMapAtlasCard(
                    query = response.correctedOrNormalizedQuery.ifBlank { response.query },
                    onOpenReader = onOpenReader
                )
            }
        }

        // 2W. Live Instant Widgets (Real-Time Currency Converter, 5-Day Weather Forecast, Live Sports & Cricket Scoreboards)
        item(key = "piva_live_instant_widget_host") {
            PivaLiveInstantWidgetHost(
                query = response.correctedOrNormalizedQuery.ifBlank { response.query },
                onOpenFullBrowser = onOpenFullBrowser,
                onRunSearch = onRelatedQueryClick
            )
        }

        // 2E. Wikidata Entity Pinning Card (Official Website -> Wikipedia -> Britannica -> Verified Socials -> HQ Map)
        response.pinnedEntity?.let { entity ->
            item(key = "wikidata_entity_pinned_card_${entity.qid}") {
                PivaWikidataEntityPinnedCard(
                    entity = entity,
                    onOpenUrl = onOpenFullBrowser,
                    onJumpToHqMap = { onQuickJumpSection(SearchSection.MAPS) }
                )
            }
        }

        // 2A. Top Instant Answer / Synthesized Summary Card (respects Search Customization toggle)
        if (ecoState.settings.instantAnswersEnabled) {
            item(key = "piva_synthesized_top_summary_card") {
                val activeQueryForSummary = response.query.ifBlank { response.correctedOrNormalizedQuery }
                PivaSynthesizedSummaryTopCard(
                    summary = synthesizedTopSummary,
                    totalRankedCount = displayedWebsites.size + extraCloudRankedDocs.size,
                    onOpenSourceInReader = { title, url, domain ->
                        onOpenFullBrowser(title, url, domain)
                    },
                    onOpenSourceInFullBrowser = { title, url, domain ->
                        onOpenFullBrowser(title, url, domain)
                    },
                    onSelectFollowUpQuery = { followUp ->
                        onRelatedQueryClick(followUp)
                    },
                    aiEnhancedSummary = controls.aiEnhancedSearchSummary,
                    aiVerificationReport = controls.aiVerificationReport,
                    queryVerificationReport = controls.queryVerificationReport,
                    isGeneratingAiSummary = controls.isGeneratingAiSearchSummary,
                    onRequestAiEnhancedSummary = {
                        onGenerateAiEnhancedSummary(activeQueryForSummary)
                    },
                    websitesForFollowUp = displayedWebsites,
                    summaryImages = response.images.take(8),
                    summaryVideos = response.videos.take(8),
                    onOpenVideo = onOpenVideoPlayer,
                    latestNewsItems = response.newsItems.take(6),
                    isReadingTopPages = controls.isProgressiveCrawlingTopPages,
                    queryUnderstanding = response.queryUnderstanding,
                    coverageAssessment = response.coverageAssessment
                )
            }
        }

        // 2S. Structured Specialist Comparison Table for Shopping Products, Health Clinical Info, and Coding Stacks
        if (specialistComparisonTable != null) {
            item(key = "piva_specialist_comparison_table_${specialistComparisonTable.domainType.name}") {
                PivaSpecialistComparisonTableCard(
                    table = specialistComparisonTable,
                    onOpenUrl = onOpenFullBrowser,
                    onSaveRowToCollection = { row ->
                        onQuickSaveToCollectionAndOffline(
                            row.title,
                            row.url,
                            "${row.col1Label} • ${row.col2Value} • ${row.col3Value} • ${row.col4Value}"
                        )
                    }
                )
            }
        }

        // 3. Primary High Domain Authority & Category-Leader Websites (Social posts, News, and Government portals are cleanly separated into their dedicated tabs)
        itemsIndexed(visibleDisplayedWebsites, key = { idx, site -> "${site.id}_$idx" }) { _, site ->
            val isPinned = site.url.lowercase() in pinnedUrlsSet
            val normalizedHost = remember(site.domain) {
                com.example.data.PivaBrowserEcosystemStore.normalizeDomainHost(site.domain)
            }
            val currentDomainRuleAction = domainRuleByHost[normalizedHost]
            val verticalCardMeta = remember(site.url, site.title, site.snippet, activeVerticalForCards) {
                com.example.data.PivaUniversalVerticalRegistry.extractVerticalCardMetadata(
                    site = site,
                    activeVertical = activeVerticalForCards
                )
            }
            val isSelectedForCompare = comparedItems.any { it.first.url == site.url }
            WebsiteResultCard(
                site = site,
                isPinned = isPinned,
                domainRuleAction = currentDomainRuleAction,
                verticalMetadata = verticalCardMeta,
                isSelectedForCompare = isSelectedForCompare,
                onToggleCompare = if (verticalCardMeta != null && verticalCardMeta.supportsComparison) {
                    {
                        comparedItems = if (isSelectedForCompare) {
                            comparedItems.filterNot { it.first.url == site.url }
                        } else {
                            (comparedItems + (site to verticalCardMeta)).takeLast(4)
                        }
                    }
                } else null,
                onOpenInPrivacyReader = {
                    onOpenReader(site.title, site.url, site.domain)
                },
                onQuickPeek = {
                    onQuickPeekResult(site.title, site.url)
                },
                onOpenHyperlinkInReader = { linkTitle, linkUrl, linkDomain ->
                    onOpenFullBrowser(linkTitle, linkUrl, linkDomain)
                },
                onOpenWaybackCached = {
                    onOpenFullBrowser("Wayback Archive: ${site.title}", site.waybackArchiveUrl, "archive.org")
                },
                onSiteLinkClick = { sl ->
                    if (sl.followUpQuery != null) {
                        onRelatedQueryClick(sl.followUpQuery)
                    } else {
                        onOpenFullBrowser(sl.title, sl.targetUrl, site.domain)
                    }
                },
                onAddToPortals = {
                    val cleanName = site.title.substringBefore(" — ").substringBefore(" | ").substringBefore(":").trim()
                    onAddCustomSourcePortal(cleanName, site.url)
                },
                onQuickSaveToCollectionAndOffline = {
                    onQuickSaveToCollectionAndOffline(site.title, site.url, site.snippet)
                },
                onTogglePin = {
                    onTogglePinItem(site.url, site.title, site.domain, site.snippet, "WEBSITE", site.sourceNode)
                },
                onOpenExternal = {
                    onOpenFullBrowser(site.title, site.url, site.domain)
                }
            )
        }

        // 3B. Numbered Multi-Page Result Bar (1, 2, 3, 4... • 10 results per page)
        if (webPagination.totalItems > 0) {
            item(key = "piva_numbered_pagination_bar_${webPagination.pageNumber}_${webPagination.totalPages}") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("search_results_pagination_bar")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Showing ${webPagination.startIndexOneBased}–${webPagination.endIndexOneBased} of ${webPagination.totalItems} results • Page ${webPagination.pageNumber} of ${webPagination.totalPages}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                        if (webPagination.totalPages > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val goToPage: (Int) -> Unit = { targetPage ->
                                    val clamped = targetPage.coerceIn(1, webPagination.totalPages)
                                    if (clamped != currentWebPage) {
                                        currentWebPage = clamped
                                        paginationScrollScope.launch {
                                            resultsListState.animateScrollToItem(0)
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { goToPage(webPagination.pageNumber - 1) },
                                    enabled = webPagination.pageNumber > 1,
                                    modifier = Modifier.testTag("search_pagination_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Previous page"
                                    )
                                }
                                val maxVisiblePages = minOf(webPagination.totalPages, 8)
                                for (pageNum in 1..maxVisiblePages) {
                                    val isCurrent = pageNum == webPagination.pageNumber
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clickable { goToPage(pageNum) }
                                            .testTag("search_pagination_page_$pageNum")
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isCurrent) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            border = if (isCurrent) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = pageNum.toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isCurrent) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { goToPage(webPagination.pageNumber + 1) },
                                    enabled = webPagination.pageNumber < webPagination.totalPages,
                                    modifier = Modifier.testTag("search_pagination_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Next page"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. People Also Ask Accordion
        if (response.peopleAlsoAsk.isNotEmpty()) {
            item(key = "people_also_ask_accordion") {
                PeopleAlsoAskAccordionCard(
                    items = response.peopleAlsoAsk,
                    onOpenSourceInReader = onOpenReader,
                    onSearchQuestion = onRelatedQueryClick
                )
            }
        }

        // Social posts & discussions live cleanly on the dedicated Social tab.

        // 5. Additional Cloud/Local Indexed Multi-Source Cards (Non-Duplicate)
        itemsIndexed(
            extraCloudRankedDocs,
            key = { idx, item -> "piva_firestore_doc_${idx}_${item.document.canonicalUrl}" }
        ) { idx, rankedItem ->
            val isPinned = rankedItem.document.canonicalUrl.lowercase() in pinnedUrlsSet ||
                rankedItem.document.url.lowercase() in pinnedUrlsSet
            PivaLivePreviewResultCard(
                rankedDoc = rankedItem,
                rankPosition = idx + displayedWebsites.size,
                isBookmarked = isPinned,
                highlightQuery = response.correctedOrNormalizedQuery.ifBlank { response.query },
                onFilterByDomain = onFilterByDomain,
                onOpenInReader = { title, url, sourceNode ->
                    onOpenReader(title, url, sourceNode)
                },
                onOpenSandboxPreview = onOpenSandboxPreview,
                onToggleBookmark = { doc ->
                    onTogglePinItem(
                        doc.canonicalUrl.ifBlank { doc.url },
                        doc.title,
                        doc.domain,
                        doc.snippet,
                        "WEBSITE",
                        doc.platform
                    )
                }
            )
        }

        // 7. Inline Multi-Source Images Strip (10+ Images, Ranked by Relevance & User Click Affinity)
        if (response.images.isNotEmpty()) {
            item(key = "inline_images_preview") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Images for \"${response.correctedOrNormalizedQuery}\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(onClick = { onQuickJumpSection(SearchSection.IMAGES) }) {
                                Text("View All (${response.images.size}) →")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            response.images.take(12).forEach { img ->
                                Column(
                                    modifier = Modifier
                                        .width(136.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { onOpenImageLightbox(img) }
                                        .padding(6.dp)
                                ) {
                                    PivaResilientImage(
                                        primaryUrl = img.thumbnailUrl.ifBlank { img.imageUrl },
                                        fallbackUrl = img.imageUrl.ifBlank { img.thumbnailUrl },
                                        contentDescription = img.title,
                                        placeholderDomain = img.domain,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(88.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = img.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = img.domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7B. Inline Multi-Source Videos Strip (10+ Videos, Ranked by Relevance & User Click Affinity)
        if (response.videos.isNotEmpty()) {
            item(key = "inline_videos_preview") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.OndemandVideo,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Videos for \"${response.correctedOrNormalizedQuery}\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(onClick = { onQuickJumpSection(SearchSection.VIDEOS) }) {
                                Text("View All (${response.videos.size}) →")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            response.videos.take(12).forEach { vid ->
                                Column(
                                    modifier = Modifier
                                        .width(184.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { onOpenVideoPlayer(vid) }
                                        .padding(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(98.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PivaResilientImage(
                                            primaryUrl = vid.thumbnailUrl,
                                            contentDescription = vid.title,
                                            placeholderDomain = vid.sourceNode,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.25f))
                                        )
                                        Icon(
                                            imageVector = Icons.Default.PlayCircleFilled,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.78f),
                                            shape = RoundedCornerShape(5.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                text = vid.durationOrFormat,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = vid.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = vid.creator,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Related Keywords & Searches Footer
        val cleanBaseQ = response.correctedOrNormalizedQuery.ifBlank { response.query }.trim()
        val relatedSearches = response.knowledgeOverview?.relatedQueries
            ?.filter { it.isNotBlank() && !it.startsWith("!") }
            ?.ifEmpty { null }
            ?: listOf(
                "$cleanBaseQ overview",
                "$cleanBaseQ latest news",
                "$cleanBaseQ facts",
                "$cleanBaseQ guide",
                "$cleanBaseQ official website",
                "$cleanBaseQ videos"
            )
        item(key = "google_style_related_searches_footer") {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("related_searches_footer_card")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Related Keywords",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val pairs = relatedSearches.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        pairs.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { rq ->
                                    Surface(
                                        onClick = { onRelatedQueryClick(rq) },
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = rq,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Latest news & news publisher coverage lives cleanly on the dedicated News tab with numbered pagination.
    }
}

@Composable
private fun PeopleAlsoAskAccordionCard(
    items: List<PeopleAlsoAskItem>,
    onOpenSourceInReader: (String, String, String) -> Unit,
    onSearchQuestion: (String) -> Unit
) {
    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .testTag("people_also_ask_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "People also ask",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            items.forEachIndexed { index, paa ->
                val isExpanded = expandedMap[paa.id] == true
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedMap[paa.id] = !isExpanded }
                        .padding(vertical = 7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = paa.question,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse answer" else "Expand answer",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(modifier = Modifier.padding(top = 6.dp)) {
                            Text(
                                text = paa.answerSnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onOpenSourceInReader(paa.sourceTitle, paa.sourceUrl, "Verified Source")
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("View Live Website", style = MaterialTheme.typography.labelSmall)
                                }
                                FilledTonalButton(
                                    onClick = { onSearchQuestion(paa.followUpQuery) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Search: ${paa.followUpQuery.take(20)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                if (index < items.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgeSynthesisCard(
    overview: KnowledgeOverview,
    onOpenSource: () -> Unit,
    onRelatedQueryClick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp)
            )
            .testTag("knowledge_synthesis_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Original Reference Extract • ${overview.term}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = overview.primarySourceUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onOpenSource,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("knowledge_read_full_post_button")
                ) {
                    Text("Read Original Post →", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = overview.encyclopedicSummary.ifBlank { overview.primaryDefinition },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (expanded) 16 else 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { expanded = !expanded }
                    )
                }

                if (!overview.heroThumbnailUrl.isNullOrBlank()) {
                    val context = LocalContext.current
                    Spacer(modifier = Modifier.width(10.dp))
                    AsyncImage(
                        model = buildZeroTraceImageRequest(context, overview.heroThumbnailUrl),
                        contentDescription = overview.term,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebsiteResultCard(
    site: WebsiteSearchResult,
    isPinned: Boolean,
    domainRuleAction: String? = null,
    verticalMetadata: com.example.data.VerticalCardMetadata? = null,
    isSelectedForCompare: Boolean = false,
    onToggleCompare: (() -> Unit)? = null,
    onOpenInPrivacyReader: () -> Unit,
    onQuickPeek: () -> Unit = {},
    onOpenHyperlinkInReader: (String, String, String) -> Unit,
    onOpenWaybackCached: () -> Unit,
    onSiteLinkClick: (SiteLinkItem) -> Unit,
    onAddToPortals: () -> Unit = {},
    onQuickSaveToCollectionAndOffline: () -> Unit = {},
    onTogglePin: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var addedToPortals by remember { mutableStateOf(false) }
    var savedLocally by remember(site.url) {
        mutableStateOf(com.example.data.PivaSecureLocalBookmarksEngine.isBookmarked(site.url))
    }

    val isBoostedDomain = domainRuleAction == "BOOST"
    val isBlockedDomain = domainRuleAction == "BLOCK"

    if (isBlockedDomain) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("website_result_blocked_${site.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Blocked domain: ${site.domain}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = {
                        com.example.data.PivaBrowserEcosystemStore.removeDomainPreference(site.domain)
                    },
                    modifier = Modifier.testTag("website_unblock_domain_${site.id}")
                ) {
                    Text("Undo", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    Surface(
        onClick = onOpenExternal,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = if (isBoostedDomain) 2.dp else 1.dp,
        border = BorderStroke(
            width = if (isBoostedDomain) 1.5.dp else 1.dp,
            color = if (isBoostedDomain) Color(0xFF10B981).copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("website_result_card_${site.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Row 1: Editorial Source Header + Clear Lens Badges + 1-Tap Boost / Block / Pin
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    PivaBrandLogoBadge(
                        domain = site.domain,
                        brandName = site.title,
                        size = 28.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = site.domain,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isBoostedDomain) {
                                Surface(
                                    color = Color(0xFF10B981).copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Boosted",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF10B981),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = site.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 1-Tap Domain Boost & Block Controls + Bookmark (all 48.dp touch targets)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (isBoostedDomain) {
                                com.example.data.PivaBrowserEcosystemStore.removeDomainPreference(site.domain)
                            } else {
                                com.example.data.PivaBrowserEcosystemStore.setDomainPreference(site.domain, "BOOST")
                            }
                        },
                        modifier = Modifier.testTag("website_boost_domain_${site.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ThumbUp,
                            contentDescription = if (isBoostedDomain) "Remove domain boost" else "Boost ${site.domain}",
                            modifier = Modifier.size(18.dp),
                            tint = if (isBoostedDomain) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            com.example.data.PivaBrowserEcosystemStore.setDomainPreference(site.domain, "BLOCK")
                        },
                        modifier = Modifier.testTag("website_block_domain_${site.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Block ${site.domain}",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onTogglePin
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Pin result",
                            modifier = Modifier.size(18.dp),
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: Crisp Editorial Headline + High-Contrast Extract + Optional Thumbnail
            val context = LocalContext.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = site.title.trim(),
                        style = MaterialTheme.typography.titleMedium.copy(lineHeight = 22.sp),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = site.snippet.trim(),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!site.thumbnailUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(12.dp))
                    AsyncImage(
                        model = buildZeroTraceImageRequest(context, site.thumbnailUrl),
                        contentDescription = site.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }

            // Structured Specialist Vertical Metadata Badges + Product/Course Compare Toggle
            if (verticalMetadata != null) {
                Spacer(modifier = Modifier.height(8.dp))
                PivaVerticalMetadataStrip(
                    metadata = verticalMetadata,
                    isSelectedForCompare = isSelectedForCompare,
                    onToggleCompare = onToggleCompare
                )
            }

            // Clean site links / outbound links only when available (no % match, Live Crawled, Fast Reader, Quick Peek, or Save Offline clutter)
            if (site.outboundHyperlinks.isNotEmpty() || site.siteLinks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    site.outboundHyperlinks.take(3).forEach { hl ->
                        Surface(
                            onClick = {
                                onOpenHyperlinkInReader(hl.anchorText, hl.targetUrl, hl.targetDomain)
                            },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "↳ ${hl.anchorText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    site.siteLinks.take(2).forEach { sl ->
                        Surface(
                            onClick = { onSiteLinkClick(sl) },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = sl.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScholarPapersResultsList(
    papers: List<ScholarPaperSearchResult>,
    query: String,
    pinnedUrlsSet: Set<String>,
    onOpenReader: (String, String, String) -> Unit,
    onOpenCitationModal: (ScholarPaperSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    if (papers.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No peer-reviewed academic papers found for \"$query\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("scholar_results_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(papers, key = { idx, paper -> "${paper.id}_$idx" }) { _, paper ->
            val isPinned = paper.doiUrl.lowercase() in pinnedUrlsSet
            Card(
                onClick = { onOpenReader(paper.title, paper.doiUrl, paper.sourceNode) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scholar_paper_card_${paper.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "PEER-REVIEWED • ${paper.publishedYear}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Cited by ${paper.citationCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    onTogglePinItem(
                                        paper.doiUrl,
                                        paper.title,
                                        "doi.org",
                                        "${paper.authors} (${paper.publishedYear}) • ${paper.journalOrPublisher}",
                                        "SCHOLAR",
                                        paper.sourceNode
                                    )
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Pin academic paper",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = paper.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${paper.authors} — ${paper.journalOrPublisher} (${paper.publishedYear})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = paper.abstractSnippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onOpenCitationModal(paper) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("cite_paper_button_${paper.id}")
                        ) {
                            Icon(Icons.Default.FormatQuote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cite (APA / BibTeX)", style = MaterialTheme.typography.labelSmall)
                        }

                        OutlinedButton(
                            onClick = { onOpenReader(paper.title, paper.doiUrl, paper.sourceNode) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Inspect DOI Record", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScholarCitationModalDialog(
    paper: ScholarPaperSearchResult,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var copiedMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scholar Citation Generator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close citation modal")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "APA 7th Edition Format",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = paper.apaCitation,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("APA Citation", paper.apaCitation))
                        copiedMsg = "Copied APA 7th Edition citation to clipboard!"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy APA Citation")
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "BibTeX Entry",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = paper.bibtexCitation,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("BibTeX Citation", paper.bibtexCitation))
                        copiedMsg = "Copied BibTeX entry to clipboard!"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy BibTeX Entry")
                }

                if (!copiedMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = copiedMsg!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ImagesResultsGrid(
    images: List<ImageSearchResult>,
    query: String,
    onImageClick: (ImageSearchResult) -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = onOpenReader
) {
    val context = LocalContext.current
    var selectedImageSource by remember(query) { mutableStateOf("All") }

    if (images.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No images found for \"$query\". Try a broader subject keyword.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val filteredImages = remember(images, selectedImageSource) {
        when (selectedImageSource) {
            "Unsplash & Pexels" -> images.filter {
                it.domain.contains("unsplash", ignoreCase = true) ||
                    it.domain.contains("pexels", ignoreCase = true) ||
                    it.domain.contains("pixabay", ignoreCase = true) ||
                    it.domain.contains("flickr", ignoreCase = true)
            }
            "Canva & Graphics" -> images.filter {
                it.domain.contains("canva", ignoreCase = true) ||
                    it.domain.contains("freepik", ignoreCase = true) ||
                    it.domain.contains("dribbble", ignoreCase = true) ||
                    it.domain.contains("behance", ignoreCase = true) ||
                    it.authorOrLicense.contains("Canva", ignoreCase = true) ||
                    it.authorOrLicense.contains("Graphic", ignoreCase = true) ||
                    it.authorOrLicense.contains("Logo", ignoreCase = true)
            }
            "YouTube & Social" -> images.filter {
                it.domain.contains("youtube", ignoreCase = true) ||
                    it.domain.contains("facebook", ignoreCase = true) ||
                    it.domain.contains("instagram", ignoreCase = true) ||
                    it.domain.contains("reddit", ignoreCase = true) ||
                    it.domain.contains("pinterest", ignoreCase = true)
            }
            "Live Web" -> images.filter {
                !it.sourceNode.contains("Wikimedia", ignoreCase = true) &&
                    !it.domain.contains("wikimedia", ignoreCase = true) &&
                    !it.domain.contains("wikipedia", ignoreCase = true)
            }
            "Wikimedia" -> images.filter {
                it.sourceNode.contains("Wikimedia", ignoreCase = true) ||
                    it.domain.contains("wikimedia", ignoreCase = true) ||
                    it.domain.contains("wikipedia", ignoreCase = true)
            }
            else -> images
        }.ifEmpty { images }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("All", "Unsplash & Pexels", "Canva & Graphics", "YouTube & Social", "Live Web", "Wikimedia").forEach { filter ->
                FilterChip(
                    selected = selectedImageSource == filter,
                    onClick = { selectedImageSource = filter },
                    label = {
                        val suffix = if (filter == "All") " (${images.size})" else ""
                        Text("$filter$suffix", style = MaterialTheme.typography.labelSmall)
                    },
                    modifier = Modifier.testTag("images_filter_${filter.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 165.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("images_results_grid"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(count = filteredImages.size, key = { idx -> "${filteredImages[idx].id}_$idx" }) { idx ->
                val img = filteredImages[idx]
                Card(
                    onClick = { onImageClick(img) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("image_result_card_${img.id}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            PivaResilientImage(
                                primaryUrl = img.thumbnailUrl.ifBlank { img.imageUrl },
                                fallbackUrl = img.imageUrl.ifBlank { img.thumbnailUrl },
                                contentDescription = img.title,
                                placeholderDomain = img.domain,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = img.domain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = "${img.width}×${img.height}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = img.title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = img.authorOrLicense.takeIf {
                                    it.isNotBlank() && !it.equals(img.domain, ignoreCase = true)
                                }?.let { "${img.domain} • $it" } ?: img.domain,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { onImageClick(img) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Preview", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onOpenFullBrowser(img.title, img.sourcePageUrl, img.sourceNode)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Live Site", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideosResultsList(
    videos: List<VideoSearchResult>,
    query: String,
    onVideoClick: (VideoSearchResult) -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = onOpenReader
) {
    val context = LocalContext.current
    var selectedVideoPlatform by remember(query) { mutableStateOf("All") }

    if (videos.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No videos found for \"$query\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val filteredVideos = remember(videos, selectedVideoPlatform) {
        when (selectedVideoPlatform) {
            "YouTube" -> videos.filter {
                it.videoPageUrl.contains("youtube.com", ignoreCase = true) ||
                    it.videoPageUrl.contains("youtu.be", ignoreCase = true) ||
                    it.creator.contains("YouTube", ignoreCase = true)
            }
            "Facebook / Reels" -> videos.filter {
                it.videoPageUrl.contains("facebook.com", ignoreCase = true) ||
                    it.videoPageUrl.contains("fb.watch", ignoreCase = true) ||
                    it.videoPageUrl.contains("instagram.com", ignoreCase = true) ||
                    it.videoPageUrl.contains("tiktok.com", ignoreCase = true) ||
                    it.creator.contains("Facebook", ignoreCase = true)
            }
            "Pexels / Canva" -> videos.filter {
                it.videoPageUrl.contains("pexels.com", ignoreCase = true) ||
                    it.videoPageUrl.contains("canva.com", ignoreCase = true) ||
                    it.videoPageUrl.contains("pixabay.com", ignoreCase = true) ||
                    it.creator.contains("Pexels", ignoreCase = true) ||
                    it.creator.contains("Canva", ignoreCase = true)
            }
            "Vimeo / Web" -> videos.filter {
                !it.videoPageUrl.contains("youtube.com", ignoreCase = true) &&
                    !it.videoPageUrl.contains("youtu.be", ignoreCase = true) &&
                    !it.videoPageUrl.contains("facebook.com", ignoreCase = true) &&
                    !it.videoPageUrl.contains("tiktok.com", ignoreCase = true)
            }
            else -> videos
        }.ifEmpty { videos }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("All", "YouTube", "Facebook / Reels", "Pexels / Canva", "Vimeo / Web").forEach { plat ->
                FilterChip(
                    selected = selectedVideoPlatform == plat,
                    onClick = { selectedVideoPlatform = plat },
                    label = {
                        val suffix = if (plat == "All") " (${videos.size})" else ""
                        Text("$plat$suffix", style = MaterialTheme.typography.labelSmall)
                    },
                    modifier = Modifier.testTag("videos_filter_${plat.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("videos_results_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(filteredVideos, key = { idx, video -> "${video.id}_$idx" }) { _, video ->
                Card(
                    onClick = { onVideoClick(video) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_result_card_${video.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 140.dp, height = 94.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.Center
                            ) {
                                PivaResilientImage(
                                    primaryUrl = video.thumbnailUrl,
                                    contentDescription = video.title,
                                    placeholderDomain = video.sourceNode,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.28f))
                                )
                                Icon(
                                    imageVector = Icons.Default.PlayCircleFilled,
                                    contentDescription = "Play video",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                                Surface(
                                    color = Color.Black.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(5.dp)
                                ) {
                                    Text(
                                        text = video.durationOrFormat,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${video.creator} • ${video.viewsOrDownloads}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = video.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onVideoClick(video) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayCircleFilled,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Preview In-App", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    onOpenFullBrowser(video.title, video.videoPageUrl, video.creator)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Watch Live Site", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class OsmPlaceCoordinate(
    val displayName: String,
    val lat: Double,
    val lon: Double,
    val categoryType: String,
    val recommendedZoom: Int
)

private fun resolveDefaultCoordinates(query: String): OsmPlaceCoordinate {
    val q = query.trim().lowercase()
    return when {
        q == "usa" || q == "united states" || q == "america" ->
            OsmPlaceCoordinate("United States of America", 38.8951, -77.0364, "Country • North America", 5)
        q == "uk" || q == "united kingdom" || q == "london" || q == "britain" ->
            OsmPlaceCoordinate("London, United Kingdom", 51.5074, -0.1278, "Capital & Country • Europe", 6)
        q == "nepal" || q == "kathmandu" ->
            OsmPlaceCoordinate("Kathmandu, Nepal", 27.7172, 85.3240, "Country & Capital • South Asia", 7)
        q == "india" || q == "new delhi" || q == "mumbai" ->
            OsmPlaceCoordinate("New Delhi, India", 28.6139, 77.2090, "Country & Capital • South Asia", 5)
        q.contains("japan") || q.contains("tokyo") ->
            OsmPlaceCoordinate("Tokyo, Japan", 35.6762, 139.6503, "Country & Capital • East Asia", 6)
        q.contains("france") || q.contains("paris") ->
            OsmPlaceCoordinate("Paris, France", 48.8566, 2.3522, "Country & Capital • Europe", 6)
        q.contains("germany") || q.contains("berlin") ->
            OsmPlaceCoordinate("Berlin, Germany", 52.5200, 13.4050, "Country & Capital • Europe", 6)
        q.contains("canada") || q.contains("ottawa") || q.contains("toronto") ->
            OsmPlaceCoordinate("Ottawa, Canada", 45.4215, -75.6972, "Country • North America", 5)
        q.contains("australia") || q.contains("sydney") ->
            OsmPlaceCoordinate("Sydney, Australia", -33.8688, 151.2093, "Country & Metropolis • Oceania", 5)
        else ->
            OsmPlaceCoordinate("$query (Global Reference)", 37.7749, -122.4194, "Geographic Search Region", 5)
    }
}

private fun latLonToTileXY(lat: Double, lon: Double, zoom: Int): Pair<Int, Int> {
    val z = zoom.coerceIn(2, 16)
    val n = 2.0.pow(z.toDouble())
    val safeLat = lat.coerceIn(-85.0, 85.0)
    val safeLon = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
    val x = ((safeLon + 180.0) / 360.0 * n).toInt().coerceIn(0, n.toInt() - 1)
    val latRad = Math.toRadians(safeLat)
    val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / Math.PI) / 2.0 * n)
        .toInt()
        .coerceIn(0, n.toInt() - 1)
    return x to y
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveOpenStreetMapAtlasCard(
    query: String,
    onOpenReader: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val cleanQuery = query.trim().ifBlank { "World" }
    val encodedQuery = Uri.encode(cleanQuery)
    val osmSearchUrl = "https://www.openstreetmap.org/search?query=$encodedQuery"

    val defaultCoord = remember(cleanQuery) { resolveDefaultCoordinates(cleanQuery) }
    var activePlace by remember(cleanQuery) { mutableStateOf(defaultCoord) }
    var discoveredPlaces by remember(cleanQuery) { mutableStateOf(listOf(defaultCoord)) }
    var zoomLevel by remember(cleanQuery) { mutableIntStateOf(defaultCoord.recommendedZoom) }
    var panOffsetX by remember(cleanQuery) { mutableIntStateOf(0) }
    var panOffsetY by remember(cleanQuery) { mutableIntStateOf(0) }

    LaunchedEffect(cleanQuery) {
        val fetched = withContext(Dispatchers.IO) {
            try {
                val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=4&q=$encodedQuery")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )
                    setRequestProperty("Accept", "application/json")
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    val list = mutableListOf<OsmPlaceCoordinate>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                        val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                        val disp = obj.optString("display_name").ifBlank { cleanQuery }
                        val type = obj.optString("type", "location").replaceFirstChar { it.uppercase() }
                        val recZoom = when (type.lowercase()) {
                            "country", "continent" -> 5
                            "state", "administrative", "region" -> 6
                            "city", "town" -> 10
                            else -> 7
                        }
                        list += OsmPlaceCoordinate(
                            displayName = disp,
                            lat = lat,
                            lon = lon,
                            categoryType = type,
                            recommendedZoom = recZoom
                        )
                    }
                    list
                } else {
                    emptyList()
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (fetched.isNotEmpty()) {
            discoveredPlaces = fetched
            activePlace = fetched.first()
            zoomLevel = fetched.first().recommendedZoom
            panOffsetX = 0
            panOffsetY = 0
        }
    }

    val (baseTileX, baseTileY) = remember(activePlace, zoomLevel, panOffsetX, panOffsetY) {
        val (tx, ty) = latLonToTileXY(activePlace.lat, activePlace.lon, zoomLevel)
        val maxTile = (1 shl zoomLevel) - 1
        val finalX = ((tx + panOffsetX) % (maxTile + 1) + (maxTile + 1)) % (maxTile + 1)
        val finalY = (ty + panOffsetY).coerceIn(0, maxTile)
        finalX to finalY
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                RoundedCornerShape(18.dp)
            )
            .testTag("interactive_osm_atlas_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = "Live Map",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "OpenStreetMap Live Atlas • $cleanQuery",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "${activePlace.displayName.take(64)} • Lat ${
                            String.format(Locale.US, "%.4f", activePlace.lat)
                        }, Lon ${String.format(Locale.US, "%.4f", activePlace.lon)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = {
                        onOpenReader(
                            "$cleanQuery — OpenStreetMap",
                            osmSearchUrl,
                            "openstreetmap.org"
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("Full Map →", style = MaterialTheme.typography.labelSmall)
                }
            }

            val mapRendererCrashTick by SafeWebViewSupport.rendererCrashCountFlow.collectAsState()
            val mapRendererStateVersion by SafeWebViewSupport.rendererStateVersionFlow.collectAsState()
            val webViewSafeForMap = remember(mapRendererCrashTick, mapRendererStateVersion) {
                SafeWebViewSupport.isSecondaryWebViewAllowed()
            }
            var useInteractiveLeafletMap by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (webViewSafeForMap) {
                    FilterChip(
                        selected = useInteractiveLeafletMap,
                        onClick = { useInteractiveLeafletMap = true },
                        label = { Text("Interactive Touch Map (Pan & Zoom)", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                FilterChip(
                    selected = !useInteractiveLeafletMap,
                    onClick = { useInteractiveLeafletMap = false },
                    label = { Text("Fast Tile Grid View", style = MaterialTheme.typography.labelSmall) }
                )
            }

            // Interactive OpenStreetMap Canvas (Touch-Panable Leaflet Map OR 3x2 Carto Voyager CDN Tile Grid)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFCDE2F0))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                if (useInteractiveLeafletMap && webViewSafeForMap) {
                    val mapCtx = LocalContext.current
                    androidx.compose.runtime.DisposableEffect(Unit) {
                        SafeWebViewSupport.onLiveBrowserOpened(mapCtx)
                        onDispose { SafeWebViewSupport.onLiveBrowserClosed() }
                    }
                    val bboxMinLon = (activePlace.lon - (10.0 / zoomLevel.coerceAtLeast(1))).coerceIn(-179.9, 179.9)
                    val bboxMinLat = (activePlace.lat - (6.0 / zoomLevel.coerceAtLeast(1))).coerceIn(-85.0, 85.0)
                    val bboxMaxLon = (activePlace.lon + (10.0 / zoomLevel.coerceAtLeast(1))).coerceIn(-179.9, 179.9)
                    val bboxMaxLat = (activePlace.lat + (6.0 / zoomLevel.coerceAtLeast(1))).coerceIn(-85.0, 85.0)
                    val embedOsmUrl = "https://www.openstreetmap.org/export/embed.html?bbox=$bboxMinLon%2C$bboxMinLat%2C$bboxMaxLon%2C$bboxMaxLat&layer=mapnik&marker=${activePlace.lat}%2C${activePlace.lon}"

                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            runCatching {
                                WebView(ctx).apply {
                                    SafeWebViewSupport.configureSafeWebView(
                                        webView = this,
                                        enableZoomControls = false,
                                        useWideViewport = true
                                    )
                                    webViewClient = SafeWebViewSupport.createCrashSafeClient(
                                        onRendererProcessGone = {
                                            useInteractiveLeafletMap = false
                                        }
                                    )
                                    SafeWebViewSupport.loadUrlIfChanged(this, embedOsmUrl)
                                }
                            }.getOrElse {
                                useInteractiveLeafletMap = false
                                android.view.View(ctx)
                            }
                        },
                        update = { view ->
                            (view as? WebView)?.let { SafeWebViewSupport.loadUrlIfChanged(it, embedOsmUrl) }
                        },
                        onRelease = { view ->
                            (view as? WebView)?.let {
                                SafeWebViewSupport.destroySafely(it, rendererAlreadyGone = SafeWebViewSupport.isWebViewRendererUnsafe())
                            }
                        }
                    )
                } else {
                    val maxTile = ((1 shl zoomLevel) - 1).coerceAtLeast(1)
                    Column(modifier = Modifier.fillMaxSize()) {
                        for (dy in 0..1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                for (dx in -1..1) {
                                    val tileX = ((baseTileX + dx) % (maxTile + 1) + (maxTile + 1)) % (maxTile + 1)
                                    val tileY = (baseTileY + dy).coerceIn(0, maxTile)
                                    val subdomain = when ((tileX + tileY).mod(3)) {
                                        0 -> "a"
                                        1 -> "b"
                                        else -> "c"
                                    }
                                    val tileUrl = "https://$subdomain.basemaps.cartocdn.com/rastertiles/voyager/$zoomLevel/$tileX/$tileY.png"
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize()
                                            .background(Color(0xFFD6E7F2))
                                            .border(0.5.dp, Color(0x28004466)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Z$zoomLevel ($tileX,$tileY)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0x55004466)
                                        )
                                        AsyncImage(
                                            model = buildZeroTraceImageRequest(context, tileUrl),
                                            contentDescription = "OpenStreetMap tile ($tileX, $tileY)",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Center Location Marker Badge Overlay
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(999.dp),
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = "Map Pin",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${activePlace.displayName.substringBefore(",")} (${String.format(Locale.US, "%.2f", activePlace.lat)}°, ${String.format(Locale.US, "%.2f", activePlace.lon)}°)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Interactive Zoom & Pan Control Strip at Bottom of Map Canvas
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = { zoomLevel = (zoomLevel - 1).coerceAtLeast(2) },
                            label = { Text("− Zoom Out", style = MaterialTheme.typography.labelSmall) }
                        )
                        AssistChip(
                            onClick = { zoomLevel = (zoomLevel + 1).coerceAtMost(15) },
                            label = { Text("+ Zoom In (${zoomLevel}x)", style = MaterialTheme.typography.labelSmall) }
                        )
                        if (!useInteractiveLeafletMap) {
                            AssistChip(
                                onClick = { panOffsetX -= 1 },
                                label = { Text("←", style = MaterialTheme.typography.labelSmall) }
                            )
                            AssistChip(
                                onClick = { panOffsetY -= 1 },
                                label = { Text("↑", style = MaterialTheme.typography.labelSmall) }
                            )
                            AssistChip(
                                onClick = { panOffsetY += 1 },
                                label = { Text("↓", style = MaterialTheme.typography.labelSmall) }
                            )
                            AssistChip(
                                onClick = { panOffsetX += 1 },
                                label = { Text("→", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            if (discoveredPlaces.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    discoveredPlaces.forEach { place ->
                        FilterChip(
                            selected = activePlace.displayName == place.displayName,
                            onClick = {
                                activePlace = place
                                zoomLevel = place.recommendedZoom
                                panOffsetX = 0
                                panOffsetY = 0
                            },
                            label = {
                                Text(
                                    text = place.displayName.substringBefore(","),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapsResultsView(
    query: String,
    pinnedEntity: com.example.data.remote.WikidataPinnedEntity? = null,
    initialHqPins: List<com.example.data.remote.ProgressiveMapPin> = emptyList(),
    localResult: com.example.data.remote.ProgressiveLocalSearchResult? = null,
    isLoadingLocalMaps: Boolean = false,
    onRunProgressiveLocalMaps: (String, Double, Double) -> Unit = { _, _, _ -> },
    onGeocodeAndRunProgressiveMaps: (String, String) -> Unit = { _, _ -> },
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = onOpenReader
) {
    val cleanQuery = query.trim().ifBlank { "World" }
    val encodedQuery = Uri.encode(cleanQuery)
    val osmSearchUrl = "https://www.openstreetmap.org/search?query=$encodedQuery"
    val googleMapsUrl = "https://www.google.com/maps/search/?api=1&query=$encodedQuery"
    val wikimapiaUrl = "https://wikimapia.org/#lang=en&q=$encodedQuery"
    val wikiAtlasUrl = "https://en.wikipedia.org/wiki/${cleanQuery.replace(" ", "_")}"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("maps_results_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "progressive_local_maps_overpass_panel") {
            PivaProgressiveLocalMapsPanel(
                query = cleanQuery,
                pinnedEntity = pinnedEntity,
                initialHqPins = initialHqPins,
                localResult = localResult,
                isLoading = isLoadingLocalMaps,
                onRunLocalSearchWithCoords = onRunProgressiveLocalMaps,
                onGeocodeAndRunLocalSearch = onGeocodeAndRunProgressiveMaps,
                onOpenUrl = onOpenFullBrowser
            )
        }

        item(key = "interactive_osm_map_card") {
            InteractiveOpenStreetMapAtlasCard(
                query = cleanQuery,
                onOpenReader = onOpenReader
            )
        }

        val mapPortals = listOf(
            Triple(
                "$cleanQuery — OpenStreetMap Live Street & Terrain Atlas",
                osmSearchUrl,
                "openstreetmap.org • Verified Open Geographic Database"
            ),
            Triple(
                "$cleanQuery — Google Maps Satellite, Street View & Directions",
                googleMapsUrl,
                "google.com/maps • Global Satellite & Navigation Portal"
            ),
            Triple(
                "$cleanQuery — Wikimapia Places, Landmarks & Coordinates",
                wikimapiaUrl,
                "wikimapia.org • Community Geographic Encyclopedia"
            ),
            Triple(
                "$cleanQuery — Wikipedia Geography, Borders & Demographics",
                wikiAtlasUrl,
                "en.wikipedia.org • Verified Geographic & Regional Reference"
            )
        )

        itemsIndexed(mapPortals, key = { idx, portal -> "${portal.second}_$idx" }) { _, (title, url, subtitle) ->
            Card(
                onClick = {
                    onOpenReader(title, url, subtitle.substringBefore(" • "))
                },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = {
                            onOpenReader(title, url, subtitle.substringBefore(" • "))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("View Live Map", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodeRepositoriesResultsList(
    repos: List<CodeRepoSearchResult>,
    query: String,
    pinnedUrlsSet: Set<String>,
    onOpenReader: (String, String, String) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    if (repos.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No open-source GitHub repositories found for \"$query\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("code_results_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(repos, key = { idx, repo -> "${repo.id}_$idx" }) { _, repo ->
            val isPinned = repo.repoUrl.lowercase() in pinnedUrlsSet
            Card(
                onClick = { onOpenReader(repo.fullName, repo.repoUrl, repo.sourceNode) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_repo_card_${repo.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = repo.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = repo.language,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    onTogglePinItem(
                                        repo.repoUrl,
                                        repo.fullName,
                                        "github.com",
                                        repo.description,
                                        "OPEN SOURCE",
                                        repo.sourceNode
                                    )
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Pin repository",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = repo.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${repo.starsCount} stars",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ForkRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "${repo.forksCount} forks",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Text(
                            text = "License: ${repo.licenseName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (repo.updatedDate.isNotBlank()) {
                            Text(
                                text = "Updated ${repo.updatedDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (repo.topics.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            repo.topics.forEach { topic ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "#$topic",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PivaNumberedPaginationBar(
    pageNumber: Int,
    totalPages: Int,
    startIndexOneBased: Int,
    endIndexOneBased: Int,
    totalItems: Int,
    itemLabel: String,
    testTagPrefix: String,
    onSelectPage: (Int) -> Unit
) {
    if (totalItems <= 0) return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("${testTagPrefix}_pagination_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Showing $startIndexOneBased–$endIndexOneBased of $totalItems $itemLabel • Page $pageNumber of $totalPages",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            if (totalPages > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onSelectPage((pageNumber - 1).coerceAtLeast(1)) },
                        enabled = pageNumber > 1,
                        modifier = Modifier.testTag("${testTagPrefix}_pagination_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous page"
                        )
                    }
                    val maxVisiblePages = minOf(totalPages, 10)
                    for (pageNum in 1..maxVisiblePages) {
                        val isCurrent = pageNum == pageNumber
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { onSelectPage(pageNum) }
                                .testTag("${testTagPrefix}_pagination_page_$pageNum")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = if (isCurrent) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = pageNum.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = { onSelectPage((pageNumber + 1).coerceAtMost(totalPages)) },
                        enabled = pageNumber < totalPages,
                        modifier = Modifier.testTag("${testTagPrefix}_pagination_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next page"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GovernmentResultsList(
    governmentSites: List<WebsiteSearchResult>,
    query: String,
    pinnedUrlsSet: Set<String>,
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = onOpenReader,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    var currentGovPage by remember(query) { mutableIntStateOf(1) }
    val govListState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()

    if (governmentSites.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "No official government portals found for \"$query\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val govPagination = remember(governmentSites, currentGovPage) {
        com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(
            items = governmentSites,
            requestedPage = currentGovPage,
            pageSize = 10
        )
    }

    LazyColumn(
        state = govListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("government_results_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "government_portal_header") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Official Government & Public Institutions",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${governmentSites.size} verified government, ministry, central bank & intergovernmental portals for \"$query\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        itemsIndexed(govPagination.items, key = { idx, site -> "gov_${site.id}_$idx" }) { _, site ->
            val isPinned = site.url.lowercase() in pinnedUrlsSet
            Card(
                onClick = { onOpenFullBrowser(site.title, site.url, site.domain) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("government_result_card_${site.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PivaBrandLogoBadge(
                                domain = site.domain,
                                brandName = site.domain,
                                size = 20.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = site.domain,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = site.sourceNode.ifBlank { "Official Government Portal" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onTogglePinItem(
                                    site.url,
                                    site.title,
                                    site.domain,
                                    site.snippet,
                                    "GOVERNMENT",
                                    site.sourceNode
                                )
                            }
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Pin government website",
                                modifier = Modifier.size(18.dp),
                                tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = site.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (site.snippet.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = site.snippet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onOpenFullBrowser(site.title, site.url, site.domain) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Portal", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onOpenReader(site.title, site.url, site.domain) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Reader", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item(key = "gov_pagination_${govPagination.pageNumber}_${govPagination.totalPages}") {
            PivaNumberedPaginationBar(
                pageNumber = govPagination.pageNumber,
                totalPages = govPagination.totalPages,
                startIndexOneBased = govPagination.startIndexOneBased,
                endIndexOneBased = govPagination.endIndexOneBased,
                totalItems = govPagination.totalItems,
                itemLabel = "government portals",
                testTagPrefix = "government",
                onSelectPage = { target ->
                    val clamped = target.coerceIn(1, govPagination.totalPages)
                    if (clamped != currentGovPage) {
                        currentGovPage = clamped
                        scrollScope.launch { govListState.animateScrollToItem(0) }
                    }
                }
            )
        }
    }
}

@Composable
private fun NewsFeedResultsList(
    newsItems: List<NewsSearchResult>,
    query: String,
    pinnedUrlsSet: Set<String>,
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit = onOpenReader,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    var selectedOutlet by remember(query) { mutableStateOf("All") }
    var currentNewsPage by remember(query, selectedOutlet) { mutableIntStateOf(1) }
    val newsListState = rememberLazyListState()
    val newsScrollScope = rememberCoroutineScope()

    if (newsItems.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No chronological news dispatches found for \"$query\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val outletOptions = remember(newsItems) {
        val counts = newsItems
            .map { it.authorOrOutlet.ifBlank { it.domain }.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(8)
        listOf("All") + counts
    }

    val filteredNews = remember(newsItems, selectedOutlet) {
        if (selectedOutlet == "All") newsItems
        else newsItems.filter {
            it.authorOrOutlet.equals(selectedOutlet, ignoreCase = true) ||
                it.domain.contains(selectedOutlet, ignoreCase = true)
        }.ifEmpty { newsItems }
    }

    val newsPagination = remember(filteredNews, currentNewsPage) {
        com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(
            items = filteredNews,
            requestedPage = currentNewsPage,
            pageSize = 10
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            outletOptions.forEach { outlet ->
                FilterChip(
                    selected = selectedOutlet == outlet,
                    onClick = {
                        selectedOutlet = outlet
                        currentNewsPage = 1
                    },
                    label = {
                        val suffix = if (outlet == "All") " (${newsItems.size})" else ""
                        Text("$outlet$suffix", style = MaterialTheme.typography.labelSmall)
                    },
                    modifier = Modifier.testTag("news_filter_${outlet.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                )
            }
        }

        LazyColumn(
            state = newsListState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("news_results_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(newsPagination.items, key = { idx, item -> "${item.id}_${newsPagination.pageNumber}_$idx" }) { _, item ->
                val isPinned = item.url.lowercase() in pinnedUrlsSet
                Card(
                    onClick = { onOpenFullBrowser(item.title, item.url, item.sourceNode) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("news_result_card_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                PivaBrandLogoBadge(
                                    domain = item.domain,
                                    brandName = item.authorOrOutlet,
                                    size = 18.dp
                                )
                                Text(
                                    text = "${item.publishedDate} • ${item.authorOrOutlet}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.engagementLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                IconButton(
                                    onClick = {
                                        onTogglePinItem(
                                            item.url,
                                            item.title,
                                            item.domain,
                                            item.summary,
                                            "NEWS",
                                            item.sourceNode
                                        )
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "Pin news article",
                                        modifier = Modifier.size(18.dp),
                                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val cleanNewsSummary = remember(item.id, item.summary, item.title) {
                                    com.example.data.remote.PivaLiveWebSearchCrawler.sanitizeNewsSummary(
                                        rawSummary = item.summary,
                                        title = item.title,
                                        outletName = item.authorOrOutlet.ifBlank { item.domain }
                                    )
                                }
                                // Display ONLY authentic publisher meta description (never synthetic placeholder copy)
                                if (cleanNewsSummary.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = cleanNewsSummary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            val thumbUrl = item.imageUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
                            if (thumbUrl != null) {
                                PivaResilientImage(
                                    primaryUrl = thumbUrl,
                                    contentDescription = item.title,
                                    placeholderDomain = item.domain,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { onOpenFullBrowser(item.title, item.url, item.sourceNode) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Article", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            item(key = "news_pagination_${newsPagination.pageNumber}_${newsPagination.totalPages}") {
                PivaNumberedPaginationBar(
                    pageNumber = newsPagination.pageNumber,
                    totalPages = newsPagination.totalPages,
                    startIndexOneBased = newsPagination.startIndexOneBased,
                    endIndexOneBased = newsPagination.endIndexOneBased,
                    totalItems = newsPagination.totalItems,
                    itemLabel = "news articles",
                    testTagPrefix = "news",
                    onSelectPage = { target ->
                        val clamped = target.coerceIn(1, newsPagination.totalPages)
                        if (clamped != currentNewsPage) {
                            currentNewsPage = clamped
                            newsScrollScope.launch { newsListState.animateScrollToItem(0) }
                        }
                    }
                )
            }
        }
    }
}

private data class UnifiedSocialCardItem(
    val id: String,
    val platform: String,
    val domain: String,
    val author: String,
    val title: String,
    val body: String,
    val url: String,
    val engagementText: String,
    val hashtags: List<String> = emptyList()
)

@Composable
private fun SocialPostsResultsList(
    query: String,
    socialPosts: List<com.example.data.remote.PivaSocialPost>,
    socialWebsites: List<WebsiteSearchResult>,
    socialTrends: List<com.example.data.remote.SocialTrendSignal>,
    qaDiscussions: List<com.example.data.QaDiscussionResult> = emptyList(),
    onOpenReader: (String, String, String) -> Unit,
    onOpenFullBrowser: (String, String, String) -> Unit
) {
    var selectedPlatform by remember(query) { mutableStateOf("All") }
    var currentSocialPage by remember(query, selectedPlatform) { mutableIntStateOf(1) }
    val socialListState = rememberLazyListState()
    val socialScrollScope = rememberCoroutineScope()

    val combinedItems = remember(socialPosts, socialWebsites, qaDiscussions) {
        val seenUrls = LinkedHashSet<String>()
        val items = mutableListOf<UnifiedSocialCardItem>()

        socialPosts.forEach { post ->
            val key = post.url.trim().lowercase()
            if (key.isNotBlank() && seenUrls.add(key)) {
                val dom = runCatching { URI(post.url).host.orEmpty().removePrefix("www.") }.getOrDefault(post.platform.lowercase())
                val metrics = buildList {
                    if (post.likes > 0) add("${post.likes} likes")
                    if (post.comments > 0) add("${post.comments} comments")
                    if (post.shares > 0) add("${post.shares} shares")
                }.joinToString(" • ")
                items += UnifiedSocialCardItem(
                    id = "sp_${post.id}",
                    platform = post.platform.ifBlank { dom },
                    domain = dom.ifBlank { "social.web" },
                    author = post.authorName.ifBlank { post.platform },
                    title = post.title.ifBlank { post.text.take(90) },
                    body = post.text,
                    url = post.url,
                    engagementText = metrics,
                    hashtags = post.hashtags.take(4)
                )
            }
        }

        socialWebsites.forEach { web ->
            val key = web.url.trim().lowercase()
            if (key.isNotBlank() && seenUrls.add(key)) {
                val d = web.domain.lowercase().removePrefix("www.")
                val plat = when {
                    d.contains("linkedin") -> "LinkedIn"
                    d.contains("reddit") -> "Reddit"
                    d.contains("youtube") || d.contains("youtu.be") -> "YouTube"
                    d.contains("x.com") || d.contains("twitter") -> "X"
                    d.contains("threads") -> "Threads"
                    d.contains("facebook") -> "Facebook"
                    d.contains("instagram") -> "Instagram"
                    d.contains("tiktok") -> "TikTok"
                    d.contains("ycombinator") -> "Hacker News"
                    d.contains("stackoverflow") -> "Stack Overflow"
                    d.contains("quora") -> "Quora"
                    else -> web.sourceNode
                }
                items += UnifiedSocialCardItem(
                    id = "sw_${web.id}",
                    platform = plat,
                    domain = d,
                    author = web.domain.ifBlank { d },
                    title = web.title,
                    body = web.snippet,
                    url = web.url,
                    engagementText = web.publishedHint?.takeIf { it.isNotBlank() } ?: "Live Community Post"
                )
            }
        }

        qaDiscussions.forEach { qa ->
            val key = qa.url.trim().lowercase()
            if (key.isNotBlank() && seenUrls.add(key)) {
                val dom = qa.domain.ifBlank {
                    runCatching { URI(qa.url).host.orEmpty().removePrefix("www.") }.getOrDefault("stackoverflow.com")
                }
                items += UnifiedSocialCardItem(
                    id = "sqa_${qa.id}",
                    platform = qa.platform.ifBlank { qa.sourceNode.ifBlank { "Community Q&A" } },
                    domain = dom,
                    author = qa.authorOrCommunity.ifBlank { dom },
                    title = qa.questionTitle,
                    body = qa.answerExcerpt,
                    url = qa.url,
                    engagementText = qa.votesOrAnswersLabel.ifBlank { qa.publishedDate },
                    hashtags = emptyList()
                )
            }
        }
        items
    }

    val filteredItems = remember(combinedItems, selectedPlatform) {
        when (selectedPlatform) {
            "LinkedIn" -> combinedItems.filter { it.platform.contains("LinkedIn", ignoreCase = true) || it.domain.contains("linkedin") }
            "Reddit" -> combinedItems.filter { it.platform.contains("Reddit", ignoreCase = true) || it.domain.contains("reddit") }
            "YouTube" -> combinedItems.filter { it.platform.contains("YouTube", ignoreCase = true) || it.domain.contains("youtube") }
            "X / Threads" -> combinedItems.filter {
                it.platform.equals("X", ignoreCase = true) ||
                    it.platform.contains("Threads", ignoreCase = true) ||
                    it.domain.contains("x.com") ||
                    it.domain.contains("twitter") ||
                    it.domain.contains("threads")
            }
            "Facebook / TikTok" -> combinedItems.filter {
                it.platform.contains("Facebook", ignoreCase = true) ||
                    it.platform.contains("Instagram", ignoreCase = true) ||
                    it.platform.contains("TikTok", ignoreCase = true) ||
                    it.domain.contains("facebook") ||
                    it.domain.contains("instagram") ||
                    it.domain.contains("tiktok")
            }
            "Q&A" -> combinedItems.filter {
                it.platform.contains("Hacker", ignoreCase = true) ||
                    it.platform.contains("Stack", ignoreCase = true) ||
                    it.platform.contains("Q&A", ignoreCase = true) ||
                    it.platform.contains("Quora", ignoreCase = true) ||
                    it.domain.contains("ycombinator") ||
                    it.domain.contains("stackoverflow") ||
                    it.domain.contains("stackexchange") ||
                    it.domain.contains("quora")
            }
            else -> combinedItems
        }.ifEmpty { combinedItems }
    }

    if (combinedItems.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No live social discussions found yet for \"$query\". Try searching a topic, product, or public figure.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val socialPagination = remember(filteredItems, currentSocialPage) {
        com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(
            items = filteredItems,
            requestedPage = currentSocialPage,
            pageSize = 10
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("All", "LinkedIn", "Reddit", "YouTube", "X / Threads", "Facebook / TikTok", "Q&A").forEach { plat ->
                FilterChip(
                    selected = selectedPlatform == plat,
                    onClick = {
                        selectedPlatform = plat
                        currentSocialPage = 1
                    },
                    label = {
                        val suffix = if (plat == "All") " (${combinedItems.size})" else ""
                        Text("$plat$suffix", style = MaterialTheme.typography.labelSmall)
                    },
                    modifier = Modifier.testTag("social_filter_${plat.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                )
            }
        }

        if (socialTrends.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                socialTrends.take(5).forEach { trend ->
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${trend.trajectory.label}: ${trend.topic} (${trend.postCount})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = socialListState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("social_results_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(socialPagination.items, key = { idx, item -> "${item.id}_${socialPagination.pageNumber}_$idx" }) { _, item ->
                Card(
                    onClick = { onOpenFullBrowser(item.title, item.url, item.domain) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("social_post_card_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                PivaBrandLogoBadge(
                                    domain = item.domain,
                                    brandName = item.platform,
                                    size = 20.dp
                                )
                                Text(
                                    text = "${item.platform} • ${item.author}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.engagementText.isNotBlank()) {
                                Text(
                                    text = item.engagementText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.body.isNotBlank() && item.body != item.title) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (item.hashtags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item.hashtags.forEach { tag ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (tag.startsWith("#")) tag else "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onOpenFullBrowser(item.title, item.url, item.domain) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Post", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            item(key = "social_pagination_${socialPagination.pageNumber}_${socialPagination.totalPages}") {
                PivaNumberedPaginationBar(
                    pageNumber = socialPagination.pageNumber,
                    totalPages = socialPagination.totalPages,
                    startIndexOneBased = socialPagination.startIndexOneBased,
                    endIndexOneBased = socialPagination.endIndexOneBased,
                    totalItems = socialPagination.totalItems,
                    itemLabel = "social posts",
                    testTagPrefix = "social",
                    onSelectPage = { target ->
                        val clamped = target.coerceIn(1, socialPagination.totalPages)
                        if (clamped != currentSocialPage) {
                            currentSocialPage = clamped
                            socialScrollScope.launch { socialListState.animateScrollToItem(0) }
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenDataResultsList(
    openData: List<OpenDataSearchResult>,
    overview: KnowledgeOverview?,
    pinnedUrlsSet: Set<String>,
    onOpenReader: (String, String, String) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("opendata_results_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (overview != null && overview.keyFacts.isNotEmpty()) {
            item(key = "opendata_key_facts") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "LEXICAL & STRUCTURED DEFINITIONS FOR \"${overview.term.uppercase()}\"",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        overview.keyFacts.forEach { fact ->
                            Text(
                                text = "• $fact",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        itemsIndexed(openData, key = { idx, item -> "${item.id}_$idx" }) { _, item ->
            val isPinned = item.url.lowercase() in pinnedUrlsSet
            Card(
                onClick = { onOpenReader(item.title, item.url, item.sourceNode) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("opendata_card_${item.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = item.categoryBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.sourceNode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = {
                                    val dom = item.url.substringAfter("://").substringBefore("/").removePrefix("www.")
                                    onTogglePinItem(
                                        item.url,
                                        item.title,
                                        dom,
                                        item.summary,
                                        item.categoryBadge,
                                        item.sourceNode
                                    )
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Pin item",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (item.metadataChips.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item.metadataChips.forEach { chip ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onOpenReader(item.title, item.url, item.sourceNode) },
                                    label = { Text(chip, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserProfileAndHistorySheet(
    searchHistory: List<SearchHistoryEntity>,
    pinnedCount: Int,
    indexedDocCount: Int,
    activeContainer: BrowserContainerProfile,
    activeGogglePreset: BraveGogglePreset,
    onSelectHistoryQuery: (String) -> Unit,
    onInsertHistoryQuery: (String) -> Unit,
    onDeleteSearchHistoryItem: (String) -> Unit,
    onClearAllSearchHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    var historyFilter by remember { mutableStateOf("") }
    val filteredHistory = remember(searchHistory, historyFilter) {
        val q = historyFilter.trim().lowercase()
        if (q.isEmpty()) {
            searchHistory
        } else {
            searchHistory.filter {
                it.queryText.lowercase().contains(q) || it.topSourceUrl.lowercase().contains(q)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(620.dp)
                .testTag("user_profile_history_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "User Profile & Local Search History",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Room Database Storage • Privacy-Preserving SearXNG Autocomplete",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_profile_history_dialog_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Profile & History")
                    }
                }

                // User Profile & Engine Telemetry Summary Card
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Container: ${activeContainer.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(activeContainer.accentHex)
                            )
                            Text(
                                text = "Lens: ${activeGogglePreset.shortBadge}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Saved Queries (Room): ${searchHistory.size} • Saved Bookmarks: $pinnedCount • Indexed Pages: $indexedDocCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Filter + Clear All History Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = historyFilter,
                        onValueChange = { historyFilter = it },
                        placeholder = { Text("Filter saved Room history…", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_history_filter_input")
                    )

                    if (searchHistory.isNotEmpty()) {
                        Button(
                            onClick = onClearAllSearchHistory,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("profile_clear_all_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear All", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Room Search History List
                if (filteredHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchHistory.isEmpty()) {
                                "Your local Room search history is empty. Queries you search will appear here and can be selected or cleared at any time."
                            } else {
                                "No saved queries match \"$historyFilter\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(filteredHistory, key = { idx, item -> "${item.normalizedQuery}_$idx" }) { _, item ->
                            Surface(
                                onClick = { onSelectHistoryQuery(item.queryText) },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_history_row_${item.normalizedQuery.replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.queryText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.resultCount} ranked results" +
                                                if (item.topSourceUrl.isNotBlank()) " • Top: ${item.topSourceUrl}" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onInsertHistoryQuery(item.queryText) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NorthWest,
                                                contentDescription = "Insert into search bar",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteSearchHistoryItem(item.normalizedQuery) },
                                            modifier = Modifier
                                                .size(30.dp)
                                                .testTag("profile_delete_history_${item.normalizedQuery.replace(" ", "_")}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Delete query from Room history",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    viewModel: SearchViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val controls by viewModel.controls.collectAsState()
    val indexedDocuments by viewModel.indexedDocuments.collectAsState()
    val indexedDocumentCount by viewModel.indexedDocumentCount.collectAsState()
    val searchNodes by viewModel.searchNodes.collectAsState()
    val pinnedVaultItems by viewModel.pinnedVaultItems.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val cloudSearchDocuments by viewModel.cloudSearchDocuments.collectAsState()
    val cloudCrawlQueue by viewModel.cloudCrawlQueue.collectAsState()

    ZeroTraceSearchScreen(
        uiState = uiState,
        controls = controls,
        indexedDocuments = indexedDocuments,
        indexedDocumentCount = indexedDocumentCount,
        searchNodes = searchNodes,
        pinnedVaultItems = pinnedVaultItems,
        searchHistory = searchHistory,
        cloudSearchDocuments = cloudSearchDocuments,
        cloudCrawlQueue = cloudCrawlQueue,
        onQueryChange = viewModel::onQueryChange,
        onClearAutocomplete = viewModel::clearAutocomplete,
        onExecuteSearch = viewModel::executeSearch,
        onExecuteFeelingCurious = viewModel::executeFeelingCurious,
        onSetPivaCategoryPill = viewModel::setPivaCategoryPill,
        onSeedTopicDataset = viewModel::seedBuiltInTopicDataset,
        onDeleteSearchHistoryItem = viewModel::deleteSearchHistoryItem,
        onClearSearchHistory = viewModel::clearAllSearchHistory,
        onSetPrimaryResultFilter = viewModel::setPrimaryResultFilter,
        onSetSourcePortalChip = viewModel::setSourcePortalChip,
        onAddCustomSourcePortal = viewModel::addCustomSourcePortal,
        onRemoveCustomSourcePortal = viewModel::removeCustomSourcePortal,
        onSelectSection = viewModel::selectSection,
        onSetSortOrder = viewModel::setSortOrder,
        onSetDomainScopeFilter = viewModel::setDomainScopeFilter,
        onToggleVerbatimExactMatch = viewModel::toggleVerbatimExactMatch,
        onSetSourceFilter = viewModel::setSourceNodeFilter,
        onToggleScoreFormula = viewModel::toggleScoreFormulaBreakdown,
        onToggleAutoIndex = viewModel::toggleAutoIndexPublicWeb,
        onToggleDarkTheme = viewModel::toggleDarkTheme,
        onOpenBackendConsole = viewModel::setShowBackendConsole,
        onOpenVaultAndTools = viewModel::setShowVaultAndToolsSheet,
        onOpenUserProfileHistorySheet = viewModel::setShowUserProfileHistorySheet,
        onPurgeSession = viewModel::purgeEphemeralSession,
        onReturnHome = viewModel::returnToPlainHome,
        onOpenReader = { t, u, s -> viewModel.openInPrivacyReader(t, u, s, startInFullBrowser = true) },
        onCloseReader = viewModel::closePrivacyReader,
        onOpenImageLightbox = viewModel::openImageLightbox,
        onCloseImageLightbox = viewModel::closeImageLightbox,
        onOpenVideoPlayer = viewModel::openVideoPlayer,
        onCloseVideoPlayer = viewModel::closeVideoPlayer,
        onOpenScholarCitation = viewModel::openScholarCitationDialog,
        onCloseScholarCitation = viewModel::closeScholarCitationDialog,
        onToggleNode = viewModel::toggleSearchNode,
        onUpdateNodeWeight = viewModel::updateSearchNodeWeight,
        onCrawlUrl = viewModel::crawlAndIndexPublicUrl,
        onAddManualDocument = viewModel::addManualIndexDocument,
        onDeleteDocument = viewModel::removeIndexedDocument,
        onTogglePinItem = viewModel::togglePinItem,
        onUnpinVaultItem = viewModel::unpinVaultItem,
        onWipeVault = viewModel::wipeAllVaultItems,
        onOpenBrowserWorkspace = viewModel::setShowBrowserWorkspaceSheet,
        onSwitchTab = viewModel::switchBrowserTab,
        onCloseTab = viewModel::closeBrowserTab,
        onOpenNewTab = viewModel::openNewBrowserTab,
        onSelectContainer = viewModel::setActiveContainer,
        onSetEtpLevel = viewModel::setEtpProtectionLevel,
        onToggleEtpSetting = viewModel::toggleEtpSetting,
        onToggleAboutConfigFlag = viewModel::toggleAboutConfigFlag,
        onExecuteQuickAction = viewModel::executeAwesomeBarQuickAction,
        onSelectGogglePreset = viewModel::setActiveGogglePreset,
        onUpdateCustomGoggleDsl = viewModel::updateCustomGoggleDsl,
        onOpenGogglesDialog = viewModel::setShowGogglesDialog,
        onSanitizeUrl = viewModel::sanitizeCustomUrlInput,
        onSelectWorkspaceMode = viewModel::setWorkspaceMode,
        onToggleWebGrounding = viewModel::setWebGroundingEnabled,
        onUpdateAttachedUrl = viewModel::setAttachedContextUrl,
        onSelectPromptTemplate = viewModel::selectAiPromptTemplate,
        onSendAiChatMessage = viewModel::sendAiChatMessage,
        onClearAiChat = viewModel::clearAiChatHistory,
        onRunDeepResearch = viewModel::runDeepResearchAgent,
        onOpenSandboxPreview = viewModel::openDualModeSandboxPreview,
        onCloseSandboxPreview = viewModel::closeDualModeSandboxPreview,
        onSummarizeSandboxPageWithAi = viewModel::summarizeActiveSandboxPageWithAi,
        onSetShowCrawlerAdmin = viewModel::setShowCrawlerAdminDrawer,
        onSetShowMicroTools = viewModel::setShowMicroToolsDialog,
        onRefreshLiveWeather = viewModel::refreshLiveWeatherForecast,
        onIngestSitemapOrRss = viewModel::ingestSitemapOrRssFeed,
        onRecalculatePageRank = viewModel::runIterativePageRankRecalculation,
        onDeleteFirestoreDocument = viewModel::deleteFirestoreDocument,
        onTriggerBurnWithAnimation = viewModel::triggerOneTapBurnWithAnimation,
        onLaunchStarterPack = viewModel::launchCrawlerStarterPack,
        onImportIndexJson = viewModel::importLocalIndexJson,
        onRunProgressiveLocalMaps = viewModel::runProgressiveLocalMapsSearch,
        onGeocodeAndRunProgressiveMaps = viewModel::geocodeAndRunProgressiveMaps,
        pivaAiStudioCallbacks = run {
            val ctx = LocalContext.current.applicationContext
            PivaAiStudioCallbacks(
                onSelectTab = viewModel::selectAiStudioTab,
                onCreateNewChatSession = viewModel::createNewAiChatSession,
                onSwitchChatSession = viewModel::switchAiChatSession,
                onAttachChatImageUri = { uri -> viewModel.attachChatImageFromUri(ctx, uri) },
                onClearChatAttachedImage = viewModel::clearChatAttachedImage,
                onUploadDocumentUris = { uris -> viewModel.uploadDocumentsForAiAnalyzer(ctx, uris) },
                onRemoveDocument = viewModel::removeUploadedDocument,
                onClearAllDocuments = viewModel::clearUploadedDocuments,
                onRunDocumentAnalysis = viewModel::runDocumentAnalysis,
                onPickImageEditSourceUri = { uri -> viewModel.pickImageStudioEditSource(ctx, uri) },
                onSetImageEditSourceBitmap = viewModel::setImageStudioEditSourceBitmap,
                onGenerateOrEditImage = viewModel::generateOrEditAiImage,
                onPickVideoReferenceImageUri = { uri -> viewModel.pickVideoStudioReferenceImage(ctx, uri) },
                onClearVideoReferenceImage = viewModel::clearVideoStudioReferenceImage,
                onStartVideoJob = viewModel::startVideoProductionJob,
                onCancelVideoJob = viewModel::cancelVideoProductionJob
            )
        }
    )
}

@Composable
private fun AboutZeroTraceDialog(
    activeNodeCount: Int,
    indexedDocCount: Int,
    onOpenWebCrawler: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("about_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.foundation.Image(
                            painter = painterResource(id = R.drawable.piva_app_logo),
                            contentDescription = "Piva Search logo",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                        )
                        Text(
                            text = "About Piva Search",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close About dialog")
                    }
                }
                Text(
                    text = "Piva Search is an independent multi-source search aggregator and autonomous PivaBot web crawler covering global governments, international organizations, news, social, tech, finance, health, and open knowledge.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "PivaBot Multi-Source Search & Web Spider Fleet",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "• Active Federated Search Nodes: $activeNodeCount (Global Governments, UN, WHO, World Bank, IMF, Twitter/X, LinkedIn, Facebook, BBC, Reuters, CNN, Britannica, OpenStreetMap, OpenAlex, Crossref, GitHub, Reddit, and Wikipedia)\n• Autonomous Web Crawler: PivaBot/3.0 Deep Web Spider\n• Local Room & Cloud Firestore Index: $indexedDocCount indexed public documents",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenWebCrawler,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open Web Crawler")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyPolicyZeroTraceDialog(
    onClearHistoryNow: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("privacy_policy_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Privacy Policy & Zero-Telemetry Architecture",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Privacy Policy dialog")
                    }
                }
                Text(
                    text = "1. Zero External User Tracking: Search queries and multi-bot crawler requests are dispatched over cookie-free, tracker-stripped HTTPS connections with Do-Not-Track headers.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "2. Local-Only Room Database: Your search history, bookmarks, and crawled web index are stored strictly on your device in a local SQLite Room database and are never uploaded to third-party servers.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "3. Full User Control: You can inspect or permanently erase your local search history and cached index at any time.",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearHistoryNow,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear History Now")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Understood")
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeQuickDockTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier.testTag(testTagName)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}




