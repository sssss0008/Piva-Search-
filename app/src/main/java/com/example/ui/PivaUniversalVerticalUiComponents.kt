package com.example.ui

import com.example.ui.icons.PivaIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PivaSourceRegistryStore
import com.example.data.PivaUniversalVerticalRegistry
import com.example.data.PivaVerticalId
import com.example.data.RoutedUniversalQuery
import com.example.data.SourceAccessMethod
import com.example.data.VerticalCardMetadata
import com.example.data.WebsiteSearchResult
import kotlin.math.roundToInt

/**
 * Scrollable Horizontal Universal Topic Picker Bar + "More Topics (50)" trigger.
 * Supports automatic routing ("All") or pinning any of the 50 specialist verticals.
 */
@Composable
fun PivaUniversalTopicNavBar(
    selectedVertical: PivaVerticalId?,
    detectedVertical: PivaVerticalId? = null,
    onSelectVertical: (PivaVerticalId?) -> Unit,
    onOpenAll50Topics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val featuredVerticals = remember(selectedVertical) {
        val base = PivaVerticalId.entries.filter { it.isFeaturedInTopBar }
        if (selectedVertical != null && selectedVertical !in base) {
            listOf(selectedVertical) + base
        } else {
            base
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedVertical == null,
            onClick = { onSelectVertical(null) },
            label = {
                Text(
                    text = if (selectedVertical == null && detectedVertical != null) {
                        "All • Auto: ${detectedVertical.shortLabel}"
                    } else {
                        "All Topics"
                    },
                    fontWeight = if (selectedVertical == null) FontWeight.Bold else FontWeight.Medium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            modifier = Modifier.testTag("vertical_pill_all")
        )

        featuredVerticals.forEach { vertical ->
            val isSelected = selectedVertical == vertical
            val accent = Color(vertical.accentColorHex)
            FilterChip(
                selected = isSelected,
                onClick = { onSelectVertical(if (isSelected) null else vertical) },
                label = {
                    Text(
                        text = vertical.shortLabel,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                } else null,
                modifier = Modifier.testTag("vertical_pill_${vertical.id}")
            )
        }

        AssistChip(
            onClick = onOpenAll50Topics,
            label = {
                Text(
                    text = "More Topics (${PivaVerticalId.entries.size})",
                    fontWeight = FontWeight.Bold
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = "Explore all 50 vertical topics",
                    modifier = Modifier.size(16.dp)
                )
            },
            modifier = Modifier.testTag("vertical_pill_more_50")
        )
    }
}

/**
 * Searchable Modal Explorer for all 50 Specialist Verticals (grouped cleanly by domain).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaAll50TopicsDialog(
    selectedVertical: PivaVerticalId?,
    onSelectVertical: (PivaVerticalId?) -> Unit,
    onDismiss: () -> Unit
) {
    var searchFilter by remember { mutableStateOf("") }
    val grouped = remember(searchFilter) {
        val q = searchFilter.trim().lowercase()
        PivaVerticalId.entries
            .filter { v ->
                q.isBlank() ||
                    v.displayName.lowercase().contains(q) ||
                    v.id.lowercase().contains(q) ||
                    v.group.lowercase().contains(q)
            }
            .groupBy { it.group }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("all_50_topics_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Universal 50-Vertical Directory",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Pick a specialist search index or leave on All for automatic topic routing.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("all_50_topics_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close topics directory")
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchFilter,
                        onValueChange = { searchFilter = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text("Filter 50 topics (e.g., Health, Jobs, AI, Travel, Legal)…") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("all_50_topics_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedVertical != null) "Pinned: ${selectedVertical.displayName}" else "Mode: Auto-Detect All 50 Verticals",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (selectedVertical != null) {
                            TextButton(
                                onClick = {
                                    onSelectVertical(null)
                                    onDismiss()
                                }
                            ) {
                                Text("Reset to Auto")
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    grouped.entries.forEachIndexed { groupIdx, (groupName, verticals) ->
                        item(key = "topic_group_${groupName}_$groupIdx") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "$groupName (${verticals.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    verticals.forEach { vertical ->
                                        val isSelected = selectedVertical == vertical
                                        val cfg = PivaUniversalVerticalRegistry.verticalRegistry[vertical]
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                onSelectVertical(vertical)
                                                onDismiss()
                                            },
                                            label = {
                                                Text(
                                                    text = "${vertical.displayName}${if ((cfg?.authorityDomains?.size ?: 0) > 0) " (${cfg?.authorityDomains?.size})" else ""}",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag("topic_directory_chip_${vertical.id}")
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

/**
 * Expandable Home Screen Universal Topic Grid + Power-User Operator Helper Chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaHomeVerticalTopicExplorerCard(
    selectedVertical: PivaVerticalId?,
    onSelectVertical: (PivaVerticalId?) -> Unit,
    onOpenAll50Topics: () -> Unit,
    onInsertOperator: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedGrid by remember { mutableStateOf(false) }
    val primaryTopics = remember {
        listOf(
            PivaVerticalId.HEALTH,
            PivaVerticalId.ECOMMERCE,
            PivaVerticalId.EDUCATION,
            PivaVerticalId.CODING,
            PivaVerticalId.FINANCE,
            PivaVerticalId.NEWS,
            PivaVerticalId.JOBS,
            PivaVerticalId.TRAVEL
        )
    }
    val secondaryTopics = remember {
        listOf(
            PivaVerticalId.RESEARCH,
            PivaVerticalId.SOCIAL,
            PivaVerticalId.AI_ML,
            PivaVerticalId.CYBERSECURITY,
            PivaVerticalId.SPORTS,
            PivaVerticalId.GOVERNMENT_LEGAL,
            PivaVerticalId.BUSINESS,
            PivaVerticalId.DATASETS
        )
    }
    val operatorHelpers = remember {
        listOf(
            "topic:health" to "Health",
            "topic:coding" to "Coding",
            "topic:ecommerce" to "Shopping",
            "filetype:pdf" to "PDFs",
            "remote:true" to "Remote Jobs",
            "free:true" to "Free Courses"
        )
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_vertical_topic_explorer_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Specialist Search Verticals (50 Topics)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (selectedVertical != null) {
                                "Pinned vertical: ${selectedVertical.displayName}"
                            } else {
                                "Auto-routes every query across specialist indexes"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TextButton(
                    onClick = { expandedGrid = !expandedGrid },
                    modifier = Modifier.testTag("home_toggle_expand_topics")
                ) {
                    Text(if (expandedGrid) "Less" else "More")
                    Icon(
                        imageVector = if (expandedGrid) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val visibleTopics = if (expandedGrid) primaryTopics + secondaryTopics else primaryTopics
                visibleTopics.forEach { vertical ->
                    val selected = selectedVertical == vertical
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectVertical(if (selected) null else vertical) },
                        label = { Text(vertical.shortLabel) },
                        modifier = Modifier.testTag("home_topic_chip_${vertical.id}")
                    )
                }

                AssistChip(
                    onClick = onOpenAll50Topics,
                    label = { Text("All 50 Topics…", fontWeight = FontWeight.Bold) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    modifier = Modifier.testTag("home_open_all_50_topics_button")
                )
            }

            // Quick Search Operator Helpers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Operators:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                operatorHelpers.forEach { (opToken, _) ->
                    AssistChip(
                        onClick = { onInsertOperator(opToken) },
                        label = {
                            Text(
                                text = opToken,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        },
                        modifier = Modifier.testTag("home_operator_chip_${opToken.replace(":", "_")}")
                    )
                }
            }
        }
    }
}

/**
 * Compact Results Header Strip showing:
 * - Multi-vertical routing badges (Primary + Secondary verticals + versioned ranking profile)
 * - Active parsed search operators (`topic:`, `site:`, `filetype:`, `remote:true`, `brand:`, `ticker:`)
 * - Vertical-specific quick filter pills (Health / Shopping / Education / Coding / Jobs / etc.)
 * - Compare Selected button when 2+ products or courses are pinned for side-by-side comparison.
 */
@Composable
fun PivaVerticalRoutingAndOperatorBar(
    routedQuery: RoutedUniversalQuery?,
    selectedVertical: PivaVerticalId?,
    activeQuickFilter: String?,
    compareCount: Int,
    onSelectVertical: (PivaVerticalId?) -> Unit,
    onOpenAll50Topics: () -> Unit,
    onSelectQuickFilter: (String?) -> Unit,
    onToggleOperator: (String) -> Unit,
    onOpenCompareSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeVertical = selectedVertical ?: routedQuery?.primaryVertical
    val config = activeVertical?.let { PivaUniversalVerticalRegistry.verticalRegistry[it] }
    val profile = PivaUniversalVerticalRegistry.getRankingProfile(activeVertical)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Scrollable Universal Vertical Picker Bar
        PivaUniversalTopicNavBar(
            selectedVertical = selectedVertical,
            detectedVertical = routedQuery?.primaryVertical,
            onSelectVertical = onSelectVertical,
            onOpenAll50Topics = onOpenAll50Topics
        )

        // 2. Multi-Vertical Routing Intelligence + Active Operator Pills + Compare Action
        if (routedQuery != null && (activeVertical != null || routedQuery.operators.hasAnyOperators() || compareCount >= 2)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeVertical != null) {
                    val accent = Color(activeVertical.accentColorHex)
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = PivaIcons.PivaAi,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${activeVertical.shortLabel} (${profile.id}_v${profile.version})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )
                        }
                    }
                }

                routedQuery.secondaryVerticals.take(2).forEach { sec ->
                    Surface(
                        onClick = { onSelectVertical(sec) },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "+ ${sec.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                routedQuery.operators.activeOperatorBadges.forEach { (k, v) ->
                    val rawToken = if (k == "exact") v else "$k:$v"
                    Surface(
                        onClick = { onToggleOperator(rawToken) },
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("active_operator_pill_$k")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = rawToken,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove operator $rawToken",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                if (compareCount >= 2) {
                    FilledTonalButton(
                        onClick = onOpenCompareSheet,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("open_side_by_side_compare_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CompareArrows,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Compare ($compareCount)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. Tailored Vertical-Specific Quick Filter Pills
        val quickFilters = config?.quickFilters.orEmpty()
        if (quickFilters.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                quickFilters.forEach { qf ->
                    val selected = activeQuickFilter == qf
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectQuickFilter(qf) },
                        label = {
                            Text(
                                text = qf,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("vertical_quick_filter_${qf.lowercase().replace(" ", "_")}")
                    )
                }
            }
        }
    }
}

/**
 * Structured Specialist Metadata Strip displayed inside `WebsiteResultCard` for Health, Shopping,
 * Education, Coding, Finance, Jobs, Travel, and Cybersecurity results, with 1-tap Compare toggle
 * for Products and Courses.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaVerticalMetadataStrip(
    metadata: VerticalCardMetadata,
    isSelectedForCompare: Boolean,
    onToggleCompare: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = Color(metadata.vertical.accentColorHex)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            metadata.badges.distinct().take(4).forEachIndexed { idx, badge ->
                Surface(
                    color = if (idx == 0) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    border = if (idx == 0) BorderStroke(1.dp, accent.copy(alpha = 0.35f)) else null
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == 0) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (idx == 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            if (metadata.supportsComparison && onToggleCompare != null) {
                FilterChip(
                    selected = isSelectedForCompare,
                    onClick = onToggleCompare,
                    label = {
                        Text(
                            text = if (isSelectedForCompare) "In Compare" else "Compare",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSelectedForCompare) Icons.Default.Check else Icons.Default.CompareArrows,
                            contentDescription = "Toggle side-by-side comparison",
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    modifier = Modifier.testTag("toggle_compare_chip_${metadata.vertical.id}")
                )
            }
        }

        if (!metadata.secondaryMeta.isNullOrBlank()) {
            Text(
                text = metadata.secondaryMeta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Side-by-Side Comparison Sheet for Products (`ecommerce`) and Courses (`education`).
 */
@Composable
fun PivaSideBySideCompareDialog(
    items: List<Pair<WebsiteSearchResult, VerticalCardMetadata>>,
    onOpenLiveWebsite: (String, String, String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("side_by_side_compare_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Side-by-Side Comparison (${items.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Compare verified specs, pricing, provider trust, and jump directly to each live site.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onClearAll) {
                            Text("Clear")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close comparison")
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items.forEach { (site, meta) ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .widthIn(min = 250.dp, max = 290.dp)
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
                                    Text(
                                        text = meta.institutionOrProvider ?: site.domain,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(meta.vertical.accentColorHex)
                                    )
                                    IconButton(onClick = { onRemoveItem(site.url) }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove from comparison",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = site.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )

                                HorizontalDivider()

                                CompareAttributeRow("Category", meta.contentTypeLabel)
                                CompareAttributeRow("Price / Access", meta.priceDisplay ?: "Check Live Site")
                                CompareAttributeRow("Status / Level", meta.availabilityOrStatus ?: meta.levelOrStudyType ?: "Verified")
                                CompareAttributeRow("Source Trust", "${site.score.trustScorePercent}/100")
                                CompareAttributeRow("Domain", site.domain)

                                Text(
                                    text = site.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Button(
                                    onClick = {
                                        onDismiss()
                                        onOpenLiveWebsite(site.title, site.url, site.domain)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open Live Site")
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
private fun CompareAttributeRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Managed Source Registry Panel embedded inside the Local Index Inspector Dialog (Spec Section 42-44).
 * Lets users inspect all 55+ authoritative sources across verticals, toggle sources on/off,
 * trigger 1-tap focused crawls, and register new safe public websites with SSRF protection.
 */
@Composable
fun PivaSourceRegistryInspectorContent(
    isCrawlingUrl: Boolean,
    onCrawlUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val allSources by PivaSourceRegistryStore.sources.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedVerticalFilter by remember { mutableStateOf<PivaVerticalId?>(null) }
    var newDomainInput by remember { mutableStateOf("") }
    var newNameInput by remember { mutableStateOf("") }
    var registrationFeedback by remember { mutableStateOf<String?>(null) }

    val filteredSources = remember(allSources, searchQuery, selectedVerticalFilter) {
        val q = searchQuery.trim().lowercase()
        allSources.filter { src ->
            val vMatch = selectedVerticalFilter == null || selectedVerticalFilter in src.verticals
            val qMatch = q.isBlank() ||
                src.name.lowercase().contains(q) ||
                src.domain.lowercase().contains(q) ||
                src.accessMethod.label.lowercase().contains(q) ||
                src.verticals.any { it.displayName.lowercase().contains(q) }
            vMatch && qMatch
        }
    }

    val quickVerticalFilters = remember {
        listOf(
            null to "All (${allSources.size})",
            PivaVerticalId.HEALTH to "Health",
            PivaVerticalId.ECOMMERCE to "Shopping",
            PivaVerticalId.EDUCATION to "Education",
            PivaVerticalId.CODING to "Coding",
            PivaVerticalId.FINANCE to "Finance",
            PivaVerticalId.NEWS to "News",
            PivaVerticalId.SOCIAL to "Social",
            PivaVerticalId.RESEARCH to "Research",
            PivaVerticalId.SPORTS to "Sports",
            PivaVerticalId.AI_ML to "AI & ML",
            PivaVerticalId.CYBERSECURITY to "Security"
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("source_registry_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Add New Website to Managed Source Registry
        item(key = "source_registry_add_card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Register Website in Source Registry",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Discovered & user-submitted domains pass SSRF safety checks before controlled crawling.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newDomainInput,
                            onValueChange = { newDomainInput = it },
                            singleLine = true,
                            placeholder = { Text("https://example.org") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("source_registry_domain_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val targetVert = selectedVerticalFilter ?: PivaVerticalId.TECHNOLOGY
                                val res = PivaSourceRegistryStore.registerDiscoveredSource(
                                    rawUrlOrDomain = newDomainInput,
                                    displayName = newNameInput,
                                    verticals = listOf(targetVert)
                                )
                                res.onSuccess { added ->
                                    registrationFeedback = "Registered ${added.name} (${added.domain}) in ${targetVert.shortLabel}."
                                    newDomainInput = ""
                                    newNameInput = ""
                                }.onFailure { err ->
                                    registrationFeedback = err.message ?: "Could not register URL."
                                }
                            },
                            enabled = newDomainInput.isNotBlank(),
                            modifier = Modifier.testTag("source_registry_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    if (!registrationFeedback.isNullOrBlank()) {
                        Text(
                            text = registrationFeedback.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Filter & Search Row
        item(key = "source_registry_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Search sources (PubMed, BBC, Amazon, W3Schools, NVD…)") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("source_registry_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickVerticalFilters.forEach { (vid, label) ->
                        FilterChip(
                            selected = selectedVerticalFilter == vid,
                            onClick = { selectedVerticalFilter = vid },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Source Registry Cards
        itemsIndexed(filteredSources, key = { idx, src -> "${src.id}_$idx" }) { _, src ->
            val reliabilityPct = (src.reliabilityScore * 100.0).roundToInt()
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("source_registry_card_${src.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                Text(
                                    text = src.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Approved Source",
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "${src.domain} • ${src.accessMethod.label} • Trust $reliabilityPct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = src.enabled,
                            onCheckedChange = { PivaSourceRegistryStore.toggleSourceEnabled(src.id) },
                            modifier = Modifier.testTag("source_registry_toggle_${src.id}")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            src.verticals.forEach { v ->
                                val c = Color(v.accentColorHex)
                                Surface(
                                    color = c.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = v.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { onCrawlUrl(src.seedUrl) },
                            enabled = !isCrawlingUrl && src.enabled,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("source_registry_crawl_${src.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Crawl Now", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
