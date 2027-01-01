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
        "worldbank.org", "data.worldbank.org", "imf.org", "un.org", "data.un.org",
        "who.int", "oecd.org", "unesco.org", "unicef.org", "wto.org", "fao.org", "iea.org", "ipcc.ch",
        "ourworldindata.org", "cia.gov", "europa.eu", "gov.uk", "usa.gov", "data.gov", "ons.gov.uk",
        "india.gov.in", "data.gov.in", "censusindia.gov.in", "nepal.gov.np", "canada.ca", "gov.sg",
        "congress.gov", "parliament.uk", "sansad.in", "supremecourt.gov", "sci.gov.in",
        "nature.com", "science.org", "thelancet.com", "nejm.org", "bmj.com", "cell.com",
        "ncbi.nlm.nih.gov", "pmc.ncbi.nlm.nih.gov", "pubmed.ncbi.nlm.nih.gov", "pubchem.ncbi.nlm.nih.gov",
        "medlineplus.gov", "mayoclinic.org", "clevelandclinic.org", "cdc.gov", "fda.gov", "nhs.uk", "hopkinsmedicine.org",
        "healthline.com", "webmd.com", "medicalnewstoday.com", "health.harvard.edu",
        "doi.org", "ieee.org", "acm.org", "springer.com", "sciencedirect.com",
        "mit.edu", "stanford.edu", "harvard.edu", "caltech.edu", "princeton.edu", "yale.edu", "berkeley.edu",
        "ox.ac.uk", "cam.ac.uk", "ethz.ch", "epfl.ch", "iitb.ac.in", "iitd.ac.in", "iisc.ac.in", "tu.edu.np",
        "home.cern", "nasa.gov", "esa.int", "isro.gov.in", "jaxa.jp", "noaa.gov", "usgs.gov", "nih.gov", "nist.gov",
        "investopedia.com", "sec.gov", "federalreserve.gov", "rbi.org.in", "ecb.europa.eu", "bankofengland.co.uk", "boj.or.jp",
        "forbes.com", "cnbc.com", "finance.yahoo.com", "marketwatch.com", "statista.com",
        "reuters.com", "apnews.com", "bbc.com", "bbc.co.uk", "npr.org", "arstechnica.com", "aljazeera.com", "dw.com",
        "economist.com", "ft.com", "bloomberg.com", "wsj.com", "nytimes.com", "washingtonpost.com", "cnn.com",
        "theguardian.com", "thehindu.com", "kathmandupost.com", "time.com", "nationalgeographic.com", "smithsonianmag.com",
        "scientificamerican.com", "newscientist.com", "livescience.com", "space.com", "phys.org",
        "techcrunch.com", "theverge.com", "wired.com", "zdnet.com", "cnet.com", "pcmag.com", "tomshardware.com", "gsmarena.com",
        "ietf.org", "w3.org", "wipo.int", "law.cornell.edu", "indiankanoon.org", "cisa.gov", "owasp.org", "eff.org",
        "archive.org", "gutenberg.org", "openlibrary.org", "loc.gov", "worldhistory.org", "khanacademy.org", "ocw.mit.edu",
        "coursera.org", "edx.org", "merriam-webster.com", "dictionary.cambridge.org", "oxfordlearnersdictionaries.com",
        "wolframalpha.com", "mathworld.wolfram.com", "espn.com", "espncricinfo.com", "olympics.com", "fifa.com",
        "imdb.com", "rottentomatoes.com", "metacritic.com", "timeanddate.com", "lonelyplanet.com", "tripadvisor.com",
        "developer.mozilla.org", "w3schools.com", "geeksforgeeks.org", "stackoverflow.com", "github.com",
        "docs.python.org", "python.org", "kotlinlang.org", "developer.android.com", "developer.apple.com",
        "learn.microsoft.com", "cloud.google.com", "aws.amazon.com", "web.dev", "react.dev", "doc.rust-lang.org",
        "go.dev", "typescriptlang.org", "kubernetes.io", "docker.com", "pytorch.org", "tensorflow.org", "huggingface.co",
        "openai.com", "anthropic.com", "kaggle.com", "apple.com", "microsoft.com", "google.com", "amazon.com",
        "youtube.com", "reddit.com", "linkedin.com"
    )

    private val TIER1_ELITE_AUTHORITY_DOMAINS = setOf(
        "wikipedia.org", "en.wikipedia.org", "britannica.com",
        "developer.mozilla.org", "w3schools.com", "geeksforgeeks.org", "stackoverflow.com", "github.com",
        "docs.python.org", "kotlinlang.org", "developer.android.com", "developer.apple.com", "learn.microsoft.com",
        "reuters.com", "apnews.com", "bbc.com", "bbc.co.uk", "nytimes.com", "theguardian.com", "bloomberg.com", "economist.com",
        "nature.com", "science.org", "pubmed.ncbi.nlm.nih.gov", "ncbi.nlm.nih.gov", "who.int", "cdc.gov",
        "mayoclinic.org", "nih.gov", "nasa.gov", "un.org", "worldbank.org", "imf.org", "oecd.org", "ourworldindata.org",
        "investopedia.com", "mit.edu", "stanford.edu", "harvard.edu", "ox.ac.uk", "cam.ac.uk", "khanacademy.org",
        "merriam-webster.com", "dictionary.cambridge.org", "imdb.com", "espn.com", "espncricinfo.com",
        "nationalgeographic.com", "smithsonianmag.com", "archive.org", "w3.org", "ietf.org", "law.cornell.edu",
        "techcrunch.com", "theverge.com", "wired.com", "forbes.com", "cnbc.com", "wsj.com", "ft.com"
    )

    /**
     * Computes a calibrated 0..100 Domain Authority (DA) score used both for ranking calibration
     * and for ensuring high-authority trusted reference/official domains anchor positions #2 and #3.
     */
    fun computeDomainAuthorityScore(
        domain: String,
        tags: List<String> = emptyList(),
        sourceNode: String = ""
    ): Int {
        val host = normalizeHost(domain)
        if (host.isBlank()) return 40
        val root = extractRegistrableRootDomain(host)
        return when {
            host in TIER1_ELITE_AUTHORITY_DOMAINS || root in TIER1_ELITE_AUTHORITY_DOMAINS -> 96
            host.endsWith(".gov") || host.contains(".gov.") || host.endsWith(".int") || host.endsWith(".mil") -> 94
            host.endsWith(".edu") || host.contains(".edu.") || host.contains(".ac.") -> 92
            tags.any { it.equals("Official Website", ignoreCase = true) } -> 91
            host in HIGH_AUTHORITY_DOMAINS || root in HIGH_AUTHORITY_DOMAINS -> 89
            host in CODING_HIGH_AUTHORITY_DOMAINS || root in CODING_HIGH_AUTHORITY_DOMAINS -> 88
            host in STATISTICAL_FINANCIAL_DOMAINS || root in STATISTICAL_FINANCIAL_DOMAINS -> 87
            host in ENCYCLOPEDIA_REFERENCE_DOMAINS || root in ENCYCLOPEDIA_REFERENCE_DOMAINS -> 88
            PivaMasterDirectoryEngine.lookupByDomain(host) != null -> 84
            host.startsWith("docs.") || host.startsWith("developer.") || host.startsWith("learn.") -> 83
            host.endsWith(".org") && !sourceNode.contains("Spam", ignoreCase = true) -> 76
            else -> 58
        }
    }

    private fun extractRegistrableRootDomain(host: String): String {
        val clean = normalizeHost(host)
        val parts = clean.split(".").filter { it.isNotBlank() }
        if (parts.size <= 2) return clean
        val lastTwo = "${parts[parts.size - 2]}.${parts.last()}"
        val multiPartTlds = setOf("co.uk", "org.uk", "ac.uk", "gov.uk", "gov.in", "ac.in", "co.in", "gov.np", "edu.np", "co.jp", "or.jp", "com.au", "gov.au", "co.nz")
        return if (lastTwo in multiPartTlds && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    /**
     * Guarantees that positions #2 and #3 (indices 1 and 2) showcase topically relevant,
     * distinct high-domain-authority websites (DA >= 82) whenever qualified high-DA candidates
     * exist in the ranked pool, while preserving #1 as the strongest canonical/relevance winner.
     */
    fun promoteHighDomainAuthorityPositions2And3(
        ranked: List<WebsiteSearchResult>,
        hasExplicitSiteFilter: Boolean
    ): List<WebsiteSearchResult> {
        if (hasExplicitSiteFilter || ranked.size < 3) return ranked
        val mutable = ranked.toMutableList()
        val top1Root = extractRegistrableRootDomain(mutable[0].domain)
        val usedTop3Roots = mutableSetOf(top1Root)
        val usedTop3Titles = mutableListOf(mutable[0].title)

        for (targetSlot in 1..2) {
            if (targetSlot >= mutable.size) break
            val current = mutable[targetSlot]
            val currentDa = computeDomainAuthorityScore(current.domain, current.tags, current.sourceNode)
            val currentRoot = extractRegistrableRootDomain(current.domain)
            val currentIsStrongDistinctAuthority = currentDa >= 84 && currentRoot !in usedTop3Roots

            if (currentIsStrongDistinctAuthority) {
                usedTop3Roots.add(currentRoot)
                usedTop3Titles.add(current.title)
                continue
            }

            // Scan top-30 ranked candidates for a topically relevant, distinct high-DA site (DA >= 84)
            val scanLimit = minOf(mutable.size, 30)
            var bestIdx = -1
            var bestComposite = Double.NEGATIVE_INFINITY
            val baselineScore = current.score.totalScore.coerceAtLeast(1.0)

            for (i in (targetSlot + 1) until scanLimit) {
                val cand = mutable[i]
                val candRoot = extractRegistrableRootDomain(cand.domain)
                if (candRoot in usedTop3Roots) continue
                val candDa = computeDomainAuthorityScore(cand.domain, cand.tags, cand.sourceNode)
                if (candDa < 84) continue

                // Must still be genuinely relevant to the user's query (no off-topic authority stuffing!)
                val scoreRatio = cand.score.totalScore / baselineScore
                val hasStrongCoverage = cand.score.queryCoveragePercent >= 50 || scoreRatio >= 0.62
                if (!hasStrongCoverage || scoreRatio < 0.48) continue

                val isNearDupTitle = usedTop3Titles.any { prevTitle ->
                    PivaRanker.jaccardSimilarity(prevTitle, cand.title) > 0.78
                }
                if (isNearDupTitle) continue

                val composite = (candDa * 0.55) + (scoreRatio * 45.0) + (cand.score.queryCoveragePercent * 0.25) - (i * 0.6)
                if (composite > bestComposite) {
                    bestComposite = composite
                    bestIdx = i
                }
            }

            if (bestIdx > targetSlot) {
                val promoted = mutable.removeAt(bestIdx)
                val boostedPromoted = promoted.copy(
                    score = promoted.score.copy(
                        trustScorePercent = maxOf(promoted.score.trustScorePercent, 92),
                        matchedEngines = (promoted.score.matchedEngines + "High-DA-Anchor").distinct()
                    )
                )
                mutable.add(targetSlot, boostedPromoted)
                usedTop3Roots.add(extractRegistrableRootDomain(boostedPromoted.domain))
                usedTop3Titles.add(boostedPromoted.title)
            } else {
                usedTop3Roots.add(currentRoot)
                usedTop3Titles.add(current.title)
            }
        }
        return mutable
    }

    private val ENCYCLOPEDIA_REFERENCE_DOMAINS = setOf(
        "wikipedia.org", "en.wikipedia.org", "britannica.com", "cia.gov",
        "ourworldindata.org", "merriam-webster.com", "oxfordreference.com", "dictionary.cambridge.org",
        "stanford.edu", "plato.stanford.edu", "iep.utm.edu", "khanacademy.org", "ocw.mit.edu", "investopedia.com",
        "worldhistory.org", "archive.org", "openlibrary.org", "wolframalpha.com", "mathworld.wolfram.com",
        "developer.mozilla.org", "docs.python.org", "kotlinlang.org", "w3.org", "ietf.org", "law.cornell.edu"
    )

    private val STATISTICAL_FINANCIAL_DOMAINS = setOf(
        "worldbank.org", "data.worldbank.org", "imf.org", "data.un.org", "oecd.org", "data.oecd.org",
        "ourworldindata.org", "census.gov", "ons.gov.uk", "ec.europa.eu", "censusindia.gov.in", "data.gov.in", "bls.gov",
        "statista.com", "macrotrends.net", "worldometers.info", "sec.gov", "federalreserve.gov", "fred.stlouisfed.org",
        "rbi.org.in", "ecb.europa.eu", "bankofengland.co.uk", "nseindia.com", "bseindia.com", "nyse.com", "nasdaq.com",
        "investopedia.com", "bloomberg.com", "reuters.com", "ft.com", "wsj.com",
        "finance.yahoo.com", "marketwatch.com", "cnbc.com", "morningstar.com", "tradingeconomics.com", "tradingview.com"
    )

    private val CODING_HIGH_AUTHORITY_DOMAINS = setOf(
        "stackoverflow.com", "github.com", "gitlab.com", "developer.mozilla.org",
        "developer.android.com", "developer.apple.com", "kotlinlang.org", "docs.python.org", "doc.rust-lang.org",
        "go.dev", "typescriptlang.org", "react.dev", "nextjs.org", "flutter.dev", "postgresql.org",
        "kubernetes.io", "docker.com", "huggingface.co", "pytorch.org", "owasp.org",
        "w3schools.com", "geeksforgeeks.org", "freecodecamp.org", "cppreference.com"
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
        entityPinnedUrls: Set<String> = emptySet(),
        fullBodyByUrl: Map<String, String> = emptyMap(),
        nlpQueryProfile: PivaAiMlNlpSearchEngine.NlpQueryProfile? = null,
        aiQueryIntel: PivaAiMlNlpSearchEngine.AiQueryIntelligence? = null,
        activeWorldCountry: PivaWorldCountriesEngine.WorldCountrySpec = PivaWorldCountriesEngine.getActiveCountry()
    ): List<WebsiteSearchResult> {
        if (candidates.isEmpty()) return emptyList()
        val normalizedPinnedUrls = entityPinnedUrls.map {
            PivaLiveWebSearchCrawler.normalizeUrl(it).lowercase()
        }.toSet()

        val queryUnderstanding = PivaQueryUnderstandingEngine.understandQuery(rawQuery)
        val resolvedQuery = queryUnderstanding.correctedQuery.ifBlank { rawQuery }
        val nlpAnalysis = PivaNlpIntentAndGeoEngine.analyzeQuery(resolvedQuery, regionFilter)
        val effectiveNlpProfile = nlpQueryProfile
            ?: PivaAiMlNlpSearchEngine.analyzeQueryNlp(resolvedQuery, activeWorldCountry)
        val coreSubject = Bm25RankingEngine.extractCoreSubject(resolvedQuery).lowercase()
        val queryTokens = Bm25RankingEngine.tokenize(coreSubject, filterStopWords = true)
            .filter { it !in RANK_STOP_WORDS }
            .distinct()
            .ifEmpty { Bm25RankingEngine.tokenize(resolvedQuery, filterStopWords = false).distinct() }
        val queryStems = queryTokens.map { Bm25RankingEngine.stemWord(it) }
        val conceptAliasTokens = queryUnderstanding.semanticConceptAliases
            .flatMap { Bm25RankingEngine.tokenize(it, filterStopWords = true) }
            .map { it.lowercase() }
            .distinct()
        val semanticSynonyms = (Bm25RankingEngine.expandSemanticQueryTerms(coreSubject).map { it.lowercase() } + conceptAliasTokens)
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
        //    including REAL full crawled page/post body text (not just title + meta description!)
        val n = candidates.size.coerceAtLeast(1)
        val normBodyLookup = if (fullBodyByUrl.isEmpty()) emptyMap() else fullBodyByUrl.entries.associate { (k, v) ->
            PivaLiveWebSearchCrawler.normalizeUrl(k).lowercase() to v
        }
        val tokenizedDocs = candidates.map { site ->
            val fcScrape = com.example.data.remote.PivaFirecrawlEngine.getCachedScrape(site.url)
            val fcTitle = fcScrape?.metadata?.title?.takeIf { it.length >= 6 }.orEmpty()
            val fcMetaDesc = fcScrape?.metadata?.description?.takeIf { it.length >= 20 }.orEmpty()
            val effectiveTitleText = if (fcTitle.isNotBlank() && !site.title.contains(fcTitle, ignoreCase = true)) {
                "${site.title} $fcTitle"
            } else {
                site.title
            }
            val effectiveSnippetText = if (fcMetaDesc.isNotBlank() && !site.snippet.contains(fcMetaDesc.take(40), ignoreCase = true)) {
                "${site.snippet} $fcMetaDesc"
            } else {
                site.snippet
            }
            val titleToks = Bm25RankingEngine.tokenize(effectiveTitleText, filterStopWords = false)
            val urlToks = Bm25RankingEngine.tokenize("${site.domain} ${site.url}", filterStopWords = false)
            val snippetToks = Bm25RankingEngine.tokenize(effectiveSnippetText, filterStopWords = false)
            val tagToks = Bm25RankingEngine.tokenize(site.tags.joinToString(" "), filterStopWords = false)
            val normUrl = PivaLiveWebSearchCrawler.normalizeUrl(site.url).lowercase()
            val explicitBody = fullBodyByUrl[site.url] ?: normBodyLookup[normUrl]
            val fullBodyText = when {
                !explicitBody.isNullOrBlank() -> explicitBody.take(3200)
                else -> {
                    val liveSnap = PivaLiveWebSearchCrawler.getCachedSnapshot(site.url)
                    if (fcScrape != null && (fcScrape.markdown.length >= 80 || fcMetaDesc.length >= 30)) {
                        "${fcScrape.metadata.title} ${fcScrape.metadata.description} ${fcScrape.markdown.take(2800)}".trim()
                    } else if (liveSnap != null && (liveSnap.fullCleanText.length >= 80 || liveSnap.bestQueryPassage.length >= 45)) {
                        buildString {
                            if (liveSnap.headings.isNotEmpty()) append(liveSnap.headings.take(6).joinToString(" ")).append(" ")
                            if (liveSnap.bestQueryPassage.isNotBlank()) append(liveSnap.bestQueryPassage).append(" ")
                            append(liveSnap.fullCleanText.take(2600))
                        }.trim()
                    } else {
                        val crawledPage = PivaContinuousCrawlerEngine.getCachedCrawledPage(site.url)
                        if (crawledPage != null && crawledPage.bodyText.length >= 80) {
                            "${crawledPage.headingsH1H3} ${crawledPage.bodyText.take(2600)}".trim()
                        } else {
                            ""
                        }
                    }
                }
            }
            val bodyToks = if (fullBodyText.length >= 60) {
                Bm25RankingEngine.tokenize(fullBodyText, filterStopWords = false)
            } else {
                emptyList()
            }
            DocFieldTokens(
                site = site,
                titleTokens = titleToks,
                urlTokens = urlToks,
                snippetTokens = snippetToks,
                tagTokens = tagToks,
                bodyTokens = bodyToks,
                fullBodyText = fullBodyText,
                hasFullCrawledBody = bodyToks.size >= 14
            )
        }
        val bodyBySiteId = tokenizedDocs.associate { it.site.id to it.fullBodyText }

        val avgTitleLen = tokenizedDocs.map { it.titleTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(4.0)
        val avgUrlLen = tokenizedDocs.map { it.urlTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(4.0)
        val avgSnippetLen = tokenizedDocs.map { it.snippetTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(16.0)
        val avgTagLen = tokenizedDocs.map { it.tagTokens.size.coerceAtLeast(1) }.average().coerceAtLeast(2.0)
        val bodyLens = tokenizedDocs.mapNotNull { d -> d.bodyTokens.size.takeIf { it > 0 } }
        val avgBodyLen = if (bodyLens.isNotEmpty()) bodyLens.average().coerceAtLeast(60.0) else 140.0

        val dfByStem = HashMap<String, Int>()
        for (doc in tokenizedDocs) {
            val allStems = (doc.titleTokens + doc.urlTokens + doc.snippetTokens + doc.tagTokens + doc.bodyTokens.take(220))
                .map { Bm25RankingEngine.stemWord(it) }
                .toSet()
            for (qStem in queryStems) {
                if (qStem in allStems) {
                    dfByStem[qStem] = (dfByStem[qStem] ?: 0) + 1
                }
            }
        }

        // 3. Semantic query embedding (using spell-corrected NLP query + concept alias)
        val queryVec = PivaHybridLinkRanker.embedText128(
            buildString {
                append(coreSubject.ifBlank { resolvedQuery })
                queryUnderstanding.semanticConceptAliases.firstOrNull()?.let { append(" ").append(it) }
            }
        )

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
                queryUnderstanding = queryUnderstanding,
                queryTokens = queryTokens,
                queryStems = queryStems,
                semanticSynonyms = semanticSynonyms,
                doc = doc,
                corpusSize = n,
                dfByStem = dfByStem,
                avgTitleLen = avgTitleLen,
                avgUrlLen = avgUrlLen,
                avgSnippetLen = avgSnippetLen,
                nlpQueryProfile = effectiveNlpProfile,
                aiQueryIntel = aiQueryIntel,
                activeWorldCountry = activeWorldCountry,
                avgTagLen = avgTagLen,
                avgBodyLen = avgBodyLen,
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
                    (it.tags.any { t ->
                        t.equals("24/7 Live Crawled", true) ||
                            t.equals("Live Crawled", true) ||
                            t.equals("Title+Meta Indexed", true)
                    } || it.sourceNode.contains("24/7", true) || it.sourceNode.contains("Title+Meta", true))
            }.map { it.id }
            if (crawled24x7Ids.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("crawled_24x7", 1.02, crawled24x7Ids))
            }
            // Dense Semantic + Title/Meta + Full-Post Content RRF channel (inspired by OpenSearch k-NN + ColBERT hybrid RRF)
            val denseTitleMetaIds = deduped
                .filter { (verticalMultById[it.id] ?: 1.0) >= 0.5 }
                .sortedByDescending { site ->
                    val fullBodySample = bodyBySiteId[site.id].orEmpty().take(520)
                    val dVec = PivaHybridLinkRanker.embedText128("${site.title} ${site.title} ${site.snippet} $fullBodySample")
                    val cos = PivaHybridLinkRanker.cosineSimilarity(queryVec, dVec)
                    val metaBonus = if (site.tags.any { t -> t.equals("Title+Meta Indexed", true) } && site.snippet.length >= 45) 0.12 else 0.0
                    val bodyBonus = if (fullBodySample.length >= 120) 0.10 else 0.0
                    cos + metaBonus + bodyBonus
                }
                .map { it.id }
            if (denseTitleMetaIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("dense_title_meta", 1.10, denseTitleMetaIds))
            }
            // Dedicated Full-Page Post Content RRF channel (ranks pages whose full crawled article/post body matches the user query)
            val fullPostContentIds = deduped
                .filter { site ->
                    (verticalMultById[site.id] ?: 1.0) >= 0.5 &&
                        bodyBySiteId[site.id].orEmpty().length >= 90
                }
                .sortedByDescending { site ->
                    val bodyLower = bodyBySiteId[site.id].orEmpty().lowercase()
                    val qHits = queryTokens.count { tok -> tok.length >= 2 && bodyLower.contains(tok) }
                    val phraseHit = if (coreSubject.length >= 3 && bodyLower.contains(coreSubject)) 2.0 else 0.0
                    qHits * 2.5 + phraseHit + (site.score.bm25Score * 0.15)
                }
                .map { it.id }
            if (fullPostContentIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("full_post_content", 1.18, fullPostContentIds))
            }
            val curatedDirIds = deduped.filter {
                (verticalMultById[it.id] ?: 1.0) >= 0.5 &&
                    (it.tags.any { t -> t.equals("Master Directory", true) } ||
                        PivaMasterDirectoryEngine.lookupByDomain(it.domain) != null)
            }.map { it.id }
            if (curatedDirIds.isNotEmpty()) {
                add(PivaRrfCrossEncoderMmrEngine.RankedIdList("master_directory", 0.90, curatedDirIds))
            }
        }
        val rrfScoreMap = PivaRrfCrossEncoderMmrEngine.reciprocalRankFusion(rrfLists, k = 60.0)
        val maxRrf = rrfScoreMap.values.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0

        // 7. Pairwise Cross-Encoder Reranking on Top 120 Candidates (using Title + Meta + Full Crawled Post Body)
        val topPool = deduped.take(120)
        val tailPool = deduped.drop(120)
        val crossScores = PivaRrfCrossEncoderMmrEngine.PivaCrossEncoderReranker.scorePairs(
            topPool.map { site ->
                val fullBodyExcerpt = bodyBySiteId[site.id].orEmpty().take(480)
                val richBody = if (fullBodyExcerpt.isNotBlank()) {
                    "${site.snippet} $fullBodyExcerpt"
                } else {
                    site.snippet
                }
                PivaRrfCrossEncoderMmrEngine.CrossEncoderPair(
                    id = site.id,
                    query = resolvedQuery,
                    title = site.title,
                    body = richBody,
                    domain = site.domain
                )
            }
        )

        // 7B. Core PivaRanker Verification Gate, Trust-Biased PageRank, Modality & Intent Explainability
        val (pivaIntent, pivaEvalById) = PivaRanker.evaluateWebsitePoolWithPivaRanker(
            rawQuery = resolvedQuery,
            websites = topPool,
            strictVerification = !hasExplicitSiteFilter
        )

        // 7C. Unified Hybrid Search & Vector Stack (Meilisearch title+meta cascade, Qdrant 128-dim cosine,
        //     Typesense NL query parser, Weaviate RSF + autocut, Haystack RAG passage match, txtai index)
        val hybridStackSignals = PivaHybridSearchStackEngine.evaluateCandidatesWithUnifiedHybridStack(
            rawQuery = resolvedQuery,
            candidates = topPool,
            bodyBySiteId = bodyBySiteId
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

            val hybridMult = hybridStackSignals[site.id]?.calibrationMultiplier ?: 1.0

            // Multiplicative calibration preserves vertical authority & strict geo penalties while boosting typo-tolerant hybrid matches
            val fusionMultiplier = (0.86 + 0.14 * rrfNorm + 0.18 * crossNorm) * aiSemanticMult * pivaCalibration * hybridMult
            val fusedTotal = ((site.score.totalScore * fusionMultiplier) * 100.0).toInt() / 100.0
            val extraEngines = buildList {
                add("RRF")
                add("CrossEncoder")
                add("MMR")
                add("PivaRanker")
                add("HybridVectorStack")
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

        // 9. Guarantee High-Domain-Authority (DA >= 84) distinct authoritative websites on Positions #2 and #3
        val authorityAnchored = promoteHighDomainAuthorityPositions2And3(
            ranked = filteredOrganic,
            hasExplicitSiteFilter = hasExplicitSiteFilter
        )

        return authorityAnchored.mapIndexed { idx, site ->
            site.copy(score = site.score.copy(rankPosition = idx + 1))
        }
    }

    private data class DocFieldTokens(
        val site: WebsiteSearchResult,
        val titleTokens: List<String>,
        val urlTokens: List<String>,
        val snippetTokens: List<String>,
        val tagTokens: List<String>,
        val bodyTokens: List<String> = emptyList(),
        val fullBodyText: String = "",
        val hasFullCrawledBody: Boolean = false
    )

    private fun scoreSingleCandidate(
        rawQuery: String,
        coreSubject: String,
        nlpAnalysis: PivaNlpQueryAnalysis,
        queryUnderstanding: PivaQueryUnderstandingResult,
        queryTokens: List<String>,
        queryStems: List<String>,
        semanticSynonyms: Set<String>,
        doc: DocFieldTokens,
        corpusSize: Int,
        dfByStem: Map<String, Int>,
        avgTitleLen: Double,
        avgUrlLen: Double,
        avgSnippetLen: Double,
        nlpQueryProfile: PivaAiMlNlpSearchEngine.NlpQueryProfile? = null,
        aiQueryIntel: PivaAiMlNlpSearchEngine.AiQueryIntelligence? = null,
        activeWorldCountry: PivaWorldCountriesEngine.WorldCountrySpec = PivaWorldCountriesEngine.GLOBAL_COUNTRY,
        avgTagLen: Double,
        avgBodyLen: Double,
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
        val bodyLenNorm = 1.0 - 0.75 + 0.75 * (doc.bodyTokens.size.coerceAtLeast(1) / avgBodyLen)

        var bm25fSum = 0.0
        var matchedQueryTerms = 0
        var titleMatchedTerms = 0
        var metaDescMatchedTerms = 0
        var bodyMatchedTerms = 0

        for (i in queryTokens.indices) {
            val term = queryTokens[i]
            val stem = queryStems[i]

            val tfTitle = countTermMatches(doc.titleTokens, term, stem)
            val tfUrl = countTermMatches(doc.urlTokens, term, stem)
            val tfSnippet = countTermMatches(doc.snippetTokens, term, stem)
            val tfTag = countTermMatches(doc.tagTokens, term, stem)
            val tfBody = if (doc.hasFullCrawledBody) countTermMatches(doc.bodyTokens, term, stem) else 0

            if (tfTitle > 0) titleMatchedTerms++
            if (tfSnippet > 0) metaDescMatchedTerms++
            if (tfBody > 0) bodyMatchedTerms++
            if (tfTitle > 0 || tfUrl > 0 || tfSnippet > 0 || tfTag > 0 || tfBody > 0) {
                matchedQueryTerms++

                // True BM25F across ALL fields: <title> (4.6x), URL (2.4x), <meta description> (2.3x),
                // FULL crawled post/page body text (2.05x), and tags (1.5x)
                val pseudoTf =
                    (4.6 * tfTitle / titleLenNorm) +
                    (2.4 * tfUrl / urlLenNorm) +
                    (2.3 * tfSnippet / snippetLenNorm) +
                    (2.05 * tfBody / bodyLenNorm) +
                    (1.5 * tfTag / tagLenNorm)

                // Smoothed strictly-positive IDF: rare terms score higher, common query terms never hit 0
                val df = dfByStem[stem] ?: 1
                val smoothIdf = ln(1.0 + (corpusSize + 1.0) / (df + 1.0)) + 0.35
                val saturatedTf = (pseudoTf * (k1 + 1.0)) / (pseudoTf + k1)
                bm25fSum += smoothIdf * saturatedTf
            }
        }

        // Semantic synonym & mapped-concept lift (elevated when user asked an indirect conceptual question like "Why do prices increase over time?" -> "Inflation")
        var conceptMatchBoost = 1.0
        if (semanticSynonyms.isNotEmpty()) {
            val allDocSet = (doc.titleTokens + doc.snippetTokens + doc.bodyTokens.take(180)).toSet()
            val synMatches = semanticSynonyms.count { it in allDocSet }
            bm25fSum += (synMatches * 0.85).coerceAtMost(3.4)
            if (queryUnderstanding.semanticConceptAliases.isNotEmpty()) {
                val lowerDocText = "${site.title} ${site.snippet} ${doc.fullBodyText.take(650)}".lowercase()
                val conceptMatched = queryUnderstanding.semanticConceptAliases.any { alias ->
                    alias.length >= 4 && lowerDocText.contains(alias.lowercase())
                }
                if (conceptMatched) {
                    bm25fSum += 2.6
                    conceptMatchBoost = 1.38
                }
            }
        }

        // 2. Query-Term Coverage Coordination (steep penalty for partial matches, softened if semantic concept directly matched)
        val coverage = if (queryTokens.isNotEmpty()) {
            val lexicalCov = matchedQueryTerms.toDouble() / queryTokens.size.toDouble()
            if (conceptMatchBoost > 1.0) maxOf(lexicalCov, 0.82) else lexicalCov
        } else 1.0
        val titleCoverageBonus = if (queryTokens.isNotEmpty() && titleMatchedTerms == queryTokens.size) 1.15 else 1.0
        val coordMult = (0.18 + 0.82 * coverage.pow(1.75)) * titleCoverageBonus * conceptMatchBoost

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
        val highDaIndexBonus = if (isOffVerticalDemoted) 0.0 else PivaHighAuthorityCategoryIndex.computeAuthorityBonus(host)
        val curatedDirectoryBoost = if (isOffVerticalDemoted) 0.0 else PivaMasterDirectoryEngine.computeCuratedAuthorityAndTopicBoost(host, queryTokens)
        val isNewsCandidate = isLatestNewsSite(site)
        val isSocialCandidate = isSocialSite(site)
        val isGovCandidate = isGovPortalSite(site)
        val isReferenceCandidate = isOfficialWebsiteTag ||
            ENCYCLOPEDIA_REFERENCE_DOMAINS.any { host == it || host.endsWith(".$it") } ||
            (allowCodingAuthority && CODING_HIGH_AUTHORITY_DOMAINS.any { host == it || host.endsWith(".$it") }) ||
            site.tags.any { it.equals("Encyclopedia", true) || it.equals("Authoritative Reference", true) }
        val isStatFinCandidate = STATISTICAL_FINANCIAL_DOMAINS.any { host == it || host.endsWith(".$it") } ||
            host.startsWith("investor.") || host.startsWith("ir.") ||
            site.url.contains("/investor", ignoreCase = true) ||
            site.url.contains("/earnings", ignoreCase = true)

        val wantsFreshness = queryUnderstanding.temporalRequirements.freshnessRequired ||
            queryUnderstanding.primaryIntention == PivaSearchIntention.LATEST_NEWS ||
            queryUnderstanding.primaryIntention == PivaSearchIntention.REAL_TIME_LIVE

        val crawled24x7Lift = when {
            isOffVerticalDemoted -> 1.0
            // Never elevate random live RSS/sitemap posts above evergreen authoritative overviews unless freshness is requested!
            !wantsFreshness && (isLiveSitemapOrRssPost || isNewsCandidate) && !isReferenceCandidate && !isGovCandidate -> 0.88
            site.tags.any { it.equals("24/7 Live Crawled", true) } -> if (wantsFreshness) 1.14 else 1.04
            isLiveSitemapOrRssPost -> if (wantsFreshness) 1.16 else 0.94
            else -> 1.0
        }

        val rw = queryUnderstanding.rankingWeights
        val intentAlignmentMult = when {
            isSocialCandidate -> {
                val isRichLiveSocialPost = site.tags.any {
                    it.equals("Live Social Post", true) || it.equals("Social Post", true)
                } && site.snippet.length >= 60
                val socialMediaBonus = if (
                    rw.socialPrimaryMultiplier >= 1.10 ||
                    queryUnderstanding.primaryIntention == PivaSearchIntention.SOCIAL_MEDIA
                ) {
                    (if (isRichLiveSocialPost) 0.14 else 0.0) + (if (!site.thumbnailUrl.isNullOrBlank()) 0.08 else 0.0)
                } else {
                    0.0
                }
                rw.socialPrimaryMultiplier + socialMediaBonus
            }
            isNewsCandidate && !isReferenceCandidate && !isGovCandidate -> {
                if (queryUnderstanding.primaryIntention == PivaSearchIntention.FINANCIAL && isStatFinCandidate) {
                    1.18
                } else {
                    rw.newsPrimaryMultiplier
                }
            }
            isGovCandidate -> rw.govPortalMultiplier
            (queryUnderstanding.primaryIntention == PivaSearchIntention.FINANCIAL ||
                queryUnderstanding.primaryIntention == PivaSearchIntention.STATISTICAL ||
                PivaSearchIntention.FINANCIAL in queryUnderstanding.secondaryIntentions ||
                PivaSearchIntention.STATISTICAL in queryUnderstanding.secondaryIntentions) && isStatFinCandidate -> 1.34
            isReferenceCandidate -> rw.referencePrimaryMultiplier
            else -> 1.0
        }.coerceIn(0.42, 1.56)

        val authorityMult = if (isOffVerticalDemoted) {
            0.55
        } else {
            ((baseTrustMult + globalTrafficBoost * 0.68 + highDaIndexBonus * 0.65 + curatedDirectoryBoost * 0.85) * (0.72 + 0.28 * lensMult) * crawled24x7Lift).coerceIn(0.82, 1.90)
        }

        // 7. Intent-Aware Freshness Multiplier (zero recency hijack on evergreen country/concept queries!)
        val freshnessMult = computeFreshnessMultiplier(
            rawQuery = rawQuery,
            detectedLens = detectedLens,
            queryUnderstanding = queryUnderstanding,
            publishedHint = site.publishedHint,
            title = site.title,
            snippet = site.snippet
        )

        // 8. Multi-Engine Consensus (independent confirmation across live sources)
        val consensusMult = (1.0 + ((agreeingEngineCount - 1).coerceAtLeast(0) * 0.09)).coerceAtMost(1.28)

        // 9. Calibrated Semantic Cosine Similarity (fusing title, meta description & full crawled post body) + User Boost
        val docVec = PivaHybridLinkRanker.embedText128("${site.title} ${site.title} ${site.snippet} ${doc.fullBodyText.take(700)}")
        val cosine = PivaHybridLinkRanker.cosineSimilarity(queryVec, docVec).coerceIn(0.0, 1.0)
        val semanticBonus = cosine * 3.8
        val userBoostMult = 1.0 + userBoostDelta

        val entityLower = queryUnderstanding.mainEntity.name.trim().lowercase()
        val titleLeadLower = site.title.lowercase()
            .substringBefore(" — ").substringBefore(" - ").substringBefore(" | ").substringBefore(":").trim()
        val cleanHostLower = normalizeHost(site.domain)
        val entityCompact = entityLower.replace(Regex("[^a-z0-9]"), "")
        val entityExactMult = if (entityLower.length >= 3 && (
                titleLeadLower == entityLower ||
                    (entityCompact.length >= 4 && cleanHostLower.substringBefore(".") == entityCompact)
                )
        ) {
            1.18
        } else {
            1.0
        }

        val isTrustedDomain = cleanHostLower.endsWith(".gov") || cleanHostLower.endsWith(".edu") ||
            cleanHostLower.contains(".gov.") || cleanHostLower.contains(".ac.") ||
            cleanHostLower.endsWith("wikipedia.org") || cleanHostLower.endsWith("britannica.com") ||
            cleanHostLower == "w3schools.com" || cleanHostLower == "geeksforgeeks.org" ||
            cleanHostLower == "developer.mozilla.org" ||
            site.tags.any { it.equals("Official Website", true) || it.equals("Official Social", true) }
        val titleAndSnippetLower = "${site.title} ${site.snippet} ${doc.fullBodyText.take(800)}".lowercase()
        val pathSegment = site.url.substringAfter("://").substringAfter("/", "")
        val hyphenCount = pathSegment.count { it == '-' }
        val hasClickbaitOrSeoSpam = !isTrustedDomain && (
            titleAndSnippetLower.contains("you won't believe") ||
                titleAndSnippetLower.contains("shocking truth") ||
                titleAndSnippetLower.contains("click here to") ||
                titleAndSnippetLower.contains("buy cheap ") ||
                titleAndSnippetLower.contains("promo code") ||
                titleAndSnippetLower.contains("coupon code") ||
                titleAndSnippetLower.contains("top 10 best") ||
                titleAndSnippetLower.contains("top 20 best") ||
                titleAndSnippetLower.contains("download cracked") ||
                titleAndSnippetLower.contains("free download full version")
            )
        val seoSpamPenaltyMult = when {
            hasClickbaitOrSeoSpam -> 0.56
            !isTrustedDomain && hyphenCount > 7 -> 0.74
            !isTrustedDomain && site.snippet.trim().length < 42 && !doc.hasFullCrawledBody && navMult < 1.35 -> 0.78
            else -> 1.0
        }

        // Strict Query-Subject & Core-Entity Relevance Gate (evaluated across title, URL, meta description & full post body)
        val fullCandidateLower = "${site.title} ${site.url} ${site.snippet} ${doc.fullBodyText.take(1200)}".lowercase()
        val entityTokens = Bm25RankingEngine.tokenize(entityLower, filterStopWords = true)
            .filter { it.length >= 3 && it !in RANK_STOP_WORDS }
        val hasEntityInCandidate = entityTokens.isEmpty() || entityTokens.any { tok ->
            fullCandidateLower.contains(tok)
        }
        val queryRelevanceGateMult = when {
            queryTokens.isNotEmpty() && matchedQueryTerms == 0 && conceptMatchBoost <= 1.0 -> 0.22
            queryTokens.size >= 2 && entityTokens.isNotEmpty() && !hasEntityInCandidate && conceptMatchBoost <= 1.0 -> 0.38
            queryTokens.size >= 2 && titleMatchedTerms == queryTokens.size && (metaDescMatchedTerms >= 1 || bodyMatchedTerms >= 1) -> 1.24
            queryTokens.size >= 2 && matchedQueryTerms == queryTokens.size && hasEntityInCandidate -> 1.14
            else -> 1.0
        }

        // Authentic crawled HTML <title> + <meta name="description"> + FULL POST BODY corroboration boost
        val hasVerifiedTitleAndMeta = site.tags.any {
            it.equals("Title+Meta Indexed", true) || it.equals("24/7 Live Crawled", true) || it.equals("Live Crawled", true)
        } && site.snippet.length >= 42
        val titleMetaAuthMult = when {
            hasVerifiedTitleAndMeta && titleMatchedTerms >= 1 && metaDescMatchedTerms >= 1 -> 1.15
            hasVerifiedTitleAndMeta && (titleMatchedTerms >= 1 || metaDescMatchedTerms >= 1) -> 1.07
            else -> 1.0
        }
        val fullPostBodyMult = if (doc.hasFullCrawledBody && bodyMatchedTerms > 0) {
            val bodyCov = if (queryTokens.isNotEmpty()) bodyMatchedTerms.toDouble() / queryTokens.size.toDouble() else 1.0
            when {
                bodyCov >= 0.99 && doc.bodyTokens.size >= 35 -> 1.26
                bodyCov >= 0.55 -> 1.16
                else -> 1.07
            }
        } else {
            1.0
        }

        // Universal All-Category Vertical Authority Calibration across ALL 22 global verticals & 650 categories
        val wantsFreshGlobalInfo = queryUnderstanding.temporalRequirements.freshnessRequired ||
            nlpAnalysis.vertical == PivaNlpVertical.NEWS_CURRENT ||
            nlpAnalysis.vertical == PivaNlpVertical.WEATHER_LIVE ||
            queryUnderstanding.primaryIntention == PivaSearchIntention.LATEST_NEWS ||
            queryUnderstanding.primaryIntention == PivaSearchIntention.REAL_TIME_LIVE
        val curatedMasterEntry = PivaMasterDirectoryEngine.lookupByDomain(cleanHostLower)
        val isGlobalWireOrNewsroom = cleanHostLower in setOf(
            "reuters.com", "apnews.com", "bbc.com", "bbc.co.uk", "aljazeera.com",
            "theguardian.com", "nytimes.com", "washingtonpost.com", "npr.org",
            "dw.com", "france24.com", "bloomberg.com", "ft.com", "cnbc.com",
            "thehindu.com", "ndtv.com", "kathmandupost.com", "onlinekhabar.com",
            "ekantipur.com", "setopati.com", "nhk.or.jp", "euronews.com", "cbc.ca"
        ) || site.sourceNode.contains("Global Live Wire", ignoreCase = true)

        val globalVerticalAuthorityMult = when (nlpAnalysis.vertical) {
            PivaNlpVertical.CODING_TUTORIAL -> when {
                cleanHostLower == "w3schools.com" ||
                    cleanHostLower == "developer.mozilla.org" ||
                    cleanHostLower == "geeksforgeeks.org" ||
                    cleanHostLower.endsWith("wikipedia.org") -> 1.48
                cleanHostLower in CODING_HIGH_AUTHORITY_DOMAINS ||
                    site.tags.any { it.equals("Coding Docs", true) } -> 1.24
                isNewsCandidate || isSocialCandidate -> 0.72
                else -> 1.0
            }
            PivaNlpVertical.HEALTH_MEDICAL -> when {
                cleanHostLower in setOf(
                    "who.int", "medlineplus.gov", "pubmed.ncbi.nlm.nih.gov", "pmc.ncbi.nlm.nih.gov",
                    "mayoclinic.org", "my.clevelandclinic.org", "cdc.gov", "nhs.uk",
                    "hopkinsmedicine.org", "health.harvard.edu", "thelancet.com", "nejm.org", "bmj.com"
                ) || cleanHostLower.endsWith("wikipedia.org") -> 1.44
                isSocialCandidate -> 0.72
                else -> 1.0
            }
            PivaNlpVertical.FINANCE_INVESTING -> when {
                cleanHostLower in setOf(
                    "investopedia.com", "worldbank.org", "data.worldbank.org", "imf.org",
                    "oecd.org", "fred.stlouisfed.org", "ecb.europa.eu", "sec.gov",
                    "bloomberg.com", "ft.com", "reuters.com", "cnbc.com", "finance.yahoo.com",
                    "marketwatch.com", "morningstar.com", "tradingview.com", "rbi.org.in", "nrb.org.np"
                ) || cleanHostLower.endsWith("wikipedia.org") -> 1.40
                else -> 1.0
            }
            PivaNlpVertical.SCIENCE_SPACE -> when {
                cleanHostLower in setOf(
                    "nasa.gov", "esa.int", "isro.gov.in", "nature.com", "science.org",
                    "home.cern", "arxiv.org", "openalex.org", "phys.org", "scientificamerican.com",
                    "quantamagazine.org", "smithsonianmag.com", "britannica.com"
                ) || cleanHostLower.endsWith("wikipedia.org") -> 1.42
                else -> 1.0
            }
            PivaNlpVertical.SPORTS_LIVE -> when {
                cleanHostLower in setOf(
                    "espn.com", "bbc.com", "bbc.co.uk", "skysports.com", "fifa.com", "uefa.com",
                    "premierleague.com", "icc-cricket.com", "espncricinfo.com", "cricbuzz.com",
                    "nba.com", "nfl.com", "mlb.com", "formula1.com", "olympics.com", "atptour.com"
                ) -> 1.42
                else -> 1.0
            }
            PivaNlpVertical.NEWS_CURRENT -> when {
                isGlobalWireOrNewsroom || isNewsCandidate -> 1.38
                site.publishedHint.orEmpty().contains("2026") || site.publishedHint.orEmpty().contains("today", true) -> 1.24
                else -> 1.0
            }
            PivaNlpVertical.LAW_LEGAL -> when {
                cleanHostLower in setOf(
                    "un.org", "icj-cij.org", "law.cornell.edu", "eur-lex.europa.eu",
                    "legislation.gov.uk", "indiankanoon.org", "lawcommission.gov.np", "constituteproject.org"
                ) || cleanHostLower.endsWith(".gov") || cleanHostLower.contains(".gov.") || cleanHostLower.endsWith("wikipedia.org") -> 1.40
                else -> 1.0
            }
            PivaNlpVertical.FOOD_COOKING -> when {
                cleanHostLower in setOf(
                    "seriouseats.com", "bbcgoodfood.com", "allrecipes.com", "cooking.nytimes.com",
                    "bonappetit.com", "americastestkitchen.com", "epicurious.com", "nutrition.gov", "tasteatlas.com"
                ) -> 1.36
                else -> 1.0
            }
            PivaNlpVertical.TRAVEL_PLACES -> when {
                cleanHostLower in setOf(
                    "whc.unesco.org", "lonelyplanet.com", "en.wikivoyage.org", "tripadvisor.com",
                    "atlasobscura.com", "nationalgeographic.com", "nps.gov", "britannica.com"
                ) || cleanHostLower.endsWith("wikipedia.org") -> 1.36
                else -> 1.0
            }
            PivaNlpVertical.WEATHER_LIVE -> when {
                cleanHostLower in setOf(
                    "weather.gov", "nhc.noaa.gov", "ecmwf.int", "metoffice.gov.uk",
                    "mausam.imd.gov.in", "windy.com", "accuweather.com", "weather.com", "earthquake.usgs.gov"
                ) -> 1.42
                else -> 1.0
            }
            PivaNlpVertical.EDUCATION_LEARNING, PivaNlpVertical.ENCYCLOPEDIC_CIVICS -> when {
                cleanHostLower.endsWith("wikipedia.org") ||
                    cleanHostLower == "britannica.com" ||
                    cleanHostLower == "khanacademy.org" ||
                    cleanHostLower == "ocw.mit.edu" ||
                    cleanHostLower == "worldhistory.org" ||
                    cleanHostLower == "plato.stanford.edu" ||
                    cleanHostLower in setOf(
                        "mit.edu", "stanford.edu", "harvard.edu", "ox.ac.uk", "cam.ac.uk",
                        "ethz.ch", "caltech.edu", "loc.gov", "bl.uk", "archive.org",
                        "si.edu", "metmuseum.org", "britishmuseum.org", "nobelprize.org", "unesco.org"
                    ) ||
                    cleanHostLower.endsWith(".edu") -> 1.38
                else -> 1.0
            }
            else -> when {
                wantsFreshGlobalInfo && isGlobalWireOrNewsroom -> 1.36
                cleanHostLower in setOf(
                    "wikipedia.org", "en.wikipedia.org", "britannica.com", "un.org", "who.int",
                    "worldbank.org", "imf.org", "oecd.org", "nasa.gov", "esa.int", "home.cern",
                    "mit.edu", "stanford.edu", "harvard.edu", "ox.ac.uk", "cam.ac.uk",
                    "github.com", "huggingface.co", "w3.org", "ietf.org", "iso.org",
                    "loc.gov", "archive.org", "si.edu", "noaa.gov", "wmo.int", "cisa.gov",
                    "opensearch.org", "spacy.io", "llamaindex.ai", "haystack.deepset.ai", "commoncrawl.org"
                ) || cleanHostLower.endsWith(".gov") || cleanHostLower.endsWith(".edu") -> 1.24
                site.sourceNode.startsWith("Official ", ignoreCase = true) &&
                    (site.sourceNode.contains("Profile", ignoreCase = true) || site.sourceNode.contains("Social", ignoreCase = true)) -> 1.10
                curatedMasterEntry != null && (doc.hasFullCrawledBody || hasVerifiedTitleAndMeta || curatedMasterEntry.categoryId in 651..700) -> 1.15
                else -> 1.0
            }
        }

        // NLP Question-Focus Ranking Alignment (matches candidate page shape to exact user question type)
        val questionFocusMult = when (queryUnderstanding.questionFocus) {
            PivaQuestionFocus.COMPARE_VERSUS -> {
                val sideHits = queryUnderstanding.comparedEntities.count { ent ->
                    ent.length >= 2 && fullCandidateLower.contains(ent.lowercase())
                }
                val hasContrastWord = titleAndSnippetLower.contains(" vs ") ||
                    titleAndSnippetLower.contains("versus") ||
                    titleAndSnippetLower.contains("comparison") ||
                    titleAndSnippetLower.contains("difference")
                when {
                    sideHits >= 2 && hasContrastWord -> 1.24
                    sideHits >= 2 -> 1.16
                    hasContrastWord -> 1.08
                    else -> 1.0
                }
            }
            PivaQuestionFocus.PROS_AND_CONS -> {
                if (titleAndSnippetLower.contains("pros") || titleAndSnippetLower.contains("cons") ||
                    titleAndSnippetLower.contains("advantage") || titleAndSnippetLower.contains("drawback") ||
                    titleAndSnippetLower.contains("disadvantage")
                ) 1.18 else 1.0
            }
            PivaQuestionFocus.HOW_PROCESS -> {
                if (titleAndSnippetLower.contains("how to") || titleAndSnippetLower.contains("guide") ||
                    titleAndSnippetLower.contains("tutorial") || titleAndSnippetLower.contains("step") ||
                    site.url.contains("/docs", ignoreCase = true) || site.url.contains("/guide", ignoreCase = true)
                ) 1.15 else 1.0
            }
            PivaQuestionFocus.HOW_MANY_METRIC -> {
                if (Regex("""\b\d[\d,\.]*\s*(%|million|billion|trillion|thousand|km|usd|\$)?\b""").containsMatchIn(titleAndSnippetLower) ||
                    isStatFinCandidate
                ) 1.14 else 1.0
            }
            PivaQuestionFocus.WHY_CAUSE -> {
                if (titleAndSnippetLower.contains("why ") || titleAndSnippetLower.contains("cause") ||
                    titleAndSnippetLower.contains("because") || titleAndSnippetLower.contains("explain") ||
                    titleAndSnippetLower.contains("science")
                ) 1.14 else 1.0
            }
            PivaQuestionFocus.WHEN_TIMELINE -> {
                if (Regex("""\b(1[0-9]{3}|20[0-2][0-9])\b""").containsMatchIn(titleAndSnippetLower) ||
                    titleAndSnippetLower.contains("history") || titleAndSnippetLower.contains("timeline")
                ) 1.13 else 1.0
            }
            else -> 1.0
        }

        val effectiveTargetCountry = if (!activeWorldCountry.isGlobal) {
            activeWorldCountry
        } else {
            nlpQueryProfile?.detectedCountry ?: PivaWorldCountriesEngine.GLOBAL_COUNTRY
        }
        val localCountryMult = if (!effectiveTargetCountry.isGlobal && !isOffVerticalDemoted) {
            val localPts = PivaWorldCountriesEngine.computeLocalCountryBoost(
                country = effectiveTargetCountry,
                domain = host,
                title = site.title
            )
            (1.0 + (localPts / 110.0)).coerceIn(1.0, 1.22)
        } else {
            1.0
        }
        val mlRelevanceMult = if (nlpQueryProfile != null && !isOffVerticalDemoted) {
            val mlScore = PivaAiMlNlpSearchEngine.scoreCandidateWithMlModel(
                profile = nlpQueryProfile,
                site = site,
                fullBodyText = doc.fullBodyText,
                aiIntel = aiQueryIntel,
                activeCountry = effectiveTargetCountry,
                crossSourceConsensus = agreeingEngineCount
            )
            (0.85 + (0.15 * mlScore.rankingMultiplier)).coerceIn(0.95, 1.12)
        } else {
            1.0
        }

        val baseRelevance = (bm25fSum * 3.2) + semanticBonus + clickAffinityBoost.coerceAtMost(2.5)
        val finalScore = baseRelevance *
            coordMult *
            navMult *
            proxMult *
            substanceMult *
            titleMetaAuthMult *
            fullPostBodyMult *
            globalVerticalAuthorityMult *
            questionFocusMult *
            authorityMult *
            intentAlignmentMult *
            verticalMult *
            geoMarketMult *
            localCountryMult *
            mlRelevanceMult *
            freshnessMult *
            consensusMult *
            entityExactMult *
            seoSpamPenaltyMult *
            queryRelevanceGateMult *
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
        val isStub = PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(site.snippet) ||
            site.snippet.contains("indexed post from ", ignoreCase = true) ||
            site.snippet.contains("indexed page from ", ignoreCase = true)
        val isLiveCrawled = site.tags.any {
            it.equals("Live Crawled", ignoreCase = true) || it.equals("Meta Verified", ignoreCase = true)
        }
        val isCrawledSitemapPost = site.tags.any { it.equals("Sitemap Post", ignoreCase = true) } && isLiveCrawled
        val isDirectoryStub = site.id.startsWith("master_dir_") ||
            site.id.startsWith("cat_auth_") ||
            site.sourceNode.contains("Master Directory", ignoreCase = true) ||
            site.sourceNode.contains("Category Authority", ignoreCase = true)
        val path = site.url.substringAfter("://").substringAfter("/", "").substringBefore("?").trim('/')

        if (isStub || (isDirectoryStub && !isNavigationalMatch)) {
            mult *= if (isDirectoryStub && !isNavigationalMatch) 0.34 else 0.52
        } else {
            if (site.snippet.length >= 120) mult *= 1.12
            if (isLiveCrawled) mult *= 1.18
            if (isCrawledSitemapPost) mult *= 1.08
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
            !PivaLiveWebSearchCrawler.isBoilerplateOrStubSnippet(cleanDesc) &&
            !cleanDesc.contains("indexed post from ", ignoreCase = true) &&
            !cleanDesc.contains("indexed page from ", ignoreCase = true)

        // Dual-field coherence: both <title> AND <meta name="description"> directly confirm the query
        if (queryTokenCount > 0 && titleMatchedTerms > 0 && metaDescMatchedTerms > 0) {
            val titleRatio = (titleMatchedTerms.toDouble() / queryTokenCount.toDouble()).coerceIn(0.0, 1.0)
            val descRatio = (metaDescMatchedTerms.toDouble() / queryTokenCount.toDouble()).coerceIn(0.0, 1.0)
            mult *= (1.08 + (titleRatio * 0.09) + (descRatio * 0.09)).coerceAtMost(1.26)
        }

        if (hasCleanTitle && hasCleanMetaDesc) {
            mult *= 1.07
            if (site.tags.any { it.equals("Meta Verified", ignoreCase = true) || it.equals("Live Crawled", ignoreCase = true) } &&
                (titleMatchedTerms > 0 || metaDescMatchedTerms > 0)
            ) {
                mult *= 1.10
            }
        } else if (!hasCleanTitle || cleanDesc.length < 36) {
            mult *= 0.84
        }

        return mult.coerceIn(0.78, 1.42)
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
        queryUnderstanding: PivaQueryUnderstandingResult,
        publishedHint: String?,
        title: String,
        snippet: String
    ): Double {
        val freshnessPriority = queryUnderstanding.temporalRequirements.priority
        val isFreshQuery = detectedLens == PivaFocusLens.NEWS ||
            queryUnderstanding.temporalRequirements.freshnessRequired ||
            freshnessPriority == PivaFreshnessPriority.HIGH

        // CRITICAL FIX: When the user searches an evergreen entity/concept (e.g. "India", "Photosynthesis")
        // without asking for latest news or current updates, do NOT inflate recency of random today posts!
        if (!isFreshQuery && freshnessPriority == PivaFreshnessPriority.LOW) {
            return 1.0
        }

        val decayBoost = computeExponentialFreshnessBoost(publishedHint, isFreshQuery)
        if (decayBoost > 0.0) {
            val scale = when (freshnessPriority) {
                PivaFreshnessPriority.HIGH -> 0.65
                PivaFreshnessPriority.MEDIUM -> 0.25
                PivaFreshnessPriority.LOW -> 0.06
            }
            return (1.0 + decayBoost * scale).coerceIn(1.0, 1.44)
        }

        val combined = "${publishedHint.orEmpty()} $title $snippet".lowercase()
        val isRecent = combined.contains("2026") ||
            combined.contains("2025") ||
            combined.contains("hours ago") ||
            combined.contains("mins ago") ||
            combined.contains("today")
        if (!isRecent) return 1.0
        return when {
            isFreshQuery -> 1.24
            freshnessPriority == PivaFreshnessPriority.MEDIUM -> 1.06
            else -> 1.0
        }
    }

    private fun normalizeHost(domain: String): String =
        domain.trim().lowercase().removePrefix("www.").removePrefix("m.")

    private val SOCIAL_PROFILE_HOSTS = setOf(
        "x.com", "twitter.com", "facebook.com", "instagram.com",
        "youtube.com", "linkedin.com", "reddit.com", "tiktok.com", "threads.net",
        "bsky.app", "mastodon.social", "lemmy.world", "pinterest.com",
        "tumblr.com", "twitch.tv", "quora.com", "substack.com", "medium.com",
        "snapchat.com", "t.me", "discord.com", "vk.com", "weibo.com"
    )

    private fun isSocialSite(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        return SOCIAL_PROFILE_HOSTS.any { h == it || h.endsWith(".$it") } ||
            site.tags.any {
                it.equals("Social Page", true) ||
                    it.equals("Official Social", true) ||
                    it.equals("Social Post", true) ||
                    it.equals("Live Social Post", true) ||
                    it.equals("Social Hub", true)
            } ||
            site.sourceNode.contains("Official Social", ignoreCase = true) ||
            site.sourceNode.contains("Social Media Graph", ignoreCase = true) ||
            site.sourceNode.contains("Social Live", ignoreCase = true)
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
            site.sourceNode.contains("Global Live Wire", ignoreCase = true) ||
            site.tags.any { it.contains("News", ignoreCase = true) || it.equals("Global Wire", true) } ||
            catId in 421..490 ||
            catId in 611..618
    }

    private fun isLatestPostSite(site: WebsiteSearchResult): Boolean {
        val hint = site.publishedHint.orEmpty().lowercase()
        val src = site.sourceNode.lowercase()
        val path = site.url.substringAfter("://").substringAfter("/", "").lowercase()
        return hint.contains("today") ||
            hint.contains("hour") ||
            hint.contains("min") ||
            hint.contains("yesterday") ||
            hint.contains("just now") ||
            hint.contains("2026") ||
            hint.contains("2025") ||
            src.contains("live post") ||
            src.contains("today's post") ||
            src.contains("rss post") ||
            src.contains("sitemap post") ||
            src.contains("blog post") ||
            src.contains("24/7") ||
            site.tags.any {
                it.equals("Live Post", true) ||
                    it.equals("Today's Post", true) ||
                    it.equals("Latest Post", true) ||
                    it.equals("Recent Post", true) ||
                    it.equals("Fresh Post", true) ||
                    it.equals("Blog Post", true)
            } ||
            path.contains("/2026/") ||
            path.contains("/2025/")
    }

    /**
     * Detects query-related deep articles, guides, tutorials, reports, or Firecrawl-scraped posts
     * (distinct from homepages, social profiles, and breaking news wires).
     */
    private fun isRelatedPostForQuery(site: WebsiteSearchResult): Boolean {
        if (isSocialSite(site) || isLatestNewsSite(site) || isGovPortalSite(site)) return false
        if (isFirecrawlRankedSite(site)) return true
        val path = site.url.substringAfter("://").substringAfter("/", "").trim('/').lowercase()
        val hasPostPath = path.contains("post") ||
            path.contains("blog") ||
            path.contains("article") ||
            path.contains("guide") ||
            path.contains("tutorial") ||
            path.contains("report") ||
            path.contains("publications") ||
            path.contains("docs/") ||
            path.contains("learn/") ||
            path.contains("how-to") ||
            path.length >= 16
        return hasPostPath || site.tags.any {
            it.contains("Post", true) || it.contains("Article", true) || it.contains("Guide", true) || it.contains("Report", true)
        }
    }

    /**
     * Detects whether a website result was live-verified and full-content-scraped by Firecrawl.
     */
    fun isFirecrawlRankedSite(site: WebsiteSearchResult): Boolean {
        if (site.tags.any { it.equals("Firecrawl-Ranked", true) || it.equals("Firecrawl Live", true) }) {
            return true
        }
        if (site.score.matchedEngines.any { it.equals("Firecrawl", true) }) {
            return true
        }
        val cached = com.example.data.remote.PivaFirecrawlEngine.getCachedScrape(site.url)
        return cached != null && cached.success && (cached.markdown.length >= 90 || cached.metadata.description.length >= 30)
    }

    private val DEMOTED_BIBLIOGRAPHIC_HOSTS = setOf(
        "doaj.org", "doj.org", "crossref.org", "orcid.org"
    )

    private val DEMOTED_PREPRINT_ARCHIVE_HOSTS = setOf(
        "arxiv.org", "export.arxiv.org", "biorxiv.org", "medrxiv.org",
        "ssrn.com", "openalex.org", "semanticscholar.org", "researchgate.net"
    )

    private val ENCYCLOPEDIA_REFERENCE_HOSTS = listOf(
        "en.wikipedia.org", "wikipedia.org", "britannica.com",
        "simple.wikipedia.org", "encyclopedia.com", "plato.stanford.edu",
        "worldhistory.org", "newworldencyclopedia.org", "oxfordreference.com"
    )

    private val FINANCE_LEADER_HOSTS = listOf(
        "investopedia.com", "investing.com", "reuters.com", "bloomberg.com",
        "finance.yahoo.com", "imf.org", "worldbank.org", "morningstar.com",
        "nerdwallet.com", "cnbc.com", "ft.com", "wsj.com", "marketwatch.com",
        "sec.gov", "federalreserve.gov", "moneycontrol.com", "sharesansar.com",
        "merolagani.com", "nrb.org.np", "rbi.org.in", "bankofengland.co.uk"
    )

    private val HEALTH_LEADER_HOSTS = listOf(
        "mayoclinic.org", "who.int", "cdc.gov", "medlineplus.gov", "nhs.uk",
        "nih.gov", "clevelandclinic.org", "webmd.com", "health.harvard.edu",
        "hopkinsmedicine.org", "ncbi.nlm.nih.gov"
    )

    private val CODING_LEADER_HOSTS = listOf(
        "developer.mozilla.org", "w3schools.com", "geeksforgeeks.org",
        "docs.python.org", "kotlinlang.org", "developer.android.com",
        "react.dev", "typescriptlang.org", "rust-lang.org", "go.dev",
        "stackoverflow.com", "github.com", "freecodecamp.org",
        "learn.microsoft.com", "docs.oracle.com"
    )

    private val SCIENCE_EDU_LEADER_HOSTS = listOf(
        "nasa.gov", "nature.com", "science.org", "nationalgeographic.com",
        "khanacademy.org", "mit.edu", "stanford.edu", "harvard.edu",
        "unesco.org", "esa.int", "noaa.gov", "law.cornell.edu", "smithsonianmag.com"
    )

    private fun isDemotedBibliographicNoise(site: WebsiteSearchResult, rawQuery: String): Boolean {
        val h = normalizeHost(site.domain)
        val qLower = rawQuery.lowercase()
        val matched = DEMOTED_BIBLIOGRAPHIC_HOSTS.firstOrNull { h == it || h.endsWith(".$it") } ?: return false
        val token = matched.substringBefore(".")
        return !qLower.contains(token)
    }

    private fun isAcademicPreprintArchive(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        return DEMOTED_PREPRINT_ARCHIVE_HOSTS.any { h == it || h.endsWith(".$it") }
    }

    private fun isExplicitAcademicPaperQuery(rawQuery: String): Boolean {
        val q = rawQuery.trim().lowercase()
        val tokens = q.split(Regex("[^a-z0-9:!.]+")).filter { it.isNotBlank() }.toSet()
        val explicitTokens = setOf(
            "arxiv", "!arxiv", "!scholar", "preprint", "preprints", "doi",
            "thesis", "dissertation", "biorxiv", "medrxiv", "pubmed", "ssrn", "openalex"
        )
        return tokens.any { it in explicitTokens } ||
            q.contains("site:arxiv.org") ||
            q.contains("research paper") ||
            q.contains("academic paper") ||
            q.contains("peer reviewed") ||
            q.contains("journal article")
    }

    private fun isWikipediaSite(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        return h == "wikipedia.org" || h.endsWith(".wikipedia.org")
    }

    private fun isBritannicaSite(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        return h == "britannica.com" || h.endsWith(".britannica.com")
    }

    private fun isEncyclopediaReferenceSite(site: WebsiteSearchResult): Boolean {
        val h = normalizeHost(site.domain)
        return ENCYCLOPEDIA_REFERENCE_HOSTS.any { h == it || h.endsWith(".$it") } ||
            site.tags.any { it.equals("Encyclopedia", ignoreCase = true) }
    }

    private fun hostPriorityIndex(site: WebsiteSearchResult, orderedHosts: List<String>): Int {
        val h = normalizeHost(site.domain)
        return orderedHosts.indexOfFirst { h == it || h.endsWith(".$it") }
    }

    private fun isExplicitSocialBrandQuery(rawQuery: String): Boolean {
        val lower = rawQuery.trim().lowercase()
        val compact = lower.replace(Regex("[^a-z0-9]+"), "")
        val socialBrands = setOf(
            "youtube", "facebook", "instagram", "reddit", "twitter", "xcom",
            "linkedin", "tiktok", "pinterest", "twitch", "snapchat", "discord",
            "bluesky", "bsky", "threads", "mastodon", "quora", "medium", "substack"
        )
        if (compact in socialBrands) return true
        val tokens = lower.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
        val explicitSocialKeywords = setOf(
            "reddit", "bluesky", "bsky", "mastodon", "tweets", "subreddit", "threads"
        )
        return tokens.any { it in explicitSocialKeywords } ||
            lower.contains("social post") ||
            lower.contains("social media")
    }

    private fun isCompanyOrBrandOfficialWebsite(
        site: WebsiteSearchResult,
        rawQuery: String
    ): Boolean {
        if (isSocialSite(site) || isWikipediaSite(site) || isBritannicaSite(site) ||
            isLatestNewsSite(site) || isGovPortalSite(site)
        ) {
            return false
        }
        val h = normalizeHost(site.domain)
        if (h.isBlank() || DEMOTED_BIBLIOGRAPHIC_HOSTS.any { h == it || h.endsWith(".$it") }) return false
        val sld = h.substringBefore(".").replace("-", "")
        if (sld.length < 3) return false

        // Countries & places are General Information (Wikipedia #1 -> Britannica #2), not companies
        val trimmedQuery = rawQuery.trim()
        if (PivaWorldCountriesEngine.ALL_COUNTRIES.any { it.name.equals(trimmedQuery, ignoreCase = true) }) {
            return false
        }

        val cleanQuery = rawQuery.trim().lowercase()
            .replace(Regex("""\b(official|website|site|homepage|company|inc|corp|ltd|llc|login|app)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val queryWords = cleanQuery.split(" ").filter { it.length >= 2 }
        if (queryWords.isEmpty() || queryWords.size > 4) return false

        // Reject general question/informational phrasing so "what is apple" or "how does solar work" stays General Info
        val firstWord = queryWords.first()
        if (firstWord in setOf("what", "why", "how", "when", "where", "who", "define", "meaning", "explain", "best", "top")) {
            return false
        }

        val compactQuery = queryWords.joinToString("").replace(Regex("[^a-z0-9]"), "")
        val exactDomainMatch = sld == compactQuery ||
            (queryWords.size == 1 && sld == queryWords[0].replace(Regex("[^a-z0-9]"), "")) ||
            (compactQuery.length >= 5 && sld.startsWith(compactQuery) && sld.length <= compactQuery.length + 4)

        if (!exactDomainMatch) return false

        // Prefer root/homepage or official product/about paths over deep blog posts
        val path = site.url.substringAfter("://").substringAfter("/", "").trim('/')
        val isRootOrOfficial = path.isEmpty() || path.count { it == '/' } <= 1 ||
            site.tags.any { it.equals("Official", true) || it.equals("Official Site", true) } ||
            site.sourceNode.contains("Official", ignoreCase = true)
        return isRootOrOfficial
    }

    /**
     * Enforces intent- and category-aware High-Domain-Authority search ranking:
     *  - Demotes `doaj.org` / `doj.org` bibliographic stubs to the VERY LAST position (unless explicitly searched).
     *  - Never puts Social Media pages in Position 1 (unless the user literally searched that social brand).
     *  - Company / Brand query: Official Website (#1) -> Wikipedia (#2) -> Britannica (#3) -> Related/Latest -> Social.
     *  - Category queries (Finance, Health, Coding, Science/Edu): Category DA Leader (#1, e.g. Investopedia/Investing,
     *    Mayo Clinic/WHO, MDN/W3Schools/Official Docs) -> Wikipedia (#2) -> Britannica / 2nd Category DA (#3) -> Related
     *    Articles & Websites -> Social.
     *  - General Information query: Wikipedia (#1) -> Britannica (#2) -> Related Official / High-DA Website (#3) ->
     *    Related Posts (#4-5) -> Related Websites (#6-7) -> Latest Posts (#8-10) -> Social Pages (#11+) -> Demoted last.
     */
    fun applyStructuredTierOrdering(
        rawQuery: String,
        rankedWebsites: List<WebsiteSearchResult>
    ): List<WebsiteSearchResult> {
        if (rankedWebsites.isEmpty()) return emptyList()

        // 0. Always partition out `doaj.org` / `doj.org` noise to the VERY LAST positions,
        //    AND partition out `arxiv.org` / preprint archive floods off Page 1 unless the user explicitly asked for academic papers.
        val demotedLast = rankedWebsites.filter { isDemotedBibliographicNoise(it, rawQuery) }
        val nonBibliographic = if (demotedLast.isNotEmpty()) {
            rankedWebsites.filterNot { isDemotedBibliographicNoise(it, rawQuery) }
        } else {
            rankedWebsites
        }
        val explicitAcademicQuery = isExplicitAcademicPaperQuery(rawQuery)
        val deferredPreprints: List<WebsiteSearchResult>
        val activePool: List<WebsiteSearchResult>
        if (!explicitAcademicQuery) {
            val preprintSeenDomains = HashSet<String>()
            deferredPreprints = nonBibliographic
                .filter { isAcademicPreprintArchive(it) }
                .filter { preprintSeenDomains.add(extractRegistrableRootDomain(normalizeHost(it.domain))) }
            activePool = nonBibliographic.filterNot { isAcademicPreprintArchive(it) }
        } else {
            deferredPreprints = emptyList()
            activePool = nonBibliographic
        }

        if (activePool.size <= 2) {
            return (activePool + deferredPreprints + demotedLast).mapIndexed { idx, s ->
                s.copy(score = s.score.copy(rankPosition = idx + 1))
            }
        }

        val understanding = PivaQueryUnderstandingEngine.understandQuery(rawQuery)
        val ordered = ArrayList<WebsiteSearchResult>(rankedWebsites.size)
        val page2Spillover = ArrayList<WebsiteSearchResult>()
        val usedUrls = HashSet<String>(rankedWebsites.size * 2)
        val usedTopTierDomains = HashSet<String>()
        val page1RootDomainCounts = HashMap<String, Int>()

        fun tryAdd(
            site: WebsiteSearchResult,
            enforceUniqueTopDomain: Boolean = false,
            enforcePage1DomainCap: Boolean = true
        ): Boolean {
            val key = SearchRepository.canonicalizeUrlKey(site.url)
            if (key in usedUrls) return false
            val host = normalizeHost(site.domain)
            val rootDom = extractRegistrableRootDomain(host).ifBlank { host }
            if (enforceUniqueTopDomain && host.isNotBlank() && host in usedTopTierDomains) return false
            if (enforcePage1DomainCap && ordered.size < 10 && rootDom.isNotBlank()) {
                val maxOnPage1 = if (isAcademicPreprintArchive(site)) 1 else 2
                val currentCount = page1RootDomainCounts[rootDom] ?: 0
                if (currentCount >= maxOnPage1) {
                    page2Spillover.add(site)
                    return false
                }
            }
            usedUrls.add(key)
            if (enforceUniqueTopDomain && host.isNotBlank()) usedTopTierDomains.add(host)
            if (ordered.size < 10 && rootDom.isNotBlank()) {
                page1RootDomainCounts[rootDom] = (page1RootDomainCounts[rootDom] ?: 0) + 1
            }
            ordered.add(site)
            return true
        }

        val nlpForTier = PivaNlpIntentAndGeoEngine.analyzeQuery(rawQuery)
        val isCodingQuery = nlpForTier.vertical == PivaNlpVertical.CODING_TUTORIAL
        val isFinanceQuery = nlpForTier.vertical == PivaNlpVertical.FINANCE_INVESTING
        val isHealthQuery = nlpForTier.vertical == PivaNlpVertical.HEALTH_MEDICAL
        val isScienceEduQuery = nlpForTier.vertical == PivaNlpVertical.SCIENCE_SPACE ||
            nlpForTier.vertical == PivaNlpVertical.EDUCATION_LEARNING ||
            nlpForTier.vertical == PivaNlpVertical.LAW_LEGAL
        val isNewsPrimary = understanding.contentFilters.preferNewsInPrimary ||
            understanding.primaryIntention == PivaSearchIntention.LATEST_NEWS ||
            understanding.primaryIntention == PivaSearchIntention.REAL_TIME_LIVE
        val isExplicitSocialBrand = isExplicitSocialBrandQuery(rawQuery)
        val isSocialPrimary = (understanding.contentFilters.preferSocialInPrimary ||
            understanding.primaryIntention == PivaSearchIntention.SOCIAL_MEDIA) && isExplicitSocialBrand

        val brandOfficialCandidate = if (!isNewsPrimary && !isSocialPrimary) {
            activePool.firstOrNull { isCompanyOrBrandOfficialWebsite(it, rawQuery) }
        } else null
        val isCompanyBrandQuery = brandOfficialCandidate != null &&
            !isCodingQuery && !isFinanceQuery && !isHealthQuery

        fun appendRelatedThenLatestThenSocial() {
            // Related Posts for the user query (Firecrawl full-content posts first, then deep query posts)
            var relatedPostsAdded = 0
            for (site in activePool) {
                if (relatedPostsAdded >= 2) break
                if (isFirecrawlRankedSite(site) && !isSocialSite(site) && !isLatestNewsSite(site) && !isLatestPostSite(site)) {
                    if (tryAdd(site, enforceUniqueTopDomain = true)) relatedPostsAdded++
                }
            }
            for (site in activePool) {
                if (relatedPostsAdded >= 2) break
                if (isRelatedPostForQuery(site) && !isLatestPostSite(site)) {
                    if (tryAdd(site, enforceUniqueTopDomain = true)) relatedPostsAdded++
                }
            }

            // Related Websites & Official Portals (including verified .gov portals)
            val tier3TargetSize = (ordered.size + 2).coerceAtMost(7)
            if (ordered.none { isGovPortalSite(it) }) {
                activePool.firstOrNull { isGovPortalSite(it) }?.let { tryAdd(it) }
            }
            for (site in activePool) {
                if (ordered.size >= tier3TargetSize) break
                if (!isSocialSite(site) && !isLatestNewsSite(site) && !isLatestPostSite(site)) {
                    tryAdd(site, enforceUniqueTopDomain = true)
                }
            }

            // ALL Latest Posts related to the query (non-news fresh blog/sitemap/RSS/2025-2026 posts first, then latest news)
            var nonNewsLatestPostsAdded = 0
            for (site in activePool) {
                if (nonNewsLatestPostsAdded >= 3) break
                if (!isSocialSite(site) && !isGovPortalSite(site) && !isLatestNewsSite(site) && isLatestPostSite(site)) {
                    if (tryAdd(site)) nonNewsLatestPostsAdded++
                }
            }
            var latestNewsAdded = 0
            for (site in activePool) {
                if (latestNewsAdded >= 2) break
                if (!isSocialSite(site) && !isGovPortalSite(site) && isLatestNewsSite(site)) {
                    if (tryAdd(site)) latestNewsAdded++
                }
            }

            // Non-social remaining high-value websites BEFORE social profiles so social never crowds top slots
            for (site in activePool) {
                if (!isSocialSite(site)) tryAdd(site)
            }

            // Social Media Pages (Facebook, YouTube, X, Reddit, Instagram, LinkedIn) cleanly placed after websites
            for (site in activePool) {
                if (isSocialSite(site)) tryAdd(site)
            }
        }

        when {
            isSocialPrimary -> {
                // Only when user literally searched a social platform brand name (e.g. "YouTube", "Facebook")
                for (site in activePool) {
                    if (ordered.size >= 3) break
                    if (isSocialSite(site)) tryAdd(site, enforceUniqueTopDomain = true)
                }
                activePool.firstOrNull { isWikipediaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                activePool.firstOrNull { isBritannicaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                for (site in activePool) tryAdd(site)
            }

            isNewsPrimary -> {
                for (site in activePool) {
                    if (ordered.size >= 6) break
                    if (!isSocialSite(site) && (isLatestNewsSite(site) || isLatestPostSite(site))) {
                        tryAdd(site)
                    }
                }
                activePool.firstOrNull { isGovPortalSite(it) }?.let { tryAdd(it) }
                for (site in activePool) {
                    if (!isSocialSite(site)) tryAdd(site)
                }
                for (site in activePool) tryAdd(site)
            }

            isCompanyBrandQuery -> {
                // COMPANY / BRAND NAME ORDER:
                // Pos 1: Official Company Website
                // Pos 2: Wikipedia
                // Pos 3: Britannica (or secondary high-DA authoritative profile)
                brandOfficialCandidate?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                activePool.firstOrNull { isWikipediaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                activePool.firstOrNull { isBritannicaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                if (ordered.size < 3) {
                    for (site in activePool) {
                        if (ordered.size >= 3) break
                        if (!isSocialSite(site) && !isLatestNewsSite(site) && !isLatestPostSite(site) &&
                            computeDomainAuthorityScore(site.domain, site.tags, site.sourceNode) >= 84
                        ) {
                            tryAdd(site, enforceUniqueTopDomain = true)
                        }
                    }
                }
                appendRelatedThenLatestThenSocial()
            }

            isFinanceQuery || isHealthQuery || isCodingQuery || isScienceEduQuery -> {
                // CATEGORY HIGH-DA ORDER:
                // - Finance / Health / Coding: Category DA Leader (#1, e.g. Investopedia/Mayo Clinic/MDN) -> Wikipedia (#2) -> Britannica or 2nd Leader (#3)
                // - Science / Education / Law: Wikipedia (#1) -> Britannica (#2) -> Science/Edu Leader (NASA/Nature/Khan Academy, #3)
                //   (never flooded by 5 arXiv preprints!)
                val leaderHosts = when {
                    isFinanceQuery -> FINANCE_LEADER_HOSTS
                    isHealthQuery -> HEALTH_LEADER_HOSTS
                    isCodingQuery -> CODING_LEADER_HOSTS
                    else -> SCIENCE_EDU_LEADER_HOSTS
                }
                val categoryLeaders = activePool
                    .filter { !isSocialSite(it) && !isWikipediaSite(it) && !isBritannicaSite(it) && hostPriorityIndex(it, leaderHosts) >= 0 }
                    .sortedWith(
                        compareBy<WebsiteSearchResult> { hostPriorityIndex(it, leaderHosts) }
                            .thenByDescending { it.score.totalScore }
                    )

                if (isScienceEduQuery && !isFinanceQuery && !isHealthQuery && !isCodingQuery) {
                    // Encyclopedia-first for general science & education topics: Wikipedia #1 -> Britannica #2 -> NASA/Nature/Khan #3
                    activePool.firstOrNull { isWikipediaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                    activePool.firstOrNull { isBritannicaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                    categoryLeaders.firstOrNull()?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                } else {
                    // Pos 1: Best Category-Leader High-DA Site
                    categoryLeaders.firstOrNull()?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                    // Pos 2: Wikipedia
                    activePool.firstOrNull { isWikipediaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                    // Pos 3: Britannica (preferred encyclopedia companion) or 2nd Category Leader
                    val britannicaCandidate = activePool.firstOrNull { isBritannicaSite(it) }
                    val secondLeader = categoryLeaders.drop(1).firstOrNull()
                    if (britannicaCandidate != null) {
                        tryAdd(britannicaCandidate, enforceUniqueTopDomain = true)
                    } else if (secondLeader != null) {
                        tryAdd(secondLeader, enforceUniqueTopDomain = true)
                    }
                }
                // Fill up to 3 top slots with High-DA non-social category/encyclopedia sites if needed
                if (ordered.size < 3) {
                    for (site in activePool) {
                        if (ordered.size >= 3) break
                        if (!isSocialSite(site) && !isLatestNewsSite(site) && !isLatestPostSite(site) &&
                            (isEncyclopediaReferenceSite(site) ||
                                computeDomainAuthorityScore(site.domain, site.tags, site.sourceNode) >= 84)
                        ) {
                            tryAdd(site, enforceUniqueTopDomain = true)
                        }
                    }
                }
                appendRelatedThenLatestThenSocial()
            }

            else -> {
                // GENERAL INFORMATION ORDER:
                // Pos 1: Wikipedia (if available)
                // Pos 2: Britannica (if available)
                // Pos 3: Related Encyclopedia / Official / High-DA (DA >= 84) Website
                // Pos 4–5: Related Posts (Firecrawl full-content & title/meta-enriched posts)
                // Pos 6–7: Related Websites & Official Portals
                // Pos 8–10: ALL Latest Posts (non-news fresh blog/sitemap/RSS/2025-2026 posts first, then latest news)
                // Pos 11+: Related Social Media Pages -> Page-2 domain spillover -> Deferred preprints (max 1/domain) -> doaj.org last
                activePool.firstOrNull { isWikipediaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                activePool.firstOrNull { isBritannicaSite(it) }?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                if (ordered.size < 3) {
                    activePool.firstOrNull { isEncyclopediaReferenceSite(it) && !isWikipediaSite(it) && !isBritannicaSite(it) }
                        ?.let { tryAdd(it, enforceUniqueTopDomain = true) }
                }

                val highDaWebsites = activePool.filter { site ->
                    !isSocialSite(site) &&
                        !isLatestNewsSite(site) &&
                        !isLatestPostSite(site) &&
                        !isFirecrawlRankedSite(site) &&
                        computeDomainAuthorityScore(site.domain, site.tags, site.sourceNode) >= 84
                }
                // Fill remaining Tier 1 slots (up to 3) with distinct non-gov High-DA websites, official sites, then .gov
                for (site in highDaWebsites.filterNot { isGovPortalSite(it) }) {
                    if (ordered.size >= 3) break
                    tryAdd(site, enforceUniqueTopDomain = true)
                }
                if (ordered.size < 3) {
                    for (site in activePool) {
                        if (ordered.size >= 3) break
                        if (!isSocialSite(site) &&
                            !isLatestNewsSite(site) &&
                            !isLatestPostSite(site) &&
                            !isGovPortalSite(site) &&
                            !isFirecrawlRankedSite(site) &&
                            (site.tags.any { it.equals("Official", true) || it.equals("Encyclopedia", true) } ||
                                site.sourceNode.contains("Official Site", ignoreCase = true))
                        ) {
                            tryAdd(site, enforceUniqueTopDomain = true)
                        }
                    }
                }
                if (ordered.size < 3) {
                    for (site in highDaWebsites) {
                        if (ordered.size >= 3) break
                        tryAdd(site, enforceUniqueTopDomain = true)
                    }
                }

                appendRelatedThenLatestThenSocial()
            }
        }

        // Append Page-2 spillover (additional articles from already-represented domains) after Page 1,
        // while still capping preprint archives (arxiv.org, etc.) to max 1 unless user explicitly searched site:arxiv.org
        val allowMultiArxiv = rawQuery.contains("site:arxiv.org", ignoreCase = true)
        for (site in page2Spillover) {
            if (!allowMultiArxiv && isAcademicPreprintArchive(site)) continue
            tryAdd(site, enforcePage1DomainCap = false)
        }

        // Append at most 1 deferred preprint (e.g. arxiv.org) AFTER authoritative sites & related posts when not explicitly requested
        for (site in deferredPreprints) {
            tryAdd(site, enforcePage1DomainCap = false)
        }

        // Finally append any demoted `doaj.org` / `doj.org` entries at the VERY LAST positions
        for (site in demotedLast) {
            tryAdd(site, enforcePage1DomainCap = false)
        }

        return ordered.mapIndexed { idx, site ->
            site.copy(score = site.score.copy(rankPosition = idx + 1))
        }
    }
}
