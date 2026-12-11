import React from 'react';

interface NavAiLogoProps {
  size?: number;
  className?: string;
}

export const NavAiLogo: React.FC<NavAiLogoProps> = ({ size = 32, className = '' }) => {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 108 108"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={className}
      aria-hidden="true"
    >
      <rect width="108" height="108" rx="24" fill="#0B132B" />
      <path d="M0 74 Q54 54 108 74 L108 108 L0 108 Z" fill="#132043" />
      <path
        d="M54 22 L77 31 L77 54 C77 69 67 80 54 86 C41 80 31 69 31 54 L31 31 Z"
        stroke="#1E3A5F"
        strokeWidth="2.5"
        fill="none"
      />
      <path d="M54 30 L71 72 L54 62 L37 72 Z" fill="#00D4FF" />
      <path d="M54 30 L71 72 L54 62 Z" fill="#0096C7" />
      <path
        d="M54 23 L56.5 27.5 L61 30 L56.5 32.5 L54 37 L51.5 32.5 L47 30 L51.5 27.5 Z"
        fill="#E0FBFF"
      />
    </svg>
  );
};
