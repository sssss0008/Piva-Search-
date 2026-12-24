package com.example.openstack

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SearchViewModel(
    private val repository: PivaRepository = PivaRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<OpenStackSearchUiState>(OpenStackSearchUiState.Idle)
    val uiState: StateFlow<OpenStackSearchUiState> = _uiState.asStateFlow()

    private val _queryInput = MutableStateFlow("")
    val queryInput: StateFlow<String> = _queryInput.asStateFlow()

    private val _selectedCategory = MutableStateFlow(SearchCategory.ALL)
    val selectedCategory: StateFlow<SearchCategory> = _selectedCategory.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _queryHistory = MutableStateFlow(
        listOf(
            "Typesense full text search",
            "Crawlee Node.js web crawler",
            "SearXNG private metasearch",
            "Jetpack Compose Material 3"
        )
    )
    val queryHistory: StateFlow<List<String>> = _queryHistory.asStateFlow()

    private val _backendBaseUrl = MutableStateFlow(repository.getBaseUrl())
    val backendBaseUrl: StateFlow<String> = _backendBaseUrl.asStateFlow()

    private val _backendHealth = MutableStateFlow<BackendHealthResponse?>(null)
    val backendHealth: StateFlow<BackendHealthResponse?> = _backendHealth.asStateFlow()

    private val _isCheckingHealth = MutableStateFlow(false)
    val isCheckingHealth: StateFlow<Boolean> = _isCheckingHealth.asStateFlow()

    private val _crawlFeedback = MutableStateFlow<String?>(null)
    val crawlFeedback: StateFlow<String?> = _crawlFeedback.asStateFlow()

    private var suggestJob: Job? = null
    private var searchJob: Job? = null
    private var currentPage: Int = 1

    init {
        refreshBackendHealth()
    }

    fun onQueryChanged(value: String) {
        _queryInput.value = value
        suggestJob?.cancel()
        if (value.trim().length < 2) {
            _suggestions.value = emptyList()
            return
        }
        suggestJob = viewModelScope.launch {
            delay(250L)
            _suggestions.value = repository.suggest(value)
        }
    }

    fun clearSuggestions() {
        suggestJob?.cancel()
        _suggestions.value = emptyList()
    }

    fun clearQuery() {
        _queryInput.value = ""
        clearSuggestions()
        _uiState.value = OpenStackSearchUiState.Idle
    }

    fun selectCategory(category: SearchCategory) {
        if (_selectedCategory.value == category) return
        _selectedCategory.value = category
        val q = _queryInput.value.trim()
        if (q.isNotBlank() && _uiState.value !is OpenStackSearchUiState.Idle) {
            submitSearch(q, category)
        }
    }

    fun submitSearch(
        explicitQuery: String = _queryInput.value,
        category: SearchCategory = _selectedCategory.value
    ) {
        val trimmed = explicitQuery.trim()
        if (trimmed.isBlank()) return

        _queryInput.value = trimmed
        _selectedCategory.value = category
        clearSuggestions()
        addToHistory(trimmed)

        searchJob?.cancel()
        currentPage = 1
        searchJob = viewModelScope.launch {
            _uiState.value = OpenStackSearchUiState.Loading(trimmed, category)
            runCatching {
                repository.search(query = trimmed, page = 1, category = category)
            }.onSuccess { response ->
                _uiState.value = OpenStackSearchUiState.Success(
                    response = response,
                    isLoadingMore = false,
                    hasMorePages = response.results.size >= 10 && !response.servedFromOnDeviceFallback
                )
            }.onFailure { err ->
                _uiState.value = OpenStackSearchUiState.Error(
                    query = trimmed,
                    message = err.message ?: "Unable to complete search."
                )
            }
        }
    }

    fun loadNextPage() {
        val current = _uiState.value as? OpenStackSearchUiState.Success ?: return
        if (current.isLoadingMore || !current.hasMorePages) return

        val nextPage = currentPage + 1
        _uiState.value = current.copy(isLoadingMore = true)
        viewModelScope.launch {
            runCatching {
                repository.search(
                    query = current.response.query,
                    page = nextPage,
                    category = _selectedCategory.value
                )
            }.onSuccess { nextResponse ->
                currentPage = nextPage
                val merged = (current.response.results + nextResponse.results)
                    .distinctBy { it.url.lowercase() }
                _uiState.value = OpenStackSearchUiState.Success(
                    response = current.response.copy(
                        page = nextPage,
                        latencyMs = nextResponse.latencyMs,
                        totalResults = maxOf(current.response.totalResults, merged.size),
                        pivaIndexHits = current.response.pivaIndexHits + nextResponse.pivaIndexHits,
                        liveWebHits = current.response.liveWebHits + nextResponse.liveWebHits,
                        flywheelQueued = current.response.flywheelQueued + nextResponse.flywheelQueued,
                        results = merged
                    ),
                    isLoadingMore = false,
                    hasMorePages = nextResponse.results.size >= 8
                )
            }.onFailure {
                _uiState.value = current.copy(isLoadingMore = false, hasMorePages = false)
            }
        }
    }

    fun updateBackendUrl(rawUrl: String) {
        val updated = repository.updateBaseUrl(rawUrl)
        _backendBaseUrl.value = updated
        refreshBackendHealth()
    }

    fun refreshBackendHealth() {
        viewModelScope.launch {
            _isCheckingHealth.value = true
            _backendHealth.value = repository.checkBackendHealth().getOrElse {
                BackendHealthResponse(status = "offline")
            }
            _isCheckingHealth.value = false
        }
    }

    fun submitUrlToCrawler(url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _crawlFeedback.value = "Submitting $trimmed to frontier queue…"
            val res = repository.enqueueSeedUrl(trimmed)
            _crawlFeedback.value = res.fold(
                onSuccess = {
                    "Enqueued for Crawlee indexing (hash ${it.urlHash.take(10)}…)."
                },
                onFailure = {
                    "Self-hosted backend offline — launch Docker stack to run live Crawlee indexing."
                }
            )
        }
    }

    fun removeHistoryItem(query: String) {
        _queryHistory.value = _queryHistory.value.filterNot { it.equals(query, ignoreCase = true) }
    }

    fun clearHistory() {
        _queryHistory.value = emptyList()
    }

    private fun addToHistory(query: String) {
        _queryHistory.value = (listOf(query) + _queryHistory.value.filterNot { it.equals(query, ignoreCase = true) }).take(12)
    }

    class Factory(
        private val repository: PivaRepository = PivaRepository()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(repository) as T
        }
    }
}
