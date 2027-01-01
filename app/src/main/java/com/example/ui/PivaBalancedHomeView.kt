package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.ui.icons.PivaIcons
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PivaBrowserEcosystemStore
import com.example.data.PivaFocusLens
import com.example.data.PivaPrivacyTelemetryStore
import com.example.data.SearchSection
import com.example.data.local.SearchHistoryEntity
import com.example.data.remote.CloudSearchDocument
import com.example.data.remote.FrontierCrawlerTelemetry
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VerifiedUser
import com.example.data.remote.SearchEngineProvider
import com.example.data.remote.SelfTrainingLtrWeights

/**
 * Balanced, crisp editorial Home Screen for Piva Search:
 * 1. Minimalist Hero + Single-Tap Engine Selector + Flagship Pill Omnibox
 * 2. Prioritized Focus Lenses bar ([All] [Technical] [News] [Academic] [Quick Answers] [Local] [Images])
 * 3. Compact Live Shield Pill (Zero-Log & Blocked Trackers) + 1-Tap Proof Viewer
 * 4. Prominent 24/7 Crawler & Local Index Control Card (toggle switch, live telemetry, 1-tap Tech/News/Research starter packs, inline crawl, Index Inspector)
 * 5. Compact Recent Searches (shown cleanly when history exists)
 */
