package com.example.data

import com.example.data.remote.PivaHybridLinkRanker
import com.example.data.remote.PivaLiveWebSearchCrawler
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

enum class ContentType(val wireName: String) {
    WEB("web"),
    SOCIAL("social"),
    SPORTS("sports"),
    IMAGE("image"),
    VIDEO("video")
}

enum class QueryIntent(val wireName: String, val displayLabel: String) {
    ENTITY_LOOKUP("entity_lookup", "Entity Lookup"),
    FINANCE_MARKET("finance_market", "Finance & Markets"),
    EDUCATION_GUIDE("education_guide", "Education & Guide"),
    SPORTS_LIVE("sports_live", "Live Sports"),
    BREAKING_NEWS("breaking_news", "Breaking News"),
    VISUAL_MEDIA("visual_media", "Visual Media"),
    GENERAL_WEB("general_web", "General Web")
}

enum class VerificationStatus(val wireName: String, val badgeLabel: String) {
    VERIFIED("verified", "Verified"),
    CORROBORATED("corroborated", "Corroborated"),
    UNVERIFIED("unverified", "Unverified"),
    BLOCKED("blocked", "Blocked")
}

data class PivaSearchQuery(
    val text: String,
    val intent: QueryIntent? = null,
    val entities: List<String>? = null,
    val preferredTypes: List<ContentType>? = null,
    val nowMs: Long? = null,
    val limit: Int = 20,
    val maxPerDomain: Int = 2,
    val strictVerification: Boolean = true
)

data class ModalityMeta(
    val isOfficialSite: Boolean = false,
    val isOfficialLeague: Boolean = false,
    val isLiveEvent: Boolean = false,
    val isPrimaryFiling: Boolean = false,
    val isEvergreenEdu: Boolean = false,
    val isVerifiedAuthor: Boolean = false,
    val ocrTextMatch: Double? = null,
    val resolutionScore: Double? = null,
    val transcriptMatch: Double? = null
)

data class CandidateDoc(
    val id: String,
    val url: String,
    val domain: String,
    val authorId: String? = null,
    val contentType: ContentType,
    val title: String,
    val snippet: String,
    val entities: List<String>? = null,
    val publishedAtMs: Long,
    val simhashHex: String? = null,
    // 1-based retrieval ranks (null if missing from that retriever)
    val bm25Rank: Int? = null,
    val vectorRank: Int? = null,
    // Normalized [0, 1] graph, trust, and quality signals
    val authority: Double,
    val pageRank: Double? = null,
    val corroboration: Double,
    val spamRisk: Double,
    val engagement: Double,
    val entityMatch: Double,
    val modalityMeta: ModalityMeta? = null
)

data class RankBreakdown(
    val rrf: Double,
    val freshness: Double,
    val trust: Double,
    val pageRank: Double,
    val modality: Double,
    val intentBoost: Double,
    val penalty: Double
)

data class RankedResult(
    val doc: CandidateDoc,
    val finalScore: Double,
    val verificationStatus: VerificationStatus,
    val breakdown: RankBreakdown
)

/**
 * Core Multimodal Ranking, High-Verification Gate, Trust-Biased PageRank,
 * Reciprocal Rank Fusion (RRF k=60), Diversity Cap & Near-Duplicate Suppression Engine
 * for Piva Search.
 */
object PivaRanker {

    private val HALF_LIFE_HOURS: Map<ContentType, Double> = mapOf(
        ContentType.SOCIAL to 6.0,
        ContentType.SPORTS to 12.0,
        ContentType.WEB to 720.0,     // 30 days baseline
        ContentType.VIDEO to 168.0,   // 7 days
        ContentType.IMAGE to 336.0    // 14 days
    )

    val HIGH_STAKES_INTENTS: Set<QueryIntent> = setOf(
        QueryIntent.FINANCE_MARKET,
        QueryIntent.BREAKING_NEWS,
        QueryIntent.ENTITY_LOOKUP
    )

    private val SPORTS_LIVE_REGEX = Regex(
        """\b(live|score|match|vs|fixture|standings|world cup|euro|ucl|nba|cricket|ipl)\b""",
        RegexOption.IGNORE_CASE
    )
    private val FINANCE_MARKET_REGEX = Regex(
        """\b(stock|price|share|nepse|ipo|market cap|revenue|earnings|dividend|gold|xauusd|forex|crypto)\b""",
        RegexOption.IGNORE_CASE
    )
    private val VISUAL_MEDIA_REGEX = Regex(
        """\b(photo|image|picture|wallpaper|logo|diagram|video|highlights|clip|watch)\b""",
        RegexOption.IGNORE_CASE
    )
    private val EDUCATION_GUIDE_REGEX = Regex(
        """\b(how to|tutorial|guide|explained|definition|meaning|course|syllabus|learn)\b""",
        RegexOption.IGNORE_CASE
    )
    private val BREAKING_NEWS_REGEX = Regex(
        """\b(today|breaking|latest|update|news|announced|just now)\b""",
        RegexOption.IGNORE_CASE
    )
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val NON_WORD_REGEX = Regex("""\W+""")

