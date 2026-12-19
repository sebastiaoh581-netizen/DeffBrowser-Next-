
package com.deff.browser

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import android.text.InputType
import android.net.Uri

class MainActivity : Activity() {
    private val bg = Color.rgb(11, 18, 34)
    private val surface = Color.rgb(25, 37, 62)
    private val surface2 = Color.rgb(32, 47, 76)
    private val cyan = Color.rgb(53, 189, 242)
    private val white = Color.rgb(245, 248, 255)
    private val muted = Color.rgb(166, 182, 207)

    private lateinit var root: LinearLayout
    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var homeSearch: EditText
    private lateinit var home: ScrollView
    private lateinit var browserBar: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var pageTitle: TextView
    private var currentUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildApp()
        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState)
            if (!web.url.isNullOrBlank()) showBrowser() else showHome()
        } else showHome()
    }

    private fun buildApp() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        browserBar = buildBrowserBar()
        root.addView(browserBar)

        web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    currentUrl = url
                    if (!url.isNullOrBlank()) address.setText(url)
                    pageTitle.text = "A carregar…"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    currentUrl = url
                    if (!url.isNullOrBlank()) address.setText(url)
                    pageTitle.text = view?.title?.takeIf { it.isNotBlank() } ?: "Página aberta"
                }
            }
            webChromeClient = WebChromeClient()
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        home = buildHome()
        root.addView(home, LinearLayout.LayoutParams(-1, 0, 1f))
        bottomBar = buildBottomBar()
        root.addView(bottomBar)
        setContentView(root)
    }

    private fun buildBrowserBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(bg)
            visibility = View.GONE
        }
        address = EditText(this).apply {
            hint = "Pesquisar ou escrever endereço"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            singleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(dp(14), 0, dp(10), 0)
            background = rounded(surface, 16)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_SEARCH) {
                    navigate(address.text.toString())
                    true
                } else false
            }
        }
        bar.addView(address, LinearLayout.LayoutParams(0, dp(48), 1f))
        bar.addView(actionButton("↻") { web.reload() }, LinearLayout.LayoutParams(dp(46), dp(46)))
        bar.addView(actionButton("⋮") { showBrowserMenu() }, LinearLayout.LayoutParams(dp(46), dp(46)))
        return bar
    }

    private fun buildHome(): ScrollView {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(28))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandMark = TextView(this).apply {
            text = "D"
            textSize = 25f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(bg)
            background = rounded(cyan, 15)
        }
        header.addView(brandMark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        brandText.addView(label("DEFF BROWSER", 16f, white, true))
        brandText.addView(label("Navegação simples. Mais controlo.", 11f, muted, false))
        header.addView(brandText, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(actionButton("⚙") { showSettings() }, LinearLayout.LayoutParams(dp(46), dp(46)))
        content.addView(header)

        val welcome = label("A tua próxima janela para a internet.", 25f, white, true).apply {
            setPadding(0, dp(34), 0, dp(8))
        }
        content.addView(welcome)
        content.addView(label("Pesquisa, explora e organiza a tua navegação num só lugar.", 14f, muted, false))

        homeSearch = EditText(this).apply {
            hint = "Pesquisar ou inserir endereço"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 15f
            singleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(dp(16), 0, dp(16), 0)
            background = rounded(surface2, 17)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_SEARCH) {
                    navigate(homeSearch.text.toString())
                    true
                } else false
            }
        }
        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(24), 0, dp(28))
        }
        searchRow.addView(homeSearch, LinearLayout.LayoutParams(0, dp(54), 1f))
        searchRow.addView(primaryButton("Ir") { navigate(homeSearch.text.toString()) }, LinearLayout.LayoutParams(dp(66), dp(54)).apply {
            leftMargin = dp(8)
        })
        content.addView(searchRow)

        content.addView(sectionTitle("ACESSO RÁPIDO"))
        val shortcuts = listOf(
            Triple("G", "Google", "https://www.google.com"),
            Triple("▶", "YouTube", "https://www.youtube.com"),
            Triple("W", "Wikipedia", "https://www.wikipedia.org"),
            Triple("N", "Notícias", "https://news.google.com")
        )
        for (rowIndex in 0..1) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (column in 0..1) {
                val item = shortcuts[rowIndex * 2 + column]
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(10), dp(12))
                    background = rounded(surface, 16)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { navigate(item.third) }
                }
                val symbol = TextView(this).apply {
                    text = item.first
                    textSize = 17f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(cyan)
                    background = rounded(bg, 11)
                }
                tile.addView(symbol, LinearLayout.LayoutParams(dp(36), dp(36)))
                tile.addView(label(item.second, 13f, white, true).apply {
                    setPadding(dp(10), 0, 0, 0)
                })
                row.addView(tile, LinearLayout.LayoutParams(0, dp(62), 1f).apply {
                    if (column == 1) leftMargin = dp(9)
                })
            }
            content.addView(row)
            if (rowIndex == 0) content.addView(Space(this), LinearLayout.LayoutParams(1, dp(9)))
        }

        val toolsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(surface, 18)
        }
        toolsCard.addView(label("FERRAMENTAS DE NAVEGAÇÃO", 11f, cyan, true))
        toolsCard.addView(label("Histórico, favoritos e transferências", 15f, white, true).apply {
            setPadding(0, dp(8), 0, dp(5))
        })
        toolsCard.addView(label("Os teus controlos ficam reunidos num único menu.", 12f, muted, false))
        toolsCard.setOnClickListener { showBrowserMenu() }
        toolsCard.isClickable = true
        content.addView(toolsCard, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(24)
        })

        content.addView(label("DEFF BROWSER  •  VERSÃO 1.2", 10f, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(30), 0, 0)
        })
        return ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            isFocusableInTouchMode = true
            addView(content)
        }
    }

    private fun buildBottomBar(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(bg)
            visibility = View.GONE
            addView(bottomItem("‹", "Voltar") {
                if (web.canGoBack()) web.goBack()
            })
            addView(bottomItem("›", "Avançar") {
                if (web.canGoForward()) web.goForward()
            })
            addView(bottomItem("⌂", "Início") { showHome() })
            addView(bottomItem("▢", "Separadores") {
                Toast.makeText(this@MainActivity, "Gestor de separadores será integrado na próxima etapa.", Toast.LENGTH_SHORT).show()
            })
        }
    }

    private fun bottomItem(icon: String, caption: String, click: () -> Unit): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(4), dp(12), dp(4))
            setOnClickListener { click() }
        }
        box.addView(label(icon, 23f, cyan, true).apply {
            gravity = Gravity.CENTER
        })
        box.addView(label(caption, 10f, muted, false).apply {
            gravity = Gravity.CENTER
        })
        return box
    }

    private fun actionButton(text: String, click: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        textSize = 22f
        gravity = Gravity.CENTER
        setTextColor(cyan)
        background = rounded(surface, 14)
        setOnClickListener { click() }
    }

    private fun primaryButton(text: String, click: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        textSize = 15f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setTextColor(bg)
        background = rounded(cyan, 16)
        setOnClickListener { click() }
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean): TextView = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun sectionTitle(text: String) = label(text, 11f, muted, true).apply {
        letterSpacing = 0.13f
        setPadding(0, 0, 0, dp(12))
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun navigate(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        val target = when {
            input.startsWith("https://", true) || input.startsWith("http://", true) -> input
            input.contains('.') && !input.contains(' ') -> "https://$input"
            else -> "https://www.google.com/search?q=${Uri.encode(input)}"
        }
        showBrowser()
        web.loadUrl(target)
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(if (::address.isInitialized) address.windowToken else homeSearch.windowToken, 0)
    }

    private fun showBrowser() {
        home.visibility = View.GONE
        web.visibility = View.VISIBLE
        browserBar.visibility = View.VISIBLE
        bottomBar.visibility = View.VISIBLE
    }

    private fun showHome() {
        web.visibility = View.GONE
        home.visibility = View.VISIBLE
        browserBar.visibility = View.GONE
        bottomBar.visibility = View.GONE
        home.requestFocus()
    }

    private fun showBrowserMenu() {
        val options = arrayOf(
            "Página inicial",
            "Recarregar página",
            "Histórico",
            "Favoritos",
            "Transferências",
            "Definições",
            "Sobre o Deff Browser"
        )
        android.app.AlertDialog.Builder(this)
            .setTitle("Menu Deff")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showHome()
                    1 -> web.reload()
                    2, 3, 4 -> Toast.makeText(this, "Esta secção será integrada na próxima etapa.", Toast.LENGTH_SHORT).show()
                    5 -> showSettings()
                    6 -> android.app.AlertDialog.Builder(this)
                        .setTitle("Deff Browser")
                        .setMessage("Versão 1.2.0\nNavegador Android em desenvolvimento.")
                        .setPositiveButton("OK", null)
                        .show()
                }
            }.show()
    }

    private fun showSettings() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Definições")
            .setMessage("Deff Browser 1.2.0\n\nA interface e a base do navegador foram reconstruídas. Histórico, favoritos, separadores e gestor avançado de transferências serão integrados nas próximas etapas.")
            .setPositiveButton("Fechar", null)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        web.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        when {
            web.visibility == View.VISIBLE && web.canGoBack() -> web.goBack()
            web.visibility == View.VISIBLE -> showHome()
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