@Composable
fun PivaBalancedHomeView(
    queryInput: String,
    autocompleteSuggestions: List<String>,
    searchHistory: List<SearchHistoryEntity>,
    voiceStatusHint: String?,
    selectedSearchEngine: SearchEngineProvider,
    cloudSearchDocuments: List<CloudSearchDocument>,
    indexedDocumentCount: Int,
    frontierTelemetry: FrontierCrawlerTelemetry,
    selfTrainingState: SelfTrainingLtrWeights,
    isCrawlingUrl: Boolean,
    crawlerFeedback: String?,
    activeFocusLens: PivaFocusLens,
    onSelectSearchEngine: (SearchEngineProvider) -> Unit,
    onQueryChange: (String) -> Unit,
    onClearAutocomplete: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onFeelingCurious: () -> Unit,
    onSearchSubmit: (String, SearchSection?) -> Unit,
    onSelectFocusLens: (PivaFocusLens) -> Unit,
    onDeleteSearchHistoryItem: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onOpenPrivacyHub: () -> Unit,
    onOpenZeroLogProof: () -> Unit,
    onToggle24x7Crawler: (Boolean) -> Unit,
    onLaunchStarterPack: (PivaCrawlerStarterPack) -> Unit,
    onCrawlUrl: (String) -> Unit,
    onOpenIndexInspector: () -> Unit,
    onOpenCrawlerAdmin: () -> Unit,
    onOpenBackendConsole: () -> Unit,
    selectedVerticalId: com.example.data.PivaVerticalId? = null,
    onSelectVerticalTopic: (com.example.data.PivaVerticalId?) -> Unit = {},
    onApplyOperatorChip: (String) -> Unit = {},
    onOpenFullBrowser: (title: String, url: String, sourceNode: String) -> Unit = { _, _, _ -> },
    activeRegionPriority: com.example.data.SearchRegionFilter = com.example.data.SearchRegionFilter.GLOBAL,
    onSelectRegionPriority: (com.example.data.SearchRegionFilter) -> Unit = {},
    selectedCountryCode: String = "ALL",
    onSelectWorldCountry: (com.example.data.PivaWorldCountriesEngine.WorldCountrySpec) -> Unit = {},
    onCrawlGlobalBatchNow: () -> Unit = {},
    onCrawlMasterDirectoryCategory: (Int, String) -> Unit = { _, _ -> },
    onOpenFirecrawlStudio: () -> Unit = {},
    onOpenOpenClawAgent: () -> Unit = {},
    onOpenBrowserWorkspace: () -> Unit = {}
) {
    var showEngineDropdown by remember { mutableStateOf(false) }
    var showRegionDropdown by remember { mutableStateOf(false) }
    var quickCrawlInput by remember { mutableStateOf("") }
    var showAll50TopicsDialog by remember { mutableStateOf(false) }
    var showMasterDirectoryDialog by remember { mutableStateOf(false) }
    var showEncryptedBackupDialog by remember { mutableStateOf(false) }
    var showPowerToolsPanel by remember { mutableStateOf(false) }
    val globalCorpusStatus by com.example.data.PivaGlobalTopSitesRegistry.status.collectAsState()
    val masterDirectoryStatus by com.example.data.PivaMasterDirectoryEngine.status.collectAsState()

    if (showRegionDropdown) {
        PivaCountryPickerDialog(
            selectedCountryCode = selectedCountryCode,
            onSelectCountry = { country ->
                onSelectWorldCountry(country)
                onSelectRegionPriority(country.mappedRegion)
                showRegionDropdown = false
            },
            onDismiss = { showRegionDropdown = false }
        )
    }

    if (showAll50TopicsDialog) {
        PivaAll50TopicsDialog(
            selectedVertical = selectedVerticalId,
            onSelectVertical = { vertical ->
                onSelectVerticalTopic(vertical)
                showAll50TopicsDialog = false
            },
            onDismiss = { showAll50TopicsDialog = false }
        )
    }

    if (showEncryptedBackupDialog) {
        PivaEncryptedBackupRestoreDialog(
            onDismiss = { showEncryptedBackupDialog = false },
            onVaultRestored = { showEncryptedBackupDialog = false }
        )
    }

    if (showMasterDirectoryDialog) {
        PivaMasterDirectoryExplorerDialog(
            onOpenFullBrowser = onOpenFullBrowser,
            onRunSearch = { q -> onSearchSubmit(q, null) },
            onCrawlCategory = { catId, catName ->
                onCrawlMasterDirectoryCategory(catId, catName)
            },
            onDismiss = { showMasterDirectoryDialog = false }
        )
    }

    fun sectionForLens(lens: PivaFocusLens): SearchSection? = when (lens) {
        PivaFocusLens.TECHNICAL -> SearchSection.CODE
        PivaFocusLens.NEWS -> SearchSection.NEWS
        PivaFocusLens.ACADEMIC -> SearchSection.SCHOLAR
        PivaFocusLens.LOCAL_NEARBY -> SearchSection.MAPS
        PivaFocusLens.IMAGES -> SearchSection.IMAGES
        PivaFocusLens.ALL,
        PivaFocusLens.QUICK_ANSWERS -> null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Minimalist Hero + Single-Tap Engine Selector + Flagship Pill Omnibox
        item(key = "balanced_home_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.piva_app_logo),
                        contentDescription = "Piva Search logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("home_piva_logo")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Piva",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            Surface(
                                onClick = { showEngineDropdown = true },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.testTag("home_engine_selector_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                                SearchEngineProvider.entries.forEach { engine ->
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

                        // Compact 1-Tap World Country & Local Index Selector Pill (Global + Searchable 195 Countries with Flags)
                        val activeCountry = remember(selectedCountryCode, activeRegionPriority) {
                            com.example.data.PivaWorldCountriesEngine.findByCode(selectedCountryCode)
                                ?: com.example.data.PivaWorldCountriesEngine.findByLegacyRegion(activeRegionPriority)
                        }
                        val isRegionalBoostActive = !activeCountry.isGlobal
                        Surface(
                            onClick = { showRegionDropdown = true },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isRegionalBoostActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.testTag("home_region_priority_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = activeCountry.displayPillLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isRegionalBoostActive) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select country or global search",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Flagship Pill Omnibox with accessible 48dp touch targets
                OutlinedTextField(
                    value = queryInput,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Search technical docs, news, papers, or URL…",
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
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            if (queryInput.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        onQueryChange("")
                                        onClearAutocomplete()
                                    },
                                    modifier = Modifier.testTag("clear_home_search_button")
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
                                modifier = Modifier.testTag("voice_search_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Voice search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val targetQ = queryInput.trim()
                                    if (targetQ.isNotEmpty()) {
                                        onSearchSubmit(targetQ, sectionForLens(activeFocusLens))
                                    } else {
                                        onFeelingCurious()
                                    }
                                },
                                modifier = Modifier.testTag("home_search_submit_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Search Now",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val target = queryInput.trim()
                            if (target.isNotEmpty()) {
                                onSearchSubmit(target, sectionForLens(activeFocusLens))
                            }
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

                // Instant As-You-Type Rich Autocomplete (Instant Answers, Direct Site Shortcuts, 50-Vertical Launchers, History)
                val richSuggestions = remember(queryInput, autocompleteSuggestions, searchHistory) {
                    com.example.data.PivaInstantAutocompleteEngine.buildRichSuggestions(
                        rawInput = queryInput,
                        liveQuerySuggestions = autocompleteSuggestions,
                        recentHistoryQueries = searchHistory.map { it.queryText }
                    )
                }
                PivaRichAutocompleteDropdown(
                    items = richSuggestions,
                    onRunSearch = { q -> onSearchSubmit(q, sectionForLens(activeFocusLens)) },
                    onFillQuery = { q ->
                        onQueryChange(q)
                        onClearAutocomplete()
                    },
                    onOpenDirectSite = { title, url, domain ->
                        onClearAutocomplete()
                        onOpenFullBrowser(title, url, domain)
                    },
                    onSelectVertical = { vertical ->
                        onClearAutocomplete()
                        onSelectVerticalTopic(vertical)
                    }
                )

                if (!voiceStatusHint.isNullOrBlank()) {
                    Text(
                        text = voiceStatusHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // 1B. Arc-Style Categorized Pinned Sites Hub (My Pins, Social Media, Information, News, Finance, Health, Coding, Shopping, Entertainment)
        item(key = "home_arc_quick_pins") {
            val ecoPinsState by PivaBrowserEcosystemStore.state.collectAsState()
            var selectedPinCategory by remember { mutableStateOf(com.example.data.QuickPinCategory.MY_PINS) }
            val quickPins = remember(ecoPinsState.bookmarks, selectedPinCategory) {
                com.example.data.PivaInstantAutocompleteEngine.getQuickPinsForCategory(
                    category = selectedPinCategory,
                    userBookmarks = ecoPinsState.bookmarks,
                    maxPins = 12
                )
            }
            PivaArcQuickPinsGrid(
                pins = quickPins,
                selectedCategory = selectedPinCategory,
                onSelectCategory = { selectedPinCategory = it },
                onOpenPin = { pin -> onOpenFullBrowser(pin.title, pin.url, pin.domain) }
            )
        }

        // 1C. Local-First Quick Vault + One-Tap Encrypted Backup & Live Trending Digest
        item(key = "home_live_trending_and_pins") {
            val ecoVaultState by PivaBrowserEcosystemStore.state.collectAsState()
            val personalVaultState by com.example.data.PivaPersonalizedRankingEngine.state.collectAsState()
            PivaHomeTrendingAndPinsSection(
                bookmarksCount = ecoVaultState.bookmarks.size,
                notesCount = personalVaultState.highlightNotes.size,
                boostedDomainsCount = personalVaultState.domainAffinities.size,
                onOpenEncryptedBackupDialog = { showEncryptedBackupDialog = true },
                onRunSearch = { q -> onSearchSubmit(q, null) },
                onOpenFullBrowser = onOpenFullBrowser
            )
        }

        // 2. Collapsible Power Tools Strip (Privacy Shield, Zero-Log Proof, 24/7 Crawler & Local Index)
        item(key = "home_24x7_crawler_index_card") {
            val totalIndexed = (indexedDocumentCount + cloudSearchDocuments.size).coerceAtLeast(frontierTelemetry.totalIndexedPages)
            val homePrivacyStats by PivaPrivacyTelemetryStore.telemetry.collectAsState()
            val homeEcoState by PivaBrowserEcosystemStore.state.collectAsState()
            val totalShielded = homePrivacyStats.totalBlockedTrackers +
                homePrivacyStats.trackingParamsStripped +
                homeEcoState.shieldStats.adsBlocked +
                homeEcoState.shieldStats.trackersBlocked

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { showPowerToolsPanel = !showPowerToolsPanel },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_power_tools_collapse_pill")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (frontierTelemetry.is24x7AutonomousEnabled) Color(0xFF10B981)
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    )
                            )
                            Text(
                                text = "Shield ($totalShielded blocked) • Index ($totalIndexed pages)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (showPowerToolsPanel) "Hide Tools" else "Crawler & Tools",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(visible = showPowerToolsPanel) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Integrated Native Piva Browser, Shield, AI Research & Site Crawler Actions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onOpenOpenClawAgent,
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                                modifier = Modifier.testTag("home_openclaw_agent_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = PivaIcons.PivaAi,
                                        contentDescription = "Piva AI Research Modes",
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Piva AI Modes",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            Surface(
                                onClick = onOpenFirecrawlStudio,
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                modifier = Modifier.testTag("home_firecrawl_studio_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = PivaIcons.SiteRadar,
                                        contentDescription = "Site Intelligence & Crawler",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Site Crawler",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Surface(
                                onClick = onOpenPrivacyHub,
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("home_privacy_stats_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = PivaIcons.ShieldCheck,
                                        contentDescription = "Privacy shield status",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Shield • $totalShielded",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Surface(
                                onClick = onOpenBrowserWorkspace,
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("home_browser_workspace_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = PivaIcons.TabsStack,
                                        contentDescription = "Browser Tabs & Settings",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Browser Tabs",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                onClick = onOpenZeroLogProof,
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("home_zero_log_proof_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = PivaIcons.VerifiedCheck,
                                        contentDescription = "Open Zero-Log Proof Viewer",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Proof",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_crawler_index_control_card")
                        ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (frontierTelemetry.is24x7AutonomousEnabled) Color(0xFF10B981)
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        )
                                )
                                Text(
                                    text = "24/7 Crawler & Local Index",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = if (frontierTelemetry.is24x7AutonomousEnabled) {
                                    "Polite autonomous indexing active • ${frontierTelemetry.lastCycleCompletedAtLabel}"
                                } else {
                                    "Background crawling paused — toggle to resume"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = frontierTelemetry.is24x7AutonomousEnabled,
                            onCheckedChange = onToggle24x7Crawler,
                            modifier = Modifier.testTag("home_toggle_24x7_crawler_switch")
                        )
                    }

                    // 3-Metric Index Telemetry Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = "$totalIndexed",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Indexed Pages",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = "${frontierTelemetry.frontierQueueSize}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF0EA5E9)
                                )
                                Text(
                                    text = "Queue Frontier",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = "E${selfTrainingState.trainingEpochsCompleted}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF10B981)
                                )
                                Text(
                                    text = "Ranker Epoch",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Global Top-Sites Corpus Strip + 1-Tap Batch Crawl Trigger
                    if (globalCorpusStatus.totalSitesIndexed > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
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
                                        text = "Web Index Ready",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${activeRegionPriority.label} priority • Live web refresh",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onCrawlGlobalBatchNow,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("home_crawl_global_batch_btn")
                                ) {
                                    Text("Crawl Batch", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    // 1-Tap Crawler Starter Packs (Tech, News, Research)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "1-Tap Index Starter Packs",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PivaCrawlerStarterPack.entries.forEach { pack ->
                                val accent = Color(pack.accentColorHex)
                                OutlinedButton(
                                    onClick = { onLaunchStarterPack(pack) },
                                    enabled = !isCrawlingUrl,
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("home_starter_pack_${pack.id}")
                                ) {
                                    Icon(
                                        imageVector = pack.iconVector(),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = pack.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                }
                            }
                        }
                    }

                    // Inline Direct Crawl URL / Topic Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = quickCrawlInput,
                            onValueChange = { quickCrawlInput = it },
                            placeholder = {
                                Text(
                                    text = "Crawl https://… or topic to index",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_quick_crawl_input")
                        )
                        Button(
                            onClick = {
                                val target = quickCrawlInput.trim()
                                if (target.isNotEmpty()) {
                                    onCrawlUrl(target)
                                    quickCrawlInput = ""
                                } else {
                                    onOpenIndexInspector()
                                }
                            },
                            enabled = !isCrawlingUrl,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("home_quick_crawl_button")
                        ) {
                            Text(
                                text = if (isCrawlingUrl) "Crawling…" else "Crawl",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!crawlerFeedback.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = crawlerFeedback,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenIndexInspector,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_open_index_inspector_button")
                        ) {
                            Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Inspect Index", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenCrawlerAdmin,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_open_crawler_console_button")
                        ) {
                            Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("24/7 Console", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onOpenBackendConsole,
                            modifier = Modifier.testTag("home_open_index_engine_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nodes & Weights", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
                    }
                }
            }
        }

        // 3. Compact Recent Searches (only shown when non-empty)
        if (searchHistory.isNotEmpty()) {
            item(key = "home_recent_searches_card") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_search_history_card")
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = onClearSearchHistory,
                                modifier = Modifier.testTag("clear_search_history_button")
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        searchHistory.take(5).forEach { historyItem ->
                            Surface(
                                onClick = { onSearchSubmit(historyItem.queryText, sectionForLens(activeFocusLens)) },
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_item_${historyItem.normalizedQuery.replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = historyItem.queryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onDeleteSearchHistoryItem(historyItem.normalizedQuery) },
                                        modifier = Modifier.testTag("delete_history_item_${historyItem.normalizedQuery.replace(" ", "_")}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove query from history",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
