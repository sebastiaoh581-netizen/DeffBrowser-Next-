package com.deff.browsera

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.graphics.Color
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.net.Uri
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView

/** GeckoView private session; isolated from normal browser sessions and history. */
class PrivateBrowsingActivity : Activity() {
    private var session: GeckoSession? = null
    private var canGoBack = false
    private lateinit var geckoView: GeckoView
    private lateinit var address: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(15, 17, 21)
        window.navigationBarColor = Color.rgb(15, 17, 21)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(15, 17, 21)) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(6, 6, 6, 6); setBackgroundColor(Color.rgb(26, 29, 36)) }
        address = EditText(this).apply { hint = "Pesquisar ou introduzir endereço"; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY); imeOptions = EditorInfo.IME_ACTION_GO; setBackgroundColor(Color.rgb(34, 38, 47)); setPadding(10, 2, 10, 2) }
        val back = Button(this).apply { text = "‹"; contentDescription = "Voltar"; isEnabled = false; setOnClickListener { session?.goBack() } }
        val forward = Button(this).apply { text = "›"; contentDescription = "Avançar"; isEnabled = false; setOnClickListener { session?.goForward() } }
        val go = Button(this).apply { text = "Ir"; setOnClickListener { navigate() } }
        val close = Button(this).apply { text = "Fechar"; setOnClickListener { finish() } }
        header.addView(back); header.addView(forward); header.addView(address, LinearLayout.LayoutParams(0, 48, 1f)); header.addView(go); header.addView(close)
        root.addView(header)
        root.addView(TextView(this).apply { text = "Modo privado · cookies e armazenamento isolados · sem histórico local"; setTextColor(Color.rgb(190, 205, 230)); textSize = 12f; setPadding(12, 6, 12, 6); setBackgroundColor(Color.rgb(34, 38, 47)) })
        geckoView = GeckoView(this)
        root.addView(geckoView, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        try {
            val rt = DeffGeckoRuntime.get(this)
            val settings = GeckoSessionSettings.Builder().usePrivateMode(true).useTrackingProtection(true).build()
            val privateSession = GeckoSession(settings); session = privateSession
            privateSession.navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) { this@PrivateBrowsingActivity.canGoBack = canGoBack; back.isEnabled = canGoBack }
                override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) { forward.isEnabled = canGoForward }
                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean
                ) { if (!url.isNullOrBlank()) address.setText(url) }
                override fun onLoadRequest(
                    session: GeckoSession,
                    request: GeckoSession.NavigationDelegate.LoadRequest
                ): GeckoResult<AllowOrDeny> {
                    val target = Uri.parse(request.uri)
                    val scheme = target.scheme?.lowercase().orEmpty()
                    if (scheme !in setOf("http", "https")) {
                        if (scheme in setOf("mailto", "tel", "sms", "geo")) {
                            try { startActivity(Intent(Intent.ACTION_VIEW, target)) } catch (_: Exception) { }
                        }
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                    val source = request.triggerUri ?: if (request.isRedirect) address.text?.toString() else null
                    val from = try { Uri.parse(source.orEmpty()).host } catch (_: Exception) { null }
                    val to = target.host
                    val automaticCrossDomain = from != null && to != null && !from.equals(to, true) &&
                        (request.isRedirect || (!request.hasUserGesture && !request.isDirectNavigation))
                    if (automaticCrossDomain) {
                        runOnUiThread {
                            AlertDialog.Builder(this@PrivateBrowsingActivity)
                                .setTitle("Redirecionamento bloqueado")
                                .setMessage("A página tentou mudar de domínio: $from → $to. Permitir uma vez?")
                                .setNegativeButton("Bloquear", null)
                                .setPositiveButton("Permitir uma vez") { _, _ -> privateSession.loadUri(target.toString()) }
                                .show()
                        }
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }
            }
            geckoView.setSession(privateSession); privateSession.open(rt)
            address.setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_GO || event?.keyCode == KeyEvent.KEYCODE_ENTER) { navigate(); true } else false
            }
            val initial = intent.getStringExtra(EXTRA_URL)
            if (!initial.isNullOrBlank()) address.setText(initial)
            navigate()
        } catch (error: Exception) {
            Toast.makeText(this, "Falha ao iniciar GeckoView: ${error.localizedMessage}", Toast.LENGTH_LONG).show(); finish()
        }
    }

    private fun navigate() {
        val raw = address.text?.toString()?.trim().orEmpty(); if (raw.isBlank()) return
        val target = when {
            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
            raw.contains(' ') || !raw.contains('.') -> "https://www.google.com/search?q=" + android.net.Uri.encode(raw)
            else -> "https://$raw"
        }
        val uri = android.net.Uri.parse(target)
        if (uri.scheme != "https" && uri.scheme != "http") { Toast.makeText(this, "Apenas endereços HTTP e HTTPS.", Toast.LENGTH_SHORT).show(); return }
        address.setText(target); session?.loadUri(target)
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() { if (canGoBack) session?.goBack() else finish() }

    override fun onDestroy() {
        // Private browsing data is held by this private session; close it on exit.
        try { geckoView.releaseSession() } catch (_: Exception) { }
        try { session?.close() } catch (_: Exception) { }
        session = null
        // Runtime is process-scoped and shared with normal tabs; only this private session closes.
        super.onDestroy()
    }

    companion object { const val EXTRA_URL = "com.deff.browsera.PRIVATE_START_URL" }
}
