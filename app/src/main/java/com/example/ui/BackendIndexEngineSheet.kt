package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NodeTelemetry
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.SearchNodeEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackendIndexEngineSheet(
    nodes: List<SearchNodeEntity>,
    indexedDocuments: List<IndexedDocumentEntity>,
    latestTelemetries: List<NodeTelemetry>,
    autoIndexPublicWeb: Boolean,
    isCrawlingUrl: Boolean,
    crawlerFeedback: String?,
    onToggleAutoIndex: (Boolean) -> Unit,
    onToggleNode: (String, Boolean) -> Unit,
    onUpdateNodeWeight: (String, Double) -> Unit,
    onCrawlUrl: (String) -> Unit,
    onAddManualDocument: (String, String, String, String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onOpenDocumentInReader: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(1) } // 1 = + Crawl URL / Seed Data (PivaSearchBot/1.0), 0 = Federated Nodes, 2 = BM25 DB, 3 = TypeScript & PWA
    var crawlUrlInput by remember { mutableStateOf("Nepal") }
    var manualUrl by remember { mutableStateOf("") }
    var manualTitle by remember { mutableStateOf("") }
    var manualSnippet by remember { mutableStateOf("") }
    var manualKeywords by remember { mutableStateOf("") }
    var filterQuery by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "PivaSearchBot/1.0 • Crawl URL, Seed Firestore & BM25 Engine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Cloud Firestore (search_documents • crawl_queue • user_history) • ${indexedDocuments.size} Indexed Pages",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_backend_console_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close backend console")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Section Switcher Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("+ Crawl / Seed") },
                    leadingIcon = {
                        Icon(Icons.Default.AddLink, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier.testTag("backend_tab_crawler")
                )
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Nodes (${nodes.size})") },
                    leadingIcon = {
                        Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier.testTag("backend_tab_nodes")
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text("BM25 (${indexedDocuments.size})") },
                    leadingIcon = {
                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    modifier = Modifier.testTag("backend_tab_index_db")
                )
                FilterChip(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    label = { Text("TS & PWA") },
                    modifier = Modifier.testTag("backend_tab_ts_pwa")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Auto-Index Public Websites into Local BM25 DB",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Automatically caches public website metadata (title/URL/domain) from live internet searches to accelerate future BM25 ranking without logging your query.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = autoIndexPublicWeb,
                                        onCheckedChange = onToggleAutoIndex,
                                        modifier = Modifier.testTag("switch_auto_index_public_web")
                                    )
                                }
                            }
                        }

                        items(nodes, key = { it.nodeId }) { node ->
                            val telemetry = latestTelemetries.find { it.nodeId == node.nodeId }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (node.enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(16.dp)
                                    )
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (node.enabled) MaterialTheme.colorScheme.secondary
                                                            else MaterialTheme.colorScheme.outline
                                                        )
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = node.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = "Host: ${node.endpointHost} • Scope: ${node.categoryScope}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Switch(
                                            checked = node.enabled,
                                            onCheckedChange = { onToggleNode(node.nodeId, it) },
                                            modifier = Modifier.testTag("switch_node_${node.nodeId}")
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = node.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (telemetry != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Last Federation: ${telemetry.status} • ${telemetry.latencyMs} ms • ${telemetry.resultCount} results fetched",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "BM25 Weight: ${((node.weightMultiplier * 100).toInt() / 100.0)}x",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.width(125.dp)
                                        )
                                        Slider(
                                            value = node.weightMultiplier.toFloat(),
                                            onValueChange = {
                                                onUpdateNodeWeight(node.nodeId, it.toDouble())
                                            },
                                            valueRange = 0.5f..2.0f,
                                            enabled = node.enabled,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    var selectedBotMode by remember { mutableStateOf("PivaSearchBot/1.0 (Multi-Source)") }
                    val pivaBotModes = listOf(
                        "PivaSearchBot/1.0 (Multi-Source)" to "Web, Encyclopedia, Social & Maps Adapter",
                        "PivaSearchBot/1.0 (Encyclopedia)" to "Wikipedia, Britannica & Reference Adapter",
                        "PivaSearchBot/1.0 (Social Graph)" to "YouTube, X, LinkedIn & Facebook Adapter",
                        "PivaSearchBot/1.0 (Maps & Places)" to "OpenStreetMap Coordinates & PlaceMeta"
                    )
                    val presetCrawlTargets = listOf(
                        "Nepal" to "Nepal",
                        "Finance & Markets" to "Finance & Markets",
                        "AI & Tech" to "Artificial Intelligence",
                        "Global Rankings" to "World Bank Global Rankings",
                        "Nepal Gov" to "https://nepal.gov.np",
                        "UN.org" to "https://www.un.org/en",
                        "WHO.int" to "https://www.who.int",
                        "World Bank" to "https://www.worldbank.org"
                    )
                    var isQueuePaused by remember { mutableStateOf(false) }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "PivaSearchBot/1.0 • Multi-Source Crawler & Seed Studio",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Normalizes URLs (strips utm_*, fbclid, gclid, ref), enforces robots.txt politeness delay, runs soft-404 & Jaccard near-duplicate checks, deduplicates via SHA-256 contentHash, and populates Cloud Firestore (search_documents & crawl_queue).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        pivaBotModes.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                pair.forEach { (botId, botDesc) ->
                                                    FilterChip(
                                                        selected = selectedBotMode == botId,
                                                        onClick = { selectedBotMode = botId },
                                                        label = {
                                                            Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                                                Text(
                                                                    text = botId,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                                Text(
                                                                    text = botDesc,
                                                                    style = MaterialTheme.typography.labelSmall
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "1-Tap Sample Datasets & Live URL Ingestion (Nepal, Finance, AI/Tech, Rankings):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        presetCrawlTargets.take(4).forEach { (label, targetUrl) ->
                                            FilterChip(
                                                selected = crawlUrlInput == targetUrl,
                                                onClick = {
                                                    crawlUrlInput = targetUrl
                                                    if (!isQueuePaused) onCrawlUrl(targetUrl)
                                                },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        presetCrawlTargets.drop(4).forEach { (label, targetUrl) ->
                                            FilterChip(
                                                selected = crawlUrlInput == targetUrl,
                                                onClick = {
                                                    crawlUrlInput = targetUrl
                                                    if (!isQueuePaused) onCrawlUrl(targetUrl)
                                                },
                                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = crawlUrlInput,
                                        onValueChange = { crawlUrlInput = it },
                                        label = { Text("Topic (Nepal, Finance, AI) or URL for PivaSearchBot/1.0") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("crawler_url_input")
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                isQueuePaused = false
                                                onCrawlUrl(crawlUrlInput)
                                            },
                                            enabled = !isCrawlingUrl && crawlUrlInput.isNotBlank(),
                                            modifier = Modifier
                                                .weight(1.4f)
                                                .testTag("crawl_and_index_button")
                                        ) {
                                            if (isCrawlingUrl) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Crawling…")
                                            } else {
                                                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Run / Re-Crawl")
                                            }
                                        }

                                        FilterChip(
                                            selected = isQueuePaused,
                                            onClick = { isQueuePaused = !isQueuePaused },
                                            label = {
                                                Text(if (isQueuePaused) "Queue Paused" else "Pause Queue")
                                            },
                                            modifier = Modifier.testTag("toggle_pause_queue_chip")
                                        )
                                    }

                                    if (!crawlerFeedback.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "[$selectedBotMode] $crawlerFeedback",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Custom Open Index Entry",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = manualUrl,
                                        onValueChange = { manualUrl = it },
                                        label = { Text("Website URL (https://...)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = manualTitle,
                                        onValueChange = { manualTitle = it },
                                        label = { Text("Document Title") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = manualSnippet,
                                        onValueChange = { manualSnippet = it },
                                        label = { Text("Summary / Abstract Snippet") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = manualKeywords,
                                        onValueChange = { manualKeywords = it },
                                        label = { Text("Comma-separated BM25 Keywords") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            onAddManualDocument(manualUrl, manualTitle, manualSnippet, manualKeywords)
                                            manualUrl = ""
                                            manualTitle = ""
                                            manualSnippet = ""
                                            manualKeywords = ""
                                        },
                                        enabled = manualUrl.isNotBlank() && manualTitle.isNotBlank(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("add_custom_index_button")
                                    ) {
                                        Text("Save to Local & Cloud Firestore Index")
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            label = { Text("Filter local Room BM25 index (${indexedDocuments.size} documents)…") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("filter_local_index_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        val filteredDocs = remember(indexedDocuments, filterQuery) {
                            if (filterQuery.isBlank()) indexedDocuments
                            else {
                                val q = filterQuery.lowercase()
                                indexedDocuments.filter {
                                    it.title.lowercase().contains(q) ||
                                        it.snippet.lowercase().contains(q) ||
                                        it.keywords.lowercase().contains(q) ||
                                        it.domain.lowercase().contains(q)
                                }
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredDocs, key = { it.url }) { doc ->
                                Card(
                                    onClick = {
                                        onDismiss()
                                        onOpenDocumentInReader(doc.title, doc.url, doc.sourceNode)
                                    },
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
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
                                            Text(
                                                text = "${doc.domain} • Authority ${(doc.domainAuthority * 100).toInt()}% • ${doc.sourceNode}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { onDeleteDocument(doc.url) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "Remove from index",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = doc.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = doc.snippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (doc.keywords.isNotBlank()) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                            Text(
                                                text = "Tokens: ${doc.keywords}",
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

                3 -> {
                    val modules = com.example.data.remote.PivaSearchBotEngine.typeScriptAndPwaReferenceModules.entries.toList()
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(modules, key = { it.key }) { entry ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = entry.key,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = entry.value,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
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
}
