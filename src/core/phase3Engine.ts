import { isSensitiveDomain } from './mcpGuard';
import { PhaseChecklistItem } from '../data/portalPages';

const SAFE_GOVT_SUFFIXES = [
  'gov.in',
  'nic.in',
  'digilocker.gov.in',
  'parichay.nic.in',
  'serviceonline.bihar.gov.in',
  'ssc.gov.in',
  'scholarships.gov.in',
  'parivahan.gov.in',
];

export const DEFAULT_OFFLINE_AD_HOSTS = [
  'doubleclick.net',
  'googlesyndication.com',
  'googleadservices.com',
  'google-analytics.com',
  'googletagmanager.com',
  'taboola.com',
  'outbrain.com',
  'criteo.com',
  'adnxs.com',
  'pubmatic.com',
  'rubiconproject.com',
  'openx.net',
  'scorecardresearch.com',
  'quantserve.com',
  'hotjar.com',
  'mixpanel.com',
  'popads.net',
  'popcash.net',
  'propellerads.com',
  'mgid.com',
  'revcontent.com',
  'amazon-adsystem.com',
  'ads.facebook.com',
  'an.facebook.com',
  'ads-twitter.com',
  'ads.linkedin.com',
];

export function extractNormalizedHost(urlOrHost?: string | null): string | null {
  if (!urlOrHost) return null;
  const trimmed = urlOrHost.trim();
  if (!trimmed) return null;
  let host = trimmed;
  if (trimmed.includes('://')) {
    try {
      host = new URL(trimmed).hostname;
    } catch {
      return null;
    }
  } else {
    host = trimmed.split('/')[0];
  }
  const clean = host.toLowerCase().replace(/^www\./, '');
  if (!clean || clean.includes(' ') || !clean.includes('.')) return null;
  if (clean === 'localhost' || clean.startsWith('0.') || clean.startsWith('127.')) return null;
  return clean;
}

export function isSafeGovernmentDomain(host: string): boolean {
  const clean = host.trim().toLowerCase().replace(/^www\./, '');
  return SAFE_GOVT_SUFFIXES.some((suffix) => clean === suffix || clean.endsWith(`.${suffix}`));
}

function matchesHostOrParent(host: string, set: Set<string>): boolean {
  if (set.has(host)) return true;
  let dotIdx = host.indexOf('.');
  while (dotIdx !== -1 && dotIdx + 1 < host.length) {
    const parent = host.slice(dotIdx + 1);
    if (set.has(parent)) return true;
    dotIdx = host.indexOf('.', dotIdx + 1);
  }
  return false;
}

export class WebAdBlockEngine {
  private blockedHosts = new Set<string>();
  private pausedSites = new Set<string>();
  public globalEnabled = true;

  constructor(initialHosts: string[] = DEFAULT_OFFLINE_AD_HOSTS) {
    this.loadHosts(initialHosts);
  }

  loadHosts(lines: string[]): number {
    let added = 0;
    for (const raw of lines) {
      const trimmed = raw.trim();
      if (!trimmed || trimmed.startsWith('#') || trimmed.startsWith('!')) continue;
      const tokens = trimmed.split(/\s+/);
      const candidate =
        tokens.length >= 2 && (tokens[0] === '0.0.0.0' || tokens[0] === '127.0.0.1')
          ? tokens[1]
          : tokens.length === 1
            ? tokens[0]
            : null;
      const clean = extractNormalizedHost(candidate);
      if (!clean || isSafeGovernmentDomain(clean)) continue;
      if (!this.blockedHosts.has(clean)) {
        this.blockedHosts.add(clean);
        added++;
      }
    }
    return added;
  }

  setPausedSites(sites: string[]): void {
    this.pausedSites.clear();
    for (const site of sites) {
      const h = extractNormalizedHost(site);
      if (h) this.pausedSites.add(h);
    }
  }

