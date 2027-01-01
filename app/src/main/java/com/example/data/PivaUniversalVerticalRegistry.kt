package com.example.data

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Complete 50-Vertical Universal Registry, Multi-Vertical Query Router,
 * Structured Search Operator Parser, Versioned Vertical Ranking Profiles,
 * and Specialist Card Metadata Extractor for Piva Search.
 */
enum class PivaVerticalId(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val group: String,
    val accentColorHex: Long,
    val isFeaturedInTopBar: Boolean = false
) {
    // --- Core Specialist Verticals (Phase 2 & 3) ---
    HEALTH("health", "Health & Medical", "Health", "Core Specialists", 0xFF10B981L, true),
    ECOMMERCE("ecommerce", "Shopping & Products", "Shopping", "Core Specialists", 0xFFF59E0BL, true),
    EDUCATION("education", "Education & Learning", "Education", "Core Specialists", 0xFF6366F1L, true),
    CODING("coding", "Coding & Developers", "Coding", "Core Specialists", 0xFF0EA5E9L, true),
    FINANCE("finance", "Finance & Markets", "Finance", "Markets & Career", 0xFF059669L, true),
    BUSINESS("business", "Business & Companies", "Business", "Markets & Career", 0xFF6D28D9L, true),
    NEWS("news", "News & Current Events", "News", "Core Specialists", 0xFFEF4444L, true),
    SOCIAL("social", "Social & Community", "Social", "Core Specialists", 0xFF8B5CF6L, true),
    RESEARCH("research", "Science & Research", "Research", "Science & Civic", 0xFFA855F7L, true),
    GOVERNMENT_LEGAL("government_legal", "Government & Legal", "Legal", "Science & Civic", 0xFF475569L, true),
    JOBS("jobs", "Jobs & Careers", "Jobs", "Markets & Career", 0xFF2563EBL, true),
    REAL_ESTATE("real_estate", "Real Estate & Property", "Real Estate", "Markets & Career", 0xFFD97706L, false),
    TRAVEL("travel", "Travel & Hotels", "Travel", "Lifestyle & Media", 0xFF06B6D4L, true),
    LOCAL("local", "Local & Services", "Local", "Lifestyle & Media", 0xFF14B8A6L, true),
    AUTOMOTIVE("automotive", "Automotive & Vehicles", "Auto", "Industry & More", 0xFF64748BL, false),
    FOOD("food", "Food & Recipes", "Food", "Lifestyle & Media", 0xFFF97316L, false),
    ENTERTAINMENT("entertainment", "Movies, Music & TV", "Entertainment", "Lifestyle & Media", 0xFFEC4899L, false),
    BOOKS("books", "Books & Literature", "Books", "Lifestyle & Media", 0xFF9333EAL, false),
    SPORTS("sports", "Sports & Live Scores", "Sports", "Lifestyle & Media", 0xFF22C55EL, true),
    GAMING("gaming", "Gaming & Esports", "Gaming", "Lifestyle & Media", 0xFF7C3AEDL, false),
    DESIGN("design", "Design & Creative", "Design", "Science & Civic", 0xFFE11D48L, false),
    AI_ML("ai_ml", "AI & Machine Learning", "AI & ML", "Science & Civic", 0xFF3B82F6L, true),
    CYBERSECURITY("cybersecurity", "Cybersecurity & CVEs", "Security", "Science & Civic", 0xFFDC2626L, true),
    ENVIRONMENT("environment", "Environment & Climate", "Climate", "Science & Civic", 0xFF16A34AL, false),
    TECHNOLOGY("technology", "Tech & Hardware", "Tech", "Science & Civic", 0xFF6D28D9L, true),
    MARKETING("marketing", "Marketing & SEO", "Marketing", "Markets & Career", 0xFFEA580CL, false),
    SOFTWARE("software", "Software & SaaS", "Software", "Markets & Career", 0xFF4F46E5L, false),
    DATASETS("datasets", "Statistics & Datasets", "Datasets", "Science & Civic", 0xFF0D9488L, false),

    // --- Additional 22 Configurable Verticals (Section 30) ---
    PARENTING("parenting", "Parenting & Family", "Parenting", "Lifestyle & Media", 0xFFF43F5EL, false),
    PETS("pets", "Animals & Pets", "Pets", "Lifestyle & Media", 0xFF84CC16L, false),
    FASHION("fashion", "Fashion & Apparel", "Fashion", "Lifestyle & Media", 0xFFD946EFL, false),
    BEAUTY("beauty", "Beauty & Skincare", "Beauty", "Lifestyle & Media", 0xFFEC4899L, false),
    CONSTRUCTION("construction", "Construction & Civil", "Construction", "Industry & More", 0xFFB45309L, false),
    ARCHITECTURE("architecture", "Architecture", "Architecture", "Industry & More", 0xFF52525BL, false),
    MANUFACTURING("manufacturing", "Manufacturing", "Manufacturing", "Industry & More", 0xFF334155L, false),
    LOGISTICS("logistics", "Logistics & Shipping", "Logistics", "Industry & More", 0xFF0369A1L, false),
    ENERGY("energy", "Energy & Power", "Energy", "Industry & More", 0xFFEAB308L, false),
    INSURANCE("insurance", "Insurance", "Insurance", "Markets & Career", 0xFF1D4ED8L, false),
    IMMIGRATION("immigration", "Immigration & Visas", "Immigration", "Science & Civic", 0xFF0F766EL, false),
    NONPROFIT("nonprofit", "Nonprofits & Grants", "Nonprofit", "Science & Civic", 0xFF15803DL, false),
    HISTORY("history", "History & Culture", "History", "Science & Civic", 0xFF92400EL, false),
    LANGUAGE("language", "Languages & Grammar", "Languages", "Core Specialists", 0xFF4338CAL, false),
    EVENTS("events", "Events & Conferences", "Events", "Lifestyle & Media", 0xFFDB2777L, false),
    AVIATION("aviation", "Aviation & Airlines", "Aviation", "Industry & More", 0xFF6D28D9L, false),
    MARINE("marine", "Marine & Ocean", "Marine", "Industry & More", 0xFF0E7490L, false),
    RELIGION_CULTURE("religion_culture", "Religion & Culture", "Culture", "Science & Civic", 0xFF7E22CEL, false),
    LEGAL_SERVICES("legal_services", "Legal Services", "Lawyers", "Markets & Career", 0xFF374151L, false),
    HOME_DIY("home_diy", "Home Improvement & DIY", "Home DIY", "Lifestyle & Media", 0xFFD97706L, false),
    TELECOMMUNICATIONS("telecommunications", "Telecommunications", "Telecom", "Industry & More", 0xFF2563EBL, false),
    GOVERNMENT_PROCUREMENT("government_procurement", "Public Procurement", "Tenders", "Industry & More", 0xFF475569L, false);

    companion object {
        fun fromIdOrAlias(raw: String): PivaVerticalId? {
            val cleaned = raw.trim().lowercase().replace("-", "_").replace(" ", "_")
            return entries.firstOrNull { it.id == cleaned } ?: when (cleaned) {
                "shopping", "shop", "product", "products", "store" -> ECOMMERCE
                "medical", "medicine", "clinical" -> HEALTH
                "code", "dev", "developer", "programming" -> CODING
                "learn", "learning", "courses", "course", "edu" -> EDUCATION
                "stocks", "investing", "markets", "crypto" -> FINANCE
                "legal", "law", "gov", "government" -> GOVERNMENT_LEGAL
                "career", "careers", "hiring", "work" -> JOBS
                "ai", "ml", "llm" -> AI_ML
                "security", "cve", "cyber", "privacy" -> CYBERSECURITY
                "tech", "hardware" -> TECHNOLOGY
                "climate", "weather", "agriculture" -> ENVIRONMENT
                "movies", "music", "tv" -> ENTERTAINMENT
                "data", "stats", "statistics" -> DATASETS
                "academic", "science", "papers" -> RESEARCH
                "community", "discussions", "forum" -> SOCIAL
                else -> null
            }
        }
    }
}

data class VerticalConfig(
    val id: PivaVerticalId,
    val name: String,
    val collections: List<String>,
    val contentTypes: List<String>,
    val searchableFields: List<String>,
    val filterableFields: List<String>,
    val rankingProfile: String,
    val freshnessProfile: String,
    val authorityDomains: List<String>,
    val quickFilters: List<String>,
    val enabled: Boolean = true
)

data class VerticalRankingProfile(
    val id: String,
    val version: Int,
    val weights: Map<String, Double>,
    val freshnessHalfLifeHours: Double,
    val maxResultsPerDomain: Int,
    val strictMissingDataPolicy: Boolean = false
)

data class TopicPrediction(
    val vertical: PivaVerticalId,
    val confidence: Double
)

data class ParsedSearchOperators(
    val rawQuery: String,
    val cleanQuery: String,
    val exactPhrases: List<String> = emptyList(),
    val excludedTerms: List<String> = emptyList(),
    val siteDomain: String? = null,
    val filetype: String? = null,
    val excludedFiletype: String? = null,
    val beforeDate: String? = null,
    val afterDate: String? = null,
    val language: String? = null,
    val country: String? = null,
    val contentType: String? = null,
    val topicVertical: PivaVerticalId? = null,
    val educationLevel: String? = null,
    val brand: String? = null,
    val ticker: String? = null,
    val remoteOnly: Boolean = false,
    val freeOnly: Boolean = false,
    val author: String? = null,
    val maxPrice: Double? = null
) {
    val activeOperatorBadges: List<Pair<String, String>>
        get() = buildList {
            topicVertical?.let { add("topic" to it.id) }
            siteDomain?.let { add("site" to it) }
            filetype?.let { add("filetype" to it) }
            excludedFiletype?.let { add("-filetype" to it) }
            beforeDate?.let { add("before" to it) }
            afterDate?.let { add("after" to it) }
            language?.let { add("language" to it) }
            country?.let { add("country" to it) }
            contentType?.let { add("type" to it) }
            educationLevel?.let { add("level" to it) }
            brand?.let { add("brand" to it) }
            ticker?.let { add("ticker" to it) }
            if (remoteOnly) add("remote" to "true")
            if (freeOnly) add("free" to "true")
            author?.let { add("author" to it) }
            maxPrice?.let { add("maxprice" to it.toInt().toString()) }
            exactPhrases.forEach { add("exact" to "\"$it\"") }
        }

    fun hasAnyOperators(): Boolean = activeOperatorBadges.isNotEmpty() || excludedTerms.isNotEmpty()
}

