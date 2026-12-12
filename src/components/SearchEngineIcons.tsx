import React from 'react';
import { SearchEngineId } from '../core/urlUtils';

interface SearchEngineLogoProps {
  engine: SearchEngineId;
  size?: number;
  className?: string;
}

export const SearchEngineLogo: React.FC<SearchEngineLogoProps> = ({
  engine,
  size = 18,
  className = '',
}) => {
  switch (engine) {
    case 'GOOGLE':
      return (
        <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" className={className}>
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

    case 'DUCKDUCKGO':
      return (
        <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" className={className}>
          <circle cx="12" cy="12" r="10.5" fill="#DE5833" />
          <circle cx="12" cy="12.2" r="6.2" fill="#FFFFFF" />
          <circle cx="10.2" cy="10.4" r="1.1" fill="#0F172A" />
          <path d="M12 12.2l5.2 1.1-5.2 1.8z" fill="#FACC15" />
          <path d="M8.5 15.5c1.5 1 4.8 1 6.2 0" stroke="#16A34A" strokeWidth="1.5" fill="none" strokeLinecap="round" />
        </svg>
      );

    case 'BRAVE':
      return (
        <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" className={className}>
          <path
            fill="#FB542B"
            d="M12 2L4 5.5v6.2c0 5.3 3.4 8.9 8 10.3 4.6-1.4 8-5 8-10.3V5.5L12 2z"
          />
          <path fill="#FFFFFF" d="M12 6.5l3.5 3-1.2 4.5L12 16l-2.3-2-1.2-4.5L12 6.5z" />
        </svg>
      );

    case 'BING':
      return (
        <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" className={className}>
          <path
            fill="#008373"
            d="M5 3v15.2l5 2.8 8-4.6v-4.2l-6.2-2.2 1.8 4.4-3.6 2V5.3L5 3z"
          />
        </svg>
      );

    case 'ECOSIA':
      return (
        <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" className={className}>
          <circle cx="12" cy="12" r="10" fill="#16A34A" />
          <path
            fill="#FFFFFF"
            d="M12 5.5c3.5 2.2 5 5.2 4 8.3-.7 2.2-2.7 3.7-4 4.2-1.3-.5-3.3-2-4-4.2-1-3.1.5-6.1 4-8.3z"
          />
        </svg>
      );

    case 'YAHOO':
      return (
        <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" className={className}>
          <rect x="2" y="2" width="20" height="20" rx="5" fill="#6001D2" />
          <path fill="#FFFFFF" d="M7.2 7h2.4l2.4 4.8L14.4 7h2.4l-3.7 6.8V17h-2.2v-3.2L7.2 7z" />
        </svg>
      );

    case 'YANDEX':
      return (
        <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" className={className}>
          <circle cx="12" cy="12" r="10" fill="#FC3F1D" />
          <path fill="#FFFFFF" d="M14.3 6v12h-2.1v-4.4L8.6 6h2.3l2.2 5 1.9-5h-.7z" />
        </svg>
      );
  }
};
