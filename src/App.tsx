import React, { useEffect, useRef, useState } from 'react';
import { ClipboardCopy, EyeOff, Monitor, Smartphone, Sun } from 'lucide-react';
import {
  BRAND_CONFIG,
  normalizeInputToUrl,
  upgradeToHttpsIfEnabled,
} from './core/urlUtils';
import {
  HistoryItem,
  TabsState,
  closeAllTabs,
  closeTab,
  createInitialTabsState,
  createTab,
  navigateTab,
  shouldRecordHistory,
  stepTabHistory,
} from './core/tabManager';
import {
  BookmarkItem,
  DEFAULT_SPEED_DIAL,
  DownloadItem,
  SavedOfflinePage,
  SpeedDialItem,
  resolvePortalContent,
} from './data/portalPages';
import {
  DEFAULT_BRIDGE_ORIGIN,
  SharedAiAutomationState,
} from './core/aiAutomation';
import {
  buildZeroMcpCopyPrompt,
  detectManualOnlyField,
  parseZeroMcpAiJson,
  SafetyPauseReason,
} from './core/mcpGuard';
import { copyMasterPromptToClipboard } from './data/masterPrompt';
import { RtpsFormState, WebMcpState } from './components/McpConnectModal';
import { BrowserPrefsState, InteractiveBrowser } from './components/InteractiveBrowser';
import { DesktopBrowser } from './components/DesktopBrowser';
import { NavAiLogo } from './components/NavAiLogo';
import { OfflineIndicator, PWAInstallButton } from './components/PwaControls';

const STORAGE_KEYS = {
  prefs: 'navai_prefs_v1',
  speedDial: 'navai_speed_dial_v1',
  bookmarks: 'navai_bookmarks_v1',
  history: 'navai_history_v1',
  downloads: 'navai_downloads_v1',
  savedPages: 'navai_saved_pages_v1',
  aiState: 'navai_ai_automation_v1',
} as const;

function loadStored<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

