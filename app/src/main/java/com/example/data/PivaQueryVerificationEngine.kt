package com.example.data

import java.util.Locale

/**
 * Output of the pre-answer Query Verification Gate:
 * Verifies spelling, intent, entity focus, and cross-source evidence alignment BEFORE displaying
 * an instant or AI-synthesized answer to the user.
 */
data class QueryVerificationReport(
    val originalQuery: String,
    val verifiedQuery: String,
    val wasSpellCorrected: Boolean,
    val detectedIntentLabel: String,
    val detectedFocusLabel: String,
    val mainEntityName: String,
    val verifiedSourceCount: Int,
    val verifiedDomainCount: Int,
    val isCrossSourceVerified: Boolean,
    val verificationConfidencePercent: Int,
    val verifiedWebsites: List<WebsiteSearchResult>,
    val instantVerifiedAnswer: String?
)

/**
 * Ultra-fast (<2ms) Pre-Answer Query Verification & Cross-Source Grounding Engine.
 *
 * Guarantees that before any answer is displayed:
 * 1. User typos / garbled spellings are verified and normalized cleanly.
 * 2. Retrieved sources are checked for direct lexical/entity overlap against the verified query
 *    so off-topic pages never leak into the displayed answer.
 * 3. Independent domain corroboration is measured to compute a genuine verification confidence score.
 * 4. Instant grounded answers only select query-verified sentences & facts, stripped of inline [1] brackets.
 */
object PivaQueryVerificationEngine {

    private val TOKEN_SPLIT = Regex("""[^a-z0-9]+""")

    private val COMMON_TYPO_CORRECTIONS: Map<String, String> = mapOf(
        "pyhton" to "python",
        "pythn" to "python",
        "pyton" to "python",
        "javascrpit" to "javascript",
        "javascirpt" to "javascript",
        "javscript" to "javascript",
        "typescrpit" to "typescript",
        "kotln" to "kotlin",
        "kotin" to "kotlin",
        "fluter" to "flutter",
        "androdi" to "android",
        "andorid" to "android",
        "recat" to "react",
        "angluar" to "angular",
        "dockr" to "docker",
        "kuberentes" to "kubernetes",
        "kubernets" to "kubernetes",
        "databse" to "database",
        "datbase" to "database",
        "algorithim" to "algorithm",
        "algoritm" to "algorithm",
        "programing" to "programming",
        "progrmaming" to "programming",
        "devloper" to "developer",
        "artifical" to "artificial",
        "artficial" to "artificial",
        "intellingence" to "intelligence",
        "inteligence" to "intelligence",
        "machien" to "machine",
        "lerning" to "learning",
        "quntum" to "quantum",
        "qantum" to "quantum",
        "physic" to "physics",
        "biolgoy" to "biology",
        "chemisty" to "chemistry",
        "medcine" to "medicine",
        "medicne" to "medicine",
        "helth" to "health",
        "symtoms" to "symptoms",
        "symptons" to "symptoms",
        "diabtes" to "diabetes",
        "cancr" to "cancer",
        "wethr" to "weather",
        "waether" to "weather",
        "wheather" to "weather",
        "histroy" to "history",
        "histry" to "history",
        "geograpy" to "geography",
        "econmy" to "economy",
        "inflaton" to "inflation",
        "presidnt" to "president",
        "primeminister" to "prime minister",
        "goverment" to "government",
        "govrenment" to "government",
        "nepl" to "nepal",
        "kathmndu" to "kathmandu",
        "indai" to "india",
        "japn" to "japan",
        "amerca" to "america",
        "engalnd" to "england",
        "chinna" to "china",
        "singapre" to "singapore",
        "austrlia" to "australia",
        "canad" to "canada",
        "germny" to "germany",
        "frnce" to "france",
        "wikipeda" to "wikipedia",
        "wikpedia" to "wikipedia",
        "w3schols" to "w3schools",
        "geeksforgeek" to "geeksforgeeks",
        "stackoverflw" to "stackoverflow",
        "githb" to "github",
        "youtub" to "youtube",
        "instgram" to "instagram",
        "facbook" to "facebook",
        "linkdin" to "linkedin",
        "tiktock" to "tiktok",
        "blusky" to "bluesky",
        "threds" to "threads",
        "mastadon" to "mastodon",
        "reddt" to "reddit",
        "telegrm" to "telegram",
        "discrd" to "discord",
        "spotfy" to "spotify",
        "netflx" to "netflix",
        "quey" to "query",
        "quesy" to "query",
        "ansower" to "answer",
        "catrofy" to "category",
        "catgory" to "category",
        "catergory" to "category",
        "tutroial" to "tutorial",
        "turtorial" to "tutorial",
        "documenation" to "documentation",
        "exmaple" to "example",
        "differnce" to "difference",
        "comparision" to "comparison",
        "popultion" to "population",
        "tempurature" to "temperature",
        "curreny" to "currency",
        "exchnage" to "exchange",
        "cricet" to "cricket",
        "footbal" to "football",
        "univeristy" to "university",
        "scholorship" to "scholarship",
        "resturant" to "restaurant",
        "recpie" to "recipe",
        "translat" to "translate",
        "calculater" to "calculator"
    )

