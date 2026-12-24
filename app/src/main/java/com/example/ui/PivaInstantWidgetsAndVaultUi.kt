package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PivaEncryptedVaultBackupEngine
import com.example.data.remote.HomeTrendingDigestItem
import com.example.data.remote.LiveCurrencyWidgetData
import com.example.data.remote.LiveInstantWidgetResult
import com.example.data.remote.LiveSportsWidgetData
import com.example.data.remote.LiveWeatherWidgetData
import com.example.data.remote.PivaLiveInstantWidgetsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Automatically detects Currency, 5-Day Weather, or Live Sports/Cricket queries and renders
 * an interactive, live-data Material 3 instant widget at the top of search results.
 */
@Composable
fun PivaLiveInstantWidgetHost(
    query: String,
    onOpenFullBrowser: (title: String, url: String, sourceNode: String) -> Unit,
    onRunSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val widgetKind = remember(query) { PivaLiveInstantWidgetsEngine.detectWidgetKind(query) }
    if (widgetKind == null) return

    var widgetResult by remember(query) { mutableStateOf<LiveInstantWidgetResult?>(null) }
    var isLoading by remember(query) { mutableStateOf(true) }

    LaunchedEffect(query) {
        isLoading = true
        widgetResult = PivaLiveInstantWidgetsEngine.resolveWidgetForQuery(query)
        isLoading = false
    }

    if (isLoading) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    text = "Fetching live ${widgetKind.name.lowercase(Locale.US)} data…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    when (val res = widgetResult) {
        is LiveInstantWidgetResult.Currency -> LiveCurrencyConverterWidgetCard(
            initialData = res.data,
            onOpenFullBrowser = onOpenFullBrowser,
            modifier = modifier
        )
        is LiveInstantWidgetResult.Weather -> LiveWeatherFiveDayWidgetCard(
            data = res.data,
            onOpenFullBrowser = onOpenFullBrowser,
            modifier = modifier
        )
        is LiveInstantWidgetResult.Sports -> LiveSportsScoreboardWidgetCard(
            data = res.data,
            onOpenFullBrowser = onOpenFullBrowser,
            onRunSearch = onRunSearch,
            modifier = modifier
        )
        null -> Unit
    }
}

