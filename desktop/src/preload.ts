import { contextBridge, ipcRenderer } from 'electron';

const navaiDesktopApi = {
  getState: () => ipcRenderer.invoke('navai:get-state'),
  newTab: (opts?: { url?: string; isIncognito?: boolean }) => ipcRenderer.invoke('navai:new-tab', opts || {}),
  selectTab: (tabId: string) => ipcRenderer.invoke('navai:select-tab', tabId),
  closeTab: (tabId: string) => ipcRenderer.invoke('navai:close-tab', tabId),
  navigate: (input: string) => ipcRenderer.invoke('navai:navigate', input),
  goBack: () => ipcRenderer.invoke('navai:go-back'),
  goForward: () => ipcRenderer.invoke('navai:go-forward'),
  reload: () => ipcRenderer.invoke('navai:reload'),
  goHome: () => ipcRenderer.invoke('navai:go-home'),
  setSearchEngine: (engineId: string) => ipcRenderer.invoke('navai:set-search-engine', engineId),
  setOverlayMode: (isOverlayOpen: boolean) => ipcRenderer.invoke('navai:set-overlay-mode', isOverlayOpen),
  setZoomDelta: (delta: number) => ipcRenderer.invoke('navai:set-zoom-delta', delta),
  toggleBookmark: () => ipcRenderer.invoke('navai:toggle-bookmark'),
  deleteBookmark: (id: string) => ipcRenderer.invoke('navai:delete-bookmark', id),
  addSpeedDial: (payload: { title: string; url: string }) => ipcRenderer.invoke('navai:add-speed-dial', payload),
  updateSpeedDial: (payload: { id: string; title: string; url: string }) =>
    ipcRenderer.invoke('navai:update-speed-dial', payload),
  deleteSpeedDial: (id: string) => ipcRenderer.invoke('navai:delete-speed-dial', id),
  clearHistory: () => ipcRenderer.invoke('navai:clear-history'),
  updateSettings: (payload: Record<string, unknown>) => ipcRenderer.invoke('navai:update-settings', payload),
  clearBrowsingData: (scope: 'history' | 'cookies' | 'cache' | 'all') =>
    ipcRenderer.invoke('navai:clear-browsing-data', scope),
  exportBookmarks: () => ipcRenderer.invoke('navai:export-bookmarks'),
  openDownload: (savePath: string) => ipcRenderer.invoke('navai:open-download', savePath),
  toggleAdBlock: () => ipcRenderer.invoke('navai:toggle-adblock'),
  toggleBookmarksBar: () => ipcRenderer.invoke('navai:toggle-bookmarks-bar'),
  reopenClosedTab: () => ipcRenderer.invoke('navai:reopen-closed-tab'),
  switchTabDelta: (delta: number) => ipcRenderer.invoke('navai:switch-tab-delta', delta),
  switchTabIndex: (indexOneBased: number) => ipcRenderer.invoke('navai:switch-tab-index', indexOneBased),
  findInPage: (payload: { visible: boolean; query?: string; forward?: boolean }) =>
    ipcRenderer.invoke('navai:find-in-page', payload),
  testAndConnectBridge: (customUrl?: string) => ipcRenderer.invoke('navai:test-connect-bridge', customUrl),
  generateConnector: (label: string, modelHint: string) =>
    ipcRenderer.invoke('navai:generate-connector', { label, modelHint }),
  rotateConnector: (connectorId: string) => ipcRenderer.invoke('navai:rotate-connector', connectorId),
  renameConnector: (connectorId: string, label: string) =>
    ipcRenderer.invoke('navai:rename-connector', { connectorId, label }),
  selectDefaultConnector: (connectorId: string) => ipcRenderer.invoke('navai:select-default-connector', connectorId),
  terminateConnector: (connectorId: string) => ipcRenderer.invoke('navai:terminate-connector', connectorId),
  addCustomApi: (payload: Record<string, unknown>) => ipcRenderer.invoke('navai:add-custom-api', payload),
  toggleCustomApiChats: (apiId: string, enabled: boolean) =>
    ipcRenderer.invoke('navai:toggle-custom-api-chats', { apiId, enabled }),
  testCustomApi: (apiId: string) => ipcRenderer.invoke('navai:test-custom-api', apiId),
  deleteCustomApi: (apiId: string) => ipcRenderer.invoke('navai:delete-custom-api', apiId),
  copyZeroMcpPrompt: () => ipcRenderer.invoke('navai:copy-zero-mcp-prompt'),
  copyMasterPrompt: () => ipcRenderer.invoke('navai:copy-master-prompt'),
  downloadMasterPrompt: () => ipcRenderer.invoke('navai:download-master-prompt'),
  runZeroMcpJson: (rawJson: string) => ipcRenderer.invoke('navai:run-zero-mcp-json', rawJson),
  emergencyStop: () => ipcRenderer.invoke('navai:emergency-stop'),
  resumeHumanStep: () => ipcRenderer.invoke('navai:resume-human-step'),
  exitApp: () => ipcRenderer.invoke('navai:exit-app'),
  onStateUpdate: (callback: (state: unknown) => void) => {
    const listener = (_event: unknown, payload: unknown) => callback(payload);
    ipcRenderer.on('navai:state-update', listener);
    return () => ipcRenderer.removeListener('navai:state-update', listener);
  },
  onShortcut: (callback: (action: string) => void) => {
    const listener = (_event: unknown, action: string) => callback(action);
    ipcRenderer.on('navai:shortcut', listener);
    return () => ipcRenderer.removeListener('navai:shortcut', listener);
  }
};

contextBridge.exposeInMainWorld('navaiDesktop', navaiDesktopApi);
