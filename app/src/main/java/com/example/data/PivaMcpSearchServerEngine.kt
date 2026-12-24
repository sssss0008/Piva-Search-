package com.example.data

import com.example.data.remote.CrawledWebDocument
import com.example.data.remote.PivaBotPoliteCrawlerPipeline
import com.example.data.remote.PivaHybridLinkRanker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

// ==================== 1. PIVA MCP SEARCH SERVER (JSON-RPC 2.0) ====================

data class McpToolSchema(
    val name: String,
    val title: String,
    val description: String,
    val requiredParams: List<String>,
    val exampleQuery: String
)

data class McpRpcExecutionResult(
    val method: String,
    val toolName: String?,
    val isSuccess: Boolean,
    val headline: String,
    val humanSummary: String,
    val rawJsonRpcRequest: String,
    val rawJsonRpcResponse: String,
    val latencyMs: Long
)

/**
 * Piva MCP (Model Context Protocol) Search Server — JSON-RPC 2.0 implementation.
 *
 * Exposes Piva's hybrid search ranker, local places lookup, news filter, live page
 * security/performance auditor, and prompt-injection-firewalled summarizer as standardized
 * MCP tools (`initialize`, `tools/list`, `tools/call`) so AI agents and local clients can
 * invoke structured, privacy-preserving search without vendor lock-in or paid API keys.
 */
object PivaMcpSearchServerEngine {

    const val PROTOCOL_VERSION = "2025-03-26"
    const val SERVER_NAME = "Piva MCP Search Server"
    const val SERVER_VERSION = "1.0.0"

    val registeredTools: List<McpToolSchema> = listOf(
        McpToolSchema(
            name = "piva_web_search",
            title = "Piva Hybrid Web Search",
            description = "Runs Piva Ranking v4 (Field BM25 + Synonym Expansion + PageRank + Semantic RRF + Phrase Proximity + Anti-Spam) over indexed documents.",
            requiredParams = listOf("query"),
            exampleQuery = "privacy search engine"
        ),
        McpToolSchema(
            name = "piva_local_places_search",
            title = "Piva Local Places Search",
            description = "Queries open geocoding (OpenStreetMap Nominatim) with zero tracking headers for addresses, coordinates, and places.",
            requiredParams = listOf("query"),
            exampleQuery = "public library"
        ),
        McpToolSchema(
            name = "piva_news_search",
            title = "Piva Fresh News Search",
            description = "Runs freshness-weighted news search prioritizing recent timestamps and filtering clickbait domains.",
            requiredParams = listOf("query"),
            exampleQuery = "latest cybersecurity update"
        ),
        McpToolSchema(
            name = "piva_page_audit",
            title = "Piva Live Page Security & Privacy Audit",
            description = "Inspects a URL for HTTPS, security headers (CSP/HSTS/XFO), tracker domains, latency, and hidden prompt injections.",
            requiredParams = listOf("url"),
            exampleQuery = "https://en.wikipedia.org"
        ),
        McpToolSchema(
            name = "piva_safe_summarizer",
            title = "Piva Injection-Firewalled Summarizer",
            description = "Produces a strictly grounded, spotlighted summary with inline [1] citations after stripping indirect prompt injections.",
            requiredParams = listOf("query"),
            exampleQuery = "zero knowledge encryption"
        )
    )

