package com.example.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * User-selectable Search Engine Providers (Piva Private, Google, Bing, DuckDuckGo, Brave, Yahoo, Ecosia, etc.)
 * with authentic domain branding, live search URL builders, and SearXNG/Whoogle-style !bang shortcuts.
 */
enum class SearchEngineProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val domain: String,
    val brandColorHex: Long,
    val bangShortcut: String,
    val searchUrlTemplate: String,
    val tagline: String
) {
    PIVA_PRIVATE(
        id = "piva",
        displayName = "Piva Search (Private)",
        shortName = "Piva",
        domain = "piva.search",
        brandColorHex = 0xFF0EA5E9,
        bangShortcut = "!piva",
        searchUrlTemplate = "https://en.wikipedia.org/w/index.php?search={q}",
        tagline = "4-Stage BM25 + Adam Self-Trained LTR + Live Crawler"
    ),
    GOOGLE(
        id = "google",
        displayName = "Google Search",
        shortName = "Google",
        domain = "google.com",
        brandColorHex = 0xFF4285F4,
        bangShortcut = "!g",
        searchUrlTemplate = "https://www.google.com/search?q={q}",
        tagline = "Live Google Web Search + Piva Privacy Shield"
    ),
    BING(
        id = "bing",
        displayName = "Microsoft Bing",
        shortName = "Bing",
        domain = "bing.com",
        brandColorHex = 0xFF008373,
        bangShortcut = "!b",
        searchUrlTemplate = "https://www.bing.com/search?q={q}",
        tagline = "Live Bing Search Index + Multi-Source Summary"
    ),
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        shortName = "DuckDuckGo",
        domain = "duckduckgo.com",
        brandColorHex = 0xFFDE5833,
        bangShortcut = "!ddg",
        searchUrlTemplate = "https://duckduckgo.com/?q={q}",
        tagline = "Privacy-First DuckDuckGo Search"
    ),
    BRAVE_SEARCH(
        id = "brave",
        displayName = "Brave Search",
        shortName = "Brave",
        domain = "search.brave.com",
        brandColorHex = 0xFFFB542B,
        bangShortcut = "!br",
        searchUrlTemplate = "https://search.brave.com/search?q={q}",
        tagline = "Independent Brave Web Index"
    ),
    YAHOO(
        id = "yahoo",
        displayName = "Yahoo Search",
        shortName = "Yahoo",
        domain = "yahoo.com",
        brandColorHex = 0xFF6001D2,
        bangShortcut = "!y",
        searchUrlTemplate = "https://search.yahoo.com/search?p={q}",
        tagline = "Yahoo Web & News Portal"
    ),
    ECOSIA(
        id = "ecosia",
        displayName = "Ecosia",
        shortName = "Ecosia",
        domain = "ecosia.org",
        brandColorHex = 0xFF2E7D32,
        bangShortcut = "!ec",
        searchUrlTemplate = "https://www.ecosia.org/search?q={q}",
        tagline = "Eco-Friendly Web Search"
    ),
    WIKIPEDIA(
        id = "wikipedia",
        displayName = "Wikipedia",
        shortName = "Wikipedia",
        domain = "en.wikipedia.org",
        brandColorHex = 0xFF3366CC,
        bangShortcut = "!w",
        searchUrlTemplate = "https://en.wikipedia.org/w/index.php?search={q}",
        tagline = "Free Open Encyclopedia"
    ),
    GITHUB(
        id = "github",
        displayName = "GitHub Code",
        shortName = "GitHub",
        domain = "github.com",
        brandColorHex = 0xFF24292F,
        bangShortcut = "!gh",
        searchUrlTemplate = "https://github.com/search?q={q}",
        tagline = "Open-Source Repositories & Code"
    ),
    GOOGLE_SCHOLAR(
        id = "scholar",
        displayName = "Google Scholar",
        shortName = "Scholar",
        domain = "scholar.google.com",
        brandColorHex = 0xFF1A73E8,
        bangShortcut = "!gs",
        searchUrlTemplate = "https://scholar.google.com/scholar?q={q}",
        tagline = "Peer-Reviewed Academic Papers"
    );

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return searchUrlTemplate.replace("{q}", encoded)
    }

    companion object {
        private const val PREFS_NAME = "piva_search_engine_prefs_v1"

        fun fromId(id: String?): SearchEngineProvider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PIVA_PRIVATE

        fun loadSavedEngine(context: Context): SearchEngineProvider {
            return runCatching {
                val id = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("selected_engine_id", PIVA_PRIVATE.id)
                fromId(id)
            }.getOrDefault(PIVA_PRIVATE)
        }

        fun saveSelectedEngine(context: Context?, provider: SearchEngineProvider) {
            if (context == null) return
            runCatching {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("selected_engine_id", provider.id)
                    .apply()
            }
        }

        fun loadDirectWebViewPreference(context: Context): Boolean {
            return runCatching {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean("direct_engine_webview", false)
            }.getOrDefault(false)
        }

        fun saveDirectWebViewPreference(context: Context?, enabled: Boolean) {
            if (context == null) return
            runCatching {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("direct_engine_webview", enabled)
                    .apply()
            }
        }

        /**
         * Detects SearXNG/Whoogle-style bang shortcuts (!g, !b, !ddg, !br, !w, !gh, !gs)
         * and returns the matched provider + stripped query if present.
         */
        fun detectBangOverride(rawQuery: String): Pair<SearchEngineProvider, String>? {
            val trimmed = rawQuery.trim()
            if (!trimmed.contains("!")) return null
            val tokens = trimmed.split(Regex("\\s+"))
            for (tok in tokens) {
                val matched = entries.firstOrNull { it.bangShortcut.equals(tok, ignoreCase = true) }
                if (matched != null) {
                    val remaining = tokens.filterNot { it.equals(tok, ignoreCase = true) }.joinToString(" ").trim()
                    return matched to remaining
                }
            }
            return null
        }
    }
}

