import React, { useState } from 'react';
import {
  ArrowLeft,
  BookOpen,
  Download,
  Fingerprint,
  Languages,
  Lock,
  Pause,
  PictureInPicture2,
  Play,
  PlayCircle,
  Plus,
  RefreshCw,
  Shield,
  Square,
  Trash2,
  Volume2,
  X,
  ArrowUpDown,
} from 'lucide-react';
import {
  DetectedWebMedia,
  WebUserscript,
  extractNormalizedHost,
  isSafeGovernmentDomain,
} from '../core/phase3Engine';
import { BookmarkItem, DownloadItem } from '../data/portalPages';
import { extractDisplayHost, isHomeUrl } from '../core/urlUtils';

interface ShieldAndMediaModalProps {
  open: boolean;
  currentUrl: string;
  adBlockEnabled: boolean;
  pausedSites: string[];
  tabBlockedCount: number;
  totalBlockedCount: number;
  loadedRuleCount: number;
  detectedMedia: DetectedWebMedia[];
  onToggleGlobalAdBlock: (enabled: boolean) => void;
  onToggleSitePause: (host: string) => void;
  onRefreshFilters: () => void;
  onDownloadMedia: (media: DetectedWebMedia, toPrivateVault: boolean) => void;
  onOpenPip: (media?: DetectedWebMedia) => void;
  onClose: () => void;
}

