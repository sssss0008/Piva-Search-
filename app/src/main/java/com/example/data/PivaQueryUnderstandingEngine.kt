package com.example.data

import com.example.data.remote.PivaHybridLinkRanker
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Primary and Secondary Search Intent Taxonomy (multi-label, inspired by SetFit, fastText,
 * GLiNER zero-shot NER, spaCy entity linking, and BGE-M3 semantic prototype matching).
 */
enum class PivaSearchIntention(val wireName: String, val displayLabel: String) {
    COUNTRY_OVERVIEW("country_overview", "Country Overview"),
    CITY_OVERVIEW("city_overview", "City Overview"),
    COMPANY_OVERVIEW("company_overview", "Company Overview"),
    PERSON_PROFILE("person_profile", "Person Profile"),
    GENERAL_INFORMATIONAL("informational", "General Information"),
    LATEST_NEWS("latest_news", "Latest News"),
    EDUCATIONAL("educational", "Educational & Learning"),
    HISTORICAL("historical", "Historical"),
    FINANCIAL("financial", "Financial & Markets"),
    STATISTICAL("statistical", "Statistics & Data"),
    COMPARATIVE("comparative", "Comparison"),
    NAVIGATIONAL("navigational", "Website Navigation"),
    TRANSACTIONAL("transactional", "Shopping & Commercial"),
    IMAGE_SEARCH("image_search", "Image Discovery"),
    VIDEO_SEARCH("video_search", "Video Discovery"),
    SOCIAL_MEDIA("social_media", "Social Discussions"),
    ACADEMIC_RESEARCH("academic_research", "Academic Research"),
    TECHNICAL("technical", "Technical & Coding"),
    LOCAL_DISCOVERY("local_discovery", "Local & Travel"),
    REAL_TIME_LIVE("real_time_live", "Live & Real-Time");

    val label: String get() = displayLabel
}

enum class PivaEntityType(val wireName: String, val label: String) {
    COUNTRY("country", "Country"),
    CITY_OR_REGION("location", "City / Region"),
    COMPANY("company", "Company"),
    ORGANIZATION("organization", "Organization"),
    PERSON("person", "Person"),
    TECHNOLOGY("technology", "Technology"),
    PRODUCT_OR_BRAND("product", "Product / Brand"),
    FINANCIAL_INSTRUMENT("financial_instrument", "Financial Instrument"),
    SCIENTIFIC_CONCEPT("concept", "Scientific / Concept"),
    EVENT("event", "Event"),
    GENERAL_TOPIC("topic", "General Topic")
}

enum class PivaFreshnessPriority(val wireName: String) {
    LOW("low"),
    MEDIUM("medium"),
    HIGH("high");

    val label: String get() = wireName.replaceFirstChar { it.uppercase() }
}

enum class PivaExpectedContentType(val wireName: String, val label: String) {
    REFERENCE_OVERVIEW("reference_overview", "Authoritative Overview"),
    NEWS_FEED("news_feed", "Latest News"),
    FINANCIAL_DATA("financial_data", "Financial Reports & Metrics"),
    STATISTICAL_DATASET("statistical_dataset", "Statistics & Official Data"),
    MEDIA_IMAGES("media_images", "Images & Visuals"),
    MEDIA_VIDEOS("media_videos", "Videos"),
    SOCIAL_DISCUSSIONS("social_discussions", "Public Social Posts"),
    ACADEMIC_PAPERS("academic_papers", "Research Papers"),
    TECHNICAL_DOCS("technical_docs", "Documentation & Code"),
    COMPARISON_MATRIX("comparison_matrix", "Side-by-Side Comparison"),
    LOCAL_TRAVEL("local_travel", "Travel & Local Guides"),
    NAVIGATIONAL_PORTAL("navigational_portal", "Official Website")
}

/**
 * Fine-grained question shape & expected answer format parsed by Piva's NLP layer.
 * Drives both LLM adaptive prompt blueprints and multi-document extractive lead selection.
 */
enum class PivaQuestionFocus(val wireName: String, val label: String) {
    WHO("who", "Person, Creator or Leadership"),
    WHAT_DEFINITION("what_definition", "Definition & Core Meaning"),
    WHEN_TIMELINE("when_timeline", "Date, Year & Chronology"),
    WHERE_LOCATION("where_location", "Location & Geography"),
    WHY_CAUSE("why_cause", "Root Cause & Mechanism"),
    HOW_PROCESS("how_process", "Step-by-Step Guide & How-To"),
    HOW_MANY_METRIC("how_many_metric", "Exact Figure, Statistic or Count"),
    PROS_AND_CONS("pros_and_cons", "Advantages, Drawbacks & Trade-offs"),
    COMPARE_VERSUS("compare_versus", "Side-by-Side Comparison"),
    BEST_RECOMMENDATION("best_recommendation", "Top Picks & Recommendations"),
    GENERAL_OVERVIEW("general_overview", "Comprehensive Overview")
}

data class PivaRecognizedEntity(
    val name: String,
    val type: PivaEntityType,
    val entityId: String? = null,
    val aliases: List<String> = emptyList(),
    val countryIso2: String? = null,
    val officialDomainHint: String? = null
)

data class PivaIntentPrediction(
    val intention: PivaSearchIntention,
    val confidence: Double
)

data class PivaTemporalRequirements(
    val freshnessRequired: Boolean,
    val priority: PivaFreshnessPriority,
    val explicitTimeCue: String? = null
)

data class PivaContentFilterProfile(
    val preferReferencePages: Boolean,
    val preferOfficialSources: Boolean,
    val preferStatistics: Boolean,
    val preferNewsInPrimary: Boolean,
    val preferSocialInPrimary: Boolean,
    val includeCategories: List<String>,
    val excludeFromPrimaryResults: List<String>
)

data class PivaDisambiguationChoice(
    val label: String,
    val entityType: PivaEntityType,
    val disambiguatedQuery: String,
    val shortHint: String
)

data class PivaIntentRankingWeights(
    val relevanceWeight: Double,
    val entityMatchWeight: Double,
    val authorityWeight: Double,
    val coverageWeight: Double,
    val freshnessWeight: Double,
    val newsPrimaryMultiplier: Double,
    val socialPrimaryMultiplier: Double,
    val referencePrimaryMultiplier: Double,
    val govPortalMultiplier: Double = if (referencePrimaryMultiplier >= 1.15) 1.24 else 1.05
)

data class PivaCoverageAssessment(
    val relevantSourceCount: Int,
    val independentDomainCount: Int,
    val hasPrimaryAuthority: Boolean,
    val isInsufficient: Boolean,
    val coverageConfidencePercent: Int,
    val limitationNotice: String?
)

/**
 * Full structured output of the Piva Query Understanding Engine for every user query.
 */
data class PivaQueryUnderstandingResult(
    val originalQuery: String,
    val normalizedQuery: String,
    val language: String,
    val mainTopic: String,
    val mainEntity: PivaRecognizedEntity,
    val primaryIntention: PivaSearchIntention,
    val secondaryIntentions: List<PivaSearchIntention>,
    val intentPredictions: List<PivaIntentPrediction>,
    val expectedInformationCategory: String,
    val temporalRequirements: PivaTemporalRequirements,
    val contentType: PivaExpectedContentType,
    val contentFilters: PivaContentFilterProfile,
    val relevantSubtopics: List<String>,
    val ambiguityDetected: Boolean,
    val disambiguationChoices: List<PivaDisambiguationChoice>,
    val confidenceLevel: Double,
    val expandedQueries: List<String>,
    val semanticConceptAliases: List<String>,
    val rankingWeights: PivaIntentRankingWeights,
    val searchMode: String,
    val correctedQuery: String = normalizedQuery,
    val wasSpellCorrected: Boolean = false,
    val questionFocus: PivaQuestionFocus = PivaQuestionFocus.GENERAL_OVERVIEW,
    val comparedEntities: List<String> = emptyList()
) {
    val subtopics: List<String> get() = relevantSubtopics
    val topicDomain: String get() = expectedInformationCategory
}

/**
 * Zero-Latency Hybrid Query Understanding, Intent Classification, Zero-Shot Entity Recognition,
 * Entity Disambiguation, Semantic Concept Mapping & Dynamic Ranking Profile Engine.
 *
 * Ensemble layers:
 * 1. Query normalization, typo/punctuation cleanup, and script-based multilingual language detection.
 * 2. Deterministic precision rules for explicit temporal, media, social, financial, and comparative cues.
 * 3. Lightweight fastText/SetFit-style 128-dim semantic prototype classifier (cosine similarity against
 *    curated multi-intent prototypes — zero network latency).
 * 4. GLiNER/spaCy-style zero-shot entity recognition & alias resolution (countries, cities, companies,
 *    technologies, ambiguous polysemous entities with explicit disambiguation choices).
 * 5. Semantic concept understanding (e.g. "Why do prices increase over time?" -> "inflation") and
 *    intent-preserving query expansion.
 * 6. Dynamic intent-specific ranking weight profile so broad entity queries like "India" prioritize
 *    authoritative country overviews rather than random news or social posts.
 */
object PivaQueryUnderstandingEngine {

    private val understandingCache = ConcurrentHashMap<String, PivaQueryUnderstandingResult>()

    private data class CountryMetadata(
        val canonicalName: String,
        val iso2: String,
        val qid: String,
        val officialGovDomain: String,
        val aliases: List<String>
    )

