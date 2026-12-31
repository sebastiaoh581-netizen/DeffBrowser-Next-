package com.deff.browsera

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.FutureTask
import java.util.concurrent.Executors

/** HTTP downloader with persisted checkpoints and validated Range-based resume. */
class ResumableTransferManager(context: Context) {
    enum class State { QUEUED, RUNNING, PAUSED, COMPLETE, FAILED, CANCELLED }
    data class Task(
        val id: Long, val url: String, val name: String, val mime: String?,
        val userAgent: String?, val referer: String?, val cookie: String?,
        var bytes: Long, var total: Long, var state: State, var error: String?,
        val partPath: String, val finalPath: String,
        val hlsSegments: List<String> = emptyList(), val isHls: Boolean = false,
        var hlsIndex: Int = 0, val segmentPartPath: String = "", var committedBytes: Long = 0L,
        var parallelSegments: Int = 0
    )
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("deff_resumable_transfers", Context.MODE_PRIVATE)
    private val tasks = LinkedHashMap<Long, Task>()
    private val connections = ConcurrentHashMap<Long, HttpURLConnection>()
    private val segmentConnections = ConcurrentHashMap<Long, MutableSet<HttpURLConnection>>()
    // Three active HTTP tasks can each use up to four segments without serializing
    // all downloads behind a single shared four-thread range pool.
    private val segmentExecutor = Executors.newFixedThreadPool(12) { runnable ->
        Thread(runnable, "DeffRangeWorker").apply { isDaemon = true }
    }
    private val workers = ConcurrentHashMap<Long, FutureTask<Unit>>()
    private val executor = Executors.newFixedThreadPool(3) { runnable ->
        Thread(runnable, "DeffTransferWorker").apply { isDaemon = true }
    }
    private val sequence = AtomicLong(prefs.getLong("next_id", -1L).coerceAtMost(-1L))
    @Volatile var onChanged: (() -> Unit)? = null

    init { restore() }

    @Synchronized fun all(): List<Task> = tasks.values.toList().asReversed()
    @Synchronized fun get(id: Long): Task? = tasks[id]

