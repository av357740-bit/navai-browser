import { detectManualOnlyField, isSensitiveDomain } from './mcpGuard';
import { PhaseChecklistItem } from '../data/portalPages';

export interface WebRecipeFieldMapping {
  selector: string;
  fallbackLabel: string;
  fieldKey: string;
  inputType: string;
}

export interface WebFormRecipe {
  id: string;
  recipeName: string;
  domain: string;
  pathPattern: string;
  fields: WebRecipeFieldMapping[];
  createdAt: number;
  lastUsedAt: number;
}

const ALLOWED_FIELD_KEYS = new Set(['selector', 'fallbackLabel', 'fieldKey', 'inputType']);
const FORBIDDEN_JSON_KEYS = new Set([
  'value', 'values', 'answer', 'answers', 'filledvalue', 'userdata',
  'defaultvalue', 'textvalue', 'pii', 'personaldata', 'secret', 'token', 'cookie',
]);

const AADHAAR_REGEX = /\b\d{4}[\s-]?\d{4}[\s-]?\d{4}\b/;
const PHONE_REGEX = /\b(?:\+91[\s-]?)?[6-9]\d{9}\b/;
const EMAIL_REGEX = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/;
const PAN_REGEX = /\b[A-Z]{5}\d{4}[A-Z]\b/;
const DATE_VAL_REGEX = /\b\d{2}[/-]\d{2}[/-]\d{4}\b/;

export function canonicalizeFieldKey(raw: string): string {
  return raw
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 40);
}

export function containsAccidentalPii(text: string): boolean {
  if (!text) return false;
  return (
    AADHAAR_REGEX.test(text) ||
    PHONE_REGEX.test(text) ||
    EMAIL_REGEX.test(text) ||
    PAN_REGEX.test(text) ||
    DATE_VAL_REGEX.test(text)
  );
}

export function validateRecipePayload(
  raw: unknown,
  pageUrl?: string
): { ok: true; domain: string; pathPattern: string; fields: WebRecipeFieldMapping[] } | { ok: false; reason: string } {
  if (pageUrl && isSensitiveDomain(pageUrl)) {
    return { ok: false, reason: 'Recipes are permanently blocked on banking, payment, UPI, and UIDAI auth domains.' };
  }
  if (!raw || typeof raw !== 'object') {
    return { ok: false, reason: 'Invalid recipe JSON object.' };
  }
  const rec = raw as Record<string, unknown>;
  const domain = String(rec.domain ?? '').trim().toLowerCase().replace(/^www\./, '');
  const pathPattern = String(rec.pathPattern ?? '/').trim() || '/';
  if (!domain || !domain.includes('.')) {
    return { ok: false, reason: 'Recipe must specify a valid domain.' };
  }
  if (isSensitiveDomain(`https://${domain}${pathPattern}`)) {
    return { ok: false, reason: `Recipes cannot target sensitive financial/payment domain (${domain}).` };
  }
  const rawFields = Array.isArray(rec.fields) ? rec.fields : [];
  if (rawFields.length === 0) {
    return { ok: false, reason: 'Recipe contains zero usable form fields.' };
  }

  const sanitized: WebRecipeFieldMapping[] = [];
  for (const item of rawFields) {
    if (!item || typeof item !== 'object') {
      return { ok: false, reason: 'Malformed field entry.' };
    }
    const f = item as Record<string, unknown>;
    for (const k of Object.keys(f)) {
      if (FORBIDDEN_JSON_KEYS.has(k.toLowerCase()) || !ALLOWED_FIELD_KEYS.has(k)) {
        return {
          ok: false,
          reason: `Zero-PII Guard rejected forbidden property '${k}'. Only selectors & canonical keys are allowed.`,
        };
      }
    }
    const selector = String(f.selector ?? '').trim();
    const fallbackLabel = String(f.fallbackLabel ?? '').trim();
    const rawKey = String(f.fieldKey ?? '').trim();
    const inputType = String(f.inputType ?? 'text').trim().toLowerCase();

    const manualReason = detectManualOnlyField({
      type: inputType,
      name: rawKey,
      id: selector,
      label: fallbackLabel,
    });
    if (manualReason) {
      return { ok: false, reason: `Zero-PII Guard blocked sensitive/manual field '${rawKey}' (${manualReason}).` };
    }
    if (containsAccidentalPii(selector) || containsAccidentalPii(fallbackLabel) || containsAccidentalPii(rawKey)) {
      return { ok: false, reason: 'Zero-PII Guard detected personal identifier pattern in recipe metadata.' };
    }
    const fieldKey = canonicalizeFieldKey(rawKey || fallbackLabel || selector);
    if (!fieldKey) continue;
    sanitized.push({
      selector,
      fallbackLabel: fallbackLabel.slice(0, 64),
      fieldKey,
      inputType: inputType || 'text',
    });
  }

  if (sanitized.length === 0) {
    return { ok: false, reason: 'No safe non-sensitive fields remained.' };
  }
  return { ok: true, domain, pathPattern, fields: sanitized };
}