  shouldBlockRequest(
    requestUrl: string,
    pageUrl?: string | null,
    isMainFrame = false
  ): boolean {
    if (!this.globalEnabled || isMainFrame) return false;

    const pageHost = extractNormalizedHost(pageUrl);
    if (pageHost) {
      if (isSafeGovernmentDomain(pageHost)) return false;
      if (matchesHostOrParent(pageHost, this.pausedSites)) return false;
    }

    const reqHost = extractNormalizedHost(requestUrl);
    if (!reqHost) return false;
    if (isSafeGovernmentDomain(reqHost)) return false;

    // 1. Strict YouTube & first-party ad URL patterns (checked BEFORE same-host bypass)
    const lower = requestUrl.toLowerCase();
    if (reqHost === 'youtube.com' || reqHost.endsWith('.youtube.com') || reqHost === 'youtu.be') {
      if (
        lower.includes('/pagead/') ||
        lower.includes('/api/stats/ads') ||
        lower.includes('/api/stats/atr') ||
        lower.includes('/ptracking') ||
        lower.includes('/get_midroll_info') ||
        lower.includes('/youtubei/v1/player/ad_break') ||
        lower.includes('/pcs/activeview') ||
        lower.includes('adunit=')
      ) {
        return true;
      }
    }
    if (reqHost === 'googlevideo.com' || reqHost.endsWith('.googlevideo.com')) {
      return (
        lower.includes('&oad=') ||
        lower.includes('?oad=') ||
        lower.includes('&adformat=') ||
        lower.includes('?adformat=') ||
        lower.includes('&ctier=l') ||
        lower.includes('ad_type=')
      );
    }
    if (
      lower.includes('/pagead/js/adsbygoogle') ||
      lower.includes('/pagead/ads?') ||
      lower.includes('/gampad/ads') ||
      lower.includes('/adserver/') ||
      lower.includes('/ads/prebid') ||
      lower.includes('/popunder.') ||
      lower.includes('/vast.xml')
    ) {
      return true;
    }

    // 2. Never block non-ad first-party assets
    if (pageHost && reqHost === pageHost) return false;

    return matchesHostOrParent(reqHost, this.blockedHosts);
  }

  getRuleCount(): number {
    return this.blockedHosts.size;
  }
}

export type WebMediaClassification =
  | { kind: 'downloadable'; mimeType: string; qualityLabel: string; isHls: boolean }
  | { kind: 'drm'; reason: string }
  | { kind: 'ignore' };

const AD_MEDIA_KEYWORDS = [
  'doubleclick',
  'googlesyndication',
  'adsystem',
  'adservice',
  'pagead',
  'vast',
  'preroll',
  'pixel',
  'beacon',
  'analytics',
];

const DRM_MEDIA_KEYWORDS = [
  'widevine',
  'playready',
  'fairplay',
  'drm',
  'license',
  '.mpd',
  'clearkey',
];

export function classifyMediaUrl(url: string, contentType?: string | null): WebMediaClassification {
  const lower = url.trim().toLowerCase();
  if (!lower.startsWith('http://') && !lower.startsWith('https://')) {
    return { kind: 'ignore' };
  }
  if (AD_MEDIA_KEYWORDS.some((kw) => lower.includes(kw))) {
    return { kind: 'ignore' };
  }
  if (DRM_MEDIA_KEYWORDS.some((kw) => lower.includes(kw))) {
    return { kind: 'drm', reason: 'DRM-protected stream — skipped safely' };
  }

  const cleanPath = lower.split('?')[0].split('#')[0];
  const ct = (contentType || '').toLowerCase();
  const quality = lower.includes('2160') || lower.includes('4k')
    ? '4K UHD'
    : lower.includes('1080')
      ? '1080p HD'
      : lower.includes('720')
        ? '720p HD'
        : lower.includes('480')
          ? '480p SD'
          : 'Auto Quality';

  if (
    cleanPath.endsWith('.m3u8') ||
    ct.includes('mpegurl') ||
    ct.includes('vnd.apple.mpegurl')
  ) {
    return { kind: 'downloadable', mimeType: 'application/x-mpegURL', qualityLabel: quality, isHls: true };
  }
  if (cleanPath.endsWith('.mp4') || ct.includes('video/mp4')) {
    return { kind: 'downloadable', mimeType: 'video/mp4', qualityLabel: quality, isHls: false };
  }
  if (cleanPath.endsWith('.webm') || ct.includes('video/webm')) {
    return { kind: 'downloadable', mimeType: 'video/webm', qualityLabel: quality, isHls: false };
  }
  if (cleanPath.endsWith('.mp3') || ct.includes('audio/mpeg')) {
    return { kind: 'downloadable', mimeType: 'audio/mpeg', qualityLabel: 'Audio', isHls: false };
  }
  if (cleanPath.endsWith('.m4a') || ct.includes('audio/mp4')) {
    return { kind: 'downloadable', mimeType: 'audio/mp4', qualityLabel: 'Audio', isHls: false };
  }
  return { kind: 'ignore' };
}

export interface ParsedUserscriptMeta {
  name: string;
  description: string;
  matches: string[];
  excludes: string[];
  runAt: 'document-start' | 'document-end' | 'document-idle';
}