data class RoutedUniversalQuery(
    val rawQuery: String,
    val cleanQuery: String,
    val operators: ParsedSearchOperators,
    val primaryVertical: PivaVerticalId?, // null represents universal "general" mode
    val secondaryVerticals: List<PivaVerticalId>,
    val confidence: Double,
    val isManuallyPinned: Boolean = false
) {
    val activeVerticalBadge: String
        get() = primaryVertical?.displayName ?: "Universal Web"
}

/**
 * Structured specialist metadata extracted from a search result for vertical-specific card rendering
 * and side-by-side comparison (Products & Courses).
 */
data class VerticalCardMetadata(
    val vertical: PivaVerticalId,
    val contentTypeLabel: String,
    val badges: List<String>,
    val institutionOrProvider: String? = null,
    val priceDisplay: String? = null,
    val currency: String? = null,
    val availabilityOrStatus: String? = null,
    val levelOrStudyType: String? = null,
    val secondaryMeta: String? = null,
    val supportsComparison: Boolean = false
)

object PivaUniversalVerticalRegistry {

    // --- Versioned Vertical Ranking Profiles (Section 40) ---
    val rankingProfiles: Map<String, VerticalRankingProfile> = mapOf(
        "general_v1" to VerticalRankingProfile(
            id = "general",
            version = 1,
            weights = mapOf(
                "relevance" to 0.28, "semantic" to 0.16, "quality" to 0.14, "authority" to 0.12,
                "freshness" to 0.10, "entityMatch" to 0.08, "originality" to 0.07, "diversity" to 0.05
            ),
            freshnessHalfLifeHours = 720.0,
            maxResultsPerDomain = 2
        ),
        "health_v1" to VerticalRankingProfile(
            id = "health",
            version = 1,
            weights = mapOf(
                "relevance" to 0.30, "evidenceQuality" to 0.25, "sourceAuthority" to 0.15,
                "freshness" to 0.10, "clinicalMatch" to 0.10, "completeness" to 0.10
            ),
            freshnessHalfLifeHours = 8760.0,
            maxResultsPerDomain = 2,
            strictMissingDataPolicy = true
        ),
        "ecommerce_v1" to VerticalRankingProfile(
            id = "ecommerce",
            version = 1,
            weights = mapOf(
                "relevance" to 0.28, "specificationMatch" to 0.18, "reviewQuality" to 0.15,
                "quality" to 0.12, "availability" to 0.10, "merchantTrust" to 0.10, "offerFreshness" to 0.07
            ),
            freshnessHalfLifeHours = 24.0,
            maxResultsPerDomain = 3
        ),
        "education_v1" to VerticalRankingProfile(
            id = "education",
            version = 1,
            weights = mapOf(
                "relevance" to 0.27, "curriculumMatch" to 0.20, "educationalQuality" to 0.15,
                "providerAuthority" to 0.12, "freshness" to 0.10, "levelMatch" to 0.08, "completeness" to 0.08
            ),
            freshnessHalfLifeHours = 8760.0,
            maxResultsPerDomain = 3
        ),
        "coding_v1" to VerticalRankingProfile(
            id = "coding",
            version = 1,
            weights = mapOf(
                "relevance" to 0.27, "versionCompatibility" to 0.20, "documentationQuality" to 0.15,
                "codeQuality" to 0.12, "technicalAuthority" to 0.10, "freshness" to 0.08, "exactSymbolMatch" to 0.08
            ),
            freshnessHalfLifeHours = 2160.0,
            maxResultsPerDomain = 3
        ),
        "finance_v1" to VerticalRankingProfile(
            id = "finance",
            version = 1,
            weights = mapOf(
                "relevance" to 0.26, "sourceAuthority" to 0.22, "freshness" to 0.20,
                "entityMatch" to 0.14, "completeness" to 0.10, "quality" to 0.08
            ),
            freshnessHalfLifeHours = 48.0,
            maxResultsPerDomain = 2,
            strictMissingDataPolicy = true
        ),
        "news_v1" to VerticalRankingProfile(
            id = "news",
            version = 1,
            weights = mapOf(
                "relevance" to 0.26, "freshness" to 0.24, "sourceAuthority" to 0.18,
                "originality" to 0.14, "entityMatch" to 0.10, "diversity" to 0.08
            ),
            freshnessHalfLifeHours = 18.0,
            maxResultsPerDomain = 2
        ),
        "social_v1" to VerticalRankingProfile(
            id = "social",
            version = 1,
            weights = mapOf(
                "relevance" to 0.25, "discussionQuality" to 0.20, "freshness" to 0.15,
                "diversity" to 0.15, "engagementQuality" to 0.10, "sourceAuthority" to 0.10, "threadContext" to 0.05
            ),
            freshnessHalfLifeHours = 72.0,
            maxResultsPerDomain = 3
        ),
        "research_v1" to VerticalRankingProfile(
            id = "research",
            version = 1,
            weights = mapOf(
                "relevance" to 0.28, "evidenceQuality" to 0.22, "sourceAuthority" to 0.20,
                "completeness" to 0.12, "freshness" to 0.10, "originality" to 0.08
            ),
            freshnessHalfLifeHours = 8760.0,
            maxResultsPerDomain = 2
        ),
        "jobs_v1" to VerticalRankingProfile(
            id = "jobs",
            version = 1,
            weights = mapOf(
                "relevance" to 0.30, "freshness" to 0.24, "completeness" to 0.16,
                "sourceAuthority" to 0.15, "entityMatch" to 0.15
            ),
            freshnessHalfLifeHours = 72.0,
            maxResultsPerDomain = 3
        ),
        "travel_v1" to VerticalRankingProfile(
            id = "travel",
            version = 1,
            weights = mapOf(
                "relevance" to 0.28, "freshness" to 0.20, "sourceAuthority" to 0.18,
                "completeness" to 0.18, "quality" to 0.16
            ),
            freshnessHalfLifeHours = 48.0,
            maxResultsPerDomain = 3
        ),
        "cybersecurity_v1" to VerticalRankingProfile(
            id = "cybersecurity",
            version = 1,
            weights = mapOf(
                "relevance" to 0.28, "sourceAuthority" to 0.26, "freshness" to 0.20,
                "exactSymbolMatch" to 0.16, "completeness" to 0.10
            ),
            freshnessHalfLifeHours = 168.0,
            maxResultsPerDomain = 2,
            strictMissingDataPolicy = true
        ),
        "government_legal_v1" to VerticalRankingProfile(
            id = "government_legal",
            version = 1,
            weights = mapOf(
                "relevance" to 0.28, "sourceAuthority" to 0.28, "completeness" to 0.16,
                "entityMatch" to 0.16, "freshness" to 0.12
            ),
            freshnessHalfLifeHours = 8760.0,
            maxResultsPerDomain = 2,
            strictMissingDataPolicy = true
        )
    )