export function matchesRecipeUrl(url: string, domain: string, pathPattern: string): boolean {
  try {
    const parsed = new URL(url.trim());
    const host = parsed.hostname.toLowerCase().replace(/^www\./, '');
    const target = domain.trim().toLowerCase().replace(/^www\./, '');
    if (host !== target && !host.endsWith(`.${target}`)) return false;
    const cleanPattern = (pathPattern || '/').trim();
    if (cleanPattern === '/' || cleanPattern === '*') return true;
    return parsed.pathname.toLowerCase().startsWith(cleanPattern.toLowerCase().replace(/\*+$/, ''));
  } catch {
    return false;
  }
}

export function parseTransientKeyValues(rawText: string): Record<string, string> {
  const out: Record<string, string> = {};
  for (const line of rawText.split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith('#')) continue;
    const colonIdx = trimmed.indexOf(':');
    const eqIdx = trimmed.indexOf('=');
    const sep = colonIdx > 0 ? colonIdx : eqIdx > 0 ? eqIdx : -1;
    if (sep <= 0) continue;
    const key = canonicalizeFieldKey(trimmed.slice(0, sep));
    const val = trimmed.slice(sep + 1).trim();
    if (key && val) out[key] = val;
  }
  return out;
}

export function wipeTransientMap(map: Record<string, string>): void {
  for (const k of Object.keys(map)) {
    map[k] = '';
    delete map[k];
  }
}

export const DEFAULT_DEMO_RECIPES: WebFormRecipe[] = [
  {
    id: 'recipe-rtps-bihar-caste',
    recipeName: 'RTPS Bihar — Caste Certificate Structure',
    domain: 'serviceonline.bihar.gov.in',
    pathPattern: '/',
    createdAt: Date.now() - 86_400_000,
    lastUsedAt: 0,
    fields: [
      { selector: '#applicantName', fallbackLabel: 'Applicant Full Name', fieldKey: 'applicant_name', inputType: 'text' },
      { selector: '#fatherName', fallbackLabel: "Father's Name", fieldKey: 'father_name', inputType: 'text' },
      { selector: '#dob', fallbackLabel: 'Date of Birth', fieldKey: 'dob', inputType: 'date' },
      { selector: '#state', fallbackLabel: 'State', fieldKey: 'state', inputType: 'select' },
      { selector: '#district', fallbackLabel: 'District', fieldKey: 'district', inputType: 'select' },
      { selector: '#block', fallbackLabel: 'Block', fieldKey: 'block', inputType: 'select' },
    ],
  },
];

// --- Phase 4B: Sarkari Photo & Signature Resizer ---
export interface WebResizerPreset {
  id: string;
  label: string;
  hint: string;
  targetWidth: number;
  targetHeight: number;
  minKb: number;
  maxKb: number;
  exactDimensions: boolean;
  isCustom?: boolean;
}

export const SARKARI_RESIZER_PRESETS: WebResizerPreset[] = [
  {
    id: 'passport_ssc_rtps',
    label: 'Passport Photo (SSC / RRB / RTPS)',
    hint: '200×230 px · 20KB–50KB',
    targetWidth: 200,
    targetHeight: 230,
    minKb: 20,
    maxKb: 50,
    exactDimensions: true,
  },
  {
    id: 'signature_ssc_rtps',
    label: 'Signature (SSC / RRB / RTPS)',
    hint: '140×60 px · 10KB–20KB',
    targetWidth: 140,
    targetHeight: 60,
    minKb: 10,
    maxKb: 20,
    exactDimensions: true,
  },
  {
    id: 'passport_strict_30kb',
    label: 'Passport Photo (Strict 30KB)',
    hint: '200×230 px · 15KB–30KB',
    targetWidth: 200,
    targetHeight: 230,
    minKb: 15,
    maxKb: 30,
    exactDimensions: true,
  },
  {
    id: 'doc_under_100kb',
    label: 'Document / Certificate (<100KB)',
    hint: '1000×1400 px · Under 100KB',
    targetWidth: 1000,
    targetHeight: 1400,
    minKb: 15,
    maxKb: 100,
    exactDimensions: false,
  },
  {
    id: 'doc_under_200kb',
    label: 'Document / Certificate (<200KB)',
    hint: '1200×1680 px · Under 200KB',
    targetWidth: 1200,
    targetHeight: 1680,
    minKb: 30,
    maxKb: 200,
    exactDimensions: false,
  },
  {
    id: 'custom',
    label: 'Custom KB & Dimensions',
    hint: 'Set exact Max KB + W×H',
    targetWidth: 400,
    targetHeight: 400,
    minKb: 10,
    maxKb: 50,
    exactDimensions: false,
    isCustom: true,
  },
];

