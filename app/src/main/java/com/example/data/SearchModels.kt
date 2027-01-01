package com.example.data

enum class SearchSection(val label: String) {
    WEBSITES("Web"),
    CODE("Code"),
    NEWS("News"),
    SCHOLAR("Scholar"),
    QA("Q&A"),
    BOOKS("Books"),
    AUDIO("Audio"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    MAPS("Maps"),
    OTHER("Data"),
    GOVERNMENT("Government")
}

enum class PrimaryResultFilter(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    MAPS("Maps")
}

enum class TrustTier(
    val badgeLabel: String,
    val isVerifiedAuthority: Boolean,
    val showVerifiedBadge: Boolean = isVerifiedAuthority
) {
    VERIFIED_AUTHORITY("Verified", true),
    ESTABLISHED_PORTAL("Trusted Portal", true),
    STANDARD_WEB("Web", false)
}

enum class QueryVertical(val label: String) {
    ENTITY_ORGANIZATION("Entity & Organization"),
    FINANCE_INVESTING("Finance & Investing"),
    HEALTH_MEDICAL("Health & Medicine"),
    SPORTS_FOOTBALL("Sports & Football"),
    CODING_TECH("Developer & Coding"),
    NEWS_MEDIA("World News & Media"),
    GENERAL_KNOWLEDGE("Reference & Knowledge")
}

enum class SourcePortalFilterChip(
    val label: String,
    val badgeHint: String
) {
    ALL_PORTALS("All Sources", "All Ranked Sources"),
    WIKIPEDIA_ENCYCLOPEDIA("Wikipedia & Britannica", "Wikipedia • Britannica • Encyclopedia"),
    OFFICIAL_DIRECT("Official & Coding Docs", "W3Schools • GeeksforGeeks • Tutorialspoint • Official"),
    SOCIAL_PROFILES("Social (FB • X • LinkedIn • IG)", "Facebook • X • LinkedIn • Instagram"),
    YOUTUBE_VIDEO("YouTube & Video", "YouTube • Video Tutorials"),
    NEWS_PORTALS("News (CNN • BBC • Reuters)", "CNN • BBC • Al Jazeera • Reuters"),
    FINANCE_PORTALS("Finance (Investing • Groww • Zerodha)", "Investing.com • CNBC • Moneycontrol • Mint • Investopedia • Groww • Zerodha"),
    HEALTH_PORTALS("Health (Mayo Clinic • NIH)", "Mayo Clinic • Cleveland Clinic • NIH"),
    MEDIUM_ARTICLES("Medium", "Medium Articles & Insights")
}

data class TopicPerspectiveItem(
    val categoryLabel: String,
    val shortExplanation: String,
    val trustedSources: String,
    val targetUrl: String
)

data class PortalQuickLink(
    val portalName: String,
    val domain: String,
    val liveUrl: String
)

data class TopicQuickSummary(
    val queryTitle: String,
    val plainLanguageSummary: String,
    val primarySourceTitle: String,
    val primarySourceUrl: String,
    val primarySourceDomain: String,
    val perspectives: List<TopicPerspectiveItem> = emptyList(),
    val trustedDomainsList: List<String> = emptyList(),
    val multiPortalLinks: List<PortalQuickLink> = emptyList()
)

data class CustomSourcePortal(
    val id: String,
    val name: String,
    val homeUrl: String,
    val domain: String,
    val categoryBadge: String = "Source Portal"
)

enum class ResultSortOrder(val label: String) {
    BM25_RELEVANCE("Best Match & Authority"),
    TRUST_VERIFICATION("Verified Original Sources"),
    BACKLINKS_CITATIONS("Most Cited Sources"),
    SEO_MONETIZATION("Official & Primary Sites"),
    DOMAIN_AUTHORITY("Title & Exact Match"),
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

data class SearxngAutocompleteItem(
    val phrase: String,
    val backendSource: String,
    val isFromLocalHistory: Boolean = false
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
    val searxngScore: Double = 2.45,
    val phraseProximityScore: Double = 3.8,
    val queryCoveragePercent: Int = 100,
    val isDeepArticleUrl: Boolean = true,
    val rankPosition: Int = 1,
    val enginePositionsSummary: String = "#1 Wikipedia • #1 BM25F",
    val matchedEngines: List<String> = listOf("Wikipedia", "Local BM25F"),
    val totalScore: Double,
    val matchedTerms: List<String>,
    val verificationStatus: String = VerificationStatus.CORROBORATED.wireName,
    val queryIntentTag: String = QueryIntent.GENERAL_WEB.wireName,
    val contentTypeTag: String = ContentType.WEB.wireName,
    val rrfScore: Double = 0.0,
    val freshnessScore: Double = 0.0,
    val trustCompositeScore: Double = 0.0,
    val modalityScore: Double = 0.0,
    val intentBoostMultiplier: Double = 1.0,
    val penaltyScore: Double = 0.0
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
    val trustTier: TrustTier = TrustTier.VERIFIED_AUTHORITY,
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
    val score: Double,
    val imageUrl: String? = null,
    val clusteredSourcesCount: Int = 1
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

data class QaDiscussionResult(
    val id: String,
    val questionTitle: String,
    val answerExcerpt: String,
    val url: String,
    val domain: String,
    val platform: String,
    val authorOrCommunity: String,
    val votesOrAnswersLabel: String,
    val publishedDate: String,
    val isAcceptedOrVerified: Boolean = false,
    val sourceNode: String,
    val score: Double
)

data class BookSearchResult(
    val id: String,
    val title: String,
    val authors: String,
    val publisherOrEdition: String,
    val publishYear: String,
    val description: String,
    val coverUrl: String?,
    val infoUrl: String,
    val previewOrReadUrl: String?,
    val isbnOrId: String,
    val subjectTags: List<String> = emptyList(),
    val sourceNode: String,
    val score: Double
)

data class AudioSearchResult(
    val id: String,
    val title: String,
    val artistOrHost: String,
    val collectionOrAlbum: String,
    val genreOrType: String,
    val durationLabel: String,
    val artworkUrl: String?,
    val audioPageUrl: String,
    val previewStreamUrl: String?,
    val publishedDate: String,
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
    val totalResultsCount: Int,
    val socialPosts: List<com.example.data.remote.PivaSocialPost> = emptyList(),
    val socialTrends: List<com.example.data.remote.SocialTrendSignal> = emptyList(),
    val pinnedEntity: com.example.data.remote.WikidataPinnedEntity? = null,
    val mapPins: List<com.example.data.remote.ProgressiveMapPin> = emptyList(),
    val localRadiusUsedKm: Int = 0,
    val crawledPagesCount: Int = 0,
    val classifiedIntent: QueryIntent = QueryIntent.GENERAL_WEB,
    val multimodalRankedFeed: List<RankedResult> = emptyList(),
    val queryUnderstanding: PivaQueryUnderstandingResult? = null,
    val coverageAssessment: PivaCoverageAssessment? = null,
    val qaDiscussions: List<QaDiscussionResult> = emptyList(),
    val books: List<BookSearchResult> = emptyList(),
    val audioItems: List<AudioSearchResult> = emptyList(),
    val governmentSites: List<WebsiteSearchResult> = emptyList()
)

enum class BrowserContainerProfile(
    val id: String,
    val label: String,
    val shortBadge: String,
    val accentHex: Long,
    val isolationSummary: String
) {
    ZERO_TRACE(
        id = "container_zerotrace",
        label = "Zero-Trace Ephemeral",
        shortBadge = "Zero-Trace",
        accentHex = 0xFF00E5FF,
        isolationSummary = "Ephemeral RAM-only sandbox • Zero cookies or storage persisted"
    ),
    PERSONAL(
        id = "container_personal",
        label = "Personal Container",
        shortBadge = "Personal",
        accentHex = 0xFF38BDF8,
        isolationSummary = "First-Party Isolated cookie jar for general web & encyclopedias"
    ),
    RESEARCH_SCHOLAR(
        id = "container_research",
        label = "Research & Scholar",
        shortBadge = "Research",
        accentHex = 0xFF10B981,
        isolationSummary = "Academic DOI, Crossref, OpenAlex & Wikipedia isolated research container"
    ),
    WORK_ENTERPRISE(
        id = "container_work",
        label = "Work & Dev Ops",
        shortBadge = "Work/Dev",
        accentHex = 0xFFF59E0B,
        isolationSummary = "Isolated technical documentation, GitHub & architecture container"
    ),
    STRICT_SECURITY(
        id = "container_strict",
        label = "Strict Vault Container",
        shortBadge = "Strict Guard",
        accentHex = 0xFFF43F5E,
        isolationSummary = "Maximum fingerprinting resistance + strict script/tracker quarantine"
    )
}

data class BrowserTabSession(
    val tabId: String,
    val title: String,
    val queryOrUrl: String,
    val container: BrowserContainerProfile = BrowserContainerProfile.ZERO_TRACE,
    val activeSection: SearchSection = SearchSection.WEBSITES,
    val readerTargetUrl: String? = null,
    val readerTargetTitle: String? = null,
    val isPinnedTab: Boolean = false,
    val isPrivateZeroTrace: Boolean = true,
    val blockedTrackersInTab: Int = 14,
    val isIncognito: Boolean = false
)

enum class EtpProtectionLevel(val label: String, val summary: String) {
    STANDARD(
        "Standard ETP",
        "Balanced protection: blocks social trackers, cross-site tracking cookies (Total Cookie Protection), and cryptominers."
    ),
    STRICT(
        "Strict ETP (ZeroTrace Default)",
        "Maximum protection: blocks all known trackers, fingerprinters, canvas/font readout, cryptominers, and suspicious scripts."
    ),
    CUSTOM(
        "Custom ETP Rules",
        "Granular user-defined tracker, cookie isolation, fingerprinter, and HTTPS-Only rules."
    )
}

data class EtpShieldTelemetry(
    val level: EtpProtectionLevel = EtpProtectionLevel.STRICT,
    val totalCookieProtection: Boolean = true,
    val blockFingerprinters: Boolean = true,
    val blockCryptominers: Boolean = true,
    val blockSocialTrackers: Boolean = true,
    val httpsOnlyMode: Boolean = true,
    val dnsOverHttpsProvider: String = "Cloudflare 1.1.1.1 (DoH Encrypted)",
    val blockedCrossSiteTrackers: Int = 42,
    val blockedFingerprintersCount: Int = 19,
    val isolatedCookieJarsCount: Int = 12,
    val blockedCryptominersCount: Int = 6,
    val blockedSocialTrackersCount: Int = 15
) {
    val totalBlockedEvents: Int
        get() = blockedCrossSiteTrackers + blockedFingerprintersCount +
            isolatedCookieJarsCount + blockedCryptominersCount + blockedSocialTrackersCount
}

enum class AwesomeBarRestrictionToken(
    val symbol: String,
    val label: String,
    val description: String
) {
    BOOKMARKS_VAULT("*", "Pinned Vault", "Search only pinned research vault items"),
    OPEN_TABS("%", "Open Tabs", "Filter & switch among currently open browser tabs"),
    PAGE_TITLES("#", "Titles Only", "Match query strictly against document <title> tags"),
    DOMAINS_URLS("@", "Domains/URLs", "Match query against domain names and URLs"),
    LOCAL_CORPUS("^", "Local BM25 DB", "Query strictly local Room SQLite BM25 index")
}

data class AwesomeBarEngineAlias(
    val alias: String,
    val engineName: String,
    val queryPrefixOrOperator: String,
    val targetSection: SearchSection,
    val badgeColorHex: Long
)

enum class ReaderThemeMode(
    val label: String,
    val bgHex: Long,
    val textHex: Long,
    val accentHex: Long
) {
    CYBER_DARK("Cyber Dark", 0xFF0B1120, 0xFFE2E8F0, 0xFF38BDF8),
    SEPIA_PAPER("Sepia Paper", 0xFFF4ECD8, 0xFF2D2418, 0xFF9A3412),
    DAYLIGHT_CONTRAST("Daylight Clean", 0xFFF8FAFC, 0xFF0F172A, 0xFF0284C7),
    AMOLED_MIDNIGHT("AMOLED Pitch", 0xFF000000, 0xFFF1F5F9, 0xFF10B981)
}

enum class ReaderFontFamily(val label: String) {
    SANS_SERIF("Sans-Serif"),
    EDITORIAL_SERIF("Editorial Serif"),
    MONOSPACE_CODE("Monospace Code")
}

data class ReaderViewStyleConfig(
    val theme: ReaderThemeMode = ReaderThemeMode.CYBER_DARK,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SANS_SERIF,
    val fontSizeSp: Int = 16,
    val lineSpacingMultiplier: Float = 1.45f,
    val ttsSpeechRate: Float = 1.0f
)

data class AboutConfigFlag(
    val key: String,
    val value: String,
    val isBoolean: Boolean,
    val boolValue: Boolean,
    val category: String,
    val description: String
)