    // --- Complete 50-Vertical Registry (Section 31) ---
    val verticalRegistry: Map<PivaVerticalId, VerticalConfig> = buildMap {
        fun reg(
            id: PivaVerticalId,
            collections: List<String>,
            contentTypes: List<String>,
            searchable: List<String>,
            filterable: List<String>,
            profile: String,
            freshness: String,
            domains: List<String>,
            quickFilters: List<String>
        ) {
            put(
                id,
                VerticalConfig(
                    id = id,
                    name = id.displayName,
                    collections = collections,
                    contentTypes = contentTypes,
                    searchableFields = searchable,
                    filterableFields = filterable,
                    rankingProfile = profile,
                    freshnessProfile = freshness,
                    authorityDomains = domains,
                    quickFilters = quickFilters,
                    enabled = true
                )
            )
        }

        reg(
            PivaVerticalId.HEALTH,
            listOf("health_documents", "clinical_studies", "medical_guidelines"),
            listOf("clinical_study", "medical_guideline", "patient_information", "drug_information", "research_article"),
            listOf("title", "content", "conditions", "symptoms", "treatments", "medicineNames"),
            listOf("studyType", "institution", "publishedAt", "language"),
            "health_v1", "medical_guideline",
            listOf("mayoclinic.org", "pubmed.ncbi.nlm.nih.gov", "medlineplus.gov", "who.int", "cdc.gov", "nhs.uk", "fda.gov", "clinicaltrials.gov", "clevelandclinic.org", "nih.gov"),
            listOf("Clinical Studies", "Guidelines", "Patient Info", "FDA / WHO")
        )
        reg(
            PivaVerticalId.ECOMMERCE,
            listOf("products", "merchants", "product_offers"),
            listOf("product", "product_review", "merchant"),
            listOf("title", "description", "brand", "category", "model"),
            listOf("price", "currency", "brand", "availability", "merchant"),
            "ecommerce_v1", "product_offer",
            listOf("amazon.com", "amazon.in", "alibaba.com", "flipkart.com", "daraz.com.np", "hamrobazaar.com", "ebay.com", "walmart.com", "bestbuy.com", "newegg.com", "etsy.com", "aliexpress.com"),
            listOf("In Stock", "Best Price", "Global Stores", "Local Stores")
        )
        reg(
            PivaVerticalId.EDUCATION,
            listOf("education_courses", "education_resources", "institutions"),
            listOf("course", "lesson", "textbook", "lecture", "university", "scholarship", "certification"),
            listOf("title", "description", "subject", "topics", "instructor"),
            listOf("educationLevel", "provider", "language", "isFree"),
            "education_v1", "education",
            listOf("khanacademy.org", "coursera.org", "edx.org", "ocw.mit.edu", "openstax.org", "online.harvard.edu", "online.stanford.edu", "futurelearn.com", "udemy.com", "unesco.org"),
            listOf("Free Courses", "Beginner", "University", "Certificates")
        )
        reg(
            PivaVerticalId.CODING,
            listOf("code_documents", "code_repositories", "software_packages", "api_documentation"),
            listOf("documentation", "repository", "code_example", "question", "package", "tutorial"),
            listOf("title", "content", "code", "language", "framework", "apiName"),
            listOf("language", "framework", "version", "license", "contentType"),
            "coding_v1", "technical_documentation",
            listOf("w3schools.com", "geeksforgeeks.org", "tutorialspoint.com", "stackoverflow.com", "developer.mozilla.org", "github.com", "gitlab.com", "kotlinlang.org", "developer.android.com", "docs.python.org", "doc.rust-lang.org", "go.dev", "npmjs.com", "pypi.org", "owasp.org"),
            listOf("Official Docs", "Tutorials", "Stack Overflow", "GitHub Repos")
        )
        reg(
            PivaVerticalId.FINANCE,
            listOf("finance_documents", "financial_instruments"),
            listOf("market_data", "financial_report", "company_filing", "news", "analysis", "educational_article"),
            listOf("title", "company", "ticker", "exchange", "metricNames"),
            listOf("ticker", "exchange", "reportingPeriod", "currency"),
            "finance_v1", "market_data",
            listOf("investopedia.com", "investing.com", "cnbc.com", "moneycontrol.com", "livemint.com", "sec.gov", "federalreserve.gov", "fred.stlouisfed.org", "nasdaq.com", "nyse.com", "coingecko.com", "morningstar.com", "sharesansar.com"),
            listOf("Market Data", "SEC Filings", "Education", "Crypto")
        )
        reg(
            PivaVerticalId.BUSINESS,
            listOf("company_profiles", "web_pages"),
            listOf("official_website", "company_registry", "financial_report", "business_directory"),
            listOf("companyName", "industry", "products", "services"),
            listOf("industry", "country", "companyType", "employeeRange"),
            "general_v1", "company_profile",
            listOf("crunchbase.com", "opencorporates.com", "sec.gov", "worldbank.org", "linkedin.com", "bloomberg.com"),
            listOf("Startups", "Registries", "B2B Suppliers", "Reports")
        )
        reg(
            PivaVerticalId.NEWS,
            listOf("news_articles"),
            listOf("breaking_news", "original_reporting", "press_release", "analysis"),
            listOf("headline", "summary", "entities", "topics"),
            listOf("publisher", "publishedAt", "country", "language"),
            "news_v1", "breaking_news",
            listOf("bbc.com", "bbc.co.uk", "cnn.com", "cnbc.com", "abcnews.go.com", "news.sky.com", "aajtak.in", "moneycontrol.com", "livemint.com", "reuters.com", "apnews.com", "npr.org", "theguardian.com", "aljazeera.com"),
            listOf("Breaking", "Global", "India & Nepal", "Business")
        )
        reg(
            PivaVerticalId.SOCIAL,
            listOf("social_posts", "social_threads"),
            listOf("public_post", "discussion", "video", "thread", "community_feedback"),
            listOf("title", "text", "author", "hashtags"),
            listOf("platform", "publishedAt", "language"),
            "social_v1", "social_realtime",
            listOf("reddit.com", "youtube.com", "x.com", "threads.net", "facebook.com", "tiktok.com", "bsky.app", "news.ycombinator.com", "producthunt.com", "mastodon.social", "linkedin.com"),
            listOf("Discussions", "YouTube / TikTok", "X / Threads", "Reddit / HN")
        )
        reg(
            PivaVerticalId.RESEARCH,
            listOf("research_papers", "research_datasets"),
            listOf("scientific_paper", "preprint", "literature_review", "dataset", "thesis"),
            listOf("title", "abstract", "authors", "venue"),
            listOf("year", "venue", "openAccess", "studyType"),
            "research_v1", "scholarly",
            listOf("arxiv.org", "openalex.org", "semanticscholar.org", "crossref.org", "pubmed.ncbi.nlm.nih.gov", "europepmc.org", "doaj.org", "zenodo.org", "ssrn.com", "ieeexplore.ieee.org"),
            listOf("Open Access", "Preprints", "Datasets", "Meta-Analyses")
        )
        reg(
            PivaVerticalId.GOVERNMENT_LEGAL,
            listOf("legal_documents", "government_records"),
            listOf("statute", "regulation", "court_judgment", "public_service", "gazette"),
            listOf("title", "jurisdiction", "issuingAuthority", "caseNumber"),
            listOf("jurisdiction", "country", "effectiveDate", "legalStatus"),
            "government_legal_v1", "legislation",
            listOf("usa.gov", "gov.uk", "india.gov.in", "lawcommission.gov.np", "nepal.gov.np", "eur-lex.europa.eu", "un.org", "oecd.org", "en.wikipedia.org", "britannica.com"),
            listOf("Current Law", "Gov Portals", "Court Rulings", "Tax Rules")
        )
        reg(
            PivaVerticalId.JOBS,
            listOf("job_listings"),
            listOf("full_time", "remote_job", "internship", "salary_guide"),
            listOf("title", "company", "skills", "location"),
            listOf("workMode", "salaryMin", "country", "experienceLevel"),
            "jobs_v1", "active_jobs",
            listOf("linkedin.com", "indeed.com", "glassdoor.com", "wellfound.com", "remoteok.com", "weworkremotely.com", "usajobs.gov"),
            listOf("Remote", "Full-Time", "Internships", "Salary Info")
        )
        reg(
            PivaVerticalId.REAL_ESTATE,
            listOf("property_listings"),
            listOf("for_sale", "rental", "commercial", "valuation"),
            listOf("title", "location", "propertyType", "features"),
            listOf("price", "bedrooms", "bathrooms", "listingType"),
            "general_v1", "property_listing",
            listOf("zillow.com", "realtor.com", "redfin.com", "rightmove.co.uk", "zoopla.co.uk", "gharghaderi.com"),
            listOf("For Sale", "Rentals", "Apartments", "Commercial")
        )
        reg(
            PivaVerticalId.TRAVEL,
            listOf("travel_records"),
            listOf("hotel", "flight", "destination", "attraction", "travel_advisory"),
            listOf("title", "location", "country", "provider"),
            listOf("category", "price", "rating", "country"),
            "travel_v1", "travel_offer",
            listOf("booking.com", "expedia.com", "agoda.com", "airbnb.com", "tripadvisor.com", "skyscanner.com", "wikivoyage.org", "ntb.gov.np"),
            listOf("Hotels", "Flights", "Destinations", "Visa Info")
        )
        reg(
            PivaVerticalId.LOCAL,
            listOf("local_businesses"),
            listOf("restaurant", "clinic", "service", "landmark"),
            listOf("businessName", "category", "address"),
            listOf("category", "distance", "rating", "openNow"),
            "travel_v1", "local_business",
            listOf("openstreetmap.org", "tripadvisor.com", "yelp.com", "wikimapia.org"),
            listOf("Near Me", "Restaurants", "Hospitals", "Services")
        )
        reg(
            PivaVerticalId.AUTOMOTIVE,
            listOf("vehicle_records"),
            listOf("vehicle_spec", "review", "recall", "parts"),
            listOf("make", "model", "year", "fuelType"),
            listOf("year", "fuelType", "price", "safetyRating"),
            "ecommerce_v1", "vehicle_catalog",
            listOf("edmunds.com", "kbb.com", "caranddriver.com", "autotrader.com", "cars.com", "nhtsa.gov"),
            listOf("Specs", "EVs", "Reviews", "Recalls")
        )
        reg(
            PivaVerticalId.FOOD,
            listOf("food_recipes"),
            listOf("recipe", "nutrition_fact", "food_safety"),
            listOf("title", "ingredients", "cuisine", "dietaryTags"),
            listOf("cuisine", "prepTime", "dietaryTags", "allergens"),
            "general_v1", "evergreen",
            listOf("fdc.nal.usda.gov", "food.gov.uk", "nhs.uk", "allrecipes.com", "seriouseats.com"),
            listOf("Recipes", "Nutrition", "Quick Meals", "Food Safety")
        )
        reg(
            PivaVerticalId.ENTERTAINMENT,
            listOf("entertainment_records"),
            listOf("movie", "tv_series", "music", "podcast", "review"),
            listOf("title", "artist", "director", "genre"),
            listOf("genre", "releaseYear", "platform", "rating"),
            "general_v1", "media",
            listOf("imdb.com", "themoviedb.org", "musicbrainz.org", "rottentomatoes.com", "pitchfork.com"),
            listOf("Movies", "TV Series", "Music", "Podcasts")
        )
        reg(
            PivaVerticalId.BOOKS,
            listOf("books"),
            listOf("book", "textbook", "audiobook", "public_domain"),
            listOf("title", "author", "isbn", "publisher"),
            listOf("format", "language", "publicDomain", "publicationYear"),
            "general_v1", "evergreen",
            listOf("openlibrary.org", "books.google.com", "gutenberg.org", "archive.org", "worldcat.org", "goodreads.com"),
            listOf("Open Access", "Public Domain", "Textbooks", "Reviews")
        )
        reg(
            PivaVerticalId.SPORTS,
            listOf("sports_records"),
            listOf("live_score", "fixture", "standings", "sports_news"),
            listOf("team", "player", "competition", "season"),
            listOf("sport", "league", "season"),
            "news_v1", "sports_live",
            listOf("espncricinfo.com", "crictracker.com", "espn.com", "cricbuzz.com", "skysports.com", "bbc.com", "fifa.com", "icc-cricket.com", "nba.com"),
            listOf("Cricket", "Football", "Live Scores", "Fixtures")
        )
        reg(
            PivaVerticalId.GAMING,
            listOf("gaming_records"),
            listOf("video_game", "esports", "guide", "patch_notes"),
            listOf("gameTitle", "developer", "platform", "genre"),
            listOf("platform", "genre", "price", "multiplayer"),
            "general_v1", "gaming",
            listOf("store.steampowered.com", "igdb.com", "pcgamingwiki.com", "ign.com", "liquipedia.net"),
            listOf("PC / Steam", "Guides", "Esports", "System Specs")
        )
        reg(
            PivaVerticalId.DESIGN,
            listOf("web_pages"),
            listOf("ui_kit", "font", "icon", "photo", "design_system"),
            listOf("title", "creator", "fileType", "license"),
            listOf("license", "fileType", "category"),
            "general_v1", "evergreen",
            listOf("figma.com", "fonts.google.com", "m3.material.io", "dribbble.com", "behance.net", "unsplash.com", "pexels.com", "commons.wikimedia.org"),
            listOf("UI Systems", "Fonts", "Free Photos", "Icons")
        )
        reg(
            PivaVerticalId.AI_ML,
            listOf("ai_models", "research_papers"),
            listOf("ai_model", "benchmark", "dataset", "ai_api", "research_paper"),
            listOf("modelName", "publisher", "architecture", "task"),
            listOf("license", "task", "contextLength"),
            "research_v1", "ai_fast",
            listOf("huggingface.co", "arxiv.org", "paperswithcode.com", "ai.google.dev", "pytorch.org", "tensorflow.org", "developer.nvidia.com"),
            listOf("Models", "Benchmarks", "Datasets", "Papers")
        )
        reg(
            PivaVerticalId.CYBERSECURITY,
            listOf("security_advisories"),
            listOf("cve", "advisory", "patch", "security_guide"),
            listOf("cveId", "affectedProduct", "title"),
            listOf("cvssScore", "patchAvailable", "advisorySource"),
            "cybersecurity_v1", "security_advisory",
            listOf("nvd.nist.gov", "cisa.gov", "owasp.org", "cve.mitre.org", "kb.cert.org"),
            listOf("CVEs", "CISA Alerts", "OWASP", "Patches")
        )
        reg(
            PivaVerticalId.ENVIRONMENT,
            listOf("environmental_datasets"),
            listOf("climate_report", "weather_research", "crop_data", "air_quality"),
            listOf("title", "measurement", "location", "species"),
            listOf("geography", "timePeriod", "dataset"),
            "research_v1", "environment",
            listOf("nasa.gov", "noaa.gov", "unep.org", "ipcc.ch", "fao.org", "wmo.int"),
            listOf("Climate Data", "Renewable", "Agriculture", "Air Quality")
        )
        reg(
            PivaVerticalId.TECHNOLOGY,
            listOf("web_pages", "products"),
            listOf("hardware_spec", "benchmark", "review", "datasheet"),
            listOf("model", "manufacturer", "specs"),
            listOf("category", "releaseYear", "brand"),
            "general_v1", "hardware",
            listOf("tomshardware.com", "arstechnica.com", "intel.com", "amd.com", "nvidia.com", "apple.com", "samsung.com", "raspberrypi.com"),
            listOf("CPUs / GPUs", "Smartphones", "Reviews", "Specs")
        )
        reg(
            PivaVerticalId.MARKETING,
            listOf("web_pages"),
            listOf("seo_guide", "platform_docs", "analytics", "case_study"),
            listOf("title", "platform", "topic"),
            listOf("platform", "contentType"),
            "general_v1", "marketing",
            listOf("developers.google.com", "support.google.com", "blog.hubspot.com", "moz.com", "ahrefs.com", "semrush.com"),
            listOf("SEO Docs", "Analytics", "Social Growth", "Ads Policy")
        )
        reg(
            PivaVerticalId.SOFTWARE,
            listOf("software_products"),
            listOf("saas", "open_source", "review", "documentation"),
            listOf("productName", "vendor", "category", "integrations"),
            listOf("pricingModel", "freePlan", "platform"),
            "general_v1", "software",
            listOf("github.com", "producthunt.com", "g2.com", "capterra.com", "alternativeto.net"),
            listOf("Free Plan", "Open Source", "CRM / ERP", "Dev Tools")
        )
        reg(
            PivaVerticalId.DATASETS,
            listOf("research_datasets", "environmental_datasets"),
            listOf("public_dataset", "statistics", "api", "geospatial"),
            listOf("title", "publisher", "variables", "geography"),
            listOf("format", "license", "geography", "timeCoverage"),
            "research_v1", "datasets",
            listOf("data.worldbank.org", "imf.org", "data.oecd.org", "data.un.org", "ourworldindata.org", "data.gov", "kaggle.com", "fred.stlouisfed.org"),
            listOf("World Bank", "Our World in Data", "CSV / JSON", "Gov Stats")
        )

        // Register remaining 22 configurable industry & lifestyle verticals (Section 30)
        val extraVerticalDomains: Map<PivaVerticalId, List<String>> = mapOf(
            PivaVerticalId.PARENTING to listOf("cdc.gov", "healthychildren.org", "unicef.org", "nhs.uk"),
            PivaVerticalId.PETS to listOf("avma.org", "akc.org", "aspca.org", "merckvetmanual.com"),
            PivaVerticalId.FASHION to listOf("vogue.com", "nike.com", "zara.com", "amazon.com"),
            PivaVerticalId.BEAUTY to listOf("fda.gov", "aad.org", "sephora.com", "incidecoder.com"),
            PivaVerticalId.CONSTRUCTION to listOf("astm.org", "iso.org", "osha.gov", "asce.org"),
            PivaVerticalId.ARCHITECTURE to listOf("archdaily.com", "dezeen.com", "riba.org", "aia.org"),
            PivaVerticalId.MANUFACTURING to listOf("alibaba.com", "thomasnet.com", "iso.org", "nist.gov"),
            PivaVerticalId.LOGISTICS to listOf("dhl.com", "maersk.com", "ups.com", "fedex.com"),
            PivaVerticalId.ENERGY to listOf("iea.org", "eia.gov", "irena.org", "energy.gov"),
            PivaVerticalId.INSURANCE to listOf("naic.org", "investopedia.com", "iii.org", "nerdwallet.com"),
            PivaVerticalId.IMMIGRATION to listOf("uscis.gov", "travel.state.gov", "gov.uk", "canada.ca", "immigration.gov.np"),
            PivaVerticalId.NONPROFIT to listOf("charitynavigator.org", "guidestar.org", "un.org", "redcross.org"),
            PivaVerticalId.HISTORY to listOf("britannica.com", "en.wikipedia.org", "worldhistory.org", "smithsonianmag.com", "unesco.org"),
            PivaVerticalId.LANGUAGE to listOf("merriam-webster.com", "dictionary.cambridge.org", "oed.com", "duolingo.com", "wiktionary.org"),
            PivaVerticalId.EVENTS to listOf("eventbrite.com", "meetup.com", "luma.com", "wikicfp.com"),
            PivaVerticalId.AVIATION to listOf("faa.gov", "icao.int", "flightaware.com", "iata.org"),
            PivaVerticalId.MARINE to listOf("noaa.gov", "imo.org", "marinetraffic.com", "whoi.edu"),
            PivaVerticalId.RELIGION_CULTURE to listOf("britannica.com", "en.wikipedia.org", "sacred-texts.com", "unesco.org"),
            PivaVerticalId.LEGAL_SERVICES to listOf("law.cornell.edu", "americanbar.org", "justia.com", "findlaw.com"),
            PivaVerticalId.HOME_DIY to listOf("thisoldhouse.com", "familyhandyman.com", "ifixit.com", "homedepot.com"),
            PivaVerticalId.TELECOMMUNICATIONS to listOf("itu.int", "fcc.gov", "gsma.com", "speedtest.net"),
            PivaVerticalId.GOVERNMENT_PROCUREMENT to listOf("sam.gov", "ted.europa.eu", "bolpatra.gov.np", "devbusiness.un.org")
        )
        extraVerticalDomains.forEach { (vid, domains) ->
            reg(
                id = vid,
                collections = listOf("${vid.id}_documents", "web_pages"),
                contentTypes = listOf("guide", "official_resource", "directory", "reference"),
                searchable = listOf("title", "description", "content", "tags"),
                filterable = listOf("country", "language", "updatedAt"),
                profile = "general_v1",
                freshness = "standard",
                domains = domains,
                quickFilters = listOf("Official", "Guides", "Latest", "Reference")
            )
        }
    }

