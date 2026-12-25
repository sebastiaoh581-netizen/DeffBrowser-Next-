package com.deff.browsera

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.deff.browsera.core.common.BrowserAddressResolver
import com.deff.browsera.engines.security.NavigationSecurityPolicy

/** Chromium private session in an isolated Android process/data directory. */
class PrivateBrowsingActivity : Activity() {
    private var webView: WebView? = null
    private var canGoBack = false
    private lateinit var address: EditText
    private lateinit var back: Button
    private lateinit var forward: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 28) {
            try { WebView.setDataDirectorySuffix("deff_private") } catch (_: IllegalStateException) { }
        }
        window.statusBarColor = Color.rgb(8, 10, 14)
        window.navigationBarColor = Color.rgb(8, 10, 14)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(8, 10, 14)) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(6, 6, 6, 6); setBackgroundColor(Color.rgb(20, 23, 29)) }
        address = EditText(this).apply { hint = "Pesquisar ou introduzir endereço"; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY); imeOptions = EditorInfo.IME_ACTION_GO; setBackgroundColor(Color.rgb(32, 36, 44)); setPadding(10, 2, 10, 2) }
        back = Button(this).apply { text = "‹"; contentDescription = "Voltar"; isEnabled = false; setOnClickListener { webView?.goBack() } }
        forward = Button(this).apply { text = "›"; contentDescription = "Avançar"; isEnabled = false; setOnClickListener { webView?.goForward() } }
        val go = Button(this).apply { text = "Ir"; setOnClickListener { navigate() } }
        val close = Button(this).apply { text = "Fechar"; setOnClickListener { finish() } }
        header.addView(back); header.addView(forward); header.addView(address, LinearLayout.LayoutParams(0, 48, 1f)); header.addView(go); header.addView(close)
        root.addView(header)
        root.addView(TextView(this).apply { text = "Modo privado · armazenamento isolado · sem histórico local"; setTextColor(Color.rgb(190, 205, 230)); textSize = 12f; setPadding(12, 6, 12, 6); setBackgroundColor(Color.rgb(32, 36, 44)) })
        val browser = WebView(this)
        webView = browser
        browser.settings.apply {
            javaScriptEnabled = true; domStorageEnabled = false; databaseEnabled = false
            cacheMode = WebSettings.LOAD_NO_CACHE; saveFormData = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false; allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false; setSupportMultipleWindows(false)
            safeBrowsingEnabled = true
        }
        browser.clearCache(true)
        browser.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url
                if (!NavigationSecurityPolicy.isAllowedWebUrl(target.toString())) {
                    if (target.scheme in setOf("mailto", "tel", "sms", "geo")) try { startActivity(Intent(Intent.ACTION_VIEW, target)) } catch (_: Exception) { }
                    return true
                }
                val source = address.text?.toString()
                if (NavigationSecurityPolicy.requiresRedirectConfirmation(source, target.toString(), request.isRedirect, request.hasGesture(), false)) {
                    runOnUiThread { AlertDialog.Builder(this@PrivateBrowsingActivity).setTitle("Redirecionamento bloqueado")
                        .setMessage("A página tentou abrir outro domínio. Permitir uma vez?")
                        .setNegativeButton("Bloquear", null).setPositiveButton("Permitir") { _, _ -> browser.loadUrl(target.toString()) }.show() }
                    return true
                }
                return false
            }
            override fun onPageFinished(view: WebView, url: String) {
                address.setText(url); canGoBack = view.canGoBack(); back.isEnabled = canGoBack; forward.isEnabled = view.canGoForward()
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        address.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_GO || event?.keyCode == KeyEvent.KEYCODE_ENTER) { navigate(); true } else false
        }
        val initial = intent.getStringExtra(EXTRA_URL)
        if (!initial.isNullOrBlank()) address.setText(initial)
        navigate()
    }

    private fun navigate() {
        val raw = address.text?.toString()?.trim().orEmpty(); if (raw.isBlank()) return
        val target = try { BrowserAddressResolver.resolve(raw) } catch (_: IllegalArgumentException) {
            Toast.makeText(this, "Introduz um endereço ou termo de pesquisa válido.", Toast.LENGTH_SHORT).show(); return
        }
        if (!NavigationSecurityPolicy.isAllowedWebUrl(target)) { Toast.makeText(this, "Apenas endereços HTTP e HTTPS.", Toast.LENGTH_SHORT).show(); return }
        address.setText(target); webView?.loadUrl(target)
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() { if (webView?.canGoBack() == true) webView?.goBack() else finish() }

    override fun onDestroy() {
        webView?.apply { stopLoading(); loadUrl("about:blank"); clearHistory(); clearCache(true); removeAllViews(); destroy() }
        webView = null
        if (isFinishing) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        super.onDestroy()
    }

    companion object { const val EXTRA_URL = "com.deff.browsera.PRIVATE_START_URL" }
}
