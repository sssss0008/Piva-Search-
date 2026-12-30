package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import com.example.ui.icons.PivaIcons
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
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontStyle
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
 * Renders structured ChatGPT/Claude-style summary prose:
 * - Parses Markdown section headers (`**Overview**`, `## Heading`) into crisp bold subheadings
 * - Parses bullet lines (`• `, `- `, `* `) into aligned bullet rows with inline `**bold**` spans
 * - Renders multi-paragraph blocks with clean readable spacing and zero raw markdown asterisks or `[1][2][3]` numbers
 */
internal sealed interface SummaryProseBlock {
    data class Heading(val text: String) : SummaryProseBlock
    data class Paragraph(val text: String) : SummaryProseBlock
    data class Bullet(val text: String) : SummaryProseBlock
    data class NumberedStep(val number: String, val text: String) : SummaryProseBlock
    data class CodeBlock(val language: String, val code: String) : SummaryProseBlock
    data class MarkdownTable(val headers: List<String>, val rows: List<List<String>>) : SummaryProseBlock
    data object Divider : SummaryProseBlock
}

internal fun parseSummaryProseBlocks(rawText: String): List<SummaryProseBlock> {
    val cleaned = com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(rawText)
        .replace("\r\n", "\n")
    val rawLines = cleaned.split("\n")
    val blocks = mutableListOf<SummaryProseBlock>()
    val numberedRegex = Regex("""^(\d{1,2})[.)]\s+(.+)$""")
    var i = 0
    while (i < rawLines.size) {
        val line = rawLines[i].trim()
        if (line.isBlank()) {
            i++
            continue
        }
        // Fenced code block ```lang ... ```
        if (line.startsWith("```")) {
            val lang = line.removePrefix("```").trim().ifBlank { "code" }
            val codeBuf = StringBuilder()
            i++
            while (i < rawLines.size && !rawLines[i].trim().startsWith("```")) {
                if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                codeBuf.append(rawLines[i])
                i++
            }
            if (i < rawLines.size && rawLines[i].trim().startsWith("```")) i++
            val codeText = codeBuf.toString().trimEnd()
            if (codeText.isNotBlank()) {
                blocks.add(SummaryProseBlock.CodeBlock(lang, codeText))
            }
            continue
        }
        // Markdown table block | A | B |
        if (line.startsWith("|") && line.endsWith("|") && line.count { it == '|' } >= 3) {
            val tableLines = mutableListOf<String>()
            while (i < rawLines.size) {
                val tl = rawLines[i].trim()
                if (tl.startsWith("|") && tl.count { it == '|' } >= 2) {
                    tableLines.add(tl)
                    i++
                } else {
                    break
                }
            }
            val parsedRows = tableLines
                .filterNot { tl ->
                    val stripped = tl.replace("|", "").replace("-", "").replace(":", "").trim()
                    stripped.isEmpty()
                }
                .map { tl ->
                    tl.trim('|').split("|").map { it.trim().replace("**", "") }
                }
                .filter { it.isNotEmpty() }
            if (parsedRows.size >= 2) {
                blocks.add(SummaryProseBlock.MarkdownTable(parsedRows.first(), parsedRows.drop(1)))
                continue
            } else if (parsedRows.size == 1) {
                blocks.add(SummaryProseBlock.Paragraph(parsedRows.first().joinToString(" • ")))
                continue
            }
        }
        // Divider line
        if (line == "---" || line == "***" || line == "___") {
            blocks.add(SummaryProseBlock.Divider)
            i++
            continue
        }
        val isMarkdownHeading = line.startsWith("### ") || line.startsWith("## ") || line.startsWith("# ")
        val isStandaloneBoldHeading = line.startsWith("**") && line.endsWith("**") &&
            line.length in 5..72 && !line.substring(2, line.length - 2).contains("**")
        val isBullet = line.startsWith("• ") || line.startsWith("- ") || line.startsWith("* ")
        val numberedMatch = numberedRegex.matchEntire(line)

        when {
            isMarkdownHeading -> {
                blocks.add(SummaryProseBlock.Heading(line.trimStart('#', ' ').replace("**", "").trim()))
            }
            isStandaloneBoldHeading -> {
                blocks.add(SummaryProseBlock.Heading(line.removePrefix("**").removeSuffix("**").trimEnd(':').trim()))
            }
            isBullet -> {
                val body = line.drop(2).trim()
                if (body.isNotBlank()) blocks.add(SummaryProseBlock.Bullet(body))
            }
            numberedMatch != null -> {
                blocks.add(SummaryProseBlock.NumberedStep(numberedMatch.groupValues[1], numberedMatch.groupValues[2].trim()))
            }
            else -> {
                blocks.add(SummaryProseBlock.Paragraph(line))
            }
        }
        i++
    }
    return blocks
}

