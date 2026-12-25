package com.deff.browsera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.FrameLayout
import org.json.JSONObject

/** Chromium-backed browser tab using the Android System WebView provider. */
@SuppressLint("SetJavaScriptEnabled")
class BrowserTab(
    context: Context,
    private val callbacks: Callbacks,
    openImmediately: Boolean = true
) : FrameLayout(context) {
    interface Callbacks {
        fun onNavigationRequest(tab: BrowserTab, url: String, hasGesture: Boolean, isRedirect: Boolean): Boolean
        fun shouldBlockResource(tab: BrowserTab, url: String): Boolean
        fun onLocationChange(tab: BrowserTab, url: String?, hasUserGesture: Boolean)
        fun onProgress(tab: BrowserTab, progress: Int)
        fun onPageStart(tab: BrowserTab, url: String)
        fun onPageStop(tab: BrowserTab, success: Boolean)
        fun onTitleChange(tab: BrowserTab, title: String?)
        fun onFullScreen(tab: BrowserTab, fullScreen: Boolean)
        fun onDownload(tab: BrowserTab, url: String, userAgent: String?, disposition: String?, mime: String?)
        fun onMagnetLink(tab: BrowserTab, uri: String)
        fun onBridgeMessage(tab: BrowserTab, message: JSONObject)
        fun onCloseRequest(tab: BrowserTab)
    }

    val webView: WebView = WebView(context)
    var url: String? = null
        private set
    var title: String? = null
        private set
    var pendingNavigationUrl: String? = null
        private set
    val settings = TabSettings()
    private var customView: View? = null
    private var mainFrameLoadFailed = false
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    inner class TabSettings {
        var javaScriptEnabled: Boolean
            get() = webView.settings.javaScriptEnabled
            set(value) { webView.settings.javaScriptEnabled = value }
        var textZoom: Int
            get() = webView.settings.textZoom
            set(value) { webView.settings.textZoom = value.coerceIn(70, 150) }
        val userAgentString: String get() = webView.settings.userAgentString
    }

    init {
        setBackgroundColor(Color.WHITE)
        webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                loadsImagesAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = true
                safeBrowsingEnabled = true
                mediaPlaybackRequiresUserGesture = true
        }
        webView.setDownloadListener { downloadUrl, agent, disposition, mime, _ ->
            callbacks.onDownload(this, downloadUrl, agent, disposition, mime)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url.toString()
                val scheme = request.url.scheme?.lowercase().orEmpty()
                if (scheme !in setOf("http", "https")) {
                    if (scheme == "magnet") {
                        callbacks.onMagnetLink(this@BrowserTab, target)
                        return true
                    }
                    if (scheme in setOf("mailto", "tel", "sms", "geo")) {
                        try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, request.url)) } catch (_: Exception) { }
                    }
                    return true
                }
                return !callbacks.onNavigationRequest(this@BrowserTab, target, request.hasGesture(), request.isRedirect)
            }
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                val requested = request.url.toString()
                if (callbacks.shouldBlockResource(this@BrowserTab, requested)) {
                    return WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                mainFrameLoadFailed = false
                this@BrowserTab.url = url
                callbacks.onPageStart(this@BrowserTab, url)
            }
            override fun onPageFinished(view: WebView, url: String) {
                this@BrowserTab.url = url
                this@BrowserTab.title = view.title
                callbacks.onLocationChange(this@BrowserTab, url, false)
                callbacks.onTitleChange(this@BrowserTab, view.title)
                callbacks.onPageStop(this@BrowserTab, !mainFrameLoadFailed)
                mainFrameLoadFailed = false
                injectMediaObserver()
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) { mainFrameLoadFailed = true; callbacks.onPageStop(this@BrowserTab, false) }
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, progress: Int) = callbacks.onProgress(this@BrowserTab, progress)
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                val raw = message.message()
                if (raw.startsWith("__DEFF_MEDIA__")) {
                    try {
                        val payload = JSONObject(raw.removePrefix("__DEFF_MEDIA__"))
                        val items = payload.optJSONArray("items") ?: return true
                        for (i in 0 until items.length()) {
                            val item = items.optJSONObject(i) ?: continue
                            callbacks.onBridgeMessage(this@BrowserTab, JSONObject().put("type", "media").put("url", item.optString("url")).put("kind", item.optString("kind")))
                        }
                    } catch (_: Exception) { }
                    return true
                }
                return super.onConsoleMessage(message)
            }
            override fun onReceivedTitle(view: WebView, title: String?) { this@BrowserTab.title = title; callbacks.onTitleChange(this@BrowserTab, title) }
            override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
                if (customView != null) { callback.onCustomViewHidden(); return }
                customView = view; customViewCallback = callback
                (webView.parent as? ViewGroup)?.removeView(webView)
                addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                callbacks.onFullScreen(this@BrowserTab, true)
            }
            override fun onHideCustomView() { exitFullScreen() }
            override fun onJsAlert(view: WebView, url: String, message: String, result: JsResult): Boolean { result.cancel(); return true }
            override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean = false
        }
        addView(webView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        if (openImmediately) webView.onResume()
    }

    private fun decodeJavascriptString(value: String?): String? {
        if (value.isNullOrBlank() || value == "null") return null
        return try { org.json.JSONTokener(value).nextValue() as? String ?: value } catch (_: Exception) { value }
    }

    private fun injectMediaObserver() {
        // Observes ordinary page media and public HTTP(S) media resources only.
        // It deliberately does not inspect protected streams or resolve blob URLs.
        val js = """(function(){try{
          if(!window.__deffMediaObserverInstalled){
            window.__deffMediaObserverInstalled=true;
            window.__deffSeenMedia=window.__deffSeenMedia||new Set();
            window.__deffAddMedia=function(raw,kind){
              try{if(!raw)return;const u=new URL(raw,document.baseURI);if(!/^https?:$/.test(u.protocol))return;
                const p=(u.pathname||'').toLowerCase();const k=(kind||'').toLowerCase();
                const ext=/\.(m3u8|mpd|mp4|m4v|webm|mov|ogv|3gp|m4s|ts|mp3|m4a|aac|ogg|opus|wav)(?:$)/.test(p);
                const mediaKind=(k==='video'||k==='audio'||k==='source'||k==='hls-playlist'||k==='dash-playlist'||ext);
                if(!mediaKind||window.__deffSeenMedia.has(u.href))return;
                window.__deffSeenMedia.add(u.href);
                if(window.__deffSeenMedia.size>500){const first=window.__deffSeenMedia.values().next().value;window.__deffSeenMedia.delete(first);}
                console.log('__DEFF_MEDIA__'+JSON.stringify({items:[{url:u.href,kind:k||'resource'}]}));
              }catch(e){}
            };
            window.__deffScan=function(){
              document.querySelectorAll('video,audio,source').forEach(e=>{
                const tag=e.tagName.toLowerCase();const mediaType=(e.getAttribute('type')||'').toLowerCase();window.__deffAddMedia(e.currentSrc||e.src||e.getAttribute('src'),mediaType||tag);
                if(tag==='video'||tag==='audio'){
                  if(!e.__deffMediaEvents){e.__deffMediaEvents=true;
                    ['loadedmetadata','play','playing','durationchange'].forEach(ev=>e.addEventListener(ev,()=>window.__deffAddMedia(e.currentSrc||e.src,'video'),{passive:true}));
                  }
                }
              });
              performance.getEntriesByType('resource').forEach(e=>{
                const name=e.name||'';const init=(e.initiatorType||'').toLowerCase();
                if(['video','audio'].includes(init))window.__deffAddMedia(name,init);
                else window.__deffAddMedia(name,'resource');
              });
            };
            new MutationObserver(()=>{if(window.__deffTimer)clearTimeout(window.__deffTimer);window.__deffTimer=setTimeout(window.__deffScan,500);})
              .observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['src']});
            try{new PerformanceObserver(list=>list.getEntries().forEach(e=>{
              const init=(e.initiatorType||'').toLowerCase();window.__deffAddMedia(e.name,init==='video'||init==='audio'?init:'resource');
            })).observe({type:'resource',buffered:true});}catch(e){}
            document.addEventListener('play',e=>{const t=e.target;if(t&&(t.tagName==='VIDEO'||t.tagName==='AUDIO'))window.__deffAddMedia(t.currentSrc||t.src,t.tagName.toLowerCase());},true);
          }
          window.__deffScan();
        }catch(e){}})();"""
        try { webView.evaluateJavascript(js, null) } catch (_: Exception) { }
    }

    fun open() { webView.onResume() }
    fun canGoBack() = webView.canGoBack()
    fun canGoForward() = webView.canGoForward()
    fun loadUrl(url: String) { pendingNavigationUrl = url; this.url = url; webView.loadUrl(url) }
    fun clearPendingNavigation() { pendingNavigationUrl = null }
    fun reload() = webView.reload()
    fun goBack() = webView.goBack()
    fun goForward() = webView.goForward()
    fun stopLoading() = webView.stopLoading()
    fun loadDataWithBaseURL(baseUrl: String?, data: String, mimeType: String, encoding: String, historyUrl: String?) =
        webView.loadDataWithBaseURL(baseUrl, data, mimeType, encoding, historyUrl)
    fun sendBrowserCommand(message: JSONObject) {
        when (message.optString("type")) {
            "scan" -> injectMediaObserver()
            "reader" -> {
                val js = "JSON.stringify({type:'reader_result',text:document.body?(document.body.innerText||''):'',title:document.title||'Modo de leitura'})"
                webView.evaluateJavascript(js) { raw ->
                    val decoded = decodeJavascriptString(raw) ?: return@evaluateJavascript
                    try { callbacks.onBridgeMessage(this, JSONObject(decoded)) } catch (_: Exception) { }
                }
            }
            "zoom" -> settings.textZoom = message.optInt("value", 100)
        }
    }
    fun setPopupBlocking(blocked: Boolean) {
        webView.settings.javaScriptCanOpenWindowsAutomatically = !blocked
        webView.settings.setSupportMultipleWindows(false)
    }
    fun setActiveTab(active: Boolean) { if (active) webView.onResume() else webView.onPause() }
    fun exitFullScreen() {
        val v = customView ?: return
        (v.parent as? ViewGroup)?.removeView(v)
        customView = null
        customViewCallback?.onCustomViewHidden(); customViewCallback = null
        addView(webView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        callbacks.onFullScreen(this, false)
    }
    fun close() { exitFullScreen(); webView.stopLoading(); webView.destroy(); removeAllViews() }
}
