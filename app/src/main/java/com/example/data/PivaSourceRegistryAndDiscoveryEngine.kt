package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.URI

/**
 * Managed Source Registry & Topic-Focused URL Discovery Priority Engine (Spec Sections 42-44 & 52).
 *
 * Tracks authoritative websites, APIs, RSS feeds, and sitemaps across all 50 verticals with
 * explicit permission governance, reliability metrics, SSRF safety checks, and the exact
 * URL scheduling formula:
 *   Priority(u) = 0.35*T + 0.20*A + 0.15*F + 0.15*Q + 0.15*N
 */
enum class SourceAccessMethod(val label: String) {
    OFFICIAL_API("Official API"),
    RSS("RSS / Atom"),
    SITEMAP("Sitemap"),
    PUBLIC_WEBPAGE("Public Web"),
    LICENSED_FEED("Licensed Feed"),
    MANUAL_IMPORT("Manual Import")
}

enum class SourcePermissionStatus(val label: String) {
    APPROVED("Approved"),
    RESTRICTED("Restricted"),
    REVIEW_REQUIRED("Review Required"),
    DISABLED("Disabled")
}

data class SourceRegistryEntry(
    val id: String,
    val domain: String,
    val name: String,
    val verticals: List<PivaVerticalId>,
    val accessMethod: SourceAccessMethod,
    val permissionStatus: SourcePermissionStatus = SourcePermissionStatus.APPROVED,
    val reliabilityScore: Double = 0.90,
    val supportedLanguages: List<String> = listOf("en"),
    val crawlFrequencyMinutes: Int = 60,
    val rateLimitPerMinute: Int = 30,
    val seedUrl: String = "https://$domain/",
    val lastSuccessfulFetch: Long? = null,
    val lastFailure: Long? = null,
    val enabled: Boolean = true
)

data class UrlDiscoveryCandidate(
    val url: String,
    val vertical: PivaVerticalId,
    val topicRelevance: Double,
    val sourceAuthority: Double,
    val expectedFreshness: Double,
    val expectedQuality: Double,
    val novelty: Double
) {
    val priorityScore: Double
        get() = PivaSourceRegistryStore.calculateUrlPriority(this)
}

object PivaSourceRegistryStore {

