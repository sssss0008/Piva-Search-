package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DownloadFileCategory
import com.example.data.PivaBrowserEcosystemStore
import com.example.data.PivaContinuousCrawlerEngine
import com.example.data.PivaFocusLens
import com.example.data.PivaPrivacyTelemetryStore
import kotlinx.coroutines.launch

/**
 * PART 4: Unified 5-Card User & Crawler Dashboard Dialog
 * - Card 1: Privacy & Speed Shield (ads, trackers, bandwidth, load time saved + Burn Session)
 * - Card 2: Search Customization (local Boost/Block domains, default Focus Lens, Safe-Search, Instant Answers)
 * - Card 3: Workspaces & Offline Vault (local tab workspaces, sleeping tabs, offline pages, Download Manager, JSON backup)
 * - Card 4: Performance & Battery (auto-tab-sleep timer, image data saver, force dark mode, cache clear)
 * - Card 5: Crawler & Index Monitor (pages/hr, queue depth, active domains, index size, error rate, Submit URL to Crawl)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PivaUnified5CardDashboardDialog(
    onOpenUrlInReader: (String, String, String) -> Unit,
    onSelectFocusLens: (PivaFocusLens) -> Unit,
    onBurnSessionComplete: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ecoState by PivaBrowserEcosystemStore.state.collectAsState()
    val privacyTelemetry by PivaPrivacyTelemetryStore.telemetry.collectAsState()
    val crawlerTelemetry by PivaContinuousCrawlerEngine.telemetry.collectAsState()

    var domainInput by remember { mutableStateOf("") }
    var newWorkspaceName by remember { mutableStateOf("") }
    var crawlUrlInput by remember { mutableStateOf("") }
    var crawlSubmitFeedback by remember { mutableStateOf("") }
    var selectedDownloadFilter by remember { mutableStateOf(DownloadFileCategory.ALL) }
    var backupPreviewJson by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("piva_unified_5card_dashboard")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Piva Command Dashboard",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Local-First Shield, Workspaces, Performance & 24/7 Crawler",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("dashboard_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Dashboard")
                        }
                    }
                }

                if (ecoState.lastStatusBanner.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ecoState.lastStatusBanner,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // =================================================================
                    // CARD 1: PRIVACY & SPEED SHIELD
                    // =================================================================
                    item(key = "card_1_privacy_speed_shield") {
                        val adsCount = ecoState.shieldStats.adsBlocked + (privacyTelemetry.blockedByCategory[com.example.data.TrackerCategory.AD_NETWORK] ?: 0)
                        val trackersCount = ecoState.shieldStats.trackersBlocked + privacyTelemetry.totalBlockedTrackers
                        val bwSavedMb = ((ecoState.shieldStats.bandwidthSavedKb + privacyTelemetry.estimatedBandwidthSavedKb) / 1024.0)
                        val timeSavedSec = ((ecoState.shieldStats.timeSavedMs + (trackersCount * 115L)) / 1000.0)

                        DashboardModularCard(
                            cardTag = "dashboard_card_1_shield",
                            badge = "CARD 1",
                            title = "Privacy & Speed Shield",
                            subtitle = "Zero behavioral tracking • Active by default",
                            icon = Icons.Default.Shield,
                            accentColor = Color(0xFF10B981)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DashboardMetricTile("Ads Blocked", "$adsCount", Color(0xFF10B981), Modifier.weight(1f))
                                DashboardMetricTile("Trackers", "$trackersCount", Color(0xFF0EA5E9), Modifier.weight(1f))
                                DashboardMetricTile("Saved MB", String.format("%.1f", bwSavedMb), Color(0xFF8B5CF6), Modifier.weight(1f))
                                DashboardMetricTile("Time Saved", String.format("%.1fs", timeSavedSec), Color(0xFFF59E0B), Modifier.weight(1f))
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            DashboardSwitchRow(
                                label = "Network Ad & Tracker Blocker",
                                checked = privacyTelemetry.adBlockerEnabled,
                                onCheckedChange = { PivaPrivacyTelemetryStore.setAdBlockerEnabled(it) }
                            )
                            DashboardSwitchRow(
                                label = "Auto-Reject Cookie Banners",
                                checked = ecoState.settings.cookieBannerAutoReject,
                                onCheckedChange = { v -> PivaBrowserEcosystemStore.updateSettings { it.copy(cookieBannerAutoReject = v) } }
                            )
                            DashboardSwitchRow(
                                label = "HTTPS-Only Upgrade & Anti-Fingerprinting",
                                checked = ecoState.settings.httpsOnlyUpgrade && ecoState.settings.antiFingerprintingEnabled,
                                onCheckedChange = { v ->
                                    PivaBrowserEcosystemStore.updateSettings {
                                        it.copy(httpsOnlyUpgrade = v, antiFingerprintingEnabled = v)
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    PivaBrowserEcosystemStore.burnSession(context)
                                    onBurnSessionComplete()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_burn_session_button")
                            ) {
                                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Burn Session (Wipe History, Cookies & Cache)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // =================================================================
                    // CARD 2: SEARCH CUSTOMIZATION
                    // =================================================================
                    item(key = "card_2_search_customization") {
                        DashboardModularCard(
                            cardTag = "dashboard_card_2_search_custom",
                            badge = "CARD 2",
                            title = "Search Customization",
                            subtitle = "Local domain boosts/blocks, default Focus Lens & Safe-Search",
                            icon = Icons.Default.Tune,
                            accentColor = Color(0xFF3B82F6)
                        ) {
                            Text(
                                text = "Default Focus Lens",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PivaFocusLens.entries.forEach { lens ->
                                    FilterChip(
                                        selected = ecoState.settings.defaultFocusLens == lens,
                                        onClick = {
                                            PivaBrowserEcosystemStore.updateSettings { it.copy(defaultFocusLens = lens) }
                                            onSelectFocusLens(lens)
                                        },
                                        label = { Text(lens.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            DashboardSwitchRow(
                                label = "Safe-Search Content Filter",
                                checked = ecoState.settings.safeSearchEnabled,
                                onCheckedChange = { v -> PivaBrowserEcosystemStore.updateSettings { it.copy(safeSearchEnabled = v) } }
                            )
                            DashboardSwitchRow(
                                label = "Top Instant Answer & Citation Card",
                                checked = ecoState.settings.instantAnswersEnabled,
                                onCheckedChange = { v -> PivaBrowserEcosystemStore.updateSettings { it.copy(instantAnswersEnabled = v) } }
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Local Domain Preferences (${ecoState.domainPreferences.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = domainInput,
                                onValueChange = { domainInput = it },
                                placeholder = { Text("e.g. wikipedia.org or spam-site.com") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_domain_pref_input")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        if (domainInput.isNotBlank()) {
                                            PivaBrowserEcosystemStore.setDomainPreference(domainInput, "BOOST")
                                            domainInput = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_boost_domain_btn")
                                ) {
                                    Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Boost")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (domainInput.isNotBlank()) {
                                            PivaBrowserEcosystemStore.setDomainPreference(domainInput, "BLOCK")
                                            domainInput = ""
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_block_domain_btn")
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Block")
                                }
                            }

                            if (ecoState.domainPreferences.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ecoState.domainPreferences.forEach { pref ->
                                        val isBoost = pref.action == "BOOST"
                                        AssistChip(
                                            onClick = { PivaBrowserEcosystemStore.removeDomainPreference(pref.domainHost) },
                                            label = {
                                                Text(
                                                    text = "${if (isBoost) "▲" else "✕"} ${pref.domainHost}",
                                                    color = if (isBoost) Color(0xFF10B981) else Color(0xFFEF4444),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(Icons.Default.Close, contentDescription = "Remove rule", modifier = Modifier.size(14.dp))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // =================================================================
                    // CARD 3: WORKSPACES, OFFLINE VAULT & DOWNLOAD MANAGER
                    // =================================================================
                    item(key = "card_3_workspaces_vault_downloads") {
                        val activeTabs = ecoState.tabs.filter { it.workspaceId == ecoState.activeWorkspaceId }
                        val sleepingCount = ecoState.tabs.count { it.isSleeping }
                        val filteredDownloads = ecoState.downloads.filter {
                            selectedDownloadFilter == DownloadFileCategory.ALL ||
                                it.fileType.equals(selectedDownloadFilter.label, ignoreCase = true)
                        }

                        DashboardModularCard(
                            cardTag = "dashboard_card_3_workspaces",
                            badge = "CARD 3",
                            title = "Workspaces, Offline Vault & Downloads",
                            subtitle = "On-device Work/Study/Shopping tabs, sleeping tabs & JSON backup",
                            icon = Icons.Default.Folder,
                            accentColor = Color(0xFF8B5CF6)
                        ) {
                            // Local Workspaces row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ecoState.workspaces.forEach { ws ->
                                    val count = ecoState.tabs.count { it.workspaceId == ws.workspaceId }
                                    FilterChip(
                                        selected = ecoState.activeWorkspaceId == ws.workspaceId,
                                        onClick = { PivaBrowserEcosystemStore.selectWorkspace(ws.workspaceId) },
                                        label = { Text("${ws.name} ($count)", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newWorkspaceName,
                                    onValueChange = { newWorkspaceName = it },
                                    placeholder = { Text("New local workspace…") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        if (newWorkspaceName.isNotBlank()) {
                                            PivaBrowserEcosystemStore.createWorkspace(newWorkspaceName)
                                            newWorkspaceName = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("dashboard_add_workspace_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Create workspace", modifier = Modifier.size(18.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Tabs in Workspace (${activeTabs.size}) • Sleeping: $sleepingCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                AssistChip(
                                    onClick = { PivaBrowserEcosystemStore.sleepInactiveTabsNow() },
                                    leadingIcon = { Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Sleep Idle", style = MaterialTheme.typography.labelSmall) }
                                )
                            }

                            activeTabs.take(5).forEach { tab ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (tab.isSleeping) "💤 ${tab.title}" else tab.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${tab.groupName} • ${tab.url}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { PivaBrowserEcosystemStore.toggleTabSleep(tab.tabId, !tab.isSleeping) }
                                    ) {
                                        Icon(
                                            imageVector = if (tab.isSleeping) Icons.Default.WbSunny else Icons.Default.Bedtime,
                                            contentDescription = if (tab.isSleeping) "Wake tab" else "Sleep tab",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { PivaBrowserEcosystemStore.closeTab(tab.tabId) }) {
                                        Icon(Icons.Default.Close, contentDescription = "Close tab", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            // Built-In Download Manager
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Download Manager (${ecoState.downloads.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                AssistChip(
                                    onClick = {
                                        PivaBrowserEcosystemStore.enqueueDownload(
                                            fileName = "piva-local-backup.json",
                                            url = "piva://local/backup.json",
                                            totalBytes = 48_000L
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Save Snapshot", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DownloadFileCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = selectedDownloadFilter == cat,
                                        onClick = { selectedDownloadFilter = cat },
                                        label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            filteredDownloads.take(4).forEach { dl ->
                                val progress = (dl.downloadedBytes.toFloat() / dl.totalBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                        .padding(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(dl.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${dl.fileType} • ${dl.status} (${(progress * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (dl.status != "COMPLETED") {
                                            IconButton(onClick = { PivaBrowserEcosystemStore.toggleDownloadPauseResume(dl.downloadId) }) {
                                                Icon(
                                                    imageVector = if (dl.status == "DOWNLOADING") Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = "Pause or resume download",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(onClick = { PivaBrowserEcosystemStore.removeDownload(dl.downloadId) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove download", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            // One-tap Local JSON Backup Export
                            FilledTonalButton(
                                onClick = {
                                    val json = PivaBrowserEcosystemStore.exportLocalBackupJson()
                                    backupPreviewJson = json
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Piva Local JSON Backup", json))
                                    Toast.makeText(context, "Local JSON backup copied to clipboard", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_export_json_backup_btn")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Export Local JSON Backup (${ecoState.bookmarks.size} Bookmarks)")
                            }
                            if (!backupPreviewJson.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = backupPreviewJson!!.take(220) + "…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // =================================================================
                    // CARD 4: PERFORMANCE & BATTERY
                    // =================================================================
                    item(key = "card_4_performance_battery") {
                        DashboardModularCard(
                            cardTag = "dashboard_card_4_performance",
                            badge = "CARD 4",
                            title = "Performance & Battery",
                            subtitle = "Auto-tab-sleep timer, image data saver, dark mode override & cache",
                            icon = Icons.Default.BatteryChargingFull,
                            accentColor = Color(0xFFF59E0B)
                        ) {
                            Text(
                                text = "Auto-Tab-Sleep Timer",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(5 to "5 min", 15 to "15 min", 30 to "30 min", 60 to "60 min", 0 to "Off").forEach { (mins, label) ->
                                    FilterChip(
                                        selected = ecoState.settings.autoTabSleepMinutes == mins,
                                        onClick = {
                                            PivaBrowserEcosystemStore.updateSettings { it.copy(autoTabSleepMinutes = mins) }
                                            if (mins > 0) PivaBrowserEcosystemStore.sleepInactiveTabsNow()
                                        },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            DashboardSwitchRow(
                                label = "Image-Loading Data Saver (Blocks Heavy Images)",
                                checked = ecoState.settings.imageDataSaverEnabled,
                                onCheckedChange = { v -> PivaBrowserEcosystemStore.updateSettings { it.copy(imageDataSaverEnabled = v) } }
                            )
                            DashboardSwitchRow(
                                label = "Force Dark Mode Override on Web Pages",
                                checked = ecoState.settings.forceDarkModeWebEnabled,
                                onCheckedChange = { v -> PivaBrowserEcosystemStore.updateSettings { it.copy(forceDarkModeWebEnabled = v) } }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    PivaBrowserEcosystemStore.clearBrowserCache(context)
                                    Toast.makeText(context, "Browser cache cleared", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_clear_cache_btn")
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("One-Tap Clear Local Cache")
                            }
                        }
                    }

                    // =================================================================
                    // CARD 5: CRAWLER & INDEX MONITOR
                    // =================================================================
                    item(key = "card_5_crawler_index_monitor") {
                        DashboardModularCard(
                            cardTag = "dashboard_card_5_crawler",
                            badge = "CARD 5",
                            title = "24/7 Crawler & Index Monitor",
                            subtitle = "Polite robots.txt frontier, SimHash dedup & live index telemetry",
                            icon = Icons.Default.Public,
                            accentColor = Color(0xFF0EA5E9)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DashboardMetricTile("Pages/Hr", "${crawlerTelemetry.pagesPerHour}", Color(0xFF0EA5E9), Modifier.weight(1f))
                                DashboardMetricTile("Queue", "${crawlerTelemetry.queueDepth}", Color(0xFF8B5CF6), Modifier.weight(1f))
                                DashboardMetricTile("Domains", "${crawlerTelemetry.activeDomainsCount}", Color(0xFF10B981), Modifier.weight(1f))
                                DashboardMetricTile("Err %", "${crawlerTelemetry.errorRatePercent}%", Color(0xFFEF4444), Modifier.weight(1f))
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Index Size: ${crawlerTelemetry.indexSize} pages • Duplicates Skipped: ${crawlerTelemetry.duplicatePagesSkipped}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (crawlerTelemetry.isRunning) {
                                            PivaContinuousCrawlerEngine.stopContinuousDaemon()
                                        } else {
                                            PivaContinuousCrawlerEngine.startContinuousDaemon()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_toggle_crawler_daemon_btn")
                                ) {
                                    Icon(
                                        imageVector = if (crawlerTelemetry.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (crawlerTelemetry.isRunning) "Pause 24/7" else "Start 24/7")
                                }
                                FilledTonalButton(
                                    onClick = {
                                        scope.launch {
                                            val count = PivaContinuousCrawlerEngine.runSingleCrawlCycle(maxBatchSize = 3)
                                            crawlSubmitFeedback = "Crawl cycle finished ($count page(s) indexed)"
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Run Cycle Now")
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = crawlUrlInput,
                                onValueChange = { crawlUrlInput = it },
                                label = { Text("Submit URL to Crawl") },
                                placeholder = { Text("https://en.wikipedia.org/wiki/Web_crawler") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_submit_crawl_url_input")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FilledTonalButton(
                                onClick = {
                                    val res = PivaContinuousCrawlerEngine.submitUrlToCrawl(crawlUrlInput)
                                    crawlSubmitFeedback = res.fold(
                                        onSuccess = {
                                            crawlUrlInput = ""
                                            "Submitted ${it.url} to polite crawl queue"
                                        },
                                        onFailure = { it.message ?: "Invalid URL" }
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_submit_crawl_url_btn")
                            ) {
                                Text("Submit URL to Crawl Queue")
                            }

                            if (crawlSubmitFeedback.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = crawlSubmitFeedback,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (crawlerTelemetry.recentLog.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                crawlerTelemetry.recentLog.take(3).forEach { logLine ->
                                    Text(
                                        text = "• $logLine",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val recentIndexedPages = remember(
                                crawlerTelemetry.indexSize,
                                crawlerTelemetry.pagesCrawledTotal
                            ) {
                                PivaContinuousCrawlerEngine.getAllIndexedPagesSnapshot(limit = 5)
                            }
                            if (recentIndexedPages.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Indexed Sites & Posts (<title> + <meta>)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dashboard_indexed_posts_preview")
                                ) {
                                    recentIndexedPages.forEach { page ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = page.title.ifBlank { page.domainHost },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = page.canonicalUrl,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val metaPreview = page.metaDescription
                                                    .ifBlank { page.bodyText.take(180) }
                                                if (metaPreview.isNotBlank()) {
                                                    Text(
                                                        text = metaPreview,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardModularCard(
    cardTag: String,
    badge: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
            .testTag(cardTag)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f))
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(22.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun DashboardMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DashboardSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
