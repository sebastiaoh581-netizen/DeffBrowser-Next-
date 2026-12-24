package com.deff.browsera.engines.security

import java.net.URI

object NavigationSecurityPolicy {
    private val webSchemes = setOf("http", "https")

    fun isAllowedWebUrl(rawUrl: String): Boolean = try {
        val uri = URI(rawUrl)
        uri.scheme?.lowercase() in webSchemes && !uri.host.isNullOrBlank()
    } catch (_: Exception) { false }

    fun requiresRedirectConfirmation(
        sourceUrl: String?, destinationUrl: String, isRedirect: Boolean,
        hasUserGesture: Boolean, isDirectNavigation: Boolean
    ): Boolean {
        if (!isRedirect && (hasUserGesture || isDirectNavigation)) return false
        val from = host(sourceUrl)
        val to = host(destinationUrl)
        return from != null && to != null && !from.equals(to, ignoreCase = true)
    }

    fun host(rawUrl: String?): String? = try {
        rawUrl?.let { URI(it).host?.lowercase() }
    } catch (_: Exception) { null }
}
