package com.deff.browsera.engines.media

import java.util.WeakHashMap

/**
 * Controls when a browser tab may trigger an automatic media scan.
 *
 * Manual scans are intentionally not throttled. Automatic scans are limited
 * to one per URL per tab, avoiding repeated DOM/resource scans on slow phones.
 */
class MediaCaptureCoordinator {
    private val lastScannedUrlByTab = WeakHashMap<Any, String>()

    @Synchronized
    fun shouldAutoScan(tab: Any, url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (!url.startsWith("https://", true) && !url.startsWith("http://", true)) return false
        if (lastScannedUrlByTab[tab] == url) return false
        lastScannedUrlByTab[tab] = url
        return true
    }

    @Synchronized
    fun forget(tab: Any) {
        lastScannedUrlByTab.remove(tab)
    }

    @Synchronized
    fun clear() {
        lastScannedUrlByTab.clear()
    }
}
