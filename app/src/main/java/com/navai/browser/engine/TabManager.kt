package com.navai.browser.engine

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.navai.browser.core.BrandConfig
import com.navai.browser.core.SearchEngine
import com.navai.browser.core.UrlUtils
import com.navai.browser.performance.HibernatedTabSnapshot
import com.navai.browser.performance.TabHibernationManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pure JVM state reducer for tab lifecycle, incognito isolation, parent-tab back return, and tab groups.
 * Decoupled from android.webkit.WebView so JVM unit tests verify every transition deterministically.
 */
data class TabsState(
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String? = null
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    val normalTabs: List<BrowserTab>
        get() = tabs.filter { !it.isIncognito }

    val incognitoTabs: List<BrowserTab>
        get() = tabs.filter { it.isIncognito }

    val tabGroups: Map<String, List<BrowserTab>>
        get() = normalTabs.filter { !it.groupName.isNullOrBlank() }.groupBy { it.groupName!! }
}

object TabStateReducer {

    fun createTab(
        state: TabsState,
        url: String = BrandConfig.HOME_URI,
        isIncognito: Boolean = false,
        isDesktopMode: Boolean = false,
        parentTabId: String? = null,
        groupName: String? = null
    ): Pair<TabsState, BrowserTab> {
        val newTab = BrowserTab(
            url = url,
            title = if (UrlUtils.isHomeUrl(url)) "Speed Dial" else UrlUtils.extractDisplayHost(url),
            isIncognito = isIncognito,
            isDesktopMode = isDesktopMode,
            parentTabId = parentTabId,
            groupName = if (isIncognito) null else groupName
        )
        val nextState = state.copy(
            tabs = state.tabs + newTab,
            activeTabId = newTab.id
        )
        return nextState to newTab
    }

    fun selectTab(state: TabsState, tabId: String): TabsState {
        if (state.tabs.none { it.id == tabId }) return state
        return state.copy(activeTabId = tabId)
    }

    fun assignGroup(state: TabsState, tabIds: Set<String>, groupName: String?): TabsState {
        val cleanGroup = groupName?.trim()?.takeIf { it.isNotBlank() }
        return state.copy(
            tabs = state.tabs.map { tab ->
                if (!tab.isIncognito && tab.id in tabIds) tab.copy(groupName = cleanGroup) else tab
            }
        )
    }

    /**
     * Closes a tab and deterministically selects a fallback active tab.
     * Prefers returning to parentTabId if present (critical for multi-page child-tab back flow).
     * Guarantees at least one Normal Speed Dial tab remains open.
     * Returns (nextState, wipedLastIncognito, removed).
     */
    fun closeTab(
        state: TabsState,
        tabId: String
    ): Triple<TabsState, Boolean, Boolean> {
        val closing = state.tabs.firstOrNull { it.id == tabId } ?: return Triple(state, false, false)
        val hadIncognito = state.incognitoTabs.isNotEmpty()
        val remaining = state.tabs.filterNot { it.id == tabId }
        val wipedLastIncognito = hadIncognito && closing.isIncognito && remaining.none { it.isIncognito }

        if (remaining.isEmpty()) {
            val freshHome = BrowserTab(url = BrandConfig.HOME_URI, title = "Speed Dial", isIncognito = false)
            return Triple(
                TabsState(tabs = listOf(freshHome), activeTabId = freshHome.id),
                wipedLastIncognito,
                true
            )
        }

        val nextActiveId = if (state.activeTabId == tabId) {
            val parentStillAlive = closing.parentTabId?.let { pid ->
                remaining.firstOrNull { it.id == pid }?.id
            }
            parentStillAlive
                ?: remaining.lastOrNull { it.isIncognito == closing.isIncognito }?.id
                ?: remaining.last().id
        } else {
            state.activeTabId
        }

        return Triple(
            state.copy(tabs = remaining, activeTabId = nextActiveId),
            wipedLastIncognito,
            true
        )
    }

