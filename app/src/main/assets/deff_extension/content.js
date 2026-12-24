/* Content script: detects media exposed by the page; it never bypasses DRM,
 * authentication, paywalls, or access controls. Only top-level documents talk
 * to the native app. */
"use strict";

(() => {
  if (window.top !== window) return;

  let nativePort = null;
  let config = { adBlocking: true, blockedHosts: [], javascriptBlockedHosts: [], textZoom: 100, blockPopups: true, mediaScanning: false };
  let scanDebounceTimer = null;
  const sent = new Set();
  let remainingScanBudget = 250;

  function send(message) {
    try { if (nativePort) nativePort.postMessage(message); } catch (_) { /* closed tab */ }
  }

  function classify(url, hint) {
    const value = String(url || "").toLowerCase().split(/[?#]/)[0];
    if (/\.(m3u8)$/.test(value)) return "hls-playlist";
    if (/\.(mpd)$/.test(value)) return "dash-playlist";
    if (/\.(mp4|m4v|webm|mov|mkv|ogv|3gp|ts|m4s)$/.test(value)) return "video";
    if (/\.(mp3|m4a|aac|wav|oga|ogg|flac|opus)$/.test(value)) return "audio";
    if (/\.(jpe?g|png|gif|webp|avif|bmp|svg)$/.test(value)) return "image";
    return hint || "media-resource";
  }

  function report(url, hint) {
    if (remainingScanBudget <= 0) return;
    if (!url || typeof url !== "string" || sent.has(url)) return;
    if (!/^https?:\/\//i.test(url)) return;
    const kind = classify(url, hint);
    if (kind === "media-resource" && hint !== "video" && hint !== "audio") return;
    sent.add(url);
    remainingScanBudget -= 1;
    if (sent.size > 1500) sent.clear();
    send({ type: "media", url, kind });
  }

  function scan() {
    remainingScanBudget = 250;
    try {
      document.querySelectorAll("video, audio").forEach((element) => {
        if (element.currentSrc) report(element.currentSrc, element.tagName.toLowerCase());
        if (element.src) report(element.src, element.tagName.toLowerCase());
        element.querySelectorAll("source[src]").forEach((source) => report(source.src, element.tagName.toLowerCase()));
      });
      document.querySelectorAll("img[src]").forEach((image) => report(image.currentSrc || image.src, "image"));
      document.querySelectorAll("source[src]").forEach((source) => report(source.src, "media-resource"));
      document.querySelectorAll("a[href]").forEach((link) => {
        const url = link.href;
        if (/\.(m3u8|mpd|mp4|m4v|webm|mov|mkv|ogv|3gp|ts|m4s|mp3|m4a|aac|wav|oga|ogg|flac|opus)(?:$|[?#])/i.test(url)) {
          report(url, "media-resource");
        }
      });
      performance.getEntriesByType("resource").forEach((entry) => {
        if (/\.(m3u8|mpd|mp4|m4v|webm|mov|mkv|ogv|3gp|ts|m4s|mp3|m4a|aac|wav|oga|ogg|flac|opus)(?:$|[?#])/i.test(entry.name)) {
          report(entry.name, "media-resource");
        }
      });
    } catch (_) { /* cross-origin or detached element */ }
  }

  function applyZoom(value) {
    const zoom = Math.max(70, Math.min(150, Number(value) || 100));
    document.documentElement.style.zoom = `${zoom}%`;
  }

  function makeReaderText() {
    const candidates = Array.from(document.querySelectorAll("article, main, [role='main']"));
    let source = candidates.sort((a, b) => (b.innerText || "").length - (a.innerText || "").length)[0] || document.body;
    if (!source) return "";
    const clone = source.cloneNode(true);
    clone.querySelectorAll("script, style, nav, header, footer, aside, form, button, input, iframe, noscript, svg").forEach((node) => node.remove());
    const text = (clone.innerText || clone.textContent || "").replace(/[\t\u00a0 ]+/g, " ").replace(/\n[ \t]+/g, "\n").replace(/\n{3,}/g, "\n\n").trim();
    return text.slice(0, 60000);
  }

  browser.runtime.onMessage.addListener((message) => {
    if (message && message.type === "deff-blocked") {
      send({ type: "blocked", url: String(message.url || "") });
    }
  });

  function connect() {
    try {
      nativePort = browser.runtime.connectNative("deff.browsera");
      nativePort.onMessage.addListener((message) => {
        if (!message || typeof message !== "object") return;
        if (message.type === "configure") {
          config = { ...config, ...message };
          browser.runtime.sendMessage({
            type: "deff-configure",
            adBlocking: config.adBlocking,
            blockedHosts: config.blockedHosts || []
          }).catch(() => {});
          applyZoom(config.textZoom);
          if (config.mediaScanning) scheduleScan(250);
        } else if (message.type === "scan") {
          scan();
        } else if (message.type === "reader") {
          send({ type: "reader_result", title: document.title || location.hostname, text: makeReaderText() });
        } else if (message.type === "zoom") {
          applyZoom(message.value);
        }
      });
      nativePort.onDisconnect.addListener(() => {
        nativePort = null;
        if (scanDebounceTimer !== null) window.clearTimeout(scanDebounceTimer);
        scanDebounceTimer = null;
      });
    } catch (_) {
      nativePort = null;
    }
  }

  function scheduleScan(delay = 900) {
    if (scanDebounceTimer !== null) window.clearTimeout(scanDebounceTimer);
    scanDebounceTimer = window.setTimeout(() => {
      scanDebounceTimer = null;
      if (document.visibilityState === "visible") scan();
    }, delay);
  }

  connect();
  // One initial scan, then debounced DOM changes. No permanent polling loop.
  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", () => scheduleScan(300), { once: true });
  } else if (config.mediaScanning) {
    scheduleScan(300);
  }
  const observer = new MutationObserver(() => {
    if (config.mediaScanning) scheduleScan(1200);
  });
  try { observer.observe(document.documentElement, { childList: true, subtree: true, attributes: true, attributeFilter: ["src", "href"] }); } catch (_) { /* document not ready */ }
})();