    // --- 50-Vertical Multi-Label Keyword Matrix (Section 32) ---
    private val topicKeywords: Map<PivaVerticalId, List<String>> = mapOf(
        PivaVerticalId.HEALTH to listOf(
            "disease", "symptom", "symptoms", "medicine", "drug", "doctor", "hospital", "treatment",
            "clinical", "trial", "vaccine", "diagnosis", "diabetes", "cancer", "heart", "vitamin",
            "deficiency", "mayo clinic", "pubmed", "who", "cdc", "nhs", "fda", "fever", "migraine",
            "hypertension", "cholesterol", "mental health", "therapy", "antibiotic", "dosage", "clinic"
        ),
        PivaVerticalId.ECOMMERCE to listOf(
            "buy", "price", "prices", "product", "shop", "shopping", "store", "discount", "deal",
            "cheapest", "best price", "amazon", "alibaba", "flipkart", "daraz", "hamrobazaar", "ebay",
            "walmart", "aliexpress", "compare", "order", "under $", "refurbished", "wholesale",
            "laptop", "headphones", "earbuds", "smartphone", "shoes", "sneakers", "camera"
        ),
        PivaVerticalId.EDUCATION to listOf(
            "course", "courses", "learn", "lesson", "university", "college", "scholarship", "study",
            "textbook", "lecture", "certification", "certificate", "exam", "for beginners", "khan academy",
            "coursera", "edx", "mit ocw", "openstax", "udemy", "curriculum", "degree", "tuition"
        ),
        PivaVerticalId.CODING to listOf(
            "code", "coding", "programming", "api", "sdk", "function", "kotlin", "python", "javascript",
            "typescript", "html", "css", "sql", "java", "rust", "golang", "react", "android", "flutter",
            "jetpack compose", "recyclerview", "coroutine", "debug", "exception", "error", "github",
            "stack overflow", "w3schools", "geeksforgeeks", "tutorialspoint", "mdn", "npm", "pypi", "docker", "git"
        ),
        PivaVerticalId.FINANCE to listOf(
            "stock", "stocks", "dividend", "investment", "investing", "crypto", "bitcoin", "ethereum",
            "market", "revenue", "quarterly", "annual report", "financial", "sec filing", "nasdaq", "nyse",
            "nepse", "sensex", "nifty", "asset", "liabilities", "balance sheet", "etf", "mutual fund",
            "interest rate", "inflation", "gdp", "forex", "investopedia", "moneycontrol", "livemint", "cnbc"
        ),
        PivaVerticalId.BUSINESS to listOf(
            "company", "startup", "business model", "industry", "entrepreneurship", "franchise",
            "manufacturer", "supplier", "distributor", "company profile", "crunchbase", "headquarters",
            "founded", "b2b", "business plan", "acquisition", "merger"
        ),
        PivaVerticalId.NEWS to listOf(
            "latest", "breaking", "headline", "headlines", "announcement", "news", "today news",
            "bbc", "cnn", "cnbc", "abc news", "sky news", "aaj tak", "reuters", "associated press",
            "election", "summit", "central bank", "press release"
        ),
        PivaVerticalId.SOCIAL to listOf(
            "reddit", "social post", "discussion", "discussions", "thread", "threads", "community",
            "youtube", "tiktok", "facebook", "twitter", "x.com", "bluesky", "mastodon", "hacker news",
            "viral", "opinion", "comments", "forum", "vlog", "reel"
        ),
        PivaVerticalId.RESEARCH to listOf(
            "paper", "papers", "journal", "study", "research", "citation", "academic", "arxiv",
            "preprint", "meta-analysis", "literature review", "thesis", "dissertation", "pubmed",
            "openalex", "semantic scholar", "doi", "peer reviewed", "scientific"
        ),
        PivaVerticalId.GOVERNMENT_LEGAL to listOf(
            "law", "laws", "constitution", "regulation", "regulations", "government", "court",
            "judgment", "statute", "tax regulation", "public service", "gazette", "parliament",
            "amendment", "2072", "business registration", "ministry", "act of"
        ),
        PivaVerticalId.JOBS to listOf(
            "job", "jobs", "career", "salary", "vacancy", "vacancies", "remote job", "remote developer",
            "internship", "hiring", "employer", "recruiting", "resume", "linkedin jobs", "indeed", "work from home"
        ),
        PivaVerticalId.REAL_ESTATE to listOf(
            "house", "apartment", "apartments", "real estate", "property", "rent", "rental", "mortgage",
            "land for sale", "bedrooms", "zillow", "realtor", "commercial property", "valuation"
        ),
        PivaVerticalId.TRAVEL to listOf(
            "hotel", "hotels", "flight", "flights", "destination", "tourism", "holiday", "travel",
            "resort", "hostel", "airbnb", "booking", "tripadvisor", "itinerary", "tourist", "attraction"
        ),
        PivaVerticalId.LOCAL to listOf(
            "near me", "nearby", "restaurant near", "plumber", "electrician", "repair service",
            "opening hours", "local business", "bank near", "salon", "gym near", "clinic near"
        ),
        PivaVerticalId.AUTOMOTIVE to listOf(
            "car", "cars", "motorcycle", "electric vehicle", "ev", "suv", "truck", "engine",
            "mileage", "horsepower", "vehicle recall", "nhtsa", "autotrader", "tires", "automotive"
        ),
        PivaVerticalId.FOOD to listOf(
            "recipe", "recipes", "ingredient", "ingredients", "cooking", "bake", "baking", "cuisine",
            "calories", "nutrition", "meal plan", "allergen", "food safety", "vegan", "protein"
        ),
        PivaVerticalId.ENTERTAINMENT to listOf(
            "movie", "movies", "film", "tv series", "netflix", "actor", "director", "music", "album",
            "song", "artist", "podcast", "imdb", "box office", "trailer", "streaming", "oscars"
        ),
        PivaVerticalId.BOOKS to listOf(
            "book", "books", "novel", "author", "isbn", "ebook", "audiobook", "publisher",
            "library", "gutenberg", "open library", "reading list", "literature", "bestseller"
        ),
        PivaVerticalId.SPORTS to listOf(
            "cricket", "football", "soccer", "ipl", "fifa", "nba", "nfl", "tennis", "wimbledon",
            "formula 1", "f1", "olympics", "match score", "live score", "fixtures", "standings",
            "espn", "espncricinfo", "crictracker", "cricbuzz", "premier league", "world cup"
        ),
        PivaVerticalId.GAMING to listOf(
            "video game", "pc game", "steam", "playstation", "xbox", "nintendo", "esports",
            "gaming", "fps", "rpg", "walkthrough", "patch notes", "system requirements", "mod"
        ),
        PivaVerticalId.DESIGN to listOf(
            "ui", "ux", "graphic design", "figma", "font", "fonts", "icon", "icons", "illustration",
            "template", "design system", "material design", "dribbble", "behance", "typography", "color palette"
        ),
        PivaVerticalId.AI_ML to listOf(
            "ai", "llm", "large language model", "machine learning", "deep learning", "neural network",
            "transformer", "hugging face", "benchmark", "ai agent", "pytorch", "tensorflow", "computer vision",
            "nlp", "fine tuning", "rag", "embedding", "gemini", "openai", "gpu inference"
        ),
        PivaVerticalId.CYBERSECURITY to listOf(
            "cve", "vulnerability", "vulnerabilities", "cybersecurity", "security advisory", "patch",
            "malware", "ransomware", "zero day", "owasp", "nist", "cisa", "encryption", "phishing", "firewall"
        ),
        PivaVerticalId.ENVIRONMENT to listOf(
            "climate change", "global warming", "carbon emissions", "renewable energy", "air quality",
            "aqi", "biodiversity", "agriculture", "crop", "soil", "sustainability", "noaa", "ipcc", "nasa climate"
        ),
        PivaVerticalId.TECHNOLOGY to listOf(
            "laptop", "smartphone", "tablet", "macbook", "pc", "cpu", "gpu", "processor", "semiconductor", "ssd", "ram", "motherboard", "server",
            "operating system", "iot", "raspberry pi", "benchmark", "hardware specs", "intel", "amd", "nvidia"
        ),
        PivaVerticalId.MARKETING to listOf(
            "seo", "content marketing", "google ads", "meta ads", "affiliate marketing", "conversion rate",
            "email marketing", "backlinks", "keyword research", "branding", "digital marketing", "hubspot"
        ),
        PivaVerticalId.SOFTWARE to listOf(
            "crm", "erp", "saas", "project management", "accounting software", "note taking", "cloud storage",
            "automation", "open source alternative", "g2", "capterra", "notion", "slack", "jira"
        ),
        PivaVerticalId.DATASETS to listOf(
            "dataset", "datasets", "statistics", "population data", "gdp data", "demographics",
            "world bank data", "our world in data", "kaggle", "csv data", "census", "public data"
        ),
        PivaVerticalId.PARENTING to listOf("parenting", "baby", "toddler", "childcare", "child development", "family"),
        PivaVerticalId.PETS to listOf("dog", "cat", "puppy", "kitten", "pet care", "veterinary", "vet", "breed"),
        PivaVerticalId.FASHION to listOf("fashion", "outfit", "apparel", "streetwear", "clothing", "wardrobe", "style guide"),
        PivaVerticalId.BEAUTY to listOf("skincare", "makeup", "cosmetics", "sunscreen", "retinol", "serum", "beauty"),
        PivaVerticalId.CONSTRUCTION to listOf("construction", "concrete", "civil engineering", "structural", "building code", "contractor"),
        PivaVerticalId.ARCHITECTURE to listOf("architecture", "architect", "floor plan", "blueprint", "skyscraper", "urban design"),
        PivaVerticalId.MANUFACTURING to listOf("manufacturing", "factory", "cnc", "injection molding", "industrial machinery", "oem"),
        PivaVerticalId.LOGISTICS to listOf("logistics", "freight", "shipping container", "warehouse", "supply chain", "customs"),
        PivaVerticalId.ENERGY to listOf("solar panel", "wind turbine", "hydropower", "electricity grid", "oil price", "natural gas", "battery storage"),
        PivaVerticalId.INSURANCE to listOf("insurance", "health insurance", "car insurance", "life insurance", "deductible", "premium"),
        PivaVerticalId.IMMIGRATION to listOf("visa", "passport", "immigration", "green card", "citizenship", "work permit", "embassy"),
        PivaVerticalId.NONPROFIT to listOf("nonprofit", "charity", "ngo", "grant", "donation", "foundation", "volunteer"),
        PivaVerticalId.HISTORY to listOf("history", "empire", "dynasty", "ancient", "world war", "museum", "archaeology", "national park", "unesco"),
        PivaVerticalId.LANGUAGE to listOf("dictionary", "meaning of", "synonym", "grammar", "translate", "translation", "pronunciation", "vocabulary"),
        PivaVerticalId.EVENTS to listOf("conference", "festival", "concert", "meetup", "summit tickets", "event registration", "workshop"),
        PivaVerticalId.AVIATION to listOf("aircraft", "airline", "airport", "boeing", "airbus", "pilot", "aviation", "flight tracker"),
        PivaVerticalId.MARINE to listOf("ocean", "marine biology", "ship", "maritime", "vessel", "coral reef", "sea level"),
        PivaVerticalId.RELIGION_CULTURE to listOf("religion", "buddhism", "hinduism", "philosophy", "cultural festival", "heritage", "mythology"),
        PivaVerticalId.LEGAL_SERVICES to listOf("lawyer", "attorney", "law firm", "legal advice", "notary", "litigation", "contract template"),
        PivaVerticalId.HOME_DIY to listOf("diy", "home repair", "renovation", "woodworking", "plumbing fix", "paint wall", "power tools"),
        PivaVerticalId.TELECOMMUNICATIONS to listOf("5g", "fiber internet", "mobile carrier", "telecom", "bandwidth", "sim card", "broadband"),
        PivaVerticalId.GOVERNMENT_PROCUREMENT to listOf("tender", "rfp", "procurement", "government contract", "bid notice", "bolpatra")
    )

