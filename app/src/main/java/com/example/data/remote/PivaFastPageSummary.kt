package com.example.data.remote

import com.example.data.PivaNativeCore
import com.example.data.PivaSumyExtractiveEngine
import com.example.data.WebsiteSearchResult
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads the top result pages in parallel and builds a cited summary on the device.
 * Slow pages are skipped, so the wait is bounded by [PAGE_TIMEOUT_MS].
 */
object PivaFastPageSummary {

    private const val PAGES = 5
    private const val PAGE_TIMEOUT_MS = 3500L

    suspend fun summarize(query: String, sites: List<WebsiteSearchResult>): String? = coroutineScope {
        val pages = sites.filter { it.url.startsWith("https://") }.take(PAGES).map { site ->
            async {
                val scrape = PivaFirecrawlEngine.getCachedScrape(site.url)
                    ?: withTimeoutOrNull(PAGE_TIMEOUT_MS) {
                        PivaFirecrawlEngine.scrape(
                            PivaFirecrawlEngine.FirecrawlScrapeRequest(
                                url = site.url,
                                includeLinks = false,
                                includeImages = false,
                                trackChanges = false,
                                timeoutMs = PAGE_TIMEOUT_MS
                            )
                        )
                    }
                scrape?.takeIf { it.success && it.markdown.length >= 200 }?.let { site to it.markdown }
            }
        }.awaitAll().filterNotNull()
        if (pages.isEmpty()) return@coroutineScope null

        val picked = PivaNativeCore.summarize(query, pages.map { it.second }, 5)
            ?: pages.take(3).flatMapIndexed { index, (site, markdown) ->
                PivaSumyExtractiveEngine.summarizeText(
                    text = markdown.take(12_000),
                    query = query,
                    title = site.title,
                    sentenceCount = 2
                ).selectedSentences.map { it to index }
            }
        if (picked.isEmpty()) return@coroutineScope null

        buildString {
            picked.forEach { (sentence, source) -> appendLine("• $sentence [${source + 1}]") }
            appendLine()
            appendLine("Sources:")
            picked.map { it.second }.distinct().sorted().forEach { appendLine("[${it + 1}] ${pages[it].first.url}") }
        }.trim()
    }
}
