package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DomainScopeFilter
import com.example.data.FederatedSearchResponse
import com.example.data.ImageSearchResult
import com.example.data.InstantToolsAndOperatorsEngine
import com.example.data.ResultSortOrder
import com.example.data.ScholarPaperSearchResult
import com.example.data.SearchRepository
import com.example.data.SearchSection
import com.example.data.VideoSearchResult
import com.example.data.local.IndexedDocumentEntity
import com.example.data.local.PinnedVaultEntity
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
    val sourceNode: String
)

data class EphemeralSearchControlsState(
    val queryInput: String = "",
    val autocompleteSuggestions: List<String> = emptyList(),
    val activeSection: SearchSection = SearchSection.WEBSITES,
    val sortOrder: ResultSortOrder = ResultSortOrder.BM25_RELEVANCE,
    val domainScopeFilter: DomainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
    val verbatimExactMatch: Boolean = false,
    val selectedSourceNodeFilter: String? = null,
    val showScoreFormulaBreakdown: Boolean = false,
    val autoIndexPublicWeb: Boolean = true,
    val isDarkTheme: Boolean = true,
    val showBackendConsole: Boolean = false,
    val showVaultAndToolsSheet: Boolean = false,
    val vaultSheetInitialTab: Int = 0,
    val activeReaderTarget: ReaderTarget? = null,
    val activeImageLightbox: ImageSearchResult? = null,
    val activeVideoPlayer: VideoSearchResult? = null,
    val activeScholarCitationPaper: ScholarPaperSearchResult? = null,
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

    private var activeSearchJob: Job? = null
    private var autocompleteJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun updateQueryInput(newQuery: String) {
        _controls.update { it.copy(queryInput = newQuery) }
        autocompleteJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            _controls.update { it.copy(autocompleteSuggestions = emptyList()) }
            return
        }
        autocompleteJob = viewModelScope.launch {
            delay(220)
            val suggestions = repository.fetchAutocompleteSuggestions(trimmed)
            _controls.update { state ->
                if (state.queryInput.trim() == trimmed) {
                    state.copy(autocompleteSuggestions = suggestions)
                } else {
                    state
                }
            }
        }
    }

    fun clearAutocomplete() {
        autocompleteJob?.cancel()
        _controls.update { it.copy(autocompleteSuggestions = emptyList()) }
    }

    fun selectSection(section: SearchSection) {
        _controls.update { it.copy(activeSection = section, selectedSourceNodeFilter = null) }
    }

    fun setSortOrder(order: ResultSortOrder) {
        _controls.update { it.copy(sortOrder = order) }
    }

    fun setDomainScopeFilter(scope: DomainScopeFilter) {
        _controls.update { it.copy(domainScopeFilter = scope) }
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

    fun openInPrivacyReader(title: String, url: String, sourceNode: String) {
        _controls.update {
            it.copy(
                activeReaderTarget = ReaderTarget(title = title, url = url, sourceNode = sourceNode),
                autocompleteSuggestions = emptyList()
            )
        }
    }

    fun closePrivacyReader() {
        _controls.update { it.copy(activeReaderTarget = null) }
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
        _controls.update {
            it.copy(
                queryInput = "",
                autocompleteSuggestions = emptyList(),
                activeSection = SearchSection.WEBSITES,
                domainScopeFilter = DomainScopeFilter.ALL_DOMAINS,
                verbatimExactMatch = false,
                selectedSourceNodeFilter = null,
                activeReaderTarget = null,
                activeImageLightbox = null,
                activeVideoPlayer = null,
                activeScholarCitationPaper = null,
                crawlerFeedback = null,
                sessionPurgeCounter = it.sessionPurgeCounter + 1
            )
        }
    }

    /**
     * Google-style "I'm Feeling Curious" serendipity button: fetches a random live topic and searches it.
     */
    fun executeFeelingCurious() {
        activeSearchJob?.cancel()
        autocompleteJob?.cancel()
        activeSearchJob = viewModelScope.launch {
            _uiState.value = SearchUiState.Searching("Discovering curious topic…")
            val topic = repository.fetchFeelingCuriousTopic()
            _controls.update {
                it.copy(
                    queryInput = topic,
                    autocompleteSuggestions = emptyList(),
                    activeSection = SearchSection.WEBSITES
                )
            }
            _uiState.value = SearchUiState.Searching(topic)
            try {
                val response = repository.searchInternetAndIndex(
                    rawQuery = topic,
                    autoIndexDiscoveredWebsites = _controls.value.autoIndexPublicWeb
                )
                _uiState.value = SearchUiState.Results(response)
            } catch (e: Exception) {
                _uiState.value = SearchUiState.Error(
                    query = topic,
                    message = e.localizedMessage ?: "Unable to reach federated search nodes."
                )
            }
        }
    }

    fun executeSearch(explicitQuery: String? = null, targetSection: SearchSection? = null) {
        val raw = (explicitQuery ?: _controls.value.queryInput).trim()
        if (raw.isBlank()) return

        autocompleteJob?.cancel()
        val parsed = InstantToolsAndOperatorsEngine.parseDirectives(raw)
        val effectiveSection = targetSection ?: parsed.bangShortcut?.targetSection ?: _controls.value.activeSection

        _controls.update {
            it.copy(
                queryInput = raw,
                autocompleteSuggestions = emptyList(),
                activeSection = effectiveSection,
                selectedSourceNodeFilter = null
            )
        }

        activeSearchJob?.cancel()
        activeSearchJob = viewModelScope.launch {
            _uiState.value = SearchUiState.Searching(raw)
            try {
                val response = repository.searchInternetAndIndex(
                    rawQuery = raw,
                    autoIndexDiscoveredWebsites = _controls.value.autoIndexPublicWeb
                )
                _uiState.value = SearchUiState.Results(response)
            } catch (e: Exception) {
                _uiState.value = SearchUiState.Error(
                    query = raw,
                    message = e.localizedMessage ?: "Unable to reach federated search nodes."
                )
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
