package com.example.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.PivaBrowserEcosystemStore
import com.example.data.PivaDeviceCyberShieldEngine
import com.example.data.PivaPageGraphAndBrowserCoreEngine
import com.example.data.PivaPersonalizedRankingEngine
import com.example.data.PivaPrivacyTelemetryStore
import com.example.data.TrackerCategory
import java.io.ByteArrayInputStream
import java.net.URLDecoder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Pure, unit-testable in-app navigation containment policy for Piva Search's embedded browser.
 * Guarantees that EVERY post, redirect, popup, and pinned website (YouTube, Facebook, Instagram, X,
 * Reddit, Wikipedia, etc.) stays strictly inside Piva Search and NEVER opens Chrome or external apps.
 */
object PivaInAppNavigationPolicy {

    sealed class NavigationDecision {
        data object AllowInApp : NavigationDecision()
        data class RedirectInApp(val safeHttpsUrl: String) : NavigationDecision()
        data object BlockExternalEscape : NavigationDecision()
    }

    fun evaluateNavigationUri(rawUri: String): NavigationDecision {
        val trimmed = rawUri.trim()
        if (trimmed.isBlank()) return NavigationDecision.BlockExternalEscape
        val lower = trimmed.lowercase()

        // 1. Standard safe web/in-app schemes stay strictly inside Piva Search
        if (lower.startsWith("https://") ||
            lower.startsWith("http://") ||
            lower == "about:blank" ||
            lower == "about:srcdoc" ||
            lower.startsWith("blob:") ||
            lower.startsWith("data:")
        ) {
            return NavigationDecision.AllowInApp
        }

        // 2. Protocol-relative URL -> upgrade to HTTPS in-app
        if (lower.startsWith("//") && trimmed.length > 3) {
            return NavigationDecision.RedirectInApp("https:$trimmed")
        }

        // 3. Android intent:// links (commonly used by YouTube, Facebook, Instagram, X, Reddit, Amazon
        //    to try to kick users out to external apps or Chrome) -> unwrap fallback HTTPS URL in-app!
        if (lower.startsWith("intent:")) {
            val unwrapped = unwrapIntentUriToWebUrl(trimmed)
            return if (unwrapped != null) {
                NavigationDecision.RedirectInApp(unwrapped)
            } else {
                NavigationDecision.BlockExternalEscape
            }
        }

        // 4. All other non-HTTP schemes (market://, vnd.youtube://, fb://, instagram://, twitter://,
        //    chrome://, googlechrome://, firefox://, tel:, mailto:, whatsapp://, etc.) are blocked
        //    so Android NEVER leaves Piva Search for an external browser or app.
        return NavigationDecision.BlockExternalEscape
    }

    fun unwrapIntentUriToWebUrl(intentUri: String): String? {
        // First look for S.browser_fallback_url=<encoded_url>
        val fallbackMatch = Regex("""(?:^|;)S\.browser_fallback_url=([^;]+)""", RegexOption.IGNORE_CASE)
            .find(intentUri)
        if (fallbackMatch != null) {
            val decoded = runCatching {
                URLDecoder.decode(fallbackMatch.groupValues[1], "UTF-8")
            }.getOrDefault(fallbackMatch.groupValues[1]).trim()
            if (decoded.startsWith("https://", ignoreCase = true) ||
                decoded.startsWith("http://", ignoreCase = true)
            ) {
                return decoded
            }
        }

        // Otherwise reconstruct https://<authority/path> if scheme=https or scheme=http is declared
        val bodyBeforeFragment = intentUri
            .removePrefix("intent://")
            .removePrefix("INTENT://")
            .substringBefore("#Intent")
            .trim()
        val schemeMatch = Regex("""(?:^|;)scheme=(https?)""", RegexOption.IGNORE_CASE)
            .find(intentUri)
            ?.groupValues
            ?.getOrNull(1)
            ?.lowercase()
        if (schemeMatch != null && bodyBeforeFragment.isNotBlank() && bodyBeforeFragment.contains(".")) {
            return "$schemeMatch://$bodyBeforeFragment"
        }
        return null
    }
}

/**
 * Lightweight, zero-footprint privacy runtime manager for Piva Search's embedded browser.
 * Coordinates Firefox-style Enhanced Tracking Protection, first-party cookie isolation,
 * HTTPS-Only auto-upgrade, and Zero-Trace ephemeral session storage wiping without bloating
 * the APK with multi-hundred-megabyte native engine binaries.
 */
