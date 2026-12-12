import React, { useState } from 'react';
import { CheckCircle2, Code2, Copy, Check, FileCode2, ShieldCheck, Smartphone } from 'lucide-react';
import {
  BRAND_CONFIG,
  DEFAULT_ANDROID_WEBVIEW_UA,
  buildDesktopUserAgent,
  sanitizeMobileUserAgent,
} from '../core/urlUtils';
import { BrowserTab } from '../core/tabManager';
import { PHASE1_CHECKLIST, PHASE2_CHECKLIST } from '../data/portalPages';
import { PHASE3_CHECKLIST } from '../core/phase3Engine';
import { PHASE4_CHECKLIST, PHASE5_CHECKLIST } from '../core/phase4Engine';

import ownerLaunchGuideMd from '../../OWNER_LAUNCH_GUIDE_HINDI.md?raw';
import deviceBridgeDoTs from '../../mcp-bridge-cloudflare/src/deviceBridgeDo.ts?raw';
import aiConnectorsScreenKt from '../../app/src/main/java/com/navai/browser/ui/mcp/AiConnectorsScreen.kt?raw';
import bottomAddressBarKt from '../../app/src/main/java/com/navai/browser/ui/BottomAddressBar.kt?raw';
import settingsScreenKt from '../../app/src/main/java/com/navai/browser/ui/SettingsScreen.kt?raw';
import domBridgeJs from '../../app/src/main/assets/js/navai_dom_bridge.js?raw';
import proguardRulesPro from '../../app/proguard-rules.pro?raw';
import workflowYml from '../../.github/workflows/build-apk.yml?raw';
import mainActivityKt from '../../app/src/main/java/com/navai/browser/MainActivity.kt?raw';
import masterChecklistMd from '../../MASTER_CHECKLIST.md?raw';

export type CompanionSection = 'overview' | 'code' | 'guide';

interface AndroidCompanionPanelProps {
  activeSection: CompanionSection;
  onSectionChange: (section: CompanionSection) => void;
  activeTab: BrowserTab;
  historyCount: number;
  bookmarkCount: number;
  blockedAdsTotal: number;
}

const V120_CHECKLIST = [
  {
    id: '1',
    section: 'NextGenEra AI Bridge',
    title: 'Zero-Firebase Cloudflare SQLite DO + WebSocket Hibernation',
    detail: 'Permanent Connectors, OAuth 2.1 (PKCE + Basic/Post Secret), Token Rotation & Instant Terminate (401)',
  },
  {
    id: '2',
    section: 'Sarvam AI Native',
    title: 'Sarvam Custom REST API (/api/v1/browser/*) + OpenAPI 3.1.0',
    detail: '1-click /openapi.json import with 10 unified multi-page browser tools & Bearer Token auth',
  },
  {
    id: '3',
    section: 'Multi-Page DOM Engine',
    title: '10-Tool Batch Workflow + Cascading AJAX + Hard Safety Shields',
    detail: 'Auto-pauses on CAPTCHA, OTP, File/Photo Uploads & Final Submit with pulsing green highlight',
  },
  {
    id: '4',
    section: 'Quetta Cyan-Blue UI',
    title: 'Direct Inline Address Bar + 7-Engine Switcher (Zero Popup)',
    detail: 'Cyan-sky-blue status bar, native swipe-back navigation, zero Video/Booklist/Extensions bloat',
  },
  {
    id: '5',
    section: 'RTPS Bihar & Govt Fix',
    title: 'Sanitized Chrome UA + ServicePlus Popups + SSL Challenge',
    detail: 'Fixes ServiceOnline Bihar, NIC modals, 3rd-party cookies, and multi-window government forms',
  },
  {
    id: '6',
    section: 'Deep Settings & Hub',
    title: '10 Quetta Settings Sub-Screens + Favorites Export/Import JSON',
    detail: 'Privacy Guard, Lock Access, Delete Specific Data, Accessibility, Advanced Bridge & About',
  },
];

