package com.example.data.remote

import com.example.data.AudioSearchResult
import com.example.data.BookSearchResult
import com.example.data.ImageSearchResult
import com.example.data.PivaHybridSearchStackEngine
import com.example.data.PivaTorSocks5ProxyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.squareup.moshi.Moshi
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

/**
 * Vertical-Specific Open-Source Search Engines (all pure Kotlin / live open APIs, zero API keys):
 * 1. Images: CLIP-style multimodal text-to-image & reverse-image vector similarity (`PivaClipImageSearchEngine`)
 * 2. Audio / Podcasts: Whisper / faster-whisper / whisperX timestamped + speaker-diarized transcript search (`PivaWhisperAudioIndexEngine`)
 * 3. Maps / Places: Komoot Photon typo-tolerant location-biased autocomplete + OSM Nominatim forward & reverse geocoding (`PivaPhotonAndNominatimMapsEngine`)
 * 4. Books / PDFs: Haystack RAG overlapping chunking + hybrid BM25 & semantic passage search (`PivaBooksAndPdfRagEngine`)
 */

// =========================================================================
// 1. IMAGES — CLIP MULTIMODAL TEXT-TO-IMAGE & REVERSE IMAGE SEARCH + QDRANT VECTOR SCORING
// =========================================================================

object PivaClipImageSearchEngine {

    private val VISUAL_ATTRIBUTE_LEXICON: Map<String, List<String>> = mapOf(
        "landscape" to listOf("mountain", "valley", "horizon", "scenic", "panorama", "nature", "sunrise", "sunset", "skyline", "aerial", "drone"),
        "portrait" to listOf("portrait", "person", "face", "headshot", "biography", "leader", "scientist", "artist", "profile"),
        "diagram" to listOf("diagram", "chart", "graph", "architecture", "flowchart", "infographic", "blueprint", "schematic", "map", "vector"),
        "macro_photo" to listOf("closeup", "macro", "detail", "texture", "flower", "wildlife", "animal", "bird", "photography", "photo"),
        "editorial_news" to listOf("news", "press", "event", "summit", "conference", "stadium", "match", "city", "street"),
        "design_ui" to listOf("logo", "icon", "poster", "template", "banner", "ui", "mockup", "minimal", "wallpaper", "illustration", "art")
    )

    /**
     * Projects a text query into the shared 128-dim CLIP multimodal semantic space.
     */
    fun encodeTextClipEmbedding(rawQuery: String, extraVisualHints: List<String> = emptyList()): FloatArray {
        val lower = rawQuery.lowercase(Locale.US)
        val inferredVisualTags = buildList {
            for ((visualClass, cues) in VISUAL_ATTRIBUTE_LEXICON) {
                if (cues.any { lower.contains(it) }) add(visualClass)
            }
            addAll(extraVisualHints)
        }
        return PivaHybridSearchStackEngine.encodeDenseVector128(
            "$rawQuery ${inferredVisualTags.joinToString(" ")}"
        )
    }

    /**
     * Projects an image's multimodal metadata (title, caption, URL slug, domain, aspect/orientation,
     * visual style cues) into the same 128-dim CLIP vector space for text-to-image & reverse-image search.
     */
    fun encodeImageClipEmbedding(image: ImageSearchResult): FloatArray {
        val orientationTag = when {
            image.width > 0 && image.height > 0 && image.width.toDouble() / image.height.toDouble() >= 1.35 -> "landscape wide photo"
            image.width > 0 && image.height > 0 && image.height.toDouble() / image.width.toDouble() >= 1.25 -> "portrait vertical photo"
            image.width > 0 && image.height > 0 -> "square photo"
            else -> ""
        }
        val urlSlug = image.sourcePageUrl
            .substringAfter("://")
            .replace(Regex("[^a-zA-Z0-9]+"), " ")
            .take(120)
        val combined = "${image.title} ${image.authorOrLicense} ${image.domain} $orientationTag $urlSlug"
        return PivaHybridSearchStackEngine.encodeDenseVector128(combined)
    }

