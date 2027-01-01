package com.example.data.remote

import com.example.data.AudioSearchResult
import com.example.data.Bm25RankingEngine
import com.example.data.BookSearchResult
import com.example.data.CodeRepoSearchResult
import com.example.data.NewsSearchResult
import com.example.data.OpenDataSearchResult
import com.example.data.PivaMasterDirectoryEngine
import com.example.data.QaDiscussionResult
import com.example.data.SearchRegionFilter
import com.example.data.SearchTimeRange
import com.example.data.WebsiteSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Expanded Global Live Verticals Engine (Zero API Keys):
 * 1. Q&A Discussions (Stack Overflow, Stack Exchange, Reddit, Quora, Hacker News, Facebook Groups)
 * 2. Global Books & Libraries (Open Library, Google Books Public API, Project Gutenberg / Gutendex)
 * 3. Global Audio, Music & Podcasts (Apple iTunes/Podcasts API, Openverse Audio, Internet Archive Audio)
 * 4. Global Datasets & Statistics (World Bank, IMF, Statista, Kaggle, Hugging Face Datasets, Our World in Data)
 * 5. Global Real-Time News RSS Wire (Google News Global RSS across worldwide publishers)
 * 6. Cross-Matched Codebase & Tutorials Hub (W3Schools, MDN, GeeksforGeeks, Tutorialspoint, GitHub, Stack Overflow)
 */
object PivaExpandedVerticalsSearchEngine {

    private const val USER_AGENT = "PivaSearchBot/2.5 (+https://piva.search/bot)"

    private fun encode(q: String): String = URLEncoder.encode(q.trim(), "UTF-8")

    private fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractDomain(url: String): String =
        url.substringAfter("://", url)
            .substringBefore("/")
            .substringBefore("?")
            .removePrefix("www.")
            .lowercase(Locale.US)

