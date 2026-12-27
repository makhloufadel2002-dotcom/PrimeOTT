package com.primeott.app.presentation.reels

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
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
import kotlinx.coroutines.launch

/**
 * TrailersReelsActivity — تغذية تريلرات عمودية بملء الشاشة (Reyzo Reels):
 * • سحب عمودي سلس مثل Reels / TikTok لاكتشاف الأفلام والمسلسلات في ثوانٍ
 * • خلفية سينمائية داكنة متوهجة من البوستر + إطار تريلر YouTube عالي الوضوح يعمل للصفحة النشطة فقط
 * • شريط إجراءات زجاجي جانبي: شاهد الآن، Watch Party مباشر، المفضلة، كتم/تشغيل الصوت، والمشاركة
 * • فلاتر فورية في الأعلى: رائج / أفلام / مسلسلات / أكشن / أنمي
 */
class TrailersReelsActivity : AppCompatActivity() {

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, TrailersReelsActivity::class.java)
    }

    private enum class ReelCategory { TRENDING, MOVIES, SERIES, ACTION, ANIME }

    private var activeCategory = ReelCategory.TRENDING
    private var isMuted = false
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

    // Single recycled WebView moved strictly to the currently active reel page (zero audio overlap & low RAM!)
    private var activeTrailerWebView: WebView? = null
    private var activeWebViewHost: FrameLayout? = null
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

        lang = SessionManager.getLanguage(this).ifBlank { "ar" }
        fontBold = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_bold) }.getOrNull()
        fontReg = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_egular) }.getOrNull()

        buildUi()
        setContentView(rootFrame)
        loadCategory(ReelCategory.TRENDING)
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

        // 2. Top Translucent Overlay Header (Back + Brand + Category Chips)
        val topOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#E6000000"), Color.parseColor("#88000000"), Color.TRANSPARENT)
            )
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }
        ViewCompat.setOnApplyWindowInsetsListener(topOverlay) { v, insets ->
            val topInset = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()).top
            v.setPadding(0, topInset + dp(8), 0, dp(14))
            insets
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(14), dp(10))
        }

        val btnBack = FrameLayout(this).apply {
            background = LiquidGlassDrawable(
                cornerRadiusPx = 999f,
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            setOnClickListener { finish() }
        }
        btnBack.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(Color.WHITE)
            rotation = if (lang == "ar") 180f else 0f
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.08f, 19f, true)

        val brandPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandPill.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_reels_clapper)
            setColorFilter(Color.parseColor("#FF4B55"))
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(7) }
        })
        brandPill.addView(TextView(this).apply {
            text = tr("ريلز ريزو", "Reyzo Reels", "Reyzo Reels")
            setTextColor(Color.WHITE)
            textSize = 17.5f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            letterSpacing = 0.02f
        })

        headerRow.addView(btnBack)
        headerRow.addView(brandPill)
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

        // 3. Loading State Overlay
        loadingOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#CC08060A"))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(ProgressBar(this@TrailersReelsActivity).apply {
                indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
            })
            addView(TextView(this@TrailersReelsActivity).apply {
                text = tr("جاري تحضير التريلرات السينمائية...", "Préparation des bandes-annonces...", "Loading cinema trailers...")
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
                textSize = 12f
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#CBD5E1"))
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(if (selected) R.drawable.wt_bg_chip_active else R.drawable.wt_bg_chip_inactive)
                setPadding(dp(14), dp(6), dp(14), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(7) }
                setOnClickListener {
                    if (activeCategory != cat) {
                        loadCategory(cat)
                    }
                }
            }
            AnimUtils.attachPressBounce(tv)
            DeviceDisplayUtils.attachTvFocusEffect(tv, 1.06f, 16f, true)
            categoryRow.addView(tv)
        }
    }

    private fun loadCategory(cat: ReelCategory) {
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
            items.addAll(fetched.filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }.take(24))
            adapter.notifyDataSetChanged()
            loadingOverlay.visibility = View.GONE

            if (items.isNotEmpty()) {
                viewPager.setCurrentItem(0, false)
                viewPager.post { activateReelAt(0) }
            } else {
                Toast.makeText(
                    this@TrailersReelsActivity,
                    tr("تعذر تحميل التريلرات الآن، حاول مجدداً", "Impossible de charger les bandes-annonces", "Couldn't load trailers right now"),
                    Toast.LENGTH_SHORT
                ).show()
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
            }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            activeTrailerWebView = this
        }
    }

    private fun detachAndPauseWebView() {
        activeTrailerWebView?.let { wv ->
            runCatching {
                wv.loadUrl("about:blank")
                wv.onPause()
            }
            (wv.parent as? ViewGroup)?.removeView(wv)
        }
        activeWebViewHost = null
        currentLoadedYoutubeKey = ""
    }

    private fun buildEmbedHtml(ytKey: String, muted: Boolean): String {
        val muteVal = if (muted) "1" else "0"
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                html, body { margin:0; padding:0; width:100%; height:100%; background:#000; overflow:hidden; }
                iframe { position:absolute; top:0; left:0; width:100%; height:100%; border:0; }
              </style>
            </head>
            <body>
              <iframe
                id="ytplayer"
                src="https://www.youtube-nocookie.com/embed/$ytKey?autoplay=1&mute=$muteVal&playsinline=1&rel=0&modestbranding=1&controls=1&loop=1&playlist=$ytKey&enablejsapi=1"
                allow="autoplay; encrypted-media; picture-in-picture"
                allowfullscreen>
              </iframe>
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

        holder.trailerSpinner.visibility = View.VISIBLE
        holder.btnOpenYoutubeFallback.visibility = View.GONE

        lifecycleScope.launch {
            val ytKey = OttRepository.fetchTrailerYoutubeKey(vod.id, vod.isSeries)
            if (isFinishing || isDestroyed || currentActivePos != position) return@launch

            holder.trailerSpinner.visibility = View.GONE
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
                    "https://www.youtube-nocookie.com",
                    buildEmbedHtml(ytKey, isMuted),
                    "text/html",
                    "UTF-8",
                    null
                )
                holder.btnOpenYoutubeFallback.visibility = View.VISIBLE
                holder.btnOpenYoutubeFallback.setOnClickListener {
                    runCatching {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$ytKey")))
                    }
                }
            } else {
                holder.trailerPlayerSlot.visibility = View.GONE
                holder.btnOpenYoutubeFallback.visibility = View.GONE
                // Gentle Ken Burns cinema zoom on backdrop when no YouTube trailer exists
                holder.ivPosterBackdrop.animate().cancel()
                holder.ivPosterBackdrop.scaleX = 1.0f
                holder.ivPosterBackdrop.scaleY = 1.0f
                holder.ivPosterBackdrop.animate().scaleX(1.10f).scaleY(1.10f).setDuration(9000L).start()
            }

            // Pre-warm next item's trailer key quietly in background
            items.getOrNull(position + 1)?.let { nextVod ->
                launch { OttRepository.fetchTrailerYoutubeKey(nextVod.id, nextVod.isSeries) }
            }
        }
    }

    private fun toggleMute() {
        isMuted = !isMuted
        val key = currentLoadedYoutubeKey
        if (key.isNotBlank()) {
            activeTrailerWebView?.loadDataWithBaseURL(
                "https://www.youtube-nocookie.com",
                buildEmbedHtml(key, isMuted),
                "text/html",
                "UTF-8",
                null
            )
        }
        adapter.notifyDataSetChanged()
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
            val ivPosterBackdrop: ImageView,
            val trailerCard: FrameLayout,
            val trailerPlayerSlot: FrameLayout,
            val ivCardPosterPreview: ImageView,
            val trailerSpinner: ProgressBar,
            val btnOpenYoutubeFallback: TextView,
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

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReelViewHolder {
            val ctx = parent.context
            val root = FrameLayout(ctx).apply {
                setBackgroundColor(Color.parseColor("#08070B"))
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            // Ambient full-bleed backdrop image (darkened cinema glow)
            val ivBg = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = 0.42f
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            root.addView(ivBg)

            // Cinema atmospheric vignette scrim
            root.addView(View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(
                        Color.parseColor("#D808070B"),
                        Color.parseColor("#4408070B"),
                        Color.parseColor("#9908070B"),
                        Color.parseColor("#F507060A")
                    )
                )
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            })

            // Center 16:9 Cinema Trailer Showcase Card (rounded OLED frame with subtle crimson glass stroke)
            val screenW = resources.displayMetrics.widthPixels
            val cardW = screenW - dp(24)
            val cardH = ((cardW * 9f) / 16f).toInt().coerceIn(dp(200), dp(290))

            val trailerCard = FrameLayout(ctx).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(20f)
                    setColor(Color.parseColor("#121016"))
                    setStroke(dp(1), Color.parseColor("#38FFFFFF"))
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(20f))
                    }
                }
                clipToOutline = true
                elevation = dpF(10f)
                layoutParams = FrameLayout.LayoutParams(cardW, cardH, Gravity.CENTER).apply {
                    bottomMargin = dp(48)
                }
            }

            val ivCardPreview = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            trailerCard.addView(ivCardPreview)

            val playerSlot = FrameLayout(ctx).apply {
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            trailerCard.addView(playerSlot)

            val spinner = ProgressBar(ctx).apply {
                indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
            }
            trailerCard.addView(spinner)

            val btnYtExternal = TextView(ctx).apply {
                text = "HD ↗"
                setTextColor(Color.WHITE)
                textSize = 10.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#AA0B0A10"))
                    setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                }
                setPadding(dp(9), dp(4), dp(9), dp(4))
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    topMargin = dp(10)
                    marginEnd = dp(10)
                }
            }
            trailerCard.addView(btnYtExternal)
            root.addView(trailerCard)

            // Side Floating Action Rail (Watch Party, My List, Mute, Share)
            val actionRail = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.END
                ).apply {
                    marginEnd = dp(14)
                    bottomMargin = dp(38)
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
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 10.5f
                    typeface = fontBold ?: Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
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

            // Bottom Info + Watch Now Primary CTA Column
            val bottomInfo = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.START
                ).apply {
                    marginStart = dp(16)
                    marginEnd = dp(80)
                    bottomMargin = dp(36)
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
                    setColor(Color.parseColor("#CCDF0914"))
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
                    setColor(Color.parseColor("#33FFFFFF"))
                }
                setPadding(dp(9), dp(3), dp(9), dp(3))
            }
            badgesRow.addView(tvType)
            badgesRow.addView(tvRating)
            bottomInfo.addView(badgesRow)

            val tvTitle = TextView(ctx).apply {
                textSize = 21f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }
            bottomInfo.addView(tvTitle)

            val tvOverview = TextView(ctx).apply {
                textSize = 12.5f
                setTextColor(Color.parseColor("#CBD5E1"))
                typeface = fontReg ?: Typeface.DEFAULT
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(5), 0, dp(14))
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
                text = tr("شاهد الفيلم الآن", "Regarder maintenant", "Watch Now")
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
                ivPosterBackdrop = ivBg,
                trailerCard = trailerCard,
                trailerPlayerSlot = playerSlot,
                ivCardPosterPreview = ivCardPreview,
                trailerSpinner = spinner,
                btnOpenYoutubeFallback = btnYtExternal,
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

        override fun onBindViewHolder(holder: ReelViewHolder, position: Int) {
            val vod = items[position]
            val bgUrl = vod.backdropUrl.ifBlank { vod.posterUrl }
            val posterUrl = vod.posterUrl.ifBlank { vod.backdropUrl }

            Glide.with(holder.ivPosterBackdrop)
                .load(posterUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(holder.ivPosterBackdrop)

            Glide.with(holder.ivCardPosterPreview)
                .load(bgUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(holder.ivCardPosterPreview)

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
                tr("اكتشف هذا العمل بجودة عالية مع الترجمة على Reyzo TV", "Regardez ce titre en HD avec sous-titres sur Reyzo TV", "Stream in Full HD with subtitles on Reyzo TV")
            }

            fun refreshFavIcon() {
                val fav = OttRepository.isChannelFavorite(vod.id) || SessionManager.getFavoriteIds(this@TrailersReelsActivity).contains(vod.id)
                holder.ivFavorite.setImageResource(if (fav) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
                holder.ivFavorite.setColorFilter(if (fav) Color.parseColor("#FF2E3B") else Color.WHITE)
            }
            refreshFavIcon()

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
