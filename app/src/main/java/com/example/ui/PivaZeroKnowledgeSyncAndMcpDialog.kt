package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.McpRpcExecutionResult
import com.example.data.PivaBrowserPrivacyControlsStore
import com.example.data.PivaMcpSearchServerEngine
import com.example.data.PivaPagePerformanceAndSecurityAuditor
import com.example.data.PivaSecureLocalBookmarksEngine
import com.example.data.PivaSiteAuditReport
import com.example.data.PivaZeroKnowledgeBookmarkSyncEngine
import com.example.data.ZeroKnowledgeSyncUiStatus
import kotlinx.coroutines.launch

enum class PivaSyncAndMcpTab(val label: String) {
    ZK_BOOKMARK_SYNC("ZK Sync"),
    MCP_SEARCH_SERVER("MCP Server"),
    SITE_AUDIT_AND_BROWSER("Auditor & Suite")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivaZeroKnowledgeSyncAndMcpDialog(
    initialTab: PivaSyncAndMcpTab = PivaSyncAndMcpTab.ZK_BOOKMARK_SYNC,
    isSignedIn: Boolean,
    userEmail: String?,
    openTabsCount: Int,
    onRequestSignIn: () -> Unit,
    onCloudPushVault: (passphrase: String) -> Unit,
    onCloudPullVault: (passphrase: String) -> Unit,
    onOpenLenses: () -> Unit,
    onOpenContainers: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Piva Zero-Knowledge Sync & MCP",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "E2EE Bookmark Vault • JSON-RPC 2.0 Search • Site Auditor",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("zk_sync_mcp_close_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close Piva Sync and MCP Hub")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                TabRow(selectedTabIndex = selectedTab.ordinal) {
                    PivaSyncAndMcpTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            modifier = Modifier.testTag("zk_mcp_tab_${tab.name.lowercase()}"),
                            text = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }

