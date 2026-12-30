package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.PivaPrivacyTelemetryStore
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Shared WebView hardening utilities to prevent Chromium renderer crashes
 * (`aw_browser_terminator.cc` / `Failed to open rendernode: No such file or directory`)
 * on headless/streaming emulators and virtualized GPU environments, block ads/trackers
 * via the compiled EasyList/EasyPrivacy Binary Domain Trie in `shouldInterceptRequest()`,
 * and ensure proper Compose `AndroidView` teardown without memory leaks or redirect loops.
 */
object SafeWebViewSupport {

    private const val TAG = "PivaSafeWebView"
    private val mainHandler: Handler? by lazy {
        runCatching { Looper.getMainLooper()?.let { Handler(it) } }.getOrNull()
    }

    @Volatile
    private var rendererCrashCount: Int = 0

    @Volatile
    private var userBypassedEmulatorGuard: Boolean = false

    private val _rendererCrashCountFlow = kotlinx.coroutines.flow.MutableStateFlow(0)
    val rendererCrashCountFlow: kotlinx.coroutines.flow.StateFlow<Int> = _rendererCrashCountFlow

    private val _rendererStateVersionFlow = kotlinx.coroutines.flow.MutableStateFlow(0)
    val rendererStateVersionFlow: kotlinx.coroutines.flow.StateFlow<Int> = _rendererStateVersionFlow

    private val activeLiveWebViewCount = AtomicInteger(0)

    /**
     * Marks an in-app live WebView session as active and trims image/crawler/OkHttp caches so
     * Android's Low Memory Killer does not terminate Chromium's sandboxed renderer process (code -1).
     */
    fun onLiveBrowserOpened(context: Context?) {
        activeLiveWebViewCount.incrementAndGet()
        performEmergencyMemoryTrim(context)
    }

    /**
     * Reclaims memory across Coil, crawler indexes, and idle OkHttp connection pools so Chromium's
     * out-of-process sandboxed WebView renderer has maximum RAM headroom.
     */
    fun performEmergencyMemoryTrim(context: Context?) {
        PivaSafeImageLoader.clearMemoryCache(context)
        runCatching { com.example.data.PivaContinuousCrawlerEngine.pauseForLiveBrowserAndTrimMemory(aggressive = true) }
        runCatching { com.example.data.remote.PivaLiveWebSearchCrawler.trimMemoryAndConnections() }
        runCatching { com.example.data.remote.PivaFirecrawlEngine.trimMemoryAndConnections() }
        runCatching { NativeZeroTraceReaderClient.httpClient.connectionPool.evictAll() }
    }

    fun onLiveBrowserClosed() {
        activeLiveWebViewCount.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
    }

    fun isLiveBrowserActive(): Boolean = activeLiveWebViewCount.get() > 0

    /**
     * Records a Chromium renderer process termination (`onRenderProcessGone`) and trips the
     * runtime safety latch so subsequent web panes immediately use the crash-free native
     * engine instead of entering a crash loop.
     */
    fun recordRendererCrash() {
        userBypassedEmulatorGuard = false
        rendererCrashCount += 1
        _rendererCrashCountFlow.value = rendererCrashCount
        _rendererStateVersionFlow.value += 1
    }

    /**
     * Returns how many times Chromium's renderer process terminated during this app session.
     */
    fun getRendererCrashCount(): Int = rendererCrashCount

    /**
     * Resets the runtime crash latch (used by unit tests).
     */
    fun resetRendererCrashLatchForTest() {
        rendererCrashCount = 0
        userBypassedEmulatorGuard = false
        _rendererCrashCountFlow.value = 0
        _rendererStateVersionFlow.value += 1
    }

    /**
     * Detects virtualized/headless Android emulators (Cuttlefish/SwiftShader/Goldfish/Ranchu)
     * where Chromium's sandboxed WebView renderer (`aw_browser_terminator.cc`) crashes with
     * `code -1`. Always returns `false` on real physical Android devices and JVM unit tests.
     */
    fun isHeadlessEmulatorWithoutRenderNode(): Boolean = shouldUseSoftwareLayer()

    /**
     * Latches to `true` ONLY when an actual Chromium renderer crash occurred (`rendererCrashCount > 0`)
     * so every website opens directly in the live interactive browser immediately without ever forcing
     * a summarized preview first. Software-layer stabilization (`shouldUseSoftwareLayer()`) still applies
     * automatically inside `PivaGeckoWebPane`.
     */
    fun isWebViewRendererUnsafe(): Boolean = rendererCrashCount > 0

