package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class EntityCoordinates(
    val lat: Double,
    val lon: Double
)

data class EntitySocialProfiles(
    val linkedin: String? = null,
    val facebook: String? = null,
    val instagram: String? = null,
    val github: String? = null,
    val x: String? = null,
    val youtube: String? = null
) {
    fun asOrderedPairs(): List<Pair<String, String>> = buildList {
        linkedin?.let { add("LinkedIn" to it) }
        x?.let { add("X" to it) }
        youtube?.let { add("YouTube" to it) }
        github?.let { add("GitHub" to it) }
        facebook?.let { add("Facebook" to it) }
        instagram?.let { add("Instagram" to it) }
    }
}

data class EntityPinnedSlots(
    val officialWebsite: String? = null,
    val wikipedia: String? = null,
    val britannica: String? = null,
    val socials: EntitySocialProfiles = EntitySocialProfiles()
)

data class WikidataPinnedEntity(
    val qid: String,
    val name: String,
    val description: String,
    val slots: EntityPinnedSlots,
    val logoUrl: String? = null,
    val imageUrl: String? = null,
    val coordinates: EntityCoordinates? = null
) {
    fun allPinnedUrls(): Set<String> = buildSet {
        slots.officialWebsite?.let { add(PivaLiveWebSearchCrawler.normalizeUrl(it)) }
        slots.wikipedia?.let { add(PivaLiveWebSearchCrawler.normalizeUrl(it)) }
        slots.britannica?.let { add(PivaLiveWebSearchCrawler.normalizeUrl(it)) }
    }
}

/**
 * Wikidata Entity Pinning Resolver for Piva Search.
 * Resolves Official Website (P856), Wikipedia sitelink, Encyclopaedia Britannica (P1417),
 * Social Profiles (LinkedIn P4264/P6634, Facebook P2013, Instagram P2003, GitHub P2037,
 * X/Twitter P2002, YouTube P2397), Logo (P154), Image (P18), and HQ Coordinates (P625).
 */
object PivaWikidataEntityResolver {

    private const val CACHE_TTL_MS = 15 * 60 * 1000L
    private const val MAX_CACHE_ENTRIES = 160
    private val entityCache = ConcurrentHashMap<String, Pair<Long, WikidataPinnedEntity?>>()

