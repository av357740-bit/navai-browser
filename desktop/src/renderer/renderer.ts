interface TabInfo {
  id: string;
  title: string;
  url: string;
  faviconUrl?: string;
  isIncognito: boolean;
  isLoading: boolean;
  canGoBack: boolean;
  canGoForward: boolean;
}

interface SpeedDialInfo {
  id: string;
  title: string;
  url: string;
  shortCode: string;
  accentBg: string;
  faviconUrl?: string;
}

interface BookmarkInfo {
  id: string;
  title: string;
  url: string;
  faviconUrl?: string;
  createdAt: number;
}

interface HistoryInfo {
  id: string;
  title: string;
  url: string;
  faviconUrl?: string;
  visitedAt: number;
}

interface DownloadInfo {
  id: string;
  fileName: string;
  sourceUrl: string;
  savePath: string;
  status: string;
}

interface ConnectorInfo {
  id: string;
  label: string;
  modelHint: string;
  bearerToken: string;
  tokenPrefix: string;
  oauthClientId: string;
  oauthClientSecret: string;
  mcpUrl: string;
  mcpUrlShort: string;
  mcpUrlWithKey: string;
  sarvamRestBaseUrl: string;
  openApiSpecUrl: string;
  connectedAt: number | null;
  lastUsedAt: number | null;
  totalCalls: number;
}

interface CustomApiInfo {
  id: string;
  name: string;
  description: string;
  apiHost: string;
  authMethod: string;
  headerName: string;
  tokenPreview: string;
  useInMyChats: boolean;
}

interface DesktopState {
  tabs: TabInfo[];
  activeTabId: string;
  searchEngineId: string;
  adBlockEnabled: boolean;
  alwaysUseHttps?: boolean;
  stopAppRedirects?: boolean;
  saveHistoryEnabled?: boolean;
  blockedAdsCount: number;
  bridgeUrl: string;
  bridgeStatus: string;
  bridgeReachable: boolean | null;
  bridgeTestMessage: string;
  liveActionMessage: string;
  humanPause: { reason: string; message: string } | null;
  defaultConnectorId: string;
  connectors: ConnectorInfo[];
  customApis: CustomApiInfo[];
  bookmarks: BookmarkInfo[];
  history: HistoryInfo[];
  downloads: DownloadInfo[];
  speedDial: SpeedDialInfo[];
}

interface NavAiBridgeApi {
  getState: () => Promise<DesktopState>;
  newTab: (opts?: { url?: string; isIncognito?: boolean }) => Promise<unknown>;
  selectTab: (tabId: string) => Promise<void>;
  closeTab: (tabId: string) => Promise<void>;
  navigate: (input: string) => Promise<void>;
  goBack: () => Promise<void>;
  goForward: () => Promise<void>;
  reload: () => Promise<void>;
  goHome: () => Promise<void>;
  setSearchEngine: (engineId: string) => Promise<void>;
  setOverlayMode: (isOverlayOpen: boolean) => Promise<void>;
  toggleBookmark: () => Promise<{ bookmarked: boolean }>;
  deleteBookmark: (id: string) => Promise<void>;
  addSpeedDial: (payload: { title: string; url: string }) => Promise<{ ok: boolean; error?: string }>;
  updateSpeedDial: (payload: { id: string; title: string; url: string }) => Promise<{ ok: boolean; error?: string }>;
  deleteSpeedDial: (id: string) => Promise<{ ok: boolean }>;
  clearHistory: () => Promise<void>;
  updateSettings: (payload: Record<string, unknown>) => Promise<{ ok: boolean }>;
  clearBrowsingData: (scope: 'history' | 'cookies' | 'cache' | 'all') => Promise<{ ok: boolean }>;
  exportBookmarks: () => Promise<{ ok: boolean; count: number; json: string }>;
  openDownload: (savePath: string) => Promise<boolean>;
  toggleAdBlock: () => Promise<boolean>;
  findInPage: (payload: { visible: boolean; query?: string; forward?: boolean }) => Promise<void>;
  testAndConnectBridge: (customUrl?: string) => Promise<{ ok: boolean; message: string }>;
  generateConnector: (label: string, modelHint: string) => Promise<{ ok: boolean; error?: string }>;
  rotateConnector: (connectorId: string) => Promise<{ ok: boolean; error?: string }>;
  renameConnector: (connectorId: string, label: string) => Promise<{ ok: boolean; error?: string }>;
  selectDefaultConnector: (connectorId: string) => Promise<void>;
  terminateConnector: (connectorId: string) => Promise<void>;
  addCustomApi: (payload: Record<string, unknown>) => Promise<{ ok: boolean; error?: string }>;
  toggleCustomApiChats: (apiId: string, enabled: boolean) => Promise<void>;
  testCustomApi: (apiId: string) => Promise<{ ok: boolean; message: string }>;
  deleteCustomApi: (apiId: string) => Promise<void>;
  copyZeroMcpPrompt: () => Promise<{ ok: boolean; message?: string; error?: string }>;
  runZeroMcpJson: (rawJson: string) => Promise<{ ok: boolean; message?: string; error?: string }>;
  emergencyStop: () => Promise<void>;
  resumeHumanStep: () => Promise<void>;
  onStateUpdate: (cb: (state: DesktopState) => void) => () => void;
}

const desktopApi = (window as unknown as { navaiDesktop: NavAiBridgeApi }).navaiDesktop;