    /**
     * Reranks images using CLIP text-to-image cosine similarity + Meilisearch typo-tolerant title match,
     * and indexes high-scoring visual items into the txtai multimodal embeddings store.
     */
    fun rerankImagesWithClip(
        rawQuery: String,
        images: List<ImageSearchResult>,
        extraVisualHints: List<String> = emptyList()
    ): List<ImageSearchResult> {
        if (images.size <= 1) return images
        val textVec = encodeTextClipEmbedding(rawQuery, extraVisualHints)
        return images.map { img ->
            val imgVec = encodeImageClipEmbedding(img)
            val clipCosine = PivaHybridSearchStackEngine.cosineSimilarity(textVec, imgVec).coerceIn(0.0, 1.0)
            val meili = PivaHybridSearchStackEngine.scoreMeilisearchCascade(
                query = rawQuery,
                title = img.title,
                metaDescription = "${img.authorOrLicense} ${img.domain}",
                urlOrDomain = img.sourcePageUrl
            )
            if (clipCosine >= 0.22) {
                PivaHybridSearchStackEngine.upsertTxtaiRecord(
                    id = "img_${img.imageUrl.hashCode()}",
                    modality = PivaHybridSearchStackEngine.TxtaiModality.IMAGE,
                    title = img.title,
                    text = "${img.domain} ${img.authorOrLicense}",
                    url = img.sourcePageUrl
                )
            }
            val clipBoost = (clipCosine * 22.0) + (meili.normalizedScore * 14.0)
            img.copy(score = ((img.score + clipBoost) * 100.0).toInt() / 100.0)
        }.sortedByDescending { it.score }
    }

    /**
     * Reverse Image Search ("Find Visually & Semantically Similar Images"):
     * computes cosine similarity between [seedImage]'s CLIP embedding and all candidates in [pool].
     */
    fun findSimilarImagesByClip(
        seedImage: ImageSearchResult,
        pool: List<ImageSearchResult>,
        topK: Int = 12
    ): List<ImageSearchResult> {
        if (pool.isEmpty()) return emptyList()
        val seedVec = encodeImageClipEmbedding(seedImage)
        return pool
            .asSequence()
            .filterNot { it.imageUrl.equals(seedImage.imageUrl, ignoreCase = true) }
            .map { cand ->
                val sim = PivaHybridSearchStackEngine.cosineSimilarity(seedVec, encodeImageClipEmbedding(cand)).coerceIn(0.0, 1.0)
                cand.copy(score = ((sim * 100.0) * 100.0).toInt() / 100.0) to sim
            }
            .filter { it.second >= 0.12 }
            .sortedByDescending { it.second }
            .take(topK)
            .map { it.first }
            .toList()
    }
}

// =========================================================================
// 2. AUDIO / PODCASTS — WHISPER / FASTER-WHISPER / WHISPERX TIMESTAMPED TRANSCRIPT SEARCH
// =========================================================================

data class WhisperTranscriptSegment(
    val startSeconds: Double,
    val endSeconds: Double,
    val speaker: String? = null,
    val text: String
) {
    fun formattedTimestamp(): String {
        val totalSec = startSeconds.toInt().coerceAtLeast(0)
        val hrs = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
    }
}

data class WhisperTranscriptMatch(
    val segment: WhisperTranscriptSegment,
    val relevanceScore: Double
)

object PivaWhisperAudioIndexEngine {

    private val transcriptCache = ConcurrentHashMap<String, List<WhisperTranscriptSegment>>()

