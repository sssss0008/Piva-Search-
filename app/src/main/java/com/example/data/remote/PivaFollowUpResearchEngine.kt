package com.example.data.remote

import com.example.data.WebsiteSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class CitedEvidenceItem(
    val citationIndex: Int,
    val passage: String,
    val sourceTitle: String,
    val sourceDomain: String,
    val sourceUrl: String,
    val confidenceScore: Double
)

data class FollowUpResearchTurn(
    val id: String,
    val question: String,
    val synthesizedAnswer: String,
    val citedEvidence: List<CitedEvidenceItem>,
    val suggestedNextQuestions: List<String>,
    val sourcesScannedCount: Int,
    val latencyMs: Long
)

/**
 * Citation-Grounded Multi-Turn Follow-Up Research Engine.
 * Answers follow-up questions using live crawled full-page snapshots + targeted on-demand web crawl,
 * attaching clickable [1]..[n] verified live source citations to every extracted evidence point.
 */
object PivaFollowUpResearchEngine {

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "what", "when", "where",
        "which", "about", "into", "their", "there", "have", "been", "were", "will",
        "would", "could", "should", "does", "more", "than", "also", "very", "just",
        "some", "most", "much", "many", "such", "how", "why", "who", "are", "was", "can"
    )

    fun generateStarterFollowUpPrompts(baseQuery: String, citationsCount: Int): List<String> {
        val topic = baseQuery.trim().ifBlank { "this topic" }.take(38)
        return buildList {
            add("Key numbers & facts on $topic")
            add("Latest updates on $topic")
            add("Compare pros & cons of $topic")
            if (citationsCount >= 2) {
                add("How do sources differ on $topic?")
            }
        }
    }

    suspend fun answerFollowUpQuestion(
        baseQuery: String,
        followUpQuestion: String,
        existingWebsites: List<WebsiteSearchResult>,
        allowLiveRefinementCrawl: Boolean = true
    ): FollowUpResearchTurn = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val cleanQuestion = followUpQuestion.trim()
        val combinedTokens = extractMeaningfulTokens("$baseQuery $cleanQuestion")
        val questionTokens = extractMeaningfulTokens(cleanQuestion).ifEmpty { combinedTokens }

        // 1. Collect candidate passages from already-crawled cached live snapshots + existing results
        var candidates = collectEvidenceCandidates(
            websites = existingWebsites,
            questionTokens = questionTokens,
            combinedTokens = combinedTokens
        )

        val topScoreBeforeCrawl = candidates.maxOfOrNull { it.confidenceScore } ?: 0.0
        var scannedCount = existingWebsites.size

        // 2. If local cached passages don't strongly answer the specific follow-up, run a fast live crawl
        if (allowLiveRefinementCrawl && (candidates.size < 2 || topScoreBeforeCrawl < 3.2)) {
            val refinedQuery = if (cleanQuestion.lowercase(Locale.US).contains(baseQuery.trim().lowercase(Locale.US))) {
                cleanQuestion
            } else {
                "$baseQuery $cleanQuestion".trim()
            }
            val liveCrawl = runCatching {
                PivaLiveWebSearchCrawler.searchLiveOpenWeb(
                    rawQuery = refinedQuery,
                    coreSubject = refinedQuery
                )
            }.getOrNull()

            if (liveCrawl != null && liveCrawl.websites.isNotEmpty()) {
                val enriched = runCatching {
                    PivaLiveWebSearchCrawler.crawlAndEnrichTopWebsites(
                        rawQuery = refinedQuery,
                        candidates = liveCrawl.websites.take(6),
                        maxPagesToCrawl = 4
                    ).first
                }.getOrDefault(liveCrawl.websites)
                val merged = (enriched + existingWebsites).distinctBy { it.url.lowercase(Locale.US) }
                scannedCount = merged.size
                candidates = collectEvidenceCandidates(
                    websites = merged,
                    questionTokens = questionTokens,
                    combinedTokens = combinedTokens
                )
            }
        }

        // 3. Pick top 3 diverse sources (max 1 evidence passage per domain when possible)
        val picked = mutableListOf<CitedEvidenceItem>()
        val usedDomains = mutableSetOf<String>()
        for (cand in candidates) {
            if (picked.size >= 3) break
            val dom = cand.sourceDomain.lowercase(Locale.US)
            if (dom !in usedDomains || candidates.size <= 3) {
                usedDomains += dom
                picked += cand.copy(citationIndex = picked.size + 1)
            }
        }

        val answerParagraph = if (picked.isEmpty()) {
            "No direct passages matched \"$cleanQuestion\" across $scannedCount live sources yet. Tap any citation below or refine your follow-up with a specific keyword."
        } else {
            picked.joinToString(" ") { item ->
                val sentence = item.passage.trim().trimEnd('.')
                "$sentence [${item.citationIndex}]."
            }
        }

        val nextPrompts = listOf(
            "Deeper breakdown of ${cleanQuestion.take(30)}",
            "Official stats or timeline for $baseQuery",
            "Related alternatives to $baseQuery"
        )

        FollowUpResearchTurn(
            id = "turn_${System.currentTimeMillis()}_${cleanQuestion.hashCode()}",
            question = cleanQuestion,
            synthesizedAnswer = answerParagraph,
            citedEvidence = picked,
            suggestedNextQuestions = nextPrompts,
            sourcesScannedCount = scannedCount,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        )
    }

    internal fun collectEvidenceCandidates(
        websites: List<WebsiteSearchResult>,
        questionTokens: Set<String>,
        combinedTokens: Set<String>
    ): List<CitedEvidenceItem> {
        val scored = mutableListOf<CitedEvidenceItem>()
        val seenSentenceFingerprints = mutableSetOf<String>()

        websites.take(12).forEach { site ->
            val cached = PivaLiveWebSearchCrawler.getCachedSnapshot(site.url)
            val textPool = buildList {
                if (cached != null) {
                    if (cached.bestQueryPassage.isNotBlank()) add(cached.bestQueryPassage)
                    if (cached.fullCleanText.isNotBlank()) add(cached.fullCleanText.take(3600))
                    cached.keyValueFacts.forEach { (k, v) -> add("$k: $v.") }
                }
                if (site.snippet.isNotBlank()) add(site.snippet)
            }.joinToString(" ")

            val sentences = textPool
                .split(Regex("""(?<=[.!?])\s+"""))
                .map { it.replace(Regex("""\s+"""), " ").trim() }
                .filter { it.length in 35..340 }

            var bestSentence: String? = null
            var bestScore = 0.0

            for (sentence in sentences) {
                val score = scoreSentenceForFollowUp(sentence, questionTokens, combinedTokens)
                if (score > bestScore) {
                    bestScore = score
                    bestSentence = sentence
                }
            }

            if (bestSentence != null && bestScore >= 1.0) {
                val fp = bestSentence.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(48)
                if (seenSentenceFingerprints.add(fp)) {
                    scored += CitedEvidenceItem(
                        citationIndex = 0,
                        passage = bestSentence,
                        sourceTitle = site.title,
                        sourceDomain = site.domain,
                        sourceUrl = site.url,
                        confidenceScore = bestScore + (site.score.domainAuthority * 0.8)
                    )
                }
            }
        }

        return scored.sortedByDescending { it.confidenceScore }
    }

    internal fun scoreSentenceForFollowUp(
        sentence: String,
        questionTokens: Set<String>,
        combinedTokens: Set<String>
    ): Double {
        val lower = sentence.lowercase(Locale.US)
        var score = 0.0
        var qHits = 0
        for (tok in questionTokens) {
            if (lower.contains(tok)) {
                qHits++
                score += 2.2
            }
        }
        for (tok in combinedTokens) {
            if (tok !in questionTokens && lower.contains(tok)) {
                score += 0.85
            }
        }
        if (qHits == 0 && score < 1.5) return 0.0
        if (Regex("""\d""").containsMatchIn(sentence)) score += 0.6
        if (sentence.length in 70..230) score += 0.45
        return score
    }

    private fun extractMeaningfulTokens(text: String): Set<String> {
        return text.lowercase(Locale.US)
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()
    }
}
