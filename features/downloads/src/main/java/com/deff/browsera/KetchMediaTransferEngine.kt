package com.deff.browsera

import android.content.Context
import com.linroid.ketch.api.Destination
import com.linroid.ketch.api.DownloadRequest
import com.linroid.ketch.api.DownloadState
import com.linroid.ketch.core.Ketch
import com.linroid.ketch.dash.DashDownloadSource
import com.linroid.ketch.engine.KtorHttpEngine
import com.linroid.ketch.sqlite.DriverFactory
import com.linroid.ketch.sqlite.createSqliteTaskStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * Ketch is used only for finite DASH manifests. The existing Deff HTTP manager
 * remains available for ordinary files; Ketch's DASH source is not a DRM bypass tool.
 */
object KetchDashTransferEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    @Volatile private var instance: Ketch? = null

    private suspend fun engine(context: Context): Ketch = lock.withLock {
        instance ?: run {
            val http = KtorHttpEngine()
            val taskStore = createSqliteTaskStore(
                DriverFactory(context.applicationContext, "deff_ketch_tasks.db")
            )
            Ketch(
                httpEngine = http,
                taskStore = taskStore,
                additionalSources = listOf(DashDownloadSource(http))
            ).also {
                it.start()
                instance = it
            }
        }
    }

    fun enqueue(
        context: Context,
        url: String,
        destinationFolder: File,
        headers: Map<String, String>,
        onMessage: (String) -> Unit
    ) {
        require(url.startsWith("https://", true) || url.startsWith("http://", true))
        destinationFolder.mkdirs()
        DownloadKeepAliveService.syncExternal(context.applicationContext, 1)
        scope.launch {
            try {
                val api = engine(context.applicationContext)
                val task = api.download(
                    DownloadRequest(
                        url = url,
                        destination = Destination(destinationFolder.absolutePath.trimEnd('/') + "/"),
                        headers = headers
                    )
                )
                val taskId = "ketch:${task.taskId}"
                fun record(state: String, detail: String, percent: Int = -1) {
                    ExternalTransferRegistry.update(context.applicationContext, ExternalTransferRegistry.Task(
                        taskId, "Ketch DASH", "Transferência DASH ${task.taskId.take(8)}",
                        state, detail, percent, destinationFolder.absolutePath, System.currentTimeMillis()
                    ))
                    DownloadKeepAliveService.sync(context.applicationContext,
                        ResumableTransferManagerProvider.get(context.applicationContext))
                }
                onMessage("Ketch recebeu o manifesto multimédia. Tarefa ${task.taskId.take(8)} iniciada.")
                record("RUNNING", "A transferir manifesto DASH")
                when (val finalState = task.state.first { it.isTerminal }) {
                    is DownloadState.Completed -> {
                        val message = "Captura multimédia concluída: ${finalState.outputPath}"
                        onMessage(message); record("COMPLETED", message, 100)
                    }
                    is DownloadState.Failed -> {
                        val message = "Falha na captura DASH: ${finalState.error}."
                        onMessage(message); record("FAILED", message)
                    }
                    is DownloadState.Canceled -> {
                        val message = "Captura multimédia cancelada."
                        onMessage(message); record("CANCELLED", message)
                    }
                    else -> { onMessage("A tarefa multimédia terminou."); record("FINISHED", "A tarefa multimédia terminou.") }
                }
            } catch (error: Exception) {
                val message = "Ketch não conseguiu processar o manifesto: ${error.message ?: "erro desconhecido"}."
                onMessage(message)
                ExternalTransferRegistry.update(context.applicationContext, ExternalTransferRegistry.Task(
                    "ketch:failed:${url.hashCode()}", "Ketch DASH", "Transferência DASH",
                    "FAILED", message, -1, destinationFolder.absolutePath, System.currentTimeMillis()
                ))
            } finally {
                DownloadKeepAliveService.syncExternal(context.applicationContext, -1)
            }
        }
    }
}
