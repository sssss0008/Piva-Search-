package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.IndexedDocumentEntity
import com.example.data.remote.FrontierCrawlerTelemetry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportedIndexDocument(
    val url: String,
    val title: String,
    val domain: String = "",
    val snippet: String = "",
    val keywords: String = "",
    val category: String = "WEBSITE",
    val domainAuthority: Double = 0.85,
    val indexedAtEpochMs: Long = 0L
)

/**
 * Deterministic, zero-dependency JSON Export & Import codec for the local SQLite BM25 search index.
 */
object PivaLocalIndexJsonCodec {
    private const val FORMAT_ID = "piva-local-index-v1"

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) sb.append(String.format(Locale.US, "\\u%04x", ch.code)) else sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeJson(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    '"' -> { sb.append('"'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    '/' -> { sb.append('/'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'u' -> {
                        if (i + 5 < raw.length) {
                            val code = raw.substring(i + 2, i + 6).toIntOrNull(16)
                            if (code != null) {
                                sb.append(code.toChar())
                                i += 6
                                continue
                            }
                        }
                        sb.append(next); i += 2
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i += 1
            }
        }
        return sb.toString()
    }

    fun exportToJson(documents: List<IndexedDocumentEntity>): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"format\": \"$FORMAT_ID\",\n")
        sb.append("  \"exportedAtMs\": ${System.currentTimeMillis()},\n")
        sb.append("  \"documentCount\": ${documents.size},\n")
        sb.append("  \"documents\": [\n")
        documents.forEachIndexed { idx, doc ->
            sb.append("    {\n")
            sb.append("      \"url\": \"${escapeJson(doc.url)}\",\n")
            sb.append("      \"title\": \"${escapeJson(doc.title)}\",\n")
            sb.append("      \"domain\": \"${escapeJson(doc.domain)}\",\n")
            sb.append("      \"snippet\": \"${escapeJson(doc.snippet)}\",\n")
            sb.append("      \"keywords\": \"${escapeJson(doc.keywords)}\",\n")
            sb.append("      \"category\": \"${escapeJson(doc.category)}\",\n")
            sb.append("      \"domainAuthority\": ${doc.domainAuthority},\n")
            sb.append("      \"indexedAtEpochMs\": ${doc.indexedAtEpochMs}\n")
            sb.append("    }")
            if (idx < documents.lastIndex) sb.append(",")
            sb.append("\n")
        }
        sb.append("  ]\n")
        sb.append("}")
        return sb.toString()
    }

    fun parseFromJson(rawJson: String): Result<List<ImportedIndexDocument>> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.isNotEmpty()) { "JSON input is empty." }
            val arraySegment = if (trimmed.startsWith("[")) {
                trimmed
            } else {
                val keyIdx = trimmed.indexOf("\"documents\"")
                require(keyIdx >= 0) { "Expected a JSON object with a 'documents' array or a top-level JSON array." }
                val bracketStart = trimmed.indexOf('[', keyIdx)
                val bracketEnd = trimmed.lastIndexOf(']')
                require(bracketStart >= 0 && bracketEnd > bracketStart) { "Invalid 'documents' JSON array." }
                trimmed.substring(bracketStart, bracketEnd + 1)
            }

            // Extract balanced top-level {...} objects inside the array
            val objectBlocks = mutableListOf<String>()
            var depth = 0
            var inString = false
            var escaped = false
            var objStart = -1
            for (i in arraySegment.indices) {
                val c = arraySegment[i]
                if (inString) {
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        inString = false
                    }
                    continue
                }
                when (c) {
                    '"' -> inString = true
                    '{' -> {
                        if (depth == 0) objStart = i
                        depth += 1
                    }
                    '}' -> {
                        depth -= 1
                        if (depth == 0 && objStart >= 0) {
                            objectBlocks.add(arraySegment.substring(objStart, i + 1))
                            objStart = -1
                        }
                    }
                }
            }

            fun extractStringField(block: String, key: String): String {
                val pattern = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
                val match = pattern.find(block) ?: return ""
                return unescapeJson(match.groupValues[1]).trim()
            }

            val parsed = objectBlocks.mapNotNull { block ->
                val url = extractStringField(block, "url")
                val title = extractStringField(block, "title")
                if (url.isBlank() || title.isBlank()) return@mapNotNull null
                if (!url.startsWith("http://", ignoreCase = true) &&
                    !url.startsWith("https://", ignoreCase = true)
                ) return@mapNotNull null
                ImportedIndexDocument(
                    url = url,
                    title = title,
                    domain = extractStringField(block, "domain"),
                    snippet = extractStringField(block, "snippet"),
                    keywords = extractStringField(block, "keywords"),
                    category = extractStringField(block, "category").ifBlank { "WEBSITE" }
                )
            }
            require(parsed.isNotEmpty()) { "No valid http/https documents with url and title were found in the JSON." }
            parsed
        }
    }
}

