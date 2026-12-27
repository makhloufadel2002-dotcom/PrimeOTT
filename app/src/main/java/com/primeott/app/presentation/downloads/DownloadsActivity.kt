package com.primeott.app.presentation.downloads

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.DownloadedVodRecord
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LiquidGlassDrawable
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.player.ActiveDownloadState
import com.primeott.app.presentation.player.DownloadStatus
import com.primeott.app.presentation.player.MovieDownloadManager
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * DownloadsActivity — مركز التحميلات الكامل بأسلوب Netflix الفاخر:
 * • خلفية OLED القرمزية الداكنة الموحدة (@drawable/wt_bg_screen) مع بطاقات داكنة مدخّنة أنيقة (بدون أي إيموجي)
 * • شريط مساحة التخزين الذكي (مساحة Reyzo TV مقابل المساحة الحرة في الهاتف)
 * • تبويبات فلترة فورية (الكل / أفلام / مسلسلات / قيد التحميل) مع عدّادات حية
 * • تجميع ذكي لحلقات نفس المسلسل في بطاقة واحدة قابلة للفتح والطي مثل Netflix
 * • تشغيل فوري 100% بدون إنترنت مع البوستر المحفوظ محلياً والترجمة المدمجة تلقائياً
 */
class DownloadsActivity : AppCompatActivity() {

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, DownloadsActivity::class.java)
    }

    private enum class FilterTab { ALL, MOVIES, SERIES, ACTIVE }

    private var currentFilter = FilterTab.ALL
    private var isEditMode = false
    private val expandedSeriesIds = HashSet<String>()

    private lateinit var rootCanvas: FrameLayout
    private lateinit var mainColumn: LinearLayout
    private lateinit var btnEdit: TextView
    private lateinit var tvStorageSummary: TextView
    private lateinit var tvDlPrefsPill: TextView
    private lateinit var barReyzoSegment: View
    private lateinit var barOtherSegment: View
    private lateinit var barFreeSegment: View
    private lateinit var tabsRow: LinearLayout
    private lateinit var contentContainer: LinearLayout

    private var fontBold: Typeface? = null
    private var fontReg: Typeface? = null
    private var lang: String = "ar"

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
        MovieDownloadManager.restorePersistedTasks(this)

        buildLayout()
        setContentView(rootCanvas)

        // Live observer for real-time download progress, speed, and instant completion refresh
        lifecycleScope.launch {
            MovieDownloadManager.activeDownloads.collect {
                if (!isFinishing && !isDestroyed) {
                    renderAll()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        renderAll()
    }

    private fun buildLayout() {
        val dir = if (lang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        rootCanvas = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.wt_bg_screen)
            layoutDirection = dir
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val maxW = if (DeviceDisplayUtils.isLargeScreen(this)) dp(680) else ViewGroup.LayoutParams.MATCH_PARENT
        mainColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = dir
            layoutParams = FrameLayout.LayoutParams(
                maxW,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER_HORIZONTAL
            )
        }

        ViewCompat.setOnApplyWindowInsetsListener(mainColumn) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 1. Top Header Bar
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val btnBack = FrameLayout(this).apply {
            background = LiquidGlassDrawable(
                cornerRadiusPx = 999f,
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setOnClickListener { finish() }
        }
        btnBack.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(Color.WHITE)
            rotation = if (lang == "ar") 180f else 0f
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.08f, 20f, true)

        val titleIconWrap = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dpF(11f)
                setColor(Color.parseColor("#33E50914"))
                setStroke(dp(1), Color.parseColor("#88E50914"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                marginStart = dp(12)
                marginEnd = dp(10)
            }
        }
        titleIconWrap.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_download_cinema)
            setColorFilter(Color.parseColor("#FF4B55"))
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        })

        val tvHeaderTitle = TextView(this).apply {
            text = tr("التحميلات", "Mes téléchargements", "My Downloads")
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnSettings = FrameLayout(this).apply {
            background = LiquidGlassDrawable(
                cornerRadiusPx = 999f,
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { showDownloadSettingsSheet() }
        }
        btnSettings.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_wt_settings)
            setColorFilter(Color.parseColor("#E2E8F0"))
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnSettings)
        DeviceDisplayUtils.attachTvFocusEffect(btnSettings, 1.08f, 19f, true)

        btnEdit = TextView(this).apply {
            textSize = 12.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = LiquidGlassDrawable(
                cornerRadiusPx = 999f,
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            setPadding(dp(14), dp(7), dp(14), dp(7))
            setOnClickListener {
                isEditMode = !isEditMode
                renderAll()
            }
        }
        AnimUtils.attachPressBounce(btnEdit)
        DeviceDisplayUtils.attachTvFocusEffect(btnEdit, 1.06f, 18f, true)

        headerRow.addView(btnBack)
        headerRow.addView(titleIconWrap)
        headerRow.addView(tvHeaderTitle)
        headerRow.addView(btnSettings)
        headerRow.addView(btnEdit)
        mainColumn.addView(headerRow)

        // 2. Netflix-Style Smart Storage Bar Card
        val storageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = LiquidGlassDrawable(
                cornerRadiusPx = dpF(18f),
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            setPadding(dp(16), dp(13), dp(16), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(16)
                marginEnd = dp(16)
                bottomMargin = dp(12)
            }
        }

        val storageTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(9) }
        }
        storageTopRow.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_storage)
            setColorFilter(Color.parseColor("#FF4B55"))
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
        })
        tvStorageSummary = TextView(this).apply {
            textSize = 11.8f
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        storageTopRow.addView(tvStorageSummary)
        storageCard.addView(storageTopRow)

        // 3-Segment Storage Bar (Reyzo Crimson | System Slate | Free Dark)
        val barContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#24FFFFFF"))
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, 999f)
                }
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)).apply {
                bottomMargin = dp(9)
            }
        }
        barReyzoSegment = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FF3B47"), Color.parseColor("#D80814"))
            )
        }
        barOtherSegment = View(this).apply { setBackgroundColor(Color.parseColor("#64748B")) }
        barFreeSegment = View(this).apply { setBackgroundColor(Color.parseColor("#18161C")) }
        barContainer.addView(barReyzoSegment, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        barContainer.addView(barOtherSegment, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 40f))
        barContainer.addView(barFreeSegment, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 59f))
        storageCard.addView(barContainer)

        val legendRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun addLegendDot(colorHex: String, label: String) {
            legendRow.addView(View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(colorHex))
                }
                layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(5) }
            })
            legendRow.addView(TextView(this).apply {
                text = label
                textSize = 10.5f
                setTextColor(Color.parseColor("#94A3B8"))
                typeface = fontReg ?: Typeface.DEFAULT
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(12) }
            })
        }
        addLegendDot("#E50914", "Reyzo TV")
        addLegendDot("#64748B", tr("النظام", "Système", "Used"))
        addLegendDot("#2A2730", tr("متاح", "Libre", "Free"))
        legendRow.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })
        tvDlPrefsPill = TextView(this).apply {
            textSize = 10f
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
            setOnClickListener { showDownloadSettingsSheet() }
        }
        AnimUtils.attachPressBounce(tvDlPrefsPill)
        legendRow.addView(tvDlPrefsPill)
        storageCard.addView(legendRow)
        mainColumn.addView(storageCard)

        // 3. Filter Tabs Scroll Row
        val tabsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), 0, dp(16), 0)
        }
        tabsScroll.addView(tabsRow)
        mainColumn.addView(tabsScroll)

        // 4. Main Scrollable Downloads List
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(2), dp(16), dp(28))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scroll.addView(contentContainer)
        mainColumn.addView(scroll)

        rootCanvas.addView(mainColumn)
    }

    private fun renderAll() {
        val activeMap = MovieDownloadManager.activeDownloads.value
        val activeList = activeMap.values.filter {
            it.status == DownloadStatus.PREPARING ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.PAUSED ||
                it.status == DownloadStatus.MERGING ||
                it.status == DownloadStatus.FAILED
        }
        val savedAll = SessionManager.getDownloadedMovies(this)
            .filter { MovieDownloadManager.isRecordPlayable(this, it) }
        val savedMovies = savedAll.filter { !it.isSeries }
        val savedSeriesEps = savedAll.filter { it.isSeries }

        // Edit button text
        btnEdit.visibility = if (savedAll.isNotEmpty()) View.VISIBLE else View.GONE
        btnEdit.text = if (isEditMode) tr("تم", "Terminer", "Done") else tr("إدارة", "Gérer", "Manage")
        btnEdit.background = LiquidGlassDrawable(
            cornerRadiusPx = 999f,
            style = if (isEditMode) LiquidGlassDrawable.Style.CRIMSON_ACTIVE else LiquidGlassDrawable.Style.FROSTED_LIGHT,
            strokeWidthPx = dpF(1f)
        )

        // Update Netflix-style storage bar
        updateStorageMeter()

        // Rebuild Filter Tabs with live counts
        renderFilterTabs(
            allCount = savedAll.size + activeList.size,
            moviesCount = savedMovies.size,
            seriesCount = savedSeriesEps.map { it.vodId }.distinct().size,
            activeCount = activeList.size
        )

        contentContainer.removeAllViews()

        val showActive = currentFilter == FilterTab.ALL || currentFilter == FilterTab.ACTIVE
        val showMovies = currentFilter == FilterTab.ALL || currentFilter == FilterTab.MOVIES
        val showSeries = currentFilter == FilterTab.ALL || currentFilter == FilterTab.SERIES

        var renderedAny = false

        // A. Active / In-Progress Downloads
        if (showActive && activeList.isNotEmpty()) {
            renderedAny = true
            contentContainer.addView(makeSectionTitle(tr("جاري التحميل الآن", "Téléchargements en cours", "Downloading Now")))
            activeList.forEach { dl ->
                contentContainer.addView(buildActiveDownloadCard(dl))
            }
        }

        // B. Downloaded Movies
        if (showMovies && savedMovies.isNotEmpty()) {
            renderedAny = true
            contentContainer.addView(makeSectionTitle(tr("الأفلام المحمّلة", "Films téléchargés", "Downloaded Movies")))
            savedMovies.forEach { rec ->
                contentContainer.addView(buildDownloadedMovieCard(rec))
            }
        }

        // C. Downloaded Series (Smart Netflix Grouping by Show!)
        if (showSeries && savedSeriesEps.isNotEmpty()) {
            renderedAny = true
            contentContainer.addView(makeSectionTitle(tr("المسلسلات المحمّلة", "Séries téléchargées", "Downloaded Series")))
            val grouped = savedSeriesEps.groupBy { it.vodId }
            grouped.forEach { (seriesId, eps) ->
                val sortedEps = eps.sortedWith(compareBy<DownloadedVodRecord> { it.season }.thenBy { it.episode })
                contentContainer.addView(buildSeriesGroupCard(seriesId, sortedEps))
            }
        }

        // D. Empty State (Netflix Cinema Style)
        if (!renderedAny) {
            contentContainer.addView(buildEmptyStateCard())
        }
    }

    private fun refreshDlPrefsBadge() {
        val prefs = getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
        val wifiOnly = prefs.getBoolean("dl_wifi_only", false)
        val quality = prefs.getString("dl_pref_quality", "auto") ?: "auto"
        val qLabel = when (quality) {
            "1080p" -> "1080p"
            "720p" -> "720p"
            "480p" -> "480p"
            else -> tr("تلقائي", "Auto", "Auto")
        }
        tvDlPrefsPill.text = if (wifiOnly) "Wi-Fi • $qLabel" else qLabel
    }

    private fun showDownloadSettingsSheet() {
        val prefs = getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
        var wifiOnly = prefs.getBoolean("dl_wifi_only", false)
        var selectedQuality = prefs.getString("dl_pref_quality", "auto") ?: "auto"
        val dir = if (lang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        val sheet = BottomSheetDialog(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = dir
            setBackgroundResource(R.drawable.wt_bg_sheet)
            setPadding(dp(22), dp(14), dp(22), dp(26))
            minimumWidth = resources.displayMetrics.widthPixels
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(View(this).apply {
            setBackgroundResource(R.drawable.wt_bg_chat_system)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(16)
            }
        })
        root.addView(TextView(this).apply {
            text = tr("إعدادات التحميل الذكي", "Paramètres de téléchargement", "Download Settings")
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = tr(
                "تحكّم في استهلاك البيانات وجودة الحفظ للمشاهدة بدون إنترنت",
                "Contrôlez vos données mobiles et la qualité hors ligne",
                "Control data usage and preferred offline video quality"
            )
            setTextColor(Color.parseColor("#8D99AE"))
            textSize = 12f
            typeface = fontReg ?: Typeface.DEFAULT
            setPadding(0, dp(3), 0, dp(16))
        })

        // Wi-Fi Only Row
        val wifiRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.wt_bg_glass_card)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        val wifiTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(12)
            }
        }
        wifiTextCol.addView(TextView(this).apply {
            text = tr("التحميل عبر Wi-Fi فقط", "Télécharger en Wi-Fi uniquement", "Wi-Fi Only Downloads")
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
        })
        wifiTextCol.addView(TextView(this).apply {
            text = tr(
                "تجنّب استهلاك رصيد الإنترنت عند تحميل الأفلام",
                "Économisez vos données mobiles lors des téléchargements",
                "Avoid using mobile data when downloading titles"
            )
            setTextColor(Color.parseColor("#8D99AE"))
            textSize = 11f
            typeface = fontReg ?: Typeface.DEFAULT
        })
        val swWifi = Switch(this).apply {
            isChecked = wifiOnly
            setOnCheckedChangeListener { _, checked -> wifiOnly = checked }
        }
        wifiRow.addView(wifiTextCol)
        wifiRow.addView(swWifi)
        root.addView(wifiRow)

        // Preferred Quality Section
        root.addView(TextView(this).apply {
            text = tr("جودة التحميل المفضلة", "Qualité de téléchargement préférée", "Preferred Download Quality")
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11.5f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            setPadding(dp(2), 0, dp(2), dp(8))
        })

        val qualityOptions = listOf(
            "auto" to tr("تلقائي ذكي (الأفضل لمساحتك)", "Auto intelligent (recommandé)", "Smart Auto (Recommended)"),
            "1080p" to tr("جودة عالية جداً (1080p Full HD)", "Très haute qualité (1080p FHD)", "High Definition (1080p Full HD)"),
            "720p" to tr("جودة متوازنة (720p HD)", "Qualité équilibrée (720p HD)", "Balanced (720p HD)"),
            "480p" to tr("توفير المساحة والبيانات (480p)", "Économie d'espace (480p)", "Storage Saver (480p)")
        )
        val optionViews = mutableListOf<Pair<String, TextView>>()
        fun refreshOptionStyles() {
            optionViews.forEach { (key, tv) ->
                val active = key == selectedQuality
                tv.setBackgroundResource(if (active) R.drawable.wt_bg_feature_crimson else R.drawable.wt_bg_glass_card)
                tv.setTextColor(if (active) Color.WHITE else Color.parseColor("#CBD5E1"))
            }
        }
        qualityOptions.forEach { (key, label) ->
            val tv = TextView(this).apply {
                text = label
                textSize = 13.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(dp(16), dp(13), dp(16), dp(13))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    selectedQuality = key
                    refreshOptionStyles()
                }
            }
            AnimUtils.attachPressBounce(tv)
            optionViews.add(key to tv)
            root.addView(tv)
        }
        refreshOptionStyles()

        val btnSave = TextView(this).apply {
            text = tr("حفظ الإعدادات", "Enregistrer", "Save Settings")
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.wt_bg_btn_crimson)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply { topMargin = dp(8) }
            setOnClickListener {
                prefs.edit()
                    .putBoolean("dl_wifi_only", wifiOnly)
                    .putString("dl_pref_quality", selectedQuality)
                    .apply()
                refreshDlPrefsBadge()
                sheet.dismiss()
                Toast.makeText(
                    this@DownloadsActivity,
                    tr("تم حفظ إعدادات التحميل", "Paramètres enregistrés", "Download settings saved"),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        AnimUtils.attachPressBounce(btnSave)
        root.addView(btnSave)

        sheet.setContentView(root)
        sheet.setOnShowListener {
            val bs = sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
            if (bs != null) {
                bs.setBackgroundColor(Color.TRANSPARENT)
                BottomSheetBehavior.from(bs).apply {
                    skipCollapsed = true
                    state = BottomSheetBehavior.STATE_EXPANDED
                }
            }
        }
        sheet.show()
    }

    private fun updateStorageMeter() {
        val stats = MovieDownloadManager.getStorageStats(this)
        val reyzoStr = if (stats.reyzoDownloadsBytes > 0L) MovieDownloadManager.formatBytes(stats.reyzoDownloadsBytes) else "0 MB"
        val freeStr = if (stats.freeBytes > 0L) MovieDownloadManager.formatBytes(stats.freeBytes) else "--"
        val totalStr = if (stats.totalBytes > 0L) MovieDownloadManager.formatBytes(stats.totalBytes) else ""
        val freeWithTotal = if (totalStr.isNotEmpty()) "$freeStr / $totalStr" else freeStr
        tvStorageSummary.text = tr(
            "Reyzo TV: $reyzoStr  •  المتاح: $freeWithTotal",
            "Reyzo TV : $reyzoStr  •  Libre : $freeWithTotal",
            "Reyzo TV: $reyzoStr  •  Free: $freeWithTotal"
        )
        refreshDlPrefsBadge()
        if (stats.totalBytes > 0L) {
            val total = stats.totalBytes.toFloat()
            val usedByOthers = (stats.totalBytes - stats.freeBytes - stats.reyzoDownloadsBytes).coerceAtLeast(0L)
            val wReyzo = ((stats.reyzoDownloadsBytes / total) * 100f).let {
                if (stats.reyzoDownloadsBytes > 0L) it.coerceAtLeast(3f) else 0f
            }
            val wOther = ((usedByOthers / total) * 100f).coerceIn(1f, 96f - wReyzo)
            val wFree = (100f - wReyzo - wOther).coerceAtLeast(1f)
            (barReyzoSegment.layoutParams as? LinearLayout.LayoutParams)?.weight = wReyzo
            (barOtherSegment.layoutParams as? LinearLayout.LayoutParams)?.weight = wOther
            (barFreeSegment.layoutParams as? LinearLayout.LayoutParams)?.weight = wFree
            barReyzoSegment.requestLayout()
        }
    }

    private fun renderFilterTabs(allCount: Int, moviesCount: Int, seriesCount: Int, activeCount: Int) {
        tabsRow.removeAllViews()
        val tabs = listOf(
            Triple(FilterTab.ALL, tr("الكل", "Tout", "All"), allCount),
            Triple(FilterTab.MOVIES, tr("الأفلام", "Films", "Movies"), moviesCount),
            Triple(FilterTab.SERIES, tr("المسلسلات", "Séries", "Series"), seriesCount),
            Triple(FilterTab.ACTIVE, tr("قيد التحميل", "En cours", "Active"), activeCount)
        )
        tabs.forEach { (tab, label, count) ->
            val selected = currentFilter == tab
            val pill = TextView(this).apply {
                text = if (count > 0) "$label  ($count)" else label
                textSize = 12.5f
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#CBD5E1"))
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(if (selected) R.drawable.wt_bg_chip_active else R.drawable.wt_bg_chip_inactive)
                setPadding(dp(15), dp(8), dp(15), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    if (currentFilter != tab) {
                        currentFilter = tab
                        renderAll()
                    }
                }
            }
            AnimUtils.attachPressBounce(pill)
            DeviceDisplayUtils.attachTvFocusEffect(pill, 1.05f, 18f, true)
            tabsRow.addView(pill)
        }
    }

    private fun makeSectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 15f
        setTextColor(Color.parseColor("#F1F5F9"))
        typeface = fontBold ?: Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(8)
            bottomMargin = dp(10)
        }
    }

    private fun buildActiveDownloadCard(dl: ActiveDownloadState): View {
        val isFailed = dl.status == DownloadStatus.FAILED
        val isPaused = dl.status == DownloadStatus.PAUSED
        val isMerging = dl.status == DownloadStatus.MERGING
        val isStopped = isFailed || isPaused

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = LiquidGlassDrawable(
                cornerRadiusPx = dpF(18f),
                style = if (isStopped) LiquidGlassDrawable.Style.FROSTED_LIGHT else LiquidGlassDrawable.Style.CRIMSON_ACTIVE,
                strokeWidthPx = dpF(1.1f)
            )
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        // Poster thumbnail
        val posterView = createRoundedPosterImage(dp(58), dp(82), dl.posterUrl, "")
        card.addView(posterView)

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12)
                marginEnd = dp(10)
            }
        }
        infoCol.addView(TextView(this).apply {
            text = dl.title
            textSize = 14.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })

        val dlStr = MovieDownloadManager.formatBytes(dl.downloadedBytes)
        val totStr = if (dl.totalBytes > 0L) " / ${MovieDownloadManager.formatBytes(dl.totalBytes)}" else ""
        val bytesSegment = if (dlStr.isNotBlank()) "  •  $dlStr$totStr" else ""

        val statusLine = when (dl.status) {
            DownloadStatus.PREPARING -> tr("جاري تجهيز السيرفر والجودة...", "Préparation du flux...", "Preparing stream...")
            DownloadStatus.MERGING -> tr("جاري دمج وحفظ الفيديو (99%)...", "Finalisation du fichier...", "Finalizing video (99%)...")
            DownloadStatus.PAUSED -> tr(
                "متوقف مؤقتاً  •  ${dl.progressPercent}%$bytesSegment",
                "En pause  •  ${dl.progressPercent}%$bytesSegment",
                "Paused  •  ${dl.progressPercent}%$bytesSegment"
            )
            DownloadStatus.FAILED -> tr(
                "انقطع التحميل عند ${dl.progressPercent}%$bytesSegment — اضغط للاستكمال",
                "Interrompu à ${dl.progressPercent}%$bytesSegment — Appuyez pour reprendre",
                "Paused at ${dl.progressPercent}%$bytesSegment — Tap Resume"
            )
            else -> {
                val spd = MovieDownloadManager.formatSpeed(dl.speedBytesPerSec)
                val spdPart = if (spd.isNotBlank()) "  •  $spd" else ""
                "${dl.qualityLabel}  •  ${dl.progressPercent}%$bytesSegment$spdPart"
            }
        }
        infoCol.addView(TextView(this).apply {
            text = statusLine
            textSize = 11.5f
            setTextColor(
                when {
                    isFailed -> Color.parseColor("#FCA5A5")
                    isPaused -> Color.parseColor("#FDE68A")
                    else -> Color.parseColor("#FFE4E6")
                }
            )
            typeface = fontReg ?: Typeface.DEFAULT
            maxLines = 2
            setPadding(0, dp(3), 0, dp(8))
        })

        // Sleek Progress Bar (ALWAYS kept visible even when Paused or Interrupted so user sees exact resume point!)
        val barColor = when {
            isPaused -> Color.parseColor("#F59E0B")
            isFailed -> Color.parseColor("#EF4444")
            else -> Color.parseColor("#FF3B47")
        }
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = dl.status == DownloadStatus.PREPARING && dl.progressPercent <= 0
            progress = dl.progressPercent.coerceIn(0, 100)
            progressTintList = android.content.res.ColorStateList.valueOf(barColor)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6))
        }
        infoCol.addView(pb)

        // Action Controls Row: Pause / Resume + Cancel
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        if (!isMerging) {
            val btnToggle = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (isStopped) {
                        setColor(Color.parseColor("#E50914"))
                        setStroke(dp(1), Color.parseColor("#88FF6B73"))
                    } else {
                        setColor(Color.parseColor("#38FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#44FFFFFF"))
                    }
                }
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener {
                    if (isStopped) {
                        val ok = MovieDownloadManager.resumeDownload(this@DownloadsActivity, dl.key)
                        if (!ok) {
                            Toast.makeText(
                                this@DownloadsActivity,
                                tr("تعذّر استئناف الرابط — أعد فتح صفحة الفيلم", "Impossible de reprendre — rouvrez la page du film", "Unable to resume — reopen movie page"),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        MovieDownloadManager.pauseDownload(this@DownloadsActivity, dl.key)
                    }
                    renderAll()
                }
            }
            btnToggle.addView(ImageView(this).apply {
                setImageResource(if (isStopped) R.drawable.ic_ui_play_filled else R.drawable.ic_ui_pause)
                setColorFilter(Color.WHITE)
                layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
            })
            AnimUtils.attachPressBounce(btnToggle)
            DeviceDisplayUtils.attachTvFocusEffect(btnToggle, 1.1f, 999f, true)
            actionsRow.addView(btnToggle)
        }

        // Cancel / Dismiss Button
        val btnCancel = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2AFFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener {
                MovieDownloadManager.cancelDownload(this@DownloadsActivity, dl.key)
                renderAll()
            }
        }
        btnCancel.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_close_x)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnCancel)
        DeviceDisplayUtils.attachTvFocusEffect(btnCancel, 1.1f, 999f, true)
        actionsRow.addView(btnCancel)

        card.addView(infoCol)
        card.addView(actionsRow)
        return card
    }

    private fun buildDownloadedMovieCard(rec: DownloadedVodRecord): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = LiquidGlassDrawable(
                cornerRadiusPx = dpF(18f),
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            setPadding(dp(11), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        // Offline 2:3 Poster + Crisp Play Circle Overlay
        val posterWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(102))
        }
        posterWrap.addView(createRoundedPosterImage(dp(72), dp(102), rec.posterUrl, rec.localPosterPath))
        val playCircle = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#B8000000"))
                setStroke(dp(1), Color.parseColor("#AAFFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
        }
        playCircle.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_play_filled)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        })
        posterWrap.addView(playCircle)

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(13)
                marginEnd = dp(8)
            }
        }
        infoCol.addView(TextView(this).apply {
            text = rec.title
            textSize = 15f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })

        val metaText = buildString {
            if (rec.year.isNotBlank()) append(rec.year)
            if (rec.rating.isNotBlank()) {
                if (isNotEmpty()) append("  •  ")
                append("★ ${rec.rating}")
            }
            val sizeStr = MovieDownloadManager.formatBytes(rec.fileSizeBytes)
            if (sizeStr.isNotBlank()) {
                if (isNotEmpty()) append("  •  ")
                append(sizeStr)
            }
        }
        infoCol.addView(TextView(this).apply {
            text = metaText
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = fontReg ?: Typeface.DEFAULT
            setPadding(0, dp(4), 0, dp(8))
        })

        // Quality + Offline Subtitle (CC) + Ready Badges
        val badgesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        badgesRow.addView(makeBadgePill(rec.qualityLabel.ifBlank { "HD" }, "#33E50914", "#88E50914", "#FFD5D8"))
        if (rec.localSubtitlePath.isNotBlank() && File(rec.localSubtitlePath).exists()) {
            val ccText = if (rec.subtitleLang.isNotBlank()) "CC • ${rec.subtitleLang}" else "CC"
            badgesRow.addView(makeBadgePill(ccText, "#2610B981", "#6610B981", "#6EE7B7"))
        }
        infoCol.addView(badgesRow)

        card.addView(posterWrap)
        card.addView(infoCol)

        if (isEditMode) {
            card.addView(makeDeleteIconButton { confirmAndDelete(rec) })
        } else {
            val btnMoreDel = makeDeleteIconButton(subtle = true) { confirmAndDelete(rec) }
            card.addView(btnMoreDel)
        }

        card.setOnClickListener { openOfflinePlayback(rec) }
        AnimUtils.attachPressBounce(card)
        DeviceDisplayUtils.attachTvFocusEffect(card, 1.02f, 18f, true)
        return card
    }

    private fun buildSeriesGroupCard(seriesId: String, episodes: List<DownloadedVodRecord>): View {
        val first = episodes.first()
        val totalSize = episodes.sumOf { it.fileSizeBytes }
        val isExpanded = expandedSeriesIds.contains(seriesId)

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = LiquidGlassDrawable(
                cornerRadiusPx = dpF(18f),
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            setPadding(dp(11), dp(11), dp(12), dp(11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener {
                if (expandedSeriesIds.contains(seriesId)) expandedSeriesIds.remove(seriesId)
                else expandedSeriesIds.add(seriesId)
                renderAll()
            }
        }

        // Netflix-style Stacked Series Poster
        val stackWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(76), dp(104))
        }
        val backCard = View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dpF(11f)
                setColor(Color.parseColor("#33FFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(66), dp(94), Gravity.TOP or Gravity.END)
        }
        stackWrap.addView(backCard)
        val frontPoster = createRoundedPosterImage(dp(68), dp(96), first.posterUrl, first.localPosterPath).apply {
            layoutParams = FrameLayout.LayoutParams(dp(68), dp(96), Gravity.BOTTOM or Gravity.START)
        }
        stackWrap.addView(frontPoster)

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(13)
                marginEnd = dp(8)
            }
        }
        val cleanSeriesName = first.title.substringBefore(" • S").substringBefore(" S${first.season}E").trim()
        infoCol.addView(TextView(this).apply {
            text = cleanSeriesName.ifBlank { first.title }
            textSize = 15.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })

        val epCountStr = tr(
            "${episodes.size} حلقات  •  ${MovieDownloadManager.formatBytes(totalSize)}",
            "${episodes.size} épisodes  •  ${MovieDownloadManager.formatBytes(totalSize)}",
            "${episodes.size} Episodes  •  ${MovieDownloadManager.formatBytes(totalSize)}"
        )
        infoCol.addView(TextView(this).apply {
            text = epCountStr
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = fontReg ?: Typeface.DEFAULT
            setPadding(0, dp(4), 0, dp(8))
        })

        val seriesBadgeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        seriesBadgeRow.addView(makeBadgePill(tr("مسلسل", "Série", "Series"), "#33E50914", "#88E50914", "#FFD5D8"))
        infoCol.addView(seriesBadgeRow)

        val ivChevron = ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_chevron_down)
            setColorFilter(Color.parseColor("#CBD5E1"))
            rotation = if (isExpanded) 180f else 0f
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
        }

        headerRow.addView(stackWrap)
        headerRow.addView(infoCol)
        headerRow.addView(ivChevron)
        wrapper.addView(headerRow)

        if (isExpanded) {
            wrapper.addView(View(this).apply {
                setBackgroundColor(Color.parseColor("#1FFFFFFF"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
                    topMargin = dp(10)
                    bottomMargin = dp(8)
                }
            })
            episodes.forEach { ep ->
                val epRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(12f)
                        setColor(Color.parseColor("#59121015"))
                        setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                    }
                    setPadding(dp(12), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    setOnClickListener { openOfflinePlayback(ep) }
                }

                val epPlay = FrameLayout(this).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#E50914"))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(11) }
                }
                epPlay.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_ui_play_filled)
                    setColorFilter(Color.WHITE)
                    layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                })

                val epInfo = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val epLabel = String.format(Locale.US, "S%02d • E%02d", ep.season, ep.episode)
                epInfo.addView(TextView(this).apply {
                    text = epLabel
                    textSize = 13.5f
                    setTextColor(Color.WHITE)
                    typeface = fontBold ?: Typeface.DEFAULT_BOLD
                })
                val subFlag = if (ep.localSubtitlePath.isNotBlank() && File(ep.localSubtitlePath).exists()) " • CC" else ""
                epInfo.addView(TextView(this).apply {
                    text = "${ep.qualityLabel}  •  ${MovieDownloadManager.formatBytes(ep.fileSizeBytes)}$subFlag"
                    textSize = 11f
                    setTextColor(Color.parseColor("#94A3B8"))
                    typeface = fontReg ?: Typeface.DEFAULT
                })

                epRow.addView(epPlay)
                epRow.addView(epInfo)
                epRow.addView(makeDeleteIconButton(subtle = !isEditMode) { confirmAndDelete(ep) })
                AnimUtils.attachPressBounce(epRow)
                wrapper.addView(epRow)
            }
        }

        DeviceDisplayUtils.attachTvFocusEffect(headerRow, 1.02f, 16f, true)
        return wrapper
    }

    private fun buildEmptyStateCard(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = LiquidGlassDrawable(
                cornerRadiusPx = dpF(22f),
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1f)
            )
            setPadding(dp(26), dp(38), dp(26), dp(34))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(24) }
        }

        val iconHalo = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#29E50914"))
                setStroke(dp(1), Color.parseColor("#66E50914"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply { bottomMargin = dp(18) }
        }
        iconHalo.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_download_cinema)
            setColorFilter(Color.parseColor("#FF4B55"))
            layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
        })
        box.addView(iconHalo)

        box.addView(TextView(this).apply {
            text = tr("لا توجد تحميلات محفوظة بعد", "Aucun téléchargement pour le moment", "No Downloads Yet")
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })

        box.addView(TextView(this).apply {
            text = tr(
                "حمّل أفلامك ومسلسلاتك المفضلة بجودة عالية مع الترجمة لمشاهدتها في أي وقت بدون إنترنت.",
                "Téléchargez vos films et séries avec sous-titres pour les regarder partout hors ligne.",
                "Download your favorite movies & series with subtitles to watch anytime completely offline."
            )
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            typeface = fontReg ?: Typeface.DEFAULT
            gravity = Gravity.CENTER
            setLineSpacing(dpF(3f), 1f)
            setPadding(0, dp(8), 0, dp(22))
        })

        val btnExplore = TextView(this).apply {
            text = tr("تصفح الأفلام والمسلسلات", "Explorer les films & séries", "Browse Movies & Series")
            textSize = 14f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#F00C18"), Color.parseColor("#B80710"))
            ).apply { cornerRadius = 999f }
            setPadding(dp(26), dp(13), dp(26), dp(13))
            setOnClickListener { finish() }
        }
        AnimUtils.attachPressBounce(btnExplore)
        DeviceDisplayUtils.attachTvFocusEffect(btnExplore, 1.05f, 22f, true)
        box.addView(btnExplore)
        return box
    }

    private fun createRoundedPosterImage(w: Int, h: Int, remoteUrl: String, localPath: String): ImageView {
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(Color.parseColor("#18161C"))
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(11f))
                }
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(w, h)
        }
        val localFile = if (localPath.isNotBlank()) File(localPath) else null
        when {
            localFile != null && localFile.exists() -> {
                Glide.with(this)
                    .load(localFile)
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .centerCrop()
                    .into(iv)
            }
            remoteUrl.isNotBlank() -> {
                Glide.with(this)
                    .load(remoteUrl)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .centerCrop()
                    .into(iv)
            }
        }
        return iv
    }

    private fun makeBadgePill(text: String, fillHex: String, strokeHex: String, textHex: String): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 10f
            setTextColor(Color.parseColor(textHex))
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = dpF(7f)
                setColor(Color.parseColor(fillHex))
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
            setPadding(dp(7), dp(3), dp(7), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }

    private fun makeDeleteIconButton(subtle: Boolean = false, onClick: () -> Unit): FrameLayout {
        val btn = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(if (subtle) "#1CFFFFFF" else "#38E50914"))
                setStroke(dp(1), Color.parseColor(if (subtle) "#22FFFFFF" else "#88FF4D57"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { onClick() }
        }
        btn.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_trash)
            setColorFilter(Color.parseColor(if (subtle) "#94A3B8" else "#FF6B73"))
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btn)
        return btn
    }

    private fun confirmAndDelete(rec: DownloadedVodRecord) {
        AlertDialog.Builder(this)
            .setTitle(tr("حذف التحميل", "Supprimer le téléchargement", "Delete Download"))
            .setMessage(
                tr(
                    "هل تريد حذف «${rec.title}» من جهازك لتوفير المساحة؟",
                    "Supprimer « ${rec.title} » de votre appareil ?",
                    "Remove \"${rec.title}\" from your device to free up storage?"
                )
            )
            .setPositiveButton(tr("حذف", "Supprimer", "Delete")) { _, _ ->
                MovieDownloadManager.deleteDownloadedRecord(this, rec)
                Toast.makeText(this, getString(R.string.dl_deleted_ok), Toast.LENGTH_SHORT).show()
                renderAll()
            }
            .setNegativeButton(tr("إلغاء", "Annuler", "Cancel"), null)
            .show()
    }

    private fun openOfflinePlayback(rec: DownloadedVodRecord) {
        val playableUri = MovieDownloadManager.getPlayableUriForRecord(this, rec)
        if (playableUri == null) {
            Toast.makeText(
                this,
                tr("الملف غير موجود على الجهاز", "Fichier introuvable sur l'appareil", "Downloaded file not found"),
                Toast.LENGTH_SHORT
            ).show()
            renderAll()
            return
        }
        val vod = VodItem(
            id = rec.vodId,
            title = rec.title,
            category = if (rec.isSeries) "Series" else "Movie",
            rating = rec.rating,
            year = rec.year,
            posterUrl = rec.localPosterPath.ifBlank { rec.posterUrl },
            backdropUrl = rec.localPosterPath.ifBlank { rec.backdropUrl },
            streamUrls = emptyList(),
            isSeries = rec.isSeries
        )
        startActivity(Intent(this, ContentDetailActivity::class.java).apply {
            putExtra(ContentDetailActivity.EXTRA_VOD, vod)
            putExtra("offline_local_uri", playableUri)
            putExtra("offline_quality_label", rec.qualityLabel)
            putExtra("offline_subtitle_path", rec.localSubtitlePath)
            putExtra("offline_subtitle_lang", rec.subtitleLang)
            putExtra("offline_season", rec.season)
            putExtra("offline_episode", rec.episode)
        })
    }
}
