package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

// ==================== 1. DATA MODELS FOR PIVA BOT & HYBRID LINK-RANKING ====================

data class DiscoveredLinkEdge(
    val sourceUrl: String,
    val targetUrl: String,
    val anchorText: String
)

data class PoliteCrawlUrlTask(
    val url: String,
    val domain: String,
    val depth: Int = 0,
    val priority: Int = 50,
    val discoveredFrom: String = "seed",
    val enqueuedAtMs: Long = System.currentTimeMillis()
)

data class RobotsDirective(
    val domain: String,
    val disallowedPaths: List<String> = emptyList(),
    val allowedPaths: List<String> = emptyList(),
    val crawlDelayMs: Long = 1_200L,
    val sitemapUrls: List<String> = emptyList()
) {
    fun isAllowed(path: String): Boolean {
        val clean = if (path.isBlank()) "/" else path
        var bestAllow = -1
        var bestDisallow = -1
        for (a in allowedPaths) {
            if (a.isNotBlank() && clean.startsWith(a)) bestAllow = maxOf(bestAllow, a.length)
        }
        for (d in disallowedPaths) {
            if (d.isNotBlank() && clean.startsWith(d)) bestDisallow = maxOf(bestDisallow, d.length)
        }
        return bestAllow >= bestDisallow
    }
}

data class CrawledWebDocument(
    val url: String,
    val canonicalUrl: String,
    val domain: String,
    val title: String,
    val h1Headings: List<String>,
    val h2H3Headings: List<String>,
    val bodyText: String,
    val wordCount: Int,
    val language: String,
    val publishedAtMs: Long?,
    val pageAgeDays: Double,
    val isHttps: Boolean,
    val hasSchemaJsonLd: Boolean,
    val noIndex: Boolean,
    val noFollow: Boolean,
    val simHash64: Long,
    val outboundEdges: List<DiscoveredLinkEdge>,
    val incomingAnchorTexts: List<String> = emptyList(),
    val crawledAtMs: Long = System.currentTimeMillis()
)

data class HybridRankBreakdown(
    val bm25FieldScore: Double,
    val bm25Rank: Int,
    val semanticCosine: Double,
    val semanticRank: Int,
    val rrfBaseScore: Double,
    val pageRankScore: Double,
    val freshnessMultiplier: Double,
    val httpsJsonLdMultiplier: Double,
    val thinContentMultiplier: Double,
    val finalHybridScore: Double
)

data class HybridRankedResult(
    val document: CrawledWebDocument,
    val breakdown: HybridRankBreakdown,
    val groundedSnippet: String
)

data class GroundedCitationSummary(
    val query: String,
    val summaryMarkdown: String,
    val citations: List<Pair<Int, CrawledWebDocument>>,
    val generatedAtMs: Long = System.currentTimeMillis()
)

data class PivaBotPipelineTelemetry(
    val queuedDomains: Int = 0,
    val queuedUrls: Int = 0,
    val crawledPagesCount: Int = 0,
    val skippedDuplicatesSimHash: Int = 0,
    val skippedNoIndexCount: Int = 0,
    val skippedRobotsTxtCount: Int = 0,
    val sitemapsParsedCount: Int = 0,
    val linkGraphEdgesCount: Int = 0,
    val lastPageRankIterations: Int = 0,
    val statusLog: List<String> = emptyList()
)

// ==================== 2. 64-BIT SIMHASH DEDUPLICATION ENGINE ====================

object SimHash64 {
    private const val FNV_OFFSET_BASIS = -3750763034362895579L // 0xcbf29ce484222325
    private const val FNV_PRIME = 1099511628211L

    /**
     * Computes a 64-bit FNV-1a token hash for SimHash accumulation.
     */
    fun fnv1a64(token: String): Long {
        var hash = FNV_OFFSET_BASIS
        for (i in token.indices) {
            hash = hash xor token[i].code.toLong()
            hash *= FNV_PRIME
        }
        return hash
    }

    /**
     * Computes a 64-bit SimHash fingerprint over normalized unigram + bigram shingles.
     * Near-duplicate or syndicated articles share a Hamming distance <= 3 bits.
     */
    fun computeFingerprint(text: String): Long {
        val tokens = text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }
        if (tokens.isEmpty()) return 0L

        val weights = IntArray(64)
        // Unigrams (weight 1) + Bigrams (weight 2) for phrase-sensitive near-duplicate detection
        for (i in tokens.indices) {
            accumulateHash(fnv1a64(tokens[i]), 1, weights)
            if (i + 1 < tokens.size) {
                accumulateHash(fnv1a64("${tokens[i]}_${tokens[i + 1]}"), 2, weights)
            }
        }
        var fingerprint = 0L
        for (bit in 0 until 64) {
            if (weights[bit] > 0) {
                fingerprint = fingerprint or (1L shl bit)
            }
        }
        return fingerprint
    }

    private fun accumulateHash(hash: Long, weight: Int, weights: IntArray) {
        for (bit in 0 until 64) {
            if (((hash ushr bit) and 1L) == 1L) {
                weights[bit] += weight
            } else {
                weights[bit] -= weight
            }
        }
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    fun isNearDuplicate(candidate: Long, existingFingerprints: Collection<Long>, maxHammingThreshold: Int = 3): Boolean {
        if (candidate == 0L) return false
        return existingFingerprints.any { hammingDistance(candidate, it) <= maxHammingThreshold }
    }
}

// ==================== 3. DOMAIN-PARTITIONED POLITE URL FRONTIER ====================

