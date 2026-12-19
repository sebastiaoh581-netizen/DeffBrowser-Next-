
package com.deff.browser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val navy = Color.rgb(8, 15, 31)
    private val panel = Color.rgb(18, 29, 51)
    private val panelLight = Color.rgb(25, 40, 67)
    private val cyan = Color.rgb(42, 205, 235)
    private val blue = Color.rgb(49, 119, 255)
    private val white = Color.rgb(240, 246, 255)
    private val muted = Color.rgb(145, 163, 190)

    private lateinit var root: LinearLayout
    private lateinit var contentFrame: FrameLayout
    private lateinit var homePanel: ScrollView
    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var progress: ProgressBar
    private lateinit var pageTitle: TextView

    private val history = mutableListOf<String>()
    private val bookmarks = mutableListOf<String>()

    private var currentUrl = ""
    private var showingWebPage = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = navy
        window.navigationBarColor = navy
        window.decorView.systemUiVisibility = 0

        buildInterface()
        configureWebView()
        showHome()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun background(
        color: Int,
        radius: Int = 18,
        strokeColor: Int = Color.TRANSPARENT
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(1), strokeColor)
            }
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
            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(navy)
        }

        setContentView(root)

        // CABEÇALHO
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(15), dp(16), dp(12))
        }

        val logo = TextView(this).apply {
            text = "D"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(blue, cyan)
            ).apply {
                cornerRadius = dp(14).toFloat()
            }
        }

        header.addView(
            logo,
            LinearLayout.LayoutParams(dp(46), dp(46))
        )

        val brandColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }

        brandColumn.addView(
            text("DEFF BROWSER", 17f, white, true)
        )
        brandColumn.addView(
            text("EXPLORE WITHOUT LIMITS", 9f, muted, true)
        )

        header.addView(
            brandColumn,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val menuButton = text("⋮", 30f, white, true).apply {
            gravity = Gravity.CENTER
            setOnClickListener { showMenu(it) }
        }

        header.addView(menuButton, LinearLayout.LayoutParams(dp(38), dp(46)))
        root.addView(header)

        // BARRA DE PESQUISA
        val searchContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(8), 0)
            background = background(panelLight, 18, cyan)
        }

        addressBar = EditText(this).apply {
            hint = "Pesquisar ou escrever endereço..."
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            singleLine = true
            setPadding(dp(4), dp(13), dp(4), dp(13))
            setBackgroundColor(Color.TRANSPARENT)
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI

            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO ||
                    actionId == EditorInfo.IME_ACTION_DONE
                ) {
                    navigateToInput()
                    true
                } else {
                    false
                }
            }
        }

        searchContainer.addView(
            addressBar,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val searchButton = TextView(this).apply {
            text = "⌕"
            textSize = 27f
            setTextColor(cyan)
            gravity = Gravity.CENTER
            setOnClickListener { navigateToInput() }
        }

        searchContainer.addView(
            searchButton,
            LinearLayout.LayoutParams(dp(42), dp(48))
        )

        val searchOuter = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(4), dp(18), dp(12))
        }
        searchOuter.addView(
            searchContainer,
            LinearLayout.LayoutParams(-1, -2)
        )
        root.addView(searchOuter)

        // INDICADOR DE CARREGAMENTO
        progress = ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(navy)
            visibility = View.GONE
        }

        root.addView(
            progress,
            LinearLayout.LayoutParams(-1, dp(3))
        )

        // ÁREA CENTRAL
        contentFrame = FrameLayout(this)

        homePanel = createHomePanel()

        webView = WebView(this).apply {
            visibility = View.GONE
            setBackgroundColor(navy)
        }

        contentFrame.addView(
            homePanel,
            FrameLayout.LayoutParams(-1, -1)
        )

        contentFrame.addView(
            webView,
            FrameLayout.LayoutParams(-1, -1)
        )

        root.addView(
            contentFrame,
            LinearLayout.LayoutParams( -1, 0, 1f)
        )

        // NAVEGAÇÃO INFERIOR
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(8), dp(5), dp(8))
            setBackgroundColor(panel)
        }

        addBottomButton(bottomBar, "‹", "Voltar") {
            if (webView.canGoBack()) webView.goBack()
        }

        addBottomButton(bottomBar, "›", "Avançar") {
            if (webView.canGoForward()) webView.goForward()
        }

        addBottomButton(bottomBar, "⌂", "Início") {
            showHome()
        }

        addBottomButton(bottomBar, "↻", "Atualizar") {
            if (showingWebPage) webView.reload()
        }

        addBottomButton(bottomBar, "☆", "Favorito") {
            addBookmark()
        }

        root.addView(
            bottomBar,
            LinearLayout.LayoutParams(-1, dp(62))
        )
    }

    private fun addBottomButton(
        bar: LinearLayout,
        symbol: String,
        label: String,
        action: () -> Unit
    ) {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setOnClickListener { action() }
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }

        column.addView(
            text(symbol, 23f, cyan, true).apply {
                gravity = Gravity.CENTER
            }
        )

        column.addView(
            text(label, 9f, muted).apply {
                gravity = Gravity.CENTER
            }
        )

        bar.addView(
            column,
            LinearLayout.LayoutParams(0, -1, 1f)
        )
    }

    private fun createHomePanel(): ScrollView {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(navy)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(30))
        }

        // BOAS-VINDAS
        content.addView(
            text("O teu mundo.", 30f, white, true)
        )

        content.addView(
            text("A tua navegação.", 30f, cyan, true)
        )

        val subtitle = text(
            "Descobre a internet com o Deff Browser.",
            13f,
            muted
        )

        val subtitleParams = LinearLayout.LayoutParams(-1, -2)
        subtitleParams.topMargin = dp(9)
        content.addView(subtitle, subtitleParams)

        // CARTÃO DE DESTAQUE
        val feature = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(17), dp(18), dp(17))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(23, 66, 117),
                    Color.rgb(17, 35, 65)
                )
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(45, 107, 158))
            }
        }

        val featureLabel = text("DEFF EXPERIENCE", 10f, cyan, true)
        feature.addView(featureLabel)

        val featureTitle = text(
            "Explora novas possibilidades.",
            19f,
            white,
            true
        )

        val featureTitleParams = LinearLayout.LayoutParams(-1, -2)
        featureTitleParams.topMargin = dp(9)
        feature.addView(featureTitle, featureTitleParams)

        val featureDescription = text(
            "Tudo começa com uma pesquisa.",
            12f,
            muted
        )

        val descriptionParams = LinearLayout.LayoutParams(-1, -2)
        descriptionParams.topMargin = dp(5)
        feature.addView(featureDescription, descriptionParams)

        val featureParams = LinearLayout.LayoutParams(-1, -2)
        featureParams.topMargin = dp(25)
        content.addView(feature, featureParams)

        // ATALHOS
        val shortcutHeading = text(
            "Acesso rápido",
            18f,
            white,
            true
        )

        val headingParams = LinearLayout.LayoutParams(-1, -2)
        headingParams.topMargin = dp(28)
        content.addView(shortcutHeading, headingParams)

        val shortcutScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }

        val shortcutRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        addShortcut(shortcutRow, "G", "Google", "https://www.google.com")
        addShortcut(shortcutRow, "Y", "YouTube", "https://www.youtube.com")
        addShortcut(shortcutRow, "W", "Wikipedia", "https://www.wikipedia.org")
        addShortcut(shortcutRow, "N", "Notícias", "https://news.google.com")

        shortcutScroll.addView(shortcutRow)

        val shortcutParams = LinearLayout.LayoutParams(-1, dp(105))
        shortcutParams.topMargin = dp(14)
        content.addView(shortcutScroll, shortcutParams)

        // SECÇÃO DESCOBRIR
        val discoverHeading = text(
            "Descobrir",
            18f,
            white,
            true
        )

        val discoverParams = LinearLayout.LayoutParams(-1, -2)
        discoverParams.topMargin = dp(25)
        content.addView(discoverHeading, discoverParams)

        addDiscoverCard(
            content,
            "⌕",
            "Pesquisar na Web",
            "Encontra informação e novos conteúdos."
        ) {
            addressBar.requestFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE)
                as InputMethodManager
            imm.showSoftInput(addressBar, InputMethodManager.SHOW_IMPLICIT)
        }

        addDiscoverCard(
            content,
            "☆",
            "Os teus favoritos",
            "Acede aos sites que guardaste."
        ) {
            showBookmarks()
        }

        addDiscoverCard(
            content,
            "◷",
            "Histórico",
            "Consulta as páginas visitadas."
        ) {
            showHistory()
        }

        scroll.addView(content)
        return scroll
    }

    private fun addShortcut(
        row: LinearLayout,
        symbol: String,
        label: String,
        url: String
    ) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(7), dp(9), dp(7))
            setOnClickListener { loadUrl(url) }
        }

        val icon = TextView(this).apply {
            text = symbol
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            gravity = Gravity.CENTER
            background = background(panelLight, 17)
        }

        item.addView(icon, LinearLayout.LayoutParams(dp(57), dp(57)))

        val name = text(label, 10f, white, true).apply {
            gravity = Gravity.CENTER
        }

        val nameParams = LinearLayout.LayoutParams(-1, -2)
        nameParams.topMargin = dp(7)
        item.addView(name, nameParams)

        row.addView(
            item,
            LinearLayout.LayoutParams(dp(83), -1)
        )
    }

    private fun addDiscoverCard(
        parent: LinearLayout,
        symbol: String,
        title: String,
        description: String,
        action: () -> Unit
    ) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = background(panel, 16)
            setOnClickListener { action() }
        }

        val icon = text(symbol, 25f, cyan, true).apply {
            gravity = Gravity.CENTER
        }

        card.addView(icon, LinearLayout.LayoutParams(dp(43), dp(43)))

        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }

        details.addView(text(title, 14f, white, true))
        details.addView(text(description, 11f, muted))

        card.addView(
            details,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val params = LinearLayout.LayoutParams(-1, -2)
        params.topMargin = dp(10)
        parent.addView(card, params)
    }

    private fun configureWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode =
                android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                return false
            }

            override fun onPageStarted(
                view: WebView?,
                url: String?,
                favicon: android.graphics.Bitmap?
            ) {
                super.onPageStarted(view, url, favicon)
                progress.visibility = View.VISIBLE
                progress.progress = 0

                if (url != null) {
                    currentUrl = url
                    addressBar.setText(url)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                progress.visibility = View.GONE

                if (url != null) {
                    currentUrl = url
                    addressBar.setText(url)
                    if (history.lastOrNull() != url) {
                        history.add(url)
                    }
                }

                pageTitle.text = view?.title ?: "Deff Browser"
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                super.onReceivedError(view, request, error)

                if (request?.isForMainFrame == true) {
                    progress.visibility = View.GONE
                    Toast.makeText(
                        this@MainActivity,
                        "Não foi possível carregar esta página.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility =
                    if (newProgress < 100) View.VISIBLE else View.GONE
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    pageTitle.text = title
                }
            }
        }
    }

    private fun navigateToInput() {
        val query = addressBar.text.toString().trim()
        if (query.isNotEmpty()) {
            loadUrl(resolveAddress(query))
        }
    }

    private fun resolveAddress(value: String): String {
        if (value.startsWith("https://") || value.startsWith("http://")) {
            return value
        }

        if (value.contains(" ") || !value.contains(".")) {
            return "https://www.google.com/search?q=" +
                Uri.encode(value)
        }

        return "https://$value"
    }

    private fun loadUrl(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return

        showingWebPage = true
        homePanel.visibility = View.GONE
        webView.visibility = View.VISIBLE

        currentUrl = cleanUrl
        addressBar.setText(cleanUrl)

        val imm = getSystemService(Context.INPUT_METHOD_SERVICE)
            as InputMethodManager
        imm.hideSoftInputFromWindow(addressBar.windowToken, 0)

      
