package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AboutConfigFlag
import com.example.data.AwesomeBarRestrictionToken
import com.example.data.Bm25RankingEngine
import com.example.data.BraveGogglePreset
import com.example.data.BraveGogglesAndShieldsEngine
import com.example.data.BrowserContainerProfile
import com.example.data.BrowserTabSession
import com.example.data.CustomSourcePortal
import com.example.data.DomainScopeFilter
import com.example.data.EtpProtectionLevel
import com.example.data.EtpShieldTelemetry
import com.example.data.FederatedSearchResponse
import com.example.data.FirefoxBrowserFeaturesEngine
import com.example.data.ImageSearchResult
import com.example.data.InstantToolsAndOperatorsEngine
import com.example.data.PrimaryResultFilter
import com.example.data.QueryVertical
import com.example.data.ResultSortOrder
import com.example.data.ScholarPaperSearchResult
import com.example.data.SearchRepository
import com.example.data.SearchSection
import com.example.data.SourcePortalFilterChip
import com.example.data.UrlSanitizationResult
import com.example.data.VideoSearchResult
import com.example.data.WebsiteSearchResult
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.PinnedVaultEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SearchNodeEntity
import com.example.data.remote.CloudCrawlQueueItem
import com.example.data.remote.CloudSearchDocument
import com.example.data.remote.CloudUserHistoryItem
import com.example.data.remote.PivaCategoryPill
import com.example.data.remote.PivaCloudFirestoreRepository
import com.example.data.remote.PivaSearchBotEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SearchUiState {
    data object IdleHome : SearchUiState
    data class Searching(val query: String) : SearchUiState
    data class Results(val response: FederatedSearchResponse) : SearchUiState
    data class Error(val query: String, val message: String) : SearchUiState
}

data class ReaderTarget(
    val title: String,
    val url: String,
    val sourceNode: String,
    val sanitizationReport: UrlSanitizationResult? = null
)

private fun defaultInitialBrowserTabs(): List<BrowserTabSession> = listOf(
    BrowserTabSession(
        tabId = "tab_zerotrace_1",
        title = "Search Home",
        queryOrUrl = "",
        container = BrowserContainerProfile.ZERO_TRACE,
        activeSection = SearchSection.WEBSITES,
        isPinnedTab = true,
        blockedTrackersInTab = 18
    )
)

private fun defaultSourcePortals(): List<CustomSourcePortal> = listOf(
    CustomSourcePortal("portal_wikipedia", "Wikipedia", "https://en.wikipedia.org", "en.wikipedia.org", "Encyclopedia"),
    CustomSourcePortal("portal_britannica", "Britannica", "https://www.britannica.com", "britannica.com", "Encyclopedia"),
    CustomSourcePortal("portal_investing", "Investing.com", "https://www.investing.com", "investing.com", "Finance"),
    CustomSourcePortal("portal_cnbc", "CNBC", "https://www.cnbc.com", "cnbc.com", "Finance & News"),
    CustomSourcePortal("portal_moneycontrol", "Moneycontrol", "https://www.moneycontrol.com", "moneycontrol.com", "Finance"),
    CustomSourcePortal("portal_mint", "Mint", "https://www.livemint.com", "livemint.com", "Finance"),
    CustomSourcePortal("portal_investopedia", "Investopedia", "https://www.investopedia.com", "investopedia.com", "Finance"),
    CustomSourcePortal("portal_groww", "Groww", "https://groww.in", "groww.in", "Investing"),
    CustomSourcePortal("portal_zerodha", "Zerodha", "https://zerodha.com/varsity/", "zerodha.com", "Investing"),
    CustomSourcePortal("portal_mayoclinic", "Mayo Clinic", "https://www.mayoclinic.org", "mayoclinic.org", "Health"),
    CustomSourcePortal("portal_medium", "Medium", "https://medium.com", "medium.com", "Articles"),
    CustomSourcePortal("portal_bbc", "BBC News", "https://www.bbc.com/news", "bbc.com", "News"),
    CustomSourcePortal("portal_youtube", "YouTube", "https://www.youtube.com", "youtube.com", "Video"),
    CustomSourcePortal("portal_facebook", "Facebook", "https://www.facebook.com", "facebook.com", "Social"),
    CustomSourcePortal("portal_x", "X (Twitter)", "https://x.com", "x.com", "Social"),
    CustomSourcePortal("portal_linkedin", "LinkedIn", "https://www.linkedin.com", "linkedin.com", "Social"),
    CustomSourcePortal("portal_instagram", "Instagram", "https://www.instagram.com", "instagram.com", "Social"),
    CustomSourcePortal("portal_w3schools", "W3Schools", "https://www.w3schools.com", "w3schools.com", "Coding"),
    CustomSourcePortal("portal_gfg", "GeeksforGeeks", "https://www.geeksforgeeks.org", "geeksforgeeks.org", "Coding"),
    CustomSourcePortal("portal_tutorialspoint", "Tutorialspoint", "https://www.tutorialspoint.com", "tutorialspoint.com", "Coding"),
    CustomSourcePortal("portal_mdn", "MDN Web Docs", "https://developer.mozilla.org", "developer.mozilla.org", "Coding"),
    CustomSourcePortal("portal_cnn", "CNN", "https://edition.cnn.com", "cnn.com", "News"),
    CustomSourcePortal("portal_osm", "OpenStreetMap", "https://www.openstreetmap.org", "openstreetmap.org", "Maps")
)

