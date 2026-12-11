import React, { useState } from 'react';
import { CheckCircle2, Code2, Copy, Check, FileCode2, ShieldCheck, Smartphone } from 'lucide-react';
import {
  DEFAULT_ANDROID_WEBVIEW_UA,
  buildDesktopUserAgent,
  sanitizeMobileUserAgent,
} from '../core/urlUtils';
import { BrowserTab } from '../core/tabManager';
import { PHASE1_CHECKLIST, PHASE2_CHECKLIST } from '../data/portalPages';
import { PHASE3_CHECKLIST } from '../core/phase3Engine';
import { PHASE4_CHECKLIST, PHASE5_CHECKLIST } from '../core/phase4Engine';

import ownerLaunchGuideMd from '../../OWNER_LAUNCH_GUIDE_HINDI.md?raw';
import proguardRulesPro from '../../app/proguard-rules.pro?raw';
import workflowYml from '../../.github/workflows/build-apk.yml?raw';
import recipeValidatorKt from '../../app/src/main/java/com/navai/browser/recipes/RecipePrivacyValidator.kt?raw';
import imageResizerKt from '../../app/src/main/java/com/navai/browser/tools/SarkariImageResizer.kt?raw';
import otaUpdaterKt from '../../app/src/main/java/com/navai/browser/updater/OtaUpdateChecker.kt?raw';
import tabHibernationKt from '../../app/src/main/java/com/navai/browser/performance/TabHibernationManager.kt?raw';
import adBlockEngineKt from '../../app/src/main/java/com/navai/browser/adblock/AdBlockEngine.kt?raw';
import mcpRelayTs from '../../mcp-relay-cloudflare/src/index.ts?raw';
import domBridgeJs from '../../app/src/main/assets/js/navai_dom_bridge.js?raw';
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

