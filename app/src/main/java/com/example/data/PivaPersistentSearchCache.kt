package com.example.data

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Persistent Disk-Backed Instant Offline Search & Answer Cache (survives app restarts & offline sessions):
 * Uses Moshi JSON serialization (fast, lightweight, 100% JVM-testable) to store snapshots of top Web results,
 * News, Q&A, Books, Audio, Knowledge Overview, and the cached grounded AI summary for the 60 most recent
 * queries so repeat or offline searches render BOTH results and the answer in <10ms.
 */
object PivaPersistentSearchCache {

    @Volatile
    private var cacheDir: File? = null

    private const val MAX_CACHED_QUERIES = 60
    private const val DISK_TTL_MS = 7L * 24L * 60L * 60L * 1000L // 7 days offline availability

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val snapshotAdapter by lazy { moshi.adapter(CachedSearchSnapshot::class.java) }

    data class CachedWebItem(
        val id: String = "",
        val title: String = "",
        val url: String = "",
        val domain: String = "",
        val snippet: String = "",
        val sourceNode: String = "Offline Instant Cache",
        val faviconUrl: String? = null,
        val thumbnailUrl: String? = null,
        val publishedHint: String? = null,
        val bm25: Double = 10.0,
        val da: Double = 2.5,
        val trust: Int = 92,
        val total: Double = 90.0,
        val rank: Int = 1
    )

    data class CachedNewsItem(
        val id: String = "",
        val title: String = "",
        val url: String = "",
        val domain: String = "",
        val summary: String = "",
        val outlet: String = "",
        val date: String = "",
        val eng: String = "",
        val src: String = "",
        val score: Double = 85.0,
        val img: String? = null
    )

    data class CachedQaItem(
        val id: String = "",
        val title: String = "",
        val excerpt: String = "",
        val url: String = "",
        val domain: String = "",
        val platform: String = "",
        val author: String = "",
        val votes: String = "",
        val date: String = "",
        val verified: Boolean = false,
        val src: String = "",
        val score: Double = 85.0
    )

    data class CachedBookItem(
        val id: String = "",
        val title: String = "",
        val authors: String = "",
        val pub: String = "",
        val year: String = "",
        val desc: String = "",
        val cover: String? = null,
        val infoUrl: String = "",
        val previewUrl: String? = null,
        val isbn: String = "",
        val src: String = "",
        val score: Double = 85.0
    )

    data class CachedAudioItem(
        val id: String = "",
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val genre: String = "",
        val dur: String = "",
        val art: String? = null,
        val page: String = "",
        val stream: String? = null,
        val date: String = "",
        val src: String = "",
        val score: Double = 85.0
    )

    data class CachedOverview(
        val term: String = "",
        val def: String = "",
        val summary: String = "",
        val url: String = "",
        val thumb: String? = null,
        val facts: List<String> = emptyList(),
        val related: List<String> = emptyList()
    )

    data class CachedSearchSnapshot(
        val query: String = "",
        val corrected: String = "",
        val savedAtMs: Long = 0L,
        val aiSummary: String? = null,
        val websites: List<CachedWebItem> = emptyList(),
        val newsItems: List<CachedNewsItem> = emptyList(),
        val qaDiscussions: List<CachedQaItem> = emptyList(),
        val books: List<CachedBookItem> = emptyList(),
        val audioItems: List<CachedAudioItem> = emptyList(),
        val overview: CachedOverview? = null
    )

    fun initialize(context: Context) {
        val dir = File(context.applicationContext.filesDir, "piva_offline_search_cache")
        if (!dir.exists()) dir.mkdirs()
        cacheDir = dir
    }

    internal fun initializeForTest(directory: File) {
        if (!directory.exists()) directory.mkdirs()
        cacheDir = directory
    }

