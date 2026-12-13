import React, { useEffect, useRef } from 'react';
import { Pause, Play, Square } from 'lucide-react';

export interface BlueFlameHudProps {
  visible: boolean;
  stepText: string;
  health?: 'green' | 'amber' | 'red';
  paused?: boolean;
  onTogglePause?: () => void;
  onStop?: () => void;
  compact?: boolean;
  className?: string;
}

/**
 * Strips generic filler labels like "Thinking..." so the Flame HUD always
 * displays a crisp, real-time present-tense English action line.
 */
export function sanitizeFlameActionText(raw: string): string {
  const cleaned = (raw || '')
    .replace(/\bthinking\b\.*/gi, '')
    .replace(/^[\s\-–—:|]+/, '')
    .replace(/\s+/g, ' ')
    .trim();
  if (!cleaned) return 'Scanning visible page controls';
  return cleaned.length > 72 ? `${cleaned.slice(0, 69)}...` : cleaned;
}

/**
 * NavAI v1.4.0 Centered 50%-Width Animated Blue-Cyan Flame HUD.
 * Renders a 60fps flowing blue-cyan flame ribbon (#1e6bff / #4da3ff / #eaf4ff on #0a0f1a)
 * with 1-line English status text, connection health dot, optional Pause/Resume, and instant red STOP.
 */
