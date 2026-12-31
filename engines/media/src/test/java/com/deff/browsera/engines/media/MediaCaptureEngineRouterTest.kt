package com.deff.browsera.engines.media

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaCaptureEngineRouterTest {
    @Test fun routesHlsAndDashToTheirOwnEngines() {
        assertEquals(MediaCaptureEngine.HLS_VOD, MediaCaptureEngineRouter.route("https://cdn.example/video.m3u8"))
        assertEquals(MediaCaptureEngine.DASH_MANIFEST, MediaCaptureEngineRouter.route("https://cdn.example/video.mpd"))
    }

    @Test fun routesDirectMediaAndImages() {
        assertEquals(MediaCaptureEngine.DIRECT_TRANSFER, MediaCaptureEngineRouter.route("https://cdn.example/video.mp4"))
        assertEquals(MediaCaptureEngine.DIRECT_TRANSFER, MediaCaptureEngineRouter.route("https://cdn.example/audio.mp3"))
        assertEquals(MediaCaptureEngine.IMAGE_RESOURCE, MediaCaptureEngineRouter.route("https://cdn.example/photo.webp"))
    }

    @Test fun routesByMimeTypeWhenUrlHasNoExtension() {
        assertEquals(MediaCaptureEngine.DIRECT_TRANSFER, MediaCaptureEngineRouter.route("https://cdn.example/stream?id=7", "video/mp4"))
        assertEquals(MediaCaptureEngine.DIRECT_TRANSFER, MediaCaptureEngineRouter.route("https://cdn.example/audio?id=8", "audio/aac"))
        assertEquals(MediaCaptureEngine.HLS_VOD, MediaCaptureEngineRouter.route("https://cdn.example/playlist", "application/vnd.apple.mpegurl"))
        assertEquals(MediaCaptureEngine.DASH_MANIFEST, MediaCaptureEngineRouter.route("https://cdn.example/manifest", "application/dash+xml"))
    }

    @Test fun rejectsUnsupportedSchemesAndUnknownResources() {
        assertEquals(MediaCaptureEngine.UNSUPPORTED, MediaCaptureEngineRouter.route("file:///video.mp4"))
        assertEquals(MediaCaptureEngine.UNSUPPORTED, MediaCaptureEngineRouter.route("https://example.com/page"))
    }
}
