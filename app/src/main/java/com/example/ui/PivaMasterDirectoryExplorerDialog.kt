package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MasterDirectoryCategory
import com.example.data.MasterDirectoryGroup
import com.example.data.MasterDirectorySite
import com.example.data.PivaContinuousCrawlerEngine
import com.example.data.PivaGlobalTopSitesRegistry
import com.example.data.PivaMasterDirectoryEngine
import com.example.data.local.CrawledPageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen Material 3 Explorer & Category Manager for Piva's 120-Category Master Web Directory
 * (~12,000 curated websites merged with global high-traffic sites for 17,000+ unified indexed sites).
 *
 * Capabilities:
 * - Industry Super-Group tabs (AI & Dev, Finance & Legal, Health & Bio, Tech & Cloud, etc.)
 * - Sub-millisecond inverted-index search across all ~12,000 curated sites & 120 categories
 * - Category Management: Pin Priority (boosts ranking + 24/7 crawl order), Pause/Mute Crawl,
 *   Live Crawl Category, and + Add Custom Website directly into any category
 */
@Composable
fun PivaMasterDirectoryExplorerDialog(
    initialCategoryId: Int? = null,
    onOpenFullBrowser: (title: String, url: String, sourceNode: String) -> Unit,
    onRunSearch: (String) -> Unit,
    onCrawlCategory: (categoryId: Int, categoryName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val directoryStatus by PivaMasterDirectoryEngine.status.collectAsState()
    val globalStatus by PivaGlobalTopSitesRegistry.status.collectAsState()
    val crawlerTelemetry by PivaContinuousCrawlerEngine.telemetry.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = All Reference Sites, 1 = Indexed Posts & Meta
    var selectedGroup by remember { mutableStateOf(MasterDirectoryGroup.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf(initialCategoryId) }
    var showAddSiteBar by remember { mutableStateOf(false) }
    var customBrandInput by remember { mutableStateOf("") }
    var customUrlInput by remember { mutableStateOf("") }
    var managerFeedback by remember { mutableStateOf<String?>(null) }
    var crawlRefreshTick by remember { mutableIntStateOf(0) }
    var isIndexingBatch by remember { mutableStateOf(false) }

    val indexedPagesSnapshot: List<CrawledPageEntity> = remember(
        searchQuery,
        crawlerTelemetry.indexSize,
        crawlerTelemetry.pagesCrawledTotal,
        crawlRefreshTick
    ) {
        PivaContinuousCrawlerEngine.getAllIndexedPagesSnapshot(
            queryFilter = searchQuery,
            limit = 250
        )
    }

    val allCategories = remember(
        directoryStatus.totalCategories,
        directoryStatus.totalEntries,
        directoryStatus.pinnedCategoryIds,
        directoryStatus.mutedCategoryIds
    ) {
        PivaMasterDirectoryEngine.getAllCategories().sortedWith(
            compareByDescending<MasterDirectoryCategory> { it.id in directoryStatus.pinnedCategoryIds }
                .thenBy { it.id in directoryStatus.mutedCategoryIds }
                .thenBy { it.id }
        )
    }

    val visibleCategories = remember(selectedGroup, allCategories) {
        if (selectedGroup == MasterDirectoryGroup.ALL) allCategories
        else allCategories.filter { it.group == selectedGroup }
    }

    val activeCategory: MasterDirectoryCategory? = remember(selectedCategoryId, allCategories) {
        selectedCategoryId?.let { id -> allCategories.firstOrNull { it.id == id } }
    }

    val displayedSites: List<MasterDirectorySite> = remember(
        searchQuery,
        selectedCategoryId,
        selectedGroup,
        directoryStatus.totalEntries,
        directoryStatus.mutedCategoryIds
    ) {
        val trimmed = searchQuery.trim()
        when {
            trimmed.isNotEmpty() -> PivaMasterDirectoryEngine.searchDirectory(
                rawQuery = trimmed,
                categoryFilterId = selectedCategoryId,
                maxResults = 250
            )
            selectedCategoryId != null -> PivaMasterDirectoryEngine.getSitesInCategory(selectedCategoryId!!)
            else -> {
                visibleCategories
                    .filter { it.id !in directoryStatus.mutedCategoryIds }
                    .flatMap { cat ->
                        PivaMasterDirectoryEngine.getSitesInCategory(cat.id).take(2)
                    }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = 780.dp)
                .fillMaxHeight(0.93f)
                .testTag("master_directory_explorer_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Master Directory & Category Manager",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${directoryStatus.totalCategories} Categories • ${directoryStatus.totalEntries} Curated • ${globalStatus.totalSitesIndexed} Total Indexed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("master_directory_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Master Web Directory",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Instant Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (activeTab == 0) {
                                "Filter ${directoryStatus.totalEntries}+ sites & ${directoryStatus.totalCategories} categories…"
                            } else {
                                "Search indexed <title>, <meta description> & crawled posts…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Filter directory",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("master_directory_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear filter text",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val trimmed = searchQuery.trim()
                            if (trimmed.isNotEmpty()) {
                                onDismiss()
                                onRunSearch(trimmed)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_directory_search_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Primary View Switcher: All Reference Sites vs Live Indexed Posts & Meta Descriptions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_directory_view_tabs"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "All Sites (${directoryStatus.totalEntries})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("master_directory_tab_all_sites")
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Article,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Indexed Posts (${crawlerTelemetry.indexSize})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("master_directory_tab_indexed_posts")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (activeTab == 1) {
                    // Live Indexed Sites, Crawled Posts, Authentic <title> & <meta name="description"> Viewer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${indexedPagesSnapshot.size} indexed pages & posts (${crawlerTelemetry.indexSize} total)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Showing real crawled HTML <title>, <meta description> & headings",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FilledTonalButton(
                            enabled = !isIndexingBatch,
                            onClick = {
                                isIndexingBatch = true
                                managerFeedback = "Crawling reference site titles, meta descriptions & posts…"
                                coroutineScope.launch {
                                    val count = withContext(Dispatchers.IO) {
                                        PivaContinuousCrawlerEngine.runSingleCrawlCycle(maxBatchSize = 6)
                                    }
                                    crawlRefreshTick++
                                    isIndexingBatch = false
                                    managerFeedback = "Indexed $count live page(s) & posts with <title> + <meta description>."
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("indexed_posts_crawl_batch_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isIndexingBatch) "Indexing…" else "Index Batch",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!managerFeedback.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = managerFeedback!!,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(6.dp))

                    if (indexedPagesSnapshot.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                Text(
                                    text = if (searchQuery.isNotBlank()) {
                                        "No indexed posts match \"${searchQuery.trim()}\""
                                    } else {
                                        "No crawled pages & posts in the live index yet"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap below to crawl top reference sites and extract their real <title>, <meta description>, and sitemap posts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    enabled = !isIndexingBatch,
                                    onClick = {
                                        isIndexingBatch = true
                                        managerFeedback = "Indexing top reference sites & posts now…"
                                        coroutineScope.launch {
                                            val count = withContext(Dispatchers.IO) {
                                                PivaContinuousCrawlerEngine.runSingleCrawlCycle(maxBatchSize = 6)
                                            }
                                            crawlRefreshTick++
                                            isIndexingBatch = false
                                            managerFeedback = "Indexed $count live page(s) & posts."
                                        }
                                    },
                                    modifier = Modifier.testTag("indexed_posts_empty_crawl_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isIndexingBatch) "Indexing…" else "Index Top Reference Sites Now")
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("indexed_posts_meta_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            items(indexedPagesSnapshot, key = { it.canonicalUrl }) { page ->
                                IndexedPostMetaCard(
                                    page = page,
                                    onOpenPage = {
                                        onDismiss()
                                        onOpenFullBrowser(
                                            page.title.ifBlank { page.domainHost },
                                            page.canonicalUrl,
                                            page.domainHost
                                        )
                                    },
                                    onSearchTopic = {
                                        onDismiss()
                                        onRunSearch(page.title.ifBlank { page.domainHost })
                                    }
                                )
                            }
                        }
                    }
                } else {

                // Industry Super-Group Strip (organizes all 120 categories cleanly)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_directory_group_strip")
                ) {
                    items(MasterDirectoryGroup.entries, key = { it.name }) { grp ->
                        val isSelected = selectedGroup == grp
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedGroup = grp
                                if (grp != MasterDirectoryGroup.ALL && activeCategory?.group != grp) {
                                    selectedCategoryId = null
                                }
                            },
                            label = {
                                val chipLabel = if (grp == MasterDirectoryGroup.ALL && directoryStatus.totalCategories > 0) {
                                    "All ${directoryStatus.totalCategories}"
                                } else {
                                    grp.label
                                }
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("master_directory_group_${grp.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Horizontal 120-Category Selector Strip (Pinned first, Muted last)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_directory_category_strip")
                ) {
                    item(key = "cat_all_flagships") {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = {
                                selectedCategoryId = null
                                showAddSiteBar = false
                            },
                            label = {
                                Text(
                                    text = "${selectedGroup.label} Flagships",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selectedCategoryId == null) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("master_directory_chip_all")
                        )
                    }
                    items(visibleCategories, key = { it.id }) { cat ->
                        val isSelected = selectedCategoryId == cat.id
                        val isPinned = cat.id in directoryStatus.pinnedCategoryIds
                        val isMuted = cat.id in directoryStatus.mutedCategoryIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategoryId = if (isSelected) null else cat.id
                                showAddSiteBar = false
                            },
                            label = {
                                val prefix = when {
                                    isPinned -> "★ "
                                    isMuted -> "⏸ "
                                    else -> ""
                                }
                                Text(
                                    text = "$prefix${cat.id}. ${cat.shortName} (${cat.siteCount})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected || isPinned) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("master_directory_chip_${cat.id}")
                        )
                    }
                }

                // Active Category Management Banner (Pin Priority • Mute Crawl • Live Crawl • + Add Site)
                if (activeCategory != null) {
                    val isPinned = activeCategory.id in directoryStatus.pinnedCategoryIds
                    val isMuted = activeCategory.id in directoryStatus.mutedCategoryIds
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${activeCategory.id} ${activeCategory.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${activeCategory.siteCount} sites • ${activeCategory.group.label} • " +
                                            when {
                                                isPinned -> "Pinned Priority (Boosted Rank + 24/7 First)"
                                                isMuted -> "Paused from 24/7 Crawler"
                                                else -> "Active 24/7 Crawl"
                                            },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item(key = "act_crawl") {
                                    FilledTonalButton(
                                        onClick = {
                                            onCrawlCategory(activeCategory.id, activeCategory.name)
                                            managerFeedback = "Queued top sites from #${activeCategory.id} for immediate 24/7 live crawling."
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("master_directory_crawl_category_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Live Crawl", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                                item(key = "act_pin") {
                                    OutlinedButton(
                                        onClick = {
                                            val pinnedNow = PivaMasterDirectoryEngine.togglePinCategory(activeCategory.id)
                                            managerFeedback = if (pinnedNow) {
                                                "Pinned #${activeCategory.id} — boosted in search ranking & 24/7 crawl queue."
                                            } else {
                                                "Unpinned #${activeCategory.id} from priority boost."
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("master_directory_pin_category_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isPinned) "Pinned ★" else "Pin Priority",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                item(key = "act_mute") {
                                    OutlinedButton(
                                        onClick = {
                                            val mutedNow = PivaMasterDirectoryEngine.toggleMuteCategory(activeCategory.id)
                                            managerFeedback = if (mutedNow) {
                                                "Paused #${activeCategory.id} from 24/7 background crawling."
                                            } else {
                                                "Resumed #${activeCategory.id} in 24/7 background crawler."
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("master_directory_mute_category_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isMuted) "Resume Crawl" else "Pause Crawl",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                item(key = "act_add") {
                                    OutlinedButton(
                                        onClick = { showAddSiteBar = !showAddSiteBar },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("master_directory_toggle_add_site_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Site", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                                item(key = "act_search") {
                                    OutlinedButton(
                                        onClick = {
                                            onDismiss()
                                            onRunSearch(activeCategory.name)
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("master_directory_search_category_btn")
                                    ) {
                                        Text("Search", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (showAddSiteBar) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = customBrandInput,
                                        onValueChange = { customBrandInput = it },
                                        placeholder = { Text("Site name", style = MaterialTheme.typography.labelSmall) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .testTag("master_directory_add_brand_input")
                                    )
                                    OutlinedTextField(
                                        value = customUrlInput,
                                        onValueChange = { customUrlInput = it },
                                        placeholder = { Text("domain.com", style = MaterialTheme.typography.labelSmall) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier
                                            .weight(1.1f)
                                            .testTag("master_directory_add_url_input")
                                    )
                                    Button(
                                        onClick = {
                                            val added = PivaMasterDirectoryEngine.addCustomSiteToCategory(
                                                categoryId = activeCategory.id,
                                                brandName = customBrandInput,
                                                rawUrlOrDomain = customUrlInput
                                            )
                                            if (added != null) {
                                                customBrandInput = ""
                                                customUrlInput = ""
                                                showAddSiteBar = false
                                                managerFeedback = "Added ${added.brandName} (${added.domain}) to #${activeCategory.id} & 24/7 index!"
                                            } else {
                                                managerFeedback = "Enter a valid site name and domain (e.g. example.com)."
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("master_directory_save_custom_site_btn")
                                    ) {
                                        Text("Save", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (!managerFeedback.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = managerFeedback!!,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(6.dp))

                // Results Summary Count
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            searchQuery.isNotBlank() -> "${displayedSites.size} matching websites"
                            activeCategory != null -> "All ${displayedSites.size} sites in ${activeCategory.shortName}"
                            else -> "Top ${displayedSites.size} flagships across ${visibleCategories.size} categories"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${directoryStatus.pinnedCategoryIds.size} pinned • ${directoryStatus.mutedCategoryIds.size} paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Sites LazyColumn
                if (displayedSites.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No matching sites in this filter",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (searchQuery.isNotBlank()) {
                                FilledTonalButton(
                                    onClick = {
                                        val q = searchQuery.trim()
                                        onDismiss()
                                        onRunSearch(q)
                                    },
                                    modifier = Modifier.testTag("master_directory_fallback_web_search_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Search Web for \"${searchQuery.trim()}\"")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("master_directory_sites_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(displayedSites, key = { it.id }) { site ->
                            val cachedPage = remember(site.url, crawlRefreshTick, crawlerTelemetry.indexSize) {
                                PivaContinuousCrawlerEngine.getCachedCrawledPage(site.url)
                            }
                            val indexedPostCount = remember(site.domain, crawlRefreshTick, crawlerTelemetry.indexSize) {
                                PivaContinuousCrawlerEngine.getIndexedPostsForDomain(site.domain, limit = 20).size
                            }
                            MasterDirectorySiteRow(
                                site = site,
                                cachedPage = cachedPage,
                                indexedPostCount = indexedPostCount,
                                showCategoryBadge = selectedCategoryId == null,
                                onOpenSite = {
                                    onDismiss()
                                    onOpenFullBrowser(
                                        cachedPage?.title?.takeIf { it.isNotBlank() } ?: site.brandName,
                                        site.url,
                                        site.domain
                                    )
                                },
                                onCrawlSiteNow = {
                                    managerFeedback = "Crawling <title>, <meta description> & posts for ${site.brandName}…"
                                    coroutineScope.launch {
                                        val count = withContext(Dispatchers.IO) {
                                            PivaContinuousCrawlerEngine.crawlSiteTitleMetaAndPostsNow(site.url)
                                        }
                                        crawlRefreshTick++
                                        managerFeedback = if (count > 0) {
                                            "Indexed $count page(s) & posts for ${site.brandName} — view in Indexed Posts tab."
                                        } else {
                                            "Queued ${site.domain} for polite retry (site may rate-limit direct crawls)."
                                        }
                                    }
                                },
                                onSearchSite = {
                                    onDismiss()
                                    onRunSearch(site.brandName)
                                }
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun MasterDirectorySiteRow(
    site: MasterDirectorySite,
    cachedPage: CrawledPageEntity?,
    indexedPostCount: Int,
    showCategoryBadge: Boolean,
    onOpenSite: () -> Unit,
    onCrawlSiteNow: () -> Unit,
    onSearchSite: () -> Unit
) {
    val hasMeta = cachedPage != null && cachedPage.metaDescription.length >= 24
    val displayTitle = cachedPage?.title?.takeIf { it.length >= 4 } ?: site.brandName
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            1.dp,
            if (hasMeta) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenSite)
            .testTag("master_directory_site_${site.categoryId}_${site.rankInCategory}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.widthIn(min = 30.dp)
            ) {
                Text(
                    text = if (site.isUserAdded) "★" else "#${site.rankInCategory}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            PivaBrandLogoBadge(
                domain = site.domain,
                brandName = site.brandName,
                size = 26.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (hasMeta || indexedPostCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = if (indexedPostCount > 1) "$indexedPostCount posts" else "Meta",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = site.hostPath,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasMeta) {
                    Text(
                        text = cachedPage!!.metaDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (showCategoryBadge) {
                    Text(
                        text = "${site.categoryId}. ${site.categoryName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 48dp accessible touch-target icon button to crawl site <title>, <meta description> & posts live
            IconButton(
                onClick = onCrawlSiteNow,
                modifier = Modifier.testTag("master_directory_crawl_site_${site.categoryId}_${site.rankInCategory}")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Index title, meta description and posts for ${site.brandName}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // 48dp accessible touch-target icon button to search this brand on Piva
            IconButton(
                onClick = onSearchSite,
                modifier = Modifier.testTag("master_directory_search_site_${site.categoryId}_${site.rankInCategory}")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search Piva for ${site.brandName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun IndexedPostMetaCard(
    page: CrawledPageEntity,
    onOpenPage: () -> Unit,
    onSearchTopic: () -> Unit
) {
    val hasMeta = page.metaDescription.length >= 20
    val pathPart = page.canonicalUrl.substringAfter("://").substringAfter("/", "")
    val isDeepPost = pathPart.length >= 4
    val snippetText = when {
        hasMeta -> page.metaDescription
        page.bodyText.isNotBlank() -> page.bodyText.take(220)
        else -> "Indexed page from ${page.domainHost}"
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            1.dp,
            if (hasMeta) MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenPage)
            .testTag("indexed_post_card_${page.canonicalUrl.hashCode()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PivaBrandLogoBadge(
                domain = page.domainHost,
                brandName = page.title.ifBlank { page.domainHost },
                size = 28.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = page.title.ifBlank { page.domainHost },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = page.canonicalUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = snippetText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasMeta) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Title+Meta",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = if (isDeepPost) "Post Page" else "Site Root",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (page.headingsH1H3.isNotBlank()) {
                        Text(
                            text = page.headingsH1H3.substringBefore(" | "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }

            IconButton(
                onClick = onSearchTopic,
                modifier = Modifier.testTag("indexed_post_search_${page.canonicalUrl.hashCode()}")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search Piva for ${page.title.ifBlank { page.domainHost }}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
