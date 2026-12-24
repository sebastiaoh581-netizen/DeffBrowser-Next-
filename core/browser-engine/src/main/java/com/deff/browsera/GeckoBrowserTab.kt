package com.deff.browsera

import android.content.Context
import android.net.Uri
import android.widget.FrameLayout
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebResponse

/** One browser tab: one GeckoSession and one GeckoView. */
class GeckoBrowserTab(
    context: Context,
    private val runtime: GeckoRuntime,
    private val callbacks: Callbacks,
    openImmediately: Boolean = true
) : FrameLayout(context) {

    interface Callbacks {
        fun onLoadRequest(tab: GeckoBrowserTab, request: GeckoSession.NavigationDelegate.LoadRequest): AllowOrDeny
        fun onNewSession(tab: GeckoBrowserTab, uri: String): GeckoSession?
        fun onLocationChange(tab: GeckoBrowserTab, url: String?, hasUserGesture: Boolean)
        fun onProgress(tab: GeckoBrowserTab, progress: Int)
        fun onPageStart(tab: GeckoBrowserTab, url: String)
        fun onPageStop(tab: GeckoBrowserTab, success: Boolean)
        fun onTitleChange(tab: GeckoBrowserTab, title: String?)
        fun onFullScreen(tab: GeckoBrowserTab, fullScreen: Boolean)
        fun onExternalResponse(tab: GeckoBrowserTab, response: WebResponse)
        fun onCloseRequest(tab: GeckoBrowserTab)
    }

    val geckoView: GeckoView = GeckoView(context)
    val session: GeckoSession
    var url: String? = null
        private set
    var title: String? = null
        private set
    var pendingNavigationUrl: String? = null
        private set
    private var canBack = false
    private var canForward = false
    var extensionPort: WebExtension.Port? = null
        private set

    val settings = TabSettings()

    inner class TabSettings {
        var javaScriptEnabled: Boolean = true
            set(value) {
                field = value
                session.settings.setAllowJavascript(value)
            }
        var textZoom: Int = 100
            set(value) {
                field = value.coerceIn(70, 150)
                sendExtensionCommand(JSONObject().put("type", "zoom").put("value", field))
            }
        val userAgentString: String
            get() = GeckoSession.getDefaultUserAgent()
    }

    init {
        setBackgroundColor(android.graphics.Color.WHITE)
        addView(geckoView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val sessionSettings = GeckoSessionSettings.Builder()
            .allowJavascript(true)
            .useTrackingProtection(true)
            .build()
        session = GeckoSession(sessionSettings)
        geckoView.setSession(session)
        installDelegates()
        if (openImmediately) open()
    }

    fun open() {
        if (!session.isOpen) session.open(runtime)
        session.setActive(true)
        session.setFocused(true)
    }

    private fun installDelegates() {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> = GeckoResult.fromValue(callbacks.onLoadRequest(this@GeckoBrowserTab, request))

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val newSession = callbacks.onNewSession(this@GeckoBrowserTab, uri) ?: return null
                return GeckoResult.fromValue(newSession)
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                this@GeckoBrowserTab.url = url
                callbacks.onLocationChange(this@GeckoBrowserTab, url, hasUserGesture)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                canBack = canGoBack
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                canForward = canGoForward
            }

            override fun onSubframeLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny>? {
                val target = Uri.parse(request.uri)
                val scheme = target.scheme?.lowercase() ?: ""
                if (scheme !in setOf("http", "https", "about", "data", "blob")) {
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                return null
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: org.mozilla.geckoview.WebRequestError
            ): GeckoResult<String>? = null
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                this@GeckoBrowserTab.url = url
                callbacks.onPageStart(this@GeckoBrowserTab, url)
            }
            override fun onProgressChange(session: GeckoSession, progress: Int) {
                callbacks.onProgress(this@GeckoBrowserTab, progress)
            }
            override fun onPageStop(session: GeckoSession, success: Boolean) {
                callbacks.onPageStop(this@GeckoBrowserTab, success)
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                this@GeckoBrowserTab.title = title
                callbacks.onTitleChange(this@GeckoBrowserTab, title)
            }
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                callbacks.onFullScreen(this@GeckoBrowserTab, fullScreen)
            }
            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                callbacks.onExternalResponse(this@GeckoBrowserTab, response)
            }
            override fun onCloseRequest(session: GeckoSession) {
                callbacks.onCloseRequest(this@GeckoBrowserTab)
            }
            override fun onCrash(session: GeckoSession) {
                callbacks.onPageStop(this@GeckoBrowserTab, false)
            }
        }
    }

    fun canGoBack(): Boolean = canBack
    fun canGoForward(): Boolean = canForward
    fun loadUrl(url: String) { pendingNavigationUrl = url; this.url = url; session.loadUri(url) }
    fun clearPendingNavigation() { pendingNavigationUrl = null }
    fun reload() = session.reload()
    fun goBack() = session.goBack()
    fun goForward() = session.goForward()
    fun stopLoading() = session.stop()
    fun loadDataWithBaseURL(baseUrl: String?, data: String, mimeType: String, encoding: String, historyUrl: String?) {
        session.load(GeckoSession.Loader().data(data, mimeType))
    }

    fun attachExtension(extension: WebExtension, delegate: WebExtension.MessageDelegate, nativeApp: String) {
        session.webExtensionController.setMessageDelegate(extension, delegate, nativeApp)
    }

    fun sendExtensionCommand(message: JSONObject) {
        try { extensionPort?.postMessage(message) } catch (_: Exception) { }
    }

    fun setExtensionPort(port: WebExtension.Port?) { extensionPort = port }

    fun close() {
        try { extensionPort?.disconnect() } catch (_: Exception) { }
        extensionPort = null
        try { session.stop() } catch (_: Exception) { }
        try { geckoView.releaseSession() } catch (_: Exception) { }
        try { session.close() } catch (_: Exception) { }
        removeAllViews()
    }

    fun setActiveTab(active: Boolean) {
        try { session.setActive(active); session.setFocused(active) } catch (_: Exception) { }
    }
}
