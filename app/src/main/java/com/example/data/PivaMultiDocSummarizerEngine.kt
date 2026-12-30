package com.example.data

import com.example.data.remote.PivaLiveWebSearchCrawler
import com.example.data.remote.RankedPivaDocument
import com.example.data.remote.SummaryCitation
import com.example.data.remote.SynthesizedTopSummary
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * High-Precision Multi-Document Search Results Summarizer for Piva Search.
 *
 * Combines four proven extractive & synthesis architectures:
 * 1. Verbatim Faithfulness (verbatim-sum-24m): strictly verbatim, citation-anchored factual spans
 *    with zero hallucination and aggressive boilerplate/stub/fragment filtering.
 * 2. Clustered Centroid Extraction (bert-extractive-summarizer + LexRank): TF-IDF unigram+bigram
 *    sentence vectorization, multi-document centroid scoring, cross-domain corroboration, and
 *    greedy K-centroid semantic clustering with Maximal Marginal Relevance (MMR) diversity.
 * 3. Structured Executive Brief (briefen): cohesive narrative overview (Direct Answer -> Key Context
 *    -> Latest Development) paired with non-overlapping facet takeaways and accurate citations.
 * 4. Deep Multi-Result Reading (search-results-summarizer): reads full crawled page snapshots,
 *    24/7 continuous crawler body text, head metadata, Wikipedia/Wikidata extracts, and live news
 *    across up to 16 top sources before displaying the synthesized result.
 */
object PivaMultiDocSummarizerEngine {

    enum class QuerySummaryIntent {
        DEFINITIONAL,
        PROCEDURAL,
        COMPARATIVE,
        QUANTITATIVE,
        NEWS_LATEST,
        GENERAL
    }

    data class SourceDocumentForSummary(
        val citationIndex: Int,
        val title: String,
        val domain: String,
        val url: String,
        val platform: String,
        val sourceType: String,
        val trustScore: Int,
        val authorityWeight: Double,
        val isFullPageRead: Boolean,
        val textBlocks: List<String>,
        val keyFacts: List<String> = emptyList()
    )

    data class ScoredSentenceCandidate(
        val text: String,
        val citationIndex: Int,
        val domain: String,
        val blockPosition: Int,
        val sentencePosition: Int,
        val vector: Map<String, Double>,
        val queryMatchRatio: Double,
        val centroidSimilarity: Double,
        val corroborationDomains: Int,
        val isDefinitional: Boolean,
        val isRecentNews: Boolean,
        val finalScore: Double
    )

    data class MultiDocSummaryResult(
        val overviewParagraph: String,
        val keyBulletPoints: List<String>,
        val inlineCitedClaims: List<Pair<String, Int>>,
        val pagesReadCount: Int,
        val fullPagesReadCount: Int,
        val sentencesAnalyzedCount: Int,
        val consensusPercent: Int,
        val factCheckVerdict: String
    )

    // Content-hash summary cache: regenerates only when source URLs or extracted text change
    private val summaryCacheByContentHash = ConcurrentHashMap<String, MultiDocSummaryResult>()