data class WebsiteScanCheckItem(
    val label: String,
    val passed: Boolean,
    val detail: String
)

data class WebsiteDeepScanReport(
    val submittedUrl: String,
    val canonicalUrl: String,
    val domain: String,
    val httpStatusCode: Int,
    val responseTimeMs: Long,
    val isHttps: Boolean,
    val title: String,
    val metaDescription: String,
    val ogImageUrl: String,
    val headingsOutline: List<String>,
    val wordCount: Int,
    val readabilityMarkdown: String,
    val robotsStatus: String,
    val robotsAllowed: Boolean,
    val discoveredSitemaps: List<String>,
    val internalLinksCount: Int,
    val externalLinksCount: Int,
    val seoHealthScore: Int,
    val checklist: List<WebsiteScanCheckItem>,
    val indexedDocuments: List<CloudSearchDocument>,
    val scannedAtLabel: String = "Scanned Live Just Now"
)

/**
 * Crawl4AI + Mozilla Readability inspired Website Deep Scanner & User Site Indexer.
 * Scans any user-submitted URL live: validates HTTPS, RFC-9309 robots.txt, meta/OpenGraph tags,
 * headings, Readability Markdown extraction, SEO indexability score, and indexes the site + internal subpages.
 */
object PivaWebsiteDeepScanner {

