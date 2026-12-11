/**
 * NavAI Built-in Plugin #1: Reader Mode (Distraction-Free Reading + Clean Text Extractor)
 * Supports Light, Sepia, and OLED Dark themes + adjustable font size (14px-28px).
 */
(function () {
  if (window.__NAVAI_READER__) return;

  var OVERLAY_ID = 'navai-reader-overlay-root';
  var state = {
    active: false,
    theme: 'sepia',
    fontSize: 18
  };

  var THEMES = {
    light: { bg: '#FFFFFF', fg: '#14171A', muted: '#52606D', border: '#E4E7EB' },
    sepia: { bg: '#F7F1E3', fg: '#2C241B', muted: '#6E5E4B', border: '#E3D5BA' },
    dark: { bg: '#000000', fg: '#E6EDF3', muted: '#8B949E', border: '#21262D' }
  };

  function scoreCandidate(el) {
    if (!el || !el.innerText) return 0;
    var text = el.innerText.trim();
    if (text.length < 180) return 0;
    var pCount = el.querySelectorAll('p').length;
    var linkChars = 0;
    el.querySelectorAll('a').forEach(function (a) {
      linkChars += (a.innerText || '').length;
    });
    var linkDensity = text.length > 0 ? linkChars / text.length : 1;
    if (linkDensity > 0.55) return 0;
    return text.length + pCount * 120;
  }

  function findMainArticle() {
    var preferred = document.querySelector('article, main, [role="main"], .post-content, .article-body, #content');
    if (preferred && scoreCandidate(preferred) > 250) {
      return preferred;
    }
    var best = document.body;
    var bestScore = 0;
    var candidates = document.querySelectorAll('article, main, section, div');
    for (var i = 0; i < candidates.length && i < 200; i++) {
      var s = scoreCandidate(candidates[i]);
      if (s > bestScore) {
        bestScore = s;
        best = candidates[i];
      }
    }
    return best || document.body;
  }

  function extractArticleBlocks() {
    var root = findMainArticle();
    var title = '';
    var h1 = document.querySelector('h1');
    if (h1 && h1.innerText.trim().length > 3) {
      title = h1.innerText.trim();
    } else {
      title = document.title || location.hostname;
    }

    var blocks = [];
    var seen = new Set();
    var nodes = root.querySelectorAll('h1, h2, h3, p, li, blockquote');
    for (var i = 0; i < nodes.length; i++) {
      var node = nodes[i];
      if (node.closest('nav, footer, aside, header, [class*="ad-"], [id*="ad-"], script, style')) continue;
      var txt = (node.innerText || '').replace(/\s+/g, ' ').trim();
      if (txt.length < 24 && node.tagName === 'P') continue;
      if (txt.length < 4 || seen.has(txt)) continue;
      seen.add(txt);
      blocks.push({ tag: node.tagName.toLowerCase(), text: txt });
    }

    if (blocks.length === 0) {
      var fallbackText = (document.body.innerText || '').replace(/\s+/g, ' ').trim();
      if (fallbackText) {
        blocks.push({ tag: 'p', text: fallbackText.slice(0, 12000) });
      }
    }
    return { title: title, host: location.hostname, blocks: blocks };
  }

  function applyThemeStyles() {
    var root = document.getElementById(OVERLAY_ID);
    if (!root) return;
    var t = THEMES[state.theme] || THEMES.sepia;
    root.style.background = t.bg;
    root.style.color = t.fg;
    root.style.fontSize = state.fontSize + 'px';
    var meta = root.querySelector('[data-navai-reader-meta]');
    if (meta) meta.style.color = t.muted;
    var bar = root.querySelector('[data-navai-reader-bar]');
    if (bar) {
      bar.style.background = t.bg;
      bar.style.borderBottomColor = t.border;
    }
  }

  function enable(theme, fontSize) {
    if (theme && THEMES[theme]) state.theme = theme;
    if (fontSize) state.fontSize = Math.max(14, Math.min(28, Number(fontSize) || 18));

    var existing = document.getElementById(OVERLAY_ID);
    if (existing) {
      applyThemeStyles();
      state.active = true;
      return { active: true, theme: state.theme, fontSize: state.fontSize };
    }

    var data = extractArticleBlocks();
    var overlay = document.createElement('div');
    overlay.id = OVERLAY_ID;
    overlay.setAttribute('style', [
      'position:fixed', 'inset:0', 'z-index:2147483645', 'overflow-y:auto',
      'font-family:Georgia, "Noto Serif Devanagari", serif',
      'line-height:1.75', 'padding:0 0 96px 0', 'box-sizing:border-box'
    ].join(';'));

    var bar = document.createElement('div');
    bar.setAttribute('data-navai-reader-bar', '1');
    bar.setAttribute('style', [
      'position:sticky', 'top:0', 'display:flex', 'align-items:center',
      'justify-content:space-between', 'padding:12px 18px',
      'border-bottom:1px solid #ddd', 'font-family:system-ui, sans-serif',
      'font-size:13px'
    ].join(';'));

    var brand = document.createElement('span');
    brand.textContent = 'NavAI Reader Mode';
    brand.style.fontWeight = '700';

    var closeBtn = document.createElement('button');
    closeBtn.textContent = 'Exit Reader';
    closeBtn.setAttribute('style', 'padding:6px 12px;border-radius:8px;border:1px solid currentColor;background:transparent;color:inherit;font-weight:600;cursor:pointer;');
    closeBtn.onclick = function () { disable(); };

    bar.appendChild(brand);
    bar.appendChild(closeBtn);
    overlay.appendChild(bar);

    var container = document.createElement('div');
    container.setAttribute('style', 'max-width:680px;margin:24px auto;padding:0 20px;');

    var h1 = document.createElement('h1');
    h1.textContent = data.title;
    h1.setAttribute('style', 'font-size:1.55em;line-height:1.3;margin:0 0 8px 0;font-weight:700;');
    container.appendChild(h1);

    var meta = document.createElement('div');
    meta.setAttribute('data-navai-reader-meta', '1');
    meta.textContent = data.host + ' • Distraction-free view';
    meta.setAttribute('style', 'font-family:system-ui, sans-serif;font-size:13px;margin-bottom:22px;');
    container.appendChild(meta);

    data.blocks.forEach(function (blk) {
      var el = document.createElement(blk.tag === 'h1' ? 'h2' : blk.tag);
      el.textContent = blk.text;
      if (blk.tag === 'h2' || blk.tag === 'h3' || blk.tag === 'h1') {
        el.setAttribute('style', 'font-size:1.2em;margin:22px 0 10px 0;font-weight:700;');
      } else if (blk.tag === 'blockquote') {
        el.setAttribute('style', 'border-left:3px solid currentColor;padding-left:14px;opacity:0.85;margin:16px 0;font-style:italic;');
      } else {
        el.setAttribute('style', 'margin:0 0 16px 0;');
      }
      container.appendChild(el);
    });

    overlay.appendChild(container);
    document.body.appendChild(overlay);
    state.active = true;
    applyThemeStyles();
    return { active: true, theme: state.theme, fontSize: state.fontSize, blocks: data.blocks.length };
  }

  function disable() {
    var existing = document.getElementById(OVERLAY_ID);
    if (existing) existing.remove();
    state.active = false;
    return { active: false };
  }

  function extractPlainText() {
    var data = extractArticleBlocks();
    var parts = [data.title];
    data.blocks.forEach(function (b) { parts.push(b.text); });
    return parts.join('. ').slice(0, 24000);
  }

  window.__NAVAI_READER__ = {
    enable: enable,
    disable: disable,
    toggle: function (theme, fontSize) {
      return state.active ? disable() : enable(theme, fontSize);
    },
    setTheme: function (theme) {
      if (THEMES[theme]) {
        state.theme = theme;
        applyThemeStyles();
      }
      return state;
    },
    setFontSize: function (size) {
      state.fontSize = Math.max(14, Math.min(28, Number(size) || 18));
      applyThemeStyles();
      return state;
    },
    extractPlainText: extractPlainText
  };
})();
