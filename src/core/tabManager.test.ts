import test from 'node:test';
import assert from 'node:assert/strict';
import { BRAND_CONFIG } from './urlUtils';
import {
  closeAllTabs,
  closeTab,
  countFindMatches,
  createInitialTabsState,
  createTab,
  groupHistoryByDay,
  navigateTab,
  shouldRecordHistory,
  stepTabHistory,
} from './tabManager';

test('createTab separates normal and incognito tabs and sets active tab', () => {
  const initial = createInitialTabsState();
  const { state: withIncog, tab: incogTab } = createTab(initial, {
    url: 'https://duckduckgo.com',
    isIncognito: true,
  });

  assert.equal(withIncog.tabs.length, 2);
  assert.equal(withIncog.activeTabId, incogTab.id);
  assert.equal(withIncog.tabs.filter((t) => t.isIncognito).length, 1);
});

test('closeTab wipes incognito session when closing final incognito tab and falls back cleanly', () => {
  const initial = createInitialTabsState();
  const { state: s2, tab: incogTab } = createTab(initial, {
    url: 'https://serviceonline.bihar.gov.in',
    isIncognito: true,
  });

  const { state: afterClose, wipedLastIncognito } = closeTab(s2, incogTab.id);
  assert.equal(wipedLastIncognito, true);
  assert.equal(afterClose.tabs.length, 1);
  assert.equal(afterClose.activeTabId, initial.tabs[0].id);
});

test('closeTab on last remaining tab spawns a fresh Speed Dial tab', () => {
  const initial = createInitialTabsState();
  const { state: afterClose } = closeTab(initial, initial.tabs[0].id);
  assert.equal(afterClose.tabs.length, 1);
  assert.equal(afterClose.tabs[0].url, BRAND_CONFIG.homeUri);
  assert.equal(afterClose.tabs[0].isIncognito, false);
});

test('closeAllTabs with incognitoOnly preserves normal tabs', () => {
  const s1 = createInitialTabsState();
  const { state: s2 } = createTab(s1, { url: 'https://ssc.gov.in', isIncognito: true });
  const { state: s3 } = createTab(s2, { url: 'https://en.wikipedia.org', isIncognito: true });

  const { state: after, wipedIncognito } = closeAllTabs(s3, true);
  assert.equal(wipedIncognito, true);
  assert.equal(after.tabs.length, 1);
  assert.equal(after.tabs[0].isIncognito, false);
});

test('shouldRecordHistory enforces strict incognito isolation', () => {
  const initial = createInitialTabsState();
  const { tab: incog } = createTab(initial, { isIncognito: true });

  assert.equal(shouldRecordHistory(initial.tabs[0], true, 'https://ssc.gov.in'), true);
  assert.equal(shouldRecordHistory(incog, true, 'https://ssc.gov.in'), false);
  assert.equal(shouldRecordHistory(initial.tabs[0], false, 'https://ssc.gov.in'), false);
  assert.equal(shouldRecordHistory(initial.tabs[0], true, BRAND_CONFIG.homeUri), false);
});

test('navigateTab and stepTabHistory move cleanly back and forward', () => {
  const s1 = createInitialTabsState();
  const tabId = s1.tabs[0].id;
  const s2 = navigateTab(s1, tabId, 'https://ssc.gov.in', 'SSC Portal');
  const s3 = navigateTab(s2, tabId, 'https://serviceonline.bihar.gov.in', 'RTPS Bihar');

  const back1 = stepTabHistory(s3, tabId, -1);
  assert.equal(back1.tabs[0].url, 'https://ssc.gov.in');

  const fwd1 = stepTabHistory(back1, tabId, 1);
  assert.equal(fwd1.tabs[0].url, 'https://serviceonline.bihar.gov.in');
});

test('groupHistoryByDay buckets Today, Yesterday, and Older accurately', () => {
  const now = new Date('2026-12-11T15:00:00').getTime();
  const yesterday = new Date('2026-12-10T10:00:00').getTime();
  const older = new Date('2026-12-05T09:00:00').getTime();

  const grouped = groupHistoryByDay(
    [
      { id: '1', title: 'RTPS', url: 'https://serviceonline.bihar.gov.in', visitedAt: now - 1000 },
      { id: '2', title: 'SSC', url: 'https://ssc.gov.in', visitedAt: yesterday },
      { id: '3', title: 'Wiki', url: 'https://en.wikipedia.org', visitedAt: older },
    ],
    now
  );

  assert.deepEqual(
    grouped.map((g) => g.label),
    ['Today', 'Yesterday', 'Older']
  );
});

test('countFindMatches counts case-insensitive occurrences accurately', () => {
  assert.equal(countFindMatches('Bihar RTPS Portal offers Bihar online services', 'bihar'), 2);
  assert.equal(countFindMatches('Hello world', ''), 0);
});