    private val defaultEntries: List<SourceRegistryEntry> = listOf(
        // Health & Medical
        SourceRegistryEntry("pubmed", "pubmed.ncbi.nlm.nih.gov", "PubMed (NIH)", listOf(PivaVerticalId.HEALTH, PivaVerticalId.RESEARCH), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 60, 30, "https://pubmed.ncbi.nlm.nih.gov/"),
        SourceRegistryEntry("medlineplus", "medlineplus.gov", "MedlinePlus", listOf(PivaVerticalId.HEALTH), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.97, listOf("en", "es"), 120, 20, "https://medlineplus.gov/"),
        SourceRegistryEntry("who", "who.int", "World Health Organization", listOf(PivaVerticalId.HEALTH, PivaVerticalId.GOVERNMENT_LEGAL), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 60, 20, "https://www.who.int/"),
        SourceRegistryEntry("cdc", "cdc.gov", "CDC Public Health", listOf(PivaVerticalId.HEALTH), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 60, 20, "https://www.cdc.gov/"),
        SourceRegistryEntry("mayoclinic", "mayoclinic.org", "Mayo Clinic", listOf(PivaVerticalId.HEALTH), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 180, 20, "https://www.mayoclinic.org/diseases-conditions"),
        SourceRegistryEntry("clevelandclinic", "clevelandclinic.org", "Cleveland Clinic", listOf(PivaVerticalId.HEALTH), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.95, listOf("en"), 180, 20, "https://my.clevelandclinic.org/health"),
        SourceRegistryEntry("clinicaltrials", "clinicaltrials.gov", "ClinicalTrials.gov", listOf(PivaVerticalId.HEALTH, PivaVerticalId.RESEARCH), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 60, 30, "https://clinicaltrials.gov/"),
        SourceRegistryEntry("fda", "fda.gov", "U.S. FDA", listOf(PivaVerticalId.HEALTH, PivaVerticalId.GOVERNMENT_LEGAL), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 60, 20, "https://www.fda.gov/"),

        // E-commerce & Shopping
        SourceRegistryEntry("amazon", "amazon.com", "Amazon", listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.BOOKS, PivaVerticalId.TECHNOLOGY), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.92, listOf("en"), 30, 15, "https://www.amazon.com/"),
        SourceRegistryEntry("alibaba", "alibaba.com", "Alibaba", listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.MANUFACTURING), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.89, listOf("en"), 60, 15, "https://www.alibaba.com/"),
        SourceRegistryEntry("flipkart", "flipkart.com", "Flipkart", listOf(PivaVerticalId.ECOMMERCE), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.90, listOf("en"), 45, 15, "https://www.flipkart.com/"),
        SourceRegistryEntry("daraz", "daraz.com.np", "Daraz Nepal", listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.LOCAL), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.89, listOf("en", "ne"), 45, 15, "https://www.daraz.com.np/"),
        SourceRegistryEntry("hamrobazaar", "hamrobazaar.com", "HamroBazar", listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.LOCAL), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.86, listOf("en", "ne"), 60, 15, "https://hamrobazaar.com/"),
        SourceRegistryEntry("ebay", "ebay.com", "eBay", listOf(PivaVerticalId.ECOMMERCE), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.88, listOf("en"), 45, 15, "https://www.ebay.com/"),

        // Education & Learning
        SourceRegistryEntry("khanacademy", "khanacademy.org", "Khan Academy", listOf(PivaVerticalId.EDUCATION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 240, 20, "https://www.khanacademy.org/"),
        SourceRegistryEntry("coursera", "coursera.org", "Coursera", listOf(PivaVerticalId.EDUCATION, PivaVerticalId.CODING), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.94, listOf("en"), 180, 20, "https://www.coursera.org/"),
        SourceRegistryEntry("edx", "edx.org", "edX", listOf(PivaVerticalId.EDUCATION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.94, listOf("en"), 180, 20, "https://www.edx.org/"),
        SourceRegistryEntry("mit_ocw", "ocw.mit.edu", "MIT OpenCourseWare", listOf(PivaVerticalId.EDUCATION, PivaVerticalId.RESEARCH), SourceAccessMethod.SITEMAP, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 360, 25, "https://ocw.mit.edu/"),
        SourceRegistryEntry("openstax", "openstax.org", "OpenStax Textbooks", listOf(PivaVerticalId.EDUCATION, PivaVerticalId.BOOKS), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 360, 20, "https://openstax.org/"),

        // Coding & Developers
        SourceRegistryEntry("w3schools", "w3schools.com", "W3Schools", listOf(PivaVerticalId.CODING, PivaVerticalId.EDUCATION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.95, listOf("en"), 180, 25, "https://www.w3schools.com/"),
        SourceRegistryEntry("geeksforgeeks", "geeksforgeeks.org", "GeeksforGeeks", listOf(PivaVerticalId.CODING, PivaVerticalId.EDUCATION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.94, listOf("en"), 120, 25, "https://www.geeksforgeeks.org/"),
        SourceRegistryEntry("tutorialspoint", "tutorialspoint.com", "TutorialsPoint", listOf(PivaVerticalId.CODING, PivaVerticalId.EDUCATION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.92, listOf("en"), 180, 25, "https://www.tutorialspoint.com/"),
        SourceRegistryEntry("stackoverflow", "stackoverflow.com", "Stack Overflow", listOf(PivaVerticalId.CODING, PivaVerticalId.SOCIAL), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 30, 30, "https://stackoverflow.com/questions"),
        SourceRegistryEntry("mdn", "developer.mozilla.org", "MDN Web Docs", listOf(PivaVerticalId.CODING), SourceAccessMethod.SITEMAP, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 120, 30, "https://developer.mozilla.org/en-US/docs/Web"),
        SourceRegistryEntry("github", "github.com", "GitHub", listOf(PivaVerticalId.CODING, PivaVerticalId.SOFTWARE, PivaVerticalId.AI_ML), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 30, 30, "https://github.com/explore"),

        // Finance & Business
        SourceRegistryEntry("investopedia", "investopedia.com", "Investopedia", listOf(PivaVerticalId.FINANCE, PivaVerticalId.EDUCATION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.95, listOf("en"), 120, 20, "https://www.investopedia.com/"),
        SourceRegistryEntry("investing", "investing.com", "Investing.com", listOf(PivaVerticalId.FINANCE), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.93, listOf("en"), 15, 20, "https://www.investing.com/"),
        SourceRegistryEntry("sec_edgar", "sec.gov", "SEC EDGAR Filings", listOf(PivaVerticalId.FINANCE, PivaVerticalId.BUSINESS, PivaVerticalId.GOVERNMENT_LEGAL), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.99, listOf("en"), 60, 20, "https://www.sec.gov/edgar/searchedgar/companysearch"),
        SourceRegistryEntry("moneycontrol", "moneycontrol.com", "Moneycontrol", listOf(PivaVerticalId.FINANCE, PivaVerticalId.NEWS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.93, listOf("en"), 15, 25, "https://www.moneycontrol.com/"),
        SourceRegistryEntry("livemint", "livemint.com", "Mint", listOf(PivaVerticalId.FINANCE, PivaVerticalId.NEWS, PivaVerticalId.BUSINESS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.93, listOf("en"), 15, 25, "https://www.livemint.com/"),

        // Global & India News
        SourceRegistryEntry("bbc", "bbc.com", "BBC News", listOf(PivaVerticalId.NEWS, PivaVerticalId.SPORTS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 10, 30, "https://www.bbc.com/news"),
        SourceRegistryEntry("cnn", "cnn.com", "CNN", listOf(PivaVerticalId.NEWS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.94, listOf("en"), 10, 30, "https://edition.cnn.com/"),
        SourceRegistryEntry("cnbc", "cnbc.com", "CNBC", listOf(PivaVerticalId.NEWS, PivaVerticalId.FINANCE), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.95, listOf("en"), 10, 30, "https://www.cnbc.com/world/"),
        SourceRegistryEntry("abcnews", "abcnews.go.com", "ABC News", listOf(PivaVerticalId.NEWS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.94, listOf("en"), 15, 25, "https://abcnews.go.com/"),
        SourceRegistryEntry("skynews", "news.sky.com", "Sky News", listOf(PivaVerticalId.NEWS, PivaVerticalId.SPORTS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.94, listOf("en"), 15, 25, "https://news.sky.com/"),
        SourceRegistryEntry("aajtak", "aajtak.in", "Aaj Tak", listOf(PivaVerticalId.NEWS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.91, listOf("hi", "en"), 15, 25, "https://www.aajtak.in/"),
        SourceRegistryEntry("reuters", "reuters.com", "Reuters", listOf(PivaVerticalId.NEWS, PivaVerticalId.FINANCE, PivaVerticalId.BUSINESS), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 10, 25, "https://www.reuters.com/"),

        // Encyclopedia, Research, AI, Cybersecurity & Datasets
        SourceRegistryEntry("wikipedia", "en.wikipedia.org", "Wikipedia", listOf(PivaVerticalId.HISTORY, PivaVerticalId.GOVERNMENT_LEGAL, PivaVerticalId.RESEARCH), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 60, 40, "https://en.wikipedia.org/wiki/Main_Page"),
        SourceRegistryEntry("britannica", "britannica.com", "Encyclopaedia Britannica", listOf(PivaVerticalId.HISTORY, PivaVerticalId.EDUCATION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 180, 20, "https://www.britannica.com/"),
        SourceRegistryEntry("arxiv", "arxiv.org", "arXiv Preprints", listOf(PivaVerticalId.RESEARCH, PivaVerticalId.AI_ML), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 60, 30, "https://arxiv.org/list/cs.AI/recent"),
        SourceRegistryEntry("openalex", "openalex.org", "OpenAlex", listOf(PivaVerticalId.RESEARCH), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 60, 40, "https://openalex.org/"),
        SourceRegistryEntry("huggingface", "huggingface.co", "Hugging Face", listOf(PivaVerticalId.AI_ML, PivaVerticalId.DATASETS, PivaVerticalId.CODING), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 60, 30, "https://huggingface.co/models"),
        SourceRegistryEntry("nist_nvd", "nvd.nist.gov", "NIST NVD (CVEs)", listOf(PivaVerticalId.CYBERSECURITY), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.99, listOf("en"), 30, 25, "https://nvd.nist.gov/"),
        SourceRegistryEntry("owasp", "owasp.org", "OWASP Security", listOf(PivaVerticalId.CYBERSECURITY, PivaVerticalId.CODING), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 240, 20, "https://owasp.org/"),
        SourceRegistryEntry("worldbank", "data.worldbank.org", "World Bank Data", listOf(PivaVerticalId.DATASETS, PivaVerticalId.FINANCE, PivaVerticalId.ENVIRONMENT), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 360, 25, "https://data.worldbank.org/"),

        // Sports, Social, Jobs, Travel & Local
        SourceRegistryEntry("linkedin", "linkedin.com", "LinkedIn Posts & Articles", listOf(PivaVerticalId.SOCIAL, PivaVerticalId.JOBS, PivaVerticalId.BUSINESS, PivaVerticalId.CODING, PivaVerticalId.FINANCE, PivaVerticalId.NEWS), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 15, 25, "https://www.linkedin.com/pulse/"),
        SourceRegistryEntry("johns_hopkins", "hopkinsmedicine.org", "Johns Hopkins Medicine", listOf(PivaVerticalId.HEALTH, PivaVerticalId.RESEARCH), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 120, 20, "https://www.hopkinsmedicine.org/health"),
        SourceRegistryEntry("webmd", "webmd.com", "WebMD", listOf(PivaVerticalId.HEALTH), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.94, listOf("en"), 90, 20, "https://www.webmd.com/"),
        SourceRegistryEntry("nhs_uk", "nhs.uk", "NHS Health A-Z", listOf(PivaVerticalId.HEALTH, PivaVerticalId.GOVERNMENT_LEGAL), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.98, listOf("en"), 120, 20, "https://www.nhs.uk/conditions/"),
        SourceRegistryEntry("shopify", "shopify.com", "Shopify", listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.BUSINESS), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.92, listOf("en"), 60, 20, "https://www.shopify.com/"),
        SourceRegistryEntry("nykaa", "nykaa.com", "Nykaa", listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.FASHION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.90, listOf("en"), 60, 15, "https://www.nykaa.com/"),
        SourceRegistryEntry("myntra", "myntra.com", "Myntra", listOf(PivaVerticalId.ECOMMERCE, PivaVerticalId.FASHION), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.90, listOf("en"), 60, 15, "https://www.myntra.com/"),
        SourceRegistryEntry("freecodecamp", "freecodecamp.org", "freeCodeCamp", listOf(PivaVerticalId.CODING, PivaVerticalId.EDUCATION), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 90, 25, "https://www.freecodecamp.org/news/"),
        SourceRegistryEntry("tradingview", "tradingview.com", "TradingView", listOf(PivaVerticalId.FINANCE, PivaVerticalId.BUSINESS), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.95, listOf("en"), 15, 25, "https://www.tradingview.com/markets/"),
        SourceRegistryEntry("espncricinfo", "espncricinfo.com", "ESPNcricinfo", listOf(PivaVerticalId.SPORTS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 10, 25, "https://www.espncricinfo.com/"),
        SourceRegistryEntry("crictracker", "crictracker.com", "CricTracker", listOf(PivaVerticalId.SPORTS), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.91, listOf("en"), 15, 20, "https://www.crictracker.com/"),
        SourceRegistryEntry("espn", "espn.com", "ESPN", listOf(PivaVerticalId.SPORTS), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.96, listOf("en"), 10, 25, "https://www.espn.com/"),
        SourceRegistryEntry("reddit", "reddit.com", "Reddit", listOf(PivaVerticalId.SOCIAL), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.88, listOf("en"), 15, 25, "https://www.reddit.com/"),
        SourceRegistryEntry("youtube", "youtube.com", "YouTube", listOf(PivaVerticalId.SOCIAL, PivaVerticalId.EDUCATION, PivaVerticalId.ENTERTAINMENT), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.91, listOf("en"), 30, 20, "https://www.youtube.com/"),
        SourceRegistryEntry("tiktok", "tiktok.com", "TikTok", listOf(PivaVerticalId.SOCIAL, PivaVerticalId.ENTERTAINMENT), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.84, listOf("en"), 30, 15, "https://www.tiktok.com/"),
        SourceRegistryEntry("facebook", "facebook.com", "Facebook Public", listOf(PivaVerticalId.SOCIAL, PivaVerticalId.LOCAL), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.84, listOf("en"), 30, 15, "https://www.facebook.com/"),
        SourceRegistryEntry("threads", "threads.net", "Threads", listOf(PivaVerticalId.SOCIAL), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.85, listOf("en"), 30, 15, "https://www.threads.net/"),
        SourceRegistryEntry("x_social", "x.com", "X (Twitter)", listOf(PivaVerticalId.SOCIAL, PivaVerticalId.NEWS), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.86, listOf("en"), 15, 15, "https://x.com/"),
        SourceRegistryEntry("remoteok", "remoteok.com", "Remote OK", listOf(PivaVerticalId.JOBS, PivaVerticalId.CODING), SourceAccessMethod.RSS, SourcePermissionStatus.APPROVED, 0.92, listOf("en"), 60, 20, "https://remoteok.com/"),
        SourceRegistryEntry("booking", "booking.com", "Booking.com", listOf(PivaVerticalId.TRAVEL), SourceAccessMethod.PUBLIC_WEBPAGE, SourcePermissionStatus.APPROVED, 0.91, listOf("en"), 60, 15, "https://www.booking.com/"),
        SourceRegistryEntry("osm", "openstreetmap.org", "OpenStreetMap", listOf(PivaVerticalId.LOCAL, PivaVerticalId.TRAVEL, PivaVerticalId.DATASETS), SourceAccessMethod.OFFICIAL_API, SourcePermissionStatus.APPROVED, 0.97, listOf("en"), 180, 30, "https://www.openstreetmap.org/")
    )

    private val _sources = MutableStateFlow(defaultEntries)
    val sources: StateFlow<List<SourceRegistryEntry>> = _sources.asStateFlow()

    /**
     * Exact topic-focused URL crawl priority heuristic (Spec Section 44):
     * Priority(u) = 0.35*T + 0.20*A + 0.15*F + 0.15*Q + 0.15*N
     */
    fun calculateUrlPriority(candidate: UrlDiscoveryCandidate): Double {
        val raw = 0.35 * candidate.topicRelevance.coerceIn(0.0, 1.0) +
            0.20 * candidate.sourceAuthority.coerceIn(0.0, 1.0) +
            0.15 * candidate.expectedFreshness.coerceIn(0.0, 1.0) +
            0.15 * candidate.expectedQuality.coerceIn(0.0, 1.0) +
            0.15 * candidate.novelty.coerceIn(0.0, 1.0)
        return raw.coerceIn(0.0, 1.0)
    }

    /**
     * SSRF & crawl safety gate (Spec Section 52): rejects non-HTTP(S) schemes, localhost, loopback,
     * link-local, and RFC1918 private network IP addresses.
     */
    fun isSafePublicCrawlUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://", true) && !trimmed.startsWith("http://", true)) return false
        val host = runCatching { URI(trimmed).host?.lowercase() }.getOrNull()?.trim() ?: return false
        if (host.isBlank() || !host.contains('.')) return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return false
        if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") ||
            host.startsWith("169.254.") || host.startsWith("0.") || host == "::1"
        ) return false
        val m172 = Regex("^172\\.(\\d{1,3})\\.").find(host)
        if (m172 != null) {
            val second = m172.groupValues[1].toIntOrNull() ?: 0
            if (second in 16..31) return false
        }
        return true
    }

    fun getApprovedSourcesForVertical(vertical: PivaVerticalId): List<SourceRegistryEntry> =
        _sources.value
            .filter { it.enabled && it.permissionStatus == SourcePermissionStatus.APPROVED && vertical in it.verticals }
            .sortedByDescending { it.reliabilityScore }

    fun toggleSourceEnabled(sourceId: String) {
        _sources.update { list ->
            list.map { entry ->
                if (entry.id == sourceId) entry.copy(enabled = !entry.enabled) else entry
            }
        }
    }

    /**
     * Registers a newly discovered or user-submitted website into the Source Registry
     * after normalizing the domain and verifying SSRF/public-URL safety.
     */
    fun registerDiscoveredSource(
        rawUrlOrDomain: String,
        displayName: String,
        verticals: List<PivaVerticalId>,
        accessMethod: SourceAccessMethod = SourceAccessMethod.PUBLIC_WEBPAGE
    ): Result<SourceRegistryEntry> {
        val candidateUrl = rawUrlOrDomain.trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it"
        }
        if (!isSafePublicCrawlUrl(candidateUrl)) {
            return Result.failure(IllegalArgumentException("Blocked unsafe or private URL: $rawUrlOrDomain"))
        }
        val host = runCatching { URI(candidateUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException("Invalid website domain"))

        val cleanName = displayName.trim().ifBlank { host.substringBefore('.').replaceFirstChar { it.uppercase() } }
        val entry = SourceRegistryEntry(
            id = "custom_${host.replace(".", "_")}",
            domain = host,
            name = cleanName,
            verticals = verticals.ifEmpty { listOf(PivaVerticalId.TECHNOLOGY) },
            accessMethod = accessMethod,
            permissionStatus = SourcePermissionStatus.APPROVED,
            reliabilityScore = 0.85,
            seedUrl = candidateUrl,
            enabled = true
        )
        _sources.update { current ->
            if (current.any { it.domain.equals(host, ignoreCase = true) }) {
                current.map { if (it.domain.equals(host, ignoreCase = true)) entry else it }
            } else {
                listOf(entry) + current
            }
        }
        return Result.success(entry)
    }

    /**
     * Produces prioritized URL crawl candidates for a vertical using `calculateUrlPriority`.
     */
    fun discoverPrioritizedCandidatesForVertical(
        vertical: PivaVerticalId,
        knownUrls: Set<String> = emptySet()
    ): List<UrlDiscoveryCandidate> {
        val approved = getApprovedSourcesForVertical(vertical)
        return approved.map { src ->
            val novelty = if (src.seedUrl.lowercase() in knownUrls) 0.35 else 0.95
            val freshness = when (src.accessMethod) {
                SourceAccessMethod.OFFICIAL_API, SourceAccessMethod.RSS -> 0.94
                SourceAccessMethod.SITEMAP -> 0.82
                else -> 0.72
            }
            UrlDiscoveryCandidate(
                url = src.seedUrl,
                vertical = vertical,
                topicRelevance = if (src.verticals.firstOrNull() == vertical) 0.96 else 0.80,
                sourceAuthority = src.reliabilityScore,
                expectedFreshness = freshness,
                expectedQuality = src.reliabilityScore,
                novelty = novelty
            )
        }.sortedByDescending { it.priorityScore }
    }
}
