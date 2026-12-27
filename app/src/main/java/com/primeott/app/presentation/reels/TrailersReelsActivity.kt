package com.primeott.app.presentation.reels

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * TrailersReelsActivity v3 — تجربة Reyzo Reels السينمائية الحقيقية (فيديو 100% مضمون بدون أي أزرار YouTube!):
 * • تصفية ذكية متوازية تعرض فقط الأفلام والمسلسلات التي تملك تريلر فيديو حقيقي على TMDB (لا بطاقات صامتة أبداً!)
 * • تشغيل مباشر عبر youtube-nocookie.com/embed مع controls=0 وقص عمودي 9:16 يملأ الشاشة بالكامل
 * • إخفاء ستارة البوستر تلقائياً بمجرد تحميل الإطار (onPageFinished) بدون أي تعليق على الصورة الثابتة
 * • تحكم أصلي عبر postMessage: لمسة واحدة إيقاف/تشغيل، لمسة مزدوجة إعجاب مع نبضة قلب، وكتم/تشغيل فوري بدون إعادة تحميل
 */
class TrailersReelsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_START_VOD = "extra_start_vod"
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

    private var activeCategory = ReelCategory.TRENDING
    private var isMuted = false
    private var isFillMode = true
    private var isCurrentVideoPlaying = true
    private var currentActivePos = -1
    private var lang = "ar"
    private var fontBold: Typeface? = null
    private var fontReg: Typeface? = null

    private lateinit var rootFrame: FrameLayout
    private lateinit var viewPager: ViewPager2
    private lateinit var categoryRow: LinearLayout
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var adapter: ReelsPagerAdapter

    private val items = mutableListOf<ReelEntry>()
    private var loadJob: Job? = null
    private var initialStartVod: VodItem? = null

    private var activeTrailerWebView: WebView? = null
    private var activeWebViewHost: FrameLayout? = null
    private var activeHolder: ReelsPagerAdapter.ReelViewHolder? = null
    private var currentLoadedYoutubeKey: String = ""

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density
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
        loadCategory(ReelCategory.TRENDING, prependVod = initialStartVod)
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

        // Clean 9:16 Fill / 16:9 Cinema Toggle
        val btnScaleToggle = TextView(this).apply {
            text = "9:16"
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
                activeTrailerWebView?.evaluateJavascript(
                    "if(window.reyzoSetMode){window.reyzoSetMode(${if (isFillMode) "'fill'" else "'cinema'"});}",
                    null
                )
            }
        }
        AnimUtils.attachPressBounce(btnScaleToggle)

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

    private fun loadCategory(cat: ReelCategory, prependVod: VodItem?) {
        activeCategory = cat
        renderCategoryChips()
        detachAndPauseWebView()
        currentActivePos = -1
        loadingOverlay.visibility = View.VISIBLE

        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val rawCandidates = when (cat) {
                ReelCategory.TRENDING -> {
                    val home = OttRepository.fetchHomeSections()
                    (home.popularMovies.take(12) + home.trendingToday.take(10) + home.popularTvShows.take(8))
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
            }.take(24)

            // Resolve real YouTube trailer keys in parallel — ONLY keep titles that ACTUALLY have a trailer video!
            val firstBatch = orderedCandidates.take(10)
            val resolvedFirst = coroutineScope {
                firstBatch.map { vod ->
                    async {
                        val key = OttRepository.fetchTrailerYoutubeKey(vod.id, vod.isSeries)
                        if (key.isNotBlank()) ReelEntry(vod, key) else null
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

            // Quietly resolve the remaining candidates in background and append to feed
            val restBatch = orderedCandidates.drop(10)
            if (restBatch.isNotEmpty()) {
                val resolvedRest = coroutineScope {
                    restBatch.map { vod ->
                        async {
                            val key = OttRepository.fetchTrailerYoutubeKey(vod.id, vod.isSeries)
                            if (key.isNotBlank()) ReelEntry(vod, key) else null
                        }
                    }.awaitAll().filterNotNull()
                }
                if (!isFinishing && !isDestroyed && resolvedRest.isNotEmpty()) {
                    val startIdx = items.size
                    items.addAll(resolvedRest)
                    adapter.notifyItemRangeInserted(startIdx, resolvedRest.size)
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensureTrailerWebView(): WebView {
        activeTrailerWebView?.let { return it }
        return WebView(this).apply {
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

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url == null || url == "about:blank") return
                    // Always reveal the live playing video cleanly — never stay trapped on static poster!
                    val h = activeHolder ?: return
                    h.container.postDelayed({
                        if (activeHolder === h && !isFinishing && !isDestroyed) {
                            h.trailerSpinner.visibility = View.GONE
                            h.ivPosterCover.animate().cancel()
                            h.ivPosterCover.animate().alpha(0f).setDuration(360L).start()
                            // Ensure playback starts cleanly via postMessage command as backup
                            view?.evaluateJavascript(
                                "if(window.reyzoPlay){window.reyzoPlay();}",
                                null
                            )
                        }
                    }, 750L)
                }
            }
            setOnTouchListener { _, _ -> false }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            activeTrailerWebView = this
        }
    }

    private fun detachAndPauseWebView() {
        activeHolder?.let { prev ->
            prev.ivPosterCover.animate().cancel()
            prev.ivPosterCover.alpha = 1f
            prev.trailerSpinner.visibility = View.GONE
        }
        activeTrailerWebView?.let { wv ->
            runCatching {
                wv.loadUrl("about:blank")
                wv.onPause()
            }
            (wv.parent as? ViewGroup)?.removeView(wv)
        }
        activeWebViewHost = null
        activeHolder = null
        currentLoadedYoutubeKey = ""
        isCurrentVideoPlaying = false
    }

    private fun buildDirectChromelessEmbedHtml(ytKey: String, muted: Boolean, fillMode: Boolean): String {
        val muteVal = if (muted) "1" else "0"
        val modeClass = if (fillMode) "mode-fill" else "mode-cinema"
        val embedSrc = "https://www.youtube-nocookie.com/embed/$ytKey" +
            "?autoplay=1&mute=$muteVal&playsinline=1&controls=0&rel=0" +
            "&modestbranding=1&iv_load_policy=3&fs=0&disablekb=1" +
            "&loop=1&playlist=$ytKey&enablejsapi=1"

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                html, body {
                  width: 100vw; height: 100vh; background: #000; overflow: hidden;
                }
                #stage {
                  position: relative; width: 100vw; height: 100vh; overflow: hidden; background: #000;
                }
                /* Full-bleed vertical 9:16 cinema crop — completely hides YouTube title, channel & watermark */
                #stage.mode-fill #frameWrap {
                  position: absolute;
                  top: 50%; left: 50%;
                  width: 194vh; height: 118vh;
                  transform: translate(-50%, -50%);
                  pointer-events: none;
                }
                #stage.mode-fill iframe {
                  width: 100%; height: 100%; border: 0;
                }
                /* Clean widescreen 16:9 cinema crop — hides top/bottom YouTube bars */
                #stage.mode-cinema #frameWrap {
                  position: absolute;
                  top: 45%; left: 50%;
                  width: 96vw; height: 54vw;
                  overflow: hidden;
                  border-radius: 18px;
                  box-shadow: 0 14px 40px rgba(0,0,0,0.75);
                  transform: translate(-50%, -50%);
                  pointer-events: none;
                }
                #stage.mode-cinema iframe {
                  position: absolute;
                  top: -26%; left: -4%;
                  width: 108%; height: 152%;
                  border: 0;
                }
              </style>
            </head>
            <body>
              <div id="stage" class="$modeClass">
                <div id="frameWrap">
                  <iframe
                    id="ytFrame"
                    src="$embedSrc"
                    allow="autoplay; encrypted-media; picture-in-picture"
                    allowfullscreen>
                  </iframe>
                </div>
              </div>
              <script>
                var playing = true;
                function ytCmd(func) {
                  var f = document.getElementById('ytFrame');
                  if (f && f.contentWindow) {
                    f.contentWindow.postMessage(JSON.stringify({event:'command', func:func, args:[]}), '*');
                  }
                }
                window.reyzoPlay = function() { playing = true; ytCmd('playVideo'); };
                window.reyzoTogglePlay = function() {
                  if (playing) { ytCmd('pauseVideo'); playing = false; }
                  else { ytCmd('playVideo'); playing = true; }
                  return playing;
                };
                window.reyzoSetMute = function(m) {
                  ytCmd(m ? 'mute' : 'unMute');
                };
                window.reyzoSetMode = function(mode) {
                  var st = document.getElementById('stage');
                  if (st) st.className = (mode === 'cinema') ? 'mode-cinema' : 'mode-fill';
                };
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun activateReelAt(position: Int) {
        if (position < 0 || position >= items.size) return
        if (currentActivePos == position && activeWebViewHost != null) return
        currentActivePos = position

        detachAndPauseWebView()
        val entry = items[position]

        val rv = viewPager.getChildAt(0) as? RecyclerView ?: return
        val holder = rv.findViewHolderForAdapterPosition(position) as? ReelsPagerAdapter.ReelViewHolder
            ?: run {
                viewPager.postDelayed({ if (currentActivePos == position) activateReelAt(position) }, 120L)
                return
            }

        activeHolder = holder
        isCurrentVideoPlaying = true
        holder.ivPosterCover.alpha = 1f
        holder.trailerSpinner.visibility = View.VISIBLE

        currentLoadedYoutubeKey = entry.youtubeKey
        val wv = ensureTrailerWebView()
        (wv.parent as? ViewGroup)?.removeView(wv)
        holder.trailerPlayerSlot.removeAllViews()
        holder.trailerPlayerSlot.addView(wv)
        holder.trailerPlayerSlot.visibility = View.VISIBLE
        activeWebViewHost = holder.trailerPlayerSlot
        wv.onResume()
        wv.loadDataWithBaseURL(
            "https://www.youtube-nocookie.com",
            buildDirectChromelessEmbedHtml(entry.youtubeKey, isMuted, isFillMode),
            "text/html",
            "UTF-8",
            null
        )
    }

    private fun toggleMute() {
        isMuted = !isMuted
        activeTrailerWebView?.evaluateJavascript(
            "if(window.reyzoSetMute){window.reyzoSetMute($isMuted);}",
            null
        )
        activeHolder?.let { h ->
            h.ivMute.setImageResource(if (isMuted) R.drawable.ic_wt_speaker_off else R.drawable.ic_wt_speaker_on)
            h.ivMute.setColorFilter(if (isMuted) Color.parseColor("#FF6B74") else Color.WHITE)
        }
    }

    private fun openWatchNow(vod: VodItem) {
        detachAndPauseWebView()
        startActivity(Intent(this, ContentDetailActivity::class.java).apply {
            putExtra(ContentDetailActivity.EXTRA_VOD, vod)
        })
    }

    private fun openWatchParty(vod: VodItem) {
        detachAndPauseWebView()
        startActivity(Intent(this, WatchRoomActivity::class.java).apply {
            putExtra("tmdb_id", vod.id)
            putExtra("direct_movie_launch", true)
            putExtra(WatchRoomActivity.EXTRA_STREAM_TITLE, vod.title)
            putExtra(WatchRoomActivity.EXTRA_IS_HOST, true)
        })
    }

    override fun onPause() {
        activeTrailerWebView?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (currentActivePos >= 0 && currentLoadedYoutubeKey.isNotBlank()) {
            activeTrailerWebView?.onResume()
        }
    }

    override fun onDestroy() {
        loadJob?.cancel()
        activeTrailerWebView?.let { wv ->
            runCatching {
                wv.loadUrl("about:blank")
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.destroy()
            }
        }
        activeTrailerWebView = null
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

            // 1. Full-Bleed Edge-to-Edge Live Video Layer
            val playerSlot = FrameLayout(ctx).apply {
                setBackgroundColor(Color.BLACK)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(playerSlot)

            // 2. Crisp Poster Cover Curtain (automatically fades out on WebView page finish!)
            val ivPosterCover = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(ivPosterCover)

            // 3. Soft Top & Bottom Cinema Scrims (center remains 100% crisp & transparent!)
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

            // 4. Transparent Native Gesture Layer (Single Tap = Play/Pause, Double Tap = Heart Like!)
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
                    setColor(Color.parseColor("#99000000"))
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

            // 5. Floating Glass Action Rail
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
            val (btnFav, ivFav) = makeRailButton(R.drawable.ic_heart_outline, tr("قائمتي", "Ma liste", "My List"))
            val (btnMute, ivMute) = makeRailButton(R.drawable.ic_wt_speaker_on, tr("الصوت", "Audio", "Sound"))
            val (btnShare, _) = makeRailButton(R.drawable.ic_wt_share, tr("مشاركة", "Partager", "Share"))

            actionRail.addView(btnParty)
            actionRail.addView(btnFav)
            actionRail.addView(btnMute)
            actionRail.addView(btnShare)
            root.addView(actionRail)

            // 6. Bottom Info + Primary Watch Now CTA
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

            holder.ivPosterCover.alpha = 1f
            Glide.with(holder.ivPosterCover)
                .load(posterUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(holder.ivPosterCover)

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
                holder.ivFavorite.setImageResource(if (fav) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
                holder.ivFavorite.setColorFilter(if (fav) Color.parseColor("#FF2E3B") else Color.WHITE)
            }
            refreshFavIcon()

            fun pulseCenterIcon(iconRes: Int, tintColor: Int) {
                holder.centerPulseIcon.animate().cancel()
                holder.centerPulseIcon.setImageResource(iconRes)
                holder.centerPulseIcon.setColorFilter(tintColor)
                holder.centerPulseIcon.visibility = View.VISIBLE
                holder.centerPulseIcon.alpha = 0.95f
                holder.centerPulseIcon.scaleX = 0.72f
                holder.centerPulseIcon.scaleY = 0.72f
                holder.centerPulseIcon.animate()
                    .scaleX(1.12f)
                    .scaleY(1.12f)
                    .alpha(0f)
                    .setDuration(550L)
                    .withEndAction { holder.centerPulseIcon.visibility = View.GONE }
                    .start()
            }

            val gd = GestureDetector(this@TrailersReelsActivity, object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    activeTrailerWebView?.evaluateJavascript(
                        "window.reyzoTogglePlay ? window.reyzoTogglePlay() : false"
                    ) { result ->
                        val playing = result?.contains("true") == true
                        isCurrentVideoPlaying = playing
                        pulseCenterIcon(
                            if (playing) R.drawable.ic_wt_play else R.drawable.ic_wt_pause,
                            Color.WHITE
                        )
                    }
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    val alreadyFav = OttRepository.isChannelFavorite(vod.id)
                    if (!alreadyFav) {
                        OttRepository.toggleFavoriteVod(vod, this@TrailersReelsActivity)
                        refreshFavIcon()
                    }
                    pulseCenterIcon(R.drawable.ic_heart_filled, Color.parseColor("#FF2E3B"))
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
                val shareMsg = tr(
                    "شاهد «${vod.title}» (${yearText}) بجودة عالية على تطبيق Reyzo TV!",
                    "Regarde « ${vod.title} » (${yearText}) en HD sur Reyzo TV !",
                    "Watch \"${vod.title}\" (${yearText}) in HD on Reyzo TV!"
                )
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                }, vod.title))
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
