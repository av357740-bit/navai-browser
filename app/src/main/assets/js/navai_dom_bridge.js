(function () {
  const BRIDGE_VERSION = '1.4.0';
  if (window.__NAVAI_DOM_BRIDGE__ && window.__NAVAI_DOM_BRIDGE__.version === BRIDGE_VERSION) return;

  const STYLE_ID = 'navai-bridge-styles-v14';
  const FLAME_WRAP_ID = 'navai-flame-hud-wrap';
  const FLAME_CANVAS_ID = 'navai-flame-canvas';
  const FLAME_LABEL_ID = 'navai-flame-label';
  const CURSOR_ID = 'navai-ai-cursor';
  const TRAIL_CLASS = 'navai-cursor-trail-dot';
  const ACTIVE_CLASS = 'navai-active-highlight';
  const PAUSE_CLASS = 'navai-human-pause-highlight';

  const FINAL_ACTION_REGEX =
    /(final\s*submit|submit\s*application|submit\s*form|\bsubmit\b|pay\b|pay\s*now|payment|proceed\s*to\s*pay|make\s*payment|lock\s*application|\bfinal\b|verify\s*otp|delete\s*application|place\s*order|checkout|confirm\s*purchase|buy\s*now\s*&\s*pay|भुगतान|अंतिम\s*सबमिट|सबमिट|लॉक)/i;
  const SAFE_NEXT_REGEX =
    /(save\s*(&|and)\s*next|save\s*(&|and)\s*continue|\bnext\b|\bcontinue\b|next\s*step|next\s*page|proceed\s*to\s*step|search|find|explore|read\s*more|add\s*to\s*cart|apply\s*filter|sort\s*by|आगे\s*बढ़ें|अगला)/i;
  const OTP_OR_PIN_REGEX = /(otp|one[-_ ]?time|mpin|tpin|(?:^|[^a-z])pin(?:$|[^a-z])|cvv|cvc|card.?num|upi.?id|vpa)/i;
  const CAPTCHA_REGEX = /(captcha|security\s*code|verification\s*code|word\s*verification|कैप्चा)/i;
  const CLOSE_HINT_REGEX =
    /(close|dismiss|cancel|skip|not\s*now|no\s*thanks|maybe\s*later|got\s*it|accept\s*all|reject\s*all|बंद\s*करें|हटाएं|✕|✖|×)/i;
  const POPUP_CONTAINER_SELECTOR =
    'dialog[open], [role="dialog"], [role="alertdialog"], [aria-modal="true"], .modal.show, .modal.open, .modal-dialog, [class*="modal"], [class*="popup"], [class*="dialog"], [class*="overlay"], [class*="consent"], [class*="cookie"]';

  const ASSISTANT_GUIDANCE =
    'Use distinct navai_* tools cleanly with few calls. Inspect with navai_inspect_screen (check hasActivePopup/activePopups and close with navai_click_target using closeNavaiId or dismissPopup:true), read visible text with navai_read_viewport, scroll 4 ways with navai_scroll_page, and ALWAYS pause via navai_request_human_step before CAPTCHA, OTP, password, file upload, payment, or Final Submit.';

  let hudTimer = null;
  let flameRaf = null;
  let flameActive = false;
  let lastCursorPos = { x: Math.round((window.innerWidth || 390) * 0.5), y: Math.round((window.innerHeight || 700) * 0.65) };
  let lastViewportLineSet = new Set();
  let lastPageSnapshot = null;

  function sanitizeActionText(raw) {
    const clean = String(raw || '')
      .replace(/\bthinking\.{0,3}\b/gi, 'Working on page')
      .replace(/\s+/g, ' ')
      .trim();
    return clean.slice(0, 78) || 'Working on current page';
  }

  function sleep(ms) {
    return new Promise((resolve) => setTimeout(resolve, ms));
  }

  function ensureStyles(doc) {
    if (!doc || doc.getElementById(STYLE_ID)) return;
    const style = doc.createElement('style');
    style.id = STYLE_ID;
    style.textContent = `
      .${ACTIVE_CLASS} {
        outline: 2.5px solid #4da3ff !important;
        outline-offset: 2px !important;
        box-shadow: 0 0 0 5px rgba(30, 107, 255, 0.28), 0 0 16px rgba(77, 163, 255, 0.45) !important;
        transition: outline 160ms ease, box-shadow 160ms ease !important;
      }
      @keyframes navaiPulseGreen {
        0%, 100% { box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.42); }
        50% { box-shadow: 0 0 0 9px rgba(16, 185, 129, 0.78); }
      }
      .${PAUSE_CLASS} {
        outline: 3px solid #10B981 !important;
        outline-offset: 2px !important;
        animation: navaiPulseGreen 1.15s ease-in-out infinite !important;
      }
      #${FLAME_WRAP_ID} {
        position: fixed;
        bottom: 6px;
        left: 25%;
        width: 50%;
        z-index: 2147483647;
        pointer-events: none;
        display: none;
        flex-direction: column;
        align-items: center;
        gap: 4px;
      }
      #${FLAME_LABEL_ID} {
        max-width: 100%;
        padding: 3px 10px;
        border-radius: 999px;
        background: rgba(10, 15, 26, 0.88);
        border: 1px solid rgba(77, 163, 255, 0.5);
        color: #eaf4ff;
        font: 600 11px/1.25 system-ui, -apple-system, sans-serif;
        letter-spacing: 0.01em;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
        box-shadow: 0 4px 14px rgba(10, 15, 26, 0.45);
      }
      #${FLAME_CANVAS_ID} {
        width: 100%;
        height: 13px;
        border-radius: 999px;
        display: block;
        filter: drop-shadow(0 0 8px rgba(30, 107, 255, 0.75));
      }
      #${CURSOR_ID} {
        position: fixed;
        top: 0;
        left: 0;
        z-index: 2147483646;
        pointer-events: none;
        display: none;
        width: 17px;
        height: 17px;
        filter: drop-shadow(0 0 6px rgba(77, 163, 255, 0.95)) drop-shadow(0 2px 4px rgba(10, 15, 26, 0.55));
        transition: transform 340ms cubic-bezier(0.22, 1, 0.36, 1), opacity 180ms ease;
        will-change: transform;
      }
      .${TRAIL_CLASS} {
        position: fixed;
        top: 0;
        left: 0;
        z-index: 2147483645;
        pointer-events: none;
        width: 5px;
        height: 5px;
        border-radius: 999px;
        background: #4da3ff;
        box-shadow: 0 0 8px #1e6bff;
        opacity: 0;
        transition: opacity 280ms ease, transform 280ms ease;
      }
    `;
    (doc.head || doc.documentElement).appendChild(style);
  }

  function startFlameAnimation(canvas) {
    if (flameRaf || !canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const render = (now) => {
      const wrap = document.getElementById(FLAME_WRAP_ID);
      if (!wrap || wrap.style.display === 'none') {
        flameRaf = null;
        return;
      }
      const w = canvas.width;
      const h = canvas.height;
      const t = now * (flameActive ? 0.0085 : 0.003);

      ctx.clearRect(0, 0, w, h);
      // Dark trough base (#0a0f1a)
      ctx.fillStyle = '#0a0f1a';
      ctx.fillRect(0, h * 0.55, w, h * 0.45);

      const drawFlameLayer = (color, ampScale, freq, phaseShift, baseRatio) => {
        ctx.beginPath();
        ctx.moveTo(0, h);
        const steps = 42;
        for (let i = 0; i <= steps; i++) {
          const x = (i / steps) * w;
          const edgeMask = Math.sin((i / steps) * Math.PI);
          const wave =
            Math.sin(i * freq + t + phaseShift) * 0.45 +
            Math.sin(i * (freq * 1.9) - t * 1.35 + phaseShift * 2) * 0.35 +
            Math.cos(i * (freq * 3.1) + t * 2.1) * 0.2;
          const peak = Math.max(0.08, (0.5 + wave * 0.5) * edgeMask * ampScale);
          const y = h - peak * h * baseRatio;
          ctx.lineTo(x, y);
        }
        ctx.lineTo(w, h);
        ctx.closePath();
        ctx.fillStyle = color;
        ctx.fill();
      };

      drawFlameLayer('#1e6bff', flameActive ? 0.98 : 0.58, 0.52, 0.0, 0.96);
      drawFlameLayer('#4da3ff', flameActive ? 0.85 : 0.46, 0.71, 1.4, 0.82);
      drawFlameLayer('#eaf4ff', flameActive ? 0.62 : 0.3, 0.96, 2.7, 0.58);

      flameRaf = window.requestAnimationFrame(render);
    };

    flameRaf = window.requestAnimationFrame(render);
  }

  function ensureVisualOverlayElements() {
    ensureStyles(document);
    let wrap = document.getElementById(FLAME_WRAP_ID);
    if (!wrap && (document.body || document.documentElement)) {
      wrap = document.createElement('div');
      wrap.id = FLAME_WRAP_ID;
      wrap.setAttribute('aria-hidden', 'true');
      const label = document.createElement('div');
      label.id = FLAME_LABEL_ID;
      const canvas = document.createElement('canvas');
      canvas.id = FLAME_CANVAS_ID;
      canvas.width = 260;
      canvas.height = 14;
      wrap.appendChild(label);
      wrap.appendChild(canvas);
      (document.body || document.documentElement).appendChild(wrap);
    }

    let cursor = document.getElementById(CURSOR_ID);
    if (!cursor && (document.body || document.documentElement)) {
      cursor = document.createElement('div');
      cursor.id = CURSOR_ID;
      cursor.setAttribute('aria-hidden', 'true');
      cursor.innerHTML =
        '<svg viewBox="0 0 18 18" width="17" height="17" fill="none">' +
        '<path d="M2.5 1.8L15.2 8.2L9.4 10.1L7.5 15.9L2.5 1.8Z" fill="#eaf4ff" stroke="#1e6bff" stroke-width="1.6" stroke-linejoin="round"/>' +
        '</svg>';
      (document.body || document.documentElement).appendChild(cursor);
    }
    return {
      wrap,
      label: document.getElementById(FLAME_LABEL_ID),
      canvas: document.getElementById(FLAME_CANVAS_ID),
      cursor,
    };
  }

  function spawnCursorTrail(fromX, fromY, toX, toY) {
    const parent = document.body || document.documentElement;
    if (!parent) return;
    [0.25, 0.55, 0.8].forEach((ratio, idx) => {
      const dot = document.createElement('div');
      dot.className = TRAIL_CLASS;
      const dx = Math.round(fromX + (toX - fromX) * ratio);
      const dy = Math.round(fromY + (toY - fromY) * ratio);
      dot.style.transform = `translate3d(${dx}px, ${dy}px, 0) scale(${1 - idx * 0.15})`;
      dot.style.opacity = String(0.62 - idx * 0.14);
      parent.appendChild(dot);
      setTimeout(() => {
        dot.style.opacity = '0';
        dot.style.transform = `translate3d(${dx}px, ${dy}px, 0) scale(0.3)`;
      }, 60 + idx * 55);
      setTimeout(() => dot.remove(), 420);
    });
  }

  function showVisualHud(labelText, targetEl, options) {
    try {
      const { wrap, label, canvas, cursor } = ensureVisualOverlayElements();
      flameActive = true;
      if (wrap && label) {
        label.textContent = sanitizeActionText(labelText);
        wrap.style.display = 'flex';
        startFlameAnimation(canvas);
      }

      if (cursor && targetEl && typeof targetEl.getBoundingClientRect === 'function') {
        const rect = targetEl.getBoundingClientRect();
        if (rect.width > 0 && rect.height > 0) {
          const cx = Math.min(Math.max(8, Math.round(rect.left + Math.min(rect.width * 0.55, 72))), Math.max(24, window.innerWidth - 24));
          const cy = Math.min(Math.max(8, Math.round(rect.top + Math.min(rect.height * 0.5, 22))), Math.max(24, window.innerHeight - 24));
          spawnCursorTrail(lastCursorPos.x, lastCursorPos.y, cx, cy);
          lastCursorPos = { x: cx, y: cy };
          cursor.style.display = 'block';
          const pressScale = options?.press ? 1.2 : 1;
          cursor.style.transform = `translate3d(${cx}px, ${cy}px, 0) scale(${pressScale})`;
          if (options?.press) {
            setTimeout(() => {
              if (cursor) cursor.style.transform = `translate3d(${cx}px, ${cy}px, 0) scale(1)`;
            }, 190);
          }
        }
      }

      if (hudTimer) clearTimeout(hudTimer);
      hudTimer = setTimeout(() => {
        flameActive = false;
        if (wrap) wrap.style.display = 'none';
        if (cursor) cursor.style.display = 'none';
      }, 6000);
    } catch (_) {}
  }

  function getAccessibleRoots() {
    const roots = [{ root: document, doc: document, frameIndex: 0, inShadow: false }];
    const queue = [{ root: document, doc: document, frameIndex: 0 }];
    let frameCounter = 0;

    while (queue.length > 0 && roots.length < 40) {
      const current = queue.shift();
      let allEls;
      try {
        allEls = current.root.querySelectorAll('*');
      } catch (_) {
        continue;
      }
      for (const el of allEls) {
        if (el.shadowRoot) {
          const entry = { root: el.shadowRoot, doc: current.doc, frameIndex: current.frameIndex, inShadow: true };
          roots.push(entry);
          queue.push(entry);
        }
        if (el.tagName === 'IFRAME') {
          try {
            if (el.contentDocument && el.contentDocument.body) {
              frameCounter += 1;
              const entry = { root: el.contentDocument, doc: el.contentDocument, frameIndex: frameCounter, inShadow: false };
              roots.push(entry);
              queue.push(entry);
            }
          } catch (_) {
            // Cross-origin iframe safely skipped
          }
        }
      }
    }
    return roots;
  }

  function isElementVisible(el) {
    if (!el || el.type === 'hidden') return false;
    const win = el.ownerDocument?.defaultView || window;
    let style;
    try {
      style = win.getComputedStyle(el);
    } catch (_) {
      return false;
    }
    if (!style || style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') {
      return false;
    }
    const rect = el.getBoundingClientRect();
    return rect.width >= 2 && rect.height >= 2;
  }

  function isInViewport(el) {
    const rect = el.getBoundingClientRect();
    const vh = window.innerHeight || document.documentElement.clientHeight || 800;
    const vw = window.innerWidth || document.documentElement.clientWidth || 1200;
    return rect.bottom > 0 && rect.top < vh && rect.right > 0 && rect.left < vw;
  }

  function cssEscapeSafe(val) {
    if (typeof CSS !== 'undefined' && typeof CSS.escape === 'function') {
      return CSS.escape(val);
    }
    return String(val).replace(/([^\w-])/g, '\\$1');
  }

  function extractLabel(el) {
    const doc = el.ownerDocument || document;
    if (el.id) {
      try {
        const linked = doc.querySelector(`label[for="${cssEscapeSafe(el.id)}"]`);
        if (linked && linked.textContent.trim()) return linked.textContent.trim().replace(/\s+/g, ' ');
      } catch (_) {}
    }
    const parentLabel = el.closest ? el.closest('label') : null;
    if (parentLabel && parentLabel.textContent.trim()) {
      return parentLabel.textContent.trim().replace(/\s+/g, ' ');
    }
    const aria = el.getAttribute('aria-label');
    if (aria && aria.trim()) return aria.trim();

    const labelledBy = el.getAttribute('aria-labelledby');
    if (labelledBy) {
      const refEl = doc.getElementById(labelledBy.trim());
      if (refEl && refEl.textContent.trim()) return refEl.textContent.trim().replace(/\s+/g, ' ');
    }

    const titleAttr = el.getAttribute('title');
    if (titleAttr && titleAttr.trim()) return titleAttr.trim();

    const td = el.closest ? el.closest('td') : null;
    if (td && td.previousElementSibling) {
      const prevText = td.previousElementSibling.textContent.trim().replace(/\s+/g, ' ');
      if (prevText && prevText.length < 120) return prevText;
    }

    if (el.placeholder && el.placeholder.trim()) return el.placeholder.trim();

    const txt = (el.innerText || el.textContent || el.value || '').trim().replace(/\s+/g, ' ');
    if (txt && txt.length <= 140) return txt;
    const classAndAttr = `${el.className || ''} ${el.id || ''} ${el.getAttribute('data-dismiss') || ''} ${el.getAttribute('data-bs-dismiss') || ''} ${el.getAttribute('data-testid') || ''}`;
    if (CLOSE_HINT_REGEX.test(classAndAttr)) return 'Close Popup';
    return (el.name || el.id || el.type || el.tagName).toString();
  }

  function isLikelyCloseControl(el, popupRect) {
    if (!el || !isElementVisible(el)) return false;
    const aria = (el.getAttribute('aria-label') || '').trim();
    const title = (el.getAttribute('title') || '').trim();
    const txt = (el.innerText || el.textContent || '').trim();
    const attrMeta = `${aria} ${title} ${txt} ${el.className || ''} ${el.id || ''} ${el.getAttribute('data-dismiss') || ''} ${el.getAttribute('data-bs-dismiss') || ''} ${el.getAttribute('data-action') || ''} ${el.getAttribute('data-testid') || ''}`;
    if (CLOSE_HINT_REGEX.test(attrMeta)) return true;
    if (/^[x×✕✖]$/i.test(txt)) return true;
    if (popupRect) {
      const rect = el.getBoundingClientRect();
      const isCompactIcon = rect.width >= 14 && rect.width <= 56 && rect.height >= 14 && rect.height <= 56;
      const inTopRight = rect.top <= popupRect.top + 68 && rect.right >= popupRect.right - 72;
      const hasSvgOrIcon = Boolean(el.querySelector('svg, img, i, [class*="icon"], [class*="close"]'));
      if (isCompactIcon && inTopRight && (hasSvgOrIcon || el.tagName.toLowerCase() === 'button' || el.getAttribute('role') === 'button')) {
        return true;
      }
    }
    return false;
  }

  function isNavaiInternalOverlay(el) {
    if (!el) return false;
    const id = el.id || '';
    if (id === FLAME_WRAP_ID || id === CURSOR_ID || id === FLAME_LABEL_ID || id === FLAME_CANVAS_ID) return true;
    return Boolean(el.closest && (el.closest(`#${FLAME_WRAP_ID}`) || el.closest(`#${CURSOR_ID}`)));
  }

  function isActivePopupContainer(el) {
    if (!el || isNavaiInternalOverlay(el) || !isElementVisible(el)) return false;
    const tag = el.tagName.toLowerCase();
    if (tag === 'html' || tag === 'body' || tag === 'main') return false;
    const rect = el.getBoundingClientRect();
    if (rect.width < 120 || rect.height < 48) return false;
    if (tag === 'dialog' && el.hasAttribute('open')) return true;
    const role = (el.getAttribute('role') || '').toLowerCase();
    if (role === 'dialog' || role === 'alertdialog' || el.getAttribute('aria-modal') === 'true') return true;
    const win = el.ownerDocument?.defaultView || window;
    try {
      const style = win.getComputedStyle(el);
      const pos = style.position;
      const z = parseInt(style.zIndex || '0', 10) || 0;
      const cls = String(el.className || '').toLowerCase();
      if ((pos === 'fixed' || pos === 'sticky' || pos === 'absolute') && z >= 20) {
        if (/(modal|popup|dialog|overlay|consent|cookie|lightbox|drawer|sheet|backdrop)/i.test(cls)) {
          return true;
        }
        if (pos === 'fixed' && z >= 100 && rect.width <= window.innerWidth * 0.98 && rect.height >= 70) {
          return true;
        }
      }
    } catch (_) {}
    return false;
  }

  function findActivePopupContainers(roots) {
    const raw = [];
    const seen = new Set();
    roots.forEach(({ root, frameIndex, inShadow }) => {
      try {
        root.querySelectorAll(POPUP_CONTAINER_SELECTOR).forEach((el) => {
          if (!seen.has(el) && isActivePopupContainer(el)) {
            seen.add(el);
            raw.push({ el, frameIndex, inShadow });
          }
        });
      } catch (_) {}
      try {
        root.querySelectorAll('div, section, aside').forEach((el) => {
          if (seen.has(el) || isNavaiInternalOverlay(el)) return;
          const win = el.ownerDocument?.defaultView || window;
          const style = win.getComputedStyle(el);
          const z = parseInt(style.zIndex || '0', 10) || 0;
          if (style.position === 'fixed' && z >= 100 && isActivePopupContainer(el)) {
            seen.add(el);
            raw.push({ el, frameIndex, inShadow });
          }
        });
      } catch (_) {}
    });

    // Prefer innermost real dialog containers (avoid counting outer backdrop + inner dialog twice)
    return raw.filter((item) => !raw.some((other) => other.el !== item.el && item.el.contains(other.el))).slice(0, 6);
  }

  function classifyManualRestriction(el, label) {
    const tag = el.tagName.toLowerCase();
    const type = (el.getAttribute('type') || '').toLowerCase();
    const autocomplete = (el.getAttribute('autocomplete') || '').toLowerCase();
    const descriptor = `${label} ${el.name || ''} ${el.id || ''} ${el.placeholder || ''}`;

    if (tag === 'input' && type === 'file') {
      return { manualOnly: true, manualReason: 'MANUAL_FILE_UPLOAD' };
    }
    if (tag === 'input' && type === 'password') {
      return { manualOnly: true, manualReason: 'PASSWORD_BLOCKED' };
    }
    if (autocomplete === 'one-time-code' || OTP_OR_PIN_REGEX.test(descriptor)) {
      return { manualOnly: true, manualReason: 'OTP_VERIFICATION' };
    }
    if (CAPTCHA_REGEX.test(descriptor)) {
      return { manualOnly: true, manualReason: 'CAPTCHA' };
    }
    return { manualOnly: false, manualReason: null };
  }

  function isFinalSubmitElement(el, label) {
    const tag = el.tagName.toLowerCase();
    if (tag === 'a' && el.hasAttribute('href') && !/javascript:/i.test(el.getAttribute('href') || '')) {
      return FINAL_ACTION_REGEX.test(label);
    }
    const type = (el.getAttribute('type') || '').toLowerCase();
    const descriptor = `${label} ${el.value || ''} ${el.id || ''} ${el.name || ''} ${(el.textContent || '').slice(0, 80)}`.trim();
    if (SAFE_NEXT_REGEX.test(descriptor) && !FINAL_ACTION_REGEX.test(descriptor)) return false;
    if (FINAL_ACTION_REGEX.test(descriptor)) return true;
    if (type === 'submit' && !SAFE_NEXT_REGEX.test(descriptor)) return true;
    return false;
  }

  function findElementByNavaiId(navaiId) {
    if (!navaiId) return null;
    const roots = getAccessibleRoots();
    let fallback = null;
    const esc = cssEscapeSafe(navaiId);
    for (const { root } of roots) {
      let matches;
      try {
        matches = root.querySelectorAll(`[data-navai-id="${esc}"]`);
      } catch (_) {
        continue;
      }
      for (const el of matches) {
        if (isElementVisible(el)) return el;
        if (!fallback) fallback = el;
      }
    }
    return fallback;
  }

  function findElementByTextMatch(textMatch, preferInput) {
    const needle = String(textMatch || '').trim().toLowerCase();
    if (!needle) return null;
    const roots = getAccessibleRoots();
    let bestPartial = null;
    const sel = preferInput
      ? 'input, select, textarea, [contenteditable="true"], [role="combobox"], [role="textbox"], [role="slider"]'
      : 'button, a, input, select, textarea, [role="button"], [role="link"], [role="tab"], [role="option"], [role="menuitem"], [onclick], li, div, span';
    for (const { root } of roots) {
      let nodes;
      try {
        nodes = root.querySelectorAll(sel);
      } catch (_) {
        continue;
      }
      for (const el of nodes) {
        if (!isElementVisible(el)) continue;
        const lbl = extractLabel(el).toLowerCase();
        if (!lbl) continue;
        if (lbl === needle) return el;
        if (!bestPartial && lbl.includes(needle) && lbl.length < needle.length + 65) {
          bestPartial = el;
        }
      }
    }
    return bestPartial;
  }

  function resolveTargetElement(navaiId, textMatch, preferInput) {
    if (navaiId) {
      const byId = findElementByNavaiId(navaiId);
      if (byId) return byId;
    }
    if (textMatch) {
      return findElementByTextMatch(textMatch, preferInput);
    }
    return null;
  }

  function clearAllHighlights() {
    getAccessibleRoots().forEach(({ root }) => {
      try {
        root.querySelectorAll(`.${ACTIVE_CLASS}, .${PAUSE_CLASS}`).forEach((el) => {
          el.classList.remove(ACTIVE_CLASS, PAUSE_CLASS);
        });
      } catch (_) {}
    });
    const wrap = document.getElementById(FLAME_WRAP_ID);
    if (wrap) wrap.style.display = 'none';
    const cursor = document.getElementById(CURSOR_ID);
    if (cursor) cursor.style.display = 'none';
    flameActive = false;
    return { ok: true };
  }

  async function scrollAndHighlightElement(el, mode, hudLabel, press) {
    if (!el) return;
    const doc = el.ownerDocument || document;
    ensureStyles(doc);
    getAccessibleRoots().forEach(({ root }) => {
      try {
        root.querySelectorAll(`.${ACTIVE_CLASS}, .${PAUSE_CLASS}`).forEach((node) => {
          node.classList.remove(ACTIVE_CLASS, PAUSE_CLASS);
        });
      } catch (_) {}
    });
    try {
      el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
    } catch (_) {
      try {
        el.scrollIntoView();
      } catch (__) {}
    }
    await sleep(110);
    el.classList.add(mode === 'pause' ? PAUSE_CLASS : ACTIVE_CLASS);
    showVisualHud(
      mode === 'pause' ? `Manual step: ${hudLabel || extractLabel(el)}` : hudLabel || extractLabel(el),
      el,
      { press: Boolean(press) }
    );
  }

  function normalizeDateForInput(el, rawValue) {
    const val = String(rawValue || '').trim();
    const type = (el.getAttribute('type') || '').toLowerCase();
    const ddmmyyyy = val.match(/^(\d{2})[\/\-](\d{2})[\/\-](\d{4})$/);
    const yyyymmdd = val.match(/^(\d{4})-(\d{2})-(\d{2})$/);
    if (type === 'date' && ddmmyyyy) {
      return `${ddmmyyyy[3]}-${ddmmyyyy[2]}-${ddmmyyyy[1]}`;
    }
    if (type !== 'date' && yyyymmdd && /dd[\/\-]mm[\/\-]yyyy/i.test(el.placeholder || '')) {
      return `${yyyymmdd[3]}/${yyyymmdd[2]}/${yyyymmdd[1]}`;
    }
    return val;
  }

  function setNativeValue(el, value) {
    if (el.isContentEditable) {
      el.textContent = String(value || '');
      return;
    }
    const win = el.ownerDocument?.defaultView || window;
    const proto =
      el.tagName === 'TEXTAREA'
        ? win.HTMLTextAreaElement?.prototype
        : el.tagName === 'SELECT'
          ? win.HTMLSelectElement?.prototype
          : win.HTMLInputElement?.prototype;
    const descriptor = proto ? Object.getOwnPropertyDescriptor(proto, 'value') : null;
    if (descriptor && typeof descriptor.set === 'function') {
      descriptor.set.call(el, value);
    } else {
      el.value = value;
    }
  }

  function dispatchHumanEvents(el, pressEnter) {
    el.dispatchEvent(new Event('focus', { bubbles: true }));
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
    if (pressEnter) {
      try {
        el.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, cancelable: true, key: 'Enter', code: 'Enter', keyCode: 13 }));
        el.dispatchEvent(new KeyboardEvent('keypress', { bubbles: true, cancelable: true, key: 'Enter', code: 'Enter', keyCode: 13 }));
        el.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, cancelable: true, key: 'Enter', code: 'Enter', keyCode: 13 }));
        if (el.form && typeof el.form.requestSubmit === 'function') {
          el.form.requestSubmit();
        }
      } catch (_) {}
    }
    el.dispatchEvent(new Event('blur', { bubbles: true }));
  }

  function collectValidationErrors() {
    const errors = [];
    const selector =
      '.error, .invalid-feedback, .field-validation-error, .text-danger, [role="alert"], .alert-danger, .alert-warning';
    getAccessibleRoots().forEach(({ root }) => {
      try {
        root.querySelectorAll(selector).forEach((el) => {
          if (!isElementVisible(el)) return;
          const txt = (el.textContent || '').trim().replace(/\s+/g, ' ');
          if (txt && txt.length < 220 && !errors.includes(txt)) {
            errors.push(txt);
          }
        });
      } catch (_) {}
    });
    return errors.slice(0, 15);
  }

  function detectStepHeading() {
    const candidates = document.querySelectorAll(
      'h1, h2, h3, .step.active, .wizard-step.active, [aria-current="step"], .page-title, legend'
    );
    const parts = [];
    candidates.forEach((el) => {
      if (!isElementVisible(el)) return;
      const t = (el.textContent || '').trim().replace(/\s+/g, ' ');
      if (t && t.length <= 120 && !parts.includes(t)) {
        parts.push(t);
      }
    });
    return parts.slice(0, 4).join(' · ');
  }

  function isCustomClickableTarget(el) {
    const tag = el.tagName.toLowerCase();
    if (tag === 'html' || tag === 'body' || tag === 'main' || tag === 'section' || tag === 'header' || tag === 'footer') {
      return false;
    }
    if (el.hasAttribute('onclick') || el.getAttribute('tabindex') === '0') return true;
    const win = el.ownerDocument?.defaultView || window;
    try {
      const style = win.getComputedStyle(el);
      if (style.cursor !== 'pointer') return false;
      const rect = el.getBoundingClientRect();
      if (rect.width < 18 || rect.height < 16 || rect.width > window.innerWidth * 0.92 || rect.height > 220) {
        return false;
      }
      const txt = (el.innerText || el.getAttribute('aria-label') || el.getAttribute('title') || '').trim();
      const closeIcon = isLikelyCloseControl(el, null);
      if ((!txt && !closeIcon) || txt.length > 90) return false;
      // Avoid giant container divs that wrap many interactive elements
      if (el.querySelectorAll('button, a, input, select').length > 1) return false;
      return true;
    } catch (_) {
      return false;
    }
  }

  function inspectScreen(options) {
    const includeButtons = options?.includeButtons !== false;
    const viewportOnly = Boolean(options?.viewportOnly);
    const maxTextChars = Math.min(Math.max(Number(options?.maxTextChars) || 2200, 300), 5000);
    const roots = getAccessibleRoots();
    let counter = 0;
    let navLinksIncluded = 0;
    const MAX_NAV_LINKS = 80;
    const fields = [];
    const buttons = [];
    const seenEls = new Set();
    const seenActionRects = new Set();

    const baseSelector = includeButtons
      ? 'input, select, textarea, [contenteditable="true"], button, a[href], a[role="button"], input[type="button"], input[type="submit"], [role="button"], [role="link"], [role="tab"], [role="menuitem"], [role="combobox"], [role="radio"], [role="checkbox"], [role="switch"], [role="slider"], [role="option"]'
      : 'input, select, textarea, [contenteditable="true"], [role="combobox"], [role="radio"], [role="checkbox"], [role="switch"], [role="slider"]';

    roots.forEach(({ root }) => {
      try {
        root.querySelectorAll('[data-navai-id]').forEach((oldEl) => oldEl.removeAttribute('data-navai-id'));
      } catch (_) {}
    });

    const registerElement = (el, frameIndex, inShadow, forcedClickable) => {
      if (seenEls.has(el) || !isElementVisible(el)) return;
      if (viewportOnly && !isInViewport(el)) return;

      const tag = el.tagName.toLowerCase();
      const role = (el.getAttribute('role') || '').toLowerCase();
      const type = (el.getAttribute('type') || role || tag).toLowerCase();
      const isAnchor = tag === 'a' && el.hasAttribute('href') && role !== 'button' && !el.classList.contains('btn');
      const label = extractLabel(el).slice(0, 120);

      if (forcedClickable) {
        const rect = el.getBoundingClientRect();
        const rectKey = `${Math.round(rect.left / 12)}:${Math.round(rect.top / 12)}:${label.toLowerCase().slice(0, 28)}`;
        if (seenActionRects.has(rectKey)) return;
        seenActionRects.add(rectKey);
      }

      if (isAnchor) {
        if (!label || label.length < 2) return;
        if (navLinksIncluded >= MAX_NAV_LINKS) return;
        navLinksIncluded += 1;
      }

      seenEls.add(el);
      counter += 1;
      const navaiId = `n_${counter}`;
      el.setAttribute('data-navai-id', navaiId);

      const restriction = classifyManualRestriction(el, label);
      const isButtonLike =
        forcedClickable ||
        tag === 'button' ||
        tag === 'a' ||
        type === 'button' ||
        type === 'submit' ||
        role === 'button' ||
        role === 'link' ||
        role === 'tab' ||
        role === 'menuitem' ||
        role === 'option';

      const entry = {
        navaiId,
        id: navaiId,
        domId: el.id || '',
        name: el.name || '',
        tag,
        type,
        label,
        inViewport: isInViewport(el),
        required: Boolean(el.required || el.getAttribute('aria-required') === 'true'),
        disabled: Boolean(el.disabled || el.getAttribute('aria-disabled') === 'true'),
        manualOnly: restriction.manualOnly,
        ...(restriction.manualReason ? { manualReason: restriction.manualReason } : {}),
        ...(frameIndex > 0 ? { inIframe: true } : {}),
        ...(inShadow ? { inShadowDom: true } : {}),
      };

      if (isButtonLike) {
        entry.isFinalSubmit = isFinalSubmitElement(el, label);
        entry.isSafeNext = SAFE_NEXT_REGEX.test(label) && !entry.isFinalSubmit;
        if (tag === 'a' && el.getAttribute('href')) {
          entry.isNavigationLink = true;
          entry.href = String(el.getAttribute('href')).slice(0, 140);
        }
        buttons.push(entry);
      } else if (tag === 'select') {
        entry.options = Array.from(el.options || [])
          .slice(0, 120)
          .map((opt) => ({
            value: opt.value,
            label: (opt.textContent || '').trim(),
            selected: opt.selected,
          }));
        fields.push(entry);
      } else if (type === 'checkbox' || type === 'radio' || role === 'switch') {
        entry.checked = Boolean(el.checked || el.getAttribute('aria-checked') === 'true');
        if (el.value) entry.optionValue = el.value;
        fields.push(entry);
      } else {
        if (!restriction.manualOnly && type !== 'password') {
          entry.currentValue = String(el.isContentEditable ? el.textContent || '' : el.value || '').slice(0, 120);
        }
        fields.push(entry);
      }
    };

    roots.forEach(({ root, frameIndex, inShadow }) => {
      try {
        root.querySelectorAll(baseSelector).forEach((el) => registerElement(el, frameIndex, inShadow, false));
      } catch (_) {}

      // Deep SPA clickable discovery (Flipkart Add to Cart / Buy Now / filter chips / React divs)
      if (includeButtons) {
        let customCount = 0;
        try {
          const candidates = root.querySelectorAll('div, span, li, p, label');
          for (const el of candidates) {
            if (customCount >= 65) break;
            if (seenEls.has(el)) continue;
            if (isCustomClickableTarget(el)) {
              registerElement(el, frameIndex, inShadow, true);
              customCount += 1;
            }
          }
        } catch (_) {}
      }
    });

    // Detect active popups/modals/cookie banners & ensure icon-only close buttons get registered!
    const popupContainers = findActivePopupContainers(roots);
    const activePopups = popupContainers.map(({ el: popupEl, frameIndex, inShadow }, idx) => {
      const popupRect = popupEl.getBoundingClientRect();
      let closeEl = null;
      const closeCandidates = popupEl.querySelectorAll('button, a, [role="button"], span, div, svg, [data-dismiss], [data-bs-dismiss]');
      for (const cand of closeCandidates) {
        if (!isElementVisible(cand)) continue;
        if (isLikelyCloseControl(cand, popupRect)) {
          const clickableAncestor = cand.tagName.toLowerCase() === 'svg' && cand.closest('button, [role="button"], a')
            ? cand.closest('button, [role="button"], a')
            : cand;
          if (!seenEls.has(clickableAncestor)) {
            registerElement(clickableAncestor, frameIndex, inShadow, true);
          }
          if (!closeEl) closeEl = clickableAncestor;
        }
      }

      const popupHeadingEl = popupEl.querySelector('h1, h2, h3, h4, [class*="title"], [class*="header"], header');
      const popupTitle = (popupHeadingEl?.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 120);
      const popupText = (popupEl.innerText || popupEl.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 800);
      const popupActionNodes = Array.from(popupEl.querySelectorAll('[data-navai-id]'));
      const popupButtons = [];
      const popupFields = [];
      popupActionNodes.forEach((node) => {
        const nid = node.getAttribute('data-navai-id');
        if (!nid) return;
        const tag = node.tagName.toLowerCase();
        const item = {
          navaiId: nid,
          label: extractLabel(node).slice(0, 80),
          isCloseButton: node === closeEl || isLikelyCloseControl(node, popupRect),
        };
        if (tag === 'input' || tag === 'select' || tag === 'textarea') {
          popupFields.push(item);
        } else {
          popupButtons.push(item);
        }
      });

      const closeNavaiId = closeEl?.getAttribute('data-navai-id') || popupButtons.find((b) => b.isCloseButton)?.navaiId || null;
      return {
        index: idx,
        title: popupTitle || 'Popup Dialog',
        text: popupText,
        closeNavaiId,
        buttons: popupButtons.slice(0, 15),
        fields: popupFields.slice(0, 15),
      };
    });

    const rawText = (document.body?.innerText || '').replace(/\s+/g, ' ').trim();
    const refMatches = rawText.match(/\b(?:BRCCO|RTPS|NSP|SSC|APP|REF|ACK|ORD|INV)[-\/A-Z0-9]{4,24}\b/g) || [];
    const combinedAll = fields.concat(buttons);

    const snapshot = {
      ok: true,
      version: BRIDGE_VERSION,
      url: window.location.href,
      title: document.title,
      readyState: document.readyState,
      stepHeading: detectStepHeading(),
      scrollY: Math.round(window.scrollY || 0),
      scrollX: Math.round(window.scrollX || 0),
      viewport: {
        width: window.innerWidth,
        height: window.innerHeight,
        scrollHeight: document.documentElement?.scrollHeight || document.body?.scrollHeight || 0,
        scrollWidth: document.documentElement?.scrollWidth || document.body?.scrollWidth || 0,
      },
      hasActivePopup: activePopups.length > 0,
      activePopupsCount: activePopups.length,
      activePopups,
      fieldsCount: combinedAll.length,
      fields: combinedAll,
      inputFieldsCount: fields.length,
      buttonsCount: buttons.length,
      manualOnlyFields: fields
        .filter((f) => f.manualOnly)
        .map((f) => ({ navaiId: f.navaiId, label: f.label, reason: f.manualReason })),
      validationErrors: collectValidationErrors(),
      referenceNumbers: Array.from(new Set(refMatches)).slice(0, 6),
      textSummary: rawText.slice(0, maxTextChars),
      assistantGuidance: ASSISTANT_GUIDANCE,
    };

    lastPageSnapshot = {
      url: snapshot.url,
      title: snapshot.title,
      lines: (document.body?.innerText || '')
        .split('\n')
        .map((l) => l.trim())
        .filter((l) => l.length > 2),
      fieldValues: Object.fromEntries(fields.map((f) => [f.label || f.navaiId, f.currentValue ?? f.checked ?? ''])),
      errors: snapshot.validationErrors,
    };
    return snapshot;
  }

  function collectVisibleViewportLines() {
    const lines = [];
    const seen = new Set();
    const walker = document.createTreeWalker(document.body || document.documentElement, NodeFilter.SHOW_TEXT);
    let node;
    while ((node = walker.nextNode())) {
      const text = (node.nodeValue || '').replace(/\s+/g, ' ').trim();
      if (!text || text.length < 2) continue;
      const parent = node.parentElement;
      if (!parent || !isElementVisible(parent) || !isInViewport(parent)) continue;
      const tag = parent.tagName.toLowerCase();
      if (tag === 'script' || tag === 'style' || tag === 'noscript') continue;
      if (!seen.has(text)) {
        seen.add(text);
        lines.push(text);
      }
    }
    return lines;
  }

  function readViewport(options) {
    const maxChars = Math.min(Math.max(Number(options?.maxChars) || 2800, 400), 6000);
    const lines = collectVisibleViewportLines();
    lastViewportLineSet = new Set(lines);
    const joined = lines.join('\n').slice(0, maxChars);
    const scrollHeight = Math.max(1, (document.documentElement?.scrollHeight || 1) - window.innerHeight);
    const scrollPercent = Math.min(100, Math.max(0, Math.round((window.scrollY / scrollHeight) * 100)));
    const activePopupContainers = findActivePopupContainers(getAccessibleRoots());
    const activePopupSummary = activePopupContainers.map((p) => ({
      title: (p.el.querySelector('h1,h2,h3,h4,[class*="title"]')?.textContent || 'Popup').replace(/\s+/g, ' ').trim().slice(0, 100),
      text: (p.el.innerText || p.el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 500),
    }));
    return {
      ok: true,
      url: window.location.href,
      title: document.title,
      scrollY: Math.round(window.scrollY),
      scrollX: Math.round(window.scrollX),
      scrollPercent,
      hasActivePopup: activePopupSummary.length > 0,
      activePopups: activePopupSummary,
      visibleLinesCount: lines.length,
      visibleText: joined,
    };
  }

  function readFullPage(options) {
    const maxChars = Math.min(Math.max(Number(options?.maxChars) || 5500, 500), 10000);
    const sectionFilter = String(options?.sectionFilter || '').trim().toLowerCase();
    const mainRoot = document.querySelector('main, article, [role="main"]') || document.body;
    const headings = Array.from((mainRoot || document).querySelectorAll('h1, h2, h3, h4'))
      .filter(isElementVisible)
      .map((h) => (h.textContent || '').replace(/\s+/g, ' ').trim())
      .filter(Boolean)
      .slice(0, 30);

    const blocks = [];
    const seen = new Set();
    (mainRoot || document).querySelectorAll('h1, h2, h3, h4, p, li, dt, dd, blockquote, pre').forEach((el) => {
      if (!isElementVisible(el)) return;
      if (el.closest('nav, footer')) return;
      const t = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
      if (!t || t.length < 3 || seen.has(t)) return;
      if (sectionFilter && !t.toLowerCase().includes(sectionFilter)) return;
      seen.add(t);
      blocks.push(t);
    });

    const text = (blocks.length > 0 ? blocks.join('\n') : (document.body?.innerText || '').trim()).slice(0, maxChars);
    return {
      ok: true,
      url: window.location.href,
      title: document.title,
      headings,
      text,
      validationErrors: collectValidationErrors(),
    };
  }

  function extractTable(options) {
    const maxRows = Math.min(Math.max(Number(options?.maxRows) || 80, 5), 250);
    const tables = [];
    const tableEls = Array.from(document.querySelectorAll('table, [role="table"], [role="grid"]')).filter(isElementVisible);
    const indices =
      typeof options?.tableIndex === 'number' && tableEls[options.tableIndex]
        ? [options.tableIndex]
        : tableEls.map((_, idx) => idx).slice(0, 8);

    for (const idx of indices) {
      const tbl = tableEls[idx];
      const headers = Array.from(tbl.querySelectorAll('thead th, tr:first-child th, [role="columnheader"]'))
        .map((c) => (c.innerText || c.textContent || '').replace(/\s+/g, ' ').trim())
        .filter(Boolean);
      const rowEls = Array.from(tbl.querySelectorAll('tbody tr, tr, [role="row"]')).slice(0, maxRows + 1);
      const rows = [];
      for (const r of rowEls) {
        const cells = Array.from(r.querySelectorAll('td, [role="cell"], [role="gridcell"]')).map((c) =>
          (c.innerText || c.textContent || '').replace(/\s+/g, ' ').trim()
        );
        if (cells.length > 0 && cells.some(Boolean)) {
          rows.push(cells);
        }
      }
      tables.push({
        tableIndex: idx,
        headers,
        rowCount: rows.length,
        rows: rows.slice(0, maxRows),
      });
    }
    return { ok: true, url: window.location.href, title: document.title, tablesCount: tables.length, tables };
  }

  function extractCards(options) {
    const maxCards = Math.min(Math.max(Number(options?.maxCards) || 25, 3), 60);
    const queryHint = String(options?.queryHint || '').trim().toLowerCase();
    const selectors = [
      'article',
      '[data-id]',
      '[data-asin]',
      '[class*="product"]',
      '[class*="card"]',
      '[class*="result"]',
      '[class*="question"]',
      '[class*="item"]',
      'li',
    ];
    const cards = [];
    const seenText = new Set();

    for (const sel of selectors) {
      const nodes = document.querySelectorAll(sel);
      for (const el of nodes) {
        if (cards.length >= maxCards) break;
        if (!isElementVisible(el)) continue;
        const rect = el.getBoundingClientRect();
        if (rect.width < 120 || rect.height < 42 || rect.height > 620) continue;
        const text = (el.innerText || '').replace(/\s+/g, ' ').trim();
        if (text.length < 18 || text.length > 650) continue;
        if (queryHint && !text.toLowerCase().includes(queryHint)) continue;
        const sig = text.slice(0, 70);
        if (seenText.has(sig)) continue;
        seenText.add(sig);

        const priceMatch = text.match(/(?:₹|Rs\.?|\$|€|£)\s?[0-9,]+(?:\.[0-9]{1,2})?/);
        const ratingMatch = text.match(/\b[1-5](?:\.[0-9])?\s*(?:★|stars?|\/5)\b/i);
        const headingEl = el.querySelector('h1, h2, h3, h4, a');
        const actionIds = Array.from(el.querySelectorAll('[data-navai-id]'))
          .slice(0, 4)
          .map((a) => ({ navaiId: a.getAttribute('data-navai-id'), label: extractLabel(a).slice(0, 50) }));

        cards.push({
          title: (headingEl?.textContent || text.slice(0, 80)).replace(/\s+/g, ' ').trim().slice(0, 120),
          price: priceMatch ? priceMatch[0] : null,
          rating: ratingMatch ? ratingMatch[0] : null,
          summary: text.slice(0, 260),
          actions: actionIds,
        });
      }
      if (cards.length >= maxCards) break;
    }

    return { ok: true, url: window.location.href, title: document.title, cardsCount: cards.length, cards };
  }

  function extractLinksAndMedia(options) {
    const maxItems = Math.min(Math.max(Number(options?.maxItems) || 50, 5), 120);
    const filter = String(options?.filterText || '').trim().toLowerCase();

    const links = Array.from(document.querySelectorAll('a[href]'))
      .filter(isElementVisible)
      .map((a) => ({
        text: (a.innerText || a.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().slice(0, 110),
        href: a.href,
        isDownload: Boolean(a.hasAttribute('download') || /\.(pdf|docx?|xlsx?|zip|csv|jpg|png)(\?|$)/i.test(a.href)),
        navaiId: a.getAttribute('data-navai-id') || null,
      }))
      .filter((l) => l.text && (!filter || l.text.toLowerCase().includes(filter) || l.href.toLowerCase().includes(filter)))
      .slice(0, maxItems);

    const images = Array.from(document.querySelectorAll('img[src]'))
      .filter(isElementVisible)
      .map((img) => ({
        alt: (img.alt || '').trim().slice(0, 100),
        src: img.currentSrc || img.src,
        width: Math.round(img.getBoundingClientRect().width),
        height: Math.round(img.getBoundingClientRect().height),
      }))
      .slice(0, Math.min(30, maxItems));

    const media = Array.from(document.querySelectorAll('video, audio')).map((m, idx) => ({
      index: idx,
      tag: m.tagName.toLowerCase(),
      paused: m.paused,
      muted: m.muted,
      currentTime: Math.round(m.currentTime || 0),
      duration: Number.isFinite(m.duration) ? Math.round(m.duration) : null,
      playbackRate: m.playbackRate,
    }));

    return { ok: true, url: window.location.href, title: document.title, links, images, media };
  }

  function readPdfOrCanvas(options) {
    const maxChars = Math.min(Math.max(Number(options?.maxChars) || 4000, 300), 8000);
    const chunks = [];

    // PDF.js text layers
    document.querySelectorAll('.textLayer, .pdfViewer, [class*="textLayer"]').forEach((layer) => {
      const t = (layer.innerText || layer.textContent || '').replace(/\s+/g, ' ').trim();
      if (t) chunks.push(`[PDF Text] ${t}`);
    });

    // Embedded PDF object/iframe/embed info
    document.querySelectorAll('embed[type*="pdf"], object[type*="pdf"], iframe[src*=".pdf"]').forEach((emb) => {
      chunks.push(`[Embedded PDF] ${emb.getAttribute('src') || emb.getAttribute('data') || 'inline PDF'}`);
    });

    // SVG readable text (charts, diagrams, scoreboards)
    const svgTexts = Array.from(document.querySelectorAll('svg text'))
      .map((t) => (t.textContent || '').trim())
      .filter(Boolean)
      .slice(0, 120);
    if (svgTexts.length > 0) {
      chunks.push(`[SVG Labels] ${svgTexts.join(' | ')}`);
    }

    // Canvas fallback text / aria descriptions
    const canvases = Array.from(document.querySelectorAll('canvas')).map((c, i) => ({
      index: i,
      ariaLabel: c.getAttribute('aria-label') || '',
      fallbackText: (c.textContent || '').trim(),
      width: c.width,
      height: c.height,
    }));

    return {
      ok: true,
      url: window.location.href,
      title: document.title,
      extractedText: chunks.join('\n').slice(0, maxChars),
      canvases,
    };
  }

  function getPageDiff() {
    const currentLines = (document.body?.innerText || '')
      .split('\n')
      .map((l) => l.trim())
      .filter((l) => l.length > 2);
    const prevLines = new Set(lastPageSnapshot?.lines || []);
    const newLines = currentLines.filter((l) => !prevLines.has(l)).slice(0, 60);
    const errors = collectValidationErrors();
    const diff = {
      ok: true,
      url: window.location.href,
      title: document.title,
      urlChanged: lastPageSnapshot ? lastPageSnapshot.url !== window.location.href : false,
      titleChanged: lastPageSnapshot ? lastPageSnapshot.title !== document.title : false,
      newlyAppearedText: newLines,
      validationErrors: errors,
    };
    lastPageSnapshot = {
      url: window.location.href,
      title: document.title,
      lines: currentLines,
      fieldValues: lastPageSnapshot?.fieldValues || {},
      errors,
    };
    return diff;
  }

  async function scrollPage(directionOrOpts, navaiIdOrAmount, maybeAmountPx) {
    let direction = 'down';
    let containerId = null;
    let amountPx = Math.round(window.innerHeight * 0.72);

    if (directionOrOpts && typeof directionOrOpts === 'object') {
      direction = String(directionOrOpts.direction || 'down').toLowerCase();
      containerId = directionOrOpts.containerId || directionOrOpts.navaiId || null;
      if (Number(directionOrOpts.amountPx) > 0) amountPx = Number(directionOrOpts.amountPx);
    } else {
      direction = String(directionOrOpts || 'down').toLowerCase();
      if (typeof navaiIdOrAmount === 'string' && navaiIdOrAmount.trim()) {
        containerId = navaiIdOrAmount.trim();
        if (typeof maybeAmountPx === 'number' && maybeAmountPx > 0) amountPx = maybeAmountPx;
      } else if (typeof navaiIdOrAmount === 'number' && navaiIdOrAmount > 0) {
        amountPx = navaiIdOrAmount;
      }
    }

    const beforeLines = new Set(lastViewportLineSet.size > 0 ? lastViewportLineSet : collectVisibleViewportLines());
    const container = containerId ? findElementByNavaiId(containerId) : null;

    if (direction === 'element' && container) {
      await scrollAndHighlightElement(container, 'active', `Moving to ${extractLabel(container)}`, false);
    } else if (container && (container.scrollHeight > container.clientHeight || container.scrollWidth > container.clientWidth)) {
      const horizStep = Math.round((container.clientWidth || 320) * 0.7);
      const vertStep = Math.round((container.clientHeight || 400) * 0.7);
      if (direction === 'down') container.scrollBy({ top: amountPx || vertStep, behavior: 'smooth' });
      else if (direction === 'up') container.scrollBy({ top: -(amountPx || vertStep), behavior: 'smooth' });
      else if (direction === 'right') container.scrollBy({ left: amountPx || horizStep, behavior: 'smooth' });
      else if (direction === 'left') container.scrollBy({ left: -(amountPx || horizStep), behavior: 'smooth' });
      else if (direction === 'top') container.scrollTo({ top: 0, behavior: 'smooth' });
      else if (direction === 'bottom') container.scrollTo({ top: container.scrollHeight, behavior: 'smooth' });
      showVisualHud(`Scrolling table ${direction}`, container);
    } else {
      const horizPx = Math.round(window.innerWidth * 0.65);
      if (direction === 'down') window.scrollBy({ top: amountPx, behavior: 'smooth' });
      else if (direction === 'up') window.scrollBy({ top: -amountPx, behavior: 'smooth' });
      else if (direction === 'right') window.scrollBy({ left: amountPx || horizPx, behavior: 'smooth' });
      else if (direction === 'left') window.scrollBy({ left: -(amountPx || horizPx), behavior: 'smooth' });
      else if (direction === 'top') window.scrollTo({ top: 0, behavior: 'smooth' });
      else if (direction === 'bottom') window.scrollTo({ top: document.documentElement.scrollHeight, behavior: 'smooth' });
      showVisualHud(`Scrolling ${direction} on page`, null);
    }

    await sleep(240);
    const afterLines = collectVisibleViewportLines();
    const newlyRevealed = afterLines.filter((line) => !beforeLines.has(line));
    lastViewportLineSet = new Set(afterLines);

    return {
      ok: true,
      url: window.location.href,
      title: document.title,
      direction,
      scrollY: Math.round(window.scrollY),
      scrollX: Math.round(window.scrollX),
      atBottom: window.innerHeight + window.scrollY >= (document.documentElement?.scrollHeight || 0) - 8,
      atTop: window.scrollY <= 4,
      newlyRevealedText: newlyRevealed.join('\n').slice(0, 2400),
      visibleText: afterLines.join('\n').slice(0, 2000),
      validationErrors: collectValidationErrors(),
    };
  }

  async function scrollToElement(args) {
    const el = resolveTargetElement(args?.navaiId || args?.id, args?.textMatch, false);
    if (!el) return { ok: false, error: 'Target element not found on page' };
    await scrollAndHighlightElement(el, 'active', `Scrolling to ${extractLabel(el)}`, false);
    return { ok: true, label: extractLabel(el), navaiId: el.getAttribute('data-navai-id') || null };
  }

  async function typeText(args) {
    const el = resolveTargetElement(args?.navaiId || args?.id, args?.textMatch, true);
    if (!el) return { ok: false, error: 'Input field not found' };

    const label = extractLabel(el);
    const restriction = classifyManualRestriction(el, label);
    if (restriction.manualOnly) {
      await scrollAndHighlightElement(el, 'pause', label, false);
      return {
        ok: true,
        requiresHumanPause: true,
        pause: {
          reason: restriction.manualReason,
          targetNavaiId: el.getAttribute('data-navai-id') || args?.navaiId,
          label,
          message: `Manual input required for "${label}". Please complete it and tap Resume.`,
        },
      };
    }

    await scrollAndHighlightElement(el, 'active', `Typing in ${label}`, true);
    const existing = el.isContentEditable ? el.textContent || '' : el.value || '';
    const nextVal = args?.clearFirst === false ? `${existing}${String(args?.text ?? '')}` : String(args?.text ?? '');
    setNativeValue(el, normalizeDateForInput(el, nextVal));
    dispatchHumanEvents(el, Boolean(args?.pressEnter));
    return { ok: true, label, valueLength: nextVal.length, pressedEnter: Boolean(args?.pressEnter) };
  }

  async function fillFormSteps(actions) {
    const list = Array.isArray(actions) ? actions : Array.isArray(actions?.fields) ? actions.fields : null;
    if (!list) {
      return { ok: false, error: 'fields must be an array', results: [] };
    }

    const results = [];
    let pauseRequested = null;

    for (const action of list) {
      const navaiId = action?.navaiId || action?.id;
      const textMatch = action?.textMatch || action?.label;
      const rawValue = action?.value;
      const el = resolveTargetElement(navaiId, textMatch, true);
      if (!el) {
        results.push({ navaiId, textMatch, status: 'not_found' });
        continue;
      }

      const label = extractLabel(el);
      const restriction = classifyManualRestriction(el, label);
      if (restriction.manualOnly) {
        await scrollAndHighlightElement(el, 'pause', label, false);
        pauseRequested = {
          reason: restriction.manualReason,
          targetNavaiId: el.getAttribute('data-navai-id') || navaiId,
          label,
        };
        results.push({ navaiId, label, status: 'skipped_manual_only', reason: restriction.manualReason });
        continue;
      }

      const tag = el.tagName.toLowerCase();
      const type = (el.getAttribute('type') || '').toLowerCase();
      if (tag === 'button' || type === 'submit') {
        results.push({ navaiId, label, status: 'skipped_not_fillable' });
        continue;
      }

      await scrollAndHighlightElement(el, 'active', `Filling ${label}`, true);

      if (tag === 'select') {
        const target = String(rawValue || '').trim();
        const targetLower = target.toLowerCase();
        const options = Array.from(el.options || []);
        const matched =
          options.find((o) => o.value === target) ||
          options.find((o) => (o.textContent || '').trim().toLowerCase() === targetLower) ||
          options.find((o) => (o.textContent || '').trim().toLowerCase().includes(targetLower));
        if (matched) {
          setNativeValue(el, matched.value);
          matched.selected = true;
          dispatchHumanEvents(el, false);
          results.push({ navaiId, label, status: 'filled', selectedLabel: (matched.textContent || '').trim() });
        } else {
          results.push({ navaiId, label, status: 'option_not_found' });
        }
      } else if (type === 'checkbox') {
        const desired = String(rawValue).toLowerCase() === 'true' || rawValue === true || rawValue === '1';
        el.checked = desired;
        dispatchHumanEvents(el, false);
        results.push({ navaiId, label, status: 'filled', checked: desired });
      } else if (type === 'radio') {
        el.checked = true;
        el.click();
        dispatchHumanEvents(el, false);
        results.push({ navaiId, label, status: 'filled', checked: true });
      } else {
        const normalized = normalizeDateForInput(el, rawValue);
        setNativeValue(el, normalized);
        dispatchHumanEvents(el, false);
        results.push({ navaiId, label, status: 'filled' });
      }
      // Visible step-by-step pacing so human sees each field filled
      await sleep(170);
    }

    const filledCount = results.filter((r) => r.status === 'filled').length;
    return {
      ok: true,
      filledCount,
      results,
      validationErrors: collectValidationErrors(),
      ...(pauseRequested ? { requiresHumanPause: true, pause: pauseRequested } : {}),
    };
  }

  function snapshotAllSelects() {
    const map = new Map();
    getAccessibleRoots().forEach(({ root }) => {
      try {
        root.querySelectorAll('select[data-navai-id]').forEach((sel) => {
          const id = sel.getAttribute('data-navai-id');
          const sig = Array.from(sel.options || [])
            .map((o) => `${o.value}|${(o.textContent || '').trim()}`)
            .join(';;');
          map.set(id, { el: sel, sig });
        });
      } catch (_) {}
    });
    return map;
  }

  async function selectOption(navaiIdOrArgs, maybeValueOrLabel, maybeWaitMs) {
    const args =
      navaiIdOrArgs && typeof navaiIdOrArgs === 'object'
        ? navaiIdOrArgs
        : { navaiId: navaiIdOrArgs, valueOrLabel: maybeValueOrLabel, waitMs: maybeWaitMs };

    const el = resolveTargetElement(args.navaiId || args.id, args.textMatch, false);
    if (!el) {
      return { ok: false, error: `Control ${args.navaiId || args.textMatch || ''} not found` };
    }

    const tag = el.tagName.toLowerCase();
    const type = (el.getAttribute('type') || '').toLowerCase();
    const role = (el.getAttribute('role') || '').toLowerCase();

    // Radio / checkbox / ARIA switch support
    if (type === 'radio' || type === 'checkbox' || role === 'switch' || role === 'checkbox' || role === 'radio') {
      await scrollAndHighlightElement(el, 'active', `Selecting ${extractLabel(el)}`, true);
      el.click();
      dispatchHumanEvents(el, false);
      return { ok: true, selectedLabel: extractLabel(el), checked: Boolean(el.checked || el.getAttribute('aria-checked') === 'true') };
    }

    // Custom React/ARIA combobox / dropdown fallback
    if (tag !== 'select') {
      await scrollAndHighlightElement(el, 'active', `Opening ${extractLabel(el)}`, true);
      el.click();
      await sleep(260);
      const wanted = String(args.valueOrLabel || '').trim();
      const optionEl = wanted ? findElementByTextMatch(wanted, false) : null;
      if (optionEl) {
        await scrollAndHighlightElement(optionEl, 'active', `Selecting ${wanted}`, true);
        optionEl.click();
        return { ok: true, selectedLabel: extractLabel(optionEl), customDropdown: true };
      }
      return { ok: false, error: `Custom option "${wanted}" not found after opening ${extractLabel(el)}` };
    }

    // Multi-select support
    if (el.multiple && Array.isArray(args.multiValues) && args.multiValues.length > 0) {
      await scrollAndHighlightElement(el, 'active', `Selecting options in ${extractLabel(el)}`, true);
      const wantedSet = new Set(args.multiValues.map((v) => String(v).trim().toLowerCase()));
      const selectedLabels = [];
      for (const opt of Array.from(el.options || [])) {
        const lbl = (opt.textContent || '').trim();
        const match = wantedSet.has(opt.value.toLowerCase()) || wantedSet.has(lbl.toLowerCase());
        opt.selected = match;
        if (match) selectedLabels.push(lbl);
      }
      dispatchHumanEvents(el, false);
      return { ok: true, selectedLabels };
    }

    const target = String(args.valueOrLabel || '').trim();
    const targetLower = target.toLowerCase();
    const options = Array.from(el.options || []);
    const matched =
      options.find((o) => o.value === target) ||
      options.find((o) => (o.textContent || '').trim().toLowerCase() === targetLower) ||
      options.find((o) => (o.textContent || '').trim().toLowerCase().includes(targetLower));

    if (!matched) {
      return {
        ok: false,
        error: `Option "${target}" not found in dropdown`,
        availableOptions: options.slice(0, 50).map((o) => (o.textContent || '').trim()),
      };
    }

    const beforeSelects = snapshotAllSelects();
    await scrollAndHighlightElement(el, 'active', `Selecting ${(matched.textContent || '').trim()}`, true);
    setNativeValue(el, matched.value);
    matched.selected = true;
    dispatchHumanEvents(el, false);

    const timeoutBudget = Math.min(Math.max(Number(args.waitMs) || 3500, 300), 5000);
    return new Promise((resolve) => {
      const observers = [];
      let settled = false;
      const finish = () => {
        if (settled) return;
        settled = true;
        observers.forEach((obs) => obs.disconnect());
        const cascadedDropdowns = [];
        getAccessibleRoots().forEach(({ root }) => {
          try {
            root.querySelectorAll('select').forEach((sel) => {
              const id = sel.getAttribute('data-navai-id');
              if (!id || id === (args.navaiId || el.getAttribute('data-navai-id'))) return;
              const newSig = Array.from(sel.options || [])
                .map((o) => `${o.value}|${(o.textContent || '').trim()}`)
                .join(';;');
              const prev = beforeSelects.get(id);
              if (!prev || prev.sig !== newSig) {
                cascadedDropdowns.push({
                  navaiId: id,
                  label: extractLabel(sel),
                  options: Array.from(sel.options || [])
                    .slice(0, 120)
                    .map((o) => ({ value: o.value, label: (o.textContent || '').trim() })),
                });
              }
            });
          } catch (_) {}
        });
        resolve({
          ok: true,
          navaiId: el.getAttribute('data-navai-id'),
          selectedValue: matched.value,
          selectedLabel: (matched.textContent || '').trim(),
          cascadedDropdowns,
        });
      };

      const settleTimer = setTimeout(finish, timeoutBudget);
      let debounceTimer = null;
      getAccessibleRoots().forEach(({ doc }) => {
        if (!doc?.body) return;
        const observer = new MutationObserver((mutations) => {
          const selectChanged = mutations.some(
            (m) =>
              m.target?.nodeName === 'SELECT' ||
              (m.addedNodes && Array.from(m.addedNodes).some((n) => n.nodeName === 'OPTION' || n.nodeName === 'SELECT'))
          );
          if (selectChanged) {
            if (debounceTimer) clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
              clearTimeout(settleTimer);
              finish();
            }, 320);
          }
        });
        observer.observe(doc.body, { childList: true, subtree: true });
        observers.push(observer);
      });
    });
  }

  async function setDateOrSlider(args) {
    const el = resolveTargetElement(args?.navaiId || args?.id, args?.textMatch, true);
    if (!el) return { ok: false, error: 'Date or slider control not found' };
    const label = extractLabel(el);
    const val = normalizeDateForInput(el, args?.value);
    await scrollAndHighlightElement(el, 'active', `Setting ${label} to ${val}`, true);
    setNativeValue(el, val);
    dispatchHumanEvents(el, false);
    return { ok: true, label, value: el.value };
  }

  async function clickTarget(navaiIdOrArgs) {
    const args =
      navaiIdOrArgs && typeof navaiIdOrArgs === 'object'
        ? navaiIdOrArgs
        : { navaiId: navaiIdOrArgs, action: 'click' };

    // Dedicated popup dismissal: click topmost popup's close control or dispatch Escape
    if (args.dismissPopup === true || String(args.action || '').toLowerCase() === 'dismiss_popup') {
      const popups = findActivePopupContainers(getAccessibleRoots());
      if (popups.length > 0) {
        const topPopup = popups[popups.length - 1].el;
        const popupRect = topPopup.getBoundingClientRect();
        const closeCandidates = topPopup.querySelectorAll('button, a, [role="button"], span, div, svg, [data-dismiss], [data-bs-dismiss]');
        for (const cand of closeCandidates) {
          if (isLikelyCloseControl(cand, popupRect)) {
            const target = cand.tagName.toLowerCase() === 'svg' && cand.closest('button, [role="button"], a')
              ? cand.closest('button, [role="button"], a')
              : cand;
            await scrollAndHighlightElement(target, 'active', 'Closing popup', true);
            target.click();
            return { ok: true, clicked: true, dismissedPopup: true, label: extractLabel(target) };
          }
        }
        await pressKey({ key: 'Escape' });
        if (topPopup.tagName.toLowerCase() === 'dialog' && typeof topPopup.close === 'function') {
          try { topPopup.close(); } catch (_) {}
        }
        return { ok: true, clicked: false, dismissedPopup: true, method: 'Escape' };
      }
      return { ok: true, clicked: false, dismissedPopup: false, note: 'No active popup found' };
    }

    let el = resolveTargetElement(args.navaiId || args.id || args.elementId, args.textMatch, false);
    if (!el && args.textMatch && CLOSE_HINT_REGEX.test(String(args.textMatch))) {
      const popups = findActivePopupContainers(getAccessibleRoots());
      if (popups.length > 0) {
        const topPopup = popups[popups.length - 1].el;
        const popupRect = topPopup.getBoundingClientRect();
        for (const cand of topPopup.querySelectorAll('button, a, [role="button"], span, div, [data-dismiss], [data-bs-dismiss]')) {
          if (isLikelyCloseControl(cand, popupRect)) {
            el = cand;
            break;
          }
        }
      }
    }
    if (!el) {
      return { ok: false, error: `Element ${args.navaiId || args.textMatch || ''} not found` };
    }

    const label = extractLabel(el);
    const type = (el.getAttribute('type') || '').toLowerCase();
    const action = String(args.action || 'click').toLowerCase();

    if (type === 'file') {
      await scrollAndHighlightElement(el, 'pause', label, false);
      return {
        ok: true,
        clicked: false,
        requiresHumanPause: true,
        pause: {
          reason: 'MANUAL_FILE_UPLOAD',
          targetNavaiId: el.getAttribute('data-navai-id') || args.navaiId,
          label,
          message: 'Please select and upload your photo/document manually, then tap Resume AI.',
        },
      };
    }

    if (action !== 'hover' && isFinalSubmitElement(el, label)) {
      await scrollAndHighlightElement(el, 'pause', label, false);
      return {
        ok: true,
        clicked: false,
        requiresHumanPause: true,
        pause: {
          reason: 'FINAL_SUBMIT_CONFIRMATION',
          targetNavaiId: el.getAttribute('data-navai-id') || args.navaiId,
          label,
          message: `Safety pause: please review everything and click "${label}" manually.`,
        },
      };
    }

    const verb =
      action === 'hover'
        ? 'Hovering'
        : action === 'double_click'
          ? 'Double-clicking'
          : action === 'right_click'
            ? 'Opening menu on'
            : action === 'long_press'
              ? 'Long-pressing'
              : 'Clicking';

    await scrollAndHighlightElement(el, 'active', `${verb} ${label}`, action !== 'hover');

    if (action === 'hover') {
      el.dispatchEvent(new MouseEvent('mouseover', { bubbles: true }));
      el.dispatchEvent(new MouseEvent('mouseenter', { bubbles: true }));
    } else if (action === 'double_click') {
      el.dispatchEvent(new MouseEvent('dblclick', { bubbles: true, cancelable: true }));
      el.click();
    } else if (action === 'right_click') {
      el.dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, cancelable: true, button: 2 }));
    } else if (action === 'long_press') {
      el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
      await sleep(550);
      el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true }));
      el.click();
    } else {
      el.click();
    }

    return { ok: true, clicked: true, action, navaiId: el.getAttribute('data-navai-id') || args.navaiId, label };
  }

  async function pressKey(args) {
    const key = String(args?.key || 'Enter');
    const target = args?.navaiId ? findElementByNavaiId(args.navaiId) : document.activeElement || document.body;
    if (target && typeof target.focus === 'function') {
      target.focus();
    }
    showVisualHud(`Pressing ${key}`, target !== document.body ? target : null);
    const opts = {
      key,
      bubbles: true,
      cancelable: true,
      ctrlKey: Boolean(args?.ctrl),
      shiftKey: Boolean(args?.shift),
      altKey: Boolean(args?.alt),
    };
    (target || document).dispatchEvent(new KeyboardEvent('keydown', opts));
    (target || document).dispatchEvent(new KeyboardEvent('keypress', opts));
    (target || document).dispatchEvent(new KeyboardEvent('keyup', opts));
    return { ok: true, key };
  }

  async function waitForCondition(args) {
    const timeoutMs = Math.min(Math.max(Number(args?.timeoutMs) || 8000, 400), 15000);
    const textAppears = String(args?.textAppears || '').trim().toLowerCase();
    const textDisappears = String(args?.textDisappears || '').trim().toLowerCase();
    const urlContains = String(args?.urlContains || '').trim().toLowerCase();
    const waitForLoadersGone = Boolean(args?.waitForLoadersGone);
    const deadline = Date.now() + timeoutMs;

    showVisualHud('Waiting for page content to settle', null);

    while (Date.now() < deadline) {
      const bodyLower = (document.body?.innerText || '').toLowerCase();
      let satisfied = true;
      if (textAppears && !bodyLower.includes(textAppears)) satisfied = false;
      if (textDisappears && bodyLower.includes(textDisappears)) satisfied = false;
      if (urlContains && !window.location.href.toLowerCase().includes(urlContains)) satisfied = false;
      if (waitForLoadersGone) {
        const loaders = document.querySelectorAll('[aria-busy="true"], .spinner, .loading, [class*="skeleton"]');
        for (const l of loaders) {
          if (isElementVisible(l)) {
            satisfied = false;
            break;
          }
        }
      }
      if (satisfied && document.readyState !== 'loading') {
        return { ok: true, matched: true, url: window.location.href, title: document.title };
      }
      await sleep(220);
    }
    return { ok: true, matched: false, timedOut: true, url: window.location.href, title: document.title };
  }

  async function controlMedia(args) {
    const action = String(args?.action || 'status').toLowerCase();
    const value = Number(args?.value);
    const mediaEl = document.querySelector('video') || document.querySelector('audio');
    if (!mediaEl) return { ok: false, error: 'No video or audio player found on this page' };

    showVisualHud(`Media control: ${action}`, mediaEl);
    if (action === 'play') await mediaEl.play().catch(() => {});
    else if (action === 'pause') mediaEl.pause();
    else if (action === 'toggle') {
      if (mediaEl.paused) await mediaEl.play().catch(() => {});
      else mediaEl.pause();
    } else if (action === 'mute') mediaEl.muted = true;
    else if (action === 'unmute') mediaEl.muted = false;
    else if (action === 'volume' && Number.isFinite(value)) mediaEl.volume = Math.min(1, Math.max(0, value));
    else if (action === 'speed' && Number.isFinite(value)) mediaEl.playbackRate = Math.min(4, Math.max(0.25, value));
    else if (action === 'seek' && Number.isFinite(value)) mediaEl.currentTime = Math.max(0, value);
    else if (action === 'forward') mediaEl.currentTime += Number.isFinite(value) ? value : 10;
    else if (action === 'backward') mediaEl.currentTime = Math.max(0, mediaEl.currentTime - (Number.isFinite(value) ? value : 10));
    else if (action === 'captions' && mediaEl.textTracks && mediaEl.textTracks.length > 0) {
      const track = mediaEl.textTracks[0];
      track.mode = track.mode === 'showing' ? 'hidden' : 'showing';
    }

    return {
      ok: true,
      action,
      paused: mediaEl.paused,
      muted: mediaEl.muted,
      volume: mediaEl.volume,
      playbackRate: mediaEl.playbackRate,
      currentTime: Math.round(mediaEl.currentTime || 0),
      duration: Number.isFinite(mediaEl.duration) ? Math.round(mediaEl.duration) : null,
    };
  }

  async function findInPage(args) {
    const query = String(args?.query || '').trim();
    if (!query) return { ok: false, error: 'query is required' };
    const needle = query.toLowerCase();
    const occurrence = Math.max(1, Number(args?.occurrence) || 1);
    const matches = [];
    const walker = document.createTreeWalker(document.body || document.documentElement, NodeFilter.SHOW_TEXT);
    let node;
    while ((node = walker.nextNode())) {
      const text = (node.nodeValue || '').trim();
      if (!text) continue;
      const idx = text.toLowerCase().indexOf(needle);
      if (idx >= 0 && node.parentElement && isElementVisible(node.parentElement)) {
        matches.push({ el: node.parentElement, snippet: text.slice(Math.max(0, idx - 40), idx + query.length + 80) });
      }
    }
    const chosen = matches[occurrence - 1] || matches[0];
    if (chosen) {
      await scrollAndHighlightElement(chosen.el, 'active', `Found "${query}"`, false);
    }
    return {
      ok: true,
      query,
      totalMatches: matches.length,
      snippets: matches.slice(0, 8).map((m) => m.snippet),
    };
  }

  function getClockAndLocale() {
    const now = new Date();
    const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
    return {
      ok: true,
      iso: now.toISOString(),
      localString: now.toLocaleString(),
      timezone: tz,
      language: navigator.language || 'en-IN',
      viewport: { width: window.innerWidth, height: window.innerHeight },
    };
  }

  async function executeStepPlan(plan) {
    const normalizedPlan = Array.isArray(plan) ? { actions: plan } : plan || {};
    const summary = {
      ok: true,
      fillResult: null,
      dropdownResults: [],
      actionResults: [],
      clickResult: null,
      requiresHumanPause: false,
      pause: null,
    };

    if (Array.isArray(normalizedPlan.fill) && normalizedPlan.fill.length > 0) {
      const fRes = await fillFormSteps(normalizedPlan.fill);
      summary.fillResult = fRes;
      if (fRes.requiresHumanPause) {
        summary.requiresHumanPause = true;
        summary.pause = fRes.pause;
      }
    }

    if (!summary.requiresHumanPause && Array.isArray(normalizedPlan.dropdowns) && normalizedPlan.dropdowns.length > 0) {
      for (const dd of normalizedPlan.dropdowns) {
        const dRes = await selectOption({
          navaiId: dd?.navaiId || dd?.id,
          textMatch: dd?.textMatch,
          valueOrLabel: dd?.valueOrLabel || dd?.value || dd?.option,
          waitMs: dd?.waitMs || 3500,
        });
        summary.dropdownResults.push(dRes);
      }
    }

    if (!summary.requiresHumanPause && Array.isArray(normalizedPlan.actions)) {
      for (const step of normalizedPlan.actions) {
        const type = String(step?.type || '').toLowerCase();
        let stepRes = { ok: false, error: `Unsupported step type: ${type}` };
        if (type === 'fill' || type === 'type') {
          stepRes = await fillFormSteps([{ navaiId: step.navaiId || step.id, textMatch: step.textMatch, value: step.value ?? step.text ?? '' }]);
        } else if (type === 'select') {
          stepRes = await selectOption({ navaiId: step.navaiId || step.id, textMatch: step.textMatch, valueOrLabel: step.option ?? step.value ?? step.valueOrLabel });
        } else if (type === 'click') {
          stepRes = await clickTarget({ navaiId: step.navaiId || step.id, textMatch: step.textMatch || step.label, action: step.action || 'click' });
        } else if (type === 'scroll') {
          stepRes = await scrollPage({ direction: step.direction || 'down', amountPx: step.amountPx });
        } else if (type === 'key') {
          stepRes = await pressKey(step);
        } else if (type === 'wait') {
          stepRes = await waitForCondition(step);
        }
        summary.actionResults.push(stepRes);
        if (stepRes?.requiresHumanPause) {
          summary.requiresHumanPause = true;
          summary.pause = stepRes.pause;
          break;
        }
      }
    }

    if ((normalizedPlan.clickNextId || normalizedPlan.clickNextText) && !summary.requiresHumanPause) {
      const cRes = await clickTarget({
        navaiId: normalizedPlan.clickNextId,
        textMatch: normalizedPlan.clickNextText,
        action: 'click',
      });
      summary.clickResult = cRes;
      if (cRes.requiresHumanPause) {
        summary.requiresHumanPause = true;
        summary.pause = cRes.pause;
      }
    }

    return summary;
  }

  async function highlightForHuman(navaiId, message) {
    if (!navaiId) {
      if (message) showVisualHud(message, null);
      return { ok: true };
    }
    const el = findElementByNavaiId(navaiId);
    if (el) await scrollAndHighlightElement(el, 'pause', message || extractLabel(el), false);
    return { ok: Boolean(el) };
  }

  async function invoke(toolName, rawArgs) {
    const args = rawArgs && typeof rawArgs === 'object' ? rawArgs : {};
    switch (toolName) {
      case 'navai_inspect_screen':
      case 'browser_get_screen_state':
      case 'browser_get_form_snapshot':
      case 'browser_get_active_tab':
        return inspectScreen(args);
      case 'navai_read_viewport':
        return readViewport(args);
      case 'navai_read_full_page':
        return readFullPage(args);
      case 'navai_extract_table':
        return extractTable(args);
      case 'navai_extract_cards':
        return extractCards(args);
      case 'navai_extract_links_and_media':
        return extractLinksAndMedia(args);
      case 'navai_read_pdf_or_canvas':
        return readPdfOrCanvas(args);
      case 'navai_get_page_diff':
        return getPageDiff();
      case 'navai_scroll_page':
      case 'browser_scroll_and_read':
        return scrollPage(args);
      case 'navai_scroll_to_element':
        return scrollToElement(args);
      case 'navai_click_target':
      case 'browser_click_element':
        return clickTarget(args);
      case 'navai_type_text':
        return typeText(args);
      case 'navai_fill_form_steps':
      case 'browser_fill_page_batch':
      case 'browser_fill_fields':
        return fillFormSteps(args.fields || args.entries || args);
      case 'navai_select_option':
      case 'browser_select_dropdown':
        return selectOption(args);
      case 'navai_set_date_or_slider':
        return setDateOrSlider(args);
      case 'navai_press_key':
        return pressKey(args);
      case 'navai_wait_for_condition':
      case 'browser_wait_for_page_load':
        return waitForCondition(args);
      case 'navai_control_media':
        return controlMedia(args);
      case 'navai_find_in_page':
        return findInPage(args);
      case 'navai_get_clock_and_locale':
        return getClockAndLocale();
      case 'navai_execute_step_plan':
      case 'browser_execute_page_workflow':
        return executeStepPlan(args);
      case 'navai_clear_highlights':
        return clearAllHighlights();
      default:
        return { ok: false, error: `Unknown DOM bridge tool: ${toolName}` };
    }
  }

  window.__NAVAI_DOM_BRIDGE__ = {
    version: BRIDGE_VERSION,
    invoke,
    inspectScreen,
    getScreenState: inspectScreen,
    getFormSnapshot: inspectScreen,
    readViewport,
    readFullPage,
    extractTable,
    extractCards,
    extractLinksAndMedia,
    readPdfOrCanvas,
    getPageDiff,
    scrollPage,
    scrollAndRead: scrollPage,
    scrollToElement,
    clickTarget,
    clickElement: clickTarget,
    typeText,
    fillFormSteps,
    fillPageBatch: fillFormSteps,
    fillFields: fillFormSteps,
    selectOption,
    selectDropdown: selectOption,
    setDateOrSlider,
    pressKey,
    waitForCondition,
    controlMedia,
    findInPage,
    getClockAndLocale,
    executeStepPlan,
    executePageWorkflow: executeStepPlan,
    highlightForHuman,
    clearAllHighlights,
  };
})();
