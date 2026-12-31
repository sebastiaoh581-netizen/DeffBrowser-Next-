package com.deff.browsera

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/** Keeps active user-started downloads alive while the browser Activity is backgrounded. */
class DownloadKeepAliveService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = ResumableTransferManagerProvider.get(this)
        val active = manager.all().filter { it.state == ResumableTransferManager.State.RUNNING || it.state == ResumableTransferManager.State.QUEUED }
        val torrentEngine = Aria2TorrentEngineProvider.peek()
        if (torrentEngine != null && torrentEngine.onChanged == null) torrentEngine.onChanged = { sync(this, manager) }
        val torrentActive = torrentEngine?.all()?.count { it.status == "ACTIVE" || it.status == "WAITING" } ?: 0
        val externalActive = maxOf(externalActiveCount.get().coerceAtLeast(0), ExternalTransferRegistry.activeCount(this))
        if (active.isEmpty() && torrentActive == 0 && externalActive == 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification(active.size + torrentActive + externalActive))
        acquireWakeLock()
        return START_STICKY
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Downloads do Deff", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notificação das transferências em curso"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(count: Int): Notification {
        val open = packageManager.getLaunchIntentForPackage(packageName)
        val pending = open?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Deff Browser A")
            .setContentText(if (count == 1) "1 transferência em curso" else "$count transferências em curso")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (pending != null) builder.setContentIntent(pending)
        return builder.build()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DeffBrowserA:Downloads").apply {
            setReferenceCounted(false)
            acquire(6L * 60L * 60L * 1000L)
        }
    }

    override fun onDestroy() {
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) { }
        wakeLock = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "deff_downloads"
        private const val NOTIFICATION_ID = 7301
        private val externalActiveCount = java.util.concurrent.atomic.AtomicInteger(0)

        fun syncExternal(context: Context, delta: Int) {
            externalActiveCount.updateAndGet { (it + delta).coerceAtLeast(0) }
            sync(context, ResumableTransferManagerProvider.get(context.applicationContext))
        }

        fun sync(context: Context, manager: ResumableTransferManager) {
            val active = manager.all().any { it.state == ResumableTransferManager.State.RUNNING || it.state == ResumableTransferManager.State.QUEUED }
            val torrentActive = Aria2TorrentEngineProvider.peek()?.hasActive() == true
            val intent = Intent(context, DownloadKeepAliveService::class.java)
            val persistedExternalActive = ExternalTransferRegistry.activeCount(context.applicationContext) > 0
            if (active || torrentActive || externalActiveCount.get() > 0 || persistedExternalActive) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent) else context.startService(intent)
                } catch (_: Exception) { }
            } else {
                context.stopService(intent)
            }
        }
    }
}