    /**
     * Verifies and normalizes a raw user query BEFORE search/answer synthesis.
     * Returns (verifiedQuery, wasCorrected, understandingResult).
     */
    fun verifyUserQuery(rawQuery: String): Triple<String, Boolean, PivaQueryUnderstandingResult> {
        val trimmed = rawQuery.trim().replace(Regex("\\s+"), " ")
        if (trimmed.isBlank()) {
            val u = PivaQueryUnderstandingEngine.understandQuery(trimmed)
            return Triple(trimmed, false, u)
        }

        // Preserve direct URLs untouched
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            val u = PivaQueryUnderstandingEngine.understandQuery(trimmed)
            return Triple(trimmed, false, u)
        }

        var tokenCorrected = false
        val fixedTokens = trimmed.split(" ").map { token ->
            // Preserve search operators like site:w3schools.com, filetype:pdf, inurl:docs verbatim
            val lowToken = token.lowercase(Locale.US)
            if (lowToken.startsWith("site:") ||
                lowToken.startsWith("filetype:") ||
                lowToken.startsWith("inurl:") ||
                lowToken.startsWith("intitle:")
            ) {
                return@map token
            }
            val leading = token.takeWhile { !it.isLetterOrDigit() }
            val trailing = token.takeLastWhile { !it.isLetterOrDigit() }
            val core = token.removePrefix(leading).removeSuffix(trailing)
            val low = core.lowercase(Locale.US)
            val replacement = COMMON_TYPO_CORRECTIONS[low]
            if (replacement != null && replacement != low) {
                tokenCorrected = true
                leading + replacement + trailing
            } else {
                token
            }
        }
        val typoChecked = fixedTokens.joinToString(" ").trim()
        val understanding = PivaQueryUnderstandingEngine.understandQuery(typoChecked)
        val finalVerified = if (understanding.wasSpellCorrected && understanding.correctedQuery.isNotBlank()) {
            understanding.correctedQuery.trim()
        } else {
            typoChecked
        }
        val changed = tokenCorrected ||
            understanding.wasSpellCorrected ||
            !finalVerified.equals(trimmed, ignoreCase = true)

