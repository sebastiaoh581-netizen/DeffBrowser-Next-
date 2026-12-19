
package com.deff.browser

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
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
import java.net.URL
import java.util.Locale

class MainActivity : Activity() {

    // CORES DO DEFF BROWSER

    private val navy = Color.rgb(7, 13, 28)
    private val panel = Color.rgb(17, 28, 49)
    private val blue = Color.rgb(35, 112, 255)
    private val cyan = Color.rgb(0, 220, 235)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 172, 195)

    // ELEMENTOS PRINCIPAIS

    private lateinit var root: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var menuButton: TextView

    // DADOS DO NAVEGADOR

    private val history = mutableListOf<String>()
    private val favorites = mutableListOf<String>()
    private val capturedMedia = mutableListOf<MediaItem>()

    private var blockPopups = true
    private var blockKnownAds = true

    data class MediaItem(
        val url: String,
        val kind: String,
        val format: String
    )

    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "adservice.google.com",
        "popads.net",
        "popcash.net",
        "propellerads.com"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = navy
        window.navigationBarColor = navy

        buildInterface()
        configureWebView()
        showHome()
    }

    // FERRAMENTAS VISUAIS

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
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
        }
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    // INTERFACE PRINCIPAL

    private fun buildInterface() {

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(navy)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(14), dp(10))
        }

        val logo = TextView(this).apply {
            text = "D"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
            gravity = Gravity.CENTER
            background = rounded(blue, 14)
        }

        header.addView(
            logo,
            LinearLayout.LayoutParams(dp(44), dp(44))
        )

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), 0, 0, 0)
        }

        brand.addView(
            text("DEFF BROWSER", 17f, white, true)
        )

        brand.addView(
            text("SMART CAPTURE & PROTECTION", 9f, cyan, true)
        )

        header.addView(
            brand,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        menuButton = text("⋮", 30f, white).apply {
            gravity = Gravity.CENTER
            setOnClickListener {
                showMainMenu(it)
            }
        }

        header.addView(
            menuButton,
            LinearLayout.LayoutParams(dp(42), dp(44))
        )

        root.addView(header)

        // BARRA DE ENDEREÇO

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(5), dp(12), dp(8))
        }

        addressBar = EditText(this).apply {
            hint = "Pesquisar ou inserir endereço"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(14), 0, dp(10), 0)
            background = rounded(panel, 17)
            imeOptions = EditorInfo.IME_ACTION_GO

            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO) {
                    openAddress()
                    true
                } else {
                    false
                }
            }
        }

        addressRow.addView(
            addressBar,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        val go = text("➜", 22f, white, true).apply {
            gravity = Gravity.CENTER
            background = rounded(blue, 15)
            setOnClickListener {
                openAddress()
            }
        }

        val goParams = LinearLayout.LayoutParams(dp(48), dp(48))
        goParams.marginStart = dp(8)

        addressRow.addView(go, goParams)
        root.addView(addressRow)

        // ÁREA DE CONTEÚDO

        content = FrameLayout(this).apply {
            setBackgroundColor(navy)
        }

        root.addView(
            content,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        setContentView(root)
    }

    // CONFIGURAÇÃO WEBVIEW

    private fun configureWebView() {

        webView = WebView(this)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true

            allowFileAccess = false
            allowContentAccess = false

            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false

            mixedContentMode =
                WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {

                val url = request?.url?.toString() ?: return false

                if (blockKnownAds && isBlockedHost(url)) {
                    return true
                }

                return false
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {

                val url = request?.url?.toString() ?: return null

                if (blockKnownAds && isBlockedHost(url)) {
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        204,
                        "Blocked",
                        emptyMap(),
                        java.io.ByteArrayInputStream(ByteArray(0))
                    )
                }

                return null
            }

            override fun onPageStarted(
                view: WebView?,
                url: String?,
                favicon: android.graphics.Bitmap?
            ) {
                super.onPageStarted(view, url, favicon)

                if (url != null) {
                    addressBar.setText(url)
                }
            }

            override fun onPageFinished(
                view: WebView?,
                url: String?
            ) {
                super.onPageFinished(view, url)

                if (!url.isNullOrBlank() &&
                    !url.startsWith("about:") &&
                    history.lastOrNull() != url
                ) {
                    history.add(url)
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message?
            ): Boolean {

                if (blockPopups) {
                    showMessage("Pop-up bloqueado.")
                }

                return false
            }
        }

        webView.setDownloadListener(
            DownloadListener {
                    url,
                    userAgent,
                    contentDisposition,
                    mimeType,
                    _ ->

                enqueueDownload(
                    url,
                    userAgent,
                    contentDisposition,
                    mimeType
                )
            }
        )
    }

    // BLOQUEIO DE DOMÍNIOS

    private fun isBlockedHost(rawUrl: String): Boolean {
        return try {
            val host = URL(rawUrl).host.lowercase(Locale.ROOT)

            blockedHosts.any {
                host == it || host.endsWith(".$it")
            }
        } catch (_: Exception) {
            false
        }
    }

    // PESQUISA E NAVEGAÇÃO

    private fun openAddress() {

        val value = addressBar.text.toString().trim()

        if (value.isEmpty()) return

        val destination = when {
            value.startsWith("https://") ||
                value.startsWith("http://") -> value

            value.contains(".") &&
                !value.contains(" ") -> "https://$value"

            else -> {
                "https://www.google.com/search?q=" +
                    Uri.encode(value)
            }
        }

        loadPage(destination)
    }

    private fun loadPage(url: String) {

        content.removeAllViews()

        if (webView.parent is ViewGroup) {
            (webView.parent as ViewGroup).removeView(webView)
        }

        content.addView(
            webView,
            FrameLayout.LayoutParams(-1, -1)
        )

        addressBar.setText(url)
        webView.loadUrl(url)
    }

    // PÁGINA INICIAL

    private fun showHome() {

        content.removeAllViews()
        addressBar.setText("")

        val scroll = ScrollView(this)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(26), dp(20), dp(28))
        }

        page.addView(
            text("BEM-VINDO AO", 13f, muted, true)
        )

        page.addView(
            text("DEFF BROWSER", 29f, white, true).apply {
                setPadding(0, dp(5), 0, dp(8))
            }
        )

        page.addView(
            text(
                "Pesquisa, captura e navegação num só lugar.",
                14f,
                muted
            )
        )

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))

            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(blue, Color.rgb(15, 48, 100))
            ).apply {
                cornerRadius = dp(22).toFloat()
            }
        }

        hero.addView(
            text("Explora a Internet.", 21f, white, true)
        )

        hero.addView(
            text(
                "Os conteúdos detetados ficam organizados no Centro de Capturas.",
                13f,
                white
            ).apply {
                setPadding(0, dp(8), 0, 0)
            }
        )

        page.addView(
            hero,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(24)
            }
        )

        page.addView(
            text("ACESSO RÁPIDO", 13f, cyan, true).apply {
                setPadding(0, dp(26), 0, dp(12))
            }
        )

        addCard(
            page,
            "Google",
            "Pesquisar na Internet"
        ) {
            loadPage("https://www.google.com")
        }

        addCard(
            page,
            "YouTube",
            "Abrir o YouTube"
        ) {
            loadPage("https://www.youtube.com")
        }

        addCard(
            page,
            "Centro de Capturas",
            "Ver vídeos, músicas e imagens detetados"
        ) {
            scanMedia()
        }

        addCard(
            page,
            "Proteção",
            "Configurar pop-ups e domínios publicitários"
        ) {
            showProtection()
        }

        scroll.addView(page)

        content.addView(
            scroll,
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    private fun addCard(
        parent: LinearLayout,
        title: String,
        description: String,
        action: () -> Unit
    ) {

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(panel, 16)

            setOnClickListener {
                action()
            }
        }

        card.addView(
            text(title, 15f, white, true)
        )

        card.addView(
            text(description, 12f, muted).apply {
                setPadding(0, dp(5), 0, 0)
            }
        )

        parent.addView(
            card,
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            }
        )
    }

    // MENU PRINCIPAL

    private fun showMainMenu(anchor: View) {

        val popup = PopupMenu(this, anchor)

        val options = listOf(
            "Início",
            "Nova aba",
            "Voltar",
            "Avançar",
            "Atualizar",
            "Adicionar aos favoritos",
            "Histórico",
            "Favoritos",
            "Transferências",
            "Centro de Capturas",
            "Proteção",
            "Definições",
            "Sobre"
        )

        options.forEach {
            popup.menu.add(it)
        }

        popup.setOnMenuItemClickListener { item ->

            when (item.title.toString()) {

                "Início" -> showHome()

                "Nova aba" -> {
                    showHome()
                    showMessage("Página inicial aberta.")
                }

                "Voltar" -> {
                    if (webView.canGoBack()) {
                        webView.goBack()
                    } else {
                        showHome()
                    }
                }

                "Avançar" -> {
                    if (webView.canGoForward()) {
                        webView.goForward()
                    }
                }

                "Atualizar" -> {
                    if (::webView.isInitialized && webView.url != null) {
                        webView.reload()
                    } else {
                        showHome()
                    }
                }

                "Adicionar aos favoritos" -> addFavorite()

                "Histórico" -> {
                    showSimpleList("HISTÓRICO", history)
                }

                "Favoritos" -> {
                    showSimpleList("FAVORITOS", favorites)
                }

                "Transferências" -> showDownloadsInfo()

                "Centro de Capturas" -> scanMedia()

                "Proteção" -> showProtection()

                "Definições" -> showSettings()

                "Sobre" -> showAbout()
            }

            true
        }

        popup.show()
    }

    // FAVORITOS

    private fun addFavorite() {

        val currentUrl = webView.url

        if (currentUrl.isNullOrBlank()) {
            showMessage("Não existe uma página aberta.")
            return
        }

        if (!favorites.contains(currentUrl)) {
            favorites.add(currentUrl)
            showMessage("Adicionado aos favoritos.")
        } else {
            showMessage("Esta página já está nos favoritos.")
        }
    }

    // CAPTURA DE MULTIMÉDIA

    private fun scanMedia() {

        if (!::webView.isInitialized ||
            webView.url.isNullOrBlank()
        ) {
            showCaptureList()
            return
        }

        val script = """
            (function() {
                const found = [];

                const add = (url, kind) => {
                    if (!url) return;

                    try {
                        const absolute =
                            new URL(url, document.baseURI).href;

                        if (!found.some(x => x.url === absolute)) {
                            found.push({
                                url: absolute,
                                kind: kind
                            });
                        }
                    } catch(e) {}
                };

                document.querySelectorAll('video, audio')
                    .forEach(el => {
                        add(
                            el.currentSrc || el.src,
                            el.tagName.toLowerCase()
                        );

                        el.querySelectorAll('source')
                            .forEach(s => {
                                add(
                                    s.src,
                                    el.tagName.toLowerCase()
                                );
                            });
                    });

                document.querySelectorAll('img')
                    .forEach(el => {
                        add(
                            el.currentSrc || el.src,
                            'image'
                        );

                        if (el.srcset) {
                            el.srcset.split(',').forEach(x => {
                                add(
                                    x.trim().split(' ')[0],
                                    'image'
                                );
                            });
                        }
                    });

                document.querySelectorAll('a[href]')
                    .forEach(el => {
                        const u = el.href;

                        if (/\.(mp4|webm|ogv|mp3|m4a|ogg|wav|jpg|jpeg|png|webp|gif)(\?|#|$)/i.test(u)) {
                            add(u, 'file');
                        }
                    });

                return JSON.stringify(found);
            })();
        """.trimIndent()

        webView.evaluateJavascript(script) { result ->

            try {
                val decoded =
                    if (result == null || result == "null") {
                        "[]"
                    } else {
                        org.json.JSONTokener(result)
                            .nextValue()
                            .toString()
                    }

                val array = JSONArray(decoded)

                for (i in 0 until array.length()) {

                    val obj = array.getJSONObject(i)

                    val url = obj.optString("url")
                    val kind = obj.optString("kind")

                    if (url.startsWith("http") &&
                        capturedMedia.none { it.url == url }
                    ) {
                        capturedMedia.add(
                            MediaItem(
                                url,
                                classify(url, kind),
                                extension(url)
                            )
                        )
                    }
                }

            } catch (_: Exception) {
                showMessage("Não foi possível ler alguns conteúdos desta página.")
            }

            showCaptureList()
        }
    }

    private fun classify(
        url: String,
        kind: String
    ): String {

        val ext = extension(url)

        return when {

            kind == "image" ||
                ext in listOf(
                    "jpg", "jpeg", "png",
                    "webp", "gif", "avif"
                ) -> "Imagem"

            ext in listOf(
                "mp3", "m4a", "aac",
                "ogg", "wav", "flac"
            ) -> "Música"

            kind == "video" ||
                ext in listOf(
                    "mp4", "webm", "ogv",
                    "mov", "m4v"
                ) -> "Vídeo"

            else -> "Ficheiro"
        }
    }

    private fun extension(url: String): String {

        val path = try {
            Uri.parse(url).lastPathSegment ?: ""
        } catch (_: Exception) {
            ""
        }

        return path
            .substringAfterLast('.', "desconhecido")
            .substringBefore('?')
            .lowercase(Locale.ROOT)
    }

    // LISTA DE CAPTURAS

    private fun showCaptureList() {

        content.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(20))
        }

        page.addView(
            text("CENTRO DE CAPTURAS", 22f, white, true)
        )

        page.addView(
            text(
                "Conteúdos detetados nesta navegação",
                12f,
                muted
            ).apply {
                setPadding(0, dp(6), 0, dp(16))
            }
        )

        if (capturedMedia.isEmpty()) {

            page.addView(
                text(
                    "Ainda não foram detetados ficheiros de mídia. Abre uma página e tenta novamente.",
                    14f,
                    muted
                )
            )

        } else {

            capturedMedia.asReversed().forEach { item ->

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(13), dp(12), dp(13), dp(12))
                    background = rounded(panel, 14)
                }

                card.addView(
                    text(
                        "${item.kind} • ${item.format}",
                        14f,
                        cyan,
                        true
                    )
                )

                card.addView(
                    text(item.url, 11f, muted).apply {
                        setPadding(0, dp(5), 0, dp(8))
                    }
                )

                val download = text(
                    "TRANSFERIR",
                    12f,
                    white,
                    true
                ).apply {
                    gravity = Gravity.CENTER
                    background = rounded(blue, 10)
                    setPadding(dp(14), dp(9), dp(14), dp(9))

                    setOnClickListener {
                        enqueueDownload(
                            item.url,
                            null,
                            null,
                            null
                        )
                    }
                }

                card.addView(download)

                page.addView(
                    card,
                    LinearLayout.LayoutParams(-1, -2).apply {
                        bottomMargin = dp(9)
                    }
                )
            }
        }

        val scroll = ScrollView(this)
        scroll.addView(page)

        content.addView(
            scroll,
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    // TRANSFERÊNCIAS

    private fun enqueueDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?
    ) {

        try {

            if (!url.startsWith("http://") &&
                !url.startsWith("https://")
            ) {
                showMessage("Este endereço não pode ser transferido.")
                return
            }

            val fileName = URLUtilSafe.fileName(
                url,
                contentDisposition
            )

            val request = DownloadManager.Request(
                Uri.parse(url)
            )

            request.setTitle(fileName)
            request.setDescription("Transferência pelo Deff Browser")

            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )

            request.setDestinationInExternalFilesDir(
                this,
                Environment.DIRECTORY_DOWNLOADS,
                fileName
            )

            if (!mimeType.isNullOrBlank()) {
                request.setMimeType(mimeType)
            }

            if (!userAgent.isNullOrBlank()) {
                request.addRequestHeader(
                    "User-Agent",
                    userAgent
                )
            }

            val cookie =
                CookieManager.getInstance().getCookie(url)

            if (!cookie.isNullOrBlank()) {
                request.addRequestHeader("Cookie", cookie)
            }

            val manager =
                getSystemService(Context.DOWNLOAD_SERVICE)
                    as DownloadManager

            manager.enqueue(request)

            showMessage("Transferência iniciada.")

        } catch (_: Exception) {
            showMessage("Não foi possível iniciar a transferência.")
        }
    }

    private object URLUtilSafe {

        fun fileName(
            url: String,
            disposition: String?
        ): String {

            val fromHeader = disposition
                ?.substringAfter("filename=", "")
                ?.trim('"', ' ', ';')
                ?.takeIf { it.isNotBlank() }

            val fromUrl = Uri.parse(url)
                .lastPathSegment
                ?.takeIf { it.isNotBlank() }

            val candidate =
                fromHeader ?: fromUrl ?: "deff_download"

            return candidate.replace(
                Regex("[^A-Za-z0-9._-]"),
                "_"
            )
        }
    }

    // HISTÓRICO E FAVORITOS

    private fun showSimpleList(
        title: String,
        items: List<String>
    ) {

        content.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(20))
        }

        page.addView(
            text(title, 22f, white, true)
        )

        if (items.isEmpty()) {

            page.addView(
                text(
                    "Ainda não existem elementos para mostrar.",
                    14f,
                    muted
                )
            )

        } else {

            items.asReversed().forEach { item ->

                val entry = text(
                    item,
                    13f,
                    white
                ).apply {

                    setPadding(
                        dp(12),
                        dp(14),
                        dp(12),
                        dp(14)
                    )

                    background = rounded(panel, 12)

                    setOnClickListener {
                        if (item.startsWith("http://") ||
                            item.startsWith("https://")
                        ) {
                            loadPage(item)
                        }
                    }
                }

                page.addView(
                    entry,
                    LinearLayout.LayoutParams(-1, -2).apply {
                        bottomMargin = dp(8)
                    }
                )
            }
        }

        val scroll = ScrollView(this)
        scroll.addView(page)

        content.addView(
            scroll,
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    // INFORMAÇÕES DE TRANSFERÊNCIAS

    private fun showDownloadsInfo() {

        content.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
        }

        page.addView(
            text("TRANSFERÊNCIAS", 22f, white, true)
        )

        page.addView(
            text(
                "Os ficheiros transferidos pelo Deff Browser são guardados na pasta de transferências da aplicação.",
                14f,
                muted
            ).apply {
                setPadding(0, dp(12), 0, dp(16))
            }
        )

        page.addView(
            text(
                "As transferências concluídas também podem aparecer nas notificações do Android.",
                13f,
                cyan
            )
        )

        content.addView(page)
    }

    // PROTEÇÃO

    private fun showProtection() {

        content.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
        }

        page.addView(
            text("CENTRO DE PROTEÇÃO", 22f, white, true)
        )

        page.addView(
            text(
                "Controla as proteções básicas do navegador.",
                13f,
                muted
            ).apply {
                setPadding(0, dp(8), 0, dp(20))
            }
        )

        addCard(
            page,
            if (blockPopups) "Pop-ups: BLOQUEADOS"
            else "Pop-ups: PERMITIDOS",
            "Toque para alterar esta opção."
        ) {
            blockPopups = !blockPopups
            showProtection()
        }

        addCard(
            page,
            if (blockKnownAds) "Bloqueio de domínios: LIGADO"
            else "Bloqueio de domínios: DESLIGADO",
            "Bloqueia alguns domínios publicitários conhecidos."
        ) {
            blockKnownAds = !blockKnownAds
            showProtection()
        }

        page.addView(
            text(
                "Nota: estas proteções são básicas. Não bloqueiam todos os anúncios, redirecionamentos ou janelas de todos os sites.",
                12f,
                muted
            ).apply {
                setPadding(0, dp(18), 0, 0)
            }
        )

        content.addView(
            page,
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    // DEFINIÇÕES

    private fun showSettings() {

        content.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
        }

        page.addView(
            text("DEFINIÇÕES", 22f, white, true)
        )

        page.addView(
            text(
                "Configurações gerais do Deff Browser.",
                13f,
                muted
            ).apply {
                setPadding(0, dp(8), 0, dp(18))
            }
        )

        addCard(
            page,
            "Proteção",
            "Pop-ups e domínios publicitários"
        ) {
            showProtection()
        }

        addCard(
            page,
            "Centro de Capturas",
            "Conteúdos multimédia detetados"
        ) {
            scanMedia()
        }

        addCard(
            page,
            "Limpar histórico",
            "Apagar o histórico desta sessão"
        ) {
            history.clear()
            showMessage("Histórico limpo.")
            showSettings()
        }

        content.addView(
            page,
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    // SOBRE

    private fun showAbout() {

        content.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(40), dp(24), dp(24))
        }

        page.addView(
            text("DEFF BROWSER", 25f, white, true)
        )

        page.addView(
            text("Versão 1.3.0", 15f, cyan, true).apply {
                setPadding(0, dp(10), 0, dp(12))
            }
        )

        page.addView(
            text(
                "Navegação WebView, deteção de conteúdos multimédia e ferramentas básicas de proteção.",
                14f,
                muted
            )
        )

        content.addView(
            page,
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    // BOTÃO VOLTAR DO ANDROID

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {

        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            showHome()
        }
    }

    // LIMPEZA

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }

        super.onDestroy()
    }
}