const ENGINE_META: Array<{ id: string; name: string; svg: string }> = [
  {
    id: 'google',
    name: 'Google',
    svg: '<svg width="16" height="16" viewBox="0 0 24 24"><path fill="#4285F4" d="M22.5 12.23c0-.78-.07-1.53-.2-2.25H12v4.26h5.9a5.04 5.04 0 0 1-2.19 3.31v2.75h3.54c2.07-1.91 3.25-4.72 3.25-8.07z"/><path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.54-2.75c-.98.66-2.24 1.05-3.74 1.05-2.88 0-5.32-1.94-6.19-4.55H2.15v2.84A11 11 0 0 0 12 23z"/><path fill="#FBBC05" d="M5.81 14.09A6.6 6.6 0 0 1 5.46 12c0-.72.13-1.43.35-2.09V7.07H2.15a11 11 0 0 0 0 9.86l3.66-2.84z"/><path fill="#EA4335" d="M12 5.36c1.62 0 3.07.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.15 7.07l3.66 2.84c.87-2.61 3.31-4.55 6.19-4.55z"/></svg>'
  },
  {
    id: 'duckduckgo',
    name: 'DuckDuckGo',
    svg: '<svg width="16" height="16" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10.5" fill="#DE5833"/><circle cx="12" cy="12" r="6" fill="#FFFFFF"/><circle cx="10.5" cy="10.5" r="1.1" fill="#0F172A"/><path d="M12 12.5l5 1.2-5 1.6z" fill="#FACC15"/></svg>'
  },
  {
    id: 'brave',
    name: 'Brave',
    svg: '<svg width="16" height="16" viewBox="0 0 24 24"><path fill="#FB542B" d="M12 2L4 5.5v6.2c0 5.3 3.4 8.9 8 10.3 4.6-1.4 8-5 8-10.3V5.5L12 2z"/><path fill="#FFFFFF" d="M12 6.5l3.5 3-1.2 4.5L12 16l-2.3-2-1.2-4.5L12 6.5z"/></svg>'
  },
  {
    id: 'bing',
    name: 'Microsoft Bing',
    svg: '<svg width="16" height="16" viewBox="0 0 24 24"><path fill="#008373" d="M5 3v15.2l5 2.8 8-4.6v-4.2l-6.2-2.2 1.8 4.4-3.6 2V5.3L5 3z"/></svg>'
  },
  {
    id: 'ecosia',
    name: 'Ecosia',
    svg: '<svg width="16" height="16" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="#16A34A"/><path fill="#FFFFFF" d="M12 5.5c3.5 2.2 5 5.2 4 8.3-.7 2.2-2.7 3.7-4 4.2-1.3-.5-3.3-2-4-4.2-1-3.1.5-6.1 4-8.3z"/></svg>'
  },
  {
    id: 'yahoo',
    name: 'Yahoo',
    svg: '<svg width="16" height="16" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#6001D2"/><path fill="#FFFFFF" d="M7.2 7h2.4l2.4 4.8L14.4 7h2.4l-3.7 6.8V17h-2.2v-3.2L7.2 7z"/></svg>'
  },
  {
    id: 'yandex',
    name: 'Yandex',
    svg: '<svg width="16" height="16" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="#FC3F1D"/><path fill="#FFFFFF" d="M14.3 6v12h-2.1v-4.4L8.6 6h2.3l2.2 5 1.9-5h-.7z"/></svg>'
  }
];

const POPULAR_QUICK_PINS = [
  { title: 'Google', url: 'https://www.google.com' },
  { title: 'Wikipedia', url: 'https://en.wikipedia.org' },
  { title: 'RTPS Bihar', url: 'https://serviceonline.bihar.gov.in/' },
  { title: 'SSC Portal', url: 'https://ssc.gov.in/' },
  { title: 'DigiLocker', url: 'https://www.digilocker.gov.in/' },
  { title: 'Sarvam AI', url: 'https://www.sarvam.ai/' },
  { title: 'ChatGPT', url: 'https://chatgpt.com/' },
  { title: 'GitHub', url: 'https://github.com/' }
];

const BUILTIN_DESKTOP_SVGS: Record<string, string> = {
  'google.com': '<svg width="18" height="18" viewBox="0 0 24 24"><path fill="#4285F4" d="M22.5 12.23c0-.78-.07-1.53-.2-2.25H12v4.26h5.9a5.04 5.04 0 0 1-2.19 3.31v2.75h3.54c2.07-1.91 3.25-4.72 3.25-8.07z"/><path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.54-2.75c-.98.66-2.24 1.05-3.74 1.05-2.88 0-5.32-1.94-6.19-4.55H2.15v2.84A11 11 0 0 0 12 23z"/><path fill="#FBBC05" d="M5.81 14.09A6.6 6.6 0 0 1 5.46 12c0-.72.13-1.43.35-2.09V7.07H2.15a11 11 0 0 0 0 9.86l3.66-2.84z"/><path fill="#EA4335" d="M12 5.36c1.62 0 3.07.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.15 7.07l3.66 2.84c.87-2.61 3.31-4.55 6.19-4.55z"/></svg>',
  'duckduckgo.com': '<svg width="18" height="18" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10.5" fill="#DE5833"/><circle cx="12" cy="12" r="6" fill="#FFFFFF"/><circle cx="10.5" cy="10.5" r="1.1" fill="#0F172A"/><path d="M12 12.5l5 1.2-5 1.6z" fill="#FACC15"/></svg>',
  'en.wikipedia.org': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#3366CC"/><path fill="#FFFFFF" d="M6.2 7.5h2.1l2.1 5.8 1.6-4.2 1.6 4.2 2.1-5.8h2.1l-3.3 9h-1.8l-1.5-3.8-1.5 3.8H9.5l-3.3-9z"/></svg>',
  'wikipedia.org': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#3366CC"/><path fill="#FFFFFF" d="M6.2 7.5h2.1l2.1 5.8 1.6-4.2 1.6 4.2 2.1-5.8h2.1l-3.3 9h-1.8l-1.5-3.8-1.5 3.8H9.5l-3.3-9z"/></svg>',
  'serviceonline.bihar.gov.in': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#0F766E"/><path fill="#FFFFFF" d="M7 7h10v2.5H7zm0 4h10v2H7zm0 4h6v2H7z"/><circle cx="16.5" cy="16.5" r="2.2" fill="#34D399"/></svg>',
  'ssc.gov.in': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#1D4ED8"/><path fill="#FFFFFF" d="M12 5l6 3v4.2c0 3.7-2.5 6.4-6 7.3-3.5-.9-6-3.6-6-7.3V8l6-3z"/></svg>',
  'irctc.co.in': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#B45309"/><path fill="#FFFFFF" d="M7 6.5h10a2 2 0 0 1 2 2v5.5a2 2 0 0 1-2 2h-1.4l1.4 2h-2l-1.3-2h-3.4L9 18H7l1.4-2H7a2 2 0 0 1-2-2V8.5a2 2 0 0 1 2-2zm1.5 2.2v3.3h7V8.7h-7z"/></svg>',
  'scholarships.gov.in': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#047857"/><path fill="#FFFFFF" d="M12 5.5L4.5 9.2 12 13l7.5-3.8L12 5.5zm-5 5.4v3.4c0 1.8 2.2 3.2 5 3.2s5-1.4 5-3.2v-3.4l-5 2.5-5-2.5z"/></svg>',
  'digilocker.gov.in': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="5" fill="#4338CA"/><path fill="#FFFFFF" d="M7.5 11.2a3.5 3.5 0 0 1 6.7-1.2 2.8 2.8 0 0 1 2.8 2.8A2.7 2.7 0 0 1 14.3 15.5H8a2.5 2.5 0 0 1-.5-4.3z"/></svg>',
  'sarvam.ai': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="6" fill="#0284C7"/><path fill="#FFFFFF" d="M12 5.5l1.9 4.6 4.6 1.9-4.6 1.9L12 18.5l-1.9-4.6-4.6-1.9 4.6-1.9z"/></svg>',
  'chatgpt.com': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="6" fill="#0F766E"/><circle cx="12" cy="12" r="5" fill="none" stroke="#FFFFFF" stroke-width="2"/></svg>',
  'grok.com': '<svg width="18" height="18" viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" rx="6" fill="#0F172A"/><path stroke="#FFFFFF" stroke-width="2.2" stroke-linecap="round" d="M7 17L17 7M9 7h8v8" fill="none"/></svg>',
  'github.com': '<svg width="18" height="18" viewBox="0 0 24 24"><circle cx="12" cy="12" r="10" fill="#0F172A"/><path fill="#FFFFFF" d="M12 6.5a5.5 5.5 0 0 0-1.74 10.72c.28.05.38-.12.38-.27v-1.05c-1.54.34-1.86-.65-1.86-.65-.25-.64-.62-.81-.62-.81-.5-.34.04-.34.04-.34.56.04.85.57.85.57.5.85 1.3.6 1.62.46.05-.36.2-.6.35-.74-1.23-.14-2.52-.61-2.52-2.73 0-.6.22-1.1.57-1.48-.06-.14-.25-.71.05-1.48 0 0 .47-.15 1.53.57a5.3 5.3 0 0 1 2.78 0c1.06-.72 1.53-.57 1.53-.57.3.77.11 1.34.05 1.48.36.38.57.88.57 1.48 0 2.13-1.3 2.59-2.53 2.73.2.17.38.5.38 1.02v1.51c0 .15.1.32.38.27A5.5 5.5 0 0 0 12 6.5z"/></svg>'
};

