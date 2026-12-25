package com.deff.browsera.engines.adblock

import org.junit.Assert.*
import org.junit.Test

class AdblockFilterEngineTest {
    @Test fun blocksDomainAnchoredRuleAndSubdomains() {
        val engine = AdblockFilterEngine(listOf("||ads.example^"))
        assertTrue(engine.shouldBlock("https://ads.example/banner.js", "https://news.test", AdblockFilterEngine.ResourceType.SCRIPT))
        assertTrue(engine.shouldBlock("https://cdn.ads.example/banner.js", "https://news.test", AdblockFilterEngine.ResourceType.SCRIPT))
        assertFalse(engine.shouldBlock("https://example.org/banner.js", "https://news.test", AdblockFilterEngine.ResourceType.SCRIPT))
    }

    @Test fun exceptionOverridesBlockingRule() {
        val engine = AdblockFilterEngine(listOf("||ads.example^", "@@||ads.example/allowed.js"))
        assertFalse(engine.shouldBlock("https://ads.example/allowed.js", "https://news.test"))
        assertTrue(engine.shouldBlock("https://ads.example/other.js", "https://news.test"))
    }

    @Test fun supportsResourceAndThirdPartyOptions() {
        val engine = AdblockFilterEngine(listOf("||cdn.example^\$script,third-party"))
        assertTrue(engine.shouldBlock("https://cdn.example/a.js", "https://publisher.test", AdblockFilterEngine.ResourceType.SCRIPT))
        assertFalse(engine.shouldBlock("https://cdn.example/a.js", "https://publisher.test", AdblockFilterEngine.ResourceType.IMAGE))
        assertFalse(engine.shouldBlock("https://cdn.example/a.js", "https://cdn.example", AdblockFilterEngine.ResourceType.SCRIPT))
    }

    @Test fun supportsDomainOption() {
        val engine = AdblockFilterEngine(listOf("||tracker.example^\$domain=publisher.test|~safe.publisher.test"))
        assertTrue(engine.shouldBlock("https://tracker.example/pixel", "https://publisher.test"))
        assertFalse(engine.shouldBlock("https://tracker.example/pixel", "https://safe.publisher.test"))
    }

    @Test fun ignoresUnsupportedOptionsToAvoidFalsePositives() {
        val engine = AdblockFilterEngine(listOf("||ads.example^\$unknown-option"))
        assertFalse(engine.shouldBlock("https://ads.example/a", "https://publisher.test"))
    }

    @Test fun classifiesResourceFromWebViewHeaders() {
        assertEquals(AdblockFilterEngine.ResourceType.IMAGE,
            AdblockFilterEngine.resourceTypeFromHeaders(mapOf("Accept" to "image/avif,image/webp"), false))
        assertEquals(AdblockFilterEngine.ResourceType.DOCUMENT,
            AdblockFilterEngine.resourceTypeFromHeaders(emptyMap(), true))
    }
}