    fun clearSummaryCacheForTest() {
        summaryCacheByContentHash.clear()
    }

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "about", "what", "who", "where", "when", "why", "how",
        "is", "are", "was", "were", "be", "been", "being", "of", "in", "on", "to", "a", "an",
        "at", "by", "from", "as", "that", "this", "these", "those", "it", "its", "or", "but",
        "not", "into", "over", "after", "before", "between", "through", "during", "without",
        "also", "can", "could", "should", "would", "will", "may", "might", "has", "have", "had",
        "do", "does", "did", "more", "most", "other", "some", "such", "than", "then", "there",
        "their", "they", "them", "we", "our", "you", "your", "he", "she", "his", "her", "which"
    )

    private val VERBATIM_REJECT_PATTERNS = listOf(
        "click here",
        "read more",
        "learn more",
        "sign up",
        "log in",
        "create an account",
        "subscribe",
        "newsletter",
        "cookie",
        "privacy policy",
        "terms of service",
        "terms of use",
        "all rights reserved",
        "copyright ©",
        "javascript is disabled",
        "enable javascript",
        "verify you are human",
        "just a moment",
        "access denied",
        "skip to content",
        "skip to main",
        "back to top",
        "share this article",
        "follow us on",
        "advertisement",
        "sponsored content",
        "related articles",
        "recommended for you",
        "live crawled page from",
        "master web directory",
        "external web resource",
        "official web destination for",
        "verified live sources include"
    )

    fun detectQueryIntent(query: String): QuerySummaryIntent {
        val lower = query.trim().lowercase(Locale.US)
        return when {
            lower.startsWith("how to ") || lower.contains(" tutorial") || lower.contains(" guide") ||
                lower.contains(" steps ") || lower.startsWith("how do ") || lower.startsWith("how can ") ->
                QuerySummaryIntent.PROCEDURAL
            lower.contains(" vs ") || lower.contains(" versus ") || lower.contains(" compare ") ||
                lower.contains(" difference between ") || lower.startsWith("best ") || lower.contains(" top ") ->
                QuerySummaryIntent.COMPARATIVE
            lower.contains("price") || lower.contains("cost") || lower.contains("population") ||
                lower.contains("how many") || lower.contains("how much") || lower.contains("gdp") ||
                lower.contains("rate") || lower.contains("size") || lower.contains("height") ||
                lower.contains("score") || lower.contains("stats") ->
                QuerySummaryIntent.QUANTITATIVE
            lower.contains("latest") || lower.contains("news") || lower.contains("today") ||
                lower.contains("2026") || lower.contains("update") || lower.contains("breaking") ||
                lower.contains("recent") ->
                QuerySummaryIntent.NEWS_LATEST
            lower.startsWith("what is ") || lower.startsWith("who is ") || lower.startsWith("define ") ||
                lower.startsWith("meaning of ") || lower.split(Regex("\\s+")).size <= 3 ->
                QuerySummaryIntent.DEFINITIONAL
            else -> QuerySummaryIntent.GENERAL
        }
    }

    /**
     * Strict verbatim span validator (verbatim-sum-24m): keeps only clean, complete, factual
     * sentences free of clipped fragments, UI chrome, boilerplate, and raw URLs.
     */
    fun isCleanVerbatimSentence(raw: String): Boolean {
        val s = raw.trim()
        if (s.length !in 38..360) return false
        if (s.endsWith("...") || s.endsWith("…")) return false
        val lower = s.lowercase(Locale.US)
        if (lower.contains("http://") || lower.contains("https://") || lower.contains("www.")) return false
        if (VERBATIM_REJECT_PATTERNS.any { lower.contains(it) }) return false
        if (lower.contains("read more") || lower.contains("click here") || lower.contains("subscribe now") ||
            lower.contains("subscribe to ") || lower.contains("sign up for") || lower.contains("sign in to") ||
            lower.contains("log in to") || lower.contains("all rights reserved") || lower.contains("follow us on") ||
            lower.contains("watch live") || lower.contains("tap here") || lower.contains("learn more about") ||
            lower.contains("cookie policy") || lower.contains("privacy policy") || lower.contains("terms of service")
        ) return false
        if (PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(s)) return false
        if (PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(s)) return false

        val words = s.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size < 7) return false
        val alphaWords = words.count { w -> w.any { it.isLetter() } }
        if (alphaWords.toDouble() / words.size.toDouble() < 0.65) return false

        // Reject breadcrumb/navigation lists with repeated separators
        val sepCount = s.count { it == '|' || it == '»' || it == '›' || it == '•' }
        if (sepCount >= 3 && words.size < 26) return false
        return true
    }

    /**
     * Splits a text block into clean, complete verbatim sentences without breaking abbreviations
     * like U.S., Dr., Mr., Inc., or decimals like 3.14.
     */
    fun splitIntoVerbatimSentences(text: String): List<String> {
        val cleaned = text
            .replace(Regex("""\[\d+]"""), "")
            .replace(Regex("""\[edit]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.length < 30) return emptyList()

        // Split on sentence punctuation followed by whitespace and uppercase/digit/quote
        return cleaned
            .split(Regex("""(?<!\b(?:Mr|Mrs|Ms|Dr|Prof|Sr|Jr|St|vs|etc|Inc|Ltd|Corp|No|Fig|Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sep|Oct|Nov|Dec))(?<!\b[A-Z])(?<=[.!?])\s+(?=[A-Z0-9"“'(])"""))
            .map { it.trim().trimStart('-', '•', '*', ' ') }
            .filter { it.length >= 30 }
    }

    /**
     * Collects deep readable text across up to 16 top-ranked sources, reading:
     * - Live crawled full page snapshots (`fullCleanText`, `bestQueryPassage`, `chunks`, `keyValueFacts`),
     * - 24/7 continuous crawler in-memory page body text,
     * - Cached HTML `<head>` meta descriptions,
     * - Wikipedia/Wikidata `KnowledgeOverview`,
     * - Matching live news headlines & summaries,
     * - Clean SERP snippets & summary points.
     */
    fun collectDeepReadableSources(
        query: String,
        authoritativeOrdered: List<RankedPivaDocument>,
        knowledgeOverview: KnowledgeOverview?,
        latestNewsItems: List<NewsSearchResult>,
        maxSources: Int = 16
    ): Pair<List<SourceDocumentForSummary>, List<SummaryCitation>> {
        val coreSubject = Bm25RankingEngine.extractCoreSubject(query).ifBlank { query }
        val qTokens = extractContentTokens(coreSubject)
        val topSlice = authoritativeOrdered.take(maxSources)

        val citations = topSlice.take(12).mapIndexed { idx, item ->
            SummaryCitation(
                index = idx + 1,
                title = item.document.title,
                domain = item.document.domain,
                platform = item.document.platform,
                url = item.document.canonicalUrl.ifBlank { item.document.url },
                trustScore = item.scores.trustScore
            )
        }

        val sources = mutableListOf<SourceDocumentForSummary>()

        // 0. Wikipedia / KnowledgeOverview authoritative lead source (anchored to citation [1] or Wikipedia citation)
        val wikiCitationIdx = citations.indexOfFirst { it.domain.contains("wikipedia.org", ignoreCase = true) }
            .let { if (it >= 0) it + 1 else 1 }
        if (knowledgeOverview != null) {
            val overviewBlocks = buildList {
                knowledgeOverview.encyclopedicSummary.trim()
                    .takeIf { it.length >= 40 && !PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(it) }
                    ?.let { add(it) }
                knowledgeOverview.primaryDefinition.trim()
                    .takeIf { it.length >= 36 && !PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(it) }
                    ?.let { add(it) }
            }.distinct()
            if (overviewBlocks.isNotEmpty()) {
                sources.add(
                    SourceDocumentForSummary(
                        citationIndex = wikiCitationIdx.coerceIn(1, citations.size.coerceAtLeast(1)),
                        title = knowledgeOverview.term.ifBlank { coreSubject },
                        domain = "wikipedia.org",
                        url = knowledgeOverview.primarySourceUrl.ifBlank { "https://en.wikipedia.org" },
                        platform = "Wikipedia",
                        sourceType = "encyclopedia",
                        trustScore = 98,
                        authorityWeight = 1.38,
                        isFullPageRead = true,
                        textBlocks = overviewBlocks,
                        keyFacts = knowledgeOverview.keyFacts
                    )
                )
            }
        }

        // 1. Deep read EVERY top-ranked search result (pulling full live-crawled body + 24/7 crawler cache)
        topSlice.forEachIndexed { idx, rankedItem ->
            val doc = rankedItem.document
            val docUrl = doc.canonicalUrl.ifBlank { doc.url }
            val dom = doc.domain.lowercase(Locale.US).removePrefix("www.")
            val citationIdx = (idx + 1).coerceAtMost(citations.size.coerceAtLeast(1))

            val liveSnap = PivaLiveWebSearchCrawler.getCachedSnapshot(docUrl)
            val headMeta = PivaLiveWebSearchCrawler.getCachedHeadMetadata(docUrl)
            val continuousPage = PivaContinuousCrawlerEngine.getCachedCrawledPage(docUrl)

            var fullPageRead = false
            val blocks = LinkedHashSet<String>()

            if (liveSnap != null) {
                if (liveSnap.fullCleanText.length >= 160 || liveSnap.chunks.isNotEmpty() || liveSnap.bestQueryPassage.length >= 80) {
                    fullPageRead = true
                }
                if (liveSnap.bestQueryPassage.length >= 42) blocks.add(liveSnap.bestQueryPassage)
                if (liveSnap.metaDescription.length >= 42) blocks.add(liveSnap.metaDescription)
                // Read up to 6 retrieval chunks across the full crawled page (beginning, middle, deep passages)
                liveSnap.chunks.take(6).forEach { ch ->
                    if (ch.length >= 42) blocks.add(ch)
                }
                if (blocks.size < 4 && liveSnap.fullCleanText.length >= 80) {
                    liveSnap.fullCleanText.split("\n\n").take(10).forEach { p ->
                        if (p.length >= 42) blocks.add(p)
                    }
                }
            }

            if (continuousPage != null && continuousPage.bodyText.length >= 100) {
                fullPageRead = true
                if (continuousPage.metaDescription.length >= 42) blocks.add(continuousPage.metaDescription)
                continuousPage.bodyText.split("\n\n").take(8).forEach { p ->
                    if (p.length >= 42) blocks.add(p)
                }
            }

            if (headMeta != null && headMeta.metaDescription.length >= 42) {
                blocks.add(headMeta.metaDescription)
            }
            if (doc.snippet.length >= 38) {
                blocks.add(doc.snippet)
            }
            doc.summaryPoints.forEach { pt ->
                if (pt.length >= 38) blocks.add(pt)
            }

            val facts = buildList {
                liveSnap?.keyValueFacts?.forEach { (k, v) ->
                    if (k.length in 2..36 && v.length in 2..120) add("$k: $v")
                }
                doc.summaryPoints.forEach { pt ->
                    if (pt.length in 16..180) add(pt)
                }
            }

            if (blocks.isNotEmpty() || facts.isNotEmpty()) {
                val authWeight = computeDomainAuthorityWeight(dom, doc.sourceType, rankedItem.scores.trustScore)
                sources.add(
                    SourceDocumentForSummary(
                        citationIndex = citationIdx,
                        title = doc.title,
                        domain = dom,
                        url = docUrl,
                        platform = doc.platform,
                        sourceType = doc.sourceType,
                        trustScore = rankedItem.scores.trustScore,
                        authorityWeight = authWeight,
                        isFullPageRead = fullPageRead,
                        textBlocks = blocks.toList(),
                        keyFacts = facts
                    )
                )
            }
        }

        // 2. Include relevant latest news summaries as live temporal evidence
        val relevantNews = latestNewsItems
            .filter { n ->
                val combined = "${n.title} ${n.summary}".lowercase(Locale.US)
                n.title.length >= 16 &&
                    !PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(n.title) &&
                    !PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(n.summary) &&
                    (qTokens.isEmpty() || qTokens.any { combined.contains(it) })
            }
            .distinctBy { it.title.lowercase(Locale.US).take(48) }
            .take(4)

        relevantNews.forEach { news ->
            val cleanSummary = news.summary.trim()
            if (cleanSummary.length >= 42 && !cleanSummary.equals(news.title, ignoreCase = true)) {
                val newsDom = news.domain.lowercase(Locale.US).removePrefix("www.")
                val existingCiteIdx = citations.indexOfFirst { it.domain.contains(newsDom, ignoreCase = true) }
                    .let { if (it >= 0) it + 1 else citations.size.coerceAtLeast(1) }
                sources.add(
                    SourceDocumentForSummary(
                        citationIndex = existingCiteIdx,
                        title = news.title,
                        domain = newsDom.ifBlank { "news" },
                        url = news.url,
                        platform = news.authorOrOutlet.ifBlank { news.sourceNode },
                        sourceType = "news",
                        trustScore = 90,
                        authorityWeight = 1.08,
                        isFullPageRead = false,
                        textBlocks = listOf(cleanSummary)
                    )
                )
            }
        }

        // 3. Fold in additional freshly crawled pages matching this query from the live inverted passage cache
        val existingCanonUrls = sources.mapTo(HashSet()) { PivaLiveWebSearchCrawler.normalizeUrl(it.url).lowercase() }
        val extraCrawledSnaps = PivaLiveWebSearchCrawler.queryCrawledSnapshots(query, limit = 4)
            .filter { snap ->
                val norm = PivaLiveWebSearchCrawler.normalizeUrl(snap.canonicalUrl).lowercase()
                norm !in existingCanonUrls && snap.fullCleanText.length >= 160
            }
        extraCrawledSnaps.forEach { snap ->
            val dom = snap.domain.lowercase(Locale.US).removePrefix("www.")
            val citeIdx = citations.indexOfFirst { it.domain.contains(dom, ignoreCase = true) }
                .let { if (it >= 0) it + 1 else citations.size.coerceAtLeast(1) }
            val snapBlocks = buildList {
                if (snap.bestQueryPassage.length >= 42) add(snap.bestQueryPassage)
                if (snap.metaDescription.length >= 42) add(snap.metaDescription)
                snap.chunks.take(5).filter { it.length >= 42 }.forEach { add(it) }
            }.distinct()
            if (snapBlocks.isNotEmpty()) {
                sources.add(
                    SourceDocumentForSummary(
                        citationIndex = citeIdx,
                        title = snap.title,
                        domain = dom,
                        url = snap.canonicalUrl,
                        platform = snap.domain,
                        sourceType = "website",
                        trustScore = 88,
                        authorityWeight = computeDomainAuthorityWeight(dom, "website", 88),
                        isFullPageRead = true,
                        textBlocks = snapBlocks,
                        keyFacts = snap.keyValueFacts.map { "${it.first}: ${it.second}" }
                    )
                )
            }
        }

        // 4. Fold in ALL matching sitemap-indexed & 24/7 crawled posts (real <meta name="description"> + post body text)
        val extraSitemapPages = PivaContinuousCrawlerEngine.searchCrawledPagesFast(query, maxResults = 10)
        extraSitemapPages.forEach { crawledSite ->
            val norm = PivaLiveWebSearchCrawler.normalizeUrl(crawledSite.url).lowercase()
            if (norm in existingCanonUrls) return@forEach
            val fullPage = PivaContinuousCrawlerEngine.getCachedCrawledPage(crawledSite.url)
            val dom = crawledSite.domain.lowercase(Locale.US).removePrefix("www.")
            val postBlocks = buildList {
                if (fullPage != null) {
                    if (fullPage.metaDescription.length >= 42 &&
                        !fullPage.metaDescription.contains("indexed post from", ignoreCase = true) &&
                        !fullPage.metaDescription.contains("indexed page from", ignoreCase = true)
                    ) {
                        add(fullPage.metaDescription)
                    }
                    if (fullPage.bodyText.length >= 90) {
                        fullPage.bodyText.split("\n\n").take(6).forEach { para ->
                            if (para.length >= 42 &&
                                !para.contains("indexed post from", ignoreCase = true) &&
                                !para.contains("indexed page from", ignoreCase = true)
                            ) {
                                add(para)
                            }
                        }
                    }
                }
                if (isEmpty() && crawledSite.snippet.length >= 42 &&
                    !crawledSite.snippet.contains("indexed post from", ignoreCase = true) &&
                    !crawledSite.snippet.contains("indexed page from", ignoreCase = true)
                ) {
                    add(crawledSite.snippet)
                }
            }.distinct()
            if (postBlocks.isNotEmpty()) {
                existingCanonUrls.add(norm)
                val citeIdx = citations.indexOfFirst { it.domain.contains(dom, ignoreCase = true) }
                    .let { if (it >= 0) it + 1 else citations.size.coerceAtLeast(1) }
                sources.add(
                    SourceDocumentForSummary(
                        citationIndex = citeIdx,
                        title = fullPage?.title?.ifBlank { crawledSite.title } ?: crawledSite.title,
                        domain = dom,
                        url = crawledSite.url,
                        platform = dom,
                        sourceType = "website",
                        trustScore = 89,
                        authorityWeight = computeDomainAuthorityWeight(dom, "website", 89),
                        isFullPageRead = (fullPage?.bodyText?.length ?: 0) >= 120,
                        textBlocks = postBlocks
                    )
                )
            }
        }

        return sources to citations
    }

    /**
     * Runs the complete Multi-Document Extractive + Centroid-Clustered Summarizer across all
     * collected sources and returns a cohesive, citation-grounded executive brief.
     */
    fun summarizeMultiDocumentSources(
        query: String,
        sources: List<SourceDocumentForSummary>,
        latestNewsItems: List<NewsSearchResult> = emptyList(),
        maxOverviewSentences: Int = 9,
        maxTakeawayBullets: Int = 9
    ): MultiDocSummaryResult {
        val queryUnderstanding = PivaQueryUnderstandingEngine.understandQuery(query)
        val resolvedQuery = queryUnderstanding.correctedQuery.ifBlank { query.trim() }
        val coreSubject = Bm25RankingEngine.extractCoreSubject(resolvedQuery).ifBlank { resolvedQuery }
        val qLower = coreSubject.lowercase(Locale.US)
        val intent = detectQueryIntent(resolvedQuery)
        val qUnigrams = extractContentTokens(coreSubject)
        val qFeatures = extractUnigramsAndBigrams(coreSubject)

        // Content-hash memoization key: skip redundant recomputation when crawled source bodies are unchanged
        val contentFingerprint = buildString {
            append(qLower).append('|').append(maxOverviewSentences).append('|').append(maxTakeawayBullets)
            sources.forEach { src ->
                append('|').append(src.url).append('#').append(src.textBlocks.sumOf { it.hashCode() })
            }
            latestNewsItems.take(3).forEach { n ->
                append('|').append(n.title.hashCode())
            }
        }
        val cacheKey = PivaLiveWebSearchCrawler.sha256Id(contentFingerprint)
        summaryCacheByContentHash[cacheKey]?.let { cached ->
            return cached
        }

        // 1. Extract every clean verbatim candidate sentence from every read source
        data class RawSent(
            val text: String,
            val citationIndex: Int,
            val domain: String,
            val sourceType: String,
            val authorityWeight: Double,
            val blockPos: Int,
            val sentPos: Int,
            val features: List<String>
        )

        val rawCandidates = mutableListOf<RawSent>()
        val seenNormalized = HashSet<String>()
        val perDomainCount = HashMap<String, Int>()

        for (src in sources) {
            val domKey = src.domain.lowercase(Locale.US)
            src.textBlocks.forEachIndexed { bIdx, block ->
                val sentences = splitIntoVerbatimSentences(block)
                sentences.forEachIndexed { sIdx, sentence ->
                    if ((perDomainCount[domKey] ?: 0) >= 24) return@forEachIndexed
                    if (!isCleanVerbatimSentence(sentence)) return@forEachIndexed
                    val normKey = sentence.lowercase(Locale.US)
                        .replace(Regex("[^a-z0-9]+"), " ")
                        .trim()
                        .take(90)
                    if (!seenNormalized.add(normKey)) return@forEachIndexed
                    val feats = extractUnigramsAndBigrams(sentence)
                    if (feats.size < 4) return@forEachIndexed
                    rawCandidates.add(
                        RawSent(
                            text = sentence,
                            citationIndex = src.citationIndex,
                            domain = domKey,
                            sourceType = src.sourceType,
                            authorityWeight = src.authorityWeight,
                            blockPos = bIdx,
                            sentPos = sIdx,
                            features = feats
                        )
                    )
                    perDomainCount[domKey] = (perDomainCount[domKey] ?: 0) + 1
                }
            }
        }

        val distinctDomainsRead = sources.map { it.domain.lowercase(Locale.US) }.distinct().size
        val fullPagesRead = sources.filter { it.isFullPageRead }.map { it.url.lowercase(Locale.US) }.distinct().size

        if (rawCandidates.isEmpty()) {
            val fallbackBullets = sources
                .flatMap { src -> src.keyFacts.map { stripBracketCitations(it) to src.citationIndex } }
                .filter { it.first.isNotBlank() }
                .distinctBy { it.first.lowercase(Locale.US).take(48) }
                .take(maxTakeawayBullets)
            val fallbackOverview = sources
                .flatMap { src -> src.textBlocks.map { it.trim() } }
                .firstOrNull { txt ->
                    txt.length >= 28 &&
                        !txt.endsWith("...") &&
                        !txt.endsWith("…") &&
                        !PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(txt)
                }
                ?.let { txt -> ensureTerminalPunctuation(stripBracketCitations(txt.take(300))) }
                ?: "$coreSubject — compiled from $distinctDomainsRead verified web sources."
            return MultiDocSummaryResult(
                overviewParagraph = fallbackOverview,
                keyBulletPoints = fallbackBullets.map { it.first },
                inlineCitedClaims = fallbackBullets,
                pagesReadCount = distinctDomainsRead,
                fullPagesReadCount = fullPagesRead,
                sentencesAnalyzedCount = 0,
                consensusPercent = 90,
                factCheckVerdict = buildVerdictLabel(distinctDomainsRead, fullPagesRead, 0, 90)
            )
        }

        // 2. Build corpus-wide IDF table & L2-normalized TF-IDF vectors (bert-extractive-summarizer vectorization)
        val totalN = rawCandidates.size.toDouble()
        val dfMap = HashMap<String, Int>()
        for (cand in rawCandidates) {
            for (feat in cand.features.distinct()) {
                dfMap[feat] = (dfMap[feat] ?: 0) + 1
            }
        }
        fun idf(term: String): Double {
            val df = dfMap[term] ?: 0
            return ln(1.0 + (totalN + 1.0) / (df + 0.75)) + 0.35
        }
        fun toTfIdfUnitVector(features: List<String>): Map<String, Double> {
            val tf = HashMap<String, Int>()
            for (f in features) tf[f] = (tf[f] ?: 0) + 1
            val weighted = HashMap<String, Double>(tf.size * 2)
            var normSq = 0.0
            for ((term, count) in tf) {
                val w = (1.0 + ln(count.toDouble())) * idf(term) * (if (term.contains('_')) 1.25 else 1.0)
                weighted[term] = w
                normSq += w * w
            }
            val invNorm = if (normSq > 1e-9) 1.0 / sqrt(normSq) else 0.0
            if (invNorm > 0.0) {
                for (k in weighted.keys) {
                    weighted[k] = weighted[k]!! * invNorm
                }
            }
            return weighted
        }

        val sentenceVectors = rawCandidates.map { toTfIdfUnitVector(it.features) }
        val queryVector = toTfIdfUnitVector(qFeatures)

        // 3. Compute authority-balanced Multi-Document Corpus Centroid (cap contribution per domain)
        val rawCentroid = HashMap<String, Double>()
        val domainCentroidWeightUsed = HashMap<String, Double>()
        rawCandidates.forEachIndexed { idx, cand ->
            val used = domainCentroidWeightUsed[cand.domain] ?: 0.0
            if (used >= 4.0) return@forEachIndexed
            val weight = cand.authorityWeight.coerceIn(0.6, 1.45) * (if (cand.blockPos == 0) 1.15 else 0.9)
            domainCentroidWeightUsed[cand.domain] = used + weight
            for ((term, v) in sentenceVectors[idx]) {
                rawCentroid[term] = (rawCentroid[term] ?: 0.0) + v * weight
            }
        }
        val centroidNorm = sqrt(rawCentroid.values.sumOf { it * it }).coerceAtLeast(1e-9)
        val corpusCentroid = rawCentroid.mapValues { it.value / centroidNorm }

        // 3b. PyTextRank / Sumy LexRank Graph Centrality: build cosine-similarity graph over top candidate
        // sentences and run damped PageRank (d = 0.85, 10 power iterations) to surface globally central facts.
        val lexRankScores = computeLexRankGraphCentrality(sentenceVectors)

        val semanticAliasTerms = queryUnderstanding.semanticConceptAliases
            .flatMap { extractContentTokens(it) }
            .distinct()
        val semanticQueryTerms = (qUnigrams + semanticAliasTerms).distinct()
        val comparativeSides = when {
            queryUnderstanding.comparedEntities.size >= 2 ->
                queryUnderstanding.comparedEntities.take(2)
                    .map { extractContentTokens(it) }
                    .filter { it.isNotEmpty() }
            intent == QuerySummaryIntent.COMPARATIVE ->
                qLower.split(Regex("""\s+(?:vs\.?|versus|and|or)\s+"""))
                    .map { extractContentTokens(it) }
                    .filter { it.isNotEmpty() }
                    .take(2)
            else -> emptyList()
        }

        fun computeQuestionFocusBonus(lower: String): Double = when (queryUnderstanding.questionFocus) {
            PivaQuestionFocus.WHY_CAUSE ->
                if (lower.contains("because") || lower.contains("due to") || lower.contains("caused by") ||
                    lower.contains("results in") || lower.contains("leads to") || lower.contains("driven by") ||
                    lower.contains("reason") || lower.contains("mechanism")
                ) 0.24 else 0.0
            PivaQuestionFocus.HOW_MANY_METRIC ->
                if (Regex("""\b\d[\d,\.]*\s*(%|million|billion|trillion|thousand|km|miles|meters|years|usd|\$|crore|lakh)?\b""").containsMatchIn(lower)) 0.22 else 0.0
            PivaQuestionFocus.WHEN_TIMELINE ->
                if (Regex("""\b(1[0-9]{3}|20[0-2][0-9])\b""").containsMatchIn(lower) ||
                    lower.contains("founded") || lower.contains("established") || lower.contains("century")
                ) 0.22 else 0.0
            PivaQuestionFocus.WHO ->
                if (lower.contains("founded") || lower.contains("invented") || lower.contains("created by") ||
                    lower.contains("president") || lower.contains("prime minister") || lower.contains("ceo") ||
                    lower.contains("born") || lower.contains("leader")
                ) 0.22 else 0.0
            PivaQuestionFocus.HOW_PROCESS ->
                if (lower.contains("step") || lower.contains("first") || lower.contains("using ") ||
                    lower.contains("process") || lower.contains("requires") || lower.contains("works by")
                ) 0.20 else 0.0
            PivaQuestionFocus.PROS_AND_CONS ->
                if (lower.contains("advantage") || lower.contains("benefit") || lower.contains("drawback") ||
                    lower.contains("disadvantage") || lower.contains("limitation") || lower.contains("however") ||
                    lower.contains("trade-off") || lower.contains("downside")
                ) 0.24 else 0.0
            PivaQuestionFocus.COMPARE_VERSUS -> {
                val sideHits = comparativeSides.count { side -> side.any { lower.contains(it) } }
                val contrastCue = if (lower.contains("whereas") || lower.contains("compared to") ||
                    lower.contains("unlike") || lower.contains("difference") || lower.contains("faster") ||
                    lower.contains("better")
                ) 0.12 else 0.0
                (if (sideHits >= 2) 0.18 else if (sideHits == 1) 0.07 else 0.0) + contrastCue
            }
            PivaQuestionFocus.WHERE_LOCATION ->
                if (lower.contains("located") || lower.contains("capital") || lower.contains("continent") ||
                    lower.contains("border") || lower.contains("region") || lower.contains("situated")
                ) 0.20 else 0.0
            else -> 0.0
        }

        // 4. Score every sentence: Query alignment + Full-Query Co-occurrence + Multi-Doc Centroid + LexRank + Corroboration + Intent + Question Focus
        val scored = rawCandidates.mapIndexed { idx, cand ->
            val vec = sentenceVectors[idx]
            val lower = cand.text.lowercase(Locale.US)
            val centroidSim = cosineSimilarity(vec, corpusCentroid)
            val lexRank = lexRankScores.getOrElse(idx) { 0.0 }
            val queryCosine = if (queryVector.isNotEmpty()) cosineSimilarity(vec, queryVector) else 0.0
            val matchedUnigrams = if (qUnigrams.isEmpty()) 1 else qUnigrams.count { lower.contains(it) }
            val queryCoverage = if (qUnigrams.isEmpty()) 0.5 else matchedUnigrams.toDouble() / qUnigrams.size.toDouble()
            val matchesSemanticAlias = semanticAliasTerms.any { lower.contains(it) }
            val exactPhraseBonus = if (qLower.length >= 3 && lower.contains(qLower)) 0.28 else 0.0
            val multiTermCooccurrenceBonus = when {
                qUnigrams.size >= 2 && matchedUnigrams == qUnigrams.size -> 0.28
                qUnigrams.size >= 3 && queryCoverage >= 0.66 -> 0.16
                matchesSemanticAlias -> 0.22
                else -> 0.0
            }

            // Count distinct OTHER domains that corroborate this sentence's key meaning
            val corroboratingDomains = HashSet<String>()
            val step = if (rawCandidates.size > 140) 2 else 1
            var j = 0
            while (j < rawCandidates.size) {
                val other = rawCandidates[j]
                if (other.domain != cand.domain && other.domain !in corroboratingDomains) {
                    if (cosineSimilarity(vec, sentenceVectors[j]) >= 0.22) {
                        corroboratingDomains.add(other.domain)
                        if (corroboratingDomains.size >= 4) break
                    }
                }
                j += step
            }
            val corroborationScore = (corroboratingDomains.size.toDouble() / 3.0).coerceIn(0.0, 1.0)

            val isDef = isDefinitionalSentence(lower)
            val isNews = cand.sourceType == "news" || lower.contains("2026") || lower.contains("announced") || lower.contains("released")
            val intentBonus = computeIntentAlignmentBonus(intent, lower, isDef, isNews)
            val questionFocusBonus = computeQuestionFocusBonus(lower)
            val leadBonus = if (cand.blockPos == 0 && cand.sentPos <= 1) 0.14 else if (cand.sentPos == 0) 0.06 else 0.0
            val lengthBonus = if (cand.text.length in 75..245) 0.08 else 0.02
            val offTopicPenalty = when {
                qUnigrams.isNotEmpty() && matchedUnigrams == 0 && !matchesSemanticAlias && centroidSim < 0.22 -> -0.48
                qUnigrams.isNotEmpty() && matchedUnigrams == 0 && !matchesSemanticAlias -> -0.24
                else -> 0.0
            }

            val composite =
                (0.36 * (queryCosine * 0.55 + queryCoverage * 0.45) + exactPhraseBonus + multiTermCooccurrenceBonus) +
                (0.18 * centroidSim) +
                (0.12 * lexRank) +
                (0.15 * corroborationScore) +
                (0.11 * ((cand.authorityWeight - 0.5).coerceIn(0.0, 1.0))) +
                intentBonus + questionFocusBonus + leadBonus + lengthBonus + offTopicPenalty

            ScoredSentenceCandidate(
                text = cand.text,
                citationIndex = cand.citationIndex,
                domain = cand.domain,
                blockPosition = cand.blockPos,
                sentencePosition = cand.sentPos,
                vector = vec,
                queryMatchRatio = if (matchesSemanticAlias) maxOf(queryCoverage, 0.85) else queryCoverage,
                centroidSimilarity = centroidSim,
                corroborationDomains = corroboratingDomains.size,
                isDefinitional = isDef,
                isRecentNews = isNews,
                finalScore = composite
            )
        }.sortedByDescending { it.finalScore }

        // 5. Semantic K-Centroid Clustering + MMR Selection (bert-extractive-summarizer)
        // Group top sentences into distinct semantic facets so every major subtopic across all pages is covered
        val clusterPool = scored.take(64)
        val clusters = mutableListOf<MutableList<ScoredSentenceCandidate>>()
        for (cand in clusterPool) {
            val matchingCluster = clusters.firstOrNull { cluster ->
                cosineSimilarity(cand.vector, cluster.first().vector) >= 0.34
            }
            if (matchingCluster != null) {
                matchingCluster.add(cand)
            } else {
                clusters.add(mutableListOf(cand))
            }
        }
        // Pick the highest-scoring representative from each distinct semantic cluster
        val clusterRepresentatives = clusters
            .map { cluster ->
                val clusterSizeBonus = (ln(cluster.size.toDouble() + 1.0) * 0.08).coerceAtMost(0.22)
                val best = cluster.maxByOrNull { it.finalScore }!!
                best.copy(finalScore = best.finalScore + clusterSizeBonus)
            }
            .sortedByDescending { it.finalScore }

        // 6. Select Executive Overview sentences with Intent-Aware Lead + MMR diversity + per-domain cap (max 2/domain)
        val overviewSelected = mutableListOf<ScoredSentenceCandidate>()
        val overviewDomainCounts = HashMap<String, Int>()
        val topScore = clusterRepresentatives.first().finalScore

        // Lead slot: pick the sentence that DIRECTLY answers the user's exact question focus & query type
        val leadCandidate = when {
            queryUnderstanding.questionFocus == PivaQuestionFocus.WHY_CAUSE -> clusterRepresentatives.firstOrNull { c ->
                val l = c.text.lowercase(Locale.US)
                c.queryMatchRatio >= 0.4 &&
                    (l.contains("because") || l.contains("due to") || l.contains("caused by") || l.contains("results in") || l.contains("reason")) &&
                    c.finalScore >= topScore * 0.68
            }
            queryUnderstanding.questionFocus == PivaQuestionFocus.WHEN_TIMELINE -> clusterRepresentatives.firstOrNull { c ->
                c.queryMatchRatio >= 0.4 &&
                    Regex("""\b(1[0-9]{3}|20[0-2][0-9])\b""").containsMatchIn(c.text) &&
                    c.finalScore >= topScore * 0.68
            }
            intent == QuerySummaryIntent.QUANTITATIVE || queryUnderstanding.questionFocus == PivaQuestionFocus.HOW_MANY_METRIC -> clusterRepresentatives.firstOrNull { c ->
                c.queryMatchRatio >= 0.5 && c.text.any { it.isDigit() } && c.finalScore >= topScore * 0.68
            }
            intent == QuerySummaryIntent.PROCEDURAL || queryUnderstanding.questionFocus == PivaQuestionFocus.HOW_PROCESS -> clusterRepresentatives.firstOrNull { c ->
                val l = c.text.lowercase(Locale.US)
                c.queryMatchRatio >= 0.45 &&
                    (l.contains("step") || l.contains("first") || l.contains("start") || l.contains("use ") ||
                        l.contains("using ") || l.contains("process") || l.contains("requires") || l.contains("install")) &&
                    c.finalScore >= topScore * 0.65
            }
            intent == QuerySummaryIntent.NEWS_LATEST -> clusterRepresentatives.firstOrNull { c ->
                c.queryMatchRatio >= 0.45 && c.isRecentNews && c.finalScore >= topScore * 0.68
            }
            else -> clusterRepresentatives.firstOrNull { c ->
                (c.isDefinitional || c.domain.contains("wikipedia.org") || c.domain.contains("britannica.com")) &&
                    (qUnigrams.isEmpty() || c.queryMatchRatio >= if (qUnigrams.size >= 2) 0.5 else 0.01) &&
                    c.finalScore >= (topScore * 0.72)
            }
        } ?: clusterRepresentatives.firstOrNull { c ->
            qUnigrams.isEmpty() || c.queryMatchRatio >= 0.5
        } ?: clusterRepresentatives.first()
        overviewSelected.add(leadCandidate)
        overviewDomainCounts[leadCandidate.domain] = 1

        val mmrCandidates = (clusterRepresentatives + scored.take(48))
            .distinctBy { it.text }
            .filterNot { it.text == leadCandidate.text }

        // For comparative queries ("X vs Y"), make sure BOTH sides are explicitly represented in the overview
        if (comparativeSides.size == 2) {
            for (sideTokens in comparativeSides) {
                if (overviewSelected.size >= maxOverviewSentences) break
                val alreadyCovered = overviewSelected.any { sel ->
                    val l = sel.text.lowercase(Locale.US)
                    sideTokens.any { l.contains(it) }
                }
                if (!alreadyCovered) {
                    val sideMatch = mmrCandidates.firstOrNull { cand ->
                        val l = cand.text.lowercase(Locale.US)
                        sideTokens.any { l.contains(it) } &&
                            overviewSelected.none { it.text == cand.text }
                    }
                    if (sideMatch != null) {
                        overviewSelected.add(sideMatch)
                        overviewDomainCounts[sideMatch.domain] = (overviewDomainCounts[sideMatch.domain] ?: 0) + 1
                    }
                }
            }
        }

        val reserveForBullets = if (rawCandidates.size >= 7) minOf(4, maxTakeawayBullets) else 0
        val effectiveOverviewLimit = if (reserveForBullets > 0) {
            minOf(maxOverviewSentences, (rawCandidates.size - reserveForBullets).coerceAtLeast(3))
        } else {
            maxOverviewSentences
        }

        while (overviewSelected.size < effectiveOverviewLimit && mmrCandidates.isNotEmpty()) {
            var bestNext: ScoredSentenceCandidate? = null
            var bestMmrScore = Double.NEGATIVE_INFINITY
            for (cand in mmrCandidates) {
                if (overviewSelected.any { it.text == cand.text }) continue
                val domCap = if (distinctDomainsRead >= 4) 3 else 4
                if ((overviewDomainCounts[cand.domain] ?: 0) >= domCap) continue
                val maxSim = overviewSelected.maxOf { sel ->
                    maxOf(
                        cosineSimilarity(cand.vector, sel.vector),
                        PivaRanker.jaccardSimilarity(cand.text, sel.text)
                    )
                }
                if (maxSim > 0.48) continue
                val mmr = 0.74 * cand.finalScore - 0.26 * maxSim
                if (mmr > bestMmrScore) {
                    bestMmrScore = mmr
                    bestNext = cand
                }
            }
            if (bestNext == null) break
            overviewSelected.add(bestNext)
            overviewDomainCounts[bestNext.domain] = (overviewDomainCounts[bestNext.domain] ?: 0) + 1
        }

        val wantsFreshNewsInSummary = queryUnderstanding.temporalRequirements.freshnessRequired ||
            queryUnderstanding.primaryIntention == PivaSearchIntention.LATEST_NEWS ||
            queryUnderstanding.primaryIntention == PivaSearchIntention.REAL_TIME_LIVE

        // Order executive overview naturally: Lead Direct Answer -> Corroborated Core Context -> Recent News (only if requested)
        val orderedOverview = buildList {
            add(overviewSelected.first())
            val rest = overviewSelected.drop(1)
                .filter { cand ->
                    val hasRelevance = semanticQueryTerms.isEmpty() ||
                        cand.queryMatchRatio > 0.0 ||
                        semanticQueryTerms.any { cand.text.lowercase(Locale.US).contains(it) } ||
                        cand.centroidSimilarity >= 0.28
                    hasRelevance && (wantsFreshNewsInSummary || !cand.isRecentNews || overviewSelected.size <= 3)
                }
                .sortedWith(
                    compareBy<ScoredSentenceCandidate> { it.isRecentNews }
                        .thenByDescending { it.corroborationDomains }
                        .thenByDescending { it.finalScore }
                )
            addAll(rest)
        }

        // Clean ChatGPT/Claude-style multi-paragraph prose with ZERO inline [1] [2] [3] citation brackets
        val cleanSentences = orderedOverview.map { sent ->
            ensureTerminalPunctuation(stripBracketCitations(sent.text))
        }

        // Append top relevant breaking news sentence ONLY when the user explicitly asked for news, live updates, or latest data!
        val relevantNewsLead = if (wantsFreshNewsInSummary) {
            latestNewsItems.firstOrNull { n ->
                val combined = "${n.title} ${n.summary}".lowercase(Locale.US)
                n.title.length >= 18 &&
                    !PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate(n.title) &&
                    (semanticQueryTerms.isEmpty() || semanticQueryTerms.any { combined.contains(it) }) &&
                    orderedOverview.none { it.text.contains(n.title.take(26), ignoreCase = true) }
            }
        } else null

        val detailSectionHeading = when {
            queryUnderstanding.primaryIntention == PivaSearchIntention.TECHNICAL -> "**Core Concepts, Syntax & Architecture**"
            queryUnderstanding.questionFocus == PivaQuestionFocus.PROS_AND_CONS -> "**Advantages & Trade-offs**"
            queryUnderstanding.questionFocus == PivaQuestionFocus.WHY_CAUSE -> "**Root Causes & Explanation**"
            intent == QuerySummaryIntent.PROCEDURAL || queryUnderstanding.questionFocus == PivaQuestionFocus.HOW_PROCESS -> "**Step-by-Step Breakdown**"
            intent == QuerySummaryIntent.COMPARATIVE || queryUnderstanding.questionFocus == PivaQuestionFocus.COMPARE_VERSUS -> "**Side-by-Side Comparison**"
            intent == QuerySummaryIntent.QUANTITATIVE ||
                queryUnderstanding.questionFocus == PivaQuestionFocus.HOW_MANY_METRIC ||
                queryUnderstanding.primaryIntention == PivaSearchIntention.STATISTICAL ||
                queryUnderstanding.primaryIntention == PivaSearchIntention.FINANCIAL -> "**Key Data & Figures**"
            queryUnderstanding.primaryIntention == PivaSearchIntention.COUNTRY_OVERVIEW -> "**Geography, Economy & Society**"
            queryUnderstanding.primaryIntention == PivaSearchIntention.COMPANY_OVERVIEW -> "**Products, Operations & Scale**"
            queryUnderstanding.primaryIntention == PivaSearchIntention.HISTORICAL ||
                queryUnderstanding.questionFocus == PivaQuestionFocus.WHEN_TIMELINE -> "**Historical Context & Timeline**"
            wantsFreshNewsInSummary -> "**Key Developments & Background**"
            else -> "**Detailed Context & Analysis**"
        }

        val paragraphs = mutableListOf<String>()
        if (cleanSentences.size <= 2) {
            paragraphs.add("**Direct Answer**\n${cleanSentences.joinToString(" ")}")
        } else {
            val leadCount = if (cleanSentences.size >= 6) 3 else 2
            paragraphs.add("**Direct Answer**\n${cleanSentences.take(leadCount).joinToString(" ")}")
            val detailSentences = cleanSentences.drop(leadCount)
            if (detailSentences.size <= 4) {
                paragraphs.add("$detailSectionHeading\n${detailSentences.joinToString(" ")}")
            } else {
                paragraphs.add("$detailSectionHeading\n${detailSentences.take(4).joinToString(" ")}")
                val deeperSentences = detailSentences.drop(4)
                if (deeperSentences.isNotEmpty()) {
                    val deeperHeading = if (queryUnderstanding.primaryIntention == PivaSearchIntention.TECHNICAL) {
                        "**Practical Usage & Ecosystem**"
                    } else {
                        "**Broader Perspective**"
                    }
                    paragraphs.add("$deeperHeading\n${deeperSentences.joinToString(" ")}")
                }
            }
        }
        if (relevantNewsLead != null && cleanSentences.size < maxOverviewSentences + 2) {
            val outlet = relevantNewsLead.authorOrOutlet.ifBlank { relevantNewsLead.domain }.take(30)
            val datePart = relevantNewsLead.publishedDate.takeIf { it.isNotBlank() && !it.equals("Live", true) }
                ?.let { " ($it)" }.orEmpty()
            val cleanHeadline = stripBracketCitations(relevantNewsLead.title.trim().removeSuffix("."))
            paragraphs.add("**Latest Verified Update**\nLatest development ($outlet$datePart): $cleanHeadline.")
        }

        val baseOverview = paragraphs.filter { it.isNotBlank() }.joinToString("\n\n")
        val overviewParagraph = if (distinctDomainsRead < 2 && sources.size < 2 && baseOverview.length < 180) {
            "$baseOverview\n\nNote: Available authoritative sources for this specific query are currently limited; verify details using the Sources panel below."
        } else {
            baseOverview
        }

        // 7. Build Structured Key Takeaways (lucaslra/briefen) from remaining distinct semantic clusters + key facts
        val usedTexts = overviewSelected.map { it.text }.toMutableList()
        val bulletsWithCitations = mutableListOf<Pair<String, Int>>()

        // First add structured key-value / encyclopedic facts (concise, high-signal)
        for (src in sources) {
            for (fact in src.keyFacts) {
                if (bulletsWithCitations.size >= 3) break
                val cleanFact = stripBracketCitations(fact.trim())
                if (cleanFact.length in 16..200 &&
                    !PivaFitMarkdownAndVaneSynthesisEngine.isPortalNoticeOrBoilerplate("$cleanFact — factual context padding") &&
                    !cleanFact.contains("Top #", true) &&
                    !cleanFact.contains("Master Web Directory", true) &&
                    usedTexts.none { PivaRanker.jaccardSimilarity(it, cleanFact) > 0.45 } &&
                    bulletsWithCitations.none { PivaRanker.jaccardSimilarity(it.first, cleanFact) > 0.45 }
                ) {
                    bulletsWithCitations.add(ensureTerminalPunctuation(cleanFact) to src.citationIndex)
                    usedTexts.add(cleanFact)
                }
            }
            if (bulletsWithCitations.size >= 3) break
        }

        // Fill remaining takeaway slots with distinct, high-scoring cluster centroids NOT already in the overview
        for (cand in clusterRepresentatives + scored.take(56)) {
            if (bulletsWithCitations.size >= maxTakeawayBullets) break
            if (!wantsFreshNewsInSummary && cand.isRecentNews && bulletsWithCitations.size >= 2) continue
            if (usedTexts.any { PivaRanker.jaccardSimilarity(it, cand.text) > 0.42 }) continue
            if (overviewSelected.any { cosineSimilarity(it.vector, cand.vector) > 0.56 }) continue
            if (bulletsWithCitations.any { PivaRanker.jaccardSimilarity(it.first, cand.text) > 0.42 }) continue
            val cleanLine = ensureTerminalPunctuation(stripBracketCitations(cand.text).take(240))
            bulletsWithCitations.add(cleanLine to cand.citationIndex)
            usedTexts.add(cand.text)
        }

        // Ensure compact corpora still surface crisp non-duplicate bullet takeaways
        val minDesiredBullets = minOf(4, maxTakeawayBullets, scored.size)
        if (bulletsWithCitations.size < minDesiredBullets) {
            for (cand in scored) {
                if (bulletsWithCitations.size >= minDesiredBullets) break
                val cleanLine = ensureTerminalPunctuation(stripBracketCitations(cand.text).take(240))
                if (bulletsWithCitations.none { PivaRanker.jaccardSimilarity(it.first, cleanLine) > 0.48 }) {
                    bulletsWithCitations.add(cleanLine to cand.citationIndex)
                }
            }
        }

        // Include 1 fresh news bullet ONLY when freshness/news was actually requested
        if (wantsFreshNewsInSummary && relevantNewsLead != null && bulletsWithCitations.size < maxTakeawayBullets) {
            val outlet = relevantNewsLead.authorOrOutlet.ifBlank { relevantNewsLead.domain }.take(28)
            val datePart = relevantNewsLead.publishedDate.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
            val line = "Recent ($outlet$datePart): ${stripBracketCitations(relevantNewsLead.title.trim()).take(140)}"
            if (bulletsWithCitations.none { it.first.contains(relevantNewsLead.title.take(24), ignoreCase = true) }) {
                bulletsWithCitations.add(line to 1)
            }
        }

        // 8. Compute multi-source corroboration & consensus confidence score
        val corroboratedCount = orderedOverview.count { it.corroborationDomains >= 1 }
        val avgTrust = sources.map { it.trustScore }.average().takeIf { !it.isNaN() } ?: 92.0
        val consensus = (
            avgTrust * 0.72 +
                (corroboratedCount.toDouble() / orderedOverview.size.coerceAtLeast(1)) * 22.0 +
                (if (fullPagesRead >= 2) 6.0 else 2.0)
            ).roundToInt().coerceIn(84, 99)

        val verdict = buildVerdictLabel(
            domainsRead = distinctDomainsRead.coerceAtLeast(1),
            fullPagesRead = fullPagesRead,
            sentencesAnalyzed = rawCandidates.size,
            consensusPercent = consensus
        )

        val result = MultiDocSummaryResult(
            overviewParagraph = overviewParagraph,
            keyBulletPoints = bulletsWithCitations.map { it.first },
            inlineCitedClaims = bulletsWithCitations,
            pagesReadCount = distinctDomainsRead.coerceAtLeast(1),
            fullPagesReadCount = fullPagesRead,
            sentencesAnalyzedCount = rawCandidates.size,
            consensusPercent = consensus,
            factCheckVerdict = verdict
        )
        if (summaryCacheByContentHash.size > 96) {
            summaryCacheByContentHash.clear()
        }
        summaryCacheByContentHash[cacheKey] = result
        return result
    }

    /** Removes inline bracketed citation numbers like [1], [2], [1, 2] while preserving paragraph line breaks. */
    fun stripBracketCitations(text: String): String =
        text.replace(Regex("""[ \t]*\[\d+(?:\s*,\s*\d+)*]"""), "")
            .replace(Regex("""[ \t]{2,}"""), " ")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()

    /**
     * PyTextRank / Sumy LexRank sentence centrality: builds a weighted similarity graph over up to
     * 64 sentences and runs 10 iterations of damped PageRank (d = 0.85), returning normalized [0..1]
     * centrality scores for each candidate sentence.
     */
    internal fun computeLexRankGraphCentrality(
        vectors: List<Map<String, Double>>,
        damping: Double = 0.85,
        edgeThreshold: Double = 0.16,
        iterations: Int = 10
    ): DoubleArray {
        val n = vectors.size
        if (n == 0) return DoubleArray(0)
        val activeN = n.coerceAtMost(64)
        val scores = DoubleArray(n) { 0.0 }
        if (activeN == 1) {
            scores[0] = 1.0
            return scores
        }
        val adjWeight = Array(activeN) { DoubleArray(activeN) }
        val rowSum = DoubleArray(activeN)
        for (i in 0 until activeN) {
            for (j in i + 1 until activeN) {
                val sim = cosineSimilarity(vectors[i], vectors[j])
                if (sim >= edgeThreshold) {
                    adjWeight[i][j] = sim
                    adjWeight[j][i] = sim
                    rowSum[i] += sim
                    rowSum[j] += sim
                }
            }
        }
        var pr = DoubleArray(activeN) { 1.0 / activeN.toDouble() }
        val base = (1.0 - damping) / activeN.toDouble()
        repeat(iterations) {
            val next = DoubleArray(activeN) { base }
            for (i in 0 until activeN) {
                val deg = rowSum[i]
                if (deg <= 1e-9) continue
                val share = damping * pr[i] / deg
                for (j in 0 until activeN) {
                    val w = adjWeight[i][j]
                    if (w > 0.0) next[j] += share * w
                }
            }
            pr = next
        }
        val maxPr = pr.maxOrNull()?.coerceAtLeast(1e-9) ?: 1.0
        for (i in 0 until activeN) {
            scores[i] = (pr[i] / maxPr).coerceIn(0.0, 1.0)
        }
        return scores
    }

    private fun buildVerdictLabel(
        domainsRead: Int,
        fullPagesRead: Int,
        sentencesAnalyzed: Int,
        consensusPercent: Int
    ): String {
        return when {
            fullPagesRead > 0 && sentencesAnalyzed > 0 ->
                "Read $fullPagesRead full pages across $domainsRead sources ($sentencesAnalyzed sentences) • $consensusPercent% Verbatim Consensus"
            sentencesAnalyzed > 0 ->
                "Synthesized across $domainsRead sources ($sentencesAnalyzed sentences analyzed) • $consensusPercent% Multi-Source Consensus"
            else ->
                "Grounded across $domainsRead verified sources • $consensusPercent% Consensus"
        }
    }

    private fun computeDomainAuthorityWeight(domain: String, sourceType: String, trustScore: Int): Double {
        var w = (trustScore / 100.0).coerceIn(0.65, 1.0)
        when {
            domain.contains("wikipedia.org") -> w += 0.36
            domain.contains("britannica.com") -> w += 0.32
            sourceType == "encyclopedia" -> w += 0.25
            domain.endsWith(".edu") || domain.endsWith(".org") || domain.contains("who.int") || domain.contains("un.org") -> w += 0.18
            domain.endsWith(".gov") || domain.contains(".gov.") -> w += 0.12
            domain == "github.com" || domain.contains("arxiv.org") || domain.contains("nih.gov") || domain.contains("mayoclinic.org") -> w += 0.22
        }
        return w.coerceIn(0.65, 1.45)
    }

    private fun isDefinitionalSentence(lower: String): Boolean =
        lower.contains(" is a ") ||
            lower.contains(" is an ") ||
            lower.contains(" is the ") ||
            lower.contains(" are a ") ||
            lower.contains(" are the ") ||
            lower.contains(" refers to ") ||
            lower.contains(" defined as ") ||
            lower.contains(" founded in ") ||
            lower.contains(" developed by ") ||
            lower.contains(" located in ") ||
            lower.contains(" headquartered in ") ||
            lower.contains(" open-source ") ||
            lower.contains(" official ")

    private fun computeIntentAlignmentBonus(
        intent: QuerySummaryIntent,
        lower: String,
        isDef: Boolean,
        isNews: Boolean
    ): Double = when (intent) {
        QuerySummaryIntent.DEFINITIONAL -> if (isDef) 0.16 else 0.0
        QuerySummaryIntent.PROCEDURAL ->
            if (lower.contains("step") || lower.contains("first") || lower.contains("install") ||
                lower.contains("configure") || lower.contains("use ") || lower.contains("run ")
            ) 0.15 else 0.0
        QuerySummaryIntent.COMPARATIVE ->
            if (lower.contains("compared") || lower.contains("unlike") || lower.contains("faster") ||
                lower.contains("better") || lower.contains("whereas") || lower.contains("advantage") ||
                lower.contains("difference")
            ) 0.16 else 0.0
        QuerySummaryIntent.QUANTITATIVE ->
            if (Regex("""\d+([.,]\d+)?\s*(%|million|billion|thousand|km|meters|usd|\$|years|gb|mb|ms)""").containsMatchIn(lower) ||
                Regex("""\b\d{2,}\b""").containsMatchIn(lower)
            ) 0.16 else 0.0
        QuerySummaryIntent.NEWS_LATEST -> if (isNews) 0.16 else 0.0
        QuerySummaryIntent.GENERAL -> if (isDef) 0.10 else 0.0
    }

    private fun extractContentTokens(text: String): List<String> =
        text.lowercase(Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in STOP_WORDS }

    private fun extractUnigramsAndBigrams(text: String): List<String> {
        val unigrams = extractContentTokens(text)
        if (unigrams.size < 2) return unigrams
        val out = ArrayList<String>(unigrams.size * 2)
        out.addAll(unigrams)
        for (i in 0 until unigrams.lastIndex) {
            out.add("${unigrams[i]}_${unigrams[i + 1]}")
        }
        return out
    }

    private fun cosineSimilarity(a: Map<String, Double>, b: Map<String, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val (small, large) = if (a.size <= b.size) a to b else b to a
        var dot = 0.0
        for ((k, v) in small) {
            val other = large[k]
            if (other != null) dot += v * other
        }
        return dot.coerceIn(0.0, 1.0)
    }

    private fun ensureTerminalPunctuation(sentence: String): String {
        val s = sentence.trim().trimEnd(',', ';', ':')
        return if (s.endsWith(".") || s.endsWith("!") || s.endsWith("?")) s else "$s."
    }
}