    private val KNOWN_COUNTRIES: Map<String, CountryMetadata> = buildMap {
        fun add(name: String, iso2: String, qid: String, gov: String, vararg aliases: String) {
            val meta = CountryMetadata(name, iso2, qid, gov, aliases.toList())
            put(name.lowercase(Locale.US), meta)
            aliases.forEach { put(it.lowercase(Locale.US), meta) }
        }
        add("India", "IN", "Q668", "india.gov.in", "republic of india", "bharat", "hindustan")
        add("Nepal", "NP", "Q837", "nepal.gov.np", "federal democratic republic of nepal")
        add("United States", "US", "Q30", "usa.gov", "usa", "u.s.", "u.s.a.", "america", "united states of america")
        add("United Kingdom", "GB", "Q145", "gov.uk", "uk", "britain", "great britain", "england")
        add("China", "CN", "Q148", "gov.cn", "prc", "people's republic of china")
        add("Japan", "JP", "Q17", "japan.go.jp", "nippon")
        add("Germany", "DE", "Q183", "bundesregierung.de", "deutschland")
        add("France", "FR", "Q142", "gouvernement.fr", "french republic")
        add("Canada", "CA", "Q16", "canada.ca")
        add("Australia", "AU", "Q408", "australia.gov.au")
        add("Brazil", "BR", "Q155", "gov.br", "brasil")
        add("Russia", "RU", "Q159", "government.ru", "russian federation")
        add("South Korea", "KR", "Q884", "korea.net", "republic of korea", "korea")
        add("Italy", "IT", "Q38", "governo.it")
        add("Spain", "ES", "Q29", "lamoncloa.gob.es")
        add("Mexico", "MX", "Q96", "gob.mx")
        add("Indonesia", "ID", "Q252", "indonesia.go.id")
        add("Singapore", "SG", "Q334", "gov.sg")
        add("Switzerland", "CH", "Q39", "admin.ch")
        add("Netherlands", "NL", "Q55", "government.nl", "holland")
        add("Sweden", "SE", "Q34", "government.se")
        add("Norway", "NO", "Q20", "regjeringen.no")
        add("Denmark", "DK", "Q35", "denmark.dk")
        add("Finland", "FI", "Q33", "valtioneuvosto.fi")
        add("Poland", "PL", "Q36", "gov.pl")
        add("Ukraine", "UA", "Q212", "kmu.gov.ua")
        add("Turkey", "TR", "Q43", "turkiye.gov.tr", "turkiye")
        add("Saudi Arabia", "SA", "Q851", "my.gov.sa")
        add("United Arab Emirates", "AE", "Q878", "u.ae", "uae")
        add("Israel", "IL", "Q801", "gov.il")
        add("Egypt", "EG", "Q79", "egypt.gov.eg")
        add("South Africa", "ZA", "Q258", "gov.za")
        add("Nigeria", "NG", "Q1033", "nigeria.gov.ng")
        add("Kenya", "KE", "Q114", "mygov.go.ke")
        add("Pakistan", "PK", "Q843", "pakistan.gov.pk")
        add("Bangladesh", "BD", "Q902", "bangladesh.gov.bd")
        add("Sri Lanka", "LK", "Q854", "gov.lk")
        add("Bhutan", "BT", "Q917", "bhutan.gov.bt")
        add("Maldives", "MV", "Q826", "presidency.gov.mv")
        add("Thailand", "TH", "Q869", "thaigov.go.th")
        add("Vietnam", "VN", "Q881", "chinhphu.vn")
        add("Malaysia", "MY", "Q833", "malaysia.gov.my")
        add("Philippines", "PH", "Q928", "gov.ph")
        add("New Zealand", "NZ", "Q664", "govt.nz")
        add("Argentina", "AR", "Q414", "argentina.gob.ar")
        add("Chile", "CL", "Q298", "gob.cl")
        add("Colombia", "CO", "Q739", "gov.co")
        add("Peru", "PE", "Q419", "gob.pe")
        add("Ireland", "IE", "Q27", "gov.ie")
        add("Portugal", "PT", "Q45", "portugal.gov.pt")
        add("Greece", "GR", "Q41", "gov.gr")
        add("Belgium", "BE", "Q31", "belgium.be")
        add("Austria", "AT", "Q40", "bundeskanzleramt.gv.at")
        add("Iran", "IR", "Q794", "president.ir")
        add("Iraq", "IQ", "Q796", "gds.gov.iq")
        add("Qatar", "QA", "Q846", "hukoomi.gov.qa")
        add("Morocco", "MA", "Q1028", "maroc.ma")
        add("Ethiopia", "ET", "Q115", "ethiopia.gov.et")
        add("Taiwan", "TW", "Q865", "taiwan.gov.tw")
        add("Afghanistan", "AF", "Q889", "afghanistan.gov.af")
        add("Myanmar", "MM", "Q836", "myanmar.gov.mm", "burma")
        add("Cambodia", "KH", "Q424", "cambodia.gov.kh")
    }

    private val KNOWN_CITIES = setOf(
        "new delhi", "delhi", "mumbai", "bengaluru", "bangalore", "kolkata", "chennai", "hyderabad",
        "kathmandu", "pokhara", "lalitpur", "biratnagar", "new york", "london", "tokyo", "paris",
        "berlin", "singapore", "dubai", "sydney", "toronto", "san francisco", "seattle", "chicago",
        "los angeles", "beijing", "shanghai", "hong kong", "seoul", "bangkok", "zurich", "geneva",
        "amsterdam", "rome", "madrid", "barcelona", "istanbul", "cairo", "nairobi", "lagos",
        "sao paulo", "mexico city", "buenos aires", "vienna", "prague", "stockholm", "oslo"
    )

    private val KNOWN_COMPANIES: Map<String, Pair<String, String>> = mapOf(
        "nvidia" to ("NVIDIA" to "nvidia.com"),
        "microsoft" to ("Microsoft" to "microsoft.com"),
        "google" to ("Google" to "google.com"),
        "alphabet" to ("Alphabet Inc." to "abc.xyz"),
        "meta" to ("Meta Platforms" to "meta.com"),
        "openai" to ("OpenAI" to "openai.com"),
        "anthropic" to ("Anthropic" to "anthropic.com"),
        "spacex" to ("SpaceX" to "spacex.com"),
        "netflix" to ("Netflix" to "netflix.com"),
        "intel" to ("Intel" to "intel.com"),
        "amd" to ("AMD" to "amd.com"),
        "samsung" to ("Samsung" to "samsung.com"),
        "sony" to ("Sony" to "sony.com"),
        "toyota" to ("Toyota" to "toyota.com"),
        "alibaba" to ("Alibaba Group" to "alibaba.com"),
        "tencent" to ("Tencent" to "tencent.com"),
        "tata" to ("Tata Group" to "tata.com"),
        "infosys" to ("Infosys" to "infosys.com"),
        "reliance" to ("Reliance Industries" to "ril.com"),
        "ibm" to ("IBM" to "ibm.com"),
        "oracle" to ("Oracle" to "oracle.com"),
        "salesforce" to ("Salesforce" to "salesforce.com"),
        "spotify" to ("Spotify" to "spotify.com"),
        "uber" to ("Uber" to "uber.com"),
        "airbnb" to ("Airbnb" to "airbnb.com"),
        "stripe" to ("Stripe" to "stripe.com"),
        "shopify" to ("Shopify" to "shopify.com"),
        "cloudflare" to ("Cloudflare" to "cloudflare.com"),
        "deepseek" to ("DeepSeek" to "deepseek.com")
    )

    private val KNOWN_TECH_ENTITIES = setOf(
        "kotlin", "rust", "golang", "typescript", "javascript", "react", "flutter", "android",
        "docker", "kubernetes", "postgresql", "mongodb", "redis", "opensearch", "elasticsearch",
        "tensorflow", "pytorch", "spacy", "llamaindex", "haystack", "setfit", "fasttext", "gliner",
        "html", "css", "sql", "graphql", "linux", "git", "github", "firebase", "jetpack compose"
    )

    /**
     * Polysemous ambiguous entities that require explicit disambiguation choices when searched bare.
     */
    private val AMBIGUOUS_ENTITIES: Map<String, List<PivaDisambiguationChoice>> = mapOf(
        "apple" to listOf(
            PivaDisambiguationChoice("Apple Inc. (Company)", PivaEntityType.COMPANY, "Apple Inc technology company", "Consumer electronics & software company"),
            PivaDisambiguationChoice("Apple (Fruit)", PivaEntityType.SCIENTIFIC_CONCEPT, "apple fruit nutrition botany", "Edible fruit of Malus domestica"),
            PivaDisambiguationChoice("Apple Stock & Financials", PivaEntityType.FINANCIAL_INSTRUMENT, "AAPL Apple financial results stock", "NASDAQ: AAPL financial overview")
        ),
        "jordan" to listOf(
            PivaDisambiguationChoice("Jordan (Country)", PivaEntityType.COUNTRY, "Jordan country overview Middle East", "Hashemite Kingdom of Jordan"),
            PivaDisambiguationChoice("Michael Jordan (Athlete)", PivaEntityType.PERSON, "Michael Jordan biography basketball", "NBA Hall of Fame basketball player"),
            PivaDisambiguationChoice("Air Jordan (Brand)", PivaEntityType.PRODUCT_OR_BRAND, "Air Jordan Nike sneaker brand", "Footwear & apparel brand")
        ),
        "mercury" to listOf(
            PivaDisambiguationChoice("Mercury (Planet)", PivaEntityType.SCIENTIFIC_CONCEPT, "Mercury planet solar system astronomy", "Smallest & innermost solar system planet"),
            PivaDisambiguationChoice("Mercury (Chemical Element)", PivaEntityType.SCIENTIFIC_CONCEPT, "Mercury chemical element Hg periodic table", "Liquid metal element (atomic number 80)"),
            PivaDisambiguationChoice("Freddie Mercury (Musician)", PivaEntityType.PERSON, "Freddie Mercury biography Queen", "Lead vocalist of rock band Queen")
        ),
        "java" to listOf(
            PivaDisambiguationChoice("Java (Programming Language)", PivaEntityType.TECHNOLOGY, "Java programming language documentation", "Object-oriented JVM language"),
            PivaDisambiguationChoice("Java (Island, Indonesia)", PivaEntityType.CITY_OR_REGION, "Java island Indonesia geography population", "Most populous island in Indonesia"),
            PivaDisambiguationChoice("Java Coffee", PivaEntityType.PRODUCT_OR_BRAND, "Java coffee beans origin", "Coffee cultivated on the island of Java")
        ),
        "python" to listOf(
            PivaDisambiguationChoice("Python (Programming Language)", PivaEntityType.TECHNOLOGY, "Python programming language tutorial documentation", "High-level general-purpose language"),
            PivaDisambiguationChoice("Python (Snake / Animal)", PivaEntityType.SCIENTIFIC_CONCEPT, "python snake species biology habitat", "Nonvenomous constrictor snake family")
        ),
        "tesla" to listOf(
            PivaDisambiguationChoice("Tesla, Inc. (Company)", PivaEntityType.COMPANY, "Tesla Inc electric vehicles company overview", "EV, energy storage & AI company"),
            PivaDisambiguationChoice("Nikola Tesla (Inventor)", PivaEntityType.PERSON, "Nikola Tesla biography inventions", "Electrical engineer & AC electricity pioneer"),
            PivaDisambiguationChoice("Tesla (Magnetic Unit)", PivaEntityType.SCIENTIFIC_CONCEPT, "tesla unit magnetic flux density physics", "SI derived unit of magnetic field strength")
        ),
        "amazon" to listOf(
            PivaDisambiguationChoice("Amazon (Company)", PivaEntityType.COMPANY, "Amazon company e-commerce AWS overview", "Global technology, retail & cloud company"),
            PivaDisambiguationChoice("Amazon Rainforest & River", PivaEntityType.CITY_OR_REGION, "Amazon rainforest river South America geography", "Largest tropical rainforest and river basin")
        ),
        "georgia" to listOf(
            PivaDisambiguationChoice("Georgia (Country)", PivaEntityType.COUNTRY, "Georgia country Caucasus overview", "Sovereign country at crossroads of Europe & Asia"),
            PivaDisambiguationChoice("Georgia (U.S. State)", PivaEntityType.CITY_OR_REGION, "Georgia US state Atlanta overview", "Southeastern state of the United States")
        ),
        "jaguar" to listOf(
            PivaDisambiguationChoice("Jaguar (Animal)", PivaEntityType.SCIENTIFIC_CONCEPT, "jaguar big cat Panthera onca biology", "Large feline species native to the Americas"),
            PivaDisambiguationChoice("Jaguar Cars (Automaker)", PivaEntityType.COMPANY, "Jaguar Land Rover cars company", "British luxury automotive marque")
        )
    )

