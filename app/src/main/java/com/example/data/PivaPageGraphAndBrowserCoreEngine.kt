package com.example.data

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Core browser privacy, anti-fingerprinting (farbling), bounce-tracker debouncing,
 * De-AMP rewriting, SugarCoat tracker scriptlet shimming, Global Privacy Control (GPC),
 * and directed PageGraph crawl attribution & GraphML export engine.
 *
 * Operates transparently inside Piva Search's embedded live browser and frontier crawler
 * without adding external UI branding or drawer clutter.
 */
object PivaPageGraphAndBrowserCoreEngine {

    private val sessionSalt: String = UUID.randomUUID().toString()

    // Bounded LRU-like storage of recent live & crawled PageGraph bundles (max 24 entries to keep RAM tiny)
    private const val MAX_STORED_GRAPHS = 24
    private val recentGraphs = ConcurrentHashMap<String, PageGraphCrawlBundle>()
    private val graphOrder = CopyOnWriteArrayList<String>()

    // Bounce-tracking redirect wrapper hosts & their destination query keys
    private val BOUNCE_REDIRECT_RULES: List<Pair<String, List<String>>> = listOf(
        "l.facebook.com" to listOf("u", "url"),
        "lm.facebook.com" to listOf("u", "url"),
        "m.facebook.com" to listOf("u", "url"),
        "l.instagram.com" to listOf("u"),
        "l.messenger.com" to listOf("u"),
        "www.google.com" to listOf("q", "url"),
        "google.com" to listOf("q", "url"),
        "out.reddit.com" to listOf("url"),
        "click.linksynergy.com" to listOf("murl", "RD_PARM1"),
        "safelinks.protection.outlook.com" to listOf("url"),
        "exit.sc" to listOf("url"),
        "gate.sc" to listOf("url"),
        "disq.us" to listOf("url"),
        "www.youtube.com" to listOf("q"),
        "youtube.com" to listOf("q"),
        "away.vk.com" to listOf("to"),
        "slack-redir.net" to listOf("url"),
        "t.umblr.com" to listOf("z")
    )

    // Path markers where google/youtube redirect wrappers actually live
    private val PATH_RESTRICTED_REDIRECTORS: Map<String, String> = mapOf(
        "google.com" to "/url",
        "www.google.com" to "/url",
        "youtube.com" to "/redirect",
        "www.youtube.com" to "/redirect",
        "m.facebook.com" to "/l.php"
    )

