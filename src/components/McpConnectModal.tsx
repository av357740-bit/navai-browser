import React, { useState } from 'react';
import {
  Check,
  CheckCircle2,
  ClipboardCopy,
  Hand,
  Link2,
  Play,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  Square,
  Upload,
  X,
} from 'lucide-react';
import {
  BIHAR_CASCADE_DATA,
  SafetyPauseReason,
  evaluateTabMcpAccess,
} from '../core/mcpGuard';

export interface RtpsFormState {
  applicantName: string;
  fatherName: string;
  dob: string;
  state: string;
  district: string;
  block: string;
  photoName: string;
  captcha: string;
  declaration: boolean;
  submittedMessage: string | null;
}

export interface WebMcpState {
  connected: boolean;
  relayUrl: string;
  pairingCode: string;
  mcpEndpointUrl: string;
  authorizedTabId: string | null;
  liveActionMessage: string;
  activeFieldId: string | null;
  humanPause: {
    reason: SafetyPauseReason;
    message: string;
    fieldId?: string;
  } | null;
  blockedReason: string | null;
  isSimulating: boolean;
}

export const SAMPLE_ZERO_MCP_JSON = JSON.stringify(
  {
    actions: [
      { type: 'fill', id: 'applicantName', label: 'Applicant Name', value: 'Aarav Kumar' },
      { type: 'fill', id: 'fatherName', label: 'Father Name', value: 'Rajesh Prasad' },
      { type: 'fill', id: 'dob', label: 'Date of Birth', value: '2001-05-14' },
      { type: 'select', id: 'state', option: 'Bihar' },
      { type: 'select', id: 'district', option: 'Patna' },
      { type: 'select', id: 'block', option: 'Phulwari Sharif' },
      { type: 'fill', id: 'photoUpload', fieldType: 'file', value: '/sdcard/photo.jpg' },
      { type: 'click', id: 'final_submit', label: 'Final Submit' },
    ],
  },
  null,
  2
);

interface RtpsInteractiveFormProps {
  form: RtpsFormState;
  activeFieldId: string | null;
  humanPauseFieldId?: string;
  forceDark: boolean;
  onChange: (patch: Partial<RtpsFormState>) => void;
  onOpenMcpSheet: () => void;
  onAttemptFinalSubmit: () => void;
}

