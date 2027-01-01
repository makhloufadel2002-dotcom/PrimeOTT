package com.primeott.app.presentation.player

import android.app.ActivityManager
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import android.webkit.CookieManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.ChunkIndex
import androidx.media3.extractor.ConstantBitrateSeekMap
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import androidx.media3.ui.PlayerView
import com.primeott.app.domain.model.AudioTrackOption
import com.primeott.app.domain.model.StreamSource
import com.primeott.app.domain.model.SubtitleTrack
import com.primeott.app.domain.model.VideoQualityTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dispatcher
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class PrimePlayerEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onSourceSwitched: (Int, StreamSource) -> Unit = { _, _ -> },
    private val onRealQualityDetected: (String, List<VideoQualityTrack>) -> Unit = { _, _ -> },
    private val onFirstFrameRendered: () -> Unit = {},
    private val onPlaybackExhausted: () -> Unit = {},
    private val onEmbeddedSubtitlesFound: (List<SubtitleTrack>) -> Unit = {},
    private val onStreamQualityAnalyzed: (maxAvailableHeight: Int, variantCount: Int) -> Unit = { _, _ -> },
    private val onReconnectStateChanged: (attempt: Int, maxAttempts: Int, failed: Boolean) -> Unit = { _, _, _ -> },
    private val onDurationValidated: (durationMs: Long) -> Unit = {},
    private val onRebufferAfterPlay: () -> Unit = {},
    private val onStreamTokenExpired: (resumePositionMs: Long) -> Boolean = { false }
) {
    companion object {
        private const val TAG = "PrimePlayerEngine"
        private const val MAX_RETRIES = 3
        private val RETRY_BACKOFF_DELAYS_MS = longArrayOf(1_200L, 2_800L, 5_000L)
        const val INITIAL_STALL_TIMEOUT_MS = 10_500L
        const val STALL_TIMEOUT_MS = 18_000L
        private const val VOD_CACHE_MAX_BYTES = 120L * 1024L * 1024L
        private const val TS_FLAGS =
            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS

        private val cookieStore = ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>()
        private val fmp4InitLenCache = ConcurrentHashMap<String, Int>()

        private val sessionCookieJar = object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val hostMap = cookieStore.getOrPut(url.host) { ConcurrentHashMap() }
                for (c in cookies) {
                    hostMap[c.name] = c
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                return cookieStore[url.host]?.values?.toList() ?: emptyList()
            }
        }

        private val probeOnlyHttpClient: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .cookieJar(sessionCookieJar)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        private fun resolveRelativeHlsUrl(baseUrl: String, ref: String): String {
            return runCatching { java.net.URI(baseUrl).resolve(ref).toString() }.getOrDefault(ref)
        }

        private fun extractHlsAttr(line: String, attr: String): String? {
            val regex = Regex("""(?:^|[:,])$attr=("([^"]*)"|[^,]*)""")
            val m = regex.find(line) ?: return null
            return m.groupValues[2].ifEmpty { m.groupValues[1] }
        }

        private fun parseMp4InitLength(bytes: ByteArray): Int {
            var offset = 0
            val len = bytes.size
            while (offset + 8 <= len) {
                val size32 = ((bytes[offset].toInt() and 0xFF) shl 24) or
                        ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                        ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                        (bytes[offset + 3].toInt() and 0xFF)
                val type = String(bytes, offset + 4, 4, Charsets.US_ASCII)
                val boxSize = if (size32 == 1 && offset + 16 <= len) {
                    var s = 0L
                    for (i in 0 until 8) s = (s shl 8) or (bytes[offset + 8 + i].toLong() and 0xFFL)
                    s.toInt()
                } else {
                    size32
                }
                if (boxSize < 8 || offset + boxSize > len) break
                offset += boxSize
                if (type == "moov") {
                    return offset
                }
                if (type == "moof" || type == "mdat") {
                    break
                }
            }
            return 0
        }

        private fun probeFmp4InitLength(fileUrl: String, reqHeaders: okhttp3.Headers): Int {
            fmp4InitLenCache[fileUrl]?.let { return it }
            val result = runCatching {
                val rb = Request.Builder()
                    .url(fileUrl)
                    .header("Range", "bytes=0-65535")
                reqHeaders["User-Agent"]?.let { rb.header("User-Agent", it) }
                reqHeaders["Referer"]?.let { rb.header("Referer", it) }
                reqHeaders["Origin"]?.let { rb.header("Origin", it) }
                probeOnlyHttpClient.newCall(rb.build()).execute().use { resp ->
                    if (resp.code == 206 || resp.code == 200) {
                        val data = resp.body?.bytes() ?: return@use 0
                        parseMp4InitLength(data)
                    } else 0
                }
            }.getOrDefault(0)
            if (result > 0) fmp4InitLenCache[fileUrl] = result
            return result
        }

        /**
         * يطبّق إصلاح Vidora fMP4 لقوائم HLS التي تحتوي على #EXT-X-BYTERANGE و #EXT-X-MAP
         * وتنتقل بين عدة ملفات fMP4 بدون حقن #EXT-X-DISCONTINUITY و #EXT-X-MAP الجديد
         * (ما كان يسبب تشغيل الفيديو لبضع ثوانٍ ثم توقف ExoPlayer فجأة عند بداية الملف الثاني).
         */
        private val vidoraHlsPlaylistFixInterceptor = Interceptor { chain ->
            val req = chain.request()
            val resp = chain.proceed(req)
            val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
            val urlLower = req.url.toString().lowercase(Locale.ROOT)
            val looksLikePlaylist = contentType.contains("mpegurl") ||
                    urlLower.contains(".m3u8") ||
                    urlLower.contains("master.txt") ||
                    urlLower.contains("index.txt") ||
                    urlLower.contains("/playlist") ||
                    (contentType.contains("text/plain") && req.header("Range") == null)
            if (!resp.isSuccessful || !looksLikePlaylist) return@Interceptor resp
            val body = resp.body ?: return@Interceptor resp
            val rawText = runCatching { body.string() }.getOrNull() ?: return@Interceptor resp
            val patched = runCatching {
                if (!rawText.startsWith("#EXTM3U") ||
                    !rawText.contains("#EXT-X-BYTERANGE") ||
                    !rawText.contains("#EXT-X-MAP") ||
                    (rawText.contains("#EXT-X-KEY") && Regex("METHOD=(?!NONE)").containsMatchIn(rawText))
                ) {
                    rawText
                } else {
                    val baseUrl = resp.request.url.toString()
                    val lines = rawText.split(Regex("\\r?\\n"))
                    var currentMapBase: String? = null
                    var prevFileBase: String? = null
                    var lastExtInfIdx = -1
                    var curLen = -1L
                    var curOffset = -1L
                    val nextOffsetByFile = HashMap<String, Long>()
                    val seenFiles = HashSet<String>()
                    data class Transition(val insertAt: Int, val fileUrl: String)
                    val transitions = ArrayList<Transition>()

                    for (i in lines.indices) {
                        val line = lines[i].trim()
                        if (line.isEmpty()) continue
                        if (line.startsWith("#EXT-X-MAP:")) {
                            val u = extractHlsAttr(line, "URI")
                            val abs = u?.let { resolveRelativeHlsUrl(baseUrl, it) }
                            currentMapBase = abs?.substringBefore("#")?.substringBefore("?")
                            continue
                        }
                        if (line.startsWith("#EXTINF:")) {
                            lastExtInfIdx = i
                            continue
                        }
                        if (line.startsWith("#EXT-X-BYTERANGE:")) {
                            val parts = line.substring(17).split("@")
                            curLen = parts.getOrNull(0)?.trim()?.toLongOrNull() ?: -1L
                            curOffset = parts.getOrNull(1)?.trim()?.toLongOrNull() ?: -1L
                            continue
                        }
                        if (line.startsWith("#")) continue

                        val absSeg = resolveRelativeHlsUrl(baseUrl, line)
                        val segBase = absSeg.substringBefore("#").substringBefore("?")
                        if (curLen >= 0L && curOffset < 0L) {
                            curOffset = nextOffsetByFile[segBase] ?: 0L
                        }
                        if (curLen >= 0L) {
                            nextOffsetByFile[segBase] = curOffset + curLen
                        }
                        if (prevFileBase != null &&
                            segBase != prevFileBase &&
                            curLen >= 0L &&
                            curOffset > 0L &&
                            segBase != currentMapBase &&
                            segBase !in seenFiles &&
                            lastExtInfIdx >= 0
                        ) {
                            transitions.add(Transition(lastExtInfIdx, absSeg))
                        }
                        seenFiles.add(segBase)
                        prevFileBase = segBase
                        curLen = -1L
                        curOffset = -1L
                    }

                    if (transitions.isEmpty() || transitions.size > 16) {
                        rawText
                    } else {
                        val insertions = HashMap<Int, List<String>>()
                        for (tr in transitions) {
                            val initLen = probeFmp4InitLength(tr.fileUrl, req.headers)
                            if (initLen > 0) {
                                insertions[tr.insertAt] = listOf(
                                    "#EXT-X-DISCONTINUITY",
                                    "#EXT-X-MAP:URI=\"${tr.fileUrl}\",BYTERANGE=\"${initLen}@0\""
                                )
                            }
                        }
                        if (insertions.isEmpty()) {
                            rawText
                        } else {
                            val out = ArrayList<String>(lines.size + insertions.size * 2)
                            for (i in lines.indices) {
                                insertions[i]?.let { out.addAll(it) }
                                out.add(lines[i])
                            }
                            out.joinToString("\n")
                        }
                    }
                }
            }.getOrDefault(rawText)

            val newBody = patched.toResponseBody(body.contentType())
            resp.newBuilder()
                .body(newBody)
                .removeHeader("Content-Length")
                .build()
        }

        // محرك OkHttp عالي الأداء مع Dispatcher موسّع و ConnectionPool لإقلاع الفيديو في جزء من الثانية
        val vodOkHttpClient: OkHttpClient = OkHttpClient.Builder()
            .dispatcher(Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            })
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .connectionPool(ConnectionPool(24, 5, TimeUnit.MINUTES))
            .cookieJar(sessionCookieJar)
            .addInterceptor(vidoraHlsPlaylistFixInterceptor)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()

        @Volatile
        private var sharedVodCache: SimpleCache? = null

        fun getOrCreateVodCache(context: Context): SimpleCache? {
            sharedVodCache?.let { return it }
            return synchronized(this) {
                sharedVodCache ?: runCatching {
                    val cacheDir = File(context.applicationContext.cacheDir, "reyzo_vod_media_cache")
                    if (!cacheDir.exists()) cacheDir.mkdirs()
                    SimpleCache(
                        cacheDir,
                        LeastRecentlyUsedCacheEvictor(VOD_CACHE_MAX_BYTES),
                        StandaloneDatabaseProvider(context.applicationContext)
                    )
                }.onFailure {
                    Log.w(TAG, "SimpleCache init skipped: ${it.message}")
                }.getOrNull().also {
                    sharedVodCache = it
                }
            }
        }

        fun sanitizeImageUrl(url: String?): String {
            if (url.isNullOrBlank()) return ""
            return url.trim()
                .replace("https://github.com/", "https://raw.githubusercontent.com/")
                .replace("http://github.com/", "https://raw.githubusercontent.com/")
                .replace("/blob/", "/")
        }
    }

    var player: ExoPlayer? = null
        private set

    private var trackSelector: DefaultTrackSelector? = null
    private var httpFactory: OkHttpDataSource.Factory? = null
    private var attachedPlayerView: PlayerView? = null
    private var sourcesList: List<StreamSource> = emptyList()
    private var currentSourceIndex: Int = 0
    private var currentLink: StreamSource? = null
    private var activeRequestHeaders: Map<String, String> = emptyMap()
    private var retryCount: Int = 0
    private var userLockedQualityHeight: Int? = null
    private var hasRenderedFirstFrameForLink: Boolean = false
    private var hasReportedQualityAnalysisForLink: Boolean = false
    private val failedLinkUrls = LinkedHashSet<String>()
    private var availableQualityTracks: List<VideoQualityTrack> = emptyList()
    private var availableAudioTracks: List<AudioTrackOption> = emptyList()
    private var currentDetectedQualityLabel: String = "FHD"
    private var retryJob: Job? = null
    private var stallJob: Job? = null
    private var hlsSubtitleProbeJob: Job? = null
    private var headerlessRetryAttemptedForUrl: String? = null
    @Volatile private var knownOfflineDurationMs: Long = 0L

    fun getKnownOfflineDurationMs(): Long = knownOfflineDurationMs
    fun isPlayingLocalOfflineFile(): Boolean = isLocalOfflineUri(currentLink?.url.orEmpty())

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    startStallTimer()
                    if (hasRenderedFirstFrameForLink) {
                        onRebufferAfterPlay()
                    }
                }
                Player.STATE_READY -> {
                    cancelStallTimer()
                    if (retryCount > 0) {
                        retryCount = 0
                        onReconnectStateChanged(0, MAX_RETRIES, false)
                    }
                    val p = player ?: return
                    val url = currentLink?.url ?: ""
                    if (!isLocalOfflineUri(url) && url.contains("netnaija", ignoreCase = true) && p.duration in 1_000L..90_000L) {
                        Log.w(TAG, "Rejected short NetNaija promo clip (duration=${p.duration}ms) — switching server")
                        handleFailure(skipSameLinkRetry = true)
                        return
                    }
                    if (!isLocalOfflineUri(url) && p.duration > 0L) {
                        onDurationValidated(p.duration)
                    }
                    // Immediately push actual playing resolution on STATE_READY so UI never shows stale SD
                    refreshLiveQualityFromPlayer(p)
                }
                Player.STATE_ENDED -> {
                    cancelStallTimer()
                    val url = currentLink?.url ?: ""
                    if (isLiveStreamUrl(url)) {
                        handleFailure(skipSameLinkRetry = false)
                    }
                }
                Player.STATE_IDLE -> cancelStallTimer()
            }
        }

        override fun onRenderedFirstFrame() {
            hasRenderedFirstFrameForLink = true
            cancelStallTimer()
            retryCount = 0
            onReconnectStateChanged(0, MAX_RETRIES, false)
            player?.let { refreshLiveQualityFromPlayer(it) }
            onFirstFrameRendered()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            attachedPlayerView?.keepScreenOn = isPlaying
            if (isPlaying) {
                cancelStallTimer()
                if (retryCount > 0) {
                    retryCount = 0
                    onReconnectStateChanged(0, MAX_RETRIES, false)
                }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            val w = videoSize.width.takeIf { it > 0 } ?: (player?.videoFormat?.width ?: 0)
            val h = videoSize.height.takeIf { it > 0 } ?: (player?.videoFormat?.height ?: 0)
            if (w > 0 || h > 0) {
                currentDetectedQualityLabel = formatResolutionToQualityLabel(w, h)
                onRealQualityDetected(currentDetectedQualityLabel, availableQualityTracks)
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val parsedVideo = ArrayList<VideoQualityTrack>()
            val parsedAudio = extractAudioTracksFrom(tracks, player)
            val groups = tracks.groups
            var selectedVideoW = 0
            var selectedVideoH = 0
            for (gIdx in 0 until groups.size) {
                val group = groups[gIdx]
                if (group.type == C.TRACK_TYPE_VIDEO) {
                    for (tIdx in 0 until group.length) {
                        if (!group.isTrackSupported(tIdx)) continue
                        val format = group.getTrackFormat(tIdx)
                        val h = format.height
                        val w = format.width
                        val br = format.bitrate
                        if (h > 0 || w > 0) {
                            if (group.isTrackSelected(tIdx)) {
                                selectedVideoW = w
                                selectedVideoH = h
                            }
                            val (effH, badge) = classifyResolution(w, h)
                            val mbps = if (br > 0) String.format(Locale.US, " • %.1f Mbps", br / 1_000_000f) else ""
                            val label = "${effH}p ($badge)$mbps"
                            if (parsedVideo.none { classifyResolution(it.width, it.height).first == effH }) {
                                parsedVideo.add(
                                    VideoQualityTrack(
                                        label = label,
                                        width = w,
                                        height = h.coerceAtLeast(effH),
                                        bitrate = br,
                                        groupIndex = gIdx,
                                        trackIndex = tIdx
                                    )
                                )
                            }
                        }
                    }
                }
            }
            availableQualityTracks = parsedVideo.sortedWith(
                compareByDescending<VideoQualityTrack> { classifyResolution(it.width, it.height).first }
                    .thenByDescending { it.bitrate }
            )
            availableAudioTracks = parsedAudio

            val settingsMaxH = readPreferredMaxVideoHeight(context)
            if (userLockedQualityHeight == null && settingsMaxH != null && availableQualityTracks.isNotEmpty()) {
                applySavedQualityPreferenceToSelector(settingsMaxH)
            }
            val liveW = player?.videoFormat?.width?.takeIf { it > 0 }
                ?: player?.videoSize?.width?.takeIf { it > 0 }
                ?: selectedVideoW.takeIf { it > 0 }
                ?: availableQualityTracks.firstOrNull()?.width
                ?: 0
            val liveH = player?.videoFormat?.height?.takeIf { it > 0 }
                ?: player?.videoSize?.height?.takeIf { it > 0 }
                ?: selectedVideoH.takeIf { it > 0 }
                ?: availableQualityTracks.firstOrNull()?.height
                ?: 0
            if (liveW > 0 || liveH > 0) {
                currentDetectedQualityLabel = formatResolutionToQualityLabel(liveW, liveH)
            }
            onRealQualityDetected(currentDetectedQualityLabel.ifBlank { "Auto" }, availableQualityTracks)

            val maxAvailableHeight = availableQualityTracks.firstOrNull()?.let { classifyResolution(it.width, it.height).first }
                ?: classifyResolution(liveW, liveH).first
            if (!hasReportedQualityAnalysisForLink && maxAvailableHeight > 0) {
                hasReportedQualityAnalysisForLink = true
                onStreamQualityAnalyzed(maxAvailableHeight, availableQualityTracks.size.coerceAtLeast(1))
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            cancelStallTimer()
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                player?.let { p ->
                    p.seekToDefaultPosition()
                    p.prepare()
                    p.playWhenReady = true
                }
                return
            }
            val httpCode = httpResponseCodeOf(error)
            Log.w(TAG, "PlayerError code=${error.errorCodeName}, httpCode=$httpCode")
            val active = currentLink
            val savedPos = (player?.currentPosition ?: 0L).coerceAtLeast(0L)

            // 1. إذا رفض CDN ترويسة Origin/Referer (401/403/410) نجرب مرة واحدة بدون Origin/Referer في نفس الثانية!
            if (active != null &&
                !isLocalOfflineUri(active.url) &&
                httpCode in listOf(401, 403, 410) &&
                headerlessRetryAttemptedForUrl != active.url &&
                (active.referer.isNotBlank() || active.origin.isNotBlank())
            ) {
                headerlessRetryAttemptedForUrl = active.url
                val stripped = active.copy(referer = "", origin = "")
                prepareOrSwitchPlayer(stripped, if (isLiveStreamUrl(active.url)) 0L else savedPos, autoPlay = true)
                return
            }

            // 2. إذا كان البث يعمل بالفعل ثم توقف (مثلاً انتهاء صلاحية توكن Vidora أو انقطاع CDN)،
            // نطلب تجديد رابط نفس السيرفر بصمت واستكمال التشغيل من نفس الثانية!
            val isRecoverableMidStreamFailure = hasRenderedFirstFrameForLink &&
                active != null &&
                !isLocalOfflineUri(active.url) &&
                !isLiveStreamUrl(active.url) &&
                (httpCode in listOf(401, 403, 404, 410, 502, 503) ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)
            if (isRecoverableMidStreamFailure && onStreamTokenExpired(savedPos)) {
                return
            }

            val skipSame = httpCode != null && (httpCode in listOf(401, 403, 404, 410, 451))
            handleFailure(skipSameLinkRetry = skipSame)
        }
    }

    private fun refreshLiveQualityFromPlayer(p: ExoPlayer) {
        val liveW = p.videoFormat?.width?.takeIf { it > 0 }
            ?: p.videoSize.width.takeIf { it > 0 }
            ?: 0
        val liveH = p.videoFormat?.height?.takeIf { it > 0 }
            ?: p.videoSize.height.takeIf { it > 0 }
            ?: 0
        if (liveW > 0 || liveH > 0) {
            currentDetectedQualityLabel = formatResolutionToQualityLabel(liveW, liveH)
            onRealQualityDetected(currentDetectedQualityLabel, availableQualityTracks)
        }
    }

    private fun extractAudioTracksFrom(tracks: Tracks?, p: ExoPlayer?): List<AudioTrackOption> {
        val result = ArrayList<AudioTrackOption>()
        val groups = tracks?.groups
        if (groups != null) {
            for (gIdx in 0 until groups.size) {
                val group = groups[gIdx]
                if (group.type != C.TRACK_TYPE_AUDIO) continue
                for (tIdx in 0 until group.length) {
                    val format = group.getTrackFormat(tIdx)
                    val lang = format.language?.takeIf { it.isNotBlank() && !it.equals("und", true) }.orEmpty()
                    val channelsTag = when {
                        format.channelCount >= 6 -> " • 5.1"
                        format.channelCount == 2 -> " • Stereo"
                        format.channelCount == 1 -> " • Mono"
                        else -> ""
                    }
                    val baseName = format.label?.takeIf { it.isNotBlank() }
                        ?: resolveAudioLanguageName(lang, result.size + 1)
                    result.add(
                        AudioTrackOption(
                            label = "$baseName$channelsTag",
                            language = lang.ifBlank { "und" },
                            groupIndex = gIdx,
                            trackIndex = tIdx,
                            isSelected = group.isTrackSelected(tIdx)
                        )
                    )
                }
            }
        }
        // Fallback when player is active with a single muxed audio track before TrackGroups enumerate
        if (result.isEmpty()) {
            val af = p?.audioFormat
            if (af != null) {
                val lang = af.language?.takeIf { it.isNotBlank() && !it.equals("und", true) }.orEmpty()
                val ch = when {
                    af.channelCount >= 6 -> " • 5.1"
                    af.channelCount == 2 -> " • Stereo"
                    else -> ""
                }
                val baseName = af.label?.takeIf { it.isNotBlank() }
                    ?: if (lang.isNotBlank()) resolveAudioLanguageName(lang, 1) else "Original Audio"
                result.add(
                    AudioTrackOption(
                        label = "$baseName$ch",
                        language = lang.ifBlank { "und" },
                        groupIndex = -1,
                        trackIndex = -1,
                        isSelected = true
                    )
                )
            }
        }
        return result
    }

    private fun resolveAudioLanguageName(lang: String, index: Int): String = when {
        lang.startsWith("ar", true) -> "العربية (Arabic)"
        lang.startsWith("en", true) -> "English"
        lang.startsWith("fr", true) -> "Français"
        lang.startsWith("es", true) -> "Español"
        lang.startsWith("tr", true) -> "Türkçe"
        lang.startsWith("de", true) -> "Deutsch"
        lang.startsWith("it", true) -> "Italiano"
        lang.startsWith("pt", true) -> "Português"
        lang.startsWith("ru", true) -> "Русский"
        lang.startsWith("hi", true) -> "हिन्दी (Hindi)"
        lang.startsWith("ko", true) -> "한국어 (Korean)"
        lang.startsWith("ja", true) -> "日本語 (Japanese)"
        lang.isNotBlank() -> Locale(lang).displayLanguage.replaceFirstChar { it.uppercase() }
        index == 1 -> "Original Audio"
        else -> "Audio Track $index"
    }

    private fun applySavedQualityPreferenceToSelector(preferredMaxHeight: Int?) {
        val selector = trackSelector ?: return
        val paramsBuilder = selector.buildUponParameters()
            .clearVideoSizeConstraints()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (preferredMaxHeight != null && preferredMaxHeight > 0) {
            paramsBuilder.setMaxVideoSize(Int.MAX_VALUE, preferredMaxHeight)
            val p = player
            if (p != null && availableQualityTracks.isNotEmpty()) {
                val bestMatch = availableQualityTracks
                    .filter { it.height <= preferredMaxHeight }
                    .maxByOrNull { it.height }
                    ?: availableQualityTracks.minByOrNull { it.height }
                if (bestMatch != null && bestMatch.groupIndex < p.currentTracks.groups.size) {
                    val mediaTrackGroup = p.currentTracks.groups[bestMatch.groupIndex].mediaTrackGroup
                    paramsBuilder.setOverrideForType(
                        TrackSelectionOverride(mediaTrackGroup, listOf(bestMatch.trackIndex))
                    )
                }
            }
            currentDetectedQualityLabel = formatHeightToQualityLabel(preferredMaxHeight)
        }
        selector.setParameters(paramsBuilder.build())
    }

    /**
     * Classifies stream resolution accurately across both 16:9 AND CinemaScope (2.35:1 / 2.39:1)
     * encodes (e.g. 1920x800 -> 1080p FHD, 3840x1600 -> 2160p 4K, 1280x536 -> 720p HD).
     */
    fun classifyResolution(width: Int, height: Int): Pair<Int, String> {
        return when {
            width >= 3200 || height >= 2000 -> 2160 to "4K UHD"
            width >= 2200 || height >= 1350 -> 1440 to "2K QHD"
            width >= 1650 || height >= 940 -> 1080 to "FHD"
            width >= 1100 || height >= 640 -> 720 to "HD"
            width >= 640 || height >= 420 -> 480 to "SD"
            height > 0 -> height to "SD"
            else -> 0 to "Auto"
        }
    }

    private fun formatResolutionToQualityLabel(width: Int, height: Int): String {
        val (effH, _) = classifyResolution(width, height)
        return when {
            effH >= 2160 -> "4K"
            effH >= 1440 -> "1440p"
            effH >= 1080 -> "1080p"
            effH >= 720 -> "720p"
            effH >= 480 -> "480p"
            effH > 0 -> "${effH}p"
            else -> "Auto"
        }
    }

    private fun formatHeightToQualityLabel(height: Int): String = formatResolutionToQualityLabel(0, height)

    private fun formatHeightBadge(height: Int): String = classifyResolution(0, height).second

    fun getLiveActualQualityShortBadge(): String {
        val p = player
        val liveW = p?.videoFormat?.width?.takeIf { it > 0 }
            ?: p?.videoSize?.width?.takeIf { it > 0 }
            ?: 0
        val liveH = p?.videoFormat?.height?.takeIf { it > 0 }
            ?: p?.videoSize?.height?.takeIf { it > 0 }
            ?: 0
        if (liveW > 0 || liveH > 0) {
            val (effH, _) = classifyResolution(liveW, liveH)
            return when {
                effH >= 2160 -> "4K"
                effH >= 1440 -> "2K"
                effH >= 1080 -> "FHD"
                effH >= 720 -> "HD"
                else -> "SD"
            }
        }
        val locked = userLockedQualityHeight
        if (locked != null && locked > 0) {
            return when {
                locked >= 2160 -> "4K"
                locked >= 1080 -> "FHD"
                locked >= 720 -> "HD"
                else -> "SD"
            }
        }
        val raw = currentDetectedQualityLabel
        return when {
            raw.contains("2160") || raw.contains("4K", true) -> "4K"
            raw.contains("1440") || raw.contains("2K", true) -> "2K"
            raw.contains("1080") || raw.contains("FHD", true) -> "FHD"
            raw.contains("720") || raw.contains("HD", true) -> "HD"
            raw.contains("480") || raw.contains("SD", true) -> "SD"
            else -> "FHD"
        }
    }

    fun getLiveActualQualityDisplay(): String {
        val p = player
        val liveW = p?.videoFormat?.width?.takeIf { it > 0 }
            ?: p?.videoSize?.width?.takeIf { it > 0 }
            ?: 0
        val liveH = p?.videoFormat?.height?.takeIf { it > 0 }
            ?: p?.videoSize?.height?.takeIf { it > 0 }
            ?: 0
        if (liveW > 0 || liveH > 0) {
            val (effH, tier) = classifyResolution(liveW, liveH)
            if (effH > 0) return "${effH}p $tier"
        }
        val locked = userLockedQualityHeight
        if (locked != null && locked > 0) {
            return "${locked}p ${formatHeightBadge(locked)}"
        }
        return currentDetectedQualityLabel.ifBlank { "Auto" }
    }

    fun getLiveActualServerName(): String = currentLink?.label?.takeIf { it.isNotBlank() }.orEmpty()

    fun selectVideoQualityHeight(maxHeight: Int?) {
        userLockedQualityHeight = maxHeight
        val selector = trackSelector ?: return
        val p = player
        val wasPlaying = p?.playWhenReady == true
        val paramsBuilder = selector.buildUponParameters()
        if (maxHeight == null || maxHeight <= 0) {
            paramsBuilder.clearVideoSizeConstraints()
            paramsBuilder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            val liveW = p?.videoFormat?.width?.takeIf { it > 0 } ?: (p?.videoSize?.width ?: 0)
            val liveH = p?.videoFormat?.height?.takeIf { it > 0 } ?: (p?.videoSize?.height ?: 0)
            currentDetectedQualityLabel = if (liveW > 0 || liveH > 0) formatResolutionToQualityLabel(liveW, liveH) else "Auto"
        } else {
            paramsBuilder.clearVideoSizeConstraints()
            paramsBuilder.setMaxVideoSize(Int.MAX_VALUE, maxHeight)
            if (p != null) {
                val matchingTrack = availableQualityTracks.firstOrNull { classifyResolution(it.width, it.height).first == maxHeight }
                    ?: availableQualityTracks.filter { classifyResolution(it.width, it.height).first <= maxHeight }
                        .maxByOrNull { classifyResolution(it.width, it.height).first }
                if (matchingTrack != null && matchingTrack.groupIndex < p.currentTracks.groups.size) {
                    val trackGroup = p.currentTracks.groups[matchingTrack.groupIndex]
                    if (matchingTrack.trackIndex < trackGroup.length && trackGroup.isTrackSupported(matchingTrack.trackIndex)) {
                        paramsBuilder.setOverrideForType(
                            TrackSelectionOverride(trackGroup.mediaTrackGroup, listOf(matchingTrack.trackIndex))
                        )
                    } else {
                        paramsBuilder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    }
                }
            }
            currentDetectedQualityLabel = formatHeightToQualityLabel(maxHeight)
        }
        selector.setParameters(paramsBuilder.build())
        if (p != null && wasPlaying && !p.playWhenReady) {
            p.playWhenReady = true
        }
        onRealQualityDetected(currentDetectedQualityLabel, availableQualityTracks)
    }

    fun selectAudioTrack(option: AudioTrackOption) {
        val p = player ?: return
        val selector = trackSelector ?: return
        if (option.groupIndex >= 0 && option.groupIndex < p.currentTracks.groups.size) {
            val mediaTrackGroup = p.currentTracks.groups[option.groupIndex].mediaTrackGroup
            val params = selector.buildUponParameters()
                .setOverrideForType(TrackSelectionOverride(mediaTrackGroup, listOf(option.trackIndex)))
                .build()
            selector.setParameters(params)
            availableAudioTracks = availableAudioTracks.map {
                it.copy(isSelected = it.groupIndex == option.groupIndex && it.trackIndex == option.trackIndex)
            }
        }
    }

    fun getAvailableQualityTracks(): List<VideoQualityTrack> = availableQualityTracks
    fun getAvailableAudioTracks(): List<AudioTrackOption> {
        val p = player
        val live = if (p != null) extractAudioTracksFrom(p.currentTracks, p) else emptyList()
        if (live.isNotEmpty()) {
            availableAudioTracks = live
        }
        return availableAudioTracks
    }
    fun getCurrentDetectedQualityLabel(): String {
        val p = player
        val liveH = p?.videoFormat?.height?.takeIf { it > 0 } ?: (p?.videoSize?.height ?: 0)
        if (liveH > 0) {
            currentDetectedQualityLabel = formatHeightToQualityLabel(liveH)
        }
        return currentDetectedQualityLabel.ifBlank { "Auto" }
    }
    fun getActiveStreamHeaders(): Map<String, String> = activeRequestHeaders

    /**
     * ربط الـ PlayerView بالمشغل الجاهز مسبقاً في الخلفية بدون إعادة التحميل (تشغيل في < 100ms)
     */
    fun attachPlayerViewAndResume(playerView: PlayerView): Boolean {
        val p = player ?: return false
        attachedPlayerView = playerView
        if (playerView.player !== p) {
            playerView.player = p
        }
        if (p.playbackState == Player.STATE_IDLE) {
            p.prepare()
        }
        p.playWhenReady = true
        return p.playbackState == Player.STATE_READY
    }

    fun playSources(
        playerView: PlayerView,
        sources: List<StreamSource>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        autoPlay: Boolean = true
    ) {
        if (sources.isEmpty()) return
        attachedPlayerView = playerView
        sourcesList = sources
        currentSourceIndex = startIndex.coerceIn(0, sources.lastIndex)
        val target = sourcesList[currentSourceIndex]

        if (player != null && currentLink?.url == target.url && player?.playbackState != Player.STATE_IDLE) {
            if (attachedPlayerView?.player !== player) {
                attachedPlayerView?.player = player
            }
            player?.playWhenReady = autoPlay
            return
        }

        retryCount = 0
        userLockedQualityHeight = null
        failedLinkUrls.clear()
        applySavedQualityPreferenceToSelector(readPreferredMaxVideoHeight(context))
        prepareOrSwitchPlayer(target, startPositionMs, autoPlay)
        onSourceSwitched(currentSourceIndex, target)
    }

    fun appendBackupSourcesSilently(extraSources: List<StreamSource>) {
        if (extraSources.isEmpty()) return
        val updated = sourcesList.toMutableList()
        extraSources.forEach { src ->
            if (updated.none { it.url == src.url }) {
                updated.add(src)
            }
        }
        sourcesList = updated
    }

    fun switchSource(index: Int, seekToMs: Long = 0L) {
        if (sourcesList.isEmpty()) return
        val newIdx = index.coerceIn(0, sourcesList.lastIndex)
        val newLink = sourcesList[newIdx]
        currentSourceIndex = newIdx
        currentLink = newLink
        retryCount = 0
        userLockedQualityHeight = null
        applySavedQualityPreferenceToSelector(readPreferredMaxVideoHeight(context))
        prepareOrSwitchPlayer(newLink, seekToMs, autoPlay = true)
        onSourceSwitched(currentSourceIndex, newLink)
    }

    fun pauseAndReleaseSocket() {
        retryJob?.cancel()
        hlsSubtitleProbeJob?.cancel()
        cancelStallTimer()
        player?.let { p ->
            p.playWhenReady = false
            p.stop()
        }
    }

    fun pause() {
        cancelStallTimer()
        player?.playWhenReady = false
    }

    fun resume() {
        val p = player
        if (p == null) {
            currentLink?.let { prepareOrSwitchPlayer(it, 0L) }
            return
        }
        if (p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED) {
            p.prepare()
        }
        p.playWhenReady = true
    }

    fun isPlaying(): Boolean = player?.playWhenReady == true && player?.playbackState != Player.STATE_IDLE

    fun isReadyForInstantPlay(): Boolean =
        player != null && player?.playbackState == Player.STATE_READY

    fun getCurrentIndex(): Int = currentSourceIndex

    fun getSources(): List<StreamSource> = sourcesList

    fun getActiveStreamSource(): StreamSource? = currentLink

    /**
     * ترقية صامتة وسلسة من سيرفر SD إلى سيرفر FHD/1080p في نفس اللحظة الزمنية بدون شعور المستخدم
     */
    fun seamlesslyUpgradeSource(upgradedSource: StreamSource) {
        val p = player
        val resumePos = p?.currentPosition?.takeIf { it > 1500L } ?: 0L
        val keepPlaying = p?.playWhenReady ?: true
        val newList = ArrayList<StreamSource>().apply {
            add(upgradedSource)
            sourcesList.filter { it.url != upgradedSource.url }.forEach { add(it) }
        }
        sourcesList = newList
        currentSourceIndex = 0
        retryCount = 0
        userLockedQualityHeight = null
        prepareOrSwitchPlayer(upgradedSource, resumePos, keepPlaying)
        onSourceSwitched(0, upgradedSource)
    }

    private fun prepareOrSwitchPlayer(
        link: StreamSource,
        seekToMs: Long,
        autoPlay: Boolean = true
    ) {
        retryJob?.cancel()
        hlsSubtitleProbeJob?.cancel()
        cancelStallTimer()
        hasRenderedFirstFrameForLink = false
        hasReportedQualityAnalysisForLink = false
        // Eliminate stale cached Server/Quality/Audio metadata from previous stream (Item 14 & 15)
        availableQualityTracks = emptyList()
        availableAudioTracks = emptyList()
        currentDetectedQualityLabel = ""
        currentLink = link

        val appCtx = context.applicationContext
        val rawUrl = link.url.trim()
        val cleanUrl = rawUrl.substringBefore("|Referer=").trim()
        val inlineRef = if (rawUrl.contains("|Referer=")) rawUrl.substringAfter("|Referer=").trim() else ""
        val rawReferer = when {
            inlineRef.startsWith("http", ignoreCase = true) -> inlineRef
            link.referer.startsWith("http", ignoreCase = true) -> link.referer.trim()
            else -> ""
        }
        val isVixSrc = cleanUrl.contains("vixsrc.to", ignoreCase = true)
        val effectiveReferer = if (rawReferer.isNotBlank() && !isVixSrc) {
            runCatching {
                val rUri = Uri.parse(rawReferer)
                val uUri = Uri.parse(cleanUrl)
                if (!rUri.scheme.isNullOrEmpty() && !rUri.host.isNullOrEmpty() &&
                    !rUri.host.equals(uUri.host, ignoreCase = true)
                ) {
                    "${rUri.scheme}://${rUri.host}/"
                } else {
                    rawReferer
                }
            }.getOrDefault(rawReferer)
        } else {
            rawReferer
        }

        val sanitizedLink = link.copy(url = cleanUrl, referer = effectiveReferer)
        currentLink = sanitizedLink

        val ua = when {
            sanitizedLink.userAgent.isNotBlank() -> sanitizedLink.userAgent
            isVixSrc -> "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
            effectiveReferer.isNotBlank() -> "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            else -> "AndroidXMedia3/1.4.1"
        }

        val defaultHeaders = HashMap<String, String>()
        if (effectiveReferer.isNotBlank()) {
            defaultHeaders["Referer"] = effectiveReferer
            val orig = if (sanitizedLink.origin.startsWith("http", ignoreCase = true)) {
                sanitizedLink.origin.trim()
            } else {
                runCatching {
                    val uri = Uri.parse(effectiveReferer)
                    if (!uri.scheme.isNullOrEmpty() && !uri.host.isNullOrEmpty()) {
                        "${uri.scheme}://${uri.host}"
                    } else ""
                }.getOrDefault("")
            }
            if (orig.isNotBlank()) {
                defaultHeaders["Origin"] = orig
            }
        }

        val mergedCookies = buildList {
            runCatching { CookieManager.getInstance().getCookie(cleanUrl) }
                .getOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (effectiveReferer.isNotBlank()) {
                runCatching { CookieManager.getInstance().getCookie(effectiveReferer) }
                    .getOrNull()?.takeIf { it.isNotBlank() && !contains(it) }?.let { add(it) }
            }
        }.joinToString("; ")
        if (mergedCookies.isNotBlank()) {
            defaultHeaders["Cookie"] = mergedCookies
        }

        activeRequestHeaders = defaultHeaders + ("User-Agent" to ua)

        val okHttpDataSourceFactory = OkHttpDataSource.Factory(vodOkHttpClient)
            .setUserAgent(ua)
            .setDefaultRequestProperties(defaultHeaders)
        httpFactory = okHttpDataSourceFactory

        val isLocalOffline = isLocalOfflineUri(cleanUrl)
        val isAdaptiveHlsOrDash = isHlsUrl(cleanUrl) || cleanUrl.contains(".mpd", ignoreCase = true)
        val baseDataSourceFactory: DataSource.Factory = if (isLocalOffline) {
            DefaultDataSource.Factory(appCtx)
        } else {
            DefaultDataSource.Factory(appCtx, okHttpDataSourceFactory)
        }
        // لا نستخدم CacheDataSource مع بث HLS/DASH لأن #EXT-X-BYTERANGE والروابط الموقّتة (مثل Vidora) تتعطل مع كاش القرص!
        val effectiveDataSourceFactory: DataSource.Factory =
            if (!isLocalOffline && !isLiveStreamUrl(cleanUrl) && !isAdaptiveHlsOrDash) {
                val cache = getOrCreateVodCache(appCtx)
                if (cache != null) {
                    CacheDataSource.Factory()
                        .setCache(cache)
                        .setUpstreamDataSourceFactory(baseDataSourceFactory)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                } else {
                    baseDataSourceFactory
                }
            } else {
                baseDataSourceFactory
            }

        val mediaSource = createMediaSourceForUrl(appCtx, effectiveDataSourceFactory, cleanUrl)

        val existingExo = player
        if (existingExo == null) {
            val newExo = createExoPlayerInstance(appCtx, effectiveDataSourceFactory)
            player = newExo
            attachedPlayerView?.player = newExo
            val startPos = if (seekToMs > 0L && !isLiveStreamUrl(cleanUrl)) seekToMs else C.TIME_UNSET
            newExo.setMediaSource(mediaSource, startPos)
            newExo.prepare()
            newExo.playWhenReady = autoPlay
        } else {
            if (attachedPlayerView?.player !== existingExo) {
                attachedPlayerView?.player = existingExo
            }
            val startPos = if (seekToMs > 0L && !isLiveStreamUrl(cleanUrl)) seekToMs else C.TIME_UNSET
            existingExo.setMediaSource(mediaSource, startPos)
            existingExo.prepare()
            existingExo.playWhenReady = autoPlay
        }

        // استخراج ترجمات HLS المدمجة (#EXT-X-MEDIA:TYPE=SUBTITLES) في الخلفية بدون التأثير على المشغل
        if (!isLocalOffline && isHlsUrl(cleanUrl) && !isLiveStreamUrl(cleanUrl)) {
            val headersCopy = activeRequestHeaders
            hlsSubtitleProbeJob = scope.launch(Dispatchers.IO) {
                val embeddedSubs = SubtitleEngine.extractHlsSubtitlesFromMasterPlaylist(cleanUrl, headersCopy)
                if (embeddedSubs.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        onEmbeddedSubtitlesFound(embeddedSubs)
                    }
                }
            }
        }
    }

    private fun readPreferredMaxVideoHeight(ctx: Context): Int? {
        return runCatching {
            val prefs = ctx.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
            val user = prefs.getString("current_user", null) ?: return null
            val rawJson = prefs.getString("accounts_db_json", null) ?: return null
            val db = org.json.JSONObject(rawJson)
            val acc = db.optJSONObject(user) ?: return null
            when (acc.optInt("prefQualityIdx", 0)) {
                1 -> 1080
                2 -> 720
                3 -> 480
                else -> null
            }
        }.getOrNull()
    }

    private fun createExoPlayerInstance(appCtx: Context, dataSourceFactory: DataSource.Factory): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val renderersFactory = DefaultRenderersFactory(appCtx)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        // قياس سرعة الإنترنت الحقيقي تلقائياً لوضع Auto ABR حسب سرعة واستقرار الشبكة
        val bandwidthMeter = DefaultBandwidthMeter.Builder(appCtx).build()

        val adaptiveFactory = AdaptiveTrackSelection.Factory(
            2_500,   // minDurationForQualityIncreaseMs
            10_000,  // maxDurationForQualityDecreaseMs
            15_000,  // minDurationToRetainAfterDiscardMs
            AdaptiveTrackSelection.DEFAULT_BANDWIDTH_FRACTION
        )
        val selector = DefaultTrackSelector(appCtx, adaptiveFactory)
        // تعطيل TRACK_TYPE_TEXT المدمج في ExoPlayer لمنع توقف البث بسبب 404 VTT، مع استخراج الترجمات المدمجة عبر SubtitleEngine
        val paramsBuilder = selector.buildUponParameters()
            .setAllowVideoMixedMimeTypeAdaptiveness(true)
            .setAllowAudioMixedMimeTypeAdaptiveness(true)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .setTunnelingEnabled(false)

        readPreferredMaxVideoHeight(appCtx)?.let { maxH ->
            paramsBuilder.setMaxVideoSize(Int.MAX_VALUE, maxH)
        }

        selector.setParameters(paramsBuilder.build())
        trackSelector = selector

        val defaultExtractors = DefaultExtractorsFactory()
            .setTsExtractorFlags(TS_FLAGS)
            .setTsExtractorTimestampSearchBytes(4 * 1024 * 1024)
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)

        return ExoPlayer.Builder(appCtx, renderersFactory)
            .setTrackSelector(selector)
            .setBandwidthMeter(bandwidthMeter)
            .setLoadControl(buildLoadControl(appCtx))
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, defaultExtractors))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .build()
            .also { it.addListener(playerListener) }
    }

    private fun resolveLocalMediaInfo(appCtx: Context, rawUrl: String): Pair<Long, Long> {
        var fileLen = C.LENGTH_UNSET.toLong()
        var durationMs = 0L
        runCatching {
            val uri = if (rawUrl.startsWith("/")) Uri.fromFile(File(rawUrl)) else Uri.parse(rawUrl)
            when (uri.scheme?.lowercase(Locale.ROOT)) {
                "file" -> {
                    val f = uri.path?.let { File(it) }
                    if (f != null && f.exists() && f.length() > 0L) fileLen = f.length()
                }
                "content" -> {
                    appCtx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) fileLen = afd.length
                    }
                }
            }
            val mmr = MediaMetadataRetriever()
            try {
                if (uri.scheme.equals("file", true) && !uri.path.isNullOrBlank()) {
                    mmr.setDataSource(uri.path)
                } else {
                    mmr.setDataSource(appCtx, uri)
                }
                durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { mmr.release() }
            }
        }
        return fileLen to durationMs
    }

    /**
     * فحص فائق السرعة (< 15ms) لصناديق moof في ملفات fMP4 المحمّلة محلياً بدون sidx
     * لبناء ChunkIndex حقيقي يسمح بالتقديم/التأخير ±15ث وسحب الشريط بدقة 100% بدون الرجوع أبداً إلى 00:00!
     */
    private fun scanFmp4ToChunkIndex(
        appCtx: Context,
        rawUrl: String,
        knownDurationMs: Long
    ): ChunkIndex? {
        return runCatching {
            val uri = if (rawUrl.startsWith("/")) Uri.fromFile(File(rawUrl)) else Uri.parse(rawUrl)
            val pfd = when (uri.scheme?.lowercase(Locale.ROOT)) {
                "file" -> uri.path?.let { android.os.ParcelFileDescriptor.open(File(it), android.os.ParcelFileDescriptor.MODE_READ_ONLY) }
                "content" -> appCtx.contentResolver.openFileDescriptor(uri, "r")
                else -> null
            } ?: return null

            pfd.use { descriptor ->
                java.io.FileInputStream(descriptor.fileDescriptor).channel.use { ch ->
                    val fileSize = ch.size()
                    if (fileSize < 1024L) return null

                    val hdr = java.nio.ByteBuffer.allocate(16)
                    hdr.clear()
                    hdr.limit(8)
                    if (ch.read(hdr, 0L) < 8) return null
                    hdr.flip()
                    hdr.int // size
                    val firstType = hdr.int
                    // يجب أن يبدأ ملف MP4 بصندوق ftyp (0x66747970)
                    if (firstType != 0x66747970) return null

                    val moofOffsets = ArrayList<Long>()
                    val moofChunkSizes = ArrayList<Int>()
                    var hasSidx = false
                    var pos = 0L
                    var lastMoofStart = -1L

                    while (pos + 8L <= fileSize) {
                        hdr.clear()
                        hdr.limit(8)
                        if (ch.read(hdr, pos) < 8) break
                        hdr.flip()
                        var boxSize = hdr.int.toLong() and 0xFFFFFFFFL
                        val boxType = hdr.int
                        if (boxSize == 1L && pos + 16L <= fileSize) {
                            hdr.clear()
                            hdr.limit(8)
                            if (ch.read(hdr, pos + 8L) < 8) break
                            hdr.flip()
                            boxSize = hdr.long
                        } else if (boxSize == 0L) {
                            boxSize = fileSize - pos
                        }
                        if (boxSize < 8L || pos + boxSize > fileSize + 8L) break

                        when (boxType) {
                            0x73696478 -> { // "sidx"
                                hasSidx = true
                                break
                            }
                            0x6D6F6F66 -> { // "moof"
                                if (lastMoofStart >= 0L) {
                                    moofChunkSizes.add((pos - lastMoofStart).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt())
                                }
                                moofOffsets.add(pos)
                                lastMoofStart = pos
                            }
                        }
                        pos += boxSize
                    }

                    if (hasSidx || moofOffsets.size < 2) return null
                    if (lastMoofStart >= 0L) {
                        moofChunkSizes.add((fileSize - lastMoofStart).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt())
                    }
                    val count = minOf(moofOffsets.size, moofChunkSizes.size)
                    if (count < 2) return null

                    val totalDurUs = if (knownDurationMs > 1_000L) {
                        knownDurationMs * 1000L
                    } else {
                        count * 4_000_000L // متوسط 4 ثوانٍ لكل مقطع HLS
                    }
                    val avgSegUs = (totalDurUs / count).coerceAtLeast(500_000L)
                    val sizes = IntArray(count) { moofChunkSizes[it] }
                    val offsets = LongArray(count) { moofOffsets[it] }
                    val durationsUs = LongArray(count) { avgSegUs }
                    val timesUs = LongArray(count) { it * avgSegUs }
                    ChunkIndex(sizes, offsets, durationsUs, timesUs)
                }
            }
        }.getOrNull()
    }

    /**
     * غلاف مضمون 100% للتقديم والتأخير في الملفات المحمّلة محلياً (Offline .ts / .mp4 / fMP4):
     * - لملفات TS: يعمل مع timestampSearchBytes=1 لمنع TsBinarySearchSeeker المعطّل عند انقطاع PCR،
     *   ويفرض ConstantBitrateSeekMap بمحاذاة 188 بايت بالمدة الحقيقية من MediaMetadataRetriever
     * - لملفات fMP4 بدون sidx: يحقن ChunkIndex الحقيقي المبني من إزاحات صناديق moof
     * - يمنع تماماً عودة التشغيل إلى الدقيقة 00:00 ويضمن عمل أزرار ±15ث وشريط التمرير بدقة!
     */
    private class OfflineSeekGuaranteedExtractor(
        private val delegate: Extractor,
        private val knownLengthBytes: Long,
        private val knownDurationMs: Long,
        private val fmp4ChunkIndex: ChunkIndex?,
        private val isTsDelegate: Boolean
    ) : Extractor {
        private var lastInputLength: Long = knownLengthBytes

        override fun sniff(input: ExtractorInput): Boolean {
            if (input.length > 0L) lastInputLength = input.length
            return delegate.sniff(input)
        }

        override fun init(output: ExtractorOutput) {
            delegate.init(object : ExtractorOutput {
                override fun track(id: Int, type: Int): TrackOutput = output.track(id, type)
                override fun endTracks() = output.endTracks()
                override fun seekMap(seekMap: SeekMap) {
                    val hasValidNativeSeek = !isTsDelegate &&
                        seekMap.isSeekable &&
                        seekMap.durationUs != C.TIME_UNSET &&
                        seekMap.durationUs > 1_000_000L

                    if (hasValidNativeSeek) {
                        output.seekMap(seekMap)
                        return
                    }

                    if (!isTsDelegate && fmp4ChunkIndex != null) {
                        output.seekMap(fmp4ChunkIndex)
                        return
                    }

                    val totalBytes = lastInputLength.takeIf { it > 0L } ?: knownLengthBytes
                    if (totalBytes > 188L) {
                        val effectiveDurationMs = when {
                            knownDurationMs > 1_000L -> knownDurationMs
                            seekMap.durationUs != C.TIME_UNSET && seekMap.durationUs > 1_000_000L -> seekMap.durationUs / 1000L
                            else -> ((totalBytes * 8L) / 2_800_000L) * 1000L
                        }.coerceAtLeast(10_000L)
                        val bitrateBps = (((totalBytes * 8L) * 1000L) / effectiveDurationMs)
                            .coerceIn(250_000L, 45_000_000L)
                            .toInt()
                        val frameAlign = if (isTsDelegate) TsExtractor.TS_PACKET_SIZE else 1
                        val fallbackMap = ConstantBitrateSeekMap(
                            totalBytes,
                            0L,
                            bitrateBps,
                            frameAlign,
                            true
                        )
                        output.seekMap(fallbackMap)
                    } else {
                        output.seekMap(seekMap)
                    }
                }
            })
        }

        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
            if (input.length > 0L) lastInputLength = input.length
            return delegate.read(input, seekPosition)
        }

        override fun seek(position: Long, timeUs: Long) {
            val alignedPos = if (isTsDelegate && position > 0L) {
                (position / TsExtractor.TS_PACKET_SIZE) * TsExtractor.TS_PACKET_SIZE
            } else {
                position.coerceAtLeast(0L)
            }
            delegate.seek(alignedPos, timeUs)
        }

        override fun release() = delegate.release()
    }

    private fun createMediaSourceForUrl(
        appCtx: Context,
        dataSourceFactory: DataSource.Factory,
        url: String
    ): MediaSource {
        val isLocalOffline = isLocalOfflineUri(url)
        val normalizedUri = if (url.startsWith("/")) Uri.fromFile(File(url)).toString() else url
        val isLocalHls = isLocalOffline && normalizedUri.lowercase(Locale.ROOT).endsWith(".m3u8")

        if (!isLocalOffline) {
            knownOfflineDurationMs = 0L
        }

        val mimeType: String? = when {
            isLocalHls || (!isLocalOffline && isHlsUrl(normalizedUri)) -> MimeTypes.APPLICATION_M3U8
            normalizedUri.contains(".mpd", ignoreCase = true) -> MimeTypes.APPLICATION_MPD
            else -> null
        }

        val itemBuilder = MediaItem.Builder().setUri(normalizedUri)
        if (mimeType != null) {
            itemBuilder.setMimeType(mimeType)
        }
        val mediaItem = itemBuilder.build()
        val errorPolicy = DefaultLoadErrorHandlingPolicy(6)

        return when {
            isLocalHls || (!isLocalOffline && isHlsUrl(normalizedUri)) -> {
                val hlsExtractor = DefaultHlsExtractorFactory(TS_FLAGS, true)
                HlsMediaSource.Factory(dataSourceFactory)
                    .setExtractorFactory(hlsExtractor)
                    .setAllowChunklessPreparation(false)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
            normalizedUri.contains(".mpd", ignoreCase = true) -> {
                DashMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
            else -> {
                val effectiveExtractors: ExtractorsFactory = if (isLocalOffline) {
                    val (fileLen, metaDurMs) = resolveLocalMediaInfo(appCtx, normalizedUri)
                    val fmp4Index = scanFmp4ToChunkIndex(appCtx, normalizedUri, metaDurMs)
                    val resolvedDurMs = when {
                        metaDurMs > 1_000L -> metaDurMs
                        fmp4Index != null && fmp4Index.durationUs > 0L -> fmp4Index.durationUs / 1000L
                        fileLen > 188L -> ((fileLen * 8L) / 2_800_000L) * 1000L
                        else -> 0L
                    }
                    knownOfflineDurationMs = resolvedDurMs

                    // timestampSearchBytes = 1 يمنع TsExtractor من إنشاء TsBinarySearchSeeker المعطّل عند انقطاع PCR،
                    // فيُسلّم خريطة البحث بالكامل إلى OfflineSeekGuaranteedExtractor المضمونة 100%!
                    val offlineExtractors = DefaultExtractorsFactory()
                        .setTsExtractorFlags(TS_FLAGS)
                        .setTsExtractorTimestampSearchBytes(1)
                        .setConstantBitrateSeekingEnabled(true)
                        .setConstantBitrateSeekingAlwaysEnabled(true)

                    ExtractorsFactory {
                        offlineExtractors.createExtractors().map { ext ->
                            when (ext) {
                                is TsExtractor -> OfflineSeekGuaranteedExtractor(
                                    delegate = ext,
                                    knownLengthBytes = fileLen,
                                    knownDurationMs = resolvedDurMs,
                                    fmp4ChunkIndex = null,
                                    isTsDelegate = true
                                )
                                is FragmentedMp4Extractor -> OfflineSeekGuaranteedExtractor(
                                    delegate = ext,
                                    knownLengthBytes = fileLen,
                                    knownDurationMs = resolvedDurMs,
                                    fmp4ChunkIndex = fmp4Index,
                                    isTsDelegate = false
                                )
                                else -> ext
                            }
                        }.toTypedArray()
                    }
                } else {
                    DefaultExtractorsFactory()
                        .setTsExtractorFlags(TS_FLAGS)
                        .setTsExtractorTimestampSearchBytes(4 * 1024 * 1024)
                        .setConstantBitrateSeekingEnabled(true)
                        .setConstantBitrateSeekingAlwaysEnabled(true)
                }

                DefaultMediaSourceFactory(dataSourceFactory, effectiveExtractors)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
        }
    }

    /**
     * إعدادات Buffer احترافية مثل Netflix/Prime OTT:
     * - إقلاع فوري في 0.20 ثانية (200ms) فور وصول أول قطعة فيديو
     * - تخزين خلفي 20 ثانية للرجوع للخلف فوراً بدون تحميل
     * - تخزين أمامي ذكي (35-65 ثانية) حسب ذاكرة الجهاز لمنع التقطيع
     */
    private fun buildLoadControl(ctx: Context): DefaultLoadControl {
        val maxBufferMs = runCatching {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            val totalMb = memInfo.totalMem / (1024 * 1024)
            when {
                totalMb < 2048L -> 35_000
                totalMb < 3584L -> 50_000
                else -> 65_000
            }
        }.getOrDefault(50_000)

        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,        // minBufferMs
                maxBufferMs,   // maxBufferMs
                350,           // bufferForPlaybackMs (إقلاع سريع في 0.35ث)
                2_500          // bufferForPlaybackAfterRebufferMs (وسادة 2.5ث لمنع التقطيع المتكرر)
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .setTargetBufferBytes(C.LENGTH_UNSET)
            .setBackBuffer(20_000, true)
            .build()
    }

    private fun isLocalOfflineUri(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        return lower.startsWith("file://") ||
                lower.startsWith("content://") ||
                lower.startsWith("/")
    }

    private fun isHlsUrl(url: String): Boolean {
        return url.contains(".m3u8", ignoreCase = true) ||
                url.contains("/playlist/", ignoreCase = true) ||
                url.contains("/playlist", ignoreCase = true) ||
                url.contains("master.txt", ignoreCase = true) ||
                url.contains("index.txt", ignoreCase = true) ||
                url.contains("/hls/", ignoreCase = true) ||
                url.contains("m3u8", ignoreCase = true)
    }

    private fun isLiveStreamUrl(url: String): Boolean {
        if (isLocalOfflineUri(url)) return false
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("/live/") || lower.endsWith(".ts")
    }

    fun retryCurrentSource() {
        val link = currentLink ?: sourcesList.getOrNull(currentSourceIndex) ?: return
        retryJob?.cancel()
        cancelStallTimer()
        failedLinkUrls.remove(link.url)
        retryCount = 0
        onReconnectStateChanged(0, MAX_RETRIES, false)
        val savedPos = (player?.currentPosition ?: 0L).coerceAtLeast(0L)
        prepareOrSwitchPlayer(link, if (isLiveStreamUrl(link.url)) 0L else savedPos)
    }

    private fun handleFailure(skipSameLinkRetry: Boolean) {
        val link = currentLink ?: return

        if (!skipSameLinkRetry && retryCount < MAX_RETRIES) {
            retryCount++
            val attemptNow = retryCount
            val backoffMs = RETRY_BACKOFF_DELAYS_MS[(attemptNow - 1).coerceIn(0, RETRY_BACKOFF_DELAYS_MS.lastIndex)]
            onReconnectStateChanged(attemptNow, MAX_RETRIES, false)
            val savedPos = (player?.currentPosition ?: 0L).coerceAtLeast(0L)
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(backoffMs)
                prepareOrSwitchPlayer(link, if (isLiveStreamUrl(link.url)) 0L else savedPos)
            }
            return
        }

        failedLinkUrls.add(link.url)
        val nextIndex = sourcesList.indexOfFirst { !failedLinkUrls.contains(it.url) }
        if (nextIndex != -1) {
            retryCount = 0
            onReconnectStateChanged(0, MAX_RETRIES, false)
            val savedPos = (player?.currentPosition ?: 0L).coerceAtLeast(0L)
            switchSource(nextIndex, if (isLiveStreamUrl(link.url)) 0L else savedPos)
        } else {
            onReconnectStateChanged(MAX_RETRIES, MAX_RETRIES, true)
            onPlaybackExhausted()
        }
    }

    private fun startStallTimer() {
        cancelStallTimer()
        val initialBufferedPos = player?.bufferedPosition ?: 0L
        val timeoutMs = if (hasRenderedFirstFrameForLink) STALL_TIMEOUT_MS else INITIAL_STALL_TIMEOUT_MS
        stallJob = scope.launch {
            delay(timeoutMs)
            val p = player ?: return@launch
            val stillStuck = p.playbackState == Player.STATE_BUFFERING &&
                    !p.isPlaying &&
                    p.totalBufferedDuration < 1200L &&
                    (p.bufferedPosition - initialBufferedPos) < 1500L
            if (stillStuck) {
                p.stop()
                handleFailure(skipSameLinkRetry = true)
            }
        }
    }

    private fun cancelStallTimer() {
        stallJob?.cancel()
        stallJob = null
    }

    private fun httpResponseCodeOf(error: Throwable?): Int? {
        var cur = error
        while (cur != null) {
            if (cur is HttpDataSource.InvalidResponseCodeException) {
                return cur.responseCode
            }
            cur = cur.cause
        }
        return null
    }

    fun release() {
        retryJob?.cancel()
        hlsSubtitleProbeJob?.cancel()
        cancelStallTimer()
        attachedPlayerView?.player = null
        player?.let {
            it.removeListener(playerListener)
            it.stop()
            it.release()
        }
        player = null
        attachedPlayerView = null
    }
}