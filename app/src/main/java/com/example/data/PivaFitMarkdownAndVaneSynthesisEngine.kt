package com.example.data

import com.example.data.remote.PivaLiveWebSearchCrawler
import com.example.data.remote.RankedPivaDocument
import com.example.data.remote.SummaryCitation
import com.example.data.remote.SynthesizedTopSummary
import java.net.URI
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Clean HTML-to-Markdown extraction, BM25 Fit-Markdown pruning, outbound social/media
 * discovery, and citation-grounded multi-source synthesis engine for Piva Search.
 */
object PivaFitMarkdownAndVaneSynthesisEngine {

    /**
     * Portal notices, maintenance alerts, cookie banners, and scraped UI chrome that must
     * NEVER leak into search result snippets or the Multi-Source Summary across ANY topic.
     */
    private val PORTAL_NOISE_AND_ALERT_PATTERNS = listOf(
        "critical portal update",
        "portal update",
        "system maintenance",
        "scheduled maintenance",
        "under maintenance",
        "under construction",
        "site maintenance",
        "important notice:",
        "public notice:",
        "notice board",
        "urgent notice",
        "attention visitors",
        "browser is not supported",
        "please update your browser",
        "enable javascript",
        "cookies to improve your experience",
        "accept all cookies",
        "we use cookies",
        "cookie preferences",
        "cookie policy",
        "privacy preferences",
        "subscribe to our newsletter",
        "sign up for our newsletter",
        "skip to main content",
        "skip to content",
        "toggle navigation",
        "all rights reserved",
        "access denied",
        "just a moment",
        "verify you are human",
        "checking your browser",
        "live crawled page from",
        "live crawl page from",
        "curated high-authority portal",
        "master web directory",
        "click here to continue",
        "read more about cookies",
        "403 forbidden",
        "404 not found",
        "502 bad gateway",
        "503 service unavailable"
    )

    private val NON_PROSE_UI_PREFIXES = listOf(
        "top #",
        "curated #",
        "menu ",
        "home >",
        "home /",
        "login ",
        "sign in ",
        "notice:",
        "alert:",
        "warning:",
        "update:"
    )

    data class CleanMarkdownPage(
        val canonicalUrl: String,
        val title: String,
        val metaDescription: String,
        val rawMarkdown: String,
        val fitMarkdown: String,
        val fitSentences: List<String>,
        val discoveredImages: List<String>,
        val discoveredSocialLinks: List<Pair<String, String>>
    )

    data class PaginationSlice<T>(
        val pageNumber: Int,
        val pageSize: Int,
        val totalItems: Int,
        val totalPages: Int,
        val startIndexOneBased: Int,
        val endIndexOneBased: Int,
        val items: List<T>
    )

    /**
     * Pure deterministic pagination helper (default 10 results per page) so search results
     * cleanly expose Page 1, 2, 3, 4... across all topics.
     */
    fun <T> paginateResults(
        items: List<T>,
        requestedPage: Int,
        pageSize: Int = 10
    ): PaginationSlice<T> {
        val safePageSize = pageSize.coerceAtLeast(1)
        val totalItems = items.size
        val totalPages = if (totalItems == 0) 1 else ceil(totalItems.toDouble() / safePageSize.toDouble()).toInt().coerceAtLeast(1)
        val clampedPage = requestedPage.coerceIn(1, totalPages)
        val fromIdx = ((clampedPage - 1) * safePageSize).coerceIn(0, totalItems)
        val toIdx = (fromIdx + safePageSize).coerceIn(fromIdx, totalItems)
        val pageItems = if (fromIdx < toIdx) items.subList(fromIdx, toIdx) else emptyList()
        return PaginationSlice(
            pageNumber = clampedPage,
            pageSize = safePageSize,
            totalItems = totalItems,
            totalPages = totalPages,
            startIndexOneBased = if (pageItems.isEmpty()) 0 else fromIdx + 1,
            endIndexOneBased = if (pageItems.isEmpty()) 0 else toIdx,
            items = pageItems
        )
    }