class DomainPartitionedFrontierQueue(
    private val defaultPolitenessDelayMs: Long = 1_200L
) {
    private val queuesByDomain = ConcurrentHashMap<String, ArrayDeque<PoliteCrawlUrlTask>>()
    private val nextAllowedAtMs = ConcurrentHashMap<String, Long>()
    private val seenCanonicalUrls = ConcurrentHashMap.newKeySet<String>()

    @Synchronized
    fun enqueue(task: PoliteCrawlUrlTask): Boolean {
        val normalized = task.url.trim().substringBefore("#")
        if (normalized.isBlank() || !seenCanonicalUrls.add(normalized)) return false
        val q = queuesByDomain.getOrPut(task.domain) { ArrayDeque() }
        q.addLast(task.copy(url = normalized))
        return true
    }

    /**
     * Dequeues the next polite URL whose domain politeness window has elapsed.
     * Returns Pair(task, waitMsIfAllThrottled).
     */
    @Synchronized
    fun dequeueNextPolite(nowMs: Long = System.currentTimeMillis()): Pair<PoliteCrawlUrlTask?, Long> {
        var minWait = Long.MAX_VALUE
        for ((domain, queue) in queuesByDomain) {
            if (queue.isEmpty()) continue
            val readyAt = nextAllowedAtMs[domain] ?: 0L
            if (nowMs >= readyAt) {
                val task = queue.removeFirst()
                nextAllowedAtMs[domain] = nowMs + defaultPolitenessDelayMs
                return task to 0L
            } else {
                minWait = minOf(minWait, readyAt - nowMs)
            }
        }
        val wait = if (minWait == Long.MAX_VALUE) 0L else minWait
        return null to wait
    }

    @Synchronized
    fun updateDomainDelay(domain: String, crawlDelayMs: Long, nowMs: Long = System.currentTimeMillis()) {
        val polite = crawlDelayMs.coerceIn(500L, 15_000L)
        nextAllowedAtMs[domain] = nowMs + polite
    }

    @Synchronized
    fun domainCount(): Int = queuesByDomain.count { it.value.isNotEmpty() }

    @Synchronized
    fun totalQueuedUrls(): Int = queuesByDomain.values.sumOf { it.size }
}

// ==================== 4. BATCH ITERATIVE PAGERANK (d = 0.85) + HYBRID RRF RANKER ====================

object PivaHybridLinkRanker {

    private const val DAMPING_FACTOR = 0.85
    private const val RRF_K = 60.0
    private const val EMBEDDING_DIM = 128

    // Field-Weighted BM25 multipliers (Title 3.2x, Incoming Anchor 2.5x, H1 2.0x, URL Slug 1.8x, H2/H3 1.4x, Body 1.0x)
    const val WEIGHT_TITLE = 3.2
    const val WEIGHT_ANCHOR = 2.5
    const val WEIGHT_H1 = 2.0
    const val WEIGHT_URL_SLUG = 1.8
    const val WEIGHT_H2_H3 = 1.4
    const val WEIGHT_BODY = 1.0

    /**
     * Batch iterative PageRank (d = 0.85) over discovered (source_url -> target_url, anchor_text) edges.
     * Redistributes dangling node rank mass uniformly on each iteration until convergence.
     * Returns Pair(urlToPageRankScore, iterationsRun).
     */
    fun computeIterativePageRank(
        urls: Collection<String>,
        edges: List<DiscoveredLinkEdge>,
        dampingFactor: Double = DAMPING_FACTOR,
        maxIterations: Int = 40,
        convergenceEpsilon: Double = 1e-6
    ): Pair<Map<String, Double>, Int> {
        val nodeSet = linkedSetOf<String>()
        nodeSet.addAll(urls)
        edges.forEach { nodeSet.add(it.sourceUrl); nodeSet.add(it.targetUrl) }
        val nodes = nodeSet.toList()
        val n = nodes.size
        if (n == 0) return emptyMap<String, Double>() to 0

        val outLinks = HashMap<String, MutableList<String>>(n)
        val inLinks = HashMap<String, MutableList<String>>(n)
        nodes.forEach {
            outLinks[it] = mutableListOf()
            inLinks[it] = mutableListOf()
        }
        edges.forEach { e ->
            if (e.sourceUrl != e.targetUrl) {
                outLinks[e.sourceUrl]?.add(e.targetUrl)
                inLinks[e.targetUrl]?.add(e.sourceUrl)
            }
        }

        var pr = HashMap<String, Double>(n)
        val initial = 1.0 / n
        nodes.forEach { pr[it] = initial }

        var iterations = 0
        for (iter in 1..maxIterations) {
            iterations = iter
            val nextPr = HashMap<String, Double>(n)
            var danglingMass = 0.0
            for (u in nodes) {
                if (outLinks[u].isNullOrEmpty()) danglingMass += pr[u] ?: 0.0
            }
            val baseRank = (1.0 - dampingFactor) / n + dampingFactor * (danglingMass / n)
            var maxDelta = 0.0
            for (u in nodes) {
                var incomingSum = 0.0
                for (src in inLinks[u].orEmpty()) {
                    val outDeg = outLinks[src]?.size ?: 1
                    if (outDeg > 0) incomingSum += (pr[src] ?: 0.0) / outDeg
                }
                val newVal = baseRank + dampingFactor * incomingSum
                nextPr[u] = newVal
                maxDelta = maxOf(maxDelta, abs(newVal - (pr[u] ?: 0.0)))
            }
            pr = nextPr
            if (maxDelta < convergenceEpsilon) break
        }
        return pr to iterations
    }

    /**
     * Indexes incoming anchor text per target URL from all link graph edges.
     */
    fun attachIncomingAnchorText(
        documents: List<CrawledWebDocument>,
        edges: List<DiscoveredLinkEdge>
    ): List<CrawledWebDocument> {
        val anchorMap = HashMap<String, MutableList<String>>()
        for (edge in edges) {
            val cleanAnchor = edge.anchorText.trim()
            if (cleanAnchor.length >= 2) {
                anchorMap.getOrPut(edge.targetUrl) { mutableListOf() }.add(cleanAnchor)
            }
        }
        return documents.map { doc ->
            val incoming = (anchorMap[doc.canonicalUrl].orEmpty() + anchorMap[doc.url].orEmpty()).distinct()
            if (incoming.isEmpty()) doc else doc.copy(incomingAnchorTexts = (doc.incomingAnchorTexts + incoming).distinct())
        }
    }

