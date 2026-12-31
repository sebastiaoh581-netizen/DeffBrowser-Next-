package com.deff.browsera.engines.media

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaClassifierTest {
    @Test fun classifiesImageAudioAndVideo() {
        assertEquals("Imagem", MediaClassifier.classify("https://x.test/a.png", "other"))
        assertEquals("Música", MediaClassifier.classify("https://x.test/a", "audio"))
        assertEquals("Vídeo", MediaClassifier.classify("https://x.test/a.m3u8", "other"))
    }

    @Test fun classifiesExtensionlessMediaFromMimeType() {
        assertEquals("Vídeo", MediaClassifier.classify("https://cdn.test/watch?id=5", "fetch", "video/mp4"))
        assertEquals("Vídeo", MediaClassifier.classify("https://cdn.test/manifest", "xhr", "application/dash+xml"))
        assertEquals("Música", MediaClassifier.classify("https://cdn.test/audio?id=8", "xhr", "audio/aac"))
        assertEquals("Imagem", MediaClassifier.classify("https://cdn.test/image?id=9", "fetch", "image/webp"))
    }

    @Test fun derivesUsefulFormatFromMimeType() {
        assertEquals("HLS", MediaClassifier.format("https://cdn.test/list", "application/vnd.apple.mpegurl"))
        assertEquals("DASH", MediaClassifier.format("https://cdn.test/manifest", "application/dash+xml"))
        assertEquals("MP4", MediaClassifier.format("https://cdn.test/watch?id=5", "video/mp4"))
    }
}
