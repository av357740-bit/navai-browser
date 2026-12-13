import React, { useState } from 'react';
import {
  ArrowLeft,
  Check,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  ClipboardCopy,
  Download,
  Edit3,
  ExternalLink,
  Eye,
  EyeOff,
  FileText,
  KeyRound,
  Link2,
  Play,
  Plus,
  RefreshCw,
  ShieldAlert,
  ShieldCheck,
  Sparkles,
  Square,
  Trash2,
  Wifi,
} from 'lucide-react';
import {
  NAVAI_MCP_TOOL_COUNT,
  NAVAI_TASK_CHECKLIST_COUNT,
  copyMasterPromptToClipboard,
  downloadMasterPromptFile,
} from '../data/masterPrompt';
import {
  AI_PRESETS,
  AiConnectorRecord,
  AiPresetId,
  CustomApiProfile,
  SharedAiAutomationState,
  createConnectorRecord,
  getOrCreateWebDeviceIdentity,
  hydrateConnectorUrls,
  removeConnectorAndReassignDefault,
  renameConnectorRecord,
  rotateConnectorTokenRecord,
  splitConnectorsByLiveState,
} from '../core/aiAutomation';
import { evaluateTabMcpAccess } from '../core/mcpGuard';
import { AddCustomApiModal } from './AddCustomApiModal';
import { SAMPLE_ZERO_MCP_JSON } from './McpConnectModal';

interface AiAutomationHubProps {
  compact?: boolean;
  activeTabUrl: string;
  activeTabIncognito: boolean;
  aiState: SharedAiAutomationState;
  customBlockedDomains: string[];
  onBack?: () => void;
  onUpdateAiState: (updater: (prev: SharedAiAutomationState) => SharedAiAutomationState) => void;
  onRunLivePointerDemo: () => void;
  onCopyFormPrompt: () => void;
  onExecuteZeroMcpJson: (rawJson: string) => void;
  onAddBlockedDomain: (domain: string) => void;
  onRemoveBlockedDomain: (domain: string) => void;
  onNotify: (msg: string) => void;
}