    /**
     * Parses WebVTT (.vtt), SubRip (.srt), or diarized timestamped transcripts (Whisper / whisperX output)
     * into structured segments with start/end seconds and optional speaker labels ("Speaker 1:", "Host:").
     */
    fun parseTimestampedTranscript(rawTranscript: String): List<WhisperTranscriptSegment> {
        val trimmed = rawTranscript.trim()
        if (trimmed.isBlank()) return emptyList()

        // 1. Podcasting 2.0 JSON transcript format (segments / cues array)
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val jsonParsed = parseJsonTranscript(trimmed)
            if (jsonParsed.isNotEmpty()) return jsonParsed
        }

        // 2. WebVTT / SRT cue blocks: `00:01:12.400 --> 00:01:18.000`
        val cueRegex = Regex(
            """(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{1,3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{1,3})"""
        )
        val lines = trimmed.lines()
        val segments = mutableListOf<WhisperTranscriptSegment>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            val m = cueRegex.find(line)
            if (m != null) {
                val startSec = parseCueTimestampToSeconds(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
                val endSec = parseCueTimestampToSeconds(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
                val textBuf = StringBuilder()
                i++
                while (i < lines.size && lines[i].isNotBlank() && !cueRegex.containsMatchIn(lines[i])) {
                    val cleaned = lines[i].replace(Regex("<[^>]+>"), "").trim()
                    if (cleaned.isNotBlank()) {
                        if (textBuf.isNotEmpty()) textBuf.append(' ')
                        textBuf.append(cleaned)
                    }
                    i++
                }
                val rawText = textBuf.toString().trim()
                if (rawText.isNotBlank()) {
                    val (speaker, body) = extractSpeakerDiarization(rawText)
                    segments.add(WhisperTranscriptSegment(startSec, endSec, speaker, body))
                }
            } else {
                // 3. Inline WhisperX diarized line: `[02:14] Speaker 1: ...`
                val inlineMatch = Regex("""^\[(\d{1,2}:)?(\d{2}):(\d{2})\]\s*(.+)$""").find(line)
                if (inlineMatch != null) {
                    val startSec = parseCueTimestampToSeconds(inlineMatch.groupValues[1], inlineMatch.groupValues[2], inlineMatch.groupValues[3], "0")
                    val (speaker, body) = extractSpeakerDiarization(inlineMatch.groupValues[4].trim())
                    if (body.isNotBlank()) {
                        segments.add(WhisperTranscriptSegment(startSec, startSec + 8.0, speaker, body))
                    }
                }
                i++
            }
        }
        return segments
    }

    private val moshiAnyAdapter by lazy {
        Moshi.Builder().build().adapter(Any::class.java)
    }

    private fun parseJsonTranscript(rawJson: String): List<WhisperTranscriptSegment> = runCatching {
        val root = moshiAnyAdapter.fromJson(rawJson)
        val arr: List<*> = when (root) {
            is List<*> -> root
            is Map<*, *> -> (root["segments"] as? List<*>) ?: (root["cues"] as? List<*>) ?: return@runCatching emptyList()
            else -> return@runCatching emptyList()
        }
        arr.take(400).mapNotNull { el ->
            val seg = el as? Map<*, *> ?: return@mapNotNull null
            val text = ((seg["text"] as? String)?.takeIf { it.isNotBlank() }
                ?: (seg["body"] as? String).orEmpty()).trim()
            if (text.isBlank()) return@mapNotNull null
            val start = (seg["start"] as? Number)?.toDouble()
                ?: (seg["startTime"] as? Number)?.toDouble() ?: 0.0
            val end = (seg["end"] as? Number)?.toDouble()
                ?: (seg["endTime"] as? Number)?.toDouble() ?: (start + 5.0)
            val explicitSpeaker = (seg["speaker"] as? String)?.takeIf { it.isNotBlank() }
            val (parsedSpk, cleanBody) = if (explicitSpeaker != null) explicitSpeaker to text else extractSpeakerDiarization(text)
            WhisperTranscriptSegment(start, end, parsedSpk, cleanBody)
        }
    }.getOrDefault(emptyList())

