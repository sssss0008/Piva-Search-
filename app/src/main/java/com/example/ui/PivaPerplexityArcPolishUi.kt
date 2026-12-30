package com.example.ui

import com.example.ui.icons.PivaIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PivaVerticalId
import com.example.data.QuickPinCategory
import com.example.data.QuickPinSite
import com.example.data.RichAutocompleteItem
import com.example.data.RichAutocompleteKind

/**
 * Perplexity & Arc-inspired Rich As-You-Type Autocomplete Dropdown.
 * Surfaces instant inline math/unit/FX/weather previews, 1-tap direct trusted site shortcuts,
 * 50-vertical traffic directory launchers, recent history, and live web suggestions.
 */
@Composable
fun PivaRichAutocompleteDropdown(
    items: List<RichAutocompleteItem>,
    onRunSearch: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    onOpenDirectSite: (title: String, url: String, domain: String) -> Unit,
    onSelectVertical: (PivaVerticalId) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = items.isNotEmpty()) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("rich_autocomplete_dropdown")
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                items.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                    Surface(
                        onClick = {
                            when (item.kind) {
                                RichAutocompleteKind.DIRECT_SITE -> {
                                    val url = item.directUrl
                                    if (!url.isNullOrBlank()) {
                                        onOpenDirectSite(item.primaryText, url, item.domain ?: url)
                                    } else {
                                        onRunSearch(item.primaryText)
                                    }
                                }
                                RichAutocompleteKind.VERTICAL_TOPIC -> {
                                    item.verticalId?.let(onSelectVertical)
                                }
                                else -> {
                                    onRunSearch(item.queryToRun ?: item.primaryText)
                                }
                            }
                        },
                        color = if (item.kind == RichAutocompleteKind.INSTANT_ANSWER) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.26f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rich_autocomplete_item_${item.kind.name.lowercase()}_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Leading semantic visual
                            when (item.kind) {
                                RichAutocompleteKind.INSTANT_ANSWER -> {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = PivaIcons.PivaAi,
                                            contentDescription = "Instant answer preview",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                RichAutocompleteKind.DIRECT_SITE -> {
                                    PivaBrandLogoBadge(
                                        domain = item.domain ?: item.primaryText,
                                        brandName = item.primaryText,
                                        size = 28.dp
                                    )
                                }
                                RichAutocompleteKind.VERTICAL_TOPIC -> {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Explore,
                                            contentDescription = "Topic directory",
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                RichAutocompleteKind.HISTORY_QUERY -> {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "Recent search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                RichAutocompleteKind.WEB_SUGGESTION -> {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search suggestion",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.primaryText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (item.kind == RichAutocompleteKind.INSTANT_ANSWER || item.kind == RichAutocompleteKind.DIRECT_SITE) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Medium
                                        },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!item.badgeLabel.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = when (item.kind) {
                                                RichAutocompleteKind.INSTANT_ANSWER -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                RichAutocompleteKind.DIRECT_SITE -> MaterialTheme.colorScheme.secondaryContainer
                                                else -> MaterialTheme.colorScheme.tertiaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = item.badgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = when (item.kind) {
                                                    RichAutocompleteKind.INSTANT_ANSWER -> MaterialTheme.colorScheme.primary
                                                    RichAutocompleteKind.DIRECT_SITE -> MaterialTheme.colorScheme.onSecondaryContainer
                                                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (item.secondaryText.isNotBlank()) {
                                    Text(
                                        text = item.secondaryText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (item.kind == RichAutocompleteKind.DIRECT_SITE) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open website directly",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(16.dp)
                                )
                            } else if (item.kind == RichAutocompleteKind.WEB_SUGGESTION || item.kind == RichAutocompleteKind.HISTORY_QUERY) {
                                IconButton(
                                    onClick = { onFillQuery(item.queryToRun ?: item.primaryText) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NorthWest,
                                        contentDescription = "Insert into search bar",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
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

private fun quickPinCategoryIcon(category: QuickPinCategory): ImageVector = when (category) {
    QuickPinCategory.MY_PINS -> Icons.Default.PushPin
    QuickPinCategory.SEARCH_ENGINES -> Icons.Default.Search
    QuickPinCategory.SOCIAL_MEDIA -> Icons.Default.Groups
    QuickPinCategory.INFORMATION -> Icons.Default.MenuBook
    QuickPinCategory.NEWS_WORLD -> Icons.Default.Newspaper
    QuickPinCategory.FINANCE -> Icons.Default.ShowChart
    QuickPinCategory.HEALTH -> Icons.Default.MedicalServices
    QuickPinCategory.AI_TOOLS -> PivaIcons.PivaAi
    QuickPinCategory.CODING_AI -> Icons.Default.Code
    QuickPinCategory.EDUCATION -> Icons.Default.School
    QuickPinCategory.SHOPPING -> Icons.Default.ShoppingBag
    QuickPinCategory.SPORTS -> Icons.Default.SportsSoccer
    QuickPinCategory.ENTERTAINMENT -> Icons.Default.Movie
    QuickPinCategory.TRAVEL_MAPS -> Icons.Default.Public
}

/**
 * Arc Mobile-inspired Categorized Quick Pins Hub with Brand Logos.
 * Lets users switch between Popular (Google, Bing, Yahoo, Wikipedia, YouTube), Search Engines,
 * Social Media, Information, News, Finance, Health, Coding, Shopping, and Entertainment.
 */
@Composable
fun PivaArcQuickPinsGrid(
    pins: List<QuickPinSite>,
    onOpenPin: (QuickPinSite) -> Unit,
    selectedCategory: QuickPinCategory = QuickPinCategory.MY_PINS,
    onSelectCategory: ((QuickPinCategory) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (pins.isEmpty()) return
    var showAllInCategory by remember(selectedCategory) { mutableStateOf(false) }
    val visiblePins = if (showAllInCategory || pins.size <= 8) pins else pins.take(8)
    val rows = visiblePins.chunked(4)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_arc_quick_pins_grid"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = quickPinCategoryIcon(selectedCategory),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (selectedCategory == QuickPinCategory.MY_PINS) "Popular & Pinned" else selectedCategory.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Tap to open live",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (onSelectCategory != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("home_quick_pins_category_strip"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickPinCategory.entries.forEach { cat ->
                    val isSelected = cat == selectedCategory
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectCategory(cat) },
                        leadingIcon = {
                            Icon(
                                imageVector = quickPinCategoryIcon(cat),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("home_pin_category_${cat.id}")
                    )
                }
            }
        }

        rows.forEach { rowPins ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowPins.forEach { pin ->
                    Surface(
                        onClick = { onOpenPin(pin) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (pin.isUserBookmark) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_pin_${pin.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            PivaBrandLogoBadge(
                                domain = pin.domain,
                                brandName = pin.title,
                                size = 34.dp
                            )
                            Text(
                                text = pin.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = pin.domain.removePrefix("www.").removePrefix("en.").substringBefore("/"),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                repeat(4 - rowPins.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (pins.size > 8) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilterChip(
                    selected = showAllInCategory,
                    onClick = { showAllInCategory = !showAllInCategory },
                    label = {
                        Text(
                            text = if (showAllInCategory) "Show fewer" else "Show all ${pins.size} ${selectedCategory.label}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("home_pin_category_expand_toggle")
                )
            }
        }
    }
}

/**
 * Streamlined single-row horizontal Topic Directory Strip for the decluttered Perplexity/Arc Home screen.
 * 1 tap opens any vertical's 25-site traffic directory; "All 50" opens the full 50-vertical modal.
 */
@Composable
fun PivaCompactHomeTopicStrip(
    selectedVertical: PivaVerticalId?,
    onSelectVertical: (PivaVerticalId?) -> Unit,
    onOpenAll50Topics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val featured = listOf(
        PivaVerticalId.HEALTH,
        PivaVerticalId.ECOMMERCE,
        PivaVerticalId.CODING,
        PivaVerticalId.FINANCE,
        PivaVerticalId.NEWS,
        PivaVerticalId.SPORTS,
        PivaVerticalId.EDUCATION,
        PivaVerticalId.SOCIAL,
        PivaVerticalId.JOBS,
        PivaVerticalId.AI_ML
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("home_compact_topic_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = false,
            onClick = onOpenAll50Topics,
            leadingIcon = {
                Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text("All 50", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) },
            modifier = Modifier.testTag("home_all_50_topics_chip")
        )
        featured.forEach { v ->
            val isSelected = selectedVertical == v
            FilterChip(
                selected = isSelected,
                onClick = { onSelectVertical(if (isSelected) null else v) },
                label = {
                    Text(
                        text = v.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                modifier = Modifier.testTag("home_compact_vertical_${v.id}")
            )
        }
    }
}