    private fun esc(raw: String): String = buildString(raw.length + 12) {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    suspend fun handleJsonRpcRequest(
        method: String,
        params: Map<String, String> = emptyMap(),
        localDocuments: List<CrawledWebDocument> = PivaBotPoliteCrawlerPipeline.crawledDocs.value,
        requestId: Int = 1
    ): McpRpcExecutionResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val paramsJson = params.entries.joinToString(", ") { (k, v) -> "\"${esc(k)}\":\"${esc(v)}\"" }
        val reqJson = """{"jsonrpc":"2.0","id":$requestId,"method":"${esc(method)}","params":{$paramsJson}}"""

        when (method) {
            "initialize" -> {
                val resJson = """{
  "jsonrpc": "2.0",
  "id": $requestId,
  "result": {
    "protocolVersion": "$PROTOCOL_VERSION",
    "capabilities": {
      "tools": { "listChanged": false },
      "privacy": { "zeroLog": true, "promptInjectionFirewall": true }
    },
    "serverInfo": {
      "name": "$SERVER_NAME",
      "version": "$SERVER_VERSION"
    }
  }
}"""
                McpRpcExecutionResult(
                    method = method,
                    toolName = null,
                    isSuccess = true,
                    headline = "MCP Handshake Complete ($PROTOCOL_VERSION)",
                    humanSummary = "$SERVER_NAME v$SERVER_VERSION initialized with ${registeredTools.size} privacy-hardened search tools and zero-log transport.",
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = resJson,
                    latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                )
            }

            "tools/list" -> {
                val toolsArray = registeredTools.joinToString(",\n") { tool ->
                    val reqList = tool.requiredParams.joinToString(",") { "\"$it\"" }
                    val props = tool.requiredParams.joinToString(",") { p ->
                        "\"$p\":{\"type\":\"string\",\"description\":\"Input $p\"}"
                    }
                    """    {
      "name": "${esc(tool.name)}",
      "description": "${esc(tool.description)}",
      "inputSchema": {
        "type": "object",
        "properties": {$props},
        "required": [$reqList]
      }
    }"""
                }
                val resJson = """{
  "jsonrpc": "2.0",
  "id": $requestId,
  "result": {
    "tools": [
$toolsArray
    ]
  }
}"""
                McpRpcExecutionResult(
                    method = method,
                    toolName = null,
                    isSuccess = true,
                    headline = "Listed ${registeredTools.size} MCP Search Tools",
                    humanSummary = registeredTools.joinToString("\n") { "• ${it.name} — ${it.title}" },
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = resJson,
                    latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                )
            }

            "tools/call" -> {
                val toolName = params["name"]?.trim().orEmpty()
                val query = params["query"]?.trim().orEmpty()
                val url = params["url"]?.trim().orEmpty()
                executeToolCall(
                    toolName = toolName,
                    query = query,
                    url = url,
                    localDocuments = localDocuments,
                    reqJson = reqJson,
                    requestId = requestId,
                    startedAtMs = started
                )
            }

            else -> {
                val errJson = """{"jsonrpc":"2.0","id":$requestId,"error":{"code":-32601,"message":"Method not found: ${esc(method)}"}}"""
                McpRpcExecutionResult(
                    method = method,
                    toolName = null,
                    isSuccess = false,
                    headline = "Unsupported JSON-RPC Method",
                    humanSummary = "Supported MCP methods: initialize, tools/list, tools/call.",
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = errJson,
                    latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                )
            }
        }
    }