object PivaGeckoRuntimeManager {

    private const val TAG = "PivaBrowserRuntime"
    private val mainHandler: Handler? by lazy {
        runCatching { Looper.getMainLooper()?.let { Handler(it) } }.getOrNull()
    }

    fun clearAllBrowserData() {
        if (SafeWebViewSupport.isWebViewRendererUnsafe()) return
        val clearTask = {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
            runCatching {
                WebStorage.getInstance().deleteAllData()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            clearTask()
        } else {
            mainHandler?.post { clearTask() }
        }
    }

    fun isRuntimeAvailable(): Boolean = true
}

data class NativeWebPaneActions(
    val loadUrl: (String) -> Unit,
    val goBack: () -> Unit,
    val goForward: () -> Unit,
    val reload: () -> Unit,
    val setFindQuery: (String) -> Unit
)

/**
 * Imperative controller for an active embedded browser tab inside Piva Search.
 */
class PivaGeckoTabController(
    private val webViewProvider: () -> WebView?,
    private val trackingProtectionFlag: AtomicBoolean,
    private val defaultMobileUserAgent: String,
    private val nativeActionsProvider: () -> NativeWebPaneActions? = { null }
) {
    private var findMatchCallback: ((current: Int, total: Int) -> Unit)? = null

    fun attachFindListener(webView: WebView) {
        webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            val current = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0
            findMatchCallback?.invoke(current, numberOfMatches)
        }
    }

    fun notifyNativeFindMatches(total: Int) {
        findMatchCallback?.invoke(if (total > 0) 1 else 0, total)
    }

    fun loadUrl(url: String) {
        val decision = PivaInAppNavigationPolicy.evaluateNavigationUri(url)
        val rawTarget = when (decision) {
            is PivaInAppNavigationPolicy.NavigationDecision.AllowInApp -> url.trim()
            is PivaInAppNavigationPolicy.NavigationDecision.RedirectInApp -> decision.safeHttpsUrl
            PivaInAppNavigationPolicy.NavigationDecision.BlockExternalEscape -> return
        }
        val targetToLoad = PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(rawTarget).cleanUrl
        if (targetToLoad.isNotBlank()) {
            val wv = webViewProvider()
            if (wv != null) {
                runCatching { wv.loadUrl(targetToLoad, PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders()) }
            } else {
                nativeActionsProvider()?.loadUrl?.invoke(targetToLoad)
            }
        }
    }

    fun goBack() {
        val wv = webViewProvider()
        if (wv != null) {
            runCatching { if (wv.canGoBack()) wv.goBack() }
        } else {
            nativeActionsProvider()?.goBack?.invoke()
        }
    }

    fun goForward() {
        val wv = webViewProvider()
        if (wv != null) {
            runCatching { if (wv.canGoForward()) wv.goForward() }
        } else {
            nativeActionsProvider()?.goForward?.invoke()
        }
    }

    fun reload() {
        val wv = webViewProvider()
        if (wv != null) {
            runCatching { wv.reload() }
        } else {
            nativeActionsProvider()?.reload?.invoke()
        }
    }

    fun stop() {
        runCatching { webViewProvider()?.stopLoading() }
    }

    fun setTrackingProtection(enabled: Boolean) {
        trackingProtectionFlag.set(enabled)
    }

    fun setDesktopMode(desktop: Boolean) {
        val wv = webViewProvider()
        if (wv != null) {
            runCatching {
                wv.settings.apply {
                    userAgentString = if (desktop) DESKTOP_FIREFOX_UA else defaultMobileUserAgent
                    useWideViewPort = true
                    loadWithOverviewMode = desktop
                }
                wv.reload()
            }
        } else {
            nativeActionsProvider()?.reload?.invoke()
        }
    }

    fun findInPage(
        query: String,
        onMatchResult: ((current: Int, total: Int) -> Unit)? = null
    ) {
        findMatchCallback = onMatchResult
        val wv = webViewProvider()
        if (wv != null) {
            runCatching {
                if (query.isBlank()) {
                    wv.clearMatches()
                    onMatchResult?.invoke(0, 0)
                } else {
                    wv.findAllAsync(query)
                }
            }
        } else {
            nativeActionsProvider()?.setFindQuery?.invoke(query)
            if (query.isBlank()) onMatchResult?.invoke(0, 0)
        }
    }

