import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Bolt,
  Bookmark,
  BookmarkCheck,
  Check,
  ChevronDown,
  ChevronUp,
  Copy,
  Download,
  ExternalLink,
  EyeOff,
  FileDown,
  FileText,
  Globe,
  History,
  Home,
  Image as ImageIcon,
  Lock,
  Monitor,
  Moon,
  MoreVertical,
  Pencil,
  PlayCircle,
  Plus,
  Printer,
  Puzzle,
  RefreshCw,
  Search,
  Settings,
  Shield,
  ShieldAlert,
  Sparkles,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import {
  AppThemeMode,
  BRAND_CONFIG,
  SEARCH_ENGINES,
  SearchEngineId,
  extractDisplayHost,
  isHomeUrl,
  isSecureUrl,
  normalizeInputToUrl,
  unwrapSearchRedirectUrl,
} from '../core/urlUtils';
import {
  BrowserTab,
  HistoryItem,
  TabsState,
  countFindMatches,
  groupHistoryByDay,
} from '../core/tabManager';
import {
  BookmarkItem,
  DownloadItem,
  SavedOfflinePage,
  SpeedDialItem,
  resolvePortalContent,
} from '../data/portalPages';
import {
  SafetyPauseReason,
  buildZeroMcpCopyPrompt,
  detectManualOnlyField,
  evaluateTabMcpAccess,
  parseZeroMcpAiJson,
} from '../core/mcpGuard';
import {
  DEFAULT_WEB_USERSCRIPTS,
  DetectedWebMedia,
  WebAdBlockEngine,
  WebUserscript,
  getSimulatedPortalMediaAndAds,
  parseUserscriptMetadata,
} from '../core/phase3Engine';
import {
  McpConnectModal,
  McpOverlays,
  RtpsFormState,
  RtpsInteractiveForm,
  WebMcpState,
} from './McpConnectModal';
import {
  PluginsAndScriptsPanel,
  PrivacyVaultPanel,
  ShieldAndMediaModal,
} from './Phase3Modals';
import {
  DEFAULT_DEMO_RECIPES,
  WebFormRecipe,
  matchesRecipeUrl,
  validateRecipePayload,
} from '../core/phase4Engine';
import {
  FormRecipesModal,
  OtaUpdateModal,
  PhotoResizerPanel,
} from './Phase4Modals';
import { NavAiLogo } from './NavAiLogo';
import { SearchEngineLogo } from './SearchEngineIcons';
import { SiteFavicon } from './SiteFavicon';
import { AiAutomationHub } from './AiAutomationHub';
import {
  DEFAULT_BRIDGE_ORIGIN,
  SharedAiAutomationState,
  addCosmeticBlockRule,
  splitConnectorsByLiveState,
} from '../core/aiAutomation';
import { Copy as CopyIcon, MousePointer2, Share2, ShieldBan, Sun } from 'lucide-react';
import { GlowingArrowCursor } from './GlowingArrowCursor';

export interface BrowserPrefsState {
  themeMode: AppThemeMode;
  forceDarkWebPages: boolean;
  searchEngine: SearchEngineId;
  addressBarAtBottom: boolean;
  pullToRefreshEnabled: boolean;
  defaultDesktopMode: boolean;
  saveHistoryEnabled: boolean;
  alwaysUseHttps?: boolean;
  stopAppRedirects?: boolean;
  adBlockEnabled?: boolean;
  adBlockPausedSites?: string[];
  backgroundVideoAudioEnabled?: boolean;
  privacyLockEnabled?: boolean;
  blockScreenshotsInPrivateTabs?: boolean;
  autoClearOnExitEnabled?: boolean;
  maxActiveTabs?: number;
  keepScreenAwakeDuringAi?: boolean;
  keepScreenAwakeManual?: boolean;
}

const POPULAR_MOBILE_QUICK_PINS = [
  { title: 'Google', url: 'https://www.google.com' },
  { title: 'Wikipedia', url: 'https://en.wikipedia.org' },
  { title: 'RTPS Bihar', url: 'https://serviceonline.bihar.gov.in' },
  { title: 'SSC Portal', url: 'https://ssc.gov.in' },
  { title: 'DigiLocker', url: 'https://www.digilocker.gov.in' },
  { title: 'Sarvam AI', url: 'https://www.sarvam.ai' },
] as const;

interface InteractiveBrowserProps {
  tabsState: TabsState;
  activeTab: BrowserTab;
  prefs: BrowserPrefsState;
  speedDial: SpeedDialItem[];
  bookmarks: BookmarkItem[];
  history: HistoryItem[];
  downloads: DownloadItem[];
  savedPages: SavedOfflinePage[];
  toastMessage: string | null;
  onNavigate: (rawInput: string) => void;
  onOpenUrlInNewTab?: (rawInput: string, incognito: boolean, groupLabel?: string, selectImmediately?: boolean) => void;
  onGoHome: () => void;
  onBack: () => void;
  onForward: () => void;
  onReload: () => void;
  onNewTab: (incognito: boolean, groupName?: string) => void;
  onSelectTab: (tabId: string) => void;
  onCloseTab: (tabId: string) => void;
  onCloseAllTabs: (incognitoOnly: boolean) => void;
  onToggleDesktopMode: () => void;
  onToggleBookmark: () => void;
  onDeleteBookmark: (id: string) => void;
  onUpdateBookmark: (id: string, title: string, url: string) => void;
  onDeleteHistoryItem: (id: string) => void;
  onClearAllBrowsingData: () => void;
  onClearSpecificData?: (scope: 'history' | 'cache' | 'cookies' | 'all') => void;
  onAddSpeedDial: (title: string, url: string) => void;
  onUpdateSpeedDial: (item: SpeedDialItem) => void;
  onDeleteSpeedDial: (id: string) => void;
  onTriggerDownload: (fileName: string, sourceUrl: string, sizeLabel: string) => void;
  onDeleteDownload: (id: string) => void;
  onSaveOfflineMhtml: (title: string, url: string, snapshotText: string) => void;
  onDeleteSavedPage: (id: string) => void;
  onExportPdf: (title: string) => void;
  onUpdatePrefs: (patch: Partial<BrowserPrefsState>) => void;
  onRecordBlockedAds?: (count: number) => void;
  onNotify: (message: string) => void;
  aiState?: SharedAiAutomationState;
  onUpdateAiState?: (updater: (prev: SharedAiAutomationState) => SharedAiAutomationState) => void;
}

type BrowserSubScreen =
  | 'browser'
  | 'bookmarks'
  | 'history'
  | 'downloads'
  | 'privacy_vault'
  | 'plugins'
  | 'photo_resizer'
  | 'ai_automation'
  | 'settings';

function highlightMatches(text: string, query: string): React.ReactNode {
  const clean = query.trim();
  if (!clean) return text;
  const escaped = clean.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const parts = text.split(new RegExp(`(${escaped})`, 'gi'));
  return parts.map((part, idx) =>
    part.toLowerCase() === clean.toLowerCase() ? (
      <mark key={idx} className="bg-amber-300 text-slate-950 rounded-xs px-0.5">
        {part}
      </mark>
    ) : (
      <React.Fragment key={idx}>{part}</React.Fragment>
    )
  );
}

