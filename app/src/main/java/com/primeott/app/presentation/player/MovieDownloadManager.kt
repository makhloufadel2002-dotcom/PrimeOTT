package com.primeott.app.presentation.player

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.primeott.app.R
import com.primeott.app.data.remote.DownloadedVodRecord
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.StreamSource
import com.primeott.app.domain.model.VodItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URI
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

enum class DownloadStatus {
    PREPARING,
    DOWNLOADING,
    PAUSED,
    MERGING,
    COMPLETED,
    FAILED,
    CANCELED
}

data class DownloadQualityOption(
    val label: String,
    val url: String,
    val height: Int,
    val bandwidthBps: Long,
    val isHls: Boolean,
    val estimatedSizeText: String = ""
)

data class ActiveDownloadState(
    val key: String,
    val vodId: String,
    val title: String,
    val qualityLabel: String,
    val progressPercent: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val status: DownloadStatus,
    val errorMessage: String = "",
    val posterUrl: String = "",
    val isSeries: Boolean = false,
    val season: Int = 1,
    val episode: Int = 1,
    val speedBytesPerSec: Long = 0L
)

data class StorageStats(
    val reyzoDownloadsBytes: Long,
    val freeBytes: Long,
    val totalBytes: Long
)

private data class PersistedDownloadTask(
    val key: String,
    val vodId: String,
    val vodTitle: String,
    val displayTitle: String,
    val posterUrl: String,
    val backdropUrl: String,
    val rating: String,
    val year: String,
    val isSeries: Boolean,
    val season: Int,
    val episode: Int,
    val qualityLabel: String,
    val url: String,
    val isHls: Boolean,
    val headers: Map<String, String>,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val progressPercent: Int = 0,
    val status: DownloadStatus = DownloadStatus.PAUSED,
    val errorMessage: String = ""
)

/**
 * محرك تحميل حقيقي متقدّم في Reyzo TV:
 * - يعمل في الخلفية عبر Android Foreground Service (MovieDownloadService) حتى بعد الخروج من التطبيق أو إطفاء الشاشة
 * - يدعم الإيقاف المؤقت والاستئناف الحقيقي من نفس النقطة (HTTP Range للملفات المباشرة + استكمال المقاطع لـ HLS) بدون إعادة التحميل من 0%
 * - يحتفظ بالتقدّم عند انقطاع الشبكة أو إعادة تشغيل التطبيق لاستكماله بضغطة واحدة
 * - يحفظ البوستر والترجمة المفضلة للمستخدم محلياً للعرض والتشغيل أوفلاين بالكامل
 */
object MovieDownloadManager {

    private const val TAG = "MovieDownloadManager"
    private const val CHANNEL_ID = "reyzo_movie_downloads"
    private const val PARALLEL_SEGMENTS = 4
    private const val SEGMENT_RETRIES = 4
    private const val DIRECT_TRANSIENT_RETRIES = 3

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runningJobs = ConcurrentHashMap<String, Job>()
    private val pausedKeys = ConcurrentHashMap.newKeySet<String>()
    private val taskCache = ConcurrentHashMap<String, PersistedDownloadTask>()

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var restoredFromDisk = false

