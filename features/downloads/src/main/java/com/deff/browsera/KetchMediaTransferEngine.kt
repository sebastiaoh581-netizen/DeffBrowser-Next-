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
                onMessage("Ketch recebeu o manifesto multimédia. Tarefa ${task.taskId.take(8)} iniciada.")
                when (val finalState = task.state.first { it.isTerminal }) {
                    is DownloadState.Completed -> onMessage("Captura multimédia concluída: ${finalState.outputPath}")
                    is DownloadState.Failed -> onMessage("Falha na captura DASH: ${finalState.error}.")
                    is DownloadState.Canceled -> onMessage("Captura multimédia cancelada.")
                    else -> onMessage("A tarefa multimédia terminou.")
                }
            } catch (error: Exception) {
                onMessage("Ketch não conseguiu processar o manifesto: ${error.message ?: "erro desconhecido"}.")
            } finally {
                DownloadKeepAliveService.syncExternal(context.applicationContext, -1)
            }
        }
    }
}
