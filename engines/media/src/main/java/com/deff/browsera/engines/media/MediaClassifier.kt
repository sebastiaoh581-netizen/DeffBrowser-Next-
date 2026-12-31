package com.deff.browsera.engines.media

import java.net.URI
import java.util.Locale

object MediaClassifier {
    private val images = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "bmp", "svg")
    private val audio = setOf("mp3", "m4a", "aac", "ogg", "wav", "flac", "opus", "oga")
    private val video = setOf("mp4", "webm", "ogv", "mov", "m4v", "mkv", "3gp", "ts", "m4s", "m3u8", "mpd")

    fun classify(url: String, kind: String, mimeType: String = ""): String {
        val extension = extension(url)
        val normalizedKind = kind.substringBefore(';').trim().lowercase(Locale.ROOT)
        val mime = mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
        val combined = listOf(normalizedKind, mime).joinToString(" ")
        return when {
            combined.contains("image/") || normalizedKind == "image" || extension in images -> "Imagem"
            combined.contains("audio/") || normalizedKind == "audio" || extension in audio -> "Música"
            combined.contains("video/") || combined.contains("mpegurl") || combined.contains("dash+xml") ||
                normalizedKind in setOf("video", "hls-playlist", "dash-playlist") || extension in video -> "Vídeo"
            else -> "Ficheiro"
        }
    }

    fun format(url: String, mimeType: String = ""): String {
        val extension = extension(url)
        if (extension.isNotBlank()) return when (extension) {
            "m3u8" -> "HLS"
            "mpd" -> "DASH"
            else -> extension.uppercase(Locale.ROOT)
        }
        val mime = mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
        return when {
            mime.contains("mpegurl") -> "HLS"
            mime.contains("dash+xml") -> "DASH"
            mime == "video/mp4" -> "MP4"
            mime == "video/webm" -> "WEBM"
            mime == "video/quicktime" -> "MOV"
            mime == "audio/mpeg" -> "MP3"
            mime == "audio/mp4" -> "M4A"
            mime == "audio/aac" -> "AAC"
            mime == "audio/ogg" -> "OGG"
            mime.startsWith("video/") -> "VÍDEO"
            mime.startsWith("audio/") -> "ÁUDIO"
            mime.startsWith("image/") -> "IMAGEM"
            else -> "DESCONHECIDO"
        }
    }

    private fun extension(url: String): String = try {
        URI(url).path.orEmpty().substringAfterLast('.', "").lowercase(Locale.ROOT)
    } catch (_: Exception) { "" }
}
