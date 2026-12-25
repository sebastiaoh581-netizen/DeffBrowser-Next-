package com.deff.browsera.engines.media

import java.net.URI
import java.util.Locale

enum class MediaCaptureEngine {
    DIRECT_TRANSFER,
    HLS_VOD,
    DASH_MANIFEST,
    IMAGE_RESOURCE,
    UNSUPPORTED
}

/**
 * Selects the appropriate capture pipeline without attempting to bypass
 * authentication, DRM, paywalls, or site access controls.
 */
object MediaCaptureEngineRouter {
    fun route(url: String, kind: String = ""): MediaCaptureEngine {
        val uri = runCatching { URI(url) }.getOrNull() ?: return MediaCaptureEngine.UNSUPPORTED
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return MediaCaptureEngine.UNSUPPORTED

        val path = uri.path.orEmpty().lowercase(Locale.ROOT)
        val normalizedKind = kind.substringBefore(';').trim().lowercase(Locale.ROOT)
        return when {
            path.endsWith(".m3u8") || normalizedKind == "hls-playlist" || normalizedKind.contains("mpegurl") -> MediaCaptureEngine.HLS_VOD
            path.endsWith(".mpd") || normalizedKind == "dash-playlist" || normalizedKind.contains("dash+xml") -> MediaCaptureEngine.DASH_MANIFEST
            normalizedKind.startsWith("image/") || normalizedKind == "image" || path.matches(Regex(".*\\.(jpg|jpeg|png|webp|gif|avif|bmp|svg)$")) ->
                MediaCaptureEngine.IMAGE_RESOURCE
            path.matches(Regex(".*\\.(mp4|m4v|webm|mov|mkv|ogv|3gp|ts|m4s|mp3|m4a|aac|wav|oga|ogg|flac|opus)$")) ||
                normalizedKind == "video" || normalizedKind == "audio" || normalizedKind.startsWith("video/") || normalizedKind.startsWith("audio/") -> MediaCaptureEngine.DIRECT_TRANSFER
            else -> MediaCaptureEngine.UNSUPPORTED
        }
    }
}
