export interface SpeedDialItem {
  id: string;
  title: string;
  url: string;
  shortCode: string;
  accentBg: string;
}

export interface BookmarkItem {
  id: string;
  title: string;
  url: string;
  createdAt: number;
}

export interface DownloadItem {
  id: string;
  fileName: string;
  sourceUrl: string;
  sizeLabel: string;
  mimeType: string;
  status: 'Completed';
  createdAt: number;
}

export interface SavedOfflinePage {
  id: string;
  title: string;
  sourceUrl: string;
  fileName: string;
  savedAt: number;
  snapshotText: string;
}

export const DEFAULT_SPEED_DIAL: SpeedDialItem[] = [
  { id: 'sd-google', title: 'Google', url: 'https://www.google.com', shortCode: 'GO', accentBg: '#1A73E8' },
  { id: 'sd-ddg', title: 'DuckDuckGo', url: 'https://duckduckgo.com', shortCode: 'DD', accentBg: '#DE5833' },
  { id: 'sd-wiki', title: 'Wikipedia', url: 'https://en.wikipedia.org', shortCode: 'WK', accentBg: '#3366CC' },
  { id: 'sd-rtps', title: 'RTPS Bihar', url: 'https://serviceonline.bihar.gov.in', shortCode: 'RT', accentBg: '#0F766E' },
  { id: 'sd-ssc', title: 'SSC Portal', url: 'https://ssc.gov.in', shortCode: 'SS', accentBg: '#1D4ED8' },
  { id: 'sd-irctc', title: 'Railways', url: 'https://www.irctc.co.in', shortCode: 'IR', accentBg: '#B45309' },
  { id: 'sd-nsp', title: 'NSP Portal', url: 'https://scholarships.gov.in', shortCode: 'NS', accentBg: '#047857' },
  { id: 'sd-digi', title: 'DigiLocker', url: 'https://www.digilocker.gov.in', shortCode: 'DL', accentBg: '#4338CA' },
];

export interface PortalContent {
  title: string;
  domain: string;
  heading: string;
  subheading: string;
  sections: Array<{ title: string; body: string }>;
  hasManualUploadDemo?: boolean;
  hasInteractiveRtpsForm?: boolean;
  sampleDownload?: { fileName: string; label: string; sizeLabel: string };
}

