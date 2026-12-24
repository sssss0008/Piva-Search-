package com.example

import com.example.data.Bm25RankingEngine
import com.example.data.CandidateDoc
import com.example.data.ContentType
import com.example.data.ModalityMeta
import com.example.data.PivaFocusLens
import com.example.data.PivaRanker
import com.example.data.PivaSearchQuery
import com.example.data.PivaSearchRankerV6
import com.example.data.QueryIntent
import com.example.data.VerificationStatus
import com.example.data.WebsiteSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PivaRankerEngineTest {

    private val fixedNowMs = 1_770_000_000_000L

    @Test
    fun classifyIntent_routesAllSevenIntentsAccurately() {
        assertEquals(QueryIntent.SPORTS_LIVE, PivaRanker.classifyIntent("Real Madrid vs Barcelona live score"))
        assertEquals(QueryIntent.SPORTS_LIVE, PivaRanker.classifyIntent("IPL standings fixture"))
        assertEquals(QueryIntent.FINANCE_MARKET, PivaRanker.classifyIntent("NEPSE stock price market cap"))
        assertEquals(QueryIntent.FINANCE_MARKET, PivaRanker.classifyIntent("XAUUSD gold forex price"))
        assertEquals(QueryIntent.VISUAL_MEDIA, PivaRanker.classifyIntent("Mount Everest wallpaper photo"))
        assertEquals(QueryIntent.VISUAL_MEDIA, PivaRanker.classifyIntent("acoustic guitar highlights clip watch"))
        assertEquals(QueryIntent.EDUCATION_GUIDE, PivaRanker.classifyIntent("how to learn Kotlin coroutines tutorial"))
        assertEquals(QueryIntent.BREAKING_NEWS, PivaRanker.classifyIntent("Federal Reserve breaking news announced today"))
        assertEquals(QueryIntent.ENTITY_LOOKUP, PivaRanker.classifyIntent("Albert Einstein"))
        assertEquals(QueryIntent.ENTITY_LOOKUP, PivaRanker.classifyIntent("Mozilla Firefox"))
        assertEquals(QueryIntent.GENERAL_WEB, PivaRanker.classifyIntent("best ergonomic keyboards for long writing sessions"))
    }

    @Test
    fun trustBiasedPageRank_convergesAndPrioritizesTrustedLinkedAuthorities() {
        val nodes = listOf("sec", "wiki", "reuters", "blog_a", "spam_node")
        val outLinks = mapOf(
            "blog_a" to listOf("sec", "wiki"),
            "reuters" to listOf("sec"),
            "wiki" to listOf("sec"),
            "sec" to listOf("wiki"),
            "spam_node" to emptyList() // dangling node redistributes to trust seeds
        )
        val trustSeeds = mapOf(
            "sec" to 1.0,
            "wiki" to 0.9,
            "reuters" to 0.85,
            "blog_a" to 0.2,
            "spam_node" to 0.01
        )

        val pr = PivaRanker.computeTrustBiasedPageRank(nodes, outLinks, trustSeeds, damping = 0.85, iterations = 20)
        assertEquals(5, pr.size)
        assertEquals(1.0, pr.values.maxOrNull() ?: 0.0, 1e-6)
        assertTrue("Highest-trust linked authority 'sec' must lead PageRank", (pr["sec"] ?: 0.0) > (pr["blog_a"] ?: 0.0))
        assertTrue("Trusted encyclopedia 'wiki' must beat low-trust 'spam_node'", (pr["wiki"] ?: 0.0) > (pr["spam_node"] ?: 0.0) * 5.0)
    }

    @Test
    fun rrfAndFreshness_matchExactMathematicalFormulas() {
        val rrfTop1Both = PivaRanker.rrfScore(bm25Rank = 1, vectorRank = 1, k = 60.0)
        assertEquals(((1.0 / 61.0) + (1.0 / 61.0)) * 60.0, rrfTop1Both, 1e-6)

        val rrfLexOnly = PivaRanker.rrfScore(bm25Rank = 10, vectorRank = null, k = 60.0)
        assertEquals((1.0 / 70.0) * 60.0, rrfLexOnly, 1e-6)

        val sixHoursAgo = fixedNowMs - (6L * 3_600_000L)
        val socialDoc = CandidateDoc(
            id = "soc1", url = "https://x.com/u/1", domain = "x.com",
            contentType = ContentType.SOCIAL, title = "Update", snippet = "Breaking",
            publishedAtMs = sixHoursAgo, authority = 0.6, corroboration = 0.7,
            spamRisk = 0.0, engagement = 0.7, entityMatch = 0.8
        )
        assertEquals(0.5, PivaRanker.freshnessScore(socialDoc, fixedNowMs, QueryIntent.GENERAL_WEB), 1e-6)

        val eduDocOld = CandidateDoc(
            id = "edu1", url = "https://mit.edu/course", domain = "mit.edu",
            contentType = ContentType.WEB, title = "Algorithms Guide", snippet = "Course",
            publishedAtMs = fixedNowMs - (720L * 3_600_000L), // 30 days old
            authority = 0.95, corroboration = 0.9, spamRisk = 0.0, engagement = 0.8, entityMatch = 0.9,
            modalityMeta = ModalityMeta(isEvergreenEdu = true)
        )
        assertTrue(
            "Evergreen edu should retain high freshness (>0.85) at 30 days due to 4320h half-life",
            PivaRanker.freshnessScore(eduDocOld, fixedNowMs, QueryIntent.EDUCATION_GUIDE) > 0.85
        )
        assertTrue(
            "Breaking news must clamp half-life to 6h for stale docs",
            PivaRanker.freshnessScore(eduDocOld, fixedNowMs, QueryIntent.BREAKING_NEWS) < 0.001
        )
    }

    @Test
    fun highVerificationGate_blocksUnverifiedSocialAndSpamOnHighStakesIntents() {
        val unverifiedSocial = CandidateDoc(
            id = "rumor_x", url = "https://x.com/anon/999", domain = "x.com",
            contentType = ContentType.SOCIAL, title = "Secret NEPSE crash tomorrow!",
            snippet = "Unverified rumor thread", publishedAtMs = fixedNowMs - 1_000_000L,
            bm25Rank = 1, vectorRank = 1,
            authority = 0.3, corroboration = 0.20, spamRisk = 0.1, engagement = 0.9, entityMatch = 0.95,
            modalityMeta = ModalityMeta(isVerifiedAuthor = false)
        )
        val highSpamDoc = CandidateDoc(
            id = "spam_1", url = "https://clickbait.xyz/stock", domain = "clickbait.xyz",
            contentType = ContentType.WEB, title = "100% GUARANTEED STOCK PROFIT",
            snippet = "Click here now", publishedAtMs = fixedNowMs - 1_000_000L,
            bm25Rank = 1, vectorRank = 1,
            authority = 0.8, corroboration = 0.8, spamRisk = 0.80, engagement = 0.9, entityMatch = 1.0
        )
        val officialFiling = CandidateDoc(
            id = "filing_1", url = "https://www.sec.gov/edgar/10k", domain = "sec.gov",
            contentType = ContentType.WEB, title = "Official 10-K Annual Revenue Filing",
            snippet = "Primary regulatory filing", publishedAtMs = fixedNowMs - 3_600_000L,
            bm25Rank = 2, vectorRank = 2,
            authority = 0.96, corroboration = 0.95, spamRisk = 0.0, engagement = 0.7, entityMatch = 0.92,
            modalityMeta = ModalityMeta(isPrimaryFiling = true, isOfficialSite = true)
        )

        assertEquals(
            VerificationStatus.BLOCKED,
            PivaRanker.evaluateVerification(unverifiedSocial, QueryIntent.FINANCE_MARKET, strictVerification = true)
        )
        assertEquals(
            VerificationStatus.BLOCKED,
            PivaRanker.evaluateVerification(highSpamDoc, QueryIntent.GENERAL_WEB, strictVerification = true)
        )
        assertEquals(
            VerificationStatus.VERIFIED,
            PivaRanker.evaluateVerification(officialFiling, QueryIntent.FINANCE_MARKET, strictVerification = true)
        )

        val ranked = PivaRanker.rankCandidates(
            candidates = listOf(unverifiedSocial, highSpamDoc, officialFiling),
            query = PivaSearchQuery(text = "company stock revenue earnings", nowMs = fixedNowMs, strictVerification = true)
        )
        assertEquals(1, ranked.size)
        assertEquals("filing_1", ranked.first().doc.id)
        assertEquals(VerificationStatus.VERIFIED, ranked.first().verificationStatus)

        // On non-high-stakes general_web, unverified social is not blocked, but receives the 0.25 unverifiedSocialPenalty
        val generalRanked = PivaRanker.rankCandidates(
            candidates = listOf(unverifiedSocial),
            query = PivaSearchQuery(text = "interesting community thoughts on retro gaming setup", nowMs = fixedNowMs, strictVerification = true)
        )
        assertEquals(1, generalRanked.size)
        assertEquals(VerificationStatus.UNVERIFIED, generalRanked.first().verificationStatus)
        assertTrue("Expected unverifiedSocialPenalty >= 0.25", generalRanked.first().breakdown.penalty >= 0.25)
    }

    @Test
    fun diversityCapAndNearDuplicateSuppression_enforceMax2PerDomainJaccardAndSimHash() {
        val candidates = listOf(
            // 3 docs from same domain (only top 2 allowed)
            CandidateDoc(
                id = "reuters_1", url = "https://reuters.com/a", domain = "reuters.com",
                contentType = ContentType.WEB, title = "Central Bank Holds Benchmark Interest Rates Steady",
                snippet = "Monetary policy statement", publishedAtMs = fixedNowMs - 3_600_000L,
                simhashHex = "a1b2c3d4e5f60000", bm25Rank = 1, vectorRank = 1,
                authority = 0.92, corroboration = 0.90, spamRisk = 0.0, engagement = 0.85, entityMatch = 0.95
            ),
            CandidateDoc(
                id = "reuters_2", url = "https://reuters.com/b", domain = "reuters.com",
                contentType = ContentType.WEB, title = "Global Bond Yields React to Inflation Outlook Report",
                snippet = "Treasury market analysis", publishedAtMs = fixedNowMs - 7_200_000L,
                simhashHex = "0f1e2d3c4b5a9999", bm25Rank = 2, vectorRank = 2,
                authority = 0.92, corroboration = 0.88, spamRisk = 0.0, engagement = 0.80, entityMatch = 0.88
            ),
            CandidateDoc(
                id = "reuters_3_capped", url = "https://reuters.com/c", domain = "reuters.com",
                contentType = ContentType.WEB, title = "Currency Markets Open Higher Across Asia Pacific",
                snippet = "FX summary", publishedAtMs = fixedNowMs - 10_800_000L,
                simhashHex = "ff00aa5511223344", bm25Rank = 3, vectorRank = 3,
                authority = 0.92, corroboration = 0.85, spamRisk = 0.0, engagement = 0.78, entityMatch = 0.82
            ),
            // Syndicated Jaccard > 0.78 duplicate from another domain
            CandidateDoc(
                id = "syndicated_jaccard", url = "https://mirrornews.org/a", domain = "mirrornews.org",
                contentType = ContentType.WEB, title = "Central Bank Holds Benchmark Interest Rates Steady Today",
                snippet = "Syndicated copy", publishedAtMs = fixedNowMs - 4_000_000L,
                simhashHex = "9999888877776666", bm25Rank = 2, vectorRank = 2,
                authority = 0.75, corroboration = 0.72, spamRisk = 0.0, engagement = 0.65, entityMatch = 0.90
            ),
            // Near-duplicate SimHash (Hamming distance = 2 <= 3 from reuters_1's a1b2c3d4e5f60000)
            CandidateDoc(
                id = "syndicated_simhash", url = "https://wirecopy.net/story", domain = "wirecopy.net",
                contentType = ContentType.WEB, title = "Completely Reworded Headline About Monetary Policy",
                snippet = "Copied body with matching SimHash", publishedAtMs = fixedNowMs - 4_500_000L,
                simhashHex = "a1b2c3d4e5f60003", bm25Rank = 2, vectorRank = 3,
                authority = 0.76, corroboration = 0.70, spamRisk = 0.0, engagement = 0.65, entityMatch = 0.85
            )
        )

        val ranked = PivaRanker.rankCandidates(
            candidates = candidates,
            query = PivaSearchQuery(
                text = "central bank interest rates news today",
                nowMs = fixedNowMs,
                limit = 10,
                maxPerDomain = 2
            )
        )

        val ids = ranked.map { it.doc.id }
        assertTrue("reuters_1 should be selected", "reuters_1" in ids)
        assertTrue("reuters_2 should be selected", "reuters_2" in ids)
        assertFalse("3rd reuters.com doc must be suppressed by maxPerDomain=2", "reuters_3_capped" in ids)
        assertFalse("Jaccard > 0.78 syndicated title must be suppressed", "syndicated_jaccard" in ids)
        assertFalse("SimHash Hamming <= 3 near-duplicate must be suppressed", "syndicated_simhash" in ids)
    }

    @Test
    fun sportsLiveAndVisualMedia_applyModalityAndIntentMultipliersWithFullExplainability() {
        val officialLeagueLive = CandidateDoc(
            id = "nba_live", url = "https://www.nba.com/game/lal-bos", domain = "nba.com",
            contentType = ContentType.SPORTS, title = "Lakers vs Celtics Live Score & Box Score",
            snippet = "Official NBA live play-by-play", publishedAtMs = fixedNowMs - 900_000L,
            bm25Rank = 2, vectorRank = 2,
            authority = 0.94, corroboration = 0.92, spamRisk = 0.0, engagement = 0.90, entityMatch = 0.98,
            modalityMeta = ModalityMeta(isOfficialLeague = true, isLiveEvent = true)
        )
        val genericBlog = CandidateDoc(
            id = "blog_sports", url = "https://hoopsblog.example.com/preview", domain = "hoopsblog.example.com",
            contentType = ContentType.WEB, title = "Lakers vs Celtics Preview Thoughts",
            snippet = "Fan predictions", publishedAtMs = fixedNowMs - 86_400_000L,
            bm25Rank = 1, vectorRank = 1,
            authority = 0.55, corroboration = 0.60, spamRisk = 0.05, engagement = 0.50, entityMatch = 0.80
        )

        val sportsRanked = PivaRanker.rankCandidates(
            candidates = listOf(genericBlog, officialLeagueLive),
            query = PivaSearchQuery(text = "Lakers vs Celtics live score NBA", nowMs = fixedNowMs)
        )
        assertEquals("nba_live", sportsRanked.first().doc.id)
        assertEquals(VerificationStatus.VERIFIED, sportsRanked.first().verificationStatus)
        assertEquals(1.45, sportsRanked.first().breakdown.intentBoost, 1e-6)
        assertTrue(sportsRanked.first().breakdown.rrf > 0.0)
        assertTrue(sportsRanked.first().breakdown.freshness > 0.9)
        assertTrue(sportsRanked.first().breakdown.modality > 0.9)
        assertTrue(sportsRanked.first().finalScore > sportsRanked.last().finalScore)
    }

    @Test
    fun pivaSearchRankerV6_populatesPivaRankerExplainabilityAndBlocksSpamEndToEnd() {
        val baseScore = Bm25RankingEngine.scoreDocument(
            rawQuery = "Federal Reserve interest rate earnings",
            title = "Federal Reserve Monetary Policy",
            snippet = "Official Federal Reserve monetary policy report",
            urlOrDomain = "https://www.federalreserve.gov/monetarypolicy"
        )
        val candidates = listOf(
            WebsiteSearchResult(
                id = "fed_official",
                title = "Federal Reserve Monetary Policy & Interest Rate Report",
                url = "https://www.federalreserve.gov/monetarypolicy/fomc.htm",
                domain = "federalreserve.gov",
                snippet = "Official primary filing and policy statement from the Federal Reserve on benchmark interest rates and economic projections.",
                sourceNode = "Live Index",
                faviconUrl = null,
                tags = listOf("Official Website", "Finance", "Meta Verified"),
                score = baseScore.copy(domainAuthority = 96.0)
            ),
            WebsiteSearchResult(
                id = "spam_scam",
                title = "100% GUARANTEED PROFIT!!! SHOCKING SECRET FREE MONEY!!!",
                url = "https://get-rich-quick-stock-signals.xyz/click-here-now",
                domain = "get-rich-quick-stock-signals.xyz",
                snippet = "You won't believe this shocking secret 100% guaranteed profit get rich quick federal reserve interest rate earnings!",
                sourceNode = "Open Web",
                faviconUrl = null,
                tags = listOf("Finance"),
                score = baseScore.copy(domainAuthority = 40.0)
            )
        )

        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "Federal Reserve interest rate stock earnings",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )

        assertTrue("Expected official Federal Reserve result to survive", ranked.any { it.id == "fed_official" })
        assertFalse("High spam-risk clickbait site must be blocked by High-Verification Gate", ranked.any { it.id == "spam_scam" })
        val top = ranked.first()
        assertEquals("fed_official", top.id)
        assertEquals(VerificationStatus.VERIFIED.wireName, top.score.verificationStatus)
        assertEquals(QueryIntent.FINANCE_MARKET.wireName, top.score.queryIntentTag)
        assertTrue("RRF score must be populated in explainability breakdown", top.score.rrfScore > 0.0)
        assertTrue("Trust composite score must be populated", top.score.trustCompositeScore > 0.5)
        assertTrue("Modality score must be populated", top.score.modalityScore > 0.5)
        assertEquals(1.35, top.score.intentBoostMultiplier, 1e-6)
    }

    @Test
    fun popularPins_startWithGoogleBingYahoo_andSearchEnginesCategoryHasAtLeast8() {
        val popularPins = com.example.data.PivaInstantAutocompleteEngine.getQuickPinsForCategory(
            category = com.example.data.QuickPinCategory.MY_PINS
        )
        assertTrue(popularPins.size >= 8)
        assertEquals("Google", popularPins[0].title)
        assertEquals("Bing", popularPins[1].title)
        assertEquals("Yahoo", popularPins[2].title)

        val enginePins = com.example.data.PivaInstantAutocompleteEngine.getQuickPinsForCategory(
            category = com.example.data.QuickPinCategory.SEARCH_ENGINES
        )
        assertTrue(enginePins.size >= 8)
        assertEquals("Google", enginePins[0].title)
        assertEquals("Bing", enginePins[1].title)
        assertEquals("Yahoo", enginePins[2].title)
    }

    @Test
    fun liveWebView_isNotBypassedByDefaultOnLaunch() {
        com.example.ui.SafeWebViewSupport.resetRendererCrashLatchForTest()
        assertFalse(com.example.ui.SafeWebViewSupport.isHeadlessEmulatorWithoutRenderNode())
        assertFalse(com.example.ui.SafeWebViewSupport.isWebViewRendererUnsafe())
    }

    @Test
    fun multiSourceSummaryNlp_prefersEncyclopedicOverviewForNepal_andRejectsCrawlStubsAndStockExchange() {
        val baseScore = Bm25RankingEngine.scoreDocument(
            rawQuery = "Nepal",
            title = "Nepal",
            snippet = "Nepal overview",
            urlOrDomain = "https://en.wikipedia.org/wiki/Nepal"
        )
        val candidates = listOf(
            WebsiteSearchResult(
                id = "nepse_stub",
                title = "Nepal Stock Exchange (NEPSE) — Live Market",
                url = "https://www.nepalstock.com.np/",
                domain = "nepalstock.com.np",
                snippet = "Live crawled page from nepalstock.com.np in Finance.",
                sourceNode = "Frontier Crawler",
                faviconUrl = null,
                tags = listOf("Finance"),
                score = baseScore.copy(totalScore = 99.0)
            ),
            WebsiteSearchResult(
                id = "nepse_real",
                title = "Nepal Stock Exchange Share Market Turnover",
                url = "https://www.sharesansar.com/nepse",
                domain = "sharesansar.com",
                snippet = "Nepal Stock Exchange daily turnover, broker holdings, and share market charts in Kathmandu.",
                sourceNode = "Live Index",
                faviconUrl = null,
                tags = listOf("Finance"),
                score = baseScore.copy(totalScore = 96.0)
            ),
            WebsiteSearchResult(
                id = "nepal_wiki",
                title = "Nepal — Wikipedia",
                url = "https://en.wikipedia.org/wiki/Nepal",
                domain = "en.wikipedia.org",
                snippet = "Nepal, officially the Federal Democratic Republic of Nepal, is a landlocked country in South Asia mainly situated in the Himalayas, with Kathmandu as its capital.",
                sourceNode = "Wikipedia",
                faviconUrl = null,
                tags = listOf("Encyclopedia"),
                score = baseScore.copy(totalScore = 90.0)
            )
        )

        val overview = com.example.data.remote.PivaLiveWebSearchCrawler.enrichOrSynthesizeKnowledgeOverview(
            coreSubject = "Nepal",
            existingOverview = null,
            rankedWebsites = candidates,
            crawledSnapshots = emptyList()
        )

        assertTrue("Overview must be generated", overview != null)
        assertTrue(
            "Overview must come from encyclopedic Nepal overview, got: ${overview!!.encyclopedicSummary}",
            overview.encyclopedicSummary.contains("Federal Democratic Republic of Nepal")
        )
        assertFalse(
            "Overview must never contain synthetic 'Live crawled page from' stub",
            overview.encyclopedicSummary.contains("Live crawled page from", ignoreCase = true)
        )
    }

    @Test
    fun diversifyAndRankImages_capsWikipediaAndBoostsHealthAuthoritySources() {
        fun img(id: String, domain: String, score: Double) = com.example.data.ImageSearchResult(
            id = id,
            title = "Heart health guide $id",
            imageUrl = "https://$domain/img/$id.jpg",
            thumbnailUrl = "https://$domain/img/$id.jpg",
            sourcePageUrl = "https://$domain/article/$id",
            domain = domain,
            width = 800,
            height = 600,
            mimeType = "image/jpeg",
            authorOrLicense = domain,
            sourceNode = domain,
            score = score
        )

        val raw = listOf(
            img("w1", "en.wikipedia.org", 98.0),
            img("w2", "en.wikipedia.org", 97.0),
            img("w3", "commons.wikimedia.org", 96.0),
            img("w4", "commons.wikimedia.org", 95.0),
            img("w5", "en.wikipedia.org", 94.0),
            img("m1", "mayoclinic.org", 88.0),
            img("c1", "cdc.gov", 87.0),
            img("n1", "nih.gov", 86.0),
            img("b1", "britannica.com", 85.0),
            img("o1", "flickr.com", 84.0),
            img("o2", "smithsonian.org", 83.0),
            img("o3", "bbc.com", 82.0)
        )

        val diversified = com.example.data.SearchRepository.diversifyAndRankImages(
            rawImages = raw,
            query = "heart disease symptoms treatment",
            maxPerDomain = 2,
            maxWikiCombined = 3
        )

        val wikiCount = diversified.count {
            it.domain.contains("wikipedia.org") || it.domain.contains("wikimedia.org")
        }
        assertTrue("Combined Wikipedia/Wikimedia images must be capped at <= 3, got $wikiCount", wikiCount <= 3)
        assertEquals("mayoclinic.org", diversified.first().domain)
        assertTrue(diversified.any { it.domain == "cdc.gov" })
        assertTrue(diversified.any { it.domain == "nih.gov" })
        assertTrue(diversified.any { it.domain == "britannica.com" })
    }
}

