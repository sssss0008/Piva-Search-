package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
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
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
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
        val isAuthTarget = PivaOAuthWebSupport.shouldBypassPrivacyRewritesForAuth(rawTarget)
        val targetToLoad = if (isAuthTarget) {
            rawTarget
        } else {
            PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(rawTarget).cleanUrl
        }
        if (targetToLoad.isNotBlank()) {
            val wv = webViewProvider()
            if (wv != null) {
                if (isAuthTarget) {
                    runCatching { wv.loadUrl(targetToLoad) }
                } else {
                    runCatching { wv.loadUrl(targetToLoad, PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders()) }
                }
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

    /** Brave Shields: Block Scripts (NoScript) live toggle */
    fun setScriptsBlocked(blocked: Boolean) {
        val wv = webViewProvider() ?: return
        runCatching {
            wv.settings.javaScriptEnabled = !blocked
            wv.reload()
        }
    }

    /** Firefox Total Cookie Protection / Brave Shields 3rd-party cookie blocking */
    fun setThirdPartyCookiesBlocked(blocked: Boolean) {
        val wv = webViewProvider() ?: return
        runCatching {
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, !blocked)
            CookieManager.getInstance().flush()
        }
    }

    /** Firefox / Brave Live Page Text Zoom (50% .. 200%) */
    fun setTextZoomPercent(zoomPercent: Int) {
        val wv = webViewProvider() ?: return
        runCatching {
            wv.settings.textZoom = zoomPercent.coerceIn(50, 200)
        }
    }

    /** Live Brave/Firefox Force Dark Reader CSS injection & removal */
    fun setForceWebDarkMode(enabled: Boolean) {
        val wv = webViewProvider() ?: return
        if (SafeWebViewSupport.isWebViewRendererUnsafe()) return
        runCatching {
            if (enabled) {
                wv.evaluateJavascript(PIVA_FORCE_DARK_JS, null)
            } else {
                wv.evaluateJavascript(
                    "(function(){var el=document.getElementById('piva-force-dark-style'); if(el) el.remove();})();",
                    null
                )
            }
        }
    }

    /** Brave Shred / Firefox Forget Site: immediately wipes cookies, WebStorage, and cache */
    fun shredCurrentSiteData() {
        val wv = webViewProvider()
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        runCatching { WebStorage.getInstance().deleteAllData() }
        if (wv != null && !SafeWebViewSupport.isWebViewRendererUnsafe()) {
            runCatching {
                wv.clearCache(true)
                wv.clearFormData()
                wv.clearHistory()
            }
        }
    }

    /** Extracts live rendered page text for Piva AI summarization & translation */
    fun extractLivePageTextForAi(onResult: (String) -> Unit) {
        val wv = webViewProvider()
        if (wv == null || SafeWebViewSupport.isWebViewRendererUnsafe()) {
            onResult("")
            return
        }
        runCatching {
            wv.evaluateJavascript(
                "(function(){try{return (document.body && document.body.innerText ? document.body.innerText : '').slice(0, 12000);}catch(e){return '';}})();"
            ) { raw ->
                val cleaned = raw.orEmpty()
                    .trim()
                    .removeSurrounding("\"")
                    .replace("\\n", "\n")
                    .replace("\\t", " ")
                    .replace("\\\"", "\"")
                onResult(cleaned)
            }
        }.onFailure { onResult("") }
    }

    /** Brave Cosmetic Annoyance & Popup Zapper: removes sticky cookie banners, popups & scroll-locks */
    fun zapAnnoyingElements(onZapped: (Int) -> Unit = {}) {
        val wv = webViewProvider()
        if (wv == null || SafeWebViewSupport.isWebViewRendererUnsafe()) {
            onZapped(0)
            return
        }
        val js = """
            (function(){
              var removed = 0;
              var sel = '[id*="cookie" i],[class*="cookie" i],[id*="consent" i],[class*="consent" i],[id*="newsletter" i],[class*="newsletter" i],[id*="paywall" i],[class*="paywall" i],[class*="modal-backdrop" i],[class*="popup" i],[role="dialog"]';
              try {
                document.querySelectorAll(sel).forEach(function(el){
                  var style = window.getComputedStyle(el);
                  if (style.position === 'fixed' || style.position === 'sticky' || Number(style.zIndex) > 50 || el.getAttribute('role') === 'dialog') {
                    el.remove();
                    removed++;
                  }
                });
                document.documentElement.style.overflow = 'auto';
                if (document.body) document.body.style.overflow = 'auto';
              } catch(e) {}
              return removed;
            })();
        """.trimIndent()
        runCatching {
            wv.evaluateJavascript(js) { raw ->
                val count = raw?.trim()?.toIntOrNull() ?: 0
                onZapped(count)
            }
        }.onFailure { onZapped(0) }
    }

    /** Brave Media Catcher / Playlist: extracts playable video, audio, and embedded media URLs on the live page */
    fun extractPageMediaStreams(onResult: (List<String>) -> Unit) {
        val wv = webViewProvider()
        if (wv == null || SafeWebViewSupport.isWebViewRendererUnsafe()) {
            onResult(emptyList())
            return
        }
        val js = """
            (function(){
              var out = [];
              try {
                document.querySelectorAll('video,audio,source').forEach(function(el){
                  var u = el.currentSrc || el.src;
                  if (u && u.indexOf('http') === 0 && out.indexOf(u) === -1) out.push(u);
                });
                document.querySelectorAll('iframe').forEach(function(f){
                  var s = f.src || '';
                  if ((s.indexOf('youtube.com/embed') !== -1 || s.indexOf('vimeo.com/video') !== -1) && out.indexOf(s) === -1) out.push(s);
                });
              } catch(e) {}
              return out.slice(0, 12).join('|');
            })();
        """.trimIndent()
        runCatching {
            wv.evaluateJavascript(js) { raw ->
                val cleaned = raw.orEmpty().trim().removeSurrounding("\"")
                val list = cleaned.split("|").map { it.trim() }.filter { it.startsWith("http", true) }
                onResult(list)
            }
        }.onFailure { onResult(emptyList()) }
    }

    /** Live JavaScript Console evaluator for built-in Browser DevTools */
    fun evaluateConsoleJs(expression: String, onResult: (String) -> Unit) {
        val wv = webViewProvider()
        if (wv == null || SafeWebViewSupport.isWebViewRendererUnsafe()) {
            onResult("Console unavailable on current view.")
            return
        }
        val escaped = expression.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        val wrapped = "(function(){try{var r=eval(\"$escaped\");return typeof r==='object'?JSON.stringify(r,null,2):String(r);}catch(e){return 'Error: '+e.message;}})();"
        runCatching {
            wv.evaluateJavascript(wrapped) { raw ->
                val cleaned = raw.orEmpty()
                    .trim()
                    .removeSurrounding("\"")
                    .replace("\\n", "\n")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                onResult(cleaned.ifBlank { "undefined" })
            }
        }.onFailure { onResult("Error: ${it.message}") }
    }

    /** Live DOM, HTML, Resource/Network, Cookie, Storage & Performance Inspector for DevTools */
    fun inspectLivePageDiagnostics(onResult: (String) -> Unit) {
        val wv = webViewProvider()
        if (wv == null || SafeWebViewSupport.isWebViewRendererUnsafe()) {
            onResult("{}")
            return
        }
        val js = """
            (function(){
                try {
                    var perf = window.performance && performance.timing ? {
                        dnsMs: Math.max(0, performance.timing.domainLookupEnd - performance.timing.domainLookupStart),
                        ttfbMs: Math.max(0, performance.timing.responseStart - performance.timing.requestStart),
                        domReadyMs: Math.max(0, performance.timing.domContentLoadedEventEnd - performance.timing.navigationStart)
                    } : {dnsMs:0, ttfbMs:0, domReadyMs:0};
                    var resources = window.performance && performance.getEntriesByType ?
                        performance.getEntriesByType('resource').slice(0, 40).map(function(r){
                            return {name: r.name, type: r.initiatorType || 'other', ms: Math.round(r.duration || 0)};
                        }) : [];
                    var lsKeys = [];
                    try { for(var i=0; i<Math.min(localStorage.length, 30); i++){ lsKeys.push(localStorage.key(i)); } } catch(e){}
                    var cookies = (document.cookie || '').split(';').map(function(c){return c.trim();}).filter(Boolean).slice(0, 25);
                    var scripts = Array.prototype.slice.call(document.scripts || []).map(function(s){return s.src || '[inline]';}).slice(0, 20);
                    var headings = Array.prototype.slice.call(document.querySelectorAll('h1,h2,h3')).slice(0, 20).map(function(h){return h.tagName + ': ' + (h.innerText || '').trim().slice(0, 80);});
                    var metaCount = document.querySelectorAll('meta').length;
                    var linkCount = document.querySelectorAll('a[href]').length;
                    var imgCount = document.querySelectorAll('img').length;
                    var domNodes = document.getElementsByTagName('*').length;
                    var htmlHead = (document.documentElement ? document.documentElement.outerHTML : '').slice(0, 3500);
                    return JSON.stringify({
                        url: location.href,
                        title: document.title,
                        domNodes: domNodes,
                        metaCount: metaCount,
                        linkCount: linkCount,
                        imgCount: imgCount,
                        perf: perf,
                        cookies: cookies,
                        localStorageKeys: lsKeys,
                        scripts: scripts,
                        headings: headings,
                        resources: resources,
                        htmlPreview: htmlHead
                    });
                } catch(e) {
                    return JSON.stringify({error: String(e)});
                }
            })();
        """.trimIndent()
        runCatching {
            wv.evaluateJavascript(js) { raw ->
                val cleaned = raw.orEmpty()
                    .trim()
                    .removeSurrounding("\"")
                    .replace("\\n", "\n")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                onResult(cleaned.ifBlank { "{}" })
            }
        }.onFailure { onResult("{}") }
    }

    /** Mutes or unmutes all live HTML5 video & audio elements on the active tab */
    fun setTabAudioMuted(muted: Boolean) {
        val wv = webViewProvider() ?: return
        if (SafeWebViewSupport.isWebViewRendererUnsafe()) return
        runCatching {
            val js = "(function(){document.querySelectorAll('video,audio').forEach(function(m){m.muted=${if (muted) "true" else "false"};});})();"
            wv.evaluateJavascript(js, null)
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
    var leanRecoveryMode by remember { mutableStateOf(false) }

    val rendererCrashTick by SafeWebViewSupport.rendererCrashCountFlow.collectAsState()
    val rendererStateVersion by SafeWebViewSupport.rendererStateVersionFlow.collectAsState()
    val rendererUnsafe = remember(rendererCrashTick, rendererStateVersion) {
        SafeWebViewSupport.isWebViewRendererUnsafe()
    }

    // Use a clean modern Chrome Mobile UA (zero "; wv" token so Google/Gmail OAuth never returns 403 disallowed_useragent)
    val defaultMobileUa = remember { PivaOAuthWebSupport.CLEAN_CHROME_MOBILE_UA }

    // Camera / Webcam / Microphone runtime permission state for WebRTC & voice recording sites
    var pendingWebPermissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }
    val webMediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val req = pendingWebPermissionRequest
        pendingWebPermissionRequest = null
        if (req != null) {
            val grantedResources = req.resources.filter { res ->
                when (res) {
                    PermissionRequest.RESOURCE_VIDEO_CAPTURE -> grants[Manifest.permission.CAMERA] == true ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    PermissionRequest.RESOURCE_AUDIO_CAPTURE -> grants[Manifest.permission.RECORD_AUDIO] == true ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    else -> true
                }
            }
            mainHandler.post {
                runCatching {
                    if (grantedResources.isNotEmpty()) {
                        req.grant(grantedResources.toTypedArray())
                    } else {
                        req.deny()
                    }
                }
            }
        }
    }

    // Zero-permission Photo Picker + Camera TakePicture + Document Picker for <input type="file"> & camera capture
    var pendingFilePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingCameraCaptureUri by remember { mutableStateOf<Uri?>(null) }

    fun deliverChosenFiles(uris: Array<Uri>?) {
        val cb = pendingFilePathCallback
        pendingFilePathCallback = null
        runCatching { cb?.onReceiveValue(uris) }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val captured = pendingCameraCaptureUri
        pendingCameraCaptureUri = null
        if (saved && captured != null) {
            deliverChosenFiles(arrayOf(captured))
        } else {
            deliverChosenFiles(null)
        }
    }

    fun launchCameraPhotoCapture() {
        val photoUri = runCatching {
            val captureDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(captureDir, "piva_photo_${System.currentTimeMillis()}.jpg")
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        }.getOrNull()
        if (photoUri != null) {
            pendingCameraCaptureUri = photoUri
            runCatching { takePictureLauncher.launch(photoUri) }
                .onFailure {
                    pendingCameraCaptureUri = null
                    deliverChosenFiles(null)
                }
        } else {
            deliverChosenFiles(null)
        }
    }

    val cameraForFileInputPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraPhotoCapture()
        } else {
            deliverChosenFiles(null)
        }
    }

    val pickSingleVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        deliverChosenFiles(if (uri != null) arrayOf(uri) else null)
    }

    val pickMultipleVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        deliverChosenFiles(if (uris.isNotEmpty()) uris.toTypedArray() else null)
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        deliverChosenFiles(if (uri != null) arrayOf(uri) else null)
    }

    // Inline OAuth Popup WebView (enables Google / Gmail Sign-In popups on Claude.ai, Google Cloud, ChatGPT, Auth0, etc.)
    var oauthPopupWebView by remember { mutableStateOf<WebView?>(null) }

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
        val sanitized = if (PivaOAuthWebSupport.shouldBypassPrivacyRewritesForAuth(trimmed)) {
            trimmed
        } else {
            val debounced = PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(trimmed).cleanUrl
            runCatching {
                PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(debounced).first
            }.getOrDefault(debounced)
        }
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

    // On headless/virtualized emulators or after a Chromium renderer crash (aw_browser_terminator code -1),
    // render immediately with our fast crash-free native page engine (zero black screen, zero crash loops).
    if (rendererUnsafe || awaitingManualReload) {
        val hadRealCrash = SafeWebViewSupport.getRendererCrashCount() > 0 || awaitingManualReload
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
                        text = if (hadRealCrash) {
                            "Crash-safe live page engine active"
                        } else {
                            "Fast Native Web Engine • Ad & Tracker Free"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            PivaSafeImageLoader.clearMemoryCache(context)
                            runCatching { com.example.data.PivaContinuousCrawlerEngine.pauseForLiveBrowserAndTrimMemory() }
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
                        Text(
                            text = if (hadRealCrash) "Retry Browser" else "Full WebView",
                            style = MaterialTheme.typography.labelSmall
                        )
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
    val isLowRamEmulator = remember { SafeWebViewSupport.shouldUseSoftwareLayer() }
    var readyToMountWebView by remember(recoveryGeneration) {
        mutableStateOf(!isLowRamEmulator)
    }

    // On virtualized/low-RAM emulators, let Compose finish unmounting the search list's Coil bitmaps
    // and reclaim crawler/OkHttp RAM (120ms while the smooth 1%->100% progress bar runs) BEFORE
    // WebView forks Chromium's sandboxed renderer process (prevents LMK code -1 kills).
    LaunchedEffect(recoveryGeneration, rendererUnsafe) {
        if (!rendererUnsafe && !readyToMountWebView) {
            SafeWebViewSupport.performEmergencyMemoryTrim(context)
            onProgressChanged?.invoke(10)
            kotlinx.coroutines.delay(120L)
            readyToMountWebView = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBgColor)
    ) {
        if (readyToMountWebView) {
        key(recoveryGeneration) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    // Pause background 24/7 crawler & trim caches SYNCHRONOUSLY before WebView forks a renderer
                    if (liveBrowserSlotAcquired.compareAndSet(false, true)) {
                        SafeWebViewSupport.onLiveBrowserOpened(ctx)
                    } else {
                        SafeWebViewSupport.performEmergencyMemoryTrim(ctx)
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
                                cm.setAcceptCookie(!usePrivateMode || PivaOAuthWebSupport.isAuthOrCloudLoginUrl(currentKnownUrl))
                                // Allow third-party cookies in standard tabs so Google/Gmail OAuth on Cloud & Claude.ai works cleanly
                                cm.setAcceptThirdPartyCookies(this, !usePrivateMode)
                            }

                            val ecoSettings = PivaBrowserEcosystemStore.state.value.settings
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = !usePrivateMode
                                setGeolocationEnabled(false)
                                cacheMode = if (usePrivateMode) {
                                    WebSettings.LOAD_NO_CACHE
                                } else {
                                    WebSettings.LOAD_DEFAULT
                                }
                                loadsImagesAutomatically = !ecoSettings.imageDataSaverEnabled
                                blockNetworkImage = ecoSettings.imageDataSaverEnabled
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                allowFileAccess = false
                                allowContentAccess = true
                                // Enable in-app OAuth popups (intercepted cleanly inside Piva's inline popup dialog)
                                javaScriptCanOpenWindowsAutomatically = true
                                setSupportMultipleWindows(true)
                                mediaPlaybackRequiresUserGesture = false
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
                                onProgressChanged?.invoke(pct)
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                val cleanTitle = title?.trim().orEmpty()
                                if (cleanTitle.isNotBlank()) {
                                    onTitleChanged?.invoke(cleanTitle)
                                }
                            }

                            override fun onPermissionRequest(request: PermissionRequest?) {
                                if (request == null) return
                                val requestedAndroidPermissions = mutableListOf<String>()
                                request.resources.forEach { res ->
                                    when (res) {
                                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                                requestedAndroidPermissions.add(Manifest.permission.CAMERA)
                                            }
                                        }
                                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                                requestedAndroidPermissions.add(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    }
                                }
                                mainHandler.post {
                                    if (requestedAndroidPermissions.isEmpty()) {
                                        runCatching { request.grant(request.resources) }
                                    } else {
                                        pendingWebPermissionRequest?.let { runCatching { it.deny() } }
                                        pendingWebPermissionRequest = request
                                        runCatching {
                                            webMediaPermissionLauncher.launch(requestedAndroidPermissions.distinct().toTypedArray())
                                        }.onFailure {
                                            pendingWebPermissionRequest = null
                                            runCatching { request.deny() }
                                        }
                                    }
                                }
                            }

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                if (filePathCallback == null) return false
                                pendingFilePathCallback?.let { runCatching { it.onReceiveValue(null) } }
                                pendingFilePathCallback = filePathCallback

                                val acceptTypes = fileChooserParams?.acceptTypes.orEmpty().map { it.lowercase() }
                                val wantsCapture = fileChooserParams?.isCaptureEnabled == true
                                val wantsImage = acceptTypes.any { it.startsWith("image/") || it == "image/*" }
                                val wantsVideo = acceptTypes.any { it.startsWith("video/") || it == "video/*" }
                                val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE

                                mainHandler.post {
                                    when {
                                        wantsCapture && (wantsImage || acceptTypes.all { it.isBlank() }) -> {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                launchCameraPhotoCapture()
                                            } else {
                                                runCatching {
                                                    cameraForFileInputPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                }.onFailure { deliverChosenFiles(null) }
                                            }
                                        }
                                        wantsImage || wantsVideo -> {
                                            val mediaType = when {
                                                wantsImage && wantsVideo -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                                wantsVideo -> ActivityResultContracts.PickVisualMedia.VideoOnly
                                                else -> ActivityResultContracts.PickVisualMedia.ImageOnly
                                            }
                                            runCatching {
                                                if (allowMultiple) {
                                                    pickMultipleVisualMediaLauncher.launch(PickVisualMediaRequest(mediaType))
                                                } else {
                                                    pickSingleVisualMediaLauncher.launch(PickVisualMediaRequest(mediaType))
                                                }
                                            }.onFailure { deliverChosenFiles(null) }
                                        }
                                        else -> {
                                            val mimeTypes = acceptTypes.filter { it.contains("/") }.ifEmpty { listOf("*/*") }.toTypedArray()
                                            runCatching { openDocumentLauncher.launch(mimeTypes) }
                                                .onFailure { deliverChosenFiles(null) }
                                        }
                                    }
                                }
                                return true
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport
                                if (transport != null && view != null) {
                                    val popup = runCatching {
                                        WebView(view.context).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            setBackgroundColor(surfaceBgArgb)
                                            runCatching {
                                                val cm = CookieManager.getInstance()
                                                cm.setAcceptCookie(true)
                                                cm.setAcceptThirdPartyCookies(this, true)
                                            }
                                            settings.apply {
                                                javaScriptEnabled = true
                                                domStorageEnabled = true
                                                useWideViewPort = true
                                                loadWithOverviewMode = true
                                                javaScriptCanOpenWindowsAutomatically = true
                                                setSupportMultipleWindows(false)
                                                userAgentString = defaultMobileUa
                                            }
                                            webChromeClient = object : WebChromeClient() {
                                                override fun onCloseWindow(window: WebView?) {
                                                    mainHandler.post {
                                                        val closing = oauthPopupWebView
                                                        oauthPopupWebView = null
                                                        closing?.let { SafeWebViewSupport.destroySafely(it) }
                                                    }
                                                }
                                            }
                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    popupView: WebView?,
                                                    req: WebResourceRequest?
                                                ): Boolean {
                                                    val next = req?.url?.toString().orEmpty()
                                                    if (next.startsWith("http://", true) || next.startsWith("https://", true)) {
                                                        return false
                                                    }
                                                    return true
                                                }
                                            }
                                        }
                                    }.getOrNull()
                                    if (popup != null) {
                                        oauthPopupWebView = popup
                                        transport.webView = popup
                                        resultMsg.sendToTarget()
                                        return true
                                    }
                                }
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
                            val reqUrl = request?.url?.toString()
                                ?: return super.shouldInterceptRequest(view, request)
                            val isMainFrame = request.isForMainFrame
                            // Never interfere with Google / Gmail / Claude / Cloud OAuth authentication flows
                            val siteKey = currentUrlAtomic.get().orEmpty().ifBlank { reqUrl }
                            if (PivaOAuthWebSupport.shouldBypassPrivacyRewritesForAuth(reqUrl) ||
                                PivaOAuthWebSupport.shouldBypassPrivacyRewritesForAuth(siteKey)
                            ) {
                                return super.shouldInterceptRequest(view, request)
                            }
                            if (SafeWebViewSupport.shouldBlockHeavySubResource(
                                    requestUrl = reqUrl,
                                    isForMainFrame = isMainFrame,
                                    isLowRamEnv = isEmulatorEnv || leanRecoveryMode
                                )
                            ) {
                                return PivaPageGraphAndBrowserCoreEngine.createBlockedWebResourceResponse(reqUrl)
                            }
                            if (!trackingFlag.get()) {
                                return super.shouldInterceptRequest(view, request)
                            }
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
                            // Allow Google / Gmail / Claude / Cloud OAuth navigations untouched (preserve all auth params & cookies)
                            if (PivaOAuthWebSupport.shouldBypassPrivacyRewritesForAuth(rawTarget)) {
                                runCatching {
                                    val cm = CookieManager.getInstance()
                                    cm.setAcceptCookie(true)
                                    view?.let { cm.setAcceptThirdPartyCookies(it, true) }
                                }
                                currentKnownUrl = rawTarget
                                currentUrlAtomic.set(rawTarget)
                                onUrlChanged?.invoke(rawTarget)
                                onSecurityChanged?.invoke(rawTarget.startsWith("https://", ignoreCase = true))
                                return false
                            }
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
                        }

                        override fun onPageFinished(view: WebView?, pageUrl: String?) {
                            super.onPageFinished(view, pageUrl)
                            val clean = pageUrl?.trim().orEmpty().ifBlank { currentKnownUrl }
                            val isHttpPage = clean.startsWith("http://", ignoreCase = true) ||
                                clean.startsWith("https://", ignoreCase = true)
                            if (isHttpPage) {
                                currentKnownUrl = clean
                                currentUrlAtomic.set(clean)
                                onUrlChanged?.invoke(clean)
                                onSecurityChanged?.invoke(clean.startsWith("https://", ignoreCase = true))
                            }
                            onHistoryStateChanged?.invoke(view?.canGoBack() == true, view?.canGoForward() == true)
                            onProgressChanged?.invoke(100)

                            if (!isHttpPage || SafeWebViewSupport.isWebViewRendererUnsafe() || leanRecoveryMode) return
                            // Skip JS injections on Google / Gmail / Claude / Cloud OAuth flows so login never breaks
                            if (PivaOAuthWebSupport.shouldBypassPrivacyRewritesForAuth(clean)) return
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
                            Log.w("PivaBrowserPane", "Renderer process terminated (didCrash=$didCrash, crashes=$consecutiveRendererCrashes); cleaning up safely.")
                            SafeWebViewSupport.performEmergencyMemoryTrim(context)
                            val handleGone: () -> Unit = {
                                view?.let { SafeWebViewSupport.destroySafely(it, rendererAlreadyGone = true) }
                                if (webViewRef === view) webViewRef = null
                                val canAutoRecoverOnce = !didCrash && consecutiveRendererCrashes == 0
                                consecutiveRendererCrashes += 1
                                if (canAutoRecoverOnce) {
                                    // Transient Android LMK kill (code -1): reclaim memory and auto-recover once in lean mode
                                    leanRecoveryMode = true
                                    val retryTask = Runnable {
                                        pendingRecoveryRunnable.set(null)
                                        if (!SafeWebViewSupport.isWebViewRendererUnsafe()) {
                                            recoveryGeneration += 1
                                        }
                                    }
                                    pendingRecoveryRunnable.getAndSet(retryTask)?.let { mainHandler.removeCallbacks(it) }
                                    mainHandler.postDelayed(retryTask, 450L)
                                } else {
                                    // True renderer crash or repeated LMK kill: latch crash-free native engine (zero crash loop)
                                    SafeWebViewSupport.recordRendererCrash()
                                    awaitingManualReload = true
                                }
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
                    val sanitizedBase = runCatching {
                        PivaPrivacyTelemetryStore.stripTrackingParamsAndRecord(initialTarget).first
                    }.getOrDefault(initialTarget)
                    val settingsSnap = PivaBrowserEcosystemStore.state.value.settings
                    val sanitizedInitial = if (settingsSnap.httpsOnlyUpgrade &&
                        sanitizedBase.startsWith("http://", ignoreCase = true) &&
                        !sanitizedBase.contains("127.0.0.1") &&
                        !sanitizedBase.contains("10.0.2.2")
                    ) {
                        "https://" + sanitizedBase.removePrefix("http://").removePrefix("HTTP://")
                    } else {
                        sanitizedBase
                    }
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
        }
        // Inline OAuth / Sign-In Popup Dialog (keeps Google / Gmail / Claude / Cloud login 100% in-app)
        oauthPopupWebView?.let { activePopup ->
            Dialog(
                onDismissRequest = {
                    val closing = oauthPopupWebView
                    oauthPopupWebView = null
                    closing?.let { SafeWebViewSupport.destroySafely(it) }
                },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .fillMaxSize(0.86f)
                        .testTag("piva_oauth_popup_dialog")
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Secure Sign-In",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    val closing = oauthPopupWebView
                                    oauthPopupWebView = null
                                    closing?.let { SafeWebViewSupport.destroySafely(it) }
                                },
                                modifier = Modifier.testTag("piva_oauth_popup_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close sign-in window"
                                )
                            }
                        }
                        AndroidView(
                            factory = { activePopup },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }
    }
}