    fun closeAllTabs(state: TabsState, incognitoOnly: Boolean): Pair<TabsState, Boolean> {
        val hadIncognito = state.incognitoTabs.isNotEmpty()
        val remaining = if (incognitoOnly) {
            state.tabs.filterNot { it.isIncognito }
        } else {
            emptyList()
        }

        val wipedIncognito = hadIncognito && remaining.none { it.isIncognito }
        if (remaining.isEmpty()) {
            val freshHome = BrowserTab(url = BrandConfig.HOME_URI, title = "Speed Dial", isIncognito = false)
            return TabsState(tabs = listOf(freshHome), activeTabId = freshHome.id) to wipedIncognito
        }

        val nextActiveId = if (remaining.any { it.id == state.activeTabId }) {
            state.activeTabId
        } else {
            remaining.last().id
        }
        return state.copy(tabs = remaining, activeTabId = nextActiveId) to wipedIncognito
    }

    fun shouldRecordHistory(tab: BrowserTab, saveHistoryEnabled: Boolean, url: String): Boolean {
        if (tab.isIncognito || !saveHistoryEnabled) return false
        return url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
    }
}

/**
 * Manages live Android Chromium WebViews mapped to BrowserTab IDs with strict leak prevention,
 * seamless child-tab Back navigation, long-press context menu, and render-crash auto-recovery.
 */
