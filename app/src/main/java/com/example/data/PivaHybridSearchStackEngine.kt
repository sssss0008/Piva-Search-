package com.example.data

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Unified On-Device Hybrid Search & Vector Ranking Stack combining six open-source search paradigms
 * in pure, thread-safe, sub-millisecond Kotlin:
 *
 * 1. Meilisearch — Typo-tolerant (Damerau-Levenshtein 0/1/2 edits by token length) prefix search +
 *    cascading bucket ranking (`words -> typo -> proximity -> attribute [title > meta_description > headings > body > url] -> exactness`).
 * 2. Qdrant — 128-dim L2-normalized dense semantic vector store with cosine similarity & structured payload filtering.
 * 3. Typesense — Natural-language filter/sort parser + instant BM25 & dense-vector hybrid fusion + prefix search.
 * 4. Weaviate — Modular multi-field vectorization, Relative Score Fusion (`alpha` blend), and `autocut` relevance-cliff detection.
 * 5. Haystack — DocumentSplitter overlapping chunking + InMemoryBM25Retriever & EmbeddingRetriever + RRF DocumentJoiner + passage reranker.
 * 6. txtai — Lightweight concurrent multimodal embeddings database spanning text, images, audio/podcasts, and books/PDFs.
 */
object PivaHybridSearchStackEngine {

    const val VECTOR_DIM = 128

    // =========================================================================
    // 1. MEILISEARCH — TYPO-TOLERANT BUCKET CASCADE (TITLE & META_DESCRIPTION PRIORITY)
    // =========================================================================

    data class MeilisearchCascadeScore(
        val wordsMatched: Int,
        val totalTypos: Int,
        val proximityScore: Double,
        val attributePriorityScore: Double, // title (5.0) > meta_description (3.2) > headings (2.4) > body (1.4) > url (1.0)
        val exactnessScore: Double,
        val normalizedScore: Double
    )

    /**
     * Exact Meilisearch typo threshold rule:
     * - length < 5: 0 typos allowed
     * - length 5..8: 1 typo allowed
     * - length >= 9: 2 typos allowed
     */
    fun allowedTypoDistance(tokenLength: Int): Int = when {
        tokenLength < 5 -> 0
        tokenLength <= 8 -> 1
        else -> 2
    }

