package com.deff.browsera

import android.content.Context
import cn.enaium.aria2.Aria2
import cn.enaium.aria2.DownloadEvent
import cn.enaium.aria2.DownloadStatus
import cn.enaium.aria2.RunMode
import cn.enaium.aria2.Session
import cn.enaium.aria2.SessionConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.LinkedBlockingQueue

/**
 * Process-wide aria2 session for BitTorrent and magnet transfers.
 * HTTPS browser downloads stay on the native HTTP range engine because the
 * currently published ARM64 aria2 build has no TLS backend enabled.
 */
class Aria2TorrentEngine(context: Context) {
    data class Task(
        val gid: String,
        val title: String,
        val source: String,
        val isTorrent: Boolean,
        val status: String,
        val bytes: Long,
        val total: Long,
        val speed: Int,
        val peers: Int,
        val errorCode: Int,
        val outputPath: String
    )

    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("deff_aria2_tasks", Context.MODE_PRIVATE)
    private val downloadDirectory = File(
        app.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir,
        "deff"
    ).apply { mkdirs() }
    private val sessionFile = File(app.filesDir, "aria2-session.txt")
    private val commands = LinkedBlockingQueue<(Session) -> Unit>()
    private val lock = Any()
    private val tasks = LinkedHashMap<String, Task>()
    @Volatile private var ready = false
    @Volatile private var engineError: String? = null
    @Volatile private var lastActiveCount = 0
    @Volatile var onChanged: (() -> Unit)? = null

    init {
        restoreSnapshots()
        Thread(::engineLoop, "DeffAria2Engine").apply { isDaemon = true; start() }
    }

    fun all(): List<Task> = synchronized(lock) { tasks.values.toList().asReversed() }
    fun get(gid: String): Task? = synchronized(lock) { tasks[gid] }
    fun isReady(): Boolean = ready
    fun errorMessage(): String? = engineError
    fun hasActive(): Boolean = synchronized(lock) {
        tasks.values.any { it.status == "ACTIVE" || it.status == "WAITING" }
    }

    fun addMagnet(uri: String, onResult: (Result<String>) -> Unit = {}) {
        val normalized = uri.trim()
        if (normalized.length > 16_384 || !normalized.startsWith("magnet:", ignoreCase = true) || !normalized.contains("xt=urn:bt", ignoreCase = true)) {
            onResult(Result.failure(IllegalArgumentException("O endereço magnet não parece válido ou é demasiado longo.")))
            return
        }
        commands.offer { session ->
            runCatching {
                val gid = session.addUri(
                    listOf(normalized),
                    mapOf("seed-time" to "0", "bt-save-metadata" to "true", "file-allocation" to "none")
                )
                val key = Aria2.gidToHex(gid)
                synchronized(lock) {
                    tasks[key] = Task(key, "A obter metadados do magnet…", normalized, true,
                        "WAITING", 0L, 0L, 0, 0, 0, "")
                    persistSnapshots()
                }
                key
            }.onSuccess { engineError = null; onResult(Result.success(it)); notifyChanged() }
                .onFailure { onResult(Result.failure(it)); notifyChanged() }
        }
        notifyChanged()
    }

    fun addTorrent(torrentFile: File, onResult: (Result<String>) -> Unit = {}) {
        if (!torrentFile.isFile || !torrentFile.name.endsWith(".torrent", ignoreCase = true)) {
            onResult(Result.failure(IllegalArgumentException("Seleciona um ficheiro .torrent válido.")))
            return
        }
        commands.offer { session ->
            runCatching {
                val gid = session.addTorrent(
                    torrentFile.absolutePath,
                    options = mapOf("seed-time" to "0", "file-allocation" to "none")
                )
                val key = Aria2.gidToHex(gid)
                synchronized(lock) {
                    tasks[key] = Task(key, torrentFile.nameWithoutExtension, torrentFile.absolutePath, true,
                        "WAITING", 0L, 0L, 0, 0, 0, "")
                    persistSnapshots()
                }
                key
            }.onSuccess { engineError = null; onResult(Result.success(it)); notifyChanged() }
                .onFailure { onResult(Result.failure(it)); notifyChanged() }
        }
        notifyChanged()
    }

