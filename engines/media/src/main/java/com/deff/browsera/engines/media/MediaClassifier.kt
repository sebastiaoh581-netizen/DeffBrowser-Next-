package com.deff.browsera.engines.media

import java.net.URI
import java.util.Locale

object MediaClassifier {
    private val images = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "bmp", "svg")
    private val audio = setOf("mp3", "m4a", "aac", "ogg", "wav", "flac", "opus")
    private val video = setOf("mp4", "webm", "ogv", "mov", "m4v", "mkv", "3gp", "ts", "m4s", "m3u8", "mpd")

    fun classify(url: String, kind: String): String {
        val extension = try { URI(url).path.orEmpty().substringAfterLast('.', "").lowercase(Locale.ROOT) }
        catch (_: Exception) { "" }
        return when {
            kind == "image" || extension in images -> "Imagem"
            kind == "audio" || extension in audio -> "Música"
            kind in setOf("video", "hls-playlist", "dash-playlist") || extension in video -> "Vídeo"
            else -> "Ficheiro"
        }
    }
}
