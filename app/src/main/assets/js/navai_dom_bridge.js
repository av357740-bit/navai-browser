(function () {
  if (window.__NAVAI_DOM_BRIDGE__ && window.__NAVAI_DOM_BRIDGE__.version === '1.3.0') return;

  const STYLE_ID = 'navai-bridge-styles';
  const HUD_ID = 'navai-ai-hud';
  const CURSOR_ID = 'navai-ai-cursor';
  const ACTIVE_CLASS = 'navai-active-highlight';
  const PAUSE_CLASS = 'navai-human-pause-highlight';

  const FINAL_ACTION_REGEX =
    /(final\s*submit|submit\s*application|submit\s*form|\bsubmit\b|pay\b|pay\s*now|payment|proceed\s*to\s*pay|make\s*payment|lock\s*application|\bfinal\b|verify\s*otp|delete\s*application|place\s*order|checkout|confirm\s*purchase|भुगतान|अंतिम\s*सबमिट|सबमिट|लॉक)/i;
  const SAFE_NEXT_REGEX =
    /(save\s*(&|and)\s*next|save\s*(&|and)\s*continue|\bnext\b|\bcontinue\b|next\s*step|next\s*page|proceed\s*to\s*step|search|find|explore|read\s*more|आगे\s*बढ़ें|अगला)/i;
  const OTP_OR_PIN_REGEX = /(otp|one[-_ ]?time|mpin|tpin|(?:^|[^a-z])pin(?:$|[^a-z])|cvv|cvc|card.?num|upi.?id|vpa)/i;
  const CAPTCHA_REGEX = /(captcha|security\s*code|verification\s*code|word\s*verification|कैप्चा)/i;

  const ASSISTANT_GUIDANCE =
    'Inspect ANY webpage with browser_get_screen_state (search engines, articles, portals, web apps, forms). Use browser_fill_page_batch, browser_click_element, browser_scroll_and_read, or browser_execute_page_workflow — each draws a live Cyan AI arrow + HUD on screen. ALWAYS pause via browser_request_human_permission before CAPTCHA, OTP, password, file upload, payment, or Final Submit.';

  let hudTimer = null;

  function ensureStyles(doc) {
    if (!doc || doc.getElementById(STYLE_ID)) return;
    const style = doc.createElement('style');
    style.id = STYLE_ID;
    style.textContent = `
      .${ACTIVE_CLASS} {
        outline: 3px solid #00D4FF !important;
        outline-offset: 2px !important;
        box-shadow: 0 0 0 5px rgba(0, 212, 255, 0.28) !important;
        transition: outline 160ms ease, box-shadow 160ms ease !important;
      }
      @keyframes navaiPulseGreen {
        0%, 100% { box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.38); }
        50% { box-shadow: 0 0 0 9px rgba(16, 185, 129, 0.72); }
      }
      .${PAUSE_CLASS} {
        outline: 3px solid #10B981 !important;
        outline-offset: 2px !important;
        animation: navaiPulseGreen 1.15s ease-in-out infinite !important;
      }
      #${HUD_ID} {
        position: fixed;
        top: 12px;
        left: 50%;
        transform: translateX(-50%);
        z-index: 2147483647;
        pointer-events: none;
        display: none;
        align-items: center;
        gap: 8px;
        padding: 7px 14px;
        border-radius: 999px;
        background: rgba(7, 26, 38, 0.94);
        border: 1.5px solid rgba(0, 212, 255, 0.75);
        color: #E0F7FF;
        font: 600 12px/1.3 system-ui, -apple-system, sans-serif;
        box-shadow: 0 8px 24px rgba(0, 0, 0, 0.35);
        max-width: 88vw;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
      #${CURSOR_ID} {
        position: fixed;
        z-index: 2147483646;
        pointer-events: none;
        display: none;
        width: 30px;
        height: 30px;
        filter: drop-shadow(0 4px 10px rgba(0, 212, 255, 0.65));
        transition: transform 240ms cubic-bezier(0.16, 1, 0.3, 1), opacity 180ms ease;
      }
    `;
    (doc.head || doc.documentElement).appendChild(style);
  }

  function ensureVisualOverlayElements() {
    ensureStyles(document);
    let hud = document.getElementById(HUD_ID);
    if (!hud && (document.body || document.documentElement)) {
      hud = document.createElement('div');
      hud.id = HUD_ID;
      hud.setAttribute('aria-hidden', 'true');
      (document.body || document.documentElement).appendChild(hud);
    }

    let cursor = document.getElementById(CURSOR_ID);
    if (!cursor && (document.body || document.documentElement)) {
      cursor = document.createElement('div');
      cursor.id = CURSOR_ID;
      cursor.setAttribute('aria-hidden', 'true');
      cursor.innerHTML =
        '<svg viewBox="0 0 28 28" width="28" height="28" fill="none">' +
        '<path d="M4 3L23 12.2L14.3 15.1L11.4 23.8L4 3Z" fill="#00D4FF" stroke="#071A26" stroke-width="2" stroke-linejoin="round"/>' +
        '</svg>';
      (document.body || document.documentElement).appendChild(cursor);
    }
    return { hud, cursor };
  }

  function showVisualHud(labelText, targetEl) {
    try {
      const { hud, cursor } = ensureVisualOverlayElements();
      if (hud && labelText) {
        hud.textContent = `NavAI • ${String(labelText).slice(0, 72)}`;
        hud.style.display = 'flex';
      }
      if (cursor && targetEl && typeof targetEl.getBoundingClientRect === 'function') {
        const rect = targetEl.getBoundingClientRect();
        if (rect.width > 0 && rect.height > 0) {
          const cx = Math.min(Math.max(8, Math.round(rect.left + Math.min(rect.width * 0.65, 90))), window.innerWidth - 36);
          const cy = Math.min(Math.max(8, Math.round(rect.top + Math.min(rect.height * 0.5, 24))), window.innerHeight - 36);
          cursor.style.display = 'block';
          cursor.style.transform = `translate3d(${cx}px, ${cy}px, 0) scale(1)`;
        }
      } else if (cursor) {
        cursor.style.display = 'none';
      }
      if (hudTimer) clearTimeout(hudTimer);
      hudTimer = setTimeout(() => {
        if (hud) hud.style.display = 'none';
        if (cursor) cursor.style.display = 'none';
      }, 4500);
    } catch (_) {}
  }

  function getAccessibleDocuments() {
    const docs = [document];
    const frames = document.querySelectorAll('iframe');
    frames.forEach((frame) => {
      try {
        if (frame.contentDocument && frame.contentDocument.body) {
          docs.push(frame.contentDocument);
        }
      } catch (_) {
        // Cross-origin iframe safely skipped
      }
    });
    return docs;
  }

  function isElementVisible(el) {
    if (!el || el.type === 'hidden') return false;
    const win = el.ownerDocument?.defaultView || window;
    const style = win.getComputedStyle(el);
    if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') {
      return false;
    }
    const rect = el.getBoundingClientRect();
    return rect.width > 0 && rect.height > 0;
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
    const parentLabel = el.closest('label');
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

    const td = el.closest('td');
    if (td && td.previousElementSibling) {
      const prevText = td.previousElementSibling.textContent.trim().replace(/\s+/g, ' ');
      if (prevText && prevText.length < 120) return prevText;
    }

    if (el.placeholder && el.placeholder.trim()) return el.placeholder.trim();
    const role = (el.getAttribute('role') || '').toLowerCase();
    if (el.tagName === 'BUTTON' || el.tagName === 'A' || role === 'button' || role === 'link' || role === 'tab' || role === 'menuitem') {
      const txt = (el.textContent || el.value || el.title || '').trim().replace(/\s+/g, ' ');
      if (txt) return txt;
    }
    return (el.name || el.id || el.type || el.tagName).toString();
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
    if (el.tagName.toLowerCase() === 'a' && el.hasAttribute('href') && !/javascript:/i.test(el.getAttribute('href') || '')) {
      return FINAL_ACTION_REGEX.test(label);
    }
    const type = (el.getAttribute('type') || '').toLowerCase();
    const descriptor = `${label} ${el.value || ''} ${el.id || ''} ${el.name || ''} ${el.textContent || ''}`.trim();
    if (FINAL_ACTION_REGEX.test(descriptor)) return true;
    if (type === 'submit' && !SAFE_NEXT_REGEX.test(descriptor)) return true;
    return false;
  }

  function findElementByNavaiId(navaiId) {
    const docs = getAccessibleDocuments();
    let fallback = null;
    for (const doc of docs) {
      const matches = doc.querySelectorAll(`[data-navai-id="${cssEscapeSafe(navaiId)}"]`);
      for (const el of matches) {
        if (isElementVisible(el)) return el;
        if (!fallback) fallback = el;
      }
    }
    return fallback;
  }

  function clearAllHighlights() {
    getAccessibleDocuments().forEach((doc) => {
      doc.querySelectorAll(`.${ACTIVE_CLASS}, .${PAUSE_CLASS}`).forEach((el) => {
        el.classList.remove(ACTIVE_CLASS, PAUSE_CLASS);
      });
    });
    const hud = document.getElementById(HUD_ID);
    if (hud) hud.style.display = 'none';
    const cursor = document.getElementById(CURSOR_ID);
    if (cursor) cursor.style.display = 'none';
    return { ok: true };
  }

  function highlightElement(el, mode, hudLabel) {
    if (!el) return;
    const doc = el.ownerDocument || document;
    ensureStyles(doc);
    clearAllHighlights();
    el.classList.add(mode === 'pause' ? PAUSE_CLASS : ACTIVE_CLASS);
    try {
      el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
    } catch (_) {
      try {
        el.scrollIntoView();
      } catch (__) {}
    }
    if (mode !== 'pause') {
      showVisualHud(hudLabel || extractLabel(el), el);
    } else {
      showVisualHud(`Manual review: ${hudLabel || extractLabel(el)}`, el);
    }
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

  function dispatchHumanEvents(el) {
    el.dispatchEvent(new Event('focus', { bubbles: true }));
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
    try {
      el.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'Enter' }));
    } catch (_) {}
    el.dispatchEvent(new Event('blur', { bubbles: true }));
  }

  function collectValidationErrors() {
    const errors = [];
    const selector =
      '.error, .invalid-feedback, .field-validation-error, .text-danger, [role="alert"], .alert-danger, .alert-warning';
    getAccessibleDocuments().forEach((doc) => {
      doc.querySelectorAll(selector).forEach((el) => {
        if (!isElementVisible(el)) return;
        const txt = (el.textContent || '').trim().replace(/\s+/g, ' ');
        if (txt && txt.length < 220 && !errors.includes(txt)) {
          errors.push(txt);
        }
      });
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

  function getScreenState(options) {
    const includeButtons = options?.includeButtons !== false;
    const maxTextChars = Math.min(Math.max(Number(options?.maxTextChars) || 2000, 300), 4500);
    const docs = getAccessibleDocuments();
    let counter = 0;
    let navLinksIncluded = 0;
    const MAX_NAV_LINKS = 70;
    const fields = [];
    const buttons = [];
    const selector = includeButtons
      ? 'input, select, textarea, [contenteditable="true"], button, a[href], a[role="button"], input[type="button"], input[type="submit"], [role="button"], [role="link"], [role="tab"], [role="menuitem"], [role="combobox"], [role="radio"], [role="checkbox"]'
      : 'input, select, textarea, [contenteditable="true"], [role="combobox"], [role="radio"], [role="checkbox"]';

    docs.forEach((doc) => {
      doc.querySelectorAll('[data-navai-id]').forEach((oldEl) => {
        oldEl.removeAttribute('data-navai-id');
      });
    });

    docs.forEach((doc, frameIndex) => {
      doc.querySelectorAll(selector).forEach((el) => {
        if (!isElementVisible(el)) return;

        const tag = el.tagName.toLowerCase();
        const role = (el.getAttribute('role') || '').toLowerCase();
        const type = (el.getAttribute('type') || role || tag).toLowerCase();
        const isAnchor = tag === 'a' && el.hasAttribute('href') && role !== 'button' && !el.classList.contains('btn');
        const label = extractLabel(el).slice(0, 120);

        if (isAnchor) {
          if (!label || label.length < 2) return;
          if (navLinksIncluded >= MAX_NAV_LINKS) return;
          navLinksIncluded += 1;
        }

        counter += 1;
        const navaiId = `n_${counter}`;
        el.setAttribute('data-navai-id', navaiId);

        const restriction = classifyManualRestriction(el, label);
        const isButtonLike =
          tag === 'button' ||
          tag === 'a' ||
          type === 'button' ||
          type === 'submit' ||
          role === 'button' ||
          role === 'link' ||
          role === 'tab' ||
          role === 'menuitem';

        const entry = {
          navaiId,
          id: navaiId,
          domId: el.id || '',
          name: el.name || '',
          tag,
          type,
          label,
          required: Boolean(el.required || el.getAttribute('aria-required') === 'true'),
          disabled: Boolean(el.disabled),
          manualOnly: restriction.manualOnly,
          ...(restriction.manualReason ? { manualReason: restriction.manualReason } : {}),
          ...(frameIndex > 0 ? { inIframe: true } : {}),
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
        } else if (type === 'checkbox' || type === 'radio') {
          entry.checked = Boolean(el.checked);
          if (el.value) entry.optionValue = el.value;
          fields.push(entry);
        } else {
          if (!restriction.manualOnly && type !== 'password') {
            entry.currentValue = String(el.isContentEditable ? el.textContent || '' : el.value || '').slice(0, 120);
          }
          fields.push(entry);
        }
      });
    });

    const rawText = (document.body?.innerText || '').replace(/\s+/g, ' ').trim();
    const refMatches = rawText.match(/\b(?:BRCCO|RTPS|NSP|SSC|APP|REF|ACK)[-\/A-Z0-9]{4,24}\b/g) || [];
    const combinedAll = fields.concat(buttons);

    return {
      ok: true,
      version: '1.3.0',
      url: window.location.href,
      title: document.title,
      readyState: document.readyState,
      stepHeading: detectStepHeading(),
      fieldsCount: combinedAll.length,
      fields: combinedAll,
      inputFieldsCount: fields.length,
      buttonsCount: buttons.length,
      manualOnlyFields: fields
        .filter((f) => f.manualOnly)
        .map((f) => ({ navaiId: f.navaiId, label: f.label, reason: f.manualReason })),
      validationErrors: collectValidationErrors(),
      referenceNumbers: Array.from(new Set(refMatches)).slice(0, 5),
      textSummary: rawText.slice(0, maxTextChars),
      assistantGuidance: ASSISTANT_GUIDANCE,
    };
  }

  function fillFields(actions) {
    if (!Array.isArray(actions)) {
      return { ok: false, error: 'fields must be an array', results: [] };
    }

    const results = [];
    let pauseRequested = null;

    for (const action of actions) {
      const navaiId = action?.navaiId || action?.id;
      const rawValue = action?.value;
      const el = navaiId ? findElementByNavaiId(navaiId) : null;
      if (!el) {
        results.push({ navaiId, status: 'not_found' });
        continue;
      }

      const label = extractLabel(el);
      const restriction = classifyManualRestriction(el, label);
      if (restriction.manualOnly) {
        highlightElement(el, 'pause', label);
        pauseRequested = {
          reason: restriction.manualReason,
          targetNavaiId: navaiId,
          label,
        };
        results.push({
          navaiId,
          label,
          status: 'skipped_manual_only',
          reason: restriction.manualReason,
        });
        continue;
      }

      const tag = el.tagName.toLowerCase();
      const type = (el.getAttribute('type') || '').toLowerCase();
      if (tag === 'button' || type === 'submit') {
        results.push({ navaiId, label, status: 'skipped_not_fillable' });
        continue;
      }

      highlightElement(el, 'active', `Filling ${label}`);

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
          dispatchHumanEvents(el);
          results.push({ navaiId, label, status: 'filled', selectedLabel: (matched.textContent || '').trim() });
        } else {
          results.push({ navaiId, label, status: 'option_not_found' });
        }
      } else if (type === 'checkbox') {
        const desired = String(rawValue).toLowerCase() === 'true' || rawValue === true || rawValue === '1';
        el.checked = desired;
        dispatchHumanEvents(el);
        results.push({ navaiId, label, status: 'filled', checked: desired });
      } else if (type === 'radio') {
        el.checked = true;
        el.click();
        dispatchHumanEvents(el);
        results.push({ navaiId, label, status: 'filled', checked: true });
      } else {
        const normalized = normalizeDateForInput(el, rawValue);
        setNativeValue(el, normalized);
        dispatchHumanEvents(el);
        results.push({ navaiId, label, status: 'filled' });
      }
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
    getAccessibleDocuments().forEach((doc) => {
      doc.querySelectorAll('select[data-navai-id]').forEach((sel) => {
        const id = sel.getAttribute('data-navai-id');
        const sig = Array.from(sel.options || [])
          .map((o) => `${o.value}|${(o.textContent || '').trim()}`)
          .join(';;');
        map.set(id, { el: sel, sig });
      });
    });
    return map;
  }

  function selectDropdown(navaiId, valueOrLabel, waitMs) {
    return new Promise((resolve) => {
      const el = findElementByNavaiId(navaiId);
      if (!el || el.tagName.toLowerCase() !== 'select') {
        resolve({ ok: false, error: `Dropdown ${navaiId} not found` });
        return;
      }

      const target = String(valueOrLabel || '').trim();
      const targetLower = target.toLowerCase();
      const options = Array.from(el.options || []);

      const matched =
        options.find((o) => o.value === target) ||
        options.find((o) => (o.textContent || '').trim().toLowerCase() === targetLower) ||
        options.find((o) => (o.textContent || '').trim().toLowerCase().includes(targetLower));

      if (!matched) {
        resolve({
          ok: false,
          error: `Option "${target}" not found in dropdown ${navaiId}`,
          availableOptions: options.slice(0, 50).map((o) => (o.textContent || '').trim()),
        });
        return;
      }

      const beforeSelects = snapshotAllSelects();
      highlightElement(el, 'active', `Selecting ${(matched.textContent || '').trim()}`);
      setNativeValue(el, matched.value);
      matched.selected = true;
      dispatchHumanEvents(el);

      const timeoutBudget = Math.min(Math.max(Number(waitMs) || 4500, 300), 5000);
      const observers = [];
      let settled = false;

      const finish = () => {
        if (settled) return;
        settled = true;
        observers.forEach((obs) => obs.disconnect());

        const cascadedDropdowns = [];
        getAccessibleDocuments().forEach((doc) => {
          doc.querySelectorAll('select').forEach((sel) => {
            const id = sel.getAttribute('data-navai-id');
            if (!id || id === navaiId) return;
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
        });

        resolve({
          ok: true,
          navaiId,
          selectedValue: matched.value,
          selectedLabel: (matched.textContent || '').trim(),
          cascadedDropdowns,
        });
      };

      const settleTimer = setTimeout(finish, timeoutBudget);
      let debounceTimer = null;

      getAccessibleDocuments().forEach((doc) => {
        if (!doc.body) return;
        const observer = new MutationObserver((mutations) => {
          const selectChanged = mutations.some(
            (m) =>
              m.target?.nodeName === 'SELECT' ||
              (m.addedNodes &&
                Array.from(m.addedNodes).some((n) => n.nodeName === 'OPTION' || n.nodeName === 'SELECT'))
          );
          if (selectChanged) {
            if (debounceTimer) clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
              clearTimeout(settleTimer);
              finish();
            }, 350);
          }
        });
        observer.observe(doc.body, { childList: true, subtree: true });
        observers.push(observer);
      });
    });
  }

  function clickElement(navaiId) {
    const el = findElementByNavaiId(navaiId);
    if (!el) {
      return { ok: false, error: `Element ${navaiId} not found` };
    }

    const label = extractLabel(el);
    const type = (el.getAttribute('type') || '').toLowerCase();

    if (type === 'file') {
      highlightElement(el, 'pause', label);
      return {
        ok: true,
        clicked: false,
        requiresHumanPause: true,
        pause: {
          reason: 'MANUAL_FILE_UPLOAD',
          targetNavaiId: navaiId,
          label,
          message: 'कृपया अपनी फोटो/दस्तावेज़ मैन्युअल रूप से चुनकर अपलोड करें, फिर Resume AI दबाएँ।',
        },
      };
    }

    if (isFinalSubmitElement(el, label)) {
      highlightElement(el, 'pause', label);
      return {
        ok: true,
        clicked: false,
        requiresHumanPause: true,
        pause: {
          reason: 'FINAL_SUBMIT_CONFIRMATION',
          targetNavaiId: navaiId,
          label,
          message: `सुरक्षा रोक: "${label}" फाइनल सबमिट/पेमेंट बटन को कृपया फॉर्म जांचकर स्वयं क्लिक करें।`,
        },
      };
    }

    highlightElement(el, 'active', `Clicking ${label}`);
    el.click();
    return { ok: true, clicked: true, navaiId, label };
  }

  async function executePageWorkflow(plan) {
    const summary = {
      ok: true,
      fillResult: null,
      dropdownResults: [],
      clickResult: null,
      requiresHumanPause: false,
      pause: null,
    };

    if (Array.isArray(plan?.fill) && plan.fill.length > 0) {
      const fRes = fillFields(plan.fill);
      summary.fillResult = fRes;
      if (fRes.requiresHumanPause) {
        summary.requiresHumanPause = true;
        summary.pause = fRes.pause;
      }
    }

    if (Array.isArray(plan?.dropdowns) && plan.dropdowns.length > 0) {
      for (const dd of plan.dropdowns) {
        const navaiId = dd?.navaiId || dd?.id;
        const val = dd?.valueOrLabel || dd?.value || dd?.option;
        const waitMs = dd?.waitMs || 3500;
        if (!navaiId || !val) continue;
        const dRes = await selectDropdown(navaiId, val, waitMs);
        summary.dropdownResults.push(dRes);
      }
    }

    if (plan?.clickNextId && !summary.requiresHumanPause) {
      const cRes = clickElement(plan.clickNextId);
      summary.clickResult = cRes;
      if (cRes.requiresHumanPause) {
        summary.requiresHumanPause = true;
        summary.pause = cRes.pause;
      }
    }

    return summary;
  }

  function scrollAndRead(direction, navaiIdOrAmount, maybeAmountPx) {
    let navaiId = null;
    let amountPx = Math.round(window.innerHeight * 0.75);

    if (typeof navaiIdOrAmount === 'string' && navaiIdOrAmount.trim()) {
      navaiId = navaiIdOrAmount.trim();
      if (typeof maybeAmountPx === 'number' && maybeAmountPx > 0) amountPx = maybeAmountPx;
    } else if (typeof navaiIdOrAmount === 'number' && navaiIdOrAmount > 0) {
      amountPx = navaiIdOrAmount;
    }

    switch (direction) {
      case 'element':
        if (navaiId) {
          const el = findElementByNavaiId(navaiId);
          if (el) highlightElement(el, 'active', `Reading ${extractLabel(el)}`);
        }
        break;
      case 'down':
        window.scrollBy({ top: amountPx, behavior: 'smooth' });
        showVisualHud('Scrolling down & reading page', null);
        break;
      case 'up':
        window.scrollBy({ top: -amountPx, behavior: 'smooth' });
        showVisualHud('Scrolling up', null);
        break;
      case 'top':
        window.scrollTo({ top: 0, behavior: 'smooth' });
        showVisualHud('Scrolling to top', null);
        break;
      case 'bottom':
        window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
        showVisualHud('Scrolling to bottom', null);
        break;
      default:
        break;
    }

    const rawText = (document.body?.innerText || '').replace(/\s+/g, ' ').trim();
    const refMatches = rawText.match(/\b(?:BRCCO|RTPS|NSP|SSC|APP|REF|ACK)[-\/A-Z0-9]{4,24}\b/g) || [];

    return {
      ok: true,
      url: window.location.href,
      title: document.title,
      stepHeading: detectStepHeading(),
      scrollY: Math.round(window.scrollY),
      textSummary: rawText.slice(0, 2200),
      validationErrors: collectValidationErrors(),
      referenceNumbers: Array.from(new Set(refMatches)).slice(0, 5),
    };
  }

  function highlightForHuman(navaiId, message) {
    if (!navaiId) {
      if (message) showVisualHud(message, null);
      return { ok: true };
    }
    const el = findElementByNavaiId(navaiId);
    if (el) highlightElement(el, 'pause', message || extractLabel(el));
    return { ok: Boolean(el) };
  }

  window.__NAVAI_DOM_BRIDGE__ = {
    version: '1.3.0',
    getScreenState,
    getFormSnapshot: getScreenState,
    fillPageBatch: fillFields,
    fillFields,
    selectDropdown,
    clickElement,
    executePageWorkflow,
    scrollAndRead,
    highlightForHuman,
    clearAllHighlights,
  };
})();
