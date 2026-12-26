package com.example.data

import com.example.data.local.DomainPreferenceEntity
import com.example.data.remote.PivaHybridLinkRanker
import com.example.data.remote.PivaLiveWebSearchCrawler
import kotlin.math.ln
import kotlin.math.pow

/**
 * Piva Search Ranker v6 — Production Multi-Signal Hybrid Ranking Engine.
 *
 * Fixes the core flaws of flat-bonus heuristics by combining:
 * 1. Smoothed Field-Weighted BM25F across 4 independently length-normalized fields
 *    (Title 4.2x, URL/Domain 2.4x, Snippet/Crawled Body 1.8x, Keywords/Tags 1.6x)
 *    with positive smooth IDF so common query terms never collapse to zero.
 * 2. Steep Query-Term Coverage Coordination (coord^1.75): pages matching 100% of
 *    meaningful query terms decisively beat partial 1-of-4 keyword matches.
 * 3. Navigational Official-Site Recognition: brand/site queries surface the official
 *    domain root/docs at #1 automatically.
 * 4. Ordered Exact-Phrase & Adjacent Bigram Proximity Scoring.
 * 5. Live-Crawled Content Substance vs. Stub/Boilerplate Penalty: freshly crawled pages
 *    with rich extracted passages outrank un-crawled placeholder stubs.
 * 6. Bounded Domain Authority + Intent-Aligned Lens Boost + Freshness Decay +
 *    Multi-Engine Consensus + Calibrated 128-Dim Semantic Cosine + User Boost/Block
 *    + Canonical/Title Dedup + Domain Diversity.
 */
object PivaSearchRankerV6 {

    private val RANK_STOP_WORDS = setOf(
        "a", "an", "the", "is", "are", "was", "were", "be", "been", "being",
        "and", "or", "but", "nor", "vs", "versus",
        "in", "on", "at", "to", "for", "of", "with", "by", "about", "as",
        "into", "through", "after", "over", "between", "out", "against", "during",
        "without", "before", "under", "around", "among", "what", "when", "where",
        "which", "who", "why", "how", "does", "did", "can", "could", "should",
        "would", "will", "your", "their", "this", "that", "these", "those", "from"
    )

    private val HIGH_AUTHORITY_DOMAINS = setOf(
        "wikipedia.org", "en.wikipedia.org", "britannica.com",
        "arxiv.org", "nature.com", "science.org",
        "ncbi.nlm.nih.gov", "pmc.ncbi.nlm.nih.gov", "pubmed.ncbi.nlm.nih.gov",
        "medlineplus.gov", "mayoclinic.org", "clevelandclinic.org", "cdc.gov",
        "openalex.org", "doi.org", "investopedia.com", "sec.gov", "federalreserve.gov",
        "reuters.com", "apnews.com", "bbc.com", "bbc.co.uk", "npr.org", "arstechnica.com",
        "ietf.org", "w3.org", "nasa.gov", "nih.gov", "nist.gov", "who.int", "un.org"
    )

    private val CODING_HIGH_AUTHORITY_DOMAINS = setOf(
        "stackoverflow.com", "github.com", "developer.mozilla.org",
        "developer.android.com", "kotlinlang.org", "docs.python.org", "doc.rust-lang.org"
    )

    data class RankedSignalBreakdown(
        val bm25fScore: Double,
        val termCoverage: Double,
        val coordMultiplier: Double,
        val navigationalMultiplier: Double,
        val proximityMultiplier: Double,
        val substanceMultiplier: Double,
        val authorityMultiplier: Double,
        val freshnessMultiplier: Double,
        val consensusMultiplier: Double,
        val semanticBonus: Double,
        val finalScore: Double
    )