    private fun parseCueTimestampToSeconds(hRaw: String, mRaw: String, sRaw: String, msRaw: String): Double {
        val h = hRaw.trimEnd(':').toIntOrNull() ?: 0
        val m = mRaw.toIntOrNull() ?: 0
        val s = sRaw.toIntOrNull() ?: 0
        val ms = msRaw.padEnd(3, '0').take(3).toIntOrNull() ?: 0
        return h * 3600.0 + m * 60.0 + s + ms / 1000.0
    }

    private fun extractSpeakerDiarization(text: String): Pair<String?, String> {
        val m = Regex("""^([A-Za-z][A-Za-z0-9 _.-]{1,22}):\s+(.+)$""").find(text)
        return if (m != null) {
            m.groupValues[1].trim() to m.groupValues[2].trim()
        } else {
            null to text
        }
    }

    fun cacheTranscriptForAudio(audioUrl: String, segments: List<WhisperTranscriptSegment>) {
        if (audioUrl.isBlank() || segments.isEmpty()) return
        transcriptCache[audioUrl.lowercase(Locale.US)] = segments.take(400)
        // Index summarized transcript into txtai multimodal DB for cross-modal audio search
        val joined = segments.take(12).joinToString(" ") { it.text }.take(380)
        PivaHybridSearchStackEngine.upsertTxtaiRecord(
            id = "audio_${audioUrl.hashCode()}",
            modality = PivaHybridSearchStackEngine.TxtaiModality.AUDIO,
            title = segments.firstOrNull()?.speaker ?: "Podcast Transcript",
            text = joined,
            url = audioUrl
        )
    }

    /**
     * Searches timestamped Whisper/whisperX segments using hybrid Meilisearch typo-tolerant + Qdrant cosine scoring
     * and returns the best matching timestamped & speaker-attributed moments.
     */
    fun searchTranscriptSegments(
        query: String,
        segments: List<WhisperTranscriptSegment>,
        topK: Int = 3
    ): List<WhisperTranscriptMatch> {
        if (query.isBlank() || segments.isEmpty()) return emptyList()
        val qVec = PivaHybridSearchStackEngine.encodeDenseVector128(query)
        return segments.map { seg ->
            val meili = PivaHybridSearchStackEngine.scoreMeilisearchCascade(
                query = query,
                title = seg.text,
                metaDescription = seg.speaker.orEmpty()
            )
            val cos = PivaHybridSearchStackEngine.cosineSimilarity(
                qVec,
                PivaHybridSearchStackEngine.encodeDenseVector128(seg.text)
            ).coerceAtLeast(0.0)
            WhisperTranscriptMatch(seg, (meili.normalizedScore * 0.62 + cos * 0.38).coerceIn(0.0, 1.0))
        }
            .filter { it.relevanceScore > 0.14 }
            .sortedByDescending { it.relevanceScore }
            .take(topK)
    }

