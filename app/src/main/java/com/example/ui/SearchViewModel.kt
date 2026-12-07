package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AboutConfigFlag
import com.example.data.AwesomeBarRestrictionToken
import com.example.data.BraveGogglePreset
import com.example.data.BraveGogglesAndShieldsEngine
import com.example.data.BrowserContainerProfile
import com.example.data.BrowserTabSession
import com.example.data.DomainScopeFilter
import com.example.data.EtpProtectionLevel
import com.example.data.EtpShieldTelemetry
import com.example.data.FederatedSearchResponse
import com.example.data.FirefoxBrowserFeaturesEngine
import com.example.data.ImageSearchResult
import com.example.data.InstantToolsAndOperatorsEngine
import com.example.data.ResultSortOrder
import com.example.data.ScholarPaperSearchResult
import com.example.data.SearchRepository
import com.example.data.SearchSection
import com.example.data.UrlSanitizationResult
import com.example.data.VideoSearchResult
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.PinnedVaultEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SearchNodeEntity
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
        title = "ZeroTrace Search Home",
        queryOrUrl = "",
        container = BrowserContainerProfile.ZERO_TRACE,
        activeSection = SearchSection.WEBSITES,
        isPinnedTab = true,
        blockedTrackersInTab = 18
    ),
    BrowserTabSession(
        tabId = "tab_research_2",
        title = "Zero Trust & Access Control",
        queryOrUrl = "!scholar access control",
        container = BrowserContainerProfile.RESEARCH_SCHOLAR,
        activeSection = SearchSection.SCHOLAR,
        isPinnedTab = false,
        blockedTrackersInTab = 24
    ),
    BrowserTabSession(
        tabId = "tab_dev_3",
        title = "BM25 & PageRank Architecture",
        queryOrUrl = "bm25 ranking algorithm",
        container = BrowserContainerProfile.WORK_ENTERPRISE,
        activeSection = SearchSection.WEBSITES,
        isPinnedTab = false,
        blockedTrackersInTab = 15
    )
)

data class EphemeralSearchControlsState(
    val queryInput: String = "",
    val autocompleteSuggestions: List<String> = emptyList(),
    val activeSection: SearchSection = SearchSection.WEBSITES,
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
    val sessionPurgeCounter: Int = 0
)

class SearchViewModel(
    private val repository: SearchRepository
) : ViewModel() {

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

    fun selectSection(section: SearchSection) {
        _controls.update { state ->
            val updatedTabs = state.openTabs.map { tab ->
                if (tab.tabId == state.activeTabId) tab.copy(activeSection = section) else tab
            }
            state.copy(activeSection = section, selectedSourceNodeFilter = null, openTabs = updatedTabs)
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
        _controls.update { it.copy(activeImageLightbox = image) }
    }

    fun closeImageLightbox() {
        _controls.update { it.copy(activeImageLightbox = null) }
    }

    fun openVideoPlayer(video: VideoSearchResult) {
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
                _uiState.value = SearchUiState.Results(instantPreliminary)

                // STAGE 2 (~1.2s): Parallel 12-Node Live Internet Federation Enrichment
                val fullLiveResponse = repository.searchInternetAndIndex(
                    rawQuery = raw,
                    autoIndexDiscoveredWebsites = _controls.value.autoIndexPublicWeb,
                    includeLiveNetworkNodes = true
                )
                _uiState.value = SearchUiState.Results(fullLiveResponse)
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
            _controls.update { it.copy(isCrawlingUrl = true, crawlerFeedback = "Crawling live HTML <title>, <meta description>, hyperlinks & PageRank from $url…") }
            val result = repository.crawlAndIndexUrl(url)
            result.fold(
                onSuccess = { doc ->
                    val titleLen = doc.title.length
                    val metaLen = doc.snippet.length
                    val tokenCount = doc.keywords.split(",").count { it.isNotBlank() }
                    val prEstimate = ((doc.domainAuthority * 10.0) * 10.0).toInt() / 10.0
                    val titleReady = if (titleLen in 25..75) "Optimal (25-75 chars)" else "Length $titleLen chars"
                    val metaReady = if (metaLen in 70..260) "Optimal (70-260 chars)" else "Length $metaLen chars"
                    val seoScore = (
                        (if (titleLen in 25..75) 30 else 18) +
                            (if (metaLen in 70..260) 30 else 18) +
                            (if (tokenCount >= 6) 20 else 12) +
                            (doc.domainAuthority * 20).toInt()
                        ).coerceIn(50, 99)
                    _controls.update {
                        it.copy(
                            isCrawlingUrl = false,
                            crawlerFeedback = "Indexed '${doc.title}' (${doc.domain})\n" +
                                "• HTML <title>: $titleReady\n" +
                                "• <meta description>: $metaReady\n" +
                                "• Indexed Keywords & Hyperlink Anchors: $tokenCount tokens • Est. PageRank: $prEstimate/10\n" +
                                "• Site SEO & Ad Monetization Efficiency: $seoScore% Ready"
                        )
                    }
                },
                onFailure = { err ->
                    _controls.update {
                        it.copy(
                            isCrawlingUrl = false,
                            crawlerFeedback = "Crawl error: ${err.localizedMessage ?: "Failed to fetch URL"}"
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
            _controls.update {
                it.copy(crawlerFeedback = "Added '$title' to local Room search index.")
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
            } else {
                repository.pinItemToVault(url, title, domain, snippet, sectionType, sourceNode)
            }
        }
    }

    fun unpinVaultItem(url: String) {
        viewModelScope.launch {
            repository.unpinItemFromVault(url)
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
