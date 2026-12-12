import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Bookmark,
  ChevronDown,
  ChevronUp,
  Clock,
  Copy,
  Download,
  ExternalLink,
  EyeOff,
  FileArchive,
  FileText,
  Home,
  Library,
  Lock,
  Monitor,
  MousePointer2,
  Pencil,
  Plus,
  RefreshCw,
  RotateCcw,
  Search,
  Settings,
  Share2,
  Shield,
  ShieldBan,
  ShieldCheck,
  Sparkles,
  Square,
  Star,
  Trash2,
  X,
} from 'lucide-react';
import {
  BRAND_CONFIG,
  SEARCH_ENGINES,
  SearchEngineId,
  extractDisplayHost,
  isHomeUrl,
  unwrapSearchRedirectUrl,
} from '../core/urlUtils';
import { BrowserTab, HistoryItem, TabsState } from '../core/tabManager';
import {
  BookmarkItem,
  DownloadItem,
  SavedOfflinePage,
  SpeedDialItem,
  resolvePortalContent,
} from '../data/portalPages';
import {
  SharedAiAutomationState,
  addCosmeticBlockRule,
  splitConnectorsByLiveState,
} from '../core/aiAutomation';
import { SearchEngineLogo } from './SearchEngineIcons';
import { SiteFavicon } from './SiteFavicon';
import { AiAutomationHub } from './AiAutomationHub';
import { RtpsFormState, RtpsInteractiveForm, WebMcpState } from './McpConnectModal';
import { BrowserPrefsState } from './InteractiveBrowser';

interface DesktopBrowserProps {
  tabsState: TabsState;
  activeTab: BrowserTab;
  prefs: BrowserPrefsState;
  searchEngine: SearchEngineId;
  speedDial: SpeedDialItem[];
  bookmarks: BookmarkItem[];
  history: HistoryItem[];
  downloads: DownloadItem[];
  savedPages: SavedOfflinePage[];
  blockedAdsTotal: number;
  aiState: SharedAiAutomationState;
  mcp: WebMcpState;
  rtpsForm: RtpsFormState;
  customBlockedDomains: string[];
  onNavigate: (input: string) => void;
  onOpenUrlInNewTab: (rawInput: string, incognito: boolean, groupLabel?: string) => void;
  onGoHome: () => void;
  onBack: () => void;
  onForward: () => void;
  onReload: () => void;
  onNewTab: (incognito: boolean) => void;
  onSelectTab: (tabId: string) => void;
  onCloseTab: (tabId: string) => void;
  onChangeSearchEngine: (engine: SearchEngineId) => void;
  onToggleBookmark: () => void;
  onAddSpeedDial?: (title: string, url: string) => void;
  onUpdateSpeedDial?: (item: SpeedDialItem) => void;
  onDeleteSpeedDial?: (id: string) => void;
  onDeleteBookmark: (id: string) => void;
  onDeleteHistoryItem: (id: string) => void;
  onClearAllBrowsingData: () => void;
  onClearSpecificData?: (scope: 'history' | 'cache' | 'cookies' | 'all') => void;
  onTriggerDownload: (fileName: string, url: string) => void;
  onDeleteDownload: (id: string) => void;
  onSaveOfflineMhtml: () => void;
  onDeleteSavedPage: (id: string) => void;
  onUpdatePrefs: (patch: Partial<BrowserPrefsState>) => void;
  onUpdateAiState: (updater: (prev: SharedAiAutomationState) => SharedAiAutomationState) => void;
  onUpdateRtpsForm: (patch: Partial<RtpsFormState>) => void;
  onRunLivePointerDemo: () => void;
  onEmergencyStop: () => void;
  onCopyFormPrompt: () => void;
  onExecuteZeroMcpJson: (raw: string) => void;
  onAddBlockedDomain: (domain: string) => void;
  onRemoveBlockedDomain: (domain: string) => void;
  onNotify: (msg: string) => void;
}

const POPULAR_DESKTOP_QUICK_PINS = [
  { title: 'Google', url: 'https://www.google.com' },
  { title: 'Wikipedia', url: 'https://en.wikipedia.org' },
  { title: 'RTPS Bihar', url: 'https://serviceonline.bihar.gov.in' },
  { title: 'SSC Portal', url: 'https://ssc.gov.in' },
  { title: 'DigiLocker', url: 'https://www.digilocker.gov.in' },
  { title: 'Sarvam AI', url: 'https://www.sarvam.ai' },
  { title: 'ChatGPT', url: 'https://chatgpt.com' },
  { title: 'GitHub', url: 'https://github.com' },
] as const;

type DesktopDrawer = 'none' | 'library' | 'settings';
type LibraryTab = 'bookmarks' | 'history' | 'downloads' | 'saved';

