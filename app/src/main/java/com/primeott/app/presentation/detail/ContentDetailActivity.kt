package com.primeott.app.presentation.detail

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.transition.ChangeBounds
import android.transition.Fade
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.data.repository.PrimeVodExtractor
import com.primeott.app.data.repository.SeriesEpisode
import com.primeott.app.domain.model.CastMember
import com.primeott.app.domain.model.MovieFullDetails
import com.primeott.app.domain.model.StreamSource
import com.primeott.app.domain.model.SubtitleTrack
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.player.PrimePlayerEngine
import com.primeott.app.presentation.sections.VodGridAdapter
import com.primeott.app.presentation.watch.WatchRoomActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@OptIn(UnstableApi::class)
class ContentDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_VOD = "extra_vod_item"
        private const val SNIFFER_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        private const val TMDB_API_KEY = com.primeott.app.core.AppConfig.TMDB_API_KEY_ALT

        private val FLIX_INITIAL_LEFT_COLOR = "#233242".toColorInt()
        private val FLIX_INITIAL_RIGHT_COLOR = "#000000".toColorInt()

        private val detailsCache = ConcurrentHashMap<String, MovieFullDetails>()
        private val paletteCache = ConcurrentHashMap<String, Pair<Int, Int>>()
        private val distinctCoverCache = ConcurrentHashMap<String, String>()
        private val actorCreditsCache = ConcurrentHashMap<String, List<VodItem>>()
        private val resolvedStreamCache = ConcurrentHashMap<String, Pair<Int, StreamSource>>()

        private val AD_BLOCK_KEYWORDS = listOf(
            "doubleclick", "googlesyndication", "popads", "popcash", "adsterra",
            "propellerads", "exoclick", "juicyads", "clickadu", "adnxs", "taboola",
            "outbrain", "histats", "yandex.ru/metrika", "google-analytics", "sbx.pages.dev"
        )
    }

    private sealed class NavHistoryEntry {
        data class MovieState(
            val vod: VodItem,
            val scrollY: Int
        ) : NavHistoryEntry()

        data class ActorState(
            val actor: CastMember,
            val credits: List<VodItem>,
            val filterMode: String,
            val sortByYearDesc: Boolean,
            val firstVisibleGridPos: Int
        ) : NavHistoryEntry()
    }

    private val navigationBackStack = ArrayDeque<NavHistoryEntry>()

    private lateinit var playerEngine: PrimePlayerEngine
    private lateinit var moviePlayerController: MovieInlinePlayerController

    private var currentVod: VodItem? = null
    private var fullDetails: MovieFullDetails? = null

    private val resolvedDirectStreams = mutableListOf<StreamSource>()
    private var providerTargets: List<StreamSource> = emptyList()
    private var smartRankedIndices: List<Int> = emptyList()
    private var currentRankPointer: Int = 0
    private var currentProviderIndex: Int = 0
    private var triedServersCount: Int = 0
    private val triedProviderIndices = LinkedHashSet<Int>()
    @Volatile
    private var extractionSessionToken: Long = 0L
    @Volatile
    private var backupPrewarmOnly: Boolean = false
    @Volatile
    private var hasLockedPrimaryStream: Boolean = false
    @Volatile
    private var isSilentHdUpgradeInProgress: Boolean = false
    @Volatile
    private var isBackgroundMultiScanActive: Boolean = false
    @Volatile
    private var needsHdUpgradeAfterSd: Boolean = false
    private var silentHdUpgradeAttemptedCount: Int = 0
    private val attemptedUpgradeProviderIndices = HashSet<Int>()
    private val discoveredVerifiedDirectByIdx = LinkedHashMap<Int, StreamSource>()
    private val originalProviderEmbeds = LinkedHashMap<Int, StreamSource>()
    private val unavailableProviderIndices = LinkedHashSet<Int>()
    @Volatile
    private var backgroundScanCompleted: Boolean = false
    private val shortClipRejectedUrls = HashSet<String>()
    private var tokenRefreshAttemptsForCurrentProvider: Int = 0
    private var isPlayerModeActive: Boolean = false
    private var isSnifferInitialized: Boolean = false

    private var selectedSeason: Int = 1
    private var selectedEpisode: Int = 1
    private var currentSeasonEpisodes: List<SeriesEpisode> = emptyList()

    private var isOverviewExpanded: Boolean = false
    private var fullOverviewRawText: String = ""

    private var snifferTimeoutJob: Job? = null
    private var snifferGraceLaunchJob: Job? = null
    private var playbackStallWatchdogJob: Job? = null
    private var silentHdUpgradeTimeoutJob: Job? = null
    private var subtitlePrefetchJob: Job? = null
    private var detailsFetchJob: Job? = null
    private var streamFetchJob: Job? = null
    private var coverResolveJob: Job? = null

    private var currentLeftBrightColor: Int = FLIX_INITIAL_LEFT_COLOR
    private var currentRightDarkColor: Int = FLIX_INITIAL_RIGHT_COLOR
    private var colorExtractionAnimator: ValueAnimator? = null
    private lateinit var fullScreenAmbientDrawable: FlixVisionFullScreenAmbientDrawable

    private lateinit var fontProductBold: Typeface
    private lateinit var fontProductRegular: Typeface

    private lateinit var rootFrameWrapper: FrameLayout
    private lateinit var heroBackdropFixedContainer: FrameLayout
    private lateinit var ivHeroBackdrop: ImageView
    private lateinit var vFullDynamicAmbientBg: View

    private lateinit var rootVerticalLayout: LinearLayout
    private lateinit var heroTopActionsRow: FrameLayout
    private lateinit var btnTopBackHero: ImageView
    private lateinit var btnFavBox: ImageView
    private lateinit var headlessSnifferWebView: WebView
    private var parallelBackupSnifferWebView: WebView? = null
    private var parallelSnifferProviderIndex: Int = -1

    private lateinit var detailsScrollView: ScrollView
    private lateinit var detailsMasterColumn: LinearLayout
    private lateinit var vHeroTopSpacer: View
    private lateinit var contentSheetColumn: LinearLayout

    private lateinit var newBadgeRow: LinearLayout
    private lateinit var tvNewContentBadge: TextView
    private lateinit var watchedStatusPill: LinearLayout
    private lateinit var tvWatchedStatusLabel: TextView
    private lateinit var ivMovieTitleLogo: ImageView
    private lateinit var tvMovieTitle: TextView
    private lateinit var tvMovieOriginalSubtitle: TextView
    private lateinit var tvMovieGenresLine: TextView
    private lateinit var metaPillsRow: LinearLayout
    private lateinit var watchProgressContainer: LinearLayout
    private lateinit var pbDetailWatchProgress: ProgressBar
    private lateinit var tvDetailRemainingTime: TextView
    private lateinit var primaryActionsRow: LinearLayout
    private lateinit var upcomingReleaseBannerContainer: LinearLayout
    private var isCurrentVodUpcoming: Boolean = false
    private var titleLogoJob: Job? = null
    private var totalSeriesSeasonsCount: Int = 1
    private data class UpcomingReleaseInfo(
        val isUpcoming: Boolean,
        val formattedDate: String,
        val daysRemaining: Long,
        val statusLabel: String
    )
    private lateinit var btnPlayNowMain: LinearLayout
    private lateinit var tvPlayNowBtnLabel: TextView
    private lateinit var btnWatchPartyBox: LinearLayout
    private lateinit var btnTrailerBox: LinearLayout
    private lateinit var btnDownloadBox: LinearLayout
    private lateinit var ivDownloadIcon: ImageView
    private lateinit var tvDownloadExpandedLabel: TextView
    private lateinit var tvDownloadProgressPct: TextView
    private lateinit var btnMarkWatchedBox: FrameLayout
    private lateinit var ivMarkWatchedIcon: ImageView
    private lateinit var btnAiDetailSummary: LinearLayout
    private lateinit var tvAiPeekLabel: TextView
    private var aiPeekAnimator: ValueAnimator? = null
    private var aiPeekExpandRunnable: Runnable? = null
    private var aiPeekCollapseRunnable: Runnable? = null

    private lateinit var seriesContainer: LinearLayout
    private lateinit var btnSeasonDropdown: LinearLayout
    private lateinit var tvSelectedSeasonLabel: TextView
    private lateinit var tvSeasonEpisodeCount: TextView
    private lateinit var seasonTabsScroll: android.widget.HorizontalScrollView
    private lateinit var seasonTabsRow: LinearLayout
    private lateinit var rvEpisodes: RecyclerView

    private lateinit var tvOverviewText: TextView
    private lateinit var crewMetadataContainer: LinearLayout
    private lateinit var rowDirector: LinearLayout
    private lateinit var tvDirectorValue: TextView
    private lateinit var rowWriters: LinearLayout
    private lateinit var tvWritersValue: TextView

    private lateinit var tvCastHeader: TextView
    private lateinit var rvCast: RecyclerView
    private lateinit var tvRecommendedHeader: TextView
    private lateinit var rvRecommended: RecyclerView
    private lateinit var tvMoreLikeHeader: TextView
    private lateinit var rvMoreLike: RecyclerView

    private lateinit var actorPageOverlay: LinearLayout
    private lateinit var ivActorPageAvatar: ImageView
    private lateinit var tvActorPageName: TextView
    private lateinit var btnActorFavorite: LinearLayout
    private lateinit var ivActorFavoriteHeart: ImageView
    private lateinit var tvActorFavoriteLabel: TextView
    private lateinit var actorStatsScroll: android.widget.HorizontalScrollView
    private lateinit var llActorStatsRow: LinearLayout
    private lateinit var tvActorBio: TextView
    private lateinit var actorTabsCapsule: LinearLayout
    private var actorBioExpanded: Boolean = false
    private lateinit var tvActorMoviesTab: TextView
    private lateinit var tvActorSeriesTab: TextView
    private lateinit var btnActorSort: ImageView
    private lateinit var actorPageSpinner: ProgressBar
    private lateinit var rvActorCreditsGrid: RecyclerView
    private var currentActiveActor: CastMember? = null
    private var currentActorCreditsList: List<VodItem> = emptyList()
    private var currentActorFilterMode: String = "ALL"
    private var currentActorSortByYearDesc: Boolean = true

    private var pendingResumePositionMs: Long = 0L

    private val localSubtitleLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            moviePlayerController.loadExternalSubtitleFromUri(uri)
        }
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.primeott.app.presentation.common.LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        fontProductBold = runCatching {
            ResourcesCompat.getFont(this, R.font.product_sans_bold)
        }.getOrNull() ?: Typeface.create("sans-serif", Typeface.BOLD)

        fontProductRegular = runCatching {
            ResourcesCompat.getFont(this, R.font.product_sans_egular)
        }.getOrNull() ?: Typeface.create("sans-serif", Typeface.NORMAL)

        val item = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_VOD, VodItem::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_VOD)
        }) ?: run {
            val fallbackId = intent.getStringExtra("VOD_ID")?.trim().orEmpty()
            val fallbackTitle = intent.getStringExtra("VOD_TITLE")?.trim().orEmpty()
            if (fallbackId.isNotEmpty() || fallbackTitle.isNotEmpty()) {
                val isSeriesFallback = intent.getBooleanExtra("VOD_IS_SERIES", false)
                val posterFallback = intent.getStringExtra("VOD_POSTER")?.trim().orEmpty()
                VodItem(
                    id = fallbackId,
                    title = fallbackTitle.ifEmpty { fallbackId },
                    category = if (isSeriesFallback) "Series" else "Movies",
                    rating = "7.5",
                    year = "",
                    posterUrl = posterFallback,
                    streamUrls = emptyList(),
                    isSeries = isSeriesFallback,
                    description = "",
                    backdropUrl = posterFallback
                )
            } else {
                finish()
                return
            }
        }
        currentVod = item

        setContentView(R.layout.activity_content_detail)

        val detailHost = findViewById<ViewGroup>(android.R.id.content)
        if (detailHost != null) {
            detailMaintenanceOverlay = com.primeott.app.presentation.common.SectionMaintenanceOverlay(
                context = this,
                sectionKey = if (item.isSeries) SessionManager.SECTION_SERIES else SessionManager.SECTION_MOVIES,
                bottomClearanceDp = 24,
                showBackButton = true,
                onBackClicked = { finish() },
                onStateChanged = { locked ->
                    if (locked && ::playerEngine.isInitialized) {
                        playerEngine.pauseAndReleaseSocket()
                    }
                }
            ).also { it.attachTo(detailHost) }
        }

        moviePlayerController = MovieInlinePlayerController(
            activity = this,
            scope = lifecycleScope,
            fontBold = fontProductBold,
            fontRegular = fontProductRegular,
            onMinimizeToCover = { switchToPosterShowcaseMode(saveCurrentPlayerPos = true, animateTransition = true) },
            onFullscreenChanged = { enterFull ->
                if (enterFull) {
                    heroBackdropFixedContainer.visibility = View.GONE
                    heroTopActionsRow.visibility = View.GONE
                    vHeroTopSpacer.visibility = View.GONE
                    detailsScrollView.visibility = View.GONE
                } else {
                    detailsScrollView.visibility = View.VISIBLE
                }
            },
            onServerSelected = { srvIdx, server ->
                ensureSnifferReady()
                val realIdx = providerTargets.indexOfFirst {
                    it.label.equals(server.label, ignoreCase = true) || it.url == server.url
                }.takeIf { it >= 0 } ?: srvIdx.coerceIn(0, (providerTargets.size - 1).coerceAtLeast(0))
                playerEngine.player?.let { exo ->
                    if (exo.currentPosition > 3000L) {
                        pendingResumePositionMs = exo.currentPosition
                    }
                }
                extractionSessionToken++
                val activeToken = extractionSessionToken
                playbackStallWatchdogJob?.cancel()
                snifferTimeoutJob?.cancel()
                snifferGraceLaunchJob?.cancel()
                playerEngine.pauseAndReleaseSocket()
                stopAllSniffersSafely()
                backupPrewarmOnly = false
                currentProviderIndex = realIdx
                triedProviderIndices.clear()
                triedProviderIndices.add(realIdx)
                triedServersCount = 0
                hasLockedPrimaryStream = false
                resolvedDirectStreams.clear()

                moviePlayerController.onServerSwitchingStarted(server.label, isFailover = false)

                val cachedDirect = discoveredVerifiedDirectByIdx[realIdx]
                if (cachedDirect != null && cachedDirect.url !in shortClipRejectedUrls) {
                    onRawStreamIntercepted(
                        url = cachedDirect.url,
                        referer = cachedDirect.referer,
                        origin = cachedDirect.origin,
                        userAgent = cachedDirect.userAgent,
                        explicitLabel = server.label,
                        winningProviderIndex = realIdx,
                        sessionToken = activeToken
                    )
                } else if (server.isDirectStream) {
                    onRawStreamIntercepted(
                        url = server.url,
                        referer = server.referer,
                        origin = server.origin,
                        userAgent = server.userAgent,
                        explicitLabel = server.label,
                        winningProviderIndex = realIdx,
                        sessionToken = activeToken
                    )
                } else {
                    loadProviderInHeadlessSniffer(realIdx, allowParallelRace = false)
                }
            },
            onRequestRefreshSubtitles = { onResult ->
                val vod = currentVod
                if (vod != null) {
                    lifecycleScope.launch {
                        val fresh = withContext(Dispatchers.IO) {
                            OttRepository.fetchRealSubtitlesForMovie(
                                vod.id,
                                fullDetails?.imdbId.orEmpty(),
                                vod.isSeries,
                                selectedSeason,
                                selectedEpisode,
                                forceRefresh = true
                            )
                        }
                        val existingEmbedded = moviePlayerController.getAvailableSubtitles()
                            .filter { it.id.startsWith("hls_sub_") || it.id.startsWith("stream_sync_") || it.id.startsWith("local_") }
                        val merged = com.primeott.app.presentation.player.SubtitleEngine.dedupeAndRankTracks(existingEmbedded + fresh)
                        onResult(merged)
                    }
                } else {
                    onResult(emptyList())
                }
            },
            onDownloadSubtitleTrack = { track ->
                withContext(Dispatchers.IO) {
                    val hdrs = if (track.id.startsWith("hls_sub_") || track.id.startsWith("stream_sync_")) {
                        playerEngine.getActiveStreamHeaders()
                    } else {
                        emptyMap()
                    }
                    OttRepository.downloadAndParseSubtitles(track, hdrs)
                }
            },
            onPickLocalSubtitleFile = {
                runCatching { localSubtitleLauncher.launch("*/*") }
            },
            onSaveProgressTick = { pos, dur ->
                currentVod?.let { v ->
                    pendingResumePositionMs = pos
                    SessionManager.saveWatchProgress(this@ContentDetailActivity, v, pos, dur)
                }
            },
            onRetryPlayback = {
                val vod = currentVod
                if (vod != null) {
                    val cacheKey = "${vod.id}_${selectedSeason}_$selectedEpisode"
                    resolvedStreamCache.remove(cacheKey)
                    startStreamExtractionForEpisodeOrMovie(vod, selectedSeason, selectedEpisode, runWebViewNow = true)
                }
            },
            onNextEpisodeRequested = {
                playNextEpisodeIfAvailable()
            }
        )

        bindXmlViewsAndListeners()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleSmartBackNavigation()
            }
        })

        val reconnectOverlay = com.primeott.app.presentation.player.PlayerReconnectOverlay(this) {
            playerEngine.retryCurrentSource()
        }
        findViewById<android.view.ViewGroup>(R.id.playerContainer)?.let { reconnectOverlay.attachTo(it) }

        playerEngine = PrimePlayerEngine(
            context = this,
            scope = lifecycleScope,
            onSourceSwitched = { _, src ->
                moviePlayerController.setServerBadgeLabel(src.label)
                moviePlayerController.updatePlayPauseVectorIcon(true)
            },
            onRealQualityDetected = { qualityBadge, _ ->
                runOnUiThread {
                    moviePlayerController.onEngineQualityDetected(qualityBadge)
                }
            },
            onFirstFrameRendered = {
                runOnUiThread {
                    playbackStallWatchdogJob?.cancel()
                    reconnectOverlay.hide()
                    moviePlayerController.onFirstFrameRendered()
                }
            },
            onPlaybackExhausted = {
                runOnUiThread {
                    playbackStallWatchdogJob?.cancel()
                    hasLockedPrimaryStream = false
                    tryNextProviderInBackground()
                }
            },
            onEmbeddedSubtitlesFound = { embeddedTracks ->
                lifecycleScope.launch(Dispatchers.IO) {
                    val merged = com.primeott.app.presentation.player.SubtitleEngine.dedupeAndRankTracks(
                        embeddedTracks + moviePlayerController.getAvailableSubtitles()
                    )
                    withContext(Dispatchers.Main) {
                        moviePlayerController.updateAvailableSubtitles(merged)
                    }
                    val prefSubLang = com.primeott.app.data.local.UserPreferencesManager.getPreferredSubtitleLang(this@ContentDetailActivity)
                    if (prefSubLang == "off") return@launch
                    val targetLang = prefSubLang.ifBlank { SessionManager.getLanguage(this@ContentDetailActivity) }
                    val preferredEmbedded = embeddedTracks.firstOrNull { it.languageCode.startsWith(targetLang, true) }
                        ?: embeddedTracks.firstOrNull { it.languageCode == "ar" }
                        ?: embeddedTracks.firstOrNull()
                    if (preferredEmbedded != null &&
                        (preferredEmbedded.languageCode.startsWith(targetLang, true) || moviePlayerController.getActiveSubtitleCues().isEmpty()) &&
                        moviePlayerController.getSelectedSubtitleId() != "NONE"
                    ) {
                        val cues = OttRepository.downloadAndParseSubtitles(
                            preferredEmbedded,
                            playerEngine.getActiveStreamHeaders()
                        )
                        if (cues.size > 5) {
                            withContext(Dispatchers.Main) {
                                moviePlayerController.updateAvailableSubtitles(merged, cues, preferredEmbedded.id)
                            }
                        }
                    }
                }
            },
            onStreamQualityAnalyzed = { maxAvailableHeight, variantCount ->
                runOnUiThread {
                    val v = currentVod ?: return@runOnUiThread
                    val activeSrc = resolvedDirectStreams.firstOrNull()
                    if (activeSrc != null && maxAvailableHeight > 0) {
                        PrimeVodExtractor.cacheDirectStream(
                            v.id,
                            v.isSeries,
                            selectedSeason,
                            selectedEpisode,
                            activeSrc,
                            knownMaxHeight = maxAvailableHeight
                        )
                    }
                    // إذا كان السيرفر المختار يبث SD فقط (<= 480p بدون جودات أعلى) نبحث في الخلفية بصمت عن سيرفر FHD/HD ونرقّيه تلقائياً (دون سحب الأولوية من السيرفر #1 المختار في اللوحة إذا كانت له جودات متعددة)
                    if (maxAvailableHeight in 1..480 && variantCount <= 1 && currentProviderIndex != 0) {
                        needsHdUpgradeAfterSd = true
                        trySilentUpgradeFromSdInBackground()
                    } else if (maxAvailableHeight >= 720) {
                        needsHdUpgradeAfterSd = false
                    }
                }
            },
            onReconnectStateChanged = { attempt, maxAttempts, failed ->
                val hasMoreProviders = currentProviderIndex < providerTargets.lastIndex
                if (failed && hasMoreProviders) {
                    reconnectOverlay.hide()
                } else {
                    reconnectOverlay.updateState(attempt, maxAttempts, failed)
                }
            },
            onDurationValidated = { durationMs ->
                runOnUiThread {
                    val v = currentVod ?: return@runOnUiThread
                    if (v.isSeries) return@runOnUiThread
                    val expectedMins = parseExpectedRuntimeMinutes(fullDetails?.runtimeText.orEmpty())
                    val activeSrc = resolvedDirectStreams.firstOrNull() ?: return@runOnUiThread
                    val isVidoraEmbed = originalProviderEmbeds[currentProviderIndex]?.url?.contains("vidora", ignoreCase = true) == true
                    if (isVidoraEmbed) return@runOnUiThread
                    // إذا كان الفيلم الحقيقي أطول من 60 دقيقة وعرض السيرفر مقطعاً قصيراً (أقل من 22 دقيقة مثل 15:02) نرفضه تلقائياً وننتقل للسيرفر التالي!
                    val isSuspiciousShortClip = expectedMins >= 60 && durationMs in 1_000L..(22L * 60_000L)
                    if (isSuspiciousShortClip && triedServersCount < (providerTargets.size - 1).coerceAtLeast(1)) {
                        shortClipRejectedUrls.add(activeSrc.url)
                        val cacheKey = "${v.id}_${selectedSeason}_$selectedEpisode"
                        resolvedStreamCache.remove(cacheKey)
                        PrimeVodExtractor.evictCachedDirectStream(v.id, v.isSeries, selectedSeason, selectedEpisode)
                        discoveredVerifiedDirectByIdx.entries.removeAll { it.value.url == activeSrc.url }
                        playerEngine.pauseAndReleaseSocket()
                        hasLockedPrimaryStream = false
                        tryNextProviderInBackground()
                    }
                }
            },
            onStreamTokenExpired = { resumePosMs ->
                val embedOrig = originalProviderEmbeds[currentProviderIndex]
                if (embedOrig != null &&
                    tokenRefreshAttemptsForCurrentProvider < 2 &&
                    !embedOrig.isDirectStream &&
                    currentProviderIndex in providerTargets.indices &&
                    !isDestroyed && !isFinishing
                ) {
                    tokenRefreshAttemptsForCurrentProvider++
                    val refreshIdx = currentProviderIndex
                    val safePos = resumePosMs.coerceAtLeast(pendingResumePositionMs)
                    pendingResumePositionMs = safePos
                    runOnUiThread {
                        if (isDestroyed || isFinishing) return@runOnUiThread
                        val expiredUrl = resolvedDirectStreams.firstOrNull()?.url
                        if (!expiredUrl.isNullOrBlank()) {
                            resolvedDirectStreams.removeAll { it.url == expiredUrl }
                        }
                        currentVod?.let { v ->
                            val cacheKey = "${v.id}_${selectedSeason}_$selectedEpisode"
                            resolvedStreamCache.remove(cacheKey)
                            PrimeVodExtractor.evictCachedDirectStream(v.id, v.isSeries, selectedSeason, selectedEpisode)
                        }
                        discoveredVerifiedDirectByIdx.remove(refreshIdx)
                        val mutable = providerTargets.toMutableList()
                        if (refreshIdx in mutable.indices) {
                            mutable[refreshIdx] = embedOrig
                            providerTargets = mutable
                        }
                        hasLockedPrimaryStream = false
                        extractionSessionToken++
                        stopAllSniffersSafely()
                        if (isPlayerModeActive) {
                            moviePlayerController.setLoadingState(true)
                            moviePlayerController.showStreamStageTelemetry(
                                telemetryTr(
                                    "جاري تجديد بث ${embedOrig.label}...",
                                    "Actualisation de ${embedOrig.label}...",
                                    "Refreshing ${embedOrig.label}..."
                                )
                            )
                        }
                        loadProviderInHeadlessSniffer(refreshIdx, allowParallelRace = false)
                    }
                    true
                } else {
                    false
                }
            }
        )

        SessionManager.loadCachedPanelVodServers(this)
        moviePlayerController.bindEngineAndActions(
            engine = playerEngine,
            getProviders = { getVisibleWorkingProviders().first },
            getCurrentProviderIdx = { getVisibleWorkingProviders().second }
        )

        val offlineUri = intent.getStringExtra("offline_local_uri").orEmpty()
        if (offlineUri.isNotBlank()) {
            hasLockedPrimaryStream = true
            val offSeason = intent.getIntExtra("offline_season", selectedSeason)
            val offEp = intent.getIntExtra("offline_episode", selectedEpisode)
            if (item.isSeries) {
                selectedSeason = offSeason
                selectedEpisode = offEp
            }
        }

        // فتح صفحة الفيلم فوراً في 0ms عند الضغط على الكرت، وبدء التسخين المسبق فوراً
        loadVodItemIntoScreen(item, resetScroll = true, animatePageEntry = false)
        moviePlayerController.startProgressAndNetworkLoop(playerEngine)
        observeActiveDownloadState()

        if (offlineUri.isNotBlank()) {
            val offlineLabel = intent.getStringExtra("offline_quality_label").orEmpty().ifBlank { "Offline" }
            val offlineSubPath = intent.getStringExtra("offline_subtitle_path").orEmpty()
            btnDownloadBox.post {
                playDownloadedLocalVideo(offlineUri, offlineLabel, offlineSubPath)
            }
        }
    }

    private fun ensureSnifferReady() {
        if (!isSnifferInitialized && !isDestroyed && !isFinishing) {
            isSnifferInitialized = true
            setupInvisibleStreamSniffer()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        if (isInPictureInPictureMode) {
            heroBackdropFixedContainer.visibility = View.GONE
            heroTopActionsRow.visibility = View.GONE
            vHeroTopSpacer.visibility = View.GONE
            detailsScrollView.visibility = View.GONE
            vFullDynamicAmbientBg.visibility = View.GONE
            rootFrameWrapper.setBackgroundColor(Color.BLACK)
        } else {
            vFullDynamicAmbientBg.visibility = View.VISIBLE
            if (!moviePlayerController.isFullscreen) {
                detailsScrollView.visibility = View.VISIBLE
                if (!isPlayerModeActive) {
                    heroBackdropFixedContainer.visibility = View.VISIBLE
                    heroTopActionsRow.visibility = View.VISIBLE
                    vHeroTopSpacer.visibility = View.VISIBLE
                }
            }
        }
        moviePlayerController.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (isPlayerModeActive && this::playerEngine.isInitialized) {
            when (keyCode) {
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY,
                android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    if (playerEngine.isPlaying()) playerEngine.pause() else playerEngine.resume()
                    moviePlayerController.updatePlayPauseVectorIcon(playerEngine.isPlaying())
                    return true
                }
                android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    playerEngine.player?.let { p ->
                        p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L))
                    }
                    return true
                }
                android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    playerEngine.player?.let { p ->
                        val dur = p.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                        p.seekTo((p.currentPosition + 10_000L).coerceAtMost(dur))
                    }
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleSmartBackNavigation() {
        when {
            moviePlayerController.isFullscreen -> {
                moviePlayerController.applyFullscreenState(false)
            }
            actorPageOverlay.isVisible -> {
                closeActorPageOverlayAndRestoreIfNeeded()
            }
            isPlayerModeActive -> {
                switchToPosterShowcaseMode(saveCurrentPlayerPos = true, animateTransition = true)
            }
            navigationBackStack.isNotEmpty() -> {
                when (val prev = navigationBackStack.removeLast()) {
                    is NavHistoryEntry.ActorState -> {
                        restoreActorPageFromState(prev)
                    }
                    is NavHistoryEntry.MovieState -> {
                        loadVodItemIntoScreen(
                            vod = prev.vod,
                            resetScroll = false,
                            targetScrollY = prev.scrollY,
                            animatePageEntry = true,
                            slideDirection = -1
                        )
                    }
                }
            }
            else -> {
                com.primeott.app.presentation.common.NavTransitions.finishWithSlideBack(this)
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun dpF(value: Float): Float = value * resources.displayMetrics.density

    private fun makeRoundedBg(
        fillColor: Int,
        radiusDp: Float,
        strokeColor: Int? = null,
        strokeWidthDp: Float = 1f
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(radiusDp)
            setColor(fillColor)
            if (strokeColor != null) {
                setStroke(max(1, dpF(strokeWidthDp).toInt()), strokeColor)
            }
        }
    }

    private fun bindXmlViewsAndListeners() {
        fullScreenAmbientDrawable = FlixVisionFullScreenAmbientDrawable(
            coverHeightPx = dpF(365f),
            bottomFadeStartAtRestPx = dpF(170f),
            fullOpaqueYAtRestPx = dpF(285f),
            scrollToHideDistancePx = dpF(195f)
        )

        rootFrameWrapper = findViewById(R.id.rootFrameWrapper)
        heroBackdropFixedContainer = findViewById(R.id.heroBackdropFixedContainer)
        ivHeroBackdrop = findViewById(R.id.ivHeroBackdrop)
        vFullDynamicAmbientBg = findViewById(R.id.vFullDynamicAmbientBg)
        vFullDynamicAmbientBg.background = fullScreenAmbientDrawable

        headlessSnifferWebView = findViewById(R.id.headlessSnifferWebView)
        rootVerticalLayout = findViewById(R.id.rootVerticalLayout)

        val includedPlayerFrame = findViewById<FrameLayout>(R.id.includedMoviePlayer)
        moviePlayerController.bindFromXml(includedPlayerFrame)

        detailsScrollView = findViewById(R.id.detailsScrollView)
        detailsMasterColumn = findViewById(R.id.detailsMasterColumn)
        vHeroTopSpacer = findViewById(R.id.vHeroTopSpacer)
        contentSheetColumn = findViewById(R.id.contentSheetColumn)

        newBadgeRow = findViewById(R.id.newBadgeRow)
        tvNewContentBadge = findViewById(R.id.tvNewContentBadge)
        watchedStatusPill = findViewById(R.id.watchedStatusPill)
        tvWatchedStatusLabel = findViewById(R.id.tvWatchedStatusLabel)
        ivMovieTitleLogo = findViewById(R.id.ivMovieTitleLogo)
        tvMovieTitle = findViewById(R.id.tvMovieTitle)
        tvMovieOriginalSubtitle = findViewById(R.id.tvMovieOriginalSubtitle)
        tvMovieGenresLine = findViewById(R.id.tvMovieGenresLine)
        metaPillsRow = findViewById(R.id.metaPillsRow)
        watchProgressContainer = findViewById(R.id.watchProgressContainer)
        pbDetailWatchProgress = findViewById(R.id.pbDetailWatchProgress)
        tvDetailRemainingTime = findViewById(R.id.tvDetailRemainingTime)
        primaryActionsRow = findViewById(R.id.primaryActionsRow)
        upcomingReleaseBannerContainer = findViewById(R.id.upcomingReleaseBannerContainer)

        btnPlayNowMain = findViewById(R.id.btnPlayNowMain)
        tvPlayNowBtnLabel = findViewById(R.id.tvPlayNowBtnLabel)
        btnWatchPartyBox = findViewById(R.id.btnWatchPartyBox)
        btnTrailerBox = findViewById(R.id.btnTrailerBox)
        btnDownloadBox = findViewById(R.id.btnDownloadBox)
        ivDownloadIcon = findViewById(R.id.ivDownloadIcon)
        tvDownloadExpandedLabel = findViewById(R.id.tvDownloadExpandedLabel)
        tvDownloadProgressPct = findViewById(R.id.tvDownloadProgressPct)
        btnMarkWatchedBox = findViewById(R.id.btnMarkWatchedBox)
        ivMarkWatchedIcon = findViewById(R.id.ivMarkWatchedIcon)
        btnAiDetailSummary = findViewById(R.id.btnAiDetailSummary)
        tvAiPeekLabel = findViewById(R.id.tvAiPeekLabel)
        btnAiDetailSummary.visibility = if (SessionManager.AI_ENABLED) View.VISIBLE else View.GONE
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
            btnAiDetailSummary, scaleOnFocus = 1.06f, cornerRadiusDp = 20f, makeFocusable = true
        )
        btnAiDetailSummary.setOnClickListener {
            cancelAiButtonAutoPeek()
            showAiDetailSummarySheet()
        }
        AnimUtils.attachPressBounce(btnAiDetailSummary)
        if (SessionManager.AI_ENABLED) {
            scheduleAiButtonAutoPeek()
        }

        // Localize action button labels cleanly
        val appLang = SessionManager.getLanguage(this)
        findViewById<TextView>(R.id.tvTrailerBtnLabel)?.text = when (appLang) {
            "ar" -> "إعلان"
            "fr" -> "Bande"
            else -> "Trailer"
        }
        findViewById<TextView>(R.id.tvPartyBtnLabel)?.text = when (appLang) {
            "ar" -> "مشاهدة معاً"
            "fr" -> "Party"
            else -> "Party"
        }
        tvDownloadExpandedLabel.text = when (appLang) {
            "ar" -> "تحميل"
            "fr" -> "Télécharger"
            else -> "Download"
        }
        tvWatchedStatusLabel.text = when (appLang) {
            "ar" -> "تمت المشاهدة"
            "fr" -> "Vu"
            else -> "Watched"
        }

        seriesContainer = findViewById(R.id.seriesContainer)
        btnSeasonDropdown = findViewById(R.id.btnSeasonDropdown)
        tvSelectedSeasonLabel = findViewById(R.id.tvSelectedSeasonLabel)
        tvSeasonEpisodeCount = findViewById(R.id.tvSeasonEpisodeCount)
        seasonTabsScroll = findViewById(R.id.seasonTabsScroll)
        seasonTabsRow = findViewById(R.id.seasonTabsRow)
        rvEpisodes = findViewById(R.id.rvEpisodes)
        rvEpisodes.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvEpisodes.isNestedScrollingEnabled = false

        btnSeasonDropdown.background = makeRoundedBg("#24191D28".toColorInt(), 14f, "#38FFFFFF".toColorInt(), 1f)
        AnimUtils.attachPressBounce(btnSeasonDropdown)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(btnSeasonDropdown, 1.04f, 14f, true)

        tvOverviewText = findViewById(R.id.tvOverviewText)
        crewMetadataContainer = findViewById(R.id.crewMetadataContainer)
        rowDirector = findViewById(R.id.rowDirector)
        tvDirectorValue = findViewById(R.id.tvDirectorValue)
        rowWriters = findViewById(R.id.rowWriters)
        tvWritersValue = findViewById(R.id.tvWritersValue)

        tvCastHeader = findViewById(R.id.tvCastHeader)
        rvCast = findViewById(R.id.rvCast)
        rvCast.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvCast.setHasFixedSize(true)

        tvRecommendedHeader = findViewById(R.id.tvRecommendedHeader)
        rvRecommended = findViewById(R.id.rvRecommended)
        rvRecommended.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvRecommended.setHasFixedSize(true)

        tvMoreLikeHeader = findViewById(R.id.tvMoreLikeHeader)
        rvMoreLike = findViewById(R.id.rvMoreLike)
        rvMoreLike.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvMoreLike.setHasFixedSize(true)

        // Full Arabic / French / English localization + RTL alignment (without changing layout structure)
        com.primeott.app.presentation.common.LocaleHelper.applyLayoutDirection(this)
        val detailDir = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(this)
        rootFrameWrapper.layoutDirection = detailDir
        rootVerticalLayout.layoutDirection = detailDir
        detailsScrollView.layoutDirection = detailDir
        contentSheetColumn.layoutDirection = detailDir
        rvCast.layoutDirection = detailDir
        rvRecommended.layoutDirection = detailDir
        rvMoreLike.layoutDirection = detailDir
        rvEpisodes.layoutDirection = detailDir

        findViewById<TextView>(R.id.tvDirectorLabel)?.text = when (appLang) {
            "ar" -> "المخرج"
            "fr" -> "RÉALISATEUR"
            else -> "DIRECTOR"
        }
        findViewById<TextView>(R.id.tvWritersLabel)?.text = when (appLang) {
            "ar" -> "تأليف"
            "fr" -> "SCÉNARIO"
            else -> "WRITTEN BY"
        }
        tvCastHeader.text = when (appLang) {
            "ar" -> "طاقم العمل"
            "fr" -> "CASTING"
            else -> "CAST"
        }
        tvRecommendedHeader.text = when (appLang) {
            "ar" -> "مقترحات لك"
            "fr" -> "RECOMMANDÉS"
            else -> "RECOMMENDED"
        }
        tvMoreLikeHeader.text = when (appLang) {
            "ar" -> "قد يعجبك أيضاً"
            "fr" -> "VOUS AIMEREZ AUSSI"
            else -> "YOU MAY ALSO LIKE"
        }
        findViewById<TextView>(R.id.tvActorFavoriteLabel)?.text = when (appLang) {
            "ar" -> "المفضلة"
            "fr" -> "Favori"
            else -> "Favorite"
        }
        listOfNotNull(
            tvMovieTitle,
            tvMovieOriginalSubtitle,
            tvMovieGenresLine,
            tvOverviewText,
            tvDirectorValue,
            tvWritersValue,
            findViewById<TextView>(R.id.tvDirectorLabel),
            findViewById<TextView>(R.id.tvWritersLabel),
            tvCastHeader,
            tvRecommendedHeader,
            tvMoreLikeHeader
        ).forEach { tv ->
            tv.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            tv.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }

        heroTopActionsRow = findViewById(R.id.heroTopActionsRow)
        btnTopBackHero = findViewById(R.id.btnTopBackHero)
        btnFavBox = findViewById(R.id.btnFavBox)

        val topCircleBg = { makeRoundedBg("#660A0C12".toColorInt(), 21f, "#32FFFFFF".toColorInt(), 0.9f) }
        btnTopBackHero.background = topCircleBg()
        btnFavBox.background = topCircleBg()
        btnMarkWatchedBox.background = topCircleBg()

        // Enforce IBM Plex Arabic / Product Sans across Movie Details
        com.primeott.app.presentation.common.AppFontManager.applyToViewTree(rootFrameWrapper, this)
        listOfNotNull(
            tvPlayNowBtnLabel,
            findViewById<TextView>(R.id.tvTrailerBtnLabel),
            findViewById<TextView>(R.id.tvPartyBtnLabel),
            tvDownloadExpandedLabel,
            tvNewContentBadge
        ).forEach { tv -> tv.typeface = fontProductBold }

        listOf(btnTopBackHero, btnFavBox, btnMarkWatchedBox).forEach { v ->
            AnimUtils.attachPressBounce(v)
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(v, 1.09f, 21f, true)
        }

        com.primeott.app.presentation.common.NavTransitions.animateTopBarEntrance(
            heroTopActionsRow,
            com.primeott.app.presentation.common.NavTransitions.TopBarStyle.DETAIL_CINEMA
        )

        btnTopBackHero.setOnClickListener { handleSmartBackNavigation() }
        btnFavBox.setOnClickListener {
            val vod = currentVod ?: return@setOnClickListener
            val enrichedVod = fullDetails?.let { d ->
                vod.copy(
                    description = d.overview.ifEmpty { vod.description },
                    rating = d.rating.ifEmpty { vod.rating },
                    year = d.year.ifEmpty { vod.year }
                )
            } ?: vod
            val nowFav = OttRepository.toggleFavoriteVod(enrichedVod, this)
            updateFavoriteIcon(vod.id)
            btnFavBox.animate().scaleX(1.22f).scaleY(1.22f).setDuration(110L).withEndAction {
                btnFavBox.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
            }.start()
            val msg = if (nowFav) getString(R.string.fav_added) else getString(R.string.fav_removed)
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        btnMarkWatchedBox.setOnClickListener {
            val vod = currentVod ?: return@setOnClickListener
            val nowWatched = SessionManager.toggleContentWatched(this, vod.id)
            updateWatchedVisualState(vod.id)
            btnMarkWatchedBox.animate().scaleX(1.18f).scaleY(1.18f).setDuration(110L).withEndAction {
                btnMarkWatchedBox.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
            }.start()
            val toastMsg = when (SessionManager.getLanguage(this)) {
                "ar" -> if (nowWatched) "تم التحديد كمشاهَد" else "تم إلغاء تحديد المشاهدة"
                "fr" -> if (nowWatched) "Marqué comme vu" else "Retiré des vus"
                else -> if (nowWatched) "Marked as watched" else "Unmarked as watched"
            }
            Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show()
        }

        btnPlayNowMain.setOnClickListener { activateInlinePlayerSmoothly() }
        btnWatchPartyBox.setOnClickListener { createWatchTogetherRoom() }
        btnTrailerBox.setOnClickListener {
            val vod = currentVod ?: return@setOnClickListener
            val enrichedVod = fullDetails?.let { d ->
                vod.copy(
                    description = d.overview.ifEmpty { vod.description },
                    rating = d.rating.ifEmpty { vod.rating },
                    year = d.year.ifEmpty { vod.year },
                    backdropUrl = d.backdropUrl.ifEmpty { vod.backdropUrl }
                )
            } ?: vod
            com.primeott.app.presentation.common.NavTransitions.startActivitySlideForward(
                this,
                com.primeott.app.presentation.reels.TrailersReelsActivity.createIntent(
                    context = this,
                    startVod = enrichedVod
                )
            )
        }
        btnDownloadBox.setOnClickListener { handleDirectMovieDownload() }
        tvOverviewText.setOnClickListener { toggleOverviewExpansion() }

        AnimUtils.attachPressBounce(btnPlayNowMain)
        AnimUtils.attachPressBounce(btnWatchPartyBox)
        AnimUtils.attachPressBounce(btnTrailerBox)
        AnimUtils.attachPressBounce(btnDownloadBox)

        actorPageOverlay = findViewById(R.id.actorPageOverlay)
        val btnActorBack = findViewById<ImageView>(R.id.btnActorBack)
        val actorAvatarWrap = findViewById<FrameLayout>(R.id.actorAvatarWrap)
        ivActorPageAvatar = findViewById(R.id.ivActorPageAvatar)
        tvActorPageName = findViewById(R.id.tvActorPageName)
        btnActorFavorite = findViewById(R.id.btnActorFavorite)
        ivActorFavoriteHeart = findViewById(R.id.ivActorFavoriteHeart)
        tvActorFavoriteLabel = findViewById(R.id.tvActorFavoriteLabel)
        actorStatsScroll = findViewById(R.id.actorStatsScroll)
        llActorStatsRow = findViewById(R.id.llActorStatsRow)
        tvActorBio = findViewById(R.id.tvActorBio)
        actorTabsCapsule = findViewById(R.id.actorTabsCapsule)
        tvActorMoviesTab = findViewById(R.id.tvActorMoviesTab)
        tvActorSeriesTab = findViewById(R.id.tvActorSeriesTab)
        btnActorSort = findViewById(R.id.btnActorSort)
        actorPageSpinner = findViewById(R.id.actorPageSpinner)
        rvActorCreditsGrid = findViewById(R.id.rvActorCreditsGrid)
        rvActorCreditsGrid.layoutManager = GridLayoutManager(this, com.primeott.app.presentation.common.DeviceDisplayUtils.vodGridSpanCount(this))

        btnActorBack.background = makeRoundedBg("#660E0F16".toColorInt(), 21f, "#33FFFFFF".toColorInt(), 1f)
        btnActorBack.setOnClickListener { handleSmartBackNavigation() }
        AnimUtils.attachPressBounce(btnActorBack)

        btnActorFavorite.background = makeRoundedBg("#660E0F16".toColorInt(), 99f, "#38FFFFFF".toColorInt(), 1f)
        AnimUtils.attachPressBounce(btnActorFavorite)
        btnActorFavorite.setOnClickListener {
            val actor = currentActiveActor ?: return@setOnClickListener
            val nowFav = SessionManager.toggleFavoriteActor(this, actor.id.toIntOrNull() ?: 0, actor.name, actor.profileUrl)
            updateActorFavoriteUi(actor.id)
            btnActorFavorite.animate().scaleX(1.12f).scaleY(1.12f).setDuration(110L).withEndAction {
                btnActorFavorite.animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
            }.start()
            val lang = SessionManager.getLanguage(this)
            val msg = when (lang) {
                "ar" -> if (nowFav) "تمت إضافة ${actor.name} للممثلين المفضلين" else "تمت إزالة ${actor.name} من المفضلين"
                "fr" -> if (nowFav) "${actor.name} ajouté aux favoris" else "${actor.name} retiré des favoris"
                else -> if (nowFav) "${actor.name} added to Favorite Actors" else "${actor.name} removed from favorites"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        tvActorBio.setOnClickListener {
            actorBioExpanded = !actorBioExpanded
            tvActorBio.maxLines = if (actorBioExpanded) 12 else 2
        }

        actorAvatarWrap.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor("#1A1015".toColorInt())
            setStroke(dp(2), "#CCE50914".toColorInt())
        }

        actorTabsCapsule.background = makeRoundedBg("#8C12131B".toColorInt(), 99f, "#26FFFFFF".toColorInt(), 1f)

        btnActorSort.setImageDrawable(VectorIcons.createSortBarsIcon(this, Color.WHITE))
        btnActorSort.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor("#8C12131B".toColorInt())
            setStroke(dp(1), "#2EFFFFFF".toColorInt())
        }
        AnimUtils.attachPressBounce(btnActorSort)

        tvActorMoviesTab.setOnClickListener {
            currentActorFilterMode = if (currentActorFilterMode == "MOVIES") "ALL" else "MOVIES"
            refreshActorOverlayGrid()
        }
        tvActorSeriesTab.setOnClickListener {
            currentActorFilterMode = if (currentActorFilterMode == "SERIES") "ALL" else "SERIES"
            refreshActorOverlayGrid()
        }
        btnActorSort.setOnClickListener {
            currentActorSortByYearDesc = !currentActorSortByYearDesc
            val lang = SessionManager.getLanguage(this)
            val msg = when (lang) {
                "ar" -> if (currentActorSortByYearDesc) "الترتيب حسب سنة الإصدار" else "الترتيب حسب التقييم"
                "fr" -> if (currentActorSortByYearDesc) "Trié par année de sortie" else "Trié par note"
                else -> if (currentActorSortByYearDesc) "Sorted by Release Year" else "Sorted by Rating"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            refreshActorOverlayGrid()
        }

        detailsScrollView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            fullScreenAmbientDrawable.updateScrollOffset(scrollY.toFloat())
        }
    }

    private fun extractFlixVisionPalette(bitmap: Bitmap): Pair<Int, Int> {
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
            val numBins = 72
            val binWeights = FloatArray(numBins)
            val binCosH = FloatArray(numBins)
            val binSinH = FloatArray(numBins)
            val binSatSum = FloatArray(numBins)
            val binValSum = FloatArray(numBins)

            var coolMutedR = 0f
            var coolMutedG = 0f
            var coolMutedB = 0f
            var coolMutedWeight = 0f
            var colorfulPixelCount = 0

            val hsv = FloatArray(3)

            for (y in 4 until 62) {
                val verticalFactor = when {
                    y >= 32 -> 1.85f
                    y >= 18 -> 1.15f
                    else -> 0.70f
                }
                for (x in 2 until 62) {
                    val pixel = scaled.getPixel(x, y)
                    if (Color.alpha(pixel) < 180) continue

                    val r = Color.red(pixel)
                    val g = Color.green(pixel)
                    val b = Color.blue(pixel)
                    Color.colorToHSV(pixel, hsv)

                    val hue = hsv[0]
                    val sat = hsv[1]
                    val value = hsv[2]

                    if (value in 0.12f..0.75f) {
                        val w = (0.15f + sat) * verticalFactor
                        coolMutedR += r * w
                        coolMutedG += g * w
                        coolMutedB += b * w
                        coolMutedWeight += w
                    }

                    if (value < 0.10f || (value > 0.76f && sat < 0.32f) || sat < 0.18f) continue

                    val skinOrBeigePenalty = if (hue in 15f..50f && sat < 0.65f && value > 0.32f) {
                        0.12f
                    } else {
                        1.0f
                    }

                    if (sat >= 0.24f && value in 0.12f..0.72f) {
                        colorfulPixelCount++
                    }

                    val depthFactor = if (value in 0.12f..0.58f) 1.35f else 0.75f
                    val weight = (sat * sat * 2.2f + sat * 0.5f) * depthFactor * verticalFactor * skinOrBeigePenalty

                    val bin = ((hue / 5f).toInt()).coerceIn(0, numBins - 1)
                    val rad = Math.toRadians(hue.toDouble())
                    binWeights[bin] += weight
                    binCosH[bin] += (cos(rad).toFloat() * weight)
                    binSinH[bin] += (sin(rad).toFloat() * weight)
                    binSatSum[bin] += sat * weight
                    binValSum[bin] += value * weight
                }
            }

            var bestBin = -1
            var bestClusterScore = 0f
            for (i in 0 until numBins) {
                val prev = (i - 1 + numBins) % numBins
                val next = (i + 1) % numBins
                val clusterScore = binWeights[i] + (binWeights[prev] * 0.45f) + (binWeights[next] * 0.45f)
                if (clusterScore > bestClusterScore) {
                    bestClusterScore = clusterScore
                    bestBin = i
                }
            }

            if (colorfulPixelCount < 95 || bestBin == -1 || bestClusterScore < 0.05f) {
                return if (coolMutedWeight > 0.01f) {
                    val avgR = (coolMutedR / coolMutedWeight).toInt().coerceIn(0, 255)
                    val avgG = (coolMutedG / coolMutedWeight).toInt().coerceIn(0, 255)
                    val avgB = (coolMutedB / coolMutedWeight).toInt().coerceIn(0, 255)
                    Color.colorToHSV(Color.rgb(avgR, avgG, avgB), hsv)
                    if (hsv[1] < 0.22f) {
                        hsv[0] = 212f
                        hsv[1] = 0.34f
                    } else {
                        hsv[1] = hsv[1].coerceIn(0.24f, 0.42f)
                    }
                    hsv[2] = hsv[2].coerceIn(0.22f, 0.30f)
                    Color.HSVToColor(hsv) to "#000000".toColorInt()
                } else {
                    "#222D3A".toColorInt() to "#000000".toColorInt()
                }
            }

            val prev = (bestBin - 1 + numBins) % numBins
            val next = (bestBin + 1 + numBins) % numBins
            val totalW = (binWeights[bestBin] + binWeights[prev] * 0.45f + binWeights[next] * 0.45f).coerceAtLeast(0.001f)
            val avgCos = (binCosH[bestBin] + binCosH[prev] * 0.45f + binCosH[next] * 0.45f) / totalW
            val avgSin = (binSinH[bestBin] + binSinH[prev] * 0.45f + binSinH[next] * 0.45f) / totalW

            var dominantHue = Math.toDegrees(kotlin.math.atan2(avgSin.toDouble(), avgCos.toDouble())).toFloat()
            if (dominantHue < 0f) dominantHue += 360f

            val rawSat = (binSatSum[bestBin] + binSatSum[prev] * 0.45f + binSatSum[next] * 0.45f) / totalW
            val rawVal = (binValSum[bestBin] + binValSum[prev] * 0.45f + binValSum[next] * 0.45f) / totalW

            val finalSat = (rawSat * 1.05f).coerceIn(0.32f, 0.82f)
            val finalVal = (rawVal * 0.78f).coerceIn(0.24f, 0.38f)

            val leftBrightColor = Color.HSVToColor(floatArrayOf(dominantHue, finalSat, finalVal))
            leftBrightColor to "#000000".toColorInt()
        } catch (_: Exception) {
            "#233242".toColorInt() to "#000000".toColorInt()
        }
    }

    private fun startCoverColorExtractionAnimation(targetLeftColor: Int, targetRightColor: Int) {
        colorExtractionAnimator?.cancel()

        moviePlayerController.setDynamicThemeColor(targetLeftColor)

        val evaluator = ArgbEvaluator()
        val initialBlack = "#000000".toColorInt()
        val standardGreyLeft = FLIX_INITIAL_LEFT_COLOR
        val standardGreyRight = FLIX_INITIAL_RIGHT_COLOR

        colorExtractionAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 0L
            duration = 1650L
            interpolator = DecelerateInterpolator(1.3f)
            addUpdateListener { va ->
                val f = va.animatedFraction
                if (f <= 0.35f) {
                    val step1 = (f / 0.35f).coerceIn(0f, 1f)
                    val liveLeft = evaluator.evaluate(step1, initialBlack, standardGreyLeft) as Int
                    currentLeftBrightColor = liveLeft
                    currentRightDarkColor = standardGreyRight
                    fullScreenAmbientDrawable.updateColors(
                        leftBright = liveLeft,
                        rightDark = standardGreyRight,
                        extractionFraction = step1 * 0.4f
                    )
                } else {
                    val step2 = ((f - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    val liveLeft = evaluator.evaluate(step2, standardGreyLeft, targetLeftColor) as Int
                    val liveRight = evaluator.evaluate(step2, standardGreyRight, targetRightColor) as Int
                    currentLeftBrightColor = liveLeft
                    currentRightDarkColor = liveRight
                    fullScreenAmbientDrawable.updateColors(
                        leftBright = liveLeft,
                        rightDark = liveRight,
                        extractionFraction = 0.4f + (step2 * 0.6f)
                    )
                }
            }
            start()
        }
    }

    private fun openFlixVisionActorPage(actor: CastMember) {
        currentVod?.let { vod ->
            navigationBackStack.addLast(
                NavHistoryEntry.MovieState(
                    vod = vod,
                    scrollY = detailsScrollView.scrollY
                )
            )
        }

        currentActiveActor = actor
        currentActorFilterMode = "ALL"
        currentActorSortByYearDesc = true
        actorBioExpanded = false
        tvActorBio.maxLines = 2
        tvActorBio.visibility = View.GONE
        actorStatsScroll.visibility = View.GONE
        tvActorPageName.text = actor.name
        updateActorFavoriteUi(actor.id)

        if (actor.profileUrl.isNotEmpty()) {
            Glide.with(this)
                .load(actor.profileUrl)
                .circleCrop()
                .placeholder(VectorIcons.createPersonAvatarPlaceholder(this))
                .into(ivActorPageAvatar)
        } else {
            ivActorPageAvatar.setImageDrawable(VectorIcons.createPersonAvatarPlaceholder(this))
        }

        actorPageOverlay.animate().cancel()
        actorPageOverlay.alpha = 0f
        actorPageOverlay.translationY = dpF(36f)
        actorPageOverlay.visibility = View.VISIBLE
        actorPageOverlay.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(280L)
            .setInterpolator(DecelerateInterpolator(1.5f))
            .start()

        loadActorLuxuryDetails(actor)

        val cached = actorCreditsCache[actor.id]
        if (cached != null) {
            actorPageSpinner.visibility = View.GONE
            currentActorCreditsList = cached
            updateActorTabsCounts(cached)
            refreshActorOverlayGrid()
        } else {
            actorPageSpinner.visibility = View.GONE
            rvActorCreditsGrid.adapter = com.primeott.app.presentation.sections.PrimeSkeletonHelper.VodSkeletonAdapter(
                itemCountToShow = 9,
                isGrid = true,
                isSeries = false
            )
            val tabLang = SessionManager.getLanguage(this)
            tvActorMoviesTab.text = when (tabLang) {
                "ar" -> "أفلام • ..."
                "fr" -> "Films • ..."
                else -> "Movies • ..."
            }
            tvActorSeriesTab.text = when (tabLang) {
                "ar" -> "مسلسلات • ..."
                "fr" -> "Séries • ..."
                else -> "Series • ..."
            }
            lifecycleScope.launch {
                val credits = withContext(Dispatchers.IO) {
                    PrimeVodExtractor.fetchActorCredits(actor.id)
                }
                actorCreditsCache[actor.id] = credits
                actorPageSpinner.visibility = View.GONE
                currentActorCreditsList = credits
                updateActorTabsCounts(credits)
                refreshActorOverlayGrid()
            }
        }
    }

    private fun updateActorFavoriteUi(actorId: String) {
        val isFav = SessionManager.isFavoriteActor(this, actorId.toIntOrNull() ?: 0)
        val lang = SessionManager.getLanguage(this)
        ivActorFavoriteHeart.setImageResource(
            if (isFav) R.drawable.ic_live_heart_filled else R.drawable.ic_live_heart_outline
        )
        tvActorFavoriteLabel.text = when (lang) {
            "ar" -> if (isFav) "مفضّل" else "إضافة للمفضلة"
            "fr" -> if (isFav) "Favori" else "Favoris"
            else -> if (isFav) "Favorited" else "Favorite"
        }
        btnActorFavorite.background = makeRoundedBg(
            if (isFav) "#33E50914".toColorInt() else "#660E0F16".toColorInt(),
            99f,
            if (isFav) "#B3FF4D57".toColorInt() else "#38FFFFFF".toColorInt(),
            1f
        )
    }

    private fun loadActorLuxuryDetails(actor: CastMember) {
        val targetId = actor.id
        lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) {
                PrimeVodExtractor.fetchActorProfileInfo(targetId.toIntOrNull() ?: 0)
            }
            if (currentActiveActor?.id != targetId || isDestroyed || isFinishing) return@launch

            llActorStatsRow.removeAllViews()
            val pills = ArrayList<String>()
            if (info.knownFor.isNotBlank()) pills.add(info.knownFor)
            if (info.birthday.length >= 4) pills.add(info.birthday.take(4))
            if (info.placeOfBirth.isNotBlank()) {
                val shortPlace = info.placeOfBirth.split(",").lastOrNull()?.trim().orEmpty().ifBlank { info.placeOfBirth }
                pills.add(shortPlace.take(22))
            }
            if (pills.isNotEmpty()) {
                pills.forEachIndexed { idx, txt ->
                    llActorStatsRow.addView(TextView(this@ContentDetailActivity).apply {
                        text = txt
                        setTextColor("#E2E8F0".toColorInt())
                        textSize = 11f
                        typeface = fontProductBold
                        background = makeRoundedBg("#6618131A".toColorInt(), 99f, "#2EFFFFFF".toColorInt(), 0.8f)
                        setPadding(dp(11), dp(4), dp(11), dp(4))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { if (idx > 0) marginStart = dp(6) }
                    })
                }
                actorStatsScroll.visibility = View.VISIBLE
            }
            if (info.biography.isNotBlank()) {
                tvActorBio.text = info.biography
                tvActorBio.visibility = View.VISIBLE
            }
        }
    }

    private fun updateActorTabsCounts(credits: List<VodItem>) {
        val mCount = credits.count { !it.isSeries }
        val sCount = credits.count { it.isSeries }
        val lang = SessionManager.getLanguage(this)
        tvActorMoviesTab.text = when (lang) {
            "ar" -> "أفلام • $mCount"
            "fr" -> "Films • $mCount"
            else -> "Movies • $mCount"
        }
        tvActorSeriesTab.text = when (lang) {
            "ar" -> "مسلسلات • $sCount"
            "fr" -> "Séries • $sCount"
            else -> "Series • $sCount"
        }
    }

    private fun refreshActorOverlayGrid(restoreScrollPos: Int = 0) {
        val filtered = when (currentActorFilterMode) {
            "MOVIES" -> currentActorCreditsList.filter { !it.isSeries }
            "SERIES" -> currentActorCreditsList.filter { it.isSeries }
            else -> currentActorCreditsList
        }
        val sorted = if (currentActorSortByYearDesc) {
            filtered.sortedByDescending { it.year.toIntOrNull() ?: 0 }
        } else {
            filtered.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
        }

        val moviesActive = currentActorFilterMode != "SERIES"
        tvActorMoviesTab.setTextColor(if (moviesActive) "#0B0D12".toColorInt() else "#CBD5E1".toColorInt())
        tvActorMoviesTab.background = if (moviesActive) makeRoundedBg(Color.WHITE, 99f) else null
        tvActorSeriesTab.setTextColor(if (!moviesActive) "#0B0D12".toColorInt() else "#CBD5E1".toColorInt())
        tvActorSeriesTab.background = if (!moviesActive) makeRoundedBg(Color.WHITE, 99f) else null

        rvActorCreditsGrid.adapter = ActorCreditsGridAdapter(
            items = sorted,
            boldFont = fontProductBold,
            regularFont = fontProductRegular
        ) { clickedMovie ->
            val actor = currentActiveActor
            if (actor != null) {
                val firstPos = (rvActorCreditsGrid.layoutManager as? GridLayoutManager)
                    ?.findFirstVisibleItemPosition() ?: 0
                navigationBackStack.addLast(
                    NavHistoryEntry.ActorState(
                        actor = actor,
                        credits = currentActorCreditsList,
                        filterMode = currentActorFilterMode,
                        sortByYearDesc = currentActorSortByYearDesc,
                        firstVisibleGridPos = firstPos
                    )
                )
            }
            actorPageOverlay.visibility = View.GONE
            loadVodItemIntoScreen(clickedMovie, resetScroll = true, animatePageEntry = true)
        }

        if (restoreScrollPos > 0) {
            rvActorCreditsGrid.scrollToPosition(restoreScrollPos)
        }
    }

    private fun restoreActorPageFromState(state: NavHistoryEntry.ActorState) {
        currentActiveActor = state.actor
        currentActorCreditsList = state.credits
        currentActorFilterMode = state.filterMode
        currentActorSortByYearDesc = state.sortByYearDesc

        tvActorPageName.text = state.actor.name
        updateActorFavoriteUi(state.actor.id)
        loadActorLuxuryDetails(state.actor)
        if (state.actor.profileUrl.isNotEmpty()) {
            Glide.with(this)
                .load(state.actor.profileUrl)
                .circleCrop()
                .placeholder(VectorIcons.createPersonAvatarPlaceholder(this))
                .into(ivActorPageAvatar)
        } else {
            ivActorPageAvatar.setImageDrawable(VectorIcons.createPersonAvatarPlaceholder(this))
        }
        actorPageSpinner.visibility = View.GONE
        updateActorTabsCounts(state.credits)
        refreshActorOverlayGrid(restoreScrollPos = state.firstVisibleGridPos)
        actorPageOverlay.animate().cancel()
        actorPageOverlay.alpha = 0f
        actorPageOverlay.translationY = dpF(28f)
        actorPageOverlay.visibility = View.VISIBLE
        actorPageOverlay.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(250L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun closeActorPageOverlayAndRestoreIfNeeded() {
        actorPageOverlay.animate().cancel()
        actorPageOverlay.animate()
            .alpha(0f)
            .translationY(dpF(32f))
            .setDuration(220L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                actorPageOverlay.visibility = View.GONE
                actorPageOverlay.translationY = 0f
            }
            .start()

        val topEntry = navigationBackStack.lastOrNull()
        if (topEntry is NavHistoryEntry.MovieState && topEntry.vod.id == currentVod?.id) {
            val saved = navigationBackStack.removeLast() as NavHistoryEntry.MovieState
            detailsScrollView.post {
                detailsScrollView.scrollTo(0, saved.scrollY)
            }
        }
    }

    private fun renderOverviewWithInlineMore(rawText: String, expanded: Boolean) {
        fullOverviewRawText = rawText.trim()
        val limit = 135
        if (fullOverviewRawText.length <= limit) {
            tvOverviewText.text = fullOverviewRawText
            return
        }
        val lang = SessionManager.getLanguage(this)
        val moreWord = when (lang) {
            "ar" -> "المزيد"
            "fr" -> "Plus"
            else -> "More"
        }
        val lessWord = when (lang) {
            "ar" -> "أقل"
            "fr" -> "Moins"
            else -> "Less"
        }

        if (!expanded) {
            val cutIndex = fullOverviewRawText.lastIndexOf(' ', limit).takeIf { it > 60 } ?: limit
            val shortText = fullOverviewRawText.substring(0, cutIndex).trimEnd('.', ',', ' ')
            val ssb = SpannableStringBuilder(shortText)
            val moreTag = "... $moreWord"
            val start = ssb.length
            ssb.append(moreTag)
            ssb.setSpan(
                ForegroundColorSpan("#FF4D57".toColorInt()),
                start + 3,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            ssb.setSpan(
                StyleSpan(Typeface.BOLD),
                start + 3,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            tvOverviewText.text = ssb
        } else {
            val ssb = SpannableStringBuilder(fullOverviewRawText)
            val lessTag = "  $lessWord"
            val start = ssb.length
            ssb.append(lessTag)
            ssb.setSpan(
                ForegroundColorSpan("#FF4D57".toColorInt()),
                start,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            ssb.setSpan(
                StyleSpan(Typeface.BOLD),
                start,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            tvOverviewText.text = ssb
        }
    }

    private fun toggleOverviewExpansion() {
        if (fullOverviewRawText.length <= 135) return
        isOverviewExpanded = !isOverviewExpanded
        val transition = TransitionSet().apply {
            ordering = TransitionSet.ORDERING_TOGETHER
            addTransition(ChangeBounds())
            addTransition(Fade())
            duration = 260L
            interpolator = DecelerateInterpolator(1.5f)
        }
        TransitionManager.beginDelayedTransition(contentSheetColumn, transition)
        renderOverviewWithInlineMore(fullOverviewRawText, isOverviewExpanded)
    }

    /**
     * Item 13: Reorganizes action buttons smoothly between Showcase mode and Playback mode:
     * - Showcase mode: Play/Continue + Trailer + Party + Compact Download + Mark Watched
     * - Playback mode: Hides Play & Trailer, expands Download with text label, keeps Party + Mark Watched
     */
    private fun applyActionButtonsLayoutForPlaybackMode(inPlayback: Boolean, animate: Boolean) {
        if (isCurrentVodUpcoming) return
        if (animate) {
            runCatching {
                val tr = TransitionSet().apply {
                    ordering = TransitionSet.ORDERING_TOGETHER
                    addTransition(ChangeBounds())
                    addTransition(Fade())
                    duration = 230L
                    interpolator = DecelerateInterpolator(1.4f)
                }
                TransitionManager.beginDelayedTransition(primaryActionsRow, tr)
            }
        }
        if (inPlayback) {
            btnPlayNowMain.visibility = View.GONE
            btnTrailerBox.visibility = View.GONE
            btnWatchPartyBox.visibility = View.VISIBLE
            (btnWatchPartyBox.layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = 0
                weight = 1.0f
                btnWatchPartyBox.layoutParams = this
            }
            (btnDownloadBox.layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = 0
                weight = 1.15f
                btnDownloadBox.layoutParams = this
            }
            tvDownloadExpandedLabel.visibility = if (tvDownloadProgressPct.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        } else {
            btnPlayNowMain.visibility = View.VISIBLE
            btnTrailerBox.visibility = View.VISIBLE
            btnWatchPartyBox.visibility = View.VISIBLE
            (btnWatchPartyBox.layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = 0
                weight = 0.95f
                btnWatchPartyBox.layoutParams = this
            }
            (btnDownloadBox.layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = dp(44)
                weight = 0f
                btnDownloadBox.layoutParams = this
            }
            tvDownloadExpandedLabel.visibility = View.GONE
        }
    }

    private fun localizedPlayOrContinueLabel(hasProgress: Boolean): String {
        val lang = SessionManager.getLanguage(this)
        return if (hasProgress) {
            when (lang) {
                "ar" -> "متابعة"
                "fr" -> "CONTINUER"
                else -> "CONTINUE"
            }
        } else {
            when (lang) {
                "ar" -> "تشغيل"
                "fr" -> "LIRE"
                else -> "PLAY"
            }
        }
    }

    private fun activateInlinePlayerSmoothly() {
        if (isCurrentVodUpcoming) return
        isPlayerModeActive = true
        fullScreenAmbientDrawable.setPlayerModeActive(true)

        applyActionButtonsLayoutForPlaybackMode(inPlayback = true, animate = true)
        vHeroTopSpacer.visibility = View.GONE
        heroTopActionsRow.visibility = View.GONE
        heroBackdropFixedContainer.visibility = View.GONE
        newBadgeRow.visibility = View.GONE

        val pContainer = moviePlayerController.playerContainer
        pContainer.alpha = 1f
        pContainer.translationY = 0f
        pContainer.visibility = View.VISIBLE
        detailsScrollView.smoothScrollTo(0, 0)

        if (resolvedDirectStreams.isNotEmpty()) {
            moviePlayerController.playerView.onResume()
            val activeUrl = resolvedDirectStreams.first().url
            val activeLabel = resolvedDirectStreams.first().label
            if (playerEngine.player != null) {
                val readyNow = playerEngine.attachPlayerViewAndResume(moviePlayerController.playerView)
                moviePlayerController.setLoadingState(!readyNow)
                moviePlayerController.updatePlayPauseVectorIcon(true)
                if (!readyNow) {
                    moviePlayerController.showStreamStageTelemetry(
                        telemetryTr("جاري تشغيل $activeLabel...", "Démarrage de $activeLabel...", "Starting $activeLabel...")
                    )
                    startPlaybackFirstFrameWatchdog(extractionSessionToken, currentProviderIndex, activeUrl)
                }
            } else {
                moviePlayerController.setLoadingState(true)
                moviePlayerController.showStreamStageTelemetry(
                    telemetryTr("جاري تشغيل $activeLabel...", "Démarrage de $activeLabel...", "Starting $activeLabel...")
                )
                playerEngine.playSources(
                    moviePlayerController.playerView,
                    resolvedDirectStreams.toList(),
                    0,
                    pendingResumePositionMs,
                    autoPlay = true
                )
                startPlaybackFirstFrameWatchdog(extractionSessionToken, currentProviderIndex, activeUrl)
            }
        } else {
            ensureSnifferReady()
            moviePlayerController.setLoadingState(true)
            val activeSrvLabel = providerTargets.getOrNull(currentProviderIndex)?.label ?: "REYZO Multi"
            moviePlayerController.showStreamStageTelemetry(
                telemetryTr("جاري الاتصال بـ $activeSrvLabel...", "Connexion à $activeSrvLabel...", "Connecting to $activeSrvLabel...")
            )
            val vod = currentVod ?: return
            if (streamFetchJob?.isActive == true || snifferTimeoutJob?.isActive == true || snifferGraceLaunchJob?.isActive == true) {
                return
            }
            if (providerTargets.isEmpty()) {
                startStreamExtractionForEpisodeOrMovie(vod, selectedSeason, selectedEpisode, runWebViewNow = true)
            } else {
                loadProviderInHeadlessSniffer(currentProviderIndex, allowParallelRace = true)
            }
        }
    }

    private fun switchToPosterShowcaseMode(saveCurrentPlayerPos: Boolean, animateTransition: Boolean) {
        if (saveCurrentPlayerPos && isPlayerModeActive) {
            playerEngine.player?.let { exo ->
                if (exo.currentPosition > 1000L && exo.duration > 0L) {
                    pendingResumePositionMs = exo.currentPosition
                    currentVod?.let { v ->
                        SessionManager.saveWatchProgress(this, v, exo.currentPosition, exo.duration)
                    }
                }
            }
        }
        isPlayerModeActive = false
        playerEngine.pause()
        moviePlayerController.updatePlayPauseVectorIcon(false)
        fullScreenAmbientDrawable.setPlayerModeActive(false)

        val pContainer = moviePlayerController.playerContainer
        pContainer.visibility = View.GONE
        vHeroTopSpacer.visibility = View.VISIBLE

        if (isCurrentVodUpcoming) {
            primaryActionsRow.visibility = View.GONE
            btnPlayNowMain.visibility = View.GONE
        } else {
            primaryActionsRow.visibility = View.VISIBLE
            applyActionButtonsLayoutForPlaybackMode(inPlayback = false, animate = animateTransition)
            tvPlayNowBtnLabel.text = localizedPlayOrContinueLabel(pendingResumePositionMs > 15_000L)
        }
        currentVod?.let { updateWatchProgressUi(it) }
        refreshNewBadgeRowVisibility()

        heroBackdropFixedContainer.animate().cancel()
        heroTopActionsRow.animate().cancel()
        ivHeroBackdrop.alpha = 1f

        if (animateTransition) {
            heroBackdropFixedContainer.alpha = 0f
            heroBackdropFixedContainer.scaleX = 1.03f
            heroBackdropFixedContainer.scaleY = 1.03f
            heroBackdropFixedContainer.visibility = View.VISIBLE
            heroBackdropFixedContainer.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(240L)
                .setInterpolator(DecelerateInterpolator())
                .start()

            heroTopActionsRow.alpha = 0f
            heroTopActionsRow.visibility = View.VISIBLE
            heroTopActionsRow.animate()
                .alpha(1f)
                .setDuration(220L)
                .start()
        } else {
            heroBackdropFixedContainer.alpha = 1f
            heroBackdropFixedContainer.scaleX = 1f
            heroBackdropFixedContainer.scaleY = 1f
            heroBackdropFixedContainer.visibility = View.VISIBLE
            heroTopActionsRow.alpha = 1f
            heroTopActionsRow.visibility = View.VISIBLE
        }

        detailsScrollView.smoothScrollTo(0, 0)
    }

    private fun currentDownloadKey(): String {
        val vod = currentVod ?: return ""
        return com.primeott.app.presentation.player.MovieDownloadManager.buildDownloadKey(
            vod.id,
            vod.isSeries,
            selectedSeason,
            selectedEpisode
        )
    }

    private fun observeActiveDownloadState() {
        lifecycleScope.launch {
            com.primeott.app.presentation.player.MovieDownloadManager.activeDownloads.collect { map ->
                val key = currentDownloadKey()
                if (key.isNotEmpty()) {
                    refreshDownloadButtonVisualState(map[key])
                }
            }
        }
    }

    private fun refreshDownloadButtonVisualState(
        activeState: com.primeott.app.presentation.player.ActiveDownloadState? = null
    ) {
        if (!this::ivDownloadIcon.isInitialized || !this::tvDownloadProgressPct.isInitialized) return
        val key = currentDownloadKey()
        val state = activeState ?: com.primeott.app.presentation.player.MovieDownloadManager.getStateForKey(key)
        val vod = currentVod
        val savedRec = if (vod != null) {
            SessionManager.findDownloadedMovie(this, vod.id, vod.isSeries, selectedSeason, selectedEpisode)
                ?.takeIf { com.primeott.app.presentation.player.MovieDownloadManager.isRecordPlayable(this, it) }
        } else null

        when {
            state != null && (
                state.status == com.primeott.app.presentation.player.DownloadStatus.PREPARING ||
                    state.status == com.primeott.app.presentation.player.DownloadStatus.DOWNLOADING ||
                    state.status == com.primeott.app.presentation.player.DownloadStatus.PAUSED ||
                    state.status == com.primeott.app.presentation.player.DownloadStatus.MERGING ||
                    (state.status == com.primeott.app.presentation.player.DownloadStatus.FAILED &&
                        com.primeott.app.presentation.player.MovieDownloadManager.canResume(key))
                ) -> {
                ivDownloadIcon.visibility = View.GONE
                tvDownloadProgressPct.visibility = View.VISIBLE
                tvDownloadProgressPct.text = when (state.status) {
                    com.primeott.app.presentation.player.DownloadStatus.PREPARING -> "..."
                    com.primeott.app.presentation.player.DownloadStatus.PAUSED -> "|| ${state.progressPercent}%"
                    else -> "${state.progressPercent}%"
                }
            }
            savedRec != null || state?.status == com.primeott.app.presentation.player.DownloadStatus.COMPLETED -> {
                tvDownloadProgressPct.visibility = View.GONE
                ivDownloadIcon.visibility = View.VISIBLE
                ivDownloadIcon.setColorFilter("#10B981".toColorInt())
            }
            else -> {
                tvDownloadProgressPct.visibility = View.GONE
                ivDownloadIcon.visibility = View.VISIBLE
                ivDownloadIcon.setColorFilter("#16181E".toColorInt())
            }
        }
    }

    private fun playDownloadedLocalVideo(
        localUriOrPath: String,
        qualityLabel: String,
        localSubtitlePath: String = ""
    ) {
        currentVod ?: return
        stopAllSniffersSafely()
        hasLockedPrimaryStream = true
        val offlineSource = StreamSource(
            label = "Offline • $qualityLabel",
            url = localUriOrPath,
            isDirectStream = true
        )
        resolvedDirectStreams.clear()
        resolvedDirectStreams.add(offlineSource)
        moviePlayerController.setServerBadgeLabel("Offline")
        if (!isPlayerModeActive) {
            activateInlinePlayerSmoothly()
        }
        playerEngine.playSources(
            moviePlayerController.playerView,
            listOf(offlineSource),
            0,
            pendingResumePositionMs,
            autoPlay = true
        )
        if (localSubtitlePath.isNotBlank()) {
            val subFile = java.io.File(localSubtitlePath)
            if (subFile.exists() && subFile.length() > 32L) {
                moviePlayerController.loadExternalSubtitleFromUri(Uri.fromFile(subFile))
            }
        }
        Toast.makeText(this, getString(R.string.dl_playing_offline), Toast.LENGTH_SHORT).show()
    }

    private fun handleDirectMovieDownload() {
        val vod = currentVod ?: return
        com.primeott.app.presentation.player.MovieDownloadManager.restorePersistedTasks(this)
        val key = currentDownloadKey()
        val activeState = com.primeott.app.presentation.player.MovieDownloadManager.getStateForKey(key)

        // 1) إذا كان الفيلم قيد التحميل أو متوقف مؤقتاً أو قابل للاستئناف، نفتح نافذة التقدم والتحكم (إيقاف/استئناف/إلغاء)
        if (activeState != null && (
                activeState.status == com.primeott.app.presentation.player.DownloadStatus.PREPARING ||
                    activeState.status == com.primeott.app.presentation.player.DownloadStatus.DOWNLOADING ||
                    activeState.status == com.primeott.app.presentation.player.DownloadStatus.PAUSED ||
                    activeState.status == com.primeott.app.presentation.player.DownloadStatus.MERGING ||
                    (activeState.status == com.primeott.app.presentation.player.DownloadStatus.FAILED &&
                        com.primeott.app.presentation.player.MovieDownloadManager.canResume(key))
                )
        ) {
            showActiveDownloadProgressSheet(key)
            return
        }

        // 2) إذا كان محمّلاً مسبقاً على الجهاز، نعرض خيار التشغيل الفوري بدون إنترنت أو فتح صفحة التحميلات أو الحذف
        val savedRecord = SessionManager.findDownloadedMovie(this, vod.id, vod.isSeries, selectedSeason, selectedEpisode)
            ?.takeIf { com.primeott.app.presentation.player.MovieDownloadManager.isRecordPlayable(this, it) }
        if (savedRecord != null) {
            showDownloadedOptionsSheet(savedRecord)
            return
        }

        // 3) بدء تجهيز روابط وجودات التحميل الحقيقية بواجهة Netflix الداكنة المدخّنة
        openDownloadQualityPickerFlow(vod)
    }

    private fun dlTr(ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(this)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    private fun makeDownloadSheetContainer(widthPx: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = com.primeott.app.presentation.common.CineMaxGlass.glassBarDrawable(this@ContentDetailActivity, 28f)
        com.primeott.app.presentation.common.CineMaxUiKit.clipRounded(this, 28f)
        setPadding(dp(20), dp(18), dp(20), dp(18))
        layoutParams = ViewGroup.LayoutParams(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun makeSheetPosterHeader(posterUrl: String, title: String, subtitle: String): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor("#1A1820".toColorInt())
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat())
                }
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(72)).apply { marginEnd = dp(13) }
        }
        if (posterUrl.isNotBlank()) {
            val f = java.io.File(posterUrl)
            if (f.exists()) Glide.with(this).load(f).centerCrop().into(iv)
            else Glide.with(this).load(posterUrl).centerCrop().into(iv)
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 16f
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = fontProductBold
        })
        col.addView(TextView(this).apply {
            text = subtitle
            setTextColor("#94A3B8".toColorInt())
            textSize = 12f
            typeface = fontProductRegular
            setPadding(0, dp(3), 0, 0)
        })
        row.addView(iv)
        row.addView(col)
        return row
    }

    private fun showActiveDownloadProgressSheet(downloadKey: String) {
        val cm = com.primeott.app.presentation.common.CineMaxColors
        val cu = com.primeott.app.presentation.common.CineMaxUiKit
        val (dialog, root) = cu.createCineMaxBottomSheet(
            context = this,
            cornerRadiusDp = 34f,
            scrollable = false,
            pinnedDoneLabel = dlTr("تم", "Terminé", "Done")
        )
        val vod = currentVod

        val headerSub = dlTr("جاري التحميل للمشاهدة بدون إنترنت", "Téléchargement hors ligne", "Downloading for offline playback")
        root.addView(makeSheetPosterHeader(vod?.posterUrl.orEmpty(), vod?.title ?: getString(R.string.dl_downloading_title), headerSub))

        val tvStatus = TextView(this).apply {
            setTextColor(cm.TextSecondary)
            textSize = 12.5f
            typeface = fontProductBold
            setPadding(0, 0, 0, dp(10))
        }
        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(cm.accentPrimary)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(cm.ProgressTrack)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)).apply {
                bottomMargin = dp(16)
            }
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        val btnPauseResume = TextView(this).apply {
            text = dlTr("إيقاف مؤقت", "Pause", "Pause")
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontProductBold
            gravity = Gravity.CENTER
            background = makeRoundedBg(cm.accentPrimary, 14f, cm.alpha(cm.accentBright, 0.55f), 1f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                val cur = com.primeott.app.presentation.player.MovieDownloadManager.getStateForKey(downloadKey)
                val stopped = cur?.status == com.primeott.app.presentation.player.DownloadStatus.PAUSED ||
                    cur?.status == com.primeott.app.presentation.player.DownloadStatus.FAILED
                if (stopped) {
                    val ok = com.primeott.app.presentation.player.MovieDownloadManager.resumeDownload(this@ContentDetailActivity, downloadKey)
                    if (!ok) {
                        dialog.dismiss()
                        currentVod?.let { openDownloadQualityPickerFlow(it) }
                    }
                } else {
                    com.primeott.app.presentation.player.MovieDownloadManager.pauseDownload(this@ContentDetailActivity, downloadKey)
                }
            }
        }
        val btnCancelDl = TextView(this).apply {
            text = getString(R.string.dl_cancel_btn)
            setTextColor(cm.BadgeDangerText)
            textSize = 13f
            typeface = fontProductBold
            gravity = Gravity.CENTER
            background = makeRoundedBg(cm.BadgeDangerBg, 14f, cm.BadgeDangerBorder, 1f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f)
            setOnClickListener {
                com.primeott.app.presentation.player.MovieDownloadManager.cancelDownload(this@ContentDetailActivity, downloadKey)
                dialog.dismiss()
            }
        }
        btnRow.addView(btnPauseResume)
        btnRow.addView(btnCancelDl)

        val btnOpenCenter = cu.makeButton(
            context = this,
            label = dlTr("فتح مركز التحميلات", "Ouvrir mes téléchargements", "Open Downloads Center"),
            primary = false,
            heightDp = 46
        ) {
            dialog.dismiss()
            startActivity(com.primeott.app.presentation.downloads.DownloadsActivity.createIntent(this@ContentDetailActivity))
        }

        root.addView(tvStatus)
        root.addView(progressBar)
        root.addView(btnRow)
        root.addView(btnOpenCenter)

        val collectJob = lifecycleScope.launch {
            com.primeott.app.presentation.player.MovieDownloadManager.activeDownloads.collect { map ->
                val st = map[downloadKey]
                if (st == null || st.status == com.primeott.app.presentation.player.DownloadStatus.CANCELED) {
                    if (dialog.isShowing) dialog.dismiss()
                    return@collect
                }
                val isPaused = st.status == com.primeott.app.presentation.player.DownloadStatus.PAUSED
                val isFailed = st.status == com.primeott.app.presentation.player.DownloadStatus.FAILED
                val isMerging = st.status == com.primeott.app.presentation.player.DownloadStatus.MERGING
                val isStopped = isPaused || isFailed

                progressBar.isIndeterminate = st.status == com.primeott.app.presentation.player.DownloadStatus.PREPARING && st.progressPercent <= 0
                progressBar.progress = st.progressPercent
                progressBar.progressTintList = android.content.res.ColorStateList.valueOf(
                    when {
                        isPaused -> cm.NoticeMaintenanceColor
                        isFailed -> cm.NoticeAlertColor
                        else -> cm.accentPrimary
                    }
                )

                val bytesInfo = if (st.downloadedBytes > 0L) {
                    val dlStr = com.primeott.app.presentation.player.MovieDownloadManager.formatBytes(st.downloadedBytes)
                    val totStr = if (st.totalBytes > 0L) " / ${com.primeott.app.presentation.player.MovieDownloadManager.formatBytes(st.totalBytes)}" else ""
                    val spd = if (!isStopped) com.primeott.app.presentation.player.MovieDownloadManager.formatSpeed(st.speedBytesPerSec) else ""
                    val spdPart = if (spd.isNotBlank()) "  •  $spd" else ""
                    "  •  $dlStr$totStr$spdPart"
                } else ""

                tvStatus.text = when {
                    isPaused -> dlTr(
                        "متوقف مؤقتاً  •  ${st.progressPercent}%$bytesInfo",
                        "En pause  •  ${st.progressPercent}%$bytesInfo",
                        "Paused  •  ${st.progressPercent}%$bytesInfo"
                    )
                    isFailed -> dlTr(
                        "انقطع عند ${st.progressPercent}%$bytesInfo — اضغط استئناف",
                        "Interrompu à ${st.progressPercent}%$bytesInfo — Reprendre",
                        "Interrupted at ${st.progressPercent}%$bytesInfo — Tap Resume"
                    )
                    else -> "${st.qualityLabel}  •  ${st.progressPercent}%$bytesInfo"
                }

                btnPauseResume.visibility = if (isMerging) View.GONE else View.VISIBLE
                btnPauseResume.text = if (isStopped) {
                    dlTr("استئناف التحميل", "Reprendre", "Resume")
                } else {
                    dlTr("إيقاف مؤقت", "Pause", "Pause")
                }
                btnPauseResume.background = if (isStopped) {
                    makeRoundedBg(cm.accentPrimary, 14f, cm.alpha(cm.accentBright, 0.55f), 1f)
                } else {
                    makeRoundedBg("#1FFFFFFF".toColorInt(), 14f, "#2EFFFFFF".toColorInt(), 1f)
                }

                if (st.status == com.primeott.app.presentation.player.DownloadStatus.COMPLETED) {
                    Toast.makeText(this@ContentDetailActivity, getString(R.string.dl_completed_saved), Toast.LENGTH_LONG).show()
                    if (dialog.isShowing) dialog.dismiss()
                }
            }
        }
        dialog.setOnDismissListener { collectJob.cancel() }
        dialog.show()
    }

    private fun showDownloadedOptionsSheet(record: com.primeott.app.data.remote.DownloadedVodRecord) {
        val cm = com.primeott.app.presentation.common.CineMaxColors
        val cu = com.primeott.app.presentation.common.CineMaxUiKit
        val (dialog, root) = cu.createCineMaxBottomSheet(
            context = this,
            cornerRadiusDp = 34f,
            scrollable = false,
            pinnedDoneLabel = dlTr("تم", "Terminé", "Done")
        )

        val subNote = if (record.localSubtitlePath.isNotBlank() && java.io.File(record.localSubtitlePath).exists()) "  •  CC" else ""
        val metaLine = "${record.qualityLabel}  •  ${com.primeott.app.presentation.player.MovieDownloadManager.formatBytes(record.fileSizeBytes)}$subNote"
        root.addView(makeSheetPosterHeader(record.localPosterPath.ifBlank { record.posterUrl }, record.title, metaLine))

        fun addActionBtn(
            label: String,
            iconRes: Int?,
            primary: Boolean = false,
            destructive: Boolean = false,
            onClick: () -> Unit
        ) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = when {
                    primary -> makeRoundedBg(cm.accentPrimary, 16f, cm.alpha(cm.accentBright, 0.55f), 1f)
                    destructive -> makeRoundedBg(cm.BadgeDangerBg, 16f, cm.BadgeDangerBorder, 1f)
                    else -> makeRoundedBg(cm.UnselectedCardFill, 16f, cm.UnselectedBorderColor, 1f)
                }
                setPadding(dp(14), dp(13), dp(14), dp(13))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    dialog.dismiss()
                    onClick()
                }
            }
            if (iconRes != null) {
                row.addView(ImageView(this).apply {
                    setImageResource(iconRes)
                    setColorFilter(if (destructive) cm.BadgeDangerText else Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
                })
            }
            row.addView(TextView(this).apply {
                text = label
                setTextColor(if (destructive) cm.BadgeDangerText else Color.WHITE)
                textSize = 14f
                typeface = fontProductBold
            })
            root.addView(row)
        }

        addActionBtn(getString(R.string.dl_play_offline), R.drawable.ic_ui_play_filled, primary = true) {
            val uri = com.primeott.app.presentation.player.MovieDownloadManager.getPlayableUriForRecord(this, record)
            if (uri != null) playDownloadedLocalVideo(uri, record.qualityLabel, record.localSubtitlePath)
        }
        addActionBtn(dlTr("فتح صفحة التحميلات", "Ouvrir mes téléchargements", "Open Downloads Page"), R.drawable.ic_cm_download) {
            startActivity(com.primeott.app.presentation.downloads.DownloadsActivity.createIntent(this))
        }
        addActionBtn(getString(R.string.dl_redownload_other), null) {
            currentVod?.let { openDownloadQualityPickerFlow(it) }
        }
        addActionBtn(getString(R.string.common_delete), R.drawable.ic_ui_trash, destructive = true) {
            com.primeott.app.presentation.player.MovieDownloadManager.deleteDownloadedRecord(this, record)
            refreshDownloadButtonVisualState(null)
            Toast.makeText(this, getString(R.string.dl_deleted_ok), Toast.LENGTH_SHORT).show()
        }

        dialog.show()
    }

    private fun openDownloadQualityPickerFlow(vod: VodItem) {
        val cm = com.primeott.app.presentation.common.CineMaxColors
        val cu = com.primeott.app.presentation.common.CineMaxUiKit
        val (dialog, root) = cu.createCineMaxBottomSheet(
            context = this,
            cornerRadiusDp = 34f,
            scrollable = true,
            pinnedDoneLabel = dlTr("إغلاق", "Fermer", "Close")
        )

        val epSuffix = if (vod.isSeries) " • S${selectedSeason}E${selectedEpisode}" else ""
        root.addView(
            makeSheetPosterHeader(
                vod.posterUrl,
                "${vod.title}$epSuffix",
                getString(R.string.dl_select_quality_title)
            )
        )

        // Subtle offline subtitle bundling notice
        val prefSub = com.primeott.app.data.local.UserPreferencesManager.getPreferredSubtitleLang(this)
        if (!prefSub.equals("off", ignoreCase = true)) {
            val subInfoRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeRoundedBg("#1A10B981".toColorInt(), 14f, "#4410B981".toColorInt(), 1f)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            }
            subInfoRow.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_cm_subtitles)
                setColorFilter("#34D399".toColorInt())
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
            })
            subInfoRow.addView(TextView(this).apply {
                text = dlTr(
                    "سيتم حفظ الترجمة المفضلة مع الفيديو تلقائياً للمشاهدة بدون إنترنت",
                    "Les sous-titres préférés seront enregistrés automatiquement hors ligne",
                    "Preferred subtitles will be bundled automatically for offline viewing"
                )
                setTextColor("#A7F3D0".toColorInt())
                textSize = 11.5f
                typeface = fontProductRegular
            })
            root.addView(subInfoRow)
        }

        val tvSub = TextView(this).apply {
            text = getString(R.string.dl_preparing)
            setTextColor(cm.TextMuted)
            textSize = 12f
            typeface = fontProductRegular
            setPadding(0, 0, 0, dp(10))
        }
        root.addView(tvSub)

        val optionsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val spinner = ProgressBar(this).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(cm.accentPrimary)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                topMargin = dp(8)
                bottomMargin = dp(14)
            }
        }
        optionsCol.addView(spinner)
        root.addView(optionsCol)

        dialog.show()

        var fetchJob: Job? = null

        fun runQualityLookup() {
            fetchJob?.cancel()
            optionsCol.removeAllViews()
            optionsCol.addView(spinner)
            tvSub.text = dlTr(
                "جاري استخراج أفضل السيرفرات والجودات المتاحة...",
                "Recherche des meilleurs serveurs et qualités...",
                "Finding fastest servers & available qualities..."
            )

            fetchJob = lifecycleScope.launch {
                val triedUrls = HashSet<String>()
                var resolvedSource: StreamSource? = null
                var resolvedQualities: List<com.primeott.app.presentation.player.DownloadQualityOption> = emptyList()

                suspend fun tryInspectCandidate(candidate: StreamSource): Boolean {
                    val clean = candidate.url.substringBefore("|Referer=").trim()
                    if (clean.isBlank() || !triedUrls.add(clean)) return false
                    val headers = playerEngine.getActiveStreamHeaders()
                    val durationMs = playerEngine.player?.duration?.takeIf { it > 0L } ?: 0L
                    val opts = runCatching {
                        com.primeott.app.presentation.player.MovieDownloadManager.inspectDownloadQualities(
                            candidate,
                            headers,
                            durationMs
                        )
                    }.getOrDefault(emptyList())
                    if (opts.isNotEmpty()) {
                        resolvedSource = candidate
                        resolvedQualities = opts
                        return true
                    }
                    return false
                }

                // 1) Instant 0ms check of active player stream & cached/resolved streams
                val initialCandidates = buildList {
                    playerEngine.getActiveStreamSource()?.let { add(it) }
                    addAll(resolvedDirectStreams)
                    com.primeott.app.data.repository.PrimeVodExtractor.getCachedDirectStream(
                        vod.id, vod.isSeries, selectedSeason, selectedEpisode
                    )?.let { add(it) }
                }.filter { isLikelyPlayableStreamUrl(it.url) }

                for (cand in initialCandidates) {
                    if (tryInspectCandidate(cand)) break
                }

                // 2) Parallel fast direct panel/extractor + immediate headless WebView sniffer cycling (up to 4 servers)
                if (resolvedQualities.isEmpty()) {
                    var fastCallbackSrc: StreamSource? = null
                    val fastExtractJob = launch {
                        runCatching {
                            val sel = com.primeott.app.data.repository.PrimeVodExtractor.fetchSmartPanelSelection(
                                tmdbId = vod.id,
                                imdbId = fullDetails?.imdbId.orEmpty(),
                                title = vod.title,
                                isSeries = vod.isSeries,
                                season = selectedSeason,
                                episode = selectedEpisode,
                                onFastestDirectReady = { _, src ->
                                    if (fastCallbackSrc == null && isLikelyPlayableStreamUrl(src.url)) {
                                        fastCallbackSrc = src
                                        if (resolvedDirectStreams.none { it.url == src.url }) {
                                            resolvedDirectStreams.add(0, src)
                                        }
                                    }
                                }
                            )
                            if (providerTargets.isEmpty() && sel.servers.isNotEmpty()) {
                                providerTargets = sel.servers
                            }
                            sel.servers.firstOrNull { it.isDirectStream && isLikelyPlayableStreamUrl(it.url) }?.let { ds ->
                                if (fastCallbackSrc == null) fastCallbackSrc = ds
                                if (resolvedDirectStreams.none { it.url == ds.url }) {
                                    resolvedDirectStreams.add(0, ds)
                                }
                            }
                        }
                    }

                    // Give direct API 1.2s head-start before firing headless WebView sniffer
                    repeat(6) {
                        val cand = fastCallbackSrc
                            ?: playerEngine.getActiveStreamSource()?.takeIf { isLikelyPlayableStreamUrl(it.url) }
                            ?: resolvedDirectStreams.firstOrNull { isLikelyPlayableStreamUrl(it.url) }
                        if (cand != null && tryInspectCandidate(cand)) return@repeat
                        delay(200L)
                    }

                    if (resolvedQualities.isEmpty()) {
                        ensureSnifferReady()
                        if (providerTargets.isNotEmpty()) {
                            loadProviderInHeadlessSniffer(currentProviderIndex)
                        } else {
                            startStreamExtractionForEpisodeOrMovie(vod, selectedSeason, selectedEpisode, runWebViewNow = true)
                        }

                        var nextServerAttempt = 1
                        // Up to 18s smoothly probing up to 4 servers so qualities reliably load on 1st tap!
                        repeat(72) { tick ->
                            if (resolvedQualities.isNotEmpty()) return@repeat
                            val freshCandidates = buildList {
                                fastCallbackSrc?.let { add(it) }
                                playerEngine.getActiveStreamSource()?.let { add(it) }
                                addAll(resolvedDirectStreams)
                            }.filter { isLikelyPlayableStreamUrl(it.url) }

                            for (cand in freshCandidates) {
                                if (tryInspectCandidate(cand)) return@repeat
                            }

                            if ((tick == 18 || tick == 36 || tick == 54) && providerTargets.size > 1) {
                                val nextIdx = (currentProviderIndex + nextServerAttempt) % providerTargets.size
                                nextServerAttempt++
                                val srvNum = nextServerAttempt.coerceAtMost(providerTargets.size)
                                if (dialog.isShowing) {
                                    tvSub.text = dlTr(
                                        "جاري فحص السيرفر البديل ($srvNum)...",
                                        "Vérification du serveur ($srvNum)...",
                                        "Checking backup server ($srvNum)..."
                                    )
                                }
                                loadProviderInHeadlessSniffer(nextIdx)
                            }
                            delay(250L)
                        }
                    }
                    fastExtractJob.cancel()
                }

                if (!dialog.isShowing || isDestroyed || isFinishing) return@launch

                val finalSource = resolvedSource
                val qualities = resolvedQualities
                if (finalSource == null || qualities.isEmpty()) {
                    optionsCol.removeAllViews()
                    tvSub.text = dlTr(
                        "تعذّر استخراج الجودات حالياً — اضغط إعادة المحاولة",
                        "Impossible de charger les qualités — réessayez",
                        "Could not extract qualities right now — tap Retry"
                    )
                    optionsCol.addView(TextView(this@ContentDetailActivity).apply {
                        text = dlTr("إعادة المحاولة", "Réessayer", "Try Again")
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        typeface = fontProductBold
                        gravity = Gravity.CENTER
                        background = makeRoundedBg("#E50914".toColorInt(), 13f, "#88FF5C66".toColorInt(), 1f)
                        setPadding(dp(20), dp(12), dp(20), dp(12))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(4) }
                        setOnClickListener { runQualityLookup() }
                    })
                    return@launch
                }

                val headers = playerEngine.getActiveStreamHeaders()
                optionsCol.removeAllViews()
                tvSub.text = dlTr(
                    "اختر الجودة للتحميل عبر ${finalSource.label}",
                    "Choisissez la qualité via ${finalSource.label}",
                    "Choose quality via ${finalSource.label}"
                )

                qualities.forEachIndexed { idx, opt ->
                    val isTop = idx == 0
                    val row = LinearLayout(this@ContentDetailActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = com.primeott.app.presentation.common.CineMaxUiKit.makeOptionCardDrawable(
                            this@ContentDetailActivity,
                            isTop,
                            20f
                        )
                        setPadding(dp(14), dp(14), dp(14), dp(14))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(10) }
                    }
                    row.addView(ImageView(this@ContentDetailActivity).apply {
                        setImageResource(R.drawable.ic_ui_download_cinema)
                        setColorFilter(
                            if (isTop) com.primeott.app.presentation.common.CineMaxColors.accentPrimary
                            else com.primeott.app.presentation.common.CineMaxColors.TextPrimary
                        )
                        layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(11) }
                    })
                    row.addView(TextView(this@ContentDetailActivity).apply {
                        text = opt.label
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        typeface = fontProductBold
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    if (opt.estimatedSizeText.isNotBlank()) {
                        row.addView(TextView(this@ContentDetailActivity).apply {
                            text = opt.estimatedSizeText
                            setTextColor("#CBD5E1".toColorInt())
                            textSize = 11.5f
                            typeface = fontProductRegular
                        })
                    }
                    row.setOnClickListener {
                        dialog.dismiss()
                        val startedKey = com.primeott.app.presentation.player.MovieDownloadManager.startDownload(
                            context = this@ContentDetailActivity,
                            vod = vod,
                            season = selectedSeason,
                            episode = selectedEpisode,
                            option = opt,
                            source = finalSource,
                            extraHeaders = headers
                        )
                        Toast.makeText(
                            this@ContentDetailActivity,
                            getString(R.string.dl_started_toast),
                            Toast.LENGTH_SHORT
                        ).show()
                        showActiveDownloadProgressSheet(startedKey)
                    }
                    com.primeott.app.presentation.common.AnimUtils.attachPressBounce(row)
                    optionsCol.addView(row)
                }

                // Bottom utility row: Open Downloads Center + Copy Direct Link
                val utilRow = LinearLayout(this@ContentDetailActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(6) }
                }
                val btnCenter = TextView(this@ContentDetailActivity).apply {
                    text = dlTr("صفحة التحميلات", "Mes téléchargements", "My Downloads")
                    setTextColor("#E2E8F0".toColorInt())
                    textSize = 12.5f
                    typeface = fontProductBold
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(9), dp(12), dp(6))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        dialog.dismiss()
                        startActivity(com.primeott.app.presentation.downloads.DownloadsActivity.createIntent(this@ContentDetailActivity))
                    }
                }
                val btnCopy = TextView(this@ContentDetailActivity).apply {
                    text = getString(R.string.dl_copy_link)
                    setTextColor("#93C5FD".toColorInt())
                    textSize = 12.5f
                    typeface = fontProductBold
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(9), dp(12), dp(6))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        val cb = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("Reyzo TV Stream", finalSource.url))
                        Toast.makeText(this@ContentDetailActivity, getString(R.string.dl_link_copied), Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                }
                utilRow.addView(btnCenter)
                utilRow.addView(btnCopy)
                optionsCol.addView(utilRow)
            }
        }

        dialog.setOnDismissListener { fetchJob?.cancel() }
        runQualityLookup()
    }

    private fun isLikelyPlayableStreamUrl(rawUrl: String): Boolean {
        val lower = rawUrl.lowercase(Locale.ROOT)
        val decoded = runCatching { Uri.decode(lower) }.getOrDefault(lower)
        if (AD_BLOCK_KEYWORDS.any { decoded.contains(it) }) return false
        if (decoded.contains("netnaija.film/wp-content") ||
            decoded.contains("promo") ||
            decoded.contains("trailer") ||
            decoded.contains("preview.mp4") ||
            decoded.contains("sample.mp4") ||
            decoded.contains("/240p/") ||
            decoded.contains("_240p.") ||
            decoded.contains("/360p/") ||
            decoded.contains("_360p.") ||
            decoded.contains("/subs/") ||
            decoded.contains("subtitles") ||
            decoded.contains("captions") ||
            decoded.contains("storyboard") ||
            decoded.contains("thumbnails") ||
            Regex("([/_.-])(audio|aud)([/_.-]|\\.)").containsMatchIn(decoded)
        ) {
            return false
        }
        val cleanPath = lower.substringBefore("?").substringBefore("#")
        val forbiddenExts = listOf(
            ".js", ".css", ".png", ".jpg", ".jpeg", ".webp", ".svg", ".gif",
            ".woff", ".woff2", ".ttf", ".ico", ".json", ".xml", ".html", ".htm",
            ".php", ".vtt", ".srt", ".ass", ".wasm", ".ts", ".m4s", ".key"
        )
        if (forbiddenExts.any { cleanPath.endsWith(it) }) return false

        val innerTarget = decoded.substringAfter("url=", decoded).substringBefore("&")
        if (forbiddenExts.any { innerTarget.endsWith(it) }) return false

        return cleanPath.endsWith(".m3u8") ||
                decoded.contains(".m3u8") ||
                cleanPath.endsWith(".mp4") ||
                decoded.contains(".mp4?") ||
                Regex(".*/playlist/\\d+.*").containsMatchIn(decoded) ||
                decoded.contains("master.txt") ||
                decoded.contains("index.txt") ||
                decoded.contains("m3u8-proxy") ||
                decoded.contains("mime=video") ||
                cleanPath.endsWith(".mpd")
    }

    private fun isFastBlockedStaticAsset(lowerUrl: String): Boolean {
        val clean = lowerUrl.substringBefore("?").substringBefore("#")
        return clean.endsWith(".woff") ||
                clean.endsWith(".woff2") ||
                clean.endsWith(".ttf") ||
                clean.endsWith(".otf") ||
                clean.endsWith(".png") ||
                clean.endsWith(".jpg") ||
                clean.endsWith(".jpeg") ||
                clean.endsWith(".webp") ||
                clean.endsWith(".gif") ||
                clean.endsWith(".svg") ||
                clean.endsWith(".ico") ||
                clean.endsWith(".ts") ||
                clean.endsWith(".m4s") ||
                clean.endsWith(".mp3") ||
                clean.endsWith(".aac") ||
                lowerUrl.contains("fonts.googleapis.com") ||
                lowerUrl.contains("fonts.gstatic.com")
    }

    private fun buildFastSnifferHookJs(bridgeName: String): String = """
        (function() {
            if (window.__primeHooked) return;
            window.__primeHooked = true;
            try {
                Object.defineProperty(document, 'hidden', { get: function() { return false; } });
                Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; } });
            } catch(e) {}

            function reportUrl(u, isVerifiedHls) {
                if (!u || typeof u !== 'string') return;
                if (u.indexOf('blob:') === 0) return;
                if (u.indexOf('//') === 0) u = 'https:' + u;
                if (u.indexOf('http') === 0) {
                    try {
                        if (isVerifiedHls) {
                            window.$bridgeName.onVerifiedHlsCaptured(u, window.location.origin || '', window.location.href || '');
                        } else {
                            window.$bridgeName.onStreamCaptured(u, window.location.origin || '', window.location.href || '');
                        }
                    } catch(e) {}
                }
            }

            try {
                var mediaDesc = Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype, 'src');
                if (mediaDesc && mediaDesc.set) {
                    var origMediaSet = mediaDesc.set;
                    Object.defineProperty(HTMLMediaElement.prototype, 'src', {
                        set: function(val) {
                            if (typeof val === 'string' && val.indexOf('http') === 0) {
                                reportUrl(val, true);
                            }
                            return origMediaSet.call(this, val);
                        },
                        get: mediaDesc.get
                    });
                }
            } catch(e) {}

            var origOpen = XMLHttpRequest.prototype.open;
            var origSend = XMLHttpRequest.prototype.send;
            XMLHttpRequest.prototype.open = function(method, url) {
                this.__reqUrl = url;
                return origOpen.apply(this, arguments);
            };
            XMLHttpRequest.prototype.send = function() {
                this.addEventListener('readystatechange', function() {
                    if (this.readyState === 4 && this.status >= 200 && this.status < 300) {
                        try {
                            if (!this.responseType || this.responseType === 'text') {
                                var fullTxt = (this.responseText || '');
                                var txt = fullTxt.substring(0, 140).trim();
                                if (txt.indexOf('#EXTM3U') === 0 &&
                                    (fullTxt.indexOf('#EXT-X-STREAM-INF') !== -1 || fullTxt.indexOf('#EXTINF') !== -1)) {
                                    var finalUrl = this.responseURL || this.__reqUrl;
                                    var low = (finalUrl || '').toLowerCase();
                                    if (low.indexOf('audio') === -1 && low.indexOf('sub') === -1 && low.indexOf('vtt') === -1) {
                                        reportUrl(finalUrl, true);
                                    }
                                }
                            }
                        } catch(e) {}
                    }
                });
                return origSend.apply(this, arguments);
            };

            if (window.fetch) {
                var origFetch = window.fetch;
                window.fetch = function(input, init) {
                    var reqUrl = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
                    return origFetch.apply(this, arguments).then(function(res) {
                        try {
                            if (res && res.ok) {
                                var fUrl = res.url || reqUrl;
                                var low = (fUrl || '').toLowerCase();
                                if (low.indexOf('audio') === -1 && low.indexOf('sub') === -1 && low.indexOf('vtt') === -1) {
                                    if (fUrl && (low.indexOf('.m3u8') !== -1 || low.indexOf('master.txt') !== -1)) {
                                        reportUrl(fUrl, false);
                                    } else {
                                        res.clone().text().then(function(t) {
                                            if (t && t.substring(0, 140).trim().indexOf('#EXTM3U') === 0 &&
                                                (t.indexOf('#EXT-X-STREAM-INF') !== -1 || t.indexOf('#EXTINF') !== -1)) {
                                                reportUrl(fUrl, true);
                                            }
                                        }).catch(function(){});
                                    }
                                }
                            }
                        } catch(e) {}
                        return res;
                    });
                };
            }

            var count = 0;
            var timer = setInterval(function() {
                count++;
                if (count > 28) { clearInterval(timer); return; }
                if (window.Hls && window.Hls.prototype && !window.Hls.prototype.__hooked) {
                    window.Hls.prototype.__hooked = true;
                    var origLoadSource = window.Hls.prototype.loadSource;
                    window.Hls.prototype.loadSource = function(src) {
                        reportUrl(src, true);
                        return origLoadSource.apply(this, arguments);
                    };
                }
                if (count >= 4 && document.body) {
                    var bodyTxt = (document.body.innerText || '').toLowerCase();
                    if (bodyTxt.length > 0 && bodyTxt.length < 320 &&
                        (bodyTxt.indexOf('404 not found') !== -1 ||
                         bodyTxt.indexOf('video not found') !== -1 ||
                         bodyTxt.indexOf('media is unavailable') !== -1 ||
                         bodyTxt.indexOf('no sources found') !== -1 ||
                         bodyTxt.indexOf('could not find') !== -1)) {
                        clearInterval(timer);
                        try { window.$bridgeName.onProviderDead(); } catch(e) {}
                        return;
                    }
                }
                var v = document.querySelector('video');
                if (v) {
                    v.muted = true;
                    if (v.paused) { try { v.play(); } catch(e) {} }
                    var vSrc = v.currentSrc || v.src || '';
                    if (vSrc.indexOf('http') === 0) {
                        reportUrl(vSrc, true);
                        clearInterval(timer);
                        return;
                    }
                }
                var btns = document.querySelectorAll('.play-btn, .jw-icon-display, .vjs-big-play-button, [aria-label="Play"], button[aria-label*="play" i], button[title*="play" i], #play-button, .plyr__control--overlaid, .art-state, [data-testid="play-button"]');
                for (var i = 0; i < btns.length && i < 6; i++) {
                    try { btns[i].click(); } catch(e) {}
                }
            }, 180);
        })();
    """.trimIndent()

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun configureSnifferWebViewInstance(
        wv: WebView,
        isPrimaryWebView: Boolean
    ) {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            userAgentString = SNIFFER_UA
            blockNetworkImage = true
            setSupportMultipleWindows(false)
        }

        val hookJs = buildFastSnifferHookJs("PrimeSnifferBridge")

        wv.addJavascriptInterface(object {
            @JavascriptInterface
            fun onStreamCaptured(streamUrl: String, pageOrigin: String, pageHref: String) {
                if (streamUrl.startsWith("http") && isLikelyPlayableStreamUrl(streamUrl)) {
                    val slotIdx = if (isPrimaryWebView) currentProviderIndex else parallelSnifferProviderIndex
                    val currentProvider = providerTargets.getOrNull(slotIdx)
                    val label = currentProvider?.label ?: "REYZO ${slotIdx + 1}"
                    val validOrigin = if (pageOrigin.startsWith("http", ignoreCase = true)) {
                        pageOrigin.trimEnd('/')
                    } else {
                        currentProvider?.origin.orEmpty().trimEnd('/')
                    }
                    val validReferer = when {
                        validOrigin.isNotEmpty() -> "$validOrigin/"
                        pageHref.startsWith("http", ignoreCase = true) -> pageHref
                        else -> currentProvider?.referer.orEmpty()
                    }
                    onRawStreamIntercepted(
                        url = streamUrl,
                        referer = validReferer,
                        origin = validOrigin,
                        userAgent = SNIFFER_UA,
                        explicitLabel = label,
                        winningProviderIndex = slotIdx,
                        fromBackupWebView = !isPrimaryWebView
                    )
                }
            }

            @JavascriptInterface
            fun onVerifiedHlsCaptured(streamUrl: String, pageOrigin: String, pageHref: String) {
                val lower = streamUrl.lowercase(Locale.ROOT)
                if (!lower.startsWith("http") || AD_BLOCK_KEYWORDS.any { lower.contains(it) }) return
                val cleanPath = lower.substringBefore("?").substringBefore("#")
                if (cleanPath.endsWith(".ts") || cleanPath.endsWith(".m4s") || cleanPath.endsWith(".vtt") || cleanPath.endsWith(".srt")) return

                val slotIdx = if (isPrimaryWebView) currentProviderIndex else parallelSnifferProviderIndex
                val currentProvider = providerTargets.getOrNull(slotIdx)
                val label = currentProvider?.label ?: "REYZO ${slotIdx + 1}"
                val validOrigin = if (pageOrigin.startsWith("http", ignoreCase = true)) {
                    pageOrigin.trimEnd('/')
                } else {
                    currentProvider?.origin.orEmpty().trimEnd('/')
                }
                val validReferer = when {
                    validOrigin.isNotEmpty() -> "$validOrigin/"
                    pageHref.startsWith("http", ignoreCase = true) -> pageHref
                    else -> currentProvider?.referer.orEmpty()
                }
                onRawStreamIntercepted(
                    url = streamUrl,
                    referer = validReferer,
                    origin = validOrigin,
                    userAgent = SNIFFER_UA,
                    explicitLabel = label,
                    winningProviderIndex = slotIdx,
                    fromBackupWebView = !isPrimaryWebView
                )
            }

            @JavascriptInterface
            fun onProviderDead() {
                if (!hasLockedPrimaryStream && isPrimaryWebView) {
                    runOnUiThread {
                        snifferTimeoutJob?.cancel()
                        tryNextProviderInBackground()
                    }
                }
            }
        }, "PrimeSnifferBridge")

        wv.webChromeClient = WebChromeClient()
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val reqUrl = request?.url?.toString() ?: return true
                val lower = reqUrl.lowercase(Locale.ROOT)
                if (!lower.startsWith("http://") && !lower.startsWith("https://")) return true
                if (AD_BLOCK_KEYWORDS.any { lower.contains(it) }) return true
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                val allowUpgradePass = !isPrimaryWebView && (isSilentHdUpgradeInProgress || isBackgroundMultiScanActive)
                if ((hasLockedPrimaryStream && !allowUpgradePass) || url.isNullOrEmpty() || url == "about:blank") return
                view?.evaluateJavascript(hookJs, null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val allowUpgradePass = !isPrimaryWebView && (isSilentHdUpgradeInProgress || isBackgroundMultiScanActive)
                if ((hasLockedPrimaryStream && !allowUpgradePass) || url.isNullOrEmpty() || url == "about:blank") return
                view?.evaluateJavascript(hookJs, null)
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val allowUpgradePass = !isPrimaryWebView && (isSilentHdUpgradeInProgress || isBackgroundMultiScanActive)
                if (hasLockedPrimaryStream && !allowUpgradePass) {
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                val reqUrl = request?.url?.toString() ?: return null
                val lower = reqUrl.lowercase(Locale.ROOT)

                if (AD_BLOCK_KEYWORDS.any { lower.contains(it) } || isFastBlockedStaticAsset(lower)) {
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }

                if ((lower.contains(".vtt") || lower.contains(".srt")) && !lower.contains("thumb") && !lower.contains("sprite")) {
                    val urlCode = when {
                        lower.contains("arab") || Regex("([/_.-])(ar|ara)([/_.-]|\\.)").containsMatchIn(lower) -> "ar"
                        lower.contains("french") || Regex("([/_.-])(fr|fre|fra)([/_.-]|\\.)").containsMatchIn(lower) -> "fr"
                        lower.contains("turk") || Regex("([/_.-])(tr|tur)([/_.-]|\\.)").containsMatchIn(lower) -> "tr"
                        lower.contains("span") || Regex("([/_.-])(es|spa)([/_.-]|\\.)").containsMatchIn(lower) -> "es"
                        else -> "en"
                    }
                    val reqHeaders = request.requestHeaders ?: emptyMap()
                    lifecycleScope.launch(Dispatchers.IO) {
                        val tempTrack = SubtitleTrack(
                            id = "stream_sync_${reqUrl.hashCode()}",
                            languageCode = urlCode,
                            languageLabel = com.primeott.app.presentation.player.SubtitleEngine.formatLangDisplayName(urlCode),
                            releaseName = "Stream Synced",
                            url = reqUrl
                        )
                        val cues = OttRepository.downloadAndParseSubtitles(tempTrack, reqHeaders)
                        if (cues.isNotEmpty()) {
                            val hasArabicScript = cues.take(10).any { cue ->
                                com.primeott.app.presentation.player.SubtitleEngine.containsArabic(cue.text)
                            }
                            val finalCode = if (hasArabicScript) "ar" else urlCode
                            val finalLabel = "${com.primeott.app.presentation.player.SubtitleEngine.getCleanShortLangName(finalCode)} • Sync"
                            val verifiedTrack = tempTrack.copy(languageCode = finalCode, languageLabel = finalLabel)
                            withContext(Dispatchers.Main) {
                                val existing = moviePlayerController.getAvailableSubtitles()
                                if (existing.none { it.url == reqUrl }) {
                                    val updated = com.primeott.app.presentation.player.SubtitleEngine.dedupeAndRankTracks(
                                        listOf(verifiedTrack) + existing
                                    )
                                    if (moviePlayerController.getSelectedSubtitleId() != "NONE" &&
                                        (finalCode == "ar" || moviePlayerController.getActiveSubtitleCues().isEmpty())
                                    ) {
                                        moviePlayerController.updateAvailableSubtitles(updated, cues, verifiedTrack.id)
                                    } else {
                                        moviePlayerController.updateAvailableSubtitles(updated)
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLikelyPlayableStreamUrl(reqUrl)) {
                    val headers = request.requestHeaders
                    val slotIdx = if (isPrimaryWebView) currentProviderIndex else parallelSnifferProviderIndex
                    val currentProvider = providerTargets.getOrNull(slotIdx)
                    val ref = headers["Referer"] ?: headers["referer"] ?: currentProvider?.referer ?: "https://vidfast.pro/"
                    val derivedOrigin = runCatching {
                        val u = Uri.parse(ref)
                        if (!u.scheme.isNullOrEmpty() && !u.host.isNullOrEmpty()) "${u.scheme}://${u.host}" else ""
                    }.getOrDefault("")
                    val orig = headers["Origin"] ?: headers["origin"] ?: derivedOrigin.ifBlank { currentProvider?.origin.orEmpty() }
                    val ua = headers["User-Agent"] ?: headers["user-agent"] ?: SNIFFER_UA
                    val label = currentProvider?.label ?: "REYZO ${slotIdx + 1}"
                    onRawStreamIntercepted(reqUrl, ref, orig, ua, label, slotIdx, fromBackupWebView = !isPrimaryWebView)
                    // نوقف تحميل الملف في WebView فوراً لتوفير الشبكة بالكامل لـ ExoPlayer
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }

                return super.shouldInterceptRequest(view, request)
            }
        }
    }

    private fun setupInvisibleStreamSniffer() {
        configureSnifferWebViewInstance(headlessSnifferWebView, isPrimaryWebView = true)
        val backupWv = WebView(this).apply {
            visibility = View.INVISIBLE
            alpha = 0f
            isClickable = false
            isFocusable = false
            layoutParams = FrameLayout.LayoutParams(dp(360), dp(200))
        }
        rootFrameWrapper.addView(backupWv, 0)
        configureSnifferWebViewInstance(backupWv, isPrimaryWebView = false)
        parallelBackupSnifferWebView = backupWv
    }

    private fun stopParallelBackupSniffer() {
        isSilentHdUpgradeInProgress = false
        isBackgroundMultiScanActive = false
        silentHdUpgradeTimeoutJob?.cancel()
        parallelSnifferProviderIndex = -1
        parallelBackupSnifferWebView?.let { wv ->
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.onPause()
        }
    }

    private fun stopPrimarySnifferOnly() {
        snifferTimeoutJob?.cancel()
        snifferGraceLaunchJob?.cancel()
        if (isSnifferInitialized) {
            headlessSnifferWebView.evaluateJavascript(
                "try { var v = document.querySelector('video'); if(v){ v.pause(); v.removeAttribute('src'); v.load(); } } catch(e){}",
                null
            )
            headlessSnifferWebView.stopLoading()
            headlessSnifferWebView.loadUrl("about:blank")
            headlessSnifferWebView.onPause()
        }
    }

    private fun stopAllSniffersSafely() {
        stopPrimarySnifferOnly()
        stopParallelBackupSniffer()
    }

    private fun parseExpectedRuntimeMinutes(runtimeText: String): Int {
        if (runtimeText.isBlank()) return 0
        val h = Regex("(\\d+)\\s*h", RegexOption.IGNORE_CASE).find(runtimeText)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val m = Regex("(\\d+)\\s*m", RegexOption.IGNORE_CASE).find(runtimeText)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return (h * 60) + m
    }

    private fun telemetryTr(ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(this)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    private fun formatServerCountBadge(count: Int, scanningMore: Boolean): String {
        val c = count.coerceAtLeast(1)
        return if (scanningMore) {
            telemetryTr(
                "تم إيجاد $c سيرفر • جاري فحص المزيد...",
                "$c serveur(s) trouvé(s) • Recherche...",
                "$c server${if (c > 1) "s" else ""} found • Scanning more..."
            )
        } else {
            telemetryTr(
                "تم تجهيز $c سيرفرات سريعة",
                "$c serveur(s) prêt(s)",
                "$c server${if (c > 1) "s" else ""} ready"
            )
        }
    }

    private fun registerDiscoveredDirectServer(slotIdx: Int, directSrc: StreamSource) {
        if (directSrc.url in shortClipRejectedUrls) return
        val effectiveIdx = if (slotIdx in providerTargets.indices) {
            slotIdx
        } else {
            providerTargets.indexOfFirst { it.label.equals(directSrc.label, ignoreCase = true) }
        }
        val cleanDirect = directSrc.copy(isDirectStream = true)
        if (effectiveIdx in providerTargets.indices) {
            discoveredVerifiedDirectByIdx[effectiveIdx] = cleanDirect
            val mutable = providerTargets.toMutableList()
            mutable[effectiveIdx] = cleanDirect.copy(label = mutable[effectiveIdx].label)
            providerTargets = mutable
        } else {
            discoveredVerifiedDirectByIdx[discoveredVerifiedDirectByIdx.size + 100] = cleanDirect
        }
        if (resolvedDirectStreams.none { it.url == cleanDirect.url }) {
            resolvedDirectStreams.add(cleanDirect)
            playerEngine.appendBackupSourcesSilently(listOf(cleanDirect))
        }
    }

    private fun normalizeCapturedStreamUrl(url: String): String {
        return if (url.contains("vixsrc.to/playlist/", ignoreCase = true)) {
            var fixed = url.replace("?b=1&", "?").replace("&b=1", "").replace("?b=1", "")
            if (!fixed.contains("h=1")) {
                fixed += if (fixed.contains("?")) "&h=1" else "?h=1"
            }
            fixed
        } else {
            url
        }
    }

    private fun isReyzoMultiProvider(source: StreamSource?): Boolean {
        if (source == null) return false
        return source.label.contains("multi", ignoreCase = true) ||
            source.url.contains("vidfast", ignoreCase = true)
    }

    private fun startPlaybackFirstFrameWatchdog(sessionToken: Long, providerIdx: Int, streamUrl: String) {
        playbackStallWatchdogJob?.cancel()
        if (!isPlayerModeActive || isDestroyed || isFinishing) return
        playbackStallWatchdogJob = lifecycleScope.launch {
            delay(8_500L)
            if (isDestroyed || isFinishing || !isPlayerModeActive) return@launch
            if (sessionToken != extractionSessionToken) return@launch
            if (moviePlayerController.hasRenderedFirstFrame() || playerEngine.isPlaying()) return@launch

            // Stream stalled before rendering frame 1 — evict & fail over cleanly so loader NEVER hangs!
            shortClipRejectedUrls.add(streamUrl)
            currentVod?.let { v ->
                val cacheKey = "${v.id}_${selectedSeason}_$selectedEpisode"
                resolvedStreamCache.remove(cacheKey)
                PrimeVodExtractor.evictCachedDirectStream(v.id, v.isSeries, selectedSeason, selectedEpisode)
            }
            discoveredVerifiedDirectByIdx.entries.removeAll { it.value.url == streamUrl }
            triedProviderIndices.add(providerIdx)
            playerEngine.pauseAndReleaseSocket()
            hasLockedPrimaryStream = false
            tryNextProviderInBackground()
        }
    }

    private fun onRawStreamIntercepted(
        url: String,
        referer: String,
        origin: String,
        userAgent: String,
        explicitLabel: String? = null,
        winningProviderIndex: Int = currentProviderIndex,
        fromBackupWebView: Boolean = false,
        sessionToken: Long = extractionSessionToken
    ) {
        if (sessionToken != extractionSessionToken) return
        val normalizedStreamUrl = normalizeCapturedStreamUrl(url)
        if (normalizedStreamUrl in shortClipRejectedUrls) return

        // CRITICAL FIX: While REYZO Multi (#1) is loading in primary WebView, backup WebView (Ultra)
        // ONLY pre-warms silently into discoveredVerifiedDirectByIdx and NEVER steals #1 priority!
        if (fromBackupWebView && backupPrewarmOnly && !hasLockedPrimaryStream) {
            val backupLabel = explicitLabel
                ?: providerTargets.getOrNull(winningProviderIndex)?.label
                ?: "REYZO ${winningProviderIndex + 1}"
            val prewarmed = StreamSource(
                label = backupLabel,
                url = normalizedStreamUrl,
                referer = referer,
                origin = origin,
                userAgent = userAgent,
                isDirectStream = true
            )
            runOnUiThread {
                if (sessionToken != extractionSessionToken || isDestroyed || isFinishing) return@runOnUiThread
                registerDiscoveredDirectServer(winningProviderIndex, prewarmed)
                stopParallelBackupSniffer()
            }
            return
        }

        val shouldHandleAsBackgroundDiscovery: Boolean
        synchronized(this) {
            if (sessionToken != extractionSessionToken) return
            if (hasLockedPrimaryStream) {
                shouldHandleAsBackgroundDiscovery =
                    fromBackupWebView && (isSilentHdUpgradeInProgress || isBackgroundMultiScanActive)
                if (!shouldHandleAsBackgroundDiscovery) return
                isSilentHdUpgradeInProgress = false
                isBackgroundMultiScanActive = false
            } else {
                hasLockedPrimaryStream = true
                shouldHandleAsBackgroundDiscovery = false
            }
        }

        if (shouldHandleAsBackgroundDiscovery) {
            val providerLabel = explicitLabel
                ?: providerTargets.getOrNull(winningProviderIndex)?.label
                ?: "REYZO ${winningProviderIndex + 1}"
            val candidate = StreamSource(
                label = providerLabel,
                url = normalizedStreamUrl,
                referer = referer,
                origin = origin,
                userAgent = userAgent,
                isDirectStream = true
            )
            handleBackgroundDiscoveredCandidate(candidate, winningProviderIndex)
            return
        }

        runOnUiThread {
            if (sessionToken != extractionSessionToken || isDestroyed || isFinishing) return@runOnUiThread
            backupPrewarmOnly = false
            stopPrimarySnifferOnly()
            stopParallelBackupSniffer()
            if (winningProviderIndex in providerTargets.indices) {
                currentProviderIndex = winningProviderIndex
            }
            triedProviderIndices.add(currentProviderIndex)
            attemptedUpgradeProviderIndices.add(currentProviderIndex)

            val providerLabel = explicitLabel
                ?: providerTargets.getOrNull(currentProviderIndex)?.label
                ?: "REYZO ${currentProviderIndex + 1}"

            val newDirectSource = StreamSource(
                label = providerLabel,
                url = normalizedStreamUrl,
                referer = referer,
                origin = origin,
                userAgent = userAgent,
                isDirectStream = true
            )

            registerDiscoveredDirectServer(currentProviderIndex, newDirectSource)

            currentVod?.let { v ->
                val cacheKey = "${v.id}_${selectedSeason}_$selectedEpisode"
                resolvedStreamCache[cacheKey] = currentProviderIndex to newDirectSource
                PrimeVodExtractor.cacheDirectStream(v.id, v.isSeries, selectedSeason, selectedEpisode, newDirectSource)
            }

            resolvedDirectStreams.removeAll { it.url == normalizedStreamUrl }
            resolvedDirectStreams.add(0, newDirectSource)
            providerTargets.filter { it.isDirectStream && it.url != normalizedStreamUrl }.forEach { extra ->
                if (resolvedDirectStreams.none { it.url == extra.url }) {
                    resolvedDirectStreams.add(extra)
                }
            }

            moviePlayerController.setServerBadgeLabel(providerLabel)
            val willScanMore = providerTargets.size > 1
            if (isPlayerModeActive) {
                val startMsg = telemetryTr(
                    "جاري تشغيل $providerLabel...",
                    "Démarrage de $providerLabel...",
                    "Starting $providerLabel..."
                )
                moviePlayerController.showStreamStageTelemetry(
                    startMsg,
                    autoFadeMs = 1600L
                )
            }

            playerEngine.playSources(
                moviePlayerController.playerView,
                resolvedDirectStreams.toList(),
                0,
                pendingResumePositionMs,
                autoPlay = isPlayerModeActive
            )

            if (isPlayerModeActive) {
                startPlaybackFirstFrameWatchdog(sessionToken, currentProviderIndex, normalizedStreamUrl)
            }

            // مواصلة مسح سيرفرات إضافية في الخلفية بصمت لتوفير سيرفرات احتياطية جاهزة وترقية SD تلقائياً
            if (willScanMore) {
                scheduleBackgroundMultiServerScan()
            }
        }
    }

    private fun getVisibleWorkingProviders(): Pair<List<StreamSource>, Int> {
        if (providerTargets.isEmpty()) return emptyList<StreamSource>() to 0
        val visiblePairs = ArrayList<Pair<Int, StreamSource>>()
        providerTargets.forEachIndexed { idx, srv ->
            val isCurrent = idx == currentProviderIndex
            val isVerified = discoveredVerifiedDirectByIdx.containsKey(idx) || srv.isDirectStream
            val isDead = idx in unavailableProviderIndices
            if (isCurrent || (!isDead && (!backgroundScanCompleted || isVerified))) {
                visiblePairs.add(idx to (discoveredVerifiedDirectByIdx[idx] ?: srv))
            }
        }
        val finalPairs = if (visiblePairs.isNotEmpty()) visiblePairs else listOf(
            currentProviderIndex.coerceIn(0, providerTargets.lastIndex) to providerTargets[currentProviderIndex.coerceIn(0, providerTargets.lastIndex)]
        )
        val mappedActiveIdx = finalPairs.indexOfFirst { it.first == currentProviderIndex }.coerceAtLeast(0)
        return finalPairs.map { it.second } to mappedActiveIdx
    }

    /**
     * مسح ذكي وصامت في الخلفية لكل السيرفرات المفعّلة من لوحة الأدمن:
     * يبقي فقط السيرفرات التي تحمل هذا الفيلم فعلياً ويحذف غير المدعومة، ثم يعرض عدد السيرفرات المتاحة بهدوء.
     */
    private fun scheduleBackgroundMultiServerScan() {
        if (isDestroyed || isFinishing || isSilentHdUpgradeInProgress || isBackgroundMultiScanActive) return
        if (providerTargets.size < 2) {
            backgroundScanCompleted = true
            return
        }
        val ordered = if (smartRankedIndices.isNotEmpty()) smartRankedIndices else providerTargets.indices.toList()
        val nextIdx = ordered.firstOrNull { idx ->
            idx in providerTargets.indices &&
                idx != currentProviderIndex &&
                idx !in attemptedUpgradeProviderIndices &&
                idx !in unavailableProviderIndices &&
                !discoveredVerifiedDirectByIdx.containsKey(idx)
        } ?: run {
            backgroundScanCompleted = true
            val workingCount = getVisibleWorkingProviders().first.size.coerceAtLeast(1)
            if (isPlayerModeActive) {
                moviePlayerController.showStreamStageTelemetry(
                    formatServerCountBadge(workingCount, scanningMore = false),
                    autoFadeMs = 2400L
                )
            }
            return
        }

        attemptedUpgradeProviderIndices.add(nextIdx)
        silentHdUpgradeAttemptedCount++
        val candidateProvider = providerTargets[nextIdx]

        if (candidateProvider.isDirectStream) {
            handleBackgroundDiscoveredCandidate(candidateProvider, nextIdx)
            return
        }

        ensureSnifferReady()
        val backupWv = parallelBackupSnifferWebView ?: return
        isBackgroundMultiScanActive = true
        if (needsHdUpgradeAfterSd) isSilentHdUpgradeInProgress = true
        parallelSnifferProviderIndex = nextIdx
        backupWv.onResume()
        val hdrs = if (candidateProvider.referer.isNotEmpty()) mapOf("Referer" to candidateProvider.referer) else emptyMap()
        backupWv.loadUrl(candidateProvider.url, hdrs)

        silentHdUpgradeTimeoutJob?.cancel()
        silentHdUpgradeTimeoutJob = lifecycleScope.launch {
            delay(2_900L)
            if (isBackgroundMultiScanActive || isSilentHdUpgradeInProgress) {
                // Server did not return a playable stream for this title in time -> prune it silently
                unavailableProviderIndices.add(nextIdx)
                stopParallelBackupSniffer()
                scheduleBackgroundMultiServerScan()
            }
        }
    }

    /**
     * ترقية صامتة من سيرفر SD فقط إلى سيرفر HD/FHD في الخلفية بدون انقطاع أو إزعاج للمستخدم
     */
    private fun trySilentUpgradeFromSdInBackground() {
        if (isDestroyed || isFinishing) return
        val existingCandidate = discoveredVerifiedDirectByIdx.entries.firstOrNull { (idx, src) ->
            idx != currentProviderIndex && src.url != resolvedDirectStreams.firstOrNull()?.url
        }
        if (existingCandidate != null) {
            handleBackgroundDiscoveredCandidate(existingCandidate.value, existingCandidate.key)
            return
        }
        if (isSilentHdUpgradeInProgress || isBackgroundMultiScanActive) {
            isSilentHdUpgradeInProgress = true
            return
        }
        scheduleBackgroundMultiServerScan()
    }

    private fun handleBackgroundDiscoveredCandidate(candidate: StreamSource, slotIdx: Int) {
        val vodSnapshot = currentVod ?: return
        val activeUrl = resolvedDirectStreams.firstOrNull()?.url
        if (candidate.url == activeUrl || candidate.url in shortClipRejectedUrls) {
            runOnUiThread {
                stopParallelBackupSniffer()
                scheduleBackgroundMultiServerScan()
            }
            return
        }
        lifecycleScope.launch(Dispatchers.IO) {
            val detectedMaxHeight = probeStreamMaxHeightFast(candidate)
            withContext(Dispatchers.Main) {
                if (isDestroyed || isFinishing || currentVod?.id != vodSnapshot.id) return@withContext
                stopParallelBackupSniffer()

                if (detectedMaxHeight > 0) {
                    unavailableProviderIndices.remove(slotIdx)
                    val labeledCandidate = candidate.copy(isDirectStream = true)
                    registerDiscoveredDirectServer(slotIdx, labeledCandidate)

                    if (needsHdUpgradeAfterSd && detectedMaxHeight >= 720) {
                        needsHdUpgradeAfterSd = false
                        currentProviderIndex = slotIdx.coerceIn(0, (providerTargets.size - 1).coerceAtLeast(0))
                        val cacheKey = "${vodSnapshot.id}_${selectedSeason}_$selectedEpisode"
                        resolvedStreamCache[cacheKey] = currentProviderIndex to labeledCandidate
                        PrimeVodExtractor.cacheDirectStream(
                            vodSnapshot.id,
                            vodSnapshot.isSeries,
                            selectedSeason,
                            selectedEpisode,
                            labeledCandidate,
                            knownMaxHeight = detectedMaxHeight
                        )
                        resolvedDirectStreams.removeAll { it.url == labeledCandidate.url }
                        resolvedDirectStreams.add(0, labeledCandidate)
                        moviePlayerController.setServerBadgeLabel(labeledCandidate.label)
                        playerEngine.seamlesslyUpgradeSource(labeledCandidate)
                    }
                } else {
                    // Stream failed live probe -> hide this server for this title
                    unavailableProviderIndices.add(slotIdx)
                }
                scheduleBackgroundMultiServerScan()
            }
        }
    }

    private fun probeStreamMaxHeightFast(source: StreamSource): Int {
        return try {
            val reqBuilder = okhttp3.Request.Builder()
                .url(source.url)
                .header("User-Agent", source.userAgent.ifBlank { SNIFFER_UA })
            if (source.referer.isNotBlank()) reqBuilder.header("Referer", source.referer)
            if (source.origin.isNotBlank()) reqBuilder.header("Origin", source.origin)
            val isM3u8 = source.url.contains(".m3u8", true) || source.url.contains("/playlist/", true)
            if (!isM3u8) reqBuilder.header("Range", "bytes=0-1024")

            PrimePlayerEngine.vodOkHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return 0
                if (!isM3u8) {
                    val contentRange = resp.header("Content-Range").orEmpty()
                    val totalBytes = contentRange.substringAfter("/", "").toLongOrNull()
                        ?: resp.header("Content-Length")?.toLongOrNull() ?: 0L
                    return if (totalBytes > 250L * 1024L * 1024L) 1080 else 720
                }
                val body = resp.body?.string().orEmpty()
                if (!body.contains("#EXTM3U", ignoreCase = true)) return 0
                val heights = Regex("RESOLUTION=\\d+x(\\d+)", RegexOption.IGNORE_CASE)
                    .findAll(body)
                    .mapNotNull { it.groupValues[1].toIntOrNull() }
                    .toList()
                when {
                    heights.isNotEmpty() -> heights.max()
                    body.contains("#EXT-X-STREAM-INF", ignoreCase = true) -> 720
                    else -> 480
                }
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun startStreamExtractionForEpisodeOrMovie(
        vod: VodItem,
        season: Int = 1,
        episode: Int = 1,
        runWebViewNow: Boolean = true
    ) {
        extractionSessionToken++
        val activeToken = extractionSessionToken
        snifferTimeoutJob?.cancel()
        snifferGraceLaunchJob?.cancel()
        playbackStallWatchdogJob?.cancel()
        silentHdUpgradeTimeoutJob?.cancel()
        streamFetchJob?.cancel()
        hasLockedPrimaryStream = false
        backupPrewarmOnly = false
        isSilentHdUpgradeInProgress = false
        isBackgroundMultiScanActive = false
        needsHdUpgradeAfterSd = false
        silentHdUpgradeAttemptedCount = 0
        attemptedUpgradeProviderIndices.clear()
        discoveredVerifiedDirectByIdx.clear()
        originalProviderEmbeds.clear()
        unavailableProviderIndices.clear()
        backgroundScanCompleted = false
        shortClipRejectedUrls.clear()
        tokenRefreshAttemptsForCurrentProvider = 0
        triedProviderIndices.clear()
        triedServersCount = 0
        currentRankPointer = 0

        playerEngine.pauseAndReleaseSocket()
        moviePlayerController.playerView.player = null

        resolvedDirectStreams.clear()
        providerTargets = emptyList()
        smartRankedIndices = emptyList()

        stopAllSniffersSafely()

        moviePlayerController.resetForNewStream(
            isActiveMode = isPlayerModeActive,
            isSeries = vod.isSeries
        )

        if (isPlayerModeActive) {
            val defaultLabel = SessionManager.getEnabledPanelVodServers().firstOrNull()?.name ?: "REYZO"
            moviePlayerController.showStreamStageTelemetry(
                telemetryTr("جاري الاتصال بـ $defaultLabel...", "Connexion à $defaultLabel...", "Connecting to $defaultLabel...")
            )
        }

        val cacheKey = "${vod.id}_${season}_$episode"

        // 0. Instant cache check (0ms) — prefer cached REYZO Multi or valid cached direct stream
        val instantCached = resolvedStreamCache[cacheKey]
            ?: PrimeVodExtractor.getCachedDirectStream(vod.id, vod.isSeries, season, episode)?.let { 0 to it }
        if (instantCached != null) {
            val (cachedIdx, cachedSource) = instantCached
            onRawStreamIntercepted(
                url = cachedSource.url,
                referer = cachedSource.referer,
                origin = cachedSource.origin,
                userAgent = cachedSource.userAgent,
                explicitLabel = cachedSource.label,
                winningProviderIndex = cachedIdx,
                sessionToken = activeToken
            )
        }

        streamFetchJob = lifecycleScope.launch {
            val smartSelection = withContext(Dispatchers.IO) {
                PrimeVodExtractor.fetchSmartPanelSelection(
                    tmdbId = vod.id,
                    imdbId = fullDetails?.imdbId.orEmpty(),
                    title = vod.title,
                    isSeries = vod.isSeries,
                    season = season,
                    episode = episode,
                    onFastestDirectReady = { winIdx, fastestServer ->
                        if (activeToken == extractionSessionToken && !hasLockedPrimaryStream) {
                            onRawStreamIntercepted(
                                url = fastestServer.url,
                                referer = fastestServer.referer,
                                origin = fastestServer.origin,
                                userAgent = fastestServer.userAgent,
                                explicitLabel = fastestServer.label,
                                winningProviderIndex = winIdx,
                                sessionToken = activeToken
                            )
                        }
                    },
                    onAdditionalDirectReady = { extraIdx, extraServer ->
                        runOnUiThread {
                            if (activeToken != extractionSessionToken || isDestroyed || isFinishing || currentVod?.id != vod.id) return@runOnUiThread
                            registerDiscoveredDirectServer(extraIdx, extraServer)
                            if (hasLockedPrimaryStream && isPlayerModeActive) {
                                moviePlayerController.showStreamStageTelemetry(
                                    formatServerCountBadge(discoveredVerifiedDirectByIdx.size, scanningMore = isBackgroundMultiScanActive),
                                    autoFadeMs = if (isBackgroundMultiScanActive) 0L else 1800L
                                )
                            }
                        }
                    },
                    onVodHiddenByAdmin = {
                        runOnUiThread {
                            if (activeToken != extractionSessionToken || isDestroyed || isFinishing || currentVod?.id != vod.id) return@runOnUiThread
                            stopAllSniffersSafely()
                            playerEngine.pauseAndReleaseSocket()
                            moviePlayerController.onAllServersExhausted()
                        }
                    },
                    onServersListReady = { earlyServers, fastBest, fastSecond ->
                        runOnUiThread {
                            if (activeToken != extractionSessionToken || isDestroyed || isFinishing || currentVod?.id != vod.id) return@runOnUiThread
                            val oldPrimaryUrl = providerTargets.firstOrNull()?.url
                            val newPrimaryUrl = earlyServers.firstOrNull()?.url
                            val listChanged = earlyServers.map { it.url } != providerTargets.map { it.url }
                            if (earlyServers.isNotEmpty() && (providerTargets.isEmpty() || listChanged || earlyServers.first().isDirectStream)) {
                                if (listChanged) discoveredVerifiedDirectByIdx.clear()
                                earlyServers.forEachIndexed { idx, srv ->
                                    if (!srv.isDirectStream) originalProviderEmbeds[idx] = srv
                                }
                                providerTargets = earlyServers.mapIndexed { idx, srv ->
                                    discoveredVerifiedDirectByIdx[idx] ?: srv
                                }
                            }
                            if (!hasLockedPrimaryStream && (runWebViewNow || isPlayerModeActive) && providerTargets.isNotEmpty()) {
                                // Start instantly on Admin Panel's Default #1 server (index 0)
                                val primaryIdx = fastBest.coerceIn(0, providerTargets.lastIndex)
                                val backupIdx = if (fastSecond in providerTargets.indices && fastSecond != primaryIdx) {
                                    fastSecond
                                } else {
                                    providerTargets.indices.firstOrNull { it != primaryIdx } ?: -1
                                }

                                val primaryChanged = oldPrimaryUrl != null && newPrimaryUrl != null && oldPrimaryUrl != newPrimaryUrl
                                if (primaryChanged) {
                                    stopAllSniffersSafely()
                                }

                                if (isPlayerModeActive) {
                                    val lbl = providerTargets[primaryIdx].label
                                    moviePlayerController.setServerBadgeLabel(lbl)
                                    moviePlayerController.showStreamStageTelemetry(
                                        telemetryTr("جاري الاتصال بـ $lbl...", "Connexion à $lbl...", "Connecting to $lbl...")
                                    )
                                }
                                if (snifferTimeoutJob?.isActive != true || primaryChanged) {
                                    snifferGraceLaunchJob?.cancel()
                                    snifferGraceLaunchJob = lifecycleScope.launch {
                                        delay(80L)
                                        if (activeToken == extractionSessionToken && !hasLockedPrimaryStream && !isDestroyed && !isFinishing && providerTargets.isNotEmpty()) {
                                            ensureSnifferReady()
                                            loadProviderInHeadlessSniffer(
                                                index = primaryIdx,
                                                allowParallelRace = true,
                                                backupRaceIndex = backupIdx
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
            }
            if (activeToken != extractionSessionToken || isDestroyed || isFinishing) return@launch

            val panelServers = smartSelection.servers
            panelServers.forEachIndexed { idx, srv ->
                if (!srv.isDirectStream) originalProviderEmbeds[idx] = srv
            }
            providerTargets = panelServers.mapIndexed { idx, srv ->
                discoveredVerifiedDirectByIdx[idx] ?: srv
            }
            // Respect Admin Panel Default #1 (index 0) first in smartRankedIndices
            smartRankedIndices = if (providerTargets.isNotEmpty()) {
                listOf(0) + smartSelection.rankedWorkingIndices.filter { it != 0 && it in providerTargets.indices }
            } else {
                smartSelection.rankedWorkingIndices
            }

            if (panelServers.isEmpty()) {
                if (!hasLockedPrimaryStream) {
                    moviePlayerController.onAllServersExhausted()
                }
                return@launch
            }

            if (hasLockedPrimaryStream) {
                val activeUrl = resolvedDirectStreams.firstOrNull()?.url
                val matchedIdx = providerTargets.indexOfFirst { it.url == activeUrl }
                if (matchedIdx != -1) {
                    currentProviderIndex = matchedIdx
                    moviePlayerController.setServerBadgeLabel(providerTargets[matchedIdx].label)
                }
                val backups = providerTargets.filter { it.isDirectStream && it.url != activeUrl }
                playerEngine.appendBackupSourcesSilently(backups)
                return@launch
            }

            if (snifferTimeoutJob?.isActive != true) {
                snifferGraceLaunchJob?.cancel()
                val bestIdx = smartSelection.bestStartIndex.coerceIn(0, providerTargets.lastIndex)
                val secondIdx = smartRankedIndices.firstOrNull { it != bestIdx && it in providerTargets.indices } ?: -1
                currentProviderIndex = bestIdx
                val chosenServer = providerTargets[bestIdx]
                moviePlayerController.setServerBadgeLabel(chosenServer.label)

                if (chosenServer.isDirectStream) {
                    onRawStreamIntercepted(
                        url = chosenServer.url,
                        referer = chosenServer.referer,
                        origin = chosenServer.origin,
                        userAgent = chosenServer.userAgent,
                        explicitLabel = chosenServer.label,
                        winningProviderIndex = bestIdx,
                        sessionToken = activeToken
                    )
                } else if (runWebViewNow || isPlayerModeActive) {
                    ensureSnifferReady()
                    loadProviderInHeadlessSniffer(
                        index = bestIdx,
                        allowParallelRace = true,
                        backupRaceIndex = secondIdx
                    )
                }
            }
        }
    }

    private fun loadProviderInHeadlessSniffer(
        index: Int,
        allowParallelRace: Boolean = true,
        backupRaceIndex: Int = -1
    ) {
        if (providerTargets.isEmpty() || hasLockedPrimaryStream) return
        ensureSnifferReady()
        val activeToken = extractionSessionToken
        currentProviderIndex = index.coerceIn(0, providerTargets.lastIndex)
        triedProviderIndices.add(currentProviderIndex)

        val target = providerTargets[currentProviderIndex]
        val isProtectedPrimary = (currentProviderIndex == 0) ||
            isReyzoMultiProvider(target) ||
            target.url.contains("vidora", ignoreCase = true)
        moviePlayerController.setServerBadgeLabel(target.label)
        moviePlayerController.setLoadingState(isPlayerModeActive)
        if (isPlayerModeActive) {
            moviePlayerController.showStreamStageTelemetry(
                telemetryTr("جاري الاتصال بـ ${target.label}...", "Connexion à ${target.label}...", "Connecting to ${target.label}...")
            )
        }

        // Clean WebView start: stop any previous page cleanly BEFORE resuming & loading new URL
        headlessSnifferWebView.stopLoading()
        headlessSnifferWebView.onResume()
        val headers = if (target.referer.isNotEmpty()) mapOf("Referer" to target.referer) else emptyMap()
        headlessSnifferWebView.loadUrl(target.url, headers)

        val secondCandidateIdx = if (backupRaceIndex in providerTargets.indices && backupRaceIndex != currentProviderIndex) {
            backupRaceIndex
        } else {
            smartRankedIndices.firstOrNull { it != currentProviderIndex && it in providerTargets.indices && it !in triedProviderIndices } ?: -1
        }

        // CRITICAL: When primary is Admin Panel Default #1 (e.g. Vidora / REYZO Multi), backup WebView ONLY pre-warms silently
        // (backupPrewarmOnly = true) so secondary servers NEVER steal #1 priority!
        if (allowParallelRace && secondCandidateIdx != -1) {
            val backupTarget = providerTargets[secondCandidateIdx]
            if (!backupTarget.isDirectStream) {
                backupPrewarmOnly = isProtectedPrimary
                parallelSnifferProviderIndex = secondCandidateIdx
                parallelBackupSnifferWebView?.let { wv ->
                    wv.stopLoading()
                    wv.onResume()
                    val bHeaders = if (backupTarget.referer.isNotEmpty()) mapOf("Referer" to backupTarget.referer) else emptyMap()
                    wv.loadUrl(backupTarget.url, bHeaders)
                }
            } else {
                backupPrewarmOnly = false
            }
        } else {
            backupPrewarmOnly = false
            stopParallelBackupSniffer()
        }

        // Give Admin Panel Default #1 / Vidora a generous 7.5s window to complete internal multi-source resolution
        val timeoutMs = if (isProtectedPrimary) 7_500L else 4_800L
        snifferTimeoutJob?.cancel()
        snifferTimeoutJob = lifecycleScope.launch {
            delay(timeoutMs)
            if (activeToken == extractionSessionToken && !hasLockedPrimaryStream && !playerEngine.isPlaying()) {
                backupPrewarmOnly = false
                tryNextProviderInBackground()
            }
        }
    }

    private fun tryNextProviderInBackground() {
        if (providerTargets.isEmpty()) return
        snifferTimeoutJob?.cancel()
        playbackStallWatchdogJob?.cancel()
        backupPrewarmOnly = false
        hasLockedPrimaryStream = false
        tokenRefreshAttemptsForCurrentProvider = 0
        triedProviderIndices.add(currentProviderIndex)
        triedServersCount = triedProviderIndices.size

        val orderedList = if (smartRankedIndices.isNotEmpty()) smartRankedIndices else providerTargets.indices.toList()
        val remaining = orderedList.filter { it in providerTargets.indices && it !in triedProviderIndices }

        if (remaining.isEmpty()) {
            stopAllSniffersSafely()
            if (isPlayerModeActive) {
                moviePlayerController.onAllServersExhausted()
            } else {
                moviePlayerController.setLoadingState(false)
            }
            return
        }

        // Prefer any already pre-warmed direct server first for 0ms instant failover!
        val nextIdx = remaining.firstOrNull { idx ->
            val cached = discoveredVerifiedDirectByIdx[idx]
            cached != null && cached.url !in shortClipRejectedUrls
        } ?: remaining.first()

        val nextServer = discoveredVerifiedDirectByIdx[nextIdx] ?: providerTargets[nextIdx]
        currentProviderIndex = nextIdx
        triedProviderIndices.add(nextIdx)
        extractionSessionToken++
        val activeToken = extractionSessionToken

        if (isPlayerModeActive) {
            moviePlayerController.onServerSwitchingStarted(nextServer.label, isFailover = true)
        } else {
            moviePlayerController.setServerBadgeLabel(nextServer.label)
        }

        if (nextServer.isDirectStream && nextServer.url !in shortClipRejectedUrls) {
            onRawStreamIntercepted(
                url = nextServer.url,
                referer = nextServer.referer,
                origin = nextServer.origin,
                userAgent = nextServer.userAgent,
                explicitLabel = nextServer.label,
                winningProviderIndex = nextIdx,
                sessionToken = activeToken
            )
        } else {
            loadProviderInHeadlessSniffer(nextIdx, allowParallelRace = false)
        }
    }

    private fun upgradeTmdbImageQuality(url: String, preferredSize: String = "w1280"): String {
        if (!url.contains("image.tmdb.org/t/p/")) return url
        return url.replace(Regex("/t/p/w\\d+/"), "/t/p/$preferredSize/")
    }

    private fun renderCoverUrlAndExtractPalette(vodId: String, coverUrl: String) {
        if (coverUrl.isEmpty()) return
        val cacheKey = "${vodId}_${coverUrl.hashCode()}"
        val cachedPalette = paletteCache[cacheKey]

        Glide.with(this)
            .asBitmap()
            .load(coverUrl)
            .diskCacheStrategy(DiskCacheStrategy.ALL)
            .dontAnimate()
            .into(object : CustomTarget<Bitmap>() {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    if (currentVod?.id != vodId || isDestroyed || isFinishing) return
                    ivHeroBackdrop.animate().cancel()
                    ivHeroBackdrop.alpha = 0f
                    ivHeroBackdrop.setImageBitmap(resource)
                    ivHeroBackdrop.animate()
                        .alpha(1f)
                        .setDuration(360L)
                        .setInterpolator(DecelerateInterpolator(1.4f))
                        .start()
                    val extracted = cachedPalette ?: extractFlixVisionPalette(resource).also {
                        paletteCache[cacheKey] = it
                    }
                    startCoverColorExtractionAnimation(extracted.first, extracted.second)
                }

                override fun onLoadCleared(placeholder: Drawable?) {}
            })
    }

    private fun loadPosterAndExtractPalette(vod: VodItem) {
        coverResolveJob?.cancel()
        colorExtractionAnimator?.cancel()
        ivHeroBackdrop.setImageDrawable(null)

        currentLeftBrightColor = Color.BLACK
        currentRightDarkColor = Color.BLACK
        fullScreenAmbientDrawable.updateColors(
            leftBright = Color.BLACK,
            rightDark = Color.BLACK,
            extractionFraction = 0f
        )

        val outsideFileName = vod.posterUrl.substringAfterLast("/", "")
        val cachedDistinctCover = distinctCoverCache[vod.id]

        val hasDistinctBackdrop = vod.backdropUrl.isNotEmpty() &&
                !vod.backdropUrl.endsWith(outsideFileName)

        val initialCoverUrl = when {
            !cachedDistinctCover.isNullOrEmpty() -> cachedDistinctCover
            hasDistinctBackdrop -> upgradeTmdbImageQuality(vod.backdropUrl, "w1280")
            vod.posterUrl.isNotEmpty() -> upgradeTmdbImageQuality(vod.posterUrl, "w780")
            else -> vod.backdropUrl
        }

        if (initialCoverUrl.isNotEmpty()) {
            renderCoverUrlAndExtractPalette(vod.id, initialCoverUrl)
        } else {
            startCoverColorExtractionAnimation(FLIX_INITIAL_LEFT_COLOR, FLIX_INITIAL_RIGHT_COLOR)
        }

        if (cachedDistinctCover.isNullOrEmpty() && !hasDistinctBackdrop) {
            coverResolveJob = lifecycleScope.launch {
                val fetchedCover = withContext(Dispatchers.IO) {
                    fetchDistinctTmdbCoverUrl(vod.id, vod.isSeries, outsideFileName)
                }
                if (!fetchedCover.isNullOrEmpty() && currentVod?.id == vod.id) {
                    distinctCoverCache[vod.id] = fetchedCover
                    renderCoverUrlAndExtractPalette(vod.id, fetchedCover)
                }
            }
        }
    }

    private fun fetchDistinctTmdbCoverUrl(
        rawId: String,
        isSeries: Boolean,
        outsideFileName: String
    ): String? {
        val cleanId = rawId.filter { it.isDigit() }
        if (cleanId.isEmpty()) return null
        val typePath = if (isSeries) "tv" else "movie"
        val apiUrl = "https://api.themoviedb.org/3/$typePath/$cleanId?api_key=$TMDB_API_KEY&append_to_response=images"

        return try {
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)

            val backdropPath = json.optString("backdrop_path", "").trim()
            if (backdropPath.isNotEmpty() && backdropPath != "null" && !backdropPath.endsWith(outsideFileName)) {
                return "https://image.tmdb.org/t/p/w1280$backdropPath"
            }

            val imagesObj = json.optJSONObject("images")
            if (imagesObj != null) {
                val backdrops = imagesObj.optJSONArray("backdrops")
                if (backdrops != null) {
                    for (i in 0 until backdrops.length()) {
                        val filePath = backdrops.optJSONObject(i)?.optString("file_path").orEmpty()
                        if (filePath.isNotEmpty() && !filePath.endsWith(outsideFileName)) {
                            return "https://image.tmdb.org/t/p/w1280$filePath"
                        }
                    }
                }
                val posters = imagesObj.optJSONArray("posters")
                if (posters != null) {
                    for (i in 0 until posters.length()) {
                        val filePath = posters.optJSONObject(i)?.optString("file_path").orEmpty()
                        if (filePath.isNotEmpty() && !filePath.endsWith(outsideFileName)) {
                            return "https://image.tmdb.org/t/p/w780$filePath"
                        }
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveUpcomingReleaseInfo(vod: VodItem, details: MovieFullDetails?): UpcomingReleaseInfo {
        val todayIso = com.primeott.app.core.AppConfig.isoDatePlusDays(0)
        val candidateRaw = details?.releaseDateIso?.trim().orEmpty().ifBlank { vod.year.trim() }

        fun parseToIso(raw: String): String {
            if (raw.isBlank()) return ""
            if (raw.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return raw
            val parsers = listOf("dd MMM yyyy", "MMM dd, yyyy", "yyyy/MM/dd", "dd/MM/yyyy")
            for (pattern in parsers) {
                val parsed = runCatching {
                    java.text.SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(raw)
                }.getOrNull()
                if (parsed != null) {
                    return java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
                }
            }
            return ""
        }

        val releaseIso = parseToIso(candidateRaw)
        var daysRemaining = -1L
        if (releaseIso.length >= 10) {
            runCatching {
                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val todayMs = fmt.parse(todayIso)?.time ?: 0L
                val relMs = fmt.parse(releaseIso.take(10))?.time ?: 0L
                if (todayMs > 0L && relMs > 0L) {
                    daysRemaining = ((relMs - todayMs) / 86_400_000L)
                }
            }
        }

        val tmdbStatus = details?.tmdbStatus?.trim().orEmpty()
        val isUnreleasedStatus = tmdbStatus.equals("Planned", true) ||
            tmdbStatus.equals("In Production", true) ||
            tmdbStatus.equals("Post Production", true) ||
            tmdbStatus.equals("Rumored", true)

        val isUpcoming = vod.rating.equals("Soon", ignoreCase = true) ||
            daysRemaining > 0L ||
            (isUnreleasedStatus && (releaseIso.isBlank() || daysRemaining >= 0L))

        val lang = SessionManager.getLanguage(this)
        val displayLocale = when (lang) {
            "ar" -> Locale("ar")
            "fr" -> Locale.FRENCH
            else -> Locale.ENGLISH
        }
        val formattedDate = if (releaseIso.length >= 10) {
            runCatching {
                val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(releaseIso.take(10))
                if (parsed != null) {
                    java.text.SimpleDateFormat("dd MMMM yyyy", displayLocale).format(parsed)
                } else candidateRaw
            }.getOrDefault(candidateRaw)
        } else {
            candidateRaw.ifBlank {
                when (lang) {
                    "ar" -> "سيُعلن قريباً"
                    "fr" -> "Date à annoncer"
                    else -> "To Be Announced"
                }
            }
        }

        val statusLabel = when (lang) {
            "ar" -> "قريباً • لم يصدر بعد"
            "fr" -> "BIENTÔT • PAS ENCORE SORTI"
            else -> "COMING SOON • NOT YET RELEASED"
        }

        return UpcomingReleaseInfo(
            isUpcoming = isUpcoming,
            formattedDate = formattedDate,
            daysRemaining = daysRemaining,
            statusLabel = statusLabel
        )
    }

    private fun applyUpcomingShowcaseUi(vod: VodItem, info: UpcomingReleaseInfo) {
        isCurrentVodUpcoming = true

        // Abort any background stream sniffing or player activity for unreleased titles
        extractionSessionToken++
        streamFetchJob?.cancel()
        snifferTimeoutJob?.cancel()
        snifferGraceLaunchJob?.cancel()
        playbackStallWatchdogJob?.cancel()
        subtitlePrefetchJob?.cancel()
        stopAllSniffersSafely()
        playerEngine.pauseAndReleaseSocket()
        moviePlayerController.playerContainer.visibility = View.GONE

        // Remove Play / Watch Party / Trailer / Download and unreleased episode triggers
        primaryActionsRow.visibility = View.GONE
        btnPlayNowMain.visibility = View.GONE
        seriesContainer.visibility = View.GONE

        val lang = SessionManager.getLanguage(this)
        val d = resources.displayMetrics.density
        upcomingReleaseBannerContainer.removeAllViews()
        upcomingReleaseBannerContainer.visibility = View.VISIBLE

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(this@ContentDetailActivity)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#1D1916"),
                    Color.parseColor("#13141B"),
                    Color.parseColor("#0B0C10")
                )
            ).apply {
                cornerRadius = dpF(20f)
                setStroke(dp(1), Color.parseColor("#59F59E0B"))
            }
            setPadding(dp(16), dp(14), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Top amber-to-crimson cinema shimmer bar
        card.addView(View(this).apply {
            background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeAccentBar(d, Color.parseColor("#F59E0B"))
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(3)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
        })

        // Status & Countdown Header Row
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val statusPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBg("#2BF59E0B".toColorInt(), 999f, "#78F59E0B".toColorInt(), 1f)
            setPadding(dp(10), dp(5), dp(11), dp(5))
        }
        statusPill.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FBBF24"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) }
        })
        statusPill.addView(TextView(this).apply {
            text = info.statusLabel
            setTextColor(Color.parseColor("#FDE68A"))
            textSize = 10.5f
            typeface = fontProductBold
            letterSpacing = 0.03f
        })
        headerRow.addView(statusPill)

        headerRow.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })

        if (info.daysRemaining > 0L) {
            val countdownText = when {
                info.daysRemaining == 1L -> when (lang) {
                    "ar" -> "غداً"
                    "fr" -> "Demain"
                    else -> "Tomorrow"
                }
                else -> when (lang) {
                    "ar" -> "متبقي ${info.daysRemaining} يوم"
                    "fr" -> "Dans ${info.daysRemaining} j"
                    else -> "In ${info.daysRemaining} days"
                }
            }
            headerRow.addView(TextView(this).apply {
                text = countdownText
                setTextColor(Color.WHITE)
                textSize = 11f
                typeface = fontProductBold
                background = makeRoundedBg("#2BE50914".toColorInt(), 999f, "#80E50914".toColorInt(), 1f)
                setPadding(dp(10), dp(4), dp(10), dp(4))
            })
        }
        card.addView(headerRow)

        // Official Release Date Showcase Surface (replaces Play button)
        val dateBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = makeRoundedBg("#14FFFFFF".toColorInt(), 14f, "#24FFFFFF".toColorInt(), 1f)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val iconBadge = FrameLayout(this).apply {
            background = makeRoundedBg("#26F59E0B".toColorInt(), 12f, "#59F59E0B".toColorInt(), 1f)
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(12) }
        }
        iconBadge.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_auth_bell)
            setColorFilter(Color.parseColor("#FBBF24"))
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        })
        dateBox.addView(iconBadge)

        val dateTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        dateTextCol.addView(TextView(this).apply {
            text = when (lang) {
                "ar" -> "تاريخ الإصدار الرسمي"
                "fr" -> "Date de sortie officielle"
                else -> "Official Release Date"
            }
            setTextColor(Color.parseColor("#A1A1AA"))
            textSize = 11.5f
            typeface = fontProductRegular
        })
        dateTextCol.addView(TextView(this).apply {
            text = info.formattedDate
            setTextColor(Color.WHITE)
            textSize = 18.5f
            typeface = fontProductBold
            setPadding(0, dp(2), 0, 0)
        })
        dateBox.addView(dateTextCol)
        card.addView(dateBox)

        // Subtle info note clarifying unreleased status
        card.addView(TextView(this).apply {
            text = when (lang) {
                "ar" -> "هذا العمل لم يصدر بعد — فعّل التذكير ليصلك إشعار فور توفره للمشاهدة."
                "fr" -> "Ce titre n'est pas encore sorti — activez le rappel pour être averti dès sa sortie."
                else -> "This title has not been released yet — enable a reminder to be notified upon release."
            }
            setTextColor(Color.parseColor("#B4B8C5"))
            textSize = 12f
            typeface = fontProductRegular
            setLineSpacing(dpF(2f), 1f)
            setPadding(dp(2), 0, dp(2), dp(13))
        })

        // Appropriate Actions Row: Remind Me + My List
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val btnRemind = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1.25f).apply { marginEnd = dp(9) }
        }
        val ivRemind = ImageView(this).apply {
            setImageResource(R.drawable.ic_auth_bell)
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(8) }
        }
        val tvRemind = TextView(this).apply {
            textSize = 13.5f
            typeface = fontProductBold
            maxLines = 1
        }
        btnRemind.addView(ivRemind)
        btnRemind.addView(tvRemind)

        fun renderRemindBtn(active: Boolean) {
            if (active) {
                btnRemind.background = makeRoundedBg("#2E10B981".toColorInt(), 13f, "#8C34D399".toColorInt(), 1.1f)
                ivRemind.setImageDrawable(VectorIcons.createCheckMarkIcon(this, Color.parseColor("#34D399")))
                ivRemind.clearColorFilter()
                tvRemind.setTextColor(Color.parseColor("#34D399"))
                tvRemind.text = when (lang) {
                    "ar" -> "تم تفعيل التذكير"
                    "fr" -> "Rappel activé"
                    else -> "Reminder Set"
                }
            } else {
                btnRemind.background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makePrimaryBtnBg(d, Color.parseColor("#E50914"), 13f)
                ivRemind.setImageResource(R.drawable.ic_auth_bell)
                ivRemind.setColorFilter(Color.WHITE)
                tvRemind.setTextColor(Color.WHITE)
                tvRemind.text = when (lang) {
                    "ar" -> "ذكّرني عند الصدور"
                    "fr" -> "Me rappeler"
                    else -> "Remind Me"
                }
            }
        }
        renderRemindBtn(SessionManager.isReminded(this, vod.id))
        btnRemind.setOnClickListener {
            val nowReminded = SessionManager.toggleRemindMe(this, vod)
            renderRemindBtn(nowReminded)
            val toastMsg = if (nowReminded) {
                when (lang) {
                    "ar" -> "تم تفعيل التذكير لـ «${vod.title}»"
                    "fr" -> "Rappel activé pour « ${vod.title} »"
                    else -> "Reminder set for \"${vod.title}\""
                }
            } else {
                when (lang) {
                    "ar" -> "تم إلغاء التذكير"
                    "fr" -> "Rappel désactivé"
                    else -> "Reminder removed"
                }
            }
            Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show()
        }
        AnimUtils.attachPressBounce(btnRemind)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(btnRemind, 1.04f, 13f, true)

        val btnMyList = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 0.95f)
        }
        val ivMyList = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply { marginEnd = dp(7) }
        }
        val tvMyList = TextView(this).apply {
            textSize = 13f
            typeface = fontProductBold
            maxLines = 1
        }
        btnMyList.addView(ivMyList)
        btnMyList.addView(tvMyList)

        fun renderMyListBtn(inList: Boolean) {
            if (inList) {
                btnMyList.background = makeRoundedBg("#24FFFFFF".toColorInt(), 13f, "#66FFFFFF".toColorInt(), 1f)
                ivMyList.setImageResource(R.drawable.ic_mylist_bookmark_filled)
                ivMyList.setColorFilter(Color.parseColor("#FF3B47"))
                tvMyList.setTextColor(Color.WHITE)
                tvMyList.text = when (lang) {
                    "ar" -> "في قائمتي"
                    "fr" -> "Dans ma liste"
                    else -> "In My List"
                }
            } else {
                btnMyList.background = makeRoundedBg("#16FFFFFF".toColorInt(), 13f, "#2EFFFFFF".toColorInt(), 1f)
                ivMyList.setImageResource(R.drawable.ic_mylist_bookmark_outline)
                ivMyList.setColorFilter(Color.WHITE)
                tvMyList.setTextColor(Color.WHITE)
                tvMyList.text = when (lang) {
                    "ar" -> "قائمتي"
                    "fr" -> "Ma liste"
                    else -> "My List"
                }
            }
        }
        OttRepository.initFavorites(this)
        val initialInList = OttRepository.isChannelFavorite(vod.id) || SessionManager.getFavoriteIds(this).contains(vod.id)
        renderMyListBtn(initialInList)
        btnMyList.setOnClickListener {
            val nowFav = OttRepository.toggleFavoriteVod(vod, this)
            renderMyListBtn(nowFav)
            updateFavoriteIcon(vod.id)
        }
        AnimUtils.attachPressBounce(btnMyList)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(btnMyList, 1.04f, 13f, true)

        actionsRow.addView(btnRemind)
        actionsRow.addView(btnMyList)
        card.addView(actionsRow)

        upcomingReleaseBannerContainer.addView(card)
    }

    private fun clearUpcomingShowcaseUi() {
        isCurrentVodUpcoming = false
        upcomingReleaseBannerContainer.removeAllViews()
        upcomingReleaseBannerContainer.visibility = View.GONE
        primaryActionsRow.visibility = View.VISIBLE
        if (!isPlayerModeActive) {
            btnPlayNowMain.visibility = View.VISIBLE
        }
    }

    private fun loadVodItemIntoScreen(
        vod: VodItem,
        resetScroll: Boolean = true,
        targetScrollY: Int = 0,
        animatePageEntry: Boolean = false,
        slideDirection: Int = 1
    ) {
        detailsFetchJob?.cancel()
        titleLogoJob?.cancel()

        val previousVod = currentVod
        if (previousVod != null && previousVod.id != vod.id && isPlayerModeActive) {
            playerEngine.player?.let { exo ->
                if (exo.currentPosition > 1000L && exo.duration > 0L) {
                    SessionManager.saveWatchProgress(this, previousVod, exo.currentPosition, exo.duration)
                }
            }
        }

        isPlayerModeActive = false
        playerEngine.pauseAndReleaseSocket()
        moviePlayerController.playerView.player = null

        val cachedDetails = detailsCache[vod.id]
        val initialUpcoming = resolveUpcomingReleaseInfo(vod, cachedDetails)
        isCurrentVodUpcoming = initialUpcoming.isUpcoming

        switchToPosterShowcaseMode(saveCurrentPlayerPos = false, animateTransition = false)

        currentVod = vod
        selectedSeason = 1
        selectedEpisode = 1
        isOverviewExpanded = false
        moviePlayerController.updateAvailableSubtitles(emptyList(), emptyList(), "")

        // Reset TMDB Title Logo smoothly on black canvas before resolving
        ivMovieTitleLogo.animate().cancel()
        ivMovieTitleLogo.alpha = 0f
        ivMovieTitleLogo.visibility = View.GONE
        ivMovieTitleLogo.setImageDrawable(null)
        tvMovieTitle.visibility = View.VISIBLE
        tvMovieOriginalSubtitle.visibility = View.GONE

        if (initialUpcoming.isUpcoming) {
            applyUpcomingShowcaseUi(vod, initialUpcoming)
            watchProgressContainer.visibility = View.GONE
        } else {
            clearUpcomingShowcaseUi()
            val histEntry = SessionManager.getWatchHistoryEntryForVod(this, vod.id)
            val savedPos = (histEntry?.positionMs ?: 0L).coerceAtLeast(vod.savedPositionMs)
            pendingResumePositionMs = if (savedPos > 15_000L) savedPos else 0L
            tvPlayNowBtnLabel.text = localizedPlayOrContinueLabel(pendingResumePositionMs > 15_000L)
            updateWatchProgressUi(vod)
        }

        moviePlayerController.setTitle(vod.title)
        tvMovieTitle.text = vod.title

        val initLang = SessionManager.getLanguage(this)
        val initialGenres = vod.category.ifEmpty {
            when (initLang) {
                "ar" -> if (vod.isSeries) "مسلسل • دراما" else "فيلم • أكشن"
                "fr" -> if (vod.isSeries) "Série TV • Drame" else "Film • Action"
                else -> if (vod.isSeries) "TV Series • Drama" else "Movie • Action"
            }
        }
        tvMovieGenresLine.text = initialGenres

        val initialPlot = vod.description.ifEmpty { "" }
        renderOverviewWithInlineMore(initialPlot, expanded = false)

        updateFavoriteIcon(vod.id)
        updateWatchedVisualState(vod.id)
        updateNewContentBadgeUi(vod, cachedDetails)
        refreshDownloadButtonVisualState()
        loadPosterAndExtractPalette(vod)
        loadOfficialTitleLogoSmoothly(vod)

        renderSmallLuxuryInfoCards(
            rating = if (initialUpcoming.isUpcoming) "" else vod.rating,
            year = if (initialUpcoming.isUpcoming) initialUpcoming.formattedDate else vod.year,
            runtime = if (initialUpcoming.isUpcoming) "" else if (vod.isSeries) "1 Season" else "",
            ageBadge = if (vod.isSeries) "Series" else "Film",
            qualityBadge = if (initialUpcoming.isUpcoming) "" else "FHD",
            isUpcomingBadge = initialUpcoming.isUpcoming
        )

        if (cachedDetails != null) {
            bindMovieFullDetailsToUi(vod, cachedDetails)
        } else {
            crewMetadataContainer.visibility = View.GONE
            tvCastHeader.visibility = View.VISIBLE
            rvCast.visibility = View.VISIBLE
            rvCast.adapter = com.primeott.app.presentation.sections.PrimeSkeletonHelper.CastSkeletonAdapter(6)

            rvRecommended.adapter = com.primeott.app.presentation.sections.PrimeSkeletonHelper.VodSkeletonAdapter(
                itemCountToShow = 5,
                isGrid = false,
                isSeries = vod.isSeries
            )
            rvMoreLike.adapter = com.primeott.app.presentation.sections.PrimeSkeletonHelper.VodSkeletonAdapter(
                itemCountToShow = 5,
                isGrid = false,
                isSeries = vod.isSeries
            )
        }

        if (resetScroll) {
            detailsScrollView.post {
                detailsScrollView.scrollTo(0, 0)
                fullScreenAmbientDrawable.updateScrollOffset(0f)
            }
        } else if (targetScrollY > 0) {
            detailsScrollView.post {
                detailsScrollView.scrollTo(0, targetScrollY)
                fullScreenAmbientDrawable.updateScrollOffset(targetScrollY.toFloat())
            }
        }

        // Choreographed Details Entrance (Item 3 & Item 4)
        contentSheetColumn.animate().cancel()
        if (animatePageEntry) {
            val slidePx = dpF(56f) * if (slideDirection >= 0) 1f else -1f
            contentSheetColumn.alpha = 0f
            contentSheetColumn.translationX = slidePx
            contentSheetColumn.translationY = 0f
            contentSheetColumn.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(290L)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        } else {
            contentSheetColumn.alpha = 0f
            contentSheetColumn.translationX = 0f
            contentSheetColumn.translationY = dpF(14f)
            contentSheetColumn.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(300L)
                .setInterpolator(DecelerateInterpolator(1.5f))
                .start()
        }

        // Skip stream extraction & subtitle fetching completely for Upcoming unreleased titles
        if (!initialUpcoming.isUpcoming) {
            startStreamExtractionForEpisodeOrMovie(vod, 1, 1, runWebViewNow = true)

            subtitlePrefetchJob?.cancel()
            subtitlePrefetchJob = lifecycleScope.launch(Dispatchers.IO) {
                val earlySubs = OttRepository.fetchRealSubtitlesForMovie(
                    vod.id,
                    cachedDetails?.imdbId.orEmpty(),
                    vod.isSeries,
                    selectedSeason,
                    selectedEpisode
                )
                if (earlySubs.isNotEmpty() && currentVod?.id == vod.id && !isCurrentVodUpcoming) {
                    val merged = com.primeott.app.presentation.player.SubtitleEngine.dedupeAndRankTracks(
                        moviePlayerController.getAvailableSubtitles() + earlySubs
                    )
                    withContext(Dispatchers.Main) {
                        moviePlayerController.updateAvailableSubtitles(merged)
                    }
                    autoSelectPreferredSubtitle(merged)
                }
            }
        }

        detailsFetchJob = lifecycleScope.launch {
            val details = cachedDetails ?: withContext(Dispatchers.IO) {
                OttRepository.fetchMovieOrSeriesFullDetails(vod)
            }
            detailsCache[vod.id] = details
            fullDetails = details
            if (cachedDetails == null && currentVod?.id == vod.id) {
                bindMovieFullDetailsToUi(vod, details)
                if (!isCurrentVodUpcoming && details.imdbId.isNotBlank() && currentVod?.id == vod.id) {
                    val hasArabicNow = moviePlayerController.getAvailableSubtitles()
                        .any { it.languageCode.startsWith("ar", ignoreCase = true) }
                    if (!hasArabicNow) {
                        lifecycleScope.launch(Dispatchers.IO) {
                            val imdbSubs = OttRepository.fetchRealSubtitlesForMovie(
                                vod.id,
                                details.imdbId,
                                vod.isSeries,
                                selectedSeason,
                                selectedEpisode,
                                forceRefresh = true
                            )
                            if (imdbSubs.isNotEmpty() && currentVod?.id == vod.id && !isCurrentVodUpcoming) {
                                val merged = com.primeott.app.presentation.player.SubtitleEngine.dedupeAndRankTracks(
                                    moviePlayerController.getAvailableSubtitles() + imdbSubs
                                )
                                withContext(Dispatchers.Main) {
                                    moviePlayerController.updateAvailableSubtitles(merged)
                                }
                                autoSelectPreferredSubtitle(merged)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadOfficialTitleLogoSmoothly(vod: VodItem) {
        titleLogoJob?.cancel()
        val cachedArt = OttRepository.getCachedHeroArtwork(vod.id)
        if (!cachedArt?.logoUrl.isNullOrBlank()) {
            displayOfficialTitleLogo(vod.id, cachedArt!!.logoUrl)
            return
        }
        titleLogoJob = lifecycleScope.launch {
            val art = withContext(Dispatchers.IO) {
                runCatching { OttRepository.fetchHeroArtwork(vod) }.getOrNull()
            }
            if (currentVod?.id == vod.id && !art?.logoUrl.isNullOrBlank()) {
                displayOfficialTitleLogo(vod.id, art!!.logoUrl)
            }
        }
    }

    private fun displayOfficialTitleLogo(vodId: String, logoUrl: String) {
        Glide.with(this)
            .load(logoUrl)
            .diskCacheStrategy(DiskCacheStrategy.ALL)
            .into(object : CustomTarget<Drawable>() {
                override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                    if (currentVod?.id != vodId || isDestroyed || isFinishing) return
                    ivMovieTitleLogo.setImageDrawable(resource)
                    ivMovieTitleLogo.alpha = 0f
                    ivMovieTitleLogo.visibility = View.VISIBLE
                    ivMovieTitleLogo.animate()
                        .alpha(1f)
                        .setDuration(360L)
                        .setInterpolator(DecelerateInterpolator(1.4f))
                        .start()
                    // Keep original/localized title subtly underneath when logo renders
                    tvMovieTitle.textSize = 15.5f
                    tvMovieTitle.setTextColor("#E2E8F0".toColorInt())
                }

                override fun onLoadCleared(placeholder: Drawable?) {}
            })
    }

    private fun updateWatchProgressUi(vod: VodItem) {
        if (isCurrentVodUpcoming) {
            watchProgressContainer.visibility = View.GONE
            return
        }
        val entry = SessionManager.getWatchHistoryEntryForVod(this, vod.id)
        val pos = (entry?.positionMs ?: 0L).coerceAtLeast(pendingResumePositionMs)
        val dur = (entry?.durationMs ?: 0L).coerceAtLeast(vod.totalDurationMs)
        if (pos > 15_000L && dur > 30_000L) {
            val pct = ((pos * 100L) / dur).toInt().coerceIn(2, 99)
            pbDetailWatchProgress.progress = pct
            tvDetailRemainingTime.text = com.primeott.app.presentation.common.ContentBadgeHelper
                .formatRemainingTime(this, pos, dur)
            watchProgressContainer.visibility = View.VISIBLE
        } else {
            watchProgressContainer.visibility = View.GONE
        }
    }

    private fun updateWatchedVisualState(vodId: String) {
        val watched = SessionManager.isContentWatched(this, vodId)
        if (watched) {
            ivMarkWatchedIcon.setImageResource(R.drawable.ic_watched_eye_filled)
            ivMarkWatchedIcon.clearColorFilter()
            btnMarkWatchedBox.background = makeRoundedBg("#3810B981".toColorInt(), 99f, "#C434D399".toColorInt(), 1.2f)
            watchedStatusPill.visibility = View.VISIBLE
        } else {
            ivMarkWatchedIcon.setImageResource(R.drawable.ic_watched_eye_outline)
            ivMarkWatchedIcon.setColorFilter("#E8ECF4".toColorInt())
            btnMarkWatchedBox.background = makeRoundedBg("#6611141E".toColorInt(), 99f, "#33FFFFFF".toColorInt(), 1f)
            watchedStatusPill.visibility = View.GONE
        }
        refreshNewBadgeRowVisibility()
    }

    private fun updateNewContentBadgeUi(vod: VodItem, details: MovieFullDetails?) {
        val badge = com.primeott.app.presentation.common.ContentBadgeHelper.resolveDetailNewBadge(this, vod, details)
        if (badge != null && !isCurrentVodUpcoming) {
            tvNewContentBadge.text = badge.label
            if (badge.isAccentRed) {
                tvNewContentBadge.background = makeRoundedBg("#E50914".toColorInt(), 99f, "#44FFFFFF".toColorInt(), 0.7f)
                tvNewContentBadge.setTextColor(Color.WHITE)
            } else {
                tvNewContentBadge.setBackgroundResource(R.drawable.bg_new_content_badge_white)
                tvNewContentBadge.setTextColor("#0B0D12".toColorInt())
            }
            tvNewContentBadge.visibility = View.VISIBLE
        } else {
            tvNewContentBadge.visibility = View.GONE
        }
        refreshNewBadgeRowVisibility()
    }

    private fun refreshNewBadgeRowVisibility() {
        if (isPlayerModeActive) {
            newBadgeRow.visibility = View.GONE
            return
        }
        newBadgeRow.visibility = if (tvNewContentBadge.visibility == View.VISIBLE || watchedStatusPill.visibility == View.VISIBLE) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun bindMovieFullDetailsToUi(vod: VodItem, details: MovieFullDetails) {
        fullDetails = details
        val appLang = SessionManager.getLanguage(this)
        val orig = details.originalTitle.trim()
        val loc = details.title.trim()
        val primaryDisplayTitle = if (appLang == "ar" || appLang == "fr") {
            loc.ifBlank { orig.ifBlank { vod.title } }
        } else {
            orig.ifBlank { loc.ifBlank { vod.title } }
        }
        val secondaryDisplayTitle = if (appLang == "ar" || appLang == "fr") orig else loc
        if (ivMovieTitleLogo.visibility != View.VISIBLE) {
            tvMovieTitle.textSize = 26f
            tvMovieTitle.setTextColor(Color.WHITE)
        }
        tvMovieTitle.text = primaryDisplayTitle
        moviePlayerController.setTitle(primaryDisplayTitle)
        if (secondaryDisplayTitle.isNotBlank() && !secondaryDisplayTitle.equals(primaryDisplayTitle, ignoreCase = true)) {
            tvMovieOriginalSubtitle.text = secondaryDisplayTitle
            tvMovieOriginalSubtitle.visibility = View.VISIBLE
        } else {
            tvMovieOriginalSubtitle.visibility = View.GONE
        }

        val plot = details.overview.ifEmpty { vod.description }
        renderOverviewWithInlineMore(plot, isOverviewExpanded)

        val genresFormatted = if (details.genres.isNotEmpty()) {
            details.genres.joinToString(" • ")
        } else {
            vod.category.ifEmpty {
                when (appLang) {
                    "ar" -> if (vod.isSeries) "مسلسل • دراما" else "فيلم • أكشن"
                    "fr" -> if (vod.isSeries) "Série TV • Drame" else "Film • Action"
                    else -> if (vod.isSeries) "TV Series • Drama" else "Movie • Action"
                }
            }
        }
        tvMovieGenresLine.text = genresFormatted

        val realDirector = details.directorNames.ifBlank { details.cast.firstOrNull()?.name.orEmpty() }
        val realWriters = details.writerNames.ifBlank { details.cast.drop(1).take(3).joinToString(", ") { it.name } }
        if (realDirector.isNotBlank() || realWriters.isNotBlank()) {
            rowDirector.visibility = if (realDirector.isNotBlank()) View.VISIBLE else View.GONE
            rowWriters.visibility = if (realWriters.isNotBlank()) View.VISIBLE else View.GONE
            tvDirectorValue.text = realDirector
            tvWritersValue.text = realWriters
            crewMetadataContainer.visibility = View.VISIBLE
        } else {
            crewMetadataContainer.visibility = View.GONE
        }

        val resolvedUpcoming = resolveUpcomingReleaseInfo(vod, details)
        if (resolvedUpcoming.isUpcoming) {
            applyUpcomingShowcaseUi(vod, resolvedUpcoming)
            watchProgressContainer.visibility = View.GONE
        } else {
            clearUpcomingShowcaseUi()
            updateWatchProgressUi(vod)
        }
        updateNewContentBadgeUi(vod, details)

        val seasonsLabel = when (appLang) {
            "ar" -> if (details.numberOfSeasons == 1) "موسم واحد" else "${details.numberOfSeasons} مواسم"
            "fr" -> if (details.numberOfSeasons == 1) "1 Saison" else "${details.numberOfSeasons} Saisons"
            else -> if (details.numberOfSeasons == 1) "1 Season" else "${details.numberOfSeasons} Seasons"
        }
        val mediaTypeBadge = when (appLang) {
            "ar" -> if (vod.isSeries) "مسلسل" else "فيلم"
            "fr" -> if (vod.isSeries) "Série" else "Film"
            else -> if (vod.isSeries) "Series" else "Film"
        }

        renderSmallLuxuryInfoCards(
            rating = if (resolvedUpcoming.isUpcoming) "" else details.rating.ifEmpty { vod.rating },
            year = if (resolvedUpcoming.isUpcoming) resolvedUpcoming.formattedDate else details.year.ifEmpty { vod.year },
            runtime = if (resolvedUpcoming.isUpcoming) "" else if (vod.isSeries) seasonsLabel else details.runtimeText,
            ageBadge = mediaTypeBadge,
            qualityBadge = if (resolvedUpcoming.isUpcoming) "" else "FHD",
            isUpcomingBadge = resolvedUpcoming.isUpcoming
        )

        if (vod.isSeries && !resolvedUpcoming.isUpcoming) {
            seriesContainer.visibility = View.VISIBLE
            renderSeasonsAndEpisodes(vod.id, details.numberOfSeasons)
        } else {
            seriesContainer.visibility = View.GONE
        }

        if (details.cast.isNotEmpty()) {
            tvCastHeader.visibility = View.VISIBLE
            rvCast.visibility = View.VISIBLE
            rvCast.adapter = CastHorizontalAdapter(
                items = details.cast,
                boldFont = fontProductBold,
                regularFont = fontProductRegular
            ) { actor ->
                openFlixVisionActorPage(actor)
            }
        } else {
            tvCastHeader.visibility = View.GONE
            rvCast.visibility = View.GONE
        }

        rvRecommended.adapter = VodGridAdapter(details.recommended, isGrid = false) { clickedVod ->
            currentVod?.let { cur ->
                navigationBackStack.addLast(NavHistoryEntry.MovieState(cur, detailsScrollView.scrollY))
            }
            loadVodItemIntoScreen(clickedVod, resetScroll = true, animatePageEntry = true, slideDirection = 1)
        }
        rvMoreLike.adapter = VodGridAdapter(details.similar, isGrid = false) { clickedVod ->
            currentVod?.let { cur ->
                navigationBackStack.addLast(NavHistoryEntry.MovieState(cur, detailsScrollView.scrollY))
            }
            loadVodItemIntoScreen(clickedVod, resetScroll = true, animatePageEntry = true, slideDirection = 1)
        }
    }

    private fun renderSmallLuxuryInfoCards(
        rating: String,
        year: String,
        runtime: String,
        ageBadge: String,
        qualityBadge: String,
        isUpcomingBadge: Boolean = false
    ) {
        metaPillsRow.removeAllViews()

        if (isUpcomingBadge) {
            val lang = SessionManager.getLanguage(this)
            val soonPill = TextView(this).apply {
                text = when (lang) {
                    "ar" -> "لم يصدر بعد"
                    "fr" -> "À paraître"
                    else -> "Unreleased"
                }
                setTextColor("#FDE68A".toColorInt())
                textSize = 11f
                typeface = fontProductBold
                isSingleLine = true
                background = makeRoundedBg("#2BF59E0B".toColorInt(), 18f, "#85F59E0B".toColorInt(), 0.9f)
                setPadding(dp(10), dp(3), dp(10), dp(3))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
            }
            metaPillsRow.addView(soonPill)
        } else if (rating.isNotBlank() && !rating.equals("Soon", true)) {
            val ratingCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeRoundedBg("#2EFFC107".toColorInt(), 18f, "#85FFC107".toColorInt(), 0.9f)
                setPadding(dp(9), dp(3), dp(10), dp(3))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
            }
            val ivStar = ImageView(this).apply {
                setImageResource(R.drawable.ic_star_gold)
                layoutParams = LinearLayout.LayoutParams(dp(11), dp(11)).apply {
                    marginEnd = dp(4)
                }
            }
            val tvRatingVal = TextView(this).apply {
                text = rating
                setTextColor("#FFD700".toColorInt())
                textSize = 11f
                typeface = fontProductBold
            }
            ratingCard.addView(ivStar)
            ratingCard.addView(tvRatingVal)
            metaPillsRow.addView(ratingCard)
        }

        val extraCards = listOf(
            ageBadge to true,
            year to false,
            runtime to false,
            qualityBadge to false
        )

        extraCards.forEach { (label, isAccent) ->
            if (label.isNotBlank()) {
                val pill = TextView(this).apply {
                    text = label
                    setTextColor(if (isAccent) "#FCA5A5".toColorInt() else "#F1F5F9".toColorInt())
                    textSize = 11f
                    typeface = fontProductBold
                    isSingleLine = true
                    background = makeRoundedBg(
                        fillColor = if (isAccent) "#26E50914".toColorInt() else "#1FFFFFFF".toColorInt(),
                        radiusDp = 18f,
                        strokeColor = if (isAccent) "#80E50914".toColorInt() else "#38FFFFFF".toColorInt(),
                        strokeWidthDp = 0.9f
                    )
                    setPadding(dp(10), dp(3), dp(10), dp(3))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                }
                metaPillsRow.addView(pill)
            }
        }
    }

    private fun playSeriesEpisode(seasonNum: Int, ep: SeriesEpisode) {
        val vod = currentVod ?: return
        // Item 20: NEVER generate playback URLs or play unreleased/TBA episodes!
        if (!ep.isReleased()) {
            val lang = SessionManager.getLanguage(this)
            val msg = if (ep.isUpcomingDated()) {
                val niceDate = com.primeott.app.presentation.common.ContentBadgeHelper.formatAirDateReadable(ep.airDateIso)
                when (lang) {
                    "ar" -> "الحلقة لم تصدر بعد • موعد العرض: $niceDate"
                    "fr" -> "Épisode non sorti • Sortie le $niceDate"
                    else -> "Not released yet • Airs $niceDate"
                }
            } else {
                when (lang) {
                    "ar" -> "الحلقة قادمة قريباً ولم يتم تأكيد موعد عرضها"
                    "fr" -> "Bientôt disponible • Date non confirmée"
                    else -> "Coming Soon • Not Released Yet"
                }
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            return
        }

        selectedSeason = seasonNum
        selectedEpisode = ep.episodeNumber
        pendingResumePositionMs = 0L
        val epTitle = "${fullDetails?.originalTitle?.ifBlank { vod.title } ?: vod.title}  •  S${seasonNum}:E${ep.episodeNumber}"
        moviePlayerController.setTitle(epTitle)
        updateNextEpisodeAvailability()
        startStreamExtractionForEpisodeOrMovie(vod, seasonNum, ep.episodeNumber, runWebViewNow = true)
        activateInlinePlayerSmoothly()

        // Prefetch ONLY the next episode if it is actually released!
        val nextEp = currentSeasonEpisodes.firstOrNull { it.episodeNumber == ep.episodeNumber + 1 && it.isReleased() }
        if (nextEp != null) {
            PrimeVodExtractor.prefetchForVod(vod, seasonNum, nextEp.episodeNumber)
        }

        subtitlePrefetchJob?.cancel()
        subtitlePrefetchJob = lifecycleScope.launch(Dispatchers.IO) {
            val subs = OttRepository.fetchRealSubtitlesForMovie(
                vod.id,
                fullDetails?.imdbId.orEmpty(),
                true,
                seasonNum,
                ep.episodeNumber
            )
            withContext(Dispatchers.Main) {
                moviePlayerController.updateAvailableSubtitles(subs, emptyList(), "")
            }
            autoSelectPreferredSubtitle(subs)
        }
    }

    private fun updateNextEpisodeAvailability() {
        val hasNext = currentVod?.isSeries == true &&
                currentSeasonEpisodes.any { it.episodeNumber > selectedEpisode && it.isReleased() }
        moviePlayerController.setHasNextEpisode(hasNext)
    }

    private fun playNextEpisodeIfAvailable() {
        val nextEp = currentSeasonEpisodes.firstOrNull { it.episodeNumber > selectedEpisode && it.isReleased() } ?: return
        playSeriesEpisode(selectedSeason, nextEp)
        bindSeriesEpisodesAdapter(currentVod?.id.orEmpty(), selectedSeason, currentSeasonEpisodes)
    }

    private fun bindSeriesEpisodesAdapter(seriesId: String, seasonNum: Int, episodes: List<SeriesEpisode>) {
        val releasedCount = episodes.count { it.isReleased() }
        val lang = SessionManager.getLanguage(this)
        tvSeasonEpisodeCount.text = when (lang) {
            "ar" -> "$releasedCount من ${episodes.size} متاح"
            "fr" -> "$releasedCount / ${episodes.size} dispos"
            else -> "$releasedCount / ${episodes.size} available"
        }
        val fallbackCover = (fullDetails?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: currentVod?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: currentVod?.posterUrl).orEmpty()
        rvEpisodes.adapter = EpisodesHorizontalAdapter(
            seriesId = seriesId,
            seasonNumber = seasonNum,
            items = episodes,
            selectedEpNum = selectedEpisode,
            fallbackCoverUrl = fallbackCover,
            boldFont = fontProductBold,
            regularFont = fontProductRegular,
            onEpisodeClick = { ep -> playSeriesEpisode(seasonNum, ep) },
            onToggleEpisodeWatched = { ep ->
                val epKey = SessionManager.buildEpisodeWatchedKey(seriesId, seasonNum, ep.episodeNumber)
                val nowWatched = SessionManager.toggleContentWatched(this, epKey)
                val msg = when (lang) {
                    "ar" -> if (nowWatched) "تم تحديد الحلقة ${ep.episodeNumber} كمشاهَدة" else "تم إلغاء تحديد الحلقة"
                    "fr" -> if (nowWatched) "Épisode ${ep.episodeNumber} marqué vu" else "Épisode retiré des vus"
                    else -> if (nowWatched) "Episode ${ep.episodeNumber} marked watched" else "Episode unmarked"
                }
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    private fun renderSeasonsAndEpisodes(seriesId: String, totalSeasons: Int) {
        val maxSeasons = totalSeasons.coerceIn(1, 25)
        totalSeriesSeasonsCount = maxSeasons
        val lang = SessionManager.getLanguage(this)
        fun seasonLabel(s: Int) = when (lang) {
            "ar" -> "الموسم $s"
            "fr" -> "Saison $s"
            else -> "Season $s"
        }

        fun loadSeason(seasonNum: Int) {
            selectedSeason = seasonNum
            tvSelectedSeasonLabel.text = seasonLabel(seasonNum)
            tvSeasonEpisodeCount.text = when (lang) {
                "ar" -> "جاري التحميل..."
                "fr" -> "Chargement..."
                else -> "Loading..."
            }
            lifecycleScope.launch {
                val episodes = withContext(Dispatchers.IO) {
                    PrimeVodExtractor.fetchSeasonEpisodes(seriesId, seasonNum)
                }
                if (currentVod?.id != seriesId || isDestroyed || isFinishing) return@launch
                currentSeasonEpisodes = episodes
                updateNextEpisodeAvailability()
                rvEpisodes.alpha = 0f
                bindSeriesEpisodesAdapter(seriesId, seasonNum, episodes)
                rvEpisodes.animate().alpha(1f).setDuration(220L).start()
            }
        }

        btnSeasonDropdown.setOnClickListener {
            showSeasonPickerBottomSheet(maxSeasons, selectedSeason) { chosen ->
                if (chosen != selectedSeason) {
                    selectedEpisode = 1
                    loadSeason(chosen)
                }
            }
        }

        loadSeason(selectedSeason.coerceIn(1, maxSeasons))
    }

    private fun showSeasonPickerBottomSheet(
        totalSeasons: Int,
        currentSeason: Int,
        onPicked: (Int) -> Unit
    ) {
        val lang = SessionManager.getLanguage(this)
        val options = (1..totalSeasons).map { s ->
            val label = when (lang) {
                "ar" -> "الموسم $s"
                "fr" -> "Saison $s"
                else -> "Season $s"
            }
            s.toString() to label
        }
        com.primeott.app.design.cinemax.showCineMaxOptionPickerComposeSheet(
            context = this,
            title = when (lang) {
                "ar" -> "اختر الموسم"
                "fr" -> "Choisir la saison"
                else -> "Select Season"
            },
            options = options,
            selectedCode = currentSeason.toString()
        ) { pickedCode ->
            pickedCode.toIntOrNull()?.let { onPicked(it) }
        }
    }

    private suspend fun autoSelectPreferredSubtitle(subs: List<SubtitleTrack>) {
        if (subs.isEmpty()) return
        if (moviePlayerController.getSelectedSubtitleId() == "NONE") return
        val prefSubLang = com.primeott.app.data.local.UserPreferencesManager.getPreferredSubtitleLang(this)
        if (prefSubLang == "off") return
        val targetLang = prefSubLang.ifBlank { SessionManager.getLanguage(this) }
        val primaryLangTracks = subs.filter { it.languageCode.startsWith(targetLang, true) }
        val arabicTracks = subs.filter { it.languageCode.startsWith("ar", true) }
        val candidates = when {
            primaryLangTracks.isNotEmpty() -> primaryLangTracks
            arabicTracks.isNotEmpty() -> arabicTracks
            else -> subs
        }
        if (moviePlayerController.getSelectedSubtitleId().isEmpty() ||
            moviePlayerController.getActiveSubtitleCues().isEmpty()
        ) {
            for (track in candidates.take(4)) {
                val hdrs = if (track.id.startsWith("hls_sub_") || track.id.startsWith("stream_sync_")) {
                    playerEngine.getActiveStreamHeaders()
                } else emptyMap()
                val parsed = OttRepository.downloadAndParseSubtitles(track, hdrs)
                if (parsed.size > 10) {
                    withContext(Dispatchers.Main) {
                        moviePlayerController.updateAvailableSubtitles(subs, parsed, track.id)
                    }
                    break
                }
            }
        }
    }

    private fun updateFavoriteIcon(id: String) {
        OttRepository.initFavorites(this)
        val isFav = OttRepository.isChannelFavorite(id) || SessionManager.getFavoriteIds(this).contains(id)
        val resId = if (isFav) R.drawable.ic_mylist_bookmark_filled else R.drawable.ic_mylist_bookmark_outline
        btnFavBox.setImageResource(resId)
        btnFavBox.setColorFilter(if (isFav) "#FF2E3B".toColorInt() else Color.WHITE)
    }

    private fun scheduleAiButtonAutoPeek() {
        cancelAiButtonAutoPeek()
        val label = tvAiPeekLabel
        val density = resources.displayMetrics.density
        val startPad = (5 * density).toInt()

        val expandRunnable = Runnable {
            if (isFinishing || isDestroyed) return@Runnable
            val textWidth = label.paint.measureText(label.text?.toString().orEmpty()).toInt()
            val maxTarget = (resources.displayMetrics.widthPixels * 0.46f).toInt()
            val targetWidth = (textWidth + startPad + (8 * density).toInt()).coerceAtMost(maxTarget)
            if (targetWidth <= 0) return@Runnable

            aiPeekAnimator?.cancel()
            aiPeekAnimator = ValueAnimator.ofInt(0, targetWidth).apply {
                duration = 380L
                interpolator = android.view.animation.DecelerateInterpolator()
                addUpdateListener { anim ->
                    val w = anim.animatedValue as Int
                    val frac = anim.animatedFraction
                    label.layoutParams = label.layoutParams.apply { width = w }
                    label.setPaddingRelative((startPad * frac).toInt(), 0, (4 * density * frac).toInt(), 0)
                    label.alpha = frac
                    label.requestLayout()
                }
                start()
            }

            val collapseRunnable = Runnable {
                if (isFinishing || isDestroyed) return@Runnable
                val currentW = label.width.coerceAtLeast(targetWidth)
                aiPeekAnimator?.cancel()
                aiPeekAnimator = ValueAnimator.ofInt(currentW, 0).apply {
                    duration = 360L
                    interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                    addUpdateListener { anim ->
                        val w = anim.animatedValue as Int
                        val inv = 1f - anim.animatedFraction
                        label.layoutParams = label.layoutParams.apply { width = w }
                        label.setPaddingRelative((startPad * inv).toInt(), 0, (4 * density * inv).toInt(), 0)
                        label.alpha = inv
                        label.requestLayout()
                    }
                    start()
                }
            }
            aiPeekCollapseRunnable = collapseRunnable
            btnAiDetailSummary.postDelayed(collapseRunnable, 3400L)
        }
        aiPeekExpandRunnable = expandRunnable
        btnAiDetailSummary.postDelayed(expandRunnable, 750L)
    }

    private fun cancelAiButtonAutoPeek() {
        aiPeekExpandRunnable?.let { btnAiDetailSummary.removeCallbacks(it) }
        aiPeekCollapseRunnable?.let { btnAiDetailSummary.removeCallbacks(it) }
        aiPeekExpandRunnable = null
        aiPeekCollapseRunnable = null
        aiPeekAnimator?.cancel()
        aiPeekAnimator = null
        if (::tvAiPeekLabel.isInitialized) {
            tvAiPeekLabel.layoutParams = tvAiPeekLabel.layoutParams.apply { width = 0 }
            tvAiPeekLabel.setPaddingRelative(0, 0, 0, 0)
            tvAiPeekLabel.alpha = 0f
            tvAiPeekLabel.requestLayout()
        }
    }

    private fun showAiDetailSummarySheet() {
        val vod = currentVod ?: return
        if (!SessionManager.AI_ENABLED) {
            Toast.makeText(this, getString(R.string.ai_disabled_msg), Toast.LENGTH_SHORT).show()
            return
        }

        val (sheet, sheetCard) = com.primeott.app.presentation.common.CineMaxUiKit.createCineMaxBottomSheet(this, cornerRadiusDp = 32f)
        val layoutDir = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(this)
        val fontBold = com.primeott.app.presentation.common.AppFontManager.getBold(this)
        val fontReg = com.primeott.app.presentation.common.AppFontManager.getRegular(this)

        sheetCard.addView(
            com.primeott.app.presentation.common.CineMaxUiKit.makeSheetHeader(
                context = this,
                title = getString(R.string.ai_detail_sheet_title),
                subtitle = vod.title,
                onClose = { sheet.dismiss() }
            )
        )

        val scroll = android.widget.ScrollView(this).apply {
            layoutDirection = layoutDir
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                minOf((resources.displayMetrics.heightPixels * 0.62f).toInt(), dp(520))
            )
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = layoutDir
        }
        scroll.addView(root)
        sheetCard.addView(scroll)

        // Dynamic body container (starts with spinner)
        val bodyBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val loadingRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = com.primeott.app.presentation.common.CineMaxGlass.surfaceCardDrawable(this@ContentDetailActivity, 20f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        loadingRow.addView(ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(12) }
        })
        loadingRow.addView(TextView(this).apply {
            text = getString(R.string.ai_detail_loading)
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 13.5f
            typeface = fontReg ?: Typeface.DEFAULT
        })
        bodyBox.addView(loadingRow)
        root.addView(bodyBox)

        sheet.show()

        val details = fullDetails
        val genresText = details?.genres?.joinToString(", ").orEmpty()
        val overviewText = details?.overview?.ifBlank { vod.description } ?: vod.description
        val yearText = details?.year?.ifBlank { vod.year } ?: vod.year

        lifecycleScope.launch {
            val res = com.primeott.app.data.repository.ReyzoAiRepository.fetchDetailSummary(
                context = this@ContentDetailActivity,
                tmdbId = vod.id,
                mediaType = if (vod.isSeries) "tv" else "movie",
                title = vod.title,
                overview = overviewText,
                genres = genresText,
                year = yearText
            )
            if (isFinishing || isDestroyed || !sheet.isShowing) return@launch
            bodyBox.removeAllViews()

            if (!res.success) {
                bodyBox.addView(TextView(this@ContentDetailActivity).apply {
                    text = res.errorMessage.ifBlank { getString(R.string.ai_error_generic) }
                    setTextColor(Color.parseColor("#FCA5A5"))
                    textSize = 13.5f
                    typeface = fontReg ?: Typeface.DEFAULT
                    setBackgroundResource(R.drawable.bg_ai_card_oled)
                    setPadding(dp(14), dp(14), dp(14), dp(14))
                })
                return@launch
            }

            // 1. Family-Friendly Badge Card
            val (famLabel, famBg, famTextColor) = when (res.familyFriendly) {
                "yes" -> Triple(getString(R.string.ai_family_yes), "#2210B981", "#6EE7B7")
                "no" -> Triple(getString(R.string.ai_family_no), "#26EF4444", "#FCA5A5")
                else -> Triple(getString(R.string.ai_family_moderate), "#26F59E0B", "#FDE68A")
            }
            val famCard = LinearLayout(this@ContentDetailActivity).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(famBg))
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), Color.parseColor(famTextColor))
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(12)
                }
            }
            famCard.addView(TextView(this@ContentDetailActivity).apply {
                text = famLabel
                setTextColor(Color.parseColor(famTextColor))
                textSize = 13.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            if (res.familyNote.isNotBlank()) {
                famCard.addView(TextView(this@ContentDetailActivity).apply {
                    text = res.familyNote
                    setTextColor(Color.parseColor("#F1F5F9"))
                    textSize = 12.5f
                    typeface = fontReg ?: Typeface.DEFAULT
                    setPadding(0, dp(3), 0, 0)
                })
            }
            bodyBox.addView(famCard)

            // 2. Spoiler-Free Summary
            if (res.summaryNoSpoiler.isNotBlank()) {
                bodyBox.addView(TextView(this@ContentDetailActivity).apply {
                    text = getString(R.string.ai_detail_summary_label)
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    typeface = fontBold ?: Typeface.DEFAULT_BOLD
                    setPadding(0, 0, 0, dp(6))
                })
                bodyBox.addView(TextView(this@ContentDetailActivity).apply {
                    text = res.summaryNoSpoiler
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    typeface = fontReg ?: Typeface.DEFAULT
                    setLineSpacing(dp(3).toFloat(), 1f)
                    setBackgroundResource(R.drawable.bg_ai_card_oled)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(12)
                    }
                })
            }

            // 3. Vibe Tags
            if (res.vibeTags.isNotEmpty()) {
                val tagsScroll = android.widget.HorizontalScrollView(this@ContentDetailActivity).apply {
                    isHorizontalScrollBarEnabled = false
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(14)
                    }
                }
                val tagsRow = LinearLayout(this@ContentDetailActivity).apply { orientation = LinearLayout.HORIZONTAL }
                res.vibeTags.forEach { tag ->
                    tagsRow.addView(TextView(this@ContentDetailActivity).apply {
                        text = "✦ $tag"
                        setTextColor(Color.parseColor("#E9D5FF"))
                        textSize = 11.5f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor("#249333EA"))
                            cornerRadius = dp(999).toFloat()
                            setStroke(dp(1), Color.parseColor("#55C084FC"))
                        }
                        setPadding(dp(11), dp(5), dp(11), dp(5))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            marginEnd = dp(8)
                        }
                    })
                }
                tagsScroll.addView(tagsRow)
                bodyBox.addView(tagsScroll)
            }

            // 4. 3 Similar Playable TMDB Titles
            if (res.similar.isNotEmpty()) {
                bodyBox.addView(TextView(this@ContentDetailActivity).apply {
                    text = getString(R.string.ai_detail_similar_label)
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    typeface = fontBold ?: Typeface.DEFAULT_BOLD
                    setPadding(0, dp(2), 0, dp(10))
                })
                res.similar.take(3).forEach { sim ->
                    val simCard = LinearLayout(this@ContentDetailActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setBackgroundResource(R.drawable.bg_ai_card_oled)
                        setPadding(dp(10), dp(8), dp(10), dp(8))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = dp(8)
                        }
                        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 14f, true)
                    }
                    val iv = ImageView(this@ContentDetailActivity).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setBackgroundColor(Color.parseColor("#181A24"))
                        layoutParams = LinearLayout.LayoutParams(dp(54), dp(78)).apply { marginEnd = dp(10) }
                    }
                    if (sim.posterUrl.isNotBlank()) {
                        Glide.with(this@ContentDetailActivity).load(sim.posterUrl).centerCrop().into(iv)
                    }
                    simCard.addView(iv)

                    val col = LinearLayout(this@ContentDetailActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val rateStr = if (sim.rating > 0.0) " ★ ${String.format(java.util.Locale.US, "%.1f", sim.rating)}" else ""
                    col.addView(TextView(this@ContentDetailActivity).apply {
                        text = "${sim.title}${if (sim.year.isNotBlank()) " (${sim.year})" else ""}$rateStr"
                        setTextColor(Color.WHITE)
                        textSize = 14f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    if (sim.reason.isNotBlank()) {
                        col.addView(TextView(this@ContentDetailActivity).apply {
                            text = sim.reason
                            setTextColor(Color.parseColor("#CBD5E1"))
                            textSize = 12f
                            typeface = fontReg ?: Typeface.DEFAULT
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(0, dp(2), 0, 0)
                        })
                    }
                    simCard.addView(col)

                    simCard.addView(TextView(this@ContentDetailActivity).apply {
                        text = getString(R.string.ai_btn_watch_now)
                        setTextColor(Color.WHITE)
                        textSize = 11.5f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        setBackgroundResource(R.drawable.wt_bg_btn_crimson)
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            marginStart = dp(8)
                        }
                    })

                    simCard.setOnClickListener {
                        sheet.dismiss()
                        val targetVod = sim.toVodItem()
                        PrimeVodExtractor.prefetchForVod(targetVod)
                        startActivity(Intent(this@ContentDetailActivity, ContentDetailActivity::class.java).apply {
                            putExtra(EXTRA_VOD, targetVod)
                        })
                    }
                    bodyBox.addView(simCard)
                }
            }
        }
    }

    private fun createWatchTogetherRoom() {
        if (com.primeott.app.presentation.watch.WatchRoomUtils.isGuestUser(this)) {
            startActivity(Intent(this, WatchRoomActivity::class.java))
            return
        }
        val vod = currentVod ?: return

        val resolvedStream = resolvedDirectStreams.firstOrNull()
        val providerStream = providerTargets.firstOrNull { it.isDirectStream }
        val directStream = resolvedStream?.url ?: providerStream?.url ?: ""

        val refererUrl = providerTargets.getOrNull(currentProviderIndex)?.url ?: directStream
        val customUa = SessionManager.CUSTOM_USER_AGENT

        val displayName = com.primeott.app.presentation.friends.FriendsManager.getCurrentDisplayName(this)
            .ifBlank { SessionManager.getUserName(this) }
        val userHandle = com.primeott.app.presentation.friends.FriendsManager.getCurrentUserKey(this)
        val userRoomName = getString(R.string.wt_default_room_name, displayName)

        lifecycleScope.launch {
            val (ok, codeOrErr) = OttRepository.createWatchRoom(
                deviceId = SessionManager.getDeviceId(this@ContentDetailActivity),
                userName = displayName,
                roomName = userRoomName,
                roomIcon = "🎬",
                isPrivate = false,
                password = "",
                allowGuestsControl = true,
                contentType = "VOD",
                streamId = vod.id,
                contentTitle = vod.title,
                contentPoster = vod.posterUrl,
                streamUrl = directStream,
                userHandle = userHandle
            )

            playerEngine.pauseAndReleaseSocket()

            startActivity(Intent(this@ContentDetailActivity, WatchRoomActivity::class.java).apply {
                putExtra(WatchRoomActivity.EXTRA_ROOM_CODE, if (ok) codeOrErr else "")
                putExtra(WatchRoomActivity.EXTRA_ROOM_NAME, userRoomName)
                putExtra(WatchRoomActivity.EXTRA_STREAM_URL, directStream)
                putExtra(WatchRoomActivity.EXTRA_STREAM_TITLE, vod.title)
                putExtra(WatchRoomActivity.EXTRA_IS_HOST, true)
                putExtra("direct_movie_launch", true)
                putExtra("stream_id", vod.id)
                putExtra("stream_referer", refererUrl)
                putExtra("stream_ua", customUa)
            })
        }
    }

    override fun onPause() {
        super.onPause()
        val p = playerEngine.player
        val vod = currentVod
        if (isPlayerModeActive && p != null && vod != null && p.currentPosition > 1000L && p.duration > 0L) {
            pendingResumePositionMs = p.currentPosition
            SessionManager.saveWatchProgress(this, vod, p.currentPosition, p.duration)
        }
        if (!isChangingConfigurations && !isInPictureInPictureMode) {
            playerEngine.pause()
            moviePlayerController.updatePlayPauseVectorIcon(false)
        }
    }

    private var detailMaintenanceOverlay: com.primeott.app.presentation.common.SectionMaintenanceOverlay? = null

    override fun onResume() {
        super.onResume()
        detailMaintenanceOverlay?.refresh()
        val isPlayingNow = playerEngine.player?.isPlaying == true
        moviePlayerController.updatePlayPauseVectorIcon(isPlayingNow)
    }

    override fun onDestroy() {
        detailMaintenanceOverlay?.detach()
        detailMaintenanceOverlay = null
        if (::btnAiDetailSummary.isInitialized) {
            cancelAiButtonAutoPeek()
        }
        detailsFetchJob?.cancel()
        streamFetchJob?.cancel()
        snifferTimeoutJob?.cancel()
        snifferGraceLaunchJob?.cancel()
        playbackStallWatchdogJob?.cancel()
        silentHdUpgradeTimeoutJob?.cancel()
        subtitlePrefetchJob?.cancel()
        coverResolveJob?.cancel()
        colorExtractionAnimator?.cancel()
        moviePlayerController.release()
        parallelBackupSnifferWebView?.destroy()
        parallelBackupSnifferWebView = null
        if (isSnifferInitialized) {
            headlessSnifferWebView.destroy()
        }
        playerEngine.release()
        super.onDestroy()
    }
}

class FlixVisionFullScreenAmbientDrawable(
    private val coverHeightPx: Float,
    private val bottomFadeStartAtRestPx: Float,
    private val fullOpaqueYAtRestPx: Float,
    private val scrollToHideDistancePx: Float
) : Drawable() {

    private val mainThemePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val edgeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    private var leftBrightColor: Int = "#233242".toColorInt()
    private var rightDarkColor: Int = "#000000".toColorInt()
    private var extractionFraction: Float = 0f
    private var currentScrollY: Float = 0f
    private var isPlayerMode: Boolean = false

    fun updateColors(
        leftBright: Int,
        rightDark: Int,
        extractionFraction: Float
    ) {
        this.leftBrightColor = leftBright
        this.rightDarkColor = rightDark
        this.extractionFraction = extractionFraction.coerceIn(0f, 1f)
        invalidateSelf()
    }

    fun updateScrollOffset(scrollY: Float) {
        if (abs(currentScrollY - scrollY) > 0.5f) {
            currentScrollY = scrollY.coerceAtLeast(0f)
            invalidateSelf()
        }
    }

    fun setPlayerModeActive(active: Boolean) {
        if (isPlayerMode != active) {
            isPlayerMode = active
            invalidateSelf()
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat().coerceAtLeast(1f)
        val h = b.height().toFloat().coerceAtLeast(1f)

        val scrollFraction = if (isPlayerMode) {
            1f
        } else {
            (currentScrollY / scrollToHideDistancePx).coerceIn(0f, 1f)
        }

        val midBlend1 = ColorUtils.blendARGB(leftBrightColor, rightDarkColor, 0.25f)
        val midBlend2 = ColorUtils.blendARGB(leftBrightColor, rightDarkColor, 0.54f)
        val midBlend3 = ColorUtils.blendARGB(leftBrightColor, rightDarkColor, 0.82f)

        val horizontalThemeShader = LinearGradient(
            0f,
            0f,
            w,
            0f,
            intArrayOf(
                leftBrightColor,
                midBlend1,
                midBlend2,
                midBlend3,
                rightDarkColor
            ),
            floatArrayOf(0f, 0.26f, 0.54f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )

        val dynamicFadeStart = bottomFadeStartAtRestPx * (1f - scrollFraction)
        val dynamicOpaqueY = (fullOpaqueYAtRestPx * (1f - scrollFraction * 0.90f))
            .coerceAtLeast(dynamicFadeStart + 16f)

        val topCoverAlpha = (255f * scrollFraction).toInt().coerceIn(0, 255)
        val fadeStep1Alpha = (255f * (0.18f + 0.82f * scrollFraction)).toInt().coerceIn(0, 255)
        val fadeStep2Alpha = (255f * (0.52f + 0.48f * scrollFraction)).toInt().coerceIn(0, 255)
        val fadeStep3Alpha = (255f * (0.85f + 0.15f * scrollFraction)).toInt().coerceIn(0, 255)

        val s0 = (dynamicFadeStart / h).coerceIn(0f, 0.90f)
        val sEnd = (dynamicOpaqueY / h).coerceIn(s0 + 0.03f, 0.98f)
        val span = sEnd - s0

        val verticalAlphaMaskShader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(
                Color.argb(topCoverAlpha, 255, 255, 255),
                Color.argb(topCoverAlpha, 255, 255, 255),
                Color.argb(fadeStep1Alpha, 255, 255, 255),
                Color.argb(fadeStep2Alpha, 255, 255, 255),
                Color.argb(fadeStep3Alpha, 255, 255, 255),
                Color.argb(255, 255, 255, 255),
                Color.argb(255, 255, 255, 255)
            ),
            floatArrayOf(
                0f,
                s0,
                s0 + span * 0.28f,
                s0 + span * 0.58f,
                s0 + span * 0.82f,
                sEnd,
                1f
            ),
            Shader.TileMode.CLAMP
        )

        mainThemePaint.shader = ComposeShader(
            horizontalThemeShader,
            verticalAlphaMaskShader,
            PorterDuff.Mode.DST_IN
        )
        canvas.drawRect(0f, 0f, w, h, mainThemePaint)

        if (!isPlayerMode && scrollFraction < 0.98f) {
            val fadeOutFactor = 1f - scrollFraction * 0.65f
            val coverBottom = min(h, coverHeightPx)

            val topEdgeH = coverHeightPx * 0.34f
            val topAlpha = (155 * fadeOutFactor).toInt().coerceIn(0, 255)
            edgeGlowPaint.shader = LinearGradient(
                0f,
                0f,
                0f,
                topEdgeH,
                intArrayOf(
                    ColorUtils.setAlphaComponent(leftBrightColor, topAlpha),
                    ColorUtils.setAlphaComponent(leftBrightColor, (topAlpha * 0.55f).toInt()),
                    ColorUtils.setAlphaComponent(leftBrightColor, (topAlpha * 0.18f).toInt()),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.38f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, topEdgeH, edgeGlowPaint)

            val leftEdgeW = w * 0.18f
            val leftAlpha = ((115 + 45 * extractionFraction) * fadeOutFactor).toInt().coerceIn(0, 255)
            edgeGlowPaint.shader = LinearGradient(
                0f,
                0f,
                leftEdgeW,
                0f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(leftBrightColor, leftAlpha),
                    ColorUtils.setAlphaComponent(leftBrightColor, (leftAlpha * 0.48f).toInt()),
                    ColorUtils.setAlphaComponent(leftBrightColor, (leftAlpha * 0.14f).toInt()),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, leftEdgeW, coverBottom, edgeGlowPaint)

            val rightEdgeW = w * 0.20f
            val rightEdgeColor = ColorUtils.blendARGB(leftBrightColor, rightDarkColor, 0.55f)
            val rightAlpha = (135 * fadeOutFactor).toInt().coerceIn(0, 255)
            edgeGlowPaint.shader = LinearGradient(
                w,
                0f,
                w - rightEdgeW,
                0f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(rightEdgeColor, rightAlpha),
                    ColorUtils.setAlphaComponent(rightEdgeColor, (rightAlpha * 0.48f).toInt()),
                    ColorUtils.setAlphaComponent(rightEdgeColor, (rightAlpha * 0.14f).toInt()),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(w - rightEdgeW, 0f, w, coverBottom, edgeGlowPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        mainThemePaint.alpha = alpha
        edgeGlowPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        mainThemePaint.colorFilter = colorFilter
        edgeGlowPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

object VectorIcons {

    fun createPersonAvatarPlaceholder(context: Context): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (78 * d).toInt()
        return object : Drawable() {
            private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = "#1F2937".toColorInt()
                style = Paint.Style.FILL
            }
            private val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = "#64748B".toColorInt()
                style = Paint.Style.FILL
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val cx = w / 2f
                val cy = h / 2f
                val r = min(w, h) / 2f
                canvas.drawCircle(cx, cy, r, bgPaint)
                canvas.drawCircle(cx, h * 0.38f, r * 0.30f, fgPaint)
                val shouldersRect = RectF(w * 0.20f, h * 0.58f, w * 0.80f, h * 1.05f)
                canvas.drawArc(shouldersRect, 180f, 180f, true, fgPaint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) {
                bgPaint.alpha = alpha
                fgPaint.alpha = alpha
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                bgPaint.colorFilter = colorFilter
                fgPaint.colorFilter = colorFilter
            }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createPlayPauseIcon(context: Context, isPlaying: Boolean): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (36 * d).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }

            override fun draw(canvas: Canvas) {
                val b = bounds
                val w = b.width().toFloat()
                val h = b.height().toFloat()
                if (isPlaying) {
                    val barW = w * 0.22f
                    val barH = h * 0.74f
                    val top = (h - barH) / 2f
                    val r = barW * 0.18f
                    val left1 = w * 0.20f
                    val left2 = w * 0.58f
                    canvas.drawRoundRect(RectF(left1, top, left1 + barW, top + barH), r, r, paint)
                    canvas.drawRoundRect(RectF(left2, top, left2 + barW, top + barH), r, r, paint)
                } else {
                    val path = Path().apply {
                        moveTo(w * 0.24f, h * 0.14f)
                        lineTo(w * 0.86f, h * 0.50f)
                        lineTo(w * 0.24f, h * 0.86f)
                        close()
                    }
                    canvas.drawPath(path, paint)
                }
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createCircularSeekArrowIcon(context: Context, isForward: Boolean): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (38 * d).toInt()
        return object : Drawable() {
            private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 2.2f * d
                strokeCap = Paint.Cap.ROUND
            }
            private val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 2.2f * d
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 11.2f * d
                typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val pad = w * 0.12f
                val arcRect = RectF(pad, pad + h * 0.04f, w - pad, h - pad + h * 0.04f)

                if (isForward) {
                    canvas.drawArc(arcRect, -65f, 295f, false, ringPaint)
                    val cx = w * 0.56f
                    val cy = pad + h * 0.04f
                    val head = Path().apply {
                        moveTo(cx - w * 0.10f, cy - h * 0.09f)
                        lineTo(cx + w * 0.04f, cy)
                        lineTo(cx - w * 0.10f, cy + h * 0.09f)
                    }
                    canvas.drawPath(head, headPaint)
                } else {
                    canvas.drawArc(arcRect, -115f, -295f, false, ringPaint)
                    val cx = w * 0.44f
                    val cy = pad + h * 0.04f
                    val head = Path().apply {
                        moveTo(cx + w * 0.10f, cy - h * 0.09f)
                        lineTo(cx - w * 0.04f, cy)
                        lineTo(cx + w * 0.10f, cy + h * 0.09f)
                    }
                    canvas.drawPath(head, headPaint)
                }

                val textY = (h * 0.54f) - ((numPaint.descent() + numPaint.ascent()) / 2f)
                canvas.drawText("15", w / 2f, textY, numPaint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) {
                ringPaint.alpha = alpha
                headPaint.alpha = alpha
                numPaint.alpha = alpha
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                ringPaint.colorFilter = colorFilter
                headPaint.colorFilter = colorFilter
                numPaint.colorFilter = colorFilter
            }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createFastForwardDoubleArrowIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (18 * d).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val p1 = Path().apply {
                    moveTo(w * 0.08f, h * 0.20f)
                    lineTo(w * 0.50f, h * 0.50f)
                    lineTo(w * 0.08f, h * 0.80f)
                    close()
                }
                val p2 = Path().apply {
                    moveTo(w * 0.50f, h * 0.20f)
                    lineTo(w * 0.92f, h * 0.50f)
                    lineTo(w * 0.50f, h * 0.80f)
                    close()
                }
                canvas.drawPath(p1, paint)
                canvas.drawPath(p2, paint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createBrightnessSunIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }
            private val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * d
                strokeCap = Paint.Cap.ROUND
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val cx = w / 2f
                val cy = h / 2f
                val coreR = min(w, h) * 0.22f
                canvas.drawCircle(cx, cy, coreR, fillPaint)

                val innerR = min(w, h) * 0.31f
                val outerR = min(w, h) * 0.44f
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val x1 = cx + (innerR * cos(angle)).toFloat()
                    val y1 = cy + (innerR * sin(angle)).toFloat()
                    val x2 = cx + (outerR * cos(angle)).toFloat()
                    val y2 = cy + (outerR * sin(angle)).toFloat()
                    canvas.drawLine(x1, y1, x2, y2, rayPaint)
                }
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) {
                fillPaint.alpha = alpha
                rayPaint.alpha = alpha
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                fillPaint.colorFilter = colorFilter
                rayPaint.colorFilter = colorFilter
            }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createCheckMarkIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (16 * d).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 2.0f * d
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val path = Path().apply {
                    moveTo(w * 0.18f, h * 0.52f)
                    lineTo(w * 0.42f, h * 0.76f)
                    lineTo(w * 0.84f, h * 0.24f)
                }
                canvas.drawPath(path, paint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createSkipNextIcon(context: Context, tintColor: Int): Drawable {
        val sizePx = (18 * context.resources.displayMetrics.density).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val path = Path().apply {
                    moveTo(w * 0.15f, h * 0.18f)
                    lineTo(w * 0.65f, h * 0.50f)
                    lineTo(w * 0.15f, h * 0.82f)
                    close()
                }
                canvas.drawPath(path, paint)
                canvas.drawRoundRect(
                    RectF(w * 0.72f, h * 0.18f, w * 0.86f, h * 0.82f),
                    w * 0.04f,
                    w * 0.04f,
                    paint
                )
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createLockIcon(context: Context, tintColor: Int, locked: Boolean): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.8f * d
                strokeCap = Paint.Cap.ROUND
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val bodyRect = RectF(w * 0.22f, h * 0.45f, w * 0.78f, h * 0.86f)
                canvas.drawRoundRect(bodyRect, w * 0.10f, w * 0.10f, strokePaint)
                val shackleRect = RectF(w * 0.32f, h * 0.16f, w * 0.68f, h * 0.55f)
                canvas.drawArc(shackleRect, 180f, if (locked) 180f else 135f, false, strokePaint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { strokePaint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { strokePaint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createSubtitlesCcIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * d
            }
            private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                textSize = 7.8f * d
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val rect = RectF(w * 0.10f, h * 0.18f, w * 0.90f, h * 0.82f)
                canvas.drawRoundRect(rect, w * 0.14f, w * 0.14f, strokePaint)
                val ty = (h / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
                canvas.drawText("CC", w / 2f, ty, textPaint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) {
                strokePaint.alpha = alpha
                textPaint.alpha = alpha
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                strokePaint.colorFilter = colorFilter
                textPaint.colorFilter = colorFilter
            }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createAudioSpeakerIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }
            private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * d
                strokeCap = Paint.Cap.ROUND
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val speaker = Path().apply {
                    moveTo(w * 0.14f, h * 0.38f)
                    lineTo(w * 0.30f, h * 0.38f)
                    lineTo(w * 0.52f, h * 0.20f)
                    lineTo(w * 0.52f, h * 0.80f)
                    lineTo(w * 0.30f, h * 0.62f)
                    lineTo(w * 0.14f, h * 0.62f)
                    close()
                }
                canvas.drawPath(speaker, fillPaint)
                canvas.drawArc(RectF(w * 0.45f, h * 0.30f, w * 0.72f, h * 0.70f), -45f, 90f, false, wavePaint)
                canvas.drawArc(RectF(w * 0.38f, h * 0.16f, w * 0.88f, h * 0.84f), -45f, 90f, false, wavePaint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) {
                fillPaint.alpha = alpha
                wavePaint.alpha = alpha
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                fillPaint.colorFilter = colorFilter
                wavePaint.colorFilter = colorFilter
            }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createPipMiniPlayerIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * d
            }
            private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                canvas.drawRoundRect(RectF(w * 0.10f, h * 0.18f, w * 0.90f, h * 0.82f), w * 0.10f, w * 0.10f, outerPaint)
                canvas.drawRoundRect(RectF(w * 0.48f, h * 0.46f, w * 0.82f, h * 0.74f), w * 0.06f, w * 0.06f, innerPaint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) {
                outerPaint.alpha = alpha
                innerPaint.alpha = alpha
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                outerPaint.colorFilter = colorFilter
                innerPaint.colorFilter = colorFilter
            }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createAspectRatioIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.7f * d
                strokeCap = Paint.Cap.ROUND
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                canvas.drawRoundRect(RectF(w * 0.10f, h * 0.18f, w * 0.90f, h * 0.82f), w * 0.12f, w * 0.12f, paint)
                canvas.drawLine(w * 0.24f, h * 0.34f, w * 0.42f, h * 0.34f, paint)
                canvas.drawLine(w * 0.24f, h * 0.34f, w * 0.24f, h * 0.52f, paint)
                canvas.drawLine(w * 0.76f, h * 0.66f, w * 0.58f, h * 0.66f, paint)
                canvas.drawLine(w * 0.76f, h * 0.66f, w * 0.76f, h * 0.48f, paint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createFullscreenIcon(context: Context, isFullscreen: Boolean): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 1.8f * d
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val p = w * 0.16f
                val l = w * 0.36f
                if (!isFullscreen) {
                    canvas.drawLine(p, p, l, p, paint)
                    canvas.drawLine(p, p, p, l, paint)
                    canvas.drawLine(w - p, p, w - l, p, paint)
                    canvas.drawLine(w - p, p, w - p, l, paint)
                    canvas.drawLine(p, h - p, l, h - p, paint)
                    canvas.drawLine(p, h - p, p, h - l, paint)
                    canvas.drawLine(w - p, h - p, w - l, h - p, paint)
                    canvas.drawLine(w - p, h - p, w - p, h - l, paint)
                } else {
                    canvas.drawLine(p, l, l, l, paint)
                    canvas.drawLine(l, p, l, l, paint)
                    canvas.drawLine(w - p, l, w - l, l, paint)
                    canvas.drawLine(w - l, p, w - l, l, paint)
                    canvas.drawLine(p, h - l, l, h - l, paint)
                    canvas.drawLine(l, h - p, l, h - l, paint)
                    canvas.drawLine(w - p, h - l, w - l, h - l, paint)
                    canvas.drawLine(w - l, h - p, w - l, h - l, paint)
                }
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createSmallServerStackIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (18 * d).toInt()
        return object : Drawable() {
            private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.6f * d
            }
            private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.FILL
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                val r = w * 0.12f
                canvas.drawRoundRect(RectF(w * 0.10f, h * 0.15f, w * 0.90f, h * 0.45f), r, r, strokePaint)
                canvas.drawCircle(w * 0.28f, h * 0.30f, w * 0.06f, dotPaint)
                canvas.drawRoundRect(RectF(w * 0.10f, h * 0.55f, w * 0.90f, h * 0.85f), r, r, strokePaint)
                canvas.drawCircle(w * 0.28f, h * 0.70f, w * 0.06f, dotPaint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) {
                strokePaint.alpha = alpha
                dotPaint.alpha = alpha
            }
            override fun setColorFilter(colorFilter: ColorFilter?) {
                strokePaint.colorFilter = colorFilter
                dotPaint.colorFilter = colorFilter
            }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createSmallQualitySparkIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (13 * d).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 1.5f * d
                strokeCap = Paint.Cap.ROUND
            }
            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                canvas.drawLine(w * 0.15f, h * 0.30f, w * 0.85f, h * 0.30f, paint)
                canvas.drawLine(w * 0.15f, h * 0.70f, w * 0.85f, h * 0.70f, paint)
                canvas.drawCircle(w * 0.38f, h * 0.30f, w * 0.12f, paint)
                canvas.drawCircle(w * 0.65f, h * 0.70f, w * 0.12f, paint)
            }
            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }

    fun createSortBarsIcon(context: Context, tintColor: Int): Drawable {
        val d = context.resources.displayMetrics.density
        val sizePx = (20 * d).toInt()
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tintColor
                style = Paint.Style.STROKE
                strokeWidth = 2.0f * d
                strokeCap = Paint.Cap.ROUND
            }

            override fun draw(canvas: Canvas) {
                val w = bounds.width().toFloat()
                val h = bounds.height().toFloat()
                canvas.drawLine(w * 0.18f, h * 0.30f, w * 0.82f, h * 0.30f, paint)
                canvas.drawLine(w * 0.18f, h * 0.50f, w * 0.62f, h * 0.50f, paint)
                canvas.drawLine(w * 0.18f, h * 0.70f, w * 0.42f, h * 0.70f, paint)
            }

            override fun getIntrinsicWidth(): Int = sizePx
            override fun getIntrinsicHeight(): Int = sizePx
            override fun setAlpha(alpha: Int) { paint.alpha = alpha }
            override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }
}

class EpisodesHorizontalAdapter(
    private val seriesId: String,
    private val seasonNumber: Int,
    private val items: List<SeriesEpisode>,
    private var selectedEpNum: Int,
    private val fallbackCoverUrl: String,
    private val boldFont: Typeface,
    private val regularFont: Typeface,
    private val onEpisodeClick: (SeriesEpisode) -> Unit,
    private val onToggleEpisodeWatched: (SeriesEpisode) -> Unit
) : RecyclerView.Adapter<EpisodesHorizontalAdapter.VH>() {

    class VH(
        val root: LinearLayout,
        val cardWrap: FrameLayout,
        val ivStill: ImageView,
        val tvEpNumberBadge: TextView,
        val tvEpDurationPill: TextView,
        val playOverlay: FrameLayout,
        val upcomingBadgeOverlay: TextView,
        val tvEpTitle: TextView,
        val tvEpMeta: TextView,
        val btnEpWatched: FrameLayout,
        val ivEpWatched: ImageView
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.MarginLayoutParams(
                dp(168),
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(10)
            }
            setPadding(dp(6), dp(6), dp(6), dp(8))
            isFocusable = true
            isClickable = true
        }

        // Sleek 16:9 Compact Episode Thumbnail Cover
        val cardWrap = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(92)
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 11f * d
                setColor("#151924".toColorInt())
            }
            clipToOutline = true
        }
        val iv = ImageView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val scrimBottom = View(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(38),
                Gravity.BOTTOM
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, "#D606080E".toColorInt())
            )
        }
        val tvEpNumberBadge = TextView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply {
                setMargins(dp(5), dp(5), 0, 0)
            }
            setTextColor(Color.WHITE)
            textSize = 9f
            typeface = boldFont
            setPadding(dp(6), dp(2), dp(6), dp(2))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 6f * d
                setColor("#D80B0D14".toColorInt())
                setStroke((0.7f * d).toInt().coerceAtLeast(1), "#2EFFFFFF".toColorInt())
            }
        }
        val btnWatched = FrameLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                dp(24),
                dp(24),
                Gravity.TOP or Gravity.END
            ).apply {
                setMargins(0, dp(5), dp(5), 0)
            }
            isClickable = true
            isFocusable = true
        }
        val ivWatched = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_watched_eye_outline)
            layoutParams = FrameLayout.LayoutParams(dp(12), dp(12), Gravity.CENTER)
        }
        btnWatched.addView(ivWatched)

        val tvEpDurationPill = TextView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                setMargins(0, 0, dp(5), dp(5))
            }
            setTextColor("#F1F5F9".toColorInt())
            textSize = 8.5f
            typeface = boldFont
            setPadding(dp(5), dp(1), dp(5), dp(1))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 5f * d
                setColor("#CC0A0C12".toColorInt())
            }
            visibility = View.GONE
        }
        val playOverlay = FrameLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor("#D9FFFFFF".toColorInt())
            }
            elevation = 3f * d
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_play_watch_now)
                setColorFilter("#0B0D12".toColorInt())
                layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER).apply {
                    marginStart = dp(1)
                }
            })
        }
        val upcomingBadgeOverlay = TextView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            setTextColor("#FDE68A".toColorInt())
            textSize = 8.5f
            typeface = boldFont
            setPadding(dp(7), dp(2), dp(7), dp(2))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 99f * d
                setColor("#E00A0C12".toColorInt())
                setStroke(dp(1), "#80F59E0B".toColorInt())
            }
            visibility = View.GONE
        }
        cardWrap.addView(iv)
        cardWrap.addView(scrimBottom)
        cardWrap.addView(tvEpNumberBadge)
        cardWrap.addView(btnWatched)
        cardWrap.addView(tvEpDurationPill)
        cardWrap.addView(playOverlay)
        cardWrap.addView(upcomingBadgeOverlay)

        val tvTitle = TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(7)
            }
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = boldFont
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(2), 0, dp(2), 0)
        }
        val tvMeta = TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(2)
            }
            setTextColor("#94A3B8".toColorInt())
            textSize = 10f
            typeface = regularFont
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(2), 0, dp(2), 0)
        }

        root.addView(cardWrap)
        root.addView(tvTitle)
        root.addView(tvMeta)
        return VH(
            root, cardWrap, iv, tvEpNumberBadge, tvEpDurationPill,
            playOverlay, upcomingBadgeOverlay, tvTitle, tvMeta, btnWatched, ivWatched
        )
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ep = items[position]
        val ctx = holder.itemView.context
        val d = ctx.resources.displayMetrics.density
        val lang = SessionManager.getLanguage(ctx)
        val released = ep.isReleased()
        val isSel = released && ep.episodeNumber == selectedEpNum
        val epWatchKey = SessionManager.buildEpisodeWatchedKey(seriesId, seasonNumber, ep.episodeNumber)
        val isWatched = released && SessionManager.isContentWatched(ctx, epWatchKey)

        holder.root.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 14f * d
            setColor(
                when {
                    isSel -> "#24161A".toColorInt()
                    !released -> "#0B0D14".toColorInt()
                    else -> "#12151F".toColorInt()
                }
            )
            setStroke(
                (1f * d).toInt().coerceAtLeast(1),
                when {
                    isSel -> "#D9E50914".toColorInt()
                    !released -> "#14FFFFFF".toColorInt()
                    else -> "#1EFFFFFF".toColorInt()
                }
            )
        }

        holder.tvEpNumberBadge.text = "EP ${ep.episodeNumber}"
        holder.tvEpNumberBadge.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 6f * d
            setColor(if (isSel) "#E50914".toColorInt() else "#D80B0D14".toColorInt())
            if (!isSel) setStroke((0.7f * d).toInt().coerceAtLeast(1), "#2EFFFFFF".toColorInt())
        }

        if (ep.runtime > 0 && released) {
            holder.tvEpDurationPill.text = if (lang == "ar") "${ep.runtime} د" else "${ep.runtime}m"
            holder.tvEpDurationPill.visibility = View.VISIBLE
        } else {
            holder.tvEpDurationPill.visibility = View.GONE
        }

        val cleanName = ep.name.ifBlank {
            when (lang) {
                "ar" -> "الحلقة ${ep.episodeNumber}"
                "fr" -> "Épisode ${ep.episodeNumber}"
                else -> "Episode ${ep.episodeNumber}"
            }
        }
        holder.tvEpTitle.text = cleanName
        holder.tvEpTitle.setTextColor(
            when {
                isSel -> "#FFFFFF".toColorInt()
                !released -> "#7C879B".toColorInt()
                else -> "#F1F5F9".toColorInt()
            }
        )

        val prettyDate = com.primeott.app.presentation.common.ContentBadgeHelper.formatAirDateReadable(ep.airDateIso)
        if (released) {
            val parts = ArrayList<String>(2)
            if (isSel) {
                parts.add(when (lang) { "ar" -> "يعمل الآن"; "fr" -> "En cours"; else -> "Playing" })
            }
            if (prettyDate.isNotBlank()) parts.add(prettyDate)
            if (parts.isEmpty() && ep.runtime > 0) parts.add("${ep.runtime}m")
            holder.tvEpMeta.text = parts.joinToString(" • ").ifBlank {
                when (lang) { "ar" -> "متوفر"; "fr" -> "Disponible"; else -> "Available" }
            }
            holder.tvEpMeta.setTextColor(if (isSel) "#FF6B73".toColorInt() else "#94A3B8".toColorInt())
            holder.playOverlay.visibility = View.VISIBLE
            holder.upcomingBadgeOverlay.visibility = View.GONE
            holder.ivStill.alpha = 1f
            holder.btnEpWatched.visibility = View.VISIBLE

            holder.btnEpWatched.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isWatched) "#CC10B981".toColorInt() else "#B30B0D14".toColorInt())
                setStroke((0.8f * d).toInt().coerceAtLeast(1), if (isWatched) "#99FFFFFF".toColorInt() else "#33FFFFFF".toColorInt())
            }
            if (isWatched) {
                holder.ivEpWatched.setImageResource(R.drawable.ic_watched_eye_filled)
                holder.ivEpWatched.clearColorFilter()
            } else {
                holder.ivEpWatched.setImageResource(R.drawable.ic_watched_eye_outline)
                holder.ivEpWatched.setColorFilter("#E2E8F0".toColorInt())
            }
            holder.btnEpWatched.setOnClickListener {
                onToggleEpisodeWatched(ep)
                notifyItemChanged(holder.bindingAdapterPosition)
            }
        } else {
            holder.playOverlay.visibility = View.GONE
            holder.btnEpWatched.visibility = View.GONE
            holder.ivStill.alpha = 0.34f
            holder.upcomingBadgeOverlay.visibility = View.VISIBLE
            if (ep.isUpcomingDated() && prettyDate.isNotBlank()) {
                holder.upcomingBadgeOverlay.text = when (lang) {
                    "ar" -> "قادم"
                    "fr" -> "Bientôt"
                    else -> "Upcoming"
                }
                holder.tvEpMeta.text = prettyDate
            } else {
                holder.upcomingBadgeOverlay.text = when (lang) {
                    "ar" -> "غير متوفر"
                    "fr" -> "Non sorti"
                    else -> "Soon"
                }
                holder.tvEpMeta.text = when (lang) {
                    "ar" -> "قادم قريباً"
                    "fr" -> "Bientôt"
                    else -> "Coming Soon"
                }
            }
            holder.tvEpMeta.setTextColor("#FBBF24".toColorInt())
        }

        // Load real TMDB episode still with guaranteed fallback to series backdrop/poster
        val primaryImg = ep.stillUrl.ifBlank { fallbackCoverUrl }
        if (primaryImg.isNotBlank()) {
            val req = Glide.with(ctx).load(primaryImg).centerCrop()
            if (fallbackCoverUrl.isNotBlank() && fallbackCoverUrl != primaryImg) {
                req.error(Glide.with(ctx).load(fallbackCoverUrl).centerCrop()).into(holder.ivStill)
            } else {
                req.into(holder.ivStill)
            }
        } else {
            holder.ivStill.setImageDrawable(null)
        }

        holder.root.setOnClickListener {
            if (released) {
                selectedEpNum = ep.episodeNumber
                notifyDataSetChanged()
            }
            onEpisodeClick(ep)
        }
    }
}

