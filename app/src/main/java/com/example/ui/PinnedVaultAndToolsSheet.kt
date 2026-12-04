package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.InstantToolsAndOperatorsEngine
import com.example.data.SearchSection
import com.example.data.local.PinnedVaultEntity

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PinnedVaultAndToolsSheet(
    initialTab: Int,
    pinnedItems: List<PinnedVaultEntity>,
    onOpenInReader: (String, String, String) -> Unit,
    onUnpinItem: (String) -> Unit,
    onWipeAllPinned: () -> Unit,
    onExecuteToolOrBangQuery: (String, SearchSection?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }

    // Interactive Zero-Network Hash & Calculator Sandbox inputs
    var toolQueryInput by remember { mutableStateOf("sha256 what is access") }
    val evaluatedTool = remember(toolQueryInput) {
        InstantToolsAndOperatorsEngine.evaluateInstantTool(toolQueryInput)
    }

    // Interactive Site SEO, Trust & Monetization Optimizer Studio inputs
    var seoTargetKeyword by remember { mutableStateOf("what is access") }
    var seoDomainUrl by remember { mutableStateOf("https://mysearchsite.org/guides/access-control") }
    var seoPageTitle by remember { mutableStateOf("What is Access Control? Complete Zero-Trust Security & RBAC Guide") }
    var seoMetaDesc by remember {
        mutableStateOf("Learn what access control is in computing and security, how Role-Based Access Control (RBAC) works, and how to implement zero-trust authentication.")
    }
    var seoBacklinksInput by remember { mutableStateOf("1450") }
    var seoCitationsInput by remember { mutableStateOf("190") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selectedTab == 0) Icons.Default.Bookmark else Icons.Default.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Research Vault, Tools & SEO Trust Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pinboard (${pinnedItems.size}) • Instant Tools • Site SEO & Monetization Simulator",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_vault_tools_sheet_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close vault and tools sheet")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Switcher Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Vault (${pinnedItems.size})") },
                    modifier = Modifier.testTag("vault_tab_pinboard")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    leadingIcon = { Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Instant Tools") },
                    modifier = Modifier.testTag("vault_tab_tools")
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    leadingIcon = { Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("SEO & Trust Studio") },
                    modifier = Modifier.testTag("vault_tab_seo_studio")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (selectedTab) {
                0 -> {
                    if (pinnedItems.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Your Local Research Pinboard Vault is Empty",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tap the Bookmark icon on any Website, Code Repository, News article, or inside the Zero-Trace Reader to save items locally on-device with zero cloud tracking. Export your research dossier as Markdown anytime.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        // Top Actions: Export as Markdown Research Dossier + Wipe Vault
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val markdown = buildString {
                                        appendLine("# ZeroTrace Research Dossier (${pinnedItems.size} items)")
                                        appendLine()
                                        pinnedItems.forEachIndexed { idx, item ->
                                            appendLine("${idx + 1}. **[${item.title}](${item.url})** (${item.sectionType} • ${item.sourceNode})")
                                            appendLine("   > ${item.snippet}")
                                            appendLine()
                                        }
                                    }
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("ZeroTrace Markdown Dossier", markdown))
                                    copiedFeedback = "Copied ${pinnedItems.size} items as Markdown Research Dossier!"
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_vault_markdown_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Markdown")
                            }

                            FilledTonalButton(
                                onClick = {
                                    val markdown = buildString {
                                        appendLine("ZeroTrace Research Dossier:")
                                        pinnedItems.forEach { item ->
                                            appendLine("• ${item.title} — ${item.url}")
                                        }
                                    }
                                    try {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, markdown)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Research Dossier"))
                                    } catch (_: Exception) {
                                    }
                                },
                                modifier = Modifier.testTag("share_vault_dossier_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share dossier", modifier = Modifier.size(16.dp))
                            }

                            FilledTonalButton(
                                onClick = {
                                    onWipeAllPinned()
                                    copiedFeedback = "Vault wiped clean."
                                },
                                modifier = Modifier.testTag("wipe_vault_button")
                            ) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = "Wipe vault",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (!copiedFeedback.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = copiedFeedback!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(pinnedItems, key = { it.url }) { item ->
                                Card(
                                    onClick = {
                                        onDismiss()
                                        onOpenInReader(item.title, item.url, item.sourceNode)
                                    },
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "${item.sectionType} • ${item.domain}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onUnpinItem(item.url) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "Unpin item",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.snippet,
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

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Interactive Zero-Network Instant Calculator / Hash / Unit Studio
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.EnhancedEncryption,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Zero-Network Instant Answer & Crypto Studio",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Type a math formula (e.g. 2048 * 64), unit conversion (100 km in miles, 64 gb in mb), cryptographic hash (sha256 access, base64 access), or HTTP code (http 403):",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = toolQueryInput,
                                        onValueChange = { toolQueryInput = it },
                                        singleLine = true,
                                        label = { Text("Instant Tool Expression") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("instant_tool_studio_input")
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            "sha256 what is access",
                                            "base64 zero trace",
                                            "uuid",
                                            "password 24",
                                            "cidr 192.168.1.0/24",
                                            "urlencode what is access?",
                                            "http 403",
                                            "64 gb in mb",
                                            "100 usd in eur",
                                            "(1024 * 8) / 16"
                                        ).forEach { preset ->
                                            AssistChip(
                                                onClick = { toolQueryInput = preset },
                                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }

                                    if (evaluatedTool != null) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = evaluatedTool.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = evaluatedTool.primaryOutput,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = evaluatedTool.secondaryOutput,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // !Bang Shortcuts & Search Operators Directory
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "!Bang Shortcuts & Google Search Operators",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Supported operators: site:domain.com, inurl:term, intitle:term, filetype:pdf, \"exact phrase\", -exclude, plus !bang shortcuts:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    InstantToolsAndOperatorsEngine.SUPPORTED_BANGS.forEach { bang ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${bang.trigger} — ${bang.label}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = bang.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    onDismiss()
                                                    onExecuteToolOrBangQuery("${bang.trigger} what is access", bang.targetSection)
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text("Try ${bang.trigger}", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val liveSimulatedScore = remember(
                        seoTargetKeyword,
                        seoDomainUrl,
                        seoPageTitle,
                        seoMetaDesc,
                        seoBacklinksInput,
                        seoCitationsInput
                    ) {
                        com.example.data.Bm25RankingEngine.scoreDocument(
                            rawQuery = seoTargetKeyword.ifBlank { "what is access" },
                            title = seoPageTitle.ifBlank { "Untitled Page" },
                            snippet = seoMetaDesc.ifBlank { "No meta description" },
                            urlOrDomain = seoDomainUrl.ifBlank { "https://example.org" },
                            baseDomainAuthority = 0.92,
                            explicitBacklinks = seoBacklinksInput.toIntOrNull() ?: 1200,
                            explicitCitations = seoCitationsInput.toIntOrNull() ?: 150
                        )
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                ),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "LIVE SITE TRUST, RANKING & MONETIZATION SIMULATOR",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Trust Score: ${liveSimulatedScore.trustScorePercent}% • Accuracy: ${liveSimulatedScore.accuracyConfidencePercent}% • SEO Efficiency: ${liveSimulatedScore.seoEfficiencyPercent}% • PageRank: ${liveSimulatedScore.pageRankScore}/10",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Keyword Type: ${liveSimulatedScore.keywordType}\n" +
                                            "What Users Usually Search: ${liveSimulatedScore.popularUserSearchPattern}\n" +
                                            "Title Score: +${liveSimulatedScore.titleMatchBoost} (${seoPageTitle.length}/70 chars) • Meta Score: +${liveSimulatedScore.metaDescriptionScore} (${seoMetaDesc.length}/220 chars)\n" +
                                            "Monetization Readiness: ${liveSimulatedScore.monetizationTier} • Total Hybrid Score: ${liveSimulatedScore.totalScore}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Test & Optimize Your Website Metadata & Backlink Graph",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = seoTargetKeyword,
                                        onValueChange = { seoTargetKeyword = it },
                                        label = { Text("Target Search Keyword (What People Search)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = seoDomainUrl,
                                        onValueChange = { seoDomainUrl = it },
                                        label = { Text("Your Website URL & Hyperlink Slug") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = seoPageTitle,
                                        onValueChange = { seoPageTitle = it },
                                        label = { Text("HTML <title> Tag (Optimal: 35–72 chars)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = seoMetaDesc,
                                        onValueChange = { seoMetaDesc = it },
                                        label = { Text("HTML <meta name=\"description\"> (Optimal: 110–220 chars)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = seoBacklinksInput,
                                            onValueChange = { seoBacklinksInput = it.filter { ch -> ch.isDigit() } },
                                            label = { Text("Backlinks Count") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = seoCitationsInput,
                                            onValueChange = { seoCitationsInput = it.filter { ch -> ch.isDigit() } },
                                            label = { Text("Citations Count") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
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