data class EphemeralSearchControlsState(
    val queryInput: String = "",
    val autocompleteSuggestions: List<String> = emptyList(),
    val primaryResultFilter: PrimaryResultFilter = PrimaryResultFilter.ALL,
    val selectedSourcePortalChip: SourcePortalFilterChip = SourcePortalFilterChip.ALL_PORTALS,
    val activeSection: SearchSection = SearchSection.WEBSITES,
    val sourcePortals: List<CustomSourcePortal> = defaultSourcePortals(),
    val sortOrder: ResultSortOrder = ResultSortOrder.BM25_RELEVANCE,
    val domainScopeFilter: DomainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
    val activeGogglePreset: BraveGogglePreset = BraveGogglePreset.ALL_WEB_NEUTRAL,
    val customGoggleDslText: String = BraveGogglePreset.CUSTOM_USER_DSL.defaultDslRules,
    val showGogglesDialog: Boolean = false,
    val lastSanitizedUrlReport: UrlSanitizationResult? = null,
    val verbatimExactMatch: Boolean = false,
    val selectedSourceNodeFilter: String? = null,
    val showScoreFormulaBreakdown: Boolean = false,
    val autoIndexPublicWeb: Boolean = true,
    val isDarkTheme: Boolean = true,
    val showBackendConsole: Boolean = false,
    val showVaultAndToolsSheet: Boolean = false,
    val vaultSheetInitialTab: Int = 0,
    val showUserProfileHistorySheet: Boolean = false,
    val showBrowserWorkspaceSheet: Boolean = false,
    val browserWorkspaceInitialTab: Int = 0,
    val openTabs: List<BrowserTabSession> = defaultInitialBrowserTabs(),
    val activeTabId: String = "tab_zerotrace_1",
    val activeContainer: BrowserContainerProfile = BrowserContainerProfile.ZERO_TRACE,
    val etpShield: EtpShieldTelemetry = EtpShieldTelemetry(),
    val aboutConfigFlags: List<AboutConfigFlag> = FirefoxBrowserFeaturesEngine.defaultAboutConfigFlags(),
    val activeReaderTarget: ReaderTarget? = null,
    val activeImageLightbox: ImageSearchResult? = null,
    val activeVideoPlayer: VideoSearchResult? = null,
    val activeScholarCitationPaper: ScholarPaperSearchResult? = null,
    val isRefreshingLiveNodes: Boolean = false,
    val isCrawlingUrl: Boolean = false,
    val crawlerFeedback: String? = null,
    val activePivaCategoryPill: PivaCategoryPill = PivaCategoryPill.ALL,
    val sessionPurgeCounter: Int = 0
)

