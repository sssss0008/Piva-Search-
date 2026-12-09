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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
        // Row 1: Primary Source Filter Pills + "+ Crawl URL / Seed Data" + Quick Dataset Seeds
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

            FilledTonalButton(
                onClick = onOpenCrawlAndSeedModal,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("open_crawl_seed_modal_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AddLink,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "+ Crawl URL / Seed Studio ($indexedDocCount)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            AssistChip(
                onClick = onQuickSeedNepal,
                label = {
                    Text(
                        text = "Seed 'Nepal'",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                },
                modifier = Modifier.testTag("quick_seed_nepal_chip")
            )

            AssistChip(
                onClick = { onQuickSeedTopic("Finance & Markets") },
                label = {
                    Text(
                        text = "Seed 'Finance'",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )

            AssistChip(
                onClick = { onQuickSeedTopic("Health & Mayo Clinic") },
                label = {
                    Text(
                        text = "Seed 'Health & Mayo'",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )

            AssistChip(
                onClick = { onQuickSeedTopic("Artificial Intelligence") },
                label = {
                    Text(
                        text = "Seed 'AI & Tech'",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            )
        }

        // Row 2: Search Lenses (Universal, Encyclopedia, Finance, Health, Tech, Gov/News) + Live Ranking Weight Tuner Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                        text = if (showRankingTuner) "Hide Rank Tuner" else "Tune Ranker & Operators",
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
                        contentDescription = "Recharts Analytics Dashboard",
                        tint = if (showAnalyticsDashboard) Color.White else MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (showAnalyticsDashboard) "Hide Analytics Dashboard" else "Recharts & Traffic Analytics",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (showAnalyticsDashboard) Color.White else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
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
        }

        // Row 3: Sort Modes (`Ranked`, `Most Trusted`, `Newest`) + Platform Filters + PWA/Firestore Status Indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Firestore Online • PWA Active",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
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
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("piva_sort_mode_${mode.id}")
                )
            }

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
    onSelectFollowUpQuery: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var expanded by remember(summary.query) { mutableStateOf(false) }
    var copiedFeedback by remember(summary.query) { mutableStateOf(false) }
    var exportedDossierFeedback by remember(summary.query) { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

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
            // Top Badge Row + Copy Summary & Export Research Dossier Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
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
                            text = "Synthesized Multi-Source Overview ($totalRankedCount Sources)",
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
                    summary.verifiedSourceBreakdown.forEach { (sourceType, count) ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "$sourceType: $count",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Topic Headline
            Text(
                text = summary.headline,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Main Synthesized Overview Paragraph
            Text(
                text = summary.overviewParagraph,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (expanded) 20 else 4,
                overflow = TextOverflow.Ellipsis
            )

            // Key Bullet Points
            val visiblePoints = if (expanded) summary.keyBulletPoints else summary.keyBulletPoints.take(3)
            if (visiblePoints.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                        .padding(12.dp)
                ) {
                    visiblePoints.forEach { point ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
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

            // Numbered Source Citations Row + "Read more / Expand" Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    summary.citations.forEach { citation ->
                        Surface(
                            onClick = {
                                onOpenSourceInReader(citation.title, citation.url, citation.domain)
                            },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(10.dp)
                                )
                                .testTag("summary_citation_chip_${citation.index}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "[${citation.index}]",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${citation.domain} (${citation.trustScore}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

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
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(platformBadgeColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (doc.sourceType) {
                                "encyclopedia" -> Icons.Default.MenuBook
                                "social" -> if (doc.platform == "youtube") Icons.Default.PlayCircleFilled else Icons.Default.Share
                                "map" -> Icons.Default.LocationOn
                                else -> Icons.Default.Language
                            },
                            contentDescription = null,
                            tint = platformBadgeColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }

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

                    IconButton(
                        onClick = { onToggleBookmark(doc) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Save result",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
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

            // 5. Footer: Timestamp, "Why this rank" inspector, "Quick Peek + Cite" modal button & "Read Post" button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()).weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = doc.publishedAt.take(10),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        onClick = { showWhyRankedBreakdown = !showWhyRankedBreakdown },
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Why #${rankPosition + 1} (${rankedDoc.scores.finalRankScore})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        onClick = { showQuickPeekDialog = true },
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("piva_card_quick_peek_$rankPosition")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Quick Peek & Cite",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                TextButton(
                    onClick = {
                        onOpenInReader(doc.title, doc.canonicalUrl.ifBlank { doc.url }, platformLabel)
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("piva_card_open_preview_$rankPosition")
                ) {
                    Text(
                        text = "Read Post",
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