    suspend fun scanAndIndexWebsite(
        rawUrlInput: String,
        crawlInternalSubpages: Boolean = true,
        userId: String = ""
    ): WebsiteDeepScanReport = withContext(Dispatchers.IO) {
        val normalizedInput = rawUrlInput.trim().let {
            if (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) it
            else "https://$it"
        }
        val canonical = PivaSearchBotEngine.normalizeCanonicalUrl(normalizedInput)
        val domain = PivaSearchBotEngine.extractDomain(canonical).ifBlank { "unknown-host" }
        val isHttps = canonical.startsWith("https://", ignoreCase = true)

        val startMs = System.currentTimeMillis()
        val robotsPolicy = PivaMultiThreadedFrontierCrawler.fetchOrGetRobotsPolicy(domain)
        val path = runCatching { URI(canonical).rawPath.ifBlank { "/" } }.getOrDefault("/")
        val robotsAllowed = robotsPolicy.isPathAllowed(path)

        var httpCode = 0
        var htmlBody = ""
        try {
            val conn = (URL(canonical).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", PivaSearchBotEngine.USER_AGENT)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            }
            httpCode = conn.responseCode
            val stream = if (httpCode in 200..399) conn.inputStream else conn.errorStream
            htmlBody = stream?.bufferedReader()?.use { it.readText().take(240_000) }.orEmpty()
        } catch (_: Exception) {
            httpCode = 0
        }
        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

        val title = extractTagContent(htmlBody, "title")
            .ifBlank { extractMetaContent(htmlBody, "og:title") }
            .ifBlank { domain }
        val metaDesc = extractMetaContent(htmlBody, "description")
            .ifBlank { extractMetaContent(htmlBody, "og:description") }
        val ogImage = extractMetaContent(htmlBody, "og:image")
        val canonicalTag = Regex("<link[^>]*rel=[\"']canonical[\"'][^>]*href=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
            .find(htmlBody)?.groupValues?.get(1)?.trim().orEmpty()
        val finalCanonical = if (canonicalTag.startsWith("http")) {
            PivaSearchBotEngine.normalizeCanonicalUrl(canonicalTag)
        } else {
            canonical
        }

        val headings = Regex("<h[1-3][^>]*>(.*?)</h[1-3]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(htmlBody)
            .map { stripTags(it.groupValues[1]).trim() }
            .filter { it.length in 3..140 }
            .distinct()
            .take(12)
            .toList()

        val paragraphs = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .findAll(htmlBody)
            .map { stripTags(it.groupValues[1]).trim() }
            .filter { it.length >= 35 }
            .distinct()
            .take(14)
            .toList()

        val cleanPlainText = if (paragraphs.isNotEmpty()) {
            paragraphs.joinToString("\n\n")
        } else {
            stripTags(
                htmlBody
                    .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<nav[\\s\\S]*?</nav>", RegexOption.IGNORE_CASE), " ")
            ).take(2200)
        }
        val wordCount = cleanPlainText.split(Regex("\\s+")).count { it.length > 1 }

        val readabilityMarkdown = buildString {
            appendLine("# $title")
            if (metaDesc.isNotBlank()) {
                appendLine()
                appendLine("> $metaDesc")
            }
            if (headings.isNotEmpty()) {
                appendLine()
                appendLine("## Key Page Sections")
                headings.take(6).forEach { appendLine("- $it") }
            }
            if (paragraphs.isNotEmpty()) {
                appendLine()
                appendLine("## Extracted Clean Content")
                paragraphs.take(4).forEach {
                    appendLine(it)
                    appendLine()
                }
            }
        }.trim()

        // Extract internal & external hyperlinks
        val baseUri = runCatching { URI(finalCanonical) }.getOrNull()
        val allLinks = Regex("href=[\"']([^\"'#]+)[\"']", RegexOption.IGNORE_CASE)
            .findAll(htmlBody)
            .mapNotNull { m ->
                val rawHref = m.groupValues[1].trim()
                if (rawHref.startsWith("javascript:", true) || rawHref.startsWith("mailto:", true)) return@mapNotNull null
                runCatching {
                    val resolved = baseUri?.resolve(rawHref)?.toString() ?: rawHref
                    if (resolved.startsWith("http://") || resolved.startsWith("https://")) {
                        PivaSearchBotEngine.normalizeCanonicalUrl(resolved)
                    } else null
                }.getOrNull()
            }
            .distinct()
            .toList()

        val internalLinks = allLinks.filter { link ->
            val linkHost = PivaSearchBotEngine.extractDomain(link)
            linkHost.equals(domain, ignoreCase = true) &&
                !link.equals(finalCanonical, ignoreCase = true) &&
                !link.endsWith(".css", true) && !link.endsWith(".js", true) &&
                !link.endsWith(".png", true) && !link.endsWith(".jpg", true) && !link.endsWith(".svg", true)
        }
        val externalLinksCount = (allLinks.size - internalLinks.size).coerceAtLeast(0)

        // Build SEO & Indexability checklist (0..100)
        val checks = listOf(
            WebsiteScanCheckItem(
                label = "HTTPS / TLS Security",
                passed = isHttps,
                detail = if (isHttps) "Encrypted HTTPS endpoint verified" else "Upgrade from HTTP to HTTPS for higher Piva Trust Rank"
            ),
            WebsiteScanCheckItem(
                label = "HTTP Reachability & Speed",
                passed = httpCode in 200..299,
                detail = if (httpCode in 200..299) "HTTP $httpCode OK in ${elapsedMs}ms" else "HTTP $httpCode (${elapsedMs}ms) — check server availability"
            ),
            WebsiteScanCheckItem(
                label = "RFC-9309 robots.txt Indexable",
                passed = robotsAllowed,
                detail = "${robotsPolicy.statusNote} • Path '$path' ${if (robotsAllowed) "ALLOWED" else "DISALLOWED"}"
            ),
            WebsiteScanCheckItem(
                label = "Title Tag Quality",
                passed = title.length in 10..70,
                detail = "Title (${title.length} chars): ${title.take(65)}"
            ),
            WebsiteScanCheckItem(
                label = "Meta / OpenGraph Description",
                passed = metaDesc.length >= 45,
                detail = if (metaDesc.isNotBlank()) "${metaDesc.length} chars extracted" else "Missing <meta name=\"description\"> — add 120–160 chars"
            ),
            WebsiteScanCheckItem(
                label = "Structured Headings (H1–H3)",
                passed = headings.isNotEmpty(),
                detail = if (headings.isNotEmpty()) "${headings.size} semantic headings detected" else "No H1–H3 headings found"
            ),
            WebsiteScanCheckItem(
                label = "Content Depth & Readability",
                passed = wordCount >= 60,
                detail = "$wordCount clean indexable words • ${internalLinks.size} internal links"
            )
        )

        val passedCount = checks.count { it.passed }
        val healthScore = ((passedCount.toDouble() / checks.size.toDouble()) * 100.0).roundToInt().coerceIn(15, 100)

        val primarySnippet = metaDesc.ifBlank {
            paragraphs.firstOrNull()?.take(320) ?: cleanPlainText.take(320).ifBlank { "Live scanned website: $title ($domain)" }
        }
        val primaryDoc = CloudSearchDocument(
            id = "scan_${finalCanonical.hashCode()}",
            userId = userId,
            url = finalCanonical,
            canonicalUrl = finalCanonical,
            title = title,
            snippet = primarySnippet,
            domain = domain,
            platform = "user_indexed_site",
            sourceType = "web",
            authorOrHandle = "User Submitted & Scanned ($healthScore/100 SEO)",
            keywords = (PivaSearchBotEngine.extractKeywords(title, primarySnippet) + headings.take(3)).distinct().take(12),
            summaryPoints = (headings.take(4) + listOf("SEO Health Score: $healthScore/100 • $wordCount words • HTTP $httpCode")).distinct(),
            contentHash = PivaSearchBotEngine.computeSha256ContentHash("$finalCanonical|$title|$primarySnippet"),
            scores = DocumentScores(
                relevance = 92,
                authority = healthScore.coerceIn(72, 96),
                freshness = 100,
                trustScore = if (isHttps) healthScore.coerceIn(78, 97) else 68,
                finalRankScore = healthScore.coerceIn(76, 98)
            )
        )

        val collectedDocs = mutableListOf(primaryDoc)

        // Optionally crawl up to 4 internal subpages in parallel so user's whole site gets indexed!
        if (crawlInternalSubpages && robotsAllowed && internalLinks.isNotEmpty()) {
            val subDocs = coroutineScope {
                internalLinks.take(4).map { subUrl ->
                    async(Dispatchers.IO) {
                        fetchQuickSubpageDoc(subUrl, domain, userId)
                    }
                }.awaitAll().filterNotNull()
            }
            collectedDocs.addAll(subDocs)
        }

        // Also push primary & subpage URLs into the multi-threaded URL frontier for ongoing 24/7 refresh
        internalLinks.take(8).forEach { sub ->
            PivaMultiThreadedFrontierCrawler.enqueueUrl(
                rawUrl = sub,
                sector = GlobalKnowledgeSector.ALL_SECTORS,
                priority = 90,
                depth = 1,
                discoveredFrom = "user_site_scanner"
            )
        }

        WebsiteDeepScanReport(
            submittedUrl = rawUrlInput.trim(),
            canonicalUrl = finalCanonical,
            domain = domain,
            httpStatusCode = httpCode,
            responseTimeMs = elapsedMs,
            isHttps = isHttps,
            title = title,
            metaDescription = metaDesc,
            ogImageUrl = ogImage,
            headingsOutline = headings,
            wordCount = wordCount,
            readabilityMarkdown = readabilityMarkdown,
            robotsStatus = robotsPolicy.statusNote,
            robotsAllowed = robotsAllowed,
            discoveredSitemaps = robotsPolicy.sitemapUrls,
            internalLinksCount = internalLinks.size,
            externalLinksCount = externalLinksCount,
            seoHealthScore = healthScore,
            checklist = checks,
            indexedDocuments = collectedDocs.distinctBy { it.canonicalUrl }
        )
    }

    private fun fetchQuickSubpageDoc(url: String, domain: String, userId: String): CloudSearchDocument? {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3500
                readTimeout = 3500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", PivaSearchBotEngine.USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText().take(90_000) }
            val title = extractTagContent(body, "title").ifBlank { url.substringAfterLast("/").ifBlank { domain } }
            val desc = extractMetaContent(body, "description").ifBlank {
                Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(body)?.groupValues?.get(1)?.let { stripTags(it) }?.take(260)
                    ?: "Indexed subpage of $domain: $title"
            }
            CloudSearchDocument(
                id = "scan_sub_${url.hashCode()}",
                userId = userId,
                url = url,
                canonicalUrl = url,
                title = title,
                snippet = desc.take(320),
                domain = domain,
                platform = "user_indexed_site",
                sourceType = "web",
                authorOrHandle = "Piva Site Scanner Subpage",
                keywords = PivaSearchBotEngine.extractKeywords(title, desc),
                contentHash = PivaSearchBotEngine.computeSha256ContentHash("$url|$title"),
                scores = DocumentScores(relevance = 86, authority = 84, freshness = 99, trustScore = 88, finalRankScore = 88)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTagContent(html: String, tag: String): String {
        val m = Regex("<$tag[^>]*>(.*?)</$tag>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
        return m?.groupValues?.get(1)?.let { stripTags(it) }?.trim().orEmpty()
    }

    private fun extractMetaContent(html: String, nameOrProp: String): String {
        val p1 = Regex(
            "<meta[^>]+(?:name|property)=[\"']${Regex.escape(nameOrProp)}[\"'][^>]+content=[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        val p2 = Regex(
            "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:name|property)=[\"']${Regex.escape(nameOrProp)}[\"']",
            RegexOption.IGNORE_CASE
        )
        val raw = p1.find(html)?.groupValues?.get(1) ?: p2.find(html)?.groupValues?.get(1) ?: ""
        return stripTags(raw).trim()
    }

    private fun stripTags(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
}