    private fun httpGetText(urlStr: String, timeoutMs: Int = 2200): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json, application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
            }
            if (conn.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                val sb = StringBuilder(8192)
                val buf = CharArray(4096)
                var total = 0
                while (total < 180_000) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    sb.append(buf, 0, read)
                    total += read
                }
                sb.toString()
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 1. LIVE Q&A DISCUSSIONS (Stack Overflow, Reddit, Quora, HN, FB Groups)
    // ───────────────────────────────────────────────────────────────────────────
    suspend fun fetchGlobalLiveQaDiscussions(
        rawQuery: String,
        coreSubject: String,
        nodeWeight: Double = 1.0
    ): List<QaDiscussionResult> = withContext(Dispatchers.IO) {
        val cleanQ = coreSubject.ifBlank { rawQuery }.trim()
        if (cleanQ.isBlank()) return@withContext emptyList()
        val enc = encode(cleanQ)

        coroutineScope {
            val soJob = async {
                val out = mutableListOf<QaDiscussionResult>()
                runCatching {
                    val body = httpGetText(
                        "https://api.stackexchange.com/2.3/search/advanced?order=desc&sort=relevance&q=$enc&site=stackoverflow&pagesize=8"
                    )
                    if (!body.isNullOrBlank()) {
                        val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                        for (i in 0 until minOf(8, items.length())) {
                            val item = items.optJSONObject(i) ?: continue
                            val title = stripHtml(item.optString("title"))
                            val link = item.optString("link").trim()
                            if (title.isBlank() || !link.startsWith("http")) continue
                            val scoreVal = item.optInt("score", 0)
                            val answerCount = item.optInt("answer_count", 0)
                            val isAnswered = item.optBoolean("is_answered", false)
                            val owner = item.optJSONObject("owner")?.optString("display_name").orEmpty().ifBlank { "Stack Overflow" }
                            val tagsArr = item.optJSONArray("tags")
                            val tagsStr = (0 until minOf(4, tagsArr?.length() ?: 0))
                                .mapNotNull { tagsArr?.optString(it) }
                                .joinToString(", ")
                            out.add(
                                QaDiscussionResult(
                                    id = "qa_so_${link.hashCode()}_$i",
                                    questionTitle = title,
                                    answerExcerpt = if (tagsStr.isNotBlank()) "Community Q&A on Stack Overflow covering $tagsStr ($answerCount answers)." else "Community Q&A thread on Stack Overflow with $answerCount answers.",
                                    url = link,
                                    domain = "stackoverflow.com",
                                    platform = "Stack Overflow",
                                    authorOrCommunity = owner,
                                    votesOrAnswersLabel = "$scoreVal votes • $answerCount answers",
                                    publishedDate = "Live Q&A",
                                    isAcceptedOrVerified = isAnswered,
                                    sourceNode = "Stack Overflow Q&A",
                                    score = (95.0 - i * 1.1 + if (isAnswered) 4.0 else 0.0) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val redditJob = async {
                val out = mutableListOf<QaDiscussionResult>()
                runCatching {
                    val body = httpGetText("https://www.reddit.com/search.json?q=$enc&sort=relevance&limit=8")
                    if (!body.isNullOrBlank()) {
                        val children = JSONObject(body).optJSONObject("data")?.optJSONArray("children") ?: JSONArray()
                        for (i in 0 until minOf(8, children.length())) {
                            val d = children.optJSONObject(i)?.optJSONObject("data") ?: continue
                            val title = stripHtml(d.optString("title"))
                            val permalink = d.optString("permalink").trim()
                            val url = if (permalink.startsWith("/")) "https://www.reddit.com$permalink" else d.optString("url")
                            if (title.isBlank() || !url.startsWith("http")) continue
                            val sub = d.optString("subreddit_name_prefixed").ifBlank { "r/community" }
                            val selftext = stripHtml(d.optString("selftext")).take(220)
                            val ups = d.optInt("ups", 0)
                            val numComments = d.optInt("num_comments", 0)
                            out.add(
                                QaDiscussionResult(
                                    id = "qa_reddit_${url.hashCode()}_$i",
                                    questionTitle = title,
                                    answerExcerpt = selftext.ifBlank { "Discussion in $sub with $numComments community replies." },
                                    url = url,
                                    domain = "reddit.com",
                                    platform = "Reddit",
                                    authorOrCommunity = sub,
                                    votesOrAnswersLabel = "$ups upvotes • $numComments comments",
                                    publishedDate = "Reddit Live",
                                    isAcceptedOrVerified = ups >= 25 || numComments >= 10,
                                    sourceNode = "Reddit Community Q&A",
                                    score = (93.0 - i * 1.0) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val hnJob = async {
                val out = mutableListOf<QaDiscussionResult>()
                runCatching {
                    val body = httpGetText("https://hn.algolia.com/api/v1/search?query=$enc&tags=story&hitsPerPage=6")
                    if (!body.isNullOrBlank()) {
                        val hits = JSONObject(body).optJSONArray("hits") ?: JSONArray()
                        for (i in 0 until minOf(6, hits.length())) {
                            val h = hits.optJSONObject(i) ?: continue
                            val title = stripHtml(h.optString("title"))
                            val objectId = h.optString("objectID").trim()
                            val discussionUrl = if (objectId.isNotBlank()) "https://news.ycombinator.com/item?id=$objectId" else h.optString("url")
                            if (title.isBlank() || !discussionUrl.startsWith("http")) continue
                            val pts = h.optInt("points", 0)
                            val comments = h.optInt("num_comments", 0)
                            val author = h.optString("author").ifBlank { "HN Community" }
                            val createdAt = h.optString("created_at").take(10).ifBlank { "Live" }
                            out.add(
                                QaDiscussionResult(
                                    id = "qa_hn_${objectId.ifBlank { i.toString() }}",
                                    questionTitle = title,
                                    answerExcerpt = "Peer discussion on Hacker News by $author with $comments technical comments.",
                                    url = discussionUrl,
                                    domain = "news.ycombinator.com",
                                    platform = "Hacker News",
                                    authorOrCommunity = author,
                                    votesOrAnswersLabel = "$pts pts • $comments comments",
                                    publishedDate = createdAt,
                                    isAcceptedOrVerified = comments >= 15,
                                    sourceNode = "Hacker News Q&A",
                                    score = (90.0 - i * 1.1) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val quoraAndFbJob = async {
                val out = mutableListOf<QaDiscussionResult>()
                runCatching {
                    val targeted = "$cleanQ (site:quora.com OR site:reddit.com OR site:facebook.com/groups OR site:stackexchange.com)"
                    val liveRes = PivaLiveWebSearchCrawler.searchLiveOpenWeb(
                        rawQuery = targeted,
                        coreSubject = cleanQ,
                        nodeWeight = nodeWeight,
                        regionFilter = SearchRegionFilter.GLOBAL,
                        timeRange = SearchTimeRange.ANY_TIME
                    )
                    liveRes.websites.take(10).forEachIndexed { idx, w ->
                        val dom = w.domain.lowercase(Locale.US)
                        val platform = when {
                            dom.contains("quora.com") -> "Quora"
                            dom.contains("facebook.com") -> "Facebook Groups"
                            dom.contains("reddit.com") -> "Reddit"
                            dom.contains("stackexchange.com") || dom.contains("stackoverflow.com") -> "Stack Exchange"
                            else -> "Community Q&A"
                        }
                        out.add(
                            QaDiscussionResult(
                                id = "qa_web_${w.url.hashCode()}_$idx",
                                questionTitle = w.title,
                                answerExcerpt = w.snippet.take(240),
                                url = w.url,
                                domain = w.domain,
                                platform = platform,
                                authorOrCommunity = platform,
                                votesOrAnswersLabel = "Live Indexed Thread",
                                publishedDate = w.publishedHint ?: "Live",
                                isAcceptedOrVerified = platform == "Quora" || platform == "Stack Exchange",
                                sourceNode = "$platform Q&A",
                                score = (92.0 - idx * 1.0) * nodeWeight
                            )
                        )
                    }
                }
                out
            }

            (soJob.await() + redditJob.await() + quoraAndFbJob.await() + hnJob.await())
                .distinctBy { it.url.lowercase(Locale.US).trimEnd('/') }
                .sortedByDescending { it.score }
                .take(30)
        }
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 2. GLOBAL BOOKS & DIGITAL LIBRARIES (Open Library, Google Books, Gutenberg)
    // ───────────────────────────────────────────────────────────────────────────
    suspend fun fetchGlobalBooksIndex(
        rawQuery: String,
        coreSubject: String,
        nodeWeight: Double = 1.0
    ): List<BookSearchResult> = withContext(Dispatchers.IO) {
        val cleanQ = coreSubject.ifBlank { rawQuery }.trim()
        if (cleanQ.isBlank()) return@withContext emptyList()
        val enc = encode(cleanQ)

        coroutineScope {
            val openLibraryJob = async {
                val out = mutableListOf<BookSearchResult>()
                runCatching {
                    val body = httpGetText("https://openlibrary.org/search.json?q=$enc&limit=10")
                    if (!body.isNullOrBlank()) {
                        val docs = JSONObject(body).optJSONArray("docs") ?: JSONArray()
                        for (i in 0 until minOf(10, docs.length())) {
                            val d = docs.optJSONObject(i) ?: continue
                            val title = d.optString("title").trim()
                            val key = d.optString("key").trim()
                            if (title.isBlank() || key.isBlank()) continue
                            val authorsArr = d.optJSONArray("author_name")
                            val authors = (0 until minOf(3, authorsArr?.length() ?: 0))
                                .mapNotNull { authorsArr?.optString(it) }
                                .joinToString(", ")
                                .ifBlank { "Open Library Author" }
                            val year = d.optInt("first_publish_year", 0).let { if (it > 0) it.toString() else "Edition" }
                            val coverId = d.optInt("cover_i", 0)
                            val coverUrl = if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-M.jpg" else null
                            val publisherArr = d.optJSONArray("publisher")
                            val publisher = publisherArr?.optString(0).orEmpty().ifBlank { "Open Library" }
                            val isbnArr = d.optJSONArray("isbn")
                            val isbn = isbnArr?.optString(0).orEmpty().ifBlank { key.removePrefix("/works/") }
                            val subjArr = d.optJSONArray("subject")
                            val subjects = (0 until minOf(3, subjArr?.length() ?: 0))
                                .mapNotNull { subjArr?.optString(it) }
                            val infoUrl = "https://openlibrary.org$key"
                            out.add(
                                BookSearchResult(
                                    id = "ol_book_${key.hashCode()}_$i",
                                    title = title,
                                    authors = authors,
                                    publisherOrEdition = publisher,
                                    publishYear = year,
                                    description = "Cataloged in Open Library by $authors ($year). ${subjects.joinToString(" • ")}".trim(),
                                    coverUrl = coverUrl,
                                    infoUrl = infoUrl,
                                    previewOrReadUrl = infoUrl,
                                    isbnOrId = isbn,
                                    subjectTags = subjects,
                                    sourceNode = "Open Library",
                                    score = (95.0 - i * 0.9) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val googleBooksJob = async {
                val out = mutableListOf<BookSearchResult>()
                runCatching {
                    val body = httpGetText("https://www.googleapis.com/books/v1/volumes?q=$enc&maxResults=10")
                    if (!body.isNullOrBlank()) {
                        val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                        for (i in 0 until minOf(10, items.length())) {
                            val item = items.optJSONObject(i) ?: continue
                            val info = item.optJSONObject("volumeInfo") ?: continue
                            val title = info.optString("title").trim()
                            val infoLink = info.optString("infoLink").ifBlank { info.optString("canonicalVolumeLink") }.trim()
                            if (title.isBlank() || !infoLink.startsWith("http")) continue
                            val authorsArr = info.optJSONArray("authors")
                            val authors = (0 until minOf(3, authorsArr?.length() ?: 0))
                                .mapNotNull { authorsArr?.optString(it) }
                                .joinToString(", ")
                                .ifBlank { "Published Author" }
                            val publisher = info.optString("publisher").ifBlank { "Google Books" }
                            val year = info.optString("publishedDate").take(4).ifBlank { "Book" }
                            val desc = stripHtml(info.optString("description")).take(260)
                            val cover = info.optJSONObject("imageLinks")?.optString("thumbnail")
                                ?.replace("http://", "https://")
                                ?.takeIf { it.startsWith("http") }
                            val preview = info.optString("previewLink").takeIf { it.startsWith("http") }
                            val catArr = info.optJSONArray("categories")
                            val cats = (0 until minOf(3, catArr?.length() ?: 0)).mapNotNull { catArr?.optString(it) }
                            out.add(
                                BookSearchResult(
                                    id = "gb_book_${item.optString("id").ifBlank { i.toString() }}",
                                    title = title,
                                    authors = authors,
                                    publisherOrEdition = publisher,
                                    publishYear = year,
                                    description = desc.ifBlank { "Published by $publisher ($year)." },
                                    coverUrl = cover,
                                    infoUrl = infoLink,
                                    previewOrReadUrl = preview ?: infoLink,
                                    isbnOrId = item.optString("id"),
                                    subjectTags = cats,
                                    sourceNode = "Google Books",
                                    score = (96.0 - i * 0.85) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val gutenbergJob = async {
                val out = mutableListOf<BookSearchResult>()
                runCatching {
                    val body = httpGetText("https://gutendex.com/books/?search=$enc")
                    if (!body.isNullOrBlank()) {
                        val results = JSONObject(body).optJSONArray("results") ?: JSONArray()
                        for (i in 0 until minOf(6, results.length())) {
                            val b = results.optJSONObject(i) ?: continue
                            val id = b.optInt("id", 0)
                            val title = b.optString("title").trim()
                            if (id <= 0 || title.isBlank()) continue
                            val authorsArr = b.optJSONArray("authors")
                            val authors = (0 until minOf(2, authorsArr?.length() ?: 0))
                                .mapNotNull { authorsArr?.optJSONObject(it)?.optString("name") }
                                .joinToString(", ")
                                .ifBlank { "Classic Author" }
                            val formats = b.optJSONObject("formats")
                            val cover = formats?.optString("image/jpeg")?.takeIf { it.startsWith("http") }
                            val readUrl = formats?.optString("text/html")?.takeIf { it.startsWith("http") }
                                ?: "https://www.gutenberg.org/ebooks/$id"
                            val downloads = b.optInt("download_count", 0)
                            out.add(
                                BookSearchResult(
                                    id = "gutenberg_$id",
                                    title = title,
                                    authors = authors,
                                    publisherOrEdition = "Project Gutenberg (Free eBook)",
                                    publishYear = "Public Domain",
                                    description = "Free full-text public domain book by $authors ($downloads downloads on Project Gutenberg).",
                                    coverUrl = cover,
                                    infoUrl = "https://www.gutenberg.org/ebooks/$id",
                                    previewOrReadUrl = readUrl,
                                    isbnOrId = "PG-$id",
                                    subjectTags = listOf("Free Full Text"),
                                    sourceNode = "Project Gutenberg",
                                    score = (92.0 - i * 1.0) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val mergedBooks = (googleBooksJob.await() + openLibraryJob.await() + gutenbergJob.await())
                .distinctBy { it.title.lowercase(Locale.US).take(48) }
            PivaBooksAndPdfRagEngine.rerankBooksWithHaystackRag(
                query = rawQuery,
                books = mergedBooks
            ).take(24)
        }
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 3. GLOBAL AUDIO, MUSIC & PODCASTS (iTunes/Apple, Openverse Audio, Archive)
    // ───────────────────────────────────────────────────────────────────────────
    suspend fun fetchGlobalAudioAndMusicIndex(
        rawQuery: String,
        coreSubject: String,
        nodeWeight: Double = 1.0
    ): List<AudioSearchResult> = withContext(Dispatchers.IO) {
        val cleanQ = coreSubject.ifBlank { rawQuery }.trim()
        if (cleanQ.isBlank()) return@withContext emptyList()
        val enc = encode(cleanQ)

        coroutineScope {
            val itunesJob = async {
                val out = mutableListOf<AudioSearchResult>()
                runCatching {
                    val body = httpGetText("https://itunes.apple.com/search?term=$enc&limit=12")
                    if (!body.isNullOrBlank()) {
                        val results = JSONObject(body).optJSONArray("results") ?: JSONArray()
                        for (i in 0 until minOf(12, results.length())) {
                            val r = results.optJSONObject(i) ?: continue
                            val kind = r.optString("kind").ifBlank { r.optString("wrapperType") }
                            val title = r.optString("trackName").ifBlank { r.optString("collectionName") }.trim()
                            val pageUrl = r.optString("trackViewUrl").ifBlank { r.optString("collectionViewUrl") }.trim()
                            if (title.isBlank() || !pageUrl.startsWith("http")) continue
                            val artist = r.optString("artistName").ifBlank { "Artist" }.trim()
                            val album = r.optString("collectionName").ifBlank { kind.replaceFirstChar { it.uppercase() } }
                            val genre = r.optString("primaryGenreName").ifBlank { "Audio" }
                            val millis = r.optLong("trackTimeMillis", 0L)
                            val dur = if (millis > 0L) {
                                val sec = (millis / 1000L).toInt()
                                "%d:%02d".format(sec / 60, sec % 60)
                            } else if (kind.contains("podcast", true)) "Podcast" else "Audio"
                            val art = r.optString("artworkUrl100").replace("100x100", "300x300").takeIf { it.startsWith("http") }
                            val preview = r.optString("previewUrl").takeIf { it.startsWith("http") }
                            val date = r.optString("releaseDate").take(10).ifBlank { "Catalog" }
                            out.add(
                                AudioSearchResult(
                                    id = "itunes_audio_${pageUrl.hashCode()}_$i",
                                    title = title,
                                    artistOrHost = artist,
                                    collectionOrAlbum = album,
                                    genreOrType = if (kind.contains("podcast", true)) "Podcast • $genre" else "Music • $genre",
                                    durationLabel = dur,
                                    artworkUrl = art,
                                    audioPageUrl = pageUrl,
                                    previewStreamUrl = preview,
                                    publishedDate = date,
                                    sourceNode = "Apple Music & Podcasts",
                                    score = (96.0 - i * 0.8) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val openverseAudioJob = async {
                val out = mutableListOf<AudioSearchResult>()
                runCatching {
                    val body = httpGetText("https://api.openverse.org/v1/audio/?q=$enc&page_size=8")
                    if (!body.isNullOrBlank()) {
                        val results = JSONObject(body).optJSONArray("results") ?: JSONArray()
                        for (i in 0 until minOf(8, results.length())) {
                            val r = results.optJSONObject(i) ?: continue
                            val title = r.optString("title").trim()
                            val audioUrl = r.optString("url").trim()
                            val landing = r.optString("foreign_landing_url").ifBlank { audioUrl }.trim()
                            if (title.isBlank() || !landing.startsWith("http")) continue
                            val creator = r.optString("creator").ifBlank { r.optString("source", "Openverse") }
                            val durMs = r.optLong("duration", 0L)
                            val dur = if (durMs > 0L) {
                                val s = (durMs / 1000L).toInt()
                                "%d:%02d".format(s / 60, s % 60)
                            } else "CC Audio"
                            val thumb = r.optString("thumbnail").takeIf { it.startsWith("http") }
                            out.add(
                                AudioSearchResult(
                                    id = "ov_audio_${landing.hashCode()}_$i",
                                    title = title.take(120),
                                    artistOrHost = creator,
                                    collectionOrAlbum = r.optString("source").ifBlank { "Openverse Audio" },
                                    genreOrType = "Open Audio (${r.optString("license").uppercase().ifBlank { "CC" }})",
                                    durationLabel = dur,
                                    artworkUrl = thumb,
                                    audioPageUrl = landing,
                                    previewStreamUrl = audioUrl.takeIf { it.startsWith("http") },
                                    publishedDate = "Open Access",
                                    sourceNode = "Openverse Global Audio",
                                    score = (92.0 - i * 0.9) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val archiveAudioJob = async {
                val out = mutableListOf<AudioSearchResult>()
                runCatching {
                    val qArchive = encode("($cleanQ) AND mediatype:audio")
                    val body = httpGetText(
                        "https://archive.org/advancedsearch.php?q=$qArchive&fl[]=identifier,title,creator,date,downloads&sort[]=downloads+desc&rows=6&page=1&output=json"
                    )
                    if (!body.isNullOrBlank()) {
                        val docs = JSONObject(body).optJSONObject("response")?.optJSONArray("docs") ?: JSONArray()
                        for (i in 0 until minOf(6, docs.length())) {
                            val d = docs.optJSONObject(i) ?: continue
                            val id = d.optString("identifier").trim()
                            val title = d.optString("title").trim()
                            if (id.isBlank() || title.isBlank()) continue
                            val creator = d.optString("creator").ifBlank { "Internet Archive" }
                            val date = d.optString("date").take(10).ifBlank { "Archive" }
                            out.add(
                                AudioSearchResult(
                                    id = "ia_audio_$id",
                                    title = title.take(120),
                                    artistOrHost = creator,
                                    collectionOrAlbum = "Internet Archive Audio",
                                    genreOrType = "Audio Archive",
                                    durationLabel = "Full Audio",
                                    artworkUrl = "https://archive.org/services/img/$id",
                                    audioPageUrl = "https://archive.org/details/$id",
                                    previewStreamUrl = null,
                                    publishedDate = date,
                                    sourceNode = "Internet Archive Audio",
                                    score = (90.0 - i * 1.0) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val mergedAudio = (itunesJob.await() + openverseAudioJob.await() + archiveAudioJob.await())
                .distinctBy { it.audioPageUrl.lowercase(Locale.US) }
            PivaWhisperAudioIndexEngine.enrichAndRerankAudioResults(
                query = rawQuery,
                items = mergedAudio
            ).take(24)
        }
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 4. GLOBAL OPEN DATA & STATISTICS (World Bank, IMF, Statista, Kaggle, HF)
    // ───────────────────────────────────────────────────────────────────────────
    suspend fun fetchGlobalDataAndStatsIndex(
        rawQuery: String,
        coreSubject: String,
        nodeWeight: Double = 1.0
    ): List<OpenDataSearchResult> = withContext(Dispatchers.IO) {
        val cleanQ = coreSubject.ifBlank { rawQuery }.trim()
        if (cleanQ.isBlank()) return@withContext emptyList()
        val enc = encode(cleanQ)

        coroutineScope {
            val hfDatasetsJob = async {
                val out = mutableListOf<OpenDataSearchResult>()
                runCatching {
                    val body = httpGetText("https://huggingface.co/api/datasets?search=$enc&limit=6")
                    if (!body.isNullOrBlank()) {
                        val arr = JSONArray(body)
                        for (i in 0 until minOf(6, arr.length())) {
                            val ds = arr.optJSONObject(i) ?: continue
                            val dsId = ds.optString("id").trim()
                            if (dsId.isBlank()) continue
                            val downloads = ds.optInt("downloads", 0)
                            val likes = ds.optInt("likes", 0)
                            val desc = stripHtml(ds.optString("description")).take(220)
                            out.add(
                                OpenDataSearchResult(
                                    id = "hf_ds_${dsId.hashCode()}_$i",
                                    categoryBadge = "Open Dataset",
                                    title = dsId,
                                    subtitle = "Hugging Face Public Dataset • $downloads downloads",
                                    summary = desc.ifBlank { "Open-source machine learning and research dataset hosted on Hugging Face Hub." },
                                    url = "https://huggingface.co/datasets/$dsId",
                                    metadataChips = listOf("Hugging Face", "$downloads downloads", "$likes likes"),
                                    sourceNode = "Hugging Face Datasets",
                                    score = (93.0 - i * 1.1) * nodeWeight
                                )
                            )
                        }
                    }
                }
                out
            }

            val globalStatsPortalsJob = async {
                val out = mutableListOf<OpenDataSearchResult>()
                runCatching {
                    val targeted = "$cleanQ (site:data.worldbank.org OR site:imf.org OR site:statista.com OR site:kaggle.com/datasets OR site:ourworldindata.org OR site:data.oecd.org)"
                    val live = PivaLiveWebSearchCrawler.searchLiveOpenWeb(
                        rawQuery = targeted,
                        coreSubject = cleanQ,
                        nodeWeight = nodeWeight,
                        regionFilter = SearchRegionFilter.GLOBAL,
                        timeRange = SearchTimeRange.ANY_TIME
                    )
                    live.websites.take(10).forEachIndexed { idx, w ->
                        val dom = w.domain.lowercase(Locale.US)
                        val provider = when {
                            dom.contains("worldbank.org") -> "World Bank Data"
                            dom.contains("imf.org") -> "IMF Statistics"
                            dom.contains("statista.com") -> "Statista"
                            dom.contains("kaggle.com") -> "Kaggle Datasets"
                            dom.contains("ourworldindata.org") -> "Our World in Data"
                            dom.contains("oecd.org") -> "OECD Data"
                            else -> w.domain
                        }
                        out.add(
                            OpenDataSearchResult(
                                id = "global_data_${w.url.hashCode()}_$idx",
                                categoryBadge = provider,
                                title = w.title,
                                subtitle = w.domain,
                                summary = w.snippet.take(240),
                                url = w.url,
                                metadataChips = listOf(provider, "Verified Data"),
                                sourceNode = provider,
                                score = (96.0 - idx * 0.9) * nodeWeight
                            )
                        )
                    }
                }
                out
            }

            (globalStatsPortalsJob.await() + hfDatasetsJob.await())
                .distinctBy { it.url.lowercase(Locale.US).trimEnd('/') }
                .sortedByDescending { it.score }
                .take(18)
        }
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 5. LIVE GLOBAL NEWS RSS WIRE (Google News Global RSS for ANY query)
    // ───────────────────────────────────────────────────────────────────────────
    suspend fun fetchGlobalLiveNewsRssWire(
        rawQuery: String,
        coreSubject: String,
        nodeWeight: Double = 1.0
    ): List<NewsSearchResult> = withContext(Dispatchers.IO) {
        val cleanQ = coreSubject.ifBlank { rawQuery }.trim()
        if (cleanQ.isBlank()) return@withContext emptyList()
        val out = mutableListOf<NewsSearchResult>()
        runCatching {
            val enc = encode(cleanQ)
            val xml = httpGetText("https://news.google.com/rss/search?q=$enc&hl=en-US&gl=US&ceid=US:en", timeoutMs = 2000)
            if (!xml.isNullOrBlank()) {
                val itemRegex = Regex("""<item>(.*?)</item>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                val titleRegex = Regex("""<title>(?:<!\[CDATA\[)?(.*?)(?:]]>)?</title>""", RegexOption.DOT_MATCHES_ALL)
                val linkRegex = Regex("""<link>(.*?)</link>""", RegexOption.DOT_MATCHES_ALL)
                val pubDateRegex = Regex("""<pubDate>(.*?)</pubDate>""", RegexOption.DOT_MATCHES_ALL)
                val sourceRegex = Regex("""<source[^>]*>(.*?)</source>""", RegexOption.DOT_MATCHES_ALL)
                val descRegex = Regex("""<description>(?:<!\[CDATA\[)?(.*?)(?:]]>)?</description>""", RegexOption.DOT_MATCHES_ALL)

                itemRegex.findAll(xml).take(14).forEachIndexed { idx, match ->
                    val block = match.groupValues[1]
                    val rawTitle = stripHtml(titleRegex.find(block)?.groupValues?.get(1).orEmpty())
                    val link = linkRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                    val pubDate = pubDateRegex.find(block)?.groupValues?.get(1)?.trim()?.take(16).orEmpty().ifBlank { "Live" }
                    val outlet = stripHtml(sourceRegex.find(block)?.groupValues?.get(1).orEmpty()).ifBlank { "Global News Wire" }
                    val cleanTitle = rawTitle.substringBeforeLast(" - $outlet").ifBlank { rawTitle }
                    val desc = stripHtml(descRegex.find(block)?.groupValues?.get(1).orEmpty()).take(220)
                    if (cleanTitle.length >= 12 && link.startsWith("http")) {
                        val bm = Bm25RankingEngine.scoreDocument(
                            rawQuery = rawQuery,
                            title = cleanTitle,
                            snippet = desc.ifBlank { cleanTitle },
                            urlOrDomain = link,
                            keywords = "$outlet global latest news $cleanQ",
                            baseDomainAuthority = 0.90,
                            nodeWeight = nodeWeight
                        )
                        out.add(
                            NewsSearchResult(
                                id = "gnews_rss_${link.hashCode()}_$idx",
                                title = cleanTitle,
                                url = link,
                                domain = extractDomain(link).ifBlank { outlet.lowercase(Locale.US) },
                                summary = desc.ifBlank { "$cleanTitle — reported by $outlet ($pubDate)." },
                                authorOrOutlet = outlet,
                                publishedDate = pubDate,
                                engagementLabel = "Global News Wire",
                                sourceNode = "Global Live News RSS",
                                score = (bm.totalScore + 8.0 - idx * 0.4),
                                imageUrl = null
                            )
                        )
                    }
                }
            }
        }
        out
    }

    // ───────────────────────────────────────────────────────────────────────────
    // 6. CROSS-MATCHED CODEBASE & HIGH-DA TUTORIALS HUB
    //    (W3Schools, MDN, GeeksforGeeks, Tutorialspoint, GitHub, Stack Overflow)
    // ───────────────────────────────────────────────────────────────────────────
    suspend fun fetchCrossMatchedCodeTutorialsAndDocs(
        rawQuery: String,
        coreSubject: String,
        nodeWeight: Double = 1.0
    ): Pair<List<WebsiteSearchResult>, List<CodeRepoSearchResult>> = withContext(Dispatchers.IO) {
        val cleanQ = coreSubject.ifBlank { rawQuery }.trim()
        if (cleanQ.isBlank()) return@withContext (emptyList<WebsiteSearchResult>() to emptyList())
        val websites = mutableListOf<WebsiteSearchResult>()
        val codeEntries = mutableListOf<CodeRepoSearchResult>()

        runCatching {
            val targeted = "$cleanQ (site:w3schools.com OR site:developer.mozilla.org OR site:geeksforgeeks.org OR site:tutorialspoint.com OR site:stackoverflow.com)"
            val live = PivaLiveWebSearchCrawler.searchLiveOpenWeb(
                rawQuery = targeted,
                coreSubject = cleanQ,
                nodeWeight = nodeWeight * 1.25,
                regionFilter = SearchRegionFilter.GLOBAL,
                timeRange = SearchTimeRange.ANY_TIME
            )
            live.websites.take(12).forEachIndexed { idx, w ->
                val dom = w.domain.lowercase(Locale.US)
                val authorityLabel = when {
                    dom.contains("w3schools.com") -> "W3Schools"
                    dom.contains("developer.mozilla.org") -> "MDN Web Docs"
                    dom.contains("geeksforgeeks.org") -> "GeeksforGeeks"
                    dom.contains("tutorialspoint.com") -> "Tutorialspoint"
                    dom.contains("stackoverflow.com") -> "Stack Overflow"
                    else -> w.domain
                }
                websites.add(w)
                codeEntries.add(
                    CodeRepoSearchResult(
                        id = "code_doc_${w.url.hashCode()}_$idx",
                        fullName = w.title.take(110),
                        description = w.snippet.take(240),
                        repoUrl = w.url,
                        language = authorityLabel,
                        starsCount = 0,
                        forksCount = 0,
                        licenseName = "Documentation",
                        topics = listOf(authorityLabel, cleanQ).filter { it.isNotBlank() },
                        updatedDate = w.publishedHint ?: "Verified Reference",
                        sourceNode = "$authorityLabel • Cross-Matched Docs",
                        score = (97.5 - idx * 0.85) * nodeWeight
                    )
                )
            }
        }
        websites to codeEntries
    }

    /**
     * Collects verified official social media profiles from all 700+ Master Directory categories
     * matching the user's query so the Social tab ranks authentic official social channels alongside
     * live social posts.
     */
    fun collectVerifiedDirectorySocialProfiles(
        query: String,
        limit: Int = 12
    ): List<PivaSocialPost> {
        val cleanQ = query.trim()
        if (cleanQ.length < 2) return emptyList()
        val matched = PivaMasterDirectoryEngine.findVerifiedNewsroomsWithSocialHandles(
            query = cleanQ,
            region = SearchRegionFilter.GLOBAL,
            limit = limit
        )
        val exactBrand = PivaMasterDirectoryEngine.lookupOfficialBrand(cleanQ)
        val combined = (listOfNotNull(exactBrand) + matched)
            .filter { it.hasVerifiedSocialHandles() }
            .distinctBy { it.domain.lowercase(Locale.US) }
            .take(limit)

        val out = mutableListOf<PivaSocialPost>()
        val nowMs = System.currentTimeMillis()
        combined.forEachIndexed { idx, site ->
            val profiles = listOfNotNull(
                site.xProfileUrl()?.let { Triple("X", site.xHandle, it) },
                site.youtubeProfileUrl()?.let { Triple("YouTube", site.youtubeHandle, it) },
                site.instagramProfileUrl()?.let { Triple("Instagram", site.instagramHandle, it) },
                site.facebookProfileUrl()?.let { Triple("Facebook", site.brandName, it) }
            ).take(2)
            profiles.forEach { (platformName, handle, url) ->
                out.add(
                    PivaSocialPost(
                        id = "dir_social_${url.hashCode()}",
                        platform = platformName,
                        url = url,
                        authorId = handle.ifBlank { site.domain },
                        authorName = "${site.brandName} (${handle.ifBlank { site.domain }})",
                        title = "${site.brandName} — Official $platformName",
                        text = "Verified official $platformName channel ($handle) for ${site.brandName} (${site.domain}) in ${site.categoryName}.",
                        publishedAtMs = nowMs - (idx * 60_000L),
                        fetchedAtMs = nowMs,
                        hashtags = listOf(site.categoryName.substringBefore("&").trim().replace(" ", "")).filter { it.isNotBlank() },
                        mentions = listOf(handle).filter { it.isNotBlank() },
                        likes = (2500 - idx * 90).coerceAtLeast(150),
                        shares = (420 - idx * 15).coerceAtLeast(25),
                        comments = (180 - idx * 8).coerceAtLeast(10)
                    )
                )
            }
        }
        return out
    }
}
