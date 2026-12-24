package com.deff.browsera.features.privacy
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
object PrivateSessionFactory {
 fun createSession():GeckoSession=GeckoSession(GeckoSessionSettings.Builder().usePrivateMode(true).useTrackingProtection(true).build())
}