export const BlueFlameHud: React.FC<BlueFlameHudProps> = ({
  visible,
  stepText,
  health = 'green',
  paused = false,
  onTogglePause,
  onStop,
  compact = false,
  className = '',
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    if (!visible) return;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let rafId = 0;
    let phase = 0;

    const renderFrame = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const rect = canvas.getBoundingClientRect();
      const w = Math.max(200, Math.floor(rect.width || 420));
      const h = Math.max(30, Math.floor(rect.height || 36));
      if (canvas.width !== Math.floor(w * dpr) || canvas.height !== Math.floor(h * dpr)) {
        canvas.width = Math.floor(w * dpr);
        canvas.height = Math.floor(h * dpr);
      }
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      // Deep midnight flame bed (#0a0f1a)
      ctx.fillStyle = '#0a0f1a';
      ctx.fillRect(0, 0, w, h);

      phase += paused ? 0.015 : 0.065;

      // Ambient electric blue glow base
      const glow = ctx.createLinearGradient(0, h, 0, 0);
      glow.addColorStop(0, 'rgba(30, 107, 255, 0.56)');
      glow.addColorStop(0.55, 'rgba(77, 163, 255, 0.24)');
      glow.addColorStop(1, 'rgba(10, 15, 26, 0.02)');
      ctx.fillStyle = glow;
      ctx.fillRect(0, 0, w, h);

      // Three layered undulating flame tongues (#1e6bff -> #4da3ff -> #eaf4ff)
      const layers = [
        { amp: h * 0.26, freq: 0.022, speed: 1.0, base: h * 0.62, color: 'rgba(30, 107, 255, 0.72)' },
        { amp: h * 0.21, freq: 0.035, speed: 1.55, base: h * 0.74, color: 'rgba(77, 163, 255, 0.78)' },
        { amp: h * 0.14, freq: 0.052, speed: 2.2, base: h * 0.86, color: 'rgba(234, 244, 255, 0.82)' },
      ];

      for (const layer of layers) {
        ctx.beginPath();
        ctx.moveTo(0, h);
        for (let x = 0; x <= w; x += 6) {
          const edgeEnvelope = Math.sin((x / w) * Math.PI);
          const wave =
            Math.sin(x * layer.freq + phase * layer.speed) * 0.6 +
            Math.cos(x * layer.freq * 1.8 - phase * layer.speed * 1.25) * 0.4;
          const y = layer.base - Math.abs(wave) * layer.amp * (0.45 + 0.55 * edgeEnvelope);
          ctx.lineTo(x, y);
        }
        ctx.lineTo(w, h);
        ctx.closePath();
        ctx.fillStyle = layer.color;
        ctx.fill();
      }

      // Rising cyan-white embers
      for (let i = 0; i < 8; i++) {
        const sparkX = ((i * 67 + phase * 28) % (w - 24)) + 12;
        const sparkProgress = ((phase * 0.55 + i * 0.37) % 1);
        const sparkY = h - 4 - sparkProgress * (h - 10);
        const alpha = (1 - sparkProgress) * 0.75;
        ctx.beginPath();
        ctx.arc(sparkX, sparkY, 1.35, 0, Math.PI * 2);
        ctx.fillStyle = `rgba(234, 244, 255, ${alpha.toFixed(2)})`;
        ctx.fill();
      }

      rafId = window.requestAnimationFrame(renderFrame);
    };

    rafId = window.requestAnimationFrame(renderFrame);
    return () => window.cancelAnimationFrame(rafId);
  }, [visible, paused]);

  if (!visible) return null;

  const displayStep = sanitizeFlameActionText(stepText);
  const dotClass =
    health === 'red'
      ? 'bg-red-400 shadow-[0_0_8px_#f87171]'
      : health === 'amber'
        ? 'bg-amber-300 shadow-[0_0_8px_#fcd34d]'
        : 'bg-emerald-400 shadow-[0_0_8px_#34d399]';

  return (
    <div
      data-testid="navai-blue-flame-hud"
      className={`pointer-events-none fixed inset-x-0 bottom-2 z-50 flex justify-center px-3 ${className}`}
    >
      <div
        className={`pointer-events-auto relative overflow-hidden rounded-full border border-[#4da3ff]/65 bg-[#0a0f1a] shadow-[0_6px_26px_rgba(30,107,255,0.45)] flex items-center gap-2 ${
          compact
            ? 'w-[86%] max-w-[360px] h-9 px-2.5'
            : 'w-[50%] min-w-[260px] max-w-[560px] h-10 px-3'
        }`}
      >
        <canvas
          ref={canvasRef}
          aria-hidden="true"
          className="absolute inset-0 w-full h-full opacity-95 pointer-events-none"
        />

        <div className="relative z-10 flex items-center gap-2 w-full min-w-0">
          <span
            className={`w-2 h-2 rounded-full shrink-0 ${dotClass} ${paused ? '' : 'animate-pulse'}`}
            title={`AI Bridge Health: ${health}`}
          />
          <span
            data-testid="navai-blue-flame-text"
            className="flex-1 min-w-0 truncate text-[11.5px] font-semibold tracking-tight text-[#eaf4ff] drop-shadow-[0_1px_3px_rgba(10,15,26,0.95)]"
            title={displayStep}
          >
            {paused ? `Paused — ${displayStep}` : displayStep}
          </span>

          {onTogglePause && (
            <button
              type="button"
              onClick={onTogglePause}
              data-testid="navai-flame-pause-btn"
              title={paused ? 'Resume AI automation' : 'Pause AI automation'}
              className="shrink-0 h-6 px-2 rounded-full bg-[#0a0f1a]/80 hover:bg-[#1e6bff]/80 border border-[#4da3ff]/50 text-[#eaf4ff] text-[10px] font-bold inline-flex items-center gap-1 transition-colors cursor-pointer"
            >
              {paused ? <Play className="w-2.5 h-2.5" /> : <Pause className="w-2.5 h-2.5" />}
              <span className="hidden sm:inline">{paused ? 'Resume' : 'Pause'}</span>
            </button>
          )}

          {onStop && (
            <button
              type="button"
              onClick={onStop}
              data-testid="navai-flame-stop-btn"
              title="Emergency STOP AI automation"
              className="shrink-0 h-6 px-2.5 rounded-full bg-red-600 hover:bg-red-500 border border-red-300/60 text-white text-[10px] font-extrabold tracking-wide inline-flex items-center gap-1 shadow-[0_0_12px_rgba(239,68,68,0.6)] transition-colors cursor-pointer"
            >
              <Square className="w-2.5 h-2.5 fill-current" />
              STOP
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