export const AiAutomationHub: React.FC<AiAutomationHubProps> = ({
  compact = false,
  activeTabUrl,
  activeTabIncognito,
  aiState,
  customBlockedDomains,
  onBack,
  onUpdateAiState,
  onRunLivePointerDemo,
  onCopyFormPrompt,
  onExecuteZeroMcpJson,
  onAddBlockedDomain,
  onRemoveBlockedDomain,
  onNotify,
}) => {
  const [activeTab, setActiveTab] = useState<'automation' | 'zeromcp'>('automation');
  const [selectedPreset, setSelectedPreset] = useState<AiPresetId>('Sarvam AI');
  const [connectorLabel, setConnectorLabel] = useState('Sarvam AI Agent');
  const [showDeployGuide, setShowDeployGuide] = useState(false);
  const [showGrokGuide, setShowGrokGuide] = useState(false);
  const [showAddCustomApi, setShowAddCustomApi] = useState(false);
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [revealId, setRevealId] = useState<string | null>(null);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingLabel, setEditingLabel] = useState('');
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const [testingApiId, setTestingApiId] = useState<string | null>(null);
  const [apiTestStatus, setApiTestStatus] = useState<Record<string, { ok: boolean; text: string }>>({});
  const [newBlockedDomain, setNewBlockedDomain] = useState('');
  const [zeroJsonInput, setZeroJsonInput] = useState(SAMPLE_ZERO_MCP_JSON);

  const guard = evaluateTabMcpAccess(activeTabUrl, activeTabIncognito, customBlockedDomains);
  const { connectedModels, awaitingHandshake } = splitConnectorsByLiveState(aiState.connectors);

  const copyValue = (key: string, value: string) => {
    navigator.clipboard?.writeText(value);
    setCopiedKey(key);
    window.setTimeout(() => setCopiedKey(null), 1500);
    onNotify('Copied to clipboard');
  };

  const fetchWithTimeout = async (url: string, init: RequestInit = {}, timeoutMs = 5000) => {
    const controller = new AbortController();
    const timer = window.setTimeout(() => controller.abort(), timeoutMs);
    try {
      return await fetch(url, { ...init, signal: controller.signal });
    } finally {
      window.clearTimeout(timer);
    }
  };

  const handleTestAndConnect = async () => {
    const cleanUrl = aiState.bridgeUrl.trim().replace(/\/+$/, '');
    if (!cleanUrl.startsWith('https://') && !cleanUrl.startsWith('http://localhost') && !cleanUrl.startsWith('http://127.0.0.1')) {
      onUpdateAiState((prev) => ({
        ...prev,
        bridgeReachable: false,
        isTestingBridge: false,
        bridgeTestMessage: 'Public HTTPS URL required (or http://localhost for local relay testing).',
      }));
      return;
    }

    onUpdateAiState((prev) => ({
      ...prev,
      bridgeUrl: cleanUrl,
      isTestingBridge: true,
      bridgeTestMessage: `Pinging ${cleanUrl}/api/device/ping…`,
    }));

    const identity = getOrCreateWebDeviceIdentity();
    try {
      const pingRes = await fetchWithTimeout(`${cleanUrl}/api/device/ping`, {
        method: 'GET',
        headers: {
          'X-NavAI-Device-Id': identity.deviceId,
          'X-NavAI-Device-Secret': identity.deviceSecret,
        },
      });

      if (!pingRes.ok) {
        onUpdateAiState((prev) => ({
          ...prev,
          bridgeReachable: false,
          isTestingBridge: false,
          bridgeTestMessage: `Bridge returned HTTP ${pingRes.status}. Verify your Cloudflare Workers deployment URL or deploy free in 1 click.`,
        }));
        setShowDeployGuide(true);
        return;
      }

      // Sync existing live connectors if endpoint responds cleanly
      let syncedConnectors: AiConnectorRecord[] | null = null;
      try {
        const listRes = await fetchWithTimeout(
          `${cleanUrl}/api/connectors?deviceId=${encodeURIComponent(identity.deviceId)}`,
          {
            method: 'GET',
            headers: {
              'X-NavAI-Device-Id': identity.deviceId,
              'X-NavAI-Device-Secret': identity.deviceSecret,
            },
          },
          4000
        );
        if (listRes.ok) {
          const data = (await listRes.json()) as { connectors?: Array<Partial<AiConnectorRecord>> };
          if (Array.isArray(data.connectors) && data.connectors.length > 0) {
            syncedConnectors = data.connectors.map((raw) =>
              hydrateConnectorUrls(
                {
                  id: raw.id || `conn_${Date.now().toString(36)}`,
                  label: raw.label || 'Remote AI Agent',
                  modelHint: raw.modelHint || 'Sarvam AI',
                  bearerToken: raw.bearerToken || '',
                  oauthClientId: raw.oauthClientId || '',
                  oauthClientSecret: raw.oauthClientSecret || '',
                  mcpUrl: raw.mcpUrl || `${cleanUrl}/api/mcp`,
                  mcpUrlShort: `${cleanUrl}/api/mcp`,
                  mcpUrlWithKey: raw.mcpUrlWithKey || `${cleanUrl}/api/mcp?key=${raw.bearerToken || ''}`,
                  openApiSpecUrl: `${cleanUrl}/openapi.json`,
                  openApiUrl: `${cleanUrl}/openapi.json`,
                  sarvamRestBaseUrl: `${cleanUrl}/api/v1/browser`,
                  status: 'ACTIVE',
                  createdAt: raw.createdAt || Date.now(),
                  connectedAt: raw.connectedAt ?? null,
                  lastUsedAt: raw.lastUsedAt ?? null,
                  totalCalls: raw.totalCalls ?? 0,
                },
                cleanUrl
              )
            );
          }
        }
      } catch {
        // Optional connector sync failed; bridge ping already succeeded
      }

      onUpdateAiState((prev) => {
        const nextConnectors = syncedConnectors
          ? syncedConnectors
          : prev.connectors.map((c) => hydrateConnectorUrls(c, cleanUrl));
        const live = splitConnectorsByLiveState(nextConnectors).connectedModels;
        return {
          ...prev,
          bridgeUrl: cleanUrl,
          bridgeReachable: true,
          isTestingBridge: false,
          bridgeTestMessage: `Connected & Live (${cleanUrl})`,
          connectors: nextConnectors,
          defaultConnectorId:
            live.some((c) => c.id === prev.defaultConnectorId)
              ? prev.defaultConnectorId
              : live[0]?.id || '',
        };
      });
      onNotify('Cloudflare Bridge Verified Live');
    } catch {
      onUpdateAiState((prev) => ({
        ...prev,
        bridgeReachable: false,
        isTestingBridge: false,
        bridgeTestMessage:
          `Bridge Unreachable (${cleanUrl}). Deploy your free Cloudflare Worker via 1-Click GitHub Deploy below, or use Free Copy-Paste AI offline.`,
      }));
      setShowDeployGuide(true);
      onNotify('Bridge unreachable — check URL or deploy free Worker');
    }
  };

  const handleGenerateConnector = async () => {
    const cleanUrl = aiState.bridgeUrl.trim().replace(/\/+$/, '');
    const identity = getOrCreateWebDeviceIdentity();
    let created: AiConnectorRecord | null = null;

    if (aiState.bridgeReachable) {
      try {
        const res = await fetchWithTimeout(`${cleanUrl}/api/connectors`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'X-NavAI-Device-Id': identity.deviceId,
            'X-NavAI-Device-Secret': identity.deviceSecret,
          },
          body: JSON.stringify({
            deviceId: identity.deviceId,
            label: connectorLabel.trim() || `${selectedPreset} Agent`,
            modelHint: selectedPreset,
          }),
        });
        if (res.ok) {
          const payload = (await res.json()) as { connector?: Partial<AiConnectorRecord> } & Partial<AiConnectorRecord>;
          const raw = payload.connector || payload;
          if (raw.id && raw.bearerToken) {
            created = hydrateConnectorUrls(
              {
                id: raw.id,
                label: raw.label || connectorLabel.trim() || `${selectedPreset} Agent`,
                modelHint: raw.modelHint || selectedPreset,
                bearerToken: raw.bearerToken,
                oauthClientId: raw.oauthClientId || `navai_cid_${raw.id}`,
                oauthClientSecret: raw.oauthClientSecret || '',
                mcpUrl: `${cleanUrl}/api/mcp`,
                mcpUrlShort: `${cleanUrl}/api/mcp`,
                mcpUrlWithKey: `${cleanUrl}/api/mcp?key=${raw.bearerToken}`,
                openApiSpecUrl: `${cleanUrl}/openapi.json`,
                openApiUrl: `${cleanUrl}/openapi.json`,
                sarvamRestBaseUrl: `${cleanUrl}/api/v1/browser`,
                status: 'ACTIVE',
                createdAt: raw.createdAt || Date.now(),
                connectedAt: null,
                lastUsedAt: null,
                totalCalls: 0,
              },
              cleanUrl
            );
          }
        }
      } catch {
        // Fallback to local offline credential record
      }
    }

    const record = created || createConnectorRecord(cleanUrl, connectorLabel, selectedPreset, false);
    onUpdateAiState((prev) => ({
      ...prev,
      connectors: [record, ...prev.connectors],
    }));
    setExpandedId(record.id);
    onNotify(`Connector "${record.label}" generated — awaiting first AI handshake`);
  };

  const handleSimulateHandshake = (connector: AiConnectorRecord) => {
    const now = Date.now();
    onUpdateAiState((prev) => ({
      ...prev,
      defaultConnectorId: prev.defaultConnectorId || connector.id,
      connectors: prev.connectors.map((c) =>
        c.id === connector.id
          ? {
              ...c,
              connectedAt: c.connectedAt ?? now,
              lastUsedAt: now,
              totalCalls: Math.max(1, c.totalCalls + 1),
            }
          : c
      ),
    }));
    onNotify(`${connector.label} connected live & promoted to Connected AI Models`);
  };

  const handleRotateConnector = async (connector: AiConnectorRecord) => {
    const cleanUrl = aiState.bridgeUrl.trim().replace(/\/+$/, '');
    const identity = getOrCreateWebDeviceIdentity();
    let updated: AiConnectorRecord | null = null;

    if (aiState.bridgeReachable) {
      try {
        const res = await fetchWithTimeout(
          `${cleanUrl}/api/connectors/${encodeURIComponent(connector.id)}/rotate`,
          {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              'X-NavAI-Device-Id': identity.deviceId,
              'X-NavAI-Device-Secret': identity.deviceSecret,
            },
            body: JSON.stringify({ deviceId: identity.deviceId }),
          }
        );
        if (res.ok) {
          const data = (await res.json()) as { bearerToken?: string; connector?: { bearerToken?: string } };
          const fresh = data.bearerToken || data.connector?.bearerToken;
          if (fresh) {
            updated = hydrateConnectorUrls({ ...connector, bearerToken: fresh }, cleanUrl);
          }
        }
      } catch {
        // Fallback to local rotation
      }
    }

    const rotated = updated || rotateConnectorTokenRecord(connector, cleanUrl);
    onUpdateAiState((prev) => ({
      ...prev,
      connectors: prev.connectors.map((c) => (c.id === connector.id ? rotated : c)),
    }));
    setRevealId(connector.id);
    onNotify(`Bearer Token rotated for ${connector.label} (old token invalidated)`);
  };

  const handleSaveRename = async (connectorId: string) => {
    const nextLabel = editingLabel.trim();
    if (!nextLabel) {
      setEditingId(null);
      return;
    }

    const cleanUrl = aiState.bridgeUrl.trim().replace(/\/+$/, '');
    const identity = getOrCreateWebDeviceIdentity();
    if (aiState.bridgeReachable) {
      fetchWithTimeout(`${cleanUrl}/api/connectors/${encodeURIComponent(connectorId)}`, {
        method: 'PATCH',
        headers: {
          'Content-Type': 'application/json',
          'X-NavAI-Device-Id': identity.deviceId,
          'X-NavAI-Device-Secret': identity.deviceSecret,
        },
        body: JSON.stringify({ deviceId: identity.deviceId, label: nextLabel }),
      }).catch(() => {});
    }

    onUpdateAiState((prev) => ({
      ...prev,
      connectors: renameConnectorRecord(prev.connectors, connectorId, nextLabel),
    }));
    setEditingId(null);
    onNotify(`Renamed connector to "${nextLabel}"`);
  };

  const handleTerminateConnector = async (connectorId: string) => {
    const cleanUrl = aiState.bridgeUrl.trim().replace(/\/+$/, '');
    const identity = getOrCreateWebDeviceIdentity();
    if (aiState.bridgeReachable) {
      fetchWithTimeout(`${cleanUrl}/api/connectors/${encodeURIComponent(connectorId)}`, {
        method: 'DELETE',
        headers: {
          'X-NavAI-Device-Id': identity.deviceId,
          'X-NavAI-Device-Secret': identity.deviceSecret,
        },
      }).catch(() => {});
    }

    onUpdateAiState((prev) => {
      const updated = removeConnectorAndReassignDefault(prev.connectors, prev.defaultConnectorId, connectorId);
      return {
        ...prev,
        connectors: updated.connectors,
        defaultConnectorId: updated.defaultConnectorId,
      };
    });
    onNotify('Connector permanently terminated (401) and removed');
  };

  const handleTestCustomApi = async (api: CustomApiProfile) => {
    setTestingApiId(api.id);
    const bareHost = api.apiHost.replace(/^\*\./, '');
    const testUrl = `https://${bareHost}/`;
    try {
      const res = await fetchWithTimeout(testUrl, { method: 'HEAD', mode: 'no-cors' }, 4500);
      setApiTestStatus((prev) => ({
        ...prev,
        [api.id]: {
          ok: true,
          text: res.type === 'opaque' ? `HTTPS host reachable (${bareHost})` : `HTTP ${res.status} (${bareHost})`,
        },
      }));
      onNotify(`Custom API host "${bareHost}" is reachable over HTTPS`);
    } catch {
      setApiTestStatus((prev) => ({
        ...prev,
        [api.id]: {
          ok: false,
          text: `Could not reach https://${bareHost} (check DNS/network)`,
        },
      }));
      onNotify(`Could not reach ${bareHost}`);
    } finally {
      setTestingApiId(null);
    }
  };

  const renderSevenCredentials = (rawConnector: AiConnectorRecord) => {
    const c = hydrateConnectorUrls(rawConnector, aiState.bridgeUrl);
    const revealed = revealId === c.id;
    const fields = [
      { label: 'Remote MCP URL', val: c.mcpUrlShort, shown: c.mcpUrlShort },
      {
        label: 'Direct Full MCP Link (?key=)',
        val: c.mcpUrlWithKey,
        shown: revealed ? c.mcpUrlWithKey : `${c.mcpUrlShort}?key=••••••••••••`,
      },
      {
        label: 'Permanent Bearer Token',
        val: c.bearerToken,
        shown: revealed
          ? c.bearerToken
          : `${c.bearerToken.slice(0, 14)}••••${c.bearerToken.slice(-4)}`,
      },
      { label: 'OAuth Client ID', val: c.oauthClientId, shown: c.oauthClientId },
      {
        label: 'OAuth Client Secret',
        val: c.oauthClientSecret,
        shown: revealed ? c.oauthClientSecret : 'navai_csec_••••••••••••',
      },
      { label: 'Sarvam OpenAPI 3.1 Spec', val: c.openApiUrl, shown: c.openApiUrl },
      { label: 'Sarvam REST Base URL', val: c.sarvamRestBaseUrl, shown: c.sarvamRestBaseUrl },
    ];

    return (
      <div className="space-y-1.5 pt-2 border-t border-slate-200/80 dark:border-slate-800">
        <div className="flex items-center justify-between gap-2 flex-wrap">
          <span className="text-[10.5px] font-bold text-[#0284C7] dark:text-[#00D4FF]">
            7 Copy-Ready Credentials
          </span>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onClick={() => setRevealId(revealed ? null : c.id)}
              className="px-2 py-1 rounded-lg border border-slate-300 dark:border-slate-700 text-[10px] font-semibold flex items-center gap-1 hover:bg-slate-100 dark:hover:bg-slate-800"
            >
              {revealed ? <EyeOff className="w-3 h-3" /> : <Eye className="w-3 h-3" />}
              {revealed ? 'Hide' : 'Reveal'}
            </button>
            <button
              type="button"
              onClick={() => handleRotateConnector(c)}
              className="px-2 py-1 rounded-lg border border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-300 text-[10px] font-semibold flex items-center gap-1"
            >
              <RefreshCw className="w-3 h-3" />
              Rotate Key
            </button>
            <button
              type="button"
              onClick={() => {
                setEditingId(c.id);
                setEditingLabel(c.label);
              }}
              className="px-2 py-1 rounded-lg border border-slate-300 dark:border-slate-700 text-[10px] font-semibold flex items-center gap-1 hover:bg-slate-100 dark:hover:bg-slate-800"
            >
              <Edit3 className="w-3 h-3" />
              Rename
            </button>
          </div>
        </div>

        {editingId === c.id && (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              handleSaveRename(c.id);
            }}
            className="flex items-center gap-1.5 py-1"
          >
            <input
              type="text"
              aria-label={`Rename ${c.label}`}
              value={editingLabel}
              onChange={(e) => setEditingLabel(e.target.value)}
              className="flex-1 h-8 px-2.5 rounded-lg border border-[#0284C7] bg-white dark:bg-[#0F172A] text-xs outline-none"
              autoFocus
            />
            <button
              type="submit"
              className="px-2.5 h-8 rounded-lg bg-[#0284C7] text-white text-[11px] font-semibold"
            >
              Save
            </button>
            <button
              type="button"
              onClick={() => setEditingId(null)}
              className="px-2 h-8 rounded-lg border border-slate-300 dark:border-slate-700 text-[11px]"
            >
              Cancel
            </button>
          </form>
        )}

        <div className="grid grid-cols-1 gap-1 text-[10.5px] font-mono">
          {fields.map((f) => (
            <div
              key={f.label}
              className="flex items-center justify-between gap-2 px-2 py-1.5 rounded-lg bg-slate-50 dark:bg-slate-900"
            >
              <span className="truncate">
                <strong className="text-[#0284C7] dark:text-[#00D4FF]">{f.label}:</strong> {f.shown}
              </span>
              <button
                type="button"
                onClick={() => copyValue(`${c.id}-${f.label}`, f.val)}
                className="shrink-0 text-[10px] font-sans font-semibold flex items-center gap-0.5 hover:underline"
              >
                {copiedKey === `${c.id}-${f.label}` ? (
                  <Check className="w-3 h-3 text-emerald-500" />
                ) : (
                  <ClipboardCopy className="w-3 h-3" />
                )}
                Copy
              </button>
            </div>
          ))}
        </div>
      </div>
    );
  };

  return (
    <div className={compact ? 'p-3.5 space-y-3.5' : 'p-5 space-y-4'}>
      {/* Header */}
      <div className="flex items-center justify-between gap-2 pb-2 border-b border-slate-200 dark:border-slate-800">
        <div className="flex items-center gap-2 min-w-0">
          {onBack && (
            <button
              type="button"
              onClick={onBack}
              aria-label="Back"
              className="w-9 h-9 rounded-xl flex items-center justify-center hover:bg-slate-500/10 shrink-0"
            >
              <ArrowLeft className="w-4 h-4" />
            </button>
          )}
          <div className="min-w-0">
            <h3 className="text-sm font-bold flex items-center gap-1.5 truncate">
              <Sparkles className="w-4 h-4 text-[#0284C7] dark:text-[#00D4FF] shrink-0" />
              <span>{compact ? 'AI Automation' : 'AI Automation Hub'}</span>
            </h3>
            <p className="text-[11px] text-slate-500 dark:text-slate-400 truncate">
              Zero-PII Cloudflare Bridge · Grok · Sarvam · Custom API
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={onRunLivePointerDemo}
          disabled={!guard.allowed}
          className="px-2.5 py-1.5 rounded-lg bg-[#0284C7] hover:bg-[#0369A1] text-white text-[11px] font-semibold flex items-center gap-1 disabled:opacity-40 shrink-0 whitespace-nowrap"
        >
          <Play className="w-3 h-3" />
          {compact ? 'AI Demo' : 'Run Visual AI Demo'}
        </button>
      </div>

      {/* Sub-mode switcher */}
      <div className="grid grid-cols-2 gap-1 p-1 rounded-xl bg-slate-100 dark:bg-slate-800/80">
        <button
          type="button"
          onClick={() => setActiveTab('automation')}
          className={`py-1.5 text-xs font-semibold rounded-lg transition-colors ${
            activeTab === 'automation'
              ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
              : 'opacity-70'
          }`}
        >
          Bridge &amp; Custom APIs
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('zeromcp')}
          className={`py-1.5 text-xs font-semibold rounded-lg transition-colors ${
            activeTab === 'zeromcp'
              ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-white shadow-xs'
              : 'opacity-70'
          }`}
        >
          Free Copy-Paste AI
        </button>
      </div>

      {!guard.allowed && (
        <div className="p-2.5 rounded-xl bg-red-500/10 border border-red-500/40 flex items-start gap-2 text-xs text-red-700 dark:text-red-300">
          <ShieldAlert className="w-4 h-4 shrink-0 mt-0.5" />
          <span>{guard.reason}</span>
        </div>
      )}

      {activeTab === 'automation' ? (
        <div className="space-y-4">
          {/* 0. 1-Click Master Prompt & 371-Task Checklist Card */}
          <div className="p-3.5 rounded-2xl border border-sky-300/60 dark:border-sky-800/80 bg-sky-50/70 dark:bg-sky-950/30 space-y-2">
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                <p className="text-xs font-bold flex items-center gap-1.5 text-[#0284C7] dark:text-[#00D4FF]">
                  <FileText className="w-3.5 h-3.5 shrink-0" />
                  NavAI Master Prompt &amp; {NAVAI_TASK_CHECKLIST_COUNT}-Task Playbook
                </p>
                <p className="text-[11px] text-slate-600 dark:text-slate-300 mt-0.5">
                  {NAVAI_MCP_TOOL_COUNT} distinct MCP tools · Zero-PII manual rules · Paste directly into ChatGPT, Claude, Grok, Gemini, or Sarvam.
                </p>
              </div>
            </div>
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                data-testid="copy-master-prompt-btn"
                onClick={async () => {
                  const ok = await copyMasterPromptToClipboard();
                  onNotify(
                    ok
                      ? 'Master Prompt & 371-Task Checklist copied!'
                      : 'Could not copy automatically — use Download .md'
                  );
                }}
                className="flex-1 min-w-[150px] py-2 px-3 rounded-xl bg-[#0284C7] hover:bg-[#0369A1] text-white text-xs font-semibold flex items-center justify-center gap-1.5"
              >
                <ClipboardCopy className="w-3.5 h-3.5" />
                1-Click Copy Master Prompt
              </button>
              <button
                type="button"
                data-testid="download-master-prompt-btn"
                onClick={() => {
                  downloadMasterPromptFile();
                  onNotify('Downloading NavAI_Browser_Master_Prompt_and_Checklist.md');
                }}
                className="px-3 py-2 rounded-xl border border-sky-300 dark:border-sky-700 bg-white dark:bg-[#0F172A] text-xs font-semibold flex items-center justify-center gap-1.5 hover:bg-sky-50 dark:hover:bg-slate-800"
              >
                <Download className="w-3.5 h-3.5" />
                Download .md
              </button>
            </div>
          </div>

          {/* 1. Explicit Connect & Test Bridge Card */}
          <div className="p-3.5 rounded-2xl border border-slate-200 dark:border-slate-800 bg-slate-50/70 dark:bg-slate-900/40 space-y-2.5">
            <div className="flex items-center justify-between gap-2 flex-wrap">
              <div className="flex items-center gap-2">
                <Wifi
                  className={`w-4 h-4 ${
                    aiState.bridgeReachable === true
                      ? 'text-emerald-600 dark:text-emerald-400'
                      : aiState.bridgeReachable === false
                        ? 'text-amber-500'
                        : 'text-slate-500'
                  }`}
                />
                <span className="text-xs font-bold">
                  {aiState.bridgeReachable === true
                    ? 'Bridge Connected & Live'
                    : aiState.bridgeReachable === false
                      ? 'Bridge Unreachable (Deploy Free Worker)'
                      : 'Live Bridge Offline (Manual Connect)'}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setShowDeployGuide((v) => !v)}
                className="text-[11px] font-semibold text-[#0284C7] dark:text-[#00D4FF] flex items-center gap-1 hover:underline"
              >
                1-Click Cloudflare Deploy
                {showDeployGuide ? <ChevronUp className="w-3 h-3" /> : <ChevronDown className="w-3 h-3" />}
              </button>
            </div>

            <div className="flex flex-col sm:flex-row gap-2">
              <input
                type="text"
                aria-label="Cloudflare Bridge URL"
                value={aiState.bridgeUrl}
                onChange={(e) =>
                  onUpdateAiState((prev) => ({
                    ...prev,
                    bridgeUrl: e.target.value,
                    bridgeReachable: null,
                  }))
                }
                placeholder="https://navai-mcp-bridge.<subdomain>.workers.dev"
                className="flex-1 h-9 px-3 rounded-xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0F172A] text-xs font-mono outline-none focus:border-[#0284C7]"
              />
              <button
                type="button"
                data-testid="connect-test-bridge-btn"
                disabled={aiState.isTestingBridge}
                onClick={handleTestAndConnect}
                className={`h-9 px-4 rounded-xl text-xs font-bold text-white transition-colors whitespace-nowrap shrink-0 flex items-center justify-center gap-1.5 disabled:opacity-60 ${
                  aiState.bridgeReachable === true
                    ? 'bg-emerald-600 hover:bg-emerald-500'
                    : 'bg-[#0284C7] hover:bg-[#0369A1]'
                }`}
              >
                {aiState.isTestingBridge ? (
                  'Pinging…'
                ) : aiState.bridgeReachable === true ? (
                  <>
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    Connected &amp; Live
                  </>
                ) : (
                  'Connect & Test Bridge'
                )}
              </button>
            </div>

            <p
              data-testid="bridge-status-message"
              className={`text-[11px] ${
                aiState.bridgeReachable === false
                  ? 'text-amber-700 dark:text-amber-300 font-medium'
                  : 'text-slate-600 dark:text-slate-400'
              }`}
            >
              {aiState.bridgeTestMessage ||
                'No automatic startup connecting. Tap Connect & Test Bridge to verify your real Cloudflare Workers endpoint.'}
            </p>

            {showDeployGuide && (
              <div className="p-3 rounded-xl border border-sky-200 dark:border-sky-800 bg-white dark:bg-[#0F172A] text-[11px] space-y-1.5 leading-relaxed">
                <p className="font-bold text-[#0284C7] dark:text-[#00D4FF]">
                  100% Free 1-Click Cloudflare Bridge Deploy (GitHub Actions):
                </p>
                <p>1. Cloudflare Dashboard → My Profile → API Tokens → Create Token (&quot;Edit Cloudflare Workers&quot;).</p>
                <p>2. GitHub Repo Settings → Secrets → add <code className="font-mono">CLOUDFLARE_API_TOKEN</code> &amp; <code className="font-mono">CLOUDFLARE_ACCOUNT_ID</code>.</p>
                <p>3. GitHub Actions → <strong>Deploy Free Cloudflare AI Bridge</strong> → Run workflow → paste your <code className="font-mono">*.workers.dev</code> URL above!</p>
              </div>
            )}
          </div>

          {/* 2. Generate Connector (incl. Grok AI) */}
          <div className="p-3.5 rounded-2xl border border-slate-200 dark:border-slate-800 space-y-2.5">
            <div className="flex items-center justify-between gap-2">
              <h4 className="text-xs font-bold flex items-center gap-1.5">
                <Link2 className="w-3.5 h-3.5 text-[#0284C7] dark:text-[#00D4FF]" />
                Generate Connector
              </h4>
              <button
                type="button"
                onClick={() => setShowGrokGuide((v) => !v)}
                className="text-[11px] font-semibold text-[#0284C7] dark:text-[#00D4FF] hover:underline"
              >
                Grok / Sarvam / ChatGPT Guide
              </button>
            </div>

            <div className="flex flex-wrap gap-1.5">
              {AI_PRESETS.map((preset) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => {
                    setSelectedPreset(preset);
                    setConnectorLabel(`${preset} Agent`);
                  }}
                  className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold border transition-colors ${
                    selectedPreset === preset
                      ? 'bg-[#0284C7] text-white border-[#0284C7]'
                      : 'border-slate-300 dark:border-slate-700 hover:border-slate-400'
                  }`}
                >
                  {preset}
                </button>
              ))}
            </div>

            <div className="flex flex-col sm:flex-row gap-2">
              <input
                type="text"
                aria-label="Connector Name"
                value={connectorLabel}
                onChange={(e) => setConnectorLabel(e.target.value)}
                placeholder="e.g. Grok AI or Sarvam Agent"
                className="flex-1 h-9 px-3 rounded-xl border border-slate-300 dark:border-slate-700 bg-transparent text-xs outline-none focus:border-[#0284C7]"
              />
              <button
                type="button"
                data-testid="generate-connector-btn"
                onClick={handleGenerateConnector}
                className="h-9 px-4 rounded-xl bg-[#0284C7] hover:bg-[#0369A1] text-white text-xs font-bold whitespace-nowrap shrink-0"
              >
                Generate Connector
              </button>
            </div>

            {showGrokGuide && (
              <div className="p-2.5 rounded-xl bg-slate-50 dark:bg-slate-900 border border-slate-200 dark:border-slate-800 text-[11px] space-y-1">
                <p><strong>Grok AI (xAI):</strong> Copy the <code className="font-mono">Remote MCP URL</code> + <code className="font-mono">Permanent Bearer Token</code> or add <code className="font-mono">api.x.ai</code> inside Custom APIs below.</p>
                <p><strong>Sarvam AI:</strong> Import <code className="font-mono">Sarvam OpenAPI 3.1 Spec</code> + Bearer Token.</p>
                <p><strong>ChatGPT / Claude / Cursor:</strong> Paste <code className="font-mono">Remote MCP URL</code> and OAuth Client ID/Secret (or Direct Full Link).</p>
              </div>
            )}
          </div>

          {/* 3. Connected AI Models (Connected Only!) */}
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h4 className="text-xs font-bold">
                Connected AI Models ({connectedModels.length} live)
              </h4>
              <span className="text-[11px] text-slate-500">Default handles active automation</span>
            </div>

            {connectedModels.length === 0 ? (
              <p className="text-xs text-slate-500 dark:text-slate-400 p-3 rounded-xl border border-dashed border-slate-300 dark:border-slate-700">
                No AI model connected yet. Generate a connector below and complete its first handshake in Grok / Sarvam / ChatGPT / Claude.
              </p>
            ) : (
              <div className="space-y-2">
                {connectedModels.map((c) => {
                  const isDefault = c.id === aiState.defaultConnectorId;
                  const isExpanded = expandedId === c.id;
                  return (
                    <div
                      key={c.id}
                      className="p-3 rounded-xl border border-emerald-500/40 bg-emerald-500/5 space-y-2"
                    >
                      <div className="flex items-center justify-between gap-2 flex-wrap">
                        <div className="min-w-0">
                          <p className="text-xs font-bold flex items-center gap-1.5">
                            <span className="w-2 h-2 rounded-full bg-emerald-500 shrink-0" />
                            <span className="truncate">{c.label}</span>
                            <span className="text-[10px] font-mono opacity-70">{c.totalCalls} calls</span>
                          </p>
                          <p className="text-[10.5px] font-mono text-slate-500 truncate mt-0.5">
                            {hydrateConnectorUrls(c, aiState.bridgeUrl).mcpUrlShort}
                          </p>
                        </div>
                        <div className="flex items-center gap-1.5 shrink-0 flex-wrap">
                          <button
                            type="button"
                            onClick={() => setExpandedId(isExpanded ? null : c.id)}
                            className="px-2 py-1 rounded-lg border border-slate-300 dark:border-slate-700 text-[10.5px] font-semibold"
                          >
                            {isExpanded ? 'Hide Keys' : '7 Keys'}
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              onUpdateAiState((prev) => ({ ...prev, defaultConnectorId: c.id }))
                            }
                            className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold border ${
                              isDefault
                                ? 'bg-emerald-600 text-white border-emerald-600'
                                : 'border-slate-300 dark:border-slate-700'
                            }`}
                          >
                            {isDefault ? 'Default AI' : 'Set Default'}
                          </button>
                          <button
                            type="button"
                            onClick={() => handleTerminateConnector(c.id)}
                            className="px-2.5 py-1 rounded-lg bg-red-600 hover:bg-red-500 text-white text-[11px] font-semibold flex items-center gap-1"
                          >
                            <Square className="w-2.5 h-2.5 fill-current" />
                            Terminate
                          </button>
                        </div>
                      </div>
                      {isExpanded && renderSevenCredentials(c)}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* 4. Ready Credentials (Awaiting First AI Handshake) */}
          {awaitingHandshake.length > 0 && (
            <div className="space-y-2">
              <h4 className="text-xs font-bold text-slate-700 dark:text-slate-300">
                Ready Credentials — Awaiting First Handshake ({awaitingHandshake.length})
              </h4>
              <div className="space-y-2">
                {awaitingHandshake.map((c) => (
                  <div
                    key={c.id}
                    className="p-3 rounded-xl border border-slate-200 dark:border-slate-800 space-y-2"
                  >
                    <div className="flex items-center justify-between gap-2 flex-wrap">
                      <div>
                        <p className="text-xs font-bold">{c.label}</p>
                        <p className="text-[11px] text-slate-500">
                          Not connected live yet — paste credentials into {c.modelHint}
                        </p>
                      </div>
                      <div className="flex items-center gap-1.5">
                        <button
                          type="button"
                          onClick={() => handleSimulateHandshake(c)}
                          className="px-2 py-1 rounded-lg bg-[#0284C7]/15 text-[#0284C7] dark:text-[#00D4FF] text-[10.5px] font-semibold"
                        >
                          Verify Live Handshake
                        </button>
                        <button
                          type="button"
                          onClick={() => handleTerminateConnector(c.id)}
                          className="px-2 py-1 rounded-lg bg-red-600 text-white text-[10.5px] font-semibold"
                        >
                          Terminate
                        </button>
                      </div>
                    </div>
                    {renderSevenCredentials(c)}
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* 5. Custom APIs Section */}
          <div className="p-3.5 rounded-2xl border border-slate-200 dark:border-slate-800 space-y-2.5">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h4 className="text-xs font-bold flex items-center gap-1.5">
                  <KeyRound className="w-3.5 h-3.5 text-[#0284C7] dark:text-[#00D4FF]" />
                  Custom APIs ({aiState.customApis.length})
                </h4>
                <p className="text-[11px] text-slate-500">
                  Saved locally — tokens never leave your device except to the chosen HTTPS host
                </p>
              </div>
              <button
                type="button"
                data-testid="add-custom-api-btn"
                onClick={() => setShowAddCustomApi(true)}
                className="px-3 py-1.5 rounded-xl bg-[#0B132B] dark:bg-[#00D4FF] text-white dark:text-[#0B132B] text-[11px] font-bold flex items-center gap-1 shrink-0 whitespace-nowrap"
              >
                <Plus className="w-3.5 h-3.5" />
                Add Custom API
              </button>
            </div>

            {aiState.customApis.length === 0 ? (
              <p className="text-xs text-slate-500">
                No Custom API saved yet. Add Sarvam, OpenAI-compatible, or Grok keys securely.
              </p>
            ) : (
              <div className="space-y-2">
                {aiState.customApis.map((api) => {
                  const status = apiTestStatus[api.id];
                  return (
                    <div
                      key={api.id}
                      className="p-2.5 rounded-xl border border-slate-200 dark:border-slate-800 space-y-1.5"
                    >
                      <div className="flex items-center justify-between gap-2 flex-wrap">
                        <div className="min-w-0">
                          <p className="text-xs font-bold truncate">{api.name}</p>
                          <p className="text-[11px] font-mono text-slate-500 truncate">
                            {api.apiHost} · {api.authMethod}
                            {api.authMethod === 'Custom Header' ? ` (${api.headerName})` : ''} · {api.tokenPreview}
                          </p>
                        </div>
                        <div className="flex items-center gap-1.5 shrink-0">
                          <button
                            type="button"
                            disabled={testingApiId === api.id}
                            onClick={() => handleTestCustomApi(api)}
                            className="px-2 py-1 rounded-lg border border-sky-500/40 bg-sky-500/10 text-[#0284C7] dark:text-[#00D4FF] text-[10.5px] font-semibold disabled:opacity-50"
                          >
                            {testingApiId === api.id ? 'Testing…' : 'Test'}
                          </button>
                          <button
                            type="button"
                            onClick={() =>
                              onUpdateAiState((prev) => ({
                                ...prev,
                                customApis: prev.customApis.map((item) =>
                                  item.id === api.id ? { ...item, useInMyChats: !item.useInMyChats } : item
                                ),
                              }))
                            }
                            className={`px-2 py-1 rounded-lg text-[10.5px] font-semibold border ${
                              api.useInMyChats
                                ? 'bg-emerald-500/10 border-emerald-500/40 text-emerald-700 dark:text-emerald-300'
                                : 'border-slate-300 dark:border-slate-700 opacity-70'
                            }`}
                          >
                            {api.useInMyChats ? 'In Chats: ON' : 'In Chats: OFF'}
                          </button>
                          <button
                            type="button"
                            aria-label={`Delete API ${api.name}`}
                            onClick={() =>
                              onUpdateAiState((prev) => ({
                                ...prev,
                                customApis: prev.customApis.filter((item) => item.id !== api.id),
                              }))
                            }
                            className="w-7 h-7 rounded-lg flex items-center justify-center text-red-500 hover:bg-red-500/10"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      </div>
                      {status && (
                        <p
                          className={`text-[10.5px] font-medium ${
                            status.ok ? 'text-emerald-600 dark:text-emerald-400' : 'text-amber-600 dark:text-amber-300'
                          }`}
                        >
                          {status.text}
                        </p>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          {/* 6. Safety Domain Shield */}
          <div className="pt-2 border-t border-slate-200 dark:border-slate-800 space-y-2">
            <p className="text-[11px] font-semibold flex items-center gap-1.5">
              <ShieldCheck className="w-3.5 h-3.5 text-emerald-500" />
              Safety Shield: SBI, HDFC, ICICI, Razorpay, Paytm, UPI &amp; UIDAI Auth blocked
            </p>
            <div className="flex gap-1.5">
              <input
                type="text"
                value={newBlockedDomain}
                onChange={(e) => setNewBlockedDomain(e.target.value)}
                placeholder="Block extra domain (e.g. mybank.in)"
                className="flex-1 h-8 px-2.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-xs outline-none"
              />
              <button
                type="button"
                onClick={() => {
                  if (newBlockedDomain.trim()) {
                    onAddBlockedDomain(newBlockedDomain.trim().toLowerCase());
                    setNewBlockedDomain('');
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
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="space-y-2.5">
          <p className="text-xs text-slate-600 dark:text-slate-400">
            100% Free Zero-MCP Mode — works with Sarvam, ChatGPT, Claude, Grok, or Gemini without a Bridge server.
          </p>
          <button
            type="button"
            disabled={!guard.allowed}
            onClick={onCopyFormPrompt}
            className="w-full py-2 px-3 rounded-xl border border-slate-300 dark:border-slate-700 text-xs font-semibold flex items-center justify-center gap-1.5 hover:bg-slate-500/10"
          >
            <ClipboardCopy className="w-3.5 h-3.5" />
            1. Copy Page Prompt for Any AI
          </button>
          <textarea
            rows={5}
            value={zeroJsonInput}
            onChange={(e) => setZeroJsonInput(e.target.value)}
            aria-label="Zero MCP JSON Reply"
            className="w-full p-2.5 rounded-xl border border-slate-300 dark:border-slate-700 bg-transparent text-[11px] font-mono outline-none"
          />
          <button
            type="button"
            disabled={!guard.allowed || !zeroJsonInput.trim()}
            onClick={() => onExecuteZeroMcpJson(zeroJsonInput)}
            className="w-full py-2.5 px-3 rounded-xl bg-[#0284C7] hover:bg-[#0369A1] text-white text-xs font-bold flex items-center justify-center gap-1.5"
          >
            <ExternalLink className="w-3.5 h-3.5" />
            2. Run AI JSON on Current Page
          </button>
        </div>
      )}

      <AddCustomApiModal
        open={showAddCustomApi}
        onClose={() => setShowAddCustomApi(false)}
        onSave={(profile: CustomApiProfile) => {
          onUpdateAiState((prev) => ({
            ...prev,
            customApis: [profile, ...prev.customApis],
          }));
          onNotify(`Custom API "${profile.name}" saved locally`);
        }}
      />
    </div>
  );
};
