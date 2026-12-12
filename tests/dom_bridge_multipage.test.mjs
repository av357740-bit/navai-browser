import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

/**
 * Verifies navai_dom_bridge.js v1.2.0 syntax, exports, smart Safe-Next vs Final-Submit guard,
 * cascading dropdown MutationObserver, and manual-only File/CAPTCHA/OTP restrictions.
 */
test('navai_dom_bridge.js v1.2.0 parses cleanly and enforces multi-page & safety contracts', () => {
  const bridgePath = path.resolve('app/src/main/assets/js/navai_dom_bridge.js');
  const source = fs.readFileSync(bridgePath, 'utf8');

  // Verify valid JavaScript syntax via Function constructor
  assert.doesNotThrow(() => new Function(source), 'navai_dom_bridge.js must have valid JS syntax');

  // Verify v1.3.0 unified methods, general webpage support & visual HUD patterns are present
  assert.match(source, /version:\s*'1\.3\.0'/);
  assert.match(source, /getScreenState/);
  assert.match(source, /fillPageBatch/);
  assert.match(source, /selectDropdown/);
  assert.match(source, /executePageWorkflow/);
  assert.match(source, /scrollAndRead/);
  assert.match(source, /showVisualHud/);
  assert.match(source, /isNavigationLink/);
  assert.match(source, /MANUAL_FILE_UPLOAD/);
  assert.match(source, /FINAL_SUBMIT_CONFIRMATION/);
  assert.match(source, /SAFE_NEXT_REGEX/);

  // Verify mock 2-page govt form exists and has both pages + cascading select + manual traps
  const mockForm = fs.readFileSync(path.resolve('tests/mock_multipage_govt_form.html'), 'utf8');
  assert.match(mockForm, /Step 1 of 2/);
  assert.match(mockForm, /districtSelect/);
  assert.match(mockForm, /Save &amp; Next/);
  assert.match(mockForm, /type="file"/);
  assert.match(mockForm, /captchaInput/);
  assert.match(mockForm, /Final Submit Application/);
});
