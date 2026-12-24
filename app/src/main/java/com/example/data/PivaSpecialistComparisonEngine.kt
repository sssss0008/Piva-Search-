package com.example.data

import java.util.Locale

enum class SpecialistTableDomain(val label: String, val accentHex: Long) {
    SHOPPING("Shopping Comparison", 0xFFD97706L),
    HEALTH("Clinical Health Matrix", 0xFF0D9488L),
    CODING("Developer Stack Matrix", 0xFF2563EBL)
}

data class SpecialistComparisonRow(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val sourceNode: String,
    val col1Label: String,
    val col2Value: String,
    val col3Value: String,
    val col4Value: String,
    val highlightBadge: String? = null
)

data class SpecialistComparisonTable(
    val domainType: SpecialistTableDomain,
    val title: String,
    val subtitle: String,
    val headers: List<String>, // 4 crisp column headers
    val rows: List<SpecialistComparisonRow>,
    val disclaimer: String? = null
)

/**
 * Dynamically extracts structured side-by-side comparison tables directly from live search results
 * for Shopping (prices, stores, ratings, regional availability), Health (evidence tier, clinical scope,
 * verified institutions like Mayo Clinic / NIH / WHO / Johns Hopkins), and Coding (docs vs Q&A,
 * language/stack tags, official authority).
 */
object PivaSpecialistComparisonEngine {

    private val PRICE_REGEX = Regex("""(\$|USD|NPR|Rs\.?|₹|INR|€|£)\s?[0-9][0-9,]*(?:\.[0-9]{1,2})?""", RegexOption.IGNORE_CASE)
    private val RATING_REGEX = Regex("""([3-5]\.[0-9])\s*(?:/\s*5|★|stars?|rating)""", RegexOption.IGNORE_CASE)

    private val SHOPPING_MARKERS = listOf(
        "price", "buy", "best ", "review", "deal", "discount", "laptop", "phone", "headphone",
        "earbuds", "camera", "watch", "shoes", "jacket", "monitor", "keyboard", "mouse", "tv",
        "tablet", "iphone", "samsung", "macbook", "daraz", "amazon", "flipkart", "ebay", "vs "
    )
    private val HEALTH_MARKERS = listOf(
        "symptom", "treatment", "medicine", "disease", "diabetes", "blood pressure", "hypertension",
        "cancer", "fever", "headache", "anxiety", "depression", "vitamin", "diet", "nutrition",
        "vaccine", "doctor", "hospital", "clinic", "health", "medical", "pain", "infection", "asthma"
    )
    private val CODING_MARKERS = listOf(
        "kotlin", "python", "java", "javascript", "typescript", "rust", "golang", "swift", "c++",
        "react", "compose", "android", "docker", "kubernetes", "sql", "postgres", "git", "api",
        "algorithm", "exception", "error", "tutorial", "library", "framework", "code", "regex"
    )

    private val SHOPPING_DOMAINS = setOf(
        "amazon.com", "amazon.in", "daraz.com.np", "flipkart.com", "ebay.com", "walmart.com",
        "bestbuy.com", "target.com", "myntra.com", "nykaa.com", "hamrobazaar.com", "newegg.com",
        "aliexpress.com", "shopify.com", "wirecutter.com", "rtings.com", "gsmarena.com", "cnet.com"
    )
    private val CLINICAL_TIER1_DOMAINS = setOf(
        "mayoclinic.org", "hopkinsmedicine.org", "who.int", "cdc.gov", "nih.gov",
        "pubmed.ncbi.nlm.nih.gov", "medlineplus.gov", "nhs.uk", "clevelandclinic.org",
        "nejm.org", "thelancet.com", "bmj.com", "harvard.edu", "stanfordhealthcare.org"
    )
    private val CODING_DOCS_DOMAINS = setOf(
        "developer.android.com", "developer.mozilla.org", "kotlinlang.org", "docs.python.org",
        "doc.rust-lang.org", "react.dev", "typescriptlang.org", "go.dev", "kubernetes.io",
        "docs.docker.com", "w3schools.com", "geeksforgeeks.org", "freecodecamp.org"
    )