    fun pause(gidHex: String) = enqueueControl(gidHex, "PAUSED") { session, gid -> session.pauseDownload(gid) }
    fun resume(gidHex: String) = enqueueControl(gidHex, "WAITING") { session, gid -> session.unpauseDownload(gid) }
    fun cancel(gidHex: String) = enqueueControl(gidHex, "REMOVED") { session, gid -> session.removeDownload(gid, force = true) }

    private fun enqueueControl(gidHex: String, targetStatus: String, action: (Session, ULong) -> Unit) {
        val gid = runCatching { gidHex.toULong(16) }.getOrNull() ?: return
        commands.offer { session ->
            val succeeded = runCatching { action(session, gid) }.onSuccess { engineError = null }.onFailure {
                engineError = it.message ?: "Falha ao controlar a transferência aria2."
            }.isSuccess
            if (succeeded && gidHex.isNotBlank()) {
                synchronized(lock) {
                    tasks[gidHex]?.let { old ->
                        val nextStatus = if (old.status == "COMPLETE" || old.status == "ERROR") old.status else targetStatus
                        tasks[gidHex] = old.copy(status = nextStatus)
                        persistSnapshots()
                    }
                }
            }
            notifyChanged()
        }
    }

    private fun engineLoop() {
        var session: Session? = null
        var initialized = false
        try {
            initialized = Aria2.libraryInit()
            if (!initialized) error("Não foi possível inicializar a biblioteca aria2.")
            if (!downloadDirectory.isDirectory && !downloadDirectory.mkdirs()) {
                error("Não foi possível preparar a pasta de transferências BitTorrent.")
            }
            sessionFile.parentFile?.mkdirs()
            if (!sessionFile.exists()) sessionFile.createNewFile()
            val options = mutableMapOf(
                "dir" to downloadDirectory.absolutePath,
                "file-allocation" to "none",
                "max-concurrent-downloads" to "3",
                "max-connection-per-server" to "8",
                "continue" to "true",
                "seed-time" to "0",
                "bt-save-metadata" to "true",
                "enable-dht" to "true",
                "enable-dht6" to "true",
                "bt-enable-lpd" to "true",
                "bt-max-peers" to "50",
                "save-session" to sessionFile.absolutePath,
                "input-file" to sessionFile.absolutePath,
                "save-session-interval" to "15",
                "keep-unfinished-downloads" to "true"
            )
            val activeSession = Aria2.sessionNew(options, SessionConfig(
                keepRunning = true,
                useSignalHandler = false,
                onDownloadEvent = { _, event, gid ->
                    val key = Aria2.gidToHex(gid)
                    synchronized(lock) {
                        tasks[key]?.let { old ->
                            val status = when (event) {
                                DownloadEvent.START -> "ACTIVE"
                                DownloadEvent.PAUSE -> "PAUSED"
                                DownloadEvent.STOP -> old.status
                                DownloadEvent.COMPLETE, DownloadEvent.BT_COMPLETE -> "COMPLETE"
                                DownloadEvent.ERROR -> "ERROR"
                            }
                            tasks[key] = old.copy(status = status)
                            persistSnapshots()
                        }
                    }
                    notifyChanged()
                }
            ))
            session = activeSession
            ready = true
            engineError = null
            notifyChanged()
            while (!Thread.currentThread().isInterrupted) {
                var command = commands.poll()
                while (command != null) {
                    runCatching { command(activeSession) }.onFailure {
                        engineError = it.message ?: "Falha ao executar comando aria2."
                    }
                    command = commands.poll()
                }
                activeSession.run(RunMode.ONCE)
                refreshSnapshots(activeSession)
                Thread.sleep(750L)
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (e: Throwable) {
            engineError = e.message ?: e.javaClass.simpleName
            ready = false
            notifyChanged()
        } finally {
            ready = false
            runCatching { session?.close() }
            if (initialized) runCatching { Aria2.libraryDeinit() }
            notifyChanged()
        }
    }

    private fun refreshSnapshots(session: Session) {
        val gids = synchronized(lock) { tasks.keys.toList() }
        var activeCount = 0
        var changed = false
        gids.forEach { key ->
            val gid = runCatching { key.toULong(16) }.getOrNull() ?: return@forEach
            runCatching { session.getDownloadHandle(gid) }.getOrNull()?.use { handle ->
                val state = when (handle.status) {
                    DownloadStatus.ACTIVE -> "ACTIVE"
                    DownloadStatus.WAITING -> "WAITING"
                    DownloadStatus.PAUSED -> "PAUSED"
                    DownloadStatus.COMPLETE -> "COMPLETE"
                    DownloadStatus.ERROR -> "ERROR"
                    DownloadStatus.REMOVED -> "REMOVED"
                }
                if (state == "ACTIVE" || state == "WAITING") activeCount++
                val file = handle.files.firstOrNull()
                val title = handle.btMetaInfo.name.takeIf { it.isNotBlank() }
                    ?: file?.path?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                    ?: synchronized(lock) { tasks[key]?.title }
                    ?: "Transferência BitTorrent"
                val output = file?.path.orEmpty()
                val updated = Task(key, title, synchronized(lock) { tasks[key]?.source.orEmpty() }, true,
                    state, handle.completedLength, handle.totalLength, handle.downloadSpeed,
                    handle.connections, handle.errorCode, output)
                synchronized(lock) {
                    val previous = tasks[key]
                    if (previous != null) {
                        val meaningfulChange = previous.status != updated.status ||
                            previous.title != updated.title || previous.total != updated.total ||
                            previous.peers != updated.peers ||
                            kotlin.math.abs(previous.bytes - updated.bytes) >= 256L * 1024L
                        tasks[key] = updated
                        if (meaningfulChange) {
                            persistSnapshots()
                            changed = true
                        }
                    }
                }
            }
        }
        if (activeCount != lastActiveCount) {
            lastActiveCount = activeCount
            changed = true
        }
        if (changed) notifyChanged()
    }

    private fun notifyChanged() {
        runCatching { onChanged?.invoke() }
    }

    private fun persistSnapshots() {
        val array = JSONArray()
        tasks.values.forEach { task -> array.put(JSONObject().apply {
            put("gid", task.gid); put("title", task.title); put("source", task.source)
            put("isTorrent", task.isTorrent); put("status", task.status)
            put("bytes", task.bytes); put("total", task.total); put("speed", task.speed)
            put("peers", task.peers); put("errorCode", task.errorCode); put("outputPath", task.outputPath)
        }) }
        preferences.edit().putString("tasks", array.toString()).apply()
    }

    private fun restoreSnapshots() {
        runCatching {
            val array = JSONArray(preferences.getString("tasks", "[]") ?: "[]")
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val gid = item.optString("gid")
                if (gid.isNotBlank()) tasks[gid] = Task(
                    gid, item.optString("title", "Transferência BitTorrent"), item.optString("source"),
                    item.optBoolean("isTorrent", true),
                    if (item.optString("status") == "ACTIVE" || item.optString("status") == "WAITING") "PAUSED" else item.optString("status", "PAUSED"),
                    item.optLong("bytes"), item.optLong("total"), item.optInt("speed"),
                    item.optInt("peers"), item.optInt("errorCode"), item.optString("outputPath")
                )
            }
        }
    }
}

object Aria2TorrentEngineProvider {
    @Volatile private var instance: Aria2TorrentEngine? = null
    fun get(context: Context): Aria2TorrentEngine {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: Aria2TorrentEngine(context.applicationContext).also { instance = it }
        }
    }
    fun peek(): Aria2TorrentEngine? = instance
}
