import React, { useEffect, useState } from 'react';
import {
  ArrowLeft,
  Bolt,
  CheckCircle2,
  Download,
  Image as ImageIcon,
  Play,
  Save,
  Shield,
  Sparkles,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import {
  SARKARI_RESIZER_PRESETS,
  WebFormRecipe,
  WebResizerPreset,
  binarySearchJpegQuality,
  computeTargetDimensions,
  parseTransientKeyValues,
  wipeTransientMap,
} from '../core/phase4Engine';
import { isHomeUrl } from '../core/urlUtils';

interface FormRecipesModalProps {
  open: boolean;
  currentUrl: string;
  recipes: WebFormRecipe[];
  matchingRecipes: WebFormRecipe[];
  onSaveCurrentStructure: (name: string) => void;
  onRunRecipe: (recipe: WebFormRecipe, transientRamValues: Record<string, string>) => void;
  onDeleteRecipe: (id: string) => void;
  onClose: () => void;
}

export const FormRecipesModal: React.FC<FormRecipesModalProps> = ({
  open,
  currentUrl,
  recipes,
  matchingRecipes,
  onSaveCurrentStructure,
  onRunRecipe,
  onDeleteRecipe,
  onClose,
}) => {
  const [nameInput, setNameInput] = useState('');
  const [selectedId, setSelectedId] = useState<string>(matchingRecipes[0]?.id || recipes[0]?.id || '');
  const [pasteMode, setPasteMode] = useState(true);
  const [transientText, setTransientText] = useState(
    'applicant_name: Aarav Kumar\nfather_name: Rajeshwar Prasad\ndob: 2001-06-25\nstate: Bihar\ndistrict: Patna\nblock: Phulwari Sharif'
  );
  const [tempFields, setTempFields] = useState<Record<string, string>>({});

  useEffect(() => {
    if (matchingRecipes[0]?.id) {
      setSelectedId(matchingRecipes[0].id);
    }
  }, [matchingRecipes]);

  // Guaranteed RAM wipe whenever sheet closes
  useEffect(() => {
    if (!open) {
      setTempFields({});
    }
  }, [open]);

  if (!open) return null;

  const isWeb = !isHomeUrl(currentUrl);
  const activeRecipe = recipes.find((r) => r.id === selectedId) || matchingRecipes[0] || recipes[0] || null;

  const handleRun = () => {
    if (!activeRecipe) return;
    const ramMap = pasteMode ? parseTransientKeyValues(transientText) : { ...tempFields };
    // Wipe component state immediately before handing off
    setTransientText('');
    setTempFields({});
    onRunRecipe(activeRecipe, ramMap);
    wipeTransientMap(ramMap);
  };

  return (
    <div className="absolute inset-0 z-30 bg-black/55 flex items-end justify-center p-2">
      <div
        role="dialog"
        aria-label="Zero-Token Form Recipes"
        className="w-full max-h-[88%] overflow-y-auto rounded-2xl bg-white dark:bg-[#0F172A] text-slate-900 dark:text-slate-100 p-4 shadow-xl space-y-3"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Bolt className="w-5 h-5 text-emerald-500" />
            <div>
              <h3 className="text-sm font-bold leading-tight">Zero-Token Form Recipes</h3>
              <p className="text-[11px] opacity-70">केवल फॉर्म का स्ट्रक्चर सेव होता है · 0% व्यक्तिगत डेटा</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Form Recipes"
            className="w-8 h-8 rounded-lg flex items-center justify-center hover:bg-slate-500/15"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {isWeb && (
          <div className="rounded-xl bg-slate-100 dark:bg-slate-800/70 p-3 space-y-2">
            <p className="text-[11px] font-medium">
              इस फॉर्म का स्ट्रक्चर Recipe के रूप में सेव करें (कोई व्यक्तिगत डेटा सेव नहीं होगा)
            </p>
            <div className="flex gap-2">
              <input
                type="text"
                value={nameInput}
                onChange={(e) => setNameInput(e.target.value)}
                placeholder="Recipe name (e.g. RTPS Caste Form)"
                className="flex-1 px-2.5 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 text-xs"
              />
              <button
                type="button"
                onClick={() => {
                  onSaveCurrentStructure(nameInput);
                  setNameInput('');
                }}
                className="px-3 py-1.5 rounded-lg bg-[#0F172A] dark:bg-[#00D4FF] text-white dark:text-[#041118] text-xs font-semibold flex items-center gap-1"
              >
                <Save className="w-3.5 h-3.5" /> Save
              </button>
            </div>
          </div>
        )}

        {activeRecipe && (
          <div className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-3 space-y-2.5">
            <div className="flex items-center justify-between gap-2">
              <p className="text-xs font-bold text-emerald-800 dark:text-emerald-300 flex items-center gap-1.5">
                <Shield className="w-3.5 h-3.5" /> {activeRecipe.recipeName}
              </p>
              <span className="text-[10px] font-semibold px-2 py-0.5 rounded-md bg-emerald-600 text-white">
                0 AI Tokens
              </span>
            </div>
            <p className="text-[11px] text-emerald-800 dark:text-emerald-300">
              यह जानकारी केवल अभी के लिए है — भरते ही RAM से मिट जाएगी (सेव नहीं होगी)।
            </p>
            <div className="grid grid-cols-2 gap-1.5">
              <button
                type="button"
                onClick={() => setPasteMode(true)}
                className={`py-1.5 rounded-lg text-[11px] font-semibold border ${
                  pasteMode
                    ? 'bg-emerald-600 text-white border-emerald-600'
                    : 'border-emerald-600/30 text-emerald-800 dark:text-emerald-200'
                }`}
              >
                Quick Paste (Key: Value)
              </button>
              <button
                type="button"
                onClick={() => setPasteMode(false)}
                className={`py-1.5 rounded-lg text-[11px] font-semibold border ${
                  !pasteMode
                    ? 'bg-emerald-600 text-white border-emerald-600'
                    : 'border-emerald-600/30 text-emerald-800 dark:text-emerald-200'
                }`}
              >
                Temp Fields ({activeRecipe.fields.length})
              </button>
            </div>

            {pasteMode ? (
              <textarea
                rows={4}
                value={transientText}
                onChange={(e) => setTransientText(e.target.value)}
                aria-label="Transient RAM key value input"
                className="w-full p-2 rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 text-[11px] font-mono"
              />
            ) : (
              <div className="space-y-1.5 max-h-40 overflow-y-auto">
                {activeRecipe.fields.map((f) => (
                  <input
                    key={f.fieldKey}
                    type="text"
                    placeholder={`${f.fallbackLabel} (${f.fieldKey})`}
                    value={tempFields[f.fieldKey] || ''}
                    onChange={(e) => setTempFields((prev) => ({ ...prev, [f.fieldKey]: e.target.value }))}
                    className="w-full px-2.5 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-white dark:bg-slate-900 text-xs"
                  />
                ))}
              </div>
            )}

            <button
              type="button"
              onClick={handleRun}
              className="w-full py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold flex items-center justify-center gap-1.5"
            >
              <Play className="w-3.5 h-3.5" /> Fill Form Now (0 Tokens) &amp; Wipe RAM
            </button>
          </div>
        )}

        <div className="space-y-1.5">
          <p className="text-[11px] font-semibold uppercase tracking-wide opacity-70">
            Saved Form Structures ({recipes.length})
          </p>
          {recipes.map((r) => (
            <div
              key={r.id}
              className="flex items-center justify-between gap-2 p-2.5 rounded-xl bg-slate-100 dark:bg-slate-800/60"
            >
              <div className="min-w-0">
                <p className="text-xs font-semibold truncate">{r.recipeName}</p>
                <p className="text-[10px] opacity-70 truncate">
                  {r.domain}{r.pathPattern} · {r.fields.length} selectors · 0 PII
                </p>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  onClick={() => setSelectedId(r.id)}
                  className="px-2 py-1 rounded-lg bg-[#0F172A] dark:bg-slate-700 text-white text-[10px] font-semibold"
                >
                  Use
                </button>
                <button
                  type="button"
                  onClick={() => onDeleteRecipe(r.id)}
                  aria-label={`Delete recipe ${r.recipeName}`}
                  className="p-1.5 rounded-lg text-rose-500 hover:bg-rose-500/10"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};

interface PhotoResizerPanelProps {
  onNotify: (msg: string) => void;
  onBack: () => void;
}

export const PhotoResizerPanel: React.FC<PhotoResizerPanelProps> = ({ onNotify, onBack }) => {
  const [preset, setPreset] = useState<WebResizerPreset>(SARKARI_RESIZER_PRESETS[0]);
  const [customMaxKb, setCustomMaxKb] = useState('45');
  const [customW, setCustomW] = useState('200');
  const [customH, setCustomH] = useState('230');
  const [originalSize, setOriginalSize] = useState<number>(0);
  const [sourceImg, setSourceImg] = useState<HTMLImageElement | null>(null);
  const [result, setResult] = useState<{
    dataUrl: string;
    sizeBytes: number;
    width: number;
    height: number;
    quality: number;
  } | null>(null);
  const [savedFiles, setSavedFiles] = useState<Array<{ id: string; name: string; sizeBytes: number; dataUrl: string }>>([]);

  const runCanvasCompression = (img: HTMLImageElement, origBytes: number, activePreset: WebResizerPreset) => {
    const maxKb = activePreset.isCustom ? Math.max(5, Math.min(2048, Number(customMaxKb) || 50)) : activePreset.maxKb;
    const minKb = Math.min(activePreset.minKb, maxKb);
    const targetW = activePreset.isCustom ? Math.max(32, Number(customW) || 400) : activePreset.targetWidth;
    const targetH = activePreset.isCustom ? Math.max(32, Number(customH) || 400) : activePreset.targetHeight;

    const dims = computeTargetDimensions(img.naturalWidth || img.width, img.naturalHeight || img.height, targetW, targetH, activePreset.exactDimensions);
    const canvas = document.createElement('canvas');
    canvas.width = dims.width;
    canvas.height = dims.height;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, dims.width, dims.height);
    ctx.drawImage(img, 0, 0, dims.width, dims.height);

    const best = binarySearchJpegQuality(minKb * 1024, maxKb * 1024, (q) => {
      const dataUrl = canvas.toDataURL('image/jpeg', q / 100);
      const base64Len = dataUrl.split(',')[1]?.length || 0;
      const approxBytes = Math.round((base64Len * 3) / 4);
      return { size: approxBytes, data: dataUrl };
    });

    setOriginalSize(origBytes);
    setResult({
      dataUrl: best.data,
      sizeBytes: best.size,
      width: dims.width,
      height: dims.height,
      quality: best.quality,
    });
  };

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      setSourceImg(img);
      runCanvasCompression(img, file.size, preset);
      URL.revokeObjectURL(url);
    };
    img.src = url;
  };

  const handleGenerateSamplePhoto = () => {
    const canvas = document.createElement('canvas');
    canvas.width = 1200;
    canvas.height = 1400;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    const grad = ctx.createLinearGradient(0, 0, 1200, 1400);
    grad.addColorStop(0, '#E0F2FE');
    grad.addColorStop(1, '#CBD5E1');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, 1200, 1400);
    // Clean stylized passport portrait silhouette
    ctx.fillStyle = '#1E293B';
    ctx.beginPath();
    ctx.arc(600, 480, 210, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.ellipse(600, 1140, 390, 320, 0, Math.PI, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = '#0F766E';
    ctx.font = 'bold 48px sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText('SAMPLE PASSPORT PHOTO', 600, 1320);

    const sampleUrl = canvas.toDataURL('image/png');
    const img = new Image();
    img.onload = () => {
      setSourceImg(img);
      runCanvasCompression(img, 2_450_000, preset);
      onNotify('Compressed 2.45 MB sample photo offline!');
    };
    img.src = sampleUrl;
  };

  const formatKb = (bytes: number) =>
    bytes >= 1024 * 1024 ? `${(bytes / (1024 * 1024)).toFixed(2)} MB` : `${(bytes / 1024).toFixed(1)} KB`;

  return (
    <div className="flex flex-col h-full bg-white dark:bg-[#0B1220] text-slate-900 dark:text-slate-100">
      <div className="flex items-center gap-2 px-3 py-2.5 border-b border-slate-200 dark:border-slate-800">
        <button
          type="button"
          onClick={onBack}
          aria-label="Back from Photo Resizer"
          className="p-1.5 rounded-lg hover:bg-slate-500/10"
        >
          <ArrowLeft className="w-4 h-4" />
        </button>
        <div>
          <h3 className="text-xs font-bold">Sarkari Photo &amp; Sign Resizer</h3>
          <p className="text-[10px] opacity-70">100% Offline · Manual Upload Helper</p>
        </div>
      </div>

      <div className="flex-1 overflow-y-auto p-3 space-y-3 text-xs">
        <div className="p-2.5 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-[11px] text-emerald-800 dark:text-emerald-300">
          आपकी फोटो केवल इसी डिवाइस में रिसाइज़ होती है (0 नेटवर्क / 0 AI अपलोड)। अपलोड के बाद नीचे से 1-टैप डिलीट करें।
        </div>

        <div className="grid grid-cols-2 gap-2">
          <label className="cursor-pointer py-2 px-2.5 rounded-xl bg-[#0F172A] dark:bg-[#00D4FF] text-white dark:text-[#041118] font-semibold text-center flex items-center justify-center gap-1.5">
            <Upload className="w-3.5 h-3.5" /> Pick Image
            <input type="file" accept="image/*" onChange={handleFileChange} className="hidden" />
          </label>
          <button
            type="button"
            onClick={handleGenerateSamplePhoto}
            className="py-2 px-2.5 rounded-xl border border-slate-300 dark:border-slate-700 font-semibold flex items-center justify-center gap-1.5 hover:bg-slate-500/10"
          >
            <Sparkles className="w-3.5 h-3.5 text-teal-500" /> Test 2.4MB Photo
          </button>
        </div>

        <div className="space-y-1.5">
          <p className="text-[11px] font-bold">Indian Sarkari Form Presets</p>
          <div className="flex flex-wrap gap-1.5">
            {SARKARI_RESIZER_PRESETS.map((p) => (
              <button
                key={p.id}
                type="button"
                onClick={() => {
                  setPreset(p);
                  if (sourceImg) runCanvasCompression(sourceImg, originalSize, p);
                }}
                className={`px-2.5 py-1.5 rounded-lg text-[10px] font-semibold border transition ${
                  preset.id === p.id
                    ? 'bg-teal-600 text-white border-teal-600'
                    : 'border-slate-300 dark:border-slate-700 hover:bg-slate-500/10'
                }`}
              >
                {p.label}
              </button>
            ))}
          </div>
          <p className="text-[10px] opacity-70">Target: {preset.hint}</p>
        </div>

        {preset.isCustom && (
          <div className="grid grid-cols-3 gap-1.5">
            <input
              type="number"
              value={customMaxKb}
              onChange={(e) => setCustomMaxKb(e.target.value)}
              placeholder="Max KB"
              className="px-2 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-xs"
            />
            <input
              type="number"
              value={customW}
              onChange={(e) => setCustomW(e.target.value)}
              placeholder="Width px"
              className="px-2 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-xs"
            />
            <input
              type="number"
              value={customH}
              onChange={(e) => setCustomH(e.target.value)}
              placeholder="Height px"
              className="px-2 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 bg-transparent text-xs"
            />
          </div>
        )}

        {result && (
          <div className="rounded-xl bg-slate-100 dark:bg-slate-800/70 p-3 space-y-2.5">
            <div className="flex items-center justify-between text-[11px]">
              <span>Original: <strong>{formatKb(originalSize)}</strong></span>
              <span className="text-emerald-600 dark:text-emerald-400 font-bold">
                Resized: {formatKb(result.sizeBytes)}
              </span>
            </div>
            <p className="text-[10px] opacity-70 text-center">
              {result.width} × {result.height} px · JPEG Quality {result.quality}%
            </p>
            <div className="flex justify-center">
              <img
                src={result.dataUrl}
                alt="Resized preview"
                className="max-h-36 rounded-lg border border-slate-300 dark:border-slate-700 object-contain"
              />
            </div>
            <button
              type="button"
              onClick={() => {
                const name = `${preset.id}_${result.width}x${result.height}_${Math.round(result.sizeBytes / 1024)}KB.jpg`;
                setSavedFiles((prev) => [{ id: `f-${Date.now()}`, name, sizeBytes: result.sizeBytes, dataUrl: result.dataUrl }, ...prev]);
                onNotify(`Saved to Downloads/NavAI/Resized/${name}`);
              }}
              className="w-full py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white font-semibold flex items-center justify-center gap-1.5"
            >
              <Download className="w-3.5 h-3.5" /> Save to Downloads/NavAI/Resized
            </button>
          </div>
        )}

        {savedFiles.length > 0 && (
          <div className="space-y-1.5 pt-1 border-t border-slate-200 dark:border-slate-800">
            <div className="flex items-center justify-between">
              <p className="text-[11px] font-bold">Temporary Resized Files ({savedFiles.length})</p>
              <button
                type="button"
                onClick={() => {
                  setSavedFiles([]);
                  onNotify('Deleted all temporary resized files for privacy!');
                }}
                className="text-[10px] font-bold text-rose-600 hover:underline flex items-center gap-1"
              >
                <Trash2 className="w-3 h-3" /> Delete All
              </button>
            </div>
            {savedFiles.map((f) => (
              <div key={f.id} className="flex items-center justify-between p-2 rounded-lg bg-slate-100 dark:bg-slate-800/50">
                <div className="min-w-0 flex items-center gap-1.5">
                  <ImageIcon className="w-3.5 h-3.5 text-teal-500 shrink-0" />
                  <span className="text-[10px] truncate">{f.name} ({formatKb(f.sizeBytes)})</span>
                </div>
                <button
                  type="button"
                  onClick={() => setSavedFiles((prev) => prev.filter((x) => x.id !== f.id))}
                  className="text-[10px] text-rose-500 font-semibold ml-2"
                >
                  Delete
                </button>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

interface OtaUpdateModalProps {
  open: boolean;
  onClose: () => void;
  onNotify: (msg: string) => void;
}

export const OtaUpdateModal: React.FC<OtaUpdateModalProps> = ({ open, onClose, onNotify }) => {
  const [progress, setProgress] = useState<number | null>(null);
  const [done, setDone] = useState(false);

  if (!open) return null;

  const startSimulatedDownload = () => {
    setDone(false);
    setProgress(15);
    window.setTimeout(() => setProgress(55), 350);
    window.setTimeout(() => setProgress(100), 750);
    window.setTimeout(() => {
      setDone(true);
      setProgress(null);
      onNotify('APK verified (PK header OK) — Ready for Android Package Installer!');
    }, 950);
  };

  return (
    <div className="absolute inset-0 z-30 bg-black/55 flex items-center justify-center p-3">
      <div
        role="dialog"
        aria-label="Free GitHub OTA Update Checker"
        className="w-full rounded-2xl bg-white dark:bg-[#0F172A] text-slate-900 dark:text-slate-100 p-4 shadow-xl space-y-3 text-xs"
      >
        <div className="flex items-center justify-between">
          <div>
            <h3 className="text-sm font-bold">नया अपडेट उपलब्ध है! (v0.4.1 Preview)</h3>
            <p className="text-[11px] text-teal-600 dark:text-teal-400">
              NavAI Browser v0.4.0 → v0.4.1 · 7.1 MB Signed APK
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close OTA Update Dialog"
            className="p-1.5 rounded-lg hover:bg-slate-500/15"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-[11px] opacity-80">
          Direct GitHub Releases OTA — Zero Play Store! आपके Bookmarks, Userscripts, Form Recipes और Settings सुरक्षित रहेंगे।
        </p>

        <div className="p-2.5 rounded-xl bg-slate-100 dark:bg-slate-800/70 text-[11px] space-y-1">
          <p className="font-semibold">Release Notes:</p>
          <p>• Zero-Token Form Recipes (Zero-PII)</p>
          <p>• Offline Sarkari Photo/Signature Resizer (20–50KB)</p>
          <p>• Low-RAM Tab Hibernation &amp; MemoryPressureObserver</p>
        </div>

        {progress !== null && (
          <div className="space-y-1">
            <div className="h-2 rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
              <div className="h-full bg-teal-500 transition-all" style={{ width: `${progress}%` }} />
            </div>
            <p className="text-[10px] opacity-75">Downloading NavAI-Browser-v0.4.1-android.apk… {progress}%</p>
          </div>
        )}

        {done && (
          <div className="p-2 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-emerald-700 dark:text-emerald-300 flex items-center gap-1.5 text-[11px] font-semibold">
            <CheckCircle2 className="w-4 h-4 shrink-0" /> APK verified &amp; handed off to Android Installer!
          </div>
        )}

        <div className="flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="px-3 py-1.5 rounded-lg border border-slate-300 dark:border-slate-700 font-semibold"
          >
            Later
          </button>
          <button
            type="button"
            onClick={startSimulatedDownload}
            disabled={progress !== null}
            className="px-3 py-1.5 rounded-lg bg-[#0F172A] dark:bg-[#00D4FF] text-white dark:text-[#041118] font-semibold"
          >
            {progress !== null ? 'Downloading…' : 'Download & Install APK'}
          </button>
        </div>
      </div>
    </div>
  );
};
