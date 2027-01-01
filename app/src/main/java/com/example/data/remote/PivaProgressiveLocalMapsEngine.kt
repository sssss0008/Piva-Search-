package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ProgressiveMapPin(
    val id: String,
    val name: String,
    val category: String,
    val lat: Double,
    val lon: Double,
    val distanceKm: Double,
    val ringKm: Int,
    val website: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val isHeadquartersPin: Boolean = false
) {
    val osmUrl: String
        get() = "https://www.openstreetmap.org/?mlat=$lat&mlon=$lon#map=16/$lat/$lon"
}

data class ProgressiveLocalSearchResult(
    val pins: List<ProgressiveMapPin>,
    val radiusUsedKm: Int,
    val centerLat: Double,
    val centerLon: Double,
    val resolvedCategory: String,
    val fromCache: Boolean = false,
    val attributionText: String = OSM_ODBL_ATTRIBUTION
)

const val OSM_ODBL_ATTRIBUTION = "Map data © OpenStreetMap contributors (ODbL)"

/**
 * Progressive Concentric-Radius Local Maps Engine (2 km -> 10 km -> 35 km -> 100 km) powered by
 * OpenStreetMap Overpass API.
 * - Never hardcodes any country or coordinates: operates strictly on client/user-supplied lat/lon.
 * - Sends a descriptive User-Agent, caches by rounded lat/lon + category, and handles HTTP 429/504
 *   with exponential backoff + mirror failover.
 * - Supports prepending Wikidata HQ pins (P625) and exposes ODbL attribution for UI compliance.
 */
object PivaProgressiveLocalMapsEngine {

    val CONCENTRIC_RINGS_KM: List<Int> = listOf(2, 10, 35, 100)
    private const val MIN_RESULTS_TO_STOP_EXPANDING = 6
    private const val CACHE_TTL_MS = 10 * 60 * 1000L
    private const val MAX_CACHE_SIZE = 120

    private val OVERPASS_ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    private val resultCache = ConcurrentHashMap<String, Pair<Long, ProgressiveLocalSearchResult>>()

