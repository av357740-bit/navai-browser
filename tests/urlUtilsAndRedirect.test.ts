import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  BRAND_CONFIG,
  extractRootDomain,
  getFaviconCandidates,
  getFaviconFallbackUrl,
  getFaviconUrl,
  normalizeInputToUrl,
  unwrapSearchRedirectUrl,
  upgradeToHttpsIfEnabled,
} from '../src/core/urlUtils.ts';
import { getPortalContent } from '../src/data/portalPages.ts';

describe('UrlUtils redirect unwrapping, favicon resolution & SERP clickable links', () => {
  it('unwraps Google, Google AMP, DuckDuckGo, Yahoo, and Bing redirect URLs', () => {
    assert.equal(
      unwrapSearchRedirectUrl(
        'https://www.google.com/url?q=https%3A%2F%2Fserviceonline.bihar.gov.in%2Flogin&sa=U'
      ),
      'https://serviceonline.bihar.gov.in/login'
    );
    assert.equal(
      unwrapSearchRedirectUrl('https://www.google.com/amp/s/en.wikipedia.org/wiki/India?from=search'),
      'https://en.wikipedia.org/wiki/India?from=search'
    );
    assert.equal(
      unwrapSearchRedirectUrl(
        'https://duckduckgo.com/l/?uddg=https%3A%2F%2Fen.wikipedia.org%2Fwiki%2FIndia&rut=1'
      ),
      'https://en.wikipedia.org/wiki/India'
    );
    assert.equal(
      unwrapSearchRedirectUrl(
        'https://r.search.yahoo.com/_ylt=Awr/RV=2/RE=1/RO=10/RU=https%3a%2f%2fssc.gov.in%2f/RK=2/RS=x'
      ),
      'https://ssc.gov.in/'
    );
    assert.equal(
      unwrapSearchRedirectUrl(
        'https://www.bing.com/ck/a?!&&p=123&u=a1aHR0cHM6Ly9leGFtcGxlLmNvbQ&ntb=1'
      ),
      'https://example.com'
    );
  });

  it('ignores non-http protocols when unwrapping redirects', () => {
    const xss = 'https://www.google.com/url?q=javascript%3Aalert(1)';
    assert.equal(unwrapSearchRedirectUrl(xss), xss);
  });

  it('upgrades public HTTP links to HTTPS when enabled while leaving localhost intact', () => {
    assert.equal(
      upgradeToHttpsIfEnabled('http://serviceonline.bihar.gov.in/login', true),
      'https://serviceonline.bihar.gov.in/login'
    );
    assert.equal(
      upgradeToHttpsIfEnabled('http://localhost:3000/test', true),
      'http://localhost:3000/test'
    );
    assert.equal(
      upgradeToHttpsIfEnabled('http://example.com', false),
      'http://example.com'
    );
  });

  it('extracts root domain and builds favicon URLs + ordered candidates for custom sites', () => {
    assert.equal(extractRootDomain('https://www.irctc.co.in/nget'), 'irctc.co.in');
    assert.equal(extractRootDomain('myportal.example.org/apply'), 'myportal.example.org');
    assert.equal(extractRootDomain(BRAND_CONFIG.homeUri), '');
    assert.equal(
      getFaviconUrl('https://www.wikipedia.org', 64),
      'https://www.google.com/s2/favicons?domain=wikipedia.org&sz=64'
    );
    assert.equal(
      getFaviconFallbackUrl('https://www.wikipedia.org'),
      'https://icons.duckduckgo.com/ip3/wikipedia.org.ico'
    );
    assert.deepEqual(getFaviconCandidates('https://myportal.example.org', 64), [
      'https://www.google.com/s2/favicons?domain=myportal.example.org&sz=64',
      'https://myportal.example.org/favicon.ico',
      'https://icons.duckduckgo.com/ip3/myportal.example.org.ico',
    ]);
  });

  it('normalizes search queries cleanly to selected search engine', () => {
    assert.equal(
      normalizeInputToUrl('rtps bihar', 'GOOGLE'),
      'https://www.google.com/search?q=rtps+bihar'
    );
    assert.equal(
      normalizeInputToUrl('digilocker', 'DUCKDUCKGO'),
      'https://duckduckgo.com/?q=digilocker'
    );
  });

  it('returns clickable searchResults and portal actionLinks instead of blank/dead pages', () => {
    const serp = getPortalContent('https://www.google.com/search?q=rtps+bihar+caste+certificate');
    assert.ok(Array.isArray(serp.searchResults) && serp.searchResults.length >= 4);
    assert.equal(serp.searchResults[0].targetUrl, 'https://serviceonline.bihar.gov.in');

    const rtps = getPortalContent('https://serviceonline.bihar.gov.in');
    assert.ok(Array.isArray(rtps.actionLinks) && rtps.actionLinks.length >= 2);
  });
});
