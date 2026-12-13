import {
  app,
  BrowserWindow,
  clipboard,
  dialog,
  ipcMain,
  Menu,
  Notification,
  powerSaveBlocker,
  session,
  shell,
  WebContentsView
} from 'electron';
import * as crypto from 'node:crypto';
import * as dns from 'node:dns';
import * as fs from 'node:fs';
import * as path from 'node:path';
import WebSocket from 'ws';

interface DesktopTab {
  id: string;
  title: string;
  url: string;
  faviconUrl?: string;
  isIncognito: boolean;
  isLoading: boolean;
  canGoBack: boolean;
  canGoForward: boolean;
}

interface SpeedDialRecord {
  id: string;
  title: string;
  url: string;
  shortCode: string;
  accentBg: string;
  faviconUrl?: string;
}

interface BookmarkRecord {
  id: string;
  title: string;
  url: string;
  faviconUrl?: string;
  createdAt: number;
}

interface HistoryRecord {
  id: string;
  title: string;
  url: string;
  faviconUrl?: string;
  visitedAt: number;
}

interface DownloadRecord {
  id: string;
  fileName: string;
  sourceUrl: string;
  savePath: string;
  receivedBytes: number;
  totalBytes: number;
  status: 'Downloading' | 'Completed' | 'Failed';
  createdAt: number;
}

interface CosmeticRuleRecord {
  host: string;
  selector: string;
}

interface SavedConnector {
  id: string;
  label: string;
  modelHint: string;
  bearerToken: string;
  tokenPrefix: string;
  oauthClientId: string;
  oauthClientSecret: string;
  status: string;
  createdAt: number;
  connectedAt: number | null;
  lastUsedAt: number | null;
  totalCalls: number;
  mcpUrl: string;
  mcpUrlShort: string;
  mcpUrlWithKey: string;
  sarvamRestBaseUrl: string;
  openApiSpecUrl: string;
  oauthAuthorizeUrl: string;
  oauthTokenUrl: string;
}

interface CustomApiRecord {
  id: string;
  name: string;
  description: string;
  apiHost: string;
  authMethod: 'Bearer Token' | 'Basic Authentication Header' | 'Custom Header';
  headerName: string;
  obfuscatedToken: string;
  tokenPreview: string;
  useInMyChats: boolean;
  createdAt: number;
}

interface StoredConfig {
  deviceId: string;
  deviceSecret: string;
  bridgeUrl: string;
  searchEngineId: string;
  adBlockEnabled: boolean;
  alwaysUseHttps: boolean;
  stopAppRedirects: boolean;
  saveHistoryEnabled: boolean;
  keepScreenAwakeDuringAi: boolean;
  keepScreenAwakeManual: boolean;
  blockedAdsCount: number;
  defaultConnectorId: string;
  connectors: SavedConnector[];
  customApis: CustomApiRecord[];
  bookmarks: BookmarkRecord[];
  history: HistoryRecord[];
  downloads: DownloadRecord[];
  cosmeticRules: CosmeticRuleRecord[];
  speedDial: SpeedDialRecord[];
}

const DEFAULT_BRIDGE_URL = 'https://navai-mcp-bridge.workers.dev';
const HOME_URL = 'navai://home';

const DEFAULT_PC_SPEED_DIAL: SpeedDialRecord[] = [
  { id: 'sd-google', title: 'Google', url: 'https://www.google.com', shortCode: 'GO', accentBg: '#1A73E8' },
  { id: 'sd-ddg', title: 'DuckDuckGo', url: 'https://duckduckgo.com', shortCode: 'DD', accentBg: '#DE5833' },
  { id: 'sd-wiki', title: 'Wikipedia', url: 'https://en.wikipedia.org', shortCode: 'WK', accentBg: '#3366CC' },
  { id: 'sd-rtps', title: 'RTPS Bihar', url: 'https://serviceonline.bihar.gov.in/', shortCode: 'RT', accentBg: '#0F766E' },
  { id: 'sd-ssc', title: 'SSC Portal', url: 'https://ssc.gov.in/', shortCode: 'SS', accentBg: '#1D4ED8' },
  { id: 'sd-irctc', title: 'Railways', url: 'https://www.irctc.co.in/', shortCode: 'IR', accentBg: '#B45309' },
  { id: 'sd-nsp', title: 'NSP Portal', url: 'https://scholarships.gov.in/', shortCode: 'NS', accentBg: '#047857' },
  { id: 'sd-digi', title: 'DigiLocker', url: 'https://www.digilocker.gov.in/', shortCode: 'DL', accentBg: '#4338CA' }
];

const SEARCH_ENGINES: Record<string, { id: string; name: string; searchTemplate: string }> = {
  google: { id: 'google', name: 'Google', searchTemplate: 'https://www.google.com/search?q=' },
  duckduckgo: { id: 'duckduckgo', name: 'DuckDuckGo', searchTemplate: 'https://duckduckgo.com/?q=' },
  brave: { id: 'brave', name: 'Brave Search', searchTemplate: 'https://search.brave.com/search?q=' },
  bing: { id: 'bing', name: 'Microsoft Bing', searchTemplate: 'https://www.bing.com/search?q=' },
  ecosia: { id: 'ecosia', name: 'Ecosia', searchTemplate: 'https://www.ecosia.org/search?q=' },
  yahoo: { id: 'yahoo', name: 'Yahoo', searchTemplate: 'https://search.yahoo.com/search?p=' },
  yandex: { id: 'yandex', name: 'Yandex', searchTemplate: 'https://yandex.com/search/?text=' }
};

const SENSITIVE_HOST_KEYWORDS = [
  'uidai.gov.in',
  'myaadhaar.uidai.gov.in',
  'incometax.gov.in',
  'onlinesbi',
  'hdfcbank',
  'icicibank',
  'axisbank',
  'kotak',
  'paytm',
  'phonepe',
  'razorpay',
  'billdesk',
  'ccavenue',
  'npci.org.in',
  'paypal.com',
  'stripe.com'
];

const AD_BLOCK_HOSTS = [
  'doubleclick.net',
  'googlesyndication.com',
  'googleadservices.com',
  'adservice.google.com',
  'pagead2.googlesyndication.com',
  'taboola.com',
  'outbrain.com',
  'popads.net',
  'propellerads.com',
  'adnxs.com',
  'criteo.com',
  'scorecardresearch.com',
  'connect.facebook.net'
];

let mainWindow: BrowserWindow | null = null;
const tabViews = new Map<string, WebContentsView>();
let tabs: DesktopTab[] = [];
let activeTabId = '';
let isOverlayOpen = false;
let findBarVisible = false;

let bridgeStatus: 'DISCONNECTED' | 'CONNECTING' | 'CONNECTED' | 'PAUSED_FOR_HUMAN' | 'ERROR' = 'DISCONNECTED';
let bridgeReachable: boolean | null = null;
let bridgeTestMessage = '';
let liveActionMessage = '';
let humanPause: { reason: string; message: string; fieldId?: string } | null = null;
let dailyQuotaUsed = 0;
let dailyQuotaLimit = 600;
let wsClient: WebSocket | null = null;
let heartbeatTimer: NodeJS.Timeout | null = null;
let reconnectTimer: NodeJS.Timeout | null = null;
let reconnectAttempt = 0;
let userStoppedBridge = true;
let activeBridgeOrigin = '';
let powerBlockerId: number | null = null;
let pendingHumanResumeResolve: ((resumed: boolean) => void) | null = null;

function configPath(): string {
  return path.join(app.getPath('userData'), 'navai-config.json');
}

function loadConfig(): StoredConfig {
  const file = configPath();
  if (fs.existsSync(file)) {
    try {
      const parsed = JSON.parse(fs.readFileSync(file, 'utf8')) as Partial<StoredConfig>;
      if (parsed.deviceId && parsed.deviceSecret) {
        return {
          deviceId: parsed.deviceId,
          deviceSecret: parsed.deviceSecret,
          bridgeUrl: parsed.bridgeUrl || DEFAULT_BRIDGE_URL,
          searchEngineId: parsed.searchEngineId || 'google',
          adBlockEnabled: parsed.adBlockEnabled !== false,
          alwaysUseHttps: parsed.alwaysUseHttps !== false,
          stopAppRedirects: parsed.stopAppRedirects !== false,
          saveHistoryEnabled: parsed.saveHistoryEnabled !== false,
          keepScreenAwakeDuringAi: parsed.keepScreenAwakeDuringAi !== false,
          keepScreenAwakeManual: Boolean(parsed.keepScreenAwakeManual),
          blockedAdsCount: Number(parsed.blockedAdsCount || 0),
          defaultConnectorId: parsed.defaultConnectorId || '',
          connectors: Array.isArray(parsed.connectors) ? parsed.connectors : [],
          customApis: Array.isArray(parsed.customApis) ? parsed.customApis : [],
          bookmarks: Array.isArray(parsed.bookmarks) ? parsed.bookmarks : [],
          history: Array.isArray(parsed.history) ? parsed.history : [],
          downloads: Array.isArray(parsed.downloads) ? parsed.downloads : [],
          cosmeticRules: Array.isArray(parsed.cosmeticRules) ? parsed.cosmeticRules : [],
          speedDial:
            Array.isArray(parsed.speedDial) && parsed.speedDial.length > 0
              ? parsed.speedDial
              : DEFAULT_PC_SPEED_DIAL
        };
      }
    } catch {
      // regenerate clean defaults below
    }
  }
  const initial: StoredConfig = {
    deviceId: 'nvpc-' + crypto.randomBytes(6).toString('hex'),
    deviceSecret: crypto.randomBytes(24).toString('hex'),
    bridgeUrl: DEFAULT_BRIDGE_URL,
    searchEngineId: 'google',
    adBlockEnabled: true,
    alwaysUseHttps: true,
    stopAppRedirects: true,
    saveHistoryEnabled: true,
    keepScreenAwakeDuringAi: true,
    keepScreenAwakeManual: false,
    blockedAdsCount: 0,
    defaultConnectorId: '',
    connectors: [],
    customApis: [],
    bookmarks: [
      {
        id: 'bm-rtps',
        title: 'RTPS Bihar — ServicePlus',
        url: 'https://serviceonline.bihar.gov.in/',
        createdAt: Date.now()
      }
    ],
    history: [],
    downloads: [],
    cosmeticRules: [],
    speedDial: DEFAULT_PC_SPEED_DIAL
  };
  saveConfig(initial);
  return initial;
}

function saveConfig(cfg: StoredConfig): void {
  try {
    fs.mkdirSync(path.dirname(configPath()), { recursive: true });
    fs.writeFileSync(configPath(), JSON.stringify(cfg, null, 2), 'utf8');
  } catch {
    // ignore disk errors cleanly
  }
}

let config: StoredConfig;

