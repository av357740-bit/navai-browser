package com.navai.browser

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.navai.browser.adblock.AdBlockEngine
import com.navai.browser.adblock.AdBlockInterceptor
import com.navai.browser.adblock.FilterListUpdater
import com.navai.browser.core.BrandConfig
import com.navai.browser.core.BrowserPreferences
import com.navai.browser.data.HistoryEntity
import com.navai.browser.downloads.DownloadController
import com.navai.browser.engine.NavWebChromeClient
import com.navai.browser.engine.TabManager
import com.navai.browser.mcp.DomBridgeController
import com.navai.browser.mcp.McpSessionManager
import com.navai.browser.performance.MemoryPressureObserver
import com.navai.browser.plugins.BuiltInPluginsController
import com.navai.browser.plugins.TtsReaderManager
import com.navai.browser.plugins.UserscriptEngine
import com.navai.browser.privacy.BiometricVaultGuard
import com.navai.browser.privacy.ClearDataSelection
import com.navai.browser.privacy.PrivacyCleaner
import com.navai.browser.recipes.FormRecipeRecorder
import com.navai.browser.recipes.FormRecipeRunner
import com.navai.browser.tools.SarkariImageResizer
import com.navai.browser.ui.BrowserScreen
import com.navai.browser.ui.theme.NavAiBrowserTheme
import com.navai.browser.updater.ApkInstallerHelper
import com.navai.browser.updater.OtaUpdateChecker
import com.navai.browser.widget.NavAiSearchWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : FragmentActivity() {

    private lateinit var tabManager: TabManager
    private lateinit var downloadController: DownloadController
    private lateinit var mcpSessionManager: McpSessionManager

    // Lightweight AdBlock & Built-in Utility Engines (Video sniffer bloat removed for maximum speed)
    private lateinit var adBlockEngine: AdBlockEngine
    private lateinit var adBlockInterceptor: AdBlockInterceptor
    private lateinit var filterListUpdater: FilterListUpdater
    private lateinit var userscriptEngine: UserscriptEngine
    private lateinit var ttsReaderManager: TtsReaderManager
    private lateinit var builtInPluginsController: BuiltInPluginsController

    // Offline Recipes, Sarkari Resizer & OTA Engines
    private lateinit var recipeDomBridge: DomBridgeController
    private lateinit var formRecipeRecorder: FormRecipeRecorder
    private lateinit var formRecipeRunner: FormRecipeRunner
    private lateinit var sarkariImageResizer: SarkariImageResizer
    private lateinit var otaUpdateChecker: OtaUpdateChecker
    private lateinit var apkInstallerHelper: ApkInstallerHelper
    private var memoryPressureObserver: MemoryPressureObserver? = null

    private var latestPrefs: BrowserPreferences = BrowserPreferences()

    // Manual <input type="file"> chooser callback (100% manual user selection)
    private var pendingFilePathCallback: ValueCallback<Array<Uri>>? = null

    // Fullscreen HTML5 video state
    private val fullscreenVideoViewState = mutableStateOf<View?>(null)
    private var fullscreenCustomViewCallback: WebChromeClient.CustomViewCallback? = null

    // Last blocked aggressive popup URL (shown as "Popup blocked — Allow Once" banner)
    private val blockedPopupUrlState = mutableStateOf<String?>(null)
    private val widgetOpenAiAutomationState = mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Keep-alive service still runs; notification shows if granted */ }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFilePathCallback
        pendingFilePathCallback = null
        if (callback == null) return@registerForActivityResult

        if (result.resultCode != Activity.RESULT_OK || result.data == null) {
            callback.onReceiveValue(null)
            return@registerForActivityResult
        }

        val data = result.data!!
        val uris: Array<Uri>? = when {
            data.clipData != null -> {
                val clip = data.clipData!!
                Array(clip.itemCount) { index -> clip.getItemAt(index).uri }
            }
            data.data != null -> arrayOf(data.data!!)
            else -> null
        }
        callback.onReceiveValue(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as NavAiApplication
        latestPrefs = runBlocking { app.settings.preferencesFlow.first() }

        downloadController = DownloadController(
            context = this,
            downloadDao = app.database.downloadDao(),
            scope = lifecycleScope
        )

        tabManager = TabManager(
            context = this,
            forceDarkProvider = { latestPrefs.forceDarkWebPages },
            saveHistoryProvider = { latestPrefs.saveHistoryEnabled },
            alwaysUseHttpsProvider = { latestPrefs.alwaysUseHttps },
            stopAppRedirectsProvider = { latestPrefs.stopAppRedirects },
            defaultTextZoomProvider = { latestPrefs.webTextZoomPercent },
            onRecordHistory = { title, url ->
                lifecycleScope.launch(Dispatchers.IO) {
                    app.database.historyDao().insert(HistoryEntity(title = title, url = url))
                }
            },
            onDownloadRequested = { url, ua, contentDisposition, mimeType, isIncognito ->
                ensureNotificationPermissionIfNeeded()
                val result = downloadController.enqueueDownload(
                    url = url,
                    userAgent = ua,
                    contentDisposition = contentDisposition,
                    mimeType = mimeType,
                    isIncognito = isIncognito
                )
                result.onSuccess { fileName ->
                    Toast.makeText(this, "Downloading $fileName", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(this, "Download failed to start", Toast.LENGTH_SHORT).show()
                }
            },
            onShowCustomVideoView = { view, callback ->
                fullscreenCustomViewCallback?.onCustomViewHidden()
                fullscreenVideoViewState.value = view
                fullscreenCustomViewCallback = callback
            },
            onHideCustomVideoView = {
                exitFullscreenVideo()
            },
            onLaunchManualFileChooser = { filePathCallback, params ->
                pendingFilePathCallback?.onReceiveValue(null)
                pendingFilePathCallback = filePathCallback
                try {
                    val intent = NavWebChromeClient.buildFileChooserIntent(params)
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    pendingFilePathCallback?.onReceiveValue(null)
                    pendingFilePathCallback = null
                    Toast.makeText(this, "No file picker found on device", Toast.LENGTH_SHORT).show()
                    false
                }
            },
            onPopupBlocked = { _, popupUrl ->
                runOnUiThread {
                    blockedPopupUrlState.value = popupUrl ?: "about:blank"
                }
            }
        )

        mcpSessionManager = McpSessionManager(
            context = this,
            scope = lifecycleScope,
            tabManager = tabManager,
            settings = app.settings,
            customBlockedDomainsProvider = { latestPrefs.customBlockedDomains }
        )

        // Offline O(1) AdBlock Engine + FilterListUpdater
        adBlockEngine = AdBlockEngine().apply {
            setGlobalEnabled(latestPrefs.adBlockEnabled)
            setPausedSites(latestPrefs.adBlockPausedSites)
            loadCustomCosmeticRulesJson(latestPrefs.customCosmeticRulesJson)
        }
        adBlockInterceptor = AdBlockInterceptor(
            context = this,
            engine = adBlockEngine,
            scope = lifecycleScope,
            activeTabIdProvider = { tabManager.state.value.activeTab?.id }
        )
        filterListUpdater = FilterListUpdater(this, adBlockEngine)

        // Built-in Userscript Engine + Mini Plugins (Hindi Translate, Reader Mode, TTS)
        userscriptEngine = UserscriptEngine(
            userscriptDao = app.database.userscriptDao(),
            scope = lifecycleScope,
            isSensitiveMcpStepActive = { mcpSessionManager.uiState.value.humanPause != null },
            isTabIncognito = { tabId ->
                tabManager.state.value.tabs.firstOrNull { it.id == tabId }?.isIncognito == true
            }
        )
        ttsReaderManager = TtsReaderManager(this)
        builtInPluginsController = BuiltInPluginsController(this, ttsReaderManager)

        // Zero-Token Recipes, Offline Sarkari Resizer, Free GitHub OTA & Low-RAM Hibernation
        recipeDomBridge = DomBridgeController(this)
        formRecipeRecorder = FormRecipeRecorder(recipeDomBridge, app.database.formRecipeDao())
        formRecipeRunner = FormRecipeRunner(recipeDomBridge, app.database.formRecipeDao())
        sarkariImageResizer = SarkariImageResizer(this)
        otaUpdateChecker = OtaUpdateChecker()
        apkInstallerHelper = ApkInstallerHelper(this)

        tabManager.hibernationManager.setMaxActiveLimit(latestPrefs.maxActiveWebViews)
        tabManager.setHibernationProtectionProviders(
            mcpTabProvider = {
                val ui = mcpSessionManager.uiState.value
                if (ui.isSessionActive) ui.authorizedTabId else null
            },
            backgroundAudioTabProvider = { null }
        )
        memoryPressureObserver = MemoryPressureObserver { targetKeepLive, reason ->
            runOnUiThread {
                tabManager.hibernateIdleTabs(overrideLimit = targetKeepLive, reason = reason)
            }
        }.also { registerComponentCallbacks(it) }

        // Plug lightweight interceptors & lifecycle observers cleanly (no video sniffer overhead!)
        tabManager.registerGlobalRequestInterceptor(adBlockInterceptor)
        tabManager.registerGlobalLifecycleObserver(adBlockInterceptor)
        tabManager.registerGlobalLifecycleObserver(userscriptEngine)
        tabManager.registerTabClosedListener { closedTabId ->
            adBlockInterceptor.onTabClosed(closedTabId)
        }

        handleExternalIntent(intent)

        setContent {
            val prefs by app.settings.preferencesFlow.collectAsState(initial = latestPrefs)
            val mcpUiState by mcpSessionManager.uiState.collectAsState()
            latestPrefs = prefs

            LaunchedEffect(
                mcpUiState.isSessionActive,
                prefs.keepScreenAwakeDuringAi,
                prefs.keepScreenAwakeManual
            ) {
                val shouldKeepAwake =
                    (mcpUiState.isSessionActive && prefs.keepScreenAwakeDuringAi) || prefs.keepScreenAwakeManual
                if (shouldKeepAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(
                prefs.adBlockEnabled,
                prefs.adBlockPausedSites,
                prefs.customCosmeticRulesJson,
                prefs.maxActiveWebViews
            ) {
                adBlockEngine.setGlobalEnabled(prefs.adBlockEnabled)
                adBlockEngine.setPausedSites(prefs.adBlockPausedSites)
                adBlockEngine.loadCustomCosmeticRulesJson(prefs.customCosmeticRulesJson)
                tabManager.hibernationManager.setMaxActiveLimit(prefs.maxActiveWebViews)
            }

            NavAiBrowserTheme(themeMode = prefs.themeMode) {
                BrowserScreen(
                    tabManager = tabManager,
                    mcpSessionManager = mcpSessionManager,
                    adBlockEngine = adBlockEngine,
                    filterListUpdater = filterListUpdater,
                    userscriptEngine = userscriptEngine,
                    builtInPluginsController = builtInPluginsController,
                    formRecipeRecorder = formRecipeRecorder,
                    formRecipeRunner = formRecipeRunner,
                    sarkariImageResizer = sarkariImageResizer,
                    otaUpdateChecker = otaUpdateChecker,
                    apkInstallerHelper = apkInstallerHelper,
                    database = app.database,
                    settings = app.settings,
                    prefs = prefs,
                    downloadController = downloadController,
                    fullscreenVideoView = fullscreenVideoViewState.value,
                    blockedPopupUrl = blockedPopupUrlState.value,
                    openAiAutomationFromIntent = widgetOpenAiAutomationState.value,
                    onConsumeAiAutomationIntent = { widgetOpenAiAutomationState.value = false },
                    onDismissBlockedPopup = { blockedPopupUrlState.value = null },
                    onRequestNotificationPermission = { ensureNotificationPermissionIfNeeded() },
                    onRequestBiometricAuth = { title, subtitle, onSuccess, onFailure ->
                        BiometricVaultGuard.authenticate(
                            activity = this@MainActivity,
                            title = title,
                            subtitle = subtitle,
                            onAuthenticated = onSuccess,
                            onError = onFailure
                        )
                    },
                    onApplySecureScreenFlag = { shouldBlock ->
                        PrivacyCleaner.applySecureScreenFlag(this@MainActivity, shouldBlock)
                    },
                    onExitFullscreenVideo = { exitFullscreenVideo() },
                    onExitApp = { finish() }
                )
            }
        }
    }

    private fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            NavAiSearchWidgetProvider.ACTION_NAVAI_SEARCH -> {
                tabManager.createNewTab(
                    url = BrandConfig.HOME_URI,
                    isIncognito = false,
                    isDesktopMode = latestPrefs.defaultDesktopMode
                )
                return
            }
            NavAiSearchWidgetProvider.ACTION_NAVAI_AI -> {
                widgetOpenAiAutomationState.value = true
                return
            }
            NavAiSearchWidgetProvider.ACTION_NAVAI_INCOGNITO -> {
                if (latestPrefs.privacyLockEnabled) {
                    BiometricVaultGuard.authenticate(
                        activity = this,
                        title = "Unlock Private Tabs",
                        subtitle = "Authenticate to open a Private Tab",
                        onAuthenticated = {
                            tabManager.createNewTab(
                                url = BrandConfig.HOME_URI,
                                isIncognito = true,
                                isDesktopMode = latestPrefs.defaultDesktopMode
                            )
                        },
                        onError = { err -> Toast.makeText(this, err, Toast.LENGTH_SHORT).show() }
                    )
                } else {
                    tabManager.createNewTab(
                        url = BrandConfig.HOME_URI,
                        isIncognito = true,
                        isDesktopMode = latestPrefs.defaultDesktopMode
                    )
                }
                return
            }
        }
        val externalUrl = intent.dataString ?: return
        if (externalUrl.startsWith("http://") || externalUrl.startsWith("https://")) {
            tabManager.createNewTab(
                url = externalUrl,
                isIncognito = false,
                isDesktopMode = latestPrefs.defaultDesktopMode
            )
        }
    }

    private fun exitFullscreenVideo() {
        fullscreenVideoViewState.value = null
        fullscreenCustomViewCallback?.onCustomViewHidden()
        fullscreenCustomViewCallback = null
    }

    override fun onDestroy() {
        pendingFilePathCallback?.onReceiveValue(null)
        pendingFilePathCallback = null
        if (latestPrefs.autoClearOnExitEnabled && ::tabManager.isInitialized) {
            val app = application as NavAiApplication
            runBlocking {
                PrivacyCleaner.clearSelectedData(
                    database = app.database,
                    activeWebViews = tabManager.getAllWebViews(),
                    selection = ClearDataSelection(
                        clearHistory = false,
                        clearCookies = true,
                        clearCache = true,
                        clearWebStorage = true,
                        clearFormCache = true
                    )
                )
            }
        }
        memoryPressureObserver?.let {
            runCatching { unregisterComponentCallbacks(it) }
            memoryPressureObserver = null
        }
        if (::ttsReaderManager.isInitialized) {
            ttsReaderManager.shutdown()
        }
        if (::mcpSessionManager.isInitialized) {
            mcpSessionManager.destroy()
        }
        if (::tabManager.isInitialized) {
            tabManager.destroyAll()
        }
        super.onDestroy()
    }
}