const SOURCE_FILES = [
  { id: 'bridge-do', path: 'mcp-bridge-cloudflare/src/deviceBridgeDo.ts', label: 'Cloudflare SQLite Bridge', content: deviceBridgeDoTs },
  { id: 'ai-connectors', path: 'app/.../ui/mcp/AiConnectorsScreen.kt', label: 'AiConnectorsScreen.kt', content: aiConnectorsScreenKt },
  { id: 'dom-bridge', path: 'app/src/main/assets/js/navai_dom_bridge.js', label: 'navai_dom_bridge.js', content: domBridgeJs },
  { id: 'address-bar', path: 'app/.../ui/BottomAddressBar.kt', label: 'BottomAddressBar.kt', content: bottomAddressBarKt },
  { id: 'settings', path: 'app/.../ui/SettingsScreen.kt', label: 'SettingsScreen.kt', content: settingsScreenKt },
  { id: 'activity', path: 'app/.../MainActivity.kt', label: 'MainActivity.kt', content: mainActivityKt },
  { id: 'proguard', path: 'app/proguard-rules.pro', label: 'proguard-rules.pro', content: proguardRulesPro },
  { id: 'ci', path: '.github/workflows/build-apk.yml', label: 'GitHub CI Builder', content: workflowYml },
  { id: 'checklist', path: 'MASTER_CHECKLIST.md', label: 'Master Checklist', content: masterChecklistMd },
  { id: 'hindi-guide', path: 'OWNER_LAUNCH_GUIDE_HINDI.md', label: 'Hindi Launch Guide', content: ownerLaunchGuideMd },
];

