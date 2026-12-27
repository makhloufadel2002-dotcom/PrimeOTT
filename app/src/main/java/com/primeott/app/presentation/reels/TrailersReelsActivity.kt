package com.primeott.app.presentation.reels

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LiquidGlassDrawable
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.watch.WatchRoomActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * TrailersReelsActivity v5 — تجربة Reyzo Reels فائقة النظافة والسرعة (بدون أي علامة YouTube أبداً!):
 * • حجم 16:9 السينمائي هو الأساسي والافتراضي، مع زر تبديل اختياري لملء الشاشة 9:16
 * • إزالة كاملة لعلامة || الدائرية عند الدخول وعند السحب:
 *   - المشغّل الاحتياطي (preloadSlot) يعمل صامتاً باستمرار بدون pauseVideo()، فيزول إشعار YouTube مسبقاً
 *   - عند السحب نبدّل الـ WebView ونفعّل الصوت فقط بدون انتقال pause->play = صفر علامة || وتشغيل فوري < 100ms!
 *   - للفيديو الأول فقط: ننتظر t >= 1.65s مع حركة Ken Burns ناعمة على البوستر حتى يختفي إشعار YouTube 100%
 * • شريط تقدّم سينمائي قرمزي رفيع في الأسفل + دعم أزرار Up/Down لـ Android TV
 * • حذف تلقائي واستباقي للفيديوهات المعطلة أو المحجوبة جغرافياً (oEmbed + onError + watchdog)
 */
class TrailersReelsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_START_VOD = "extra_start_vod"

        private val brokenYoutubeKeys = ConcurrentHashMap.newKeySet<String>()
        private val oembedCache = ConcurrentHashMap<String, Boolean>()
        private val oembedClient by lazy {
            OttRepository.okHttpClient.newBuilder()
                .connectTimeout(2500, TimeUnit.MILLISECONDS)
                .readTimeout(2500, TimeUnit.MILLISECONDS)
                .build()
        }

        fun createIntent(context: Context, startVod: VodItem? = null): Intent =
            Intent(context, TrailersReelsActivity::class.java).apply {
                if (startVod != null) putExtra(EXTRA_START_VOD, startVod)
            }
    }

    private data class ReelEntry(
        val vod: VodItem,
        val youtubeKey: String
    )

    private enum class ReelCategory { TRENDING, MOVIES, SERIES, ACTION, ANIME }

    private inner class ReelPlayerSlot(val slotId: Int) {
        lateinit var webView: WebView
        @Volatile var apiReady: Boolean = false
        @Volatile var currentKey: String = ""
        @Volatile var isPreloadMode: Boolean = false
        @Volatile var isPreloadClean: Boolean = false // True ONLY once YouTube's 1.65s startup || bezel has 100% vanished!
        @Volatile var isPlayingNow: Boolean = false
        var pendingCommandJs: String? = null
    }

    private var activeCategory = ReelCategory.TRENDING
    private var isMuted = false
    // 16:9 Cinema mode is the DEFAULT; 9:16 fill is optional!
    private var isFillMode = false
    private var isCurrentVideoPlaying = true
    private var currentActivePos = -1
    private var lang = "ar"
    private var fontBold: Typeface? = null
    private var fontReg: Typeface? = null

    private lateinit var rootFrame: FrameLayout
    private lateinit var preloadHost: FrameLayout
    private lateinit var viewPager: ViewPager2
    private lateinit var categoryRow: LinearLayout
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var bottomProgressBar: ProgressBar
    private lateinit var adapter: ReelsPagerAdapter

    private val items = mutableListOf<ReelEntry>()
    private var loadJob: Job? = null
    private var initialStartVod: VodItem? = null

    private var activeSlot: ReelPlayerSlot? = null
    private var preloadSlot: ReelPlayerSlot? = null
    private var activeHolder: ReelsPagerAdapter.ReelViewHolder? = null
    private var activeActivationToken: Int = 0

    private val mainHandler = Handler(Looper.getMainLooper())
    private var watchdogRunnable: Runnable? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density
    private fun modeString(): String = if (isFillMode) "fill" else "cinema"
    private fun tr(ar: String, fr: String, en: String): String = when (lang) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase))
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.BLACK
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        initialStartVod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_START_VOD, VodItem::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_START_VOD)
        }

        lang = SessionManager.getLanguage(this).ifBlank { "ar" }
        fontBold = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_bold) }.getOrNull()
        fontReg = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_egular) }.getOrNull()

        buildUi()
        setContentView(rootFrame)
        initDualWebViewPool()

        val deepLinkUri = intent?.data
        if (initialStartVod == null && deepLinkUri != null) {
            val segments = deepLinkUri.pathSegments ?: emptyList()
            val deepType = when {
                segments.size >= 2 && segments[0].equals("reel", true) -> segments[1]
                else -> deepLinkUri.getQueryParameter("type").orEmpty()
            }.lowercase()
            val deepId = when {
                segments.size >= 3 && segments[0].equals("reel", true) -> segments[2]
                else -> deepLinkUri.getQueryParameter("id").orEmpty()
            }.filter { it.isDigit() }

            if (deepId.isNotEmpty()) {
                val isTv = deepType == "tv" || deepType == "series"
                val stub = VodItem(
                    id = deepId,
                    title = deepLinkUri.getQueryParameter("t").orEmpty().ifBlank { "REYZO TV" },
                    category = if (isTv) "Series" else "Movie",
                    rating = "",
                    year = deepLinkUri.getQueryParameter("y").orEmpty(),
                    posterUrl = "",
                    streamUrls = emptyList(),
                    isSeries = isTv,
                    description = ""
                )
                lifecycleScope.launch {
                    val details = withContext(Dispatchers.IO) {
                        runCatching { OttRepository.fetchMovieOrSeriesFullDetails(stub) }.getOrNull()
                    }
                    val resolvedVod = if (details != null) {
                        stub.copy(
                            title = details.title.ifBlank { stub.title },
                            rating = details.rating.ifBlank { stub.rating },
                            year = details.year.ifBlank { stub.year },
                            posterUrl = details.posterUrl.ifBlank { stub.posterUrl },
                            backdropUrl = details.backdropUrl.ifBlank { stub.backdropUrl },
                            description = details.overview.ifBlank { stub.description }
                        )
                    } else stub
                    loadCategory(ReelCategory.TRENDING, prependVod = resolvedVod)
                }
                return
            }
        }

        loadCategory(ReelCategory.TRENDING, prependVod = initialStartVod)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (items.isNotEmpty()) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    val next = (viewPager.currentItem + 1).coerceAtMost(items.lastIndex)
                    if (next != viewPager.currentItem) {
                        viewPager.setCurrentItem(next, true)
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    val prev = (viewPager.currentItem - 1).coerceAtLeast(0)
                    if (prev != viewPager.currentItem) {
                        viewPager.setCurrentItem(prev, true)
                        return true
                    }
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun buildUi() {
        val dir = if (lang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        rootFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutDirection = dir
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Hidden background host so preloadSlot WebView stays attached, decodes frames & clears YouTube's || bezel silently
        preloadHost = FrameLayout(this).apply {
            alpha = 0.01f
            isClickable = false
            isFocusable = false
            layoutParams = FrameLayout.LayoutParams(dp(4), dp(4), Gravity.TOP or Gravity.START)
        }
        rootFrame.addView(preloadHost)

        // 1. Vertical Full-Screen ViewPager2
        adapter = ReelsPagerAdapter()
        viewPager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_VERTICAL
            offscreenPageLimit = 1
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            this.adapter = this@TrailersReelsActivity.adapter
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    activateReelAt(position)
                }
            })
        }
        rootFrame.addView(viewPager)

        // 2. Top Minimal Floating Header
        val topOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#D8000000"), Color.parseColor("#66000000"), Color.TRANSPARENT)
            )
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }
        ViewCompat.setOnApplyWindowInsetsListener(topOverlay) { v, insets ->
            val topInset = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()).top
            v.setPadding(0, topInset + dp(8), 0, dp(16))
            insets
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(14), dp(9))
        }

        val btnBack = FrameLayout(this).apply {
            background = LiquidGlassDrawable(
                cornerRadiusPx = 999f,
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
            setOnClickListener { finish() }
        }
        btnBack.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(Color.WHITE)
            rotation = if (lang == "ar") 180f else 0f
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.08f, 18f, true)

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        brandRow.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_reels_clapper)
            setColorFilter(Color.parseColor("#FF3B47"))
            layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginEnd = dp(7) }
        })
        brandRow.addView(TextView(this).apply {
            text = "Reyzo Reels"
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            letterSpacing = 0.02f
        })

        // Default 16:9 Cinema / Optional 9:16 Fill Toggle
        val btnScaleToggle = TextView(this).apply {
            text = "16:9"
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = LiquidGlassDrawable(
                cornerRadiusPx = 999f,
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            setPadding(dp(11), dp(5), dp(11), dp(5))
            setOnClickListener {
                isFillMode = !isFillMode
                text = if (isFillMode) "9:16" else "16:9"
                val js = "if(window.reyzoSetMode){window.reyzoSetMode('${modeString()}');}"
                activeSlot?.webView?.evaluateJavascript(js, null)
                preloadSlot?.webView?.evaluateJavascript(js, null)
            }
        }
        AnimUtils.attachPressBounce(btnScaleToggle)
        DeviceDisplayUtils.attachTvFocusEffect(btnScaleToggle, 1.08f, 16f, true)

        headerRow.addView(btnBack)
        headerRow.addView(brandRow)
        headerRow.addView(btnScaleToggle)
        topOverlay.addView(headerRow)

        val chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        categoryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), 0, dp(14), 0)
        }
        chipScroll.addView(categoryRow)
        topOverlay.addView(chipScroll)
        rootFrame.addView(topOverlay)

        // 2b. Sleek TikTok-style bottom crimson progress bar
        bottomProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#FF2E3B"))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(3),
                Gravity.BOTTOM
            )
        }
        ViewCompat.setOnApplyWindowInsetsListener(bottomProgressBar) { v, insets ->
            val bottomInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            val lp = v.layoutParams as FrameLayout.LayoutParams
            lp.bottomMargin = bottomInset + dp(2)
            v.layoutParams = lp
            insets
        }
        rootFrame.addView(bottomProgressBar)

        // 3. Loading Overlay
        loadingOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#EE07060A"))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(ProgressBar(this@TrailersReelsActivity).apply {
                indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
            })
            addView(TextView(this@TrailersReelsActivity).apply {
                text = tr("جاري تحضير التريلرات السينمائية...", "Préparation des bandes-annonces...", "Loading trailers...")
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 13f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                setPadding(0, dp(12), 0, 0)
            })
        }
        rootFrame.addView(loadingOverlay)
        renderCategoryChips()
    }

    private fun renderCategoryChips() {
        categoryRow.removeAllViews()
        val cats = listOf(
            ReelCategory.TRENDING to tr("رائج الآن", "Tendances", "Trending"),
            ReelCategory.MOVIES to tr("أفلام", "Films", "Movies"),
            ReelCategory.SERIES to tr("مسلسلات", "Séries", "Series"),
            ReelCategory.ACTION to tr("أكشن", "Action", "Action"),
            ReelCategory.ANIME to tr("أنمي", "Animé", "Anime")
        )
        cats.forEach { (cat, label) ->
            val selected = activeCategory == cat
            val tv = TextView(this).apply {
                text = label
                textSize = 11.5f
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#CBD5E1"))
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(if (selected) R.drawable.wt_bg_chip_active else R.drawable.wt_bg_chip_inactive)
                setPadding(dp(13), dp(5), dp(13), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(7) }
                setOnClickListener {
                    if (activeCategory != cat) {
                        loadCategory(cat, prependVod = null)
                    }
                }
            }
            AnimUtils.attachPressBounce(tv)
            DeviceDisplayUtils.attachTvFocusEffect(tv, 1.06f, 16f, true)
            categoryRow.addView(tv)
        }
    }

    private suspend fun isYoutubeEmbeddable(ytKey: String): Boolean = withContext(Dispatchers.IO) {
        if (ytKey.isBlank() || brokenYoutubeKeys.contains(ytKey)) return@withContext false
        oembedCache[ytKey]?.let { return@withContext it }
        val ok = runCatching {
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$ytKey&format=json")
                .header("User-Agent", "Mozilla/5.0")
                .build()
            oembedClient.newCall(req).execute().use { res ->
                res.isSuccessful
            }
        }.getOrDefault(true)
        oembedCache[ytKey] = ok
        if (!ok) brokenYoutubeKeys.add(ytKey)
        ok
    }

    private fun loadCategory(cat: ReelCategory, prependVod: VodItem?) {
        activeCategory = cat
        renderCategoryChips()
        cancelWatchdog()
        pauseBothSlots()
        currentActivePos = -1
        bottomProgressBar.progress = 0
        loadingOverlay.visibility = View.VISIBLE

        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val rawCandidates = when (cat) {
                ReelCategory.TRENDING -> {
                    val home = OttRepository.fetchHomeSections()
                    (home.popularMovies.take(14) + home.trendingToday.take(10) + home.popularTvShows.take(10))
                        .distinctBy { it.id }
                        .shuffled()
                }
                ReelCategory.MOVIES -> OttRepository.fetchVodCatalogPage(isSeries = false, page = 1, filterCode = "ALL")
                ReelCategory.SERIES -> OttRepository.fetchVodCatalogPage(isSeries = true, page = 1, filterCode = "ALL")
                ReelCategory.ACTION -> OttRepository.fetchVodCatalogPage(isSeries = false, page = 1, filterCode = "ACTION")
                ReelCategory.ANIME -> OttRepository.fetchVodCatalogPage(isSeries = true, page = 1, filterCode = "ANIME")
            }.filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }

            val orderedCandidates = buildList {
                if (prependVod != null) add(prependVod)
                rawCandidates.forEach { v ->
                    if (prependVod == null || v.id != prependVod.id) add(v)
                }
            }.take(26)

            val firstBatch = orderedCandidates.take(10)
            val resolvedFirst = coroutineScope {
                firstBatch.map { vod ->
                    async {
                        val key = OttRepository.fetchTrailerYoutubeKey(vod.id, vod.isSeries)
                        if (key.isNotBlank() && isYoutubeEmbeddable(key)) ReelEntry(vod, key) else null
                    }
                }.awaitAll().filterNotNull()
            }

            if (isFinishing || isDestroyed) return@launch
            items.clear()
            items.addAll(resolvedFirst)
            adapter.notifyDataSetChanged()
            loadingOverlay.visibility = View.GONE

            if (items.isNotEmpty()) {
                viewPager.setCurrentItem(0, false)
                viewPager.post { activateReelAt(0) }
            } else {
                Toast.makeText(
                    this@TrailersReelsActivity,
                    tr("تعذر تحميل التريلرات الآن، حاول مجدداً", "Impossible de charger les Reels", "Couldn't load Reels right now"),
                    Toast.LENGTH_SHORT
                ).show()
            }

            val restBatch = orderedCandidates.drop(10)
            if (restBatch.isNotEmpty()) {
                val resolvedRest = coroutineScope {
                    restBatch.map { vod ->
                        async {
                            val key = OttRepository.fetchTrailerYoutubeKey(vod.id, vod.isSeries)
                            if (key.isNotBlank() && isYoutubeEmbeddable(key)) ReelEntry(vod, key) else null
                        }
                    }.awaitAll().filterNotNull()
                }
                if (!isFinishing && !isDestroyed && resolvedRest.isNotEmpty()) {
                    val existingKeys = items.map { it.youtubeKey }.toHashSet()
                    val fresh = resolvedRest.filter { existingKeys.add(it.youtubeKey) }
                    if (fresh.isNotEmpty()) {
                        val startIdx = items.size
                        items.addAll(fresh)
                        adapter.notifyItemRangeInserted(startIdx, fresh.size)
                        if (currentActivePos == startIdx - 1) {
                            preloadNextVideo(startIdx)
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createPlayerSlot(slotId: Int): ReelPlayerSlot {
        val slot = ReelPlayerSlot(slotId)
        val wv = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val host = request?.url?.host ?: return false
                    return !(host.contains("youtube") || host.contains("youtu.be") || host.contains("googlevideo"))
                }
            }
            addJavascriptInterface(ReelsJsBridge(slotId), "ReyzoBridge")
            setOnTouchListener { _, _ -> false }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        slot.webView = wv
        preloadHost.addView(wv)
        wv.loadDataWithBaseURL(
            "https://www.youtube-nocookie.com",
            buildYoutubeShellHtml(modeString()),
            "text/html",
            "UTF-8",
            null
        )
        return slot
    }

    private fun initDualWebViewPool() {
        activeSlot = createPlayerSlot(1)
        preloadSlot = createPlayerSlot(2)
    }

    private fun slotById(slotId: Int): ReelPlayerSlot? = when {
        activeSlot?.slotId == slotId -> activeSlot
        preloadSlot?.slotId == slotId -> preloadSlot
        else -> null
    }

    private inner class ReelsJsBridge(private val slotId: Int) {
        @JavascriptInterface
        fun onApiReady() {
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                val slot = slotById(slotId) ?: return@post
                slot.apiReady = true
                val pending = slot.pendingCommandJs
                slot.pendingCommandJs = null
                if (!pending.isNullOrBlank()) {
                    slot.webView.evaluateJavascript(pending, null)
                }
            }
        }

        @JavascriptInterface
        fun onVideoCleanPlaying(ytKey: String) {
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                val slot = slotById(slotId) ?: return@post
                if (slot.currentKey != ytKey) return@post

                if (slot.isPreloadMode) {
                    // Preload slot has PASSED the 1.65s YouTube startup bezel while muted & stays playing!
                    slot.isPreloadClean = true
                    slot.isPlayingNow = true
                    return@post
                }

                if (slot === activeSlot) {
                    cancelWatchdog()
                    slot.isPlayingNow = true
                    isCurrentVideoPlaying = true
                    revealActiveVideoCleanly()
                    preloadNextVideo(currentActivePos + 1)
                }
            }
        }

        @JavascriptInterface
        fun onProgress(permille: Int) {
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                val slot = slotById(slotId) ?: return@post
                if (slot === activeSlot && !slot.isPreloadMode) {
                    bottomProgressBar.progress = permille.coerceIn(0, 1000)
                }
            }
        }

        @JavascriptInterface
        fun onVideoError(ytKey: String, _errCode: Int) {
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                handleBrokenVideo(ytKey, fromActiveSlot = (slotById(slotId) === activeSlot))
            }
        }
    }

    private fun runOnSlot(slot: ReelPlayerSlot, js: String) {
        if (slot.apiReady) {
            slot.webView.evaluateJavascript(js, null)
        } else {
            slot.pendingCommandJs = js
        }
    }

    private fun revealActiveVideoCleanly() {
        val h = activeHolder ?: return
        h.trailerSpinner.visibility = View.GONE
        h.ivPosterCover.animate().cancel()
        h.ivPosterCover.animate()
            .alpha(0f)
            .setDuration(220L)
            .start()
    }

    private fun cancelWatchdog() {
        watchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        watchdogRunnable = null
    }

    private fun schedulePlaybackWatchdog(ytKey: String, token: Int) {
        cancelWatchdog()
        val r = Runnable {
            if (isFinishing || isDestroyed) return@Runnable
            if (activeActivationToken != token) return@Runnable
            val slot = activeSlot ?: return@Runnable
            if (slot.currentKey == ytKey && !slot.isPlayingNow) {
                handleBrokenVideo(ytKey, fromActiveSlot = true)
            }
        }
        watchdogRunnable = r
        mainHandler.postDelayed(r, 6500L)
    }

    private fun handleBrokenVideo(ytKey: String, fromActiveSlot: Boolean) {
        if (ytKey.isBlank()) return
        brokenYoutubeKeys.add(ytKey)
        oembedCache[ytKey] = false

        val idx = items.indexOfFirst { it.youtubeKey == ytKey }
        if (idx < 0) return

        if (!fromActiveSlot && idx != currentActivePos) {
            items.removeAt(idx)
            adapter.notifyItemRemoved(idx)
            if (idx < currentActivePos) {
                currentActivePos = (currentActivePos - 1).coerceAtLeast(0)
            }
            preloadSlot?.let {
                it.currentKey = ""
                it.isPreloadClean = false
            }
            preloadNextVideo(currentActivePos + 1)
            return
        }

        cancelWatchdog()
        items.removeAt(idx)
        adapter.notifyItemRemoved(idx)
        activeHolder = null
        currentActivePos = -1

        if (items.isEmpty()) {
            Toast.makeText(
                this,
                tr("لا توجد تريلرات متاحة حالياً في هذا القسم", "Aucune bande-annonce disponible ici", "No playable trailers in this category right now"),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val nextIdx = idx.coerceAtMost(items.lastIndex)
        viewPager.setCurrentItem(nextIdx, false)
        viewPager.post { activateReelAt(nextIdx) }
    }

    private fun pauseBothSlots() {
        activeHolder?.let { prev ->
            prev.ivPosterCover.animate().cancel()
            prev.ivPosterCover.alpha = 1f
            prev.ivPosterCover.scaleX = 1f
            prev.ivPosterCover.scaleY = 1f
            prev.trailerSpinner.visibility = View.GONE
        }
        activeSlot?.let { s ->
            s.isPlayingNow = false
            s.isPreloadClean = false
            runCatching {
                runOnSlot(s, "if(window.reyzoStop){window.reyzoStop();}")
                (s.webView.parent as? ViewGroup)?.removeView(s.webView)
                preloadHost.addView(s.webView)
            }
        }
        preloadSlot?.let { s ->
            s.isPlayingNow = false
            s.isPreloadClean = false
            s.currentKey = ""
            runCatching {
                runOnSlot(s, "if(window.reyzoStop){window.reyzoStop();}")
            }
        }
        activeHolder = null
        isCurrentVideoPlaying = false
    }

    private fun preloadNextVideo(nextPosition: Int) {
        if (nextPosition < 0 || nextPosition >= items.size) return
        val pre = preloadSlot ?: return
        val nextKey = items[nextPosition].youtubeKey
        if (nextKey.isBlank() || brokenYoutubeKeys.contains(nextKey)) return
        if (pre.currentKey == nextKey && pre.isPreloadMode) return

        if (pre.webView.parent !== preloadHost) {
            (pre.webView.parent as? ViewGroup)?.removeView(pre.webView)
            preloadHost.addView(pre.webView)
        }
        pre.currentKey = nextKey
        pre.isPreloadMode = true
        pre.isPreloadClean = false
        pre.isPlayingNow = false
        pre.webView.onResume()
        runOnSlot(pre, "if(window.reyzoPreload){window.reyzoPreload('$nextKey','${modeString()}');}")
    }

    private fun buildYoutubeShellHtml(initialMode: String): String {
        val modeClass = if (initialMode == "fill") "mode-fill" else "mode-cinema"
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; -webkit-tap-highlight-color: transparent; }
                html, body {
                  width: 100vw; height: 100vh; background: #000; overflow: hidden;
                }
                #stage {
                  position: relative; width: 100vw; height: 100vh; overflow: hidden; background: #000;
                }
                /* Clean 16:9 Cinema Frame (DEFAULT) — pushes top title & bottom white handle 100% outside clip! */
                #stage.mode-cinema #frameWrap {
                  position: absolute;
                  top: 46%; left: 50%;
                  width: 96vw; height: 54vw;
                  overflow: hidden;
                  border-radius: 16px;
                  box-shadow: 0 18px 46px rgba(0,0,0,0.82);
                  transform: translate(-50%, -50%);
                  pointer-events: none;
                  background: #000;
                }
                #stage.mode-cinema #frameWrap iframe {
                  position: absolute;
                  top: -120px; left: 0;
                  width: 100%; height: calc(100% + 240px);
                  border: 0;
                  pointer-events: none;
                }
                /* Optional 9:16 Vertical Fill Mode */
                #stage.mode-fill #frameWrap {
                  position: absolute;
                  top: 50%; left: 50%;
                  width: 196vh; height: 122vh;
                  overflow: hidden;
                  transform: translate(-50%, -50%);
                  pointer-events: none;
                  background: #000;
                }
                #stage.mode-fill #frameWrap iframe {
                  width: 100%; height: 100%;
                  border: 0;
                  pointer-events: none;
                }
              </style>
            </head>
            <body>
              <div id="stage" class="$modeClass">
                <div id="frameWrap">
                  <div id="ytPlayer"></div>
                </div>
              </div>
              <script src="https://www.youtube.com/iframe_api"></script>
              <script>
                var player = null;
                var activeKey = '';
                var preloadMode = false;
                var notifiedCleanKey = '';
                var desiredMuted = false;
                var isPlaying = false;
                var pollTimer = null;

                function clearPoll() {
                  if (pollTimer) { clearInterval(pollTimer); pollTimer = null; }
                }

                function startCleanPoll() {
                  clearPoll();
                  var startedAt = Date.now();
                  pollTimer = setInterval(function() {
                    if (!player || !activeKey) return;
                    try {
                      var st = player.getPlayerState ? player.getPlayerState() : -1;
                      var t = player.getCurrentTime ? player.getCurrentTime() : 0;
                      var dur = player.getDuration ? player.getDuration() : 0;

                      if (st === YT.PlayerState.PLAYING) {
                        if (preloadMode) {
                          // Stay MUTED and PLAYING so YouTube's gray || bezel fades out 100% in background!
                          // Never call pauseVideo() during preload, otherwise playVideo() re-flashes || on swipe!
                          if (player.isMuted && !player.isMuted()) player.mute();
                          if (t >= 1.65 || (Date.now() - startedAt) > 2600) {
                            if (notifiedCleanKey !== activeKey) {
                              notifiedCleanKey = activeKey;
                              if (window.ReyzoBridge) ReyzoBridge.onVideoCleanPlaying(activeKey);
                            }
                            if (t > 14) {
                              player.seekTo(2, true);
                            }
                          }
                        } else {
                          isPlaying = true;
                          // Wait until t >= 1.65s (or 2.4s elapsed playing) so YouTube's mobile startup || icon is 100% GONE!
                          if (notifiedCleanKey !== activeKey && (t >= 1.65 || (Date.now() - startedAt) > 2400)) {
                            notifiedCleanKey = activeKey;
                            if (window.ReyzoBridge) ReyzoBridge.onVideoCleanPlaying(activeKey);
                          }
                          if (dur > 1 && window.ReyzoBridge) {
                            var pm = Math.max(0, Math.min(1000, Math.round((t / dur) * 1000)));
                            ReyzoBridge.onProgress(pm);
                          }
                        }
                      }
                    } catch(e) {}
                  }, 140);
                }

                function createOrLoad(key, muteFlag, isPreload) {
                  activeKey = key;
                  preloadMode = !!isPreload;
                  desiredMuted = !!muteFlag;
                  notifiedCleanKey = '';
                  clearPoll();

                  if (!player) {
                    player = new YT.Player('ytPlayer', {
                      host: 'https://www.youtube-nocookie.com',
                      videoId: key,
                      playerVars: {
                        autoplay: 1,
                        mute: (isPreload || muteFlag) ? 1 : 0,
                        controls: 0,
                        fs: 0,
                        rel: 0,
                        modestbranding: 1,
                        iv_load_policy: 3,
                        disablekb: 1,
                        playsinline: 1,
                        cc_load_policy: 0,
                        showinfo: 0,
                        origin: 'https://www.youtube-nocookie.com'
                      },
                      events: {
                        onReady: function(ev) {
                          try {
                            if (preloadMode || desiredMuted) ev.target.mute();
                            else ev.target.unMute();
                            ev.target.playVideo();
                            startCleanPoll();
                          } catch(e) {}
                        },
                        onStateChange: onPlayerStateChange,
                        onError: onPlayerError
                      }
                    });
                  } else {
                    try {
                      if (preloadMode || desiredMuted) player.mute();
                      else player.unMute();
                      player.loadVideoById({ videoId: key, startSeconds: 0 });
                      startCleanPoll();
                    } catch(e) {}
                  }
                }

                function onPlayerStateChange(ev) {
                  var st = ev.data;
                  if (st === YT.PlayerState.PLAYING) {
                    if (!pollTimer) startCleanPoll();
                  } else if (st === YT.PlayerState.ENDED && activeKey) {
                    try {
                      player.seekTo(0, true);
                      player.playVideo();
                    } catch(e) {}
                  }
                }

                function onPlayerError(ev) {
                  clearPoll();
                  if (window.ReyzoBridge && activeKey) {
                    ReyzoBridge.onVideoError(activeKey, ev.data || -1);
                  }
                }

                function onYouTubeIframeAPIReady() {
                  if (window.ReyzoBridge) ReyzoBridge.onApiReady();
                }

                window.reyzoSetMode = function(mode) {
                  var st = document.getElementById('stage');
                  if (st) st.className = (mode === 'fill') ? 'mode-fill' : 'mode-cinema';
                };

                window.reyzoLoadActive = function(key, muted, mode) {
                  window.reyzoSetMode(mode);
                  createOrLoad(key, muted, false);
                };

                window.reyzoPreload = function(key, mode) {
                  window.reyzoSetMode(mode);
                  createOrLoad(key, true, true);
                };

                window.reyzoActivatePreloaded = function(muted, mode, alreadyClean) {
                  window.reyzoSetMode(mode);
                  preloadMode = false;
                  desiredMuted = !!muted;
                  if (!player) return;
                  try {
                    if (desiredMuted) player.mute(); else player.unMute();
                    var st = player.getPlayerState ? player.getPlayerState() : -1;
                    if (alreadyClean && st === YT.PlayerState.PLAYING) {
                      // Already playing with || bezel 100% gone -> ZERO pause/play transition!
                      isPlaying = true;
                      notifiedCleanKey = activeKey;
                      if (window.ReyzoBridge) ReyzoBridge.onVideoCleanPlaying(activeKey);
                      if (!pollTimer) startCleanPoll();
                    } else {
                      notifiedCleanKey = '';
                      if (st !== YT.PlayerState.PLAYING) player.playVideo();
                      isPlaying = true;
                      startCleanPoll();
                    }
                  } catch(e) {}
                };

                window.reyzoTogglePlay = function() {
                  if (!player) return false;
                  try {
                    if (isPlaying) {
                      player.pauseVideo();
                      isPlaying = false;
                    } else {
                      player.playVideo();
                      isPlaying = true;
                    }
                  } catch(e) {}
                  return isPlaying;
                };

                window.reyzoSetMute = function(m) {
                  desiredMuted = !!m;
                  if (!player) return;
                  try { if (m) player.mute(); else player.unMute(); } catch(e) {}
                };

                window.reyzoPause = function() {
                  isPlaying = false;
                  if (player) { try { player.pauseVideo(); } catch(e) {} }
                };

                window.reyzoResume = function() {
                  if (player && !preloadMode) {
                    try {
                      if (desiredMuted) player.mute(); else player.unMute();
                      player.playVideo();
                      isPlaying = true;
                    } catch(e) {}
                  }
                };

                window.reyzoStop = function() {
                  clearPoll();
                  isPlaying = false;
                  if (player) { try { player.stopVideo(); } catch(e) {} }
                };
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun activateReelAt(position: Int) {
        if (position < 0 || position >= items.size) return
        if (currentActivePos == position && activeHolder != null) return

        val entry = items[position]
        if (brokenYoutubeKeys.contains(entry.youtubeKey)) {
            handleBrokenVideo(entry.youtubeKey, fromActiveSlot = true)
            return
        }

        val rv = viewPager.getChildAt(0) as? RecyclerView ?: return
        val holder = rv.findViewHolderForAdapterPosition(position) as? ReelsPagerAdapter.ReelViewHolder
            ?: run {
                viewPager.postDelayed({ if (!isFinishing && !isDestroyed) activateReelAt(position) }, 90L)
                return
            }

        cancelWatchdog()
        activeActivationToken++
        val token = activeActivationToken
        currentActivePos = position
        bottomProgressBar.progress = 0

        activeHolder?.let { prev ->
            if (prev !== holder) {
                prev.ivPosterCover.animate().cancel()
                prev.ivPosterCover.alpha = 1f
                prev.ivPosterCover.scaleX = 1f
                prev.ivPosterCover.scaleY = 1f
                prev.trailerSpinner.visibility = View.GONE
            }
        }

        // Check if preloadSlot already warmed this exact video -> INSTANT CHROME-FREE SWAP!
        val canInstantSwap = preloadSlot != null &&
            preloadSlot?.currentKey == entry.youtubeKey &&
            preloadSlot?.apiReady == true

        if (canInstantSwap) {
            val oldActive = activeSlot
            val hotPreload = preloadSlot!!
            val alreadyClean = hotPreload.isPreloadClean

            // Quietly move oldActive back to preloadHost and mute/stop it
            oldActive?.let { old ->
                old.isPlayingNow = false
                old.isPreloadMode = true
                old.isPreloadClean = false
                runOnSlot(old, "if(window.reyzoStop){window.reyzoStop();}")
                (old.webView.parent as? ViewGroup)?.removeView(old.webView)
                preloadHost.addView(old.webView)
            }

            activeSlot = hotPreload
            preloadSlot = oldActive
            hotPreload.isPreloadMode = false

            (hotPreload.webView.parent as? ViewGroup)?.removeView(hotPreload.webView)
            holder.trailerPlayerSlot.removeAllViews()
            holder.trailerPlayerSlot.addView(hotPreload.webView)
            holder.trailerPlayerSlot.visibility = View.VISIBLE
            activeHolder = holder
            isCurrentVideoPlaying = true

            holder.ivPosterCover.animate().cancel()
            holder.ivPosterCover.alpha = 1f
            holder.trailerSpinner.visibility = if (alreadyClean) View.GONE else View.VISIBLE

            hotPreload.webView.onResume()
            runOnSlot(
                hotPreload,
                "if(window.reyzoActivatePreloaded){window.reyzoActivatePreloaded($isMuted,'${modeString()}',$alreadyClean);}"
            )
            if (!alreadyClean) {
                schedulePlaybackWatchdog(entry.youtubeKey, token)
            }
            preloadNextVideo(position + 1)
            return
        }

        // Warm-shell active load with subtle cinematic Ken Burns poster zoom while YouTube clears its 1.65s startup bezel
        val slot = activeSlot ?: return
        slot.isPreloadMode = false
        slot.isPreloadClean = false
        slot.isPlayingNow = false
        slot.currentKey = entry.youtubeKey

        (slot.webView.parent as? ViewGroup)?.removeView(slot.webView)
        holder.trailerPlayerSlot.removeAllViews()
        holder.trailerPlayerSlot.addView(slot.webView)
        holder.trailerPlayerSlot.visibility = View.VISIBLE
        activeHolder = holder
        isCurrentVideoPlaying = true

        holder.ivPosterCover.animate().cancel()
        holder.ivPosterCover.alpha = 1f
        holder.ivPosterCover.scaleX = 1f
        holder.ivPosterCover.scaleY = 1f
        holder.ivPosterCover.animate()
            .scaleX(1.06f)
            .scaleY(1.06f)
            .setDuration(2200L)
            .start()
        holder.trailerSpinner.visibility = View.VISIBLE

        slot.webView.onResume()
        runOnSlot(slot, "if(window.reyzoLoadActive){window.reyzoLoadActive('${entry.youtubeKey}',$isMuted,'${modeString()}');}")
        schedulePlaybackWatchdog(entry.youtubeKey, token)
        preloadNextVideo(position + 1)
    }

    private fun toggleMute() {
        isMuted = !isMuted
        activeSlot?.let { s ->
            runOnSlot(s, "if(window.reyzoSetMute){window.reyzoSetMute($isMuted);}")
        }
        activeHolder?.let { h ->
            h.ivMute.setImageResource(if (isMuted) R.drawable.ic_wt_speaker_off else R.drawable.ic_wt_speaker_on)
            h.ivMute.setColorFilter(if (isMuted) Color.parseColor("#FF6B74") else Color.WHITE)
        }
    }

    private fun openWatchNow(vod: VodItem) {
        activeSlot?.let { runOnSlot(it, "if(window.reyzoPause){window.reyzoPause();}") }
        startActivity(Intent(this, ContentDetailActivity::class.java).apply {
            putExtra(ContentDetailActivity.EXTRA_VOD, vod)
        })
    }

    private fun openWatchParty(vod: VodItem) {
        activeSlot?.let { runOnSlot(it, "if(window.reyzoPause){window.reyzoPause();}") }
        startActivity(Intent(this, WatchRoomActivity::class.java).apply {
            putExtra("tmdb_id", vod.id)
            putExtra("direct_movie_launch", true)
            putExtra(WatchRoomActivity.EXTRA_STREAM_TITLE, vod.title)
            putExtra(WatchRoomActivity.EXTRA_IS_HOST, true)
        })
    }

    override fun onPause() {
        cancelWatchdog()
        activeSlot?.let {
            runCatching {
                runOnSlot(it, "if(window.reyzoPause){window.reyzoPause();}")
                it.webView.onPause()
            }
        }
        preloadSlot?.let {
            runCatching {
                runOnSlot(it, "if(window.reyzoPause){window.reyzoPause();}")
                it.webView.onPause()
            }
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (currentActivePos >= 0 && isCurrentVideoPlaying) {
            activeSlot?.let {
                runCatching {
                    it.webView.onResume()
                    runOnSlot(it, "if(window.reyzoResume){window.reyzoResume();}")
                }
            }
        }
    }

    override fun onDestroy() {
        cancelWatchdog()
        loadJob?.cancel()
        listOfNotNull(activeSlot, preloadSlot).forEach { slot ->
            runCatching {
                slot.webView.loadUrl("about:blank")
                (slot.webView.parent as? ViewGroup)?.removeView(slot.webView)
                slot.webView.destroy()
            }
        }
        activeSlot = null
        preloadSlot = null
        super.onDestroy()
    }

    private inner class ReelsPagerAdapter : RecyclerView.Adapter<ReelsPagerAdapter.ReelViewHolder>() {

        inner class ReelViewHolder(
            val container: FrameLayout,
            val trailerPlayerSlot: FrameLayout,
            val ivPosterCover: ImageView,
            val gestureCatcher: View,
            val centerPulseIcon: ImageView,
            val trailerSpinner: ProgressBar,
            val tvTypeBadge: TextView,
            val tvRatingBadge: TextView,
            val tvTitle: TextView,
            val tvOverview: TextView,
            val btnWatchNow: LinearLayout,
            val btnParty: LinearLayout,
            val btnFavorite: LinearLayout,
            val ivFavorite: ImageView,
            val btnMute: LinearLayout,
            val ivMute: ImageView,
            val btnShare: LinearLayout
        ) : RecyclerView.ViewHolder(container)

        @SuppressLint("ClickableViewAccessibility")
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReelViewHolder {
            val ctx = parent.context
            val root = FrameLayout(ctx).apply {
                setBackgroundColor(Color.BLACK)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val playerSlot = FrameLayout(ctx).apply {
                setBackgroundColor(Color.BLACK)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(playerSlot)

            val ivPosterCover = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(ivPosterCover)

            root.addView(View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.parseColor("#B5000000"),
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                        Color.parseColor("#9906050A"),
                        Color.parseColor("#F5050408")
                    )
                )
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            })

            val gestureCatcher = View(ctx).apply {
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(gestureCatcher)

            val centerPulse = ImageView(ctx).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#AA000000"))
                    setStroke(dp(1), Color.parseColor("#44FFFFFF"))
                }
                setPadding(dp(18), dp(18), dp(18), dp(18))
                alpha = 0f
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER)
            }
            root.addView(centerPulse)

            val spinner = ProgressBar(ctx).apply {
                indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
            }
            root.addView(spinner)

            val actionRail = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.END
                ).apply {
                    marginEnd = dp(14)
                    bottomMargin = dp(40)
                }
            }

            fun makeRailButton(iconRes: Int, label: String, accentBg: Boolean = false): Pair<LinearLayout, ImageView> {
                val col = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(14) }
                }
                val circle = FrameLayout(ctx).apply {
                    background = if (accentBg) {
                        GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(Color.parseColor("#FF2E3B"), Color.parseColor("#B80710"))
                        ).apply { shape = GradientDrawable.OVAL }
                    } else {
                        LiquidGlassDrawable(
                            cornerRadiusPx = 999f,
                            style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                            strokeWidthPx = dpF(1f)
                        )
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(46), dp(46))
                }
                val iv = ImageView(ctx).apply {
                    setImageResource(iconRes)
                    setColorFilter(Color.WHITE)
                    layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                }
                circle.addView(iv)
                col.addView(circle)
                col.addView(TextView(ctx).apply {
                    text = label
                    setTextColor(Color.WHITE)
                    textSize = 10.5f
                    typeface = fontBold ?: Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setShadowLayer(4f, 0f, 1f, Color.BLACK)
                    setPadding(0, dp(4), 0, 0)
                })
                AnimUtils.attachPressBounce(col)
                DeviceDisplayUtils.attachTvFocusEffect(col, 1.08f, 23f, true)
                return col to iv
            }

            val (btnParty, _) = makeRailButton(R.drawable.ic_wt_people, tr("سهرة", "Party", "Party"), accentBg = true)
            val (btnFav, ivFav) = makeRailButton(R.drawable.ic_mylist_add, tr("قائمتي", "Ma liste", "My List"))
            val (btnMute, ivMute) = makeRailButton(R.drawable.ic_wt_speaker_on, tr("الصوت", "Audio", "Sound"))
            val (btnShare, _) = makeRailButton(R.drawable.ic_wt_share, tr("مشاركة", "Partager", "Share"))

            actionRail.addView(btnParty)
            actionRail.addView(btnFav)
            actionRail.addView(btnMute)
            actionRail.addView(btnShare)
            root.addView(actionRail)

            val bottomInfo = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.START
                ).apply {
                    marginStart = dp(16)
                    marginEnd = dp(80)
                    bottomMargin = dp(38)
                }
            }

            val badgesRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(7) }
            }
            val tvType = TextView(ctx).apply {
                textSize = 10f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#E50914"))
                }
                setPadding(dp(9), dp(3), dp(9), dp(3))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(7) }
            }
            val tvRating = TextView(ctx).apply {
                textSize = 11f
                setTextColor(Color.parseColor("#FDE047"))
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#66000000"))
                    setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                }
                setPadding(dp(9), dp(3), dp(9), dp(3))
            }
            badgesRow.addView(tvType)
            badgesRow.addView(tvRating)
            bottomInfo.addView(badgesRow)

            val tvTitle = TextView(ctx).apply {
                textSize = 22f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setShadowLayer(6f, 0f, 2f, Color.BLACK)
            }
            bottomInfo.addView(tvTitle)

            val tvOverview = TextView(ctx).apply {
                textSize = 12.5f
                setTextColor(Color.parseColor("#E2E8F0"))
                typeface = fontReg ?: Typeface.DEFAULT
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setShadowLayer(4f, 0f, 1f, Color.BLACK)
                setPadding(0, dp(4), 0, dp(14))
            }
            bottomInfo.addView(tvOverview)

            val btnWatchNow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#FFFFFF"), Color.parseColor("#E2E8F0"))
                ).apply { cornerRadius = 999f }
                setPadding(dp(20), dp(11), dp(22), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            btnWatchNow.addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_play_watch_now)
                setColorFilter(Color.parseColor("#111318"))
                layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(8) }
            })
            btnWatchNow.addView(TextView(ctx).apply {
                text = tr("شاهد الآن", "Regarder maintenant", "Watch Now")
                setTextColor(Color.parseColor("#111318"))
                textSize = 13.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            AnimUtils.attachPressBounce(btnWatchNow)
            DeviceDisplayUtils.attachTvFocusEffect(btnWatchNow, 1.05f, 22f, true)
            bottomInfo.addView(btnWatchNow)
            root.addView(bottomInfo)

            return ReelViewHolder(
                container = root,
                trailerPlayerSlot = playerSlot,
                ivPosterCover = ivPosterCover,
                gestureCatcher = gestureCatcher,
                centerPulseIcon = centerPulse,
                trailerSpinner = spinner,
                tvTypeBadge = tvType,
                tvRatingBadge = tvRating,
                tvTitle = tvTitle,
                tvOverview = tvOverview,
                btnWatchNow = btnWatchNow,
                btnParty = btnParty,
                btnFavorite = btnFav,
                ivFavorite = ivFav,
                btnMute = btnMute,
                ivMute = ivMute,
                btnShare = btnShare
            )
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onBindViewHolder(holder: ReelViewHolder, position: Int) {
            val vod = items[position].vod
            val posterUrl = vod.posterUrl.ifBlank { vod.backdropUrl }

            holder.ivPosterCover.animate().cancel()
            holder.ivPosterCover.alpha = 1f
            holder.ivPosterCover.scaleX = 1f
            holder.ivPosterCover.scaleY = 1f
            holder.centerPulseIcon.animate().cancel()
            holder.centerPulseIcon.visibility = View.GONE
            if (!isFinishing && !isDestroyed) {
                Glide.with(holder.ivPosterCover)
                    .load(posterUrl)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .centerCrop()
                    .into(holder.ivPosterCover)
            }

            holder.tvTypeBadge.text = if (vod.isSeries) {
                tr("مسلسل • HD", "SÉRIE • HD", "SERIES • HD")
            } else {
                tr("فيلم • HD", "FILM • HD", "MOVIE • HD")
            }
            val ratingText = vod.rating.ifBlank { "7.8" }
            val yearText = vod.year.take(4).ifBlank { "2026" }
            holder.tvRatingBadge.text = "★ $ratingText  •  $yearText"
            holder.tvTitle.text = vod.title
            holder.tvOverview.text = vod.description.ifBlank {
                tr("شاهد بجودة عالية مع الترجمة على Reyzo TV", "Regardez en HD avec sous-titres sur Reyzo TV", "Stream in Full HD with subtitles on Reyzo TV")
            }

            fun refreshFavIcon() {
                val fav = OttRepository.isChannelFavorite(vod.id) || SessionManager.getFavoriteIds(this@TrailersReelsActivity).contains(vod.id)
                holder.ivFavorite.setImageResource(if (fav) R.drawable.ic_mylist_check else R.drawable.ic_mylist_add)
                holder.ivFavorite.setColorFilter(if (fav) Color.parseColor("#FF2E3B") else Color.WHITE)
            }
            refreshFavIcon()

            fun pulseCenterIcon(iconRes: Int, tintColor: Int, keepVisible: Boolean = false) {
                holder.centerPulseIcon.animate().cancel()
                holder.centerPulseIcon.setImageResource(iconRes)
                holder.centerPulseIcon.setColorFilter(tintColor)
                holder.centerPulseIcon.visibility = View.VISIBLE
                holder.centerPulseIcon.alpha = 0.95f
                holder.centerPulseIcon.scaleX = 0.78f
                holder.centerPulseIcon.scaleY = 0.78f
                if (keepVisible) {
                    holder.centerPulseIcon.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(180L)
                        .start()
                } else {
                    holder.centerPulseIcon.animate()
                        .scaleX(1.12f)
                        .scaleY(1.12f)
                        .alpha(0f)
                        .setDuration(480L)
                        .withEndAction { holder.centerPulseIcon.visibility = View.GONE }
                        .start()
                }
            }

            val gd = GestureDetector(this@TrailersReelsActivity, object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    val slot = activeSlot ?: return true
                    slot.webView.evaluateJavascript(
                        "window.reyzoTogglePlay ? window.reyzoTogglePlay() : false"
                    ) { result ->
                        val playing = result?.contains("true") == true
                        isCurrentVideoPlaying = playing
                        if (!playing) {
                            holder.ivPosterCover.animate().cancel()
                            holder.ivPosterCover.animate().alpha(0.88f).setDuration(140L).start()
                            pulseCenterIcon(R.drawable.ic_wt_play, Color.WHITE, keepVisible = true)
                        } else {
                            pulseCenterIcon(R.drawable.ic_wt_pause, Color.WHITE, keepVisible = false)
                            // Wait 950ms so YouTube's resume bezel completely fades before revealing live video
                            holder.container.postDelayed({
                                if (isCurrentVideoPlaying && activeHolder === holder) {
                                    holder.ivPosterCover.animate().cancel()
                                    holder.ivPosterCover.animate().alpha(0f).setDuration(220L).start()
                                }
                            }, 950L)
                        }
                    }
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    val alreadyFav = OttRepository.isChannelFavorite(vod.id)
                    if (!alreadyFav) {
                        OttRepository.toggleFavoriteVod(vod, this@TrailersReelsActivity)
                        refreshFavIcon()
                    }
                    pulseCenterIcon(R.drawable.ic_mylist_check, Color.parseColor("#FF2E3B"), keepVisible = false)
                    return true
                }
            })
            holder.gestureCatcher.setOnTouchListener { _, event ->
                gd.onTouchEvent(event)
                true
            }

            holder.ivMute.setImageResource(if (isMuted) R.drawable.ic_wt_speaker_off else R.drawable.ic_wt_speaker_on)
            holder.ivMute.setColorFilter(if (isMuted) Color.parseColor("#FF6B74") else Color.WHITE)

            holder.btnWatchNow.setOnClickListener { openWatchNow(vod) }
            holder.btnParty.setOnClickListener { openWatchParty(vod) }
            holder.btnMute.setOnClickListener { toggleMute() }
            holder.btnFavorite.setOnClickListener {
                val nowFav = OttRepository.toggleFavoriteVod(vod, this@TrailersReelsActivity)
                refreshFavIcon()
                val msg = if (nowFav) getString(R.string.fav_added) else getString(R.string.fav_removed)
                Toast.makeText(this@TrailersReelsActivity, msg, Toast.LENGTH_SHORT).show()
            }
            holder.btnShare.setOnClickListener {
                val mediaType = if (vod.isSeries) "tv" else "movie"
                val cleanId = vod.id.filter { it.isDigit() }.ifBlank { vod.id }
                val baseApi = com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')
                val shareUrl = "$baseApi/reel/$mediaType/$cleanId"
                val shareMsg = tr(
                    "شاهد «${vod.title}» (${yearText}) على REYZO TV:\n$shareUrl",
                    "Regarde « ${vod.title} » (${yearText}) sur REYZO TV :\n$shareUrl",
                    "Watch \"${vod.title}\" (${yearText}) on REYZO TV:\n$shareUrl"
                )
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, vod.title)
                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                }, vod.title))
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