    private val overpassClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(6, 60, TimeUnit.SECONDS))
        .connectTimeout(4000, TimeUnit.MILLISECONDS)
        .readTimeout(8000, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "PivaSearchBot/1.0 (+https://piva.search/bot; Progressive Local Overpass Maps)"
                )
                .header("Accept", "application/json")
                .build()
            chain.proceed(req)
        }
        .build()

    fun clearCacheForTest() {
        resultCache.clear()
    }

    /**
     * Maps a natural-language query into an Overpass OSM tag filter `(key, value)` + friendly category label.
     */
    fun inferOsmCategoryFilter(rawQuery: String): Triple<String, String, String> {
        val lower = rawQuery.lowercase(Locale.US)
        return when {
            lower.contains("hospital") || lower.contains("emergency") ->
                Triple("amenity", "hospital", "Hospital")
            lower.contains("clinic") || lower.contains("doctor") || lower.contains("dentist") ->
                Triple("amenity", "clinic", "Clinic")
            lower.contains("pharmacy") || lower.contains("chemist") || lower.contains("drugstore") ->
                Triple("amenity", "pharmacy", "Pharmacy")
            lower.contains("coffee") || lower.contains("cafe") ->
                Triple("amenity", "cafe", "Cafe")
            lower.contains("restaurant") || lower.contains("food") || lower.contains("dining") || lower.contains("pizza") ->
                Triple("amenity", "restaurant", "Restaurant")
            lower.contains("hotel") || lower.contains("hostel") || lower.contains("lodge") || lower.contains("stay") ->
                Triple("tourism", "hotel", "Hotel")
            lower.contains("bank") || lower.contains("atm") ->
                Triple("amenity", "bank", "Bank")
            lower.contains("fuel") || lower.contains("gas station") || lower.contains("petrol") || lower.contains("ev charg") ->
                Triple("amenity", "fuel", "Fuel & Charging")
            lower.contains("school") || lower.contains("college") || lower.contains("university") ->
                Triple("amenity", "university", "Education")
            lower.contains("library") || lower.contains("bookstore") ->
                Triple("amenity", "library", "Library")
            lower.contains("park") || lower.contains("garden") ->
                Triple("leisure", "park", "Park")
            lower.contains("gym") || lower.contains("fitness") ->
                Triple("leisure", "fitness_centre", "Fitness")
            lower.contains("supermarket") || lower.contains("grocery") || lower.contains("mall") || lower.contains("shop") ->
                Triple("shop", "supermarket", "Market & Shop")
            lower.contains("airport") ->
                Triple("aeroway", "aerodrome", "Airport")
            lower.contains("museum") || lower.contains("attraction") || lower.contains("landmark") ->
                Triple("tourism", "museum", "Landmark")
            else ->
                Triple("amenity", "", "Places")
        }
    }

    /**
     * Rounds lat/lon to 2 decimal places (~1.1 km grid) + category for privacy-preserving cache keys.
     */
    fun buildRoundedCacheKey(lat: Double, lon: Double, category: String, queryTerm: String): String {
        val rLat = (lat * 100.0).roundToInt() / 100.0
        val rLon = (lon * 100.0).roundToInt() / 100.0
        val cleanTerm = queryTerm.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").take(32)
        return "${rLat}_${rLon}_${category.lowercase(Locale.US)}_$cleanTerm"
    }

    /**
     * Builds an Overpass QL query for a concentric ring around `(lat, lon)` with radius `radiusMeters`.
     */
    fun buildOverpassQuery(
        lat: Double,
        lon: Double,
        radiusMeters: Int,
        tagKey: String,
        tagValue: String,
        nameRegex: String?
    ): String {
        val tagClause = if (tagValue.isNotBlank()) "[\"$tagKey\"=\"$tagValue\"]" else "[\"name\"]"
        val nameClause = nameRegex?.takeIf { it.isNotBlank() }?.let { "[\"name\"~\"$it\",i]" }.orEmpty()
        return """
            [out:json][timeout:12];
            (
              node$tagClause$nameClause(around:$radiusMeters,$lat,$lon);
              way$tagClause$nameClause(around:$radiusMeters,$lat,$lon);
            );
            out center 25;
        """.trimIndent()
    }

    /**
     * Computes great-circle distance in kilometers via Haversine formula.
     */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c * 100.0).roundToInt() / 100.0
    }

    /**
     * Runs concentric progressive radius search (`2 km -> 10 km -> 35 km -> 100 km`) around client `(userLat, userLon)`.
     * Never hardcodes a fallback country; caller must provide real client coordinates or geocoded coordinates.
     */
    suspend fun searchLocalProgressive(
        query: String,
        userLat: Double,
        userLon: Double,
        hqEntity: WikidataPinnedEntity? = null
    ): ProgressiveLocalSearchResult = withContext(Dispatchers.IO) {
        val (tagKey, tagValue, categoryLabel) = inferOsmCategoryFilter(query)
        val sanitizedNameFilter = if (tagValue.isBlank()) {
            query.trim()
                .replace(Regex("(?i)\\b(near me|nearby|closest|around here|local|map|maps|directions)\\b"), "")
                .replace(Regex("[^a-zA-Z0-9\\s\\-]"), "")
                .trim()
                .take(40)
                .takeIf { it.length >= 2 }
        } else null

        val cacheKey = buildRoundedCacheKey(userLat, userLon, categoryLabel, sanitizedNameFilter ?: tagValue)
        resultCache[cacheKey]?.let { (cachedAt, cached) ->
            if (System.currentTimeMillis() - cachedAt <= CACHE_TTL_MS) {
                return@withContext mergeHqPin(cached.copy(fromCache = true), hqEntity, userLat, userLon)
            }
            resultCache.remove(cacheKey)
        }

        val collectedById = LinkedHashMap<String, ProgressiveMapPin>()
        var radiusUsed = CONCENTRIC_RINGS_KM.first()

        for (ringKm in CONCENTRIC_RINGS_KM) {
            radiusUsed = ringKm
            val ql = buildOverpassQuery(
                lat = userLat,
                lon = userLon,
                radiusMeters = ringKm * 1000,
                tagKey = tagKey,
                tagValue = tagValue,
                nameRegex = sanitizedNameFilter
            )
            val json = executeOverpassWithBackoff(ql)
            if (!json.isNullOrBlank()) {
                val parsedPins = parseOverpassElements(
                    rawJson = json,
                    originLat = userLat,
                    originLon = userLon,
                    ringKm = ringKm,
                    defaultCategory = categoryLabel
                )
                for (pin in parsedPins) {
                    if (!collectedById.containsKey(pin.id)) {
                        collectedById[pin.id] = pin
                    }
                }
            }
            if (collectedById.size >= MIN_RESULTS_TO_STOP_EXPANDING) {
                break
            }
        }

        // Supplement with Komoot Photon typo-tolerant location-biased geocoder when Overpass yields few pins
        if (collectedById.size < 4) {
            val photonHits = runCatching {
                PivaPhotonAndNominatimMapsEngine.searchPhotonAutocomplete(
                    query = sanitizedNameFilter ?: query,
                    limit = 6,
                    biasLat = userLat,
                    biasLon = userLon
                )
            }.getOrDefault(emptyList())
            for ((idx, place) in photonHits.withIndex()) {
                val id = "photon_${place.latitude}_${place.longitude}_$idx"
                if (!collectedById.containsKey(id)) {
                    val distKm = haversineKm(userLat, userLon, place.latitude, place.longitude)
                    collectedById[id] = ProgressiveMapPin(
                        id = id,
                        name = place.displayName.substringBefore(",").ifBlank { place.displayName },
                        category = place.placeType.replaceFirstChar { it.uppercase() },
                        lat = place.latitude,
                        lon = place.longitude,
                        distanceKm = distKm,
                        ringKm = radiusUsed,
                        address = place.displayName
                    )
                }
            }
        }

        val sortedPins = collectedById.values
            .sortedBy { it.distanceKm }
            .take(25)

        val baseResult = ProgressiveLocalSearchResult(
            pins = sortedPins,
            radiusUsedKm = if (sortedPins.isEmpty()) 0 else radiusUsed,
            centerLat = userLat,
            centerLon = userLon,
            resolvedCategory = categoryLabel,
            fromCache = false,
            attributionText = OSM_ODBL_ATTRIBUTION
        )

        if (resultCache.size >= MAX_CACHE_SIZE) {
            resultCache.entries.minByOrNull { it.value.first }?.key?.let { resultCache.remove(it) }
        }
        resultCache[cacheKey] = System.currentTimeMillis() to baseResult
        mergeHqPin(baseResult, hqEntity, userLat, userLon)
    }

    /**
     * Prepends a Wikidata Entity HQ pin (P625) when coordinates exist, without duplicating.
     */
    fun mergeHqPin(
        base: ProgressiveLocalSearchResult,
        entity: WikidataPinnedEntity?,
        originLat: Double? = null,
        originLon: Double? = null
    ): ProgressiveLocalSearchResult {
        val coords = entity?.coordinates ?: return base
        val hqId = "entity_${entity.qid}"
        if (base.pins.any { it.id == hqId }) return base
        val dist = if (originLat != null && originLon != null) {
            haversineKm(originLat, originLon, coords.lat, coords.lon)
        } else 0.0
        val hqPin = ProgressiveMapPin(
            id = hqId,
            name = "${entity.name} (HQ)",
            category = "headquarters",
            lat = coords.lat,
            lon = coords.lon,
            distanceKm = dist,
            ringKm = 0,
            website = entity.slots.officialWebsite,
            address = entity.description.takeIf { it.isNotBlank() },
            isHeadquartersPin = true
        )
        return base.copy(pins = listOf(hqPin) + base.pins)
    }

    private val mapAdapter by lazy {
        val moshi = Moshi.Builder().build()
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        moshi.adapter<Map<String, Any?>>(type)
    }

    @Suppress("UNCHECKED_CAST")
    private fun asMap(value: Any?): Map<String, Any?>? = value as? Map<String, Any?>

    /**
     * Parses Overpass API JSON (`elements[]` with `lat`/`lon` or `center.lat`/`center.lon`).
     */
    fun parseOverpassElements(
        rawJson: String,
        originLat: Double,
        originLon: Double,
        ringKm: Int,
        defaultCategory: String
    ): List<ProgressiveMapPin> {
        val root = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return emptyList()
        val elements = root["elements"] as? List<*> ?: return emptyList()
        val pins = mutableListOf<ProgressiveMapPin>()
        elements.forEachIndexed { i, rawEl ->
            val el = asMap(rawEl) ?: return@forEachIndexed
            val tags = asMap(el["tags"]) ?: return@forEachIndexed
            val name = (tags["name"] as? String).orEmpty().trim()
            if (name.isBlank()) return@forEachIndexed

            val center = asMap(el["center"])
            val lat = (el["lat"] as? Number)?.toDouble()
                ?: (center?.get("lat") as? Number)?.toDouble()
                ?: Double.NaN
            val lon = (el["lon"] as? Number)?.toDouble()
                ?: (center?.get("lon") as? Number)?.toDouble()
                ?: Double.NaN
            if (lat.isNaN() || lon.isNaN()) return@forEachIndexed

            val elType = (el["type"] as? String) ?: "node"
            val elId = (el["id"] as? Number)?.toLong() ?: i.toLong()
            val id = "${elType}_${elId}"
            val cat = ((tags["amenity"] as? String).orEmpty())
                .ifBlank { (tags["tourism"] as? String).orEmpty() }
                .ifBlank { (tags["shop"] as? String).orEmpty() }
                .ifBlank { (tags["leisure"] as? String).orEmpty() }
                .ifBlank { defaultCategory }
                .replace('_', ' ')
                .replaceFirstChar { it.uppercase() }

            val street = (tags["addr:street"] as? String).orEmpty().trim()
            val house = (tags["addr:housenumber"] as? String).orEmpty().trim()
            val city = (tags["addr:city"] as? String).orEmpty().trim()
            val addr = listOf(
                listOf(house, street).filter { it.isNotBlank() }.joinToString(" "),
                city
            ).filter { it.isNotBlank() }.joinToString(", ").takeIf { it.isNotBlank() }

            val website = (tags["website"] as? String).orEmpty()
                .ifBlank { (tags["contact:website"] as? String).orEmpty() }
                .trim()
                .takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }

            val phone = (tags["phone"] as? String).orEmpty()
                .ifBlank { (tags["contact:phone"] as? String).orEmpty() }
                .trim()
                .takeIf { it.isNotBlank() }

            pins.add(
                ProgressiveMapPin(
                    id = id,
                    name = name,
                    category = cat,
                    lat = lat,
                    lon = lon,
                    distanceKm = haversineKm(originLat, originLon, lat, lon),
                    ringKm = ringKm,
                    website = website,
                    address = addr,
                    phone = phone
                )
            )
        }
        return pins
    }

    /**
     * Executes an Overpass POST query with HTTP 429/504 exponential backoff and mirror failover.
     */
    private suspend fun executeOverpassWithBackoff(overpassQl: String): String? {
        var backoffMs = 450L
        for (endpoint in OVERPASS_ENDPOINTS) {
            for (attempt in 0 until 2) {
                val formBody = FormBody.Builder().add("data", overpassQl).build()
                val req = Request.Builder().url(endpoint).post(formBody).build()
                val outcome = runCatching {
                    overpassClient.newCall(req).execute().use { resp ->
                        when {
                            resp.isSuccessful -> resp.body?.string() to false
                            resp.code == 429 || resp.code == 504 || resp.code == 503 -> null to true
                            else -> null to false
                        }
                    }
                }.getOrElse { null to true }

                val body = outcome.first
                val shouldRetry = outcome.second
                if (!body.isNullOrBlank()) return body
                if (shouldRetry && attempt == 0) {
                    delay(backoffMs)
                    backoffMs *= 2
                } else {
                    break
                }
            }
        }
        return null
    }
}