enum class PivaCrawlerStarterPack(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val accentColorHex: Long,
    val seedUrls: List<String>
) {
    TECH(
        id = "tech",
        label = "Tech & Coding Pack",
        shortLabel = "Tech Pack",
        description = "W3Schools, GeeksforGeeks, TutorialsPoint, Stack Overflow, MDN, Kotlin & GitHub",
        accentColorHex = 0xFF0EA5E9L,
        seedUrls = listOf(
            "https://www.w3schools.com/",
            "https://www.geeksforgeeks.org/",
            "https://www.tutorialspoint.com/",
            "https://stackoverflow.com/questions",
            "https://developer.mozilla.org/en-US/docs/Web",
            "https://kotlinlang.org/docs/home.html",
            "https://github.com/explore"
        )
    ),
    NEWS(
        id = "news",
        label = "Global, India & Markets News Pack",
        shortLabel = "News Pack",
        description = "BBC, CNN, CNBC, ABC News, Sky News, Aaj Tak, Moneycontrol, Mint & ESPN",
        accentColorHex = 0xFFF59E0BL,
        seedUrls = listOf(
            "https://www.bbc.com/news",
            "https://edition.cnn.com/",
            "https://www.cnbc.com/world/",
            "https://abcnews.go.com/",
            "https://news.sky.com/",
            "https://www.aajtak.in/",
            "https://www.moneycontrol.com/",
            "https://www.livemint.com/",
            "https://www.espn.com/"
        )
    ),
    RESEARCH(
        id = "research",
        label = "Knowledge, Health & Academic Pack",
        shortLabel = "Research Pack",
        description = "Wikipedia, Britannica, Mayo Clinic, arXiv, PubMed Central & OpenAlex",
        accentColorHex = 0xFFA855F7L,
        seedUrls = listOf(
            "https://en.wikipedia.org/wiki/Main_Page",
            "https://www.britannica.com/",
            "https://www.mayoclinic.org/diseases-conditions",
            "https://arxiv.org/list/cs.AI/recent",
            "https://pmc.ncbi.nlm.nih.gov/",
            "https://openalex.org/"
        )
    );

    companion object {
        fun byId(id: String): PivaCrawlerStarterPack? =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
    }
}

fun PivaCrawlerStarterPack.iconVector(): ImageVector = when (this) {
    PivaCrawlerStarterPack.TECH -> Icons.Default.Code
    PivaCrawlerStarterPack.NEWS -> Icons.Default.Newspaper
    PivaCrawlerStarterPack.RESEARCH -> Icons.Default.School
}

/**
 * Searchable Local Index Inspector & 1-Tap Starter Pack Manager.
 * Gives users transparent visibility into every document crawled into their local SQLite BM25 index,
 * with instant lens filtering, 1-tap starter packs (Tech, News, Research), Reader Mode launch,
 * re-crawl, and deletion.
 */