    /**
     * Semantic concept dictionary for natural-language questions that do not explicitly name the concept
     * (e.g. "Why do prices increase over time?" -> "inflation").
     */
    private val SEMANTIC_CONCEPT_MAP: List<Pair<Regex, Triple<String, String, List<String>>>> = listOf(
        Regex("""\b(why\s+do\s+prices\s+(increase|rise|go\s+up)|prices\s+rising\s+over\s+time|cost\s+of\s+living\s+increase|money\s+loses\s+value)\b""") to
            Triple("Inflation", "economics_macroeconomics", listOf("inflation economics causes", "consumer price index CPI", "purchasing power monetary policy")),
        Regex("""\b(how\s+do\s+plants\s+make\s+food|plants\s+turn\s+sunlight\s+into\s+energy)\b""") to
            Triple("Photosynthesis", "biology_botany", listOf("photosynthesis process chlorophyll", "light dependent reactions Calvin cycle")),
        Regex("""\b(why\s+is\s+the\s+sky\s+blue|blue\s+color\s+of\s+the\s+sky)\b""") to
            Triple("Rayleigh Scattering", "physics_optics", listOf("Rayleigh scattering atmosphere sunlight", "why is the sky blue physics")),
        Regex("""\b(why\s+do\s+objects\s+fall|force\s+that\s+pulls\s+objects\s+down|what\s+keeps\s+planets\s+in\s+orbit)\b""") to
            Triple("Gravity", "physics_astronomy", listOf("gravity Newton general relativity", "gravitational force orbital mechanics")),
        Regex("""\b(how\s+does\s+the\s+internet\s+work|how\s+data\s+travels\s+across\s+the\s+web)\b""") to
            Triple("Internet Architecture (TCP/IP & DNS)", "computer_networking", listOf("TCP IP DNS routing internet architecture", "HTTP HTTPS packet switching")),
        Regex("""\b(why\s+do\s+we\s+have\s+seasons|earth\s+tilt\s+summer\s+winter)\b""") to
            Triple("Axial Tilt & Seasons", "earth_science", listOf("Earth axial tilt seasons solstice equinox")),
        Regex("""\b(how\s+do\s+vaccines\s+work|how\s+immunity\s+protects\s+body)\b""") to
            Triple("Vaccination & Immune Response", "health_immunology", listOf("how vaccines work antibodies immune system")),
        Regex("""\b(why\s+do\s+earthquakes\s+happen|ground\s+shaking\s+plates)\b""") to
            Triple("Plate Tectonics & Earthquakes", "geology_seismology", listOf("plate tectonics faults seismic waves earthquakes")),
        Regex("""\b(how\s+does\s+compound\s+interest\s+work|money\s+grows\s+exponentially\s+interest)\b""") to
            Triple("Compound Interest", "finance_investing", listOf("compound interest formula investing growth")),
        Regex("""\b(why\s+is\s+the\s+earth\s+(warming|getting\s+hotter)|greenhouse\s+effect|global\s+warming\s+causes|climate\s+change\s+causes)\b""") to
            Triple("Climate Change & Greenhouse Effect", "climate_science", listOf("greenhouse gases carbon dioxide warming", "climate change IPCC global temperatures")),
        Regex("""\b(how\s+do\s+(llms|large\s+language\s+models|ai\s+models|neural\s+networks|chatgpt)\s+work|transformer\s+architecture\s+explained)\b""") to
            Triple("Large Language Models & Neural Networks", "artificial_intelligence", listOf("transformer attention mechanism neural network", "LLM training tokens inference")),
        Regex("""\b(how\s+does\s+blockchain\s+work|decentralized\s+ledger\s+cryptography)\b""") to
            Triple("Blockchain & Distributed Ledgers", "computer_science_crypto", listOf("blockchain consensus proof of work stake", "cryptographic hash distributed ledger")),
        Regex("""\b(how\s+do\s+black\s+holes\s+form|nothing\s+escapes\s+black\s+hole|event\s+horizon\s+singularity)\b""") to
            Triple("Black Holes & Event Horizon", "astrophysics", listOf("black hole event horizon stellar collapse", "Hawking radiation general relativity")),
        Regex("""\b(how\s+does\s+dna\s+work|genetic\s+code\s+heredity|genes\s+and\s+chromosomes)\b""") to
            Triple("DNA & Genetics", "molecular_biology", listOf("DNA double helix genes proteins transcription", "heredity chromosomes genome")),
        Regex("""\b(how\s+do\s+quantum\s+computers\s+work|qubits\s+superposition\s+entanglement)\b""") to
            Triple("Quantum Computing", "quantum_physics", listOf("quantum computing qubits superposition entanglement", "quantum gates algorithms")),
        Regex("""\b(how\s+do\s+solar\s+panels\s+work|photovoltaic\s+effect|sunlight\s+to\s+electricity)\b""") to
            Triple("Solar Photovoltaic Energy", "renewable_energy", listOf("photovoltaic cells silicon solar power", "renewable energy electricity generation")),
        Regex("""\b(why\s+do\s+we\s+sleep|circadian\s+rhythm|rem\s+sleep\s+stages)\b""") to
            Triple("Sleep Science & Circadian Rhythm", "neuroscience_health", listOf("circadian rhythm melatonin REM deep sleep", "memory consolidation brain rest")),
        Regex("""\b(what\s+is\s+gdp|gross\s+domestic\s+product\s+explained|how\s+economies\s+are\s+measured)\b""") to
            Triple("Gross Domestic Product (GDP)", "economics_macroeconomics", listOf("GDP nominal real per capita", "economic output national accounts")),
        Regex("""\b(how\s+does\s+supply\s+and\s+demand\s+work|market\s+equilibrium\s+price)\b""") to
            Triple("Supply and Demand", "economics_microeconomics", listOf("law of supply and demand equilibrium", "price elasticity market clearing")),
        Regex("""\b(how\s+does\s+evolution\s+work|natural\s+selection\s+darwin)\b""") to
            Triple("Evolution & Natural Selection", "evolutionary_biology", listOf("Darwin natural selection adaptation speciation", "genetic mutation evolutionary biology")),
        Regex("""\b(what\s+causes\s+recessions|economic\s+recession\s+vs\s+depression)\b""") to
            Triple("Economic Recessions & Business Cycles", "economics_macroeconomics", listOf("recession GDP contraction unemployment", "monetary fiscal policy business cycle")),
        Regex("""\b(how\s+does\s+mri\s+work|magnetic\s+resonance\s+imaging)\b""") to
            Triple("Magnetic Resonance Imaging (MRI)", "medical_physics", listOf("MRI magnetic fields radio waves protons", "medical diagnostic imaging"))
    )

