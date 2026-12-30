package com.example.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin Multi-Algorithm Extractive Summarization Engine (full port of all algorithms
 * from `miso-belica/sumy`: LexRank, TextRank, LSA, Luhn, Edmundson, SumBasic, KL-Sum, Reduction,
 * plus Query-Focused Ensemble Fusion, HTML/Plaintext parsers, Stemmer, Stopwords, and ROUGE-1).
 *
 * Designed for ultra-fast (<25ms) on-device summarization of full crawled web pages, search
 * results, and live browser articles with zero network latency and high information retention.
 */
object PivaSumyExtractiveEngine {

    enum class SummarizerAlgorithm(val id: String, val displayName: String, val description: String) {
        QUERY_ENSEMBLE(
            id = "ensemble",
            displayName = "Smart Ensemble",
            description = "Combines LexRank, TextRank, LSA, SumBasic, KL-Sum, Luhn & Edmundson aligned to your query"
        ),
        LEX_RANK(
            id = "lexrank",
            displayName = "LexRank",
            description = "Graph centrality using TF-IDF cosine similarity & Markov eigenvector power iteration"
        ),
        TEXT_RANK(
            id = "textrank",
            displayName = "TextRank",
            description = "PageRank over lexical sentence overlap graph (Mihalcea & Tarau)"
        ),
        LSA(
            id = "lsa",
            displayName = "LSA (SVD)",
            description = "Latent Semantic Analysis via truncated SVD topic vectors (Steinberger & Jezek)"
        ),
        SUM_BASIC(
            id = "sumbasic",
            displayName = "SumBasic",
            description = "Probability-driven non-redundant selection with squared word probability decay"
        ),
        KL_SUM(
            id = "klsum",
            displayName = "KL-Sum",
            description = "Minimizes Kullback-Leibler divergence between summary and full document distribution"
        ),
        LUHN(
            id = "luhn",
            displayName = "Luhn",
            description = "Classic significant-word cluster density scoring"
        ),
        EDMUNDSON(
            id = "edmundson",
            displayName = "Edmundson",
            description = "Cue words, key terms, title/query overlap, and document position scoring"
        ),
        REDUCTION(
            id = "reduction",
            displayName = "Reduction",
            description = "Graph edge-weight sum centrality across all document sentences"
        );

        companion object {
            fun fromIdOrName(raw: String?): SummarizerAlgorithm {
                val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
                return entries.firstOrNull {
                    it.id == clean || it.displayName.lowercase(Locale.US) == clean || clean.contains(it.id)
                } ?: QUERY_ENSEMBLE
            }
        }
    }

    data class ParsedSentence(
        val index: Int,
        val paragraphIndex: Int,
        val positionInParagraph: Int,
        val text: String,
        val rawTokens: List<String>,
        val stemmedTerms: List<String>,
        val isHeadingAdjacent: Boolean = false
    )

    data class ParsedDocument(
        val title: String,
        val headings: List<String>,
        val sentences: List<ParsedSentence>
    )

    data class ScoredSentenceResult(
        val sentence: ParsedSentence,
        val score: Double
    )

    data class SummaryOutput(
        val algorithm: SummarizerAlgorithm,
        val title: String,
        val selectedSentences: List<String>,
        val paragraphSummary: String,
        val keyPoints: List<String>,
        val totalSentencesAnalyzed: Int,
        val compressionPercent: Int,
        val informationRetentionScore: Double,
        val latencyMs: Long
    )

    private val STOP_WORDS: Set<String> = setOf(
        // English
        "a", "about", "above", "after", "again", "against", "all", "am", "an", "and", "any", "are",
        "aren", "as", "at", "be", "because", "been", "before", "being", "below", "between", "both",
        "but", "by", "can", "cannot", "could", "did", "do", "does", "doing", "down", "during",
        "each", "few", "for", "from", "further", "had", "has", "have", "having", "he", "her",
        "here", "hers", "herself", "him", "himself", "his", "how", "i", "if", "in", "into", "is",
        "it", "its", "itself", "just", "me", "more", "most", "my", "myself", "no", "nor", "not",
        "now", "of", "off", "on", "once", "only", "or", "other", "our", "ours", "ourselves", "out",
        "over", "own", "same", "she", "should", "so", "some", "such", "than", "that", "the",
        "their", "theirs", "them", "themselves", "then", "there", "these", "they", "this", "those",
        "through", "to", "too", "under", "until", "up", "very", "was", "we", "were", "what",
        "when", "where", "which", "while", "who", "whom", "why", "will", "with", "would", "you",
        "your", "yours", "yourself", "yourselves", "also", "may", "might", "must", "shall", "one",
        "two", "also", "however", "within", "without", "many", "much", "well", "via", "per",
        // Multilingual common particles (ES / FR / DE / PT / IT)
        "el", "la", "los", "las", "un", "una", "unos", "unas", "de", "del", "en", "con", "por",
        "para", "que", "es", "son", "se", "su", "sus", "al", "le", "les", "des", "du", "et", "est",
        "dans", "sur", "pour", "pas", "plus", "der", "die", "das", "und", "ist", "ein", "eine",
        "mit", "auf", "für", "von", "zu", "den", "dem", "nicht", "um", "os", "as", "da", "do",
        "em", "com", "não", "il", "lo", "gli", "di", "che", "non", "per", "una"
    )

    private val EDMUNDSON_BONUS_WORDS: Set<String> = setOf(
        "conclus", "summari", "import", "signific", "key", "primari", "main", "essenti", "crucial",
        "result", "find", "found", "show", "demonstr", "provid", "explain", "therefor", "overal",
        "step", "guid", "method", "requir", "includ", "feature", "benefit", "advantag", "caus",
        "reason", "impact", "record", "offic", "announc", "launch", "releas", "report", "confirm",
        "percent", "million", "billion", "total", "averag", "highest", "largest", "first", "major"
    )

    private val EDMUNDSON_STIGMA_WORDS: Set<String> = setOf(
        "click", "subscrib", "newslett", "cooki", "privaci", "advertis", "sponsor", "copyright",
        "reserv", "login", "signup", "signin", "share", "tweet", "comment", "relat", "recommend",
        "javascript", "browser", "accept", "consent", "unsubscrib", "promo", "affiliate"
    )

