package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BrowserTabSession

/**
 * Arc/Chrome-style 2-Column Visual Tab Grid with dedicated Standard vs Private Incognito Tabs,
 * Swipe-to-Close gestures, container color accents, and 1-tap "Burn Private Tabs".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivaVisualTabGridDialog(
    openTabs: List<BrowserTabSession>,
    activeTabId: String,
    onSwitchTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewStandardTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onBurnAllPrivateTabs: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeIsIncognito = openTabs.firstOrNull { it.tabId == activeTabId }?.isIncognito == true
    var showPrivateMode by remember { mutableStateOf(activeIsIncognito) }

    val standardTabs = remember(openTabs) { openTabs.filter { !it.isIncognito } }
    val privateTabs = remember(openTabs) { openTabs.filter { it.isIncognito } }
    val displayedTabs = if (showPrivateMode) privateTabs else standardTabs

    val incognitoAccent = Color(0xFF9333EA)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
                .testTag("visual_tab_grid_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = if (showPrivateMode) Color(0xFF14111F) else MaterialTheme.colorScheme.background,
            border = BorderStroke(
                1.dp,
                if (showPrivateMode) incognitoAccent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Surface(
                    color = if (showPrivateMode) Color(0xFF1E192E) else MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (showPrivateMode) Icons.Default.VisibilityOff else Icons.Default.Public,
                                    contentDescription = null,
                                    tint = if (showPrivateMode) Color(0xFFC084FC) else MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = if (showPrivateMode) "Private Incognito Tabs" else "Visual Tab Grid",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (showPrivateMode) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (showPrivateMode) {
                                            "Zero history • Cookies & storage wiped on close"
                                        } else {
                                            "Swipe any tab card left or right to close"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (showPrivateMode) Color(0xFFD8B4FE) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("visual_tab_grid_close")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close tab grid",
                                    tint = if (showPrivateMode) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Standard vs Private Mode Switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !showPrivateMode,
                                onClick = { showPrivateMode = false },
                                label = {
                                    Text(
                                        text = "Standard (${standardTabs.size})",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Public,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("tab_grid_standard_chip")
                            )
                            FilterChip(
                                selected = showPrivateMode,
                                onClick = { showPrivateMode = true },
                                label = {
                                    Text(
                                        text = "Private (${privateTabs.size})",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("tab_grid_private_chip")
                            )
                        }
                    }
                }

                // 2-Column Visual Tab Grid with Swipe-to-Close
                if (displayedTabs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = Color(0xFFC084FC),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "No Private Incognito Tabs Open",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Private tabs never save search history and wipe cookies and site storage automatically when closed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD8B4FE)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    onNewPrivateTab()
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = incognitoAccent),
                                modifier = Modifier.testTag("open_first_private_tab_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Private Tab")
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(displayedTabs, key = { it.tabId }) { tab ->
                            val isActive = tab.tabId == activeTabId
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    if (value == SwipeToDismissBoxValue.StartToEnd || value == SwipeToDismissBoxValue.EndToStart) {
                                        val isLastTab = displayedTabs.size <= 1
                                        onCloseTab(tab.tabId)
                                        if (isLastTab) onDismiss()
                                        true
                                    } else {
                                        false
                                    }
                                }
                            )
                            val domain = remember(tab.readerTargetUrl, tab.queryOrUrl) {
                                val raw = tab.readerTargetUrl ?: tab.queryOrUrl
                                raw.substringAfter("://", "").substringBefore("/").removePrefix("www.")
                                    .ifBlank { "New Tab" }
                            }
                            val cardAccent = if (tab.isIncognito) incognitoAccent else Color(tab.container.accentHex)

                            SwipeToDismissBox(
                                state = dismissState,
                                backgroundContent = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                MaterialTheme.colorScheme.errorContainer,
                                                RoundedCornerShape(16.dp)
                                            )
                                            .padding(12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteSweep,
                                            contentDescription = "Swipe to close tab",
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("visual_tab_card_${tab.tabId}")
                            ) {
                                Card(
                                    onClick = {
                                        onSwitchTab(tab.tabId)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (showPrivateMode) Color(0xFF261F3B) else MaterialTheme.colorScheme.surface
                                    ),
                                    border = BorderStroke(
                                        width = if (isActive) 2.dp else 1.dp,
                                        color = if (isActive) cardAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(152.dp)
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        // Top Accent Strip
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .background(cardAccent)
                                        )
                                        // Tab Header Row
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 2.dp, top = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (tab.isIncognito) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "Private Incognito",
                                                    tint = Color(0xFFC084FC),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            } else {
                                                PivaBrandLogoBadge(
                                                    domain = domain,
                                                    brandName = tab.title,
                                                    size = 18.dp
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = tab.title.ifBlank { "Piva Start" },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (showPrivateMode) Color.White else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    val isLastTab = displayedTabs.size <= 1
                                                    onCloseTab(tab.tabId)
                                                    if (isLastTab) onDismiss()
                                                },
                                                modifier = Modifier.testTag("close_tab_btn_${tab.tabId}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Close tab ${tab.title}",
                                                    tint = if (showPrivateMode) Color(0xFFD8B4FE) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }

                                        // Visual Preview Body
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = tab.readerTargetTitle?.takeIf { it.isNotBlank() }
                                                    ?: tab.queryOrUrl.ifBlank { "Search the open web privately" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (showPrivateMode) Color(0xFFE9D5FF) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    color = cardAccent.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = if (tab.isIncognito) "Private" else tab.container.shortBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (showPrivateMode) Color(0xFFE9D5FF) else cardAccent,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Shield,
                                                        contentDescription = null,
                                                        tint = if (showPrivateMode) Color(0xFFC084FC) else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = "${tab.blockedTrackersInTab}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (showPrivateMode) Color(0xFFD8B4FE) else MaterialTheme.colorScheme.onSurfaceVariant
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

                // Bottom Action Bar
                Surface(
                    color = if (showPrivateMode) Color(0xFF1E192E) else MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onNewStandardTab()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_grid_new_standard_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Tab", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                onNewPrivateTab()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_grid_new_private_btn")
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Private", maxLines = 1)
                        }
                        if (privateTabs.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    onBurnAllPrivateTabs()
                                    showPrivateMode = false
                                },
                                modifier = Modifier.testTag("tab_grid_burn_private_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "Burn all private tabs",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
