// Adapted from MySpotify/internal/spotify/capture.js for Android WebView.
// Captures accessToken + clientToken from open.spotify.com and bridges
// playback state & controls to the native Kotlin AndroidBridge.
(() => {
  if (window.__myspotify_injected) return;
  window.__myspotify_injected = true;

  const v = (window.__vinyl = {});
  const wanted = /\/api\/token|clienttoken/;

  const notifyToken = () => {
    if (window.AndroidBridge && (v.token?.accessToken || v.bearer)) {
      const accessToken = (v.token && v.token.accessToken) || v.bearer || '';
      const clientToken = v.clientToken || '';
      const isAnonymous = Boolean(v.token && v.token.isAnonymous);
      try {
        window.AndroidBridge.onTokenCaptured(accessToken, clientToken, isAnonymous);
      } catch (e) {}
    }
  };

  const header = (h, name) => {
    if (!h) return null;
    if (h instanceof Headers) return h.get(name);
    if (Array.isArray(h)) {
      const e = h.find((p) => String(p[0]).toLowerCase() === name);
      return e ? e[1] : null;
    }
    for (const k in h) if (k.toLowerCase() === name) return h[k];
    return null;
  };

  const noteHeader = (name, value) => {
    if (!value) return;
    if (name === 'client-token') {
      v.clientToken = value;
      notifyToken();
    }
    if (name === 'authorization' && /^Bearer /i.test(value)) {
      v.bearer = value.slice(7);
      notifyToken();
    }
  };

  const keep = (url, text) => {
    try {
      const j = JSON.parse(text);
      if (/\/api\/token/.test(url) && j.accessToken) {
        v.token = j;
        notifyToken();
      }
      if (/clienttoken/.test(url) && j.granted_token) {
        v.clientToken = j.granted_token.token;
        notifyToken();
      }
    } catch (e) {}
  };

  const fetch0 = window.fetch;
  window.fetch = function (input, init) {
    try {
      for (const h of [init && init.headers, input instanceof Request ? input.headers : null]) {
        noteHeader('client-token', header(h, 'client-token'));
        noteHeader('authorization', header(h, 'authorization'));
      }
    } catch (e) {}
    const url = typeof input === 'string' ? input : (input && input.url) || String(input);
    const p = fetch0.apply(this, arguments);
    if (wanted.test(url)) {
      p.then((r) => r.clone().text()).then((t) => keep(url, t)).catch(() => {});
    }
    return p;
  };

  const open0 = XMLHttpRequest.prototype.open;
  const set0 = XMLHttpRequest.prototype.setRequestHeader;
  XMLHttpRequest.prototype.open = function (method, url) {
    const u = String(url);
    if (wanted.test(u)) {
      this.addEventListener('load', () => {
        try { keep(u, this.responseText); } catch (e) {}
      });
    }
    return open0.apply(this, arguments);
  };
  XMLHttpRequest.prototype.setRequestHeader = function (k, value) {
    noteHeader(String(k).toLowerCase(), value);
    return set0.apply(this, arguments);
  };

  // Poll DOM playback state every 500ms so native Now Playing, Synced Lyrics,
  // and Android MediaSession notification stay perfectly in sync.
  const parseTimeMs = (str) => {
    if (!str) return 0;
    const parts = str.trim().split(':').map(Number);
    if (parts.some(isNaN)) return 0;
    if (parts.length === 2) return (parts[0] * 60 + parts[1]) * 1000;
    if (parts.length === 3) return (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000;
    return 0;
  };

  setInterval(() => {
    if (!window.AndroidBridge) return;
    try {
      const titleEl = document.querySelector('[data-testid="context-item-link"]');
      const artistEls = document.querySelectorAll('[data-testid="context-item-info-artist"]');
      const coverEl = document.querySelector('[data-testid="cover-art-image"]');
      const playPauseBtn = document.querySelector('[data-testid="control-button-playpause"]');
      const posEl = document.querySelector('[data-testid="playback-position"]');
      const durEl = document.querySelector('[data-testid="playback-duration"]');

      const title = titleEl ? titleEl.textContent.trim() : '';
      const artist = Array.from(artistEls).map((el) => el.textContent.trim()).join(', ');
      const coverUrl = coverEl ? (coverEl.getAttribute('src') || '') : '';
      const ariaLabel = playPauseBtn ? (playPauseBtn.getAttribute('aria-label') || '') : '';
      const isPlaying = /pause|pausar/i.test(ariaLabel);
      const positionMs = parseTimeMs(posEl ? posEl.textContent : '');
      const durationMs = parseTimeMs(durEl ? durEl.textContent : '');

      if (title) {
        window.AndroidBridge.onPlaybackState(
          title,
          artist,
          coverUrl,
          isPlaying,
          positionMs,
          durationMs
        );
      }
    } catch (e) {}
  }, 500);

  // Native control helpers invoked from Kotlin
  window.__myspotify_controls = {
    togglePlayPause: () => {
      const btn = document.querySelector('[data-testid="control-button-playpause"]');
      if (btn) btn.click();
    },
    next: () => {
      const btn = document.querySelector('[data-testid="control-button-skip-forward"]');
      if (btn) btn.click();
    },
    previous: () => {
      const btn = document.querySelector('[data-testid="control-button-skip-back"]');
      if (btn) btn.click();
    }
  };
})();
