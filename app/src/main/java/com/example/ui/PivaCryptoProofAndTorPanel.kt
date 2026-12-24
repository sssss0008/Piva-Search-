package com.example.ui

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.PivaCryptographicZeroLogProofEngine
import com.example.data.PivaTorSocks5ProxyManager
import com.example.data.TorProxyConnectionStatus
import com.example.data.remote.OsmPlaceResult
import com.example.data.remote.PivaOsmMapsConnector
import com.example.data.remote.PivaWorkManagerCrawlScheduler
import kotlinx.coroutines.launch
import java.io.File

// ==================== 1. EXPORTABLE CRYPTOGRAPHIC ZERO-LOG PROOF VIEWER ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CryptographicZeroLogProofTab(
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val proof by PivaCryptographicZeroLogProofEngine.latestProof.collectAsStateWithLifecycle()
    val verification by PivaCryptographicZeroLogProofEngine.lastVerification.collectAsStateWithLifecycle()
    val savedFilePath by PivaCryptographicZeroLogProofEngine.lastSavedFilePath.collectAsStateWithLifecycle()

    var isBusy by remember { mutableStateOf(false) }
    var showRawJson by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (proof == null) {
            isBusy = true
            PivaCryptographicZeroLogProofEngine.generateLiveProof(context)
            isBusy = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("crypto_zerolog_proof_tab"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            // Clipped OLED-safe Hero Attestation Card
            val isFullyClean = proof?.allStoresVerifiedZeroLog == true && verification?.isValid == true
            val accent = if (isFullyClean) Color(0xFF10B981) else Color(0xFFF59E0B)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    accent.copy(alpha = 0.16f),
                                    Color(0xFF38BDF8).copy(alpha = 0.08f)
                                )
                            )
                        )
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.18f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_piva_crypto_proof),
                                        contentDescription = "Cryptographic Zero-Log Proof",
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cryptographic Zero-Log Proof Viewer",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (isFullyClean) {
                                        "VERIFIED: 0 query histories on disk or cloud • ECDSA P-256 + SHA-256 Merkle Root"
                                    } else {
                                        "Audit complete — tap Zeroize & Re-Attest to wipe retained query history"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }

                        verification?.let { ver ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (ver.isValid && ver.allLeavesZeroRetained) {
                                    Color(0xFF10B981).copy(alpha = 0.14f)
                                } else {
                                    Color(0xFFF59E0B).copy(alpha = 0.14f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (ver.isValid && ver.allLeavesZeroRetained) Icons.Default.VerifiedUser else Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (ver.isValid && ver.allLeavesZeroRetained) Color(0xFF10B981) else Color(0xFFF59E0B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = ver.detailMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        val fresh = PivaCryptographicZeroLogProofEngine.zeroizeAllQueryHistoriesAndReAttest(context)
                                        isBusy = false
                                        onNotify("Zeroized disk + cloud query histories and signed fresh proof ${fresh.attestationId}")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                modifier = Modifier.testTag("zeroize_and_reattest_button")
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Zeroize & Re-Attest", color = Color(0xFF031B12), fontWeight = FontWeight.Bold)
                            }

                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        val fresh = PivaCryptographicZeroLogProofEngine.generateLiveProof(context)
                                        isBusy = false
                                        onNotify("Generated live attestation ${fresh.attestationId}")
                                    }
                                },
                                modifier = Modifier.testTag("refresh_crypto_proof_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Re-Audit")
                            }

                            OutlinedButton(
                                onClick = {
                                    val p = proof ?: return@OutlinedButton
                                    val ver = PivaCryptographicZeroLogProofEngine.verifyProofCryptographically(p)
                                    onNotify(ver.detailMessage)
                                },
                                modifier = Modifier.testTag("verify_crypto_proof_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify ECDSA")
                            }
                        }
                    }
                }
            }
        }

        // Export Actions Card
        proof?.let { activeProof ->
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Cryptographic Attestation Digest",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        CryptoKeyValueRow("Attestation ID", activeProof.attestationId)
                        CryptoKeyValueRow("Issued (UTC)", activeProof.issuedAtIsoUtc)
                        CryptoKeyValueRow("Algorithm", "${activeProof.deviceKeyAlgorithm} (${if (activeProof.keyBackedByAndroidKeystore) "Android Keystore" else "JVM EC"})")
                        CryptoKeyValueRow("Merkle Root", activeProof.merkleRootSha256Hex)
                        CryptoKeyValueRow("PubKey SHA-256", activeProof.publicKeyFingerprintSha256)
                        CryptoKeyValueRow("ECDSA Signature", activeProof.signatureBase64.take(56) + "…")

                        HorizontalDivider()

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(
                                onClick = {
                                    val json = PivaCryptographicZeroLogProofEngine.exportSignedProofJson(activeProof)
                                    clipboard.setText(AnnotatedString(json))
                                    onNotify("Copied signed JSON Zero-Log Proof to clipboard")
                                },
                                label = { Text("Copy Proof JSON") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("copy_proof_json_chip")
                            )
                            AssistChip(
                                onClick = {
                                    val json = PivaCryptographicZeroLogProofEngine.exportSignedProofJson(activeProof)
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_SUBJECT, "Piva Search Cryptographic Zero-Log Proof (${activeProof.attestationId})")
                                        putExtra(Intent.EXTRA_TEXT, json)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, "Export Signed Zero-Log Proof"))
                                    }.onFailure {
                                        clipboard.setText(AnnotatedString(json))
                                        onNotify("Copied signed proof JSON (no share target available)")
                                    }
                                },
                                label = { Text("Share Proof") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("share_proof_json_chip")
                            )
                            AssistChip(
                                onClick = {
                                    runCatching {
                                        val file = PivaCryptographicZeroLogProofEngine.saveProofReceiptToAppStorage(context, activeProof)
                                        onNotify("Saved signed receipt: ${file.name}")
                                    }.onFailure {
                                        onNotify("Could not save receipt: ${it.message}")
                                    }
                                },
                                label = { Text("Save .json Receipt") },
                                leadingIcon = { Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("save_proof_file_chip")
                            )
                            FilterChip(
                                selected = showRawJson,
                                onClick = { showRawJson = !showRawJson },
                                label = { Text(if (showRawJson) "Hide Raw JSON" else "Inspect Raw JSON") }
                            )
                        }

                        savedFilePath?.let { path ->
                            Text(
                                text = "Saved receipt: $path",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF10B981)
                            )
                        }

                        AnimatedVisibility(visible = showRawJson) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF090B0E),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFF1B222C), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = PivaCryptographicZeroLogProofEngine.exportSignedProofJson(activeProof),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Audited Merkle Leaves (${activeProof.leaves.size} Disk, Cloud & Network Stores)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            items(activeProof.leaves, key = { it.storeId }) { leaf ->
                val okColor = if (leaf.verifiedZeroRetained) Color(0xFF10B981) else Color(0xFFF59E0B)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, okColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "[${leaf.scope}] ${leaf.storeLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = okColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (leaf.verifiedZeroRetained) "0 RETAINED" else "${leaf.retainedRecordsCount} FOUND",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = okColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = leaf.evidenceSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Leaf SHA-256: ${leaf.leafSha256Hex}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CryptoKeyValueRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ==================== 2. TOR SOCKS5 ONION ROUTING, WORKMANAGER & OSM MAPS TAB ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TorSocks5AndWorkManagerTab(
    onOpenQuickPeek: (String, String) -> Unit,
    onOpenUrlInReader: (String, String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val torCfg by PivaTorSocks5ProxyManager.config.collectAsStateWithLifecycle()
    val wmStatus by PivaWorkManagerCrawlScheduler.status.collectAsStateWithLifecycle()

    var hostInput by remember(torCfg.host) { mutableStateOf(torCfg.host) }
    var portInput by remember(torCfg.port) { mutableStateOf(torCfg.port.toString()) }
    var onionCheckInput by remember { mutableStateOf("https://duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion") }
    var wmSeedUrl by remember { mutableStateOf(wmStatus.lastEnqueuedSeed) }
    var osmQuery by remember { mutableStateOf("Kathmandu, Nepal") }
    var osmResults by remember { mutableStateOf<List<OsmPlaceResult>>(emptyList()) }
    var isSearchingOsm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("tor_socks5_panel_tab"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Tor SOCKS5 Onion Routing Card
        item {
            val statusColor = when (torCfg.connectionStatus) {
                TorProxyConnectionStatus.CONNECTED_READY -> Color(0xFF10B981)
                TorProxyConnectionStatus.PROBING -> Color(0xFF38BDF8)
                TorProxyConnectionStatus.UNREACHABLE_START_ORBOT -> Color(0xFFF59E0B)
                TorProxyConnectionStatus.DISABLED -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Color(0xFFA855F7).copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFA855F7).copy(alpha = 0.16f),
                                    Color(0xFF38BDF8).copy(alpha = 0.08f)
                                )
                            )
                        )
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFA855F7).copy(alpha = 0.2f),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_piva_onion_tor),
                                            contentDescription = "Tor SOCKS5 Routing",
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Tor SOCKS5 Onion Routing",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${torCfg.connectionStatus.label} • Circuit ${torCfg.circuitNonce} • ${torCfg.routedRequestsCount} routed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                }
                            }
                            Switch(
                                checked = torCfg.enabled,
                                onCheckedChange = { enable ->
                                    PivaTorSocks5ProxyManager.updateConfiguration(enabled = enable)
                                    if (enable) {
                                        scope.launch {
                                            val probed = PivaTorSocks5ProxyManager.probeSocks5Daemon()
                                            onNotify(probed.lastProbeMessage)
                                        }
                                    } else {
                                        onNotify("Tor SOCKS5 disabled — direct HTTPS active")
                                    }
                                },
                                modifier = Modifier.testTag("tor_socks5_enable_switch")
                            )
                        }

                        Text(
                            text = torCfg.lastProbeMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hostInput,
                                onValueChange = { hostInput = it },
                                label = { Text("SOCKS5 Host") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f).testTag("tor_host_input")
                            )
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { portInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f).testTag("tor_port_input")
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AssistChip(
                                onClick = {
                                    hostInput = "127.0.0.1"
                                    portInput = "9050"
                                    PivaTorSocks5ProxyManager.updateConfiguration(host = "127.0.0.1", port = 9050)
                                    onNotify("Preset: Orbot / Tor daemon (127.0.0.1:9050)")
                                },
                                label = { Text("Orbot (9050)") }
                            )
                            AssistChip(
                                onClick = {
                                    hostInput = "127.0.0.1"
                                    portInput = "9150"
                                    PivaTorSocks5ProxyManager.updateConfiguration(host = "127.0.0.1", port = 9150)
                                    onNotify("Preset: Tor Browser SOCKS5 (127.0.0.1:9150)")
                                },
                                label = { Text("Tor Browser (9150)") }
                            )
                            FilterChip(
                                selected = torCfg.allowOnionV3Sites,
                                onClick = {
                                    PivaTorSocks5ProxyManager.updateConfiguration(allowOnionV3Sites = !torCfg.allowOnionV3Sites)
                                },
                                label = { Text("Allow .onion v3") }
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = {
                                    val port = portInput.toIntOrNull() ?: 9050
                                    val res = PivaTorSocks5ProxyManager.updateConfiguration(
                                        host = hostInput,
                                        port = port
                                    )
                                    if (res.isFailure) {
                                        onNotify(res.exceptionOrNull()?.message ?: "Invalid SOCKS5 config")
                                    } else {
                                        scope.launch {
                                            val probed = PivaTorSocks5ProxyManager.probeSocks5Daemon()
                                            onNotify(probed.lastProbeMessage)
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("test_tor_handshake_button")
                            ) {
                                Text("Save & Test SOCKS5 Handshake")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val token = PivaTorSocks5ProxyManager.rotateTorCircuitIdentity()
                                    onNotify("New Tor circuit identity: $token")
                                },
                                modifier = Modifier.testTag("rotate_tor_circuit_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Circuit")
                            }
                        }

                        // .onion v3 URL validator
                        HorizontalDivider()
                        Text("Onion v3 URL Validator", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = onionCheckInput,
                                onValueChange = { onionCheckInput = it },
                                label = { Text("Enter .onion v3 address") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            val validOnion = PivaTorSocks5ProxyManager.isValidOnionV3Url(onionCheckInput)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (validOnion) Color(0xFF10B981).copy(alpha = 0.16f) else Color(0xFFEF4444).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (validOnion) "v3 VALID" else "INVALID",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (validOnion) Color(0xFF10B981) else Color(0xFFEF4444),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. WorkManager Background Polite Crawler Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_piva_bot_spider),
                                contentDescription = "WorkManager Piva Bot",
                                tint = Color.Unspecified,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text("WorkManager Background Piva Bot", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Runs completed: ${wmStatus.totalBackgroundRuns} • Periodic 6h: ${if (wmStatus.periodicScheduled) "ON" else "OFF"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Switch(
                            checked = wmStatus.periodicScheduled,
                            onCheckedChange = { enable ->
                                val msg = PivaWorkManagerCrawlScheduler.togglePeriodicBackgroundCrawl(context, enable, wmSeedUrl)
                                onNotify(msg)
                            },
                            modifier = Modifier.testTag("workmanager_periodic_switch")
                        )
                    }
                    OutlinedTextField(
                        value = wmSeedUrl,
                        onValueChange = { wmSeedUrl = it },
                        label = { Text("Background Crawl Seed URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val msg = PivaWorkManagerCrawlScheduler.enqueueImmediateSeedCrawl(context, wmSeedUrl, maxPages = 3)
                            onNotify(msg)
                        },
                        modifier = Modifier.testTag("workmanager_enqueue_now_button")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enqueue WorkManager Crawl Now")
                    }
                    Text(
                        text = wmStatus.lastRunSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. OpenStreetMap Nominatim Local Maps Connector
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF38BDF8))
                        Text("OpenStreetMap Nominatim Live Maps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = osmQuery,
                            onValueChange = { osmQuery = it },
                            label = { Text("Search address, city, or landmark") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("osm_search_input")
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    isSearchingOsm = true
                                    osmResults = PivaOsmMapsConnector.searchPlaces(osmQuery)
                                    isSearchingOsm = false
                                    if (osmResults.isEmpty()) onNotify("No OpenStreetMap matches returned for \"$osmQuery\"")
                                }
                            },
                            enabled = !isSearchingOsm,
                            modifier = Modifier.testTag("osm_search_button")
                        ) {
                            if (isSearchingOsm) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Search, contentDescription = "Search OpenStreetMap", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    osmResults.forEach { place ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(place.displayName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${place.placeType.uppercase()} • Lat ${"%.5f".format(place.latitude)}, Lon ${"%.5f".format(place.longitude)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF38BDF8)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(
                                        onClick = { onOpenQuickPeek(place.displayName.take(40), place.osmMapUrl) },
                                        label = { Text("Quick Peek Map") }
                                    )
                                    AssistChip(
                                        onClick = { onOpenUrlInReader(place.displayName.take(40), place.osmMapUrl, "openstreetmap.org") },
                                        label = { Text("Open Full Map") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp)) }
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

// ==================== 3. QUICK PEEK DRAGGABLE BOTTOMSHEET + POWER BROWSER TOOLS ====================

/**
 * Draggable BottomSheet Quick Peek Browser with:
 * - EasyList/EasyPrivacy Binary Trie Ad/Tracker Blocking (`SafeWebViewSupport`)
 * - Find-in-Page (`findAllAsync` + match counter)
 * - Desktop Site User-Agent toggle
 * - Force Dark Webpages CSS injector
 * - Offline MHTML Page Saver (`saveWebArchive`)
 * - Native Android `DownloadManager` integration
 * - Live Web Inspector (HTML source, JS console logs, active cookies)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivaQuickPeekBrowserBottomSheet(
    title: String,
    url: String,
    onOpenFullBrowser: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    val safeUrl = remember(url) {
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        when {
            lower.startsWith("http://") || lower.startsWith("https://") -> trimmed
            lower.contains("://") || lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") || lower.startsWith("content:") -> "https://en.wikipedia.org"
            else -> "https://$trimmed"
        }
    }
    var geckoController by remember { mutableStateOf<PivaGeckoTabController?>(null) }
    var desktopSite by remember { mutableStateOf(false) }
    var forceDarkCss by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findMatchCounter by remember { mutableStateOf("0/0") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var livePeekUrl by remember(safeUrl) { mutableStateOf(safeUrl) }
    var livePeekTitle by remember(title) { mutableStateOf(title) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("quick_peek_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(620.dp)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = livePeekTitle.ifBlank { title },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = livePeekUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = {
                    val dom = runCatching { java.net.URI(livePeekUrl).host ?: livePeekUrl }.getOrDefault(livePeekUrl)
                    onDismiss()
                    onOpenFullBrowser(livePeekTitle.ifBlank { title }, livePeekUrl, dom)
                }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Full Browser")
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close Quick Peek")
                }
            }

            // Compact Browser Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showFindBar,
                    onClick = { showFindBar = !showFindBar },
                    label = { Text("Find", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("quick_peek_find_chip")
                )
                FilterChip(
                    selected = desktopSite,
                    onClick = {
                        desktopSite = !desktopSite
                        geckoController?.setDesktopMode(desktopSite)
                        statusMessage = if (desktopSite) "Desktop mode enabled" else "Mobile mode restored"
                    },
                    label = { Text("Desktop", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Default.DesktopWindows, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("quick_peek_desktop_chip")
                )
                FilterChip(
                    selected = forceDarkCss,
                    onClick = {
                        forceDarkCss = !forceDarkCss
                        statusMessage = if (forceDarkCss) "Dark mode enabled" else "Light mode restored"
                    },
                    label = { Text("Dark", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.testTag("quick_peek_forcedark_chip")
                )
                AssistChip(
                    onClick = {
                        geckoController?.exportToPdf(context, livePeekTitle.ifBlank { title }) { ok ->
                            statusMessage = if (ok) "Opening Save-as-PDF dialog..." else "PDF export unavailable"
                        }
                    },
                    label = { Text("PDF", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
                AssistChip(
                    onClick = {
                        runCatching {
                            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                            val req = DownloadManager.Request(Uri.parse(livePeekUrl))
                                .setTitle(livePeekTitle.ifBlank { "Piva Download" })
                                .setDescription("Downloaded via Piva Search")
                                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "piva_${System.currentTimeMillis()}.html")
                            dm.enqueue(req)
                            statusMessage = "Download enqueued"
                        }.onFailure {
                            statusMessage = "Download unavailable: ${it.message}"
                        }
                    },
                    label = { Text("Download", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }

            statusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelSmall, color = Color(0xFF10B981))
            }

            // Find-in-Page Bar
            AnimatedVisibility(visible = showFindBar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { q ->
                            findQuery = q
                            if (q.isBlank()) {
                                geckoController?.clearFind()
                                findMatchCounter = "0/0"
                            } else {
                                geckoController?.findInPage(q) { current, total ->
                                    findMatchCounter = "$current/$total"
                                }
                            }
                        },
                        label = { Text("Find in page…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Text(findMatchCounter, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    IconButton(onClick = {
                        geckoController?.findNext(backwards = true) { current, total ->
                            findMatchCounter = "$current/$total"
                        }
                    }) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match")
                    }
                    IconButton(onClick = {
                        geckoController?.findNext(backwards = false) { current, total ->
                            findMatchCounter = "$current/$total"
                        }
                    }) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match")
                    }
                }
            }

            // Embedded Mozilla Firefox GeckoView Pane (100% in-app)
            PivaGeckoWebPane(
                url = safeUrl,
                isDarkTheme = forceDarkCss,
                useTrackingProtection = true,
                onControllerReady = { controller -> geckoController = controller },
                onUrlChanged = { nextUrl -> livePeekUrl = nextUrl },
                onTitleChanged = { nextTitle -> livePeekTitle = nextTitle },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            )
        }
    }
}
