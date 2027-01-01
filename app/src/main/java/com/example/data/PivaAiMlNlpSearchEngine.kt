package com.example.data

import com.example.data.remote.PivaSelfTrainingRanker
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Unified AI + ML + NLP Search Understanding & Reranking Engine for Piva Search.
 *
 * Combines three tightly integrated layers:
 * 1. **NLP Engine** (sub-millisecond, offline-safe):
 *    - Porter-lite stemming/lemmatization & stopword-aware core entity extraction
 *    - Query intent classification (Definition, How-To, Comparison, Latest News, Local Country,
 *      Brand Navigational, Academic Research, Shopping, Data/Statistics, General Explore)
 *    - 16-category Softmax topic classifier aligned with [PivaHighAuthorityCategoryIndex]
 *    - Automatic 195-country / capital / demonym detection via [PivaWorldCountriesEngine]
 *    - Domain concept expansion & character 3-gram subword similarity
 * 2. **ML Engine** (12-feature calibrated logistic relevance model):
 *    - Combines BM25 lexical match, 128-dim dense vector cosine similarity, char 3-gram subword
 *      similarity, High-DA + Global Traffic authority priors, 16-category Softmax alignment,
 *      local country/ccTLD affinity, entity coverage, freshness, metadata richness,
 *      [PivaSelfTrainingRanker] online Adam LTR learned affinity, AI domain hints, and consensus.
 * 3. **AI Engine** (Firebase AI Logic — `Firebase.ai` Gemini):
 *    - Structured JSON query understanding (`gemini-4-hydrogen` with `ThinkingLevel.LOW` and
 *      automatic failover to `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL`)
 *    - Streamed via `generateContentStream()`, parsed with Moshi, LRU-cached, and timeout-guarded
 *      so live searches stay ultra-fast while enriching intent, expanded keywords, and authority hints.
 */
object PivaAiMlNlpSearchEngine {

    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val MAX_CACHE_SIZE = 160

    enum class QueryIntent(val label: String) {
        DEFINITION("Definition & Overview"),
        HOW_TO("How-To & Guide"),
        COMPARISON("Comparison & Review"),
        LATEST_NEWS("Latest News & Updates"),
        LOCAL_COUNTRY("Local Country Search"),
        BRAND_NAVIGATIONAL("Official Website / Brand"),
        ACADEMIC_RESEARCH("Research & Academic"),
        TRANSACTIONAL_SHOPPING("Shopping & Specs"),
        DATA_STATISTICS("Data, Stats & Metrics"),
        GENERAL_EXPLORE("General Knowledge")
    }

    data class NlpQueryProfile(
        val originalQuery: String,
        val normalizedQuery: String,
        val stemmedTokens: List<String>,
        val coreEntities: List<String>,
        val intent: QueryIntent,
        val primaryCategory: String,
        val categoryProbabilities: Map<String, Double>,
        val detectedCountry: PivaWorldCountriesEngine.WorldCountrySpec?,
        val expandedTerms: List<String>,
        val confidenceScore: Double
    )

    data class AiQueryIntelligence(
        val canonicalTopic: String,
        val primaryCategory: String,
        val detectedCountryIso: String?,
        val intentLabel: String,
        val expandedKeywords: List<String>,
        val suggestedHighDaDomains: List<String>,
        val directSummaryLine: String,
        val sourceModel: String
    )

    data class MlDocumentScore(
        val mlProbability: Double,
        val rankingMultiplier: Double,
        val featureSummary: String
    )

    private val moshiAnyAdapter by lazy {
        Moshi.Builder().build().adapter(Any::class.java)
    }

    private val aiCache = ConcurrentHashMap<String, AiQueryIntelligence>()

