package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SearchRepository
import com.example.data.local.SearchIndexDatabase
import com.example.ui.SearchViewModel
import com.example.ui.ZeroTraceSearchScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = SearchIndexDatabase.getInstance(applicationContext)
        val repository = SearchRepository(database.searchIndexDao())
        val factory = SearchViewModel.Factory(repository)

        setContent {
            val searchViewModel: SearchViewModel = viewModel(factory = factory)
            val uiState by searchViewModel.uiState.collectAsStateWithLifecycle()
            val controls by searchViewModel.controls.collectAsStateWithLifecycle()
            val indexedDocs by searchViewModel.indexedDocuments.collectAsStateWithLifecycle()
            val indexedCount by searchViewModel.indexedDocumentCount.collectAsStateWithLifecycle()
            val nodes by searchViewModel.searchNodes.collectAsStateWithLifecycle()
            val pinnedVault by searchViewModel.pinnedVaultItems.collectAsStateWithLifecycle()
            val searchHistory by searchViewModel.searchHistory.collectAsStateWithLifecycle()

            MyApplicationTheme(darkTheme = controls.isDarkTheme) {
                ZeroTraceSearchScreen(
                    uiState = uiState,
                    controls = controls,
                    indexedDocuments = indexedDocs,
                    indexedDocumentCount = indexedCount,
                    searchNodes = nodes,
                    pinnedVaultItems = pinnedVault,
                    searchHistory = searchHistory,
                    onQueryChange = searchViewModel::updateQueryInput,
                    onClearAutocomplete = searchViewModel::clearAutocomplete,
                    onExecuteSearch = searchViewModel::executeSearch,
                    onExecuteFeelingCurious = searchViewModel::executeFeelingCurious,
                    onDeleteSearchHistoryItem = searchViewModel::deleteSearchHistoryItem,
                    onClearSearchHistory = searchViewModel::clearAllSearchHistory,
                    onSelectSection = searchViewModel::selectSection,
                    onSetSortOrder = searchViewModel::setSortOrder,
                    onSetDomainScopeFilter = searchViewModel::setDomainScopeFilter,
                    onToggleVerbatimExactMatch = searchViewModel::toggleVerbatimExactMatch,
                    onSetSourceFilter = searchViewModel::setSourceNodeFilter,
                    onToggleScoreFormula = searchViewModel::toggleScoreFormulaBreakdown,
                    onToggleAutoIndex = searchViewModel::toggleAutoIndexPublicWeb,
                    onToggleDarkTheme = searchViewModel::toggleDarkTheme,
                    onOpenBackendConsole = searchViewModel::setShowBackendConsole,
                    onOpenVaultAndTools = searchViewModel::setShowVaultAndToolsSheet,
                    onOpenUserProfileHistorySheet = searchViewModel::setShowUserProfileHistorySheet,
                    onPurgeSession = searchViewModel::purgeEphemeralSession,
                    onReturnHome = searchViewModel::returnToPlainHome,
                    onOpenReader = searchViewModel::openInPrivacyReader,
                    onCloseReader = searchViewModel::closePrivacyReader,
                    onOpenImageLightbox = searchViewModel::openImageLightbox,
                    onCloseImageLightbox = searchViewModel::closeImageLightbox,
                    onOpenVideoPlayer = searchViewModel::openVideoPlayer,
                    onCloseVideoPlayer = searchViewModel::closeVideoPlayer,
                    onOpenScholarCitation = searchViewModel::openScholarCitationDialog,
                    onCloseScholarCitation = searchViewModel::closeScholarCitationDialog,
                    onToggleNode = searchViewModel::toggleSearchNode,
                    onUpdateNodeWeight = searchViewModel::updateSearchNodeWeight,
                    onCrawlUrl = searchViewModel::crawlAndIndexPublicUrl,
                    onAddManualDocument = searchViewModel::addManualIndexDocument,
                    onDeleteDocument = searchViewModel::removeIndexedDocument,
                    onTogglePinItem = searchViewModel::togglePinItem,
                    onUnpinVaultItem = searchViewModel::unpinVaultItem,
                    onWipeVault = searchViewModel::wipeAllVaultItems,
                    onOpenBrowserWorkspace = searchViewModel::setShowBrowserWorkspaceSheet,
                    onSwitchTab = searchViewModel::switchBrowserTab,
                    onCloseTab = searchViewModel::closeBrowserTab,
                    onOpenNewTab = searchViewModel::openNewBrowserTab,
                    onSelectContainer = searchViewModel::setActiveContainer,
                    onSetEtpLevel = searchViewModel::setEtpProtectionLevel,
                    onToggleEtpSetting = searchViewModel::toggleEtpSetting,
                    onToggleAboutConfigFlag = searchViewModel::toggleAboutConfigFlag,
                    onExecuteQuickAction = searchViewModel::executeAwesomeBarQuickAction,
                    onSelectGogglePreset = searchViewModel::setActiveGogglePreset,
                    onUpdateCustomGoggleDsl = searchViewModel::updateCustomGoggleDsl,
                    onOpenGogglesDialog = searchViewModel::setShowGogglesDialog,
                    onSanitizeUrl = searchViewModel::sanitizeCustomUrlInput
                )
            }
        }
    }
}