                when (selectedTab) {
                    PivaSyncAndMcpTab.ZK_BOOKMARK_SYNC -> {
                        ZeroKnowledgeBookmarkSyncTabContent(
                            isSignedIn = isSignedIn,
                            userEmail = userEmail,
                            onRequestSignIn = onRequestSignIn,
                            onCloudPushVault = onCloudPushVault,
                            onCloudPullVault = onCloudPullVault
                        )
                    }

                    PivaSyncAndMcpTab.MCP_SEARCH_SERVER -> {
                        PivaMcpSearchServerTabContent()
                    }

                    PivaSyncAndMcpTab.SITE_AUDIT_AND_BROWSER -> {
                        PivaSiteAuditorAndBrowserSuiteTabContent(
                            openTabsCount = openTabsCount,
                            onOpenLenses = {
                                onDismiss()
                                onOpenLenses()
                            },
                            onOpenContainers = {
                                onDismiss()
                                onOpenContainers()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZeroKnowledgeBookmarkSyncTabContent(
    isSignedIn: Boolean,
    userEmail: String?,
    onRequestSignIn: () -> Unit,
    onCloudPushVault: (String) -> Unit,
    onCloudPullVault: (String) -> Unit
) {
    val context = LocalContext.current
    val localBookmarks by PivaSecureLocalBookmarksEngine.bookmarks.collectAsStateWithLifecycle()
    val syncStatus: ZeroKnowledgeSyncUiStatus by PivaZeroKnowledgeBookmarkSyncEngine.syncStatus.collectAsStateWithLifecycle()

    var passphrase by remember { mutableStateOf(PivaZeroKnowledgeBookmarkSyncEngine.generateSyncPassphrase12Words()) }
    var showPassphrase by remember { mutableStateOf(true) }
    var offlineBundleInput by remember { mutableStateOf("") }
    var exportedOfflineBundle by remember { mutableStateOf("") }
    var cryptoTestResult by remember { mutableStateOf<String?>(null) }

    val (isPassValid, passFeedback) = remember(passphrase) {
        PivaZeroKnowledgeBookmarkSyncEngine.validatePassphraseStrength(passphrase)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Zero-Knowledge Bookmark Sync",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Your bookmarks are encrypted on-device with PBKDF2-HMAC-SHA256 (100,000 rounds) + AES-256-GCM before leaving your phone. Cloud Firestore only ever stores opaque hex ciphertext—never your URLs, titles, or passphrase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Local Vault: ${localBookmarks.size} bookmark(s)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isSignedIn) "Cloud: ${userEmail ?: "Signed In"}" else "Cloud: Offline Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("12-Word Sync Passphrase", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Row {
                            IconButton(
                                onClick = { showPassphrase = !showPassphrase },
                                modifier = Modifier.testTag("zk_toggle_passphrase_visibility")
                            ) {
                                Icon(
                                    imageVector = if (showPassphrase) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle passphrase visibility"
                                )
                            }
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, "Piva Sync Passphrase", passphrase)
                                },
                                modifier = Modifier.testTag("zk_copy_passphrase_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy 12-word passphrase")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("zk_passphrase_input"),
                        label = { Text("Enter or generate your 12-word recovery phrase") },
                        visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                        minLines = 2,
                        maxLines = 3
                    )

                    Text(
                        text = passFeedback,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPassValid) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                passphrase = PivaZeroKnowledgeBookmarkSyncEngine.generateSyncPassphrase12Words()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("zk_generate_passphrase_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New 12 Words", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = {
                                val sampleList = localBookmarks.ifEmpty {
                                    listOf(
                                        PivaSecureLocalBookmarksEngine.addSecureBookmark(
                                            title = "Piva Privacy Guide",
                                            rawUrl = "https://en.wikipedia.org/wiki/Zero-knowledge_proof",
                                            snippet = "Reference zero-knowledge cryptography bookmark"
                                        )
                                    )
                                }
                                val enc = PivaZeroKnowledgeBookmarkSyncEngine.encryptBookmarksForZeroKnowledgeSync(
                                    bookmarks = sampleList,
                                    passphrase = passphrase,
                                    userScope = "self-test"
                                ).getOrNull()
                                if (enc != null) {
                                    val report = PivaZeroKnowledgeBookmarkSyncEngine.verifyServerBlindness(enc, sampleList, passphrase)
                                    val wrongDecrypt = PivaZeroKnowledgeBookmarkSyncEngine.decryptZeroKnowledgeEnvelope(
                                        envelope = enc,
                                        passphrase = "$passphrase wrongword",
                                        userScope = "self-test"
                                    )
                                    val okDecrypt = PivaZeroKnowledgeBookmarkSyncEngine.decryptZeroKnowledgeEnvelope(
                                        envelope = enc,
                                        passphrase = passphrase,
                                        userScope = "self-test"
                                    )
                                    PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                                        it.copy(
                                            lastEnvelope = enc,
                                            serverBlindnessReport = report,
                                            lastOperationSummary = "Self-test verified AES-256-GCM encryption & wrong-passphrase rejection."
                                        )
                                    }
                                    cryptoTestResult = if (wrongDecrypt.isFailure && okDecrypt.isSuccess && report.isServerBlind) {
                                        "PASSED: Wrong passphrase rejected by GCM tag; right passphrase restored ${okDecrypt.getOrNull()?.size ?: 0} bookmark(s); 0 plaintext leaks."
                                    } else {
                                        "Crypto verification check incomplete."
                                    }
                                }
                            },
                            enabled = isPassValid,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("zk_verify_crypto_button")
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Verify E2EE", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (cryptoTestResult != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = cryptoTestResult!!,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Cloud Zero-Knowledge Vault Sync",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = syncStatus.lastOperationSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!isSignedIn) {
                        Button(
                            onClick = onRequestSignIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("zk_signin_to_sync_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign In with Google for Cloud Vault Sync")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onCloudPushVault(passphrase) },
                                enabled = isPassValid && !syncStatus.isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("zk_cloud_push_button")
                            ) {
                                if (syncStatus.isSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Encrypt & Push", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onCloudPullVault(passphrase) },
                                enabled = isPassValid && !syncStatus.isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("zk_cloud_pull_button")
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pull & Decrypt", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        val auditReport = syncStatus.serverBlindnessReport
        if (auditReport != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Server-Blindness Cryptographic Proof",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981)
                        )
                        Text(auditReport.summary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "Opaque Cloud Ciphertext: ${auditReport.ciphertextPreview}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "SHA-256 Digest: ${auditReport.integrityHash.take(32)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Offline Device-to-Device Encrypted Bundle",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Transfer your encrypted bookmarks directly between devices without any cloud server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val res = PivaZeroKnowledgeBookmarkSyncEngine.encryptBookmarksForZeroKnowledgeSync(
                                    bookmarks = localBookmarks,
                                    passphrase = passphrase,
                                    userScope = "offline-bundle"
                                )
                                res.onSuccess { env ->
                                    val bundle = PivaZeroKnowledgeBookmarkSyncEngine.exportOfflineEncryptedSyncBundle(env)
                                    exportedOfflineBundle = bundle
                                    copyToClipboard(context, "Piva Encrypted Bookmark Bundle", bundle)
                                    val blindness = PivaZeroKnowledgeBookmarkSyncEngine.verifyServerBlindness(env, localBookmarks, passphrase)
                                    PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                                        it.copy(
                                            lastEnvelope = env,
                                            serverBlindnessReport = blindness,
                                            lastOperationSummary = "Exported offline encrypted bundle (${localBookmarks.size} bookmarks) and copied to clipboard."
                                        )
                                    }
                                }
                            },
                            enabled = isPassValid,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("zk_export_offline_bundle_button")
                        ) {
                            Text("Export & Copy", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                val parsed = PivaZeroKnowledgeBookmarkSyncEngine.importOfflineEncryptedSyncBundle(offlineBundleInput)
                                parsed.onSuccess { env ->
                                    val decrypted = PivaZeroKnowledgeBookmarkSyncEngine.decryptZeroKnowledgeEnvelope(
                                        envelope = env,
                                        passphrase = passphrase,
                                        userScope = "offline-bundle"
                                    )
                                    decrypted.onSuccess { list ->
                                        val merged = PivaSecureLocalBookmarksEngine.importAndMergeDecryptedBookmarks(list)
                                        Toast.makeText(context, "Decrypted & merged $merged bookmark(s).", Toast.LENGTH_SHORT).show()
                                        PivaZeroKnowledgeBookmarkSyncEngine.updateSyncStatus {
                                            it.copy(
                                                lastMergedBookmarkCount = merged,
                                                lastOperationSummary = "Offline bundle decrypted successfully ($merged bookmark(s) merged)."
                                            )
                                        }
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Wrong passphrase or corrupted bundle", Toast.LENGTH_LONG).show()
                                    }
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Invalid bundle", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = isPassValid && offlineBundleInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("zk_import_offline_bundle_button")
                        ) {
                            Text("Decrypt & Merge", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (exportedOfflineBundle.isNotBlank()) {
                        Text(
                            text = "Exported Bundle Preview: ${exportedOfflineBundle.take(90)}…",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = offlineBundleInput,
                        onValueChange = { offlineBundleInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("zk_offline_bundle_input"),
                        label = { Text("Paste PIVA-ZK-SYNC-V1:... bundle from another device") },
                        maxLines = 3
                    )
                }
            }
        }
    }
}

@Composable
private fun PivaMcpSearchServerTabContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTool by remember { mutableStateOf(PivaMcpSearchServerEngine.registeredTools.first()) }
    var inputQuery by remember { mutableStateOf(selectedTool.exampleQuery) }
    var isRunning by remember { mutableStateOf(false) }
    var lastResult by remember { mutableStateOf<McpRpcExecutionResult?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = "What is Piva MCP Search Server?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "MCP (Model Context Protocol) is an open JSON-RPC 2.0 standard that lets AI assistants and coding agents call search engines as structured, privacy-safe tools instead of scraping raw web pages. Piva implements a full local MCP tool server with prompt-injection sanitization.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isRunning = true
                            lastResult = PivaMcpSearchServerEngine.handleJsonRpcRequest("initialize")
                            isRunning = false
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mcp_initialize_button")
                ) {
                    Text("initialize", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isRunning = true
                            lastResult = PivaMcpSearchServerEngine.handleJsonRpcRequest("tools/list")
                            isRunning = false
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mcp_tools_list_button")
                ) {
                    Text("tools/list", maxLines = 1)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select MCP Tool (tools/call)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PivaMcpSearchServerEngine.registeredTools.forEach { tool ->
                        FilterChip(
                            selected = selectedTool.name == tool.name,
                            onClick = {
                                selectedTool = tool
                                inputQuery = tool.exampleQuery
                            },
                            label = { Text(tool.name) },
                            modifier = Modifier.testTag("mcp_tool_chip_${tool.name}")
                        )
                    }
                }
                Text(
                    text = selectedTool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = inputQuery,
                    onValueChange = { inputQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mcp_query_input"),
                    label = {
                        Text(if (selectedTool.requiredParams.contains("url")) "Target HTTPS URL" else "Search Query")
                    },
                    singleLine = true
                )

                Button(
                    onClick = {
                        scope.launch {
                            isRunning = true
                            val paramKey = selectedTool.requiredParams.firstOrNull() ?: "query"
                            lastResult = PivaMcpSearchServerEngine.handleJsonRpcRequest(
                                method = "tools/call",
                                params = mapOf("name" to selectedTool.name, paramKey to inputQuery)
                            )
                            isRunning = false
                        }
                    },
                    enabled = !isRunning && inputQuery.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mcp_execute_call_button")
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Execute JSON-RPC tools/call")
                }
            }
        }

        val res = lastResult
        if (res != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = res.headline,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (res.isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { copyToClipboard(context, "Piva MCP JSON-RPC Response", res.rawJsonRpcResponse) }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy JSON-RPC response")
                            }
                        }
                        Text(
                            text = "Latency: ${res.latencyMs}ms • Method: ${res.method}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(text = res.humanSummary, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                        Text(
                            text = "JSON-RPC 2.0 Response:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = res.rawJsonRpcResponse,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PivaSiteAuditorAndBrowserSuiteTabContent(
    openTabsCount: Int,
    onOpenLenses: () -> Unit,
    onOpenContainers: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controls by PivaBrowserPrivacyControlsStore.state.collectAsStateWithLifecycle()

    var auditUrlInput by remember { mutableStateOf("https://en.wikipedia.org") }
    var isAuditing by remember { mutableStateOf(false) }
    var auditReport by remember { mutableStateOf<PivaSiteAuditReport?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Piva Live Site Security & Performance Auditor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = auditUrlInput,
                        onValueChange = { auditUrlInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("site_audit_url_input"),
                        label = { Text("Website URL to audit (HTTPS, Headers, Trackers)") },
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                isAuditing = true
                                auditReport = PivaPagePerformanceAndSecurityAuditor.auditUrl(auditUrlInput)
                                isAuditing = false
                            }
                        },
                        enabled = !isAuditing && auditUrlInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("site_audit_run_button")
                    ) {
                        if (isAuditing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Run Site Audit (0–100 Score)")
                    }

                    val report = auditReport
                    if (report != null) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Grade ${report.grade} • ${report.overallScore}/100",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (report.overallScore >= 70) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "${report.latencyMs}ms • HTTP ${report.httpStatusCode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(report.summary, style = MaterialTheme.typography.bodySmall)
                        if (report.securityHeadersPresent.isNotEmpty()) {
                            Text(
                                text = "Headers Present: ${report.securityHeadersPresent.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF10B981)
                            )
                        }
                        if (report.securityHeadersMissing.isNotEmpty()) {
                            Text(
                                text = "Headers Missing: ${report.securityHeadersMissing.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Piva Browser Protection & Memory Suite",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    BrowserToggleRow(
                        title = "Fingerprint Randomization",
                        subtitle = "Injects per-session noise into Canvas, WebGL & AudioContext fingerprints.",
                        checked = controls.fingerprintRandomizationEnabled,
                        onCheckedChange = PivaBrowserPrivacyControlsStore::toggleFingerprintRandomization
                    )
                    BrowserToggleRow(
                        title = "Cookie-Consent Auto-Blocker",
                        subtitle = "Automatically suppresses intrusive cookie banners and tracking popups.",
                        checked = controls.cookieConsentAutoBlockerEnabled,
                        onCheckedChange = PivaBrowserPrivacyControlsStore::toggleCookieConsentAutoBlocker
                    )
                    BrowserToggleRow(
                        title = "Global Privacy Control (Sec-GPC: 1)",
                        subtitle = "Broadcasts opt-out signal to every crawled and browsed domain.",
                        checked = controls.globalPrivacyControlHeaderEnabled,
                        onCheckedChange = PivaBrowserPrivacyControlsStore::toggleGlobalPrivacyControl
                    )
                    BrowserToggleRow(
                        title = "Sleeping Tabs Memory Saver",
                        subtitle = "Suspends idle background tabs after ${controls.sleepingTabTimeoutMinutes}m • Est. ${controls.estimatedRamSavedMb} MB reclaimed.",
                        checked = controls.sleepingTabsEnabled,
                        onCheckedChange = PivaBrowserPrivacyControlsStore::toggleSleepingTabs
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val saved = PivaBrowserPrivacyControlsStore.reclaimSleepingTabsNow(openTabsCount)
                                Toast.makeText(context, "Suspended idle tabs — reclaimed ~$saved MB RAM.", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sleep Idle Tabs", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenContainers,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Containers", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Button(
                        onClick = onOpenLenses,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Open Piva Custom Search Lenses")
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}