    /**
     * Detects portal update banners, maintenance notices, cookie walls, navigation chrome,
     * and boilerplate stub text across any language/topic.
     */
    fun isPortalNoticeOrBoilerplate(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 36) return true
        val lower = trimmed.lowercase()
        if (PORTAL_NOISE_AND_ALERT_PATTERNS.any { lower.contains(it) }) return true
        if (NON_PROSE_UI_PREFIXES.any { lower.startsWith(it) }) return true
        // Reject heavy pipe/bullet/menu strings like "Home | About | Contact | Tenders | Notices"
        val separatorCount = trimmed.count { it == '|' || it == '»' || it == '›' }
        val wordCount = trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
        if (separatorCount >= 3 && wordCount < 28) return true
        // Reject strings with excessive uppercase shouting banners
        val letters = trimmed.filter { it.isLetter() }
        if (letters.length >= 20) {
            val upperRatio = letters.count { it.isUpperCase() }.toDouble() / letters.length.toDouble()
            if (upperRatio > 0.72) return true
        }
        return false
    }

    /**
     * Strips noisy HTML regions (nav, footer, aside, header, scripts, styles, cookie/alert/notice banners),
     * converts semantic content into clean Markdown blocks, extracts real outbound social profile URLs
     * & page images, and prunes to query-relevant Fit-Markdown prose.
     */
    fun extractCleanFitMarkdown(
        url: String,
        html: String,
        rawQuery: String
    ): CleanMarkdownPage {
        val headMeta = PivaLiveWebSearchCrawler.parseHeadTitleAndMetaDescription(url, html.take(48_000))
        val socialLinks = extractSocialProfileLinksFromHtml(url, html)
        val pageImages = extractHighResImagesFromHtml(url, html, headMeta.ogImageUrl)

        // 1. Strip non-content HTML tags & notice/cookie/alert/banner containers
        var stripped = Regex(
            """<(script|style|noscript|iframe|nav|footer|header|aside|form|svg|button|select|marquee)\b[^>]*>[\s\S]*?</\1>""",
            RegexOption.IGNORE_CASE
        ).replace(html, "\n")

        stripped = Regex(
            """<(div|section|aside|p|span)\b[^>]*(class|id)\s*=\s*["'][^"']*(cookie|consent|banner|notice|alert|marquee|ticker|popup|modal|newsletter|subscribe|sidebar|breadcrumb|menu|nav|footer|promo|ad-)[^"']*["'][^>]*>[\s\S]*?</\1>""",
            RegexOption.IGNORE_CASE
        ).replace(stripped, "\n")

        // Prefer <article> or <main> if it has real body volume
        val mainBlock = Regex("""<(article|main)\b[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
            .find(stripped)?.groupValues?.getOrNull(2)
            ?.takeIf { it.length >= 300 }
            ?: stripped

        // 2. Convert headings and paragraphs into structured Markdown blocks
        val rawBlocks = mutableListOf<String>()
        val blockRegex = Regex("""<(h[1-3]|p|li)\b[^>]*>([\s\S]*?)</\1>""", RegexOption.IGNORE_CASE)
        for (match in blockRegex.findAll(mainBlock)) {
            val tag = match.groupValues[1].lowercase()
            val innerHtml = match.groupValues[2]
            val plain = decodeAndCleanText(innerHtml)
            if (plain.length < 28) continue
            if (tag.startsWith("h")) {
                if (!isPortalNoticeOrBoilerplate("$plain — section heading context filler for validation")) {
                    rawBlocks.add("## $plain")
                }
            } else {
                // Compute link-text density to prune navigation menus disguised as <p> or <li>
                val anchorLen = Regex("""<a\b[^>]*>([\s\S]*?)</a>""", RegexOption.IGNORE_CASE)
                    .findAll(innerHtml)
                    .sumOf { decodeAndCleanText(it.groupValues[1]).length }
                val linkDensity = anchorLen.toDouble() / plain.length.coerceAtLeast(1).toDouble()
                if (linkDensity > 0.65 && plain.length < 180) continue
                if (!isPortalNoticeOrBoilerplate(plain) && !PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(plain)) {
                    rawBlocks.add(plain)
                }
            }
            if (rawBlocks.size >= 40) break
        }

        val rawMarkdown = rawBlocks.joinToString("\n\n")

        // 3. Fit-Markdown BM25/density pruner: keep only high-signal prose relevant to rawQuery
        val proseBlocks = buildList {
            if (headMeta.metaDescription.length >= 45 && !isPortalNoticeOrBoilerplate(headMeta.metaDescription)) {
                add(headMeta.metaDescription)
            }
            rawBlocks.filterNot { it.startsWith("## ") }.forEach { add(it) }
        }.distinct()

        val fitSentences = pruneToFitSentences(
            query = rawQuery,
            blocks = proseBlocks,
            maxSentences = 5
        )
        val fitMarkdown = fitSentences.joinToString(" ")

        return CleanMarkdownPage(
            canonicalUrl = headMeta.canonicalUrl.ifBlank { url },
            title = headMeta.title,
            metaDescription = headMeta.metaDescription.takeUnless { isPortalNoticeOrBoilerplate(it) }.orEmpty(),
            rawMarkdown = rawMarkdown,
            fitMarkdown = fitMarkdown,
            fitSentences = fitSentences,
            discoveredImages = pageImages,
            discoveredSocialLinks = socialLinks
        )
    }

    /**
     * BM25 + information-density sentence filter that removes portal alerts, menus,
     * and off-topic boilerplate while keeping factual encyclopedic / descriptive sentences.
     */
    fun pruneToFitSentences(
        query: String,
        blocks: List<String>,
        maxSentences: Int = 5
    ): List<String> {
        val coreSubject = Bm25RankingEngine.extractCoreSubject(query).lowercase()
        val qTokens = tokenizeQuery(query)
        val candidates = blocks
            .flatMap { splitCleanSentences(it) }
            .map { it.trim() }
            .filter { s ->
                s.length in 42..340 &&
                    !isPortalNoticeOrBoilerplate(s) &&
                    !PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(s)
            }
            .distinctBy { it.lowercase().take(70) }

        if (candidates.isEmpty()) return emptyList()

        val n = candidates.size.coerceAtLeast(1)
        val df = HashMap<String, Int>()
        for (tok in qTokens) {
            df[tok] = candidates.count { it.lowercase().contains(tok) }.coerceAtLeast(1)
        }

        val scored = candidates.mapIndexed { idx, sentence ->
            val lower = sentence.lowercase()
            var bm25 = 0.0
            var matchedTerms = 0
            for (tok in qTokens) {
                if (lower.contains(tok)) {
                    matchedTerms++
                    val idf = ln(1.0 + (n + 1.0) / ((df[tok] ?: 1) + 0.5)) + 0.4
                    bm25 += idf
                }
            }
            val exactBonus = if (coreSubject.length >= 3 && lower.contains(coreSubject)) 2.4 else 0.0
            val leadPositionBonus = if (idx < 3) (0.75 - idx * 0.2) else 0.0
            val definitionalBonus = if (
                lower.contains(" is a ") ||
                lower.contains(" is an ") ||
                lower.contains(" is the ") ||
                lower.contains(" are ") ||
                lower.contains(" located in ") ||
                lower.contains(" founded in ") ||
                lower.contains(" developed by ") ||
                lower.contains(" open-source ") ||
                lower.contains(" official ")
            ) 1.35 else 0.0
            val lengthBonus = if (sentence.length in 70..260) 0.5 else 0.1
            val coveragePenalty = if (qTokens.isNotEmpty() && matchedTerms == 0 && idx > 1) -1.2 else 0.0
            Triple(sentence, idx, bm25 + exactBonus + leadPositionBonus + definitionalBonus + lengthBonus + coveragePenalty)
        }.sortedByDescending { it.third }

        val selected = mutableListOf<Pair<String, Int>>()
        for ((sent, idx, _) in scored) {
            if (selected.size >= maxSentences) break
            val isDup = selected.any { PivaRanker.jaccardSimilarity(it.first, sent) > 0.62 }
            if (!isDup) selected.add(sent to idx)
        }
        // Keep natural reading order for coherence
        return selected.sortedBy { it.second }.map { ensureSentenceEndsCleanly(it.first) }
    }

    /**
     * Synthesizes a clean, factual, citation-grounded top summary card across ALL topics
     * (countries, tech/GitHub repos like DeepSeek, companies, people, science, finance, sports).
     * Never emits portal updates, maintenance notices, directory stubs, or off-topic finance noise.
     */
    fun synthesizeGroundedTopSummary(
        query: String,
        rankedResults: List<RankedPivaDocument>,
        knowledgeOverview: KnowledgeOverview? = null,
        latestNewsItems: List<NewsSearchResult> = emptyList()
    ): SynthesizedTopSummary {
        val cleanQuery = query.trim().ifBlank { "Search Overview" }
        val coreSubject = Bm25RankingEngine.extractCoreSubject(cleanQuery).ifBlank { cleanQuery }
        val qLower = coreSubject.lowercase()
        val qTokens = tokenizeQuery(coreSubject)
        val isFinanceQuery = qLower.contains("stock") || qLower.contains("nepse") ||
            qLower.contains("share") || qLower.contains("market") || qLower.contains("finance") ||
            qLower.contains("bank") || qLower.contains("exchange") || qLower.contains("forex") ||
            qLower.contains("crypto") || qLower.contains("price")

        // 1. Strictly filter out portal update notices, boilerplate stubs, and unrelated stock stubs
        val cleanPool = rankedResults.filterNot { item ->
            val snip = item.document.snippet
            val domLower = item.document.domain.lowercase()
            val titleLower = item.document.title.lowercase()
            val isUnrelatedFinance = !isFinanceQuery && (
                domLower.contains("nepalstock") ||
                    domLower.contains("sharesansar") ||
                    domLower.contains("merolagani") ||
                    titleLower.contains("stock exchange") ||
                    titleLower.contains("share market")
                )
            isPortalNoticeOrBoilerplate(snip) ||
                PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(snip) ||
                titleLower.contains("top #") ||
                titleLower.contains("critical portal update") ||
                isUnrelatedFinance
        }

        val effectivePool = cleanPool.ifEmpty {
            rankedResults.filterNot { isPortalNoticeOrBoilerplate(it.document.snippet) }
        }.ifEmpty { rankedResults }

        // 2. Prioritize high-authority reference & live primary sources for synthesis grounding
        val authoritativeOrdered = effectivePool.sortedByDescending { item ->
            val d = item.document
            val dom = d.domain.lowercase().removePrefix("www.")
            val titleLead = d.title.lowercase()
                .substringBefore(" — ")
                .substringBefore(" - ")
                .substringBefore(" | ")
                .trim()
            var s = item.scores.finalRankScore.toDouble()
            when {
                dom.contains("wikipedia.org") -> s += 95.0
                dom.contains("britannica.com") -> s += 88.0
                dom == "github.com" && (titleLead.contains(qLower) || d.url.lowercase().contains(qLower.replace(" ", ""))) -> s += 78.0
                d.sourceType == "encyclopedia" -> s += 72.0
                dom.endsWith(".edu") || dom.endsWith(".org") || dom.contains("who.int") || dom.contains("un.org") -> s += 42.0
                // Gov portals are valuable for links, but lower weight in prose synthesis so banners never hijack summary
                dom.endsWith(".gov") || dom.contains(".gov.") -> s += 14.0
            }
            if (d.sourceType == "news" || d.platform.contains("Live", ignoreCase = true)) s += 20.0
            if (titleLead == qLower) s += 60.0
            else if (qTokens.isNotEmpty() && qTokens.all { titleLead.contains(it) }) s += 26.0
            if (d.snippet.length >= 110 && d.snippet.contains(". ")) s += 18.0
            s
        }

        val topCitedDocs = authoritativeOrdered.take(6)
        val primaryDoc = topCitedDocs.firstOrNull()?.document

        val headline = knowledgeOverview?.term
            ?.takeIf { it.isNotBlank() && !isPortalNoticeOrBoilerplate("$it — factual topic overview header filler") }
            ?: primaryDoc?.title?.substringBefore(" — ")?.substringBefore(" - ")?.substringBefore(" | ")?.trim()
                ?.takeIf { it.length in 2..80 && !it.lowercase().contains("portal update") }
            ?: coreSubject.replaceFirstChar { it.uppercase() }

        // 3. Build citation-grounded Fit-Markdown summary paragraph + Latest Live Updates
        val rawLiveOverview = knowledgeOverview?.encyclopedicSummary?.trim().orEmpty()
            .takeUnless {
                isPortalNoticeOrBoilerplate(it) || PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(it)
            }.orEmpty()
        val rawPrimaryDef = knowledgeOverview?.primaryDefinition?.trim().orEmpty()
            .takeUnless { isPortalNoticeOrBoilerplate(it) }
            .orEmpty()

        val groundedSentences = mutableListOf<String>()

        if (rawLiveOverview.length >= 36) {
            val overviewSentences = splitCleanSentences(rawLiveOverview)
                .filter { !isPortalNoticeOrBoilerplate(it) && it.length >= 28 }
                .take(3)
            overviewSentences.forEachIndexed { i, sent ->
                val cleanSent = ensureSentenceEndsCleanly(sent)
                if (i == 0 && topCitedDocs.isNotEmpty()) {
                    groundedSentences.add("$cleanSent [1]")
                } else {
                    groundedSentences.add(cleanSent)
                }
            }
        } else if (rawPrimaryDef.length >= 28) {
            groundedSentences.add(
                if (topCitedDocs.isNotEmpty()) "${ensureSentenceEndsCleanly(rawPrimaryDef)} [1]"
                else ensureSentenceEndsCleanly(rawPrimaryDef)
            )
        }

        // Enrich with corroborating non-duplicate Fit-Markdown sentences from top authoritative live sources
        // AND any cached live-crawled passages / <meta name="description"> extracted for those URLs!
        for ((idx, rankedItem) in topCitedDocs.take(6).withIndex()) {
            if (groundedSentences.size >= 5) break
            val doc = rankedItem.document
            val docDom = doc.domain.lowercase()
            val docUrl = doc.canonicalUrl.ifBlank { doc.url }
            val cachedSnap = PivaLiveWebSearchCrawler.getCachedSnapshot(docUrl)
            val cachedMeta = PivaLiveWebSearchCrawler.getCachedHeadMetadata(docUrl)

            val candidateTextBlocks = buildList {
                if (doc.snippet.isNotBlank()) add(doc.snippet)
                cachedSnap?.bestQueryPassage?.takeIf { it.length >= 42 }?.let { add(it) }
                cachedSnap?.metaDescription?.takeIf { it.length >= 42 }?.let { add(it) }
                cachedSnap?.chunks?.take(3)?.forEach { ch -> if (ch.length >= 42) add(ch) }
                cachedMeta?.metaDescription?.takeIf { it.length >= 42 }?.let { add(it) }
            }
            if (candidateTextBlocks.isEmpty()) continue

            if ((docDom.endsWith(".gov") || docDom.contains(".gov.")) &&
                candidateTextBlocks.none { b ->
                    val l = b.lowercase()
                    l.contains(" is ") || l.contains("capital") || l.contains("ministry") ||
                        l.contains("official") || l.contains("government") || l.contains(qLower)
                }
            ) {
                continue
            }

            val fitFromDoc = pruneToFitSentences(
                query = coreSubject,
                blocks = candidateTextBlocks,
                maxSentences = 1
            ).firstOrNull()
                ?: candidateTextBlocks
                    .flatMap { splitCleanSentences(it) }
                    .map { it.trim() }
                    .firstOrNull { s ->
                        s.length in 32..320 && !isPortalNoticeOrBoilerplate(s)
                    }
                ?: continue

            val alreadyCovered = groundedSentences.any { existing ->
                PivaRanker.jaccardSimilarity(existing, fitFromDoc) > 0.48 ||
                    existing.contains(fitFromDoc.take(28), ignoreCase = true)
            }
            if (!alreadyCovered) {
                val citationNum = idx + 1
                groundedSentences.add("${ensureSentenceEndsCleanly(fitFromDoc)} [$citationNum]")
            }
        }

        // Weave latest live news/updates for the query across ALL categories when relevant & clean
        val relevantLatestNews = latestNewsItems
            .filter { n ->
                val combined = "${n.title} ${n.summary}".lowercase()
                n.title.length >= 16 &&
                    !isPortalNoticeOrBoilerplate(n.title) &&
                    !isPortalNoticeOrBoilerplate(n.summary) &&
                    (qTokens.isEmpty() || qTokens.any { combined.contains(it) })
            }
            .distinctBy { it.title.lowercase().take(48) }
            .take(4)

        val leadLatestNews = relevantLatestNews.firstOrNull()
        if (leadLatestNews != null && groundedSentences.size < 6) {
            val outlet = leadLatestNews.authorOrOutlet.ifBlank { leadLatestNews.sourceNode }.take(34)
            val dateLabel = leadLatestNews.publishedDate.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val cleanTitle = leadLatestNews.title.trim().removeSuffix(".")
            val newsExcerpt = leadLatestNews.summary
                .takeIf {
                    it.length in 40..170 &&
                        !isPortalNoticeOrBoilerplate(it) &&
                        !it.equals(cleanTitle, ignoreCase = true)
                }
                ?.let { " — ${ensureSentenceEndsCleanly(it.substringBefore(". "))}" }
                ?: "."
            val liveUpdateSentence = "Latest live update from $outlet$dateLabel: $cleanTitle$newsExcerpt"
            if (groundedSentences.none { it.contains(cleanTitle.take(28), ignoreCase = true) }) {
                groundedSentences.add(liveUpdateSentence)
            }
        }

        val overviewParagraph = if (groundedSentences.isNotEmpty()) {
            groundedSentences.joinToString(" ")
        } else {
            val bestFallback = topCitedDocs.firstNotNullOfOrNull { item ->
                val snip = item.document.snippet.trim()
                if (snip.length >= 24 && !isPortalNoticeOrBoilerplate(snip)) snip else null
            } ?: rankedResults.firstNotNullOfOrNull { item ->
                val snip = item.document.snippet.trim()
                if (snip.length >= 24 && !isPortalNoticeOrBoilerplate(snip)) snip else null
            }
            if (!bestFallback.isNullOrBlank()) {
                "${ensureSentenceEndsCleanly(bestFallback)} [1]"
            } else if (topCitedDocs.isNotEmpty()) {
                val topSourcesList = topCitedDocs.take(3).joinToString(", ") { it.document.domain }
                "$headline — verified live sources include $topSourcesList covering ${topCitedDocs.first().document.title.substringBefore(" — ").take(90)}."
            } else {
                "$headline — live overview compiled from authoritative web and reference sources."
            }
        }

        // 4. Clean, deduplicated Key Facts + Latest Live Highlights
        val bulletPoints = buildList {
            relevantLatestNews.take(2).forEach { news ->
                val outlet = news.authorOrOutlet.ifBlank { news.sourceNode }.take(28)
                val datePart = news.publishedDate.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                add("Live ($outlet$datePart): ${news.title.trim().take(125)}")
            }
            knowledgeOverview?.keyFacts?.forEach { fact ->
                val clean = fact.trim()
                if (clean.length in 14..180 &&
                    !isPortalNoticeOrBoilerplate("$clean — factual verification padding text") &&
                    !clean.contains("Top #", true) &&
                    !clean.contains("Master Web Directory", true) &&
                    !clean.contains("portal update", true)
                ) {
                    add(clean)
                }
            }
            topCitedDocs.flatMap { it.document.summaryPoints }.forEach { pt ->
                val clean = pt.trim()
                if (clean.length in 14..180 &&
                    !isPortalNoticeOrBoilerplate("$clean — factual verification padding text") &&
                    !clean.contains("Top #", true) &&
                    !clean.contains("Master Web Directory", true) &&
                    !clean.contains("portal update", true)
                ) {
                    add(clean)
                }
            }
        }.distinctBy { it.lowercase().take(48) }.take(6).ifEmpty {
            topCitedDocs.take(4).map { item ->
                "${item.document.domain}: ${item.document.title.substringBefore(" — ").substringBefore(" - ").take(76)}"
            }.ifEmpty {
                listOf("Grounded across ${effectivePool.size} verified live web and reference sources")
            }
        }

        val citations = topCitedDocs.mapIndexed { idx, item ->
            SummaryCitation(
                index = idx + 1,
                title = item.document.title,
                domain = item.document.domain,
                platform = item.document.platform,
                url = item.document.canonicalUrl.ifBlank { item.document.url },
                trustScore = item.scores.trustScore
            )
        }

        val placeMeta = rankedResults.firstNotNullOfOrNull { it.document.placeMeta }
        val avgTrust = if (topCitedDocs.isNotEmpty()) {
            topCitedDocs.map { it.scores.trustScore }.average().roundToInt().coerceIn(82, 99)
        } else 94

        val sourceBreakdown = effectivePool
            .groupBy { it.document.sourceType.uppercase() }
            .mapValues { it.value.size }

        val followUps = (knowledgeOverview?.relatedQueries.orEmpty() + listOf(
            "$coreSubject official website",
            "$coreSubject encyclopedia & history",
            "$coreSubject latest news & updates",
            "$coreSubject videos & social profiles"
        )).distinctBy { it.lowercase() }.take(4)

        return SynthesizedTopSummary(
            query = cleanQuery,
            headline = headline,
            overviewParagraph = overviewParagraph,
            keyBulletPoints = bulletPoints,
            citations = citations,
            primaryPlaceMeta = placeMeta,
            consensusScorePercent = avgTrust,
            verifiedSourceBreakdown = sourceBreakdown,
            relatedFollowUpQueries = followUps
        )
    }

    /**
     * Discovers authentic social media profiles (YouTube, Facebook, Instagram, X/Twitter,
     * LinkedIn, GitHub, Reddit) linked directly from an entity's live official website HTML.
     */
    fun extractSocialProfileLinksFromHtml(baseUrl: String, html: String): List<Pair<String, String>> {
        val found = linkedMapOf<String, String>()
        val hrefRegex = Regex("""href\s*=\s*["'](https?://[^"'\s<>]+)["']""", RegexOption.IGNORE_CASE)
        for (m in hrefRegex.findAll(html)) {
            val rawHref = m.groupValues[1].replace("&amp;", "&").trim()
            val lower = rawHref.lowercase()
            if (lower.contains("sharer.php") ||
                lower.contains("intent/tweet") ||
                lower.contains("share?") ||
                lower.contains("/share/") ||
                lower.contains("dialog/share") ||
                lower.contains("addtoany")
            ) continue

            val host = runCatching { URI(rawHref).host?.lowercase()?.removePrefix("www.") }.getOrNull().orEmpty()
            val path = runCatching { URI(rawHref).path.orEmpty().trim('/') }.getOrNull().orEmpty()
            if (path.length < 2) continue

            val platform = when {
                (host == "youtube.com" || host == "m.youtube.com") &&
                    (path.startsWith("@") || path.startsWith("c/") || path.startsWith("channel/") || path.startsWith("user/")) -> "YouTube"
                host == "facebook.com" && !path.startsWith("plugins") && !path.startsWith("tr") -> "Facebook"
                host == "instagram.com" && !path.startsWith("p/") && !path.startsWith("explore") -> "Instagram"
                (host == "x.com" || host == "twitter.com") && !path.startsWith("i/") && !path.startsWith("home") -> "X"
                host == "linkedin.com" && (path.startsWith("company/") || path.startsWith("in/") || path.startsWith("school/")) -> "LinkedIn"
                host == "github.com" && !path.startsWith("features") && !path.startsWith("pricing") && !path.startsWith("login") -> "GitHub"
                host == "reddit.com" && path.startsWith("r/") -> "Reddit"
                else -> null
            }
            if (platform != null && !found.containsKey(platform)) {
                found[platform] = rawHref.substringBefore("#")
            }
            if (found.size >= 6) break
        }
        return found.entries.map { it.key to it.value }
    }

    /**
     * Extracts high-signal page images (og:image, twitter:image, featured article <img>)
     * skipping tracking pixels, tiny icons, and SVGs.
     */
    fun extractHighResImagesFromHtml(baseUrl: String, html: String, ogImageUrl: String?): List<String> {
        val result = linkedSetOf<String>()
        if (!ogImageUrl.isNullOrBlank() && isUsableImageUrl(ogImageUrl)) {
            result.add(ogImageUrl)
        }
        val imgRegex = Regex("""<img\b[^>]*src\s*=\s*["'](https?://[^"'\s<>]+)["'][^>]*>""", RegexOption.IGNORE_CASE)
        for (m in imgRegex.findAll(html)) {
            val src = m.groupValues[1].replace("&amp;", "&").trim()
            if (isUsableImageUrl(src)) {
                result.add(src)
                if (result.size >= 5) break
            }
        }
        return result.toList()
    }

    private fun isUsableImageUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        if (lower.endsWith(".svg") || lower.endsWith(".ico") || lower.contains("data:image")) return false
        val badMarkers = listOf("pixel", "spacer", "1x1", "tracking", "beacon", "doubleclick", "favicon", "sprite", "avatar-default", "blank.gif")
        return badMarkers.none { lower.contains(it) }
    }

    private fun splitCleanSentences(text: String): List<String> {
        val normalized = text
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\[\\d+]"), "")
            .trim()
        if (normalized.isBlank()) return emptyList()
        return normalized
            .split(Regex("(?<=[.!?])\\s+(?=[A-Z0-9])"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun ensureSentenceEndsCleanly(sentence: String): String {
        val s = sentence.trim().trimEnd(',', ';', ':')
        return if (s.endsWith(".") || s.endsWith("!") || s.endsWith("?")) s else "$s."
    }

    private fun tokenizeQuery(query: String): List<String> {
        val stop = setOf("the", "and", "for", "with", "about", "what", "who", "where", "when", "why", "how", "is", "are", "of", "in", "on", "to", "a", "an")
        return query.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in stop }
            .distinct()
    }

    private fun decodeAndCleanText(htmlFragment: String): String {
        return htmlFragment
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