    fun detectSpecialistDomain(
        rawQuery: String,
        activeVertical: PivaVerticalId?,
        results: List<WebsiteSearchResult>
    ): SpecialistTableDomain? {
        if (results.size < 2) return null
        when (activeVertical) {
            PivaVerticalId.ECOMMERCE -> return SpecialistTableDomain.SHOPPING
            PivaVerticalId.HEALTH -> return SpecialistTableDomain.HEALTH
            PivaVerticalId.CODING -> return SpecialistTableDomain.CODING
            else -> Unit
        }
        val q = rawQuery.lowercase(Locale.US)
        val domains = results.take(8).map { it.domain.lowercase(Locale.US).removePrefix("www.") }

        val healthHits = HEALTH_MARKERS.count { q.contains(it) } +
            domains.count { d -> CLINICAL_TIER1_DOMAINS.any { d == it || d.endsWith(".$it") } || d.contains("webmd") || d.contains("healthline") }
        if (healthHits >= 2) return SpecialistTableDomain.HEALTH

        val shoppingHits = SHOPPING_MARKERS.count { q.contains(it) } +
            domains.count { d -> SHOPPING_DOMAINS.any { d == it || d.endsWith(".$it") } }
        if (shoppingHits >= 2) return SpecialistTableDomain.SHOPPING

        val codingHits = CODING_MARKERS.count { q.contains(it) } +
            domains.count { d -> CODING_DOCS_DOMAINS.any { d == it || d.endsWith(".$it") } || d.contains("github.com") || d.contains("stackoverflow.com") }
        if (codingHits >= 2) return SpecialistTableDomain.CODING

        return null
    }

    fun buildComparisonTable(
        rawQuery: String,
        activeVertical: PivaVerticalId?,
        results: List<WebsiteSearchResult>,
        maxRows: Int = 5
    ): SpecialistComparisonTable? {
        val domainType = detectSpecialistDomain(rawQuery, activeVertical, results) ?: return null
        val topResults = results.distinctBy { it.domain.lowercase(Locale.US).removePrefix("www.") }.take(maxRows)
        if (topResults.size < 2) return null

        return when (domainType) {
            SpecialistTableDomain.SHOPPING -> buildShoppingTable(rawQuery, topResults)
            SpecialistTableDomain.HEALTH -> buildHealthTable(rawQuery, topResults)
            SpecialistTableDomain.CODING -> buildCodingTable(rawQuery, topResults)
        }
    }

    private fun buildShoppingTable(query: String, items: List<WebsiteSearchResult>): SpecialistComparisonTable {
        val rows = items.map { item ->
            val dom = item.domain.lowercase(Locale.US).removePrefix("www.")
            val combined = "${item.title} ${item.snippet}"
            val price = PRICE_REGEX.find(combined)?.value?.trim() ?: "Check live price"
            val rating = RATING_REGEX.find(combined)?.groupValues?.getOrNull(1)?.let { "★ $it / 5" }
                ?: if (item.score.trustScorePercent >= 92) "★ Verified Store" else "Store Listing"
            val storeLabel = when {
                dom.contains("daraz") -> "Daraz NP"
                dom.contains("amazon.in") -> "Amazon IN"
                dom.contains("amazon") -> "Amazon"
                dom.contains("flipkart") -> "Flipkart"
                dom.contains("hamrobazaar") -> "HamroBazaar"
                dom.contains("ebay") -> "eBay"
                dom.contains("bestbuy") -> "Best Buy"
                dom.contains("walmart") -> "Walmart"
                dom.contains("rtings") -> "RTINGS Lab"
                dom.contains("gsmarena") -> "GSMArena"
                else -> dom.substringBefore('.').replaceFirstChar { it.uppercase() }
            }
            val fulfillment = when {
                dom.endsWith(".np") || dom.contains("daraz") || dom.contains("hamrobazaar") -> "Nepal Local"
                dom.endsWith(".in") || dom.contains("flipkart") || dom.contains("myntra") -> "India Local"
                dom.contains("rtings") || dom.contains("wirecutter") || dom.contains("gsmarena") -> "Lab Review"
                else -> "Global Ship"
            }
            SpecialistComparisonRow(
                id = item.id,
                title = item.title.take(44),
                url = item.url,
                domain = dom,
                sourceNode = item.sourceNode,
                col1Label = storeLabel,
                col2Value = price,
                col3Value = rating,
                col4Value = "$fulfillment • ${item.score.trustScorePercent}%",
                highlightBadge = if (price != "Check live price") "Live Price" else null
            )
        }
        return SpecialistComparisonTable(
            domainType = SpecialistTableDomain.SHOPPING,
            title = "Shopping Comparison Matrix",
            subtitle = "Live side-by-side prices, ratings & store fulfillment for \"${query.take(36)}\"",
            headers = listOf("Store / Item", "Price", "Rating", "Region & Trust"),
            rows = rows
        )
    }