@Composable
private fun LiveCurrencyConverterWidgetCard(
    initialData: LiveCurrencyWidgetData,
    onOpenFullBrowser: (title: String, url: String, sourceNode: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var currentData by remember(initialData) { mutableStateOf(initialData) }
    var amountInput by remember(initialData) {
        mutableStateOf(
            if (initialData.amount % 1.0 == 0.0) initialData.amount.toInt().toString()
            else String.format(Locale.US, "%.2f", initialData.amount)
        )
    }
    var isSwapping by remember { mutableStateOf(false) }

    val parsedAmount = amountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: currentData.amount
    val displayedConverted = parsedAmount * currentData.unitRate

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_currency_widget_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.CurrencyExchange,
                        contentDescription = "Live currency converter",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Live Currency Converter",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${currentData.sourceLabel} • ${currentData.lastUpdatedLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        if (isSwapping) return@IconButton
                        scope.launch {
                            isSwapping = true
                            val swapped = PivaLiveInstantWidgetsEngine.fetchLiveCurrencyConversion(
                                amount = parsedAmount,
                                fromCode = currentData.toCode,
                                toCode = currentData.fromCode
                            )
                            if (swapped != null) currentData = swapped
                            isSwapping = false
                        }
                    },
                    modifier = Modifier.testTag("currency_swap_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap currencies",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { next ->
                        if (next.length <= 12 && next.all { it.isDigit() || it == '.' }) {
                            amountInput = next
                        }
                    },
                    label = { Text(currentData.fromCode) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("currency_amount_input")
                )
                Column(modifier = Modifier.weight(1.2f)) {
                    Text(
                        text = "${String.format(Locale.US, "%,.2f", displayedConverted)} ${currentData.toCode}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "1 ${currentData.fromCode} = ${String.format(Locale.US, "%.4f", currentData.unitRate)} ${currentData.toCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "1 ${currentData.toCode} = ${String.format(Locale.US, "%.4f", currentData.inverseRate)} ${currentData.fromCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        onOpenFullBrowser(
                            "${currentData.fromCode} to ${currentData.toCode} Live Chart",
                            currentData.sourceUrl,
                            currentData.sourceLabel
                        )
                    },
                    modifier = Modifier.testTag("currency_open_source_button")
                ) {
                    Text("Live Chart")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun LiveWeatherFiveDayWidgetCard(
    data: LiveWeatherWidgetData,
    onOpenFullBrowser: (title: String, url: String, sourceNode: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_weather_widget_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.WbSunny,
                        contentDescription = "Live weather forecast",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = data.locationLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${data.conditionLabel} • ${data.sourceLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", data.currentTempC)}°C",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Feels ${String.format(Locale.US, "%.0f", data.apparentTempC)}° • Wind ${String.format(Locale.US, "%.0f", data.windKmh)} km/h • ${data.humidityPercent}% RH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (data.dailyForecast.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    data.dailyForecast.forEach { day ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(day.dayLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${day.maxTempC.toInt()}° / ${day.minTempC.toInt()}°",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    day.conditionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = { onOpenFullBrowser("${data.locationLabel} Weather", data.sourceUrl, data.sourceLabel) },
                    modifier = Modifier.testTag("weather_open_source_button")
                ) {
                    Text("Detailed Forecast")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun LiveSportsScoreboardWidgetCard(
    data: LiveSportsWidgetData,
    onOpenFullBrowser: (title: String, url: String, sourceNode: String) -> Unit,
    onRunSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_sports_widget_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.SportsScore,
                        contentDescription = "Live sports scoreboard",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = data.headline,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${data.sportLabel} • ${data.sourceLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = { onOpenFullBrowser(data.headline, data.sourceUrl, data.sourceLabel) },
                    modifier = Modifier.testTag("sports_open_hub_button")
                ) {
                    Text("Live Center")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            data.matches.take(5).forEach { match ->
                Surface(
                    onClick = {
                        if (match.matchUrl.startsWith("http")) {
                            onOpenFullBrowser("${match.homeTeam} vs ${match.awayTeam}", match.matchUrl, data.sourceLabel)
                        } else {
                            onRunSearch("${match.homeTeam} ${match.awayTeam} live score")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (match.isLive) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = match.leagueLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (match.isLive) "● LIVE • ${match.statusLabel}" else match.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (match.isLive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        if (match.awayTeam.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${match.homeTeam}  ${match.homeScore}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${match.awayTeam}  ${match.awayScore}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = match.homeTeam,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean Home Start Page Section:
 * - Local-First Quick Pins & Encrypted Backup status bar
 * - Categorized Live Trending Digest (BBC News, Hacker News, ESPN) with 1-tap Search or In-App Read.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaHomeTrendingAndPinsSection(
    bookmarksCount: Int,
    notesCount: Int,
    boostedDomainsCount: Int,
    onOpenEncryptedBackupDialog: () -> Unit,
    onRunSearch: (String) -> Unit,
    onOpenFullBrowser: (title: String, url: String, sourceNode: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var digestItems by remember { mutableStateOf<List<HomeTrendingDigestItem>>(emptyList()) }
    var isLoadingDigest by remember { mutableStateOf(true) }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    LaunchedEffect(Unit) {
        isLoadingDigest = true
        digestItems = PivaLiveInstantWidgetsEngine.fetchHomeTrendingDigest(forceRefresh = false)
        isLoadingDigest = false
    }

    val categories = remember(digestItems) {
        listOf("All") + digestItems.map { it.category }.distinct()
    }
    val filteredItems = remember(digestItems, selectedCategory) {
        if (selectedCategory == "All") digestItems.take(8)
        else digestItems.filter { it.category == selectedCategory }.take(8)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Trending Digest Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_live_trending_digest_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = "Live trending digest",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Live Trending Digest",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Fresh headlines from BBC, Hacker News & ESPN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                isLoadingDigest = true
                                digestItems = PivaLiveInstantWidgetsEngine.fetchHomeTrendingDigest(forceRefresh = true)
                                isLoadingDigest = false
                            }
                        },
                        modifier = Modifier.testTag("refresh_trending_digest_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh live digest")
                    }
                }

                if (categories.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                if (isLoadingDigest && digestItems.isEmpty()) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Loading live headlines…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (filteredItems.isEmpty()) {
                    Text(
                        text = "Live headlines will appear automatically when online.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredItems.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${item.category} • ${item.sourceName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onRunSearch(item.searchQuery) },
                                modifier = Modifier.testTag("digest_search_btn_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search this headline",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { onOpenFullBrowser(item.title, item.url, item.sourceName) },
                                modifier = Modifier.testTag("digest_open_btn_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open live article",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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
 * Local-First One-Tap AES-256-GCM Encrypted Vault Backup & Restore Dialog using Android SAF
 * (CreateDocument / OpenDocument — zero broad storage permissions required).
 */
@Composable
fun PivaEncryptedBackupRestoreDialog(
    onDismiss: () -> Unit,
    onVaultRestored: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var passphrase by rememberSaveable { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    val summary = remember(statusMessage) {
        PivaEncryptedVaultBackupEngine.inspectCurrentVaultSummary(context)
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                val exported = PivaEncryptedVaultBackupEngine.exportEncryptedBackupJson(context, passphrase)
                exported.mapCatching { (encryptedJson, sum) ->
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(encryptedJson.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file.")
                    sum
                }
            }
            result.onSuccess { sum ->
                isError = false
                statusMessage = "Encrypted backup saved! (${sum.bookmarksCount} bookmarks, ${sum.notesCount} notes, ${sum.domainRulesCount} domain rules)"
            }.onFailure { err ->
                isError = true
                statusMessage = err.localizedMessage ?: "Failed to create encrypted backup."
            }
            isBusy = false
        }
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val fileContent = context.contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Unable to read backup file.")
                    PivaEncryptedVaultBackupEngine.restoreEncryptedBackupJson(context, fileContent, passphrase).getOrThrow()
                }
            }
            result.onSuccess { restored ->
                isError = false
                statusMessage = "Restored ${restored.restoredBookmarks} bookmarks, ${restored.restoredNotes} notes, ${restored.restoredDomainRules} domain rules & ${restored.restoredAffinities} affinities."
                onVaultRestored()
            }.onFailure { err ->
                isError = true
                statusMessage = err.localizedMessage ?: "Wrong passphrase or invalid .pivavault file."
            }
            isBusy = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Encrypted Local Vault Backup", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Export or restore your bookmarks, highlighted notes, boosted/blocked domains, click affinities, and per-site shields as an AES-256-GCM encrypted `.pivavault` file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Current Local Vault: ${summary.bookmarksCount} bookmarks • ${summary.notesCount} notes • ${summary.domainRulesCount} domain rules • ${summary.clickAffinitiesCount} affinities",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Vault Passphrase (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passphrase_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (passphrase.trim().length < 6) {
                                isError = true
                                statusMessage = "Enter a passphrase of at least 6 characters first."
                            } else {
                                createBackupLauncher.launch("piva-vault-backup.pivavault")
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_export_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                    OutlinedButton(
                        onClick = {
                            if (passphrase.trim().length < 6) {
                                isError = true
                                statusMessage = "Enter your backup passphrase first."
                            } else {
                                openRestoreLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_restore_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore")
                    }
                }

                if (isBusy) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Processing AES-256-GCM vault…", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