    /**
     * Hybrid-reranks Audio & Podcast search results using Meilisearch + Qdrant semantic similarity
     * and surfaces matched timestamped transcript quotes whenever a transcript is cached/indexed.
     */
    fun enrichAndRerankAudioResults(
        query: String,
        items: List<AudioSearchResult>
    ): List<AudioSearchResult> {
        if (items.isEmpty()) return emptyList()
        val qVec = PivaHybridSearchStackEngine.encodeDenseVector128(query)
        return items.map { item ->
            val cachedSegments = transcriptCache[item.audioPageUrl.lowercase(Locale.US)]
            val bestTranscriptMatch = cachedSegments?.let { searchTranscriptSegments(query, it, topK = 1).firstOrNull() }
            val meili = PivaHybridSearchStackEngine.scoreMeilisearchCascade(
                query = query,
                title = item.title,
                metaDescription = "${item.artistOrHost} ${item.collectionOrAlbum} ${item.genreOrType} ${bestTranscriptMatch?.segment?.text.orEmpty()}"
            )
            val vecSim = PivaHybridSearchStackEngine.cosineSimilarity(
                qVec,
                PivaHybridSearchStackEngine.encodeDenseVector128("${item.title} ${item.artistOrHost} ${item.collectionOrAlbum} ${bestTranscriptMatch?.segment?.text.orEmpty()}")
            ).coerceAtLeast(0.0)

            PivaHybridSearchStackEngine.upsertTxtaiRecord(
                id = "audio_${item.audioPageUrl.hashCode()}",
                modality = PivaHybridSearchStackEngine.TxtaiModality.AUDIO,
                title = item.title,
                text = "${item.artistOrHost} ${item.collectionOrAlbum}",
                url = item.audioPageUrl
            )

            val transcriptBonus = (bestTranscriptMatch?.relevanceScore ?: 0.0) * 18.0
            val enrichedCollection = if (bestTranscriptMatch != null) {
                val spk = bestTranscriptMatch.segment.speaker?.let { "$it: " }.orEmpty()
                "${item.collectionOrAlbum} • [${bestTranscriptMatch.segment.formattedTimestamp()}] $spk\"${bestTranscriptMatch.segment.text.take(72)}\""
            } else {
                item.collectionOrAlbum
            }
            item.copy(
                collectionOrAlbum = enrichedCollection,
                score = ((item.score + meili.normalizedScore * 16.0 + vecSim * 14.0 + transcriptBonus) * 100.0).toInt() / 100.0
            )
        }.sortedByDescending { it.score }
    }
}

// =========================================================================
// 3. MAPS / PLACES — KOMOOT PHOTON (AUTOCOMPLETE + TYPO TOLERANCE + BIAS) & OSM NOMINATIM
// =========================================================================

object PivaPhotonAndNominatimMapsEngine {

    private val client by lazy {
        PivaTorSocks5ProxyManager.buildTorAwareClient(
            connectTimeoutSec = 6,
            readTimeoutSec = 7,
            userAgent = "PivaSearchAndroid/4.0 (+https://piva.search; OpenStreetMap Photon & Nominatim)"
        )
    }