    /**
     * Lightweight deterministic 128-dim semantic vector embedding (word + character-trigram + concept buckets, L2-normalized).
     */
    fun embedText128(text: String): FloatArray {
        val vec = FloatArray(EMBEDDING_DIM)
        val tokens = tokenize(text)
        if (tokens.isEmpty()) return vec
        val conceptClusters = mapOf(
            "ai" to "machine_learning_neural_llm",
            "llm" to "machine_learning_neural_llm",
            "neural" to "machine_learning_neural_llm",
            "crawler" to "spider_frontier_robots_indexing",
            "spider" to "spider_frontier_robots_indexing",
            "pagerank" to "graph_ranking_bm25_search",
            "bm25" to "graph_ranking_bm25_search",
            "privacy" to "security_tracker_zero_log_encryption",
            "tracker" to "security_tracker_zero_log_encryption",
            "finance" to "market_economy_stock_investing",
            "stock" to "market_economy_stock_investing",
            "nepal" to "himalaya_kathmandu_everest_southasia",
            "everest" to "himalaya_kathmandu_everest_southasia"
        )
        for (tok in tokens) {
            val h = abs(tok.hashCode()) % EMBEDDING_DIM
            vec[h] += 1.5f
            conceptClusters[tok]?.let { cluster ->
                val ch = abs(cluster.hashCode()) % EMBEDDING_DIM
                vec[ch] += 2.0f
            }
            if (tok.length >= 4) {
                for (i in 0..tok.length - 3) {
                    val tri = tok.substring(i, i + 3)
                    val th = abs(tri.hashCode()) % EMBEDDING_DIM
                    vec[th] += 0.6f
                }
            }
        }
        var normSq = 0.0
        for (v in vec) normSq += v * v
        val norm = sqrt(normSq).toFloat()
        if (norm > 1e-6f) {
            for (i in vec.indices) vec[i] /= norm
        }
        return vec
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
        var dot = 0.0
        for (i in a.indices) dot += a[i] * b[i]
        return dot.coerceIn(0.0, 1.0)
    }

    /**
     * Full Hybrid Ranking Pipeline:
     * 1. Field-Weighted BM25 (Title 3.0x, H1 2.0x, Anchor 2.2x, URL Slug 1.8x, Body 1.0x)
     * 2. 128-Dim Semantic Vector Cosine Similarity
     * 3. Reciprocal Rank Fusion: RRF = 1/(60 + rank_BM25) + 1/(60 + rank_Vector)
     * 4. Iterative PageRank (d = 0.85) blend
     * 5. Freshness time-decay for news/finance/tech queries
     * 6. HTTPS (+8%) + Schema.org JSON-LD (+10%) boosts
     * 7. Thin-content (<150 words) penalty (-30%)
     */
    fun rankHybrid(
        query: String,
        rawDocuments: List<CrawledWebDocument>,
        edges: List<DiscoveredLinkEdge>
    ): Pair<List<HybridRankedResult>, Int> {
        val indexableDocs = rawDocuments.filterNot { it.noIndex }
        if (indexableDocs.isEmpty()) return emptyList<HybridRankedResult>() to 0

        val docs = attachIncomingAnchorText(indexableDocs, edges)
        val (pageRankMap, iterations) = computeIterativePageRank(docs.map { it.canonicalUrl }, edges)
        val maxPr = pageRankMap.values.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0

        val queryTerms = tokenize(query)
        val expandedQueryWeights = expandQueryWithSynonyms(queryTerms)
        val queryVec = embedText128(query)
        val isTimeSensitiveQuery = isFreshnessSensitiveQuery(query)

        // Precompute document frequencies for BM25 IDF
        val nDocs = docs.size.toDouble()
        val dfMap = HashMap<String, Int>()
        docs.forEach { d ->
            val allTokens = tokenize("${d.title} ${d.h1Headings.joinToString(" ")} ${d.incomingAnchorTexts.joinToString(" ")} ${d.url} ${d.bodyText}")
            allTokens.distinct().forEach { t -> dfMap[t] = (dfMap[t] ?: 0) + 1 }
        }
        val avgBodyLen = docs.map { it.wordCount.coerceAtLeast(20) }.average().coerceAtLeast(50.0)

        // Step A: Compute Field-Weighted BM25 (with Synonym Expansion) + Semantic Vector scores
        val bm25Scores = DoubleArray(docs.size)
        val semanticScores = DoubleArray(docs.size)
        for (i in docs.indices) {
            val d = docs[i]
            val titleTokens = tokenize(d.title)
            val h1Tokens = tokenize(d.h1Headings.joinToString(" "))
            val h2h3Tokens = tokenize(d.h2H3Headings.joinToString(" "))
            val anchorTokens = tokenize(d.incomingAnchorTexts.joinToString(" "))
            val slugTokens = tokenize(d.canonicalUrl.substringAfter("://").replace(Regex("[/_.-]"), " "))
            val bodyTokens = tokenize(d.bodyText)

            var fieldBm25 = 0.0
            for ((qt, termWeight) in expandedQueryWeights) {
                val df = dfMap[qt] ?: 0
                val idf = ln(((nDocs - df + 0.5) / (df + 0.5)) + 1.0)
                val weightedTf =
                    titleTokens.count { it == qt } * WEIGHT_TITLE +
                    anchorTokens.count { it == qt } * WEIGHT_ANCHOR +
                    h1Tokens.count { it == qt } * WEIGHT_H1 +
                    slugTokens.count { it == qt } * WEIGHT_URL_SLUG +
                    h2h3Tokens.count { it == qt } * WEIGHT_H2_H3 +
                    bodyTokens.count { it == qt } * WEIGHT_BODY
                if (weightedTf > 0.0) {
                    val k1 = 1.5
                    val b = 0.75
                    val dl = d.wordCount.coerceAtLeast(20).toDouble()
                    fieldBm25 += termWeight * idf * ((weightedTf * (k1 + 1.0)) / (weightedTf + k1 * (1.0 - b + b * (dl / avgBodyLen))))
                }
            }
            bm25Scores[i] = fieldBm25

            val docVec = embedText128("${d.title} ${d.h1Headings.joinToString(" ")} ${d.incomingAnchorTexts.joinToString(" ")} ${d.bodyText.take(1500)}")
            semanticScores[i] = cosineSimilarity(queryVec, docVec)
        }

        // Step B: Rank indices for BM25 and Vector to compute exact Reciprocal Rank Fusion (RRF)
        val bm25Order = docs.indices.sortedByDescending { bm25Scores[it] }
        val vectorOrder = docs.indices.sortedByDescending { semanticScores[it] }
        val bm25RankOf = IntArray(docs.size)
        val vectorRankOf = IntArray(docs.size)
        bm25Order.forEachIndexed { rankIdx, docIdx -> bm25RankOf[docIdx] = rankIdx + 1 }
        vectorOrder.forEachIndexed { rankIdx, docIdx -> vectorRankOf[docIdx] = rankIdx + 1 }

        val ranked = docs.indices.map { i ->
            val d = docs[i]
            val rBm25 = bm25RankOf[i]
            val rVec = vectorRankOf[i]
            val rrf = (1.0 / (RRF_K + rBm25)) + (1.0 / (RRF_K + rVec))

            val prRaw = pageRankMap[d.canonicalUrl] ?: (1.0 / docs.size)
            val prNormalized = (prRaw / maxPr).coerceIn(0.0, 1.0)

            // Freshness time-decay multiplier for recent news/finance/tech queries
            val freshnessMult = if (isTimeSensitiveQuery) {
                (0.75 + 0.35 * exp(-0.015 * d.pageAgeDays.coerceAtLeast(0.0)))
            } else {
                1.0
            }

            // HTTPS (+8%) + Schema.org JSON-LD (+10%) boosts
            var qualityBoost = 1.0
            if (d.isHttps) qualityBoost += 0.08
            if (d.hasSchemaJsonLd) qualityBoost += 0.10

            // Thin-content (<150 words) penalty (-30%)
            val thinPenalty = if (d.wordCount < 150) 0.70 else 1.0

            val maxBm25 = bm25Scores.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0
            val bm25Norm = (bm25Scores[i] / maxBm25).coerceIn(0.0, 1.0)
            val anchorTokensLocal = tokenize(d.incomingAnchorTexts.joinToString(" "))
            val anchorMatchNorm = if (queryTerms.isEmpty()) 0.0 else {
                (queryTerms.count { it in anchorTokensLocal }.toDouble() / queryTerms.size.toDouble()).coerceIn(0.0, 1.0)
            }
            val freshnessQualityNorm = ((freshnessMult * qualityBoost * thinPenalty) / 1.30).coerceIn(0.0, 1.0)
            val antiSpamMultiplier = computeAntiSeoSpamMultiplier(d)
            val phraseProximityMultiplier = computePhraseAndProximityMultiplier(query, d.title, d.bodyText)
            val blendedMultiSignal =
                0.45 * bm25Norm +
                0.25 * prNormalized +
                0.15 * anchorMatchNorm +
                0.15 * freshnessQualityNorm

            val finalScore = (rrf * 100.0 + blendedMultiSignal * 4.5) *
                freshnessMult * qualityBoost * thinPenalty * antiSpamMultiplier * phraseProximityMultiplier

            HybridRankedResult(
                document = d,
                breakdown = HybridRankBreakdown(
                    bm25FieldScore = bm25Scores[i],
                    bm25Rank = rBm25,
                    semanticCosine = semanticScores[i],
                    semanticRank = rVec,
                    rrfBaseScore = rrf,
                    pageRankScore = prRaw,
                    freshnessMultiplier = freshnessMult,
                    httpsJsonLdMultiplier = qualityBoost * antiSpamMultiplier * phraseProximityMultiplier,
                    thinContentMultiplier = thinPenalty,
                    finalHybridScore = finalScore
                ),
                groundedSnippet = extractBestGroundedSnippet(d.bodyText, queryTerms)
            )
        }.sortedByDescending { it.breakdown.finalHybridScore }

        // Piva Domain Diversity Re-Ranking: gently dampens repeated entries from the same host
        val diversified = applyDomainDiversityReranking(ranked)
        return diversified to iterations
    }

