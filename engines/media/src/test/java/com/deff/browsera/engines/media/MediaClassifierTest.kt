package com.deff.browsera.engines.media
import org.junit.Assert.assertEquals
import org.junit.Test
class MediaClassifierTest {
 @Test fun classifiesImageAudioAndVideo(){assertEquals("Imagem",MediaClassifier.classify("https://x.test/a.png","other"));assertEquals("Música",MediaClassifier.classify("https://x.test/a","audio"));assertEquals("Vídeo",MediaClassifier.classify("https://x.test/a.m3u8","other"))}
}
