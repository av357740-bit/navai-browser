export const BRAND_CONFIG = {
  appName: 'NavAI Browser',
  applicationId: 'com.navai.browser',
  versionName: '1.3.0',
  versionCode: 8,
  homeUri: 'navai://home',
  downloadSubfolder: 'NavAI',
  mcpEngineStatus: 'v1.3.0 AI Automation + Custom API + Grok + Desktop & Quetta Cyan UI',
} as const;

export type SearchEngineId = 'GOOGLE' | 'DUCKDUCKGO' | 'BRAVE' | 'BING' | 'ECOSIA' | 'YAHOO' | 'YANDEX';
export type AppThemeMode = 'SYSTEM' | 'LIGHT' | 'OLED_DARK';

export interface SearchEngineConfig {
  id: SearchEngineId;
  label: string;
  queryUrlTemplate: string;
}

export const SEARCH_ENGINES: Record<SearchEngineId, SearchEngineConfig> = {
  GOOGLE: {
    id: 'GOOGLE',
    label: 'Google',
    queryUrlTemplate: 'https://www.google.com/search?q=%s',
  },
  DUCKDUCKGO: {
    id: 'DUCKDUCKGO',
    label: 'DuckDuckGo',
    queryUrlTemplate: 'https://duckduckgo.com/?q=%s',
  },
  BRAVE: {
    id: 'BRAVE',
    label: 'Brave',
    queryUrlTemplate: 'https://search.brave.com/search?q=%s',
  },
  BING: {
    id: 'BING',
    label: 'Microsoft Bing',
    queryUrlTemplate: 'https://www.bing.com/search?q=%s',
  },
  ECOSIA: {
    id: 'ECOSIA',
    label: 'Ecosia',
    queryUrlTemplate: 'https://www.ecosia.org/search?q=%s',
  },
  YAHOO: {
    id: 'YAHOO',
    label: 'Yahoo',
    queryUrlTemplate: 'https://search.yahoo.com/search?p=%s',
  },
  YANDEX: {
    id: 'YANDEX',
    label: 'Yandex',
    queryUrlTemplate: 'https://yandex.com/search/?text=%s',
  },
};

const IPV4_REGEX =
  /^((25[0-5]|2[0-4]\d|[01]?\d\d?)\.){3}(25[0-5]|2[0-4]\d|[01]?\d\d?)(:\d{1,5})?(\/.*)?$/;
