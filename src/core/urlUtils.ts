export const BRAND_CONFIG = {
  appName: 'NavAI Browser',
  applicationId: 'com.navai.browser',
  versionName: '1.2.0',
  versionCode: 7,
  homeUri: 'navai://home',
  downloadSubfolder: 'NavAI',
  mcpEngineStatus: 'v1.2.0 NextGenEra Permanent AI Connectors + Sarvam API + Quetta Cyan UI',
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
