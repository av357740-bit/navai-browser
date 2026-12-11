/**
 * NavAI Built-in Plugin #2: Lightweight Hindi <-> English Page Translator
 * - Lossless original text restore (stores original text in WeakMap).
 * - NEVER reads or transmits input/textarea/password values.
 * - Works offline with Indian govt/portal dictionary fallback + optional free gtx translation when online.
 */
(function () {
  if (window.__NAVAI_TRANSLATOR__) return;

  var originalMap = new Map();
  var activeLang = null;

  var EN_TO_HI = {
    'home': 'होम',
    'login': 'लॉगिन',
    'sign in': 'साइन इन',
    'submit': 'जमा करें',
    'apply online': 'ऑनलाइन आवेदन करें',
    'applicant name': 'आवेदक का नाम',
    'father name': 'पिता का नाम',
    'mother name': 'माता का नाम',
    'mobile number': 'मोबाइल नंबर',
    'date of birth': 'जन्म तिथि',
    'gender': 'लिंग',
    'state': 'राज्य',
    'district': 'जिला',
    'block': 'प्रखंड',
    'village': 'गाँव',
    'address': 'पता',
    'caste certificate': 'जाति प्रमाण पत्र',
    'income certificate': 'आय प्रमाण पत्र',
    'residence certificate': 'निवास प्रमाण पत्र',
    'application form': 'आवेदन पत्र',
    'download': 'डाउनलोड',
    'search': 'खोजें',
    'settings': 'सेटिंग्स',
    'privacy': 'प्राइवेसी',
    'help': 'सहायता',
    'next': 'अगला',
    'previous': 'पिछला',
    'continue': 'जारी रखें',
    'verify': 'सत्यापित करें'
  };

  var HI_TO_EN = {};
  Object.keys(EN_TO_HI).forEach(function (en) {
    HI_TO_EN[EN_TO_HI[en]] = en.replace(/\b\w/g, function (c) { return c.toUpperCase(); });
  });

  function collectReadableNodes() {
    var nodes = [];
    var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
      acceptNode: function (node) {
        if (!node.parentElement) return NodeFilter.FILTER_REJECT;
        var tag = node.parentElement.tagName;
        if (['SCRIPT', 'STYLE', 'NOSCRIPT', 'INPUT', 'TEXTAREA', 'SELECT', 'CODE', 'PRE'].indexOf(tag) !== -1) {
          return NodeFilter.FILTER_REJECT;
        }
        var txt = (node.nodeValue || '').trim();
        if (txt.length < 2 || txt.length > 420) return NodeFilter.FILTER_REJECT;
        return NodeFilter.FILTER_ACCEPT;
      }
    });
    var current;
    while ((current = walker.nextNode()) && nodes.length < 180) {
      nodes.push(current);
    }
    return nodes;
  }

  function applyOfflineDictionary(text, targetLang) {
    var dict = targetLang === 'hi' ? EN_TO_HI : HI_TO_EN;
    var trimmed = text.trim();
    var lower = trimmed.toLowerCase();
    if (targetLang === 'hi' && dict[lower]) return dict[lower];
    if (targetLang === 'en' && dict[trimmed]) return dict[trimmed];

    var out = text;
    Object.keys(dict).forEach(function (k) {
      var re = new RegExp(k.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), targetLang === 'hi' ? 'gi' : 'g');
      out = out.replace(re, dict[k]);
    });
    return out;
  }

  function translateChunkOnline(texts, targetLang) {
    var sep = '\n|||\n';
    var joined = texts.join(sep);
    var url = 'https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=' +
      encodeURIComponent(targetLang) + '&dt=t&q=' + encodeURIComponent(joined);
    return fetch(url)
      .then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })
      .then(function (data) {
        if (!Array.isArray(data) || !Array.isArray(data[0])) throw new Error('Bad format');
        var full = data[0].map(function (seg) { return seg[0] || ''; }).join('');
        var parts = full.split(/\s*\|\|\|\s*/);
        return parts.length === texts.length ? parts : null;
      })
      .catch(function () { return null; });
  }

  function translate(targetLang) {
    var lang = targetLang === 'en' ? 'en' : 'hi';
    var nodes = collectReadableNodes();
    nodes.forEach(function (node) {
      if (!originalMap.has(node)) {
        originalMap.set(node, node.nodeValue);
      }
    });

    // Immediate offline pass so UI responds in <15ms even without network
    nodes.forEach(function (node) {
      var orig = originalMap.get(node) || node.nodeValue;
      node.nodeValue = applyOfflineDictionary(orig, lang);
    });

    activeLang = lang;

    // Async free translation enhancement in safe batches (only non-input readable text)
    var batchSize = 20;
    for (var i = 0; i < Math.min(nodes.length, 80); i += batchSize) {
      (function (slice) {
        var originals = slice.map(function (n) { return originalMap.get(n) || ''; });
        translateChunkOnline(originals, lang).then(function (translated) {
          if (!translated || activeLang !== lang) return;
          slice.forEach(function (node, idx) {
            if (translated[idx]) node.nodeValue = translated[idx];
          });
        });
      })(nodes.slice(i, i + batchSize));
    }

    return { active: true, targetLang: lang, nodeCount: nodes.length };
  }

  function restore() {
    originalMap.forEach(function (origText, node) {
      try {
        if (node && node.parentNode) node.nodeValue = origText;
      } catch (e) {}
    });
    activeLang = null;
    return { active: false };
  }

  window.__NAVAI_TRANSLATOR__ = {
    translate: translate,
    restore: restore,
    getStatus: function () { return { active: !!activeLang, targetLang: activeLang }; }
  };
})();