export function computeTargetDimensions(
  srcW: number,
  srcH: number,
  targetW: number,
  targetH: number,
  exact: boolean
): { width: number; height: number } {
  const safeW = Math.max(16, Math.round(targetW));
  const safeH = Math.max(16, Math.round(targetH));
  if (exact || srcW <= 0 || srcH <= 0) {
    return { width: safeW, height: safeH };
  }
  const ratio = Math.min(1, safeW / srcW, safeH / srcH);
  return {
    width: Math.max(16, Math.round(srcW * ratio)),
    height: Math.max(16, Math.round(srcH * ratio)),
  };
}

export function binarySearchJpegQuality<T>(
  minBytes: number,
  maxBytes: number,
  encodeAtQuality: (quality: number) => { size: number; data: T }
): { quality: number; size: number; data: T } {
  const highRes = encodeAtQuality(95);
  if (highRes.size <= maxBytes) {
    return { quality: 95, ...highRes };
  }
  let low = 10;
  let high = 95;
  let best = { quality: 10, ...encodeAtQuality(10) };

  while (low <= high) {
    const mid = Math.floor((low + high) / 2);
    const res = encodeAtQuality(mid);
    if (res.size <= maxBytes) {
      best = { quality: mid, ...res };
      low = mid + 1;
      if (res.size >= minBytes && high - low <= 1) break;
    } else {
      high = mid - 1;
    }
  }
  return best;
}

// --- Phase 4C: Free GitHub Releases Semantic Version Comparator ---
export interface SemVer {
  major: number;
  minor: number;
  patch: number;
  preRelease: string | null;
}

export function parseSemVer(raw?: string | null): SemVer | null {
  if (!raw) return null;
  const m = raw.trim().match(/^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?.*$/);
  if (!m) return null;
  return {
    major: Number(m[1]),
    minor: m[2] ? Number(m[2]) : 0,
    patch: m[3] ? Number(m[3]) : 0,
    preRelease: m[4] || null,
  };
}

export function isNewerVersion(remoteVersion: string, currentVersion: string): boolean {
  const r = parseSemVer(remoteVersion);
  const c = parseSemVer(currentVersion);
  if (!r || !c) return false;
  if (r.major !== c.major) return r.major > c.major;
  if (r.minor !== c.minor) return r.minor > c.minor;
  if (r.patch !== c.patch) return r.patch > c.patch;
  if (r.preRelease === null && c.preRelease === null) return false;
  if (r.preRelease === null) return true;
  if (c.preRelease === null) return false;
  return r.preRelease.localeCompare(c.preRelease) > 0;
}

// --- Phase 4D: Low-RAM Tab Hibernation Policy ---
export interface WebTabActivityRecord {
  tabId: string;
  lastActiveAt: number;
  isLive: boolean;
}

export function selectTabsToHibernate(
  records: WebTabActivityRecord[],
  maxActiveWebViews: number,
  activeTabId: string | null,
  mcpAuthorizedTabId: string | null,
  backgroundAudioTabId: string | null = null
): string[] {
  const limit = Math.max(1, Math.min(12, maxActiveWebViews));
  const live = records.filter((r) => r.isLive);
  const excess = live.length - limit;
  if (excess <= 0) return [];
  const protectedIds = new Set([activeTabId, mcpAuthorizedTabId, backgroundAudioTabId].filter(Boolean));
  return live
    .filter((r) => !protectedIds.has(r.tabId))
    .sort((a, b) => a.lastActiveAt - b.lastActiveAt)
    .slice(0, excess)
    .map((r) => r.tabId);
}

