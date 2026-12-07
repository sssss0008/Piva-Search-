package com.example.ui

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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.BraveAndFirefoxCoreEcosystemEngine
import com.example.data.BraveFirefoxGoogleExtendedReposEngine
import com.example.data.BraveGogglePreset
import com.example.data.BraveGogglesAndShieldsEngine
import com.example.data.BrowserContainerProfile
import com.example.data.BrowserTabSession
import com.example.data.CodeRepoSearchResult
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
import com.example.data.ResultSortOrder
import com.example.data.ScholarPaperSearchResult
import com.example.data.SearchSection
import com.example.data.SiteLinkItem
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
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onExecuteSearch: (String?, SearchSection?) -> Unit,
    onExecuteFeelingCurious: () -> Unit,
    onDeleteSearchHistoryItem: (String) -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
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
                onSwitchTab = onSwitchTab,
                onOpenNewContainerTab = {
                    onOpenNewTab("", "New ${controls.activeContainer.shortBadge} Tab", controls.activeContainer)
                },
                onPurgeSession = onPurgeSession,
                onToggleTheme = onToggleDarkTheme
            )
        },
        bottomBar = {
            ZeroTraceBottomCommandDock(
                isHome = uiState is SearchUiState.IdleHome,
                openTabCount = controls.openTabs.size,
                activeGoggle = controls.activeGogglePreset,
                onHomeOmnibarClick = onReturnHome,
                onOpenTabsDrawer = { onOpenBrowserWorkspace(true, 0) },
                onOpenGogglesStudio = { onOpenGogglesDialog(true) },
                onOpenShieldsHub = { onOpenBrowserWorkspace(true, 1) },
                onOpenVaultAndConfig = { onOpenVaultAndTools(true, 0) }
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
                        voiceStatusHint = voiceStatusHint,
                        activeContainer = controls.activeContainer,
                        activeGogglePreset = controls.activeGogglePreset,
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
                            text = "Fetching original articles and verified citations from Wikipedia, Britannica, DuckDuckGo, StackOverflow, GitHub, Crossref, OpenAlex, Wikimedia Commons & Internet Archive for \"${uiState.query}\".",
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
                        onQueryChange = onQueryChange,
                        onClearAutocomplete = onClearAutocomplete,
                        onLaunchVoiceSearch = launchVoiceSearch,
                        onExecuteSearch = { q, sec ->
                            focusManager.clearFocus()
                            onExecuteSearch(q, sec)
                        },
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
    onBrandClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onOpenBrowserWorkspace: (Int) -> Unit,
    onOpenUserProfileHistory: () -> Unit = {},
    onSwitchTab: (String) -> Unit,
    onOpenNewContainerTab: () -> Unit,
    onPurgeSession: () -> Unit,
    onToggleTheme: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Top Toolbar: Brand + Active Tabs Strip + Profile & History + Privacy Shield + Theme Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable(onClick = onBrandClick)
                        .testTag("brand_home_button")
                ) {
                    Surface(
                        onClick = { onOpenBrowserWorkspace(1) },
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("header_etp_shield_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_vector_shield_quantum),
                                contentDescription = "Privacy Protection",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "ZeroTrace Search",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onOpenUserProfileHistory,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("header_profile_history_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Profile & History",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Profile & History",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = { onOpenBrowserWorkspace(0) },
                        color = Color(activeContainer.accentHex).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .border(
                                1.5.dp,
                                Color(activeContainer.accentHex),
                                RoundedCornerShape(10.dp)
                            )
                            .testTag("header_container_badge_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = "${openTabs.size} Tabs",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(activeContainer.accentHex),
                                fontWeight = FontWeight.Bold
                            )
                        }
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
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Compact Horizontal Tab Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                openTabs.forEach { tab ->
                    val isTabActive = tab.tabId == activeTabId
                    Surface(
                        onClick = { onSwitchTab(tab.tabId) },
                        color = if (isTabActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(
                            1.dp,
                            if (isTabActive) Color(tab.container.accentHex) else Color.Transparent,
                            RoundedCornerShape(8.dp)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(tab.container.accentHex))
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = tab.title.take(18),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isTabActive) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = onOpenNewContainerTab,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("header_new_tab_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Tab",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "New Tab",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    onClick = onPurgeSession,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("purge_session_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Reset session",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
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
                        text = "REAL-TIME SEARXNG AUTOCOMPLETE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "DDG • Wiki • Wikidata • Room",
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
    voiceStatusHint: String?,
    activeContainer: BrowserContainerProfile,
    activeGogglePreset: BraveGogglePreset,
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onFeelingCurious: () -> Unit,
    onSearchSubmit: (String, SearchSection?) -> Unit,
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
        .ifBlank { "what is access" }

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
                        text = "Search the Open Web & Multi-Source Index",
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
                                text = "Type anything to search across Wikipedia, Britannica, StackOverflow, GitHub, Scholar…",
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
                                val target = queryInput.trim().ifBlank { "what is access" }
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

                    // Large "Search Now" Button placed directly below the search bar
                    Button(
                        onClick = {
                            val targetQ = queryInput.trim().ifBlank { "what is access" }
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

        // 3. Multi-Source Top Authority Portals Grid
        item {
            val speedDialPortals = listOf(
                Triple("Wikipedia", "site:wikipedia.org $activeTopic", Icons.Default.Public to SearchSection.WEBSITES),
                Triple("Britannica", "site:britannica.com $activeTopic", Icons.Default.LibraryBooks to SearchSection.WEBSITES),
                Triple("StackOverflow", "site:stackoverflow.com $activeTopic", Icons.Default.Code to SearchSection.WEBSITES),
                Triple("Scholar DOIs", "!scholar $activeTopic", Icons.Default.School to SearchSection.SCHOLAR),
                Triple("GitHub Code", "!gh $activeTopic", Icons.Default.Code to SearchSection.CODE),
                Triple("Wikimedia", "site:commons.wikimedia.org $activeTopic", Icons.Default.Image to SearchSection.IMAGES),
                Triple("Archive.org", "site:archive.org $activeTopic", Icons.Default.History to SearchSection.WEBSITES),
                Triple("MDN Docs", "site:developer.mozilla.org $activeTopic", Icons.Default.Language to SearchSection.WEBSITES)
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Multi-Source Search Portals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Profile: ${activeContainer.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(activeContainer.accentHex),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenBrowserWorkspace(0) }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                val dialRows = speedDialPortals.chunked(4)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    dialRows.forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTiles.forEach { (title, queryCmd, iconAndSec) ->
                                val (vecIcon, targetSec) = iconAndSec
                                Surface(
                                    onClick = { onSearchSubmit(queryCmd, targetSec) },
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = vecIcon,
                                                contentDescription = title,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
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
        }

        // 4. Search Ranking Lenses
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_vector_goggles_lens),
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Search Ranking Lenses",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Customize Ranking →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onOpenGogglesDialog)
                            .testTag("open_goggles_dsl_link")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BraveGogglePreset.entries.forEach { preset ->
                        val selected = activeGogglePreset == preset
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectGogglePreset(preset) },
                            label = {
                                Text(
                                    text = preset.shortBadge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }
            }
        }

        // 5. One-Tap Popular Search Topics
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
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onExecuteSearch: (String?, SearchSection?) -> Unit,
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
    val evalMetrics = remember(response.query, response.websites, response.executionTimeMs) {
        BraveAndFirefoxCoreEcosystemEngine.evaluateSearchQualityMetrics(
            response = response
        )
    }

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

        // 7 Clean Browser & Search Section Tabs
        val sectionCounts = mapOf(
            SearchSection.WEBSITES to response.websites.size,
            SearchSection.IMAGES to response.images.size,
            SearchSection.VIDEOS to response.videos.size,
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
                                text = "${section.label} ($count)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                )
            }
        }

        // Single Compact Brave Goggles + Search Evals (NDCG@10) + BM25 Status Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onOpenGogglesDialog,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_vector_goggles_lens),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Goggles: ${controls.activeGogglePreset.shortBadge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            BraveGogglePreset.entries.forEach { preset ->
                val isSelected = controls.activeGogglePreset == preset
                Surface(
                    onClick = { onSelectGogglePreset(preset) },
                    color = if (isSelected) {
                        Color(preset.accentHex).copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = if (isSelected) Color(preset.accentHex) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(8.dp)
                    )
                ) {
                    Text(
                        text = preset.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) Color(preset.accentHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Surface(
                onClick = onOpenBackendConsole,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "${response.totalResultsCount} results (${response.executionTimeMs} ms) • NDCG@10 ${evalMetrics.ndcgAt10}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Surface(
                onClick = onToggleScoreFormula,
                color = if (controls.showScoreFormulaBreakdown) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("toggle_bm25_math_button")
            ) {
                Text(
                    text = if (controls.showScoreFormulaBreakdown) "Hide BM25 Math" else "BM25 Math",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                    onSetSortOrder = onSetSortOrder,
                    onSetDomainScopeFilter = onSetDomainScopeFilter,
                    onToggleVerbatimExactMatch = onToggleVerbatimExactMatch,
                    onSetSourceFilter = onSetSourceFilter,
                    onOpenReader = onOpenReader,
                    onOpenInNewContainerTab = onOpenInNewContainerTab,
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
private fun WebsitesResultsList(
    response: FederatedSearchResponse,
    controls: EphemeralSearchControlsState,
    pinnedUrlsSet: Set<String>,
    onSetSortOrder: (ResultSortOrder) -> Unit,
    onSetDomainScopeFilter: (DomainScopeFilter) -> Unit,
    onToggleVerbatimExactMatch: () -> Unit,
    onSetSourceFilter: (String?) -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenInNewContainerTab: (String, String) -> Unit,
    onQuickJumpSection: (SearchSection) -> Unit,
    onRelatedQueryClick: (String) -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    val context = LocalContext.current

    val displayedWebsites = remember(
        response.websites,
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
        if (controls.selectedSourceNodeFilter != null) {
            list = list.filter { it.sourceNode == controls.selectedSourceNodeFilter }
        }
        list = when (controls.domainScopeFilter) {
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
                    it.sourceNode.contains("Algolia")
            }
        }
        if (controls.verbatimExactMatch) {
            val core = response.correctedOrNormalizedQuery.lowercase()
            list = list.filter {
                it.title.lowercase().contains(core) || it.snippet.lowercase().contains(core)
            }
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
        // 0. Single Compact Filter & Sort Strip
        item(key = "websites_sort_filter_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = { showAdvancedSearchModal = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text("Filters", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("open_advanced_search_modal_button")
                )
                DomainScopeFilter.entries.forEach { scope ->
                    FilterChip(
                        selected = controls.domainScopeFilter == scope,
                        onClick = { onSetDomainScopeFilter(scope) },
                        label = { Text(scope.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                ResultSortOrder.entries.take(3).forEach { order ->
                    FilterChip(
                        selected = controls.sortOrder == order,
                        onClick = { onSetSortOrder(order) },
                        label = { Text(order.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                FilterChip(
                    selected = controls.verbatimExactMatch,
                    onClick = onToggleVerbatimExactMatch,
                    label = { Text("Exact Match", style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // 0b. Google BM25F + PageRank + SearXNG Reciprocal-Rank Hybrid Ranking Overview Banner
        item(key = "google_searxng_hybrid_ranking_banner") {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        RoundedCornerShape(12.dp)
                    )
                    .testTag("hybrid_ranking_formula_banner")
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Google BM25F + PageRank + SearXNG Reciprocal-Rank Engine",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${displayedWebsites.size} Ranked Articles",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Hybrid Formula: Score = 1.55×BM25F(k1=1.2, b=0.75) + Title/Phrase Proximity + PageRank + 3.8×SearXNG_RRF(∏w_e × ∑ 1/pos_e) + Deep-Article Boost",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

        // 2. Instant Zero-Network Tool Result Card (when triggered)
        response.instantToolResult?.let { tool ->
            item(key = "instant_tool_card") {
                InstantToolAnswerCard(tool = tool)
            }
        }

        // 3. First Top #1 and #2 Original Articles & Primary Citations right at the top of the screen
        val topTwoSites = displayedWebsites.take(2)
        itemsIndexed(topTwoSites, key = { _, it -> "top_${it.id}" }) { _, site ->
            val isPinned = site.url.lowercase() in pinnedUrlsSet
            WebsiteResultCard(
                site = site,
                isPinned = isPinned,
                showBm25Breakdown = controls.showScoreFormulaBreakdown,
                onOpenInPrivacyReader = {
                    onOpenReader(site.title, site.url, site.sourceNode)
                },
                onOpenHyperlinkInReader = { linkTitle, linkUrl, linkDomain ->
                    onOpenReader(linkTitle, linkUrl, "Original Citation ($linkDomain)")
                },
                onOpenWaybackCached = {
                    onOpenReader("Wayback Archive: ${site.title}", site.waybackArchiveUrl, "Internet Archive Wayback")
                },
                onSiteLinkClick = { sl ->
                    if (sl.followUpQuery != null) {
                        onRelatedQueryClick(sl.followUpQuery)
                    } else {
                        onOpenReader(sl.title, sl.targetUrl, "Original Section Link")
                    }
                },
                onTogglePin = {
                    onTogglePinItem(site.url, site.title, site.domain, site.snippet, "WEBSITE", site.sourceNode)
                },
                onOpenExternal = {
                    onOpenReader(site.title, site.url, site.sourceNode)
                }
            )
        }

        // 4. Original Source Article Extract Panel (compact card after top 2 results)
        response.knowledgeOverview?.let { overview ->
            item(key = "knowledge_overview_card") {
                KnowledgeSynthesisCard(
                    overview = overview,
                    onOpenSource = {
                        onOpenReader(overview.term, overview.primarySourceUrl, "Original Article Source")
                    },
                    onRelatedQueryClick = onRelatedQueryClick
                )
            }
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
                showBm25Breakdown = controls.showScoreFormulaBreakdown,
                onOpenInPrivacyReader = {
                    onOpenReader(site.title, site.url, site.sourceNode)
                },
                onOpenHyperlinkInReader = { linkTitle, linkUrl, linkDomain ->
                    onOpenReader(linkTitle, linkUrl, "Original Citation ($linkDomain)")
                },
                onOpenWaybackCached = {
                    onOpenReader("Wayback Archive: ${site.title}", site.waybackArchiveUrl, "Internet Archive Wayback")
                },
                onSiteLinkClick = { sl ->
                    if (sl.followUpQuery != null) {
                        onRelatedQueryClick(sl.followUpQuery)
                    } else {
                        onOpenReader(sl.title, sl.targetUrl, "Original Section Link")
                    }
                },
                onTogglePin = {
                    onTogglePinItem(site.url, site.title, site.domain, site.snippet, "WEBSITE", site.sourceNode)
                },
                onOpenExternal = {
                    onOpenReader(site.title, site.url, site.sourceNode)
                }
            )
        }

        // 7. Inline Preview Strip for Images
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
                            response.images.take(8).forEach { img ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 128.dp, height = 88.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .clickable { onOpenImageLightbox(img) }
                                ) {
                                    AsyncImage(
                                        model = buildZeroTraceImageRequest(context, img.thumbnailUrl.ifBlank { img.imageUrl }),
                                        contentDescription = img.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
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
                                        onOpenSourceInReader(paa.sourceTitle, paa.sourceUrl, "Original Source")
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Read Original Post", style = MaterialTheme.typography.labelSmall)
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
    showBm25Breakdown: Boolean,
    onOpenInPrivacyReader: () -> Unit,
    onOpenHyperlinkInReader: (String, String, String) -> Unit,
    onOpenWaybackCached: () -> Unit,
    onSiteLinkClick: (SiteLinkItem) -> Unit,
    onTogglePin: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var showLocalAlgorithmAudit by remember { mutableStateOf(false) }
    val auditVisible = showBm25Breakdown || showLocalAlgorithmAudit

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
            // Row 1: Favicon circle + Domain + Canonical Original URL + Quick Actions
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
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "• ${site.sourceNode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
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

            // Row 2: Bold Original Article Title + Multi-Sentence Original Post Content + Optional Right-Side Thumbnail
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

            // Row 2.5: Permanently Visible Google BM25F + SearXNG Reciprocal-Rank + PageRank Signals Bar
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("ranking_signals_bar_${site.id}"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (site.score.rankPosition > 0) "#${site.score.rankPosition}" else "#1",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = "Score ${site.score.totalScore}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    text = "• BM25F ${site.score.bm25Score}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "• SearXNG RRF ${site.score.searxngScore} (${site.score.enginePositionsSummary})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "• PageRank ${site.score.pageRankScore}/10",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = "• Proximity +${site.score.phraseProximityScore} (${site.score.queryCoveragePercent}% Match)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "• ${site.score.backlinkCount} Backlinks / ${site.score.citationCount} Citations",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Row 3: Direct "Read Original Post" + "View Original Link" + Real Source Citations
            Spacer(modifier = Modifier.height(8.dp))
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
                            imageVector = Icons.Default.LibraryBooks,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Read Original Post",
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
                            text = "Original Link (${site.domain})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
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

                Surface(
                    onClick = { showLocalAlgorithmAudit = !showLocalAlgorithmAudit },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("toggle_ranking_details_chip_${site.id}")
                ) {
                    Text(
                        text = if (auditVisible) "Hide Full Math" else "Full Ranking Breakdown",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            // Expandable Google BM25F + SearXNG Reciprocal-Rank + PageRank + Backlink Full Breakdown
            AnimatedVisibility(visible = auditVisible) {
                val schemaReport = remember(site.title, site.url, site.domain) {
                    BraveFirefoxGoogleExtendedReposEngine.validateGoogleSearchStructuredData(
                        title = site.title,
                        url = site.url,
                        snippet = site.snippet,
                        domain = site.domain,
                        trustPercent = site.score.trustScorePercent
                    )
                }
                val pageGraphInfo = remember(site.url) {
                    BraveFirefoxGoogleExtendedReposEngine.inspectPageGraphAndTrackingProtection(site.url)
                }
                Column(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Total Hybrid Score: ${site.score.totalScore} = 1.55×BM25F(${site.score.bm25Score}) + Title(+${site.score.titleMatchBoost}) + Meta(+${site.score.metaDescriptionScore}) + Proximity(+${site.score.phraseProximityScore}) + PageRank(${site.score.pageRankScore}/10) + 3.8×SearXNG_RRF(${site.score.searxngScore})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "SearXNG Multi-Engine Consensus (${site.score.multiEngineConsensusCount} Engines): ${site.score.enginePositionsSummary} • Deep Article URL: ${if (site.score.isDeepArticleUrl) "Yes (+2.20 Boost)" else "Search Portal"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Authority & Link Graph: ${site.score.backlinkCount} Backlinks (${site.score.referringDomainsCount} Referring Domains) • ${site.score.citationCount} Verified Citations • Trust ${site.score.trustScorePercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Query Coverage: ${site.score.queryCoveragePercent}% (${site.score.matchedTerms.joinToString(", ").ifBlank { "exact match" }}) • Intent: ${site.score.keywordType} (${site.score.searchIntent}) • JSON-LD (${schemaReport.richSnippetPreviewBadge}) • PageGraph: ${pageGraphInfo.nodes.size} Nodes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                            .background(MaterialTheme.colorScheme.background)
                    ) {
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
                                Text("View Image", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    onOpenReader(img.title, img.sourcePageUrl, img.sourceNode)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Read Page", style = MaterialTheme.typography.labelSmall)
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
                text = "No open-archive videos found for \"$query\".",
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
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
                                .background(Color.Black.copy(alpha = 0.25f))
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
                        Text(
                            text = "${video.sourceNode} • ${video.viewsOrDownloads}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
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
                            text = "Saved Queries (Room): ${searchHistory.size} • Saved Bookmarks: $pinnedCount • Local BM25F Index: $indexedDocCount Docs",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Active Ranking: Google BM25F + PageRank + SearXNG Reciprocal-Rank Fusion",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

