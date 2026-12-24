package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class LiveWidgetKind {
    CURRENCY,
    WEATHER,
    SPORTS
}

data class LiveCurrencyWidgetData(
    val amount: Double,
    val fromCode: String,
    val toCode: String,
    val convertedAmount: Double,
    val unitRate: Double,
    val inverseRate: Double,
    val lastUpdatedLabel: String,
    val sourceLabel: String,
    val sourceUrl: String
)

data class DailyForecastDay(
    val dayLabel: String,
    val minTempC: Double,
    val maxTempC: Double,
    val conditionLabel: String
)

data class LiveWeatherWidgetData(
    val locationLabel: String,
    val currentTempC: Double,
    val apparentTempC: Double,
    val conditionLabel: String,
    val windKmh: Double,
    val humidityPercent: Int,
    val dailyForecast: List<DailyForecastDay>,
    val sourceLabel: String = "Open-Meteo Live",
    val sourceUrl: String
)

data class LiveSportsMatchRow(
    val leagueLabel: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: String,
    val awayScore: String,
    val statusLabel: String,
    val isLive: Boolean,
    val matchUrl: String
)

data class LiveSportsWidgetData(
    val sportLabel: String,
    val headline: String,
    val matches: List<LiveSportsMatchRow>,
    val sourceLabel: String,
    val sourceUrl: String
)

sealed class LiveInstantWidgetResult {
    data class Currency(val data: LiveCurrencyWidgetData) : LiveInstantWidgetResult()
    data class Weather(val data: LiveWeatherWidgetData) : LiveInstantWidgetResult()
    data class Sports(val data: LiveSportsWidgetData) : LiveInstantWidgetResult()
}

data class HomeTrendingDigestItem(
    val id: String,
    val category: String,
    val title: String,
    val sourceName: String,
    val domain: String,
    val url: String,
    val searchQuery: String,
    val badgeLabel: String = "Live"
)

/**
 * Live Instant Widgets & Home Trending Digest Engine.
 * Fetches real-time exchange rates, 5-day weather forecasts, live sports scoreboards,
 * and categorized trending headlines from open public endpoints with short TTL caching.
 */
