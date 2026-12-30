package com.example

import com.example.data.PivaMultiDocSummarizerEngine
import com.example.data.PivaMultiDocSummarizerEngine.SourceDocumentForSummary
import com.example.data.remote.PivaAiStudioEngine
import com.example.data.remote.PivaLiveWebSearchCrawler
import com.example.data.remote.PivaUploadedDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PivaMultiDocSummarizerAndCrawlerTest {

    @Before
    fun setUp() {
        PivaLiveWebSearchCrawler.clearPageCacheForTest()
        PivaMultiDocSummarizerEngine.clearSummaryCacheForTest()
    }

    @Test
    fun multiDocSummarizerReadsFullMultiSourcePagesAndRejectsBoilerplate() {
        val sources = listOf(
            SourceDocumentForSummary(
                citationIndex = 1,
                title = "Mount Everest - Wikipedia",
                domain = "en.wikipedia.org",
                url = "https://en.wikipedia.org/wiki/Mount_Everest",
                platform = "Wikipedia",
                sourceType = "encyclopedia",
                trustScore = 96,
                authorityWeight = 1.4,
                isFullPageRead = true,
                textBlocks = listOf(
                    "We use cookies to improve your experience. Accept all cookies to continue reading.",
                    "Mount Everest is Earth's highest mountain above sea level, located in the Mahalangur Himal sub-range of the Himalayas.",
                    "The China-Nepal border runs across its summit point, and its elevation of 8,848.86 meters was most recently established in 2020 by the Chinese and Nepali authorities.",
                    "Everest attracts many climbers, including highly experienced mountaineers using two main climbing routes from southeast Nepal and north Tibet."
                ),
                keyFacts = listOf("Elevation: 8,848.86 m", "Range: Mahalangur Himal, Himalayas")
            ),
            SourceDocumentForSummary(
                citationIndex = 2,
                title = "Mount Everest | Height, Location & Facts | Britannica",
                domain = "britannica.com",
                url = "https://www.britannica.com/place/Mount-Everest",
                platform = "Britannica",
                sourceType = "encyclopedia",
                trustScore = 94,
                authorityWeight = 1.35,
                isFullPageRead = true,
                textBlocks = listOf(
                    "Mount Everest rises to 8,848.86 meters on the crest of the Great Himalayas between Nepal and the Tibet Autonomous Region of China.",
                    "Tenzing Norgay and Edmund Hillary made the first verified ascent of Mount Everest on May 29, 1953, via the South Col route.",
                    "Read more about climbing permits and truncated snippet stub..."
                )
            ),
            SourceDocumentForSummary(
                citationIndex = 3,
                title = "Himalayan Mountaineering Climate Study",
                domain = "nature.com",
                url = "https://www.nature.com/articles/everest-glaciers",
                platform = "Nature",
                sourceType = "research",
                trustScore = 92,
                authorityWeight = 1.25,
                isFullPageRead = true,
                textBlocks = listOf(
                    "High-altitude glaciers around Mount Everest have experienced accelerated thinning over the past three decades due to regional warming.",
                    "Automated weather stations installed near the South Col record extreme jet-stream winds exceeding 150 kilometers per hour in winter."
                )
            )
        )

        val result = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "Mount Everest height and facts",
            sources = sources
        )

        assertTrue("Overview should be substantial and informative", result.overviewParagraph.length >= 160)
        assertTrue("Overview should mention 8,848.86 meters", result.overviewParagraph.contains("8,848.86"))
        assertFalse("Overview must reject cookie boilerplate", result.overviewParagraph.contains("Accept all cookies", ignoreCase = true))
        assertFalse("Overview must reject truncated ellipsis stubs", result.overviewParagraph.contains("snippet stub..."))
        assertTrue("Should produce non-overlapping executive takeaways", result.keyBulletPoints.size >= 3)
        assertTrue("Should attach inline citations to claims", result.inlineCitedClaims.size >= 3)
        assertEquals(3, result.pagesReadCount)
        assertEquals(3, result.fullPagesReadCount)
        assertTrue("Consensus score should reflect corroborated sources", result.consensusPercent >= 70)
        assertTrue("Verdict should report pages read", result.factCheckVerdict.contains("3"))

        // Second call with identical sources should return consistent cached synthesis
        val cachedResult = PivaMultiDocSummarizerEngine.summarizeMultiDocumentSources(
            query = "Mount Everest height and facts",
            sources = sources
        )
        assertEquals(result.overviewParagraph, cachedResult.overviewParagraph)
    }

    @Test
    fun lexRankGraphCentralityElevatesConsensusHubSentence() {
        val tokenVectors = listOf(
            mapOf("solar" to 1.0, "battery" to 1.0, "grid" to 1.0, "storage" to 1.0, "renewable" to 1.0, "energy" to 1.0),
            mapOf("solar" to 1.0, "grid" to 1.0, "renewable" to 1.0, "energy" to 1.0, "capacity" to 1.0, "growth" to 1.0),
            mapOf("battery" to 1.0, "storage" to 1.0, "renewable" to 1.0, "energy" to 1.0, "stabilizes" to 1.0, "grid" to 1.0),
            mapOf("medieval" to 1.0, "castle" to 1.0, "architecture" to 1.0, "stone" to 1.0, "fortress" to 1.0)
        )
        val scores = PivaMultiDocSummarizerEngine.computeLexRankGraphCentrality(tokenVectors)
        assertEquals(4, scores.size)
        assertTrue(
            "Corroborated renewable-energy hub sentence should outrank unrelated outlier",
            scores[0] > scores[3] && scores[1] > scores[3] && scores[2] > scores[3]
        )
    }

    @Test
    fun crawlerPrunesNavLinkMenusKeepsFactualBulletsAndStripsTrackers() {
        val html = """
            <!doctype html>
            <html lang="en">
            <head>
                <title>Quantum Computing Guide</title>
                <meta name="author" content="Dr. Elena Vance" />
                <meta name="description" content="Comprehensive guide to quantum computing architectures, qubits, and error correction." />
            </head>
            <body>
                <article>
                    <h1>Quantum Computing Overview</h1>
                    <p>Quantum computers use quantum bits called qubits that can exist in superposition states to solve specialized computational problems.</p>
                    <p>Superconducting circuits and trapped ions are currently the two leading hardware modalities for building fault-tolerant quantum processors.</p>
                    <img src="https://quantum.example.org/qubit-chip.png" alt="Superconducting 105-qubit processor chip diagram" />
                    <ul>
                        <li><a href="https://example.com/nav1">Home</a> <a href="https://example.com/nav2">About</a> <a href="https://example.com/nav3">Contact</a> <a href="https://example.com/nav4">Pricing</a></li>
                        <li>Surface code quantum error correction suppresses logical error rates as physical qubit grids scale beyond one thousand qubits.</li>
                    </ul>
                    <a href="https://docs.example.org/quantum-sdk?utm_source=newsletter&fbclid=12345&version=2">Quantum SDK Reference</a>
                    <a href="https://docs.example.org/whitepaper-2026.pdf">Download Whitepaper PDF</a>
                </article>
            </body>
            </html>
        """.trimIndent()

        val beforeVersion = PivaLiveWebSearchCrawler.getSnapshotCacheVersion()
        val snap = PivaLiveWebSearchCrawler.extractLivePageSnapshot(
            url = "https://quantum.example.org/guide?utm_campaign=launch",
            html = html,
            rawQuery = "quantum computing qubits"
        )

        assertTrue("Snapshot version should increment after caching", PivaLiveWebSearchCrawler.getSnapshotCacheVersion() > beforeVersion)
        assertTrue("Factual bullet should be extracted", snap.fullCleanText.contains("Surface code quantum error correction"))
        assertFalse("Pure nav link list item should be pruned", snap.fullCleanText.contains("Home About Contact Pricing"))
        assertEquals("Dr. Elena Vance", snap.authorByline)
        assertTrue("Content SHA-256 fingerprint should be populated", snap.contentSha256.length == 32)
        assertTrue("Reading time should be at least 1 minute", snap.readingTimeMinutes >= 1)
        assertTrue(
            "Scrapy Images Pipeline should capture img alt caption",
            snap.imageCaptions.any { (_, caption) -> caption.contains("105-qubit processor") }
        )
        assertTrue(
            "Document discovery should detect linked PDF whitepaper",
            snap.discoveredDocumentUrls.any { (a, b) -> a.endsWith(".pdf") || b.endsWith(".pdf") }
        )
        assertEquals("PDF", PivaLiveWebSearchCrawler.classifyDocumentFormat("https://example.org/report.pdf?dl=1"))
        assertEquals("DOCX", PivaLiveWebSearchCrawler.classifyDocumentFormat("https://example.org/spec.docx"))
        assertTrue(
            "Outbound link should strip utm_source and fbclid while preserving real query params",
            snap.outboundUrls.any { (_, href) ->
                href == "https://docs.example.org/quantum-sdk?version=2"
            }
        )

        // YaCy-style inverted passage lookup should immediately find this crawled snapshot
        val recalled = PivaLiveWebSearchCrawler.queryCrawledSnapshots("quantum computing qubits", limit = 5)
        assertTrue("Inverted passage index should recall freshly crawled page", recalled.any { it.canonicalUrl == snap.canonicalUrl })
    }

    @Test
    fun crawlerExtractsJsonLdArticleBodyAndNuxtHydrationAndRobotsCrawlDelay() {
        val jsShellHtml = """
            <html>
            <head>
                <title>Modern Web Crawler Architecture</title>
                <script type="application/ld+json">
                {
                    "@type": "TechArticle",
                    "headline": "Modern Web Crawler Architecture",
                    "articleBody": "Distributed web crawlers combine per-host politeness queues with conditional ETag requests and inverted passage indexing for high throughput."
                }
                </script>
            </head>
            <body>
                <div id="app">Enable JavaScript to run this app.</div>
                <script>window.__NUXT__ = {"summary": "Firecrawl and Crawl4AI convert dynamic web documents into clean markdown optimized for downstream retrieval and summarization."};</script>
            </body>
            </html>
        """.trimIndent()

        val snap = PivaLiveWebSearchCrawler.extractLivePageSnapshot(
            url = "https://crawler.example.dev/architecture",
            html = jsShellHtml,
            rawQuery = "web crawler architecture"
        )

        assertEquals("js_fallback", snap.renderMode)
        assertTrue("Should extract JSON-LD articleBody", snap.fullCleanText.contains("conditional ETag requests"))
        assertTrue("Should extract __NUXT__ hydrated summary", snap.fullCleanText.contains("clean markdown optimized"))

        val robotsTxt = """
            User-agent: *
            Crawl-delay: 1.5
            Disallow: /private
        """.trimIndent()
        assertEquals(1500L, PivaLiveWebSearchCrawler.parseRobotsCrawlDelayMs(robotsTxt))
        assertEquals("https://docs.example.dev/llms.txt", PivaLiveWebSearchCrawler.discoverLlmsTxtUrl("https://docs.example.dev/api/v2"))
        assertNotNull(PivaLiveWebSearchCrawler.getCachedSnapshot("https://crawler.example.dev/architecture?utm_medium=social"))
    }

    @Test
    fun pivaAiStudioExtractsDocxRetrievesRagChunksAndBuildsVideoSrt() {
        // 1. Verify OpenXML DOCX text extraction without third-party Apache POI bloat
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("word/document.xml"))
            zos.write(
                """
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>
                    <w:p><w:r><w:t>Piva AI Quarterly Revenue grew 42% year over year.</w:t></w:r></w:p>
                    <w:p><w:r><w:t>Operating margin expanded to 28.5% across cloud search and AI Studio.</w:t></w:r></w:p>
                  </w:body>
                </w:document>
                """.trimIndent().toByteArray()
            )
            zos.closeEntry()
        }
        val extractedDocx = PivaAiStudioEngine.extractOpenXmlOfficeText(
            ByteArrayInputStream(baos.toByteArray()),
            "docx"
        )
        assertTrue("DOCX extractor should preserve revenue fact", extractedDocx.contains("42% year over year"))
        assertTrue("DOCX extractor should preserve operating margin", extractedDocx.contains("28.5%"))

        // 2. Verify Haystack/LlamaIndex BM25 chunk retrieval across multiple uploaded docs
        val doc1 = PivaUploadedDocument(
            id = "doc_1",
            displayName = "Q4_Financials.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            fileTypeLabel = "DOCX",
            extractedText = extractedDocx,
            chunks = listOf(
                "Piva AI Quarterly Revenue grew 42% year over year.",
                "Operating margin expanded to 28.5% across cloud search and AI Studio."
            ),
            pageCount = 1,
            wordCount = 20
        )
        val doc2 = PivaUploadedDocument(
            id = "doc_2",
            displayName = "Travel_Policy.txt",
            mimeType = "text/plain",
            fileTypeLabel = "TXT",
            extractedText = "Employees may reimburse economy flights and hotel stays up to 250 USD per night.",
            chunks = listOf("Employees may reimburse economy flights and hotel stays up to 250 USD per night."),
            pageCount = 1,
            wordCount = 14
        )
        val topChunks = PivaAiStudioEngine.retrieveRelevantDocumentChunks(
            query = "What was the operating margin and revenue growth?",
            documents = listOf(doc1, doc2),
            maxChunks = 2
        )
        assertEquals("Q4_Financials.docx", topChunks.first().first)

        // 3. Verify Video Director JSON storyboard parsing & SRT subtitle generation
        val sampleJson = """
            {
              "title": "Himalayan Sunrise Timelapse",
              "scenes": [
                {
                  "sceneNumber": 1,
                  "durationSeconds": 5,
                  "visualPrompt": "Golden alpenglow illuminating Everest peaks",
                  "cameraMotion": "Slow aerial drone push-in",
                  "narration": "Dawn breaks silently across the highest ridge on Earth."
                },
                {
                  "sceneNumber": 2,
                  "durationSeconds": 4,
                  "visualPrompt": "Prayer flags fluttering in crisp mountain wind",
                  "cameraMotion": "Low-angle tracking dolly",
                  "narration": "Below the summit, vibrant banners greet the morning light."
                }
              ]
            }
        """.trimIndent()
        val (title, scenes) = PivaAiStudioEngine.parseVideoStoryboardJson(sampleJson, "Himalayan sunrise")
        assertEquals("Himalayan Sunrise Timelapse", title)
        assertEquals(2, scenes.size)
        val srt = PivaAiStudioEngine.buildSrtSubtitles(scenes)
        assertTrue("SRT should format first cue at 00:00:00,000 --> 00:00:05,000", srt.contains("00:00:00,000 --> 00:00:05,000"))
        assertTrue("SRT should format second cue at 00:00:05,000 --> 00:00:09,000", srt.contains("00:00:05,000 --> 00:00:09,000"))

        // 4. Verify AI Design & Poster (Free) structured Gemini vector JSON parser
        val designJson = """
            {
              "headline": "HIMALAYAN SUMMIT",
              "subtitle": "Minimalist geometric expedition poster",
              "badgeText": "PIVA DESIGN",
              "bgStartHex": "#0B1120",
              "bgEndHex": "#1E3A8A",
              "accentHex": "#38BDF8",
              "textHex": "#F8FAFC",
              "shapes": [
                {
                  "shapeType": "triangle",
                  "colorHex": "#10B981",
                  "opacity": 0.85,
                  "cx": 0.5,
                  "cy": 0.45,
                  "width": 0.55,
                  "height": 0.42,
                  "rotationDeg": 0.0
                },
                {
                  "shapeType": "ring",
                  "colorHex": "#F59E0B",
                  "opacity": 0.9,
                  "cx": 0.72,
                  "cy": 0.25,
                  "width": 0.2,
                  "height": 0.2,
                  "rotationDeg": 15.0
                }
              ]
            }
        """.trimIndent()
        val parsedDesign = PivaAiStudioEngine.parseVectorDesignJson(designJson, "Mountain poster")
        assertEquals("HIMALAYAN SUMMIT", parsedDesign.headline)
        assertEquals("#0B1120", parsedDesign.bgStartHex)
        assertEquals("#38BDF8", parsedDesign.accentHex)
        assertEquals(2, parsedDesign.shapes.size)
        assertEquals("triangle", parsedDesign.shapes[0].shapeType)
        assertEquals("ring", parsedDesign.shapes[1].shapeType)
    }
}