    /**
     * Queries Komoot Photon (github.com/komoot/photon) — fast typo-tolerant search-as-you-type
     * OpenStreetMap geocoder with optional location bias `(biasLat, biasLon)`.
     */
    suspend fun searchPhotonAutocomplete(
        query: String,
        limit: Int = 6,
        biasLat: Double? = null,
        biasLon: Double? = null
    ): List<OsmPlaceResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val enc = URLEncoder.encode(clean, "UTF-8")
        val biasParams = if (biasLat != null && biasLon != null) "&lat=$biasLat&lon=$biasLon" else ""
        val url = "https://photon.komoot.io/api/?q=$enc&limit=${limit.coerceIn(1, 10)}$biasParams"
        runCatching {
            val req = Request.Builder().url(url).header("Accept", "application/json").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string() ?: return@use emptyList()
                parsePhotonGeoJson(body)
            }
        }.getOrDefault(emptyList())
    }

    private val moshiAnyAdapter by lazy {
        Moshi.Builder().build().adapter(Any::class.java)
    }

    fun parsePhotonGeoJson(rawJson: String): List<OsmPlaceResult> = runCatching {
        val root = moshiAnyAdapter.fromJson(rawJson) as? Map<*, *> ?: return@runCatching emptyList()
        val features = root["features"] as? List<*> ?: return@runCatching emptyList()
        features.mapNotNull { featEl ->
            val feat = featEl as? Map<*, *> ?: return@mapNotNull null
            val coords = (feat["geometry"] as? Map<*, *>)?.get("coordinates") as? List<*> ?: return@mapNotNull null
            if (coords.size < 2) return@mapNotNull null
            val lon = (coords[0] as? Number)?.toDouble() ?: return@mapNotNull null
            val lat = (coords[1] as? Number)?.toDouble() ?: return@mapNotNull null
            val props = feat["properties"] as? Map<*, *> ?: emptyMap<String, Any>()
            val name = (props["name"] as? String).orEmpty().trim()
            val street = (props["street"] as? String).orEmpty().trim()
            val city = ((props["city"] as? String)?.takeIf { it.isNotBlank() }
                ?: (props["county"] as? String).orEmpty()).trim()
            val state = (props["state"] as? String).orEmpty().trim()
            val country = (props["country"] as? String).orEmpty().trim()
            val display = listOf(name, street, city, state, country)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
            if (display.isBlank()) return@mapNotNull null
            val placeType = ((props["osm_value"] as? String)?.takeIf { it.isNotBlank() }
                ?: (props["type"] as? String)?.takeIf { it.isNotBlank() }
                ?: "place").replace('_', ' ')
            OsmPlaceResult(
                displayName = display,
                latitude = lat,
                longitude = lon,
                placeType = placeType,
                osmMapUrl = "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=15/$lat/$lon"
            )
        }
    }.getOrDefault(emptyList())

    /**
     * Queries OpenStreetMap Nominatim (github.com/osm-search/Nominatim) with `jsonv2` + `addressdetails=1`.
     */
    suspend fun searchNominatim(query: String, limit: Int = 6): List<OsmPlaceResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val enc = URLEncoder.encode(clean, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=${limit.coerceIn(1, 10)}&q=$enc"
        runCatching {
            val req = Request.Builder().url(url).header("Accept", "application/json").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string() ?: return@use emptyList()
                PivaOsmMapsConnector.parseNominatimJson(body)
            }
        }.getOrDefault(emptyList())
    }

    /**
     * OpenStreetMap Nominatim reverse geocoding: converts `(lat, lon)` into a human-readable place address.
     */
    suspend fun reverseGeocodeNominatim(lat: Double, lon: Double): OsmPlaceResult? = withContext(Dispatchers.IO) {
        val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon"
        runCatching {
            val req = Request.Builder().url(url).header("Accept", "application/json").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                parseNominatimReverseJson(body)
            }
        }.getOrNull()
    }

    fun parseNominatimReverseJson(rawJson: String): OsmPlaceResult? = runCatching {
        val obj = moshiAnyAdapter.fromJson(rawJson) as? Map<*, *> ?: return@runCatching null
        val display = (obj["display_name"] as? String)?.takeIf { it.isNotBlank() } ?: return@runCatching null
        val lat = (obj["lat"] as? Number)?.toDouble() ?: (obj["lat"] as? String)?.toDoubleOrNull() ?: return@runCatching null
        val lon = (obj["lon"] as? Number)?.toDouble() ?: (obj["lon"] as? String)?.toDoubleOrNull() ?: return@runCatching null
        val type = ((obj["type"] as? String)?.takeIf { it.isNotBlank() }
            ?: (obj["category"] as? String)?.takeIf { it.isNotBlank() }
            ?: "address").replace('_', ' ')
        OsmPlaceResult(
            displayName = display,
            latitude = lat,
            longitude = lon,
            placeType = type,
            osmMapUrl = "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=16/$lat/$lon"
        )
    }.getOrNull()

    /**
     * Parallel Photon + Nominatim search with coordinate-proximity deduplication and Meilisearch relevance sorting.
     */
    suspend fun searchPlacesUnified(
        query: String,
        limit: Int = 8,
        biasLat: Double? = null,
        biasLon: Double? = null
    ): List<OsmPlaceResult> = coroutineScope {
        val photonDeferred = async {
            withTimeoutOrNull(2200L) { searchPhotonAutocomplete(query, limit = limit, biasLat = biasLat, biasLon = biasLon) }.orEmpty()
        }
        val nominatimDeferred = async {
            withTimeoutOrNull(2400L) { searchNominatim(query, limit = limit) }.orEmpty()
        }
        val combined = photonDeferred.await() + nominatimDeferred.await()
        val deduped = mutableListOf<OsmPlaceResult>()
        for (place in combined) {
            val dup = deduped.any { existing ->
                PivaProgressiveLocalMapsEngine.haversineKm(
                    existing.latitude, existing.longitude, place.latitude, place.longitude
                ) < 0.25 && existing.displayName.substringBefore(",").equals(place.displayName.substringBefore(","), ignoreCase = true)
            }
            if (!dup) deduped.add(place)
        }
        deduped.sortedByDescending { place ->
            val meili = PivaHybridSearchStackEngine.scoreMeilisearchCascade(
                query = query,
                title = place.displayName.substringBefore(","),
                metaDescription = "${place.displayName} ${place.placeType}"
            )
            val distBonus = if (biasLat != null && biasLon != null) {
                val km = PivaProgressiveLocalMapsEngine.haversineKm(biasLat, biasLon, place.latitude, place.longitude)
                1.0 / (1.0 + km * 0.02)
            } else 0.0
            meili.normalizedScore + distBonus * 0.25
        }.take(limit)
    }
}

