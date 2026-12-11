(function () {
  if (window.__NAVAI_DOM_BRIDGE__) return;

  const STYLE_ID = 'navai-bridge-styles';
  const ACTIVE_CLASS = 'navai-active-highlight';
  const PAUSE_CLASS = 'navai-human-pause-highlight';

  const FINAL_ACTION_REGEX =
    /(submit|pay\b|pay now|payment|proceed to pay|final|lock|confirm|verify\s*otp|delete|भुगतान|सबमिट|अंतिम|लॉक)/i;
  const OTP_OR_PIN_REGEX = /(otp|one[-_ ]?time|mpin|tpin|(?:^|[^a-z])pin(?:$|[^a-z])|cvv|cvc|card.?num|upi.?id|vpa)/i;
  const CAPTCHA_REGEX = /(captcha|security\s*code|verification\s*code|word\s*verification|कैप्चा)/i;

  function ensureStyles(doc) {
    if (!doc || doc.getElementById(STYLE_ID)) return;
    const style = doc.createElement('style');
    style.id = STYLE_ID;
    style.textContent = `
      .${ACTIVE_CLASS} {
        outline: 3px solid #00D4FF !important;
        outline-offset: 2px !important;
        box-shadow: 0 0 0 4px rgba(0, 212, 255, 0.25) !important;
        transition: outline 150ms ease, box-shadow 150ms ease !important;
      }
      @keyframes navaiPulseGreen {
        0%, 100% { box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.35); }
        50% { box-shadow: 0 0 0 8px rgba(16, 185, 129, 0.65); }
      }
      .${PAUSE_CLASS} {
        outline: 3px solid #10B981 !important;
        outline-offset: 2px !important;
        animation: navaiPulseGreen 1.2s ease-in-out infinite !important;
      }
    `;
    (doc.head || doc.documentElement).appendChild(style);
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

  function extractLabel(el) {
    const doc = el.ownerDocument || document;
    if (el.id) {
      try {
        const linked = doc.querySelector(`label[for="${CSS.escape(el.id)}"]`);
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

    // Preceding table cell (common in Indian NIC / RTPS / e-District portals)
    const td = el.closest('td');
    if (td && td.previousElementSibling) {
      const prevText = td.previousElementSibling.textContent.trim().replace(/\s+/g, ' ');
      if (prevText && prevText.length < 120) return prevText;
    }

    if (el.placeholder && el.placeholder.trim()) return el.placeholder.trim();
    if (el.tagName === 'BUTTON' || el.getAttribute('role') === 'button') {
      const txt = (el.textContent || el.value || '').trim().replace(/\s+/g, ' ');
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

  function findElementByNavaiId(navaiId) {
    const docs = getAccessibleDocuments();
    for (const doc of docs) {
      const el = doc.querySelector(`[data-navai-id="${CSS.escape(navaiId)}"]`);
      if (el) return el;
    }
    return null;
  }

  function clearAllHighlights() {
    getAccessibleDocuments().forEach((doc) => {
      doc.querySelectorAll(`.${ACTIVE_CLASS}, .${PAUSE_CLASS}`).forEach((el) => {
        el.classList.remove(ACTIVE_CLASS, PAUSE_CLASS);
      });
    });
    return { ok: true };
  }

  function highlightElement(el, mode) {
    if (!el) return;
    const doc = el.ownerDocument || document;
    ensureStyles(doc);
    clearAllHighlights();
    el.classList.add(mode === 'pause' ? PAUSE_CLASS : ACTIVE_CLASS);
    try {
      el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
    } catch (_) {
      el.scrollIntoView();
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
    el.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'Enter' }));
    el.dispatchEvent(new Event('blur', { bubbles: true }));
  }

  function collectValidationErrors() {
    const errors = [];
    const selector =
      '.error, .invalid-feedback, .field-validation-error, .text-danger, [role="alert"], .alert-danger';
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

  function getFormSnapshot(options) {
    const includeButtons = options?.includeButtons !== false;
    const docs = getAccessibleDocuments();
    let counter = 0;
    const fields = [];
    const selector = includeButtons
      ? 'input, select, textarea, button, a[role="button"], [role="combobox"], [role="radio"], [role="checkbox"]'
      : 'input, select, textarea, [role="combobox"], [role="radio"], [role="checkbox"]';

    docs.forEach((doc, frameIndex) => {
      doc.querySelectorAll(selector).forEach((el) => {
        if (!isElementVisible(el)) return;
        counter += 1;
        const navaiId = `n_${counter}`;
        el.setAttribute('data-navai-id', navaiId);

        const tag = el.tagName.toLowerCase();
        const type = (el.getAttribute('type') || el.getAttribute('role') || tag).toLowerCase();
        const label = extractLabel(el).slice(0, 120);
        const restriction = classifyManualRestriction(el, label);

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

        if (tag === 'select') {
          entry.options = Array.from(el.options || [])
            .slice(0, 120)
            .map((opt) => ({
              value: opt.value,
              label: (opt.textContent || '').trim(),
              selected: opt.selected,
            }));
        } else if (type === 'checkbox' || type === 'radio') {
          entry.checked = Boolean(el.checked);
          if (el.value) entry.optionValue = el.value;
        } else if (!restriction.manualOnly && type !== 'password' && tag !== 'button' && tag !== 'a') {
          entry.currentValue = String(el.value || '').slice(0, 120);
        }

        fields.push(entry);
      });
    });

    return {
      ok: true,
      url: window.location.href,
      title: document.title,
      fieldsCount: fields.length,
      fields,
      validationErrors: collectValidationErrors(),
    };
  }

  function fillFields(actions) {
    if (!Array.isArray(actions)) {
      return { ok: false, error: 'actions must be an array', results: [] };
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
        highlightElement(el, 'pause');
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

      highlightElement(el, 'active');

      if (type === 'checkbox') {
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

      let matched =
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
      highlightElement(el, 'active');
      setNativeValue(el, matched.value);
      matched.selected = true;
      dispatchHumanEvents(el);

      const timeoutBudget = Math.min(Math.max(Number(waitMs) || 4000, 300), 4000);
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
                Array.from(m.addedNodes).some(
                  (n) => n.nodeName === 'OPTION' || n.nodeName === 'SELECT'
                ))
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
    const descriptor = `${label} ${el.value || ''} ${el.id || ''} ${el.name || ''}`;

    if (type === 'file') {
      highlightElement(el, 'pause');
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

    if (type === 'submit' || FINAL_ACTION_REGEX.test(descriptor)) {
      highlightElement(el, 'pause');
      return {
        ok: true,
        clicked: false,
        requiresHumanPause: true,
        pause: {
          reason: 'PAYMENT_OR_SUBMIT',
          targetNavaiId: navaiId,
          label,
          message: `सुरक्षा रोक: "${label}" बटन को कृपया फॉर्म जांचकर स्वयं क्लिक करें।`,
        },
      };
    }

    highlightElement(el, 'active');
    el.click();
    return { ok: true, clicked: true, navaiId, label };
  }

  function scrollAndRead(direction) {
    const step = Math.round(window.innerHeight * 0.75);
    switch (direction) {
      case 'down':
        window.scrollBy({ top: step, behavior: 'smooth' });
        break;
      case 'up':
        window.scrollBy({ top: -step, behavior: 'smooth' });
        break;
      case 'top':
        window.scrollTo({ top: 0, behavior: 'smooth' });
        break;
      case 'bottom':
        window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' });
        break;
      default:
        break;
    }

    const rawText = (document.body?.innerText || '').replace(/\s+/g, ' ').trim();
    const refMatches = rawText.match(/\b(?:BRCCO|RTPS|NSP|SSC|APP|REF)[-\/A-Z0-9]{4,24}\b/g) || [];

    return {
      ok: true,
      url: window.location.href,
      title: document.title,
      scrollY: Math.round(window.scrollY),
      textSummary: rawText.slice(0, 1800),
      validationErrors: collectValidationErrors(),
      referenceNumbers: Array.from(new Set(refMatches)).slice(0, 5),
    };
  }

  function highlightForHuman(navaiId) {
    if (!navaiId) return { ok: true };
    const el = findElementByNavaiId(navaiId);
    if (el) highlightElement(el, 'pause');
    return { ok: Boolean(el) };
  }

  window.__NAVAI_DOM_BRIDGE__ = {
    version: '1.0.0',
    getFormSnapshot,
    fillFields,
    selectDropdown,
    clickElement,
    scrollAndRead,
    highlightForHuman,
    clearAllHighlights,
  };
})();