    /**
     * Optimal String Alignment (Damerau-Levenshtein) edit distance with early cut-off [maxDistance].
     * Handles adjacent character transpositions (e.g. "birtanika" / "pyhton" / "wikipedai") as 1 edit.
     */
    fun damerauLevenshteinBounded(a: String, b: String, maxDistance: Int = 2): Int {
        if (a == b) return 0
        val n = a.length
        val m = b.length
        if (abs(n - m) > maxDistance) return maxDistance + 1
        if (n == 0) return m
        if (m == 0) return n

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j

        for (i in 1..n) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
                if (best < rowMin) rowMin = best
            }
            if (rowMin > maxDistance) return maxDistance + 1
        }
        return dp[n][m]
    }

    /**
     * Scores a document using Meilisearch's cascading rule order with explicit priority on
     * `title` and `meta_description` above headings, body, and URL tokens.
     */
    fun scoreMeilisearchCascade(
        query: String,
        title: String,
        metaDescription: String,
        headings: String = "",
        body: String = "",
        urlOrDomain: String = ""
    ): MeilisearchCascadeScore {
        val qTokens = tokenizeClean(query)
        if (qTokens.isEmpty()) {
            return MeilisearchCascadeScore(0, 0, 0.0, 0.0, 0.0, 0.0)
        }
        val titleTokens = tokenizeClean(title)
        val metaTokens = tokenizeClean(metaDescription)
        val headingTokens = tokenizeClean(headings)
        val bodyTokens = tokenizeClean(body).take(220)
        val urlTokens = tokenizeClean(urlOrDomain)

        val fieldSpecs = listOf(
            titleTokens to 5.0,          // Highest priority: HTML <title>
            metaTokens to 3.2,           // Second priority: <meta name="description">
            headingTokens to 2.4,        // Third priority: H1-H3 headings
            bodyTokens to 1.4,           // Fourth priority: Main body text
            urlTokens to 1.0             // Fifth priority: URL / domain slug
        )

        var wordsMatched = 0
        var totalTypos = 0
        var attrPrioritySum = 0.0
        var exactMatches = 0

        for ((idx, qt) in qTokens.withIndex()) {
            val isLastToken = idx == qTokens.lastIndex
            val maxEdits = allowedTypoDistance(qt.length)
            var bestEdits = Int.MAX_VALUE
            var bestAttrWeight = 0.0
            var matchedExact = false

            for ((tokens, weight) in fieldSpecs) {
                for (dt in tokens) {
                    val edits = when {
                        dt == qt -> 0
                        isLastToken && qt.length >= 3 && dt.startsWith(qt) -> 0 // Prefix search on last token
                        maxEdits > 0 && abs(dt.length - qt.length) <= maxEdits -> damerauLevenshteinBounded(qt, dt, maxEdits)
                        else -> maxEdits + 1
                    }
                    if (edits <= maxEdits) {
                        val effectiveWeight = weight * (1.0 - edits * 0.22)
                        if (edits < bestEdits || (edits == bestEdits && effectiveWeight > bestAttrWeight)) {
                            bestEdits = edits
                            bestAttrWeight = effectiveWeight
                            matchedExact = (edits == 0 && dt == qt)
                        }
                        if (bestEdits == 0 && weight >= 5.0) break
                    }
                }
            }

            if (bestEdits <= maxEdits) {
                wordsMatched++
                totalTypos += bestEdits
                attrPrioritySum += bestAttrWeight
                if (matchedExact) exactMatches++
            }
        }

        // Proximity score across title + meta_description (minimum token span between matched query terms)
        val combinedHead = titleTokens + metaTokens
        val proximity = computeTokenProximityScore(qTokens, combinedHead)
        val phraseLower = query.trim().lowercase(Locale.US)
        val exactPhraseBonus = when {
            phraseLower.length >= 4 && title.lowercase(Locale.US).contains(phraseLower) -> 0.25
            phraseLower.length >= 4 && metaDescription.lowercase(Locale.US).contains(phraseLower) -> 0.16
            else -> 0.0
        }

        val wordRatio = wordsMatched.toDouble() / qTokens.size.toDouble()
        val typoPenalty = (totalTypos * 0.08).coerceAtMost(0.32)
        val attrNorm = (attrPrioritySum / (qTokens.size * 5.0)).coerceIn(0.0, 1.0)
        val exactNorm = (exactMatches.toDouble() / qTokens.size.toDouble()).coerceIn(0.0, 1.0)
        val normalized = (
            wordRatio * 0.34 +
                attrNorm * 0.34 +
                proximity * 0.14 +
                exactNorm * 0.18 +
                exactPhraseBonus -
                typoPenalty
            ).coerceIn(0.0, 1.0)

        return MeilisearchCascadeScore(
            wordsMatched = wordsMatched,
            totalTypos = totalTypos,
            proximityScore = proximity,
            attributePriorityScore = attrNorm,
            exactnessScore = exactNorm,
            normalizedScore = normalized
        )
    }

    private fun computeTokenProximityScore(qTokens: List<String>, docTokens: List<String>): Double {
        if (qTokens.size <= 1 || docTokens.isEmpty()) return if (qTokens.size == 1 && docTokens.any { it == qTokens[0] }) 1.0 else 0.0
        val positions = qTokens.map { qt ->
            docTokens.indices.filter { idx ->
                val dt = docTokens[idx]
                dt == qt || (qt.length >= 5 && damerauLevenshteinBounded(qt, dt, 1) <= 1)
            }
        }
        var pairCount = 0
        var sumProx = 0.0
        for (i in 0 until positions.size - 1) {
            val aList = positions[i]
            val bList = positions[i + 1]
            if (aList.isEmpty() || bList.isEmpty()) continue
            var minDist = Int.MAX_VALUE
            for (pa in aList) {
                for (pb in bList) {
                    val d = abs(pb - pa)
                    if (d < minDist) minDist = d
                }
            }
            if (minDist < Int.MAX_VALUE) {
                pairCount++
                sumProx += 1.0 / (1.0 + max(0, minDist - 1) * 0.45)
            }
        }
        return if (pairCount == 0) 0.0 else (sumProx / (qTokens.size - 1).toDouble()).coerceIn(0.0, 1.0)
    }

    // =========================================================================
    // 2. QDRANT — 128-DIM DENSE VECTOR SEARCH & STRUCTURED PAYLOAD FILTERING
    // =========================================================================

    data class QdrantPayloadFilter(
        val minDomainAuthority: Int? = null,
        val requiredDomain: String? = null,
        val excludedDomains: Set<String> = emptySet(),
        val requiredYearMin: Int? = null,
        val contentTypesAny: Set<String> = emptySet(),
        val tagsAny: Set<String> = emptySet()
    )

    data class QdrantPoint(
        val id: String,
        val vector: FloatArray,
        val domain: String,
        val domainAuthority: Int,
        val contentType: String = "web",
        val publishedYear: Int? = null,
        val tags: Set<String> = emptySet(),
        val title: String = "",
        val snippet: String = ""
    )

    private val SEMANTIC_CONCEPT_CLUSTERS: Map<String, List<String>> = mapOf(
        "finance" to listOf("stock", "invest", "investing", "market", "interest", "bank", "gdp", "inflation", "economy", "trading", "crypto", "etf", "bond", "dividend", "tax"),
        "health" to listOf("symptom", "treatment", "disease", "medicine", "doctor", "hospital", "clinic", "vaccine", "diabetes", "cancer", "heart", "nutrition", "therapy"),
        "coding" to listOf("code", "programming", "tutorial", "api", "kotlin", "python", "javascript", "rust", "java", "react", "android", "git", "algorithm", "database", "sql", "compiler"),
        "science" to listOf("quantum", "physics", "biology", "chemistry", "space", "planet", "nasa", "climate", "energy", "solar", "atom", "genetics", "evolution", "astronomy"),
        "encyclopedia" to listOf("history", "geography", "country", "capital", "population", "biography", "definition", "overview", "culture", "government", "wikipedia", "britannica"),
        "media_visual" to listOf("photo", "image", "picture", "wallpaper", "illustration", "diagram", "chart", "map", "portrait", "landscape", "art", "architecture", "sunset", "mountain"),
        "audio_podcast" to listOf("podcast", "episode", "interview", "audio", "music", "song", "transcript", "lecture", "audiobook", "radio", "speech", "talk"),
        "places_maps" to listOf("map", "directions", "near", "nearby", "restaurant", "hotel", "hospital", "airport", "city", "street", "address", "location", "route", "park"),
        "books_pdf" to listOf("book", "ebook", "pdf", "chapter", "novel", "author", "textbook", "manual", "handbook", "guide", "literature", "library")
    )

    private val TERM_TO_CLUSTER: Map<String, String> by lazy {
        buildMap {
            for ((cluster, terms) in SEMANTIC_CONCEPT_CLUSTERS) {
                for (t in terms) put(t, cluster)
            }
        }
    }

    /**
     * Encodes arbitrary text into an L2-normalized 128-dim dense semantic vector combining:
     * - Word-stem projections (exact lexical concepts)
     * - Character 3-gram subword hashing (morphological & typo resilience)
     * - Cross-vocabulary semantic concept cluster projections
     */
    fun encodeDenseVector128(text: String): FloatArray {
        val vec = FloatArray(VECTOR_DIM)
        val tokens = tokenizeClean(text)
        if (tokens.isEmpty()) return vec

        for (tok in tokens.take(160)) {
            val stem = Bm25RankingEngine.stemWord(tok)
            projectFeature(vec, "w:$stem", 1.45f)
            // Character 3-grams for typo tolerance & prefix/subword generalization
            if (tok.length >= 3) {
                val padded = "^$tok$"
                val maxG = min(padded.length - 3, 14)
                for (i in 0..maxG) {
                    projectFeature(vec, "g:${padded.substring(i, i + 3)}", 0.55f)
                }
            }
            // Semantic concept cluster projection
            TERM_TO_CLUSTER[tok]?.let { cluster -> projectFeature(vec, "c:$cluster", 1.15f) }
            TERM_TO_CLUSTER[stem]?.let { cluster -> projectFeature(vec, "c:$cluster", 0.90f) }
        }
        return normalizeL2(vec)
    }

    private fun projectFeature(vec: FloatArray, feature: String, weight: Float) {
        val h1 = fnv1aHash(feature)
        val idx1 = ((h1 and 0x7FFFFFFF) % VECTOR_DIM)
        val sign1 = if ((h1 and 1) == 0) 1f else -1f
        vec[idx1] += sign1 * weight

        val h2 = fnv1aHash("2:$feature")
        val idx2 = ((h2 and 0x7FFFFFFF) % VECTOR_DIM)
        val sign2 = if ((h2 and 2) == 0) 1f else -1f
        vec[idx2] += sign2 * (weight * 0.65f)
    }

    private fun fnv1aHash(s: String): Int {
        var hash = -2128831035
        for (i in s.indices) {
            hash = hash xor s[i].code
            hash *= 16777619
        }
        return hash
    }

    fun normalizeL2(v: FloatArray): FloatArray {
        var normSq = 0.0
        for (x in v) normSq += (x * x).toDouble()
        if (normSq <= 1e-12) return v
        val inv = (1.0 / sqrt(normSq)).toFloat()
        for (i in v.indices) v[i] *= inv
        return v
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0
        for (i in a.indices) dot += (a[i] * b[i]).toDouble()
        return dot.coerceIn(-1.0, 1.0)
    }

    fun matchesQdrantFilter(point: QdrantPoint, filter: QdrantPayloadFilter): Boolean {
        if (filter.minDomainAuthority != null && point.domainAuthority < filter.minDomainAuthority) return false
        if (!filter.requiredDomain.isNullOrBlank()) {
            val req = filter.requiredDomain.lowercase(Locale.US).removePrefix("www.")
            val dom = point.domain.lowercase(Locale.US).removePrefix("www.")
            if (dom != req && !dom.endsWith(".$req")) return false
        }
        if (filter.excludedDomains.isNotEmpty()) {
            val dom = point.domain.lowercase(Locale.US).removePrefix("www.")
            if (filter.excludedDomains.any { dom == it || dom.endsWith(".$it") }) return false
        }
        if (filter.requiredYearMin != null && point.publishedYear != null && point.publishedYear < filter.requiredYearMin) {
            return false
        }
        if (filter.contentTypesAny.isNotEmpty() && point.contentType.lowercase(Locale.US) !in filter.contentTypesAny) {
            return false
        }
        if (filter.tagsAny.isNotEmpty() && point.tags.none { it.lowercase(Locale.US) in filter.tagsAny }) {
            return false
        }
        return true
    }

    fun searchQdrantPoints(
        queryVector: FloatArray,
        points: List<QdrantPoint>,
        filter: QdrantPayloadFilter = QdrantPayloadFilter(),
        topK: Int = 20
    ): List<Pair<QdrantPoint, Double>> {
        return points
            .asSequence()
            .filter { matchesQdrantFilter(it, filter) }
            .map { pt -> pt to cosineSimilarity(queryVector, pt.vector).coerceAtLeast(0.0) }
            .sortedByDescending { it.second }
            .take(topK)
            .toList()
    }

    // =========================================================================
    // 3. TYPESENSE — NATURAL LANGUAGE QUERY PARSER & HYBRID BM25 + VECTOR FUSION
    // =========================================================================

    data class TypesenseParsedNlQuery(
        val cleanedSearchQuery: String,
        val extractedMinYear: Int? = null,
        val preferLatestSort: Boolean = false,
        val requestedFileType: String? = null,
        val preferOfficialAuthority: Boolean = false,
        val hybridAlpha: Double = 0.45 // weight on vector vs sparse BM25
    )

    fun parseTypesenseNaturalLanguageQuery(rawQuery: String): TypesenseParsedNlQuery {
        val lower = rawQuery.trim().lowercase(Locale.US)
        val yearMatch = Regex("""\b(202[0-9]|201[5-9])\b""").find(lower)
        val explicitMinYear = when {
            lower.contains("since 202") || lower.contains("after 202") || lower.contains("from 202") ->
                yearMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
            lower.contains("latest") || lower.contains("newest") || lower.contains("recent") -> 2025
            else -> null
        }
        val preferLatest = lower.contains("latest") || lower.contains("newest") ||
            lower.contains("today") || lower.contains("breaking") || lower.contains("2026")
        val fileType = when {
            Regex("""\bpdf\b""").containsMatchIn(lower) -> "pdf"
            Regex("""\b(ebook|epub|book)\b""").containsMatchIn(lower) -> "book"
            Regex("""\b(podcast|audio|mp3)\b""").containsMatchIn(lower) -> "audio"
            else -> null
        }
        val preferOfficial = lower.contains("official") || lower.contains("documentation") ||
            lower.contains("docs") || lower.contains("gov")

        // Adaptive alpha: semantic/conceptual queries lean higher on dense vector, exact keyword/brand queries lean higher on BM25
        val wordCount = tokenizeClean(rawQuery).size
        val alpha = when {
            wordCount >= 6 -> 0.55
            wordCount >= 3 -> 0.45
            else -> 0.32
        }

        val cleaned = rawQuery.trim()
            .replace(Regex("""(?i)\b(please|show me|find me|search for)\b"""), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { rawQuery.trim() }

        return TypesenseParsedNlQuery(
            cleanedSearchQuery = cleaned,
            extractedMinYear = explicitMinYear,
            preferLatestSort = preferLatest,
            requestedFileType = fileType,
            preferOfficialAuthority = preferOfficial,
            hybridAlpha = alpha
        )
    }

    // =========================================================================
    // 4. WEAVIATE — MODULAR HYBRID RSF + AUTOCUT RELEVANCE CLIFF DETECTION
    // =========================================================================

    /**
     * Weaviate Relative Score Fusion (RSF): min-max normalizes sparse (BM25/Meilisearch) and
     * dense (Qdrant/Weaviate modular vector) scores into [0, 1] before alpha-blending so neither
     * modality distorts the other's scale.
     */
    fun computeWeaviateRelativeScoreFusion(
        sparseScores: List<Double>,
        denseScores: List<Double>,
        alpha: Double = 0.50
    ): List<Double> {
        if (sparseScores.isEmpty() || sparseScores.size != denseScores.size) return emptyList()
        val sMin = sparseScores.minOrNull() ?: 0.0
        val sMax = sparseScores.maxOrNull() ?: 1.0
        val dMin = denseScores.minOrNull() ?: 0.0
        val dMax = denseScores.maxOrNull() ?: 1.0
        val sSpan = (sMax - sMin).takeIf { it > 1e-6 } ?: 1.0
        val dSpan = (dMax - dMin).takeIf { it > 1e-6 } ?: 1.0
        val clampedAlpha = alpha.coerceIn(0.0, 1.0)
        return List(sparseScores.size) { i ->
            val sNorm = ((sparseScores[i] - sMin) / sSpan).coerceIn(0.0, 1.0)
            val dNorm = ((denseScores[i] - dMin) / dSpan).coerceIn(0.0, 1.0)
            (1.0 - clampedAlpha) * sNorm + clampedAlpha * dNorm
        }
    }

    /**
     * Weaviate `autocut(jumps)` detector: given descending scores, returns the index of the
     * largest relevance cliff (jump) so highly relevant top-cluster results are separated cleanly
     * from low-relevance tail noise.
     */
    fun detectWeaviateAutocutIndex(descendingScores: List<Double>, minKeep: Int = 5): Int {
        if (descendingScores.size <= minKeep) return descendingScores.size
        var maxDrop = 0.0
        var cutIdx = descendingScores.size
        for (i in minKeep until descendingScores.size) {
            val drop = descendingScores[i - 1] - descendingScores[i]
            if (drop > maxDrop && drop > 0.14) {
                maxDrop = drop
                cutIdx = i
            }
        }
        return cutIdx
    }

    // =========================================================================
    // 5. HAYSTACK — DOCUMENT SPLITTER + HYBRID RETRIEVER + RRF JOINER + PASSAGE RANKER
    // =========================================================================

    data class HaystackDocumentChunk(
        val docId: String,
        val chunkIndex: Int,
        val title: String,
        val content: String,
        val bm25Score: Double = 0.0,
        val vectorScore: Double = 0.0,
        val rrfScore: Double = 0.0
    )

    fun splitDocumentIntoChunks(
        docId: String,
        title: String,
        text: String,
        chunkWords: Int = 85,
        overlapWords: Int = 20
    ): List<HaystackDocumentChunk> {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isBlank()) return emptyList()
        val words = clean.split(" ")
        if (words.size <= chunkWords) {
            return listOf(HaystackDocumentChunk(docId, 0, title, clean))
        }
        val step = (chunkWords - overlapWords).coerceAtLeast(20)
        val chunks = mutableListOf<HaystackDocumentChunk>()
        var start = 0
        var idx = 0
        while (start < words.size && chunks.size < 24) {
            val end = min(start + chunkWords, words.size)
            chunks.add(
                HaystackDocumentChunk(
                    docId = docId,
                    chunkIndex = idx++,
                    title = title,
                    content = words.subList(start, end).joinToString(" ")
                )
            )
            if (end >= words.size) break
            start += step
        }
        return chunks
    }

    /**
     * Full Haystack RAG pipeline: splits documents into overlapping chunks, runs both
     * InMemoryBM25Retriever and Dense EmbeddingRetriever, merges with RRF DocumentJoiner,
     * and returns the top-ranked passages.
     */
    fun runHaystackHybridPassageRetrieval(
        query: String,
        documents: List<Triple<String, String, String>>, // (docId, title, fullText)
        topK: Int = 5
    ): List<HaystackDocumentChunk> {
        if (query.isBlank() || documents.isEmpty()) return emptyList()
        val allChunks = documents.flatMap { (id, title, text) ->
            splitDocumentIntoChunks(id, title, text)
        }
        if (allChunks.isEmpty()) return emptyList()

        val qTokens = tokenizeClean(query)
        val qVec = encodeDenseVector128(query)
        val avgLen = allChunks.map { tokenizeClean(it.content).size.coerceAtLeast(1) }.average().coerceAtLeast(20.0)

        // Compute DF across chunks for BM25
        val df = HashMap<String, Int>()
        val chunkTokenLists = allChunks.map { tokenizeClean("${it.title} ${it.content}") }
        for (toks in chunkTokenLists) {
            for (u in toks.toSet()) df[u] = (df[u] ?: 0) + 1
        }
        val n = allChunks.size.toDouble()

        val scored = allChunks.mapIndexed { idx, chunk ->
            val toks = chunkTokenLists[idx]
            val tf = HashMap<String, Int>()
            for (t in toks) tf[t] = (tf[t] ?: 0) + 1
            var bm25 = 0.0
            for (qt in qTokens) {
                val freq = (tf[qt] ?: 0).toDouble()
                if (freq > 0.0) {
                    val docFreq = (df[qt] ?: 1).toDouble()
                    val idf = ln(1.0 + (n - docFreq + 0.5) / (docFreq + 0.5))
                    val k1 = 1.5
                    val b = 0.75
                    bm25 += idf * ((freq * (k1 + 1.0)) / (freq + k1 * (1.0 - b + b * (toks.size / avgLen))))
                }
            }
            val vecSim = cosineSimilarity(qVec, encodeDenseVector128("${chunk.title} ${chunk.content}")).coerceAtLeast(0.0)
            chunk.copy(bm25Score = bm25, vectorScore = vecSim)
        }

        // DocumentJoiner via Reciprocal Rank Fusion (k = 60)
        val bm25Ranks = scored.indices.sortedByDescending { scored[it].bm25Score }
            .withIndex().associate { (rank, idx) -> idx to (rank + 1) }
        val vecRanks = scored.indices.sortedByDescending { scored[it].vectorScore }
            .withIndex().associate { (rank, idx) -> idx to (rank + 1) }

        return scored.mapIndexed { idx, chunk ->
            val rB = bm25Ranks[idx] ?: (scored.size + 1)
            val rV = vecRanks[idx] ?: (scored.size + 1)
            val rrf = (1.0 / (60.0 + rB)) + (1.0 / (60.0 + rV)) + (chunk.vectorScore * 0.015)
            chunk.copy(rrfScore = rrf)
        }.sortedByDescending { it.rrfScore }.take(topK)
    }

    // =========================================================================
    // 6. TXTAI — LIGHTWEIGHT MULTIMODAL EMBEDDINGS DATABASE (TEXT / IMAGE / AUDIO / BOOK)
    // =========================================================================

    enum class TxtaiModality { TEXT, IMAGE, AUDIO, BOOK, PLACE }

    data class TxtaiRecord(
        val id: String,
        val modality: TxtaiModality,
        val title: String,
        val text: String,
        val url: String,
        val vector: FloatArray
    )

    private const val MAX_TXTAI_ENTRIES = 600
    private val txtaiStore = ConcurrentHashMap<String, TxtaiRecord>()

    fun upsertTxtaiRecord(
        id: String,
        modality: TxtaiModality,
        title: String,
        text: String,
        url: String
    ) {
        if (id.isBlank() || (title.isBlank() && text.isBlank())) return
        if (txtaiStore.size >= MAX_TXTAI_ENTRIES) {
            val evictKey = txtaiStore.keys().takeIf { it.hasMoreElements() }?.nextElement()
            if (evictKey != null) txtaiStore.remove(evictKey)
        }
        val vec = encodeDenseVector128("$title $text")
        txtaiStore[id] = TxtaiRecord(id, modality, title.take(180), text.take(400), url, vec)
    }

    fun searchTxtaiEmbeddings(
        query: String,
        modality: TxtaiModality? = null,
        topK: Int = 10
    ): List<Pair<TxtaiRecord, Double>> {
        if (query.isBlank() || txtaiStore.isEmpty()) return emptyList()
        val qVec = encodeDenseVector128(query)
        return txtaiStore.values
            .asSequence()
            .filter { modality == null || it.modality == modality }
            .map { rec -> rec to cosineSimilarity(qVec, rec.vector).coerceAtLeast(0.0) }
            .filter { it.second > 0.08 }
            .sortedByDescending { it.second }
            .take(topK)
            .toList()
    }

    fun txtaiIndexedCount(): Int = txtaiStore.size

    // =========================================================================
    // UNIFIED HYBRID RANKING CALIBRATION (WIRED DIRECTLY INTO PivaSearchRankerV6)
    // =========================================================================

    data class UnifiedHybridRankingSignal(
        val siteId: String,
        val meilisearchScore: Double,
        val qdrantCosine: Double,
        val weaviateRsfScore: Double,
        val haystackPassageScore: Double,
        val isAboveAutocut: Boolean,
        val calibrationMultiplier: Double
    )

    /**
     * Evaluates the top candidate pool using ALL 6 engines together:
     * Meilisearch (`title` + `meta_description` typo-tolerant cascade) +
     * Qdrant (128-dim dense vector cosine) +
     * Typesense (NL query filter/alpha parser) +
     * Weaviate (modular multi-field RSF + autocut cliff) +
     * Haystack (full-body chunked passage matching) +
     * txtai (indexes top pages into local multimodal embeddings DB).
     */
    fun evaluateCandidatesWithUnifiedHybridStack(
        rawQuery: String,
        candidates: List<WebsiteSearchResult>,
        bodyBySiteId: Map<String, String> = emptyMap()
    ): Map<String, UnifiedHybridRankingSignal> {
        if (rawQuery.isBlank() || candidates.isEmpty()) return emptyMap()

        val nlParsed = parseTypesenseNaturalLanguageQuery(rawQuery)
        val effectiveQuery = nlParsed.cleanedSearchQuery
        val queryVec = encodeDenseVector128(effectiveQuery)

        val meiliScores = ArrayList<Double>(candidates.size)
        val denseScores = ArrayList<Double>(candidates.size)
        val passageScores = ArrayList<Double>(candidates.size)

        for (site in candidates) {
            val fcScrape = com.example.data.remote.PivaFirecrawlEngine.getCachedScrape(site.url)
            val realTitle = fcScrape?.metadata?.title?.takeIf { it.length >= 6 } ?: site.title
            val realMeta = fcScrape?.metadata?.description?.takeIf { it.length >= 24 } ?: site.snippet
            val fullBody = bodyBySiteId[site.id].orEmpty()

            // 1. Meilisearch typo-tolerant cascade with explicit title > meta_description priority
            val meili = scoreMeilisearchCascade(
                query = effectiveQuery,
                title = realTitle,
                metaDescription = realMeta,
                headings = site.tags.joinToString(" "),
                body = fullBody.take(1600),
                urlOrDomain = "${site.domain} ${site.url}"
            )
            meiliScores.add(meili.normalizedScore)

            // 2. Qdrant + Weaviate modular multi-field dense semantic vector similarity
            val titleVec = encodeDenseVector128(realTitle)
            val metaVec = encodeDenseVector128("$realMeta ${fullBody.take(700)}")
            val titleCos = cosineSimilarity(queryVec, titleVec).coerceAtLeast(0.0)
            val metaCos = cosineSimilarity(queryVec, metaVec).coerceAtLeast(0.0)
            val modularCos = (titleCos * 0.62 + metaCos * 0.38).coerceIn(0.0, 1.0)
            denseScores.add(modularCos)

            // 3. Haystack fast chunked passage match for long crawled documents
            val passageScore = if (fullBody.length >= 260) {
                val topChunk = runHaystackHybridPassageRetrieval(
                    query = effectiveQuery,
                    documents = listOf(Triple(site.id, realTitle, fullBody.take(2400))),
                    topK = 1
                ).firstOrNull()
                if (topChunk != null) (topChunk.vectorScore * 0.7 + min(topChunk.bm25Score / 8.0, 1.0) * 0.3).coerceIn(0.0, 1.0) else 0.0
            } else {
                modularCos * 0.5
            }
            passageScores.add(passageScore)

            // 4. Index top authoritative docs into txtai lightweight embeddings DB
            if (site.score.totalScore >= 55.0) {
                upsertTxtaiRecord(
                    id = "web_${site.url.hashCode()}",
                    modality = TxtaiModality.TEXT,
                    title = realTitle,
                    text = realMeta,
                    url = site.url
                )
            }
        }

        // 5. Weaviate Relative Score Fusion (RSF) + Autocut cliff detection
        val rsfScores = computeWeaviateRelativeScoreFusion(
            sparseScores = meiliScores,
            denseScores = denseScores,
            alpha = nlParsed.hybridAlpha
        )
        val sortedRsf = rsfScores.sortedDescending()
        val autocutIdx = detectWeaviateAutocutIndex(sortedRsf, minKeep = 8)
        val autocutThreshold = sortedRsf.getOrNull(autocutIdx - 1) ?: 0.0

        val out = HashMap<String, UnifiedHybridRankingSignal>(candidates.size * 2)
        for (i in candidates.indices) {
            val site = candidates[i]
            val m = meiliScores[i]
            val d = denseScores[i]
            val rsf = rsfScores[i]
            val p = passageScores[i]
            val aboveCut = rsf >= autocutThreshold - 1e-6

            // Typesense NL recency / official micro-boost
            val yearBonus = if (nlParsed.extractedMinYear != null) {
                val yr = Regex("""(202[0-9])""").find("${site.publishedHint} ${site.title}")?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (yr != null && yr >= nlParsed.extractedMinYear) 0.06 else 0.0
            } else 0.0
            val autocutAdj = if (aboveCut) 0.03 else -0.05

            val multiplier = (0.84 + (m * 0.18) + (d * 0.12) + (rsf * 0.12) + (p * 0.06) + yearBonus + autocutAdj)
                .coerceIn(0.78, 1.34)

            out[site.id] = UnifiedHybridRankingSignal(
                siteId = site.id,
                meilisearchScore = m,
                qdrantCosine = d,
                weaviateRsfScore = rsf,
                haystackPassageScore = p,
                isAboveAutocut = aboveCut,
                calibrationMultiplier = multiplier
            )
        }
        return out
    }

    private fun tokenizeClean(text: String): List<String> =
        text.lowercase(Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
}
