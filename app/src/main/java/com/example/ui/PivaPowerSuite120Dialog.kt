package com.example.ui

import com.example.ui.icons.PivaIcons
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PivaPowerSuite120Engine
import com.example.data.PowerFeatureActionType
import com.example.data.PowerFeatureCategory
import com.example.data.PowerFeatureSpec
import com.example.data.PowerToolExecutionResult
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Interactive, Searchable 125+ Power Features Suite Hub for Piva Search.
 * Provides live execution for all 125 utilities, !bang launchers, AI workflows,
 * Pomodoro Focus Timer, Persistent Research Scratchpad, and Study Checklist.
 */
@Composable
fun PivaPowerSuite120Dialog(
    onOpenLiveUrlInReader: (String, String, String) -> Unit,
    onLaunchAiWorkflowPrompt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var searchFilter by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PowerFeatureCategory.ALL) }
    var showFavoritesOnly by remember { mutableStateOf(false) }
    var favoriteIds by remember { mutableStateOf(PivaPowerSuite120Engine.loadFavoriteIds(context)) }
    var activeFeature by remember { mutableStateOf<PowerFeatureSpec?>(null) }
    var activeInput by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf<PowerToolExecutionResult?>(null) }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }

    val filteredFeatures = remember(searchFilter, selectedCategory, showFavoritesOnly, favoriteIds) {
        val q = searchFilter.trim().lowercase(Locale.US)
        PivaPowerSuite120Engine.allFeatures.filter { spec ->
            val catMatch = selectedCategory == PowerFeatureCategory.ALL || spec.category == selectedCategory
            val favMatch = !showFavoritesOnly || spec.id in favoriteIds
            val textMatch = q.isBlank() ||
                spec.title.lowercase().contains(q) ||
                spec.description.lowercase().contains(q) ||
                spec.category.label.lowercase().contains(q) ||
                (spec.bangTrigger?.lowercase()?.contains(q) == true)
            catMatch && favMatch && textMatch
        }
    }

    fun copyToClipboard(label: String, text: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            copiedFeedback = "Copied $label!"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = 880.dp)
                .heightIn(max = 820.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .testTag("piva_power_suite_120_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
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
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "Piva Power Suite (${PivaPowerSuite120Engine.allFeatures.size} Tools & Features)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Crypto, Privacy, Math, Periodic Table, Finance, SEO, 27+ !Bangs, AI & Focus",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_power_suite_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Power Suite")
                        }
                    }
                }

                // Live Search Filter + Category Chips
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchFilter,
                        onValueChange = { searchFilter = it },
                        placeholder = { Text("Search ${PivaPowerSuite120Engine.allFeatures.size} tools (e.g. JWT, Regex, Periodic, FIRE, Ropani, !arxiv, TOTP…)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchFilter.isNotEmpty()) {
                                IconButton(onClick = { searchFilter = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear filter")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("power_suite_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showFavoritesOnly,
                            onClick = { showFavoritesOnly = !showFavoritesOnly },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (showFavoritesOnly) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Starred (${favoriteIds.size})") },
                            modifier = Modifier.testTag("power_suite_favorites_chip")
                        )
                        PowerFeatureCategory.entries.forEach { cat ->
                            val count = if (cat == PowerFeatureCategory.ALL) {
                                PivaPowerSuite120Engine.allFeatures.size
                            } else {
                                PivaPowerSuite120Engine.allFeatures.count { it.category == cat }
                            }
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(if (cat == PowerFeatureCategory.ALL) "All ($count)" else "${cat.label} ($count)") },
                                modifier = Modifier.testTag("power_cat_${cat.name.lowercase()}")
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Active Tool Runner / Interactive Widget Panel
                AnimatedVisibility(visible = activeFeature != null) {
                    activeFeature?.let { feature ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .border(
                                    1.2.dp,
                                    Color(feature.category.accentHex).copy(alpha = 0.55f),
                                    RoundedCornerShape(16.dp)
                                )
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
                                        if (feature.targetDomain != null) {
                                            PivaBrandLogoBadge(
                                                domain = feature.targetDomain,
                                                brandName = feature.title,
                                                size = 26.dp
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = feature.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = feature.description,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { activeFeature = null }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close active tool")
                                    }
                                }

                                when (feature.id) {
                                    "prod_pomodoro" -> PomodoroInteractiveWidget()
                                    "prod_scratchpad" -> PersistentScratchpadWidget(
                                        onCopy = { copyToClipboard("Scratchpad", it) }
                                    )
                                    "prod_habit_checklist" -> StudyChecklistInteractiveWidget()
                                    else -> {
                                        OutlinedTextField(
                                            value = activeInput,
                                            onValueChange = { activeInput = it },
                                            label = { Text(feature.inputHint.ifBlank { "Input" }) },
                                            singleLine = false,
                                            maxLines = 3,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("power_tool_active_input")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    copiedFeedback = null
                                                    lastResult = PivaPowerSuite120Engine.executeFeature(feature.id, activeInput)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("power_tool_run_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (feature.actionType == PowerFeatureActionType.LAUNCH_AI_PROMPT) PivaIcons.PivaAi else Icons.Default.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    when (feature.actionType) {
                                                        PowerFeatureActionType.OPEN_LIVE_SEARCH_URL -> "Build Live Search"
                                                        PowerFeatureActionType.LAUNCH_AI_PROMPT -> "Prepare AI Workflow"
                                                        else -> "Run Tool"
                                                    }
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    activeInput = feature.sampleInput
                                                    lastResult = PivaPowerSuite120Engine.executeFeature(feature.id, feature.sampleInput)
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Example")
                                            }
                                        }

                                        lastResult?.let { res ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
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
                                                        Text(
                                                            text = res.title,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                val payload = buildString {
                                                                    append(res.primaryOutput)
                                                                    if (res.details.isNotBlank()) append("\n").append(res.details)
                                                                }
                                                                copyToClipboard(res.title, payload)
                                                            },
                                                            modifier = Modifier.size(36.dp)
                                                        ) {
                                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy result", modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                    Text(
                                                        text = res.primaryOutput,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                    if (res.details.isNotBlank()) {
                                                        Text(
                                                            text = res.details,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (copiedFeedback != null) {
                                                        Text(
                                                            text = copiedFeedback.orEmpty(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    if (res.launchUrl != null) {
                                                        FilledTonalButton(
                                                            onClick = {
                                                                onDismiss()
                                                                onOpenLiveUrlInReader(res.title, res.launchUrl, res.launchUrlDomain ?: "piva.search")
                                                            },
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("Open Live on ${res.launchUrlDomain ?: "Web"}")
                                                        }
                                                    }
                                                    if (res.launchAiPrompt != null) {
                                                        Button(
                                                            onClick = {
                                                                onDismiss()
                                                                onLaunchAiWorkflowPrompt(res.launchAiPrompt)
                                                            },
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Icon(PivaIcons.PivaAi, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("Send to Live-Crawling Piva AI Chatbot")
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

                // Responsive 1-column (phone) or 2-column (tablet) Feature Directory List
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val cols = if (maxWidth >= 600.dp) 2 else 1
                    val rows = remember(filteredFeatures, cols) { filteredFeatures.chunked(cols) }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (rows.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No matching tools found",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Try clearing the search filter or switching to 'All (125)'.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(rows) { rowSpecs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSpecs.forEach { spec ->
                                        val isFav = spec.id in favoriteIds
                                        val isActive = activeFeature?.id == spec.id
                                        Surface(
                                            onClick = {
                                                activeFeature = spec
                                                activeInput = spec.sampleInput
                                                copiedFeedback = null
                                                lastResult = if (spec.actionType != PowerFeatureActionType.INTERACTIVE_WIDGET) {
                                                    PivaPowerSuite120Engine.executeFeature(spec.id, spec.sampleInput)
                                                } else null
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isActive) {
                                                Color(spec.category.accentHex).copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(
                                                    width = if (isActive) 1.5.dp else 1.dp,
                                                    color = if (isActive) Color(spec.category.accentHex) else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
                                                    shape = RoundedCornerShape(14.dp)
                                                )
                                                .testTag("power_feature_card_${spec.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    if (spec.targetDomain != null) {
                                                        PivaBrandLogoBadge(
                                                            domain = spec.targetDomain,
                                                            brandName = spec.title,
                                                            size = 30.dp
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(30.dp)
                                                                .clip(RoundedCornerShape(9.dp))
                                                                .background(Color(spec.category.accentHex).copy(alpha = 0.18f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = if (spec.actionType == PowerFeatureActionType.LAUNCH_AI_PROMPT) PivaIcons.PivaAi else Icons.Default.Bolt,
                                                                contentDescription = null,
                                                                tint = Color(spec.category.accentHex),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = spec.title,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = spec.description,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val updated = if (isFav) favoriteIds - spec.id else favoriteIds + spec.id
                                                        favoriteIds = updated
                                                        PivaPowerSuite120Engine.saveFavoriteIds(context, updated)
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                                        contentDescription = if (isFav) "Unstar tool" else "Star tool",
                                                        tint = if (isFav) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowSpecs.size < cols) {
                                        Spacer(modifier = Modifier.weight(1f))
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
private fun PomodoroInteractiveWidget() {
    var isFocusMode by remember { mutableStateOf(true) }
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, remainingSeconds) {
        if (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        } else if (remainingSeconds == 0) {
            isRunning = false
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = String.format(Locale.US, "%02d:%02d", mins, secs),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = if (isFocusMode) "Deep Focus Session (25 min)" else "Short Recovery Break (5 min)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { isRunning = !isRunning },
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isRunning) "Pause" else "Start")
            }
            OutlinedButton(
                onClick = {
                    isRunning = false
                    remainingSeconds = if (isFocusMode) 25 * 60 else 5 * 60
                },
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset")
            }
            FilledTonalButton(
                onClick = {
                    isRunning = false
                    isFocusMode = !isFocusMode
                    remainingSeconds = if (isFocusMode) 25 * 60 else 5 * 60
                },
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (isFocusMode) "5m Break" else "25m Focus")
            }
        }
    }
}

@Composable
private fun PersistentScratchpadWidget(onCopy: (String) -> Unit) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf(PivaPowerSuite120Engine.loadScratchpad(context)) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = notes,
            onValueChange = {
                notes = it
                PivaPowerSuite120Engine.saveScratchpad(context, it)
            },
            label = { Text("Private Research Scratchpad (auto-saved on device)") },
            minLines = 4,
            maxLines = 7,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${notes.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size} words • Auto-saved",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onCopy(notes) }) {
                    Text("Copy")
                }
                OutlinedButton(onClick = {
                    notes = ""
                    PivaPowerSuite120Engine.saveScratchpad(context, "")
                }) {
                    Text("Clear")
                }
            }
        }
    }
}

@Composable
private fun StudyChecklistInteractiveWidget() {
    val context = LocalContext.current
    var items by remember { mutableStateOf(PivaPowerSuite120Engine.loadChecklist(context)) }
    var newTask by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newTask,
                onValueChange = { newTask = it },
                placeholder = { Text("Add study or research task…") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val t = newTask.trim()
                    if (t.isNotEmpty()) {
                        val updated = items + (t to false)
                        items = updated
                        PivaPowerSuite120Engine.saveChecklist(context, updated)
                        newTask = ""
                    }
                },
                modifier = Modifier.height(50.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add task")
            }
        }
        items.take(8).forEachIndexed { idx, (text, done) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable {
                        val updated = items.toMutableList().apply { this[idx] = text to !done }
                        items = updated
                        PivaPowerSuite120Engine.saveChecklist(context, updated)
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Checkbox(
                        checked = done,
                        onCheckedChange = { checked ->
                            val updated = items.toMutableList().apply { this[idx] = text to checked }
                            items = updated
                            PivaPowerSuite120Engine.saveChecklist(context, updated)
                        }
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        val updated = items.toMutableList().apply { removeAt(idx) }
                        items = updated
                        PivaPowerSuite120Engine.saveChecklist(context, updated)
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove task", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
