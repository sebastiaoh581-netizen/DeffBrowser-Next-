
package com.deff.browser

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val navy = Color.rgb(8, 14, 30)
    private val panel = Color.rgb(17, 27, 48)
    private val blue = Color.rgb(35, 112, 255)
    private val cyan = Color.rgb(0, 220, 235)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 172, 195)

    private lateinit var root: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var progressBar: ProgressBar

    private val history = mutableListOf<String>()
    private val favorites = mutableListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        configureWebView()
        showHome()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun makeText(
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

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(navy)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(12))
        }

        val logo = TextView(this).apply {
            text = "D"
            textSize = 25f
            setTextColor(white)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(blue, 14)
        }

        header.addView(
            logo,
            LinearLayout.LayoutParams(dp(44), dp(44))
        )

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }

        brand.addView(makeText("DEFF BROWSER", 17f, white, true))
        brand.addView(makeText("EXPLORE WITHOUT LIMITS", 9f, cyan, true))

        header.addView(
            brand,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val menuButton = makeText("⋮", 30f, white).apply {
            gravity = Gravity.CENTER
            setOnClickListener { showMenu(it) }
        }

        header.addView(menuButton, LinearLayout.LayoutParams(dp(35), dp(45)))
        root.addView(header)

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(7), dp(12), dp(7))
        }

        addressBar = EditText(this).apply {
            hint = "Pesquisar ou inserir endereço"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(14), 0, dp(10), 0)
            background = rounded(panel, 18)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, _, _ ->
                openAddress()
                true
            }
        }

        addressRow.addView(
            addressBar,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        val searchButton = makeText("➜", 22f, white, true).apply {
            gravity = Gravity.CENTER
            background = rounded(blue, 16)
            setOnClickListener { openAddress() }
        }

        val searchParams = LinearLayout.LayoutParams(dp(48), dp(48))
        searchParams.marginStart = dp(8)
        addressRow.addView(searchButton, searchParams)

        root.addView(addressRow)

        progressBar = ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(cyan)
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(navy)
        }

        root.addView(
            progressBar,
            LinearLayout.LayoutParams(-1, dp(3))
        )

        content = FrameLayout(this).apply {
            setBackgroundColor(navy)
        }

        root.addView(
            content,
            LinearLayout.LayoutParams( -1, 0, 1f)
        )

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(8), dp(5), dp(8))
            setBackgroundColor(panel)
        }

        addBottomButton(bottom, "‹", "Voltar") {
            if (webView.canGoBack()) webView.goBack()
        }

        addBottomButton(bottom, "›", "Avançar") {
            if (webView.canGoForward()) webView.goForward()
        }

        addBottomButton(bottom, "⌂", "Início") {
            showHome()
        }

        addBottomButton(bottom, "↻", "Atualizar") {
            if (webView.visibility == View.VISIBLE) {
                webView.reload()
            } else {
                showHome()
            }
        }

        addBottomButton(bottom, "☆", "Guardar") {
            saveFavorite()
        }

        root.addView(bottom)
        setContentView(root)
    }

    private fun addBottomButton(
        parent: LinearLayout,
        symbol: String,
        label: String,
        action: () -> Unit
    ) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setOnClickListener { action() }
            setPadding(0, dp(3), 0, dp(3))
        }

        item.addView(
            makeText(symbol, 23f, cyan, true).apply {
                gravity = Gravity.CENTER
            }
        )

        item.addView(
            makeText(label, 10f, muted).apply {
                gravity = Gravity.CENTER
            }
        )

        parent.addView(
            item,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
    }

    private fun configureWebView() {
        webView = WebView(this)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            allowFileAccess = false
            allowContentAccess = false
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
                progressBar.visibility = View.VISIBLE
                if (url != null) addressBar.setText(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                progressBar.visibility = View.GONE

                if (!url.isNullOrBlank() && !url.startsWith("about:")) {
                    if (history.lastOrNull() != url) {
                        history.add(url)
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, progress: Int) {
                progressBar.progress = progress
                progressBar.visibility =
                    if (progress < 100) View.VISIBLE else View.GONE
            }
        }
    }

    private fun showHome() {
        content.removeAllViews()
        addressBar.setText("")
        progressBar.visibility = View.GONE

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(navy)
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(25), dp(20), dp(30))
        }

        page.addView(makeText("BEM-VINDO AO", 13f, muted, true))

        page.addView(
            makeText("DEFF BROWSER", 29f, white, true).apply {
                setPadding(0, dp(5), 0, dp(8))
            }
        )

        page.addView(
            makeText(
                "A tua próxima experiência de navegação começa aqui.",
                14f,
                muted
            )
        )

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(blue, Color.rgb(15, 48, 100))
            ).apply {
                cornerRadius = dp(22).toFloat()
            }
        }

        val heroTitle = makeText("Descobre. Pesquisa. Explora.", 20f, white, true)
        hero.addView(heroTitle)

        val heroText = makeText(
            "Um espaço simples e moderno para encontrares o que procuras.",
            13f,
            white
        )

        val heroTextParams = LinearLayout.LayoutParams(-1, -2)
        heroTextParams.topMargin = dp(10)
        hero.addView(heroText, heroTextParams)

        page.addView(
            hero,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(25)
            }
        )

        page.addView(
            makeText("ACESSO RÁPIDO", 13f, cyan, true).apply {
                setPadding(0, dp(28), 0, dp(14))
            }
        )

        val shortcuts = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        addShortcut(shortcuts, "G", "Google", "https://www.google.com")
        addShortcut(shortcuts, "▶", "YouTube", "https://www.youtube.com")
        addShortcut(shortcuts, "W", "Wikipedia", "https://www.wikipedia.org")
        addShortcut(shortcuts, "N", "Notícias", "https://news.google.com")

        page.addView(shortcuts)

        page.addView(
            makeText("A TUA NAVEGAÇÃO", 13f, cyan, true).apply {
                setPadding(0, dp(30), 0, dp(14))
            }
        )

        addHomeCard(
            page,
            "⌕  Pesquisa inteligente",
            "Encontra páginas e conteúdos na Internet."
        ) {
            addressBar.setText("")
            addressBar.requestFocus()
            val keyboard = getSystemService(INPUT_METHOD_SERVICE)
                    as android.view.inputmethod.InputMethodManager
            keyboard.showSoftInput(
                addressBar,
                android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT
            )
        }

        addHomeCard(
            page,
            "☆  Favoritos",
            "Acede às páginas que guardaste."
        ) {
            showFavorites()
        }

        addHomeCard(
            page,
            "◷  Histórico",
            "Consulta as páginas visitadas."
        ) {
            showHistory()
        }

        scroll.addView(page)
        content.addView(
            scroll,
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    private fun addShortcut(
        parent: LinearLayout,
        symbol: String,
        label: String,
        url: String
    ) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setOnClickListener { loadPage(url) }
        }

        val circle = TextView(this).apply {
            text = symbol
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
            gravity = Gravity.CENTER
            background = rounded(panel, 18)
        }

        item.addView(circle, LinearLayout.LayoutParams(dp(52), dp(52)))

        item.addView(
            makeText(label, 10f, muted).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(7), 0, 0)
            }
        )

        parent.addView(
            item,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
    }

    private fun addHomeCard(
        parent: LinearLayout,
        title: String,
        description: String,
        action: () -> Unit
    ) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(panel, 17)
            setOnClickListener { action() }
        }

        card.addView(makeText(title, 15f, white, true))

        val detail = makeText(description, 12f, muted)
        val params = LinearLayout.LayoutParams(-1, -2)
        params.topMargin = dp(6)
        card.addView(detail, params)

        val cardParams = LinearLayout.LayoutParams(-1, -2)
        cardParams.bottomMargin = dp(10)
        parent.addView(card, cardParams)
    }

    private fun openAddress() {
        val value = addressBar.text.toString().trim()

        if (value.isEmpty()) return

        val destination = if (
            value.startsWith("https://") ||
            value.startsWith("http://")
        ) {
            value
        } else if (
            value.contains(".") && !value.contains(" ")
        ) {
            "https://$value"
        } else {
            "https://www.google.com/search?q=" +
                android.net.Uri.encode(value)
        }

        loadPage(destination)
    }

    private fun loadPage(url: String) {
        content.removeAllViews()
        content.addView(
            webView,
            FrameLayout.LayoutParams(-1, -1)
        )
        webView.visibility = View.VISIBLE
        webView.loadUrl(url)
        addressBar.setText(url)
    }

    private fun saveFavorite() {
        val url = webView.url

        if (url.isNullOrBlank() || url == "about:blank") {
            Toast.makeText(
                this,
                "Abre uma página primeiro.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (!favorites.contains(url)) {
            favorites.add(url)
        }

        Toast.makeText(
            this,
            "Página guardada nos favoritos.",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun showFavorites() {
        showListPage("FAVORITOS", favorites)
    }

    private fun showHistory() {
        showListPage("HISTÓRICO", history)
    }

    private fun showListPage(title: String, items: List<String>) {
        content.removeAllViews()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(20))
        }

        page.addView(makeText(title, 23f, white, true))

        if (items.isEmpty()) {
            page.addView(
                makeText(
                    "Ainda não existem páginas nesta lista.",
                    14f,
                    muted
                ).apply {
                    setPadding(0, dp(18), 0, 0)
                }
            )
        } else {
            items.asReversed().forEach { url ->
                addHomeCard(page, url, "Toca para abrir esta página.") {
                    loadPage(url)
                }
            }
        }

        content.addView(
            ScrollView(this).apply {
                addView(page)
            },
            FrameLayout.LayoutParams(-1, -1)
        )
    }

    private fun showMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)

        popup.menu.add("Início")
        popup.menu.add("Favoritos")
        popup.menu.add("Histórico")
        popup.menu.add("Guardar página")
        popup.menu.add("Sobre o Deff Browser")

        popup.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "Início" -> showHome()
                "Favoritos" -> showFavorites()
                "Histórico" -> showHistory()
                "Guardar página" -> saveFavorite()
                "Sobre o Deff Browser" -> {
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Deff Browser")
                        .setMessage(
                            "Deff Browser 1.2.0\n\n" +
                            "Uma experiência de navegação moderna."
                        )
                        .setPositiveButton("OK", null)
                        .show()
                }
            }
            true
        }

        popup.show()
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            showHome()
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
