package com.primeott.app.presentation.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.downloads.DownloadsActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Dedicated Android Foreground Service keeping Reyzo TV offline downloads alive
 * in the background even when the user minimizes the app or turns off the screen.
 * Holds partial CPU + High-Perf Wi-Fi locks strictly while downloads are active,
 * and stops itself immediately when all downloads pause, cancel, or finish.
 */
class MovieDownloadService : Service() {

    companion object {
        private const val TAG = "MovieDownloadService"
        private const val FG_CHANNEL_ID = "reyzo_movie_downloads_fg"
        private const val FG_NOTIF_ID = 94001

        const val ACTION_SYNC = "com.primeott.app.dl.ACTION_SYNC"
        const val ACTION_PAUSE = "com.primeott.app.dl.ACTION_PAUSE"
        const val ACTION_RESUME = "com.primeott.app.dl.ACTION_RESUME"
        const val ACTION_CANCEL = "com.primeott.app.dl.ACTION_CANCEL"
        const val EXTRA_KEY = "extra_download_key"

        fun sync(context: Context) {
            val appCtx = context.applicationContext
            val hasRunning = MovieDownloadManager.hasActivelyRunningDownloads()
            val intent = Intent(appCtx, MovieDownloadService::class.java).apply {
                action = ACTION_SYNC
            }
            runCatching {
                if (hasRunning) {
                    ContextCompat.startForegroundService(appCtx, intent)
                } else {
                    appCtx.stopService(intent)
                }
            }.onFailure { e ->
                Log.w(TAG, "sync start/stop service warning: ${e.message}")
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var lastNotifUpdateMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        acquireLocks()
        observeDownloads()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SYNC
        val key = intent?.getStringExtra(EXTRA_KEY).orEmpty()

        when (action) {
            ACTION_PAUSE -> {
                if (key.isNotBlank()) MovieDownloadManager.pauseDownload(this, key)
            }
            ACTION_RESUME -> {
                if (key.isNotBlank()) MovieDownloadManager.resumeDownload(this, key)
            }
            ACTION_CANCEL -> {
                if (key.isNotBlank()) MovieDownloadManager.cancelDownload(this, key)
            }
        }

        val runningList = getRunningList()
        if (runningList.isEmpty()) {
            // Must still promote briefly if started via startForegroundService on Android O+
            promoteForeground(buildNotification(null, 0))
            stopCleanly()
            return START_NOT_STICKY
        }

        promoteForeground(buildNotification(runningList.first(), runningList.size))
        return START_STICKY
    }

    private fun getRunningList(): List<ActiveDownloadState> {
        return MovieDownloadManager.activeDownloads.value.values.filter {
            it.status == DownloadStatus.PREPARING ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.MERGING
        }
    }

    private fun observeDownloads() {
        observerJob?.cancel()
        observerJob = serviceScope.launch {
            MovieDownloadManager.activeDownloads.collect { map ->
                val running = map.values.filter {
                    it.status == DownloadStatus.PREPARING ||
                        it.status == DownloadStatus.DOWNLOADING ||
                        it.status == DownloadStatus.MERGING
                }
                if (running.isEmpty()) {
                    stopCleanly()
                    return@collect
                }
                val now = System.currentTimeMillis()
                if (now - lastNotifUpdateMs >= 450L) {
                    lastNotifUpdateMs = now
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    runCatching {
                        nm.notify(FG_NOTIF_ID, buildNotification(running.first(), running.size))
                    }
                }
            }
        }
    }

    private fun promoteForeground(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(FG_NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(FG_NOTIF_ID, notification)
            }
        }.onFailure {
            Log.w(TAG, "startForeground error: ${it.message}")
        }
    }

    private fun stopCleanly() {
        releaseLocks()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        stopSelf()
    }

    private fun tr(ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(this)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    private fun buildNotification(primary: ActiveDownloadState?, activeCount: Int): Notification {
        ensureChannel()
        val openIntent = DownloadsActivity.createIntent(this).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val contentPi = PendingIntent.getActivity(this, 1001, openIntent, piFlags)

        val builder = NotificationCompat.Builder(this, FG_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download_cloud)
            .setContentIntent(contentPi)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (primary == null) {
            builder.setContentTitle("Reyzo TV")
                .setContentText(tr("جاري تجهيز التحميل...", "Préparation...", "Preparing download..."))
                .setProgress(100, 0, true)
            return builder.build()
        }

        val titleSuffix = if (activeCount > 1) " (+${activeCount - 1})" else ""
        builder.setContentTitle("${primary.title}$titleSuffix")

        val isIndet = primary.status == DownloadStatus.PREPARING ||
            (primary.totalBytes <= 0L && primary.progressPercent <= 0)
        val detailText = when (primary.status) {
            DownloadStatus.PREPARING -> tr("جاري الاتصال بالسيرفر...", "Connexion au serveur...", "Connecting to server...")
            DownloadStatus.MERGING -> tr("جاري حفظ الفيديو النهائي...", "Finalisation de la vidéo...", "Finalizing video...")
            else -> {
                val dl = MovieDownloadManager.formatBytes(primary.downloadedBytes)
                val tot = if (primary.totalBytes > 0L) " / ${MovieDownloadManager.formatBytes(primary.totalBytes)}" else ""
                val spd = MovieDownloadManager.formatSpeed(primary.speedBytesPerSec)
                val spdPart = if (spd.isNotBlank()) " • $spd" else ""
                "${primary.progressPercent}% • $dl$tot$spdPart"
            }
        }
        builder.setContentText(detailText)
            .setProgress(100, primary.progressPercent.coerceIn(0, 100), isIndet)

        // Pause action
        val pauseIntent = Intent(this, MovieDownloadService::class.java).apply {
            action = ACTION_PAUSE
            putExtra(EXTRA_KEY, primary.key)
        }
        val pausePi = PendingIntent.getService(this, primary.key.hashCode() and 0xFFFF, pauseIntent, piFlags)
        builder.addAction(
            R.drawable.ic_ui_pause,
            tr("إيقاف مؤقت", "Pause", "Pause"),
            pausePi
        )

        // Cancel action
        val cancelIntent = Intent(this, MovieDownloadService::class.java).apply {
            action = ACTION_CANCEL
            putExtra(EXTRA_KEY, primary.key)
        }
        val cancelPi = PendingIntent.getService(this, (primary.key.hashCode() and 0xFFFF) + 20000, cancelIntent, piFlags)
        builder.addAction(
            R.drawable.ic_ui_close_x,
            tr("إلغاء", "Annuler", "Cancel"),
            cancelPi
        )

        return builder.build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(FG_CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    FG_CHANNEL_ID,
                    "Reyzo TV Offline Downloads",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps movie and episode downloads running smoothly in the background"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (wakeLock == null && pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ReyzoTV:MovieDownloadWake").apply {
                    setReferenceCounted(false)
                    acquire(4 * 60 * 60 * 1000L) // max 4h safety timeout
                }
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiLock == null && wm != null) {
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "ReyzoTV:MovieDownloadWifi").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        }
    }

    private fun releaseLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
        wifiLock = null
    }

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        releaseLocks()
        super.onDestroy()
    }
}
