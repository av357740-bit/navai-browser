import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  buildZeroMcpCopyPrompt,
  detectManualOnlyField,
  evaluateTabMcpAccess,
  isFinalSubmitOrPaymentText,
  parseZeroMcpAiJson,
} from './mcpGuard.ts';

describe('mcpGuard — Sensitive Domain Shield & Zero-MCP Parser', () => {
  it('blocks Incognito tabs even on normal government portals', () => {
    const decision = evaluateTabMcpAccess('https://serviceonline.bihar.gov.in/', true);
    assert.equal(decision.allowed, false);
    assert.match(decision.reason ?? '', /Incognito/i);
  });

  it('blocks banking, payment gateway, UPI, and UIDAI auth portals', () => {
    const blocked = [
      'https://retail.onlinesbi.sbi/retail/login.htm',
      'https://netbanking.hdfcbank.com/',
      'https://api.razorpay.com/v1/checkout',
      'https://securegw.paytm.in/theia/processTransaction',
      'https://pgi.billdesk.com/pay',
      'https://myaadhaar.uidai.gov.in/login',
    ];
    for (const url of blocked) {
      assert.equal(evaluateTabMcpAccess(url, false).allowed, false, `Should block ${url}`);
    }
  });

  it('allows normal government portals on regular tabs and respects custom blocked domains', () => {
    assert.equal(evaluateTabMcpAccess('https://serviceonline.bihar.gov.in/', false).allowed, true);
    assert.equal(evaluateTabMcpAccess('https://ssc.gov.in/', false).allowed, true);
    assert.equal(
      evaluateTabMcpAccess('https://app.privatebank.example/pay', false, ['privatebank.example']).allowed,
      false
    );
  });

  it('detects manual-only fields and final submit buttons accurately', () => {
    assert.equal(detectManualOnlyField({ type: 'file', id: 'photo' }), 'MANUAL_FILE_UPLOAD');
    assert.equal(detectManualOnlyField({ type: 'password', id: 'pwd' }), 'USER_REVIEW');
    assert.equal(detectManualOnlyField({ type: 'text', label: 'Enter OTP Code' }), 'OTP_VERIFICATION');
    assert.equal(detectManualOnlyField({ type: 'text', name: 'captcha_code' }), 'CAPTCHA');
    assert.equal(detectManualOnlyField({ type: 'text', label: 'Applicant Name' }), null);

    assert.equal(isFinalSubmitOrPaymentText('Final Submit'), true);
    assert.equal(isFinalSubmitOrPaymentText('Confirm & Pay'), true);
    assert.equal(isFinalSubmitOrPaymentText('Preview Draft'), false);
  });

  it('parses markdown-fenced Zero-MCP JSON and converts unsafe actions into human pauses', () => {
    const raw = `Here is your plan:
\`\`\`json
{
  "actions": [
    {"type": "fill", "id": "applicantName", "value": "Aarav Kumar"},
    {"type": "select", "id": "state", "option": "Bihar"},
    {"type": "fill", "id": "photoUpload", "fieldType": "file", "value": "/sdcard/a.jpg"},
    {"type": "click", "id": "final_submit", "label": "Final Submit"}
  ]
}
\`\`\``;
    const result = parseZeroMcpAiJson(raw);
    assert.equal(result.ok, true);
    assert.equal(result.actions.length, 4);
    assert.equal(result.safetyConvertedCount, 2);
    assert.equal(result.actions[2].type, 'pause');
    assert.equal(result.actions[3].type, 'pause');

    const prompt = buildZeroMcpCopyPrompt('RTPS Bihar', 'https://serviceonline.bihar.gov.in', '{"fields":[]}');
    assert.ok(prompt.includes('MANUAL_FILE_UPLOAD'));
    assert.ok(prompt.includes('PAYMENT_OR_SUBMIT'));
  });
});
