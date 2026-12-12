import React, { useState } from 'react';
import { Eye, EyeOff, X } from 'lucide-react';
import { CustomApiAuthMethod, CustomApiProfile, createCustomApiProfile } from '../core/aiAutomation';

interface AddCustomApiModalProps {
  open: boolean;
  onClose: () => void;
  onSave: (profile: CustomApiProfile) => void;
}

export const AddCustomApiModal: React.FC<AddCustomApiModalProps> = ({
  open,
  onClose,
  onSave,
}) => {
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [apiHost, setApiHost] = useState('');
  const [authMethod, setAuthMethod] = useState<CustomApiAuthMethod>('Bearer Token');
  const [headerName, setHeaderName] = useState('X-API-Key');
  const [token, setToken] = useState('');
  const [showToken, setShowToken] = useState(false);
  const [useInMyChats, setUseInMyChats] = useState(true);
  const [error, setError] = useState<string | null>(null);

  if (!open) return null;

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    const result = createCustomApiProfile({
      name,
      description,
      apiHost,
      authMethod,
      headerName,
      token,
      useInMyChats,
    });
    if (!result.ok) {
      setError(result.error);
      return;
    }
    onSave(result.profile);
    setName('');
    setDescription('');
    setApiHost('');
    setToken('');
    setUseInMyChats(true);
    onClose();
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Add Custom API"
    >
      <form
        onSubmit={handleSubmit}
        className="w-full max-w-md max-h-[90vh] overflow-y-auto rounded-3xl bg-white dark:bg-[#0F172A] text-slate-900 dark:text-slate-100 border border-slate-200 dark:border-slate-800 p-6 shadow-2xl space-y-4"
      >
        <div className="flex items-start justify-between gap-3">
          <div>
            <h3 className="text-lg font-bold text-slate-900 dark:text-white">Add Custom API</h3>
            <p className="text-xs text-slate-600 dark:text-slate-400 mt-1 leading-relaxed">
              Store a key for an external API used in NavAI chats or browser connectors. Saved locally and never exposed.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Add Custom API dialog"
            className="w-8 h-8 rounded-full flex items-center justify-center hover:bg-slate-100 dark:hover:bg-slate-800 shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="space-y-3">
          <div>
            <label htmlFor="custom-api-name" className="block text-xs font-semibold mb-1">
              Name
            </label>
            <input
              id="custom-api-name"
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Sarvam AI Custom or Grok xAI"
              className="w-full h-10 px-3.5 rounded-2xl border border-slate-300 dark:border-slate-700 bg-transparent text-xs outline-none focus:border-[#0284C7]"
            />
          </div>

          <div>
            <label htmlFor="custom-api-desc" className="block text-xs font-semibold mb-1">
              Description
            </label>
            <input
              id="custom-api-desc"
              type="text"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Explain what this does in a few words"
              className="w-full h-10 px-3.5 rounded-2xl border border-slate-300 dark:border-slate-700 bg-transparent text-xs outline-none focus:border-[#0284C7]"
            />
          </div>

          <div>
            <label htmlFor="custom-api-host" className="block text-xs font-semibold mb-1">
              API host
            </label>
            <input
              id="custom-api-host"
              type="text"
              value={apiHost}
              onChange={(e) => setApiHost(e.target.value)}
              placeholder="Add host (e.g. api.sarvam.ai or *.example.com)"
              className="w-full h-10 px-3.5 rounded-2xl border border-slate-300 dark:border-slate-700 bg-transparent text-xs outline-none focus:border-[#0284C7]"
            />
            <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-1">
              Public HTTPS host only. Use *.example.com for subdomains. The key is sent only to this host.
            </p>
          </div>

          <div>
            <label htmlFor="custom-api-auth" className="block text-xs font-semibold mb-1">
              How the API authenticates
            </label>
            <select
              id="custom-api-auth"
              value={authMethod}
              onChange={(e) => setAuthMethod(e.target.value as CustomApiAuthMethod)}
              className="w-full h-10 px-3 rounded-2xl border border-slate-300 dark:border-slate-700 bg-white dark:bg-[#0F172A] text-xs outline-none focus:border-[#0284C7]"
            >
              <option value="Bearer Token">Bearer Token</option>
              <option value="Basic Authentication Header">Basic Authentication Header</option>
              <option value="Custom Header">Custom Header</option>
            </select>
          </div>

          {authMethod === 'Custom Header' && (
            <div>
              <label htmlFor="custom-api-header-name" className="block text-xs font-semibold mb-1">
                Header Name
              </label>
              <input
                id="custom-api-header-name"
                type="text"
                value={headerName}
                onChange={(e) => setHeaderName(e.target.value)}
                placeholder="X-API-Key"
                className="w-full h-10 px-3.5 rounded-2xl border border-slate-300 dark:border-slate-700 bg-transparent text-xs font-mono outline-none focus:border-[#0284C7]"
              />
            </div>
          )}

          <div>
            <label htmlFor="custom-api-token" className="block text-xs font-semibold mb-1">
              Token
            </label>
            <div className="relative flex items-center">
              <input
                id="custom-api-token"
                type={showToken ? 'text' : 'password'}
                value={token}
                onChange={(e) => setToken(e.target.value)}
                placeholder="sk-live..."
                className="w-full h-10 pl-3.5 pr-10 rounded-2xl border border-slate-300 dark:border-slate-700 bg-transparent text-xs font-mono outline-none focus:border-[#0284C7]"
              />
              <button
                type="button"
                onClick={() => setShowToken((v) => !v)}
                aria-label={showToken ? 'Hide token' : 'Show token'}
                className="absolute right-2.5 w-7 h-7 rounded-full flex items-center justify-center text-slate-500 hover:text-slate-800 dark:hover:text-slate-200"
              >
                {showToken ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
              </button>
            </div>
            <p className="text-[11px] text-slate-500 dark:text-slate-400 mt-1">
              Saved once and never shown again. You can replace it later.
            </p>
          </div>

          <label className="flex items-center gap-2 pt-1 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={useInMyChats}
              onChange={(e) => setUseInMyChats(e.target.checked)}
              className="w-4 h-4 rounded accent-[#0284C7]"
            />
            <span className="text-xs font-medium">Use in my chats</span>
          </label>

          {error && (
            <p className="text-xs font-medium text-red-600 dark:text-red-400">{error}</p>
          )}
        </div>

        <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-200 dark:border-slate-800">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 rounded-full bg-slate-100 dark:bg-slate-800 hover:bg-slate-200 dark:hover:bg-slate-700 text-xs font-semibold transition-colors"
          >
            Back
          </button>
          <button
            type="submit"
            disabled={!name.trim() || !apiHost.trim() || !token.trim()}
            className="px-5 py-2 rounded-full bg-[#0284C7] hover:bg-[#0369A1] text-white text-xs font-semibold disabled:bg-slate-400 dark:disabled:bg-slate-700 disabled:text-white disabled:cursor-not-allowed transition-colors"
          >
            Save
          </button>
        </div>
      </form>
    </div>
  );
};