    /**
     * Deterministic high-precision typo & misspelling corrections for frequent user queries
     * (e.g. "indis" -> "India", "pytohn" -> "python", "artifical inteligence" -> "artificial intelligence").
     */
    private val COMMON_QUERY_TYPOS: Map<String, String> = mapOf(
        "indis" to "India",
        "indai" to "India",
        "inida" to "India",
        "idnia" to "India",
        "nepla" to "Nepal",
        "neapl" to "Nepal",
        "japna" to "Japan",
        "jpan" to "Japan",
        "chian" to "China",
        "chnia" to "China",
        "amercia" to "America",
        "amrica" to "America",
        "pakistna" to "Pakistan",
        "bangladehs" to "Bangladesh",
        "austrlia" to "Australia",
        "austraila" to "Australia",
        "gremany" to "Germany",
        "gemany" to "Germany",
        "farnce" to "France",
        "singaproe" to "Singapore",
        "kathmndu" to "Kathmandu",
        "kathmadnu" to "Kathmandu",
        "wether" to "weather",
        "wheather" to "weather",
        "waether" to "weather",
        "popualtion" to "population",
        "populaton" to "population",
        "popultion" to "population",
        "histroy" to "history",
        "histry" to "history",
        "hsitory" to "history",
        "diffrence" to "difference",
        "diference" to "difference",
        "differance" to "difference",
        "comparision" to "comparison",
        "comparsion" to "comparison",
        "explian" to "explain",
        "exaplain" to "explain",
        "summery" to "summary",
        "sumary" to "summary",
        "artifical" to "artificial",
        "artficial" to "artificial",
        "inteligence" to "intelligence",
        "intelligance" to "intelligence",
        "intellegence" to "intelligence",
        "pytohn" to "Python",
        "pyhton" to "Python",
        "pythom" to "Python",
        "kotiln" to "Kotlin",
        "kotin" to "Kotlin",
        "javasript" to "JavaScript",
        "javascirpt" to "JavaScript",
        "typscript" to "TypeScript",
        "qunatum" to "quantum",
        "quantm" to "quantum",
        "tecnology" to "technology",
        "techonology" to "technology",
        "technolgy" to "technology",
        "goverment" to "government",
        "govenment" to "government",
        "governmnet" to "government",
        "ecnomy" to "economy",
        "econmy" to "economy",
        "finacial" to "financial",
        "fianancial" to "financial",
        "micosoft" to "Microsoft",
        "microsft" to "Microsoft",
        "gogle" to "Google",
        "googel" to "Google",
        "nvida" to "NVIDIA",
        "nvdia" to "NVIDIA",
        "openal" to "OpenAI",
        "telsa" to "Tesla",
        "samsug" to "Samsung",
        "amzon" to "Amazon",
        "progrmming" to "programming",
        "programing" to "programming",
        "algoritm" to "algorithm",
        "algorithim" to "algorithm",
        "machien" to "machine",
        "lerning" to "learning",
        "blochchain" to "blockchain",
        "blockchian" to "blockchain",
        "cryptocurency" to "cryptocurrency",
        "photosyntesis" to "photosynthesis",
        "vacine" to "vaccine",
        "vaccin" to "vaccine",
        "enviroment" to "environment",
        "univeristy" to "university",
        "langauge" to "language",
        "curreny" to "currency",
        "presidnet" to "president",
        "miniser" to "minister",
        "statisitcs" to "statistics",
        "statstics" to "statistics",
        "geogrphy" to "geography",
        "scinece" to "science",
        "sceince" to "science",
        "medicne" to "medicine",
        "busines" to "business",
        "bussiness" to "business",
        "educaton" to "education",
        "turism" to "tourism",
        "torism" to "tourism"
    )

    private val ENTITY_SPELL_LEXICON: Map<String, String> by lazy {
        buildMap {
            KNOWN_COUNTRIES.values.forEach { entry ->
                val low = entry.canonicalName.lowercase(Locale.US)
                if (!low.contains(' ') && low.length >= 6) put(low, entry.canonicalName)
            }
            KNOWN_COMPANIES.forEach { (key, pair) ->
                if (!key.contains(' ') && key.length >= 6) put(key, pair.first)
            }
            KNOWN_TECH_ENTITIES.forEach { tech ->
                if (!tech.contains(' ') && tech.length >= 6) {
                    put(tech, tech.replaceFirstChar { it.uppercase() })
                }
            }
            KNOWN_CITIES.forEach { city ->
                if (!city.contains(' ') && city.length >= 6) {
                    put(city, city.replaceFirstChar { it.uppercase() })
                }
            }
        }
    }

