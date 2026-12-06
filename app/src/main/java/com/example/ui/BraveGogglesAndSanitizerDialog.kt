package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BraveGogglePreset
import com.example.data.BraveGogglesAndShieldsEngine
import com.example.data.UrlSanitizationResult

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BraveGogglesAndSanitizerDialog(
    activeGogglePreset: BraveGogglePreset,
    customGoggleDslText: String,
    lastSanitizedUrlReport: UrlSanitizationResult?,
    onSelectGogglePreset: (BraveGogglePreset) -> Unit,
    onUpdateCustomGoggleDsl: (String) -> Unit,
    onSanitizeUrl: (String) -> Unit,
    onOpenSanitizedUrlInReader: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var dslInput by remember(customGoggleDslText) { mutableStateOf(customGoggleDslText) }
    var testUrlInput by remember {
        mutableStateOf(
            lastSanitizedUrlReport?.originalUrl
                ?: "https://www.google.com/amp/s/en.wikipedia.org/wiki/Access_control?utm_source=tracker&fbclid=IwAR99281&gclid=Cj0KCQ&amp=1"
        )
    }
    val parsedRules = remember(activeGogglePreset, dslInput) {
        val rulesText = if (activeGogglePreset == BraveGogglePreset.CUSTOM_USER_DSL) {
            dslInput
        } else {
            activeGogglePreset.defaultDslRules
        }
        BraveGogglesAndShieldsEngine.parseGoggleDsl(rulesText)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .border(
                    1.5.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    RoundedCornerShape(24.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Goggles Ranking Studio & URL De-AMP",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Custom BM25 Re-Ranking DSL (\$boost, \$downrank, \$discard) + Tracking Parameter Stripper",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Goggles Studio")
                    }
                }

                // 1. Goggle Presets Selector
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "1. ACTIVE GOGGLE RE-RANKING LENS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BraveGogglePreset.entries.forEach { preset ->
                                val selected = preset == activeGogglePreset
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectGogglePreset(preset) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(preset.accentHex),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = activeGogglePreset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 2. Live Goggle DSL Editor & Rule Compiler
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "2. CUSTOM GOGGLE DSL RULES (${parsedRules.size} COMPILED)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = if (activeGogglePreset == BraveGogglePreset.CUSTOM_USER_DSL) {
                                dslInput
                            } else {
                                activeGogglePreset.defaultDslRules
                            },
                            onValueChange = {
                                dslInput = it
                                onUpdateCustomGoggleDsl(it)
                            },
                            label = { Text("Goggles DSL (\$boost=N,site=... / \$downrank=N / \$discard)") },
                            minLines = 4,
                            maxLines = 7,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_goggle_dsl_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Active Rules: ${parsedRules.joinToString(" • ") { it.rawRule }.take(72)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    onUpdateCustomGoggleDsl(dslInput)
                                    onDismiss()
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Apply Goggle", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // 3. URL Tracking Parameter Stripper, De-AMP Unwrapper & Farbling Inspector
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "3. URL TRACKER PARAMETER STRIPPER & DE-AMP UNWRAPPER",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Paste any tracking-heavy or Google AMP link to strip utm_*, fbclid, gclid, msclkid, and unwrap AMP redirects before opening:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = testUrlInput,
                            onValueChange = { testUrlInput = it },
                            label = { Text("Dirty / AMP URL to Sanitize") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_sanitizer_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSanitizeUrl(testUrlInput) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Strip Trackers & De-AMP", style = MaterialTheme.typography.labelMedium)
                            }
                            FilledTonalButton(
                                onClick = {
                                    onSanitizeUrl(testUrlInput)
                                    val clean = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(testUrlInput).sanitizedUrl
                                    onOpenSanitizedUrlInReader(clean)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Open Clean in Speedreader", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        val report = lastSanitizedUrlReport
                            ?: BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(testUrlInput)
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Clean Canonical URL: ${report.sanitizedUrl}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Stripped Tracking Params (${report.strippedParams.size}): ${
                                    if (report.strippedParams.isEmpty()) "None detected"
                                    else report.strippedParams.joinToString(", ")
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "De-AMP Unwrapped: ${if (report.wasDeAmped) "YES (Canonical Restored)" else "No AMP wrapper"} • HTTPS-Only: ${if (report.wasHttpsUpgraded) "Upgraded" else "Verified"} • Farbling Fingerprint Hash: #${report.farblingFingerprintHash}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
