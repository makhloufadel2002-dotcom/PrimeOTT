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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * TrailersReelsActivity v2 — تجربة Reyzo Reels السينمائية بملء الشاشة (بدون أي واجهة أو أزرار من YouTube!):
 * • عرض فيديو عمودي بملء الشاشة 9:16 (Edge-to-Edge TikTok / Netflix Clips Style) مع خيار التبديل لوضع 16:9 النظيف
 * • ستارة بوستر ذكية تبقى ظاهرة حتى يبدأ الفيديو فعلياً ثم تتلاشى بسلاسة (بدون شاشة سوداء أو زر تشغيل YouTube)
 * • لمسة واحدة للإيقاف/التشغيل + لمسة مزدوجة للإضافة للمفضلة مع نبضة قلب متوهجة
 * • شريط تقدّم قرمزي نحيف في أسفل الشاشة وشريط إجراءات زجاجي أنيق (سهرة، قائمتي، الصوت، الوضع، مشاركة)
 */
class TrailersReelsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_START_VOD = "extra_start_vod"
        fun createIntent(context: Context, startVod: VodItem? = null): Intent =
            Intent(context, TrailersReelsActivity::class.java).apply {
                if (startVod != null) putExtra(EXTRA_START_VOD, startVod)
            }
    }

    private enum class ReelCategory { TRENDING, MOVIES, SERIES, ACTION, ANIME }

    private var activeCategory = ReelCategory.TRENDING
    private var isMuted = false
    private var isFillMode = true // true = 9:16 edge-to-edge full-screen fill, false = clean cropped cinema 16:9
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

    private val items = mutableListOf<VodItem>()
    private var loadJob: Job? = null
    private var initialStartVod: VodItem? = null

    // Single recycled full-bleed WebView moved strictly to the active reel page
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

        // 2. Top Minimal Floating Header (Back + Brand + Category Chips)
        val topOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#CC000000"), Color.parseColor("#55000000"), Color.TRANSPARENT)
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

        // Clean Fill / 16:9 Cinema Toggle Pill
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
            setBackgroundColor(Color.parseColor("#E607060A"))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(ProgressBar(this@TrailersReelsActivity).apply {
                indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
            })
            addView(TextView(this@TrailersReelsActivity).apply {
                text = tr("جاري تحضير الريلز السينمائية...", "Préparation des Reels...", "Loading Reels...")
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
            val fetched = when (cat) {
                ReelCategory.TRENDING -> {
                    val home = OttRepository.fetchHomeSections()
                    (home.trendingToday + home.popularMovies.take(8) + home.popularTvShows.take(6))
                        .distinctBy { it.id }
                        .shuffled()
                }
                ReelCategory.MOVIES -> OttRepository.fetchVodCatalogPage(isSeries = false, page = 1, filterCode = "ALL")
                ReelCategory.SERIES -> OttRepository.fetchVodCatalogPage(isSeries = true, page = 1, filterCode = "ALL")
                ReelCategory.ACTION -> OttRepository.fetchVodCatalogPage(isSeries = false, page = 1, filterCode = "ACTION")
                ReelCategory.ANIME -> OttRepository.fetchVodCatalogPage(isSeries = true, page = 1, filterCode = "ANIME")
            }

            if (isFinishing || isDestroyed) return@launch
            items.clear()
            if (prependVod != null) {
                items.add(prependVod)
            }
            fetched
                .filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }
                .filterNot { prependVod != null && it.id == prependVod.id }
                .take(24)
                .forEach { items.add(it) }

            adapter.notifyDataSetChanged()
            loadingOverlay.visibility = View.GONE

            if (items.isNotEmpty()) {
                viewPager.setCurrentItem(0, false)
                viewPager.post { activateReelAt(0) }
            } else {
                Toast.makeText(
                    this@TrailersReelsActivity,
                    tr("تعذر تحميل التريلرات الآن", "Impossible de charger les Reels", "Couldn't load Reels right now"),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private inner class ReyzoPlayerJsBridge {
        @JavascriptInterface
        fun onStateChanged(state: Int) {
            runOnUiThread {
                val h = activeHolder ?: return@runOnUiThread
                when (state) {
                    1 -> { // YT.PlayerState.PLAYING — reveal clean full-screen video and hide poster curtain!
                        isCurrentVideoPlaying = true
                        h.trailerSpinner.visibility = View.GONE
                        h.ivPosterCover.animate().cancel()
                        h.ivPosterCover.animate().alpha(0f).setDuration(320L).start()
                    }
                    2 -> { // PAUSED
                        isCurrentVideoPlaying = false
                    }
                    3 -> { // BUFFERING
                        h.trailerSpinner.visibility = View.VISIBLE
                    }
                }
            }
        }

        @JavascriptInterface
        fun onProgress(pct: Int) {
            runOnUiThread {
                activeHolder?.progressBar?.progress = pct.coerceIn(0, 1000)
            }
        }

        @JavascriptInterface
        fun onError() {
            runOnUiThread {
                val h = activeHolder ?: return@runOnUiThread
                h.trailerSpinner.visibility = View.GONE
                // Gracefully keep high-res poster with Ken Burns cinema motion if trailer embed blocked
                h.ivPosterCover.animate().cancel()
                h.ivPosterCover.alpha = 1f
                h.ivPosterCover.scaleX = 1.0f
                h.ivPosterCover.scaleY = 1.0f
                h.ivPosterCover.animate().scaleX(1.12f).scaleY(1.12f).setDuration(9000L).start()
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
            settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            addJavascriptInterface(ReyzoPlayerJsBridge(), "ReyzoBridge")
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return true // Never let user accidentally navigate away from native Reels!
                }
            }
            // Disable direct touches on WebView so YouTube's internal tap overlay NEVER shows!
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
            prev.ivPosterCover.scaleX = 1f
            prev.ivPosterCover.scaleY = 1f
            prev.trailerSpinner.visibility = View.GONE
            prev.progressBar.progress = 0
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

    private fun buildChromelessReelHtml(ytKey: String, muted: Boolean, fillMode: Boolean): String {
        val muteVal = if (muted) 1 else 0
        val modeClass = if (fillMode) "mode-fill" else "mode-cinema"
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                html, body {
                  width: 100vw; height: 100vh; background: #000; overflow: hidden;
                  display: flex; align-items: center; justify-content: center;
                }
                #stage {
                  position: relative; width: 100vw; height: 100vh; overflow: hidden; background: #000;
                }
                /* Full-bleed vertical 9:16 crop — completely hides YouTube title bar, logo, and related overlays */
                #stage.mode-fill #playerWrap {
                  position: absolute;
                  top: 50%; left: 50%;
                  width: 196vh; height: 112vh;
                  transform: translate(-50%, -50%);
                  pointer-events: none;
                }
                /* Clean widescreen 16:9 cinema crop — still trims top/bottom YouTube chrome bars cleanly */
                #stage.mode-cinema #playerWrap {
                  position: absolute;
                  top: 46%; left: 50%;
                  width: 100vw; height: 56.25vw;
                  overflow: hidden;
                  border-radius: 16px;
                  transform: translate(-50%, -50%);
                  pointer-events: none;
                }
                #stage.mode-cinema #player {
                  position: absolute;
                  top: -28%; left: -4%;
                  width: 108%; height: 156%;
                  border: 0;
                }
                #stage.mode-fill #player {
                  width: 100%; height: 100%; border: 0;
                }
              </style>
            </head>
            <body>
              <div id="stage" class="$modeClass">
                <div id="playerWrap"><div id="player"></div></div>
              </div>
              <script src="https://www.youtube.com/iframe_api"></script>
              <script>
                var ytPlayer = null;
                var isPlaying = false;
                function onYouTubeIframeAPIReady() {
                  ytPlayer = new YT.Player('player', {
                    videoId: '$ytKey',
                    playerVars: {
                      autoplay: 1,
                      mute: $muteVal,
                      controls: 0,
                      showinfo: 0,
                      rel: 0,
                      iv_load_policy: 3,
                      modestbranding: 1,
                      playsinline: 1,
                      fs: 0,
                      disablekb: 1,
                      loop: 1,
                      playlist: '$ytKey'
                    },
                    events: {
                      onReady: function(e) {
                        if ($muteVal === 1) e.target.mute(); else e.target.unMute();
                        e.target.playVideo();
                      },
                      onStateChange: function(e) {
                        isPlaying = (e.data === 1);
                        if (window.ReyzoBridge) ReyzoBridge.onStateChanged(e.data);
                      },
                      onError: function() {
                        if (window.ReyzoBridge) ReyzoBridge.onError();
                      }
                    }
                  });
                }
                window.reyzoTogglePlay = function() {
                  if (!ytPlayer) return false;
                  if (isPlaying) { ytPlayer.pauseVideo(); isPlaying = false; }
                  else { ytPlayer.playVideo(); isPlaying = true; }
                  return isPlaying;
                };
                window.reyzoSetMute = function(m) {
                  if (!ytPlayer) return;
                  if (m) ytPlayer.mute(); else ytPlayer.unMute();
                };
                window.reyzoSetMode = function(mode) {
                  var st = document.getElementById('stage');
                  if (!st) return;
                  st.className = (mode === 'cinema') ? 'mode-cinema' : 'mode-fill';
                };
                setInterval(function() {
                  try {
                    if (ytPlayer && ytPlayer.getDuration && ytPlayer.getCurrentTime) {
                      var d = ytPlayer.getDuration();
                      var c = ytPlayer.getCurrentTime();
                      if (d > 0 && window.ReyzoBridge) {
                        ReyzoBridge.onProgress(Math.round((c / d) * 1000));
                      }
                    }
                  } catch(e) {}
                }, 400);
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
        val vod = items[position]

        val rv = viewPager.getChildAt(0) as? RecyclerView ?: return
        val holder = rv.findViewHolderForAdapterPosition(position) as? ReelsPagerAdapter.ReelViewHolder
            ?: run {
                viewPager.postDelayed({ if (currentActivePos == position) activateReelAt(position) }, 120L)
                return
            }

        activeHolder = holder
        holder.ivPosterCover.alpha = 1f
        holder.trailerSpinner.visibility = View.VISIBLE
        holder.progressBar.progress = 0

        lifecycleScope.launch {
            val ytKey = OttRepository.fetchTrailerYoutubeKey(vod.id, vod.isSeries)
            if (isFinishing || isDestroyed || currentActivePos != position) return@launch

            if (ytKey.isNotBlank()) {
                currentLoadedYoutubeKey = ytKey
                val wv = ensureTrailerWebView()
                (wv.parent as? ViewGroup)?.removeView(wv)
                holder.trailerPlayerSlot.removeAllViews()
                holder.trailerPlayerSlot.addView(wv)
                holder.trailerPlayerSlot.visibility = View.VISIBLE
                activeWebViewHost = holder.trailerPlayerSlot
                wv.onResume()
                wv.loadDataWithBaseURL(
                    "https://www.youtube.com",
                    buildChromelessReelHtml(ytKey, isMuted, isFillMode),
                    "text/html",
                    "UTF-8",
                    null
                )
            } else {
                holder.trailerSpinner.visibility = View.GONE
                holder.trailerPlayerSlot.visibility = View.GONE
                holder.ivPosterCover.animate().cancel()
                holder.ivPosterCover.scaleX = 1.0f
                holder.ivPosterCover.scaleY = 1.0f
                holder.ivPosterCover.animate().scaleX(1.12f).scaleY(1.12f).setDuration(9000L).start()
            }

            // Pre-warm next reel's trailer key silently
            items.getOrNull(position + 1)?.let { nextVod ->
                launch { OttRepository.fetchTrailerYoutubeKey(nextVod.id, nextVod.isSeries) }
            }
        }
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
            val btnShare: LinearLayout,
            val progressBar: ProgressBar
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

            // 1. Full-Bleed Edge-to-Edge Video Layer
            val playerSlot = FrameLayout(ctx).apply {
                setBackgroundColor(Color.BLACK)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(playerSlot)

            // 2. Crisp Poster Cover Curtain (fades out automatically the exact moment video starts playing!)
            val ivPosterCover = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(ivPosterCover)

            // 3. Soft Cinema Top & Bottom Scrims (keeps middle 65% crystal clear for full-bleed trailer!)
            root.addView(View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.parseColor("#B0000000"),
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

            // 4. Transparent Native Gesture Layer (Single Tap = Play/Pause, Double Tap = Like Heart Burst!)
            val gestureCatcher = View(ctx).apply {
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(gestureCatcher)

            // Center animated Play/Pause/Heart pulse icon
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

            // 5. Right/End Floating Frosted Glass Action Rail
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

            // 6. Bottom Info & Primary Watch CTA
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
                    setColor(Color.parseColor("#55000000"))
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

            // 7. Ultra-Thin 2.5dp Glowing Crimson Cinema Progress Bar at Bottom Edge
            val progressBar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 1000
                progress = 0
                progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
                progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(3),
                    Gravity.BOTTOM
                ).apply { bottomMargin = dp(6) }
            }
            root.addView(progressBar)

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
                btnShare = btnShare,
                progressBar = progressBar
            )
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onBindViewHolder(holder: ReelViewHolder, position: Int) {
            val vod = items[position]
            val posterUrl = vod.posterUrl.ifBlank { vod.backdropUrl }

            holder.ivPosterCover.alpha = 1f
            holder.ivPosterCover.scaleX = 1f
            holder.ivPosterCover.scaleY = 1f
            Glide.with(holder.ivPosterCover)
                .load(posterUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(holder.ivPosterCover)

            holder.tvTypeBadge.text = if (vod.isSeries) {
                tr("مسلسل", "SÉRIE", "SERIES")
            } else {
                tr("فيلم", "FILM", "MOVIE")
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

            // Native Single Tap (Play/Pause) + Double Tap (Heart Like Burst!)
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
