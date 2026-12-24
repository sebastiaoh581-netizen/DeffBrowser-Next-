package com.deff.browsera.engines.security
import org.junit.Assert.*
import org.junit.Test
class NavigationSecurityPolicyTest {
 @Test fun allowsOnlyHttpAndHttps(){assertTrue(NavigationSecurityPolicy.isAllowedWebUrl("https://example.com"));assertFalse(NavigationSecurityPolicy.isAllowedWebUrl("javascript:alert(1)"));assertFalse(NavigationSecurityPolicy.isAllowedWebUrl("file:///tmp/a"))}
 @Test fun detectsAutomaticCrossDomainRedirect(){assertTrue(NavigationSecurityPolicy.requiresRedirectConfirmation("https://one.example","https://two.example",true,false,false));assertFalse(NavigationSecurityPolicy.requiresRedirectConfirmation("https://one.example","https://two.example",false,true,true))}
}
