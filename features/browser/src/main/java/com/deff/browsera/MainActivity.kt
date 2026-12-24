package com.deff.browsera

import com.deff.browsera.core.common.BrowserAddressResolver
import com.deff.browsera.core.storage.BrowserPreferenceStore
import com.deff.browsera.engines.adblock.HostBlocker
import com.deff.browsera.engines.media.MediaClassifier
import com.deff.browsera.engines.media.MediaCaptureCoordinator
import com.deff.browsera.engines.media.MediaCaptureEngine
import com.deff.browsera.engines.media.MediaCaptureEngineRouter

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.text.InputType
import android.speech.RecognizerIntent
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebResponse
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : Activity() {

    // DEFF BROWSER — PALETA E ESTADO
    private val backgroundColor = Color.rgb(15, 17, 21)
    private val surfaceColor = Color.rgb(26, 29, 36)
    private val surfaceRaised = Color.rgb(34, 38, 47)
    private val accentBlue = Color.rgb(45, 125, 255)
    private val accentCyan = Color.rgb(45, 125, 255)
    private val primaryText = Color.rgb(244, 247, 252)
    private val secondaryText = Color.rgb(154, 160, 174)
    private val dividerColor = Color.rgb(55, 59, 69)
    private val maxOpenTabs = 6

    private lateinit var root: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var pageProgress: ProgressBar
    private lateinit var addressBar: EditText
    private lateinit var tabsButton: TextView
    private lateinit var menuButton: TextView
    private lateinit var activeGeckoTab: GeckoBrowserTab
    private lateinit var geckoRuntime: GeckoRuntime
    private var deffExtension: WebExtension? = null
    private val tabs = mutableListOf<GeckoBrowserTab>()
    private var activeTabIndex = 0
    private var currentScreen = "home"
    private var captureFilter = "Todos"
    private var autoMediaScan = false
    private var toolbarAtBottom = false
    private var readerOriginalUrl: String? = null
    private var fullscreenGeckoTab: GeckoBrowserTab? = null
    private var originalSystemUiVisibility = 0
    private var pendingReaderTab: GeckoBrowserTab? = null
    private var webTextZoom = 100

    private val history = mutableListOf<String>()
    private val historyTimestamps = mutableMapOf<String, Long>()
    private val favorites = mutableListOf<String>()
    private val capturedMedia = mutableListOf<MediaItem>()
    private val captureCoordinator = MediaCaptureCoordinator()
    private val captureSaveRunnable = Runnable { saveCapturedMedia() }
    private val captureUiRefreshRunnable = Runnable {
        if (currentScreen == "captures") showCaptureList()
    }
    private val downloadIds = mutableListOf<Long>()
    private val resumableTransfers by lazy {
        ResumableTransferManager(this).also { manager ->
            manager.onChanged = { runOnUiThread { if (currentScreen == "downloads") showDownloadsInfo() } }
        }
    }
    private val customBlockedHosts = java.util.concurrent.ConcurrentSkipListSet<String>()
    private val customJavaScriptBlockedHosts = java.util.concurrent.ConcurrentSkipListSet<String>()
    private val blockedRequestCount = AtomicInteger(0)
    private val blockedCountsByDay = java.util.concurrent.ConcurrentHashMap<String, AtomicInteger>()

    @Volatile private var blockPopups = true
    @Volatile private var blockAdsAndTrackers = true

    private val preferences by lazy { BrowserPreferenceStore(this).preferences }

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
        val mimeType: String?,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val sourceUri: String?
    )

    private data class DownloadRowView(
        val id: Long,
        val status: TextView,
        val progress: ProgressBar
    )

    private val downloadSamples = mutableMapOf<Long, Pair<Long, Long>>()
    private val downloadRows = mutableListOf<DownloadRowView>()
    private data class LocalDownloadRow(val id: Long, val status: TextView, val progress: ProgressBar)
    private val localDownloadRows = mutableListOf<LocalDownloadRow>()
    private val hlsSavedFiles = mutableListOf<String>()
    private val downloadUiHandler = Handler(Looper.getMainLooper())
    private val downloadUiRefresh = object : Runnable {
        override fun run() {
            if (currentScreen != "downloads") return
            var hasActiveDownloads = false
            var needsRebuild = false
            downloadRows.toList().forEach { row ->
                val info = getDownloadInfo(row.id)
                if (info == null) {
                    row.status.text = "Transferência já não disponível"
                    row.progress.progress = 0
                } else {
                    row.status.text = downloadStatus(info)
                    row.progress.progress = if (info.totalBytes > 0L) {
                        ((info.downloadedBytes * 100L) / info.totalBytes).toInt().coerceIn(0, 100)
                    } else 0
                    if (info.status == DownloadManager.STATUS_RUNNING ||
                        info.status == DownloadManager.STATUS_PENDING ||
                        info.status == DownloadManager.STATUS_PAUSED
                    ) hasActiveDownloads = true
                    else needsRebuild = true
                }
            }
            var hasLocalActive = false
            localDownloadRows.toList().forEach { row ->
                val task = resumableTransfers.get(row.id)
                if (task == null) {
                    row.status.text = "Registo indisponível"
                    row.progress.progress = 0
                } else {
                    val pct = if (task.total > 0L) " · ${((task.bytes * 100L) / task.total).toInt().coerceIn(0, 100)}%" else ""
                    row.status.text = when (task.state) {
                        ResumableTransferManager.State.QUEUED -> "Na fila"
                        ResumableTransferManager.State.RUNNING -> "A transferir"
                        ResumableTransferManager.State.PAUSED -> "Em pausa"
                        ResumableTransferManager.State.COMPLETE -> "Concluída"
                        ResumableTransferManager.State.FAILED -> "Falhou: ${task.error ?: "erro de rede"}"
                        ResumableTransferManager.State.CANCELLED -> "Cancelada"
                    } + (if (task.isHls && task.state != ResumableTransferManager.State.COMPLETE) " · Segmento ${task.hlsIndex + 1}/${task.hlsSegments.size}" else "") + pct + " · ${formatBytes(task.bytes)}" + if (task.total > 0L) "/${formatBytes(task.total)}" else ""
                    row.progress.progress = if (task.total > 0L) ((task.bytes * 100L) / task.total).toInt().coerceIn(0, 100) else 0
                    if (task.state == ResumableTransferManager.State.RUNNING || task.state == ResumableTransferManager.State.QUEUED) hasLocalActive = true
                }
            }
            if (needsRebuild) showDownloadsInfo()
            else if (hasActiveDownloads || hasLocalActive) downloadUiHandler.postDelayed(this, 1200L)
        }
    }

    private val requestVoiceSearch = 2401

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.decorView.systemUiVisibility = 0

        loadSavedState()
        buildInterface()

        geckoRuntime = DeffGeckoRuntime.get(this)
        installDeffExtension()
        activeGeckoTab = createGeckoTab()
        tabs.add(activeGeckoTab)
        activeTabIndex = 0
        updateTabsButton()
        showHome()
    }

    // PERSISTÊNCIA
    private fun loadSavedState() {
        toolbarAtBottom = preferences.getBoolean("toolbar_bottom", false)
        autoMediaScan = preferences.getBoolean("auto_media_scan", false)
        blockPopups = preferences.getBoolean("block_popups", true)
        blockAdsAndTrackers = preferences.getBoolean("block_ads_trackers", true)
        blockedRequestCount.set(preferences.getInt("blocked_requests", 0))
        try {
            val daily = org.json.JSONObject(preferences.getString("blocked_daily", "{}") ?: "{}")
            val keys = daily.keys()
            while (keys.hasNext()) {
                val day = keys.next()
                val count = daily.optInt(day, 0)
                if (count > 0) blockedCountsByDay[day] = AtomicInteger(count)
            }
        } catch (_: Exception) { }
        history.addAll(readStringList("history"))
        val historyTimestampJson = preferences.getString("history_timestamps", "{}") ?: "{}"
        try {
            val timestampObject = org.json.JSONObject(historyTimestampJson)
            val keys = timestampObject.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val timestamp = timestampObject.optLong(key, 0L)
                if (timestamp > 0L && history.contains(key)) historyTimestamps[key] = timestamp
            }
        } catch (_: Exception) { }
        favorites.addAll(readStringList("favorites"))
        downloadIds.addAll(readLongList("downloads"))
        hlsSavedFiles.addAll(readStringList("hls_saved_files").filter { File(it).exists() })
        customBlockedHosts.addAll(readStringList("custom_blocked_hosts"))
        customJavaScriptBlockedHosts.addAll(readStringList("custom_js_blocked_hosts"))
        webTextZoom = preferences.getInt("web_text_zoom", 100).coerceIn(70, 150)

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
        if (screen != "web") {
            // A native home/settings/history panel is visible, so Gecko tabs are not rendering.
            tabs.forEach { it.setActiveTab(false) }
        }
        if (::pageProgress.isInitialized && screen != "web") pageProgress.visibility = View.GONE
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
        brand.addView(text("Deff Browser A", 16f, primaryText, true))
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
                if (currentScreen == "web" && activeGeckoTab.url != null) activeGeckoTab.reload() else showHome()
            }
        }
        addressShell.addView(refresh, LinearLayout.LayoutParams(dp(34), dp(40)))
        addressRow.addView(addressShell, LinearLayout.LayoutParams(0, dp(48), 1f))
        pageProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                progressTintList = android.content.res.ColorStateList.valueOf(accentBlue)
            }
        }
        content = FrameLayout(this).apply { setBackgroundColor(backgroundColor) }
        if (toolbarAtBottom) {
            root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
            root.addView(header)
            root.addView(addressRow)
            root.addView(pageProgress, LinearLayout.LayoutParams(-1, dp(3)))
        } else {
            root.addView(header)
            root.addView(addressRow)
            root.addView(pageProgress, LinearLayout.LayoutParams(-1, dp(3)))
            root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        }

        // Compact browser navigation controls, always reachable without opening the overflow menu.
        val navigationBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setBackgroundColor(surfaceColor)
        }
        fun navigationButton(label: String, description: String, action: () -> Unit) =
            text(label, 22f, primaryText, true).apply {
                gravity = Gravity.CENTER
                contentDescription = description
                isClickable = true
                isFocusable = true
                setOnClickListener { action() }
            }
        navigationBar.addView(navigationButton("‹", "Voltar") {
            if (activeGeckoTab.canGoBack()) activeGeckoTab.goBack() else showHome()
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        navigationBar.addView(navigationButton("›", "Avançar") {
            if (activeGeckoTab.canGoForward()) activeGeckoTab.goForward()
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        navigationBar.addView(navigationButton("⌂", "Página inicial") {
            showHome()
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        navigationBar.addView(navigationButton("▢", "Separadores") {
            showTabs()
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(navigationBar)
        setContentView(root)
    }

    // MOTOR GECKOVIEW — UMA GeckoSession POR SEPARADOR
    private fun installDeffExtension() {
        try {
            geckoRuntime.webExtensionController
                .ensureBuiltIn("resource://android/assets/deff_extension/", "deff-browsera@deff.local")
                .accept({ extension ->
                    deffExtension = extension
                    tabs.forEach { attachExtension(it) }
                }, { error ->
                    android.util.Log.e("DeffBrowserA", "Não foi possível instalar a extensão integrada", error)
                })
        } catch (error: Exception) {
            android.util.Log.e("DeffBrowserA", "Falha ao preparar a extensão integrada", error)
        }
    }

    private fun createGeckoTab(openImmediately: Boolean = true): GeckoBrowserTab {
        val tab = GeckoBrowserTab(
            this,
            geckoRuntime,
            object : GeckoBrowserTab.Callbacks {
                override fun onLoadRequest(
                    tab: GeckoBrowserTab,
                    request: GeckoSession.NavigationDelegate.LoadRequest
                ): AllowOrDeny = handleGeckoLoadRequest(tab, request)

                override fun onNewSession(tab: GeckoBrowserTab, uri: String): GeckoSession? {
                    if (blockPopups || tabs.size >= maxOpenTabs) return null
                    val popupTab = createGeckoTab(openImmediately = true)
                    tabs.add(popupTab)
                    activeTabIndex = tabs.lastIndex
                    activeGeckoTab = popupTab
                    updateTabsButton()
                    attachActiveGeckoTab()
                    return popupTab.session // A sessão devolvida fica associada a um separador nativo do navegador.
                }

                override fun onLocationChange(tab: GeckoBrowserTab, url: String?, hasUserGesture: Boolean) {
                    if (tab === activeGeckoTab && currentScreen == "web" && !url.isNullOrBlank()) {
                        addressBar.setText(url)
                    }
                }

                override fun onProgress(tab: GeckoBrowserTab, progress: Int) {
                    if (tab === activeGeckoTab && currentScreen == "web" && ::pageProgress.isInitialized) {
                        pageProgress.progress = progress.coerceIn(0, 100)
                        pageProgress.visibility = if (progress >= 100) View.GONE else View.VISIBLE
                    }
                }

                override fun onPageStart(tab: GeckoBrowserTab, url: String) {
                    if (blockAdsAndTrackers && isBlockedHost(url)) {
                        tab.stopLoading()
                        recordBlockedRequest()
                        return
                    }
                    tab.settings.javaScriptEnabled = !isJavaScriptBlocked(url)
                    if (tab === activeGeckoTab && currentScreen == "web" && ::pageProgress.isInitialized) {
                        pageProgress.progress = 0
                        pageProgress.visibility = View.VISIBLE
                        addressBar.setText(url)
                    }
                }

                override fun onPageStop(tab: GeckoBrowserTab, success: Boolean) {
                    val pageUrl = tab.url
                    tab.clearPendingNavigation()
                    if (success && !pageUrl.isNullOrBlank() &&
                        (pageUrl.startsWith("https://") || pageUrl.startsWith("http://")) && readerOriginalUrl == null
                    ) {
                        rememberHistory(pageUrl)
                        capturePageMedia(tab)
                    }
                    if (tab === activeGeckoTab && ::pageProgress.isInitialized) {
                        pageProgress.progress = if (success) 100 else 0
                        pageProgress.visibility = View.GONE
                        if (!success && pageUrl != null && currentScreen == "web") showNetworkError(pageUrl)
                        else if (currentScreen == "web" && pageUrl != null) addressBar.setText(pageUrl)
                    }
                    updateTabsButton()
                }

                override fun onTitleChange(tab: GeckoBrowserTab, title: String?) {
                    updateTabsButton()
                }

                override fun onFullScreen(tab: GeckoBrowserTab, fullScreen: Boolean) {
                    if (fullScreen) enterGeckoFullscreen(tab) else leaveGeckoFullscreen(tab)
                }

                override fun onExternalResponse(tab: GeckoBrowserTab, response: WebResponse) {
                    val mime = response.headers.entries.firstOrNull { it.key.equals("content-type", true) }?.value
                    val disposition = response.headers.entries.firstOrNull { it.key.equals("content-disposition", true) }?.value
                    try {
                        // The legacy resumable queue performs its own HTTP request. Close Gecko's
                        // response stream because this path does not consume that response body.
                        response.body?.close()
                    } catch (_: Exception) { }
                    enqueueDownload(response.uri, tab.settings.userAgentString, disposition, mime, tab.url)
                }

                override fun onCloseRequest(tab: GeckoBrowserTab) {
                    val index = tabs.indexOf(tab)
                    if (index >= 0) closeTab(index)
                }
            },
            openImmediately
        )
        deffExtension?.let { attachExtension(tab, it) }
        return tab
    }

    private fun attachExtension(tab: GeckoBrowserTab, extension: WebExtension? = deffExtension) {
        val installedExtension = extension ?: return
        val delegate = object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                if (port.sender.session !== tab.session || !port.sender.isTopLevel) {
                    port.disconnect()
                    return
                }
                tab.setExtensionPort(port)
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        val payload = message as? JSONObject ?: return
                        handleExtensionMessage(tab, payload)
                    }
                    override fun onDisconnect(port: WebExtension.Port) {
                        if (tab.extensionPort === port) tab.setExtensionPort(null)
                    }
                })
                sendExtensionConfig(tab)
            }
        }
        try {
            tab.attachExtension(installedExtension, delegate, "deff.browsera")
        } catch (error: Exception) {
            android.util.Log.e("DeffBrowserA", "Falha ao associar extensão à sessão", error)
        }
    }

    private fun sendExtensionConfig(tab: GeckoBrowserTab) {
        val blocked = JSONArray()
        if (blockAdsAndTrackers) (defaultBlockedHosts + customBlockedHosts).forEach { blocked.put(it) }
        val jsBlocked = JSONArray()
        customJavaScriptBlockedHosts.forEach { jsBlocked.put(it) }
        tab.sendExtensionCommand(JSONObject()
            .put("type", "configure")
            .put("adBlocking", blockAdsAndTrackers)
            .put("blockedHosts", blocked)
            .put("javascriptBlockedHosts", jsBlocked)
            .put("textZoom", webTextZoom)
            .put("blockPopups", blockPopups)
            .put("mediaScanning", autoMediaScan))
    }

    private fun refreshExtensionConfig() {
        tabs.forEach { sendExtensionConfig(it) }
    }

    private fun handleExtensionMessage(tab: GeckoBrowserTab, message: JSONObject) {
        when (message.optString("type")) {
            "blocked" -> {
                runOnUiThread { recordBlockedRequest() }
            }
            "media" -> {
                val mediaUrl = message.optString("url")
                val kind = message.optString("kind", "file")
                if (mediaUrl.startsWith("https://") || mediaUrl.startsWith("http://")) {
                    runOnUiThread {
                        if (capturedMedia.none { it.url == mediaUrl }) {
                            capturedMedia.add(MediaItem(mediaUrl, classifyMedia(mediaUrl, kind), extension(mediaUrl)))
                            while (capturedMedia.size > 100) capturedMedia.removeAt(0)
                            // Batch persistence and UI updates instead of rebuilding for every media URL.
                            downloadUiHandler.removeCallbacks(captureSaveRunnable)
                            downloadUiHandler.postDelayed(captureSaveRunnable, 800L)
                            if (currentScreen == "captures") {
                                downloadUiHandler.removeCallbacks(captureUiRefreshRunnable)
                                downloadUiHandler.postDelayed(captureUiRefreshRunnable, 500L)
                            }
                        }
                    }
                }
            }
            "reader_result" -> {
                if (tab !== pendingReaderTab) return
                pendingReaderTab = null
                val rawText = message.optString("text", "")
                val title = message.optString("title", "Modo de leitura")
                if (rawText.isBlank()) {
                    readerOriginalUrl = null
                    showMessage("Não foi possível extrair o texto desta página.")
                    return
                }
                val paragraphs = rawText.split(Regex("\\n{2,}"))
                    .filter { it.isNotBlank() }
                    .joinToString("") { "<p>${htmlEscape(it).replace("\\n", "<br>")}</p>" }
                val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width, initial-scale=1"><meta charset="utf-8"><title>${htmlEscape(title)}</title><style>body{margin:0;background:#0f1115;color:#f4f7fc;font:18px/1.75 sans-serif}main{max-width:760px;margin:0 auto;padding:28px 22px 60px}h1{font-size:28px;line-height:1.25;color:#fff}p{margin:0 0 1.35em}small{color:#9aa0ae}</style></head><body><main><small>DEFF BROWSER · MODO DE LEITURA</small><h1>${htmlEscape(title)}</h1>$paragraphs</main></body></html>"""
                tab.loadDataWithBaseURL(readerOriginalUrl, html, "text/html", "UTF-8", null)
                currentScreen = "web"
                if (tab === activeGeckoTab) addressBar.setText(readerOriginalUrl)
            }
        }
    }

    private fun handleGeckoLoadRequest(
        tab: GeckoBrowserTab,
        request: GeckoSession.NavigationDelegate.LoadRequest
    ): AllowOrDeny {
        val target = Uri.parse(request.uri)
        val scheme = target.scheme?.lowercase(Locale.ROOT).orEmpty()
        if (scheme != "http" && scheme != "https") {
            if (scheme in setOf("mailto", "tel", "sms", "geo")) {
                try { startActivity(Intent(Intent.ACTION_VIEW, target)) }
                catch (_: Exception) { showMessage("Não existe uma aplicação compatível para este endereço.") }
            }
            return AllowOrDeny.DENY
        }
        val url = target.toString()
        if (blockAdsAndTrackers && isBlockedHost(url)) {
            recordBlockedRequest()
            return AllowOrDeny.DENY
        }
        val targetHost = target.host?.lowercase(Locale.ROOT)
        val sourceForRedirect = request.triggerUri
            ?: if (request.isRedirect) tab.pendingNavigationUrl else tab.url
        val sourceHost = try { Uri.parse(sourceForRedirect.orEmpty()).host?.lowercase(Locale.ROOT) } catch (_: Exception) { null }
        val automaticCrossDomain = sourceHost != null && targetHost != null &&
            sourceHost != targetHost && (request.isRedirect || (!request.hasUserGesture && !request.isDirectNavigation))
        if (automaticCrossDomain) {
            runOnUiThread {
                AlertDialog.Builder(this)
                    .setTitle("Redirecionamento bloqueado")
                    .setMessage("Esta página tentou abrir outro domínio:\n\n$sourceHost → $targetHost\n\nQueres permitir esta navegação uma única vez?")
                    .setNegativeButton("Bloquear", null)
                    .setPositiveButton("Permitir uma vez") { _, _ ->
                        // A navegação é iniciada pelo próprio navegador após consentimento.
                        // GeckoView identifica-a como navegação direta da aplicação.
                        tab.loadUrl(url)
                    }
                    .show()
            }
            return AllowOrDeny.DENY
        }
        tab.settings.javaScriptEnabled = !isJavaScriptBlocked(url)
        return AllowOrDeny.ALLOW
    }

    private fun enterGeckoFullscreen(tab: GeckoBrowserTab) {
        if (fullscreenGeckoTab != null) return
        fullscreenGeckoTab = tab
        val decor = window.decorView
        originalSystemUiVisibility = decor.systemUiVisibility
        decor.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )
    }

    private fun leaveGeckoFullscreen(tab: GeckoBrowserTab) {
        if (fullscreenGeckoTab === tab) {
            fullscreenGeckoTab = null
            window.decorView.systemUiVisibility = originalSystemUiVisibility
        }
    }

    private fun updateTabsButton() {
        if (::tabsButton.isInitialized) tabsButton.text = "□ ${tabs.size}"
    }

    private fun addNewTab() {
        if (tabs.size >= maxOpenTabs) {
            showMessage("Para manter o navegador fluido, o limite atual é de 6 separadores.")
            return
        }
        activeGeckoTab = createGeckoTab()
        tabs.add(activeGeckoTab)
        activeTabIndex = tabs.lastIndex
        updateTabsButton()
        showHome()
    }

    private fun selectTab(index: Int) {
        if (index !in tabs.indices) return
        activeTabIndex = index
        activeGeckoTab = tabs[activeTabIndex]
        tabs.forEachIndexed { tabIndex, tab -> tab.setActiveTab(tabIndex == activeTabIndex) }
        updateTabsButton()
        if (!activeGeckoTab.url.isNullOrBlank()) {
            attachActiveGeckoTab()
            addressBar.setText(activeGeckoTab.url)
        } else {
            showHome()
        }
    }

    private fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        val closing = tabs[index]
        captureCoordinator.forget(closing)
        if (closing.parent is ViewGroup) (closing.parent as ViewGroup).removeView(closing)
        closing.close()
        tabs.removeAt(index)

        if (tabs.isEmpty()) {
            activeGeckoTab = createGeckoTab()
            tabs.add(activeGeckoTab)
            activeTabIndex = 0
        } else {
            if (index < activeTabIndex) activeTabIndex--
            if (activeTabIndex >= tabs.size) activeTabIndex = tabs.lastIndex
            activeGeckoTab = tabs[activeTabIndex]
        }
        updateTabsButton()
        if (activeGeckoTab.url.isNullOrBlank()) showHome() else {
            attachActiveGeckoTab()
            addressBar.setText(activeGeckoTab.url)
        }
    }

    private fun showTabs() {
        val page = pageContainer()
        addPageHeading(page, "Abas", "As páginas abertas ficam organizadas aqui.")
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tabs.forEachIndexed { index, tab ->
            if (index % 2 == 0) {
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
                grid.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
            val row = grid.getChildAt(grid.childCount - 1) as LinearLayout
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(if (index == activeTabIndex) Color.rgb(31, 48, 73) else surfaceColor, 16,
                    if (index == activeTabIndex) accentBlue else dividerColor)
                setPadding(dp(12), dp(12), dp(12), dp(12))
                isClickable = true
                isFocusable = true
                setOnClickListener { selectTab(index) }
            }
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(text("▣", 20f, accentCyan, true), LinearLayout.LayoutParams(0, dp(28), 1f))
            val close = text("×", 22f, secondaryText, true).apply {
                gravity = Gravity.CENTER
                setOnClickListener { closeTab(index); showTabs() }
            }
            top.addView(close, LinearLayout.LayoutParams(dp(32), dp(32)))
            card.addView(top)
            card.addView(text(tab.title?.takeIf { it.isNotBlank() } ?: "Novo separador", 13f, primaryText, true).apply {
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(9), 0, dp(5))
            })
            val domain = try { Uri.parse(tab.url ?: "").host ?: "Página inicial" } catch (_: Exception) { "Página inicial" }
            card.addView(text(domain, 10f, secondaryText).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            row.addView(card, LinearLayout.LayoutParams(0, dp(132), 1f).apply {
                if (index % 2 == 0) marginEnd = dp(7) else marginStart = dp(7)
                bottomMargin = dp(12)
            })
        }
        if (tabs.size % 2 != 0) {
            val row = grid.getChildAt(grid.childCount - 1) as LinearLayout
            row.addView(View(this), LinearLayout.LayoutParams(0, dp(132), 1f).apply { marginStart = dp(7) })
        }
        page.addView(grid)
        val newTab = text("＋  Novo separador", 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(accentBlue, 14)
            setPadding(dp(14), dp(15), dp(14), dp(15))
            setOnClickListener { addNewTab() }
        }
        page.addView(newTab, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        scrollPanel(page, "tabs")
    }

    // BLOQUEIO DE DOMÍNIOS E POP-UPS
    private fun recordBlockedRequest() {
        val count = blockedRequestCount.incrementAndGet()
        preferences.edit().putInt("blocked_requests", count).apply()
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        val cutoff = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }.timeInMillis
        val cutoffKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(cutoff))
        synchronized(blockedCountsByDay) {
            val dailyCount = blockedCountsByDay[day] ?: AtomicInteger(0).also { blockedCountsByDay[day] = it }
            dailyCount.incrementAndGet()
            val iterator = blockedCountsByDay.keys.iterator()
            while (iterator.hasNext()) if (iterator.next() < cutoffKey) iterator.remove()
            val daily = org.json.JSONObject()
            blockedCountsByDay.toSortedMap().forEach { (date, value) -> daily.put(date, value.get()) }
            preferences.edit().putString("blocked_daily", daily.toString()).apply()
        }
    }

    private fun isBlockedHost(rawUrl: String): Boolean =
        HostBlocker.matches(rawUrl, defaultBlockedHosts, customBlockedHosts)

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
        refreshExtensionConfig()
        showMessage("Domínio adicionado à proteção.")
        showProtection()
    }

    private fun isJavaScriptBlocked(rawUrl: String): Boolean {
        return try {
            val host = Uri.parse(rawUrl).host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
            customJavaScriptBlockedHosts.any { blocked -> host == blocked || host.endsWith(".$blocked") }
        } catch (_: Exception) { false }
    }

    private fun addCustomJavaScriptBlockedHost(rawHost: String) {
        val host = rawHost.trim().lowercase(Locale.ROOT)
            .removePrefix("https://").removePrefix("http://")
            .substringBefore('/').substringBefore(':').removePrefix("www.").trimEnd('.')
        val valid = Regex("^[a-z0-9](?:[a-z0-9.-]*[a-z0-9])?\\.[a-z]{2,}$")
        if (!valid.matches(host) || host.contains("..")) {
            showMessage("Insere um domínio válido, por exemplo site.exemplo.com.")
            return
        }
        if (!customJavaScriptBlockedHosts.add(host)) {
            showMessage("Esse domínio já está na lista de JavaScript bloqueado.")
            return
        }
        saveStringList("custom_js_blocked_hosts", customJavaScriptBlockedHosts)
        refreshExtensionConfig()
        showMessage("JavaScript será desativado neste domínio quando a página for carregada.")
        showProtection()
    }

    private fun installPopupProtection(view: GeckoBrowserTab) {
        // GeckoView trata pop-ups através de NavigationDelegate.onNewSession;
        // quando blockPopups está ativo, essa solicitação é recusada.
        view.sendExtensionCommand(JSONObject().put("type", "configure").put("blockPopups", blockPopups))
    }

    // ENDEREÇOS / NAVEGAÇÃO
    private fun openAddress() {
        val input = addressBar.text.toString().trim()
        if (input.isEmpty()) return
        try { loadPage(BrowserAddressResolver.resolve(input)) }
        catch (_: IllegalArgumentException) { showMessage("Introduz um endereço ou termo de pesquisa válido.") }
    }

    private fun loadPage(url: String) {
        if (blockAdsAndTrackers && isBlockedHost(url)) {
            showMessage("Este domínio está bloqueado pela proteção do Deff Browser A.")
            return
        }
        readerOriginalUrl = null
        activeGeckoTab.settings.javaScriptEnabled = !isJavaScriptBlocked(url)
        attachActiveGeckoTab()
        currentScreen = "web"
        addressBar.setText(url)
        activeGeckoTab.loadUrl(url)
    }

    private fun attachActiveGeckoTab() {
        content.removeAllViews()
        tabs.forEachIndexed { index, tab -> tab.setActiveTab(index == activeTabIndex) }
        if (activeGeckoTab.parent is ViewGroup) (activeGeckoTab.parent as ViewGroup).removeView(activeGeckoTab)
        content.addView(activeGeckoTab, FrameLayout.LayoutParams(-1, -1))
        currentScreen = "web"
    }

    private fun showNetworkError(failedUrl: String) {
        if (::pageProgress.isInitialized) pageProgress.visibility = View.GONE
        val page = pageContainer().apply { gravity = Gravity.CENTER }
        page.addView(text("Sem ligação ou página indisponível", 19f, primaryText, true).apply {
            gravity = Gravity.CENTER
        })
        page.addView(text("Não foi possível carregar este endereço. Verifica a ligação e tenta novamente.", 12f, secondaryText).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(22))
        })
        val retry = text("TENTAR NOVAMENTE", 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(accentBlue, 12)
            setPadding(dp(18), dp(13), dp(18), dp(13))
            setOnClickListener { loadPage(failedUrl) }
        }
        page.addView(retry, LinearLayout.LayoutParams(-1, -2))
        val home = text("PÁGINA INICIAL", 11f, accentCyan, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(10))
            setOnClickListener { showHome() }
        }
        page.addView(home, LinearLayout.LayoutParams(-1, -2))
        showPanel(page, "error")
        addressBar.setText(failedUrl)
    }

    private fun showHome() {
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(30), dp(20), dp(28))
        }
        val mark = text("D", 29f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(accentBlue, Color.rgb(22, 185, 205))).apply { cornerRadius = dp(18).toFloat() }
        }
        page.addView(mark, LinearLayout.LayoutParams(dp(58), dp(58)))
        page.addView(text("Deff Browser A", 22f, primaryText, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4))
        })
        page.addView(text("Navega com controlo.", 12f, secondaryText).apply { gravity = Gravity.CENTER })

        val search = EditText(this).apply {
            hint = "Pesquisar ou escrever endereço"
            setHintTextColor(secondaryText); setTextColor(primaryText); textSize = 14f
            setSingleLine(true); imeOptions = EditorInfo.IME_ACTION_GO
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            background = rounded(surfaceColor, 26, dividerColor)
            setPadding(dp(18), 0, dp(16), 0)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                    addressBar.setText(text.toString()); openAddress(); true
                } else false
            }
        }
        page.addView(search, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(27) })
        page.addView(text("ATALHOS", 10f, secondaryText, true).apply {
            letterSpacing = .12f; setPadding(dp(2), dp(28), 0, dp(12))
        }, LinearLayout.LayoutParams(-1, -2))

        val shortcuts = listOf(
            Triple("G", "Google", "https://www.google.com"),
            Triple("▶", "YouTube", "https://www.youtube.com"),
            Triple("W", "Wikipedia", "https://www.wikipedia.org"),
            Triple("D", "DuckDuckGo", "https://duckduckgo.com"),
            Triple("f", "Facebook", "https://www.facebook.com"),
            Triple("♪", "TikTok", "https://www.tiktok.com"),
            Triple("◎", "Instagram", "https://www.instagram.com"),
            Triple("X", "X", "https://x.com")
        )
        shortcuts.chunked(2).forEach { pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { item ->
                val tile = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(surfaceColor, 14, dividerColor)
                    setPadding(dp(12), dp(13), dp(8), dp(13))
                    isClickable = true; isFocusable = true
                    setOnClickListener { loadPage(item.third) }
                }
                tile.addView(text(item.first, 17f, accentCyan, true).apply { gravity = Gravity.CENTER },
                    LinearLayout.LayoutParams(dp(28), dp(28)))
                tile.addView(text(item.second, 12f, primaryText, true).apply {
                    maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(dp(7), 0, 0, 0)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(tile, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                    if (item == pair[0]) marginEnd = dp(6) else marginStart = dp(6)
                    bottomMargin = dp(10)
                })
            }
            page.addView(row)
        }

        if (history.isNotEmpty()) {
            page.addView(text("PÁGINAS RECENTES", 10f, secondaryText, true).apply {
                setPadding(dp(2), dp(18), 0, dp(9)); letterSpacing = .1f
            })
            history.takeLast(3).asReversed().forEach { url ->
                val domain = try { Uri.parse(url).host ?: url } catch (_: Exception) { url }
                addActionRow(page, domain, url, "↗") { loadPage(url) }
            }
        }

        val protection = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(surfaceColor, 16, dividerColor)
            setPadding(dp(15), dp(14), dp(15), dp(14)); isClickable = true
            setOnClickListener { showProtection() }
        }
        protection.addView(text("盾  Proteção ativa", 13f, primaryText, true))
        protection.addView(text("Pop-ups ${if (blockPopups) "bloqueados" else "permitidos"}  ·  Filtros ${if (blockAdsAndTrackers) "ativos" else "inativos"}",
            11f, secondaryText).apply { setPadding(0, dp(6), 0, 0) })
        page.addView(protection, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
        scroll.addView(page)
        showPanel(scroll, "home")
        addressBar.setText("")
    }

    private fun cleanHistoryUrl(rawUrl: String): String {
        return try {
            val uri = Uri.parse(rawUrl)
            val trackingKeys = setOf("gclid", "dclid", "fbclid", "_ga", "_gl", "mc_cid", "mc_eid", "igshid", "si")
            val builder = uri.buildUpon().clearQuery()
            uri.queryParameterNames.forEach { key ->
                val normalized = key.lowercase(Locale.ROOT)
                if (!normalized.startsWith("utm_") && normalized !in trackingKeys) {
                    uri.getQueryParameters(key).forEach { value -> builder.appendQueryParameter(key, value) }
                }
            }
            builder.build().toString()
        } catch (_: Exception) { rawUrl }
    }

    private fun saveHistoryTimestamps() {
        val obj = org.json.JSONObject()
        historyTimestamps.forEach { (url, timestamp) -> obj.put(url, timestamp) }
        preferences.edit().putString("history_timestamps", obj.toString()).apply()
    }

    private fun rememberHistory(url: String) {
        if (url.startsWith("about:")) return
        val cleanUrl = cleanHistoryUrl(url)
        history.remove(cleanUrl)
        history.add(cleanUrl)
        historyTimestamps[cleanUrl] = System.currentTimeMillis()
        while (history.size > 250) {
            val removed = history.removeAt(0)
            historyTimestamps.remove(removed)
        }
        saveStringList("history", history)
        saveHistoryTimestamps()
    }

    private fun historyDateLabel(timestamp: Long?): String {
        if (timestamp == null) return "Data não registada"
        val dateFormatter = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val day = dateFormatter.format(Date(timestamp))
        val today = dateFormatter.format(Date())
        val yesterdayCalendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = dateFormatter.format(yesterdayCalendar.time)
        return when (day) {
            today -> "Hoje"
            yesterday -> "Ontem"
            else -> SimpleDateFormat("dd 'de' MMMM 'de' yyyy", Locale.getDefault()).format(Date(timestamp))
        }
    }

    // MENU PRINCIPAL
    private fun showMainMenu(anchor: View) {
        // Keep the overflow menu minimal; browser tools and configuration live in Settings.
        val popup = PopupMenu(this, anchor)
        listOf("Página inicial", "Novo separador", "Separadores (${tabs.size})", "Definições").forEach {
            popup.menu.add(it)
        }
        popup.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "Página inicial" -> showHome()
                "Novo separador" -> addNewTab()
                "Separadores (${tabs.size})" -> showTabs()
                "Definições" -> showSettings()
            }
            true
        }
        popup.show()
    }

    private fun startVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-PT")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Diz o que queres pesquisar")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            startActivityForResult(intent, requestVoiceSearch)
        } catch (_: Exception) {
            showMessage("A pesquisa por voz não está disponível neste dispositivo.")
        }
    }

    private fun showImageSearchDialog() {
        val input = EditText(this).apply {
            hint = "O que queres encontrar?"
            setHintTextColor(secondaryText)
            setTextColor(primaryText)
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            background = rounded(surfaceColor, 11, dividerColor)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        AlertDialog.Builder(this)
            .setTitle("Pesquisar imagens")
            .setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Pesquisar") { _, _ ->
                val query = input.text.toString().trim()
                if (query.isNotEmpty()) loadPage("https://www.google.com/search?tbm=isch&q=${Uri.encode(query)}")
            }
            .show()
    }

    private fun translateCurrentPage() {
        val url = activeGeckoTab.url
        if (url.isNullOrBlank() || !(url.startsWith("https://") || url.startsWith("http://"))) {
            showMessage("Abre primeiro uma página para traduzir.")
            return
        }
        loadPage("https://translate.google.com/translate?sl=auto&tl=pt&u=${Uri.encode(url)}")
    }

    private fun activateReaderMode() {
        val source = activeGeckoTab.url
        if (source.isNullOrBlank() || !(source.startsWith("https://") || source.startsWith("http://"))) {
            showMessage("Abre uma página web antes de ativar a leitura.")
            return
        }
        val portReady = activeGeckoTab.extensionPort != null
        if (!portReady) {
            showMessage("O leitor está a preparar a integração da página. Tenta novamente após a página terminar de carregar.")
            return
        }
        readerOriginalUrl = source
        pendingReaderTab = activeGeckoTab
        activeGeckoTab.sendExtensionCommand(JSONObject().put("type", "reader"))
        showMessage("A preparar o modo de leitura…")
    }

    private fun htmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun exitReaderMode() {
        val original = readerOriginalUrl ?: return
        readerOriginalUrl = null
        loadPage(original)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestVoiceSearch && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                addressBar.setText(spoken)
                openAddress()
            } else showMessage("Não foi possível reconhecer a pesquisa.")
        }
    }

    private fun hideCustomVideo() {
        val tab = fullscreenGeckoTab ?: return
        try { tab.session.exitFullScreen() } catch (_: Exception) { }
        leaveGeckoFullscreen(tab)
    }

    private fun shareCurrentPage() {
        val url = activeGeckoTab.url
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
        val url = activeGeckoTab.url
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
        } else if (title == "Histórico") {
            val groups = linkedMapOf<String, MutableList<String>>()
            items.asReversed().forEach { url ->
                val label = historyDateLabel(historyTimestamps[url])
                groups.getOrPut(label) { mutableListOf() }.add(url)
            }
            groups.forEach { (label, urls) ->
                addSectionLabel(page, label)
                urls.forEach { url ->
                    val domain = try { Uri.parse(url).host ?: url } catch (_: Exception) { url }
                    addActionRow(page, domain, url, "↗") { loadPage(url) }
                }
            }
            addActionRow(page, "Limpar histórico", "Apagar todos os endereços visitados", "×") {
                history.clear()
                historyTimestamps.clear()
                saveStringList("history", history)
                saveHistoryTimestamps()
                showSimpleList("Histórico", history)
            }
        } else {
            items.asReversed().forEach { item ->
                val domain = try { Uri.parse(item).host ?: item } catch (_: Exception) { item }
                addActionRow(page, domain, item, "↗") { loadPage(item) }
                if (title == "Favoritos") {
                    addActionRow(page, "Remover favorito", item, "×") {
                        favorites.remove(item)
                        saveStringList("favorites", favorites)
                        showSimpleList("Favoritos", favorites)
                    }
                }
            }
        }
        scrollPanel(page, if (title == "Histórico") "history" else "favorites")
    }

    // CAPTURA DE MULTIMÉDIA — content script integrado com GeckoView
    private fun scanMedia() {
        if (activeGeckoTab.url.isNullOrBlank()) {
            showCaptureList()
            return
        }
        activeGeckoTab.sendExtensionCommand(JSONObject().put("type", "scan"))
        Handler(Looper.getMainLooper()).postDelayed({ showCaptureList() }, 700L)
    }

    private fun capturePageMedia(view: GeckoBrowserTab) {
        if (!autoMediaScan || view !== activeGeckoTab) return
        if (!captureCoordinator.shouldAutoScan(view, view.url)) return
        view.sendExtensionCommand(JSONObject().put("type", "scan"))
    }

    private fun collectMedia(view: GeckoBrowserTab, showWhenDone: Boolean) {
        view.sendExtensionCommand(JSONObject().put("type", "scan"))
        if (showWhenDone) Handler(Looper.getMainLooper()).postDelayed({ showCaptureList() }, 700L)
    }

    private fun classifyMedia(url: String, kind: String): String = MediaClassifier.classify(url, kind)

    private fun extension(url: String): String {
        val path = try { Uri.parse(url).lastPathSegment ?: "" } catch (_: Exception) { "" }
        return path.substringAfterLast('.', "desconhecido").substringBefore('?').lowercase(Locale.ROOT)
    }

    private fun showCaptureList() {
        val page = pageContainer()
        addPageHeading(page, "Centro de capturas", "Imagens, vídeos e áudio encontrados nas páginas abertas.")
        val filters = listOf("Todos", "Imagens", "Vídeos", "Áudio")
        val filterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        filters.forEach { filter ->
            val chip = text(filter, 11f, if (captureFilter == filter) Color.WHITE else secondaryText, true).apply {
                gravity = Gravity.CENTER
                background = rounded(if (captureFilter == filter) accentBlue else surfaceColor, 18,
                    if (captureFilter == filter) accentBlue else dividerColor)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener { captureFilter = filter; showCaptureList() }
            }
            filterRow.addView(chip, LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                if (filter != filters.first()) marginStart = dp(5)
            })
        }
        page.addView(filterRow)
        val filtered = capturedMedia.asReversed().filter { item ->
            when (captureFilter) {
                "Imagens" -> item.kind == "Imagem"
                "Vídeos" -> item.kind == "Vídeo"
                "Áudio" -> item.kind == "Música"
                else -> true
            }
        }
        if (filtered.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(surfaceColor, 16, dividerColor)
                setPadding(dp(18), dp(28), dp(18), dp(28))
            }
            empty.addView(text("▧", 34f, accentCyan, true).apply { gravity = Gravity.CENTER })
            empty.addView(text(if (capturedMedia.isEmpty()) "Ainda sem capturas" else "Sem resultados neste filtro", 15f, primaryText, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(6))
            })
            empty.addView(text("Abre uma página com multimédia e toca em analisar para procurar ficheiros disponíveis.",
                11f, secondaryText).apply { gravity = Gravity.CENTER })
            page.addView(empty, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        } else {
            val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            filtered.forEachIndexed { index, item ->
                if (index % 2 == 0) grid.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP
                }, LinearLayout.LayoutParams(-1, -2))
                val row = grid.getChildAt(grid.childCount - 1) as LinearLayout
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; background = rounded(surfaceColor, 14, dividerColor)
                    setPadding(dp(11), dp(12), dp(11), dp(12))
                }
                val icon = when (item.kind) { "Imagem" -> "▧"; "Vídeo" -> "▶"; "Música" -> "♫"; else -> "↓" }
                card.addView(text(icon, 24f, accentCyan, true).apply { gravity = Gravity.CENTER })
                card.addView(text(item.kind, 12f, primaryText, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(7), 0, dp(3)) })
                card.addView(text(item.format.uppercase(Locale.ROOT), 9f, secondaryText).apply { gravity = Gravity.CENTER })
                val host = try { Uri.parse(item.url).host ?: "Origem desconhecida" } catch (_: Exception) { "Origem desconhecida" }
                card.addView(text(host, 9f, secondaryText).apply {
                    gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(0, dp(7), 0, dp(9))
                })
                val mediaActions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                val preview = text("VER", 9f, accentCyan, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(surfaceRaised, 9, dividerColor)
                    setPadding(dp(9), dp(9), dp(9), dp(9))
                    setOnClickListener { loadPage(item.url) }
                }
                val download = text("TRANSFERIR", 9f, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER; background = rounded(accentBlue, 9)
                    setPadding(dp(9), dp(9), dp(9), dp(9))
                    setOnClickListener { enqueueDownload(item.url, activeGeckoTab.settings.userAgentString, null, null, activeGeckoTab.url) }
                }
                mediaActions.addView(preview, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
                mediaActions.addView(download, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4) })
                card.addView(mediaActions)
                row.addView(card, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (index % 2 == 0) marginEnd = dp(5) else marginStart = dp(5)
                    bottomMargin = dp(10)
                })
            }
            if (filtered.size % 2 != 0) {
                val row = grid.getChildAt(grid.childCount - 1) as LinearLayout
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(160), 1f).apply { marginStart = dp(5) })
            }
            page.addView(grid, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
            addActionRow(page, "Limpar capturas", "Remover os conteúdos detetados", "×") {
                capturedMedia.clear(); saveCapturedMedia(); showCaptureList()
            }
        }
        val scan = text("↻  Analisar página atual", 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = rounded(accentBlue, 12)
            setPadding(dp(12), dp(14), dp(12), dp(14)); setOnClickListener { scanMedia() }
        }
        page.addView(scan, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        scrollPanel(page, "captures")
    }

    // TRANSFERÊNCIAS REAIS COM DOWNLOADMANAGER
    private fun enqueueDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        referer: String? = null
    ): Long? {
        try {
            if (!url.startsWith("https://") && !url.startsWith("http://")) {
                showMessage("Este tipo de endereço não pode ser transferido.")
                return null
            }
            when (MediaCaptureEngineRouter.route(url, mimeType.orEmpty())) {
                MediaCaptureEngine.HLS_VOD -> {
                    enqueueHlsDownload(url, userAgent, referer)
                    return null
                }
                MediaCaptureEngine.DASH_MANIFEST -> {
                    showMessage("Manifesto DASH detetado. O motor DASH ainda não está disponível.")
                    return null
                }
                else -> Unit
            }
            val fileName = safeFileName(url, contentDisposition)
            val cookie = null
            val id = resumableTransfers.enqueue(url, fileName, mimeType, userAgent, referer, cookie)
            showMessage("Transferência iniciada com pausa e retoma disponíveis.")
            return id
        } catch (_: Exception) {
            showMessage("Não foi possível iniciar a transferência.")
            return null
        }
    }


    /** Adds a supported HLS VOD playlist to the same persistent transfer queue as ordinary downloads. */
    private fun enqueueHlsDownload(playlistUrl: String, userAgent: String?, referer: String?) {
        showMessage("A analisar a playlist HLS…")
        Thread {
            try {
                val cookie = null
                var effectiveUrl = playlistUrl
                var lines = readHttpText(effectiveUrl, userAgent, referer, cookie)
                    .lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
                if (lines.firstOrNull() != "#EXTM3U") throw IllegalStateException("Playlist HLS inválida.")
                if (lines.any { it.startsWith("#EXT-X-SESSION-KEY") }) throw IllegalStateException("Chaves de sessão/DRM não são suportadas.")
                if (lines.any { it.startsWith("#EXT-X-MEDIA:TYPE=AUDIO") && it.contains("URI=") }) {
                    throw IllegalStateException("Áudio separado ainda não é suportado.")
                }
                if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
                    val variants = mutableListOf<Pair<Long, String>>()
                    lines.forEachIndexed { index, line ->
                        if (line.startsWith("#EXT-X-STREAM-INF")) {
                            val uri = lines.drop(index + 1).firstOrNull { !it.startsWith("#") }
                            if (uri != null) {
                                val bandwidth = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                                variants.add(bandwidth to URL(URL(effectiveUrl), uri).toString())
                            }
                        }
                    }
                    effectiveUrl = variants.maxByOrNull { it.first }?.second
                        ?: throw IllegalStateException("A playlist master não contém variantes válidas.")
                    lines = readHttpText(effectiveUrl, userAgent, referer, cookie)
                        .lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
                }
                if (lines.firstOrNull() != "#EXTM3U") throw IllegalStateException("Variante HLS inválida.")
                if (lines.any { it.startsWith("#EXT-X-SESSION-KEY") }) throw IllegalStateException("Chaves de sessão/DRM não são suportadas.")
                if (lines.none { it == "#EXT-X-ENDLIST" }) throw IllegalStateException("A playlist é live ou ainda não terminou.")
                if (lines.any { it.startsWith("#EXT-X-KEY") && !it.contains("METHOD=NONE") }) {
                    throw IllegalStateException("Conteúdo encriptado não é suportado.")
                }
                if (lines.any { it.startsWith("#EXT-X-BYTERANGE") || it.startsWith("#EXT-X-DISCONTINUITY") }) {
                    throw IllegalStateException("BYTERANGE e descontinuidades ainda não são suportados.")
                }
                val mapLine = lines.firstOrNull { it.startsWith("#EXT-X-MAP:") }
                if (mapLine?.contains("BYTERANGE=") == true) throw IllegalStateException("Init segment com BYTERANGE não suportado.")
                val mapUri = mapLine?.let { Regex("URI=\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
                if (mapLine != null && mapUri.isNullOrBlank()) throw IllegalStateException("EXT-X-MAP sem URI válida.")
                val names = lines.filter { !it.startsWith("#") }
                if (names.isEmpty()) throw IllegalStateException("A playlist não contém segmentos.")
                val segmentUris = names.map { URL(URL(effectiveUrl), it).toString() }
                val firstPath = URL(segmentUris.first()).path.lowercase(Locale.ROOT)
                val extension = when {
                    mapUri != null -> "mp4"
                    firstPath.endsWith(".m4s") || firstPath.endsWith(".mp4") -> throw IllegalStateException("fMP4 requer um segmento de inicialização EXT-X-MAP.")
                    firstPath.endsWith(".ts") -> "ts"
                    firstPath.endsWith(".aac") -> "aac"
                    firstPath.endsWith(".mp3") -> "mp3"
                    else -> throw IllegalStateException("Formato de segmento HLS não suportado.")
                }
                val valid = segmentUris.all { uri ->
                    val path = URL(uri).path.lowercase(Locale.ROOT)
                    when (extension) {
                        "mp4" -> path.endsWith(".m4s") || path.endsWith(".mp4")
                        "ts" -> path.endsWith(".ts")
                        "aac" -> path.endsWith(".aac")
                        "mp3" -> path.endsWith(".mp3")
                        else -> false
                    }
                }
                if (!valid) throw IllegalStateException("Formato ou mistura de segmentos não suportado.")
                val ordered = mutableListOf<String>()
                if (mapUri != null) ordered.add(URL(URL(effectiveUrl), mapUri).toString())
                ordered.addAll(segmentUris)
                val name = safeFileName(playlistUrl, null).substringBeforeLast('.', "video")
                val id = resumableTransfers.enqueueHls(playlistUrl, name, extension, ordered, userAgent, referer, cookie)
                runOnUiThread {
                    showMessage("HLS adicionado às transferências. Podes pausar, retomar ou cancelar.")
                    if (currentScreen == "downloads") showDownloadsInfo()
                }
            } catch (e: Exception) {
                runOnUiThread { showMessage("Não foi possível adicionar HLS: ${e.message ?: "erro de playlist"}") }
            }
        }.start()
    }

    private fun readHttpText(url: String, userAgent: String?, referer: String?, cookie: String?): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 20000
        connection.readTimeout = 30000
        connection.instanceFollowRedirects = true
        val effectiveUserAgent = if (userAgent.isNullOrBlank()) GeckoSession.getDefaultUserAgent() else userAgent
        connection.setRequestProperty("User-Agent", effectiveUserAgent)
        if (!referer.isNullOrBlank()) connection.setRequestProperty("Referer", referer)
        if (!cookie.isNullOrBlank()) connection.setRequestProperty("Cookie", cookie)
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) throw IllegalStateException("Servidor respondeu HTTP $responseCode.")
            val reader = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8))
            return reader.use { it.readText() }
        } finally { connection.disconnect() }
    }

    private fun copyHttpTo(url: String, sink: FileOutputStream, userAgent: String?, referer: String?, cookie: String?) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 20000
        connection.readTimeout = 45000
        connection.instanceFollowRedirects = true
        val effectiveUserAgent = if (userAgent.isNullOrBlank()) GeckoSession.getDefaultUserAgent() else userAgent
        connection.setRequestProperty("User-Agent", effectiveUserAgent)
        if (!referer.isNullOrBlank()) connection.setRequestProperty("Referer", referer)
        if (!cookie.isNullOrBlank()) connection.setRequestProperty("Cookie", cookie)
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) throw IllegalStateException("Segmento recusado: HTTP $responseCode.")
            connection.inputStream.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) { val count = input.read(buffer); if (count < 0) break; sink.write(buffer, 0, count) }
            }
        } finally { connection.disconnect() }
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
            val downloadedIndex = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIndex = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val uriIndex = it.getColumnIndex(DownloadManager.COLUMN_URI)
            val downloaded = if (downloadedIndex >= 0) it.getLong(downloadedIndex) else 0L
            val total = if (totalIndex >= 0) it.getLong(totalIndex) else -1L
            val source = if (uriIndex >= 0) it.getString(uriIndex) else null
            return DownloadInfo(id, title, status, reason, mime, downloaded, total, source)
        }
    }

    private fun downloadStatus(info: DownloadInfo): String {
        val state = when (info.status) {
            DownloadManager.STATUS_SUCCESSFUL -> "Concluída"
            DownloadManager.STATUS_FAILED -> "Falhou · código ${info.reason}"
            DownloadManager.STATUS_RUNNING -> "A transferir"
            DownloadManager.STATUS_PAUSED -> "Em pausa"
            DownloadManager.STATUS_PENDING -> "Pendente"
            else -> "Estado desconhecido"
        }
        if (info.status == DownloadManager.STATUS_RUNNING || info.status == DownloadManager.STATUS_PENDING) {
            val progress = if (info.totalBytes > 0L) " · ${((info.downloadedBytes * 100L) / info.totalBytes).toInt().coerceIn(0, 100)}%" else ""
            val now = System.currentTimeMillis()
            val previous = downloadSamples[info.id]
            downloadSamples[info.id] = info.downloadedBytes to now
            val metrics = if (previous != null && now > previous.second && info.downloadedBytes > previous.first) {
                val speed = (info.downloadedBytes - previous.first) * 1000L / (now - previous.second)
                val remaining = if (info.totalBytes > info.downloadedBytes && speed > 0L) {
                    formatDuration((info.totalBytes - info.downloadedBytes) / speed)
                } else null
                " · ${formatBytes(speed)}/s" + (remaining?.let { " · $it restantes" } ?: "")
            } else ""
            val size = if (info.totalBytes > 0L) " · ${formatBytes(info.downloadedBytes)}/${formatBytes(info.totalBytes)}" else " · ${formatBytes(info.downloadedBytes)}"
            return state + progress + size + metrics
        }
        return state
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.ROOT, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.ROOT, "%.1f MB", mb)
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0)
    }

    private fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        return when {
            safe >= 3600L -> "${safe / 3600L} h ${(safe % 3600L) / 60L} min"
            safe >= 60L -> "${safe / 60L} min ${safe % 60L} s"
            else -> "$safe s"
        }
    }

    private fun cancelDownload(info: DownloadInfo) {
        try {
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.remove(info.id)
            downloadIds.remove(info.id)
            downloadSamples.remove(info.id)
            saveLongList("downloads", downloadIds)
            showMessage("Transferência cancelada.")
            showDownloadsInfo()
        } catch (_: Exception) {
            showMessage("Não foi possível cancelar esta transferência.")
        }
    }

    private fun retryDownload(info: DownloadInfo) {
        val source = info.sourceUri
        if (source.isNullOrBlank()) {
            showMessage("O endereço original desta transferência já não está disponível.")
            return
        }
        val replacementId = enqueueDownload(source, GeckoSession.getDefaultUserAgent(), null, info.mimeType, null)
        if (replacementId != null) {
            try { (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(info.id) } catch (_: Exception) { }
            downloadIds.remove(info.id)
            downloadSamples.remove(info.id)
            saveLongList("downloads", downloadIds)
            showDownloadsInfo()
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

    private fun openLocalTransfer(path: String, mime: String?) {
        val file = File(path)
        if (!file.exists()) { showMessage("O ficheiro já não está disponível."); return }
        try {
            val uri = if (Build.VERSION.SDK_INT >= 24) {
                androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            } else Uri.fromFile(file)
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (_: Exception) { showMessage("Não existe uma aplicação compatível para abrir este ficheiro.") }
    }

    private fun showDownloadsInfo() {
        downloadUiHandler.removeCallbacks(downloadUiRefresh)
        downloadRows.clear()
        localDownloadRows.clear()
        val page = pageContainer()
        addPageHeading(page, "Transferências", "Progresso, velocidade e ações disponíveis para os ficheiros.")
        val localTasks = resumableTransfers.all()
        localTasks.forEach { task ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(surfaceColor, 14, dividerColor)
                setPadding(dp(13), dp(12), dp(13), dp(12))
            }
            card.addView(text(task.name, 13f, primaryText, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
            val percent = if (task.total > 0L) " · ${((task.bytes * 100L) / task.total).toInt().coerceIn(0, 100)}%" else ""
            val details = when (task.state) {
                ResumableTransferManager.State.QUEUED -> "Na fila"
                ResumableTransferManager.State.RUNNING -> "A transferir"
                ResumableTransferManager.State.PAUSED -> "Em pausa"
                ResumableTransferManager.State.COMPLETE -> "Concluída"
                ResumableTransferManager.State.FAILED -> "Falhou: ${task.error ?: "erro de rede"}"
                ResumableTransferManager.State.CANCELLED -> "Cancelada"
            }
            val hlsProgress = if (task.isHls && task.state != ResumableTransferManager.State.COMPLETE) " · Segmento ${task.hlsIndex + 1}/${task.hlsSegments.size}" else ""
            val statusView = text(details + hlsProgress + percent + " · ${formatBytes(task.bytes)}" + if (task.total > 0L) "/${formatBytes(task.total)}" else "", 10f, secondaryText).apply { setPadding(0, dp(6), 0, dp(8)) }
            card.addView(statusView)
            val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100; isIndeterminate = task.total <= 0L
                this.progress = if (task.total > 0L) ((task.bytes * 100L) / task.total).toInt().coerceIn(0, 100) else 0
            }
            card.addView(progress, LinearLayout.LayoutParams(-1, dp(6)))
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, dp(8), 0, 0) }
            when (task.state) {
                ResumableTransferManager.State.RUNNING, ResumableTransferManager.State.QUEUED -> actions.addView(text("PAUSAR", 10f, accentCyan, true).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { resumableTransfers.pause(task.id); showDownloadsInfo() } })
                ResumableTransferManager.State.PAUSED, ResumableTransferManager.State.FAILED -> actions.addView(text("RETOMAR", 10f, accentCyan, true).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { resumableTransfers.resume(task.id); showDownloadsInfo() } })
                ResumableTransferManager.State.COMPLETE -> actions.addView(text("ABRIR", 10f, accentCyan, true).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { openLocalTransfer(task.finalPath, task.mime) } })
                else -> Unit
            }
            if (task.state != ResumableTransferManager.State.COMPLETE) actions.addView(text("CANCELAR", 10f, accentCyan, true).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { resumableTransfers.cancel(task.id); showDownloadsInfo() } })
            card.addView(actions)
            page.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            localDownloadRows.add(LocalDownloadRow(task.id, statusView, progress))
        }
        hlsSavedFiles.toList().forEach { path ->
            val file = File(path)
            if (file.exists()) {
                addActionRow(page, file.name, "Vídeo HLS guardado · ${formatBytes(file.length())}", "▶") {
                    openLocalTransfer(path, if (file.extension.equals("mp4", true)) "video/mp4" else "video/mp2t")
                }
                addActionRow(page, "Eliminar ${file.name}", "Apagar este ficheiro HLS do armazenamento da aplicação", "×") {
                    if (file.delete()) {
                        hlsSavedFiles.remove(path)
                        saveStringList("hls_saved_files", hlsSavedFiles)
                        showDownloadsInfo()
                    } else showMessage("Não foi possível eliminar o ficheiro.")
                }
            } else {
                hlsSavedFiles.remove(path)
                saveStringList("hls_saved_files", hlsSavedFiles)
            }
        }
        val available = downloadIds.mapNotNull { getDownloadInfo(it) }
        if (available.isEmpty() && localTasks.isEmpty() && hlsSavedFiles.none { File(it).exists() }) {
            page.addView(text("Ainda não existem transferências registadas.", 13f, secondaryText))
        } else {
            available.asReversed().forEach { info ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = rounded(surfaceColor, 14, dividerColor)
                    setPadding(dp(13), dp(12), dp(13), dp(12))
                }
                card.addView(text(info.title, 13f, primaryText, true).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
                val status = text(downloadStatus(info), 10f, secondaryText).apply { setPadding(0, dp(6), 0, dp(8)) }
                card.addView(status)
                val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    this.progress = if (info.totalBytes > 0L) ((info.downloadedBytes * 100L) / info.totalBytes).toInt().coerceIn(0, 100) else 0
                }
                card.addView(progress, LinearLayout.LayoutParams(-1, dp(6)))
                val actions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                    setPadding(0, dp(8), 0, 0)
                }
                when (info.status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val open = text("ABRIR", 10f, accentCyan, true).apply {
                            setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { openDownloadedFile(info) }
                        }
                        actions.addView(open)
                    }
                    DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PENDING, DownloadManager.STATUS_PAUSED -> {
                        val cancel = text("CANCELAR", 10f, accentCyan, true).apply {
                            setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { cancelDownload(info) }
                        }
                        actions.addView(cancel)
                    }
                    DownloadManager.STATUS_FAILED -> {
                        val retry = text("TENTAR NOVAMENTE", 10f, accentCyan, true).apply {
                            setPadding(dp(12), dp(8), dp(12), dp(8)); setOnClickListener { retryDownload(info) }
                        }
                        actions.addView(retry)
                    }
                }
                card.addView(actions)
                page.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
                downloadRows.add(DownloadRowView(info.id, status, progress))
            }
        }
        addActionRow(page, "Atualizar lista", "Consultar novamente as transferências", "↻") { showDownloadsInfo() }
        addActionRow(page, "Limpar registos concluídos ou falhados", "Remove os registos locais; não apaga ficheiros já guardados", "×") {
            resumableTransfers.removeFinished()
            hlsSavedFiles.clear()
            saveStringList("hls_saved_files", hlsSavedFiles)
            downloadIds.toList().forEach { id ->
                val info = getDownloadInfo(id)
                if (info == null || info.status == DownloadManager.STATUS_SUCCESSFUL || info.status == DownloadManager.STATUS_FAILED) {
                    downloadIds.remove(id)
                    downloadSamples.remove(id)
                }
            }
            saveLongList("downloads", downloadIds)
            showDownloadsInfo()
        }
        scrollPanel(page, "downloads")
        if (available.any { it.status == DownloadManager.STATUS_RUNNING || it.status == DownloadManager.STATUS_PENDING || it.status == DownloadManager.STATUS_PAUSED } ||
            localTasks.any { it.state == ResumableTransferManager.State.RUNNING || it.state == ResumableTransferManager.State.QUEUED }) {
            downloadUiHandler.postDelayed(downloadUiRefresh, 1200L)
        }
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
            refreshExtensionConfig()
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
            refreshExtensionConfig()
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
            setSingleLine(true)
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
                    refreshExtensionConfig()
                    showProtection()
                }
            }
        }

        addSectionLabel(page, "Bloqueio de JavaScript por site")
        page.addView(text(
            "Desativa JavaScript apenas nos domínios que adicionares. Alguns sites podem deixar de funcionar corretamente. A alteração é aplicada ao abrir ou recarregar a página.",
            11f, secondaryText
        ).apply { setPadding(0, 0, 0, dp(10)) })
        val jsInputRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val jsHostInput = EditText(this).apply {
            hint = "site.exemplo.com"
            setHintTextColor(secondaryText); setTextColor(primaryText); textSize = 13f
            setSingleLine(true); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            background = rounded(surfaceColor, 11, dividerColor); setPadding(dp(12), 0, dp(12), 0)
        }
        jsInputRow.addView(jsHostInput, LinearLayout.LayoutParams(0, dp(46), 1f))
        val addJs = text("BLOQUEAR", 10f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; background = rounded(accentBlue, 10)
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener { addCustomJavaScriptBlockedHost(jsHostInput.text.toString()) }
        }
        jsInputRow.addView(addJs, LinearLayout.LayoutParams(-2, dp(46)).apply { marginStart = dp(8) })
        page.addView(jsInputRow)
        if (customJavaScriptBlockedHosts.isNotEmpty()) {
            addSectionLabel(page, "Sites sem JavaScript")
            customJavaScriptBlockedHosts.toList().forEach { host ->
                addActionRow(page, host, "JavaScript desativado neste domínio", "×") {
                    customJavaScriptBlockedHosts.remove(host)
                    saveStringList("custom_js_blocked_hosts", customJavaScriptBlockedHosts)
                    refreshExtensionConfig()
                    showProtection()
                }
            }
        }

        addSectionLabel(page, "Atividade")
        page.addView(text("Navegações de topo bloqueadas desde a instalação: ${blockedRequestCount.get()}", 12f, secondaryText).apply {
            setPadding(0, 0, 0, dp(14))
        })
        addSectionLabel(page, "Atividade dos últimos 7 dias")
        val days = (6 downTo 0).map { offset ->
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }.time
        }
        val dayKeys = days.map { SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(it) }
        val maxDaily = dayKeys.maxOfOrNull { blockedCountsByDay[it]?.get() ?: 0 }?.coerceAtLeast(1) ?: 1
        days.forEachIndexed { index, date ->
            val key = dayKeys[index]
            val count = blockedCountsByDay[key]?.get() ?: 0
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val dayLabel = SimpleDateFormat("dd/MM", Locale.getDefault()).format(date)
            row.addView(text(dayLabel, 10f, secondaryText).apply { gravity = Gravity.CENTER_VERTICAL },
                LinearLayout.LayoutParams(dp(46), dp(28)))
            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = maxDaily
                progress = count
            }
            row.addView(bar, LinearLayout.LayoutParams(0, dp(7), 1f).apply { marginEnd = dp(8) })
            row.addView(text(count.toString(), 10f, primaryText, true).apply { gravity = Gravity.CENTER },
                LinearLayout.LayoutParams(dp(34), dp(28)))
            page.addView(row)
        }

        addActionRow(page, "Repor contador", "Colocar o contador de bloqueios a zero", "↺") {
            blockedRequestCount.set(0)
            blockedCountsByDay.clear()
            preferences.edit().putInt("blocked_requests", 0).putString("blocked_daily", "{}").apply()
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
        addPageHeading(page, "Definições", "Todas as ferramentas e preferências do Deff Browser.")

        addSectionLabel(page, "Navegação")
        addActionRow(page, "Página inicial", "Abrir a página inicial") { showHome() }
        addActionRow(page, "Novo separador", "Abrir uma nova página") { addNewTab() }
        addActionRow(page, "Separadores (${tabs.size})", "Gerir páginas abertas") { showTabs() }
        addActionRow(page, "Navegação privada", "Abrir uma sessão privada isolada") {
            startActivity(Intent(this, PrivateBrowsingActivity::class.java))
        }

        addSectionLabel(page, "Ferramentas")
        addActionRow(page, "Pesquisa por voz", "Pesquisar usando o microfone") { startVoiceSearch() }
        addActionRow(page, "Pesquisa por imagens", "Pesquisar imagens na Web") { showImageSearchDialog() }
        addActionRow(page, "Modo de leitura", "Mostrar o conteúdo em formato de leitura") { activateReaderMode() }
        addActionRow(page, "Traduzir página", "Abrir a tradução da página atual") { translateCurrentPage() }
        if (readerOriginalUrl != null) {
            addActionRow(page, "Sair do modo de leitura", "Voltar à página original") { exitReaderMode() }
        }
        addActionRow(page, "Partilhar página", "Partilhar o endereço atual") { shareCurrentPage() }
        addToggleRow(page, "Análise automática de multimédia", "Desativada por padrão para poupar memória e bateria. A análise manual continua disponível.", autoMediaScan) {
            autoMediaScan = !autoMediaScan
            preferences.edit().putBoolean("auto_media_scan", autoMediaScan).apply()
            refreshExtensionConfig()
            showSettings()
            showMessage(if (autoMediaScan) "Análise automática ativada." else "Análise automática desativada.")
        }

        addSectionLabel(page, "Biblioteca e ficheiros")
        addActionRow(page, "Histórico", "Consultar ou limpar páginas visitadas") { showSimpleList("Histórico", history) }
        addActionRow(page, "Favoritos", "Consultar ou remover páginas guardadas") { showSimpleList("Favoritos", favorites) }
        addActionRow(page, "Transferências", "Progresso, pausa, retoma e ficheiros guardados") { showDownloadsInfo() }
        addActionRow(page, "Centro de capturas", "Gerir imagens, vídeos e áudio detetados") { showCaptureList() }

        addSectionLabel(page, "Privacidade e segurança")
        addActionRow(page, "Centro de proteção", "Pop-ups, filtros e JavaScript por domínio") { showProtection() }

        addSectionLabel(page, "Personalização")
        addActionRow(page, "Aparência e navegação", "Posição da barra e organização do navegador") { showAppearanceSettings() }
        addActionRow(page, "Leitura", "Tamanho do texto das páginas") { showReadingSettings() }

        addSectionLabel(page, "Aplicação")
        addActionRow(page, "Sobre o Deff Browser A", "Versão e informação da aplicação") { showAbout() }
        scrollPanel(page, "settings")
    }

    private fun showAppearanceSettings() {
        val page = pageContainer()
        addPageHeading(page, "Aparência e navegação", "Organização dos controlos do navegador.")
        addToggleRow(page, "Barra inferior", "Colocar o cabeçalho e a pesquisa na parte inferior.", toolbarAtBottom) {
            toolbarAtBottom = !toolbarAtBottom
            preferences.edit().putBoolean("toolbar_bottom", toolbarAtBottom).apply()
            buildInterface()
            if (currentScreen == "web" && !activeGeckoTab.url.isNullOrBlank()) attachActiveGeckoTab() else showHome()
            showMessage("Posição da barra atualizada.")
        }
        addActionRow(page, "Voltar às definições", "Regressar ao menu principal", "‹") { showSettings() }
        scrollPanel(page, "settings-appearance")
    }

    private fun showReadingSettings() {
        val page = pageContainer()
        addPageHeading(page, "Leitura", "Ajusta o tamanho do texto nas páginas web.")
        addActionRow(page, "Diminuir texto (${webTextZoom}%)", "Reduzir em 10 pontos", "−") {
            webTextZoom = (webTextZoom - 10).coerceAtLeast(70); applyTextZoom(); showReadingSettings()
        }
        addActionRow(page, "Aumentar texto (${webTextZoom}%)", "Aumentar em 10 pontos", "+") {
            webTextZoom = (webTextZoom + 10).coerceAtMost(150); applyTextZoom(); showReadingSettings()
        }
        addActionRow(page, "Repor tamanho do texto", "Voltar a 100%", "↺") {
            webTextZoom = 100; applyTextZoom(); showReadingSettings()
        }
        addActionRow(page, "Voltar às definições", "Regressar ao menu principal", "‹") { showSettings() }
        scrollPanel(page, "settings-reading")
    }

    private fun applyTextZoom() {
        tabs.forEach { it.settings.textZoom = webTextZoom }
        preferences.edit().putInt("web_text_zoom", webTextZoom).apply()
        showMessage("Tamanho do texto atualizado.")
    }

    private fun showAbout() {
        val page = pageContainer().apply { gravity = Gravity.CENTER_HORIZONTAL }
        val mark = text("D", 36f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(accentBlue, 22)
        }
        page.addView(mark, LinearLayout.LayoutParams(dp(76), dp(76)))
        page.addView(text("Deff Browser A", 24f, primaryText, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        })
        page.addView(text("Versão 1.2.0 · Arquitetura modular", 13f, accentCyan, true).apply { gravity = Gravity.CENTER })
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
            fullscreenGeckoTab != null -> hideCustomVideo()
            readerOriginalUrl != null && currentScreen == "web" -> exitReaderMode()
            currentScreen == "error" -> showHome()
            currentScreen != "web" && currentScreen != "home" -> {
                if (activeGeckoTab.url.isNullOrBlank()) showHome() else {
                    attachActiveGeckoTab()
                    if (!activeGeckoTab.url.isNullOrBlank()) addressBar.setText(activeGeckoTab.url)
                }
            }
            currentScreen == "web" && activeGeckoTab.canGoBack() -> activeGeckoTab.goBack()
            tabs.size > 1 -> closeTab(activeTabIndex)
            currentScreen == "web" -> showHome()
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        downloadUiHandler.removeCallbacks(downloadUiRefresh)
        downloadUiHandler.removeCallbacks(captureSaveRunnable)
        downloadUiHandler.removeCallbacks(captureUiRefreshRunnable)
        captureCoordinator.clear()
        if (fullscreenGeckoTab != null) hideCustomVideo()
        tabs.forEach { tab ->
            if (tab.parent is ViewGroup) (tab.parent as ViewGroup).removeView(tab)
            tab.close()
        }
        tabs.clear()
        super.onDestroy()
    }
}
