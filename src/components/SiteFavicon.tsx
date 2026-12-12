import React, { useEffect, useMemo, useState } from 'react';
import { extractRootDomain, getFaviconCandidates } from '../core/urlUtils';

interface SiteFaviconProps {
  url: string;
  label: string;
  shortCode?: string;
  accentBg?: string;
  size?: number;
  roundedClass?: string;
  className?: string;
}

function renderBuiltInPortalEmblem(domain: string, imgSize: number): React.ReactNode | null {
  switch (domain) {
    case 'google.com':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <path
            fill="#4285F4"
            d="M22.5 12.23c0-.78-.07-1.53-.2-2.25H12v4.26h5.9a5.04 5.04 0 0 1-2.19 3.31v2.75h3.54c2.07-1.91 3.25-4.72 3.25-8.07z"
          />
          <path
            fill="#34A853"
            d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.54-2.75c-.98.66-2.24 1.05-3.74 1.05-2.88 0-5.32-1.94-6.19-4.55H2.15v2.84A11 11 0 0 0 12 23z"
          />
          <path
            fill="#FBBC05"
            d="M5.81 14.09A6.6 6.6 0 0 1 5.46 12c0-.72.13-1.43.35-2.09V7.07H2.15a11 11 0 0 0 0 9.86l3.66-2.84z"
          />
          <path
            fill="#EA4335"
            d="M12 5.36c1.62 0 3.07.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.15 7.07l3.66 2.84c.87-2.61 3.31-4.55 6.19-4.55z"
          />
        </svg>
      );
    case 'duckduckgo.com':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="12" cy="12" r="10.5" fill="#DE5833" />
          <circle cx="12" cy="12" r="6" fill="#FFFFFF" />
          <circle cx="10.5" cy="10.5" r="1.1" fill="#0F172A" />
          <path d="M12 12.5l5 1.2-5 1.6z" fill="#FACC15" />
        </svg>
      );
    case 'en.wikipedia.org':
    case 'wikipedia.org':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="5" fill="#3366CC" />
          <path
            fill="#FFFFFF"
            d="M6.2 7.5h2.1l2.1 5.8 1.6-4.2 1.6 4.2 2.1-5.8h2.1l-3.3 9h-1.8l-1.5-3.8-1.5 3.8H9.5l-3.3-9z"
          />
        </svg>
      );
    case 'serviceonline.bihar.gov.in':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="5" fill="#0F766E" />
          <path fill="#FFFFFF" d="M7 7h10v2.5H7zm0 4h10v2H7zm0 4h6v2H7z" />
          <circle cx="16.5" cy="16.5" r="2.2" fill="#34D399" />
        </svg>
      );
    case 'ssc.gov.in':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="5" fill="#1D4ED8" />
          <path
            fill="#FFFFFF"
            d="M12 5l6 3v4.2c0 3.7-2.5 6.4-6 7.3-3.5-.9-6-3.6-6-7.3V8l6-3z"
          />
        </svg>
      );
    case 'irctc.co.in':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="5" fill="#B45309" />
          <path
            fill="#FFFFFF"
            d="M7 6.5h10a2 2 0 0 1 2 2v5.5a2 2 0 0 1-2 2h-1.4l1.4 2h-2l-1.3-2h-3.4L9 18H7l1.4-2H7a2 2 0 0 1-2-2V8.5a2 2 0 0 1 2-2zm1.5 2.2v3.3h7V8.7h-7z"
          />
        </svg>
      );
    case 'scholarships.gov.in':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="5" fill="#047857" />
          <path
            fill="#FFFFFF"
            d="M12 5.5L4.5 9.2 12 13l7.5-3.8L12 5.5zm-5 5.4v3.4c0 1.8 2.2 3.2 5 3.2s5-1.4 5-3.2v-3.4l-5 2.5-5-2.5z"
          />
        </svg>
      );
    case 'digilocker.gov.in':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="5" fill="#4338CA" />
          <path
            fill="#FFFFFF"
            d="M7.5 11.2a3.5 3.5 0 0 1 6.7-1.2 2.8 2.8 0 0 1 2.8 2.8A2.7 2.7 0 0 1 14.3 15.5H8a2.5 2.5 0 0 1-.5-4.3z"
          />
        </svg>
      );
    case 'sarvam.ai':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="6" fill="#0284C7" />
          <path
            fill="#FFFFFF"
            d="M12 5.5l1.9 4.6 4.6 1.9-4.6 1.9L12 18.5l-1.9-4.6-4.6-1.9 4.6-1.9z"
          />
        </svg>
      );
    case 'chatgpt.com':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="6" fill="#0F766E" />
          <circle cx="12" cy="12" r="5" fill="none" stroke="#FFFFFF" strokeWidth="2" />
        </svg>
      );
    case 'grok.com':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <rect x="2" y="2" width="20" height="20" rx="6" fill="#0F172A" />
          <path
            d="M7 17L17 7M9 7h8v8"
            fill="none"
            stroke="#FFFFFF"
            strokeWidth="2.2"
            strokeLinecap="round"
          />
        </svg>
      );
    case 'github.com':
      return (
        <svg width={imgSize} height={imgSize} viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="12" cy="12" r="10" fill="#0F172A" />
          <path
            fill="#FFFFFF"
            d="M12 6.5a5.5 5.5 0 0 0-1.74 10.72c.28.05.38-.12.38-.27v-1.05c-1.54.34-1.86-.65-1.86-.65-.25-.64-.62-.81-.62-.81-.5-.34.04-.34.04-.34.56.04.85.57.85.57.5.85 1.3.6 1.62.46.05-.36.2-.6.35-.74-1.23-.14-2.52-.61-2.52-2.73 0-.6.22-1.1.57-1.48-.06-.14-.25-.71.05-1.48 0 0 .47-.15 1.53.57a5.3 5.3 0 0 1 2.78 0c1.06-.72 1.53-.57 1.53-.57.3.77.11 1.34.05 1.48.36.38.57.88.57 1.48 0 2.13-1.3 2.59-2.53 2.73.2.17.38.5.38 1.02v1.51c0 .15.1.32.38.27A5.5 5.5 0 0 0 12 6.5z"
          />
        </svg>
      );
    default:
      return null;
  }
}