    // Cross-site tracking query parameters stripped globally during navigation & crawling
    private val TRACKING_QUERY_PARAMS: Set<String> = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "yclid", "msclkid", "twclid",
        "mc_cid", "mc_eid", "_hsenc", "_hsmi", "hsctatracking", "mkt_tok", "igshid",
        "igsh", "si", "s_cid", "oly_enc_id", "oly_anon_id", "vero_id", "wickedid",
        "rb_clickid", "spm", "ref_src", "ref_url", "tt_medium", "tt_content",
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "utm_id", "utm_reader", "utm_name", "utm_social", "utm_social-type",
        "__twitter_impression", "_openstat", "yclid", "zanpid", "irclickid",
        "sc_channel", "sc_campaign", "sc_geo", "sc_publisher", "sc_content",
        "hmb_campaign", "hmb_medium", "hmb_source", "mtm_source", "mtm_medium",
        "mtm_campaign", "mtm_keyword", "mtm_content", "pk_campaign", "pk_kwd",
        "pk_source", "pk_medium", "pk_content", "icid", "ncid", "sr_share"
    )

    // Known third-party tracker script hosts for PageGraph attribution & SugarCoat shims
    private val TRACKER_SCRIPT_HOSTS: List<String> = listOf(
        "google-analytics.com",
        "googletagmanager.com",
        "googlesyndication.com",
        "doubleclick.net",
        "connect.facebook.net",
        "analytics.tiktok.com",
        "bat.bing.com",
        "clarity.ms",
        "static.hotjar.com",
        "script.hotjar.com",
        "cdn.segment.com",
        "cdn.mxpnl.com",
        "scorecardresearch.com",
        "cdn.taboola.com",
        "widgets.outbrain.com",
        "static.criteo.net",
        "snap.licdn.com",
        "static.ads-twitter.com",
        "analytics.twitter.com",
        "px.ads.linkedin.com",
        "js-agent.newrelic.com"
    )

    data class SanitizedNavigationResult(
        val originalUrl: String,
        val cleanUrl: String,
        val debouncedHops: Int,
        val deAmped: Boolean,
        val strippedParams: List<String>
    )

    enum class PageGraphNodeType {
        DOCUMENT,
        FRAME,
        SCRIPT,
        SUBRESOURCE,
        TRACKER_BLOCKED,
        OUTBOUND_LINK,
        PRIVACY_SHIELD
    }

    enum class PageGraphEdgeType {
        LOADS_SCRIPT,
        LOADS_SUBRESOURCE,
        EMBEDS_FRAME,
        LINKS_TO,
        BLOCKED_BY_SHIELD,
        DEBOUNCED_REDIRECT,
        FARBLING_PROTECTED,
        GPC_SIGNALED
    }

    data class PageGraphNode(
        val id: String,
        val type: PageGraphNodeType,
        val label: String,
        val host: String,
        val thirdParty: Boolean = false
    )

    data class PageGraphEdge(
        val id: String,
        val sourceId: String,
        val targetId: String,
        val type: PageGraphEdgeType,
        val detail: String = ""
    )

    data class PageGraphCrawlBundle(
        val pageUrl: String,
        val pageHost: String,
        val capturedAtMs: Long,
        val nodes: List<PageGraphNode>,
        val edges: List<PageGraphEdge>,
        val thirdPartyScriptCount: Int,
        val blockedTrackerCount: Int,
        val iframeCount: Int,
        val outboundLinkCount: Int,
        val debouncedHops: Int,
        val cleanlinessScore: Double,
        val trackerDensityPenalty: Int
    )

    /**
     * Global Privacy Control (GPC) & Do-Not-Track HTTP headers transmitted on
     * live in-app navigations and crawler requests.
     */
    fun buildPrivacyHeaders(): Map<String, String> = mapOf(
        "Sec-GPC" to "1",
        "DNT" to "1"
    )

    /**
     * Applies Debounce (bounce-tracker redirect bypass), De-AMP (canonical publisher URL rewrite),
     * and query-parameter tracker stripping in a single deterministic pass.
     */
    fun sanitizeNavigationUrl(rawUrl: String): SanitizedNavigationResult {
        val original = rawUrl.trim()
        if (original.isBlank()) {
            return SanitizedNavigationResult(original, original, 0, false, emptyList())
        }
        var current = original
        var debouncedHops = 0
        var deAmped = false
        val stripped = mutableListOf<String>()

        // 1. Debounce: unwrap up to 3 bounce-tracker redirect layers
        repeat(3) {
            val unwrapped = unwrapBounceRedirectOnce(current)
            if (unwrapped != null && unwrapped != current) {
                current = unwrapped
                debouncedHops += 1
            } else {
                return@repeat
            }
        }

        // 2. De-AMP: convert Google AMP / ampproject cache links back to canonical HTTPS URLs
        val canonicalFromAmp = rewriteAmpUrlToCanonical(current)
        if (canonicalFromAmp != null && canonicalFromAmp != current) {
            current = canonicalFromAmp
            deAmped = true
        }

        // 3. Query-Parameter Filter: strip cross-site tracking parameters while preserving search/app params
        val (cleanedUrl, removedParams) = stripTrackingQueryParameters(current)
        if (removedParams.isNotEmpty()) {
            stripped.addAll(removedParams)
            current = cleanedUrl
        }

        return SanitizedNavigationResult(
            originalUrl = original,
            cleanUrl = current,
            debouncedHops = debouncedHops,
            deAmped = deAmped,
            strippedParams = stripped
        )
    }

    private fun unwrapBounceRedirectOnce(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.trim() ?: return null
        val path = uri.rawPath?.lowercase().orEmpty()
        val requiredPath = PATH_RESTRICTED_REDIRECTORS[host]
        if (requiredPath != null && !path.startsWith(requiredPath)) {
            return null
        }
        val paramKeys = BOUNCE_REDIRECT_RULES.firstOrNull { (ruleHost, _) ->
            host == ruleHost || host.endsWith(".$ruleHost")
        }?.second ?: return null

        val rawQuery = uri.rawQuery ?: return null
        val pairs = rawQuery.split("&")
        for (pair in pairs) {
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val key = pair.substring(0, eqIdx).lowercase()
            if (key in paramKeys) {
                val rawVal = pair.substring(eqIdx + 1)
                val decoded = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal).trim()
                if (decoded.startsWith("https://", ignoreCase = true) ||
                    decoded.startsWith("http://", ignoreCase = true)
                ) {
                    return decoded
                }
            }
        }
        return null
    }

    private fun rewriteAmpUrlToCanonical(url: String): String? {
        val lower = url.lowercase()
        // Case A: https://www.google.com/amp/s/example.com/article -> https://example.com/article
        val googleAmpIdx = lower.indexOf("google.com/amp/s/")
        if (googleAmpIdx >= 0) {
            val remainder = url.substring(googleAmpIdx + "google.com/amp/s/".length).trimStart('/')
            if (remainder.contains('.')) return "https://$remainder"
        }
        val googleAmpHttpIdx = lower.indexOf("google.com/amp/")
        if (googleAmpHttpIdx >= 0) {
            val remainder = url.substring(googleAmpHttpIdx + "google.com/amp/".length)
                .removePrefix("s/")
                .trimStart('/')
            if (remainder.contains('.')) return "https://$remainder"
        }
        // Case B: https://example-com.cdn.ampproject.org/c/s/example.com/article -> https://example.com/article
        val ampProjIdx = lower.indexOf(".cdn.ampproject.org/c/s/")
        if (ampProjIdx >= 0) {
            val remainder = url.substring(ampProjIdx + ".cdn.ampproject.org/c/s/".length).trimStart('/')
            if (remainder.contains('.')) return "https://$remainder"
        }
        val ampProjHttpIdx = lower.indexOf(".cdn.ampproject.org/c/")
        if (ampProjHttpIdx >= 0) {
            val remainder = url.substring(ampProjHttpIdx + ".cdn.ampproject.org/c/".length).trimStart('/')
            if (remainder.contains('.')) return "https://$remainder"
        }
        return null
    }

    private fun stripTrackingQueryParameters(url: String): Pair<String, List<String>> {
        val qIdx = url.indexOf('?')
        if (qIdx < 0) return url to emptyList()
        val hashIdx = url.indexOf('#', startIndex = qIdx)
        val base = url.substring(0, qIdx)
        val query = if (hashIdx >= 0) url.substring(qIdx + 1, hashIdx) else url.substring(qIdx + 1)
        val fragment = if (hashIdx >= 0) url.substring(hashIdx) else ""
        if (query.isBlank()) return url to emptyList()

        val kept = mutableListOf<String>()
        val removed = mutableListOf<String>()
        for (part in query.split("&")) {
            if (part.isBlank()) continue
            val key = part.substringBefore('=').lowercase()
            if (key in TRACKING_QUERY_PARAMS || key.startsWith("utm_") || key.startsWith("mtm_")) {
                removed.add(key)
            } else {
                kept.add(part)
            }
        }
        if (removed.isEmpty()) return url to emptyList()
        val rebuilt = buildString {
            append(base)
            if (kept.isNotEmpty()) {
                append('?')
                append(kept.joinToString("&"))
            }
            append(fragment)
        }
        return rebuilt to removed
    }

    /**
     * Computes a deterministic per-site (eTLD+1) + per-session farbling seed.
     * Consistent within one website during the session (so sites render identically),
     * yet completely uncorrelated across different sites or sessions.
     */
    fun computeSiteFarblingSeed(hostOrUrl: String, overrideSalt: String = sessionSalt): Long {
        val etldPlusOne = extractRegistrableDomain(hostOrUrl)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$overrideSalt|$etldPlusOne".toByteArray(Charsets.UTF_8))
        var seed = 0L
        for (i in 0 until 8) {
            seed = (seed shl 8) or (digest[i].toLong() and 0xFFL)
        }
        return seed
    }

    /**
     * Builds the runtime anti-fingerprinting (Farbling) + Global Privacy Control (GPC) script
     * injected transparently into live in-app WebView pages.
     */
    fun buildFarblingAndGpcScript(hostOrUrl: String): String {
        val seed = computeSiteFarblingSeed(hostOrUrl)
        val noiseInt = ((seed and 0x7FFFFFFFL) % 97L).toInt() + 1
        val hwCores = if ((seed and 1L) == 0L) 4 else 8
        val memGb = if (((seed shr 1) and 1L) == 0L) 4 else 8
        val audioDelta = (noiseInt % 7 + 1) * 0.0000001

        return """
            (function() {
                try {
                    if (window.__pivaShieldRuntimeInstalled) return;
                    window.__pivaShieldRuntimeInstalled = true;

                    // 1. Global Privacy Control (GPC) & Do-Not-Track signals
                    try {
                        Object.defineProperty(Navigator.prototype, 'globalPrivacyControl', {
                            get: function() { return true; },
                            configurable: true
                        });
                    } catch (e) {}
                    try {
                        Object.defineProperty(Navigator.prototype, 'doNotTrack', {
                            get: function() { return '1'; },
                            configurable: true
                        });
                    } catch (e) {}

                    // 2. Hardware entropy quantization (per-site seeded bucket)
                    try {
                        Object.defineProperty(Navigator.prototype, 'hardwareConcurrency', {
                            get: function() { return $hwCores; },
                            configurable: true
                        });
                        Object.defineProperty(Navigator.prototype, 'deviceMemory', {
                            get: function() { return $memGb; },
                            configurable: true
                        });
                    } catch (e) {}

                    // 3. Deterministic per-site Canvas Farbling (imperceptible 1-bit pixel perturbation)
                    var seedVal = $noiseInt;
                    if (window.CanvasRenderingContext2D && CanvasRenderingContext2D.prototype.getImageData) {
                        var origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
                        CanvasRenderingContext2D.prototype.getImageData = function(x, y, w, h) {
                            var img = origGetImageData.apply(this, arguments);
                            try {
                                if (img && img.data && img.data.length >= 16) {
                                    var stride = Math.max(4, Math.floor(img.data.length / 16) * 4);
                                    for (var i = 0; i < img.data.length; i += stride) {
                                        img.data[i] = img.data[i] ^ (seedVal & 1);
                                    }
                                }
                            } catch (e) {}
                            return img;
                        };
                    }

                    // 4. Deterministic per-site AudioBuffer Farbling
                    if (window.AudioBuffer && AudioBuffer.prototype.getChannelData) {
                        var origGetChannelData = AudioBuffer.prototype.getChannelData;
                        AudioBuffer.prototype.getChannelData = function() {
                            var data = origGetChannelData.apply(this, arguments);
                            try {
                                if (data && data.length > 0 && !data.__pivaFarbled) {
                                    data[0] = data[0] + $audioDelta;
                                    data.__pivaFarbled = true;
                                }
                            } catch (e) {}
                            return data;
                        };
                    }

                    // 5. WebGL renderer/vendor entropy normalization
                    if (window.WebGLRenderingContext && WebGLRenderingContext.prototype.getParameter) {
                        var origGetParam = WebGLRenderingContext.prototype.getParameter;
                        WebGLRenderingContext.prototype.getParameter = function(param) {
                            if (param === 37445) return 'Generic Mobile GPU Vendor';
                            if (param === 37446) return 'Standard OpenGL ES Renderer';
                            return origGetParam.apply(this, arguments);
                        };
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * SugarCoat-style inert JavaScript privacy shims for blocked tracker scripts.
     * Prevents broken page interactivity (`ReferenceError: gtag/ga/fbq is not defined`)
     * while blocking 100% of third-party tracker network exfiltration.
     */
    fun buildTrackerShimJs(requestUrl: String): String? {
        val lower = requestUrl.lowercase()
        val looksLikeScript = lower.contains(".js") ||
            lower.contains("gtag") ||
            lower.contains("gtm.js") ||
            lower.contains("analytics") ||
            lower.contains("fbevents") ||
            lower.contains("pixel") ||
            lower.contains("clarity")
        if (!looksLikeScript) return null

        return when {
            lower.contains("googletagmanager") || lower.contains("google-analytics") ->
                "window.dataLayer=window.dataLayer||[];window.gtag=window.gtag||function(){};window.ga=window.ga||function(){};"
            lower.contains("facebook.net") || lower.contains("fbevents") ->
                "window.fbq=window.fbq||function(){};window._fbq=window.fbq;"
            lower.contains("hotjar") ->
                "window.hj=window.hj||function(){};"
            lower.contains("clarity.ms") ->
                "window.clarity=window.clarity||function(){};"
            lower.contains("segment") ->
                "window.analytics=window.analytics||{track:function(){},page:function(){},identify:function(){}};"
            lower.contains("mixpanel") || lower.contains("mxpnl") ->
                "window.mixpanel=window.mixpanel||{track:function(){},init:function(){},identify:function(){}};"
            else -> "/* blocked */"
        }
    }

    /**
     * Creates a WebResourceResponse for a blocked tracker request, using an inert JS shim
     * for script resources and an empty text/plain body for beacons/pixels.
     */
    fun createBlockedWebResourceResponse(requestUrl: String): WebResourceResponse {
        val shimJs = buildTrackerShimJs(requestUrl)
        val headers = mapOf(
            "Access-Control-Allow-Origin" to "*",
            "Cache-Control" to "no-store"
        )
        return if (shimJs != null) {
            WebResourceResponse(
                "application/javascript",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream(shimJs.toByteArray(Charsets.UTF_8))
            )
        } else {
            WebResourceResponse(
                "text/plain",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream(ByteArray(0))
            )
        }
    }

    /**
     * Analyzes crawled HTML into a directed PageGraph attribution bundle (`nodes` + `edges`)
     * capturing document -> scripts -> frames -> subresources -> blocked trackers -> outbound links.
     * Feeds cleanlinessScore & trackerDensityPenalty back into Piva Search's ranking pipeline.
     */
    fun analyzeHtmlToPageGraph(
        pageUrl: String,
        html: String,
        debouncedHops: Int = 0
    ): PageGraphCrawlBundle {
        val pageHost = extractHost(pageUrl)
        val pageEtld = extractRegistrableDomain(pageHost)
        val nodes = mutableListOf<PageGraphNode>()
        val edges = mutableListOf<PageGraphEdge>()
        var edgeCounter = 0

        val docNodeId = "n_doc"
        nodes.add(PageGraphNode(docNodeId, PageGraphNodeType.DOCUMENT, pageUrl.take(180), pageHost, false))

        val shieldNodeId = "n_shield"
        nodes.add(PageGraphNode(shieldNodeId, PageGraphNodeType.PRIVACY_SHIELD, "PrivacyRuntime", pageHost, false))
        edges.add(PageGraphEdge("e_${++edgeCounter}", shieldNodeId, docNodeId, PageGraphEdgeType.FARBLING_PROTECTED, "per-site-seed"))
        edges.add(PageGraphEdge("e_${++edgeCounter}", shieldNodeId, docNodeId, PageGraphEdgeType.GPC_SIGNALED, "Sec-GPC:1"))
        if (debouncedHops > 0) {
            edges.add(PageGraphEdge("e_${++edgeCounter}", shieldNodeId, docNodeId, PageGraphEdgeType.DEBOUNCED_REDIRECT, "hops=$debouncedHops"))
        }

        // 1. Extract <script src="..."> edges
        var thirdPartyScripts = 0
        var blockedTrackers = 0
        val scriptMatches = Regex("<script\\b[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
            .findAll(html).take(40).toList()
        scriptMatches.forEachIndexed { idx, m ->
            val src = m.groupValues[1].trim()
            val scriptHost = extractHost(src).ifBlank { pageHost }
            val isThirdParty = scriptHost.isNotBlank() && extractRegistrableDomain(scriptHost) != pageEtld
            val isTracker = isKnownTrackerHost(scriptHost) || PivaPrivacyTelemetryStore.inspectAndBlockRequest(src).blocked
            if (isThirdParty) thirdPartyScripts += 1
            if (isTracker) blockedTrackers += 1
            val nid = "n_script_$idx"
            nodes.add(
                PageGraphNode(
                    id = nid,
                    type = if (isTracker) PageGraphNodeType.TRACKER_BLOCKED else PageGraphNodeType.SCRIPT,
                    label = src.take(140),
                    host = scriptHost,
                    thirdParty = isThirdParty
                )
            )
            edges.add(
                PageGraphEdge(
                    id = "e_${++edgeCounter}",
                    sourceId = if (isTracker) shieldNodeId else docNodeId,
                    targetId = nid,
                    type = if (isTracker) PageGraphEdgeType.BLOCKED_BY_SHIELD else PageGraphEdgeType.LOADS_SCRIPT,
                    detail = if (isThirdParty) "3p" else "1p"
                )
            )
        }

        // 2. Extract <iframe src="..."> edges
        val iframeMatches = Regex("<iframe\\b[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
            .findAll(html).take(15).toList()
        iframeMatches.forEachIndexed { idx, m ->
            val src = m.groupValues[1].trim()
            val frameHost = extractHost(src).ifBlank { pageHost }
            val isThirdParty = frameHost.isNotBlank() && extractRegistrableDomain(frameHost) != pageEtld
            val isTracker = isKnownTrackerHost(frameHost)
            if (isTracker) blockedTrackers += 1
            val nid = "n_frame_$idx"
            nodes.add(
                PageGraphNode(
                    id = nid,
                    type = if (isTracker) PageGraphNodeType.TRACKER_BLOCKED else PageGraphNodeType.FRAME,
                    label = src.take(140),
                    host = frameHost,
                    thirdParty = isThirdParty
                )
            )
            edges.add(
                PageGraphEdge(
                    id = "e_${++edgeCounter}",
                    sourceId = if (isTracker) shieldNodeId else docNodeId,
                    targetId = nid,
                    type = if (isTracker) PageGraphEdgeType.BLOCKED_BY_SHIELD else PageGraphEdgeType.EMBEDS_FRAME,
                    detail = if (isThirdParty) "3p-frame" else "1p-frame"
                )
            )
        }

        // 3. Extract outbound <a href="..."> sample edges
        val linkMatches = Regex("<a\\b[^>]+href=[\"'](https?://[^\"'#]+)[\"']", RegexOption.IGNORE_CASE)
            .findAll(html).take(20).toList()
        linkMatches.forEachIndexed { idx, m ->
            val href = m.groupValues[1].trim()
            val linkHost = extractHost(href)
            val nid = "n_link_$idx"
            nodes.add(
                PageGraphNode(
                    id = nid,
                    type = PageGraphNodeType.OUTBOUND_LINK,
                    label = href.take(140),
                    host = linkHost,
                    thirdParty = extractRegistrableDomain(linkHost) != pageEtld
                )
            )
            edges.add(
                PageGraphEdge(
                    id = "e_${++edgeCounter}",
                    sourceId = docNodeId,
                    targetId = nid,
                    type = PageGraphEdgeType.LINKS_TO
                )
            )
        }

        // Compute PageGraph cleanliness score (0.0..1.0) and ranking penalty (0..12)
        val penalty = ((blockedTrackers * 2) + (thirdPartyScripts / 3) + (iframeMatches.size / 2)).coerceIn(0, 12)
        val cleanliness = (1.0 - (penalty / 15.0)).coerceIn(0.20, 1.0)

        val bundle = PageGraphCrawlBundle(
            pageUrl = pageUrl,
            pageHost = pageHost,
            capturedAtMs = System.currentTimeMillis(),
            nodes = nodes,
            edges = edges,
            thirdPartyScriptCount = thirdPartyScripts,
            blockedTrackerCount = blockedTrackers,
            iframeCount = iframeMatches.size,
            outboundLinkCount = linkMatches.size,
            debouncedHops = debouncedHops,
            cleanlinessScore = cleanliness,
            trackerDensityPenalty = penalty
        )
        recordGraphBundle(bundle)
        return bundle
    }

    /**
     * Records a live WebView subresource/shield event into the active page's PageGraph bundle.
     */
    fun recordLiveWebViewEvent(
        pageUrl: String,
        resourceUrl: String,
        blocked: Boolean
    ) {
        val cleanPage = pageUrl.trim()
        if (cleanPage.isBlank()) return
        val existing = recentGraphs[cleanPage]
        val pageHost = extractHost(cleanPage)
        val resHost = extractHost(resourceUrl)
        val isThirdParty = resHost.isNotBlank() && extractRegistrableDomain(resHost) != extractRegistrableDomain(pageHost)

        val baseNodes = existing?.nodes?.toMutableList() ?: mutableListOf(
            PageGraphNode("n_doc", PageGraphNodeType.DOCUMENT, cleanPage.take(180), pageHost, false),
            PageGraphNode("n_shield", PageGraphNodeType.PRIVACY_SHIELD, "PrivacyRuntime", pageHost, false)
        )
        val baseEdges = existing?.edges?.toMutableList() ?: mutableListOf(
            PageGraphEdge("e_1", "n_shield", "n_doc", PageGraphEdgeType.FARBLING_PROTECTED, "per-site-seed"),
            PageGraphEdge("e_2", "n_shield", "n_doc", PageGraphEdgeType.GPC_SIGNALED, "Sec-GPC:1")
        )

        // Cap per-page live nodes at 64 so browsing stays ultra-light on memory
        if (baseNodes.size < 64) {
            val nid = "n_res_${baseNodes.size}"
            val eid = "e_${baseEdges.size + 1}"
            baseNodes.add(
                PageGraphNode(
                    id = nid,
                    type = if (blocked) PageGraphNodeType.TRACKER_BLOCKED else PageGraphNodeType.SUBRESOURCE,
                    label = resourceUrl.take(120),
                    host = resHost,
                    thirdParty = isThirdParty
                )
            )
            baseEdges.add(
                PageGraphEdge(
                    id = eid,
                    sourceId = if (blocked) "n_shield" else "n_doc",
                    targetId = nid,
                    type = if (blocked) PageGraphEdgeType.BLOCKED_BY_SHIELD else PageGraphEdgeType.LOADS_SUBRESOURCE
                )
            )
        }

        val blockedCount = (existing?.blockedTrackerCount ?: 0) + if (blocked) 1 else 0
        val tpScripts = (existing?.thirdPartyScriptCount ?: 0) + if (isThirdParty && resourceUrl.contains(".js", true)) 1 else 0
        val penalty = ((blockedCount * 2) + (tpScripts / 3)).coerceIn(0, 12)
        val cleanliness = (1.0 - (penalty / 15.0)).coerceIn(0.20, 1.0)

        recordGraphBundle(
            PageGraphCrawlBundle(
                pageUrl = cleanPage,
                pageHost = pageHost,
                capturedAtMs = System.currentTimeMillis(),
                nodes = baseNodes,
                edges = baseEdges,
                thirdPartyScriptCount = tpScripts,
                blockedTrackerCount = blockedCount,
                iframeCount = existing?.iframeCount ?: 0,
                outboundLinkCount = existing?.outboundLinkCount ?: 0,
                debouncedHops = existing?.debouncedHops ?: 0,
                cleanlinessScore = cleanliness,
                trackerDensityPenalty = penalty
            )
        )
    }

    /**
     * Serializes a PageGraphCrawlBundle into standard GraphML XML (`.graphml`).
     */
    fun exportGraphMl(bundle: PageGraphCrawlBundle): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<graphml xmlns="http://graphml.graphdrawing.org/xmlns">""")
        appendLine("""  <key id="node_type" for="node" attr.name="node_type" attr.type="string"/>""")
        appendLine("""  <key id="label" for="node" attr.name="label" attr.type="string"/>""")
        appendLine("""  <key id="host" for="node" attr.name="host" attr.type="string"/>""")
        appendLine("""  <key id="third_party" for="node" attr.name="third_party" attr.type="boolean"/>""")
        appendLine("""  <key id="edge_type" for="edge" attr.name="edge_type" attr.type="string"/>""")
        appendLine("""  <key id="detail" for="edge" attr.name="detail" attr.type="string"/>""")
        appendLine("""  <graph id="pagegraph" edgedefault="directed">""")
        bundle.nodes.forEach { n ->
            appendLine("""    <node id="${xmlEscape(n.id)}">""")
            appendLine("""      <data key="node_type">${xmlEscape(n.type.name)}</data>""")
            appendLine("""      <data key="label">${xmlEscape(n.label)}</data>""")
            appendLine("""      <data key="host">${xmlEscape(n.host)}</data>""")
            appendLine("""      <data key="third_party">${n.thirdParty}</data>""")
            appendLine("""    </node>""")
        }
        bundle.edges.forEach { e ->
            appendLine("""    <edge id="${xmlEscape(e.id)}" source="${xmlEscape(e.sourceId)}" target="${xmlEscape(e.targetId)}">""")
            appendLine("""      <data key="edge_type">${xmlEscape(e.type.name)}</data>""")
            if (e.detail.isNotBlank()) {
                appendLine("""      <data key="detail">${xmlEscape(e.detail)}</data>""")
            }
            appendLine("""    </edge>""")
        }
        appendLine("""  </graph>""")
        appendLine("""</graphml>""")
    }

    fun getLatestGraphForUrl(url: String): PageGraphCrawlBundle? = recentGraphs[url.trim()]

    fun getCapturedGraphCount(): Int = recentGraphs.size

    private fun recordGraphBundle(bundle: PageGraphCrawlBundle) {
        val key = bundle.pageUrl
        val isNew = !recentGraphs.containsKey(key)
        recentGraphs[key] = bundle
        if (isNew) {
            graphOrder.add(key)
            while (graphOrder.size > MAX_STORED_GRAPHS) {
                val oldest = graphOrder.removeAt(0)
                recentGraphs.remove(oldest)
            }
        }
    }

    private fun isKnownTrackerHost(host: String): Boolean {
        val lower = host.lowercase()
        if (lower.isBlank()) return false
        return TRACKER_SCRIPT_HOSTS.any { lower == it || lower.endsWith(".$it") }
    }

    private fun extractHost(urlOrHost: String): String {
        val trimmed = urlOrHost.trim()
        if (trimmed.isBlank()) return ""
        val parsed = runCatching {
            val normalized = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
            URI(normalized).host
        }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed.lowercase().removePrefix("www.")
        return trimmed.lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("//")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore(":")
    }

    internal fun extractRegistrableDomain(hostOrUrl: String): String {
        val host = extractHost(hostOrUrl)
        val parts = host.split('.').filter { it.isNotBlank() }
        if (parts.size <= 2) return host
        val secondLevelTlds = setOf("co", "com", "org", "net", "gov", "edu", "ac")
        return if (parts.size >= 3 && parts.last().length == 2 && parts[parts.size - 2] in secondLevelTlds) {
            parts.takeLast(3).joinToString(".")
        } else {
            parts.takeLast(2).joinToString(".")
        }
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