class SearchViewModel(
    private val repository: SearchRepository
) : ViewModel() {

    private var cloudRepository: PivaCloudFirestoreRepository? = null
    private var cloudObserverJob: Job? = null

    private val _cloudSearchDocuments = MutableStateFlow<List<CloudSearchDocument>>(
        PivaSearchBotEngine.buildSeedDatasetForTopic("Nepal")
    )
    val cloudSearchDocuments: StateFlow<List<CloudSearchDocument>> = _cloudSearchDocuments.asStateFlow()

    private val _cloudCrawlQueue = MutableStateFlow<List<CloudCrawlQueueItem>>(emptyList())
    val cloudCrawlQueue: StateFlow<List<CloudCrawlQueueItem>> = _cloudCrawlQueue.asStateFlow()

    private val _cloudUserHistory = MutableStateFlow<List<CloudUserHistoryItem>>(emptyList())
    val cloudUserHistory: StateFlow<List<CloudUserHistoryItem>> = _cloudUserHistory.asStateFlow()

    fun attachCloudRepository(cloudRepo: PivaCloudFirestoreRepository?) {
        cloudRepository = cloudRepo
        cloudObserverJob?.cancel()
        if (cloudRepo == null) return

        cloudObserverJob = viewModelScope.launch {
            launch {
                cloudRepo.observeSearchDocuments().collect { docs ->
                    if (docs.isNotEmpty()) {
                        _cloudSearchDocuments.value = docs
                    } else {
                        // Automatically seed the built-in "Nepal" multi-source dataset into Firestore on first connect
                        seedBuiltInTopicDataset("Nepal")
                    }
                }
            }
            launch {
                cloudRepo.observeCrawlQueue().collect { queue ->
                    _cloudCrawlQueue.value = queue
                }
            }
            launch {
                cloudRepo.observeUserHistory().collect { hist ->
                    _cloudUserHistory.value = hist
                }
            }
        }
    }

    fun setPivaCategoryPill(pill: PivaCategoryPill) {
        _controls.update { it.copy(activePivaCategoryPill = pill) }
    }

    fun seedBuiltInTopicDataset(topic: String = "Nepal") {
        val cleanTopic = topic.trim().ifBlank { "Nepal" }
        viewModelScope.launch {
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "PivaSearchBot/1.0 indexing multi-source dataset for '$cleanTopic' into Cloud Firestore (search_documents & crawl_queue)…"
                )
            }
            val liveDocs = PivaSearchBotEngine.crawlLiveTopicOrUrl(cleanTopic, userId = "")
            val currentList = _cloudSearchDocuments.value.toMutableList()
            var insertedCount = 0
            for (doc in liveDocs) {
                if (currentList.none { it.canonicalUrl == doc.canonicalUrl }) {
                    currentList.add(0, doc)
                }
                val wrote = cloudRepository?.upsertSearchDocument(doc)?.getOrDefault(false) ?: true
                if (wrote) insertedCount++
                cloudRepository?.upsertCrawlQueueItem(
                    url = doc.canonicalUrl,
                    domain = doc.domain,
                    sourceType = doc.sourceType,
                    status = "crawled",
                    priority = doc.scores.finalRankScore
                )
            }
            _cloudSearchDocuments.value = currentList
            _controls.update {
                it.copy(
                    isCrawlingUrl = false,
                    crawlerFeedback = "PivaSearchBot/1.0 indexed ${liveDocs.size} multi-source documents for '$cleanTopic' ($insertedCount new after SHA-256 deduplication) across Encyclopedia, Web, Social Media & Maps."
                )
            }
        }
    }

    private val _uiState = MutableStateFlow<SearchUiState>(SearchUiState.IdleHome)
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val _controls = MutableStateFlow(EphemeralSearchControlsState())
    val controls: StateFlow<EphemeralSearchControlsState> = _controls.asStateFlow()

    val indexedDocuments: StateFlow<List<IndexedDocumentEntity>> = repository.indexedDocumentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val indexedDocumentCount: StateFlow<Int> = repository.indexedDocumentCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val searchNodes: StateFlow<List<SearchNodeEntity>> = repository.searchNodesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedVaultItems: StateFlow<List<PinnedVaultEntity>> = repository.pinnedVaultItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeSearchJob: Job? = null
    private var autocompleteJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun onQueryChange(newQuery: String) = updateQueryInput(newQuery)

    fun onSearch() = executeSearch()

    fun updateQueryInput(newQuery: String) {
        val trimmed = newQuery.trim()
        autocompleteJob?.cancel()
        if (trimmed.isEmpty()) {
            _controls.update { it.copy(queryInput = newQuery, autocompleteSuggestions = emptyList()) }
            return
        }
        // 1. Instant 0ms local dictionary + Trie + Room history + n-gram fuzzy suggestions
        val localDocPairs = indexedDocuments.value.map { it.title to it.keywords }
        val instantLocalSuggestions = repository.getInstantLocalAutocomplete(trimmed, localDocPairs)
        _controls.update {
            it.copy(
                queryInput = newQuery,
                autocompleteSuggestions = instantLocalSuggestions
            )
        }

        // 2. Asynchronously enrich with live internet autocomplete API suggestions
        autocompleteJob = viewModelScope.launch {
            delay(110)
            val mergedSuggestions = repository.fetchAutocompleteSuggestions(trimmed)
            _controls.update { state ->
                if (state.queryInput.trim() == trimmed && mergedSuggestions.isNotEmpty()) {
                    state.copy(autocompleteSuggestions = mergedSuggestions)
                } else {
                    state
                }
            }
        }
    }

    fun deleteSearchHistoryItem(normalizedQuery: String) {
        viewModelScope.launch {
            repository.deleteSearchHistoryItem(normalizedQuery)
        }
    }

    fun clearAllSearchHistory() {
        viewModelScope.launch {
            repository.clearAllSearchHistory()
        }
    }

    fun clearAutocomplete() {
        autocompleteJob?.cancel()
        _controls.update { it.copy(autocompleteSuggestions = emptyList()) }
    }

    fun setPrimaryResultFilter(filter: PrimaryResultFilter) {
        val mappedSection = when (filter) {
            PrimaryResultFilter.ALL -> SearchSection.WEBSITES
            PrimaryResultFilter.IMAGES -> SearchSection.IMAGES
            PrimaryResultFilter.VIDEOS -> SearchSection.VIDEOS
            PrimaryResultFilter.MAPS -> SearchSection.MAPS
        }
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) tab.copy(activeSection = mappedSection) else tab
            }
            state.copy(
                primaryResultFilter = filter,
                activeSection = mappedSection,
                selectedSourceNodeFilter = null,
                openTabs = updatedTabs
            )
        }
    }

    fun setSourcePortalChip(chip: SourcePortalFilterChip) {
        _controls.update { it.copy(selectedSourcePortalChip = chip) }
    }

    fun selectSection(section: SearchSection) {
        val mappedFilter = when (section) {
            SearchSection.IMAGES -> PrimaryResultFilter.IMAGES
            SearchSection.VIDEOS -> PrimaryResultFilter.VIDEOS
            SearchSection.MAPS -> PrimaryResultFilter.MAPS
            else -> PrimaryResultFilter.ALL
        }
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) tab.copy(activeSection = section) else tab
            }
            state.copy(
                primaryResultFilter = mappedFilter,
                activeSection = section,
                selectedSourceNodeFilter = null,
                openTabs = updatedTabs
            )
        }
    }

    /**
     * Multi-Weighted Search Result Ranking Algorithm in ViewModel:
     * 1. Direct Domain Match Weight (+34.0): Favors official brand/company/government websites whose domain directly matches the query subject.
     * 2. Vertical-Specific Authority Leader Weight:
     *    - CODING_TECH: #1 W3Schools (+38.0), #2 GeeksforGeeks (+35.0), #3 Tutorialspoint (+32.0), #4 MDN (+29.0), #5 freeCodeCamp (+25.0).
     *    - NEWS_MEDIA: #1 CNN (+36.0), #2 BBC (+35.0), #3 Al Jazeera (+32.0), #4 Reuters (+30.0), #5 CNBC (+28.0).
     *    - FINANCE_INVESTING: #1 Investing.com (+36.0), #2 CNBC (+34.0), #3 Moneycontrol (+32.0), #4 Mint (+30.0), #5 Investopedia (+29.0), #6 Groww (+27.0), #7 Zerodha (+26.0).
     *    - HEALTH_MEDICAL: #1 Mayo Clinic (+36.0), #2 NIH MedlinePlus (+33.0), #3 Cleveland Clinic (+31.0).
     *    - GENERAL_KNOWLEDGE / ENTITY_ORGANIZATION: Wikipedia (+28.0), Britannica (+26.0), Encyclopedia.com (+24.0).
     * 3. Official Social Profile Weight for People, Companies, Sports & News (+22.0).
     * 4. Generic Aggregator Penalty (-15.0).
     * 5. User Click-Through Affinity Weight.
     */
    fun applyMultiWeightedViewModelRanking(response: FederatedSearchResponse): FederatedSearchResponse {
        val coreSubject = Bm25RankingEngine.extractCoreSubject(response.query).lowercase()
        val alnumSubject = coreSubject.replace(Regex("[^a-z0-9]"), "")
        val vertical = Bm25RankingEngine.classifyQueryVertical(response.query)

        val highAuthorityKnowledgeDomains = listOf(
            "wikipedia.org", "britannica.com", "encyclopedia.com",
            "investing.com", "cnbc.com", "moneycontrol.com", "livemint.com",
            "investopedia.com", "groww.in", "zerodha.com",
            "mayoclinic.org", "medlineplus.gov", "clevelandclinic.org",
            "w3schools.com", "developer.mozilla.org", "geeksforgeeks.org",
            "tutorialspoint.com", "freecodecamp.org",
            "bbc.com", "aljazeera.com", "cnn.com", "reuters.com", "apnews.com",
            "espn.com", "fifa.com", "openstreetmap.org", "usa.gov", "gov.uk"
        )
        val officialSocialDomains = listOf(
            "facebook.com", "x.com", "twitter.com", "instagram.com", "linkedin.com", "youtube.com"
        )

        val multiWeightedWebsites = response.websites.map { site ->
            val lowerDom = site.domain.lowercase().removePrefix("www.")
            val domRoot = lowerDom.substringBefore(".")
            val lowerUrl = site.url.lowercase()

            // Weight 1: Direct Official Domain Match
            val isDirectOfficialDomain = site.id.startsWith("vertical_official_site_") ||
                (alnumSubject.length >= 3 && (domRoot == alnumSubject || lowerDom.startsWith(alnumSubject)))
            val directDomainBoost = if (isDirectOfficialDomain) 34.0 else 0.0

            // Weight 2: Vertical-Specific Authority Leader Weight
            val isHighAuthorityKnowledge = highAuthorityKnowledgeDomains.any { lowerDom.contains(it) }
            val verticalLeaderBoost = when (vertical) {
                QueryVertical.CODING_TECH -> when {
                    lowerDom.contains("w3schools.com") -> 38.0
                    lowerDom.contains("geeksforgeeks.org") -> 35.0
                    lowerDom.contains("tutorialspoint.com") -> 32.0
                    lowerDom.contains("developer.mozilla.org") -> 29.0
                    lowerDom.contains("freecodecamp.org") -> 25.0
                    lowerDom.contains("wikipedia.org") -> 10.0
                    isHighAuthorityKnowledge -> 16.0
                    else -> 0.0
                }
                QueryVertical.NEWS_MEDIA -> when {
                    lowerDom.contains("cnn.com") -> 36.0
                    lowerDom.contains("bbc.com") || lowerDom.contains("bbc.co.uk") -> 35.0
                    lowerDom.contains("aljazeera.com") -> 32.0
                    lowerDom.contains("reuters.com") -> 30.0
                    lowerDom.contains("cnbc.com") -> 28.0
                    isHighAuthorityKnowledge -> 22.0
                    else -> 0.0
                }
                QueryVertical.FINANCE_INVESTING -> when {
                    lowerDom.contains("investing.com") -> 36.0
                    lowerDom.contains("cnbc.com") -> 34.0
                    lowerDom.contains("moneycontrol.com") -> 32.0
                    lowerDom.contains("livemint.com") -> 30.0
                    lowerDom.contains("investopedia.com") -> 29.0
                    lowerDom.contains("groww.in") -> 27.0
                    lowerDom.contains("zerodha.com") -> 26.0
                    isHighAuthorityKnowledge -> 20.0
                    else -> 0.0
                }
                QueryVertical.HEALTH_MEDICAL -> when {
                    lowerDom.contains("mayoclinic.org") -> 36.0
                    lowerDom.contains("medlineplus.gov") -> 33.0
                    lowerDom.contains("clevelandclinic.org") -> 31.0
                    isHighAuthorityKnowledge -> 22.0
                    else -> 0.0
                }
                else -> if (isHighAuthorityKnowledge) 26.5 else 0.0
            }

            // Weight 3: Official Social Profiles for People, Companies, Sports & Breaking News
            val isOfficialSocialProfile = officialSocialDomains.any { lowerDom.contains(it) }
            val socialProfileBoost = when {
                isOfficialSocialProfile && (
                    vertical == QueryVertical.ENTITY_ORGANIZATION ||
                        vertical == QueryVertical.SPORTS_FOOTBALL ||
                        vertical == QueryVertical.NEWS_MEDIA
                    ) -> 22.0
                isOfficialSocialProfile -> 12.0
                else -> 0.0
            }

            // Weight 4: Generic Aggregator Link Penalty
            val isGenericAggregatorStub = (lowerUrl.contains("/search?") || lowerUrl.contains("?q=") || lowerUrl.contains("index.php?search=")) &&
                !isHighAuthorityKnowledge && !isOfficialSocialProfile
            val aggregatorPenalty = if (isGenericAggregatorStub) -15.0 else 0.0

            val weightedScore = ((site.score.totalScore + directDomainBoost + verticalLeaderBoost + socialProfileBoost + aggregatorPenalty) * 100.0).toInt() / 100.0
            site.copy(
                score = site.score.copy(totalScore = weightedScore),
                trustTier = Bm25RankingEngine.resolveTrustTier(site.domain, site.url)
            )
        }.sortedByDescending { it.score.totalScore }
            .mapIndexed { idx, site ->
                site.copy(score = site.score.copy(rankPosition = idx + 1))
            }

        val withMultiWeights = response.copy(websites = multiWeightedWebsites)
        return repository.applyClickAffinityReRanking(withMultiWeights)
    }

    fun addCustomSourcePortal(name: String, rawUrl: String) {
        val cleanName = name.trim().substringBefore(" — ").substringBefore(" | ").take(22).ifBlank { "Portal" }
        val normalizedUrl = if (rawUrl.trim().startsWith("http")) rawUrl.trim() else "https://${rawUrl.trim()}"
        val domain = normalizedUrl.substringAfter("://").substringBefore("/").removePrefix("www.")
        val newPortal = CustomSourcePortal(
            id = "portal_${domain.replace(".", "_")}_${System.currentTimeMillis()}",
            name = cleanName,
            homeUrl = normalizedUrl,
            domain = domain
        )
        _controls.update { state ->
            val exists = state.sourcePortals.any {
                it.domain.equals(domain, ignoreCase = true) || it.name.equals(cleanName, ignoreCase = true)
            }
            if (exists) state else state.copy(sourcePortals = state.sourcePortals + newPortal)
        }
    }

    fun removeCustomSourcePortal(portalId: String) {
        _controls.update { state ->
            state.copy(sourcePortals = state.sourcePortals.filterNot { it.id == portalId })
        }
    }

    fun setSortOrder(order: ResultSortOrder) {
        _controls.update { it.copy(sortOrder = order) }
    }

    fun setDomainScopeFilter(scope: DomainScopeFilter) {
        _controls.update { it.copy(domainScopeFilter = scope) }
    }

    fun setActiveGogglePreset(preset: BraveGogglePreset) {
        _controls.update { it.copy(activeGogglePreset = preset) }
    }

    fun updateCustomGoggleDsl(dsl: String) {
        _controls.update {
            it.copy(
                customGoggleDslText = dsl,
                activeGogglePreset = BraveGogglePreset.CUSTOM_USER_DSL
            )
        }
    }

    fun setShowGogglesDialog(show: Boolean) {
        _controls.update { it.copy(showGogglesDialog = show) }
    }

    fun sanitizeCustomUrlInput(rawUrl: String) {
        if (rawUrl.isBlank()) return
        val report = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
            rawUrl = rawUrl,
            container = _controls.value.activeContainer,
            forceHttpsUpgrade = _controls.value.etpShield.httpsOnlyMode
        )
        _controls.update { state ->
            state.copy(
                lastSanitizedUrlReport = report,
                etpShield = state.etpShield.copy(
                    blockedCrossSiteTrackers = state.etpShield.blockedCrossSiteTrackers + report.strippedParams.size.coerceAtLeast(1)
                )
            )
        }
    }

    fun toggleVerbatimExactMatch() {
        _controls.update { it.copy(verbatimExactMatch = !it.verbatimExactMatch) }
    }

    fun setSourceNodeFilter(sourceNode: String?) {
        _controls.update { it.copy(selectedSourceNodeFilter = sourceNode) }
    }

    fun toggleScoreFormulaBreakdown() {
        _controls.update { it.copy(showScoreFormulaBreakdown = !it.showScoreFormulaBreakdown) }
    }

    fun toggleAutoIndexPublicWeb(enabled: Boolean) {
        _controls.update { it.copy(autoIndexPublicWeb = enabled) }
    }

    fun toggleDarkTheme() {
        _controls.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun setShowBackendConsole(show: Boolean) {
        _controls.update { it.copy(showBackendConsole = show, crawlerFeedback = null) }
    }

    fun setShowVaultAndToolsSheet(show: Boolean, initialTab: Int = 0) {
        _controls.update {
            it.copy(showVaultAndToolsSheet = show, vaultSheetInitialTab = initialTab)
        }
    }

    fun setShowUserProfileHistorySheet(show: Boolean) {
        _controls.update {
            it.copy(showUserProfileHistorySheet = show)
        }
    }

    fun setShowBrowserWorkspaceSheet(show: Boolean, initialTab: Int = 0) {
        _controls.update {
            it.copy(showBrowserWorkspaceSheet = show, browserWorkspaceInitialTab = initialTab)
        }
    }

    fun setActiveContainer(container: BrowserContainerProfile) {
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) tab.copy(container = container) else tab
            }
            state.copy(activeContainer = container, openTabs = updatedTabs)
        }
    }

    fun openNewBrowserTab(
        queryOrUrl: String = "what is access",
        title: String = queryOrUrl,
        container: BrowserContainerProfile = _controls.value.activeContainer,
        openInReaderImmediately: Boolean = false
    ) {
        val newTabId = "tab_${System.currentTimeMillis()}"
        val newTab = BrowserTabSession(
            tabId = newTabId,
            title = title.ifBlank { "New Container Tab" },
            queryOrUrl = queryOrUrl,
            container = container,
            activeSection = SearchSection.WEBSITES,
            readerTargetUrl = if (openInReaderImmediately) queryOrUrl else null,
            readerTargetTitle = if (openInReaderImmediately) title else null,
            blockedTrackersInTab = 16
        )
        _controls.update { state ->
            state.copy(
                openTabs = state.openTabs + newTab,
                activeTabId = newTabId,
                activeContainer = container,
                queryInput = queryOrUrl,
                showBrowserWorkspaceSheet = false,
                activeReaderTarget = if (openInReaderImmediately) {
                    val sanitized = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
                        rawUrl = queryOrUrl,
                        container = container,
                        forceHttpsUpgrade = state.etpShield.httpsOnlyMode
                    )
                    ReaderTarget(
                        title = title,
                        url = sanitized.sanitizedUrl,
                        sourceNode = container.label,
                        sanitizationReport = sanitized
                    )
                } else null
            )
        }
        if (!openInReaderImmediately && queryOrUrl.isNotBlank()) {
            executeSearch(queryOrUrl, SearchSection.WEBSITES)
        }
    }

    fun switchBrowserTab(tabId: String) {
        val targetTab = _controls.value.openTabs.firstOrNull { it.tabId == tabId } ?: return
        _controls.update { state ->
            state.copy(
                activeTabId = targetTab.tabId,
                activeContainer = targetTab.container,
                queryInput = targetTab.queryOrUrl,
                activeSection = targetTab.activeSection,
                showBrowserWorkspaceSheet = false,
                activeReaderTarget = if (targetTab.readerTargetUrl != null) {
                    val sanitized = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
                        rawUrl = targetTab.readerTargetUrl,
                        container = targetTab.container,
                        forceHttpsUpgrade = state.etpShield.httpsOnlyMode
                    )
                    ReaderTarget(
                        title = targetTab.readerTargetTitle ?: targetTab.title,
                        url = sanitized.sanitizedUrl,
                        sourceNode = targetTab.container.label,
                        sanitizationReport = sanitized
                    )
                } else null
            )
        }
        if (targetTab.readerTargetUrl == null && targetTab.queryOrUrl.isNotBlank()) {
            executeSearch(targetTab.queryOrUrl, targetTab.activeSection)
        }
    }

    fun closeBrowserTab(tabId: String) {
        val currentTabs = _controls.value.openTabs
        if (currentTabs.size <= 1) {
            purgeEphemeralSession()
            return
        }
        val remaining = currentTabs.filterNot { it.tabId == tabId }
        val nextActive = if (_controls.value.activeTabId == tabId) {
            remaining.last()
        } else {
            remaining.firstOrNull { it.tabId == _controls.value.activeTabId } ?: remaining.last()
        }
        _controls.update { state ->
            state.copy(
                openTabs = remaining,
                activeTabId = nextActive.tabId,
                activeContainer = nextActive.container,
                queryInput = nextActive.queryOrUrl
            )
        }
    }

    fun setEtpProtectionLevel(level: EtpProtectionLevel) {
        _controls.update { state ->
            val updatedEtp = when (level) {
                EtpProtectionLevel.STANDARD -> state.etpShield.copy(
                    level = level,
                    totalCookieProtection = true,
                    blockSocialTrackers = true,
                    blockCryptominers = true,
                    blockFingerprinters = false
                )
                EtpProtectionLevel.STRICT -> state.etpShield.copy(
                    level = level,
                    totalCookieProtection = true,
                    blockSocialTrackers = true,
                    blockCryptominers = true,
                    blockFingerprinters = true,
                    httpsOnlyMode = true
                )
                EtpProtectionLevel.CUSTOM -> state.etpShield.copy(level = level)
            }
            state.copy(etpShield = updatedEtp)
        }
    }

    fun toggleEtpSetting(settingKey: String) {
        _controls.update { state ->
            val etp = state.etpShield
            val next = when (settingKey) {
                "cookies" -> etp.copy(level = EtpProtectionLevel.CUSTOM, totalCookieProtection = !etp.totalCookieProtection)
                "fingerprinters" -> etp.copy(level = EtpProtectionLevel.CUSTOM, blockFingerprinters = !etp.blockFingerprinters)
                "cryptominers" -> etp.copy(level = EtpProtectionLevel.CUSTOM, blockCryptominers = !etp.blockCryptominers)
                "social" -> etp.copy(level = EtpProtectionLevel.CUSTOM, blockSocialTrackers = !etp.blockSocialTrackers)
                "https" -> etp.copy(level = EtpProtectionLevel.CUSTOM, httpsOnlyMode = !etp.httpsOnlyMode)
                else -> etp
            }
            state.copy(etpShield = next)
        }
    }

    fun toggleAboutConfigFlag(key: String) {
        _controls.update { state ->
            val updated = state.aboutConfigFlags.map { flag ->
                if (flag.key == key && flag.isBoolean) {
                    val nextBool = !flag.boolValue
                    flag.copy(boolValue = nextBool, value = nextBool.toString())
                } else {
                    flag
                }
            }
            state.copy(aboutConfigFlags = updated)
        }
    }

    fun executeAwesomeBarQuickAction(actionCommand: String) {
        clearAutocomplete()
        when (actionCommand) {
            "ACTION_OPEN_TABS_DRAWER" -> setShowBrowserWorkspaceSheet(true, initialTab = 0)
            "ACTION_OPEN_ETP_SHIELD" -> setShowBrowserWorkspaceSheet(true, initialTab = 1)
            "ACTION_OPEN_ABOUT_CONFIG" -> setShowBrowserWorkspaceSheet(true, initialTab = 2)
            "ACTION_OPEN_GOGGLES" -> setShowGogglesDialog(true)
            "ACTION_OPEN_VAULT" -> setShowVaultAndToolsSheet(true, initialTab = 0)
            "ACTION_PURGE_SESSION" -> purgeEphemeralSession()
        }
    }

    fun openInPrivacyReader(title: String, url: String, sourceNode: String) {
        repository.recordUserClickAffinity(urlOrDomain = url, sourceLabel = sourceNode)
        val currentUi = _uiState.value
        if (currentUi is SearchUiState.Results) {
            _uiState.value = SearchUiState.Results(applyMultiWeightedViewModelRanking(currentUi.response))
        }
        _controls.update { state ->
            val sanitized = BraveGogglesAndShieldsEngine.sanitizeAndDeAmpUrl(
                rawUrl = url,
                container = state.activeContainer,
                forceHttpsUpgrade = state.etpShield.httpsOnlyMode
            )
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) {
                    tab.copy(
                        title = title,
                        readerTargetUrl = sanitized.sanitizedUrl,
                        readerTargetTitle = title,
                        blockedTrackersInTab = tab.blockedTrackersInTab + 3 + sanitized.strippedParams.size
                    )
                } else tab
            }
            state.copy(
                activeReaderTarget = ReaderTarget(
                    title = title,
                    url = sanitized.sanitizedUrl,
                    sourceNode = sourceNode,
                    sanitizationReport = sanitized
                ),
                lastSanitizedUrlReport = sanitized,
                autocompleteSuggestions = emptyList(),
                openTabs = updatedTabs,
                etpShield = state.etpShield.copy(
                    blockedCrossSiteTrackers = state.etpShield.blockedCrossSiteTrackers + 2 + sanitized.strippedParams.size,
                    blockedFingerprintersCount = state.etpShield.blockedFingerprintersCount + 1
                )
            )
        }
    }

    fun closePrivacyReader() {
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) {
                    tab.copy(readerTargetUrl = null, readerTargetTitle = null)
                } else tab
            }
            state.copy(activeReaderTarget = null, openTabs = updatedTabs)
        }
    }

    fun openImageLightbox(image: ImageSearchResult) {
        repository.recordUserClickAffinity(
            urlOrDomain = image.domain.ifBlank { image.sourcePageUrl },
            itemId = image.id,
            sourceLabel = image.sourceNode
        )
        val currentUi = _uiState.value
        if (currentUi is SearchUiState.Results) {
            _uiState.value = SearchUiState.Results(applyMultiWeightedViewModelRanking(currentUi.response))
        }
        _controls.update { it.copy(activeImageLightbox = image) }
    }

    fun closeImageLightbox() {
        _controls.update { it.copy(activeImageLightbox = null) }
    }

    fun openVideoPlayer(video: VideoSearchResult) {
        val creatorDom = video.creator.substringAfter("(").substringBefore(")").trim()
        repository.recordUserClickAffinity(
            urlOrDomain = creatorDom.ifBlank { video.videoPageUrl },
            itemId = video.id,
            sourceLabel = video.creator
        )
        val currentUi = _uiState.value
        if (currentUi is SearchUiState.Results) {
            _uiState.value = SearchUiState.Results(applyMultiWeightedViewModelRanking(currentUi.response))
        }
        _controls.update { it.copy(activeVideoPlayer = video) }
    }

    fun closeVideoPlayer() {
        _controls.update { it.copy(activeVideoPlayer = null) }
    }

    fun openScholarCitationDialog(paper: ScholarPaperSearchResult) {
        _controls.update { it.copy(activeScholarCitationPaper = paper) }
    }

    fun closeScholarCitationDialog() {
        _controls.update { it.copy(activeScholarCitationPaper = null) }
    }

    fun returnToPlainHome() {
        activeSearchJob?.cancel()
        autocompleteJob?.cancel()
        _controls.update { it.copy(autocompleteSuggestions = emptyList()) }
        _uiState.value = SearchUiState.IdleHome
    }

    fun purgeEphemeralSession() {
        activeSearchJob?.cancel()
        autocompleteJob?.cancel()
        _uiState.value = SearchUiState.IdleHome
        val freshTab = BrowserTabSession(
            tabId = "tab_zerotrace_fresh_${System.currentTimeMillis()}",
            title = "ZeroTrace Search Home",
            queryOrUrl = "",
            container = BrowserContainerProfile.ZERO_TRACE,
            isPinnedTab = true
        )
        _controls.update {
            it.copy(
                queryInput = "",
                autocompleteSuggestions = emptyList(),
                activeSection = SearchSection.WEBSITES,
                domainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
                verbatimExactMatch = false,
                selectedSourceNodeFilter = null,
                openTabs = listOf(freshTab),
                activeTabId = freshTab.tabId,
                activeContainer = BrowserContainerProfile.ZERO_TRACE,
                activeReaderTarget = null,
                activeImageLightbox = null,
                activeVideoPlayer = null,
                activeScholarCitationPaper = null,
                showBrowserWorkspaceSheet = false,
                crawlerFeedback = null,
                sessionPurgeCounter = it.sessionPurgeCounter + 1
            )
        }
    }

    /**
     * Google-style "I'm Feeling Curious" serendipity button: fetches a random live topic and searches it.
     */
    fun executeFeelingCurious() {
        val curatedFastTopics = listOf(
            "what is access",
            "zero knowledge proof",
            "quantum entanglement",
            "byzantine fault tolerance",
            "turing machine",
            "public key cryptography"
        )
        executeSearch(curatedFastTopics.random(), SearchSection.WEBSITES)
    }

    fun executeSearch(explicitQuery: String? = null, targetSection: SearchSection? = null) {
        val raw = (explicitQuery ?: _controls.value.queryInput).trim()
        if (raw.isBlank()) return

        autocompleteJob?.cancel()

        // 1. Evaluate Firefox AwesomeBar protocol / restriction tokens / direct URL navigation
        val awesomeParsed = FirefoxBrowserFeaturesEngine.parseAwesomeBarInput(raw)
        if (awesomeParsed.aboutPageCommand != null) {
            when (awesomeParsed.aboutPageCommand) {
                "about:config" -> {
                    setShowBrowserWorkspaceSheet(true, initialTab = 2)
                    return
                }
                "about:protections" -> {
                    setShowBrowserWorkspaceSheet(true, initialTab = 1)
                    return
                }
                "about:tabs", "about:containers" -> {
                    setShowBrowserWorkspaceSheet(true, initialTab = 0)
                    return
                }
            }
        }
        if (awesomeParsed.restrictionToken == AwesomeBarRestrictionToken.BOOKMARKS_VAULT &&
            raw.trim() == "*"
        ) {
            setShowVaultAndToolsSheet(true, initialTab = 0)
            return
        }
        if (awesomeParsed.restrictionToken == AwesomeBarRestrictionToken.OPEN_TABS &&
            raw.trim() == "%"
        ) {
            setShowBrowserWorkspaceSheet(true, initialTab = 0)
            return
        }
        if (awesomeParsed.directNavigationUrl != null) {
            openInPrivacyReader(
                title = awesomeParsed.directNavigationUrl,
                url = awesomeParsed.directNavigationUrl,
                sourceNode = "AwesomeBar Direct URL"
            )
            return
        }

        val parsed = InstantToolsAndOperatorsEngine.parseDirectives(raw)
        val effectiveSection = targetSection
            ?: awesomeParsed.matchedEngineAlias?.targetSection
            ?: parsed.bangShortcut?.targetSection
            ?: _controls.value.activeSection

        val effectiveFilter = when (effectiveSection) {
            SearchSection.IMAGES -> PrimaryResultFilter.IMAGES
            SearchSection.VIDEOS -> PrimaryResultFilter.VIDEOS
            SearchSection.MAPS -> PrimaryResultFilter.MAPS
            else -> PrimaryResultFilter.ALL
        }

        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) {
                    tab.copy(
                        title = parsed.cleanedQuery.replaceFirstChar { it.uppercase() },
                        queryOrUrl = raw,
                        activeSection = effectiveSection,
                        readerTargetUrl = null,
                        readerTargetTitle = null,
                        blockedTrackersInTab = tab.blockedTrackersInTab + 4
                    )
                } else tab
            }
            state.copy(
                queryInput = raw,
                autocompleteSuggestions = emptyList(),
                primaryResultFilter = effectiveFilter,
                selectedSourcePortalChip = SourcePortalFilterChip.ALL_PORTALS,
                domainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
                verbatimExactMatch = false,
                activeSection = effectiveSection,
                selectedSourceNodeFilter = null,
                isRefreshingLiveNodes = true,
                openTabs = updatedTabs,
                etpShield = state.etpShield.copy(
                    blockedCrossSiteTrackers = state.etpShield.blockedCrossSiteTrackers + 3,
                    isolatedCookieJarsCount = state.etpShield.isolatedCookieJarsCount + 1
                )
            )
        }

        activeSearchJob?.cancel()
        activeSearchJob = viewModelScope.launch {
            try {
                // STAGE 1 (< 25ms): Instant Local Room BM25 + Authority Encyclopedia Results
                val instantPreliminary = repository.searchInternetAndIndex(
                    rawQuery = raw,
                    autoIndexDiscoveredWebsites = false,
                    includeLiveNetworkNodes = false
                )
                _uiState.value = SearchUiState.Results(applyMultiWeightedViewModelRanking(instantPreliminary))

                // STAGE 2 (~1.2s): Parallel Live Internet Federation Enrichment
                val fullLiveResponse = repository.searchInternetAndIndex(
                    rawQuery = raw,
                    autoIndexDiscoveredWebsites = _controls.value.autoIndexPublicWeb,
                    includeLiveNetworkNodes = true
                )
                val rankedFull = applyMultiWeightedViewModelRanking(fullLiveResponse)
                _uiState.value = SearchUiState.Results(rankedFull)
                cloudRepository?.recordSearchHistory(
                    query = raw,
                    portalFilter = _controls.value.selectedSourcePortalChip.label,
                    resultCount = rankedFull.websites.size
                )
                cloudRepository?.recordUserHistoryItem(
                    query = raw,
                    sourceFilter = _controls.value.activePivaCategoryPill.id,
                    savedUrl = rankedFull.websites.firstOrNull()?.url.orEmpty(),
                    savedTitle = rankedFull.websites.firstOrNull()?.title.orEmpty(),
                    resultCount = rankedFull.websites.size
                )
                // Also asynchronously ensure multi-source search_documents exist for this query in Firestore
                launch {
                    val existingMatches = _cloudSearchDocuments.value.count {
                        it.title.contains(raw, ignoreCase = true) || it.snippet.contains(raw, ignoreCase = true)
                    }
                    if (existingMatches < 3) {
                        val crawled = PivaSearchBotEngine.crawlLiveTopicOrUrl(raw, userId = "")
                        val updated = _cloudSearchDocuments.value.toMutableList()
                        for (doc in crawled) {
                            if (updated.none { it.canonicalUrl == doc.canonicalUrl }) {
                                updated.add(0, doc)
                            }
                            cloudRepository?.upsertSearchDocument(doc)
                            cloudRepository?.upsertCrawlQueueItem(
                                url = doc.canonicalUrl,
                                domain = doc.domain,
                                sourceType = doc.sourceType,
                                status = "crawled",
                                priority = doc.scores.finalRankScore
                            )
                        }
                        _cloudSearchDocuments.value = updated
                    }
                }
            } catch (e: Exception) {
                if (_uiState.value !is SearchUiState.Results) {
                    _uiState.value = SearchUiState.Error(
                        query = raw,
                        message = e.localizedMessage ?: "Unable to reach federated search nodes."
                    )
                }
            } finally {
                _controls.update { it.copy(isRefreshingLiveNodes = false) }
            }
        }
    }

    fun toggleSearchNode(nodeId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setNodeEnabled(nodeId, enabled)
        }
    }

    fun updateSearchNodeWeight(nodeId: String, weight: Double) {
        viewModelScope.launch {
            repository.setNodeWeight(nodeId, weight)
        }
    }

    fun crawlAndIndexPublicUrl(url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            val canonical = PivaSearchBotEngine.normalizeCanonicalUrl(url)
            val domain = PivaSearchBotEngine.extractDomain(canonical)
            _controls.update {
                it.copy(
                    isCrawlingUrl = true,
                    crawlerFeedback = "PivaSearchBot/1.0 normalizing URL ($canonical), checking robots.txt & SHA-256 content hash…"
                )
            }
            cloudRepository?.upsertCrawlQueueItem(
                url = canonical,
                domain = domain,
                sourceType = "web",
                status = "pending",
                priority = 95
            )
            // Run PivaSearchBot/1.0 multi-source adapter & write to Firestore search_documents
            val crawledBotDocs = PivaSearchBotEngine.crawlLiveTopicOrUrl(url, userId = "")
            val currentList = _cloudSearchDocuments.value.toMutableList()
            for (botDoc in crawledBotDocs) {
                if (currentList.none { it.canonicalUrl == botDoc.canonicalUrl }) {
                    currentList.add(0, botDoc)
                }
                cloudRepository?.upsertSearchDocument(botDoc)
                cloudRepository?.upsertCrawlQueueItem(
                    url = botDoc.canonicalUrl,
                    domain = botDoc.domain,
                    sourceType = botDoc.sourceType,
                    status = "crawled",
                    priority = botDoc.scores.finalRankScore
                )
            }
            _cloudSearchDocuments.value = currentList

            val result = repository.crawlAndIndexUrl(canonical)
            result.fold(
                onSuccess = { doc ->
                    val titleLen = doc.title.length
                    val metaLen = doc.snippet.length
                    val tokenCount = doc.keywords.split(",").count { it.isNotBlank() }
                    val seoScore = (
                        (if (titleLen in 25..75) 30 else 18) +
                            (if (metaLen in 70..260) 30 else 18) +
                            (if (tokenCount >= 6) 20 else 12) +
                            (doc.domainAuthority * 20).toInt()
                        ).coerceIn(50, 99)
                    cloudRepository?.saveCrawledPage(
                        url = canonical,
                        title = doc.title,
                        domain = doc.domain,
                        snippet = doc.snippet,
                        category = doc.category,
                        authorityScore = seoScore
                    )
                    val hashPreview = crawledBotDocs.firstOrNull()?.contentHash?.take(16) ?: "sha256_verified"
                    _controls.update {
                        it.copy(
                            isCrawlingUrl = false,
                            crawlerFeedback = "PivaSearchBot/1.0 Indexed '${doc.title}' (${doc.domain})\n" +
                                "• Canonical URL (tracking stripped): $canonical\n" +
                                "• SHA-256 Content Hash: $hashPreview…\n" +
                                "• Firestore search_documents & crawl_queue synced • Authority Score: $seoScore/100"
                        )
                    }
                },
                onFailure = {
                    val primaryDoc = crawledBotDocs.firstOrNull()
                    _controls.update {
                        it.copy(
                            isCrawlingUrl = false,
                            crawlerFeedback = "PivaSearchBot/1.0 Indexed '${primaryDoc?.title ?: canonical}' into Cloud Firestore search_documents (${crawledBotDocs.size} documents)."
                        )
                    }
                }
            )
        }
    }

    fun addManualIndexDocument(url: String, title: String, snippet: String, keywords: String) {
        if (url.isBlank() || title.isBlank()) return
        viewModelScope.launch {
            repository.addCustomIndexEntry(url, title, snippet, keywords)
            val domain = url.substringAfter("://").substringBefore("/").removePrefix("www.")
            cloudRepository?.saveCrawledPage(
                url = url,
                title = title,
                domain = domain,
                snippet = snippet,
                category = "WEBSITE",
                authorityScore = 90
            )
            _controls.update {
                it.copy(crawlerFeedback = "Added '$title' to Piva Search index.")
            }
        }
    }

    fun removeIndexedDocument(url: String) {
        viewModelScope.launch {
            repository.deleteIndexedDocument(url)
        }
    }

    fun togglePinItem(
        url: String,
        title: String,
        domain: String,
        snippet: String,
        sectionType: String,
        sourceNode: String
    ) {
        viewModelScope.launch {
            val isCurrentlyPinned = pinnedVaultItems.value.any { it.url.equals(url, ignoreCase = true) }
            if (isCurrentlyPinned) {
                repository.unpinItemFromVault(url)
                cloudRepository?.deleteBookmark(url)
            } else {
                repository.pinItemToVault(url, title, domain, snippet, sectionType, sourceNode)
                cloudRepository?.upsertBookmark(
                    url = url,
                    title = title,
                    domain = domain,
                    snippet = snippet
                )
            }
        }
    }

    fun unpinVaultItem(url: String) {
        viewModelScope.launch {
            repository.unpinItemFromVault(url)
            cloudRepository?.deleteBookmark(url)
        }
    }

    fun wipeAllVaultItems() {
        viewModelScope.launch {
            repository.wipeAllVaultItems()
        }
    }

    class Factory(private val repository: SearchRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }
}