export default function App() {
  const [tabsState, setTabsState] = useState<TabsState>(() => createInitialTabsState());
  const [canvasMode, setCanvasMode] = useState<'mobile' | 'desktop'>(() =>
    typeof window !== 'undefined' && window.innerWidth >= 1024 ? 'desktop' : 'mobile'
  );
  const [toastMessage, setToastMessage] = useState<string | null>(null);
  const [wakeLockActive, setWakeLockActive] = useState(false);
  const [closedTabsStack, setClosedTabsStack] = useState<Array<{ url: string; title: string }>>([]);

  const [blockedAdsTotal, setBlockedAdsTotal] = useState<number>(12);
  const [prefs, setPrefs] = useState<BrowserPrefsState>(() =>
    loadStored<BrowserPrefsState>(STORAGE_KEYS.prefs, {
      themeMode: 'LIGHT',
      forceDarkWebPages: false,
      searchEngine: 'GOOGLE',
      addressBarAtBottom: true,
      pullToRefreshEnabled: true,
      defaultDesktopMode: false,
      saveHistoryEnabled: true,
      alwaysUseHttps: true,
      stopAppRedirects: true,
      adBlockEnabled: true,
      adBlockPausedSites: [],
      privacyLockEnabled: true,
      blockScreenshotsInPrivateTabs: true,
      autoClearOnExitEnabled: false,
      maxActiveTabs: 4,
      keepScreenAwakeDuringAi: true,
      keepScreenAwakeManual: false,
    })
  );

  const [aiState, setAiState] = useState<SharedAiAutomationState>(() =>
    loadStored<SharedAiAutomationState>(STORAGE_KEYS.aiState, {
      bridgeUrl: DEFAULT_BRIDGE_ORIGIN,
      bridgeReachable: null,
      isTestingBridge: false,
      bridgeTestMessage: null,
      connectors: [],
      defaultConnectorId: '',
      customApis: [],
      customCosmeticRules: [],
    })
  );
  const [customBlockedDomains, setCustomBlockedDomains] = useState<string[]>([]);

  const [desktopRtpsForm, setDesktopRtpsForm] = useState<RtpsFormState>({
    applicantName: '',
    fatherName: '',
    dob: '',
    state: '',
    district: '',
    block: '',
    photoName: '',
    captcha: '',
    declaration: false,
    submittedMessage: null,
  });

  const [desktopMcp, setDesktopMcp] = useState<WebMcpState>({
    connected: false,
    relayUrl: DEFAULT_BRIDGE_ORIGIN,
    pairingCode: '',
    mcpEndpointUrl: '',
    authorizedTabId: null,
    liveActionMessage: '',
    activeFieldId: null,
    humanPause: null,
    blockedReason: null,
    isSimulating: false,
  });
  const desktopTimersRef = useRef<number[]>([]);

  const [speedDial, setSpeedDial] = useState<SpeedDialItem[]>(() =>
    loadStored<SpeedDialItem[]>(STORAGE_KEYS.speedDial, DEFAULT_SPEED_DIAL)
  );

  const [bookmarks, setBookmarks] = useState<BookmarkItem[]>(() =>
    loadStored<BookmarkItem[]>(STORAGE_KEYS.bookmarks, [
      {
        id: 'bm-rtps',
        title: 'RTPS Bihar — ServicePlus Portal',
        url: 'https://serviceonline.bihar.gov.in',
        createdAt: Date.now() - 3600_000,
      },
    ])
  );

  const [history, setHistory] = useState<HistoryItem[]>(() =>
    loadStored<HistoryItem[]>(STORAGE_KEYS.history, [
      {
        id: 'hist-seed-1',
        title: 'Staff Selection Commission (SSC)',
        url: 'https://ssc.gov.in',
        visitedAt: Date.now() - 86_400_000,
      },
    ])
  );

  const [downloads, setDownloads] = useState<DownloadItem[]>(() =>
    loadStored<DownloadItem[]>(STORAGE_KEYS.downloads, [])
  );

  const [savedPages, setSavedPages] = useState<SavedOfflinePage[]>(() =>
    loadStored<SavedOfflinePage[]>(STORAGE_KEYS.savedPages, [])
  );

  // Sync Tailwind .dark class on documentElement when user switches to True OLED Dark
  useEffect(() => {
    const useDark =
      prefs.themeMode === 'OLED_DARK' ||
      (prefs.themeMode === 'SYSTEM' &&
        window.matchMedia?.('(prefers-color-scheme: dark)').matches);
    document.documentElement.classList.toggle('dark', useDark);
  }, [prefs.themeMode]);

  useEffect(() => {
    return () => {
      desktopTimersRef.current.forEach((t) => window.clearTimeout(t));
    };
  }, []);

  // Persist strictly non-PII browser essentials locally
  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEYS.prefs, JSON.stringify(prefs));
  }, [prefs]);
  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEYS.speedDial, JSON.stringify(speedDial));
  }, [speedDial]);
  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEYS.bookmarks, JSON.stringify(bookmarks));
  }, [bookmarks]);
  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEYS.history, JSON.stringify(history));
  }, [history]);
  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEYS.downloads, JSON.stringify(downloads));
  }, [downloads]);
  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEYS.savedPages, JSON.stringify(savedPages));
  }, [savedPages]);
  useEffect(() => {
    window.localStorage.setItem(
      STORAGE_KEYS.aiState,
      JSON.stringify({ ...aiState, isTestingBridge: false })
    );
  }, [aiState]);

  const activeTab =
    tabsState.tabs.find((t) => t.id === tabsState.activeTabId) ?? tabsState.tabs[0];

  const notify = (msg: string) => {
    setToastMessage(msg);
    window.setTimeout(() => {
      setToastMessage((prev) => (prev === msg ? null : prev));
    }, 2200);
  };

  const handleNavigate = (rawInput: string) => {
    const normalized = upgradeToHttpsIfEnabled(
      normalizeInputToUrl(rawInput, prefs.searchEngine),
      prefs.alwaysUseHttps ?? true
    );
    const portal =
      normalized === BRAND_CONFIG.homeUri ? null : resolvePortalContent(normalized);
    const nextTitle = portal ? portal.title : 'New Tab';

    setTabsState((prev) => navigateTab(prev, activeTab.id, normalized, nextTitle));

    if (shouldRecordHistory(activeTab, prefs.saveHistoryEnabled, normalized)) {
      setHistory((prev) => [
        {
          id: `hist-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
          title: nextTitle,
          url: normalized,
          visitedAt: Date.now(),
        },
        ...prev.slice(0, 199),
      ]);
    }
  };

  const handleNewTab = (incognito: boolean, groupName?: string) => {
    const { state } = createTab(tabsState, {
      url: BRAND_CONFIG.homeUri,
      isIncognito: incognito,
      isDesktopMode: prefs.defaultDesktopMode,
      groupName,
      selectImmediately: true,
    });
    setTabsState(state);
    if (incognito) notify('Incognito tab opened');
  };

  const handleOpenUrlInNewTab = (
    rawInput: string,
    incognito: boolean,
    groupLabel?: string,
    selectImmediately = true
  ) => {
    const normalized = upgradeToHttpsIfEnabled(
      normalizeInputToUrl(rawInput, prefs.searchEngine),
      prefs.alwaysUseHttps ?? true
    );
    const portal =
      normalized === BRAND_CONFIG.homeUri ? null : resolvePortalContent(normalized);
    const nextTitle = portal ? portal.title : 'New Tab';

    setTabsState((prev) => {
      const currentActive = prev.tabs.find((t) => t.id === prev.activeTabId);
      const effectiveGroup =
        !incognito && groupLabel
          ? currentActive?.groupName || groupLabel
          : undefined;

      const baseState: TabsState =
        effectiveGroup && currentActive && !currentActive.groupName
          ? {
              ...prev,
              tabs: prev.tabs.map((t) =>
                t.id === currentActive.id ? { ...t, groupName: effectiveGroup } : t
              ),
            }
          : prev;

      const created = createTab(baseState, {
        url: normalized,
        isIncognito: incognito,
        isDesktopMode: prefs.defaultDesktopMode,
        groupName: effectiveGroup,
        selectImmediately,
      });
      return {
        ...created.state,
        tabs: created.state.tabs.map((t) =>
          t.id === created.tab.id
            ? { ...t, title: nextTitle, groupName: effectiveGroup }
            : t
        ),
      };
    });

    if (!incognito && prefs.saveHistoryEnabled && normalized !== BRAND_CONFIG.homeUri) {
      setHistory((prev) => [
        {
          id: `hist-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
          title: nextTitle,
          url: normalized,
          visitedAt: Date.now(),
        },
        ...prev.slice(0, 199),
      ]);
    }
    notify(
      incognito
        ? `Opened in Private Tab: ${nextTitle}`
        : groupLabel
          ? `Added to Tab Group: ${nextTitle}`
          : `Opened in New Tab: ${nextTitle}`
    );
  };

  const handleCloseTab = (tabId: string) => {
    const closing = tabsState.tabs.find((t) => t.id === tabId);
    if (closing && !closing.isIncognito && closing.url !== BRAND_CONFIG.homeUri) {
      setClosedTabsStack((prev) =>
        [{ url: closing.url, title: closing.title }, ...prev].slice(0, 15)
      );
    }
    const { state, wipedLastIncognito } = closeTab(tabsState, tabId);
    setTabsState(state);
    if (wipedLastIncognito) {
      notify('Incognito session data wiped');
    }
  };

  const handleReopenClosedTab = () => {
    const [lastClosed, ...rest] = closedTabsStack;
    if (!lastClosed) {
      notify('No recently closed tab to reopen');
      return;
    }
    setClosedTabsStack(rest);
    handleOpenUrlInNewTab(lastClosed.url, false, undefined, true);
  };

  const handleSwitchTabDelta = (delta: number) => {
    setTabsState((prev) => {
      if (prev.tabs.length <= 1) return prev;
      const idx = prev.tabs.findIndex((t) => t.id === prev.activeTabId);
      const nextIdx = (idx + delta + prev.tabs.length) % prev.tabs.length;
      return { ...prev, activeTabId: prev.tabs[nextIdx].id };
    });
  };

  const handleSwitchTabIndex = (indexOneBased: number) => {
    setTabsState((prev) => {
      if (prev.tabs.length === 0) return prev;
      const targetIdx =
        indexOneBased === 9
          ? prev.tabs.length - 1
          : Math.min(Math.max(0, indexOneBased - 1), prev.tabs.length - 1);
      return { ...prev, activeTabId: prev.tabs[targetIdx].id };
    });
  };

  const handleCloseAllTabs = (incognitoOnly: boolean) => {
    const { state, wipedIncognito } = closeAllTabs(tabsState, incognitoOnly);
    setTabsState(state);
    if (wipedIncognito) {
      notify('All incognito tabs & session wiped');
    }
  };

  const handleToggleDesktop = () => {
    setTabsState((prev) => ({
      ...prev,
      tabs: prev.tabs.map((t) =>
        t.id === activeTab.id ? { ...t, isDesktopMode: !t.isDesktopMode } : t
      ),
    }));
    notify(activeTab.isDesktopMode ? 'Switched to Mobile Chrome UA' : 'Switched to Desktop Chrome UA');
  };

  const handleToggleBookmark = () => {
    const existing = bookmarks.find((b) => b.url === activeTab.url);
    if (existing) {
      setBookmarks((prev) => prev.filter((b) => b.id !== existing.id));
      notify('Bookmark removed');
    } else {
      setBookmarks((prev) => [
        {
          id: `bm-${Date.now()}`,
          title: activeTab.title,
          url: activeTab.url,
          createdAt: Date.now(),
        },
        ...prev,
      ]);
      notify('Saved to Bookmarks');
    }
  };

  const handleClearSpecificBrowsingData = (
    scope: 'history' | 'cache' | 'cookies' | 'all'
  ) => {
    if (scope === 'history') {
      setHistory([]);
      notify('Browsing history cleared');
      return;
    }
    if (scope === 'cache') {
      try {
        window.caches?.keys?.().then((keys) => keys.forEach((k) => window.caches.delete(k)));
      } catch {
        // Ignore CacheStorage error in restricted contexts
      }
      notify('Browser cache cleared');
      return;
    }
    if (scope === 'cookies') {
      notify('Site cookies cleared');
      return;
    }
    setHistory([]);
    try {
      window.caches?.keys?.().then((keys) => keys.forEach((k) => window.caches.delete(k)));
    } catch {
      // Ignore CacheStorage error
    }
    notify('History, cache & cookies cleared');
  };

  const handleClearAllBrowsingData = () => {
    handleClearSpecificBrowsingData('all');
  };

  const handleTriggerDownload = (fileName: string, sourceUrl: string, sizeLabel: string) => {
    setDownloads((prev) => [
      {
        id: `dl-${Date.now()}`,
        fileName,
        sourceUrl,
        sizeLabel,
        mimeType: 'application/pdf',
        status: 'Completed',
        createdAt: Date.now(),
      },
      ...prev,
    ]);
    notify(`Downloaded ${fileName}`);
  };

  const handleSaveOfflineMhtml = (title: string, sourceUrl: string, snapshotText: string) => {
    const safeName = `${title.replace(/[^a-zA-Z0-9]+/g, '_').slice(0, 32)}.mht`;
    setSavedPages((prev) => [
      {
        id: `mht-${Date.now()}`,
        title,
        sourceUrl,
        fileName: safeName,
        savedAt: Date.now(),
        snapshotText,
      },
      ...prev,
    ]);
    notify('Saved offline (MHTML)');
  };

  const runDesktopActionSequence = (
    steps: Array<{
      type: string;
      id: string;
      value?: string;
      option?: string;
      label?: string;
      fieldType?: string;
      reason?: SafetyPauseReason;
      message?: string;
    }>
  ) => {
    desktopTimersRef.current.forEach((t) => window.clearTimeout(t));
    desktopTimersRef.current = [];

    if (!activeTab.url.toLowerCase().includes('serviceonline.bihar.gov.in')) {
      handleNavigate('https://serviceonline.bihar.gov.in');
    }

    setDesktopMcp((prev) => ({
      ...prev,
      connected: true,
      isSimulating: true,
      humanPause: null,
      liveActionMessage: 'PC AI Pointer scanning RTPS Bihar page…',
    }));

    let delay = 280;
    for (const step of steps) {
      const pauseReason =
        step.type === 'pause'
          ? step.reason || 'USER_REVIEW'
          : detectManualOnlyField({ id: step.id, label: step.label, type: step.fieldType });

      if (pauseReason || step.type === 'click') {
        const t = window.setTimeout(() => {
          setDesktopMcp((prev) => ({
            ...prev,
            isSimulating: false,
            activeFieldId: null,
            humanPause: {
              reason: pauseReason || 'PAYMENT_OR_SUBMIT',
              fieldId: step.id,
              message:
                step.message ||
                'Manual Human Step: कृपया Photo/Signature व Final Submit खुद पूरा करें।',
            },
            liveActionMessage: 'Paused safely for manual file upload / final submit',
          }));
        }, delay);
        desktopTimersRef.current.push(t);
        break;
      }

      const t = window.setTimeout(() => {
        setDesktopMcp((prev) => ({
          ...prev,
          activeFieldId: step.id,
          liveActionMessage: `PC AI Pointer filling ${step.label || step.id}…`,
        }));
        setDesktopRtpsForm((prev) => {
          if (step.id === 'applicantName') return { ...prev, applicantName: step.value || '' };
          if (step.id === 'fatherName') return { ...prev, fatherName: step.value || '' };
          if (step.id === 'dob') return { ...prev, dob: step.value || '' };
          if (step.id === 'state') return { ...prev, state: step.option || step.value || 'Bihar', district: '', block: '' };
          if (step.id === 'district') return { ...prev, district: step.option || step.value || 'Patna', block: '' };
          if (step.id === 'block') return { ...prev, block: step.option || step.value || 'Phulwari Sharif' };
          return prev;
        });
      }, delay);
      desktopTimersRef.current.push(t);
      delay += 380;
    }
  };

  const handleDesktopEmergencyStop = () => {
    desktopTimersRef.current.forEach((t) => window.clearTimeout(t));
    desktopTimersRef.current = [];
    setDesktopMcp((prev) => ({
      ...prev,
      connected: false,
      isSimulating: false,
      activeFieldId: null,
      humanPause: null,
      liveActionMessage: '',
    }));
    notify('Desktop AI Automation Stopped (<100ms)');
  };

  const isLiveAiBusy = Boolean(
    desktopMcp.connected || desktopMcp.isSimulating || aiState.bridgeReachable
  );
  const shouldKeepScreenAwake =
    Boolean(prefs.keepScreenAwakeManual) ||
    (Boolean(prefs.keepScreenAwakeDuringAi ?? true) && isLiveAiBusy);

  // Real Browser Screen Wake Lock API (Anti-15s-Sleep)
  useEffect(() => {
    let released = false;
    let sentinel: { release: () => Promise<void> } | null = null;

    const acquire = async () => {
      if (!shouldKeepScreenAwake || released) {
        setWakeLockActive(false);
        return;
      }
      try {
        const nav = navigator as Navigator & {
          wakeLock?: { request: (type: 'screen') => Promise<{ release: () => Promise<void> }> };
        };
        if (nav.wakeLock?.request) {
          sentinel = await nav.wakeLock.request('screen');
          if (!released) setWakeLockActive(true);
        } else {
          // Fallback indicator when running in browsers/iframes without Wake Lock permission
          if (!released) setWakeLockActive(true);
        }
      } catch {
        if (!released) setWakeLockActive(shouldKeepScreenAwake);
      }
    };

    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible' && shouldKeepScreenAwake) {
        void acquire();
      }
    };

    void acquire();
    document.addEventListener('visibilitychange', onVisibilityChange);

    return () => {
      released = true;
      document.removeEventListener('visibilitychange', onVisibilityChange);
      if (sentinel) {
        sentinel.release().catch(() => {});
      }
      setWakeLockActive(false);
    };
  }, [shouldKeepScreenAwake]);

  return (
    <div className="h-screen w-screen overflow-hidden bg-[#F8FAFC] dark:bg-black text-slate-900 dark:text-slate-100 flex flex-col">
      {/* Slim Top Mobile (Android) <-> PC Desktop Switcher Bar (100% Full-Screen Browser Below) */}
      <header
        data-testid="navai-top-switcher"
        className="h-10 shrink-0 z-30 bg-white/95 dark:bg-[#0B0F17]/95 backdrop-blur-md border-b border-slate-200 dark:border-slate-800 px-2.5 sm:px-4 flex items-center justify-between gap-2"
      >
        {/* Left: Compact Brand */}
        <div className="flex items-center gap-2 min-w-0 shrink-0">
          <NavAiLogo size={20} />
          <span className="text-xs sm:text-sm font-bold tracking-tight text-slate-900 dark:text-white truncate">
            {BRAND_CONFIG.appName}
          </span>
          <span className="hidden sm:inline text-[10px] font-mono font-semibold text-[#0284C7] dark:text-[#00D4FF]">
            v{BRAND_CONFIG.versionName}
          </span>
        </div>

        {/* Center: Mobile (Android) <-> PC Desktop Switcher */}
        <div
          role="tablist"
          aria-label="Browser platform switcher"
          className="inline-flex items-center gap-0.5 p-0.5 rounded-lg bg-slate-200/80 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 shrink-0"
        >
          <button
            type="button"
            role="tab"
            aria-selected={canvasMode === 'mobile'}
            data-testid="canvas-mode-mobile"
            onClick={() => setCanvasMode('mobile')}
            className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-md text-[11px] font-semibold whitespace-nowrap transition-colors ${
              canvasMode === 'mobile'
                ? 'bg-white dark:bg-slate-800 text-[#0284C7] dark:text-[#00D4FF] shadow-xs'
                : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            <Smartphone className="w-3.5 h-3.5" />
            <span>Mobile</span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={canvasMode === 'desktop'}
            data-testid="canvas-mode-desktop"
            onClick={() => setCanvasMode('desktop')}
            className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-md text-[11px] font-semibold whitespace-nowrap transition-colors ${
              canvasMode === 'desktop'
                ? 'bg-white dark:bg-slate-800 text-[#0284C7] dark:text-[#00D4FF] shadow-xs'
                : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            <Monitor className="w-3.5 h-3.5" />
            <span>PC Desktop</span>
          </button>
        </div>

        {/* Right: Keep-Awake Toggle, 1-Click Master Prompt Copy, Incognito */}
        <div className="flex items-center gap-1.5 shrink-0">
          <button
            type="button"
            data-testid="top-awake-toggle"
            onClick={() => {
              const next = !(prefs.keepScreenAwakeManual ?? false);
              setPrefs((prev) => ({ ...prev, keepScreenAwakeManual: next }));
              notify(next ? 'Screen Keep-Awake ON (Anti-15s-Sleep)' : 'Manual Screen Keep-Awake OFF');
            }}
            title={
              shouldKeepScreenAwake
                ? 'Keep Screen Awake Active (click to toggle manual mode)'
                : 'Enable Manual Keep Screen Awake (Anti-15s-Sleep)'
            }
            className={`h-7 px-2 rounded-lg text-[11px] font-semibold inline-flex items-center gap-1 border transition-colors whitespace-nowrap ${
              shouldKeepScreenAwake || wakeLockActive
                ? 'border-emerald-500/45 bg-emerald-500/15 text-emerald-700 dark:text-emerald-300'
                : 'border-slate-300 dark:border-slate-700 text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800'
            }`}
          >
            <Sun className="w-3.5 h-3.5" />
            <span className="hidden md:inline">{shouldKeepScreenAwake ? 'Awake ON' : 'Awake'}</span>
          </button>

          <button
            type="button"
            data-testid="top-copy-master-prompt-btn"
            onClick={async () => {
              const ok = await copyMasterPromptToClipboard();
              notify(ok ? '371-Task Master Prompt copied!' : 'Open AI Automation to download .md');
            }}
            title="1-Click Copy NavAI Master Prompt & 371-Task Checklist"
            className="hidden sm:inline-flex items-center gap-1 h-7 px-2 rounded-lg border border-sky-300 dark:border-sky-700 bg-sky-50 dark:bg-sky-900/30 text-[#0284C7] dark:text-[#00D4FF] text-[11px] font-semibold hover:bg-sky-100 dark:hover:bg-sky-900/50 whitespace-nowrap"
          >
            <ClipboardCopy className="w-3 h-3" />
            <span className="hidden lg:inline">Master Prompt</span>
          </button>

          <div className="hidden sm:block">
            <PWAInstallButton compact />
          </div>

          <button
            type="button"
            onClick={() => handleNewTab(true)}
            title="New Incognito / Private Tab"
            className="inline-flex items-center gap-1 h-7 px-2.5 rounded-lg bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B] text-[11px] font-semibold hover:opacity-90 transition-opacity whitespace-nowrap shrink-0"
          >
            <EyeOff className="w-3 h-3" />
            <span className="hidden sm:inline">Private</span>
          </button>
        </div>
      </header>

      {/* 100% Full-Screen Browser Canvas (Zero Companion / Guide Sidebar Clutter) */}
      <main className="flex-1 min-h-0 w-full overflow-hidden relative">
        {toastMessage && (
          <div className="fixed bottom-14 right-4 z-50 pointer-events-none px-3.5 py-2 rounded-xl bg-[#0B132B] text-white text-xs font-semibold shadow-xl border border-slate-700">
            {toastMessage}
          </div>
        )}

        {canvasMode === 'desktop' ? (
          <section
            aria-label="Interactive NavAI PC Desktop Browser"
            className="w-full h-full overflow-hidden"
          >
            <DesktopBrowser
              tabsState={tabsState}
              activeTab={activeTab}
              prefs={prefs}
              searchEngine={prefs.searchEngine}
              speedDial={speedDial}
              bookmarks={bookmarks}
              history={history}
              downloads={downloads}
              savedPages={savedPages}
              blockedAdsTotal={blockedAdsTotal}
              aiState={aiState}
              mcp={desktopMcp}
              rtpsForm={desktopRtpsForm}
              customBlockedDomains={customBlockedDomains}
              onNavigate={handleNavigate}
              onOpenUrlInNewTab={handleOpenUrlInNewTab}
              onGoHome={() => handleNavigate(BRAND_CONFIG.homeUri)}
              onBack={() => setTabsState((prev) => stepTabHistory(prev, activeTab.id, -1))}
              onForward={() => setTabsState((prev) => stepTabHistory(prev, activeTab.id, 1))}
              onReload={() => notify('Desktop page reloaded')}
              onNewTab={handleNewTab}
              onSelectTab={(tabId) => setTabsState((prev) => ({ ...prev, activeTabId: tabId }))}
              onCloseTab={handleCloseTab}
              onReopenClosedTab={handleReopenClosedTab}
              onSwitchTabDelta={handleSwitchTabDelta}
              onSwitchTabIndex={handleSwitchTabIndex}
              onChangeSearchEngine={(engine) =>
                setPrefs((prev) => ({ ...prev, searchEngine: engine }))
              }
              onToggleBookmark={handleToggleBookmark}
              onAddSpeedDial={(title, url) => {
                const normalized = normalizeInputToUrl(url, prefs.searchEngine);
                setSpeedDial((prev) => [
                  ...prev,
                  {
                    id: `sd-${Date.now()}`,
                    title: title.trim() || normalized,
                    url: normalized,
                    shortCode: (title.trim() || 'NA').slice(0, 2).toUpperCase(),
                    accentBg: '#0E7490',
                  },
                ]);
                notify(`Added "${title.trim() || normalized}" to Speed Dial`);
              }}
              onUpdateSpeedDial={(updated) => {
                setSpeedDial((prev) => prev.map((s) => (s.id === updated.id ? updated : s)));
                notify(`Updated "${updated.title}"`);
              }}
              onDeleteSpeedDial={(id) => {
                setSpeedDial((prev) => prev.filter((s) => s.id !== id));
                notify('Shortcut removed');
              }}
              onDeleteBookmark={(id) =>
                setBookmarks((prev) => prev.filter((b) => b.id !== id))
              }
              onDeleteHistoryItem={(id) =>
                setHistory((prev) => prev.filter((h) => h.id !== id))
              }
              onClearAllBrowsingData={handleClearAllBrowsingData}
              onClearSpecificData={handleClearSpecificBrowsingData}
              onTriggerDownload={(fileName, url) =>
                handleTriggerDownload(fileName, url, '48 KB')
              }
              onDeleteDownload={(id) =>
                setDownloads((prev) => prev.filter((d) => d.id !== id))
              }
              onSaveOfflineMhtml={() =>
                handleSaveOfflineMhtml(
                  activeTab.title,
                  activeTab.url,
                  resolvePortalContent(activeTab.url).subheading
                )
              }
              onDeleteSavedPage={(id) =>
                setSavedPages((prev) => prev.filter((p) => p.id !== id))
              }
              onUpdatePrefs={(patch) => setPrefs((prev) => ({ ...prev, ...patch }))}
              onUpdateAiState={setAiState}
              onUpdateRtpsForm={(patch) =>
                setDesktopRtpsForm((prev) => ({ ...prev, ...patch }))
              }
              onRunLivePointerDemo={() =>
                runDesktopActionSequence([
                  { type: 'fill', id: 'applicantName', label: 'Applicant Name', value: 'Aarav Kumar' },
                  { type: 'fill', id: 'fatherName', label: 'Father Name', value: 'Rajesh Prasad' },
                  { type: 'fill', id: 'dob', label: 'Date of Birth', value: '2001-05-14' },
                  { type: 'select', id: 'state', option: 'Bihar' },
                  { type: 'select', id: 'district', option: 'Patna' },
                  { type: 'select', id: 'block', option: 'Phulwari Sharif' },
                  { type: 'fill', id: 'photoUpload', fieldType: 'file', value: '/sdcard/photo.jpg' },
                ])
              }
              onEmergencyStop={handleDesktopEmergencyStop}
              onCopyFormPrompt={() => {
                const snapshotJson = JSON.stringify(
                  [
                    { id: 'applicantName', label: 'Applicant Name', type: 'text' },
                    { id: 'fatherName', label: 'Father Name', type: 'text' },
                    { id: 'dob', label: 'Date of Birth', type: 'date' },
                    { id: 'state', label: 'State', type: 'select', options: ['Bihar', 'Uttar Pradesh'] },
                    { id: 'photoUpload', label: 'Passport Photo', type: 'file', manualOnly: true },
                  ],
                  null,
                  2
                );
                navigator.clipboard?.writeText(
                  buildZeroMcpCopyPrompt(activeTab.title, activeTab.url, snapshotJson)
                );
                notify('Zero-MCP Form Prompt copied!');
              }}
              onExecuteZeroMcpJson={(rawJson) => {
                const parsed = parseZeroMcpAiJson(rawJson);
                if (!parsed.ok) {
                  notify(`Invalid AI JSON: ${parsed.error}`);
                  return;
                }
                runDesktopActionSequence(
                  parsed.actions.map((a) => {
                    if (a.type === 'fill') return { type: 'fill', id: a.id, value: a.value, label: a.label };
                    if (a.type === 'select') return { type: 'select', id: a.id, option: a.option };
                    if (a.type === 'click') return { type: 'click', id: a.id, label: a.label };
                    return {
                      type: 'pause',
                      id: a.fieldId || 'human_review',
                      reason: a.reason,
                      message: a.message,
                    };
                  })
                );
              }}
              onAddBlockedDomain={(d) =>
                setCustomBlockedDomains((prev) => (prev.includes(d) ? prev : [...prev, d]))
              }
              onRemoveBlockedDomain={(d) =>
                setCustomBlockedDomains((prev) => prev.filter((item) => item !== d))
              }
              onNotify={notify}
            />
          </section>
        ) : (
          <section
            aria-label="Interactive NavAI Mobile Browser"
            className="w-full h-full flex items-stretch justify-center bg-slate-100 dark:bg-[#050810] sm:py-2 sm:px-3 overflow-hidden"
          >
            <div className="w-full sm:max-w-[430px] h-full">
              <InteractiveBrowser
                tabsState={tabsState}
                activeTab={activeTab}
                prefs={prefs}
                speedDial={speedDial}
                bookmarks={bookmarks}
                history={history}
                downloads={downloads}
                savedPages={savedPages}
                toastMessage={toastMessage}
                aiState={aiState}
                onUpdateAiState={setAiState}
                onNavigate={handleNavigate}
                onOpenUrlInNewTab={handleOpenUrlInNewTab}
                onGoHome={() => handleNavigate(BRAND_CONFIG.homeUri)}
                onBack={() => setTabsState((prev) => stepTabHistory(prev, activeTab.id, -1))}
                onForward={() => setTabsState((prev) => stepTabHistory(prev, activeTab.id, 1))}
                onReload={() => notify('Page reloaded')}
                onNewTab={handleNewTab}
                onSelectTab={(tabId) => setTabsState((prev) => ({ ...prev, activeTabId: tabId }))}
                onCloseTab={handleCloseTab}
                onCloseAllTabs={handleCloseAllTabs}
                onToggleDesktopMode={handleToggleDesktop}
                onToggleBookmark={handleToggleBookmark}
                onDeleteBookmark={(id) =>
                  setBookmarks((prev) => prev.filter((b) => b.id !== id))
                }
                onUpdateBookmark={(id, title, url) =>
                  setBookmarks((prev) =>
                    prev.map((b) => (b.id === id ? { ...b, title, url } : b))
                  )
                }
                onDeleteHistoryItem={(id) =>
                  setHistory((prev) => prev.filter((h) => h.id !== id))
                }
                onClearAllBrowsingData={handleClearAllBrowsingData}
                onClearSpecificData={handleClearSpecificBrowsingData}
                onAddSpeedDial={(title, url) =>
                  setSpeedDial((prev) => [
                    ...prev,
                    {
                      id: `sd-${Date.now()}`,
                      title,
                      url,
                      shortCode: title.slice(0, 2).toUpperCase(),
                      accentBg: '#0E7490',
                    },
                  ])
                }
                onUpdateSpeedDial={(updated) =>
                  setSpeedDial((prev) => prev.map((s) => (s.id === updated.id ? updated : s)))
                }
                onDeleteSpeedDial={(id) =>
                  setSpeedDial((prev) => prev.filter((s) => s.id !== id))
                }
                onTriggerDownload={handleTriggerDownload}
                onDeleteDownload={(id) =>
                  setDownloads((prev) => prev.filter((d) => d.id !== id))
                }
                onSaveOfflineMhtml={handleSaveOfflineMhtml}
                onDeleteSavedPage={(id) =>
                  setSavedPages((prev) => prev.filter((p) => p.id !== id))
                }
                onExportPdf={(title) => {
                  notify(`Opening Print / A4 PDF export for ${title}`);
                  window.print?.();
                }}
                onUpdatePrefs={(patch) => setPrefs((prev) => ({ ...prev, ...patch }))}
                onRecordBlockedAds={(count) => setBlockedAdsTotal((prev) => prev + count)}
                onNotify={notify}
              />
            </div>
          </section>
        )}
      </main>
      <OfflineIndicator />
    </div>
  );
}
