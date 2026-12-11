export type SafetyPauseReason =
  | 'CAPTCHA'
  | 'OTP_VERIFICATION'
  | 'MANUAL_FILE_UPLOAD'
  | 'PAYMENT_OR_SUBMIT'
  | 'AADHAAR_BIOMETRIC'
  | 'USER_REVIEW'
  | 'TAB_SWITCHED';

export const SAFETY_PAUSE_PROMPTS: Record<SafetyPauseReason, string> = {
  CAPTCHA:
    'कृपया CAPTCHA ध्यान से भरें, फिर "मैंने कर दिया — Resume AI" दबाएँ। (Please solve the CAPTCHA manually.)',
  OTP_VERIFICATION:
    'कृपया मोबाइल/ईमेल OTP खुद दर्ज करें, फिर Resume AI दबाएँ। (Please enter OTP manually.)',
  MANUAL_FILE_UPLOAD:
    'कृपया आवश्यक फ़ोटो/दस्तावेज़ खुद चुनकर अपलोड करें — AI फ़ाइल अपलोड नहीं करता। (Please upload file manually.)',
  PAYMENT_OR_SUBMIT:
    'कृपया सभी विवरण जाँच लें। Final Submit या Payment केवल आप खुद क्लिक करें। (Please review & submit manually.)',
  AADHAAR_BIOMETRIC:
    'कृपया आधार eKYC / बायोमेट्रिक सत्यापन खुद पूरा करें। (Please complete Aadhaar verification manually.)',
  USER_REVIEW:
    'कृपया फॉर्म के सभी विवरण एक बार ध्यान से जाँच लें। (Please review all filled details.)',
  TAB_SWITCHED:
    'आपने टैब बदल दिया है। सुरक्षा के लिए AI को रोक दिया गया है। (Tab switched — AI paused for safety.)',
};

export const CORE_BLOCKED_DOMAINS: readonly string[] = [
  'sbi.co.in',
  'onlinesbi.sbi',
  'onlinesbi.com',
  'hdfcbank.com',
  'icicibank.com',
  'axisbank.com',
  'kotak.com',
  'pnbindia.in',
  'bankofbaroda.in',
  'canarabank.com',
  'unionbankofindia.co.in',
  'razorpay.com',
  'paytm.com',
  'paytm.in',
  'phonepe.com',
  'sbicard.com',
  'billdesk.com',
  'ccavenue.com',
  'payu.in',
  'payubiz.in',
  'npci.org.in',
  'cashfree.com',
  'juspay.in',
  'instamojo.com',
  'bharatpe.com',
  'mobikwik.com',
  'freecharge.in',
  'pay.google.com',
];

const UIDAI_AUTH_KEYWORDS = ['auth', 'otp', 'login', 'ekyc', 'biometric', 'verify', 'myaadhaar'];
const FINAL_SUBMIT_REGEX =
  /\b(final\s*submit|submit\s*application|confirm\s*(&|and)?\s*pay|pay\s*now|make\s*payment|proceed\s*to\s*pay|complete\s*payment|lock\s*application|place\s*order)\b|अंतिम\s*सबमिट|भुगतान/i;
const PASSWORD_OR_CARD_REGEX =
  /(?:^|[^a-z])(password|passcode|passwd|cvv|cvc|card[\s_-]*number|credit[\s_-]*card|debit[\s_-]*card|atm[\s_-]*pin|upi[\s_-]*pin|mpin|tpin)(?:$|[^a-z])/i;
const OTP_REGEX =
  /(?:^|[^a-z])(otp|one[\s_-]*time[\s_-]*password|verification[\s_-]*code|sms[\s_-]*code)(?:$|[^a-z])/i;
const CAPTCHA_REGEX =
  /(?:^|[^a-z])(captcha|security[\s_-]*code|word[\s_-]*verification)(?:$|[^a-z])/i;

export interface DomainGuardDecision {
  allowed: boolean;
  reason?: string;
}

