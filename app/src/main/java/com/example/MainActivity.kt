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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.SearchRepository
import com.example.data.local.SearchIndexDatabase
import com.example.data.remote.PivaCloudFirestoreRepository
import com.example.ui.PivaGoogleAuthScreen
import com.example.ui.SearchViewModel
import com.example.ui.ZeroTraceSearchScreen
import com.example.ui.attemptAutoSignIn
import com.example.ui.signOutGoogleAccount
import com.example.ui.theme.MyApplicationTheme
import coil.Coil
import com.example.ui.PivaSafeImageLoader
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            com.example.ui.SafeWebViewSupport.performEmergencyMemoryTrim(applicationContext)
            com.example.data.PivaCdnAndCrashShieldEngine.trimMemory()
            PivaSafeImageLoader.clearMemoryCache(applicationContext)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            com.example.data.PivaCdnAndCrashShieldEngine.initialize(applicationContext)
        }
        runCatching {
            Coil.setImageLoader { PivaSafeImageLoader.create(applicationContext) }
        }
        runCatching { configureAppCheck(this, intent) }
        enableEdgeToEdge()
        runCatching { com.example.data.PivaPersistentSearchCache.initialize(applicationContext) }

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
            val cloudSearchDocs by searchViewModel.cloudSearchDocuments.collectAsStateWithLifecycle()
            val cloudCrawlQueue by searchViewModel.cloudCrawlQueue.collectAsStateWithLifecycle()
            val frontierTelemetry by searchViewModel.frontierTelemetry.collectAsStateWithLifecycle()
            val selfTrainingState by searchViewModel.selfTrainingState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                runCatching { searchViewModel.initialize24x7AutonomousSystem(applicationContext) }
            }

            // Protect Private/Incognito tabs from screenshots, screen recordings, and Recent Apps preview leaks
            val isPrivateSessionActive = remember(controls.openTabs, controls.activeTabId) {
                controls.openTabs.firstOrNull { it.tabId == controls.activeTabId }?.isIncognito == true
            }
            LaunchedEffect(isPrivateSessionActive) {
                runCatching {
                    if (isPrivateSessionActive) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }

            val auth = remember { runCatching { Firebase.auth }.getOrNull() }
            val authScope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(this@MainActivity) }
            var currentUser by remember { mutableStateOf<FirebaseUser?>(auth?.currentUser) }
            var showGoogleSignInModal by remember { mutableStateOf(false) }

            LaunchedEffect(auth) {
                if (auth != null && auth.currentUser == null) {
                    attemptAutoSignIn(
                        context = this@MainActivity,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            currentUser = auth.currentUser
                            showGoogleSignInModal = false
                        },
                        onUnauthenticated = { },
                        scope = authScope
                    )
                }
            }

            DisposableEffect(auth) {
                val firebaseAuth = auth
                if (firebaseAuth == null) {
                    onDispose { }
                } else {
                    val listener = FirebaseAuth.AuthStateListener { fa ->
                        currentUser = fa.currentUser
                        if (fa.currentUser != null) {
                            showGoogleSignInModal = false
                        }
                    }
                    firebaseAuth.addAuthStateListener(listener)
                    onDispose { runCatching { firebaseAuth.removeAuthStateListener(listener) } }
                }
            }

            val uid = currentUser?.uid
            if (uid != null) {
                key(uid) {
                    val cloudRepository = remember(uid) {
                        runCatching { PivaCloudFirestoreRepository.create(applicationContext, uid) }.getOrNull()
                    }
                    if (cloudRepository != null) {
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
                }
            } else {
                LaunchedEffect(Unit) {
                    searchViewModel.attachCloudRepository(null)
                }
            }

            MyApplicationTheme(darkTheme = controls.isDarkTheme) {
                if (showGoogleSignInModal && currentUser == null && auth != null) {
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
                        cloudSearchDocuments = cloudSearchDocs,
                        cloudCrawlQueue = cloudCrawlQueue,
                        onQueryChange = searchViewModel::updateQueryInput,
                        onClearAutocomplete = searchViewModel::clearAutocomplete,
                        onExecuteSearch = searchViewModel::executeSearch,
                        onExecuteFeelingCurious = searchViewModel::executeFeelingCurious,
                        onSetPivaCategoryPill = searchViewModel::setPivaCategoryPill,
                        onSeedTopicDataset = searchViewModel::seedBuiltInTopicDataset,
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
                        onOpenReader = { t, u, s -> searchViewModel.openInPrivacyReader(t, u, s, startInFullBrowser = true) },
                        onOpenFullBrowser = { t, u, s -> searchViewModel.openInPrivacyReader(t, u, s, startInFullBrowser = true) },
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
                        onSanitizeUrl = searchViewModel::sanitizeCustomUrlInput,
                        onSelectWorkspaceMode = searchViewModel::setWorkspaceMode,
                        onToggleWebGrounding = searchViewModel::setWebGroundingEnabled,
                        onUpdateAttachedUrl = searchViewModel::setAttachedContextUrl,
                        onSelectPromptTemplate = searchViewModel::selectAiPromptTemplate,
                        onSendAiChatMessage = searchViewModel::sendAiChatMessage,
                        onClearAiChat = searchViewModel::clearAiChatHistory,
                        onRunDeepResearch = searchViewModel::runDeepResearchAgent,
                        onOpenSandboxPreview = searchViewModel::openDualModeSandboxPreview,
                        onCloseSandboxPreview = searchViewModel::closeDualModeSandboxPreview,
                        onSummarizeSandboxPageWithAi = searchViewModel::summarizeActiveSandboxPageWithAi,
                        onSetShowCrawlerAdmin = searchViewModel::setShowCrawlerAdminDrawer,
                        onSetShowMicroTools = searchViewModel::setShowMicroToolsDialog,
                        onRefreshLiveWeather = searchViewModel::refreshLiveWeatherForecast,
                        onIngestSitemapOrRss = searchViewModel::ingestSitemapOrRssFeed,
                        onRecalculatePageRank = searchViewModel::runIterativePageRankRecalculation,
                        onDeleteFirestoreDocument = searchViewModel::deleteFirestoreDocument,
                        onTriggerBurnWithAnimation = searchViewModel::triggerOneTapBurnWithAnimation,
                        frontierTelemetry = frontierTelemetry,
                        selfTrainingState = selfTrainingState,
                        onToggle24x7Crawler = { enabled ->
                            searchViewModel.toggle24x7AutonomousCrawler(applicationContext, enabled)
                        },
                        onRunMultiThreadedSectorCrawl = searchViewModel::runMultiThreadedSectorCrawl,
                        onRunSelfTrainingEpoch = searchViewModel::runSelfTrainingRankingEpoch,
                        signedInUserEmail = currentUser?.email,
                        onRequestGoogleSignIn = { showGoogleSignInModal = true },
                        onSignOutGoogle = {
                            searchViewModel.attachCloudRepository(null)
                            if (auth != null) {
                                signOutGoogleAccount(
                                    credentialManager = credentialManager,
                                    scope = authScope,
                                    auth = auth,
                                    onSignOutComplete = { currentUser = null }
                                )
                            }
                        },
                        onSelectSearchEngine = searchViewModel::selectSearchEngine,
                        onToggleDirectEngineWebViewMode = searchViewModel::toggleDirectEngineWebViewMode,
                        onSetShowSiteScanner = searchViewModel::setShowSiteScannerDialog,
                        onScanAndIndexWebsite = searchViewModel::scanAndIndexUserWebsite,
                        onGenerateAiEnhancedSummary = { q ->
                            searchViewModel.generateAiEnhancedSummaryForQuery(
                                query = q,
                                isAutoBackground = false,
                                forceDeepResynthesis = true
                            )
                        },
                        onSetShowPowerSuite = searchViewModel::setShowPowerSuite120Dialog,
                        onLaunchPowerSuiteAiWorkflow = searchViewModel::launchPowerSuiteAiWorkflow,
                        onSetShowSuperHub = searchViewModel::setShowSuperHubDialog,
                        onSetShowCommandPalette = searchViewModel::setShowCommandPalette,
                        onUpdateSearchFilters = searchViewModel::updateSearchFilters,
                        onUpsertDomainRule = searchViewModel::upsertDomainRule,
                        onRemoveDomainRule = searchViewModel::removeDomainRule,
                        onCreateResearchSpace = searchViewModel::createResearchSpace,
                        onDeleteResearchSpace = searchViewModel::deleteResearchSpace,
                        onAddItemToResearchSpace = searchViewModel::addItemToResearchSpace,
                        onRemoveItemFromSpace = searchViewModel::removeItemFromResearchSpace,
                        onSaveUrlOffline = searchViewModel::saveUrlToOfflineReadingList,
                        onToggleOfflineRead = searchViewModel::toggleOfflineArticleRead,
                        onDeleteOfflineArticle = searchViewModel::deleteOfflineArticle,
                        onAddSpeedDialTile = searchViewModel::addSpeedDialTile,
                        onRemoveSpeedDialTile = searchViewModel::removeSpeedDialTile,
                        onAddCustomRssFeed = searchViewModel::addCustomRssFeed,
                        onSetShowPrivacyDashboard = searchViewModel::setShowPrivacyDashboardDialog,
                        onSetShowPdfReader = searchViewModel::setShowPdfReaderDialog,
                        onSetShowCyberShield = searchViewModel::setShowCyberShieldDialog,
                        onSetShowZkSyncAndMcp = searchViewModel::setShowZkSyncAndMcpDialog,
                        onCloudPushZkBookmarks = searchViewModel::syncZeroKnowledgeBookmarksPush,
                        onCloudPullZkBookmarks = searchViewModel::syncZeroKnowledgeBookmarksPull,
                        onLaunchStarterPack = searchViewModel::launchCrawlerStarterPack,
                        onImportIndexJson = searchViewModel::importLocalIndexJson,
                        onQuickSaveToCollectionAndOffline = { title, url, snippet ->
                            val dom = com.example.data.remote.PivaSearchBotEngine.extractDomain(url)
                            searchViewModel.quickSaveResultToCollectionAndOffline(
                                title = title,
                                url = url,
                                domain = dom,
                                snippet = snippet
                            )
                            searchViewModel.saveItemToResearchCollection(
                                title = title,
                                url = url,
                                domain = dom,
                                summaryNote = snippet
                            )
                        },
                        onSelectVerticalTopic = searchViewModel::selectVerticalTopic,
                        onSetVerticalQuickFilter = searchViewModel::setVerticalQuickFilter,
                        onApplyOperatorChip = searchViewModel::applyOperatorChip,
                        onSelectRegionPriority = searchViewModel::setRegionPriority,
                        onSelectWorldCountry = searchViewModel::selectWorldCountry,
                        onCrawlGlobalBatchNow = { searchViewModel.crawlGlobalSiteBatchNow() },
                        onCrawlMasterDirectoryCategory = searchViewModel::crawlMasterDirectoryCategory,
                        onOpenNewPrivateTab = searchViewModel::openNewPrivateTab,
                        onBurnAllPrivateTabs = searchViewModel::burnAllPrivateTabs,
                        onSaveToResearchCollection = searchViewModel::saveItemToResearchCollection,
                        pivaAiStudioCallbacks = com.example.ui.PivaAiStudioCallbacks(
                            onSelectTab = searchViewModel::selectAiStudioTab,
                            onCreateNewChatSession = searchViewModel::createNewAiChatSession,
                            onSwitchChatSession = searchViewModel::switchAiChatSession,
                            onAttachChatImageUri = { uri -> searchViewModel.attachChatImageFromUri(applicationContext, uri) },
                            onClearChatAttachedImage = searchViewModel::clearChatAttachedImage,
                            onUploadDocumentUris = { uris -> searchViewModel.uploadDocumentsForAiAnalyzer(applicationContext, uris) },
                            onRemoveDocument = searchViewModel::removeUploadedDocument,
                            onClearAllDocuments = searchViewModel::clearUploadedDocuments,
                            onRunDocumentAnalysis = searchViewModel::runDocumentAnalysis,
                            onPickImageEditSourceUri = { uri -> searchViewModel.pickImageStudioEditSource(applicationContext, uri) },
                            onSetImageEditSourceBitmap = searchViewModel::setImageStudioEditSourceBitmap,
                            onGenerateOrEditImage = searchViewModel::generateOrEditAiImage,
                            onPickVideoReferenceImageUri = { uri -> searchViewModel.pickVideoStudioReferenceImage(applicationContext, uri) },
                            onClearVideoReferenceImage = searchViewModel::clearVideoStudioReferenceImage,
                            onStartVideoJob = searchViewModel::startVideoProductionJob,
                            onCancelVideoJob = searchViewModel::cancelVideoProductionJob
                        )
                    )
                }
            }
        }
    }
}
