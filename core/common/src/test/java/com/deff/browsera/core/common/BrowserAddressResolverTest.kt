package com.deff.browsera.core.common
import org.junit.Assert.assertEquals
import org.junit.Test
class BrowserAddressResolverTest {
 @Test fun resolvesBareDomain(){assertEquals("https://example.com",BrowserAddressResolver.resolve("example.com"))}
 @Test fun resolvesSearchPhrase(){assertEquals("https://www.google.com/search?q=ola%20mundo",BrowserAddressResolver.resolve("ola mundo"))}
}