export function evaluateTabMcpAccess(
  url: string,
  isIncognito: boolean,
  customBlockedDomains: string[] = []
): DomainGuardDecision {
  if (isIncognito) {
    return {
      allowed: false,
      reason: 'Safety Shield: Incognito tabs are strictly protected — AI MCP cannot access Incognito tabs.',
    };
  }

  const trimmed = url.trim();
  if (!trimmed || trimmed.toLowerCase().startsWith('navai://')) {
    return { allowed: true };
  }

  let host = '';
  let pathAndQuery = '';
  try {
    const parsed = new URL(trimmed);
    host = parsed.hostname.toLowerCase().replace(/^www\./, '');
    pathAndQuery = `${parsed.pathname}?${parsed.search}`.toLowerCase();
  } catch {
    return { allowed: true };
  }

  const allBlocked = [
    ...CORE_BLOCKED_DOMAINS,
    ...customBlockedDomains.map((d) => d.trim().toLowerCase().replace(/^www\./, '')).filter(Boolean),
  ];

  const matched = allBlocked.find((d) => host === d || host.endsWith(`.${d}`));
  if (matched) {
    return {
      allowed: false,
      reason: `Safety Shield: AI automation is permanently blocked on sensitive banking/payment domain (${matched}).`,
    };
  }

  if (host === 'uidai.gov.in' || host.endsWith('.uidai.gov.in')) {
    if (host.startsWith('myaadhaar.') || UIDAI_AUTH_KEYWORDS.some((kw) => pathAndQuery.includes(kw))) {
      return {
        allowed: false,
        reason: 'Safety Shield: UIDAI Aadhaar authentication/OTP portals must be completed manually.',
      };
    }
  }

  return { allowed: true };
}

export function isSensitiveDomain(url: string, customBlockedDomains: string[] = []): boolean {
  return !evaluateTabMcpAccess(url, false, customBlockedDomains).allowed;
}

export function detectManualOnlyField(meta: {
  type?: string;
  name?: string;
  id?: string;
  label?: string;
}): SafetyPauseReason | null {
  const type = (meta.type ?? '').trim().toLowerCase();
  const combined = `${type} ${meta.name ?? ''} ${meta.id ?? ''} ${meta.label ?? ''}`;
  if (type === 'file') return 'MANUAL_FILE_UPLOAD';
  if (type === 'password' || PASSWORD_OR_CARD_REGEX.test(combined)) return 'USER_REVIEW';
  if (OTP_REGEX.test(combined)) return 'OTP_VERIFICATION';
  if (CAPTCHA_REGEX.test(combined)) return 'CAPTCHA';
  return null;
}

export function isFinalSubmitOrPaymentText(label: string): boolean {
  return FINAL_SUBMIT_REGEX.test(label);
}

export type ZeroMcpAction =
  | { type: 'fill'; id: string; value: string; label?: string }
  | { type: 'select'; id: string; option: string; waitForCascadeMs?: number }
  | { type: 'click'; id: string; label?: string }
  | { type: 'pause'; reason: SafetyPauseReason; message: string; fieldId?: string };

export interface ZeroMcpParseResult {
  ok: boolean;
  actions: ZeroMcpAction[];
  safetyConvertedCount: number;
  error?: string;
}

export function extractJsonFromAiReply(raw: string): string | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const fence = trimmed.match(/```(?:json)?\s*([\s\S]*?)```/i);
  const candidate = (fence?.[1] ?? trimmed).trim();
  const firstObj = candidate.indexOf('{');
  const firstArr = candidate.indexOf('[');
  const start =
    firstObj === -1 && firstArr === -1
      ? -1
      : firstObj === -1
        ? firstArr
        : firstArr === -1
          ? firstObj
          : Math.min(firstObj, firstArr);
  if (start === -1) return null;
  const closeChar = candidate[start] === '{' ? '}' : ']';
  const end = candidate.lastIndexOf(closeChar);
  if (end <= start) return null;
  return candidate.slice(start, end + 1).trim();
}