    private suspend fun executeToolCall(
        toolName: String,
        query: String,
        url: String,
        localDocuments: List<CrawledWebDocument>,
        reqJson: String,
        requestId: Int,
        startedAtMs: Long
    ): McpRpcExecutionResult {
        val edges = PivaBotPoliteCrawlerPipeline.linkGraphEdges.value
        return when (toolName) {
            "piva_web_search", "piva_news_search" -> {
                val effectiveQuery = if (toolName == "piva_news_search" && !query.lowercase(Locale.US).contains("news")) {
                    "$query latest news"
                } else {
                    query.ifBlank { "privacy search" }
                }
                val (ranked, iterations) = PivaHybridLinkRanker.rankHybrid(
                    query = effectiveQuery,
                    rawDocuments = localDocuments,
                    edges = edges
                )
                val top = ranked.take(5)
                val itemsJson = top.joinToString(",\n") { r ->
                    val safeSnippet = BraveBotInjectionFirewall
                        .scanUntrustedContent(r.groundedSnippet, sourceLabel = r.document.domain)
                        .sanitizedData
                    """      {
        "title": "${esc(r.document.title)}",
        "url": "${esc(r.document.canonicalUrl)}",
        "domain": "${esc(r.document.domain)}",
        "hybridScore": ${"%.3f".format(Locale.US, r.breakdown.finalHybridScore)},
        "snippet": "${esc(safeSnippet)}"
      }"""
                }
                val resJson = """{
  "jsonrpc": "2.0",
  "id": $requestId,
  "result": {
    "content": [
      {
        "type": "text",
        "text": "Ranked ${top.size} results using Piva Ranking v4 (PageRank converged in $iterations iterations)."
      }
    ],
    "structuredResults": [
$itemsJson
    ],
    "isError": false
  }
}"""
                val summary = if (top.isEmpty()) {
                    "No indexed documents matched \"$effectiveQuery\"."
                } else {
                    top.mapIndexed { idx, r ->
                        "${idx + 1}. ${r.document.title} (${r.document.domain}) — score ${"%.2f".format(Locale.US, r.breakdown.finalHybridScore)}"
                    }.joinToString("\n")
                }
                McpRpcExecutionResult(
                    method = "tools/call",
                    toolName = toolName,
                    isSuccess = true,
                    headline = "$toolName returned ${top.size} ranked results",
                    humanSummary = summary,
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = resJson,
                    latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                )
            }

            "piva_safe_summarizer" -> {
                val effectiveQuery = query.ifBlank { "privacy search" }
                val (ranked, _) = PivaHybridLinkRanker.rankHybrid(
                    query = effectiveQuery,
                    rawDocuments = localDocuments,
                    edges = edges
                )
                val grounded = PivaHybridLinkRanker.buildStrictGroundedSummary(effectiveQuery, ranked, topK = 4)
                val resJson = """{
  "jsonrpc": "2.0",
  "id": $requestId,
  "result": {
    "content": [
      {
        "type": "text",
        "text": "${esc(grounded.summaryMarkdown)}"
      }
    ],
    "citationCount": ${grounded.citations.size},
    "promptInjectionFirewallActive": true,
    "isError": false
  }
}"""
                McpRpcExecutionResult(
                    method = "tools/call",
                    toolName = toolName,
                    isSuccess = true,
                    headline = "Grounded Summary (${grounded.citations.size} verified citations)",
                    humanSummary = grounded.summaryMarkdown,
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = resJson,
                    latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                )
            }

            "piva_local_places_search" -> {
                val placeQuery = query.ifBlank { "public library" }
                val places = fetchNominatimPlaces(placeQuery)
                val itemsJson = places.joinToString(",\n") { p ->
                    """      {"name":"${esc(p.displayName)}","lat":"${esc(p.lat)}","lon":"${esc(p.lon)}","type":"${esc(p.type)}"}"""
                }
                val resJson = """{
  "jsonrpc": "2.0",
  "id": $requestId,
  "result": {
    "content": [
      {
        "type": "text",
        "text": "Found ${places.size} open-map places for '${esc(placeQuery)}'."
      }
    ],
    "places": [
$itemsJson
    ],
    "isError": false
  }
}"""
                val summary = if (places.isEmpty()) {
                    "No open-map places returned right now (offline or query too specific)."
                } else {
                    places.mapIndexed { idx, p -> "${idx + 1}. ${p.displayName} (${p.lat}, ${p.lon})" }.joinToString("\n")
                }
                McpRpcExecutionResult(
                    method = "tools/call",
                    toolName = toolName,
                    isSuccess = true,
                    headline = "OpenStreetMap Places (${places.size} found)",
                    humanSummary = summary,
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = resJson,
                    latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                )
            }

            "piva_page_audit" -> {
                val targetUrl = url.ifBlank { query }.ifBlank { "https://en.wikipedia.org" }
                val report = PivaPagePerformanceAndSecurityAuditor.auditUrl(targetUrl)
                val resJson = """{
  "jsonrpc": "2.0",
  "id": $requestId,
  "result": {
    "content": [
      {
        "type": "text",
        "text": "${esc(report.summary)}"
      }
    ],
    "audit": {
      "url": "${esc(report.normalizedUrl)}",
      "overallScore": ${report.overallScore},
      "https": ${report.isHttps},
      "httpStatus": ${report.httpStatusCode},
      "latencyMs": ${report.latencyMs},
      "securityHeadersPresent": ${report.securityHeadersPresent.size},
      "trackersDetected": ${report.detectedTrackers.size},
      "injectionThreats": ${report.promptInjectionMatches}
    },
    "isError": false
  }
}"""
                McpRpcExecutionResult(
                    method = "tools/call",
                    toolName = toolName,
                    isSuccess = true,
                    headline = "Site Audit Score: ${report.overallScore}/100 (${report.grade})",
                    humanSummary = report.summary,
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = resJson,
                    latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                )
            }

            else -> {
                val errJson = """{"jsonrpc":"2.0","id":$requestId,"error":{"code":-32602,"message":"Unknown MCP tool: ${esc(toolName)}"}}"""
                McpRpcExecutionResult(
                    method = "tools/call",
                    toolName = toolName,
                    isSuccess = false,
                    headline = "Unknown MCP Tool",
                    humanSummary = "Available tools: ${registeredTools.joinToString { it.name }}",
                    rawJsonRpcRequest = reqJson,
                    rawJsonRpcResponse = errJson,
                    latencyMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                )
            }
        }
    }

