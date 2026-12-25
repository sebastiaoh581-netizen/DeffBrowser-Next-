package com.deff.browsera

import android.content.Context
import io.github.alirezajavan.downpour.api.DownloadManagerConfig
import io.github.alirezajavan.downpour.api.DownloadState
import io.github.alirezajavan.downpour.api.Downpour
import io.github.alirezajavan.downpour.api.ConflictStrategy
import io.github.alirezajavan.downpour.api.downloadRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/** HTTP(S) adapter. Deff's resumable engine remains available as an enqueue fallback. */
object DownpourTransferEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun enqueue(
        context: Context,
        url: String,
        destination: File,
        headers: Map<String, String>,
        onQueued: (String) -> Unit,
        onUpdate: (String) -> Unit = {},
        onError: (Throwable) -> Unit
    ) {
        require(url.startsWith("https://", true) || url.startsWith("http://", true))
        scope.launch {
            try {
                destination.parentFile?.mkdirs()
                val manager = Downpour.getInstance(
                    context.applicationContext,
                    DownloadManagerConfig(maxConcurrentDownloads = 3)
                )
                val request = downloadRequest(
                    url = url,
                    destinationPath = destination.absolutePath
                ) {
                    if (headers.isNotEmpty()) headers(headers)
                    maxConnections(8)
                    conflictStrategy(ConflictStrategy.RENAME)
                    tag("deff-browser")
                }
                val id = manager.enqueue(request)
                onQueued(id)

                var lastReportedPercent = -5
                manager.observe(id).onEach { item ->
                    when (val state = item?.state) {
                        is DownloadState.Running -> {
                            val percent = state.progress.percent.coerceIn(0, 100)
                            if (percent >= 100 || percent - lastReportedPercent >= 5) {
                                lastReportedPercent = percent
                                val speed = formatSpeed(state.progress.bytesPerSecond)
                                onUpdate("Download $percent% • $speed")
                            }
                        }
                        is DownloadState.Completed -> onUpdate("Download concluído: ${state.destination}")
                        is DownloadState.Failed -> onUpdate("Falha no Downpour: ${state.error.message ?: "erro desconhecido"}")
                        is DownloadState.Cancelled -> onUpdate("Download cancelado no Downpour.")
                        else -> Unit
                    }
                }.first { item -> item?.state?.isTerminal == true }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onError(error)
            }
        }
    }

    private fun formatSpeed(bytesPerSecond: Long): String {
        val value = bytesPerSecond.coerceAtLeast(0L).toDouble()
        return when {
            value >= 1024.0 * 1024.0 -> String.format(Locale.ROOT, "%.1f MB/s", value / (1024.0 * 1024.0))
            value >= 1024.0 -> String.format(Locale.ROOT, "%.0f KB/s", value / 1024.0)
            else -> String.format(Locale.ROOT, "%.0f B/s", value)
        }
    }
}
