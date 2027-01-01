package com.example.data

import android.content.Context
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Unified CDN Edge Caching, Connection Pooling, Circuit Breaker, SSRF Guard, and Crash Shield.
 *
 * Prevents mobile crashes during heavy parallel Global / Private / Country searches by:
 * 1. Sharing one bounded OkHttp Dispatcher (`maxRequests = 48`, `maxRequestsPerHost = 8`) and
 *    HTTP/2 ConnectionPool across all search, crawler, and image clients so thread & socket counts
 *    never spike into OOM / FD exhaustion.
 * 2. Backing GET requests with a 32 MB on-disk CDN HTTP cache (`piva_cdn_http_cache`) with
 *    stale-on-error resilience when mobile connections fluctuate.
 * 3. Running a per-host circuit breaker (opens for 45s after 4 consecutive failures) + single
 *    jittered retry on transient 429/502/503/504 responses.
 * 4. Enforcing `PivaSecurityGuard.isSafePublicHttpUrl` on every outbound request to block private
 *    LAN, loopback, and cloud metadata SSRF targets.
 * 5. Providing a privacy-preserving CDN mirror fallback (`images.weserv.nl`) for images whose
 *    origin host rejects mobile hotlinking or times out.
 */
object PivaCdnAndCrashShieldEngine {

    private const val DISK_CACHE_MAX_BYTES = 32L * 1024L * 1024L // 32 MB CDN HTTP disk cache
    private const val CIRCUIT_FAILURE_THRESHOLD = 4
    private const val CIRCUIT_OPEN_DURATION_MS = 45_000L

    private data class HostCircuitState(
        val consecutiveFailures: Int = 0,
        val openUntilEpochMs: Long = 0L
    )

    private val sharedConnectionPool = ConnectionPool(16, 5, TimeUnit.MINUTES)

