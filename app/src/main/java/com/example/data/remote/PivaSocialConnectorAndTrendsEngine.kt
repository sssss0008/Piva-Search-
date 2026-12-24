package com.example.data.remote

import com.example.data.Bm25RankingEngine
import com.example.data.PivaPipelineCoreAlgorithms
import com.example.data.WebsiteSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.ln
import kotlin.math.max

/**
 * Unified Social Media Connector & Social Trend Detection Engine (Spec Sections 13 & 14):
 * - Standardized PivaSocialPost & PivaSocialConnector interface across Reddit, Hacker News,
 *   Bluesky, and Stack Exchange public APIs (zero API keys required, strict circuit breaker & timeouts).
 * - 4-Tier Social Deduplication Hierarchy:
 *   1. Platform + Native Post ID -> 2. Canonical URL -> 3. SHA-256 Content Hash -> 4. MinHash similarity.
 * - Multi-Observation Social Trend Formula (Spec Section 14):
 *   TrendScore = 0.30*V + 0.20*A + 0.20*E + 0.20*D - 0.10*S
 *   with Velocity (V), Acceleration (A), Engagement (E), Source Diversity (D), and Spam Risk (S).
 */

data class PivaSocialPost(
    val id: String,
    val platform: String,
    val url: String,
    val authorId: String = "",
    val authorName: String = "",
    val title: String = "",
    val text: String,
    val language: String = "en",
    val publishedAtMs: Long? = null,
    val fetchedAtMs: Long = System.currentTimeMillis(),
    val parentId: String? = null,
    val threadId: String? = null,
    val hashtags: List<String> = emptyList(),
    val mentions: List<String> = emptyList(),
    val likes: Int = 0,
    val shares: Int = 0,
    val comments: Int = 0,
    val views: Int = 0,
    val mediaUrls: List<String> = emptyList()
)

data class SocialConnectorDiscoverResult(
    val posts: List<PivaSocialPost>,
    val nextCursor: String? = null
)

interface PivaSocialConnector {
    val platform: String
    suspend fun discover(query: String, cursor: String? = null, limit: Int = 6): SocialConnectorDiscoverResult
    suspend fun healthCheck(): Boolean
}

enum class TrendTrajectory(val label: String) {
    SURGING("Surging"),
    GROWING("Growing"),
    STABLE("Stable"),
    COOLING("Cooling")
}

data class SocialTrendSignal(
    val topic: String,
    val trendScore: Double,        // 0..1
    val velocityScore: Double,     // V (0..1)
    val accelerationScore: Double, // A (0..1)
    val engagementScore: Double,   // E (0..1)
    val diversityScore: Double,    // D (0..1)
    val spamRiskScore: Double,     // S (0..1)
    val trajectory: TrendTrajectory,
    val postCount: Int,
    val platforms: List<String>,
    val sampleHashtags: List<String>
)

data class SocialDiscoveryBundle(
    val posts: List<PivaSocialPost>,
    val trends: List<SocialTrendSignal>,
    val asWebsiteResults: List<WebsiteSearchResult>
)

object PivaSocialConnectorAndTrendsEngine {

