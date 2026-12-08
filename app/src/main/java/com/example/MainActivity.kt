package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SearchRepository
import com.example.data.local.SearchIndexDatabase
import com.example.data.remote.PivaCloudFirestoreRepository
import com.example.ui.PivaGoogleAuthScreen
import com.example.ui.SearchViewModel
import com.example.ui.ZeroTraceSearchScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser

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

            val auth = remember { FirebaseAuth.getInstance() }
            var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }
            var showGoogleSignInModal by remember { mutableStateOf(false) }

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                    if (firebaseAuth.currentUser != null) {
                        showGoogleSignInModal = false
                    }
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            val uid = currentUser?.uid
            if (uid != null) {
                key(uid) {
                    val cloudRepository = remember(uid) {
                        PivaCloudFirestoreRepository.create(applicationContext, uid)
                    }
                    val cloudCrawledPages by cloudRepository.observeCrawledPages()
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val cloudBookmarks by cloudRepository.observeBookmarks()
                        .collectAsStateWithLifecycle(initialValue = emptyList())

                    LaunchedEffect(cloudRepository) {
                        searchViewModel.attachCloudRepository(cloudRepository)
                    }

                    LaunchedEffect(cloudCrawledPages.size, cloudBookmarks.size) {
                        // Cloud Firestore real-time snapshot listener active for signed-in user
                    }
                }
            } else {
                LaunchedEffect(Unit) {
                    searchViewModel.attachCloudRepository(null)
                }
            }

            MyApplicationTheme(darkTheme = controls.isDarkTheme) {
                if (showGoogleSignInModal && currentUser == null) {
                    PivaGoogleAuthScreen(
                        auth = auth,
                        onContinueSearchEngine = { showGoogleSignInModal = false }
                    )
                } else {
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
                        onSetPrimaryResultFilter = searchViewModel::setPrimaryResultFilter,
                        onSetSourcePortalChip = searchViewModel::setSourcePortalChip,
                        onAddCustomSourcePortal = searchViewModel::addCustomSourcePortal,
                        onRemoveCustomSourcePortal = searchViewModel::removeCustomSourcePortal,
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
}
