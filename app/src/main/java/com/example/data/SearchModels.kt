package com.example.data

enum class SearchSection(val label: String) {
    WEBSITES("All / Web"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    SCHOLAR("Scholar"),
    CODE("Open Source"),
    NEWS("News & Feed"),
    OTHER("Lexicon & Q&A")
}

enum class ResultSortOrder(val label: String) {
    BM25_RELEVANCE("Hybrid (BM25 + PageRank)"),
    TRUST_VERIFICATION("Trust & Consensus Score"),
    BACKLINKS_CITATIONS("Backlinks & Citations"),
    SEO_MONETIZATION("Site Efficiency & SEO"),
    DOMAIN_AUTHORITY("Title & Meta Match"),
    TITLE_AZ("Title A–Z")
}

enum class DomainScopeFilter(val label: String) {
    ALL_DOMAINS("All Web"),
    WIKIPEDIA_WIKIMEDIA("Wikipedia & Commons"),
    BRITANNICA_ENCYCLOPEDIAS("Britannica & Reference"),
    ARCHIVE_BOOKS("Archive & Wikibooks"),
    EDU_GOV("Academic (.edu/.gov)"),
    TECH_DEV("Tech & Docs")
}

data class BangShortcut(
    val trigger: String,
    val label: String,
    val targetSection: SearchSection,
    val description: String
)

data class HyperlinkAnchor(
    val anchorText: String,
    val targetUrl: String,
    val targetDomain: String
)

data class ScoreBreakdown(
    val bm25Score: Double,
    val titleMatchBoost: Double,
    val metaDescriptionScore: Double = 2.8,
    val domainAuthority: Double,
    val pageRankScore: Double = 8.8,
    val backlinkCount: Int = 1240,
    val citationCount: Int = 185,
    val referringDomainsCount: Int = 94,
    val keywordType: String = "Informational Concept Keyword",
    val searchIntent: String = "High-Demand Knowledge & Reference",
    val popularUserSearchPattern: String = "what is ...",
    val keywordDensityPercent: Double = 3.4,
    val seoEfficiencyPercent: Int = 94,
    val monetizationTier: String = "High Authority / Commercial Ready",
    val trustScorePercent: Int = 96,
    val accuracyConfidencePercent: Int = 95,
    val multiEngineConsensusCount: Int = 4,
    val factCheckBadge: String = "Verified Multi-Node Authority",
    val sslSecurityGrade: String = "TLS 1.3 Verified HTTPS",
    val matchedSynonyms: List<String> = emptyList(),
    val totalScore: Double,
    val matchedTerms: List<String>
)

data class SiteLinkItem(
    val title: String,
    val subtitle: String,
    val targetUrl: String,
    val followUpQuery: String? = null
)

data class PeopleAlsoAskItem(
    val id: String,
    val question: String,
    val answerSnippet: String,
    val sourceTitle: String,
    val sourceUrl: String,
    val followUpQuery: String
)

data class WebsiteSearchResult(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String,
    val sourceNode: String,
    val faviconUrl: String?,
    val thumbnailUrl: String? = null,
    val tags: List<String> = emptyList(),
    val publishedHint: String? = null,
    val siteLinks: List<SiteLinkItem> = emptyList(),
    val outboundHyperlinks: List<HyperlinkAnchor> = emptyList(),
    val waybackArchiveUrl: String = "https://web.archive.org/web/*/$url",
    val score: ScoreBreakdown
)

data class ImageSearchResult(
    val id: String,
    val title: String,
    val imageUrl: String,
    val thumbnailUrl: String,
    val sourcePageUrl: String,
    val domain: String,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val authorOrLicense: String,
    val sourceNode: String,
    val score: Double
)

data class VideoSearchResult(
    val id: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val videoPageUrl: String,
    val directStreamUrl: String?,
    val creator: String,
    val durationOrFormat: String,
    val viewsOrDownloads: String,
    val publishedDate: String,
    val sourceNode: String,
    val score: Double
)

data class ScholarPaperSearchResult(
    val id: String,
    val title: String,
    val authors: String,
    val journalOrPublisher: String,
    val publishedYear: String,
    val doiUrl: String,
    val citationCount: Int,
    val abstractSnippet: String,
    val apaCitation: String,
    val bibtexCitation: String,
    val sourceNode: String,
    val score: Double
)

data class CodeRepoSearchResult(
    val id: String,
    val fullName: String,
    val description: String,
    val repoUrl: String,
    val language: String,
    val starsCount: Int,
    val forksCount: Int,
    val licenseName: String,
    val topics: List<String>,
    val updatedDate: String,
    val sourceNode: String,
    val score: Double
)

data class NewsSearchResult(
    val id: String,
    val title: String,
    val url: String,
    val domain: String,
    val summary: String,
    val authorOrOutlet: String,
    val publishedDate: String,
    val engagementLabel: String,
    val sourceNode: String,
    val score: Double
)

data class OpenDataSearchResult(
    val id: String,
    val categoryBadge: String,
    val title: String,
    val subtitle: String,
    val summary: String,
    val url: String,
    val metadataChips: List<String>,
    val sourceNode: String,
    val score: Double
)

data class InstantToolResult(
    val toolType: String,
    val title: String,
    val primaryOutput: String,
    val secondaryOutput: String,
    val explanation: String
)

data class KnowledgeOverview(
    val term: String,
    val phonetic: String?,
    val partOfSpeech: String?,
    val primaryDefinition: String,
    val encyclopedicSummary: String,
    val primarySourceUrl: String,
    val heroThumbnailUrl: String? = null,
    val keyFacts: List<String>,
    val relatedQueries: List<String>
)

data class NodeTelemetry(
    val nodeId: String,
    val nodeName: String,
    val latencyMs: Long,
    val resultCount: Int,
    val isLiveInternet: Boolean,
    val status: String
)

data class SearchAccuracyConsensusSummary(
    val overallAccuracyPercent: Int,
    val overallTrustPercent: Int,
    val activeEnginesCount: Int,
    val crossVerifiedUrlsCount: Int,
    val topAuthorityDomains: List<String>,
    val expandedSemanticTerms: List<String>,
    val activeOperatorsSummary: String?
)

data class FederatedSearchResponse(
    val query: String,
    val correctedOrNormalizedQuery: String,
    val didYouMeanSuggestion: String? = null,
    val siteFilterDomain: String? = null,
    val detectedBang: BangShortcut? = null,
    val instantToolResult: InstantToolResult? = null,
    val accuracyConsensus: SearchAccuracyConsensusSummary? = null,
    val executionTimeMs: Long,
    val knowledgeOverview: KnowledgeOverview?,
    val peopleAlsoAsk: List<PeopleAlsoAskItem>,
    val websites: List<WebsiteSearchResult>,
    val images: List<ImageSearchResult>,
    val videos: List<VideoSearchResult>,
    val scholarPapers: List<ScholarPaperSearchResult>,
    val codeRepos: List<CodeRepoSearchResult>,
    val newsItems: List<NewsSearchResult>,
    val openData: List<OpenDataSearchResult>,
    val nodeTelemetries: List<NodeTelemetry>,
    val totalResultsCount: Int
)
