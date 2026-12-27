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

/**
 * محرك تحميل حقيقي مدمج داخل Reyzo TV:
 * - يكتشف تلقائياً روابط MP4/MKV المباشرة وكذلك روابط HLS (.m3u8) حتى لو كانت مخفية خلف Proxy بدون امتداد .m3u8
 * - تحميل متوازٍ سريع للمقاطع مع فك تشفير AES-128 ودمجها في ملف فيديو واحد قابل للتشغيل 100% بدون إنترنت
 * - يحفظ البوستر والترجمة المفضلة للمستخدم محلياً للعرض والتشغيل أوفلاين بالكامل
 */
object MovieDownloadManager {

    private const val TAG = "MovieDownloadManager"
    private const val CHANNEL_ID = "reyzo_movie_downloads"
    private const val PARALLEL_SEGMENTS = 4
    private const val SEGMENT_RETRIES = 3

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runningJobs = ConcurrentHashMap<String, Job>()

    private val _downloadsFlow = MutableStateFlow<Map<String, ActiveDownloadState>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, ActiveDownloadState>> = _downloadsFlow.asStateFlow()

    fun buildDownloadKey(vodId: String, isSeries: Boolean, season: Int = 1, episode: Int = 1): String =
        if (isSeries) "${vodId}_s${season}_e$episode" else "${vodId}_movie"

    fun getStateForKey(key: String): ActiveDownloadState? = _downloadsFlow.value[key]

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
        cancelDownload(record.key)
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

    fun cancelDownload(key: String) {
        runningJobs.remove(key)?.cancel()
        val prev = _downloadsFlow.value[key]
        if (prev != null && prev.status != DownloadStatus.COMPLETED) {
            updateState(prev.copy(status = DownloadStatus.CANCELED))
        }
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
        val key = buildDownloadKey(vod.id, vod.isSeries, season, episode)
        if (runningJobs[key]?.isActive == true) return key

        // Enforce Wi-Fi Only preference if enabled by the user in Downloads Settings
        val dlPrefs = appCtx.getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
        if (dlPrefs.getBoolean("dl_wifi_only", false)) {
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
                return key
            }
        }

        val displayTitle = if (vod.isSeries) {
            "${vod.title} • S${season}E${episode}"
        } else {
            vod.title
        }

        val effectiveHeaders = buildHeaders(source, extraHeaders)
        val notifId = key.hashCode() and 0x7FFFFFFF

        updateState(
            ActiveDownloadState(
                key = key,
                vodId = vod.id,
                title = displayTitle,
                qualityLabel = option.label,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                status = DownloadStatus.PREPARING,
                posterUrl = vod.posterUrl,
                isSeries = vod.isSeries,
                season = season,
                episode = episode,
                speedBytesPerSec = 0L
            )
        )
        postProgressNotification(appCtx, notifId, displayTitle, 0, indeterminate = true, finished = false)