export const RtpsInteractiveForm: React.FC<RtpsInteractiveFormProps> = ({
  form,
  activeFieldId,
  humanPauseFieldId,
  forceDark,
  onChange,
  onOpenMcpSheet,
  onAttemptFinalSubmit,
}) => {
  const districts = form.state ? BIHAR_CASCADE_DATA.districtsByState[form.state] ?? [] : [];
  const blocks = form.district ? BIHAR_CASCADE_DATA.blocksByDistrict[form.district] ?? [] : [];

  const ringFor = (fieldId: string) => {
    if (humanPauseFieldId === fieldId) {
      return 'ring-2 ring-emerald-500 bg-emerald-500/10 border-emerald-500';
    }
    if (activeFieldId === fieldId) {
      return 'ring-2 ring-cyan-500 bg-cyan-500/10 border-cyan-500';
    }
    return forceDark
      ? 'border-slate-700 bg-[#0F172A] text-slate-100'
      : 'border-slate-300 bg-white text-slate-900';
  };

  return (
    <div
      data-testid="rtps-live-form"
      className={`p-3.5 rounded-xl border space-y-3 ${
        forceDark ? 'bg-[#121826] border-slate-800' : 'bg-slate-50 border-slate-200'
      }`}
    >
      <div className="flex items-center justify-between gap-2">
        <div>
          <p className="text-xs font-bold">Bihar RTPS Caste Form (Interactive Demo)</p>
          <p className="text-[11px] opacity-70">Cascading AJAX State → District → Block</p>
        </div>
        <button
          type="button"
          onClick={onOpenMcpSheet}
          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-[#0088A8] text-white text-[11px] font-semibold hover:bg-[#00738F] transition-colors shrink-0"
        >
          <Sparkles className="w-3 h-3" />
          Connect AI
        </button>
      </div>

      <div className="space-y-2 text-xs">
        <div>
          <label htmlFor="rtps-applicantName" className="block text-[11px] font-medium opacity-80 mb-0.5">
            Applicant Full Name (आवेदक का नाम)
          </label>
          <input
            id="rtps-applicantName"
            type="text"
            value={form.applicantName}
            onChange={(e) => onChange({ applicantName: e.target.value })}
            placeholder="e.g. Aarav Kumar"
            className={`w-full h-8 px-2.5 rounded-lg border text-xs outline-none transition-all ${ringFor('applicantName')}`}
          />
        </div>

        <div className="grid grid-cols-2 gap-2">
          <div>
            <label htmlFor="rtps-fatherName" className="block text-[11px] font-medium opacity-80 mb-0.5">
              Father&apos;s Name
            </label>
            <input
              id="rtps-fatherName"
              type="text"
              value={form.fatherName}
              onChange={(e) => onChange({ fatherName: e.target.value })}
              placeholder="Father's name"
              className={`w-full h-8 px-2 rounded-lg border text-xs outline-none transition-all ${ringFor('fatherName')}`}
            />
          </div>
          <div>
            <label htmlFor="rtps-dob" className="block text-[11px] font-medium opacity-80 mb-0.5">
              Date of Birth
            </label>
            <input
              id="rtps-dob"
              type="date"
              value={form.dob}
              onChange={(e) => onChange({ dob: e.target.value })}
              className={`w-full h-8 px-2 rounded-lg border text-xs outline-none transition-all ${ringFor('dob')}`}
            />
          </div>
        </div>

        {/* Cascading AJAX Dropdowns */}
        <div className="grid grid-cols-3 gap-1.5">
          <div>
            <label htmlFor="rtps-state" className="block text-[11px] font-medium opacity-80 mb-0.5">
              State (राज्य)
            </label>
            <select
              id="rtps-state"
              value={form.state}
              onChange={(e) => onChange({ state: e.target.value, district: '', block: '' })}
              className={`w-full h-8 px-1.5 rounded-lg border text-[11px] outline-none transition-all ${ringFor('state')}`}
            >
              <option value="">-- State --</option>
              {BIHAR_CASCADE_DATA.states.map((st) => (
                <option key={st} value={st}>
                  {st}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="rtps-district" className="block text-[11px] font-medium opacity-80 mb-0.5">
              District (जिला)
            </label>
            <select
              id="rtps-district"
              value={form.district}
              disabled={!form.state}
              onChange={(e) => onChange({ district: e.target.value, block: '' })}
              className={`w-full h-8 px-1.5 rounded-lg border text-[11px] outline-none transition-all disabled:opacity-50 ${ringFor('district')}`}
            >
              <option value="">-- District --</option>
              {districts.map((dist) => (
                <option key={dist} value={dist}>
                  {dist}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="rtps-block" className="block text-[11px] font-medium opacity-80 mb-0.5">
              Block (प्रखंड)
            </label>
            <select
              id="rtps-block"
              value={form.block}
              disabled={!form.district}
              onChange={(e) => onChange({ block: e.target.value })}
              className={`w-full h-8 px-1.5 rounded-lg border text-[11px] outline-none transition-all disabled:opacity-50 ${ringFor('block')}`}
            >
              <option value="">-- Block --</option>
              {blocks.map((blk) => (
                <option key={blk} value={blk}>
                  {blk}
                </option>
              ))}
            </select>
          </div>
        </div>

        {/* Manual File Upload (AI NEVER automates) */}
        <div
          id="rtps-photoUpload"
          className={`p-2.5 rounded-lg border transition-all ${
            humanPauseFieldId === 'photoUpload'
              ? 'ring-2 ring-emerald-500 border-emerald-500 bg-emerald-500/10'
              : forceDark
                ? 'border-slate-700 bg-slate-900/60'
                : 'border-sky-200 bg-sky-50/70'
          }`}
        >
          <div className="flex items-center justify-between gap-2">
            <span className="text-[11px] font-semibold flex items-center gap-1">
              <Upload className="w-3 h-3 text-[#0088A8]" />
              Passport Photo (Manual Upload Only)
            </span>
            <label className="px-2.5 py-1 rounded-md bg-[#0B132B] text-white text-[11px] font-medium cursor-pointer hover:bg-[#162347]">
              Choose File
              <input
                type="file"
                className="sr-only"
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  onChange({ photoName: file ? file.name : '' });
                }}
              />
            </label>
          </div>
          <p className="text-[10.5px] opacity-75 mt-1">
            {form.photoName
              ? `Selected manually: ${form.photoName}`
              : 'Safety Shield: AI always pauses here so only you pick files.'}
          </p>
        </div>

        {/* Manual CAPTCHA */}
        <div className="grid grid-cols-2 gap-2 items-end">
          <div>
            <label htmlFor="rtps-captcha" className="block text-[11px] font-medium opacity-80 mb-0.5">
              Security CAPTCHA (7X4K9)
            </label>
            <input
              id="rtps-captcha"
              type="text"
              value={form.captcha}
              onChange={(e) => onChange({ captcha: e.target.value })}
              placeholder="Manual only"
              className={`w-full h-8 px-2 rounded-lg border text-xs outline-none ${ringFor('captcha')}`}
            />
          </div>
          <button
            type="button"
            onClick={onAttemptFinalSubmit}
            className={`h-8 px-3 rounded-lg text-xs font-semibold transition-all ${
              humanPauseFieldId === 'final_submit'
                ? 'bg-emerald-600 text-white ring-2 ring-emerald-400'
                : 'bg-emerald-700 hover:bg-emerald-800 text-white'
            }`}
          >
            Final Submit (Manual)
          </button>
        </div>

        {form.submittedMessage && (
          <p className="text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
            {form.submittedMessage}
          </p>
        )}
      </div>
    </div>
  );
};

interface McpLiveBarProps {
  mcp: WebMcpState;
  onOpenModal: () => void;
  onResumeHuman: () => void;
  onEmergencyStop: () => void;
}

export const McpOverlays: React.FC<McpLiveBarProps> = ({
  mcp,
  onOpenModal,
  onResumeHuman,
  onEmergencyStop,
}) => {
  if (mcp.humanPause) {
    return (
      <div
        data-testid="mcp-human-pause-banner"
        className="mx-2 mb-1.5 p-3 rounded-2xl bg-[#05291E] border border-emerald-400/70 text-emerald-50 shadow-lg space-y-2 shrink-0"
      >
        <div className="flex items-center gap-1.5 text-[11px] font-bold text-emerald-300">
          <Hand className="w-3.5 h-3.5 shrink-0" />
          <span>आपकी बारी (Human Action) · {mcp.humanPause.reason}</span>
        </div>
        <p className="text-[11px] leading-relaxed text-emerald-50/95">{mcp.humanPause.message}</p>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onResumeHuman}
            className="flex-1 flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl bg-emerald-500 hover:bg-emerald-400 text-[#032319] text-xs font-bold transition-colors"
          >
            <CheckCircle2 className="w-3.5 h-3.5" />
            मैंने कर दिया — Resume AI
          </button>
          <button
            type="button"
            onClick={onEmergencyStop}
            className="flex items-center justify-center gap-1 py-2 px-3 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs font-bold transition-colors"
          >
            <Square className="w-3 h-3 fill-current" />
            STOP
          </button>
        </div>
      </div>
    );
  }

  if (!mcp.connected && !mcp.isSimulating) return null;

  return (
    <div
      data-testid="mcp-live-overlay"
      className="mx-2 mb-1.5 px-3 py-2 rounded-2xl bg-[#091524] border border-cyan-500/60 text-slate-100 shadow-lg flex items-center gap-2 shrink-0"
    >
      <span className="w-2 h-2 rounded-full bg-cyan-400 shrink-0" />
      <button
        type="button"
        onClick={onOpenModal}
        className="flex-1 min-w-0 text-left text-[11px] font-medium truncate hover:underline"
      >
        {mcp.liveActionMessage || `AI MCP Connected · Code ${mcp.pairingCode}`}
      </button>
      <button
        type="button"
        onClick={onEmergencyStop}
        data-testid="mcp-emergency-stop"
        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-red-600 hover:bg-red-500 text-white text-[11px] font-bold shrink-0"
      >
        <Square className="w-2.5 h-2.5 fill-current" />
        STOP
      </button>
    </div>
  );
};

interface McpConnectModalProps {
  open: boolean;
  activeTabUrl: string;
  activeTabIncognito: boolean;
  isOnRtpsForm: boolean;
  mcp: WebMcpState;
  customBlockedDomains: string[];
  onClose: () => void;
  onConnectRelay: (relayUrl: string) => void;
  onRunLiveDemo: () => void;
  onEmergencyStop: () => void;
  onCopyFormPrompt: () => void;
  onExecuteZeroMcpJson: (rawJson: string) => void;
  onAddBlockedDomain: (domain: string) => void;
  onRemoveBlockedDomain: (domain: string) => void;
  onOpenRtpsForm: () => void;
}

export const McpConnectModal: React.FC<McpConnectModalProps> = ({
  open,
  activeTabUrl,
  activeTabIncognito,
  isOnRtpsForm,
  mcp,
  customBlockedDomains,
  onClose,
  onConnectRelay,
  onRunLiveDemo,
  onEmergencyStop,
  onCopyFormPrompt,
  onExecuteZeroMcpJson,
  onAddBlockedDomain,
  onRemoveBlockedDomain,
  onOpenRtpsForm,
}) => {
  const [tab, setTab] = useState<'live' | 'zeromcp'>('live');
  const [selectedPreset, setSelectedPreset] = useState('Sarvam AI');
  const [connectorLabel, setConnectorLabel] = useState('Sarvam AI Agent');
  const [revealSecrets, setRevealSecrets] = useState(false);
  const [zeroJsonInput, setZeroJsonInput] = useState(SAMPLE_ZERO_MCP_JSON);
  const [newDomain, setNewDomain] = useState('');
  const [copiedField, setCopiedField] = useState<string | null>(null);
  const [rotatedCount, setRotatedCount] = useState(0);

  if (!open) return null;

  const guard = evaluateTabMcpAccess(activeTabUrl, activeTabIncognito, customBlockedDomains);
  const bridgeOrigin = (mcp.relayUrl || 'https://navai-bridge.workers.dev').replace(/\/+$/, '');
  const bearerToken = mcp.connected
    ? `navai_live_dev88a9_${(mcp.pairingCode || 'LIVE99').toLowerCase()}f4c2${rotatedCount}a9b`
    : '';
  const oauthClientId = mcp.connected ? `navai_cid_dev88a9_${(mcp.pairingCode || 'LIVE99').toLowerCase()}01` : '';
  const oauthClientSecret = mcp.connected ? `navai_csec_9e3b4a1c${rotatedCount}d8f7e6a5` : '';

  const copyValue = (label: string, val: string) => {
    navigator.clipboard?.writeText(val);
    setCopiedField(label);
    window.setTimeout(() => setCopiedField(null), 1500);
  };

  return (
    <div className="absolute inset-0 z-30 bg-black/55 flex items-end justify-center p-2">
      <div
        role="dialog"
        aria-label="AI Connectors and Live Bridge"
        className="w-full max-h-[88%] overflow-y-auto rounded-2xl bg-white dark:bg-[#0F172A] text-slate-900 dark:text-slate-100 p-4 shadow-xl space-y-3"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Sparkles className="w-4 h-4 text-[#0096C7] dark:text-[#00D4FF]" />
            <div>
              <h3 className="text-sm font-bold leading-tight">AI Connectors &amp; Live Bridge</h3>
              <p className="text-[11px] opacity-70">Permanent MCP · OAuth 2.1 · Sarvam Custom API · 0% Firebase</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close AI Connectors sheet"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-500/15"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Mode Switcher */}
        <div className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-slate-100 dark:bg-slate-800/80">
          <button
            type="button"
            onClick={() => setTab('live')}
            className={`py-1.5 text-xs font-semibold rounded-lg transition-colors ${
              tab === 'live'
                ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                : 'opacity-70'
            }`}
          >
            Live AI Connectors
          </button>
          <button
            type="button"
            onClick={() => setTab('zeromcp')}
            className={`py-1.5 text-xs font-semibold rounded-lg transition-colors ${
              tab === 'zeromcp'
                ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
                : 'opacity-70'
            }`}
          >
            Free Copy-Paste AI
          </button>
        </div>

        {/* Safety Shield Warning Banner */}
        {(!guard.allowed || mcp.blockedReason) && (
          <div
            data-testid="mcp-safety-blocked"
            className="p-2.5 rounded-xl bg-red-500/10 border border-red-500/40 flex items-start gap-2 text-xs text-red-700 dark:text-red-300"
          >
            <ShieldAlert className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{mcp.blockedReason || guard.reason}</span>
          </div>
        )}

        {tab === 'live' ? (
          <div className="space-y-3">
            {/* Preset Selector Chips */}
            <div className="space-y-2">
              <div className="flex flex-wrap gap-1.5">
                {['Sarvam AI', 'ChatGPT', 'Claude', 'Gemini', 'Cursor'].map((preset) => (
                  <button
                    key={preset}
                    type="button"
                    onClick={() => {
                      setSelectedPreset(preset);
                      setConnectorLabel(`${preset} Connector`);
                    }}
                    className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold border transition-colors ${
                      selectedPreset === preset
                        ? 'bg-[#0088A8] text-white border-[#0088A8]'
                        : 'border-slate-300 dark:border-slate-700 opacity-80 hover:opacity-100'
                    }`}
                  >
                    {preset}
                  </button>
                ))}
              </div>
              <input
                aria-label="Connector Name"
                type="text"
                value={connectorLabel}
                onChange={(e) => setConnectorLabel(e.target.value)}
                placeholder="Connector label (e.g. Sarvam AI Agent)"
                className="w-full h-9 px-2.5 rounded-xl border border-slate-300 dark:border-slate-700 bg-transparent text-xs outline-none"
              />
            </div>

            <div className="flex gap-2">
              {mcp.connected ? (
                <button
                  type="button"
                  onClick={onEmergencyStop}
                  className="flex-1 py-2 px-3 rounded-xl bg-red-600 hover:bg-red-500 text-white text-xs font-bold flex items-center justify-center gap-1.5"
                >
                  <Square className="w-3.5 h-3.5 fill-current" />
                  Terminate Connector (401)
                </button>
              ) : (
                <button
                  type="button"
                  disabled={!guard.allowed}
                  onClick={() => onConnectRelay(bridgeOrigin)}
                  className="flex-1 py-2 px-3 rounded-xl bg-[#0088A8] hover:bg-[#00738F] text-white text-xs font-bold flex items-center justify-center gap-1.5 disabled:opacity-40"
                >
                  <Link2 className="w-3.5 h-3.5" />
                  Generate Permanent Connector
                </button>
              )}
            </div>

            {mcp.connected && (
              <div className="p-3 rounded-xl border border-cyan-500/40 bg-cyan-500/5 space-y-2">
                <div className="flex items-center justify-between text-xs gap-2">
                  <span className="inline-flex items-center gap-1.5 font-bold text-emerald-600 dark:text-emerald-400">
                    <span className="w-2 h-2 rounded-full bg-emerald-500" />
                    CONNECTION LIVE · {connectorLabel}
                  </span>
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => setRotatedCount((c) => c + 1)}
                      className="text-[11px] font-semibold text-[#0088A8] dark:text-[#00D4FF] hover:underline"
                    >
                      Rotate
                    </button>
                    <button
                      type="button"
                      onClick={() => setRevealSecrets((r) => !r)}
                      className="text-[11px] font-semibold opacity-80 hover:underline"
                    >
                      {revealSecrets ? 'Hide' : 'Reveal'}
                    </button>
                  </div>
                </div>

                {/* 7 NextGenEra Copy-Ready Credentials */}
                <div className="space-y-1.5">
                  {[
                    { k: '1. Custom Name', v: connectorLabel, shown: connectorLabel },
                    { k: '2. Remote MCP URL', v: `${bridgeOrigin}/api/mcp`, shown: `${bridgeOrigin}/api/mcp` },
                    { k: '3. OAuth Client ID', v: oauthClientId, shown: oauthClientId },
                    {
                      k: '4. OAuth Client Secret',
                      v: oauthClientSecret,
                      shown: revealSecrets ? oauthClientSecret : 'navai_csec_••••••••••••',
                    },
                    {
                      k: '5. Direct Full Link (?key=)',
                      v: `${bridgeOrigin}/api/mcp?key=${bearerToken}`,
                      shown: revealSecrets ? `${bridgeOrigin}/api/mcp?key=${bearerToken}` : `${bridgeOrigin}/api/mcp?key=••••`,
                    },
                    {
                      k: '6. Permanent Bearer Token',
                      v: bearerToken,
                      shown: revealSecrets ? bearerToken : `${bearerToken.slice(0, 14)}••••${bearerToken.slice(-4)}`,
                    },
                    {
                      k: '7. Sarvam OpenAPI 3.1 Spec URL',
                      v: `${bridgeOrigin}/openapi.json`,
                      shown: `${bridgeOrigin}/openapi.json`,
                    },
                  ].map((item) => (
                    <div
                      key={item.k}
                      className="flex items-center justify-between gap-2 px-2 py-1 rounded-lg bg-white/80 dark:bg-slate-900/70 border border-slate-200/70 dark:border-slate-800"
                    >
                      <div className="min-w-0">
                        <p className="text-[10px] font-semibold text-[#0088A8] dark:text-[#00D4FF]">{item.k}</p>
                        <p className="text-[10.5px] font-mono truncate">{item.shown}</p>
                      </div>
                      <button
                        type="button"
                        onClick={() => copyValue(item.k, item.v)}
                        className="shrink-0 px-2 py-1 rounded-md border border-slate-300 dark:border-slate-700 text-[10px] font-semibold flex items-center gap-1"
                      >
                        {copiedField === item.k ? (
                          <Check className="w-3 h-3 text-emerald-500" />
                        ) : (
                          <ClipboardCopy className="w-3 h-3" />
                        )}
                        {copiedField === item.k ? 'Copied' : 'Copy'}
                      </button>
                    </div>
                  ))}
                </div>

                <button
                  type="button"
                  onClick={() => {
                    onRunLiveDemo();
                    onClose();
                  }}
                  className="w-full py-1.5 px-2.5 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white text-[11px] font-bold flex items-center justify-center gap-1"
                >
                  <Play className="w-3 h-3" />
                  Test Live RTPS Bihar Batch Auto-Fill
                </button>
              </div>
            )}

            {!isOnRtpsForm && guard.allowed && (
              <button
                type="button"
                onClick={() => {
                  onOpenRtpsForm();
                  onClose();
                }}
                className="w-full py-2 px-3 rounded-xl border border-dashed border-cyan-500/60 text-xs font-semibold text-[#0088A8] dark:text-[#00D4FF] hover:bg-cyan-500/5"
              >
                Open RTPS Bihar Form to Test Cascading AI Auto-Fill
              </button>
            )}

            {/* Custom Blocked Domains */}
            <div className="pt-2 border-t border-slate-200 dark:border-slate-800 space-y-2">
              <p className="text-[11px] font-semibold flex items-center gap-1.5">
                <ShieldCheck className="w-3.5 h-3.5 text-emerald-500" />
                Permanent Shield: SBI, HDFC, ICICI, Razorpay, Paytm, UPI, UIDAI Auth
              </p>
              <div className="flex gap-1.5">
                <input
                  type="text"
                  value={newDomain}
                  onChange={(e) => setNewDomain(e.target.value)}
                  placeholder="Block extra domain (e.g. mybank.in)"
                  className="flex-1 h-8 px-2.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-xs outline-none"
                />
                <button
                  type="button"
                  onClick={() => {
                    if (newDomain.trim()) {
                      onAddBlockedDomain(newDomain.trim().toLowerCase());
                      setNewDomain('');
                    }
                  }}
                  className="px-3 h-8 rounded-lg border border-slate-300 dark:border-slate-700 text-xs font-semibold"
                >
                  Block
                </button>
              </div>
              {customBlockedDomains.length > 0 && (
                <div className="flex flex-wrap gap-1.5">
                  {customBlockedDomains.map((dom) => (
                    <button
                      key={dom}
                      type="button"
                      onClick={() => onRemoveBlockedDomain(dom)}
                      className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md bg-slate-200/80 dark:bg-slate-800 text-[11px] font-mono"
                    >
                      {dom}
                      <X className="w-3 h-3" />
                    </button>
                  ))}
                </div>
              )}
            </div>
          </div>
        ) : (
          /* TAB 2: ZERO-MCP COPY-PASTE MODE */
          <div className="space-y-2.5">
            <p className="text-[11px] opacity-80 leading-relaxed">
              Works 100% Free with ChatGPT Free, Gemini, Claude, Sarvam, or DeepSeek — no server or Relay needed.
            </p>
            <button
              type="button"
              disabled={!guard.allowed}
              onClick={onCopyFormPrompt}
              className="w-full py-2 px-3 rounded-xl border border-slate-300 dark:border-slate-700 text-xs font-semibold flex items-center justify-center gap-1.5 hover:bg-slate-500/10 disabled:opacity-40"
            >
              <ClipboardCopy className="w-3.5 h-3.5" />
              1. Copy Form Prompt for Any AI
            </button>

            <div>
              <label htmlFor="zero-mcp-json" className="block text-[11px] font-semibold mb-1">
                Paste AI JSON Reply (pre-loaded with safe RTPS Bihar sample)
              </label>
              <textarea
                id="zero-mcp-json"
                rows={5}
                value={zeroJsonInput}
                onChange={(e) => setZeroJsonInput(e.target.value)}
                className="w-full p-2.5 rounded-xl border border-slate-300 dark:border-slate-700 bg-transparent text-[11px] font-mono outline-none"
              />
            </div>

            <button
              type="button"
              disabled={!guard.allowed || !zeroJsonInput.trim()}
              onClick={() => {
                onExecuteZeroMcpJson(zeroJsonInput);
                onClose();
              }}
              className="w-full py-2.5 px-3 rounded-xl bg-[#0088A8] hover:bg-[#00738F] text-white text-xs font-bold flex items-center justify-center gap-1.5 disabled:opacity-40"
            >
              <Play className="w-3.5 h-3.5" />
              2. Paste AI JSON &amp; Auto-Fill
            </button>
          </div>
        )}
      </div>
    </div>
  );
};
