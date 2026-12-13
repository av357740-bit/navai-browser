package com.navai.browser.ui

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.navai.browser.mcp.McpConnectionState
import com.navai.browser.mcp.McpSessionManager
import com.navai.browser.plugins.BuiltInPluginsController
import com.navai.browser.plugins.UserscriptEngine
import com.navai.browser.privacy.PrivacyCleaner
import com.navai.browser.recipes.FormRecipeRecorder
import com.navai.browser.recipes.FormRecipeRunner
import com.navai.browser.recipes.RecipePrivacyValidator
import com.navai.browser.recipes.RecipeSaveOutcome
import com.navai.browser.tools.SarkariImageResizer
import com.navai.browser.ui.mcp.AiConnectorsScreen
import com.navai.browser.ui.mcp.HumanStepPauseDialog
import com.navai.browser.ui.mcp.McpLiveOverlay
import com.navai.browser.ui.recipes.FormRecipesSheet
import com.navai.browser.ui.theme.NavBarDark
import com.navai.browser.ui.theme.NavBarLight
import com.navai.browser.ui.theme.NavIncognitoBg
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
    AI_CONNECTORS,
    SETTINGS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    tabManager: TabManager,
    mcpSessionManager: McpSessionManager,
    adBlockEngine: AdBlockEngine,
    filterListUpdater: FilterListUpdater,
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
    openAiAutomationFromIntent: Boolean = false,
    onConsumeAiAutomationIntent: () -> Unit = {},
    onDismissBlockedPopup: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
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
    val pendingContextMenu by tabManager.pendingContextMenu.collectAsState()
    val recentClosedTabs by tabManager.recentClosedTabs.collectAsState()
    val mcpState by mcpSessionManager.uiState.collectAsState()
    val adBlockStats by adBlockEngine.stats.collectAsState()
    val userscripts by userscriptEngine.scripts.collectAsState()
    val pluginState by builtInPluginsController.state.collectAsState()
    val ttsState by builtInPluginsController.ttsReader.state.collectAsState()
    val hibernationStats by tabManager.hibernationManager.stats.collectAsState()

    val activeTab = tabsState.activeTab ?: return
    val activeTabBlockedCount = adBlockStats.blockedCountByTab[activeTab.id] ?: 0

    // Ensure stable zero-PII Device ID & Secret exist once per installation
    LaunchedEffect(Unit) {
        settings.ensureDeviceIdentity()
    }

    val speedDialItems by database.speedDialDao().observeAll().collectAsState(initial = emptyList())

    // Warm DNS/host connections for active search engine & top Speed Dial sites for faster initial clicks
    LaunchedEffect(prefs.searchEngine, speedDialItems.size) {
        tabManager.warmUpPreconnectHosts(
            searchEngine = prefs.searchEngine,
            extraUrls = speedDialItems.take(6).map { it.url }
        )
    }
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
    var aiConnectorsReturnScreen by remember { mutableStateOf(ActiveScreen.BROWSER) }
    var openSettingsAtAdvanced by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showFormRecipesSheet by remember { mutableStateOf(false) }
    var showQuickAiSheet by remember { mutableStateOf(false) }
    var previewPageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openAiAutomationFromIntent) {
        if (openAiAutomationFromIntent) {
            aiConnectorsReturnScreen = ActiveScreen.BROWSER
            currentScreen = ActiveScreen.AI_CONNECTORS
            onConsumeAiAutomationIntent()
        }
    }

    // Interactive states
    var isVaultUnlocked by remember { mutableStateOf(false) }
    var isRefreshingFilters by remember { mutableStateOf(false) }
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

    // Native hand swipe-back navigation (never closes app while pages/child tabs remain)
    var lastBackPressTime by remember { mutableLongStateOf(0L) }

    BackHandler {
        when {
            fullscreenVideoView != null -> onExitFullscreenVideo()
            pendingSslError != null -> tabManager.resolvePendingSslError(false)
            previewPageUrl != null -> previewPageUrl = null
            pendingContextMenu != null -> tabManager.dismissContextMenu()
            showQuickAiSheet -> showQuickAiSheet = false
            showFindBar -> {
                showFindBar = false
                findQuery = ""
                tabManager.getActiveWebView()?.clearMatches()
            }
            availableOtaRelease != null -> availableOtaRelease = null
            showFormRecipesSheet -> showFormRecipesSheet = false
            showShieldSheet -> showShieldSheet = false
            showMenuSheet -> showMenuSheet = false
            showTabSwitcher -> showTabSwitcher = false
            currentScreen == ActiveScreen.AI_CONNECTORS -> {
                currentScreen = aiConnectorsReturnScreen
                aiConnectorsReturnScreen = ActiveScreen.BROWSER
            }
            currentScreen != ActiveScreen.BROWSER -> {
                openSettingsAtAdvanced = false
                currentScreen = ActiveScreen.BROWSER
            }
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
        ActiveScreen.BOOKMARKS,
        ActiveScreen.HISTORY,
        ActiveScreen.DOWNLOADS -> {
            val initialHubTab = when (currentScreen) {
                ActiveScreen.BOOKMARKS -> 0
                ActiveScreen.HISTORY -> 1
                else -> 2
            }
            LibraryHubScreen(
                initialTab = initialHubTab,
                bookmarks = publicBookmarks,
                historyItems = historyItems,
                downloads = publicDownloads,
                savedPages = savedPages,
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
                onDeleteHistoryItem = { item ->
                    scope.launch(Dispatchers.IO) { database.historyDao().delete(item) }
                },
                onClearAllBrowsingData = {
                    scope.launch(Dispatchers.IO) { database.historyDao().clearAll() }
                    tabManager.clearAllBrowsingCacheAndCookies()
                    Toast.makeText(context, "History, cache & cookies cleared", Toast.LENGTH_SHORT).show()
                },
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
                onImportBookmarks = { imported ->
                    scope.launch(Dispatchers.IO) {
                        imported.forEach { (title, url) ->
                            database.bookmarkDao().upsert(
                                BookmarkEntity(title = title, url = url, isPrivate = false)
                            )
                        }
                    }
                    Toast.makeText(context, "Imported ${imported.size} favorites", Toast.LENGTH_SHORT).show()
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
                        Toast.makeText(context, "Private file not found", Toast.LENGTH_SHORT).show()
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

        ActiveScreen.AI_CONNECTORS -> {
            AiConnectorsScreen(
                uiState = mcpState,
                activePageTitle = activeTab.title.ifBlank { UrlUtils.extractDisplayHost(activeTab.url) },
                customBlockedDomains = prefs.customBlockedDomains,
                onTestAndConnectBridge = { customUrl ->
                    onRequestNotificationPermission()
                    mcpSessionManager.testAndConnectBridge(customUrl)
                },
                onGenerateConnector = { label, modelHint ->
                    onRequestNotificationPermission()
                    mcpSessionManager.generatePermanentConnector(label, modelHint)
                },
                onRefreshConnectors = { mcpSessionManager.refreshConnectorsFromBridge() },
                onSelectDefaultConnector = { id -> mcpSessionManager.selectDefaultConnector(id) },
                onRenameConnector = { id, newLabel -> mcpSessionManager.renameConnector(id, newLabel) },
                onRotateConnector = { id ->
                    mcpSessionManager.rotateConnectorToken(id) { _, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                },
                onTerminateConnector = { id ->
                    mcpSessionManager.terminateConnector(id)
                    Toast.makeText(context, "AI Connector terminated & removed (401)", Toast.LENGTH_SHORT).show()
                },
                onAddCustomApi = { name, desc, host, auth, header, token, chats ->
                    mcpSessionManager.addOrUpdateCustomApi(name, desc, host, auth, header, token, chats)
                },
                onToggleCustomApiChats = { id, enabled ->
                    mcpSessionManager.toggleCustomApiUseInChats(id, enabled)
                },
                onDeleteCustomApi = { id ->
                    mcpSessionManager.deleteCustomApi(id)
                },
                onTestCustomApi = { id, onResult ->
                    mcpSessionManager.testCustomApi(id, onResult)
                },
                onEmergencyStop = { mcpSessionManager.emergencyStop() },
                onCopyFormPrompt = {
                    scope.launch {
                        val result = mcpSessionManager.buildZeroMcpPromptForActiveTab()
                        result.onSuccess { promptText ->
                            clipboard.setText(AnnotatedString(promptText))
                            Toast.makeText(
                                context,
                                "Form Prompt copied! Paste into Sarvam, ChatGPT, Claude, or Grok.",
                                Toast.LENGTH_LONG
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Unable to read form", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onRunZeroMcpJson = { rawJson -> mcpSessionManager.runZeroMcpActionPlan(rawJson) },
                onUpdateCustomBlockedDomains = { updated ->
                    scope.launch { settings.setCustomBlockedDomains(updated) }
                },
                onOpenAdvancedSettings = {
                    openSettingsAtAdvanced = true
                    aiConnectorsReturnScreen = ActiveScreen.BROWSER
                    currentScreen = ActiveScreen.SETTINGS
                },
                onClose = {
                    currentScreen = aiConnectorsReturnScreen
                    aiConnectorsReturnScreen = ActiveScreen.BROWSER
                }
            )
            return
        }

        ActiveScreen.SETTINGS -> {
            val aiSubtitle = if (mcpState.liveConnectedCount > 0) {
                "${mcpState.liveConnectedCount} Connected AI · ${mcpState.customApis.size} Custom APIs"
            } else {
                "MCP Bridge · Custom API · Sarvam · ChatGPT · Claude · Grok"
            }
            SettingsScreen(
                prefs = prefs,
                openAdvancedOnLaunch = openSettingsAtAdvanced,
                aiAutomationSubtitle = aiSubtitle,
                onOpenAiAutomation = {
                    openSettingsAtAdvanced = false
                    aiConnectorsReturnScreen = ActiveScreen.SETTINGS
                    currentScreen = ActiveScreen.AI_CONNECTORS
                },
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
                onAlwaysUseHttpsChange = { enabled -> scope.launch { settings.setAlwaysUseHttps(enabled) } },
                onStopAppRedirectsChange = { enabled -> scope.launch { settings.setStopAppRedirects(enabled) } },
                onWebTextZoomChange = { pct ->
                    scope.launch { settings.setWebTextZoomPercent(pct) }
                    tabManager.applyDefaultTextZoomToAllWebViews(pct)
                },
                onDefaultTabViewGridChange = { grid -> scope.launch { settings.setDefaultTabViewGrid(grid) } },
                onAdBlockChange = { enabled -> scope.launch { settings.setAdBlockEnabled(enabled) } },
                onPrivacyLockChange = { enabled -> scope.launch { settings.setPrivacyLockEnabled(enabled) } },
                onBlockScreenshotsChange = { enabled -> scope.launch { settings.setBlockScreenshotsInPrivateTabs(enabled) } },
                onAutoClearOnExitChange = { enabled -> scope.launch { settings.setAutoClearOnExitEnabled(enabled) } },
                onOtaAutoCheckChange = { enabled -> scope.launch { settings.setOtaAutoCheckEnabled(enabled) } },
                onMaxActiveWebViewsChange = { limit ->
                    scope.launch { settings.setMaxActiveWebViews(limit) }
                    tabManager.hibernationManager.setMaxActiveLimit(limit)
                    tabManager.hibernateIdleTabs(overrideLimit = limit, reason = "User updated active tab RAM limit")
                },
                onKeepScreenAwakeDuringAiChange = { enabled ->
                    scope.launch { settings.setKeepScreenAwakeDuringAi(enabled) }
                },
                onKeepScreenAwakeManualChange = { enabled ->
                    scope.launch { settings.setKeepScreenAwakeManual(enabled) }
                },
                onSaveCustomBridgeUrl = { customUrl ->
                    scope.launch { settings.setMcpRelayUrl(customUrl) }
                    Toast.makeText(context, "AI Bridge URL saved", Toast.LENGTH_SHORT).show()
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
                            "${BrandConfig.APP_NAME} v${BrandConfig.VERSION_NAME} — ${BrandConfig.APP_SLOGAN} (${BrandConfig.DEVELOPER_ATTRIBUTION})"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share ${BrandConfig.APP_NAME}"))
                },
                onDeleteSpecificHistory = {
                    scope.launch(Dispatchers.IO) { database.historyDao().clearAll() }
                    Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
                },
                onDeleteSpecificCookies = {
                    tabManager.clearCookiesOnly()
                    Toast.makeText(context, "Cookies cleared", Toast.LENGTH_SHORT).show()
                },
                onDeleteSpecificCaches = {
                    tabManager.clearCachesOnly()
                    Toast.makeText(context, "Caches cleared", Toast.LENGTH_SHORT).show()
                },
                onDeleteSpecificFavorites = {
                    scope.launch(Dispatchers.IO) { database.bookmarkDao().clearPublic() }
                    Toast.makeText(context, "Favorites cleared", Toast.LENGTH_SHORT).show()
                },
                onClearAllBrowsingData = {
                    scope.launch(Dispatchers.IO) { database.historyDao().clearAll() }
                    tabManager.clearAllBrowsingCacheAndCookies()
                    Toast.makeText(context, "All browsing data cleared", Toast.LENGTH_SHORT).show()
                },
                onBack = {
                    openSettingsAtAdvanced = false
                    currentScreen = ActiveScreen.BROWSER
                }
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
            searchEngine = prefs.searchEngine,
            onSearchEngineChange = { engine -> scope.launch { settings.setSearchEngine(engine) } },
            mcpActive = mcpState.isSessionActive,
            adBlockEnabled = adBlockStats.globalEnabled,
            shieldBlockedCount = activeTabBlockedCount,
            onSubmitInput = { input ->
                tabManager.loadInputInActiveTab(input, prefs.searchEngine)
            },
            onReloadOrStop = { tabManager.reloadOrStopActiveTab() },
            onOpenTabSwitcher = { showTabSwitcher = true },
            onLongPressNewTab = {
                tabManager.createNewTab(
                    url = BrandConfig.HOME_URI,
                    isIncognito = false,
                    isDesktopMode = prefs.defaultDesktopMode
                )
                Toast.makeText(context, "Opened New Tab", Toast.LENGTH_SHORT).show()
            },
            onOpenMenu = { showMenuSheet = true },
            onOpenMcpStatus = { showQuickAiSheet = true },
            onOpenShieldAndMedia = { showShieldSheet = true },
            onShareCurrentUrl = { urlToShare ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, urlToShare)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share link"))
            },
            onGoHome = { tabManager.loadUrlInTab(activeTab.id, BrandConfig.HOME_URI) },
            onSwipeSwitchTab = { delta -> tabManager.switchToAdjacentTab(delta) }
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
            // Seamless cyan-sky-blue status bar strip (NEVER black!)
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
                    onSearchEngineChange = { engine -> scope.launch { settings.setSearchEngine(engine) } },
                    onNavigate = { input ->
                        tabManager.loadInputInActiveTab(input, prefs.searchEngine)
                    },
                    onOpenFavorites = { currentScreen = ActiveScreen.BOOKMARKS },
                    onOpenHistory = { currentScreen = ActiveScreen.HISTORY },
                    onOpenDownloads = { currentScreen = ActiveScreen.DOWNLOADS },
                    onOpenFormRecipes = { showFormRecipesSheet = true },
                    onOpenPhotoResizer = { currentScreen = ActiveScreen.PHOTO_RESIZER },
                    onOpenAiConnectors = { currentScreen = ActiveScreen.AI_CONNECTORS },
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
                // CRITICAL FIX: Key ONLY by activeTab.id so WebView is NEVER detached mid-navigation
                // (fixes RTPS Bihar child-window / portal navigation drops!)
                val activeWebView = remember(activeTab.id) {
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
                            activeWebView.onResume()
                            activeWebView.resumeTimers()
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
                            activeWebView.layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            swipeLayout.addView(activeWebView)
                        }
                        activeWebView.visibility = View.VISIBLE
                        activeWebView.onResume()
                        activeWebView.resumeTimers()
                        val liveUrl = activeWebView.url.orEmpty()
                        if (!UrlUtils.isHomeUrl(activeTab.url) &&
                            (liveUrl.isBlank() || liveUrl == "about:blank") &&
                            !activeTab.isLoading
                        ) {
                            tabManager.loadUrlInTab(activeTab.id, activeTab.url)
                        }
                        activeWebView.requestLayout()
                        activeWebView.invalidate()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Subtle non-intrusive "Saved Recipe Found (0 AI Tokens)" chip when URL matches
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

            // Aggressive Popup Blocked Banner with Allow Once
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
                                        isDesktopMode = prefs.defaultDesktopMode,
                                        parentTabId = activeTab.id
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

            // Non-blocking Human-in-the-Loop Pause Card OR Live AI Bridge Overlay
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
                    onOpenSheet = { currentScreen = ActiveScreen.AI_CONNECTORS },
                    onEmergencyStop = { mcpSessionManager.emergencyStop() },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Quetta-Style Bottom Tab Group Strip (appears when active tab is part of a 2+ tab group)
        val activeGroupName = activeTab.groupName?.takeIf { it.isNotBlank() && !activeTab.isIncognito }
        val activeGroupTabs = remember(tabsState.tabs, activeGroupName) {
            if (activeGroupName == null) emptyList()
            else tabsState.normalTabs.filter { it.groupName == activeGroupName }
        }
        if (activeGroupName != null && activeGroupTabs.size >= 2) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            modifier = Modifier.clickable { showTabSwitcher = true }
                        ) {
                            Text(
                                text = "$activeGroupName (${activeGroupTabs.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(activeGroupTabs, key = { it.id }) { groupedTab ->
                                val isSelected = groupedTab.id == activeTab.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                                    } else null
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier
                                            .clickable { tabManager.selectTab(groupedTab.id) }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        SiteFavicon(
                                            url = groupedTab.url,
                                            label = groupedTab.title,
                                            size = 16.dp,
                                            cornerRadius = 4.dp
                                        )
                                        Text(
                                            text = if (UrlUtils.isHomeUrl(groupedTab.url)) {
                                                "New Tab"
                                            } else {
                                                groupedTab.title.ifBlank { UrlUtils.extractDisplayHost(groupedTab.url) }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(78.dp)
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Close tab",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(15.dp)
                                                    .clickable { tabManager.closeTab(groupedTab.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                tabManager.createNewTab(
                                    url = BrandConfig.HOME_URI,
                                    isIncognito = false,
                                    isDesktopMode = prefs.defaultDesktopMode,
                                    parentTabId = activeTab.id,
                                    groupName = activeGroupName,
                                    selectImmediately = true
                                )
                            },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "New tab in group",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        if (prefs.addressBarAtBottom) {
            addressBarSlot()
        }
    }

    // Full 10-Item Quetta Long-Press Link / Image Context Menu
    val ctxMenu = pendingContextMenu
    if (ctxMenu != null) {
        ModalBottomSheet(
            onDismissRequest = { tabManager.dismissContextMenu() },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .padding(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        SiteFavicon(
                            url = ctxMenu.url,
                            label = ctxMenu.linkText.ifBlank { ctxMenu.linkLabel },
                            size = 36.dp,
                            cornerRadius = 18.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ctxMenu.linkText.ifBlank { ctxMenu.linkLabel },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ctxMenu.url,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 1. Open in new tab
                ContextMenuRow(
                    icon = Icons.Default.OpenInNew,
                    label = "Open in new tab",
                    onClick = {
                        tabManager.createNewTab(
                            url = ctxMenu.url,
                            isIncognito = false,
                            isDesktopMode = prefs.defaultDesktopMode,
                            parentTabId = activeTab.id
                        )
                        tabManager.dismissContextMenu()
                    }
                )
                // 2. Open in new tab in group (Quetta style: keeps current page open & shows bottom tab-group strip!)
                ContextMenuRow(
                    icon = Icons.Default.Layers,
                    label = "Open in new tab in group",
                    onClick = {
                        tabManager.openLinkInCurrentGroup(
                            url = ctxMenu.url,
                            isDesktopMode = prefs.defaultDesktopMode,
                            selectImmediately = false
                        )
                        Toast.makeText(context, "Added to tab group below", Toast.LENGTH_SHORT).show()
                        tabManager.dismissContextMenu()
                    }
                )
                // 3. Open in New Private Tab (honors Biometric Vault Lock)
                ContextMenuRow(
                    icon = Icons.Default.VisibilityOff,
                    label = "Open in New Private Tab",
                    onClick = {
                        val targetUrl = ctxMenu.url
                        tabManager.dismissContextMenu()
                        if (prefs.privacyLockEnabled && !isVaultUnlocked) {
                            onRequestBiometricAuth(
                                "Unlock Private Tabs",
                                "Authenticate to open a Private Tab",
                                {
                                    isVaultUnlocked = true
                                    tabManager.createNewTab(
                                        url = targetUrl,
                                        isIncognito = true,
                                        isDesktopMode = prefs.defaultDesktopMode,
                                        parentTabId = activeTab.id
                                    )
                                },
                                { err -> Toast.makeText(context, err, Toast.LENGTH_SHORT).show() }
                            )
                        } else {
                            tabManager.createNewTab(
                                url = targetUrl,
                                isIncognito = true,
                                isDesktopMode = prefs.defaultDesktopMode,
                                parentTabId = activeTab.id
                            )
                        }
                    }
                )
                // 4. Open in new window (independent top-level tab)
                ContextMenuRow(
                    icon = Icons.Default.Tab,
                    label = "Open in new window",
                    onClick = {
                        tabManager.createNewTab(
                            url = ctxMenu.url,
                            isIncognito = activeTab.isIncognito,
                            isDesktopMode = prefs.defaultDesktopMode,
                            parentTabId = null
                        )
                        tabManager.dismissContextMenu()
                    }
                )
                // 5. Preview page (in-app quick preview sheet)
                ContextMenuRow(
                    icon = Icons.Default.Launch,
                    label = "Preview page",
                    onClick = {
                        previewPageUrl = ctxMenu.url
                        tabManager.dismissContextMenu()
                    }
                )
                // 6. Copy Link
                ContextMenuRow(
                    icon = Icons.Default.Link,
                    label = "Copy Link",
                    onClick = {
                        clipboard.setText(AnnotatedString(ctxMenu.url))
                        Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                        tabManager.dismissContextMenu()
                    }
                )
                // 7. Copy Text
                ContextMenuRow(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy Text",
                    onClick = {
                        val txt = ctxMenu.linkText.ifBlank { ctxMenu.linkLabel }
                        clipboard.setText(AnnotatedString(txt))
                        Toast.makeText(context, "Link text copied", Toast.LENGTH_SHORT).show()
                        tabManager.dismissContextMenu()
                    }
                )
                // 8. Download link / image
                ContextMenuRow(
                    icon = Icons.Default.Download,
                    label = if (ctxMenu.isImage) "Download image" else "Download link",
                    onClick = {
                        val ua = tabManager.getActiveWebView()?.settings?.userAgentString
                            ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/128.0 Mobile Safari/537.36"
                        val dlRes = downloadController.enqueueDownload(
                            url = ctxMenu.url,
                            userAgent = ua,
                            contentDisposition = null,
                            mimeType = if (ctxMenu.isImage) "image/*" else null,
                            isIncognito = activeTab.isIncognito
                        )
                        dlRes.onSuccess { file ->
                            Toast.makeText(context, "Downloading $file", Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            Toast.makeText(context, "Unable to download item", Toast.LENGTH_SHORT).show()
                        }
                        tabManager.dismissContextMenu()
                    }
                )
                // 9. Share...
                ContextMenuRow(
                    icon = Icons.Default.Share,
                    label = "Share...",
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, ctxMenu.url)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share link"))
                        tabManager.dismissContextMenu()
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                // 10. Block element... (per-host custom cosmetic AdBlock rule)
                ContextMenuRow(
                    icon = Icons.Default.Block,
                    label = "Block element...",
                    tint = Color(0xFFDC2626),
                    onClick = {
                        val escaped = ctxMenu.url.replace("'", "\\'")
                        val selector = if (ctxMenu.isImage) {
                            "img[src='$escaped'], a[href='$escaped']"
                        } else {
                            "a[href='$escaped']"
                        }
                        val updatedRulesJson = adBlockEngine.addCustomCosmeticRule(activeTab.url, selector)
                        scope.launch { settings.saveCustomCosmeticRulesJson(updatedRulesJson) }
                        tabManager.getActiveWebView()?.reload()
                        Toast.makeText(context, "Element blocked on ${UrlUtils.extractDisplayHost(activeTab.url)}", Toast.LENGTH_SHORT).show()
                        tabManager.dismissContextMenu()
                    }
                )
            }
        }
    }

    // Sparkles Quick AI Status Sheet (stays lightweight; Settings -> AI Automation holds setup)
    if (showQuickAiSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAiSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            val isLive = mcpState.connectionState == McpConnectionState.CONNECTED ||
                mcpState.connectionState == McpConnectionState.PAUSED_FOR_HUMAN
            val liveModels = mcpState.connectors.filter { it.hasConnectedLive }
            val activeModel = mcpState.activeDefaultConnector

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .padding(bottom = 26.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (isLive) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quick AI Status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                mcpState.connectionState == McpConnectionState.PAUSED_FOR_HUMAN -> "Paused for manual confirmation"
                                isLive -> "Bridge Live • Active Page: ${activeTab.title.ifBlank { UrlUtils.extractDisplayHost(activeTab.url) }}"
                                mcpState.connectionState == McpConnectionState.CONNECTING -> "Connecting to Bridge..."
                                else -> "Bridge Standby • ${liveModels.size} Connected AI"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLive) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "Default Active AI",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (liveModels.isEmpty()) {
                            Text(
                                text = "No AI connected yet. Open Settings -> AI Automation to test your Bridge and link Sarvam AI, ChatGPT, Claude, or Grok.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            liveModels.forEach { model ->
                                val selected = activeModel?.id == model.id
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { mcpSessionManager.selectDefaultConnector(model.id) }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (selected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (selected) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${model.label} (${model.modelHint})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (mcpState.isSessionActive) {
                        Button(
                            onClick = { mcpSessionManager.emergencyStop() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("STOP AI")
                        }
                    } else {
                        Button(
                            onClick = {
                                onRequestNotificationPermission()
                                mcpSessionManager.testAndConnectBridge(null)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Connect Bridge")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showQuickAiSheet = false
                            currentScreen = ActiveScreen.AI_CONNECTORS
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI Automation")
                    }
                }
            }
        }
    }

    // In-App Preview Page Sheet (from Long-Press "Preview page")
    val previewUrl = previewPageUrl
    if (previewUrl != null) {
        ModalBottomSheet(
            onDismissRequest = { previewPageUrl = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(520.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Preview Page",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = UrlUtils.extractDisplayHost(previewUrl),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            tabManager.createNewTab(
                                url = previewUrl,
                                isIncognito = activeTab.isIncognito,
                                isDesktopMode = prefs.defaultDesktopMode,
                                parentTabId = activeTab.id
                            )
                            previewPageUrl = null
                        }
                    ) {
                        Text("Open Tab")
                    }
                    IconButton(onClick = { previewPageUrl = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Close preview")
                    }
                }
                HorizontalDivider()
                val previewWebView = remember(previewUrl) {
                    WebView(context).apply {
                        val previewSettings = this.settings
                        previewSettings.javaScriptEnabled = true
                        previewSettings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        loadUrl(previewUrl)
                    }
                }
                DisposableEffect(previewUrl) {
                    onDispose {
                        runCatching {
                            previewWebView.stopLoading()
                            previewWebView.loadUrl("about:blank")
                            (previewWebView.parent as? ViewGroup)?.removeView(previewWebView)
                            previewWebView.destroy()
                        }
                    }
                }
                AndroidView(
                    factory = { previewWebView },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }

    if (showTabSwitcher) {
        TabSwitcherSheet(
            tabsState = tabsState,
            recentClosedTabs = recentClosedTabs,
            defaultGridView = prefs.defaultTabViewGrid,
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
            onAssignTabsToGroup = { tabIds, groupName ->
                tabManager.assignTabsToGroup(tabIds, groupName)
                Toast.makeText(context, "Tabs grouped into ${groupName ?: "Ungrouped"}", Toast.LENGTH_SHORT).show()
            },
            onReopenRecentTab = { record -> tabManager.reopenRecentTab(record) },
            onQuickDeleteBrowsingData = { rangeMinutes ->
                scope.launch(Dispatchers.IO) {
                    if (rangeMinutes == null) {
                        database.historyDao().clearAll()
                    } else {
                        val cutoff = System.currentTimeMillis() - (rangeMinutes * 60_000L)
                        database.historyDao().deleteSince(cutoff)
                    }
                }
                if (rangeMinutes == null) {
                    tabManager.clearAllBrowsingCacheAndCookies()
                } else {
                    tabManager.clearCachesOnly()
                }
                Toast.makeText(context, "Browsing data cleared", Toast.LENGTH_SHORT).show()
            },
            onToggleGridView = { grid -> scope.launch { settings.setDefaultTabViewGrid(grid) } },
            onDismiss = { showTabSwitcher = false }
        )
    }

    if (showShieldSheet) {
        ShieldAndMediaSheet(
            currentUrl = activeTab.url,
            tabBlockedCount = activeTabBlockedCount,
            adBlockStats = adBlockStats,
            isRefreshingFilters = isRefreshingFilters,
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
            onDismiss = { showShieldSheet = false }
        )
    }

    if (showMenuSheet) {
        BrowserMenuSheet(
            tab = activeTab,
            isBookmarked = isCurrentBookmarked,
            forceDarkEnabled = prefs.forceDarkWebPages,
            pageZoomPercent = activePageZoom,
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
                    if (isCurrentBookmarked) "Favorite removed" else "Added to Favorites",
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
            onOpenShieldAndMedia = { showShieldSheet = true },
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
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