    private data class NominatimPlace(
        val displayName: String,
        val lat: String,
        val lon: String,
        val type: String
    )

    private fun fetchNominatimPlaces(query: String): List<NominatimPlace> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val endpoint = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=4")
            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 5_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PivaSearchApp/1.0 (Privacy Open-Map Client)")
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val blockRegex = Regex("\\{[^{}]*\\}")
                fun field(blk: String, key: String): String =
                    Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
                        .find(blk)?.groupValues?.get(1)?.replace("\\\"", "\"") ?: ""
                blockRegex.findAll(body).mapNotNull { m ->
                    val name = field(m.value, "display_name")
                    if (name.isBlank()) null else NominatimPlace(
                        displayName = name.take(140),
                        lat = field(m.value, "lat"),
                        lon = field(m.value, "lon"),
                        type = field(m.value, "type").ifBlank { "place" }
                    )
                }.take(4).toList()
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())
    }
}

// ==================== 2. PIVA PAGE PERFORMANCE, SECURITY & PRIVACY AUDITOR ====================

data class PivaSiteAuditReport(
    val normalizedUrl: String,
    val host: String,
    val isHttps: Boolean,
    val httpStatusCode: Int,
    val latencyMs: Long,
    val pageBytesSampled: Int,
    val securityHeadersPresent: List<String>,
    val securityHeadersMissing: List<String>,
    val detectedTrackers: List<String>,
    val promptInjectionMatches: Int,
    val overallScore: Int,
    val grade: String,
    val summary: String
)

object PivaPagePerformanceAndSecurityAuditor {

    private val expectedHeaders = listOf(
        "Content-Security-Policy",
        "Strict-Transport-Security",
        "X-Frame-Options",
        "X-Content-Type-Options",
        "Referrer-Policy"
    )

    suspend fun auditUrl(rawUrl: String): PivaSiteAuditReport = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val normalized = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
        val host = runCatching { URI(normalized).host?.lowercase(Locale.US) ?: normalized }.getOrDefault(normalized)
        val isHttps = normalized.startsWith("https://", ignoreCase = true)

        // Check URL firewall first so we never connect to SSRF / private IP / blocked malware URLs
        val urlAssessment = PivaDeviceCyberShieldEngine.inspectUrlThreat(normalized)
        if (urlAssessment.isBlocked) {
            return@withContext PivaSiteAuditReport(
                normalizedUrl = normalized,
                host = host,
                isHttps = isHttps,
                httpStatusCode = 0,
                latencyMs = 0L,
                pageBytesSampled = 0,
                securityHeadersPresent = emptyList(),
                securityHeadersMissing = expectedHeaders,
                detectedTrackers = urlAssessment.reasons,
                promptInjectionMatches = 0,
                overallScore = 10,
                grade = "BLOCKED",
                summary = "Blocked before connecting by Piva Cyber Shield: ${urlAssessment.reasons.joinToString("; ")}"
            )
        }

        val started = System.currentTimeMillis()
        var statusCode = 0
        var sampledHtml = ""
        val presentHeaders = mutableListOf<String>()
        val missingHeaders = mutableListOf<String>()

