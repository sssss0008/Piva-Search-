package com.example.ui

import com.example.ui.icons.PivaIcons
import android.annotation.SuppressLint
import android.speech.tts.TextToSpeech
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DictionaryEntryResult
import com.example.data.DomainRankingRule
import com.example.data.DomainRuleAction
import com.example.data.LiveMarketPulse
import com.example.data.LiveSiteInspectionReport
import com.example.data.OfflineArticleSnapshot
import com.example.data.PivaCompetitorFeaturesEngine
import com.example.data.PivaPowerSuite120Engine
import com.example.data.ResearchSpace
import com.example.data.RssFeedSource
import com.example.data.RssNewsArticle
import com.example.data.SpeedDialTile
import kotlinx.coroutines.launch
import java.util.Locale

enum class SuperHubTab(val label: String) {
    DISCOVER_RSS("Discover & RSS"),
    SPLIT_BROWSER("Split Browser"),
    SPACES("Spaces"),
    READING_LIST("Offline Read"),
    DOMAIN_RULES("Domain Rules"),
    DEVTOOLS_QR("DevTools & QR"),
    MARKETS_DICT("Markets & Dict")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaCompetitorSuperHubDialog(
    initialTab: SuperHubTab = SuperHubTab.DISCOVER_RSS,
    domainRules: List<DomainRankingRule>,
    researchSpaces: List<ResearchSpace>,
    offlineReadingList: List<OfflineArticleSnapshot>,
    customRssFeeds: List<RssFeedSource>,
    onUpsertDomainRule: (String, DomainRuleAction) -> Unit,
    onRemoveDomainRule: (String) -> Unit,
    onCreateResearchSpace: (String, String) -> Unit,
    onDeleteResearchSpace: (String) -> Unit,
    onAddItemToResearchSpace: (String, String, String, String, String) -> Unit,
    onRemoveItemFromSpace: (String, String) -> Unit,
    onSaveUrlOffline: (String, String, String) -> Unit,
    onToggleOfflineRead: (String) -> Unit,
    onDeleteOfflineArticle: (String) -> Unit,
    onAddCustomRssFeed: (String, String, String) -> Unit,
    onOpenUrlInReader: (String, String, String) -> Unit,
    onLaunchAiPrompt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val clipboard = LocalClipboardManager.current
    var statusBanner by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("competitor_super_hub_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF0EA5E9).copy(alpha = 0.16f),
                                    Color(0xFF8B5CF6).copy(alpha = 0.14f),
                                    Color(0xFF10B981).copy(alpha = 0.12f)
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Piva Super-Hub • All-in-One Browser & Research Suite",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Live RSS • Split-Screen Web • Spaces • Offline Reader • Kagi Rules • DevTools • Markets",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_super_hub_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Super-Hub")
                        }
                    }
                }

                // Scrollable 7-Tab Bar
                ScrollableTabRow(
                    selectedTabIndex = activeTab.ordinal,
                    edgePadding = 8.dp
                ) {
                    SuperHubTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            SuperHubTab.DISCOVER_RSS -> Icons.Default.Newspaper
                            SuperHubTab.SPLIT_BROWSER -> Icons.Default.ViewAgenda
                            SuperHubTab.SPACES -> Icons.Default.FolderSpecial
                            SuperHubTab.READING_LIST -> Icons.AutoMirrored.Filled.MenuBook
                            SuperHubTab.DOMAIN_RULES -> Icons.Default.Tune
                            SuperHubTab.DEVTOOLS_QR -> Icons.Default.Security
                            SuperHubTab.MARKETS_DICT -> Icons.Default.ShowChart
                        }
                        Tab(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            modifier = Modifier.testTag("super_hub_tab_${tab.name.lowercase()}"),
                            text = { Text(tab.label, maxLines = 1) },
                            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                AnimatedVisibility(visible = statusBanner != null) {
                    statusBanner?.let { msg ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(msg, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { statusBanner = null }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        SuperHubTab.DISCOVER_RSS -> DiscoverRssTab(
                            customRssFeeds = customRssFeeds,
                            spaces = researchSpaces,
                            onAddCustomRssFeed = { name, url, cat ->
                                onAddCustomRssFeed(name, url, cat)
                                statusBanner = "Subscribed to RSS feed: $name"
                            },
                            onOpenUrlInReader = onOpenUrlInReader,
                            onSaveOffline = { title, url, summary ->
                                onSaveUrlOffline(url, title, summary)
                                statusBanner = "Saved '$title' to Offline Reading List"
                            },
                            onSaveToFirstSpace = { title, url, summary ->
                                val target = researchSpaces.firstOrNull()?.id ?: "space_general"
                                onAddItemToResearchSpace(target, title, url, summary, "From Live Discover RSS")
                                statusBanner = "Saved to Research Space"
                            },
                            onAskAi = onLaunchAiPrompt
                        )

                        SuperHubTab.SPLIT_BROWSER -> SplitScreenBrowserTab()

                        SuperHubTab.SPACES -> ResearchSpacesTab(
                            spaces = researchSpaces,
                            onCreateSpace = { n, d ->
                                onCreateResearchSpace(n, d)
                                statusBanner = "Created Research Space '$n'"
                            },
                            onDeleteSpace = onDeleteResearchSpace,
                            onAddItem = onAddItemToResearchSpace,
                            onRemoveItem = onRemoveItemFromSpace,
                            onOpenUrlInReader = onOpenUrlInReader,
                            onCopyMarkdown = { md ->
                                clipboard.setText(AnnotatedString(md))
                                statusBanner = "Copied Space as Markdown to clipboard"
                            },
                            onAskAi = onLaunchAiPrompt
                        )

                        SuperHubTab.READING_LIST -> OfflineReadingListTab(
                            articles = offlineReadingList,
                            onSaveUrlOffline = { url ->
                                onSaveUrlOffline(url, "", "")
                                statusBanner = "Downloading clean offline snapshot for $url..."
                            },
                            onToggleRead = onToggleOfflineRead,
                            onDelete = onDeleteOfflineArticle,
                            onOpenUrlInReader = onOpenUrlInReader
                        )

                        SuperHubTab.DOMAIN_RULES -> DomainRulesTab(
                            rules = domainRules,
                            onUpsertRule = { d, a ->
                                onUpsertDomainRule(d, a)
                                statusBanner = "Updated domain rule: $d → ${a.label}"
                            },
                            onRemoveRule = { d ->
                                onRemoveDomainRule(d)
                                statusBanner = "Removed rule for $d"
                            }
                        )

                        SuperHubTab.DEVTOOLS_QR -> LiveDevToolsAndQrTab(
                            onCopyText = { label, text ->
                                clipboard.setText(AnnotatedString(text))
                                statusBanner = "Copied $label"
                            },
                            onOpenUrlInReader = onOpenUrlInReader
                        )

                        SuperHubTab.MARKETS_DICT -> MarketsDictionaryTranslateTab(
                            onLaunchAiPrompt = onLaunchAiPrompt
                        )
                    }
                }
            }
        }
    }
}

