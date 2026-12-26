package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.remote.CloudSearchDocument
import com.example.data.remote.PivaCategoryPill
import com.example.data.remote.PivaPlatformFilter
import com.example.data.remote.PivaRankingWeights
import com.example.data.remote.PivaSearchBotEngine
import com.example.data.remote.PivaSearchLens
import com.example.data.remote.PivaSortMode
import com.example.data.remote.PivaTimeRangeFilter
import com.example.data.remote.RankedPivaDocument
import com.example.data.remote.SynthesizedTopSummary
import kotlin.math.roundToInt

/**
 * Top Bar Category/Source Filter Pills (`All`, `Web & Reference`, `Social Media`, `Maps & Places`),
 * Sort Mode (`Ranked`, `Most Trusted`, `Newest`), Search Lenses (`Universal`, `Encyclopedia`, `Finance`, `Health`, `Tech`, `Gov/News`),
 * Interactive Multi-Signal Ranking Weight Tuner, Platform Filters, and `+ Crawl URL / Seed Data` Studio trigger.
 */
@Composable
fun PivaCategoryFilterPillsBar(
    activePill: PivaCategoryPill,
    indexedDocCount: Int,
    onSelectPill: (PivaCategoryPill) -> Unit,
    onOpenCrawlAndSeedModal: () -> Unit,
    onQuickSeedNepal: () -> Unit,
    activeSortMode: PivaSortMode = PivaSortMode.RANKED,
    onSelectSortMode: (PivaSortMode) -> Unit = {},
    activePlatformFilter: PivaPlatformFilter = PivaPlatformFilter.ALL,
    onSelectPlatformFilter: (PivaPlatformFilter) -> Unit = {},
    activeTimeRangeFilter: PivaTimeRangeFilter = PivaTimeRangeFilter.ANY_TIME,
    onSelectTimeRangeFilter: (PivaTimeRangeFilter) -> Unit = {},
    activeSearchLens: PivaSearchLens = PivaSearchLens.BALANCED,
    onSelectSearchLens: (PivaSearchLens) -> Unit = {},
    rankingWeights: PivaRankingWeights = PivaRankingWeights(),
    onUpdateRankingWeights: (PivaRankingWeights) -> Unit = {},
    cloudSearchDocuments: List<CloudSearchDocument> = emptyList(),
    onQuickSeedTopic: (String) -> Unit = {},
    onApplyOperatorShortcut: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showRankingTuner by remember { mutableStateOf(false) }
    var showAnalyticsDashboard by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: Primary Category Pills (All, Web & Reference, Social Media, Maps & Places) + Sort Modes + Analytics/Tuner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PivaCategoryPill.entries.forEach { pill ->
                val isSelected = activePill == pill
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectPill(pill) },
                    label = {
                        Text(
                            text = pill.label,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = when (pill) {
                                PivaCategoryPill.ALL -> Icons.Default.Public
                                PivaCategoryPill.WEB_REFERENCE -> Icons.Default.MenuBook
                                PivaCategoryPill.SOCIAL_MEDIA -> Icons.Default.Share
                                PivaCategoryPill.MAPS_PLACES -> Icons.Default.LocationOn
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("piva_category_pill_${pill.id}")
                )
            }

            PivaSortMode.entries.forEach { mode ->
                val selected = activeSortMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSortMode(mode) },
                    label = {
                        Text(
                            text = "Sort: ${mode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("piva_sort_mode_${mode.id}")
                )
            }

            Surface(
                onClick = { showRankingTuner = !showRankingTuner },
                color = if (showRankingTuner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("toggle_ranking_tuner_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Tune Ranking Engine",
                        tint = if (showRankingTuner) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (showRankingTuner) "Hide Rank Tuner" else "Rank Tuner",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (showRankingTuner) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Surface(
                onClick = { showAnalyticsDashboard = !showAnalyticsDashboard },
                color = if (showAnalyticsDashboard) Color(0xFF059669) else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("toggle_recharts_analytics_dashboard_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "Search Analytics Dashboard",
                        tint = if (showAnalyticsDashboard) Color.White else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (showAnalyticsDashboard) "Hide Analytics" else "Analytics",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (showAnalyticsDashboard) Color.White else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        // Row 2: Platform Filters (All, Wikipedia, Britannica, Websites, YouTube, X, LinkedIn, Facebook, Maps) + Search Lenses
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PivaPlatformFilter.entries.forEach { plat ->
                val selected = activePlatformFilter == plat
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPlatformFilter(plat) },
                    label = {
                        Text(
                            text = plat.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }

            PivaSearchLens.entries.forEach { lens ->
                val isSelected = activeSearchLens == lens
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectSearchLens(lens) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.FilterCenterFocus,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "Lens: ${lens.label}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("piva_search_lens_${lens.id}")
                )
            }

            PivaTimeRangeFilter.entries.forEach { tr ->
                val selected = activeTimeRangeFilter == tr
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTimeRangeFilter(tr) },
                    label = {
                        Text(
                            text = tr.label,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        // Expandable Interactive Multi-Signal Ranking Weight Tuner & 1-Tap Query Operators Panel
        AnimatedVisibility(visible = showRankingTuner) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        RoundedCornerShape(16.dp)
                    )
                    .testTag("piva_ranking_tuner_card")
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Interactive Multi-Signal Ranking Weight Customizer",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeSearchLens.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                onUpdateRankingWeights(PivaRankingWeights())
                                onSelectSearchLens(PivaSearchLens.BALANCED)
                            }
                        ) {
                            Text("Reset Defaults", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    // 1. Relevance Weight Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "BM25 Lexical Relevance & Exact Phrase Weight",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${(rankingWeights.relevanceWeight * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = rankingWeights.relevanceWeight,
                            onValueChange = {
                                onUpdateRankingWeights(rankingWeights.copy(relevanceWeight = it))
                            },
                            valueRange = 0.1f..0.9f
                        )
                    }

                    // 2. Authority & Trust Weight Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Domain Authority & Trust Verification Weight",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${(rankingWeights.authorityWeight * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = rankingWeights.authorityWeight,
                            onValueChange = {
                                onUpdateRankingWeights(rankingWeights.copy(authorityWeight = it))
                            },
                            valueRange = 0.1f..0.9f
                        )
                    }

                    // 3. Freshness Weight Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Freshness & Evergreen Reference Weight",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${(rankingWeights.freshnessWeight * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = rankingWeights.freshnessWeight,
                            onValueChange = {
                                onUpdateRankingWeights(rankingWeights.copy(freshnessWeight = it))
                            },
                            valueRange = 0.05f..0.7f
                        )
                    }

                    // 4. Custom Domain Pin / Boost Input
                    OutlinedTextField(
                        value = rankingWeights.customBoostDomain,
                        onValueChange = {
                            onUpdateRankingWeights(rankingWeights.copy(customBoostDomain = it))
                        },
                        label = {
                            Text("Pin / Boost Custom Domain (e.g. wikipedia.org, cnbc.com, mayoclinic.org, nepal.gov.np)")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // 5. 1-Tap Search Power Operators & Bang Shortcuts
                    Text(
                        text = "1-Tap Power Search Operators & Domain Scopes:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickOperators = listOf(
                            "site:wikipedia.org" to "Wikipedia Only",
                            "site:britannica.com" to "Britannica Only",
                            "site:.gov" to "Official .Gov",
                            "site:investopedia.com" to "Investopedia",
                            "site:mayoclinic.org" to "Mayo Clinic",
                            "!w" to "!w Bang",
                            "!yt" to "!yt Video",
                            "!map" to "!map Places"
                        )
                        quickOperators.forEach { (op, label) ->
                            AssistChip(
                                onClick = { onApplyOperatorShortcut(op) },
                                label = {
                                    Text(
                                        text = "$label ($op)",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Expandable Interactive Data Visualization Dashboard (Recharts & Compose Canvas Telemetry)
        AnimatedVisibility(visible = showAnalyticsDashboard) {
            PivaAnalyticsVisualizationDashboardCard(
                documents = cloudSearchDocuments,
                onTriggerLiveCrawlBurst = { topic -> onQuickSeedTopic(topic) }
            )
        }
    }
}

/**
 * Top AI/Synthesized Summary Card displayed at the top of search results:
 * Synthesizes an overview and key bullet points from top-ranked sources with numbered citations,
 * Multi-Source Consensus Verification Matrix, Expand/Collapse toggle, Copy Summary, Export Markdown Dossier,
 * and 1-Tap Related Follow-Up Search Chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaSynthesizedSummaryTopCard(
    summary: SynthesizedTopSummary,
    totalRankedCount: Int,
    onOpenSourceInReader: (title: String, url: String, domain: String) -> Unit,
    onOpenSourceInFullBrowser: ((title: String, url: String, domain: String) -> Unit)? = null,
    onSelectFollowUpQuery: (String) -> Unit = {},
    aiEnhancedSummary: String? = null,
    aiVerificationReport: com.example.data.remote.GroundedVerificationReport? = null,
    isGeneratingAiSummary: Boolean = false,
    onRequestAiEnhancedSummary: (() -> Unit)? = null,
    websitesForFollowUp: List<com.example.data.WebsiteSearchResult> = emptyList(),
    summaryImages: List<com.example.data.ImageSearchResult> = emptyList(),
    latestNewsItems: List<com.example.data.NewsSearchResult> = emptyList(),
    verifiedNewsrooms: List<com.example.data.MasterDirectorySite> = emptyList(),
    modifier: Modifier = Modifier
) {
    var expanded by remember(summary.query) { mutableStateOf(false) }
    var copiedFeedback by remember(summary.query) { mutableStateOf(false) }
    var exportedDossierFeedback by remember(summary.query) { mutableStateOf(false) }
    var followUpInput by remember(summary.query) { mutableStateOf("") }
    var isAnsweringFollowUp by remember(summary.query) { mutableStateOf(false) }
    var useGeminiForFollowUp by remember(summary.query) { mutableStateOf(false) }
    var followUpTurns by remember(summary.query) {
        mutableStateOf<List<com.example.data.remote.FollowUpResearchTurn>>(emptyList())
    }
    val followUpScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val summaryContext = LocalContext.current
    val openLiveDestination = onOpenSourceInFullBrowser ?: onOpenSourceInReader

    val galleryVisuals = remember(summaryImages, latestNewsItems, websitesForFollowUp) {
        val seen = LinkedHashSet<String>()
        buildList {
            summaryImages.forEach { img ->
                val thumb = img.thumbnailUrl.ifBlank { img.imageUrl }
                if (thumb.startsWith("http") && seen.add(thumb.lowercase())) {
                    add(
                        Triple(
                            thumb,
                            img.title.ifBlank { img.domain },
                            Triple(img.title.ifBlank { img.domain }, img.sourcePageUrl.ifBlank { img.imageUrl }, img.domain)
                        )
                    )
                }
            }
            latestNewsItems.forEach { news ->
                val thumb = news.imageUrl.orEmpty()
                if (thumb.startsWith("http") && seen.add(thumb.lowercase())) {
                    add(
                        Triple(
                            thumb,
                            news.authorOrOutlet.ifBlank { news.domain },
                            Triple(news.title, news.url, news.domain)
                        )
                    )
                }
            }
            websitesForFollowUp.forEach { site ->
                val thumb = site.thumbnailUrl.orEmpty()
                if (thumb.startsWith("http") && seen.add(thumb.lowercase())) {
                    add(
                        Triple(
                            thumb,
                            site.domain,
                            Triple(site.title, site.url, site.domain)
                        )
                    )
                }
            }
        }.take(6)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        ),
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .testTag("piva_synthesized_summary_top_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Badge Row + Copy Summary & Export Research Dossier Actions (Responsive FlowRow)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Multi-Source Summary ($totalRankedCount Sources)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = {
                            val fullText = buildString {
                                appendLine(summary.headline)
                                appendLine(summary.overviewParagraph)
                                summary.keyBulletPoints.forEach { appendLine("• $it") }
                                summary.citations.forEach { appendLine("[${it.index}] ${it.title} (${it.url})") }
                            }
                            clipboardManager.setText(AnnotatedString(fullText))
                            copiedFeedback = true
                        },
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("copy_summary_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (copiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy summary",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (copiedFeedback) "Copied!" else "Copy Summary",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val markdownDossier = buildString {
                                appendLine("# Piva Search Research Dossier: ${summary.headline}")
                                appendLine("**Fact-Check Consensus:** ${summary.factCheckVerdict}")
                                appendLine()
                                appendLine("## Executive Overview")
                                appendLine(summary.overviewParagraph)
                                appendLine()
                                appendLine("## Key Cross-Verified Findings")
                                summary.keyBulletPoints.forEach { appendLine("- $it") }
                                appendLine()
                                appendLine("## Verified Source Citations")
                                summary.citations.forEach {
                                    appendLine("${it.index}. **${it.title}** (${it.domain} • Trust ${it.trustScore}/100) — ${it.url}")
                                }
                            }
                            clipboardManager.setText(AnnotatedString(markdownDossier))
                            exportedDossierFeedback = true
                        },
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("export_dossier_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (exportedDossierFeedback) Icons.Default.Check else Icons.Default.FormatQuote,
                                contentDescription = "Export Markdown Dossier",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (exportedDossierFeedback) "MD Exported!" else "Export MD",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            // Multi-Source Trust Consensus & Cross-Verification Matrix Banner
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = summary.factCheckVerdict,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF059669)
                    )
                }
            }

            // Topic Headline
            Text(
                text = summary.headline,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Live Visual Gallery Strip (Images from Live Media, Newsrooms & Crawled Pages)
            if (galleryVisuals.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("summary_visual_gallery_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    galleryVisuals.forEachIndexed { idx, (thumbUrl, label, target) ->
                        Surface(
                            onClick = { openLiveDestination(target.first, target.second, target.third) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .width(116.dp)
                                .height(76.dp)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                    RoundedCornerShape(14.dp)
                                )
                                .testTag("summary_visual_thumb_$idx")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(summaryContext)
                                        .data(thumbUrl)
                                        .crossfade(true)
                                        .setHeader("User-Agent", PivaSearchBotEngine.USER_AGENT)
                                        .build(),
                                    contentDescription = target.first,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                            )
                                        )
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Main Synthesized Overview Paragraph (richer default depth for immediate readability)
            Text(
                text = summary.overviewParagraph,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (expanded) 26 else 7,
                overflow = TextOverflow.Ellipsis
            )

            // 1-Tap AI Deep Executive Summarizer (Gemini 4 Hydrogen Streaming)
            if (onRequestAiEnhancedSummary != null) {
                if (aiEnhancedSummary != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                RoundedCornerShape(14.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isGeneratingAiSummary) "AI Deep Summary (Streaming…)" else "AI Executive Brief (Live Grounded)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TextButton(
                                    onClick = onRequestAiEnhancedSummary,
                                    enabled = !isGeneratingAiSummary,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Refresh", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            aiVerificationReport?.let { report ->
                                PivaAiVerificationStatusPill(report = report)
                            }
                            Text(
                                text = aiEnhancedSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = { if (!isGeneratingAiSummary) onRequestAiEnhancedSummary() },
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .testTag("ai_deep_summary_trigger_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isGeneratingAiSummary) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Synthesize with Piva AI",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isGeneratingAiSummary) {
                                    "Synthesizing with Piva AI…"
                                } else {
                                    "Synthesize with Piva AI (On-Demand)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Key Findings with Clickable Verified Live Citation Pills ([1], [2], ...)
            val citedItems = if (summary.inlineCitedClaims.isNotEmpty()) {
                summary.inlineCitedClaims
            } else {
                summary.keyBulletPoints.mapIndexed { i, pt -> pt to (i + 1) }
            }
            val visibleCitedPoints = if (expanded) citedItems else citedItems.take(3)
            if (visibleCitedPoints.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                        .padding(12.dp)
                ) {
                    visibleCitedPoints.forEachIndexed { idx, (point, citationNum) ->
                        val citationObj = summary.citations.firstOrNull { it.index == citationNum }
                            ?: summary.citations.getOrNull(idx)
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(15.dp)
                            )
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (citationObj != null) {
                                Surface(
                                    onClick = {
                                        val openLive = onOpenSourceInFullBrowser ?: onOpenSourceInReader
                                        openLive(citationObj.title, citationObj.url, citationObj.domain)
                                    },
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("summary_inline_citation_${citationObj.index}_$idx")
                                ) {
                                    Text(
                                        text = "[${citationObj.index}]",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Structured Quick Facts Grid (extracted live from crawled pages & infoboxes)
            if (summary.structuredFactRows.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_structured_facts_strip")
                ) {
                    summary.structuredFactRows.take(if (expanded) 6 else 4).forEach { (label, value) ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                RoundedCornerShape(10.dp)
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    text = label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 170.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live Verified Data / Cross-Source Comparison Table
            if (summary.comparisonTableHeaders.isNotEmpty() && summary.comparisonTableRows.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
                            RoundedCornerShape(14.dp)
                        )
                        .testTag("summary_live_comparison_table")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (summary.tableSourceCaption.isNotBlank()) {
                            Text(
                                text = summary.tableSourceCaption,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Column {
                                // Table Header Row
                                Row(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    summary.comparisonTableHeaders.forEachIndexed { colIdx, header ->
                                        Text(
                                            text = header,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(if (colIdx == 1) 185.dp else 112.dp)
                                        )
                                    }
                                }
                                // Table Data Rows
                                val visibleRows = if (expanded) summary.comparisonTableRows else summary.comparisonTableRows.take(3)
                                visibleRows.forEachIndexed { rowIdx, cells ->
                                    val rowCitation = summary.citations.getOrNull(rowIdx)
                                    val rowBg = if (rowIdx % 2 == 1) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    } else {
                                        Color.Transparent
                                    }
                                    Surface(
                                        onClick = {
                                            if (rowCitation != null) {
                                                val openLive = onOpenSourceInFullBrowser ?: onOpenSourceInReader
                                                openLive(rowCitation.title, rowCitation.url, rowCitation.domain)
                                            }
                                        },
                                        color = rowBg
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            cells.forEachIndexed { colIdx, cellVal ->
                                                Text(
                                                    text = cellVal,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = if (colIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (colIdx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.width(if (colIdx == 1) 185.dp else 112.dp)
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

            // Optional PlaceMeta Strip
            AnimatedVisibility(visible = expanded && summary.primaryPlaceMeta != null) {
                summary.primaryPlaceMeta?.let { place ->
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${place.category} • ★ ${place.rating} • GPS: ${"%.4f".format(place.lat)}° N, ${"%.4f".format(place.lng)}° E",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${place.address} (${place.hours})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Direct Clickable Live Original Sources (opens the actual live website in Full Browser Mode)
            if (summary.citations.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Live Original Sources (Tap to Browse Website)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        summary.citations.take(6).forEach { citation ->
                            Surface(
                                onClick = {
                                    val openLive = onOpenSourceInFullBrowser ?: onOpenSourceInReader
                                    openLive(citation.title, citation.url, citation.domain)
                                },
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .widthIn(min = 148.dp, max = 236.dp)
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .testTag("summary_live_source_chip_${citation.index}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PivaSmartFavicon(
                                        domain = citation.domain,
                                        size = 18.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = citation.domain,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = citation.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open live website ${citation.domain}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Clean "Read more / Expand" Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Synthesized from $totalRankedCount cross-verified sources (${summary.consensusScorePercent}% consensus)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("summary_read_more_expand_toggle")
                ) {
                    Text(
                        text = if (expanded) "Collapse" else "Read more / Expand",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Citation-Grounded Multi-Turn Follow-Up Research Composer
            val starterPrompts = remember(summary.query, summary.citations.size) {
                com.example.data.remote.PivaFollowUpResearchEngine.generateStarterFollowUpPrompts(
                    baseQuery = summary.query,
                    citationsCount = summary.citations.size
                )
            }
            fun submitFollowUp(questionText: String) {
                val cleaned = questionText.trim()
                if (cleaned.isBlank() || isAnsweringFollowUp) return
                followUpInput = ""
                followUpScope.launch {
                    isAnsweringFollowUp = true
                    val baseTurn = com.example.data.remote.PivaFollowUpResearchEngine.answerFollowUpQuestion(
                        baseQuery = summary.query,
                        followUpQuestion = cleaned,
                        existingWebsites = websitesForFollowUp,
                        allowLiveRefinementCrawl = true
                    )
                    val finalTurn = if (useGeminiForFollowUp) {
                        val cloudDocs = websitesForFollowUp.take(5).map { w ->
                            com.example.data.remote.CloudSearchDocument(
                                id = w.id,
                                url = w.url,
                                canonicalUrl = w.url,
                                domain = w.domain,
                                title = w.title,
                                snippet = w.snippet,
                                sourceType = "web",
                                platform = w.domain
                            )
                        }
                        val geminiText = runCatching {
                            com.example.data.remote.PivaAiAssistantAndResearchEngine.generateAiEnhancedSearchSummary(
                                query = "${summary.query}: $cleaned",
                                topDocs = cloudDocs
                            )
                        }.getOrNull()?.takeIf { it.isNotBlank() }
                        if (geminiText != null) {
                            baseTurn.copy(synthesizedAnswer = geminiText)
                        } else {
                            baseTurn
                        }
                    } else {
                        baseTurn
                    }
                    followUpTurns = followUpTurns + finalTurn
                    isAnsweringFollowUp = false
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        RoundedCornerShape(14.dp)
                    )
                    .testTag("followup_research_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (useGeminiForFollowUp) {
                                "Ask Follow-Up (Piva AI + Live Citations)"
                            } else {
                                "Ask Follow-Up (Fast Live Citations)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = useGeminiForFollowUp,
                            onClick = { useGeminiForFollowUp = !useGeminiForFollowUp },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Toggle Piva AI follow-up",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text("Piva AI", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("followup_gemini_toggle_chip")
                        )
                    }

                    if (followUpTurns.isNotEmpty()) {
                        followUpTurns.takeLast(4).forEachIndexed { turnIdx, turn ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Q: ${turn.question}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = turn.synthesizedAnswer,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (turn.citedEvidence.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            turn.citedEvidence.forEach { ev ->
                                                Surface(
                                                    onClick = {
                                                        val openLive = onOpenSourceInFullBrowser ?: onOpenSourceInReader
                                                        openLive(ev.sourceTitle, ev.sourceUrl, ev.sourceDomain)
                                                    },
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("followup_citation_${turnIdx}_${ev.citationIndex}")
                                                ) {
                                                    Text(
                                                        text = "[${ev.citationIndex}] ${ev.sourceDomain}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val activeSuggestions = followUpTurns.lastOrNull()?.suggestedNextQuestions?.ifEmpty { starterPrompts } ?: starterPrompts
                        activeSuggestions.take(3).forEachIndexed { idx, prompt ->
                            FilterChip(
                                selected = false,
                                onClick = { submitFollowUp(prompt) },
                                label = { Text(prompt, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                modifier = Modifier.testTag("followup_starter_chip_$idx")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = followUpInput,
                            onValueChange = { followUpInput = it },
                            placeholder = { Text("Ask a follow-up with live citations…", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("followup_question_input")
                        )
                        Button(
                            onClick = { submitFollowUp(followUpInput) },
                            enabled = followUpInput.isNotBlank() && !isAnsweringFollowUp,
                            modifier = Modifier.testTag("followup_ask_button")
                        ) {
                            if (isAnsweringFollowUp) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Ask", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // 1-Tap Related Follow-Up Search Chips
            if (summary.relatedFollowUpQueries.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Deep Dive:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    summary.relatedFollowUpQueries.forEach { followUp ->
                        Surface(
                            onClick = { onSelectFollowUpQuery(followUp) },
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                RoundedCornerShape(10.dp)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = followUp,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Live Preview Result Card with platform badge, source type, trust badge, timestamp,
 * query-highlighted live excerpt/image/place details, 1-tap domain filter, Quick-Peek Preview Modal trigger,
 * and direct in-app Reader action.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaLivePreviewResultCard(
    rankedDoc: RankedPivaDocument,
    rankPosition: Int,
    isBookmarked: Boolean,
    onOpenInReader: (title: String, url: String, sourceNode: String) -> Unit,
    onToggleBookmark: (CloudSearchDocument) -> Unit,
    onOpenSandboxPreview: (CloudSearchDocument) -> Unit = {},
    highlightQuery: String = "",
    onFilterByDomain: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val doc = rankedDoc.document
    val context = LocalContext.current
    var showWhyRankedBreakdown by remember { mutableStateOf(false) }
    var showQuickPeekDialog by remember { mutableStateOf(false) }

    val platformLabel = when (doc.platform.lowercase()) {
        "wikipedia" -> "Wikipedia • Encyclopedia"
        "britannica" -> "Britannica • Encyclopedia"
        "youtube" -> "YouTube • Video"
        "x" -> "X (Twitter) • Social"
        "facebook" -> "Facebook • Social"
        "linkedin" -> "LinkedIn • Social"
        "maps" -> "Piva Maps & Places"
        else -> "Website • ${doc.domain}"
    }

    val platformBadgeColor = when (doc.sourceType.lowercase()) {
        "encyclopedia" -> Color(0xFF2563EB)
        "news" -> Color(0xFFD97706)
        "social" -> Color(0xFF7C3AED)
        "map" -> Color(0xFF059669)
        else -> Color(0xFF0284C7)
    }

    if (showQuickPeekDialog) {
        PivaQuickPeekPreviewDialog(
            rankedDoc = rankedDoc,
            platformLabel = platformLabel,
            onOpenFullReader = {
                showQuickPeekDialog = false
                onOpenInReader(doc.title, doc.canonicalUrl.ifBlank { doc.url }, platformLabel)
            },
            onFilterByDomain = {
                showQuickPeekDialog = false
                onFilterByDomain(doc.domain)
            },
            onDismiss = { showQuickPeekDialog = false }
        )
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable {
                onOpenInReader(doc.title, doc.canonicalUrl.ifBlank { doc.url }, platformLabel)
            }
            .testTag("piva_live_preview_card_$rankPosition")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Top Row: Platform Badge + SourceType Pill + Verified Trust Indicator + Bookmark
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
                    PivaSmartFavicon(
                        domain = doc.domain,
                        size = 18.dp
                    )

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = doc.previewMeta?.siteName?.ifBlank { platformLabel } ?: platformLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified Trust Source",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = "${doc.domain} • ${doc.authorOrHandle.ifBlank { rankedDoc.trustTierLabel }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = platformBadgeColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${doc.sourceType.uppercase()} • ${rankedDoc.scores.trustScore}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = platformBadgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    var showDomainMenu by remember { mutableStateOf(false) }
                    val currentPref = com.example.data.PivaBrowserEcosystemStore.getDomainPreferenceAction(doc.domain)

                    IconButton(
                        onClick = { onToggleBookmark(doc) }
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Save result",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showDomainMenu = true },
                            modifier = Modifier.testTag("result_domain_menu_live_$rankPosition")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Domain ranking options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = showDomainMenu,
                            onDismissRequest = { showDomainMenu = false }
                        ) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Boost ${doc.domain}") },
                                onClick = {
                                    com.example.data.PivaBrowserEcosystemStore.setDomainPreference(doc.domain, "BOOST")
                                    showDomainMenu = false
                                }
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Block ${doc.domain}") },
                                onClick = {
                                    com.example.data.PivaBrowserEcosystemStore.setDomainPreference(doc.domain, "BLOCK")
                                    showDomainMenu = false
                                }
                            )
                            if (currentPref != null) {
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text("Reset domain rule ($currentPref)") },
                                    onClick = {
                                        com.example.data.PivaBrowserEcosystemStore.removeDomainPreference(doc.domain)
                                        showDomainMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Title + Query-Highlighted Snippet + Optional Preview Thumbnail
            val highlightedSnippet = remember(doc.snippet, highlightQuery) {
                buildHighlightedSnippet(doc.snippet, highlightQuery)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = highlightedSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val previewImg = doc.previewMeta?.imageUrl.orEmpty()
                if (previewImg.startsWith("http")) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(previewImg)
                            .crossfade(true)
                            .setHeader("User-Agent", PivaSearchBotEngine.USER_AGENT)
                            .build(),
                        contentDescription = doc.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }

            // 3. Live Preview Metadata Banner
            doc.previewMeta?.liveExcerpt?.takeIf { it.isNotBlank() }?.let { liveExcerpt ->
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE PREVIEW: ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = liveExcerpt,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 4. Optional Maps & Places Metadata Card (`placeMeta`)
            doc.placeMeta?.let { place ->
                Surface(
                    color = Color(0xFF059669).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF059669),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${place.category} • ★ ${place.rating}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF059669)
                            )
                            Text(
                                text = "(${"%.4f".format(place.lat)}, ${"%.4f".format(place.lng)})",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Text(
                            text = "Address: ${place.address}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Hours: ${place.hours}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 5. Clean Footer: Publication date & direct Open Post link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = doc.publishedAt.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = {
                        onOpenInReader(doc.title, doc.canonicalUrl.ifBlank { doc.url }, platformLabel)
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("piva_card_open_preview_$rankPosition")
                ) {
                    Text(
                        text = "Open Post",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Expandable Multi-Signal Ranking Transparency Panel
            AnimatedVisibility(visible = showWhyRankedBreakdown) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Why This Rank • Multi-Signal & Trust Breakdown:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Final Rank: ${rankedDoc.scores.finalRankScore}/100 (Relevance ${rankedDoc.scores.relevance} • Authority ${rankedDoc.scores.authority} • Trust ${rankedDoc.scores.trustScore} • Freshness ${rankedDoc.scores.freshness})",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                        rankedDoc.whyRankedHigh.forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Canonical URL: ${doc.canonicalUrl} • SHA-256: ${doc.contentHash.take(20)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun buildHighlightedSnippet(snippet: String, rawQuery: String): AnnotatedString {
    val tokens = rawQuery.trim()
        .lowercase()
        .split(Regex("\\s+"))
        .map { it.trim('"', '\'', ',', '.') }
        .filter { it.length >= 3 && !it.startsWith("site:") && !it.startsWith("!") }
        .distinct()

    if (tokens.isEmpty()) return AnnotatedString(snippet)

    return buildAnnotatedString {
        val pattern = Regex(tokens.joinToString("|") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
        var lastIndex = 0
        for (match in pattern.findAll(snippet)) {
            if (match.range.first > lastIndex) {
                append(snippet.substring(lastIndex, match.range.first))
            }
            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                append(match.value)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < snippet.length) {
            append(snippet.substring(lastIndex))
        }
    }
}

@Composable
private fun PivaQuickPeekPreviewDialog(
    rankedDoc: RankedPivaDocument,
    platformLabel: String,
    onOpenFullReader: () -> Unit,
    onFilterByDomain: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val doc = rankedDoc.document
    val clipboardManager = LocalClipboardManager.current
    var activeCitationStyle by remember { mutableStateOf("APA") }
    var copiedCiteFeedback by remember { mutableStateOf(false) }

    val formattedCitation = remember(doc, activeCitationStyle) {
        PivaSearchBotEngine.formatAcademicCitation(doc, activeCitationStyle)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("piva_quick_peek_dialog")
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quick-Peek Live Preview • $platformLabel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${doc.domain} • SHA-256: ${doc.contentHash.take(16)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close quick peek")
                    }
                }

                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    text = doc.snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (doc.summaryPoints.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "Extracted Key Points (${doc.summaryPoints.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    doc.summaryPoints.forEach { pt ->
                        Text(
                            text = "• $pt",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                HorizontalDivider()
                Text(
                    text = "Trust Tier: ${rankedDoc.trustTierLabel} (Trust ${rankedDoc.scores.trustScore}/100 • Final Score ${rankedDoc.scores.finalRankScore}/100)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                rankedDoc.trustReasons.forEach { tr ->
                    Text(
                        text = "✓ $tr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                // Academic & Research Citation Generator (APA / MLA / BibTeX)
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("APA", "MLA", "BIBTEX").forEach { style ->
                            FilterChip(
                                selected = activeCitationStyle == style,
                                onClick = {
                                    activeCitationStyle = style
                                    copiedCiteFeedback = false
                                },
                                label = {
                                    Text(
                                        text = "Cite $style",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(formattedCitation))
                            copiedCiteFeedback = true
                        }
                    ) {
                        Icon(
                            imageVector = if (copiedCiteFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = "Copy citation",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (copiedCiteFeedback) "Citation Copied!" else "Copy Citation",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formattedCitation,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onFilterByDomain,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Focus ${doc.domain}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onOpenFullReader,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Open Full Reader")
                    }
                }
            }
        }
    }
}
