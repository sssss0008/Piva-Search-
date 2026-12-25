package com.example.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Piva Search Core Engineering Algorithms (Spec Sections 4, 5, 6, 16, 17, 20, 22):
 * - Strict Canonical URL Normalization & SSRF Public-Network Validation
 * - Per-Domain Politeness Scheduler, Exponential Backoff with Jitter & 5-Factor Crawl Priority
 * - SHA-256 NFKC Content Hashing & 64-Hash MinHash Near-Duplicate Detection
 * - Semantic Document Chunking with Max/Top-K Chunk Aggregation
 * - Per-Provider Circuit Breaker & p50/p95/p99 Search Latency Observability
 * - Versioned SHA-256 Query Cache Key with Intent-Aware TTL
 */
object PivaPipelineCoreAlgorithms {

    private val TRACKING_PARAMETERS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "utm_id", "utm_cid", "utm_reader", "utm_name",
        "fbclid", "gclid", "dclid", "msclkid", "yclid", "twclid",
        "mc_cid", "mc_eid", "igshid", "si", "ref_src", "ref_url", "_hsenc", "_hsmi"
    )

    // ==================== 1. STRICT CANONICAL URL NORMALIZATION (SPEC SECTION 4) ====================

    /**
     * Normalizes URLs deterministically while preserving meaningful query parameters
     * (pagination, article IDs, search parameters) and stripping only tracking noise.
     */
    fun normalizeCanonicalUrlStrict(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return ""
        return runCatching {
            val uri = URI(trimmed)
            val scheme = (uri.scheme ?: "https").lowercase()
            val host = (uri.host ?: return trimmed).lowercase()
            val port = uri.port
            val includePort = port != -1 &&
                !((scheme == "https" && port == 443) || (scheme == "http" && port == 80))

            var path = uri.rawPath.orEmpty()
            if (path.isEmpty()) {
                path = "/"
            } else if (path != "/") {
                path = path.replace(Regex("/+$"), "")
                if (path.isEmpty()) path = "/"
            }

            // Preserve meaningful query params, drop tracking params, and sort canonically
            val sortedQuery = uri.rawQuery
                ?.split("&")
                ?.filter { it.isNotBlank() }
                ?.mapNotNull { pair ->
                    val eqIdx = pair.indexOf('=')
                    val rawKey = if (eqIdx >= 0) pair.substring(0, eqIdx) else pair
                    val rawVal = if (eqIdx >= 0) pair.substring(eqIdx + 1) else ""
                    val decodedKey = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
                    if (decodedKey.lowercase() in TRACKING_PARAMETERS) {
                        null
                    } else {
                        val decodedVal = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
                        decodedKey to decodedVal
                    }
                }
                ?.sortedWith(compareBy({ it.first }, { it.second }))
                ?.joinToString("&") { (k, v) ->
                    val encK = URLEncoder.encode(k, "UTF-8").replace("+", "%20")
                    if (v.isEmpty()) encK else "$encK=${URLEncoder.encode(v, "UTF-8").replace("+", "%20")}"
                }
                ?.takeIf { it.isNotBlank() }

            buildString {
                append(scheme).append("://").append(host)
                if (includePort) append(":").append(port)
                append(path)
                if (sortedQuery != null) append("?").append(sortedQuery)
            }
        }.getOrDefault(trimmed)
    }

    // ==================== 2. STRICT SSRF NETWORK GUARD (SPEC SECTIONS 4 & 20) ====================

    data class UrlSafetyResult(
        val isSafePublicUrl: Boolean,
        val normalizedUrl: String,
        val reason: String
    )

    /**
     * Validates URL protocol, hostname, and optional IP literal/resolution to block SSRF attacks
     * targeting loopback, RFC1918 private networks, link-local cloud metadata (169.254.169.254),
     * multicast, or local hostnames.
     */
    fun validateSafePublicUrl(
        rawUrl: String,
        resolveDns: Boolean = false
    ): UrlSafetyResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return UrlSafetyResult(false, "", "Empty URL")
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return UrlSafetyResult(false, "", "Malformed URI")

        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") {
            return UrlSafetyResult(false, "", "Unsupported protocol: $scheme")
        }

        val host = uri.host?.lowercase()?.trim('[', ']')?.trimEnd('.') ?: ""
        if (host.isBlank()) {
            return UrlSafetyResult(false, "", "Missing hostname")
        }

        if (host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            host.endsWith(".home.arpa") ||
            host == "metadata.google.internal"
        ) {
            return UrlSafetyResult(false, "", "Blocked internal/local hostname: $host")
        }

        if (isPrivateOrReservedIpLiteral(host)) {
            return UrlSafetyResult(false, "", "Blocked private/reserved IP address: $host")
        }

        if (resolveDns) {
            val resolved = runCatching { InetAddress.getAllByName(host) }.getOrNull()
            if (resolved != null && resolved.any { addr -> isNonPublicInetAddress(addr) }) {
                return UrlSafetyResult(false, "", "Hostname resolved to private/reserved IP")
            }
        }

        return UrlSafetyResult(
            isSafePublicUrl = true,
            normalizedUrl = normalizeCanonicalUrlStrict(trimmed),
            reason = "Verified public HTTP(S) target"
        )
    }

    private fun isPrivateOrReservedIpLiteral(host: String): Boolean {
        // IPv6 literals
        if (host.contains(":")) {
            val lower = host.lowercase()
            if (lower == "::1" || lower == "::" || lower.startsWith("fe80:") ||
                lower.startsWith("fc") || lower.startsWith("fd") || lower.startsWith("::ffff:127.") ||
                lower.startsWith("::ffff:10.") || lower.startsWith("::ffff:192.168.") ||
                lower.startsWith("::ffff:169.254.")
            ) {
                return true
            }
        }
        // IPv4 literal check
        val parts = host.split(".")
        if (parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            return a == 0 ||
                a == 10 ||
                a == 127 ||
                (a == 100 && b in 64..127) || // CGNAT 100.64.0.0/10
                (a == 169 && b == 254) || // Link-local / Cloud metadata
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                a >= 224 // Multicast & reserved
        }
        return false
    }

    private fun isNonPublicInetAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress ||
            addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isMulticastAddress
        ) {
            return true
        }
        val hostAddr = addr.hostAddress ?: return false
        return isPrivateOrReservedIpLiteral(hostAddr)
    }

    // ==================== 3. CONTENT HASHING (SHA-256 NFKC) & MINHASH (SPEC SECTION 6) ====================

    /**
     * Exact-duplicate content fingerprint using Unicode NFKC normalization + SHA-256 hex digest.
     */
    fun createContentHash(content: String): String {
        val normalized = Normalizer.normalize(content, Normalizer.Form.NFKC)
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * 64-permutation MinHash signature for fast Jaccard near-duplicate & syndicated-article detection.
     */
    object MinHashDeduplicator {
        private const val NUM_HASHES = 64
        private val SEEDS_A = LongArray(NUM_HASHES) { idx -> (idx + 1L) * 2654435761L + 1013904223L }
        private val SEEDS_B = LongArray(NUM_HASHES) { idx -> (idx + 7L) * 6364136223846793005L + 1442695040888963407L }
        private const val LARGE_PRIME = 2147483647L

        private val SHINGLE_CLEAN_REGEX = Regex("[^\\p{L}\\p{N}\\s]")
        private val WHITESPACE_REGEX = Regex("\\s+")

        fun buildTokenShingles(text: String, shingleSize: Int = 3): Set<String> {
            val tokens = Normalizer.normalize(text, Normalizer.Form.NFKC)
                .lowercase()
                .replace(SHINGLE_CLEAN_REGEX, " ")
                .split(WHITESPACE_REGEX)
                .filter { it.length >= 2 }
            if (tokens.isEmpty()) return emptySet()
            if (tokens.size < shingleSize) return setOf(tokens.joinToString(" "))
            val shingles = HashSet<String>(tokens.size)
            for (i in 0..(tokens.size - shingleSize)) {
                shingles.add("${tokens[i]} ${tokens[i + 1]} ${tokens[i + 2]}")
            }
            return shingles
        }

        fun computeSignature(text: String): IntArray {
            val shingles = buildTokenShingles(text)
            val sig = IntArray(NUM_HASHES) { Int.MAX_VALUE }
            if (shingles.isEmpty()) return sig
            for (shingle in shingles) {
                val baseHash = abs(shingle.hashCode().toLong())
                for (i in 0 until NUM_HASHES) {
                    val h = ((SEEDS_A[i] * baseHash + SEEDS_B[i]) and Long.MAX_VALUE) % LARGE_PRIME
                    val hInt = h.toInt()
                    if (hInt < sig[i]) sig[i] = hInt
                }
            }
            return sig
        }

        fun estimateJaccardSimilarity(sigA: IntArray, sigB: IntArray): Double {
            if (sigA.size != sigB.size || sigA.isEmpty()) return 0.0
            if (sigA[0] == Int.MAX_VALUE || sigB[0] == Int.MAX_VALUE) return 0.0
            var matches = 0
            for (i in sigA.indices) {
                if (sigA[i] == sigB[i]) matches++
            }
            return matches.toDouble() / sigA.size.toDouble()
        }

        fun estimateTextSimilarity(textA: String, textB: String): Double {
            return estimateJaccardSimilarity(computeSignature(textA), computeSignature(textB))
        }
    }

    // ==================== 4. DOCUMENT CHUNKING & AGGREGATION (SPEC SECTION 16) ====================

    data class DocumentChunk(
        val id: String,
        val documentId: String,
        val index: Int,
        val text: String,
        val startOffset: Int,
        val endOffset: Int,
        val embedding: FloatArray,
        val embeddingModel: String = "piva-hash-vec-128-v1"
    )

    object DocumentChunker {
        private const val EMBEDDING_DIM = 128

        /**
         * Splits long documents on paragraph/heading boundaries with bounded word count and overlap,
         * preserving fenced code blocks intact where possible.
         */
        fun chunkDocument(
            documentId: String,
            content: String,
            maxWordsPerChunk: Int = 140,
            overlapWords: Int = 24
        ): List<DocumentChunk> {
            val clean = content.trim()
            if (clean.isBlank()) return emptyList()

            val paragraphs = clean.split(Regex("\\n\\s*\\n+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val rawChunks = mutableListOf<String>()
            val currentBuffer = StringBuilder()
            var currentWordCount = 0

            for (para in paragraphs) {
                val paraWords = para.split(Regex("\\s+")).filter { it.isNotBlank() }
                val isCodeBlock = para.startsWith("```") || para.contains("\n    ")
                if (currentWordCount > 0 && currentWordCount + paraWords.size > maxWordsPerChunk && !isCodeBlock) {
                    val finished = currentBuffer.toString().trim()
                    if (finished.isNotBlank()) rawChunks.add(finished)

                    // Carry trailing overlap words for semantic continuity
                    val overlapTail = finished.split(Regex("\\s+"))
                        .takeLast(overlapWords)
                        .joinToString(" ")
                    currentBuffer.clear()
                    if (overlapTail.isNotBlank()) {
                        currentBuffer.append(overlapTail).append("\n\n")
                        currentWordCount = overlapWords
                    } else {
                        currentWordCount = 0
                    }
                }
                if (currentBuffer.isNotEmpty()) currentBuffer.append("\n\n")
                currentBuffer.append(para)
                currentWordCount += paraWords.size
            }
            val tail = currentBuffer.toString().trim()
            if (tail.isNotBlank()) rawChunks.add(tail)

            var runningOffset = 0
            return rawChunks.mapIndexed { index, chunkText ->
                val start = runningOffset
                val end = start + chunkText.length
                runningOffset = end
                DocumentChunk(
                    id = "${documentId}_chunk_$index",
                    documentId = documentId,
                    index = index,
                    text = chunkText,
                    startOffset = start,
                    endOffset = end,
                    embedding = computeNormalizedEmbedding(chunkText)
                )
            }
        }

        fun computeNormalizedEmbedding(text: String): FloatArray {
            val vec = FloatArray(EMBEDDING_DIM)
            val tokens = Normalizer.normalize(text, Normalizer.Form.NFKC)
                .lowercase()
                .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 2 }
            if (tokens.isEmpty()) return vec

            for (i in tokens.indices) {
                val tok = tokens[i]
                val h1 = abs(tok.hashCode()) % EMBEDDING_DIM
                val sign1 = if ((tok.hashCode() and 1) == 0) 1f else -1f
                vec[h1] += sign1

                // Character 3-gram subword signal for morphology & partial match
                if (tok.length >= 4) {
                    val prefix = tok.substring(0, 4)
                    val hSub = abs(prefix.hashCode() * 31) % EMBEDDING_DIM
                    vec[hSub] += 0.5f * sign1
                }
                // Adjacent bigram signal
                if (i + 1 < tokens.size) {
                    val bi = "$tok:${tokens[i + 1]}"
                    val hBi = abs(bi.hashCode()) % EMBEDDING_DIM
                    vec[hBi] += 0.75f
                }
            }

            var normSq = 0.0
            for (v in vec) normSq += (v * v).toDouble()
            val norm = sqrt(normSq).toFloat()
            if (norm > 1e-6f) {
                for (i in vec.indices) vec[i] /= norm
            }
            return vec
        }

        fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
            if (a.size != b.size || a.isEmpty()) return 0.0
            var dot = 0.0
            for (i in a.indices) dot += (a[i] * b[i]).toDouble()
            return dot.coerceIn(0.0, 1.0)
        }

        /**
         * Aggregates chunk similarities into a single document relevance score:
         * 65% best matching chunk + 35% average of top-3 matching chunks (Spec Section 16).
         */
        fun aggregateDocumentChunkScore(query: String, chunks: List<DocumentChunk>): Double {
            if (chunks.isEmpty()) return 0.0
            val queryVec = computeNormalizedEmbedding(query)
            val sims = chunks.map { cosineSimilarity(queryVec, it.embedding) }.sortedDescending()
            val best = sims.firstOrNull() ?: 0.0
            val topKAvg = sims.take(3).average()
            return (0.65 * best + 0.35 * topKAvg).coerceIn(0.0, 1.0)
        }
    }

    // ==================== 5. DOMAIN POLITENESS, JITTER RETRY & CRAWL PRIORITY (SPEC SECTION 5) ====================

    data class DomainCrawlPolicy(
        val hostname: String,
        val maxConcurrency: Int = 2,
        val minDelayMs: Long = 350L,
        val enabled: Boolean = true
    )

    data class CrawlPriorityInput(
        val importance: Double,       // 0.0..1.0
        val freshness: Double,        // 0.0..1.0
        val linkAuthority: Double,    // 0.0..1.0
        val updateFrequency: Double,  // 0.0..1.0
        val failurePenalty: Double    // 0.0..1.0
    )

    /**
     * 5-Factor weighted crawl priority formula from Spec Section 5:
     * 0.30*importance + 0.25*freshness + 0.20*linkAuthority + 0.15*updateFrequency - 0.10*failurePenalty
     */
    fun calculateCrawlPriority(input: CrawlPriorityInput): Double {
        val imp = input.importance.coerceIn(0.0, 1.0)
        val fresh = input.freshness.coerceIn(0.0, 1.0)
        val auth = input.linkAuthority.coerceIn(0.0, 1.0)
        val freq = input.updateFrequency.coerceIn(0.0, 1.0)
        val fail = input.failurePenalty.coerceIn(0.0, 1.0)
        return (imp * 0.30 + fresh * 0.25 + auth * 0.20 + freq * 0.15 - fail * 0.10).coerceIn(0.0, 1.0)
    }

    /**
     * Exponential backoff with 0..25% randomized jitter (Spec Section 5), honoring Retry-After when present.
     */
    fun calculateRetryDelayMs(
        attempt: Int,
        baseMs: Long = 1_000L,
        maximumMs: Long = 300_000L,
        retryAfterSeconds: Long? = null,
        jitterRatio: Double = Random.nextDouble(0.0, 0.25)
    ): Long {
        if (retryAfterSeconds != null && retryAfterSeconds > 0L) {
            return min(maximumMs, retryAfterSeconds * 1_000L)
        }
        val safeAttempt = attempt.coerceIn(0, 16)
        val exponential = min(maximumMs.toDouble(), baseMs.toDouble() * 2.0.pow(safeAttempt))
        val jitter = exponential * jitterRatio.coerceIn(0.0, 0.25)
        return floor(exponential + jitter).toLong().coerceAtMost(maximumMs)
    }

    object DomainPolitenessLimiter {
        private val mutex = Mutex()
        private val nextAllowedAtMap = ConcurrentHashMap<String, Long>()
        private val customPolicies = ConcurrentHashMap<String, DomainCrawlPolicy>()

        fun setPolicy(policy: DomainCrawlPolicy) {
            customPolicies[policy.hostname.lowercase()] = policy
        }

        fun getPolicy(hostname: String): DomainCrawlPolicy {
            val clean = hostname.lowercase().removePrefix("www.")
            return customPolicies[clean] ?: DomainCrawlPolicy(hostname = clean)
        }

        suspend fun awaitPermit(hostname: String) {
            val clean = hostname.lowercase().removePrefix("www.")
            val policy = getPolicy(clean)
            if (!policy.enabled) {
                throw IllegalStateException("Crawling disabled for domain: $clean")
            }
            val waitMs = mutex.withLock {
                val now = System.currentTimeMillis()
                val prev = nextAllowedAtMap[clean] ?: 0L
                val delayNeeded = max(0L, prev - now)
                nextAllowedAtMap[clean] = max(now, prev) + policy.minDelayMs
                delayNeeded
            }
            if (waitMs > 0L) {
                delay(waitMs.coerceAtMost(1_500L))
            }
        }
    }

    // ==================== 6. CIRCUIT BREAKER & LATENCY OBSERVABILITY (SPEC SECTIONS 8, 20, 22) ====================

    enum class CircuitState { CLOSED, OPEN, HALF_OPEN }

    data class ProviderHealthSnapshot(
        val providerName: String,
        val state: CircuitState,
        val consecutiveFailures: Int,
        val totalSuccesses: Int,
        val totalFailures: Int,
        val lastLatencyMs: Long
    )

    class ProviderCircuitBreaker(
        val providerName: String,
        private val failureThreshold: Int = 3,
        private val cooldownMs: Long = 45_000L
    ) {
        @Volatile private var state: CircuitState = CircuitState.CLOSED
        @Volatile private var consecutiveFailures: Int = 0
        @Volatile private var totalSuccesses: Int = 0
        @Volatile private var totalFailures: Int = 0
        @Volatile private var openedAtMs: Long = 0L
        @Volatile private var lastLatencyMs: Long = 0L

        fun allowRequest(nowMs: Long = System.currentTimeMillis()): Boolean {
            return when (state) {
                CircuitState.CLOSED -> true
                CircuitState.HALF_OPEN -> true
                CircuitState.OPEN -> {
                    if (nowMs - openedAtMs >= cooldownMs) {
                        state = CircuitState.HALF_OPEN
                        true
                    } else {
                        false
                    }
                }
            }
        }

        fun recordSuccess(latencyMs: Long) {
            consecutiveFailures = 0
            totalSuccesses += 1
            lastLatencyMs = latencyMs
            state = CircuitState.CLOSED
        }

        fun recordFailure(latencyMs: Long = 0L, nowMs: Long = System.currentTimeMillis()) {
            consecutiveFailures += 1
            totalFailures += 1
            lastLatencyMs = latencyMs
            if (consecutiveFailures >= failureThreshold) {
                state = CircuitState.OPEN
                openedAtMs = nowMs
            }
        }

        fun snapshot(): ProviderHealthSnapshot = ProviderHealthSnapshot(
            providerName = providerName,
            state = state,
            consecutiveFailures = consecutiveFailures,
            totalSuccesses = totalSuccesses,
            totalFailures = totalFailures,
            lastLatencyMs = lastLatencyMs
        )
    }

    data class SearchLatencyMetrics(
        val sampleCount: Int,
        val p50Ms: Long,
        val p95Ms: Long,
        val p99Ms: Long,
        val lastMs: Long
    )

    object PipelineObservabilityRegistry {
        private val breakers = ConcurrentHashMap<String, ProviderCircuitBreaker>()
        private val latencySamples = ArrayDeque<Long>()
        private const val MAX_LATENCY_SAMPLES = 200

        fun breakerFor(providerName: String): ProviderCircuitBreaker {
            return breakers.getOrPut(providerName) { ProviderCircuitBreaker(providerName) }
        }

        @Synchronized
        fun recordSearchLatency(latencyMs: Long) {
            if (latencySamples.size >= MAX_LATENCY_SAMPLES) {
                latencySamples.removeFirst()
            }
            latencySamples.addLast(latencyMs.coerceAtLeast(1L))
        }

        @Synchronized
        fun getLatencyMetrics(): SearchLatencyMetrics {
            if (latencySamples.isEmpty()) {
                return SearchLatencyMetrics(0, 0L, 0L, 0L, 0L)
            }
            val sorted = latencySamples.sorted()
            fun pct(p: Double): Long {
                val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
                return sorted[idx]
            }
            return SearchLatencyMetrics(
                sampleCount = sorted.size,
                p50Ms = pct(0.50),
                p95Ms = pct(0.95),
                p99Ms = pct(0.99),
                lastMs = latencySamples.last()
            )
        }

        fun getAllProviderHealth(): List<ProviderHealthSnapshot> {
            return breakers.values.map { it.snapshot() }.sortedBy { it.providerName }
        }
    }

    // ==================== 7. VERSIONED SHA-256 SEARCH CACHE KEY & INTENT TTL (SPEC SECTION 17) ====================

    const val ACTIVE_RANKING_VERSION = "piva-ranker-v7-rrf-mmr"

    fun createVersionedSearchCacheKey(
        query: String,
        rankingVersion: String = ACTIVE_RANKING_VERSION,
        filters: Map<String, String> = emptyMap()
    ): String {
        val sortedFilters = filters.entries.sortedBy { it.key }
            .joinToString(",") { "${it.key}=${it.value}" }
        val payload = "${query.trim().lowercase()}|$rankingVersion|$sortedFilters"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
        return "piva:search:" + digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Intent-aware cache expiration (Spec Section 17):
     * Short TTL for breaking news, sports, weather, and social trends; longer TTL for evergreen topics.
     */
    fun cacheTtlMsForVertical(vertical: PivaNlpVertical): Long = when (vertical) {
        PivaNlpVertical.WEATHER_LIVE,
        PivaNlpVertical.NEWS_CURRENT,
        PivaNlpVertical.SPORTS_LIVE -> 15_000L           // 15s ultra-live freshness
        PivaNlpVertical.COMMUNITY_QA,
        PivaNlpVertical.SHOPPING_PRODUCTS,
        PivaNlpVertical.FINANCE_INVESTING,
        PivaNlpVertical.GAMING_ESPORTS,
        PivaNlpVertical.ENTERTAINMENT_MEDIA,
        PivaNlpVertical.REAL_ESTATE_HOME,
        PivaNlpVertical.CAREER_BUSINESS -> 25_000L       // 25s live freshness
        PivaNlpVertical.CODING_TUTORIAL,
        PivaNlpVertical.HEALTH_MEDICAL,
        PivaNlpVertical.PHOTOGRAPHY_ARTS,
        PivaNlpVertical.FOOD_COOKING,
        PivaNlpVertical.TRAVEL_PLACES,
        PivaNlpVertical.SCIENCE_SPACE,
        PivaNlpVertical.LAW_LEGAL,
        PivaNlpVertical.EDUCATION_LEARNING,
        PivaNlpVertical.DESIGN_CREATIVE,
        PivaNlpVertical.AUTOMOTIVE_VEHICLES,
        PivaNlpVertical.ENCYCLOPEDIC_CIVICS,
        PivaNlpVertical.GENERAL_WEB -> 45_000L           // 45s live freshness across all categories
    }
}