    private val socialHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(2800, TimeUnit.MILLISECONDS)
        .readTimeout(3200, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "PivaSearch/2.0 (Android; Private Social Discovery)")
                .header("Accept", "application/json")
                .build()
            chain.proceed(req)
        }
        .build()

    private val HASHTAG_REGEX = Regex("#([A-Za-z0-9_]{2,40})")
    private val MENTION_REGEX = Regex("@([A-Za-z0-9_.-]{2,40})")

    private fun extractHashtags(text: String): List<String> =
        HASHTAG_REGEX.findAll(text).map { it.groupValues[1].lowercase() }.distinct().take(8).toList()

    private fun extractMentions(text: String): List<String> =
        MENTION_REGEX.findAll(text).map { it.groupValues[1].lowercase() }.distinct().take(6).toList()

    // ==================== 1. REDDIT PUBLIC CONNECTOR ====================

    object RedditConnector : PivaSocialConnector {
        override val platform: String = "Reddit"

        override suspend fun discover(query: String, cursor: String?, limit: Int): SocialConnectorDiscoverResult =
            withContext(Dispatchers.IO) {
                val enc = URLEncoder.encode(query.trim(), "UTF-8")
                val url = buildString {
                    append("https://www.reddit.com/search.json?q=$enc&sort=relevance&limit=${limit.coerceIn(1, 10)}&raw_json=1")
                    if (!cursor.isNullOrBlank()) append("&after=${URLEncoder.encode(cursor, "UTF-8")}")
                }
                val resp = socialHttpClient.newCall(Request.Builder().url(url).build()).execute()
                val body = resp.use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                if (body.isBlank()) return@withContext SocialConnectorDiscoverResult(emptyList())

                val root = JSONObject(body)
                val data = root.optJSONObject("data") ?: return@withContext SocialConnectorDiscoverResult(emptyList())
                val nextAfter = data.optString("after").takeIf { it.isNotBlank() && it != "null" }
                val children = data.optJSONArray("children") ?: return@withContext SocialConnectorDiscoverResult(emptyList())
                val posts = mutableListOf<PivaSocialPost>()
                for (i in 0 until children.length()) {
                    val d = children.optJSONObject(i)?.optJSONObject("data") ?: continue
                    if (d.optBoolean("over_18", false)) continue
                    val id = d.optString("id").ifBlank { continue }
                    val title = d.optString("title").trim()
                    val selfText = d.optString("selftext").trim().take(360)
                    val sub = d.optString("subreddit_name_prefixed", "r/reddit")
                    val permalink = d.optString("permalink").ifBlank { continue }
                    val canonical = PivaPipelineCoreAlgorithms.normalizeCanonicalUrlStrict("https://www.reddit.com$permalink")
                    val createdSec = d.optDouble("created_utc", 0.0)
                    val combinedText = if (selfText.isNotBlank()) "$title — $selfText" else title
                    posts.add(
                        PivaSocialPost(
                            id = id,
                            platform = platform,
                            url = canonical,
                            authorId = d.optString("author"),
                            authorName = "${d.optString("author", "redditor")} in $sub",
                            title = "$title ($sub)",
                            text = combinedText,
                            publishedAtMs = if (createdSec > 0) (createdSec * 1000.0).toLong() else null,
                            hashtags = extractHashtags(combinedText) + listOf(sub.removePrefix("r/").lowercase()),
                            mentions = extractMentions(combinedText),
                            likes = d.optInt("ups", 0),
                            comments = d.optInt("num_comments", 0)
                        )
                    )
                }
                SocialConnectorDiscoverResult(posts, nextAfter)
            }

        override suspend fun healthCheck(): Boolean = runCatching {
            discover("technology", limit = 1).posts.isNotEmpty()
        }.getOrDefault(false)
    }

    // ==================== 2. HACKER NEWS ALGOLIA CONNECTOR ====================

    object HackerNewsConnector : PivaSocialConnector {
        override val platform: String = "Hacker News"

        override suspend fun discover(query: String, cursor: String?, limit: Int): SocialConnectorDiscoverResult =
            withContext(Dispatchers.IO) {
                val enc = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://hn.algolia.com/api/v1/search?query=$enc&tags=story&hitsPerPage=${limit.coerceIn(1, 10)}"
                val resp = socialHttpClient.newCall(Request.Builder().url(url).build()).execute()
                val body = resp.use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                if (body.isBlank()) return@withContext SocialConnectorDiscoverResult(emptyList())

                val hits = JSONObject(body).optJSONArray("hits")
                    ?: return@withContext SocialConnectorDiscoverResult(emptyList())
                val posts = mutableListOf<PivaSocialPost>()
                for (i in 0 until hits.length()) {
                    val h = hits.optJSONObject(i) ?: continue
                    val id = h.optString("objectID").ifBlank { continue }
                    val title = h.optString("title").trim().ifBlank { continue }
                    val itemUrl = "https://news.ycombinator.com/item?id=$id"
                    val storyText = h.optString("story_text").replace(Regex("<[^>]+>"), " ").trim().take(320)
                    val createdSec = h.optLong("created_at_i", 0L)
                    posts.add(
                        PivaSocialPost(
                            id = id,
                            platform = platform,
                            url = itemUrl,
                            authorId = h.optString("author"),
                            authorName = h.optString("author", "hn_user"),
                            title = title,
                            text = if (storyText.isNotBlank()) "$title — $storyText" else "$title (Hacker News discussion)",
                            publishedAtMs = if (createdSec > 0L) createdSec * 1000L else null,
                            hashtags = extractHashtags(title),
                            likes = h.optInt("points", 0),
                            comments = h.optInt("num_comments", 0)
                        )
                    )
                }
                SocialConnectorDiscoverResult(posts)
            }

        override suspend fun healthCheck(): Boolean = runCatching {
            discover("search", limit = 1).posts.isNotEmpty()
        }.getOrDefault(false)
    }

    // ==================== 3. BLUESKY PUBLIC API CONNECTOR ====================

    object BlueskyConnector : PivaSocialConnector {
        override val platform: String = "Bluesky"

        override suspend fun discover(query: String, cursor: String?, limit: Int): SocialConnectorDiscoverResult =
            withContext(Dispatchers.IO) {
                val enc = URLEncoder.encode(query.trim(), "UTF-8")
                val url = buildString {
                    append("https://public.api.bsky.app/xrpc/app.bsky.feed.searchPosts?q=$enc&limit=${limit.coerceIn(1, 10)}")
                    if (!cursor.isNullOrBlank()) append("&cursor=${URLEncoder.encode(cursor, "UTF-8")}")
                }
                val resp = socialHttpClient.newCall(Request.Builder().url(url).build()).execute()
                val body = resp.use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                if (body.isBlank()) return@withContext SocialConnectorDiscoverResult(emptyList())

                val root = JSONObject(body)
                val nextCursor = root.optString("cursor").takeIf { it.isNotBlank() && it != "null" }
                val postsJson = root.optJSONArray("posts")
                    ?: return@withContext SocialConnectorDiscoverResult(emptyList())
                val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }

                val posts = mutableListOf<PivaSocialPost>()
                for (i in 0 until postsJson.length()) {
                    val p = postsJson.optJSONObject(i) ?: continue
                    val uri = p.optString("uri")
                    val rkey = uri.substringAfterLast("/", "")
                    val authorObj = p.optJSONObject("author")
                    val handle = authorObj?.optString("handle").orEmpty()
                    val displayName = authorObj?.optString("displayName").orEmpty().ifBlank { handle }
                    val record = p.optJSONObject("record") ?: continue
                    val text = record.optString("text").trim()
                    if (text.length < 18 || handle.isBlank() || rkey.isBlank()) continue

                    val createdStr = record.optString("createdAt").take(19)
                    val parsedMs = runCatching { isoFmt.parse(createdStr)?.time }.getOrNull()
                    val webUrl = "https://bsky.app/profile/$handle/post/$rkey"

                    posts.add(
                        PivaSocialPost(
                            id = p.optString("cid").ifBlank { rkey },
                            platform = platform,
                            url = webUrl,
                            authorId = handle,
                            authorName = "$displayName (@$handle)",
                            title = text.take(88),
                            text = text.take(360),
                            publishedAtMs = parsedMs,
                            hashtags = extractHashtags(text),
                            mentions = extractMentions(text),
                            likes = p.optInt("likeCount", 0),
                            shares = p.optInt("repostCount", 0),
                            comments = p.optInt("replyCount", 0)
                        )
                    )
                }
                SocialConnectorDiscoverResult(posts, nextCursor)
            }

        override suspend fun healthCheck(): Boolean = runCatching {
            discover("news", limit = 1).posts.isNotEmpty()
        }.getOrDefault(false)
    }

    // ==================== 4. STACK EXCHANGE PUBLIC CONNECTOR ====================

    object StackExchangeConnector : PivaSocialConnector {
        override val platform: String = "Stack Overflow"

        override suspend fun discover(query: String, cursor: String?, limit: Int): SocialConnectorDiscoverResult =
            withContext(Dispatchers.IO) {
                val enc = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://api.stackexchange.com/2.3/search/advanced?order=desc&sort=relevance&q=$enc&site=stackoverflow&pagesize=${limit.coerceIn(1, 8)}"
                val resp = socialHttpClient.newCall(Request.Builder().url(url).build()).execute()
                val body = resp.use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                if (body.isBlank()) return@withContext SocialConnectorDiscoverResult(emptyList())

                val items = JSONObject(body).optJSONArray("items")
                    ?: return@withContext SocialConnectorDiscoverResult(emptyList())
                val posts = mutableListOf<PivaSocialPost>()
                for (i in 0 until items.length()) {
                    val q = items.optJSONObject(i) ?: continue
                    val id = q.optLong("question_id", 0L).takeIf { it > 0L }?.toString() ?: continue
                    val rawTitle = q.optString("title")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .trim()
                    val link = q.optString("link").ifBlank { "https://stackoverflow.com/questions/$id" }
                    val tagsArr = q.optJSONArray("tags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (t in 0 until tagsArr.length()) add(tagsArr.optString(t))
                        }
                    }
                    val owner = q.optJSONObject("owner")?.optString("display_name").orEmpty()
                    val createdSec = q.optLong("creation_date", 0L)
                    val answered = if (q.optBoolean("is_answered", false)) "Answered" else "Open Q&A"
                    posts.add(
                        PivaSocialPost(
                            id = id,
                            platform = platform,
                            url = PivaPipelineCoreAlgorithms.normalizeCanonicalUrlStrict(link),
                            authorId = owner,
                            authorName = owner.ifBlank { "Stack Overflow" },
                            title = rawTitle,
                            text = "$rawTitle — $answered (${q.optInt("answer_count", 0)} answers, tags: ${tags.joinToString(", ")})",
                            publishedAtMs = if (createdSec > 0L) createdSec * 1000L else null,
                            hashtags = tags,
                            likes = q.optInt("score", 0),
                            comments = q.optInt("answer_count", 0),
                            views = q.optInt("view_count", 0)
                        )
                    )
                }
                SocialConnectorDiscoverResult(posts)
            }

        override suspend fun healthCheck(): Boolean = runCatching {
            discover("kotlin", limit = 1).posts.isNotEmpty()
        }.getOrDefault(false)
    }

    private val allConnectors: List<PivaSocialConnector> = listOf(
        RedditConnector,
        HackerNewsConnector,
        BlueskyConnector,
        StackExchangeConnector
    )

    // ==================== 5. 4-TIER SOCIAL DEDUPLICATION (SPEC SECTION 13) ====================

    /**
     * Deduplicates social posts using the Spec Section 13 identity hierarchy:
     * 1. Platform + Native Post ID
     * 2. Canonical Post URL
     * 3. Normalized SHA-256 Content Hash (for same platform or syndicated mirror)
     * 4. MinHash near-duplicate similarity (>= 0.85)
     */
    fun deduplicateSocialPosts(posts: List<PivaSocialPost>): List<PivaSocialPost> {
        val seenPlatformIds = HashSet<String>()
        val seenCanonicalUrls = HashSet<String>()
        val seenHashes = HashSet<String>()
        val acceptedSignatures = mutableListOf<IntArray>()
        val output = mutableListOf<PivaSocialPost>()

        for (post in posts) {
            val platformIdKey = "${post.platform.lowercase()}:${post.id.trim().lowercase()}"
            if (!seenPlatformIds.add(platformIdKey)) continue

            val canonical = PivaPipelineCoreAlgorithms.normalizeCanonicalUrlStrict(post.url)
            if (canonical.isNotBlank() && !seenCanonicalUrls.add(canonical.lowercase())) continue

            val contentHash = PivaPipelineCoreAlgorithms.createContentHash(post.text)
            if (post.text.length >= 40 && !seenHashes.add(contentHash)) continue

            val sig = PivaPipelineCoreAlgorithms.MinHashDeduplicator.computeSignature(post.text)
            val isNearDup = acceptedSignatures.any { existing ->
                PivaPipelineCoreAlgorithms.MinHashDeduplicator.estimateJaccardSimilarity(sig, existing) >= 0.85
            }
            if (isNearDup) continue

            acceptedSignatures.add(sig)
            output.add(post.copy(url = canonical.ifBlank { post.url }))
        }
        return output
    }

    // ==================== 6. SOCIAL TREND DETECTION ENGINE (SPEC SECTION 14) ====================

    /**
     * Multi-observation Social Trend Score (Spec Section 14):
     * TrendScore = 0.30*V + 0.20*A + 0.20*E + 0.20*D - 0.10*S
     * Where V = posting velocity, A = acceleration vs previous window, E = normalized engagement,
     * D = cross-platform & author diversity, S = spam risk.
     */
    fun computeSocialTrendSignal(
        topic: String,
        posts: List<PivaSocialPost>,
        nowMs: Long = System.currentTimeMillis()
    ): SocialTrendSignal? {
        if (posts.isEmpty()) return null

        val sixHoursMs = 6L * 3_600_000L
        val recentCount = posts.count { p ->
            val pub = p.publishedAtMs ?: nowMs
            (nowMs - pub) in 0L..sixHoursMs
        }
        val prevCount = posts.count { p ->
            val pub = p.publishedAtMs ?: (nowMs - sixHoursMs * 2)
            (nowMs - pub) in (sixHoursMs + 1L)..(sixHoursMs * 2L)
        }

        // V: normalized posting velocity (posts per 6h window capped at 12)
        val velocityCurrent = recentCount.toDouble() / 6.0
        val velocityPrev = prevCount.toDouble() / 6.0
        val vNorm = (recentCount.toDouble() / 10.0).coerceIn(0.0, 1.0)

        // A: acceleration in posting velocity: (V_t - V_{t-1}) / deltaT normalized to 0..1
        val rawAccel = (velocityCurrent - velocityPrev)
        val aNorm = ((rawAccel + 1.0) / 2.5).coerceIn(0.0, 1.0)

        // E: log-normalized engagement across likes, shares, comments
        val totalEng = posts.sumOf { max(0, it.likes) + max(0, it.shares) * 2 + max(0, it.comments) * 2 }
        val eNorm = (ln(1.0 + totalEng.toDouble()) / ln(1.0 + 1500.0)).coerceIn(0.0, 1.0)

        // D: source diversity (unique platforms + unique authors)
        val uniquePlatforms = posts.map { it.platform }.distinct()
        val uniqueAuthors = posts.map { it.authorId.ifBlank { it.authorName } }.filter { it.isNotBlank() }.distinct()
        val platformDiv = (uniquePlatforms.size.toDouble() / 3.0).coerceIn(0.0, 1.0)
        val authorDiv = (uniqueAuthors.size.toDouble() / max(1, posts.size).toDouble()).coerceIn(0.0, 1.0)
        val dNorm = (0.55 * platformDiv + 0.45 * authorDiv).coerceIn(0.0, 1.0)

        // S: spam risk (repetitive authors or promo/spam patterns)
        val spammyCount = posts.count { p ->
            val lower = p.text.lowercase()
            lower.contains("buy now") || lower.contains("promo code") || lower.contains("airdrop") ||
                lower.contains("click link in bio") || p.hashtags.size >= 8
        }
        val lowAuthorDiversityRisk = if (posts.size >= 3 && uniqueAuthors.size == 1) 0.5 else 0.0
        val sNorm = ((spammyCount.toDouble() / posts.size.toDouble()) + lowAuthorDiversityRisk).coerceIn(0.0, 1.0)

        val trendScore = (0.30 * vNorm + 0.20 * aNorm + 0.20 * eNorm + 0.20 * dNorm - 0.10 * sNorm)
            .coerceIn(0.0, 1.0)

        val trajectory = when {
            trendScore >= 0.72 && rawAccel > 0.2 -> TrendTrajectory.SURGING
            trendScore >= 0.48 && rawAccel >= 0.0 -> TrendTrajectory.GROWING
            trendScore >= 0.28 -> TrendTrajectory.STABLE
            else -> TrendTrajectory.COOLING
        }

        val topHashtags = posts.flatMap { it.hashtags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { "#${it.key}" }

        return SocialTrendSignal(
            topic = topic,
            trendScore = trendScore,
            velocityScore = vNorm,
            accelerationScore = aNorm,
            engagementScore = eNorm,
            diversityScore = dNorm,
            spamRiskScore = sNorm,
            trajectory = trajectory,
            postCount = posts.size,
            platforms = uniquePlatforms,
            sampleHashtags = topHashtags
        )
    }

    // ==================== 7. CONCURRENT MULTI-CONNECTOR DISCOVERY WITH CIRCUIT BREAKERS ====================

    /**
     * Runs all independent social connectors concurrently with per-provider circuit breakers
     * and isolated timeouts so one failing provider never degrades other providers (Spec Sections 8 & 13).
     */
    suspend fun discoverSocialAndTrends(
        rawQuery: String,
        limitPerPlatform: Int = 4
    ): SocialDiscoveryBundle = withContext(Dispatchers.IO) {
        val cleaned = rawQuery.trim()
        if (cleaned.isBlank()) {
            return@withContext SocialDiscoveryBundle(emptyList(), emptyList(), emptyList())
        }

        val nlpAnalysis = com.example.data.PivaNlpIntentAndGeoEngine.analyzeQuery(cleaned)
        val allowDevConnectors = com.example.data.PivaNlpIntentAndGeoEngine.shouldQueryCodingDeveloperNodes(nlpAnalysis)
        val connectorsToRun = allConnectors.filter { connector ->
            when (connector) {
                StackExchangeConnector -> allowDevConnectors
                HackerNewsConnector -> allowDevConnectors || nlpAnalysis.vertical == com.example.data.PivaNlpVertical.CAREER_BUSINESS
                else -> true
            }
        }

        val allPosts = coroutineScope {
            connectorsToRun.map { connector ->
                async {
                    val breaker = PivaPipelineCoreAlgorithms.PipelineObservabilityRegistry
                        .breakerFor("Social:${connector.platform}")
                    if (!breaker.allowRequest()) return@async emptyList<PivaSocialPost>()

                    val start = System.currentTimeMillis()
                    val result = withTimeoutOrNull(1200L) {
                        runCatching { connector.discover(cleaned, limit = limitPerPlatform) }.getOrNull()
                    }
                    val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    if (result != null) {
                        breaker.recordSuccess(elapsed)
                        result.posts
                    } else {
                        breaker.recordFailure(elapsed)
                        emptyList()
                    }
                }
            }.awaitAll().flatten()
        }

        val dedupedPosts = deduplicateSocialPosts(allPosts)
            .sortedByDescending { (it.likes * 1.0) + (it.comments * 2.0) + (it.shares * 2.5) }
            .take(16)

        val trendSignal = computeSocialTrendSignal(topic = cleaned, posts = dedupedPosts)
        val websites = dedupedPosts.take(8).map { post ->
            val dom = PivaSearchBotEngine.extractDomain(post.url)
            WebsiteSearchResult(
                id = "social_${post.platform.lowercase().replace(" ", "_")}_${post.id}",
                title = post.title.ifBlank { "${post.platform}: ${post.text.take(72)}" },
                url = post.url,
                domain = dom,
                snippet = "${post.authorName} • ${post.text.take(220)}",
                faviconUrl = "https://$dom/favicon.ico",
                sourceNode = "Social Connector (${post.platform})",
                score = Bm25RankingEngine.scoreDocument(
                    rawQuery = cleaned,
                    title = post.title.ifBlank { post.text.take(80) },
                    snippet = post.text,
                    urlOrDomain = post.url,
                    keywords = post.hashtags.joinToString(", "),
                    baseDomainAuthority = 0.86
                ),
                tags = listOf("Social", post.platform) + post.hashtags.take(2)
            )
        }

        SocialDiscoveryBundle(
            posts = dedupedPosts,
            trends = listOfNotNull(trendSignal),
            asWebsiteResults = websites
        )
    }
}
