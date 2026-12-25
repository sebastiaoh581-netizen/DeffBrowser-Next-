package com.deff.browsera.engines.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaCaptureCoordinatorTest {
    @Test fun scansNewUrlOnlyOnceAutomaticallyPerTab() {
        val coordinator = MediaCaptureCoordinator()
        val tab = Any()
        assertTrue(coordinator.shouldAutoScan(tab, "https://example.com/a"))
        assertFalse(coordinator.shouldAutoScan(tab, "https://example.com/a"))
        assertTrue(coordinator.shouldAutoScan(tab, "https://example.com/b"))
    }

    @Test fun differentTabsAreTrackedIndependently() {
        val coordinator = MediaCaptureCoordinator()
        val firstTab = Any()
        val secondTab = Any()
        assertTrue(coordinator.shouldAutoScan(firstTab, "https://example.com"))
        assertTrue(coordinator.shouldAutoScan(secondTab, "https://example.com"))
    }

    @Test fun rejectsEmptyAndNonWebUrls() {
        val coordinator = MediaCaptureCoordinator()
        val tab = Any()
        assertFalse(coordinator.shouldAutoScan(tab, null))
        assertFalse(coordinator.shouldAutoScan(tab, "file:///tmp/video.mp4"))
    }

    @Test fun forgetAllowsRescan() {
        val coordinator = MediaCaptureCoordinator()
        val tab = Any()
        assertTrue(coordinator.shouldAutoScan(tab, "https://example.com"))
        coordinator.forget(tab)
        assertTrue(coordinator.shouldAutoScan(tab, "https://example.com"))
    }
}