    private val sharedDispatcher: Dispatcher = Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 8
    }

    @Volatile
    private var sharedHttpCache: Cache? = null

    private val crashShieldInstalled = AtomicBoolean(false)
    private val hostCircuits = ConcurrentHashMap<String, HostCircuitState>()
    private val blockedSsrfCount = AtomicInteger(0)
    private val circuitShortCircuits = AtomicInteger(0)

    /**
     * Initializes the shared on-disk CDN HTTP cache and installs the global crash/memory shield.
     * Safe to invoke multiple times; idempotent across activity recreations.
     */
    fun initialize(context: Context) {
        val appCtx = context.applicationContext
        if (sharedHttpCache == null) {
            synchronized(this) {
                if (sharedHttpCache == null) {
                    runCatching {
                        val cacheDir = File(appCtx.cacheDir, "piva_cdn_http_cache").apply { mkdirs() }
                        sharedHttpCache = Cache(cacheDir, DISK_CACHE_MAX_BYTES)
                    }.onFailure { err ->
                        PivaSecurityGuard.safeLogWarn("PivaCdnShield", "Disk cache init skipped", err)
                    }
                }
            }
        }
        installGlobalCrashShield(appCtx)
    }

    private fun installGlobalCrashShield(appCtx: Context) {
        if (!crashShieldInstalled.compareAndSet(false, true)) return
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                if (throwable is OutOfMemoryError) {
                    trimMemory()
                    com.example.ui.PivaSafeImageLoader.clearMemoryCache(appCtx)
                    com.example.ui.SafeWebViewSupport.performEmergencyMemoryTrim(appCtx)
                }
                PivaSecurityGuard.safeLogError(
                    "PivaCrashShield",
                    "Uncaught exception on thread ${thread.name}: ${throwable.javaClass.simpleName}",
                    throwable
                )
            }
            // Only forward truly fatal JVM errors/main-thread crashes to the system handler;
            // isolate stray background worker exceptions so background threads never crash the app!
            val isMainThread = thread.name.equals("main", ignoreCase = true)
            val isFatalError = throwable is Error && throwable !is AssertionError
            if (isMainThread || isFatalError) {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    /**
     * Applies the shared bounded Dispatcher, HTTP/2 ConnectionPool, 32 MB CDN disk cache,
     * SSRF private-host guard, and per-host circuit breaker + transient retry to any OkHttpClient.Builder.
     */
    fun applyCdnAndResilience(
        builder: OkHttpClient.Builder,
        enableDiskCache: Boolean = true
    ): OkHttpClient.Builder {
        builder
            .dispatcher(sharedDispatcher)
            .connectionPool(sharedConnectionPool)
            .retryOnConnectionFailure(true)
            .addInterceptor(ssrfAndPrivacyInterceptor)
            .addInterceptor(cdnCircuitBreakerInterceptor)

        if (enableDiskCache) {
            sharedHttpCache?.let { builder.cache(it) }
        }
        return builder
    }

    /**
     * Blocks outbound requests to loopback, RFC1918 LAN, link-local, or cloud metadata addresses
     * and strips leaky referrer headers on every CDN/web request.
     */
    private val ssrfAndPrivacyInterceptor = Interceptor { chain ->
        val req = chain.request()
        val urlStr = req.url.toString()
        if (!PivaSecurityGuard.isSafePublicHttpUrl(urlStr)) {
            blockedSsrfCount.incrementAndGet()
            PivaSecurityGuard.safeLogWarn("PivaCdnShield", "Blocked non-public outbound target")
            return@Interceptor Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(403)
                .message("Blocked non-public network target")
                .body("".toResponseBody("text/plain".toMediaType()))
                .build()
        }
        val hardenedReq = req.newBuilder()
            .removeHeader("Referer")
            .header("DNT", "1")
            .header("Sec-GPC", "1")
            .build()
        chain.proceed(hardenedReq)
    }

    /**
     * Per-host circuit breaker + CDN stale-while-revalidate + single transient retry for GETs.
     */
    private val cdnCircuitBreakerInterceptor = Interceptor { chain ->
        val req = chain.request()
        val host = req.url.host.lowercase(Locale.US)
        val now = System.currentTimeMillis()
        val state = hostCircuits[host]

        // If circuit is currently open, serve stale CDN disk cache immediately if available, else fast-fail
        if (state != null && state.openUntilEpochMs > now) {
            circuitShortCircuits.incrementAndGet()
            if (req.method.equals("GET", ignoreCase = true) && sharedHttpCache != null) {
                val cacheOnlyReq = req.newBuilder()
                    .cacheControl(CacheControl.FORCE_CACHE)
                    .build()
                val cached = runCatching { chain.proceed(cacheOnlyReq) }.getOrNull()
                if (cached != null && cached.isSuccessful) {
                    return@Interceptor cached
                }
                cached?.close()
            }
            return@Interceptor Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(503)
                .message("Host circuit temporarily open")
                .body("".toResponseBody("text/plain".toMediaType()))
                .build()
        }

        val isIdempotentGet = req.method.equals("GET", ignoreCase = true)
        var lastException: IOException? = null

        for (attempt in 0..1) {
            try {
                val response = chain.proceed(req)
                if (response.isSuccessful) {
                    recordHostSuccess(host)
                    return@Interceptor response
                }
                val isTransientStatus = response.code == 429 || response.code == 502 ||
                    response.code == 503 || response.code == 504
                if (isTransientStatus && isIdempotentGet && attempt == 0) {
                    response.close()
                    try {
                        Thread.sleep(160L)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                    continue
                }
                if (response.code >= 500) {
                    recordHostFailure(host)
                }
                return@Interceptor response
            } catch (ioe: IOException) {
                lastException = ioe
                if (isIdempotentGet && attempt == 0) {
                    try {
                        Thread.sleep(120L)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                    continue
                }
                recordHostFailure(host)
            }
        }

        // Offline / network-blip fallback: try serving stale CDN cache (up to 24h) before failing
        if (isIdempotentGet && sharedHttpCache != null) {
            val staleReq = req.newBuilder()
                .cacheControl(
                    CacheControl.Builder()
                        .onlyIfCached()
                        .maxStale(24, TimeUnit.HOURS)
                        .build()
                )
                .build()
            val staleResp = runCatching { chain.proceed(staleReq) }.getOrNull()
            if (staleResp != null && staleResp.isSuccessful) {
                return@Interceptor staleResp
            }
            staleResp?.close()
        }

        throw lastException ?: IOException("CDN request failed for host")
    }

    internal fun recordHostSuccess(host: String) {
        if (host.isNotBlank()) hostCircuits.remove(host.lowercase(Locale.US))
    }

    internal fun recordHostFailure(host: String, nowMs: Long = System.currentTimeMillis()) {
        if (host.isBlank()) return
        val key = host.lowercase(Locale.US)
        if (hostCircuits.size > 256) {
            hostCircuits.entries.removeIf { it.value.openUntilEpochMs <= nowMs }
        }
        hostCircuits.compute(key) { _, prev ->
            val count = (prev?.consecutiveFailures ?: 0) + 1
            if (count >= CIRCUIT_FAILURE_THRESHOLD) {
                HostCircuitState(consecutiveFailures = count, openUntilEpochMs = nowMs + CIRCUIT_OPEN_DURATION_MS)
            } else {
                HostCircuitState(consecutiveFailures = count, openUntilEpochMs = 0L)
            }
        }
    }

    fun isHostCircuitOpen(host: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val state = hostCircuits[host.lowercase(Locale.US)] ?: return false
        return state.openUntilEpochMs > nowMs
    }

    fun resetCircuitBreakerForTesting() {
        hostCircuits.clear()
        blockedSsrfCount.set(0)
        circuitShortCircuits.set(0)
    }

    fun blockedSsrfRequestsCount(): Int = blockedSsrfCount.get()

    /**
     * Generates a privacy-preserving, HTTPS CDN optimization/failover mirror URL (`images.weserv.nl`)
     * for public remote images whose origin host rejects mobile hotlinking or times out.
     * Never proxies private/local/data URLs or already-mirrored URLs.
     */
    fun buildCdnImageMirrorUrl(rawUrl: String?, widthPx: Int = 800): String? {
        val clean = rawUrl?.trim().orEmpty()
        if (!PivaSecurityGuard.isSafePublicHttpUrl(clean)) return null
        val lower = clean.lowercase(Locale.US)
        if (lower.contains("images.weserv.nl") || lower.contains("wsrv.nl") || lower.contains("i.ytimg.com")) {
            return null
        }
        // Never proxy URLs carrying sensitive query credentials
        if (lower.contains("token=") || lower.contains("sig=") || lower.contains("auth=") || lower.contains("key=")) {
            return null
        }
        val stripped = clean.removePrefix("https://").removePrefix("http://")
        val encoded = runCatching { URLEncoder.encode(stripped, "UTF-8") }.getOrNull() ?: return null
        return "https://wsrv.nl/?url=$encoded&w=${widthPx.coerceIn(160, 1200)}&output=webp&we"
    }

    /**
     * Evicts idle HTTP connections and resets stale circuit entries under low-memory pressure.
     */
    fun trimMemory() {
        runCatching { sharedConnectionPool.evictAll() }
        val now = System.currentTimeMillis()
        hostCircuits.entries.removeIf { it.value.openUntilEpochMs <= now }
    }
}
