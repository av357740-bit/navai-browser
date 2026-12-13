import { BRAND_CONFIG, extractDisplayHost, isHomeUrl } from './urlUtils';

export interface BrowserTab {
  id: string;
  url: string;
  title: string;
  isIncognito: boolean;
  isDesktopMode: boolean;
  groupName?: string;
  historyStack: string[];
  historyIndex: number;
  createdAt: number;
}

export interface TabsState {
  tabs: BrowserTab[];
  activeTabId: string;
}

export interface HistoryItem {
  id: string;
  title: string;
  url: string;
  visitedAt: number;
}

let tabCounter = 1;
function nextTabId(): string {
  tabCounter += 1;
  return `tab-${Date.now()}-${tabCounter}`;
}

export function createInitialTabsState(): TabsState {
  const firstTab: BrowserTab = {
    id: 'tab-initial-1',
    url: BRAND_CONFIG.homeUri,
    title: 'New Tab',
    isIncognito: false,
    isDesktopMode: false,
    historyStack: [BRAND_CONFIG.homeUri],
    historyIndex: 0,
    createdAt: Date.now(),
  };
  return { tabs: [firstTab], activeTabId: firstTab.id };
}

export function createTab(
  state: TabsState,
  options: {
    url?: string;
    isIncognito?: boolean;
    isDesktopMode?: boolean;
    groupName?: string;
    selectImmediately?: boolean;
  } = {}
): { state: TabsState; tab: BrowserTab } {
  const url = options.url ?? BRAND_CONFIG.homeUri;
  const tab: BrowserTab = {
    id: nextTabId(),
    url,
    title: isHomeUrl(url) ? 'New Tab' : extractDisplayHost(url),
    isIncognito: Boolean(options.isIncognito),
    isDesktopMode: Boolean(options.isDesktopMode),
    groupName: options.isIncognito ? undefined : options.groupName,
    historyStack: [url],
    historyIndex: 0,
    createdAt: Date.now(),
  };
  const shouldSelect = options.selectImmediately !== false;
  return {
    state: {
      tabs: [...state.tabs, tab],
      activeTabId: shouldSelect ? tab.id : state.activeTabId,
    },
    tab,
  };
}

export function closeTab(
  state: TabsState,
  tabId: string
): { state: TabsState; wipedLastIncognito: boolean } {
  const closing = state.tabs.find((t) => t.id === tabId);
  if (!closing) return { state, wipedLastIncognito: false };

  const hadIncognito = state.tabs.some((t) => t.isIncognito);
  const remaining = state.tabs.filter((t) => t.id !== tabId);
  const wipedLastIncognito =
    hadIncognito && closing.isIncognito && !remaining.some((t) => t.isIncognito);

  if (remaining.length === 0) {
    const fresh: BrowserTab = {
      id: nextTabId(),
      url: BRAND_CONFIG.homeUri,
      title: 'Speed Dial',
      isIncognito: false,
      isDesktopMode: false,
      historyStack: [BRAND_CONFIG.homeUri],
      historyIndex: 0,
      createdAt: Date.now(),
    };
    return {
      state: { tabs: [fresh], activeTabId: fresh.id },
      wipedLastIncognito,
    };
  }

  let nextActiveId = state.activeTabId;
  if (state.activeTabId === tabId) {
    const sameMode = remaining.filter((t) => t.isIncognito === closing.isIncognito);
    nextActiveId = (sameMode[sameMode.length - 1] ?? remaining[remaining.length - 1]).id;
  }

  return {
    state: { tabs: remaining, activeTabId: nextActiveId },
    wipedLastIncognito,
  };
}