export const AndroidCompanionPanel: React.FC<AndroidCompanionPanelProps> = ({
  activeSection,
  onSectionChange,
  activeTab,
  historyCount,
  bookmarkCount,
  blockedAdsTotal,
}) => {
  const [selectedFileId, setSelectedFileId] = useState(SOURCE_FILES[0].id);
  const [checklistPhase, setChecklistPhase] = useState<'v120' | 'phase5' | 'phase4' | 'phase3' | 'phase2' | 'phase1'>('v120');
  const [copiedId, setCopiedId] = useState<string | null>(null);

  const selectedFile = SOURCE_FILES.find((f) => f.id === selectedFileId) ?? SOURCE_FILES[0];
  const effectiveUa = activeTab.isDesktopMode
    ? buildDesktopUserAgent(DEFAULT_ANDROID_WEBVIEW_UA)
    : sanitizeMobileUserAgent(DEFAULT_ANDROID_WEBVIEW_UA);

  const activeChecklist =
    checklistPhase === 'v120'
      ? V120_CHECKLIST
      : checklistPhase === 'phase5'
        ? PHASE5_CHECKLIST
        : checklistPhase === 'phase4'
          ? PHASE4_CHECKLIST
          : checklistPhase === 'phase3'
            ? PHASE3_CHECKLIST
            : checklistPhase === 'phase2'
              ? PHASE2_CHECKLIST
              : PHASE1_CHECKLIST;

  const copyFile = () => {
    navigator.clipboard?.writeText(selectedFile.content);
    setCopiedId(selectedFile.id);
    window.setTimeout(() => setCopiedId(null), 1600);
  };

  return (
    <div className="flex flex-col h-full space-y-6">
      {/* Segmented Section Switcher (Mobile/Tablet only; desktop uses Top Bar) */}
      <div className="md:hidden flex items-center gap-1 p-1 rounded-xl bg-slate-100 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 w-fit max-w-full overflow-x-auto">
        {[
          { id: 'overview' as const, label: 'v1.2.0 Audit Checklist' },
          { id: 'code' as const, label: 'Android Kotlin & Bridge' },
          { id: 'guide' as const, label: 'Hindi APK & Bridge Guide' },
        ].map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => onSectionChange(tab.id)}
            className={`px-3.5 py-2 text-xs font-semibold rounded-lg whitespace-nowrap transition-colors ${
              activeSection === tab.id
                ? 'bg-white dark:bg-slate-800 text-slate-900 dark:text-white shadow-xs'
                : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* SECTION 1: ENGINE INSPECTOR & CHECKLIST */}
      {activeSection === 'overview' && (
        <div className="space-y-6">
          <div className="space-y-2">
            <h1 className="text-2xl lg:text-3xl font-bold tracking-tight text-slate-900 dark:text-white text-balance">
              NavAI Browser v{BRAND_CONFIG.versionName} — NextGenEra AI Connectors &amp; Quetta Cyan-Blue Engine
            </h1>
            <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed max-w-2xl">
              Pure Kotlin + Jetpack Compose Material 3 + Native Android System WebView. Features Zero-Firebase Permanent AI Connectors (MCP + OAuth 2.1 + Sarvam AI Custom REST API &amp; OpenAPI 3.1.0), 10-tool multi-page DOM engine, RTPS Bihar compatibility, direct inline 7-engine search bar, native swipe-back navigation, and Zero-PII privacy.
            </p>
            <p className="text-xs text-slate-500 dark:text-slate-400 font-mono tabular-nums">
              {BRAND_CONFIG.applicationId} · v{BRAND_CONFIG.versionName} (code {BRAND_CONFIG.versionCode}) · 0% Firebase · Built by Pravej Ahmad
            </p>
          </div>

          {/* Live Engine State Mirror */}
          <div className="p-4 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0B0F17] space-y-3">
            <div className="flex items-center justify-between gap-2 flex-wrap">
              <h2 className="text-sm font-bold text-slate-900 dark:text-white flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />
                Active WebView, AI Connectors &amp; Shield Session
              </h2>
              <span className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                {blockedAdsTotal} Ads Blocked · {bookmarkCount} Favorites · {historyCount} History · 0 PII
              </span>
            </div>

            <div className="space-y-1.5">
              <p className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                Active User-Agent ({activeTab.isDesktopMode ? 'Desktop Chrome' : 'Sanitized Mobile Chrome — "; wv)" stripped for RTPS Bihar'})
              </p>
              <code className="block p-2.5 rounded-xl bg-slate-50 dark:bg-black border border-slate-200/80 dark:border-slate-800 text-[11px] text-slate-700 dark:text-slate-300 break-all">
                {effectiveUa}
              </code>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-1 text-xs">
              <div>
                <p className="text-slate-500 dark:text-slate-400">AI Bridge</p>
                <p className="font-semibold text-slate-900 dark:text-white mt-0.5">
                  MCP + OAuth 2.1 + Sarvam API
                </p>
              </div>
              <div>
                <p className="text-slate-500 dark:text-slate-400">Browser Engine</p>
                <p className="font-semibold text-slate-900 dark:text-white mt-0.5">
                  {activeTab.isIncognito ? 'Private (FLAG_SECURE)' : '7 Engines · Swipe-Back'}
                </p>
              </div>
              <div>
                <p className="text-slate-500 dark:text-slate-400">Hard Safety Shields</p>
                <p className="font-semibold text-slate-900 dark:text-white mt-0.5">
                  Zero-PII · Manual Upload/Submit
                </p>
              </div>
            </div>
          </div>

          {/* Master Checklist Switcher */}
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2 flex-wrap">
              <div className="flex flex-wrap items-center gap-1 p-1 rounded-xl bg-slate-100 dark:bg-slate-900 border border-slate-200 dark:border-slate-800">
                {[
                  { id: 'v120' as const, label: 'v1.2.0 Upgrade (6/6)' },
                  { id: 'phase5' as const, label: 'Phase 5: Audit (8/8)' },
                  { id: 'phase4' as const, label: 'Phase 4: Tools (9/9)' },
                  { id: 'phase3' as const, label: 'Phase 3: Core Shield (10/10)' },
                  { id: 'phase2' as const, label: 'Phase 2: AI MCP (12/12)' },
                  { id: 'phase1' as const, label: 'Phase 1: Core (14/14)' },
                ].map((p) => (
                  <button
                    key={p.id}
                    type="button"
                    onClick={() => setChecklistPhase(p.id)}
                    className={`px-3 py-1.5 text-xs font-semibold rounded-lg transition-colors ${
                      checklistPhase === p.id
                        ? 'bg-white dark:bg-slate-800 text-slate-900 dark:text-white shadow-xs'
                        : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-white'
                    }`}
                  >
                    {p.label}
                  </button>
                ))}
              </div>
              <span className="text-xs text-emerald-700 dark:text-emerald-400 font-semibold">
                v1.2.0 Production Ready
              </span>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
              {activeChecklist.map((item) => (
                <div
                  key={item.id}
                  className="p-3 rounded-xl border border-slate-200/90 dark:border-slate-800 bg-white dark:bg-[#0B0F17] flex items-start gap-2.5"
                >
                  <CheckCircle2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
                  <div className="min-w-0">
                    <p className="text-xs font-semibold text-slate-900 dark:text-white leading-snug">
                      {item.id}. {item.title}
                    </p>
                    <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-0.5">
                      {item.section} · {item.detail}
                    </p>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* SECTION 2: REAL ANDROID KOTLIN & CLOUDFLARE BRIDGE SOURCE VIEWER */}
      {activeSection === 'code' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-1.5">
            {SOURCE_FILES.map((file) => (
              <button
                key={file.id}
                type="button"
                onClick={() => setSelectedFileId(file.id)}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
                  selectedFileId === file.id
                    ? 'bg-[#0B132B] text-white border-[#0B132B] dark:bg-[#00D4FF] dark:text-[#0B132B] dark:border-[#00D4FF]'
                    : 'bg-white dark:bg-[#0B0F17] text-slate-700 dark:text-slate-300 border-slate-200 dark:border-slate-800 hover:border-slate-400'
                }`}
              >
                <FileCode2 className="w-3.5 h-3.5" />
                {file.label}
              </button>
            ))}
          </div>

          <div className="rounded-2xl border border-slate-200 dark:border-slate-800 overflow-hidden bg-[#0B132B] text-slate-100">
            <div className="flex items-center justify-between px-4 py-2.5 border-b border-slate-800 bg-[#080E20]">
              <span className="text-xs font-mono text-sky-300 flex items-center gap-2">
                <Code2 className="w-4 h-4" />
                {selectedFile.path}
              </span>
              <button
                type="button"
                onClick={copyFile}
                className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-slate-800 hover:bg-slate-700 text-xs font-medium text-white transition-colors"
              >
                {copiedId === selectedFile.id ? (
                  <>
                    <Check className="w-3.5 h-3.5 text-emerald-400" />
                    Copied
                  </>
                ) : (
                  <>
                    <Copy className="w-3.5 h-3.5" />
                    Copy File
                  </>
                )}
              </button>
            </div>
            <pre className="p-4 text-[11px] leading-relaxed overflow-auto max-h-[540px] font-mono text-slate-200">
              <code>{selectedFile.content}</code>
            </pre>
          </div>
        </div>
      )}

      {/* SECTION 3: HINDI + ENGLISH ZERO-ANDROID-STUDIO APK & CLOUDFLARE BRIDGE GUIDE */}
      {activeSection === 'guide' && (
        <div className="space-y-4">
          <div className="p-5 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0B0F17] space-y-4">
            <div className="flex items-center gap-2.5">
              <Smartphone className="w-5 h-5 text-[#0088A8] dark:text-[#00D4FF]" />
              <h2 className="text-base font-bold text-slate-900 dark:text-white">
                बिना Android Studio और 0% Firebase के v1.2.0 APK + Cloudflare AI Bridge सेटअप
              </h2>
            </div>

            <ol className="space-y-3.5 text-sm text-slate-700 dark:text-slate-300">
              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  01. ₹0 फ्री Cloudflare SQLite AI Bridge डिप्लॉय करें (1 बार)
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  <code className="font-mono">mcp-bridge-cloudflare/</code> फ़ोल्डर में <code className="font-mono">npx wrangler deploy</code> चलाएँ। आपको आपका परमानेंट URL (जैसे <code className="font-mono">https://navai-bridge.&lt;user&gt;.workers.dev</code>) मिलेगा। यह 0% Firebase और WebSocket Hibernation के साथ फ्री चलता है।
                </p>
              </li>

              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  02. BrandConfig.kt में अपना Bridge URL और GitHub Repo अपडेट करें
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  <code className="font-mono">app/.../core/BrandConfig.kt</code> में <code className="font-mono">DEFAULT_MCP_BRIDGE_URL</code> और <code className="font-mono">GITHUB_OWNER</code> सेट करें — फिर यूज़र को कभी भी कोई सर्वर URL नहीं डालना पड़ेगा!
                </p>
              </li>

              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  03. GitHub Actions से 1 क्लिक में NavAI-Browser-v1.2.0.apk बनवाएँ
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  GitHub <strong>Actions</strong> टैब → <strong>Build NavAI Browser Android APK</strong> चुनें। सभी 52+ Unit Tests और Lint पास होने के बाद <code className="font-mono">v1.2.0 (versionCode 7)</code> APK डाउनलोड करें।
                </p>
              </li>

              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  04. Sarvam AI, ChatGPT, Claude, Gemini में 1 बार लिंक सेव करें
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  ब्राउज़र में <strong>AI Connectors</strong> खोलें → <strong>Generate Permanent Connector</strong> दबाएँ → 7 कॉपी-रेडी फील्ड्स (MCP URL, OAuth Client ID &amp; Secret, Direct Link, Bearer Token, Sarvam OpenAPI 3.1 Spec) सेव करें और <strong>Terminate</strong> दबाने तक लाइव काम करें।
                </p>
              </li>
            </ol>
          </div>
        </div>
      )}
    </div>
  );
};