const LOCALHOST_REGEX = /^localhost(:\d{1,5})?(\/.*)?$/i;
const DOMAIN_LIKE_REGEX =
  /^([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,24}(:\d{1,5})?(\/.*)?$/;
const CHROME_VERSION_REGEX = /Chrome\/([\d.]+)/;

export const DEFAULT_ANDROID_WEBVIEW_UA =
  'Mozilla/5.0 (Linux; Android 14; Pixel 7 Build/UQ1A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.100 Mobile Safari/537.36';

export function normalizeInputToUrl(
  rawInput: string,
  searchEngine: SearchEngineId = 'GOOGLE'
): string {
  const trimmed = rawInput.trim();
  if (!trimmed) return BRAND_CONFIG.homeUri;

  const lower = trimmed.toLowerCase();
  if (
    lower === BRAND_CONFIG.homeUri ||
    lower === 'about:blank' ||
    lower.startsWith('file://') ||
    lower.startsWith('content://')
  ) {
    return trimmed;
  }

  if (lower.startsWith('http://') || lower.startsWith('https://')) {
    return trimmed;
  }

  if (!trimmed.includes(' ') && (LOCALHOST_REGEX.test(trimmed) || IPV4_REGEX.test(trimmed))) {
    return `http://${trimmed}`;
  }

  if (!trimmed.includes(' ') && DOMAIN_LIKE_REGEX.test(trimmed)) {
    return `https://${trimmed}`;
  }

  const encoded = encodeURIComponent(trimmed).replace(/%20/g, '+');
  return SEARCH_ENGINES[searchEngine].queryUrlTemplate.replace('%s', encoded);
}

export function extractDisplayHost(url: string): string {
  if (!url || url.toLowerCase() === BRAND_CONFIG.homeUri) return 'Speed Dial';
  if (url.startsWith('file://')) return 'Offline Page';
  try {
    const parsed = new URL(url);
    return parsed.hostname.replace(/^www\./, '') || url;
  } catch {
    return url
      .replace(/^https?:\/\//i, '')
      .replace(/^www\./i, '')
      .split('/')[0];
  }
}

export function isSecureUrl(url: string): boolean {
  return url.toLowerCase().startsWith('https://');
}

export function isHomeUrl(url: string): boolean {
  return !url || url.toLowerCase() === BRAND_CONFIG.homeUri;
}

export function sanitizeMobileUserAgent(defaultUa: string): string {
  const stripped = defaultUa
    .replace('; wv)', ')')
    .replace('; wv;', ';')
    .replace('Version/4.0 ', '')
    .replace(/\s{2,}/g, ' ')
    .trim();

  if (stripped.includes('Chrome/')) {
    return stripped;
  }
  return 'Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36';
}

export function buildDesktopUserAgent(defaultUa: string): string {
  const match = defaultUa.match(CHROME_VERSION_REGEX);
  const chromeVersion = match?.[1] ?? '131.0.0.0';
  return `Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/${chromeVersion} Safari/537.36`;
}

function isHttpUrl(candidate: string | null | undefined): candidate is string {
  if (!candidate) return false;
  return /^https?:\/\//i.test(candidate.trim());
}

export function unwrapSearchRedirectUrl(rawUrl: string): string {
  const trimmed = (rawUrl || '').trim();
  if (!trimmed) return trimmed;
  try {
    const parsed = new URL(trimmed);
    const host = parsed.hostname.toLowerCase();
    const path = parsed.pathname;

    if (host.includes('google.') && (path === '/url' || path.startsWith('/url/'))) {
      const target = parsed.searchParams.get('q') || parsed.searchParams.get('url');
      if (isHttpUrl(target)) return target;
    }

    if (host.includes('google.') && path.startsWith('/amp/s/')) {
      const ampRest = path.slice('/amp/s/'.length);
      if (ampRest.includes('.')) {
        return `https://${ampRest}${parsed.search}${parsed.hash}`;
      }
    }

    if (host.includes('duckduckgo.com') && path.startsWith('/l/')) {
      const target = parsed.searchParams.get('uddg');
      if (isHttpUrl(target)) return target;
    }

    if (host.includes('search.yahoo.') && trimmed.includes('/RU=')) {
      const encoded = trimmed.split('/RU=')[1]?.split('/')[0];
      if (encoded) {
        const decoded = decodeURIComponent(encoded);
        if (isHttpUrl(decoded)) return decoded;
      }
    }

    if (host.endsWith('bing.com') && path.startsWith('/ck/a')) {
      const rawU = parsed.searchParams.get('u');
      if (rawU && rawU.startsWith('a1') && rawU.length > 4) {
        const b64 = rawU.slice(2).replace(/-/g, '+').replace(/_/g, '/');
        const padded = b64 + '='.repeat((4 - (b64.length % 4)) % 4);
        const decoded =
          typeof atob === 'function'
            ? atob(padded)
            : Buffer.from(padded, 'base64').toString('utf8');
        if (isHttpUrl(decoded)) return decoded;
      }
    }
  } catch {
    return trimmed;
  }
  return trimmed;
}

export function upgradeToHttpsIfEnabled(url: string, alwaysUseHttps: boolean): string {
  if (!alwaysUseHttps || !/^http:\/\//i.test(url)) return url;
  try {
    const parsed = new URL(url);
    const host = parsed.hostname.toLowerCase();
    if (
      host === 'localhost' ||
      host.startsWith('127.') ||
      host.startsWith('192.168.') ||
      host.startsWith('10.')
    ) {
      return url;
    }
    parsed.protocol = 'https:';
    return parsed.toString();
  } catch {
    return url;
  }
}

export function extractRootDomain(url: string): string {
  const trimmed = (url || '').trim();
  if (!trimmed) return '';
  const lower = trimmed.toLowerCase();
  if (
    lower.startsWith('navai://') ||
    lower.startsWith('about:') ||
    lower.startsWith('file://') ||
    lower.startsWith('content://') ||
    lower.startsWith('javascript:') ||
    lower.startsWith('data:')
  ) {
    return '';
  }
  try {
    const withScheme = /^https?:\/\//i.test(trimmed) ? trimmed : `https://${trimmed}`;
    return new URL(withScheme).hostname.toLowerCase().replace(/^www\./, '');
  } catch {
    return '';
  }
}

export function getFaviconUrl(url: string, size = 64): string {
  const domain = extractRootDomain(url);
  if (!domain || !domain.includes('.')) return '';
  return `https://www.google.com/s2/favicons?domain=${encodeURIComponent(domain)}&sz=${size}`;
}

export function getFaviconFallbackUrl(url: string): string {
  const domain = extractRootDomain(url);
  if (!domain || !domain.includes('.')) return '';
  return `https://icons.duckduckgo.com/ip3/${encodeURIComponent(domain)}.ico`;
}

export function getFaviconCandidates(url: string, size = 64): string[] {
  const domain = extractRootDomain(url);
  if (!domain || !domain.includes('.')) return [];
  return [
    `https://www.google.com/s2/favicons?domain=${encodeURIComponent(domain)}&sz=${size}`,
    `https://${domain}/favicon.ico`,
    `https://icons.duckduckgo.com/ip3/${encodeURIComponent(domain)}.ico`,
  ];
}
