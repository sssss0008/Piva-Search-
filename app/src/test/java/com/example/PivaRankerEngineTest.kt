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

    @Test
    fun browserCore_debouncesRedirectsDeAmpsAndStripsTrackingParams() {
        val bounce = "https://l.facebook.com/l.php?u=https%3A%2F%2Fwww.google.com%2Famp%2Fs%2Fexample.com%2Fnews%3Fid%3D42%26fbclid%3Dabc123%26utm_source%3Dfb"
        val res = com.example.data.PivaPageGraphAndBrowserCoreEngine.sanitizeNavigationUrl(bounce)
        assertEquals("https://example.com/news?id=42", res.cleanUrl)
        assertEquals(1, res.debouncedHops)
        assertTrue(res.deAmped)
        assertTrue(res.strippedParams.contains("fbclid"))
        assertTrue(res.strippedParams.contains("utm_source"))
    }

    @Test
    fun browserCore_farblingSeedIsDeterministicPerSiteAndDiffersAcrossSites() {
        val seedA1 = com.example.data.PivaPageGraphAndBrowserCoreEngine.computeSiteFarblingSeed("https://news.example.org/a", "salt1")
        val seedA2 = com.example.data.PivaPageGraphAndBrowserCoreEngine.computeSiteFarblingSeed("https://blog.example.org/b", "salt1")
        val seedB = com.example.data.PivaPageGraphAndBrowserCoreEngine.computeSiteFarblingSeed("https://otherdomain.com/a", "salt1")
        assertEquals("Same eTLD+1 must get identical farbling seed", seedA1, seedA2)
        assertTrue("Different sites must get distinct farbling seeds", seedA1 != seedB)

        val headers = com.example.data.PivaPageGraphAndBrowserCoreEngine.buildPrivacyHeaders()
        assertEquals("1", headers["Sec-GPC"])
        assertEquals("1", headers["DNT"])

        val js = com.example.data.PivaPageGraphAndBrowserCoreEngine.buildFarblingAndGpcScript("https://example.org")
        assertTrue(js.contains("globalPrivacyControl"))
        assertTrue(js.contains("getImageData"))
        assertTrue(js.contains("getChannelData"))
    }

    @Test
    fun browserCore_sugarCoatBuildsInertShimsForTrackerScripts() {
        val gtmShim = com.example.data.PivaPageGraphAndBrowserCoreEngine.buildTrackerShimJs("https://www.googletagmanager.com/gtag/js?id=G-123")
        assertTrue(gtmShim != null && gtmShim.contains("window.gtag"))

        val fbShim = com.example.data.PivaPageGraphAndBrowserCoreEngine.buildTrackerShimJs("https://connect.facebook.net/en_US/fbevents.js")
        assertTrue(fbShim != null && fbShim.contains("window.fbq"))
    }

    @Test
    fun pageGraphCrawl_buildsDirectedAttributionGraphAndExportsValidGraphMl() {
        val sampleHtml = """
            <html><head>
              <script src="https://example.org/app.js"></script>
              <script src="https://www.googletagmanager.com/gtag/js"></script>
              <script src="https://connect.facebook.net/en_US/fbevents.js"></script>
            </head><body>
              <iframe src="https://doubleclick.net/adframe"></iframe>
              <a href="https://en.wikipedia.org/wiki/Privacy">Wiki</a>
            </body></html>
        """.trimIndent()

        val bundle = com.example.data.PivaPageGraphAndBrowserCoreEngine.analyzeHtmlToPageGraph(
            pageUrl = "https://example.org/article",
            html = sampleHtml,
            debouncedHops = 1
        )
        assertEquals(2, bundle.thirdPartyScriptCount)
        assertTrue(bundle.blockedTrackerCount >= 3)
        assertEquals(1, bundle.iframeCount)
        assertEquals(1, bundle.outboundLinkCount)
        assertTrue(bundle.trackerDensityPenalty > 0)
        assertTrue(bundle.cleanlinessScore < 1.0)

        val graphMl = com.example.data.PivaPageGraphAndBrowserCoreEngine.exportGraphMl(bundle)
        assertTrue(graphMl.contains("<graphml xmlns=\"http://graphml.graphdrawing.org/xmlns\">"))
        assertTrue(graphMl.contains("BLOCKED_BY_SHIELD"))
        assertTrue(graphMl.contains("FARBLING_PROTECTED"))
        assertTrue(graphMl.contains("GPC_SIGNALED"))
        assertTrue(graphMl.contains("DEBOUNCED_REDIRECT"))
    }

    @Test
    fun fitMarkdownEngine_stripsPortalUpdateNoiseAndExtractsSocialsAndImages() {
        val sampleHtml = """
            <html>
              <head>
                <title>Nepal Overview | Official Guide</title>
                <meta property="og:image" content="https://cdn.example.org/himalayas.jpg" />
              </head>
              <body>
                <nav><a href="/">Home</a> | <a href="/about">About</a> | <a href="/contact">Contact</a> | <a href="/notices">Notices</a></nav>
                <div class="alert-banner"><p>Critical portal update: scheduled system maintenance tonight at midnight.</p></div>
                <main>
                  <p>Nepal is a landlocked country in South Asia located mainly in the Himalayas with Kathmandu as its capital city.</p>
                  <p>Mount Everest, the highest mountain on Earth, rises along the northern border of Nepal.</p>
                  <img src="https://cdn.example.org/kathmandu-durbar.jpg" />
                </main>
                <footer>
                  <a href="https://www.youtube.com/@NepalOfficial">YouTube</a>
                  <a href="https://www.facebook.com/NepalTourism">Facebook</a>
                  <a href="https://www.instagram.com/nepalofficial">Instagram</a>
                  <a href="https://github.com/deepseek-ai/DeepSeek-V3">GitHub</a>
                </footer>
              </body>
            </html>
        """.trimIndent()

        val cleaned = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.extractCleanFitMarkdown(
            url = "https://example.org/nepal",
            html = sampleHtml,
            rawQuery = "Nepal"
        )
        assertFalse(
            "Fit-Markdown must never contain 'Critical portal update'",
            cleaned.fitMarkdown.contains("portal update", ignoreCase = true)
        )
        assertTrue(
            "Fit-Markdown must retain factual Nepal prose",
            cleaned.fitMarkdown.contains("Himalayas", ignoreCase = true) &&
                cleaned.fitMarkdown.contains("Kathmandu", ignoreCase = true)
        )
        assertTrue(cleaned.discoveredImages.contains("https://cdn.example.org/himalayas.jpg"))
        val platforms = cleaned.discoveredSocialLinks.map { it.first }.toSet()
        assertTrue("YouTube" in platforms)
        assertTrue("Facebook" in platforms)
        assertTrue("Instagram" in platforms)
        assertTrue("GitHub" in platforms)
    }

    @Test
    fun groundedSummaryEngine_rejectsPortalUpdateBannersAcrossAllTopics() {
        fun makeRankedDoc(url: String, domain: String, title: String, snippet: String, sourceType: String, score: Int): com.example.data.remote.RankedPivaDocument {
            val doc = com.example.data.remote.CloudSearchDocument(
                id = url.hashCode().toString(),
                url = url,
                canonicalUrl = url,
                title = title,
                snippet = snippet,
                summaryPoints = listOf("Verified fact from $domain covering $title"),
                sourceType = sourceType,
                platform = domain,
                domain = domain
            )
            return com.example.data.remote.RankedPivaDocument(
                document = doc,
                scores = com.example.data.remote.DocumentScores(
                    relevance = score,
                    authority = score,
                    freshness = 88,
                    trustScore = 95,
                    finalRankScore = score
                ),
                trustReasons = listOf("Verified source"),
                whyRankedHigh = listOf("High authority"),
                trustTierLabel = "Verified"
            )
        }

        // Case 1: Nepal with poisoned "Critical portal update" gov notice -> summary must use Wikipedia & Britannica
        val nepalDocs = listOf(
            makeRankedDoc(
                url = "https://nepal.gov.np",
                domain = "nepal.gov.np",
                title = "Critical portal update — Government Portal",
                snippet = "Critical portal update: official portal undergoing scheduled maintenance and circular notice.",
                sourceType = "web",
                score = 98
            ),
            makeRankedDoc(
                url = "https://en.wikipedia.org/wiki/Nepal",
                domain = "en.wikipedia.org",
                title = "Nepal — Wikipedia",
                snippet = "Nepal is a landlocked country in South Asia nestled in the Himalayas, bordered by China and India, with Kathmandu as its capital.",
                sourceType = "encyclopedia",
                score = 96
            ),
            makeRankedDoc(
                url = "https://www.britannica.com/place/Nepal",
                domain = "britannica.com",
                title = "Nepal | Britannica",
                snippet = "Encyclopaedia Britannica overview of Nepal covering Himalayan geography, history, culture, and federal parliamentary republic.",
                sourceType = "encyclopedia",
                score = 94
            )
        )
        val nepalSummary = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.synthesizeGroundedTopSummary(
            query = "Nepal",
            rankedResults = nepalDocs
        )
        assertFalse(
            "Summary must never display 'Critical portal update'",
            nepalSummary.overviewParagraph.contains("portal update", ignoreCase = true)
        )
        assertTrue(nepalSummary.overviewParagraph.contains("Himalayas", ignoreCase = true))
        assertFalse(nepalSummary.overviewParagraph.contains("[1]"))
        assertTrue(nepalSummary.citations.isNotEmpty())

        // Case 2: DeepSeek -> summary grounds on official site + GitHub repo metadata
        val deepSeekDocs = listOf(
            makeRankedDoc(
                url = "https://github.com/deepseek-ai/DeepSeek-V3",
                domain = "github.com",
                title = "deepseek-ai/DeepSeek-V3 — GitHub Repository",
                snippet = "DeepSeek-V3 is an open-source Mixture-of-Experts large language model with 671B total parameters developed by DeepSeek AI.",
                sourceType = "web",
                score = 96
            ),
            makeRankedDoc(
                url = "https://www.deepseek.com",
                domain = "deepseek.com",
                title = "DeepSeek — Official Website",
                snippet = "DeepSeek builds open-weight reasoning and coding AI models including DeepSeek-R1 and DeepSeek-V3.",
                sourceType = "web",
                score = 97
            )
        )
        val deepSeekSummary = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.synthesizeGroundedTopSummary(
            query = "DeepSeek",
            rankedResults = deepSeekDocs
        )
        assertTrue(deepSeekSummary.overviewParagraph.contains("DeepSeek", ignoreCase = true))
        assertTrue(deepSeekSummary.citations.any { it.domain == "github.com" })
    }

    @Test
    fun highAuthorityRanking_placesWikipediaBritannicaAndOfficialHighAcrossTopics() {
        fun makeSite(id: String, title: String, url: String, domain: String, snippet: String, tags: List<String> = emptyList()): WebsiteSearchResult {
            val base = Bm25RankingEngine.scoreDocument(
                rawQuery = "Nepal",
                title = title,
                snippet = snippet,
                urlOrDomain = url,
                baseDomainAuthority = 0.92,
                nodeWeight = 1.1
            )
            return WebsiteSearchResult(
                id = id,
                title = title,
                url = url,
                domain = domain,
                snippet = snippet,
                sourceNode = domain,
                faviconUrl = "https://$domain/favicon.ico",
                tags = tags,
                score = base
            )
        }

        val candidates = listOf(
            makeSite("blog_1", "My Nepal Trip Blog Post", "https://traveldiary.example.com/nepal", "traveldiary.example.com", "Personal travel diary notes about visiting Nepal in spring with budget tips."),
            makeSite("wiki_nepal", "Nepal — Wikipedia", "https://en.wikipedia.org/wiki/Nepal", "en.wikipedia.org", "Nepal is a landlocked country in South Asia located in the Himalayas with Kathmandu as its capital city.", listOf("Encyclopedia", "Wikipedia")),
            makeSite("brit_nepal", "Nepal | Britannica", "https://www.britannica.com/place/Nepal", "britannica.com", "Nepal, country of Asia, lying along the southern slopes of the Himalayan mountain ranges.", listOf("Encyclopedia", "Britannica")),
            makeSite("yt_nepal", "Nepal — Official YouTube", "https://www.youtube.com/@NepalTourismBoard", "youtube.com", "Official YouTube channel featuring Nepal travel documentaries, heritage, and mountains.", listOf("Official Social", "YouTube"))
        )

        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "Nepal",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        val top2Domains = ranked.take(2).map { it.domain }.toSet()
        assertTrue("Wikipedia must rank in top 2", "en.wikipedia.org" in top2Domains)
        assertTrue("Britannica must rank in top 2", "britannica.com" in top2Domains)
    }

    @Test
    fun paginateResults_createsFourPagesForThirtyFourResultsAtTenPerPage() {
        val items = (1..34).map { "Result #$it" }
        val p1 = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(items, requestedPage = 1, pageSize = 10)
        assertEquals(4, p1.totalPages)
        assertEquals(10, p1.items.size)
        assertEquals(1, p1.startIndexOneBased)
        assertEquals(10, p1.endIndexOneBased)

        val p2 = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(items, requestedPage = 2, pageSize = 10)
        assertEquals(11, p2.startIndexOneBased)
        assertEquals(20, p2.endIndexOneBased)
        assertEquals("Result #11", p2.items.first())

        val p4 = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(items, requestedPage = 4, pageSize = 10)
        assertEquals(4, p4.items.size)
        assertEquals(31, p4.startIndexOneBased)
        assertEquals(34, p4.endIndexOneBased)

        val clamped = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.paginateResults(items, requestedPage = 99, pageSize = 10)
        assertEquals(4, clamped.pageNumber)
    }

    @Test
    fun parseBingAndYahooWebImagesHtml_extractsMultiSourceNonWikipediaImages() {
        val engine = com.example.data.remote.LiveInternetSearchEngine()
        val bingHtml = """
            <a class="iusc" m="{&quot;murl&quot;:&quot;https://cdn.britannica.com/nepal-himalayas.jpg&quot;,&quot;turl&quot;:&quot;https://tse1.mm.bing.net/th?id=1&quot;,&quot;purl&quot;:&quot;https://www.britannica.com/place/Nepal&quot;,&quot;t&quot;:&quot;Nepal Himalayas Landscape&quot;}"></a>
            <a class="iusc" m="{&quot;murl&quot;:&quot;https://ichef.bbci.co.uk/news/kathmandu.jpg&quot;,&quot;turl&quot;:&quot;https://tse2.mm.bing.net/th?id=2&quot;,&quot;purl&quot;:&quot;https://www.bbc.com/news/world-asia-nepal&quot;,&quot;t&quot;:&quot;Kathmandu Valley Sunrise&quot;}"></a>
            <a class="iusc" m="{&quot;murl&quot;:&quot;https://upload.wikimedia.org/wikipedia/commons/nepal.jpg&quot;,&quot;turl&quot;:&quot;https://tse3.mm.bing.net/th?id=3&quot;,&quot;purl&quot;:&quot;https://en.wikipedia.org/wiki/Nepal&quot;,&quot;t&quot;:&quot;Nepal Wikipedia&quot;}"></a>
        """.trimIndent()

        val bingImages = engine.parseBingWebImagesHtml(bingHtml, "Nepal", "Nepal", 1.15)
        assertEquals(2, bingImages.size)
        assertTrue(bingImages.any { it.domain == "britannica.com" })
        assertTrue(bingImages.any { it.domain == "bbc.com" })
        assertTrue(bingImages.none { it.domain.contains("wikipedia.org") || it.domain.contains("wikimedia.org") })

        val yahooHtml = """
            <li data='{"imgurl":"https://images.nationalgeographic.com/everest.jpg","turl":"https://s.yimg.com/everest_t.jpg","rurl":"https://www.nationalgeographic.com/travel/nepal","tit":"Mount Everest Base Camp"}'></li>
            <li data='{"imgurl":"https://upload.wikimedia.org/flag.png","turl":"https://s.yimg.com/flag.png","rurl":"https://commons.wikimedia.org/wiki/File:Flag","tit":"Flag"}'></li>
        """.trimIndent()
        val yahooImages = engine.parseYahooWebImagesHtml(yahooHtml, "Nepal", "Nepal", 1.1)
        assertEquals(1, yahooImages.size)
        assertEquals("nationalgeographic.com", yahooImages.first().domain)
    }

    @Test
    fun parseBingWebVideosHtml_extractsMultiSourceVideosWithThumbnails() {
        val engine = com.example.data.remote.LiveInternetSearchEngine()
        val html = """
            <div vrhm="{&quot;murl&quot;:&quot;https://www.youtube.com/watch?v=dQw4w9WgXcQ&quot;,&quot;vt&quot;:&quot;Nepal Himalayas 4K Documentary&quot;,&quot;du&quot;:&quot;12:34&quot;,&quot;pub&quot;:&quot;2026&quot;}"></div>
            <div vrhm="{&quot;murl&quot;:&quot;https://vimeo.com/123456789&quot;,&quot;vt&quot;:&quot;Trekking Annapurna Circuit&quot;,&quot;th&quot;:&quot;https://i.vimeocdn.com/video/123.jpg&quot;,&quot;du&quot;:&quot;08:15&quot;}"></div>
        """.trimIndent()
        val videos = engine.parseBingWebVideosHtml(html, "Nepal", "Nepal", 1.1)
        assertEquals(2, videos.size)
        val yt = videos.first { it.sourceNode == "youtube.com" }
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", yt.thumbnailUrl)
        assertEquals("12:34", yt.durationOrFormat)
        assertTrue(videos.any { it.sourceNode == "vimeo.com" && it.thumbnailUrl == "https://i.vimeocdn.com/video/123.jpg" })
    }

    @Test
    fun isIndexablePostUrl_acceptsRealArticlesAndRejectsUtilityLinks() {
        assertTrue(com.example.data.PivaContinuousCrawlerEngine.isIndexablePostUrl("https://www.bbc.com/news/articles/nepal-economy-2026"))
        assertTrue(com.example.data.PivaContinuousCrawlerEngine.isIndexablePostUrl("https://www.mayoclinic.org/diseases-conditions/diabetes/symptoms-causes/syc-20371444"))
        assertFalse(com.example.data.PivaContinuousCrawlerEngine.isIndexablePostUrl("https://www.bbc.com/login"))
        assertFalse(com.example.data.PivaContinuousCrawlerEngine.isIndexablePostUrl("https://www.example.com/cart/checkout"))
        assertFalse(com.example.data.PivaContinuousCrawlerEngine.isIndexablePostUrl("https://www.example.com/assets/logo.png"))
        assertFalse(com.example.data.PivaContinuousCrawlerEngine.isIndexablePostUrl("https://www.example.com/"))
    }

    @Test
    fun diversifyAndRankImages_capsWikipediaAtTwoAndPreservesMultiSourceWebImages() {
        fun mkImg(id: String, domain: String, score: Double) = com.example.data.ImageSearchResult(
            id = id,
            title = "Photo from $domain",
            imageUrl = "https://$domain/img/$id.jpg",
            thumbnailUrl = "https://$domain/thumb/$id.jpg",
            sourcePageUrl = "https://$domain/article/$id",
            domain = domain,
            width = 900,
            height = 600,
            mimeType = "image/jpeg",
            authorOrLicense = domain,
            sourceNode = domain,
            score = score
        )

        val raw = listOf(
            mkImg("w1", "en.wikipedia.org", 100.0),
            mkImg("w2", "commons.wikimedia.org", 99.0),
            mkImg("w3", "en.wikipedia.org", 98.0),
            mkImg("w4", "commons.wikimedia.org", 97.0),
            mkImg("b1", "britannica.com", 95.0),
            mkImg("bbc1", "bbc.com", 94.0),
            mkImg("ng1", "nationalgeographic.com", 93.0),
            mkImg("r1", "reuters.com", 92.0)
        )
        val ranked = com.example.data.SearchRepository.diversifyAndRankImages(
            rawImages = raw,
            query = "Nepal",
            maxPerDomain = 3,
            maxWikiCombined = 2
        )
        val wikiInTop6 = ranked.take(6).count {
            it.domain.contains("wikipedia.org") || it.domain.contains("wikimedia.org")
        }
        assertTrue("Wikipedia/Wikimedia should be capped at <= 2 in top results, found $wikiInTop6", wikiInTop6 <= 2)
        assertTrue(ranked.take(6).any { it.domain == "britannica.com" })
        assertTrue(ranked.take(6).any { it.domain == "bbc.com" })
        assertTrue(ranked.take(6).any { it.domain == "nationalgeographic.com" })
    }

    @Test
    fun synthesizeGroundedTopSummary_weavesLatestLiveUpdatesAcrossCategories() {
        val docs = listOf(
            com.example.data.remote.RankedPivaDocument(
                document = com.example.data.remote.CloudSearchDocument(
                    id = "wiki_nepal_live",
                    url = "https://en.wikipedia.org/wiki/Nepal",
                    canonicalUrl = "https://en.wikipedia.org/wiki/Nepal",
                    title = "Nepal — Wikipedia",
                    snippet = "Nepal is a landlocked country in South Asia located in the Himalayas with Kathmandu as its capital city.",
                    summaryPoints = listOf("Capital: Kathmandu"),
                    sourceType = "encyclopedia",
                    platform = "en.wikipedia.org",
                    domain = "en.wikipedia.org"
                ),
                scores = com.example.data.remote.DocumentScores(
                    relevance = 98,
                    authority = 98,
                    freshness = 90,
                    trustScore = 96,
                    finalRankScore = 98
                ),
                trustReasons = listOf("Verified encyclopedia"),
                whyRankedHigh = listOf("High authority"),
                trustTierLabel = "Verified"
            )
        )
        val liveNews = listOf(
            com.example.data.NewsSearchResult(
                id = "live_1",
                title = "Nepal unveils 2026 Himalayan eco-tourism and clean hydro grid roadmap",
                url = "https://www.reuters.com/world/asia-pacific/nepal-hydro-2026",
                domain = "reuters.com",
                summary = "Officials in Kathmandu announced new renewable energy and mountain conservation initiatives.",
                authorOrOutlet = "Reuters",
                publishedDate = "2h ago",
                engagementLabel = "Live",
                sourceNode = "reuters.com",
                score = 95.0
            )
        )
        val summary = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.synthesizeGroundedTopSummary(
            query = "Latest Nepal news",
            rankedResults = docs,
            latestNewsItems = liveNews
        )
        assertTrue(
            "News-intent summary should weave latest live news headline (got: ${summary.overviewParagraph})",
            summary.overviewParagraph.contains("Reuters", ignoreCase = true)
        )
        assertTrue(
            "Key facts should surface live highlight for news-intent query (got: ${summary.keyBulletPoints})",
            summary.keyBulletPoints.any { it.contains("Reuters", ignoreCase = true) }
        )
    }

    @Test
    fun expandedMediaParsers_extractNewsRssUnsplashYahooAndPeerTubeMedia() {
        val engine = com.example.data.remote.LiveInternetSearchEngine()

        val rssXml = """
            <rss><channel>
              <item>
                <title>Global AI Breakthrough Announced in 2026</title>
                <link>https://www.bing.com/news/apiclick.aspx?url=https%3A%2F%2Fwww.reuters.com%2Ftechnology%2Fai-2026</link>
                <News:Image>https://www.reuters.com/resizer/ai-photo-2026.jpg</News:Image>
              </item>
            </channel></rss>
        """.trimIndent()
        val rssImgs = engine.parseNewsRssMediaImages(rssXml, "AI", "AI", 1.1)
        assertEquals(1, rssImgs.size)
        assertEquals("reuters.com", rssImgs.first().domain)

        val unsplashHtml = """
            <img src="https://images.unsplash.com/photo-1544735716-392fe2489ffa?w=800&amp;q=80" />
            <img src="https://images.unsplash.com/profile-12345?w=32" />
        """.trimIndent()
        val unsplashImgs = engine.parseUnsplashPublicImagesHtml(unsplashHtml, "Himalayas", "Himalayas", 1.0)
        assertEquals(1, unsplashImgs.size)
        assertEquals("unsplash.com", unsplashImgs.first().domain)

        val yahooVidHtml = """
            <div data-rurl="https://www.youtube.com/watch?v=abcdefghijk" data-title="Live SpaceX Starship Launch Coverage">
                <img data-src="https://i.ytimg.com/vi/abcdefghijk/hqdefault.jpg" />
            </div>
        """.trimIndent()
        val yahooVids = engine.parseYahooWebVideosHtml(yahooVidHtml, "SpaceX", "SpaceX", 1.1)
        assertEquals(1, yahooVids.size)
        assertEquals("youtube.com", yahooVids.first().sourceNode)

        val peerTubeJson = """
            {"total":1,"data":[{"name":"Open Science Documentary 2026","url":"https://tilvids.com/w/abc123","thumbnailUrl":"https://tilvids.com/thumb.jpg","duration":425}]}
        """.trimIndent()
        val ptVids = engine.parseSepiaSearchPeerTubeVideos(peerTubeJson, "Science", "Science", 1.0)
        assertEquals(1, ptVids.size)
        assertEquals("tilvids.com", ptVids.first().sourceNode)
        assertEquals("7:05", ptVids.first().durationOrFormat)
    }

    @Test
    fun continuousCrawler_extractsAndIndexesImagesAndVideosFromCrawledPages() {
        val sampleHtml = """
            <html><head>
              <meta property="og:image" content="https://cdn.example.org/photos/everest-2026.jpg" />
            </head><body>
              <img src="/media/kathmandu-durbar.jpg" alt="Kathmandu Durbar Square Heritage" />
              <iframe src="https://www.youtube.com/embed/dQw4w9WgXcQ"></iframe>
              <iframe src="https://player.vimeo.com/video/987654321"></iframe>
            </body></html>
        """.trimIndent()
        val (imgCount, vidCount) = com.example.data.PivaContinuousCrawlerEngine.extractAndIndexMediaFromHtml(
            pageUrl = "https://www.example.org/articles/nepal-heritage-2026",
            title = "Nepal Heritage & Mount Everest Guide 2026",
            domainHost = "example.org",
            rawHtml = sampleHtml,
            categoryHint = "NEPAL & HIMALAYAN PORTALS"
        )
        assertTrue("Expected >= 2 images indexed", imgCount >= 2)
        assertTrue("Expected >= 2 videos indexed", vidCount >= 2)
        val foundImgs = com.example.data.PivaContinuousCrawlerEngine.searchCrawledImagesFast("everest heritage")
        val foundVids = com.example.data.PivaContinuousCrawlerEngine.searchCrawledVideosFast("nepal heritage")
        assertTrue(foundImgs.any { it.imageUrl.contains("everest-2026.jpg") })
        assertTrue(foundVids.any { it.videoPageUrl.contains("youtube.com/watch?v=dQw4w9WgXcQ") })
    }

    @Test
    fun masterDirectory_loadsAll265CategoriesIncludingNewGlobalAndRegionalPortals() {
        val assetFile = java.io.File("src/main/assets/piva_master_web_directory.txt").let {
            if (it.exists()) it else java.io.File("app/src/main/assets/piva_master_web_directory.txt")
        }
        assertTrue("Master directory asset file must exist", assetFile.exists())
        val count = assetFile.inputStream().use { com.example.data.PivaMasterDirectoryEngine.loadFromStream(it) }
        assertTrue("Expected >= 265 categories, found ${com.example.data.PivaMasterDirectoryEngine.getAllCategories().size}",
            com.example.data.PivaMasterDirectoryEngine.getAllCategories().size >= 265)
        assertTrue("Expected > 5000 indexed sites, found $count", count > 5000)
        assertTrue(com.example.data.PivaMasterDirectoryEngine.lookupByDomain("deepseek.com") != null)
        assertTrue(com.example.data.PivaMasterDirectoryEngine.lookupByDomain("espncricinfo.com") != null)
        assertTrue(com.example.data.PivaMasterDirectoryEngine.lookupByDomain("flightradar24.com") != null)
    }
}