    /**
     * Parses rich structured search operators from the raw user query (Section 49):
     * `"exact phrase"`, `site:`, `filetype:`, `-filetype:`, `before:`, `after:`, `language:`,
     * `country:`, `type:`, `topic:`, `level:`, `brand:`, `ticker:`, `remote:true`, `free:true`,
     * `author:"..."`, `maxprice:`, and `-excluded`.
     */
    fun parseSearchOperators(rawQuery: String): ParsedSearchOperators {
        var working = rawQuery.trim()
        val exactPhrases = mutableListOf<String>()
        val excludedTerms = mutableListOf<String>()
        var siteDomain: String? = null
        var filetype: String? = null
        var excludedFiletype: String? = null
        var beforeDate: String? = null
        var afterDate: String? = null
        var language: String? = null
        var country: String? = null
        var contentType: String? = null
        var topicVertical: PivaVerticalId? = null
        var educationLevel: String? = null
        var brand: String? = null
        var ticker: String? = null
        var remoteOnly = false
        var freeOnly = false
        var author: String? = null
        var maxPrice: Double? = null

        // 1. Extract author:"Quoted Name" first before stripping general quotes
        val quotedAuthorRegex = Regex("""(?i)\bauthor:"([^"]+)"\s*""")
        quotedAuthorRegex.find(working)?.let { m ->
            author = m.groupValues[1].trim()
            working = working.replace(m.value, " ")
        }

        // 2. Extract exact phrases ("...")
        val exactRegex = Regex(""""([^"]{2,})"""")
        exactRegex.findAll(working).forEach { m ->
            val phrase = m.groupValues[1].trim()
            if (phrase.isNotBlank()) exactPhrases.add(phrase)
        }
        working = working.replace(exactRegex, " ")

        // 3. Extract key:value operators (including -filetype:)
        val operatorRegex = Regex("""(?i)(^|\s)(-?)(site|filetype|before|after|language|lang|country|type|topic|level|brand|ticker|remote|free|author|maxprice|price):([^\s]+)""")
        val matches = operatorRegex.findAll(working).toList()
        matches.forEach { m ->
            val negated = m.groupValues[2] == "-"
            val key = m.groupValues[3].lowercase()
            val value = m.groupValues[4].trim().trim('"')
            when (key) {
                "site" -> siteDomain = value.lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore("/")
                "filetype" -> if (negated) excludedFiletype = value.lowercase() else filetype = value.lowercase()
                "before" -> beforeDate = value
                "after" -> afterDate = value
                "language", "lang" -> language = value.lowercase()
                "country" -> country = value.uppercase()
                "type" -> contentType = value.lowercase()
                "topic" -> topicVertical = PivaVerticalId.fromIdOrAlias(value)
                "level" -> educationLevel = value.lowercase()
                "brand" -> brand = value
                "ticker" -> ticker = value.uppercase()
                "remote" -> remoteOnly = value.equals("true", true) || value == "1" || value.equals("yes", true)
                "free" -> freeOnly = value.equals("true", true) || value == "1" || value.equals("yes", true)
                "author" -> if (author == null) author = value
                "maxprice", "price" -> maxPrice = value.replace(Regex("[^0-9.]"), "").toDoubleOrNull()
            }
        }
        working = working.replace(operatorRegex, " ")

        // 4. Extract standalone -excluded terms
        val excludeWordRegex = Regex("""(^|\s)-([a-zA-Z0-9_]{2,})""")
        excludeWordRegex.findAll(working).forEach { m ->
            excludedTerms.add(m.groupValues[2].lowercase())
        }
        working = working.replace(excludeWordRegex, " ")

        val cleanQuery = buildString {
            val remainder = working.replace(Regex("\\s+"), " ").trim()
            if (remainder.isNotBlank()) append(remainder)
            if (exactPhrases.isNotEmpty()) {
                if (isNotEmpty()) append(" ")
                append(exactPhrases.joinToString(" "))
            }
            if (isEmpty() && ticker != null) append(ticker)
            if (isEmpty() && brand != null) append(brand)
        }.trim()

        return ParsedSearchOperators(
            rawQuery = rawQuery.trim(),
            cleanQuery = cleanQuery.ifBlank { rawQuery.trim() },
            exactPhrases = exactPhrases,
            excludedTerms = excludedTerms,
            siteDomain = siteDomain,
            filetype = filetype,
            excludedFiletype = excludedFiletype,
            beforeDate = beforeDate,
            afterDate = afterDate,
            language = language,
            country = country,
            contentType = contentType,
            topicVertical = topicVertical,
            educationLevel = educationLevel,
            brand = brand,
            ticker = ticker,
            remoteOnly = remoteOnly,
            freeOnly = freeOnly,
            author = author,
            maxPrice = maxPrice
        )
    }

    /**
     * Multi-label 50-vertical topic detection (Section 32).
     * Returns ranked predictions with normalized confidence scores summing to 1.0.
     */
    fun detectTopics(query: String): List<TopicPrediction> {
        val normalized = query.lowercase().trim()
        if (normalized.isBlank()) return emptyList()

        val rawScores = mutableListOf<TopicPrediction>()
        for ((vertical, keywords) in topicKeywords) {
            var score = 0.0
            for (kw in keywords) {
                val matched = if (kw.contains(' ') || kw.contains('.') || kw.contains('$')) {
                    normalized.contains(kw)
                } else {
                    Regex("(^|\\W)${Regex.escape(kw)}(\\W|$)").containsMatchIn(normalized)
                }
                if (matched) {
                    score += if (kw.contains(' ')) 2.0 else 1.0
                }
            }
            if (score > 0.0) {
                rawScores.add(TopicPrediction(vertical, score))
            }
        }
        if (rawScores.isEmpty()) return emptyList()
        val total = rawScores.sumOf { it.confidence }.coerceAtLeast(1e-6)
        return rawScores
            .map { it.copy(confidence = it.confidence / total) }
            .sortedByDescending { it.confidence }
    }

    /**
     * Multi-vertical query router (Section 33).
     * Combines explicit `topic:` operator, manual UI topic override, and automatic multi-label prediction.
     */
    fun routeQuery(
        rawQuery: String,
        manualVerticalOverride: PivaVerticalId? = null
    ): RoutedUniversalQuery {
        val ops = parseSearchOperators(rawQuery)
        val predictions = detectTopics(ops.cleanQuery)

        // Explicit operator or manual UI topic selection pins the primary vertical cleanly
        val pinnedVertical = ops.topicVertical ?: manualVerticalOverride
        if (pinnedVertical != null) {
            val secondary = predictions
                .map { it.vertical }
                .filter { it != pinnedVertical }
                .take(3)
            return RoutedUniversalQuery(
                rawQuery = rawQuery.trim(),
                cleanQuery = ops.cleanQuery,
                operators = ops,
                primaryVertical = pinnedVertical,
                secondaryVerticals = secondary,
                confidence = 1.0,
                isManuallyPinned = true
            )
        }

        // Operator-inferred vertical hints (e.g., ticker:AAPL -> finance, remote:true -> jobs, brand:apple -> ecommerce)
        val operatorHinted: PivaVerticalId? = when {
            ops.ticker != null -> PivaVerticalId.FINANCE
            ops.remoteOnly -> PivaVerticalId.JOBS
            ops.educationLevel != null || ops.freeOnly -> PivaVerticalId.EDUCATION
            ops.brand != null || ops.maxPrice != null -> PivaVerticalId.ECOMMERCE
            ops.author != null || ops.contentType == "research" -> PivaVerticalId.RESEARCH
            else -> null
        }

        if (operatorHinted != null) {
            val secondary = predictions.map { it.vertical }.filter { it != operatorHinted }.take(3)
            return RoutedUniversalQuery(
                rawQuery = rawQuery.trim(),
                cleanQuery = ops.cleanQuery,
                operators = ops,
                primaryVertical = operatorHinted,
                secondaryVerticals = secondary,
                confidence = 0.92,
                isManuallyPinned = false
            )
        }

        if (predictions.isEmpty()) {
            return RoutedUniversalQuery(
                rawQuery = rawQuery.trim(),
                cleanQuery = ops.cleanQuery,
                operators = ops,
                primaryVertical = null,
                secondaryVerticals = emptyList(),
                confidence = 0.0,
                isManuallyPinned = false
            )
        }

        val primary = predictions.first()
        val secondary = predictions
            .drop(1)
            .take(3)
            .filter { it.confidence >= 0.15 }
            .map { it.vertical }

        return RoutedUniversalQuery(
            rawQuery = rawQuery.trim(),
            cleanQuery = ops.cleanQuery,
            operators = ops,
            primaryVertical = primary.vertical,
            secondaryVerticals = secondary,
            confidence = primary.confidence,
            isManuallyPinned = false
        )
    }

    /**
     * Builds a targeted live discovery query combining parsed operators and approved authority domains
     * for the routed primary vertical.
     */
    fun buildVerticalDiscoveryQuery(routed: RoutedUniversalQuery): String? {
        val base = routed.cleanQuery.trim().take(75)
        if (base.isBlank()) return null

        val ops = routed.operators
        val opParts = mutableListOf<String>()
        ops.exactPhrases.forEach { opParts.add("\"$it\"") }
        ops.siteDomain?.let { opParts.add("site:$it") }
        ops.filetype?.let { opParts.add("filetype:$it") }
        ops.excludedFiletype?.let { opParts.add("-filetype:$it") }
        ops.excludedTerms.forEach { opParts.add("-$it") }
        ops.brand?.let { opParts.add(it) }
        ops.ticker?.let { opParts.add(it) }
        ops.educationLevel?.let { opParts.add(it) }
        if (ops.remoteOnly) opParts.add("remote")
        if (ops.freeOnly) opParts.add("free")
        if (ops.language != null && routed.primaryVertical == PivaVerticalId.CODING) opParts.add(ops.language)

        // If user already passed site:, respect it directly
        if (ops.siteDomain != null) {
            return (listOf(base) + opParts).joinToString(" ").trim()
        }

        val vertical = routed.primaryVertical ?: return if (opParts.isEmpty()) null else (listOf(base) + opParts).joinToString(" ").trim()
        val domains = verticalRegistry[vertical]?.authorityDomains.orEmpty().take(5)
        if (domains.isEmpty()) return null
        val siteClause = domains.joinToString(" OR ", prefix = "(", postfix = ")") { "site:$it" }
        return (listOf(base) + opParts + listOf(siteClause)).joinToString(" ").trim()
    }

    /**
     * Universal normalized weighted ranking function (Section 41).
     * Enforces strict missing-data penalty on sensitive verticals (Health, Finance, Legal, Cybersecurity)
     * rather than silently rewarding missing evidence.
     */
    fun weightedRank(
        features: Map<String, Double>,
        weights: Map<String, Double>,
        strictMissingDataPolicy: Boolean = false
    ): Double {
        var score = 0.0
        var totalWeight = 0.0
        for ((feature, weight) in weights) {
            val value = features[feature]
            if (value == null || !value.isFinite()) {
                if (strictMissingDataPolicy) {
                    totalWeight += weight
                }
                continue
            }
            val normalized = value.coerceIn(0.0, 1.0)
            score += normalized * weight
            totalWeight += weight
        }
        return if (totalWeight > 0.0) (score / totalWeight).coerceIn(0.0, 1.0) else 0.0
    }

    fun getRankingProfile(vertical: PivaVerticalId?): VerticalRankingProfile {
        val profileKey = vertical?.let { verticalRegistry[it]?.rankingProfile } ?: "general_v1"
        return rankingProfiles[profileKey] ?: rankingProfiles.getValue("general_v1")
    }

    /**
     * Evaluates a website result against the active vertical's versioned ranking profile AND
     * enforces structured search operator filters (`site:`, `filetype:`, `-filetype:`, `-excluded`,
     * `"exact phrase"`).
     */
    fun rerankWebsitesWithVerticalProfile(
        websites: List<WebsiteSearchResult>,
        routed: RoutedUniversalQuery,
        quickFilter: String? = null
    ): List<WebsiteSearchResult> {
        if (websites.isEmpty()) return emptyList()
        val ops = routed.operators
        val profile = getRankingProfile(routed.primaryVertical)
        val primaryConfig = routed.primaryVertical?.let { verticalRegistry[it] }
        val secondaryDomains = routed.secondaryVerticals
            .flatMap { verticalRegistry[it]?.authorityDomains.orEmpty() }
            .toSet()

        // 1. Apply deterministic operator filters (never treat operators as noise)
        val filtered = websites.filter { site ->
            val host = site.domain.lowercase().removePrefix("www.").removePrefix("m.")
            val combined = "${site.title} ${site.snippet} ${site.url} ${site.domain}".lowercase()
            val urlPath = site.url.substringBefore("?").lowercase()

            if (ops.siteDomain != null && host != ops.siteDomain && !host.endsWith(".${ops.siteDomain}")) {
                return@filter false
            }
            if (ops.filetype != null && !urlPath.endsWith(".${ops.filetype}") && !combined.contains(ops.filetype)) {
                return@filter false
            }
            if (ops.excludedFiletype != null && urlPath.endsWith(".${ops.excludedFiletype}")) {
                return@filter false
            }
            if (ops.excludedTerms.any { term -> combined.contains(term) }) {
                return@filter false
            }
            if (ops.exactPhrases.isNotEmpty() && ops.exactPhrases.none { phrase -> combined.contains(phrase.lowercase()) }) {
                // Keep only if strong match exists when exact phrase is missing from snippet
                if (websites.count { s -> ops.exactPhrases.any { p -> "${s.title} ${s.snippet}".lowercase().contains(p.lowercase()) } } >= 2) {
                    return@filter false
                }
            }
            true
        }.ifEmpty { websites }

        // 2. Apply vertical-specific quick filter chip if active
        val quickFiltered = if (!quickFilter.isNullOrBlank()) {
            val qf = quickFilter.lowercase()
            filtered.filter { site ->
                val meta = extractVerticalCardMetadata(site, routed.primaryVertical)
                val combined = "${site.title} ${site.snippet} ${site.domain} ${site.sourceNode} ${meta?.badges?.joinToString(" ").orEmpty()}".lowercase()
                when {
                    qf.contains("clinical") -> combined.contains("pubmed") || combined.contains("clinical") || combined.contains("trial") || combined.contains("study")
                    qf.contains("guideline") -> combined.contains("guideline") || combined.contains("who.int") || combined.contains("cdc.gov") || combined.contains("nhs.uk")
                    qf.contains("patient") -> combined.contains("mayoclinic") || combined.contains("medlineplus") || combined.contains("clevelandclinic")
                    qf.contains("fda") -> combined.contains("fda.gov") || combined.contains("who.int") || combined.contains("cdc.gov")
                    qf.contains("free") -> combined.contains("free") || combined.contains("khanacademy") || combined.contains("ocw.mit") || combined.contains("openstax") || combined.contains("open source")
                    qf.contains("beginner") -> combined.contains("beginner") || combined.contains("intro") || combined.contains("basics") || combined.contains("w3schools")
                    qf.contains("university") -> combined.contains(".edu") || combined.contains("mit") || combined.contains("harvard") || combined.contains("stanford") || combined.contains("coursera") || combined.contains("edx")
                    qf.contains("certificate") -> combined.contains("certif") || combined.contains("coursera") || combined.contains("edx")
                    qf.contains("official docs") -> combined.contains("developer.") || combined.contains("docs.") || combined.contains("kotlinlang") || combined.contains("mozilla")
                    qf.contains("tutorial") -> combined.contains("w3schools") || combined.contains("geeksforgeeks") || combined.contains("tutorialspoint") || combined.contains("freecodecamp")
                    qf.contains("stack overflow") -> combined.contains("stackoverflow")
                    qf.contains("github") -> combined.contains("github.com") || combined.contains("gitlab.com")
                    qf.contains("remote") -> combined.contains("remote")
                    qf.contains("local store") -> combined.contains("daraz") || combined.contains("hamrobazaar") || combined.contains("flipkart")
                    qf.contains("global store") -> combined.contains("amazon") || combined.contains("alibaba") || combined.contains("ebay") || combined.contains("walmart")
                    qf.contains("sec") -> combined.contains("sec.gov") || combined.contains("10-k") || combined.contains("filing")
                    qf.contains("cve") -> combined.contains("cve") || combined.contains("nvd.nist")
                    else -> combined.contains(qf.substringBefore(" "))
                }
            }.ifEmpty { filtered }
        } else {
            filtered
        }

        // 3. Score with versioned vertical profile + domain cap diversity
        val scored = quickFiltered.map { site ->
            val host = site.domain.lowercase().removePrefix("www.").removePrefix("m.")
            val combined = "${site.title} ${site.snippet}".lowercase()
            val normRel = (site.score.totalScore / 35.0).coerceIn(0.15, 1.0)
            val isPrimaryAuth = primaryConfig?.authorityDomains?.any { host == it || host.endsWith(".$it") } == true
            val isSecondaryAuth = secondaryDomains.any { host == it || host.endsWith(".$it") }
            val authority = when {
                isPrimaryAuth -> 0.96
                isSecondaryAuth -> 0.80
                host.endsWith(".gov") || host.endsWith(".edu") || host.endsWith(".org") -> 0.82
                else -> 0.52
            }
            val evidenceOrQuality = when {
                host.contains("pubmed") || host.contains("clinicaltrials") || host.contains("arxiv") || host.contains("who.int") || host.contains("cdc.gov") || host.contains("nvd.nist") -> 0.96
                isPrimaryAuth -> 0.86
                site.snippet.length >= 140 -> 0.72
                else -> 0.50
            }
            val freshness = if (site.publishedHint?.contains("live", true) == true || site.sourceNode.contains("RSS", true)) 0.94 else 0.68
            val completeness = ((if (site.title.length >= 16) 0.35 else 0.15) +
                (if (site.snippet.length >= 90) 0.35 else 0.15) +
                (if (!site.publishedHint.isNullOrBlank()) 0.15 else 0.0) +
                (if (site.url.startsWith("https://")) 0.15 else 0.0)).coerceIn(0.0, 1.0)
            val entityOrSymbol = if (ops.ticker != null && combined.contains(ops.ticker.lowercase())) 0.98
            else if (ops.brand != null && combined.contains(ops.brand.lowercase())) 0.95
            else if (Regex("cve-\\d{4}-\\d+", RegexOption.IGNORE_CASE).containsMatchIn(combined)) 0.96
            else normRel

            val featureMap = mapOf(
                "relevance" to normRel,
                "semantic" to normRel,
                "quality" to evidenceOrQuality,
                "authority" to authority,
                "sourceAuthority" to authority,
                "providerAuthority" to authority,
                "technicalAuthority" to authority,
                "merchantTrust" to authority,
                "evidenceQuality" to evidenceOrQuality,
                "educationalQuality" to evidenceOrQuality,
                "documentationQuality" to evidenceOrQuality,
                "codeQuality" to evidenceOrQuality,
                "discussionQuality" to evidenceOrQuality,
                "reviewQuality" to evidenceOrQuality,
                "freshness" to freshness,
                "offerFreshness" to freshness,
                "completeness" to completeness,
                "entityMatch" to entityOrSymbol,
                "clinicalMatch" to entityOrSymbol,
                "specificationMatch" to entityOrSymbol,
                "curriculumMatch" to entityOrSymbol,
                "versionCompatibility" to entityOrSymbol,
                "exactSymbolMatch" to entityOrSymbol,
                "levelMatch" to if (ops.educationLevel != null && combined.contains(ops.educationLevel)) 0.96 else 0.70,
                "availability" to if (combined.contains("out of stock")) 0.20 else 0.85,
                "originality" to if (site.sourceNode.contains("RSS", true) || isPrimaryAuth) 0.88 else 0.62,
                "diversity" to 0.78,
                "engagementQuality" to 0.74,
                "threadContext" to 0.72
            )
            val verticalScore = weightedRank(
                features = featureMap,
                weights = profile.weights,
                strictMissingDataPolicy = profile.strictMissingDataPolicy
            )
            val blendedTotal = (site.score.totalScore * 0.65) + (verticalScore * 18.0)
            val updatedTags = buildList {
                routed.primaryVertical?.shortLabel?.let { add(it) }
                addAll(site.tags)
            }.distinct().take(5)

            site.copy(
                score = site.score.copy(totalScore = blendedTotal),
                tags = updatedTags
            ) to verticalScore
        }.sortedByDescending { it.first.score.totalScore }

        // 4. Respect profile.maxResultsPerDomain diversity cap while preserving overflow after top slots
        val domainCounts = HashMap<String, Int>()
        val topDiverse = mutableListOf<WebsiteSearchResult>()
        val overflow = mutableListOf<WebsiteSearchResult>()
        for ((site, _) in scored) {
            val host = site.domain.lowercase().removePrefix("www.").removePrefix("m.")
            val count = domainCounts.getOrDefault(host, 0)
            if (count < profile.maxResultsPerDomain) {
                domainCounts[host] = count + 1
                topDiverse.add(site)
            } else {
                overflow.add(site)
            }
        }
        return topDiverse + overflow
    }

    /**
     * Extracts structured specialist metadata for vertical-specific result cards (Section 46).
     * Never fabricates medical credentials, drug approvals, or missing prices — only surfaces
     * verified cues actually present in the domain, URL, title, or snippet.
     */
    fun extractVerticalCardMetadata(
        site: WebsiteSearchResult,
        activeVertical: PivaVerticalId?
    ): VerticalCardMetadata? {
        val host = site.domain.lowercase().removePrefix("www.").removePrefix("m.")
        val combined = "${site.title} ${site.snippet} ${site.url}".lowercase()

        val inferredVertical = activeVertical ?: when {
            verticalRegistry[PivaVerticalId.HEALTH]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.HEALTH
            verticalRegistry[PivaVerticalId.ECOMMERCE]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.ECOMMERCE
            verticalRegistry[PivaVerticalId.EDUCATION]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.EDUCATION
            verticalRegistry[PivaVerticalId.CODING]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.CODING
            verticalRegistry[PivaVerticalId.FINANCE]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.FINANCE
            verticalRegistry[PivaVerticalId.JOBS]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.JOBS
            verticalRegistry[PivaVerticalId.TRAVEL]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.TRAVEL
            verticalRegistry[PivaVerticalId.CYBERSECURITY]?.authorityDomains?.any { host.endsWith(it) } == true -> PivaVerticalId.CYBERSECURITY
            else -> null
        } ?: return null

        return when (inferredVertical) {
            PivaVerticalId.HEALTH -> {
                val docType = when {
                    host.contains("clinicaltrials") -> "Clinical Trial Record"
                    host.contains("pubmed") || host.contains("pmc.ncbi") -> "Peer-Reviewed Study"
                    host.contains("who.int") || host.contains("cdc.gov") || host.contains("fda.gov") -> "Public Health Regulator"
                    host.contains("mayoclinic") || host.contains("clevelandclinic") || host.contains("nhs.uk") || host.contains("medlineplus") -> "Clinical Patient Info"
                    else -> "Health Reference"
                }
                val institution = when {
                    host.contains("mayoclinic") -> "Mayo Clinic"
                    host.contains("pubmed") || host.contains("nih.gov") -> "NIH / NLM"
                    host.contains("who.int") -> "World Health Organization"
                    host.contains("cdc.gov") -> "CDC"
                    host.contains("fda.gov") -> "U.S. FDA"
                    host.contains("nhs.uk") -> "UK NHS"
                    host.contains("clevelandclinic") -> "Cleveland Clinic"
                    else -> site.domain
                }
                VerticalCardMetadata(
                    vertical = PivaVerticalId.HEALTH,
                    contentTypeLabel = docType,
                    badges = listOfNotNull("Health", docType, institution, site.publishedHint?.takeIf { it.isNotBlank() }),
                    institutionOrProvider = institution,
                    levelOrStudyType = docType,
                    secondaryMeta = "Informational reference — not medical diagnosis"
                )
            }
            PivaVerticalId.ECOMMERCE -> {
                val priceMatch = Regex("""(\$|USD|EUR|€|£|INR|₹|NPR|Rs\.?)\s?([0-9,]+(?:\.[0-9]{2})?)""").find("${site.title} ${site.snippet}")
                val priceDisplay = priceMatch?.value?.trim()
                val currency = priceMatch?.groupValues?.getOrNull(1)
                val merchant = when {
                    host.contains("amazon") -> "Amazon"
                    host.contains("alibaba") -> "Alibaba"
                    host.contains("flipkart") -> "Flipkart"
                    host.contains("daraz") -> "Daraz"
                    host.contains("hamrobazaar") -> "HamroBazar"
                    host.contains("ebay") -> "eBay"
                    host.contains("walmart") -> "Walmart"
                    host.contains("bestbuy") -> "Best Buy"
                    else -> site.domain
                }
                val condition = when {
                    combined.contains("refurbished") -> "Refurbished"
                    combined.contains("used") -> "Used"
                    else -> "Retail Listing"
                }
                VerticalCardMetadata(
                    vertical = PivaVerticalId.ECOMMERCE,
                    contentTypeLabel = "Product",
                    badges = listOfNotNull("Shopping", merchant, priceDisplay, condition),
                    institutionOrProvider = merchant,
                    priceDisplay = priceDisplay ?: "Check Live Price",
                    currency = currency,
                    availabilityOrStatus = if (combined.contains("out of stock")) "Out of Stock" else "Live Offer",
                    secondaryMeta = condition,
                    supportsComparison = true
                )
            }
            PivaVerticalId.EDUCATION -> {
                val isFree = combined.contains("free") || host.contains("khanacademy") || host.contains("ocw.mit") || host.contains("openstax")
                val level = when {
                    combined.contains("beginner") || combined.contains("intro") -> "Beginner"
                    combined.contains("advanced") || combined.contains("graduate") -> "Advanced"
                    combined.contains("intermediate") -> "Intermediate"
                    else -> "All Levels"
                }
                val provider = when {
                    host.contains("khanacademy") -> "Khan Academy"
                    host.contains("coursera") -> "Coursera"
                    host.contains("edx.org") -> "edX"
                    host.contains("mit.edu") -> "MIT OpenCourseWare"
                    host.contains("openstax") -> "OpenStax"
                    host.contains("udemy") -> "Udemy"
                    host.contains("w3schools") -> "W3Schools"
                    else -> site.domain
                }
                val cert = if (combined.contains("certif")) "Certificate" else null
                VerticalCardMetadata(
                    vertical = PivaVerticalId.EDUCATION,
                    contentTypeLabel = "Learning Resource",
                    badges = listOfNotNull("Education", provider, if (isFree) "Free" else "Course", level, cert),
                    institutionOrProvider = provider,
                    priceDisplay = if (isFree) "Free" else "Paid / Audit",
                    levelOrStudyType = level,
                    availabilityOrStatus = cert ?: "Self-Paced",
                    supportsComparison = true
                )
            }
            PivaVerticalId.CODING -> {
                val detectedLang = listOf("Kotlin", "Python", "JavaScript", "TypeScript", "HTML", "CSS", "Java", "Rust", "SQL", "Go", "C++", "Swift", "Dart")
                    .firstOrNull { combined.contains(it.lowercase()) }
                val docKind = when {
                    host.contains("github.com") || host.contains("gitlab.com") -> "Repository"
                    host.contains("stackoverflow.com") -> "Q&A Answer"
                    host.contains("w3schools") || host.contains("geeksforgeeks") || host.contains("tutorialspoint") -> "Interactive Tutorial"
                    else -> "API Docs"
                }
                VerticalCardMetadata(
                    vertical = PivaVerticalId.CODING,
                    contentTypeLabel = docKind,
                    badges = listOfNotNull("Coding", docKind, detectedLang, site.domain),
                    institutionOrProvider = site.domain,
                    levelOrStudyType = detectedLang ?: docKind
                )
            }
            PivaVerticalId.FINANCE -> {
                val docKind = when {
                    host.contains("sec.gov") -> "SEC Filing"
                    host.contains("investopedia") -> "Financial Education"
                    host.contains("cnbc") || host.contains("moneycontrol") || host.contains("livemint") || host.contains("investing") -> "Market News & Data"
                    else -> "Finance Reference"
                }
                VerticalCardMetadata(
                    vertical = PivaVerticalId.FINANCE,
                    contentTypeLabel = docKind,
                    badges = listOfNotNull("Finance", docKind, site.publishedHint?.takeIf { it.isNotBlank() }),
                    institutionOrProvider = site.domain,
                    secondaryMeta = "Verify live timestamps on original exchange"
                )
            }
            PivaVerticalId.JOBS -> {
                val mode = when {
                    combined.contains("remote") -> "Remote"
                    combined.contains("hybrid") -> "Hybrid"
                    else -> "Onsite / Listed"
                }
                VerticalCardMetadata(
                    vertical = PivaVerticalId.JOBS,
                    contentTypeLabel = "Job Listing",
                    badges = listOfNotNull("Jobs", mode, site.domain),
                    institutionOrProvider = site.domain,
                    availabilityOrStatus = mode
                )
            }
            PivaVerticalId.TRAVEL -> {
                val kind = when {
                    combined.contains("hotel") || combined.contains("resort") -> "Hotels"
                    combined.contains("flight") -> "Flights"
                    else -> "Destination"
                }
                VerticalCardMetadata(
                    vertical = PivaVerticalId.TRAVEL,
                    contentTypeLabel = kind,
                    badges = listOfNotNull("Travel", kind, site.domain),
                    institutionOrProvider = site.domain
                )
            }
            PivaVerticalId.CYBERSECURITY -> {
                val cve = Regex("CVE-\\d{4}-\\d+", RegexOption.IGNORE_CASE).find("${site.title} ${site.snippet}")?.value?.uppercase()
                VerticalCardMetadata(
                    vertical = PivaVerticalId.CYBERSECURITY,
                    contentTypeLabel = cve ?: "Security Advisory",
                    badges = listOfNotNull("Security", cve, site.domain),
                    institutionOrProvider = site.domain
                )
            }
            else -> VerticalCardMetadata(
                vertical = inferredVertical,
                contentTypeLabel = inferredVertical.shortLabel,
                badges = listOf(inferredVertical.shortLabel, site.domain),
                institutionOrProvider = site.domain
            )
        }
    }
}