    /**
     * Prevents secondary embedded preview widgets (Maps Leaflet embed, Split-View Hub dialog, PDF printer)
     * from spawning competing Chromium WebView renderers on virtualized/low-RAM emulators while the
     * primary full-screen browser still opens real live websites directly.
     */
    fun isSecondaryWebViewAllowed(): Boolean = !isWebViewRendererUnsafe() && !shouldUseSoftwareLayer()

    private val HEAVY_RENDERER_BLOAT_MARKERS = arrayOf(
        "googlesyndication.com",
        "doubleclick.net",
        "googletagmanager.com",
        "google-analytics.com",
        "pagead2.googlesyndication",
        "adservice.google",
        "securepubads.g.doubleclick",
        "imasdk.googleapis.com",
        "amazon-adsystem.com",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "pubmatic.com",
        "adnxs.com",
        "rubiconproject.com",
        "openx.net",
        "hotjar.com",
        "clarity.ms",
        "sentry.io",
        "newrelic.com",
        "datadoghq.com",
        "scorecardresearch.com",
        "quantserve.com",
        "chartbeat.com",
        "segment.io",
        "mixpanel.com",
        "amplitude.com",
        "onesignal.com",
        "fbevents.js",
        "bat.bing.com",
        "ads-twitter.com",
        "tiktok.com/i18n/pixel",
        "snapchat.com/scevent"
    )

