/* Built-in GeckoView WebExtension. No remote scripts or remote filter lists. */
"use strict";

const DEFAULT_BLOCKED_HOSTS = [
  "doubleclick.net", "googlesyndication.com", "googleadservices.com",
  "adservice.google.com", "adnxs.com", "adsrvr.org", "rubiconproject.com",
  "pubmatic.com", "openx.net", "criteo.com", "taboola.com", "outbrain.com",
  "popads.net", "popcash.net", "propellerads.com", "exoclick.com",
  "adsterra.com", "amazon-adsystem.com", "advertising.com", "casalemedia.com",
  "bidswitch.net", "smartadserver.com", "sharethrough.com", "media.net",
  "yieldmo.com", "google-analytics.com", "analytics.google.com", "hotjar.com",
  "clarity.ms", "mixpanel.com", "amplitude.com"
];

let protectionEnabled = true;
let blockedHosts = new Set(DEFAULT_BLOCKED_HOSTS);

function normalizeHost(value) {
  return String(value || "").trim().toLowerCase().replace(/^\.+|\.+$/g, "");
}
function matchesBlockedHost(hostname) {
  const host = normalizeHost(hostname);
  if (!host) return false;
  for (const blocked of blockedHosts) {
    if (host === blocked || host.endsWith("." + blocked)) return true;
  }
  return false;
}

browser.runtime.onMessage.addListener((message) => {
  if (!message || message.type !== "deff-configure") return;
  protectionEnabled = message.adBlocking !== false;
  const next = new Set(DEFAULT_BLOCKED_HOSTS);
  for (const item of Array.isArray(message.blockedHosts) ? message.blockedHosts : []) {
    const host = normalizeHost(item);
    if (host && host.includes(".") && !host.includes("/")) next.add(host);
  }
  blockedHosts = next;
});

browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    if (!protectionEnabled) return {};
    let hostname = "";
    try { hostname = new URL(details.url).hostname; } catch (_) { return {}; }
    if (matchesBlockedHost(hostname)) {
      // Notify the active page bridge so the browser can keep a real block counter.
      browser.runtime.sendMessage({ type: "deff-blocked", url: details.url }).catch(() => {});
      return { cancel: true };
    }
    return {};
  },
  { urls: ["<all_urls>"] },
  ["blocking"]
);