export interface WebUserscript {
  id: string;
  name: string;
  description: string;
  matches: string[];
  excludes: string[];
  runAt: 'document-start' | 'document-end' | 'document-idle';
  enabled: boolean;
  isBuiltIn: boolean;
  sourceCode: string;
}

export function parseUserscriptMetadata(sourceCode: string): ParsedUserscriptMeta {
  let name = 'Untitled Userscript';
  let description = '';
  const matches: string[] = [];
  const excludes: string[] = [];
  let runAt: 'document-start' | 'document-end' | 'document-idle' = 'document-end';

  let inBlock = false;
  for (const line of sourceCode.split(/\r?\n/)) {
    const trimmed = line.trim();
    if (trimmed.includes('==UserScript==')) {
      inBlock = true;
      continue;
    }
    if (trimmed.includes('==/UserScript==')) break;
    if (!inBlock) continue;
    const m = line.match(/^\s*\/\/\s*@([a-zA-Z0-9_-]+)\s+(.+?)\s*$/);
    if (!m) continue;
    const key = m[1].toLowerCase();
    const val = m[2].trim();
    if (key === 'name') name = val;
    else if (key === 'description') description = val;
    else if (key === 'match' || key === 'include') matches.push(val);
    else if (key === 'exclude') excludes.push(val);
    else if (key === 'run-at' && (val === 'document-start' || val === 'document-end' || val === 'document-idle')) {
      runAt = val;
    }
  }
  if (matches.length === 0) matches.push('*://*/*');
  return { name, description, matches, excludes, runAt };
}

export function matchesUserscriptPattern(url: string, rawPattern: string): boolean {
  const pattern = rawPattern.trim();
  if (!pattern) return false;
  if (pattern === '*' || pattern === '*://*/*') return true;

  const placeholder = '__SUBDOMAIN_WILDCARD__';
  const prepared = pattern.replace('://*.*', '://*.*').replace('://*.', `://${placeholder}`);
  const escaped = prepared
    .replace(/[.+?^${}()|[\]\\]/g, '\\$&')
    .replace(/\*/g, '.*')
    .replace(new RegExp(placeholder, 'g'), '(?:[^/]+\\.)?');

  try {
    return new RegExp(`^${escaped}$`, 'i').test(url);
  } catch {
    return false;
  }
}

export function shouldInjectUserscript(
  url: string,
  matches: string[],
  excludes: string[],
  sensitiveMcpStepActive = false
): boolean {
  if (sensitiveMcpStepActive) return false;
  if (!url.startsWith('http://') && !url.startsWith('https://')) return false;
  if (isSensitiveDomain(url)) return false;

  const matched = matches.some((p) => matchesUserscriptPattern(url, p));
  if (!matched) return false;
  const excluded = excludes.some((p) => matchesUserscriptPattern(url, p));
  return !excluded;
}

export interface DetectedWebMedia {
  id: string;
  title: string;
  url: string;
  mimeType: string;
  qualityLabel: string;
  isHls: boolean;
  sizeLabel: string;
}

export function getSimulatedPortalMediaAndAds(url: string): {
  simulatedAdRequests: string[];
  detectedMedia: DetectedWebMedia[];
} {
  const lower = url.toLowerCase();
  if (lower.includes('wikipedia.org')) {
    return {
      simulatedAdRequests: [
        'https://securepubads.g.doubleclick.net/tag/js/gpt.js',
        'https://cdn.taboola.com/libtrc/loader.js',
        'https://www.google-analytics.com/analytics.js',
      ],
      detectedMedia: [
        {
          id: 'vid-wiki-chromium',
          title: 'Chromium_Blink_Architecture_Explainer.mp4',
          url: 'https://upload.wikimedia.org/demo/Chromium_Blink_720p.mp4',
          mimeType: 'video/mp4',
          qualityLabel: '720p HD',
          isHls: false,
          sizeLabel: '14.2 MB',
        },
        {
          id: 'vid-wiki-hls',
          title: 'Open_Web_Audio_Lecture_Stream.m3u8',
          url: 'https://stream.wikimedia.org/lecture/1080p/index.m3u8',
          mimeType: 'application/x-mpegURL',
          qualityLabel: '1080p HD · HLS',
          isHls: true,
          sizeLabel: 'HLS Stream',
        },
      ],
    };
  }
  if (lower.includes('serviceonline.bihar.gov.in') || lower.includes('ssc.gov.in')) {
    return {
      simulatedAdRequests: ['https://doubleclick.net/pixel.js'],
      detectedMedia: [
        {
          id: 'vid-portal-guide',
          title: 'Portal_Application_Walkthrough_720p.mp4',
          url: 'https://cdn.gov-guide.example/videos/walkthrough_720p.mp4',
          mimeType: 'video/mp4',
          qualityLabel: '720p HD',
          isHls: false,
          sizeLabel: '8.6 MB',
        },
      ],
    };
  }
  return {
    simulatedAdRequests: [
      'https://doubleclick.net/ads/banner.js',
      'https://googlesyndication.com/pagead/js/adsbygoogle.js',
      'https://cdn.taboola.com/widget.js',
      'https://criteo.com/js/ld.js',
      'https://popads.net/pop.js',
    ],
    detectedMedia: [
      {
        id: 'vid-web-sample',
        title: 'Embedded_HTML5_Video_1080p.mp4',
        url: 'https://media.example.org/videos/sample_1080p.mp4',
        mimeType: 'video/mp4',
        qualityLabel: '1080p HD',
        isHls: false,
        sizeLabel: '18.4 MB',
      },
    ],
  };
}