    /**
     * Fast zero-allocation subresource guard invoked from Chromium's IO thread to block
     * RAM-hogging ad/analytics SDKs, source maps, and non-main-frame video preloads that
     * otherwise trigger OOM/LMK kills (`aw_browser_terminator.cc` code -1) on low-RAM devices.
     */
    fun shouldBlockHeavySubResource(
        requestUrl: String,
        isForMainFrame: Boolean,
        isLowRamEnv: Boolean
    ): Boolean {
        if (isForMainFrame) return false
        val lower = requestUrl.lowercase()
        if (lower.endsWith(".js.map") || lower.endsWith(".css.map")) return true
        for (marker in HEAVY_RENDERER_BLOAT_MARKERS) {
            if (lower.contains(marker)) return true
        }
        if (isLowRamEnv) {
            val pathOnly = lower.substringBefore('?').substringBefore('#')
            if (pathOnly.endsWith(".m4s") ||
                pathOnly.endsWith(".ts") ||
                (pathOnly.endsWith(".mp4") && !lower.contains("video"))
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Allows user to manually retry live WebView after a renderer recovery.
     */
    fun resetRendererCrashLatch() {
        rendererCrashCount = 0
        userBypassedEmulatorGuard = true
        _rendererCrashCountFlow.value = 0
        _rendererStateVersionFlow.value += 1
    }

    /**
     * Detects virtualized/emulator or headless environments where hardware DRM GPU
     * render nodes (`/dev/dri/renderD*`) or Chromium's sandboxed GPU process are unstable.
     */
    fun shouldUseSoftwareLayer(): Boolean {
        val fp = runCatching { Build.FINGERPRINT }.getOrNull().orEmpty().lowercase()
        val hw = runCatching { Build.HARDWARE }.getOrNull().orEmpty().lowercase()
        val prod = runCatching { Build.PRODUCT }.getOrNull().orEmpty().lowercase()
        val model = runCatching { Build.MODEL }.getOrNull().orEmpty().lowercase()
        val brand = runCatching { Build.BRAND }.getOrNull().orEmpty().lowercase()
        val device = runCatching { Build.DEVICE }.getOrNull().orEmpty().lowercase()
        val board = runCatching { Build.BOARD }.getOrNull().orEmpty().lowercase()
        val manufacturer = runCatching { Build.MANUFACTURER }.getOrNull().orEmpty().lowercase()
        val isEmulator = fp.contains("generic") ||
            fp.contains("emulator") ||
            fp.contains("unknown") ||
            fp.contains("sdk_gphone") ||
            fp.contains("aosp_") ||
            hw.contains("ranchu") ||
            hw.contains("goldfish") ||
            hw.contains("cutf") ||
            hw.contains("vsoc") ||
            hw.contains("qemu") ||
            hw.contains("virtio") ||
            prod.contains("sdk") ||
            prod.contains("emulator") ||
            prod.contains("emu64") ||
            prod.contains("gphone") ||
            prod.contains("cutf") ||
            prod.contains("cf_") ||
            prod.contains("vbox") ||
            device.contains("generic") ||
            device.contains("emu") ||
            device.contains("vsoc") ||
            device.contains("cutf") ||
            board.contains("goldfish") ||
            board.contains("ranchu") ||
            board.contains("cutf") ||
            brand.contains("generic") ||
            manufacturer.contains("genymotion") ||
            model.contains("emulator") ||
            model.contains("cuttlefish") ||
            model.contains("android sdk") ||
            model.contains("google_sdk")

        return isEmulator
    }

    /**
     * Wipes cookies and WebView storage cleanly without crashing if WebView package is unavailable.
     */
    fun wipeWebViewDataSafely(context: Context?) {
        PivaGeckoRuntimeManager.clearAllBrowserData()
        if (!isWebViewRendererUnsafe()) {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
        }
        runCatching {
            val dataDir = context?.applicationInfo?.dataDir?.let { File(it) } ?: return@runCatching
            val webViewDir = File(dataDir, "app_webview")
            if (webViewDir.exists()) {
                webViewDir.deleteRecursively()
            }
        }
    }

    /**
     * Reads cookies safely without crashing if WebView renderer is latched unsafe.
     */
    fun getCookiesSafely(url: String): String {
        if (isWebViewRendererUnsafe()) {
            return "(Zero-cookie native engine — no Chromium cookies stored)"
        }
        return runCatching {
            CookieManager.getInstance().getCookie(url) ?: "(No cookies)"
        }.getOrDefault("(No cookies)")
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configureSafeWebView(
        webView: WebView,
        enableZoomControls: Boolean = false,
        useWideViewport: Boolean = true
    ) {
        runCatching {
            val isEmulatorEnv = shouldUseSoftwareLayer()
            val darkPref = com.example.data.PivaBrowserEcosystemStore.state.value.settings.forceDarkModeWebEnabled
            webView.setBackgroundColor(
                if (darkPref) android.graphics.Color.parseColor("#111827") else android.graphics.Color.WHITE
            )
            // Keep default tiled compositing (never force LAYER_TYPE_SOFTWARE, which allocates huge
            // uncompressed full-viewport CPU bitmaps and causes Chromium renderer OOM crashes code -1).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // waivedWhenNotVisible = false prevents Android LMK from killing the renderer with code -1
                webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(webView, false)
            }
            val ecoSettings = com.example.data.PivaBrowserEcosystemStore.state.value.settings
            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = false
                setGeolocationEnabled(false)
                cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                loadsImagesAutomatically = !ecoSettings.imageDataSaverEnabled
                blockNetworkImage = ecoSettings.imageDataSaverEnabled
                useWideViewPort = useWideViewport
                loadWithOverviewMode = useWideViewport
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                mediaPlaybackRequiresUserGesture = true
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    offscreenPreRaster = false
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = false
                }
                val defaultUa = userAgentString.orEmpty()
                if (defaultUa.contains("; wv)")) {
                    userAgentString = defaultUa.replace("; wv)", ")")
                }
                if (enableZoomControls) {
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                }
            }
        }
    }

    private const val ZERO_AD_COSMETIC_JS = """
        (function() {
            try {
                if (document.getElementById('piva-zero-ad-style')) return;
                var style = document.createElement('style');
                style.id = 'piva-zero-ad-style';
                style.textContent = [
                    'ins.adsbygoogle, [id^="google_ads"], [id*="ad-slot"], [id*="ad_container"],',
                    '[class*="ad-banner"], [class*="ad-wrapper"], [class*="ad-container"], [class*="sponsored-ad"],',
                    '[class*="taboola"], [class*="outbrain"], [data-ad-slot], [data-google-query-id],',
                    'iframe[src*="doubleclick"], iframe[src*="googlesyndication"], iframe[src*="taboola"],',
                    'iframe[src*="outbrain"], iframe[src*="adnxs"], iframe[src*="criteo"]',
                    '{ display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; overflow: hidden !important; pointer-events: none !important; }'
                ].join(' ');
                (document.head || document.documentElement).appendChild(style);
                window.open = function() { return null; };
            } catch (e) {}
        })();
    """

    private const val COOKIE_POPUP_AUTO_REJECT_JS = """
        (function() {
            try {
                var rejectMatchers = /^(reject all|decline all|deny all|only essential|essential only|reject non-essential|continue without accepting|disagree|no thanks)$/i;
                var buttons = document.querySelectorAll('button, a[role="button"], input[type="button"]');
                for (var i = 0; i < buttons.length; i++) {
                    var label = (buttons[i].innerText || buttons[i].value || '').trim();
                    if (rejectMatchers.test(label)) {
                        buttons[i].click();
                        break;
                    }
                }
                if (!document.getElementById('piva-cookie-scrub-style')) {
                    var style = document.createElement('style');
                    style.id = 'piva-cookie-scrub-style';
                    style.textContent = [
                        '#onetrust-banner-sdk, #onetrust-consent-sdk, .fc-consent-root, .cookie-banner, #cookie-notice,',
                        '#CybotCookiebotDialog, .qc-cmp2-container, #didomi-host, .truste_overlay, .truste_box_overlay,',
                        '[id*="cookie-consent" i], [class*="cookie-consent" i], [aria-label*="cookie consent" i],',
                        '[aria-label*="privacy choices" i], [data-testid*="cookie" i]',
                        '{ display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; }'
                    ].join(' ');
                    (document.head || document.documentElement).appendChild(style);
                }
                if (document.body && document.body.style && document.body.style.overflow === 'hidden') {
                    document.body.style.overflow = 'auto';
                }
                if (document.documentElement && document.documentElement.style && document.documentElement.style.overflow === 'hidden') {
                    document.documentElement.style.overflow = 'auto';
                }
            } catch (e) {}
        })();
    """

    private const val FORCE_DARK_MODE_JS = """
        (function() {
            try {
                if (document.getElementById('piva-force-dark-style')) return;
                var style = document.createElement('style');
                style.id = 'piva-force-dark-style';
                style.textContent = 'html { filter: invert(0.92) hue-rotate(180deg) !important; background: #111 !important; } img, video, picture, canvas, svg { filter: invert(1) hue-rotate(180deg) !important; }';
                (document.head || document.documentElement).appendChild(style);
            } catch (e) {}
        })();
    """

    /**
     * Zero-permission Android PrintManager PDF export for any active WebView or formatted HTML article.
     */
    fun printWebViewToPdf(context: Context, webView: WebView, documentTitle: String): Boolean {
        return runCatching {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
            val jobName = "Piva_${documentTitle.replace(Regex("[^A-Za-z0-9_ -]"), "").take(32).ifBlank { "Page" }}"
            val adapter = webView.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            true
        }.getOrDefault(false)
    }

    /**
     * Renders sanitized Reader article + highlighted notes to a clean Print/PDF document via Android PrintManager.
     */
    fun printHtmlArticleToPdf(context: Context, title: String, htmlContent: String): Boolean {
        if (isWebViewRendererUnsafe()) return false
        return runCatching {
            val printWebView = WebView(context).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                }
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    settings.offscreenPreRaster = false
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        if (view != null) {
                            printWebViewToPdf(context, view, title)
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        recordRendererCrash()
                        view?.let { destroySafely(it, rendererAlreadyGone = true) }
                        return true
                    }
                }
            }
            printWebView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
            true
        }.getOrDefault(false)
    }

    /**
     * Builds a WebViewClient that:
     * 1. Intercepts every sub-resource request in `shouldInterceptRequest()` against the
     *    compiled Binary Domain Trie (EasyList/EasyPrivacy) respecting per-site shield overrides.
     * 2. Upgrades HTTP navigations to HTTPS when HTTPS-Only is enabled and blocks ad/phishing redirects.
     * 3. Injects cosmetic ad hiding, active DOM cookie-banner auto-reject, scroll-lock recovery, and optional Force Dark Mode.
     * 4. Intercepts `onRenderProcessGone`, latches the crash state, and returns `true` so a
     *    Chromium renderer crash NEVER terminates the host Android process.
     */
    fun createCrashSafeClient(
        onUrlLoading: ((String) -> Unit)? = null,
        onPageBlockedCountDelta: ((Int) -> Unit)? = null,
        onRendererProcessGone: () -> Unit
    ): WebViewClient {
        var currentPageUrl = ""
        val pendingBlockedCount = AtomicInteger(0)
        val pendingAds = java.util.concurrent.atomic.AtomicLong(0L)
        val pendingTrackers = java.util.concurrent.atomic.AtomicLong(0L)
        val pendingBandwidthKb = java.util.concurrent.atomic.AtomicLong(0L)
        val pendingTimeMs = java.util.concurrent.atomic.AtomicLong(0L)
        val flushScheduled = java.util.concurrent.atomic.AtomicBoolean(false)

        fun scheduleBatchedShieldFlush() {
            if (flushScheduled.compareAndSet(false, true)) {
                mainHandler?.postDelayed({
                    flushScheduled.set(false)
                    val blockedBatch = pendingBlockedCount.getAndSet(0)
                    val adsBatch = pendingAds.getAndSet(0L)
                    val trackersBatch = pendingTrackers.getAndSet(0L)
                    val bwBatch = pendingBandwidthKb.getAndSet(0L)
                    val timeBatch = pendingTimeMs.getAndSet(0L)
                    if (adsBatch > 0L || trackersBatch > 0L) {
                        com.example.data.PivaBrowserEcosystemStore.recordShieldEvent(
                            adsDelta = adsBatch,
                            trackersDelta = trackersBatch,
                            bandwidthKbDelta = bwBatch,
                            timeSavedMsDelta = timeBatch
                        )
                    }
                    if (blockedBatch > 0) {
                        onPageBlockedCountDelta?.invoke(blockedBatch)
                    }
                }, 750L)
            }
        }

        return object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return super.shouldInterceptRequest(view, request)
                val isMainFrame = request.isForMainFrame
                if (shouldBlockHeavySubResource(reqUrl, isMainFrame, shouldUseSoftwareLayer())) {
                    return com.example.data.PivaPageGraphAndBrowserCoreEngine.createBlockedWebResourceResponse(reqUrl)
                }
                val siteKey = currentPageUrl.ifBlank { reqUrl }
                if (!com.example.data.PivaPersonalizedRankingEngine.isShieldEnabledForUrl(siteKey)) {
                    return super.shouldInterceptRequest(view, request)
                }
                val match = PivaPrivacyTelemetryStore.inspectAndBlockRequest(reqUrl)
                if (match.blocked) {
                    val isAd = match.category == com.example.data.TrackerCategory.AD_NETWORK
                    if (isAd) pendingAds.incrementAndGet() else pendingTrackers.incrementAndGet()
                    pendingBandwidthKb.addAndGet(match.category?.avgSavedKb?.toLong() ?: 28L)
                    pendingTimeMs.addAndGet(115L)
                    val blockedSoFar = pendingBlockedCount.incrementAndGet()
                    if (blockedSoFar <= 16) {
                        com.example.data.PivaPageGraphAndBrowserCoreEngine.recordLiveWebViewEvent(
                            pageUrl = siteKey,
                            resourceUrl = reqUrl,
                            blocked = true
                        )
                    }
                    scheduleBatchedShieldFlush()
                    return com.example.data.PivaPageGraphAndBrowserCoreEngine.createBlockedWebResourceResponse(reqUrl)
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val rawNext = request?.url?.toString()?.trim() ?: return false
                when (val decision = PivaInAppNavigationPolicy.evaluateNavigationUri(rawNext)) {
                    PivaInAppNavigationPolicy.NavigationDecision.BlockExternalEscape -> return true
                    is PivaInAppNavigationPolicy.NavigationDecision.RedirectInApp -> {
                        val cleanRedirect = com.example.data.PivaPageGraphAndBrowserCoreEngine
                            .sanitizeNavigationUrl(decision.safeHttpsUrl).cleanUrl
                        currentPageUrl = cleanRedirect
                        onUrlLoading?.invoke(cleanRedirect)
                        view?.loadUrl(
                            cleanRedirect,
                            com.example.data.PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders()
                        )
                        return true
                    }
                    PivaInAppNavigationPolicy.NavigationDecision.AllowInApp -> Unit
                }
                val sanitized = com.example.data.PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(rawNext)
                val nextUrl = sanitized.cleanUrl
                if ((sanitized.debouncedHops > 0 || sanitized.deAmped) && nextUrl != rawNext) {
                    currentPageUrl = nextUrl
                    onUrlLoading?.invoke(nextUrl)
                    view?.loadUrl(nextUrl, com.example.data.PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders())
                    return true
                }
                if (com.example.data.PivaPersonalizedRankingEngine.isShieldEnabledForUrl(nextUrl) &&
                    PivaPrivacyTelemetryStore.inspectAndBlockRequest(nextUrl).blocked
                ) {
                    return true
                }
                if (com.example.data.PivaDeviceCyberShieldEngine.inspectUrlThreat(nextUrl).isBlocked) {
                    return true
                }
                val ecoSettings = com.example.data.PivaBrowserEcosystemStore.state.value.settings
                if (ecoSettings.httpsOnlyUpgrade && nextUrl.startsWith("http://", ignoreCase = true) && !nextUrl.contains("10.0.2.2") && !nextUrl.contains("127.0.0.1")) {
                    val upgraded = "https://" + nextUrl.removePrefix("http://").removePrefix("HTTP://")
                    com.example.data.PivaBrowserEcosystemStore.recordShieldEvent(httpsDelta = 1L)
                    currentPageUrl = upgraded
                    onUrlLoading?.invoke(upgraded)
                    view?.loadUrl(upgraded, com.example.data.PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders())
                    return true
                }
                currentPageUrl = nextUrl
                onUrlLoading?.invoke(nextUrl)
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val activeUrl = url.orEmpty().ifBlank { currentPageUrl }
                if (activeUrl.startsWith("http")) currentPageUrl = activeUrl
                val ecoSettings = com.example.data.PivaBrowserEcosystemStore.state.value.settings
                val shieldOn = com.example.data.PivaPersonalizedRankingEngine.isShieldEnabledForUrl(activeUrl)
                val cookieRejectOn = com.example.data.PivaPersonalizedRankingEngine.isCookieAutoRejectForUrl(activeUrl)
                val isEmulatorEnv = shouldUseSoftwareLayer()
                if (shieldOn) {
                    if (!isEmulatorEnv) {
                        runCatching {
                            view?.evaluateJavascript(
                                com.example.data.PivaPageGraphAndBrowserCoreEngine.buildFarblingAndGpcScript(activeUrl),
                                null
                            )
                        }
                    }
                    runCatching { view?.evaluateJavascript(ZERO_AD_COSMETIC_JS, null) }
                }
                if (cookieRejectOn && !isEmulatorEnv) {
                    runCatching { view?.evaluateJavascript(COOKIE_POPUP_AUTO_REJECT_JS, null) }
                    com.example.data.PivaBrowserEcosystemStore.recordShieldEvent(cookieBannersDelta = 1L)
                }
                if (ecoSettings.forceDarkModeWebEnabled && !isEmulatorEnv) {
                    runCatching { view?.evaluateJavascript(FORCE_DARK_MODE_JS, null) }
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                recordRendererCrash()
                val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    detail?.didCrash() == true
                } else {
                    true
                }
                Log.w(TAG, "WebView renderer process terminated (didCrash=$didCrash). Latching crash-free native renderer.")
                val cleanup = {
                    view?.let { destroySafely(it, rendererAlreadyGone = true) }
                    onRendererProcessGone()
                }
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    cleanup()
                } else {
                    mainHandler?.post(cleanup)
                }
                return true
            }
        }
    }

    /**
     * Loads `targetUrl` only when it differs from the last URL explicitly requested on this WebView,
     * preventing infinite reload loops caused by HTTP->HTTPS or canonical redirects during recomposition.
     */
    fun loadUrlIfChanged(webView: WebView, targetUrl: String) {
        val cleanTarget = com.example.data.PivaPageGraphAndBrowserCoreEngine
            .sanitizeNavigationUrl(targetUrl).cleanUrl
        val lastRequested = webView.tag as? String
        if (lastRequested != cleanTarget && cleanTarget.isNotBlank()) {
            webView.tag = cleanTarget
            runCatching {
                webView.loadUrl(
                    cleanTarget,
                    com.example.data.PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders()
                )
            }
        }
    }

    private val destroyedWebViews = java.util.Collections.synchronizedSet(
        java.util.Collections.newSetFromMap(java.util.WeakHashMap<WebView, Boolean>())
    )

    fun destroySafely(webView: WebView, rendererAlreadyGone: Boolean = false) {
        if (!destroyedWebViews.add(webView)) return
        runCatching {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.setDownloadListener(null)
            webView.setFindListener(null)
            webView.webChromeClient = null
            webView.webViewClient = WebViewClient()
            if (!rendererAlreadyGone) {
                webView.stopLoading()
                runCatching { webView.loadUrl("about:blank") }
                runCatching { webView.clearHistory() }
                webView.onPause()
            }
            webView.removeAllViews()
            webView.destroy()
        }
    }
}

