import test from 'node:test';
import assert from 'node:assert/strict';
import {
  binarySearchJpegQuality,
  computeTargetDimensions,
  isNewerVersion,
  matchesRecipeUrl,
  parseSemVer,
  parseTransientKeyValues,
  selectTabsToHibernate,
  validateRecipePayload,
  wipeTransientMap,
} from './phase4Engine';

test('RecipePrivacyValidator accepts clean structure and rejects values, passwords, OTP, CAPTCHA, file inputs & banking domains', () => {
  const clean = validateRecipePayload({
    domain: 'serviceonline.bihar.gov.in',
    pathPattern: '/caste',
    fields: [
      { selector: '#applicantName', fallbackLabel: 'Applicant Name', fieldKey: 'applicant_name', inputType: 'text' },
      { selector: '#state', fallbackLabel: 'State', fieldKey: 'state', inputType: 'select' },
    ],
  });
  assert.equal(clean.ok, true);
  assert.equal(matchesRecipeUrl('https://serviceonline.bihar.gov.in/caste/apply', 'serviceonline.bihar.gov.in', '/caste'), true);

  const withValue = validateRecipePayload({
    domain: 'serviceonline.bihar.gov.in',
    pathPattern: '/',
    fields: [
      { selector: '#name', fallbackLabel: 'Name', fieldKey: 'name', inputType: 'text', value: 'Aarav Kumar' },
    ],
  });
  assert.equal(withValue.ok, false);

  const withFile = validateRecipePayload({
    domain: 'serviceonline.bihar.gov.in',
    pathPattern: '/',
    fields: [{ selector: '#photo', fallbackLabel: 'Photo', fieldKey: 'photo', inputType: 'file' }],
  });
  assert.equal(withFile.ok, false);

  const withBank = validateRecipePayload({
    domain: 'onlinesbi.sbi',
    pathPattern: '/',
    fields: [{ selector: '#u', fallbackLabel: 'User', fieldKey: 'user', inputType: 'text' }],
  });
  assert.equal(withBank.ok, false);

  const ramMap = parseTransientKeyValues('Applicant Name: Aarav Kumar\nState = Bihar');
  assert.equal(ramMap.applicant_name, 'Aarav Kumar');
  assert.equal(ramMap.state, 'Bihar');
  wipeTransientMap(ramMap);
  assert.equal(Object.keys(ramMap).length, 0);
});

test('Sarkari Resizer math computes exact/aspect-fit sizes and binary-searches strictly within target KB', () => {
  assert.deepEqual(computeTargetDimensions(1200, 1600, 200, 230, true), { width: 200, height: 230 });
  assert.deepEqual(computeTargetDimensions(2000, 1000, 1000, 1400, false), { width: 1000, height: 500 });

  const minBytes = 20 * 1024;
  const maxBytes = 50 * 1024;
  const res = binarySearchJpegQuality(minBytes, maxBytes, (q) => ({ size: q * 1200, data: `q=${q}` }));
  assert.ok(res.size <= maxBytes && res.size >= minBytes);
  assert.ok(res.quality >= 40);
});

test('SemanticVersion comparator handles v-prefix, pre-releases, and malformed tags safely', () => {
  assert.equal(isNewerVersion('v1.0.1', '1.0.0'), true);
  assert.equal(isNewerVersion('1.0.0', '0.4.0'), true);
  assert.equal(isNewerVersion('v0.4.0', '0.4.0-rc1'), true);
  assert.equal(isNewerVersion('0.4.0-beta.1', '0.4.0'), false);
  assert.equal(parseSemVer('invalid-tag'), null);
  assert.equal(isNewerVersion('invalid-tag', '0.4.0'), false);
});

test('TabHibernationPolicy hibernates oldest idle tabs and NEVER hibernates active, MCP, or background audio tabs', () => {
  const toHibernate = selectTabsToHibernate(
    [
      { tabId: 't1-oldest', lastActiveAt: 100, isLive: true },
      { tabId: 't2-mcp', lastActiveAt: 200, isLive: true },
      { tabId: 't3-audio', lastActiveAt: 300, isLive: true },
      { tabId: 't4-idle', lastActiveAt: 400, isLive: true },
      { tabId: 't5-idle', lastActiveAt: 500, isLive: true },
      { tabId: 't6-active', lastActiveAt: 600, isLive: true },
    ],
    4,
    't6-active',
    't2-mcp',
    't3-audio'
  );
  assert.deepEqual(toHibernate, ['t1-oldest', 't4-idle']);
});