class CastHorizontalAdapter(
    private val items: List<CastMember>,
    private val boldFont: Typeface,
    private val regularFont: Typeface,
    private val onActorClick: (CastMember) -> Unit = {}
) : RecyclerView.Adapter<CastHorizontalAdapter.VH>() {

    class VH(
        val root: LinearLayout,
        val avatarContainer: FrameLayout,
        val ivPhoto: ImageView,
        val tvName: TextView,
        val tvRole: TextView
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val d = ctx.resources.displayMetrics.density

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = ViewGroup.MarginLayoutParams((96 * d).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = (12 * d).toInt()
            }
        }

        val avatarFrame = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams((78 * d).toInt(), (78 * d).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor("#18FFFFFF".toColorInt())
                setStroke((1.2f * d).toInt(), "#38FFFFFF".toColorInt())
            }
            setPadding((2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt())
        }

        val iv = ImageView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        avatarFrame.addView(iv)

        val tvName = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = boldFont
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, (7 * d).toInt(), 0, 0)
        }

        val tvRole = TextView(ctx).apply {
            setTextColor("#CBD5E1".toColorInt())
            textSize = 10.5f
            typeface = regularFont
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, (1 * d).toInt(), 0, 0)
        }

        root.addView(avatarFrame)
        root.addView(tvName)
        root.addView(tvRole)
        AnimUtils.attachPressBounce(root)
        return VH(root, avatarFrame, iv, tvName, tvRole)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val c = items[position]
        val ctx = holder.itemView.context
        val placeholderDrawable = VectorIcons.createPersonAvatarPlaceholder(ctx)
        holder.tvName.text = c.name
        holder.tvRole.text = c.character
        if (c.profileUrl.isNotEmpty()) {
            Glide.with(ctx)
                .load(c.profileUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .circleCrop()
                .placeholder(placeholderDrawable)
                .error(placeholderDrawable)
                .into(holder.ivPhoto)
        } else {
            holder.ivPhoto.setImageDrawable(placeholderDrawable)
        }
        holder.root.setOnClickListener { onActorClick(c) }
    }
}

