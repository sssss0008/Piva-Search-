package com.example.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ForkRight
import androidx.compose.material.icons.filled.FormatQuote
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
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.VerifiedUser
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
    onSanitizeUrl: (String) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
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

    if (uiState !is SearchUiState.IdleHome && controls.activeReaderTarget == null) {
        BackHandler {
            onReturnHome()
        }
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
            onClose = onCloseReader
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

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(305.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "Piva Search",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "PivaBot Multi-Source Aggregator & Web Crawler",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))

                NavigationDrawerItem(
                    label = { Text("Search Home") },
                    selected = uiState is SearchUiState.IdleHome,
                    icon = { Icon(Icons.Default.Search, contentDescription = null) },
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onReturnHome()
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .testTag("drawer_item_home")
                )
                NavigationDrawerItem(
                    label = { Text("Settings") },
                    selected = false,
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onOpenBackendConsole(true)
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .testTag("drawer_item_settings")
                )
                NavigationDrawerItem(
                    label = { Text("History (${searchHistory.size})") },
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
                NavigationDrawerItem(
                    label = { Text("About") },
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
                NavigationDrawerItem(
                    label = { Text("Privacy Policy") },
                    selected = false,
                    icon = { Icon(Icons.Default.Shield, contentDescription = null) },
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        showPrivacyPolicyDialog = true
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .testTag("drawer_item_privacy_policy")
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                NavigationDrawerItem(
                    label = { Text("PivaBot Web Crawler (PivaBot/3.0)") },
                    selected = false,
                    icon = { Icon(Icons.Default.Public, contentDescription = null) },
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onOpenBackendConsole(true)
                    },
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .testTag("drawer_item_web_crawler")
                )
                NavigationDrawerItem(
                    label = { Text("Saved Bookmarks (${pinnedVaultItems.size})") },
                    selected = false,
                    icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                    onClick = {
                        coroutineScope.launch { drawerState.close() }
                        onOpenVaultAndTools(true, 0)
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text(if (controls.isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode") },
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
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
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
                    onBrandClick = onReturnHome,
                    onQueryChange = onQueryChange,
                    onClearAutocomplete = onClearAutocomplete,
                    onLaunchVoiceSearch = launchVoiceSearch,
                    onSearchSubmit = { explicitQ ->
                        focusManager.clearFocus()
                        val q = (explicitQ ?: controls.queryInput).trim()
                        if (q.isNotEmpty()) {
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
                    onSwitchTab = onSwitchTab,
                    onOpenNewContainerTab = {
                        onOpenNewTab("", "New ${controls.activeContainer.shortBadge} Tab", controls.activeContainer)
                    },
                    onPurgeSession = onPurgeSession,
                    onToggleTheme = onToggleDarkTheme
                )
            }
        ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (uiState) {
                is SearchUiState.IdleHome -> {
                    PlainPrivacyHomeView(
                        queryInput = controls.queryInput,
                        autocompleteSuggestions = controls.autocompleteSuggestions,
                        searchHistory = searchHistory,
                        sourcePortals = controls.sourcePortals,
                        voiceStatusHint = voiceStatusHint,
                        activeContainer = controls.activeContainer,
                        activeGogglePreset = controls.activeGogglePreset,
                        activePivaCategoryPill = controls.activePivaCategoryPill,
                        cloudSearchDocuments = cloudSearchDocuments,
                        pinnedUrlsSet = pinnedUrlsSet,
                        onSetPivaCategoryPill = onSetPivaCategoryPill,
                        onOpenCrawlAndSeedModal = { onOpenBackendConsole(true) },
                        onSeedTopicDataset = onSeedTopicDataset,
                        onTogglePinItem = onTogglePinItem,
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
                        onOpenPortalWebsite = { title, url ->
                            focusManager.clearFocus()
                            onOpenReader(title, url, title)
                        },
                        onAddCustomSourcePortal = onAddCustomSourcePortal,
                        onRemoveCustomSourcePortal = onRemoveCustomSourcePortal,
                        onDeleteSearchHistoryItem = onDeleteSearchHistoryItem,
                        onClearSearchHistory = onClearSearchHistory,
                        onOpenUserProfileHistory = { onOpenUserProfileHistorySheet(true) },
                        onSelectGogglePreset = onSelectGogglePreset,
                        onOpenGogglesDialog = { onOpenGogglesDialog(true) },
                        onOpenBrowserWorkspace = { tab -> onOpenBrowserWorkspace(true, tab) }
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
                        onOpenReader = onOpenReader,
                        onOpenInNewContainerTab = { url, title ->
                            onOpenNewTab(url, title, controls.activeContainer)
                        },
                        onOpenImageLightbox = onOpenImageLightbox,
                        onOpenVideoPlayer = onOpenVideoPlayer,
                        onOpenScholarCitation = onOpenScholarCitation,
                        onTogglePinItem = onTogglePinItem
                    )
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
    onSwitchTab: (String) -> Unit,
    onOpenNewContainerTab: () -> Unit,
    onPurgeSession: () -> Unit,
    onToggleTheme: () -> Unit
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
            // Clean Top Toolbar: Navigation Drawer Icon + Brand + History + Theme + 3-Dot Menu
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
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("open_navigation_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Open Navigation Drawer",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Piva Search",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clickable(onClick = onBrandClick)
                            .testTag("brand_home_button")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onOpenUserProfileHistory,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("header_profile_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Search History",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("toggle_theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle theme",
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("header_more_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More options & settings",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenEngineSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("History") },
                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenUserProfileHistory()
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
                        }
                    }
                }
            }

            // On Results Screen (!isHome): Render a large, full-width, easily erasable Search Bar + Search Now Button
            if (!isHome) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Type your search query or URL here…",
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
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("clear_results_search_button")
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
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("voice_search_results_button")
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
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("results_search_now_button")
                            ) {
                                Text(
                                    text = "Search Now",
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

                LiveAutocompleteDropdownCard(
                    suggestions = autocompleteSuggestions,
                    onSelectSuggestion = { s -> onSearchSubmit(s) },
                    onFillSuggestion = { s ->
                        onQueryChange(s)
                        onClearAutocomplete()
                    }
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
    cloudSearchDocuments: List<com.example.data.remote.CloudSearchDocument> = emptyList(),
    pinnedUrlsSet: Set<String> = emptySet(),
    onSetPivaCategoryPill: (com.example.data.remote.PivaCategoryPill) -> Unit = {},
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
    onOpenBrowserWorkspace: (Int) -> Unit
) {
    val activeTopic = queryInput
        .replace(Regex("![a-zA-Z]+\\s*"), "")
        .replace(Regex("site:[^\\s]+\\s*"), "")
        .trim()
        .ifBlank { "Nepal" }

    var activeSortMode by remember { mutableStateOf(com.example.data.remote.PivaSortMode.RANKED) }
    var activePlatformFilter by remember { mutableStateOf(com.example.data.remote.PivaPlatformFilter.ALL) }
    var activeTimeRangeFilter by remember { mutableStateOf(com.example.data.remote.PivaTimeRangeFilter.ANY_TIME) }
    var activeSearchLens by remember { mutableStateOf(com.example.data.remote.PivaSearchLens.BALANCED) }
    var rankingWeights by remember { mutableStateOf(com.example.data.remote.PivaRankingWeights()) }

    val homeRankedResults = remember(
        cloudSearchDocuments,
        activeTopic,
        activePivaCategoryPill,
        activeSortMode,
        activePlatformFilter,
        activeTimeRangeFilter,
        activeSearchLens,
        rankingWeights
    ) {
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

    val homeSynthesizedSummary = remember(activeTopic, homeRankedResults) {
        com.example.data.remote.PivaSearchBotEngine.synthesizeTopSummaryCard(
            query = activeTopic,
            rankedResults = homeRankedResults
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Large Prominent Search Bar Card + Real-Time Autocomplete + "Search Now" Button Directly Below
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Piva Search — Open Web & PivaBot Multi-Source Index",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Large, full-width editable search bar with instant Clear (X) and Voice Search
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                text = "Search 'Nepal' or any topic across Encyclopedia, Web, Social Media & Maps…",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        trailingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                if (queryInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            onQueryChange("")
                                            onClearAutocomplete()
                                        },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("clear_home_search_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Erase search text",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onLaunchVoiceSearch,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .testTag("voice_search_home_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Voice search",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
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
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(18.dp),
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_input")
                    )

                    // Real-Time Autocomplete Dropdown directly below the large search bar
                    LiveAutocompleteDropdownCard(
                        suggestions = autocompleteSuggestions,
                        onSelectSuggestion = { suggestion ->
                            onSearchSubmit(suggestion, null)
                        },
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

                    // Category / Source Filter Pills (All, Web & Reference, Social Media, Maps & Places) + "+ Crawl URL / Seed Data"
                    PivaCategoryFilterPillsBar(
                        activePill = activePivaCategoryPill,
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
                        onOpenCrawlAndSeedModal = onOpenCrawlAndSeedModal,
                        onQuickSeedTopic = { topic ->
                            onSeedTopicDataset(topic)
                            onSearchSubmit(topic, null)
                        },
                        onApplyOperatorShortcut = { op ->
                            val current = queryInput.trim().ifBlank { "Nepal" }
                            onQueryChange("$op $current".trim())
                        },
                        onQuickSeedNepal = {
                            onSeedTopicDataset("Nepal")
                            onSearchSubmit("Nepal", null)
                        }
                    )

                    // Large "Search Now" Button placed directly below the search bar
                    Button(
                        onClick = {
                            val targetQ = queryInput.trim().ifBlank { "Nepal" }
                            onSearchSubmit(targetQ, null)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("home_search_submit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Search Now",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FilledTonalButton(
                        onClick = onFeelingCurious,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("feeling_curious_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Explore Random Topic")
                    }
                }
            }
        }

        // 1B. Top Synthesized Overview Summary Card + Live Preview Multi-Source Result Cards
        item(key = "home_piva_synthesized_summary_card") {
            PivaSynthesizedSummaryTopCard(
                summary = homeSynthesizedSummary,
                totalRankedCount = homeRankedResults.size,
                onOpenSourceInReader = { title, url, _ ->
                    onOpenPortalWebsite(title, url)
                },
                onSelectFollowUpQuery = { followUp ->
                    onSearchSubmit(followUp, null)
                }
            )
        }

        itemsIndexed(
            homeRankedResults.take(6),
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

                val dialRows = sourcePortals.chunked(4)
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
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = portal.name.firstOrNull()?.uppercase() ?: "W",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(5.dp))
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
                            if (rowTiles.size < 4) {
                                repeat(4 - rowTiles.size) {
                                    Spacer(modifier = Modifier.weight(1f))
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
    onOpenInNewContainerTab: (String, String) -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onOpenScholarCitation: (ScholarPaperSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    var activeSortMode by remember { mutableStateOf(com.example.data.remote.PivaSortMode.RANKED) }
    var activePlatformFilter by remember { mutableStateOf(com.example.data.remote.PivaPlatformFilter.ALL) }
    var activeTimeRangeFilter by remember { mutableStateOf(com.example.data.remote.PivaTimeRangeFilter.ANY_TIME) }
    var activeSearchLens by remember { mutableStateOf(com.example.data.remote.PivaSearchLens.BALANCED) }
    var rankingWeights by remember { mutableStateOf(com.example.data.remote.PivaRankingWeights()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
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

        // Category/Source Filter Pills (`All`, `Web & Reference`, `Social Media`, `Maps & Places`) + "+ Crawl URL / Seed Data"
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
            },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )

        // 8 Clean Browser & Search Section Tabs (Websites, Images, Videos, Maps, Scholar, Code, News, Open Data)
        val sectionCounts = mapOf(
            SearchSection.WEBSITES to response.websites.size,
            SearchSection.IMAGES to response.images.size,
            SearchSection.VIDEOS to response.videos.size,
            SearchSection.MAPS to 4,
            SearchSection.SCHOLAR to response.scholarPapers.size,
            SearchSection.CODE to response.codeRepos.size,
            SearchSection.NEWS to response.newsItems.size,
            SearchSection.OTHER to response.openData.size
        )

        ScrollableTabRow(
            selectedTabIndex = controls.activeSection.ordinal,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)) }
        ) {
            SearchSection.entries.forEach { section ->
                val count = sectionCounts[section] ?: 0
                val selected = controls.activeSection == section
                Tab(
                    selected = selected,
                    onClick = { onSelectSection(section) },
                    modifier = Modifier.testTag("tab_${section.name.lowercase()}"),
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when (section) {
                                    SearchSection.WEBSITES -> Icons.Default.Language
                                    SearchSection.IMAGES -> Icons.Default.Image
                                    SearchSection.VIDEOS -> Icons.Default.OndemandVideo
                                    SearchSection.MAPS -> Icons.Default.Public
                                    SearchSection.SCHOLAR -> Icons.Default.School
                                    SearchSection.CODE -> Icons.Default.Code
                                    SearchSection.NEWS -> Icons.Default.Newspaper
                                    SearchSection.OTHER -> Icons.Default.LibraryBooks
                                },
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (section == SearchSection.MAPS) section.label else "${section.label} ($count)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                )
            }
        }

        // Main Section Content
        when (controls.activeSection) {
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
                    onSetSortOrder = onSetSortOrder,
                    onSetDomainScopeFilter = onSetDomainScopeFilter,
                    onToggleVerbatimExactMatch = onToggleVerbatimExactMatch,
                    onSetSourceFilter = onSetSourceFilter,
                    onOpenReader = onOpenReader,
                    onOpenInNewContainerTab = onOpenInNewContainerTab,
                    onAddCustomSourcePortal = onAddCustomSourcePortal,
                    onQuickJumpSection = onSelectSection,
                    onRelatedQueryClick = { q -> onExecuteSearch(q, null) },
                    onOpenImageLightbox = onOpenImageLightbox,
                    onOpenVideoPlayer = onOpenVideoPlayer,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.IMAGES -> {
                ImagesResultsGrid(
                    images = response.images,
                    query = response.query,
                    onImageClick = onOpenImageLightbox,
                    onOpenReader = onOpenReader
                )
            }

            SearchSection.VIDEOS -> {
                VideosResultsList(
                    videos = response.videos,
                    query = response.query,
                    onVideoClick = onOpenVideoPlayer,
                    onOpenReader = onOpenReader
                )
            }

            SearchSection.MAPS -> {
                MapsResultsView(
                    query = response.correctedOrNormalizedQuery.ifBlank { response.query },
                    onOpenReader = onOpenReader
                )
            }

            SearchSection.SCHOLAR -> {
                ScholarPapersResultsList(
                    papers = response.scholarPapers,
                    query = response.query,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = onOpenReader,
                    onOpenCitationModal = onOpenScholarCitation,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.CODE -> {
                CodeRepositoriesResultsList(
                    repos = response.codeRepos,
                    query = response.query,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = onOpenReader,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.NEWS -> {
                NewsFeedResultsList(
                    newsItems = response.newsItems,
                    query = response.query,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = onOpenReader,
                    onTogglePinItem = onTogglePinItem
                )
            }

            SearchSection.OTHER -> {
                OpenDataResultsList(
                    openData = response.openData,
                    overview = response.knowledgeOverview,
                    pinnedUrlsSet = pinnedUrlsSet,
                    onOpenReader = onOpenReader,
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
    onSetSortOrder: (ResultSortOrder) -> Unit,
    onSetDomainScopeFilter: (DomainScopeFilter) -> Unit,
    onToggleVerbatimExactMatch: () -> Unit,
    onSetSourceFilter: (String?) -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenInNewContainerTab: (String, String) -> Unit,
    onAddCustomSourcePortal: (String, String) -> Unit,
    onQuickJumpSection: (SearchSection) -> Unit,
    onRelatedQueryClick: (String) -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    val context = LocalContext.current

    // Multi-Signal Ranked Firestore SearchDocuments (`rankSearchResults`)
    val rankedPivaDocuments = remember(
        cloudSearchDocuments,
        response.correctedOrNormalizedQuery,
        controls.activePivaCategoryPill,
        activeSortMode,
        activePlatformFilter,
        activeTimeRangeFilter,
        activeSearchLens,
        rankingWeights
    ) {
        com.example.data.remote.PivaSearchBotEngine.rankSearchResults(
            documents = cloudSearchDocuments,
            rawQuery = response.correctedOrNormalizedQuery.ifBlank { response.query },
            categoryPill = controls.activePivaCategoryPill,
            sortMode = activeSortMode,
            platformFilter = activePlatformFilter,
            timeRangeFilter = activeTimeRangeFilter,
            searchLens = activeSearchLens,
            rankingWeights = rankingWeights
        )
    }

    val synthesizedTopSummary = remember(
        response.correctedOrNormalizedQuery,
        rankedPivaDocuments
    ) {
        com.example.data.remote.PivaSearchBotEngine.synthesizeTopSummaryCard(
            query = response.correctedOrNormalizedQuery.ifBlank { response.query },
            rankedResults = rankedPivaDocuments
        )
    }

    val displayedWebsites = remember(
        response.websites,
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
        if (list.isEmpty()) {
            list = response.websites
        }
        when (controls.sortOrder) {
            ResultSortOrder.BM25_RELEVANCE -> list.sortedByDescending { it.score.totalScore }
            ResultSortOrder.TRUST_VERIFICATION -> list.sortedByDescending {
                (it.score.trustScorePercent * 100.0) + (it.score.accuracyConfidencePercent * 10.0) + it.score.multiEngineConsensusCount
            }
            ResultSortOrder.BACKLINKS_CITATIONS -> list.sortedByDescending { it.score.backlinkCount + (it.score.citationCount * 5) }
            ResultSortOrder.SEO_MONETIZATION -> list.sortedByDescending { it.score.seoEfficiencyPercent * 100.0 + it.score.pageRankScore }
            ResultSortOrder.DOMAIN_AUTHORITY -> list.sortedByDescending { it.score.titleMatchBoost + it.score.metaDescriptionScore }
            ResultSortOrder.TITLE_AZ -> list.sortedBy { it.title.lowercase() }
        }
    }

    val topicQuickSummary = remember(response.query, response.correctedOrNormalizedQuery, displayedWebsites) {
        Bm25RankingEngine.buildTopicQuickSummary(
            rawQuery = response.query,
            coreSubject = response.correctedOrNormalizedQuery,
            topWebsites = displayedWebsites.ifEmpty { response.websites }
        )
    }

    val tgiAnswer = remember(response.correctedOrNormalizedQuery, displayedWebsites) {
        BraveAndFirefoxCoreEcosystemEngine.synthesizeExtractiveAnswer(
            query = response.correctedOrNormalizedQuery,
            websites = displayedWebsites
        )
    }

    var showAdvancedSearchModal by remember { mutableStateOf(false) }
    if (showAdvancedSearchModal) {
        GoogleAdvancedSearchDialog(
            initialQuery = response.query,
            onDismiss = { showAdvancedSearchModal = false },
            onApplyAdvancedQuery = { builtQuery -> onRelatedQueryClick(builtQuery) }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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

        // 2. Instant Zero-Network Tool Result Card (when triggered)
        response.instantToolResult?.let { tool ->
            item(key = "instant_tool_card") {
                InstantToolAnswerCard(tool = tool)
            }
        }

        // 2A. Top Synthesized Summary Card (with source citations and Read more / Expand toggle)
        item(key = "piva_synthesized_top_summary_card") {
            PivaSynthesizedSummaryTopCard(
                summary = synthesizedTopSummary,
                totalRankedCount = rankedPivaDocuments.size,
                onOpenSourceInReader = { title, url, domain ->
                    onOpenReader(title, url, domain)
                },
                onSelectFollowUpQuery = { followUp ->
                    onRelatedQueryClick(followUp)
                }
            )
        }

        // 2B. Live Preview Multi-Source Result Cards (Ranked via rankSearchResults from Cloud Firestore search_documents)
        itemsIndexed(
            rankedPivaDocuments,
            key = { idx, item -> "piva_firestore_doc_${idx}_${item.document.canonicalUrl}" }
        ) { idx, rankedItem ->
            val isPinned = rankedItem.document.canonicalUrl.lowercase() in pinnedUrlsSet ||
                rankedItem.document.url.lowercase() in pinnedUrlsSet
            PivaLivePreviewResultCard(
                rankedDoc = rankedItem,
                rankPosition = idx,
                isBookmarked = isPinned,
                highlightQuery = response.correctedOrNormalizedQuery.ifBlank { response.query },
                onFilterByDomain = onFilterByDomain,
                onOpenInReader = { title, url, sourceNode ->
                    onOpenReader(title, url, sourceNode)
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

        // 2C. Top Quick Answer & Multi-Perspective Topic Summary Card (Directly Above Ranked Results)
        item(key = "top_topic_quick_summary_card") {
            TopTopicQuickSummaryCard(
                summary = topicQuickSummary,
                onOpenSource = { title, url, domain ->
                    onOpenReader(title, url, domain)
                }
            )
        }

        // 3. Top #1 and #2 Ranked Authority Websites right at the top of the screen
        val topTwoSites = displayedWebsites.take(2)
        itemsIndexed(topTwoSites, key = { _, it -> "top_${it.id}" }) { _, site ->
            val isPinned = site.url.lowercase() in pinnedUrlsSet
            WebsiteResultCard(
                site = site,
                isPinned = isPinned,
                onOpenInPrivacyReader = {
                    onOpenReader(site.title, site.url, site.domain)
                },
                onOpenHyperlinkInReader = { linkTitle, linkUrl, linkDomain ->
                    onOpenReader(linkTitle, linkUrl, linkDomain)
                },
                onOpenWaybackCached = {
                    onOpenReader("Wayback Archive: ${site.title}", site.waybackArchiveUrl, "archive.org")
                },
                onSiteLinkClick = { sl ->
                    if (sl.followUpQuery != null) {
                        onRelatedQueryClick(sl.followUpQuery)
                    } else {
                        onOpenReader(sl.title, sl.targetUrl, site.domain)
                    }
                },
                onAddToPortals = {
                    val cleanName = site.title.substringBefore(" — ").substringBefore(" | ").substringBefore(":").trim()
                    onAddCustomSourcePortal(cleanName, site.url)
                },
                onTogglePin = {
                    onTogglePinItem(site.url, site.title, site.domain, site.snippet, "WEBSITE", site.sourceNode)
                },
                onOpenExternal = {
                    onOpenReader(site.title, site.url, site.domain)
                }
            )
        }

        // 5. People Also Ask Accordion
        if (response.peopleAlsoAsk.isNotEmpty()) {
            item(key = "people_also_ask_accordion") {
                PeopleAlsoAskAccordionCard(
                    items = response.peopleAlsoAsk,
                    onOpenSourceInReader = onOpenReader,
                    onSearchQuestion = onRelatedQueryClick
                )
            }
        }

        // 6. Remaining Multi-Source Ranked Websites & Cited Original Posts
        val remainingSites = displayedWebsites.drop(2)
        items(remainingSites, key = { it.id }) { site ->
            val isPinned = site.url.lowercase() in pinnedUrlsSet
            WebsiteResultCard(
                site = site,
                isPinned = isPinned,
                onOpenInPrivacyReader = {
                    onOpenReader(site.title, site.url, site.domain)
                },
                onOpenHyperlinkInReader = { linkTitle, linkUrl, linkDomain ->
                    onOpenReader(linkTitle, linkUrl, linkDomain)
                },
                onOpenWaybackCached = {
                    onOpenReader("Wayback Archive: ${site.title}", site.waybackArchiveUrl, "archive.org")
                },
                onSiteLinkClick = { sl ->
                    if (sl.followUpQuery != null) {
                        onRelatedQueryClick(sl.followUpQuery)
                    } else {
                        onOpenReader(sl.title, sl.targetUrl, site.domain)
                    }
                },
                onAddToPortals = {
                    val cleanName = site.title.substringBefore(" — ").substringBefore(" | ").substringBefore(":").trim()
                    onAddCustomSourcePortal(cleanName, site.url)
                },
                onTogglePin = {
                    onTogglePinItem(site.url, site.title, site.domain, site.snippet, "WEBSITE", site.sourceNode)
                },
                onOpenExternal = {
                    onOpenReader(site.title, site.url, site.domain)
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
                                    AsyncImage(
                                        model = buildZeroTraceImageRequest(context, img.thumbnailUrl.ifBlank { img.imageUrl }),
                                        contentDescription = img.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(84.dp)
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
                            response.videos.take(10).forEach { vid ->
                                Column(
                                    modifier = Modifier
                                        .width(178.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { onOpenVideoPlayer(vid) }
                                        .padding(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayCircleFilled,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = vid.durationOrFormat,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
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

        // 8. Related Searches Footer
        val relatedSearches = response.knowledgeOverview?.relatedQueries?.ifEmpty { null } ?: listOf(
            "${response.correctedOrNormalizedQuery} explained",
            "${response.correctedOrNormalizedQuery} architecture",
            "!scholar ${response.correctedOrNormalizedQuery}",
            "!gh ${response.correctedOrNormalizedQuery}",
            "${response.correctedOrNormalizedQuery} examples",
            "${response.correctedOrNormalizedQuery} security"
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
                        text = "Related Searches",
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
    onOpenInPrivacyReader: () -> Unit,
    onOpenHyperlinkInReader: (String, String, String) -> Unit,
    onOpenWaybackCached: () -> Unit,
    onSiteLinkClick: (SiteLinkItem) -> Unit,
    onAddToPortals: () -> Unit = {},
    onTogglePin: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var addedToPortals by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpenInPrivacyReader,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                RoundedCornerShape(14.dp)
            )
            .testTag("website_result_card_${site.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Row 1: Favicon circle + Clean Domain + Canonical Original URL + Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = site.domain.firstOrNull()?.uppercase() ?: "W",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = site.domain,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = site.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenWaybackCached,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Wayback snapshot",
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Pin result",
                            modifier = Modifier.size(16.dp),
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Row 2: Bold Website Title + Multi-Sentence Extract + Optional Right-Side Thumbnail
            val context = LocalContext.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = site.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = site.snippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!site.thumbnailUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(10.dp))
                    AsyncImage(
                        model = buildZeroTraceImageRequest(context, site.thumbnailUrl),
                        contentDescription = site.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }

            // Row 3: Direct "View Live Website" + "Open Domain" + "+ Add to Portals" + Outbound Links
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenInPrivacyReader,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("read_full_post_button_${site.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "View Live Website",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    onClick = onOpenExternal,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("open_original_link_button_${site.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Open ${site.domain}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    onClick = {
                        onAddToPortals()
                        addedToPortals = true
                    },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("add_to_portals_button_${site.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (addedToPortals) "Added to Portals" else "Add to Portals",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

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
        items(papers, key = { it.id }) { paper ->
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
    onOpenReader: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    if (images.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No open-licensed images found for \"$query\". Try a broader subject keyword.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 165.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("images_results_grid"),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(images, key = { it.id }) { img ->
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
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = img.domain,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        AsyncImage(
                            model = buildZeroTraceImageRequest(context, img.thumbnailUrl.ifBlank { img.imageUrl }),
                            contentDescription = img.title,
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${img.sourceNode} • ${img.authorOrLicense}",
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
                                Text("Preview Image", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    onOpenReader(img.title, img.sourcePageUrl, img.sourceNode)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Live Website", style = MaterialTheme.typography.labelSmall)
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
    onOpenReader: (String, String, String) -> Unit
) {
    val context = LocalContext.current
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("videos_results_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(videos, key = { it.id }) { video ->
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
                            AsyncImage(
                                model = buildZeroTraceImageRequest(context, video.thumbnailUrl),
                                contentDescription = video.title,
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
                            Text("Preview Video In-App", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                onOpenReader(video.title, video.videoPageUrl, video.creator)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("View Live Website", style = MaterialTheme.typography.labelSmall)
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
private fun MapsResultsView(
    query: String,
    onOpenReader: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val cleanQuery = query.trim().ifBlank { "World" }
    val encodedQuery = Uri.encode(cleanQuery)
    val osmSearchUrl = "https://www.openstreetmap.org/search?query=$encodedQuery"
    val googleMapsUrl = "https://www.google.com/maps/search/?api=1&query=$encodedQuery"
    val wikimapiaUrl = "https://wikimapia.org/#lang=en&q=$encodedQuery"
    val wikiAtlasUrl = "https://en.wikipedia.org/wiki/${cleanQuery.replace(" ", "_")}"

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
                        "ZeroTraceSearch/3.0 (https://en.wikipedia.org; Android OpenStreetMap Client)"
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
                            else -> 8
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("maps_results_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "interactive_osm_map_card") {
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
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = "Live Map",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "OpenStreetMap Live Atlas • $cleanQuery",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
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
                        Spacer(modifier = Modifier.width(8.dp))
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
                            Text("View Live Website →", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Native Interactive 3x2 OpenStreetMap Live Tile Grid (Zero WebView / Zero rendernode errors)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(290.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFD8E8F2))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                RoundedCornerShape(14.dp)
                            )
                    ) {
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
                                        val tileUrl = "https://tile.openstreetmap.org/$zoomLevel/$tileX/$tileY.png"
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxSize()
                                                .border(0.5.dp, Color(0x22004466))
                                        ) {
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
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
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
                                    text = cleanQuery,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Interactive Zoom & Pan Control Strip at Bottom of Map Canvas
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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

        items(mapPortals, key = { it.second }) { (title, url, subtitle) ->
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
        items(repos, key = { it.id }) { repo ->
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
private fun NewsFeedResultsList(
    newsItems: List<NewsSearchResult>,
    query: String,
    pinnedUrlsSet: Set<String>,
    onOpenReader: (String, String, String) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("news_results_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(newsItems, key = { it.id }) { item ->
            val isPinned = item.url.lowercase() in pinnedUrlsSet
            Card(
                onClick = { onOpenReader(item.title, item.url, item.sourceNode) },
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
                        Text(
                            text = "${item.publishedDate} • ${item.authorOrOutlet}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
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
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Pin news article",
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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

        items(openData, key = { it.id }) { item ->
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
                        items(filteredHistory, key = { it.normalizedQuery }) { item ->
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

    ZeroTraceSearchScreen(
        uiState = uiState,
        controls = controls,
        indexedDocuments = indexedDocuments,
        indexedDocumentCount = indexedDocumentCount,
        searchNodes = searchNodes,
        pinnedVaultItems = pinnedVaultItems,
        searchHistory = searchHistory,
        cloudSearchDocuments = cloudSearchDocuments,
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
        onOpenReader = viewModel::openInPrivacyReader,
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
        onSanitizeUrl = viewModel::sanitizeCustomUrlInput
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
                    Text(
                        text = "About Piva Search",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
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