        runCatching {
            val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PivaAuditor/1.0 (Privacy & Security Scanner)")
                setRequestProperty("Sec-GPC", "1")
                setRequestProperty("DNT", "1")
            }
            try {
                statusCode = conn.responseCode
                val headerKeysLower = conn.headerFields.keys.filterNotNull().map { it.lowercase(Locale.US) }.toSet()
                expectedHeaders.forEach { h ->
                    if (h.lowercase(Locale.US) in headerKeysLower) presentHeaders.add(h) else missingHeaders.add(h)
                }
                val stream = if (statusCode in 200..399) conn.inputStream else conn.errorStream
                if (stream != null) {
                    val buf = ByteArray(48 * 1024)
                    val read = stream.read(buf)
                    if (read > 0) sampledHtml = String(buf, 0, read, Charsets.UTF_8)
                }
            } finally {
                conn.disconnect()
            }
        }

        val latency = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        if (presentHeaders.isEmpty() && missingHeaders.isEmpty()) {
            missingHeaders.addAll(expectedHeaders)
        }

        // Scan external script/iframe/img hosts in sampled HTML against EasyList binary trie
        val hostRegex = Regex("https?://([a-zA-Z0-9.-]+)", RegexOption.IGNORE_CASE)
        val detectedTrackers = hostRegex.findAll(sampledHtml)
            .map { it.groupValues[1].lowercase(Locale.US) }
            .distinct()
            .filter { foundHost ->
                foundHost != host && CompiledBinaryDomainTrie.defaultEasyListTrie.matchHost(foundHost).blocked
            }
            .take(12)
            .toList()

        val injectionScan = BraveBotInjectionFirewall.scanUntrustedContent(sampledHtml.take(8000), sourceLabel = host)
        val injectionCount = injectionScan.findings.size

        // Compute weighted 0..100 site audit score
        var score = 40
        if (isHttps) score += 20
        score += (presentHeaders.size * 7) // up to +35
        if (latency < 650) score += 5 else if (latency > 2500) score -= 8
        score -= (detectedTrackers.size * 6).coerceAtMost(24)
        score -= (injectionCount * 10).coerceAtMost(25)
        if (statusCode == 0) score = (score - 15).coerceAtLeast(25)
        val finalScore = score.coerceIn(0, 100)

        val grade = when {
            finalScore >= 85 -> "A"
            finalScore >= 70 -> "B"
            finalScore >= 55 -> "C"
            else -> "D"
        }

        val summary = buildString {
            append("$host scored $finalScore/100 (Grade $grade) • ")
            append(if (isHttps) "HTTPS OK" else "Unencrypted HTTP")
            if (statusCode > 0) append(" • HTTP $statusCode (${latency}ms)") else append(" • Offline/Unreachable probe")
            append(" • ${presentHeaders.size}/${expectedHeaders.size} security headers")
            append(" • ${detectedTrackers.size} tracker hosts")
            if (injectionCount > 0) append(" • $injectionCount prompt-injection patterns scrubbed")
        }

        PivaSiteAuditReport(
            normalizedUrl = normalized,
            host = host,
            isHttps = isHttps,
            httpStatusCode = statusCode,
            latencyMs = latency,
            pageBytesSampled = sampledHtml.toByteArray(Charsets.UTF_8).size,
            securityHeadersPresent = presentHeaders,
            securityHeadersMissing = missingHeaders,
            detectedTrackers = detectedTrackers,
            promptInjectionMatches = injectionCount,
            overallScore = finalScore,
            grade = grade,
            summary = summary
        )
    }
}

// ==================== 3. PIVA BROWSER PRIVACY & MEMORY CONTROLS ====================

data class PivaBrowserControlsState(
    val fingerprintRandomizationEnabled: Boolean = true,
    val cookieConsentAutoBlockerEnabled: Boolean = true,
    val sleepingTabsEnabled: Boolean = true,
    val sleepingTabTimeoutMinutes: Int = 15,
    val globalPrivacyControlHeaderEnabled: Boolean = true,
    val estimatedRamSavedMb: Int = 64
)

object PivaBrowserPrivacyControlsStore {
    private val _state = MutableStateFlow(PivaBrowserControlsState())
    val state: StateFlow<PivaBrowserControlsState> = _state.asStateFlow()

    fun toggleFingerprintRandomization(enabled: Boolean) {
        _state.value = _state.value.copy(fingerprintRandomizationEnabled = enabled)
    }

    fun toggleCookieConsentAutoBlocker(enabled: Boolean) {
        _state.value = _state.value.copy(cookieConsentAutoBlockerEnabled = enabled)
    }

    fun toggleSleepingTabs(enabled: Boolean) {
        _state.value = _state.value.copy(
            sleepingTabsEnabled = enabled,
            estimatedRamSavedMb = if (enabled) maxOf(_state.value.estimatedRamSavedMb, 64) else 0
        )
    }

    fun toggleGlobalPrivacyControl(enabled: Boolean) {
        _state.value = _state.value.copy(globalPrivacyControlHeaderEnabled = enabled)
    }

    fun reclaimSleepingTabsNow(openTabCount: Int): Int {
        val reclaimed = (openTabCount.coerceAtLeast(1) * 28).coerceAtMost(420)
        _state.value = _state.value.copy(
            sleepingTabsEnabled = true,
            estimatedRamSavedMb = _state.value.estimatedRamSavedMb + reclaimed
        )
        return reclaimed
    }
}