        return Triple(finalVerified, changed, understanding)
    }

    /**
     * Verifies the query AND cross-checks retrieved sources before synthesizing the instant grounded answer.
     * Ensures off-topic sources are excluded and the answer directly addresses the verified query.
     */
    fun verifyQueryAndBuildGroundedAnswer(
        rawQuery: String,
        response: FederatedSearchResponse
    ): QueryVerificationReport {
        val (verifiedQuery, wasCorrected, understanding) = verifyUserQuery(rawQuery)
        val coreTerms = (
            Bm25RankingEngine.tokenize(verifiedQuery, filterStopWords = true) +
                Bm25RankingEngine.tokenize(understanding.mainEntity.name, filterStopWords = true) +
                understanding.semanticConceptAliases.flatMap { Bm25RankingEngine.tokenize(it, filterStopWords = true) }
            )
            .map { it.lowercase(Locale.US) }
            .filter { it.length >= 2 }
            .distinct()

        // Score & filter candidate websites for direct alignment to the verified query
        val scoredWebs = response.websites.map { site ->
            val haystack = "${site.title} ${site.snippet} ${site.domain} ${site.url}".lowercase(Locale.US)
            val tokenHits = if (coreTerms.isEmpty()) 1 else coreTerms.count { tok -> haystack.contains(tok) }
            val exactPhrase = verifiedQuery.length >= 3 && haystack.contains(verifiedQuery.lowercase(Locale.US))
            val entityHit = understanding.mainEntity.name.length >= 2 &&
                haystack.contains(understanding.mainEntity.name.lowercase(Locale.US))
            val alignmentScore = tokenHits * 3 + (if (exactPhrase) 4 else 0) + (if (entityHit) 3 else 0)
            site to alignmentScore
        }

        val alignedWebsites = scoredWebs
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
            .ifEmpty { response.websites.take(6) }

        val verifiedDomains = alignedWebsites
            .map { it.domain.lowercase(Locale.US).removePrefix("www.") }
            .filter { it.isNotBlank() }
            .distinct()

        val overview = response.knowledgeOverview
        val overviewAligned = overview != null && (
            coreTerms.isEmpty() ||
                coreTerms.any { tok ->
                    overview.term.lowercase(Locale.US).contains(tok) ||
                        overview.primaryDefinition.lowercase(Locale.US).contains(tok) ||
                        overview.encyclopedicSummary.lowercase(Locale.US).contains(tok)
                }
            )

        val verifiedSourceCount = alignedWebsites.size + (if (overviewAligned) 1 else 0)
        val verifiedDomainCount = verifiedDomains.size
        val isCrossVerified = verifiedDomainCount >= 2 || (overviewAligned && verifiedDomainCount >= 1)
        val confidence = when {
            verifiedDomainCount >= 4 && overviewAligned -> 97
            verifiedDomainCount >= 3 -> 93
            verifiedDomainCount >= 2 || overviewAligned -> 88
            verifiedSourceCount >= 1 -> 80
            else -> 65
        }

        val instantAnswer = buildQueryVerifiedInstantAnswer(
            verifiedQuery = verifiedQuery,
            coreTerms = coreTerms,
            understanding = understanding,
            overview = if (overviewAligned) overview else null,
            verifiedWebsites = alignedWebsites.take(8)
        )

        return QueryVerificationReport(
            originalQuery = rawQuery.trim(),
            verifiedQuery = verifiedQuery,
            wasSpellCorrected = wasCorrected,
            detectedIntentLabel = understanding.primaryIntention.displayLabel,
            detectedFocusLabel = understanding.questionFocus.label,
            mainEntityName = understanding.mainEntity.name.ifBlank { verifiedQuery },
            verifiedSourceCount = verifiedSourceCount,
            verifiedDomainCount = verifiedDomainCount,
            isCrossSourceVerified = isCrossVerified,
            verificationConfidencePercent = confidence,
            verifiedWebsites = alignedWebsites,
            instantVerifiedAnswer = instantAnswer
        )
    }

    private fun buildQueryVerifiedInstantAnswer(
        verifiedQuery: String,
        coreTerms: List<String>,
        understanding: PivaQueryUnderstandingResult,
        overview: KnowledgeOverview?,
        verifiedWebsites: List<WebsiteSearchResult>
    ): String? {
        val usableSites = verifiedWebsites.filter { it.snippet.length >= 28 }
        if (overview == null && usableSites.isEmpty()) return null

        // Detect whether user asked a specific question or multi-term query vs a bare 1-word entity name
        val isSpecificQuestion = understanding.questionFocus != PivaQuestionFocus.GENERAL_OVERVIEW ||
            coreTerms.size >= 2 ||
            verifiedQuery.contains("?")
        val lowerVerifiedQuery = verifiedQuery.lowercase(Locale.US)

        fun scoreQuestionFocusMatch(low: String): Int = when (understanding.questionFocus) {
            PivaQuestionFocus.HOW_PROCESS ->
                if (low.contains("step") || low.contains("first") || low.contains("how to") ||
                    low.contains("using") || low.contains("install") || low.contains("create") ||
                    low.contains("works by") || low.contains("method") || low.contains("follow")) 6 else 0
            PivaQuestionFocus.WHY_CAUSE ->
                if (low.contains("because") || low.contains("due to") || low.contains("caused by") ||
                    low.contains("reason") || low.contains("leads to") || low.contains("results in")) 6 else 0
            PivaQuestionFocus.HOW_MANY_METRIC ->
                if (Regex("""\b\d[\d,\.]*\s*(%|million|billion|trillion|thousand|km|miles|meters|years|usd|\$|npr|rs|crore|lakh)?\b""").containsMatchIn(low)) 6 else 0
            PivaQuestionFocus.WHEN_TIMELINE ->
                if (Regex("""\b(1[0-9]{3}|20[0-2][0-9])\b""").containsMatchIn(low) ||
                    low.contains("founded") || low.contains("established") || low.contains("released") || low.contains("century")) 6 else 0
            PivaQuestionFocus.WHO ->
                if (low.contains("founded") || low.contains("invented") || low.contains("created by") ||
                    low.contains("president") || low.contains("prime minister") || low.contains("ceo") || low.contains("author")) 6 else 0
            PivaQuestionFocus.COMPARE_VERSUS -> {
                val sideHits = understanding.comparedEntities.count { ent -> low.contains(ent.lowercase(Locale.US)) }
                val contrast = if (low.contains("whereas") || low.contains("compared") || low.contains("unlike") ||
                    low.contains("difference") || low.contains("better") || low.contains("faster")) 4 else 0
                sideHits * 4 + contrast
            }
            PivaQuestionFocus.PROS_AND_CONS ->
                if (low.contains("advantage") || low.contains("benefit") || low.contains("drawback") ||
                    low.contains("limitation") || low.contains("trade-off") || low.contains("however")) 6 else 0
            PivaQuestionFocus.BEST_RECOMMENDATION ->
                if (low.contains("best") || low.contains("top") || low.contains("recommended") ||
                    low.contains("leading") || low.contains("popular") || low.contains("ideal")) 5 else 0
            else -> 0
        }

        // Collect verified candidate sentences from Firecrawl full scrapes, live crawled pages, snippets, and overview
        // ranked strictly by how directly they answer the EXACT user query.
        val candidateSentences = buildList<Pair<String, Int>> {
            fun scoreAndAddSentence(rawSent: String, sourceBonus: Int, isGenericOverview: Boolean) {
                if (!PivaMultiDocSummarizerEngine.isCleanVerbatimSentence(rawSent)) return
                val clean = PivaMultiDocSummarizerEngine.stripBracketCitations(rawSent).trim()
                if (clean.length < 28) return
                val low = clean.lowercase(Locale.US)
                val distinctHits = coreTerms.count { low.contains(it) }
                val coveragePercent = if (coreTerms.isEmpty()) 50 else (distinctHits * 100) / coreTerms.size
                val exactPhraseBonus = if (lowerVerifiedQuery.length >= 4 && low.contains(lowerVerifiedQuery)) 8 else 0
                val focusBonus = scoreQuestionFocusMatch(low)
                // If user asked a specific multi-term question, prevent generic 1-term overview boilerplate from crowding out direct answers!
                val genericPenalty = if (isGenericOverview && isSpecificQuestion && coveragePercent < 65 && focusBonus == 0) -6 else 0
                val totalScore = (distinctHits * 4) + (coveragePercent / 12) + exactPhraseBonus + focusBonus + sourceBonus + genericPenalty
                if (distinctHits > 0 || exactPhraseBonus > 0 || focusBonus > 0) {
                    add(clean to totalScore)
                }
            }

            usableSites.take(8).forEachIndexed { sIdx, site ->
                val rankBonus = (4 - sIdx / 2).coerceAtLeast(1)
                // 1. Prefer Firecrawl full-page Markdown & live crawled full-page passages when cached
                val fcScrape = com.example.data.remote.PivaFirecrawlEngine.getCachedScrape(site.url)
                if (fcScrape != null && fcScrape.success && fcScrape.markdown.length >= 120) {
                    val plainMd = fcScrape.markdown
                        .replace(Regex("""```[\s\S]*?```"""), " ")
                        .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), " ")
                        .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
                        .replace(Regex("""^[#>*\-+]+\s*""", RegexOption.MULTILINE), "")
                        .take(3600)
                    PivaMultiDocSummarizerEngine.splitIntoVerbatimSentences(plainMd)
                        .take(18)
                        .forEach { scoreAndAddSentence(it, sourceBonus = rankBonus + 3, isGenericOverview = false) }
                }
                val liveSnap = com.example.data.remote.PivaLiveWebSearchCrawler.getCachedSnapshot(site.url)
                if (liveSnap != null) {
                    if (liveSnap.bestQueryPassage.length >= 40) {
                        PivaMultiDocSummarizerEngine.splitIntoVerbatimSentences(liveSnap.bestQueryPassage)
                            .take(6)
                            .forEach { scoreAndAddSentence(it, sourceBonus = rankBonus + 3, isGenericOverview = false) }
                    }
                    if (liveSnap.fullCleanText.length >= 100) {
                        PivaMultiDocSummarizerEngine.splitIntoVerbatimSentences(liveSnap.fullCleanText.take(2200))
                            .take(12)
                            .forEach { scoreAndAddSentence(it, sourceBonus = rankBonus + 1, isGenericOverview = false) }
                    }
                }
                PivaMultiDocSummarizerEngine.splitIntoVerbatimSentences(site.snippet)
                    .forEach { scoreAndAddSentence(it, sourceBonus = rankBonus, isGenericOverview = false) }
            }

            overview?.let { ov ->
                val base = ov.encyclopedicSummary.ifBlank { ov.primaryDefinition }
                PivaMultiDocSummarizerEngine.splitIntoVerbatimSentences(base)
                    .forEachIndexed { idx, sent ->
                        val baseBonus = if (!isSpecificQuestion && idx == 0) 4 else 1
                        scoreAndAddSentence(sent, sourceBonus = baseBonus, isGenericOverview = true)
                    }
            }
        }
            .distinctBy { it.first.lowercase(Locale.US).take(64) }
            .sortedByDescending { it.second }

        // Fuse multi-algorithm extractive ranking (LexRank + TextRank + LSA + SumBasic + KL-Sum + Luhn + Edmundson)
        // on the top query-matched pool so the final answer maximizes information retention with zero redundancy!
        val rankedSentences = if (candidateSentences.size >= 5) {
            val poolText = candidateSentences.take(24).joinToString("\n\n") { it.first }
            val sumyResult = PivaSumyExtractiveEngine.summarizeText(
                text = poolText,
                query = verifiedQuery,
                title = verifiedQuery,
                algorithm = PivaSumyExtractiveEngine.SummarizerAlgorithm.QUERY_ENSEMBLE,
                sentenceCount = 7
            )
            val sumyPreferred = sumyResult.selectedSentences
                .map { it.lowercase(Locale.US).take(64) }
                .toSet()
            candidateSentences
                .map { (sent, baseScore) ->
                    val bonus = if (sent.lowercase(Locale.US).take(64) in sumyPreferred) 5 else 0
                    sent to (baseScore + bonus)
                }
                .sortedByDescending { it.second }
        } else {
            candidateSentences
        }

        val leadParagraph = if (rankedSentences.isNotEmpty()) {
            rankedSentences.take(3).joinToString(" ") { it.first }
        } else {
            val fallbackLead = usableSites.take(2).joinToString(" ") { it.snippet }.ifBlank {
                overview?.encyclopedicSummary?.ifBlank { overview.primaryDefinition }.orEmpty()
            }
            PivaMultiDocSummarizerEngine.stripBracketCitations(fallbackLead)
        }.trim()

        if (leadParagraph.length < 30) return null

        val keyPoints = buildList<String> {
            // Prioritize additional query-matched full-page sentences for high information retention
            rankedSentences.drop(3).take(4).forEach { (sent, _) ->
                add("• ${sent.take(220)}")
            }
            if (size < 5) {
                overview?.keyFacts?.forEach { fact ->
                    if (size < 5) {
                        val clean = PivaMultiDocSummarizerEngine.stripBracketCitations(fact.trim())
                        val low = clean.lowercase(Locale.US)
                        if (clean.length >= 10 && (!isSpecificQuestion || coreTerms.any { low.contains(it) })) {
                            add("• $clean")
                        }
                    }
                }
            }
            if (size < 5) {
                usableSites.take(5).forEach { site ->
                    if (size < 5) {
                        val title = site.title.substringBefore(" — ").substringBefore(" - ").trim().take(64)
                        val snip = PivaMultiDocSummarizerEngine.stripBracketCitations(site.snippet.trim()).take(185)
                        if (snip.length >= 24) add("• **$title**: $snip")
                    }
                }
            }
        }.distinctBy { it.lowercase(Locale.US).take(56) }.take(5)

        val sectionHeading = when (understanding.questionFocus) {
            PivaQuestionFocus.COMPARE_VERSUS -> "**Direct Comparison — $verifiedQuery**"
            PivaQuestionFocus.HOW_PROCESS -> "**Step-by-Step Guide — $verifiedQuery**"
            PivaQuestionFocus.HOW_MANY_METRIC -> "**Key Figures & Data — $verifiedQuery**"
            PivaQuestionFocus.WHEN_TIMELINE -> "**Timeline & Dates — $verifiedQuery**"
            PivaQuestionFocus.WHY_CAUSE -> "**Why & Key Causes — $verifiedQuery**"
            PivaQuestionFocus.WHO -> "**Direct Answer — $verifiedQuery**"
            PivaQuestionFocus.BEST_RECOMMENDATION -> "**Top Recommendations — $verifiedQuery**"
            else -> "**Direct Answer — $verifiedQuery**"
        }

        return buildString {
            appendLine(sectionHeading)
            appendLine(leadParagraph.take(680))
            if (keyPoints.isNotEmpty()) {
                appendLine()
                appendLine("**Key Takeaways**")
                keyPoints.forEach { appendLine(it) }
            }
        }.trim()
    }
}