    private val OFFICIAL_ENCYCLOPEDIA_DOMAINS = setOf(
        "wikipedia.org", "en.wikipedia.org", "britannica.com", "merriam-webster.com"
    )
    private val PRIMARY_FILING_DOMAINS = setOf(
        "sec.gov", "federalreserve.gov", "treasury.gov", "imf.org", "worldbank.org",
        "bis.org", "ecb.europa.eu", "nepalstock.com", "nepalstock.com.np", "nrb.org.np",
        "sebon.gov.np", "investor.gov", "bls.gov", "bea.gov", "fred.stlouisfed.org"
    )
    private val OFFICIAL_SPORTS_LEAGUE_DOMAINS = setOf(
        "fifa.com", "uefa.com", "nba.com", "nfl.com", "mlb.com", "nhl.com",
        "icc-cricket.com", "premierleague.com", "formula1.com", "olympics.com",
        "atptour.com", "wtatennis.com", "espncricinfo.com", "espn.com", "iplt20.com",
        "bcci.tv", "laliga.com", "bundesliga.com"
    )
    private val EVERGREEN_EDU_DOMAINS = setOf(
        "khanacademy.org", "coursera.org", "edx.org", "ocw.mit.edu", "mit.edu",
        "stanford.edu", "harvard.edu", "britannica.com", "wikipedia.org", "en.wikipedia.org",
        "developer.mozilla.org", "developer.android.com", "kotlinlang.org", "docs.python.org",
        "w3schools.com", "geeksforgeeks.org", "investopedia.com", "arxiv.org", "nature.com",
        "ncbi.nlm.nih.gov", "pubmed.ncbi.nlm.nih.gov", "medlineplus.gov", "who.int", "cdc.gov"
    )
    private val SOCIAL_DOMAINS = setOf(
        "x.com", "twitter.com", "reddit.com", "instagram.com", "facebook.com",
        "tiktok.com", "threads.net", "bsky.app", "mastodon.social", "linkedin.com",
        "quora.com", "news.ycombinator.com", "pinterest.com", "tumblr.com"
    )
    private val VIDEO_DOMAINS = setOf(
        "youtube.com", "youtu.be", "m.youtube.com", "vimeo.com", "dailymotion.com",
        "twitch.tv", "ted.com", "rumble.com"
    )
    private val SPAM_OR_CLICKBAIT_MARKERS = listOf(
        "you won't believe", "shocking secret", "click here now", "100% guaranteed profit",
        "free money", "get rich quick", "doctors hate this", "buy followers",
        "casino bonus", "free crack download", "keygen", "mirror proxy", "seo spam"
    )

    /**
     * 1. Rule-based Query Intent Classifier (fast cold-start router)
     */
    fun classifyIntent(queryText: String): QueryIntent {
        val q = queryText.lowercase()
        if (SPORTS_LIVE_REGEX.containsMatchIn(q)) return QueryIntent.SPORTS_LIVE
        if (FINANCE_MARKET_REGEX.containsMatchIn(q)) return QueryIntent.FINANCE_MARKET
        if (VISUAL_MEDIA_REGEX.containsMatchIn(q)) return QueryIntent.VISUAL_MEDIA
        if (EDUCATION_GUIDE_REGEX.containsMatchIn(q)) return QueryIntent.EDUCATION_GUIDE
        if (BREAKING_NEWS_REGEX.containsMatchIn(q)) return QueryIntent.BREAKING_NEWS
        val trimmed = q.trim()
        if (trimmed.isNotEmpty() && trimmed.split(WHITESPACE_REGEX).size <= 3) {
            return QueryIntent.ENTITY_LOOKUP
        }
        return QueryIntent.GENERAL_WEB
    }

    /**
     * 2. Trust-Biased PageRank (damping = 0.85)
     */
    fun computeTrustBiasedPageRank(
        nodes: List<String>,
        outLinks: Map<String, List<String>>,
        trustSeeds: Map<String, Double>,
        damping: Double = 0.85,
        iterations: Int = 20
    ): Map<String, Double> {
        if (nodes.isEmpty()) return emptyMap()

        val totalSeed = nodes.sumOf { id -> trustSeeds[id] ?: 0.01 }
        val safeTotalSeed = if (totalSeed > 0.0) totalSeed else 1.0
        val personalization = LinkedHashMap<String, Double>(nodes.size)
        val rank = LinkedHashMap<String, Double>(nodes.size)

        for (id in nodes) {
            val p = (trustSeeds[id] ?: 0.01) / safeTotalSeed
            personalization[id] = p
            rank[id] = p
        }

        for (iter in 0 until iterations) {
            val nextRank = LinkedHashMap<String, Double>(nodes.size)
            for (id in nodes) {
                nextRank[id] = (1.0 - damping) * (personalization[id] ?: 0.0)
            }

            for (src in nodes) {
                val targets = outLinks[src].orEmpty()
                val srcRank = rank[src] ?: 0.0
                if (targets.isEmpty()) {
                    for (id in nodes) {
                        nextRank[id] = (nextRank[id] ?: 0.0) + damping * srcRank * (personalization[id] ?: 0.0)
                    }
                    continue
                }
                val share = (damping * srcRank) / targets.size.toDouble()
                for (dst in targets) {
                    if (dst in nextRank) {
                        nextRank[dst] = (nextRank[dst] ?: 0.0) + share
                    }
                }
            }

            for (id in nodes) {
                rank[id] = nextRank[id] ?: 0.0
            }
        }

        // Normalize to [0, 1]
        val maxVal = max(rank.values.maxOrNull() ?: 0.0, 1e-9)
        for (id in nodes) {
            rank[id] = (rank[id] ?: 0.0) / maxVal
        }
        return rank
    }

    /**
     * 3. Reciprocal Rank Fusion (BM25 + Dense Vector)
     */
    fun rrfScore(bm25Rank: Int?, vectorRank: Int?, k: Double = 60.0): Double {
        val lex = if (bm25Rank != null && bm25Rank > 0) 1.0 / (k + bm25Rank) else 0.0
        val vec = if (vectorRank != null && vectorRank > 0) 1.0 / (k + vectorRank) else 0.0
        return (lex + vec) * k
    }

