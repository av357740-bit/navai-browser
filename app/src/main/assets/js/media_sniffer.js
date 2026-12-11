(function () {
  if (window.__NAVAI_MEDIA_SNIFFER__) return;

  function scanDomMedia() {
    const found = [];
    const seen = new Set();

    const addUrl = (rawUrl, kind, qualityHint) => {
      if (!rawUrl || typeof rawUrl !== 'string') return;
      const trimmed = rawUrl.trim();
      if (!trimmed || trimmed.startsWith('blob:') || trimmed.startsWith('data:')) return;
      let absUrl = trimmed;
      try {
        absUrl = new URL(trimmed, window.location.href).href;
      } catch (_) {
        return;
      }
      if (seen.has(absUrl)) return;
      seen.add(absUrl);
      found.push({
        url: absUrl,
        kind: kind || 'video',
        qualityHint: qualityHint || '',
        pageTitle: document.title || '',
      });
    };

    document.querySelectorAll('video').forEach((video) => {
      const q = video.videoHeight ? `${video.videoHeight}p` : '';
      if (video.currentSrc) addUrl(video.currentSrc, 'video', q);
      if (video.src) addUrl(video.src, 'video', q);
      video.querySelectorAll('source').forEach((src) => {
        if (src.src) addUrl(src.src, src.type || 'video', q);
      });
    });

    document.querySelectorAll('audio').forEach((audio) => {
      if (audio.currentSrc) addUrl(audio.currentSrc, 'audio', 'Audio');
      if (audio.src) addUrl(audio.src, 'audio', 'Audio');
      audio.querySelectorAll('source').forEach((src) => {
        if (src.src) addUrl(src.src, src.type || 'audio', 'Audio');
      });
    });

    return {
      ok: true,
      hasPlayingVideo: Array.from(document.querySelectorAll('video')).some(
        (v) => !v.paused && !v.ended && v.readyState >= 2
      ),
      media: found,
    };
  }

  window.__NAVAI_MEDIA_SNIFFER__ = {
    version: '0.3.0',
    scanDomMedia,
  };
})();