export const DEFAULT_WEB_USERSCRIPTS: WebUserscript[] = [
  {
    id: 'us-cookie',
    name: 'Auto-Dismiss Cookie Banners',
    description: 'Hides intrusive cookie banners on news & blogs (auto-skipped on govt & banking sites).',
    matches: ['*://*/*'],
    excludes: ['*://*.gov.in/*', '*://*.nic.in/*'],
    runAt: 'document-end',
    enabled: true,
    isBuiltIn: true,
    sourceCode: `// ==UserScript==\n// @name Auto-Dismiss Cookie Banners\n// @match *://*/*\n// @exclude *://*.gov.in/*\n// @run-at document-end\n// ==/UserScript==`,
  },
  {
    id: 'us-copy',
    name: 'Enable Right-Click & Copy',
    description: 'Restores text selection & copy on restricted reading pages.',
    matches: ['*://*/*'],
    excludes: ['*://*.gov.in/*', '*://*.nic.in/*'],
    runAt: 'document-end',
    enabled: false,
    isBuiltIn: true,
    sourceCode: `// ==UserScript==\n// @name Enable Right-Click & Copy\n// @match *://*/*\n// @exclude *://*.gov.in/*\n// @run-at document-end\n// ==/UserScript==`,
  },
];

export const PHASE3_CHECKLIST: PhaseChecklistItem[] = [
  { id: '3.1', section: 'Step Zero', title: 'Phase 1 & 2 Deep Audit + 4 Bug Fixes', detail: 'Aligned MCP wire schema, DomBridge signatures, & underscore regexes' },
  { id: '3.2', section: 'AdBlock', title: 'O(1) HashSet Offline Ad & Tracker Blocker', detail: '<0.2ms host/subdomain blocking + cosmetic CSS + popup allow-once' },
  { id: '3.3', section: 'AdBlock', title: 'Safe Govt Whitelist & 1-Tap Free Filter Refresh', detail: 'Never breaks .gov.in / .nic.in; caches refreshed hosts list offline' },
  { id: '3.4', section: 'Media', title: 'Dual-Layer Video & Audio Sniffer', detail: 'Network + DOM scan with floating Video Found trigger (zero clutter)' },
  { id: '3.5', section: 'Media', title: 'Direct MP4/MP3 & Unencrypted HLS (.m3u8) Downloader', detail: 'Max-3-thread segment stitching + Referer/Cookie headers + DRM safe skip' },
  { id: '3.6', section: 'Media', title: 'Native Android Floating PiP & Background Audio', detail: 'supportsPictureInPicture + optional screen-off audio playback' },
  { id: '3.7', section: 'Privacy', title: 'Biometric / PIN Privacy Vault (Strict Zero-PII)', detail: 'Locks ONLY Private Tabs, Bookmarks & .nomedia Media (zero identity vault)' },
  { id: '3.8', section: 'Privacy', title: 'FLAG_SECURE, Panic Clear & Auto-Clear on Exit', detail: 'Blocks screenshots in Private Tabs + 5-item selectable 1-tap wipe' },
  { id: '3.9', section: 'Plugins', title: 'Userscript Engine (.user.js) with Banking Shield', detail: '@match/@exclude/@run-at parser; never runs on banking/UPI/UIDAI-auth' },
  { id: '3.10', section: 'Plugins', title: '4 Built-in Zero-Bloat Mini Plugins', detail: 'Reader Mode, Hindi↔English Translator, Offline TTS Audio, Auto-Scroll' },
];