export function parseZeroMcpAiJson(raw: string): ZeroMcpParseResult {
  const jsonText = extractJsonFromAiReply(raw);
  if (!jsonText) {
    return {
      ok: false,
      actions: [],
      safetyConvertedCount: 0,
      error: 'No valid JSON action plan found in pasted AI text.',
    };
  }

  let parsedRaw: unknown;
  try {
    parsedRaw = JSON.parse(jsonText);
  } catch {
    return {
      ok: false,
      actions: [],
      safetyConvertedCount: 0,
      error: 'JSON syntax error — please paste the complete JSON block from your AI.',
    };
  }

  const list = Array.isArray(parsedRaw)
    ? parsedRaw
    : Array.isArray((parsedRaw as { actions?: unknown[] }).actions)
      ? (parsedRaw as { actions: unknown[] }).actions
      : [];

  const actions: ZeroMcpAction[] = [];
  let safetyConvertedCount = 0;

  for (const item of list) {
    if (!item || typeof item !== 'object') continue;
    const rec = item as Record<string, unknown>;
    const type = String(rec.type ?? '').trim().toLowerCase();
    const id = String(rec.id ?? rec.fieldId ?? '').trim();
    const label = String(rec.label ?? '');
    const fieldType = String(rec.fieldType ?? '');

    if (type === 'fill' || type === 'type' || type === 'input') {
      const reason = detectManualOnlyField({ type: fieldType, name: id, id, label });
      if (reason) {
        safetyConvertedCount++;
        actions.push({
          type: 'pause',
          reason,
          message: SAFETY_PAUSE_PROMPTS[reason],
          fieldId: id || undefined,
        });
      } else if (id) {
        actions.push({ type: 'fill', id, value: String(rec.value ?? ''), label: label || undefined });
      }
    } else if (type === 'select' || type === 'dropdown') {
      const option = String(rec.option ?? rec.value ?? '').trim();
      if (id && option) {
        actions.push({
          type: 'select',
          id,
          option,
          waitForCascadeMs: Number(rec.waitForCascadeMs ?? 1200),
        });
      }
    } else if (type === 'click' || type === 'tap') {
      if (isFinalSubmitOrPaymentText(label) || id.toLowerCase().includes('final_submit')) {
        safetyConvertedCount++;
        actions.push({
          type: 'pause',
          reason: 'PAYMENT_OR_SUBMIT',
          message: SAFETY_PAUSE_PROMPTS.PAYMENT_OR_SUBMIT,
          fieldId: id || undefined,
        });
      } else if (id) {
        actions.push({ type: 'click', id, label: label || undefined });
      }
    } else if (type === 'pause' || type === 'wait' || type === 'human_step') {
      const rawReason = String(rec.reason ?? 'USER_REVIEW').toUpperCase() as SafetyPauseReason;
      const reason: SafetyPauseReason = rawReason in SAFETY_PAUSE_PROMPTS ? rawReason : 'USER_REVIEW';
      actions.push({
        type: 'pause',
        reason,
        message: String(rec.message ?? '').trim() || SAFETY_PAUSE_PROMPTS[reason],
        fieldId: id || undefined,
      });
    }
  }

  if (actions.length === 0) {
    return {
      ok: false,
      actions: [],
      safetyConvertedCount,
      error: 'Action plan contained 0 valid steps.',
    };
  }

  return { ok: true, actions, safetyConvertedCount };
}

export function buildZeroMcpCopyPrompt(pageTitle: string, pageUrl: string, snapshotJson: string): string {
  return [
    'You are helping me fill a web form inside NavAI Browser.',
    `Page: ${pageTitle} (${pageUrl})`,
    '',
    'STRICT SAFETY RULES:',
    '1. Return ONLY a valid JSON object with an "actions" array.',
    '2. NEVER fill password, OTP, CAPTCHA, CVV, or <input type="file"> — emit a "pause" action with reason "MANUAL_FILE_UPLOAD" / "CAPTCHA" / "OTP_VERIFICATION".',
    '3. NEVER click Final Submit or Payment — emit a "pause" action with reason "PAYMENT_OR_SUBMIT".',
    '4. For cascading dropdowns (State -> District -> Block), emit "select" steps in top-down order.',
    '',
    'FORM SNAPSHOT JSON:',
    snapshotJson,
  ].join('\n');
}

export const BIHAR_CASCADE_DATA = {
  states: ['Bihar', 'Uttar Pradesh'],
  districtsByState: {
    Bihar: ['Patna', 'Gaya', 'Muzaffarpur', 'Bhagalpur'],
    'Uttar Pradesh': ['Lucknow', 'Varanasi', 'Prayagraj'],
  } as Record<string, string[]>,
  blocksByDistrict: {
    Patna: ['Phulwari Sharif', 'Danapur', 'Patna Sadar'],
    Gaya: ['Bodh Gaya', 'Sherghati', 'Tekari'],
    Muzaffarpur: ['Kanti', 'Mushahri', 'Bochaha'],
    Bhagalpur: ['Sabour', 'Nathnagar'],
    Lucknow: ['Bakshi Ka Talab', 'Sarojini Nagar'],
    Varanasi: ['Kashi Vidyapeeth', 'Pindra'],
    Prayagraj: ['Phulpur', 'Soraon'],
  } as Record<string, string[]>,
};