object PivaLiveInstantWidgetsEngine {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 30, TimeUnit.SECONDS))
        .connectTimeout(3200, TimeUnit.MILLISECONDS)
        .readTimeout(3800, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "PivaSearch/3.0 (Android; Private Live Widgets)")
                .header("Accept", "application/json, application/xml, text/xml, */*")
                .build()
            chain.proceed(req)
        }
        .build()

    private data class TimedEntry<T>(val value: T, val cachedAtMs: Long)

    private val currencyRateCache = ConcurrentHashMap<String, TimedEntry<Pair<Map<String, Double>, String>>>()
    private val weatherCache = ConcurrentHashMap<String, TimedEntry<LiveWeatherWidgetData>>()
    private val sportsCache = ConcurrentHashMap<String, TimedEntry<LiveSportsWidgetData>>()
    private val digestCache = ConcurrentHashMap<String, TimedEntry<List<HomeTrendingDigestItem>>>()

    private const val CURRENCY_TTL_MS = 15 * 60 * 1000L
    private const val WEATHER_TTL_MS = 10 * 60 * 1000L
    private const val SPORTS_TTL_MS = 2 * 60 * 1000L
    private const val DIGEST_TTL_MS = 8 * 60 * 1000L

    private val currencyAliases: Map<String, String> = mapOf(
        "usd" to "USD", "dollar" to "USD", "dollars" to "USD", "us dollar" to "USD",
        "eur" to "EUR", "euro" to "EUR", "euros" to "EUR",
        "gbp" to "GBP", "pound" to "GBP", "pounds" to "GBP",
        "inr" to "INR", "rupee" to "INR", "rupees" to "INR", "indian rupee" to "INR",
        "npr" to "NPR", "nepalese rupee" to "NPR", "nepali rupee" to "NPR",
        "jpy" to "JPY", "yen" to "JPY",
        "aud" to "AUD", "cad" to "CAD", "chf" to "CHF", "cny" to "CNY", "rmb" to "CNY",
        "aed" to "AED", "dirham" to "AED", "sgd" to "SGD", "krw" to "KRW",
        "sar" to "SAR", "qar" to "QAR", "myr" to "MYR", "thb" to "THB",
        "pkr" to "PKR", "bdt" to "BDT", "lkr" to "LKR", "nzd" to "NZD", "brl" to "BRL", "mxn" to "MXN"
    )

    data class CurrencyIntent(val amount: Double, val fromCode: String, val toCode: String)

    fun parseCurrencyIntent(query: String): CurrencyIntent? {
        val cleaned = query.trim().lowercase(Locale.US)
            .replace(",", "")
            .replace("$", "usd ")
            .replace("€", "eur ")
            .replace("£", "gbp ")
            .replace("₹", "inr ")
            .replace(Regex("\\s+"), " ")
        if (cleaned.length < 5) return null

        val regex = Regex(
            """^(?:convert\s+|exchange\s+rate\s+|rate\s+)?(\d+(?:\.\d+)?)?\s*([a-z]{3}|dollar|dollars|euro|euros|pound|pounds|rupee|rupees|yen|dirham)\s+(?:to|in|into|vs|=)\s+([a-z]{3}|dollar|dollars|euro|euros|pound|pounds|rupee|rupees|yen|dirham)$"""
        )
        val match = regex.find(cleaned) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: 1.0
        val from = currencyAliases[match.groupValues[2]] ?: return null
        val to = currencyAliases[match.groupValues[3]] ?: return null
        if (from == to) return null
        return CurrencyIntent(amount = amount.coerceAtLeast(0.01), fromCode = from, toCode = to)
    }

    fun parseWeatherLocationIntent(query: String): String? {
        val q = query.trim()
        val lower = q.lowercase(Locale.US)
        val weatherKeywords = listOf("weather", "forecast", "temperature", "rain in", "climate in")
        if (weatherKeywords.none { lower.contains(it) }) return null
        val stripped = q
            .replace(Regex("""\b(weather|forecast|temperature|today|tomorrow|now|live|report|rain|climate|in|for|of|at)\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""[^a-zA-Z0-9\s,\-]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return stripped.takeIf { it.length >= 2 } ?: "Kathmandu"
    }

    enum class SportCategory(val label: String, val espnPath: String, val liveUrl: String) {
        CRICKET("Cricket", "cricket", "https://www.espncricinfo.com/live-cricket-score"),
        SOCCER("Football / Soccer", "soccer/eng.1", "https://www.espn.com/soccer/scoreboard"),
        NBA("Basketball (NBA)", "basketball/nba", "https://www.espn.com/nba/scoreboard"),
        NFL("American Football (NFL)", "football/nfl", "https://www.espn.com/nfl/scoreboard"),
        F1("Formula 1", "racing/f1", "https://www.espn.com/f1/scoreboard"),
        TENNIS("Tennis", "tennis/atp", "https://www.espn.com/tennis/scoreboard")
    }

    fun parseSportsIntent(query: String): SportCategory? {
        val lower = query.trim().lowercase(Locale.US)
        return when {
            lower.contains("cricket") || lower.contains("ipl") || lower.contains("cricinfo") ||
                lower.contains("crictracker") || lower.contains("t20") || lower.contains("odi") ||
                lower.contains("ashes") || lower.contains("bcci") || lower.contains("icc") -> SportCategory.CRICKET
            lower.contains("nba") || lower.contains("basketball score") || lower.contains("lakers") ||
                lower.contains("warriors") -> SportCategory.NBA
            lower.contains("nfl") || lower.contains("super bowl") -> SportCategory.NFL
            lower.contains("formula 1") || lower.contains("f1 race") || lower.contains("f1 live") ||
                lower.contains("grand prix") -> SportCategory.F1
            lower.contains("tennis") || lower.contains("wimbledon") || lower.contains("atp score") -> SportCategory.TENNIS
            lower.contains("premier league") || lower.contains("champions league") || lower.contains("la liga") ||
                lower.contains("football score") || lower.contains("soccer score") || lower.contains("live score") ||
                lower.contains("match score") || lower.contains("espn score") -> SportCategory.SOCCER
            else -> null
        }
    }

    fun detectWidgetKind(query: String): LiveWidgetKind? = when {
        parseCurrencyIntent(query) != null -> LiveWidgetKind.CURRENCY
        parseWeatherLocationIntent(query) != null -> LiveWidgetKind.WEATHER
        parseSportsIntent(query) != null -> LiveWidgetKind.SPORTS
        else -> null
    }

    suspend fun resolveWidgetForQuery(query: String): LiveInstantWidgetResult? = withContext(Dispatchers.IO) {
        parseCurrencyIntent(query)?.let { intent ->
            val data = fetchLiveCurrencyConversion(intent.amount, intent.fromCode, intent.toCode)
            if (data != null) return@withContext LiveInstantWidgetResult.Currency(data)
        }
        parseWeatherLocationIntent(query)?.let { location ->
            val data = fetchLiveWeatherForecast(location)
            if (data != null) return@withContext LiveInstantWidgetResult.Weather(data)
        }
        parseSportsIntent(query)?.let { sport ->
            val data = fetchLiveSportsScoreboard(sport, query)
            if (data != null) return@withContext LiveInstantWidgetResult.Sports(data)
        }
        null
    }

    suspend fun fetchLiveCurrencyConversion(
        amount: Double,
        fromCode: String,
        toCode: String
    ): LiveCurrencyWidgetData? = withContext(Dispatchers.IO) {
        val base = fromCode.uppercase(Locale.US)
        val target = toCode.uppercase(Locale.US)
        val now = System.currentTimeMillis()
        val cached = currencyRateCache[base]?.takeIf { now - it.cachedAtMs <= CURRENCY_TTL_MS }

        val rateEntry: Pair<Map<String, Double>, String>? = cached?.value ?: run {
            runCatching {
                val req = Request.Builder()
                    .url("https://open.er-api.com/v6/latest/$base")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    if (json.optString("result") != "success") return@use null
                    val ratesObj = json.optJSONObject("rates") ?: return@use null
                    val map = HashMap<String, Double>()
                    val keys = ratesObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        map[k.uppercase(Locale.US)] = ratesObj.optDouble(k, 0.0)
                    }
                    val updated = json.optString("time_last_update_utc", "Live rate")
                        .substringBefore(" +0000")
                    val pair = map to updated
                    currencyRateCache[base] = TimedEntry(pair, now)
                    pair
                }
            }.getOrNull()
        }

        val unitRate = rateEntry?.first?.get(target)?.takeIf { it > 0.0 } ?: return@withContext null
        LiveCurrencyWidgetData(
            amount = amount,
            fromCode = base,
            toCode = target,
            convertedAmount = amount * unitRate,
            unitRate = unitRate,
            inverseRate = if (unitRate > 0.0) 1.0 / unitRate else 0.0,
            lastUpdatedLabel = rateEntry.second,
            sourceLabel = "ExchangeRate-API Live",
            sourceUrl = "https://www.xe.com/currencyconverter/convert/?Amount=$amount&From=$base&To=$target"
        )
    }

    suspend fun fetchLiveWeatherForecast(locationQuery: String): LiveWeatherWidgetData? = withContext(Dispatchers.IO) {
        val key = locationQuery.trim().lowercase(Locale.US)
        val now = System.currentTimeMillis()
        weatherCache[key]?.takeIf { now - it.cachedAtMs <= WEATHER_TTL_MS }?.let { return@withContext it.value }

        runCatching {
            val encoded = URLEncoder.encode(locationQuery.trim(), "UTF-8")
            val geoReq = Request.Builder()
                .url("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json")
                .get()
                .build()
            val geoJson = httpClient.newCall(geoReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                JSONObject(resp.body?.string().orEmpty())
            } ?: return@runCatching null

            val results = geoJson.optJSONArray("results") ?: return@runCatching null
            if (results.length() == 0) return@runCatching null
            val first = results.optJSONObject(0) ?: return@runCatching null
            val lat = first.optDouble("latitude", Double.NaN)
            val lon = first.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) return@runCatching null

            val city = first.optString("name", locationQuery)
            val country = first.optString("country", "")
            val label = if (country.isNotBlank()) "$city, $country" else city

            val forecastUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=5"
            val weatherReq = Request.Builder().url(forecastUrl).get().build()
            val weatherJson = httpClient.newCall(weatherReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                JSONObject(resp.body?.string().orEmpty())
            } ?: return@runCatching null

            val current = weatherJson.optJSONObject("current") ?: return@runCatching null
            val daily = weatherJson.optJSONObject("daily")
            val days = buildList {
                if (daily != null) {
                    val dates = daily.optJSONArray("time")
                    val maxArr = daily.optJSONArray("temperature_2m_max")
                    val minArr = daily.optJSONArray("temperature_2m_min")
                    val codeArr = daily.optJSONArray("weather_code")
                    val count = minOf(
                        dates?.length() ?: 0,
                        maxArr?.length() ?: 0,
                        minArr?.length() ?: 0,
                        5
                    )
                    for (i in 0 until count) {
                        val rawDate = dates?.optString(i).orEmpty()
                        val shortDay = if (i == 0) "Today" else rawDate.takeLast(5)
                        add(
                            DailyForecastDay(
                                dayLabel = shortDay,
                                minTempC = minArr?.optDouble(i, 0.0) ?: 0.0,
                                maxTempC = maxArr?.optDouble(i, 0.0) ?: 0.0,
                                conditionLabel = wmoWeatherLabel(codeArr?.optInt(i, 0) ?: 0)
                            )
                        )
                    }
                }
            }

            val widget = LiveWeatherWidgetData(
                locationLabel = label,
                currentTempC = current.optDouble("temperature_2m", 0.0),
                apparentTempC = current.optDouble("apparent_temperature", 0.0),
                conditionLabel = wmoWeatherLabel(current.optInt("weather_code", 0)),
                windKmh = current.optDouble("wind_speed_10m", 0.0),
                humidityPercent = current.optDouble("relative_humidity_2m", 55.0).roundToInt(),
                dailyForecast = days,
                sourceUrl = "https://open-meteo.com/en/docs"
            )
            weatherCache[key] = TimedEntry(widget, now)
            widget
        }.getOrNull()
    }

    suspend fun fetchLiveSportsScoreboard(
        sport: SportCategory,
        originalQuery: String
    ): LiveSportsWidgetData? = withContext(Dispatchers.IO) {
        val cacheKey = "${sport.name}_${originalQuery.trim().lowercase(Locale.US).take(24)}"
        val now = System.currentTimeMillis()
        sportsCache[cacheKey]?.takeIf { now - it.cachedAtMs <= SPORTS_TTL_MS }?.let { return@withContext it.value }

        val matches = mutableListOf<LiveSportsMatchRow>()
        if (sport != SportCategory.CRICKET) {
            runCatching {
                val url = "https://site.api.espn.com/apis/site/v2/sports/${sport.espnPath}/scoreboard"
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val events = json.optJSONArray("events") ?: JSONArray()
                    for (i in 0 until minOf(events.length(), 6)) {
                        val ev = events.optJSONObject(i) ?: continue
                        val comps = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                        val competitors = comps.optJSONArray("competitors") ?: continue
                        if (competitors.length() < 2) continue
                        val c0 = competitors.optJSONObject(0) ?: continue
                        val c1 = competitors.optJSONObject(1) ?: continue
                        val t0 = c0.optJSONObject("team")?.optString("shortDisplayName")
                            ?.ifBlank { c0.optJSONObject("team")?.optString("displayName") } ?: "Team A"
                        val t1 = c1.optJSONObject("team")?.optString("shortDisplayName")
                            ?.ifBlank { c1.optJSONObject("team")?.optString("displayName") } ?: "Team B"
                        val s0 = c0.optString("score", "-")
                        val s1 = c1.optString("score", "-")
                        val statusObj = comps.optJSONObject("status")?.optJSONObject("type")
                        val state = statusObj?.optString("state", "").orEmpty()
                        val detail = statusObj?.optString("shortDetail", "").orEmpty()
                            .ifBlank { statusObj?.optString("description", "Scheduled").orEmpty() }
                        val evLink = ev.optJSONArray("links")?.optJSONObject(0)?.optString("href")
                            ?.takeIf { it.startsWith("http") } ?: sport.liveUrl
                        matches += LiveSportsMatchRow(
                            leagueLabel = sport.label,
                            homeTeam = t0,
                            awayTeam = t1,
                            homeScore = s0,
                            awayScore = s1,
                            statusLabel = detail,
                            isLive = state.equals("in", ignoreCase = true),
                            matchUrl = evLink
                        )
                    }
                }
            }
        }

        // For Cricket (or if ESPN scoreboard returned empty), pull live headlines/scores from Cricinfo RSS
        if (matches.isEmpty()) {
            val rssUrl = if (sport == SportCategory.CRICKET) {
                "https://static.cricinfo.com/rss/livescores.xml"
            } else {
                "https://www.espn.com/espn/rss/news"
            }
            val parsedRss = fetchRssItems(rssUrl, limit = 5)
            parsedRss.forEach { (title, link) ->
                val splitVs = title.split(Regex("""\s+v(?:s\.?)?\s+""", RegexOption.IGNORE_CASE))
                val home = splitVs.getOrNull(0)?.trim()?.take(34) ?: title.take(34)
                val away = splitVs.getOrNull(1)?.trim()?.take(34) ?: sport.label
                matches += LiveSportsMatchRow(
                    leagueLabel = sport.label,
                    homeTeam = home,
                    awayTeam = away,
                    homeScore = "",
                    awayScore = "",
                    statusLabel = if (sport == SportCategory.CRICKET) "Live Scoreboard" else "ESPN Update",
                    isLive = sport == SportCategory.CRICKET,
                    matchUrl = link.ifBlank { sport.liveUrl }
                )
            }
        }

        if (matches.isEmpty()) return@withContext null

        val result = LiveSportsWidgetData(
            sportLabel = sport.label,
            headline = "${sport.label} Live Scores & Fixtures",
            matches = matches,
            sourceLabel = if (sport == SportCategory.CRICKET) "ESPNcricinfo Live" else "ESPN Live Scoreboard",
            sourceUrl = sport.liveUrl
        )
        sportsCache[cacheKey] = TimedEntry(result, now)
        result
    }

    /**
     * Fetches live categorized headlines for the Home screen Trending Digest from BBC, Hacker News, and ESPN.
     */
    suspend fun fetchHomeTrendingDigest(forceRefresh: Boolean = false): List<HomeTrendingDigestItem> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (!forceRefresh) {
                digestCache["home"]?.takeIf { now - it.cachedAtMs <= DIGEST_TTL_MS }?.let {
                    return@withContext it.value
                }
            }

            val feeds = listOf(
                Triple("Top News", "BBC News", "https://feeds.bbci.co.uk/news/rss.xml"),
                Triple("World", "BBC World", "https://feeds.bbci.co.uk/news/world/rss.xml"),
                Triple("Tech", "Hacker News", "https://hnrss.org/frontpage?count=5"),
                Triple("Sports", "ESPN", "https://www.espn.com/espn/rss/news")
            )

            val collected = coroutineScope {
                feeds.map { (cat, source, rssUrl) ->
                    async {
                        fetchRssItems(rssUrl, limit = 4).mapIndexed { idx, (title, link) ->
                            val domain = runCatching {
                                java.net.URI(link).host.orEmpty().removePrefix("www.")
                            }.getOrDefault(source.lowercase(Locale.US))
                            HomeTrendingDigestItem(
                                id = "${cat.lowercase(Locale.US)}_$idx",
                                category = cat,
                                title = title,
                                sourceName = source,
                                domain = domain.ifBlank { "news.web" },
                                url = link,
                                searchQuery = title.split(" ").take(6).joinToString(" "),
                                badgeLabel = cat
                            )
                        }
                    }
                }.awaitAll().flatten()
            }

            if (collected.isNotEmpty()) {
                digestCache["home"] = TimedEntry(collected, now)
            }
            collected
        }

    fun parseRssItemsFromXml(xml: String, limit: Int = 5): List<Pair<String, String>> {
        val itemRegex = Regex("""<item\b[^>]*>([\s\S]*?)</item>""", RegexOption.IGNORE_CASE)
        val titleRegex = Regex("""<title\b[^>]*>(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?</title>""", RegexOption.IGNORE_CASE)
        val linkRegex = Regex("""<link\b[^>]*>(?:<!\[CDATA\[)?([\s\S]*?)(?:\]\]>)?</link>""", RegexOption.IGNORE_CASE)
        val results = mutableListOf<Pair<String, String>>()
        for (match in itemRegex.findAll(xml)) {
            if (results.size >= limit) break
            val block = match.groupValues[1]
            val rawTitle = titleRegex.find(block)?.groupValues?.getOrNull(1).orEmpty()
                .replace(Regex("<[^>]+>"), " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace(Regex("\\s+"), " ")
                .trim()
            val rawLink = linkRegex.find(block)?.groupValues?.getOrNull(1).orEmpty().trim()
            if (rawTitle.length >= 8 && rawLink.startsWith("http")) {
                results += rawTitle to rawLink
            }
        }
        return results
    }

    private fun fetchRssItems(rssUrl: String, limit: Int): List<Pair<String, String>> {
        return runCatching {
            val req = Request.Builder().url(rssUrl).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val xml = resp.body?.string().orEmpty().take(120_000)
                parseRssItemsFromXml(xml, limit)
            }
        }.getOrDefault(emptyList())
    }

    private fun wmoWeatherLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }

    fun clearCachesForTest() {
        currencyRateCache.clear()
        weatherCache.clear()
        sportsCache.clear()
        digestCache.clear()
    }
}