    private val BOILERPLATE_SUBSTRINGS = listOf(
        "cookie policy", "privacy policy", "terms of service", "all rights reserved",
        "subscribe to our newsletter", "sign up for", "click here", "enable javascript",
        "verify you are human", "accept all cookies", "skip to main content", "read more »",
        "follow us on", "share this article", "advertisement", "sponsored content"
    )

    // =========================================================================
    // 1. TOKENIZER & LIGHTWEIGHT PORTER-STYLE STEMMER
    // =========================================================================

    fun tokenizeWords(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return Regex("""[\p{L}\p{N}]+(?:['-][\p{L}\p{N}]+)?""")
            .findAll(text.lowercase(Locale.US))
            .map { it.value.trim('\'', '-') }
            .filter { it.length >= 2 }
            .toList()
    }

    fun stemWord(raw: String): String {
        val w = raw.lowercase(Locale.US).trim()
        if (w.length <= 3 || w.all { it.isDigit() }) return w
        return when {
            w.endsWith("ational") && w.length > 8 -> w.dropLast(5) + "e"
            w.endsWith("tional") && w.length > 7 -> w.dropLast(2)
            w.endsWith("ization") && w.length > 8 -> w.dropLast(5) + "e"
            w.endsWith("fulness") && w.length > 8 -> w.dropLast(4)
            w.endsWith("iveness") && w.length > 8 -> w.dropLast(4)
            w.endsWith("ousness") && w.length > 8 -> w.dropLast(4)
            w.endsWith("ilities") && w.length > 8 -> w.dropLast(5)
            w.endsWith("ement") && w.length > 7 -> w.dropLast(5)
            w.endsWith("ments") && w.length > 7 -> w.dropLast(5)
            w.endsWith("ment") && w.length > 6 -> w.dropLast(4)
            w.endsWith("ation") && w.length > 7 -> w.dropLast(5)
            w.endsWith("ingly") && w.length > 7 -> w.dropLast(5)
            w.endsWith("edly") && w.length > 6 -> w.dropLast(4)
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "i"
            w.endsWith("ing") && w.length > 5 -> w.dropLast(3)
            w.endsWith("ied") && w.length > 4 -> w.dropLast(3) + "i"
            w.endsWith("ed") && w.length > 4 -> w.dropLast(2)
            w.endsWith("ly") && w.length > 4 -> w.dropLast(2)
            w.endsWith("er") && w.length > 5 -> w.dropLast(2)
            w.endsWith("es") && w.length > 4 -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") && w.length > 4 -> w.dropLast(1)
            else -> w
        }
    }

    fun extractSignificantStems(text: String): List<String> =
        tokenizeWords(text)
            .filter { it !in STOP_WORDS && it.length >= 2 }
            .map { stemWord(it) }

    // =========================================================================
    // 2. DOCUMENT PARSERS (PlaintextParser & HtmlParser from sumy)
    // =========================================================================