export function closeAllTabs(
  state: TabsState,
  incognitoOnly: boolean
): { state: TabsState; wipedIncognito: boolean } {
  const hadIncognito = state.tabs.some((t) => t.isIncognito);
  const remaining = incognitoOnly ? state.tabs.filter((t) => !t.isIncognito) : [];
  const wipedIncognito = hadIncognito && !remaining.some((t) => t.isIncognito);

  if (remaining.length === 0) {
    const fresh: BrowserTab = {
      id: nextTabId(),
      url: BRAND_CONFIG.homeUri,
      title: 'Speed Dial',
      isIncognito: false,
      isDesktopMode: false,
      historyStack: [BRAND_CONFIG.homeUri],
      historyIndex: 0,
      createdAt: Date.now(),
    };
    return {
      state: { tabs: [fresh], activeTabId: fresh.id },
      wipedIncognito,
    };
  }

  const nextActiveId = remaining.some((t) => t.id === state.activeTabId)
    ? state.activeTabId
    : remaining[remaining.length - 1].id;

  return {
    state: { tabs: remaining, activeTabId: nextActiveId },
    wipedIncognito,
  };
}

export function navigateTab(
  state: TabsState,
  tabId: string,
  url: string,
  title?: string
): TabsState {
  return {
    ...state,
    tabs: state.tabs.map((tab) => {
      if (tab.id !== tabId) return tab;
      const truncatedStack = tab.historyStack.slice(0, tab.historyIndex + 1);
      const nextStack =
        truncatedStack[truncatedStack.length - 1] === url
          ? truncatedStack
          : [...truncatedStack, url];
      return {
        ...tab,
        url,
        title: title ?? (isHomeUrl(url) ? 'Speed Dial' : extractDisplayHost(url)),
        historyStack: nextStack,
        historyIndex: nextStack.length - 1,
      };
    }),
  };
}

export function stepTabHistory(
  state: TabsState,
  tabId: string,
  direction: -1 | 1
): TabsState {
  return {
    ...state,
    tabs: state.tabs.map((tab) => {
      if (tab.id !== tabId) return tab;
      const nextIdx = tab.historyIndex + direction;
      if (nextIdx < 0 || nextIdx >= tab.historyStack.length) return tab;
      const nextUrl = tab.historyStack[nextIdx];
      return {
        ...tab,
        url: nextUrl,
        title: isHomeUrl(nextUrl) ? 'Speed Dial' : extractDisplayHost(nextUrl),
        historyIndex: nextIdx,
      };
    }),
  };
}

export function shouldRecordHistory(
  tab: BrowserTab,
  saveHistoryEnabled: boolean,
  url: string
): boolean {
  if (tab.isIncognito || !saveHistoryEnabled) return false;
  const lower = url.toLowerCase();
  return lower.startsWith('http://') || lower.startsWith('https://');
}

export function groupHistoryByDay(
  items: HistoryItem[],
  nowMs: number = Date.now()
): Array<{ label: 'Today' | 'Yesterday' | 'Older'; items: HistoryItem[] }> {
  const startOfToday = new Date(nowMs);
  startOfToday.setHours(0, 0, 0, 0);
  const todayCutoff = startOfToday.getTime();
  const yesterdayCutoff = todayCutoff - 24 * 60 * 60 * 1000;

  const today: HistoryItem[] = [];
  const yesterday: HistoryItem[] = [];
  const older: HistoryItem[] = [];

  for (const item of items) {
    if (item.visitedAt >= todayCutoff) {
      today.push(item);
    } else if (item.visitedAt >= yesterdayCutoff) {
      yesterday.push(item);
    } else {
      older.push(item);
    }
  }

  const groups: Array<{ label: 'Today' | 'Yesterday' | 'Older'; items: HistoryItem[] }> = [];
  if (today.length) groups.push({ label: 'Today', items: today });
  if (yesterday.length) groups.push({ label: 'Yesterday', items: yesterday });
  if (older.length) groups.push({ label: 'Older', items: older });
  return groups;
}

export function countFindMatches(text: string, query: string): number {
  const clean = query.trim();
  if (!clean) return 0;
  const escaped = clean.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const matches = text.match(new RegExp(escaped, 'gi'));
  return matches ? matches.length : 0;
}
