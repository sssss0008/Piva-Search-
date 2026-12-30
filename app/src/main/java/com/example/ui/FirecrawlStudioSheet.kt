package com.example.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.PivaFirecrawlEngine
import com.example.ui.icons.PivaIcons
import kotlinx.coroutines.launch

/**
 * Full-featured Firecrawl Studio ModalBottomSheet implementing all Firecrawl v1 workflows:
 * Scrape (LLM Markdown + Change Tracking), Crawl (Async Multi-Page BFS), Map (Sitemap + Links),
 * Extract (Structured JSON), and Batch Scrape — integrated directly with Piva Search indexing
 * and the OpenClaw AI Research Agent.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FirecrawlStudioSheet(
    initialUrl: String = "",
    onIndexScrapedPage: (title: String, url: String, markdown: String) -> Unit,
    onSendToOpenClaw: (url: String, prompt: String) -> Unit,
    onOpenUrlInBrowser: (title: String, url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Scrape, 1=Crawl, 2=Map, 3=Extract, 4=Batch
    var targetUrl by remember(initialUrl) {
        mutableStateOf(initialUrl.ifBlank { "https://en.wikipedia.org/wiki/Kotlin_(programming_language)" })
    }
    var onlyMainContent by remember { mutableStateOf(true) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isRunning by remember { mutableStateOf(false) }

    // Scrape state
    var scrapeResult by remember { mutableStateOf<PivaFirecrawlEngine.FirecrawlScrapeResult?>(null) }

    // Crawl state
    var crawlMaxDepth by remember { mutableIntStateOf(2) }
    var crawlLimit by remember { mutableIntStateOf(8) }
    var crawlIncludePaths by remember { mutableStateOf("") }
    var crawlJob by remember { mutableStateOf<PivaFirecrawlEngine.FirecrawlCrawlJob?>(null) }

    // Map state
    var mapSearchFilter by remember { mutableStateOf("") }
    var mapIncludeSubdomains by remember { mutableStateOf(false) }
    var mapResult by remember { mutableStateOf<PivaFirecrawlEngine.FirecrawlMapResult?>(null) }

    // Extract JSON state
    var extractPrompt by remember { mutableStateOf("Extract title, key features, specifications, important dates, and main takeaways") }
    var extractSchemaFields by remember { mutableStateOf("title, summary, key_features, pricing_or_metrics, links") }
    var extractResult by remember { mutableStateOf<PivaFirecrawlEngine.FirecrawlExtractResult?>(null) }

    // Batch state
    var batchUrlsText by remember(initialUrl) {
        mutableStateOf(
            if (initialUrl.isNotBlank()) initialUrl
            else "https://developer.mozilla.org/en-US/docs/Web/HTML\nhttps://kotlinlang.org/docs/home.html"
        )
    }
    var batchResults by remember { mutableStateOf<List<PivaFirecrawlEngine.FirecrawlScrapeResult>>(emptyList()) }

    // Web Search + Scrape state
    var searchScrapeQuery by remember { mutableStateOf("") }
    var searchScrapeBundle by remember { mutableStateOf<PivaFirecrawlEngine.FirecrawlRankedSearchBundle?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("firecrawl_studio_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = PivaIcons.SiteRadar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(8.dp).size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Piva Site Reader & Web Explorer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Clean Page Reader • Multi-Page Explorer • Site Map • Key Facts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_firecrawl_studio_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Site Explorer")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Page Reader") },
                    icon = { Icon(PivaIcons.SiteRadar, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Site Crawler") },
                    icon = { Icon(PivaIcons.SitemapTree, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Site Map") },
                    icon = { Icon(PivaIcons.ExtractLayers, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Key Facts") },
                    icon = { Icon(PivaIcons.PivaAi, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("Multi-URL") },
                    icon = { Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                Tab(
                    selected = selectedTab == 5,
                    onClick = { selectedTab = 5 },
                    text = { Text("Web Search") },
                    icon = { Icon(Icons.Default.TravelExplore, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            if (isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            }

            statusBanner?.let { banner ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // =============================================================
                // TAB 0: /v1/scrape
                // =============================================================
                if (selectedTab == 0) {
                    item {
                        OutlinedTextField(
                            value = targetUrl,
                            onValueChange = { targetUrl = it },
                            label = { Text("Target Website URL") },
                            placeholder = { Text("https://example.com/article") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_scrape_url_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Main Content Only", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(checked = onlyMainContent, onCheckedChange = { onlyMainContent = it })
                            }
                            Button(
                                enabled = !isRunning && targetUrl.isNotBlank(),
                                onClick = {
                                    isRunning = true
                                    statusBanner = "Crawling and inspecting $targetUrl..."
                                    scope.launch {
                                        val res = PivaFirecrawlEngine.scrape(
                                            PivaFirecrawlEngine.FirecrawlScrapeRequest(
                                                url = targetUrl,
                                                onlyMainContent = onlyMainContent,
                                                includeLinks = true,
                                                includeImages = true,
                                                trackChanges = true
                                            )
                                        )
                                        scrapeResult = res
                                        isRunning = false
                                        statusBanner = if (res.success) {
                                            "Scraped ${res.metadata.wordCount} words in ${res.metadata.latencyMs}ms • ${res.links.size} links • ${res.images.size} images"
                                        } else {
                                            res.errorMessage ?: "Scrape failed."
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("firecrawl_run_scrape_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scrape URL")
                            }
                        }
                    }

                    scrapeResult?.let { res ->
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = res.metadata.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AssistChip(onClick = {}, label = { Text("HTTP ${res.metadata.statusCode}") })
                                        AssistChip(onClick = {}, label = { Text("${res.metadata.wordCount} words") })
                                        AssistChip(onClick = {}, label = { Text("${res.links.size} links") })
                                        res.changeDiff?.let { diff ->
                                            AssistChip(onClick = {}, label = { Text("Diff: ${diff.status.label}") })
                                        }
                                    }
                                    res.changeDiff?.takeIf { it.status == PivaFirecrawlEngine.ChangeTrackingStatus.CHANGED }?.let { diff ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "+${diff.addedLinesCount} / -${diff.removedLinesCount} lines\n${diff.diffPreview}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    res.siteIntelligence?.let { intel ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Website & SEO Intelligence • SEO ${intel.seoScorePercent}/100 • H1:${intel.h1Count} H2:${intel.h2Count}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (intel.detectedTechnologies.isNotEmpty()) {
                                                    Text(
                                                        text = "Tech Stack: ${intel.detectedTechnologies.joinToString(" • ")}" +
                                                            (intel.detectedCms?.let { " (CMS: $it)" } ?: ""),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                                if (intel.detectedPrices.isNotEmpty() || intel.productAvailability != null) {
                                                    Text(
                                                        text = "Commerce: ${intel.detectedPrices.joinToString(", ").ifBlank { "Detected" }}" +
                                                            (intel.productAvailability?.let { " • $it" } ?: ""),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                                if (intel.contactEmails.isNotEmpty()) {
                                                    Text(
                                                        text = "Contacts: ${intel.contactEmails.joinToString(", ")}",
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                                if (intel.seoFindings.isNotEmpty()) {
                                                    Text(
                                                        text = intel.seoFindings.take(3).joinToString(" • "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    // Interactive Multi-Algorithm Instant Article Summarizer (LexRank, TextRank, LSA, SumBasic, KL-Sum, Luhn, Edmundson, Reduction)
                                    var readerSumAlg by remember(res.url) {
                                        mutableStateOf(com.example.data.PivaSumyExtractiveEngine.SummarizerAlgorithm.QUERY_ENSEMBLE)
                                    }
                                    val readerSumOutput = remember(res.url, res.markdown, readerSumAlg) {
                                        com.example.data.PivaSumyExtractiveEngine.summarizeText(
                                            text = res.markdown,
                                            title = res.metadata.title,
                                            algorithm = readerSumAlg,
                                            sentenceCount = 5
                                        )
                                    }
                                    if (readerSumOutput.selectedSentences.isNotEmpty()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Instant Summary • ${readerSumOutput.algorithm.displayName} (${(readerSumOutput.informationRetentionScore * 100).toInt()}% retention • ${readerSumOutput.latencyMs}ms)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    com.example.data.PivaSumyExtractiveEngine.SummarizerAlgorithm.entries.forEach { alg ->
                                                        FilterChip(
                                                            selected = readerSumAlg == alg,
                                                            onClick = { readerSumAlg = alg },
                                                            label = { Text(alg.displayName, style = MaterialTheme.typography.labelSmall) }
                                                        )
                                                    }
                                                }
                                                readerSumOutput.selectedSentences.forEach { sent ->
                                                    Text(
                                                        text = "• $sent",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(onClick = {
                                            val cleanReadable = formatReadablePageText(res.markdown)
                                            clipboard.setText(AnnotatedString(cleanReadable))
                                            statusBanner = "Copied clean article text to clipboard."
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy Text")
                                        }
                                        FilledTonalButton(onClick = {
                                            onIndexScrapedPage(res.metadata.title, res.url, res.markdown)
                                            statusBanner = "Indexed '${res.metadata.title}' into Piva Search!"
                                        }) {
                                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Index to Search")
                                        }
                                        OutlinedButton(onClick = {
                                            onSendToOpenClaw(res.url, "Analyze and summarize ${res.metadata.title} (${res.url})")
                                        }) {
                                            Icon(PivaIcons.PivaAi, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Ask Piva AI")
                                        }
                                    }
                                    HorizontalDivider()
                                    val cleanBodyText = remember(res.markdown) {
                                        formatReadablePageText(res.markdown).take(6000)
                                    }
                                    Text(
                                        text = cleanBodyText.ifBlank { res.errorMessage ?: "No readable article content found." },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 1: /v1/crawl (Multi-Page Async Deep Site Crawler)
                // =============================================================
                if (selectedTab == 1) {
                    item {
                        OutlinedTextField(
                            value = targetUrl,
                            onValueChange = { targetUrl = it },
                            label = { Text("Seed Website URL to Deep Crawl") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_crawl_url_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = crawlIncludePaths,
                            onValueChange = { crawlIncludePaths = it },
                            label = { Text("Include Path Globs (optional, comma-separated)") },
                            placeholder = { Text("/docs/*, /blog/*") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = crawlLimit == 6,
                                onClick = { crawlLimit = 6 },
                                label = { Text("6 pages") }
                            )
                            FilterChip(
                                selected = crawlLimit == 12,
                                onClick = { crawlLimit = 12 },
                                label = { Text("12 pages") }
                            )
                            FilterChip(
                                selected = crawlLimit == 20,
                                onClick = { crawlLimit = 20 },
                                label = { Text("20 pages") }
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Button(
                                enabled = !isRunning && targetUrl.isNotBlank(),
                                onClick = {
                                    isRunning = true
                                    statusBanner = "Piva Crawler discovering up to $crawlLimit pages..."
                                    scope.launch {
                                        val includes = crawlIncludePaths.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                        val job = PivaFirecrawlEngine.crawlSite(
                                            PivaFirecrawlEngine.FirecrawlCrawlRequest(
                                                url = targetUrl,
                                                maxDepth = crawlMaxDepth,
                                                limit = crawlLimit,
                                                onlyMainContent = onlyMainContent,
                                                includePaths = includes
                                            ),
                                            onProgress = { progressJob ->
                                                crawlJob = progressJob
                                                statusBanner = "Crawling: ${progressJob.completedPages}/${crawlLimit} pages (${progressJob.totalDiscovered} URLs discovered)..."
                                            }
                                        )
                                        crawlJob = job
                                        isRunning = false
                                        statusBanner = "Crawl ${job.status}: ${job.completedPages} full pages scraped in ${job.elapsedMs}ms."
                                    }
                                },
                                modifier = Modifier.testTag("firecrawl_run_crawl_button")
                            ) {
                                Text("Start Crawl")
                            }
                        }
                    }

                    crawlJob?.let { job ->
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        job.pages.forEach { p ->
                                            onIndexScrapedPage(p.metadata.title, p.url, p.markdown)
                                        }
                                        statusBanner = "Indexed all ${job.pages.size} crawled pages into Piva Search DB!"
                                    },
                                    enabled = job.pages.isNotEmpty()
                                ) {
                                    Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Index All (${job.pages.size})")
                                }
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(job.combinedMarkdown))
                                        statusBanner = "Copied combined Markdown corpus (${job.pages.size} pages)."
                                    },
                                    enabled = job.combinedMarkdown.isNotBlank()
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy Corpus")
                                }
                            }
                        }
                        items(job.pages, key = { it.url }) { page ->
                            Card(
                                onClick = { onOpenUrlInBrowser(page.metadata.title, page.url) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(page.metadata.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${page.url} • ${page.metadata.wordCount} words", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(page.markdown.replace("\n", " ").take(200), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 2: /v1/map (Ultra-Fast Site Mapper)
                // =============================================================
                if (selectedTab == 2) {
                    item {
                        OutlinedTextField(
                            value = targetUrl,
                            onValueChange = { targetUrl = it },
                            label = { Text("Domain / Website URL to Map") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_map_url_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = mapSearchFilter,
                            onValueChange = { mapSearchFilter = it },
                            label = { Text("Optional URL Search Filter (e.g., docs, api, pricing)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = mapIncludeSubdomains,
                                onClick = { mapIncludeSubdomains = !mapIncludeSubdomains },
                                label = { Text("Include Subdomains") }
                            )
                            Button(
                                enabled = !isRunning && targetUrl.isNotBlank(),
                                onClick = {
                                    isRunning = true
                                    statusBanner = "Mapping sitemap.xml, robots.txt & links for $targetUrl..."
                                    scope.launch {
                                        val res = PivaFirecrawlEngine.mapSite(
                                            PivaFirecrawlEngine.FirecrawlMapRequest(
                                                url = targetUrl,
                                                searchFilter = mapSearchFilter,
                                                includeSubdomains = mapIncludeSubdomains,
                                                limit = 200
                                            )
                                        )
                                        mapResult = res
                                        isRunning = false
                                        statusBanner = "Mapped ${res.urls.size} URLs (${res.sitemapUrlsFound} from sitemaps) in ${res.latencyMs}ms."
                                    }
                                },
                                modifier = Modifier.testTag("firecrawl_run_map_button")
                            ) {
                                Text("Map Site URLs")
                            }
                        }
                    }

                    mapResult?.let { res ->
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${res.urls.size} Discovered URLs (${res.robotsDisallowRules.size} robots rules)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(onClick = {
                                    clipboard.setText(AnnotatedString(res.urls.joinToString("\n")))
                                    statusBanner = "Copied ${res.urls.size} mapped URLs."
                                }) {
                                    Text("Copy All")
                                }
                            }
                        }
                        items(res.urls.take(120)) { mappedUrl ->
                            Surface(
                                onClick = {
                                    targetUrl = mappedUrl
                                    selectedTab = 0
                                },
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = mappedUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 3: Key Facts & Structured Insights (Clean Human-Readable Cards)
                // =============================================================
                if (selectedTab == 3) {
                    item {
                        OutlinedTextField(
                            value = targetUrl,
                            onValueChange = { targetUrl = it },
                            label = { Text("Website URL to Analyze") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_extract_url_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = extractPrompt,
                            onValueChange = { extractPrompt = it },
                            label = { Text("What details should Piva extract?") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = extractSchemaFields,
                            onValueChange = { extractSchemaFields = it },
                            label = { Text("Topics to Focus On (comma-separated)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            enabled = !isRunning && targetUrl.isNotBlank() && extractPrompt.isNotBlank(),
                            onClick = {
                                isRunning = true
                                statusBanner = "Reading page & extracting verified key facts..."
                                scope.launch {
                                    val fields = extractSchemaFields.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                    val res = PivaFirecrawlEngine.extractStructuredJson(
                                        PivaFirecrawlEngine.FirecrawlExtractRequest(
                                            urls = listOf(targetUrl),
                                            prompt = extractPrompt,
                                            schemaFields = fields
                                        )
                                    )
                                    extractResult = res
                                    isRunning = false
                                    statusBanner = if (res.success) {
                                        "Extracted key facts from ${res.sourcesScraped.size} page(s) in ${res.latencyMs}ms."
                                    } else {
                                        res.errorMessage ?: "Extraction failed."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_run_extract_button")
                        ) {
                            Icon(PivaIcons.PivaAi, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Extract Key Facts")
                        }
                    }

                    extractResult?.let { res ->
                        item {
                            val parsedFacts = remember(res.extractedJson) {
                                parseJsonToReadableKeyFacts(res.extractedJson)
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Extracted Key Facts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        FilledTonalButton(onClick = {
                                            val cleanCopy = parsedFacts.joinToString("\n\n") { "${it.first}: ${it.second}" }
                                            clipboard.setText(AnnotatedString(cleanCopy.ifBlank { res.extractedJson }))
                                            statusBanner = "Copied key facts to clipboard."
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy Facts")
                                        }
                                    }
                                    if (parsedFacts.isNotEmpty()) {
                                        parsedFacts.forEach { (label, value) ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = value,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = formatReadablePageText(res.extractedJson),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 4: /v1/batch/scrape (Parallel Multi-URL Scraper)
                // =============================================================
                if (selectedTab == 4) {
                    item {
                        OutlinedTextField(
                            value = batchUrlsText,
                            onValueChange = { batchUrlsText = it },
                            label = { Text("URLs to Batch Scrape (one per line, up to 15)") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_batch_urls_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            enabled = !isRunning && batchUrlsText.isNotBlank(),
                            onClick = {
                                isRunning = true
                                val urls = batchUrlsText.lines().map { it.trim() }.filter { it.isNotBlank() }
                                statusBanner = "Batch scraping ${urls.size} URLs in parallel..."
                                scope.launch {
                                    val results = PivaFirecrawlEngine.batchScrape(urls, onlyMainContent = onlyMainContent)
                                    batchResults = results
                                    isRunning = false
                                    val okCount = results.count { it.success }
                                    statusBanner = "Batch complete: $okCount/${results.size} pages scraped."
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_run_batch_button")
                        ) {
                            Text("Run Parallel Batch Scrape")
                        }
                    }
                    if (batchResults.isNotEmpty()) {
                        item {
                            FilledTonalButton(
                                onClick = {
                                    val okPages = batchResults.filter { it.success }
                                    okPages.forEach { p -> onIndexScrapedPage(p.metadata.title, p.url, p.markdown) }
                                    statusBanner = "Indexed ${okPages.size} batch pages into Piva Search DB!"
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Index All Successful Pages (${batchResults.count { it.success }})")
                            }
                        }
                        items(batchResults, key = { it.url }) { res ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(res.metadata.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (res.success) "${res.metadata.wordCount} words • ${res.metadata.latencyMs}ms" else (res.errorMessage ?: "Failed"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (res.success) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                                    )
                                    if (res.markdown.isNotBlank()) {
                                        Text(res.markdown.replace("\n", " ").take(180), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                // =============================================================
                // TAB 5: LIVE WEB SEARCH + PARALLEL FULL-PAGE SCRAPE & SUMMARY
                // =============================================================
                if (selectedTab == 5) {
                    item {
                        OutlinedTextField(
                            value = searchScrapeQuery,
                            onValueChange = { searchScrapeQuery = it },
                            label = { Text("Search & Deep-Read Topic") },
                            placeholder = { Text("e.g., how solar panels work, best Nepal trekking routes") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_web_search_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            enabled = !isRunning && searchScrapeQuery.isNotBlank(),
                            onClick = {
                                isRunning = true
                                statusBanner = "Searching live web & reading full pages for \"$searchScrapeQuery\"…"
                                scope.launch {
                                    val bundle = PivaFirecrawlEngine.liveSearchAndScrape(
                                        query = searchScrapeQuery,
                                        limit = 5,
                                        useAiSummary = true
                                    )
                                    searchScrapeBundle = bundle
                                    isRunning = false
                                    statusBanner = if (bundle.scrapedPages.isNotEmpty()) {
                                        "Read ${bundle.scrapedPages.size} full pages • ${bundle.authenticImages.size} images • ${bundle.latencyMs}ms"
                                    } else {
                                        "No live pages returned for \"$searchScrapeQuery\". Try a broader query."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("firecrawl_run_web_search_button")
                        ) {
                            Icon(Icons.Default.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Search, Read & Summarize")
                        }
                    }

                    searchScrapeBundle?.let { bundle ->
                        if (bundle.fastSummary.summaryText.isNotBlank()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Synthesized Summary for \"${bundle.query}\"",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = formatReadablePageText(bundle.fastSummary.summaryText),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(
                                                onClick = {
                                                    bundle.scrapedPages.forEach { p ->
                                                        onIndexScrapedPage(p.metadata.title, p.url, p.markdown)
                                                    }
                                                    statusBanner = "Indexed ${bundle.scrapedPages.size} scraped articles into Piva Search!"
                                                }
                                            ) {
                                                Text("Index All (${bundle.scrapedPages.size})")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val topUrl = bundle.scrapedPages.firstOrNull()?.url.orEmpty()
                                                    onSendToOpenClaw(topUrl, "Deep research summary for: ${bundle.query}")
                                                }
                                            ) {
                                                Text("Ask AI Agent")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(bundle.scrapedPages, key = { it.url }) { page ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = page.metadata.title.ifBlank { page.metadata.domain },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${page.metadata.domain} • ${page.metadata.wordCount} words • ${page.images.size} imgs • ${page.videos.size} videos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = formatReadablePageText(page.markdown).take(220),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onOpenUrlInBrowser(page.metadata.title, page.url) }) {
                                            Text("Open Live")
                                        }
                                        FilledTonalButton(onClick = {
                                            onIndexScrapedPage(page.metadata.title, page.url, page.markdown)
                                            statusBanner = "Saved \"${page.metadata.title}\" to Piva Search!"
                                        }) {
                                            Text("Save to Index")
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

private fun formatReadablePageText(raw: String): String {
    return raw
        .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
        .replace(Regex("""\[([^\]]+)]\(([^)]+)\)"""), "$1")
        .replace(Regex("""(?m)^#{1,6}\s+"""), "")
        .replace("**", "")
        .replace("__", "")
        .replace("```", "")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
}

private fun parseJsonToReadableKeyFacts(rawJson: String): List<Pair<String, String>> {
    val trimmed = rawJson.trim()
    if (!trimmed.startsWith("{")) return emptyList()
    return runCatching {
        val obj = org.json.JSONObject(trimmed)
        val out = mutableListOf<Pair<String, String>>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k) ?: continue
            val prettyKey = k.replace("_", " ").replace("-", " ")
                .split(" ").filter { it.isNotBlank() }
                .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
            val prettyVal = when (v) {
                is org.json.JSONArray -> {
                    (0 until v.length()).mapNotNull { idx ->
                        v.opt(idx)?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    }.joinToString("\n• ", prefix = if (v.length() > 1) "• " else "")
                }
                is org.json.JSONObject -> {
                    val subKeys = v.keys()
                    buildList {
                        while (subKeys.hasNext()) {
                            val sk = subKeys.next()
                            add("${sk.replace("_", " ").replaceFirstChar { it.uppercase() }}: ${v.optString(sk)}")
                        }
                    }.joinToString("\n")
                }
                else -> v.toString().trim()
            }
            if (prettyVal.isNotBlank() && prettyVal != "null" && prettyVal != "[]") {
                out.add(prettyKey to prettyVal)
            }
        }
        out
    }.getOrDefault(emptyList())
}
