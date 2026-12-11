package com.navai.browser.ui

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.navai.browser.ui.theme.NavBarDark
import com.navai.browser.ui.theme.NavBarLight
import com.navai.browser.ui.theme.NavIncognitoBg
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.navai.browser.adblock.AdBlockEngine
import com.navai.browser.adblock.FilterListUpdater
import com.navai.browser.core.BrandConfig
import com.navai.browser.core.BrowserPreferences
import com.navai.browser.core.BrowserSettings
import com.navai.browser.core.UrlUtils
import com.navai.browser.data.AppDatabase
import com.navai.browser.data.BookmarkEntity
import com.navai.browser.data.SavedPageEntity
import com.navai.browser.data.SpeedDialEntity
import com.navai.browser.downloads.DownloadController
import com.navai.browser.engine.OfflinePageSaver
import com.navai.browser.engine.TabManager
import com.navai.browser.mcp.McpSessionManager
import com.navai.browser.media.HlsAndVideoDownloader
import com.navai.browser.media.MediaSnifferInterceptor
import com.navai.browser.plugins.BuiltInPluginsController
import com.navai.browser.plugins.UserscriptEngine
import com.navai.browser.privacy.PrivacyCleaner
import com.navai.browser.recipes.FormRecipeRecorder
import com.navai.browser.recipes.FormRecipeRunner
import com.navai.browser.recipes.RecipePrivacyValidator
import com.navai.browser.recipes.RecipeSaveOutcome
import com.navai.browser.tools.SarkariImageResizer
import com.navai.browser.ui.mcp.HumanStepPauseDialog
import com.navai.browser.ui.mcp.McpConnectSheet
import com.navai.browser.ui.mcp.McpLiveOverlay
import com.navai.browser.ui.recipes.FormRecipesSheet
import com.navai.browser.ui.tools.PhotoResizerScreen
import com.navai.browser.ui.updater.UpdateAvailableDialog
import com.navai.browser.updater.ApkInstallOutcome
import com.navai.browser.updater.ApkInstallerHelper
import com.navai.browser.updater.GitHubReleaseInfo
import com.navai.browser.updater.OtaCheckOutcome
import com.navai.browser.updater.OtaUpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

private enum class ActiveScreen {
    BROWSER,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    PRIVACY_VAULT,
    PLUGINS_SCRIPTS,
    PHOTO_RESIZER,
    SETTINGS
}

