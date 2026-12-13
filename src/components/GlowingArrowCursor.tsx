import React, { useEffect, useRef, useState } from 'react';
import { sanitizeFlameActionText } from './BlueFlameHud';

export interface GlowingArrowCursorProps {
  visible: boolean;
  /** X coordinate as percentage (0-100) within the positioned viewport container */
  xPercent: number;
  /** Y coordinate as percentage (0-100) within the positioned viewport container */
  yPercent: number;
  /** Optional concise 1-line label next to the arrow */
  label?: string;
  /** Triggers a crisp 1.2x press pulse when true or incremented */
  clicking?: boolean;
}

interface TrailPoint {
  x: number;
  y: number;
}

/**
 * NavAI v1.4.0 16px Glowing Cyan-White Animated Arrow Cursor.
 * Smoothly glides between target coordinates with a 3-point fading trail
 * and 1.2x press pulse feedback.
 */
export const GlowingArrowCursor: React.FC<GlowingArrowCursorProps> = ({
  visible,
  xPercent,
  yPercent,
  label,
  clicking = false,
}) => {
  const [trail, setTrail] = useState<TrailPoint[]>([]);
  const [pulse, setPulse] = useState(false);
  const lastPosRef = useRef<TrailPoint>({ x: xPercent, y: yPercent });

  useEffect(() => {
    if (!visible) {
      setTrail([]);
      return;
    }
    const prev = lastPosRef.current;
    if (prev.x !== xPercent || prev.y !== yPercent) {
      setTrail((old) => [prev, ...old].slice(0, 3));
      lastPosRef.current = { x: xPercent, y: yPercent };
    }
  }, [visible, xPercent, yPercent]);

  useEffect(() => {
    if (!visible || !clicking) return;
    setPulse(true);
    const t = window.setTimeout(() => setPulse(false), 240);
    return () => window.clearTimeout(t);
  }, [visible, clicking, xPercent, yPercent]);

  if (!visible) return null;

  const safeLabel = label ? sanitizeFlameActionText(label) : '';

  return (
    <div
      data-testid="navai-glowing-arrow-cursor"
      className="pointer-events-none absolute inset-0 z-40 overflow-hidden"
      aria-hidden="true"
    >
      {/* 3-point fading motion trail */}
      {trail.map((pt, idx) => {
        const opacity = idx === 0 ? 0.48 : idx === 1 ? 0.28 : 0.14;
        const size = idx === 0 ? 8 : idx === 1 ? 6 : 4;
        return (
          <span
            key={`${idx}-${pt.x}-${pt.y}`}
            className="absolute rounded-full bg-[#4da3ff] transition-all duration-300"
            style={{
              left: `${pt.x}%`,
              top: `${pt.y}%`,
              width: `${size}px`,
              height: `${size}px`,
              opacity,
              transform: 'translate(-2px, -2px)',
              boxShadow: '0 0 10px rgba(77, 163, 255, 0.85)',
            }}
          />
        );
      })}

      {/* 16px Glowing Arrow Pointer */}
      <div
        className="absolute transition-[left,top,transform] duration-300 ease-out"
        style={{
          left: `${xPercent}%`,
          top: `${yPercent}%`,
          transform: `translate(-2px, -2px) scale(${pulse ? 1.2 : 1})`,
        }}
      >
        <div className="relative flex items-start gap-1.5">
          {pulse && (
            <span className="absolute -left-2 -top-2 w-7 h-7 rounded-full border-2 border-[#4da3ff] bg-[#1e6bff]/25 animate-ping" />
          )}
          <svg
            width="16"
            height="16"
            viewBox="0 0 18 18"
            fill="none"
            className="shrink-0 drop-shadow-[0_0_8px_rgba(77,163,255,0.95)]"
          >
            <path
              d="M2.2 1.8L15.6 8.3L9.4 10.1L7.3 16.2L2.2 1.8Z"
              fill="#eaf4ff"
              stroke="#1e6bff"
              strokeWidth="1.5"
              strokeLinejoin="round"
            />
          </svg>
          {safeLabel && (
            <span className="mt-2.5 max-w-[200px] truncate rounded-md border border-[#4da3ff]/65 bg-[#0a0f1a]/92 px-2 py-0.5 text-[10px] font-semibold text-[#eaf4ff] shadow-[0_4px_14px_rgba(30,107,255,0.45)]">
              {safeLabel}
            </span>
          )}
        </div>
      </div>
    </div>
  );
};
