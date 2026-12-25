package com.deff.browsera.engines.adblock
import org.junit.Assert.*
import org.junit.Test
class HostBlockerTest {
 @Test fun matchesExactAndSubdomainOnly(){assertTrue(HostBlocker.matches("https://ads.example.com",listOf("example.com"),emptyList()));assertTrue(HostBlocker.matches("https://example.com",listOf("example.com"),emptyList()));assertFalse(HostBlocker.matches("https://notexample.com",listOf("example.com"),emptyList()))}
}