// ==================== TAB 0: DISCOVER & LIVE RSS READER ====================

@Composable
private fun DiscoverRssTab(
    customRssFeeds: List<RssFeedSource>,
    spaces: List<ResearchSpace>,
    onAddCustomRssFeed: (String, String, String) -> Unit,
    onOpenUrlInReader: (String, String, String) -> Unit,
    onSaveOffline: (String, String, String) -> Unit,
    onSaveToFirstSpace: (String, String, String) -> Unit,
    onAskAi: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val allFeeds = remember(customRssFeeds) { PivaCompetitorFeaturesEngine.defaultRssFeeds + customRssFeeds }
    val categories = listOf("All", "World", "Tech", "Science", "Nepal", "Finance", "Coding", "Custom")
    var selectedCategory by remember { mutableStateOf("All") }
    var articles by remember { mutableStateOf<List<RssNewsArticle>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var showAddFeed by remember { mutableStateOf(false) }
    var newFeedName by remember { mutableStateOf("") }
    var newFeedUrl by remember { mutableStateOf("") }

    LaunchedEffect(selectedCategory, allFeeds.size) {
        isLoading = true
        articles = PivaCompetitorFeaturesEngine.fetchLiveRssDiscoverFeed(allFeeds, selectedCategory)
        isLoading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
            AssistChip(
                onClick = { showAddFeed = !showAddFeed },
                label = { Text("+ Custom RSS") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            IconButton(
                onClick = {
                    scope.launch {
                        isLoading = true
                        articles = PivaCompetitorFeaturesEngine.fetchLiveRssDiscoverFeed(allFeeds, selectedCategory)
                        isLoading = false
                    }
                }
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh RSS Feed")
            }
        }

        AnimatedVisibility(visible = showAddFeed) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Subscribe to Any Custom RSS / Atom Feed URL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = newFeedName,
                        onValueChange = { newFeedName = it },
                        label = { Text("Feed Name (e.g. TechCrunch / My Blog)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newFeedUrl,
                        onValueChange = { newFeedUrl = it },
                        label = { Text("RSS / Atom Feed URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (newFeedUrl.isNotBlank()) {
                                onAddCustomRssFeed(
                                    newFeedName.ifBlank { PivaCompetitorFeaturesEngine.normalizeDomain(newFeedUrl) },
                                    newFeedUrl.trim(),
                                    "Custom"
                                )
                                newFeedName = ""
                                newFeedUrl = ""
                                showAddFeed = false
                            }
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Subscribe & Fetch Live")
                    }
                }
            }
        }

        if (isLoading && articles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator()
                    Text("Fetching live RSS & Atom feeds across the web...", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else if (articles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("No live headlines received for '$selectedCategory'. Check internet connection or tap Refresh.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(articles, key = { it.url }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrlInReader(item.title, item.url, item.sourceName) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PivaBrandLogoBadge(domain = item.sourceDomain, brandName = item.sourceName, size = 24.dp)
                                Text(
                                    text = "${item.sourceName} • ${item.category}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.publishedLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (item.summary.isNotBlank()) {
                                Text(
                                    text = item.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AssistChip(
                                    onClick = { onOpenUrlInReader(item.title, item.url, item.sourceName) },
                                    label = { Text("Read") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(14.dp)) }
                                )
                                AssistChip(
                                    onClick = { onSaveOffline(item.title, item.url, item.summary) },
                                    label = { Text("Save Offline") },
                                    leadingIcon = { Icon(Icons.Default.BookmarkAdded, null, Modifier.size(14.dp)) }
                                )
                                AssistChip(
                                    onClick = { onSaveToFirstSpace(item.title, item.url, item.summary) },
                                    label = { Text("+ ${spaces.firstOrNull()?.name?.take(12) ?: "Space"}") },
                                    leadingIcon = { Icon(Icons.Default.FolderSpecial, null, Modifier.size(14.dp)) }
                                )
                                AssistChip(
                                    onClick = { onAskAi("Summarize and explain the context of this live news story: \"${item.title}\" (${item.url}). Summary: ${item.summary}") },
                                    label = { Text("Ask AI") },
                                    leadingIcon = { Icon(PivaIcons.PivaAi, null, Modifier.size(14.dp)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 1: ARC / VIVALDI SPLIT-SCREEN DUAL BROWSER ====================

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SplitScreenBrowserTab() {
    var leftUrlInput by remember { mutableStateOf("https://en.wikipedia.org/wiki/Nepal") }
    var rightUrlInput by remember { mutableStateOf("https://www.openstreetmap.org") }
    var leftActiveUrl by remember { mutableStateOf("https://en.wikipedia.org/wiki/Nepal") }
    var rightActiveUrl by remember { mutableStateOf("https://www.openstreetmap.org") }
    var reloadTick by remember { mutableIntStateOf(0) }

    val presets = listOf(
        Triple("Wiki + OSM Map", "https://en.wikipedia.org/wiki/Kathmandu", "https://www.openstreetmap.org"),
        Triple("GitHub + MDN", "https://github.com/trending", "https://developer.mozilla.org"),
        Triple("BBC + arXiv", "https://www.bbc.com/news", "https://arxiv.org"),
        Triple("DuckDuckGo + Brave", "https://duckduckgo.com", "https://search.brave.com")
    )

    fun normalizeUrl(raw: String): String {
        val t = raw.trim()
        return when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains(".") && !t.contains(" ") -> "https://$t"
            else -> "https://en.wikipedia.org/w/index.php?search=${java.net.URLEncoder.encode(t, "UTF-8")}"
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Preset bar + Swap + Reload
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { (label, u1, u2) ->
                AssistChip(
                    onClick = {
                        leftUrlInput = u1; rightUrlInput = u2
                        leftActiveUrl = u1; rightActiveUrl = u2
                    },
                    label = { Text(label) }
                )
            }
            FilledTonalButton(
                onClick = {
                    val tmp = leftActiveUrl
                    leftActiveUrl = rightActiveUrl
                    rightActiveUrl = tmp
                    leftUrlInput = leftActiveUrl
                    rightUrlInput = rightActiveUrl
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Swap panes", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Swap")
            }
            IconButton(onClick = { reloadTick++ }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload split panes")
            }
        }

        // Responsive Split-Screen: Side-by-side on wide screens (>= 640dp), stacked on phones
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val sideBySide = maxWidth >= 640.dp
            if (sideBySide) {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitWebPane(
                        paneLabel = "Pane A",
                        urlInput = leftUrlInput,
                        activeUrl = leftActiveUrl,
                        reloadTick = reloadTick,
                        onInputChange = { leftUrlInput = it },
                        onGo = { leftActiveUrl = normalizeUrl(leftUrlInput) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    SplitWebPane(
                        paneLabel = "Pane B",
                        urlInput = rightUrlInput,
                        activeUrl = rightActiveUrl,
                        reloadTick = reloadTick,
                        onInputChange = { rightUrlInput = it },
                        onGo = { rightActiveUrl = normalizeUrl(rightUrlInput) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitWebPane(
                        paneLabel = "Top Pane",
                        urlInput = leftUrlInput,
                        activeUrl = leftActiveUrl,
                        reloadTick = reloadTick,
                        onInputChange = { leftUrlInput = it },
                        onGo = { leftActiveUrl = normalizeUrl(leftUrlInput) },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                    SplitWebPane(
                        paneLabel = "Bottom Pane",
                        urlInput = rightUrlInput,
                        activeUrl = rightActiveUrl,
                        reloadTick = reloadTick,
                        onInputChange = { rightUrlInput = it },
                        onGo = { rightActiveUrl = normalizeUrl(rightUrlInput) },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SplitWebPane(
    paneLabel: String,
    urlInput: String,
    activeUrl: String,
    reloadTick: Int,
    onInputChange: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var renderCrashed by remember { mutableStateOf(false) }
    var paneKey by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = onInputChange,
                singleLine = true,
                placeholder = { Text("$paneLabel URL...") },
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onGo,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Go")
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val splitCrashTick by SafeWebViewSupport.rendererCrashCountFlow.collectAsState()
            val splitStateVersion by SafeWebViewSupport.rendererStateVersionFlow.collectAsState()
            val splitRendererUnsafe = remember(splitCrashTick, splitStateVersion, renderCrashed) {
                !SafeWebViewSupport.isSecondaryWebViewAllowed() || renderCrashed
            }
            if (splitRendererUnsafe) {
                CrashFreeNativeWebPane(
                    url = activeUrl,
                    title = paneLabel,
                    reloadSignal = reloadTick + paneKey,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val splitCtx = LocalContext.current
                androidx.compose.runtime.DisposableEffect(Unit) {
                    SafeWebViewSupport.onLiveBrowserOpened(splitCtx)
                    onDispose { SafeWebViewSupport.onLiveBrowserClosed() }
                }
                androidx.compose.runtime.key(paneKey, reloadTick) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            runCatching {
                                WebView(ctx).apply {
                                    SafeWebViewSupport.configureSafeWebView(this, enableZoomControls = true)
                                    webViewClient = SafeWebViewSupport.createCrashSafeClient(
                                        onRendererProcessGone = { renderCrashed = true }
                                    )
                                    SafeWebViewSupport.loadUrlIfChanged(this, activeUrl)
                                }
                            }.getOrElse {
                                renderCrashed = true
                                android.view.View(ctx)
                            }
                        },
                        update = { view ->
                            (view as? WebView)?.let { SafeWebViewSupport.loadUrlIfChanged(it, activeUrl) }
                        },
                        onRelease = { view ->
                            (view as? WebView)?.let {
                                SafeWebViewSupport.destroySafely(it, rendererAlreadyGone = SafeWebViewSupport.isWebViewRendererUnsafe() || renderCrashed)
                            }
                        }
                    )
                }
            }
        }
    }
}

// ==================== TAB 2: PERPLEXITY RESEARCH SPACES ====================

@Composable
private fun ResearchSpacesTab(
    spaces: List<ResearchSpace>,
    onCreateSpace: (String, String) -> Unit,
    onDeleteSpace: (String) -> Unit,
    onAddItem: (String, String, String, String, String) -> Unit,
    onRemoveItem: (String, String) -> Unit,
    onOpenUrlInReader: (String, String, String) -> Unit,
    onCopyMarkdown: (String) -> Unit,
    onAskAi: (String) -> Unit
) {
    var selectedSpaceId by remember(spaces) { mutableStateOf(spaces.firstOrNull()?.id ?: "") }
    val activeSpace = spaces.firstOrNull { it.id == selectedSpaceId } ?: spaces.firstOrNull()

    var newSpaceName by remember { mutableStateOf("") }
    var newSpaceDesc by remember { mutableStateOf("") }
    var showCreateSpace by remember { mutableStateOf(false) }

    var itemTitle by remember { mutableStateOf("") }
    var itemUrl by remember { mutableStateOf("") }
    var itemNote by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                spaces.forEach { sp ->
                    FilterChip(
                        selected = activeSpace?.id == sp.id,
                        onClick = { selectedSpaceId = sp.id },
                        label = { Text("${sp.name} (${sp.items.size})") }
                    )
                }
                AssistChip(
                    onClick = { showCreateSpace = !showCreateSpace },
                    label = { Text("+ New Space") },
                    leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) }
                )
            }
        }

        if (showCreateSpace) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Create Research Space", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = newSpaceName,
                            onValueChange = { newSpaceName = it },
                            label = { Text("Space Name (e.g. AI Papers, Nepal Trip)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newSpaceDesc,
                            onValueChange = { newSpaceDesc = it },
                            label = { Text("Goal / Topic Description") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (newSpaceName.isNotBlank()) {
                                    onCreateSpace(newSpaceName.trim(), newSpaceDesc.trim())
                                    newSpaceName = ""
                                    newSpaceDesc = ""
                                    showCreateSpace = false
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Create Space")
                        }
                    }
                }
            }
        }

        if (activeSpace != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeSpace.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                if (activeSpace.description.isNotBlank()) {
                                    Text(activeSpace.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (spaces.size > 1) {
                                IconButton(onClick = { onDeleteSpace(activeSpace.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Space")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val md = PivaCompetitorFeaturesEngine.exportSpaceToMarkdown(activeSpace)
                                    onAskAi("Synthesize an executive research brief from my Space '${activeSpace.name}':\n\n$md")
                                }
                            ) {
                                Icon(PivaIcons.PivaAi, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ask AI Across Space")
                            }
                            OutlinedButton(
                                onClick = {
                                    onCopyMarkdown(PivaCompetitorFeaturesEngine.exportSpaceToMarkdown(activeSpace))
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export Markdown")
                            }
                        }
                    }
                }
            }

            // Quick Add Link / Note to Active Space
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Add Link or Research Note", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = itemTitle,
                            onValueChange = { itemTitle = it },
                            label = { Text("Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = itemUrl,
                            onValueChange = { itemUrl = it },
                            label = { Text("URL (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = itemNote,
                            onValueChange = { itemNote = it },
                            label = { Text("Research Note / Key Takeaway") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (itemTitle.isNotBlank() || itemNote.isNotBlank()) {
                                    onAddItem(
                                        activeSpace.id,
                                        itemTitle.ifBlank { "Research Note" },
                                        itemUrl.ifBlank { "https://piva.search" },
                                        itemNote,
                                        itemNote
                                    )
                                    itemTitle = ""
                                    itemUrl = ""
                                    itemNote = ""
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Save to '${activeSpace.name}'")
                        }
                    }
                }
            }

            if (activeSpace.items.isEmpty()) {
                item {
                    Text(
                        text = "No saved pages yet. Save results from Search, Live RSS, or add notes above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                items(activeSpace.items, key = { it.id }) { saved ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(saved.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onRemoveItem(activeSpace.id, saved.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove item", modifier = Modifier.size(18.dp))
                                }
                            }
                            if (saved.url.startsWith("http")) {
                                Text(
                                    text = saved.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onOpenUrlInReader(saved.title, saved.url, activeSpace.name) }
                                )
                            }
                            if (saved.note.isNotBlank()) {
                                Text(saved.note, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 3: POCKET / SAFARI OFFLINE READING LIST ====================

@Composable
private fun OfflineReadingListTab(
    articles: List<OfflineArticleSnapshot>,
    onSaveUrlOffline: (String) -> Unit,
    onToggleRead: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpenUrlInReader: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    var urlInput by remember { mutableStateOf("") }
    var expandedArticle by remember { mutableStateOf<OfflineArticleSnapshot?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
            }
        }
        engine
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { tts.stop(); tts.shutdown() }
        }
    }

    if (expandedArticle != null) {
        val art = expandedArticle!!
        Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { tts.stop(); isSpeaking = false; expandedArticle = null }) {
                    Text("← All Saved Articles")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = {
                            if (isSpeaking) {
                                tts.stop()
                                isSpeaking = false
                            } else {
                                tts.speak(art.fullText.take(3500), TextToSpeech.QUEUE_FLUSH, null, "piva_offline_tts")
                                isSpeaking = true
                            }
                        }
                    ) {
                        Icon(if (isSpeaking) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isSpeaking) "Stop Audio" else "Listen (TTS)")
                    }
                }
            }
            Text(art.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text("${art.domain} • ${art.wordCount} words • Saved 100% Offline", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            HorizontalDivider()
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(art.fullText, style = MaterialTheme.typography.bodyMedium, lineHeight = 23.sp)
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Save Any Web Page for 100% Offline Reading", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Paste article URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (urlInput.isNotBlank()) {
                                onSaveUrlOffline(urlInput.trim())
                                urlInput = ""
                            }
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.BookmarkAdded, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download Offline Snapshot")
                    }
                }
            }
        }

        if (articles.isEmpty()) {
            item {
                Text(
                    "Your Offline Reading List is empty. Save articles from Search Results, Discover RSS, or paste a URL above to read without internet!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            }
        } else {
            items(articles, key = { it.id }) { art ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (art.isRead) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth().clickable { expandedArticle = art }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PivaBrandLogoBadge(domain = art.domain, brandName = art.domain, size = 22.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(art.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2)
                            IconButton(onClick = { onToggleRead(art.id) }) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Mark read",
                                    tint = if (art.isRead) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDelete(art.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete article")
                            }
                        }
                        Text("${art.domain} • ${art.wordCount} words • ${if (art.isRead) "Read" else "Unread"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(art.summary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { expandedArticle = art }, label = { Text("Read Offline") })
                            AssistChip(onClick = { onOpenUrlInReader(art.title, art.url, "Offline List") }, label = { Text("Open Live") })
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 4: KAGI-STYLE DOMAIN RANKING RULES ====================

@Composable
private fun DomainRulesTab(
    rules: List<DomainRankingRule>,
    onUpsertRule: (String, DomainRuleAction) -> Unit,
    onRemoveRule: (String) -> Unit
) {
    var domainInput by remember { mutableStateOf("") }
    var selectedAction by remember { mutableStateOf(DomainRuleAction.BOOSTED) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Kagi-Style Personalized Domain Ranking Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Pin your favorite trusted sites to the top, boost or demote domains, or permanently block spam/clickbait domains from Piva Search.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        label = { Text("Domain (e.g. wikipedia.org, reddit.com, spam.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DomainRuleAction.entries.forEach { act ->
                            FilterChip(
                                selected = selectedAction == act,
                                onClick = { selectedAction = act },
                                label = { Text(act.label) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (domainInput.isNotBlank()) {
                                onUpsertRule(domainInput.trim(), selectedAction)
                                domainInput = ""
                            }
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Apply Domain Rule Globally")
                    }
                }
            }
        }

        items(rules, key = { it.domain }) { rule ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PivaBrandLogoBadge(domain = rule.domain, brandName = rule.domain, size = 28.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.domain, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            rule.action.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(rule.action.badgeHex)
                        )
                    }
                    IconButton(onClick = { onRemoveRule(rule.domain) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove domain rule")
                    }
                }
            }
        }
    }
}

// ==================== TAB 5: LIVE DEVTOOLS, SECURITY HEADERS & VISUAL QR ====================

@Composable
private fun LiveDevToolsAndQrTab(
    onCopyText: (String, String) -> Unit,
    onOpenUrlInReader: (String, String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var targetUrl by remember { mutableStateOf("https://en.wikipedia.org") }
    var isInspecting by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<LiveSiteInspectionReport?>(null) }
    var qrPayload by remember { mutableStateOf("https://en.wikipedia.org") }
    val qrMatrix = remember(qrPayload) { PivaCompetitorFeaturesEngine.generateQrVisualMatrix(qrPayload) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live HTTP / TLS Security Headers & SEO DevTools Inspector", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    OutlinedTextField(
                        value = targetUrl,
                        onValueChange = { targetUrl = it },
                        label = { Text("Enter any website URL to inspect live") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (targetUrl.isNotBlank()) {
                                    qrPayload = targetUrl.trim()
                                    scope.launch {
                                        isInspecting = true
                                        report = PivaCompetitorFeaturesEngine.inspectLiveWebsite(targetUrl)
                                        isInspecting = false
                                    }
                                }
                            },
                            enabled = !isInspecting,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            if (isInspecting) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Security, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run Live Audit")
                            }
                        }
                        OutlinedButton(
                            onClick = { onOpenUrlInReader(targetUrl, targetUrl, "DevTools") },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Open Page")
                        }
                    }
                }
            }
        }

        report?.let { r ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (r.errorMessage != null) {
                            Text("Connection Error: ${r.errorMessage}", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.pageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    Text("HTTP ${r.statusCode} • ${r.protocol} • ${r.latencyMs} ms • ${r.contentLengthBytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (r.securityScore >= 70) Color(0xFF10B981) else Color(0xFFF59E0B)
                                ) {
                                    Text(
                                        text = r.securityGrade,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            HorizontalDivider()
                            Text("Security Header Audit (${r.securityScore}/100)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            r.securityChecks.forEach { (checkName, passed) ->
                                Text(
                                    text = "${if (passed) "✓ PASS" else "✗ MISSING"} — $checkName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (passed) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                                )
                            }
                            if (r.metaDescription.isNotBlank()) {
                                Text("Meta Description: ${r.metaDescription}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("Server: ${r.serverHeader} • Outbound Links Found: ${r.extractedLinksCount}", style = MaterialTheme.typography.labelSmall)
                            if (r.headings.isNotEmpty()) {
                                Text("Headings Outline:\n${r.headings.take(6).joinToString("\n")}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                            }
                            OutlinedButton(
                                onClick = {
                                    val headerDump = r.responseHeaders.joinToString("\n") { "${it.first}: ${it.second}" }
                                    onCopyText("HTTP Headers", headerDump)
                                }
                            ) {
                                Text("Copy All ${r.responseHeaders.size} Response Headers")
                            }
                        }
                    }
                }
            }
        }

        // Visual QR Code Generator Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.QrCode2, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Instant Visual QR Code Matrix", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = qrPayload,
                        onValueChange = { qrPayload = it },
                        label = { Text("URL, Text, or Wi-Fi string for QR") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(180.dp).padding(4.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                            val n = qrMatrix.size
                            val cell = size.width / n
                            for (r in 0 until n) {
                                for (c in 0 until n) {
                                    if (qrMatrix[r][c]) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(c * cell, r * cell),
                                            size = Size(cell, cell)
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

// ==================== TAB 6: LIVE MARKETS, DICTIONARY & TRANSLATOR ====================

@Composable
private fun MarketsDictionaryTranslateTab(
    onLaunchAiPrompt: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var marketPulse by remember { mutableStateOf<LiveMarketPulse?>(null) }
    var isLoadingMarkets by remember { mutableStateOf(false) }

    var dictQuery by remember { mutableStateOf("serendipity") }
    var dictResult by remember { mutableStateOf<DictionaryEntryResult?>(null) }
    var isLookingUpDict by remember { mutableStateOf(false) }

    var translateText by remember { mutableStateOf("Knowledge and privacy belong to everyone.") }
    var targetLang by remember { mutableStateOf("Nepali") }
    val langs = listOf("Nepali", "Hindi", "Spanish", "French", "German", "Japanese", "Korean", "Chinese", "Arabic", "Portuguese")

    LaunchedEffect(Unit) {
        isLoadingMarkets = true
        marketPulse = PivaCompetitorFeaturesEngine.fetchLiveMarketPulse()
        isLoadingMarkets = false
        dictResult = PivaCompetitorFeaturesEngine.lookupLiveDictionary(dictQuery)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Dictionary & Thesaurus
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live English Dictionary & Thesaurus", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = dictQuery,
                            onValueChange = { dictQuery = it },
                            label = { Text("Enter any English word") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    isLookingUpDict = true
                                    dictResult = PivaCompetitorFeaturesEngine.lookupLiveDictionary(dictQuery)
                                    isLookingUpDict = false
                                }
                            },
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text(if (isLookingUpDict) "..." else "Define")
                        }
                    }
                    dictResult?.let { d ->
                        Text("${d.word} ${d.phonetic} • ${d.partOfSpeech}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        d.definitions.forEachIndexed { idx, def ->
                            Text("${idx + 1}. $def", style = MaterialTheme.typography.bodySmall)
                        }
                        if (d.example.isNotBlank()) {
                            Text("Example: \"${d.example}\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (d.synonyms.isNotEmpty()) {
                            Text("Synonyms: ${d.synonyms.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 2. Live AI Multi-Language Translator
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Translate, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Live Multi-Language Translator (Piva AI)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedTextField(
                        value = translateText,
                        onValueChange = { translateText = it },
                        label = { Text("Text to translate") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        langs.forEach { lang ->
                            FilterChip(
                                selected = targetLang == lang,
                                onClick = { targetLang = lang },
                                label = { Text(lang) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onLaunchAiPrompt("Translate the following text accurately into $targetLang, include romanized pronunciation if applicable, and provide a brief nuance note:\n\n\"$translateText\"")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(PivaIcons.PivaAi, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Translate Live to $targetLang")
                    }
                }
            }
        }

        // 3. Live Crypto & Global Forex Pulse
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (marketPulse?.isLiveNetwork == true) "Live Global Crypto & Forex Rates" else "Global Crypto & Forex Reference",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    isLoadingMarkets = true
                                    marketPulse = PivaCompetitorFeaturesEngine.fetchLiveMarketPulse()
                                    isLoadingMarkets = false
                                }
                            }
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh live markets")
                        }
                    }
                    if (isLoadingMarkets) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        marketPulse?.let { pulse ->
                            if (pulse.cryptoQuotes.isNotEmpty()) {
                                pulse.cryptoQuotes.forEach { q ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${q.name} (${q.symbol})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("$${String.format(Locale.US, "%,.2f", q.priceUsd)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                            Text(
                                                "${if (q.change24hPct >= 0) "+" else ""}${String.format(Locale.US, "%.2f", q.change24hPct)}%",
                                                color = if (q.change24hPct >= 0) Color(0xFF10B981) else Color(0xFFEF4444),
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider()
                            }
                            Text("1 USD Live Exchange Cross-Rates:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            val fxPairs = pulse.forexPerUsd.entries.joinToString("  •  ") { (code, rate) ->
                                "$code ${String.format(Locale.US, "%.2f", rate)}"
                            }
                            Text(fxPairs, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

// ==================== OPERA / VIVALDI CUSTOM SPEED DIAL HOME GRID ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaSpeedDialHomeCard(
    tiles: List<SpeedDialTile>,
    onOpenTile: (SpeedDialTile) -> Unit,
    onAddTile: (String, String) -> Unit,
    onRemoveTile: (String) -> Unit,
    onOpenSuperHub: (SuperHubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddForm by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Speed Dial & Super-Hub Shortcuts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                AssistChip(
                    onClick = { showAddForm = !showAddForm },
                    label = { Text(if (showAddForm) "Cancel" else "+ Pin Site") }
                )
            }

            AnimatedVisibility(visible = showAddForm) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Site Name (e.g. Khan Academy)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("Website URL (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (newUrl.isNotBlank()) {
                                onAddTile(newTitle.ifBlank { PivaCompetitorFeaturesEngine.normalizeDomain(newUrl) }, newUrl.trim())
                                newTitle = ""
                                newUrl = ""
                                showAddForm = false
                            }
                        },
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Add to Speed Dial")
                    }
                }
            }

            // Visual Speed Dial Grid
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tiles.forEach { tile ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .clickable { onOpenTile(tile) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PivaBrandLogoBadge(domain = tile.domain, brandName = tile.title, size = 22.dp)
                            Text(tile.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            if (tiles.size > 4) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remove ${tile.title}",
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { onRemoveTile(tile.id) },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // Quick Super-Hub Feature Launch Pills (1-tap jump into every competitor capability)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SuperHubTab.entries.forEach { tab ->
                    FilledTonalButton(
                        onClick = { onOpenSuperHub(tab) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("home_superhub_${tab.name.lowercase()}")
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==================== ARC / RAYCAST UNIVERSAL SPOTLIGHT COMMAND PALETTE ====================

@Composable
fun PivaCommandPaletteDialog(
    onOpenSuperHub: (SuperHubTab) -> Unit,
    onOpenPowerSuite: () -> Unit,
    onRunSearch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase(Locale.US)

    val hubActions = remember {
        SuperHubTab.entries.map { tab ->
            Triple("Super-Hub: ${tab.label}", "Open ${tab.label} module") {
                onDismiss()
                onOpenSuperHub(tab)
            }
        }
    }
    val matchingTools = remember(q) {
        if (q.isBlank()) PivaPowerSuite120Engine.allFeatures.take(10)
        else PivaPowerSuite120Engine.allFeatures.filter {
            it.title.lowercase().contains(q) || it.description.lowercase().contains(q) || (it.bangTrigger?.lowercase()?.contains(q) == true)
        }.take(18)
    }

    Dialog(onDismissRequest = onDismiss) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .height(520.dp)
                .testTag("command_palette_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Spotlight Quick Jump (160+ Tools & Hub)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close Command Palette") }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Jump to Split Browser, RSS, JWT, Periodic Table, !arxiv...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("command_palette_input")
                )
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(hubActions.filter { q.isBlank() || it.first.lowercase().contains(q) }) { (title, sub, action) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            modifier = Modifier.fillMaxWidth().clickable { action() }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    items(matchingTools, key = { it.id }) { tool ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().clickable {
                                onDismiss()
                                if (tool.bangTrigger != null) {
                                    onRunSearch("${tool.bangTrigger} ${tool.sampleInput}")
                                } else {
                                    onOpenPowerSuite()
                                }
                            }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${tool.title} (${tool.category.label})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(tool.description, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
