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
import androidx.compose.material3.MaterialTheme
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
import com.example.R
import com.example.data.CodeRepoSearchResult
import com.example.data.DomainScopeFilter
import com.example.data.FederatedSearchResponse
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
import com.example.data.local.SearchNodeEntity
import java.util.Locale

private val SUGGESTED_PRIVACY_QUERIES = listOf(
    "what is access",
    "zero trust architecture",
    "!scholar access control",
    "!gh access control",
    "!news cybersecurity",
    "sha256 what is access",
    "64 gb in mb"
)

@Composable
fun ZeroTraceSearchScreen(
    uiState: SearchUiState,
    controls: EphemeralSearchControlsState,
    indexedDocuments: List<IndexedDocumentEntity>,
    indexedDocumentCount: Int,
    searchNodes: List<SearchNodeEntity>,
    pinnedVaultItems: List<PinnedVaultEntity>,
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onExecuteSearch: (String?, SearchSection?) -> Unit,
    onExecuteFeelingCurious: () -> Unit,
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
    onWipeVault: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val pinnedUrlsSet = remember(pinnedVaultItems) {
        pinnedVaultItems.map { it.url.lowercase() }.toSet()
    }

    // Android Native Voice Recognition Launcher for the Google-style Microphone button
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
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your private ZeroTrace search query…")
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

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            ZeroTraceTopHeaderBar(
                isHome = uiState is SearchUiState.IdleHome,
                isDarkTheme = controls.isDarkTheme,
                activeNodeCount = searchNodes.count { it.enabled },
                indexedDocCount = indexedDocumentCount,
                pinnedVaultCount = pinnedVaultItems.size,
                onBrandClick = onReturnHome,
                onOpenVault = { onOpenVaultAndTools(true, 0) },
                onOpenBackendConsole = { onOpenBackendConsole(true) },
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
                        voiceStatusHint = voiceStatusHint,
                        indexedDocCount = indexedDocumentCount,
                        pinnedVaultCount = pinnedVaultItems.size,
                        activeNodes = searchNodes.filter { it.enabled },
                        onQueryChange = onQueryChange,
                        onClearAutocomplete = onClearAutocomplete,
                        onLaunchVoiceSearch = launchVoiceSearch,
                        onFeelingCurious = {
                            focusManager.clearFocus()
                            onExecuteFeelingCurious()
                        },
                        onSearchSubmit = { q, sec ->
                            focusManager.clearFocus()
                            onExecuteSearch(q, sec)
                        },
                        onOpenBackendConsole = { onOpenBackendConsole(true) },
                        onOpenVaultAndTools = { tab -> onOpenVaultAndTools(true, tab) }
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
                        CompactSearchHeaderBar(
                            queryInput = controls.queryInput,
                            autocompleteSuggestions = controls.autocompleteSuggestions,
                            onQueryChange = onQueryChange,
                            onClearAutocomplete = onClearAutocomplete,
                            onLaunchVoiceSearch = launchVoiceSearch,
                            onSearchSubmit = { explicitQ ->
                                focusManager.clearFocus()
                                onExecuteSearch(explicitQ, null)
                            }
                        )
                        Spacer(modifier = Modifier.height(64.dp))
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "Federating 10 Live Search Nodes & Local BM25 Index…",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Querying Wikipedia, DuckDuckGo, Algolia Web, Wikimedia Commons, Internet Archive, Crossref Scholar, GitHub Code, Wikinews, Dictionary API & Room SQLite for \"${uiState.query}\" with 0 user tracking.",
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
                        CompactSearchHeaderBar(
                            queryInput = controls.queryInput,
                            autocompleteSuggestions = controls.autocompleteSuggestions,
                            onQueryChange = onQueryChange,
                            onClearAutocomplete = onClearAutocomplete,
                            onLaunchVoiceSearch = launchVoiceSearch,
                            onSearchSubmit = { explicitQ ->
                                focusManager.clearFocus()
                                onExecuteSearch(explicitQ, null)
                            }
                        )
                        Spacer(modifier = Modifier.height(48.dp))
                        Text(
                            text = "Unable to complete federated search",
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
                        onToggleVerbatimExactMatch = onToggleVerbatimExactMatch,
                        onSetSourceFilter = onSetSourceFilter,
                        onToggleScoreFormula = onToggleScoreFormula,
                        onOpenBackendConsole = { onOpenBackendConsole(true) },
                        onOpenReader = onOpenReader,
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
private fun ZeroTraceTopHeaderBar(
    isHome: Boolean,
    isDarkTheme: Boolean,
    activeNodeCount: Int,
    indexedDocCount: Int,
    pinnedVaultCount: Int,
    onBrandClick: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenBackendConsole: () -> Unit,
    onPurgeSession: () -> Unit,
    onToggleTheme: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = if (isHome) 0.dp else 3.dp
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
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBrandClick)
                    .padding(4.dp)
                    .testTag("brand_home_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.secondaryContainer
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "ZeroTrace",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "0 Logs • $activeNodeCount Nodes • $indexedDocCount DB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenVault,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_vault_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = "Open research pinboard vault and tools",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Vault ($pinnedVaultCount)",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                FilledTonalButton(
                    onClick = onOpenBackendConsole,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_backend_index_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = "Open backend search index and ranking engine",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Engine",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                IconButton(
                    onClick = onPurgeSession,
                    modifier = Modifier.testTag("purge_session_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = "Purge ephemeral session memory",
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Toggle theme"
                    )
                }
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
                suggestions.forEachIndexed { idx, suggestion ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSuggestion(suggestion) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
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
                                modifier = Modifier.size(16.dp)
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
    voiceStatusHint: String?,
    indexedDocCount: Int,
    pinnedVaultCount: Int,
    activeNodes: List<SearchNodeEntity>,
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onFeelingCurious: () -> Unit,
    onSearchSubmit: (String, SearchSection?) -> Unit,
    onOpenBackendConsole: () -> Unit,
    onOpenVaultAndTools: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_search_mesh_1796355400109),
                    contentDescription = "ZeroTrace Federated Search Mesh",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color(0xFF070D15).copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ZERO-TRACE 10-NODE OPEN INTERNET SEARCH",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF10B981)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Websites, Images, Videos, Scholar, Code & News.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Main Google-Caliber Search Input Box + Microphone + "I'm Feeling Curious"
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        OutlinedTextField(
                            value = queryInput,
                            onValueChange = onQueryChange,
                            placeholder = {
                                Text(
                                    text = "Search anything (e.g., what is access)…",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search icon",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (queryInput.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                onQueryChange("")
                                                onClearAutocomplete()
                                            },
                                            modifier = Modifier.testTag("clear_home_search_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Clear search query"
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onLaunchVoiceSearch,
                                        modifier = Modifier.testTag("voice_search_home_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Voice search",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    val q = queryInput.ifBlank { "what is access" }
                                    onSearchSubmit(q, null)
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input")
                        )

                        if (!voiceStatusHint.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = voiceStatusHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Iconic Google-style Dual Action Bar: "Search Web" + "I'm Feeling Curious"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val targetQ = queryInput.ifBlank { "what is access" }
                                    onSearchSubmit(targetQ, null)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_search_submit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (queryInput.isBlank()) "Try \"what is access\"" else "Search Web")
                            }

                            FilledTonalButton(
                                onClick = onFeelingCurious,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("feeling_curious_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Casino,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("I'm Feeling Curious")
                            }
                        }
                    }
                }

                LiveAutocompleteDropdownCard(
                    suggestions = autocompleteSuggestions,
                    onSelectSuggestion = { s -> onSearchSubmit(s, null) },
                    onFillSuggestion = { s ->
                        onQueryChange(s)
                        onClearAutocomplete()
                    }
                )
            }
        }

        // !Bang Shortcuts Strip
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "!BANG ENGINE SHORTCUTS & OPERATORS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Open Tools Studio →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onOpenVaultAndTools(1) }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InstantToolsAndOperatorsEngine.SUPPORTED_BANGS.forEach { bang ->
                        FilterChip(
                            selected = queryInput.startsWith(bang.trigger, ignoreCase = true),
                            onClick = {
                                val currentSubject = queryInput
                                    .replace(Regex("![a-zA-Z]+\\s*"), "")
                                    .ifBlank { "what is access" }
                                onSearchSubmit("${bang.trigger} $currentSubject", bang.targetSection)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text("${bang.trigger} (${bang.label})") }
                        )
                    }
                }
            }
        }

        // Instant One-Tap Live Queries
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "INSTANT LIVE INTERNET & SCHOLAR QUERIES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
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
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(suggestion) },
                            modifier = Modifier.testTag("suggestion_chip_${suggestion.replace(" ", "_")}")
                        )
                    }
                }
            }
        }

        // Global Encyclopedias, Wikimedia Commons & Authoritative Portals Quick Directory
        item {
            val currentTopic = queryInput
                .replace(Regex("![a-zA-Z]+\\s*"), "")
                .replace(Regex("site:[^\\s]+\\s*"), "")
                .trim()
                .ifBlank { "what is access" }
            val authorityDirectory = listOf(
                Triple("Wikipedia", "site:wikipedia.org $currentTopic", "en.wikipedia.org"),
                Triple("Britannica", "site:britannica.com $currentTopic", "britannica.com"),
                Triple("Wikimedia Commons", "site:commons.wikimedia.org $currentTopic", "commons.wikimedia.org"),
                Triple("Wikidata Graph", "site:wikidata.org $currentTopic", "wikidata.org"),
                Triple("Wiktionary", "site:wiktionary.org $currentTopic", "en.wiktionary.org"),
                Triple("Wikibooks", "site:wikibooks.org $currentTopic", "en.wikibooks.org"),
                Triple("Internet Archive", "site:archive.org $currentTopic", "archive.org"),
                Triple("Project Gutenberg", "site:gutenberg.org $currentTopic", "gutenberg.org"),
                Triple("Stanford .edu", "site:plato.stanford.edu $currentTopic", "plato.stanford.edu"),
                Triple("Smithsonian .edu", "site:si.edu $currentTopic", "si.edu"),
                Triple("MIT OpenCourseWare", "site:ocw.mit.edu $currentTopic", "ocw.mit.edu"),
                Triple("NASA Science", "site:nasa.gov $currentTopic", "ntrs.nasa.gov"),
                Triple("Oxford Reference", "site:oxfordreference.com $currentTopic", "oxfordreference.com"),
                Triple("MDN Web Docs", "site:developer.mozilla.org $currentTopic", "developer.mozilla.org")
            )
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_encyclopedia_portals_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ENCYCLOPEDIAS, WIKIMEDIA & AUTHORITY PORTALS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap any authority source to search direct website links for \"$currentTopic\":",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        authorityDirectory.forEach { (label, siteQuery, domainHint) ->
                            AssistChip(
                                onClick = { onSearchSubmit(siteQuery, SearchSection.WEBSITES) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = { Text("$label ($domainHint)") }
                            )
                        }
                    }
                }
            }
        }

        // Quick Utility Cards Row: Research Pinboard Vault + Instant Crypto/Math Studio
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    onClick = { onOpenVaultAndTools(0) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_pinboard_vault_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pinboard Vault ($pinnedVaultCount)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "On-device research dossier with Markdown export & 1-tap wipe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(
                    onClick = { onOpenVaultAndTools(1) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_instant_tools_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Crypto & Math Tools",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Zero-network SHA-256, Base64, Unit & HTTP code calculator.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Live Architecture & Privacy Summary Card
        item {
            Card(
                onClick = onOpenBackendConsole,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_backend_architecture_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "12-Node Federation + Local Room BM25 + Trust Consensus",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Configure →",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Concurrently queries ${activeNodes.size} open-source search nodes (Wikipedia, Britannica, DuckDuckGo, Algolia Web, Wikimedia Commons, Internet Archive, Crossref Scholar, OpenAlex 250M+ Research Graph, GitHub Code, Reddit Community Web, Wikinews, Dictionary/StackQ&A) and merges results with $indexedDocCount locally indexed public webpages using Okapi BM25 + PageRank + Multi-Engine Trust Verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = { onOpenVaultAndTools(2) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Site SEO, Trust & Monetization Studio", style = MaterialTheme.typography.labelMedium)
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
private fun CompactSearchHeaderBar(
    queryInput: String,
    autocompleteSuggestions: List<String>,
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onSearchSubmit: (String?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp)
    ) {
        OutlinedTextField(
            value = queryInput,
            onValueChange = onQueryChange,
            placeholder = { Text("Search web, !scholar, !gh, !news, site:…") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (queryInput.isNotBlank()) {
                        IconButton(
                            onClick = {
                                onQueryChange("")
                                onClearAutocomplete()
                            },
                            modifier = Modifier.testTag("clear_results_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search query"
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
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Button(
                        onClick = { onSearchSubmit(null) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("results_search_submit_button")
                    ) {
                        Text("Search", style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(null) }),
            shape = RoundedCornerShape(16.dp),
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
    onToggleVerbatimExactMatch: () -> Unit,
    onSetSourceFilter: (String?) -> Unit,
    onToggleScoreFormula: () -> Unit,
    onOpenBackendConsole: () -> Unit,
    onOpenReader: (String, String, String) -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onOpenScholarCitation: (ScholarPaperSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
            CompactSearchHeaderBar(
                queryInput = controls.queryInput,
                autocompleteSuggestions = controls.autocompleteSuggestions,
                onQueryChange = onQueryChange,
                onClearAutocomplete = onClearAutocomplete,
                onLaunchVoiceSearch = onLaunchVoiceSearch,
                onSearchSubmit = { explicitQ -> onExecuteSearch(explicitQ, null) }
            )
        }

        // 7 Google-Caliber Section Tabs: All/Web, Images, Videos, Scholar, Open Source, News & Feed, Lexicon & Q&A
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
            edgePadding = 14.dp,
            containerColor = Color.Transparent,
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)) }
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
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${section.label} ($count)",
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                )
            }
        }

        // Telemetry & BM25 Formula Toggle Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildString {
                    append("About ${response.totalResultsCount} results (${response.executionTimeMs} ms) • Core: \"${response.correctedOrNormalizedQuery}\"")
                    if (response.siteFilterDomain != null) append(" • site:${response.siteFilterDomain}")
                    if (response.detectedBang != null) append(" • ${response.detectedBang.trigger}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenBackendConsole() }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (controls.showScoreFormulaBreakdown) "Hide BM25 Math" else "Show BM25 Math",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleScoreFormula)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("toggle_bm25_math_button")
            )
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
                    onImageClick = onOpenImageLightbox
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
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .testTag("instant_tool_result_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${tool.toolType} • ${tool.title.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = tool.primaryOutput,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tool.secondaryOutput,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tool.explanation,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    onQuickJumpSection: (SearchSection) -> Unit,
    onRelatedQueryClick: (String) -> Unit,
    onOpenImageLightbox: (ImageSearchResult) -> Unit,
    onOpenVideoPlayer: (VideoSearchResult) -> Unit,
    onTogglePinItem: (String, String, String, String, String, String) -> Unit
) {
    val context = LocalContext.current

    val availableSources = remember(response.websites) {
        response.websites.map { it.sourceNode }.distinct()
    }

    val displayedWebsites = remember(
        response.websites,
        controls.selectedSourceNodeFilter,
        controls.domainScopeFilter,
        controls.verbatimExactMatch,
        controls.sortOrder
    ) {
        var list = response.websites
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
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Google-Style "Did You Mean: ..." Spell Suggestion Banner
        response.didYouMeanSuggestion?.let { suggestion ->
            item(key = "did_you_mean_banner") {
                Card(
                    onClick = { onRelatedQueryClick(suggestion) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("did_you_mean_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Spellcheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Did you mean: ",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 1. Instant Zero-Network Tool Result Card (when triggered)
        response.instantToolResult?.let { tool ->
            item(key = "instant_tool_card") {
                InstantToolAnswerCard(tool = tool)
            }
        }

        // 2. Google-Style Knowledge Graph Panel (when available)
        response.knowledgeOverview?.let { overview ->
            item(key = "knowledge_overview_card") {
                KnowledgeSynthesisCard(
                    overview = overview,
                    onOpenSource = {
                        onOpenReader(overview.term, overview.primarySourceUrl, "Knowledge Graph")
                    },
                    onRelatedQueryClick = onRelatedQueryClick
                )
            }
        }

        // 3. Google-Style Search Tools, Advanced Query Builder & Domain Scope / Verbatim Filter Bar
        item(key = "websites_sort_filter_bar") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tools:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    AssistChip(
                        onClick = { showAdvancedSearchModal = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = { Text("Advanced Search Builder", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("open_advanced_search_modal_button")
                    )
                    DomainScopeFilter.entries.forEach { scope ->
                        FilterChip(
                            selected = controls.domainScopeFilter == scope,
                            onClick = { onSetDomainScopeFilter(scope) },
                            label = { Text(scope.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = controls.verbatimExactMatch,
                        onClick = onToggleVerbatimExactMatch,
                        label = { Text("Verbatim Match", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sort:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ResultSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = controls.sortOrder == order,
                            onClick = { onSetSortOrder(order) },
                            label = { Text(order.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Node:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = controls.selectedSourceNodeFilter == null,
                        onClick = { onSetSourceFilter(null) },
                        label = { Text("All (${response.websites.size})", style = MaterialTheme.typography.labelSmall) }
                    )
                    availableSources.forEach { src ->
                        FilterChip(
                            selected = controls.selectedSourceNodeFilter == src,
                            onClick = {
                                onSetSourceFilter(if (controls.selectedSourceNodeFilter == src) null else src)
                            },
                            label = { Text(src, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // 3B. Direct Multi-Encyclopedia & Reference Website Launch Strip (Wikipedia, Britannica, Wikimedia Commons, Wikidata, Wiktionary, Wikibooks, Archive, Gutenberg, Stanford, Smithsonian, MIT, NASA)
        item(key = "direct_encyclopedia_websites_hub") {
            val encodedCore = java.net.URLEncoder.encode(response.correctedOrNormalizedQuery, "UTF-8")
            val slugUnderscore = java.net.URLEncoder.encode(
                response.correctedOrNormalizedQuery.trim().replaceFirstChar { it.uppercase() }.replace(" ", "_"),
                "UTF-8"
            )
            val quickPortals = listOf(
                Triple("Wikipedia", "https://en.wikipedia.org/wiki/$slugUnderscore", "en.wikipedia.org"),
                Triple("Britannica", "https://www.britannica.com/search?query=$encodedCore", "britannica.com"),
                Triple("Wikimedia Commons", "https://commons.wikimedia.org/w/index.php?search=$encodedCore", "commons.wikimedia.org"),
                Triple("Wikidata", "https://www.wikidata.org/w/index.php?search=$encodedCore", "wikidata.org"),
                Triple("Wiktionary", "https://en.wiktionary.org/wiki/${encodedCore.lowercase()}", "en.wiktionary.org"),
                Triple("Wikibooks", "https://en.wikibooks.org/w/index.php?search=$encodedCore", "en.wikibooks.org"),
                Triple("Wikisource", "https://en.wikisource.org/w/index.php?search=$encodedCore", "en.wikisource.org"),
                Triple("Wikiversity", "https://en.wikiversity.org/w/index.php?search=$encodedCore", "en.wikiversity.org"),
                Triple("Internet Archive", "https://archive.org/search?query=$encodedCore", "archive.org"),
                Triple("Project Gutenberg", "https://www.gutenberg.org/ebooks/search/?query=$encodedCore", "gutenberg.org"),
                Triple("Stanford .edu", "https://plato.stanford.edu/search/searcher.py?query=$encodedCore", "plato.stanford.edu"),
                Triple("Smithsonian .edu", "https://www.si.edu/search?edan_q=$encodedCore", "si.edu"),
                Triple("MIT OpenCourseWare", "https://ocw.mit.edu/search/?q=$encodedCore", "ocw.mit.edu"),
                Triple("NASA Reports", "https://ntrs.nasa.gov/search?q=$encodedCore", "ntrs.nasa.gov"),
                Triple("PubMed / NIH", "https://pubmed.ncbi.nlm.nih.gov/?term=$encodedCore", "pubmed.ncbi.nlm.nih.gov"),
                Triple("Oxford Reference", "https://www.oxfordreference.com/search?q=$encodedCore", "oxfordreference.com"),
                Triple("World History Enc.", "https://www.worldhistory.org/search/?q=$encodedCore", "worldhistory.org"),
                Triple("MDN Web Docs", "https://developer.mozilla.org/en-US/search?q=$encodedCore", "developer.mozilla.org")
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        RoundedCornerShape(16.dp)
                    )
                    .testTag("direct_encyclopedia_websites_hub_card")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "DIRECT ENCYCLOPEDIA & AUTHORITY WEBSITES (${quickPortals.size} PORTALS)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${displayedWebsites.size} Web Links Shown",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickPortals.forEach { (portalName, portalUrl, domainLabel) ->
                            AssistChip(
                                onClick = {
                                    onOpenReader(
                                        "$portalName — ${response.correctedOrNormalizedQuery}",
                                        portalUrl,
                                        "$portalName ($domainLabel)"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "$portalName • $domainLabel",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3C. Multi-Engine Trust, Accuracy Consensus, Keyword Intent, Backlinks & Monetization Overview
        if (displayedWebsites.isNotEmpty()) {
            item(key = "google_algorithm_keyword_intent_summary") {
                val topScore = displayedWebsites.first().score
                val consensus = response.accuracyConsensus
                val totalBacklinks = displayedWebsites.sumOf { it.score.backlinkCount }
                val totalCitations = displayedWebsites.sumOf { it.score.citationCount }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_algorithm_summary_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "MULTI-ENGINE TRUST, ACCURACY & GOOGLE ALGORITHM AUDIT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${consensus?.overallTrustPercent ?: topScore.trustScorePercent}% Verified Trust • ${consensus?.overallAccuracyPercent ?: topScore.accuracyConfidencePercent}% Accuracy",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Keyword Type: ${topScore.keywordType} • Intent: ${topScore.searchIntent}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "What People Usually Search: ${topScore.popularUserSearchPattern}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (consensus != null && consensus.expandedSemanticTerms.isNotEmpty()) {
                            Text(
                                text = "Semantic Synonym Expansion: [${consensus.expandedSemanticTerms.joinToString(", ")}] • ${consensus.activeEnginesCount} Live Engines Agreed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = "Graph Signals: $totalBacklinks Total Backlinks • $totalCitations Citations • ${topScore.seoEfficiencyPercent}% SEO Efficiency • ${topScore.monetizationTier}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 4. First Top #1 and #2 Websites (with 2x2 Sitelinks & Clickable Hyperlinks)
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
                    onOpenReader(linkTitle, linkUrl, "Hyperlink ($linkDomain)")
                },
                onOpenWaybackCached = {
                    onOpenReader("Wayback Archive: ${site.title}", site.waybackArchiveUrl, "Internet Archive Wayback")
                },
                onSiteLinkClick = { sl ->
                    if (sl.followUpQuery != null) {
                        onRelatedQueryClick(sl.followUpQuery)
                    } else {
                        onOpenReader(sl.title, sl.targetUrl, "Sitelink")
                    }
                },
                onTogglePin = {
                    onTogglePinItem(site.url, site.title, site.domain, site.snippet, "WEBSITE", site.sourceNode)
                },
                onOpenExternal = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site.url)))
                    } catch (_: Exception) {
                    }
                }
            )
        }

        // 5. Google-Style "People Also Ask" (PAA) Interactive Accordion Box
        if (response.peopleAlsoAsk.isNotEmpty()) {
            item(key = "people_also_ask_accordion") {
                PeopleAlsoAskAccordionCard(
                    items = response.peopleAlsoAsk,
                    onOpenSourceInReader = onOpenReader,
                    onSearchQuestion = onRelatedQueryClick
                )
            }
        }

        // 6. Remaining Ranked Websites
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
                    onOpenReader(linkTitle, linkUrl, "Hyperlink ($linkDomain)")
                },
                onOpenWaybackCached = {
                    onOpenReader("Wayback Archive: ${site.title}", site.waybackArchiveUrl, "Internet Archive Wayback")
                },
                onSiteLinkClick = { sl ->
                    if (sl.followUpQuery != null) {
                        onRelatedQueryClick(sl.followUpQuery)
                    } else {
                        onOpenReader(sl.title, sl.targetUrl, "Sitelink")
                    }
                },
                onTogglePin = {
                    onTogglePinItem(site.url, site.title, site.domain, site.snippet, "WEBSITE", site.sourceNode)
                },
                onOpenExternal = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site.url)))
                    } catch (_: Exception) {
                    }
                }
            )
        }

        // 7. Inline Preview Strip for Next Sections: Images -> Videos -> Scholar
        if (response.images.isNotEmpty()) {
            item(key = "inline_images_preview") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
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
                                    modifier = Modifier.size(18.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            response.images.take(6).forEach { img ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 135.dp, height = 96.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.background)
                                        .clickable { onOpenImageLightbox(img) }
                                ) {
                                    AsyncImage(
                                        model = img.thumbnailUrl,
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

        if (response.videos.isNotEmpty()) {
            item(key = "inline_videos_preview") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.OndemandVideo,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            response.videos.take(4).forEach { vid ->
                                Card(
                                    onClick = { onOpenVideoPlayer(vid) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.width(200.dp)
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(100.dp)
                                                .background(MaterialTheme.colorScheme.background),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AsyncImage(
                                                model = vid.thumbnailUrl,
                                                contentDescription = vid.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Icon(
                                                Icons.Default.PlayCircleFilled,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.9f),
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                        Text(
                                            text = vid.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Google-Style "Related Searches" 2-Column Grid Footer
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
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("related_searches_footer_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "PEOPLE ALSO SEARCH FOR",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val pairs = relatedSearches.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pairs.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { rq ->
                                    Surface(
                                        onClick = { onRelatedQueryClick(rq) },
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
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
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .testTag("people_also_ask_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "People also ask",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            items.forEachIndexed { index, paa ->
                val isExpanded = expandedMap[paa.id] == true
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedMap[paa.id] = !isExpanded }
                        .padding(vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = paa.question,
                            style = MaterialTheme.typography.titleSmall,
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
                        Column(modifier = Modifier.padding(top = 8.dp)) {
                            Text(
                                text = paa.answerSnippet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Source: ${paa.sourceTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    onOpenSourceInReader(paa.sourceTitle, paa.sourceUrl, "People Also Ask")
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onOpenSourceInReader(paa.sourceTitle, paa.sourceUrl, "People Also Ask")
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Read in Privacy Sandbox", style = MaterialTheme.typography.labelSmall)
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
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
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                RoundedCornerShape(20.dp)
            )
            .testTag("knowledge_synthesis_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "KNOWLEDGE GRAPH PANEL",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = onOpenSource) {
                    Text("Read Source →", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = overview.term,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!overview.phonetic.isNullOrBlank()) {
                            Text(
                                text = overview.phonetic,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (!overview.partOfSpeech.isNullOrBlank()) {
                        Text(
                            text = overview.partOfSpeech,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = overview.primaryDefinition,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (!overview.heroThumbnailUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(12.dp))
                    AsyncImage(
                        model = overview.heroThumbnailUrl,
                        contentDescription = overview.term,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
            }

            if (overview.encyclopedicSummary.length > overview.primaryDefinition.length + 20) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = overview.encyclopedicSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) 12 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { expanded = !expanded }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenSource,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("knowledge_read_full_post_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LibraryBooks,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Read Full Article Post →", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (expanded) "Collapse Summary" else "Expand Summary",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (overview.relatedQueries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    overview.relatedQueries.take(5).forEach { rq ->
                        AssistChip(
                            onClick = { onRelatedQueryClick(rq) },
                            label = {
                                Text(rq, style = MaterialTheme.typography.labelSmall)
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

    Card(
        onClick = onOpenInPrivacyReader,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("website_result_card_${site.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                            .background(MaterialTheme.colorScheme.primaryContainer),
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
                        Text(
                            text = "${site.domain} • ${site.sourceNode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = site.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "PR ${site.score.pageRankScore}/10",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "BM25 ${site.score.totalScore}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenWaybackCached,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Open Wayback cached snapshot",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Pin to research vault",
                            modifier = Modifier.size(16.dp),
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenExternal,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open in external browser",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Title Tag
            Text(
                text = site.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Meta Description Snippet
            Text(
                text = site.snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Trust, Accuracy, Backlinks, Citations, Meta Score & Site Efficiency Telemetry Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "✓ ${site.score.trustScorePercent}% Trust • ${site.score.accuracyConfidencePercent}% Accuracy",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${site.score.backlinkCount} Backlinks (${site.score.referringDomainsCount} Domains)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${site.score.citationCount} Citations • ${site.score.multiEngineConsensusCount}-Node Consensus",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "Meta Score +${site.score.metaDescriptionScore}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${site.score.seoEfficiencyPercent}% Site Efficiency",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Clickable Deep Hyperlinks Strip right on the Search Result Card
            if (site.outboundHyperlinks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hyperlinks:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    site.outboundHyperlinks.forEach { hl ->
                        AssistChip(
                            onClick = {
                                onOpenHyperlinkInReader(hl.anchorText, hl.targetUrl, hl.targetDomain)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.SubdirectoryArrowRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = hl.anchorText,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            // Action Buttons Row: "Read Full Post" + "Algorithm & Backlink Audit"
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onOpenInPrivacyReader,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("read_full_post_button_${site.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.LibraryBooks,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Read Full Post & Links", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = { showLocalAlgorithmAudit = !showLocalAlgorithmAudit },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (auditVisible) "Hide Audit" else "Trust & SEO Audit",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            // Google-Style 2x2 Sitelinks Grid under Top Authoritative Results
            if (site.siteLinks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Spacer(modifier = Modifier.height(8.dp))
                val rows = site.siteLinks.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { sl ->
                                Surface(
                                    onClick = { onSiteLinkClick(sl) },
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.SubdirectoryArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = sl.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = sl.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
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
            }

            // Expandable Google Algorithm, Trust Verification, Keyword Type, Meta Description, Backlinks, Citations & Monetization Audit
            AnimatedVisibility(visible = auditVisible) {
                Column(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "GOOGLE SEARCH ALGORITHM, TRUST VERIFICATION & MONETIZATION AUDIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• Trust & Verification: ${site.score.trustScorePercent}% Trust | ${site.score.accuracyConfidencePercent}% Accuracy | ${site.score.factCheckBadge} | ${site.score.sslSecurityGrade} | ${site.score.multiEngineConsensusCount}-Node Consensus",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• Keyword Type & Intent: ${site.score.keywordType} (${site.score.searchIntent})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "• What People Usually Search: ${site.score.popularUserSearchPattern}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Title Tag (${site.title.length} chars): Score +${site.score.titleMatchBoost} | Meta Description (${site.snippet.length} chars): Score +${site.score.metaDescriptionScore} | Keyword Density: ${site.score.keywordDensityPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Hyperlink & Backlink Graph: PageRank ${site.score.pageRankScore}/10 | ${site.score.backlinkCount} Backlinks from ${site.score.referringDomainsCount} Domains | ${site.score.citationCount} Citations | ${site.outboundHyperlinks.size} Outbound Hyperlinks",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "• Site Efficiency & Monetization Yield: ${site.score.seoEfficiencyPercent}% Efficiency • ${site.score.monetizationTier} | Hybrid BM25 TF-IDF = ${site.score.bm25Score} | Matched Tokens = [${site.score.matchedTerms.joinToString(", ")}]",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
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
    onImageClick: (ImageSearchResult) -> Unit
) {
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
                            model = img.thumbnailUrl,
                            contentDescription = img.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.7f),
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
                            text = img.authorOrLicense,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                            model = video.thumbnailUrl,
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