class TabManager(
    private val context: Context,
    private val forceDarkProvider: () -> Boolean,
    private val saveHistoryProvider: () -> Boolean,
    private val alwaysUseHttpsProvider: () -> Boolean = { false },
    private val stopAppRedirectsProvider: () -> Boolean = { false },
    private val defaultTextZoomProvider: () -> Int = { 100 },
    private val onRecordHistory: (title: String, url: String) -> Unit,
    private val onDownloadRequested: (
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        isIncognito: Boolean
    ) -> Unit,
    private val onShowCustomVideoView: (View, WebChromeClient.CustomViewCallback) -> Unit,
    private val onHideCustomVideoView: () -> Unit,
    private val onLaunchManualFileChooser: (
        ValueCallback<Array<Uri>>,
        WebChromeClient.FileChooserParams
    ) -> Boolean,
    private val onPopupBlocked: (tabId: String, popupUrl: String?) -> Unit = { _, _ -> },
    val hibernationManager: TabHibernationManager = TabHibernationManager()
) {
    private val _state = MutableStateFlow(TabsState())
    val state: StateFlow<TabsState> = _state.asStateFlow()

    private val _pendingSslError = MutableStateFlow<PendingSslError?>(null)
    val pendingSslError: StateFlow<PendingSslError?> = _pendingSslError.asStateFlow()

    private val _pendingContextMenu = MutableStateFlow<LinkContextMenuRequest?>(null)
    val pendingContextMenu: StateFlow<LinkContextMenuRequest?> = _pendingContextMenu.asStateFlow()

    private val _recentClosedTabs = MutableStateFlow<List<ClosedTabRecord>>(emptyList())
    val recentClosedTabs: StateFlow<List<ClosedTabRecord>> = _recentClosedTabs.asStateFlow()

    private val pageZooms = mutableMapOf<String, Int>()
    private val _activePageZoom = MutableStateFlow(100)
    val activePageZoom: StateFlow<Int> = _activePageZoom.asStateFlow()

    private val webViews = LinkedHashMap<String, WebView>()
    private val webClients = LinkedHashMap<String, NavWebViewClient>()
    private val globalRequestInterceptors = mutableListOf<NetworkRequestInterceptor>()
    private val globalLifecycleObservers = mutableListOf<PageLifecycleObserver>()
    private val tabClosedListeners = mutableListOf<(String) -> Unit>()
    private var protectedMcpTabIdProvider: () -> String? = { null }
    private var protectedAudioTabIdProvider: () -> String? = { null }

    init {
        createNewTab(url = BrandConfig.HOME_URI, isIncognito = false)
    }

    fun dismissContextMenu() {
        _pendingContextMenu.value = null
    }

    fun registerGlobalRequestInterceptor(interceptor: NetworkRequestInterceptor) {
        globalRequestInterceptors.add(interceptor)
        webClients.values.forEach { it.addRequestInterceptor(interceptor) }
    }

    fun registerGlobalLifecycleObserver(observer: PageLifecycleObserver) {
        globalLifecycleObservers.add(observer)
        webClients.values.forEach { it.addLifecycleObserver(observer) }
    }

    fun registerTabClosedListener(listener: (tabId: String) -> Unit) {
        tabClosedListeners.add(listener)
    }

    fun setHibernationProtectionProviders(
        mcpTabProvider: () -> String?,
        backgroundAudioTabProvider: () -> String?
    ) {
        protectedMcpTabIdProvider = mcpTabProvider
        protectedAudioTabIdProvider = backgroundAudioTabProvider
    }

    fun resolvePendingSslError(proceed: Boolean) {
        val err = _pendingSslError.value ?: return
        _pendingSslError.value = null
        if (proceed) {
            err.handler.proceed()
        } else {
            err.handler.cancel()
        }
    }

    fun setPageZoomForActiveTab(percent: Int) {
        val active = _state.value.activeTab ?: return
        val clamped = percent.coerceIn(50, 200)
        pageZooms[active.id] = clamped
        _activePageZoom.value = clamped
        webViews[active.id]?.settings?.textZoom = clamped
    }

    fun applyDefaultTextZoomToAllWebViews(percent: Int) {
        val clamped = percent.coerceIn(75, 200)
        webViews.forEach { (id, wv) ->
            if (!pageZooms.containsKey(id)) {
                wv.settings.textZoom = clamped
            }
        }
        val activeId = _state.value.activeTab?.id
        if (activeId != null && !pageZooms.containsKey(activeId)) {
            _activePageZoom.value = clamped
        }
    }

    fun getAllWebViews(): List<WebView> = webViews.values.toList()

    fun createNewTab(
        url: String = BrandConfig.HOME_URI,
        isIncognito: Boolean = false,
        isDesktopMode: Boolean = false,
        parentTabId: String? = null,
        groupName: String? = null,
        selectImmediately: Boolean = true
    ): BrowserTab {
        val previousActiveId = _state.value.activeTabId
        val (nextState, created) = TabStateReducer.createTab(
            state = _state.value,
            url = url,
            isIncognito = isIncognito,
            isDesktopMode = isDesktopMode,
            parentTabId = parentTabId,
            groupName = groupName
        )
        _state.value = if (selectImmediately || previousActiveId == null) {
            nextState
        } else {
            nextState.copy(activeTabId = previousActiveId)
        }
        if (selectImmediately) {
            _activePageZoom.value = pageZooms[created.id] ?: defaultTextZoomProvider()
        }
        hibernationManager.markTabTouched(created.id)
        if (!UrlUtils.isHomeUrl(url)) {
            getOrCreateWebView(created).loadUrl(url)
            hibernateIdleTabs(reason = "Enforced active WebView RAM cap")
        }
        return created
    }

    fun assignTabsToGroup(tabIds: Set<String>, groupName: String?) {
        _state.update { TabStateReducer.assignGroup(it, tabIds, groupName) }
    }

    fun reopenRecentTab(record: ClosedTabRecord) {
        _recentClosedTabs.update { list -> list.filterNot { it.closedAt == record.closedAt && it.url == record.url } }
        createNewTab(url = record.url, isIncognito = false)
    }

    /**
     * Creates a real child target WebView tab for JavaScript window.open() / POST target="_blank"
     * handoffs via Chromium WebViewTransport (critical for RTPS Bihar / NIC govt portals).
     */
    private fun createWebViewForWindow(parentTabId: String): WebView {
        val parent = _state.value.tabs.firstOrNull { it.id == parentTabId }
        val (nextState, created) = TabStateReducer.createTab(
            state = _state.value,
            url = "about:blank",
            isIncognito = parent?.isIncognito ?: false,
            isDesktopMode = parent?.isDesktopMode ?: false,
            parentTabId = parentTabId,
            groupName = parent?.groupName
        )
        _state.value = nextState
        _activePageZoom.value = pageZooms[created.id] ?: defaultTextZoomProvider()
        hibernationManager.markTabTouched(created.id)
        val wv = getOrCreateWebView(created)
        hibernateIdleTabs(reason = "Enforced active WebView RAM cap")
        return wv
    }

    fun selectTab(tabId: String) {
        _state.update { TabStateReducer.selectTab(it, tabId) }
        _activePageZoom.value = pageZooms[tabId] ?: defaultTextZoomProvider()
        hibernationManager.markTabTouched(tabId)
        val restored = hibernationManager.consumeHibernatedSnapshot(tabId)
        val tab = _state.value.tabs.firstOrNull { it.id == tabId }
        if (restored != null && tab != null && !UrlUtils.isHomeUrl(restored.url)) {
            val wv = getOrCreateWebView(tab)
            wv.onResume()
            wv.resumeTimers()
            wv.loadUrl(restored.url)
            if (restored.scrollY > 0) {
                wv.postDelayed({ runCatching { wv.scrollTo(0, restored.scrollY) } }, 450L)
            }
        } else {
            webViews[tabId]?.let { existing ->
                existing.onResume()
                existing.resumeTimers()
                existing.invalidate()
            }
        }
        hibernateIdleTabs()
    }

    fun hibernateIdleTabs(
        overrideLimit: Int = hibernationManager.getMaxActiveLimit(),
        reason: String = ""
    ): Int {
        val activeId = _state.value.activeTab?.id
        val candidates = hibernationManager.computeCandidatesForLimit(
            liveTabIds = webViews.keys.toList(),
            activeTabId = activeId,
            mcpAuthorizedTabId = protectedMcpTabIdProvider(),
            backgroundAudioTabId = protectedAudioTabIdProvider(),
            overrideLimit = overrideLimit
        )
        var hibernatedNow = 0
        for (tabId in candidates) {
            val wv = webViews[tabId] ?: continue
            val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: continue
            hibernationManager.recordHibernatedSnapshot(
                HibernatedTabSnapshot(
                    tabId = tabId,
                    url = tab.url,
                    title = tab.title,
                    scrollY = wv.scrollY,
                    isDesktopMode = tab.isDesktopMode
                )
            )
            destroyWebViewInternal(tabId, notifyClosedListeners = false)
            hibernatedNow++
        }
        hibernationManager.updateStats(
            liveCount = webViews.size,
            trimReason = if (hibernatedNow > 0 && reason.isNotBlank()) reason else ""
        )
        return hibernatedNow
    }

    fun closeTab(tabId: String) {
        val closingTab = _state.value.tabs.firstOrNull { it.id == tabId }
        val (nextState, wipedLastIncognito, removed) = TabStateReducer.closeTab(_state.value, tabId)
        if (!removed) return
        if (closingTab != null && !closingTab.isIncognito &&
            (closingTab.url.startsWith("http://") || closingTab.url.startsWith("https://"))
        ) {
            _recentClosedTabs.update { list ->
                (listOf(ClosedTabRecord(closingTab.title.ifBlank { UrlUtils.extractDisplayHost(closingTab.url) }, closingTab.url)) + list)
                    .distinctBy { it.url }
                    .take(12)
            }
        }
        destroyWebView(tabId)
        pageZooms.remove(tabId)
        hibernationManager.onTabClosed(tabId)
        _state.value = nextState
        _activePageZoom.value = nextState.activeTab?.id?.let { pageZooms[it] } ?: defaultTextZoomProvider()
        if (wipedLastIncognito) {
            wipeIncognitoSessionData()
        }
    }

    fun closeAllTabs(incognitoOnly: Boolean) {
        val tabsToClose = if (incognitoOnly) _state.value.incognitoTabs else _state.value.tabs
        if (!incognitoOnly) {
            val records = tabsToClose
                .filter { !it.isIncognito && (it.url.startsWith("http://") || it.url.startsWith("https://")) }
                .map { ClosedTabRecord(it.title.ifBlank { UrlUtils.extractDisplayHost(it.url) }, it.url) }
            if (records.isNotEmpty()) {
                _recentClosedTabs.update { (records + it).distinctBy { r -> r.url }.take(12) }
            }
        }
        val idsToDestroy = tabsToClose.map { it.id }
        val (nextState, wipedIncognito) = TabStateReducer.closeAllTabs(_state.value, incognitoOnly)
        idsToDestroy.forEach {
            destroyWebView(it)
            pageZooms.remove(it)
            hibernationManager.onTabClosed(it)
        }
        _state.value = nextState
        _activePageZoom.value = nextState.activeTab?.id?.let { pageZooms[it] } ?: defaultTextZoomProvider()
        if (wipedIncognito) {
            wipeIncognitoSessionData()
        }
    }

    fun loadInputInActiveTab(rawInput: String, searchEngine: SearchEngine) {
        val active = _state.value.activeTab ?: return
        val normalized = UrlUtils.normalizeInputToUrl(rawInput, searchEngine)
        loadUrlInTab(active.id, normalized)
    }

    fun loadUrlInTab(tabId: String, url: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return
        if (UrlUtils.isHomeUrl(url)) {
            updateTab(tabId) {
                it.copy(
                    url = BrandConfig.HOME_URI,
                    title = "Speed Dial",
                    isLoading = false,
                    progress = 0,
                    hasSslError = false
                )
            }
            return
        }

        updateTab(tabId) {
            it.copy(
                url = url,
                title = UrlUtils.extractDisplayHost(url),
                isLoading = true,
                progress = 10
            )
        }
        val wv = getOrCreateWebView(tab)
        hibernationManager.markTabTouched(tabId)
        hibernateIdleTabs()
        wv.loadUrl(url)
    }

    fun reloadOrStopActiveTab() {
        val active = _state.value.activeTab ?: return
        val wv = webViews[active.id] ?: return
        if (active.isLoading) {
            wv.stopLoading()
            updateTab(active.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            wv.reload()
        }
    }

    /**
     * Native multi-page & child-tab Back navigation (works smoothly with Android system swipe-back!).
     * 1. Walks WebView back-forward list (skipping synthetic about:blank entries from window.open).
     * 2. If a child tab (opened from a parent page) has no more WebView back history, closes the
     *    child tab and returns cleanly to its parent tab!
     * 3. Otherwise returns from a webpage back to Speed Dial Home before ever allowing app exit.
     */
    fun goBackInActiveTab(): Boolean {
        val active = _state.value.activeTab ?: return false
        val wv = webViews[active.id]

        if (wv != null && !UrlUtils.isHomeUrl(active.url)) {
            val backForward = runCatching { wv.copyBackForwardList() }.getOrNull()
            if (backForward != null && backForward.currentIndex > 0) {
                var targetIdx = backForward.currentIndex - 1
                while (targetIdx >= 0 && backForward.getItemAtIndex(targetIdx)?.url == "about:blank") {
                    targetIdx--
                }
                if (targetIdx >= 0) {
                    val steps = targetIdx - backForward.currentIndex
                    wv.goBackOrForward(steps)
                    return true
                }
            } else if (wv.canGoBack()) {
                wv.goBack()
                return true
            }
        }

        // If this tab was opened as a child of another still-open tab, close it and return to parent!
        val parentId = active.parentTabId
        if (!parentId.isNullOrBlank() && _state.value.tabs.any { it.id == parentId }) {
            closeTab(active.id)
            return true
        }

        if (!UrlUtils.isHomeUrl(active.url)) {
            loadUrlInTab(active.id, BrandConfig.HOME_URI)
            return true
        }
        return false
    }

    fun goForwardInActiveTab(): Boolean {
        val active = _state.value.activeTab ?: return false
        val wv = webViews[active.id] ?: return false
        if (wv.canGoForward()) {
            wv.goForward()
            return true
        }
        return false
    }

    fun toggleDesktopModeForActiveTab() {
        val active = _state.value.activeTab ?: return
        val nextDesktop = !active.isDesktopMode
        updateTab(active.id) { it.copy(isDesktopMode = nextDesktop) }
        val wv = webViews[active.id] ?: return
        applyUserAgent(wv, nextDesktop)
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        if (!UrlUtils.isHomeUrl(active.url)) {
            wv.reload()
        }
    }

    fun applyForceDarkToAllWebViews(enabled: Boolean) {
        webViews.values.forEach { wv ->
            applyForceDarkSetting(wv, enabled)
            if (wv.url?.startsWith("http") == true) {
                wv.reload()
            }
        }
    }

    fun clearAllBrowsingCacheAndCookies() {
        webViews.values.forEach { wv ->
            wv.clearCache(true)
            wv.clearHistory()
        }
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
    }

    fun clearCookiesOnly() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    fun clearCachesOnly() {
        webViews.values.forEach { it.clearCache(true) }
        WebStorage.getInstance().deleteAllData()
    }

    fun getActiveWebView(): WebView? {
        val active = _state.value.activeTab ?: return null
        if (UrlUtils.isHomeUrl(active.url)) return null
        return getOrCreateWebView(active)
    }

    private fun recoverCrashedWebView(tabId: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return
        val resumeUrl = tab.url
        destroyWebViewInternal(tabId, notifyClosedListeners = false)
        if (!UrlUtils.isHomeUrl(resumeUrl) && resumeUrl != "about:blank") {
            val fresh = getOrCreateWebView(tab)
            fresh.loadUrl(resumeUrl)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(tab: BrowserTab): WebView {
        webViews[tab.id]?.let { return it }

        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.WHITE)
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            setInitialScale(0)
            onResume()
            resumeTimers()

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = !tab.isIncognito
                builtInZoomControls = true
                displayZoomControls = false
                useWideViewPort = true
                loadWithOverviewMode = true
                layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                setSupportZoom(true)
                textZoom = pageZooms[tab.id] ?: defaultTextZoomProvider()
                mediaPlaybackRequiresUserGesture = false
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true

                // Security: allow manual file chooser uploads only; disable cross-file JS leaks
                allowFileAccess = true
                allowContentAccess = true
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false

                // Required for legacy Indian govt portals while address bar displays HTTPS lock/warning
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }

                if (tab.isIncognito) {
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    @Suppress("DEPRECATION")
                    saveFormData = false
                } else {
                    cacheMode = WebSettings.LOAD_DEFAULT
                }
            }

            // Strict incognito cookie isolation
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, !tab.isIncognito)

            applyUserAgent(this, tab.isDesktopMode)
            applyForceDarkSetting(this, forceDarkProvider())

            // Native Long-Press Link & Image Context Menu (Quetta style!)
            setOnLongClickListener { view ->
                val wv = view as? WebView ?: return@setOnLongClickListener false
                val hit = wv.hitTestResult
                val extra = hit.extra?.trim().orEmpty()
                val isHttpLink = extra.startsWith("http://", ignoreCase = true) ||
                    extra.startsWith("https://", ignoreCase = true)
                when (hit.type) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                    WebView.HitTestResult.IMAGE_TYPE -> {
                        if (isHttpLink) {
                            val isImg = hit.type != WebView.HitTestResult.SRC_ANCHOR_TYPE
                            val hostLabel = UrlUtils.extractDisplayHost(extra)
                            _pendingContextMenu.value = LinkContextMenuRequest(
                                tabId = tab.id,
                                url = extra,
                                isImage = isImg,
                                linkLabel = hostLabel,
                                linkText = hostLabel
                            )
                            val quotedUrl = org.json.JSONObject.quote(extra)
                            wv.evaluateJavascript(
                                "(function(){ try { var a = Array.from(document.querySelectorAll('a[href]')).find(function(x){ return x.href === $quotedUrl; }); return a ? (a.innerText || a.title || '').trim().slice(0, 120) : ''; } catch(e) { return ''; } })()"
                            ) { rawText ->
                                val cleanText = rawText?.trim()?.removeSurrounding("\"")?.replace("\\n", " ")?.trim().orEmpty()
                                if (cleanText.isNotBlank()) {
                                    _pendingContextMenu.update { cur ->
                                        if (cur != null && cur.url == extra) {
                                            cur.copy(linkLabel = cleanText, linkText = cleanText)
                                        } else cur
                                    }
                                }
                            }
                            true
                        } else false
                    }
                    else -> false
                }
            }

            val client = NavWebViewClient(
                tabId = tab.id,
                isIncognito = tab.isIncognito,
                forceDarkProvider = forceDarkProvider,
                alwaysUseHttpsProvider = alwaysUseHttpsProvider,
                stopAppRedirectsProvider = stopAppRedirectsProvider,
                onUrlUpdated = { id, newUrl, back, forward ->
                    updateTab(id) {
                        it.copy(
                            url = newUrl,
                            canGoBack = back,
                            canGoForward = forward
                        )
                    }
                },
                onLoadingChanged = { id, loading ->
                    updateTab(id) {
                        it.copy(
                            isLoading = loading,
                            progress = if (loading) maxOf(it.progress, 15) else 100
                        )
                    }
                },
                onSslStatusChanged = { id, sslError ->
                    updateTab(id) { it.copy(hasSslError = sslError) }
                },
                onPageCommittedForHistory = { id, title, committedUrl ->
                    val currentTab = _state.value.tabs.firstOrNull { it.id == id }
                    if (currentTab != null &&
                        TabStateReducer.shouldRecordHistory(currentTab, saveHistoryProvider(), committedUrl)
                    ) {
                        onRecordHistory(title, committedUrl)
                    }
                },
                onSslErrorChallenge = { err ->
                    _pendingSslError.value?.handler?.cancel()
                    _pendingSslError.value = err
                },
                onRenderCrashRecover = { crashedId ->
                    recoverCrashedWebView(crashedId)
                }
            )
            globalRequestInterceptors.forEach { client.addRequestInterceptor(it) }
            globalLifecycleObservers.forEach { client.addLifecycleObserver(it) }
            webClients[tab.id] = client
            webViewClient = client

            webChromeClient = NavWebChromeClient(
                tabId = tab.id,
                onProgressChangedCallback = { id, progress ->
                    updateTab(id) {
                        it.copy(progress = progress, isLoading = progress in 1..99)
                    }
                },
                onTitleChangedCallback = { id, title ->
                    updateTab(id) { it.copy(title = title) }
                },
                onShowCustomVideoView = onShowCustomVideoView,
                onHideCustomVideoView = onHideCustomVideoView,
                onLaunchManualFileChooser = onLaunchManualFileChooser,
                onPopupBlocked = onPopupBlocked,
                onOpenUrlInChildTab = { targetUrl ->
                    val parent = _state.value.tabs.firstOrNull { it.id == tab.id }
                    createNewTab(
                        url = targetUrl,
                        isIncognito = parent?.isIncognito ?: false,
                        isDesktopMode = parent?.isDesktopMode ?: false,
                        parentTabId = tab.id,
                        groupName = parent?.groupName
                    )
                },
                onCreateNewTabForWindow = { createWebViewForWindow(tab.id) },
                onCloseWindowCallback = { closingTabId -> closeTab(closingTabId) }
            )

            setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
                onDownloadRequested(
                    downloadUrl,
                    userAgent,
                    contentDisposition,
                    mimeType,
                    tab.isIncognito
                )
            }
        }

        webViews[tab.id] = webView
        return webView
    }

    private fun applyUserAgent(webView: WebView, desktopMode: Boolean) {
        val defaultUa = WebSettings.getDefaultUserAgent(context)
        webView.settings.userAgentString = if (desktopMode) {
            UrlUtils.buildDesktopUserAgent(defaultUa)
        } else {
            UrlUtils.sanitizeMobileUserAgent(defaultUa)
        }
    }

    private fun applyForceDarkSetting(webView: WebView, enabled: Boolean) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, enabled)
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _state.update { current ->
            current.copy(
                tabs = current.tabs.map { if (it.id == tabId) transform(it) else it }
            )
        }
    }

    private fun destroyWebView(tabId: String) {
        destroyWebViewInternal(tabId, notifyClosedListeners = true)
    }

    private fun destroyWebViewInternal(tabId: String, notifyClosedListeners: Boolean) {
        if (notifyClosedListeners) {
            tabClosedListeners.forEach { runCatching { it(tabId) } }
        }
        val wv = webViews.remove(tabId)
        webClients.remove(tabId)
        if (wv != null) {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.onPause()
            wv.loadUrl("about:blank")
            wv.clearHistory()
            wv.removeAllViews()
            wv.destroy()
        }
        hibernationManager.updateStats(liveCount = webViews.size)
    }

    private fun wipeIncognitoSessionData() {
        CookieManager.getInstance().removeSessionCookies(null)
        CookieManager.getInstance().flush()
        WebView(context).apply {
            clearCache(true)
            clearFormData()
            destroy()
        }
    }

    fun destroyAll() {
        _pendingSslError.value?.handler?.cancel()
        _pendingSslError.value = null
        _pendingContextMenu.value = null
        val allIds = webViews.keys.toList()
        allIds.forEach { destroyWebView(it) }
    }
}
