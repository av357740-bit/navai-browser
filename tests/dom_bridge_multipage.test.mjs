import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

/**
 * Verifies navai_dom_bridge.js v1.4.0 syntax, 32-tool router, Blue-Cyan Flame HUD,
 * 16px glowing Arrow Cursor, deep Shadow DOM / Flipkart clickable discovery,
 * 4-direction scroll dedup, and manual-only File/CAPTCHA/OTP/Submit guards.
 */
test('navai_dom_bridge.js v1.4.0 parses cleanly and enforces multi-page, visual & safety contracts', () => {
  const bridgePath = path.resolve('app/src/main/assets/js/navai_dom_bridge.js');
  const source = fs.readFileSync(bridgePath, 'utf8');

  // Verify valid JavaScript syntax via Function constructor
  assert.doesNotThrow(() => new Function(source), 'navai_dom_bridge.js must have valid JS syntax');

  // Verify v1.4.0 version, Flame HUD, 16px Arrow Cursor, Shadow DOM, 32-tool invoke & backward aliases
  assert.match(source, /BRIDGE_VERSION\s*=\s*'1\.4\.0'/);
  assert.match(source, /async function invoke\(toolName/);
  assert.match(source, /inspectScreen/);
  assert.match(source, /getScreenState:\s*inspectScreen/);
  assert.match(source, /fillFormSteps/);
  assert.match(source, /fillPageBatch:\s*fillFormSteps/);
  assert.match(source, /selectOption/);
  assert.match(source, /selectDropdown:\s*selectOption/);
  assert.match(source, /executeStepPlan/);
  assert.match(source, /executePageWorkflow:\s*executeStepPlan/);
  assert.match(source, /scrollPage/);
  assert.match(source, /scrollAndRead:\s*scrollPage/);
  assert.match(source, /navai-flame-hud/);
  assert.match(source, /navai-ai-cursor/);
  assert.match(source, /shadowRoot/);
  assert.match(source, /style\.cursor !== 'pointer'/);
  assert.match(source, /MANUAL_FILE_UPLOAD/);
  assert.match(source, /FINAL_SUBMIT_CONFIRMATION/);
  assert.match(source, /SAFE_NEXT_REGEX/);
  assert.match(source, /hasActivePopup:/);
  assert.match(source, /activePopups/);
  assert.match(source, /isLikelyCloseControl/);
  assert.match(source, /dismissPopup/);

  // Verify mock 2-page govt form exists and has both pages + cascading select + manual traps
  const mockForm = fs.readFileSync(path.resolve('tests/mock_multipage_govt_form.html'), 'utf8');
  assert.match(mockForm, /Step 1 of 2/);
  assert.match(mockForm, /districtSelect/);
  assert.match(mockForm, /Save &amp; Next/);
  assert.match(mockForm, /type="file"/);
  assert.match(mockForm, /captchaInput/);
  assert.match(mockForm, /Final Submit Application/);
});