let latestState: DesktopState | null = null;
let selectedPreset = 'Sarvam AI';
let quickAiOpen = false;
let automationOpen = false;
let settingsModalOpen = false;
let customApiModalOpen = false;
let speedDialModalOpen = false;
let editingSpeedDialId: string | null = null;
let libraryOpen = false;
let libraryTab: 'bookmarks' | 'history' | 'downloads' = 'bookmarks';
let engineDropdownOpen = false;
let expandedConnectorId = '';
let revealedConnectorIds = new Set<string>();

function byId<T extends HTMLElement>(id: string): T {
  return document.getElementById(id) as T;
}

function el(tag: string, className?: string, text?: string): HTMLElement {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function extractDomainHost(rawUrl: string): string {
  try {
    const withScheme = /^https?:\/\//i.test(rawUrl) ? rawUrl : `https://${rawUrl}`;
    return new URL(withScheme).hostname.replace(/^www\./, '').toLowerCase();
  } catch {
    return '';
  }
}

function createFaviconBadge(
  url: string,
  title: string,
  sizePx = 28,
  explicitFaviconUrl?: string,
  shortCode?: string,
  accentBg = '#0E7490'
): HTMLElement {
  const wrap = document.createElement('span');
  wrap.className = 'site-favicon-wrap';
  wrap.style.width = `${sizePx}px`;
  wrap.style.height = `${sizePx}px`;

  const host = extractDomainHost(url);
  if (!explicitFaviconUrl && host && BUILTIN_DESKTOP_SVGS[host]) {
    wrap.innerHTML = BUILTIN_DESKTOP_SVGS[host];
    return wrap;
  }

  const candidates = [
    explicitFaviconUrl || '',
    host ? `https://www.google.com/s2/favicons?domain=${encodeURIComponent(host)}&sz=64` : '',
    host ? `https://${host}/favicon.ico` : '',
    host ? `https://icons.duckduckgo.com/ip3/${encodeURIComponent(host)}.ico` : ''
  ].filter(Boolean);

  const showMonogram = () => {
    wrap.textContent = '';
    wrap.style.backgroundColor = accentBg;
    wrap.style.color = '#ffffff';
    wrap.style.borderColor = 'transparent';
    wrap.textContent = (shortCode || title.replace(/[^a-zA-Z0-9]/g, '').slice(0, 2) || 'NA').toUpperCase();
  };

  if (candidates.length === 0) {
    showMonogram();
    return wrap;
  }

  let candidateIdx = 0;
  const img = document.createElement('img');
  img.alt = '';
  img.width = Math.max(12, Math.round(sizePx * 0.64));
  img.height = Math.max(12, Math.round(sizePx * 0.64));
  img.src = candidates[0];

  const advance = () => {
    candidateIdx += 1;
    if (candidateIdx < candidates.length) {
      img.src = candidates[candidateIdx];
    } else {
      showMonogram();
    }
  };

  img.onerror = advance;
  img.onload = () => {
    if (img.naturalWidth <= 1 || img.naturalHeight <= 1) {
      advance();
    }
  };
  wrap.appendChild(img);
  return wrap;
}

function syncOverlayState(): void {
  const anyOverlay =
    quickAiOpen || automationOpen || settingsModalOpen || customApiModalOpen || speedDialModalOpen || libraryOpen || engineDropdownOpen;
  byId('quick-ai-modal').classList.toggle('hidden', !quickAiOpen);
  byId('automation-overlay').classList.toggle('hidden', !automationOpen);
  byId('settings-modal').classList.toggle('hidden', !settingsModalOpen);
  byId('custom-api-modal').classList.toggle('hidden', !customApiModalOpen);
  byId('speed-dial-modal').classList.toggle('hidden', !speedDialModalOpen);
  byId('library-modal').classList.toggle('hidden', !libraryOpen);
  byId('engine-dropdown').classList.toggle('hidden', !engineDropdownOpen);
  void desktopApi.setOverlayMode(anyOverlay);
}

function buildConnectorCard(c: ConnectorInfo, isLive: boolean, defaultConnectorId: string): HTMLElement {
  const card = el('div', 'connector-card');
  const top = el('div', 'card-row-top');
  const info = el('div', 'card-info');
  const title = el('strong', '', c.label);
  const meta = el('div', 'mono', isLive ? `${c.modelHint} · ${c.totalCalls} calls` : `${c.modelHint} · Awaiting Handshake`);
  info.append(title, meta);

  const actions = el('div', 'row-actions');
  if (isLive) {
    const isDefault = c.id === defaultConnectorId;
    const defBtn = el('button', isDefault ? 'primary-btn verified' : 'secondary-btn', isDefault ? 'Default' : 'Set Default');
    defBtn.onclick = () => void desktopApi.selectDefaultConnector(c.id);
    actions.appendChild(defBtn);
  }

  const credBtn = el('button', 'secondary-btn', expandedConnectorId === c.id ? 'Hide 7 Keys' : '7 Keys');
  credBtn.onclick = () => {
    expandedConnectorId = expandedConnectorId === c.id ? '' : c.id;
    if (latestState) renderState(latestState);
  };

  const renameBtn = el('button', 'secondary-btn', 'Rename');
  renameBtn.onclick = () => {
    const next = window.prompt('Rename AI Connector:', c.label);
    if (next && next.trim()) void desktopApi.renameConnector(c.id, next.trim());
  };

  const termBtn = el('button', 'danger-btn', 'Terminate');
  termBtn.onclick = () => void desktopApi.terminateConnector(c.id);

  actions.append(credBtn, renameBtn, termBtn);
  top.append(info, actions);
  card.appendChild(top);

  if (expandedConnectorId === c.id) {
    const reveal = revealedConnectorIds.has(c.id);
    const credBox = el('div', 'cred-box');
    const toolbar = el('div', 'row-actions');
    const revBtn = el('button', 'secondary-btn', reveal ? 'Hide Secrets' : 'Reveal Secrets');
    revBtn.onclick = () => {
      if (reveal) revealedConnectorIds.delete(c.id);
      else revealedConnectorIds.add(c.id);
      if (latestState) renderState(latestState);
    };
    const rotBtn = el('button', 'secondary-btn', 'Rotate Token');
    rotBtn.onclick = async () => {
      const r = await desktopApi.rotateConnector(c.id);
      byId('connector-feedback').textContent = r.ok ? 'Token rotated! Old tokens revoked (401).' : (r.error || 'Rotate failed');
    };
    toolbar.append(revBtn, rotBtn);
    credBox.appendChild(toolbar);

    const fields: Array<[string, string, boolean]> = [
      ['1. Connector Name', c.label, false],
      ['2. Remote MCP URL', c.mcpUrl, false],
      ['3. Direct MCP Link (?key=)', c.mcpUrlWithKey, true],
      ['4. Bearer Token', c.bearerToken || c.tokenPrefix, true],
      ['5. OAuth Client ID', c.oauthClientId, false],
      ['6. OAuth Client Secret', c.oauthClientSecret || '(saved on creation)', true],
      ['7. Sarvam REST + OpenAPI', `${c.sarvamRestBaseUrl} | ${c.openApiSpecUrl}`, false]
    ];
    for (const [label, value, isSecret] of fields) {
      const fRow = el('div', 'cred-row');
      const left = el('div', 'cred-left');
      left.append(
        el('div', 'cred-label', label),
        el('div', 'mono cred-val', isSecret && !reveal ? '••••••••••••••••' : value)
      );
      const cp = el('button', 'secondary-btn', 'Copy');
      cp.onclick = () => {
        void navigator.clipboard?.writeText(value);
        byId('connector-feedback').textContent = `${label} copied!`;
      };
      fRow.append(left, cp);
      credBox.appendChild(fRow);
    }
    card.appendChild(credBox);
  }
  return card;
}

function renderLibrary(state: DesktopState): void {
  const container = byId('library-content');
  container.textContent = '';

  if (libraryTab === 'bookmarks') {
    if (state.bookmarks.length === 0) {
      container.appendChild(el('p', 'panel-sub', 'No bookmarks yet. Click the Star button in the address bar.'));
      return;
    }
    const toolbar = el('div', 'row-actions');
    const exportBtn = el('button', 'secondary-btn', 'Export Bookmarks JSON');
    const feedback = el('span', 'mono', '');
    exportBtn.onclick = async () => {
      const res = await desktopApi.exportBookmarks();
      if (res.ok) {
        feedback.textContent = `Copied ${res.count} bookmarks JSON to clipboard`;
        const blob = new Blob([res.json], { type: 'application/json' });
        const blobUrl = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = blobUrl;
        link.download = 'navai-bookmarks.json';
        link.click();
        URL.revokeObjectURL(blobUrl);
      }
    };
    toolbar.append(exportBtn, feedback);
    container.appendChild(toolbar);

    for (const bm of state.bookmarks) {
      const row = el('div', 'card-row');
      const left = el('div', 'row-actions');
      left.appendChild(createFaviconBadge(bm.url, bm.title, 26, bm.faviconUrl));
      const info = el('div', 'card-info');
      info.append(el('strong', '', bm.title), el('div', 'mono', bm.url));
      left.appendChild(info);
      const acts = el('div', 'row-actions');
      const openBtn = el('button', 'secondary-btn', 'Open');
      openBtn.onclick = () => {
        libraryOpen = false;
        syncOverlayState();
        void desktopApi.navigate(bm.url);
      };
      const delBtn = el('button', 'danger-btn', 'Delete');
      delBtn.onclick = () => void desktopApi.deleteBookmark(bm.id);
      acts.append(openBtn, delBtn);
      row.append(left, acts);
      container.appendChild(row);
    }
    return;
  }

  if (libraryTab === 'history') {
    if (state.history.length > 0) {
      const clearBtn = el('button', 'danger-btn', 'Clear All History');
      clearBtn.onclick = () => void desktopApi.clearHistory();
      container.appendChild(clearBtn);
    }
    if (state.history.length === 0) {
      container.appendChild(el('p', 'panel-sub', 'Browsing history is empty.'));
      return;
    }
    for (const h of state.history) {
      const row = el('div', 'card-row');
      const left = el('div', 'row-actions');
      left.appendChild(createFaviconBadge(h.url, h.title, 24, h.faviconUrl));
      const info = el('div', 'card-info');
      info.append(el('strong', '', h.title), el('div', 'mono', h.url));
      left.appendChild(info);
      const openBtn = el('button', 'secondary-btn', 'Open');
      openBtn.onclick = () => {
        libraryOpen = false;
        syncOverlayState();
        void desktopApi.navigate(h.url);
      };
      row.append(left, openBtn);
      container.appendChild(row);
    }
    return;
  }

  if (state.downloads.length === 0) {
    container.appendChild(el('p', 'panel-sub', 'No downloads yet.'));
    return;
  }
  for (const dl of state.downloads) {
    const row = el('div', 'card-row');
    const info = el('div', 'card-info');
    info.append(el('strong', '', dl.fileName), el('div', 'mono', `${dl.status} · ${dl.sourceUrl}`));
    const showBtn = el('button', 'secondary-btn', 'Show Folder');
    showBtn.onclick = () => void desktopApi.openDownload(dl.savePath);
    row.append(info, showBtn);
    container.appendChild(row);
  }
}

function renderState(state: DesktopState): void {
  latestState = state;
  const tabList = byId('tab-list');
  tabList.textContent = '';
  for (const tab of state.tabs) {
    const item = document.createElement('button');
    item.className = `tab-item${tab.id === state.activeTabId ? ' active' : ''}${tab.isIncognito ? ' incognito' : ''}`;
    if (tab.url && tab.url !== 'navai://home') {
      item.appendChild(createFaviconBadge(tab.url, tab.title, 16, tab.faviconUrl));
    }
    const span = el('span', 'tab-title', (tab.isIncognito ? 'Private · ' : '') + (tab.title || tab.url));
    item.appendChild(span);

    const closeBtn = el('span', 'tab-close', '×');
    closeBtn.onclick = (e) => {
      e.stopPropagation();
      void desktopApi.closeTab(tab.id);
    };
    item.appendChild(closeBtn);
    item.onclick = () => void desktopApi.selectTab(tab.id);
    tabList.appendChild(item);
  }

  const activeTab = state.tabs.find((t) => t.id === state.activeTabId);
  (byId<HTMLButtonElement>('btn-back')).disabled = !activeTab || (!activeTab.canGoBack && activeTab.url === 'navai://home');
  (byId<HTMLButtonElement>('btn-forward')).disabled = !activeTab || !activeTab.canGoForward;

  const isBookmarked = Boolean(activeTab && state.bookmarks.some((b) => b.url === activeTab.url));
  const bmBtn = byId('btn-bookmark');
  bmBtn.textContent = isBookmarked ? '★' : '☆';
  bmBtn.classList.toggle('bookmarked', isBookmarked);

  const adBtn = byId('btn-adblock');
  adBtn.textContent = state.adBlockEnabled ? `Shield: ${state.blockedAdsCount}` : 'Shield: OFF';

  const omnibox = byId<HTMLInputElement>('omnibox-input');
  if (document.activeElement !== omnibox && activeTab) {
    omnibox.value = activeTab.url === 'navai://home' ? '' : activeTab.url;
  }

  byId('home-view').classList.toggle('hidden', !activeTab || activeTab.url !== 'navai://home');

  const sdGrid = byId('quick-links-grid');
  sdGrid.textContent = '';
  for (const item of state.speedDial || []) {
    const wrap = el('div', 'quick-tile-wrap');
    const tile = document.createElement('button');
    tile.className = 'quick-tile';
    tile.appendChild(
      createFaviconBadge(item.url, item.title, 34, item.faviconUrl, item.shortCode, item.accentBg)
    );
    const meta = el('div', 'quick-tile-meta');
    meta.append(
      el('div', 'quick-tile-title', item.title),
      el('div', 'quick-tile-host', extractDomainHost(item.url) || item.url)
    );
    tile.appendChild(meta);
    tile.onclick = () => void desktopApi.navigate(item.url);

    const editBtn = el('button', 'quick-tile-edit', '✎');
    editBtn.title = `Edit ${item.title}`;
    editBtn.onclick = (e) => {
      e.stopPropagation();
      editingSpeedDialId = item.id;
      byId('speed-dial-modal-title').textContent = 'Edit Speed Dial Bookmark';
      byId<HTMLInputElement>('sd-title-input').value = item.title;
      byId<HTMLInputElement>('sd-url-input').value = item.url;
      byId('sd-error').classList.add('hidden');
      speedDialModalOpen = true;
      syncOverlayState();
    };

    const del = el('button', 'quick-tile-del', '×');
    del.title = `Remove ${item.title}`;
    del.onclick = (e) => {
      e.stopPropagation();
      void desktopApi.deleteSpeedDial(item.id);
    };
    wrap.append(tile, editBtn, del);
    sdGrid.appendChild(wrap);
  }
  const addTile = document.createElement('button');
  addTile.className = 'quick-tile quick-tile-add';
  addTile.append(el('span', 'quick-add-plus', '+'), el('span', '', 'Add Site'));
  addTile.onclick = () => {
    editingSpeedDialId = null;
    byId('speed-dial-modal-title').textContent = 'Add Speed Dial Bookmark';
    byId<HTMLInputElement>('sd-title-input').value = '';
    byId<HTMLInputElement>('sd-url-input').value = 'https://';
    byId('sd-error').classList.add('hidden');
    speedDialModalOpen = true;
    syncOverlayState();
  };
  sdGrid.appendChild(addTile);

  const engine = ENGINE_META.find((e) => e.id === state.searchEngineId) || ENGINE_META[0];
  byId('active-engine-svg').innerHTML = engine.svg;
  byId('home-engine-svg').innerHTML = engine.svg;

  const dropdown = byId('engine-dropdown');
  dropdown.textContent = '';
  for (const item of ENGINE_META) {
    const btn = document.createElement('button');
    btn.className = `engine-option${item.id === state.searchEngineId ? ' active' : ''}`;
    const iconWrap = document.createElement('span');
    iconWrap.innerHTML = item.svg;
    btn.append(iconWrap, el('span', '', item.name));
    btn.onclick = () => {
      engineDropdownOpen = false;
      syncOverlayState();
      void desktopApi.setSearchEngine(item.id);
    };
    dropdown.appendChild(btn);
  }

  const showLive =
    state.bridgeStatus === 'CONNECTED' ||
    state.bridgeStatus === 'CONNECTING' ||
    state.bridgeStatus === 'PAUSED_FOR_HUMAN' ||
    Boolean(state.humanPause);
  byId('ai-live-banner').classList.toggle('hidden', !showLive);
  byId('ai-live-text').textContent = state.humanPause?.message || state.liveActionMessage || state.bridgeStatus;
  byId('btn-resume-human').classList.toggle('hidden', !state.humanPause);

  const bridgeInput = byId<HTMLInputElement>('bridge-url-input');
  if (document.activeElement !== bridgeInput) {
    bridgeInput.value = state.bridgeUrl;
  }
  const connectBtn = byId('btn-test-connect');
  connectBtn.classList.toggle('verified', state.bridgeStatus === 'CONNECTED' || Boolean(state.bridgeReachable));
  connectBtn.textContent = state.bridgeReachable ? 'Connected & Live' : 'Connect & Test Bridge';
  byId('bridge-test-feedback').textContent = state.bridgeTestMessage || 'Offline — Click Connect & Test Bridge when your Cloudflare Bridge is ready.';

  const liveConnectors = state.connectors.filter((c) => Boolean(c.connectedAt) || c.totalCalls > 0);
  const awaitingConnectors = state.connectors.filter((c) => !c.connectedAt && c.totalCalls === 0);

  byId('connected-count').textContent = `${liveConnectors.length} live`;
  const connectedList = byId('connected-list');
  connectedList.textContent = '';
  if (liveConnectors.length === 0) {
    connectedList.appendChild(el('p', 'panel-sub', 'No AI model connected yet.'));
  } else {
    for (const c of liveConnectors) {
      connectedList.appendChild(buildConnectorCard(c, true, state.defaultConnectorId));
    }
  }

  const awaitingList = byId('awaiting-list');
  awaitingList.textContent = '';
  if (awaitingConnectors.length === 0) {
    awaitingList.appendChild(el('p', 'panel-sub', 'None awaiting handshake.'));
  } else {
    for (const c of awaitingConnectors) {
      awaitingList.appendChild(buildConnectorCard(c, false, state.defaultConnectorId));
    }
  }

  // Populate Quick AI Models radio switcher inside Sparkles popup
  const quickModels = byId('quick-ai-models');
  quickModels.textContent = '';
  for (const c of liveConnectors) {
    const label = el('label', 'card-row');
    const left = el('div', 'row-actions');
    const radio = document.createElement('input');
    radio.type = 'radio';
    radio.name = 'quick-default-ai';
    radio.checked = c.id === state.defaultConnectorId || (!state.defaultConnectorId && liveConnectors[0]?.id === c.id);
    radio.onchange = () => void desktopApi.selectDefaultConnector(c.id);
    left.append(radio, el('strong', '', c.label));
    label.append(left, el('span', 'mono', c.modelHint));
    quickModels.appendChild(label);
  }

  const customApiList = byId('custom-api-list');
  customApiList.textContent = '';
  if (state.customApis.length === 0) {
    customApiList.appendChild(el('p', 'panel-sub', 'No custom APIs saved locally.'));
  } else {
    for (const api of state.customApis) {
      const row = el('div', 'card-row');
      const info = el('div', 'card-info');
      info.append(
        el('strong', '', api.name),
        el('div', 'mono', `${api.apiHost} · ${api.authMethod} · ${api.tokenPreview}`)
      );
      const actions = el('div', 'row-actions');
      const testBtn = el('button', 'secondary-btn', 'Test');
      testBtn.onclick = async () => {
        byId('custom-api-feedback').textContent = `Testing ${api.apiHost}...`;
        const res = await desktopApi.testCustomApi(api.id);
        byId('custom-api-feedback').textContent = res.message;
      };
      const chatsBtn = el('button', api.useInMyChats ? 'primary-btn verified' : 'secondary-btn', api.useInMyChats ? 'In Chats' : 'Off');
      chatsBtn.onclick = () => void desktopApi.toggleCustomApiChats(api.id, !api.useInMyChats);
      const delBtn = el('button', 'danger-btn', 'Delete');
      delBtn.onclick = () => void desktopApi.deleteCustomApi(api.id);
      actions.append(testBtn, chatsBtn, delBtn);
      row.append(info, actions);
      customApiList.appendChild(row);
    }
  }

  byId('quick-ai-status-line').textContent = `Bridge: ${state.bridgeStatus} · Live Connected AIs: ${liveConnectors.length}`;
  byId('btn-quick-stop').classList.toggle('hidden', state.bridgeStatus === 'DISCONNECTED');

  byId<HTMLSelectElement>('settings-search-engine').value = state.searchEngineId;
  byId<HTMLInputElement>('settings-always-https').checked = state.alwaysUseHttps !== false;
  byId<HTMLInputElement>('settings-stop-redirects').checked = state.stopAppRedirects !== false;
  byId<HTMLInputElement>('settings-adblock').checked = state.adBlockEnabled !== false;
  byId<HTMLInputElement>('settings-save-history').checked = state.saveHistoryEnabled !== false;
  const settingsBridgeInput = byId<HTMLInputElement>('settings-bridge-url');
  if (document.activeElement !== settingsBridgeInput) {
    settingsBridgeInput.value = state.bridgeUrl;
  }

  if (libraryOpen) renderLibrary(state);
}

function wireEvents(): void {
  byId('btn-new-tab').onclick = () => void desktopApi.newTab({ isIncognito: false });
  byId('btn-new-incognito').onclick = () => void desktopApi.newTab({ isIncognito: true });
  byId('btn-back').onclick = () => void desktopApi.goBack();
  byId('btn-forward').onclick = () => void desktopApi.goForward();
  byId('btn-reload').onclick = () => void desktopApi.reload();
  byId('btn-home').onclick = () => void desktopApi.goHome();
  byId('btn-bookmark').onclick = () => void desktopApi.toggleBookmark();
  byId('btn-adblock').onclick = () => void desktopApi.toggleAdBlock();

  // Find-in-Page
  const findBar = byId('find-bar');
  const findInput = byId<HTMLInputElement>('find-input');
  const toggleFind = (open: boolean) => {
    findBar.classList.toggle('hidden', !open);
    void desktopApi.findInPage({ visible: open, query: open ? findInput.value : '' });
    if (open) findInput.focus();
  };
  byId('btn-find').onclick = () => toggleFind(findBar.classList.contains('hidden'));
  byId('btn-find-close').onclick = () => toggleFind(false);
  findInput.oninput = () => void desktopApi.findInPage({ visible: true, query: findInput.value, forward: true });
  byId('btn-find-next').onclick = () => void desktopApi.findInPage({ visible: true, query: findInput.value, forward: true });
  byId('btn-find-prev').onclick = () => void desktopApi.findInPage({ visible: true, query: findInput.value, forward: false });

  // Library modal
  byId('btn-library').onclick = () => {
    libraryOpen = true;
    syncOverlayState();
    if (latestState) renderLibrary(latestState);
  };
  byId('btn-close-library').onclick = () => {
    libraryOpen = false;
    syncOverlayState();
  };
  document.querySelectorAll<HTMLButtonElement>('.lib-tab').forEach((btn) => {
    btn.onclick = () => {
      libraryTab = (btn.getAttribute('data-lib') as 'bookmarks' | 'history' | 'downloads') || 'bookmarks';
      document.querySelectorAll('.lib-tab').forEach((b) => b.classList.remove('active'));
      btn.classList.add('active');
      if (latestState) renderLibrary(latestState);
    };
  });

  // Search Engine dropdown (hides native WebContentsView cleanly via setOverlayMode)
  byId('btn-engine-picker').onclick = (e) => {
    e.stopPropagation();
    engineDropdownOpen = !engineDropdownOpen;
    syncOverlayState();
  };
  document.addEventListener('click', () => {
    if (engineDropdownOpen) {
      engineDropdownOpen = false;
      syncOverlayState();
    }
  });

  const omnibox = byId<HTMLInputElement>('omnibox-input');
  omnibox.onkeydown = (e) => {
    if (e.key === 'Enter' && omnibox.value.trim()) {
      void desktopApi.navigate(omnibox.value);
    }
  };

  const homeInput = byId<HTMLInputElement>('home-search-input');
  byId('btn-home-go').onclick = () => {
    if (homeInput.value.trim()) void desktopApi.navigate(homeInput.value);
  };
  homeInput.onkeydown = (e) => {
    if (e.key === 'Enter' && homeInput.value.trim()) void desktopApi.navigate(homeInput.value);
  };

  const popularChips = byId('sd-popular-chips');
  popularChips.textContent = '';
  for (const preset of POPULAR_QUICK_PINS) {
    const chip = el('button', 'preset-btn', preset.title) as HTMLButtonElement;
    chip.type = 'button';
    chip.onclick = () => {
      byId<HTMLInputElement>('sd-title-input').value = preset.title;
      byId<HTMLInputElement>('sd-url-input').value = preset.url;
    };
    popularChips.appendChild(chip);
  }

  const closeSpeedDialModal = () => {
    speedDialModalOpen = false;
    editingSpeedDialId = null;
    syncOverlayState();
  };
  byId('btn-close-speed-dial').onclick = closeSpeedDialModal;
  byId('btn-cancel-speed-dial').onclick = closeSpeedDialModal;
  byId('btn-save-speed-dial').onclick = async () => {
    const title = byId<HTMLInputElement>('sd-title-input').value.trim();
    const url = byId<HTMLInputElement>('sd-url-input').value.trim();
    const errEl = byId('sd-error');
    if (!title || !url) {
      errEl.textContent = 'Enter both site name and website URL.';
      errEl.classList.remove('hidden');
      return;
    }
    const res = editingSpeedDialId
      ? await desktopApi.updateSpeedDial({ id: editingSpeedDialId, title, url })
      : await desktopApi.addSpeedDial({ title, url });
    if (!res.ok) {
      errEl.textContent = res.error || 'Could not save shortcut.';
      errEl.classList.remove('hidden');
      return;
    }
    closeSpeedDialModal();
  };

  byId('btn-sparkles-ai').onclick = () => {
    quickAiOpen = true;
    syncOverlayState();
  };
  byId('btn-close-quick-ai').onclick = () => {
    quickAiOpen = false;
    syncOverlayState();
  };
  byId('btn-quick-open-automation').onclick = () => {
    quickAiOpen = false;
    automationOpen = true;
    syncOverlayState();
  };
  byId('btn-quick-stop').onclick = () => void desktopApi.emergencyStop();
  byId('btn-emergency-stop').onclick = () => void desktopApi.emergencyStop();
  byId('btn-resume-human').onclick = () => void desktopApi.resumeHumanStep();

  byId('btn-ai-automation').onclick = () => {
    automationOpen = true;
    syncOverlayState();
  };
  byId('btn-close-automation').onclick = () => {
    automationOpen = false;
    syncOverlayState();
  };

  byId('btn-settings').onclick = () => {
    byId('settings-feedback').textContent = '';
    settingsModalOpen = true;
    syncOverlayState();
  };
  const closeSettings = () => {
    settingsModalOpen = false;
    syncOverlayState();
  };
  byId('btn-close-settings').onclick = closeSettings;
  byId('btn-done-settings').onclick = closeSettings;
  byId('btn-settings-open-ai').onclick = () => {
    settingsModalOpen = false;
    automationOpen = true;
    syncOverlayState();
  };
  byId<HTMLSelectElement>('settings-search-engine').onchange = (e) =>
    void desktopApi.updateSettings({ searchEngineId: (e.target as HTMLSelectElement).value });
  byId<HTMLInputElement>('settings-always-https').onchange = (e) =>
    void desktopApi.updateSettings({ alwaysUseHttps: (e.target as HTMLInputElement).checked });
  byId<HTMLInputElement>('settings-stop-redirects').onchange = (e) =>
    void desktopApi.updateSettings({ stopAppRedirects: (e.target as HTMLInputElement).checked });
  byId<HTMLInputElement>('settings-adblock').onchange = (e) =>
    void desktopApi.updateSettings({ adBlockEnabled: (e.target as HTMLInputElement).checked });
  byId<HTMLInputElement>('settings-save-history').onchange = (e) =>
    void desktopApi.updateSettings({ saveHistoryEnabled: (e.target as HTMLInputElement).checked });
  byId('btn-save-bridge-url').onclick = async () => {
    const val = byId<HTMLInputElement>('settings-bridge-url').value.trim();
    await desktopApi.updateSettings({ bridgeUrl: val });
    byId('settings-feedback').textContent = 'Bridge URL saved cleanly.';
  };
  const runClear = async (scope: 'history' | 'cookies' | 'cache' | 'all', label: string) => {
    await desktopApi.clearBrowsingData(scope);
    byId('settings-feedback').textContent = `${label} cleared on this PC.`;
  };
  byId('btn-clear-history').onclick = () => void runClear('history', 'Browsing history');
  byId('btn-clear-cookies').onclick = () => void runClear('cookies', 'Cookies');
  byId('btn-clear-cache').onclick = () => void runClear('cache', 'Browser cache');
  byId('btn-clear-all-data').onclick = () => void runClear('all', 'All browsing data');

  byId('tab-live-mcp').onclick = () => {
    byId('tab-live-mcp').classList.add('active');
    byId('tab-free-copy').classList.remove('active');
    byId('panel-live-mcp').classList.remove('hidden');
    byId('panel-free-copy').classList.add('hidden');
  };
  byId('tab-free-copy').onclick = () => {
    byId('tab-free-copy').classList.add('active');
    byId('tab-live-mcp').classList.remove('active');
    byId('panel-free-copy').classList.remove('hidden');
    byId('panel-live-mcp').classList.add('hidden');
  };

  byId('btn-copy-form-prompt').onclick = async () => {
    const res = await desktopApi.copyZeroMcpPrompt();
    byId('zero-mcp-feedback').textContent = res.ok ? (res.message || 'Copied!') : (res.error || 'Failed');
  };
  byId('btn-run-zero-mcp').onclick = async () => {
    const raw = byId<HTMLTextAreaElement>('zero-mcp-json').value;
    const res = await desktopApi.runZeroMcpJson(raw);
    byId('zero-mcp-feedback').textContent = res.ok ? (res.message || 'Executed!') : (res.error || 'Failed');
  };

  byId('btn-test-connect').onclick = () => {
    const url = byId<HTMLInputElement>('bridge-url-input').value;
    void desktopApi.testAndConnectBridge(url);
  };

  document.querySelectorAll<HTMLButtonElement>('#preset-row .preset-btn').forEach((btn) => {
    btn.onclick = () => {
      selectedPreset = btn.getAttribute('data-preset') || 'Sarvam AI';
      document.querySelectorAll('#preset-row .preset-btn').forEach((elNode) => elNode.classList.remove('active'));
      btn.classList.add('active');
      byId<HTMLInputElement>('connector-label-input').value = `${selectedPreset} Agent`;
    };
  });

  byId('btn-generate-connector').onclick = async () => {
    const label = byId<HTMLInputElement>('connector-label-input').value;
    byId('connector-feedback').textContent = 'Generating permanent connector...';
    const res = await desktopApi.generateConnector(label, selectedPreset);
    byId('connector-feedback').textContent = res.ok
      ? 'Permanent connector created! Click "7 Keys" to copy credentials.'
      : (res.error || 'Could not generate connector.');
  };

  byId<HTMLSelectElement>('api-auth-method').onchange = (e) => {
    const method = (e.target as HTMLSelectElement).value;
    byId('api-header-wrap').classList.toggle('hidden', method !== 'Custom Header');
  };

  byId('btn-open-custom-api').onclick = () => {
    customApiModalOpen = true;
    syncOverlayState();
  };
  byId('btn-close-custom-api').onclick = () => {
    customApiModalOpen = false;
    syncOverlayState();
  };
  byId('btn-cancel-custom-api').onclick = () => {
    customApiModalOpen = false;
    syncOverlayState();
  };
  byId('btn-save-custom-api').onclick = async () => {
    const errEl = byId('api-error');
    errEl.classList.add('hidden');
    const authMethod = byId<HTMLSelectElement>('api-auth-method').value;
    const res = await desktopApi.addCustomApi({
      name: byId<HTMLInputElement>('api-name').value,
      description: byId<HTMLInputElement>('api-desc').value,
      apiHost: byId<HTMLInputElement>('api-host').value,
      authMethod,
      headerName: authMethod === 'Custom Header' ? byId<HTMLInputElement>('api-header-name').value : 'Authorization',
      token: byId<HTMLInputElement>('api-token').value,
      useInMyChats: byId<HTMLInputElement>('api-use-chats').checked
    });
    if (!res.ok) {
      errEl.textContent = res.error || 'Could not save API.';
      errEl.classList.remove('hidden');
      return;
    }
    byId<HTMLInputElement>('api-name').value = '';
    byId<HTMLInputElement>('api-desc').value = '';
    byId<HTMLInputElement>('api-host').value = '';
    byId<HTMLInputElement>('api-token').value = '';
    customApiModalOpen = false;
    syncOverlayState();
  };

  // Standard Desktop Browser Keyboard Shortcuts
  window.addEventListener('keydown', (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 't') {
      e.preventDefault();
      void desktopApi.newTab({ isIncognito: false });
    } else if ((e.ctrlKey || e.metaKey) && e.shiftKey && e.key.toLowerCase() === 'n') {
      e.preventDefault();
      void desktopApi.newTab({ isIncognito: true });
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'w' && latestState) {
      e.preventDefault();
      void desktopApi.closeTab(latestState.activeTabId);
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'l') {
      e.preventDefault();
      omnibox.focus();
      omnibox.select();
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'f') {
      e.preventDefault();
      toggleFind(true);
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'd') {
      e.preventDefault();
      void desktopApi.toggleBookmark();
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'h') {
      e.preventDefault();
      libraryTab = 'history';
      libraryOpen = true;
      syncOverlayState();
      if (latestState) renderLibrary(latestState);
    } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'j') {
      e.preventDefault();
      libraryTab = 'downloads';
      libraryOpen = true;
      syncOverlayState();
      if (latestState) renderLibrary(latestState);
    } else if (((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'r') || e.key === 'F5') {
      e.preventDefault();
      void desktopApi.reload();
    } else if (e.altKey && e.key === 'ArrowLeft') {
      e.preventDefault();
      void desktopApi.goBack();
    } else if (e.altKey && e.key === 'ArrowRight') {
      e.preventDefault();
      void desktopApi.goForward();
    } else if (e.key === 'Escape') {
      if (!findBar.classList.contains('hidden')) toggleFind(false);
      quickAiOpen = false;
      automationOpen = false;
      settingsModalOpen = false;
      customApiModalOpen = false;
      speedDialModalOpen = false;
      libraryOpen = false;
      engineDropdownOpen = false;
      syncOverlayState();
    }
  });
}

wireEvents();
desktopApi.onStateUpdate(renderState);
void desktopApi.getState().then(renderState);