    private fun buildHealthTable(query: String, items: List<WebsiteSearchResult>): SpecialistComparisonTable {
        val rows = items.map { item ->
            val dom = item.domain.lowercase(Locale.US).removePrefix("www.")
            val evidenceTier = when {
                CLINICAL_TIER1_DOMAINS.any { dom == it || dom.endsWith(".$it") } -> "Tier-1 Clinical"
                dom.endsWith(".gov") || dom.endsWith(".edu") -> "Gov / Academic"
                dom.contains("webmd") || dom.contains("healthline") || dom.contains("medscape") -> "Reviewed Guide"
                else -> "General Reference"
            }
            val focusArea = when {
                "${item.title} ${item.snippet}".contains("symptom", true) -> "Symptoms & Diagnosis"
                "${item.title} ${item.snippet}".contains("treatment", true) || item.snippet.contains("therapy", true) -> "Treatment Options"
                "${item.title} ${item.snippet}".contains("dosage", true) || item.snippet.contains("side effect", true) -> "Medication & Safety"
                "${item.title} ${item.snippet}".contains("study", true) || dom.contains("pubmed") -> "Peer-Reviewed Study"
                else -> "Clinical Overview"
            }
            val institution = when {
                dom.contains("mayoclinic") -> "Mayo Clinic"
                dom.contains("hopkinsmedicine") -> "Johns Hopkins"
                dom.contains("who.int") -> "WHO"
                dom.contains("cdc.gov") -> "CDC"
                dom.contains("pubmed") || dom.contains("nih.gov") -> "NIH / PubMed"
                dom.contains("nhs.uk") -> "UK NHS"
                dom.contains("clevelandclinic") -> "Cleveland Clinic"
                else -> dom.substringBefore('.').replaceFirstChar { it.uppercase() }
            }
            val takeaway = item.snippet.replace(Regex("\\s+"), " ").trim().take(64).ifBlank { "Open full medical guide" }
            SpecialistComparisonRow(
                id = item.id,
                title = item.title.take(44),
                url = item.url,
                domain = dom,
                sourceNode = item.sourceNode,
                col1Label = institution,
                col2Value = evidenceTier,
                col3Value = focusArea,
                col4Value = takeaway,
                highlightBadge = if (evidenceTier == "Tier-1 Clinical") "Verified Clinical" else null
            )
        }
        return SpecialistComparisonTable(
            domainType = SpecialistTableDomain.HEALTH,
            title = "Verified Health & Clinical Comparison",
            subtitle = "Evidence tier and clinical scope across trusted medical institutions",
            headers = listOf("Institution", "Evidence", "Clinical Scope", "Key Guidance"),
            rows = rows,
            disclaimer = "Informational reference only — consult a licensed physician for medical diagnosis or treatment."
        )
    }

    private fun buildCodingTable(query: String, items: List<WebsiteSearchResult>): SpecialistComparisonTable {
        val rows = items.map { item ->
            val dom = item.domain.lowercase(Locale.US).removePrefix("www.")
            val resourceType = when {
                CODING_DOCS_DOMAINS.any { dom == it || dom.endsWith(".$it") } -> "Official Docs"
                dom.contains("github.com") -> "Source Repo"
                dom.contains("stackoverflow.com") || dom.contains("stackexchange.com") -> "Solved Q&A"
                dom.contains("arxiv.org") -> "CS Paper"
                else -> "Dev Guide"
            }
            val stackLabel = listOf("Kotlin", "Python", "Rust", "TypeScript", "JavaScript", "Java", "Compose", "Android", "Docker", "SQL", "React", "Go")
                .firstOrNull { "${item.title} ${item.snippet} $query".contains(it, ignoreCase = true) }
                ?: "Multi-Stack"
            val globalRank = PivaGlobalTopSitesRegistry.getTrafficRank(dom)?.let { "Rank #$it" } ?: "${item.score.trustScorePercent}% Trust"
            SpecialistComparisonRow(
                id = item.id,
                title = item.title.take(44),
                url = item.url,
                domain = dom,
                sourceNode = item.sourceNode,
                col1Label = dom.substringBefore('.').replaceFirstChar { it.uppercase() },
                col2Value = resourceType,
                col3Value = stackLabel,
                col4Value = globalRank,
                highlightBadge = if (resourceType == "Official Docs") "Official" else null
            )
        }
        return SpecialistComparisonTable(
            domainType = SpecialistTableDomain.CODING,
            title = "Developer & Documentation Matrix",
            subtitle = "Compare official references, repositories, and community answers",
            headers = listOf("Source", "Format", "Stack", "Authority"),
            rows = rows
        )
    }
}
