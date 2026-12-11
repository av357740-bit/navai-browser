/**
 * NavAI Built-in Plugin #4: Smooth Auto-Scroll for long articles & portals.
 * Uses requestAnimationFrame; automatically stops on bottom reach or manual Stop tap.
 */
(function () {
  if (window.__NAVAI_AUTOSCROLL__) return;

  var rafId = null;
  var speedPxPerSec = 55;
  var lastTs = 0;
  var active = false;
  var pillEl = null;

  function ensurePill() {
    if (pillEl) return pillEl;
    var el = document.createElement('button');
    el.id = 'navai-autoscroll-stop-pill';
    el.textContent = 'Auto-Scroll • Tap to Stop';
    el.setAttribute('style', [
      'position:fixed', 'right:14px', 'bottom:86px', 'z-index:2147483644',
      'background:#0F172A', 'color:#FFFFFF', 'border:1px solid rgba(255,255,255,0.2)',
      'border-radius:999px', 'padding:8px 14px', 'font:600 12px system-ui, sans-serif',
      'box-shadow:0 6px 20px rgba(0,0,0,0.28)', 'cursor:pointer'
    ].join(';'));
    el.onclick = function () { stop(); };
    document.body.appendChild(el);
    pillEl = el;
    return el;
  }

  function removePill() {
    if (pillEl) {
      pillEl.remove();
      pillEl = null;
    }
  }

  function step(ts) {
    if (!active) return;
    if (!lastTs) lastTs = ts;
    var dt = Math.min(100, ts - lastTs) / 1000;
    lastTs = ts;

    var maxScroll = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
    if (window.scrollY >= maxScroll - 2) {
      stop();
      return;
    }
    window.scrollBy(0, speedPxPerSec * dt);
    rafId = window.requestAnimationFrame(step);
  }

  function start(speed) {
    if (typeof speed === 'number' && speed >= 15 && speed <= 260) {
      speedPxPerSec = speed;
    }
    active = true;
    lastTs = 0;
    ensurePill();
    if (rafId) window.cancelAnimationFrame(rafId);
    rafId = window.requestAnimationFrame(step);
    return { active: true, speed: speedPxPerSec };
  }

  function stop() {
    active = false;
    if (rafId) {
      window.cancelAnimationFrame(rafId);
      rafId = null;
    }
    removePill();
    return { active: false, speed: speedPxPerSec };
  }

  function setSpeed(speed) {
    speedPxPerSec = Math.max(15, Math.min(260, Number(speed) || 55));
    return { active: active, speed: speedPxPerSec };
  }

  window.__NAVAI_AUTOSCROLL__ = {
    start: start,
    stop: stop,
    setSpeed: setSpeed,
    getStatus: function () { return { active: active, speed: speedPxPerSec }; }
  };
})();