        val job = downloadScope.launch {
            val workDir = File(appCtx.cacheDir, "reyzo_dl_${key.hashCode() and 0x7FFFFFFF}")
            try {
                if (workDir.exists()) workDir.deleteRecursively()
                workDir.mkdirs()

                // Fetch offline poster + preferred offline subtitle in parallel with video download!
                val posterJob = async(Dispatchers.IO) { cachePosterLocally(appCtx, key, vod.posterUrl) }
                val subJob = async(Dispatchers.IO) { downloadPreferredSubtitleLocally(appCtx, key, vod, season, episode) }

                val (mergedTempFile, mimeType, fileExt) = if (option.isHls) {
                    downloadHlsToTempFile(
                        appCtx = appCtx,
                        key = key,
                        vod = vod,
                        season = season,
                        episode = episode,
                        displayTitle = displayTitle,
                        qualityLabel = option.label,
                        playlistUrl = option.url,
                        headers = effectiveHeaders,
                        workDir = workDir,
                        notifId = notifId
                    )
                } else {
                    downloadDirectFileToTemp(
                        appCtx = appCtx,
                        key = key,
                        vod = vod,
                        season = season,
                        episode = episode,
                        displayTitle = displayTitle,
                        qualityLabel = option.label,
                        fileUrl = option.url,
                        headers = effectiveHeaders,
                        workDir = workDir,
                        notifId = notifId
                    )
                }

                ensureActive()

                updateState(
                    ActiveDownloadState(
                        key = key,
                        vodId = vod.id,
                        title = displayTitle,
                        qualityLabel = option.label,
                        progressPercent = 99,
                        downloadedBytes = mergedTempFile.length(),
                        totalBytes = mergedTempFile.length(),
                        status = DownloadStatus.MERGING,
                        posterUrl = vod.posterUrl,
                        isSeries = vod.isSeries,
                        season = season,
                        episode = episode,
                        speedBytesPerSec = 0L
                    )
                )

                val safeBaseName = sanitizeFileName("${displayTitle}_${option.label}")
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
                    vodId = vod.id,
                    title = if (vod.isSeries) vod.title else displayTitle,
                    posterUrl = vod.posterUrl,
                    backdropUrl = vod.backdropUrl.ifEmpty { vod.posterUrl },
                    rating = vod.rating,
                    year = vod.year,
                    isSeries = vod.isSeries,
                    season = season,
                    episode = episode,
                    qualityLabel = option.label,
                    localPath = savedPath,
                    contentUri = savedUri,
                    fileSizeBytes = finalSize,
                    downloadedAt = System.currentTimeMillis(),
                    localPosterPath = localPoster,
                    localSubtitlePath = localSub,
                    subtitleLang = subLang
                )
                SessionManager.saveDownloadedMovie(appCtx, record)

                updateState(
                    ActiveDownloadState(
                        key = key,
                        vodId = vod.id,
                        title = displayTitle,
                        qualityLabel = option.label,
                        progressPercent = 100,
                        downloadedBytes = finalSize,
                        totalBytes = finalSize,
                        status = DownloadStatus.COMPLETED,
                        posterUrl = vod.posterUrl,
                        isSeries = vod.isSeries,
                        season = season,
                        episode = episode,
                        speedBytesPerSec = 0L
                    )
                )
                postProgressNotification(appCtx, notifId, displayTitle, 100, indeterminate = false, finished = true)
            } catch (ce: CancellationException) {
                cancelNotification(appCtx, notifId)
                updateState(
                    ActiveDownloadState(
                        key = key,
                        vodId = vod.id,
                        title = displayTitle,
                        qualityLabel = option.label,
                        progressPercent = 0,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        status = DownloadStatus.CANCELED,
                        posterUrl = vod.posterUrl,
                        isSeries = vod.isSeries,
                        season = season,
                        episode = episode
                    )
                )
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Download failed for $displayTitle: ${e.message}")
                cancelNotification(appCtx, notifId)
                updateState(
                    ActiveDownloadState(
                        key = key,
                        vodId = vod.id,
                        title = displayTitle,
                        qualityLabel = option.label,
                        progressPercent = 0,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        status = DownloadStatus.FAILED,
                        errorMessage = e.message ?: "Download error",
                        posterUrl = vod.posterUrl,
                        isSeries = vod.isSeries,
                        season = season,
                        episode = episode
                    )
                )
            } finally {
                runningJobs.remove(key)
                runCatching { workDir.deleteRecursively() }
            }
        }
        runningJobs[key] = job
        return key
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
        key: String,
        vod: VodItem,
        season: Int,
        episode: Int,
        displayTitle: String,
        qualityLabel: String,
        fileUrl: String,
        headers: Map<String, String>,
        workDir: File,
        notifId: Int
    ): Triple<File, String, String> = withContext(Dispatchers.IO) {
        val outFile = File(workDir, "video.mp4")
        val req = buildOkHttpRequest(fileUrl, headers)
        var redirectToHls = false

        PrimePlayerEngine.vodOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val ct = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
            val body = resp.body ?: throw IllegalStateException("Empty stream")
            if (ct.contains("mpegurl") || ct.contains("m3u8")) {
                redirectToHls = true
            } else {
                val total = body.contentLength().coerceAtLeast(0L)
                val buffer = ByteArray(64 * 1024)
                var downloaded = 0L
                var lastBytes = 0L
                var lastNotifyMs = System.currentTimeMillis()
                var checkedFirstChunk = false
                body.byteStream().use { input ->
                    BufferedOutputStream(FileOutputStream(outFile), 64 * 1024).use { output ->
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
                                val speed = ((downloaded - lastBytes) * 1000L) / dt.coerceAtLeast(1L)
                                lastBytes = downloaded
                                lastNotifyMs = now
                                val pct = if (total > 0L) ((downloaded * 98L) / total).toInt().coerceIn(1, 98) else 0
                                updateState(
                                    ActiveDownloadState(
                                        key = key,
                                        vodId = vod.id,
                                        title = displayTitle,
                                        qualityLabel = qualityLabel,
                                        progressPercent = pct,
                                        downloadedBytes = downloaded,
                                        totalBytes = total,
                                        status = DownloadStatus.DOWNLOADING,
                                        posterUrl = vod.posterUrl,
                                        isSeries = vod.isSeries,
                                        season = season,
                                        episode = episode,
                                        speedBytesPerSec = speed
                                    )
                                )
                                postProgressNotification(appCtx, notifId, displayTitle, pct, indeterminate = total <= 0L, finished = false)
                            }
                        }
                    }
                }
            }
        }

        if (redirectToHls) {
            runCatching { outFile.delete() }
            return@withContext downloadHlsToTempFile(
                appCtx = appCtx,
                key = key,
                vod = vod,
                season = season,
                episode = episode,
                displayTitle = displayTitle,
                qualityLabel = qualityLabel,
                playlistUrl = fileUrl,
                headers = headers,
                workDir = workDir,
                notifId = notifId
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
        key: String,
        vod: VodItem,
        season: Int,
        episode: Int,
        displayTitle: String,
        qualityLabel: String,
        playlistUrl: String,
        headers: Map<String, String>,
        workDir: File,
        notifId: Int
    ): Triple<File, String, String> = coroutineScope {
        val rawPlaylist = fetchText(playlistUrl, headers)
        if (rawPlaylist.isBlank() || !rawPlaylist.contains("#EXTM3U", ignoreCase = true)) {
            throw IllegalStateException("Invalid HLS playlist")
        }

        // إذا كان الرابط لا يزال Master Playlist، نختار أعلى جودة منه تلقائياً
        val mediaPlaylistUrl: String
        val mediaPlaylistText: String
        if (rawPlaylist.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            val subUrl = pickHighestVariantUrl(playlistUrl, rawPlaylist)
                ?: throw IllegalStateException("No playable HLS variant found")
            mediaPlaylistUrl = subUrl
            mediaPlaylistText = fetchText(subUrl, headers)
        } else {
            mediaPlaylistUrl = playlistUrl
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
        val initSegmentBytes: ByteArray? = mapInitUrl?.let { fetchBytesWithRetry(it, headers) }
        val isFmp4 = initSegmentBytes != null || segments.first().url.lowercase(Locale.ROOT).contains(".m4s")
        val ext = if (isFmp4) "mp4" else "ts"
        val mime = if (isFmp4) "video/mp4" else "video/mp2t"

        val totalCount = segments.size
        val completedCount = AtomicInteger(0)
        val downloadedBytes = AtomicLong(0L)
        val startedAtMs = System.currentTimeMillis()
        val lastNotifyMs = AtomicLong(0L)
        val semaphore = Semaphore(PARALLEL_SEGMENTS)

        val partFiles = segments.map { spec ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    ensureActive()
                    val rawBytes = fetchBytesWithRetry(spec.url, headers)
                        ?: throw IllegalStateException("Segment ${spec.index} failed")
                    val finalBytes = if (spec.keyUri != null) {
                        val aesKey = keyCache.getOrPut(spec.keyUri) {
                            fetchBytesWithRetry(spec.keyUri, headers)
                                ?: throw IllegalStateException("Key fetch failed")
                        }
                        decryptAes128(rawBytes, aesKey, spec.keyIvHex, spec.sequenceNumber)
                    } else {
                        rawBytes
                    }

                    val partFile = File(workDir, String.format(Locale.US, "seg_%06d.part", spec.index))
                    FileOutputStream(partFile).use { it.write(finalBytes) }

                    val done = completedCount.incrementAndGet()
                    val bytesNow = downloadedBytes.addAndGet(finalBytes.size.toLong())
                    val now = System.currentTimeMillis()
                    if (now - lastNotifyMs.get() >= 350L || done == totalCount) {
                        lastNotifyMs.set(now)
                        val elapsedMs = (now - startedAtMs).coerceAtLeast(250L)
                        val speed = (bytesNow * 1000L) / elapsedMs
                        val pct = ((done * 97L) / totalCount).toInt().coerceIn(1, 97)
                        val estTotal = if (done > 0) (bytesNow * totalCount) / done else 0L
                        updateState(
                            ActiveDownloadState(
                                key = key,
                                vodId = vod.id,
                                title = displayTitle,
                                qualityLabel = qualityLabel,
                                progressPercent = pct,
                                downloadedBytes = bytesNow,
                                totalBytes = estTotal,
                                status = DownloadStatus.DOWNLOADING,
                                posterUrl = vod.posterUrl,
                                isSeries = vod.isSeries,
                                season = season,
                                episode = episode,
                                speedBytesPerSec = speed
                            )
                        )
                        postProgressNotification(appCtx, notifId, displayTitle, pct, indeterminate = false, finished = false)
                    }
                    partFile
                }
            }
        }.awaitAll()

        ensureActive()
        updateState(
            ActiveDownloadState(
                key = key,
                vodId = vod.id,
                title = displayTitle,
                qualityLabel = qualityLabel,
                progressPercent = 98,
                downloadedBytes = downloadedBytes.get(),
                totalBytes = downloadedBytes.get(),
                status = DownloadStatus.MERGING,
                posterUrl = vod.posterUrl,
                isSeries = vod.isSeries,
                season = season,
                episode = episode,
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
                pf.delete()
            }
        }

        Triple(mergedFile, mime, ext)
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
            PrimePlayerEngine.vodOkHttpClient.newCall(buildOkHttpRequest(url, headers)).execute().use { resp ->
                if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun fetchBytesWithRetry(url: String, headers: Map<String, String>): ByteArray? {
        repeat(SEGMENT_RETRIES) { attempt ->
            try {
                PrimePlayerEngine.vodOkHttpClient.newCall(buildOkHttpRequest(url, headers)).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val bytes = resp.body?.bytes()
                        if (bytes != null && bytes.isNotEmpty()) return bytes
                    }
                }
            } catch (_: Exception) {
                if (attempt < SEGMENT_RETRIES - 1) {
                    runCatching { Thread.sleep(220L * (attempt + 1)) }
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