    /**
     * 4. Time-Decay Freshness Score
     */
    fun freshnessScore(
        doc: CandidateDoc,
        nowMs: Long,
        intent: QueryIntent
    ): Double {
        val ageHours = max(0.0, (nowMs - doc.publishedAtMs) / 3_600_000.0)
        var halfLife = HALF_LIFE_HOURS[doc.contentType] ?: 720.0

        if (doc.contentType == ContentType.WEB && doc.modalityMeta?.isEvergreenEdu == true) {
            halfLife = 4320.0 // ~180 days for evergreen education
        }
        if (intent == QueryIntent.BREAKING_NEWS || intent == QueryIntent.SPORTS_LIVE) {
            halfLife = min(halfLife, 6.0)
        }

        return 0.5.pow(ageHours / halfLife)
    }

    /**
     * 5. Modality-Specific Quality Scorer
     */
    fun modalityScore(doc: CandidateDoc): Double {
        val m = doc.modalityMeta ?: ModalityMeta()
        return when (doc.contentType) {
            ContentType.WEB -> (
                0.45 * doc.authority +
                    0.25 * (if (m.isOfficialSite) 1.0 else 0.4) +
                    0.15 * (if (m.isPrimaryFiling) 1.0 else 0.35) +
                    0.15 * (if (m.isEvergreenEdu) 0.9 else 0.5)
                )
            ContentType.SOCIAL -> (
                0.45 * doc.corroboration +
                    0.25 * doc.engagement +
                    0.15 * doc.authority +
                    0.15 * (if (m.isVerifiedAuthor) 1.0 else 0.25)
                )
            ContentType.SPORTS -> (
                0.45 * (if (m.isOfficialLeague) 1.0 else 0.35) +
                    0.35 * (if (m.isLiveEvent) 1.0 else 0.4) +
                    0.20 * doc.entityMatch
                )
            ContentType.IMAGE -> (
                0.45 * (m.ocrTextMatch ?: 0.5) +
                    0.30 * (m.resolutionScore ?: 0.5) +
                    0.25 * doc.authority
                )
            ContentType.VIDEO -> (
                0.45 * (m.transcriptMatch ?: 0.5) +
                    0.30 * doc.engagement +
                    0.25 * doc.authority
                )
        }
    }

    /**
     * 6. Intent-Aware Modality Boost
     */
    fun intentMultiplier(doc: CandidateDoc, intent: QueryIntent): Double {
        return when (intent) {
            QueryIntent.ENTITY_LOOKUP -> when (doc.contentType) {
                ContentType.WEB -> 1.3
                ContentType.IMAGE -> 0.95
                ContentType.VIDEO -> 0.9
                ContentType.SOCIAL -> 0.7
                ContentType.SPORTS -> 1.0
            }
            QueryIntent.FINANCE_MARKET -> when (doc.contentType) {
                ContentType.WEB -> 1.35
                ContentType.VIDEO -> 0.85
                ContentType.SOCIAL -> 0.65
                ContentType.SPORTS -> 1.0
                ContentType.IMAGE -> 1.0
            }
            QueryIntent.EDUCATION_GUIDE -> when (doc.contentType) {
                ContentType.WEB -> 1.25
                ContentType.VIDEO -> 1.15
                ContentType.IMAGE -> 1.0
                ContentType.SOCIAL -> 0.6
                ContentType.SPORTS -> 1.0
            }
            QueryIntent.SPORTS_LIVE -> when (doc.contentType) {
                ContentType.SPORTS -> 1.45
                ContentType.VIDEO -> 1.15
                ContentType.SOCIAL -> 1.05
                ContentType.IMAGE -> 1.0
                ContentType.WEB -> 1.0
            }
            QueryIntent.BREAKING_NEWS -> when (doc.contentType) {
                ContentType.WEB -> 1.2
                ContentType.SOCIAL -> 1.1
                ContentType.VIDEO -> 1.0
                ContentType.SPORTS -> 1.0
                ContentType.IMAGE -> 1.0
            }
            QueryIntent.VISUAL_MEDIA -> when (doc.contentType) {
                ContentType.IMAGE -> 1.4
                ContentType.VIDEO -> 1.25
                ContentType.WEB -> 0.85
                ContentType.SOCIAL -> 1.0
                ContentType.SPORTS -> 1.0
            }
            QueryIntent.GENERAL_WEB -> when (doc.contentType) {
                ContentType.WEB -> 1.15
                ContentType.VIDEO -> 1.0
                ContentType.IMAGE -> 0.95
                ContentType.SOCIAL -> 0.85
                ContentType.SPORTS -> 1.0
            }
        }
    }

    /**
     * 7. High-Verification Gate
     */
    fun evaluateVerification(
        doc: CandidateDoc,
        intent: QueryIntent,
        strictVerification: Boolean
    ): VerificationStatus {
        if (doc.spamRisk >= 0.75) return VerificationStatus.BLOCKED

        val isOfficial = (doc.modalityMeta?.isOfficialSite == true) ||
            (doc.modalityMeta?.isOfficialLeague == true) ||
            (doc.modalityMeta?.isPrimaryFiling == true)

        if (isOfficial && doc.authority >= 0.7) return VerificationStatus.VERIFIED
        if (doc.corroboration >= 0.65 && doc.authority >= 0.55) return VerificationStatus.CORROBORATED

        if (strictVerification &&
            intent in HIGH_STAKES_INTENTS &&
            doc.contentType == ContentType.SOCIAL &&
            doc.corroboration < 0.35 &&
            doc.modalityMeta?.isVerifiedAuthor != true
        ) {
            return VerificationStatus.BLOCKED
        }

        return VerificationStatus.UNVERIFIED
    }

    fun jaccardSimilarity(a: String, b: String): Double {
        val tokA = a.lowercase().split(NON_WORD_REGEX).filter { it.length > 2 }.toSet()
        val tokB = b.lowercase().split(NON_WORD_REGEX).filter { it.length > 2 }.toSet()
        if (tokA.isEmpty() || tokB.isEmpty()) return 0.0
        var inter = 0
        for (t in tokA) {
            if (t in tokB) inter++
        }
        return inter.toDouble() / (tokA.size + tokB.size - inter).toDouble()
    }