const SOURCE_FILES = [
  { id: 'hindi-guide', path: 'OWNER_LAUNCH_GUIDE_HINDI.md', label: 'Hindi Launch Guide', content: ownerLaunchGuideMd },
  { id: 'bridge', path: 'app/src/main/assets/js/navai_dom_bridge.js', label: 'navai_dom_bridge.js', content: domBridgeJs },
  { id: 'proguard', path: 'app/proguard-rules.pro', label: 'proguard-rules.pro', content: proguardRulesPro },
  { id: 'recipe', path: 'app/.../recipes/RecipePrivacyValidator.kt', label: 'RecipePrivacyValidator.kt', content: recipeValidatorKt },
  { id: 'resizer', path: 'app/.../tools/SarkariImageResizer.kt', label: 'SarkariImageResizer.kt', content: imageResizerKt },
  { id: 'ota', path: 'app/.../updater/OtaUpdateChecker.kt', label: 'OtaUpdateChecker.kt', content: otaUpdaterKt },
  { id: 'hibernate', path: 'app/.../performance/TabHibernationManager.kt', label: 'TabHibernationManager.kt', content: tabHibernationKt },
  { id: 'adblock', path: 'app/.../adblock/AdBlockEngine.kt', label: 'AdBlockEngine.kt', content: adBlockEngineKt },
  { id: 'relay', path: 'mcp-relay-cloudflare/src/index.ts', label: 'Cloudflare MCP Relay', content: mcpRelayTs },
  { id: 'activity', path: 'app/.../MainActivity.kt', label: 'MainActivity.kt', content: mainActivityKt },
  { id: 'ci', path: '.github/workflows/build-apk.yml', label: 'GitHub CI Builder', content: workflowYml },
  { id: 'checklist', path: 'MASTER_CHECKLIST.md', label: 'Master Checklist', content: masterChecklistMd },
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
  const [checklistPhase, setChecklistPhase] = useState<'phase5' | 'phase4' | 'phase3' | 'phase2' | 'phase1'>('phase5');
  const [copiedId, setCopiedId] = useState<string | null>(null);

  const selectedFile = SOURCE_FILES.find((f) => f.id === selectedFileId) ?? SOURCE_FILES[0];
  const effectiveUa = activeTab.isDesktopMode
    ? buildDesktopUserAgent(DEFAULT_ANDROID_WEBVIEW_UA)
    : sanitizeMobileUserAgent(DEFAULT_ANDROID_WEBVIEW_UA);

  const activeChecklist =
    checklistPhase === 'phase5'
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
          { id: 'overview' as const, label: 'v1.0.0 Audit Checklist' },
          { id: 'code' as const, label: 'Android Kotlin & CI' },
          { id: 'guide' as const, label: 'Hindi APK & OTA Guide' },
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
              NavAI Browser v1.0.0 — Production Ready Mobile Browser
            </h1>
            <p className="text-sm text-slate-600 dark:text-slate-400 leading-relaxed max-w-2xl">
              Pure Kotlin + Jetpack Compose Material 3 + Native Android System WebView. Fully audited across all 5 Phases with Zero-PII privacy, Live AI MCP &amp; Zero-MCP mode, Zero-Token Form Recipes, Offline Sarkari Photo Resizer, AdBlock, Biometric Privacy Vault, Tab Hibernation, and Free GitHub Direct-APK OTA updates.
            </p>
            <p className="text-xs text-slate-500 dark:text-slate-400 font-mono tabular-nums">
              com.navai.browser · v1.0.0 (code 5) · minSdk 26 · targetSdk 35 · ₹0 Free Forever
            </p>
          </div>

          {/* Live Engine State Mirror */}
          <div className="p-4 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0B0F17] space-y-3">
            <div className="flex items-center justify-between gap-2 flex-wrap">
              <h2 className="text-sm font-bold text-slate-900 dark:text-white flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />
                Active WebView, Recipes &amp; Shield Session
              </h2>
              <span className="text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                {blockedAdsTotal} Ads Blocked · {bookmarkCount} Bookmarks · {historyCount} History · 0 PII
              </span>
            </div>

            <div className="space-y-1.5">
              <p className="text-xs font-semibold text-slate-700 dark:text-slate-300">
                Active User-Agent ({activeTab.isDesktopMode ? 'Desktop Chrome' : 'Sanitized Mobile Chrome — "; wv)" stripped'})
              </p>
              <code className="block p-2.5 rounded-xl bg-slate-50 dark:bg-black border border-slate-200/80 dark:border-slate-800 text-[11px] text-slate-700 dark:text-slate-300 break-all">
                {effectiveUa}
              </code>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-1 text-xs">
              <div>
                <p className="text-slate-500 dark:text-slate-400">Session Mode</p>
                <p className="font-semibold text-slate-900 dark:text-white mt-0.5">
                  {activeTab.isIncognito ? 'Strict Private (FLAG_SECURE)' : 'Normal Tab · Hibernation Ready'}
                </p>
              </div>
              <div>
                <p className="text-slate-500 dark:text-slate-400">Phase 4 Power Tools</p>
                <p className="font-semibold text-slate-900 dark:text-white mt-0.5">
                  0-Token Recipes · Resizer · OTA
                </p>
              </div>
              <div>
                <p className="text-slate-500 dark:text-slate-400">Hard Safety Shields</p>
                <p className="font-semibold text-slate-900 dark:text-white mt-0.5">
                  Zero-PII · Banking Block · Offline
                </p>
              </div>
            </div>
          </div>

          {/* Phases 1-5 Master Checklist Switcher */}
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2 flex-wrap">
              <div className="flex flex-wrap items-center gap-1 p-1 rounded-xl bg-slate-100 dark:bg-slate-900 border border-slate-200 dark:border-slate-800">
                {[
                  { id: 'phase5' as const, label: 'Phase 5: Audit (8/8)' },
                  { id: 'phase4' as const, label: 'Phase 4: Tools (9/9)' },
                  { id: 'phase3' as const, label: 'Phase 3: Quetta (10/10)' },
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
                v1.0.0 Production Ready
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

      {/* SECTION 2: REAL ANDROID KOTLIN & CI SOURCE VIEWER */}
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

      {/* SECTION 3: HINDI + ENGLISH ZERO-ANDROID-STUDIO APK & FREE GITHUB OTA GUIDE */}
      {activeSection === 'guide' && (
        <div className="space-y-4">
          <div className="p-5 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#0B0F17] space-y-4">
            <div className="flex items-center gap-2.5">
              <Smartphone className="w-5 h-5 text-[#0088A8] dark:text-[#00D4FF]" />
              <h2 className="text-base font-bold text-slate-900 dark:text-white">
                बिना Android Studio और बिना Play Store के v1.0.0 APK और फ्री OTA अपडेट के 4 स्टेप
              </h2>
            </div>

            <ol className="space-y-3.5 text-sm text-slate-700 dark:text-slate-300">
              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  01. GitHub Repo बनाएं और BrandConfig.kt में अपना Username डालें
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  <code className="font-mono">app/.../core/BrandConfig.kt</code> में <code className="font-mono">GITHUB_OWNER</code> और <code className="font-mono">GITHUB_REPO</code> में अपना GitHub यूज़रनेम लिखें ताकि इन-ऐप फ्री OTA ऑटो-अपडेटर सीधे आपके GitHub Releases से नया APK चेक कर सके।
                </p>
              </li>

              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  02. GitHub Actions में 1 क्लिक से Signed Release APK बनवाएं
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  <strong>Actions</strong> टैब → <strong>Build NavAI Browser Android APK</strong> चुनें। पहले सभी Unit Tests (<code className="font-mono">testDebugUnitTest</code>) और Lint (<code className="font-mono">lintDebug</code>) पास होंगे, फिर <code className="font-mono">NavAI-Browser-v1.0.0-android.apk</code> तैयार होगा।
                </p>
              </li>

              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  03. 5 मिनट में फ्री Cloudflare MCP Relay चालू करें (या Zero-MCP चुनें)
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  <code className="font-mono">mcp-relay-cloudflare/</code> में <code className="font-mono">npx wrangler deploy</code> चलाकर ₹0 WSS Relay URL पाएँ — या बिना Relay के <strong>Free Copy-Paste AI Mode</strong> सीधे ChatGPT/Gemini/Sarvam के साथ चलाएँ।
                </p>
              </li>

              <li className="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/60 border border-slate-200/70 dark:border-slate-800">
                <p className="font-bold text-slate-900 dark:text-white">
                  04. भविष्य के अपडेट के लिए बस GitHub Tag (v1.0.1) पुश करें
                </p>
                <p className="text-xs mt-1 leading-relaxed">
                  <code className="font-mono">v*</code> टैग पुश करते ही GitHub Actions ऑटोमैटिक नया Signed APK पब्लिश करेगा। पूरी 5-स्टेप नॉन-कोडर हैंडबुक <code className="font-mono">OWNER_LAUNCH_GUIDE_HINDI.md</code> में पढ़ें।
                </p>
              </li>
            </ol>
          </div>
        </div>
      )}
    </div>
  );
};