export const InteractiveBrowser: React.FC<InteractiveBrowserProps> = ({
  tabsState,
  activeTab,
  prefs,
  speedDial,
  bookmarks,
  history,
  downloads,
  savedPages,
  toastMessage,
  onNavigate,
  onOpenUrlInNewTab,
  onGoHome,
  onBack,
  onForward,
  onReload,
  onNewTab,
  onSelectTab,
  onCloseTab,
  onCloseAllTabs,
  onToggleDesktopMode,
  onToggleBookmark,
  onDeleteBookmark,
  onUpdateBookmark,
  onDeleteHistoryItem,
  onClearAllBrowsingData,
  onClearSpecificData,
  onAddSpeedDial,
  onUpdateSpeedDial,
  onDeleteSpeedDial,
  onTriggerDownload,
  onDeleteDownload,
  onSaveOfflineMhtml,
  onDeleteSavedPage,
  onExportPdf,
  onUpdatePrefs,
  onRecordBlockedAds,
  onNotify,
  aiState: externalAiState,
  onUpdateAiState: externalUpdateAiState,
}) => {
  const [subScreen, setSubScreen] = useState<BrowserSubScreen>('browser');
  const [homeSearch, setHomeSearch] = useState('');
  const [showUrlEditor, setShowUrlEditor] = useState(false);
  const [showEngineMenu, setShowEngineMenu] = useState(false);
  const [urlInput, setUrlInput] = useState('');
  const [showTabSwitcher, setShowTabSwitcher] = useState(false);
  const [tabSwitcherMode, setTabSwitcherMode] = useState<'normal' | 'incognito'>('normal');
  const [confirmCloseAll, setConfirmCloseAll] = useState(false);
  const [showMenu, setShowMenu] = useState(false);
  const [showMcpModal, setShowMcpModal] = useState(false);
  const [showQuickAiSheet, setShowQuickAiSheet] = useState(false);
  const [contextLink, setContextLink] = useState<{ title: string; url: string } | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [localAiState, setLocalAiState] = useState<SharedAiAutomationState>({
    bridgeUrl: DEFAULT_BRIDGE_ORIGIN,
    bridgeReachable: null,
    isTestingBridge: false,
    bridgeTestMessage: null,
    connectors: [],
    defaultConnectorId: '',
    customApis: [],
    customCosmeticRules: [],
  });
  const aiState = externalAiState ?? localAiState;
  const setAiState = externalUpdateAiState ?? setLocalAiState;
  const tabLongPressRef = useRef<number | null>(null);
  const tabLongPressTriggeredRef = useRef(false);
  const [showShieldModal, setShowShieldModal] = useState(false);
  const [showFindBar, setShowFindBar] = useState(false);
  const [findQuery, setFindQuery] = useState('');
  const [findIndex, setFindIndex] = useState(0);
  const [historySearch, setHistorySearch] = useState('');
  const [downloadsTab, setDownloadsTab] = useState<'downloads' | 'offline'>('downloads');
  const [isLoadingPulse, setIsLoadingPulse] = useState(false);
  const [selectedUploadName, setSelectedUploadName] = useState<string | null>(null);
  const [offlineViewing, setOfflineViewing] = useState<SavedOfflinePage | null>(null);

  // Phase 2 Interactive AI MCP State
  const [customBlockedDomains, setCustomBlockedDomains] = useState<string[]>([]);
  const [rtpsForm, setRtpsForm] = useState<RtpsFormState>({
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
  const [mcp, setMcp] = useState<WebMcpState>({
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
  const mcpTimersRef = useRef<number[]>([]);

  // Phase 3 Interactive Quetta Powers State
  const adBlockEngineRef = useRef<WebAdBlockEngine>(new WebAdBlockEngine());
  const [sessionBlockedAds, setSessionBlockedAds] = useState(12);
  const [extraFilterRules, setExtraFilterRules] = useState(0);
  const [privateBookmarks, setPrivateBookmarks] = useState<BookmarkItem[]>([]);
  const [privateDownloads, setPrivateDownloads] = useState<DownloadItem[]>([]);
  const [isVaultUnlocked, setIsVaultUnlocked] = useState(false);
  const [pipMedia, setPipMedia] = useState<DetectedWebMedia | null>(null);

  // Built-in 4 Mini Plugins + Userscripts State
  const [readerModeActive, setReaderModeActive] = useState(false);
  const [readerTheme, setReaderTheme] = useState<'light' | 'sepia' | 'dark'>('sepia');
  const [readerFontSize, setReaderFontSize] = useState(16);
  const [translatorLang, setTranslatorLang] = useState<'orig' | 'hi' | 'en'>('orig');
  const [ttsSpeaking, setTtsSpeaking] = useState(false);
  const [ttsRate, setTtsRate] = useState(1.0);
  const [autoScrollActive, setAutoScrollActive] = useState(false);
  const [userscripts, setUserscripts] = useState<WebUserscript[]>(DEFAULT_WEB_USERSCRIPTS);
  const viewportRef = useRef<HTMLDivElement | null>(null);

  // Phase 4 Power Tools State (Zero-PII Recipes, Photo Resizer, GitHub OTA)
  const [recipes, setRecipes] = useState<WebFormRecipe[]>(DEFAULT_DEMO_RECIPES);
  const [showRecipesModal, setShowRecipesModal] = useState(false);
  const [showOtaModal, setShowOtaModal] = useState(false);

  // Speed dial editor modal state
  const [speedDialModal, setSpeedDialModal] = useState<
    { mode: 'add' } | { mode: 'edit'; item: SpeedDialItem } | null
  >(null);
  const [sdTitle, setSdTitle] = useState('');
  const [sdUrl, setSdUrl] = useState('');

  // Bookmark inline edit state
  const [editingBookmarkId, setEditingBookmarkId] = useState<string | null>(null);
  const [bmEditTitle, setBmEditTitle] = useState('');
  const [bmEditUrl, setBmEditUrl] = useState('');

  const isOledDark = prefs.themeMode === 'OLED_DARK';
  const adBlockEnabled = prefs.adBlockEnabled ?? true;
  const adBlockPausedSites = prefs.adBlockPausedSites ?? [];
  const privacyLockEnabled = prefs.privacyLockEnabled ?? true;
  const blockScreenshotsInPrivate = prefs.blockScreenshotsInPrivateTabs ?? true;
  const autoClearOnExit = prefs.autoClearOnExitEnabled ?? false;

  const isHome = isHomeUrl(activeTab.url) && !offlineViewing;
  const isBookmarked = bookmarks.some((b) => b.url === activeTab.url);

  // Close Find in Page & reset per-page plugin modes when switching tabs or pages
  useEffect(() => {
    setShowFindBar(false);
    setFindQuery('');
    setFindIndex(0);
    setReaderModeActive(false);
    setTranslatorLang('orig');
    setAutoScrollActive(false);
  }, [activeTab.id, activeTab.url, isHome]);

  // Smooth Auto-Scroll timer for web preview
  useEffect(() => {
    if (!autoScrollActive || !viewportRef.current) return;
    const id = window.setInterval(() => {
      const el = viewportRef.current;
      if (!el) return;
      if (el.scrollTop + el.clientHeight >= el.scrollHeight - 2) {
        setAutoScrollActive(false);
        return;
      }
      el.scrollTop += 2;
    }, 30);
    return () => window.clearInterval(id);
  }, [autoScrollActive]);

  // Clear MCP simulation timers on unmount
  useEffect(() => {
    return () => {
      mcpTimersRef.current.forEach((t) => window.clearTimeout(t));
      window.speechSynthesis?.cancel?.();
    };
  }, []);

  const canGoBack = activeTab.historyIndex > 0;
  const canGoForward = activeTab.historyIndex < activeTab.historyStack.length - 1;

  const portal = useMemo(
    () => (isHome ? null : resolvePortalContent(activeTab.url)),
    [activeTab.url, isHome]
  );

  // Phase 3: Compute real O(1) AdBlock evaluation & detected media for active page
  const pageShieldData = useMemo(() => {
    if (isHome) return { blockedCount: 0, detectedMedia: [] as DetectedWebMedia[] };
    const engine = adBlockEngineRef.current;
    engine.globalEnabled = adBlockEnabled;
    engine.setPausedSites(adBlockPausedSites);
    const { simulatedAdRequests, detectedMedia } = getSimulatedPortalMediaAndAds(activeTab.url);
    const blockedCount = simulatedAdRequests.filter((req) =>
      engine.shouldBlockRequest(req, activeTab.url, false)
    ).length;
    return { blockedCount, detectedMedia };
  }, [activeTab.url, adBlockEnabled, adBlockPausedSites, isHome]);

  // Phase 4: Detect saved Zero-Token Form Recipes matching active URL
  const matchingRecipes = useMemo(() => {
    if (isHome) return [];
    return recipes.filter((r) => matchesRecipeUrl(activeTab.url, r.domain, r.pathPattern));
  }, [activeTab.url, isHome, recipes]);

  const handleSaveCurrentRecipe = (rawName: string) => {
    const cleanName = rawName.trim() || `${portal?.title || extractDisplayHost(activeTab.url)} Structure`;
    const candidate = {
      domain: extractDisplayHost(activeTab.url),
      pathPattern: '/',
      fields: portal?.hasInteractiveRtpsForm
        ? [
            { selector: '#applicantName', fallbackLabel: 'Applicant Full Name', fieldKey: 'applicant_name', inputType: 'text' },
            { selector: '#fatherName', fallbackLabel: "Father's Name", fieldKey: 'father_name', inputType: 'text' },
            { selector: '#dob', fallbackLabel: 'Date of Birth', fieldKey: 'dob', inputType: 'date' },
            { selector: '#state', fallbackLabel: 'State', fieldKey: 'state', inputType: 'select' },
            { selector: '#district', fallbackLabel: 'District', fieldKey: 'district', inputType: 'select' },
            { selector: '#block', fallbackLabel: 'Block', fieldKey: 'block', inputType: 'select' },
          ]
        : [
            { selector: '#searchQuery', fallbackLabel: 'Portal Query', fieldKey: 'portal_query', inputType: 'text' },
          ],
    };
    const check = validateRecipePayload(candidate, activeTab.url);
    if (!check.ok) {
      onNotify(check.reason);
      return;
    }
    const newRecipe: WebFormRecipe = {
      id: `recipe-${Date.now()}`,
      recipeName: cleanName,
      domain: check.domain,
      pathPattern: check.pathPattern,
      fields: check.fields,
      createdAt: Date.now(),
      lastUsedAt: 0,
    };
    setRecipes((prev) => [newRecipe, ...prev]);
    onNotify(`Saved Zero-PII Recipe "${cleanName}" (${check.fields.length} selectors, 0 values)`);
  };

  const handleRunZeroTokenRecipe = (recipe: WebFormRecipe, transientRamValues: Record<string, string>) => {
    const snapshot = { ...transientRamValues };
    setShowRecipesModal(false);
    setRecipes((prev) =>
      prev.map((r) => (r.id === recipe.id ? { ...r, lastUsedAt: Date.now() } : r))
    );
    const steps: Array<{
      type: string;
      id: string;
      value?: string;
      option?: string;
      label?: string;
      fieldType?: string;
      reason?: SafetyPauseReason;
      message?: string;
    }> = [];

    for (const f of recipe.fields) {
      const val = snapshot[f.fieldKey];
      if (!val) continue;
      const domId = f.selector.replace(/^#/, '');
      if (f.inputType === 'select') {
        steps.push({ type: 'select', id: domId, option: val, label: f.fallbackLabel });
      } else {
        steps.push({ type: 'fill', id: domId, value: val, label: f.fallbackLabel });
      }
    }
    steps.push({
      type: 'pause',
      id: 'photoUpload',
      reason: 'MANUAL_FILE_UPLOAD',
      message:
        'Zero-Token Recipe ने फॉर्म भर दिया और RAM तुरंत मिटा दिया! अब कृपया फोटो/सिग्नेचर और CAPTCHA खुद पूरा करें।',
    });
    runActionSequence(steps);
    onNotify('Running Zero-Token Recipe (0 AI tokens) — RAM wiped!');
  };

  // Phase 2 MCP handlers
  const handleEmergencyStop = () => {
    mcpTimersRef.current.forEach((t) => window.clearTimeout(t));
    mcpTimersRef.current = [];
    setMcp((prev) => ({
      ...prev,
      connected: false,
      pairingCode: '',
      mcpEndpointUrl: '',
      liveActionMessage: '',
      activeFieldId: null,
      humanPause: null,
      isSimulating: false,
    }));
    onNotify('AI MCP Stopped & Token Revoked (<100ms)');
  };

  const handleConnectMcpRelay = (relayUrl: string) => {
    const guard = evaluateTabMcpAccess(activeTab.url, activeTab.isIncognito, customBlockedDomains);
    if (!guard.allowed) {
      setMcp((prev) => ({ ...prev, blockedReason: guard.reason || 'Blocked on sensitive domain' }));
      return;
    }
    const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    let code = '';
    for (let i = 0; i < 6; i++) code += chars[Math.floor(Math.random() * chars.length)];
    const cleanRelay = relayUrl.trim().replace(/\/+$/, '');
    setMcp((prev) => ({
      ...prev,
      connected: true,
      relayUrl: cleanRelay,
      pairingCode: code,
      mcpEndpointUrl: `${cleanRelay}/mcp?session=${code}&token=nv_live_ram_only`,
      authorizedTabId: activeTab.id,
      liveActionMessage: `AI MCP Connected · Code ${code}`,
      blockedReason: null,
    }));
    onNotify(`MCP Paired (${code}) — RAM-Only Relay`);
  };

  const runActionSequence = (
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
    mcpTimersRef.current.forEach((t) => window.clearTimeout(t));
    mcpTimersRef.current = [];

    if (!activeTab.url.toLowerCase().includes('serviceonline.bihar.gov.in')) {
      triggerNav('https://serviceonline.bihar.gov.in');
    }

    setMcp((prev) => ({
      ...prev,
      isSimulating: true,
      humanPause: null,
      liveActionMessage: 'AI reading RTPS Bihar form schema…',
    }));

    let delay = 350;
    for (const step of steps) {
      const pauseReason =
        step.type === 'pause'
          ? (step.reason || 'USER_REVIEW')
          : detectManualOnlyField({
              id: step.id,
              label: step.label,
              type: step.fieldType,
            });

      if (pauseReason || step.type === 'click') {
        const t = window.setTimeout(() => {
          setMcp((prev) => ({
            ...prev,
            activeFieldId: null,
            humanPause: {
              reason: pauseReason || 'PAYMENT_OR_SUBMIT',
              fieldId: step.id,
              message:
                step.message ||
                (pauseReason === 'MANUAL_FILE_UPLOAD'
                  ? 'कृपया अपना पासपोर्ट फोटो खुद चुनें — NavAI कभी भी फाइल अपलोड ऑटोमेट नहीं करता।'
                  : 'CAPTCHA और Final Submit हमेशा आपके हाथ में हैं। जांचकर खुद जमा करें।'),
            },
            liveActionMessage: 'Paused for Human Action',
          }));
        }, delay);
        mcpTimersRef.current.push(t);
        break;
      }

      const t = window.setTimeout(() => {
        setMcp((prev) => ({
          ...prev,
          activeFieldId: step.id,
          liveActionMessage: `AI filling ${step.label || step.id}…`,
        }));
        setRtpsForm((prev) => {
          if (step.id === 'applicantName') return { ...prev, applicantName: step.value || '' };
          if (step.id === 'fatherName') return { ...prev, fatherName: step.value || '' };
          if (step.id === 'dob') return { ...prev, dob: step.value || '' };
          if (step.id === 'state') return { ...prev, state: step.option || step.value || 'Bihar', district: '', block: '' };
          if (step.id === 'district') return { ...prev, district: step.option || step.value || 'Patna', block: '' };
          if (step.id === 'block') return { ...prev, block: step.option || step.value || 'Phulwari Sharif' };
          return prev;
        });
      }, delay);
      mcpTimersRef.current.push(t);
      delay += 420;
    }
  };

  const handleCopyZeroMcpPrompt = () => {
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
    const promptText = buildZeroMcpCopyPrompt(activeTab.title, activeTab.url, snapshotJson);
    navigator.clipboard?.writeText(promptText)?.catch?.(() => {});
    onNotify('Zero-MCP Form Prompt copied! Paste into ChatGPT/Claude/Gemini.');
  };

  const handleExecuteZeroMcp = (rawJson: string) => {
    const parsed = parseZeroMcpAiJson(rawJson);
    if (!parsed.ok) {
      onNotify(`Invalid AI JSON: ${parsed.error}`);
      return;
    }
    runActionSequence(
      parsed.actions.map((a) => {
        if (a.type === 'fill') {
          return { type: 'fill', id: a.id, value: a.value, label: a.label };
        }
        if (a.type === 'select') {
          return { type: 'select', id: a.id, option: a.option };
        }
        if (a.type === 'click') {
          return { type: 'click', id: a.id, label: a.label };
        }
        return {
          type: 'pause',
          id: a.fieldId || 'human_review',
          reason: a.reason,
          message: a.message,
        };
      })
    );
  };

  const handleStartTts = (lang: 'hi-IN' | 'en-IN') => {
    if (!portal) return;
    const text = `${portal.heading}. ${portal.subheading}. ${portal.sections.map((s) => `${s.title}. ${s.body}`).join(' ')}`;
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.cancel();
      const utter = new SpeechSynthesisUtterance(text);
      utter.lang = lang;
      utter.rate = ttsRate;
      utter.onend = () => setTtsSpeaking(false);
      utter.onerror = () => setTtsSpeaking(false);
      window.speechSynthesis.speak(utter);
      setTtsSpeaking(true);
      onNotify(`Audio Reader playing (${lang}, ${ttsRate}x)`);
    } else {
      setTtsSpeaking(true);
      onNotify(`Offline Android TTS ready (${lang}, ${ttsRate}x)`);
    }
  };

  const handleStopTts = () => {
    window.speechSynthesis?.cancel?.();
    setTtsSpeaking(false);
    onNotify('Audio Reader stopped');
  };

  const translateDemoText = (text: string): string => {
    if (translatorLang === 'orig') return text;
    if (translatorLang === 'hi') {
      return text
        .replace(/Citizen Application Services/gi, 'नागरिक आवेदन सेवाएं')
        .replace(/Latest Examination Notices/gi, 'नवीनतम परीक्षा सूचनाएं')
        .replace(/Document Guidelines/gi, 'दस्तावेज़ दिशानिर्देश')
        .replace(/Chromium Blink & V8 Engine/gi, 'क्रोमियम ब्लिंक और V8 इंजन')
        .replace(/Find in Page Test Paragraph/gi, 'पेज में खोजें परीक्षण पैराग्राफ')
        .replace(/Official Candidate Portal/gi, 'आधिकारिक अभ्यर्थी पोर्टल')
        .replace(/Open Knowledge Reference/gi, 'मुक्त ज्ञान संदर्भ')
        .replace(/Caste Certificate Form/gi, 'जाति प्रमाण पत्र आवेदन फॉर्म');
    }
    return text;
  };

  const searchableText = useMemo(() => {
    if (offlineViewing) return `${offlineViewing.title} ${offlineViewing.snapshotText}`;
    if (!portal) return '';
    return [
      portal.heading,
      portal.subheading,
      ...(portal.searchResults || []).map((r) => `${r.title} ${r.displayUrl} ${r.snippet}`),
      ...portal.sections.map((s) => `${s.title} ${s.body}`),
    ].join(' ');
  }, [offlineViewing, portal]);

  const totalFindMatches = useMemo(
    () => countFindMatches(searchableText, findQuery),
    [searchableText, findQuery]
  );

  const filteredHistory = useMemo(() => {
    const q = historySearch.trim().toLowerCase();
    if (!q) return history;
    return history.filter(
      (h) => h.title.toLowerCase().includes(q) || h.url.toLowerCase().includes(q)
    );
  }, [history, historySearch]);

  const groupedHistory = useMemo(() => groupHistoryByDay(filteredHistory), [filteredHistory]);

  const triggerNav = (raw: string) => {
    const unwrapped = unwrapSearchRedirectUrl(raw);
    setOfflineViewing(null);
    setSubScreen('browser');
    setSelectedUploadName(null);
    setIsLoadingPulse(true);
    onNavigate(unwrapped);
    const nextUrl = normalizeInputToUrl(unwrapped, prefs.searchEngine);
    if (!isHomeUrl(nextUrl) && adBlockEnabled) {
      const engine = adBlockEngineRef.current;
      engine.globalEnabled = true;
      engine.setPausedSites(adBlockPausedSites);
      const { simulatedAdRequests } = getSimulatedPortalMediaAndAds(nextUrl);
      const newlyBlocked = simulatedAdRequests.filter((req) =>
        engine.shouldBlockRequest(req, nextUrl, false)
      ).length;
      if (newlyBlocked > 0) {
        setSessionBlockedAds((prev) => prev + newlyBlocked);
        onRecordBlockedAds?.(newlyBlocked);
      }
    }
    window.setTimeout(() => setIsLoadingPulse(false), 320);
  };

  const openUrlEditorModal = () => {
    setUrlInput(isHome ? '' : activeTab.url);
    setShowUrlEditor(true);
  };

  const handleOpenAddSpeedDial = () => {
    setSdTitle('');
    setSdUrl('https://');
    setSpeedDialModal({ mode: 'add' });
  };

  const handleOpenEditSpeedDial = (item: SpeedDialItem) => {
    setSdTitle(item.title);
    setSdUrl(item.url);
    setSpeedDialModal({ mode: 'edit', item });
  };

  const handleSaveSpeedDial = (e: React.FormEvent) => {
    e.preventDefault();
    const cleanTitle = sdTitle.trim();
    const cleanUrl = sdUrl.trim();
    if (!cleanTitle || !cleanUrl) return;
    if (speedDialModal?.mode === 'add') {
      onAddSpeedDial(cleanTitle, normalizeInputToUrl(cleanUrl, prefs.searchEngine));
    } else if (speedDialModal?.mode === 'edit') {
      onUpdateSpeedDial({
        ...speedDialModal.item,
        title: cleanTitle,
        url: normalizeInputToUrl(cleanUrl, prefs.searchEngine),
        shortCode: cleanTitle.slice(0, 2).toUpperCase(),
      });
    }
    setSpeedDialModal(null);
  };

  const normalTabs = tabsState.tabs.filter((t) => !t.isIncognito);
  const incognitoTabs = tabsState.tabs.filter((t) => t.isIncognito);
  const displayedTabs = tabSwitcherMode === 'normal' ? normalTabs : incognitoTabs;

  const shellSurface = activeTab.isIncognito
    ? 'bg-[#171321] text-[#F3EEFF]'
    : isOledDark
      ? 'bg-black text-slate-100'
      : 'bg-[#F8FAFC] text-slate-900';

  const barSurface = activeTab.isIncognito
    ? 'bg-[#1E182B] border-[#332949] text-[#F3EEFF]'
    : isOledDark
      ? 'bg-[#0B0F17] border-slate-800 text-slate-100'
      : 'bg-white border-slate-200 text-slate-900';

  const addressBarElement = (
    <div className={`relative border-t border-b ${barSurface} shrink-0`}>
      {/* 2px animated loading bar */}
      <div className="h-[2px] w-full overflow-hidden bg-transparent">
        {isLoadingPulse && (
          <div className="h-full w-3/4 bg-[#00A8CC] transition-transform duration-300" />
        )}
      </div>

      <div className="flex items-center gap-1 px-2 py-1.5">
        <button
          type="button"
          onClick={() => {
            setOfflineViewing(null);
            setSubScreen('browser');
            onGoHome();
          }}
          aria-label="Speed Dial Home"
          className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-xl hover:bg-slate-500/10 transition-colors"
        >
          {activeTab.isIncognito ? (
            <EyeOff className="w-4 h-4 text-violet-400" />
          ) : (
            <Home className="w-4 h-4" />
          )}
        </button>

        {/* Direct Inline Tappable URL Pill + 7-Engine Search Switcher (ZERO Popup Dialog!) */}
        <div
          className={`relative flex-1 min-w-0 flex items-center gap-1.5 h-10 px-2 rounded-xl ${
            activeTab.isIncognito
              ? 'bg-[#2A223B]'
              : isOledDark
                ? 'bg-[#141B29]'
                : 'bg-[#E6F7FC]'
          }`}
        >
          {/* Left-corner clickable 7-Engine Switcher */}
          {(isHome || showUrlEditor) && (
            <div className="relative shrink-0">
              <button
                type="button"
                data-testid="search-engine-switcher"
                onClick={() => setShowEngineMenu((v) => !v)}
                aria-label={`Switch search engine (${SEARCH_ENGINES[prefs.searchEngine].label})`}
                className="h-7 px-1.5 rounded-lg bg-white dark:bg-slate-800 border border-slate-200 dark:border-slate-700 flex items-center gap-1 hover:bg-slate-50"
              >
                <SearchEngineLogo engine={prefs.searchEngine} size={14} />
                <ChevronDown className="w-3 h-3 text-slate-600 dark:text-slate-300" />
              </button>
              {showEngineMenu && (
                <div
                  role="menu"
                  className={`absolute left-0 ${prefs.addressBarAtBottom ? 'bottom-9' : 'top-9'} z-50 w-48 rounded-xl border shadow-xl p-1 ${
                    isOledDark ? 'bg-[#0F1522] border-slate-700 text-white' : 'bg-white border-slate-200 text-slate-900'
                  }`}
                >
                  {(Object.keys(SEARCH_ENGINES) as SearchEngineId[]).map((engKey) => {
                    const eng = SEARCH_ENGINES[engKey];
                    const selected = prefs.searchEngine === engKey;
                    return (
                      <button
                        key={engKey}
                        type="button"
                        onClick={() => {
                          onUpdatePrefs({ searchEngine: engKey });
                          setShowEngineMenu(false);
                          onNotify(`Search Engine: ${eng.label}`);
                        }}
                        className={`w-full flex items-center justify-between px-2.5 py-1.5 rounded-lg text-xs text-left ${
                          selected
                            ? 'bg-cyan-500/15 text-[#0088A8] dark:text-[#00D4FF] font-bold'
                            : 'hover:bg-slate-500/10'
                        }`}
                      >
                        <span className="flex items-center gap-2">
                          <SearchEngineLogo engine={engKey} size={15} />
                          <span>{eng.label}</span>
                        </span>
                        {selected && <Check className="w-3.5 h-3.5" />}
                      </button>
                    );
                  })}
                </div>
              )}
            </div>
          )}

          {showUrlEditor ? (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (urlInput.trim()) {
                  triggerNav(urlInput);
                }
                setShowUrlEditor(false);
              }}
              className="flex-1 min-w-0 flex items-center gap-1 h-full"
            >
              <input
                type="text"
                autoFocus
                value={urlInput}
                onChange={(e) => setUrlInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Escape') setShowUrlEditor(false);
                }}
                aria-label="Direct inline address input"
                placeholder={`Search ${SEARCH_ENGINES[prefs.searchEngine].label} or type URL…`}
                className="flex-1 min-w-0 bg-transparent text-xs outline-none"
              />
              <button
                type="submit"
                className="px-2 py-1 rounded-lg bg-[#0088A8] text-white text-[10.5px] font-bold shrink-0"
              >
                Go
              </button>
              <button
                type="button"
                onClick={() => setShowUrlEditor(false)}
                aria-label="Cancel address editing"
                className="w-6 h-6 flex items-center justify-center rounded-md hover:bg-slate-500/15 shrink-0"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </form>
          ) : (
            <button
              type="button"
              onClick={openUrlEditorModal}
              aria-label="Edit URL or search"
              className="flex-1 min-w-0 flex items-center gap-2 text-left h-full"
            >
              {isHome ? (
                <Globe className="w-3.5 h-3.5 shrink-0 opacity-60" />
              ) : offlineViewing ? (
                <FileDown className="w-4 h-4 shrink-0 text-teal-500" />
              ) : isSecureUrl(activeTab.url) ? (
                <Lock className="w-3.5 h-3.5 shrink-0 text-emerald-500" />
              ) : (
                <ShieldAlert className="w-4 h-4 shrink-0 text-amber-500" />
              )}
              <span className="text-xs font-medium truncate">
                {offlineViewing
                  ? `Offline · ${extractDisplayHost(offlineViewing.sourceUrl)}`
                  : isHome
                    ? `Search ${SEARCH_ENGINES[prefs.searchEngine].label} or type URL`
                    : extractDisplayHost(activeTab.url)}
              </span>
            </button>
          )}

          {!isHome && !showUrlEditor && (
            <div className="flex items-center gap-0.5 shrink-0">
              <button
                type="button"
                onClick={() => setShowShieldModal(true)}
                aria-label="NavAI Privacy Shield"
                title="Offline AdBlock Shield"
                className="h-7 px-1.5 flex items-center gap-1 rounded-lg hover:bg-slate-500/15"
              >
                <Shield
                  className={`w-3.5 h-3.5 ${
                    adBlockEnabled ? 'text-emerald-500' : 'opacity-50'
                  }`}
                />
                {pageShieldData.blockedCount > 0 && (
                  <span className="text-[10px] font-bold text-emerald-600 dark:text-emerald-400 tabular-nums">
                    {pageShieldData.blockedCount}
                  </span>
                )}
              </button>

              <button
                type="button"
                onClick={() => {
                  setIsLoadingPulse(true);
                  onReload();
                  window.setTimeout(() => setIsLoadingPulse(false), 300);
                }}
                aria-label="Reload page"
                className="w-7 h-7 flex items-center justify-center rounded-lg hover:bg-slate-500/15 shrink-0"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${isLoadingPulse ? 'animate-spin' : ''}`} />
              </button>
            </div>
          )}
        </div>

        {/* Quick AI Status Button */}
        <button
          type="button"
          data-testid="mobile-sparkles-btn"
          onClick={() => setShowQuickAiSheet(true)}
          aria-label="Quick AI Status"
          title={BRAND_CONFIG.mcpEngineStatus}
          className={`min-h-[40px] min-w-[36px] flex items-center justify-center rounded-xl hover:bg-slate-500/10 transition-colors ${
            mcp.connected || aiState.bridgeReachable
              ? 'text-emerald-500'
              : 'text-[#0096C7] dark:text-[#00D4FF]'
          }`}
        >
          <Sparkles className="w-4 h-4" />
        </button>

        {/* Tab Count Square Badge (Tap: Switcher | Long-Press: New Tab) */}
        <button
          type="button"
          data-testid="tab-counter-btn"
          onPointerDown={() => {
            tabLongPressTriggeredRef.current = false;
            tabLongPressRef.current = window.setTimeout(() => {
              tabLongPressTriggeredRef.current = true;
              onNewTab(activeTab.isIncognito);
              onNotify(activeTab.isIncognito ? 'New Private Tab opened' : 'New Tab opened');
            }, 460);
          }}
          onPointerUp={() => {
            if (tabLongPressRef.current !== null) {
              window.clearTimeout(tabLongPressRef.current);
              tabLongPressRef.current = null;
            }
          }}
          onPointerCancel={() => {
            if (tabLongPressRef.current !== null) {
              window.clearTimeout(tabLongPressRef.current);
              tabLongPressRef.current = null;
            }
          }}
          onContextMenu={(e) => {
            e.preventDefault();
            onNewTab(activeTab.isIncognito);
            onNotify('New Tab opened');
          }}
          onClick={() => {
            if (tabLongPressTriggeredRef.current) {
              tabLongPressTriggeredRef.current = false;
              return;
            }
            setTabSwitcherMode(activeTab.isIncognito ? 'incognito' : 'normal');
            setShowTabSwitcher(true);
          }}
          aria-label={`Open tab switcher or hold for new tab (${tabsState.tabs.length} tabs)`}
          title="Tap for Tabs · Hold for New Tab"
          className="min-h-[40px] min-w-[36px] flex items-center justify-center rounded-xl hover:bg-slate-500/10 transition-colors"
        >
          <span className="w-6 h-6 rounded-md border-[1.75px] border-current flex items-center justify-center text-[11px] font-bold tabular-nums">
            {tabsState.tabs.length > 99 ? '∞' : tabsState.tabs.length}
          </span>
        </button>

        {/* 3-Dot Menu */}
        <button
          type="button"
          onClick={() => setShowMenu(true)}
          aria-label="Open browser menu"
          className="min-h-[40px] min-w-[36px] flex items-center justify-center rounded-xl hover:bg-slate-500/10 transition-colors"
        >
          <MoreVertical className="w-4 h-4" />
        </button>
      </div>
    </div>
  );

  return (
    <div
      data-testid="navai-browser-shell"
      data-theme={prefs.themeMode}
      data-bar-position={prefs.addressBarAtBottom ? 'bottom' : 'top'}
      className={`relative flex flex-col w-full h-full sm:rounded-2xl sm:border overflow-hidden sm:shadow-lg ${
        isOledDark || activeTab.isIncognito ? 'sm:border-slate-800' : 'sm:border-slate-200'
      } ${shellSurface}`}
    >
      {/* Cyan-Sky-Blue Android-style status strip (NEVER black) */}
      <div
        className={`flex items-center justify-between px-4 py-2 text-[11px] font-medium shrink-0 ${
          activeTab.isIncognito
            ? 'bg-[#171321] text-violet-300'
            : isOledDark
              ? 'bg-[#081520] text-cyan-300'
              : 'bg-[#E6F7FC] text-[#055160]'
        }`}
      >
        <span className="flex items-center gap-1.5">
          <span className="font-semibold">{BRAND_CONFIG.appName}</span>
          <span aria-hidden="true">·</span>
          <span>{activeTab.isIncognito ? 'Incognito' : activeTab.isDesktopMode ? 'Desktop UA' : 'Mobile Chrome'}</span>
        </span>
        <span className="font-mono tabular-nums">v{BRAND_CONFIG.versionName}</span>
      </div>

      {/* Top Address Bar when user configures Top placement */}
      {subScreen === 'browser' && !prefs.addressBarAtBottom && addressBarElement}

      {/* Find in Page Bar */}
      {subScreen === 'browser' && showFindBar && (
        <div className={`flex items-center gap-1.5 px-2.5 py-2 border-b ${barSurface} shrink-0`}>
          <input
            type="text"
            value={findQuery}
            onChange={(e) => {
              setFindQuery(e.target.value);
              setFindIndex(0);
            }}
            aria-label="Find in page"
            placeholder="Find in page..."
            className={`flex-1 min-w-0 h-9 px-2.5 rounded-lg text-xs border outline-none ${
              activeTab.isIncognito
                ? 'bg-[#2A223B] border-[#42365E] text-[#F3EEFF] placeholder:text-violet-300/60'
                : isOledDark
                  ? 'bg-slate-900 border-slate-700 text-white'
                  : 'bg-white border-slate-300 text-slate-900'
            }`}
          />
          <span data-testid="find-match-count" className="text-xs font-mono tabular-nums px-1 opacity-75">
            {totalFindMatches === 0 ? '0/0' : `${(findIndex % totalFindMatches) + 1}/${totalFindMatches}`}
          </span>
          <button
            type="button"
            disabled={totalFindMatches === 0}
            onClick={() => setFindIndex((i) => (i - 1 + totalFindMatches) % totalFindMatches)}
            aria-label="Previous match"
            className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-slate-500/10 disabled:opacity-40"
          >
            <ChevronUp className="w-4 h-4" />
          </button>
          <button
            type="button"
            disabled={totalFindMatches === 0}
            onClick={() => setFindIndex((i) => (i + 1) % totalFindMatches)}
            aria-label="Next match"
            className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-slate-500/10 disabled:opacity-40"
          >
            <ChevronDown className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={() => {
              setShowFindBar(false);
              setFindQuery('');
            }}
            aria-label="Close find in page"
            className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-slate-500/10"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}

      {/* MAIN VIEWPORT */}
      <div ref={viewportRef} className="flex-1 overflow-y-auto relative">
        {subScreen === 'browser' && isHome && (
          <div className="px-5 py-7 flex flex-col items-center">
            <div className="flex items-center gap-2.5 mt-2">
              {activeTab.isIncognito ? (
                <div className="w-9 h-9 rounded-xl bg-violet-500/20 flex items-center justify-center">
                  <EyeOff className="w-5 h-5 text-violet-300" />
                </div>
              ) : (
                <NavAiLogo size={36} />
              )}
              <h2 className="text-xl font-bold tracking-tight">
                {activeTab.isIncognito ? 'Incognito Tab' : BRAND_CONFIG.appName}
              </h2>
            </div>

            <p className="text-xs opacity-70 mt-1.5 text-center">
              {activeTab.isIncognito
                ? 'No history, form data, or third-party cookies saved'
                : `100% Offline Speed Dial · Zero personal data saved · ${SEARCH_ENGINES[prefs.searchEngine].label}`}
            </p>

            {/* Ergonomic Home Search Box */}
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (homeSearch.trim()) {
                  triggerNav(homeSearch);
                  setHomeSearch('');
                }
              }}
              className="w-full mt-5"
            >
              <label htmlFor="speed-dial-search" className="sr-only">
                Search or enter website address
              </label>
              <div
                className={`flex items-center gap-2 h-11 px-3.5 rounded-2xl border ${
                  activeTab.isIncognito
                    ? 'bg-[#261F36] border-[#3E3357]'
                    : isOledDark
                      ? 'bg-[#0F1522] border-slate-800'
                      : 'bg-white border-slate-200 shadow-xs'
                }`}
              >
                <Search className="w-4 h-4 opacity-60 shrink-0" />
                <input
                  id="speed-dial-search"
                  type="text"
                  value={homeSearch}
                  onChange={(e) => setHomeSearch(e.target.value)}
                  placeholder={`Search ${SEARCH_ENGINES[prefs.searchEngine].label} or type URL`}
                  className="flex-1 bg-transparent text-sm outline-none min-w-0"
                />
                {homeSearch && (
                  <button
                    type="submit"
                    className="text-xs font-semibold text-[#0088A8] dark:text-[#00D4FF] px-2 py-1"
                  >
                    Go
                  </button>
                )}
              </div>
            </form>

            {/* 4-Column Customizable Speed Dial Grid */}
            <div className="w-full grid grid-cols-4 gap-y-4 gap-x-1.5 mt-6">
              {speedDial.map((item) => (
                <div key={item.id} className="group relative flex flex-col items-center">
                  <button
                    type="button"
                    onClick={() => triggerNav(item.url)}
                    onContextMenu={(e) => {
                      e.preventDefault();
                      setContextLink({ title: item.title, url: item.url });
                    }}
                    className="flex flex-col items-center w-full py-1 px-0.5 rounded-xl hover:bg-slate-500/10 transition-colors"
                  >
                    <SiteFavicon
                      url={item.url}
                      label={item.title}
                      shortCode={item.shortCode}
                      accentBg={item.accentBg}
                      size={48}
                      roundedClass="rounded-2xl"
                    />
                    <span className="mt-1.5 text-[10.5px] font-medium truncate w-full text-center tracking-tight">
                      {item.title}
                    </span>
                  </button>
                  <button
                    type="button"
                    onClick={() => handleOpenEditSpeedDial(item)}
                    aria-label={`Edit shortcut ${item.title}`}
                    className="absolute top-0 right-0 w-5 h-5 rounded-full bg-slate-900/75 text-white opacity-0 group-hover:opacity-100 focus:opacity-100 flex items-center justify-center transition-opacity"
                  >
                    <Pencil className="w-2.5 h-2.5" />
                  </button>
                </div>
              ))}

              <button
                type="button"
                onClick={handleOpenAddSpeedDial}
                className="flex flex-col items-center p-1 rounded-xl hover:bg-slate-500/10 transition-colors"
              >
                <span
                  className={`w-12 h-12 rounded-2xl border border-dashed flex items-center justify-center ${
                    isOledDark || activeTab.isIncognito
                      ? 'border-slate-700 text-slate-400'
                      : 'border-slate-300 text-slate-500'
                  }`}
                >
                  <Plus className="w-5 h-5" />
                </span>
                <span className="mt-1.5 text-[11px] font-medium opacity-75">Add Site</span>
              </button>
            </div>
          </div>
        )}

        {/* LOADED WEB PAGE / OFFLINE ARCHIVE VIEWPORT */}
        {subScreen === 'browser' && !isHome && (
          <div
            style={readerModeActive ? { fontSize: `${readerFontSize}px` } : undefined}
            className={`min-h-full p-4 transition-colors relative ${
              readerModeActive
                ? readerTheme === 'sepia'
                  ? 'bg-[#F7F1E3] text-[#2C241B] font-serif'
                  : readerTheme === 'dark'
                    ? 'bg-black text-slate-100 font-serif'
                    : 'bg-white text-slate-900 font-serif'
                : prefs.forceDarkWebPages
                  ? 'bg-[#0C0F14] text-slate-100'
                  : 'bg-white text-slate-900'
            }`}
          >
            {/* Phase 4A Saved Recipe Found Chip (Clean v1.2.0 — zero Video Found bloat) */}
            {!offlineViewing && !readerModeActive && matchingRecipes.length > 0 && (
              <div className="flex flex-wrap justify-end gap-1.5 mb-2">
                <button
                  type="button"
                  data-testid="saved-recipe-found-chip"
                  onClick={() => setShowRecipesModal(true)}
                  className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-emerald-600 text-white text-[11px] font-semibold shadow-sm hover:bg-emerald-700 transition-colors"
                >
                  <Bolt className="w-3.5 h-3.5 text-amber-300" />
                  Saved Recipe Found (0 AI Tokens)
                </button>
              </div>
            )}

            {/* Reader Mode Top Exit Banner */}
            {readerModeActive && (
              <div className="flex items-center justify-between pb-2 mb-3 border-b border-current/15 font-sans text-xs">
                <span className="font-bold">NavAI Reader Mode ({readerTheme})</span>
                <button
                  type="button"
                  onClick={() => setReaderModeActive(false)}
                  className="px-2.5 py-1 rounded-lg border border-current/30 text-[11px] font-semibold"
                >
                  Exit Reader
                </button>
              </div>
            )}

            {/* Translator Active Banner */}
            {translatorLang !== 'orig' && (
              <div className="flex items-center justify-between px-3 py-1.5 mb-3 rounded-xl bg-emerald-500/10 border border-emerald-500/30 font-sans text-[11px]">
                <span>Translated to {translatorLang === 'hi' ? 'Hindi (हिंदी)' : 'English'}</span>
                <button
                  type="button"
                  onClick={() => setTranslatorLang('orig')}
                  className="font-bold underline"
                >
                  Restore Original
                </button>
              </div>
            )}

            {offlineViewing ? (
              <article className="space-y-4">
                <div className="flex items-center justify-between text-xs text-teal-600 dark:text-teal-400 font-medium">
                  <span>Saved Offline MHTML Archive · {offlineViewing.fileName}</span>
                  <button
                    type="button"
                    onClick={() => setOfflineViewing(null)}
                    className="underline"
                  >
                    Exit Offline View
                  </button>
                </div>
                <h2 className="text-lg font-bold">{highlightMatches(offlineViewing.title, findQuery)}</h2>
                <p className="text-sm leading-relaxed opacity-85">
                  {highlightMatches(offlineViewing.snapshotText, findQuery)}
                </p>
              </article>
            ) : (
              portal && (
                <article className={`relative space-y-4 ${activeTab.isDesktopMode ? 'text-[12px]' : 'text-sm'}`}>
                  {/* 16px Glowing Cyan-White Animated AI Arrow Cursor */}
                  <GlowingArrowCursor
                    visible={Boolean(mcp.isSimulating || mcp.activeFieldId)}
                    xPercent={
                      mcp.activeFieldId === 'applicantName'
                        ? 58
                        : mcp.activeFieldId === 'fatherName'
                          ? 62
                          : mcp.activeFieldId === 'dob'
                            ? 50
                            : mcp.activeFieldId === 'state'
                              ? 48
                              : mcp.activeFieldId === 'district'
                                ? 55
                                : mcp.activeFieldId === 'block'
                                  ? 60
                                  : 52
                    }
                    yPercent={
                      mcp.activeFieldId === 'applicantName'
                        ? 34
                        : mcp.activeFieldId === 'fatherName'
                          ? 42
                          : mcp.activeFieldId === 'dob'
                            ? 50
                            : mcp.activeFieldId === 'state'
                              ? 58
                              : mcp.activeFieldId === 'district'
                                ? 65
                                : mcp.activeFieldId === 'block'
                                  ? 72
                                  : 46
                    }
                    clicking={Boolean(mcp.activeFieldId)}
                    label={mcp.liveActionMessage || 'Operating active control'}
                  />

                  <div className="flex items-center justify-between gap-2 pb-2 border-b border-slate-200/70 dark:border-slate-800">
                    <div className="min-w-0">
                      <p className="text-[11px] font-mono opacity-65 truncate">
                        {portal.domain} · {activeTab.isDesktopMode ? 'Desktop Site' : 'Mobile Chrome'}
                        {prefs.forceDarkWebPages ? ' · Force Dark' : ''}
                      </p>
                      <h2 className="text-base font-bold mt-0.5 leading-snug">
                        {highlightMatches(translateDemoText(portal.heading), findQuery)}
                      </h2>
                    </div>
                    <div className="flex items-center gap-1 shrink-0">
                      <button
                        type="button"
                        data-testid="mobile-context-menu-trigger"
                        onClick={() => setContextLink({ title: portal.title, url: activeTab.url })}
                        aria-label="Open link context menu"
                        className="px-2 py-1 rounded-lg border border-slate-300 dark:border-slate-700 text-[10.5px] font-semibold"
                      >
                        Link Menu
                      </button>
                      <a
                        href={activeTab.url}
                        target="_blank"
                        rel="noreferrer"
                        aria-label="Open external URL in new tab"
                        className="p-2 rounded-lg hover:bg-slate-500/10"
                      >
                        <ExternalLink className="w-4 h-4 opacity-70" />
                      </a>
                    </div>
                  </div>

                  <p className="text-xs leading-relaxed opacity-80">
                    {highlightMatches(translateDemoText(portal.subheading), findQuery)}
                  </p>

                  {!readerModeActive && portal.actionLinks && portal.actionLinks.length > 0 && (
                    <div data-testid="mobile-portal-action-links" className="flex flex-wrap gap-1.5">
                      {portal.actionLinks.map((link) => (
                        <button
                          key={link.label}
                          type="button"
                          onClick={() => triggerNav(link.url)}
                          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-xl bg-sky-500/10 border border-sky-500/30 text-[#0284C7] dark:text-[#00D4FF] text-[11px] font-semibold"
                        >
                          <span>{link.label}</span>
                          <ExternalLink className="w-3 h-3" />
                        </button>
                      ))}
                    </div>
                  )}

                  {/* Clickable Search Results (Fixes blank-page search links) */}
                  {portal.searchResults && portal.searchResults.length > 0 && !readerModeActive && (
                    <div data-testid="mobile-search-results" className="space-y-2.5">
                      {portal.searchResults.map((res) => (
                        <button
                          key={res.targetUrl}
                          type="button"
                          onClick={() => triggerNav(res.targetUrl)}
                          onContextMenu={(e) => {
                            e.preventDefault();
                            setContextLink({ title: res.title, url: res.targetUrl });
                          }}
                          className={`w-full text-left p-3 rounded-2xl border transition-colors ${
                            prefs.forceDarkWebPages
                              ? 'bg-[#121925] border-slate-800 hover:border-cyan-500/60'
                              : 'bg-white border-slate-200 hover:border-[#0284C7] shadow-xs'
                          }`}
                        >
                          <div className="flex items-center gap-2.5">
                            <SiteFavicon
                              url={res.targetUrl}
                              label={res.title}
                              size={26}
                              roundedClass="rounded-lg"
                            />
                            <div className="min-w-0 flex-1">
                              <p className="text-[11px] font-mono text-emerald-600 dark:text-emerald-400 truncate">
                                {res.displayUrl}
                              </p>
                              <p className="text-xs font-bold text-[#0369A1] dark:text-[#38BDF8] leading-snug line-clamp-2">
                                {highlightMatches(res.title, findQuery)}
                              </p>
                            </div>
                          </div>
                          <p className="text-[11px] opacity-80 mt-1.5 leading-relaxed">
                            {highlightMatches(res.snippet, findQuery)}
                          </p>
                        </button>
                      ))}
                    </div>
                  )}

                  {/* Phase 2 Interactive RTPS Bihar Form (Cascading Dropdowns + AI Auto-Fill + Manual Upload Pause) */}
                  {portal.hasInteractiveRtpsForm && !readerModeActive && (
                    <RtpsInteractiveForm
                      form={rtpsForm}
                      activeFieldId={mcp.activeFieldId}
                      humanPauseFieldId={mcp.humanPause?.fieldId}
                      forceDark={prefs.forceDarkWebPages}
                      onChange={(patch) => setRtpsForm((prev) => ({ ...prev, ...patch }))}
                      onOpenMcpSheet={() => setSubScreen('ai_automation')}
                      onAttemptFinalSubmit={() => {
                        setRtpsForm((prev) => ({
                          ...prev,
                          submittedMessage: 'Verified & submitted manually by human user! (Zero PII stored by NavAI)',
                        }));
                        onNotify('Manual Final Submit completed');
                      }}
                    />
                  )}

                  {aiState.customCosmeticRules.some(
                    (r) => r.host.toLowerCase() === extractDisplayHost(activeTab.url).toLowerCase()
                  ) && (
                    <div className="px-3 py-2 rounded-xl border border-amber-300 dark:border-amber-700 bg-amber-50 dark:bg-amber-950/30 text-amber-800 dark:text-amber-200 text-[11px] flex items-center justify-between gap-2">
                      <span>Element hidden on {extractDisplayHost(activeTab.url)}</span>
                      <button
                        type="button"
                        onClick={() => {
                          const host = extractDisplayHost(activeTab.url).toLowerCase();
                          setAiState((prev) => ({
                            ...prev,
                            customCosmeticRules: prev.customCosmeticRules.filter(
                              (r) => r.host.toLowerCase() !== host
                            ),
                          }));
                          onNotify('Blocked elements restored');
                        }}
                        className="px-2 py-0.5 rounded-lg bg-amber-600 text-white font-semibold"
                      >
                        Restore
                      </button>
                    </div>
                  )}

                  <div className={activeTab.isDesktopMode ? 'grid grid-cols-2 gap-3' : 'space-y-3'}>
                    {portal.sections.map((section) => {
                      const host = extractDisplayHost(activeTab.url).toLowerCase();
                      const selectorKey = `section:${section.title}`;
                      const hiddenByBlocker = aiState.customCosmeticRules.some(
                        (r) => r.host.toLowerCase() === host && r.selector === selectorKey
                      );
                      if (hiddenByBlocker) return null;
                      return (
                        <section
                          key={section.title}
                          className={`p-3.5 rounded-xl border ${
                            readerModeActive
                              ? 'border-current/15 bg-transparent'
                              : prefs.forceDarkWebPages
                                ? 'bg-[#141923] border-slate-800'
                                : 'bg-slate-50 border-slate-200/80'
                          }`}
                        >
                          <h3 className="text-xs font-semibold">
                            {highlightMatches(translateDemoText(section.title), findQuery)}
                          </h3>
                          <p className="text-xs mt-1.5 leading-relaxed opacity-80">
                            {highlightMatches(translateDemoText(section.body), findQuery)}
                          </p>
                        </section>
                      );
                    })}
                  </div>

                  {/* Manual File Upload Test (100% manual per Phase 1 spec) */}
                  {portal.hasManualUploadDemo && !readerModeActive && (
                    <div
                      className={`p-3.5 rounded-xl border ${
                        prefs.forceDarkWebPages
                          ? 'bg-[#111827] border-slate-700'
                          : 'bg-sky-50/70 border-sky-200'
                      }`}
                    >
                      <p className="text-xs font-semibold flex items-center gap-1.5">
                        <Upload className="w-3.5 h-3.5 text-[#0088A8]" />
                        Manual Document Upload Test (&lt;input type=&quot;file&quot;&gt;)
                      </p>
                      <p className="text-[11px] opacity-75 mt-1">
                        Files are chosen 100% manually by the user via native file picker — never automated or stored.
                      </p>
                      <label className="mt-2.5 inline-flex items-center gap-2 px-3 py-1.5 rounded-lg bg-[#0B132B] text-white text-xs font-medium cursor-pointer hover:bg-[#162347] transition-colors">
                        <span>Choose File Manually</span>
                        <input
                          type="file"
                          className="sr-only"
                          onChange={(e) => {
                            const file = e.target.files?.[0];
                            setSelectedUploadName(file ? `${file.name} (${Math.max(1, Math.round(file.size / 1024))} KB)` : null);
                          }}
                        />
                      </label>
                      {selectedUploadName && (
                        <p className="text-[11px] font-mono mt-2 text-emerald-600 dark:text-emerald-400">
                          Selected: {selectedUploadName}
                        </p>
                      )}
                    </div>
                  )}

                  {/* Downloadable Receipt / Notice triggering Downloads Manager */}
                  {portal.sampleDownload && !readerModeActive && (
                    <button
                      type="button"
                      onClick={() =>
                        onTriggerDownload(
                          portal.sampleDownload!.fileName,
                          activeTab.url,
                          portal.sampleDownload!.sizeLabel
                        )
                      }
                      className="w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl bg-[#0B132B] text-white text-xs font-medium hover:bg-[#15234A] transition-colors"
                    >
                      <span className="flex items-center gap-2">
                        <Download className="w-4 h-4 text-[#00D4FF]" />
                        {portal.sampleDownload.label}
                      </span>
                      <span className="font-mono opacity-75">{portal.sampleDownload.sizeLabel}</span>
                    </button>
                  )}
                </article>
              )
            )}

            {/* Auto-Scroll Stop Floating Pill */}
            {autoScrollActive && (
              <button
                type="button"
                onClick={() => setAutoScrollActive(false)}
                className="sticky bottom-3 left-full -translate-x-2 px-3 py-1.5 rounded-full bg-slate-900 text-white text-[11px] font-bold shadow-lg"
              >
                Auto-Scroll · Tap to Stop
              </button>
            )}
          </div>
        )}

        {/* BOOKMARKS SUB-SCREEN */}
        {subScreen === 'bookmarks' && (
          <div className="p-4 space-y-3">
            <div className="flex items-center gap-2 pb-2 border-b border-slate-200 dark:border-slate-800">
              <button
                type="button"
                onClick={() => setSubScreen('browser')}
                aria-label="Back to browser"
                className="w-9 h-9 flex items-center justify-center rounded-xl hover:bg-slate-500/10"
              >
                <ArrowLeft className="w-4 h-4" />
              </button>
              <h3 className="text-sm font-bold">Bookmarks ({bookmarks.length})</h3>
            </div>
            {bookmarks.length === 0 ? (
              <p className="text-xs opacity-65 text-center py-12">No bookmarks saved yet.</p>
            ) : (
              <div className="divide-y divide-slate-200/70 dark:divide-slate-800">
                {bookmarks.map((bm) => (
                  <div key={bm.id} className="py-2.5 flex items-center justify-between gap-2">
                    {editingBookmarkId === bm.id ? (
                      <div className="flex-1 space-y-1.5">
                        <input
                          type="text"
                          value={bmEditTitle}
                          onChange={(e) => setBmEditTitle(e.target.value)}
                          className="w-full h-8 px-2 text-xs rounded border border-slate-300 dark:border-slate-700 bg-transparent"
                        />
                        <input
                          type="text"
                          value={bmEditUrl}
                          onChange={(e) => setBmEditUrl(e.target.value)}
                          className="w-full h-8 px-2 text-xs rounded border border-slate-300 dark:border-slate-700 bg-transparent font-mono"
                        />
                        <div className="flex gap-2">
                          <button
                            type="button"
                            onClick={() => {
                              onUpdateBookmark(bm.id, bmEditTitle, bmEditUrl);
                              setEditingBookmarkId(null);
                            }}
                            className="text-xs font-semibold text-[#0088A8]"
                          >
                            Save
                          </button>
                          <button
                            type="button"
                            onClick={() => setEditingBookmarkId(null)}
                            className="text-xs opacity-70"
                          >
                            Cancel
                          </button>
                        </div>
                      </div>
                    ) : (
                      <>
                        <button
                          type="button"
                          onClick={() => triggerNav(bm.url)}
                          className="flex-1 min-w-0 text-left flex items-center gap-2.5"
                        >
                          <SiteFavicon url={bm.url} label={bm.title} size={32} roundedClass="rounded-lg" />
                          <div className="min-w-0 flex-1">
                            <p className="text-xs font-semibold truncate">{bm.title}</p>
                            <p className="text-[11px] opacity-65 truncate font-mono">
                              {extractDisplayHost(bm.url)}
                            </p>
                          </div>
                        </button>
                        <div className="flex items-center gap-1 shrink-0">
                          <button
                            type="button"
                            onClick={() => {
                              setEditingBookmarkId(bm.id);
                              setBmEditTitle(bm.title);
                              setBmEditUrl(bm.url);
                            }}
                            aria-label={`Edit bookmark ${bm.title}`}
                            className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-slate-500/10"
                          >
                            <Pencil className="w-3.5 h-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={() => onDeleteBookmark(bm.id)}
                            aria-label={`Delete bookmark ${bm.title}`}
                            className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-red-500/10 text-red-500"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      </>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {/* HISTORY SUB-SCREEN */}
        {subScreen === 'history' && (
          <div className="p-4 space-y-3">
            <div className="flex items-center justify-between gap-2 pb-2 border-b border-slate-200 dark:border-slate-800">
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setSubScreen('browser')}
                  aria-label="Back to browser"
                  className="w-9 h-9 flex items-center justify-center rounded-xl hover:bg-slate-500/10"
                >
                  <ArrowLeft className="w-4 h-4" />
                </button>
                <h3 className="text-sm font-bold">History</h3>
              </div>
              {history.length > 0 && (
                <button
                  type="button"
                  onClick={onClearAllBrowsingData}
                  className="text-xs font-semibold text-red-600 dark:text-red-400 px-2.5 py-1.5 rounded-lg hover:bg-red-500/10"
                >
                  Clear All
                </button>
              )}
            </div>

            <input
              type="text"
              value={historySearch}
              onChange={(e) => setHistorySearch(e.target.value)}
              aria-label="Search history"
              placeholder="Search browsing history..."
              className="w-full h-9 px-3 rounded-xl text-xs border border-slate-300 dark:border-slate-700 bg-transparent outline-none"
            />

            {groupedHistory.length === 0 ? (
              <p className="text-xs opacity-65 text-center py-10">
                No browsing history. Incognito visits are never recorded.
              </p>
            ) : (
              <div className="space-y-4">
                {groupedHistory.map((group) => (
                  <div key={group.label}>
                    <p className="text-[11px] font-bold text-[#0088A8] dark:text-[#00D4FF] mb-1.5">
                      {group.label}
                    </p>
                    <div className="divide-y divide-slate-200/70 dark:divide-slate-800">
                      {group.items.map((item) => (
                        <div key={item.id} className="py-2 flex items-center justify-between gap-2">
                          <button
                            type="button"
                            onClick={() => triggerNav(item.url)}
                            className="flex-1 min-w-0 text-left flex items-center gap-2.5"
                          >
                            <SiteFavicon url={item.url} label={item.title} size={28} roundedClass="rounded-lg" />
                            <div className="min-w-0 flex-1">
                              <p className="text-xs font-medium truncate">{item.title}</p>
                              <p className="text-[11px] opacity-65 truncate font-mono">
                                {extractDisplayHost(item.url)}
                              </p>
                            </div>
                          </button>
                          <button
                            type="button"
                            onClick={() => onDeleteHistoryItem(item.id)}
                            aria-label={`Delete history ${item.title}`}
                            className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-red-500/10 text-red-500"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {/* DOWNLOADS & SAVED OFFLINE SUB-SCREEN */}
        {subScreen === 'downloads' && (
          <div className="p-4 space-y-3">
            <div className="flex items-center gap-2 pb-2 border-b border-slate-200 dark:border-slate-800">
              <button
                type="button"
                onClick={() => setSubScreen('browser')}
                aria-label="Back to browser"
                className="w-9 h-9 flex items-center justify-center rounded-xl hover:bg-slate-500/10"
              >
                <ArrowLeft className="w-4 h-4" />
              </button>
              <h3 className="text-sm font-bold">Downloads &amp; Offline Pages</h3>
            </div>

            <div className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-slate-200/70 dark:bg-slate-800/80">
              <button
                type="button"
                onClick={() => setDownloadsTab('downloads')}
                className={`py-1.5 text-xs font-semibold rounded-lg transition-colors ${
                  downloadsTab === 'downloads'
                    ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                    : 'opacity-70'
                }`}
              >
                Downloads ({downloads.length})
              </button>
              <button
                type="button"
                onClick={() => setDownloadsTab('offline')}
                className={`py-1.5 text-xs font-semibold rounded-lg transition-colors ${
                  downloadsTab === 'offline'
                    ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                    : 'opacity-70'
                }`}
              >
                Saved MHTML ({savedPages.length})
              </button>
            </div>

            {downloadsTab === 'downloads' ? (
              downloads.length === 0 ? (
                <p className="text-xs opacity-65 text-center py-10">
                  No files downloaded yet. Open RTPS Bihar or SSC Portal to test PDF download.
                </p>
              ) : (
                <div className="divide-y divide-slate-200/70 dark:divide-slate-800">
                  {downloads.map((dl) => (
                    <div key={dl.id} className="py-2.5 flex items-center justify-between gap-2">
                      <div className="min-w-0 flex-1">
                        <p className="text-xs font-semibold truncate">{dl.fileName}</p>
                        <p className="text-[11px] opacity-65">
                          {dl.status} · {dl.sizeLabel} · Downloads/NavAI/
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={() => onDeleteDownload(dl.id)}
                        aria-label={`Delete download ${dl.fileName}`}
                        className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-red-500/10 text-red-500"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))}
                </div>
              )
            ) : savedPages.length === 0 ? (
              <p className="text-xs opacity-65 text-center py-10">
                No offline MHTML pages saved yet. Use the menu on any page to save offline.
              </p>
            ) : (
              <div className="divide-y divide-slate-200/70 dark:divide-slate-800">
                {savedPages.map((pg) => (
                  <div key={pg.id} className="py-2.5 flex items-center justify-between gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setOfflineViewing(pg);
                        setSubScreen('browser');
                      }}
                      className="flex-1 min-w-0 text-left"
                    >
                      <p className="text-xs font-semibold truncate">{pg.title}</p>
                      <p className="text-[11px] opacity-65 font-mono truncate">{pg.fileName}</p>
                    </button>
                    <button
                      type="button"
                      onClick={() => onDeleteSavedPage(pg.id)}
                      aria-label={`Delete saved page ${pg.title}`}
                      className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-red-500/10 text-red-500"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {/* SETTINGS SUB-SCREEN */}
        {subScreen === 'settings' && (
          <div className="p-4 space-y-4">
            <div className="flex items-center gap-2 pb-2 border-b border-slate-200 dark:border-slate-800">
              <button
                type="button"
                onClick={() => setSubScreen('browser')}
                aria-label="Back to browser"
                className="w-9 h-9 flex items-center justify-center rounded-xl hover:bg-slate-500/10"
              >
                <ArrowLeft className="w-4 h-4" />
              </button>
              <h3 className="text-sm font-bold">Settings</h3>
            </div>

            {/* AI & AUTOMATION TOP GROUP */}
            <button
              type="button"
              data-testid="settings-ai-automation-row"
              onClick={() => setSubScreen('ai_automation')}
              className="w-full p-3 rounded-2xl border border-sky-300/80 dark:border-sky-800 bg-sky-50/70 dark:bg-sky-900/25 flex items-center justify-between gap-2 text-left hover:bg-sky-100/70 dark:hover:bg-sky-900/40 transition-colors"
            >
              <div className="flex items-center gap-2.5 min-w-0">
                <div className="w-8 h-8 rounded-xl bg-[#0284C7] text-white flex items-center justify-center shrink-0">
                  <Sparkles className="w-4 h-4" />
                </div>
                <div className="min-w-0">
                  <p className="text-xs font-bold text-[#0369A1] dark:text-[#00D4FF]">AI Automation</p>
                  <p className="text-[11px] opacity-75 truncate">
                    Live Bridge, Grok AI, Sarvam, Custom APIs ({splitConnectorsByLiveState(aiState.connectors).connectedModels.length} connected)
                  </p>
                </div>
              </div>
              <ArrowRight className="w-4 h-4 text-[#0284C7] shrink-0" />
            </button>

            <div>
              <p className="text-[11px] font-bold text-[#0088A8] dark:text-[#00D4FF] mb-2">
                App Theme
              </p>
              <div className="grid grid-cols-3 gap-1.5">
                {(['LIGHT', 'OLED_DARK', 'SYSTEM'] as AppThemeMode[]).map((mode) => (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => onUpdatePrefs({ themeMode: mode })}
                    className={`py-2 px-2 text-xs font-medium rounded-xl border transition-colors ${
                      prefs.themeMode === mode
                        ? 'bg-[#0B132B] text-white border-[#0B132B] dark:bg-[#00D4FF] dark:text-[#0B132B] dark:border-[#00D4FF]'
                        : 'border-slate-300 dark:border-slate-700'
                    }`}
                  >
                    {mode === 'OLED_DARK' ? 'OLED Dark' : mode === 'LIGHT' ? 'Light' : 'System'}
                  </button>
                ))}
              </div>
            </div>

            <div>
              <p className="text-[11px] font-bold text-[#0088A8] dark:text-[#00D4FF] mb-2">
                Search Engine
              </p>
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-1.5">
                {(Object.keys(SEARCH_ENGINES) as SearchEngineId[]).map((engine) => (
                  <button
                    key={engine}
                    type="button"
                    onClick={() => onUpdatePrefs({ searchEngine: engine })}
                    className={`py-2 px-2 text-xs font-medium rounded-xl border transition-colors flex items-center justify-center gap-1.5 ${
                      prefs.searchEngine === engine
                        ? 'bg-[#0B132B] text-white border-[#0B132B] dark:bg-[#00D4FF] dark:text-[#0B132B] dark:border-[#00D4FF]'
                        : 'border-slate-300 dark:border-slate-700'
                    }`}
                  >
                    <SearchEngineLogo engine={engine} size={14} />
                    <span className="truncate">{SEARCH_ENGINES[engine].label}</span>
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2.5 pt-1">
              {[
                {
                  label: 'Bottom Address Bar',
                  desc: 'One-handed thumb ergonomics (disable for Top bar)',
                  checked: prefs.addressBarAtBottom,
                  onToggle: () => onUpdatePrefs({ addressBarAtBottom: !prefs.addressBarAtBottom }),
                },
                {
                  label: 'Force Dark Web Pages',
                  desc: 'Algorithmic darkening + CSS fallback for bright portals',
                  checked: prefs.forceDarkWebPages,
                  onToggle: () => onUpdatePrefs({ forceDarkWebPages: !prefs.forceDarkWebPages }),
                },
                {
                  label: 'Pull-to-Refresh',
                  desc: 'Only at scrollY == 0; disable while filling forms',
                  checked: prefs.pullToRefreshEnabled,
                  onToggle: () => onUpdatePrefs({ pullToRefreshEnabled: !prefs.pullToRefreshEnabled }),
                },
                {
                  label: 'Save Browsing History',
                  desc: 'Incognito tabs never record history',
                  checked: prefs.saveHistoryEnabled,
                  onToggle: () => onUpdatePrefs({ saveHistoryEnabled: !prefs.saveHistoryEnabled }),
                },
                {
                  label: 'Always Use HTTPS',
                  desc: 'Automatically upgrade insecure http:// links',
                  checked: prefs.alwaysUseHttps ?? true,
                  onToggle: () => onUpdatePrefs({ alwaysUseHttps: !(prefs.alwaysUseHttps ?? true) }),
                },
                {
                  label: 'Stop External App Redirects',
                  desc: 'Keep intent:// & market:// links safely inside NavAI',
                  checked: prefs.stopAppRedirects ?? true,
                  onToggle: () => onUpdatePrefs({ stopAppRedirects: !(prefs.stopAppRedirects ?? true) }),
                },
              ].map((row) => (
                <div
                  key={row.label}
                  className="flex items-center justify-between gap-3 py-1.5 border-b border-slate-200/60 dark:border-slate-800/80"
                >
                  <div>
                    <p className="text-xs font-semibold">{row.label}</p>
                    <p className="text-[11px] opacity-65">{row.desc}</p>
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={row.checked}
                    aria-label={row.label}
                    onClick={row.onToggle}
                    className={`w-10 h-6 rounded-full p-0.5 transition-colors shrink-0 ${
                      row.checked ? 'bg-[#0096C7]' : 'bg-slate-400/50'
                    }`}
                  >
                    <span
                      className={`block w-5 h-5 rounded-full bg-white shadow-xs transition-transform ${
                        row.checked ? 'translate-x-4' : 'translate-x-0'
                      }`}
                    />
                  </button>
                </div>
              ))}
            </div>

            {/* v1.4.0 Keep Screen Awake (Anti-15s-Sleep) Settings */}
            <div className="p-3 rounded-xl border border-sky-500/35 bg-sky-500/5 space-y-2.5">
              <div className="flex items-center gap-1.5">
                <Sun className="w-3.5 h-3.5 text-[#0284C7] dark:text-[#00D4FF]" />
                <p className="text-xs font-semibold">Keep Screen Awake (Anti-15s-Sleep)</p>
              </div>
              <p className="text-[11px] opacity-75 leading-relaxed">
                Prevents your screen from turning off during live AI sessions (Wake Lock / FLAG_KEEP_SCREEN_ON).
              </p>
              {[
                {
                  testId: 'mobile-awake-ai-switch',
                  label: 'Auto-ON during Live AI',
                  checked: prefs.keepScreenAwakeDuringAi ?? true,
                  onToggle: () => {
                    const next = !(prefs.keepScreenAwakeDuringAi ?? true);
                    onUpdatePrefs({ keepScreenAwakeDuringAi: next });
                    onNotify(next ? 'Auto Keep Awake during AI enabled' : 'Auto Keep Awake during AI disabled');
                  },
                },
                {
                  testId: 'mobile-awake-manual-switch',
                  label: 'Manual Keep Screen Awake',
                  checked: prefs.keepScreenAwakeManual ?? false,
                  onToggle: () => {
                    const next = !(prefs.keepScreenAwakeManual ?? false);
                    onUpdatePrefs({ keepScreenAwakeManual: next });
                    onNotify(next ? 'Manual Keep Screen Awake ON' : 'Manual Keep Screen Awake OFF');
                  },
                },
              ].map((item) => (
                <div key={item.testId} className="flex items-center justify-between gap-2">
                  <span className="text-xs font-medium">{item.label}</span>
                  <button
                    type="button"
                    role="switch"
                    data-testid={item.testId}
                    aria-checked={item.checked}
                    aria-label={item.label}
                    onClick={item.onToggle}
                    className={`w-10 h-6 rounded-full p-0.5 transition-colors shrink-0 ${
                      item.checked ? 'bg-[#0096C7]' : 'bg-slate-400/50'
                    }`}
                  >
                    <span
                      className={`block w-5 h-5 rounded-full bg-white shadow-xs transition-transform ${
                        item.checked ? 'translate-x-4' : 'translate-x-0'
                      }`}
                    />
                  </button>
                </div>
              ))}
            </div>

            {/* Phase 4D Low-RAM Tab Hibernation Setting */}
            <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 space-y-2">
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold">Low-RAM Tab Hibernation Cap</p>
                <span className="text-xs font-mono font-bold text-[#0088A8] dark:text-[#00D4FF]">
                  {prefs.maxActiveTabs ?? 4} Live Tabs
                </span>
              </div>
              <p className="text-[11px] opacity-70">
                Auto-hibernates oldest background tabs beyond cap while keeping active, MCP, and audio tabs alive.
              </p>
              <div className="grid grid-cols-4 gap-1.5">
                {[3, 4, 5, 6].map((cap) => (
                  <button
                    key={cap}
                    type="button"
                    onClick={() => {
                      onUpdatePrefs({ maxActiveTabs: cap });
                      onNotify(`Max active tabs set to ${cap} (Low-RAM safe)`);
                    }}
                    className={`py-1.5 rounded-lg text-xs font-semibold border ${
                      (prefs.maxActiveTabs ?? 4) === cap
                        ? 'bg-[#0B132B] text-white border-[#0B132B] dark:bg-[#00D4FF] dark:text-[#0B132B] dark:border-[#00D4FF]'
                        : 'border-slate-300 dark:border-slate-700'
                    }`}
                  >
                    {cap} Tabs
                  </button>
                ))}
              </div>
            </div>

            {/* Phase 4C Free GitHub Releases Direct-APK OTA Updater */}
            <div className="p-3 rounded-xl border border-teal-500/30 bg-teal-500/5 space-y-2">
              <div className="flex items-center justify-between gap-2">
                <div>
                  <p className="text-xs font-semibold">Free GitHub Releases OTA Updater</p>
                  <p className="text-[11px] opacity-70">Zero Play Store · Direct signed APK updates</p>
                </div>
                <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-teal-600 text-white">
                  v{BRAND_CONFIG.versionName}
                </span>
              </div>
              <button
                type="button"
                data-testid="check-ota-updates-btn"
                onClick={() => setShowOtaModal(true)}
                className="w-full py-2 rounded-xl bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B] text-xs font-semibold hover:opacity-90 transition-opacity"
              >
                Check for Updates Now
              </button>
            </div>

            <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 text-[11px] leading-relaxed opacity-80">
              <p className="font-semibold flex items-center gap-1.5 mb-1">
                <Shield className="w-3.5 h-3.5 text-emerald-500" />
                Strict Zero-PII Privacy Guarantee
              </p>
              NavAI Browser never stores your name, Aadhaar, PAN, phone number, address, or form answers on disk or any server.
            </div>

            <div className="grid grid-cols-3 gap-1.5">
              <button
                type="button"
                onClick={() =>
                  onClearSpecificData
                    ? onClearSpecificData('history')
                    : onClearAllBrowsingData()
                }
                className="py-2 rounded-xl border border-slate-300 dark:border-slate-700 text-[11px] font-semibold hover:bg-slate-500/10"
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
                className="py-2 rounded-xl border border-slate-300 dark:border-slate-700 text-[11px] font-semibold hover:bg-slate-500/10"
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
                className="py-2 rounded-xl border border-slate-300 dark:border-slate-700 text-[11px] font-semibold hover:bg-slate-500/10"
              >
                Clear Cache
              </button>
            </div>

            <button
              type="button"
              onClick={onClearAllBrowsingData}
              className="w-full py-2.5 rounded-xl bg-red-600 text-white text-xs font-semibold hover:bg-red-700 transition-colors"
            >
              Clear All History, Cache &amp; Cookies
            </button>
          </div>
        )}
        {/* PRIVACY VAULT & CLEANER SUB-SCREEN */}
        {subScreen === 'privacy_vault' && (
          <PrivacyVaultPanel
            privacyLockEnabled={privacyLockEnabled}
            blockScreenshotsInPrivate={blockScreenshotsInPrivate}
            autoClearOnExit={autoClearOnExit}
            isUnlocked={isVaultUnlocked}
            privateBookmarks={privateBookmarks}
            privateDownloads={privateDownloads}
            onUnlock={() => {
              setIsVaultUnlocked(true);
              onNotify('Privacy Vault unlocked (Biometric / PIN)');
            }}
            onTogglePrivacyLock={(v) => {
              onUpdatePrefs({ privacyLockEnabled: v });
              if (!v) setIsVaultUnlocked(false);
            }}
            onToggleBlockScreenshots={(v) => onUpdatePrefs({ blockScreenshotsInPrivateTabs: v })}
            onToggleAutoClear={(v) => onUpdatePrefs({ autoClearOnExitEnabled: v })}
            onOpenPrivateUrl={(url) => {
              onNewTab(true);
              triggerNav(url);
            }}
            onDeletePrivateBookmark={(id) =>
              setPrivateBookmarks((prev) => prev.filter((b) => b.id !== id))
            }
            onDeletePrivateDownload={(id) =>
              setPrivateDownloads((prev) => prev.filter((d) => d.id !== id))
            }
            onPanicClear={(items) => {
              if (items.includes('History')) onClearAllBrowsingData();
              else onNotify(`Cleared: ${items.join(', ')}`);
            }}
            onBack={() => {
              setIsVaultUnlocked(false);
              setSubScreen('browser');
            }}
          />
        )}

        {/* PLUGINS & USERSCRIPTS SUB-SCREEN */}
        {subScreen === 'plugins' && (
          <PluginsAndScriptsPanel
            isOnWebPage={!isHome}
            readerModeActive={readerModeActive}
            readerTheme={readerTheme}
            readerFontSize={readerFontSize}
            translatorLang={translatorLang}
            ttsSpeaking={ttsSpeaking}
            ttsRate={ttsRate}
            autoScrollActive={autoScrollActive}
            userscripts={userscripts}
            onToggleReaderMode={() => setReaderModeActive((v) => !v)}
            onReaderThemeChange={setReaderTheme}
            onReaderFontSizeChange={setReaderFontSize}
            onTranslate={(lang) => {
              setTranslatorLang(lang);
              onNotify(lang === 'orig' ? 'Original text restored' : `Translated to ${lang === 'hi' ? 'Hindi' : 'English'}`);
            }}
            onStartTts={handleStartTts}
            onStopTts={handleStopTts}
            onTtsRateChange={setTtsRate}
            onToggleAutoScroll={() => setAutoScrollActive((v) => !v)}
            onToggleUserscript={(id) =>
              setUserscripts((prev) =>
                prev.map((s) => (s.id === id ? { ...s, enabled: !s.enabled } : s))
              )
            }
            onAddUserscript={(rawSource) => {
              const meta = parseUserscriptMetadata(rawSource);
              setUserscripts((prev) => [
                {
                  id: `us-${Date.now()}`,
                  name: meta.name,
                  description: meta.description || 'Custom .user.js script',
                  matches: meta.matches,
                  excludes: meta.excludes,
                  runAt: meta.runAt,
                  enabled: true,
                  isBuiltIn: false,
                  sourceCode: rawSource,
                },
                ...prev,
              ]);
              onNotify(`Userscript "${meta.name}" saved`);
            }}
            onDeleteUserscript={(id) =>
              setUserscripts((prev) => prev.filter((s) => s.id !== id))
            }
            onBack={() => setSubScreen('browser')}
          />
        )}

        {/* PHASE 4B OFFLINE SARKARI PHOTO & SIGNATURE RESIZER SUB-SCREEN */}
        {subScreen === 'photo_resizer' && (
          <PhotoResizerPanel
            onNotify={onNotify}
            onBack={() => setSubScreen('browser')}
          />
        )}

        {/* v1.3.0 AI AUTOMATION HUB SUB-SCREEN */}
        {subScreen === 'ai_automation' && (
          <AiAutomationHub
            compact
            activeTabUrl={activeTab.url}
            activeTabIncognito={activeTab.isIncognito}
            aiState={aiState}
            customBlockedDomains={customBlockedDomains}
            onBack={() => setSubScreen('settings')}
            onUpdateAiState={setAiState}
            onRunLivePointerDemo={() => {
              setSubScreen('browser');
              runActionSequence([
                { type: 'fill', id: 'applicantName', label: 'Applicant Name', value: 'Aarav Kumar' },
                { type: 'fill', id: 'fatherName', label: 'Father Name', value: 'Rajesh Prasad' },
                { type: 'fill', id: 'dob', label: 'Date of Birth', value: '2001-05-14' },
                { type: 'select', id: 'state', option: 'Bihar' },
                { type: 'select', id: 'district', option: 'Patna' },
                { type: 'select', id: 'block', option: 'Phulwari Sharif' },
                { type: 'fill', id: 'photoUpload', fieldType: 'file', value: '/sdcard/photo.jpg' },
              ]);
            }}
            onCopyFormPrompt={handleCopyZeroMcpPrompt}
            onExecuteZeroMcpJson={(raw) => {
              handleExecuteZeroMcp(raw);
              setSubScreen('browser');
            }}
            onAddBlockedDomain={(d) =>
              setCustomBlockedDomains((prev) => (prev.includes(d) ? prev : [...prev, d]))
            }
            onRemoveBlockedDomain={(d) =>
              setCustomBlockedDomains((prev) => prev.filter((item) => item !== d))
            }
            onNotify={onNotify}
          />
        )}
      </div>

      {/* Phase 2 Live MCP / Human Pause Overlay */}
      {subScreen === 'browser' && (
        <McpOverlays
          mcp={mcp}
          onOpenModal={() => setShowMcpModal(true)}
          onResumeHuman={() => {
            setMcp((prev) => ({
              ...prev,
              humanPause: null,
              liveActionMessage: 'Human action confirmed — AI standing by',
            }));
            onNotify('Resumed after human step');
          }}
          onEmergencyStop={handleEmergencyStop}
        />
      )}

      {/* Phase 3B Floating PiP Mini-Player Overlay */}
      {pipMedia && (
        <div
          data-testid="floating-pip-player"
          className="absolute right-3 bottom-16 z-30 w-44 rounded-xl bg-[#0B132B] text-white border border-sky-400/50 shadow-xl p-2.5 space-y-1.5"
        >
          <div className="flex items-center justify-between gap-1">
            <span className="text-[10px] font-bold text-sky-400 uppercase tracking-wide">Floating PiP</span>
            <button
              type="button"
              onClick={() => setPipMedia(null)}
              aria-label="Close Floating PiP"
              className="p-0.5 rounded hover:bg-white/15"
            >
              <X className="w-3 h-3" />
            </button>
          </div>
          <div className="h-14 rounded-lg bg-gradient-to-br from-slate-800 to-slate-900 flex flex-col items-center justify-center px-2 text-center">
            <PlayCircle className="w-5 h-5 text-sky-400 mb-0.5" />
            <p className="text-[10px] truncate w-full">{pipMedia.title}</p>
          </div>
        </div>
      )}

      {/* Quetta-Style Bottom Tab Group Strip (appears when active tab belongs to a Tab Group) */}
      {subScreen === 'browser' &&
        !activeTab.isIncognito &&
        activeTab.groupName &&
        tabsState.tabs.filter((t) => !t.isIncognito && t.groupName === activeTab.groupName).length >= 2 && (
          <div
            data-testid="quetta-tab-group-strip"
            className={`flex items-center gap-1.5 px-2 py-1.5 border-t shrink-0 overflow-x-auto ${barSurface}`}
          >
            <button
              type="button"
              onClick={() => {
                setTabSwitcherMode('normal');
                setShowTabSwitcher(true);
              }}
              title={`Group: ${activeTab.groupName}`}
              className="h-7 px-2 rounded-lg bg-[#0096C7]/15 text-[#007799] dark:text-[#00D4FF] text-[10px] font-bold shrink-0 flex items-center gap-1"
            >
              <span>{activeTab.groupName}</span>
              <span className="tabular-nums opacity-80">
                ({tabsState.tabs.filter((t) => !t.isIncognito && t.groupName === activeTab.groupName).length})
              </span>
            </button>

            <div className="flex items-center gap-1 flex-1 min-w-0 overflow-x-auto">
              {tabsState.tabs
                .filter((t) => !t.isIncognito && t.groupName === activeTab.groupName)
                .map((gt) => {
                  const isCurrent = gt.id === activeTab.id;
                  return (
                    <div
                      key={gt.id}
                      className={`h-7 px-1.5 rounded-lg border flex items-center gap-1 shrink-0 transition-colors ${
                        isCurrent
                          ? 'border-[#00A8CC] bg-[#00A8CC]/15 text-[#007799] dark:text-[#00D4FF]'
                          : 'border-slate-300/60 dark:border-slate-700 bg-transparent opacity-80 hover:opacity-100'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => {
                          onSelectTab(gt.id);
                          setOfflineViewing(null);
                          setSubScreen('browser');
                        }}
                        className="flex items-center gap-1 max-w-[100px] text-left"
                      >
                        <SiteFavicon url={gt.url} label={gt.title} size={14} roundedClass="rounded-xs" />
                        <span className="text-[11px] font-semibold truncate">
                          {isHomeUrl(gt.url) ? 'New Tab' : gt.title}
                        </span>
                      </button>
                      {isCurrent && (
                        <button
                          type="button"
                          onClick={() => onCloseTab(gt.id)}
                          aria-label={`Close grouped tab ${gt.title}`}
                          className="w-4 h-4 rounded flex items-center justify-center hover:bg-slate-500/20"
                        >
                          <X className="w-3 h-3" />
                        </button>
                      )}
                    </div>
                  );
                })}
            </div>

            <button
              type="button"
              onClick={() => onNewTab(false, activeTab.groupName)}
              aria-label="New tab in group"
              title="New tab in this group"
              className="w-7 h-7 rounded-lg border border-slate-300/70 dark:border-slate-700 flex items-center justify-center hover:bg-slate-500/10 shrink-0"
            >
              <Plus className="w-3.5 h-3.5" />
            </button>
          </div>
        )}

      {/* Bottom Address Bar (Default Quetta-inspired placement) */}
      {subScreen === 'browser' && prefs.addressBarAtBottom && addressBarElement}

      {/* Toast Feedback */}
      {toastMessage && (
        <div
          role="status"
          className="pointer-events-none absolute top-10 left-1/2 -translate-x-1/2 px-3.5 py-2 rounded-xl bg-slate-900/95 text-white text-xs font-medium shadow-md whitespace-nowrap z-30"
        >
          {toastMessage}
        </div>
      )}

      {/* Direct inline URL editing happens inside BottomAddressBar above (Zero Popup Dialogs!) */}

      {/* TAB SWITCHER SHEET */}
      {showTabSwitcher && (
        <div className="absolute inset-0 z-40 bg-black/50 flex items-end">
          <div
            className={`w-full rounded-t-3xl border-t p-4 space-y-3 max-h-[82%] flex flex-col ${
              isOledDark ? 'bg-[#0B0F17] border-slate-800 text-slate-100' : 'bg-white border-slate-200 text-slate-900'
            }`}
          >
            <div className="flex items-center justify-between">
              <h4 className="text-sm font-bold">Tabs</h4>
              <div className="flex items-center gap-2">
                {displayedTabs.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setConfirmCloseAll(true)}
                    className="text-xs font-semibold text-red-500 px-2 py-1 rounded-lg hover:bg-red-500/10"
                  >
                    Close All
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => setShowTabSwitcher(false)}
                  aria-label="Close tab switcher"
                  className="w-8 h-8 flex items-center justify-center rounded-lg hover:bg-slate-500/10"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            </div>

            <div className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-slate-200/70 dark:bg-slate-800">
              <button
                type="button"
                onClick={() => setTabSwitcherMode('normal')}
                className={`py-1.5 text-xs font-semibold rounded-lg ${
                  tabSwitcherMode === 'normal'
                    ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                    : 'opacity-70'
                }`}
              >
                Normal ({normalTabs.length})
              </button>
              <button
                type="button"
                onClick={() => setTabSwitcherMode('incognito')}
                className={`py-1.5 text-xs font-semibold rounded-lg ${
                  tabSwitcherMode === 'incognito'
                    ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                    : 'opacity-70'
                }`}
              >
                Incognito ({incognitoTabs.length})
              </button>
            </div>

            <div className="grid grid-cols-2 gap-2.5 overflow-y-auto py-1">
              {displayedTabs.length === 0 ? (
                <p className="col-span-2 text-xs opacity-65 text-center py-8">
                  No {tabSwitcherMode} tabs open
                </p>
              ) : (
                displayedTabs.map((tab) => {
                  const isActive = tab.id === tabsState.activeTabId;
                  return (
                    <div
                      key={tab.id}
                      className={`rounded-2xl border p-2.5 flex flex-col justify-between gap-2 ${
                        tab.isIncognito
                          ? 'bg-[#1D172B] text-violet-100'
                          : isOledDark
                            ? 'bg-[#141B29]'
                            : 'bg-slate-50'
                      } ${
                        isActive
                          ? tab.isIncognito
                            ? 'border-violet-400 ring-1 ring-violet-400'
                            : 'border-[#0096C7] ring-1 ring-[#0096C7]'
                          : 'border-slate-300/60 dark:border-slate-700'
                      }`}
                    >
                      <div className="flex items-center justify-between gap-1">
                        <button
                          type="button"
                          onClick={() => {
                            onSelectTab(tab.id);
                            setOfflineViewing(null);
                            setSubScreen('browser');
                            setShowTabSwitcher(false);
                          }}
                          className="flex-1 min-w-0 text-left text-xs font-semibold truncate flex items-center gap-1.5"
                        >
                          {!isHomeUrl(tab.url) && (
                            <SiteFavicon url={tab.url} label={tab.title} size={18} roundedClass="rounded" />
                          )}
                          <span className="truncate">{tab.title}</span>
                        </button>
                        <button
                          type="button"
                          onClick={() => onCloseTab(tab.id)}
                          aria-label={`Close tab ${tab.title}`}
                          className="w-6 h-6 flex items-center justify-center rounded-md hover:bg-slate-500/20 shrink-0"
                        >
                          <X className="w-3.5 h-3.5" />
                        </button>
                      </div>
                      <p className="text-[11px] font-mono opacity-65 truncate">
                        {extractDisplayHost(tab.url)}
                      </p>
                    </div>
                  );
                })
              )}
            </div>

            {confirmCloseAll ? (
              <div className="p-3 rounded-xl border border-red-500/40 bg-red-500/10 flex items-center justify-between gap-2">
                <span className="text-xs font-medium">
                  Close all {tabSwitcherMode} tabs?
                </span>
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => setConfirmCloseAll(false)}
                    className="text-xs px-2.5 py-1 rounded-lg"
                  >
                    Cancel
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      onCloseAllTabs(tabSwitcherMode === 'incognito');
                      setConfirmCloseAll(false);
                      setShowTabSwitcher(false);
                    }}
                    className="text-xs font-bold px-2.5 py-1 rounded-lg bg-red-600 text-white"
                  >
                    Confirm
                  </button>
                </div>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => {
                  onNewTab(tabSwitcherMode === 'incognito');
                  setOfflineViewing(null);
                  setSubScreen('browser');
                  setShowTabSwitcher(false);
                }}
                className="w-full py-2.5 rounded-xl bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B] text-xs font-bold flex items-center justify-center gap-1.5"
              >
                <Plus className="w-4 h-4" />
                {tabSwitcherMode === 'incognito' ? 'New Incognito Tab' : 'New Tab'}
              </button>
            )}
          </div>
        </div>
      )}

      {/* BROWSER MENU SHEET */}
      {showMenu && (
        <div className="absolute inset-0 z-40 bg-black/50 flex items-end">
          <div
            className={`w-full rounded-t-3xl border-t p-4 space-y-2 max-h-[86%] overflow-y-auto ${
              isOledDark ? 'bg-[#0B0F17] border-slate-800 text-slate-100' : 'bg-white border-slate-200 text-slate-900'
            }`}
          >
            {/* Quick Nav Row */}
            <div className="flex items-center justify-between pb-2 border-b border-slate-200 dark:border-slate-800">
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  disabled={!canGoBack}
                  onClick={() => {
                    onBack();
                    setShowMenu(false);
                  }}
                  aria-label="Go Back"
                  className="w-10 h-10 flex items-center justify-center rounded-xl hover:bg-slate-500/10 disabled:opacity-35"
                >
                  <ArrowLeft className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  disabled={!canGoForward}
                  onClick={() => {
                    onForward();
                    setShowMenu(false);
                  }}
                  aria-label="Go Forward"
                  className="w-10 h-10 flex items-center justify-center rounded-xl hover:bg-slate-500/10 disabled:opacity-35"
                >
                  <ArrowRight className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  disabled={isHome}
                  onClick={() => {
                    onToggleBookmark();
                    setShowMenu(false);
                  }}
                  aria-label={isBookmarked ? 'Remove Bookmark' : 'Add Bookmark'}
                  className="w-10 h-10 flex items-center justify-center rounded-xl hover:bg-slate-500/10 disabled:opacity-35"
                >
                  {isBookmarked ? (
                    <BookmarkCheck className="w-4 h-4 text-[#0096C7]" />
                  ) : (
                    <Bookmark className="w-4 h-4" />
                  )}
                </button>
                <button
                  type="button"
                  disabled={isHome}
                  onClick={() => {
                    setShowFindBar(true);
                    setShowMenu(false);
                  }}
                  aria-label="Find in Page"
                  className="w-10 h-10 flex items-center justify-center rounded-xl hover:bg-slate-500/10 disabled:opacity-35"
                >
                  <Search className="w-4 h-4" />
                </button>
              </div>
              <button
                type="button"
                onClick={() => setShowMenu(false)}
                aria-label="Close browser menu"
                className="w-9 h-9 flex items-center justify-center rounded-xl hover:bg-slate-500/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="grid grid-cols-2 gap-2 pt-1">
              <button
                type="button"
                onClick={() => {
                  onNewTab(false);
                  setShowMenu(false);
                }}
                className="flex items-center gap-2 px-3 py-2.5 rounded-xl bg-slate-500/10 hover:bg-slate-500/15 text-xs font-semibold"
              >
                <Plus className="w-4 h-4" />
                New Tab
              </button>
              <button
                type="button"
                onClick={() => {
                  onNewTab(true);
                  setShowMenu(false);
                }}
                className="flex items-center gap-2 px-3 py-2.5 rounded-xl bg-violet-500/15 text-violet-700 dark:text-violet-300 text-xs font-semibold"
              >
                <EyeOff className="w-4 h-4" />
                Incognito Tab
              </button>
            </div>

            {/* Menu Toggles */}
            <div className="space-y-1 pt-1">
              <button
                type="button"
                onClick={() => {
                  onToggleDesktopMode();
                  setShowMenu(false);
                }}
                className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
              >
                <span className="flex items-center gap-2.5">
                  <Monitor className="w-4 h-4" />
                  Desktop Site
                </span>
                <span className="font-mono text-[11px] font-semibold">
                  {activeTab.isDesktopMode ? 'ON' : 'OFF'}
                </span>
              </button>

              <button
                type="button"
                onClick={() => {
                  onUpdatePrefs({ forceDarkWebPages: !prefs.forceDarkWebPages });
                  setShowMenu(false);
                }}
                className="w-full flex items-center justify-between px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
              >
                <span className="flex items-center gap-2.5">
                  <Moon className="w-4 h-4" />
                  Force Dark Web Pages
                </span>
                <span className="font-mono text-[11px] font-semibold">
                  {prefs.forceDarkWebPages ? 'ON' : 'OFF'}
                </span>
              </button>

              {!isHome && portal && (
                <>
                  <button
                    type="button"
                    onClick={() => {
                      setPrivateBookmarks((prev) => [
                        {
                          id: `pbm-${Date.now()}`,
                          title: portal.title,
                          url: activeTab.url,
                          createdAt: Date.now(),
                        },
                        ...prev.filter((b) => b.url !== activeTab.url),
                      ]);
                      onNotify('Saved to Private Vault Bookmarks');
                      setShowMenu(false);
                    }}
                    className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
                  >
                    <Lock className="w-4 h-4 text-emerald-500" />
                    Save to Private Vault
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      onSaveOfflineMhtml(portal.title, activeTab.url, searchableText);
                      setShowMenu(false);
                    }}
                    className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
                  >
                    <FileDown className="w-4 h-4" />
                    Save Page Offline (MHTML)
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      onExportPdf(portal.title);
                      setShowMenu(false);
                    }}
                    className="w-full flex items-center gap-2.5 px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
                  >
                    <Printer className="w-4 h-4" />
                    Print / Export PDF
                  </button>
                </>
              )}
            </div>

            {/* Phase 3 Quetta Powers Row */}
            <div className="border-t border-slate-200 dark:border-slate-800 pt-2 grid grid-cols-3 gap-1.5">
              <button
                type="button"
                onClick={() => {
                  setShowMenu(false);
                  setShowShieldModal(true);
                }}
                className="flex flex-col items-center gap-1 px-2 py-2 rounded-xl bg-emerald-500/10 hover:bg-emerald-500/15 text-[11px] font-semibold"
              >
                <Shield className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />
                Privacy Shield
              </button>
              <button
                type="button"
                onClick={() => {
                  setSubScreen('plugins');
                  setShowMenu(false);
                }}
                className="flex flex-col items-center gap-1 px-2 py-2 rounded-xl bg-sky-500/10 hover:bg-sky-500/15 text-[11px] font-semibold"
              >
                <Puzzle className="w-4 h-4 text-sky-600 dark:text-sky-400" />
                Plugins
              </button>
              <button
                type="button"
                onClick={() => {
                  setSubScreen('privacy_vault');
                  setShowMenu(false);
                }}
                className="flex flex-col items-center gap-1 px-2 py-2 rounded-xl bg-violet-500/10 hover:bg-violet-500/15 text-[11px] font-semibold"
              >
                <Lock className="w-4 h-4 text-violet-600 dark:text-violet-400" />
                Privacy Vault
              </button>
            </div>

            {/* Phase 4 Power Tools Row */}
            <div className="grid grid-cols-2 gap-1.5">
              <button
                type="button"
                data-testid="menu-form-recipes"
                onClick={() => {
                  setShowMenu(false);
                  setShowRecipesModal(true);
                }}
                className="flex items-center justify-center gap-1.5 px-2.5 py-2 rounded-xl bg-teal-500/10 hover:bg-teal-500/15 text-[11px] font-semibold"
              >
                <Bolt className="w-4 h-4 text-teal-600 dark:text-teal-400" />
                Form Recipes (0-Token)
              </button>
              <button
                type="button"
                data-testid="menu-photo-resizer"
                onClick={() => {
                  setSubScreen('photo_resizer');
                  setShowMenu(false);
                }}
                className="flex items-center justify-center gap-1.5 px-2.5 py-2 rounded-xl bg-amber-500/10 hover:bg-amber-500/15 text-[11px] font-semibold"
              >
                <ImageIcon className="w-4 h-4 text-amber-600 dark:text-amber-400" />
                Photo Resizer
              </button>
            </div>

            <div className="border-t border-slate-200 dark:border-slate-800 pt-2 grid grid-cols-2 gap-1.5">
              <button
                type="button"
                onClick={() => {
                  setSubScreen('bookmarks');
                  setShowMenu(false);
                }}
                className="flex items-center gap-2 px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
              >
                <Bookmark className="w-4 h-4" />
                Bookmarks
              </button>
              <button
                type="button"
                onClick={() => {
                  setSubScreen('history');
                  setShowMenu(false);
                }}
                className="flex items-center gap-2 px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
              >
                <History className="w-4 h-4" />
                History
              </button>
              <button
                type="button"
                onClick={() => {
                  setSubScreen('downloads');
                  setShowMenu(false);
                }}
                className="flex items-center gap-2 px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
              >
                <FileText className="w-4 h-4" />
                Downloads
              </button>
              <button
                type="button"
                onClick={() => {
                  setSubScreen('settings');
                  setShowMenu(false);
                }}
                className="flex items-center gap-2 px-3 py-2.5 rounded-xl hover:bg-slate-500/10 text-xs font-medium"
              >
                <Settings className="w-4 h-4" />
                Settings
              </button>
            </div>
          </div>
        </div>
      )}

      {/* PHASE 2 AI MCP ENGINE MODAL */}
      <McpConnectModal
        open={showMcpModal}
        activeTabUrl={activeTab.url}
        activeTabIncognito={activeTab.isIncognito}
        isOnRtpsForm={activeTab.url.toLowerCase().includes('serviceonline.bihar.gov.in')}
        mcp={mcp}
        customBlockedDomains={customBlockedDomains}
        onClose={() => setShowMcpModal(false)}
        onConnectRelay={handleConnectMcpRelay}
        onRunLiveDemo={() =>
          runActionSequence([
            { type: 'fill', id: 'applicantName', label: 'Applicant Name', value: 'Aarav Kumar' },
            { type: 'fill', id: 'fatherName', label: 'Father Name', value: 'Rajesh Prasad' },
            { type: 'fill', id: 'dob', label: 'Date of Birth', value: '2001-05-14' },
            { type: 'select', id: 'state', option: 'Bihar' },
            { type: 'select', id: 'district', option: 'Patna' },
            { type: 'select', id: 'block', option: 'Phulwari Sharif' },
            { type: 'fill', id: 'photoUpload', fieldType: 'file', value: '/sdcard/photo.jpg' },
          ])
        }
        onEmergencyStop={handleEmergencyStop}
        onCopyFormPrompt={handleCopyZeroMcpPrompt}
        onExecuteZeroMcpJson={handleExecuteZeroMcp}
        onAddBlockedDomain={(d) =>
          setCustomBlockedDomains((prev) => (prev.includes(d) ? prev : [...prev, d]))
        }
        onRemoveBlockedDomain={(d) =>
          setCustomBlockedDomains((prev) => prev.filter((item) => item !== d))
        }
        onOpenRtpsForm={() => triggerNav('https://serviceonline.bihar.gov.in')}
      />

      {/* PHASE 3 SHIELD & MEDIA SNIFFER MODAL */}
      <ShieldAndMediaModal
        open={showShieldModal}
        currentUrl={activeTab.url}
        adBlockEnabled={adBlockEnabled}
        pausedSites={adBlockPausedSites}
        tabBlockedCount={pageShieldData.blockedCount}
        totalBlockedCount={sessionBlockedAds}
        loadedRuleCount={adBlockEngineRef.current.getRuleCount() + extraFilterRules}
        detectedMedia={pageShieldData.detectedMedia}
        onToggleGlobalAdBlock={(enabled) => {
          onUpdatePrefs({ adBlockEnabled: enabled });
          onNotify(enabled ? 'Offline AdBlock Shield enabled' : 'AdBlock paused globally');
        }}
        onToggleSitePause={(host) => {
          const exists = adBlockPausedSites.includes(host);
          const next = exists
            ? adBlockPausedSites.filter((s) => s !== host)
            : [...adBlockPausedSites, host];
          onUpdatePrefs({ adBlockPausedSites: next });
          onNotify(exists ? `Shield resumed on ${host}` : `Shield paused on ${host}`);
        }}
        onRefreshFilters={() => {
          setExtraFilterRules(2840);
          onNotify('Free Peter Lowe hosts list cached offline (+2,840 rules)');
        }}
        onDownloadMedia={(media, toPrivate) => {
          if (toPrivate) {
            setPrivateDownloads((prev) => [
              {
                id: `pdl-${Date.now()}`,
                fileName: media.title,
                sourceUrl: media.url,
                sizeLabel: media.sizeLabel,
                mimeType: media.mimeType,
                status: 'Completed',
                createdAt: Date.now(),
              },
              ...prev,
            ]);
            onNotify(`Saved ${media.title} to Private Vault (.nomedia)`);
          } else {
            onTriggerDownload(media.title, media.url, media.sizeLabel);
          }
          setShowShieldModal(false);
        }}
        onOpenPip={(media) => {
          setPipMedia(
            media || {
              id: 'pip-default',
              title: portal?.title || 'HTML5 Video Stream',
              url: activeTab.url,
              mimeType: 'video/mp4',
              qualityLabel: '720p HD',
              isHls: false,
              sizeLabel: 'Streaming',
            }
          );
          onNotify('Floating Picture-in-Picture active');
        }}
        onClose={() => setShowShieldModal(false)}
      />

      {/* PHASE 4A ZERO-TOKEN FORM RECIPES MODAL */}
      <FormRecipesModal
        open={showRecipesModal}
        currentUrl={activeTab.url}
        recipes={recipes}
        matchingRecipes={matchingRecipes}
        onSaveCurrentStructure={handleSaveCurrentRecipe}
        onRunRecipe={handleRunZeroTokenRecipe}
        onDeleteRecipe={(id) => {
          setRecipes((prev) => prev.filter((r) => r.id !== id));
          onNotify('Form recipe deleted');
        }}
        onClose={() => setShowRecipesModal(false)}
      />

      {/* PHASE 4C FREE GITHUB RELEASES OTA UPDATE MODAL */}
      <OtaUpdateModal
        open={showOtaModal}
        onClose={() => setShowOtaModal(false)}
        onNotify={onNotify}
      />

      {/* SPEED DIAL ADD/EDIT MODAL */}
      {speedDialModal && (
        <div className="absolute inset-0 z-40 bg-black/50 flex items-center justify-center p-5">
          <form
            onSubmit={handleSaveSpeedDial}
            className={`w-full rounded-2xl border p-4 space-y-3 shadow-xl ${
              isOledDark ? 'bg-[#0F1522] border-slate-700 text-white' : 'bg-white border-slate-200 text-slate-900'
            }`}
          >
            <h4 className="text-sm font-bold">
              {speedDialModal.mode === 'add' ? 'Add Speed Dial Site' : 'Edit Shortcut'}
            </h4>
            {speedDialModal.mode === 'add' && (
              <div className="space-y-1.5">
                <p className="text-[11px] font-semibold opacity-70">Popular Quick-Pin Sites</p>
                <div className="flex flex-wrap gap-1.5">
                  {POPULAR_MOBILE_QUICK_PINS.map((pin) => (
                    <button
                      key={pin.url}
                      type="button"
                      onClick={() => {
                        setSdTitle(pin.title);
                        setSdUrl(pin.url);
                      }}
                      className="inline-flex items-center gap-1 px-2 py-1 rounded-xl border border-slate-300 dark:border-slate-700 text-[11px] font-medium hover:border-[#0284C7]"
                    >
                      <SiteFavicon url={pin.url} label={pin.title} size={13} roundedClass="rounded" />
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
                value={sdTitle}
                onChange={(e) => setSdTitle(e.target.value)}
                placeholder="Shortcut Name (e.g. Bihar Board)"
                className="w-full h-9 px-3 rounded-lg text-xs border border-slate-300 dark:border-slate-700 bg-transparent"
              />
              <input
                type="text"
                required
                value={sdUrl}
                onChange={(e) => setSdUrl(e.target.value)}
                placeholder="https://example.gov.in"
                className="w-full h-9 px-3 rounded-lg text-xs font-mono border border-slate-300 dark:border-slate-700 bg-transparent"
              />
            </div>
            <div className="flex items-center justify-between pt-1">
              {speedDialModal.mode === 'edit' ? (
                <button
                  type="button"
                  onClick={() => {
                    onDeleteSpeedDial(speedDialModal.item.id);
                    setSpeedDialModal(null);
                  }}
                  className="text-xs font-semibold text-red-500"
                >
                  Delete
                </button>
              ) : (
                <span />
              )}
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => setSpeedDialModal(null)}
                  className="px-3 py-1.5 rounded-lg text-xs opacity-75"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-1.5 rounded-xl bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B] text-xs font-bold inline-flex items-center gap-1"
                >
                  <Check className="w-3.5 h-3.5" />
                  Save
                </button>
              </div>
            </div>
          </form>
        </div>
      )}
      {/* SPARKLES QUICK AI STATUS SHEET */}
      {showQuickAiSheet && (() => {
        const quickConnected = splitConnectorsByLiveState(aiState.connectors).connectedModels;
        const quickDefault =
          quickConnected.find((c) => c.id === aiState.defaultConnectorId) ??
          quickConnected[0] ??
          null;
        return (
          <div className="absolute inset-0 z-40 bg-black/50 flex items-end p-2">
            <div
              role="dialog"
              aria-label="Quick AI Status"
              className={`w-full rounded-3xl border p-4 space-y-3 shadow-2xl ${
                isOledDark ? 'bg-[#0F172A] border-slate-700 text-white' : 'bg-white border-slate-200 text-slate-900'
              }`}
            >
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <Sparkles className="w-4 h-4 text-[#0284C7] dark:text-[#00D4FF]" />
                  <h4 className="text-sm font-bold">Quick AI Bridge Status</h4>
                </div>
                <button
                  type="button"
                  onClick={() => setShowQuickAiSheet(false)}
                  aria-label="Close Quick AI Status"
                  className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-slate-500/10"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <p className="text-xs opacity-80">
                Bridge:{' '}
                <strong className={aiState.bridgeReachable ? 'text-emerald-600 dark:text-emerald-400' : ''}>
                  {aiState.bridgeReachable ? 'Connected & Live' : 'Offline (Manual Connect)'}
                </strong>{' '}
                · Active AI: <strong>{quickDefault ? quickDefault.label : 'None Connected'}</strong>
              </p>

              {quickConnected.length > 0 && (
                <div className="space-y-1.5 pt-1 border-t border-slate-200 dark:border-slate-800">
                  <p className="text-[11px] font-semibold opacity-70">Switch Default Active AI:</p>
                  {quickConnected.map((model) => {
                    const selected = quickDefault?.id === model.id;
                    return (
                      <label
                        key={model.id}
                        className={`flex items-center justify-between gap-2 px-2.5 py-1.5 rounded-xl border text-xs cursor-pointer ${
                          selected
                            ? 'border-[#0284C7] bg-sky-50 dark:bg-sky-950/30 font-semibold'
                            : 'border-slate-200 dark:border-slate-800'
                        }`}
                      >
                        <span className="flex items-center gap-2 truncate">
                          <input
                            type="radio"
                            name="mobile-quick-ai-model"
                            checked={selected}
                            onChange={() => {
                              setAiState((prev) => ({ ...prev, defaultConnectorId: model.id }));
                              onNotify(`Default AI: ${model.label}`);
                            }}
                            className="accent-[#0284C7]"
                          />
                          <span className="truncate">{model.label}</span>
                        </span>
                        <span className="text-[10px] font-mono opacity-70">{model.modelHint}</span>
                      </label>
                    );
                  })}
                </div>
              )}

              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setShowQuickAiSheet(false);
                    setSubScreen('ai_automation');
                  }}
                  className="flex-1 py-2.5 rounded-xl bg-[#0284C7] text-white text-xs font-bold"
                >
                  Open AI Automation
                </button>
                {mcp.connected || mcp.isSimulating ? (
                  <button
                    type="button"
                    onClick={() => {
                      setShowQuickAiSheet(false);
                      handleEmergencyStop();
                    }}
                    className="px-3 py-2.5 rounded-xl bg-red-600 text-white text-xs font-bold"
                  >
                    STOP AI
                  </button>
                ) : (
                  <button
                    type="button"
                    onClick={() => {
                      setShowQuickAiSheet(false);
                      runActionSequence([
                        { type: 'fill', id: 'applicantName', label: 'Applicant Name', value: 'Aarav Kumar' },
                        { type: 'fill', id: 'fatherName', label: 'Father Name', value: 'Rajesh Prasad' },
                        { type: 'select', id: 'state', option: 'Bihar' },
                        { type: 'select', id: 'district', option: 'Patna' },
                        { type: 'fill', id: 'photoUpload', fieldType: 'file', value: '/sdcard/photo.jpg' },
                      ]);
                    }}
                    className="px-3 py-2.5 rounded-xl border border-slate-300 dark:border-slate-700 text-xs font-bold"
                  >
                    Live Demo
                  </button>
                )}
              </div>
            </div>
          </div>
        );
      })()}

      {/* 10-ITEM QUETTA LONG-PRESS CONTEXT MENU */}
      {contextLink && (
        <div className="absolute inset-0 z-40 bg-black/50 flex items-end p-2">
          <div
            role="dialog"
            aria-label="Quetta Link Context Menu"
            className={`w-full rounded-3xl border overflow-hidden shadow-2xl ${
              isOledDark ? 'bg-[#0F172A] border-slate-700 text-white' : 'bg-white border-slate-200 text-slate-900'
            }`}
          >
            <div className="px-4 py-3 border-b border-slate-200 dark:border-slate-800 flex items-center justify-between gap-2">
              <div className="flex items-center gap-2.5 min-w-0 flex-1">
                <SiteFavicon
                  url={contextLink.url}
                  label={contextLink.title}
                  size={30}
                  roundedClass="rounded-lg"
                />
                <div className="min-w-0 flex-1">
                  <p className="text-xs font-bold truncate">{contextLink.title}</p>
                  <p className="text-[11px] font-mono opacity-65 truncate">{contextLink.url}</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setContextLink(null)}
                aria-label="Close context menu"
                className="w-7 h-7 rounded-full flex items-center justify-center hover:bg-slate-500/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <div className="p-1.5 text-xs max-h-[60vh] overflow-y-auto">
              {[
                {
                  label: 'Open in new tab',
                  icon: Plus,
                  act: () =>
                    onOpenUrlInNewTab
                      ? onOpenUrlInNewTab(contextLink.url, false)
                      : triggerNav(contextLink.url),
                },
                {
                  label: 'Open in new tab in group',
                  icon: Plus,
                  act: () =>
                    onOpenUrlInNewTab
                      ? onOpenUrlInNewTab(
                          contextLink.url,
                          false,
                          activeTab.groupName || extractDisplayHost(activeTab.url) || 'Group',
                          false
                        )
                      : triggerNav(contextLink.url),
                },
                {
                  label: 'Open in New Private Tab',
                  icon: EyeOff,
                  act: () =>
                    onOpenUrlInNewTab
                      ? onOpenUrlInNewTab(contextLink.url, true)
                      : onNewTab(true),
                },
                {
                  label: 'Open in new window',
                  icon: Monitor,
                  act: () =>
                    onOpenUrlInNewTab
                      ? onOpenUrlInNewTab(contextLink.url, false)
                      : triggerNav(contextLink.url),
                },
                { label: 'Preview page', icon: ExternalLink, act: () => setPreviewUrl(contextLink.url) },
                { label: 'Copy Link', icon: CopyIcon, act: () => { navigator.clipboard?.writeText(contextLink.url)?.catch?.(() => {}); onNotify('Link copied'); } },
                { label: 'Copy Text', icon: FileText, act: () => { navigator.clipboard?.writeText(contextLink.title)?.catch?.(() => {}); onNotify('Text copied'); } },
                { label: 'Download link', icon: Download, act: () => onTriggerDownload(`${extractDisplayHost(contextLink.url)}.html`, contextLink.url, '42 KB') },
                {
                  label: 'Share...',
                  icon: Share2,
                  act: () => {
                    if (typeof navigator !== 'undefined' && typeof navigator.share === 'function') {
                      navigator.share({ title: contextLink.title, url: contextLink.url }).catch(() => {
                        navigator.clipboard?.writeText(contextLink.url)?.catch?.(() => {});
                      });
                      onNotify('Share sheet opened');
                    } else {
                      navigator.clipboard?.writeText(contextLink.url)?.catch?.(() => {});
                      onNotify('Share link copied to clipboard');
                    }
                  },
                },
                {
                  label: 'Block element...',
                  icon: ShieldBan,
                  act: () => {
                    const host = extractDisplayHost(contextLink.url) || extractDisplayHost(activeTab.url);
                    const firstSectionTitle = resolvePortalContent(activeTab.url).sections[0]?.title || 'card-0';
                    setAiState((prev) => ({
                      ...prev,
                      customCosmeticRules: addCosmeticBlockRule(
                        prev.customCosmeticRules,
                        host,
                        `section:${firstSectionTitle}`
                      ),
                    }));
                    onNotify(`Element blocked on ${host}`);
                  },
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
                    className="w-full flex items-center justify-between px-3 py-2 rounded-xl hover:bg-slate-500/10 text-left font-medium"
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

      {/* PREVIEW PAGE MODAL SHEET */}
      {previewUrl && (
        <div className="absolute inset-0 z-40 bg-black/50 flex items-end p-2">
          <div
            role="dialog"
            aria-label="Preview Page"
            className={`w-full rounded-3xl border p-4 space-y-3 shadow-2xl ${
              isOledDark ? 'bg-[#0F172A] border-slate-700 text-white' : 'bg-white border-slate-200 text-slate-900'
            }`}
          >
            <div className="flex items-center justify-between border-b border-slate-200 dark:border-slate-800 pb-2">
              <div className="min-w-0">
                <p className="text-xs font-bold">Preview page</p>
                <p className="text-[11px] font-mono opacity-65 truncate">{previewUrl}</p>
              </div>
              <button type="button" onClick={() => setPreviewUrl(null)} className="p-1">
                <X className="w-4 h-4" />
              </button>
            </div>
            <p className="text-xs opacity-80 leading-relaxed">
              {resolvePortalContent(previewUrl).subheading}
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setPreviewUrl(null)}
                className="px-3 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 text-xs font-semibold"
              >
                Close
              </button>
              <button
                type="button"
                onClick={() => {
                  const target = previewUrl;
                  setPreviewUrl(null);
                  triggerNav(target);
                }}
                className="px-4 py-1.5 rounded-lg bg-[#0284C7] text-white text-xs font-semibold"
              >
                Open Tab
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
