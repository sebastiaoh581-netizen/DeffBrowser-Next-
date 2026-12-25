package com.deff.browsera.engines.adblock

import java.net.URI
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/**
 * Small, allocation-conscious subset of Adblock Plus network filter syntax.
 * Supports domain anchors, wildcards, separators, exceptions, resource types,
 * third-party and domain= options. Cosmetic filters and scriptlets are ignored.
 * Unsupported options cause a rule to be skipped rather than over-blocking.
 */
class AdblockFilterEngine(initialRules: Collection<String> = emptyList()) {
    enum class ResourceType { DOCUMENT, SCRIPT, IMAGE, STYLESHEET, MEDIA, FONT, XMLHTTPREQUEST, OTHER }

    private data class CompiledRule(
        val regex: Regex,
        val exception: Boolean,
        val includedTypes: Set<ResourceType>,
        val excludedTypes: Set<ResourceType>,
        val thirdParty: Boolean?,
        val includedDomains: Set<String>,
        val excludedDomains: Set<String>,
        val matchCase: Boolean
    )

    private val compiled = AtomicReference<List<CompiledRule>>(emptyList())

    companion object {
        fun resourceTypeFromHeaders(headers: Map<String, String>, isMainFrame: Boolean): ResourceType {
            if (isMainFrame) return ResourceType.DOCUMENT
            fun header(name: String) = headers.entries.firstOrNull { it.key.equals(name, true) }?.value.orEmpty().lowercase(Locale.ROOT)
            return when (header("sec-fetch-dest")) {
                "script" -> ResourceType.SCRIPT
                "image" -> ResourceType.IMAGE
                "style" -> ResourceType.STYLESHEET
                "audio", "video", "track", "object", "embed" -> ResourceType.MEDIA
                "font" -> ResourceType.FONT
                "document", "iframe" -> ResourceType.DOCUMENT
                else -> {
                    val accept = header("accept")
                    when {
                        accept.contains("text/css") -> ResourceType.STYLESHEET
                        accept.contains("image/") -> ResourceType.IMAGE
                        accept.contains("javascript") || accept.contains("ecmascript") -> ResourceType.SCRIPT
                        accept.contains("audio/") || accept.contains("video/") -> ResourceType.MEDIA
                        header("x-requested-with").isNotBlank() || accept.contains("application/json") -> ResourceType.XMLHTTPREQUEST
                        else -> ResourceType.OTHER
                    }
                }
            }
        }
    }

    init { replaceRules(initialRules) }

    fun replaceRules(lines: Collection<String>) {
        compiled.set(lines.asSequence().mapNotNull(::compileRule).toList())
    }

    fun shouldBlock(
        rawUrl: String,
        documentUrl: String?,
        resourceType: ResourceType = ResourceType.OTHER
    ): Boolean {
        val request = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        val scheme = request.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return false
        val requestHost = request.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        val documentHost = runCatching { URI(documentUrl.orEmpty()).host?.lowercase(Locale.ROOT)?.trimEnd('.') }.getOrNull()
        val thirdParty = documentHost != null && !sameSiteApproximation(requestHost, documentHost)
        val candidate = if (compiled.get().any { it.matchCase }) rawUrl else rawUrl.lowercase(Locale.ROOT)

        var blocked = false
        for (rule in compiled.get()) {
            if (rule.includedTypes.isNotEmpty() && resourceType !in rule.includedTypes) continue
            if (resourceType in rule.excludedTypes) continue
            if (rule.thirdParty != null && rule.thirdParty != thirdParty) continue
            if (rule.includedDomains.isNotEmpty() && rule.includedDomains.none { domainMatches(documentHost, it) }) continue
            if (rule.excludedDomains.any { domainMatches(documentHost, it) }) continue
            val value = if (rule.matchCase) rawUrl else candidate
            if (!rule.regex.containsMatchIn(value)) continue
            if (rule.exception) return false
            blocked = true
        }
        return blocked
    }

    private fun compileRule(raw: String): CompiledRule? {
        var line = raw.trim()
        if (line.isEmpty() || line.startsWith('!') || line.startsWith('[') || line.startsWith('#')) return null
        val exception = line.startsWith("@@")
        if (exception) line = line.drop(2)
        if (line.startsWith('/') && line.endsWith('/') && line.length > 2) {
            val expression = runCatching { Regex(line.substring(1, line.length - 1)) }.getOrNull() ?: return null
            return CompiledRule(expression, exception, emptySet(), emptySet(), null, emptySet(), emptySet(), true)
        }
        val split = line.split('$', limit = 2)
        val pattern = split[0]
        if (pattern.isBlank()) return null
        var matchCase = false
        var thirdParty: Boolean? = null
        val includedTypes = linkedSetOf<ResourceType>()
        val excludedTypes = linkedSetOf<ResourceType>()
        val includedDomains = linkedSetOf<String>()
        val excludedDomains = linkedSetOf<String>()
        if (split.size > 1) {
            val options = split[1].split(',')
            for (optionRaw in options) {
                val option = optionRaw.trim()
                val negated = option.startsWith('~')
                val name = if (negated) option.drop(1) else option
                val type = when (name) {
                    "document", "subdocument" -> ResourceType.DOCUMENT
                    "script" -> ResourceType.SCRIPT
                    "image" -> ResourceType.IMAGE
                    "stylesheet" -> ResourceType.STYLESHEET
                    "media", "object", "object-subrequest" -> ResourceType.MEDIA
                    "font" -> ResourceType.FONT
                    "xmlhttprequest", "websocket", "ping" -> ResourceType.XMLHTTPREQUEST
                    else -> null
                }
                if (type != null) {
                    if (negated) excludedTypes.add(type) else includedTypes.add(type)
                    continue
                }
                when {
                    name == "third-party" -> thirdParty = !negated
                    name == "match-case" -> matchCase = true
                    name.startsWith("domain=") -> {
                        name.removePrefix("domain=").split('|').forEach { domain ->
                            val value = domain.trim().lowercase(Locale.ROOT).removePrefix("~").trim('.')
                            if (value.isNotBlank()) {
                                if (domain.trim().startsWith('~')) excludedDomains.add(value) else includedDomains.add(value)
                            }
                        }
                    }
                    name in setOf("important", "badfilter") -> return null
                    else -> return null // avoid interpreting unknown options incorrectly
                }
            }
        }
        val regexText = buildString {
            var index = 0
            if (pattern.startsWith("||")) {
                append("^(?:https?:)?//(?:[^/]+\\.)?")
                index = 2
            } else if (pattern.startsWith('|')) {
                append('^'); index = 1
            }
            val patternEnd = if (pattern.endsWith('|')) pattern.length - 1 else pattern.length
            while (index < patternEnd) {
                when (val ch = pattern[index]) {
                    '*' -> append(".*")
                    '^' -> append("(?:[^A-Za-z0-9_.%\\-]|$)")
                    else -> append(Regex.escape(ch.toString()))
                }
                index++
            }
            if (pattern.endsWith('|')) append('$')
        }
        val regex = runCatching { Regex(regexText, if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)) }.getOrNull() ?: return null
        return CompiledRule(regex, exception, includedTypes, excludedTypes, thirdParty, includedDomains, excludedDomains, matchCase)
    }

    private fun domainMatches(host: String?, domain: String): Boolean =
        host != null && (host == domain || host.endsWith(".$domain"))

    private fun sameSiteApproximation(a: String, b: String): Boolean =
        a == b || a.endsWith(".$b") || b.endsWith(".$a")
}
