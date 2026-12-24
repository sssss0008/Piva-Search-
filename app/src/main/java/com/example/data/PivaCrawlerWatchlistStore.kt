package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PivaCrawlerScheduleConfig(
    val wifiOnly: Boolean = false,
    val chargingOnly: Boolean = false,
    val autoCacheOfflineReader: Boolean = true,
    val watchlistTopics: List<String> = listOf(
        "AI & Technology",
        "Global Stock Markets",
        "Health & Medicine",
        "Sports & Cricket",
        "World News"
    )
)

/**
 * Local SharedPreferences-backed store for 24/7 Crawler Topic Watchlists, Wi-Fi/Charging
 * battery-aware constraints, and Offline Fast Reader Mode auto-caching preferences.
 */
object PivaCrawlerWatchlistStore {
    private const val PREFS_NAME = "piva_crawler_watchlist_prefs"
    private const val KEY_WIFI_ONLY = "wifi_only"
    private const val KEY_CHARGING_ONLY = "charging_only"
    private const val KEY_AUTO_CACHE_OFFLINE = "auto_cache_offline"
    private const val KEY_WATCHLIST = "watchlist_topics"

    private val _config = MutableStateFlow(PivaCrawlerScheduleConfig())
    val config: StateFlow<PivaCrawlerScheduleConfig> = _config.asStateFlow()

    fun initialize(context: Context?) {
        val ctx = context?.applicationContext ?: return
        runCatching {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedRaw = prefs.getString(KEY_WATCHLIST, null)
            val topics = if (!savedRaw.isNullOrBlank()) {
                savedRaw.split("\n").map { it.trim() }.filter { it.isNotBlank() }.distinct()
            } else {
                _config.value.watchlistTopics
            }
            _config.value = PivaCrawlerScheduleConfig(
                wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false),
                chargingOnly = prefs.getBoolean(KEY_CHARGING_ONLY, false),
                autoCacheOfflineReader = prefs.getBoolean(KEY_AUTO_CACHE_OFFLINE, true),
                watchlistTopics = topics.ifEmpty { listOf("AI & Technology", "World News") }
            )
        }
    }

    fun updateConstraints(
        context: Context?,
        wifiOnly: Boolean? = null,
        chargingOnly: Boolean? = null,
        autoCacheOfflineReader: Boolean? = null
    ): PivaCrawlerScheduleConfig {
        val next = _config.value.copy(
            wifiOnly = wifiOnly ?: _config.value.wifiOnly,
            chargingOnly = chargingOnly ?: _config.value.chargingOnly,
            autoCacheOfflineReader = autoCacheOfflineReader ?: _config.value.autoCacheOfflineReader
        )
        _config.value = next
        persist(context, next)
        return next
    }

    fun addWatchlistTopic(context: Context?, topic: String): PivaCrawlerScheduleConfig {
        val clean = topic.trim()
        if (clean.length < 2) return _config.value
        val nextTopics = (listOf(clean) + _config.value.watchlistTopics)
            .distinctBy { it.lowercase() }
            .take(12)
        val next = _config.value.copy(watchlistTopics = nextTopics)
        _config.value = next
        persist(context, next)
        return next
    }

    fun removeWatchlistTopic(context: Context?, topic: String): PivaCrawlerScheduleConfig {
        val nextTopics = _config.value.watchlistTopics.filterNot { it.equals(topic, ignoreCase = true) }
        val next = _config.value.copy(watchlistTopics = nextTopics)
        _config.value = next
        persist(context, next)
        return next
    }

    private fun persist(context: Context?, cfg: PivaCrawlerScheduleConfig) {
        val ctx = context?.applicationContext ?: return
        runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_WIFI_ONLY, cfg.wifiOnly)
                .putBoolean(KEY_CHARGING_ONLY, cfg.chargingOnly)
                .putBoolean(KEY_AUTO_CACHE_OFFLINE, cfg.autoCacheOfflineReader)
                .putString(KEY_WATCHLIST, cfg.watchlistTopics.joinToString("\n"))
                .apply()
        }
    }
}