    private fun damerauLevenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        val m = a.length
        val n = b.length
        if (kotlin.math.abs(m - n) > 1) return 2
        val d = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) d[i][0] = i
        for (j in 0..n) d[0][j] = j
        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = minOf(best, d[i - 2][j - 2] + 1)
                }
                d[i][j] = best
            }
        }
        return d[m][n]
    }

    /**
     * Corrects obvious spelling mistakes and entity typos without corrupting valid domain words.
     */
    fun correctQueryTypos(rawNormalized: String): Pair<String, Boolean> {
        val parts = rawNormalized.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return rawNormalized to false
        var changed = false
        val fixed = parts.map { token ->
            val leading = token.takeWhile { !it.isLetterOrDigit() }
            val trailing = token.takeLastWhile { !it.isLetterOrDigit() }
            val core = token.removePrefix(leading).removeSuffix(trailing)
            val low = core.lowercase(Locale.US)
            if (low.length < 4 || low.any { it.isDigit() } || low.contains('.')) {
                token
            } else {
                val direct = COMMON_QUERY_TYPOS[low]
                if (direct != null) {
                    changed = true
                    "$leading$direct$trailing"
                } else if (low.length >= 6 &&
                    low !in KNOWN_COUNTRIES &&
                    low !in KNOWN_COMPANIES &&
                    low !in KNOWN_TECH_ENTITIES &&
                    low !in KNOWN_CITIES &&
                    low !in AMBIGUOUS_ENTITIES
                ) {
                    val fuzzy = ENTITY_SPELL_LEXICON.entries.firstOrNull { (key, _) ->
                        key.first() == low.first() &&
                            kotlin.math.abs(key.length - low.length) <= 1 &&
                            damerauLevenshteinDistance(low, key) == 1
                    }?.value
                    if (fuzzy != null) {
                        changed = true
                        "$leading$fuzzy$trailing"
                    } else {
                        token
                    }
                } else {
                    token
                }
            }
        }
        return fixed.joinToString(" ") to changed
    }

    private fun detectQuestionFocus(
        lower: String,
        primaryIntent: PivaSearchIntention,
        hasComparativeCue: Boolean,
        hasProsConsCue: Boolean
    ): PivaQuestionFocus = when {
        hasProsConsCue -> PivaQuestionFocus.PROS_AND_CONS
        hasComparativeCue || primaryIntent == PivaSearchIntention.COMPARATIVE -> PivaQuestionFocus.COMPARE_VERSUS
        Regex("""^(who\s+(is|was|are|were|invented|founded|created|discovered|leads|won|wrote|directed|built)|founder\s+of|ceo\s+of|president\s+of|prime\s+minister\s+of)\b""").containsMatchIn(lower) ||
            primaryIntent == PivaSearchIntention.PERSON_PROFILE -> PivaQuestionFocus.WHO
        Regex("""^(how\s+(many|much|old|tall|high|long|far|big|large|fast|heavy)|what\s+is\s+the\s+(population|gdp|area|height|distance|price|cost|salary|rate|number|size|age))\b""").containsMatchIn(lower) ||
            primaryIntent == PivaSearchIntention.STATISTICAL -> PivaQuestionFocus.HOW_MANY_METRIC
        Regex("""^(when\s+(did|was|were|is|will)|what\s+year|timeline\s+of|history\s+of)\b""").containsMatchIn(lower) ||
            primaryIntent == PivaSearchIntention.HISTORICAL -> PivaQuestionFocus.WHEN_TIMELINE
        Regex("""^(where\s+(is|are|was|were|can|do)|location\s+of|capital\s+of)\b""").containsMatchIn(lower) -> PivaQuestionFocus.WHERE_LOCATION
        Regex("""^(why\s+(is|are|do|does|did|was|were|can|should)|what\s+causes|reasons?\s+(for|why)|cause\s+of)\b""").containsMatchIn(lower) -> PivaQuestionFocus.WHY_CAUSE
        Regex("""^(how\s+(to|do\s+i|can\s+i|does|do)|steps?\s+to|guide\s+to|tutorial\s+(on|for))\b""").containsMatchIn(lower) ||
            primaryIntent == PivaSearchIntention.TECHNICAL -> PivaQuestionFocus.HOW_PROCESS
        Regex("""\b(best\s+|top\s+\d+|recommended|which\s+.+\s+is\s+better|should\s+i\s+(buy|use|choose|learn))\b""").containsMatchIn(lower) -> PivaQuestionFocus.BEST_RECOMMENDATION
        Regex("""^(what\s+(is|are|does|means?)|define\s+|definition\s+of|meaning\s+of|explain\s+)\b""").containsMatchIn(lower) -> PivaQuestionFocus.WHAT_DEFINITION
        else -> PivaQuestionFocus.GENERAL_OVERVIEW
    }

    private fun extractComparedEntities(workingQuery: String): List<String> {
        val cleaned = workingQuery.trim()
        val vsMatch = Regex("""(?i)^(?:compare\s+)?(.+?)\s+(?:vs\.?|versus)\s+(.+?)(?:\?|$)""").find(cleaned)
        if (vsMatch != null) {
            return listOf(vsMatch.groupValues[1].trim(), vsMatch.groupValues[2].trim())
                .map { it.replace(Regex("""(?i)^(what\s+is\s+better\s+|which\s+is\s+better\s+)"""), "").trim() }
                .filter { it.length in 2..42 }
        }
        val diffMatch = Regex("""(?i)(?:difference(?:s)?\s+between|compare|comparison\s+(?:of|between))\s+(.+?)\s+and\s+(.+?)(?:\?|$)""").find(cleaned)
        if (diffMatch != null) {
            return listOf(diffMatch.groupValues[1].trim(), diffMatch.groupValues[2].trim())
                .filter { it.length in 2..42 }
        }
        return emptyList()
    }

    // Precomputed SetFit/fastText-style semantic intent prototypes (128-dim hashed n-gram vectors)
    private val INTENT_PROTOTYPES: Map<PivaSearchIntention, FloatArray> by lazy {
        mapOf(
            PivaSearchIntention.LATEST_NEWS to PivaHybridLinkRanker.embedText128("latest news breaking headlines today update current events live report"),
            PivaSearchIntention.FINANCIAL to PivaHybridLinkRanker.embedText128("financial results quarterly earnings revenue stock price market cap eps sec filing dividend balance sheet"),
            PivaSearchIntention.STATISTICAL to PivaHybridLinkRanker.embedText128("population statistics census data gdp growth rate percentage demographics world bank dataset"),
            PivaSearchIntention.HISTORICAL to PivaHybridLinkRanker.embedText128("history timeline ancient empire independence civilization historical events dynasty century"),
            PivaSearchIntention.EDUCATIONAL to PivaHybridLinkRanker.embedText128("how does work explain why tutorial learn guide course introduction definition concept"),
            PivaSearchIntention.TECHNICAL to PivaHybridLinkRanker.embedText128("programming code syntax documentation api sdk compiler algorithm error stackoverflow github"),
            PivaSearchIntention.SOCIAL_MEDIA to PivaHybridLinkRanker.embedText128("reddit posts discussions comments thread mastodon bluesky twitter x community opinions"),
            PivaSearchIntention.IMAGE_SEARCH to PivaHybridLinkRanker.embedText128("images photos pictures wallpaper gallery hd photography visual"),
            PivaSearchIntention.VIDEO_SEARCH to PivaHybridLinkRanker.embedText128("videos youtube watch trailer documentary clip tutorial reel"),
            PivaSearchIntention.COMPARATIVE to PivaHybridLinkRanker.embedText128("vs versus compare comparison difference between pros cons better than"),
            PivaSearchIntention.LOCAL_DISCOVERY to PivaHybridLinkRanker.embedText128("tourism travel guide places to visit things to do hotels flights itinerary near me"),
            PivaSearchIntention.ACADEMIC_RESEARCH to PivaHybridLinkRanker.embedText128("research paper study peer reviewed journal arxiv pubmed methodology citation thesis"),
            PivaSearchIntention.TRANSACTIONAL to PivaHybridLinkRanker.embedText128("buy price deal discount shop order review specs best product")
        )
    }

    private val EXPLICIT_NEWS_CUES = listOf(
        "latest news", "breaking news", "news today", "current events", "headlines",
        "latest update", "latest updates", "news", "breaking", "today's news",
        "live score", "match today", "cricket today", "score today", "today"
    )

    private val EXPLICIT_FRESH_DATA_CUES = listOf(
        "latest", "today", "current", "live", "now", "2026", "2025", "this week",
        "this month", "recent", "updated", "real-time", "realtime", "q1", "q2", "q3", "q4",
        "quarterly", "earnings", "financial results", "stock price", "weather", "forecast"
    )

    private val SOCIAL_CUES = listOf(
        "reddit", "subreddit", "r/", "discussions", "discussion", "forum", "mastodon",
        "bluesky", "twitter", "tweets", "x posts", "social media", "public posts",
        "hacker news", "quora", "community opinion", "threads"
    )

    private val FINANCIAL_CUES = listOf(
        "financial results", "earnings", "revenue", "stock", "share price", "market cap",
        "balance sheet", "income statement", "cash flow", "sec filing", "10-k", "10-q",
        "dividend", "valuation", "pe ratio", "eps", "nasdaq", "nyse", "sensex", "nifty",
        "nepse", "gdp", "inflation", "interest rate", "forex", "exchange rate", "economy",
        "economic", "fiscal", "monetary", "imf", "world bank", "crypto", "bitcoin"
    )

    private val STATISTICAL_CUES = listOf(
        "population", "demographics", "census", "gdp", "statistics", "stats", "data",
        "growth rate", "percentage", "literacy rate", "life expectancy", "area", "ranking",
        "per capita", "birth rate", "unemployment rate", "inflation rate", "metrics", "figures"
    )

    private val HISTORICAL_CUES = listOf(
        "history", "historical", "timeline", "ancient", "empire", "dynasty", "independence",
        "world war", "revolution", "civilization", "origin of", "founded", "century", "colonial"
    )

    private val IMAGE_CUES = listOf("images", "image", "photos", "photo", "pictures", "picture", "wallpaper", "wallpapers", "gallery", "hd pics")
    private val VIDEO_CUES = listOf("videos", "video", "youtube", "watch", "trailer", "documentary", "clip", "clips", "reels")
    private val ACADEMIC_CUES = listOf("paper", "papers", "study", "journal", "arxiv", "pubmed", "doi", "research", "peer reviewed", "thesis", "citation")
    private val TRAVEL_CUES = listOf("tourism", "travel", "places to visit", "things to do", "itinerary", "hotels", "best time to visit", "tourist", "attractions")
    private val GOV_CUES = listOf("government", "parliament", "constitution", "prime minister", "president", "ministry", "embassy", "visa", "passport", "policy", "cabinet")

    fun detectLanguageCode(query: String): String {
        for (ch in query) {
            val code = ch.code
            when {
                code in 0x0900..0x097F -> return "hi/ne" // Devanagari (Hindi / Nepali)
                code in 0x0600..0x06FF -> return "ar"
                code in 0x4E00..0x9FFF -> return "zh"
                code in 0x3040..0x30FF -> return "ja"
                code in 0xAC00..0xD7AF -> return "ko"
                code in 0x0400..0x04FF -> return "ru"
            }
        }
        val lower = query.lowercase(Locale.US)
        return when {
            Regex("""\b(que\s+es|como|noticias|historia\s+de|poblacion)\b""").containsMatchIn(lower) -> "es"
            Regex("""\b(qu'est|comment|histoire\s+de|actualites)\b""").containsMatchIn(lower) -> "fr"
            Regex("""\b(was\s+ist|geschichte|nachrichten|bevoelkerung)\b""").containsMatchIn(lower) -> "de"
            else -> "en"
        }
    }

    /**
     * Produces a complete structured query understanding analysis with zero network blocking.
     */
    fun understandQuery(rawQuery: String): PivaQueryUnderstandingResult {
        val original = rawQuery.trim()
        if (original.isBlank()) {
            return defaultEmptyUnderstanding()
        }
        val cacheKey = original.lowercase(Locale.US)
        understandingCache[cacheKey]?.let { return it }

        val rawNormalized = original.replace(Regex("\\s+"), " ").trim()
        val (correctedQuery, wasSpellCorrected) = correctQueryTypos(rawNormalized)
        val normalized = correctedQuery
        val lower = normalized.lowercase(Locale.US)
        val coreSubject = Bm25RankingEngine.extractCoreSubject(normalized).ifBlank { normalized }
        val coreLower = coreSubject.lowercase(Locale.US)
        val tokens = lower.split(Regex("[^a-z0-9']+")).filter { it.isNotBlank() }
        val language = detectLanguageCode(normalized)

        // 1. Semantic Concept Mapping (e.g., "Why do prices increase over time?" -> Inflation)
        val matchedConcept = SEMANTIC_CONCEPT_MAP.firstOrNull { (regex, _) -> regex.containsMatchIn(lower) }?.second

        // 2. Entity Recognition & Ambiguity Detection (GLiNER/spaCy style)
        val (entity, ambiguityDetected, disambiguationChoices) = recognizeEntityAndAmbiguity(
            normalized = normalized,
            lower = lower,
            coreSubject = coreSubject,
            coreLower = coreLower,
            tokens = tokens,
            matchedConcept = matchedConcept
        )

        // 3. Multi-Label Intent Classification Ensemble (Rules + fastText/SetFit Prototype Similarity)
        val intentScores = LinkedHashMap<PivaSearchIntention, Double>()
        fun boost(intent: PivaSearchIntention, delta: Double) {
            intentScores[intent] = ((intentScores[intent] ?: 0.0) + delta).coerceIn(0.0, 0.99)
        }

        val hasExplicitNews = EXPLICIT_NEWS_CUES.any { cue ->
            if (cue.contains(' ')) lower.contains(cue) else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(lower)
        }
        val hasSocialCue = SOCIAL_CUES.any { cue ->
            if (cue.contains(' ') || cue.endsWith('/')) lower.contains(cue) else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(lower)
        }
        val hasFinancialCue = FINANCIAL_CUES.any { cue ->
            if (cue.contains(' ')) lower.contains(cue) else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(lower)
        }
        val hasStatisticalCue = STATISTICAL_CUES.any { cue ->
            if (cue.contains(' ')) lower.contains(cue) else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(lower)
        }
        val hasHistoricalCue = HISTORICAL_CUES.any { cue ->
            if (cue.contains(' ')) lower.contains(cue) else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(lower)
        }
        val hasImageCue = IMAGE_CUES.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
        val hasVideoCue = VIDEO_CUES.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
        val hasProsConsCue = lower.contains("pros and cons") || lower.contains("pros & cons") ||
            lower.contains("advantages and disadvantages") || lower.contains("benefits and drawbacks") ||
            lower.contains("benefits and risks")
        val hasComparativeCue = lower.contains(" vs ") || lower.contains(" vs. ") || lower.contains(" versus ") ||
            lower.contains("compare ") || lower.contains("comparison ") || lower.contains("difference between") ||
            lower.contains("differences between") || hasProsConsCue
        val hasAcademicCue = ACADEMIC_CUES.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
        val hasTravelCue = TRAVEL_CUES.any { lower.contains(it) }
        val hasGovCue = GOV_CUES.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }
        val hasEducationalCue = lower.startsWith("why ") || lower.startsWith("how ") ||
            lower.startsWith("what is ") || lower.startsWith("explain ") ||
            lower.contains("tutorial") || lower.contains("guide") || lower.contains("definition") ||
            matchedConcept != null
        val hasTechCue = entity.type == PivaEntityType.TECHNOLOGY ||
            tokens.any { it in setOf("programming", "code", "coding", "sdk", "api", "tutorial", "framework", "library", "compiler", "database") }
        val hasLiveSportOrWeather = lower.contains("weather") || lower.contains("forecast") ||
            ((lower.contains("cricket") || lower.contains("football") || lower.contains("match") || lower.contains("score")) &&
                (lower.contains("today") || lower.contains("live") || lower.contains("latest")))
        val hasNavigationalCue = lower.contains("official website") || lower.contains("login") ||
            lower.contains("homepage") || Regex("""\b[a-z0-9-]+\.(com|org|gov|edu|io|net)\b""").containsMatchIn(lower)

        // Apply deterministic high-precision signals
        if (hasSocialCue) boost(PivaSearchIntention.SOCIAL_MEDIA, 0.94)
        if (hasImageCue) boost(PivaSearchIntention.IMAGE_SEARCH, 0.94)
        if (hasVideoCue) boost(PivaSearchIntention.VIDEO_SEARCH, 0.94)
        if (hasComparativeCue) boost(PivaSearchIntention.COMPARATIVE, 0.92)
        if (hasLiveSportOrWeather) boost(PivaSearchIntention.REAL_TIME_LIVE, 0.93)
        if (hasExplicitNews) boost(PivaSearchIntention.LATEST_NEWS, if (hasLiveSportOrWeather) 0.84 else 0.95)
        if (hasFinancialCue) boost(PivaSearchIntention.FINANCIAL, if (lower.contains("financial") || lower.contains("earnings") || lower.contains("stock")) 0.93 else 0.80)
        if (hasStatisticalCue) boost(PivaSearchIntention.STATISTICAL, 0.88)
        if (hasHistoricalCue) boost(PivaSearchIntention.HISTORICAL, 0.86)
        if (hasAcademicCue) boost(PivaSearchIntention.ACADEMIC_RESEARCH, 0.85)
        if (hasTravelCue) boost(PivaSearchIntention.LOCAL_DISCOVERY, 0.86)
        if (hasTechCue) boost(PivaSearchIntention.TECHNICAL, 0.84)
        if (hasEducationalCue) boost(PivaSearchIntention.EDUCATIONAL, if (matchedConcept != null) 0.92 else 0.82)
        if (hasNavigationalCue) boost(PivaSearchIntention.NAVIGATIONAL, 0.88)

        // Broad entity overview rules: when user types "India", "Nepal", "NVIDIA", etc. without explicit news/social/media modifiers
        val isBareOrBroadEntity = tokens.size <= 3 && !hasExplicitNews && !hasSocialCue && !hasImageCue &&
            !hasVideoCue && !hasComparativeCue && !hasFinancialCue && !hasStatisticalCue && !hasHistoricalCue && !hasTravelCue
        when (entity.type) {
            PivaEntityType.COUNTRY -> {
                if (isBareOrBroadEntity || hasGovCue) {
                    boost(PivaSearchIntention.COUNTRY_OVERVIEW, 0.96)
                    boost(PivaSearchIntention.GENERAL_INFORMATIONAL, 0.88)
                } else {
                    boost(PivaSearchIntention.GENERAL_INFORMATIONAL, 0.55)
                }
            }
            PivaEntityType.CITY_OR_REGION -> {
                if (isBareOrBroadEntity) {
                    boost(PivaSearchIntention.CITY_OVERVIEW, 0.93)
                    boost(PivaSearchIntention.GENERAL_INFORMATIONAL, 0.84)
                }
            }
            PivaEntityType.COMPANY -> {
                if (isBareOrBroadEntity) {
                    boost(PivaSearchIntention.COMPANY_OVERVIEW, 0.93)
                    boost(PivaSearchIntention.GENERAL_INFORMATIONAL, 0.82)
                }
            }
            PivaEntityType.PERSON -> {
                if (isBareOrBroadEntity) {
                    boost(PivaSearchIntention.PERSON_PROFILE, 0.92)
                }
            }
            else -> {
                if (intentScores.isEmpty()) {
                    boost(PivaSearchIntention.GENERAL_INFORMATIONAL, 0.86)
                }
            }
        }

        // Lightweight SetFit/fastText-style semantic prototype similarity blend (only adds nuance, never overrides explicit rules)
        val qVec = PivaHybridLinkRanker.embedText128(lower)
        for ((protoIntent, protoVec) in INTENT_PROTOTYPES) {
            val sim = PivaHybridLinkRanker.cosineSimilarity(qVec, protoVec)
            if (sim >= 0.34) {
                val protoBoost = ((sim - 0.30) * 0.45).coerceIn(0.0, 0.28)
                // Critical guard: never let weak lexical similarity turn a bare country/company query into NEWS or SOCIAL
                val isBlockedOnBareEntity = isBareOrBroadEntity &&
                    (protoIntent == PivaSearchIntention.LATEST_NEWS || protoIntent == PivaSearchIntention.SOCIAL_MEDIA)
                if (!isBlockedOnBareEntity) {
                    boost(protoIntent, protoBoost)
                }
            }
        }

        val sortedIntents = intentScores.entries
            .sortedByDescending { it.value }
            .map { PivaIntentPrediction(it.key, ((it.value * 100).toInt() / 100.0)) }
            .ifEmpty { listOf(PivaIntentPrediction(PivaSearchIntention.GENERAL_INFORMATIONAL, 0.82)) }

        val primaryIntent = sortedIntents.first().intention
        val secondaryIntents = sortedIntents.drop(1)
            .filter { it.confidence >= 0.55 }
            .map { it.intention }
            .take(3)

        // 4. Temporal / Freshness Detection (CRITICAL: "India" -> freshnessRequired = false, priority = LOW!)
        val matchedFreshCue = EXPLICIT_FRESH_DATA_CUES.firstOrNull { cue ->
            if (cue.contains(' ')) lower.contains(cue) else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(lower)
        }
        val freshnessRequired = primaryIntent == PivaSearchIntention.LATEST_NEWS ||
            primaryIntent == PivaSearchIntention.REAL_TIME_LIVE ||
            matchedFreshCue != null ||
            (primaryIntent == PivaSearchIntention.FINANCIAL && (lower.contains("stock") || lower.contains("results") || lower.contains("earnings") || lower.contains("price")))
        val freshnessPriority = when {
            primaryIntent == PivaSearchIntention.LATEST_NEWS || primaryIntent == PivaSearchIntention.REAL_TIME_LIVE -> PivaFreshnessPriority.HIGH
            matchedFreshCue != null -> PivaFreshnessPriority.HIGH
            primaryIntent == PivaSearchIntention.FINANCIAL || primaryIntent == PivaSearchIntention.STATISTICAL -> PivaFreshnessPriority.MEDIUM
            else -> PivaFreshnessPriority.LOW
        }
        val temporalReq = PivaTemporalRequirements(
            freshnessRequired = freshnessRequired,
            priority = freshnessPriority,
            explicitTimeCue = matchedFreshCue
        )

        // 5. Expected Content Type & Strict Primary Result Content Filters
        val expectedContentType = when (primaryIntent) {
            PivaSearchIntention.LATEST_NEWS, PivaSearchIntention.REAL_TIME_LIVE -> PivaExpectedContentType.NEWS_FEED
            PivaSearchIntention.FINANCIAL -> PivaExpectedContentType.FINANCIAL_DATA
            PivaSearchIntention.STATISTICAL -> PivaExpectedContentType.STATISTICAL_DATASET
            PivaSearchIntention.IMAGE_SEARCH -> PivaExpectedContentType.MEDIA_IMAGES
            PivaSearchIntention.VIDEO_SEARCH -> PivaExpectedContentType.MEDIA_VIDEOS
            PivaSearchIntention.SOCIAL_MEDIA -> PivaExpectedContentType.SOCIAL_DISCUSSIONS
            PivaSearchIntention.ACADEMIC_RESEARCH -> PivaExpectedContentType.ACADEMIC_PAPERS
            PivaSearchIntention.TECHNICAL -> PivaExpectedContentType.TECHNICAL_DOCS
            PivaSearchIntention.COMPARATIVE -> PivaExpectedContentType.COMPARISON_MATRIX
            PivaSearchIntention.LOCAL_DISCOVERY -> PivaExpectedContentType.LOCAL_TRAVEL
            PivaSearchIntention.NAVIGATIONAL -> PivaExpectedContentType.NAVIGATIONAL_PORTAL
            else -> PivaExpectedContentType.REFERENCE_OVERVIEW
        }

        val preferNewsInPrimary = primaryIntent == PivaSearchIntention.LATEST_NEWS ||
            primaryIntent == PivaSearchIntention.REAL_TIME_LIVE
        val preferSocialInPrimary = primaryIntent == PivaSearchIntention.SOCIAL_MEDIA
        val preferStats = primaryIntent == PivaSearchIntention.STATISTICAL ||
            primaryIntent == PivaSearchIntention.FINANCIAL ||
            primaryIntent == PivaSearchIntention.COUNTRY_OVERVIEW

        val includeCats = buildList {
            when {
                preferNewsInPrimary -> {
                    add("news")
                    add("live_reports")
                    add("official_statements")
                }
                preferSocialInPrimary -> {
                    add("social_posts")
                    add("public_discussions")
                    add("community_forums")
                }
                primaryIntent == PivaSearchIntention.FINANCIAL -> {
                    add("financial_filings")
                    add("official_disclosures")
                    add("economic_datasets")
                    add("market_analysis")
                }
                primaryIntent == PivaSearchIntention.STATISTICAL -> {
                    add("official_statistics")
                    add("world_bank_un_imf")
                    add("reference")
                }
                else -> {
                    add("reference")
                    add("official_source")
                    if (preferStats) add("statistics")
                    add("educational")
                }
            }
        }
        val excludeFromPrimary = buildList {
            if (!preferNewsInPrimary && !freshnessRequired) add("irrelevant_news")
            if (!preferSocialInPrimary) add("unrelated_social_posts")
            if (primaryIntent == PivaSearchIntention.LATEST_NEWS) add("stale_encyclopedia_only")
        }

        val contentFilters = PivaContentFilterProfile(
            preferReferencePages = !preferNewsInPrimary && !preferSocialInPrimary,
            preferOfficialSources = !preferSocialInPrimary,
            preferStatistics = preferStats,
            preferNewsInPrimary = preferNewsInPrimary,
            preferSocialInPrimary = preferSocialInPrimary,
            includeCategories = includeCats,
            excludeFromPrimaryResults = excludeFromPrimary
        )

        // 6. Main Topic, Subtopics & Intent-Preserving Query Expansions
        val mainTopic = when {
            matchedConcept != null -> matchedConcept.second
            primaryIntent == PivaSearchIntention.COUNTRY_OVERVIEW -> "country_overview"
            primaryIntent == PivaSearchIntention.CITY_OVERVIEW -> "city_overview"
            primaryIntent == PivaSearchIntention.COMPANY_OVERVIEW -> "company_overview"
            primaryIntent == PivaSearchIntention.LATEST_NEWS -> "current_news"
            primaryIntent == PivaSearchIntention.FINANCIAL -> "finance_and_economy"
            primaryIntent == PivaSearchIntention.STATISTICAL -> "demographics_and_statistics"
            primaryIntent == PivaSearchIntention.HISTORICAL -> "history"
            primaryIntent == PivaSearchIntention.COMPARATIVE -> "comparative_analysis"
            primaryIntent == PivaSearchIntention.SOCIAL_MEDIA -> "social_discussions"
            primaryIntent == PivaSearchIntention.TECHNICAL -> "software_and_technology"
            else -> coreLower.replace(" ", "_").take(36)
        }

        val subtopics = buildRelevantSubtopics(entity, primaryIntent, secondaryIntents, hasGovCue, matchedConcept)
        val semanticAliases = matchedConcept?.let { listOf(it.first) + it.third } ?: entity.aliases
        val expandedQueries = buildIntentPreservingExpansions(
            normalized = normalized,
            entity = entity,
            primaryIntent = primaryIntent,
            secondaryIntents = secondaryIntents,
            matchedConcept = matchedConcept,
            subtopics = subtopics
        )

        // 7. Intent-Specific Dynamic Ranking Weights
        val weights = rankingWeightsForIntent(primaryIntent, temporalReq)

        val confidence = (
            sortedIntents.first().confidence * (if (ambiguityDetected) 0.78 else 1.0)
            ).coerceIn(0.45, 0.98)

        val questionFocus = detectQuestionFocus(
            lower = lower,
            primaryIntent = primaryIntent,
            hasComparativeCue = hasComparativeCue,
            hasProsConsCue = hasProsConsCue
        )
        val comparedEntities = if (questionFocus == PivaQuestionFocus.COMPARE_VERSUS) {
            extractComparedEntities(normalized)
        } else {
            emptyList()
        }

        val result = PivaQueryUnderstandingResult(
            originalQuery = original,
            normalizedQuery = normalized,
            language = language,
            mainTopic = mainTopic,
            mainEntity = entity,
            primaryIntention = primaryIntent,
            secondaryIntentions = secondaryIntents,
            intentPredictions = sortedIntents.take(4),
            expectedInformationCategory = expectedContentType.label,
            temporalRequirements = temporalReq,
            contentType = expectedContentType,
            contentFilters = contentFilters,
            relevantSubtopics = subtopics,
            ambiguityDetected = ambiguityDetected,
            disambiguationChoices = disambiguationChoices,
            confidenceLevel = ((confidence * 100).toInt() / 100.0),
            expandedQueries = expandedQueries,
            semanticConceptAliases = semanticAliases.distinct(),
            rankingWeights = weights,
            searchMode = primaryIntent.wireName,
            correctedQuery = correctedQuery,
            wasSpellCorrected = wasSpellCorrected,
            questionFocus = questionFocus,
            comparedEntities = comparedEntities
        )

        if (understandingCache.size > 160) understandingCache.clear()
        understandingCache[cacheKey] = result
        return result
    }

    /**
     * Evaluates retrieval coverage to prevent unsupported answers when indexed sources are thin.
     */
    fun assessSourceCoverage(
        understanding: PivaQueryUnderstandingResult,
        websites: List<WebsiteSearchResult>,
        hasKnowledgeOverview: Boolean,
        crawledPagesCount: Int
    ): PivaCoverageAssessment {
        val relevant = websites.filter { it.score.queryCoveragePercent >= 40 || it.score.bm25Score > 0.5 }
        val distinctDomains = relevant.map { it.domain.lowercase(Locale.US).removePrefix("www.") }.distinct()
        val hasPrimaryAuth = hasKnowledgeOverview || relevant.any { site ->
            val d = site.domain.lowercase(Locale.US)
            d.contains("wikipedia.org") || d.contains("britannica.com") ||
                d.endsWith(".gov") || d.contains(".gov.") || d.endsWith(".edu") ||
                d.contains("worldbank.org") || d.contains("imf.org") || d.contains("who.int") ||
                d.contains("un.org") || site.tags.any { it.equals("Official Website", true) }
        }
        val insufficient = distinctDomains.size < 2 && !hasKnowledgeOverview
        val conf = when {
            distinctDomains.size >= 6 && hasPrimaryAuth -> 95
            distinctDomains.size >= 3 && hasPrimaryAuth -> 89
            distinctDomains.size >= 2 || hasKnowledgeOverview -> 82
            distinctDomains.size == 1 -> 62
            else -> 38
        }
        val notice = if (insufficient) {
            "Limited indexed sources are currently available for \"${understanding.normalizedQuery}\". Only verified findings from the available sources are shown below."
        } else {
            null
        }
        return PivaCoverageAssessment(
            relevantSourceCount = relevant.size.coerceAtLeast(if (hasKnowledgeOverview) 1 else 0),
            independentDomainCount = distinctDomains.size.coerceAtLeast(if (hasKnowledgeOverview) 1 else 0),
            hasPrimaryAuthority = hasPrimaryAuth,
            isInsufficient = insufficient,
            coverageConfidencePercent = conf,
            limitationNotice = notice
        )
    }

    private fun recognizeEntityAndAmbiguity(
        normalized: String,
        lower: String,
        coreSubject: String,
        coreLower: String,
        tokens: List<String>,
        matchedConcept: Triple<String, String, List<String>>?
    ): Triple<PivaRecognizedEntity, Boolean, List<PivaDisambiguationChoice>> {
        // 1. Check semantic concept first (e.g. "Why do prices increase over time?" -> Inflation)
        if (matchedConcept != null) {
            return Triple(
                PivaRecognizedEntity(
                    name = matchedConcept.first,
                    type = PivaEntityType.SCIENTIFIC_CONCEPT,
                    aliases = matchedConcept.third
                ),
                false,
                emptyList()
            )
        }

        // 2. Check ambiguous single-word/bare polysemous terms (Apple, Jordan, Mercury, Java, Python, Tesla, Amazon)
        val bareAmbiguous = AMBIGUOUS_ENTITIES[coreLower] ?: if (tokens.size == 1) AMBIGUOUS_ENTITIES[tokens.first()] else null
        if (bareAmbiguous != null && tokens.size <= 2 && !hasDisambiguatingContext(lower, coreLower)) {
            val topChoice = bareAmbiguous.first()
            return Triple(
                PivaRecognizedEntity(
                    name = coreSubject.replaceFirstChar { it.uppercase() },
                    type = topChoice.entityType,
                    aliases = bareAmbiguous.map { it.label }
                ),
                true,
                bareAmbiguous
            )
        }

        // 3. Check disambiguated polysemous entities with context (e.g. "Java programming", "Mercury element", "Python tutorial")
        if (lower.contains("java") && (lower.contains("programming") || lower.contains("code") || lower.contains("jvm") || lower.contains("tutorial"))) {
            return Triple(PivaRecognizedEntity("Java", PivaEntityType.TECHNOLOGY, "Q251", listOf("Java programming language", "JVM")), false, emptyList())
        }
        if (lower.contains("python") && (lower.contains("programming") || lower.contains("code") || lower.contains("tutorial") || lower.contains("pandas") || lower.contains("django"))) {
            return Triple(PivaRecognizedEntity("Python", PivaEntityType.TECHNOLOGY, "Q28865", listOf("Python programming language")), false, emptyList())
        }
        if (lower.contains("mercury") && (lower.contains("element") || lower.contains("chemical") || lower.contains("metal") || lower.contains("hg"))) {
            return Triple(PivaRecognizedEntity("Mercury (Element)", PivaEntityType.SCIENTIFIC_CONCEPT, "Q925", listOf("Hg", "quicksilver")), false, emptyList())
        }
        if (lower.contains("mercury") && (lower.contains("planet") || lower.contains("solar") || lower.contains("orbit"))) {
            return Triple(PivaRecognizedEntity("Mercury (Planet)", PivaEntityType.SCIENTIFIC_CONCEPT, "Q308", listOf("Planet Mercury")), false, emptyList())
        }

        // 4. Country match (exact or contained country entity such as "India", "India population", "India vs China")
        val exactCountry = KNOWN_COUNTRIES[coreLower] ?: KNOWN_COUNTRIES[lower]
        if (exactCountry != null) {
            return Triple(
                PivaRecognizedEntity(
                    name = exactCountry.canonicalName,
                    type = PivaEntityType.COUNTRY,
                    entityId = exactCountry.qid,
                    aliases = exactCountry.aliases,
                    countryIso2 = exactCountry.iso2,
                    officialDomainHint = exactCountry.officialGovDomain
                ),
                false,
                emptyList()
            )
        }
        // Prefix or contained country match (e.g. "India population latest data", "Latest India news")
        val containedCountry = KNOWN_COUNTRIES.entries
            .sortedByDescending { it.key.length }
            .firstOrNull { (key, _) ->
                key.length >= 3 && Regex("""\b${Regex.escape(key)}\b""").containsMatchIn(lower)
            }?.value
        if (containedCountry != null) {
            return Triple(
                PivaRecognizedEntity(
                    name = containedCountry.canonicalName,
                    type = PivaEntityType.COUNTRY,
                    entityId = containedCountry.qid,
                    aliases = containedCountry.aliases,
                    countryIso2 = containedCountry.iso2,
                    officialDomainHint = containedCountry.officialGovDomain
                ),
                false,
                emptyList()
            )
        }

        // 5. Known company match (e.g., "NVIDIA financial results", "Microsoft", "OpenAI")
        val matchedCompany = KNOWN_COMPANIES.entries.firstOrNull { (key, _) ->
            Regex("""\b${Regex.escape(key)}\b""").containsMatchIn(lower)
        }?.value
        if (matchedCompany != null) {
            return Triple(
                PivaRecognizedEntity(
                    name = matchedCompany.first,
                    type = PivaEntityType.COMPANY,
                    officialDomainHint = matchedCompany.second
                ),
                false,
                emptyList()
            )
        }

        // 6. Master Directory official brand match
        val dirBrand = PivaMasterDirectoryEngine.lookupOfficialBrand(coreLower)
        if (dirBrand != null) {
            return Triple(
                PivaRecognizedEntity(
                    name = dirBrand.brandName,
                    type = PivaEntityType.COMPANY,
                    officialDomainHint = dirBrand.domain
                ),
                false,
                emptyList()
            )
        }

        // 7. Known city match
        val matchedCity = KNOWN_CITIES.firstOrNull { city ->
            Regex("""\b${Regex.escape(city)}\b""").containsMatchIn(lower)
        }
        if (matchedCity != null) {
            return Triple(
                PivaRecognizedEntity(
                    name = matchedCity.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } },
                    type = PivaEntityType.CITY_OR_REGION
                ),
                false,
                emptyList()
            )
        }

        // 8. Known technology match
        val matchedTech = KNOWN_TECH_ENTITIES.firstOrNull { tech ->
            Regex("""\b${Regex.escape(tech)}\b""").containsMatchIn(lower)
        }
        if (matchedTech != null) {
            return Triple(
                PivaRecognizedEntity(
                    name = matchedTech.replaceFirstChar { it.uppercase() },
                    type = PivaEntityType.TECHNOLOGY
                ),
                false,
                emptyList()
            )
        }

        // 9. Fallback general topic entity
        return Triple(
            PivaRecognizedEntity(
                name = coreSubject.replaceFirstChar { it.uppercase() },
                type = PivaEntityType.GENERAL_TOPIC
            ),
            false,
            emptyList()
        )
    }

    private fun hasDisambiguatingContext(lower: String, coreLower: String): Boolean {
        val remainder = lower.replace(coreLower, "").trim()
        return remainder.length >= 3
    }

    private fun buildRelevantSubtopics(
        entity: PivaRecognizedEntity,
        primaryIntent: PivaSearchIntention,
        secondaryIntents: List<PivaSearchIntention>,
        hasGovCue: Boolean,
        matchedConcept: Triple<String, String, List<String>>?
    ): List<String> {
        if (matchedConcept != null) {
            return listOf("Definition", "Causes", "Examples", "Impact", "Historical Context")
        }
        return when {
            primaryIntent == PivaSearchIntention.COUNTRY_OVERVIEW -> listOf(
                "Geography", "Population", "Economy", "History", "Government", "Culture", "Education", "Tourism"
            )
            primaryIntent == PivaSearchIntention.COMPANY_OVERVIEW -> listOf(
                "Products & Services", "Leadership", "Financials", "Market Position", "Competitors", "History"
            )
            primaryIntent == PivaSearchIntention.FINANCIAL -> listOf(
                "Revenue & Earnings", "Balance Sheet", "Market Metrics", "Official Filings", "Economic Outlook"
            )
            primaryIntent == PivaSearchIntention.STATISTICAL -> listOf(
                "Latest Figures", "Historical Trend", "Regional Breakdown", "Official Dataset"
            )
            primaryIntent == PivaSearchIntention.LATEST_NEWS -> listOf(
                "Breaking Headlines", "Key Developments", "Official Statements", "Timeline"
            )
            primaryIntent == PivaSearchIntention.SOCIAL_MEDIA -> listOf(
                "Top Threads", "Community Perspectives", "Recent Discussions"
            )
            hasGovCue -> listOf("Constitution", "Leadership", "Ministries", "Official Services")
            secondaryIntents.contains(PivaSearchIntention.HISTORICAL) -> listOf("Current Data", "Historical Evolution", "Key Milestones")
            else -> listOf("Overview", "Key Facts", "Background", "Related Topics")
        }
    }

    private fun buildIntentPreservingExpansions(
        normalized: String,
        entity: PivaRecognizedEntity,
        primaryIntent: PivaSearchIntention,
        secondaryIntents: List<PivaSearchIntention>,
        matchedConcept: Triple<String, String, List<String>>?,
        subtopics: List<String>
    ): List<String> {
        if (matchedConcept != null) {
            return (listOf(matchedConcept.first) + matchedConcept.third).distinct().take(4)
        }
        val name = entity.name
        return when (primaryIntent) {
            PivaSearchIntention.COUNTRY_OVERVIEW -> listOf(
                "$name country overview encyclopedia",
                "$name geography population economy government",
                "$name history culture capital"
            )
            PivaSearchIntention.COMPANY_OVERVIEW -> listOf(
                "$name company profile official",
                "$name products leadership headquarters"
            )
            PivaSearchIntention.LATEST_NEWS -> listOf(
                "$normalized breaking headlines",
                "$normalized recent developments"
            )
            PivaSearchIntention.FINANCIAL -> listOf(
                "$normalized quarterly earnings report",
                "$normalized revenue financial metrics"
            )
            PivaSearchIntention.STATISTICAL -> listOf(
                "$normalized official data World Bank UN",
                "$normalized census statistics"
            )
            PivaSearchIntention.SOCIAL_MEDIA -> listOf(
                "$normalized reddit discussions",
                "$normalized public community thread"
            )
            else -> {
                if (secondaryIntents.contains(PivaSearchIntention.HISTORICAL) && secondaryIntents.contains(PivaSearchIntention.STATISTICAL)) {
                    listOf("$name economy latest data", "$name economic history")
                } else {
                    subtopics.take(2).map { "$name ${it.lowercase(Locale.US)}" }
                }
            }
        }.distinct().take(4)
    }

    fun rankingWeightsForIntent(
        intent: PivaSearchIntention,
        temporal: PivaTemporalRequirements
    ): PivaIntentRankingWeights = when (intent) {
        PivaSearchIntention.COUNTRY_OVERVIEW,
        PivaSearchIntention.CITY_OVERVIEW,
        PivaSearchIntention.COMPANY_OVERVIEW,
        PivaSearchIntention.PERSON_PROFILE,
        PivaSearchIntention.GENERAL_INFORMATIONAL,
        PivaSearchIntention.EDUCATIONAL,
        PivaSearchIntention.HISTORICAL -> PivaIntentRankingWeights(
            relevanceWeight = 0.35,
            entityMatchWeight = 0.22,
            authorityWeight = 0.24,
            coverageWeight = 0.15,
            freshnessWeight = if (temporal.freshnessRequired) 0.14 else 0.04,
            newsPrimaryMultiplier = if (temporal.freshnessRequired) 1.05 else 0.62,
            socialPrimaryMultiplier = 0.52,
            referencePrimaryMultiplier = 1.38
        )
        PivaSearchIntention.LATEST_NEWS,
        PivaSearchIntention.REAL_TIME_LIVE -> PivaIntentRankingWeights(
            relevanceWeight = 0.30,
            entityMatchWeight = 0.15,
            authorityWeight = 0.15,
            coverageWeight = 0.05,
            freshnessWeight = 0.35,
            newsPrimaryMultiplier = 1.42,
            socialPrimaryMultiplier = 0.85,
            referencePrimaryMultiplier = 0.72
        )
        PivaSearchIntention.FINANCIAL,
        PivaSearchIntention.STATISTICAL -> PivaIntentRankingWeights(
            relevanceWeight = 0.32,
            entityMatchWeight = 0.22,
            authorityWeight = 0.24,
            coverageWeight = 0.10,
            freshnessWeight = if (temporal.freshnessRequired) 0.20 else 0.12,
            newsPrimaryMultiplier = 0.82,
            socialPrimaryMultiplier = 0.48,
            referencePrimaryMultiplier = 1.24
        )
        PivaSearchIntention.SOCIAL_MEDIA -> PivaIntentRankingWeights(
            relevanceWeight = 0.34,
            entityMatchWeight = 0.18,
            authorityWeight = 0.10,
            coverageWeight = 0.12,
            freshnessWeight = 0.26,
            newsPrimaryMultiplier = 0.78,
            socialPrimaryMultiplier = 1.48,
            referencePrimaryMultiplier = 0.70
        )
        PivaSearchIntention.ACADEMIC_RESEARCH -> PivaIntentRankingWeights(
            relevanceWeight = 0.34,
            entityMatchWeight = 0.18,
            authorityWeight = 0.28,
            coverageWeight = 0.15,
            freshnessWeight = 0.05,
            newsPrimaryMultiplier = 0.60,
            socialPrimaryMultiplier = 0.45,
            referencePrimaryMultiplier = 1.32
        )
        else -> PivaIntentRankingWeights(
            relevanceWeight = 0.34,
            entityMatchWeight = 0.20,
            authorityWeight = 0.20,
            coverageWeight = 0.14,
            freshnessWeight = if (temporal.freshnessRequired) 0.22 else 0.10,
            newsPrimaryMultiplier = if (temporal.freshnessRequired) 1.18 else 0.85,
            socialPrimaryMultiplier = 0.75,
            referencePrimaryMultiplier = 1.18
        )
    }

    private fun defaultEmptyUnderstanding(): PivaQueryUnderstandingResult {
        val temporal = PivaTemporalRequirements(false, PivaFreshnessPriority.LOW)
        return PivaQueryUnderstandingResult(
            originalQuery = "",
            normalizedQuery = "",
            language = "en",
            mainTopic = "general",
            mainEntity = PivaRecognizedEntity("", PivaEntityType.GENERAL_TOPIC),
            primaryIntention = PivaSearchIntention.GENERAL_INFORMATIONAL,
            secondaryIntentions = emptyList(),
            intentPredictions = listOf(PivaIntentPrediction(PivaSearchIntention.GENERAL_INFORMATIONAL, 0.5)),
            expectedInformationCategory = PivaExpectedContentType.REFERENCE_OVERVIEW.label,
            temporalRequirements = temporal,
            contentType = PivaExpectedContentType.REFERENCE_OVERVIEW,
            contentFilters = PivaContentFilterProfile(
                preferReferencePages = true,
                preferOfficialSources = true,
                preferStatistics = false,
                preferNewsInPrimary = false,
                preferSocialInPrimary = false,
                includeCategories = listOf("reference"),
                excludeFromPrimaryResults = listOf("irrelevant_news", "unrelated_social_posts")
            ),
            relevantSubtopics = emptyList(),
            ambiguityDetected = false,
            disambiguationChoices = emptyList(),
            confidenceLevel = 0.5,
            expandedQueries = emptyList(),
            semanticConceptAliases = emptyList(),
            rankingWeights = rankingWeightsForIntent(PivaSearchIntention.GENERAL_INFORMATIONAL, temporal),
            searchMode = PivaSearchIntention.GENERAL_INFORMATIONAL.wireName
        )
    }
}
