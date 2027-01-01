package com.example.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Bridge to the Rust core in rust/piva_core. Every call returns null when the native
 * library is not in the APK (see rust/build-android.sh), so callers keep a Kotlin fallback.
 */
object PivaNativeCore {

    private val available: Boolean = runCatching { System.loadLibrary("piva_core") }.isSuccess

    private external fun nativeRank(input: String): String?
    private external fun nativeSummarize(input: String): String?

    /** Reorders results by relevance and domain authority. Returns the input order without Rust. */
    fun rankWebsites(query: String, sites: List<WebsiteSearchResult>): List<WebsiteSearchResult> {
        if (!available || sites.size < 2) return sites
        return runCatching {
            val docs = JSONArray()
            sites.forEach { site ->
                docs.put(
                    JSONObject()
                        .put("url", site.url)
                        .put("domain", site.domain.lowercase().removePrefix("www."))
                        .put("title", site.title)
                        .put("snippet", site.snippet)
                        .put("traffic_rank", PivaGlobalTopSitesRegistry.getTrafficRank(site.domain) ?: JSONObject.NULL)
                )
            }
            val out = JSONArray(nativeRank(JSONObject().put("query", query).put("docs", docs).toString())!!)
            List(out.length()) { sites[out.getJSONObject(it).getInt("index")] }
        }.getOrDefault(sites)
    }

    /** Returns (sentence, source index) pairs, or null without Rust. */
    fun summarize(query: String, pages: List<String>, maxSentences: Int): List<Pair<String, Int>>? {
        if (!available) return null
        return runCatching {
            val sources = JSONArray()
            pages.forEach { sources.put(JSONObject().put("text", it)) }
            val request = JSONObject()
                .put("query", query)
                .put("sources", sources)
                .put("max_sentences", maxSentences)
            val out = JSONArray(nativeSummarize(request.toString())!!)
            List(out.length()) { out.getJSONObject(it).getString("text") to out.getJSONObject(it).getInt("source") }
        }.getOrNull()
    }
}
