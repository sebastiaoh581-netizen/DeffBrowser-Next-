package com.deff.browsera.engines.media
import org.junit.Assert.assertEquals
import org.junit.Test
class MediaClassifierTest {
 @Test fun classifiesImageAudioAndVideo(){assertEquals("Imagem",MediaClassifier.classify("https://x.test/a.png","other"));assertEquals("Música",MediaClassifier.classify("https://x.test/a","audio"));assertEquals("Vídeo",MediaClassifier.classify("https://x.test/a.m3u8","other"))}
 @Test fun classifiesFromMimeType(){assertEquals("Vídeo",MediaClassifier.classify("https://x.test/resource?id=1","video/mp4"));assertEquals("Música",MediaClassifier.classify("https://x.test/resource?id=2","audio/aac"));assertEquals("Imagem",MediaClassifier.classify("https://x.test/resource?id=3","image/webp"));assertEquals("Vídeo",MediaClassifier.classify("https://x.test/manifest","application/dash+xml"))}
}
