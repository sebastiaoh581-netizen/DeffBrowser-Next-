package com.deff.browsera.engines.adblock

import java.net.URI
import java.util.Locale

object HostBlocker {
    fun matches(rawUrl: String, defaultHosts: Collection<String>, customHosts: Collection<String>): Boolean {
        val host = try { URI(rawUrl).host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false }
        catch (_: Exception) { return false }
        return defaultHosts.any { matchesHost(host, it) } || customHosts.any { matchesHost(host, it) }
    }

    fun normalizeHost(rawHost: String): String = rawHost.trim().lowercase(Locale.ROOT)
        .removePrefix("https://").removePrefix("http://").substringBefore('/').substringBefore(':')
        .removePrefix("www.").trimEnd('.')

    private fun matchesHost(host: String, blocked: String): Boolean {
        // Accept plain domains and common host-only filter forms: *.example.com,
        // .example.com and ||example.com^. Path/query rules are intentionally not parsed here.
        val normalized = blocked.trim().lowercase(Locale.ROOT)
            .removePrefix("||").removePrefix("*.").removePrefix(".")
            .removeSuffix("^").trimEnd('.')
        if (normalized.isEmpty() || normalized.contains('/') || normalized.contains('*')) return false
        return host == normalized || host.endsWith(".$normalized")
    }
}