    /**
     * Ranking v4 Query Synonym Expansion: preserves full weight (1.0) for exact query terms
     * and adds curated domain-relevant synonyms at 0.45 weight to improve recall without
     * diluting exact lexical precision.
     */
    fun expandQueryWithSynonyms(queryTerms: List<String>): Map<String, Double> {
        val synonymTable = mapOf(
            "privaci" to listOf("anonym", "track", "encrypt", "secur"),
            "privacy" to listOf("anonymous", "tracker", "encrypted", "security"),
            "encrypt" to listOf("cipher", "vault", "cryptograph", "gcm"),
            "search" to listOf("queri", "index", "rank", "crawl"),
            "browser" to listOf("webview", "tab", "shield", "sandbox"),
            "pdf" to listOf("document", "reader", "page"),
            "ai" to listOf("agent", "model", "llm", "mcp"),
            "secur" to listOf("cyber", "phish", "firewall", "protect"),
            "bookmark" to listOf("favorit", "vault", "sync", "save"),
            "news" to listOf("headlin", "report", "updat", "recent")
        )
        val weighted = LinkedHashMap<String, Double>()
        queryTerms.forEach { term ->
            weighted[term] = 1.0
            synonymTable[term]?.forEach { syn ->
                if (!weighted.containsKey(syn)) {
                    weighted[syn] = 0.45
                }
            }
        }
        return weighted
    }

    /**
     * Ranking v4 Exact-Phrase & Term-Proximity Window Boost:
     * Rewards pages that contain the exact multi-word phrase in their title (+24%) or body (+12%),
     * or where all query terms appear tightly clustered within a small token window (+8%).
     */
    fun computePhraseAndProximityMultiplier(query: String, title: String, body: String): Double {
        val cleanQuery = query.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        val rawWords = cleanQuery.split(" ").filter { it.length >= 2 }
        if (rawWords.size < 2) return 1.0

        val titleLower = title.lowercase(Locale.US)
        val bodyLower = body.lowercase(Locale.US)

        if (titleLower.contains(cleanQuery)) return 1.24
        if (bodyLower.contains(cleanQuery)) return 1.12

        // Sliding window proximity check across body tokens
        val bodyWords = bodyLower.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
        if (bodyWords.size < rawWords.size) return 1.0

        val targetSet = rawWords.toSet()
        val windowLimit = rawWords.size + 4
        for (start in bodyWords.indices) {
            if (bodyWords[start] !in targetSet) continue
            val end = minOf(bodyWords.size, start + windowLimit)
            val slice = bodyWords.subList(start, end)
            if (targetSet.all { it in slice }) {
                return 1.08
            }
        }
        return 1.0
    }

    /**
     * Piva Anti-SEO-Spam, Clickbait & Link-Farm Detector + Independent Web Authority Boost.
     */
    fun computeAntiSeoSpamMultiplier(doc: CrawledWebDocument): Double {
        var mult = 1.0
        val titleLower = doc.title.lowercase(Locale.US)
        val bodyTokens = tokenize(doc.bodyText)

        // 1. Keyword stuffing check (single term dominating > 14% of body tokens)
        if (bodyTokens.size >= 35) {
            val maxFreq = bodyTokens.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
            val stuffingRatio = maxFreq.toDouble() / bodyTokens.size.toDouble()
            if (stuffingRatio > 0.14) {
                mult *= 0.62
            }
        }

        // 2. Clickbait / low-trust SEO spam title markers
        val clickbaitPatterns = listOf(
            "you won't believe", "shocking truth", "buy cheap", "100% free hack",
            "click here now", "miracle cure", "!!!"
        )
        if (clickbaitPatterns.any { titleLower.contains(it) }) {
            mult *= 0.75
        }

        // 3. Link-farm ratio check (excessive outbound links relative to body word count)
        if (doc.outboundEdges.size > 35 && doc.wordCount < 220) {
            mult *= 0.72
        }

        // 4. Independent & reference web authority signal
        val host = doc.domain.lowercase(Locale.US)
        if (
            host.endsWith(".edu") || host.endsWith(".gov") || host.endsWith(".org") ||
            host.contains("wikipedia.org") || host.contains("mozilla.org") ||
            host.contains("github.com") || host.contains("arxiv.org") || host.contains("brave.com")
        ) {
            mult *= 1.06
        }

        return mult.coerceIn(0.45, 1.15)
    }