@Composable
internal fun PivaFormattedSummaryProse(
    text: String,
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    val blocks = remember(text) { parseSummaryProseBlocks(text) }
    val visibleBlocks = if (expanded) blocks else blocks.take(96)
    val clipboard = LocalClipboardManager.current
    val inlineCodeBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    val inlineCodeFg = MaterialTheme.colorScheme.onSecondaryContainer

    fun parseRichInlineAnnotated(raw: String): AnnotatedString = buildAnnotatedString {
        var idx = 0
        val n = raw.length
        while (idx < n) {
            // Bold **...**
            if (idx + 1 < n && raw[idx] == '*' && raw[idx + 1] == '*') {
                val close = raw.indexOf("**", idx + 2)
                if (close != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(raw.substring(idx + 2, close))
                    }
                    idx = close + 2
                    continue
                }
            }
            // Inline code `...`
            if (raw[idx] == '`') {
                val close = raw.indexOf('`', idx + 1)
                if (close != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = inlineCodeBg,
                            color = inlineCodeFg,
                            fontSize = 13.sp
                        )
                    ) {
                        append(" ${raw.substring(idx + 1, close)} ")
                    }
                    idx = close + 1
                    continue
                }
            }
            // Italic *...* (single asterisk)
            if (raw[idx] == '*' && (idx + 1 < n && raw[idx + 1] != ' ' && raw[idx + 1] != '*')) {
                val close = raw.indexOf('*', idx + 1)
                if (close != -1 && close > idx + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(raw.substring(idx + 1, close))
                    }
                    idx = close + 1
                    continue
                }
            }
            append(raw[idx])
            idx++
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        visibleBlocks.forEachIndexed { idx, block ->
            when (block) {
                is SummaryProseBlock.Heading -> {
                    Text(
                        text = block.text,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = if (idx == 0) 0.dp else 6.dp)
                    )
                }
                is SummaryProseBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = parseRichInlineAnnotated(block.text),
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is SummaryProseBlock.NumberedStep -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = block.number,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Text(
                            text = parseRichInlineAnnotated(block.text),
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is SummaryProseBlock.CodeBlock -> {
                    var copiedCode by remember(block.code) { mutableStateOf(false) }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                RoundedCornerShape(12.dp)
                            )
                            .testTag("summary_code_block_$idx")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = block.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Surface(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(block.code))
                                        copiedCode = true
                                    },
                                    color = Color.Transparent,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (copiedCode) Icons.Default.Check else Icons.Default.ContentCopy,
                                            contentDescription = "Copy code",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (copiedCode) "Copied" else "Copy",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = block.code,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 19.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                is SummaryProseBlock.MarkdownTable -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                RoundedCornerShape(12.dp)
                            )
                            .testTag("summary_markdown_table_$idx")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                block.headers.forEach { h ->
                                    Text(
                                        text = h,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.widthIn(min = 96.dp, max = 180.dp)
                                    )
                                }
                            }
                            block.rows.forEachIndexed { rIdx, row ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                Row(
                                    modifier = Modifier
                                        .background(
                                            if (rIdx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                            else Color.Transparent
                                        )
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    row.forEach { cell ->
                                        Text(
                                            text = cell,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.widthIn(min = 96.dp, max = 180.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is SummaryProseBlock.Divider -> {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                is SummaryProseBlock.Paragraph -> {
                    Text(
                        text = parseRichInlineAnnotated(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * Top AI/Synthesized Summary Card displayed at the top of search results:
 * Synthesizes an overview and key bullet points from top-ranked sources with collapsible Sources drawer,
 * Multi-Source Consensus Verification Matrix, Expand/Collapse toggle, Copy Summary, Export Markdown Dossier,
 * and 1-Tap Related Follow-Up Search Chips.
 */
enum class PivaSummaryDisplayMode(val label: String) {
    QUICK("Quick"),
    KEY_POINTS("Key Points"),
    DETAILED("Detailed")
}

internal fun extractQuickTldrSummary(rawText: String, maxChars: Int = 280): String {
    val cleaned = rawText
        .replace(Regex("""(?m)^#+\s*.*$"""), " ")
        .replace("**", "")
        .replace(Regex("""\s+"""), " ")
        .trim()
    if (cleaned.length <= maxChars) return cleaned
    val sentences = cleaned.split(Regex("""(?<=[.!?])\s+""")).filter { it.isNotBlank() }
    val sb = StringBuilder()
    for (s in sentences) {
        if (sb.isNotEmpty() && sb.length + s.length + 1 > maxChars) break
        if (sb.isNotEmpty()) sb.append(' ')
        sb.append(s)
        if (sb.length >= 140) break
    }
    return sb.toString().ifBlank { cleaned.take(maxChars).substringBeforeLast(' ') + "…" }
}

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
    queryVerificationReport: com.example.data.QueryVerificationReport? = null,
    isGeneratingAiSummary: Boolean = false,
    onRequestAiEnhancedSummary: (() -> Unit)? = null,
    websitesForFollowUp: List<com.example.data.WebsiteSearchResult> = emptyList(),
    summaryImages: List<com.example.data.ImageSearchResult> = emptyList(),
    summaryVideos: List<com.example.data.VideoSearchResult> = emptyList(),
    onOpenVideo: ((com.example.data.VideoSearchResult) -> Unit)? = null,
    latestNewsItems: List<com.example.data.NewsSearchResult> = emptyList(),
    verifiedNewsrooms: List<com.example.data.MasterDirectorySite> = emptyList(),
    isReadingTopPages: Boolean = false,
    queryUnderstanding: com.example.data.PivaQueryUnderstandingResult? = null,
    coverageAssessment: com.example.data.PivaCoverageAssessment? = null,
    modifier: Modifier = Modifier
) {
    var summaryMode by remember(summary.query) { mutableStateOf(PivaSummaryDisplayMode.DETAILED) }
    var expanded by remember(summary.query) { mutableStateOf(false) }
    var showSourcesDrawer by remember(summary.query) { mutableStateOf(false) }
    var tableExpanded by remember(summary.query) { mutableStateOf(false) }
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
    var isReadingAloud by remember(summary.query) { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    val ttsEngine = remember(summaryContext) {
        var holder: TextToSpeech? = null
        holder = runCatching {
            TextToSpeech(summaryContext.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching { holder?.language = java.util.Locale.US }
                    ttsReady = true
                }
            }
        }.getOrNull()
        holder
    }
    DisposableEffect(summary.query) {
        onDispose {
            runCatching { ttsEngine?.stop() }
            isReadingAloud = false
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ttsEngine?.stop()
                ttsEngine?.shutdown()
            }
        }
    }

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
        }.take(12)
    }

    val galleryVideos = remember(summaryVideos) {
        val seen = LinkedHashSet<String>()
        summaryVideos.filter { vid ->
            vid.videoPageUrl.startsWith("http") &&
                vid.title.isNotBlank() &&
                seen.add(vid.videoPageUrl.lowercase().substringBefore("#"))
        }.take(10)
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
                            imageVector = PivaIcons.PivaAi,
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
                            val activeAnswerRaw = aiEnhancedSummary
                                ?.takeIf { it.length >= 40 && !it.startsWith("Synthesizing", ignoreCase = true) }
                                ?: summary.overviewParagraph
                            val cleanOverviewCopy = com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(activeAnswerRaw)
                                .replace("**", "")
                            val fullText = buildString {
                                appendLine(summary.headline)
                                appendLine(cleanOverviewCopy)
                                summary.keyBulletPoints.forEach {
                                    appendLine("• ${com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(it)}")
                                }
                            }
                            clipboardManager.setText(AnnotatedString(fullText))
                            copiedFeedback = true
                        },
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_summary_button")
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

                    // Voice Read-Aloud Toggle (Android TextToSpeech)
                    Surface(
                        onClick = {
                            if (isReadingAloud) {
                                runCatching { ttsEngine?.stop() }
                                isReadingAloud = false
                            } else if (ttsReady && ttsEngine != null) {
                                val activeAnswerRaw = aiEnhancedSummary
                                    ?.takeIf { it.length >= 40 && !it.startsWith("Synthesizing", ignoreCase = true) }
                                    ?: summary.overviewParagraph
                                val speakText = buildString {
                                    append(summary.headline).append(". ")
                                    append(
                                        com.example.data.PivaMultiDocSummarizerEngine
                                            .stripBracketCitations(activeAnswerRaw)
                                            .replace("**", "")
                                            .take(1400)
                                    )
                                }
                                runCatching {
                                    ttsEngine.speak(speakText, TextToSpeech.QUEUE_FLUSH, null, "piva_summary_${summary.query.hashCode()}")
                                    isReadingAloud = true
                                }
                            }
                        },
                        color = if (isReadingAloud) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("read_aloud_summary_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isReadingAloud) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isReadingAloud) "Stop reading summary aloud" else "Listen to summary",
                                tint = if (isReadingAloud) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isReadingAloud) "Stop" else "Listen",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isReadingAloud) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // One-Tap System Share Summary
                    Surface(
                        onClick = {
                            val activeAnswerRaw = aiEnhancedSummary
                                ?.takeIf { it.length >= 40 && !it.startsWith("Synthesizing", ignoreCase = true) }
                                ?: summary.overviewParagraph
                            val shareBody = buildString {
                                appendLine(summary.headline)
                                appendLine()
                                appendLine(
                                    com.example.data.PivaMultiDocSummarizerEngine
                                        .stripBracketCitations(activeAnswerRaw)
                                        .replace("**", "")
                                )
                                summary.citations.take(3).forEach { cit ->
                                    appendLine("• ${cit.title}: ${cit.url}")
                                }
                            }
                            runCatching {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, summary.headline)
                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                summaryContext.startActivity(Intent.createChooser(sendIntent, "Share Summary"))
                            }
                        },
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("share_summary_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share summary",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Share",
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("export_dossier_button")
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
                    if (isReadingTopPages) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.8.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Reading top pages for full synthesis…",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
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
            }

            // Topic Headline + Intent / Concept Context
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = summary.headline,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (queryUnderstanding != null) {
                    val conceptNote = queryUnderstanding.semanticConceptAliases.firstOrNull()?.let { alias ->
                        if (!summary.query.contains(alias, ignoreCase = true)) " • Concept: ${alias.replaceFirstChar { it.uppercase() }}" else ""
                    }.orEmpty()
                    Text(
                        text = "${queryUnderstanding.primaryIntention.label} • ${queryUnderstanding.topicDomain}$conceptNote",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Summary Mode Switcher: Quick | Key Points | Detailed
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("summary_mode_switcher_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PivaSummaryDisplayMode.entries.forEach { mode ->
                    val isSelected = summaryMode == mode
                    FilterChip(
                        selected = isSelected,
                        onClick = { summaryMode = mode },
                        label = {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("summary_mode_${mode.name.lowercase()}")
                    )
                }
            }

            // Ambiguity Disambiguation Chips (e.g. "Apple" -> Apple Inc. vs Apple Fruit; "Jordan" -> Country vs Michael Jordan)
            if (queryUnderstanding != null && queryUnderstanding.ambiguityDetected && queryUnderstanding.disambiguationChoices.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.50f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_disambiguation_strip")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Multiple meanings detected — refine your focus:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            queryUnderstanding.disambiguationChoices.forEachIndexed { idx, choice ->
                                Surface(
                                    onClick = { onSelectFollowUpQuery(choice.disambiguatedQuery) },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .testTag("disambiguation_choice_$idx")
                                ) {
                                    Text(
                                        text = "${choice.label} (${choice.entityType.label})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Low-Coverage Transparency Notice (never hallucinate when reliable sources are sparse)
            if (coverageAssessment != null && coverageAssessment.isInsufficient && coverageAssessment.limitationNotice != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_low_coverage_notice")
                ) {
                    Text(
                        text = coverageAssessment.limitationNotice,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Live Visual Gallery Strip (Shown in Detailed mode; hidden in compact Quick/Key Points modes)
            if (summaryMode == PivaSummaryDisplayMode.DETAILED && galleryVisuals.isNotEmpty()) {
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

            // Related Videos Strip Directly Below Images (Shown in Detailed mode)
            if (summaryMode == PivaSummaryDisplayMode.DETAILED && galleryVideos.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_video_gallery_section"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayCircleFilled,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Related Videos",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("summary_video_gallery_strip"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        galleryVideos.forEachIndexed { idx, video ->
                            Surface(
                                onClick = {
                                    if (onOpenVideo != null) {
                                        onOpenVideo(video)
                                    } else {
                                        openLiveDestination(video.title, video.videoPageUrl, video.sourceNode)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .width(172.dp)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .testTag("summary_video_card_$idx")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(94.dp)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.surfaceVariant,
                                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                                    )
                                                )
                                            )
                                    ) {
                                        if (video.thumbnailUrl.startsWith("http")) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(summaryContext)
                                                    .data(video.thumbnailUrl)
                                                    .crossfade(true)
                                                    .setHeader("User-Agent", PivaSearchBotEngine.USER_AGENT)
                                                    .build(),
                                                contentDescription = video.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        // Subtle dark vignette for crisp play icon & duration contrast
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            Color.Black.copy(alpha = 0.08f),
                                                            Color.Black.copy(alpha = 0.48f)
                                                        )
                                                    )
                                                )
                                        )
                                        // Centered Play Badge
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.62f),
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayCircleFilled,
                                                    contentDescription = "Play ${video.title}",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                        // Duration chip (bottom-right)
                                        if (video.durationOrFormat.isNotBlank()) {
                                            Surface(
                                                color = Color.Black.copy(alpha = 0.78f),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = video.durationOrFormat,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = video.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = video.creator.ifBlank { video.sourceNode },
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
            }

            // Unified ChatGPT/Claude-Style Structured Answer Body (Instant Multi-Paragraph -> Live Piva AI Upgrade)
            val cleanOverviewText = remember(summary.overviewParagraph) {
                com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(summary.overviewParagraph)
            }
            val hasRealAiAnswer = remember(aiEnhancedSummary) {
                val t = aiEnhancedSummary?.trim().orEmpty()
                t.length >= 40 &&
                    !t.startsWith("Synthesizing", ignoreCase = true) &&
                    !t.startsWith("Reading full pages", ignoreCase = true) &&
                    !t.contains("quota", ignoreCase = true) &&
                    !t.contains("unable to reach", ignoreCase = true) &&
                    !t.contains("do not contain enough information to confirm", ignoreCase = true)
            }
            val cleanAiText = remember(aiEnhancedSummary, hasRealAiAnswer) {
                if (hasRealAiAnswer) {
                    com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(aiEnhancedSummary.orEmpty())
                } else ""
            }

            val activeProseText = if (hasRealAiAnswer) cleanAiText else cleanOverviewText
            if (summaryMode == PivaSummaryDisplayMode.QUICK) {
                val tldrText = remember(activeProseText) { extractQuickTldrSummary(activeProseText) }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_quick_tldr_block")
                ) {
                    Text(
                        text = tldrText,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else if (summaryMode == PivaSummaryDisplayMode.DETAILED) {
                if (hasRealAiAnswer) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                RoundedCornerShape(16.dp)
                            )
                            .testTag("piva_ai_structured_answer_block")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    if (isGeneratingAiSummary) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = PivaIcons.PivaAi,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isGeneratingAiSummary) {
                                            "Answering \"${summary.query}\"…"
                                        } else {
                                            "Answer for \"${summary.query}\""
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (onRequestAiEnhancedSummary != null) {
                                    TextButton(
                                        onClick = onRequestAiEnhancedSummary,
                                        enabled = !isGeneratingAiSummary,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Refresh", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            queryVerificationReport?.let { qv ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("verified_query_banner")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Query verified",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    val verifiedText = buildString {
                                        if (qv.wasSpellCorrected) {
                                            append("Verified query: \"${qv.verifiedQuery}\" (from \"${qv.originalQuery}\")")
                                        } else {
                                            append("Verified query: \"${qv.verifiedQuery}\"")
                                        }
                                        if (qv.verifiedDomainCount > 0) {
                                            append(" • ${qv.verifiedDomainCount} verified sources")
                                        }
                                    }
                                    Text(
                                        text = verifiedText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            aiVerificationReport?.let { report ->
                                PivaAiVerificationStatusPill(report = report)
                            }
                            PivaFormattedSummaryProse(
                                text = cleanAiText,
                                expanded = expanded
                            )
                        }
                    }
                } else {
                    queryVerificationReport?.let { qv ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("verified_query_banner")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Query verified",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (qv.wasSpellCorrected) {
                                    "Verified query: \"${qv.verifiedQuery}\" • ${qv.verifiedDomainCount} sources"
                                } else {
                                    "Verified query: \"${qv.verifiedQuery}\" • ${qv.verifiedDomainCount} sources"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    // Instant Multi-Paragraph Extractive Overview (displays immediately in <30ms)
                    PivaFormattedSummaryProse(
                        text = cleanOverviewText,
                        expanded = expanded
                    )

                    if (onRequestAiEnhancedSummary != null) {
                        if (isGeneratingAiSummary) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("ai_summary_refining_banner")
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Refining structured answer with Piva AI…",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } else {
                            Surface(
                                onClick = onRequestAiEnhancedSummary,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .testTag("ai_deep_summary_trigger_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = PivaIcons.PivaAi,
                                        contentDescription = "Synthesize deeper answer with Piva AI",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Synthesize Deeper Answer with Piva AI",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Key Findings (Unified: extract from upgraded full-page AI answer when present, avoid duplicate bullet stacking in Detailed mode!)
            val aiExtractedBullets = remember(cleanAiText, hasRealAiAnswer) {
                if (!hasRealAiAnswer) emptyList()
                else parseSummaryProseBlocks(cleanAiText)
                    .mapNotNull { blk ->
                        when (blk) {
                            is SummaryProseBlock.Bullet -> blk.text.replace("**", "").trim()
                            is SummaryProseBlock.NumberedStep -> "${blk.number}. ${blk.text.replace("**", "").trim()}"
                            else -> null
                        }
                    }
                    .filter { it.length >= 16 }
                    .distinct()
            }
            val cleanBullets = remember(aiExtractedBullets, summary.keyBulletPoints, summary.inlineCitedClaims) {
                val raw = if (aiExtractedBullets.size >= 3) {
                    aiExtractedBullets
                } else if (summary.keyBulletPoints.isNotEmpty()) {
                    summary.keyBulletPoints
                } else {
                    summary.inlineCitedClaims.map { it.first }
                }
                raw.map { com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(it) }
                    .filter { it.isNotBlank() }
                    .distinct()
            }
            val visibleBullets = when (summaryMode) {
                PivaSummaryDisplayMode.QUICK -> emptyList()
                PivaSummaryDisplayMode.KEY_POINTS -> cleanBullets.take(12)
                // In Detailed mode, if the full-page AI answer already rendered its own bullet points, avoid duplicate bullet clutter below it!
                PivaSummaryDisplayMode.DETAILED -> if (hasRealAiAnswer && aiExtractedBullets.size >= 3) {
                    emptyList()
                } else {
                    if (expanded) cleanBullets else cleanBullets.take(8)
                }
            }
            if (visibleBullets.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                        .padding(12.dp)
                        .testTag("summary_key_points_block")
                ) {
                    visibleBullets.forEach { point ->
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
                                    .padding(top = 3.dp)
                                    .size(15.dp)
                            )
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Explore Subtopics Strip (e.g. Geography, Population, Economy, History, Government, Culture for Country Overviews)
            if (queryUnderstanding != null && queryUnderstanding.subtopics.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("summary_subtopics_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val entityPrefix = queryUnderstanding.mainEntity.name.ifBlank { summary.headline }
                    queryUnderstanding.subtopics.take(6).forEachIndexed { idx, subtopic ->
                        Surface(
                            onClick = { onSelectFollowUpQuery("$entityPrefix $subtopic") },
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
                                    RoundedCornerShape(18.dp)
                                )
                                .testTag("summary_subtopic_chip_$idx")
                        ) {
                            Text(
                                text = subtopic.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // Expanded Structured Quick Facts Grid (6 facts by default, up to 10 when expanded)
            if (summary.structuredFactRows.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_structured_facts_strip")
                ) {
                    summary.structuredFactRows.take(if (expanded || tableExpanded) 10 else 6).forEach { (label, value) ->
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
                                    text = com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(value),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 178.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Expanded Metrics & Cross-Source Comparison Table (6 rows visible by default, expandable up to 12)
            if (summary.comparisonTableHeaders.isNotEmpty() && summary.comparisonTableRows.isNotEmpty()) {
                val isTableFull = expanded || tableExpanded
                val visibleRows = if (isTableFull) summary.comparisonTableRows else summary.comparisonTableRows.take(6)
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = summary.tableSourceCaption.ifBlank {
                                    "Key Metrics & Source Comparison (${summary.comparisonTableRows.size} entries)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (summary.comparisonTableRows.size > 6) {
                                TextButton(
                                    onClick = { tableExpanded = !tableExpanded },
                                    modifier = Modifier.testTag("summary_table_expand_toggle")
                                ) {
                                    Text(
                                        text = if (isTableFull) "Show Less" else "Expand All (${summary.comparisonTableRows.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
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
                                            modifier = Modifier.width(
                                                when (colIdx) {
                                                    0 -> 132.dp
                                                    1 -> 215.dp
                                                    else -> 88.dp
                                                }
                                            )
                                        )
                                    }
                                }
                                // Table Data Rows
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
                                                val cleanCell = com.example.data.PivaMultiDocSummarizerEngine.stripBracketCitations(cellVal)
                                                Text(
                                                    text = cleanCell,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = if (colIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (colIdx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.width(
                                                        when (colIdx) {
                                                            0 -> 132.dp
                                                            1 -> 215.dp
                                                            else -> 88.dp
                                                        }
                                                    )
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

            // ChatGPT / Claude-Style Collapsible "Sources" Pill + Action Bar (Sources HIDDEN by default until user taps!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (summary.citations.isNotEmpty()) {
                    Surface(
                        onClick = { showSourcesDrawer = !showSourcesDrawer },
                        color = if (showSourcesDrawer) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .testTag("summary_sources_drawer_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                summary.citations.take(3).forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PivaSmartFavicon(
                                            domain = c.domain,
                                            size = 14.dp
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Sources (${summary.citations.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = if (showSourcesDrawer) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showSourcesDrawer) "Hide sources" else "View sources",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "$totalRankedCount verified results",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("summary_read_more_expand_toggle")
                ) {
                    Text(
                        text = if (expanded) "Show less" else "Read more",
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

            // Expandable ChatGPT/Claude-Style Sources List (Only displayed when user explicitly taps "Sources")
            AnimatedVisibility(visible = showSourcesDrawer && summary.citations.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .testTag("summary_sources_drawer_list")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Cited Sources",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        summary.citations.take(10).forEach { citation ->
                            Surface(
                                onClick = {
                                    val openLive = onOpenSourceInFullBrowser ?: onOpenSourceInReader
                                    openLive(citation.title, citation.url, citation.domain)
                                },
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("summary_live_source_chip_${citation.index}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PivaSmartFavicon(
                                        domain = citation.domain,
                                        size = 18.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = citation.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = citation.domain,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open ${citation.domain}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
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
                                    imageVector = PivaIcons.PivaAi,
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

    val platformLabel = when {
        doc.platform.equals("wikipedia", true) || doc.domain.contains("wikipedia.org", true) -> "Wikipedia • Encyclopedia"
        doc.platform.equals("britannica", true) || doc.domain.contains("britannica.com", true) -> "Britannica • Encyclopedia"
        doc.platform.equals("youtube", true) || doc.domain.contains("youtube.com", true) -> "YouTube • Video"
        doc.platform.equals("x", true) || doc.domain.contains("x.com", true) || doc.domain.contains("twitter.com", true) -> "X (Twitter) • Social"
        doc.platform.equals("facebook", true) || doc.domain.contains("facebook.com", true) -> "Facebook • Social"
        doc.platform.equals("linkedin", true) || doc.domain.contains("linkedin.com", true) -> "LinkedIn • Social"
        doc.domain.contains("reddit.com", true) -> "Reddit • Social Post"
        doc.domain.contains("bsky.app", true) -> "Bluesky • Live Post"
        doc.domain.contains("mastodon", true) -> "Mastodon • Fediverse"
        doc.domain.contains("lemmy", true) -> "Lemmy • Community"
        doc.domain.contains("instagram.com", true) -> "Instagram • Photos & Reels"
        doc.domain.contains("tiktok.com", true) -> "TikTok • Short Video"
        doc.domain.contains("threads.net", true) -> "Threads • Social"
        doc.domain.contains("pinterest.com", true) -> "Pinterest • Visuals"
        doc.domain.contains("quora.com", true) -> "Quora • Community Q&A"
        doc.domain.contains("twitch.tv", true) -> "Twitch • Live Stream"
        doc.domain.contains("substack.com", true) -> "Substack • Creator Post"
        doc.domain.contains("medium.com", true) -> "Medium • Creator Article"
        doc.platform.equals("maps", true) -> "Piva Maps & Places"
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            text = if (doc.authorOrHandle.isNotBlank()) {
                                "${doc.domain} • ${doc.authorOrHandle}"
                            } else {
                                doc.domain
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {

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