    fun hammingDistanceHex(a: String?, b: String?): Int {
        if (a.isNullOrEmpty() || b.isNullOrEmpty() || a.length != b.length) return Int.MAX_VALUE
        var dist = 0
        for (i in a.indices) {
            val nibA = a[i].digitToIntOrNull(16) ?: return Int.MAX_VALUE
            val nibB = b[i].digitToIntOrNull(16) ?: return Int.MAX_VALUE
            var x = nibA xor nibB
            while (x > 0) {
                dist += x and 1
                x = x ushr 1
            }
        }
        return dist
    }

    private fun round4(value: Double): Double = round(value * 10000.0) / 10000.0

    /**
     * 8. Unified Multi-Modal Ranking, Verification & Diversity Pipeline
     */
    fun rankCandidates(
        candidates: List<CandidateDoc>,
        query: PivaSearchQuery
    ): List<RankedResult> {
        if (candidates.isEmpty()) return emptyList()
        val nowMs = query.nowMs ?: System.currentTimeMillis()
        val intent = query.intent ?: classifyIntent(query.text)
        val limit = query.limit
        val maxPerDomain = query.maxPerDomain
        val strictVerification = query.strictVerification

        val scored = ArrayList<RankedResult>(candidates.size)

        for (doc in candidates) {
            val verificationStatus = evaluateVerification(doc, intent, strictVerification)
            if (verificationStatus == VerificationStatus.BLOCKED) continue

            val rrf = rrfScore(doc.bm25Rank, doc.vectorRank)
            val fresh = freshnessScore(doc, nowMs, intent)
            val pr = doc.pageRank ?: doc.authority
            val trust = 0.50 * doc.authority + 0.30 * doc.corroboration + 0.20 * pr
            val mod = modalityScore(doc)
            val boost = intentMultiplier(doc, intent)

            val unverifiedSocialPenalty =
                if (doc.contentType == ContentType.SOCIAL && doc.corroboration < 0.35) 0.25 else 0.0
            val penalty = 0.7 * doc.spamRisk + unverifiedSocialPenalty

            val base =
                0.34 * rrf +
                    0.22 * trust +
                    0.18 * mod +
                    0.10 * fresh +
                    0.08 * doc.entityMatch +
                    0.08 * pr

            val finalScore = max(0.0, base * boost - penalty)

            scored.add(
                RankedResult(
                    doc = doc,
                    finalScore = finalScore,
                    verificationStatus = verificationStatus,
                    breakdown = RankBreakdown(
                        rrf = round4(rrf),
                        freshness = round4(fresh),
                        trust = round4(trust),
                        pageRank = round4(pr),
                        modality = round4(mod),
                        intentBoost = boost,
                        penalty = round4(penalty)
                    )
                )
            )
        }

        scored.sortByDescending { it.finalScore }

        // Domain diversity cap + MMR-lite near-duplicate suppression
        val selected = ArrayList<RankedResult>(min(limit, scored.size))
        val domainCounts = HashMap<String, Int>()

        for (item in scored) {
            if (selected.size >= limit) break

            val normalizedDomain = item.doc.domain.lowercase().removePrefix("www.")
            val dCount = domainCounts[normalizedDomain] ?: 0
            if (dCount >= maxPerDomain) continue

            val isNearDup = selected.any { prev ->
                (prev.doc.contentType == item.doc.contentType &&
                    jaccardSimilarity(prev.doc.title, item.doc.title) > 0.78) ||
                    hammingDistanceHex(prev.doc.simhashHex, item.doc.simhashHex) <= 3
            }
            if (isNearDup) continue

            selected.add(item)
            domainCounts[normalizedDomain] = dCount + 1
        }

        return selected
    }

    // -------------------------------------------------------------------------
    // Production Adapters: Bridge Piva Search Live Candidates -> PivaRanker
    // -------------------------------------------------------------------------

    fun inferContentType(
        domain: String,
        sourceNode: String,
        tags: List<String>,
        url: String
    ): ContentType {
        val host = domain.lowercase().removePrefix("www.")
        val lowerSource = sourceNode.lowercase()
        val lowerUrl = url.lowercase()
        if (VIDEO_DOMAINS.any { host == it || host.endsWith(".$it") } ||
            tags.any { it.equals("Video", true) } ||
            lowerSource.contains("youtube") || lowerSource.contains("video")
        ) {
            return ContentType.VIDEO
        }
        if (OFFICIAL_SPORTS_LEAGUE_DOMAINS.any { host == it || host.endsWith(".$it") } ||
            tags.any { it.equals("Sports", true) || it.equals("Live Score", true) } ||
            lowerSource.contains("sports")
        ) {
            return ContentType.SPORTS
        }
        if (SOCIAL_DOMAINS.any { host == it || host.endsWith(".$it") } ||
            tags.any { it.equals("Social", true) || it.equals("Official Social", true) || it.equals("Community", true) } ||
            lowerSource.contains("social") || lowerSource.contains("reddit")
        ) {
            return ContentType.SOCIAL
        }
        if (tags.any { it.equals("Image", true) || it.equals("Photo", true) } ||
            lowerUrl.endsWith(".jpg") || lowerUrl.endsWith(".png") || lowerUrl.endsWith(".webp")
        ) {
            return ContentType.IMAGE
        }
        return ContentType.WEB
    }