    /**
     * Prevents any single domain from crowding out diverse sources at the top of SERP results.
     */
    fun applyDomainDiversityReranking(sortedResults: List<HybridRankedResult>): List<HybridRankedResult> {
        if (sortedResults.size <= 2) return sortedResults
        val hostCounts = HashMap<String, Int>()
        return sortedResults.map { item ->
            val host = item.document.domain.lowercase(Locale.US).ifBlank { "unknown" }
            val seen = hostCounts.getOrDefault(host, 0)
            hostCounts[host] = seen + 1
            val diversityFactor = when (seen) {
                0 -> 1.0
                1 -> 0.86
                else -> 0.70
            }
            if (diversityFactor == 1.0) item else item.copy(
                breakdown = item.breakdown.copy(
                    finalHybridScore = item.breakdown.finalHybridScore * diversityFactor
                )
            )
        }.sortedByDescending { it.breakdown.finalHybridScore }
    }

    /**
     * Builds a strictly grounded summary citing ONLY top-K retrieved snippets as [1], [2], [3]
     * without fabricating any external facts — sanitized by BraveBotInjectionFirewall.
     */
    fun buildStrictGroundedSummary(query: String, rankedResults: List<HybridRankedResult>, topK: Int = 4): GroundedCitationSummary {
        val top = rankedResults.take(topK)
        if (top.isEmpty()) {
            return GroundedCitationSummary(
                query = query,
                summaryMarkdown = "No indexed documents matched \"$query\". Crawl a seed URL or switch to live search to populate grounded snippets.",
                citations = emptyList()
            )
        }
        val citations = top.mapIndexed { idx, res -> (idx + 1) to res.document }
        val sb = StringBuilder()
        sb.appendLine("Grounded synthesis strictly from ${top.size} retrieved Piva Bot sources for \"$query\":")
        sb.appendLine()
        top.forEachIndexed { idx, res ->
            val citeNum = idx + 1
            val rawExcerpt = res.groundedSnippet.ifBlank { res.document.bodyText.take(220) }
            val safeExcerpt = com.example.data.BraveBotInjectionFirewall
                .scanUntrustedContent(rawExcerpt, sourceLabel = res.document.domain)
                .sanitizedData
                .take(230)
            sb.appendLine("• ${res.document.title}: $safeExcerpt [$citeNum]")
        }
        return GroundedCitationSummary(
            query = query,
            summaryMarkdown = sb.toString().trim(),
            citations = citations
        )
    }

    private fun extractBestGroundedSnippet(body: String, queryTerms: List<String>): String {
        val sentences = body.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.length >= 25 }
        if (sentences.isEmpty()) return body.take(220)
        val best = sentences.maxByOrNull { s ->
            val low = s.lowercase(Locale.US)
            queryTerms.count { low.contains(it) }
        } ?: sentences.first()
        return best.take(240)
    }

    private fun isFreshnessSensitiveQuery(query: String): Boolean {
        val q = query.lowercase(Locale.US)
        val keywords = listOf("news", "latest", "today", "2026", "stock", "price", "market", "finance", "crypto", "release", "update", "tech", "ai", "election", "weather")
        return keywords.any { q.contains(it) }
    }

    private fun tokenize(text: String): List<String> =
        PivaTextIntelligenceEngine.normalizeAndStemTerms(text)
}

// ==================== 5. PIVA BOT POLITE WEB CRAWLER PIPELINE ====================

object PivaBotPoliteCrawlerPipeline {

    private val frontier = DomainPartitionedFrontierQueue(defaultPolitenessDelayMs = 1_500L)
    private val robotsCache = ConcurrentHashMap<String, RobotsDirective>()
    private val simHashIndex = ConcurrentHashMap<Long, String>()

    private val _crawledDocs = MutableStateFlow<List<CrawledWebDocument>>(buildDefaultSeedCorpus())
    val crawledDocs: StateFlow<List<CrawledWebDocument>> = _crawledDocs.asStateFlow()

    private val _linkGraphEdges = MutableStateFlow<List<DiscoveredLinkEdge>>(buildDefaultSeedEdges())
    val linkGraphEdges: StateFlow<List<DiscoveredLinkEdge>> = _linkGraphEdges.asStateFlow()