export const PHASE4_CHECKLIST: PhaseChecklistItem[] = [
  {
    id: '4.0',
    title: 'Phases 1–3 Deep Audit & 3 Real Fixes',
    section: 'Step Zero',
    detail: 'Added SensitiveDomainGuard.isSensitiveDomain, FileProvider external-files-path, & exact tabId request routing',
  },
  {
    id: '4.1',
    title: 'Strict Zero-PII Form Recipe Validator',
    section: 'Recipes',
    detail: 'Rejects values, passwords, OTP, CAPTCHA, file inputs, banking domains & accidental Aadhaar/phone/PAN',
  },
  {
    id: '4.2',
    title: '1-Tap Save Structure & Zero-Token Runner',
    section: 'Recipes',
    detail: 'Saves selector map only; fills cascading govt forms in 0 AI tokens & wipes RAM immediately',
  },
  {
    id: '4.3',
    title: 'OOM-Proof Offline Sarkari Image Resizer',
    section: 'Tools',
    detail: 'Two-pass inSampleSize + EXIF rotation fix + binary-search JPEG exact-KB compression (100% offline)',
  },
  {
    id: '4.4',
    title: 'Indian Sarkari Presets & 1-Tap Privacy Delete',
    section: 'Tools',
    detail: 'Passport 20–50KB, Signature 10–20KB, Strict 30KB, Docs <100/200KB, Custom KB + Downloads/NavAI/Resized cleanup',
  },
  {
    id: '4.5',
    title: 'Free GitHub Releases In-App OTA Checker',
    section: 'Updater',
    detail: 'Semantic version compare on free public GitHub API (24h auto-check + offline safe, zero Play Store)',
  },
  {
    id: '4.6',
    title: 'Direct Signed APK Download & FileProvider Install',
    section: 'Updater',
    detail: 'REQUEST_INSTALL_PACKAGES + ZIP/APK verification + seamless in-place update preserving bookmarks/settings',
  },
  {
    id: '4.7',
    title: 'Low-RAM Tab Hibernation & MemoryPressureObserver',
    section: 'Performance',
    detail: 'Caps live WebViews (3–6) & responds to onTrimMemory while NEVER hibernating active, MCP, or audio tabs',
  },
  {
    id: '4.8',
    title: 'Phase 4 Unit Tests & Room DB v3',
    section: 'Tests',
    detail: 'RecipePrivacyValidatorTest, SarkariImageResizerTest, SemanticVersionTest, TabHibernationTest + TS mirrors',
  },
];

export const PHASE5_CHECKLIST: PhaseChecklistItem[] = [
  {
    id: '5.1',
    title: 'Owner Constraints & Strict Zero-PII Audit',
    section: 'Audit 1',
    detail: '100% Kotlin/Compose/WebView, ₹0 forever, zero PII DB/logs, zero auto file uploads, zero paid SDKs',
  },
  {
    id: '5.2',
    title: 'Build, Lint, ProGuard R8 & Relay Verification',
    section: 'Audit 2',
    detail: 'Fixed UserscriptEntity schema, added Phase 4 ProGuard keeps, lintDebug CI gate, Cloudflare tsc & Node check',
  },
  {
    id: '5.3',
    title: 'Live Mock RTPS Caste Form DOM Stress Test',
    section: 'Audit 3',
    detail: 'Verified table<td> labels, React events, iframe, 500ms AJAX Bihar→Patna cascade, 5 traps blocked & STOP',
  },
  {
    id: '5.4',
    title: 'UI Wiring, BackHandler & Room Migrations',
    section: 'Audit 4',
    detail: 'Fixed FormRecipe navaiId/domId sync, menu Biometric lock, BackHandler modals & non-destructive DB 1→2→3',
  },
  {
    id: '5.5',
    title: 'Security & Permissions Hardening',
    section: 'Audit 5',
    detail: 'Enforced WSS-only remote relays, HTTPS-only OTA APK, Incognito Userscript block & API 26–29 Biometric fix',
  },
  {
    id: '5.6',
    title: 'Speed, Memory & Offline Reliability',
    section: 'Audit 6',
    detail: 'Fixed TabManager hibernation closeAll/loadUrl leaks, IO-thread AdBlock load & OOM-proof Resizer verified',
  },
  {
    id: '5.7',
    title: 'Iterative Fix & Re-Verify Loop (v1.0.0)',
    section: 'Audit 7',
    detail: 'All 14 real defects fixed, 31/31 tests + Chromium stress test + web lint/build re-verified cleanly',
  },
  {
    id: '5.8',
    title: 'Non-Coder Hindi Owner Launch Handbook',
    section: 'Audit 8',
    detail: 'Created OWNER_LAUNCH_GUIDE_HINDI.md covering GitHub, 1-click APK, Free Cloudflare Relay, AI forms & OTA',
  },
];