@Composable
fun PivaLocalIndexInspectorDialog(
    indexedDocuments: List<IndexedDocumentEntity>,
    frontierTelemetry: FrontierCrawlerTelemetry,
    isCrawlingUrl: Boolean,
    crawlerFeedback: String?,
    onToggle24x7Crawler: (Boolean) -> Unit,
    onLaunchStarterPack: (PivaCrawlerStarterPack) -> Unit,
    onImportIndexJson: (String) -> Unit,
    onCrawlUrl: (String) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onOpenInReader: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val crawlerConfig by com.example.data.PivaCrawlerWatchlistStore.config.collectAsState()
    var activeInspectorTab by remember { mutableStateOf(0) }
    var filterQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var manualUrl by remember { mutableStateOf("") }
    var newWatchlistTopic by remember { mutableStateOf("") }
    var exportedJsonPreview by remember { mutableStateOf<String?>(null) }
    var showImportJsonBox by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }
    var jsonTransferStatus by remember { mutableStateOf<String?>(null) }

    val filteredDocs = remember(indexedDocuments, filterQuery, selectedCategory) {
        val q = filterQuery.trim().lowercase()
        indexedDocuments.filter { doc ->
            val catMatch = when (selectedCategory) {
                "TECH" -> doc.domain.contains("kotlin", true) ||
                    doc.domain.contains("github", true) ||
                    doc.domain.contains("mozilla", true) ||
                    doc.domain.contains("android", true) ||
                    doc.domain.contains("rust", true) ||
                    doc.domain.contains("stackoverflow", true) ||
                    doc.category.contains("tech", true) ||
                    doc.category.contains("code", true)
                "NEWS" -> doc.domain.contains("npr", true) ||
                    doc.domain.contains("bbc", true) ||
                    doc.domain.contains("reuters", true) ||
                    doc.domain.contains("arstechnica", true) ||
                    doc.domain.contains("wikinews", true) ||
                    doc.category.contains("news", true)
                "RESEARCH" -> doc.domain.contains("arxiv", true) ||
                    doc.domain.contains("ncbi", true) ||
                    doc.domain.contains("openalex", true) ||
                    doc.domain.contains("nature", true) ||
                    doc.domain.endsWith(".edu", true) ||
                    doc.category.contains("research", true) ||
                    doc.category.contains("academic", true) ||
                    doc.category.contains("scholar", true)
                else -> true
            }
            val textMatch = q.isBlank() ||
                doc.title.contains(q, ignoreCase = true) ||
                doc.domain.contains(q, ignoreCase = true) ||
                doc.url.contains(q, ignoreCase = true) ||
                doc.snippet.contains(q, ignoreCase = true) ||
                doc.keywords.contains(q, ignoreCase = true)
            catMatch && textMatch
        }.sortedByDescending { it.indexedAtEpochMs }
    }

    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
                .testTag("local_index_inspector_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Editorial Header Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Local Index Inspector",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${indexedDocuments.size} indexed pages • ${frontierTelemetry.frontierQueueSize} in frontier",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (frontierTelemetry.is24x7AutonomousEnabled) "24/7 ON" else "PAUSED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (frontierTelemetry.is24x7AutonomousEnabled) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = frontierTelemetry.is24x7AutonomousEnabled,
                                onCheckedChange = onToggle24x7Crawler,
                                modifier = Modifier.testTag("inspector_crawler_switch")
                            )
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("inspector_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Index Inspector"
                                )
                            }
                        }
                    }
                }

                // Inspector Mode Tabs: Local Index vs Managed Source Registry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = activeInspectorTab == 0,
                        onClick = { activeInspectorTab = 0 },
                        label = {
                            Text(
                                text = "Local Index (${indexedDocuments.size})",
                                fontWeight = if (activeInspectorTab == 0) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("inspector_tab_local_index")
                    )
                    FilterChip(
                        selected = activeInspectorTab == 1,
                        onClick = { activeInspectorTab = 1 },
                        label = {
                            Text(
                                text = "Source Registry (50 Verticals)",
                                fontWeight = if (activeInspectorTab == 1) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("inspector_tab_source_registry")
                    )
                }

                if (activeInspectorTab == 1) {
                    PivaSourceRegistryInspectorContent(
                        isCrawlingUrl = isCrawlingUrl,
                        onCrawlUrl = onCrawlUrl,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1-Tap Starter Packs Card
                    item(key = "inspector_starter_packs") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "1-Tap Crawler Starter Packs",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isCrawlingUrl) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                                Text(
                                    text = "Populate your private local BM25 index with authoritative sources in one tap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier.testTag("inspector_starter_pack_${pack.id}")
                                        ) {
                                            Icon(
                                                imageVector = pack.iconVector(),
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "${pack.shortLabel} (${pack.seedUrls.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = accent
                                            )
                                        }
                                    }
                                }

                                // Quick manual URL crawl row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = manualUrl,
                                        onValueChange = { manualUrl = it },
                                        placeholder = { Text("Add URL or sitemap to crawl…") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("inspector_manual_url_input")
                                    )
                                    Button(
                                        onClick = {
                                            val target = manualUrl.trim()
                                            if (target.isNotEmpty()) {
                                                onCrawlUrl(target)
                                                manualUrl = ""
                                            }
                                        },
                                        enabled = manualUrl.isNotBlank() && !isCrawlingUrl,
                                        modifier = Modifier.testTag("inspector_manual_crawl_button")
                                    ) {
                                        Text("Crawl")
                                    }
                                }

                                if (!crawlerFeedback.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = crawlerFeedback,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 24/7 Topic Watchlist & Schedule Constraints Card
                    item(key = "inspector_watchlist_and_constraints") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "24/7 Topic Watchlist & Offline Reader Cache",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Background crawler prioritizes these topics, auto-caches pages for Offline Fast Reader, and respects battery & data limits.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                // Constraint Toggles
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = crawlerConfig.wifiOnly,
                                        onClick = {
                                            com.example.data.PivaCrawlerWatchlistStore.updateConstraints(
                                                context = context,
                                                wifiOnly = !crawlerConfig.wifiOnly
                                            )
                                            if (frontierTelemetry.is24x7AutonomousEnabled) {
                                                com.example.data.remote.PivaAutonomous24x7Worker.schedule24x7AutonomousCrawling(context, true)
                                            }
                                        },
                                        label = { Text("Wi-Fi Only", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("inspector_wifi_only_chip")
                                    )
                                    FilterChip(
                                        selected = crawlerConfig.chargingOnly,
                                        onClick = {
                                            com.example.data.PivaCrawlerWatchlistStore.updateConstraints(
                                                context = context,
                                                chargingOnly = !crawlerConfig.chargingOnly
                                            )
                                            if (frontierTelemetry.is24x7AutonomousEnabled) {
                                                com.example.data.remote.PivaAutonomous24x7Worker.schedule24x7AutonomousCrawling(context, true)
                                            }
                                        },
                                        label = { Text("Charging Only", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("inspector_charging_only_chip")
                                    )
                                    FilterChip(
                                        selected = crawlerConfig.autoCacheOfflineReader,
                                        onClick = {
                                            com.example.data.PivaCrawlerWatchlistStore.updateConstraints(
                                                context = context,
                                                autoCacheOfflineReader = !crawlerConfig.autoCacheOfflineReader
                                            )
                                        },
                                        label = { Text("Auto-Cache Offline", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("inspector_auto_cache_offline_chip")
                                    )
                                }

                                // Topic Watchlist Chips
                                if (crawlerConfig.watchlistTopics.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        crawlerConfig.watchlistTopics.forEach { topic ->
                                            AssistChip(
                                                onClick = {
                                                    com.example.data.PivaCrawlerWatchlistStore.removeWatchlistTopic(context, topic)
                                                },
                                                label = { Text(topic, style = MaterialTheme.typography.labelSmall) },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remove $topic from watchlist",
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                },
                                                modifier = Modifier.testTag("watchlist_topic_chip_${topic.hashCode()}")
                                            )
                                        }
                                    }
                                }

                                // Add Topic Input
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = newWatchlistTopic,
                                        onValueChange = { newWatchlistTopic = it },
                                        placeholder = { Text("Add topic (e.g., NASDAQ, Kotlin, Nepal)…") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("inspector_watchlist_input")
                                    )
                                    Button(
                                        onClick = {
                                            val cleaned = newWatchlistTopic.trim()
                                            if (cleaned.isNotEmpty()) {
                                                com.example.data.PivaCrawlerWatchlistStore.addWatchlistTopic(context, cleaned)
                                                newWatchlistTopic = ""
                                            }
                                        },
                                        enabled = newWatchlistTopic.isNotBlank(),
                                        modifier = Modifier.testTag("inspector_add_watchlist_button")
                                    ) {
                                        Text("Watch")
                                    }
                                }
                            }
                        }
                    }

                    // Pipeline Observability (p50/p95/p99, Circuit Breakers) & 1-Tap NDCG@10 Benchmark Card
                    item(key = "inspector_pipeline_observability") {
                        PivaPipelineObservabilityAndBenchmarkCard()
                    }

                    // JSON Export & Import Backup Card
                    item(key = "inspector_json_backup") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val json = PivaLocalIndexJsonCodec.exportToJson(indexedDocuments)
                                            clipboardManager.setText(AnnotatedString(json))
                                            exportedJsonPreview = json
                                            showImportJsonBox = false
                                            jsonTransferStatus = "Copied ${indexedDocuments.size} indexed documents (${json.length} bytes) to clipboard as JSON."
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("inspector_export_json_button")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export JSON", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            showImportJsonBox = !showImportJsonBox
                                            if (showImportJsonBox) exportedJsonPreview = null
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("inspector_import_json_toggle_button")
                                    ) {
                                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Import JSON", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (!jsonTransferStatus.isNullOrBlank()) {
                                    Text(
                                        text = jsonTransferStatus.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF10B981),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (exportedJsonPreview != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = exportedJsonPreview.orEmpty().take(1200) +
                                                if ((exportedJsonPreview?.length ?: 0) > 1200) "\n… (full JSON copied to clipboard)" else "",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                            modifier = Modifier.padding(10.dp),
                                            maxLines = 10,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (showImportJsonBox) {
                                    OutlinedTextField(
                                        value = importJsonInput,
                                        onValueChange = { importJsonInput = it },
                                        placeholder = { Text("Paste piva-local-index-v1 JSON or [{\"url\":\"https://...\",\"title\":\"...\"}]") },
                                        minLines = 3,
                                        maxLines = 6,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("inspector_import_json_input")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val parsed = PivaLocalIndexJsonCodec.parseFromJson(importJsonInput)
                                                parsed.fold(
                                                    onSuccess = { items ->
                                                        onImportIndexJson(importJsonInput)
                                                        jsonTransferStatus = "Imported ${items.size} documents into your local BM25 index."
                                                        importJsonInput = ""
                                                        showImportJsonBox = false
                                                    },
                                                    onFailure = { err ->
                                                        jsonTransferStatus = "Import error: ${err.message}"
                                                    }
                                                )
                                            },
                                            enabled = importJsonInput.isNotBlank(),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("inspector_import_json_submit_button")
                                        ) {
                                            Text("Import Pages")
                                        }
                                        OutlinedButton(
                                            onClick = { showImportJsonBox = false }
                                        ) {
                                            Text("Cancel")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Search & Lens Filter Strip
                    item(key = "inspector_filter_bar") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = filterQuery,
                                onValueChange = { filterQuery = it },
                                placeholder = { Text("Filter local index by title, domain, or keyword…") },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (filterQuery.isNotEmpty()) {
                                        IconButton(onClick = { filterQuery = "" }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear filter")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inspector_search_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "ALL" to "All (${indexedDocuments.size})",
                                    "TECH" to "Technical",
                                    "NEWS" to "News",
                                    "RESEARCH" to "Academic"
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = selectedCategory == key,
                                        onClick = { selectedCategory = key },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("inspector_filter_$key")
                                    )
                                }
                            }
                        }
                    }

                    // Indexed Documents List
                    if (filteredDocs.isEmpty()) {
                        item(key = "inspector_empty_state") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No matching pages in local index",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Tap Tech, News, or Research Pack above to populate authoritative pages immediately.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredDocs, key = { idx, doc -> "${doc.url}_$idx" }) { _, doc ->
                            val isHttps = doc.url.startsWith("https://", ignoreCase = true)
                            val badgeLabel = when {
                                doc.domain.contains("arxiv", true) || doc.domain.contains("ncbi", true) || doc.domain.contains("openalex", true) || doc.domain.contains("mayoclinic", true) || doc.domain.contains("britannica", true) || doc.domain.endsWith(".edu", true) -> "Academic"
                                doc.domain.contains("w3schools", true) || doc.domain.contains("geeksforgeeks", true) || doc.domain.contains("tutorialspoint", true) || doc.domain.contains("stackoverflow", true) || doc.domain.contains("github", true) || doc.domain.contains("kotlin", true) || doc.domain.contains("mozilla", true) || doc.domain.contains("android", true) || doc.domain.contains("rust", true) -> "Technical"
                                doc.domain.contains("bbc", true) || doc.domain.contains("cnn", true) || doc.domain.contains("cnbc", true) || doc.domain.contains("abcnews", true) || doc.domain.contains("sky", true) || doc.domain.contains("aajtak", true) || doc.domain.contains("moneycontrol", true) || doc.domain.contains("livemint", true) || doc.domain.contains("espn", true) || doc.domain.contains("npr", true) || doc.domain.contains("reuters", true) -> "News"
                                else -> doc.category.ifBlank { "Indexed" }
                            }
                            val badgeColor = when (badgeLabel) {
                                "Technical" -> Color(0xFF0EA5E9)
                                "News" -> Color(0xFFF59E0B)
                                "Academic" -> Color(0xFFA855F7)
                                else -> MaterialTheme.colorScheme.primary
                            }

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inspector_doc_card_${doc.domain}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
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
                                            if (isHttps) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "HTTPS",
                                                    tint = Color(0xFF10B981),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Text(
                                                text = doc.domain,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = badgeColor.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = badgeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = badgeColor,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Auth ${(doc.domainAuthority * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = doc.title,
                                        style = MaterialTheme.typography.titleSmall.copy(lineHeight = 20.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (doc.snippet.isNotBlank()) {
                                        Text(
                                            text = doc.snippet,
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Crawled ${dateFormatter.format(Date(doc.indexedAtEpochMs))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    onDismiss()
                                                    onOpenInReader(doc.title, doc.url, doc.domain)
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Article,
                                                    contentDescription = "Open in Fast Reader",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { onCrawlUrl(doc.url) },
                                                enabled = !isCrawlingUrl
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = "Re-crawl page",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteDocument(doc.url) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Remove from local index",
                                                    tint = MaterialTheme.colorScheme.error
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
    }
}
