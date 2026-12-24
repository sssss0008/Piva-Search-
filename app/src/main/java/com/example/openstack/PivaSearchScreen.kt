package com.example.openstack

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import java.util.Locale

@Composable
fun PivaOpenStackSearchDialog(
    onOpenInReaderMode: (title: String, url: String, domain: String) -> Unit,
    onDismiss: () -> Unit
) {
    val vm: SearchViewModel = viewModel(factory = SearchViewModel.Factory())
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PivaSearchScreen(
            viewModel = vm,
            onOpenResultInReader = { item ->
                onDismiss()
                onOpenInReaderMode(item.title, item.url, item.domain)
            },
            onNavigateBack = onDismiss
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivaSearchScreen(
    viewModel: SearchViewModel,
    onOpenResultInReader: (SearchResultItem) -> Unit,
    onNavigateBack: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val queryInput by viewModel.queryInput.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val queryHistory by viewModel.queryHistory.collectAsStateWithLifecycle()
    val backendBaseUrl by viewModel.backendBaseUrl.collectAsStateWithLifecycle()
    val backendHealth by viewModel.backendHealth.collectAsStateWithLifecycle()
    val isCheckingHealth by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
    val crawlFeedback by viewModel.crawlFeedback.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current
    var showServerConfig by remember { mutableStateOf(false) }
    var serverUrlDraft by remember(backendBaseUrl) { mutableStateOf(backendBaseUrl) }
    var crawlUrlDraft by remember { mutableStateOf("") }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                viewModel.submitSearch(spoken)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Piva Hybrid Engine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val isOnline = backendHealth?.status == "ok" || backendHealth?.status == "degraded"
                        Text(
                            text = if (isOnline) {
                                "Typesense + SearXNG Live (${backendHealth?.services?.indexAdapter ?: "typesense"})"
                            } else {
                                "On-Device Fallback • Tap Server to connect Docker"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("openstack_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showServerConfig = !showServerConfig },
                        modifier = Modifier.testTag("openstack_server_config_button")
                    ) {
                        Icon(
                            imageVector = if (showServerConfig) Icons.Default.Close else Icons.Default.Tune,
                            contentDescription = "Configure self-hosted backend"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                // Expandable Self-Hosted Docker Backend & Crawlee Enqueue Panel
                AnimatedVisibility(visible = showServerConfig) {
                    BackendConnectionConfigCard(
                        serverUrlDraft = serverUrlDraft,
                        onServerUrlDraftChange = { serverUrlDraft = it },
                        backendHealth = backendHealth,
                        isCheckingHealth = isCheckingHealth,
                        crawlUrlDraft = crawlUrlDraft,
                        onCrawlUrlDraftChange = { crawlUrlDraft = it },
                        crawlFeedback = crawlFeedback,
                        onSaveAndPing = { viewModel.updateBackendUrl(serverUrlDraft) },
                        onRefreshHealth = { viewModel.refreshBackendHealth() },
                        onSubmitCrawlUrl = {
                            viewModel.submitUrlToCrawler(crawlUrlDraft)
                            crawlUrlDraft = ""
                        }
                    )
                }

                // Top Search Bar with Voice, Clear, and Live Autocomplete Dropdown
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = queryInput,
                        onValueChange = viewModel::onQueryChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("openstack_search_input"),
                        placeholder = { Text("Search Piva Index + Live Web…") },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (queryInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.clearQuery() },
                                        modifier = Modifier.testTag("openstack_clear_query_button")
                                    ) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your Piva Search query")
                                        }
                                        runCatching { voiceLauncher.launch(intent) }
                                    },
                                    modifier = Modifier.testTag("openstack_voice_button")
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = "Voice search")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                viewModel.submitSearch()
                            }
                        )
                    )

                    // Live Autocomplete Dropdown
                    if (suggestions.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                suggestions.take(6).forEachIndexed { idx, suggestion ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                focusManager.clearFocus()
                                                viewModel.submitSearch(suggestion)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (idx < suggestions.take(6).lastIndex) {
                                        HorizontalDivider(thickness = 0.5.dp)
                                    }
                                }
                            }
                        }
                    }

                    // Category Filter Chips (All, News, Images)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchCategory.entries.forEach { cat ->
                            val icon = when (cat) {
                                SearchCategory.ALL -> Icons.Default.Public
                                SearchCategory.NEWS -> Icons.Default.Newspaper
                                SearchCategory.IMAGES -> Icons.Default.Image
                            }
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    focusManager.clearFocus()
                                    viewModel.selectCategory(cat)
                                },
                                label = { Text(cat.label) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("openstack_category_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                // Main Content Area
                when (val state = uiState) {
                    OpenStackSearchUiState.Idle -> {
                        IdleHistoryView(
                            history = queryHistory,
                            onSelectQuery = {
                                focusManager.clearFocus()
                                viewModel.submitSearch(it)
                            },
                            onRemoveQuery = viewModel::removeHistoryItem,
                            onClearAll = viewModel::clearHistory
                        )
                    }

                    is OpenStackSearchUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Querying Typesense + SearXNG for \"${state.query}\"…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is OpenStackSearchUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Button(onClick = { viewModel.submitSearch(state.query) }) {
                                    Text("Retry Search")
                                }
                            }
                        }
                    }

                    is OpenStackSearchUiState.Success -> {
                        val response = state.response
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "stats_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${response.results.size} shown • ${response.latencyMs}ms",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val modeTag = when {
                                        response.servedFromOfflineCache -> "Offline Cache"
                                        response.servedFromOnDeviceFallback -> "On-Device + Live Fallback"
                                        response.flywheelQueued > 0 -> "+${response.flywheelQueued} queued to Crawlee"
                                        else -> "Index: ${response.pivaIndexHits} • Live: ${response.liveWebHits}"
                                    }
                                    Text(
                                        text = modeTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (response.results.isEmpty()) {
                                item(key = "empty_results") {
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Text(
                                            text = "No results found for \"${response.query}\". Try another keyword or switch category.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(18.dp)
                                        )
                                    }
                                }
                            } else {
                                items(
                                    items = response.results,
                                    key = { "${it.id}_${it.url}" }
                                ) { item ->
                                    OpenStackSearchResultCard(
                                        item = item,
                                        query = response.query,
                                        onClick = { onOpenResultInReader(item) }
                                    )
                                }

                                if (state.hasMorePages) {
                                    item(key = "pagination_footer") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            OutlinedButton(
                                                onClick = { viewModel.loadNextPage() },
                                                enabled = !state.isLoadingMore,
                                                modifier = Modifier.testTag("openstack_load_more_button")
                                            ) {
                                                if (state.isLoadingMore) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                }
                                                Text("Load More Results")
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
}

@Composable
private fun OpenStackSearchResultCard(
    item: SearchResultItem,
    query: String,
    onClick: () -> Unit
) {
    val isPivaIndex = item.source.equals("Piva Index", ignoreCase = true)
    val badgeColor = if (isPivaIndex) Color(0xFF10B981) else Color(0xFF0284C7)

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("openstack_result_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.faviconUrl.isNotBlank()) {
                            AsyncImage(
                                model = item.faviconUrl,
                                contentDescription = "${item.domain} favicon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = item.toDisplayBreadcrumb(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = item.source,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = highlightQueryTerms(item.title, query),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (item.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }

            if (item.snippet.isNotBlank()) {
                Text(
                    text = item.snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun IdleHistoryView(
    history: List<String>,
    onSelectQuery: (String) -> Unit,
    onRemoveQuery: (String) -> Unit,
    onClearAll: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent & Starter Queries",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Clear")
                    }
                }
            }
        }

        items(history, key = { it }) { item ->
            Surface(
                onClick = { onSelectQuery(item) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onRemoveQuery(item) }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove $item from history",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackendConnectionConfigCard(
    serverUrlDraft: String,
    onServerUrlDraftChange: (String) -> Unit,
    backendHealth: BackendHealthResponse?,
    isCheckingHealth: Boolean,
    crawlUrlDraft: String,
    onCrawlUrlDraftChange: (String) -> Unit,
    crawlFeedback: String?,
    onSaveAndPing: () -> Unit,
    onRefreshHealth: () -> Unit,
    onSubmitCrawlUrl: () -> Unit
) {
    val isHealthy = backendHealth?.status == "ok" || backendHealth?.status == "degraded"
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isHealthy) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (isHealthy) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Self-Hosted Docker API (Typesense + SearXNG)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onRefreshHealth) {
                    if (isCheckingHealth) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Ping backend health")
                    }
                }
            }

            if (backendHealth != null) {
                Text(
                    text = "Typesense: ${if (backendHealth.services.typesenseOk) "UP" else "OFF"} • " +
                        "SearXNG: ${if (backendHealth.services.searxngOk) "UP" else "OFF"} • " +
                        "Firestore: ${if (backendHealth.services.firestoreConnected) "CONNECTED" else "IN-MEMORY"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = serverUrlDraft,
                    onValueChange = onServerUrlDraftChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Piva API URL") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Button(onClick = onSaveAndPing) {
                    Text("Connect")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = crawlUrlDraft,
                    onValueChange = onCrawlUrlDraftChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Enqueue URL to Crawlee") },
                    placeholder = { Text("https://example.org") },
                    singleLine = true
                )
                OutlinedButton(
                    onClick = onSubmitCrawlUrl,
                    enabled = crawlUrlDraft.isNotBlank()
                ) {
                    Text("Index")
                }
            }

            if (crawlFeedback != null) {
                Text(
                    text = crawlFeedback,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun highlightQueryTerms(title: String, query: String): AnnotatedString {
    val terms = query.trim().lowercase(Locale.US).split(Regex("\\s+")).filter { it.length >= 2 }
    if (terms.isEmpty()) {
        return buildAnnotatedString {
            pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
            append(title)
            pop()
        }
    }
    val lowerTitle = title.lowercase(Locale.US)
    return buildAnnotatedString {
        append(title)
        terms.forEach { term ->
            var idx = lowerTitle.indexOf(term)
            while (idx >= 0) {
                addStyle(
                    style = SpanStyle(fontWeight = FontWeight.ExtraBold),
                    start = idx,
                    end = (idx + term.length).coerceAtMost(title.length)
                )
                idx = lowerTitle.indexOf(term, idx + term.length)
            }
        }
    }
}