    private fun hashKey(cacheKey: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(cacheKey.lowercase(Locale.US).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
    }

    fun saveSnapshot(cacheKey: String, response: FederatedSearchResponse, aiSummary: String? = null) {
        val dir = cacheDir ?: return
        if (response.websites.isEmpty()) return
        runCatching {
            val file = File(dir, "${hashKey(cacheKey)}.json")
            val existingAi = if (aiSummary.isNullOrBlank() && file.exists()) {
                runCatching { snapshotAdapter.fromJson(file.readText(Charsets.UTF_8))?.aiSummary }.getOrNull()
            } else {
                aiSummary
            }
            val snap = toSnapshot(response, existingAi)
            file.writeText(snapshotAdapter.toJson(snap), Charsets.UTF_8)
            pruneOldFiles(dir)
        }
    }

    fun saveAiSummaryForQuery(rawQuery: String, aiSummary: String) {
        val dir = cacheDir ?: return
        val cleanSummary = aiSummary.trim()
        if (cleanSummary.length < 40) return
        runCatching {
            val keyFile = File(dir, "ai_v3_${hashKey(rawQuery.trim())}.txt")
            keyFile.writeText(cleanSummary, Charsets.UTF_8)
            pruneOldFiles(dir)
        }
    }

    fun loadAiSummaryForQuery(rawQuery: String): String? {
        val dir = cacheDir ?: return null
        val keyFile = File(dir, "ai_v3_${hashKey(rawQuery.trim())}.txt")
        if (!keyFile.exists()) return null
        if (System.currentTimeMillis() - keyFile.lastModified() > DISK_TTL_MS) {
            runCatching { keyFile.delete() }
            return null
        }
        return runCatching { keyFile.readText(Charsets.UTF_8).takeIf { it.length >= 40 } }.getOrNull()
    }

    fun loadSnapshot(cacheKey: String): FederatedSearchResponse? {
        val dir = cacheDir ?: return null
        val file = File(dir, "${hashKey(cacheKey)}.json")
        if (!file.exists()) return null
        if (System.currentTimeMillis() - file.lastModified() > DISK_TTL_MS) {
            runCatching { file.delete() }
            return null
        }
        return runCatching {
            val snap = snapshotAdapter.fromJson(file.readText(Charsets.UTF_8)) ?: return null
            fromSnapshot(snap)
        }.getOrNull()
    }

    fun clearAll() {
        val dir = cacheDir ?: return
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    private fun pruneOldFiles(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        val maxFiles = MAX_CACHED_QUERIES * 2
        if (files.size > maxFiles) {
            files.drop(maxFiles).forEach { runCatching { it.delete() } }
        }
    }

    private fun toSnapshot(r: FederatedSearchResponse, aiSummary: String?): CachedSearchSnapshot {
        return CachedSearchSnapshot(
            query = r.query,
            corrected = r.correctedOrNormalizedQuery,
            savedAtMs = System.currentTimeMillis(),
            aiSummary = aiSummary,
            websites = r.websites.take(25).map { w ->
                CachedWebItem(
                    id = w.id,
                    title = w.title,
                    url = w.url,
                    domain = w.domain,
                    snippet = w.snippet,
                    sourceNode = w.sourceNode,
                    faviconUrl = w.faviconUrl,
                    thumbnailUrl = w.thumbnailUrl,
                    publishedHint = w.publishedHint,
                    bm25 = w.score.bm25Score,
                    da = w.score.domainAuthority,
                    trust = w.score.trustScorePercent,
                    total = w.score.totalScore,
                    rank = w.score.rankPosition
                )
            },
            newsItems = r.newsItems.take(12).map { n ->
                CachedNewsItem(
                    id = n.id,
                    title = n.title,
                    url = n.url,
                    domain = n.domain,
                    summary = n.summary,
                    outlet = n.authorOrOutlet,
                    date = n.publishedDate,
                    eng = n.engagementLabel,
                    src = n.sourceNode,
                    score = n.score,
                    img = n.imageUrl
                )
            },
            qaDiscussions = r.qaDiscussions.take(12).map { q ->
                CachedQaItem(
                    id = q.id,
                    title = q.questionTitle,
                    excerpt = q.answerExcerpt,
                    url = q.url,
                    domain = q.domain,
                    platform = q.platform,
                    author = q.authorOrCommunity,
                    votes = q.votesOrAnswersLabel,
                    date = q.publishedDate,
                    verified = q.isAcceptedOrVerified,
                    src = q.sourceNode,
                    score = q.score
                )
            },
            books = r.books.take(10).map { b ->
                CachedBookItem(
                    id = b.id,
                    title = b.title,
                    authors = b.authors,
                    pub = b.publisherOrEdition,
                    year = b.publishYear,
                    desc = b.description,
                    cover = b.coverUrl,
                    infoUrl = b.infoUrl,
                    previewUrl = b.previewOrReadUrl,
                    isbn = b.isbnOrId,
                    src = b.sourceNode,
                    score = b.score
                )
            },
            audioItems = r.audioItems.take(10).map { a ->
                CachedAudioItem(
                    id = a.id,
                    title = a.title,
                    artist = a.artistOrHost,
                    album = a.collectionOrAlbum,
                    genre = a.genreOrType,
                    dur = a.durationLabel,
                    art = a.artworkUrl,
                    page = a.audioPageUrl,
                    stream = a.previewStreamUrl,
                    date = a.publishedDate,
                    src = a.sourceNode,
                    score = a.score
                )
            },
            overview = r.knowledgeOverview?.let { ko ->
                CachedOverview(
                    term = ko.term,
                    def = ko.primaryDefinition,
                    summary = ko.encyclopedicSummary,
                    url = ko.primarySourceUrl,
                    thumb = ko.heroThumbnailUrl,
                    facts = ko.keyFacts,
                    related = ko.relatedQueries
                )
            }
        )
    }

    private fun fromSnapshot(s: CachedSearchSnapshot): FederatedSearchResponse {
        val webs = s.websites.mapIndexed { idx, w ->
            WebsiteSearchResult(
                id = w.id.ifBlank { "cached_$idx" },
                title = w.title,
                url = w.url,
                domain = w.domain,
                snippet = w.snippet,
                sourceNode = w.sourceNode.ifBlank { "Offline Instant Cache" },
                faviconUrl = w.faviconUrl?.ifBlank { null },
                thumbnailUrl = w.thumbnailUrl?.ifBlank { null },
                publishedHint = w.publishedHint?.ifBlank { null },
                trustTier = Bm25RankingEngine.resolveTrustTier(w.domain, w.url),
                score = ScoreBreakdown(
                    bm25Score = w.bm25,
                    titleMatchBoost = 3.0,
                    domainAuthority = w.da,
                    trustScorePercent = w.trust,
                    rankPosition = w.rank,
                    totalScore = w.total,
                    matchedTerms = emptyList()
                )
            )
        }
        val news = s.newsItems.mapIndexed { idx, n ->
            NewsSearchResult(
                id = n.id.ifBlank { "cached_news_$idx" },
                title = n.title,
                url = n.url,
                domain = n.domain,
                summary = n.summary,
                authorOrOutlet = n.outlet,
                publishedDate = n.date,
                engagementLabel = n.eng,
                sourceNode = n.src,
                score = n.score,
                imageUrl = n.img?.ifBlank { null }
            )
        }
        val qaList = s.qaDiscussions.mapIndexed { idx, q ->
            QaDiscussionResult(
                id = q.id.ifBlank { "cached_qa_$idx" },
                questionTitle = q.title,
                answerExcerpt = q.excerpt,
                url = q.url,
                domain = q.domain,
                platform = q.platform,
                authorOrCommunity = q.author,
                votesOrAnswersLabel = q.votes,
                publishedDate = q.date,
                isAcceptedOrVerified = q.verified,
                sourceNode = q.src,
                score = q.score
            )
        }
        val booksList = s.books.mapIndexed { idx, b ->
            BookSearchResult(
                id = b.id.ifBlank { "cached_book_$idx" },
                title = b.title,
                authors = b.authors,
                publisherOrEdition = b.pub,
                publishYear = b.year,
                description = b.desc,
                coverUrl = b.cover?.ifBlank { null },
                infoUrl = b.infoUrl,
                previewOrReadUrl = b.previewUrl?.ifBlank { null },
                isbnOrId = b.isbn,
                sourceNode = b.src,
                score = b.score
            )
        }
        val audioList = s.audioItems.mapIndexed { idx, a ->
            AudioSearchResult(
                id = a.id.ifBlank { "cached_audio_$idx" },
                title = a.title,
                artistOrHost = a.artist,
                collectionOrAlbum = a.album,
                genreOrType = a.genre,
                durationLabel = a.dur,
                artworkUrl = a.art?.ifBlank { null },
                audioPageUrl = a.page,
                previewStreamUrl = a.stream?.ifBlank { null },
                publishedDate = a.date,
                sourceNode = a.src,
                score = a.score
            )
        }
        val overview = s.overview?.let { ko ->
            KnowledgeOverview(
                term = ko.term,
                phonetic = null,
                partOfSpeech = null,
                primaryDefinition = ko.def,
                encyclopedicSummary = ko.summary,
                primarySourceUrl = ko.url,
                heroThumbnailUrl = ko.thumb?.ifBlank { null },
                keyFacts = ko.facts,
                relatedQueries = ko.related
            )
        }
        return FederatedSearchResponse(
            query = s.query,
            correctedOrNormalizedQuery = s.corrected.ifBlank { s.query },
            executionTimeMs = 3L,
            knowledgeOverview = overview,
            peopleAlsoAsk = emptyList(),
            websites = webs,
            images = emptyList(),
            videos = emptyList(),
            scholarPapers = emptyList(),
            codeRepos = emptyList(),
            newsItems = news,
            openData = emptyList(),
            qaDiscussions = qaList,
            books = booksList,
            audioItems = audioList,
            nodeTelemetries = listOf(
                NodeTelemetry("offline_disk_cache", "Instant Offline Cache", 3L, webs.size, false, "INDEX READY")
            ),
            totalResultsCount = webs.size + news.size + qaList.size + booksList.size + audioList.size
        )
    }
}
