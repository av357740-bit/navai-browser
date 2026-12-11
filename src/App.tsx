import React, { useEffect, useState } from 'react';
import { EyeOff } from 'lucide-react';
import {
  BRAND_CONFIG,
  normalizeInputToUrl,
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
import { BrowserPrefsState, InteractiveBrowser } from './components/InteractiveBrowser';
import { AndroidCompanionPanel, CompanionSection } from './components/AndroidCompanionPanel';
import { NavAiLogo } from './components/NavAiLogo';

const STORAGE_KEYS = {
  prefs: 'navai_prefs_v1',
  speedDial: 'navai_speed_dial_v1',
  bookmarks: 'navai_bookmarks_v1',
  history: 'navai_history_v1',
  downloads: 'navai_downloads_v1',
  savedPages: 'navai_saved_pages_v1',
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
  const [companionSection, setCompanionSection] = useState<CompanionSection>('overview');
  const [mobileView, setMobileView] = useState<'browser' | 'companion'>('browser');
  const [toastMessage, setToastMessage] = useState<string | null>(null);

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
      adBlockEnabled: true,
      adBlockPausedSites: [],
      backgroundVideoAudioEnabled: false,
      privacyLockEnabled: true,
      blockScreenshotsInPrivateTabs: true,
      autoClearOnExitEnabled: false,
      maxActiveTabs: 4,
    })
  );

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

  const activeTab =
    tabsState.tabs.find((t) => t.id === tabsState.activeTabId) ?? tabsState.tabs[0];

  const notify = (msg: string) => {
    setToastMessage(msg);
    window.setTimeout(() => {
      setToastMessage((prev) => (prev === msg ? null : prev));
    }, 2200);
  };

  const handleNavigate = (rawInput: string) => {
    const normalized = normalizeInputToUrl(rawInput, prefs.searchEngine);
    const portal =
      normalized === BRAND_CONFIG.homeUri ? null : resolvePortalContent(normalized);
    const nextTitle = portal ? portal.title : 'Speed Dial';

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

  const handleNewTab = (incognito: boolean) => {
    const { state } = createTab(tabsState, {
      url: BRAND_CONFIG.homeUri,
      isIncognito: incognito,
      isDesktopMode: prefs.defaultDesktopMode,
    });
    setTabsState(state);
    setMobileView('browser');
    if (incognito) notify('Incognito tab opened');
  };

  const handleCloseTab = (tabId: string) => {
    const { state, wipedLastIncognito } = closeTab(tabsState, tabId);
    setTabsState(state);
    if (wipedLastIncognito) {
      notify('Incognito session data wiped');
    }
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

  const handleClearAllBrowsingData = () => {
    setHistory([]);
    notify('History, cache & cookies cleared');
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

  return (
    <div className="min-h-screen bg-[#F8FAFC] dark:bg-black text-slate-900 dark:text-slate-100 flex flex-col">
      {/* Strict 3-Zone Top Bar */}
      <header className="sticky top-0 z-30 bg-white/90 dark:bg-[#0B0F17]/90 backdrop-blur-md border-b border-slate-200 dark:border-slate-800">
        <div className="max-w-7xl mx-auto px-4 lg:px-6 h-14 flex items-center justify-between gap-8">
          {/* Zone 1: Brand Wordmark */}
          <button
            type="button"
            onClick={() => {
              setMobileView('browser');
              setCompanionSection('overview');
            }}
            className="flex items-center gap-2.5 text-base font-bold tracking-tight text-slate-900 dark:text-white whitespace-nowrap shrink-0"
          >
            <NavAiLogo size={26} />
            <span>{BRAND_CONFIG.appName}</span>
          </button>

          {/* Zone 2: Concise Single-Line Nav Links */}
          <nav aria-label="Workspace navigation" className="hidden md:flex items-center gap-6 text-sm font-medium text-slate-600 dark:text-slate-300">
            <button
              type="button"
              onClick={() => setCompanionSection('overview')}
              className={`whitespace-nowrap shrink-0 hover:text-slate-900 dark:hover:text-white transition-colors ${
                companionSection === 'overview' ? 'text-slate-900 dark:text-white underline underline-offset-4' : ''
              }`}
            >
              v1.0.0 Audit Checklist
            </button>
            <button
              type="button"
              onClick={() => setCompanionSection('code')}
              className={`whitespace-nowrap shrink-0 hover:text-slate-900 dark:hover:text-white transition-colors ${
                companionSection === 'code' ? 'text-slate-900 dark:text-white underline underline-offset-4' : ''
              }`}
            >
              Android Files
            </button>
            <button
              type="button"
              onClick={() => setCompanionSection('guide')}
              className={`whitespace-nowrap shrink-0 hover:text-slate-900 dark:hover:text-white transition-colors ${
                companionSection === 'guide' ? 'text-slate-900 dark:text-white underline underline-offset-4' : ''
              }`}
            >
              Hindi APK Guide
            </button>
          </nav>

          {/* Zone 3: Single Primary Action */}
          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => handleNewTab(true)}
              className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B] text-xs font-semibold hover:opacity-90 transition-opacity whitespace-nowrap shrink-0"
            >
              <EyeOff className="w-3.5 h-3.5" />
              New Incognito
            </button>
          </div>
        </div>
      </header>

      {/* Mobile Compact Switcher (Browser vs Android Docs) */}
      <div className="lg:hidden px-4 pt-3">
        <div className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-slate-200/70 dark:bg-slate-900">
          <button
            type="button"
            onClick={() => setMobileView('browser')}
            className={`py-2 text-xs font-semibold rounded-lg ${
              mobileView === 'browser'
                ? 'bg-white dark:bg-slate-800 text-slate-900 dark:text-white shadow-xs'
                : 'text-slate-600 dark:text-slate-400'
            }`}
          >
            Interactive Browser
          </button>
          <button
            type="button"
            onClick={() => setMobileView('companion')}
            className={`py-2 text-xs font-semibold rounded-lg ${
              mobileView === 'companion'
                ? 'bg-white dark:bg-slate-800 text-slate-900 dark:text-white shadow-xs'
                : 'text-slate-600 dark:text-slate-400'
            }`}
          >
            Android Code &amp; Guide
          </button>
        </div>
      </div>

      {/* Main Responsive Workspace */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 lg:px-6 py-4 lg:py-8">
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
          {/* Dominant Anchor: Live Interactive NavAI Mobile Browser */}
          <section
            aria-label="Interactive NavAI Mobile Browser"
            className={`lg:col-span-5 flex justify-center ${
              mobileView === 'companion' ? 'hidden lg:flex' : 'flex'
            }`}
          >
            <div className="w-full max-w-[420px]">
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
                onNavigate={handleNavigate}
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

          {/* Companion Panel: Android Architecture, Real Files & Hindi APK Guide */}
          <section
            aria-label="Android Architecture and Build Guide"
            className={`lg:col-span-7 ${
              mobileView === 'browser' ? 'hidden lg:block' : 'block'
            }`}
          >
            <AndroidCompanionPanel
              activeSection={companionSection}
              onSectionChange={setCompanionSection}
              activeTab={activeTab}
              historyCount={history.length}
              bookmarkCount={bookmarks.length}
              blockedAdsTotal={blockedAdsTotal}
            />
          </section>
        </div>
      </main>
    </div>
  );
}
