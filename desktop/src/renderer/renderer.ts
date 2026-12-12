interface TabInfo {
  id: string;
  title: string;
  url: string;
  isIncognito: boolean;
  isLoading: boolean;
  canGoBack: boolean;
  canGoForward: boolean;
}

interface BookmarkInfo {
  id: string;
  title: string;
  url: string;
  createdAt: number;
}

interface HistoryInfo {
  id: string;
  title: string;
  url: string;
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
  clearHistory: () => Promise<void>;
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

let latestState: DesktopState | null = null;
let selectedPreset = 'Sarvam AI';
let quickAiOpen = false;
let automationOpen = false;
let customApiModalOpen = false;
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

function syncOverlayState(): void {
  const anyOverlay = quickAiOpen || automationOpen || customApiModalOpen || libraryOpen || engineDropdownOpen;
  byId('quick-ai-modal').classList.toggle('hidden', !quickAiOpen);
  byId('automation-overlay').classList.toggle('hidden', !automationOpen);
  byId('custom-api-modal').classList.toggle('hidden', !customApiModalOpen);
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
    for (const bm of state.bookmarks) {
      const row = el('div', 'card-row');
      const info = el('div', 'card-info');
      info.append(el('strong', '', bm.title), el('div', 'mono', bm.url));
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
      row.append(info, acts);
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
      const info = el('div', 'card-info');
      info.append(el('strong', '', h.title), el('div', 'mono', h.url));
      const openBtn = el('button', 'secondary-btn', 'Open');
      openBtn.onclick = () => {
        libraryOpen = false;
        syncOverlayState();
        void desktopApi.navigate(h.url);
      };
      row.append(info, openBtn);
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

  document.querySelectorAll<HTMLButtonElement>('.quick-tile').forEach((btn) => {
    btn.onclick = () => {
      const target = btn.getAttribute('data-url');
      if (target) void desktopApi.navigate(target);
    };
  });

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

  byId('btn-settings').onclick = () => {
    automationOpen = true;
    syncOverlayState();
  };
  byId('btn-close-automation').onclick = () => {
    automationOpen = false;
    syncOverlayState();
  };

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
      customApiModalOpen = false;
      libraryOpen = false;
      engineDropdownOpen = false;
      syncOverlayState();
    }
  });
}

wireEvents();
desktopApi.onStateUpdate(renderState);
void desktopApi.getState().then(renderState);