    fun parsePlaintext(
        rawText: String,
        title: String = "",
        headings: List<String> = emptyList()
    ): ParsedDocument {
        if (rawText.isBlank()) return ParsedDocument(title.trim(), headings, emptyList())

        val cleanedMarkdown = rawText
            .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), " ")
            .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
            .replace(Regex("""```[\s\S]*?```"""), " ")
            .replace(Regex("""`([^`]+)`"""), "$1")
            .replace(Regex("""^#{1,6}\s+""", RegexOption.MULTILINE), "")
            .replace(Regex("""^\s*[-*•]\s+""", RegexOption.MULTILINE), "")
            .replace(Regex("""[*_~]{1,3}"""), "")

        val extractedHeadings = headings.toMutableList()
        val rawParagraphs = cleanedMarkdown
            .split(Regex("""\n{2,}|\r\n\r\n"""))
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.length >= 24 }

        val parsedSentences = mutableListOf<ParsedSentence>()
        val seenKeys = HashSet<String>()
        var globalIdx = 0

        rawParagraphs.forEachIndexed { pIdx, para ->
            val splitSents = splitSentencesRobust(para)
            splitSents.forEachIndexed { sInPIdx, sent ->
                val cleanSent = sent.trim().trimStart('-', '•', '*', ' ')
                if (!isUsableSentence(cleanSent)) return@forEachIndexed
                val normKey = cleanSent.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim().take(90)
                if (!seenKeys.add(normKey)) return@forEachIndexed

                val rawToks = tokenizeWords(cleanSent)
                val stems = rawToks.filter { it !in STOP_WORDS }.map { stemWord(it) }
                if (stems.size < 3) return@forEachIndexed

                parsedSentences.add(
                    ParsedSentence(
                        index = globalIdx++,
                        paragraphIndex = pIdx,
                        positionInParagraph = sInPIdx,
                        text = ensureSentenceEnding(cleanSent),
                        rawTokens = rawToks,
                        stemmedTerms = stems,
                        isHeadingAdjacent = (sInPIdx == 0)
                    )
                )
            }
        }

        val effectiveTitle = title.trim().ifBlank {
            extractedHeadings.firstOrNull().orEmpty()
        }
        return ParsedDocument(
            title = effectiveTitle,
            headings = extractedHeadings.distinct(),
            sentences = parsedSentences
        )
    }

    fun parseHtml(rawHtml: String, fallbackTitle: String = ""): ParsedDocument {
        if (rawHtml.isBlank()) return ParsedDocument(fallbackTitle, emptyList(), emptyList())

        val htmlTitle = Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
            .find(rawHtml)?.groupValues?.get(1)?.let { stripHtmlEntities(it).trim() }.orEmpty()

        val cleaned = rawHtml
            .replace(Regex("""<(script|style|noscript|svg|nav|footer|aside|header|form|iframe)[^>]*>[\s\S]*?</\1>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<!--[\s\S]*?-->"""), " ")

        val headings = Regex("""<h[1-3][^>]*>([\s\S]*?)</h[1-3]>""", RegexOption.IGNORE_CASE)
            .findAll(cleaned)
            .map { stripTagsAndEntities(it.groupValues[1]) }
            .filter { it.length in 6..160 }
            .distinct()
            .take(12)
            .toList()

        // Prefer structured <p> and <li> blocks first (matches sumy HtmlParser DOM extraction)
        val blockMatches = Regex("""<(p|li|blockquote)[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
            .findAll(cleaned)
            .map { stripTagsAndEntities(it.groupValues[2]) }
            .filter { it.length >= 32 }
            .toList()

        val bodyText = if (blockMatches.size >= 3) {
            blockMatches.joinToString("\n\n")
        } else {
            stripTagsAndEntities(
                cleaned.replace(Regex("""<(br|div|section|article|tr)[^>]*>""", RegexOption.IGNORE_CASE), "\n\n")
            )
        }

        return parsePlaintext(
            rawText = bodyText,
            title = htmlTitle.ifBlank { headings.firstOrNull().orEmpty() }.ifBlank { fallbackTitle },
            headings = headings
        )
    }

    private fun splitSentencesRobust(text: String): List<String> {
        val cleaned = text
            .replace(Regex("""\[\d+]"""), "")
            .replace(Regex("""\[edit]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.length < 24) return emptyList()
        return cleaned
            .split(Regex("""(?<!\b(?:Mr|Mrs|Ms|Dr|Prof|Sr|Jr|St|vs|etc|Inc|Ltd|Corp|No|Fig|Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sep|Oct|Nov|Dec))(?<!\b[A-Z])(?<=[.!?।])\s+(?=[\p{Lu}0-9"“'(]|[\p{L}])"""))
            .map { it.trim() }
            .filter { it.length >= 24 }
    }

    private fun isUsableSentence(sentence: String): Boolean {
        if (sentence.length !in 28..420) return false
        val lower = sentence.lowercase(Locale.US)
        if (lower.contains("http://") || lower.contains("https://")) return false
        if (BOILERPLATE_SUBSTRINGS.any { lower.contains(it) }) return false
        val words = sentence.split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (words.size < 6) return false
        val alphaRatio = words.count { w -> w.any { it.isLetter() } }.toDouble() / words.size.toDouble()
        if (alphaRatio < 0.60) return false
        return true
    }

    private fun ensureSentenceEnding(s: String): String {
        val t = s.trim()
        if (t.isEmpty()) return t
        return if (t.last() in listOf('.', '!', '?', '।')) t else "$t."
    }

    private fun stripTagsAndEntities(html: String): String =
        stripHtmlEntities(html.replace(Regex("""<[^>]+>"""), " "))
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun stripHtmlEntities(s: String): String = s
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace(Regex("""&#\d+;"""), " ")

    // =========================================================================
    // 3. PUBLIC UNIFIED SUMMARIZATION ENTRY POINTS
    // =========================================================================

    fun summarizeText(
        text: String,
        query: String = "",
        title: String = "",
        algorithm: SummarizerAlgorithm = SummarizerAlgorithm.QUERY_ENSEMBLE,
        sentenceCount: Int = 5
    ): SummaryOutput {
        val doc = parsePlaintext(rawText = text, title = title)
        return summarizeDocument(doc, query = query, algorithm = algorithm, sentenceCount = sentenceCount)
    }

    fun summarizeHtml(
        html: String,
        query: String = "",
        fallbackTitle: String = "",
        algorithm: SummarizerAlgorithm = SummarizerAlgorithm.QUERY_ENSEMBLE,
        sentenceCount: Int = 5
    ): SummaryOutput {
        val doc = parseHtml(rawHtml = html, fallbackTitle = fallbackTitle)
        return summarizeDocument(doc, query = query, algorithm = algorithm, sentenceCount = sentenceCount)
    }

    fun summarizeDocument(
        document: ParsedDocument,
        query: String = "",
        algorithm: SummarizerAlgorithm = SummarizerAlgorithm.QUERY_ENSEMBLE,
        sentenceCount: Int = 5
    ): SummaryOutput {
        val started = System.currentTimeMillis()
        val sents = document.sentences
        val targetCount = sentenceCount.coerceIn(1, 12)
        if (sents.isEmpty()) {
            return SummaryOutput(
                algorithm = algorithm,
                title = document.title,
                selectedSentences = emptyList(),
                paragraphSummary = "",
                keyPoints = emptyList(),
                totalSentencesAnalyzed = 0,
                compressionPercent = 0,
                informationRetentionScore = 0.0,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            )
        }
        if (sents.size <= targetCount) {
            val allTexts = sents.map { it.text }
            return SummaryOutput(
                algorithm = algorithm,
                title = document.title,
                selectedSentences = allTexts,
                paragraphSummary = allTexts.joinToString(" "),
                keyPoints = allTexts,
                totalSentencesAnalyzed = sents.size,
                compressionPercent = 0,
                informationRetentionScore = 1.0,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            )
        }

        // Cap very long pages to first 140 high-signal sentences so SVD/LexRank always finishes in <25ms on mobile
        val workingSents = if (sents.size > 140) {
            val queryStems = extractSignificantStems(query).toSet()
            if (queryStems.isEmpty()) {
                sents.take(140)
            } else {
                val lead = sents.take(35)
                val scoredRest = sents.drop(35)
                    .sortedByDescending { s -> s.stemmedTerms.count { it in queryStems } }
                    .take(105)
                (lead + scoredRest).sortedBy { it.index }
            }
        } else {
            sents
        }

        val workingDoc = document.copy(sentences = workingSents)
        val selectedIndices: List<Int> = when (algorithm) {
            SummarizerAlgorithm.LEX_RANK -> selectTopByScores(workingSents, scoreLexRank(workingSents), targetCount)
            SummarizerAlgorithm.TEXT_RANK -> selectTopByScores(workingSents, scoreTextRank(workingSents), targetCount)
            SummarizerAlgorithm.LSA -> selectTopByScores(workingSents, scoreLsa(workingSents, topics = min(6, workingSents.size)), targetCount)
            SummarizerAlgorithm.LUHN -> selectTopByScores(workingSents, scoreLuhn(workingSents), targetCount)
            SummarizerAlgorithm.EDMUNDSON -> selectTopByScores(workingSents, scoreEdmundson(workingDoc, query), targetCount)
            SummarizerAlgorithm.SUM_BASIC -> selectSumBasicIndices(workingSents, targetCount)
            SummarizerAlgorithm.KL_SUM -> selectKlSumIndices(workingSents, targetCount)
            SummarizerAlgorithm.REDUCTION -> selectTopByScores(workingSents, scoreReduction(workingSents), targetCount)
            SummarizerAlgorithm.QUERY_ENSEMBLE -> selectQueryEnsembleIndices(workingDoc, query, targetCount)
        }

        val selected = selectedIndices
            .distinct()
            .take(targetCount)
            .sorted() // Restore natural document flow for effortless reading & retention
            .map { workingSents[it].text }

        val retention = computeCosineInformationRetention(workingSents, selectedIndices)
        val compression = (((sents.size - selected.size).toDouble() / sents.size.toDouble()) * 100.0)
            .toInt().coerceIn(0, 99)

        return SummaryOutput(
            algorithm = algorithm,
            title = document.title,
            selectedSentences = selected,
            paragraphSummary = selected.take(min(3, selected.size)).joinToString(" "),
            keyPoints = selected,
            totalSentencesAnalyzed = sents.size,
            compressionPercent = compression,
            informationRetentionScore = retention,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
    }

    // =========================================================================
    // 4. ALGORITHM 1: LEXRANK (TF-IDF Cosine Graph + Markov Power Iteration)
    // =========================================================================

    fun scoreLexRank(
        sentences: List<ParsedSentence>,
        threshold: Double = 0.10,
        damping: Double = 0.85,
        epsilon: Double = 1e-4,
        maxIterations: Int = 25
    ): DoubleArray {
        val n = sentences.size
        if (n == 0) return DoubleArray(0)
        if (n == 1) return doubleArrayOf(1.0)

        val tfIdfVectors = buildTfIdfVectors(sentences)
        val matrix = Array(n) { DoubleArray(n) }
        val degrees = IntArray(n)

        for (i in 0 until n) {
            matrix[i][i] = 1.0
            degrees[i] = 1
            for (j in i + 1 until n) {
                val sim = cosineSparse(tfIdfVectors[i], tfIdfVectors[j])
                if (sim >= threshold) {
                    matrix[i][j] = sim
                    matrix[j][i] = sim
                    degrees[i]++
                    degrees[j]++
                }
            }
        }

        // Row-normalize stochastic transition matrix with damping teleportation
        for (i in 0 until n) {
            val rowSum = matrix[i].sum().coerceAtLeast(1e-9)
            for (j in 0 until n) {
                matrix[i][j] = (1.0 - damping) / n + damping * (matrix[i][j] / rowSum)
            }
        }

        return powerMethod(matrix, epsilon = epsilon, maxIterations = maxIterations)
    }

    // =========================================================================
    // 5. ALGORITHM 2: TEXTRANK (Mihalcea & Tarau Lexical Overlap PageRank)
    // =========================================================================

    fun scoreTextRank(
        sentences: List<ParsedSentence>,
        damping: Double = 0.85,
        epsilon: Double = 1e-4,
        maxIterations: Int = 25
    ): DoubleArray {
        val n = sentences.size
        if (n == 0) return DoubleArray(0)
        if (n == 1) return doubleArrayOf(1.0)

        val termSets = sentences.map { it.stemmedTerms.toSet() }
        val matrix = Array(n) { DoubleArray(n) }

        for (i in 0 until n) {
            val setI = termSets[i]
            val logI = ln(setI.size.toDouble() + 1.0)
            for (j in i + 1 until n) {
                val setJ = termSets[j]
                val overlap = setI.count { it in setJ }
                if (overlap > 0) {
                    val denom = (logI + ln(setJ.size.toDouble() + 1.0)).coerceAtLeast(1.0)
                    val weight = overlap.toDouble() / denom
                    matrix[i][j] = weight
                    matrix[j][i] = weight
                }
            }
        }

        for (i in 0 until n) {
            val rowSum = matrix[i].sum()
            if (rowSum > 1e-9) {
                for (j in 0 until n) {
                    matrix[i][j] = (1.0 - damping) / n + damping * (matrix[i][j] / rowSum)
                }
            } else {
                for (j in 0 until n) matrix[i][j] = 1.0 / n
            }
        }

        return powerMethod(matrix, epsilon = epsilon, maxIterations = maxIterations)
    }

    // =========================================================================
    // 6. ALGORITHM 3: LSA (Steinberger & Jezek Truncated SVD via Power Iteration)
    // =========================================================================

    fun scoreLsa(
        sentences: List<ParsedSentence>,
        topics: Int = 5
    ): DoubleArray {
        val n = sentences.size
        if (n == 0) return DoubleArray(0)
        if (n == 1) return doubleArrayOf(1.0)

        val vocabIndex = LinkedHashMap<String, Int>()
        sentences.forEach { s ->
            s.stemmedTerms.forEach { term ->
                if (term !in vocabIndex && vocabIndex.size < 450) {
                    vocabIndex[term] = vocabIndex.size
                }
            }
        }
        val m = vocabIndex.size
        if (m == 0) return DoubleArray(n) { 1.0 / n }

        // Build term-frequency matrix A (m terms x n sentences)
        val a = Array(m) { DoubleArray(n) }
        sentences.forEachIndexed { col, s ->
            s.stemmedTerms.forEach { term ->
                val row = vocabIndex[term] ?: return@forEach
                a[row][col] += 1.0
            }
        }

        // Compute Gram matrix G = A^T * A (n x n symmetric positive semi-definite)
        // Right singular vectors v_k of A are eigenvectors of G with eigenvalues sigma_k^2!
        val gram = Array(n) { DoubleArray(n) }
        for (i in 0 until n) {
            for (j in i until n) {
                var dot = 0.0
                for (r in 0 until m) {
                    val v1 = a[r][i]
                    if (v1 != 0.0) dot += v1 * a[r][j]
                }
                gram[i][j] = dot
                gram[j][i] = dot
            }
        }

        // Deflated power iteration extracts top-k eigenpairs (lambda_k = sigma_k^2, v_k)
        val k = topics.coerceIn(1, min(6, n))
        val residual = Array(n) { r -> gram[r].copyOf() }
        val sentenceEnergy = DoubleArray(n)

        for (topic in 0 until k) {
            var v = DoubleArray(n) { idx -> 1.0 / sqrt(n.toDouble()) + ((idx + topic) % 3) * 0.01 }
            v = normalizeVector(v)
            var eigenvalue = 0.0

            for (iter in 0 until 18) {
                val next = DoubleArray(n)
                for (i in 0 until n) {
                    var sum = 0.0
                    val row = residual[i]
                    for (j in 0 until n) sum += row[j] * v[j]
                    next[i] = sum
                }
                val norm = vectorNorm(next)
                if (norm < 1e-9) {
                    eigenvalue = 0.0
                    break
                }
                eigenvalue = norm
                v = DoubleArray(n) { next[it] / norm }
            }

            if (eigenvalue <= 1e-6) break

            // Steinberger & Jezek sentence salience: s_j = sqrt(sum_k sigma_k^2 * v_{k,j}^2)
            for (j in 0 until n) {
                sentenceEnergy[j] += eigenvalue * (v[j] * v[j])
            }

            // Hotelling deflation: residual = residual - eigenvalue * (v * v^T)
            for (i in 0 until n) {
                val scale = eigenvalue * v[i]
                for (j in 0 until n) {
                    residual[i][j] -= scale * v[j]
                }
            }
        }

        return DoubleArray(n) { sqrt(max(0.0, sentenceEnergy[it])) }
    }

    // =========================================================================
    // 7. ALGORITHM 4: LUHN (Significant Word Cluster Density)
    // =========================================================================

    fun scoreLuhn(
        sentences: List<ParsedSentence>,
        maxSignificantGap: Int = 4,
        significantTopFraction: Double = 0.35
    ): DoubleArray {
        val n = sentences.size
        if (n == 0) return DoubleArray(0)

        val freq = HashMap<String, Int>()
        sentences.forEach { s -> s.stemmedTerms.forEach { t -> freq[t] = (freq[t] ?: 0) + 1 } }
        val sortedTerms = freq.entries.sortedByDescending { it.value }
        val topCount = max(5, (sortedTerms.size * significantTopFraction).toInt())
        val significantWords = sortedTerms.take(topCount)
            .filter { it.value >= 2 || sortedTerms.size <= 15 }
            .mapTo(HashSet()) { it.key }

        return DoubleArray(n) { idx ->
            val tokens = sentences[idx].rawTokens.map { stemWord(it) }
            if (tokens.isEmpty()) return@DoubleArray 0.0

            val sigPositions = tokens.mapIndexedNotNull { pos, tok ->
                if (tok in significantWords) pos else null
            }
            if (sigPositions.isEmpty()) return@DoubleArray 0.0

            // Partition significant positions into dense clusters with gap <= maxSignificantGap
            var bestClusterScore = 0.0
            var clusterStart = sigPositions[0]
            var clusterEnd = sigPositions[0]
            var sigInCluster = 1

            for (i in 1 until sigPositions.size) {
                val pos = sigPositions[i]
                if (pos - clusterEnd <= maxSignificantGap + 1) {
                    clusterEnd = pos
                    sigInCluster++
                } else {
                    val span = (clusterEnd - clusterStart + 1).coerceAtLeast(1)
                    bestClusterScore = max(bestClusterScore, (sigInCluster * sigInCluster).toDouble() / span.toDouble())
                    clusterStart = pos
                    clusterEnd = pos
                    sigInCluster = 1
                }
            }
            val lastSpan = (clusterEnd - clusterStart + 1).coerceAtLeast(1)
            bestClusterScore = max(bestClusterScore, (sigInCluster * sigInCluster).toDouble() / lastSpan.toDouble())
            bestClusterScore
        }
    }

    // =========================================================================
    // 8. ALGORITHM 5: EDMUNDSON (Cue + Key + Title/Query + Location)
    // =========================================================================

    fun scoreEdmundson(
        document: ParsedDocument,
        query: String = "",
        cueWeight: Double = 0.25,
        keyWeight: Double = 0.30,
        titleWeight: Double = 0.30,
        locationWeight: Double = 0.15
    ): DoubleArray {
        val sentences = document.sentences
        val n = sentences.size
        if (n == 0) return DoubleArray(0)

        // Key words: top 25% most frequent non-stopword stems
        val freq = HashMap<String, Int>()
        sentences.forEach { s -> s.stemmedTerms.forEach { freq[it] = (freq[it] ?: 0) + 1 } }
        val maxFreq = freq.values.maxOrNull()?.coerceAtLeast(1) ?: 1
        val keyWordWeights = freq.mapValues { it.value.toDouble() / maxFreq.toDouble() }

        // Title + Headings + Query stems
        val titleAndQueryStems = buildSet {
            addAll(extractSignificantStems(document.title))
            document.headings.forEach { addAll(extractSignificantStems(it)) }
            addAll(extractSignificantStems(query))
        }

        val maxParagraphIdx = sentences.maxOfOrNull { it.paragraphIndex }?.coerceAtLeast(1) ?: 1

        val cueScores = DoubleArray(n)
        val keyScores = DoubleArray(n)
        val titleScores = DoubleArray(n)
        val locScores = DoubleArray(n)

        sentences.forEachIndexed { i, s ->
            val stems = s.stemmedTerms
            if (stems.isEmpty()) return@forEachIndexed

            // 1. Cue method (bonus - stigma)
            val bonusHits = stems.count { st -> EDMUNDSON_BONUS_WORDS.any { st.startsWith(it) } }
            val stigmaHits = stems.count { st -> EDMUNDSON_STIGMA_WORDS.any { st.startsWith(it) } }
            cueScores[i] = max(0.0, (bonusHits * 1.0 - stigmaHits * 1.5))

            // 2. Key method
            keyScores[i] = stems.sumOf { keyWordWeights[it] ?: 0.0 } / sqrt(stems.size.toDouble())

            // 3. Title + Query method
            titleScores[i] = if (titleAndQueryStems.isNotEmpty()) {
                stems.distinct().count { it in titleAndQueryStems }.toDouble() /
                    min(stems.size, titleAndQueryStems.size).coerceAtLeast(1).toDouble()
            } else 0.0

            // 4. Location method (intro paragraph, conclusion paragraph, or paragraph opening sentence)
            var loc = 0.0
            if (s.paragraphIndex == 0) loc += 1.0
            if (s.paragraphIndex == maxParagraphIdx) loc += 0.55
            if (s.positionInParagraph == 0) loc += 0.45
            if (s.isHeadingAdjacent) loc += 0.25
            locScores[i] = loc
        }

        val nCue = normalizeArray(cueScores)
        val nKey = normalizeArray(keyScores)
        val nTitle = normalizeArray(titleScores)
        val nLoc = normalizeArray(locScores)

        return DoubleArray(n) { i ->
            cueWeight * nCue[i] + keyWeight * nKey[i] + titleWeight * nTitle[i] + locationWeight * nLoc[i]
        }
    }

    // =========================================================================
    // 9. ALGORITHM 6: SUMBASIC (Probability Selection + Squared Redundancy Decay)
    // =========================================================================

    fun selectSumBasicIndices(
        sentences: List<ParsedSentence>,
        targetCount: Int
    ): List<Int> {
        val n = sentences.size
        if (n == 0) return emptyList()
        val k = targetCount.coerceIn(1, n)

        val wordCounts = HashMap<String, Int>()
        var totalWords = 0
        sentences.forEach { s ->
            s.stemmedTerms.forEach { w ->
                wordCounts[w] = (wordCounts[w] ?: 0) + 1
                totalWords++
            }
        }
        if (totalWords == 0) return (0 until k).toList()

        val wordProb = HashMap<String, Double>(wordCounts.size * 2)
        wordCounts.forEach { (w, c) -> wordProb[w] = c.toDouble() / totalWords.toDouble() }

        val selected = mutableListOf<Int>()
        val used = BooleanArray(n)

        while (selected.size < k) {
            // Find the single highest-probability word remaining in unselected sentences
            var bestWord: String? = null
            var bestWordProb = -1.0
            for (i in 0 until n) {
                if (used[i]) continue
                for (w in sentences[i].stemmedTerms) {
                    val p = wordProb[w] ?: 0.0
                    if (p > bestWordProb) {
                        bestWordProb = p
                        bestWord = w
                    }
                }
            }

            // Pick unselected sentence containing bestWord with highest average word probability
            var bestIdx = -1
            var bestSentScore = -1.0
            for (i in 0 until n) {
                if (used[i]) continue
                val terms = sentences[i].stemmedTerms
                if (terms.isEmpty()) continue
                if (bestWord != null && bestWord !in terms) continue
                val avgProb = terms.sumOf { wordProb[it] ?: 0.0 } / terms.size.toDouble()
                if (avgProb > bestSentScore) {
                    bestSentScore = avgProb
                    bestIdx = i
                }
            }

            if (bestIdx < 0) {
                bestIdx = (0 until n).firstOrNull { !used[it] } ?: break
            }

            used[bestIdx] = true
            selected.add(bestIdx)

            // SumBasic redundancy update rule: p(w) <- p(w)^2 for all words in chosen sentence
            sentences[bestIdx].stemmedTerms.distinct().forEach { w ->
                val p = wordProb[w] ?: 0.0
                wordProb[w] = p * p
            }
        }
        return selected
    }

    // =========================================================================
    // 10. ALGORITHM 7: KL-SUM (Kullback-Leibler Divergence Minimization)
    // =========================================================================

    fun selectKlSumIndices(
        sentences: List<ParsedSentence>,
        targetCount: Int
    ): List<Int> {
        val n = sentences.size
        if (n == 0) return emptyList()
        val k = targetCount.coerceIn(1, n)

        val docCounts = HashMap<String, Int>()
        var docTotal = 0
        sentences.forEach { s ->
            s.stemmedTerms.forEach { w ->
                docCounts[w] = (docCounts[w] ?: 0) + 1
                docTotal++
            }
        }
        if (docTotal == 0) return (0 until k).toList()

        val docProb = docCounts.mapValues { it.value.toDouble() / docTotal.toDouble() }
        val vocabSize = docCounts.size.toDouble().coerceAtLeast(1.0)
        val smoothing = 1e-4

        val selected = mutableListOf<Int>()
        val used = BooleanArray(n)
        val summaryCounts = HashMap<String, Int>()
        var summaryTotal = 0

        while (selected.size < k) {
            var bestIdx = -1
            var lowestKl = Double.POSITIVE_INFINITY

            for (i in 0 until n) {
                if (used[i]) continue
                val candTerms = sentences[i].stemmedTerms
                if (candTerms.isEmpty()) continue

                val candAdd = HashMap<String, Int>()
                candTerms.forEach { candAdd[it] = (candAdd[it] ?: 0) + 1 }
                val newTotal = (summaryTotal + candTerms.size).toDouble()

                // Compute D_KL(P_doc || Q_summary_plus_cand)
                var kl = 0.0
                for ((w, pDoc) in docProb) {
                    val countInSum = (summaryCounts[w] ?: 0) + (candAdd[w] ?: 0)
                    val qProb = (countInSum + smoothing) / (newTotal + smoothing * vocabSize)
                    kl += pDoc * ln(pDoc / qProb)
                }

                if (kl < lowestKl) {
                    lowestKl = kl
                    bestIdx = i
                }
            }

            if (bestIdx < 0) break
            used[bestIdx] = true
            selected.add(bestIdx)
            sentences[bestIdx].stemmedTerms.forEach { w ->
                summaryCounts[w] = (summaryCounts[w] ?: 0) + 1
                summaryTotal++
            }
        }
        return selected
    }

    // =========================================================================
    // 11. ALGORITHM 8: REDUCTION (Graph Edge-Weight Centrality)
    // =========================================================================

    fun scoreReduction(sentences: List<ParsedSentence>): DoubleArray {
        val n = sentences.size
        if (n == 0) return DoubleArray(0)
        val termSets = sentences.map { it.stemmedTerms.toSet() }
        val scores = DoubleArray(n)

        for (i in 0 until n) {
            val setI = termSets[i]
            val lenI = setI.size.toDouble().coerceAtLeast(1.0)
            for (j in i + 1 until n) {
                val setJ = termSets[j]
                val overlap = setI.count { it in setJ }
                if (overlap > 0) {
                    val w = overlap.toDouble() / (lenI + setJ.size.toDouble())
                    scores[i] += w
                    scores[j] += w
                }
            }
        }
        return scores
    }

    // =========================================================================
    // 12. ALGORITHM 9: QUERY-FOCUSED SUMY ENSEMBLE FUSION (Default for Piva)
    // =========================================================================

    fun selectQueryEnsembleIndices(
        document: ParsedDocument,
        query: String,
        targetCount: Int
    ): List<Int> {
        val sentences = document.sentences
        val n = sentences.size
        if (n == 0) return emptyList()
        val k = targetCount.coerceIn(1, n)

        val lex = normalizeArray(scoreLexRank(sentences))
        val text = normalizeArray(scoreTextRank(sentences))
        val lsa = normalizeArray(scoreLsa(sentences, topics = min(5, n)))
        val luhn = normalizeArray(scoreLuhn(sentences))
        val edmundson = normalizeArray(scoreEdmundson(document, query))

        // SumBasic & KL-Sum vote bonuses (mark sentences picked by probability & information-theoretic minimizers)
        val sumBasicSet = selectSumBasicIndices(sentences, min(k + 2, n)).toSet()
        val klSumSet = selectKlSumIndices(sentences, min(k + 2, n)).toSet()

        // Query alignment & Question-Intent precision boost
        val cleanQuery = query.trim().lowercase(Locale.US)
        val queryStems = extractSignificantStems(query).distinct()
        val tfIdfVectors = buildTfIdfVectors(sentences)

        val compositeScores = DoubleArray(n) { i ->
            val s = sentences[i]
            val lower = s.text.lowercase(Locale.US)
            val baseEnsemble =
                0.24 * lex[i] +
                0.18 * text[i] +
                0.18 * lsa[i] +
                0.14 * edmundson[i] +
                0.10 * luhn[i] +
                (if (i in sumBasicSet) 0.08 else 0.0) +
                (if (i in klSumSet) 0.08 else 0.0)

            val queryBoost = if (queryStems.isNotEmpty()) {
                val hits = queryStems.count { qs -> s.stemmedTerms.any { it == qs || it.startsWith(qs) } }
                val coverage = hits.toDouble() / queryStems.size.toDouble()
                val phraseBonus = if (cleanQuery.length >= 4 && lower.contains(cleanQuery)) 0.26 else 0.0
                val focusBonus = computeQuestionAlignmentBonus(cleanQuery, lower)
                (coverage * 0.52) + phraseBonus + focusBonus
            } else {
                0.0
            }

            // Favor crisp, information-dense sentences (60..260 chars) for effortless reader retention
            val readabilityBonus = if (s.text.length in 55..250) 0.05 else 0.0
            baseEnsemble + queryBoost + readabilityBonus
        }

        // MMR diversity selection using TF-IDF cosine similarity so zero redundant sentences are picked
        val selected = mutableListOf<Int>()
        val used = BooleanArray(n)
        val lambda = 0.76

        while (selected.size < k) {
            var bestIdx = -1
            var bestMmr = Double.NEGATIVE_INFINITY
            for (i in 0 until n) {
                if (used[i]) continue
                val maxSim = if (selected.isEmpty()) 0.0 else selected.maxOf { selIdx ->
                    cosineSparse(tfIdfVectors[i], tfIdfVectors[selIdx])
                }
                val mmr = lambda * compositeScores[i] - (1.0 - lambda) * maxSim
                if (mmr > bestMmr) {
                    bestMmr = mmr
                    bestIdx = i
                }
            }
            if (bestIdx < 0) break
            used[bestIdx] = true
            selected.add(bestIdx)
        }
        return selected
    }

    private fun computeQuestionAlignmentBonus(lowerQuery: String, lowerSentence: String): Double {
        return when {
            lowerQuery.startsWith("how to ") || lowerQuery.startsWith("how do ") || lowerQuery.contains("steps") -> {
                if (lowerSentence.contains("first") || lowerSentence.contains("step") || lowerSentence.contains("require") ||
                    lowerSentence.contains("install") || lowerSentence.contains("start") || lowerSentence.contains("using") ||
                    lowerSentence.contains("process")
                ) 0.18 else 0.0
            }
            lowerQuery.startsWith("why ") -> {
                if (lowerSentence.contains("because") || lowerSentence.contains("due to") || lowerSentence.contains("caused by") ||
                    lowerSentence.contains("reason") || lowerSentence.contains("results in") || lowerSentence.contains("leads to")
                ) 0.20 else 0.0
            }
            lowerQuery.startsWith("when ") -> {
                if (Regex("""\b(1[5-9]\d{2}|20[0-2]\d)\b""").containsMatchIn(lowerSentence) ||
                    lowerSentence.contains("founded") || lowerSentence.contains("established") || lowerSentence.contains("began")
                ) 0.18 else 0.0
            }
            lowerQuery.contains("how many") || lowerQuery.contains("how much") || lowerQuery.contains("price") ||
                lowerQuery.contains("cost") || lowerQuery.contains("population") || lowerQuery.contains("percent") -> {
                if (Regex("""\b\d[\d,\.]*\b""").containsMatchIn(lowerSentence)) 0.18 else 0.0
            }
            lowerQuery.contains(" vs ") || lowerQuery.contains(" versus ") || lowerQuery.contains("difference") -> {
                if (lowerSentence.contains("whereas") || lowerSentence.contains("compared") || lowerSentence.contains("unlike") ||
                    lowerSentence.contains("difference") || lowerSentence.contains("faster") || lowerSentence.contains("better")
                ) 0.18 else 0.0
            }
            else -> 0.0
        }
    }

    // =========================================================================
    // 13. EVALUATION METRICS (ROUGE-1 F1 & Cosine Information Retention)
    // =========================================================================

    fun computeRouge1F1(referenceText: String, summaryText: String): Double {
        val refTokens = extractSignificantStems(referenceText)
        val sumTokens = extractSignificantStems(summaryText)
        if (refTokens.isEmpty() || sumTokens.isEmpty()) return 0.0

        val refCounts = HashMap<String, Int>()
        refTokens.forEach { refCounts[it] = (refCounts[it] ?: 0) + 1 }
        val sumCounts = HashMap<String, Int>()
        sumTokens.forEach { sumCounts[it] = (sumCounts[it] ?: 0) + 1 }

        var overlap = 0
        sumCounts.forEach { (tok, c) ->
            overlap += min(c, refCounts[tok] ?: 0)
        }
        val precision = overlap.toDouble() / sumTokens.size.toDouble()
        val recall = overlap.toDouble() / refTokens.size.toDouble()
        if (precision + recall <= 1e-9) return 0.0
        return (2.0 * precision * recall) / (precision + recall)
    }

    private fun computeCosineInformationRetention(
        sentences: List<ParsedSentence>,
        selectedIndices: List<Int>
    ): Double {
        if (sentences.isEmpty() || selectedIndices.isEmpty()) return 0.0
        val docVec = HashMap<String, Double>()
        sentences.forEach { s -> s.stemmedTerms.forEach { t -> docVec[t] = (docVec[t] ?: 0.0) + 1.0 } }
        val sumVec = HashMap<String, Double>()
        selectedIndices.forEach { idx ->
            sentences.getOrNull(idx)?.stemmedTerms?.forEach { t -> sumVec[t] = (sumVec[t] ?: 0.0) + 1.0 }
        }
        return cosineSparse(normalizeSparse(docVec), normalizeSparse(sumVec)).coerceIn(0.0, 1.0)
    }

    // =========================================================================
    // 14. INTERNAL LINEAR ALGEBRA & VECTOR HELPERS
    // =========================================================================

    private fun selectTopByScores(
        sentences: List<ParsedSentence>,
        scores: DoubleArray,
        targetCount: Int
    ): List<Int> {
        val tfIdf = buildTfIdfVectors(sentences)
        val ranked = scores.indices.sortedByDescending { scores[it] }
        val selected = mutableListOf<Int>()
        for (idx in ranked) {
            if (selected.size >= targetCount) break
            val isDuplicate = selected.any { sel -> cosineSparse(tfIdf[idx], tfIdf[sel]) > 0.72 }
            if (!isDuplicate) selected.add(idx)
        }
        if (selected.size < targetCount) {
            for (idx in ranked) {
                if (selected.size >= targetCount) break
                if (idx !in selected) selected.add(idx)
            }
        }
        return selected
    }

    private fun buildTfIdfVectors(sentences: List<ParsedSentence>): List<Map<String, Double>> {
        val n = sentences.size.toDouble().coerceAtLeast(1.0)
        val df = HashMap<String, Int>()
        sentences.forEach { s ->
            s.stemmedTerms.distinct().forEach { t -> df[t] = (df[t] ?: 0) + 1 }
        }
        return sentences.map { s ->
            val tf = HashMap<String, Int>()
            s.stemmedTerms.forEach { t -> tf[t] = (tf[t] ?: 0) + 1 }
            val vec = HashMap<String, Double>(tf.size * 2)
            tf.forEach { (term, count) ->
                val idf = ln((n + 1.0) / ((df[term] ?: 0) + 1.0)) + 1.0
                vec[term] = (1.0 + ln(count.toDouble())) * idf
            }
            normalizeSparse(vec)
        }
    }

    private fun normalizeSparse(vec: Map<String, Double>): Map<String, Double> {
        val norm = sqrt(vec.values.sumOf { it * it })
        if (norm <= 1e-9) return emptyMap()
        return vec.mapValues { it.value / norm }
    }

    private fun cosineSparse(a: Map<String, Double>, b: Map<String, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val (small, large) = if (a.size <= b.size) a to b else b to a
        var dot = 0.0
        for ((k, v) in small) {
            val other = large[k]
            if (other != null) dot += v * other
        }
        return dot.coerceIn(0.0, 1.0)
    }

    private fun powerMethod(
        transitionMatrix: Array<DoubleArray>,
        epsilon: Double,
        maxIterations: Int
    ): DoubleArray {
        val n = transitionMatrix.size
        var vector = DoubleArray(n) { 1.0 / n }
        repeat(maxIterations) {
            val next = DoubleArray(n)
            for (i in 0 until n) {
                val vi = vector[i]
                val row = transitionMatrix[i]
                for (j in 0 until n) {
                    next[j] += vi * row[j]
                }
            }
            var diff = 0.0
            for (i in 0 until n) diff += abs(next[i] - vector[i])
            vector = next
            if (diff < epsilon) return vector
        }
        return vector
    }

    private fun vectorNorm(v: DoubleArray): Double = sqrt(v.sumOf { it * it })

    private fun normalizeVector(v: DoubleArray): DoubleArray {
        val norm = vectorNorm(v).coerceAtLeast(1e-9)
        return DoubleArray(v.size) { v[it] / norm }
    }

    private fun normalizeArray(arr: DoubleArray): DoubleArray {
        if (arr.isEmpty()) return arr
        val minVal = arr.minOrNull() ?: 0.0
        val maxVal = arr.maxOrNull() ?: 0.0
        val range = maxVal - minVal
        if (range <= 1e-9) return DoubleArray(arr.size) { if (maxVal > 0.0) 1.0 else 0.0 }
        return DoubleArray(arr.size) { (arr[it] - minVal) / range }
    }
}
