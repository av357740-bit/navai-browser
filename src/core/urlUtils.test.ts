import test from 'node:test';
import assert from 'node:assert/strict';
import {
  BRAND_CONFIG,
  DEFAULT_ANDROID_WEBVIEW_UA,
  buildDesktopUserAgent,
  extractDisplayHost,
  isHomeUrl,
  isSecureUrl,
  normalizeInputToUrl,
  sanitizeMobileUserAgent,
} from './urlUtils';

test('normalizeInputToUrl keeps explicit http/https and upgrades bare domains', () => {
  assert.equal(
    normalizeInputToUrl('https://serviceonline.bihar.gov.in'),
    'https://serviceonline.bihar.gov.in'
  );
  assert.equal(normalizeInputToUrl('ssc.gov.in'), 'https://ssc.gov.in');
  assert.equal(
    normalizeInputToUrl('serviceonline.bihar.gov.in/login'),
    'https://serviceonline.bihar.gov.in/login'
  );
});

test('normalizeInputToUrl routes localhost and IPv4 to http', () => {
  assert.equal(normalizeInputToUrl('localhost:3000'), 'http://localhost:3000');
  assert.equal(normalizeInputToUrl('192.168.1.1'), 'http://192.168.1.1');
  assert.equal(normalizeInputToUrl('127.0.0.1:8080/api'), 'http://127.0.0.1:8080/api');
});

test('normalizeInputToUrl routes queries to Google, DuckDuckGo, or Bing', () => {
  assert.equal(
    normalizeInputToUrl('bihar rtps status', 'GOOGLE'),
    'https://www.google.com/search?q=bihar+rtps+status'
  );
  assert.equal(
    normalizeInputToUrl('ssc admit card', 'DUCKDUCKGO'),
    'https://duckduckgo.com/?q=ssc+admit+card'
  );
  assert.equal(
    normalizeInputToUrl('indian railways', 'BING'),
    'https://www.bing.com/search?q=indian+railways'
  );
  assert.equal(normalizeInputToUrl('   '), BRAND_CONFIG.homeUri);
});

test('extractDisplayHost and security helpers format hosts accurately', () => {
  assert.equal(extractDisplayHost('https://www.irctc.co.in/nget/train-search'), 'irctc.co.in');
  assert.equal(extractDisplayHost(BRAND_CONFIG.homeUri), 'Speed Dial');
  assert.equal(extractDisplayHost('file:///offline/receipt.mht'), 'Offline Page');
  assert.equal(isSecureUrl('https://ssc.gov.in'), true);
  assert.equal(isSecureUrl('http://localhost:3000'), false);
  assert.equal(isHomeUrl(BRAND_CONFIG.homeUri), true);
});

test('User-Agent helpers strip ; wv token and generate desktop Chrome UA', () => {
  const mobileUa = sanitizeMobileUserAgent(DEFAULT_ANDROID_WEBVIEW_UA);
  assert.equal(mobileUa.includes('; wv'), false);
  assert.equal(mobileUa.includes('Version/4.0'), false);
  assert.equal(mobileUa.includes('Chrome/131.0.6778.100'), true);

  const desktopUa = buildDesktopUserAgent(DEFAULT_ANDROID_WEBVIEW_UA);
  assert.equal(desktopUa.includes('X11; Linux x86_64'), true);
  assert.equal(desktopUa.includes('Chrome/131.0.6778.100'), true);
  assert.equal(desktopUa.includes('Mobile'), false);
});