    private val wikidataHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 60, TimeUnit.SECONDS))
        .connectTimeout(1200, TimeUnit.MILLISECONDS)
        .readTimeout(1600, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "PivaSearchBot/1.0 (+https://piva.search/bot; Privacy Entity Resolver)"
                )
                .header("Accept", "application/json")
                .build()
            chain.proceed(req)
        }
        .build()

    private val NON_ENTITY_QUESTION_PREFIXES = listOf(
        "how to ", "why ", "what is ", "what are ", "best ", "top ", "compare ",
        "tutorial ", "near me", "weather ", "price of ", "convert ", "calculate "
    )

    fun clearCacheForTest() {
        entityCache.clear()
    }

    /**
     * Resolves a canonical Wikidata entity card for a user query with 15-minute TTL caching.
     */
    suspend fun resolveEntityFromWikidata(rawQuery: String): WikidataPinnedEntity? = withContext(Dispatchers.IO) {
        val cleaned = rawQuery.trim()
        if (cleaned.length < 2 || cleaned.length > 90) return@withContext null
        val lower = cleaned.lowercase()
        if (cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true) ||
            cleaned.contains("site:") ||
            NON_ENTITY_QUESTION_PREFIXES.any { lower.startsWith(it) }
        ) {
            return@withContext null
        }

        val cacheKey = lower
        entityCache[cacheKey]?.let { (ts, cached) ->
            if (System.currentTimeMillis() - ts <= CACHE_TTL_MS) {
                return@withContext cached
            }
            entityCache.remove(cacheKey)
        }

        val resolved = runCatching {
            val encoded = URLEncoder.encode(cleaned, "UTF-8")
            val searchUrl =
                "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=$encoded&language=en&limit=4&format=json"
            val searchBody = executeGet(searchUrl) ?: return@runCatching null
            val bestQid = pickBestWikidataQid(searchBody, cleaned) ?: return@runCatching null

            val entityUrl =
                "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$bestQid&props=labels|descriptions|claims|sitelinks&languages=en&format=json"
            val entityBody = executeGet(entityUrl) ?: return@runCatching null
            parseWikidataEntityResponse(entityBody, bestQid)
        }.getOrNull()

        if (entityCache.size >= MAX_CACHE_ENTRIES) {
            entityCache.entries.minByOrNull { it.value.first }?.key?.let { entityCache.remove(it) }
        }
        entityCache[cacheKey] = System.currentTimeMillis() to resolved
        resolved
    }

    private val mapAdapter by lazy {
        val moshi = Moshi.Builder().build()
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        moshi.adapter<Map<String, Any?>>(type)
    }

    @Suppress("UNCHECKED_CAST")
    private fun asMap(value: Any?): Map<String, Any?>? = value as? Map<String, Any?>

    private fun asList(value: Any?): List<*>? = value as? List<*>

    internal fun pickBestWikidataQid(searchJson: String, query: String): String? {
        val root = runCatching { mapAdapter.fromJson(searchJson) }.getOrNull() ?: return null
        val arr = asList(root["search"]) ?: return null
        if (arr.isEmpty()) return null
        val qLower = query.trim().lowercase()
        var fallbackId: String? = null
        for (el in arr) {
            val item = asMap(el) ?: continue
            val id = (item["id"] as? String)?.takeIf { it.startsWith("Q") } ?: continue
            val label = (item["label"] as? String).orEmpty().lowercase()
            val desc = (item["description"] as? String).orEmpty().lowercase()
            // Skip Wikimedia disambiguation pages
            if (desc.contains("wikimedia disambiguation page") || desc.contains("disambiguation page")) {
                continue
            }
            if (fallbackId == null) fallbackId = id
            if (label == qLower || label.startsWith("$qLower ")) {
                return id
            }
        }
        return fallbackId
    }

    /**
     * Pure parser for Wikidata `wbgetentities` JSON into `WikidataPinnedEntity`.
     */
    fun parseWikidataEntityResponse(entityJson: String, qid: String): WikidataPinnedEntity? {
        val root = runCatching { mapAdapter.fromJson(entityJson) }.getOrNull() ?: return null
        val entity = asMap(asMap(root["entities"])?.get(qid)) ?: return null

        val name = (asMap(asMap(entity["labels"])?.get("en"))?.get("value") as? String).orEmpty().trim()
        if (name.isBlank()) return null
        val description = (asMap(asMap(entity["descriptions"])?.get("en"))?.get("value") as? String).orEmpty().trim()
        val claims = asMap(entity["claims"])
        val sitelinks = asMap(entity["sitelinks"])

        val officialWebsite = extractFirstStringClaim(claims, "P856")
            ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            ?.let { PivaLiveWebSearchCrawler.normalizeUrl(it) }

        val wikiTitle = (asMap(sitelinks?.get("enwiki"))?.get("title") as? String).orEmpty().trim()
        val wikipediaUrl = if (wikiTitle.isNotBlank()) {
            "https://en.wikipedia.org/wiki/${URLEncoder.encode(wikiTitle.replace(' ', '_'), "UTF-8").replace("%2F", "/")}"
        } else null

        val britannicaSlug = extractFirstStringClaim(claims, "P1417")?.trim()?.trimStart('/')
        val britannicaUrl = if (!britannicaSlug.isNullOrBlank()) {
            "https://www.britannica.com/$britannicaSlug"
        } else null

        val linkedInCompany = extractFirstStringClaim(claims, "P4264")?.trim()?.trim('/')
        val linkedInPerson = extractFirstStringClaim(claims, "P6634")?.trim()?.trim('/')
        val linkedInUrl = when {
            !linkedInCompany.isNullOrBlank() -> "https://www.linkedin.com/company/$linkedInCompany"
            !linkedInPerson.isNullOrBlank() -> "https://www.linkedin.com/in/$linkedInPerson"
            else -> null
        }

        val facebookId = extractFirstStringClaim(claims, "P2013")?.trim()?.trim('/')
        val facebookUrl = facebookId?.takeIf { it.isNotBlank() }?.let { "https://www.facebook.com/$it" }

        val instagramHandle = extractFirstStringClaim(claims, "P2003")?.trim()?.trimStart('@')
        val instagramUrl = instagramHandle?.takeIf { it.isNotBlank() }?.let { "https://www.instagram.com/$it" }

        val githubHandle = extractFirstStringClaim(claims, "P2037")?.trim()?.trimStart('@')
        val githubUrl = githubHandle?.takeIf { it.isNotBlank() }?.let { "https://github.com/$it" }

        val xHandle = extractFirstStringClaim(claims, "P2002")?.trim()?.trimStart('@')
        val xUrl = xHandle?.takeIf { it.isNotBlank() }?.let { "https://x.com/$it" }

        val ytChannelId = extractFirstStringClaim(claims, "P2397")?.trim()
        val youtubeUrl = ytChannelId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/channel/$it" }

        val logoFile = extractFirstStringClaim(claims, "P154")
        val logoUrl = logoFile?.let { buildCommonsFileUrl(it, widthPx = 256) }

        val imageFile = extractFirstStringClaim(claims, "P18")
        val imageUrl = imageFile?.let { buildCommonsFileUrl(it, widthPx = 640) }

        val coords = extractCoordinatesClaim(claims, "P625")

        val socials = EntitySocialProfiles(
            linkedin = linkedInUrl,
            facebook = facebookUrl,
            instagram = instagramUrl,
            github = githubUrl,
            x = xUrl,
            youtube = youtubeUrl
        )
        val slots = EntityPinnedSlots(
            officialWebsite = officialWebsite,
            wikipedia = wikipediaUrl,
            britannica = britannicaUrl,
            socials = socials
        )

        // Require at least one high-value pinned slot or HQ coordinate to show an Entity Card
        if (officialWebsite == null && wikipediaUrl == null && britannicaUrl == null &&
            socials.asOrderedPairs().isEmpty() && coords == null
        ) {
            return null
        }

        return WikidataPinnedEntity(
            qid = qid,
            name = name,
            description = description,
            slots = slots,
            logoUrl = logoUrl,
            imageUrl = imageUrl,
            coordinates = coords
        )
    }

    private fun extractFirstStringClaim(claims: Map<String, Any?>?, propertyId: String): String? {
        val arr = asList(claims?.get(propertyId)) ?: return null
        for (el in arr) {
            val mainsnak = asMap(asMap(el)?.get("mainsnak")) ?: continue
            val datavalue = asMap(mainsnak["datavalue"]) ?: continue
            val raw = datavalue["value"] as? String
            if (!raw.isNullOrBlank()) {
                return raw.trim()
            }
        }
        return null
    }

    private fun extractCoordinatesClaim(claims: Map<String, Any?>?, propertyId: String): EntityCoordinates? {
        val arr = asList(claims?.get(propertyId)) ?: return null
        for (el in arr) {
            val valObj = asMap(asMap(asMap(asMap(el)?.get("mainsnak"))?.get("datavalue"))?.get("value")) ?: continue
            val lat = (valObj["latitude"] as? Number)?.toDouble() ?: Double.NaN
            val lon = (valObj["longitude"] as? Number)?.toDouble() ?: Double.NaN
            if (!lat.isNaN() && !lon.isNaN() && lat in -90.0..90.0 && lon in -180.0..180.0) {
                return EntityCoordinates(lat = lat, lon = lon)
            }
        }
        return null
    }

    internal fun buildCommonsFileUrl(filename: String, widthPx: Int): String {
        val clean = filename.trim().replace(' ', '_')
        val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
        return "https://commons.wikimedia.org/wiki/Special:FilePath/$encoded?width=$widthPx"
    }

    private fun executeGet(url: String): String? {
        val request = Request.Builder().url(url).get().build()
        return wikidataHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            resp.body?.string()
        }
    }
}