    private val _telemetry = MutableStateFlow(
        PivaBotPipelineTelemetry(
            crawledPagesCount = _crawledDocs.value.size,
            linkGraphEdgesCount = _linkGraphEdges.value.size,
            statusLog = listOf("Piva Bot ready: Domain-partitioned frontier + 64-bit SimHash + PageRank (d=0.85) + Hybrid RRF active.")
        )
    )
    val telemetry: StateFlow<PivaBotPipelineTelemetry> = _telemetry.asStateFlow()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "PivaBot/2.0 (+https://piva.search/bot; Polite Open-Web Indexer)")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("DNT", "1")
                .header("Sec-GPC", "1")
                .build()
            chain.proceed(req)
        }
        .build()

    /**
     * Parses raw robots.txt text into structured Allow/Disallow, Crawl-delay, and Sitemap directives.
     */
    fun parseRobotsTxt(domain: String, robotsBody: String): RobotsDirective {
        val disallowed = mutableListOf<String>()
        val allowed = mutableListOf<String>()
        val sitemaps = mutableListOf<String>()
        var crawlDelayMs = 1_200L
        var appliesToUs = false

        for (rawLine in robotsBody.lines()) {
            val line = rawLine.substringBefore("#").trim()
            if (line.isBlank()) continue
            val lower = line.lowercase(Locale.US)
            when {
                lower.startsWith("user-agent:") -> {
                    val ua = line.substringAfter(":").trim().lowercase(Locale.US)
                    appliesToUs = ua == "*" || ua.contains("pivabot")
                }
                lower.startsWith("sitemap:") -> {
                    val sm = line.substringAfter(":").trim()
                    if (sm.startsWith("http")) sitemaps.add(sm)
                }
                appliesToUs && lower.startsWith("disallow:") -> {
                    val p = line.substringAfter(":").trim()
                    if (p.isNotBlank()) disallowed.add(p)
                }
                appliesToUs && lower.startsWith("allow:") -> {
                    val p = line.substringAfter(":").trim()
                    if (p.isNotBlank()) allowed.add(p)
                }
                appliesToUs && lower.startsWith("crawl-delay:") -> {
                    val sec = line.substringAfter(":").trim().toDoubleOrNull()
                    if (sec != null && sec > 0) crawlDelayMs = (sec * 1000.0).toLong().coerceIn(500L, 15_000L)
                }
            }
        }
        return RobotsDirective(domain, disallowed, allowed, crawlDelayMs, sitemaps)
    }

    /**
     * Extracts URLs from standard `sitemap.xml` or `<sitemapindex>` documents.
     */
    fun parseSitemapXmlUrls(xml: String, limit: Int = 25): List<String> {
        return Regex("<loc>\\s*(https?://[^<\\s]+)\\s*</loc>", RegexOption.IGNORE_CASE)
            .findAll(xml)
            .map { it.groupValues[1].trim() }
            .distinct()
            .take(limit)
            .toList()
    }

    /**
     * Pure-Kotlin HTML document extractor honoring `<link rel="canonical">`,
     * `<meta name="robots" content="noindex, nofollow">`, H1–H3 headings, `page_age`,
     * language, Schema.org JSON-LD, outbound anchor links, and 64-bit SimHash fingerprinting.
     */
    fun extractDocumentFromHtml(requestedUrl: String, html: String): CrawledWebDocument {
        val domain = extractHost(requestedUrl)

        // 1. Canonical URL
        val canonical = Regex("<link[^>]+rel=[\"']canonical[\"'][^>]+href=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.let { resolveRelativeUrl(requestedUrl, it) }
            ?: Regex("<link[^>]+href=[\"']([^\"']+)[\"'][^>]+rel=[\"']canonical[\"']", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.let { resolveRelativeUrl(requestedUrl, it) }
            ?: requestedUrl

        // 2. Robots meta tag (noindex / nofollow)
        val metaRobots = Regex("<meta[^>]+name=[\"']robots[\"'][^>]+content=[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.lowercase(Locale.US)
            ?: Regex("<meta[^>]+content=[\"']([^\"']*)[\"'][^>]+name=[\"']robots[\"']", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.lowercase(Locale.US)
            ?: ""
        val noIndex = metaRobots.contains("noindex")
        val noFollow = metaRobots.contains("nofollow")

        // 3. Language & Schema.org JSON-LD
        val lang = Regex("<html[^>]+lang=[\"']([a-zA-Z-]+)[\"']", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.lowercase(Locale.US)?.substringBefore("-") ?: "en"
        val hasJsonLd = html.contains("application/ld+json", ignoreCase = true)

        // 4. Publication Timestamp (page_age)
        val pubDateRaw = Regex("article:published_time[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
            ?: Regex("\"datePublished\"\\s*:\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
            ?: Regex("<time[^>]+datetime=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
        val publishedMs = parseIsoDateToMillis(pubDateRaw)
        val ageDays = if (publishedMs != null) {
            ((System.currentTimeMillis() - publishedMs).coerceAtLeast(0L) / 86_400_000.0)
        } else 30.0

        // 5. Title & H1–H3 Headings
        val title = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.let { stripTags(it) }?.take(160) ?: domain
        val h1s = Regex("<h1[^>]*>([\\s\\S]*?)</h1>", RegexOption.IGNORE_CASE)
            .findAll(html).map { stripTags(it.groupValues[1]) }.filter { it.isNotBlank() }.take(8).toList()
        val h2h3s = Regex("<h[23][^>]*>([\\s\\S]*?)</h[23]>", RegexOption.IGNORE_CASE)
            .findAll(html).map { stripTags(it.groupValues[1]) }.filter { it.isNotBlank() }.take(16).toList()

        // 6. Outbound links with anchor text (only if not nofollow)
        val edges = if (noFollow) {
            emptyList()
        } else {
            Regex("<a[^>]+href=[\"']([^\"'#]+)[\"'][^>]*>([\\s\\S]*?)</a>", RegexOption.IGNORE_CASE)
                .findAll(html)
                .mapNotNull { m ->
                    val target = resolveRelativeUrl(canonical, m.groupValues[1].trim())
                    val anchor = stripTags(m.groupValues[2]).take(80)
                    if (target.startsWith("http") && target != canonical && anchor.length >= 2) {
                        DiscoveredLinkEdge(canonical, target, anchor)
                    } else null
                }
                .distinctBy { it.targetUrl }
                .take(40)
                .toList()
        }

        // 7. Clean article body text + 64-bit SimHash fingerprint
        val cleanedBody = html
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<nav[\\s\\S]*?</nav>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<footer[\\s\\S]*?</footer>", RegexOption.IGNORE_CASE), " ")
            .let { stripTags(it) }
            .take(15_000)
        val words = cleanedBody.split(Regex("\\s+")).count { it.isNotBlank() }
        val simHash = SimHash64.computeFingerprint("$title $cleanedBody")

        return CrawledWebDocument(
            url = requestedUrl,
            canonicalUrl = canonical,
            domain = extractHost(canonical),
            title = title,
            h1Headings = h1s,
            h2H3Headings = h2h3s,
            bodyText = cleanedBody,
            wordCount = words,
            language = lang,
            publishedAtMs = publishedMs,
            pageAgeDays = ageDays,
            isHttps = canonical.startsWith("https://", ignoreCase = true),
            hasSchemaJsonLd = hasJsonLd,
            noIndex = noIndex,
            noFollow = noFollow,
            simHash64 = simHash,
            outboundEdges = edges
        )
    }

    /**
     * Politely crawls a seed URL (plus discovered sitemap.xml / internal pages up to `maxPages`),
     * enforcing robots.txt, per-domain politeness delays, canonical URLs, noindex/nofollow,
     * and 64-bit SimHash near-duplicate filtering.
     */
    suspend fun runPoliteCrawlSession(seedUrl: String, maxPages: Int = 4): String = withContext(Dispatchers.IO) {
        val normalizedSeed = if (seedUrl.trim().startsWith("http")) seedUrl.trim() else "https://${seedUrl.trim()}"
        val seedHost = extractHost(normalizedSeed)
        frontier.enqueue(PoliteCrawlUrlTask(normalizedSeed, seedHost, depth = 0, priority = 100))

        // Fetch robots.txt & optionally parse sitemap.xml
        val robots = fetchOrGetRobots(seedHost)
        frontier.updateDomainDelay(seedHost, robots.crawlDelayMs)
        var sitemapsParsed = 0
        for (smUrl in robots.sitemapUrls.take(1)) {
            val smXml = fetchString(smUrl)
            if (!smXml.isNullOrBlank()) {
                sitemapsParsed++
                parseSitemapXmlUrls(smXml, limit = 8).forEach { u ->
                    frontier.enqueue(PoliteCrawlUrlTask(u, extractHost(u), depth = 1, priority = 70, discoveredFrom = smUrl))
                }
            }
        }

        var indexedNow = 0
        var dupesSkipped = 0
        var noIndexSkipped = 0
        var robotsSkipped = 0
        val logs = mutableListOf<String>()

        repeat(maxPages) {
            val (task, waitMs) = frontier.dequeueNextPolite()
            if (task == null) {
                if (waitMs in 1..2500L) {
                    delay(waitMs)
                } else return@repeat
            }
            val currentTask = task ?: frontier.dequeueNextPolite().first ?: return@repeat
            val hostRobots = fetchOrGetRobots(currentTask.domain)
            val path = runCatching { URI(currentTask.url).rawPath ?: "/" }.getOrDefault("/")
            if (!hostRobots.isAllowed(path)) {
                robotsSkipped++
                logs.add("robots.txt Disallow: ${currentTask.url}")
                return@repeat
            }
            val html = fetchString(currentTask.url) ?: return@repeat
            val extracted = extractDocumentFromHtml(currentTask.url, html)
            if (extracted.noIndex) {
                noIndexSkipped++
                logs.add("Skipped meta noindex: ${extracted.canonicalUrl}")
                return@repeat
            }
            if (SimHash64.isNearDuplicate(extracted.simHash64, simHashIndex.keys, maxHammingThreshold = 3)) {
                dupesSkipped++
                logs.add("Skipped SimHash-64 duplicate (Hamming <= 3): ${extracted.canonicalUrl}")
                return@repeat
            }

            simHashIndex[extracted.simHash64] = extracted.canonicalUrl
            _crawledDocs.update { cur ->
                listOf(extracted) + cur.filterNot { it.canonicalUrl.equals(extracted.canonicalUrl, ignoreCase = true) }
            }
            if (extracted.outboundEdges.isNotEmpty()) {
                _linkGraphEdges.update { cur -> (cur + extracted.outboundEdges).distinctBy { "${it.sourceUrl}->${it.targetUrl}" }.take(600) }
                if (currentTask.depth < 1) {
                    extracted.outboundEdges.filter { extractHost(it.targetUrl) == currentTask.domain }.take(3).forEach { e ->
                        frontier.enqueue(PoliteCrawlUrlTask(e.targetUrl, extractHost(e.targetUrl), depth = currentTask.depth + 1, priority = 60, discoveredFrom = extracted.canonicalUrl))
                    }
                }
            }
            indexedNow++
            logs.add("Indexed ${extracted.title.take(44)} (${extracted.wordCount}w • SimHash ${java.lang.Long.toHexString(extracted.simHash64).take(10)})")
        }

        val (_, prIters) = PivaHybridLinkRanker.computeIterativePageRank(_crawledDocs.value.map { it.canonicalUrl }, _linkGraphEdges.value)
        val summaryMsg = "Piva Bot finished: +$indexedNow indexed, $dupesSkipped SimHash dupes skipped, $noIndexSkipped noindex skipped, $robotsSkipped robots.txt blocked, PageRank converged in $prIters iters."
        _telemetry.update { cur ->
            cur.copy(
                queuedDomains = frontier.domainCount(),
                queuedUrls = frontier.totalQueuedUrls(),
                crawledPagesCount = _crawledDocs.value.size,
                skippedDuplicatesSimHash = cur.skippedDuplicatesSimHash + dupesSkipped,
                skippedNoIndexCount = cur.skippedNoIndexCount + noIndexSkipped,
                skippedRobotsTxtCount = cur.skippedRobotsTxtCount + robotsSkipped,
                sitemapsParsedCount = cur.sitemapsParsedCount + sitemapsParsed,
                linkGraphEdgesCount = _linkGraphEdges.value.size,
                lastPageRankIterations = prIters,
                statusLog = (listOf(summaryMsg) + logs + cur.statusLog).take(30)
            )
        }
        summaryMsg
    }

    fun queryHybridIndex(query: String): Pair<List<HybridRankedResult>, GroundedCitationSummary> {
        val (ranked, iters) = PivaHybridLinkRanker.rankHybrid(query, _crawledDocs.value, _linkGraphEdges.value)
        _telemetry.update { it.copy(lastPageRankIterations = iters) }
        val grounded = PivaHybridLinkRanker.buildStrictGroundedSummary(query, ranked, topK = 4)
        return ranked to grounded
    }

    private fun fetchOrGetRobots(host: String): RobotsDirective {
        robotsCache[host]?.let { return it }
        val body = fetchString("https://$host/robots.txt")
        val parsed = if (body != null) parseRobotsTxt(host, body) else RobotsDirective(host)
        robotsCache[host] = parsed
        return parsed
    }

    private fun fetchString(url: String): String? = runCatching {
        val activeClient = if (com.example.data.PivaTorSocks5ProxyManager.config.value.enabled) {
            com.example.data.PivaTorSocks5ProxyManager.buildTorAwareClient(
                connectTimeoutSec = 12,
                readTimeoutSec = 14,
                userAgent = "PivaBot/2.0 (+https://piva.search/bot; Polite Open-Web Indexer)"
            )
        } else {
            httpClient
        }
        activeClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string()?.take(220_000) else null
        }
    }.getOrNull()

    private fun extractHost(url: String): String =
        runCatching { (URI(url).host ?: url).removePrefix("www.").lowercase(Locale.US) }
            .getOrDefault(url.substringAfter("://").substringBefore("/").removePrefix("www.").lowercase(Locale.US))

    private fun resolveRelativeUrl(baseUrl: String, href: String): String = runCatching {
        URI(baseUrl).resolve(href).toString().substringBefore("#")
    }.getOrDefault(href)

    private fun stripTags(raw: String): String = raw
        .replace(Regex("<[^>]+>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun parseIsoDateToMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val formats = listOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd")
        for (pattern in formats) {
            runCatching {
                return SimpleDateFormat(pattern, Locale.US).parse(raw.trim())?.time
            }
        }
        return null
    }

    private fun buildDefaultSeedCorpus(): List<CrawledWebDocument> {
        val body1 = "Okapi BM25 is a probabilistic lexical ranking function used by modern search engines to estimate the relevance of web documents to a search query. When combined with field-level weighting across title, H1 headings, incoming anchor text, URL slugs, and body copy, lexical precision improves dramatically. Reciprocal Rank Fusion merges BM25 lexical rankings with semantic dense vector embeddings using 1/(60 + rank_BM25) + 1/(60 + rank_Vector) to deliver robust hybrid retrieval across both exact keywords and conceptual queries without requiring fragile linear score calibration. Search systems further enhance quality by rewarding HTTPS security, Schema.org JSON-LD structured markup, and penalizing thin pages under 150 words while applying exponential freshness time-decay for breaking news, technology releases, and financial market topics."
        val body2 = "Iterative PageRank with damping factor d = 0.85 models a random surfer traversing the World Wide Web link graph. Each directed hyperlink edge from a source page to a target page transfers a fraction of the source authority while recording descriptive anchor text. Indexing incoming anchor text provides high-signal relevance evidence because independent authors summarize target pages concisely. Polite distributed web crawlers partition their URL frontier queues by domain host, parse robots.txt and sitemap.xml files, honor canonical link tags and noindex or nofollow meta directives, enforce per-host politeness delays, and compute 64-bit SimHash fingerprints to eliminate syndicated duplicates before writing to the inverted index."
        val body3 = "Privacy-first mobile browsers block advertising networks, cross-site analytics beacons, social pixels, and browser fingerprinting scripts at the network interception layer using WebView shouldInterceptRequest matched against a compiled binary domain trie derived from EasyList and EasyPrivacy. Stripping tracking parameters such as utm_source, fbclid, and gclid prevents cross-site correlation, while encrypting user bookmarks locally on-device with zero remote server history logs guarantees verifiable zero-log privacy."
        return listOf(
            CrawledWebDocument(
                url = "https://en.wikipedia.org/wiki/Okapi_BM25",
                canonicalUrl = "https://en.wikipedia.org/wiki/Okapi_BM25",
                domain = "en.wikipedia.org",
                title = "Okapi BM25 & Reciprocal Rank Fusion Hybrid Retrieval",
                h1Headings = listOf("Okapi BM25 Field-Weighted Scoring and Semantic RRF"),
                h2H3Headings = listOf("Field Weights", "Reciprocal Rank Fusion Formula"),
                bodyText = body1,
                wordCount = body1.split(" ").size,
                language = "en",
                publishedAtMs = System.currentTimeMillis() - 3 * 86_400_000L,
                pageAgeDays = 3.0,
                isHttps = true,
                hasSchemaJsonLd = true,
                noIndex = false,
                noFollow = false,
                simHash64 = SimHash64.computeFingerprint(body1),
                outboundEdges = listOf(
                    DiscoveredLinkEdge("https://en.wikipedia.org/wiki/Okapi_BM25", "https://en.wikipedia.org/wiki/PageRank", "iterative PageRank link graph")
                )
            ),
            CrawledWebDocument(
                url = "https://en.wikipedia.org/wiki/PageRank",
                canonicalUrl = "https://en.wikipedia.org/wiki/PageRank",
                domain = "en.wikipedia.org",
                title = "PageRank Link Graph & Polite Web Crawler Architecture",
                h1Headings = listOf("Iterative PageRank d=0.85 and 64-Bit SimHash Crawlers"),
                h2H3Headings = listOf("Damping Factor", "Domain-Partitioned URL Frontier"),
                bodyText = body2,
                wordCount = body2.split(" ").size,
                language = "en",
                publishedAtMs = System.currentTimeMillis() - 5 * 86_400_000L,
                pageAgeDays = 5.0,
                isHttps = true,
                hasSchemaJsonLd = true,
                noIndex = false,
                noFollow = false,
                simHash64 = SimHash64.computeFingerprint(body2),
                outboundEdges = listOf(
                    DiscoveredLinkEdge("https://en.wikipedia.org/wiki/PageRank", "https://piva.search/privacy-architecture", "zero-log privacy browser architecture")
                )
            ),
            CrawledWebDocument(
                url = "https://piva.search/privacy-architecture",
                canonicalUrl = "https://piva.search/privacy-architecture",
                domain = "piva.search",
                title = "Piva Privacy Browser: Binary Domain Trie & Zero-Log Vault",
                h1Headings = listOf("EasyList WebView Tracker Blocking & AES Local Bookmarks"),
                h2H3Headings = listOf("Compiled Binary Domain Trie", "Zero-Log Verification"),
                bodyText = body3,
                wordCount = body3.split(" ").size,
                language = "en",
                publishedAtMs = System.currentTimeMillis() - 1 * 86_400_000L,
                pageAgeDays = 1.0,
                isHttps = true,
                hasSchemaJsonLd = true,
                noIndex = false,
                noFollow = false,
                simHash64 = SimHash64.computeFingerprint(body3),
                outboundEdges = listOf(
                    DiscoveredLinkEdge("https://piva.search/privacy-architecture", "https://en.wikipedia.org/wiki/Okapi_BM25", "BM25 hybrid semantic RRF search")
                )
            )
        )
    }

    private fun buildDefaultSeedEdges(): List<DiscoveredLinkEdge> = listOf(
        DiscoveredLinkEdge("https://en.wikipedia.org/wiki/Okapi_BM25", "https://en.wikipedia.org/wiki/PageRank", "iterative PageRank link graph"),
        DiscoveredLinkEdge("https://en.wikipedia.org/wiki/PageRank", "https://piva.search/privacy-architecture", "zero-log privacy browser architecture"),
        DiscoveredLinkEdge("https://piva.search/privacy-architecture", "https://en.wikipedia.org/wiki/Okapi_BM25", "BM25 hybrid semantic RRF search"),
        DiscoveredLinkEdge("https://developer.mozilla.org/en-US/", "https://en.wikipedia.org/wiki/PageRank", "PageRank authority ranking")
    )
}