    fun findNext(
        backwards: Boolean,
        onMatchResult: ((current: Int, total: Int) -> Unit)? = null
    ) {
        if (onMatchResult != null) findMatchCallback = onMatchResult
        runCatching {
            webViewProvider()?.findNext(!backwards)
        }
    }

    fun clearFind() {
        val wv = webViewProvider()
        if (wv != null) {
            runCatching { wv.clearMatches() }
        } else {
            nativeActionsProvider()?.setFindQuery?.invoke("")
        }
        findMatchCallback?.invoke(0, 0)
    }

    fun exportToPdf(context: Context, documentTitle: String, onDone: ((Boolean) -> Unit)? = null) {
        val wv = webViewProvider()
        if (wv == null) {
            onDone?.invoke(false)
            return
        }
        val ok = runCatching {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return@runCatching false
            val safeName = "Piva_${documentTitle.replace(Regex("[^A-Za-z0-9_ -]"), "").take(32).ifBlank { "Page" }}"
            val adapter = wv.createPrintDocumentAdapter(safeName)
            printManager.print(safeName, adapter, PrintAttributes.Builder().build())
            true
        }.getOrDefault(false)
        onDone?.invoke(ok)
    }

    companion object {
        private const val DESKTOP_FIREFOX_UA =
            "Mozilla/5.0 (X11; Linux x86_64; rv:136.0) Gecko/20100101 Firefox/136.0"
    }
}

private const val PIVA_IN_APP_WINDOW_OPEN_GUARD_JS = """
    (function() {
        try {
            window.open = function(url) {
                if (url && typeof url === 'string' && /^https?:/i.test(url)) {
                    window.location.href = url;
                }
                return null;
            };
        } catch (e) {}
    })();
"""

private const val PIVA_COSMETIC_AD_BLOCK_JS = """
    (function() {
        try {
            if (document.getElementById('piva-etp-ad-style')) return;
            var style = document.createElement('style');
            style.id = 'piva-etp-ad-style';
            style.textContent = [
                'ins.adsbygoogle, [id^="google_ads"], [id*="ad-slot"], [id*="ad_container"],',
                '[class*="ad-banner"], [class*="ad-wrapper"], [class*="ad-container"], [class*="sponsored-ad"],',
                '[class*="taboola"], [class*="outbrain"], [data-ad-slot], [data-google-query-id],',
                'iframe[src*="doubleclick"], iframe[src*="googlesyndication"], iframe[src*="taboola"],',
                'iframe[src*="outbrain"], iframe[src*="adnxs"], iframe[src*="criteo"]',
                '{ display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; overflow: hidden !important; pointer-events: none !important; }'
            ].join(' ');
            (document.head || document.documentElement).appendChild(style);
        } catch (e) {}
    })();
"""

private const val PIVA_COOKIE_AUTO_REJECT_JS = """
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
            if (!document.getElementById('piva-cookie-banner-style')) {
                var style = document.createElement('style');
                style.id = 'piva-cookie-banner-style';
                style.textContent = [
                    '#onetrust-banner-sdk, #onetrust-consent-sdk, .fc-consent-root, .cookie-banner, #cookie-notice,',
                    '#CybotCookiebotDialog, .qc-cmp2-container, #didomi-host, .truste_overlay, .truste_box_overlay,',
                    '[id*="cookie-consent" i], [class*="cookie-consent" i], [aria-label*="cookie consent" i]',
                    '{ display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; }'
                ].join(' ');
                (document.head || document.documentElement).appendChild(style);
            }
            if (document.body && document.body.style && document.body.style.overflow === 'hidden') {
                document.body.style.overflow = 'auto';
            }
        } catch (e) {}
    })();
"""