    private val downloadHttpClient by lazy {
        PrimePlayerEngine.vodOkHttpClient.newBuilder()
            .connectTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(90, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val _downloadsFlow = MutableStateFlow<Map<String, ActiveDownloadState>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, ActiveDownloadState>> = _downloadsFlow.asStateFlow()

    fun buildDownloadKey(vodId: String, isSeries: Boolean, season: Int = 1, episode: Int = 1): String =
        if (isSeries) "${vodId}_s${season}_e$episode" else "${vodId}_movie"

    fun getStateForKey(key: String): ActiveDownloadState? = _downloadsFlow.value[key]

    fun hasActivelyRunningDownloads(): Boolean {
        return _downloadsFlow.value.values.any {
            it.status == DownloadStatus.PREPARING ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.MERGING
        }
    }

    private fun workRootDir(appCtx: Context): File =
        File(appCtx.filesDir, "reyzo_dl_work").apply { if (!exists()) mkdirs() }

    private fun getWorkDir(appCtx: Context, key: String): File =
        File(workRootDir(appCtx), "dl_${key.hashCode() and 0x7FFFFFFF}")

    private fun persistTask(appCtx: Context, task: PersistedDownloadTask) {
        taskCache[task.key] = task
        runCatching {
            val dir = getWorkDir(appCtx, task.key)
            if (!dir.exists()) dir.mkdirs()
            val json = org.json.JSONObject().apply {
                put("key", task.key)
                put("vodId", task.vodId)
                put("vodTitle", task.vodTitle)
                put("displayTitle", task.displayTitle)
                put("posterUrl", task.posterUrl)
                put("backdropUrl", task.backdropUrl)
                put("rating", task.rating)
                put("year", task.year)
                put("isSeries", task.isSeries)
                put("season", task.season)
                put("episode", task.episode)
                put("qualityLabel", task.qualityLabel)
                put("url", task.url)
                put("isHls", task.isHls)
                put("downloadedBytes", task.downloadedBytes)
                put("totalBytes", task.totalBytes)
                put("progressPercent", task.progressPercent)
                put("status", task.status.name)
                put("errorMessage", task.errorMessage)
                val hObj = org.json.JSONObject()
                task.headers.forEach { (hk, hv) -> hObj.put(hk, hv) }
                put("headers", hObj)
            }
            val tmp = File(dir, "task.json.tmp")
            val dest = File(dir, "task.json")
            tmp.writeText(json.toString(), Charsets.UTF_8)
            tmp.renameTo(dest)
        }
    }

    private fun readTaskFromDisk(workDir: File): PersistedDownloadTask? {
        val f = File(workDir, "task.json")
        if (!f.exists() || f.length() < 10L) return null
        return runCatching {
            val j = org.json.JSONObject(f.readText(Charsets.UTF_8))
            val headers = LinkedHashMap<String, String>()
            j.optJSONObject("headers")?.let { hObj ->
                val keys = hObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    headers[k] = hObj.optString(k, "")
                }
            }
            val rawStatus = j.optString("status", DownloadStatus.PAUSED.name)
            val status = runCatching { DownloadStatus.valueOf(rawStatus) }.getOrDefault(DownloadStatus.PAUSED)
            val safeStatus = if (status == DownloadStatus.DOWNLOADING || status == DownloadStatus.PREPARING || status == DownloadStatus.MERGING) {
                DownloadStatus.PAUSED
            } else {
                status
            }
            PersistedDownloadTask(
                key = j.optString("key", ""),
                vodId = j.optString("vodId", ""),
                vodTitle = j.optString("vodTitle", ""),
                displayTitle = j.optString("displayTitle", ""),
                posterUrl = j.optString("posterUrl", ""),
                backdropUrl = j.optString("backdropUrl", ""),
                rating = j.optString("rating", ""),
                year = j.optString("year", ""),
                isSeries = j.optBoolean("isSeries", false),
                season = j.optInt("season", 1),
                episode = j.optInt("episode", 1),
                qualityLabel = j.optString("qualityLabel", "HD"),
                url = j.optString("url", ""),
                isHls = j.optBoolean("isHls", false),
                headers = headers,
                downloadedBytes = j.optLong("downloadedBytes", 0L),
                totalBytes = j.optLong("totalBytes", 0L),
                progressPercent = j.optInt("progressPercent", 0),
                status = safeStatus,
                errorMessage = j.optString("errorMessage", "")
            ).takeIf { it.key.isNotBlank() && it.url.isNotBlank() }
        }.getOrNull()
    }

    /**
     * استعادة التحميلات المتوقفة مؤقتاً أو المنقطعة من التخزين المحلي حتى بعد إغلاق التطبيق نهائياً.
     */
    fun restorePersistedTasks(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        if (restoredFromDisk) return
        restoredFromDisk = true
        runCatching {
            val dirs = workRootDir(appCtx).listFiles() ?: return@runCatching
            val next = LinkedHashMap(_downloadsFlow.value)
            for (dir in dirs) {
                if (!dir.isDirectory) continue
                val task = readTaskFromDisk(dir) ?: continue
                if (runningJobs[task.key]?.isActive == true) continue
                // Skip if already completed & saved in downloads library
                val alreadySaved = SessionManager.getDownloadedMovies(appCtx).any {
                    it.key == task.key && isRecordPlayable(appCtx, it)
                }
                if (alreadySaved) {
                    runCatching { dir.deleteRecursively() }
                    continue
                }
                taskCache[task.key] = task
                if (!next.containsKey(task.key)) {
                    next[task.key] = ActiveDownloadState(
                        key = task.key,
                        vodId = task.vodId,
                        title = task.displayTitle,
                        qualityLabel = task.qualityLabel,
                        progressPercent = task.progressPercent,
                        downloadedBytes = task.downloadedBytes,
                        totalBytes = task.totalBytes,
                        status = task.status,
                        errorMessage = task.errorMessage,
                        posterUrl = task.posterUrl,
                        isSeries = task.isSeries,
                        season = task.season,
                        episode = task.episode,
                        speedBytesPerSec = 0L
                    )
                }
            }
            _downloadsFlow.value = next
        }
    }

    fun canResume(key: String): Boolean {
        if (taskCache.containsKey(key)) return true
        val ctx = appContextRef ?: return false
        return readTaskFromDisk(getWorkDir(ctx, key)) != null
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val mbps = bytesPerSec / (1024.0 * 1024.0)
        return if (mbps >= 1.0) {
            String.format(Locale.US, "%.1f MB/s", mbps)
        } else {
            String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
        }
    }

    fun getStorageStats(context: Context): StorageStats {
        val reyzoBytes = SessionManager.getDownloadedMovies(context)
            .filter { isRecordPlayable(context, it) }
            .sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
        return try {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val stat = android.os.StatFs(dir.absolutePath)
            StorageStats(
                reyzoDownloadsBytes = reyzoBytes,
                freeBytes = stat.availableBytes,
                totalBytes = stat.totalBytes
            )
        } catch (_: Exception) {
            StorageStats(reyzoBytes, 0L, 0L)
        }
    }

    private fun updateState(state: ActiveDownloadState) {
        val next = LinkedHashMap(_downloadsFlow.value)
        next[state.key] = state
        _downloadsFlow.value = next
    }

    private fun removeActiveState(key: String) {
        val next = LinkedHashMap(_downloadsFlow.value)
        next.remove(key)
        _downloadsFlow.value = next
    }

    fun isRecordPlayable(context: Context, record: DownloadedVodRecord): Boolean {
        if (record.localPath.isNotBlank()) {
            val f = File(record.localPath)
            if (f.exists() && f.length() > 16_384L) return true
        }
        if (record.contentUri.isNotBlank()) {
            return runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(record.contentUri), "r")?.use {
                    it.length != 0L
                } ?: false
            }.getOrDefault(false)
        }
        return false
    }

    fun getPlayableUriForRecord(context: Context, record: DownloadedVodRecord): String? {
        if (record.localPath.isNotBlank()) {
            val f = File(record.localPath)
            if (f.exists() && f.length() > 16_384L) return Uri.fromFile(f).toString()
        }
        if (record.contentUri.isNotBlank() && isRecordPlayable(context, record)) {
            return record.contentUri
        }
        return null
    }

    fun deleteDownloadedRecord(context: Context, record: DownloadedVodRecord) {
        cancelDownload(context, record.key)
        runCatching {
            if (record.localPath.isNotBlank()) File(record.localPath).delete()
        }
        runCatching {
            if (record.localPosterPath.isNotBlank()) File(record.localPosterPath).delete()
        }
        runCatching {
            if (record.localSubtitlePath.isNotBlank()) File(record.localSubtitlePath).delete()
        }
        runCatching {
            if (record.contentUri.isNotBlank()) {
                context.contentResolver.delete(Uri.parse(record.contentUri), null, null)
            }
        }
        SessionManager.removeDownloadedMovie(context, record.key)
        removeActiveState(record.key)
    }

    /**
     * إيقاف مؤقت مع حفظ كامل للبيانات المحمّلة حتى الآن لاستكمالها من نفس النقطة لاحقاً.
     */
    fun pauseDownload(context: Context, key: String) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        pausedKeys.add(key)
        runningJobs.remove(key)?.cancel()

        val prev = _downloadsFlow.value[key]
        if (prev != null && prev.status != DownloadStatus.COMPLETED && prev.status != DownloadStatus.CANCELED) {
            val pausedState = prev.copy(
                status = DownloadStatus.PAUSED,
                speedBytesPerSec = 0L,
                errorMessage = ""
            )
            updateState(pausedState)
            taskCache[key]?.let { t ->
                persistTask(
                    appCtx,
                    t.copy(
                        downloadedBytes = pausedState.downloadedBytes,
                        totalBytes = pausedState.totalBytes,
                        progressPercent = pausedState.progressPercent,
                        status = DownloadStatus.PAUSED,
                        errorMessage = ""
                    )
                )
            }
        }
        MovieDownloadService.sync(appCtx)
    }

    /**
     * استئناف التحميل من نفس البايت أو المقطع الذي توقّف عنده بدون إعادة من الصفر.
     */
    fun resumeDownload(context: Context, key: String): Boolean {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        if (runningJobs[key]?.isActive == true) return true

        val task = taskCache[key] ?: readTaskFromDisk(getWorkDir(appCtx, key)) ?: return false
        if (!checkWifiOnlyAllowed(appCtx)) return false

        pausedKeys.remove(key)
        taskCache[key] = task
        launchDownloadJob(appCtx, task, isResume = true)
        return true
    }

    fun cancelDownload(key: String) {
        val ctx = appContextRef
        if (ctx != null) {
            cancelDownload(ctx, key)
            return
        }
        pausedKeys.remove(key)
        runningJobs.remove(key)?.cancel()
        taskCache.remove(key)
        removeActiveState(key)
    }

    fun cancelDownload(context: Context, key: String) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        pausedKeys.remove(key)
        runningJobs.remove(key)?.cancel()
        taskCache.remove(key)
        removeActiveState(key)
        runCatching { getWorkDir(appCtx, key).deleteRecursively() }
        cancelNotification(appCtx, key.hashCode() and 0x7FFFFFFF)
        MovieDownloadService.sync(appCtx)
    }

    private fun sniffUrlAsHlsOrDirect(url: String, headers: Map<String, String>): Pair<Boolean, String> {
        val lower = url.lowercase(Locale.ROOT)
        val urlLooksHls = lower.contains(".m3u8") ||
            lower.contains("/playlist/") ||
            lower.contains("master.txt") ||
            lower.contains("index.txt") ||
            lower.contains("m3u8-proxy") ||
            lower.contains("/hls/")
        if (urlLooksHls) {
            return true to fetchText(url, headers)
        }
        // Probe first 2KB + Content-Type so obfuscated proxy URLs serving #EXTM3U are detected accurately!
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "*/*")
                .header("Range", "bytes=0-2047")
                .apply { headers.forEach { (k, v) -> if (v.isNotBlank()) header(k, v) } }
                .build()
            PrimePlayerEngine.vodOkHttpClient.newCall(req).execute().use { resp ->
                val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                val isCtHls = ct.contains("mpegurl") || ct.contains("m3u8")
                val sampleBytes = resp.body?.byteStream()?.let { inp ->
                    val buf = ByteArray(2048)
                    val n = inp.read(buf)
                    if (n > 0) String(buf, 0, n, Charsets.UTF_8) else ""
                }.orEmpty()
                if (isCtHls || sampleBytes.trimStart().startsWith("#EXTM3U", ignoreCase = true)) {
                    val fullText = if (sampleBytes.contains("#EXT-X-ENDLIST") || sampleBytes.length < 1800) {
                        sampleBytes
                    } else {
                        fetchText(url, headers)
                    }
                    true to fullText
                } else {
                    false to ""
                }
            }
        } catch (_: Exception) {
            false to ""
        }
    }

    /**
     * فحص رابط البث واستخراج جميع الجودات المتاحة للتحميل (4K / 1080p / 720p / 480p / MP4)
     */
    suspend fun inspectDownloadQualities(
        source: StreamSource,
        headers: Map<String, String>,
        durationMs: Long = 0L
    ): List<DownloadQualityOption> = withContext(Dispatchers.IO) {
        val cleanUrl = source.url.substringBefore("|Referer=").trim()
        if (cleanUrl.isEmpty()) return@withContext emptyList()

        val effectiveHeaders = buildHeaders(source, headers)
        val (isHls, playlistText) = sniffUrlAsHlsOrDirect(cleanUrl, effectiveHeaders)

        if (!isHls) {
            val sizeBytes = probeDirectContentLength(cleanUrl, effectiveHeaders)
            val sizeStr = if (sizeBytes > 0L) formatBytes(sizeBytes) else ""
            return@withContext listOf(
                DownloadQualityOption(
                    label = "Full HD MP4",
                    url = cleanUrl,
                    height = 1080,
                    bandwidthBps = 0L,
                    isHls = false,
                    estimatedSizeText = sizeStr
                )
            )
        }

        if (playlistText.isBlank() || !playlistText.contains("#EXTM3U", ignoreCase = true)) {
            return@withContext listOf(
                DownloadQualityOption(
                    label = "Auto Quality (HD)",
                    url = cleanUrl,
                    height = 720,
                    bandwidthBps = 0L,
                    isHls = true
                )
            )
        }

        if (!playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            return@withContext listOf(
                DownloadQualityOption(
                    label = "Standard Stream (HLS)",
                    url = cleanUrl,
                    height = 720,
                    bandwidthBps = 0L,
                    isHls = true
                )
            )
        }

        val variants = ArrayList<DownloadQualityOption>()
        val lines = playlistText.lines()
        var pendingInfo: String? = null
        val durationSec = if (durationMs > 30_000L) durationMs / 1000L else 5400L

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                pendingInfo = line
            } else if (!line.startsWith("#") && pendingInfo != null) {
                val info = pendingInfo
                pendingInfo = null
                val resolvedUrl = resolveUrl(cleanUrl, line)
                val bw = Regex("BANDWIDTH=(\\d+)", RegexOption.IGNORE_CASE)
                    .find(info)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val height = Regex("RESOLUTION=\\d+x(\\d+)", RegexOption.IGNORE_CASE)
                    .find(info)?.groupValues?.get(1)?.toIntOrNull() ?: guessHeightFromBandwidth(bw)
                val badge = when {
                    height >= 2160 -> "4K Ultra HD"
                    height >= 1080 -> "1080p Full HD"
                    height >= 720 -> "720p HD"
                    height >= 480 -> "480p"
                    height > 0 -> "${height}p"
                    else -> "HD"
                }
                val estBytes = if (bw > 0L) (bw * durationSec) / 8L else 0L
                val estStr = if (estBytes > 0L) "~${formatBytes(estBytes)}" else ""
                if (variants.none { it.height == height && height > 0 }) {
                    variants.add(
                        DownloadQualityOption(
                            label = badge,
                            url = resolvedUrl,
                            height = height,
                            bandwidthBps = bw,
                            isHls = true,
                            estimatedSizeText = estStr
                        )
                    )
                }
            }
        }

        if (variants.isEmpty()) {
            listOf(
                DownloadQualityOption(
                    label = "Best Available (HLS)",
                    url = cleanUrl,
                    height = 720,
                    bandwidthBps = 0L,
                    isHls = true
                )
            )
        } else {
            variants.sortedWith(
                compareByDescending<DownloadQualityOption> { it.height }
                    .thenByDescending { it.bandwidthBps }
            )
        }
    }

    private fun checkWifiOnlyAllowed(appCtx: Context): Boolean {
        val dlPrefs = appCtx.getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
        if (!dlPrefs.getBoolean("dl_wifi_only", false)) return true
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val onUnmetered = if (cm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true ||
                caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) == true
        } else {
            true
        }
        if (!onUnmetered) {
            val lang = SessionManager.getLanguage(appCtx)
            val msg = when (lang) {
                "fr" -> "Téléchargement bloqué : activez le Wi-Fi ou désactivez « Wi-Fi uniquement »."
                "en" -> "Download paused: connect to Wi-Fi or turn off Wi-Fi Only in Download Settings."
                else -> "التحميل متوقف: اتصل بشبكة Wi-Fi أو أوقف خيار (Wi-Fi فقط) في إعدادات التحميل."
            }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(appCtx, msg, android.widget.Toast.LENGTH_LONG).show()
            }
            return false
        }
        return true
    }

    fun startDownload(
        context: Context,
        vod: VodItem,
        season: Int,
        episode: Int,
        option: DownloadQualityOption,
        source: StreamSource,
        extraHeaders: Map<String, String>
    ): String {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        val key = buildDownloadKey(vod.id, vod.isSeries, season, episode)
        if (runningJobs[key]?.isActive == true) return key
        if (!checkWifiOnlyAllowed(appCtx)) return key

        val displayTitle = if (vod.isSeries) {
            "${vod.title} • S${season}E${episode}"
        } else {
            vod.title
        }
        val effectiveHeaders = buildHeaders(source, extraHeaders)

        // Fresh download requested (clean any stale partial work dir first)
        pausedKeys.remove(key)
        runCatching { getWorkDir(appCtx, key).deleteRecursively() }

        val task = PersistedDownloadTask(
            key = key,
            vodId = vod.id,
            vodTitle = vod.title,
            displayTitle = displayTitle,
            posterUrl = vod.posterUrl,
            backdropUrl = vod.backdropUrl.ifEmpty { vod.posterUrl },
            rating = vod.rating,
            year = vod.year,
            isSeries = vod.isSeries,
            season = season,
            episode = episode,
            qualityLabel = option.label,
            url = option.url,
            isHls = option.isHls,
            headers = effectiveHeaders,
            downloadedBytes = 0L,
            totalBytes = 0L,
            progressPercent = 0,
            status = DownloadStatus.PREPARING
        )
        persistTask(appCtx, task)
        launchDownloadJob(appCtx, task, isResume = false)
        return key
    }

    private fun launchDownloadJob(
        appCtx: Context,
        task: PersistedDownloadTask,
        isResume: Boolean
    ) {
        val key = task.key
        val notifId = key.hashCode() and 0x7FFFFFFF
        val vod = VodItem(
            id = task.vodId,
            title = task.vodTitle,
            category = if (task.isSeries) "Series" else "Movie",
            rating = task.rating,
            year = task.year,
            posterUrl = task.posterUrl,
            backdropUrl = task.backdropUrl,
            streamUrls = emptyList(),
            isSeries = task.isSeries
        )

        val initialPct = if (isResume) task.progressPercent.coerceIn(0, 98) else 0
        val initialBytes = if (isResume) task.downloadedBytes.coerceAtLeast(0L) else 0L
        val initialTotal = if (isResume) task.totalBytes.coerceAtLeast(0L) else 0L

        updateState(
            ActiveDownloadState(
                key = key,
                vodId = task.vodId,
                title = task.displayTitle,
                qualityLabel = task.qualityLabel,
                progressPercent = initialPct,
                downloadedBytes = initialBytes,
                totalBytes = initialTotal,
                status = if (isResume && initialBytes > 0L) DownloadStatus.DOWNLOADING else DownloadStatus.PREPARING,
                posterUrl = task.posterUrl,
                isSeries = task.isSeries,
                season = task.season,
                episode = task.episode,
                speedBytesPerSec = 0L
            )
        )
        MovieDownloadService.sync(appCtx)

        val job = downloadScope.launch {
            val workDir = getWorkDir(appCtx, key)
            var completedSuccessfully = false
            try {
                if (!workDir.exists()) workDir.mkdirs()

                // Fetch offline poster + preferred offline subtitle in parallel with video download!
                val posterJob = async(Dispatchers.IO) { cachePosterLocally(appCtx, key, vod.posterUrl) }
                val subJob = async(Dispatchers.IO) { downloadPreferredSubtitleLocally(appCtx, key, vod, task.season, task.episode) }

                val (mergedTempFile, mimeType, fileExt) = if (task.isHls) {
                    downloadHlsToTempFile(
                        appCtx = appCtx,
                        task = task,
                        vod = vod,
                        workDir = workDir
                    )
                } else {
                    downloadDirectFileToTemp(
                        appCtx = appCtx,
                        task = task,
                        vod = vod,
                        workDir = workDir
                    )
                }

                ensureActive()

                updateState(
                    ActiveDownloadState(
                        key = key,
                        vodId = task.vodId,
                        title = task.displayTitle,
                        qualityLabel = task.qualityLabel,
                        progressPercent = 99,
                        downloadedBytes = mergedTempFile.length(),
                        totalBytes = mergedTempFile.length(),
                        status = DownloadStatus.MERGING,
                        posterUrl = task.posterUrl,
                        isSeries = task.isSeries,
                        season = task.season,
                        episode = task.episode,
                        speedBytesPerSec = 0L
                    )
                )

                val safeBaseName = sanitizeFileName("${task.displayTitle}_${task.qualityLabel}")
                val fileName = "$safeBaseName.$fileExt"
                val finalSize = mergedTempFile.length()

                val (savedPath, savedUri) = exportFileToDownloads(
                    appCtx = appCtx,
                    tempFile = mergedTempFile,
                    displayName = fileName,
                    mimeType = mimeType
                )

                val localPoster = runCatching { posterJob.await() }.getOrDefault("")
                val (localSub, subLang) = runCatching { subJob.await() }.getOrDefault("" to "")

                val record = DownloadedVodRecord(
                    key = key,
                    vodId = task.vodId,
                    title = if (task.isSeries) task.vodTitle else task.displayTitle,
                    posterUrl = task.posterUrl,
                    backdropUrl = task.backdropUrl.ifEmpty { task.posterUrl },
                    rating = task.rating,
                    year = task.year,
                    isSeries = task.isSeries,
                    season = task.season,
                    episode = task.episode,
                    qualityLabel = task.qualityLabel,
                    localPath = savedPath,
                    contentUri = savedUri,
                    fileSizeBytes = finalSize,
                    downloadedAt = System.currentTimeMillis(),
                    localPosterPath = localPoster,
                    localSubtitlePath = localSub,
                    subtitleLang = subLang
                )
                SessionManager.saveDownloadedMovie(appCtx, record)
                completedSuccessfully = true
                taskCache.remove(key)
                pausedKeys.remove(key)

                updateState(
                    ActiveDownloadState(
                        key = key,
                        vodId = task.vodId,
                        title = task.displayTitle,
                        qualityLabel = task.qualityLabel,
                        progressPercent = 100,
                        downloadedBytes = finalSize,
                        totalBytes = finalSize,
                        status = DownloadStatus.COMPLETED,
                        posterUrl = task.posterUrl,
                        isSeries = task.isSeries,
                        season = task.season,
                        episode = task.episode,
                        speedBytesPerSec = 0L
                    )
                )
                postProgressNotification(appCtx, notifId, task.displayTitle, 100, indeterminate = false, finished = true)
            } catch (ce: CancellationException) {
                if (pausedKeys.contains(key)) {
                    // User paused cleanly -> keep workDir & exact bytes on disk!
                    val latest = _downloadsFlow.value[key]
                    val pausedState = ActiveDownloadState(
                        key = key,
                        vodId = task.vodId,
                        title = task.displayTitle,
                        qualityLabel = task.qualityLabel,
                        progressPercent = latest?.progressPercent ?: initialPct,
                        downloadedBytes = latest?.downloadedBytes ?: initialBytes,
                        totalBytes = latest?.totalBytes ?: initialTotal,
                        status = DownloadStatus.PAUSED,
                        posterUrl = task.posterUrl,
                        isSeries = task.isSeries,
                        season = task.season,
                        episode = task.episode,
                        speedBytesPerSec = 0L
                    )
                    updateState(pausedState)
                    persistTask(
                        appCtx,
                        (taskCache[key] ?: task).copy(
                            downloadedBytes = pausedState.downloadedBytes,
                            totalBytes = pausedState.totalBytes,
                            progressPercent = pausedState.progressPercent,
                            status = DownloadStatus.PAUSED,
                            errorMessage = ""
                        )
                    )
                } else {
                    // True cancel -> wipe workDir
                    cancelNotification(appCtx, notifId)
                    taskCache.remove(key)
                    runCatching { workDir.deleteRecursively() }
                    removeActiveState(key)
                }
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Download interrupted/failed for ${task.displayTitle}: ${e.message}")
                // NEVER delete workDir or reset downloadedBytes on failure -> user can Resume right from here!
                val latest = _downloadsFlow.value[key]
                val savedBytes = latest?.downloadedBytes ?: initialBytes
                val savedTotal = latest?.totalBytes ?: initialTotal
                val savedPct = latest?.progressPercent ?: initialPct
                val errMsg = e.message ?: "Download interrupted"
                val failedState = ActiveDownloadState(
                    key = key,
                    vodId = task.vodId,
                    title = task.displayTitle,
                    qualityLabel = task.qualityLabel,
                    progressPercent = savedPct,
                    downloadedBytes = savedBytes,
                    totalBytes = savedTotal,
                    status = DownloadStatus.FAILED,
                    errorMessage = errMsg,
                    posterUrl = task.posterUrl,
                    isSeries = task.isSeries,
                    season = task.season,
                    episode = task.episode,
                    speedBytesPerSec = 0L
                )
                updateState(failedState)
                persistTask(
                    appCtx,
                    (taskCache[key] ?: task).copy(
                        downloadedBytes = savedBytes,
                        totalBytes = savedTotal,
                        progressPercent = savedPct,
                        status = DownloadStatus.FAILED,
                        errorMessage = errMsg
                    )
                )
            } finally {
                runningJobs.remove(key)
                if (completedSuccessfully) {
                    runCatching { workDir.deleteRecursively() }
                }
                MovieDownloadService.sync(appCtx)
            }
        }
        runningJobs[key] = job
    }

    private fun cachePosterLocally(appCtx: Context, key: String, posterUrl: String): String {
        if (posterUrl.isBlank()) return ""
        return try {
            val dir = File(appCtx.filesDir, "reyzo_dl_posters").apply { if (!exists()) mkdirs() }
            val dest = File(dir, "poster_${key.hashCode() and 0x7FFFFFFF}.jpg")
            val req = Request.Builder()
                .url(posterUrl)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            PrimePlayerEngine.vodOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return ""
                val bytes = resp.body?.bytes() ?: return ""
                if (bytes.size < 1024) return ""
                FileOutputStream(dest).use { it.write(bytes) }
                dest.absolutePath
            }
        } catch (_: Exception) {
            ""
        }
    }

    private suspend fun downloadPreferredSubtitleLocally(
        appCtx: Context,
        key: String,
        vod: VodItem,
        season: Int,
        episode: Int
    ): Pair<String, String> {
        return try {
            val prefLang = com.primeott.app.data.local.UserPreferencesManager.getPreferredSubtitleLang(appCtx)
            if (prefLang.equals("off", ignoreCase = true)) return "" to ""

            val tracks = SubtitleEngine.fetchSubtitlesParallel(
                tmdbId = vod.id,
                isSeries = vod.isSeries,
                season = season,
                episode = episode
            )
            if (tracks.isEmpty()) return "" to ""

            val targetCode = prefLang.lowercase(Locale.ROOT)
            val picked = tracks.firstOrNull {
                it.languageCode.equals(targetCode, ignoreCase = true) ||
                    (targetCode == "ar" && (it.languageCode.startsWith("ar", true) || it.languageLabel.contains("arab", true) || it.languageLabel.contains("عرب"))) ||
                    (targetCode == "fr" && (it.languageCode.startsWith("fr", true) || it.languageLabel.contains("fren", true) || it.languageLabel.contains("fran", true))) ||
                    (targetCode == "en" && (it.languageCode.startsWith("en", true) || it.languageLabel.contains("eng", true)))
            } ?: tracks.firstOrNull { it.languageCode.startsWith("ar", true) }
                ?: tracks.firstOrNull { it.languageCode.startsWith("en", true) }
                ?: tracks.first()

            if (picked.url.isBlank()) return "" to ""
            val req = Request.Builder().url(picked.url).header("User-Agent", "Mozilla/5.0").build()
            PrimePlayerEngine.vodOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return "" to ""
                val raw = resp.body?.string().orEmpty()
                if (raw.length < 40) return "" to ""
                val dir = File(appCtx.filesDir, "reyzo_dl_subs").apply { if (!exists()) mkdirs() }
                val ext = if (raw.trimStart().startsWith("WEBVTT", ignoreCase = true)) "vtt" else "srt"
                val dest = File(dir, "sub_${key.hashCode() and 0x7FFFFFFF}.$ext")
                dest.writeText(raw, Charsets.UTF_8)
                val code = picked.languageCode.ifBlank { targetCode }.uppercase(Locale.ROOT).take(2)
                dest.absolutePath to code
            }
        } catch (_: Exception) {
            "" to ""
        }
    }

    private suspend fun downloadDirectFileToTemp(
        appCtx: Context,
        task: PersistedDownloadTask,
        vod: VodItem,
        workDir: File
    ): Triple<File, String, String> = withContext(Dispatchers.IO) {
        val outFile = File(workDir, "video.mp4.part")
        var redirectToHls = false
        var lastError: Exception? = null

        for (attempt in 0..DIRECT_TRANSIENT_RETRIES) {
            ensureActive()
            val existingBytes = if (outFile.exists()) outFile.length() else 0L
            val reqBuilder = Request.Builder().url(task.url).header("Accept", "*/*")
            task.headers.forEach { (k, v) -> if (v.isNotBlank()) reqBuilder.header(k, v) }
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }

            try {
                var finishedTransfer = false
                downloadHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code == 416 && existingBytes > 16_384L) {
                        // Server says range starts at/past EOF -> file is already 100% downloaded!
                        finishedTransfer = true
                        return@use
                    }
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code}")
                    }
                    val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                    val body = resp.body ?: throw IllegalStateException("Empty stream")
                    if (ct.contains("mpegurl") || ct.contains("m3u8")) {
                        redirectToHls = true
                        finishedTransfer = true
                        return@use
                    }

                    val isPartial206 = resp.code == 206
                    val appendMode = isPartial206 && existingBytes > 0L
                    val contentRangeTotal = resp.header("Content-Range")
                        ?.substringAfter("/", "")
                        ?.trim()
                        ?.toLongOrNull()
                    val bodyLen = body.contentLength().coerceAtLeast(0L)
                    val total = when {
                        contentRangeTotal != null && contentRangeTotal > 0L -> contentRangeTotal
                        appendMode && bodyLen > 0L -> existingBytes + bodyLen
                        bodyLen > 0L -> bodyLen
                        else -> task.totalBytes.coerceAtLeast(0L)
                    }

                    val buffer = ByteArray(64 * 1024)
                    var downloaded = if (appendMode) existingBytes else 0L
                    var lastBytes = downloaded
                    var lastNotifyMs = System.currentTimeMillis()
                    var lastCheckpointMs = lastNotifyMs
                    var checkedFirstChunk = appendMode

                    body.byteStream().use { input ->
                        BufferedOutputStream(FileOutputStream(outFile, appendMode), 64 * 1024).use { output ->
                            while (true) {
                                ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (!checkedFirstChunk) {
                                    checkedFirstChunk = true
                                    val headStr = String(buffer, 0, read.coerceAtMost(64), Charsets.UTF_8).trimStart()
                                    if (headStr.startsWith("#EXTM3U", ignoreCase = true)) {
                                        redirectToHls = true
                                        break
                                    }
                                }
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                val dt = now - lastNotifyMs
                                if (dt >= 400L) {
                                    val speed = ((downloaded - lastBytes).coerceAtLeast(0L) * 1000L) / dt.coerceAtLeast(1L)
                                    lastBytes = downloaded
                                    lastNotifyMs = now
                                    val pct = if (total > 0L) ((downloaded * 98L) / total).toInt().coerceIn(1, 98) else 0
                                    updateState(
                                        ActiveDownloadState(
                                            key = task.key,
                                            vodId = task.vodId,
                                            title = task.displayTitle,
                                            qualityLabel = task.qualityLabel,
                                            progressPercent = pct,
                                            downloadedBytes = downloaded,
                                            totalBytes = total,
                                            status = DownloadStatus.DOWNLOADING,
                                            posterUrl = task.posterUrl,
                                            isSeries = task.isSeries,
                                            season = task.season,
                                            episode = task.episode,
                                            speedBytesPerSec = speed
                                        )
                                    )
                                    if (now - lastCheckpointMs >= 2500L) {
                                        lastCheckpointMs = now
                                        output.flush()
                                        persistTask(
                                            appCtx,
                                            (taskCache[task.key] ?: task).copy(
                                                downloadedBytes = downloaded,
                                                totalBytes = total,
                                                progressPercent = pct,
                                                status = DownloadStatus.DOWNLOADING
                                            )
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (!redirectToHls) {
                        val finalLen = outFile.length()
                        // Verify server didn't close socket prematurely before full Content-Length!
                        if (total > 0L && finalLen < total - 1024L) {
                            throw java.io.IOException("Truncated transfer ($finalLen / $total)")
                        }
                        finishedTransfer = true
                    } else {
                        finishedTransfer = true
                    }
                }
                if (finishedTransfer) {
                    lastError = null
                    break
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Direct download transient error (attempt ${attempt + 1}): ${e.message}")
                if (attempt < DIRECT_TRANSIENT_RETRIES) {
                    kotlinx.coroutines.delay(1400L * (attempt + 1))
                }
            }
        }

        if (lastError != null) throw lastError

        if (redirectToHls) {
            runCatching { outFile.delete() }
            val hlsTask = (taskCache[task.key] ?: task).copy(isHls = true)
            persistTask(appCtx, hlsTask)
            return@withContext downloadHlsToTempFile(
                appCtx = appCtx,
                task = hlsTask,
                vod = vod,
                workDir = workDir
            )
        }
        Triple(outFile, "video/mp4", "mp4")
    }

    private data class HlsSegmentSpec(
        val index: Int,
        val url: String,
        val sequenceNumber: Long,
        val keyUri: String?,
        val keyIvHex: String?
    )

    private suspend fun downloadHlsToTempFile(
        appCtx: Context,
        task: PersistedDownloadTask,
        vod: VodItem,
        workDir: File
    ): Triple<File, String, String> = coroutineScope {
        val rawPlaylist = fetchText(task.url, task.headers)
        if (rawPlaylist.isBlank() || !rawPlaylist.contains("#EXTM3U", ignoreCase = true)) {
            throw IllegalStateException("Invalid HLS playlist")
        }

        // إذا كان الرابط لا يزال Master Playlist، نختار أعلى جودة منه تلقائياً
        val mediaPlaylistUrl: String
        val mediaPlaylistText: String
        if (rawPlaylist.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            val subUrl = pickHighestVariantUrl(task.url, rawPlaylist)
                ?: throw IllegalStateException("No playable HLS variant found")
            mediaPlaylistUrl = subUrl
            mediaPlaylistText = fetchText(subUrl, task.headers)
        } else {
            mediaPlaylistUrl = task.url
            mediaPlaylistText = rawPlaylist
        }

        var mediaSequence = 0L
        var mapInitUrl: String? = null
        var activeKeyUri: String? = null
        var activeKeyIvHex: String? = null
        val segments = ArrayList<HlsSegmentSpec>()
        var segIndex = 0

        for (rawLine in mediaPlaylistText.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:", ignoreCase = true) -> {
                    mediaSequence = line.substringAfter(":").trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXT-X-MAP:", ignoreCase = true) -> {
                    val uri = Regex("URI=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.get(1)
                    if (!uri.isNullOrBlank()) {
                        mapInitUrl = resolveUrl(mediaPlaylistUrl, uri)
                    }
                }
                line.startsWith("#EXT-X-KEY:", ignoreCase = true) -> {
                    val method = Regex("METHOD=([^,\\s]+)", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.get(1)?.uppercase(Locale.ROOT) ?: "NONE"
                    if (method == "AES-128") {
                        val uri = Regex("URI=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                            .find(line)?.groupValues?.get(1)
                        activeKeyUri = uri?.let { resolveUrl(mediaPlaylistUrl, it) }
                        activeKeyIvHex = Regex("IV=0x([0-9a-fA-F]+)", RegexOption.IGNORE_CASE)
                            .find(line)?.groupValues?.get(1)
                    } else {
                        activeKeyUri = null
                        activeKeyIvHex = null
                    }
                }
                !line.startsWith("#") -> {
                    val segUrl = resolveUrl(mediaPlaylistUrl, line)
                    segments.add(
                        HlsSegmentSpec(
                            index = segIndex,
                            url = segUrl,
                            sequenceNumber = mediaSequence + segIndex,
                            keyUri = activeKeyUri,
                            keyIvHex = activeKeyIvHex
                        )
                    )
                    segIndex++
                }
            }
        }

        if (segments.isEmpty()) {
            throw IllegalStateException("No video segments in playlist")
        }

        val keyCache = ConcurrentHashMap<String, ByteArray>()
        val initCacheFile = File(workDir, "init.part")
        val initSegmentBytes: ByteArray? = when {
            initCacheFile.exists() && initCacheFile.length() > 0L -> initCacheFile.readBytes()
            mapInitUrl != null -> fetchBytesWithRetry(mapInitUrl, task.headers)?.also { bytes ->
                runCatching { FileOutputStream(initCacheFile).use { it.write(bytes) } }
            }
            else -> null
        }
        val isFmp4 = initSegmentBytes != null || segments.first().url.lowercase(Locale.ROOT).contains(".m4s")
        val ext = if (isFmp4) "mp4" else "ts"
        val mime = if (isFmp4) "video/mp4" else "video/mp2t"

        val totalCount = segments.size

        // Resume support: count already-completed atomic .part segments on disk!
        var preDone = 0
        var preBytes = 0L
        for (spec in segments) {
            val pf = File(workDir, String.format(Locale.US, "seg_%06d.part", spec.index))
            if (pf.exists() && pf.length() > 0L) {
                preDone++
                preBytes += pf.length()
            }
        }

        val completedCount = AtomicInteger(preDone)
        val downloadedBytes = AtomicLong(preBytes)
        val sessionNewBytes = AtomicLong(0L)
        val startedAtMs = System.currentTimeMillis()
        val lastNotifyMs = AtomicLong(0L)
        val lastCheckpointMs = AtomicLong(startedAtMs)
        val semaphore = Semaphore(PARALLEL_SEGMENTS)

        if (preDone > 0) {
            val resumePct = ((preDone * 97L) / totalCount).toInt().coerceIn(1, 97)
            val estTotal = (preBytes * totalCount) / preDone
            updateState(
                ActiveDownloadState(
                    key = task.key,
                    vodId = task.vodId,
                    title = task.displayTitle,
                    qualityLabel = task.qualityLabel,
                    progressPercent = resumePct,
                    downloadedBytes = preBytes,
                    totalBytes = estTotal,
                    status = DownloadStatus.DOWNLOADING,
                    posterUrl = task.posterUrl,
                    isSeries = task.isSeries,
                    season = task.season,
                    episode = task.episode,
                    speedBytesPerSec = 0L
                )
            )
        }

        val partFiles = segments.map { spec ->
            async(Dispatchers.IO) {
                val partFile = File(workDir, String.format(Locale.US, "seg_%06d.part", spec.index))
                if (partFile.exists() && partFile.length() > 0L) {
                    return@async partFile
                }
                semaphore.withPermit {
                    ensureActive()
                    val rawBytes = fetchBytesWithRetry(spec.url, task.headers)
                        ?: throw IllegalStateException("Segment ${spec.index} failed")
                    val finalBytes = if (spec.keyUri != null) {
                        val aesKey = keyCache.getOrPut(spec.keyUri) {
                            fetchBytesWithRetry(spec.keyUri, task.headers)
                                ?: throw IllegalStateException("Key fetch failed")
                        }
                        decryptAes128(rawBytes, aesKey, spec.keyIvHex, spec.sequenceNumber)
                    } else {
                        rawBytes
                    }

                    // Atomic write (.tmp -> .part) so pausing mid-segment never leaves corrupt fragments
                    val tmpFile = File(workDir, String.format(Locale.US, "seg_%06d.tmp", spec.index))
                    FileOutputStream(tmpFile).use { it.write(finalBytes) }
                    if (!tmpFile.renameTo(partFile)) {
                        FileOutputStream(partFile).use { it.write(finalBytes) }
                        tmpFile.delete()
                    }

                    val done = completedCount.incrementAndGet()
                    val bytesNow = downloadedBytes.addAndGet(finalBytes.size.toLong())
                    val newBytesNow = sessionNewBytes.addAndGet(finalBytes.size.toLong())
                    val now = System.currentTimeMillis()
                    if (now - lastNotifyMs.get() >= 350L || done == totalCount) {
                        lastNotifyMs.set(now)
                        val elapsedMs = (now - startedAtMs).coerceAtLeast(250L)
                        val speed = (newBytesNow * 1000L) / elapsedMs
                        val pct = ((done * 97L) / totalCount).toInt().coerceIn(1, 97)
                        val estTotal = if (done > 0) (bytesNow * totalCount) / done else 0L
                        updateState(
                            ActiveDownloadState(
                                key = task.key,
                                vodId = task.vodId,
                                title = task.displayTitle,
                                qualityLabel = task.qualityLabel,
                                progressPercent = pct,
                                downloadedBytes = bytesNow,
                                totalBytes = estTotal,
                                status = DownloadStatus.DOWNLOADING,
                                posterUrl = task.posterUrl,
                                isSeries = task.isSeries,
                                season = task.season,
                                episode = task.episode,
                                speedBytesPerSec = speed
                            )
                        )
                        if (now - lastCheckpointMs.get() >= 2500L) {
                            lastCheckpointMs.set(now)
                            persistTask(
                                appCtx,
                                (taskCache[task.key] ?: task).copy(
                                    downloadedBytes = bytesNow,
                                    totalBytes = estTotal,
                                    progressPercent = pct,
                                    status = DownloadStatus.DOWNLOADING
                                )
                            )
                        }
                    }
                    partFile
                }
            }
        }.awaitAll()

        ensureActive()
        updateState(
            ActiveDownloadState(
                key = task.key,
                vodId = task.vodId,
                title = task.displayTitle,
                qualityLabel = task.qualityLabel,
                progressPercent = 98,
                downloadedBytes = downloadedBytes.get(),
                totalBytes = downloadedBytes.get(),
                status = DownloadStatus.MERGING,
                posterUrl = task.posterUrl,
                isSeries = task.isSeries,
                season = task.season,
                episode = task.episode,
                speedBytesPerSec = 0L
            )
        )

        val mergedFile = File(workDir, "merged.$ext")
        val copyBuf = ByteArray(64 * 1024)
        BufferedOutputStream(FileOutputStream(mergedFile), 64 * 1024).use { out ->
            if (initSegmentBytes != null) {
                out.write(initSegmentBytes)
            }
            for (pf in partFiles) {
                ensureActive()
                FileInputStream(pf).use { inp ->
                    while (true) {
                        val n = inp.read(copyBuf)
                        if (n == -1) break
                        out.write(copyBuf, 0, n)
                    }
                }
            }
        }

        // تحويل سريع بدون إعادة ترميز (Lossless Remux) إلى MP4 مفهرس بالكامل (سواء كان TS أو fMP4)
        // لضمان عمل التقديم/التأخير ±15ث وشريط التمرير بدقة 100% في المشغّل الأوفلاين
        if (ext == "ts" || isFmp4) {
            val mp4Out = File(workDir, "merged_indexed.mp4")
            if (tryLosslessRemuxToIndexedMp4(mergedFile, mp4Out)) {
                runCatching { mergedFile.delete() }
                return@coroutineScope Triple(mp4Out, "video/mp4", "mp4")
            } else {
                runCatching { mp4Out.delete() }
            }
        }

        Triple(mergedFile, mime, ext)
    }

    private fun tryLosslessRemuxToIndexedMp4(srcInput: File, mp4Output: File): Boolean {
        if (!srcInput.exists() || srcInput.length() < 65_536L) return false
        var extractor: android.media.MediaExtractor? = null
        var muxer: android.media.MediaMuxer? = null
        var muxerStarted = false
        return try {
            extractor = android.media.MediaExtractor().apply {
                setDataSource(srcInput.absolutePath)
            }
            val trackCount = extractor.trackCount
            if (trackCount <= 0) return false

            muxer = android.media.MediaMuxer(
                mp4Output.absolutePath,
                android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )
            val trackIndexMap = HashMap<Int, Int>()
            var hasVideo = false
            for (i in 0 until trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mimeType = fmt.getString(android.media.MediaFormat.KEY_MIME).orEmpty().lowercase(Locale.ROOT)
                val supported = mimeType.startsWith("video/avc") ||
                    mimeType.startsWith("video/hevc") ||
                    mimeType.startsWith("video/mp4v") ||
                    mimeType.startsWith("audio/mp4a-latm")
                if (supported) {
                    val dstTrack = muxer.addTrack(fmt)
                    trackIndexMap[i] = dstTrack
                    extractor.selectTrack(i)
                    if (mimeType.startsWith("video/")) hasVideo = true
                }
            }
            if (!hasVideo || trackIndexMap.isEmpty()) return false

            muxer.start()
            muxerStarted = true

            val buffer = java.nio.ByteBuffer.allocate(2 * 1024 * 1024)
            val bufferInfo = android.media.MediaCodec.BufferInfo()
            val maxPtsByTrack = HashMap<Int, Long>()
            val ptsOffsetByTrack = HashMap<Int, Long>()
            val basePtsByTrack = HashMap<Int, Long>()
            var samplesWritten = 0

            while (true) {
                val srcTrack = extractor.sampleTrackIndex
                if (srcTrack < 0) break
                val dstTrack = trackIndexMap[srcTrack]
                if (dstTrack == null) {
                    extractor.advance()
                    continue
                }
                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                val rawPts = extractor.sampleTime.coerceAtLeast(0L)
                // تطبيع بداية التوقيت عند 0 لتجنّب شذوذ التوقيت العالي في مقاطع HLS
                val basePts = basePtsByTrack.getOrPut(dstTrack) { rawPts }
                val normalizedRaw = (rawPts - basePts).coerceAtLeast(0L)
                var offset = ptsOffsetByTrack[dstTrack] ?: 0L
                val maxSeen = maxPtsByTrack[dstTrack] ?: -1L

                // نصحّح فقط الانقطاع الحقيقي (تراجع > 2 ثانية بسبب إعادة تصفير PTS بين مقاطع HLS)
                // ولا نكسر أبداً ترتيب إطارات B-frames الطبيعي (تراجع بسيط < 1 ثانية)!
                var adjustedPts = normalizedRaw + offset
                if (maxSeen >= 0L && (maxSeen - adjustedPts) > 2_000_000L) {
                    offset = (maxSeen + 33_333L) - normalizedRaw
                    ptsOffsetByTrack[dstTrack] = offset
                    adjustedPts = normalizedRaw + offset
                }
                if (adjustedPts > maxSeen) {
                    maxPtsByTrack[dstTrack] = adjustedPts
                }

                val srcFlags = extractor.sampleFlags
                var muxFlags = 0
                if ((srcFlags and android.media.MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    muxFlags = muxFlags or android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                }

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = adjustedPts.coerceAtLeast(0L)
                bufferInfo.flags = muxFlags
                muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                samplesWritten++
                extractor.advance()
            }

            muxer.stop()
            muxerStarted = false
            samplesWritten > 30 && mp4Output.exists() && mp4Output.length() > (srcInput.length() / 3L)
        } catch (e: Exception) {
            Log.w(TAG, "Lossless Remux->MP4 fallback: ${e.message}")
            false
        } finally {
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor?.release() }
        }
    }

    private fun exportFileToDownloads(
        appCtx: Context,
        tempFile: File,
        displayName: String,
        mimeType: String
    ): Pair<String, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appCtx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/REYZO")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        copyFileToStream(tempFile, out)
                    }
                    val finishVals = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(uri, finishVals, null, null)
                    return "" to uri.toString()
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    Log.w(TAG, "MediaStore export fallback: ${e.message}")
                }
            }
        }

        val fallbackDir = File(
            appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appCtx.filesDir,
            "REYZO"
        )
        if (!fallbackDir.exists()) fallbackDir.mkdirs()
        val destFile = File(fallbackDir, displayName)
        FileOutputStream(destFile).use { out ->
            copyFileToStream(tempFile, out)
        }
        return destFile.absolutePath to ""
    }

    private fun copyFileToStream(src: File, out: OutputStream) {
        val buf = ByteArray(64 * 1024)
        FileInputStream(src).use { inp ->
            while (true) {
                val n = inp.read(buf)
                if (n == -1) break
                out.write(buf, 0, n)
            }
        }
    }

    private fun buildHeaders(source: StreamSource, extra: Map<String, String>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        extra.forEach { (k, v) -> if (v.isNotBlank()) map[k] = v }
        if (source.userAgent.isNotBlank() && !map.containsKey("User-Agent")) {
            map["User-Agent"] = source.userAgent
        }
        if (source.referer.isNotBlank() && !map.containsKey("Referer")) {
            map["Referer"] = source.referer
        }
        if (source.origin.isNotBlank() && !map.containsKey("Origin")) {
            map["Origin"] = source.origin
        }
        if (!map.containsKey("User-Agent")) {
            map["User-Agent"] = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        }
        return map
    }

    private fun buildOkHttpRequest(url: String, headers: Map<String, String>): Request {
        val b = Request.Builder().url(url).header("Accept", "*/*")
        headers.forEach { (k, v) -> if (v.isNotBlank()) b.header(k, v) }
        return b.build()
    }

    private fun probeDirectContentLength(url: String, headers: Map<String, String>): Long {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-1")
                .apply { headers.forEach { (k, v) -> if (v.isNotBlank()) header(k, v) } }
                .build()
            PrimePlayerEngine.vodOkHttpClient.newCall(req).execute().use { resp ->
                val cr = resp.header("Content-Range").orEmpty()
                cr.substringAfter("/", "").toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull()
                    ?: 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun fetchText(url: String, headers: Map<String, String>): String {
        return try {
            downloadHttpClient.newCall(buildOkHttpRequest(url, headers)).execute().use { resp ->
                if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun fetchBytesWithRetry(url: String, headers: Map<String, String>): ByteArray? {
        repeat(SEGMENT_RETRIES) { attempt ->
            try {
                downloadHttpClient.newCall(buildOkHttpRequest(url, headers)).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty()) return bytes
                    }
                }
            } catch (_: Exception) {
                if (attempt < SEGMENT_RETRIES - 1) {
                    runCatching { Thread.sleep(320L * (attempt + 1)) }
                }
            }
        }
        return null
    }

    private fun pickHighestVariantUrl(masterUrl: String, masterText: String): String? {
        var bestUrl: String? = null
        var bestScore = -1L
        var pendingInfo: String? = null
        for (rawLine in masterText.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                pendingInfo = line
            } else if (!line.startsWith("#") && pendingInfo != null) {
                val bw = Regex("BANDWIDTH=(\\d+)", RegexOption.IGNORE_CASE)
                    .find(pendingInfo)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val h = Regex("RESOLUTION=\\d+x(\\d+)", RegexOption.IGNORE_CASE)
                    .find(pendingInfo)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val score = (h * 10_000_000L) + bw
                if (score > bestScore) {
                    bestScore = score
                    bestUrl = resolveUrl(masterUrl, line)
                }
                pendingInfo = null
            }
        }
        return bestUrl
    }

    private fun decryptAes128(data: ByteArray, keyBytes: ByteArray, ivHex: String?, seq: Long): ByteArray {
        return try {
            val iv = ByteArray(16)
            if (!ivHex.isNullOrBlank()) {
                val padded = ivHex.padStart(32, '0').takeLast(32)
                for (i in 0 until 16) {
                    iv[i] = padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
            } else {
                for (i in 0 until 8) {
                    iv[15 - i] = ((seq ushr (i * 8)) and 0xFFL).toByte()
                }
            }
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
            cipher.doFinal(data)
        } catch (_: Exception) {
            data
        }
    }

    private fun resolveUrl(baseUrl: String, relative: String): String {
        val r = relative.trim()
        if (r.startsWith("http://", true) || r.startsWith("https://", true)) return r
        return runCatching { URI(baseUrl).resolve(r).toString() }.getOrDefault(r)
    }

    private fun guessHeightFromBandwidth(bw: Long): Int = when {
        bw >= 4_500_000L -> 1080
        bw >= 2_000_000L -> 720
        bw >= 800_000L -> 480
        bw > 0L -> 360
        else -> 720
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.replace(Regex("[^\\p{L}\\p{N}_\\- ]+"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(64)
            .ifEmpty { "REYZO_Video_${System.currentTimeMillis()}" }
    }

    private fun canPostNotifications(ctx: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun postProgressNotification(
        ctx: Context,
        notifId: Int,
        title: String,
        progress: Int,
        indeterminate: Boolean,
        finished: Boolean
    ) {
        if (!canPostNotifications(ctx)) return
        runCatching {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "REYZO Downloads",
                    NotificationManager.IMPORTANCE_LOW
                )
                nm.createNotificationChannel(ch)
            }
            val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_download_cloud)
                .setContentTitle(title)
                .setOnlyAlertOnce(true)
            if (finished) {
                builder.setContentText(ctx.getString(R.string.dl_completed_saved))
                    .setProgress(0, 0, false)
                    .setOngoing(false)
                    .setAutoCancel(true)
            } else {
                builder.setContentText(if (indeterminate) ctx.getString(R.string.dl_preparing) else "$progress%")
                    .setProgress(100, progress, indeterminate)
                    .setOngoing(true)
            }
            nm.notify(notifId, builder.build())
        }
    }

    private fun cancelNotification(ctx: Context, notifId: Int) {
        runCatching {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notifId)
        }
    }
}
