import test from 'node:test';
import assert from 'node:assert/strict';
import {
  WebAdBlockEngine,
  classifyMediaUrl,
  parseUserscriptMetadata,
  shouldInjectUserscript,
} from './phase3Engine.ts';

test('AdBlock blocks exact & subdomain ad hosts while protecting .gov.in/.nic.in', () => {
  const engine = new WebAdBlockEngine([
    '0.0.0.0 doubleclick.net',
    '0.0.0.0 taboola.com',
    '0.0.0.0 serviceonline.bihar.gov.in', // Must be rejected by Safe Govt Whitelist
  ]);

  assert.equal(
    engine.shouldBlockRequest('https://securepubads.g.doubleclick.net/tag/js/gpt.js', 'https://news.example.com'),
    true
  );
  assert.equal(
    engine.shouldBlockRequest('https://cdn.taboola.com/loader.js', 'https://news.example.com'),
    true
  );
  assert.equal(
    engine.shouldBlockRequest('https://news.example.com/app.js', 'https://news.example.com'),
    false
  );
  // Indian govt portals stay 100% protected
  assert.equal(
    engine.shouldBlockRequest('https://doubleclick.net/pixel.js', 'https://serviceonline.bihar.gov.in/rtps'),
    false
  );
  assert.equal(
    engine.shouldBlockRequest('https://taboola.com/widget.js', 'https://parichay.nic.in/login'),
    false
  );
});

test('AdBlock strictly blocks YouTube first-party ads & ad chunks without breaking real videos', () => {
  const engine = new WebAdBlockEngine();
  // First-party YouTube ad endpoints MUST be blocked even when pageHost === reqHost
  assert.equal(
    engine.shouldBlockRequest('https://www.youtube.com/pagead/adview?ai=123', 'https://www.youtube.com/watch?v=abc'),
    true
  );
  assert.equal(
    engine.shouldBlockRequest('https://www.youtube.com/api/stats/ads?event=start', 'https://www.youtube.com/watch?v=abc'),
    true
  );
  assert.equal(
    engine.shouldBlockRequest('https://www.youtube.com/youtubei/v1/player/ad_break?key=xyz', 'https://www.youtube.com/watch?v=abc'),
    true
  );
  assert.equal(
    engine.shouldBlockRequest('https://rr1---sn-abc.googlevideo.com/videoplayback?id=123&adformat=15_2_1', 'https://www.youtube.com/watch?v=abc'),
    true
  );
  // Real YouTube watch page & real videoplayback stream MUST NEVER be blocked!
  assert.equal(
    engine.shouldBlockRequest('https://www.youtube.com/watch?v=dQw4w9WgXcQ', 'https://www.youtube.com/'),
    false
  );
  assert.equal(
    engine.shouldBlockRequest('https://rr1---sn-abc.googlevideo.com/videoplayback?expire=9999&itag=22&mime=video/mp4', 'https://www.youtube.com/watch?v=abc'),
    false
  );
});

test('AdBlock supports per-site pause and performs 1,000 lookups in under 50ms', () => {
  const engine = new WebAdBlockEngine();
  engine.setPausedSites(['news.example.com']);
  assert.equal(
    engine.shouldBlockRequest('https://doubleclick.net/ad.js', 'https://news.example.com/story'),
    false
  );
  engine.setPausedSites([]);

  const start = performance.now();
  for (let i = 0; i < 1000; i++) {
    engine.shouldBlockRequest(
      i % 2 === 0 ? `https://sub${i}.doubleclick.net/a.js` : `https://cdn.example.org/img${i}.png`,
      'https://blog.example.org/post'
    );
  }
  const elapsed = performance.now() - start;
  assert.ok(elapsed < 50, `Expected <50ms for 1000 lookups, got ${elapsed.toFixed(2)}ms`);
});

test('MediaUrlClassifier detects MP4/HLS, ignores ads, and safely skips DRM', () => {
  const mp4 = classifyMediaUrl('https://cdn.example.com/lecture_1080p.mp4');
  assert.equal(mp4.kind, 'downloadable');
  if (mp4.kind === 'downloadable') {
    assert.equal(mp4.qualityLabel, '1080p HD');
    assert.equal(mp4.isHls, false);
  }

  const hls = classifyMediaUrl('https://stream.example.com/720p/index.m3u8');
  assert.equal(hls.kind, 'downloadable');
  if (hls.kind === 'downloadable') {
    assert.equal(hls.isHls, true);
  }

  assert.equal(classifyMediaUrl('https://doubleclick.net/preroll_ad.mp4').kind, 'ignore');
  assert.equal(classifyMediaUrl('https://ott.example.com/manifest.mpd').kind, 'drm');
  assert.equal(classifyMediaUrl('https://ott.example.com/widevine/license/stream.m3u8').kind, 'drm');
});

test('Userscript parser & matcher skips banking, payment, UPI, UIDAI-auth, and sensitive MCP steps', () => {
  const meta = parseUserscriptMetadata(`
// ==UserScript==
// @name         Wiki Helper
// @description  Cleans Wikipedia sidebar
// @match        https://*.wikipedia.org/*
// @exclude      https://en.wikipedia.org/wiki/Special:*
// @run-at       document-start
// ==/UserScript==
  `);

  assert.equal(meta.name, 'Wiki Helper');
  assert.equal(meta.runAt, 'document-start');
  assert.equal(shouldInjectUserscript('https://en.wikipedia.org/wiki/India', meta.matches, meta.excludes), true);
  assert.equal(shouldInjectUserscript('https://en.wikipedia.org/wiki/Special:Search', meta.matches, meta.excludes), false);

  // Hard security block even with catch-all *://*/*
  assert.equal(shouldInjectUserscript('https://retail.onlinesbi.sbi/login', ['*://*/*'], []), false);
  assert.equal(shouldInjectUserscript('https://api.razorpay.com/v1/checkout', ['*://*/*'], []), false);
  assert.equal(shouldInjectUserscript('https://paytm.in/pay', ['*://*/*'], []), false);
  assert.equal(shouldInjectUserscript('https://myaadhaar.uidai.gov.in/', ['*://*/*'], []), false);
  assert.equal(shouldInjectUserscript('https://en.wikipedia.org/wiki/India', ['*://*/*'], [], true), false);
});