    /**
     * Ranks a pool of candidate search results using full corpus-calibrated BM25F + multi-signal fusion,
     * applying user domain preferences (BOOST/BLOCK), canonical URL & near-duplicate title collapse,
     * and smooth domain diversity.
     */
    fun rankCandidates(
        rawQuery: String,
        candidates: List<WebsiteSearchResult>,
        detectedLens: PivaFocusLens,
        domainPreferences: Map<String, DomainPreferenceEntity> = emptyMap(),
        affinityBoostProvider: (WebsiteSearchResult) -> Double = { 0.0 },
        hasExplicitSiteFilter: Boolean = false,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        aiPriorityUrlOrder: List<String> = emptyList(),
        entityPinnedUrls: Set<String> = emptySet()
    ): List<WebsiteSearchResult> {
        if (candidates.isEmpty()) return emptyList()
        val normalizedPinnedUrls = entityPinnedUrls.map {
            PivaLiveWebSearchCrawler.normalizeUrl(it).lowercase()
        }.toSet()

        val nlpAnalysis = PivaNlpIntentAndGeoEngine.analyzeQuery(rawQuery, regionFilter)
        val coreSubject = Bm25RankingEngine.extractCoreSubject(rawQuery).lowercase()
        val queryTokens = Bm25RankingEngine.tokenize(coreSubject, filterStopWords = true)
            .filter { it !in RANK_STOP_WORDS }
            .distinct()
            .ifEmpty { Bm25RankingEngine.tokenize(rawQuery, filterStopWords = false).distinct() }
        val queryStems = queryTokens.map { Bm25RankingEngine.stemWord(it) }
        val semanticSynonyms = Bm25RankingEngine.expandSemanticQueryTerms(coreSubject)
            .map { it.lowercase() }
            .filter { it !in queryTokens }
            .toSet()

        // 1. Pre-group multi-engine consensus by canonical URL & clean domain
        val engineSourcesByCanonicalUrl = mutableMapOf<String, MutableSet<String>>()
        val domainCounts = HashMap<String, Int>()
        for (c in candidates) {
            val urlKey = SearchRepository.canonicalizeUrlKey(c.url)
            engineSourcesByCanonicalUrl.getOrPut(urlKey) { mutableSetOf() }.add(c.sourceNode.lowercase())
            val dom = normalizeHost(c.domain)
            domainCounts[dom] = (domainCounts[dom] ?: 0) + 1
        }

        // 2. Compute per-field corpus statistics (avg field lengths + smoothed DF)
        val n = candidates.size.coerceAtLeast(1)
        val tokenizedDocs = candidates.map { site ->
            val titleToks = Bm25RankingEngine.tokenize(site.title, filterStopWords = false)
            val urlToks = Bm25RankingEngine.tokenize("${site.domain} ${site.url}", filterStopWords = false)
            val snippetToks = Bm25RankingEngine.tokenize(site.snippet, filterStopWords = false)
            val tagToks = Bm25RankingEngine.tokenize(site.tags.joinToString(" "), filterStopWords = false)
            DocFieldTokens(site, titleToks, urlToks, snippetToks, tagToks)
        }

        val avgTitleLen = tokenizedDocs.map { it.titleTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(4.0)
        val avgUrlLen = tokenizedDocs.map { it.urlTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(4.0)
        val avgSnippetLen = tokenizedDocs.map { it.snippetTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(16.0)
        val avgTagLen = tokenizedDocs.map { it.tagTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(2.0)

        val dfByStem = HashMap<String, Int>()
        for (doc in tokenizedDocs) {
            val allStems = (doc.titleTokens + doc.urlTokens + doc.snippetTokens + doc.tagTokens)
                .map { Bm25RankingEngine.stemWord(it) }
                .toSet()
            for (qStem in queryStems) {
                if (qStem in allStems) {
                    dfByStem[qStem] = (dfByStem[qStem] ?: 0) + 1
                }
            }
        }

        // 3. Semantic query embedding
        val queryVec = PivaHybridLinkRanker.embedText128(coreSubject.ifBlank { rawQuery })

        val compactCoreSubject = coreSubject.replace(Regex("[^a-z0-9]"), "")
        val hasOfficialBrandCandidate = queryTokens.size <= 2 && compactCoreSubject.length >= 3 && (
            PivaMasterDirectoryEngine.lookupOfficialBrand(coreSubject) != null ||
                tokenizedDocs.any { d ->
                    val h = normalizeHost(d.site.domain)
                    val labels = h.split(".").filter { it.isNotBlank() }
                    val regLabel = if (labels.size >= 2) labels[labels.size - 2] else labels.firstOrNull().orEmpty()
                    d.site.tags.any { it.equals("Official Website", true) } ||
                        regLabel == compactCoreSubject ||
                        labels.firstOrNull() == compactCoreSubject
                }
            )

        // 4. Score every candidate with Piva Ranker v6
        val scoredByCanonicalUrl = linkedMapOf<String, WebsiteSearchResult>()
        for (doc in tokenizedDocs) {
            val site = doc.site
            val host = normalizeHost(site.domain)
            val pref = domainPreferences[host]
            if (pref?.action == "BLOCK") continue

            val breakdown = scoreSingleCandidate(
                rawQuery = rawQuery,
                coreSubject = coreSubject,
                nlpAnalysis = nlpAnalysis,
                queryTokens = queryTokens,
                queryStems = queryStems,
                semanticSynonyms = semanticSynonyms,
                doc = doc,
                corpusSize = n,
                dfByStem = dfByStem,
                avgTitleLen = avgTitleLen,
                avgUrlLen = avgUrlLen,
                avgSnippetLen = avgSnippetLen,
                avgTagLen = avgTagLen,
                detectedLens = detectedLens,
                agreeingEngineCount = engineSourcesByCanonicalUrl[SearchRepository.canonicalizeUrlKey(site.url)]?.size ?: 1,
                queryVec = queryVec,
                userBoostDelta = if (pref?.action == "BOOST") pref.weightDelta.coerceIn(0.15, 0.85) else 0.0,
                clickAffinityBoost = affinityBoostProvider(site),
                hasOfficialBrandCandidate = hasOfficialBrandCandidate
            )

            val coveragePct = (breakdown.termCoverage * 100.0).toInt().coerceIn(0, 100)
            val roundedTotal = ((breakdown.finalScore * 100.0).toInt()) / 100.0
            val roundedBm25 = ((breakdown.bm25fScore * 100.0).toInt()) / 100.0
            val roundedProx = ((breakdown.proximityMultiplier * 10.0).toInt()) / 10.0
            val enginesCount = (engineSourcesByCanonicalUrl[SearchRepository.canonicalizeUrlKey(site.url)]?.size ?: 1).coerceIn(1, 8)
            val updatedTrust = (site.score.trustScorePercent + (enginesCount - 1) * 2).coerceIn(82, 99)
            val updatedAccuracy = (68 + (coveragePct * 0.28).toInt() + if (site.tags.any { it.equals("Live Crawled", true) }) 4 else 0).coerceIn(70, 99)

            val updatedSite = site.copy(
                score = site.score.copy(
                    bm25Score = roundedBm25,
                    phraseProximityScore = roundedProx,
                    queryCoveragePercent = coveragePct,
                    trustScorePercent = updatedTrust,
                    accuracyConfidencePercent = updatedAccuracy,
                    multiEngineConsensusCount = enginesCount,
                    searchIntent = "${nlpAnalysis.vertical.badgeLabel} • ${nlpAnalysis.effectiveRegion.label}",
                    totalScore = roundedTotal,
                    matchedEngines = listOf("BM25F-v6", nlpAnalysis.vertical.badgeLabel, nlpAnalysis.effectiveRegion.label)
                )
            )

            val urlKey = SearchRepository.canonicalizeUrlKey(site.url)
            val existing = scoredByCanonicalUrl[urlKey]
            if (existing == null || updatedSite.score.totalScore > existing.score.totalScore) {
                scoredByCanonicalUrl[urlKey] = updatedSite
            }
        }

        // 5. Collapse near-duplicate titles on the SAME domain (and verbatim syndicated wire reprints on non-primary domains),
        // while preserving distinct authoritative sources (Wikipedia, Britannica, Official Website, .gov/.edu) that share a topic title.
        val seenDomainTitleSignatures = HashSet<String>()
        val seenSyndicatedLongTitles = HashSet<String>()
        val deduped = scoredByCanonicalUrl.values
            .sortedWith(
                compareByDescending<WebsiteSearchResult> { it.score.totalScore }
                    .thenByDescending { it.score.queryCoveragePercent }
                    .thenByDescending { it.score.bm25Score }
            )
            .filter { site ->
                val sig = SearchRepository.normalizedTitleSignature(site.title)
                if (sig.length < 16) return@filter true
                val hostKey = normalizeHost(site.domain)
                if (!seenDomainTitleSignatures.add("$hostKey|$sig")) return@filter false
                val isPrimaryAuthority = hostKey.endsWith("wikipedia.org") ||
                    hostKey.endsWith("britannica.com") ||
                    hostKey.endsWith(".gov") ||
                    hostKey.endsWith(".edu") ||
                    HIGH_AUTHORITY_DOMAINS.any { hostKey == it || hostKey.endsWith(".$it") } ||
                    site.tags.any { it.equals("Official Website", true) }
                if (!isPrimaryAuthority && sig.length >= 42) {
                    seenSyndicatedLongTitles.add(sig)
                } else {
                    true
                }
            }

        if (deduped.size <= 1) {
            return deduped.mapIndexed { idx, site -> site.copy(score = site.score.copy(rankPosition = idx + 1)) }
        }

        // 6. Weighted Reciprocal Rank Fusion (RRF) across independent retrieval buckets (Spec Section 9)
        val rrfWeights = PivaRrfCrossEncoderMmrEngine.defaultRetrievalWeightsForVertical(nlpAnalysis.vertical)
        val verticalMultById = deduped.associate { site ->
            site.id to PivaNlpIntentAndGeoEngine.computeVerticalAuthorityMultiplier(
                analysis = nlpAnalysis,
                domain = site.domain,
                sourceNode = site.sourceNode,
                tags = site.tags
            )
        }
        val aiRankByCanonicalUrl = aiPriorityUrlOrder
            .map { SearchRepository.canonicalizeUrlKey(it) }
            .withIndex()
            .associate { (idx, key) -> key to idx }

        val rrfLists = buildList {
            add(PivaRrfCrossEncoderMmrEngine.RankedIdList("keyword", rrfWeights["keyword"] ?: 1.0, deduped.map { it.id }))
            val verticalAuthIds = deduped.filter {
                (verticalMultById[it.id] ?: 1.0) >= 1.28
            }.map { it.id }
            if (verticalAuthIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("vertical_authority", 1.38, verticalAuthIds))
            }
            val newsIds = deduped.filter {
                (verticalMultById[it.id] ?: 1.0) >= 0.5 &&
                    (it.sourceNode.contains("News", true) || it.tags.any { t -> t.equals("News", true) })
            }.map { it.id }
            if (newsIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("news", rrfWeights["news"] ?: 0.8, newsIds))
            }
            val socialIds = deduped.filter {
                (verticalMultById[it.id] ?: 1.0) >= 0.5 &&
                    (it.sourceNode.contains("Social", true) || it.tags.any { t -> t.equals("Social", true) })
            }.map { it.id }
            if (socialIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("social", rrfWeights["social"] ?: 0.7, socialIds))
            }
            val researchIds = deduped.filter {
                (verticalMultById[it.id] ?: 1.0) >= 0.5 &&
                    (it.tags.any { t -> t.equals("Academic", true) || t.equals("Medical", true) } ||
                        it.domain.endsWith(".edu") || it.domain.contains("arxiv") ||
                        it.domain.contains("pubmed") || it.domain.contains("medlineplus"))
            }.map { it.id }
            if (researchIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("research", rrfWeights["research"] ?: 1.0, researchIds))
            }
            val crawled24x7Ids = deduped.filter {
                (verticalMultById[it.id] ?: 1.0) >= 0.5 &&
                    (it.tags.any { t -> t.equals("24/7 Live Crawled", true) || t.equals("Live Crawled", true) } ||
                        it.sourceNode.contains("24/7", true))
            }.map { it.id }
            if (crawled24x7Ids.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("crawled_24x7", 0.92, crawled24x7Ids))
            }
            val curatedDirIds = deduped.filter {
                (verticalMultById[it.id] ?: 1.0) >= 0.5 &&
                    (it.tags.any { t -> t.equals("Master Directory", true) } ||
                        PivaMasterDirectoryEngine.lookupByDomain(it.domain) != null)
            }.map { it.id }
            if (curatedDirIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("master_directory", 0.85, curatedDirIds))
            }
        }
        val rrfScoreMap = PivaRrfCrossEncoderMmrEngine.reciprocalRankFusion(rrfLists, k = 60.0)
        val maxRrf = rrfScoreMap.values.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0

        // 7. Pairwise Cross-Encoder Reranking on Top 120 Candidates (High Search Capacity) + Optional Gemini AI Semantic Rerank
        val topPool = deduped.take(120)
        val tailPool = deduped.drop(120)
        val crossScores = PivaRrfCrossEncoderMmrEngine.PivaCrossEncoderReranker.scorePairs(
            topPool.map { site ->
                PivaRrfCrossEncoderMmrEngine.CrossEncoderPair(
                    id = site.id,
                    query = rawQuery,
                    title = site.title,
                    body = site.snippet,
                    domain = site.domain
                )
            }
        )

        // 7B. Core PivaRanker Verification Gate, Trust-Biased PageRank, Modality & Intent Explainability
        val (pivaIntent, pivaEvalById) = PivaRanker.evaluateWebsitePoolWithPivaRanker(
            rawQuery = rawQuery,
            websites = topPool,
            strictVerification = !hasExplicitSiteFilter
        )

        val rerankedTop = topPool.mapIndexedNotNull { idx, site ->
            val pivaRes = pivaEvalById[site.id]
            // High-Verification Gate: drop candidates strictly blocked by PivaRanker (spam >= 0.75 or unverified social on high-stakes intents)
            if (pivaRes == null && !hasExplicitSiteFilter) {
                return@mapIndexedNotNull null
            }

            val rrfNorm = ((rrfScoreMap[site.id] ?: 0.0) / maxRrf).coerceIn(0.0, 1.0)
            val crossNorm = crossScores[idx].coerceIn(0.0, 1.0)
            val vMult = verticalMultById[site.id] ?: 1.0
            val aiIdx = aiRankByCanonicalUrl[SearchRepository.canonicalizeUrlKey(site.url)]
            val aiSemanticMult = if (aiIdx != null && vMult >= 0.5) {
                (1.28 - (aiIdx * 0.025)).coerceIn(1.04, 1.28)
            } else {
                1.0
            }

            // Blend PivaRanker's trust/PageRank/modality/intent/penalty calibration while keeping official & topical dominance
            val isOfficialSocialProfile = site.tags.any { it.equals("Official Social", true) }
            val pivaCalibration = if (pivaRes != null) {
                val penaltyFactor = (1.0 - (pivaRes.breakdown.penalty * 0.45)).coerceIn(0.25, 1.0)
                val qualityFactor = (0.82 + 0.14 * pivaRes.breakdown.trust + 0.10 * pivaRes.breakdown.modality + 0.06 * pivaRes.breakdown.pageRank)
                val effectiveIntentBoost = if (isOfficialSocialProfile) {
                    maxOf(pivaRes.breakdown.intentBoost, 1.25)
                } else {
                    pivaRes.breakdown.intentBoost
                }
                val intentFactor = (0.85 + 0.15 * effectiveIntentBoost).coerceIn(0.88, 1.15)
                (qualityFactor * intentFactor * penaltyFactor).coerceIn(0.30, 1.32)
            } else {
                1.0
            }

            // Multiplicative calibration preserves vertical authority & strict geo penalties while boosting deep Q&A matches
            val fusionMultiplier = (0.86 + 0.14 * rrfNorm + 0.18 * crossNorm) * aiSemanticMult * pivaCalibration
            val fusedTotal = ((site.score.totalScore * fusionMultiplier) * 100.0).toInt() / 100.0
            val extraEngines = buildList {
                add("RRF")
                add("CrossEncoder")
                add("MMR")
                add("PivaRanker")
                if (aiIdx != null && vMult >= 0.5) add("GeminiAI-Rerank")
            }
            val verificationStatus = pivaRes?.verificationStatus ?: VerificationStatus.UNVERIFIED
            val updatedBadge = when (verificationStatus) {
                VerificationStatus.VERIFIED -> "Verified Official / Primary Authority"
                VerificationStatus.CORROBORATED -> "Corroborated Multi-Source Authority"
                VerificationStatus.UNVERIFIED -> "Unverified Web Result"
                VerificationStatus.BLOCKED -> "Blocked"
            }
            val bd = pivaRes?.breakdown
            site.copy(
                score = site.score.copy(
                    totalScore = fusedTotal,
                    pageRankScore = if (bd != null) ((bd.pageRank * 10.0 * 100.0).toInt() / 100.0) else site.score.pageRankScore,
                    factCheckBadge = updatedBadge,
                    verificationStatus = verificationStatus.wireName,
                    queryIntentTag = pivaIntent.wireName,
                    contentTypeTag = pivaRes?.doc?.contentType?.wireName ?: ContentType.WEB.wireName,
                    rrfScore = bd?.rrf ?: 0.0,
                    freshnessScore = bd?.freshness ?: 0.0,
                    trustCompositeScore = bd?.trust ?: 0.0,
                    modalityScore = bd?.modality ?: 0.0,
                    intentBoostMultiplier = bd?.intentBoost ?: 1.0,
                    penaltyScore = bd?.penalty ?: 0.0,
                    matchedEngines = (site.score.matchedEngines + extraEngines).distinct()
                )
            )
        }.sortedByDescending { it.score.totalScore }

        // 8. Fast Precomputed O(N^2) Maximal Marginal Relevance (MMR) Diversity + Top-10 Strict Per-Domain Cap (max 2) & SimHash64/Jaccard (>0.78) Anti-Syndication
        val mmrTop = PivaRrfCrossEncoderMmrEngine.selectDiverseWebsitesMmr(
            candidates = rerankedTop,
            limit = rerankedTop.size,
            lambda = if (hasExplicitSiteFilter) 0.94 else 0.78,
            maxPerDomain = if (hasExplicitSiteFilter) 10 else 2,
            enforceDomainCap = !hasExplicitSiteFilter
        )

        val diverseTop = if (hasExplicitSiteFilter) {
            mmrTop
        } else {
            val top10Selected = ArrayList<WebsiteSearchResult>(10)
            val deferredSpillover = ArrayList<WebsiteSearchResult>(mmrTop.size)
            val top10DomainCounts = HashMap<String, Int>()
            val top10SimHashes = ArrayList<String>(10)

            for (item in mmrTop) {
                if (top10Selected.size < 10) {
                    val dom = normalizeHost(item.domain)
                    val exceedsDomainCap = (top10DomainCounts[dom] ?: 0) >= 2
                    val itemHash = PivaLiveWebSearchCrawler.computeSimHash64("${item.title} ${item.snippet}")
                    val isNearDup = top10Selected.indices.any { prevIdx ->
                        val prev = top10Selected[prevIdx]
                        (prev.score.contentTypeTag == item.score.contentTypeTag &&
                            PivaRanker.jaccardSimilarity(prev.title, item.title) > 0.78) ||
                            PivaRanker.hammingDistanceHex(top10SimHashes[prevIdx], itemHash) <= 3
                    }
                    if (!exceedsDomainCap && !isNearDup) {
                        top10Selected.add(item)
                        top10SimHashes.add(itemHash)
                        top10DomainCounts[dom] = (top10DomainCounts[dom] ?: 0) + 1
                    } else {
                        deferredSpillover.add(item)
                    }
                } else {
                    deferredSpillover.add(item)
                }
            }
            (top10Selected + deferredSpillover).ifEmpty { mmrTop }
        }

        val filteredOrganic = if (normalizedPinnedUrls.isNotEmpty() && !hasExplicitSiteFilter) {
            (diverseTop + tailPool).filterNot { site ->
                PivaLiveWebSearchCrawler.normalizeUrl(site.url).lowercase() in normalizedPinnedUrls
            }.ifEmpty { diverseTop + tailPool }
        } else {
            diverseTop + tailPool
        }

        return filteredOrganic.mapIndexed { idx, site ->
            site.copy(score = site.score.copy(rankPosition = idx + 1))
        }
    }

    private data class DocFieldTokens(
        val site: WebsiteSearchResult,
        val titleTokens: List<String>,
        val urlTokens: List<String>,
        val snippetTokens: List<String>,
        val tagTokens: List<String>
    )

    private fun scoreSingleCandidate(
        rawQuery: String,
        coreSubject: String,
        nlpAnalysis: PivaNlpQueryAnalysis,
        queryTokens: List<String>,
        queryStems: List<String>,
        semanticSynonyms: Set<String>,
        doc: DocFieldTokens,
        corpusSize: Int,
        dfByStem: Map<String, Int>,
        avgTitleLen: Double,
        avgUrlLen: Double,
        avgSnippetLen: Double,
        avgTagLen: Double,
        detectedLens: PivaFocusLens,
        agreeingEngineCount: Int,
        queryVec: FloatArray,
        userBoostDelta: Double,
        clickAffinityBoost: Double,
        hasOfficialBrandCandidate: Boolean = false
    ): RankedSignalBreakdown {
        val site = doc.site
        val k1 = 1.4

        val titleLenNorm = 1.0 - 0.70 + 0.70 * (doc.titleTokens.size.coerceAtLeast(1) / avgTitleLen)
        val urlLenNorm = 1.0 - 0.50 + 0.50 * (doc.urlTokens.size.coerceAtLeast(1) / avgUrlLen)
        val snippetLenNorm = 1.0 - 0.75 + 0.75 * (doc.snippetTokens.size.coerceAtLeast(1) / avgSnippetLen)
        val tagLenNorm = 1.0 - 0.50 + 0.50 * (doc.tagTokens.size.coerceAtLeast(1) / avgTagLen)

        var bm25fSum = 0.0
        var matchedQueryTerms = 0
        var titleMatchedTerms = 0
        var metaDescMatchedTerms = 0

        for (i in queryTokens.indices) {
            val term = queryTokens[i]
            val stem = queryStems[i]

            val tfTitle = countTermMatches(doc.titleTokens, term, stem)
            val tfUrl = countTermMatches(doc.urlTokens, term, stem)
            val tfSnippet = countTermMatches(doc.snippetTokens, term, stem)
            val tfTag = countTermMatches(doc.tagTokens, term, stem)

            if (tfTitle > 0) titleMatchedTerms++
            if (tfSnippet > 0) metaDescMatchedTerms++
            if (tfTitle > 0 || tfUrl > 0 || tfSnippet > 0 || tfTag > 0) {
                matchedQueryTerms++

                // True BM25F: prioritize authentic HTML <title> (4.6x) & <meta name="description"> (2.3x)
                val pseudoTf =
                    (4.6 * tfTitle / titleLenNorm) +
                    (2.4 * tfUrl / urlLenNorm) +
                    (2.3 * tfSnippet / snippetLenNorm) +
                    (1.6 * tfTag / tagLenNorm)

                // Smoothed strictly-positive IDF: rare terms score higher, common query terms never hit 0
                val df = dfByStem[stem] ?: 1
                val smoothIdf = ln(1.0 + (corpusSize + 1.0) / (df + 1.0)) + 0.35
                val saturatedTf = (pseudoTf * (k1 + 1.0)) / (pseudoTf + k1)
                bm25fSum += smoothIdf * saturatedTf
            }
        }

        // Semantic synonym lift (bounded so lexical exactness stays dominant)
        if (semanticSynonyms.isNotEmpty()) {
            val allDocSet = (doc.titleTokens + doc.snippetTokens).toSet()
            val synMatches = semanticSynonyms.count { it in allDocSet }
            bm25fSum += (synMatches * 0.65).coerceAtMost(2.2)
        }

        // 2. Query-Term Coverage Coordination (steep penalty for partial matches!)
        val coverage = if (queryTokens.isNotEmpty()) {
            matchedQueryTerms.toDouble() / queryTokens.size.toDouble()
        } else 1.0
        val titleCoverageBonus = if (queryTokens.isNotEmpty() && titleMatchedTerms == queryTokens.size) 1.15 else 1.0
        val coordMult = (0.18 + 0.82 * coverage.pow(1.75)) * titleCoverageBonus

        // 3. Navigational Official-Site, High-Authority Encyclopedia (Wikipedia/Britannica), & Official Social Recognition
        var navMult = computeNavigationalMultiplier(coreSubject, queryTokens, site.domain, site.url, site.tags)
        val host = normalizeHost(site.domain)
        val cleanTitleLead = site.title.lowercase()
            .substringBefore(" — ")
            .substringBefore(" - ")
            .substringBefore(" | ")
            .trim()
        val isExactWikiArticle = host.endsWith("wikipedia.org") &&
            (cleanTitleLead == coreSubject || (coreSubject.length >= 3 && cleanTitleLead.startsWith("$coreSubject (")))
        val isExactBritannicaArticle = host.endsWith("britannica.com") &&
            (cleanTitleLead == coreSubject || (coreSubject.length >= 3 && cleanTitleLead.contains(coreSubject)))
        if (hasOfficialBrandCandidate && (host.endsWith("wikipedia.org") || host.endsWith("wikimedia.org"))) {
            // Keep main Wikipedia article prominent right behind official brand site, while tempering derivative sub-articles (e.g. Microsoft Windows / Access)
            navMult *= if (isExactWikiArticle) 1.04 else 0.58
        } else if (isExactWikiArticle) {
            navMult *= 1.38
        } else if (isExactBritannicaArticle) {
            navMult *= if (hasOfficialBrandCandidate) 1.16 else 1.32
        }

        // 4. Exact Phrase & Ordered Bigram Proximity
        val proxMult = computeProximityMultiplier(coreSubject, queryTokens, site.title, site.snippet)

        // 5. Real Crawled Content Substance + Gathered <title> & <meta name="description"> Quality Alignment
        val substanceMult = computeContentSubstanceMultiplier(site, isNavigationalMatch = navMult > 1.05) *
            computeTitleMetaQualityMultiplier(
                site = site,
                queryTokenCount = queryTokens.size,
                titleMatchedTerms = titleMatchedTerms,
                metaDescMatchedTerms = metaDescMatchedTerms
            )

        // 6. Bounded Authority + NLP Vertical Authority + Strict Geo/Market Disambiguation
        val allowCodingAuthority = PivaNlpIntentAndGeoEngine.shouldQueryCodingDeveloperNodes(nlpAnalysis)
        val verticalMult = PivaNlpIntentAndGeoEngine.computeVerticalAuthorityMultiplier(
            analysis = nlpAnalysis,
            domain = site.domain,
            sourceNode = site.sourceNode,
            tags = site.tags
        )
        val isOffVerticalDemoted = verticalMult < 0.50
        val isOfficialWebsiteTag = site.tags.any { it.equals("Official Website", true) }
        val isLiveSitemapOrRssPost = site.sourceNode.contains("Live Sitemap Post", true) ||
            site.sourceNode.contains("Live RSS Post", true) ||
            site.tags.any { it.equals("Live Post", true) || it.equals("Sitemap Post", true) }
        val baseTrustMult = when {
            isOffVerticalDemoted -> 0.62
            isOfficialWebsiteTag -> 1.32
            host.endsWith("wikipedia.org") || host.endsWith("britannica.com") -> 1.30
            host in HIGH_AUTHORITY_DOMAINS || host.endsWith(".gov") || host.endsWith(".edu") || host.contains(".gov.") -> 1.22
            allowCodingAuthority && host in CODING_HIGH_AUTHORITY_DOMAINS -> 1.20
            site.url.startsWith("https://", ignoreCase = true) -> 1.03
            else -> 0.94
        }
        val lensMult = SearchRepository.computeLensAuthorityMultiplier(detectedLens, site.domain, site.sourceNode, site.tags)
        val geoMarketMult = PivaNlpIntentAndGeoEngine.computeGeoAndMarketMultiplier(
            analysis = nlpAnalysis,
            domain = site.domain,
            title = site.title,
            snippet = site.snippet
        )
        val globalTrafficBoost = if (isOffVerticalDemoted) 0.0 else PivaGlobalTopSitesRegistry.computeGlobalTrafficAuthorityBoost(host)
        val curatedDirectoryBoost = if (isOffVerticalDemoted) 0.0 else PivaMasterDirectoryEngine.computeCuratedAuthorityAndTopicBoost(host, queryTokens)
        val crawled24x7Lift = when {
            isOffVerticalDemoted -> 1.0
            site.tags.any { it.equals("24/7 Live Crawled", true) } -> 1.12
            isLiveSitemapOrRssPost -> 1.10
            else -> 1.0
        }
        val authorityMult = if (isOffVerticalDemoted) {
            0.55
        } else {
            ((baseTrustMult + globalTrafficBoost * 0.68 + curatedDirectoryBoost * 0.85) * (0.72 + 0.28 * lensMult) * crawled24x7Lift).coerceIn(0.88, 1.82)
        }

        // 7. Freshness Multiplier (important for news/current-year queries)
        val freshnessMult = computeFreshnessMultiplier(rawQuery, detectedLens, site.publishedHint, site.title, site.snippet)

        // 8. Multi-Engine Consensus (independent confirmation across live sources)
        val consensusMult = (1.0 + ((agreeingEngineCount - 1).coerceAtLeast(0) * 0.09)).coerceAtMost(1.28)

        // 9. Calibrated Semantic Cosine Similarity + User Boost + Click Affinity
        val docVec = PivaHybridLinkRanker.embedText128("${site.title} ${site.title} ${site.snippet}")
        val cosine = PivaHybridLinkRanker.cosineSimilarity(queryVec, docVec).coerceIn(0.0, 1.0)
        val semanticBonus = cosine * 3.8
        val userBoostMult = 1.0 + userBoostDelta

        val baseRelevance = (bm25fSum * 3.2) + semanticBonus + clickAffinityBoost.coerceAtMost(2.5)
        val finalScore = baseRelevance *
            coordMult *
            navMult *
            proxMult *
            substanceMult *
            authorityMult *
            verticalMult *
            geoMarketMult *
            freshnessMult *
            consensusMult *
            userBoostMult

        return RankedSignalBreakdown(
            bm25fScore = bm25fSum,
            termCoverage = coverage,
            coordMultiplier = coordMult,
            navigationalMultiplier = navMult,
            proximityMultiplier = proxMult,
            substanceMultiplier = substanceMult,
            authorityMultiplier = authorityMult,
            freshnessMultiplier = freshnessMult,
            consensusMultiplier = consensusMult,
            semanticBonus = semanticBonus,
            finalScore = finalScore
        )
    }

    private fun countTermMatches(tokens: List<String>, term: String, stem: String): Int {
        var count = 0
        for (tok in tokens) {
            if (tok == term ||
                Bm25RankingEngine.stemWord(tok) == stem ||
                (term.length >= 4 && tok.startsWith(term)) ||
                (term.length >= 5 && tok.length >= 5 && Bm25RankingEngine.computeBigramSimilarity(tok, term) >= 0.80)
            ) {
                count++
            }
        }
        return count
    }

    fun computeNavigationalMultiplier(
        coreSubject: String,
        queryTokens: List<String>,
        domain: String,
        url: String,
        tags: List<String> = emptyList()
    ): Double {
        if (coreSubject.isBlank()) return 1.0
        val host = normalizeHost(domain)
        val labels = host.split(".").filter { it.isNotBlank() }
        val hostRoot = labels.firstOrNull().orEmpty()
        val registrableLabel = if (labels.size >= 2) labels[labels.size - 2] else hostRoot
        val compactQuery = coreSubject.replace(Regex("[^a-z0-9]"), "")
        val path = url.substringAfter("://").substringAfter("/", "").trim('/')
        val lowerPath = path.lowercase()
        val isRootOrDocs = path.isEmpty() || path.startsWith("docs") || path.startsWith("home") || path.startsWith("en-us") || path.startsWith("en/")

        val isTaggedOfficialWebsite = tags.any { it.equals("Official Website", ignoreCase = true) }
        val isTaggedOfficialSocial = tags.any { it.equals("Official Social", ignoreCase = true) }

        val isExactBrandHost = compactQuery.length >= 3 &&
            (host == compactQuery || hostRoot == compactQuery || registrableLabel == compactQuery)
        val isBrandSuffixedHost = compactQuery.length >= 4 &&
            registrableLabel.startsWith(compactQuery) &&
            registrableLabel.length <= compactQuery.length + 5 &&
            (registrableLabel.endsWith("lang") || registrableLabel.endsWith("js") ||
                registrableLabel.endsWith("db") || registrableLabel.endsWith("dev") ||
                registrableLabel.endsWith("docs") || registrableLabel.endsWith("hq"))
        val matchesSingleOrDualToken = queryTokens.size <= 2 &&
            queryTokens.any { tok ->
                tok.length >= 4 && (hostRoot == tok || registrableLabel == tok ||
                    (registrableLabel.startsWith(tok) && registrableLabel.length <= tok.length + 5))
            }

        val officialBrandSite = PivaMasterDirectoryEngine.lookupOfficialBrand(coreSubject)
        val isCuratedOfficialBrandHost = officialBrandSite != null &&
            (host == officialBrandSite.domain || host.endsWith(".${officialBrandSite.domain}"))

        val socialHosts = setOf(
            "linkedin.com", "x.com", "twitter.com", "youtube.com",
            "github.com", "facebook.com", "instagram.com", "tiktok.com"
        )
        val isBrandOfficialSocialUrl = isTaggedOfficialSocial || (
            compactQuery.length >= 3 &&
                queryTokens.size <= 3 &&
                socialHosts.any { host == it || host.endsWith(".$it") } &&
                lowerPath.replace(Regex("[^a-z0-9]"), "").contains(compactQuery)
            )

        return when {
            isTaggedOfficialWebsite -> if (isRootOrDocs) 2.85 else 2.25
            isCuratedOfficialBrandHost -> if (isRootOrDocs) 2.65 else 1.55
            isExactBrandHost -> if (isRootOrDocs) 2.60 else 1.48
            isBrandOfficialSocialUrl -> 1.72
            isBrandSuffixedHost -> if (isRootOrDocs) 1.56 else 1.24
            matchesSingleOrDualToken -> if (isRootOrDocs) 1.44 else 1.18
            else -> 1.0
        }
    }

    fun computeProximityMultiplier(
        coreSubject: String,
        queryTokens: List<String>,
        title: String,
        snippet: String
    ): Double {
        val lowerTitle = title.lowercase()
        val lowerSnippet = snippet.lowercase()
        var mult = 1.0

        if (coreSubject.length >= 3) {
            val cleanTitle = lowerTitle.substringBefore(" — ").substringBefore(" - ").substringBefore(" | ").trim()
            if (cleanTitle == coreSubject) {
                mult *= 1.42
            } else if (lowerTitle.contains(coreSubject)) {
                mult *= 1.28
            }
            if (lowerSnippet.contains(coreSubject)) {
                mult *= 1.16
            }
        }

        if (queryTokens.size >= 2) {
            var adjacentTitle = 0
            var adjacentBody = 0
            for (i in 0 until queryTokens.lastIndex) {
                val bigram = "${queryTokens[i]} ${queryTokens[i + 1]}"
                if (lowerTitle.contains(bigram)) adjacentTitle++
                else if (lowerSnippet.contains(bigram)) adjacentBody++
            }
            mult *= (1.0 + adjacentTitle * 0.12 + adjacentBody * 0.06).coerceAtMost(1.30)
        }
        return mult
    }

    fun computeContentSubstanceMultiplier(
        site: WebsiteSearchResult,
        isNavigationalMatch: Boolean = false
    ): Double {
        var mult = SearchRepository.computeAntiSpamMultiplier(site.title, site.snippet, site.url)
        if (site.tags.any { it.equals("Official Website", ignoreCase = true) || it.equals("Official Social", ignoreCase = true) }) {
            return (mult * 1.18).coerceAtLeast(1.12)
        }
        val isStub = PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(site.snippet)
        val isLiveCrawled = site.tags.any {
            it.equals("Live Crawled", ignoreCase = true) || it.equals("Meta Verified", ignoreCase = true)
        }
        val isDirectoryStub = site.id.startsWith("master_dir_") ||
            site.id.startsWith("cat_auth_") ||
            site.sourceNode.contains("Master Directory", ignoreCase = true) ||
            site.sourceNode.contains("Category Authority", ignoreCase = true)
        val path = site.url.substringAfter("://").substringAfter("/", "").substringBefore("?").trim('/')

        if (isStub || (isDirectoryStub && !isNavigationalMatch)) {
            mult *= if (isDirectoryStub && !isNavigationalMatch) 0.34 else 0.52
        } else {
            if (site.snippet.length >= 120) mult *= 1.10
            if (isLiveCrawled) mult *= 1.16
        }

        // For informational topic queries (e.g. "debt", "mortgage", "pneumonia"), strongly prefer real
        // deep articles/posts over bare root domain homepages.
        if (!isNavigationalMatch) {
            if (path.isNotEmpty() && path.length >= 4 && !isDirectoryStub) {
                mult *= 1.18
            } else if (path.isEmpty()) {
                mult *= 0.62
            }
        }
        return mult
    }

    /**
     * Evaluates authentic `<title>` + `<meta name="description">` quality and dual-field query alignment.
     * Pages that carry a clean, non-truncated title AND an informative meta description that both cover
     * the user's query terms rank decisively ahead of thin, unverified, or mismatched snippets.
     */
    fun computeTitleMetaQualityMultiplier(
        site: WebsiteSearchResult,
        queryTokenCount: Int,
        titleMatchedTerms: Int,
        metaDescMatchedTerms: Int
    ): Double {
        var mult = 1.0
        val cleanTitle = site.title.trim()
        val cleanDesc = site.snippet.trim()
        val hasCleanTitle = cleanTitle.length in 10..145 &&
            !cleanTitle.startsWith("http", ignoreCase = true) &&
            !PivaLiveWebSearchCrawler.isBotWallOrGenericTitle(cleanTitle)
        val hasCleanMetaDesc = cleanDesc.length in 55..360 &&
            !PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(cleanDesc)

        // Dual-field coherence: both <title> AND <meta name="description"> directly confirm the query
        if (queryTokenCount > 0 && titleMatchedTerms > 0 && metaDescMatchedTerms > 0) {
            val titleRatio = (titleMatchedTerms.toDouble() / queryTokenCount.toDouble()).coerceIn(0.0, 1.0)
            val descRatio = (metaDescMatchedTerms.toDouble() / queryTokenCount.toDouble()).coerceIn(0.0, 1.0)
            mult *= (1.06 + (titleRatio * 0.08) + (descRatio * 0.08)).coerceAtMost(1.22)
        }

        if (hasCleanTitle && hasCleanMetaDesc) {
            mult *= 1.06
            if (site.tags.any { it.equals("Meta Verified", ignoreCase = true) } &&
                (titleMatchedTerms > 0 || metaDescMatchedTerms > 0)
            ) {
                mult *= 1.08
            }
        } else if (!hasCleanTitle || cleanDesc.length < 36) {
            mult *= 0.86
        }

        return mult.coerceIn(0.80, 1.36)
    }

    /**
     * Exponential time-decay freshness boost (half-life = 24h for fresh/news/earnings/releases
     * queries with max +0.60 boost; half-life = 168h otherwise with max +0.20 boost).
     */
    fun computeExponentialFreshnessBoost(
        publishedAt: String?,
        isFreshQuery: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Double {
        val raw = publishedAt?.trim().orEmpty()
        if (raw.isBlank()) return 0.0
        val lower = raw.lowercase()
        val ageHours: Double = when {
            lower.contains("just now") || lower.contains("live") -> 0.5
            lower.contains("min") -> {
                val mins = Regex("""(\d+)""").find(lower)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 30.0
                mins / 60.0
            }
            lower.contains("hour") -> {
                Regex("""(\d+)""").find(lower)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 3.0
            }
            lower.contains("today") -> 4.0
            lower.contains("yesterday") -> 24.0
            lower.contains("day") -> {
                (Regex("""(\d+)""").find(lower)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 2.0) * 24.0
            }
            else -> {
                val parsedMs = parseIsoOrSimpleDateMs(raw) ?: return 0.0
                ((nowMs - parsedMs).toDouble() / 3_600_000.0).takeIf { it >= 0.0 } ?: return 0.0
            }
        }
        val halfLife = if (isFreshQuery) 24.0 else 168.0
        val weight = if (isFreshQuery) 0.60 else 0.20
        return kotlin.math.exp((-kotlin.math.ln(2.0) * ageHours) / halfLife) * weight
    }

    private fun parseIsoOrSimpleDateMs(raw: String): Long? {
        val datePrefix = Regex("""(\d{4}-\d{2}-\d{2}(?:T\d{2}:\d{2}:\d{2})?)""").find(raw)?.groupValues?.getOrNull(1)
            ?: return null
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd")
        for (p in patterns) {
            val parsed = runCatching {
                val fmt = java.text.SimpleDateFormat(p, java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                fmt.parse(datePrefix)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun computeFreshnessMultiplier(
        rawQuery: String,
        detectedLens: PivaFocusLens,
        publishedHint: String?,
        title: String,
        snippet: String
    ): Double {
        val lowerQ = rawQuery.lowercase()
        val isFreshQuery = detectedLens == PivaFocusLens.NEWS ||
            lowerQ.contains("latest") ||
            lowerQ.contains("news") ||
            lowerQ.contains("earnings") ||
            lowerQ.contains("release") ||
            lowerQ.contains("2026") ||
            lowerQ.contains("2025") ||
            lowerQ.contains("today") ||
            lowerQ.contains("update")

        val decayBoost = computeExponentialFreshnessBoost(publishedHint, isFreshQuery)
        if (decayBoost > 0.0) {
            return (1.0 + decayBoost * 0.55).coerceIn(1.0, 1.35)
        }

        val combined = "${publishedHint.orEmpty()} $title $snippet".lowercase()
        val isRecent = combined.contains("2026") ||
            combined.contains("2025") ||
            combined.contains("hours ago") ||
            combined.contains("mins ago") ||
            combined.contains("today")
        if (!isRecent) return 1.0
        return if (isFreshQuery) 1.22 else 1.06
    }

    private fun normalizeHost(domain: String): String =
        domain.trim().lowercase().removePrefix("www.").removePrefix("m.")

    private val SOCIAL_PROFILE_HOSTS = setOf(
        "x.com", "twitter.com", "facebook.com", "instagram.com",
        "youtube.com", "linkedin.com", "reddit.com", "tiktok.com", "threads.net"
    )

    private fun isSocialSite(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        return SOCIAL_PROFILE_HOSTS.any { h == it || h.endsWith(".$it") } ||
            site.tags.any { it.equals("Social Page", true) || it.equals("Official Social", true) } ||
            site.sourceNode.contains("Official Social", ignoreCase = true)
    }

    private fun isGovPortalSite(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        return h.endsWith(".gov") ||
            h.contains(".gov.") ||
            h.endsWith(".mil") ||
            h.endsWith(".europa.eu") ||
            h.endsWith(".go.jp") ||
            h == "canada.ca" ||
            h == "ontario.ca" ||
            h == "service-public.fr" ||
            h == "bundesregierung.de" ||
            h == "u.ae" ||
            site.tags.any { it.equals("Official Gov", true) || it.equals("Government", true) } ||
            site.sourceNode.contains("Official Government", ignoreCase = true)
    }

    private fun isLatestNewsSite(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        val catId = PivaMasterDirectoryEngine.lookupByDomain(h)?.categoryId ?: 0
        return site.sourceNode.contains("Newsroom", ignoreCase = true) ||
            site.sourceNode.contains("Live News", ignoreCase = true) ||
            site.tags.any { it.contains("News", ignoreCase = true) } ||
            catId in 421..490
    }

    private fun isLatestPostSite(site: WebsiteSearchResult): Boolean {
        val hint = site.publishedHint.orEmpty().lowercase()
        val src = site.sourceNode.lowercase()
        val hasDeepArticlePath = site.url.substringAfter("://").substringAfter("/", "").length >= 12
        return hint.contains("today") ||
            hint.contains("hour") ||
            hint.contains("min") ||
            hint.contains("2026") ||
            src.contains("live post") ||
            src.contains("rss post") ||
            src.contains("sitemap post") ||
            src.contains("24/7") ||
            site.tags.any { it.equals("Live Post", true) || it.equals("Today's Post", true) } ||
            (hasDeepArticlePath && !isSocialSite(site) && !isGovPortalSite(site))
    }

    /**
     * Enforces the structured search result ordering requested by the user:
     *  - Positions 1, 2, 3: Top High-Domain-Authority websites (Official Website / Encyclopedia / Top Authority)
     *  - Position 4 (if query matches a country, province, state, or gov topic): 1 verified Official .gov website
     *  - Next Positions (up to 4): Latest Posts & Today's Posts (deep articles, RSS & sitemap posts)
     *  - Next Positions (up to 3): Latest News articles related to the topic
     *  - Next Positions (up to 3): Official Social Media pages/posts for searched companies, brands, or people
     *  - Remainder: All remaining ranked web results in score order.
     */
    fun applyStructuredTierOrdering(
        rawQuery: String,
        rankedWebsites: List<WebsiteSearchResult>
    ): List<WebsiteSearchResult> {
        if (rankedWebsites.size <= 3) {
            return rankedWebsites.mapIndexed { idx, s -> s.copy(score = s.score.copy(rankPosition = idx + 1)) }
        }
        val ordered = ArrayList<WebsiteSearchResult>(rankedWebsites.size)
        val usedUrls = HashSet<String>(rankedWebsites.size * 2)

        fun tryAdd(site: WebsiteSearchResult): Boolean {
            val key = SearchRepository.canonicalizeUrlKey(site.url)
            if (!usedUrls.add(key)) return false
            ordered.add(site)
            return true
        }

        // 1. Positions 1, 2, 3: Top High-Domain-Authority primary websites (Wikipedia, Official Sites, High-DA Hubs)
        val primaryHighDaCandidates = rankedWebsites.filter { site ->
            !isSocialSite(site) &&
                !isGovPortalSite(site) &&
                !isLatestNewsSite(site) &&
                !(site.publishedHint.orEmpty().contains("today", ignoreCase = true) ||
                    site.sourceNode.contains("Today's Post", ignoreCase = true) ||
                    site.tags.any { it.equals("Today's Post", true) })
        }
        for (site in primaryHighDaCandidates) {
            if (ordered.size >= 3) break
            tryAdd(site)
        }
        if (ordered.size < 3) {
            for (site in rankedWebsites.filterNot { isSocialSite(it) || isGovPortalSite(it) }) {
                if (ordered.size >= 3) break
                tryAdd(site)
            }
        }

        // 2. Position 4: Official Government portal if a verified gov site is in the candidate pool and not already in top 3
        val alreadyHasGovInTop3 = ordered.any { isGovPortalSite(it) }
        if (!alreadyHasGovInTop3) {
            rankedWebsites.firstOrNull { isGovPortalSite(it) }?.let { tryAdd(it) }
        }

        // 3. Next Tier: Latest Posts & Today's Posts (freshly crawled pages, RSS & Sitemap posts)
        var latestPostsAdded = 0
        for (site in rankedWebsites) {
            if (latestPostsAdded >= 4) break
            if (!isSocialSite(site) && !isGovPortalSite(site) && !isLatestNewsSite(site) && isLatestPostSite(site)) {
                if (tryAdd(site)) latestPostsAdded++
            }
        }

        // 4. Next Tier: Latest News articles
        var latestNewsAdded = 0
        for (site in rankedWebsites) {
            if (latestNewsAdded >= 3) break
            if (!isSocialSite(site) && !isGovPortalSite(site) && isLatestNewsSite(site)) {
                if (tryAdd(site)) latestNewsAdded++
            }
        }

        // 5. Next Tier: Official Social Pages & Social Media Posts (for searched companies, brands, and people)
        var socialAdded = 0
        for (site in rankedWebsites) {
            if (socialAdded >= 3) break
            if (isSocialSite(site)) {
                if (tryAdd(site)) socialAdded++
            }
        }

        // 6. Remainder: Preserve all remaining ranked web results
        for (site in rankedWebsites) {
            tryAdd(site)
        }

        return ordered.mapIndexed { idx, site ->
            site.copy(score = site.score.copy(rankPosition = idx + 1))
        }
    }
}