class ActorCreditsGridAdapter(
    private val items: List<VodItem>,
    private val boldFont: Typeface,
    private val regularFont: Typeface,
    private val onVodClick: (VodItem) -> Unit
) : RecyclerView.Adapter<ActorCreditsGridAdapter.VH>() {

    class VH(
        val root: LinearLayout,
        val ivPoster: ImageView,
        val tvTitle: TextView,
        val tvYear: TextView
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val d = ctx.resources.displayMetrics.density

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins((5 * d).toInt(), (6 * d).toInt(), (5 * d).toInt(), (10 * d).toInt())
            }
        }

        val card = CardView(ctx).apply {
            radius = 10f * d
            cardElevation = 4f * d
            setCardBackgroundColor("#141720".toColorInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (158 * d).toInt()
            )
        }

        val ivPoster = ImageView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        card.addView(ivPoster)

        val tvTitle = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = boldFont
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding((2 * d).toInt(), (6 * d).toInt(), (2 * d).toInt(), 0)
        }

        val tvYear = TextView(ctx).apply {
            setTextColor("#94A3B8".toColorInt())
            textSize = 11f
            typeface = regularFont
            maxLines = 1
            gravity = Gravity.CENTER
            setPadding(0, (1 * d).toInt(), 0, 0)
        }

        root.addView(card)
        root.addView(tvTitle)
        root.addView(tvYear)
        AnimUtils.attachPressBounce(root)
        return VH(root, ivPoster, tvTitle, tvYear)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.tvTitle.text = item.title
        holder.tvYear.text = item.year.ifEmpty { "2025" }
        val skeletonDrawable = com.primeott.app.presentation.sections.PrimeSkeletonHelper.createCardPlaceholderDrawable(
            holder.itemView.context,
            if (item.isSeries) com.primeott.app.presentation.sections.PrimeSkeletonHelper.MediaSkeletonType.SERIES
            else com.primeott.app.presentation.sections.PrimeSkeletonHelper.MediaSkeletonType.MOVIE
        )
        val img = item.posterUrl.ifEmpty { item.backdropUrl }
        if (img.isNotEmpty()) {
            Glide.with(holder.itemView.context)
                .load(img)
                .placeholder(skeletonDrawable)
                .error(skeletonDrawable)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(holder.ivPoster)
        } else {
            holder.ivPoster.setImageDrawable(skeletonDrawable)
        }
        holder.root.setOnClickListener { onVodClick(item) }
    }
}