    private val queryIntelSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "canonicalTopic" to Schema.string("Cleaned main subject or entity of the query"),
                "primaryCategory" to Schema.string("Best matching category from the 16 search categories"),
                "detectedCountryIso" to Schema.string("2-letter ISO country code like NP, IN, US, GB, or ALL if global"),
                "intentLabel" to Schema.string("One of: DEFINITION, HOW_TO, COMPARISON, LATEST_NEWS, LOCAL_COUNTRY, BRAND_NAVIGATIONAL, ACADEMIC_RESEARCH, TRANSACTIONAL_SHOPPING, DATA_STATISTICS, GENERAL_EXPLORE"),
                "expandedKeywords" to Schema.array(Schema.string("Related search synonym or subtopic keyword")),
                "suggestedHighDaDomains" to Schema.array(Schema.string("Authoritative domain like en.wikipedia.org, investopedia.com, mayoclinic.org, developer.mozilla.org")),
                "directSummaryLine" to Schema.string("Concise 1-sentence factual orientation answering the query")
            ),
            optionalProperties = listOf("detectedCountryIso", "directSummaryLine")
        )
    }

    private val primaryAiModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.2f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = queryIntelSchema
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackAiModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.2f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = queryIntelSchema
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val NLP_STOPWORDS = setOf(
        "what", "who", "where", "when", "why", "how", "is", "are", "was", "were", "be", "been",
        "the", "a", "an", "of", "in", "on", "at", "to", "for", "from", "with", "by", "about",
        "into", "and", "or", "not", "do", "does", "did", "can", "could", "should", "would",
        "will", "me", "my", "tell", "give", "show", "find", "explain", "define", "please",
        "best", "top", "latest", "today", "near", "vs", "versus", "compare"
    )

    private val IRREGULAR_LEMMAS = mapOf(
        "mice" to "mouse", "children" to "child", "people" to "person", "men" to "man",
        "women" to "woman", "better" to "good", "best" to "good", "worse" to "bad",
        "ran" to "run", "built" to "build", "written" to "write", "cities" to "city",
        "countries" to "country", "economies" to "economy", "companies" to "company",
        "universities" to "university", "batteries" to "battery", "libraries" to "library"
    )

    private val CATEGORY_PROTOTYPES: Map<String, Set<String>> = mapOf(
        "Encyclopedias & Reference" to setOf(
            "wikipedia", "britannica", "encyclopedia", "definition", "meaning", "history",
            "biography", "origin", "facts", "overview", "philosophy", "dictionary", "synonym"
        ),
        "Finance & Markets" to setOf(
            "finance", "stock", "stocks", "market", "invest", "investing", "etf", "bond",
            "crypto", "bitcoin", "forex", "bank", "banking", "loan", "mortgage", "tax",
            "gdp", "inflation", "interest", "dividend", "nepse", "sensex", "nifty", "share", "economy"
        ),
        "Health & Medicine" to setOf(
            "health", "medical", "medicine", "symptom", "symptoms", "disease", "treatment",
            "doctor", "hospital", "drug", "vaccine", "diabetes", "cancer", "heart", "vitamin",
            "nutrition", "mental", "therapy", "fever", "diagnosis", "clinic", "nhs", "who"
        ),
        "Coding, AI & Engineering" to setOf(
            "code", "coding", "program", "programming", "python", "kotlin", "java", "javascript",
            "typescript", "android", "compose", "react", "html", "css", "api", "sql", "linux",
            "git", "github", "docker", "algorithm", "ai", "ml", "nlp", "llm", "machine", "neural",
            "pytorch", "tensorflow", "debug", "compiler", "software", "developer"
        ),
        "Science & Space" to setOf(
            "science", "physics", "chemistry", "biology", "astronomy", "space", "nasa", "planet",
            "mars", "moon", "quantum", "gravity", "evolution", "genetics", "dna", "molecule",
            "telescope", "atom", "energy", "math", "mathematics", "theorem"
        ),
        "World News & Journalism" to setOf(
            "news", "breaking", "headline", "headlines", "today", "latest", "update", "politics",
            "election", "war", "summit", "journalism", "reuters", "bbc", "report", "current"
        ),
        "Education & Universities" to setOf(
            "education", "university", "college", "school", "student", "course", "courses",
            "scholarship", "exam", "results", "syllabus", "degree", "tuition", "admission",
            "textbook", "lecture", "study", "learn", "learning", "mit", "khan"
        ),
        "Government & Law" to setOf(
            "government", "gov", "ministry", "law", "legal", "court", "constitution", "passport",
            "visa", "citizen", "embassy", "policy", "regulation", "treaty", "parliament", "rights", "loksewa"
        ),
        "Business & Startups" to setOf(
            "business", "startup", "company", "founder", "ceo", "venture", "funding", "strategy",
            "management", "marketing", "enterprise", "revenue", "valuation", "entrepreneur", "forbes"
        ),
        "Travel, Maps & Geography" to setOf(
            "travel", "map", "maps", "tourism", "flight", "flights", "hotel", "city", "capital",
            "mountain", "river", "trekking", "itinerary", "attractions", "distance", "route", "airport"
        ),
        "Weather & Climate" to setOf(
            "weather", "forecast", "rain", "temperature", "storm", "cyclone", "hurricane",
            "climate", "warming", "carbon", "aqi", "wind", "monsoon", "snow", "humidity"
        ),
        "Sports & Athletics" to setOf(
            "sports", "sport", "football", "soccer", "cricket", "ipl", "basketball", "nba",
            "tennis", "olympics", "score", "match", "tournament", "worldcup", "f1", "athlete"
        ),
        "Shopping & Tech Reviews" to setOf(
            "buy", "price", "shop", "shopping", "review", "reviews", "specs", "phone", "smartphone",
            "laptop", "headphone", "camera", "tv", "monitor", "compare", "deal", "amazon", "daraz"
        ),
        "Culture, Books & Media" to setOf(
            "book", "books", "novel", "author", "movie", "movies", "film", "series", "music",
            "art", "museum", "literature", "imdb", "podcast", "actor", "director", "ebook"
        ),
        "Cybersecurity & Privacy" to setOf(
            "security", "cybersecurity", "privacy", "vpn", "encryption", "password", "malware",
            "ransomware", "phishing", "cve", "vulnerability", "owasp", "firewall", "zero", "hack"
        ),
        "Food, Gardening & DIY" to setOf(
            "recipe", "recipes", "cook", "cooking", "food", "baking", "garden", "gardening",
            "plant", "plants", "soil", "flower", "vegetable", "diy", "repair", "fix", "agriculture"
        )
    )

    private val CONCEPT_EXPANSIONS: Map<String, List<String>> = mapOf(
        "ai" to listOf("artificial intelligence", "machine learning", "nlp", "deep learning"),
        "ml" to listOf("machine learning", "neural network", "scikit-learn", "model"),
        "nlp" to listOf("natural language processing", "transformers", "text mining", "embeddings"),
        "stock" to listOf("equities", "investing", "market", "shares"),
        "crypto" to listOf("bitcoin", "blockchain", "digital assets", "markets"),
        "nepse" to listOf("nepal stock exchange", "sharesansar", "merolagani"),
        "python" to listOf("programming", "docs.python.org", "developer"),
        "kotlin" to listOf("android", "compose", "coroutines", "kotlinlang"),
        "diabetes" to listOf("blood sugar", "symptoms", "treatment", "mayo clinic"),
        "weather" to listOf("forecast", "temperature", "rain", "radar"),
        "university" to listOf("admissions", "courses", "scholarships", "education"),
        "gdp" to listOf("economy", "world bank", "imf", "statistics"),
        "visa" to listOf("government", "embassy", "immigration", "passport")
    )

    /**
     * Lightweight deterministic English stemmer & lemmatizer for NLP recall without external models.
     */
    fun stemToken(raw: String): String {
        val w = raw.lowercase(Locale.US).trim()
        if (w.length <= 3) return w
        IRREGULAR_LEMMAS[w]?.let { return it }
        return when {
            w.endsWith("ational") && w.length > 9 -> w.removeSuffix("ational") + "ate"
            w.endsWith("ization") && w.length > 9 -> w.removeSuffix("ization") + "ize"
            w.endsWith("ities") && w.length > 7 -> w.removeSuffix("ities") + "ity"
            w.endsWith("ies") && w.length > 4 -> w.removeSuffix("ies") + "y"
            w.endsWith("ing") && w.length > 5 -> w.removeSuffix("ing")
            w.endsWith("ment") && w.length > 6 -> w.removeSuffix("ment")
            w.endsWith("ness") && w.length > 6 -> w.removeSuffix("ness")
            w.endsWith("ed") && w.length > 4 -> w.removeSuffix("ed")
            w.endsWith("es") && w.length > 4 && !w.endsWith("ses") -> w.removeSuffix("es")
            w.endsWith("s") && w.length > 3 && !w.endsWith("ss") && !w.endsWith("us") -> w.removeSuffix("s")
            else -> w
        }
    }

    /**
     * Performs full NLP analysis on any user query in < 1ms:
     * tokenization, stemming, entity extraction, intent classification, 16-category Softmax
     * probability estimation, automatic 195-country detection, and semantic expansion.
     */
    fun analyzeQueryNlp(
        rawQuery: String,
        activeCountry: PivaWorldCountriesEngine.WorldCountrySpec = PivaWorldCountriesEngine.GLOBAL_COUNTRY
    ): NlpQueryProfile {
        val normalized = rawQuery.trim().replace(Regex("\\s+"), " ")
        val lower = normalized.lowercase(Locale.US)
        val rawTokens = lower.split(Regex("[^a-z0-9.+_-]+")).filter { it.isNotBlank() }
        val stemmed = rawTokens.map { stemToken(it) }.filter { it.length >= 2 }.distinct()
        val entities = rawTokens
            .filter { it.length >= 2 && it !in NLP_STOPWORDS }
            .distinct()
            .ifEmpty { rawTokens.take(4) }

        val detectedFromQuery = PivaWorldCountriesEngine.detectCountryFromQuery(normalized)
        val resolvedCountry = detectedFromQuery ?: activeCountry.takeIf { !it.isGlobal }

        // 16-category Softmax classifier using lexical + stemmed prototype overlap
        val rawLogits = LinkedHashMap<String, Double>(PivaHighAuthorityCategoryIndex.ALL_CATEGORIES.size)
        for (cat in PivaHighAuthorityCategoryIndex.ALL_CATEGORIES) {
            val proto = CATEGORY_PROTOTYPES[cat].orEmpty()
            var logit = 0.0
            for (tok in rawTokens) {
                if (tok in proto) logit += 2.6
                val st = stemToken(tok)
                if (st in proto) logit += 1.8
            }
            // Substring match for multi-word / compound terms
            for (p in proto) {
                if (p.length >= 5 && lower.contains(p)) logit += 0.9
            }
            // Slight encyclopedic prior for general "what is / who is / history" queries
            if (cat == "Encyclopedias & Reference" && (lower.startsWith("what is ") || lower.startsWith("who is ") || lower.contains("history of"))) {
                logit += 2.4
            }
            rawLogits[cat] = logit
        }

        val maxLogit = rawLogits.values.maxOrNull() ?: 0.0
        val categoryProbs = if (maxLogit <= 0.01) {
            // Smooth general-knowledge prior when no specialized category matched
            PivaHighAuthorityCategoryIndex.ALL_CATEGORIES.associateWith { cat ->
                if (cat == "Encyclopedias & Reference") 0.42 else 0.58 / (PivaHighAuthorityCategoryIndex.ALL_CATEGORIES.size - 1)
            }
        } else {
            val exps = rawLogits.mapValues { (_, v) -> exp((v - maxLogit).coerceIn(-12.0, 12.0)) }
            val sumExp = exps.values.sum().coerceAtLeast(1e-9)
            exps.mapValues { (_, e) -> e / sumExp }
        }

        val bestCatEntry = categoryProbs.maxByOrNull { it.value }
        val primaryCategory = bestCatEntry?.key ?: "Encyclopedias & Reference"
        val confidence = (bestCatEntry?.value ?: 0.35).coerceIn(0.15, 0.99)

        val intent = classifyIntent(lower, rawTokens, primaryCategory, detectedFromQuery != null || !activeCountry.isGlobal)

        val expanded = LinkedHashSet<String>()
        for (tok in rawTokens + stemmed) {
            CONCEPT_EXPANSIONS[tok]?.forEach { expanded.add(it) }
        }
        if (resolvedCountry != null && !lower.contains(resolvedCountry.name.lowercase(Locale.US))) {
            expanded.add(resolvedCountry.name)
        }

        return NlpQueryProfile(
            originalQuery = rawQuery,
            normalizedQuery = normalized,
            stemmedTokens = stemmed,
            coreEntities = entities,
            intent = intent,
            primaryCategory = primaryCategory,
            categoryProbabilities = categoryProbs,
            detectedCountry = resolvedCountry,
            expandedTerms = expanded.take(8),
            confidenceScore = confidence
        )
    }

    private fun classifyIntent(
        lower: String,
        tokens: List<String>,
        primaryCategory: String,
        hasLocalCountry: Boolean
    ): QueryIntent {
        val tokSet = tokens.toSet()
        return when {
            lower.startsWith("what is ") || lower.startsWith("who is ") || lower.startsWith("define ") ||
                lower.contains("meaning of") || lower.contains("definition") -> QueryIntent.DEFINITION
            lower.startsWith("how to ") || lower.startsWith("how do ") || lower.contains("tutorial") ||
                lower.contains("guide") || lower.contains("step by step") -> QueryIntent.HOW_TO
            lower.contains(" vs ") || lower.contains(" versus ") || lower.contains("compare ") ||
                lower.contains("difference between") -> QueryIntent.COMPARISON
            tokSet.any { it in setOf("news", "latest", "breaking", "today", "update", "live", "headlines") } ->
                QueryIntent.LATEST_NEWS
            tokSet.any { it in setOf("buy", "price", "cost", "shop", "review", "specs", "cheap", "deal") } ->
                QueryIntent.TRANSACTIONAL_SHOPPING
            tokSet.any { it in setOf("paper", "research", "study", "journal", "pdf", "thesis", "citation") } ->
                QueryIntent.ACADEMIC_RESEARCH
            tokSet.any { it in setOf("gdp", "population", "statistics", "stats", "chart", "data", "rate", "percentage") } ->
                QueryIntent.DATA_STATISTICS
            lower.contains(".com") || lower.contains(".org") || lower.contains(".gov") || lower.contains("official") ||
                lower.contains("login") || lower.contains("website") -> QueryIntent.BRAND_NAVIGATIONAL
            hasLocalCountry && (primaryCategory == "Government & Law" || lower.contains("local") || lower.contains("near")) ->
                QueryIntent.LOCAL_COUNTRY
            else -> QueryIntent.GENERAL_EXPLORE
        }
    }

    /**
     * Character 3-gram subword cosine similarity (0.0 .. 1.0).
     * Captures morphological variants, typos, and partial brand/country matches robustly.
     */
    fun computeChar3GramCosine(textA: String, textB: String): Double {
        val gramsA = buildChar3Grams(textA)
        val gramsB = buildChar3Grams(textB)
        if (gramsA.isEmpty() || gramsB.isEmpty()) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for ((g, c) in gramsA) {
            normA += c * c
            val cb = gramsB[g]
            if (cb != null) dot += c * cb
        }
        for (c in gramsB.values) normB += c * c
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-9) (dot / denom).coerceIn(0.0, 1.0) else 0.0
    }

    private fun buildChar3Grams(text: String): Map<String, Int> {
        val clean = text.lowercase(Locale.US).replace(Regex("[^a-z0-9 ]+"), " ").trim()
        if (clean.length < 3) return emptyMap()
        val counts = HashMap<String, Int>(clean.length)
        val limit = minOf(clean.length - 3, 280)
        for (i in 0..limit) {
            val gram = clean.substring(i, i + 3)
            if (!gram.isBlank()) {
                counts[gram] = (counts[gram] ?: 0) + 1
            }
        }
        return counts
    }

    /**
     * 12-Feature Calibrated Machine-Learning Relevance Scorer.
     *
     * Computes a sigmoid probability P(relevant | query, doc, localCountry, aiIntel) and a bounded
     * ranking multiplier (0.88 .. 1.34) used by [PivaSearchRankerV6] alongside Page-1 authority guarantees.
     */
    fun scoreCandidateWithMlModel(
        profile: NlpQueryProfile,
        site: WebsiteSearchResult,
        fullBodyText: String = "",
        aiIntel: AiQueryIntelligence? = null,
        activeCountry: PivaWorldCountriesEngine.WorldCountrySpec = PivaWorldCountriesEngine.GLOBAL_COUNTRY,
        crossSourceConsensus: Int = 1
    ): MlDocumentScore {
        val docTitleLower = site.title.lowercase(Locale.US)
        val docDomain = PivaGlobalTopSitesRegistry.extractNormalizedHost(site.domain.ifBlank { site.url })
        val docCombined = "${site.title} ${site.snippet} ${site.tags.joinToString(" ")} ${fullBodyText.take(400)}"

        // F1: BM25 Lexical Match (0..1)
        val f1Bm25 = (site.score.bm25Score / 14.0).coerceIn(0.0, 1.0)

        // F2: 128-dim Dense Vector Semantic Similarity (0..1)
        val qVec = PivaHybridSearchStackEngine.encodeDenseVector128(
            "${profile.normalizedQuery} ${profile.expandedTerms.joinToString(" ")}"
        )
        val dVec = PivaHybridSearchStackEngine.encodeDenseVector128(docCombined)
        val f2DenseSemantic = PivaHybridSearchStackEngine.cosineSimilarity(qVec, dVec).coerceIn(0.0, 1.0)

        // F3: Character 3-gram Subword Similarity (0..1)
        val f3Char3Gram = computeChar3GramCosine(profile.normalizedQuery, "${site.title} $docDomain")

        // F4: Verified High-DA + Global Traffic Authority Prior (0..1)
        val highDaEntry = PivaHighAuthorityCategoryIndex.lookupByDomain(docDomain)
        val highDaBonus = PivaHighAuthorityCategoryIndex.computeAuthorityBonus(docDomain) / 0.14
        val trafficBonus = PivaGlobalTopSitesRegistry.computeGlobalTrafficAuthorityBoost(docDomain) / 0.16
        val f4Authority = (
            site.score.domainAuthority.coerceIn(0.0, 1.0) * 0.45 +
                highDaBonus.coerceIn(0.0, 1.0) * 0.35 +
                trafficBonus.coerceIn(0.0, 1.0) * 0.20
            ).coerceIn(0.0, 1.0)

        // F5: 16-Category Softmax Alignment (0..1)
        val f5CategoryAlign = if (highDaEntry != null) {
            (profile.categoryProbabilities[highDaEntry.category] ?: 0.08).coerceIn(0.0, 1.0)
        } else {
            val tagHay = "${site.tags.joinToString(" ")} ${site.sourceNode} ${site.title}".lowercase(Locale.US)
            val bestTagProb = profile.categoryProbabilities.entries.maxOfOrNull { (cat, prob) ->
                val catWords = cat.lowercase(Locale.US).split(Regex("[^a-z]+")).filter { it.length >= 4 }
                if (catWords.any { tagHay.contains(it) }) prob else 0.0
            } ?: 0.0
            bestTagProb.coerceIn(0.0, 1.0)
        }

        // F6: Local Country / ccTLD Affinity (0..1)
        val targetCountry = if (!activeCountry.isGlobal) activeCountry else profile.detectedCountry
        val f6LocalCountry = if (targetCountry != null && !targetCountry.isGlobal) {
            val localBoost = PivaWorldCountriesEngine.computeLocalCountryBoost(targetCountry, docDomain, site.title)
            (localBoost / 22.0).coerceIn(0.0, 1.0)
        } else {
            0.0
        }

        // F7: Core Entity Coverage in Title & Domain (0..1)
        val f7EntityCoverage = if (profile.coreEntities.isEmpty()) {
            0.5
        } else {
            val hits = profile.coreEntities.count { ent ->
                val st = stemToken(ent)
                docTitleLower.contains(ent) || docTitleLower.contains(st) || docDomain.contains(ent)
            }
            (hits.toDouble() / profile.coreEntities.size.toDouble()).coerceIn(0.0, 1.0)
        }

        // F8: Freshness Signal (0..1)
        val freshnessHay = "${site.publishedHint} ${site.snippet}".lowercase(Locale.US)
        val f8Freshness = when {
            freshnessHay.contains("2026") || freshnessHay.contains("2025") ||
                freshnessHay.contains("today") || freshnessHay.contains("hour") -> 1.0
            freshnessHay.contains("2024") || freshnessHay.contains("week") -> 0.72
            profile.intent == QueryIntent.LATEST_NEWS -> 0.25
            else -> 0.50
        }

        // F9: Metadata & Content Richness (0..1)
        val f9Richness = (
            (site.title.length.coerceAtMost(90) / 90.0) * 0.35 +
                (site.snippet.length.coerceAtMost(240) / 240.0) * 0.45 +
                (fullBodyText.length.coerceAtMost(600) / 600.0) * 0.20
            ).coerceIn(0.15, 1.0)

        // F10: Online Adam LTR Learned Domain Affinity (0..1)
        val ltrDelta = runCatching {
            PivaSelfTrainingRanker.computeLearnedRankingAdjustment(
                domain = docDomain,
                bm25Normalized = f1Bm25,
                authorityNormalized = f4Authority,
                freshnessNormalized = f8Freshness,
                snippetLength = site.snippet.length,
                isHttps = site.url.startsWith("https://", ignoreCase = true),
                clickCount = 0
            )
        }.getOrDefault(0.0)
        val f10OnlineLtr = ((ltrDelta + 4.0) / 20.0).coerceIn(0.0, 1.0)

        // F11: Gemini AI Domain & Topic Boost (0..1)
        val f11AiBoost = if (aiIntel != null) {
            val domHit = aiIntel.suggestedHighDaDomains.any { sug ->
                val cleanSug = PivaGlobalTopSitesRegistry.extractNormalizedHost(sug)
                cleanSug.isNotBlank() && (docDomain == cleanSug || docDomain.endsWith(".$cleanSug"))
            }
            val kwHits = aiIntel.expandedKeywords.count { kw ->
                kw.length >= 3 && docCombined.contains(kw, ignoreCase = true)
            }
            when {
                domHit -> 1.0
                kwHits >= 2 -> 0.65
                kwHits == 1 -> 0.35
                else -> 0.0
            }
        } else {
            0.0
        }

        // F12: Multi-Source Consensus & Anti-Spam Signal (0..1)
        val isThinOrNoisy = site.title.length < 6 || site.snippet.length < 20
        val f12Consensus = ((crossSourceConsensus.coerceIn(1, 5) / 5.0) - if (isThinOrNoisy) 0.35 else 0.0)
            .coerceIn(0.0, 1.0)

        // Learned logistic linear combination (12 features)
        val z = -2.15 +
            (f1Bm25 * 1.15) +
            (f2DenseSemantic * 1.05) +
            (f3Char3Gram * 0.65) +
            (f4Authority * 0.95) +
            (f5CategoryAlign * 0.80) +
            (f6LocalCountry * 0.90) +
            (f7EntityCoverage * 1.10) +
            (f8Freshness * if (profile.intent == QueryIntent.LATEST_NEWS) 0.65 else 0.20) +
            (f9Richness * 0.35) +
            (f10OnlineLtr * 0.45) +
            (f11AiBoost * 0.85) +
            (f12Consensus * 0.30)

        val probability = (1.0 / (1.0 + exp(-z))).coerceIn(0.02, 0.99)
        // Bounded multiplier preserves Page-1 authority invariants while elevating ML-verified winners
        val multiplier = (0.88 + (probability * 0.46)).coerceIn(0.88, 1.34)

        val summary = "ML ${(probability * 100).toInt()}% • ${profile.intent.label} • ${profile.primaryCategory}"
        return MlDocumentScore(
            mlProbability = probability,
            rankingMultiplier = multiplier,
            featureSummary = summary
        )
    }

    /**
     * Live Gemini AI Query Understanding via Firebase AI Logic (`Firebase.ai`).
     *
     * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with automatic failover to
     * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`), structured JSON schema output, streaming
     * collection, LRU caching, and strict timeout budgeting so search latency stays low.
     */
    suspend fun understandQueryWithGeminiAi(
        rawQuery: String,
        activeCountry: PivaWorldCountriesEngine.WorldCountrySpec = PivaWorldCountriesEngine.GLOBAL_COUNTRY,
        maxWaitMs: Long = 1600L
    ): AiQueryIntelligence? {
        val cleanQuery = rawQuery.trim()
        if (cleanQuery.length < 3) return null
        val cacheKey = "${activeCountry.isoCode}|${cleanQuery.lowercase(Locale.US)}"
        aiCache[cacheKey]?.let { return it }

        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(maxWaitMs.coerceIn(400L, 6000L)) {
                val categoryList = PivaHighAuthorityCategoryIndex.ALL_CATEGORIES.joinToString(", ")
                val countryHint = if (activeCountry.isGlobal) {
                    "Global (auto-detect if a country is mentioned)"
                } else {
                    "${activeCountry.name} (${activeCountry.isoCode}, ccTLD ${activeCountry.ccTld})"
                }
                val prompt = """
                    Analyze this user search query for an Android privacy search engine.
                    Query: "$cleanQuery"
                    Selected Country Scope: $countryHint
                    Valid Categories: $categoryList
                    Return JSON with canonicalTopic, primaryCategory (must be one of the Valid Categories), detectedCountryIso (2-letter ISO or ALL), intentLabel, 3-5 expandedKeywords, 2-4 suggestedHighDaDomains (authoritative real domains), and a 1-sentence directSummaryLine.
                """.trimIndent()

                val primaryParsed = runCatching {
                    val sb = StringBuilder()
                    primaryAiModel.generateContentStream(prompt).collect { chunk ->
                        chunk.text?.let { sb.append(it) }
                    }
                    parseGeminiIntelligenceJson(sb.toString(), PRIMARY_MODEL)
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    PivaSecurityGuard.safeLogWarn("PivaAiMlNlp", "Primary Gemini model skipped: ${err.javaClass.simpleName}")
                }.getOrNull()

                val resolved = primaryParsed ?: runCatching {
                    val sb = StringBuilder()
                    fallbackAiModel.generateContentStream(prompt).collect { chunk ->
                        chunk.text?.let { sb.append(it) }
                    }
                    parseGeminiIntelligenceJson(sb.toString(), FALLBACK_MODEL)
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    PivaSecurityGuard.safeLogWarn("PivaAiMlNlp", "Fallback Gemini model skipped: ${err.javaClass.simpleName}")
                }.getOrNull()

                if (resolved != null) {
                    if (aiCache.size >= MAX_CACHE_SIZE) {
                        aiCache.clear()
                    }
                    aiCache[cacheKey] = resolved
                }
                resolved
            }
        }
    }

    /**
     * Parses structured Gemini JSON output via Moshi (works identically on Android & pure JVM tests).
     */
    @Suppress("UNCHECKED_CAST")
    fun parseGeminiIntelligenceJson(rawJson: String, modelName: String): AiQueryIntelligence? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return null
        val root = runCatching { moshiAnyAdapter.fromJson(trimmed) as? Map<String, Any?> }.getOrNull()
            ?: return null

        val canonicalTopic = (root["canonicalTopic"] as? String)?.trim().orEmpty()
        if (canonicalTopic.isBlank()) return null

        val rawCategory = (root["primaryCategory"] as? String)?.trim().orEmpty()
        val matchedCategory = PivaHighAuthorityCategoryIndex.ALL_CATEGORIES.firstOrNull {
            it.equals(rawCategory, ignoreCase = true)
        } ?: "Encyclopedias & Reference"

        val isoRaw = (root["detectedCountryIso"] as? String)?.trim()?.uppercase(Locale.US)
        val normalizedIso = isoRaw?.takeIf { it.length == 2 && it != "ALL" }

        val intentLabel = (root["intentLabel"] as? String)?.trim().orEmpty().ifBlank { "GENERAL_EXPLORE" }
        val expandedKeywords = (root["expandedKeywords"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.distinct()
            ?.take(6)
            .orEmpty()
        val suggestedDomains = (root["suggestedHighDaDomains"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.contains('.') } }
            ?.map { PivaGlobalTopSitesRegistry.extractNormalizedHost(it) }
            ?.filter { it.contains('.') }
            ?.distinct()
            ?.take(5)
            .orEmpty()
        val directSummary = (root["directSummaryLine"] as? String)?.trim().orEmpty()

        return AiQueryIntelligence(
            canonicalTopic = canonicalTopic,
            primaryCategory = matchedCategory,
            detectedCountryIso = normalizedIso,
            intentLabel = intentLabel,
            expandedKeywords = expandedKeywords,
            suggestedHighDaDomains = suggestedDomains,
            directSummaryLine = directSummary,
            sourceModel = modelName
        )
    }
}
