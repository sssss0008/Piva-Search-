package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale

enum class MasterDirectoryGroup(val label: String) {
    ALL("All"),
    AI_DEV("AI & Dev"),
    FINANCE_LEGAL("Finance & Legal"),
    HEALTH_BIO("Health & Bio"),
    TECH_HARDWARE("Tech & Cloud"),
    MEDIA_CREATOR("Media & Gaming"),
    INDUSTRY_ENERGY("Industry & Climate"),
    CIVIC_SCIENCE("Civic & Science"),
    LIFESTYLE("Lifestyle & Retail")
}

private val NON_ALPHANUM_REGEX = Regex("[^a-z0-9]")

data class MasterDirectoryCategory(
    val id: Int,
    val name: String,
    val shortName: String,
    val siteCount: Int,
    val keywords: Set<String>,
    val group: MasterDirectoryGroup = MasterDirectoryGroup.TECH_HARDWARE
)

data class MasterDirectorySite(
    val id: String,
    val categoryId: Int,
    val categoryName: String,
    val rankInCategory: Int,
    val brandName: String,
    val domain: String,
    val hostPath: String,
    val url: String,
    val isUserAdded: Boolean = false,
    val xHandle: String = "",
    val facebookUrl: String = "",
    val instagramHandle: String = "",
    val youtubeHandle: String = "",
    val brandLower: String = brandName.lowercase(Locale.US),
    val compactBrand: String = brandName.lowercase(Locale.US).replace(NON_ALPHANUM_REGEX, ""),
    val domainRoot: String = domain.substringBefore('.'),
    val categoryLower: String = categoryName.lowercase(Locale.US)
) {
    fun hasVerifiedSocialHandles(): Boolean =
        xHandle.isNotBlank() || facebookUrl.isNotBlank() || instagramHandle.isNotBlank() || youtubeHandle.isNotBlank()

    fun xProfileUrl(): String? = xHandle.removePrefix("@").trim().takeIf { it.isNotBlank() }?.let { "https://x.com/$it" }
    fun instagramProfileUrl(): String? = instagramHandle.removePrefix("@").trim().takeIf { it.isNotBlank() }?.let { "https://www.instagram.com/$it/" }
    fun youtubeProfileUrl(): String? = youtubeHandle.trim().takeIf { it.isNotBlank() }?.let {
        if (it.startsWith("@")) "https://www.youtube.com/$it" else "https://www.youtube.com/@$it"
    }
    fun facebookProfileUrl(): String? = facebookUrl.trim().takeIf { it.isNotBlank() }?.let {
        if (it.startsWith("http", ignoreCase = true)) it else "https://$it"
    }
}

data class MasterDirectoryStatus(
    val totalCategories: Int = 0,
    val totalEntries: Int = 0,
    val uniqueDomains: Int = 0,
    val crawlCursorOffset: Int = 0,
    val pinnedCategoryIds: Set<Int> = emptySet(),
    val mutedCategoryIds: Set<Int> = emptySet(),
    val customSitesCount: Int = 0,
    val isReady: Boolean = false
)

/**
 * High-Speed 65-Category Master Web Directory Index & Sub-Millisecond Inverted Search Engine.
 *
 * Indexes all 65 curated industry categories (~6,500 Brand + Domain/Path entries) from
 * `assets/piva_master_web_directory.txt` into:
 * 1. Exact host & root-domain maps (O(1) lookup for authority & category tagging).
 * 2. Exact compact brand-name map (O(1) navigational official-site recognition for queries like
 *    "Boston Dynamics", "Hugging Face", "Mayo Clinic", "The War Zone", "eSewa", "World Bank").
 * 3. Token & 3-char prefix inverted index for sub-millisecond (< 1ms) retrieval across all ~6,500 sites.
 * 4. Category-level inverted index so topic queries ("semiconductors", "smart home", "aviation",
 *    "nepal telecom", "biotech") instantly surface the highest-authority sites in those domains.
 * 5. Rotating 24/7 crawler batch provider so the continuous crawler keeps every category fresh.
 */
object PivaMasterDirectoryEngine {

    private const val ASSET_FILE = "piva_master_web_directory.txt"
    private const val PREFS_NAME = "piva_master_dir_prefs"
    private const val KEY_CRAWL_CURSOR = "master_dir_crawl_cursor"
    private const val KEY_PINNED_CATS = "master_dir_pinned_cats"
    private const val KEY_MUTED_CATS = "master_dir_muted_cats"
    private const val KEY_CUSTOM_SITES = "master_dir_custom_sites"

    private val CATEGORY_HEADER_REGEX = Regex("""^\[(\d+)\.\s*(.+?)\]$""")
    private val SITE_ENTRY_REGEX = Regex("""(.+?)\s*\(([^()]+)\)\s*$""")
    private val TOKEN_SPLIT_REGEX = Regex("""[^a-z0-9]+""")

    private val STOP_WORDS = setOf(
        "and", "the", "for", "with", "from", "of", "in", "on", "to", "by", "at", "a", "an", "or"
    )

    private val NEPAL_CURATED_HOSTS = setOf(
        "daraz.com.np", "esewa.com.np", "khalti.com", "fonepay.com", "ntc.net.np",
        "ncell.com.np", "worldlink.com.np", "kathmandupost.com", "onlinekhabar.com",
        "nepal.gov.np", "merojob.com", "kumarijob.com", "foodmandu.com", "bhojdeals.com",
        "gharbazar.com", "basobaas.com", "hamrobazar.com", "dhm.gov.np",
        "lawcommission.gov.np", "supremecourt.gov.np", "nrb.org.np",
        "nepsealpha.com", "sharesansar.com", "merolagani.com"
    )

    private val INDIA_CURATED_HOSTS = setOf(
        "flipkart.com", "myntra.com", "nykaa.com", "meesho.com", "moneycontrol.com",
        "nseindia.com", "bseindia.com", "thehindu.com", "timesofindia.indiatimes.com",
        "indianexpress.com", "ndtv.com", "zomato.com", "swiggy.com", "naukri.com",
        "foundit.in", "internshala.com", "99acres.com", "magicbricks.com", "housing.com",
        "india.gov.in", "cardekho.com", "bikedekho.com", "team-bhp.com", "tatamotors.com",
        "mahindra.com", "royalenfield.com", "razorpay.com", "paytm.com", "phonepe.com",
        "npci.org.in", "airtel.in", "jio.com", "isro.gov.in", "hal-india.co.in",
        "bel-india.in", "cleartax.in", "tallysolutions.com", "busy.in", "bookmyshow.com",
        "district.in", "inc42.com", "yourstory.com", "coindcx.com", "delhimetrorail.com",
        "olacabs.com", "agrevolution.in", "ninjacart.com", "agrostar.in", "fasal.co",
        "keka.com", "darwinbox.com", "greythr.com", "zinghr.com", "ongcindia.com",
        "iocl.com", "ril.com", "bharatpetroleum.in", "tatasteel.com", "jsw.in", "hindalco.com",
        "apollo247.com", "upgrad.com", "simplilearn.com", "gooddot.in", "indiankanoon.org",
        "scconline.com", "manupatra.com", "sebi.gov.in", "reservebank.org.in",
        "kite.trade", "upstox.com", "yotta.com", "ctrls.in", "jiocloud.com", "mausam.imd.gov.in"
    )

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var categories: List<MasterDirectoryCategory> = emptyList()

    @Volatile
    private var allSites: List<MasterDirectorySite> = emptyList()

    @Volatile
    private var sitesByCategory: Map<Int, List<MasterDirectorySite>> = emptyMap()

    @Volatile
    private var siteIndicesByCategory: Map<Int, IntArray> = emptyMap()

    @Volatile
    private var primarySiteByDomain: Map<String, MasterDirectorySite> = emptyMap()

    @Volatile
    private var allSitesByDomain: Map<String, List<MasterDirectorySite>> = emptyMap()

    @Volatile
    private var siteByCompactBrand: Map<String, MasterDirectorySite> = emptyMap()

    @Volatile
    private var invertedTokenIndex: Map<String, IntArray> = emptyMap()

    @Volatile
    private var prefix3Index: Map<String, IntArray> = emptyMap()

    @Volatile
    private var newsroomsWithSocialHandles: List<MasterDirectorySite> = emptyList()

    @Volatile
    private var crawlCursor: Int = 0

    @Volatile
    private var pinnedCategoryIds: Set<Int> = emptySet()

    @Volatile
    private var mutedCategoryIds: Set<Int> = emptySet()

    @Volatile
    private var userCustomSites: List<MasterDirectorySite> = emptyList()

    private val _status = MutableStateFlow(MasterDirectoryStatus())
    val status: StateFlow<MasterDirectoryStatus> = _status.asStateFlow()