function normalizeBridgeHttpUrl(rawUrl?: string): string {
  const candidate = (rawUrl || config.bridgeUrl || DEFAULT_BRIDGE_URL).trim().replace(/\/+$/, '');
  const httpUrl = candidate
    .replace(/^wss:\/\//i, 'https://')
    .replace(/^ws:\/\//i, 'http://')
    .replace(/\/ws\/device$/i, '');
  if (httpUrl.startsWith('https://') || httpUrl.startsWith('http://')) {
    return httpUrl;
  }
  return `https://${httpUrl}`;
}

function isHostAllowedForBridge(httpOrigin: string): boolean {
  try {
    const parsed = new URL(httpOrigin);
    if (parsed.protocol === 'https:') return true;
    return parsed.hostname === 'localhost' || parsed.hostname === '127.0.0.1';
  } catch {
    return false;
  }
}

function hydrateConnector(origin: string, raw: Partial<SavedConnector>): SavedConnector {
  const token = raw.bearerToken || '';
  return {
    id: raw.id || '',
    label: raw.label || 'Universal AI',
    modelHint: raw.modelHint || 'Universal AI',
    bearerToken: token,
    tokenPrefix: raw.tokenPrefix || '',
    oauthClientId: raw.oauthClientId || '',
    oauthClientSecret: raw.oauthClientSecret || '',
    status: raw.status || 'ACTIVE',
    createdAt: raw.createdAt || Date.now(),
    connectedAt: typeof raw.connectedAt === 'number' && raw.connectedAt > 0 ? raw.connectedAt : null,
    lastUsedAt: typeof raw.lastUsedAt === 'number' && raw.lastUsedAt > 0 ? raw.lastUsedAt : null,
    totalCalls: Number(raw.totalCalls || 0),
    mcpUrl: raw.mcpUrl || `${origin}/api/mcp`,
    mcpUrlShort: raw.mcpUrlShort || `${origin}/mcp`,
    mcpUrlWithKey: raw.mcpUrlWithKey || (token ? `${origin}/api/mcp?key=${token}` : `${origin}/api/mcp`),
    sarvamRestBaseUrl: raw.sarvamRestBaseUrl || `${origin}/api/v1/browser`,
    openApiSpecUrl: raw.openApiSpecUrl || `${origin}/openapi.json`,
    oauthAuthorizeUrl: raw.oauthAuthorizeUrl || `${origin}/oauth/authorize`,
    oauthTokenUrl: raw.oauthTokenUrl || `${origin}/oauth/token`
  };
}

function maskTokenPreview(rawToken: string): string {
  const clean = rawToken.trim();
  if (clean.length <= 8) return '••••••••';
  return `${clean.slice(0, 4)}••••••••${clean.slice(-4)}`;
}

function obfuscateToken(rawToken: string, salt: string): string {
  const buf = Buffer.from(rawToken.trim(), 'utf8');
  const key = Buffer.from(salt || 'navai_desktop_salt', 'utf8');
  const out = Buffer.alloc(buf.length);
  for (let i = 0; i < buf.length; i++) {
    out[i] = buf[i] ^ key[i % key.length];
  }
  return out.toString('hex');
}

function deobfuscateToken(hexToken: string, salt: string): string {
  if (!hexToken || hexToken.length % 2 !== 0) return '';
  try {
    const buf = Buffer.from(hexToken, 'hex');
    const key = Buffer.from(salt || 'navai_desktop_salt', 'utf8');
    const out = Buffer.alloc(buf.length);
    for (let i = 0; i < buf.length; i++) {
      out[i] = buf[i] ^ key[i % key.length];
    }
    return out.toString('utf8');
  } catch {
    return '';
  }
}

function normalizeAndValidateHttpsHost(rawHost: string): { ok: true; host: string } | { ok: false; error: string } {
  const clean = rawHost
    .trim()
    .replace(/^https?:\/\//i, '')
    .split('/')[0]
    .toLowerCase();
  if (!clean || clean.includes(' ') || !clean.includes('.')) {
    return { ok: false, error: 'Enter a valid public HTTPS host (e.g. api.sarvam.ai or *.example.com).' };
  }
  const bare = clean.replace(/^\*\./, '');
  if (bare === 'localhost' || bare.startsWith('127.') || bare.startsWith('10.') || bare.startsWith('192.168.')) {
    return { ok: false, error: 'Public HTTPS host only (localhost/private IPs are blocked).' };
  }
  return { ok: true, host: clean };
}

function unwrapSearchRedirectUrl(rawUrl: string): string {
  const trimmed = (rawUrl || '').trim();
  if (!trimmed) return trimmed;
  try {
    const parsed = new URL(trimmed);
    const host = parsed.hostname.toLowerCase();
    const pathname = parsed.pathname;
    if (host.includes('google.') && (pathname === '/url' || pathname.startsWith('/url/'))) {
      const target = parsed.searchParams.get('q') || parsed.searchParams.get('url');
      if (target && /^https?:\/\//i.test(target)) return target;
    }
    if (host.includes('google.') && pathname.startsWith('/amp/s/')) {
      const ampRest = pathname.slice('/amp/s/'.length);
      if (ampRest.includes('.')) {
        return `https://${ampRest}${parsed.search}${parsed.hash}`;
      }
    }
    if (host.includes('duckduckgo.com') && pathname.startsWith('/l/')) {
      const target = parsed.searchParams.get('uddg');
      if (target && /^https?:\/\//i.test(target)) return target;
    }
    if (host.includes('search.yahoo.') && trimmed.includes('/RU=')) {
      const encoded = trimmed.split('/RU=')[1]?.split('/')[0];
      if (encoded) {
        const decoded = decodeURIComponent(encoded);
        if (/^https?:\/\//i.test(decoded)) return decoded;
      }
    }
    if (host.endsWith('bing.com') && pathname.startsWith('/ck/a')) {
      const rawU = parsed.searchParams.get('u');
      if (rawU && rawU.startsWith('a1') && rawU.length > 4) {
        const b64 = rawU.slice(2).replace(/-/g, '+').replace(/_/g, '/');
        const padded = b64 + '='.repeat((4 - (b64.length % 4)) % 4);
        const decoded = Buffer.from(padded, 'base64').toString('utf8');
        if (/^https?:\/\//i.test(decoded)) return decoded;
      }
    }
  } catch {
    return trimmed;
  }
  return trimmed;
}

function upgradeToHttpsIfEnabled(url: string, alwaysHttps: boolean): string {
  if (!alwaysHttps || !/^http:\/\//i.test(url)) return url;
  try {
    const parsed = new URL(url);
    const h = parsed.hostname.toLowerCase();
    if (h === 'localhost' || h.startsWith('127.') || h.startsWith('192.168.') || h.startsWith('10.')) {
      return url;
    }
    parsed.protocol = 'https:';
    return parsed.toString();
  } catch {
    return url;
  }
}

function resolveUserNavigation(input: string, searchEngineId: string): string {
  const trimmed = unwrapSearchRedirectUrl(input.trim());
  if (!trimmed || trimmed === HOME_URL || trimmed === 'about:blank') return HOME_URL;
  if (/^https?:\/\//i.test(trimmed)) return upgradeToHttpsIfEnabled(trimmed, config?.alwaysUseHttps !== false);
  if (!/\s/.test(trimmed) && (trimmed.includes('.') || trimmed.startsWith('localhost'))) {
    return upgradeToHttpsIfEnabled(`https://${trimmed}`, config?.alwaysUseHttps !== false);
  }
  const engine = SEARCH_ENGINES[searchEngineId] || SEARCH_ENGINES.google;
  return `${engine.searchTemplate}${encodeURIComponent(trimmed)}`;
}

function isSensitiveUrl(url: string): boolean {
  try {
    const host = new URL(url).hostname.toLowerCase();
    return SENSITIVE_HOST_KEYWORDS.some((kw) => host === kw || host.endsWith(`.${kw}`) || host.includes(kw));
  } catch {
    return false;
  }
}

function isSafeGovtHost(host: string): boolean {
  const h = host.toLowerCase();
  return h.endsWith('.gov.in') || h.endsWith('.nic.in') || h.endsWith('.ac.in');
}

let cachedAdHostSet: Set<string> | null = null;
let cachedCosmeticCss: string | null = null;

function getDesktopAdHostSet(): Set<string> {
  if (cachedAdHostSet) return cachedAdHostSet;
  const set = new Set<string>(AD_BLOCK_HOSTS);
  const candidates = [
    path.join(__dirname, 'assets', 'adblock', 'blocklist_hosts.txt'),
    path.resolve(__dirname, '..', '..', 'app', 'src', 'main', 'assets', 'adblock', 'blocklist_hosts.txt')
  ];
  for (const file of candidates) {
    if (fs.existsSync(file)) {
      try {
        const raw = fs.readFileSync(file, 'utf8');
        for (const line of raw.split(/\r?\n/)) {
          const t = line.trim().toLowerCase();
          if (!t || t.startsWith('#') || t.startsWith('!')) continue;
          const parts = t.split(/\s+/);
          const host = (parts.length >= 2 && (parts[0] === '0.0.0.0' || parts[0] === '127.0.0.1') ? parts[1] : parts[0]).replace(/^www\./, '');
          if (host && host.includes('.') && !isSafeGovtHost(host)) {
            set.add(host);
          }
        }
        break;
      } catch {
        // fallback to built-in list
      }
    }
  }
  cachedAdHostSet = set;
  return set;
}

function getDesktopCosmeticCss(): string {
  if (cachedCosmeticCss !== null) return cachedCosmeticCss;
  const candidates = [
    path.join(__dirname, 'assets', 'adblock', 'cosmetic_rules.css'),
    path.resolve(__dirname, '..', '..', 'app', 'src', 'main', 'assets', 'adblock', 'cosmetic_rules.css')
  ];
  for (const file of candidates) {
    if (fs.existsSync(file)) {
      try {
        cachedCosmeticCss = fs.readFileSync(file, 'utf8');
        return cachedCosmeticCss;
      } catch {
        // ignore
      }
    }
  }
  cachedCosmeticCss = '';
  return cachedCosmeticCss;
}

function isAdHost(host: string): boolean {
  const clean = host.toLowerCase().replace(/^www\./, '');
  const set = getDesktopAdHostSet();
  if (set.has(clean)) return true;
  let dot = clean.indexOf('.');
  while (dot !== -1 && dot + 1 < clean.length) {
    if (set.has(clean.slice(dot + 1))) return true;
    dot = clean.indexOf('.', dot + 1);
  }
  return false;
}

function isStrictAdUrl(rawUrl: string, reqHost: string): boolean {
  const lower = rawUrl.toLowerCase();
  const h = reqHost.toLowerCase().replace(/^www\./, '');
  if (h === 'youtube.com' || h.endsWith('.youtube.com') || h === 'youtu.be') {
    if (
      lower.includes('/pagead/') ||
      lower.includes('/api/stats/ads') ||
      lower.includes('/api/stats/atr') ||
      lower.includes('/ptracking') ||
      lower.includes('/get_midroll_info') ||
      lower.includes('/youtubei/v1/player/ad_break') ||
      lower.includes('/youtubei/v1/log_event') ||
      lower.includes('/pcs/activeview') ||
      lower.includes('adunit=')
    ) {
      return true;
    }
  }
  if (h === 'googlevideo.com' || h.endsWith('.googlevideo.com')) {
    return (
      lower.includes('&oad=') ||
      lower.includes('?oad=') ||
      lower.includes('&adformat=') ||
      lower.includes('?adformat=') ||
      lower.includes('&ctier=l') ||
      lower.includes('ad_type=')
    );
  }
  return (
    lower.includes('/pagead/js/adsbygoogle') ||
    lower.includes('/pagead/ads?') ||
    lower.includes('/gampad/ads') ||
    lower.includes('/adserver/') ||
    lower.includes('/ads/prebid') ||
    lower.includes('/popunder.') ||
    lower.includes('/vast.xml') ||
    lower.includes('googlesyndication.com/pagead')
  );
}

function hasAiFlameVisible(): boolean {
  return bridgeStatus === 'CONNECTED' || bridgeStatus === 'CONNECTING' || bridgeStatus === 'PAUSED_FOR_HUMAN' || Boolean(humanPause);
}

function syncPowerSaveBlocker(): void {
  if (!config || !powerSaveBlocker) return;
  const shouldKeepAwake = (hasAiFlameVisible() && config.keepScreenAwakeDuringAi) || config.keepScreenAwakeManual;
  if (shouldKeepAwake) {
    if (powerBlockerId === null || !powerSaveBlocker.isStarted(powerBlockerId)) {
      powerBlockerId = powerSaveBlocker.start('prevent-display-sleep');
    }
  } else if (powerBlockerId !== null) {
    if (powerSaveBlocker.isStarted(powerBlockerId)) {
      powerSaveBlocker.stop(powerBlockerId);
    }
    powerBlockerId = null;
  }
}

let bookmarksBarVisible = false;

function syncViewBounds(): void {
  if (!mainWindow) return;
  const [winW, winH] = mainWindow.getContentSize();
  const topOffset = 88 + (bookmarksBarVisible ? 32 : 0) + (findBarVisible ? 38 : 0);
  const bottomOffset = hasAiFlameVisible() ? 38 : 0;
  const activeTab = tabs.find((t) => t.id === activeTabId);
  const showActiveWeb = Boolean(activeTab && activeTab.url !== HOME_URL && !isOverlayOpen);

  for (const [id, view] of tabViews.entries()) {
    const visible = showActiveWeb && id === activeTabId;
    view.setVisible(visible);
    if (visible) {
      view.setBounds({
        x: 0,
        y: topOffset,
        width: Math.max(320, winW),
        height: Math.max(180, winH - topOffset - bottomOffset)
      });
    }
  }
}

function serializeState() {
  const isKeepAwakeActive =
    Boolean(config) && ((hasAiFlameVisible() && config.keepScreenAwakeDuringAi) || config.keepScreenAwakeManual);
  return {
    version: '1.4.0',
    tabs,
    activeTabId,
    bookmarksBarVisible,
    searchEngineId: config.searchEngineId,
    adBlockEnabled: config.adBlockEnabled,
    alwaysUseHttps: config.alwaysUseHttps,
    stopAppRedirects: config.stopAppRedirects,
    saveHistoryEnabled: config.saveHistoryEnabled,
    keepScreenAwakeDuringAi: config.keepScreenAwakeDuringAi,
    keepScreenAwakeManual: config.keepScreenAwakeManual,
    isKeepAwakeActive,
    blockedAdsCount: config.blockedAdsCount,
    bridgeUrl: config.bridgeUrl,
    deviceId: config.deviceId,
    bridgeStatus,
    bridgeReachable,
    bridgeTestMessage,
    liveActionMessage,
    humanPause,
    defaultConnectorId: config.defaultConnectorId,
    connectors: config.connectors,
    customApis: config.customApis.map((api) => ({
      ...api,
      obfuscatedToken: undefined
    })),
    bookmarks: config.bookmarks,
    history: config.history.slice(0, 100),
    downloads: config.downloads.slice(0, 50),
    speedDial: config.speedDial,
    dailyQuotaUsed,
    dailyQuotaLimit
  };
}

function broadcastState(): void {
  syncPowerSaveBlocker();
  syncViewBounds();
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send('navai:state-update', serializeState());
  }
}

function loadDomBridgeScript(): string {
  const candidates = [
    path.join(__dirname, 'navai_dom_bridge.js'),
    path.resolve(__dirname, '..', '..', 'app', 'src', 'main', 'assets', 'js', 'navai_dom_bridge.js')
  ];
  for (const file of candidates) {
    if (fs.existsSync(file)) {
      return fs.readFileSync(file, 'utf8');
    }
  }
  return '';
}

const YOUTUBE_ADSHIELD_SCRIPT = `(function() {
  if (window.__NAVAI_YT_ADSHIELD__) return;
  window.__NAVAI_YT_ADSHIELD__ = true;
  var stripAds = function(obj) {
    if (!obj || typeof obj !== 'object') return;
    if (Array.isArray(obj.adPlacements)) obj.adPlacements = [];
    if (Array.isArray(obj.playerAds)) obj.playerAds = [];
    if (Array.isArray(obj.adSlots)) obj.adSlots = [];
  };
  try { stripAds(window.ytInitialPlayerResponse); } catch (_) {}
  if (typeof window.fetch === 'function' && !window.fetch.__navaiWrapped) {
    var origFetch = window.fetch.bind(window);
    var wrapped = function(input, init) {
      var u = typeof input === 'string' ? input : (input && input.url) || '';
      if (u.indexOf('/youtubei/v1/player') !== -1) {
        return origFetch(input, init).then(function(resp) {
          try {
            return resp.clone().json().then(function(data) {
              stripAds(data);
              return new Response(JSON.stringify(data), { status: resp.status, statusText: resp.statusText, headers: resp.headers });
            }).catch(function() { return resp; });
          } catch (_) { return resp; }
        });
      }
      return origFetch(input, init);
    };
    wrapped.__navaiWrapped = true;
    window.fetch = wrapped;
  }
  var sweep = function() {
    try {
      stripAds(window.ytInitialPlayerResponse);
      document.querySelectorAll('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, button[id^="skip-button"]').forEach(function(b) { try { b.click(); } catch (_) {} });
      var p = document.querySelector('.html5-video-player');
      if (p && (p.classList.contains('ad-showing') || p.classList.contains('ad-interrupting'))) {
        var v = p.querySelector('video');
        if (v) {
          v.muted = true;
          if (isFinite(v.duration) && v.duration > 0 && v.currentTime < v.duration - 0.1) v.currentTime = v.duration;
          v.playbackRate = 16;
        }
      }
      document.querySelectorAll('ytd-enforcement-message-view-model').forEach(function(el) {
        (el.closest('tp-yt-paper-dialog') || el).remove();
        var v = document.querySelector('video');
        if (v && v.paused) { try { v.play(); } catch (_) {} }
      });
    } catch (_) {}
  };
  sweep();
  var last = 0;
  new MutationObserver(function() {
    var now = Date.now();
    if (now - last < 180) return;
    last = now;
    sweep();
  }).observe(document.documentElement || document, { childList: true, subtree: true, attributes: true, attributeFilter: ['class'] });
})();`;

function applyCosmeticRulesToWebContents(wc: any): void {
  try {
    const currentUrl = String(wc.getURL() || '');
    if (!/^https?:\/\//i.test(currentUrl)) return;
    const host = new URL(currentUrl).hostname.toLowerCase().replace(/^www\./, '');
    if (isSafeGovtHost(host)) return;

    const cssParts: string[] = [];
    if (config?.adBlockEnabled) {
      const globalCss = getDesktopCosmeticCss();
      if (globalCss) cssParts.push(globalCss);
    }
    const matching = config.cosmeticRules.filter((r) => r.host.toLowerCase().replace(/^www\./, '') === host);
    if (matching.length > 0) {
      cssParts.push(matching.map((r) => `${r.selector} { display: none !important; }`).join('\n'));
    }
    if (cssParts.length > 0) {
      void wc.insertCSS(cssParts.join('\n')).catch(() => undefined);
    }
    if (config?.adBlockEnabled && (host === 'youtube.com' || host.endsWith('.youtube.com') || host === 'youtu.be')) {
      void wc.executeJavaScript(YOUTUBE_ADSHIELD_SCRIPT).catch(() => undefined);
    }
  } catch {
    // ignore invalid URL
  }
}

function attachAdBlockToSession(targetSession: any): void {
  if (!targetSession?.webRequest?.onBeforeRequest) return;
  targetSession.webRequest.onBeforeRequest(
    { urls: ['*://*/*'] },
    (details: { url: string; resourceType?: string; referrer?: string }, callback: (resp: { cancel?: boolean }) => void) => {
      if (!config?.adBlockEnabled || details.resourceType === 'mainFrame') {
        callback({});
        return;
      }
      try {
        const reqHost = new URL(details.url).hostname.toLowerCase();
        const refHost = details.referrer ? new URL(details.referrer).hostname.toLowerCase() : '';
        if (isSafeGovtHost(reqHost) || (refHost && isSafeGovtHost(refHost))) {
          callback({});
          return;
        }
        if (isStrictAdUrl(details.url, reqHost) || isAdHost(reqHost)) {
          config.blockedAdsCount += 1;
          callback({ cancel: true });
          return;
        }
      } catch {
        // allow malformed URL
      }
      callback({});
    }
  );
}

function recordHistoryVisit(title: string, url: string, isIncognito: boolean, faviconUrl?: string): void {
  if (isIncognito || !config.saveHistoryEnabled || !url || url === HOME_URL || url.startsWith('about:') || url.startsWith('data:')) return;
  const last = config.history[0];
  if (last && last.url === url && Date.now() - last.visitedAt < 5000) {
    if (faviconUrl && !last.faviconUrl) {
      last.faviconUrl = faviconUrl;
      saveConfig(config);
    }
    return;
  }
  config.history = [
    {
      id: 'hist_' + crypto.randomBytes(4).toString('hex'),
      title: title || url,
      url,
      faviconUrl,
      visitedAt: Date.now()
    },
    ...config.history.slice(0, 199)
  ];
  saveConfig(config);
}

function escapeHtmlAttr(raw: string): string {
  return String(raw || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function buildLoadErrorHtml(failedUrl: string, errorCode: number, errorDescription: string): string {
  const safeUrl = escapeHtmlAttr(failedUrl);
  const safeDesc = escapeHtmlAttr(errorDescription || 'Page failed to load');
  return `<!DOCTYPE html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><style>
    body{margin:0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif;background:#071a26;color:#e2e8f0;display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px;}
    .card{max-width:460px;width:100%;background:#0f2433;border:1px solid rgba(56,189,248,0.35);border-radius:18px;padding:24px;box-shadow:0 16px 40px rgba(0,0,0,0.35);}
    h2{margin:0 0 8px;font-size:18px;color:#38bdf8;}
    p{margin:0 0 12px;font-size:13px;line-height:1.5;color:#cbd5e1;word-break:break-word;}
    .code{font-family:monospace;font-size:11px;color:#94a3b8;margin-bottom:16px;}
    .actions{display:flex;gap:10px;flex-wrap:wrap;}
    a.btn{display:inline-block;padding:9px 16px;border-radius:10px;background:#0284c7;color:#fff;text-decoration:none;font-size:13px;font-weight:600;}
    a.btn.secondary{background:#1e293b;border:1px solid rgba(148,163,184,0.4);}
  </style></head><body><div class="card">
    <h2>Connection interrupted</h2>
    <p>${safeDesc}</p>
    <p class="code">Code ${errorCode} · ${safeUrl}</p>
    <div class="actions">
      <a class="btn" href="${safeUrl}">Retry Page</a>
      <a class="btn secondary" href="navai://home">Back to Home</a>
    </div>
  </div></body></html>`;
}

const closedTabsStack: Array<{ url: string; title: string }> = [];

function switchTabByDelta(delta: number): void {
  if (tabs.length <= 1) return;
  const idx = tabs.findIndex((t) => t.id === activeTabId);
  const nextIdx = (((idx >= 0 ? idx : 0) + delta) % tabs.length + tabs.length) % tabs.length;
  selectTab(tabs[nextIdx].id);
}

function switchTabByIndex(indexOneBased: number): void {
  if (tabs.length === 0) return;
  const target = indexOneBased === 9 ? tabs[tabs.length - 1] : tabs[indexOneBased - 1];
  if (target) selectTab(target.id);
}

function reopenLastClosedTab(): boolean {
  const last = closedTabsStack.pop();
  if (!last) return false;
  createTab({ url: last.url, isIncognito: false });
  return true;
}

function toggleBookmarksBarVisibility(): boolean {
  bookmarksBarVisible = !bookmarksBarVisible;
  syncViewBounds();
  broadcastState();
  return bookmarksBarVisible;
}

function attachBrowserShortcutsToWebContents(wc: WebContentsView['webContents']): void {
  wc.on('before-input-event', (event: { preventDefault?: () => void }, input: { type?: string; key?: string; control?: boolean; meta?: boolean; shift?: boolean; alt?: boolean }) => {
    if (input.type !== 'keyDown') return;
    const mod = Boolean(input.control || input.meta);
    const shift = Boolean(input.shift);
    const alt = Boolean(input.alt);
    const key = String(input.key || '');
    const lower = key.toLowerCase();

    if (mod && !shift && lower === 't') {
      event.preventDefault?.();
      createTab({ isIncognito: false });
    } else if (mod && shift && lower === 't') {
      event.preventDefault?.();
      reopenLastClosedTab();
    } else if (mod && shift && lower === 'n') {
      event.preventDefault?.();
      createTab({ isIncognito: true });
    } else if ((mod && !shift && lower === 'w') || (mod && key === 'F4')) {
      event.preventDefault?.();
      closeTab(activeTabId);
    } else if (mod && shift && lower === 'b') {
      event.preventDefault?.();
      toggleBookmarksBarVisibility();
    } else if (mod && !shift && lower === 'r') {
      event.preventDefault?.();
      wc.reload();
    } else if (mod && shift && lower === 'r') {
      event.preventDefault?.();
      wc.reloadIgnoringCache?.();
    } else if (key === 'F5') {
      event.preventDefault?.();
      wc.reload();
    } else if (mod && key === 'Tab') {
      event.preventDefault?.();
      switchTabByDelta(shift ? -1 : 1);
    } else if (mod && !shift && /^[1-9]$/.test(key)) {
      event.preventDefault?.();
      switchTabByIndex(Number(key));
    } else if (alt && key === 'ArrowLeft') {
      event.preventDefault?.();
      if (wc.navigationHistory.canGoBack()) wc.navigationHistory.goBack();
    } else if (alt && key === 'ArrowRight') {
      event.preventDefault?.();
      if (wc.navigationHistory.canGoForward()) wc.navigationHistory.goForward();
    } else if (alt && key === 'Home') {
      event.preventDefault?.();
      navigateActiveTab(HOME_URL);
    } else if (mod && !shift && lower === 'd') {
      event.preventDefault?.();
      mainWindow?.webContents.send('navai:shortcut', 'toggle-bookmark');
    } else if ((mod && !shift && lower === 'l') || (alt && lower === 'd')) {
      event.preventDefault?.();
      mainWindow?.webContents.focus();
      mainWindow?.webContents.send('navai:shortcut', 'focus-omnibox');
    } else if (mod && !shift && lower === 'f') {
      event.preventDefault?.();
      mainWindow?.webContents.focus();
      mainWindow?.webContents.send('navai:shortcut', 'open-find');
    } else if (mod && !shift && lower === 'h') {
      event.preventDefault?.();
      mainWindow?.webContents.send('navai:shortcut', 'open-history');
    } else if (mod && !shift && lower === 'j') {
      event.preventDefault?.();
      mainWindow?.webContents.send('navai:shortcut', 'open-downloads');
    } else if (mod && shift && lower === 'o') {
      event.preventDefault?.();
      mainWindow?.webContents.send('navai:shortcut', 'open-bookmarks');
    } else if (mod && !shift && key === ',') {
      event.preventDefault?.();
      mainWindow?.webContents.send('navai:shortcut', 'open-settings');
    } else if (mod && shift && (key === 'Delete' || key === 'Backspace')) {
      event.preventDefault?.();
      mainWindow?.webContents.send('navai:shortcut', 'open-clear-data');
    } else if (mod && (key === '+' || key === '=')) {
      event.preventDefault?.();
      const next = Math.min(2, Math.round((Number(wc.getZoomFactor?.() || 1) + 0.1) * 10) / 10);
      wc.setZoomFactor?.(next);
    } else if (mod && key === '-') {
      event.preventDefault?.();
      const next = Math.max(0.5, Math.round((Number(wc.getZoomFactor?.() || 1) - 0.1) * 10) / 10);
      wc.setZoomFactor?.(next);
    } else if (mod && key === '0') {
      event.preventDefault?.();
      wc.setZoomFactor?.(1);
    }
  });
}

function createTab(opts: { url?: string; isIncognito?: boolean } = {}): DesktopTab {
  const id = 'tab_' + crypto.randomBytes(4).toString('hex');
  const isIncognito = Boolean(opts.isIncognito);
  const targetUrl = resolveUserNavigation(opts.url || HOME_URL, config.searchEngineId);

  const tab: DesktopTab = {
    id,
    title: isIncognito ? 'Private Tab' : targetUrl === HOME_URL ? 'New Tab' : targetUrl,
    url: targetUrl,
    isIncognito,
    isLoading: targetUrl !== HOME_URL,
    canGoBack: false,
    canGoForward: false
  };

  const partition = isIncognito ? `incognito-${id}` : 'persist:navai-main';
  const tabSession = session.fromPartition ? session.fromPartition(partition) : session.defaultSession;
  if (isIncognito && tabSession) {
    attachAdBlockToSession(tabSession);
  }

  const view = new WebContentsView({
    webPreferences: {
      partition,
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  });

  const wc = view.webContents;
  attachBrowserShortcutsToWebContents(wc);
  const syncFromWc = () => {
    const currentUrl = wc.getURL();
    if (currentUrl && !currentUrl.startsWith('about:blank') && !currentUrl.startsWith('data:text/html')) {
      tab.url = currentUrl;
    }
    const title = wc.getTitle();
    if (title) {
      tab.title = title;
    }
    tab.canGoBack = wc.navigationHistory.canGoBack();
    tab.canGoForward = wc.navigationHistory.canGoForward();
    broadcastState();
  };

  wc.on('did-start-loading', () => {
    if (tab.url !== HOME_URL) {
      tab.isLoading = true;
      broadcastState();
    }
  });

  wc.on('did-stop-loading', () => {
    tab.isLoading = false;
    syncFromWc();
    recordHistoryVisit(tab.title, tab.url, tab.isIncognito, tab.faviconUrl);
  });

  wc.on('page-title-updated', (_event: unknown, title: string) => {
    if (title) {
      tab.title = title;
      broadcastState();
    }
  });

  wc.on('page-favicon-updated', (_event: unknown, favicons: string[]) => {
    const iconUrl = Array.isArray(favicons) ? favicons.find((f) => typeof f === 'string' && /^https?:\/\//i.test(f)) : undefined;
    if (!iconUrl) return;
    tab.faviconUrl = iconUrl;
    try {
      const host = new URL(tab.url).hostname.replace(/^www\./, '').toLowerCase();
      let changed = false;
      for (const sd of config.speedDial) {
        try {
          if (new URL(sd.url).hostname.replace(/^www\./, '').toLowerCase() === host && sd.faviconUrl !== iconUrl) {
            sd.faviconUrl = iconUrl;
            changed = true;
          }
        } catch {
          // ignore
        }
      }
      for (const bm of config.bookmarks) {
        try {
          if (new URL(bm.url).hostname.replace(/^www\./, '').toLowerCase() === host && bm.faviconUrl !== iconUrl) {
            bm.faviconUrl = iconUrl;
            changed = true;
          }
        } catch {
          // ignore
        }
      }
      if (changed) saveConfig(config);
    } catch {
      // ignore
    }
    broadcastState();
  });

  wc.on('will-navigate', (event: { preventDefault?: () => void }, navUrl: string) => {
    const trimmedNav = (navUrl || '').trim();
    if (trimmedNav === HOME_URL) {
      event.preventDefault?.();
      navigateActiveTab(HOME_URL);
      return;
    }
    const lowerNav = trimmedNav.toLowerCase();
    if (config.stopAppRedirects && !lowerNav.startsWith('http://') && !lowerNav.startsWith('https://') && !lowerNav.startsWith('about:') && !lowerNav.startsWith('data:') && !lowerNav.startsWith('blob:')) {
      event.preventDefault?.();
      return;
    }
    const unwrapped = upgradeToHttpsIfEnabled(unwrapSearchRedirectUrl(trimmedNav), config.alwaysUseHttps);
    if (unwrapped && unwrapped !== navUrl) {
      event.preventDefault?.();
      void wc.loadURL(unwrapped);
    }
  });

  wc.on('did-fail-load', (_event: unknown, errorCode: number, errorDescription: string, validatedURL: string, isMainFrame: boolean) => {
    if (!isMainFrame || errorCode === -3 || errorCode === 0) return;
    if (!validatedURL || validatedURL.startsWith('data:')) return;
    tab.isLoading = false;
    broadcastState();
    const html = buildLoadErrorHtml(validatedURL, errorCode, errorDescription);
    void wc.loadURL(`data:text/html;charset=utf-8,${encodeURIComponent(html)}`);
  });

  wc.on('did-navigate', syncFromWc);
  wc.on('did-navigate-in-page', syncFromWc);
  wc.on('dom-ready', () => applyCosmeticRulesToWebContents(wc));

  wc.on('did-finish-load', () => {
    applyCosmeticRulesToWebContents(wc);
    if (!tab.isIncognito && !isSensitiveUrl(wc.getURL())) {
      const bridgeCode = loadDomBridgeScript();
      if (bridgeCode) {
        void wc.executeJavaScript(bridgeCode).catch(() => undefined);
      }
    }
  });

  // 10-Item Quetta-style Native Desktop Right-Click Context Menu
  wc.on('context-menu', (_event: unknown, params: { linkURL?: string; linkText?: string; selectionText?: string; x?: number; y?: number }) => {
    const linkUrl = (params.linkURL || '').trim();
    const textToCopy = (params.selectionText || params.linkText || tab.title || '').trim();
    const targetUrl = linkUrl || tab.url;

    const template: Array<Record<string, unknown>> = [
      ...(linkUrl
        ? [
            { label: 'Open in new tab', click: () => createTab({ url: linkUrl, isIncognito: tab.isIncognito }) },
            { label: 'Open in New Private Tab', click: () => createTab({ url: linkUrl, isIncognito: true }) },
            { type: 'separator' },
            { label: 'Copy Link', click: () => clipboard.writeText(linkUrl) },
            { label: 'Download link', click: () => wc.downloadURL(linkUrl) }
          ]
        : [
            { label: 'Back', enabled: wc.navigationHistory.canGoBack(), click: () => wc.navigationHistory.goBack() },
            { label: 'Forward', enabled: wc.navigationHistory.canGoForward(), click: () => wc.navigationHistory.goForward() },
            { label: 'Reload', click: () => wc.reload() }
          ]),
      ...(textToCopy ? [{ label: 'Copy Text', click: () => clipboard.writeText(textToCopy) }] : []),
      { type: 'separator' },
      {
        label: 'Block element...',
        click: () => {
          const clickX = Number(params.x || 0);
          const clickY = Number(params.y || 0);
          const js = `(() => {
            const el = document.elementFromPoint(${clickX}, ${clickY});
            if (!el || el === document.body || el === document.documentElement) return null;
            el.style.setProperty('display', 'none', 'important');
            if (el.id) return '#' + CSS.escape(el.id);
            const cls = (el.className && typeof el.className === 'string')
              ? el.className.trim().split(/\\s+/).filter(Boolean).slice(0, 2).map((c) => '.' + CSS.escape(c)).join('')
              : '';
            return el.tagName.toLowerCase() + cls;
          })()`;
          void wc.executeJavaScript(js).then((selector: string | null) => {
            if (!selector || !/^https?:\/\//i.test(targetUrl)) return;
            const host = new URL(targetUrl).hostname.toLowerCase();
            if (!config.cosmeticRules.some((r) => r.host === host && r.selector === selector)) {
              config.cosmeticRules.push({ host, selector });
              saveConfig(config);
            }
          }).catch(() => undefined);
        }
      },
      { label: 'Inspect Element', click: () => wc.inspectElement(Number(params.x || 0), Number(params.y || 0)) }
    ];

    const menu = Menu.buildFromTemplate(template);
    menu.popup({ window: mainWindow || undefined });
  });

  wc.setWindowOpenHandler(({ url }: { url: string }) => {
    const trimmed = (url || '').trim();
    if (trimmed === HOME_URL) {
      navigateActiveTab(HOME_URL);
      return { action: 'deny' };
    }
    const lower = trimmed.toLowerCase();
    if (config.stopAppRedirects && !lower.startsWith('http://') && !lower.startsWith('https://') && !lower.startsWith('about:')) {
      return { action: 'deny' };
    }
    const unwrapped = upgradeToHttpsIfEnabled(unwrapSearchRedirectUrl(trimmed), config.alwaysUseHttps);
    if (unwrapped && unwrapped !== 'about:blank' && /^https?:\/\//i.test(unwrapped)) {
      createTab({ url: unwrapped, isIncognito: tab.isIncognito });
    }
    return { action: 'deny' };
  });

  tabViews.set(id, view);
  if (mainWindow) {
    mainWindow.contentView.addChildView(view);
  }
  tabs.push(tab);
  activeTabId = id;

  if (targetUrl !== HOME_URL) {
    void wc.loadURL(targetUrl);
  }

  broadcastState();
  return tab;
}

function selectTab(tabId: string): void {
  if (!tabs.some((t) => t.id === tabId)) return;
  if (activeTabId !== tabId && bridgeStatus === 'CONNECTED') {
    bridgeStatus = 'PAUSED_FOR_HUMAN';
    humanPause = {
      reason: 'TAB_SWITCHED',
      message: 'Tab changed while AI was connected. Click Resume or STOP to protect privacy.'
    };
  }
  activeTabId = tabId;
  broadcastState();
}

function closeTab(tabId: string): void {
  const idx = tabs.findIndex((t) => t.id === tabId);
  if (idx < 0) return;

  const closing = tabs[idx];
  if (closing && !closing.isIncognito && /^https?:\/\//i.test(closing.url)) {
    closedTabsStack.push({ url: closing.url, title: closing.title || closing.url });
    if (closedTabsStack.length > 20) closedTabsStack.shift();
  }

  const view = tabViews.get(tabId);
  if (view && mainWindow) {
    mainWindow.contentView.removeChildView(view);
    view.webContents.close();
  }
  tabViews.delete(tabId);
  tabs.splice(idx, 1);

  if (tabs.length === 0) {
    createTab({ url: HOME_URL, isIncognito: false });
    return;
  }
  if (activeTabId === tabId) {
    activeTabId = tabs[Math.max(0, idx - 1)].id;
  }
  broadcastState();
}

function navigateActiveTab(input: string): void {
  const tab = tabs.find((t) => t.id === activeTabId);
  if (!tab) return;
  const resolved = resolveUserNavigation(input, config.searchEngineId);
  tab.url = resolved;
  if (resolved === HOME_URL) {
    tab.title = tab.isIncognito ? 'Private Tab' : 'New Tab';
    tab.isLoading = false;
    broadcastState();
    return;
  }
  tab.isLoading = true;
  const view = tabViews.get(tab.id);
  if (view) {
    void view.webContents.loadURL(resolved);
  }
  broadcastState();
}

function formatBridgeReachabilityError(err: unknown): string {
  const raw = err instanceof Error ? err.message : String(err || 'Bridge offline');
  const lower = raw.toLowerCase();
  if (lower.includes('enotfound') || lower.includes('eai_again') || lower.includes('fetch failed')) {
    return 'Bridge host is not deployed yet. Click "1-Click Deploy Bridge on GitHub" and enter your workers.dev URL.';
  }
  return raw;
}

function closeBridgeSocket(sendRevoke: boolean): void {
  if (reconnectTimer) {
    clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer);
    heartbeatTimer = null;
  }
  if (sendRevoke) {
    userStoppedBridge = true;
  }
  const sock = wsClient;
  wsClient = null;
  if (sock) {
    if (sendRevoke && sock.readyState === WebSocket.OPEN) {
      try {
        sock.send(JSON.stringify({ type: 'revoke' }));
      } catch {
        // ignore
      }
    }
    try {
      sock.close(1000, sendRevoke ? 'USER_STOP' : 'RECONNECT');
    } catch {
      // ignore
    }
  }
}

function scheduleBridgeReconnect(): void {
  if (userStoppedBridge || !activeBridgeOrigin) return;
  if (reconnectTimer) clearTimeout(reconnectTimer);
  const backoff = Math.min(15_000, 1000 * Math.pow(2, Math.min(reconnectAttempt, 4)));
  reconnectAttempt += 1;
  bridgeStatus = 'CONNECTING';
  liveActionMessage = 'Reconnecting to Live AI Bridge...';
  broadcastState();
  reconnectTimer = setTimeout(() => {
    if (!userStoppedBridge && activeBridgeOrigin) {
      openBridgeWebSocket(activeBridgeOrigin);
    }
  }, backoff);
}

async function syncConnectorsFromBridge(origin: string): Promise<void> {
  const res = await fetch(`${origin}/api/device/connectors/list`, {
    headers: {
      'X-Device-Id': config.deviceId,
      'X-Device-Secret': config.deviceSecret
    }
  });
  if (!res.ok) {
    throw new Error(`Bridge returned HTTP ${res.status}`);
  }
  const data = (await res.json()) as {
    dailyQuota?: { used?: number; limit?: number };
    connectors?: Partial<SavedConnector>[];
  };
  dailyQuotaUsed = Number(data.dailyQuota?.used || 0);
  dailyQuotaLimit = Number(data.dailyQuota?.limit || 600);
  if (Array.isArray(data.connectors)) {
    const existingById = new Map(config.connectors.map((c) => [c.id, c]));
    config.connectors = data.connectors
      .map((item) => {
        const prev = item.id ? existingById.get(item.id) : undefined;
        return hydrateConnector(origin, {
          ...prev,
          ...item,
          bearerToken: item.bearerToken || prev?.bearerToken || '',
          oauthClientSecret: item.oauthClientSecret || prev?.oauthClientSecret || ''
        });
      })
      .filter((item) => item.id && item.status.toUpperCase() === 'ACTIVE');
    if (config.defaultConnectorId && !config.connectors.some((c) => c.id === config.defaultConnectorId && (c.connectedAt || c.totalCalls > 0))) {
      config.defaultConnectorId = config.connectors.find((c) => c.connectedAt || c.totalCalls > 0)?.id || '';
    }
    saveConfig(config);
  }
}

function openBridgeWebSocket(origin: string): void {
  closeBridgeSocket(false);
  userStoppedBridge = false;
  activeBridgeOrigin = origin;
  const wsOrigin = origin.replace(/^https:\/\//i, 'wss://').replace(/^http:\/\//i, 'ws://');
  const wsUrl = `${wsOrigin}/ws/device?deviceId=${encodeURIComponent(config.deviceId)}&secret=${encodeURIComponent(config.deviceSecret)}`;
  const sock = new WebSocket(wsUrl);
  wsClient = sock;

  sock.on('open', () => {
    reconnectAttempt = 0;
    bridgeStatus = 'CONNECTED';
    bridgeReachable = true;
    liveActionMessage = 'Ready for AI commands';
    broadcastState();
    heartbeatTimer = setInterval(() => {
      if (sock.readyState === WebSocket.OPEN) {
        sock.send('ping');
      }
    }, 25_000);
  });

  sock.on('message', async (rawData: { toString(): string }) => {
    const text = rawData.toString();
    if (text === 'pong') return;
    let msg: Record<string, unknown>;
    try {
      msg = JSON.parse(text) as Record<string, unknown>;
    } catch {
      return;
    }

    if (msg.type === 'bridge_connected' || msg.type === 'session_ready') {
      bridgeStatus = 'CONNECTED';
      broadcastState();
      return;
    }

    if (msg.type === 'revoked') {
      userStoppedBridge = true;
      closeBridgeSocket(false);
      bridgeStatus = 'DISCONNECTED';
      liveActionMessage = 'Bridge session stopped.';
      broadcastState();
      return;
    }

    if (msg.type === 'tool_call') {
      const callId = String(msg.callId || msg.requestId || '');
      const toolName = String(msg.name || msg.tool || '');
      const args = (msg.arguments || msg.args || {}) as Record<string, unknown>;
      if (!callId || !toolName) return;
      const result = await executeToolOnActiveTab(toolName, args);
      if (sock.readyState === WebSocket.OPEN) {
        sock.send(
          JSON.stringify({
            type: 'tool_result',
            callId,
            ok: Boolean(result.ok),
            error: result.ok ? undefined : result.error,
            result
          })
        );
      }
      void syncConnectorsFromBridge(origin).then(broadcastState).catch(() => undefined);
    }
  });

  sock.on('error', (err: Error) => {
    bridgeTestMessage = formatBridgeReachabilityError(err);
    if (!userStoppedBridge) {
      scheduleBridgeReconnect();
    } else {
      bridgeStatus = 'ERROR';
      bridgeReachable = false;
      broadcastState();
    }
  });

  sock.on('close', () => {
    if (heartbeatTimer) {
      clearInterval(heartbeatTimer);
      heartbeatTimer = null;
    }
    if (!userStoppedBridge) {
      scheduleBridgeReconnect();
    } else if (bridgeStatus !== 'DISCONNECTED') {
      bridgeStatus = 'DISCONNECTED';
      broadcastState();
    }
  });
}

async function ensureDomBridgeOnActiveTab(): Promise<{ view: WebContentsView; tab: DesktopTab } | { error: string }> {
  const tab = tabs.find((t) => t.id === activeTabId);
  if (!tab) return { error: 'No active browser tab.' };
  if (tab.isIncognito) return { error: 'Privacy Guard: AI cannot access Incognito tabs.' };
  if (tab.url !== HOME_URL && isSensitiveUrl(tab.url)) {
    return { error: 'Privacy Guard: Banking/UPI/Aadhaar domains are blocked for AI.' };
  }
  const view = tabViews.get(tab.id);
  if (!view) return { error: 'Tab renderer unavailable.' };
  const code = loadDomBridgeScript();
  if (code) {
    await view.webContents.executeJavaScript(code);
  }
  return { view, tab };
}

async function pauseForHumanReview(reason: string, message: string, fieldId?: string): Promise<boolean> {
  bridgeStatus = 'PAUSED_FOR_HUMAN';
  humanPause = { reason, message, fieldId };
  broadcastState();
  const resumed = await new Promise<boolean>((resolve) => {
    pendingHumanResumeResolve = resolve;
  });
  pendingHumanResumeResolve = null;
  humanPause = null;
  if (resumed) {
    bridgeStatus = 'CONNECTED';
    broadcastState();
  }
  return resumed;
}

const LEGACY_TO_V14_TOOL: Record<string, string> = {
  browser_get_screen_state: 'navai_inspect_screen',
  browser_get_active_tab: 'navai_inspect_screen',
  browser_get_form_snapshot: 'navai_inspect_screen',
  browser_open_url: 'navai_open_url',
  browser_fill_page_batch: 'navai_fill_form_steps',
  browser_fill_fields: 'navai_fill_form_steps',
  browser_select_dropdown: 'navai_select_option',
  browser_click_element: 'navai_click_target',
  browser_execute_page_workflow: 'navai_execute_step_plan',
  browser_scroll_and_read: 'navai_scroll_page',
  browser_wait_for_page_load: 'navai_wait_for_condition',
  browser_request_human_permission: 'navai_request_human_step',
  browser_wait_for_human_step: 'navai_request_human_step'
};

function describeLiveAction(tool: string, args: Record<string, unknown>): string {
  switch (tool) {
    case 'navai_inspect_screen': return 'Inspecting page elements';
    case 'navai_read_viewport': return 'Reading visible screen text';
    case 'navai_read_full_page': return 'Reading full page content';
    case 'navai_extract_table': return 'Extracting table rows';
    case 'navai_extract_cards': return 'Scanning product and result cards';
    case 'navai_extract_links_and_media': return 'Collecting links and media';
    case 'navai_read_pdf_or_canvas': return 'Reading PDF and canvas labels';
    case 'navai_get_page_diff': return 'Checking page updates';
    case 'navai_scroll_page': return `Scrolling ${String(args.direction || 'down')}`;
    case 'navai_scroll_to_element': return 'Scrolling element into view';
    case 'navai_click_target': return `Clicking ${String(args.textMatch || args.label || 'target')}`;
    case 'navai_type_text': return 'Typing into field';
    case 'navai_fill_form_steps': return 'Filling form fields step-by-step';
    case 'navai_select_option': return `Selecting ${String(args.valueOrLabel || args.option || 'option')}`;
    case 'navai_set_date_or_slider': return 'Setting date or slider';
    case 'navai_press_key': return `Pressing ${String(args.key || 'key')}`;
    case 'navai_wait_for_condition': return 'Waiting for page update';
    case 'navai_control_media': return `Media: ${String(args.action || 'status')}`;
    case 'navai_find_in_page': return `Finding "${String(args.query || '')}"`;
    case 'navai_execute_step_plan': return 'Running multi-step page actions';
    default: return 'Working on active page';
  }
}

async function executeToolOnActiveTab(
  rawTool: string,
  args: Record<string, unknown>
): Promise<Record<string, unknown>> {
  const tool = LEGACY_TO_V14_TOOL[rawTool] || rawTool;

  if (tool === 'navai_get_bridge_health') {
    return {
      ok: true,
      version: '1.4.0',
      platform: 'desktop',
      toolsCount: 32,
      bridgeConnected: bridgeStatus === 'CONNECTED',
      bridgeStatus,
      keepScreenAwakeActive: powerBlockerId !== null,
      openTabsCount: tabs.filter((t) => !t.isIncognito).length
    };
  }

  if (tool === 'navai_request_human_step') {
    const reason = String(args.reason || 'USER_REVIEW');
    const message = String(args.message || 'Please complete this manual step and click Resume.');
    const resumed = await pauseForHumanReview(reason, message, args.navaiId ? String(args.navaiId) : args.fieldId ? String(args.fieldId) : undefined);
    if (!resumed) return { ok: false, error: 'Stopped by user during manual verification.' };
    return { ok: true, resumed: true };
  }

  if (tool === 'navai_open_url') {
    const url = String(args.url || '').trim();
    if (!/^https:\/\//i.test(url)) {
      return { ok: false, error: 'Only HTTPS URLs are allowed for AI navigation.' };
    }
    if (isSensitiveUrl(url)) {
      return { ok: false, error: 'Privacy Guard blocked navigation to sensitive domain.' };
    }
    liveActionMessage = `Opening ${new URL(url).hostname}`;
    broadcastState();
    navigateActiveTab(url);
    await new Promise((r) => setTimeout(r, Math.min(4000, Math.max(800, Number(args.waitTimeoutMs || 1500)))));
    const active = tabs.find((t) => t.id === activeTabId);
    return { ok: true, url: active?.url || url, title: active?.title || url };
  }

  if (tool === 'navai_browser_back_forward') {
    const dir = String(args.direction || 'back').toLowerCase();
    const view = tabViews.get(activeTabId);
    if (!view) return { ok: false, error: 'No active tab.' };
    if (dir === 'back' && view.webContents.navigationHistory.canGoBack()) {
      view.webContents.navigationHistory.goBack();
    } else if (dir === 'forward' && view.webContents.navigationHistory.canGoForward()) {
      view.webContents.navigationHistory.goForward();
    }
    return { ok: true, direction: dir };
  }

  if (tool === 'navai_reload_page') {
    const view = tabViews.get(activeTabId);
    if (!view) return { ok: false, error: 'No active tab.' };
    view.webContents.reload();
    return { ok: true, reloaded: true };
  }

  if (tool === 'navai_list_tabs') {
    return {
      ok: true,
      activeTabId,
      tabs: tabs.map((t) => ({ id: t.id, title: t.title, url: t.isIncognito ? '[private]' : t.url, isIncognito: t.isIncognito }))
    };
  }

  if (tool === 'navai_open_tab') {
    const targetUrl = typeof args.url === 'string' && /^https:\/\//i.test(args.url) ? args.url : HOME_URL;
    if (targetUrl !== HOME_URL && isSensitiveUrl(targetUrl)) {
      return { ok: false, error: 'Privacy Guard blocked sensitive domain.' };
    }
    const created = createTab({ url: targetUrl, isIncognito: false });
    return { ok: true, tabId: created.id, url: created.url };
  }

  if (tool === 'navai_switch_tab') {
    const target = tabs.find((t) => t.id === String(args.tabId || '') && !t.isIncognito);
    if (!target) return { ok: false, error: 'Target non-incognito tab not found.' };
    activeTabId = target.id;
    broadcastState();
    return { ok: true, activeTabId };
  }

  if (tool === 'navai_close_tab') {
    const idToClose = String(args.tabId || activeTabId);
    const target = tabs.find((t) => t.id === idToClose && !t.isIncognito);
    if (!target) return { ok: false, error: 'Tab not found.' };
    closeTab(target.id);
    return { ok: true, closedTabId: target.id, activeTabId };
  }

  if (tool === 'navai_close_duplicate_tabs') {
    const seenUrls = new Set<string>();
    const toClose: string[] = [];
    for (const t of tabs) {
      if (t.isIncognito || t.url === HOME_URL) continue;
      if (seenUrls.has(t.url)) toClose.push(t.id);
      else seenUrls.add(t.url);
    }
    for (const id of toClose) closeTab(id);
    return { ok: true, closedCount: toClose.length, remainingTabs: tabs.length };
  }

  if (tool === 'browser_navigate_controls') {
    const action = String(args.action || '').toLowerCase();
    if (action === 'list_tabs') return executeToolOnActiveTab('navai_list_tabs', {});
    if (action === 'new_tab') return executeToolOnActiveTab('navai_open_tab', args);
    if (action === 'switch_tab') return executeToolOnActiveTab('navai_switch_tab', args);
    if (action === 'back' || action === 'forward') return executeToolOnActiveTab('navai_browser_back_forward', { direction: action });
    if (action === 'reload') return executeToolOnActiveTab('navai_reload_page', {});
    return { ok: false, error: `Unsupported navigation action: ${action}` };
  }

  const ready = await ensureDomBridgeOnActiveTab();
  if ('error' in ready) {
    return { ok: false, error: ready.error };
  }
  const { view } = ready;

  liveActionMessage = describeLiveAction(tool, args);
  broadcastState();

  const rawResult = await view.webContents.executeJavaScript(
    `window.__NAVAI_DOM_BRIDGE__ && window.__NAVAI_DOM_BRIDGE__.invoke(${JSON.stringify(tool)}, ${JSON.stringify(args || {})})`
  );
  const res: Record<string, unknown> =
    typeof rawResult === 'string'
      ? (JSON.parse(rawResult) as Record<string, unknown>)
      : ((rawResult as Record<string, unknown>) || { ok: false, error: 'Empty bridge response' });

  if (res.requiresHumanPause) {
    const pauseObj = (res.pause as Record<string, unknown>) || {};
    const resumed = await pauseForHumanReview(
      String(pauseObj.reason || res.pauseReason || 'USER_REVIEW'),
      String(pauseObj.message || res.message || 'Please complete this manual step and click Resume AI.'),
      pauseObj.targetNavaiId ? String(pauseObj.targetNavaiId) : undefined
    );
    return { ...res, resumedByHuman: resumed };
  }
  return res;
}

function resolveWindowIconPath(): string | undefined {
  const candidates = [
    path.join(__dirname, 'assets', process.platform === 'win32' ? 'icon.ico' : 'icon.png'),
    path.join(__dirname, 'assets', 'icon.png'),
    path.resolve(__dirname, '..', 'assets', process.platform === 'win32' ? 'icon.ico' : 'icon.png'),
    path.resolve(__dirname, '..', 'assets', 'icon.png')
  ];
  return candidates.find((p) => fs.existsSync(p));
}

function loadMasterPromptMarkdown(): string {
  const candidates = [
    path.join(__dirname, 'assets', 'NavAI_Browser_Master_Prompt_and_Checklist.md'),
    path.resolve(__dirname, '..', 'assets', 'NavAI_Browser_Master_Prompt_and_Checklist.md'),
    path.resolve(__dirname, '..', '..', 'public', 'NavAI_Browser_Master_Prompt_and_Checklist.md')
  ];
  for (const file of candidates) {
    if (fs.existsSync(file)) return fs.readFileSync(file, 'utf8');
  }
  return '# NavAI Browser v1.4.0 Master Prompt (Zero-PII)\nUse distinct navai_* tools cleanly and always pause via navai_request_human_step before CAPTCHA, OTP, Password, File Upload, Payment, or Final Submit.';
}

function createWindow(): void {
  // Official Chrome-style window: completely remove native File/Edit/View/Window/Help menu bar
  Menu.setApplicationMenu(null);

  mainWindow = new BrowserWindow({
    width: 1440,
    height: 900,
    minWidth: 960,
    minHeight: 640,
    show: false,
    autoHideMenuBar: true,
    icon: resolveWindowIconPath(),
    title: 'NavAI Browser',
    backgroundColor: '#f8fafc',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.setMenuBarVisibility(false);
  mainWindow.once('ready-to-show', () => {
    mainWindow?.maximize();
    mainWindow?.show();
  });

  const rendererHtml = path.join(__dirname, 'renderer', 'index.html');
  void mainWindow.loadFile(rendererHtml);

  mainWindow.on('resize', syncViewBounds);
  mainWindow.on('closed', () => {
    closeBridgeSocket(true);
    if (powerBlockerId !== null && powerSaveBlocker?.isStarted(powerBlockerId)) {
      powerSaveBlocker.stop(powerBlockerId);
      powerBlockerId = null;
    }
    mainWindow = null;
  });

  // Attach Offline AdBlock to default & persist:navai-main sessions
  attachAdBlockToSession(session.defaultSession);
  if (session.fromPartition) {
    attachAdBlockToSession(session.fromPartition('persist:navai-main'));
  }

  // Live download tracking + native OS completion notification
  const attachDownloadHandler = (targetSession: any) => {
    if (!targetSession?.on) return;
    targetSession.on('will-download', (_event: unknown, item: any) => {
      const dlId = 'dl_' + crypto.randomBytes(4).toString('hex');
      const record: DownloadRecord = {
        id: dlId,
        fileName: String(item.getFilename?.() || 'download'),
        sourceUrl: String(item.getURL?.() || ''),
        savePath: String(item.getSavePath?.() || ''),
        receivedBytes: 0,
        totalBytes: Number(item.getTotalBytes?.() || 0),
        status: 'Downloading',
        createdAt: Date.now()
      };
      config.downloads = [record, ...config.downloads.slice(0, 49)];
      saveConfig(config);
      broadcastState();

      item.on('updated', () => {
        record.receivedBytes = Number(item.getReceivedBytes?.() || 0);
        record.totalBytes = Number(item.getTotalBytes?.() || 0);
        record.savePath = String(item.getSavePath?.() || record.savePath);
        broadcastState();
      });

      item.on('done', (_e: unknown, state: string) => {
        record.savePath = String(item.getSavePath?.() || record.savePath);
        record.status = state === 'completed' ? 'Completed' : 'Failed';
        saveConfig(config);
        broadcastState();

        if (state === 'completed' && Notification.isSupported()) {
          const notif = new Notification({
            title: 'NavAI Download Complete',
            body: `${record.fileName} saved to Downloads`
          });
          notif.on('click', () => {
            if (record.savePath) shell.showItemInFolder(record.savePath);
          });
          notif.show();
        }
      });
    });
  };
  attachDownloadHandler(session.defaultSession);
  if (session.fromPartition) {
    attachDownloadHandler(session.fromPartition('persist:navai-main'));
  }

  createTab({ url: HOME_URL, isIncognito: false });
}

function warmUpDesktopHosts(): void {
  try {
    const hosts = new Set<string>();
    const activeEngine = SEARCH_ENGINES[config.searchEngineId] || SEARCH_ENGINES.google;
    hosts.add(new URL(activeEngine.searchTemplate).hostname);
    for (const sd of (config.speedDial || []).slice(0, 6)) {
      try {
        hosts.add(new URL(sd.url).hostname);
      } catch {
        // ignore invalid shortcut host
      }
    }
    for (const host of hosts) {
      if (!host) continue;
      dns.lookup(host, () => undefined);
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 1600);
      void fetch(`https://${host}/`, { method: 'HEAD', signal: controller.signal })
        .catch(() => undefined)
        .finally(() => clearTimeout(timer));
    }
  } catch {
    // non-fatal preconnect warmup
  }
}

app.whenReady().then(() => {
  config = loadConfig();
  createWindow();
  warmUpDesktopHosts();

  ipcMain.handle('navai:get-state', () => serializeState());
  ipcMain.handle('navai:new-tab', (_e: unknown, opts: { url?: string; isIncognito?: boolean }) => createTab(opts || {}));
  ipcMain.handle('navai:select-tab', (_e: unknown, tabId: string) => selectTab(tabId));
  ipcMain.handle('navai:close-tab', (_e: unknown, tabId: string) => closeTab(tabId));
  ipcMain.handle('navai:navigate', (_e: unknown, input: string) => navigateActiveTab(input));
  ipcMain.handle('navai:go-back', () => {
    const view = tabViews.get(activeTabId);
    if (view?.webContents.navigationHistory.canGoBack()) {
      view.webContents.navigationHistory.goBack();
    } else {
      navigateActiveTab(HOME_URL);
    }
  });
  ipcMain.handle('navai:go-forward', () => {
    const view = tabViews.get(activeTabId);
    if (view?.webContents.navigationHistory.canGoForward()) {
      view.webContents.navigationHistory.goForward();
    }
  });
  ipcMain.handle('navai:reload', () => {
    const view = tabViews.get(activeTabId);
    if (view) view.webContents.reload();
  });
  ipcMain.handle('navai:go-home', () => navigateActiveTab(HOME_URL));
  ipcMain.handle('navai:set-search-engine', (_e: unknown, engineId: string) => {
    if (SEARCH_ENGINES[engineId]) {
      config.searchEngineId = engineId;
      saveConfig(config);
      broadcastState();
    }
  });
  ipcMain.handle('navai:set-overlay-mode', (_e: unknown, overlay: boolean) => {
    isOverlayOpen = Boolean(overlay);
    syncViewBounds();
  });

  // Bookmarks, History, Downloads, AdBlock, Find-in-Page
  ipcMain.handle('navai:toggle-bookmark', () => {
    const tab = tabs.find((t) => t.id === activeTabId);
    if (!tab || tab.url === HOME_URL) return { bookmarked: false };
    const exists = config.bookmarks.find((b) => b.url === tab.url);
    if (exists) {
      config.bookmarks = config.bookmarks.filter((b) => b.id !== exists.id);
      saveConfig(config);
      broadcastState();
      return { bookmarked: false };
    }
    config.bookmarks = [
      {
        id: 'bm_' + crypto.randomBytes(4).toString('hex'),
        title: tab.title || tab.url,
        url: tab.url,
        faviconUrl: tab.faviconUrl,
        createdAt: Date.now()
      },
      ...config.bookmarks
    ];
    saveConfig(config);
    broadcastState();
    return { bookmarked: true };
  });

  ipcMain.handle('navai:delete-bookmark', (_e: unknown, id: string) => {
    config.bookmarks = config.bookmarks.filter((b) => b.id !== id);
    saveConfig(config);
    broadcastState();
  });

  ipcMain.handle('navai:add-speed-dial', (_e: unknown, payload: { title?: string; url?: string }) => {
    const cleanTitle = String(payload?.title || '').trim();
    const resolvedUrl = resolveUserNavigation(String(payload?.url || ''), config.searchEngineId);
    if (!cleanTitle || resolvedUrl === HOME_URL) {
      return { ok: false, error: 'Title and valid URL are required.' };
    }
    const item: SpeedDialRecord = {
      id: 'sd_' + crypto.randomBytes(4).toString('hex'),
      title: cleanTitle.slice(0, 40),
      url: resolvedUrl,
      shortCode: cleanTitle.slice(0, 2).toUpperCase() || 'NA',
      accentBg: '#0E7490'
    };
    config.speedDial = [...config.speedDial, item];
    saveConfig(config);
    broadcastState();
    return { ok: true, item };
  });

  ipcMain.handle('navai:update-speed-dial', (_e: unknown, payload: { id?: string; title?: string; url?: string }) => {
    const cleanTitle = String(payload?.title || '').trim();
    const resolvedUrl = resolveUserNavigation(String(payload?.url || ''), config.searchEngineId);
    if (!payload?.id || !cleanTitle || resolvedUrl === HOME_URL) {
      return { ok: false, error: 'Title and valid URL are required.' };
    }
    config.speedDial = config.speedDial.map((item) =>
      item.id === payload.id
        ? {
            ...item,
            title: cleanTitle.slice(0, 40),
            url: resolvedUrl,
            shortCode: cleanTitle.slice(0, 2).toUpperCase() || item.shortCode,
            faviconUrl: item.url === resolvedUrl ? item.faviconUrl : undefined
          }
        : item
    );
    saveConfig(config);
    broadcastState();
    return { ok: true };
  });

  ipcMain.handle('navai:delete-speed-dial', (_e: unknown, id: string) => {
    config.speedDial = config.speedDial.filter((s) => s.id !== id);
    saveConfig(config);
    broadcastState();
    return { ok: true };
  });

  ipcMain.handle('navai:clear-history', () => {
    config.history = [];
    saveConfig(config);
    broadcastState();
  });

  ipcMain.handle('navai:update-settings', (_e: unknown, payload: Partial<Pick<StoredConfig, 'searchEngineId' | 'adBlockEnabled' | 'alwaysUseHttps' | 'stopAppRedirects' | 'saveHistoryEnabled' | 'keepScreenAwakeDuringAi' | 'keepScreenAwakeManual' | 'bridgeUrl'>>) => {
    if (payload.searchEngineId && SEARCH_ENGINES[payload.searchEngineId]) {
      config.searchEngineId = payload.searchEngineId;
    }
    if (typeof payload.adBlockEnabled === 'boolean') config.adBlockEnabled = payload.adBlockEnabled;
    if (typeof payload.alwaysUseHttps === 'boolean') config.alwaysUseHttps = payload.alwaysUseHttps;
    if (typeof payload.stopAppRedirects === 'boolean') config.stopAppRedirects = payload.stopAppRedirects;
    if (typeof payload.saveHistoryEnabled === 'boolean') config.saveHistoryEnabled = payload.saveHistoryEnabled;
    if (typeof payload.keepScreenAwakeDuringAi === 'boolean') config.keepScreenAwakeDuringAi = payload.keepScreenAwakeDuringAi;
    if (typeof payload.keepScreenAwakeManual === 'boolean') config.keepScreenAwakeManual = payload.keepScreenAwakeManual;
    if (typeof payload.bridgeUrl === 'string' && payload.bridgeUrl.trim()) {
      const normalized = normalizeBridgeHttpUrl(payload.bridgeUrl);
      if (isHostAllowedForBridge(normalized)) {
        config.bridgeUrl = normalized;
      }
    }
    saveConfig(config);
    broadcastState();
    return { ok: true };
  });

  ipcMain.handle('navai:set-zoom-delta', (_e: unknown, delta: number) => {
    const view = tabViews.get(activeTabId);
    if (!view) return { zoomPercent: 100 };
    const current = Number(view.webContents.getZoomFactor?.() || 1);
    const next = delta === 0 ? 1 : Math.min(2, Math.max(0.5, Math.round((current + delta) * 10) / 10));
    view.webContents.setZoomFactor?.(next);
    return { zoomPercent: Math.round(next * 100) };
  });

  ipcMain.handle('navai:copy-master-prompt', () => {
    const text = loadMasterPromptMarkdown();
    clipboard.writeText(text);
    return { ok: true, message: 'Zero-PII Master Prompt & 371-Task Checklist copied to clipboard.' };
  });

  ipcMain.handle('navai:download-master-prompt', async () => {
    const content = loadMasterPromptMarkdown();
    const saveOptions = {
      title: 'Save NavAI Browser Master Prompt & 371-Task Checklist',
      defaultPath: path.join(app.getPath('downloads'), 'NavAI_Browser_Master_Prompt_and_Checklist.md'),
      filters: [{ name: 'Markdown Document', extensions: ['md'] }]
    };
    const res = mainWindow
      ? await dialog.showSaveDialog(mainWindow, saveOptions)
      : await dialog.showSaveDialog(saveOptions);
    if (res.canceled || !res.filePath) return { ok: false, canceled: true };
    fs.writeFileSync(res.filePath, content, 'utf8');
    return { ok: true, filePath: res.filePath };
  });

  ipcMain.handle('navai:exit-app', () => {
    app.quit();
  });

  ipcMain.handle('navai:clear-browsing-data', async (_e: unknown, scope: 'history' | 'cookies' | 'cache' | 'all') => {
    const sessions = [
      session.defaultSession,
      session.fromPartition ? session.fromPartition('persist:navai-main') : null
    ].filter(Boolean);

    if (scope === 'history' || scope === 'all') {
      config.history = [];
      saveConfig(config);
    }
    for (const target of sessions) {
      if (!target) continue;
      try {
        if ((scope === 'cache' || scope === 'all') && typeof target.clearCache === 'function') {
          await target.clearCache();
        }
        if ((scope === 'cookies' || scope === 'all') && typeof target.clearStorageData === 'function') {
          await target.clearStorageData({
            storages: scope === 'cookies' ? ['cookies'] : ['cookies', 'localstorage', 'indexdb', 'serviceworkers', 'cachestorage']
          });
        }
      } catch {
        // continue cleaning remaining partitions
      }
    }
    broadcastState();
    return { ok: true, scope };
  });

  ipcMain.handle('navai:export-bookmarks', () => {
    const payload = JSON.stringify(
      {
        exportedAt: new Date().toISOString(),
        browser: 'NavAI Browser Desktop',
        bookmarks: config.bookmarks
      },
      null,
      2
    );
    clipboard.writeText(payload);
    return { ok: true, count: config.bookmarks.length, json: payload };
  });

  ipcMain.handle('navai:open-download', (_e: unknown, savePath: string) => {
    if (savePath && fs.existsSync(savePath)) {
      shell.showItemInFolder(savePath);
      return true;
    }
    return false;
  });

  ipcMain.handle('navai:toggle-adblock', () => {
    config.adBlockEnabled = !config.adBlockEnabled;
    saveConfig(config);
    broadcastState();
    return config.adBlockEnabled;
  });

  ipcMain.handle('navai:toggle-bookmarks-bar', () => {
    return { visible: toggleBookmarksBarVisibility() };
  });

  ipcMain.handle('navai:reopen-closed-tab', () => {
    return { ok: reopenLastClosedTab() };
  });

  ipcMain.handle('navai:switch-tab-delta', (_e: unknown, delta: number) => {
    switchTabByDelta(Number(delta) || 1);
  });

  ipcMain.handle('navai:switch-tab-index', (_e: unknown, indexOneBased: number) => {
    switchTabByIndex(Number(indexOneBased) || 1);
  });

  ipcMain.handle('navai:find-in-page', (_e: unknown, payload: { visible: boolean; query?: string; forward?: boolean }) => {
    findBarVisible = Boolean(payload.visible);
    syncViewBounds();
    const view = tabViews.get(activeTabId);
    if (!view) return;
    const q = (payload.query || '').trim();
    if (!findBarVisible || !q) {
      view.webContents.stopFindInPage('clearSelection');
    } else {
      view.webContents.findInPage(q, { forward: payload.forward !== false });
    }
  });

  // Bridge & Connectors
  ipcMain.handle('navai:test-connect-bridge', async (_e: unknown, customUrl?: string) => {
    const origin = normalizeBridgeHttpUrl(customUrl);
    if (!isHostAllowedForBridge(origin)) {
      bridgeStatus = 'ERROR';
      bridgeReachable = false;
      bridgeTestMessage = 'Only HTTPS URLs (or localhost for testing) are allowed.';
      broadcastState();
      return { ok: false, message: bridgeTestMessage };
    }
    config.bridgeUrl = origin;
    saveConfig(config);
    bridgeStatus = 'CONNECTING';
    bridgeTestMessage = 'Testing live Cloudflare Bridge reachability...';
    broadcastState();

    try {
      const pingRes = await fetch(`${origin}/api/device/ping`, {
        headers: {
          'X-Device-Id': config.deviceId,
          'X-Device-Secret': config.deviceSecret
        }
      });
      if (!pingRes.ok) {
        throw new Error(`Bridge returned HTTP ${pingRes.status}`);
      }
      await syncConnectorsFromBridge(origin);
      openBridgeWebSocket(origin);
      bridgeReachable = true;
      bridgeTestMessage = `Connected to Cloudflare Bridge (${origin})`;
      broadcastState();
      return { ok: true, message: bridgeTestMessage };
    } catch (err) {
      bridgeStatus = 'DISCONNECTED';
      bridgeReachable = false;
      bridgeTestMessage = formatBridgeReachabilityError(err);
      broadcastState();
      return { ok: false, message: bridgeTestMessage };
    }
  });

  ipcMain.handle('navai:generate-connector', async (_e: unknown, payload: { label: string; modelHint: string }) => {
    const origin = normalizeBridgeHttpUrl(config.bridgeUrl);
    try {
      const res = await fetch(`${origin}/api/device/connectors/create`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Device-Id': config.deviceId,
          'X-Device-Secret': config.deviceSecret
        },
        body: JSON.stringify({
          label: payload.label || 'Universal AI',
          modelHint: payload.modelHint || 'Universal AI'
        })
      });
      if (!res.ok) {
        throw new Error(`Bridge returned HTTP ${res.status}`);
      }
      const raw = (await res.json()) as Partial<SavedConnector>;
      const hydrated = hydrateConnector(origin, raw);
      config.connectors = [hydrated, ...config.connectors.filter((c) => c.id !== hydrated.id)];
      saveConfig(config);
      broadcastState();
      return { ok: true, connector: hydrated };
    } catch (err) {
      return { ok: false, error: formatBridgeReachabilityError(err) };
    }
  });

  ipcMain.handle('navai:rotate-connector', async (_e: unknown, connectorId: string) => {
    const origin = normalizeBridgeHttpUrl(config.bridgeUrl);
    try {
      const res = await fetch(`${origin}/api/device/connectors/${encodeURIComponent(connectorId)}/rotate`, {
        method: 'POST',
        headers: {
          'X-Device-Id': config.deviceId,
          'X-Device-Secret': config.deviceSecret
        }
      });
      if (!res.ok) throw new Error(`Bridge returned HTTP ${res.status}`);
      const data = (await res.json()) as { bearerToken: string; tokenPrefix: string; mcpUrlWithKey: string };
      config.connectors = config.connectors.map((c) =>
        c.id === connectorId
          ? { ...c, bearerToken: data.bearerToken, tokenPrefix: data.tokenPrefix, mcpUrlWithKey: data.mcpUrlWithKey }
          : c
      );
      saveConfig(config);
      broadcastState();
      return { ok: true };
    } catch (err) {
      return { ok: false, error: formatBridgeReachabilityError(err) };
    }
  });

  ipcMain.handle('navai:rename-connector', async (_e: unknown, payload: { connectorId: string; label: string }) => {
    const clean = String(payload.label || '').trim().slice(0, 60);
    if (!clean) return { ok: false, error: 'Label required' };
    const origin = normalizeBridgeHttpUrl(config.bridgeUrl);
    try {
      await fetch(`${origin}/api/device/connectors/${encodeURIComponent(payload.connectorId)}/rename`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          'X-Device-Id': config.deviceId,
          'X-Device-Secret': config.deviceSecret
        },
        body: JSON.stringify({ label: clean })
      });
    } catch {
      // keep local rename even if bridge offline
    }
    config.connectors = config.connectors.map((c) => (c.id === payload.connectorId ? { ...c, label: clean } : c));
    saveConfig(config);
    broadcastState();
    return { ok: true };
  });

  ipcMain.handle('navai:select-default-connector', (_e: unknown, connectorId: string) => {
    config.defaultConnectorId = connectorId;
    saveConfig(config);
    broadcastState();
  });

  ipcMain.handle('navai:terminate-connector', async (_e: unknown, connectorId: string) => {
    const origin = normalizeBridgeHttpUrl(config.bridgeUrl);
    try {
      await fetch(`${origin}/api/device/connectors/${encodeURIComponent(connectorId)}`, {
        method: 'DELETE',
        headers: {
          'X-Device-Id': config.deviceId,
          'X-Device-Secret': config.deviceSecret
        }
      });
    } catch {
      // Remove locally even if offline so terminated connector stays gone
    }
    config.connectors = config.connectors.filter((c) => c.id !== connectorId);
    if (config.defaultConnectorId === connectorId) {
      config.defaultConnectorId = config.connectors.find((c) => c.connectedAt || c.totalCalls > 0)?.id || '';
    }
    saveConfig(config);
    broadcastState();
    return { ok: true };
  });

  ipcMain.handle('navai:add-custom-api', (_e: unknown, payload: Record<string, unknown>) => {
    const name = String(payload.name || '').trim();
    const rawHost = String(payload.apiHost || '').trim();
    const rawToken = String(payload.token || '').trim();
    if (!name) return { ok: false, error: 'Name is required.' };
    if (!rawToken) return { ok: false, error: 'Token is required.' };
    const hostCheck = normalizeAndValidateHttpsHost(rawHost);
    if (!hostCheck.ok) return { ok: false, error: hostCheck.error };

    const authMethod = (payload.authMethod as CustomApiRecord['authMethod']) || 'Bearer Token';
    const profile: CustomApiRecord = {
      id: 'api_' + crypto.randomBytes(4).toString('hex'),
      name,
      description: String(payload.description || '').trim(),
      apiHost: hostCheck.host,
      authMethod,
      headerName: String(payload.headerName || 'Authorization').trim() || 'Authorization',
      obfuscatedToken: obfuscateToken(rawToken, config.deviceSecret),
      tokenPreview: maskTokenPreview(rawToken),
      useInMyChats: payload.useInMyChats !== false,
      createdAt: Date.now()
    };
    config.customApis = [profile, ...config.customApis];
    saveConfig(config);
    broadcastState();
    return { ok: true };
  });

  ipcMain.handle('navai:toggle-custom-api-chats', (_e: unknown, payload: { apiId: string; enabled: boolean }) => {
    config.customApis = config.customApis.map((a) =>
      a.id === payload.apiId ? { ...a, useInMyChats: Boolean(payload.enabled) } : a
    );
    saveConfig(config);
    broadcastState();
  });

  ipcMain.handle('navai:test-custom-api', async (_e: unknown, apiId: string) => {
    const api = config.customApis.find((a) => a.id === apiId);
    if (!api) return { ok: false, message: 'Custom API not found.' };
    try {
      const rawToken = deobfuscateToken(api.obfuscatedToken, config.deviceSecret);
      const cleanHost = api.apiHost.replace(/^\*\./, '');
      const headers: Record<string, string> = {};
      if (rawToken) {
        if (api.authMethod === 'Bearer Token') headers.Authorization = `Bearer ${rawToken}`;
        else if (api.authMethod === 'Basic Authentication Header') {
          headers.Authorization = rawToken.toLowerCase().startsWith('basic ') ? rawToken : `Basic ${rawToken}`;
        } else {
          headers[api.headerName || 'X-API-Key'] = rawToken;
        }
      }
      const start = Date.now();
      const resp = await fetch(`https://${cleanHost}/`, { method: 'HEAD', headers });
      const ms = Math.max(1, Date.now() - start);
      return { ok: true, message: `${api.name}: HTTPS reachable (HTTP ${resp.status} · ${ms}ms)` };
    } catch (err) {
      return { ok: false, message: `${api.name}: ${err instanceof Error ? err.message : 'Host unreachable'}` };
    }
  });

  ipcMain.handle('navai:delete-custom-api', (_e: unknown, apiId: string) => {
    config.customApis = config.customApis.filter((a) => a.id !== apiId);
    saveConfig(config);
    broadcastState();
  });

  ipcMain.handle('navai:copy-zero-mcp-prompt', async () => {
    const res = await executeToolOnActiveTab('browser_get_screen_state', {});
    if (!res.ok) return { ok: false, error: String(res.error || 'Open a webpage first.') };
    const prompt = [
      'You are helping fill a webpage form in NavAI Browser (Zero-PII Free Copy-Paste Mode).',
      'Return ONLY a JSON array of actions: [{"type":"fill","id":"n_1","value":"..."},{"type":"select","id":"n_2","option":"..."}].',
      'NEVER automate passwords, OTP, CAPTCHA, file uploads, payments, or final submit.',
      '',
      'PAGE SNAPSHOT:',
      JSON.stringify(res, null, 2)
    ].join('\n');
    clipboard.writeText(prompt);
    return { ok: true, message: 'Form Prompt copied! Paste into Sarvam AI, ChatGPT, Claude, or Grok.' };
  });

  ipcMain.handle('navai:run-zero-mcp-json', async (_e: unknown, rawJson: string) => {
    try {
      const cleaned = rawJson.trim().replace(/^```(?:json)?/i, '').replace(/```$/, '').trim();
      const parsed = JSON.parse(cleaned);
      const actions = Array.isArray(parsed) ? parsed : Array.isArray(parsed.actions) ? parsed.actions : null;
      if (!actions) return { ok: false, error: 'Paste a valid JSON array of actions.' };
      const res = await executeToolOnActiveTab('browser_execute_page_workflow', { actions });
      return { ok: Boolean(res.ok), message: res.ok ? 'AI action plan executed!' : String(res.error || 'Execution paused') };
    } catch {
      return { ok: false, error: 'Invalid JSON format from AI.' };
    }
  });

  ipcMain.handle('navai:emergency-stop', () => {
    if (pendingHumanResumeResolve) {
      pendingHumanResumeResolve(false);
    }
    closeBridgeSocket(true);
    bridgeStatus = 'DISCONNECTED';
    humanPause = null;
    liveActionMessage = 'Emergency STOP triggered. Live socket closed.';
    broadcastState();
  });

  ipcMain.handle('navai:resume-human-step', () => {
    if (pendingHumanResumeResolve) {
      pendingHumanResumeResolve(true);
    }
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