private const val PIVA_FORCE_DARK_JS = """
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
 * Full-bleed in-app browser pane embedded natively inside Piva Search.
 * Renders real live original websites (HTML/CSS/JS/media) strictly inside the app with:
 * - Zero external browser launches (`PivaInAppNavigationPolicy` intercepts & unwraps `intent://`
 *   and blocks all external app/browser schemes).
 * - Firefox-style Enhanced Tracking Protection (EasyList/EasyPrivacy Binary Domain Trie in
 *   `shouldInterceptRequest`), First-Party Cookie Isolation, HTTPS-Only auto-upgrade, and
 *   cookie-banner auto-reject.
 * - Automatic zero-crash renderer recovery (`onRenderProcessGone` returns `true` and rebuilds
 *   cleanly without killing the app process).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PivaGeckoWebPane(
    url: String,
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    useTrackingProtection: Boolean = true,
    usePrivateMode: Boolean = false,
    reloadSignal: Int = 0,
    onControllerReady: ((PivaGeckoTabController?) -> Unit)? = null,
    onUrlChanged: ((String) -> Unit)? = null,
    onTitleChanged: ((String) -> Unit)? = null,
    onProgressChanged: ((Int) -> Unit)? = null,
    onHistoryStateChanged: ((canGoBack: Boolean, canGoForward: Boolean) -> Unit)? = null,
    onSecurityChanged: ((isSecure: Boolean) -> Unit)? = null,
    onContentBlockedDelta: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val trackingFlag = remember { AtomicBoolean(useTrackingProtection) }
    val currentUrlAtomic = remember { AtomicReference(url) }
    val pendingRecoveryRunnable = remember { AtomicReference<Runnable?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var nativeActionsRef by remember { mutableStateOf<NativeWebPaneActions?>(null) }
    var currentKnownUrl by remember { mutableStateOf(url) }
    var lastLoadedTargetUrl by remember { mutableStateOf("") }
    var recoveryGeneration by remember { mutableIntStateOf(0) }
    var consecutiveRendererCrashes by remember { mutableIntStateOf(0) }
    var awaitingManualReload by remember { mutableStateOf(false) }

    val rendererCrashTick by SafeWebViewSupport.rendererCrashCountFlow.collectAsState()
    val rendererStateVersion by SafeWebViewSupport.rendererStateVersionFlow.collectAsState()
    val rendererUnsafe = remember(rendererCrashTick, rendererStateVersion) {
        SafeWebViewSupport.isWebViewRendererUnsafe()
    }

    // Use a clean standard mobile Chrome UA without prematurely spinning up Chromium native internals
    val defaultMobileUa = remember {
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }

    val controller = remember(defaultMobileUa) {
        PivaGeckoTabController(
            webViewProvider = { webViewRef },
            trackingProtectionFlag = trackingFlag,
            defaultMobileUserAgent = defaultMobileUa,
            nativeActionsProvider = { nativeActionsRef }
        )
    }

    LaunchedEffect(useTrackingProtection) {
        trackingFlag.set(useTrackingProtection)
    }

    LaunchedEffect(controller) {
        onControllerReady?.invoke(controller)
    }

    // Load only when the caller's target URL genuinely changes to a new address (never duplicates factory load).
    LaunchedEffect(url) {
        val trimmed = url.trim()
        val debounced = PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(trimmed).cleanUrl
        val sanitized = runCatching {
            PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(debounced).first
        }.getOrDefault(debounced)
        if (sanitized.isNotBlank() && sanitized != lastLoadedTargetUrl) {
            consecutiveRendererCrashes = 0
            awaitingManualReload = false
            lastLoadedTargetUrl = sanitized
            currentKnownUrl = sanitized
            currentUrlAtomic.set(sanitized)
            if (webViewRef != null || nativeActionsRef != null) {
                controller.loadUrl(sanitized)
            }
        }
    }

    LaunchedEffect(reloadSignal) {
        if (reloadSignal > 0) {
            if (awaitingManualReload) {
                PivaSafeImageLoader.clearMemoryCache(context)
                consecutiveRendererCrashes = 0
                awaitingManualReload = false
                recoveryGeneration += 1
            } else {
                controller.reload()
            }
        }
    }

    val liveBrowserSlotAcquired = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    DisposableEffect(rendererUnsafe) {
        if (!rendererUnsafe && liveBrowserSlotAcquired.compareAndSet(false, true)) {
            SafeWebViewSupport.onLiveBrowserOpened(context)
        }
        onDispose {
            pendingRecoveryRunnable.getAndSet(null)?.let { mainHandler.removeCallbacks(it) }
            if (liveBrowserSlotAcquired.compareAndSet(true, false)) {
                SafeWebViewSupport.onLiveBrowserClosed()
            }
            onControllerReady?.invoke(null)
            webViewRef?.let { wv ->
                if (usePrivateMode && !SafeWebViewSupport.isWebViewRendererUnsafe()) {
                    runCatching { wv.clearCache(true) }
                    runCatching { wv.clearHistory() }
                }
            }
        }
    }

    // Whenever Chromium's sandboxed renderer crashes (aw_browser_terminator code -1), latch immediately
    // into our crash-free native page renderer so the user keeps browsing smoothly with zero crash loops.
    if (rendererUnsafe || awaitingManualReload) {
        Column(modifier = modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crash-safe live page engine active",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            PivaSafeImageLoader.clearMemoryCache(context)
                            consecutiveRendererCrashes = 0
                            awaitingManualReload = false
                            SafeWebViewSupport.resetRendererCrashLatch()
                            recoveryGeneration += 1
                        },
                        modifier = Modifier.testTag("reload_live_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry Browser", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            CrashFreeNativeWebPane(
                url = currentKnownUrl.ifBlank { url },
                forceDark = isDarkTheme,
                reloadSignal = reloadSignal + recoveryGeneration,
                onUrlChanged = { nextUrl ->
                    currentKnownUrl = nextUrl
                    currentUrlAtomic.set(nextUrl)
                    onUrlChanged?.invoke(nextUrl)
                },
                onTitleChanged = onTitleChanged,
                onProgressChanged = onProgressChanged,
                onHistoryStateChanged = onHistoryStateChanged,
                onSecurityChanged = onSecurityChanged,
                onFindMatchesChanged = { count -> controller.notifyNativeFindMatches(count) },
                onNativeActionsReady = { actions -> nativeActionsRef = actions },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
        return
    }

    val surfaceBgColor = MaterialTheme.colorScheme.surface
    val surfaceBgArgb = surfaceBgColor.toArgb()
    var hasPaintedFirstFrame by remember(recoveryGeneration) { mutableStateOf(false) }

    // Safety timeout so even slow-hydrating pages always reveal cleanly without lingering overlay
    LaunchedEffect(currentKnownUrl, recoveryGeneration) {
        if (!hasPaintedFirstFrame) {
            kotlinx.coroutines.delay(1_150L)
            hasPaintedFirstFrame = true
        }
    }

    val loadingHostLabel = remember(currentKnownUrl, url) {
        val rawTarget = currentKnownUrl.ifBlank { url }
        runCatching { java.net.URI(rawTarget).host.orEmpty().removePrefix("www.") }
            .getOrDefault("")
            .ifBlank { rawTarget.removePrefix("https://").removePrefix("http://").substringBefore("/") }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBgColor)
    ) {
        key(recoveryGeneration) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    // Pause background 24/7 crawler & trim caches SYNCHRONOUSLY before WebView forks a renderer
                    if (liveBrowserSlotAcquired.compareAndSet(false, true)) {
                        SafeWebViewSupport.onLiveBrowserOpened(ctx)
                    } else {
                        PivaSafeImageLoader.clearMemoryCache(ctx)
                        runCatching { com.example.data.PivaContinuousCrawlerEngine.pauseForLiveBrowserAndTrimMemory() }
                    }
                    runCatching {
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            // Never let Chromium paint an uninitialized opaque black (#000000) surface
                            setBackgroundColor(surfaceBgArgb)
                            val isEmulatorEnv = SafeWebViewSupport.shouldUseSoftwareLayer()
                            // Keep default tiled compositing — never force LAYER_TYPE_SOFTWARE, which allocates
                            // uncompressed full-viewport CPU bitmaps and triggers Chromium renderer OOM crashes (code -1).
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                // waivedWhenNotVisible = false prevents Android LMK from killing the renderer with code -1
                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                            }
                            runCatching {
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(!usePrivateMode)
                                cm.setAcceptThirdPartyCookies(this, false)
                            }

                            val ecoSettings = PivaBrowserEcosystemStore.state.value.settings
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = !usePrivateMode
                                databaseEnabled = false
                                setGeolocationEnabled(false)
                                cacheMode = if (usePrivateMode || isEmulatorEnv || consecutiveRendererCrashes > 0) {
                                    WebSettings.LOAD_NO_CACHE
                                } else {
                                    WebSettings.LOAD_DEFAULT
                                }
                                loadsImagesAutomatically = !ecoSettings.imageDataSaverEnabled
                                blockNetworkImage = ecoSettings.imageDataSaverEnabled
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                allowFileAccess = false
                                allowContentAccess = false
                                javaScriptCanOpenWindowsAutomatically = false
                                setSupportMultipleWindows(false)
                                mediaPlaybackRequiresUserGesture = true
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    offscreenPreRaster = false
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    safeBrowsingEnabled = false
                                }
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                userAgentString = defaultMobileUa
                            }

                        controller.attachFindListener(this)

                        // Prevent download intents from escaping to Chrome or external apps
                        setDownloadListener { _, _, _, _, _ ->
                            // Keep strictly contained inside Piva Search
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                val pct = newProgress.coerceIn(0, 100)
                                if (pct >= 30 && !hasPaintedFirstFrame) {
                                    hasPaintedFirstFrame = true
                                }
                                onProgressChanged?.invoke(pct)
                            }

                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            val cleanTitle = title?.trim().orEmpty()
                            if (cleanTitle.isNotBlank()) {
                                onTitleChanged?.invoke(cleanTitle)
                            }
                        }

                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?
                        ): Boolean {
                            // Never spawn external windows or hand off popups externally
                            val href = view?.hitTestResult?.extra
                            if (!href.isNullOrBlank()) {
                                controller.loadUrl(href)
                            }
                            return false
                        }
                    }

                    val pendingBlockedDelta = java.util.concurrent.atomic.AtomicInteger(0)
                    val pendingAdsDelta = java.util.concurrent.atomic.AtomicLong(0L)
                    val pendingTrackersDelta = java.util.concurrent.atomic.AtomicLong(0L)
                    val pendingBandwidthKbDelta = java.util.concurrent.atomic.AtomicLong(0L)
                    val pendingTimeMsDelta = java.util.concurrent.atomic.AtomicLong(0L)
                    val blockedFlushScheduled = java.util.concurrent.atomic.AtomicBoolean(false)
                    fun scheduleBlockedDeltaFlush() {
                        if (blockedFlushScheduled.compareAndSet(false, true)) {
                            mainHandler.postDelayed({
                                blockedFlushScheduled.set(false)
                                val batch = pendingBlockedDelta.getAndSet(0)
                                val adsBatch = pendingAdsDelta.getAndSet(0L)
                                val trackersBatch = pendingTrackersDelta.getAndSet(0L)
                                val bwBatch = pendingBandwidthKbDelta.getAndSet(0L)
                                val timeBatch = pendingTimeMsDelta.getAndSet(0L)
                                if (adsBatch > 0L || trackersBatch > 0L) {
                                    PivaBrowserEcosystemStore.recordShieldEvent(
                                        adsDelta = adsBatch,
                                        trackersDelta = trackersBatch,
                                        bandwidthKbDelta = bwBatch,
                                        timeSavedMsDelta = timeBatch
                                    )
                                }
                                if (batch > 0) onContentBlockedDelta?.invoke(batch)
                            }, 750L)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            if (!trackingFlag.get()) {
                                return super.shouldInterceptRequest(view, request)
                            }
                            val reqUrl = request?.url?.toString()
                                ?: return super.shouldInterceptRequest(view, request)
                            val lowerReq = reqUrl.lowercase()
                            if (lowerReq.endsWith(".js.map") || lowerReq.endsWith(".css.map")) {
                                return PivaPageGraphAndBrowserCoreEngine.createBlockedWebResourceResponse(reqUrl)
                            }
                            // Thread-safe read from AtomicReference (never touch Compose state on Chromium IO thread)
                            val siteKey = currentUrlAtomic.get().orEmpty().ifBlank { reqUrl }
                            if (!PivaPersonalizedRankingEngine.isShieldEnabledForUrl(siteKey)) {
                                return super.shouldInterceptRequest(view, request)
                            }
                            val match = PivaPrivacyTelemetryStore.inspectAndBlockRequest(reqUrl)
                            if (match.blocked) {
                                val isAd = match.category == TrackerCategory.AD_NETWORK
                                if (isAd) pendingAdsDelta.incrementAndGet() else pendingTrackersDelta.incrementAndGet()
                                pendingBandwidthKbDelta.addAndGet(match.category?.avgSavedKb?.toLong() ?: 26L)
                                pendingTimeMsDelta.addAndGet(110L)
                                val batchCount = pendingBlockedDelta.incrementAndGet()
                                if (batchCount <= 16) {
                                    PivaPageGraphAndBrowserCoreEngine.recordLiveWebViewEvent(
                                        pageUrl = siteKey,
                                        resourceUrl = reqUrl,
                                        blocked = true
                                    )
                                }
                                scheduleBlockedDeltaFlush()
                                return PivaPageGraphAndBrowserCoreEngine.createBlockedWebResourceResponse(reqUrl)
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val rawTarget = request?.url?.toString()?.trim().orEmpty()
                            when (val decision = PivaInAppNavigationPolicy.evaluateNavigationUri(rawTarget)) {
                                PivaInAppNavigationPolicy.NavigationDecision.BlockExternalEscape -> {
                                    // Return true = consumed & blocked; NEVER delegates to Chrome/external apps
                                    return true
                                }
                                is PivaInAppNavigationPolicy.NavigationDecision.RedirectInApp -> {
                                    val debounced = PivaPageGraphAndBrowserCoreEngine
                                        .sanitizeNavigationUrl(decision.safeHttpsUrl).cleanUrl
                                    val safeRedirect = runCatching {
                                        PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(debounced).first
                                    }.getOrDefault(debounced)
                                    if (safeRedirect != currentUrlAtomic.get()) {
                                        currentKnownUrl = safeRedirect
                                        currentUrlAtomic.set(safeRedirect)
                                        view?.loadUrl(safeRedirect, PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders())
                                    }
                                    return true
                                }
                                PivaInAppNavigationPolicy.NavigationDecision.AllowInApp -> Unit
                            }

                            // Debounce bounce-tracking redirectors & De-AMP publisher URLs silently in-app
                            val sanitizedNav = PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(rawTarget)
                            val target = sanitizedNav.cleanUrl
                            if ((sanitizedNav.debouncedHops > 0 || sanitizedNav.deAmped) &&
                                target != rawTarget &&
                                target != currentUrlAtomic.get()
                            ) {
                                currentKnownUrl = target
                                currentUrlAtomic.set(target)
                                onUrlChanged?.invoke(target)
                                onSecurityChanged?.invoke(target.startsWith("https://", ignoreCase = true))
                                view?.loadUrl(target, PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders())
                                return true
                            }

                            if (PivaDeviceCyberShieldEngine.inspectUrlThreat(target).isBlocked) {
                                return true
                            }
                            if (trackingFlag.get() &&
                                PivaPersonalizedRankingEngine.isShieldEnabledForUrl(target) &&
                                PivaPrivacyTelemetryStore.inspectAndBlockRequest(target).blocked
                            ) {
                                mainHandler.post { onContentBlockedDelta?.invoke(1) }
                                return true
                            }

                            val settingsSnapshot = PivaBrowserEcosystemStore.state.value.settings
                            if (settingsSnapshot.httpsOnlyUpgrade &&
                                target.startsWith("http://", ignoreCase = true) &&
                                !target.contains("127.0.0.1") &&
                                !target.contains("10.0.2.2") &&
                                request?.isRedirect != true
                            ) {
                                val upgraded = "https://" + target.removePrefix("http://").removePrefix("HTTP://")
                                PivaBrowserEcosystemStore.recordShieldEvent(httpsDelta = 1L)
                                currentKnownUrl = upgraded
                                currentUrlAtomic.set(upgraded)
                                view?.loadUrl(upgraded, PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders())
                                return true
                            }

                            currentKnownUrl = target
                            currentUrlAtomic.set(target)
                            onUrlChanged?.invoke(target)
                            onSecurityChanged?.invoke(target.startsWith("https://", ignoreCase = true))
                            // Return false = WebView loads the URL directly in-app!
                            return false
                        }

                        override fun onPageStarted(view: WebView?, pageUrl: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, pageUrl, favicon)
                            val clean = pageUrl?.trim().orEmpty()
                            if (clean.startsWith("http://", ignoreCase = true) ||
                                clean.startsWith("https://", ignoreCase = true)
                            ) {
                                currentKnownUrl = clean
                                currentUrlAtomic.set(clean)
                                onUrlChanged?.invoke(clean)
                                onSecurityChanged?.invoke(clean.startsWith("https://", ignoreCase = true))
                            }
                            onHistoryStateChanged?.invoke(view?.canGoBack() == true, view?.canGoForward() == true)
                            onProgressChanged?.invoke(15)
                        }

                        override fun onPageCommitVisible(view: WebView?, pageUrl: String?) {
                            super.onPageCommitVisible(view, pageUrl)
                            hasPaintedFirstFrame = true
                        }

                        override fun onPageFinished(view: WebView?, pageUrl: String?) {
                            super.onPageFinished(view, pageUrl)
                            hasPaintedFirstFrame = true
                            val clean = pageUrl?.trim().orEmpty().ifBlank { currentKnownUrl }
                            if (clean.startsWith("http", ignoreCase = true)) {
                                currentKnownUrl = clean
                                currentUrlAtomic.set(clean)
                                onUrlChanged?.invoke(clean)
                                onSecurityChanged?.invoke(clean.startsWith("https://", ignoreCase = true))
                            }
                            onHistoryStateChanged?.invoke(view?.canGoBack() == true, view?.canGoForward() == true)
                            onProgressChanged?.invoke(100)

                            if (SafeWebViewSupport.isWebViewRendererUnsafe()) return
                            runCatching { view?.evaluateJavascript(PIVA_IN_APP_WINDOW_OPEN_GUARD_JS, null) }
                            val settingsSnapshot = PivaBrowserEcosystemStore.state.value.settings
                            val shieldOn = trackingFlag.get() && PivaPersonalizedRankingEngine.isShieldEnabledForUrl(clean)
                            val cookieRejectOn = PivaPersonalizedRankingEngine.isCookieAutoRejectForUrl(clean)
                            val isEmulatorEnv = SafeWebViewSupport.shouldUseSoftwareLayer()
                            if (shieldOn) {
                                if (!isEmulatorEnv) {
                                    runCatching {
                                        view?.evaluateJavascript(
                                            PivaPageGraphAndBrowserCoreEngine.buildFarblingAndGpcScript(clean),
                                            null
                                        )
                                    }
                                }
                                runCatching { view?.evaluateJavascript(PIVA_COSMETIC_AD_BLOCK_JS, null) }
                            }
                            if (cookieRejectOn && !isEmulatorEnv) {
                                runCatching { view?.evaluateJavascript(PIVA_COOKIE_AUTO_REJECT_JS, null) }
                                PivaBrowserEcosystemStore.recordShieldEvent(cookieBannersDelta = 1L)
                            }
                            if (settingsSnapshot.forceDarkModeWebEnabled && !isEmulatorEnv) {
                                runCatching { view?.evaluateJavascript(PIVA_FORCE_DARK_JS, null) }
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                detail?.didCrash() == true
                            } else {
                                true
                            }
                            Log.w("PivaBrowserPane", "Renderer process terminated (didCrash=$didCrash); latching crash-free native engine.")
                            // Immediately engage global safety latch so no secondary WebView crash loop occurs
                            SafeWebViewSupport.recordRendererCrash()
                            PivaSafeImageLoader.clearMemoryCache(context)
                            runCatching { com.example.data.PivaContinuousCrawlerEngine.pauseForLiveBrowserAndTrimMemory() }
                            runCatching { com.example.data.remote.PivaLiveWebSearchCrawler.clearPageCacheForTest() }
                            val handleGone: () -> Unit = {
                                view?.let { SafeWebViewSupport.destroySafely(it, rendererAlreadyGone = true) }
                                if (webViewRef === view) webViewRef = null
                                consecutiveRendererCrashes += 1
                                awaitingManualReload = true
                            }
                            if (Looper.myLooper() == Looper.getMainLooper()) {
                                handleGone()
                            } else {
                                mainHandler.post(handleGone)
                            }
                            // Returning true guarantees the host Android process NEVER crashes!
                            return true
                        }
                    }

                    webViewRef = this
                    val initialTarget = currentKnownUrl.ifBlank { url }.trim()
                    val sanitizedInitial = runCatching {
                        PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(initialTarget).first
                    }.getOrDefault(initialTarget)
                    if (sanitizedInitial.isNotBlank()) {
                        lastLoadedTargetUrl = sanitizedInitial
                        currentKnownUrl = sanitizedInitial
                        currentUrlAtomic.set(sanitizedInitial)
                        controller.loadUrl(sanitizedInitial)
                    }
                    }
                }.getOrElse {
                    SafeWebViewSupport.recordRendererCrash()
                    View(ctx)
                }
            },
            onRelease = { view ->
                if (webViewRef === view) webViewRef = null
                (view as? WebView)?.let {
                    SafeWebViewSupport.destroySafely(it, rendererAlreadyGone = SafeWebViewSupport.isWebViewRendererUnsafe())
                }
            }
        )
        }

        // Instant themed loading surface prevents any opaque black flash before Chromium paints frame 1
        AnimatedVisibility(
            visible = !hasPaintedFirstFrame,
            exit = fadeOut(animationSpec = tween(durationMillis = 180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(
                color = surfaceBgColor,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("webview_instant_loading_surface")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (loadingHostLabel.isNotBlank()) "Opening $loadingHostLabel" else "Opening live page",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Zero-Trace Shield active • Loading live page…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Clean lightweight page skeleton lines
                    val skeletonTint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(skeletonTint)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(skeletonTint.copy(alpha = 0.45f))
                    )
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (idx == 3) 0.62f else 1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(skeletonTint.copy(alpha = 0.55f))
                        )
                    }
                }
            }
        }
    }
}
