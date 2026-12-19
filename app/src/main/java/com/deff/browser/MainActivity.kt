package com.deff.browser

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.text.InputType
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {

    // DEFF BROWSER — PALETA E ESTADO
    private val backgroundColor = Color.rgb(7, 13, 25)
    private val surfaceColor = Color.rgb(16, 27, 45)
    private val surfaceRaised = Color.rgb(22, 36, 58)
    private val accentBlue = Color.rgb(47, 112, 245)
    private val accentCyan = Color.rgb(38, 210, 220)
    private val primaryText = Color.rgb(244, 247, 252)
    private val secondaryText = Color.rgb(151, 169, 192)
    private val dividerColor = Color.rgb(39, 55, 78)

    private lateinit var root: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var addressBar: EditText
    private lateinit var tabsButton: TextView
    private lateinit var menuButton: TextView
    private lateinit var webView: WebView

    private val tabs = mutableListOf<WebView>()
    private var activeTabIndex = 0
    private var currentScreen = "home"

    private val history = mutableListOf<String>()
    private val favorites = mutableListOf<String>()
    private val capturedMedia = mutableListOf<MediaItem>()
    private val downloadIds = mutableListOf<Long>()
    private val customBlockedHosts = java.util.concurrent.ConcurrentSkipListSet<String>()
    private val blockedRequestCount = AtomicInteger(0)

    @Volatile private var blockPopups = true
    @Volatile private var blockAdsAndTrackers = true

    private val preferences by lazy {
        getSharedPreferences("deff_browser_preferences", Context.MODE_PRIVATE)
    }

    data class MediaItem(
        val url: String,
        val kind: String,
        val format: String
    )

    private data class DownloadInfo(
        val id: Long,
        val title: String,
        val status: Int,
        val reason: Int,
        val mimeType: String?
    )

    private val defaultBlockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adnxs.com",
        "adsrvr.org",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "criteo.com",
        "taboola.com",
        "outbrain.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "adsterra.com",
        "amazon-adsystem.com",
        "advertising.com",
        "casalemedia.com",
        "bidswitch.net",
        "smartadserver.com",
        "sharethrough.com",
        "media.net",
        "yieldmo.com",
        "google-analytics.com",
        "analytics.google.com",
        "hotjar.com",
        "clarity.ms",
        "mixpanel.com",
        "amplitude.com"
    )

    private val mediaScanScript = """
        (function() {
            const found = [];
            const add = (raw, kind) => {
                if (!raw) return;
                try {
                    const url = new URL(raw, document.baseURI).href;
                    if (!/^https?:/i.test(url)) return;
                    if (!found.some(item => item.url === url)) {
                        found.push({url: url, kind: kind || 'file'});
                    }
                } catch (e) {}
            };
            document.querySelectorAll('video, audio').forEach(el => {
                const kind = el.tagName.toLowerCase();
                add(el.currentSrc || el.src || el.getAttribute('data-src'), kind);
                el.querySelectorAll('source').forEach(source => {
                    add(source.src || source.getAttribute('data-src'), kind);
                });
            });
            document.querySelectorAll('img').forEach(el => {
                add(el.currentSrc || el.src || el.getAttribute('data-src'), 'image');
                if (el.srcset) {
                    el.srcset.split(',').forEach(part => {
                        add(part.trim().split(/\s+/)[0], 'image');
                    });
                }
            });
            document.querySelectorAll('a[href]').forEach(el => {
                const url = el.href || '';
                if (/\.(mp4|webm|ogv|mov|m4v|mp3|m4a|aac|ogg|wav|flac|jpg|jpeg|png|webp|gif|avif)(?:[?#]|$)/i.test(url)) {
                    add(url, 'file');
                }
            });
            try {
                performance.getEntriesByType('resource').forEach(entry => {
                    const url = entry.name || '';
                    if (/\.(mp4|webm|ogv|mov|m4v|mp3|m4a|aac|ogg|wav|flac|jpg|jpeg|png|webp|gif|avif)(?:[?#]|$)/i.test(url)) {
                        add(url, 'file');
                    }
                });
            } catch (e) {}
            return JSON.stringify(found);
        })();
    """.trimIndent()

    private val popupGuardScript = """
        (function() {
            try {
                if (window.__deffPopupGuardInstalled) return;
                window.__deffPopupGuardInstalled = true;
                window.open = function() { return null; };
                document.addEventListener('click', function(event) {
                    var target = event.target;
                    var link = target && target.closest ? target.closest('a[target="_blank"]') : null;
                    if (link) {
                        event.preventDefault();
                        event.stopImmediatePropagation();
                    }
                }, true);
            } catch (e) {}
        })();
    """.trimIndent()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.decorView.systemUiVisibility = 0

        loadSavedState()
        buildInterface()

        webView = createWebView()
        tabs.add(webView)
        activeTabIndex = 0
        updateTabsButton()
        showHome()
    }

    // PERSISTÊNCIA
    private fun loadSavedState() {
        blockPopups = preferences.getBoolean("block_popups", true)
        blockAdsAndTrackers = preferences.getBoolean("block_ads_trackers", true)
        blockedRequestCount.set(preferences.getInt("blocked_requests", 0))
        history.addAll(readStringList("history"))
        favorites.addAll(readStringList("favorites"))
        downloadIds.addAll(readLongList("downloads"))
        customBlockedHosts.addAll(readStringList("custom_blocked_hosts"))

        val mediaJson = preferences.getString("captured_media", "[]") ?: "[]"
        try {
            val array = JSONArray(mediaJson)
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val url = item.optString("url")
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    capturedMedia.add(
                        MediaItem(
                            url,
                            item.optString("kind", "Ficheiro"),
                            item.optString("format", "desconhecido")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Ignora dados antigos ou inválidos.
        }
    }

    private fun readStringList(key: String): List<String> {
        val raw = preferences.getString(key, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optString(index).takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun readLongList(key: String): List<Long> {
        val raw = preferences.getString(key, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optLong(index, -1L).takeIf { it > 0L }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveStringList(key: String, values: Collection<String>) {
        val array = JSONArray()
        values.forEach { array.put(it) }
        preferences.edit().putString(key, array.toString()).apply()
    }

    private fun saveLongList(key: String, values: Collection<Long>) {
        val array = JSONArray()
        values.forEach { array.put(it) }
        preferences.edit().putString(key, array.toString()).apply()
    }

    private fun saveCapturedMedia() {
        val array = JSONArray()
        capturedMedia.forEach { item ->
            val obj = org.json.JSONObject()
            obj.put("url", item.url)
            obj.put("kind", item.kind)
            obj.put("format", item.format)
            array.put(obj)
        }
        preferences.edit().putString("captured_media", array.toString()).apply()
    }

    // ELEMENTOS VISUAIS REUTILIZÁVEIS
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            includeFontPadding = true
        }
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun pageContainer(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(26))
        }
    }

    private fun addPageHeading(parent: LinearLayout, heading: String, description: String? = null) {
        parent.addView(text(heading, 22f, primaryText, true))
        if (!description.isNullOrBlank()) {
            parent.addView(
                text(description, 13f, secondaryText).apply {
                    setPadding(0, dp(6), 0, dp(18))
                }
            )
        } else {
            parent.addView(View(this), LinearLayout.LayoutParams(1, dp(18)))
        }
    }

    private fun addDivider(parent: LinearLayout) {
        parent.addView(
            View(this).apply { setBackgroundColor(dividerColor) },
            LinearLayout.LayoutParams(-1, dp(1))
        )
    }

    private fun addSectionLabel(parent: LinearLayout, label: String) {
        parent.addView(
            text(label.uppercase(Locale.ROOT), 10f, accentCyan, true).apply {
                letterSpacing = 0.12f
                setPadding(0, dp(18), 0, dp(9))
            }
        )
    }

    private fun addActionRow(
        parent: LinearLayout,
        title: String,
        description: String? = null,
        actionLabel: String = "›",
        action: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(13), dp(2), dp(13))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

        val labels = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        labels.addView(text(title, 14f, primaryText, true))
        if (!description.isNullOrBlank()) {
            labels.addView(
                text(description, 11f, secondaryText).apply {
                    setPadding(0, dp(4), 0, 0)
                }
            )
        }
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(text(actionLabel, 22f, accentCyan, true).apply { gravity = Gravity.CENTER })
        parent.addView(row)
        addDivider(parent)
    }

    private fun addToggleRow(
        parent: LinearLayout,
        title: String,
        description: String,
        enabled: Boolean,
        onToggle: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(13), dp(2), dp(13))
            isClickable = true
            isFocusable = true
            setOnClickListener { onToggle() }
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(text(title, 14f, primaryText, true))
        labels.addView(
            text(description, 11f, secondaryText).apply {
                setPadding(0, dp(4), 0, 0)
            }
        )
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        val status = text(if (enabled) "LIGADO" else "DESLIGADO", 10f, if (enabled) accentCyan else secondaryText, true)
        status.gravity = Gravity.CENTER
        status.background = rounded(if (enabled) Color.rgb(13, 58, 70) else surfaceRaised, 9)
        status.setPadding(dp(11), dp(8), dp(11), dp(8))
        row.addView(status)
        parent.addView(row)
        addDivider(parent)
    }

    private fun showPanel(view: View, screen: String) {
        currentScreen = screen
        content.removeAllViews()
        content.addView(view, FrameLayout.LayoutParams(-1, -1))
    }

    private fun scrollPanel(page: LinearLayout, screen: String) {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(page)
        }
        showPanel(scroll, screen)
    }

    // ESTRUTURA PRINCIPAL DO NAVEGADOR
    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(11), dp(12), dp(9))
        }

        val logo = text("D", 22f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(accentBlue, Color.rgb(28, 178, 209))
            ).apply { cornerRadius = dp(12).toFloat() }
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(38), dp(38)))

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        brand.addView(text("Deff Browser", 16f, primaryText, true))
        brand.addView(text("NAVEGAÇÃO WEB", 9f, secondaryText, true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))

        tabsButton = text("□ 1", 13f, primaryText, true).apply {
            gravity = Gravity.CENTER
            background = rounded(surfaceColor, 10, dividerColor)
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { showTabs() }
        }
        header.addView(tabsButton, LinearLayout.LayoutParams(-2, dp(38)).apply {
            marginEnd = dp(7)
        })

        menuButton = text("⋮", 25f, primaryText, true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { showMainMenu(it) }
        }
        header.addView(menuButton, LinearLayout.LayoutParams(dp(34), dp(40)))
        root.addView(header)

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(4), dp(12), dp(10))
        }

        val addressShell = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(surfaceColor, 14, dividerColor)
            setPadding(dp(11), 0, dp(7), 0)
        }
        addressShell.addView(text("⌕", 21f, accentCyan, true).apply {
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(28), dp(44)))

        addressBar = EditText(this).apply {
            hint = "Pesquisar ou escrever endereço"
            setHintTextColor(secondaryText)
            setTextColor(primaryText)
            textSize = 13f
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            background = null
            setPadding(dp(4), 0, dp(4), 0)
            selectAllOnFocus = false
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                    openAddress()
                    true
                } else {
                    false
                }
            }
        }
        addressShell.addView(addressBar, LinearLayout.LayoutParams(0, dp(44), 1f))

        val refresh = text("↻", 21f, primaryText, true).apply {
            gravity = Gravity.CENTER
            setOnClickListener {
                if (currentScreen == "web" && webView.url != null) webView.reload() else showHome()
            }
        }
        addressShell.addView(refresh, LinearLayout.LayoutParams(dp(34), dp(40)))
        addressRow.addView(addressShell, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(addressRow)

        content = FrameLayout(this).apply { setBackgroundColor(backgroundColor) }
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    // ABAS / SEPARADORES
    private fun createWebView(): WebView {
        val browserView = WebView(this)
        browserView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        browserView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (blockAdsAndTrackers && isBlockedHost(url)) {
                    recordBlockedRequest()
                    return true
                }
                return false
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url?.toString() ?: return null
                if (blockAdsAndTrackers && isBlockedHost(url)) {
                    recordBlockedRequest()
                    return WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        204,
                        "Blocked",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return null
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank() && blockAdsAndTrackers && isBlockedHost(url)) {
                    view?.stopLoading()
                    recordBlockedRequest()
                    return
                }
                if (view === webView && currentScreen == "web" && !url.isNullOrBlank()) {
                    addressBar.setText(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!url.isNullOrBlank() &&
                    (url.startsWith("https://") || url.startsWith("http://"))
                ) {
                    rememberHistory(url)
                    view?.let { capturePageMedia(it) }
                    if (blockPopups) view?.evaluateJavascript(popupGuardScript, null)
                }
                if (view === webView && currentScreen == "web" && !url.isNullOrBlank()) {
                    addressBar.setText(url)
                    updateTabsButton()
                }
            }
        }

        browserView.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {
                // Por segurança, só cria um separador para pop-ups quando o utilizador
                // desligou explicitamente a proteção e a ação veio de um gesto real.
                if (blockPopups || !isUserGesture || resultMsg == null) return false
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                if (tabs.size >= 12) return false
                val popupView = createWebView()
                tabs.add(popupView)
                activeTabIndex = tabs.lastIndex
                webView = popupView
                transport.webView = popupView
                updateTabsButton()
                attachActiveWebView()
                resultMsg.sendToTarget()
                return true
            }
        }
        browserView.setDownloadListener(
            DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                enqueueDownload(url, userAgent, contentDisposition, mimeType, browserView.url)
            }
        )
        return browserView
    }

    private fun updateTabsButton() {
        if (::tabsButton.isInitialized) tabsButton.text = "□ ${tabs.size}"
    }

    private fun addNewTab() {
        if (tabs.size >= 12) {
            showMessage("O limite atual é de 12 separadores.")
            return
        }
        webView = createWebView()
        tabs.add(webView)
        activeTabIndex = tabs.lastIndex
        updateTabsButton()
        showHome()
    }

    private fun selectTab(index: Int) {
        if (index !in tabs.indices) return
        activeTabIndex = index
        webView = tabs[activeTabIndex]
        updateTabsButton()
        if (!webView.url.isNullOrBlank()) {
            attachActiveWebView()
            addressBar.setText(webView.url)
        } else {
            showHome()
        }
    }

    private fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        val closing = tabs[index]
        if (closing.parent is ViewGroup) (closing.parent as ViewGroup).removeView(closing)
        closing.stopLoading()
        closing.destroy()
        tabs.removeAt(index)

        if (tabs.isEmpty()) {
            webView = createWebView()
            tabs.add(webView)
            activeTabIndex = 0
        } else {
            if (index < activeTabIndex) activeTabIndex--
            if (activeTabIndex >= tabs.size) activeTabIndex = tabs.lastIndex
            webView = tabs[activeTabIndex]
        }
        updateTabsButton()
        if (webView.url.isNullOrBlank()) showHome() else {
            attachActiveWebView()
            addressBar.setText(webView.url)
        }
    }

    private fun showTabs() {
        val page = pageContainer()
        addPageHeading(page, "Separadores", "Escolhe uma página aberta ou cria uma nova.")
        tabs.forEachIndexed { index, tab ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, dp(12))
            }
            val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val title = tab.title?.takeIf { it.isNotBlank() } ?: "Novo separador"
            labels.addView(text(title, 14f, primaryText, true))
            labels.addView(text(tab.url ?: "Página inicial", 11f, secondaryText).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(4), 0, 0)
            })
            row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            val close = text("×", 22f, secondaryText, true).apply {
                gravity = Gravity.CENTER
                setOnClickListener {
                    closeTab(index)
                    showTabs()
                }
            }
            row.addView(close, LinearLayout.LayoutParams(dp(40), dp(42)))
            row.setOnClickListener { selectTab(index) }
            page.addView(row)
            addDivider(page)
        }
        addActionRow(page, "Novo separador", "Abrir uma nova página", "+") { addNewTab() }
        scrollPanel(page, "tabs")
    }

    // BLOQUEIO DE DOMÍNIOS E POP-UPS
    private fun recordBlockedRequest() {
        val count = blockedRequestCount.incrementAndGet()
        preferences.edit().putInt("blocked_requests", count).apply()
    }

    private fun isBlockedHost(rawUrl: String): Boolean {
        return try {
            val host = Uri.parse(rawUrl).host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
            (defaultBlockedHosts + customBlockedHosts).any { blocked ->
                host == blocked || host.endsWith(".$blocked")
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun addCustomBlockedHost(rawHost: String) {
        val host = rawHost.trim()
            .lowercase(Locale.ROOT)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore(':')
            .removePrefix("www.")
            .trimEnd('.')

        val valid = Regex("^[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?\\.[a-z]{2,}$")
        if (!valid.matches(host) || host.contains("..")) {
            showMessage("Insere um domínio válido, por exemplo anuncios.exemplo.com.")
            return
        }
        if (defaultBlockedHosts.contains(host) || !customBlockedHosts.add(host)) {
            showMessage("Esse domínio já está na lista.")
            return
        }
        saveStringList("custom_blocked_hosts", customBlockedHosts)
        showMessage("Domínio adicionado à proteção.")
        showProtection()
    }

    private fun installPopupProtection(view: WebView) {
        if (blockPopups) view.evaluateJavascript(popupGuardScript, null)
    }

    // ENDEREÇOS / NAVEGAÇÃO
    private fun openAddress() {
        val input = addressBar.text.toString().trim()
        if (input.isEmpty()) return
        val destination = when {
            input.startsWith("https://", true) || input.startsWith("http://", true) -> input
            input.contains('.') && !input.contains(' ') -> "https://$input"
            else -> "https://www.google.com/search?q=${Uri.encode(input)}"
        }
        loadPage(destination)
    }

    private fun loadPage(url: String) {
        if (blockAdsAndTrackers && isBlockedHost(url)) {
            showMessage("Este domínio está bloqueado pela proteção do Deff Browser.")
            return
        }
        attachActiveWebView()
        currentScreen = "web"
        addressBar.setText(url)
        webView.loadUrl(url)
    }

    private fun attachActiveWebView() {
        content.removeAllViews()
        if (webView.parent is ViewGroup) (webView.parent as ViewGroup).removeView(webView)
        content.addView(webView, FrameLayout.LayoutParams(-1, -1))
        currentScreen = "web"
    }

    private fun showHome() {
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(54), dp(24), dp(30))
        }

        val mark = text("D", 36f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(accentBlue, Color.rgb(17, 166, 194))
            ).apply { cornerRadius = dp(23).toFloat() }
        }
        page.addView(mark, LinearLayout.LayoutParams(dp(76), dp(76)))
        page.addView(text("Deff Browser", 25f, primaryText, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(7))
        })
        page.addView(text("Navega com controlo.", 13f, secondaryText).apply {
            gravity = Gravity.CENTER
        })

        page.addView(text("ACESSO RÁPIDO", 10f, accentCyan, true).apply {
            letterSpacing = 0.14f
            setPadding(0, dp(42), 0, dp(18))
        })

        val shortcuts = listOf(
            Triple("G", "Google", "https://www.google.com"),
            Triple("▶", "YouTube", "https://www.youtube.com"),
            Triple("W", "Wikipedia", "https://www.wikipedia.org"),
            Triple("D", "DuckDuckGo", "https://duckduckgo.com")
        )
        shortcuts.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            pair.forEach { item ->
                val shortcut = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { loadPage(item.third) }
                }
                val symbol = text(item.first, 19f, primaryText, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(surfaceRaised, 17, dividerColor)
                }
                shortcut.addView(symbol, LinearLayout.LayoutParams(dp(54), dp(54)))
                shortcut.addView(text(item.second, 11f, secondaryText, true).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(8), 0, 0)
                })
                row.addView(shortcut, LinearLayout.LayoutParams(0, -2, 1f))
            }
            if (pair.size == 1) row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            page.addView(row, LinearLayout.LayoutParams(-1, -2))
        }

        val status = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(surfaceColor, 14, dividerColor)
            setPadding(dp(14), dp(13), dp(14), dp(13))
        }
        status.addView(text("PROTEÇÃO DO NAVEGADOR", 10f, accentCyan, true))
        status.addView(text(
            "Pop-ups ${if (blockPopups) "bloqueados" else "permitidos"}  ·  " +
                "Filtros ${if (blockAdsAndTrackers) "ativos" else "inativos"}",
            12f,
            secondaryText
        ).apply { setPadding(0, dp(6), 0, 0) })
        page.addView(status, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(35)
        })

        page.addView(text("As páginas abertas e os conteúdos detetados ficam no menu ⋮.", 11f, secondaryText).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, 0)
        })

        scroll.addView(page)
        showPanel(scroll, "home")
        addressBar.setText("")
    }

    private fun rememberHistory(url: String) {
        if (url.startsWith("about:")) return
        history.remove(url)
        history.add(url)
        while (history.size > 250) history.removeAt(0)
        saveStringList("history", history)
    }

    // MENU PRINCIPAL
    private fun showMainMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        val options = listOf(
            "Página inicial",
            "Novo separador",
            "Separadores (${tabs.size})",
            "Voltar",
            "Avançar",
            "Atualizar página",
            "Partilhar página",
            "Adicionar aos favoritos",
            "Histórico",
            "Favoritos",
            "Transferências",
            "Centro de capturas",
            "Proteção",
            "Definições",
            "Sobre o Deff Browser"
        )
        options.forEach { popup.menu.add(it) }
        popup.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "Página inicial" -> showHome()
                "Novo separador" -> addNewTab()
                "Separadores (${tabs.size})" -> showTabs()
                "Voltar" -> {
                    if (webView.canGoBack()) webView.goBack() else showHome()
                }
                "Avançar" -> if (webView.canGoForward()) webView.goForward()
                "Atualizar página" -> if (webView.url != null) webView.reload() else showHome()
                "Partilhar página" -> shareCurrentPage()
                "Adicionar aos favoritos" -> addFavorite()
                "Histórico" -> showSimpleList("Histórico", history)
                "Favoritos" -> showSimpleList("Favoritos", favorites)
                "Transferências" -> showDownloadsInfo()
                "Centro de capturas" -> scanMedia()
                "Proteção" -> showProtection()
                "Definições" -> showSettings()
                "Sobre o Deff Browser" -> showAbout()
            }
            true
        }
        popup.show()
    }

    private fun shareCurrentPage() {
        val url = webView.url
        if (url.isNullOrBlank()) {
            showMessage("Não existe uma página aberta para partilhar.")
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        startActivity(Intent.createChooser(send, "Partilhar página"))
    }

    // FAVORITOS E HISTÓRICO
    private fun addFavorite() {
        val url = webView.url
        if (url.isNullOrBlank()) {
            showMessage("Não existe uma página aberta.")
            return
        }
        if (!favorites.contains(url)) {
            favorites.add(url)
            saveStringList("favorites", favorites)
            showMessage("Página adicionada aos favoritos.")
        } else {
            showMessage("Esta página já está nos favoritos.")
        }
    }

    private fun showSimpleList(title: String, items: List<String>) {
        val page = pageContainer()
        addPageHeading(page, title, if (items.isEmpty()) "Ainda não existem elementos guardados." else "Seleciona um endereço para o abrir.")
        if (items.isEmpty()) {
            page.addView(text("Esta lista está vazia.", 13f, secondaryText))
        } else {
            items.asReversed().forEach { item ->
                addActionRow(page, item, null, "↗") { loadPage(item) }
            }
        }
        if (title == "Histórico" && items.isNotEmpty()) {
            addActionRow(page, "Limpar histórico", "Apagar os endereços guardados", "×") {
                history.clear()
                saveStringList("history", history)
                showSimpleList("Histórico", history)
            }
        }
        scrollPanel(page, if (title == "Histórico") "history" else "favorites")
    }

    // CAPTURA DE MULTIMÉDIA
    private fun scanMedia() {
        if (!::webView.isInitialized || webView.url.isNullOrBlank()) {
            showCaptureList()
            return
        }
        collectMedia(webView, showWhenDone = true)
    }

    private fun capturePageMedia(view: WebView) {
        if (view.url.isNullOrBlank()) return
        collectMedia(view, showWhenDone = false)
    }

    private fun collectMedia(view: WebView, showWhenDone: Boolean) {
        view.evaluateJavascript(mediaScanScript) { result ->
            try {
                val decoded = if (result.isNullOrBlank() || result == "null") {
                    "[]"
                } else {
                    org.json.JSONTokener(result).nextValue().toString()
                }
                val array = JSONArray(decoded)
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    val url = item.optString("url")
                    val kind = item.optString("kind", "file")
                    if ((url.startsWith("https://") || url.startsWith("http://")) &&
                        capturedMedia.none { it.url == url }
                    ) {
                        capturedMedia.add(MediaItem(url, classifyMedia(url, kind), extension(url)))
                    }
                }
                while (capturedMedia.size > 300) capturedMedia.removeAt(0)
                saveCapturedMedia()
            } catch (_: Exception) {
                if (showWhenDone) showMessage("Não foi possível ler os conteúdos desta página.")
            }
            if (showWhenDone) showCaptureList()
        }
    }

    private fun classifyMedia(url: String, kind: String): String {
        val ext = extension(url)
        return when {
            kind == "image" || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "avif") -> "Imagem"
            kind == "audio" || ext in setOf("mp3", "m4a", "aac", "ogg", "wav", "flac") -> "Música"
            kind == "video" || ext in setOf("mp4", "webm", "ogv", "mov", "m4v") -> "Vídeo"
            else -> "Ficheiro"
        }
    }

    private fun extension(url: String): String {
        val path = try { Uri.parse(url).lastPathSegment ?: "" } catch (_: Exception) { "" }
        return path.substringAfterLast('.', "desconhecido").substringBefore('?').lowercase(Locale.ROOT)
    }

    private fun showCaptureList() {
        val page = pageContainer()
        addPageHeading(page, "Centro de capturas", "Ficheiros multimédia diretamente disponibilizados pelas páginas.")

        if (capturedMedia.isEmpty()) {
            page.addView(text("Ainda não foram detetados conteúdos. Abre uma página com imagens, áudio ou vídeo e volta a analisar.", 13f, secondaryText))
        } else {
            capturedMedia.asReversed().forEach { item ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, dp(12), 0, dp(12))
                }
                row.addView(text("${item.kind}  ·  ${item.format.uppercase(Locale.ROOT)}", 13f, accentCyan, true))
                row.addView(text(item.url, 11f, secondaryText).apply {
                    setPadding(0, dp(5), 0, dp(9))
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                })
                val transfer = text("TRANSFERIR", 10f, primaryText, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(accentBlue, 9)
                    setPadding(dp(13), dp(9), dp(13), dp(9))
                    setOnClickListener {
                        enqueueDownload(item.url, webView.settings.userAgentString, null, null, webView.url)
                    }
                }
                row.addView(transfer, LinearLayout.LayoutParams(-2, -2))
                page.addView(row)
                addDivider(page)
            }
            addActionRow(page, "Limpar capturas", "Remover os conteúdos detetados", "×") {
                capturedMedia.clear()
                saveCapturedMedia()
                showCaptureList()
            }
        }
        scrollPanel(page, "captures")
    }

    // TRANSFERÊNCIAS REAIS COM DOWNLOADMANAGER
    private fun enqueueDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        referer: String? = null
    ) {
        try {
            if (!url.startsWith("https://") && !url.startsWith("http://")) {
                showMessage("Este tipo de endereço não pode ser transferido.")
                return
            }
            val fileName = safeFileName(url, contentDisposition)
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("Transferência pelo Deff Browser")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalFilesDir(this@MainActivity, Environment.DIRECTORY_DOWNLOADS, fileName)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(false)
                if (!mimeType.isNullOrBlank()) setMimeType(mimeType)
                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                if (!referer.isNullOrBlank()) addRequestHeader("Referer", referer)
                val cookie = CookieManager.getInstance().getCookie(url)
                if (!cookie.isNullOrBlank()) addRequestHeader("Cookie", cookie)
            }
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val id = manager.enqueue(request)
            downloadIds.add(id)
            saveLongList("downloads", downloadIds)
            showMessage("Transferência iniciada.")
        } catch (_: Exception) {
            showMessage("Não foi possível iniciar a transferência.")
        }
    }

    private fun safeFileName(url: String, disposition: String?): String {
        val fromHeader = disposition
            ?.substringAfter("filename=", "")
            ?.trim('"', ' ', ';')
            ?.takeIf { it.isNotBlank() }
        val fromUrl = try { Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() } } catch (_: Exception) { null }
        val candidate = fromHeader ?: fromUrl ?: "deff_download"
        return candidate.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
    }

    private fun getDownloadInfo(id: Long): DownloadInfo? {
        val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query().setFilterById(id)) ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            val title = it.getString(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)) ?: "Ficheiro"
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val mimeIndex = it.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
            val mime = if (mimeIndex >= 0) it.getString(mimeIndex) else null
            return DownloadInfo(id, title, status, reason, mime)
        }
    }

    private fun downloadStatus(info: DownloadInfo): String {
        return when (info.status) {
            DownloadManager.STATUS_SUCCESSFUL -> "Concluída"
            DownloadManager.STATUS_FAILED -> "Falhou · código ${info.reason}"
            DownloadManager.STATUS_RUNNING -> "A transferir"
            DownloadManager.STATUS_PAUSED -> "Em pausa"
            DownloadManager.STATUS_PENDING -> "Pendente"
            else -> "Estado desconhecido"
        }
    }

    private fun openDownloadedFile(info: DownloadInfo) {
        val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val uri = manager.getUriForDownloadedFile(info.id)
        if (uri == null) {
            showMessage("O ficheiro ainda não está disponível.")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, info.mimeType ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (_: Exception) {
            showMessage("Não existe uma aplicação compatível para abrir este ficheiro.")
        }
    }

    private fun showDownloadsInfo() {
        val page = pageContainer()
        addPageHeading(page, "Transferências", "Estado dos ficheiros pedidos ao gestor de transferências do Android.")
        val available = downloadIds.mapNotNull { getDownloadInfo(it) }
        if (available.isEmpty()) {
            page.addView(text("Ainda não existem transferências registadas.", 13f, secondaryText))
        } else {
            available.asReversed().forEach { info ->
                val action = if (info.status == DownloadManager.STATUS_SUCCESSFUL) "Abrir" else "›"
                addActionRow(page, info.title, downloadStatus(info), action) {
                    if (info.status == DownloadManager.STATUS_SUCCESSFUL) openDownloadedFile(info)
                    else showMessage(downloadStatus(info))
                }
            }
        }
        addActionRow(page, "Atualizar lista", "Consultar novamente o estado das transferências", "↻") { showDownloadsInfo() }
        scrollPanel(page, "downloads")
    }

    // PROTEÇÃO
    private fun showProtection() {
        val page = pageContainer()
        addPageHeading(page, "Centro de proteção", "Controlos de pop-ups, anúncios e domínios de terceiros.")

        page.addView(text("PROTEÇÃO ATUAL", 10f, accentCyan, true).apply { setPadding(0, 0, 0, dp(8)) })
        addToggleRow(
            page,
            "Bloquear pop-ups",
            "Impede novas janelas e chamadas window.open.",
            blockPopups
        ) {
            blockPopups = !blockPopups
            preferences.edit().putBoolean("block_popups", blockPopups).apply()
            showProtection()
            showMessage("Recarrega a página atual para aplicar a alteração por completo.")
        }
        addToggleRow(
            page,
            "Filtrar anúncios e scripts de rastreio",
            "Bloqueia pedidos feitos a domínios publicitários conhecidos e à tua lista.",
            blockAdsAndTrackers
        ) {
            blockAdsAndTrackers = !blockAdsAndTrackers
            preferences.edit().putBoolean("block_ads_trackers", blockAdsAndTrackers).apply()
            showProtection()
            showMessage("A filtragem aplica-se a novos pedidos. Recarrega a página aberta.")
        }

        addSectionLabel(page, "Domínios personalizados")
        page.addView(text("Adiciona um domínio para bloquear os seus pedidos de rede. Introduz apenas o domínio, sem endereço de página.", 11f, secondaryText).apply {
            setPadding(0, 0, 0, dp(10))
        })
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val hostInput = EditText(this).apply {
            hint = "exemplo.com"
            setHintTextColor(secondaryText)
            setTextColor(primaryText)
            textSize = 13f
            singleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            background = rounded(surfaceColor, 11, dividerColor)
            setPadding(dp(12), 0, dp(12), 0)
        }
        inputRow.addView(hostInput, LinearLayout.LayoutParams(0, dp(46), 1f))
        val add = text("ADICIONAR", 10f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(accentBlue, 10)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener {
                addCustomBlockedHost(hostInput.text.toString())
            }
        }
        inputRow.addView(add, LinearLayout.LayoutParams(-2, dp(46)).apply { marginStart = dp(8) })
        page.addView(inputRow)

        if (customBlockedHosts.isNotEmpty()) {
            addSectionLabel(page, "A tua lista")
            customBlockedHosts.toList().forEach { host ->
                addActionRow(page, host, "Domínio personalizado", "×") {
                    customBlockedHosts.remove(host)
                    saveStringList("custom_blocked_hosts", customBlockedHosts)
                    showProtection()
                }
            }
        }

        addSectionLabel(page, "Atividade")
        page.addView(text("Pedidos bloqueados desde a instalação: ${blockedRequestCount.get()}", 12f, secondaryText).apply {
            setPadding(0, 0, 0, dp(14))
        })
        addActionRow(page, "Repor contador", "Colocar o contador de bloqueios a zero", "↺") {
            blockedRequestCount.set(0)
            preferences.edit().putInt("blocked_requests", 0).apply()
            showProtection()
        }

        page.addView(text(
            "Limite técnico: o filtro atua sobre pedidos de rede a domínios conhecidos. Não remove código JavaScript incorporado dentro da própria página, nem garante bloquear todos os anúncios ou redirecionamentos. O JavaScript normal dos sites continua ativo.",
            11f,
            secondaryText
        ).apply { setPadding(0, dp(20), 0, 0) })

        scrollPanel(page, "protection")
    }

    // DEFINIÇÕES E SOBRE
    private fun showSettings() {
        val page = pageContainer()
        addPageHeading(page, "Definições", "Preferências guardadas neste dispositivo.")
        addActionRow(page, "Centro de proteção", "Pop-ups, filtros e domínios personalizados") { showProtection() }
        addActionRow(page, "Centro de capturas", "Vídeos, músicas e imagens detetados") { scanMedia() }
        addActionRow(page, "Transferências", "Consultar ficheiros e estado") { showDownloadsInfo() }
        addActionRow(page, "Limpar histórico", "Apagar os endereços visitados", "×") {
            history.clear()
            saveStringList("history", history)
            showMessage("Histórico apagado.")
            showSettings()
        }
        addActionRow(page, "Limpar favoritos", "Remover todos os favoritos guardados", "×") {
            favorites.clear()
            saveStringList("favorites", favorites)
            showMessage("Favoritos apagados.")
            showSettings()
        }
        addActionRow(page, "Limpar dados de captura", "Remover a lista de conteúdos detetados", "×") {
            capturedMedia.clear()
            saveCapturedMedia()
            showMessage("Lista de capturas limpa.")
            showSettings()
        }
        scrollPanel(page, "settings")
    }

    private fun showAbout() {
        val page = pageContainer().apply { gravity = Gravity.CENTER_HORIZONTAL }
        val mark = text("D", 36f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(accentBlue, 22)
        }
        page.addView(mark, LinearLayout.LayoutParams(dp(76), dp(76)))
        page.addView(text("Deff Browser", 24f, primaryText, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        })
        page.addView(text("Versão 1.3.0", 13f, accentCyan, true).apply { gravity = Gravity.CENTER })
        page.addView(text(
            "Navegador Android com separadores, histórico, favoritos, transferências, deteção de multimédia e filtros de proteção configuráveis.",
            13f,
            secondaryText
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, 0)
        })
        showPanel(page, "about")
    }

    // BOTÃO VOLTAR DO ANDROID
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when {
            currentScreen != "web" && currentScreen != "home" -> {
                if (webView.url.isNullOrBlank()) showHome() else {
                    attachActiveWebView()
                    if (!webView.url.isNullOrBlank()) addressBar.setText(webView.url)
                }
            }
            currentScreen == "web" && webView.canGoBack() -> webView.goBack()
            tabs.size > 1 -> closeTab(activeTabIndex)
            currentScreen == "web" -> showHome()
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        tabs.forEach { tab ->
            if (tab.parent is ViewGroup) (tab.parent as ViewGroup).removeView(tab)
            tab.stopLoading()
            tab.destroy()
        }
        tabs.clear()
        super.onDestroy()
    }
}
