package com.example

import com.example.data.NewsSearchResult
import com.example.data.PivaContinuousCrawlerEngine
import com.example.data.PivaEntityType
import com.example.data.PivaFocusLens
import com.example.data.PivaMultiDocSummarizerEngine
import com.example.data.PivaQueryUnderstandingEngine
import com.example.data.PivaSearchIntention
import com.example.data.PivaSearchRankerV6
import com.example.data.ScoreBreakdown
import com.example.data.WebsiteSearchResult
import com.example.data.local.CrawledPageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PivaQueryUnderstandingAndRankingTest {

    private fun makeSite(
        id: String,
        title: String,
        url: String,
        domain: String,
        snippet: String,
        sourceNode: String = "Live Web",
        tags: List<String> = emptyList(),
        publishedHint: String? = null
    ): WebsiteSearchResult = WebsiteSearchResult(
        id = id,
        title = title,
        url = url,
        domain = domain,
        snippet = snippet,
        sourceNode = sourceNode,
        faviconUrl = null,
        tags = tags,
        publishedHint = publishedHint,
        score = ScoreBreakdown(
            bm25Score = 10.0,
            titleMatchBoost = 2.0,
            domainAuthority = 0.85,
            totalScore = 10.0,
            trustScorePercent = 92,
            matchedTerms = emptyList()
        )
    )

    @Test
    fun indiaQueryClassifiedAsCountryOverviewNotNewsOrSocial() {
        val u = PivaQueryUnderstandingEngine.understandQuery("India")
        assertTrue("Expected COUNTRY_OVERVIEW, got ${u.primaryIntention}", u.primaryIntention == PivaSearchIntention.COUNTRY_OVERVIEW)
        assertTrue("Expected COUNTRY entity", u.mainEntity.type == PivaEntityType.COUNTRY)
        assertFalse("Evergreen 'India' query must not require breaking freshness", u.temporalRequirements.freshnessRequired)
        assertTrue("Expected preferReferencePages", u.contentFilters.preferReferencePages)
        assertFalse("Expected preferNewsInPrimary false", u.contentFilters.preferNewsInPrimary)
        assertFalse("Expected preferSocialInPrimary false", u.contentFilters.preferSocialInPrimary)
        assertTrue("Expected country subtopics", u.subtopics.any { it.contains("economy", true) || it.contains("geography", true) })
    }

    @Test
    fun latestIndiaNewsClassifiedAsNewsWithHighFreshness() {
        val u = PivaQueryUnderstandingEngine.understandQuery("Latest India news")
        assertTrue("Expected LATEST_NEWS, got ${u.primaryIntention}", u.primaryIntention == PivaSearchIntention.LATEST_NEWS)
        assertTrue("Expected freshnessRequired true", u.temporalRequirements.freshnessRequired)
        assertTrue("Expected preferNewsInPrimary true", u.contentFilters.preferNewsInPrimary)
    }

    @Test
    fun nvidiaFinancialResultsClassifiedAsFinancialCompanyQuery() {
        val u = PivaQueryUnderstandingEngine.understandQuery("NVIDIA financial results")
        assertTrue("Expected FINANCIAL, got ${u.primaryIntention}", u.primaryIntention == PivaSearchIntention.FINANCIAL)
        assertTrue("Expected NVIDIA entity recognized", u.mainEntity.name.contains("nvidia", true))
    }

    @Test
    fun appleQueryDetectsAmbiguityWithDisambiguationChoices() {
        val u = PivaQueryUnderstandingEngine.understandQuery("Apple")
        assertTrue("Expected ambiguityDetected for 'Apple'", u.ambiguityDetected)
        assertTrue("Expected >= 2 disambiguation choices", u.disambiguationChoices.size >= 2)
        assertTrue(u.disambiguationChoices.any { it.label.contains("Apple Inc", true) })
        assertTrue(u.disambiguationChoices.any { it.label.contains("Fruit", true) })
    }

    @Test
    fun indiaPopulationLatestDataCombinesStatisticalAndFreshness() {
        val u = PivaQueryUnderstandingEngine.understandQuery("India population latest data")
        assertTrue("Expected STATISTICAL, got ${u.primaryIntention}", u.primaryIntention == PivaSearchIntention.STATISTICAL)
        assertTrue("Expected freshnessRequired true", u.temporalRequirements.freshnessRequired)
    }

    @Test
    fun redditDiscussionsAboutAiClassifiedAsSocialIntent() {
        val u = PivaQueryUnderstandingEngine.understandQuery("Reddit discussions about artificial intelligence")
        assertTrue("Expected SOCIAL_MEDIA, got ${u.primaryIntention}", u.primaryIntention == PivaSearchIntention.SOCIAL_MEDIA)
        assertTrue("Expected preferSocialInPrimary true", u.contentFilters.preferSocialInPrimary)
    }

    @Test
    fun indiaEconomyLatestDataAndHistoryProducesMultiLabelIntent() {
        val u = PivaQueryUnderstandingEngine.understandQuery("India economy latest data and history")
        assertTrue("Expected freshnessRequired true for mixed latest query", u.temporalRequirements.freshnessRequired)
        val allIntents = setOf(u.primaryIntention) + u.secondaryIntentions
        assertTrue("Expected multiple intents detected: $allIntents", allIntents.size >= 2)
        assertTrue("Expected HISTORICAL in intent set: $allIntents", PivaSearchIntention.HISTORICAL in allIntents)
    }

    @Test
    fun whyDoPricesIncreaseOverTimeMapsSemanticallyToInflation() {
        val u = PivaQueryUnderstandingEngine.understandQuery("Why do prices increase over time?")
        assertTrue("Expected EDUCATIONAL intent, got ${u.primaryIntention}", u.primaryIntention == PivaSearchIntention.EDUCATIONAL)
        assertTrue(
            "Expected semantic alias 'inflation', got ${u.semanticConceptAliases}",
            u.semanticConceptAliases.any { it.equals("inflation", ignoreCase = true) }
        )

        val candidates = listOf(
            makeSite(
                id = "c1",
                title = "Inflation — Definition, Causes and Economics",
                url = "https://en.wikipedia.org/wiki/Inflation",
                domain = "en.wikipedia.org",
                snippet = "Inflation is a sustained increase in the general price level of goods and services in an economy over a period of time, reducing purchasing power.",
                tags = listOf("Encyclopedia")
            ),
            makeSite(
                id = "c2",
                title = "Random Blog Post About Shopping Tips",
                url = "https://randomshopblog.example/tips",
                domain = "randomshopblog.example",
                snippet = "How to save money on groceries and daily shopping coupons this weekend."
            )
        )
        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "Why do prices increase over time?",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertTrue("Expected Wikipedia Inflation page ranked #1", ranked.first().domain == "en.wikipedia.org")
    }

    @Test
    fun lowCoverageAssessmentFlagsInsufficientSourcesTransparently() {
        val u = PivaQueryUnderstandingEngine.understandQuery("Obscure fictional town Zylorix 999")
        val coverage = PivaQueryUnderstandingEngine.assessSourceCoverage(
            understanding = u,
            websites = emptyList(),
            hasKnowledgeOverview = false,
            crawledPagesCount = 0
        )
        assertTrue("Expected isInsufficient true when zero sources", coverage.isInsufficient)
        assertNotNull("Expected limitation notice explaining limited sources", coverage.limitationNotice)
    }

    @Test
    fun indiaRankingPrioritizesAuthoritativeReferenceAboveNewsAndSocial() {
        val candidates = listOf(
            makeSite(
                id = "social_1",
                title = "India trending thread on Reddit today",
                url = "https://www.reddit.com/r/india/comments/abc/india_thread",
                domain = "reddit.com",
                snippet = "Today's lively social discussion about India travel and food posts.",
                sourceNode = "Official Social",
                tags = listOf("Social Page"),
                publishedHint = "2 hours ago"
            ),
            makeSite(
                id = "news_1",
                title = "India latest breaking cricket update today",
                url = "https://news.example.com/india-today-post",
                domain = "news.example.com",
                snippet = "Breaking live news update from India today covering match highlights.",
                sourceNode = "Live News",
                tags = listOf("News", "Today's Post"),
                publishedHint = "Today"
            ),
            makeSite(
                id = "wiki_1",
                title = "India — Wikipedia",
                url = "https://en.wikipedia.org/wiki/India",
                domain = "en.wikipedia.org",
                snippet = "India, officially the Republic of India, is a country in South Asia. It is the seventh-largest country by area and the most populous country in the world, with New Delhi as its capital.",
                sourceNode = "Wikipedia",
                tags = listOf("Encyclopedia")
            ),
            makeSite(
                id = "brit_1",
                title = "India | History, Map, Population, Economy, & Facts | Britannica",
                url = "https://www.britannica.com/place/India",
                domain = "britannica.com",
                snippet = "India is a major South Asian republic known for its diverse geography, ancient civilization, federal parliamentary democracy, and fast-growing economy.",
                sourceNode = "Britannica",
                tags = listOf("Encyclopedia")
            ),
            makeSite(
                id = "gov_1",
                title = "National Portal of India",
                url = "https://www.india.gov.in/",
                domain = "india.gov.in",
                snippet = "Official government portal of the Republic of India providing citizen services, ministries, constitution, and national data.",
                sourceNode = "Official Government",
                tags = listOf("Official Gov")
            )
        )

        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "India",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        val ordered = PivaSearchRankerV6.applyStructuredTierOrdering("India", ranked)

        val top2Domains = ordered.take(2).map { it.domain }
        assertTrue(
            "Expected Wikipedia/Britannica in top 2 for 'India', got $top2Domains",
            top2Domains.contains("en.wikipedia.org") && top2Domains.contains("britannica.com")
        )
        assertFalse(
            "Reddit must NOT appear in Top 3 for evergreen 'India' search: ${ordered.take(3).map { it.domain }}",
            ordered.take(3).any { it.domain.contains("reddit.com") }
        )
        assertFalse(
            "Random breaking news must NOT appear in Top 3 for evergreen 'India' search: ${ordered.take(3).map { it.domain }}",
            ordered.take(3).any { it.domain.contains("news.example.com") }
        )
    }

    @Test
    fun summarizerHasZeroInlineBracketNumbersAndNoRandomNewsOnIndiaOverview() {
        val sources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "India — Wikipedia",
                domain = "en.wikipedia.org",
                url = "https://en.wikipedia.org/wiki/India",
                platform = "Wikipedia",
                sourceType = "encyclopedia",
                trustScore = 97,
                authorityWeight = 1.35,
                isFullPageRead = true,
                textBlocks = listOf(
                    "India, officially the Republic of India, is a country in South Asia. " +
                        "It is the seventh-largest country by area and the most populous country in the world. " +
                        "New Delhi is the national capital, while Mumbai is the financial center. " +
                        "India is a federal parliamentary democratic republic with a rapidly expanding economy."
                ),
                keyFacts = listOf(
                    "Capital: New Delhi",
                    "Population: Over 1.4 billion residents"
                )
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 2,
                title = "India — Britannica",
                domain = "britannica.com",
                url = "https://www.britannica.com/place/India",
                platform = "Britannica",
                sourceType = "encyclopedia",
                trustScore = 96,
                authorityWeight = 1.30,
                isFullPageRead = true,
                textBlocks = listOf(
                    "India stretches from the Himalayan mountain range in the north to the Indian Ocean in the south. " +
                        "Its rich cultural heritage spans millennia and includes major world religions, languages, and scientific contributions."
                ),
                keyFacts = listOf("Region: South Asia")
            )
        )
        val unrelatedBreakingNews = listOf(
            NewsSearchResult(
                id = "n1",
                title = "India stock index fluctuates in afternoon trading today",
                url = "https://news.example.com/markets",
                domain = "news.example.com",
                summary = "Short-term intraday volatility observed in Indian equities today.",
                authorOrOutlet = "Market News",
                publishedDate = "Today",
                engagementLabel = "Trending",
                sourceNode = "Live News",
                score = 8.0
            )
        )

        val summary = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "India",
            sources = sources,
            latestNewsItems = unrelatedBreakingNews,
            maxOverviewSentences = 7,
            maxTakeawayBullets = 7
        )

        val bracketRegex = Regex("""\[\d+]""")
        assertFalse(
            "Overview must NEVER contain [1] [2] [3] citation brackets: ${summary.overviewParagraph}",
            bracketRegex.containsMatchIn(summary.overviewParagraph)
        )
        assertTrue(
            "Bullets must NEVER contain [1] [2] [3] citation brackets",
            summary.keyBulletPoints.none { bracketRegex.containsMatchIn(it) }
        )
        assertFalse(
            "Evergreen 'India' overview must NOT inject unrelated intraday news: ${summary.overviewParagraph}",
            summary.overviewParagraph.contains("Recent update from", ignoreCase = true) ||
                summary.overviewParagraph.contains("Latest live update from", ignoreCase = true)
        )
        assertTrue(
            "Multi-sentence overview should format cleanly with paragraph breaks: ${summary.overviewParagraph}",
            summary.overviewParagraph.contains("\n\n")
        )
    }

    @Test
    fun masterDirectoryLoadsAll520CategoriesIncludingGlobalMissingSites() {
        val assetFile = java.io.File("src/main/assets/piva_master_web_directory.txt")
        val resolvedFile = if (assetFile.exists()) assetFile else java.io.File("app/src/main/assets/piva_master_web_directory.txt")
        assertTrue("Master directory asset file must exist at ${resolvedFile.absolutePath}", resolvedFile.exists())
        val text = resolvedFile.readText(Charsets.UTF_8)
        val catHeaders = Regex("""^\[(\d+)\.\s+(.+?)]$""", RegexOption.MULTILINE).findAll(text).toList()
        assertTrue("Expected at least 520 categories, found ${catHeaders.size}", catHeaders.size >= 520)
        assertTrue("Expected category 491 present", text.contains("[491. GLOBAL NATIONAL GOVERNMENTS"))
        assertTrue("Expected category 520 present", text.contains("[520. GLOBAL LANGUAGE, TRANSLATION"))
        assertTrue("Expected india.gov.in indexed", text.contains("india.gov.in"))
        assertTrue("Expected mit.edu indexed", text.contains("mit.edu"))
        assertTrue("Expected data.worldbank.org indexed", text.contains("data.worldbank.org"))
        assertTrue("Expected nasa.gov indexed", text.contains("nasa.gov"))
        assertTrue("Expected unsplash.com indexed", text.contains("unsplash.com"))
        assertTrue("Expected deepl.com indexed", text.contains("deepl.com"))
    }

    @Test
    fun summarizerRejectsTruncatedAndCtaNoiseAndProducesCleanFallback() {
        assertFalse(
            "Truncated ellipsis snippet must be rejected",
            PivaMultiDocSummarizerEngine.isCleanVerbatimSentence("This article explains quantum computing in detail and shows why...")
        )
        assertFalse(
            "Subscribe CTA noise must be rejected",
            PivaMultiDocSummarizerEngine.isCleanVerbatimSentence("Subscribe now to unlock full breaking news coverage and click here for offers.")
        )
        // Fallback path when all blocks are short/non-standard must still have ZERO [1] brackets
        val sparseSources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "Sparse Source",
                domain = "example.org",
                url = "https://example.org/topic",
                platform = "Example",
                sourceType = "website",
                trustScore = 90,
                authorityWeight = 1.0,
                isFullPageRead = false,
                textBlocks = listOf("Brief factual reference note about Jupiter moons [1]."),
                keyFacts = listOf("Moons: 95 confirmed [2]")
            )
        )
        val fallbackSummary = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "Jupiter moons",
            sources = sparseSources
        )
        val bracketRegex = Regex("""\[\d+]""")
        assertFalse(
            "Fallback overview must never contain [1] brackets: ${fallbackSummary.overviewParagraph}",
            bracketRegex.containsMatchIn(fallbackSummary.overviewParagraph)
        )
        assertTrue(
            "Fallback bullets must never contain [2] brackets",
            fallbackSummary.keyBulletPoints.none { bracketRegex.containsMatchIn(it) }
        )
    }

    @Test
    fun rankerDemotesClickbaitSeoSpamBelowAuthoritativeReference() {
        val candidates = listOf(
            makeSite(
                id = "spam_1",
                title = "Top 10 Best Quantum Computing Secrets You Won't Believe — Click Here",
                url = "https://cheap-tech-coupons.example/top-10-best-quantum-computing-secrets-promo-code-buy-cheap",
                domain = "cheap-tech-coupons.example",
                snippet = "You won't believe these top 10 best quantum computing promo code deals! Click here to buy cheap courses today."
            ),
            makeSite(
                id = "auth_1",
                title = "Quantum computing — Wikipedia",
                url = "https://en.wikipedia.org/wiki/Quantum_computing",
                domain = "en.wikipedia.org",
                snippet = "A quantum computer is a computer that exploits quantum mechanical phenomena such as superposition and entanglement to perform calculations.",
                tags = listOf("Encyclopedia")
            )
        )
        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "Quantum computing",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertTrue(
            "Expected authoritative Wikipedia page #1 over clickbait SEO farm, got ${ranked.first().domain}",
            ranked.first().domain == "en.wikipedia.org"
        )
    }

    @Test
    fun openSourceMediaRankerDemotesTinyIconsAndPromotesHighResRelevantMedia() {
        val images = listOf(
            com.example.data.ImageSearchResult(
                id = "img_icon",
                title = "Japan site favicon icon",
                imageUrl = "https://random.example/assets/favicon-1x1.png",
                thumbnailUrl = "https://random.example/assets/favicon-1x1.png",
                sourcePageUrl = "https://random.example/japan",
                domain = "random.example",
                width = 64,
                height = 64,
                mimeType = "image/png",
                authorOrLicense = "Web",
                sourceNode = "Web",
                score = 12.0
            ),
            com.example.data.ImageSearchResult(
                id = "img_hd",
                title = "Mount Fuji and Tokyo skyline in Japan",
                imageUrl = "https://images.unsplash.com/photo-fuji-japan-hd.jpg",
                thumbnailUrl = "https://images.unsplash.com/photo-fuji-japan-hd.jpg",
                sourcePageUrl = "https://unsplash.com/photos/japan-fuji",
                domain = "unsplash.com",
                width = 1600,
                height = 1066,
                mimeType = "image/jpeg",
                authorOrLicense = "Unsplash",
                sourceNode = "Unsplash",
                score = 10.0
            )
        )
        val reranked = com.example.data.PivaOpenSourceAiSearchEngine.rerankImagesWithOpenSourceAi("Japan", images)
        assertTrue(
            "Expected high-resolution relevant Unsplash photo ranked #1 over tiny favicon, got ${reranked.first().id}",
            reranked.first().id == "img_hd"
        )
    }

    @Test
    fun groundedVerifierAcceptsCleanBracketFreeProseWithoutAbstentionGate() {
        val chunks = listOf(
            com.example.data.remote.GroundedSourceChunk(
                index = 1,
                title = "India — Wikipedia",
                url = "https://en.wikipedia.org/wiki/India",
                snippet = "India, officially the Republic of India, is a country in South Asia. New Delhi is its capital, and it is the most populous country in the world with over 1.4 billion people and a federal parliamentary republic."
            ),
            com.example.data.remote.GroundedSourceChunk(
                index = 2,
                title = "India — Britannica",
                url = "https://www.britannica.com/place/India",
                snippet = "India stretches from the Himalayas in the north to the Indian Ocean in the south, featuring diverse geography, ancient civilization, and one of the world's fastest-growing major economies."
            )
        )
        val allowedUrls = chunks.map { it.url }

        val cleanProse = """
            India, officially the Republic of India, is a country in South Asia and the most populous nation in the world with over 1.4 billion residents. Its national capital is New Delhi, and it operates as a federal parliamentary republic.

            Geographically, India extends from the Himalayas in the north to the Indian Ocean in the south, combining an ancient civilization with one of the world's fastest-growing major economies.
        """.trimIndent()

        val report = com.example.data.remote.PivaGroundedLlmVerifier.verifyLlmOutput(
            rawAnswer = cleanProse,
            allowedUrls = allowedUrls,
            sourceCount = chunks.size,
            chunks = chunks,
            enforceAbstentionGate = true
        )

        assertTrue(
            "Clean grounded prose without [1][2] brackets MUST be verified, got verified=${report.verified} conf=${report.confidence}",
            report.verified
        )
        assertTrue("Expected high grounding confidence >= 0.70, got ${report.confidence}", report.confidence >= 0.70)
        assertFalse(
            "Valid grounded prose must NEVER trigger Abstention Gate: ${report.answer}",
            report.answer.contains(com.example.data.remote.PivaGroundedLlmVerifier.ABSTENTION_MESSAGE, ignoreCase = true)
        )

        val offTopicHallucination = "Xylarion hyperdrive warp reactors on Mars produce 900 gigawatts of plasma every Tuesday."
        val gatedReport = com.example.data.remote.PivaGroundedLlmVerifier.verifyLlmOutput(
            rawAnswer = offTopicHallucination,
            allowedUrls = allowedUrls,
            sourceCount = chunks.size,
            chunks = chunks,
            enforceAbstentionGate = true
        )
        assertFalse("Off-topic ungrounded hallucination must NOT pass verification", gatedReport.verified)
        assertTrue(
            "Off-topic ungrounded hallucination must still trigger Abstention Gate: ${gatedReport.answer}",
            gatedReport.answer.contains(com.example.data.remote.PivaGroundedLlmVerifier.ABSTENTION_MESSAGE, ignoreCase = true)
        )
    }

    @Test
    fun rankerBoostsCrawledSitemapMetaVerifiedPostOverUncrawledStub() {
        val candidates = listOf(
            makeSite(
                id = "stub_1",
                title = "Solar Eclipse Guide",
                url = "https://astro-mirror.example/solar-eclipse-guide",
                domain = "astro-mirror.example",
                snippet = "Indexed post from astro-mirror.example about solar eclipse guide.",
                sourceNode = "Sitemap Discovery"
            ),
            makeSite(
                id = "crawled_sitemap_1",
                title = "Total Solar Eclipse Guide — Path, Timing, and Eye Safety",
                url = "https://science.nasa.gov/eclipses/future-eclipses/solar-eclipse-guide/",
                domain = "science.nasa.gov",
                snippet = "A total solar eclipse occurs when the Moon passes between the Sun and Earth, completely blocking the face of the Sun along the path of totality and darkening the sky.",
                sourceNode = "Sitemap Crawled",
                tags = listOf("Sitemap Post", "Live Crawled", "Meta Verified")
            )
        )

        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "solar eclipse guide",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertTrue(
            "Expected live-crawled Meta Verified sitemap post ranked #1 over un-crawled stub, got ${ranked.first().id}",
            ranked.first().id == "crawled_sitemap_1"
        )
    }

    @Test
    fun masterDirectoryExpandsTo600CategoriesWithGlobalHighAuthoritySites() {
        val assetFile = java.io.File("src/main/assets/piva_master_web_directory.txt")
        val resolvedFile = if (assetFile.exists()) assetFile else java.io.File("app/src/main/assets/piva_master_web_directory.txt")
        val text = resolvedFile.readText(Charsets.UTF_8)
        val catHeaders = Regex("""^\[(\d+)\.\s+(.+?)]$""", RegexOption.MULTILINE).findAll(text).toList()
        assertTrue("Expected at least 600 categories, found ${catHeaders.size}", catHeaders.size >= 600)
        assertTrue("Expected category 521 present", text.contains("[521. GLOBAL PARLIAMENTS"))
        assertTrue("Expected category 600 present", text.contains("[600. GLOBAL TIME, UNITS, CALCULATORS"))
        assertTrue("Expected congress.gov indexed", text.contains("congress.gov"))
        assertTrue("Expected federalreserve.gov indexed", text.contains("federalreserve.gov"))
        assertTrue("Expected home.cern indexed", text.contains("home.cern"))
        assertTrue("Expected worldhistory.org indexed", text.contains("worldhistory.org"))
        assertTrue("Expected timeanddate.com indexed", text.contains("timeanddate.com"))
    }

    @Test
    fun rankerDemotesWrongEntityPagesBelowExactQueryEntityPages() {
        val candidates = listOf(
            makeSite(
                id = "wrong_entity",
                title = "Japan Economy Overview — GDP, Exports, and Central Bank Policy",
                url = "https://www.worldbank.org/en/country/japan/overview",
                domain = "worldbank.org",
                snippet = "Japan has a highly developed free-market economy driven by advanced manufacturing, robotics, and global automotive exports.",
                tags = listOf("Authoritative Reference")
            ),
            makeSite(
                id = "right_entity",
                title = "Economy of India — GDP Growth, Services, and Trade Overview",
                url = "https://www.worldbank.org/en/country/india/overview",
                domain = "worldbank.org",
                snippet = "India is one of the world's fastest-growing major economies, supported by strong domestic demand, digital public infrastructure, services, and manufacturing.",
                tags = listOf("Authoritative Reference")
            )
        )
        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "India economy",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertTrue(
            "Expected 'India economy' candidate ranked #1 over wrong-entity 'Japan economy' page, got ${ranked.first().id}",
            ranked.first().id == "right_entity"
        )
    }

    @Test
    fun summarizerTailorsOverviewDirectlyToUserQuerySubtopicAndComparison() {
        PivaMultiDocSummarizerEngine.clearSummaryCacheForTest()
        val indiaSources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "India — Wikipedia",
                domain = "en.wikipedia.org",
                url = "https://en.wikipedia.org/wiki/India",
                platform = "Wikipedia",
                sourceType = "encyclopedia",
                trustScore = 97,
                authorityWeight = 1.35,
                isFullPageRead = true,
                textBlocks = listOf(
                    "India is a country in South Asia bounded by the Indian Ocean on the south and the Himalayas on the north. " +
                        "The economy of India is a developing mixed economy and the world's fifth-largest economy by nominal GDP, driven by information technology services, manufacturing, and agriculture."
                )
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 2,
                title = "India Economic Outlook — World Bank",
                domain = "worldbank.org",
                url = "https://www.worldbank.org/en/country/india/overview",
                platform = "World Bank",
                sourceType = "official",
                trustScore = 96,
                authorityWeight = 1.32,
                isFullPageRead = true,
                textBlocks = listOf(
                    "India's economy continues to show resilient GDP growth fueled by public infrastructure investment, digital payments, and expanding services exports."
                )
            )
        )
        val econSummary = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "India economy",
            sources = indiaSources
        )
        assertTrue(
            "Summary for 'India economy' must directly discuss India's economy/GDP: ${econSummary.overviewParagraph}",
            econSummary.overviewParagraph.contains("economy", ignoreCase = true) &&
                econSummary.overviewParagraph.contains("GDP", ignoreCase = true)
        )

        val compSources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "Python Official Overview",
                domain = "docs.python.org",
                url = "https://docs.python.org/3/",
                platform = "Python",
                sourceType = "docs",
                trustScore = 96,
                authorityWeight = 1.30,
                isFullPageRead = true,
                textBlocks = listOf(
                    "Python is a dynamically typed, interpreted programming language prized for rapid prototyping, data science, and machine learning ecosystems."
                )
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 2,
                title = "Kotlin Official Overview",
                domain = "kotlinlang.org",
                url = "https://kotlinlang.org/",
                platform = "Kotlin",
                sourceType = "docs",
                trustScore = 96,
                authorityWeight = 1.30,
                isFullPageRead = true,
                textBlocks = listOf(
                    "Kotlin is a statically typed, null-safe programming language running on the JVM and serving as the primary language for modern Android app development."
                )
            )
        )
        val compSummary = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "Python vs Kotlin",
            sources = compSources
        )
        assertTrue(
            "Comparative summary for 'Python vs Kotlin' must cover BOTH Python and Kotlin: ${compSummary.overviewParagraph}",
            compSummary.overviewParagraph.contains("Python", ignoreCase = true) &&
                compSummary.overviewParagraph.contains("Kotlin", ignoreCase = true)
        )
    }

    @Test
    fun masterDirectoryIndexesAll610CategoriesIncludingAllGlobalSocialMediaPlatforms() {
        val assetFile = java.io.File("src/main/assets/piva_master_web_directory.txt")
        val resolvedFile = if (assetFile.exists()) assetFile else java.io.File("app/src/main/assets/piva_master_web_directory.txt")
        assertTrue("Master directory asset file must exist", resolvedFile.exists())
        val text = resolvedFile.readText(Charsets.UTF_8)
        val catHeaders = Regex("""^\[(\d+)\.\s+(.+?)]$""", RegexOption.MULTILINE).findAll(text).toList()
        assertTrue("Expected at least 610 categories indexed (now 650, got ${catHeaders.size})", catHeaders.size >= 650)
        assertTrue("Expected category 601 social networks", text.contains("[601. GLOBAL SOCIAL MEDIA NETWORKS"))
        assertTrue("Expected category 610 social analytics", text.contains("[610. SOCIAL ANALYTICS, CREATOR TOOLS & PUBLIC TRENDS]"))
        listOf(
            "bsky.app",
            "threads.net",
            "tiktok.com",
            "instagram.com",
            "mastodon.social",
            "lemmy.world",
            "pinterest.com"
        ).forEach { domain ->
            assertTrue("Expected social media domain $domain indexed in directory", text.contains(domain))
        }
    }

    @Test
    fun detailedSummarizerBuildsStructuredIntentSectionsAndRankerAssignsExactRankPositions() {
        PivaMultiDocSummarizerEngine.clearSummaryCacheForTest()
        val richIndiaSources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "India — Wikipedia",
                domain = "en.wikipedia.org",
                url = "https://en.wikipedia.org/wiki/India",
                platform = "Wikipedia",
                sourceType = "encyclopedia",
                trustScore = 98,
                authorityWeight = 1.38,
                isFullPageRead = true,
                textBlocks = listOf(
                    "India, officially the Republic of India, is a country in South Asia and the most populous democracy in the world with over 1.4 billion inhabitants. " +
                        "New Delhi is the national capital while Mumbai, Bengaluru, Chennai, and Kolkata are major economic and cultural centers across 28 states and 8 union territories. " +
                        "India has a fast-growing mixed market economy driven by information technology services, digital public infrastructure, manufacturing, and agriculture."
                ),
                keyFacts = listOf(
                    "Capital: New Delhi",
                    "Population: Over 1.4 billion",
                    "Government: Federal parliamentary constitutional republic"
                )
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 2,
                title = "India — Britannica",
                domain = "britannica.com",
                url = "https://www.britannica.com/place/India",
                platform = "Britannica",
                sourceType = "encyclopedia",
                trustScore = 97,
                authorityWeight = 1.34,
                isFullPageRead = true,
                textBlocks = listOf(
                    "India occupies the bulk of the Indian subcontinent, bordered by the Himalayas to the north and the Indian Ocean to the south. " +
                        "Its diverse linguistic and cultural heritage spans more than twenty officially recognized languages and millennia of classical philosophy, architecture, and science."
                )
            )
        )

        val detailedIndia = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "India",
            sources = richIndiaSources
        )
        val bracketRegex = Regex("""\[\d+]""")
        assertFalse(
            "Detailed summary must NEVER contain [1][2] brackets: ${detailedIndia.overviewParagraph}",
            bracketRegex.containsMatchIn(detailedIndia.overviewParagraph)
        )
        assertTrue(
            "Detailed summary must include **Direct Answer** heading: ${detailedIndia.overviewParagraph}",
            detailedIndia.overviewParagraph.contains("**Direct Answer**")
        )
        assertTrue(
            "Detailed country summary must include **Geography, Economy & Society** section: ${detailedIndia.overviewParagraph}",
            detailedIndia.overviewParagraph.contains("**Geography, Economy & Society**")
        )

        val socialCandidates = listOf(
            makeSite(
                id = "wiki_ai",
                title = "Artificial intelligence — Wikipedia",
                url = "https://en.wikipedia.org/wiki/Artificial_intelligence",
                domain = "en.wikipedia.org",
                snippet = "Artificial intelligence is the capability of computational systems to perform tasks typically associated with human intelligence.",
                tags = listOf("Encyclopedia")
            ),
            makeSite(
                id = "bsky_post",
                title = "Open-source AI model breakthroughs shared by researchers on Bluesky",
                url = "https://bsky.app/profile/airesearch.bsky.social/post/3kxyz",
                domain = "bsky.app",
                snippet = "Researchers on Bluesky shared detailed benchmarks and visual architecture diagrams for open-source AI reasoning models.",
                tags = listOf("Live Social Post", "Social Post")
            ),
            makeSite(
                id = "reddit_post",
                title = "r/MachineLearning discussion on open-source AI benchmarks",
                url = "https://www.reddit.com/r/MachineLearning/comments/abc123/open_source_ai_benchmarks/",
                domain = "reddit.com",
                snippet = "Community engineers compare open-source AI model latency, quantization quality, and local inference setups.",
                tags = listOf("Live Social Post", "Social Post")
            ),
            makeSite(
                id = "mastodon_post",
                title = "@mlnews — Mastodon post on AI safety and open weights",
                url = "https://mastodon.social/@mlnews/113987654",
                domain = "mastodon.social",
                snippet = "Fediverse AI developers debate open-weight evaluations, training reproducibility, and dataset licensing.",
                tags = listOf("Live Social Post", "Social Post")
            )
        )

        val rankedSocial = PivaSearchRankerV6.applyStructuredTierOrdering(
            rawQuery = "reddit bluesky social posts about open source AI",
            rankedWebsites = PivaSearchRankerV6.rankCandidates(
                rawQuery = "reddit bluesky social posts about open source AI",
                candidates = socialCandidates,
                detectedLens = PivaFocusLens.ALL
            )
        )
        assertEquals(
            "Rank positions must be exact sequential 1..N",
            listOf(1, 2, 3, 4),
            rankedSocial.map { it.score.rankPosition }
        )
        assertTrue(
            "Top 3 results for social query must prioritize live social posts (got ${rankedSocial.take(3).map { it.domain }})",
            rankedSocial.take(3).all { it.domain in setOf("bsky.app", "reddit.com", "mastodon.social") }
        )
    }

    @Test
    fun modernGlobalPostDiscoveryToolsParseWpJsonJsonFeedLlmsTxtWaybackCdxAndIndexMedia() {
        // 1. WordPress REST API (/wp-json/wp/v2/posts?_embed)
        val wpJson = """
            [
              {
                "link": "https://techpress.example/2026/quantum-chips-breakthrough/",
                "date": "2026-12-27T10:00:00",
                "title": { "rendered": "Quantum Chips Breakthrough Explained" },
                "excerpt": { "rendered": "<p>Researchers unveil error-corrected logical qubits for scalable quantum processors.</p>" },
                "content": { "rendered": "<p>Full report with demo <iframe src=\"https://www.youtube.com/embed/dQw4w9WgXcQ\"></iframe></p>" },
                "_embedded": {
                  "wp:featuredmedia": [
                    { "source_url": "https://cdn.techpress.example/quantum-chip-hd.jpg" }
                  ]
                }
              }
            ]
        """.trimIndent()
        val wpPosts = com.example.data.PivaContinuousCrawlerEngine.parseWordPressRestPosts(wpJson)
        assertEquals(1, wpPosts.size)
        assertEquals("Quantum Chips Breakthrough Explained", wpPosts.first().title)
        assertTrue(wpPosts.first().imageUrls.contains("https://cdn.techpress.example/quantum-chip-hd.jpg"))
        assertTrue(wpPosts.first().videoUrls.any { it.contains("youtube.com/watch?v=dQw4w9WgXcQ") })

        // 2. JSON Feed 1.1 (/feed.json)
        val jsonFeed = """
            {
              "version": "https://jsonfeed.org/version/1.1",
              "items": [
                {
                  "url": "https://astroblog.example/posts/jwst-exoplanet-spectra",
                  "title": "JWST Exoplanet Atmospheric Spectra",
                  "summary": "New infrared observations reveal water vapor signatures across distant exoplanets.",
                  "date_published": "2026-12-26T08:00:00Z",
                  "banner_image": "https://astroblog.example/media/jwst-banner.jpg",
                  "attachments": [
                    { "url": "https://astroblog.example/media/jwst-flythrough.mp4", "mime_type": "video/mp4" }
                  ]
                }
              ]
            }
        """.trimIndent()
        val jfPosts = com.example.data.PivaContinuousCrawlerEngine.parseJsonFeedPosts(jsonFeed)
        assertEquals(1, jfPosts.size)
        assertTrue(jfPosts.first().imageUrls.contains("https://astroblog.example/media/jwst-banner.jpg"))
        assertTrue(jfPosts.first().videoUrls.contains("https://astroblog.example/media/jwst-flythrough.mp4"))

        // 3. Modern /llms.txt AI-native site map
        val llmsTxt = """
            # Example Docs
            - [Distributed Crawler Architecture](/docs/crawler-architecture): How frontier queues, sitemaps, and robots.txt work at global scale.
            - [Hybrid BM25 & Vector Ranking](https://docs.example.org/guides/hybrid-ranking): Combining lexical BM25 with semantic embeddings.
        """.trimIndent()
        val llmsLinks = com.example.data.PivaContinuousCrawlerEngine.parseLlmsTxtLinks(llmsTxt, "https://docs.example.org")
        assertEquals(2, llmsLinks.size)
        assertEquals("https://docs.example.org/docs/crawler-architecture", llmsLinks.first().first)

        // 4. Wayback Global CDX API post page discovery
        val cdxJson = """
            [
              ["urlkey","timestamp","original","mimetype","statuscode"],
              ["org,globalnews)/","20261220","https://globalnews.org/","text/html","200"],
              ["org,globalnews)/2026/solar-grid-record","20261225","https://globalnews.org/2026/solar-grid-record","text/html","200"],
              ["org,globalnews)/science/fusion-milestone","20261226","https://globalnews.org/science/fusion-milestone","text/html","200"]
            ]
        """.trimIndent()
        val cdxUrls = com.example.data.PivaContinuousCrawlerEngine.parseWaybackCdxPostUrls(cdxJson)
        assertEquals(2, cdxUrls.size)
        assertTrue(cdxUrls.contains("https://globalnews.org/2026/solar-grid-record"))

        // 5. Continuous 24/7 external media indexing & fast retrieval
        val uniqueTopic = "himalayan glacier observatory"
        com.example.data.PivaContinuousCrawlerEngine.indexExternalMediaBatch(
            query = uniqueTopic,
            images = listOf(
                com.example.data.ImageSearchResult(
                    id = "ext_img_1",
                    title = "Himalayan Glacier Observatory Panorama",
                    imageUrl = "https://media.example.org/himalayan-glacier-obs.jpg",
                    thumbnailUrl = "https://media.example.org/himalayan-glacier-obs.jpg",
                    sourcePageUrl = "https://media.example.org/glacier",
                    domain = "media.example.org",
                    width = 1600,
                    height = 1000,
                    mimeType = "image/jpeg",
                    authorOrLicense = "Open Science",
                    sourceNode = "media.example.org",
                    score = 92.0
                )
            ),
            videos = listOf(
                com.example.data.VideoSearchResult(
                    id = "ext_vid_1",
                    title = "Himalayan Glacier Observatory Field Documentary",
                    description = "HD drone footage from the high-altitude glacier observatory.",
                    thumbnailUrl = "https://media.example.org/himalayan-glacier-thumb.jpg",
                    videoPageUrl = "https://www.youtube.com/watch?v=glacier1234",
                    directStreamUrl = null,
                    creator = "Science Channel",
                    durationOrFormat = "08:42",
                    viewsOrDownloads = "120K views",
                    publishedDate = "2026-12-27",
                    sourceNode = "youtube.com",
                    score = 94.0
                )
            )
        )
        val foundImgs = com.example.data.PivaContinuousCrawlerEngine.searchCrawledImagesFast(uniqueTopic, maxResults = 10)
        val foundVids = com.example.data.PivaContinuousCrawlerEngine.searchCrawledVideosFast(uniqueTopic, maxResults = 10)
        assertTrue("Indexed image must be searchable immediately", foundImgs.any { it.imageUrl == "https://media.example.org/himalayan-glacier-obs.jpg" })
        assertTrue("Indexed video must be searchable immediately", foundVids.any { it.videoPageUrl == "https://www.youtube.com/watch?v=glacier1234" })
    }

    @Test
    fun nlpTypoCorrectionResolvesMisspelledCountriesAndTechQueries() {
        val indis = PivaQueryUnderstandingEngine.understandQuery("indis")
        assertTrue("Expected 'indis' to be spell-corrected", indis.wasSpellCorrected)
        assertEquals("India", indis.correctedQuery)
        assertEquals("India", indis.mainEntity.name)
        assertEquals(PivaSearchIntention.COUNTRY_OVERVIEW, indis.primaryIntention)
        assertFalse("Misspelled 'indis' -> 'India' must NOT trigger breaking news", indis.temporalRequirements.freshnessRequired)

        val vsTypo = PivaQueryUnderstandingEngine.understandQuery("pytohn vs kotiln")
        assertTrue("Expected 'pytohn vs kotiln' to be spell-corrected", vsTypo.wasSpellCorrected)
        assertEquals("Python vs Kotlin", vsTypo.correctedQuery)
        assertEquals(com.example.data.PivaQuestionFocus.COMPARE_VERSUS, vsTypo.questionFocus)
        assertEquals(listOf("Python", "Kotlin"), vsTypo.comparedEntities)

        val aiTypo = PivaQueryUnderstandingEngine.understandQuery("artifical inteligence")
        assertTrue("Expected 'artifical inteligence' to be spell-corrected", aiTypo.wasSpellCorrected)
        assertEquals("artificial intelligence", aiTypo.correctedQuery)

        val validQuery = PivaQueryUnderstandingEngine.understandQuery("Japan")
        assertFalse("Valid country name must not be altered", validQuery.wasSpellCorrected)
        assertEquals("Japan", validQuery.correctedQuery)
    }

    @Test
    fun nlpQuestionFocusDetectsWhQuestionsProsConsAndSemanticConcepts() {
        assertEquals(
            com.example.data.PivaQuestionFocus.WHO,
            PivaQueryUnderstandingEngine.understandQuery("who invented the internet").questionFocus
        )
        assertEquals(
            com.example.data.PivaQuestionFocus.WHY_CAUSE,
            PivaQueryUnderstandingEngine.understandQuery("why is the earth warming").questionFocus
        )
        assertEquals(
            com.example.data.PivaQuestionFocus.HOW_MANY_METRIC,
            PivaQueryUnderstandingEngine.understandQuery("how many people live in India").questionFocus
        )
        assertEquals(
            com.example.data.PivaQuestionFocus.WHEN_TIMELINE,
            PivaQueryUnderstandingEngine.understandQuery("when did World War II end").questionFocus
        )
        assertEquals(
            com.example.data.PivaQuestionFocus.PROS_AND_CONS,
            PivaQueryUnderstandingEngine.understandQuery("pros and cons of solar energy").questionFocus
        )
        val diff = PivaQueryUnderstandingEngine.understandQuery("difference between Rust and Go")
        assertEquals(com.example.data.PivaQuestionFocus.COMPARE_VERSUS, diff.questionFocus)
        assertEquals(listOf("Rust", "Go"), diff.comparedEntities)

        val solarConcept = PivaQueryUnderstandingEngine.understandQuery("how do solar panels work")
        assertEquals("Solar Photovoltaic Energy", solarConcept.mainEntity.name)
        assertEquals(com.example.data.PivaQuestionFocus.HOW_PROCESS, solarConcept.questionFocus)
    }

    @Test
    fun summarizerAdaptsToQuestionFocusAndTypoCorrectedQueries() {
        val whySources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "Climate Science — NASA",
                domain = "science.nasa.gov",
                url = "https://science.nasa.gov/climate-change/causes/",
                platform = "NASA",
                sourceType = "official",
                trustScore = 99,
                authorityWeight = 1.4,
                isFullPageRead = true,
                textBlocks = listOf(
                    "Earth has experienced natural climate cycles across geological history with alternating glacial periods. " +
                        "The Earth is warming rapidly today because human activities release greenhouse gases like carbon dioxide and methane that trap outgoing infrared heat in the atmosphere. " +
                        "Burning fossil fuels for electricity, transport, and industry accounts for the largest share of global greenhouse gas emissions."
                ),
                keyFacts = listOf("Primary driver: Carbon dioxide and methane trapping heat")
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 2,
                title = "IPCC Climate Overview",
                domain = "ipcc.ch",
                url = "https://www.ipcc.ch/report/ar6/",
                platform = "IPCC",
                sourceType = "official",
                trustScore = 99,
                authorityWeight = 1.38,
                isFullPageRead = true,
                textBlocks = listOf(
                    "Global warming is primarily caused by rising atmospheric concentrations of greenhouse gases resulting in higher average surface temperatures worldwide. " +
                        "Deforestation and industrial agriculture further amplify warming by reducing natural carbon sinks."
                ),
                keyFacts = listOf("Consensus: Unequivocal human influence on atmospheric warming")
            )
        )
        val whySummary = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "why is the earth warming",
            sources = whySources,
            maxOverviewSentences = 5,
            maxTakeawayBullets = 4
        )
        assertTrue(
            "WHY_CAUSE summary should use Root Causes heading: ${whySummary.overviewParagraph}",
            whySummary.overviewParagraph.contains("**Root Causes & Explanation**")
        )
        assertTrue(
            "WHY_CAUSE Direct Answer must surface causal explanation: ${whySummary.overviewParagraph}",
            whySummary.overviewParagraph.contains("because", ignoreCase = true) ||
                whySummary.overviewParagraph.contains("caused by", ignoreCase = true)
        )
        assertFalse("Summary must never contain [1] brackets", Regex("""\[\d+]""").containsMatchIn(whySummary.overviewParagraph))

        val prosConsSources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "Solar Energy Guide",
                domain = "energy.gov",
                url = "https://www.energy.gov/eere/solar/solar-energy",
                platform = "DOE",
                sourceType = "official",
                trustScore = 98,
                authorityWeight = 1.35,
                isFullPageRead = true,
                textBlocks = listOf(
                    "A major advantage of solar energy is that it produces clean renewable electricity with zero operating carbon emissions and lowers monthly utility bills. " +
                        "However, a key drawback of solar power is intermittency at night or during cloudy weather, which requires battery storage or grid backup. " +
                        "Upfront installation costs remain an initial limitation despite falling photovoltaic panel prices over the last decade."
                ),
                keyFacts = listOf("Benefit: Clean renewable power", "Trade-off: Weather-dependent output")
            )
        )
        val prosConsSummary = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "pros and cons of solar energy",
            sources = prosConsSources,
            maxOverviewSentences = 4,
            maxTakeawayBullets = 4
        )
        assertTrue(
            "PROS_AND_CONS summary should use Advantages & Trade-offs heading: ${prosConsSummary.overviewParagraph}",
            prosConsSummary.overviewParagraph.contains("**Advantages & Trade-offs**")
        )
        assertTrue(
            "PROS_AND_CONS summary should cover both advantage and drawback: ${prosConsSummary.overviewParagraph}",
            prosConsSummary.overviewParagraph.contains("advantage", ignoreCase = true) &&
                prosConsSummary.overviewParagraph.contains("drawback", ignoreCase = true)
        )
    }

    @Test
    fun crawlerExtractsTitleMetaDescriptionAndReturnsIndexedPostsSnapshot() {
        val sampleHtml = """
            <!doctype html>
            <html>
            <head>
                <title>OpenSearch Hybrid Search Ranking Guide — OpenSearch</title>
                <meta name="description" content="Learn how OpenSearch combines BM25 lexical scoring with neural vector k-NN search using Reciprocal Rank Fusion for high-accuracy search ranking." />
                <link rel="canonical" href="https://opensearch.org/docs/latest/search-plugins/hybrid-search/" />
            </head>
            <body>
                <main>
                    <h1>Hybrid Search and Reciprocal Rank Fusion</h1>
                    <p>OpenSearch supports hybrid search pipelines that fuse lexical BM25F results and dense vector similarity scores.</p>
                </main>
            </body>
            </html>
        """.trimIndent()

        val extracted = PivaContinuousCrawlerEngine.extractCleanContentFromHtml(
            requestedUrl = "https://opensearch.org/docs/latest/search-plugins/hybrid-search/",
            rawHtml = sampleHtml
        )
        assertTrue(
            "Expected extracted HTML <title>, got: ${extracted.title}",
            extracted.title.contains("OpenSearch Hybrid Search Ranking Guide", ignoreCase = true)
        )
        assertTrue(
            "Expected extracted <meta name='description'>, got: ${extracted.metaDescription}",
            extracted.metaDescription.contains("Reciprocal Rank Fusion", ignoreCase = true)
        )

        val entity = CrawledPageEntity(
            url = extracted.canonicalUrl,
            canonicalUrl = extracted.canonicalUrl,
            domainHost = extracted.domainHost,
            title = extracted.title,
            metaDescription = extracted.metaDescription,
            bodyText = extracted.bodyText,
            headingsH1H3 = extracted.headingsH1H3.joinToString(" | "),
            crawledAt = System.currentTimeMillis()
        )
        PivaContinuousCrawlerEngine.indexCrawledPageTokens(entity)

        val snapshot = PivaContinuousCrawlerEngine.getAllIndexedPagesSnapshot(
            queryFilter = "reciprocal rank fusion",
            limit = 20
        )
        assertTrue(
            "Expected indexed post snapshot to contain extracted OpenSearch page",
            snapshot.any { it.canonicalUrl == extracted.canonicalUrl && it.metaDescription.contains("BM25", ignoreCase = true) }
        )

        val domainPosts = PivaContinuousCrawlerEngine.getIndexedPostsForDomain("opensearch.org", limit = 10)
        assertTrue(
            "Expected domain posts snapshot for opensearch.org",
            domainPosts.any { it.canonicalUrl == extracted.canonicalUrl }
        )

        val fastHits = PivaContinuousCrawlerEngine.searchCrawledPagesFast(
            rawQuery = "OpenSearch reciprocal rank fusion",
            maxResults = 10
        )
        val matchedHit = fastHits.firstOrNull { it.url == extracted.canonicalUrl }
        assertNotNull("Expected searchCrawledPagesFast to return indexed OpenSearch post", matchedHit)
        assertTrue(
            "Expected 'Title+Meta Indexed' tag on verified crawled post: ${matchedHit?.tags}",
            matchedHit?.tags?.contains("Title+Meta Indexed") == true
        )
        assertTrue(
            "Expected snippet to surface extracted meta description",
            matchedHit?.snippet?.contains("Reciprocal Rank Fusion", ignoreCase = true) == true
        )
    }

    @Test
    fun rankerPrioritizesTitleMetaIndexedPagesAndQuestionFocusAlignment() {
        val candidates = listOf(
            makeSite(
                id = "thin_stub",
                title = "Solar Energy Info",
                url = "https://generic-blog.example/solar-info",
                domain = "generic-blog.example",
                snippet = "General short note about solar panels and electricity.",
                tags = listOf("Directory")
            ),
            makeSite(
                id = "meta_verified_pros_cons",
                title = "Pros and Cons of Solar Energy: Key Advantages and Drawbacks",
                url = "https://www.energy.gov/eere/solar/pros-and-cons-solar-energy",
                domain = "energy.gov",
                snippet = "Explore the major advantages and drawbacks of solar energy, comparing long-term electricity savings, clean power benefits, and battery storage trade-offs.",
                sourceNode = "24/7 Live Crawler Index",
                tags = listOf("Title+Meta Indexed", "Official Gov")
            )
        )

        val rankedProsCons = PivaSearchRankerV6.rankCandidates(
            rawQuery = "pros and cons of solar energy",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertEquals(
            "Expected Title+Meta Indexed page with PROS_AND_CONS alignment ranked #1",
            "energy.gov",
            rankedProsCons.first().domain
        )

        // Verify misspelled query "indis" resolves cleanly via NLP typo correction to rank India #1
        val typoCandidates = listOf(
            makeSite(
                id = "unrelated_news",
                title = "Random Local Post Today",
                url = "https://blog.example.com/post-today",
                domain = "blog.example.com",
                snippet = "Latest daily post about miscellaneous local stories."
            ),
            makeSite(
                id = "india_wiki",
                title = "India — Wikipedia",
                url = "https://en.wikipedia.org/wiki/India",
                domain = "en.wikipedia.org",
                snippet = "India, officially the Republic of India, is a country in South Asia and the most populous nation in the world.",
                tags = listOf("Encyclopedia", "Title+Meta Indexed")
            )
        )
        val rankedTypo = PivaSearchRankerV6.rankCandidates(
            rawQuery = "indis",
            candidates = typoCandidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertEquals(
            "Expected typo query 'indis' to resolve to 'India' and rank Wikipedia #1",
            "en.wikipedia.org",
            rankedTypo.first().domain
        )
    }

    @Test
    fun cssQueryRanksW3SchoolsMdnGeeksforGeeksAndWikipediaAtTop() {
        val candidates = listOf(
            makeSite(
                id = "random_news",
                title = "Latest Tech Industry News Roundup Today",
                url = "https://dailytechnews.example/latest-css-updates",
                domain = "dailytechnews.example",
                snippet = "Breaking web design updates and daily news highlights mentioning CSS trends.",
                sourceNode = "Live News"
            ),
            makeSite(
                id = "social_post",
                title = "CSS design thread on Reddit",
                url = "https://www.reddit.com/r/webdev/comments/css_tips",
                domain = "reddit.com",
                snippet = "Community discussion about favorite CSS layout tricks and styling tips.",
                sourceNode = "Reddit Live"
            ),
            makeSite(
                id = "generic_blog",
                title = "My Personal CSS Notes",
                url = "https://my-notes-blog.example/css",
                domain = "my-notes-blog.example",
                snippet = "Short personal blog notes about styling web pages.",
                sourceNode = "Web"
            ),
            makeSite(
                id = "w3schools_css",
                title = "CSS Tutorial — W3Schools",
                url = "https://www.w3schools.com/css/",
                domain = "w3schools.com",
                snippet = "CSS is the language we use to style an HTML document. CSS describes how HTML elements should be displayed on screen, paper, or in other media.",
                sourceNode = "Live Coding Authority",
                tags = listOf("Live Crawled", "Title+Meta Indexed")
            ),
            makeSite(
                id = "gfg_css",
                title = "CSS Tutorial — GeeksforGeeks",
                url = "https://www.geeksforgeeks.org/css-tutorial/",
                domain = "geeksforgeeks.org",
                snippet = "CSS (Cascading Style Sheets) is a stylesheet language used to design and format HTML web pages with selectors, Flexbox, Grid, and responsive media queries.",
                sourceNode = "Live Coding Authority",
                tags = listOf("Live Crawled", "Title+Meta Indexed")
            ),
            makeSite(
                id = "mdn_css",
                title = "CSS: Cascading Style Sheets — MDN Web Docs",
                url = "https://developer.mozilla.org/en-US/docs/Web/CSS",
                domain = "developer.mozilla.org",
                snippet = "Cascading Style Sheets (CSS) is a stylesheet language used to describe the presentation of a document written in HTML or XML.",
                sourceNode = "Live Coding Authority",
                tags = listOf("Live Crawled", "Title+Meta Indexed")
            ),
            makeSite(
                id = "wiki_css",
                title = "CSS — Wikipedia",
                url = "https://en.wikipedia.org/wiki/CSS",
                domain = "en.wikipedia.org",
                snippet = "Cascading Style Sheets (CSS) is a style sheet language used for specifying the presentation and styling of a document written in a markup language such as HTML or XML.",
                sourceNode = "Wikipedia",
                tags = listOf("Encyclopedia", "Title+Meta Indexed")
            )
        )

        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "CSS",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL
        )
        val top4Domains = ranked.take(4).map { it.domain.lowercase().removePrefix("www.") }.toSet()
        val expectedTop4 = setOf("w3schools.com", "developer.mozilla.org", "geeksforgeeks.org", "en.wikipedia.org")
        assertEquals(
            "Expected W3Schools, MDN Web Docs, GeeksforGeeks, and Wikipedia in the Top 4 for 'CSS', got $top4Domains",
            expectedTop4,
            top4Domains
        )
    }

    @Test
    fun fullCrawledPostBodyContentOutranksThinStubWithMatchingTitle() {
        val urlThin = "https://docs-mirror-a.example/css-grid-guide"
        val urlDeep = "https://docs-mirror-b.example/css-grid-guide"
        val candidates = listOf(
            makeSite(
                id = "thin_page",
                title = "CSS Grid Layout Guide",
                url = urlThin,
                domain = "docs-mirror-a.example",
                snippet = "Learn CSS Grid layout basics for web pages."
            ),
            makeSite(
                id = "deep_page",
                title = "CSS Grid Layout Guide",
                url = urlDeep,
                domain = "docs-mirror-b.example",
                snippet = "Learn CSS Grid layout basics for web pages."
            )
        )
        val fullBodies = mapOf(
            urlDeep to "CSS Grid Layout is a two-dimensional layout system for the web that lets developers arrange rows and columns simultaneously using display: grid, grid-template-columns, grid-template-rows, gap, and fractional fr units. You can build responsive dashboards with repeat(auto-fit, minmax(250px, 1fr)), align items cleanly with place-items, and define named template areas using grid-template-areas without brittle floats."
        )

        val ranked = PivaSearchRankerV6.rankCandidates(
            rawQuery = "CSS Grid grid-template-columns repeat auto-fit minmax",
            candidates = candidates,
            detectedLens = PivaFocusLens.ALL,
            fullBodyByUrl = fullBodies
        )
        assertEquals(
            "Expected page with deep crawled full-post body answering exact query to outrank thin stub, got ${ranked.first().id}",
            "deep_page",
            ranked.first().id
        )
    }

    @Test
    fun cssMultiDocSummarizerProducesRichGroundedOverviewWithoutBrackets() {
        PivaMultiDocSummarizerEngine.clearSummaryCacheForTest()
        val cssSources = listOf(
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 1,
                title = "CSS Tutorial — W3Schools",
                domain = "w3schools.com",
                url = "https://www.w3schools.com/css/",
                platform = "W3Schools",
                sourceType = "website",
                trustScore = 96,
                authorityWeight = 1.32,
                isFullPageRead = true,
                textBlocks = listOf(
                    "CSS is the standard language used to style and lay out HTML documents across browsers and screen sizes.",
                    "CSS controls typography, colors, spacing, borders, animations, and responsive page layouts using selectors and declaration blocks.",
                    "External stylesheets stored in .css files allow developers to change the appearance of an entire multi-page website from a single file."
                )
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 2,
                title = "CSS: Cascading Style Sheets — MDN Web Docs",
                domain = "developer.mozilla.org",
                url = "https://developer.mozilla.org/en-US/docs/Web/CSS",
                platform = "MDN Web Docs",
                sourceType = "website",
                trustScore = 98,
                authorityWeight = 1.38,
                isFullPageRead = true,
                textBlocks = listOf(
                    "Cascading Style Sheets (CSS) is a cornerstone technology of the World Wide Web alongside HTML and JavaScript.",
                    "The CSS Box Model defines how content, padding, borders, and margins calculate the rendered dimensions of every element.",
                    "Modern CSS provides Flexbox for one-dimensional alignment and CSS Grid for two-dimensional responsive layouts."
                )
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 3,
                title = "CSS Tutorial — GeeksforGeeks",
                domain = "geeksforgeeks.org",
                url = "https://www.geeksforgeeks.org/css-tutorial/",
                platform = "GeeksforGeeks",
                sourceType = "website",
                trustScore = 94,
                authorityWeight = 1.28,
                isFullPageRead = true,
                textBlocks = listOf(
                    "CSS rules follow a cascade and specificity hierarchy so browsers resolve conflicting declarations predictably.",
                    "Media queries and container queries enable responsive CSS designs that adapt cleanly across phones, tablets, and desktop monitors.",
                    "CSS custom properties (variables) simplify theming, dark mode toggles, and scalable design systems."
                )
            ),
            PivaMultiDocSummarizerEngine.SourceDocumentForSummary(
                citationIndex = 4,
                title = "CSS — Wikipedia",
                domain = "en.wikipedia.org",
                url = "https://en.wikipedia.org/wiki/CSS",
                platform = "Wikipedia",
                sourceType = "encyclopedia",
                trustScore = 97,
                authorityWeight = 1.35,
                isFullPageRead = true,
                textBlocks = listOf(
                    "CSS was first proposed by Hakon Wium Lie in 1994 and standardized by the World Wide Web Consortium (W3C) in 1996.",
                    "Separation of content and presentation improves accessibility, reduces code duplication, and accelerates browser caching."
                )
            )
        )

        val summary = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "CSS",
            sources = cssSources,
            maxOverviewSentences = 12,
            maxTakeawayBullets = 10
        )
        val bracketRegex = Regex("""\[\d+]""")
        assertTrue(
            "Expected rich multi-paragraph CSS overview (>= 400 chars), got ${summary.overviewParagraph.length} chars",
            summary.overviewParagraph.length >= 400
        )
        assertTrue(
            "Expected multiple structured sections in CSS summary, got: ${summary.overviewParagraph}",
            summary.overviewParagraph.contains("**Direct Answer**") &&
                summary.overviewParagraph.contains("**Core Concepts, Syntax & Architecture**")
        )
        assertTrue(
            "Expected at least 4 bullet takeaways, got ${summary.keyBulletPoints.size}",
            summary.keyBulletPoints.size >= 4
        )
        assertFalse(
            "Summary must contain zero [1][2][3] citation brackets",
            bracketRegex.containsMatchIn(summary.overviewParagraph) ||
                summary.keyBulletPoints.any { bracketRegex.containsMatchIn(it) }
        )
    }

    @Test
    fun masterDirectoryExpandsTo650GlobalCategoriesWorldwide() {
        val assetFile = java.io.File("src/main/assets/piva_master_web_directory.txt")
        val resolvedFile = if (assetFile.exists()) assetFile else java.io.File("app/src/main/assets/piva_master_web_directory.txt")
        val text = resolvedFile.readText(Charsets.UTF_8)
        val catHeaders = Regex("""^\[(\d+)\.\s+(.+?)]$""", RegexOption.MULTILINE).findAll(text).toList()
        assertTrue("Expected at least 650 global categories, found ${catHeaders.size}", catHeaders.size >= 650)
        assertTrue("Expected Category 611 African portals", text.contains("[611. AFRICAN NATIONAL NEWS"))
        assertTrue("Expected Category 619 Coding Tutorials", text.contains("[619. INTERACTIVE CODING TUTORIALS"))
        assertTrue("Expected Category 621 Open-Source AI/NLP/Search", text.contains("[621. OPEN-SOURCE AI, NLP"))
        assertTrue("Expected Category 650 Multilingual Encyclopedias", text.contains("[650. GLOBAL MULTILINGUAL ENCYCLOPEDIAS"))
        assertTrue("Expected w3schools.com indexed", text.contains("w3schools.com"))
        assertTrue("Expected openverse.org indexed", text.contains("openverse.org"))
        assertTrue("Expected sepiasearch.org indexed", text.contains("sepiasearch.org"))
        assertTrue("Expected aljazeera.com indexed", text.contains("aljazeera.com"))
    }

    @Test
    fun universalAllCategoryRankerElevatesAuthoritiesAcrossNewsHealthScienceFinanceAndSports() {
        // 1. Latest Global News query -> Global wire / newsrooms outrank generic blogs
        val newsCandidates = listOf(
            makeSite(
                id = "random_blog",
                title = "Random Climate Summit Thoughts",
                url = "https://random-diary.example/climate-summit-thoughts",
                domain = "random-diary.example",
                snippet = "Personal opinion post mentioning climate summit news."
            ),
            makeSite(
                id = "reuters_wire",
                title = "Global Climate Summit Latest News: Nations Reach 2026 Clean Energy Accord",
                url = "https://www.reuters.com/world/climate-summit-latest-news-2026-accord/",
                domain = "reuters.com",
                snippet = "World leaders agreed on binding 2026 clean energy targets at the global climate summit today.",
                sourceNode = "Global Live Wire (GDELT)",
                tags = listOf("Global Wire", "2026-12-28")
            )
        )
        val rankedNews = PivaSearchRankerV6.rankCandidates(
            rawQuery = "global climate summit latest news",
            candidates = newsCandidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertEquals("Expected Reuters live wire #1 for breaking news query", "reuters.com", rankedNews.first().domain)

        // 2. Health & Medical query -> Mayo Clinic / WHO outrank random forum thread
        val healthCandidates = listOf(
            makeSite(
                id = "forum_med",
                title = "Diabetes symptoms discussion thread",
                url = "https://www.reddit.com/r/ask/comments/diabetes_symptoms",
                domain = "reddit.com",
                snippet = "Users sharing personal guesses about type 2 diabetes symptoms.",
                sourceNode = "Reddit Live"
            ),
            makeSite(
                id = "mayo_med",
                title = "Type 2 Diabetes — Symptoms, Causes & Treatment — Mayo Clinic",
                url = "https://www.mayoclinic.org/diseases-conditions/type-2-diabetes/symptoms-causes/syc-20351193",
                domain = "mayoclinic.org",
                snippet = "Type 2 diabetes symptoms include increased thirst, frequent urination, fatigue, and elevated blood glucose levels.",
                sourceNode = "Live Medical Authority",
                tags = listOf("Health & Medicine", "Title+Meta Indexed")
            )
        )
        val rankedHealth = PivaSearchRankerV6.rankCandidates(
            rawQuery = "type 2 diabetes symptoms treatment",
            candidates = healthCandidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertEquals("Expected Mayo Clinic #1 for medical query", "mayoclinic.org", rankedHealth.first().domain)

        // 3. Science & Space query -> NASA / Nature outrank generic aggregator
        val scienceCandidates = listOf(
            makeSite(
                id = "generic_space",
                title = "James Webb Telescope Notes",
                url = "https://space-blog-notes.example/jwst",
                domain = "space-blog-notes.example",
                snippet = "Short space blog notes about the James Webb Space Telescope."
            ),
            makeSite(
                id = "nasa_jwst",
                title = "James Webb Space Telescope — Science Discoveries & Infrared Observations — NASA",
                url = "https://science.nasa.gov/mission/webb/",
                domain = "nasa.gov",
                snippet = "NASA's James Webb Space Telescope observes distant exoplanet atmospheres and early galaxies using infrared spectroscopy.",
                sourceNode = "Live Authority",
                tags = listOf("Science & Space", "Title+Meta Indexed")
            )
        )
        val rankedScience = PivaSearchRankerV6.rankCandidates(
            rawQuery = "James Webb Space Telescope infrared exoplanets",
            candidates = scienceCandidates,
            detectedLens = PivaFocusLens.ALL
        )
        assertEquals("Expected NASA #1 for space science query", "nasa.gov", rankedScience.first().domain)
    }

    @Test
    fun continuousCrawlerIndexesDeepFullPageBodyBeyond600CharsForInstantRetrieval() {
        val padding = "Comprehensive engineering documentation explaining distributed storage, consensus protocols, and replication. ".repeat(14)
        val deepUniqueFact = "QuantumFluxKalmanFilter2026 achieves sub-millisecond global telemetry synchronization across federated nodes."
        val url = "https://engineering-handbook.example/distributed-telemetry-2026"
        val entity = com.example.data.local.CrawledPageEntity(
            url = url,
            canonicalUrl = url,
            domainHost = "engineering-handbook.example",
            title = "Distributed Telemetry Architecture Handbook",
            metaDescription = "Architecture reference for distributed telemetry pipelines.",
            bodyText = "$padding $deepUniqueFact",
            headingsH1H3 = "Telemetry Architecture | Consensus",
            publishedAt = System.currentTimeMillis(),
            crawledAt = System.currentTimeMillis()
        )
        PivaContinuousCrawlerEngine.indexCrawledPageTokens(entity)
        val hits = PivaContinuousCrawlerEngine.searchCrawledPagesFast(
            rawQuery = "QuantumFluxKalmanFilter2026",
            maxResults = 10
        )
        assertTrue(
            "Expected 24/7 crawler inverted index to find deep body token past char 1400",
            hits.any { it.url == url }
        )
    }

    @Test
    fun masterDirectoryExpandsTo700GlobalCategoriesWithVerifiedSocialProfiles() {
        val assetFile = java.io.File("src/main/assets/piva_master_web_directory.txt")
        val resolvedFile = if (assetFile.exists()) assetFile else java.io.File("app/src/main/assets/piva_master_web_directory.txt")
        assertTrue("Master directory asset file must exist", resolvedFile.exists())
        resolvedFile.inputStream().use { com.example.data.PivaMasterDirectoryEngine.loadFromStream(it) }
        val categories = com.example.data.PivaMasterDirectoryEngine.getAllCategories()
        assertEquals("Expected all 700 global categories parsed", 700, categories.size)
        val cat651 = com.example.data.PivaMasterDirectoryEngine.getSitesInCategory(651)
        assertTrue("Category 651 universities must be populated", cat651.size >= 10)
        val mit = cat651.firstOrNull { it.domain == "mit.edu" }
        assertNotNull("MIT must be indexed in Category 651", mit)
        assertTrue("MIT must carry verified official social profiles", mit!!.hasVerifiedSocialHandles())
        assertEquals("https://x.com/MIT", mit.xProfileUrl())
        assertEquals("https://www.youtube.com/@MIT", mit.youtubeProfileUrl())
        val cat693 = com.example.data.PivaMasterDirectoryEngine.getSitesInCategory(693)
        assertTrue("Category 693 open-source search/NLP must include OpenSearch & spaCy", cat693.any { it.domain == "opensearch.org" } && cat693.any { it.domain == "spacy.io" })
        val cat700 = com.example.data.PivaMasterDirectoryEngine.getSitesInCategory(700)
        assertTrue("Category 700 open knowledge must include Wikimedia & OpenStreetMap", cat700.any { it.domain == "wikimediafoundation.org" } && cat700.any { it.domain == "openstreetmap.org" })
    }

    @Test
    fun summarizerSynthesizesDistinctFactsFromAllTop10RankedPosts() {
        PivaMultiDocSummarizerEngine.clearSummaryCacheForTest()
        val tenRankedPosts = listOf(
            Triple("wikipedia.org", "Solar Energy — Wikipedia", "Solar energy converts radiant sunlight into electricity using photovoltaic panels and concentrated thermal mirrors."),
            Triple("iea.org", "Solar PV Global Capacity — IEA", "International Energy Agency tracking shows global solar photovoltaic installations surpassed 2 terawatts worldwide."),
            Triple("nrel.gov", "Perovskite Solar Efficiency — NREL", "National Renewable Energy Laboratory tandem perovskite silicon cells exceeded 33 percent conversion efficiency."),
            Triple("irena.org", "Renewable Cost Trends — IRENA", "Utility-scale solar electricity generation costs declined by more than 85 percent over the past decade."),
            Triple("nasa.gov", "Solar Irradiance Satellite Data — NASA", "Satellite radiometers measure Earth receiving approximately 173,000 terawatts of continuous solar irradiance."),
            Triple("energy.gov", "Grid Battery Storage Integration — DOE", "Lithium iron phosphate grid batteries store daytime solar surplus for evening peak electricity demand."),
            Triple("nature.com", "Agrivoltaics Dual Land Use — Nature", "Agrivoltaic solar arrays shade drought-sensitive crops while simultaneously generating clean rural power."),
            Triple("mit.edu", "Ultrathin Flexible Solar Cells — MIT", "MIT engineers fabricated lightweight printable solar fabrics capable of powering remote disaster sensors."),
            Triple("worldbank.org", "Solar Mini-Grids Access — World Bank", "Decentralized solar mini-grids deliver affordable electricity to millions of off-grid households across Asia and Africa."),
            Triple("ec.europa.eu", "Solar Panel Recycling Directives — EU", "European circular-economy standards recover over 90 percent of glass, aluminum, and silver from retired solar modules.")
        ).mapIndexed { idx, (dom, title, body) ->
            val url = "https://$dom/solar-energy-report-${idx + 1}"
            com.example.data.remote.RankedPivaDocument(
                document = com.example.data.remote.CloudSearchDocument(
                    id = "solar_rank_${idx + 1}",
                    title = title,
                    url = url,
                    canonicalUrl = url,
                    domain = dom,
                    snippet = body,
                    sourceType = if (dom == "wikipedia.org") "encyclopedia" else "web",
                    platform = dom
                ),
                scores = com.example.data.remote.DocumentScores(
                    relevance = 95 - idx,
                    authority = 95,
                    freshness = 90,
                    trustScore = 95,
                    finalRankScore = 98 - idx
                ),
                trustReasons = listOf("High Authority Domain"),
                whyRankedHigh = listOf("Direct match on solar energy"),
                trustTierLabel = "Verified Authority"
            )
        }

        val summary = com.example.data.PivaFitMarkdownAndVaneSynthesisEngine.synthesizeGroundedTopSummary(
            query = "solar energy technology efficiency storage recycling",
            rankedResults = tenRankedPosts
        )
        assertTrue(
            "Summarizer must include citations from top 10 ranked posts (got ${summary.citations.size})",
            summary.citations.size >= 10
        )
        val combinedText = "${summary.overviewParagraph} ${summary.keyBulletPoints.joinToString(" ")}".lowercase()
        val deepRankHits = listOf("perovskite", "battery", "agrivoltaic", "mini-grid", "recycling").count { combinedText.contains(it) }
        assertTrue(
            "Expected summarizer to weave facts from ranks 3..10 (found $deepRankHits deep-rank terms in: $combinedText)",
            deepRankHits >= 2
        )
        assertFalse(
            "Summarizer must never emit inline [1][2] brackets",
            Regex("""\[\d+]""").containsMatchIn(combinedText)
        )
    }

    @Test
    fun globalTaxonomyEngineExposes3000PlusCategoriesAndMatchesWorldwideQueries() {
        val totalCats = com.example.data.PivaGlobalTaxonomyEngine.totalGlobalCategoryCount()
        assertTrue("Expected at least 3,000 global categories (got $totalCats)", totalCats >= 3000)

        val japanNews = com.example.data.PivaGlobalTaxonomyEngine.matchGlobalCategoriesForQuery("Japan news economy", limit = 6)
        assertTrue("Expected Japan geo-vertical categories matched", japanNews.any { it.name.contains("Japan", ignoreCase = true) })

        val cssCode = com.example.data.PivaGlobalTaxonomyEngine.matchGlobalCategoriesForQuery("CSS Flexbox Tutorial", limit = 6)
        assertTrue(
            "Expected CSS coding categories matched with W3Schools/MDN authority",
            cssCode.any { it.authorityDomains.any { d -> d.contains("w3schools") || d.contains("mozilla") } }
        )

        val worldData = com.example.data.PivaGlobalTaxonomyEngine.matchGlobalCategoriesForQuery("Kaggle Statista Datasets", limit = 6)
        assertTrue(
            "Expected global dataset categories matched",
            worldData.any { it.authorityDomains.any { d -> d.contains("kaggle") || d.contains("worldbank") } }
        )
    }

    @Test
    fun searchSectionsExposeWebQaBooksAudioAndCrossChannelReliabilityRanksTier1Highest() {
        assertEquals("Web", com.example.data.SearchSection.WEBSITES.label)
        assertEquals("Q&A", com.example.data.SearchSection.QA.label)
        assertEquals("Books", com.example.data.SearchSection.BOOKS.label)
        assertEquals("Audio", com.example.data.SearchSection.AUDIO.label)
        assertEquals("Data", com.example.data.SearchSection.OTHER.label)

        val w3Web = makeSite(
            id = "w3_web",
            title = "CSS Tutorial — W3Schools",
            url = "https://www.w3schools.com/css/default.asp",
            domain = "w3schools.com",
            snippet = "CSS tutorial with interactive examples."
        )
        val unverifiedBlog = makeSite(
            id = "blog_1",
            title = "Random CSS Tips",
            url = "https://random-unverified-example-blog.test/css",
            domain = "random-unverified-example-blog.test",
            snippet = "A personal note about CSS."
        )
        val w3Code = com.example.data.CodeRepoSearchResult(
            id = "w3_code",
            fullName = "CSS Tutorial — W3Schools",
            description = "W3Schools CSS documentation",
            repoUrl = "https://www.w3schools.com/css/default.asp",
            language = "W3Schools",
            starsCount = 0,
            forksCount = 0,
            licenseName = "Documentation",
            topics = listOf("CSS"),
            updatedDate = "Verified",
            sourceNode = "W3Schools",
            score = 97.0
        )

        val scores = com.example.data.PivaGlobalTaxonomyEngine.verifyCrossChannelReliability(
            websites = listOf(w3Web, unverifiedBlog),
            newsItems = emptyList(),
            codeRepos = listOf(w3Code),
            scholarPapers = emptyList(),
            qaItems = emptyList(),
            openData = emptyList(),
            books = emptyList(),
            audioItems = emptyList()
        )
        val w3Score = scores[w3Web.url]!!
        val blogScore = scores[unverifiedBlog.url]!!
        assertEquals("W3Schools must be Tier-1 authority", 1, w3Score.authorityTierLevel)
        assertTrue("W3Schools must be corroborated across >= 2 channels", w3Score.corroboratedAcrossChannels >= 2)
        assertTrue(
            "Tier-1 corroborated source reliability (${w3Score.verifiedReliabilityPercent}) must exceed unverified blog (${blogScore.verifiedReliabilityPercent})",
            w3Score.verifiedReliabilityPercent > blogScore.verifiedReliabilityPercent
        )
    }

    @Test
    fun expandedVerticalsCollectsVerifiedOfficialSocialChannelsFromMasterDirectory() {
        val assetFile = java.io.File("src/main/assets/piva_master_web_directory.txt")
        val resolvedFile = if (assetFile.exists()) assetFile else java.io.File("app/src/main/assets/piva_master_web_directory.txt")
        resolvedFile.inputStream().use { com.example.data.PivaMasterDirectoryEngine.loadFromStream(it) }

        val profiles = com.example.data.remote.PivaExpandedVerticalsSearchEngine
            .collectVerifiedDirectorySocialProfiles("MIT", limit = 6)
        assertTrue("Expected verified official social profiles for MIT", profiles.isNotEmpty())
        assertTrue(
            "Expected official MIT X or YouTube profile URL",
            profiles.any { it.url == "https://x.com/MIT" || it.url == "https://www.youtube.com/@MIT" }
        )
    }

    @Test
    fun spamAndDuplicateFilterDropsParkedPagesAndCanonicalOrTitleDuplicates() {
        val authoritative = makeSite(
            id = "auth_1",
            title = "CSS Grid Layout Complete Guide — MDN Web Docs",
            url = "https://developer.mozilla.org/en-US/docs/Web/CSS/CSS_grid_layout/",
            domain = "developer.mozilla.org",
            snippet = "CSS Grid Layout introduces a two-dimensional grid system to CSS for page layouts."
        )
        val urlDup = makeSite(
            id = "dup_url",
            title = "CSS Grid Layout — Mirror",
            url = "http://www.developer.mozilla.org/en-US/docs/Web/CSS/CSS_grid_layout#intro",
            domain = "developer.mozilla.org",
            snippet = "Duplicate URL variant."
        )
        val titleClone = makeSite(
            id = "dup_title",
            title = "CSS Grid Layout Complete Guide - Republished Blog",
            url = "https://syndicated-repost.example.org/css-grid",
            domain = "syndicated-repost.example.org",
            snippet = "Syndicated duplicate headline."
        )
        val parkedSpam = makeSite(
            id = "spam_parked",
            title = "cssgrid.biz — Buy This Domain",
            url = "https://cssgrid.biz/",
            domain = "cssgrid.biz",
            snippet = "This domain is for sale. Contact broker to buy this domain today."
        )

        val cleaned = com.example.data.SearchRepository.filterSpamAndDeduplicateWebsites(
            listOf(authoritative, urlDup, titleClone, parkedSpam)
        )
        assertEquals("Expected only the 1 unique authoritative page to remain", 1, cleaned.size)
        assertEquals("auth_1", cleaned.first().id)
    }

    @Test
    fun quickSummaryModeExtractsCrispConciseTldrWithoutMarkdownNoise() {
        val verbose = """
            ## Overview
            **Quantum computing** harnesses quantum-mechanical phenomena such as superposition and entanglement to perform calculations far beyond classical binary limits. Modern superconducting and trapped-ion processors already demonstrate error-mitigated circuits in research laboratories worldwide. Additional long-form architectural details continue across multiple pages covering cryogenic dilution refrigerators and fault-tolerant logical qubits.
        """.trimIndent()
        val tldr = com.example.ui.extractQuickTldrSummary(verbose, maxChars = 240)
        assertTrue("TL;DR must not be blank", tldr.isNotBlank())
        assertTrue("TL;DR must stay concise (<= 245 chars, got ${tldr.length})", tldr.length <= 245)
        assertFalse("TL;DR must strip markdown headings and bold syntax", tldr.contains("##") || tldr.contains("**"))
        assertTrue("TL;DR must preserve lead topic sentence", tldr.contains("Quantum computing"))
    }

    @Test
    fun globalTaxonomyReaches100000PlusCategoriesAnd24x7SeedRotationWorks() {
        val total = com.example.data.PivaGlobalTaxonomyEngine.totalGlobalCategoryCount()
        assertTrue("Expected at least 100,000 global categories (got $total)", total >= 100_000)

        val deepNode = com.example.data.PivaGlobalTaxonomyEngine.resolveTaxonomyNodeByGlobalIndex(95_432)
        assertTrue("Materialized 100K+ taxonomy node must have valid name & authority domains", deepNode.name.isNotBlank() && deepNode.authorityDomains.isNotEmpty())

        val seedsCycle0 = com.example.data.PivaGlobalTaxonomyEngine.getRotatingCrawlerSeedsForCycle(0, batchSize = 6)
        val seedsCycle1 = com.example.data.PivaGlobalTaxonomyEngine.getRotatingCrawlerSeedsForCycle(1, batchSize = 6)
        assertEquals(6, seedsCycle0.size)
        assertEquals(6, seedsCycle1.size)
        assertTrue("24/7 rotating cycles must explore distinct global categories", seedsCycle0.first().first != seedsCycle1.first().first)

        val japanSuggestions = com.example.data.PivaGlobalTaxonomyEngine.suggestAutocompleteTopics("jap", limit = 4)
        assertTrue("Expected Japan autocomplete suggestions: $japanSuggestions", japanSuggestions.any { it.contains("Japan", ignoreCase = true) })

        val pythonSuggestions = com.example.data.PivaGlobalTaxonomyEngine.suggestAutocompleteTopics("pyth", limit = 4)
        assertTrue("Expected Python autocomplete suggestions: $pythonSuggestions", pythonSuggestions.any { it.contains("Python", ignoreCase = true) })
    }

    @Test
    fun globalScaleIndexConnectorParsesWikidataOfficialWebsiteAnd18SocialMediaAccounts() {
        val claimsJson = """
            {
              "P856": [{"mainsnak": {"datavalue": {"value": "https://www.nasa.gov"}}}],
              "P1581": [{"mainsnak": {"datavalue": {"value": "https://blogs.nasa.gov"}}}],
              "P2002": [{"mainsnak": {"datavalue": {"value": "NASA"}}}],
              "P2003": [{"mainsnak": {"datavalue": {"value": "nasa"}}}],
              "P2013": [{"mainsnak": {"datavalue": {"value": "NASA"}}}],
              "P2397": [{"mainsnak": {"datavalue": {"value": "UCLA_DiR1FfKNvjuUpBHmylQ"}}}],
              "P4264": [{"mainsnak": {"datavalue": {"value": "nasa"}}}],
              "P11892": [{"mainsnak": {"datavalue": {"value": "nasa"}}}],
              "P12361": [{"mainsnak": {"datavalue": {"value": "nasa.gov"}}}],
              "P3984": [{"mainsnak": {"datavalue": {"value": "nasa"}}}],
              "P2037": [{"mainsnak": {"datavalue": {"value": "nasa"}}}],
              "P3789": [{"mainsnak": {"datavalue": {"value": "nasa"}}}],
              "P4033": [{"mainsnak": {"datavalue": {"value": "nasa@mastodon.social"}}}],
              "P5797": [{"mainsnak": {"datavalue": {"value": "nasa"}}}]
            }
        """.trimIndent()
        val parsed = com.example.data.remote.PivaGlobalScaleIndexConnector.parseWikidataEntityClaimsJsonToWebAndSocial(
            rawQuery = "NASA",
            entityLabel = "NASA",
            entityDescription = "National Aeronautics and Space Administration",
            claimsJson = claimsJson
        )
        assertTrue("Must extract official website https://www.nasa.gov", parsed.websites.any { it.url == "https://www.nasa.gov" })
        assertTrue("Must extract official blog https://blogs.nasa.gov", parsed.websites.any { it.url == "https://blogs.nasa.gov" })
        assertTrue("Must extract official X profile", parsed.socialPosts.any { it.platform == "X" && it.url == "https://x.com/NASA" })
        assertTrue("Must extract official Instagram profile", parsed.socialPosts.any { it.platform == "Instagram" && it.url.contains("instagram.com/nasa") })
        assertTrue("Must extract official Facebook profile", parsed.socialPosts.any { it.platform == "Facebook" && it.url == "https://www.facebook.com/NASA" })
        assertTrue("Must extract official YouTube channel", parsed.socialPosts.any { it.platform == "YouTube" && it.url.contains("youtube.com/channel/") })
        assertTrue("Must extract official LinkedIn company page", parsed.socialPosts.any { it.platform == "LinkedIn" && it.url.contains("linkedin.com/company/nasa") })
        assertTrue("Must extract official Threads profile", parsed.socialPosts.any { it.platform == "Threads" && it.url == "https://www.threads.net/@nasa" })
        assertTrue("Must extract official Bluesky profile", parsed.socialPosts.any { it.platform == "Bluesky" && it.url == "https://bsky.app/profile/nasa.gov" })
        assertTrue("Must extract official Reddit community", parsed.socialPosts.any { it.platform == "Reddit" && it.url.contains("reddit.com/r/nasa") })
        assertTrue("Must extract official GitHub org", parsed.socialPosts.any { it.platform == "GitHub" && it.url == "https://github.com/nasa" })
        assertTrue("Must extract official Telegram channel", parsed.socialPosts.any { it.platform == "Telegram" && it.url == "https://t.me/nasa" })
        assertTrue("Must extract official Mastodon handle", parsed.socialPosts.any { it.platform == "Mastodon" && it.url == "https://mastodon.social/@nasa" })
        assertTrue("Must extract official Twitch channel", parsed.socialPosts.any { it.platform == "Twitch" && it.url == "https://www.twitch.tv/nasa" })

        val missingSocialMatch = com.example.data.remote.PivaGlobalScaleIndexConnector.matchMissingGlobalSitesAndSocials("threads bluesky mastodon", limit = 5)
        assertTrue("Instant missing-sites & social index must resolve Threads/Bluesky/Mastodon in 0ms", missingSocialMatch.websites.size >= 2)
    }

    @Test
    fun persistentOfflineSearchCacheRoundTripsWebNewsQaBooksAudioAndAiSummary() {
        val tempDir = java.nio.file.Files.createTempDirectory("piva_cache_test").toFile()
        try {
            com.example.data.PivaPersistentSearchCache.initializeForTest(tempDir)
            val sampleSite = makeSite(
                id = "cached_web_1",
                title = "Kotlin Coroutines Guide — Official Docs",
                url = "https://kotlinlang.org/docs/coroutines-overview.html",
                domain = "kotlinlang.org",
                snippet = "Coroutines simplify asynchronous programming in Kotlin."
            )
            val sampleResponse = com.example.data.FederatedSearchResponse(
                query = "kotlin coroutines",
                correctedOrNormalizedQuery = "kotlin coroutines",
                executionTimeMs = 450L,
                knowledgeOverview = com.example.data.KnowledgeOverview(
                    term = "Kotlin Coroutines",
                    phonetic = null,
                    partOfSpeech = null,
                    primaryDefinition = "Lightweight threads for structured concurrency in Kotlin.",
                    encyclopedicSummary = "Kotlin coroutines enable structured asynchronous execution.",
                    primarySourceUrl = "https://kotlinlang.org/docs/coroutines-overview.html",
                    keyFacts = listOf("Structured concurrency", "Suspending functions"),
                    relatedQueries = listOf("kotlin flow", "jetpack compose")
                ),
                peopleAlsoAsk = emptyList(),
                websites = listOf(sampleSite),
                images = emptyList(),
                videos = emptyList(),
                scholarPapers = emptyList(),
                codeRepos = emptyList(),
                newsItems = emptyList(),
                openData = emptyList(),
                qaDiscussions = listOf(
                    com.example.data.QaDiscussionResult(
                        id = "qa_1",
                        questionTitle = "How do Kotlin coroutines differ from threads?",
                        answerExcerpt = "Coroutines are lightweight and suspend without blocking OS threads.",
                        url = "https://stackoverflow.com/questions/12345",
                        domain = "stackoverflow.com",
                        platform = "Stack Overflow",
                        authorOrCommunity = "dev",
                        votesOrAnswersLabel = "420 votes • 12 answers",
                        publishedDate = "Live",
                        isAcceptedOrVerified = true,
                        sourceNode = "Stack Overflow",
                        score = 96.0
                    )
                ),
                books = emptyList(),
                audioItems = emptyList(),
                nodeTelemetries = emptyList(),
                totalResultsCount = 2
            )

            com.example.data.PivaPersistentSearchCache.saveSnapshot("test_key_kotlin", sampleResponse)
            com.example.data.PivaPersistentSearchCache.saveAiSummaryForQuery(
                "kotlin coroutines",
                "**Direct Answer**\nKotlin coroutines are lightweight suspendable computations that provide structured concurrency without blocking OS threads."
            )
            val loaded = com.example.data.PivaPersistentSearchCache.loadSnapshot("test_key_kotlin")
            val loadedAi = com.example.data.PivaPersistentSearchCache.loadAiSummaryForQuery("kotlin coroutines")
            assertNotNull("Cached snapshot must load cleanly from disk", loaded)
            assertEquals("kotlin coroutines", loaded!!.query)
            assertEquals(1, loaded.websites.size)
            assertEquals("https://kotlinlang.org/docs/coroutines-overview.html", loaded.websites.first().url)
            assertEquals(1, loaded.qaDiscussions.size)
            assertEquals("Kotlin Coroutines", loaded.knowledgeOverview?.term)
            assertNotNull("Cached AI summary must load cleanly from disk", loadedAi)
            assertTrue("Cached AI summary must contain grounded content", loadedAi!!.contains("structured concurrency"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun queryVerificationEngineCorrectsTyposPreservesOperatorsAndFiltersOffTopicSourcesBeforeAnswer() {
        // 1. Typo & entity verification
        val (verifiedTypoQuery, wasCorrected, understanding) =
            com.example.data.PivaQueryVerificationEngine.verifyUserQuery("pyhton tutorial nepl")
        assertTrue("Expected typo correction flag to be true", wasCorrected)
        assertEquals("python tutorial nepal", verifiedTypoQuery.lowercase())
        assertTrue("Understanding result must resolve non-blank normalized query", understanding.normalizedQuery.isNotBlank())

        // 2. Preserve site: operators and URLs untouched
        val (opVerified, opCorrected, _) =
            com.example.data.PivaQueryVerificationEngine.verifyUserQuery("site:w3schools.com javascrpit array")
        assertTrue("site: operator must be preserved verbatim", opVerified.startsWith("site:w3schools.com"))
        assertTrue("Non-operator typo must still be corrected", opVerified.contains("javascript", ignoreCase = true))
        assertTrue("Expected operator query with typo to mark corrected", opCorrected)

        val (urlVerified, urlCorrected, _) =
            com.example.data.PivaQueryVerificationEngine.verifyUserQuery("https://kotlinlang.org")
        assertEquals("https://kotlinlang.org", urlVerified)
        assertFalse("Direct URL must not be spell-mutated", urlCorrected)

        // 3. Cross-source relevance gating before answer synthesis
        val relevantSite1 = makeSite(
            id = "rel_1",
            title = "Python Tutorial — W3Schools",
            url = "https://www.w3schools.com/python/",
            domain = "w3schools.com",
            snippet = "Python is a popular programming language used for web development, data science, and automation [1]."
        )
        val relevantSite2 = makeSite(
            id = "rel_2",
            title = "The Python Tutorial — Python.org Official Docs",
            url = "https://docs.python.org/3/tutorial/",
            domain = "docs.python.org",
            snippet = "Python is an easy to learn, powerful programming language with efficient high-level data structures [2]."
        )
        val offTopicSite = makeSite(
            id = "off_1",
            title = "Best Sourdough Bread Recipes for Winter",
            url = "https://bakingexample.org/sourdough",
            domain = "bakingexample.org",
            snippet = "Mix flour, water, salt, and wild yeast starter for rustic artisan bread loaves."
        )

        val response = com.example.data.FederatedSearchResponse(
            query = "pyhton tutorial",
            correctedOrNormalizedQuery = "python tutorial",
            executionTimeMs = 310L,
            knowledgeOverview = com.example.data.KnowledgeOverview(
                term = "Python",
                phonetic = null,
                partOfSpeech = null,
                primaryDefinition = "Python is a high-level, general-purpose programming language known for readability.",
                encyclopedicSummary = "Python supports multiple programming paradigms including procedural, object-oriented, and functional programming [1].",
                primarySourceUrl = "https://en.wikipedia.org/wiki/Python_(programming_language)",
                keyFacts = listOf("High-level interpreted language", "Rich standard library"),
                relatedQueries = listOf("python docs", "python examples")
            ),
            peopleAlsoAsk = emptyList(),
            websites = listOf(relevantSite1, offTopicSite, relevantSite2),
            images = emptyList(),
            videos = emptyList(),
            scholarPapers = emptyList(),
            codeRepos = emptyList(),
            newsItems = emptyList(),
            openData = emptyList(),
            qaDiscussions = emptyList(),
            books = emptyList(),
            audioItems = emptyList(),
            nodeTelemetries = emptyList(),
            totalResultsCount = 3
        )

        val report = com.example.data.PivaQueryVerificationEngine.verifyQueryAndBuildGroundedAnswer(
            rawQuery = "pyhton tutorial",
            response = response
        )

        assertTrue("Verified query should correct pyhton -> python", report.verifiedQuery.contains("python", ignoreCase = true))
        assertTrue("Expected spell correction flag on report", report.wasSpellCorrected)
        assertTrue("Verified sources must retain relevant Python sites", report.verifiedWebsites.any { it.domain == "w3schools.com" })
        assertTrue("Verified sources must retain docs.python.org", report.verifiedWebsites.any { it.domain == "docs.python.org" })
        assertFalse("Off-topic sourdough site must be filtered out before answer synthesis", report.verifiedWebsites.any { it.domain == "bakingexample.org" })
        assertTrue("Verified independent domain count must be >= 2", report.verifiedDomainCount >= 2)
        assertTrue("Expected cross-source verification flag to be true", report.isCrossSourceVerified)
        val instantAnswer = report.instantVerifiedAnswer.orEmpty()
        assertTrue("Grounded instant answer must be non-empty", instantAnswer.isNotBlank())
        assertFalse("Grounded instant answer must not contain [1] bracket citations", instantAnswer.contains("[1]"))
        assertFalse("Grounded instant answer must not leak off-topic sourdough content", instantAnswer.contains("sourdough", ignoreCase = true))
    }

    @Test
    fun expandedGlobalTaxonomyExceeds200000CategoriesAndGlobalSiteIndexExceeds200Sites() {
        val totalCategories = com.example.data.PivaGlobalTaxonomyEngine.totalGlobalCategoryCount()
        assertTrue("Expected at least 200,000 structured global categories (got $totalCategories)", totalCategories >= 200_000)

        val deep200kNode = com.example.data.PivaGlobalTaxonomyEngine.resolveTaxonomyNodeByGlobalIndex(205_000)
        assertTrue("Deep 200K+ category node must resolve cleanly", deep200kNode.name.isNotBlank() && deep200kNode.authorityDomains.isNotEmpty())

        val siteIndexSize = com.example.data.remote.PivaGlobalScaleIndexConnector.GLOBAL_MISSING_SITES_AND_SOCIAL_INDEX.size
        assertTrue("Expected at least 200 verified global sites & socials in index (got $siteIndexSize)", siteIndexSize >= 200)

        val pytorchMatch = com.example.data.remote.PivaGlobalScaleIndexConnector.matchMissingGlobalSitesAndSocials("pytorch machine learning", limit = 5)
        assertTrue("Expected PyTorch official site to match immediately", pytorchMatch.websites.any { it.domain.contains("pytorch.org") })

        val mayoMatch = com.example.data.remote.PivaGlobalScaleIndexConnector.matchMissingGlobalSitesAndSocials("mayo clinic symptoms", limit = 5)
        assertTrue("Expected Mayo Clinic to match immediately", mayoMatch.websites.any { it.domain.contains("mayoclinic.org") })

        val nepalNewsMatch = com.example.data.remote.PivaGlobalScaleIndexConnector.matchMissingGlobalSitesAndSocials("kathmandu post nepal news", limit = 5)
        assertTrue("Expected Kathmandu Post to match immediately", nepalNewsMatch.websites.any { it.domain.contains("kathmandupost.com") })

        val wolframMatch = com.example.data.remote.PivaGlobalScaleIndexConnector.matchMissingGlobalSitesAndSocials("wolframalpha math calculator", limit = 5)
        assertTrue("Expected WolframAlpha to match immediately", wolframMatch.websites.any { it.domain.contains("wolframalpha.com") })
    }

    @Test
    fun richSummaryProseParserHandlesCodeBlocksTablesNumberedStepsAnd28SourcePromptWindow() {
        val sampleSummary = """
            **Direct Answer**
            CSS Flexbox is a one-dimensional layout system [1] that aligns items cleanly inside containers.

            ```css
            .container {
              display: flex;
              justify-content: space-between;
            }
            ```

            | Property | Purpose |
            | --- | --- |
            | display: flex | Enables flex formatting context |
            | gap | Sets spacing between flex items |

            1. Add display flex to the parent container
            2. Configure alignment with align-items and justify-content
            ---
            • Supported in all modern browsers
        """.trimIndent()

        val blocks = com.example.ui.parseSummaryProseBlocks(sampleSummary)
        assertTrue("Must parse Heading block", blocks.any { it is com.example.ui.SummaryProseBlock.Heading && it.text == "Direct Answer" })
        assertTrue(
            "Must parse Paragraph block with [1] stripped",
            blocks.any { it is com.example.ui.SummaryProseBlock.Paragraph && it.text.contains("Flexbox") && !it.text.contains("[1]") }
        )
        assertTrue(
            "Must parse fenced CSS CodeBlock",
            blocks.any { it is com.example.ui.SummaryProseBlock.CodeBlock && it.language == "css" && it.code.contains("display: flex") }
        )
        assertTrue(
            "Must parse MarkdownTable with 2 rows",
            blocks.any { it is com.example.ui.SummaryProseBlock.MarkdownTable && it.headers == listOf("Property", "Purpose") && it.rows.size == 2 }
        )
        assertEquals(
            "Must parse 2 NumberedStep blocks",
            2,
            blocks.count { it is com.example.ui.SummaryProseBlock.NumberedStep }
        )
        assertTrue("Must parse Divider block", blocks.any { it is com.example.ui.SummaryProseBlock.Divider })
        assertTrue("Must parse Bullet block", blocks.any { it is com.example.ui.SummaryProseBlock.Bullet })

        // Verify grounded prompt keeps up to 28 crawled full-page chunks (not truncated at 16)
        val manyChunks = (1..26).map { idx ->
            com.example.data.remote.GroundedSourceChunk(
                index = idx,
                title = "Source Page $idx",
                url = "https://example$idx.org/article",
                snippet = "Full crawled article body content number $idx covering key verified details."
            )
        }
        val prompt = com.example.data.remote.PivaGroundedLlmVerifier.buildCrawlGroundedPrompt(
            query = "css flexbox",
            chunks = manyChunks,
            requireInlineBracketCitations = false
        )
        assertTrue("Grounded prompt must include chunk #24 beyond old 16-source cap", prompt.contains("[CRAWLED_SOURCE 24]"))
        assertTrue("Grounded prompt must include chunk #26", prompt.contains("[CRAWLED_SOURCE 26]"))
    }

    @Test
    fun highDomainAuthoritySitesAreAnchoredInPositions2And3WithDistinctDomains() {
        val score95 = ScoreBreakdown(
            bm25Score = 18.0, titleMatchBoost = 4.5, domainAuthority = 98.0, pageRankScore = 8.5,
            phraseProximityScore = 1.4, queryCoveragePercent = 100, trustScorePercent = 96,
            accuracyConfidencePercent = 95, totalScore = 95.0, matchedTerms = listOf("quantum", "computing")
        )
        val score86LowDa = ScoreBreakdown(
            bm25Score = 15.0, titleMatchBoost = 3.2, domainAuthority = 32.0, pageRankScore = 4.0,
            phraseProximityScore = 1.2, queryCoveragePercent = 85, trustScorePercent = 74,
            accuracyConfidencePercent = 82, totalScore = 86.0, matchedTerms = listOf("quantum", "computing")
        )
        val score82HighDa = ScoreBreakdown(
            bm25Score = 14.5, titleMatchBoost = 3.8, domainAuthority = 96.0, pageRankScore = 9.2,
            phraseProximityScore = 1.2, queryCoveragePercent = 90, trustScorePercent = 96,
            accuracyConfidencePercent = 94, totalScore = 82.0, matchedTerms = listOf("quantum", "computing")
        )
        val rankedInput = listOf(
            makeSite("pos1", "Quantum Computing Official Guide", "https://en.wikipedia.org/wiki/Quantum_computing", "en.wikipedia.org", "Quantum computing uses quantum mechanical phenomena.").copy(score = score95),
            makeSite("pos2_low", "Quantum Computing Quick Notes", "https://random-notes-blog.example/quantum", "random-notes-blog.example", "Quick personal blog notes on quantum computing.").copy(score = score86LowDa),
            makeSite("pos3_low", "Another Quantum Post", "https://hobby-forum.example/quantum-post", "hobby-forum.example", "Forum post discussing quantum computing ideas.").copy(score = score86LowDa),
            makeSite("pos4_high1", "Quantum Computing — Britannica", "https://www.britannica.com/technology/quantum-computer", "britannica.com", "Authoritative encyclopedia overview of quantum computing and qubits.").copy(score = score82HighDa),
            makeSite("pos5_high2", "Quantum Information Science — MIT", "https://mit.edu/research/quantum-computing", "mit.edu", "MIT research overview on scalable quantum computing systems.").copy(score = score82HighDa)
        )

        val anchored = PivaSearchRankerV6.promoteHighDomainAuthorityPositions2And3(
            ranked = rankedInput,
            hasExplicitSiteFilter = false
        )
        assertEquals("Position #1 must remain the top canonical winner", "en.wikipedia.org", anchored[0].domain)
        assertTrue(
            "Position #2 must be promoted to a high-DA site (DA >= 84), got: ${anchored[1].domain}",
            PivaSearchRankerV6.computeDomainAuthorityScore(anchored[1].domain) >= 84
        )
        assertTrue(
            "Position #3 must be promoted to a distinct high-DA site (DA >= 84), got: ${anchored[2].domain}",
            PivaSearchRankerV6.computeDomainAuthorityScore(anchored[2].domain) >= 84
        )
        assertEquals(
            "Top 3 positions must have 3 distinct domains",
            3,
            anchored.take(3).map { it.domain }.toSet().size
        )
    }

    @Test
    fun firecrawlConvertsHtmlToLlmMarkdownTablesCodeBlocksAndTracksChanges() {
        val html = """
            <!doctype html>
            <html lang="en">
            <head>
                <title>Firecrawl Kotlin Guide</title>
                <meta name="description" content="Convert live websites into clean LLM-ready Markdown and structured JSON." />
            </head>
            <body>
                <nav><a href="/login">Sign In</a></nav>
                <main>
                    <h1>Firecrawl Architecture</h1>
                    <p>Firecrawl strips navigation and outputs <strong>clean Markdown</strong> with <a href="/docs/api">API docs</a>.</p>
                    <pre><code class="language-kotlin">val res = PivaFirecrawlEngine.scrape(req)</code></pre>
                    <table>
                        <tr><th>Endpoint</th><th>Purpose</th></tr>
                        <tr><td>/v1/scrape</td><td>Single URL to Markdown</td></tr>
                        <tr><td>/v1/map</td><td>Discover all site URLs</td></tr>
                    </table>
                </main>
                <footer>Copyright Footer Boilerplate</footer>
            </body>
            </html>
        """.trimIndent()

        val parsed = com.example.data.remote.PivaFirecrawlEngine.parseHtmlToFirecrawlDocument(
            rawHtml = html,
            sourceUrl = "https://firecrawl.example.dev/guide",
            onlyMainContent = true
        )
        assertTrue("Title parsed", parsed.metadata.title == "Firecrawl Kotlin Guide")
        assertTrue("Markdown preserves H1", parsed.markdown.contains("# Firecrawl Architecture"))
        assertTrue("Markdown preserves bold", parsed.markdown.contains("**clean Markdown**"))
        assertTrue("Markdown preserves fenced Kotlin code", parsed.markdown.contains("```kotlin"))
        assertTrue("Markdown preserves table", parsed.markdown.contains("| Endpoint | Purpose |") && parsed.markdown.contains("/v1/scrape"))
        assertTrue("Main content strips footer boilerplate", !parsed.markdown.contains("Copyright Footer Boilerplate"))
        assertTrue("Resolves relative link", parsed.links.contains("https://firecrawl.example.dev/docs/api"))

        assertTrue(com.example.data.remote.PivaFirecrawlEngine.matchesPathGlobs("https://site.com/docs/api", listOf("/docs/*"), listOf("/admin/*")))
        assertFalse(com.example.data.remote.PivaFirecrawlEngine.matchesPathGlobs("https://site.com/admin/panel", listOf("/docs/*"), listOf("/admin/*")))

        val testUrl = "https://firecrawl.example.dev/change-test-${System.nanoTime()}"
        val diff1 = com.example.data.remote.PivaFirecrawlEngine.computeAndStoreChangeTracking(testUrl, "# V1\nHello world")
        val diff2 = com.example.data.remote.PivaFirecrawlEngine.computeAndStoreChangeTracking(testUrl, "# V1\nHello world")
        val diff3 = com.example.data.remote.PivaFirecrawlEngine.computeAndStoreChangeTracking(testUrl, "# V2\nHello world\nAdded pricing section")
        assertEquals(com.example.data.remote.PivaFirecrawlEngine.ChangeTrackingStatus.NEW, diff1.status)
        assertEquals(com.example.data.remote.PivaFirecrawlEngine.ChangeTrackingStatus.SAME, diff2.status)
        assertEquals(com.example.data.remote.PivaFirecrawlEngine.ChangeTrackingStatus.CHANGED, diff3.status)
        assertTrue("Changed diff must detect added lines", diff3.addedLinesCount >= 1)
    }

    @Test
    fun openClawNlpEngineExtractsEntitiesSentimentReadabilityAndSummary() {
        val sampleText = """
            Mozilla Firefox and Brave Browser introduced strong privacy shields in 2026 to block cross-site trackers and protect user data.
            Researchers at Stanford University reported a 42% improvement in page load speed and excellent security across modern mobile browsers.
            OpenClaw combines autonomous research agents, Firecrawl web scraping, and clean natural language processing for accurate summaries.
        """.trimIndent()

        val report = com.example.data.remote.PivaOpenClawAgentEngine.analyzeTextNlp(sampleText)
        assertTrue("Word count should be > 35", report.wordCount > 35)
        assertTrue("Flesch readability in 0..100", report.fleschReadingEase in 0..100)
        assertEquals("Positive sentiment expected", "Positive", report.sentimentLabel)
        assertTrue("Should detect named entities like 2026 or 42%", report.namedEntities.any { it.text == "2026" || it.text.contains("42%") })
        assertTrue("Should extract keyphrases", report.topKeyphrases.isNotEmpty())
        assertTrue("Should produce extractive summary sentences", report.extractiveSummary.isNotEmpty())
    }

    @Test
    fun pivaSiteIntelligenceAndNativeAiModesWorkWithoutThirdPartyBranding() {
        val shopHtml = """
            <!doctype html>
            <html lang="en">
            <head>
                <title>Piva Pro Mechanical Keyboard — Official Store</title>
                <meta name="description" content="Precision wireless mechanical keyboard with hot-swappable switches and long battery life." />
                <link rel="canonical" href="https://store.pivabrowser.org/keyboard" />
                <script id="__NEXT_DATA__" type="application/json">{"props":{}}</script>
                <script type="application/ld+json">{"@type":"Product","offers":{"price":"199.99","availability":"https://schema.org/InStock"}}</script>
            </head>
            <body>
                <main>
                    <h1>Piva Pro Mechanical Keyboard</h1>
                    <h2>Specifications & Pricing</h2>
                    <p>Available today for $199.99 and currently In Stock with worldwide express shipping. Contact support@pivabrowser.org or follow <a href="https://github.com/pivabrowser">GitHub</a>.</p>
                </main>
            </body>
            </html>
        """.trimIndent()

        val parsed = com.example.data.remote.PivaFirecrawlEngine.parseHtmlToFirecrawlDocument(
            rawHtml = shopHtml,
            sourceUrl = "https://store.pivabrowser.org/keyboard",
            onlyMainContent = true
        )
        val intel = parsed.siteIntelligence
        assertTrue("SiteIntelligenceReport must be populated", intel != null)
        assertTrue("Must detect Next.js/React stack", intel!!.detectedTechnologies.contains("Next.js"))
        assertTrue("Must detect Schema.org JSON-LD", intel.hasStructuredData)
        assertTrue("Must detect price $199.99", intel.detectedPrices.any { it.contains("199.99") })
        assertEquals("Must detect product availability", "In Stock", intel.productAvailability)
        assertTrue("Must extract public contact email", intel.contactEmails.contains("support@pivabrowser.org"))
        assertTrue("Must detect social/GitHub profile link", intel.socialProfiles.any { it.contains("github.com") })

        // Verify all 14 Piva AI specialized modes exist and expose zero third-party brand labels in names
        val skills = com.example.data.remote.PivaOpenClawAgentEngine.DEFAULT_SKILLS
        assertTrue("Must include at least 14 specialized Piva AI modes", skills.size >= 14)
        assertTrue(
            "User-facing skill names must use native Piva naming (no OpenClaw/Firecrawl labels)",
            skills.none { it.name.contains("Firecrawl", ignoreCase = true) || it.name.contains("OpenClaw", ignoreCase = true) }
        )

        // Verify direct live browser opens by default (no forced summarized preview unless real renderer crash)
        com.example.ui.SafeWebViewSupport.resetRendererCrashLatchForTest()
        assertFalse(
            "Live interactive browser must open directly by default",
            com.example.ui.SafeWebViewSupport.isWebViewRendererUnsafe()
        )
    }
}
