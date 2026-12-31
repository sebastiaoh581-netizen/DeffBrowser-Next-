package com.deff.browsera

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Multi-connection HTTP range downloader. It only takes over when a byte-range
 * probe proves that the origin serves a stable, known-length 206 response.
 * Each range is stored in its own checkpoint file and assembled in order.
 */
internal class ParallelRangeDownloader(
    private val executor: ExecutorService,
    private val connectionsByTask: ConcurrentHashMap<Long, MutableSet<HttpURLConnection>>,
    private val taskId: Long,
    private val url: String,
    private val userAgent: String?,
    private val referer: String?,
    private val cookie: String?,
    private val partFile: File,
    private val segmentCount: Int = 4,
    private val onProgress: (Long, Long, Int) -> Unit,
    private val isPaused: () -> Boolean,
    private val commitAssembled: (File, File) -> Boolean
) {
    data class Probe(val total: Long, val validatorName: String?, val validatorValue: String?)

    /** Returns false when the server does not safely support parallel ranges. */
    fun download(): Boolean {
        val probe = probe() ?: run { clearOldRanges(); return false }
        if (probe.total < MIN_PARALLEL_SIZE) { clearOldRanges(); return false }
        val safeSegmentCount = segmentCount.coerceIn(2, MAX_SEGMENTS)
        val count = minOf(safeSegmentCount, (probe.total / MIN_SEGMENT_SIZE).coerceAtMost(MAX_SEGMENTS.toLong()).toInt().coerceAtLeast(2))
        val metadata = File(partFile.parentFile, partFile.name + ".range.meta")
        // A checkpoint is reusable only when the URL, validator and exact range layout match.
        // This prevents old byte ranges from being combined after a resource or layout change.
        val validatorFingerprint = listOf(
            url, probe.total.toString(), probe.validatorName.orEmpty(),
            probe.validatorValue.orEmpty(), count.toString()
        ).joinToString("\n")
        val storedFingerprint = if (metadata.exists()) runCatching { metadata.readText() }.getOrNull() else null
        val matchingCheckpoint = storedFingerprint == validatorFingerprint
        if (!matchingCheckpoint) {
            clearOldRanges()
            val temporaryMetadata = File(metadata.parentFile, metadata.name + ".tmp")
            temporaryMetadata.writeText(validatorFingerprint)
            if (!temporaryMetadata.renameTo(metadata)) error("Não foi possível guardar a validação da transferência paralela.")
        }
        if (matchingCheckpoint && partFile.exists() && partFile.length() == probe.total) {
            onProgress(probe.total, probe.total, count)
            return true
        }
        val ranges = (0 until count).map { index ->
            val start = (probe.total * index) / count
            val end = (probe.total * (index + 1)) / count - 1L
            Range(index, start, end, File(partFile.parentFile, "${partFile.name}.range$index"))
        }
        val connections = connectionsByTask.computeIfAbsent(taskId) { ConcurrentHashMap.newKeySet<HttpURLConnection>() }
        val futures = ArrayList<Future<*>>(ranges.size)
        try {
            ranges.forEach { range ->
                futures += executor.submit {
                    downloadRangeWithRetry(range, probe, connections, probe.total)
                }
            }
            futures.forEach { it.get() }
            checkPaused()
            val assembled = File(partFile.parentFile, "${partFile.name}.assembling")
            if (assembled.exists()) assembled.delete()
            FileOutputStream(assembled).use { output ->
                ranges.sortedBy { it.index }.forEach { range ->
                    checkPaused()
                    if (!range.file.exists() || range.file.length() != range.length) {
                        error("Uma parte da transferência paralela está incompleta.")
                    }
                    range.file.inputStream().use { input -> input.copyTo(output, 128 * 1024) }
                }
                output.fd.sync()
            }
            if (assembled.length() != probe.total) error("O ficheiro montado não corresponde ao tamanho original.")
            checkPaused()
            if (!commitAssembled(assembled, partFile)) {
                checkPaused()
                error("Não foi possível finalizar a montagem das partes.")
            }
            onProgress(probe.total, probe.total, count)
            return true
        } catch (e: Exception) {
            futures.forEach { it.cancel(true) }
            if (isPaused()) throw InterruptedException("paused")
            val cause = e.cause ?: e
            if (cause is InterruptedException) throw cause
            throw IllegalStateException(cause.message ?: "Falha numa ligação paralela.", cause)
        } finally {
            connectionsByTask.remove(taskId)?.forEach { runCatching { it.disconnect() } }
            if (isPaused()) File(partFile.parentFile, partFile.name + ".assembling").delete()
        }
    }

    private fun probe(): Probe? {
        checkPaused()
        val connection = openConnection().apply {
            requestMethod = "GET"
            setRequestProperty("Range", "bytes=0-0")
        }
        val set = connectionsByTask.computeIfAbsent(taskId) { ConcurrentHashMap.newKeySet<HttpURLConnection>() }
        set.add(connection)
        return try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_PARTIAL) return null
            val header = connection.getHeaderField("Content-Range") ?: return null
            val match = CONTENT_RANGE.matchEntire(header.trim()) ?: return null
            val start = match.groupValues[1].toLongOrNull() ?: return null
            val end = match.groupValues[2].toLongOrNull() ?: return null
            val total = match.groupValues[3].toLongOrNull() ?: return null
            if (start != 0L || end != 0L || total <= 0L) return null
            val etag = connection.getHeaderField("ETag")?.takeIf { it.isNotBlank() && !it.startsWith("W/") }
            val modified = connection.getHeaderField("Last-Modified")?.takeIf { it.isNotBlank() }
            val validator = etag ?: modified ?: return null
            Probe(total, "If-Range", validator)
        } finally {
            runCatching { connection.inputStream?.close() }
            connection.disconnect()
            set.remove(connection)
        }
    }

    /** Retries transient network/server failures while preserving the verified byte checkpoint. */
    private fun downloadRangeWithRetry(
        range: Range,
        probe: Probe,
        activeConnections: MutableSet<HttpURLConnection>,
        total: Long
    ) {
        var attempt = 0
        while (true) {
            checkPaused()
            try {
                downloadRange(range, probe, activeConnections, total)
                return
            } catch (error: IOException) {
                if (attempt >= MAX_RANGE_RETRIES) throw error
                val delay = RETRY_BASE_DELAY_MS * (1L shl attempt)
                attempt++
                checkPaused()
                try {
                    Thread.sleep(delay)
                } catch (interrupted: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw interrupted
                }
            }
        }
    }

    private fun downloadRange(
        range: Range,
        probe: Probe,
        activeConnections: MutableSet<HttpURLConnection>,
        total: Long
    ) {
        checkPaused()
        val expectedLength = range.length
        var offset = if (range.file.exists()) range.file.length() else 0L
        if (offset > expectedLength) {
            if (!range.file.delete()) error("Não foi possível reiniciar uma parte inválida.")
            offset = 0L
        }
        if (offset == expectedLength) {
            publishProgress(total, activeConnections.size)
            return
        }
        val requestedStart = range.start + offset
        val connection = openConnection().apply {
            requestMethod = "GET"
            setRequestProperty("Range", "bytes=$requestedStart-${range.end}")
            if (probe.validatorName != null && probe.validatorValue != null) {
                setRequestProperty(probe.validatorName, probe.validatorValue)
            }
        }
        activeConnections.add(connection)
        try {
            val code = connection.responseCode
            if (code == 408 || code == 429 || code in 500..599) {
                throw IOException("Falha temporária do servidor na parte ${range.index + 1} (HTTP $code).")
            }
            if (code != HttpURLConnection.HTTP_PARTIAL) error("O servidor deixou de respeitar Range (HTTP $code).")
            val header = connection.getHeaderField("Content-Range") ?: error("Content-Range ausente numa ligação paralela.")
            val match = CONTENT_RANGE.matchEntire(header.trim()) ?: error("Content-Range inválido numa ligação paralela.")
            val actualStart = match.groupValues[1].toLong()
            val actualEnd = match.groupValues[2].toLong()
            val actualTotal = match.groupValues[3].toLong()
            if (actualStart != requestedStart || actualEnd != range.end || actualTotal != total) {
                error("O servidor devolveu um intervalo diferente do solicitado.")
            }
            val expectedRemaining = range.end - requestedStart + 1L
            val declared = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            if (declared >= 0L && declared != expectedRemaining) error("Content-Length não corresponde ao intervalo pedido.")
            connection.inputStream.use { input ->
                FileOutputStream(range.file, offset > 0L).use { output ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        checkPaused()
                        if (Thread.currentThread().isInterrupted) throw InterruptedException()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        val current = range.file.length()
                        if (current > expectedLength) error("A ligação recebeu mais dados do que o intervalo permitido.")
                        publishProgress(total, activeConnections.size)
                    }
                    output.fd.sync()
                }
            }
            if (range.file.length() != expectedLength) error("A parte ${range.index + 1} terminou incompleta.")
        } finally {
            connection.disconnect()
            activeConnections.remove(connection)
        }
    }

    private fun clearOldRanges() {
        val directory = partFile.parentFile ?: return
        val prefix = partFile.name + ".range"
        directory.listFiles()?.filter {
            it.name.startsWith(prefix) || it.name == partFile.name + ".assembling"
        }?.forEach { it.delete() }
    }

    private fun publishProgress(total: Long, activeConnections: Int) {
        val directory = partFile.parentFile ?: return
        val prefix = partFile.name + ".range"
        val completed = directory.listFiles()?.filter {
            it.name.startsWith(prefix) && it.name.removePrefix(prefix).toIntOrNull() != null
        }?.sumOf { it.length() } ?: 0L
        onProgress(completed.coerceAtMost(total), total, activeConnections)
    }

    private fun openConnection(): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 20_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        userAgent?.let { setRequestProperty("User-Agent", it) }
        referer?.let { setRequestProperty("Referer", it) }
        cookie?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
        setRequestProperty("Accept-Encoding", "identity")
    }

    private fun checkPaused() {
        if (isPaused() || Thread.currentThread().isInterrupted) throw InterruptedException("paused")
    }

    private data class Range(val index: Int, val start: Long, val end: Long, val file: File) {
        val length: Long get() = end - start + 1L
    }

    companion object {
        private const val MIN_PARALLEL_SIZE = 4L * 1024L * 1024L
        private const val MIN_SEGMENT_SIZE = 2L * 1024L * 1024L
        private const val MAX_SEGMENTS = 4
        private const val MAX_RANGE_RETRIES = 3
        private const val RETRY_BASE_DELAY_MS = 600L
        private val CONTENT_RANGE = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+)$", RegexOption.IGNORE_CASE)
    }
}