export function resolvePortalContent(url: string): PortalContent {
  const lower = url.toLowerCase();

  if (lower.includes('serviceonline.bihar.gov.in')) {
    return {
      title: 'RTPS Bihar — ServicePlus Portal',
      domain: 'serviceonline.bihar.gov.in',
      heading: 'RTPS Bihar — Caste Certificate Form (Live AI MCP Test)',
      subheading:
        'Recognized as standard Mobile Chrome (no "; wv"). Tap the ✨ AI button below to test Live MCP Auto-Fill, AJAX cascading State → District → Block dropdowns, Manual Photo Upload pause, and 1-Tap Red STOP.',
      sections: [
        {
          title: 'Citizen Application Services',
          body: 'General Administration Department services including Residence, Income, and Caste Certificate with zero PII stored by NavAI Browser.',
        },
      ],
      hasInteractiveRtpsForm: true,
      sampleDownload: {
        fileName: 'RTPS_Bihar_Acknowledgement_Receipt.pdf',
        label: 'Download Sample RTPS Receipt (PDF)',
        sizeLabel: '184 KB',
      },
    };
  }

  if (lower.includes('ssc.gov.in')) {
    return {
      title: 'Staff Selection Commission (SSC)',
      domain: 'ssc.gov.in',
      heading: 'Staff Selection Commission — Official Candidate Portal',
      subheading:
        'Mobile & Desktop Chrome User-Agent verified. Access Latest Notices, One-Time Registration, Admit Cards, and Answer Keys.',
      sections: [
        {
          title: 'Latest Examination Notices',
          body: 'Combined Graduate Level (CGL), Combined Higher Secondary Level (CHSL), and Multi-Tasking Staff (MTS) examination schedules and region admit card links.',
        },
        {
          title: 'Document Guidelines',
          body: 'All candidate photographs and signature uploads remain 100% manual via Android file picker for complete privacy and portal compliance.',
        },
      ],
      hasManualUploadDemo: true,
      sampleDownload: {
        fileName: 'SSC_Exam_Schedule_Notice_2026.pdf',
        label: 'Download Exam Notice (PDF)',
        sizeLabel: '312 KB',
      },
    };
  }

  if (lower.includes('irctc.co.in')) {
    return {
      title: 'IRCTC Indian Railways',
      domain: 'irctc.co.in',
      heading: 'Indian Railways — Ticket & PNR Services',
      subheading: 'Fast low-RAM Chromium rendering with optional Desktop Site switch for full berth availability charts.',
      sections: [
        {
          title: 'Train Search & PNR Enquiry',
          body: 'Check live seat availability, tatkal timings, and PNR confirmation probability without heavy browser overhead.',
        },
        {
          title: 'Save Ticket Offline',
          body: 'Use Save Page Offline (MHTML) or Print / Export PDF in the browser menu to keep e-tickets accessible without mobile network.',
        },
      ],
      sampleDownload: {
        fileName: 'IRCTC_E_Ticket_Summary.pdf',
        label: 'Download Sample E-Ticket (PDF)',
        sizeLabel: '142 KB',
      },
    };
  }

  if (lower.includes('scholarships.gov.in')) {
    return {
      title: 'National Scholarship Portal (NSP)',
      domain: 'scholarships.gov.in',
      heading: 'National Scholarship Portal — Government of India',
      subheading: 'One-stop portal for Central, UGC, AICTE, and State scholarship schemes with OTR support.',
      sections: [
        {
          title: 'Fresh & Renewal Applications',
          body: 'Complete One-Time Registration, verify institute eligibility, and download scholarship confirmation slips cleanly.',
        },
      ],
      hasManualUploadDemo: true,
      sampleDownload: {
        fileName: 'NSP_Scholarship_Checklist.pdf',
        label: 'Download Scheme Guidelines (PDF)',
        sizeLabel: '220 KB',
      },
    };
  }

  if (lower.includes('wikipedia.org')) {
    return {
      title: 'Wikipedia, the free encyclopedia',
      domain: 'en.wikipedia.org',
      heading: 'Wikipedia — Open Knowledge Reference',
      subheading: 'Clean, distraction-free reading with Force Dark mode and offline MHTML archiving.',
      sections: [
        {
          title: 'Chromium Blink & V8 Engine',
          body: 'Android System WebView powers modern web standards including HTML5 video, responsive CSS Grid, and ES2024 JavaScript while keeping the browser APK lightweight at ~14 MB.',
        },
        {
          title: 'Find in Page Test Paragraph',
          body: 'Try opening Find in Page from the menu and searching for "Chromium" or "offline" to verify live match counts and highlight navigation.',
        },
      ],
    };
  }

  if (lower.includes('google.com/search') || lower.includes('duckduckgo.com/?q=') || lower.includes('bing.com/search')) {
    const queryParam = new URL(url).searchParams.get('q') ?? '';
    const engineName = lower.includes('duckduckgo')
      ? 'DuckDuckGo'
      : lower.includes('bing')
        ? 'Bing'
        : 'Google';
    return {
      title: `${queryParam || 'Search'} — ${engineName}`,
      domain: new URL(url).hostname.replace(/^www\./, ''),
      heading: `${engineName} Results for "${queryParam}"`,
      subheading: `Routed automatically by NavAI UrlUtils using your selected search engine (${engineName}).`,
      sections: [
        {
          title: `${queryParam} — Official Government & Public Portal Guide`,
          body: `Direct verified entry for ${queryParam}. Tap any Speed Dial shortcut or enter a domain directly to test HTTPS security lock and history recording.`,
        },
        {
          title: `Offline Reference & PDF Export for ${queryParam}`,
          body: 'Save this search result page as an offline MHTML archive or export to A4 PDF from the 3-dot browser menu.',
        },
      ],
    };
  }

  const host = url.replace(/^https?:\/\//i, '').replace(/^www\./i, '').split('/')[0] || 'navai.browser';
  return {
    title: `${host} — NavAI WebView`,
    domain: host,
    heading: host,
    subheading: `Loaded inside NavAI Browser Chromium Engine (${url.startsWith('https://') ? 'HTTPS Verified' : 'Standard HTTP Connection'}).`,
    sections: [
      {
        title: 'Standard Chromium Compatibility',
        body: 'This page is rendered with the sanitized Mobile Chrome User-Agent (or Desktop Chrome UA when Desktop Site is enabled), with strict zero personal data collection.',
      },
      {
        title: 'Offline Archiving & Tools',
        body: 'Bookmark this page, search text with Find in Page, save offline as MHTML, or export to PDF from the bottom menu.',
      },
    ],
  };
}

export interface PhaseChecklistItem {
  id: string;
  section: string;
  title: string;
  detail: string;
}

export const PHASE1_CHECKLIST: PhaseChecklistItem[] = [
  { id: '1.1', section: 'Cloud CI', title: 'Gradle 8.10.2 + AGP 8.7.3 + Compose M3', detail: 'Kotlin 2.0.21, Room KSP, DataStore, WebKit 1.12.1' },
  { id: '1.2', section: 'Cloud CI', title: 'Zero-Android-Studio GitHub Actions APK Builder', detail: 'Unit test gate + Debug & Signed Release APK artifacts' },
  { id: '1.3', section: 'Cloud CI', title: 'Memory-Safe gradle.properties', detail: '-Xmx3072m heap limit tuned for free 7GB runners' },
  { id: '1.4', section: 'Engine', title: 'Real Mobile & Desktop Chrome User-Agent', detail: 'Strips "; wv)" so RTPS/SSC/NSP portals never block' },
  { id: '1.5', section: 'Engine', title: 'WebView Security + Manual File Chooser', detail: 'ActivityResultContract single/multi upload, cancel-safe' },
  { id: '1.6', section: 'Engine', title: 'Strict Incognito Isolation', detail: 'Zero history, no 3P cookies, session wipe on last tab close' },
  { id: '1.7', section: 'Engine', title: 'Leak-Free Lifecycle & BackHandler', detail: 'Clean WebView destroy() + double-back-to-exit guard' },
  { id: '1.8', section: 'Engine', title: 'Phase 2 & Phase 3 Extensible Hooks', detail: 'NetworkRequestInterceptor + PageLifecycleObserver + AI slot' },
  { id: '1.9', section: 'UI', title: 'Quetta-Inspired Bottom/Top Address Bar', detail: 'HTTPS lock, URL editor, 2dp progress bar, tab counter' },
  { id: '1.10', section: 'UI', title: '100% Offline Speed Dial Homepage', detail: '4-column customizable shortcuts with Add/Edit/Delete' },
  { id: '1.11', section: 'UI', title: 'Multi-Tab Switcher (Normal + Incognito)', detail: 'Separate sections, active highlight, Close All confirm' },
  { id: '1.12', section: 'Tools', title: 'Bookmarks, Grouped History, Find, MHTML & PDF', detail: 'Downloads Manager, Force Dark, True OLED Dark theme' },
  { id: '1.13', section: 'Tools', title: 'Safe Pull-to-Refresh & Fullscreen Video', detail: 'Triggers only at scrollY == 0; toggleable for forms' },
  { id: '1.14', section: 'QA', title: 'JVM Unit Tests (UrlUtils & TabManagerLogic)', detail: 'Deterministic pure Kotlin + TypeScript test suites' },
];

export const PHASE2_CHECKLIST: PhaseChecklistItem[] = [
  { id: '2.1', section: 'Audit', title: 'Phase 1 Audit & Hardening', detail: 'AutoMirrored icons + download filename path sanitization' },
  { id: '2.2', section: 'Free Relay', title: 'Cloudflare Workers Free Stateless MCP Relay', detail: 'RAM-only Durable Object + 6-char pairing + Bearer auth (₹0)' },
  { id: '2.3', section: 'Free Relay', title: 'Backup Node.js MCP Relay (Render/Koyeb)', detail: '100% free alternative WebSocket <-> JSON-RPC 2.0 server' },
  { id: '2.4', section: 'MCP Tools', title: 'Exact 8 MCP JSON-RPC 2.0 Tools', detail: 'Tab info, open URL, form snapshot, fill, dropdown, click, scroll, pause' },
  { id: '2.5', section: 'DOM Bridge', title: 'Hardened JS DOM Bridge (Main + Same-Origin iFrames)', detail: 'Native React/Angular setters, DD/MM/YYYY normalization, highlights' },
  { id: '2.6', section: 'Govt Forms', title: 'AJAX Cascading Dropdown Engine', detail: 'State -> District -> Block MutationObserver wait (up to 4s)' },
  { id: '2.7', section: 'Safety', title: 'Sensitive Domain & Incognito Shield', detail: 'Blocks SBI/HDFC/Razorpay/Paytm/UPI/UIDAI-auth + custom domains' },
  { id: '2.8', section: 'Safety', title: 'Human-in-the-Loop Pause & Manual File Upload', detail: 'Always pauses for CAPTCHA, OTP, <input type="file">, Final Submit' },
  { id: '2.9', section: 'Safety', title: '1-Tap Red Emergency STOP (<100ms)', detail: 'Revokes token, kills coroutines, wipes DOM highlights instantly' },
  { id: '2.10', section: 'Android', title: 'Android Foreground Keep-Alive Service', detail: 'Prevents Doze kill when switching to Claude/ChatGPT + STOP button' },
  { id: '2.11', section: 'Dual Mode', title: 'Free Copy-Paste AI Mode (Zero-MCP)', detail: 'Works with ANY free AI chat via Copy Form Prompt -> Paste JSON' },
  { id: '2.12', section: 'QA', title: 'Automated Relay, DOM Bridge & JVM Unit Tests', detail: 'Mock Bihar RTPS fixture + SensitiveDomainGuard + ZeroMcp tests' },
];