export const ShieldAndMediaModal: React.FC<ShieldAndMediaModalProps> = ({
  open,
  currentUrl,
  adBlockEnabled,
  pausedSites,
  tabBlockedCount,
  totalBlockedCount,
  loadedRuleCount,
  detectedMedia,
  onToggleGlobalAdBlock,
  onToggleSitePause,
  onRefreshFilters,
  onDownloadMedia,
  onOpenPip,
  onClose,
}) => {
  if (!open) return null;

  const isWeb = !isHomeUrl(currentUrl);
  const host = extractNormalizedHost(currentUrl) || extractDisplayHost(currentUrl);
  const isGovt = isWeb && isSafeGovernmentDomain(host);
  const isPaused = isWeb && pausedSites.includes(host);

  return (
    <div className="absolute inset-0 z-30 bg-black/55 flex items-end justify-center p-2">
      <div
        role="dialog"
        aria-label="NavAI Shield and Media Sniffer"
        className="w-full max-h-[86%] overflow-y-auto rounded-2xl bg-white dark:bg-[#0F172A] text-slate-900 dark:text-slate-100 p-4 shadow-xl space-y-3"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Shield className={`w-5 h-5 ${adBlockEnabled && !isPaused ? 'text-emerald-500' : 'opacity-50'}`} />
            <div>
              <h3 className="text-sm font-bold leading-tight">NavAI Shield &amp; Media</h3>
              <p className="text-[11px] opacity-70 truncate max-w-[230px]">
                {isWeb ? host : 'Offline Protection Ready'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Shield and Media sheet"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-500/15"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Live Stats */}
        <div className="grid grid-cols-3 gap-2 p-2.5 rounded-xl bg-slate-100 dark:bg-slate-800/70 text-center">
          <div>
            <p className="text-base font-bold text-emerald-600 dark:text-emerald-400 tabular-nums">{tabBlockedCount}</p>
            <p className="text-[10px] opacity-70">This Page</p>
          </div>
          <div>
            <p className="text-base font-bold text-[#0088A8] dark:text-[#00D4FF] tabular-nums">{totalBlockedCount}</p>
            <p className="text-[10px] opacity-70">Session Total</p>
          </div>
          <div>
            <p className="text-base font-bold tabular-nums">{loadedRuleCount}</p>
            <p className="text-[10px] opacity-70">Offline Rules</p>
          </div>
        </div>

        {isGovt && (
          <p className="text-[11px] text-emerald-700 dark:text-emerald-400 bg-emerald-500/10 border border-emerald-500/30 rounded-xl p-2.5">
            Safe Govt Portal Mode active: <strong>.gov.in / .nic.in</strong> sites are auto-whitelisted so login, OTP &amp; downloads never break.
          </p>
        )}

        <div className="space-y-2 text-xs">
          <div className="flex items-center justify-between gap-2 py-1">
            <div>
              <p className="font-semibold">Offline Ad &amp; Tracker Shield</p>
              <p className="text-[11px] opacity-65">O(1) HashSet blocking (&lt;0.2ms) + cosmetic hiding</p>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={adBlockEnabled}
              aria-label="Toggle Global AdBlock"
              onClick={() => onToggleGlobalAdBlock(!adBlockEnabled)}
              className={`w-10 h-6 rounded-full transition-colors p-0.5 shrink-0 ${
                adBlockEnabled ? 'bg-emerald-500' : 'bg-slate-300 dark:bg-slate-700'
              }`}
            >
              <span
                className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                  adBlockEnabled ? 'translate-x-4' : 'translate-x-0'
                }`}
              />
            </button>
          </div>

          {isWeb && !isGovt && (
            <div className="flex items-center justify-between gap-2 py-1 border-t border-slate-200/70 dark:border-slate-800">
              <div>
                <p className="font-semibold">Pause Shield on {host}</p>
                <p className="text-[11px] opacity-65">Per-site allowlist toggle</p>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={isPaused}
                aria-label={`Pause shield on ${host}`}
                onClick={() => onToggleSitePause(host)}
                className={`w-10 h-6 rounded-full transition-colors p-0.5 shrink-0 ${
                  isPaused ? 'bg-amber-500' : 'bg-slate-300 dark:bg-slate-700'
                }`}
              >
                <span
                  className={`block w-5 h-5 rounded-full bg-white transition-transform ${
                    isPaused ? 'translate-x-4' : 'translate-x-0'
                  }`}
                />
              </button>
            </div>
          )}

          <button
            type="button"
            onClick={onRefreshFilters}
            className="w-full py-2 px-3 rounded-xl border border-slate-300 dark:border-slate-700 text-xs font-semibold flex items-center justify-center gap-1.5 hover:bg-slate-500/10"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Refresh Free Filter List (Cached Offline)
          </button>
        </div>

        {/* Media Sniffer */}
        <div className="pt-2 border-t border-slate-200 dark:border-slate-800 space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <h4 className="text-xs font-bold flex items-center gap-1.5">
              <PlayCircle className="w-4 h-4 text-[#0088A8] dark:text-[#00D4FF]" />
              Detected Media ({detectedMedia.length})
            </h4>
            {isWeb && (
              <button
                type="button"
                onClick={() => {
                  onOpenPip(detectedMedia[0]);
                  onClose();
                }}
                className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-[#0B132B] dark:bg-[#00D4FF] text-white dark:text-[#0B132B] text-[11px] font-semibold"
              >
                <PictureInPicture2 className="w-3.5 h-3.5" />
                Floating PiP
              </button>
            )}
          </div>

          {detectedMedia.length === 0 ? (
            <p className="text-[11px] opacity-70">
              Open any article or video portal (e.g. Wikipedia or RTPS) to sniff MP4 / WebM / MP3 / unencrypted HLS (.m3u8) streams. DRM streams are skipped safely.
            </p>
          ) : (
            <div className="space-y-2">
              {detectedMedia.map((media) => (
                <div
                  key={media.id}
                  className="p-2.5 rounded-xl border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/60 space-y-2"
                >
                  <div>
                    <p className="text-xs font-semibold truncate">{media.title}</p>
                    <p className="text-[10.5px] opacity-70">
                      {media.qualityLabel} · {media.sizeLabel} · {media.isHls ? 'Max-3-Thread HLS Stitch' : 'Direct Stream'}
                    </p>
                  </div>
                  <div className="grid grid-cols-2 gap-1.5">
                    <button
                      type="button"
                      onClick={() => onDownloadMedia(media, false)}
                      className="py-1.5 px-2 rounded-lg bg-[#0B132B] text-white text-[11px] font-semibold flex items-center justify-center gap-1"
                    >
                      <Download className="w-3 h-3" />
                      Download
                    </button>
                    <button
                      type="button"
                      onClick={() => onDownloadMedia(media, true)}
                      className="py-1.5 px-2 rounded-lg border border-slate-300 dark:border-slate-700 text-[11px] font-semibold flex items-center justify-center gap-1"
                    >
                      <Lock className="w-3 h-3" />
                      Private Vault
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

interface PrivacyVaultPanelProps {
  privacyLockEnabled: boolean;
  blockScreenshotsInPrivate: boolean;
  autoClearOnExit: boolean;
  isUnlocked: boolean;
  privateBookmarks: BookmarkItem[];
  privateDownloads: DownloadItem[];
  onUnlock: () => void;
  onTogglePrivacyLock: (v: boolean) => void;
  onToggleBlockScreenshots: (v: boolean) => void;
  onToggleAutoClear: (v: boolean) => void;
  onOpenPrivateUrl: (url: string) => void;
  onDeletePrivateBookmark: (id: string) => void;
  onDeletePrivateDownload: (id: string) => void;
  onPanicClear: (items: string[]) => void;
  onBack: () => void;
}

export const PrivacyVaultPanel: React.FC<PrivacyVaultPanelProps> = ({
  privacyLockEnabled,
  blockScreenshotsInPrivate,
  autoClearOnExit,
  isUnlocked,
  privateBookmarks,
  privateDownloads,
  onUnlock,
  onTogglePrivacyLock,
  onToggleBlockScreenshots,
  onToggleAutoClear,
  onOpenPrivateUrl,
  onDeletePrivateBookmark,
  onDeletePrivateDownload,
  onPanicClear,
  onBack,
}) => {
  const [selectedClear, setSelectedClear] = useState<Record<string, boolean>>({
    History: true,
    Cookies: true,
    Cache: true,
    'Web Storage': true,
    'Form Cache': true,
  });

  return (
    <div className="p-4 space-y-4">
      <div className="flex items-center gap-2 pb-2 border-b border-slate-200 dark:border-slate-800">
        <button
          type="button"
          onClick={onBack}
          aria-label="Back to browser"
          className="w-9 h-9 flex items-center justify-center rounded-xl hover:bg-slate-500/10"
        >
          <ArrowLeft className="w-4 h-4" />
        </button>
        <h3 className="text-sm font-bold">Privacy Vault &amp; Cleaner</h3>
      </div>

      <p className="text-[11px] p-2.5 rounded-xl bg-slate-100 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 leading-relaxed">
        <strong>Zero-PII Vault:</strong> Protects ONLY Private Tabs, Private Bookmarks, and Private Media (<code className="font-mono">.nomedia</code>). Never stores Aadhaar, PAN, or personal profiles.
      </p>

      <div className="space-y-2 text-xs">
        {[
          { label: 'Biometric / PIN Vault Lock', checked: privacyLockEnabled, onToggle: () => onTogglePrivacyLock(!privacyLockEnabled) },
          { label: 'Block Screenshots (FLAG_SECURE)', checked: blockScreenshotsInPrivate, onToggle: () => onToggleBlockScreenshots(!blockScreenshotsInPrivate) },
          { label: 'Auto-Clear Cache & Cookies on Exit', checked: autoClearOnExit, onToggle: () => onToggleAutoClear(!autoClearOnExit) },
        ].map((row) => (
          <div key={row.label} className="flex items-center justify-between py-1">
            <span className="font-medium">{row.label}</span>
            <button
              type="button"
              role="switch"
              aria-checked={row.checked}
              aria-label={row.label}
              onClick={row.onToggle}
              className={`w-10 h-6 rounded-full transition-colors p-0.5 ${
                row.checked ? 'bg-[#0088A8]' : 'bg-slate-300 dark:bg-slate-700'
              }`}
            >
              <span className={`block w-5 h-5 rounded-full bg-white transition-transform ${row.checked ? 'translate-x-4' : 'translate-x-0'}`} />
            </button>
          </div>
        ))}
      </div>

      {privacyLockEnabled && !isUnlocked ? (
        <div className="p-5 rounded-2xl border border-slate-200 dark:border-slate-800 text-center space-y-2.5 bg-slate-50 dark:bg-slate-900/70">
          <Fingerprint className="w-10 h-10 mx-auto text-[#0088A8] dark:text-[#00D4FF]" />
          <p className="text-xs font-bold">Private Bookmarks &amp; Media Locked</p>
          <p className="text-[11px] opacity-70">Authenticate with Biometric / Device PIN to unlock.</p>
          <button
            type="button"
            onClick={onUnlock}
            className="px-4 py-2 rounded-xl bg-[#0B132B] dark:bg-[#00D4FF] text-white dark:text-[#0B132B] text-xs font-bold"
          >
            Unlock with Biometric / PIN
          </button>
        </div>
      ) : (
        <div className="space-y-3">
          <div>
            <p className="text-xs font-bold mb-1">Private Bookmarks ({privateBookmarks.length})</p>
            {privateBookmarks.length === 0 ? (
              <p className="text-[11px] opacity-65">Save any site via Menu → Save to Private Vault.</p>
            ) : (
              <div className="divide-y divide-slate-200/70 dark:divide-slate-800">
                {privateBookmarks.map((bm) => (
                  <div key={bm.id} className="py-2 flex items-center justify-between gap-2">
                    <button type="button" onClick={() => onOpenPrivateUrl(bm.url)} className="text-left flex-1 min-w-0">
                      <p className="text-xs font-semibold truncate">{bm.title}</p>
                      <p className="text-[10.5px] opacity-65 font-mono truncate">{extractDisplayHost(bm.url)}</p>
                    </button>
                    <button type="button" onClick={() => onDeletePrivateBookmark(bm.id)} aria-label="Delete private bookmark" className="p-1.5 text-red-500">
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div>
            <p className="text-xs font-bold mb-1">Private Media (.nomedia) ({privateDownloads.length})</p>
            {privateDownloads.length === 0 ? (
              <p className="text-[11px] opacity-65">Use Shield &amp; Media → Private Vault to save hidden videos.</p>
            ) : (
              <div className="divide-y divide-slate-200/70 dark:divide-slate-800">
                {privateDownloads.map((dl) => (
                  <div key={dl.id} className="py-2 flex items-center justify-between gap-2">
                    <div className="min-w-0 flex-1">
                      <p className="text-xs font-semibold truncate">{dl.fileName}</p>
                      <p className="text-[10.5px] opacity-65">Hidden from Gallery · {dl.sizeLabel}</p>
                    </div>
                    <button type="button" onClick={() => onDeletePrivateDownload(dl.id)} aria-label="Delete private download" className="p-1.5 text-red-500">
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {/* 1-Tap Selectable Panic Cleaner */}
      <div className="pt-2 border-t border-slate-200 dark:border-slate-800 space-y-2">
        <p className="text-xs font-bold text-red-600 dark:text-red-400">1-Tap Panic Cleaner</p>
        <div className="grid grid-cols-2 gap-1.5 text-xs">
          {Object.entries(selectedClear).map(([label, checked]) => (
            <label key={label} className="flex items-center gap-1.5 cursor-pointer">
              <input
                type="checkbox"
                checked={checked}
                onChange={(e) => setSelectedClear((prev) => ({ ...prev, [label]: e.target.checked }))}
              />
              <span>{label}</span>
            </label>
          ))}
        </div>
        <button
          type="button"
          onClick={() => onPanicClear(Object.keys(selectedClear).filter((k) => selectedClear[k]))}
          className="w-full py-2.5 rounded-xl bg-red-600 hover:bg-red-700 text-white text-xs font-bold"
        >
          Clear Selected Data Now
        </button>
      </div>
    </div>
  );
};

interface PluginsAndScriptsPanelProps {
  isOnWebPage: boolean;
  readerModeActive: boolean;
  readerTheme: 'light' | 'sepia' | 'dark';
  readerFontSize: number;
  translatorLang: 'orig' | 'hi' | 'en';
  ttsSpeaking: boolean;
  ttsRate: number;
  autoScrollActive: boolean;
  userscripts: WebUserscript[];
  onToggleReaderMode: () => void;
  onReaderThemeChange: (theme: 'light' | 'sepia' | 'dark') => void;
  onReaderFontSizeChange: (size: number) => void;
  onTranslate: (lang: 'orig' | 'hi' | 'en') => void;
  onStartTts: (lang: 'hi-IN' | 'en-IN') => void;
  onStopTts: () => void;
  onTtsRateChange: (rate: number) => void;
  onToggleAutoScroll: () => void;
  onToggleUserscript: (id: string) => void;
  onAddUserscript: (rawSource: string) => void;
  onDeleteUserscript: (id: string) => void;
  onBack: () => void;
}

export const PluginsAndScriptsPanel: React.FC<PluginsAndScriptsPanelProps> = ({
  isOnWebPage,
  readerModeActive,
  readerTheme,
  readerFontSize,
  translatorLang,
  ttsSpeaking,
  ttsRate,
  autoScrollActive,
  userscripts,
  onToggleReaderMode,
  onReaderThemeChange,
  onReaderFontSizeChange,
  onTranslate,
  onStartTts,
  onStopTts,
  onTtsRateChange,
  onToggleAutoScroll,
  onToggleUserscript,
  onAddUserscript,
  onDeleteUserscript,
  onBack,
}) => {
  const [showAdd, setShowAdd] = useState(false);
  const [scriptSource, setScriptSource] = useState(
    `// ==UserScript==\n// @name         Custom Reading Helper\n// @description  Highlights headings on Wikipedia\n// @match        https://*.wikipedia.org/*\n// @run-at       document-end\n// ==/UserScript==\nconsole.log('NavAI script active');`
  );

  return (
    <div className="p-4 space-y-4">
      <div className="flex items-center gap-2 pb-2 border-b border-slate-200 dark:border-slate-800">
        <button type="button" onClick={onBack} aria-label="Back to browser" className="w-9 h-9 flex items-center justify-center rounded-xl hover:bg-slate-500/10">
          <ArrowLeft className="w-4 h-4" />
        </button>
        <h3 className="text-sm font-bold">Plugins &amp; Userscripts</h3>
      </div>

      {/* 1. Reader Mode */}
      <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 space-y-2 text-xs">
        <div className="flex items-center justify-between">
          <span className="font-bold flex items-center gap-1.5">
            <BookOpen className="w-4 h-4 text-[#0088A8]" /> 1. Reader Mode
          </span>
          <button
            type="button"
            disabled={!isOnWebPage}
            onClick={() => {
              onToggleReaderMode();
              onBack();
            }}
            className={`px-2.5 py-1 rounded-lg text-[11px] font-bold disabled:opacity-40 ${
              readerModeActive ? 'bg-emerald-600 text-white' : 'bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B]'
            }`}
          >
            {readerModeActive ? 'Exit Reader' : 'Enable'}
          </button>
        </div>
        <div className="flex gap-1.5">
          {(['light', 'sepia', 'dark'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => onReaderThemeChange(t)}
              className={`flex-1 py-1 rounded-lg border text-[11px] font-medium ${
                readerTheme === t ? 'bg-[#0B132B] text-white border-[#0B132B] dark:bg-[#00D4FF] dark:text-[#0B132B]' : 'border-slate-300 dark:border-slate-700'
              }`}
            >
              {t === 'dark' ? 'OLED' : t[0].toUpperCase() + t.slice(1)}
            </button>
          ))}
        </div>
        <label className="block text-[11px]">
          Font Size: {readerFontSize}px
          <input
            type="range"
            min={14}
            max={24}
            value={readerFontSize}
            onChange={(e) => onReaderFontSizeChange(Number(e.target.value))}
            className="w-full mt-1"
          />
        </label>
      </div>

      {/* 2. Hindi <-> English Translator */}
      <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 space-y-2 text-xs">
        <span className="font-bold flex items-center gap-1.5">
          <Languages className="w-4 h-4 text-[#0088A8]" /> 2. Hindi ↔ English Translator
        </span>
        <div className="grid grid-cols-3 gap-1.5">
          <button
            type="button"
            disabled={!isOnWebPage}
            onClick={() => {
              onTranslate('hi');
              onBack();
            }}
            className={`py-1.5 rounded-lg text-[11px] font-semibold disabled:opacity-40 ${
              translatorLang === 'hi' ? 'bg-emerald-600 text-white' : 'border border-slate-300 dark:border-slate-700'
            }`}
          >
            हिंदी में पढ़ें
          </button>
          <button
            type="button"
            disabled={!isOnWebPage}
            onClick={() => {
              onTranslate('en');
              onBack();
            }}
            className={`py-1.5 rounded-lg text-[11px] font-semibold disabled:opacity-40 ${
              translatorLang === 'en' ? 'bg-emerald-600 text-white' : 'border border-slate-300 dark:border-slate-700'
            }`}
          >
            English
          </button>
          <button
            type="button"
            disabled={!isOnWebPage || translatorLang === 'orig'}
            onClick={() => {
              onTranslate('orig');
              onBack();
            }}
            className="py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 text-[11px] font-semibold disabled:opacity-40"
          >
            Restore
          </button>
        </div>
      </div>

      {/* 3. Offline TTS Audio Reader */}
      <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 space-y-2 text-xs">
        <div className="flex items-center justify-between">
          <span className="font-bold flex items-center gap-1.5">
            <Volume2 className="w-4 h-4 text-[#0088A8]" /> 3. Audio Reader (TTS)
          </span>
          <span className="text-[11px] font-mono opacity-70">{ttsRate}x</span>
        </div>
        <div className="flex gap-1.5">
          <button
            type="button"
            disabled={!isOnWebPage}
            onClick={() => onStartTts('hi-IN')}
            className="flex-1 py-1.5 rounded-lg bg-[#0B132B] text-white text-[11px] font-semibold flex items-center justify-center gap-1 disabled:opacity-40"
          >
            <Play className="w-3 h-3" /> Hindi
          </button>
          <button
            type="button"
            disabled={!isOnWebPage}
            onClick={() => onStartTts('en-IN')}
            className="flex-1 py-1.5 rounded-lg bg-[#0B132B] text-white text-[11px] font-semibold flex items-center justify-center gap-1 disabled:opacity-40"
          >
            <Play className="w-3 h-3" /> English
          </button>
          {ttsSpeaking && (
            <button
              type="button"
              onClick={onStopTts}
              className="px-2.5 py-1.5 rounded-lg bg-red-600 text-white text-[11px] font-semibold flex items-center gap-1"
            >
              <Square className="w-3 h-3 fill-current" /> Stop
            </button>
          )}
        </div>
        <div className="flex gap-1">
          {[0.75, 1.0, 1.25, 1.5, 2.0].map((r) => (
            <button
              key={r}
              type="button"
              onClick={() => onTtsRateChange(r)}
              className={`flex-1 py-1 rounded-md border text-[10.5px] ${
                ttsRate === r ? 'bg-[#0088A8] text-white border-[#0088A8]' : 'border-slate-300 dark:border-slate-700'
              }`}
            >
              {r}x
            </button>
          ))}
        </div>
      </div>

      {/* 4. Smooth Auto-Scroll */}
      <div className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 flex items-center justify-between text-xs">
        <span className="font-bold flex items-center gap-1.5">
          <ArrowUpDown className="w-4 h-4 text-[#0088A8]" /> 4. Smooth Auto-Scroll
        </span>
        <button
          type="button"
          disabled={!isOnWebPage}
          onClick={() => {
            onToggleAutoScroll();
            onBack();
          }}
          className={`px-3 py-1.5 rounded-lg text-[11px] font-bold disabled:opacity-40 flex items-center gap-1 ${
            autoScrollActive ? 'bg-red-600 text-white' : 'bg-[#0B132B] text-white dark:bg-[#00D4FF] dark:text-[#0B132B]'
          }`}
        >
          {autoScrollActive ? <Pause className="w-3 h-3" /> : <Play className="w-3 h-3" />}
          {autoScrollActive ? 'Stop' : 'Start'}
        </button>
      </div>

      {/* Userscripts */}
      <div className="pt-2 border-t border-slate-200 dark:border-slate-800 space-y-2">
        <div className="flex items-center justify-between">
          <p className="text-xs font-bold">Userscripts (.user.js)</p>
          <button
            type="button"
            onClick={() => setShowAdd((v) => !v)}
            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-[#0B132B] dark:bg-[#00D4FF] text-white dark:text-[#0B132B] text-[11px] font-bold"
          >
            <Plus className="w-3 h-3" /> Add Script
          </button>
        </div>

        <p className="text-[10.5px] opacity-75">
          Never injected on banking, payment, UPI, or UIDAI auth domains.
        </p>

        {showAdd && (
          <div className="space-y-1.5 p-2.5 rounded-xl bg-slate-100 dark:bg-slate-900 border border-slate-200 dark:border-slate-800">
            <textarea
              rows={5}
              value={scriptSource}
              onChange={(e) => setScriptSource(e.target.value)}
              className="w-full p-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-[10.5px] font-mono outline-none"
            />
            <button
              type="button"
              onClick={() => {
                onAddUserscript(scriptSource);
                setShowAdd(false);
              }}
              className="w-full py-1.5 rounded-lg bg-emerald-600 text-white text-xs font-bold"
            >
              Save .user.js Script
            </button>
          </div>
        )}

        <div className="divide-y divide-slate-200/70 dark:divide-slate-800">
          {userscripts.map((s) => (
            <div key={s.id} className="py-2 flex items-center justify-between gap-2 text-xs">
              <div className="min-w-0 flex-1">
                <p className="font-semibold truncate">{s.name}</p>
                <p className="text-[10.5px] opacity-65 truncate">{s.description}</p>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  role="switch"
                  aria-checked={s.enabled}
                  aria-label={`Toggle ${s.name}`}
                  onClick={() => onToggleUserscript(s.id)}
                  className={`w-9 h-5 rounded-full p-0.5 transition-colors ${
                    s.enabled ? 'bg-emerald-500' : 'bg-slate-300 dark:bg-slate-700'
                  }`}
                >
                  <span className={`block w-4 h-4 rounded-full bg-white transition-transform ${s.enabled ? 'translate-x-4' : 'translate-x-0'}`} />
                </button>
                {!s.isBuiltIn && (
                  <button type="button" onClick={() => onDeleteUserscript(s.id)} aria-label={`Delete ${s.name}`} className="p-1 text-red-500">
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