@Composable
fun BrowserScreen(
    tabManager: TabManager,
    mcpSessionManager: McpSessionManager,
    adBlockEngine: AdBlockEngine,
    filterListUpdater: FilterListUpdater,
    mediaSnifferInterceptor: MediaSnifferInterceptor,
    hlsAndVideoDownloader: HlsAndVideoDownloader,
    userscriptEngine: UserscriptEngine,
    builtInPluginsController: BuiltInPluginsController,
    formRecipeRecorder: FormRecipeRecorder,
    formRecipeRunner: FormRecipeRunner,
    sarkariImageResizer: SarkariImageResizer,
    otaUpdateChecker: OtaUpdateChecker,
    apkInstallerHelper: ApkInstallerHelper,
    database: AppDatabase,
    settings: BrowserSettings,
    prefs: BrowserPreferences,
    downloadController: DownloadController,
    fullscreenVideoView: View?,
    blockedPopupUrl: String?,
    onDismissBlockedPopup: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onEnterPipMode: () -> Unit,
    onRequestBiometricAuth: (
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) -> Unit,
    onApplySecureScreenFlag: (Boolean) -> Unit,
    onExitFullscreenVideo: () -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val tabsState by tabManager.state.collectAsState()
    val activePageZoom by tabManager.activePageZoom.collectAsState()
    val pendingSslError by tabManager.pendingSslError.collectAsState()
    val mcpState by mcpSessionManager.uiState.collectAsState()
    val adBlockStats by adBlockEngine.stats.collectAsState()
    val mediaByTab by mediaSnifferInterceptor.mediaByTab.collectAsState()
    val userscripts by userscriptEngine.scripts.collectAsState()
    val pluginState by builtInPluginsController.state.collectAsState()
    val ttsState by builtInPluginsController.ttsReader.state.collectAsState()
    val hibernationStats by tabManager.hibernationManager.stats.collectAsState()

    val activeTab = tabsState.activeTab ?: return
    val activeTabBlockedCount = adBlockStats.blockedCountByTab[activeTab.id] ?: 0
    val activeTabDetectedMedia = mediaByTab[activeTab.id].orEmpty()

    // Ensure a stable zero-PII Universal MCP routing key exists on this device
    LaunchedEffect(prefs.mcpUniversalKey) {
        if (prefs.mcpUniversalKey.length < 32) {
            settings.ensureMcpUniversalKey()
        }
    }

    val speedDialItems by database.speedDialDao().observeAll().collectAsState(initial = emptyList())
    val publicBookmarks by database.bookmarkDao().observePublic().collectAsState(initial = emptyList())
    val privateBookmarks by database.bookmarkDao().observePrivate().collectAsState(initial = emptyList())
    val historyItems by database.historyDao().observeRecent().collectAsState(initial = emptyList())
    val publicDownloads by database.downloadDao().observePublic().collectAsState(initial = emptyList())
    val privateDownloads by database.downloadDao().observePrivate().collectAsState(initial = emptyList())
    val savedPages by database.savedPageDao().observeAll().collectAsState(initial = emptyList())
    val savedRecipes by database.formRecipeDao().observeAll().collectAsState(initial = emptyList())

    val matchingRecipes = remember(activeTab.url, savedRecipes) {
        if (UrlUtils.isHomeUrl(activeTab.url)) emptyList()
        else savedRecipes.filter { RecipePrivacyValidator.matchesUrl(activeTab.url, it.domain, it.pathPattern) }
    }

    val isCurrentBookmarked by remember(activeTab.url, publicBookmarks) {
        mutableStateOf(publicBookmarks.any { it.url == activeTab.url })
    }

    var currentScreen by remember { mutableStateOf(ActiveScreen.BROWSER) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showMcpSheet by remember { mutableStateOf(false) }
    var showShieldAndMediaSheet by remember { mutableStateOf(false) }
    var showFormRecipesSheet by remember { mutableStateOf(false) }

    // Phase 3 & 4 interactive states
    var isVaultUnlocked by remember { mutableStateOf(false) }
    var isRefreshingFilters by remember { mutableStateOf(false) }
    var isDownloadingMedia by remember { mutableStateOf(false) }
    var isRecipeBusy by remember { mutableStateOf(false) }
    var isCheckingOta by remember { mutableStateOf(false) }
    var availableOtaRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var otaDownloadProgress by remember { mutableStateOf<Int?>(null) }

    // Silent 24h OTA Update Check (gracefully ignores offline mode)
    LaunchedEffect(prefs.otaAutoCheckEnabled) {
        if (prefs.otaAutoCheckEnabled &&
            otaUpdateChecker.shouldRunSilentAutoCheck(prefs.lastOtaCheckMillis)
        ) {
            settings.setLastOtaCheckMillis(System.currentTimeMillis())
            when (val outcome = otaUpdateChecker.checkForUpdate()) {
                is OtaCheckOutcome.UpdateAvailable -> availableOtaRelease = outcome.release
                else -> Unit
            }
        }
    }

    // Find in Page state
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findActiveIndex by remember { mutableIntStateOf(0) }
    var findTotalMatches by remember { mutableIntStateOf(0) }

    // Apply Android FLAG_SECURE whenever viewing Private Tabs or Privacy Vault
    LaunchedEffect(activeTab.isIncognito, currentScreen, prefs.blockScreenshotsInPrivateTabs) {
        val shouldBlock = prefs.blockScreenshotsInPrivateTabs &&
            (activeTab.isIncognito || currentScreen == ActiveScreen.PRIVACY_VAULT)
        onApplySecureScreenFlag(shouldBlock)
    }

    LaunchedEffect(activeTab.id, activeTab.url, activeTab.isIncognito) {
        mcpSessionManager.onActiveTabObserved(activeTab)
        builtInPluginsController.resetPerPageFlags()
    }

    LaunchedEffect(activeTab.id, UrlUtils.isHomeUrl(activeTab.url)) {
        if (showFindBar) {
            showFindBar = false
            findQuery = ""
            findActiveIndex = 0
            findTotalMatches = 0
            tabManager.getActiveWebView()?.clearMatches()
        }
    }

    // Double-back-to-exit guard
    var lastBackPressTime by remember { mutableLongStateOf(0L) }

    BackHandler {
        when {
            fullscreenVideoView != null -> onExitFullscreenVideo()
            showFindBar -> {
                showFindBar = false
                findQuery = ""
                tabManager.getActiveWebView()?.clearMatches()
            }
            showMcpSheet -> showMcpSheet = false
            availableOtaRelease != null -> availableOtaRelease = null
            showFormRecipesSheet -> showFormRecipesSheet = false
            showShieldAndMediaSheet -> showShieldAndMediaSheet = false
            showMenuSheet -> showMenuSheet = false
            showTabSwitcher -> showTabSwitcher = false
            currentScreen != ActiveScreen.BROWSER -> currentScreen = ActiveScreen.BROWSER
            tabManager.goBackInActiveTab() -> Unit
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTime < 2000L) {
                    onExitApp()
                } else {
                    lastBackPressTime = now
                    Toast.makeText(context, "Press back again to exit ${BrandConfig.APP_NAME}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Fullscreen HTML5 Video takes complete viewport
    if (fullscreenVideoView != null) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    (fullscreenVideoView.parent as? ViewGroup)?.removeView(fullscreenVideoView)
                    addView(
                        fullscreenVideoView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        )
        return
    }

    when (currentScreen) {
        ActiveScreen.BOOKMARKS -> {
            BookmarksScreen(
                bookmarks = publicBookmarks,
                onOpenUrl = { url ->
                    tabManager.loadUrlInTab(activeTab.id, url)
                    currentScreen = ActiveScreen.BROWSER
                },
                onUpdateBookmark = { bm ->
                    scope.launch(Dispatchers.IO) { database.bookmarkDao().update(bm) }
                },
                onDeleteBookmark = { bm ->
                    scope.launch(Dispatchers.IO) { database.bookmarkDao().delete(bm) }
                },
                onBack = { currentScreen = ActiveScreen.BROWSER }
            )
            return
        }

        ActiveScreen.HISTORY -> {
            HistoryScreen(
                historyItems = historyItems,
                onOpenUrl = { url ->
                    tabManager.loadUrlInTab(activeTab.id, url)
                    currentScreen = ActiveScreen.BROWSER
                },
                onDeleteItem = { item ->
                    scope.launch(Dispatchers.IO) { database.historyDao().delete(item) }
                },
                onClearAllBrowsingData = {
                    scope.launch(Dispatchers.IO) { database.historyDao().clearAll() }
                    tabManager.clearAllBrowsingCacheAndCookies()
                    Toast.makeText(context, "History, cache & cookies cleared", Toast.LENGTH_SHORT).show()
                },
                onBack = { currentScreen = ActiveScreen.BROWSER }
            )
            return
        }

        ActiveScreen.DOWNLOADS -> {
            DownloadsScreen(
                downloads = publicDownloads,
                savedPages = savedPages,
                onOpenDownload = { item ->
                    if (!downloadController.openDownloadedFile(item)) {
                        Toast.makeText(context, "File not found on device storage", Toast.LENGTH_SHORT).show()
                    }
                },
                onShareDownload = { item ->
                    if (!downloadController.shareDownloadedFile(item)) {
                        Toast.makeText(context, "Unable to share file", Toast.LENGTH_SHORT).show()
                    }
                },
                onDeleteDownload = { item -> downloadController.deleteDownloadedFile(item) },
                onOpenSavedPage = { saved ->
                    val file = File(saved.archiveFilePath)
                    if (file.exists()) {
                        tabManager.loadUrlInTab(activeTab.id, "file://${file.absolutePath}")
                        currentScreen = ActiveScreen.BROWSER
                    } else {
                        Toast.makeText(context, "Offline file missing", Toast.LENGTH_SHORT).show()
                    }
                },
                onDeleteSavedPage = { saved ->
                    scope.launch(Dispatchers.IO) {
                        runCatching { File(saved.archiveFilePath).delete() }
                        database.savedPageDao().delete(saved)
                    }
                },
                onBack = { currentScreen = ActiveScreen.BROWSER }
            )
            return
        }

        ActiveScreen.PRIVACY_VAULT -> {
            PrivacyVaultScreen(
                prefs = prefs,
                isVaultUnlocked = isVaultUnlocked,
                privateBookmarks = privateBookmarks,
                privateMediaDownloads = privateDownloads,
                onRequestBiometricUnlock = {
                    onRequestBiometricAuth(
                        "Unlock NavAI Privacy Vault",
                        "Authenticate with Fingerprint, Face, or Device PIN",
                        { isVaultUnlocked = true },
                        { err -> Toast.makeText(context, err, Toast.LENGTH_SHORT).show() }
                    )
                },
                onTogglePrivacyLock = { enabled ->
                    scope.launch { settings.setPrivacyLockEnabled(enabled) }
                    if (!enabled) isVaultUnlocked = false
                },
                onToggleBlockScreenshots = { enabled ->
                    scope.launch { settings.setBlockScreenshotsInPrivateTabs(enabled) }
                },
                onToggleAutoClearOnExit = { enabled ->
                    scope.launch { settings.setAutoClearOnExitEnabled(enabled) }
                },
                onOpenBookmark = { url ->
                    tabManager.createNewTab(
                        url = url,
                        isIncognito = true,
                        isDesktopMode = prefs.defaultDesktopMode
                    )
                    currentScreen = ActiveScreen.BROWSER
                },
                onDeletePrivateBookmark = { bm ->
                    scope.launch(Dispatchers.IO) { database.bookmarkDao().delete(bm) }
                },
                onOpenPrivateMedia = { item ->
                    if (!downloadController.openDownloadedFile(item)) {
                        Toast.makeText(context, "Private media file not found", Toast.LENGTH_SHORT).show()
                    }
                },
                onDeletePrivateMedia = { item -> downloadController.deleteDownloadedFile(item) },
                onRunPanicClear = { selection ->
                    scope.launch {
                        PrivacyCleaner.clearSelectedData(
                            database = database,
                            activeWebViews = tabManager.getAllWebViews(),
                            selection = selection
                        )
                        Toast.makeText(context, "Selected browsing data wiped cleanly", Toast.LENGTH_SHORT).show()
                    }
                },
                onBack = {
                    isVaultUnlocked = false
                    currentScreen = ActiveScreen.BROWSER
                }
            )
            return
        }

        ActiveScreen.PLUGINS_SCRIPTS -> {
            val isOnWeb = !UrlUtils.isHomeUrl(activeTab.url)
            PluginsAndScriptsScreen(
                isOnWebPage = isOnWeb,
                pluginState = pluginState,
                ttsState = ttsState,
                userscripts = userscripts,
                onToggleReaderMode = {
                    builtInPluginsController.toggleReaderMode(tabManager.getActiveWebView())
                    currentScreen = ActiveScreen.BROWSER
                },
                onReaderThemeChange = { theme ->
                    builtInPluginsController.updateReaderTheme(tabManager.getActiveWebView(), theme)
                },
                onReaderFontSizeChange = { size ->
                    builtInPluginsController.updateReaderFontSize(tabManager.getActiveWebView(), size)
                },
                onTranslatePage = { lang ->
                    builtInPluginsController.translatePage(tabManager.getActiveWebView(), lang)
                    Toast.makeText(
                        context,
                        if (lang == "hi") "Page translating to Hindi…" else "Page translating to English…",
                        Toast.LENGTH_SHORT
                    ).show()
                    currentScreen = ActiveScreen.BROWSER
                },
                onRestoreOriginalText = {
                    builtInPluginsController.restoreOriginalPageText(tabManager.getActiveWebView())
                    currentScreen = ActiveScreen.BROWSER
                },
                onStartTts = { langTag ->
                    builtInPluginsController.startTtsForCurrentPage(tabManager.getActiveWebView(), langTag)
                },
                onPauseTts = { builtInPluginsController.ttsReader.pause() },
                onResumeTts = { builtInPluginsController.ttsReader.resume() },
                onStopTts = { builtInPluginsController.ttsReader.stop() },
                onTtsRateChange = { rate -> builtInPluginsController.ttsReader.setSpeechRate(rate) },
                onToggleAutoScroll = {
                    builtInPluginsController.toggleAutoScroll(tabManager.getActiveWebView())
                    currentScreen = ActiveScreen.BROWSER
                },
                onAutoScrollSpeedChange = { speed ->
                    builtInPluginsController.setAutoScrollSpeed(tabManager.getActiveWebView(), speed)
                },
                onToggleUserscript = { script, enabled ->
                    scope.launch(Dispatchers.IO) { userscriptEngine.toggleScript(script, enabled) }
                },
                onSaveUserscript = { rawSource ->
                    scope.launch(Dispatchers.IO) {
                        userscriptEngine.saveFromRawSource(rawSource)
                    }
                    Toast.makeText(context, "Userscript saved!", Toast.LENGTH_SHORT).show()
                },
                onDeleteUserscript = { script ->
                    scope.launch(Dispatchers.IO) { userscriptEngine.deleteScript(script) }
                },
                onBack = { currentScreen = ActiveScreen.BROWSER }
            )
            return
        }

        ActiveScreen.PHOTO_RESIZER -> {
            PhotoResizerScreen(
                resizer = sarkariImageResizer,
                onBack = { currentScreen = ActiveScreen.BROWSER }
            )
            return
        }

        ActiveScreen.SETTINGS -> {
            SettingsScreen(
                prefs = prefs,
                onThemeModeChange = { mode -> scope.launch { settings.setThemeMode(mode) } },
                onForceDarkChange = { enabled ->
                    scope.launch { settings.setForceDarkWebPages(enabled) }
                    tabManager.applyForceDarkToAllWebViews(enabled)
                },
                onSearchEngineChange = { engine -> scope.launch { settings.setSearchEngine(engine) } },
                onAddressBarPositionChange = { atBottom -> scope.launch { settings.setAddressBarAtBottom(atBottom) } },
                onPullToRefreshChange = { enabled -> scope.launch { settings.setPullToRefreshEnabled(enabled) } },
                onDefaultDesktopChange = { enabled -> scope.launch { settings.setDefaultDesktopMode(enabled) } },
                onSaveHistoryChange = { enabled -> scope.launch { settings.setSaveHistoryEnabled(enabled) } },
                onAdBlockChange = { enabled -> scope.launch { settings.setAdBlockEnabled(enabled) } },
                onBackgroundAudioChange = { enabled -> scope.launch { settings.setBackgroundVideoAudioEnabled(enabled) } },
                onPrivacyLockChange = { enabled -> scope.launch { settings.setPrivacyLockEnabled(enabled) } },
                onBlockScreenshotsChange = { enabled -> scope.launch { settings.setBlockScreenshotsInPrivateTabs(enabled) } },
                onAutoClearOnExitChange = { enabled -> scope.launch { settings.setAutoClearOnExitEnabled(enabled) } },
                onOtaAutoCheckChange = { enabled -> scope.launch { settings.setOtaAutoCheckEnabled(enabled) } },
                onMaxActiveWebViewsChange = { limit ->
                    scope.launch { settings.setMaxActiveWebViews(limit) }
                    tabManager.hibernationManager.setMaxActiveLimit(limit)
                    tabManager.hibernateIdleTabs(overrideLimit = limit, reason = "User updated active tab RAM limit")
                },
                isCheckingForUpdate = isCheckingOta,
                hibernatedTabsCount = hibernationStats.hibernatedCount,
                onCheckForUpdatesNow = {
                    if (!isCheckingOta) {
                        isCheckingOta = true
                        scope.launch {
                            settings.setLastOtaCheckMillis(System.currentTimeMillis())
                            val outcome = otaUpdateChecker.checkForUpdate()
                            isCheckingOta = false
                            when (outcome) {
                                is OtaCheckOutcome.UpdateAvailable -> availableOtaRelease = outcome.release
                                is OtaCheckOutcome.UpToDate -> Toast.makeText(
                                    context,
                                    "NavAI Browser v${outcome.currentVersion} is already up to date!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                is OtaCheckOutcome.NotConfigured -> Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
                                is OtaCheckOutcome.OfflineOrError -> Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                onShareApp = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "${BrandConfig.APP_NAME} v${BrandConfig.VERSION_NAME} — Free Zero-PII AI Browser for Indian Portals"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share ${BrandConfig.APP_NAME}"))
                },
                onClearAllBrowsingData = {
                    scope.launch(Dispatchers.IO) { database.historyDao().clearAll() }
                    tabManager.clearAllBrowsingCacheAndCookies()
                    Toast.makeText(context, "All browsing data cleared", Toast.LENGTH_SHORT).show()
                },
                onBack = { currentScreen = ActiveScreen.BROWSER }
            )
            return
        }

        ActiveScreen.BROWSER -> Unit
    }

    val addressBarSlot: @Composable () -> Unit = {
        BottomAddressBar(
            tab = activeTab,
            tabCount = tabsState.tabs.size,
            atBottom = prefs.addressBarAtBottom,
            mcpActive = mcpState.isSessionActive,
            adBlockEnabled = adBlockStats.globalEnabled,
            shieldBlockedCount = activeTabBlockedCount,
            detectedMediaCount = activeTabDetectedMedia.size,
            onSubmitInput = { input ->
                tabManager.loadInputInActiveTab(input, prefs.searchEngine)
            },
            onReloadOrStop = { tabManager.reloadOrStopActiveTab() },
            onOpenTabSwitcher = { showTabSwitcher = true },
            onOpenMenu = { showMenuSheet = true },
            onOpenMcpStatus = { showMcpSheet = true },
            onOpenShieldAndMedia = { showShieldAndMediaSheet = true },
            onShareCurrentUrl = { urlToShare ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, urlToShare)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share link"))
            },
            onGoHome = { tabManager.loadUrlInTab(activeTab.id, BrandConfig.HOME_URI) }
        )
    }

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val statusBarFillColor = when {
        activeTab.isIncognito -> NavIncognitoBg
        isDarkTheme -> NavBarDark
        else -> NavBarLight
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        if (prefs.addressBarAtBottom) {
            // Seamless cyan-sky-blue status bar strip (never black!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(statusBarFillColor)
                    .windowInsetsTopHeight(WindowInsets.statusBars)
            )
        } else {
            addressBarSlot()
        }

        if (showFindBar) {
            FindInPageBar(
                query = findQuery,
                activeMatchIndex = findActiveIndex,
                totalMatches = findTotalMatches,
                onQueryChange = { q ->
                    findQuery = q
                    val wv = tabManager.getActiveWebView()
                    if (wv != null) {
                        wv.setFindListener { activeOrdinal, numberOfMatches, _ ->
                            findActiveIndex = activeOrdinal
                            findTotalMatches = numberOfMatches
                        }
                        if (q.isBlank()) {
                            wv.clearMatches()
                            findActiveIndex = 0
                            findTotalMatches = 0
                        } else {
                            wv.findAllAsync(q)
                        }
                    }
                },
                onFindPrevious = { tabManager.getActiveWebView()?.findNext(false) },
                onFindNext = { tabManager.getActiveWebView()?.findNext(true) },
                onClose = {
                    showFindBar = false
                    findQuery = ""
                    findActiveIndex = 0
                    findTotalMatches = 0
                    tabManager.getActiveWebView()?.clearMatches()
                },
                modifier = Modifier
            )
        }

        // Main Browser Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (UrlUtils.isHomeUrl(activeTab.url)) {
                SpeedDialHome(
                    isIncognito = activeTab.isIncognito,
                    searchEngine = prefs.searchEngine,
                    shortcuts = speedDialItems,
                    onNavigate = { input ->
                        tabManager.loadInputInActiveTab(input, prefs.searchEngine)
                    },
                    onAddShortcut = { title, url ->
                        scope.launch(Dispatchers.IO) {
                            val normalized = UrlUtils.normalizeInputToUrl(url, prefs.searchEngine)
                            database.speedDialDao().upsert(
                                SpeedDialEntity(
                                    title = title,
                                    url = normalized,
                                    shortCode = title.take(2).uppercase(),
                                    accentHex = 0xFF0E7490,
                                    position = speedDialItems.size
                                )
                            )
                        }
                    },
                    onUpdateShortcut = { updated ->
                        scope.launch(Dispatchers.IO) { database.speedDialDao().update(updated) }
                    },
                    onDeleteShortcut = { item ->
                        scope.launch(Dispatchers.IO) { database.speedDialDao().delete(item) }
                    }
                )
            } else {
                val activeWebView = remember(activeTab.id, hibernationStats.liveWebViewCount) {
                    tabManager.getOrCreateWebView(activeTab)
                }

                DisposableEffect(activeTab.id) {
                    onDispose {
                        (activeWebView.parent as? ViewGroup)?.removeView(activeWebView)
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        SwipeRefreshLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            isEnabled = prefs.pullToRefreshEnabled
                            setOnRefreshListener {
                                activeWebView.reload()
                                isRefreshing = false
                            }
                            setOnChildScrollUpCallback { _, _ ->
                                activeWebView.scrollY > 0
                            }
                            (activeWebView.parent as? ViewGroup)?.removeView(activeWebView)
                            addView(activeWebView)
                        }
                    },
                    update = { swipeLayout ->
                        swipeLayout.isEnabled = prefs.pullToRefreshEnabled
                        swipeLayout.isRefreshing = false
                        swipeLayout.setOnRefreshListener {
                            activeWebView.reload()
                            swipeLayout.isRefreshing = false
                        }
                        swipeLayout.setOnChildScrollUpCallback { _, _ ->
                            activeWebView.scrollY > 0
                        }
                        if (swipeLayout.childCount == 0 || swipeLayout.getChildAt(0) !== activeWebView) {
                            swipeLayout.removeAllViews()
                            (activeWebView.parent as? ViewGroup)?.removeView(activeWebView)
                            swipeLayout.addView(activeWebView)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Phase 4A: Subtle non-intrusive "Saved Recipe Found (0 AI Tokens)" chip when URL matches
            if (matchingRecipes.isNotEmpty() && !UrlUtils.isHomeUrl(activeTab.url)) {
                FilledTonalButton(
                    onClick = { showFormRecipesSheet = true },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFF047857).copy(alpha = 0.94f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 10.dp, start = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Saved Recipe Found (0 AI Tokens)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Phase 3B: Compact non-intrusive "Video Found" trigger ONLY when downloadable media is detected
            if (activeTabDetectedMedia.isNotEmpty() && !UrlUtils.isHomeUrl(activeTab.url)) {
                FilledTonalButton(
                    onClick = { showShieldAndMediaSheet = true },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFF0F172A).copy(alpha = 0.92f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircle,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Video Found (${activeTabDetectedMedia.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Phase 3A: Aggressive Popup Blocked Banner with Allow Once
            if (blockedPopupUrl != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Popup blocked",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (blockedPopupUrl.startsWith("http")) {
                            TextButton(
                                onClick = {
                                    tabManager.createNewTab(
                                        url = blockedPopupUrl,
                                        isIncognito = activeTab.isIncognito,
                                        isDesktopMode = prefs.defaultDesktopMode
                                    )
                                    onDismissBlockedPopup()
                                }
                            ) {
                                Text("Allow Once", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(onClick = onDismissBlockedPopup) {
                            Text("Dismiss", color = Color(0xFFCBD5E1))
                        }
                    }
                }
            }

            // Phase 2: Non-blocking Human-in-the-Loop Pause Card OR Live MCP Overlay
            val activePause = mcpState.humanPause
            if (activePause != null) {
                HumanStepPauseDialog(
                    pauseRequest = activePause,
                    onResumeAi = { mcpSessionManager.resumeAfterHumanStep() },
                    onEmergencyStop = { mcpSessionManager.emergencyStop() },
                    onOpenPhotoResizer = { currentScreen = ActiveScreen.PHOTO_RESIZER },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else if (mcpState.isSessionActive) {
                McpLiveOverlay(
                    uiState = mcpState,
                    onOpenSheet = { showMcpSheet = true },
                    onEmergencyStop = { mcpSessionManager.emergencyStop() },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        if (prefs.addressBarAtBottom) {
            addressBarSlot()
        }
    }

    if (showTabSwitcher) {
        TabSwitcherSheet(
            tabsState = tabsState,
            onSelectTab = { id -> tabManager.selectTab(id) },
            onCloseTab = { id -> tabManager.closeTab(id) },
            onNewTab = { incognito ->
                if (incognito && prefs.privacyLockEnabled && !isVaultUnlocked) {
                    onRequestBiometricAuth(
                        "Unlock Private Tabs",
                        "Authenticate to open a Private Tab",
                        {
                            isVaultUnlocked = true
                            tabManager.createNewTab(
                                url = BrandConfig.HOME_URI,
                                isIncognito = true,
                                isDesktopMode = prefs.defaultDesktopMode
                            )
                        },
                        { err -> Toast.makeText(context, err, Toast.LENGTH_SHORT).show() }
                    )
                } else {
                    tabManager.createNewTab(
                        url = BrandConfig.HOME_URI,
                        isIncognito = incognito,
                        isDesktopMode = prefs.defaultDesktopMode
                    )
                }
            },
            onCloseAll = { incognitoOnly -> tabManager.closeAllTabs(incognitoOnly) },
            onDismiss = { showTabSwitcher = false }
        )
    }

    if (showShieldAndMediaSheet) {
        ShieldAndMediaSheet(
            currentUrl = activeTab.url,
            tabBlockedCount = activeTabBlockedCount,
            adBlockStats = adBlockStats,
            detectedMedia = activeTabDetectedMedia,
            isRefreshingFilters = isRefreshingFilters,
            isDownloadingMedia = isDownloadingMedia,
            onToggleGlobalAdBlock = { enabled ->
                scope.launch { settings.setAdBlockEnabled(enabled) }
                tabManager.getActiveWebView()?.reload()
            },
            onToggleSitePause = {
                val updatedSet = adBlockEngine.toggleSitePaused(activeTab.url)
                scope.launch { settings.setAdBlockPausedSites(updatedSet) }
                tabManager.getActiveWebView()?.reload()
            },
            onRefreshFilterList = {
                if (!isRefreshingFilters) {
                    isRefreshingFilters = true
                    scope.launch {
                        val res = filterListUpdater.refreshFreeFilterList()
                        isRefreshingFilters = false
                        res.onSuccess { count ->
                            Toast.makeText(context, "Filter list updated ($count offline hosts)", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Offline — using bundled filter list", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onDownloadMedia = { media, savePrivate ->
                if (!isDownloadingMedia) {
                    isDownloadingMedia = true
                    val ua = tabManager.getActiveWebView()?.settings?.userAgentString
                        ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/128.0 Mobile Safari/537.36"
                    scope.launch {
                        val outcome = hlsAndVideoDownloader.downloadMedia(
                            media = media,
                            userAgent = ua,
                            saveToPrivateVault = savePrivate
                        )
                        isDownloadingMedia = false
                        Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
                    }
                }
            },
            onEnterPipMode = {
                showShieldAndMediaSheet = false
                onEnterPipMode()
            },
            onDismiss = { showShieldAndMediaSheet = false }
        )
    }

    if (showMenuSheet) {
        BrowserMenuSheet(
            tab = activeTab,
            isBookmarked = isCurrentBookmarked,
            forceDarkEnabled = prefs.forceDarkWebPages,
            pageZoomPercent = activePageZoom,
            detectedMediaCount = activeTabDetectedMedia.size,
            onDismiss = { showMenuSheet = false },
            onGoBack = { tabManager.goBackInActiveTab() },
            onGoForward = { tabManager.goForwardInActiveTab() },
            onReload = { tabManager.reloadOrStopActiveTab() },
            onToggleBookmark = {
                scope.launch(Dispatchers.IO) {
                    val existing = database.bookmarkDao().findByUrl(activeTab.url)
                    if (existing != null && !existing.isPrivate) {
                        database.bookmarkDao().delete(existing)
                    } else {
                        database.bookmarkDao().upsert(
                            BookmarkEntity(
                                title = activeTab.title.ifBlank { UrlUtils.extractDisplayHost(activeTab.url) },
                                url = activeTab.url,
                                isPrivate = false
                            )
                        )
                    }
                }
                Toast.makeText(
                    context,
                    if (isCurrentBookmarked) "Bookmark removed" else "Bookmarked",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onSavePrivateBookmark = {
                scope.launch(Dispatchers.IO) {
                    database.bookmarkDao().upsert(
                        BookmarkEntity(
                            title = activeTab.title.ifBlank { UrlUtils.extractDisplayHost(activeTab.url) },
                            url = activeTab.url,
                            isPrivate = true
                        )
                    )
                }
                Toast.makeText(context, "Saved to Private Vault Bookmarks", Toast.LENGTH_SHORT).show()
            },
            onNewTab = {
                tabManager.createNewTab(
                    url = BrandConfig.HOME_URI,
                    isIncognito = false,
                    isDesktopMode = prefs.defaultDesktopMode
                )
            },
            onNewIncognitoTab = {
                if (prefs.privacyLockEnabled && !isVaultUnlocked) {
                    onRequestBiometricAuth(
                        "Unlock Private Tabs",
                        "Authenticate to open a Private Tab",
                        {
                            isVaultUnlocked = true
                            tabManager.createNewTab(
                                url = BrandConfig.HOME_URI,
                                isIncognito = true,
                                isDesktopMode = prefs.defaultDesktopMode
                            )
                        },
                        { err -> Toast.makeText(context, err, Toast.LENGTH_SHORT).show() }
                    )
                } else {
                    tabManager.createNewTab(
                        url = BrandConfig.HOME_URI,
                        isIncognito = true,
                        isDesktopMode = prefs.defaultDesktopMode
                    )
                }
            },
            onToggleDesktopSite = { tabManager.toggleDesktopModeForActiveTab() },
            onToggleForceDark = { enabled ->
                scope.launch { settings.setForceDarkWebPages(enabled) }
                tabManager.applyForceDarkToAllWebViews(enabled)
            },
            onTranslateHindi = {
                builtInPluginsController.translatePage(tabManager.getActiveWebView(), "hi")
                Toast.makeText(context, "Translating page to Hindi…", Toast.LENGTH_SHORT).show()
            },
            onToggleReaderMode = {
                builtInPluginsController.toggleReaderMode(tabManager.getActiveWebView())
            },
            onPageZoomChange = { pct ->
                tabManager.setPageZoomForActiveTab(pct)
            },
            onShareCurrentUrl = {
                if (!UrlUtils.isHomeUrl(activeTab.url)) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, activeTab.url)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share link"))
                }
            },
            onFindInPage = { showFindBar = true },
            onSaveOfflineMhtml = {
                val wv = tabManager.getActiveWebView()
                if (wv != null) {
                    OfflinePageSaver.saveAsMhtml(context, wv, activeTab.title) { savedPath ->
                        if (savedPath != null) {
                            scope.launch(Dispatchers.IO) {
                                database.savedPageDao().insert(
                                    SavedPageEntity(
                                        title = activeTab.title.ifBlank { UrlUtils.extractDisplayHost(activeTab.url) },
                                        sourceUrl = activeTab.url,
                                        archiveFilePath = savedPath
                                    )
                                )
                            }
                            Toast.makeText(context, "Page saved offline (MHTML)", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Could not save offline page", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            onExportPdf = {
                val wv = tabManager.getActiveWebView()
                if (wv != null) {
                    val ok = OfflinePageSaver.exportToPdf(context, wv, activeTab.title)
                    if (!ok) {
                        Toast.makeText(context, "Unable to open Print/PDF service", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenBookmarks = { currentScreen = ActiveScreen.BOOKMARKS },
            onOpenHistory = { currentScreen = ActiveScreen.HISTORY },
            onOpenDownloads = { currentScreen = ActiveScreen.DOWNLOADS },
            onOpenShieldAndMedia = { showShieldAndMediaSheet = true },
            onOpenFormRecipes = { showFormRecipesSheet = true },
            onOpenPhotoResizer = { currentScreen = ActiveScreen.PHOTO_RESIZER },
            onOpenPrivacyVault = { currentScreen = ActiveScreen.PRIVACY_VAULT },
            onOpenSettings = { currentScreen = ActiveScreen.SETTINGS }
        )
    }

    if (showFormRecipesSheet) {
        FormRecipesSheet(
            currentUrl = activeTab.url,
            recipes = savedRecipes,
            matchingRecipes = matchingRecipes,
            isBusy = isRecipeBusy,
            onSaveCurrentStructure = { customName ->
                val wv = tabManager.getActiveWebView()
                if (wv == null) {
                    Toast.makeText(context, "Open a website form first", Toast.LENGTH_SHORT).show()
                } else {
                    isRecipeBusy = true
                    scope.launch {
                        val outcome = formRecipeRecorder.recordFromCurrentPage(wv, activeTab.url, customName)
                        isRecipeBusy = false
                        when (outcome) {
                            is RecipeSaveOutcome.Saved -> Toast.makeText(
                                context,
                                "Saved structure (${outcome.fieldCount} fields, 0 PII): ${outcome.entity.recipeName}",
                                Toast.LENGTH_LONG
                            ).show()
                            is RecipeSaveOutcome.Failed -> Toast.makeText(
                                context,
                                outcome.reason,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            },
            onRunRecipe = { recipe, ramMap ->
                val wv = tabManager.getActiveWebView()
                if (wv == null) {
                    RecipePrivacyValidator.wipeTransientRamMap(ramMap)
                    Toast.makeText(context, "Open the matching form page first", Toast.LENGTH_SHORT).show()
                } else {
                    isRecipeBusy = true
                    scope.launch {
                        val result = formRecipeRunner.runRecipe(
                            recipe = recipe,
                            transientValues = ramMap,
                            webView = wv,
                            currentUrl = activeTab.url,
                            isIncognito = activeTab.isIncognito,
                            customBlockedDomains = prefs.customBlockedDomains
                        )
                        isRecipeBusy = false
                        showFormRecipesSheet = false
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDeleteRecipe = { recipe ->
                scope.launch(Dispatchers.IO) { database.formRecipeDao().delete(recipe) }
                Toast.makeText(context, "Deleted recipe ${recipe.recipeName}", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showFormRecipesSheet = false }
        )
    }

    val otaRelease = availableOtaRelease
    if (otaRelease != null) {
        UpdateAvailableDialog(
            release = otaRelease,
            downloadProgress = otaDownloadProgress,
            onDownloadAndInstall = {
                otaDownloadProgress = 0
                scope.launch {
                    val downloadRes = apkInstallerHelper.downloadReleaseApk(otaRelease) { pct ->
                        otaDownloadProgress = pct
                    }
                    otaDownloadProgress = null
                    downloadRes.onSuccess { apkFile ->
                        when (val installRes = apkInstallerHelper.launchSystemInstaller(apkFile)) {
                            is ApkInstallOutcome.ReadyToInstall -> {
                                availableOtaRelease = null
                            }
                            is ApkInstallOutcome.NeedsInstallPermission -> {
                                Toast.makeText(
                                    context,
                                    "Please enable 'Allow from this source' once to install update",
                                    Toast.LENGTH_LONG
                                ).show()
                                context.startActivity(installRes.settingsIntent)
                            }
                            is ApkInstallOutcome.Failed -> {
                                Toast.makeText(context, installRes.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "APK download failed", Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { availableOtaRelease = null }
        )
    }

    val sslErr = pendingSslError
    if (sslErr != null) {
        AlertDialog(
            onDismissRequest = { tabManager.resolvePendingSslError(proceed = false) },
            title = { Text("Connection Security Warning") },
            text = {
                Text(
                    "The SSL certificate for ${sslErr.host} could not be verified automatically. " +
                        "Some Indian state portals (.gov.in / .nic.in) use legacy certificates. " +
                        "Proceed only if you trust this website."
                )
            },
            confirmButton = {
                TextButton(onClick = { tabManager.resolvePendingSslError(proceed = false) }) {
                    Text("Go Back (Safe)", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { tabManager.resolvePendingSslError(proceed = true) }) {
                    Text("Proceed Anyway", color = Color(0xFFDC2626))
                }
            }
        )
    }

    if (showMcpSheet) {
        McpConnectSheet(
            uiState = mcpState,
            savedRelayUrl = prefs.mcpRelayUrl,
            universalDeviceKey = prefs.mcpUniversalKey,
            customBlockedDomains = prefs.customBlockedDomains,
            onSaveRelayUrl = { url -> scope.launch { settings.setMcpRelayUrl(url) } },
            onConnectRelay = { url ->
                scope.launch {
                    val deviceKey = settings.ensureMcpUniversalKey()
                    onRequestNotificationPermission()
                    mcpSessionManager.connectLiveRelay(url, deviceKey)
                }
            },
            onRegenerateUniversalKey = {
                scope.launch {
                    mcpSessionManager.emergencyStop()
                    settings.regenerateMcpUniversalKey()
                    Toast.makeText(
                        context,
                        "Universal MCP Key reset! Old link permanently revoked.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onEmergencyStop = { mcpSessionManager.emergencyStop() },
            onCopyFormPrompt = {
                scope.launch {
                    val result = mcpSessionManager.buildZeroMcpPromptForActiveTab()
                    result.onSuccess { promptText ->
                        clipboard.setText(AnnotatedString(promptText))
                        Toast.makeText(
                            context,
                            "Form Prompt copied! Paste into Claude, ChatGPT, Gemini or Sarvam.",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.message ?: "Unable to read form",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            onRunZeroMcpJson = { rawJson ->
                mcpSessionManager.runZeroMcpActionPlan(rawJson)
            },
            onUpdateCustomBlockedDomains = { updated ->
                scope.launch { settings.setCustomBlockedDomains(updated) }
            },
            onDismiss = { showMcpSheet = false }
        )
    }
}