    @Synchronized fun enqueue(url: String, name: String, mime: String?, userAgent: String?, referer: String?, cookie: String?): Long {
        val id = sequence.getAndDecrement()
        val dir = File(app.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir, "deff")
        if (!dir.exists()) dir.mkdirs()
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "download" }
        val task = Task(id, url, safe, mime, userAgent, referer, cookie, 0L, -1L, State.QUEUED, null,
            File(dir, "$id.part").absolutePath, File(dir, "${id}_$safe").absolutePath)
        tasks[id] = task
        persist(); start(id)
        return id
    }

    @Synchronized fun enqueueHls(playlistUrl: String, name: String, extension: String, segments: List<String>,
                                 userAgent: String?, referer: String?, cookie: String?): Long {
        require(segments.isNotEmpty()) { "A playlist não contém segmentos." }
        val id = sequence.getAndDecrement()
        val dir = File(app.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir, "deff")
        if (!dir.exists()) dir.mkdirs()
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100).ifBlank { "video" }
        val task = Task(id, playlistUrl, "$safe.$extension", when (extension) {
            "mp4" -> "video/mp4"; "mp3" -> "audio/mpeg"; "aac" -> "audio/aac"; else -> "video/mp2t"
        },
            userAgent, referer, cookie, 0L, -1L, State.QUEUED, null,
            File(dir, "$id.part").absolutePath, File(dir, "${id}_$safe.$extension").absolutePath,
            segments.toList(), true, 0, File(dir, "$id.segment.part").absolutePath)
        tasks[id] = task
        persist(); start(id)
        return id
    }

    @Synchronized fun pause(id: Long) {
        val task = tasks[id] ?: return
        if (task.state != State.RUNNING && task.state != State.QUEUED) return
        task.state = State.PAUSED
        connections[id]?.disconnect()
        segmentConnections[id]?.forEach { runCatching { it.disconnect() } }
        persist(); onChanged?.invoke()
    }

    @Synchronized fun resume(id: Long) {
        val task = tasks[id] ?: return
        if (task.state != State.PAUSED && task.state != State.FAILED) return
        task.state = State.QUEUED; task.error = null; persist(); start(id); onChanged?.invoke()
    }

    @Synchronized fun cancel(id: Long, deletePartial: Boolean = true) {
        val task = tasks.remove(id) ?: return
        task.state = State.CANCELLED
        connections.remove(id)?.disconnect()
        segmentConnections.remove(id)?.forEach { runCatching { it.disconnect() } }
        workers.remove(id)?.cancel(true)
        if (deletePartial) {
            File(task.partPath).delete()
            if (task.isHls) File(task.segmentPartPath).delete()
            File(task.partPath).parentFile?.listFiles()?.filter {
                it.name.startsWith(File(task.partPath).name + ".range") || it.name == File(task.partPath).name + ".assembling"
            }?.forEach { it.delete() }
        }
        persist(); onChanged?.invoke()
    }

    private fun start(id: Long) {
        if (workers[id]?.isDone == false) return
        lateinit var future: FutureTask<Unit>
        future = FutureTask { runTask(id, future) }
        workers[id] = future
        executor.execute(future)
    }

    private fun runTask(id: Long, worker: FutureTask<Unit>) {
        val task = synchronized(this) { tasks[id] } ?: run { workers.remove(id, worker); return }
        val latest = synchronized(this) { tasks[id] }
        if (latest == null || latest.state == State.PAUSED || latest.state == State.CANCELLED) {
            workers.remove(id, worker); return
        }
        if (task.isHls) {
            try { runHlsTask(id) } finally {
                workers.remove(id, worker)
                onChanged?.invoke()
                if (synchronized(this) { tasks[id]?.state == State.QUEUED }) start(id)
            }
            return
        }
        val canStart = synchronized(this) {
            val live = tasks[id]
            if (live == null || live.state == State.PAUSED || live.state == State.CANCELLED) false
            else { live.state = State.RUNNING; persist(); true }
        }
        if (!canStart) { workers.remove(id, worker); return }
        var connection: HttpURLConnection? = null
        try {
            val part = File(task.partPath)
            val parent = part.parentFile
            if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
                error("Não foi possível criar a pasta de transferência.")
            }
            val lastParallelPersisted = AtomicLong(0L)
            val parallelCompleted = ParallelRangeDownloader(
                executor = segmentExecutor,
                connectionsByTask = segmentConnections,
                taskId = id,
                url = task.url,
                userAgent = task.userAgent,
                referer = task.referer,
                cookie = task.cookie,
                partFile = part,
                onProgress = { bytes, total, count ->
                    synchronized(this) {
                        tasks[id]?.let { live ->
                            live.bytes = bytes
                            live.total = total
                            live.parallelSegments = count
                            if (live.state != State.PAUSED) live.state = State.RUNNING
                            if (bytes - lastParallelPersisted.get() >= 1_048_576L || bytes == total) {
                                lastParallelPersisted.set(bytes)
                                persist()
                                onChanged?.invoke()
                            }
                        }
                    }
                },
                isPaused = { synchronized(this) { tasks[id]?.state == State.PAUSED || tasks[id] == null } },
                commitAssembled = { assembled, destination ->
                    synchronized(this) {
                        val live = tasks[id]
                        if (live == null || live.state == State.PAUSED || live.state == State.CANCELLED) false
                        else {
                            if (destination.exists() && !destination.delete()) error("Não foi possível substituir o ficheiro parcial antigo.")
                            assembled.renameTo(destination)
                        }
                    }
                }
            ).download()
            if (parallelCompleted) {
                synchronized(this) {
                    tasks[id]?.let { live ->
                        if (live.state == State.PAUSED) throw InterruptedException("paused")
                        live.bytes = part.length()
                        live.total = part.length()
                        live.state = State.RUNNING
                        persist()
                    }
                }
            } else {
                // Servers without reliable byte-range support use the validated single-stream path.
                synchronized(this) { tasks[id]?.let { it.parallelSegments = 0; persist() } }
                var offset = if (part.exists()) part.length() else 0L
                val initialConnection = (URL(task.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000; readTimeout = 30000; instanceFollowRedirects = true
                    requestMethod = "GET"
                    if (offset > 0L) setRequestProperty("Range", "bytes=$offset-")
                    task.userAgent?.let { setRequestProperty("User-Agent", it) }
                    task.referer?.let { setRequestProperty("Referer", it) }
                    task.cookie?.let { setRequestProperty("Cookie", it) }
                }
                connection = initialConnection
                connections[id] = initialConnection
                var activeConnection = initialConnection
                var code = activeConnection.responseCode
                if (TransferResponsePolicy.requiresRestart(offset, code)) {
                    activeConnection.disconnect(); connections.remove(id)
                    part.delete(); offset = 0L
                    activeConnection = (URL(task.url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20000; readTimeout = 30000; instanceFollowRedirects = true
                        task.userAgent?.let { setRequestProperty("User-Agent", it) }
                        task.referer?.let { setRequestProperty("Referer", it) }
                        task.cookie?.let { setRequestProperty("Cookie", it) }
                    }
                    connection = activeConnection
                    connections[id] = activeConnection
                    code = activeConnection.responseCode
                    if (code != HttpURLConnection.HTTP_OK) error("O servidor não reiniciou a transferência corretamente (HTTP $code).")
                } else if (offset == 0L && !TransferResponsePolicy.isFreshResponseValid(code)) {
                    error("Resposta inicial inesperada: HTTP $code")
                }
                var confirmedTotal: Long? = null
                if (offset > 0L) {
                    val range = activeConnection.getHeaderField("Content-Range")
                        ?: error("Servidor não confirmou Content-Range; retoma recusada.")
                    val parsed = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)$", RegexOption.IGNORE_CASE)
                        .matchEntire(range.trim()) ?: error("Cabeçalho Content-Range inválido; retoma recusada.")
                    val rangeStart = parsed.groupValues[1].toLongOrNull() ?: error("Início de Content-Range inválido.")
                    val rangeEnd = parsed.groupValues[2].toLongOrNull() ?: error("Fim de Content-Range inválido.")
                    val rangeTotal = parsed.groupValues[3].toLongOrNull()
                        ?: error("O servidor não informou o tamanho total; retoma recusada por segurança.")
                    if (rangeStart != offset || rangeEnd < rangeStart || rangeEnd != rangeTotal - 1L) {
                        error("O servidor devolveu um intervalo incompleto ou diferente do solicitado.")
                    }
                    confirmedTotal = rangeTotal
                    val declaredLength = activeConnection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                    if (declaredLength >= 0L && declaredLength != rangeEnd - rangeStart + 1L) {
                        error("O tamanho anunciado para o intervalo não corresponde ao Content-Range.")
                    }
                }
                val contentLength = activeConnection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                synchronized(this) {
                    val live = tasks[id] ?: return
                    if (live.state == State.PAUSED) throw InterruptedException("paused")
                    live.total = confirmedTotal ?: if (contentLength >= 0L) offset + contentLength else -1L
                    live.bytes = offset; live.state = State.RUNNING; live.parallelSegments = 0; persist()
                }
                var lastPersistedBytes = offset
                activeConnection.inputStream.use { input ->
                    FileOutputStream(part, offset > 0L).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (Thread.currentThread().isInterrupted) throw InterruptedException()
                            synchronized(this) { if (tasks[id]?.state == State.PAUSED) throw InterruptedException("paused") }
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            synchronized(this) {
                                tasks[id]?.let { live ->
                                    live.bytes += count
                                    if (live.bytes - lastPersistedBytes >= 1_048_576L) {
                                        persist()
                                        lastPersistedBytes = live.bytes
                                    }
                                }
                            }
                        }
                        output.fd.sync()
                    }
                }
            }
            synchronized(this) {
                tasks[id]?.let { live ->
                    if (live.state == State.PAUSED) throw InterruptedException("paused")
                    val destination = File(live.finalPath)
                    if (destination.exists()) destination.delete()
                    if (!part.renameTo(destination)) error("Não foi possível guardar o ficheiro final.")
                    live.bytes = destination.length(); live.total = destination.length(); live.state = State.COMPLETE
                    destination.parentFile?.listFiles()?.filter {
                        it.name.startsWith(part.name + ".range") || it.name == part.name + ".assembling"
                    }?.forEach { it.delete() }
                    persist()
                }
            }
        } catch (_: InterruptedException) {
            synchronized(this) { tasks[id]?.let { if (it.state != State.PAUSED && it.state != State.QUEUED) it.state = State.CANCELLED; it.bytes = File(it.partPath).length(); persist() } }
        } catch (e: Exception) {
            synchronized(this) {
                tasks[id]?.let { live ->
                    live.bytes = File(live.partPath).length()
                    if (live.state != State.PAUSED && live.state != State.QUEUED) {
                        live.state = State.FAILED
                        live.error = e.message ?: "Erro de rede"
                    }
                    persist()
                }
            }
        } finally {
            connection?.disconnect(); connections.remove(id)
            workers.remove(id, worker)
            onChanged?.invoke()
            if (synchronized(this) { tasks[id]?.state == State.QUEUED }) start(id)
        }
    }

    /** Downloads each HLS VOD segment to a resumable temporary file, then appends it in playlist order. */
    private fun runHlsTask(id: Long) {
        var connection: HttpURLConnection? = null
        try {
            val task = synchronized(this) { tasks[id] } ?: return
            synchronized(this) {
                val live = tasks[id] ?: throw InterruptedException("cancelled")
                if (live.state == State.PAUSED || live.state == State.CANCELLED) throw InterruptedException("paused")
                live.state = State.RUNNING; persist()
            }
            val outputPart = File(task.partPath)
            outputPart.parentFile?.mkdirs()
            val segmentPart = File(task.segmentPartPath)
            // Recover safely if the process stopped between appending a segment and persisting its index.
            synchronized(this) {
                val current = tasks[id] ?: throw InterruptedException("cancelled")
                if (outputPart.length() > current.committedBytes) {
                    java.io.RandomAccessFile(outputPart, "rw").use { it.setLength(current.committedBytes) }
                } else if (outputPart.length() < current.committedBytes) {
                    error("O ficheiro parcial HLS está incompleto; a retoma foi interrompida para evitar corrupção.")
                }
            }
            while (true) {
                val live = synchronized(this) {
                    val current = tasks[id] ?: throw InterruptedException("cancelled")
                    if (current.state == State.PAUSED) throw InterruptedException("paused")
                    if (current.hlsIndex >= current.hlsSegments.size) null else current
                } ?: break
                val segmentUrl = live.hlsSegments[live.hlsIndex]
                var offset = if (segmentPart.exists()) segmentPart.length() else 0L
                val initialSegmentConnection = (URL(segmentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20000; readTimeout = 30000; instanceFollowRedirects = true
                    requestMethod = "GET"
                    if (offset > 0L) setRequestProperty("Range", "bytes=$offset-")
                    live.userAgent?.let { setRequestProperty("User-Agent", it) }
                    live.referer?.let { setRequestProperty("Referer", it) }
                    val segmentCookie = live.cookie?.takeIf { URL(live.url).host.equals(URL(segmentUrl).host, ignoreCase = true) }
                    segmentCookie?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
                }
                connection = initialSegmentConnection
                connections[id] = initialSegmentConnection
                var activeSegmentConnection = initialSegmentConnection
                var code = activeSegmentConnection.responseCode
                if (offset > 0L && code != HttpURLConnection.HTTP_PARTIAL) {
                    activeSegmentConnection.disconnect(); connections.remove(id); segmentPart.delete(); offset = 0L
                    activeSegmentConnection = (URL(segmentUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 20000; readTimeout = 30000; instanceFollowRedirects = true
                        live.userAgent?.let { setRequestProperty("User-Agent", it) }
                        live.referer?.let { setRequestProperty("Referer", it) }
                        val segmentCookie = live.cookie?.takeIf { URL(live.url).host.equals(URL(segmentUrl).host, ignoreCase = true) }
                        segmentCookie?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
                    }
                    connection = activeSegmentConnection
                    connections[id] = activeSegmentConnection
                    code = activeSegmentConnection.responseCode
                }
                var expectedSegmentLength = -1L
                if (offset > 0L) {
                    if (code != HttpURLConnection.HTTP_PARTIAL) error("O servidor não confirmou a retoma do segmento HLS (HTTP $code).")
                    val header = activeSegmentConnection.getHeaderField("Content-Range") ?: error("Content-Range ausente no segmento HLS.")
                    val match = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+)$", RegexOption.IGNORE_CASE).matchEntire(header.trim())
                        ?: error("Content-Range inválido no segmento HLS.")
                    val start = match.groupValues[1].toLong(); val end = match.groupValues[2].toLong(); val total = match.groupValues[3].toLong()
                    if (start != offset || end < start || end != total - 1L) error("Intervalo de retoma HLS inconsistente.")
                    expectedSegmentLength = total
                    val declared = activeSegmentConnection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                    if (declared >= 0L && declared != end - start + 1L) error("Tamanho do intervalo HLS inconsistente.")
                } else if (code != HttpURLConnection.HTTP_OK) error("Falha ao obter segmento HLS: HTTP $code")
                if (expectedSegmentLength < 0L) {
                    val declared = activeSegmentConnection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                    if (declared >= 0L) expectedSegmentLength = declared
                }
                synchronized(this) {
                    val current = tasks[id] ?: throw InterruptedException("cancelled")
                    if (current.state == State.PAUSED) throw InterruptedException("paused")
                    current.state = State.RUNNING
                    current.bytes = (if (outputPart.exists()) outputPart.length() else 0L) + offset
                    persist()
                }
                activeSegmentConnection.inputStream.use { input ->
                    FileOutputStream(segmentPart, offset > 0L).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (Thread.currentThread().isInterrupted) throw InterruptedException()
                            synchronized(this) { if (tasks[id]?.state == State.PAUSED) throw InterruptedException("paused") }
                            val count = input.read(buffer); if (count < 0) break
                            output.write(buffer, 0, count)
                            synchronized(this) { tasks[id]?.let { it.bytes = (if (outputPart.exists()) outputPart.length() else 0L) + segmentPart.length() } }
                        }
                        output.fd.sync()
                    }
                }
                if (expectedSegmentLength >= 0L && segmentPart.length() != expectedSegmentLength) {
                    error("O segmento HLS terminou com tamanho diferente do anunciado.")
                }
                activeSegmentConnection.disconnect(); connections.remove(id); connection = null
                FileOutputStream(outputPart, true).use { out -> segmentPart.inputStream().use { input -> input.copyTo(out) }; out.fd.sync() }
                segmentPart.delete()
                synchronized(this) {
                    val current = tasks[id] ?: throw InterruptedException("cancelled")
                    current.hlsIndex += 1
                    current.bytes = outputPart.length()
                    current.committedBytes = outputPart.length()
                    current.total = -1L
                    persist()
                }
                onChanged?.invoke()
            }
            synchronized(this) {
                tasks[id]?.let { current ->
                    if (current.state == State.PAUSED) throw InterruptedException("paused")
                    if (current.hlsIndex != current.hlsSegments.size) error("A captura HLS não terminou todos os segmentos.")
                    val destination = File(current.finalPath)
                    if (destination.exists()) destination.delete()
                    if (!outputPart.renameTo(destination)) error("Não foi possível guardar o vídeo HLS final.")
                    current.bytes = destination.length(); current.total = destination.length(); current.state = State.COMPLETE
                    persist()
                }
            }
        } catch (_: InterruptedException) {
            synchronized(this) { tasks[id]?.let { current ->
                if (current.state != State.PAUSED && current.state != State.QUEUED) current.state = State.CANCELLED
                current.bytes = (File(current.partPath).takeIf { it.exists() }?.length() ?: 0L) +
                    (File(current.segmentPartPath).takeIf { it.exists() }?.length() ?: 0L)
                persist()
            } }
        } catch (e: Exception) {
            synchronized(this) { tasks[id]?.let { current ->
                current.bytes = (File(current.partPath).takeIf { it.exists() }?.length() ?: 0L) +
                    (File(current.segmentPartPath).takeIf { it.exists() }?.length() ?: 0L)
                if (current.state != State.PAUSED && current.state != State.QUEUED) {
                    current.state = State.FAILED; current.error = e.message ?: "Erro HLS"
                }
                persist()
            } }
        } finally {
            connection?.disconnect(); connections.remove(id)
            onChanged?.invoke()
        }
    }

    @Synchronized fun removeFinished() {
        tasks.entries.removeAll { (_, t) -> t.state == State.COMPLETE || t.state == State.FAILED }
        persist(); onChanged?.invoke()
    }

    @Synchronized private fun persist() {
        val array = JSONArray()
        tasks.values.forEach { t -> array.put(JSONObject().apply {
            put("id", t.id); put("url", t.url); put("name", t.name); put("mime", t.mime)
            put("ua", t.userAgent); put("referer", t.referer)
            put("bytes", t.bytes); put("total", t.total); put("state", t.state.name); put("error", t.error)
            put("part", t.partPath); put("final", t.finalPath)
            put("isHls", t.isHls); put("hlsIndex", t.hlsIndex)
            put("hlsSegments", JSONArray(t.hlsSegments)); put("segmentPart", t.segmentPartPath)
            put("committedBytes", t.committedBytes); put("parallelSegments", t.parallelSegments)
        }) }
        prefs.edit().putString("tasks", array.toString()).putLong("next_id", sequence.get()).apply()
    }

    private fun restore() {
        try {
            val array = JSONArray(prefs.getString("tasks", "[]") ?: "[]")
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i); val id = o.getLong("id")
                val storedState = runCatching { State.valueOf(o.optString("state")) }.getOrDefault(State.PAUSED)
                val finalPath = o.getString("final")
                val finalExists = File(finalPath).isFile
                val state = when {
                    finalExists -> State.COMPLETE
                    storedState == State.COMPLETE -> State.FAILED
                    else -> storedState
                }
                val wasInterrupted = state == State.RUNNING || state == State.QUEUED
                val restored = if (wasInterrupted) State.PAUSED else state
                val restoredError = when {
                    storedState == State.COMPLETE && !finalExists -> "O ficheiro final não foi encontrado."
                    else -> o.optString("error").takeIf { it != "" }
                }
                val task = Task(id, o.getString("url"), o.getString("name"), o.optString("mime").takeIf { it != "" },
                    o.optString("ua").takeIf { it != "" }, o.optString("referer").takeIf { it != "" },
                    null, o.optLong("bytes"), o.optLong("total", -1L), restored,
                    restoredError, o.getString("part"), finalPath,
                    (o.optJSONArray("hlsSegments") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getString(it) } },
                    o.optBoolean("isHls", false), o.optInt("hlsIndex", 0), o.optString("segmentPart").takeIf { it.isNotBlank() } ?: (o.getString("part") + ".segment"),
                    o.optLong("committedBytes", o.optLong("bytes", 0L)), o.optInt("parallelSegments", 0))
                if (restored != State.CANCELLED) {
                    if (wasInterrupted && task.isHls) File(task.segmentPartPath).delete()
                    tasks[id] = task
                }
            }
        } catch (_: Exception) { }
    }
}

/** Process-wide queue shared by the browser Activity and the foreground keep-alive service. */
object ResumableTransferManagerProvider {
    @Volatile private var instance: ResumableTransferManager? = null
    fun get(context: Context): ResumableTransferManager {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: ResumableTransferManager(context.applicationContext).also { instance = it }
        }
    }
}