export const SiteFavicon: React.FC<SiteFaviconProps> = ({
  url,
  label,
  shortCode,
  accentBg = '#0E7490',
  size = 40,
  roundedClass = 'rounded-xl',
  className = '',
}) => {
  const domain = useMemo(() => extractRootDomain(url), [url]);
  const candidates = useMemo(
    () => getFaviconCandidates(url, Math.max(64, size * 2)),
    [url, size]
  );
  const [candidateIdx, setCandidateIdx] = useState(0);

  useEffect(() => {
    setCandidateIdx(0);
  }, [url]);

  const monogram = useMemo(() => {
    if (shortCode && shortCode.trim()) {
      return shortCode.trim().slice(0, 2).toUpperCase();
    }
    const clean = (label || domain || 'NA').replace(/[^a-zA-Z0-9]/g, '');
    return (clean.slice(0, 2) || 'NA').toUpperCase();
  }, [label, shortCode, domain]);

  const imgSize = Math.max(14, Math.round(size * 0.64));
  const builtInEmblem = renderBuiltInPortalEmblem(domain, imgSize);

  if (builtInEmblem) {
    return (
      <span
        style={{ width: size, height: size }}
        className={`inline-flex items-center justify-center shrink-0 bg-white dark:bg-slate-800 border border-slate-200/80 dark:border-slate-700/80 shadow-xs overflow-hidden ${roundedClass} ${className}`}
      >
        {builtInEmblem}
      </span>
    );
  }

  const activeSrc = candidates[candidateIdx] ?? '';

  if (activeSrc) {
    return (
      <span
        style={{ width: size, height: size }}
        className={`inline-flex items-center justify-center shrink-0 bg-white dark:bg-slate-800 border border-slate-200/80 dark:border-slate-700/80 shadow-xs overflow-hidden ${roundedClass} ${className}`}
      >
        <img
          src={activeSrc}
          alt=""
          width={imgSize}
          height={imgSize}
          loading="lazy"
          decoding="async"
          referrerPolicy="no-referrer"
          onError={() => setCandidateIdx((idx) => idx + 1)}
          onLoad={(e) => {
            if (e.currentTarget.naturalWidth <= 1 || e.currentTarget.naturalHeight <= 1) {
              setCandidateIdx((idx) => idx + 1);
            }
          }}
          style={{ width: imgSize, height: imgSize }}
          className="object-contain select-none"
        />
      </span>
    );
  }

  return (
    <span
      style={{ width: size, height: size, backgroundColor: accentBg }}
      className={`inline-flex items-center justify-center shrink-0 text-white font-bold shadow-xs select-none ${
        size >= 40 ? 'text-sm' : size >= 28 ? 'text-[11px]' : 'text-[9px]'
      } ${roundedClass} ${className}`}
    >
      {monogram}
    </span>
  );
};
