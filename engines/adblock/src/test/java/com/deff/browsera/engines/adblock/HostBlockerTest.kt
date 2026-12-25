package com.deff.browsera.engines.adblock
import org.junit.Assert.*
import org.junit.Test
class HostBlockerTest {
 @Test fun matchesExactAndSubdomainOnly(){assertTrue(HostBlocker.matches("https://ads.example.com",listOf("example.com"),emptyList()));assertTrue(HostBlocker.matches("https://example.com",listOf("example.com"),emptyList()));assertFalse(HostBlocker.matches("https://notexample.com",listOf("example.com"),emptyList()))}
 @Test fun acceptsCommonHostOnlyFilterSyntax(){assertTrue(HostBlocker.matches("https://cdn.ads.example.com/a.js",listOf("||example.com^"),emptyList()));assertTrue(HostBlocker.matches("https://ads.example.com",emptyList(),listOf("*.example.com")));assertTrue(HostBlocker.matches("https://example.com",listOf(".example.com"),emptyList()))}
 @Test fun rejectsPathRulesAndPartialSuffixes(){assertFalse(HostBlocker.matches("https://example.com.evil.test",listOf("example.com"),emptyList()));assertFalse(HostBlocker.matches("https://example.com",listOf("example.com/path"),emptyList()))}
}