// =========================================================================
// 4. BOOKS / PDFS — HAYSTACK RAG CHUNKING + HYBRID BM25 & SEMANTIC DOCUMENT SEARCH
// =========================================================================

object PivaBooksAndPdfRagEngine {

    /**
     * Runs Haystack overlapping chunking + hybrid BM25 & dense semantic retrieval across
     * books/PDFs, enriching each [BookSearchResult] with the highest-matching passage excerpt
     * and calibrated hybrid relevance score.
     */
    fun rerankBooksWithHaystackRag(
        query: String,
        books: List<BookSearchResult>,
        fullTextByBookId: Map<String, String> = emptyMap()
    ): List<BookSearchResult> {
        if (books.isEmpty()) return emptyList()
        val docsForHaystack = books.map { book ->
            val longBody = fullTextByBookId[book.id].takeIf { !it.isNullOrBlank() }
                ?: "${book.title}. By ${book.authors}. ${book.description} ${book.subjectTags.joinToString(" ")}"
            Triple(book.id, book.title, longBody)
        }
        val bestChunksByDoc = PivaHybridSearchStackEngine
            .runHaystackHybridPassageRetrieval(query = query, documents = docsForHaystack, topK = books.size * 2)
            .groupBy { it.docId }
            .mapValues { (_, chunks) -> chunks.maxByOrNull { it.rrfScore } }

        val qVec = PivaHybridSearchStackEngine.encodeDenseVector128(query)
        return books.map { book ->
            val bestChunk = bestChunksByDoc[book.id]
            val meili = PivaHybridSearchStackEngine.scoreMeilisearchCascade(
                query = query,
                title = book.title,
                metaDescription = "${book.authors} ${book.description}",
                headings = book.subjectTags.joinToString(" ")
            )
            val cos = PivaHybridSearchStackEngine.cosineSimilarity(
                qVec,
                PivaHybridSearchStackEngine.encodeDenseVector128("${book.title} ${book.authors} ${book.description}")
            ).coerceAtLeast(0.0)

            PivaHybridSearchStackEngine.upsertTxtaiRecord(
                id = "book_${book.id}",
                modality = PivaHybridSearchStackEngine.TxtaiModality.BOOK,
                title = book.title,
                text = "${book.authors} ${book.description}",
                url = book.infoUrl
            )

            val enrichedDesc = if (bestChunk != null && fullTextByBookId.containsKey(book.id) && bestChunk.content.length >= 45) {
                "Matched passage: \"${bestChunk.content.take(220)}…\""
            } else {
                book.description
            }
            val ragBoost = (meili.normalizedScore * 16.0) + (cos * 14.0) + ((bestChunk?.rrfScore ?: 0.0) * 280.0)
            book.copy(
                description = enrichedDesc,
                score = ((book.score + ragBoost) * 100.0).toInt() / 100.0
            )
        }.sortedByDescending { it.score }
    }
}