export const DesktopBrowser: React.FC<DesktopBrowserProps> = ({
  tabsState,
  activeTab,
  prefs,
  searchEngine,
  speedDial,
  bookmarks,
  history,
  downloads,
  savedPages,
  blockedAdsTotal,
  aiState,
  mcp,
  rtpsForm,
  customBlockedDomains,
  onNavigate,
  onOpenUrlInNewTab,
  onGoHome,
  onBack,
  onForward,
  onReload,
  onNewTab,
  onSelectTab,
  onCloseTab,
  onChangeSearchEngine,
  onToggleBookmark,
  onAddSpeedDial,
  onUpdateSpeedDial,
  onDeleteSpeedDial,
  onDeleteBookmark,
  onDeleteHistoryItem,
  onClearAllBrowsingData,
  onClearSpecificData,
  onTriggerDownload,
  onDeleteDownload,
  onSaveOfflineMhtml,
  onDeleteSavedPage,
  onUpdatePrefs,
  onUpdateAiState,
  onUpdateRtpsForm,
  onRunLivePointerDemo,
  onEmergencyStop,
  onCopyFormPrompt,
  onExecuteZeroMcpJson,
  onAddBlockedDomain,
  onRemoveBlockedDomain,
  onNotify,
}) => {
  const [addressDraft, setAddressDraft] = useState('');
  const [isEditingUrl, setIsEditingUrl] = useState(false);
  const [homeQuery, setHomeQuery] = useState('');
  const [showEngineDropdown, setShowEngineDropdown] = useState(false);
  const [showQuickAiPopup, setShowQuickAiPopup] = useState(false);
  const [showAutomationPanel, setShowAutomationPanel] = useState(false);
  const [activeDrawer, setActiveDrawer] = useState<DesktopDrawer>('none');
  const [libraryTab, setLibraryTab] = useState<LibraryTab>('bookmarks');
  const [showFindBar, setShowFindBar] = useState(false);
  const [findQuery, setFindQuery] = useState('');
  const [findIndex, setFindIndex] = useState(0);
  const [speedDialEditor, setSpeedDialEditor] = useState<
    { mode: 'add' } | { mode: 'edit'; item: SpeedDialItem } | null
  >(null);
  const [sdTitleDraft, setSdTitleDraft] = useState('');
  const [sdUrlDraft, setSdUrlDraft] = useState('https://');
  const [contextLink, setContextLink] = useState<{
    title: string;
    url: string;
    elementSelector?: string;
  } | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [cursorCoords, setCursorCoords] = useState<{ x: number; y: number } | null>(null);

  const viewportRef = useRef<HTMLDivElement | null>(null);
  const findInputRef = useRef<HTMLInputElement | null>(null);

  const isHome = isHomeUrl(activeTab.url);
  const portal = isHome ? null : resolvePortalContent(activeTab.url);
  const canGoBack = activeTab.historyIndex > 0;
  const canGoForward = activeTab.historyIndex < activeTab.historyStack.length - 1;
  const isBookmarked = !isHome && bookmarks.some((b) => b.url === activeTab.url);
  const currentHost = isHome ? 'home.navai' : extractDisplayHost(activeTab.url).toLowerCase();

  const { connectedModels } = splitConnectorsByLiveState(aiState.connectors);
  const defaultAi =
    connectedModels.find((c) => c.id === aiState.defaultConnectorId) ?? connectedModels[0] ?? null;

  const blockedRulesForHost = useMemo(
    () =>
      (aiState.customCosmeticRules || []).filter(
        (r) => r.host.toLowerCase() === currentHost
      ),
    [aiState.customCosmeticRules, currentHost]
  );

  const isElementBlocked = (selector: string) =>
    blockedRulesForHost.some((r) => r.selector === selector);

  // Count Find-in-Page matches cleanly
  const findMatchCount = useMemo(() => {
    const q = findQuery.trim().toLowerCase();
    if (!q || !portal) return 0;
    const corpus = [
      portal.heading,
      portal.subheading,
      ...(portal.searchResults || []).map((r) => `${r.title} ${r.displayUrl} ${r.snippet}`),
      ...portal.sections.map((s) => `${s.title} ${s.body}`),
    ]
      .join(' ')
      .toLowerCase();
    let count = 0;
    let idx = 0;
    while (true) {
      const found = corpus.indexOf(q, idx);
      if (found === -1) break;
      count += 1;
      idx = found + q.length;
    }
    return count;
  }, [findQuery, portal]);

  // Keyboard shortcuts (Ctrl+F, Ctrl+D, Ctrl+H, Ctrl+J, Esc)
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const mod = e.ctrlKey || e.metaKey;
      const key = e.key.toLowerCase();
      if (mod && key === 'f') {
        e.preventDefault();
        setShowFindBar(true);
        window.setTimeout(() => findInputRef.current?.focus(), 20);
      } else if (mod && key === 'd') {
        e.preventDefault();
        if (!isHome) onToggleBookmark();
      } else if (mod && key === 'h') {
        e.preventDefault();
        setLibraryTab('history');
        setActiveDrawer('library');
      } else if (mod && key === 'j') {
        e.preventDefault();
        setLibraryTab('downloads');
        setActiveDrawer('library');
      } else if (e.key === 'Escape') {
        setShowFindBar(false);
        setShowQuickAiPopup(false);
        setShowEngineDropdown(false);
        setContextLink(null);
        setPreviewUrl(null);
        setSpeedDialEditor(null);
        setActiveDrawer('none');
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [isHome, onToggleBookmark]);

  // Reset Find-in-Page bar on tab or URL change
  useEffect(() => {
    setFindIndex(0);
  }, [activeTab.id, activeTab.url, findQuery]);

  // Track active AI target element for smooth animated Cyan Cursor Arrow
  useEffect(() => {
    const targetField = mcp.activeFieldId || mcp.humanPause?.fieldId;
    if (!targetField || !viewportRef.current) {
      setCursorCoords(null);
      return;
    }
    const updatePosition = () => {
      const container = viewportRef.current;
      const el = container?.querySelector(`#rtps-${targetField}`) as HTMLElement | null;
      if (!container || !el) return;
      const cRect = container.getBoundingClientRect();
      const eRect = el.getBoundingClientRect();
      const x = Math.max(16, eRect.left - cRect.left + Math.min(eRect.width * 0.65, 180));
      const y = Math.max(16, eRect.top - cRect.top + container.scrollTop + eRect.height * 0.5);
      setCursorCoords({ x, y });
    };
    const raf = window.requestAnimationFrame(updatePosition);
    const timer = window.setTimeout(updatePosition, 80);
    return () => {
      window.cancelAnimationFrame(raf);
      window.clearTimeout(timer);
    };
  }, [mcp.activeFieldId, mcp.humanPause?.fieldId, activeTab.url, showAutomationPanel]);

  const highlightCounter = { current: 0 };
  const activeHighlightIndex = findMatchCount > 0 ? findIndex % findMatchCount : -1;

  const highlightText = (text: string) => {
    const q = findQuery.trim();
    if (!showFindBar || !q) return text;
    const escaped = q.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    const parts = text.split(new RegExp(`(${escaped})`, 'gi'));
    return parts.map((part, idx) => {
      if (part.toLowerCase() === q.toLowerCase()) {
        const occ = highlightCounter.current++;
        const isCurrent = occ === activeHighlightIndex;
        return (
          <mark
            key={idx}
            className={
              isCurrent
                ? 'bg-amber-400 text-slate-950 ring-2 ring-cyan-500 rounded px-0.5 font-semibold'
                : 'bg-amber-200 text-slate-900 rounded px-0.5'
            }
          >
            {part}
          </mark>
        );
      }
      return part;
    });
  };

  const submitUrl = (raw: string) => {
    const clean = unwrapSearchRedirectUrl(raw.trim());
    if (!clean) return;
    setShowAutomationPanel(false);
    setShowQuickAiPopup(false);
    setActiveDrawer('none');
    onNavigate(clean);
    setIsEditingUrl(false);
  };

  const handleShareLink = async (title: string, url: string) => {
    if (typeof navigator !== 'undefined' && typeof navigator.share === 'function') {
      try {
        await navigator.share({ title, url });
        onNotify('Shared link');
        return;
      } catch {
        // Fallback to clipboard copy if share sheet dismissed or blocked
      }
    }
    navigator.clipboard?.writeText(url)?.catch?.(() => {});
    onNotify('Share link copied to clipboard');
  };

  const handleBlockElement = (title: string, url: string, explicitSelector?: string) => {
    const host = isHomeUrl(url) ? 'home.navai' : extractDisplayHost(url).toLowerCase();
    const selector = explicitSelector || `section:${title}`;
    onUpdateAiState((prev) => ({
      ...prev,
      customCosmeticRules: addCosmeticBlockRule(prev.customCosmeticRules || [], host, selector),
    }));
    onNotify(`Blocked "${title}" on ${host}`);
  };

  const handleRestoreBlockedForHost = () => {
    onUpdateAiState((prev) => ({
      ...prev,
      customCosmeticRules: (prev.customCosmeticRules || []).filter(
        (r) => r.host.toLowerCase() !== currentHost
      ),
    }));
    onNotify(`Restored hidden elements on ${currentHost}`);
  };

  return (
    <div
      data-testid="pc-desktop-browser"
      className="w-full rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0B111C] text-slate-900 dark:text-slate-100 shadow-lg overflow-hidden flex flex-col min-h-[660px]"
    >
      {/* 1. Desktop Tab Strip */}
      <div className="bg-[#DFF4FB] dark:bg-[#092230] px-3 pt-2 flex items-center gap-2 border-b border-sky-200/80 dark:border-sky-900/60">
        <div className="flex items-center gap-1 flex-1 min-w-0 overflow-x-auto">
          {tabsState.tabs.map((tab) => {
            const active = tab.id === activeTab.id;
            return (
              <div
                key={tab.id}
                className={`group flex items-center gap-2 h-9 px-3 rounded-t-xl max-w-[200px] min-w-[110px] border border-b-0 transition-colors ${
                  active
                    ? tab.isIncognito
                      ? 'bg-[#1D172B] text-violet-100 border-violet-500/40'
                      : 'bg-white dark:bg-[#0F172A] text-[#0284C7] dark:text-[#00D4FF] border-sky-200 dark:border-slate-700 font-semibold'
                    : 'bg-white/55 dark:bg-slate-900/45 text-slate-600 dark:text-slate-300 border-transparent hover:bg-white/80'
                }`}
              >
                <button
                  type="button"
                  onClick={() => {
                    onSelectTab(tab.id);
                    setShowAutomationPanel(false);
                  }}
                  className="flex-1 min-w-0 text-left text-xs truncate flex items-center gap-1.5"
                >
                  {!isHomeUrl(tab.url) && (
                    <SiteFavicon url={tab.url} label={tab.title} size={16} roundedClass="rounded" />
                  )}
                  <span className="truncate">
                    {tab.isIncognito ? 'Private · ' : ''}
                    {tab.title}
                  </span>
                </button>
                <button
                  type="button"
                  aria-label={`Close desktop tab ${tab.title}`}
                  onClick={() => onCloseTab(tab.id)}
                  className="w-5 h-5 rounded hover:bg-slate-500/20 flex items-center justify-center shrink-0"
                >
                  <X className="w-3 h-3" />
                </button>
              </div>
            );
          })}
          <button
            type="button"
            onClick={() => onNewTab(false)}
            aria-label="New Desktop Tab"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-white/60 dark:hover:bg-slate-800 shrink-0"
          >
            <Plus className="w-4 h-4" />
          </button>
        </div>

        <div className="flex items-center gap-1.5 pb-1 shrink-0">
          <button
            type="button"
            onClick={() => onNewTab(true)}
            className="px-2.5 py-1 rounded-lg bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B] text-[11px] font-semibold flex items-center gap-1 whitespace-nowrap"
          >
            <EyeOff className="w-3.5 h-3.5" />
            Private
          </button>
        </div>
      </div>

      {/* 2. Desktop Top Omnibox Toolbar */}
      <div className="px-3 py-2 bg-white dark:bg-[#0F172A] border-b border-slate-200 dark:border-slate-800 flex items-center gap-1.5 flex-wrap lg:flex-nowrap">
        <div className="flex items-center gap-1 shrink-0">
          <button
            type="button"
            disabled={!canGoBack}
            onClick={onBack}
            aria-label="Desktop Back"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800 disabled:opacity-35"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <button
            type="button"
            disabled={!canGoForward}
            onClick={onForward}
            aria-label="Desktop Forward"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800 disabled:opacity-35"
          >
            <ArrowRight className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={onReload}
            aria-label="Desktop Reload"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <RefreshCw className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            onClick={() => {
              setShowAutomationPanel(false);
              setActiveDrawer('none');
              onGoHome();
            }}
            aria-label="Desktop Home"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            <Home className="w-4 h-4" />
          </button>
        </div>

        {/* Omnibox + 7 SVG Search Switcher + Bookmark Star + Sparkles */}
        <div className="relative flex-1 min-w-[200px] h-9 px-2 rounded-full border border-slate-300 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 flex items-center gap-1.5">
          <div className="relative shrink-0">
            <button
              type="button"
              data-testid="pc-engine-switcher"
              onClick={() => setShowEngineDropdown((v) => !v)}
              aria-label="Switch PC search engine"
              className="h-7 px-1.5 rounded-full bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 flex items-center gap-1"
            >
              <SearchEngineLogo engine={searchEngine} size={15} />
              <ChevronDown className="w-3 h-3 opacity-60" />
            </button>
            {showEngineDropdown && (
              <div className="absolute left-0 top-9 z-40 w-48 rounded-2xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#0F172A] shadow-xl p-1.5 space-y-0.5">
                {(Object.keys(SEARCH_ENGINES) as SearchEngineId[]).map((id) => (
                  <button
                    key={id}
                    type="button"
                    onClick={() => {
                      onChangeSearchEngine(id);
                      setShowEngineDropdown(false);
                      onNotify(`Search Engine: ${SEARCH_ENGINES[id].label}`);
                    }}
                    className={`w-full flex items-center gap-2 px-2.5 py-1.5 rounded-xl text-xs ${
                      searchEngine === id
                        ? 'bg-sky-50 dark:bg-sky-900/40 text-[#0284C7] dark:text-[#00D4FF] font-semibold'
                        : 'hover:bg-slate-100 dark:hover:bg-slate-800'
                    }`}
                  >
                    <SearchEngineLogo engine={id} size={16} />
                    <span>{SEARCH_ENGINES[id].label}</span>
                  </button>
                ))}
              </div>
            )}
          </div>

          <form
            className="flex-1 min-w-0 flex items-center"
            onSubmit={(e) => {
              e.preventDefault();
              submitUrl(addressDraft);
            }}
          >
            <Lock className="w-3.5 h-3.5 text-emerald-500 mr-1.5 shrink-0" />
            <input
              type="text"
              aria-label="Desktop address bar"
              value={isEditingUrl ? addressDraft : isHome ? '' : activeTab.url}
              onFocus={() => {
                setAddressDraft(isHome ? '' : activeTab.url);
                setIsEditingUrl(true);
              }}
              onBlur={() => setIsEditingUrl(false)}
              onChange={(e) => setAddressDraft(e.target.value)}
              placeholder={`Search ${SEARCH_ENGINES[searchEngine].label} or enter URL…`}
              className="w-full bg-transparent text-xs outline-none"
            />
          </form>

          {!isHome && (
            <button
              type="button"
              data-testid="pc-bookmark-btn"
              onClick={onToggleBookmark}
              aria-label={isBookmarked ? 'Remove desktop bookmark' : 'Bookmark current desktop page'}
              className="w-7 h-7 rounded-full flex items-center justify-center hover:bg-slate-200/70 dark:hover:bg-slate-800 shrink-0"
            >
              <Star
                className={`w-3.5 h-3.5 ${
                  isBookmarked ? 'fill-amber-400 text-amber-500' : 'text-slate-500'
                }`}
              />
            </button>
          )}

          <button
            type="button"
            data-testid="pc-sparkles-btn"
            onClick={() => setShowQuickAiPopup((v) => !v)}
            aria-label="Quick AI Status"
            className={`h-7 px-2.5 rounded-full text-[11px] font-semibold flex items-center gap-1 shrink-0 ${
              aiState.bridgeReachable
                ? 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300'
                : 'bg-sky-500/15 text-[#0284C7] dark:text-[#00D4FF]'
            }`}
          >
            <Sparkles className="w-3.5 h-3.5" />
            <span>AI</span>
          </button>
        </div>

        {/* Desktop Utility Buttons: AdBlock Shield, Find, Library, Settings, AI Automation */}
        <div className="flex items-center gap-1 shrink-0">
          <button
            type="button"
            data-testid="pc-adblock-btn"
            onClick={() => {
              const next = !(prefs.adBlockEnabled ?? true);
              onUpdatePrefs({ adBlockEnabled: next });
              onNotify(next ? 'Offline AdBlock Shield enabled' : 'Offline AdBlock Shield paused');
            }}
            aria-label="Toggle Desktop AdBlock Shield"
            className={`h-8 px-2 rounded-lg text-[11px] font-semibold flex items-center gap-1 border ${
              (prefs.adBlockEnabled ?? true)
                ? 'border-emerald-500/40 bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
                : 'border-slate-300 dark:border-slate-700 text-slate-500'
            }`}
          >
            {(prefs.adBlockEnabled ?? true) ? (
              <ShieldCheck className="w-3.5 h-3.5" />
            ) : (
              <Shield className="w-3.5 h-3.5" />
            )}
            <span>{blockedAdsTotal}</span>
          </button>

          <button
            type="button"
            data-testid="pc-find-btn"
            onClick={() => {
              setShowFindBar((v) => !v);
              window.setTimeout(() => findInputRef.current?.focus(), 20);
            }}
            aria-label="Find in Page"
            className={`w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800 ${
              showFindBar ? 'bg-sky-500/15 text-[#0284C7]' : ''
            }`}
          >
            <Search className="w-3.5 h-3.5" />
          </button>

          <button
            type="button"
            data-testid="pc-library-btn"
            onClick={() => setActiveDrawer((d) => (d === 'library' ? 'none' : 'library'))}
            aria-label="Desktop Library"
            className={`w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800 ${
              activeDrawer === 'library' ? 'bg-sky-500/15 text-[#0284C7]' : ''
            }`}
          >
            <Library className="w-4 h-4" />
          </button>

          <button
            type="button"
            data-testid="pc-settings-btn"
            onClick={() => setActiveDrawer((d) => (d === 'settings' ? 'none' : 'settings'))}
            aria-label="Desktop Settings"
            className={`w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800 ${
              activeDrawer === 'settings' ? 'bg-sky-500/15 text-[#0284C7]' : ''
            }`}
          >
            <Settings className="w-4 h-4" />
          </button>

          <button
            type="button"
            data-testid="pc-ai-automation-btn"
            onClick={() => {
              setShowQuickAiPopup(false);
              setActiveDrawer('none');
              setShowAutomationPanel((v) => !v);
            }}
            className="h-8 px-2.5 rounded-xl border border-sky-300 dark:border-sky-700 bg-sky-50 dark:bg-sky-900/30 text-[#0284C7] dark:text-[#00D4FF] text-xs font-semibold flex items-center gap-1.5 whitespace-nowrap shrink-0"
          >
            <Sparkles className="w-3.5 h-3.5" />
            AI Automation
          </button>
        </div>
      </div>

      {/* Find-in-Page Bar (Ctrl+F) */}
      {showFindBar && (
        <div
          data-testid="pc-find-bar"
          className="px-4 py-2 bg-slate-100 dark:bg-slate-900 border-b border-slate-200 dark:border-slate-800 flex items-center gap-2 text-xs"
        >
          <Search className="w-3.5 h-3.5 text-slate-500 shrink-0" />
          <input
            ref={findInputRef}
            type="text"
            aria-label="Find in desktop page"
            value={findQuery}
            onChange={(e) => {
              setFindQuery(e.target.value);
              setFindIndex(0);
            }}
            placeholder="Find text on current page…"
            className="flex-1 bg-white dark:bg-[#0F172A] h-7 px-2.5 rounded-lg border border-slate-300 dark:border-slate-700 outline-none text-xs"
          />
          <span data-testid="pc-find-count" className="text-[11px] font-mono text-slate-500 shrink-0 tabular-nums">
            {findQuery.trim() && findMatchCount > 0
              ? `${(findIndex % findMatchCount) + 1}/${findMatchCount}`
              : '0/0'}
          </span>
          <button
            type="button"
            disabled={findMatchCount === 0}
            aria-label="Previous desktop find match"
            onClick={() =>
              setFindIndex((i) => (i - 1 + Math.max(1, findMatchCount)) % Math.max(1, findMatchCount))
            }
            className="p-1 rounded hover:bg-slate-200 dark:hover:bg-slate-800 disabled:opacity-35"
          >
            <ChevronUp className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            disabled={findMatchCount === 0}
            aria-label="Next desktop find match"
            onClick={() => setFindIndex((i) => (i + 1) % Math.max(1, findMatchCount))}
            className="p-1 rounded hover:bg-slate-200 dark:hover:bg-slate-800 disabled:opacity-35"
          >
            <ChevronDown className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            aria-label="Close find bar"
            onClick={() => {
              setShowFindBar(false);
              setFindQuery('');
              setFindIndex(0);
            }}
            className="p-1 rounded hover:bg-slate-200 dark:hover:bg-slate-800"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      )}

      {/* Live Pointer / AI Status Bar */}
      {(mcp.connected || mcp.isSimulating || mcp.humanPause) && (
        <div className="px-4 py-2 bg-[#0369A1] text-white text-xs flex items-center justify-between gap-2">
          <div className="flex items-center gap-2 min-w-0">
            <MousePointer2 className="w-3.5 h-3.5 text-cyan-200 shrink-0" />
            <span className="truncate font-medium">
              {mcp.humanPause?.message || mcp.liveActionMessage || 'Desktop AI Automation Ready'}
            </span>
          </div>
          <button
            type="button"
            onClick={onEmergencyStop}
            className="px-2.5 py-1 rounded-lg bg-red-600 hover:bg-red-500 text-white text-[11px] font-bold flex items-center gap-1 shrink-0"
          >
            <Square className="w-2.5 h-2.5 fill-current" />
            STOP AI
          </button>
        </div>
      )}

      {/* 3. Main Desktop Content Viewport */}
      <div
        ref={viewportRef}
        className="relative flex-1 overflow-y-auto bg-[#F8FAFC] dark:bg-[#0B111C]"
      >
        {/* Smooth Animated Gliding Cyan AI Cursor Arrow */}
        {cursorCoords && (mcp.isSimulating || mcp.humanPause) && (
          <div
            data-testid="desktop-ai-cursor"
            style={{
              left: `${cursorCoords.x}px`,
              top: `${cursorCoords.y}px`,
              transition: 'left 360ms cubic-bezier(0.22, 1, 0.36, 1), top 360ms cubic-bezier(0.22, 1, 0.36, 1)',
            }}
            className="pointer-events-none absolute z-40 -translate-x-1 -translate-y-1 flex items-start gap-1.5"
          >
            <div className="w-7 h-7 rounded-full bg-[#00D4FF]/25 ring-2 ring-[#00D4FF] flex items-center justify-center shadow-lg">
              <MousePointer2 className="w-4 h-4 text-[#0284C7] dark:text-[#00D4FF] fill-[#00D4FF]" />
            </div>
            <span className="px-2 py-0.5 rounded-full bg-[#091524] border border-cyan-400/70 text-[#00D4FF] text-[10px] font-bold shadow-md whitespace-nowrap">
              {mcp.humanPause ? 'Paused for Human' : 'NavAI Cursor'}
            </span>
          </div>
        )}

        {/* Sparkles Quick Status Popover (with Active AI Radio Switcher + STOP) */}
        {showQuickAiPopup && (
          <div
            role="dialog"
            aria-label="Quick AI Bridge Status"
            className="absolute right-4 top-3 z-40 w-80 max-w-[calc(100%-2rem)] rounded-2xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#0F172A] shadow-2xl p-4 space-y-3"
          >
            <div className="flex items-center justify-between">
              <h4 className="text-xs font-bold flex items-center gap-1.5">
                <Sparkles className="w-3.5 h-3.5 text-[#0284C7]" />
                Quick AI Status
              </h4>
              <button
                type="button"
                aria-label="Close Quick AI Status"
                onClick={() => setShowQuickAiPopup(false)}
                className="w-6 h-6 rounded-full hover:bg-slate-100 dark:hover:bg-slate-800 flex items-center justify-center"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>

            <p className="text-xs text-slate-600 dark:text-slate-400">
              Bridge:{' '}
              <strong className={aiState.bridgeReachable ? 'text-emerald-600' : ''}>
                {aiState.bridgeReachable ? 'Connected & Live' : 'Offline (Manual Connect)'}
              </strong>{' '}
              · Active AI: <strong>{defaultAi ? defaultAi.label : 'None Connected'}</strong>
            </p>

            {connectedModels.length > 0 && (
              <div className="space-y-1.5">
                <p className="text-[10.5px] font-bold uppercase tracking-wide text-slate-500">
                  Switch Active AI Model
                </p>
                {connectedModels.map((model) => {
                  const selected = model.id === (defaultAi?.id || '');
                  return (
                    <button
                      key={model.id}
                      type="button"
                      onClick={() => {
                        onUpdateAiState((prev) => ({ ...prev, defaultConnectorId: model.id }));
                        onNotify(`Default AI switched to ${model.label}`);
                      }}
                      className={`w-full flex items-center justify-between px-2.5 py-1.5 rounded-xl border text-xs ${
                        selected
                          ? 'border-emerald-500 bg-emerald-500/10 font-semibold text-emerald-700 dark:text-emerald-300'
                          : 'border-slate-200 dark:border-slate-800 hover:bg-slate-50 dark:hover:bg-slate-900'
                      }`}
                    >
                      <span className="truncate">{model.label}</span>
                      <span className="text-[10px] font-mono">{selected ? 'Active' : 'Use'}</span>
                    </button>
                  );
                })}
              </div>
            )}

            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => {
                  setShowQuickAiPopup(false);
                  setShowAutomationPanel(true);
                }}
                className="flex-1 py-2 rounded-xl bg-[#0284C7] text-white text-xs font-semibold"
              >
                Open AI Automation
              </button>
              <button
                type="button"
                onClick={() => {
                  setShowQuickAiPopup(false);
                  onRunLivePointerDemo();
                }}
                className="px-3 py-2 rounded-xl border border-slate-300 dark:border-slate-700 text-xs font-semibold"
              >
                Live Demo
              </button>
            </div>

            {(mcp.isSimulating || mcp.humanPause || mcp.connected) && (
              <button
                type="button"
                onClick={() => {
                  onEmergencyStop();
                  setShowQuickAiPopup(false);
                }}
                className="w-full py-2 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs font-bold flex items-center justify-center gap-1.5"
              >
                <Square className="w-3 h-3 fill-current" />
                Emergency STOP AI
              </button>
            )}
          </div>
        )}

        {/* Library Drawer (Bookmarks / History / Downloads / Saved MHTML) */}
        {activeDrawer === 'library' && (
          <div
            role="dialog"
            aria-label="Desktop Browser Library"
            data-testid="pc-library-drawer"
            className="absolute right-4 top-3 z-40 w-[380px] max-w-[calc(100%-2rem)] rounded-2xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#0F172A] shadow-2xl p-4 space-y-3"
          >
            <div className="flex items-center justify-between">
              <h4 className="text-xs font-bold flex items-center gap-1.5">
                <Library className="w-4 h-4 text-[#0284C7]" />
                Library
              </h4>
              <button
                type="button"
                aria-label="Close Library"
                onClick={() => setActiveDrawer('none')}
                className="p-1 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>

            <div className="grid grid-cols-4 gap-1 p-1 rounded-xl bg-slate-100 dark:bg-slate-800 text-[11px] font-semibold">
              {(
                [
                  ['bookmarks', 'Bookmarks', Bookmark],
                  ['history', 'History', Clock],
                  ['downloads', 'Downloads', Download],
                  ['saved', 'Offline', FileArchive],
                ] as const
              ).map(([id, label]) => (
                <button
                  key={id}
                  type="button"
                  onClick={() => setLibraryTab(id)}
                  className={`py-1.5 rounded-lg transition-colors ${
                    libraryTab === id
                      ? 'bg-white dark:bg-slate-900 text-[#0284C7] dark:text-[#00D4FF] shadow-xs'
                      : 'opacity-70'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            <div className="max-h-72 overflow-y-auto space-y-2 text-xs">
              {libraryTab === 'bookmarks' && (
                <>
                  {bookmarks.length > 0 && (
                    <div className="flex justify-end">
                      <button
                        type="button"
                        data-testid="pc-export-bookmarks-btn"
                        onClick={() => {
                          const jsonText = JSON.stringify(bookmarks, null, 2);
                          navigator.clipboard?.writeText(jsonText)?.catch?.(() => {});
                          try {
                            const blob = new Blob([jsonText], { type: 'application/json' });
                            const url = URL.createObjectURL(blob);
                            const a = document.createElement('a');
                            a.href = url;
                            a.download = 'navai-bookmarks.json';
                            a.click();
                            URL.revokeObjectURL(url);
                          } catch {
                            // Ignore Blob/download block in constrained contexts
                          }
                          onNotify(`Exported ${bookmarks.length} bookmarks (.json)`);
                        }}
                        className="text-[11px] font-semibold text-[#0284C7] dark:text-[#00D4FF] hover:underline flex items-center gap-1"
                      >
                        <Download className="w-3 h-3" />
                        Export Bookmarks (.json)
                      </button>
                    </div>
                  )}
                  {bookmarks.length === 0 ? (
                    <p className="text-slate-500 py-4 text-center">No bookmarks saved yet.</p>
                  ) : (
                    bookmarks.map((b) => (
                      <div
                        key={b.id}
                        className="p-2 rounded-xl border border-slate-200 dark:border-slate-800 flex items-center justify-between gap-2"
                      >
                        <button
                          type="button"
                          onClick={() => submitUrl(b.url)}
                          className="min-w-0 text-left flex-1 flex items-center gap-2"
                        >
                          <SiteFavicon url={b.url} label={b.title} size={28} roundedClass="rounded-lg" />
                          <div className="min-w-0 flex-1">
                            <p className="font-semibold truncate">{b.title}</p>
                            <p className="text-[10.5px] font-mono text-slate-500 truncate">{b.url}</p>
                          </div>
                        </button>
                        <button
                          type="button"
                          aria-label={`Delete bookmark ${b.title}`}
                          onClick={() => onDeleteBookmark(b.id)}
                          className="p-1 text-red-500 hover:bg-red-500/10 rounded"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))
                  )}
                </>
              )}

              {libraryTab === 'history' && (
                <>
                  {history.length > 0 && (
                    <div className="flex justify-end">
                      <button
                        type="button"
                        onClick={onClearAllBrowsingData}
                        className="text-[11px] font-semibold text-red-600 hover:underline"
                      >
                        Clear History
                      </button>
                    </div>
                  )}
                  {history.length === 0 ? (
                    <p className="text-slate-500 py-4 text-center">No browsing history yet.</p>
                  ) : (
                    history.slice(0, 20).map((h) => (
                      <div
                        key={h.id}
                        className="p-2 rounded-xl border border-slate-200 dark:border-slate-800 flex items-center justify-between gap-2"
                      >
                        <button
                          type="button"
                          onClick={() => submitUrl(h.url)}
                          className="min-w-0 text-left flex-1 flex items-center gap-2"
                        >
                          <SiteFavicon url={h.url} label={h.title} size={26} roundedClass="rounded-lg" />
                          <div className="min-w-0 flex-1">
                            <p className="font-semibold truncate">{h.title}</p>
                            <p className="text-[10.5px] font-mono text-slate-500 truncate">{h.url}</p>
                          </div>
                        </button>
                        <button
                          type="button"
                          aria-label={`Delete history ${h.title}`}
                          onClick={() => onDeleteHistoryItem(h.id)}
                          className="p-1 text-red-500 hover:bg-red-500/10 rounded"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))
                  )}
                </>
              )}

              {libraryTab === 'downloads' && (
                <>
                  {downloads.length === 0 ? (
                    <p className="text-slate-500 py-4 text-center">No downloads yet.</p>
                  ) : (
                    downloads.map((d) => (
                      <div
                        key={d.id}
                        className="p-2 rounded-xl border border-slate-200 dark:border-slate-800 flex items-center justify-between gap-2"
                      >
                        <div className="min-w-0 flex-1">
                          <p className="font-semibold truncate">{d.fileName}</p>
                          <p className="text-[10.5px] text-slate-500 truncate">
                            {d.status} · {d.sizeLabel}
                          </p>
                        </div>
                        <button
                          type="button"
                          aria-label={`Delete download ${d.fileName}`}
                          onClick={() => onDeleteDownload(d.id)}
                          className="p-1 text-red-500 hover:bg-red-500/10 rounded"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))
                  )}
                </>
              )}

              {libraryTab === 'saved' && (
                <>
                  {!isHome && (
                    <button
                      type="button"
                      onClick={onSaveOfflineMhtml}
                      className="w-full py-1.5 rounded-xl bg-[#0284C7] text-white text-[11px] font-semibold"
                    >
                      Save Current Page Offline (.mhtml)
                    </button>
                  )}
                  {savedPages.length === 0 ? (
                    <p className="text-slate-500 py-4 text-center">No offline MHTML pages saved.</p>
                  ) : (
                    savedPages.map((p) => (
                      <div
                        key={p.id}
                        className="p-2 rounded-xl border border-slate-200 dark:border-slate-800 flex items-center justify-between gap-2"
                      >
                        <button
                          type="button"
                          onClick={() => submitUrl(p.sourceUrl)}
                          className="min-w-0 text-left flex-1"
                        >
                          <p className="font-semibold truncate">{p.title}</p>
                          <p className="text-[10.5px] font-mono text-slate-500 truncate">
                            {p.fileName}
                          </p>
                        </button>
                        <button
                          type="button"
                          aria-label={`Delete saved page ${p.title}`}
                          onClick={() => onDeleteSavedPage(p.id)}
                          className="p-1 text-red-500 hover:bg-red-500/10 rounded"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))
                  )}
                </>
              )}
            </div>
          </div>
        )}

        {/* Settings Drawer */}
        {activeDrawer === 'settings' && (
          <div
            role="dialog"
            aria-label="Desktop Browser Settings"
            data-testid="pc-settings-drawer"
            className="absolute right-4 top-3 z-40 w-80 max-w-[calc(100%-2rem)] rounded-2xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#0F172A] shadow-2xl p-4 space-y-3 text-xs"
          >
            <div className="flex items-center justify-between">
              <h4 className="font-bold flex items-center gap-1.5">
                <Settings className="w-4 h-4 text-[#0284C7]" />
                Desktop Settings
              </h4>
              <button
                type="button"
                aria-label="Close Settings"
                onClick={() => setActiveDrawer('none')}
                className="p-1 rounded-lg hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </div>

            <button
              type="button"
              onClick={() => {
                setActiveDrawer('none');
                setShowAutomationPanel(true);
              }}
              className="w-full p-2.5 rounded-xl bg-sky-50 dark:bg-sky-900/30 border border-sky-200 dark:border-sky-800 text-left flex items-center justify-between"
            >
              <div>
                <p className="font-bold text-[#0284C7] dark:text-[#00D4FF]">AI Automation &amp; Custom APIs</p>
                <p className="text-[10.5px] text-slate-500">Cloudflare Bridge, Grok, Sarvam, Custom APIs</p>
              </div>
              <Sparkles className="w-4 h-4 text-[#0284C7]" />
            </button>

            <div className="space-y-2.5 pt-1">
              <label className="flex items-center justify-between gap-2">
                <span>Search Engine</span>
                <select
                  aria-label="Desktop Search Engine"
                  value={searchEngine}
                  onChange={(e) => onChangeSearchEngine(e.target.value as SearchEngineId)}
                  className="h-7 px-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-xs"
                >
                  {(Object.keys(SEARCH_ENGINES) as SearchEngineId[]).map((id) => (
                    <option key={id} value={id}>
                      {SEARCH_ENGINES[id].label}
                    </option>
                  ))}
                </select>
              </label>

              <label className="flex items-center justify-between gap-2">
                <span>Theme Mode</span>
                <select
                  aria-label="Desktop Theme Mode"
                  value={prefs.themeMode}
                  onChange={(e) =>
                    onUpdatePrefs({ themeMode: e.target.value as BrowserPrefsState['themeMode'] })
                  }
                  className="h-7 px-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-xs"
                >
                  <option value="LIGHT">Light</option>
                  <option value="OLED_DARK">OLED Dark</option>
                  <option value="SYSTEM">System</option>
                </select>
              </label>

              <label className="flex items-center justify-between">
                <span>Always Use HTTPS</span>
                <input
                  type="checkbox"
                  aria-label="Desktop Always Use HTTPS"
                  checked={prefs.alwaysUseHttps ?? true}
                  onChange={(e) => onUpdatePrefs({ alwaysUseHttps: e.target.checked })}
                />
              </label>

              <label className="flex items-center justify-between">
                <span>Stop External App Redirects</span>
                <input
                  type="checkbox"
                  aria-label="Desktop Stop External App Redirects"
                  checked={prefs.stopAppRedirects ?? true}
                  onChange={(e) => onUpdatePrefs({ stopAppRedirects: e.target.checked })}
                />
              </label>

              <label className="flex items-center justify-between">
                <span>Offline AdBlock Shield</span>
                <input
                  type="checkbox"
                  checked={prefs.adBlockEnabled ?? true}
                  onChange={(e) => onUpdatePrefs({ adBlockEnabled: e.target.checked })}
                />
              </label>

              <label className="flex items-center justify-between">
                <span>Save Browsing History</span>
                <input
                  type="checkbox"
                  checked={prefs.saveHistoryEnabled}
                  onChange={(e) => onUpdatePrefs({ saveHistoryEnabled: e.target.checked })}
                />
              </label>

              <div className="pt-2 border-t border-slate-200 dark:border-slate-800 space-y-1.5">
                <p className="text-[11px] font-bold text-slate-500">Clear Browsing Data</p>
                <div className="grid grid-cols-2 gap-1.5">
                  <button
                    type="button"
                    onClick={() =>
                      onClearSpecificData
                        ? onClearSpecificData('history')
                        : onClearAllBrowsingData()
                    }
                    className="py-1.5 px-2 rounded-lg border border-slate-300 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800 text-[11px] font-semibold"
                  >
                    Clear History
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      onClearSpecificData
                        ? onClearSpecificData('cookies')
                        : onNotify('Cookies cleared')
                    }
                    className="py-1.5 px-2 rounded-lg border border-slate-300 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800 text-[11px] font-semibold"
                  >
                    Clear Cookies
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      onClearSpecificData
                        ? onClearSpecificData('cache')
                        : onNotify('Cache cleared')
                    }
                    className="py-1.5 px-2 rounded-lg border border-slate-300 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800 text-[11px] font-semibold"
                  >
                    Clear Cache
                  </button>
                  <button
                    type="button"
                    onClick={() =>
                      onClearSpecificData
                        ? onClearSpecificData('all')
                        : onClearAllBrowsingData()
                    }
                    className="py-1.5 px-2 rounded-lg bg-red-600 text-white hover:bg-red-500 text-[11px] font-semibold"
                  >
                    Clear All Data
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}

        {showAutomationPanel ? (
          <div className="max-w-4xl mx-auto">
            <AiAutomationHub
              activeTabUrl={activeTab.url}
              activeTabIncognito={activeTab.isIncognito}
              aiState={aiState}
              customBlockedDomains={customBlockedDomains}
              onBack={() => setShowAutomationPanel(false)}
              onUpdateAiState={onUpdateAiState}
              onRunLivePointerDemo={() => {
                setShowAutomationPanel(false);
                onRunLivePointerDemo();
              }}
              onCopyFormPrompt={onCopyFormPrompt}
              onExecuteZeroMcpJson={onExecuteZeroMcpJson}
              onAddBlockedDomain={onAddBlockedDomain}
              onRemoveBlockedDomain={onRemoveBlockedDomain}
              onNotify={onNotify}
            />
          </div>
        ) : isHome ? (
          <div className="max-w-3xl mx-auto px-6 py-12 flex flex-col items-center gap-6">
            <div className="flex items-center gap-3">
              <div className="w-11 h-11 rounded-2xl bg-[#0284C7] text-white flex items-center justify-center text-lg font-extrabold">
                N
              </div>
              <div>
                <h2 className="text-xl font-bold">{BRAND_CONFIG.appName} — Desktop</h2>
                <p className="text-xs text-slate-500 dark:text-slate-400">
                  Powered by Pravej Ahmad · Windows .exe &amp; Linux .AppImage Ready
                </p>
              </div>
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (homeQuery.trim()) {
                  submitUrl(homeQuery);
                  setHomeQuery('');
                }
              }}
              className="w-full max-w-xl flex items-center gap-2 h-12 px-4 rounded-full border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0F172A] shadow-xs"
            >
              <SearchEngineLogo engine={searchEngine} size={18} />
              <input
                type="text"
                value={homeQuery}
                onChange={(e) => setHomeQuery(e.target.value)}
                placeholder={`Search ${SEARCH_ENGINES[searchEngine].label} or type URL…`}
                className="flex-1 bg-transparent text-sm outline-none"
              />
              <button
                type="submit"
                className="px-4 py-1.5 rounded-full bg-[#0284C7] text-white text-xs font-semibold flex items-center gap-1"
              >
                <Search className="w-3.5 h-3.5" />
                Go
              </button>
            </form>

            {blockedRulesForHost.length > 0 && (
              <button
                type="button"
                onClick={handleRestoreBlockedForHost}
                className="px-3 py-1.5 rounded-xl border border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 text-xs font-semibold flex items-center gap-1.5"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                Restore {blockedRulesForHost.length} Hidden Element(s)
              </button>
            )}

            <div className="w-full max-w-2xl grid grid-cols-2 sm:grid-cols-4 gap-3">
              {speedDial
                .filter((item) => !isElementBlocked(`tile:${item.id}`))
                .map((item) => (
                  <div key={item.id} className="group relative">
                    <button
                      type="button"
                      onClick={() => submitUrl(item.url)}
                      onContextMenu={(e) => {
                        e.preventDefault();
                        setContextLink({
                          title: item.title,
                          url: item.url,
                          elementSelector: `tile:${item.id}`,
                        });
                      }}
                      className="w-full p-3 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0F172A] hover:border-[#0284C7] text-left flex items-center gap-3 transition-colors"
                    >
                      <SiteFavicon
                        url={item.url}
                        label={item.title}
                        shortCode={item.shortCode}
                        accentBg={item.accentBg}
                        size={36}
                        roundedClass="rounded-xl"
                      />
                      <div className="min-w-0 flex-1">
                        <p className="text-xs font-bold truncate">{item.title}</p>
                        <p className="text-[10px] font-mono text-slate-500 truncate">
                          {extractDisplayHost(item.url)}
                        </p>
                      </div>
                    </button>
                    <div className="absolute -top-1.5 -right-1.5 flex items-center gap-1 opacity-0 group-hover:opacity-100 focus-within:opacity-100 transition-opacity">
                      {onUpdateSpeedDial && (
                        <button
                          type="button"
                          aria-label={`Edit shortcut ${item.title}`}
                          onClick={() => {
                            setSdTitleDraft(item.title);
                            setSdUrlDraft(item.url);
                            setSpeedDialEditor({ mode: 'edit', item });
                          }}
                          className="w-5 h-5 rounded-full bg-[#0284C7] text-white flex items-center justify-center shadow"
                        >
                          <Pencil className="w-2.5 h-2.5" />
                        </button>
                      )}
                      {onDeleteSpeedDial && (
                        <button
                          type="button"
                          aria-label={`Remove shortcut ${item.title}`}
                          onClick={() => onDeleteSpeedDial(item.id)}
                          className="w-5 h-5 rounded-full bg-slate-900/85 text-white flex items-center justify-center shadow"
                        >
                          <X className="w-3 h-3" />
                        </button>
                      )}
                    </div>
                  </div>
                ))}

              {onAddSpeedDial && (
                <button
                  type="button"
                  data-testid="pc-add-speed-dial-btn"
                  onClick={() => {
                    setSdTitleDraft('');
                    setSdUrlDraft('https://');
                    setSpeedDialEditor({ mode: 'add' });
                  }}
                  className="p-3 rounded-2xl border border-dashed border-slate-300 dark:border-slate-700 hover:border-[#0284C7] text-left flex items-center gap-3 transition-colors"
                >
                  <span className="w-9 h-9 rounded-xl bg-slate-100 dark:bg-slate-800 text-slate-600 dark:text-slate-300 flex items-center justify-center shrink-0">
                    <Plus className="w-4 h-4" />
                  </span>
                  <div className="min-w-0">
                    <p className="text-xs font-bold">Add Site</p>
                    <p className="text-[10px] text-slate-500 truncate">Custom bookmark</p>
                  </div>
                </button>
              )}
            </div>
          </div>
        ) : (
          portal && (
            <div className="max-w-4xl mx-auto p-6 space-y-5 relative">
              {/* Floating AI Action HUD */}
              {(mcp.isSimulating || mcp.activeFieldId) && (
                <div
                  data-testid="desktop-ai-pointer-hud"
                  className="sticky top-2 z-30 ml-auto w-fit px-3.5 py-2 rounded-full bg-[#091524] border border-cyan-400 text-cyan-200 text-xs font-semibold shadow-xl flex items-center gap-2"
                >
                  <MousePointer2 className="w-4 h-4 text-[#00D4FF]" />
                  <span>{mcp.liveActionMessage || 'AI operating active element…'}</span>
                </div>
              )}

              <div className="border-b border-slate-200 dark:border-slate-800 pb-3 flex items-start justify-between gap-4 flex-wrap">
                <div>
                  <p className="text-xs font-mono text-slate-500">
                    {portal.domain} · Desktop Chromium Shell
                  </p>
                  <h2 className="text-lg font-bold mt-0.5">{highlightText(portal.heading)}</h2>
                  <p className="text-xs text-slate-600 dark:text-slate-400 mt-1">
                    {highlightText(portal.subheading)}
                  </p>
                </div>
                <div className="flex items-center gap-2 shrink-0">
                  {blockedRulesForHost.length > 0 && (
                    <button
                      type="button"
                      data-testid="pc-restore-elements-btn"
                      onClick={handleRestoreBlockedForHost}
                      className="px-2.5 py-1.5 rounded-xl border border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 text-xs font-semibold flex items-center gap-1"
                    >
                      <RotateCcw className="w-3.5 h-3.5" />
                      Restore Elements ({blockedRulesForHost.length})
                    </button>
                  )}
                  <button
                    type="button"
                    data-testid="pc-link-context-btn"
                    onClick={() =>
                      setContextLink({
                        title: portal.sections[0]?.title || portal.title,
                        url: activeTab.url,
                        elementSelector: portal.sections[0]
                          ? `section:${portal.sections[0].title}`
                          : `page:${portal.title}`,
                      })
                    }
                    className="px-3 py-1.5 rounded-xl border border-slate-300 dark:border-slate-700 text-xs font-semibold shrink-0"
                  >
                    Link Context Menu
                  </button>
                </div>
              </div>

              {portal.actionLinks && portal.actionLinks.length > 0 && (
                <div data-testid="pc-portal-action-links" className="flex flex-wrap gap-2">
                  {portal.actionLinks.map((link) => (
                    <button
                      key={link.label}
                      type="button"
                      onClick={() => submitUrl(link.url)}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-sky-50 dark:bg-sky-900/30 border border-sky-200 dark:border-sky-800 text-[#0284C7] dark:text-[#00D4FF] text-xs font-semibold hover:bg-sky-100 dark:hover:bg-sky-900/50 transition-colors"
                    >
                      <span>{link.label}</span>
                      <ExternalLink className="w-3 h-3" />
                    </button>
                  ))}
                </div>
              )}

              {portal.searchResults && portal.searchResults.length > 0 && (
                <div data-testid="pc-search-results" className="space-y-3">
                  {portal.searchResults.map((res) => (
                    <button
                      key={res.targetUrl}
                      type="button"
                      onClick={() => submitUrl(res.targetUrl)}
                      onContextMenu={(e) => {
                        e.preventDefault();
                        setContextLink({
                          title: res.title,
                          url: res.targetUrl,
                        });
                      }}
                      className="w-full text-left p-4 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0F172A] hover:border-[#0284C7] transition-colors flex items-start gap-3"
                    >
                      <SiteFavicon
                        url={res.targetUrl}
                        label={res.title}
                        size={32}
                        roundedClass="rounded-xl"
                      />
                      <div className="min-w-0 flex-1">
                        <p className="text-[11px] font-mono text-emerald-600 dark:text-emerald-400 truncate">
                          {res.displayUrl}
                        </p>
                        <h3 className="text-sm font-bold text-[#0369A1] dark:text-[#38BDF8] mt-0.5">
                          {highlightText(res.title)}
                        </h3>
                        <p className="text-xs text-slate-600 dark:text-slate-400 mt-1 leading-relaxed">
                          {highlightText(res.snippet)}
                        </p>
                      </div>
                    </button>
                  ))}
                </div>
              )}

              {portal.hasInteractiveRtpsForm && (
                <RtpsInteractiveForm
                  form={rtpsForm}
                  activeFieldId={mcp.activeFieldId}
                  humanPauseFieldId={mcp.humanPause?.fieldId}
                  forceDark={false}
                  onChange={onUpdateRtpsForm}
                  onOpenMcpSheet={() => setShowAutomationPanel(true)}
                  onAttemptFinalSubmit={() =>
                    onUpdateRtpsForm({
                      submittedMessage: 'Verified & submitted manually by user (Zero-PII)!',
                    })
                  }
                />
              )}

              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                {portal.sections
                  .filter((sec) => !isElementBlocked(`section:${sec.title}`))
                  .map((sec) => (
                    <div
                      key={sec.title}
                      onContextMenu={(e) => {
                        e.preventDefault();
                        setContextLink({
                          title: sec.title,
                          url: activeTab.url,
                          elementSelector: `section:${sec.title}`,
                        });
                      }}
                      className="p-4 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0F172A]"
                    >
                      <h3 className="text-sm font-bold">{highlightText(sec.title)}</h3>
                      <p className="text-xs text-slate-600 dark:text-slate-400 mt-1.5 leading-relaxed">
                        {highlightText(sec.body)}
                      </p>
                    </div>
                  ))}
              </div>
            </div>
          )
        )}

        {/* 10-Item Quetta Context Menu Modal */}
        {contextLink && (
          <div className="fixed inset-0 z-50 bg-black/45 flex items-center justify-center p-4">
            <div
              role="dialog"
              aria-label="Link Context Menu"
              className="w-full max-w-xs rounded-3xl bg-white dark:bg-[#0F172A] border border-slate-200 dark:border-slate-800 shadow-2xl overflow-hidden"
            >
              <div className="px-4 py-3 bg-slate-50 dark:bg-slate-900 border-b border-slate-200 dark:border-slate-800 flex items-center justify-between gap-2">
                <div className="flex items-center gap-2.5 min-w-0 flex-1">
                  <SiteFavicon
                    url={contextLink.url}
                    label={contextLink.title}
                    size={28}
                    roundedClass="rounded-lg"
                  />
                  <div className="min-w-0 flex-1">
                    <p className="text-xs font-bold truncate">{contextLink.title}</p>
                    <p className="text-[11px] font-mono text-slate-500 truncate">{contextLink.url}</p>
                  </div>
                </div>
                <button
                  type="button"
                  aria-label="Close context menu"
                  onClick={() => setContextLink(null)}
                  className="p-1"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <div className="p-1.5 text-xs">
                {[
                  {
                    label: 'Open in new tab',
                    icon: Plus,
                    act: () => onOpenUrlInNewTab(contextLink.url, false),
                  },
                  {
                    label: 'Open in new tab in group',
                    icon: Plus,
                    act: () => onOpenUrlInNewTab(contextLink.url, false, 'Group'),
                  },
                  {
                    label: 'Open in New Private Tab',
                    icon: EyeOff,
                    act: () => onOpenUrlInNewTab(contextLink.url, true),
                  },
                  {
                    label: 'Open in new window',
                    icon: Monitor,
                    act: () => {
                      onOpenUrlInNewTab(contextLink.url, false, 'Window');
                      onNotify(`Opened "${contextLink.title}" in new desktop window`);
                    },
                  },
                  {
                    label: 'Preview page',
                    icon: ExternalLink,
                    act: () => setPreviewUrl(contextLink.url),
                  },
                  {
                    label: 'Copy Link',
                    icon: Copy,
                    act: () => {
                      navigator.clipboard?.writeText(contextLink.url)?.catch?.(() => {});
                      onNotify('Link copied');
                    },
                  },
                  {
                    label: 'Copy Text',
                    icon: FileText,
                    act: () => {
                      navigator.clipboard?.writeText(contextLink.title)?.catch?.(() => {});
                      onNotify('Link text copied');
                    },
                  },
                  {
                    label: 'Download link',
                    icon: Download,
                    act: () =>
                      onTriggerDownload(
                        `${contextLink.title.toLowerCase().replace(/[^a-z0-9]+/g, '_') || 'download'}.html`,
                        contextLink.url
                      ),
                  },
                  {
                    label: 'Share...',
                    icon: Share2,
                    act: () => handleShareLink(contextLink.title, contextLink.url),
                  },
                  {
                    label: 'Block element...',
                    icon: ShieldBan,
                    act: () =>
                      handleBlockElement(
                        contextLink.title,
                        contextLink.url,
                        contextLink.elementSelector
                      ),
                  },
                ].map((item) => {
                  const Icon = item.icon;
                  return (
                    <button
                      key={item.label}
                      type="button"
                      onClick={() => {
                        item.act();
                        setContextLink(null);
                      }}
                      className="w-full flex items-center justify-between px-3 py-2 rounded-xl hover:bg-slate-100 dark:hover:bg-slate-800 text-left font-medium"
                    >
                      <span>{item.label}</span>
                      <Icon className="w-3.5 h-3.5 opacity-70" />
                    </button>
                  );
                })}
              </div>
            </div>
          </div>
        )}

        {/* Preview Page Quick Sheet */}
        {previewUrl && (
          <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
            <div className="w-full max-w-lg rounded-3xl bg-white dark:bg-[#0F172A] border border-slate-200 dark:border-slate-800 p-5 space-y-3 shadow-2xl">
              <div className="flex items-center justify-between border-b border-slate-200 dark:border-slate-800 pb-2">
                <div>
                  <p className="text-xs font-bold">Preview Page</p>
                  <p className="text-[11px] font-mono text-slate-500">{previewUrl}</p>
                </div>
                <button
                  type="button"
                  aria-label="Close Preview Page"
                  onClick={() => setPreviewUrl(null)}
                  className="p-1"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <p className="text-xs text-slate-600 dark:text-slate-300 leading-relaxed">
                {resolvePortalContent(previewUrl).subheading}
              </p>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setPreviewUrl(null)}
                  className="px-3 py-1.5 rounded-lg text-xs border border-slate-300 dark:border-slate-700"
                >
                  Close
                </button>
                <button
                  type="button"
                  onClick={() => {
                    const target = previewUrl;
                    setPreviewUrl(null);
                    submitUrl(target);
                  }}
                  className="px-4 py-1.5 rounded-lg bg-[#0284C7] text-white text-xs font-semibold"
                >
                  Open Full Page
                </button>
              </div>
            </div>
          </div>
        )}
        {/* Add / Edit Custom Desktop Speed Dial Modal */}
        {speedDialEditor && (
          <div className="fixed inset-0 z-50 bg-black/45 flex items-center justify-center p-4">
            <form
              role="dialog"
              aria-label={
                speedDialEditor.mode === 'add'
                  ? 'Add Desktop Speed Dial Site'
                  : 'Edit Desktop Speed Dial Site'
              }
              onSubmit={(e) => {
                e.preventDefault();
                const cleanTitle = sdTitleDraft.trim();
                const cleanUrl = sdUrlDraft.trim();
                if (!cleanTitle || !cleanUrl) return;
                if (speedDialEditor.mode === 'add' && onAddSpeedDial) {
                  onAddSpeedDial(cleanTitle, cleanUrl);
                } else if (speedDialEditor.mode === 'edit' && onUpdateSpeedDial) {
                  onUpdateSpeedDial({
                    ...speedDialEditor.item,
                    title: cleanTitle,
                    url: cleanUrl,
                    shortCode: cleanTitle.slice(0, 2).toUpperCase(),
                  });
                }
                setSpeedDialEditor(null);
              }}
              className="w-full max-w-md rounded-3xl bg-white dark:bg-[#0F172A] border border-slate-200 dark:border-slate-800 p-5 space-y-3 shadow-2xl"
            >
              <div className="flex items-center justify-between">
                <h4 className="text-sm font-bold">
                  {speedDialEditor.mode === 'add'
                    ? 'Add Speed Dial Bookmark'
                    : 'Edit Speed Dial Shortcut'}
                </h4>
                <button
                  type="button"
                  aria-label="Close Add Site"
                  onClick={() => setSpeedDialEditor(null)}
                  className="p-1"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>

              {speedDialEditor.mode === 'add' && (
                <div className="space-y-1.5">
                  <p className="text-[11px] font-semibold text-slate-500">Popular Quick-Pin Sites</p>
                  <div className="flex flex-wrap gap-1.5">
                    {POPULAR_DESKTOP_QUICK_PINS.map((pin) => (
                      <button
                        key={pin.url}
                        type="button"
                        onClick={() => {
                          setSdTitleDraft(pin.title);
                          setSdUrlDraft(pin.url);
                        }}
                        className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-xl border border-slate-200 dark:border-slate-700 hover:border-[#0284C7] text-[11px] font-medium"
                      >
                        <SiteFavicon url={pin.url} label={pin.title} size={14} roundedClass="rounded" />
                        <span>{pin.title}</span>
                      </button>
                    ))}
                  </div>
                </div>
              )}

              <div className="space-y-2">
                <input
                  type="text"
                  required
                  value={sdTitleDraft}
                  onChange={(e) => setSdTitleDraft(e.target.value)}
                  placeholder="Site Name (e.g. Wikipedia)"
                  className="w-full h-9 px-3 rounded-xl text-xs border border-slate-300 dark:border-slate-700 bg-transparent outline-none"
                />
                <input
                  type="text"
                  required
                  value={sdUrlDraft}
                  onChange={(e) => setSdUrlDraft(e.target.value)}
                  placeholder="https://en.wikipedia.org"
                  className="w-full h-9 px-3 rounded-xl text-xs font-mono border border-slate-300 dark:border-slate-700 bg-transparent outline-none"
                />
              </div>
              <div className="flex justify-end gap-2 pt-1">
                <button
                  type="button"
                  onClick={() => setSpeedDialEditor(null)}
                  className="px-3 py-1.5 rounded-xl text-xs border border-slate-300 dark:border-slate-700"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-1.5 rounded-xl bg-[#0284C7] text-white text-xs font-semibold"
                >
                  Save Shortcut
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </div>
  );
};
