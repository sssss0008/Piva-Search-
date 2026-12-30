package com.example.ui

import com.example.ui.icons.PivaIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.BraveAndFirefoxCoreEcosystemEngine
import com.example.data.BraveFirefoxGoogleExtendedReposEngine
import com.example.data.BraveGogglePreset
import com.example.data.BraveGogglesAndShieldsEngine
import com.example.data.FederatedSearchResponse
import com.example.data.UrlSanitizationResult

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BraveGogglesAndSanitizerDialog(
    activeGogglePreset: BraveGogglePreset,
    customGoggleDslText: String,
    lastSanitizedUrlReport: UrlSanitizationResult?,
    currentSearchResponse: FederatedSearchResponse? = null,
    onSelectGogglePreset: (BraveGogglePreset) -> Unit,
    onUpdateCustomGoggleDsl: (String) -> Unit,
    onSanitizeUrl: (String) -> Unit,
    onOpenSanitizedUrlInReader: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var dslInput by remember(customGoggleDslText) { mutableStateOf(customGoggleDslText) }
    var testUrlInput by remember {
        mutableStateOf(
            lastSanitizedUrlReport?.originalUrl
                ?: "https://www.google.com/amp/s/en.wikipedia.org/wiki/Access_control?utm_source=tracker&fbclid=IwAR99281&gclid=Cj0KCQ&amp=1"
        )
    }

    // Adblock-Rust interactive state
    var adblockRulesText by remember {
        mutableStateOf(BraveAndFirefoxCoreEcosystemEngine.DEFAULT_ADBLOCK_RUST_RULES.joinToString("\n"))
    }
    var adblockTestUrl by remember {
        mutableStateOf("https://metrics.doubleclick.net/pagead/track.js")
    }
    var adblockFirstParty by remember {
        mutableStateOf("en.wikipedia.org")
    }
    val adblockEvaluation = remember(adblockTestUrl, adblockFirstParty, adblockRulesText) {
        BraveAndFirefoxCoreEcosystemEngine.evaluateAdblockRustRequest(
            requestUrl = adblockTestUrl,
            firstPartyDomain = adblockFirstParty,
            customRulesText = adblockRulesText
        )
    }

    // Offline Reverse Geocoder state (brave/country-reverse-geocoding)
    var latInput by remember { mutableStateOf("27.7172") }
    var lonInput by remember { mutableStateOf("85.3240") }
    val geocodeResult = remember(latInput, lonInput) {
        val lat = latInput.toDoubleOrNull() ?: 37.7749
        val lon = lonInput.toDoubleOrNull() ?: -122.4194
        BraveAndFirefoxCoreEcosystemEngine.reverseGeocodeOffline(lat, lon)
    }

    // Brave Search CLI & n8n workflow state
    var cliFormat by remember { mutableStateOf("json") }
    val cliCommandString = remember(currentSearchResponse?.query, activeGogglePreset, geocodeResult.isoCountryCode, cliFormat) {
        val q = currentSearchResponse?.query ?: "what is access"
        "brave-search \"$q\" --goggles=${activeGogglePreset.shortBadge.lowercase()} --country=${geocodeResult.isoCountryCode} --format=$cliFormat"
    }
    val cliOutput = remember(cliCommandString, currentSearchResponse, activeGogglePreset, geocodeResult.isoCountryCode) {
        BraveAndFirefoxCoreEcosystemEngine.executeBraveSearchCliCommand(
            rawCommand = cliCommandString,
            currentResponse = currentSearchResponse,
            activeGoggle = activeGogglePreset,
            isoCountry = geocodeResult.isoCountryCode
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

    // PageGraph, WDP & Vault state
    var pageGraphTargetUrl by remember {
        mutableStateOf(
            currentSearchResponse?.websites?.firstOrNull()?.url
                ?: "https://en.wikipedia.org/wiki/Access_control"
        )
    }
    val pageGraphReport = remember(pageGraphTargetUrl) {
        BraveFirefoxGoogleExtendedReposEngine.inspectPageGraphAndTrackingProtection(pageGraphTargetUrl)
    }
    val wdpAndVaultStatus = remember(currentSearchResponse?.query) {
        BraveFirefoxGoogleExtendedReposEngine.evaluateWdpQuorumAndVault(
            query = currentSearchResponse?.query ?: "what is access",
            pinnedVaultCount = 12
        )
    }

    // PDF.js & Google Search Samples JSON-LD state
    val topWebsite = currentSearchResponse?.websites?.firstOrNull()
    val pdfJsModel = remember(topWebsite?.title, topWebsite?.url, topWebsite?.snippet) {
        BraveFirefoxGoogleExtendedReposEngine.parsePdfJsDocumentStructure(
            title = topWebsite?.title ?: "Access Control & Distributed Cryptographic Reference",
            url = topWebsite?.url ?: "https://en.wikipedia.org/wiki/Access_control",
            rawParagraphs = listOfNotNull(topWebsite?.snippet)
        )
    }
    val googleSchemaValidation = remember(topWebsite?.title, topWebsite?.url, topWebsite?.domain) {
        BraveFirefoxGoogleExtendedReposEngine.validateGoogleSearchStructuredData(
            title = topWebsite?.title ?: "Access Control & Distributed Cryptographic Reference",
            url = topWebsite?.url ?: "https://en.wikipedia.org/wiki/Access_control",
            snippet = topWebsite?.snippet ?: "Comprehensive encyclopedic reference on access control systems.",
            domain = topWebsite?.domain ?: "en.wikipedia.org",
            trustPercent = topWebsite?.score?.trustScorePercent ?: 98
        )
    }

    // Coding-with-Chrome Live Sandbox state
    var selectedCodeTemplate by remember {
        mutableStateOf(BraveFirefoxGoogleExtendedReposEngine.CodingWithChromeTemplate.BM25_RANKER)
    }
    var sandboxCodeText by remember(selectedCodeTemplate) {
        mutableStateOf(selectedCodeTemplate.defaultCode)
    }
    val sandboxExecution = remember(sandboxCodeText, currentSearchResponse?.query) {
        BraveFirefoxGoogleExtendedReposEngine.executeCodingWithChromeSnippet(
            codeText = sandboxCodeText,
            queryContext = currentSearchResponse?.query ?: "what is access"
        )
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
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    RoundedCornerShape(24.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                                text = "Piva Search Lenses & Browser Core Studio",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Ranking Lenses • Tracker Filter • PageGraph • Vault • Structured Schema • Developer Tools",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Studio")
                    }
                }

                // 6 Comprehensive Tabs covering Piva's core search & privacy architecture
                val tabLabels = listOf(
                    "Search Lenses & Evals",
                    "Adblock & De-AMP",
                    "PageGraph & Vault",
                    "Engine & Perf Suite",
                    "PDF & Schema Parser",
                    "Developer Sandbox & CLI"
                )
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent
                ) {
                    tabLabels.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        // TAB 0: Goggles DSL & Search Quality Evals (brave-search-skills + brave-search-evals)
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "1. BRAVE GOGGLES RE-RANKING LENSES",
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
                                                    imageVector = if (selected) Icons.Default.CheckCircle else PivaIcons.PivaAi,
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

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Code,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "2. GOGGLES DSL COMPILER (${parsedRules.size} ACTIVE RULES)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold
                                    )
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
                                    minLines = 3,
                                    maxLines = 6,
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
                                        text = "Compiled: ${parsedRules.joinToString(" • ") { it.rawRule }.take(64)}",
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

                        // brave/brave-search-evals benchmark card
                        currentSearchResponse?.let { resp ->
                            val evalMetrics = remember(resp) {
                                BraveAndFirefoxCoreEcosystemEngine.evaluateSearchQualityMetrics(resp)
                            }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "3. BRAVE-SEARCH-EVALS BENCHMARK (${evalMetrics.gradeBadge})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "NDCG@10: ${evalMetrics.ndcgAt10} • MRR: ${evalMetrics.mrrScore} • Precision@5: ${evalMetrics.precisionAt5}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Independent Index Ratio: ${evalMetrics.independentIndexRatioPercent}% • Distinct Authority Domains in Top 10: ${evalMetrics.authorityDiversityCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        // TAB 1: brave/adblock-rust + brave/cookiecrumbler + brave/https-everywhere-lib-cpp + De-AMP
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
                                        text = "1. ADBLOCK-RUST ENGINE & CNAME UNCLOAKER",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = adblockTestUrl,
                                    onValueChange = { adblockTestUrl = it },
                                    label = { Text("Test Network Request URL (adblock-rust matcher)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "DoubleClick Ad" to "https://metrics.doubleclick.net/pagead/track.js",
                                        "Cloaked CNAME" to "https://smetrics.example.org/b/ss/tracker",
                                        "Wikipedia Allow" to "https://en.wikipedia.org/wiki/Access_control",
                                        "TikTok Pixel" to "https://analytics.tiktok.com/i18n/pixel/events.js"
                                    ).forEach { (label, sampleUrl) ->
                                        AssistChip(
                                            onClick = { adblockTestUrl = sampleUrl },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = if (adblockEvaluation.isBlocked) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (adblockEvaluation.isBlocked) {
                                                "BLOCKED BY ADBLOCK-RUST (${adblockEvaluation.evaluationMicroseconds} µs)"
                                            } else {
                                                "ALLOWED BY ADBLOCK-RUST (${adblockEvaluation.evaluationMicroseconds} µs)"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (adblockEvaluation.isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Matched Filter: ${adblockEvaluation.matchedRule ?: "None"} • Category: ${adblockEvaluation.ruleCategory}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        if (adblockEvaluation.cnameUncloakedHost != null) {
                                            Text(
                                                text = "CNAME Uncloaked Target: ${adblockEvaluation.cnameUncloakedHost}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // URL Tracking Stripper & HTTPS-Everywhere C++
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "2. HTTPS-EVERYWHERE-LIB-CPP & 35-PARAM URL DE-AMP STRIPPER",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = testUrlInput,
                                    onValueChange = { testUrlInput = it },
                                    label = { Text("URL to Strip Trackers, De-AMP & Upgrade to HTTPS") },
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
                                        Text("Sanitize & De-AMP", style = MaterialTheme.typography.labelMedium)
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
                                        Text("Open in Speedreader", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                val report = lastSanitizedUrlReport
                                    ?: BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(testUrlInput)
                                val httpsReport = BraveAndFirefoxCoreEcosystemEngine.evaluateHttpsEverywhereUpgrade(report.sanitizedUrl)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Canonical Clean URL: ${report.sanitizedUrl}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Stripped (${report.strippedParams.size}): ${report.strippedParams.joinToString(", ").ifEmpty { "None" }} • Ruleset: ${httpsReport.matchedRulesetName} • Farbling: #${report.farblingFingerprintHash}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // CookieCrumbler CMP Rules
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "3. COOKIECRUMBLER CMP BANNER AUTO-REJECTOR RULES",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                BraveAndFirefoxCoreEcosystemEngine.COOKIE_CRUMBLER_RULES.forEach { cmp ->
                                    Text(
                                        text = "• ${cmp.cmpName} (${cmp.vendorDomainPattern}) → Auto-Rejects: ${cmp.blockedConsentCookies.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        // TAB 2: brave/pagegraph-crawl + web-discovery-project + tracking-protection + site-hacks-extension + vault + brave-ad-service
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "1. BRAVE/PAGEGRAPH-CRAWL & TRACKING-PROTECTION GRAPH",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = pageGraphTargetUrl,
                                    onValueChange = { pageGraphTargetUrl = it },
                                    label = { Text("Target Page URL for PageGraph Provenance Crawl") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Ephemeral Partition: ${pageGraphReport.ephemeralStorageKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Shields Farbling Seed: ${pageGraphReport.fingerprintNoiseSeed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                pageGraphReport.nodes.forEach { node ->
                                    Text(
                                        text = "• [${node.id}] ${node.nodeType}: ${node.label} → ${node.securityAction}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (node.nodeType == "BLOCKED_TRACKER") {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Applied Site-Hacks WebCompat Rules (brave/site-hacks-extension):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                pageGraphReport.appliedSiteHacks.forEach { hack ->
                                    Text(
                                        text = "✓ [${hack.id}] ${hack.actionType}: ${hack.description}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "2. WEB-DISCOVERY-PROJECT (WDP), BRAVE/VAULT & BRAVE-AD-SERVICE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "• WDP STAR Quorum: k=${wdpAndVaultStatus.currentQuorumCount} (Threshold k>=${wdpAndVaultStatus.starAnonymityThresholdK}) • Status: ${if (wdpAndVaultStatus.quorumReached) "ANONYMOUSLY INDEXED" else "WAITING FOR QUORUM"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "• Transport: ${wdpAndVaultStatus.ohttpRelayHop}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "• Brave Vault Cipher: ${wdpAndVaultStatus.vaultEnvelopeCipher} (${wdpAndVaultStatus.vaultKeyDerivation})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "• Vault Envelope Digest: ${wdpAndVaultStatus.vaultDigestHex}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "• Local Ad-Service Match: ${wdpAndVaultStatus.localAdServiceCategory} — ${wdpAndVaultStatus.localAdServicePrivacyGuarantee}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    3 -> {
                        // TAB 3: Mozilla Firefox CRB, DevTools & 9 Twig/Train Engineering Branches
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "MOZILLA FIREFOX CRB, DEVTOOLS & 11 TWIG/TRAIN REPOSITORIES",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Live status across firefox-crb, firefox-dev, cedar, cypress, elm, holly, larch, maple, oak, pine & infra-testing:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                BraveFirefoxGoogleExtendedReposEngine.FIREFOX_TWIG_AND_TRAIN_REPOS.forEach { branch ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                RoundedCornerShape(10.dp)
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = branch.repoName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = branch.subsystemFocus,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = branch.benchmarkMetric,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = branch.statusBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    4 -> {
                        // TAB 4: brave/pdf.js Native Document Inspector + google/search-samples JSON-LD Validator
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "1. BRAVE/PDF.JS NATIVE IN-APP DOCUMENT & PAPER STREAM",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${pdfJsModel.documentTitle} • ${pdfJsModel.pdfStandardVersion} • DOI: ${pdfJsModel.doiOrIdentifier}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                pdfJsModel.pages.forEach { page ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "Page ${page.pageNumber}/${pdfJsModel.totalPages} — ${page.heading}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = page.bodyExtract,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            page.formulaOrCodeBlock?.let { formula ->
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = formula,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "2. GOOGLE/SEARCH-SAMPLES JSON-LD RICH RESULT VALIDATOR",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = googleSchemaValidation.richSnippetPreviewBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.background,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = googleSchemaValidation.jsonLdPayload,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                googleSchemaValidation.validatedProperties.forEach { prop ->
                                    Text(
                                        text = "✓ $prop",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    5 -> {
                        // TAB 5: google/coding-with-chrome Live Sandbox + brave-search-cli + n8n + country-reverse-geocoding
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
                                        imageVector = Icons.Default.Code,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "1. GOOGLE/CODING-WITH-CHROME LIVE SANDBOX IDE",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BraveFirefoxGoogleExtendedReposEngine.CodingWithChromeTemplate.entries.forEach { tpl ->
                                        FilterChip(
                                            selected = selectedCodeTemplate == tpl,
                                            onClick = {
                                                selectedCodeTemplate = tpl
                                                sandboxCodeText = tpl.defaultCode
                                            },
                                            label = { Text(tpl.title, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = sandboxCodeText,
                                    onValueChange = { sandboxCodeText = it },
                                    label = { Text("Live Code Editor (${selectedCodeTemplate.language})") },
                                    minLines = 4,
                                    maxLines = 8,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.background,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Console Output (${sandboxExecution.status} • ${sandboxExecution.executionTimeMs} ms):",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        sandboxExecution.stdoutLines.forEach { outLine ->
                                            Text(
                                                text = "> $outLine",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // BRAVE-SEARCH-CLI & N8N-NODES-BRAVE-SEARCH RUNNER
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
                                        imageVector = Icons.Default.Terminal,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "2. BRAVE-SEARCH-CLI, N8N-NODES & OFFLINE GEOCODER (${geocodeResult.isoCountryCode})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("json" to "JSON Output", "markdown" to "Markdown Report", "table" to "CLI Table").forEach { (fmt, label) ->
                                        FilterChip(
                                            selected = cliFormat == fmt,
                                            onClick = { cliFormat = fmt },
                                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        Triple("Kathmandu, NP", "27.7172", "85.3240"),
                                        Triple("San Francisco, US", "37.7749", "-122.4194"),
                                        Triple("Zurich, CH", "47.3769", "8.5417"),
                                        Triple("London, GB", "51.5074", "-0.1278"),
                                        Triple("Tokyo, JP", "35.6762", "139.6503")
                                    ).forEach { (city, lat, lon) ->
                                        AssistChip(
                                            onClick = {
                                                latInput = lat
                                                lonInput = lon
                                            },
                                            label = { Text(city, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.background,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "$ ${cliOutput.commandLine}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = cliOutput.formattedOutput,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurface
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