    fun estimateSpamRisk(title: String, snippet: String, domain: String, url: String): Double {
        val combined = "$title $snippet $url".lowercase()
        var risk = 0.0
        for (marker in SPAM_OR_CLICKBAIT_MARKERS) {
            if (combined.contains(marker)) risk += 0.35
        }
        val cleanTitle = title.trim()
        if (cleanTitle.length >= 16) {
            val upperLetters = cleanTitle.count { it.isUpperCase() }
            val letters = cleanTitle.count { it.isLetter() }.coerceAtLeast(1)
            if (upperLetters.toDouble() / letters > 0.82) risk += 0.22
        }
        if (cleanTitle.count { it == '!' } >= 3) risk += 0.18
        val host = domain.lowercase().removePrefix("www.")
        if (host.count { it == '-' } >= 4 || host.endsWith(".xyz") || host.endsWith(".top") || host.endsWith(".click")) {
            risk += 0.25
        }
        if (url.length > 260 && url.count { it == '&' } >= 8) {
            risk += 0.15
        }
        return risk.coerceIn(0.0, 1.0)
    }

    fun parsePublishedAtMs(publishedHint: String?, nowMs: Long): Long {
        val raw = publishedHint?.trim().orEmpty()
        if (raw.isBlank()) return nowMs - (72L * 3_600_000L) // Default 3 days old when unknown
        val lower = raw.lowercase()
        if (lower.contains("live") || lower.contains("just now") || lower.contains("today")) {
            return nowMs - (30L * 60_000L)
        }
        Regex("""(\d+)\s*(min|minute)""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { mins ->
            return nowMs - (mins * 60_000L)
        }
        Regex("""(\d+)\s*(h|hr|hour)""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { hrs ->
            return nowMs - (hrs * 3_600_000L)
        }
        Regex("""(\d+)\s*(d|day)""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { days ->
            return nowMs - (days * 24L * 3_600_000L)
        }
        Regex("""(20\d{2})-(\d{2})-(\d{2})""").find(raw)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull()?.coerceIn(1, 12) ?: return@let
            val d = m.groupValues[3].toIntOrNull()?.coerceIn(1, 31) ?: return@let
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(y, mo - 1, d, 12, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        Regex("""\b(20\d{2})\b""").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { y ->
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(y, 5, 15, 12, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        return nowMs - (72L * 3_600_000L)
    }

    /**
     * Evaluates a batch of live WebsiteSearchResult candidates using PivaRanker's exact
     * Trust-Biased PageRank, RRF, Freshness, Modality, Intent Multiplier, and High-Verification Gate,
     * returning a map from result ID -> RankedResult (and filtering out strictly blocked docs).
     */
    fun evaluateWebsitePoolWithPivaRanker(
        rawQuery: String,
        websites: List<WebsiteSearchResult>,
        nowMs: Long = System.currentTimeMillis(),
        strictVerification: Boolean = true
    ): Pair<QueryIntent, Map<String, RankedResult>> {
        val intent = classifyIntent(rawQuery)
        if (websites.isEmpty()) return intent to emptyMap()

        val coreQuery = Bm25RankingEngine.extractCoreSubject(rawQuery).ifBlank { rawQuery }
        val queryTokens = Bm25RankingEngine.tokenize(coreQuery, filterStopWords = true)
            .filter { it.length >= 2 }
            .distinct()
        val queryVec = PivaHybridLinkRanker.embedText128(coreQuery)

        // 1. Compute 1-based lexical BM25 ranks & dense 128-dim vector ranks
        val bm25OrderedIds = websites.sortedByDescending { it.score.bm25Score }.map { it.id }
        val bm25RankById = bm25OrderedIds.withIndex().associate { (idx, id) -> id to (idx + 1) }

        val vectorOrderedIds = websites.sortedByDescending { site ->
            val docVec = PivaHybridLinkRanker.embedText128("${site.title} ${site.snippet} ${site.domain}")
            PivaHybridLinkRanker.cosineSimilarity(queryVec, docVec)
        }.map { it.id }
        val vectorRankById = vectorOrderedIds.withIndex().associate { (idx, id) -> id to (idx + 1) }

        // 2. Build link graph & trust seeds for Trust-Biased PageRank (damping = 0.85)
        val nodeIds = websites.map { it.id }
        val idByDomain = websites.groupBy { it.domain.lowercase().removePrefix("www.") }
        val trustSeeds = HashMap<String, Double>(websites.size)
        val outLinks = HashMap<String, List<String>>(websites.size)

        for (site in websites) {
            val host = site.domain.lowercase().removePrefix("www.")
            val isOfficialOrPrimary = site.tags.any {
                it.equals("Official Website", true) || it.equals("Verified Entity", true)
            } || OFFICIAL_ENCYCLOPEDIA_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                PRIMARY_FILING_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                OFFICIAL_SPORTS_LEAGUE_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                host.endsWith(".gov") || host.endsWith(".edu")

            val baseAuth = ((site.score.domainAuthority / 100.0).coerceIn(0.15, 0.99))
            trustSeeds[site.id] = if (isOfficialOrPrimary) max(baseAuth, 0.92) else baseAuth * 0.55

            val links = mutableListOf<String>()
            for (anchor in site.outboundHyperlinks) {
                val targetDom = anchor.targetDomain.lowercase().removePrefix("www.").ifBlank {
                    runCatching { java.net.URI(anchor.targetUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull().orEmpty()
                }
                if (targetDom.isNotBlank() && targetDom != host) {
                    idByDomain[targetDom]?.firstOrNull()?.id?.let { links.add(it) }
                }
            }
            // Add domain-authority citation links toward encyclopedic/official anchors in the pool
            if (links.isEmpty()) {
                val authorityPeers = websites.filter { peer ->
                    peer.id != site.id && (trustSeeds[peer.id] ?: 0.0) >= 0.82
                }.take(3).map { it.id }
                links.addAll(authorityPeers)
            }
            outLinks[site.id] = links.distinct()
        }

        val pageRankMap = computeTrustBiasedPageRank(
            nodes = nodeIds,
            outLinks = outLinks,
            trustSeeds = trustSeeds,
            damping = 0.85,
            iterations = 20
        )

        // 3. Cross-source corroboration via title/token overlap across distinct domains
        val titleTokensById = websites.associate { site ->
            site.id to site.title.lowercase().split(NON_WORD_REGEX).filter { it.length > 2 }.toSet()
        }

        val candidates = websites.map { site ->
            val host = site.domain.lowercase().removePrefix("www.")
            val contentType = inferContentType(site.domain, site.sourceNode, site.tags, site.url)
            val isOfficialSite = site.tags.any {
                it.equals("Official Website", true) || it.equals("Verified Entity", true)
            } || OFFICIAL_ENCYCLOPEDIA_DOMAINS.any { host == it || host.endsWith(".$it") }
            val isPrimaryFiling = PRIMARY_FILING_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                host.endsWith(".gov")
            val isOfficialLeague = OFFICIAL_SPORTS_LEAGUE_DOMAINS.any { host == it || host.endsWith(".$it") }
            val isEvergreenEdu = EVERGREEN_EDU_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                host.endsWith(".edu") ||
                site.tags.any { it.equals("Education", true) || it.equals("Academic", true) || it.equals("Encyclopedia", true) }
            val isVerifiedAuthor = site.tags.any {
                it.equals("Official Social", true) || it.equals("Verified Entity", true) || it.equals("Verified", true)
            }
            val isLiveEvent = site.publishedHint?.contains("live", true) == true ||
                site.title.contains("live", true) ||
                site.tags.any { it.equals("Live Score", true) || it.equals("Live", true) }

            val authority = when {
                isOfficialSite || isPrimaryFiling || isOfficialLeague ->
                    max((site.score.domainAuthority / 100.0).coerceIn(0.2, 0.99), 0.86)
                else -> (site.score.domainAuthority / 100.0).coerceIn(0.20, 0.98)
            }

            val myTokens = titleTokensById[site.id].orEmpty()
            val corroboratingDomains = websites.count { other ->
                val otherHost = other.domain.lowercase().removePrefix("www.")
                otherHost != host && myTokens.isNotEmpty() &&
                    (titleTokensById[other.id].orEmpty().intersect(myTokens).size >= 2)
            }
            val consensusBoost = ((site.score.multiEngineConsensusCount - 1).coerceAtLeast(0) * 0.14)
            val metaVerifiedBoost = if (site.tags.any { it.equals("Meta Verified", true) || it.equals("Live Crawled", true) }) 0.12 else 0.0
            val rawCorroboration = when {
                isOfficialSite || isPrimaryFiling || isOfficialLeague -> 0.88
                isVerifiedAuthor -> 0.72
                contentType == ContentType.SOCIAL -> (0.22 + corroboratingDomains * 0.14 + consensusBoost).coerceIn(0.15, 0.92)
                else -> (0.48 + corroboratingDomains * 0.10 + consensusBoost + metaVerifiedBoost).coerceIn(0.25, 0.96)
            }

            val combinedLower = "${site.title} ${site.domain} ${site.snippet}".lowercase()
            val entityHitRatio = if (queryTokens.isEmpty()) 0.5 else {
                queryTokens.count { combinedLower.contains(it) }.toDouble() / queryTokens.size.toDouble()
            }
            val spamRisk = estimateSpamRisk(site.title, site.snippet, site.domain, site.url)
            val engagement = (site.score.seoEfficiencyPercent / 100.0).coerceIn(0.25, 0.96)
            val simhashHex = PivaLiveWebSearchCrawler.computeSimHash64("${site.title} ${site.snippet}")

            CandidateDoc(
                id = site.id,
                url = site.url,
                domain = host,
                contentType = contentType,
                title = site.title,
                snippet = site.snippet,
                entities = queryTokens,
                publishedAtMs = parsePublishedAtMs(site.publishedHint, nowMs),
                simhashHex = simhashHex,
                bm25Rank = bm25RankById[site.id],
                vectorRank = vectorRankById[site.id],
                authority = authority,
                pageRank = pageRankMap[site.id],
                corroboration = rawCorroboration,
                spamRisk = spamRisk,
                engagement = engagement,
                entityMatch = entityHitRatio.coerceIn(0.0, 1.0),
                modalityMeta = ModalityMeta(
                    isOfficialSite = isOfficialSite,
                    isOfficialLeague = isOfficialLeague,
                    isLiveEvent = isLiveEvent,
                    isPrimaryFiling = isPrimaryFiling,
                    isEvergreenEdu = isEvergreenEdu,
                    isVerifiedAuthor = isVerifiedAuthor,
                    transcriptMatch = if (contentType == ContentType.VIDEO) entityHitRatio else null,
                    ocrTextMatch = if (contentType == ContentType.IMAGE) entityHitRatio else null,
                    resolutionScore = if (contentType == ContentType.IMAGE) 0.8 else null
                )
            )
        }

        // Evaluate every candidate with PivaRanker's exact High-Verification Gate and scoring formulas
        // (only VerificationStatus.BLOCKED docs are excluded here; diversity & near-duplicate suppression
        // are enforced cleanly on top-K selection by PivaRanker.rankCandidates and PivaSearchRankerV6)
        val evaluatedMap = LinkedHashMap<String, RankedResult>(candidates.size)
        for (doc in candidates) {
            val verificationStatus = evaluateVerification(doc, intent, strictVerification)
            if (verificationStatus == VerificationStatus.BLOCKED) continue

            val rrf = rrfScore(doc.bm25Rank, doc.vectorRank)
            val fresh = freshnessScore(doc, nowMs, intent)
            val pr = doc.pageRank ?: doc.authority
            val trust = 0.50 * doc.authority + 0.30 * doc.corroboration + 0.20 * pr
            val mod = modalityScore(doc)
            val boost = intentMultiplier(doc, intent)

            val unverifiedSocialPenalty =
                if (doc.contentType == ContentType.SOCIAL && doc.corroboration < 0.35) 0.25 else 0.0
            val penalty = 0.7 * doc.spamRisk + unverifiedSocialPenalty

            val base =
                0.34 * rrf +
                    0.22 * trust +
                    0.18 * mod +
                    0.10 * fresh +
                    0.08 * doc.entityMatch +
                    0.08 * pr

            val finalScore = max(0.0, base * boost - penalty)
            evaluatedMap[doc.id] = RankedResult(
                doc = doc,
                finalScore = finalScore,
                verificationStatus = verificationStatus,
                breakdown = RankBreakdown(
                    rrf = round4(rrf),
                    freshness = round4(fresh),
                    trust = round4(trust),
                    pageRank = round4(pr),
                    modality = round4(mod),
                    intentBoost = boost,
                    penalty = round4(penalty)
                )
            )
        }

        return intent to evaluatedMap
    }

    /**
     * Produces a balanced, verified, domain-capped (max 2 per domain) multimodal ranked feed
     * combining web, news, social, sports, image, and video candidates through `PivaRanker.rankCandidates`.
     */
    fun buildMultimodalBlendedFeed(
        rawQuery: String,
        websites: List<WebsiteSearchResult>,
        news: List<NewsSearchResult>,
        images: List<ImageSearchResult>,
        videos: List<VideoSearchResult>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 20,
        maxPerDomain: Int = 2,
        strictVerification: Boolean = true
    ): Pair<QueryIntent, List<RankedResult>> {
        val intent = classifyIntent(rawQuery)
        val coreQuery = Bm25RankingEngine.extractCoreSubject(rawQuery).ifBlank { rawQuery }
        val queryTokens = Bm25RankingEngine.tokenize(coreQuery, filterStopWords = true)
            .filter { it.length >= 2 }
            .distinct()
        val queryVec = PivaHybridLinkRanker.embedText128(coreQuery)

        val rawDocs = mutableListOf<CandidateDoc>()

        // Web / Social / Sports from WebsiteSearchResult
        websites.take(36).forEachIndexed { idx, site ->
            val host = site.domain.lowercase().removePrefix("www.")
            val contentType = inferContentType(site.domain, site.sourceNode, site.tags, site.url)
            val isOfficial = site.tags.any {
                it.equals("Official Website", true) || it.equals("Verified Entity", true)
            } || OFFICIAL_ENCYCLOPEDIA_DOMAINS.any { host == it || host.endsWith(".$it") }
            val isPrimaryFiling = PRIMARY_FILING_DOMAINS.any { host == it || host.endsWith(".$it") } || host.endsWith(".gov")
            val isOfficialLeague = OFFICIAL_SPORTS_LEAGUE_DOMAINS.any { host == it || host.endsWith(".$it") }
            val isEvergreenEdu = EVERGREEN_EDU_DOMAINS.any { host == it || host.endsWith(".$it") } || host.endsWith(".edu")
            val isVerifiedAuthor = site.tags.any { it.equals("Official Social", true) || it.equals("Verified Entity", true) }
            val combinedLower = "${site.title} ${site.domain} ${site.snippet}".lowercase()
            val entityHit = if (queryTokens.isEmpty()) 0.5 else {
                queryTokens.count { combinedLower.contains(it) }.toDouble() / queryTokens.size.toDouble()
            }

            rawDocs.add(
                CandidateDoc(
                    id = site.id,
                    url = site.url,
                    domain = host,
                    contentType = contentType,
                    title = site.title,
                    snippet = site.snippet,
                    entities = queryTokens,
                    publishedAtMs = parsePublishedAtMs(site.publishedHint, nowMs),
                    simhashHex = PivaLiveWebSearchCrawler.computeSimHash64("${site.title} ${site.snippet}"),
                    bm25Rank = idx + 1,
                    vectorRank = null, // filled below
                    authority = if (isOfficial || isPrimaryFiling || isOfficialLeague) {
                        max((site.score.domainAuthority / 100.0).coerceIn(0.25, 0.99), 0.86)
                    } else {
                        (site.score.domainAuthority / 100.0).coerceIn(0.20, 0.97)
                    },
                    corroboration = when {
                        isOfficial || isPrimaryFiling || isOfficialLeague -> 0.88
                        isVerifiedAuthor -> 0.72
                        contentType == ContentType.SOCIAL -> 0.30
                        else -> (0.58 + (site.score.multiEngineConsensusCount.coerceAtLeast(1) - 1) * 0.1).coerceIn(0.35, 0.95)
                    },
                    spamRisk = estimateSpamRisk(site.title, site.snippet, site.domain, site.url),
                    engagement = (site.score.seoEfficiencyPercent / 100.0).coerceIn(0.3, 0.95),
                    entityMatch = entityHit.coerceIn(0.0, 1.0),
                    modalityMeta = ModalityMeta(
                        isOfficialSite = isOfficial,
                        isOfficialLeague = isOfficialLeague,
                        isLiveEvent = site.title.contains("live", true) || site.publishedHint?.contains("live", true) == true,
                        isPrimaryFiling = isPrimaryFiling,
                        isEvergreenEdu = isEvergreenEdu,
                        isVerifiedAuthor = isVerifiedAuthor
                    )
                )
            )
        }

        // News items
        news.take(12).forEachIndexed { idx, item ->
            val host = item.domain.lowercase().removePrefix("www.")
            val combinedLower = "${item.title} ${item.summary}".lowercase()
            val entityHit = if (queryTokens.isEmpty()) 0.5 else {
                queryTokens.count { combinedLower.contains(it) }.toDouble() / queryTokens.size.toDouble()
            }
            val isSports = OFFICIAL_SPORTS_LEAGUE_DOMAINS.any { host == it || host.endsWith(".$it") }
            rawDocs.add(
                CandidateDoc(
                    id = item.id,
                    url = item.url,
                    domain = host,
                    authorId = item.authorOrOutlet,
                    contentType = if (isSports) ContentType.SPORTS else ContentType.WEB,
                    title = item.title,
                    snippet = item.summary,
                    entities = queryTokens,
                    publishedAtMs = parsePublishedAtMs(item.publishedDate, nowMs),
                    simhashHex = PivaLiveWebSearchCrawler.computeSimHash64("${item.title} ${item.summary}"),
                    bm25Rank = idx + 1,
                    authority = (item.score / 100.0).coerceIn(0.55, 0.95),
                    corroboration = 0.74,
                    spamRisk = estimateSpamRisk(item.title, item.summary, item.domain, item.url),
                    engagement = 0.72,
                    entityMatch = entityHit.coerceIn(0.0, 1.0),
                    modalityMeta = ModalityMeta(
                        isOfficialLeague = isSports,
                        isLiveEvent = item.publishedDate.contains("live", true) || item.title.contains("live", true)
                    )
                )
            )
        }

        // Images
        images.take(10).forEachIndexed { idx, img ->
            val host = img.domain.lowercase().removePrefix("www.")
            val combinedLower = "${img.title} ${img.authorOrLicense}".lowercase()
            val ocrMatch = if (queryTokens.isEmpty()) 0.6 else {
                queryTokens.count { combinedLower.contains(it) }.toDouble() / queryTokens.size.toDouble()
            }
            val pixels = (img.width.toLong() * img.height.toLong()).coerceAtLeast(1L)
            val resScore = when {
                pixels >= 1_200_000L -> 0.96
                pixels >= 480_000L -> 0.84
                pixels >= 160_000L -> 0.68
                else -> 0.45
            }
            rawDocs.add(
                CandidateDoc(
                    id = img.id,
                    url = img.sourcePageUrl.ifBlank { img.imageUrl },
                    domain = host,
                    contentType = ContentType.IMAGE,
                    title = img.title,
                    snippet = img.authorOrLicense,
                    entities = queryTokens,
                    publishedAtMs = nowMs - (48L * 3_600_000L),
                    simhashHex = PivaLiveWebSearchCrawler.computeSimHash64("${img.title} ${img.domain}"),
                    bm25Rank = idx + 1,
                    authority = (img.score / 100.0).coerceIn(0.50, 0.95),
                    corroboration = 0.70,
                    spamRisk = estimateSpamRisk(img.title, img.authorOrLicense, img.domain, img.imageUrl),
                    engagement = 0.68,
                    entityMatch = ocrMatch.coerceIn(0.0, 1.0),
                    modalityMeta = ModalityMeta(
                        ocrTextMatch = ocrMatch.coerceIn(0.2, 1.0),
                        resolutionScore = resScore
                    )
                )
            )
        }

        // Videos
        videos.take(10).forEachIndexed { idx, vid ->
            val host = runCatching { java.net.URI(vid.videoPageUrl).host?.lowercase()?.removePrefix("www.") }
                .getOrNull().orEmpty().ifBlank { "youtube.com" }
            val combinedLower = "${vid.title} ${vid.description} ${vid.creator}".lowercase()
            val transcriptMatch = if (queryTokens.isEmpty()) 0.6 else {
                queryTokens.count { combinedLower.contains(it) }.toDouble() / queryTokens.size.toDouble()
            }
            rawDocs.add(
                CandidateDoc(
                    id = vid.id,
                    url = vid.videoPageUrl,
                    domain = host,
                    authorId = vid.creator,
                    contentType = ContentType.VIDEO,
                    title = vid.title,
                    snippet = vid.description,
                    entities = queryTokens,
                    publishedAtMs = parsePublishedAtMs(vid.publishedDate, nowMs),
                    simhashHex = PivaLiveWebSearchCrawler.computeSimHash64("${vid.title} ${vid.description}"),
                    bm25Rank = idx + 1,
                    authority = (vid.score / 100.0).coerceIn(0.55, 0.94),
                    corroboration = 0.72,
                    spamRisk = estimateSpamRisk(vid.title, vid.description, host, vid.videoPageUrl),
                    engagement = 0.76,
                    entityMatch = transcriptMatch.coerceIn(0.0, 1.0),
                    modalityMeta = ModalityMeta(
                        transcriptMatch = transcriptMatch.coerceIn(0.2, 1.0)
                    )
                )
            )
        }

        if (rawDocs.isEmpty()) return intent to emptyList()

        // Assign 1-based semantic vector ranks and Trust-Biased PageRank
        val vecOrder = rawDocs.sortedByDescending { d ->
            val docVec = PivaHybridLinkRanker.embedText128("${d.title} ${d.snippet} ${d.domain}")
            PivaHybridLinkRanker.cosineSimilarity(queryVec, docVec)
        }.mapIndexed { idx, d -> d.id to (idx + 1) }.toMap()

        val nodeIds = rawDocs.map { it.id }
        val trustSeeds = rawDocs.associate { it.id to it.authority }
        val highAuthIds = rawDocs.filter { it.authority >= 0.84 }.take(4).map { it.id }
        val outLinks = rawDocs.associate { d -> d.id to highAuthIds.filter { it != d.id } }
        val prMap = computeTrustBiasedPageRank(
            nodes = nodeIds,
            outLinks = outLinks,
            trustSeeds = trustSeeds,
            damping = 0.85,
            iterations = 20
        )

        val hydrated = rawDocs.map { d ->
            d.copy(
                vectorRank = vecOrder[d.id],
                pageRank = prMap[d.id]
            )
        }

        val ranked = rankCandidates(
            candidates = hydrated,
            query = PivaSearchQuery(
                text = rawQuery,
                intent = intent,
                entities = queryTokens,
                nowMs = nowMs,
                limit = limit,
                maxPerDomain = maxPerDomain,
                strictVerification = strictVerification
            )
        )
        return intent to ranked
    }
}