/**
 * Crash-free live web page renderer built in pure Jetpack Compose + OkHttp/Jsoup.
 * Used automatically whenever Chromium WebView cannot open hardware DRM GPU render nodes
 * (`/dev/dri/renderD*`) or after a renderer process crash, so users still get full live
 * webpage reading, image rendering, link navigation, find-in-page, and DOM inspection
 * with zero `aw_browser_terminator.cc` renderer crashes.
 */
@Composable
fun CrashFreeNativeWebPane(
    url: String,
    title: String = "",
    modifier: Modifier = Modifier,
    forceDark: Boolean = false,
    findQuery: String = "",
    reloadSignal: Int = 0,
    onUrlChanged: ((String) -> Unit)? = null,
    onTitleChanged: ((String) -> Unit)? = null,
    onProgressChanged: ((Int) -> Unit)? = null,
    onHistoryStateChanged: ((canGoBack: Boolean, canGoForward: Boolean) -> Unit)? = null,
    onSecurityChanged: ((isSecure: Boolean) -> Unit)? = null,
    onFindMatchesChanged: ((Int) -> Unit)? = null,
    onHtmlCaptured: ((String) -> Unit)? = null,
    onNativeActionsReady: ((NativeWebPaneActions?) -> Unit)? = null
) {
    val context = LocalContext.current
    val historyStack = remember { mutableStateListOf(Pair(title.ifBlank { url }, url)) }
    var historyIndex by remember { mutableIntStateOf(0) }
    var lastRootUrl by remember { mutableStateOf(url) }

    LaunchedEffect(url) {
        val clean = url.trim()
        if (clean.isNotBlank() && clean != lastRootUrl) {
            lastRootUrl = clean
            historyStack.clear()
            historyStack.add(Pair(title.ifBlank { clean }, clean))
            historyIndex = 0
        }
    }

    val safeIdx = historyIndex.coerceIn(0, (historyStack.size - 1).coerceAtLeast(0))
    val currentPair = historyStack.getOrNull(safeIdx) ?: Pair(title.ifBlank { url }, url)
    val activeTitle = currentPair.first
    val activeUrl = currentPair.second

    var localReloadTick by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var parsedPage by remember { mutableStateOf<ParsedPrivacyPage?>(null) }
    var activeFindQuery by remember(findQuery) { mutableStateOf(findQuery) }

    fun navigateInApp(targetUrl: String, label: String = "") {
        val decision = PivaInAppNavigationPolicy.evaluateNavigationUri(targetUrl)
        val safeUrl = when (decision) {
            is PivaInAppNavigationPolicy.NavigationDecision.AllowInApp -> targetUrl.trim()
            is PivaInAppNavigationPolicy.NavigationDecision.RedirectInApp -> decision.safeHttpsUrl
            PivaInAppNavigationPolicy.NavigationDecision.BlockExternalEscape -> return
        }
        if (safeUrl.isBlank()) return
        // Trim forward stack when navigating to a new page
        while (historyStack.size > historyIndex + 1) {
            historyStack.removeAt(historyStack.lastIndex)
        }
        historyStack.add(Pair(label.ifBlank { safeUrl }, safeUrl))
        historyIndex = historyStack.lastIndex
    }

    val nativeActions = remember {
        NativeWebPaneActions(
            loadUrl = { nextUrl -> navigateInApp(nextUrl) },
            goBack = {
                if (historyIndex > 0) historyIndex -= 1
            },
            goForward = {
                if (historyIndex < historyStack.lastIndex) historyIndex += 1
            },
            reload = { localReloadTick += 1 },
            setFindQuery = { q -> activeFindQuery = q }
        )
    }

    androidx.compose.runtime.DisposableEffect(nativeActions) {
        onNativeActionsReady?.invoke(nativeActions)
        onDispose { onNativeActionsReady?.invoke(null) }
    }

    LaunchedEffect(historyIndex, historyStack.size) {
        onHistoryStateChanged?.invoke(historyIndex > 0, historyIndex < historyStack.lastIndex)
    }

    LaunchedEffect(activeUrl, reloadSignal, localReloadTick) {
        isLoading = true
        onProgressChanged?.invoke(22)
        onSecurityChanged?.invoke(activeUrl.startsWith("https://", ignoreCase = true))
        val page = NativeZeroTraceReaderClient.fetchAndSanitizeWebPage(
            targetUrl = activeUrl,
            fallbackTitle = activeTitle
        )
        parsedPage = page
        isLoading = false
        onProgressChanged?.invoke(100)
        onUrlChanged?.invoke(page.finalUrl)
        onSecurityChanged?.invoke(page.finalUrl.startsWith("https://", ignoreCase = true))
        if (page.title.isNotBlank()) {
            onTitleChanged?.invoke(page.title)
        }
        onHtmlCaptured?.invoke(
            buildString {
                appendLine("<title>${page.title}</title>")
                appendLine("<meta name=\"description\" content=\"${page.metaDescription}\" />")
                appendLine("<article data-words=\"${page.wordCount}\">")
                page.blocks.take(24).forEach { block ->
                    when (block) {
                        is ReaderContentBlock.Heading -> appendLine("  <h${block.level}>${block.rawText}</h${block.level}>")
                        is ReaderContentBlock.Paragraph -> appendLine("  <p>${block.rawText}</p>")
                        is ReaderContentBlock.BulletItem -> appendLine("  <li>${block.rawText}</li>")
                        is ReaderContentBlock.CodeSnippet -> appendLine("  <pre><code>${block.rawText}</code></pre>")
                        is ReaderContentBlock.InlineHyperlinkCallout -> appendLine("  <a href=\"${block.targetUrl}\">${block.anchorLabel}</a>")
                    }
                }
                appendLine("</article>")
            }
        )
    }

    val effectiveFindQuery = activeFindQuery.ifBlank { findQuery }.trim()
    val matchCount = remember(parsedPage, effectiveFindQuery) {
        val page = parsedPage
        if (effectiveFindQuery.isBlank() || page == null) 0
        else page.blocks.count { it.rawText.contains(effectiveFindQuery, ignoreCase = true) }
    }
    LaunchedEffect(matchCount, effectiveFindQuery) {
        onFindMatchesChanged?.invoke(matchCount)
    }

    val bgColor = if (forceDark) Color(0xFF090B0E) else MaterialTheme.colorScheme.surface
    val textColor = if (forceDark) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
    val mutedTextColor = if (forceDark) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .background(bgColor)
            .testTag("crash_free_native_web_pane")
    ) {
        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary
            )
        }

        val page = parsedPage
        if (page == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    if (isLoading) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = if (isLoading) "Loading live page…" else "Unable to load page",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = mutedTextColor
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = page.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = textColor
                        )
                        if (page.metaDescription.isNotBlank()) {
                            Text(
                                text = page.metaDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedTextColor
                            )
                        }
                        if (!page.heroImageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = buildZeroTraceImageRequest(context, page.heroImageUrl),
                                contentDescription = page.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        val extraImages = page.articleImages.filter { it != page.heroImageUrl }.take(4)
                        if (extraImages.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                extraImages.take(2).forEach { imgUrl ->
                                    AsyncImage(
                                        model = buildZeroTraceImageRequest(context, imgUrl),
                                        contentDescription = page.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                items(page.blocks) { block ->
                    val isMatch = effectiveFindQuery.isNotBlank() && block.rawText.contains(effectiveFindQuery, ignoreCase = true)
                    val highlightMod = if (isMatch) {
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFEF08A).copy(alpha = 0.25f))
                            .border(1.dp, Color(0xFFEAB308), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    } else {
                        Modifier.fillMaxWidth()
                    }

                    when (block) {
                        is ReaderContentBlock.Heading -> {
                            Text(
                                text = block.rawText,
                                style = if (block.level <= 2) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                modifier = highlightMod
                            )
                        }
                        is ReaderContentBlock.Paragraph -> {
                            Text(
                                text = block.rawText,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 22.sp,
                                color = textColor,
                                modifier = highlightMod
                            )
                        }
                        is ReaderContentBlock.BulletItem -> {
                            Text(
                                text = "• ${block.rawText}",
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 21.sp,
                                color = textColor,
                                modifier = highlightMod.padding(start = 6.dp)
                            )
                        }
                        is ReaderContentBlock.CodeSnippet -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF0F172A),
                                modifier = highlightMod
                            ) {
                                Text(
                                    text = block.rawText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFF38BDF8),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        is ReaderContentBlock.InlineHyperlinkCallout -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        navigateInApp(block.targetUrl, block.anchorLabel)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${block.anchorLabel} (${block.targetDomain})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (page.outboundLinks.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Links on this page (${page.outboundLinks.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                    items(page.outboundLinks.take(24)) { link ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (forceDark) Color(0xFF1E293B) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    navigateInApp(link.url, link.label.ifBlank { link.url })
                                }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    text = link.label.ifBlank { link.url },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = link.domain.ifBlank { link.url },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedTextColor,
                                    maxLines = 1,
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