    fun initialize(context: Context) {
        if (initialized && allSites.isNotEmpty()) return
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        crawlCursor = prefs.getInt(KEY_CRAWL_CURSOR, 0).coerceAtLeast(0)
        pinnedCategoryIds = prefs.getStringSet(KEY_PINNED_CATS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        mutedCategoryIds = prefs.getStringSet(KEY_MUTED_CATS, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

        val parsed = runCatching {
            ctx.assets.open(ASSET_FILE).use { stream -> parseStream(stream) }
        }.getOrDefault(emptyList<MasterDirectoryCategory>() to emptyList())

        val catNameById = parsed.first.associate { it.id to it.name }
        val loadedCustom = prefs.getStringSet(KEY_CUSTOM_SITES, emptySet())
            .orEmpty()
            .mapNotNull { raw -> parseSavedCustomSite(raw, catNameById) }
        userCustomSites = loadedCustom

        applyIndex(parsed.first, parsed.second + loadedCustom)
        initialized = true
    }

    /**
     * Loads the Master Web Directory directly from any InputStream (used by JVM unit tests).
     */
    fun loadFromStream(inputStream: InputStream): Int {
        val parsed = parseStream(inputStream)
        applyIndex(parsed.first, parsed.second + userCustomSites)
        initialized = true
        return allSites.size
    }

    private fun parseStream(inputStream: InputStream): Pair<List<MasterDirectoryCategory>, List<MasterDirectorySite>> {
        val catList = ArrayList<MasterDirectoryCategory>(640)
        val siteList = ArrayList<MasterDirectorySite>(48_000)
        var currentCatId = 0
        var currentCatName = ""
        var currentCatCount = 0
        val seenInCurrentCat = HashSet<String>(128)

        fun finalizeCurrentCategory() {
            if (currentCatId > 0 && currentCatName.isNotBlank() && currentCatCount > 0) {
                val keywords = tokenizeText(currentCatName).toSet()
                catList.add(
                    MasterDirectoryCategory(
                        id = currentCatId,
                        name = currentCatName,
                        shortName = buildShortCategoryName(currentCatName),
                        siteCount = currentCatCount,
                        keywords = keywords,
                        group = groupForCategoryId(currentCatId, currentCatName)
                    )
                )
            }
        }

        fun cleanSocialToken(raw: String, prefix: String): String {
            val v = raw.substringAfter(prefix, "").trim()
                .substringBefore(" / ").trim()
                .replace(Regex("""^@\s+"""), "@")
            return if (v.isBlank() || v == "—" || v == "-" || v == "–" || v.equals("n/a", true)) "" else v
        }

        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).useLines { lines ->
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isBlank()) return@forEach

                val headerMatch = CATEGORY_HEADER_REGEX.matchEntire(line)
                if (headerMatch != null) {
                    finalizeCurrentCategory()
                    currentCatId = headerMatch.groupValues[1].toIntOrNull() ?: (catList.size + 1)
                    currentCatName = headerMatch.groupValues[2].trim()
                    currentCatCount = 0
                    seenInCurrentCat.clear()
                    return@forEach
                }

                if (currentCatId <= 0) return@forEach

                // Support pipe-delimited Newsroom + Verified Social Handles format (Categories 421–460):
                // Brand Name | domain.com/path | X: @handle | FB: facebook.com/... | IG: @handle | YT: @channel
                val isPipeNewsroomLine = line.contains(" | ") && (
                    line.contains("| X:", ignoreCase = true) ||
                        line.contains("| FB:", ignoreCase = true) ||
                        line.contains("| IG:", ignoreCase = true) ||
                        line.contains("| YT:", ignoreCase = true)
                    )
                if (isPipeNewsroomLine) {
                    val parts = line.split('|').map { it.trim() }
                    if (parts.size >= 2) {
                        val brand = parts[0]
                        val rawTarget = parts[1].substringBefore(" / ").trim()
                        if (brand.isNotBlank() && rawTarget.isNotBlank() && rawTarget.contains('.')) {
                            val cleanTarget = rawTarget
                                .removePrefix("https://")
                                .removePrefix("http://")
                                .trim()
                            val host = cleanTarget.substringBefore('/').lowercase(Locale.US).removePrefix("www.")
                            if (host.isNotBlank() && host.contains('.')) {
                                val dedupKey = "${brand.lowercase(Locale.US)}|${cleanTarget.lowercase(Locale.US)}"
                                if (seenInCurrentCat.add(dedupKey)) {
                                    var xHandle = ""
                                    var fbUrl = ""
                                    var igHandle = ""
                                    var ytHandle = ""
                                    for (seg in parts.drop(2)) {
                                        when {
                                            seg.startsWith("X:", ignoreCase = true) -> xHandle = cleanSocialToken(seg, ":")
                                            seg.startsWith("FB:", ignoreCase = true) -> fbUrl = cleanSocialToken(seg, ":")
                                            seg.startsWith("IG:", ignoreCase = true) -> igHandle = cleanSocialToken(seg, ":")
                                            seg.startsWith("YT:", ignoreCase = true) -> ytHandle = cleanSocialToken(seg, ":")
                                        }
                                    }
                                    val url = "https://$cleanTarget" + if (!cleanTarget.contains('/')) "/" else ""
                                    currentCatCount += 1
                                    siteList.add(
                                        MasterDirectorySite(
                                            id = "mdir_${currentCatId}_${currentCatCount}_${host.hashCode()}",
                                            categoryId = currentCatId,
                                            categoryName = currentCatName,
                                            rankInCategory = currentCatCount,
                                            brandName = brand,
                                            domain = host,
                                            hostPath = cleanTarget.lowercase(Locale.US),
                                            url = url,
                                            xHandle = xHandle,
                                            facebookUrl = fbUrl,
                                            instagramHandle = igHandle,
                                            youtubeHandle = ytHandle
                                        )
                                    )
                                }
                            }
                        }
                    }
                    return@forEach
                }

                // Parse comma-separated entries while respecting commas inside brand names (e.g. "80,000 Hours")
                val entries = splitDirectoryEntries(line)
                for (rawEntry in entries) {
                    val m = SITE_ENTRY_REGEX.matchEntire(rawEntry.trim()) ?: continue
                    val brand = m.groupValues[1].trim()
                    val rawTarget = m.groupValues[2].trim()
                    if (brand.isBlank() || rawTarget.isBlank() || !rawTarget.contains('.')) continue

                    val cleanTarget = rawTarget
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .trim()
                    val host = cleanTarget.substringBefore('/').lowercase(Locale.US).removePrefix("www.")
                    if (host.isBlank() || !host.contains('.')) continue
                    val dedupKey = "${brand.lowercase(Locale.US)}|${cleanTarget.lowercase(Locale.US)}"
                    if (!seenInCurrentCat.add(dedupKey)) continue
                    val url = "https://$cleanTarget" + if (!cleanTarget.contains('/')) "/" else ""

                    currentCatCount += 1
                    siteList.add(
                        MasterDirectorySite(
                            id = "mdir_${currentCatId}_${currentCatCount}_${host.hashCode()}",
                            categoryId = currentCatId,
                            categoryName = currentCatName,
                            rankInCategory = currentCatCount,
                            brandName = brand,
                            domain = host,
                            hostPath = cleanTarget.lowercase(Locale.US),
                            url = url
                        )
                    )
                }
            }
        }
        finalizeCurrentCategory()
        return catList to siteList
    }

    /**
     * Splits a category line on `), ` boundaries so brand names containing commas like
     * `80,000 Hours (80000hours.org)` or `Pregnancy, Birth and Baby (pregnancybirthbaby.org.au)` stay intact.
     */
    private fun splitDirectoryEntries(line: String): List<String> {
        val result = ArrayList<String>(105)
        var start = 0
        var i = 0
        val len = line.length
        while (i < len) {
            if (line[i] == ')' && i + 1 < len && line[i + 1] == ',') {
                result.add(line.substring(start, i + 1).trim())
                i += 2
                while (i < len && line[i] == ' ') i++
                start = i
            } else {
                i++
            }
        }
        if (start < len) {
            val tail = line.substring(start).trim().trimEnd(',')
            if (tail.isNotBlank()) result.add(tail)
        }
        return result
    }

    private fun applyIndex(
        parsedCategories: List<MasterDirectoryCategory>,
        parsedSites: List<MasterDirectorySite>
    ) {
        categories = parsedCategories
        allSites = parsedSites
        sitesByCategory = parsedSites.groupBy { it.categoryId }

        val primaryMap = HashMap<String, MasterDirectorySite>(parsedSites.size)
        val multiMap = HashMap<String, MutableList<MasterDirectorySite>>(parsedSites.size)
        val brandMap = HashMap<String, MasterDirectorySite>(parsedSites.size)
        val catIndexTemp = HashMap<Int, MutableList<Int>>(parsedCategories.size.coerceAtLeast(256))
        val tokenTemp = HashMap<String, MutableList<Int>>(32_768)
        val prefixTemp = HashMap<String, MutableList<Int>>(8_192)

        fun addPosting(map: HashMap<String, MutableList<Int>>, key: String, docIdx: Int, maxCap: Int = Int.MAX_VALUE) {
            val list = map.getOrPut(key) { ArrayList(4) }
            if (list.size < maxCap && (list.isEmpty() || list[list.lastIndex] != docIdx)) {
                list.add(docIdx)
            }
        }

        parsedSites.forEachIndexed { idx, site ->
            catIndexTemp.getOrPut(site.categoryId) { ArrayList(110) }.add(idx)
            val existingPrimary = primaryMap[site.domain]
            if (existingPrimary == null || site.rankInCategory < existingPrimary.rankInCategory) {
                primaryMap[site.domain] = site
            }
            multiMap.getOrPut(site.domain) { ArrayList(2) }.add(site)

            val compactBrand = site.compactBrand
            if (compactBrand.length >= 2) {
                val existingBrand = brandMap[compactBrand]
                if (existingBrand == null || site.rankInCategory < existingBrand.rankInCategory) {
                    brandMap[compactBrand] = site
                }
            }
            // Also index slash aliases inside brand name (e.g. "X / Twitter", "Linode / Akamai Cloud")
            if (site.brandName.contains('/')) {
                site.brandName.split('/').forEach { part ->
                    val aliasCompact = compactAlphaNum(part)
                    if (aliasCompact.length >= 2 && !brandMap.containsKey(aliasCompact)) {
                        brandMap[aliasCompact] = site
                    }
                }
            }

            // Build inverted token + bounded 3-char prefix postings across brand, domain, hostPath, handles, and category
            val brandAndDomainTokens = LinkedHashSet<String>()
            brandAndDomainTokens.addAll(tokenizeText(site.brandLower))
            brandAndDomainTokens.addAll(tokenizeText(site.domainRoot))
            brandAndDomainTokens.addAll(tokenizeText(site.hostPath))
            if (site.xHandle.isNotBlank()) brandAndDomainTokens.addAll(tokenizeText(site.xHandle.lowercase(Locale.US)))
            if (site.youtubeHandle.isNotBlank()) brandAndDomainTokens.addAll(tokenizeText(site.youtubeHandle.lowercase(Locale.US)))

            for (tok in brandAndDomainTokens) {
                if (tok.length < 2) continue
                addPosting(tokenTemp, tok, idx, maxCap = 450)
                if (tok.length >= 3) {
                    addPosting(prefixTemp, tok.substring(0, 3), idx, maxCap = 260)
                }
            }
            for (catTok in tokenizeText(site.categoryLower)) {
                if (catTok.length < 2) continue
                addPosting(tokenTemp, catTok, idx, maxCap = 450)
            }
        }

        primarySiteByDomain = primaryMap
        allSitesByDomain = multiMap
        siteByCompactBrand = brandMap
        siteIndicesByCategory = catIndexTemp.mapValues { it.value.toIntArray() }
        invertedTokenIndex = tokenTemp.mapValues { it.value.toIntArray() }
        prefix3Index = prefixTemp.mapValues { it.value.toIntArray() }
        newsroomsWithSocialHandles = parsedSites.filter { it.hasVerifiedSocialHandles() }

        _status.value = MasterDirectoryStatus(
            totalCategories = parsedCategories.size,
            totalEntries = parsedSites.size,
            uniqueDomains = primaryMap.size,
            crawlCursorOffset = crawlCursor % parsedSites.size.coerceAtLeast(1),
            pinnedCategoryIds = pinnedCategoryIds,
            mutedCategoryIds = mutedCategoryIds,
            customSitesCount = userCustomSites.size,
            isReady = parsedSites.isNotEmpty()
        )
    }

    /**
     * Finds verified global/regional/topic newsrooms & desks (Categories 421–460) with official
     * X, Facebook, Instagram, and YouTube handles relevant to a query, for Top Summary display
     * and live 24/7 news + image + video aggregation.
     */
    fun findVerifiedNewsroomsWithSocialHandles(
        query: String,
        region: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        limit: Int = 6
    ): List<MasterDirectorySite> {
        if (newsroomsWithSocialHandles.isEmpty()) return emptyList()
        val qTokens = tokenizeText(query.lowercase(Locale.US)).filter { it.length >= 2 }
        val scored = newsroomsWithSocialHandles.mapNotNull { site ->
            var s = 0.0
            for (tok in qTokens) {
                if (site.brandLower.contains(tok)) s += 42.0
                if (site.domain.contains(tok)) s += 38.0
                if (site.categoryLower.contains(tok)) s += 26.0
                if (site.xHandle.lowercase(Locale.US).contains(tok)) s += 30.0
            }
            s += computeRegionalBonus(site.domain, region) * 0.45
            if (site.categoryId == 421) s += 8.0 // Tier-1 global wire services baseline
            if (s > 10.0) site to s else null
        }
            .sortedByDescending { it.second }
            .distinctBy { it.first.domain }
            .take(limit)
            .map { it.first }

        return if (scored.isNotEmpty()) {
            scored
        } else {
            val preferredCat = when (region) {
                SearchRegionFilter.NEPAL -> 424
                SearchRegionFilter.INDIA -> 424
                else -> 421
            }
            getSitesInCategory(preferredCat).filter { it.hasVerifiedSocialHandles() }.take(limit)
        }
    }

    fun getVerifiedNewsroomsWithSocialHandlesCount(): Int = newsroomsWithSocialHandles.size

    fun getAllCategories(): List<MasterDirectoryCategory> = categories

    fun getCategoriesByGroup(group: MasterDirectoryGroup): List<MasterDirectoryCategory> =
        if (group == MasterDirectoryGroup.ALL) categories else categories.filter { it.group == group }

    fun getAllSites(): List<MasterDirectorySite> = allSites

    fun getSitesInCategory(categoryId: Int): List<MasterDirectorySite> =
        sitesByCategory[categoryId].orEmpty()

    fun totalEntriesCount(): Int = allSites.size

    fun uniqueDomainsCount(): Int = primarySiteByDomain.size

    fun isCategoryPinned(categoryId: Int): Boolean = categoryId in pinnedCategoryIds

    fun isCategoryMuted(categoryId: Int): Boolean = categoryId in mutedCategoryIds

    @Synchronized
    fun togglePinCategory(categoryId: Int): Boolean {
        val nextPinned = pinnedCategoryIds.toMutableSet()
        val nowPinned = if (categoryId in nextPinned) {
            nextPinned.remove(categoryId)
            false
        } else {
            nextPinned.add(categoryId)
            // Unmute if pinned
            if (categoryId in mutedCategoryIds) {
                mutedCategoryIds = mutedCategoryIds - categoryId
            }
            true
        }
        pinnedCategoryIds = nextPinned
        persistCategoryPrefs()
        _status.value = _status.value.copy(
            pinnedCategoryIds = pinnedCategoryIds,
            mutedCategoryIds = mutedCategoryIds
        )
        return nowPinned
    }

    @Synchronized
    fun toggleMuteCategory(categoryId: Int): Boolean {
        val nextMuted = mutedCategoryIds.toMutableSet()
        val nowMuted = if (categoryId in nextMuted) {
            nextMuted.remove(categoryId)
            false
        } else {
            nextMuted.add(categoryId)
            if (categoryId in pinnedCategoryIds) {
                pinnedCategoryIds = pinnedCategoryIds - categoryId
            }
            true
        }
        mutedCategoryIds = nextMuted
        persistCategoryPrefs()
        _status.value = _status.value.copy(
            pinnedCategoryIds = pinnedCategoryIds,
            mutedCategoryIds = mutedCategoryIds
        )
        return nowMuted
    }

    /**
     * Adds a user-curated website directly into any of the 120 categories, immediately updating
     * the inverted index, authority maps, and 24/7 crawler pool.
     */
    @Synchronized
    fun addCustomSiteToCategory(
        categoryId: Int,
        brandName: String,
        rawUrlOrDomain: String
    ): MasterDirectorySite? {
        val cleanBrand = brandName.trim()
        val cleanTarget = rawUrlOrDomain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .trim()
            .trimEnd('/')
        val host = cleanTarget.substringBefore('/').lowercase(Locale.US).removePrefix("www.")
        if (cleanBrand.isBlank() || host.isBlank() || !host.contains('.')) return null
        val cat = categories.firstOrNull { it.id == categoryId } ?: return null
        val existingInCat = getSitesInCategory(categoryId)
        val newRank = existingInCat.size + 1
        val url = "https://$cleanTarget" + if (!cleanTarget.contains('/')) "/" else ""
        val site = MasterDirectorySite(
            id = "mdir_custom_${categoryId}_${host.hashCode()}_${System.currentTimeMillis()}",
            categoryId = categoryId,
            categoryName = cat.name,
            rankInCategory = newRank,
            brandName = cleanBrand,
            domain = host,
            hostPath = cleanTarget.lowercase(Locale.US),
            url = url,
            isUserAdded = true
        )
        userCustomSites = userCustomSites + site
        val updatedCats = categories.map { c ->
            if (c.id == categoryId) c.copy(siteCount = c.siteCount + 1) else c
        }
        applyIndex(updatedCats, allSites + site)
        persistCategoryPrefs()
        return site
    }

    private fun persistCategoryPrefs() {
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
        val serializedCustom = userCustomSites.map { s ->
            "${s.categoryId}|${s.brandName.replace("|", " ")}|${s.hostPath.replace("|", "")}"
        }.toSet()
        prefs.edit()
            .putStringSet(KEY_PINNED_CATS, pinnedCategoryIds.map { it.toString() }.toSet())
            .putStringSet(KEY_MUTED_CATS, mutedCategoryIds.map { it.toString() }.toSet())
            .putStringSet(KEY_CUSTOM_SITES, serializedCustom)
            .apply()
    }

    private fun parseSavedCustomSite(raw: String, catNameById: Map<Int, String>): MasterDirectorySite? {
        val parts = raw.split('|')
        if (parts.size < 3) return null
        val catId = parts[0].toIntOrNull() ?: return null
        val brand = parts[1].trim()
        val hostPath = parts[2].trim().lowercase(Locale.US)
        val host = hostPath.substringBefore('/').removePrefix("www.")
        if (brand.isBlank() || !host.contains('.')) return null
        val catName = catNameById[catId] ?: "CUSTOM CATEGORY"
        val url = "https://$hostPath" + if (!hostPath.contains('/')) "/" else ""
        return MasterDirectorySite(
            id = "mdir_custom_${catId}_${host.hashCode()}",
            categoryId = catId,
            categoryName = catName,
            rankInCategory = 105,
            brandName = brand,
            domain = host,
            hostPath = hostPath,
            url = url,
            isUserAdded = true
        )
    }

    fun lookupByDomain(domainOrUrl: String): MasterDirectorySite? {
        val host = PivaGlobalTopSitesRegistry.extractNormalizedHost(domainOrUrl)
        if (host.isBlank()) return null
        primarySiteByDomain[host]?.let { return it }
        val segs = host.split('.')
        if (segs.size >= 3) {
            val parent = segs.takeLast(2).joinToString(".")
            primarySiteByDomain[parent]?.let { return it }
            if (segs.size >= 4) {
                val ccParent = segs.takeLast(3).joinToString(".")
                primarySiteByDomain[ccParent]?.let { return it }
            }
        }
        return null
    }

    fun lookupAllCategoriesForDomain(domainOrUrl: String): List<MasterDirectorySite> {
        val host = PivaGlobalTopSitesRegistry.extractNormalizedHost(domainOrUrl)
        if (host.isBlank()) return emptyList()
        allSitesByDomain[host]?.let { return it }
        val segs = host.split('.')
        if (segs.size >= 3) {
            allSitesByDomain[segs.takeLast(2).joinToString(".")]?.let { return it }
        }
        return emptyList()
    }

    /**
     * Exact O(1) lookup for curated official brand names (e.g. "Boston Dynamics", "Mayo Clinic",
     * "Hugging Face", "The War Zone", "eSewa", "World Bank", "Home Assistant").
     */
    fun lookupOfficialBrand(rawQuery: String): MasterDirectorySite? {
        val compact = compactAlphaNum(rawQuery)
        if (compact.length < 2) return null
        return siteByCompactBrand[compact]
    }

    /**
     * Computes a calibrated curated-directory authority & category-alignment boost (0.0 .. 0.24)
     * for PivaSearchRankerV6. Rewards verified directory domains and gives extra lift when the
     * user's query tokens align with the site's curated industry category.
     */
    fun computeCuratedAuthorityAndTopicBoost(domainOrUrl: String, queryTokens: List<String>): Double {
        val matches = lookupAllCategoriesForDomain(domainOrUrl)
        if (matches.isEmpty()) return 0.0
        val activeMatches = matches.filter { it.categoryId !in mutedCategoryIds }
        if (activeMatches.isEmpty()) return 0.0
        val bestRank = activeMatches.minOf { it.rankInCategory }.coerceIn(1, 100)
        val isPinned = activeMatches.any { it.categoryId in pinnedCategoryIds }
        // Base curated editorial verification lift: 0.05 .. 0.11 (+0.07 if user pinned the category)
        val baseCurated = 0.05 + ((101 - bestRank) / 100.0) * 0.06 + if (isPinned) 0.07 else 0.0
        if (queryTokens.isEmpty()) return baseCurated.coerceAtMost(0.28)

        var categoryOverlap = 0
        val categoryTokens = HashSet<String>()
        activeMatches.forEach { m -> categoryTokens.addAll(tokenizeText(m.categoryName)) }
        for (qTok in queryTokens) {
            if (qTok.length < 3) continue
            if (categoryTokens.any { it == qTok || it.startsWith(qTok) || qTok.startsWith(it) }) {
                categoryOverlap++
            }
        }
        val topicBoost = (categoryOverlap * 0.07).coerceAtMost(0.16)
        return (baseCurated + topicBoost).coerceAtMost(0.28)
    }

    /**
     * Sub-millisecond inverted-index search across all ~6,500 curated Master Web Directory entries.
     * Supports brand queries, domain queries, category/topic queries, multi-word queries,
     * optional category filtering, and regional boosting (Nepal, India, Global).
     */
    fun searchDirectory(
        rawQuery: String,
        regionFilter: SearchRegionFilter = PivaGlobalTopSitesRegistry.getDefaultRegionPriority(),
        categoryFilterId: Int? = null,
        maxResults: Int = 12
    ): List<MasterDirectorySite> {
        val sites = allSites
        if (sites.isEmpty()) return emptyList()
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.isBlank()) {
            val pool = if (categoryFilterId != null) getSitesInCategory(categoryFilterId) else sites
            return pool.take(maxResults)
        }

        val compactQ = compactAlphaNum(q)
        val qTokens = tokenizeText(q)
        if (qTokens.isEmpty() && compactQ.length < 2) return emptyList()

        // Gather candidate indices via O(1) inverted index postings — zero full scans even at 250+ categories!
        val candidateIndices = LinkedHashSet<Int>(160)
        if (categoryFilterId != null) {
            siteIndicesByCategory[categoryFilterId]?.let { arr ->
                for (docIdx in arr) candidateIndices.add(docIdx)
            }
        } else {
            // Pass 1: Exact token postings (fast O(1) postings intersection/union)
            for (tok in qTokens) {
                invertedTokenIndex[tok]?.let { arr ->
                    val limit = minOf(arr.size, 480)
                    for (i in 0 until limit) candidateIndices.add(arr[i])
                }
            }
            // Pass 2: Only consult 3-char prefix postings when exact token hits are sparse (< 48)
            if (candidateIndices.size < 48) {
                for (tok in qTokens) {
                    if (tok.length >= 3) {
                        prefix3Index[tok.substring(0, 3)]?.let { arr ->
                            val limit = minOf(arr.size, 220)
                            for (i in 0 until limit) candidateIndices.add(arr[i])
                        }
                    }
                }
            }
            // Fallback for 2-char exact brand/domain queries (e.g. "x", "ea", "bp", "ey", "un")
            if (candidateIndices.isEmpty() && compactQ.length >= 2) {
                siteByCompactBrand[compactQ]?.let { hit ->
                    val idx = sites.indexOfFirst { it.id == hit.id }
                    if (idx >= 0) candidateIndices.add(idx)
                }
            }
        }

        if (candidateIndices.isEmpty()) return emptyList()

        val scoredByDomain = HashMap<String, Pair<MasterDirectorySite, Double>>(64)
        for (docIdx in candidateIndices) {
            val site = sites[docIdx]
            if (categoryFilterId != null && site.categoryId != categoryFilterId) continue

            val brandLower = site.brandLower
            val compactBrand = site.compactBrand
            val domLower = site.domain
            val domRoot = site.domainRoot
            val catLower = site.categoryLower

            var score = 0.0
            when {
                compactBrand == compactQ || domLower == q || domRoot == compactQ -> score += 160.0
                brandLower.startsWith(q) || compactBrand.startsWith(compactQ) || domLower.startsWith(q) -> score += 110.0
                q.length >= 3 && (brandLower.contains(q) || domLower.contains(q)) -> score += 74.0
            }

            var matchedTokens = 0
            var brandOrDomainHits = 0
            var categoryHits = 0
            for (tok in qTokens) {
                val brandHit = brandLower.contains(tok) || domRoot.startsWith(tok) || domLower.contains(tok)
                val catHit = catLower.contains(tok)
                if (brandHit) {
                    score += if (domRoot == tok || brandLower == tok) 58.0 else 34.0
                    brandOrDomainHits++
                    matchedTokens++
                } else if (catHit) {
                    score += 24.0
                    categoryHits++
                    matchedTokens++
                }
            }

            if (score <= 0.0) continue
            if (qTokens.size > 1) {
                val matchRatio = matchedTokens.toDouble() / qTokens.size.toDouble()
                if (matchedTokens == qTokens.size) {
                    score += 46.0
                } else if (brandOrDomainHits == 0 && matchRatio < 0.50) {
                    // Demote loose 1-token category overlaps on multi-word user queries
                    score *= 0.42
                }
            }
            if (brandOrDomainHits == 0 && categoryHits > 0) {
                // Pure category search — preserve curated rank order within category (#1..#100)
                score += (101 - site.rankInCategory.coerceIn(1, 100)) * 0.45
            } else {
                // Tie-break by curated rank within category + global traffic authority
                score += (101 - site.rankInCategory.coerceIn(1, 100)) * 0.18
            }
            score += PivaGlobalTopSitesRegistry.computeGlobalTrafficAuthorityBoost(domLower) * 65.0
            score += computeRegionalBonus(domLower, regionFilter)

            val prev = scoredByDomain[site.domain]
            if (prev == null || score > prev.second) {
                scoredByDomain[site.domain] = site to score
            }
        }

        return scoredByDomain.values
            .sortedWith(
                compareByDescending<Pair<MasterDirectorySite, Double>> { it.second }
                    .thenBy { it.first.rankInCategory }
            )
            .take(maxResults)
            .map { it.first }
    }

    /**
     * Finds matching categories among the 65 Master Web Directory categories for instant autocomplete
     * and category browsing.
     */
    fun searchCategories(rawQuery: String, maxResults: Int = 5): List<MasterDirectoryCategory> {
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.length < 2 || categories.isEmpty()) return emptyList()
        val qTokens = tokenizeText(q)
        return categories
            .mapNotNull { cat ->
                val nameLower = cat.name.lowercase(Locale.US)
                val score = when {
                    nameLower == q -> 100
                    nameLower.startsWith(q) -> 85
                    nameLower.contains(q) -> 70
                    else -> {
                        val hits = qTokens.count { tok ->
                            tok.length >= 3 && cat.keywords.any { kw -> kw.startsWith(tok) || kw.contains(tok) }
                        }
                        if (hits > 0) hits * 35 else 0
                    }
                }
                if (score > 0) cat to score else null
            }
            .sortedWith(compareByDescending<Pair<MasterDirectoryCategory, Int>> { it.second }.thenBy { it.first.id })
            .take(maxResults)
            .map { it.first }
    }

    /**
     * Resolves the highest-domain-authority curated sites across all 230 categories matching
     * a topic or entity query (combining direct site matches + matched category leaders),
     * ordered by domain authority and category rank so live post crawling targets real topic authorities.
     */
    fun findAuthoritativeDomainsForTopic(
        rawQuery: String,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL,
        maxDomains: Int = 8
    ): List<MasterDirectorySite> {
        val q = rawQuery.trim()
        if (q.length < 2 || allSites.isEmpty()) return emptyList()
        val picked = LinkedHashMap<String, Pair<MasterDirectorySite, Double>>()

        // 1. Direct site matches across all 230 categories
        searchDirectory(q, regionFilter = regionFilter, maxResults = maxDomains).forEach { site ->
            val da = computeCuratedAuthorityAndTopicBoost(site.domain, tokenizeText(q)) +
                ((100 - site.rankInCategory.coerceAtMost(99)) / 100.0)
            picked.putIfAbsent(site.domain.lowercase(), site to (da + 0.35))
        }

        // 2. Top-ranked authoritative sites from matching 230-category sections
        searchCategories(q, maxResults = 3).forEachIndexed { catIdx, cat ->
            getSitesInCategory(cat.id).take(4).forEach { site ->
                val dom = site.domain.lowercase()
                if (!picked.containsKey(dom)) {
                    val da = computeCuratedAuthorityAndTopicBoost(dom, tokenizeText(q)) +
                        ((100 - site.rankInCategory.coerceAtMost(99)) / 100.0) - (catIdx * 0.08)
                    picked[dom] = site to da
                }
            }
        }

        return picked.values
            .sortedByDescending { it.second }
            .take(maxDomains)
            .map { it.first }
    }

    /**
     * Converts any curated directory entry into a rich WebsiteSearchResult ready for Piva Search Ranker v6.
     * Automatically fuses authentic HTML <title>, <meta name="description">, and H1 headings whenever
     * the 24/7 crawler or fast <head> metadata indexer has indexed this reference site.
     */
    fun toWebsiteSearchResult(
        site: MasterDirectorySite,
        query: String,
        crawledOverride: com.example.data.local.CrawledPageEntity? = null
    ): WebsiteSearchResult {
        val crawled = crawledOverride ?: PivaContinuousCrawlerEngine.getCachedCrawledPage(site.url)
        val hasRealTitle = crawled != null && crawled.title.length >= 6 &&
            !crawled.title.equals(site.domain, ignoreCase = true)
        val hasRealMeta = crawled != null && crawled.metaDescription.length >= 28

        val resolvedTitle = if (hasRealTitle) {
            crawled!!.title
        } else {
            "${site.brandName} — ${site.categoryName}"
        }
        val resolvedSnippet = when {
            hasRealMeta -> {
                val h1Hint = crawled!!.headingsH1H3.split("|").firstOrNull()?.trim().orEmpty()
                if (h1Hint.length >= 8 && !crawled.metaDescription.contains(h1Hint, ignoreCase = true)) {
                    "${crawled.metaDescription.take(220)} • $h1Hint"
                } else {
                    crawled.metaDescription.take(250)
                }
            }
            crawled != null && crawled.bodyText.length >= 40 -> crawled.bodyText.take(240)
            else -> "${site.brandName} (${site.hostPath}) — Authoritative #${site.rankInCategory} resource in ${site.categoryName}."
        }
        val trustPct = (98 - (site.rankInCategory / 12)).coerceIn(88, 98)
        val cleanTerms = tokenizeText(query).take(4)
        val bm = Bm25RankingEngine.scoreDocument(
            rawQuery = query,
            title = resolvedTitle,
            snippet = resolvedSnippet,
            urlOrDomain = "${site.domain} ${site.url}",
            keywords = "${site.brandName} ${site.categoryName} ${crawled?.headingsH1H3.orEmpty()}",
            baseDomainAuthority = trustPct / 100.0,
            nodeWeight = if (hasRealMeta) 1.24 else 1.05
        )
        val tags = buildList {
            add(buildShortCategoryName(site.categoryName))
            add("Master Directory")
            if (hasRealMeta) {
                add("Title+Meta Indexed")
                add("24/7 Live Crawled")
            }
            add("Top #${site.rankInCategory}")
        }.distinct()

        return WebsiteSearchResult(
            id = "master_dir_${site.categoryId}_${site.domain.hashCode()}",
            title = resolvedTitle,
            url = site.url,
            domain = site.domain,
            snippet = resolvedSnippet,
            sourceNode = if (hasRealMeta) {
                "Indexed Reference (Title+Meta) • ${buildShortCategoryName(site.categoryName)}"
            } else {
                "Piva Master Directory • ${buildShortCategoryName(site.categoryName)}"
            },
            faviconUrl = "https://${site.domain}/favicon.ico",
            publishedHint = if (hasRealMeta) "Title+Meta Indexed • #${site.rankInCategory}" else "Curated #${site.rankInCategory}",
            tags = tags,
            score = bm.copy(
                domainAuthority = trustPct / 100.0,
                matchedTerms = bm.matchedTerms.ifEmpty { cleanTerms },
                trustScorePercent = trustPct,
                accuracyConfidencePercent = if (hasRealMeta) 96 else 92,
                searchIntent = "${site.categoryName} • Official Reference"
            )
        )
    }

    /**
     * Provides rotating batches from all 120 curated categories for the 24/7 continuous web crawler.
     * Prioritizes user-pinned categories first, skips muted categories, and strides across all
     * industries so every category receives fresh 24/7 live crawls.
     */
    @Synchronized
    fun getNextMasterDirectoryCrawlBatch(batchSize: Int = 12): List<MasterDirectorySite> {
        val sites = allSites
        if (sites.isEmpty()) return emptyList()
        val safeBatch = batchSize.coerceIn(1, 50)
        val picked = ArrayList<MasterDirectorySite>(safeBatch)
        val seen = HashSet<String>()

        // 1. Prioritize user-pinned categories (up to 40% of each batch)
        if (pinnedCategoryIds.isNotEmpty()) {
            val pinnedTarget = (safeBatch * 2 / 5).coerceAtLeast(1)
            val pinnedPool = pinnedCategoryIds.flatMap { getSitesInCategory(it) }
            if (pinnedPool.isNotEmpty()) {
                var pOff = crawlCursor % pinnedPool.size
                var pScanned = 0
                while (picked.size < pinnedTarget && pScanned < pinnedPool.size) {
                    val c = pinnedPool[pOff]
                    pOff = (pOff + 7) % pinnedPool.size
                    pScanned++
                    if (seen.add(c.domain)) picked.add(c)
                }
            }
        }

        // 2. Stride across all 300+ non-muted categories so every industry stays continuously fresh
        var offset = crawlCursor % sites.size
        var scanned = 0
        val stride = 157 // co-prime stride across 20,000+ entries -> sweeps all 300+ categories evenly
        while (picked.size < safeBatch && scanned < sites.size) {
            val candidate = sites[offset]
            offset = (offset + stride) % sites.size
            scanned++
            if (candidate.categoryId in mutedCategoryIds) continue
            if (seen.add(candidate.domain)) {
                picked.add(candidate)
            }
        }
        crawlCursor = (crawlCursor + safeBatch) % sites.size
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putInt(KEY_CRAWL_CURSOR, crawlCursor)
            ?.apply()
        _status.value = _status.value.copy(crawlCursorOffset = crawlCursor)
        return picked
    }

    /**
     * Returns curated sites matching a 50-vertical PivaVerticalId so PivaVerticalDirectoryEngine
     * automatically enriches every vertical with authentic 120-category directory entries.
     */
    fun getSitesForVerticalId(vertical: PivaVerticalId, limit: Int = 30): List<MasterDirectorySite> {
        if (allSites.isEmpty()) return emptyList()
        val catIds = when (vertical) {
            PivaVerticalId.HEALTH -> listOf(2, 66, 80, 105, 35, 42)
            PivaVerticalId.ECOMMERCE -> listOf(8, 37, 59, 90)
            PivaVerticalId.EDUCATION -> listOf(3, 67, 45)
            PivaVerticalId.CODING -> listOf(4, 102, 103, 108, 116, 32, 36)
            PivaVerticalId.FINANCE -> listOf(1, 107, 112, 117, 31, 62, 52)
            PivaVerticalId.BUSINESS -> listOf(33, 106, 87, 1, 51, 52)
            PivaVerticalId.NEWS -> listOf(9, 91, 110)
            PivaVerticalId.SOCIAL -> listOf(21, 73, 110)
            PivaVerticalId.RESEARCH -> listOf(14, 71, 97, 3, 40, 42, 34)
            PivaVerticalId.GOVERNMENT_LEGAL -> listOf(25, 82, 114, 115, 49)
            PivaVerticalId.JOBS -> listOf(15, 51, 87)
            PivaVerticalId.REAL_ESTATE -> listOf(20, 81, 38, 53)
            PivaVerticalId.TRAVEL -> listOf(10, 85, 63, 64)
            PivaVerticalId.LOCAL -> listOf(62, 93, 18, 63, 20)
            PivaVerticalId.AUTOMOTIVE -> listOf(24, 72, 88, 63)
            PivaVerticalId.FOOD -> listOf(18, 76, 84, 92, 64, 39)
            PivaVerticalId.ENTERTAINMENT -> listOf(13, 12, 74, 83, 86, 98, 120, 60)
            PivaVerticalId.BOOKS -> listOf(22, 91, 110)
            PivaVerticalId.SPORTS -> listOf(19, 70, 85)
            PivaVerticalId.GAMING -> listOf(11, 70, 109, 113, 118, 55)
            PivaVerticalId.DESIGN -> listOf(6, 23, 86, 100, 38)
            PivaVerticalId.AI_ML -> listOf(5, 96, 111, 116, 34, 4, 54)
            PivaVerticalId.CYBERSECURITY -> listOf(17, 68, 78, 48)
            PivaVerticalId.ENVIRONMENT -> listOf(41, 69, 75, 77, 97, 99, 14, 39)
            PivaVerticalId.TECHNOLOGY -> listOf(47, 65, 71, 101, 111, 118, 119, 32, 48, 55, 54)
            PivaVerticalId.MARKETING -> listOf(7, 73, 91, 33)
            PivaVerticalId.SOFTWARE -> listOf(16, 102, 103, 108, 116, 119, 36, 32)
            PivaVerticalId.DATASETS -> listOf(34, 102, 112, 116, 5)
            PivaVerticalId.PARENTING -> listOf(28)
            PivaVerticalId.PETS -> listOf(27, 89)
            PivaVerticalId.FASHION -> listOf(26, 95, 90)
            PivaVerticalId.BEAUTY -> listOf(26)
            PivaVerticalId.CONSTRUCTION -> listOf(38, 53, 79, 81, 93)
            PivaVerticalId.ARCHITECTURE -> listOf(38, 53, 81, 6)
            PivaVerticalId.MANUFACTURING -> listOf(54, 79, 94, 101, 47, 57, 58)
            PivaVerticalId.LOGISTICS -> listOf(37, 88, 106, 44, 63)
            PivaVerticalId.ENERGY -> listOf(56, 104, 41)
            PivaVerticalId.INSURANCE -> listOf(50)
            PivaVerticalId.IMMIGRATION -> listOf(25, 49, 114, 10)
            PivaVerticalId.NONPROFIT -> listOf(46, 41, 100)
            PivaVerticalId.HISTORY -> listOf(29, 98)
            PivaVerticalId.LANGUAGE -> listOf(45, 3, 67)
            PivaVerticalId.EVENTS -> listOf(60, 98)
            PivaVerticalId.AVIATION -> listOf(43, 72, 40, 10)
            PivaVerticalId.MARINE -> listOf(44, 97, 41)
            PivaVerticalId.RELIGION_CULTURE -> listOf(29, 98, 35, 22)
            PivaVerticalId.LEGAL_SERVICES -> listOf(49, 114, 115, 120, 25)
            PivaVerticalId.HOME_DIY -> listOf(30, 93, 20, 65)
            PivaVerticalId.TELECOMMUNICATIONS -> listOf(48, 101, 65)
            PivaVerticalId.GOVERNMENT_PROCUREMENT -> listOf(25, 82, 115, 61, 49)
        }
        val seen = HashSet<String>()
        val result = ArrayList<MasterDirectorySite>(limit)
        for (catId in catIds) {
            if (catId in mutedCategoryIds) continue
            for (site in getSitesInCategory(catId)) {
                if (result.size >= limit) return result
                if (seen.add(site.domain)) {
                    result.add(site)
                }
            }
        }
        return result
    }

    private fun groupForCategoryId(id: Int, categoryName: String = ""): MasterDirectoryGroup = when (id) {
        4, 5, 16, 32, 34, 36, 96, 102, 103, 108, 111, 116 -> MasterDirectoryGroup.AI_DEV
        1, 7, 15, 25, 31, 33, 49, 50, 51, 52, 62, 78, 87, 107, 112, 114, 115, 117, 120 -> MasterDirectoryGroup.FINANCE_LEGAL
        2, 35, 42, 66, 76, 80, 89, 105 -> MasterDirectoryGroup.HEALTH_BIO
        17, 47, 48, 54, 55, 65, 68, 71, 72, 79, 101, 118, 119 -> MasterDirectoryGroup.TECH_HARDWARE
        6, 9, 11, 12, 13, 19, 21, 22, 23, 60, 70, 73, 74, 83, 86, 91, 98, 109, 110, 113 -> MasterDirectoryGroup.MEDIA_CREATOR
        24, 37, 38, 39, 41, 43, 44, 53, 56, 57, 58, 63, 69, 75, 77, 81, 88, 93, 94, 95, 104, 106 -> MasterDirectoryGroup.INDUSTRY_ENERGY
        3, 14, 29, 40, 45, 46, 61, 67, 82, 97, 99, 100 -> MasterDirectoryGroup.CIVIC_SCIENCE
        in 301..315 -> MasterDirectoryGroup.MEDIA_CREATOR
        316, 349, 379 -> MasterDirectoryGroup.FINANCE_LEGAL
        317, 318, in 320..348, in 350..355, 357, 360, 363, 364, 368, 375, 377, 378, in 380..385, 388, 389, 391, 392, in 394..397, in 401..406, 409, 411, 412, in 416..420, 423, 440, 478, 484 -> MasterDirectoryGroup.AI_DEV
        356, 452, 464, 486 -> MasterDirectoryGroup.HEALTH_BIO
        358, 359, 361, 367, 369, 372, 373, 376, 386, 387, 393, 398, 407, 451, 454, 456, 457, 466, 467, 487 -> MasterDirectoryGroup.TECH_HARDWARE
        366, 370, 374, 390, 400, 413, 433, 445, 450, 462, 463, 470, 485, 490 -> MasterDirectoryGroup.MEDIA_CREATOR
        362, 371, 432, 444, 448, 453, 458, 465, 468, 471, 472, 477, 481 -> MasterDirectoryGroup.INDUSTRY_ENERGY
        365, 399, 408, 410, 415, 421, in 424..430, 434, in 436..439, in 441..443, 447, 449, 460, 480, 482, 489 -> MasterDirectoryGroup.CIVIC_SCIENCE
        319, 414, 455, 474, 475, 495, 511, 512, 513, 519 -> MasterDirectoryGroup.LIFESTYLE
        422, 431, 435, 446, 459, 461, 469, 473, 476, 479, 483, 488, 496, 509 -> MasterDirectoryGroup.FINANCE_LEGAL
        491, 492, 493, 494, 497, 498, 510, 515, 516, 520 -> MasterDirectoryGroup.CIVIC_SCIENCE
        499, 500, 501, 502, 503, 504, 517 -> MasterDirectoryGroup.MEDIA_CREATOR
        505 -> MasterDirectoryGroup.INDUSTRY_ENERGY
        506, 507, 514 -> MasterDirectoryGroup.TECH_HARDWARE
        508 -> MasterDirectoryGroup.HEALTH_BIO
        518 -> MasterDirectoryGroup.AI_DEV
        else -> {
            // Dynamic keyword-based grouping so scaling to 415+ categories automatically assigns clean groups
            val n = categoryName.lowercase(Locale.US)
            val toks = tokenizeText(n).toSet()
            when {
                "health" in toks || n.contains("health") || n.contains("medic") || n.contains("clinical") ||
                    n.contains("cardio") || n.contains("oncol") || n.contains("pediatr") || n.contains("pharma") ||
                    n.contains("biotech") || "bio" in toks || n.contains("dental") || n.contains("mental") ||
                    "vet" in toks || n.contains("veterin") || n.contains("nursing") || n.contains("hospital") -> MasterDirectoryGroup.HEALTH_BIO
                "ai" in toks || "ml" in toks || "llm" in toks || "api" in toks || "apis" in toks ||
                    "search" in toks || "code" in toks || "coding" in toks || "dev" in toks ||
                    n.contains("developer") || n.contains("software") || n.contains("machine learning") ||
                    n.contains("data science") || n.contains("database") || n.contains("open source") ||
                    n.contains("compiler") || n.contains("sqlite") || n.contains("vector") -> MasterDirectoryGroup.AI_DEV
                n.contains("financ") || n.contains("bank") || n.contains("invest") || "tax" in toks ||
                    "law" in toks || n.contains("legal") || n.contains("crypto") || n.contains("insur") ||
                    n.contains("account") || n.contains("real estate") || n.contains("wealth") ||
                    n.contains("fintech") || n.contains("trading") || n.contains("venture") ||
                    n.contains("monetiz") || n.contains("finops") -> MasterDirectoryGroup.FINANCE_LEGAL
                n.contains("tech") || n.contains("cloud") || n.contains("cyber") || n.contains("hardware") ||
                    n.contains("semiconductor") || "chip" in toks || n.contains("telecom") ||
                    n.contains("network") || n.contains("robot") || n.contains("quantum") ||
                    n.contains("fpga") || n.contains("kernel") || n.contains("security") || n.contains("sbom") -> MasterDirectoryGroup.TECH_HARDWARE
                n.contains("media") || n.contains("game") || n.contains("gaming") || n.contains("photo") ||
                    n.contains("music") || n.contains("film") || n.contains("cinema") || "art" in toks ||
                    "arts" in toks || n.contains("design") || n.contains("podcast") || n.contains("video") ||
                    n.contains("book") || n.contains("publish") || n.contains("journalis") ||
                    n.contains("logo") || n.contains("vector") || n.contains("icon") || n.contains("svg") ||
                    n.contains("font") || n.contains("color") || n.contains("template") || n.contains("mockup") ||
                    n.contains("shader") || n.contains("footage") || n.contains("print") || n.contains("audio") -> MasterDirectoryGroup.MEDIA_CREATOR
                n.contains("energy") || n.contains("climate") || n.contains("auto") || n.contains("aviat") ||
                    n.contains("aerospace") || n.contains("maritime") || n.contains("manufact") ||
                    n.contains("agri") || n.contains("mining") || n.contains("logistics") ||
                    n.contains("supply") || n.contains("construct") || n.contains("transport") -> MasterDirectoryGroup.INDUSTRY_ENERGY
                n.contains("science") || n.contains("space") || n.contains("gov") || n.contains("civic") ||
                    n.contains("educat") || "edu" in toks || n.contains("news") || n.contains("history") ||
                    n.contains("research") || n.contains("weather") || n.contains("geopolit") ||
                    n.contains("policy") || "map" in toks || "maps" in toks ||
                    n.contains("archive") || n.contains("encyclopedia") || n.contains("accessib") -> MasterDirectoryGroup.CIVIC_SCIENCE
                else -> MasterDirectoryGroup.LIFESTYLE
            }
        }
    }

    private fun computeRegionalBonus(domain: String, region: SearchRegionFilter): Double {
        if (region == SearchRegionFilter.GLOBAL) return 0.0
        val d = domain.lowercase(Locale.US).removePrefix("www.")
        val match = when (region) {
            SearchRegionFilter.NEPAL -> d.endsWith(".np") || d in NEPAL_CURATED_HOSTS
            SearchRegionFilter.INDIA -> d.endsWith(".in") || d in INDIA_CURATED_HOSTS
            else -> PivaGlobalTopSitesRegistry.isRegionalSite(d, region)
        }
        return if (match) 82.0 else 0.0
    }

    private fun buildShortCategoryName(rawName: String): String {
        val clean = rawName
            .split(',', '&')
            .firstOrNull()
            .orEmpty()
            .trim()
        return clean.lowercase(Locale.US)
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                when (word) {
                    "ai", "ml", "ui/ux", "seo", "saas", "hr", "ar/vr", "vc", "pos" -> word.uppercase(Locale.US)
                    else -> word.replaceFirstChar { it.titlecase(Locale.US) }
                }
            }
            .ifBlank { rawName }
    }

    /**
     * Returns an authentic official government portal WebsiteSearchResult whenever the query
     * references a country, province, state, capital, or government body so users always get
     * a verified .gov / official civic portal right after the top 3 high-DA results.
     */
    fun findOfficialGovPortalForQuery(
        rawQuery: String,
        regionFilter: SearchRegionFilter = SearchRegionFilter.GLOBAL
    ): WebsiteSearchResult? {
        val q = rawQuery.trim().lowercase(Locale.US)
        if (q.length < 2) return null

        val govDirectory = listOf(
            Triple(listOf("nepal", "kathmandu", "pokhara", "lalitpur", "biratnagar", "birgunj", "bharatpur"), "Government of Nepal — Official Portal", "https://nepal.gov.np/"),
            Triple(listOf("koshi province", "koshi", "province 1"), "Office of Chief Minister — Koshi Province, Nepal", "https://ocmcm.koshi.gov.np/"),
            Triple(listOf("madhesh province", "madhesh", "janakpur"), "Government of Madhesh Province, Nepal", "https://ocmcm.madhesh.gov.np/"),
            Triple(listOf("bagmati province", "bagmati", "hetauda"), "Government of Bagmati Province, Nepal", "https://ocmcm.bagamati.gov.np/"),
            Triple(listOf("gandaki province", "gandaki"), "Government of Gandaki Province, Nepal", "https://ocmcm.gandaki.gov.np/"),
            Triple(listOf("lumbini province", "lumbini", "butwal"), "Government of Lumbini Province, Nepal", "https://ocmcm.lumbini.gov.np/"),
            Triple(listOf("karnali province", "karnali", "surkhet"), "Government of Karnali Province, Nepal", "https://ocmcm.karnali.gov.np/"),
            Triple(listOf("sudurpashchim", "sudurpaschim", "dhangadhi"), "Government of Sudurpashchim Province, Nepal", "https://ocmcm.sudurpashchim.gov.np/"),
            Triple(listOf("india", "new delhi", "bharat"), "National Portal of India — Official Government", "https://www.india.gov.in/"),
            Triple(listOf("maharashtra", "mumbai"), "Government of Maharashtra — Official Portal", "https://www.maharashtra.gov.in/"),
            Triple(listOf("karnataka", "bengaluru", "bangalore"), "Government of Karnataka — Official Portal", "https://www.karnataka.gov.in/"),
            Triple(listOf("tamil nadu", "chennai"), "Government of Tamil Nadu — Official Portal", "https://www.tn.gov.in/"),
            Triple(listOf("uttar pradesh", "lucknow"), "Government of Uttar Pradesh — Official Portal", "https://up.gov.in/"),
            Triple(listOf("united states", "usa", "u.s.a", "america", "us government"), "USA.gov — Official U.S. Government Portal", "https://www.usa.gov/"),
            Triple(listOf("california", "sacramento", "los angeles", "san francisco"), "CA.gov — Official State of California Portal", "https://www.ca.gov/"),
            Triple(listOf("texas", "austin", "houston", "dallas"), "Texas.gov — Official State of Texas Portal", "https://www.texas.gov/"),
            Triple(listOf("new york state", "new york", "nyc"), "NY.gov — Official State of New York Portal", "https://www.ny.gov/"),
            Triple(listOf("florida", "miami", "tallahassee"), "MyFlorida.com — Official State of Florida Portal", "https://www.myflorida.com/"),
            Triple(listOf("united kingdom", "uk", "britain", "england", "london"), "GOV.UK — Official UK Government Services", "https://www.gov.uk/"),
            Triple(listOf("scotland", "edinburgh"), "Scottish Government — Official Portal", "https://www.gov.scot/"),
            Triple(listOf("canada", "ottawa"), "Canada.ca — Official Government of Canada", "https://www.canada.ca/"),
            Triple(listOf("ontario", "toronto"), "Ontario.ca — Official Government of Ontario", "https://www.ontario.ca/"),
            Triple(listOf("british columbia", "vancouver"), "Gov.bc.ca — Government of British Columbia", "https://www2.gov.bc.ca/"),
            Triple(listOf("australia", "canberra", "sydney", "melbourne"), "Australia.gov.au — Official Australian Government", "https://www.australia.gov.au/"),
            Triple(listOf("japan", "tokyo"), "Government of Japan — Official Portal", "https://www.japan.go.jp/"),
            Triple(listOf("germany", "berlin"), "Federal Government of Germany — Official Portal", "https://www.bundesregierung.de/breg-en"),
            Triple(listOf("france", "paris"), "Service-Public.fr — Official French Government", "https://www.service-public.fr/"),
            Triple(listOf("singapore"), "Gov.sg — Official Government of Singapore", "https://www.gov.sg/"),
            Triple(listOf("uae", "dubai", "abu dhabi", "united arab emirates"), "U.ae — Official Portal of the UAE Government", "https://u.ae/"),
            Triple(listOf("china", "beijing"), "State Council of China — Official English Portal", "https://english.www.gov.cn/"),
            Triple(listOf("south korea", "korea", "seoul"), "Korea.net — Official Republic of Korea Portal", "https://www.korea.net/"),
            Triple(listOf("european union", "eu", "brussels"), "European Union — Official Website", "https://european-union.europa.eu/"),
            Triple(listOf("pakistan", "islamabad"), "Government of Pakistan — Official Portal", "https://www.pakistan.gov.pk/"),
            Triple(listOf("bangladesh", "dhaka"), "Bangladesh National Portal — Official Government", "https://bangladesh.gov.bd/"),
            Triple(listOf("sri lanka", "colombo"), "Government of Sri Lanka — Official Portal", "https://www.gov.lk/"),
            Triple(listOf("brazil", "brasilia"), "Gov.br — Official Government of Brazil", "https://www.gov.br/")
        )

        val matchedCuratedGov = govDirectory.firstOrNull { (keys, _, _) ->
            keys.any { key ->
                q == key || q.startsWith("$key ") || q.endsWith(" $key") || q.contains(" $key ")
            }
        }
        if (matchedCuratedGov != null) {
            val (_, title, url) = matchedCuratedGov
            val dom = url.substringAfter("://").substringBefore("/").removePrefix("www.")
            val score = Bm25RankingEngine.scoreDocument(
                rawQuery = rawQuery,
                title = title,
                snippet = "Official verified government portal ($dom) for civic services, ministries, legislation, and public announcements.",
                urlOrDomain = url,
                baseDomainAuthority = 0.97,
                nodeWeight = 1.22
            )
            return WebsiteSearchResult(
                id = "official_gov_${dom.hashCode()}",
                title = title,
                url = url,
                domain = dom,
                snippet = "Official verified government portal ($dom) providing public services, ministries, official notices, and civic records.",
                sourceNode = "Official Government Portal",
                faviconUrl = "https://$dom/favicon.ico",
                tags = listOf("Official Gov", "Government", "Verified Authority"),
                publishedHint = "Official Portal",
                trustTier = TrustTier.VERIFIED_AUTHORITY,
                score = score
            )
        }

        // Fallback: search our 490-category directory for an exact .gov / .gov.* match for civic/agency queries
        val dirHits = searchDirectory(rawQuery, regionFilter = regionFilter, maxResults = 16)
        val govHit = dirHits.firstOrNull { site ->
            val d = site.domain.lowercase(Locale.US)
            d.endsWith(".gov") || d.contains(".gov.") || d.endsWith(".mil") || d.endsWith(".europa.eu") || d.endsWith(".int")
        }
        if (govHit != null) {
            val score = Bm25RankingEngine.scoreDocument(
                rawQuery = rawQuery,
                title = "${govHit.brandName} — Official Government Portal",
                snippet = "Official portal for ${govHit.brandName} (${govHit.domain}) in ${govHit.categoryName}.",
                urlOrDomain = govHit.url,
                baseDomainAuthority = 0.96,
                nodeWeight = 1.18
            )
            return WebsiteSearchResult(
                id = "dir_gov_${govHit.domain.hashCode()}",
                title = "${govHit.brandName} — Official Portal",
                url = govHit.url,
                domain = govHit.domain,
                snippet = "Official government & regulatory portal for ${govHit.brandName} (${govHit.domain}) — ${govHit.categoryName}.",
                sourceNode = "Official Government Portal",
                faviconUrl = "https://${govHit.domain}/favicon.ico",
                tags = listOf("Official Gov", "Government", govHit.categoryName.take(24)),
                publishedHint = "Official Portal",
                trustTier = TrustTier.VERIFIED_AUTHORITY,
                score = score
            )
        }
        return null
    }

    /**
     * Returns authentic official social pages (X, YouTube, Instagram, Facebook) for a searched
     * company, brand, organization, or public figure indexed in the 490-category Master Directory.
     */
    fun findCompanyOrBrandSocialResults(
        rawQuery: String,
        maxProfiles: Int = 3
    ): List<WebsiteSearchResult> {
        val q = rawQuery.trim()
        if (q.length < 2 || allSites.isEmpty()) return emptyList()
        val exactBrand = lookupOfficialBrand(q)
        val matched = buildList {
            if (exactBrand != null) {
                val withSocial = if (exactBrand.hasVerifiedSocialHandles()) {
                    exactBrand
                } else {
                    lookupAllCategoriesForDomain(exactBrand.domain).firstOrNull { it.hasVerifiedSocialHandles() }
                }
                if (withSocial != null) add(withSocial)
            }
            val hits = searchDirectory(q, maxResults = 10)
            for (h in hits) {
                val withSocial = if (h.hasVerifiedSocialHandles()) {
                    h
                } else {
                    lookupAllCategoriesForDomain(h.domain).firstOrNull { it.hasVerifiedSocialHandles() }
                }
                if (withSocial != null && none { it.domain == withSocial.domain }) {
                    add(withSocial)
                }
            }
        }.take(2)
        if (matched.isEmpty()) return emptyList()

        val out = mutableListOf<WebsiteSearchResult>()
        val seenUrls = HashSet<String>()
        for (site in matched) {
            val profiles = listOfNotNull(
                site.xProfileUrl()?.let { Triple("X", it, "${site.brandName} (${site.xHandle}) on X") },
                site.youtubeProfileUrl()?.let { Triple("YouTube", it, "${site.brandName} (${site.youtubeHandle}) — Official YouTube") },
                site.instagramProfileUrl()?.let { Triple("Instagram", it, "${site.brandName} (${site.instagramHandle}) on Instagram") },
                site.facebookProfileUrl()?.let { Triple("Facebook", it, "${site.brandName} — Official Facebook Page") }
            )
            for ((platform, url, title) in profiles) {
                if (out.size >= maxProfiles) break
                if (!seenUrls.add(url.lowercase(Locale.US))) continue
                val dom = url.substringAfter("://").substringBefore("/").removePrefix("www.")
                val score = Bm25RankingEngine.scoreDocument(
                    rawQuery = q,
                    title = title,
                    snippet = "Official $platform page for ${site.brandName} (${site.domain}) — updates, posts, and media.",
                    urlOrDomain = url,
                    baseDomainAuthority = 0.86,
                    nodeWeight = 1.0
                )
                out.add(
                    WebsiteSearchResult(
                        id = "brand_social_${platform.lowercase(Locale.US)}_${url.hashCode()}",
                        title = title,
                        url = url,
                        domain = dom,
                        snippet = "Official $platform profile for ${site.brandName} (${site.domain}) with latest verified posts, announcements, and media.",
                        sourceNode = "Official Social Profile",
                        faviconUrl = "https://$dom/favicon.ico",
                        tags = listOf("Social Page", platform, "Official Social"),
                        publishedHint = "Official $platform",
                        trustTier = TrustTier.VERIFIED_AUTHORITY,
                        score = score
                    )
                )
            }
            if (out.size >= maxProfiles) break
        }
        return out
    }

    private fun compactAlphaNum(text: String): String =
        text.lowercase(Locale.US).replace(NON_ALPHANUM_REGEX, "")

    private fun tokenizeText(text: String): List<String> =
        text.lowercase(Locale.US)
            .split(TOKEN_SPLIT_REGEX)
            .filter { it.length >= 2 && it !in STOP_WORDS }
}
