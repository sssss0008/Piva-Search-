package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import java.util.UUID
import kotlin.math.exp
import kotlin.math.ln

data class DomainClickAffinity(
    val domain: String,
    val clickCount: Int = 0,
    val lastClickedAtMs: Long = 0L,
    val recentTopics: List<String> = emptyList()
)

data class PerSiteShieldOverride(
    val domain: String,
    val shieldEnabled: Boolean = true,
    val cookieBannerAutoReject: Boolean = true
)

data class PageHighlightNote(
    val id: String = "note_${UUID.randomUUID().toString().take(8)}",
    val url: String,
    val title: String,
    val domain: String,
    val quoteExcerpt: String = "",
    val noteText: String,
    val accentColorHex: Long = 0xFFF59E0BL,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PersonalizedEngineState(
    val domainAffinities: Map<String, DomainClickAffinity> = emptyMap(),
    val perSiteShieldOverrides: Map<String, PerSiteShieldOverride> = emptyMap(),
    val highlightNotes: List<PageHighlightNote> = emptyList(),
    val totalPersonalizedClicks: Int = 0
)

/**
 * Local-First Personalized Ranking, Per-Site Privacy Shield Overrides, and Highlighted Page Notes Engine.
 * - Zero cloud tracking: all click affinity, per-site shield switches, and highlighted notes stay 100% on-device.
 * - Smooth time-decayed log click affinity boosts frequently trusted domains without creating filter bubbles.
 */
object PivaPersonalizedRankingEngine {

    private const val PREFS_NAME = "piva_personalized_ranking_and_notes_v1"
    private const val KEY_AFFINITIES = "domain_affinities_json"
    private const val KEY_SITE_OVERRIDES = "per_site_shield_overrides_json"
    private const val KEY_NOTES = "highlight_notes_json"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var initialized: Boolean = false

    private val _state = MutableStateFlow(PersonalizedEngineState())
    val state: StateFlow<PersonalizedEngineState> = _state.asStateFlow()

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (initialized) return
        initialized = true
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val affinities = parseAffinities(prefs.getString(KEY_AFFINITIES, null))
            val overrides = parseSiteOverrides(prefs.getString(KEY_SITE_OVERRIDES, null))
            val notes = parseNotes(prefs.getString(KEY_NOTES, null))
            _state.value = PersonalizedEngineState(
                domainAffinities = affinities,
                perSiteShieldOverrides = overrides,
                highlightNotes = notes,
                totalPersonalizedClicks = affinities.values.sumOf { it.clickCount }
            )
        }
    }

    fun normalizeHost(domainOrUrl: String): String {
        val raw = domainOrUrl.trim().lowercase(Locale.US)
        if (raw.isBlank()) return ""
        val host = runCatching {
            if (raw.contains("://")) URI(raw).host else URI("https://$raw").host
        }.getOrNull() ?: raw.substringAfter("://").substringBefore("/")
        return host.removePrefix("www.").removePrefix("m.").substringBefore(":").trim()
    }

    /**
     * Records a local click/open event for a website so future rankings smoothly learn
     * which authoritative domains the user genuinely trusts and reads.
     */
    fun recordResultClick(
        url: String,
        domain: String,
        topicTag: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val host = normalizeHost(domain.ifBlank { url })
        if (host.isBlank() || host.contains("piva")) return

        _state.update { cur ->
            val existing = cur.domainAffinities[host]
            val mergedTopics = buildList {
                if (!topicTag.isNullOrBlank()) add(topicTag.trim().lowercase(Locale.US))
                existing?.recentTopics?.forEach { add(it) }
            }.distinct().take(6)

            val updatedEntry = DomainClickAffinity(
                domain = host,
                clickCount = (existing?.clickCount ?: 0) + 1,
                lastClickedAtMs = nowMs,
                recentTopics = mergedTopics
            )
            val nextMap = cur.domainAffinities.toMutableMap().apply {
                put(host, updatedEntry)
            }
            // Keep top 120 most active domains
            val trimmed = if (nextMap.size > 120) {
                nextMap.entries
                    .sortedByDescending { it.value.lastClickedAtMs }
                    .take(120)
                    .associate { it.key to it.value }
            } else {
                nextMap
            }
            cur.copy(
                domainAffinities = trimmed,
                totalPersonalizedClicks = trimmed.values.sumOf { it.clickCount }
            )
        }
        persistAffinities()
    }

    /**
     * Computes a bounded, time-decayed personalization multiplier in [1.0, 1.48] combining:
     * 1. Explicit user Boost/Block domain preferences (+0.32 boost, or 0.0 for blocked)
     * 2. Smooth logarithmic click affinity decayed with a 30-day half-life (up to +0.22)
     * 3. Same-vertical topic affinity bonus (+0.06)
     */
    fun computePersonalizedMultiplier(
        domainOrUrl: String,
        activeTopic: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Double {
        val host = normalizeHost(domainOrUrl)
        if (host.isBlank()) return 1.0

        val explicitAction = PivaBrowserEcosystemStore.getDomainPreferenceAction(host)
        if (explicitAction == "BLOCK") return 0.0

        val explicitBoost = if (explicitAction == "BOOST") 0.30 else 0.0

        val affinity = _state.value.domainAffinities[host]
        val clickBoost = if (affinity != null && affinity.clickCount > 0) {
            val ageDays = ((nowMs - affinity.lastClickedAtMs).coerceAtLeast(0L)) / 86_400_000.0
            val decay = exp(-ageDays * ln(2.0) / 30.0)
            val logSignal = (ln(1.0 + affinity.clickCount.toDouble()) / ln(12.0)).coerceIn(0.0, 1.0)
            val topicBonus = if (!activeTopic.isNullOrBlank() &&
                affinity.recentTopics.any { it.equals(activeTopic, ignoreCase = true) }
            ) {
                0.06
            } else {
                0.0
            }
            (logSignal * 0.20 * decay) + (topicBonus * decay)
        } else {
            0.0
        }

        return (1.0 + explicitBoost + clickBoost).coerceIn(1.0, 1.48)
    }

    /**
     * Reranks website results using local click affinity + explicit boosted/blocked domains,
     * tagging personalized top matches transparently for the user.
     */
    fun applyPersonalizedAffinityToWebsites(
        websites: List<WebsiteSearchResult>,
        activeTopic: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): List<WebsiteSearchResult> {
        if (websites.isEmpty()) return emptyList()
        return websites
            .mapNotNull { site ->
                val mult = computePersonalizedMultiplier(site.domain.ifBlank { site.url }, activeTopic, nowMs)
                if (mult <= 0.0) return@mapNotNull null
                if (mult <= 1.01) {
                    site
                } else {
                    val upgradedTags = if (mult >= 1.12 && site.tags.none { it.equals("For You", true) }) {
                        (listOf("For You") + site.tags).distinct().take(6)
                    } else {
                        site.tags
                    }
                    site.copy(
                        tags = upgradedTags,
                        score = site.score.copy(totalScore = site.score.totalScore * mult)
                    )
                }
            }
            .sortedByDescending { it.score.totalScore }
    }

    // -------------------------------------------------------------------------
    // Per-Site Privacy Shield & Cookie Popup Auto-Reject Controls
    // -------------------------------------------------------------------------

    fun getSiteShieldOverride(domainOrUrl: String): PerSiteShieldOverride {
        val host = normalizeHost(domainOrUrl)
        val globalCookie = PivaBrowserEcosystemStore.state.value.settings.cookieBannerAutoReject
        val globalShield = PivaPrivacyTelemetryStore.telemetry.value.adBlockerEnabled
        return _state.value.perSiteShieldOverrides[host] ?: PerSiteShieldOverride(
            domain = host,
            shieldEnabled = globalShield,
            cookieBannerAutoReject = globalCookie
        )
    }

    fun isShieldEnabledForUrl(urlOrDomain: String): Boolean {
        val host = normalizeHost(urlOrDomain)
        val override = _state.value.perSiteShieldOverrides[host]
        return override?.shieldEnabled ?: PivaPrivacyTelemetryStore.telemetry.value.adBlockerEnabled
    }

    fun isCookieAutoRejectForUrl(urlOrDomain: String): Boolean {
        val host = normalizeHost(urlOrDomain)
        val override = _state.value.perSiteShieldOverrides[host]
        return override?.cookieBannerAutoReject
            ?: PivaBrowserEcosystemStore.state.value.settings.cookieBannerAutoReject
    }

    fun setSiteShieldEnabled(domainOrUrl: String, enabled: Boolean) {
        val host = normalizeHost(domainOrUrl)
        if (host.isBlank()) return
        _state.update { cur ->
            val current = getSiteShieldOverride(host)
            val updated = current.copy(domain = host, shieldEnabled = enabled)
            cur.copy(perSiteShieldOverrides = cur.perSiteShieldOverrides + (host to updated))
        }
        persistSiteOverrides()
    }

    fun setSiteCookieAutoReject(domainOrUrl: String, enabled: Boolean) {
        val host = normalizeHost(domainOrUrl)
        if (host.isBlank()) return
        _state.update { cur ->
            val current = getSiteShieldOverride(host)
            val updated = current.copy(domain = host, cookieBannerAutoReject = enabled)
            cur.copy(perSiteShieldOverrides = cur.perSiteShieldOverrides + (host to updated))
        }
        persistSiteOverrides()
    }

    // -------------------------------------------------------------------------
    // Highlighted Page Notes (for Offline Reading & PDF / Markdown Export)
    // -------------------------------------------------------------------------

    fun addHighlightNote(
        url: String,
        title: String,
        domain: String,
        noteText: String,
        quoteExcerpt: String = "",
        accentColorHex: Long = 0xFFF59E0BL
    ): PageHighlightNote? {
        val cleanNote = noteText.trim()
        val cleanQuote = quoteExcerpt.trim()
        if (cleanNote.isBlank() && cleanQuote.isBlank()) return null

        val note = PageHighlightNote(
            url = url.trim(),
            title = title.trim().ifBlank { domain },
            domain = normalizeHost(domain.ifBlank { url }),
            quoteExcerpt = cleanQuote.take(400),
            noteText = cleanNote.take(800),
            accentColorHex = accentColorHex
        )
        _state.update { cur ->
            cur.copy(highlightNotes = (listOf(note) + cur.highlightNotes).take(200))
        }
        persistNotes()
        return note
    }

    fun deleteHighlightNote(noteId: String) {
        _state.update { cur ->
            cur.copy(highlightNotes = cur.highlightNotes.filterNot { it.id == noteId })
        }
        persistNotes()
    }

    fun getNotesForUrl(url: String): List<PageHighlightNote> {
        val norm = url.trim().lowercase(Locale.US).trimEnd('/')
        return _state.value.highlightNotes.filter {
            it.url.trim().lowercase(Locale.US).trimEnd('/') == norm
        }
    }

    fun buildAnnotatedArticleHtmlForPdf(
        title: String,
        url: String,
        domain: String,
        bodyParagraphs: List<String>,
        notes: List<PageHighlightNote>
    ): String {
        fun esc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        return buildString {
            append("<!DOCTYPE html><html><head><meta charset='utf-8'>")
            append("<title>${esc(title)}</title>")
            append("<style>")
            append("body{font-family:-apple-system,Roboto,sans-serif;max-width:740px;margin:24px auto;padding:0 16px;color:#111827;line-height:1.65;}")
            append("h1{font-size:24px;margin-bottom:6px;} .meta{color:#4b5563;font-size:12px;margin-bottom:20px;}")
            append(".notes{background:#fffbeb;border-left:4px solid #f59e0b;padding:12px 16px;border-radius:8px;margin:18px 0;}")
            append(".quote{font-style:italic;color:#78350f;margin-bottom:4px;} p{margin:0 0 12px 0;font-size:14px;}")
            append("</style></head><body>")
            append("<h1>${esc(title)}</h1>")
            append("<div class='meta'>Source: ${esc(domain)} &bull; ${esc(url)}</div>")
            if (notes.isNotEmpty()) {
                append("<div class='notes'><strong>Highlighted Notes (${notes.size})</strong>")
                notes.forEach { n ->
                    append("<div style='margin-top:8px;'>")
                    if (n.quoteExcerpt.isNotBlank()) {
                        append("<div class='quote'>\"${esc(n.quoteExcerpt)}\"</div>")
                    }
                    if (n.noteText.isNotBlank()) {
                        append("<div>${esc(n.noteText)}</div>")
                    }
                    append("</div>")
                }
                append("</div>")
            }
            bodyParagraphs.forEach { p ->
                append("<p>${esc(p)}</p>")
            }
            append("</body></html>")
        }
    }

    fun mergeRestoredBackupState(
        notes: List<PageHighlightNote>,
        affinities: Map<String, DomainClickAffinity>,
        siteOverrides: Map<String, PerSiteShieldOverride>
    ) {
        _state.update { cur ->
            val mergedNotes = (notes + cur.highlightNotes)
                .distinctBy { "${it.url.lowercase(Locale.US)}|${it.noteText}|${it.quoteExcerpt}" }
                .take(200)
            val mergedAffinities = cur.domainAffinities.toMutableMap()
            affinities.forEach { (dom, incoming) ->
                val prev = mergedAffinities[dom]
                mergedAffinities[dom] = if (prev == null) {
                    incoming
                } else {
                    prev.copy(
                        clickCount = maxOf(prev.clickCount, incoming.clickCount),
                        lastClickedAtMs = maxOf(prev.lastClickedAtMs, incoming.lastClickedAtMs),
                        recentTopics = (prev.recentTopics + incoming.recentTopics).distinct().take(6)
                    )
                }
            }
            val mergedOverrides = cur.perSiteShieldOverrides + siteOverrides
            cur.copy(
                domainAffinities = mergedAffinities,
                perSiteShieldOverrides = mergedOverrides,
                highlightNotes = mergedNotes,
                totalPersonalizedClicks = mergedAffinities.values.sumOf { it.clickCount }
            )
        }
        persistAffinities()
        persistSiteOverrides()
        persistNotes()
    }

    fun resetForTest() {
        _state.value = PersonalizedEngineState()
    }

    private fun persistAffinities() {
        val ctx = appContext ?: return
        runCatching {
            val arr = JSONArray()
            _state.value.domainAffinities.values.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("domain", item.domain)
                        put("clickCount", item.clickCount)
                        put("lastClickedAtMs", item.lastClickedAtMs)
                        put("recentTopics", JSONArray(item.recentTopics))
                    }
                )
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_AFFINITIES, arr.toString()).apply()
        }
    }

    private fun persistSiteOverrides() {
        val ctx = appContext ?: return
        runCatching {
            val arr = JSONArray()
            _state.value.perSiteShieldOverrides.values.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("domain", item.domain)
                        put("shieldEnabled", item.shieldEnabled)
                        put("cookieBannerAutoReject", item.cookieBannerAutoReject)
                    }
                )
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_SITE_OVERRIDES, arr.toString()).apply()
        }
    }

    private fun persistNotes() {
        val ctx = appContext ?: return
        runCatching {
            val arr = JSONArray()
            _state.value.highlightNotes.forEach { n ->
                arr.put(
                    JSONObject().apply {
                        put("id", n.id)
                        put("url", n.url)
                        put("title", n.title)
                        put("domain", n.domain)
                        put("quoteExcerpt", n.quoteExcerpt)
                        put("noteText", n.noteText)
                        put("accentColorHex", n.accentColorHex)
                        put("createdAtMs", n.createdAtMs)
                    }
                )
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_NOTES, arr.toString()).apply()
        }
    }

    private fun parseAffinities(raw: String?): Map<String, DomainClickAffinity> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val domain = obj.optString("domain").trim()
                    if (domain.isBlank()) continue
                    val topicsArr = obj.optJSONArray("recentTopics")
                    val topics = buildList {
                        if (topicsArr != null) {
                            for (j in 0 until topicsArr.length()) {
                                val t = topicsArr.optString(j)
                                if (t.isNotBlank()) add(t)
                            }
                        }
                    }
                    put(
                        domain,
                        DomainClickAffinity(
                            domain = domain,
                            clickCount = obj.optInt("clickCount", 1),
                            lastClickedAtMs = obj.optLong("lastClickedAtMs", 0L),
                            recentTopics = topics
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseSiteOverrides(raw: String?): Map<String, PerSiteShieldOverride> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val domain = obj.optString("domain").trim()
                    if (domain.isBlank()) continue
                    put(
                        domain,
                        PerSiteShieldOverride(
                            domain = domain,
                            shieldEnabled = obj.optBoolean("shieldEnabled", true),
                            cookieBannerAutoReject = obj.optBoolean("cookieBannerAutoReject", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseNotes(raw: String?): List<PageHighlightNote> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    if (url.isBlank()) continue
                    add(
                        PageHighlightNote(
                            id = obj.optString("id").ifBlank { "note_$i" },
                            url = url,
                            title = obj.optString("title"),
                            domain = obj.optString("domain"),
                            quoteExcerpt = obj.optString("quoteExcerpt"),
                            noteText = obj.optString("noteText"),
                            accentColorHex = obj.optLong("accentColorHex", 0xFFF59E0BL),
                            createdAtMs = obj.optLong("createdAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
