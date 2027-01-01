package com.primeott.app.presentation.downloads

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
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.primeott.app.R
import com.primeott.app.data.remote.DownloadedVodRecord
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.CineMaxColors
import com.primeott.app.presentation.common.CineMaxGlass
import com.primeott.app.presentation.common.CineMaxUiKit
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.player.ActiveDownloadState
import com.primeott.app.presentation.player.DownloadStatus
import com.primeott.app.presentation.player.MovieDownloadManager
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * DownloadsActivity — 100% literal CineMaxDesignSystem implementation:
 * • CineMaxColors + CineMaxGlass.screenBackgroundDrawable (Dark / OLED + Halo)
 * • IBM Plex Arabic typography
 * • Literal PhoneStorageCard + SmartDownloadsCard + DownloadsSettingsBottomSheet (cmx_dl synced with prime_ott_prefs)
 * • 14dp CineMax filter chips, 20dp surface cards, 4dp progress bars, Download Options Sheet, CineMaxConfirmDialog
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
    private lateinit var btnBack: FrameLayout
    private lateinit var btnSettings: FrameLayout
    private lateinit var btnClearAll: FrameLayout
    private lateinit var btnEdit: TextView
    private lateinit var headerCardsContainer: LinearLayout
    private lateinit var tabsRow: LinearLayout
    private lateinit var contentContainer: LinearLayout

    private var fontBold: Typeface? = null
    private var fontReg: Typeface? = null
    private var lang: String = "ar"

    private val themeListener: () -> Unit = {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                applyThemeBackground()
                renderAll()
            }
        }
    }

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

        CineMaxColors.ensureLoaded(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = CineMaxColors.background
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        lang = SessionManager.getLanguage(this).ifBlank { "ar" }
        fontBold = AppFontManager.getBold(this)
        fontReg = AppFontManager.getRegular(this)
        MovieDownloadManager.restorePersistedTasks(this)
        syncDownloadPrefsFromLegacyIfNeeded()

        buildLayout()
        setContentView(rootCanvas)
        CineMaxColors.addThemeChangeListener(themeListener)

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
        CineMaxColors.ensureLoaded(this)
        applyThemeBackground()
        renderAll()
    }

    override fun onDestroy() {
        CineMaxColors.removeThemeChangeListener(themeListener)
        super.onDestroy()
    }

    private fun applyThemeBackground() {
        if (::rootCanvas.isInitialized) {
            rootCanvas.background = CineMaxGlass.screenBackgroundDrawable(this)
        }
        window.navigationBarColor = CineMaxColors.background
        if (::btnBack.isInitialized) {
            btnBack.background = CineMaxGlass.glassLightDrawable(this, 999f)
        }
        if (::btnSettings.isInitialized) {
            btnSettings.background = CineMaxGlass.haloChipDrawable(this, 999f)
        }
    }

    private fun syncDownloadPrefsFromLegacyIfNeeded() {
        val cmx = getSharedPreferences("cmx_dl", Context.MODE_PRIVATE)
        val legacy = getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
        if (!cmx.contains("wifi_only") && legacy.contains("dl_wifi_only")) {
            cmx.edit()
                .putBoolean("wifi_only", legacy.getBoolean("dl_wifi_only", true))
                .putString("dq", legacy.getString("dl_pref_quality", "auto") ?: "auto")
                .apply()
        }
    }

    private fun syncDownloadPrefsToManager() {
        val cmx = getSharedPreferences("cmx_dl", Context.MODE_PRIVATE)
        val legacy = getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
        legacy.edit()
            .putBoolean("dl_wifi_only", cmx.getBoolean("wifi_only", true))
            .putString("dl_pref_quality", cmx.getString("dq", "auto") ?: "auto")
            .apply()
    }

    private fun buildLayout() {
        val dir = LocaleHelper.layoutDirection(this)
        rootCanvas = FrameLayout(this).apply {
            background = CineMaxGlass.screenBackgroundDrawable(this@DownloadsActivity)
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

        // 1. CineMax Top Header Bar
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        btnBack = FrameLayout(this).apply {
            background = CineMaxGlass.glassLightDrawable(this@DownloadsActivity, 999f)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setOnClickListener { finish() }
        }
        btnBack.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(CineMaxColors.TextPrimary)
            rotation = if (lang == "ar") 180f else 0f
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.08f, 20f, true)

        val tvHeaderTitle = TextView(this).apply {
            text = tr("التحميلات", "Téléchargements", "Downloads")
            textSize = 21f
            setTextColor(CineMaxColors.TextPrimary)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12)
            }
        }

        btnSettings = FrameLayout(this).apply {
            background = CineMaxGlass.haloChipDrawable(this@DownloadsActivity, 999f)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { showDownloadSettingsSheet() }
        }
        btnSettings.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_wt_settings)
            setColorFilter(CineMaxColors.haloOrTextPrimary)
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnSettings)
        DeviceDisplayUtils.attachTvFocusEffect(btnSettings, 1.08f, 19f, true)

        btnClearAll = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.BadgeDangerBg)
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.BadgeDangerBorder)
            }
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { confirmClearAllDownloads() }
        }
        btnClearAll.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_trash)
            setColorFilter(CineMaxColors.BadgeDangerText)
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnClearAll)
        DeviceDisplayUtils.attachTvFocusEffect(btnClearAll, 1.08f, 19f, true)

        btnEdit = TextView(this).apply {
            textSize = 12.5f
            setTextColor(CineMaxColors.TextPrimary)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = CineMaxGlass.glassLightDrawable(this@DownloadsActivity, 999f)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                isEditMode = !isEditMode
                renderAll()
            }
        }
        AnimUtils.attachPressBounce(btnEdit)
        DeviceDisplayUtils.attachTvFocusEffect(btnEdit, 1.06f, 18f, true)

        headerRow.addView(btnBack)
        headerRow.addView(tvHeaderTitle)
        headerRow.addView(btnSettings)
        headerRow.addView(btnClearAll)
        headerRow.addView(btnEdit)
        mainColumn.addView(headerRow)

        // 2. Main Scrollable Canvas (PhoneStorageCard + SmartDownloadsCard + Filter Chips + List)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val scrollBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(2), dp(16), dp(28))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        headerCardsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scrollBody.addView(headerCardsContainer)

        val tabsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        tabsScroll.addView(tabsRow)
        scrollBody.addView(tabsScroll)

        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scrollBody.addView(contentContainer)
        scroll.addView(scrollBody)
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

        btnClearAll.visibility = if (savedAll.isNotEmpty()) View.VISIBLE else View.GONE
        btnEdit.visibility = if (savedAll.isNotEmpty()) View.VISIBLE else View.GONE
        btnEdit.text = if (isEditMode) tr("تم", "Terminer", "Done") else tr("إدارة", "Gérer", "Manage")
        btnEdit.background = if (isEditMode) {
            CineMaxGlass.accentSurfaceDrawable(this, 999f)
        } else {
            CineMaxGlass.glassLightDrawable(this, 999f)
        }
        btnEdit.setTextColor(if (isEditMode) Color.WHITE else CineMaxColors.TextPrimary)

        // Rebuild CineMax PhoneStorageCard + SmartDownloadsCard
        renderHeaderCards()

        // Rebuild 14dp CineMax Filter Chips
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

        if (showActive && activeList.isNotEmpty()) {
            renderedAny = true
            contentContainer.addView(makeSectionTitle(tr("جاري التحميل الآن", "Téléchargements en cours", "Downloading Now")))
            activeList.forEach { dl ->
                contentContainer.addView(buildActiveDownloadCard(dl))
            }
        }

        if (showMovies && savedMovies.isNotEmpty()) {
            renderedAny = true
            contentContainer.addView(makeSectionTitle(tr("الأفلام المحمّلة", "Films téléchargés", "Downloaded Movies")))
            savedMovies.forEach { rec ->
                contentContainer.addView(buildDownloadedMovieCard(rec))
            }
        }

        if (showSeries && savedSeriesEps.isNotEmpty()) {
            renderedAny = true
            contentContainer.addView(makeSectionTitle(tr("المسلسلات المحمّلة", "Séries téléchargées", "Downloaded Series")))
            val grouped = savedSeriesEps.groupBy { it.vodId }
            grouped.forEach { (seriesId, eps) ->
                val sortedEps = eps.sortedWith(compareBy<DownloadedVodRecord> { it.season }.thenBy { it.episode })
                contentContainer.addView(buildSeriesGroupCard(seriesId, sortedEps))
            }
        }

        if (!renderedAny) {
            contentContainer.addView(buildEmptyStateCard())
        }
    }

    private fun renderHeaderCards() {
        headerCardsContainer.removeAllViews()

        // 1. Literal CineMax PhoneStorageCard
        val stats = MovieDownloadManager.getStorageStats(this)
        val reyzoStr = if (stats.reyzoDownloadsBytes > 0L) MovieDownloadManager.formatBytes(stats.reyzoDownloadsBytes) else "0 MB"
        val freeStr = if (stats.freeBytes > 0L) MovieDownloadManager.formatBytes(stats.freeBytes) else "--"
        val totalStr = if (stats.totalBytes > 0L) MovieDownloadManager.formatBytes(stats.totalBytes) else ""
        val freeLabel = if (totalStr.isNotEmpty()) {
            tr("متاح $freeStr من $totalStr", "$freeStr libre / $totalStr", "$freeStr free / $totalStr")
        } else {
            tr("متاح $freeStr", "$freeStr libre", "$freeStr free")
        }
        val appUsedLabel = tr(
            "تحميلات Reyzo TV: $reyzoStr",
            "Téléchargements Reyzo TV : $reyzoStr",
            "Reyzo TV downloads: $reyzoStr"
        )
        val usedFraction = if (stats.totalBytes > 0L) {
            ((stats.totalBytes - stats.freeBytes).toFloat() / stats.totalBytes.toFloat()).coerceIn(0.03f, 1f)
        } else {
            0.12f
        }
        headerCardsContainer.addView(
            CineMaxUiKit.buildPhoneStorageCard(
                context = this,
                appUsedLabel = appUsedLabel,
                freeSpaceLabel = freeLabel,
                usedFraction = usedFraction,
                onClick = { showDownloadSettingsSheet() }
            )
        )

        // 2. Literal CineMax SmartDownloadsCard
        val cmx = getSharedPreferences("cmx_dl", Context.MODE_PRIVATE)
        val autoNext = cmx.getBoolean("next", true)
        val delWatched = cmx.getBoolean("delw", false)
        val nightOnly = cmx.getBoolean("night", false)
        val streamDl = cmx.getBoolean("stream", true)
        val wifiOnly = cmx.getBoolean("wifi_only", true)
        val dq = cmx.getString("dq", "auto") ?: "auto"
        val enabledCount = listOf(autoNext, delWatched, nightOnly, streamDl).count { it }
        val qLabel = if (dq == "auto") tr("تلقائي", "Auto", "Auto") else dq
        val summaryText = if (wifiOnly) {
            tr("Wi-Fi فقط • الجودة: $qLabel", "Wi-Fi uniquement • Qualité : $qLabel", "Wi-Fi only • Quality: $qLabel")
        } else {
            tr("كل الشبكات • الجودة: $qLabel", "Tous réseaux • Qualité : $qLabel", "All networks • Quality: $qLabel")
        }
        headerCardsContainer.addView(
            CineMaxUiKit.buildSmartDownloadsCard(
                context = this,
                enabledCount = enabledCount,
                summaryText = summaryText,
                onManageClick = { showDownloadSettingsSheet() }
            )
        )
    }

    private fun showDownloadSettingsSheet() {
        CineMaxUiKit.showDownloadsSettingsBottomSheet(this) {
            syncDownloadPrefsToManager()
            renderAll()
            Toast.makeText(
                this@DownloadsActivity,
                tr("تم حفظ إعدادات التحميل", "Paramètres enregistrés", "Download settings saved"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun confirmClearAllDownloads() {
        val savedAll = SessionManager.getDownloadedMovies(this)
            .filter { MovieDownloadManager.isRecordPlayable(this, it) }
        if (savedAll.isEmpty()) return
        CineMaxUiKit.showConfirmDialog(
            context = this,
            title = tr("مسح جميع التحميلات", "Tout supprimer", "Clear All Downloads"),
            message = tr(
                "هل تريد حذف جميع الأفلام والحلقات المحمّلة (${savedAll.size}) لتوفير مساحة الهاتف؟",
                "Supprimer tous les téléchargements (${savedAll.size}) pour libérer de l'espace ?",
                "Remove all ${savedAll.size} downloaded titles to free up device storage?"
            ),
            confirmText = tr("حذف الكل", "Tout supprimer", "Delete All"),
            isDestructive = true,
            onConfirm = {
                savedAll.forEach { MovieDownloadManager.deleteDownloadedRecord(this, it) }
                isEditMode = false
                renderAll()
                Toast.makeText(
                    this,
                    tr("تم مسح جميع التحميلات", "Tous les téléchargements supprimés", "All downloads cleared"),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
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
            val chip = TextView(this).apply {
                text = if (count > 0) "$label ($count)" else label
                textSize = 13f
                setTextColor(if (selected) Color.WHITE else CineMaxColors.TextSecondary)
                typeface = if (selected) fontBold else fontReg
                gravity = Gravity.CENTER
                background = if (selected) {
                    CineMaxGlass.accentSurfaceDrawable(this@DownloadsActivity, 14f)
                } else {
                    GradientDrawable().apply {
                        cornerRadius = dpF(14f)
                        setColor(0x12FFFFFF)
                        setStroke(dp(1).coerceAtLeast(1), CineMaxColors.HairlineBorder)
                    }
                }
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
            AnimUtils.attachPressBounce(chip)
            DeviceDisplayUtils.attachTvFocusEffect(chip, 1.05f, 14f, true)
            tabsRow.addView(chip)
        }
    }

    private fun makeSectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(CineMaxColors.TextDim)
        typeface = fontBold ?: Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
            bottomMargin = dp(8)
            marginStart = dp(4)
        }
    }

    private fun buildActiveDownloadCard(dl: ActiveDownloadState): View {
        val isFailed = dl.status == DownloadStatus.FAILED
        val isPaused = dl.status == DownloadStatus.PAUSED
        val isMerging = dl.status == DownloadStatus.MERGING
        val isStopped = isFailed || isPaused

        val borderColor = if (isStopped) CineMaxColors.HairlineBorder else CineMaxColors.alpha(CineMaxColors.accentPrimary, 0.36f)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = CineMaxGlass.surfaceCardDrawable(this@DownloadsActivity, 20f, borderColor = borderColor)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        card.addView(createRoundedPosterImage(dp(58), dp(82), dl.posterUrl, ""))

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12)
                marginEnd = dp(10)
            }
        }
        infoCol.addView(TextView(this).apply {
            text = dl.title
            textSize = 15f
            setTextColor(CineMaxColors.TextPrimary)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })

        val dlStr = MovieDownloadManager.formatBytes(dl.downloadedBytes)
        val totStr = if (dl.totalBytes > 0L) " / ${MovieDownloadManager.formatBytes(dl.totalBytes)}" else ""
        val bytesSegment = if (dlStr.isNotBlank()) " • $dlStr$totStr" else ""

        val statusLine = when (dl.status) {
            DownloadStatus.PREPARING -> tr("جاري تجهيز السيرفر والجودة...", "Préparation du flux...", "Preparing stream...")
            DownloadStatus.MERGING -> tr("جاري دمج وحفظ الفيديو (99%)...", "Finalisation du fichier...", "Finalizing video (99%)...")
            DownloadStatus.PAUSED -> tr(
                "متوقف مؤقتاً • ${dl.progressPercent}%$bytesSegment",
                "En pause • ${dl.progressPercent}%$bytesSegment",
                "Paused • ${dl.progressPercent}%$bytesSegment"
            )
            DownloadStatus.FAILED -> tr(
                "انقطع التحميل عند ${dl.progressPercent}%$bytesSegment — اضغط للاستكمال",
                "Interrompu à ${dl.progressPercent}%$bytesSegment — Appuyez pour reprendre",
                "Paused at ${dl.progressPercent}%$bytesSegment — Tap Resume"
            )
            else -> {
                val spd = MovieDownloadManager.formatSpeed(dl.speedBytesPerSec)
                val spdPart = if (spd.isNotBlank()) " • $spd" else ""
                "${dl.qualityLabel} • ${dl.progressPercent}%$bytesSegment$spdPart"
            }
        }
        infoCol.addView(TextView(this).apply {
            text = statusLine
            textSize = 12f
            setTextColor(
                when {
                    isFailed -> CineMaxColors.SpeedBad
                    isPaused -> CineMaxColors.RatingAmber
                    else -> CineMaxColors.TextMuted
                }
            )
            typeface = fontReg ?: Typeface.DEFAULT
            maxLines = 2
            setPadding(0, dp(3), 0, dp(8))
        })

        // Literal CineMax 4dp progress bar
        val barColor = when {
            isPaused -> CineMaxColors.RatingAmber
            isFailed -> CineMaxColors.SpeedBad
            else -> CineMaxColors.accentPrimary
        }
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = dl.status == DownloadStatus.PREPARING && dl.progressPercent <= 0
            progress = dl.progressPercent.coerceIn(0, 100)
            progressTintList = android.content.res.ColorStateList.valueOf(barColor)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(CineMaxColors.ProgressTrack)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4))
        }
        infoCol.addView(pb)

        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        if (!isMerging) {
            val btnToggle = FrameLayout(this).apply {
                background = if (isStopped) {
                    CineMaxGlass.accentSurfaceDrawable(this@DownloadsActivity, 999f)
                } else {
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(CineMaxColors.OptionFill)
                        setStroke(dp(1).coerceAtLeast(1), CineMaxColors.OptionBorder)
                    }
                }
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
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
                layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
            })
            AnimUtils.attachPressBounce(btnToggle)
            DeviceDisplayUtils.attachTvFocusEffect(btnToggle, 1.1f, 999f, true)
            actionsRow.addView(btnToggle)
        }

        val btnCancel = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.OptionFill)
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener {
                MovieDownloadManager.cancelDownload(this@DownloadsActivity, dl.key)
                renderAll()
            }
        }
        btnCancel.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_close_x)
            setColorFilter(CineMaxColors.TextPrimary)
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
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
            background = CineMaxGlass.surfaceCardDrawable(this@DownloadsActivity, 20f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val posterWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(68), dp(98))
        }
        posterWrap.addView(createRoundedPosterImage(dp(68), dp(98), rec.posterUrl, rec.localPosterPath))
        val playCircle = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xB80B0B0D.toInt())
                setStroke(dp(1).coerceAtLeast(1), 0x44FFFFFF)
            }
            layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
        }
        playCircle.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_play_filled)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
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
            setTextColor(CineMaxColors.TextPrimary)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })

        val metaText = buildString {
            if (rec.year.isNotBlank()) append(rec.year)
            if (rec.rating.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append("★ ${rec.rating}")
            }
            val sizeStr = MovieDownloadManager.formatBytes(rec.fileSizeBytes)
            if (sizeStr.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(sizeStr)
            }
        }
        infoCol.addView(TextView(this).apply {
            text = metaText
            textSize = 12f
            setTextColor(CineMaxColors.TextMuted)
            typeface = fontReg ?: Typeface.DEFAULT
            setPadding(0, dp(4), 0, dp(8))
        })

        val badgesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        badgesRow.addView(makeAccentBadgePill(rec.qualityLabel.ifBlank { "HD" }, CineMaxColors.accentPrimary))
        if (rec.localSubtitlePath.isNotBlank() && File(rec.localSubtitlePath).exists()) {
            val ccText = if (rec.subtitleLang.isNotBlank()) "CC • ${rec.subtitleLang}" else "CC"
            badgesRow.addView(makeAccentBadgePill(ccText, CineMaxColors.SuccessGreen))
        }
        infoCol.addView(badgesRow)

        card.addView(posterWrap)
        card.addView(infoCol)

        if (isEditMode) {
            card.addView(makeDeleteIconButton { confirmAndDelete(rec) })
        } else {
            card.addView(makeMoreActionButton { showDownloadItemOptionsSheet(rec) })
        }

        card.setOnClickListener { openOfflinePlayback(rec) }
        AnimUtils.attachPressBounce(card)
        DeviceDisplayUtils.attachTvFocusEffect(card, 1.02f, 20f, true)
        return card
    }

    private fun showDownloadItemOptionsSheet(rec: DownloadedVodRecord) {
        val (sheet, root) = CineMaxUiKit.createCineMaxBottomSheet(this, cornerRadiusDp = 32f)
        val sizeStr = MovieDownloadManager.formatBytes(rec.fileSizeBytes)
        root.addView(
            CineMaxUiKit.makeSheetHeader(
                context = this,
                title = rec.title,
                subtitle = "${rec.qualityLabel.ifBlank { "HD" }} • $sizeStr",
                onClose = { sheet.dismiss() }
            )
        )
        root.addView(
            CineMaxUiKit.makeOptionRow(
                context = this,
                title = tr("شاهد من التحميلات", "Regarder hors ligne", "Watch from Downloads"),
                subtitle = tr("تشغيل فوري بدون إنترنت", "Lecture instantanée hors ligne", "Instant offline playback"),
                iconRes = R.drawable.ic_ui_play_filled,
                selected = true
            ) {
                sheet.dismiss()
                openOfflinePlayback(rec)
            }
        )
        root.addView(
            CineMaxUiKit.makeButton(
                context = this,
                label = tr("حذف من التحميلات", "Supprimer des téléchargements", "Delete from Downloads"),
                destructive = true
            ) {
                sheet.dismiss()
                confirmAndDelete(rec)
            }.apply {
                (layoutParams as LinearLayout.LayoutParams).topMargin = dp(6)
            }
        )
        sheet.show()
    }

    private fun buildSeriesGroupCard(seriesId: String, episodes: List<DownloadedVodRecord>): View {
        val first = episodes.first()
        val totalSize = episodes.sumOf { it.fileSizeBytes }
        val isExpanded = expandedSeriesIds.contains(seriesId)

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = CineMaxGlass.surfaceCardDrawable(this@DownloadsActivity, 20f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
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

        val stackWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(74), dp(100))
        }
        stackWrap.addView(View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dpF(11f)
                setColor(0x1FFFFFFF)
            }
            layoutParams = FrameLayout.LayoutParams(dp(64), dp(90), Gravity.TOP or Gravity.END)
        })
        val frontPoster = createRoundedPosterImage(dp(66), dp(92), first.posterUrl, first.localPosterPath).apply {
            layoutParams = FrameLayout.LayoutParams(dp(66), dp(92), Gravity.BOTTOM or Gravity.START)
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
            setTextColor(CineMaxColors.TextPrimary)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        })

        val epCountStr = tr(
            "${episodes.size} حلقات • ${MovieDownloadManager.formatBytes(totalSize)}",
            "${episodes.size} épisodes • ${MovieDownloadManager.formatBytes(totalSize)}",
            "${episodes.size} Episodes • ${MovieDownloadManager.formatBytes(totalSize)}"
        )
        infoCol.addView(TextView(this).apply {
            text = epCountStr
            textSize = 12f
            setTextColor(CineMaxColors.TextMuted)
            typeface = fontReg ?: Typeface.DEFAULT
            setPadding(0, dp(4), 0, dp(8))
        })

        val seriesBadgeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        seriesBadgeRow.addView(makeAccentBadgePill(tr("مسلسل", "Série", "Series"), CineMaxColors.accentPrimary))
        infoCol.addView(seriesBadgeRow)

        val ivChevron = ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_chevron_down)
            setColorFilter(CineMaxColors.TextMuted)
            rotation = if (isExpanded) 180f else 0f
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
        }

        headerRow.addView(stackWrap)
        headerRow.addView(infoCol)
        headerRow.addView(ivChevron)
        wrapper.addView(headerRow)

        if (isExpanded) {
            wrapper.addView(CineMaxUiKit.makeSettingsDivider(this).apply {
                (layoutParams as LinearLayout.LayoutParams).apply {
                    marginStart = 0
                    marginEnd = 0
                    topMargin = dp(10)
                    bottomMargin = dp(8)
                }
            })
            episodes.forEach { ep ->
                val epRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(14f)
                        setColor(CineMaxColors.SurfaceElevated)
                        setStroke(dp(1).coerceAtLeast(1), CineMaxColors.HairlineBorder)
                    }
                    setPadding(dp(12), dp(10), dp(10), dp(10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                    setOnClickListener { openOfflinePlayback(ep) }
                }

                val epPlay = FrameLayout(this).apply {
                    background = CineMaxGlass.accentSurfaceDrawable(this@DownloadsActivity, 999f)
                    layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(11) }
                }
                epPlay.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_ui_play_filled)
                    setColorFilter(Color.WHITE)
                    layoutParams = FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER)
                })

                val epInfo = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val epLabel = String.format(Locale.US, "S%02d • E%02d", ep.season, ep.episode)
                epInfo.addView(TextView(this).apply {
                    text = epLabel
                    textSize = 13.5f
                    setTextColor(CineMaxColors.TextPrimary)
                    typeface = fontBold ?: Typeface.DEFAULT_BOLD
                })
                val subFlag = if (ep.localSubtitlePath.isNotBlank() && File(ep.localSubtitlePath).exists()) " • CC" else ""
                epInfo.addView(TextView(this).apply {
                    text = "${ep.qualityLabel} • ${MovieDownloadManager.formatBytes(ep.fileSizeBytes)}$subFlag"
                    textSize = 11.5f
                    setTextColor(CineMaxColors.TextMuted)
                    typeface = fontReg ?: Typeface.DEFAULT
                })

                epRow.addView(epPlay)
                epRow.addView(epInfo)
                epRow.addView(
                    if (isEditMode) makeDeleteIconButton { confirmAndDelete(ep) }
                    else makeMoreActionButton { showDownloadItemOptionsSheet(ep) }
                )
                AnimUtils.attachPressBounce(epRow)
                wrapper.addView(epRow)
            }
        }

        DeviceDisplayUtils.attachTvFocusEffect(headerRow, 1.02f, 18f, true)
        return wrapper
    }

    private fun buildEmptyStateCard(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = CineMaxGlass.surfaceCardDrawable(this@DownloadsActivity, 20f)
            setPadding(dp(24), dp(36), dp(24), dp(32))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        val iconHalo = FrameLayout(this).apply {
            background = CineMaxGlass.haloChipDrawable(this@DownloadsActivity, 999f)
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply { bottomMargin = dp(16) }
        }
        iconHalo.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_download_cinema)
            setColorFilter(CineMaxColors.haloOrTextPrimary)
            layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
        })
        box.addView(iconHalo)

        box.addView(TextView(this).apply {
            text = tr("لا توجد تحميلات محفوظة بعد", "Aucun téléchargement pour le moment", "No Downloads Yet")
            textSize = 17f
            setTextColor(CineMaxColors.TextPrimary)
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
            setTextColor(CineMaxColors.TextMuted)
            typeface = fontReg ?: Typeface.DEFAULT
            gravity = Gravity.CENTER
            setLineSpacing(dpF(3f), 1f)
            setPadding(0, dp(8), 0, dp(20))
        })

        val btnExplore = CineMaxUiKit.makeButton(
            context = this,
            label = tr("تصفح الأفلام والمسلسلات", "Explorer les films & séries", "Browse Movies & Series"),
            primary = true,
            heightDp = 48
        ) { finish() }
        AnimUtils.attachPressBounce(btnExplore)
        DeviceDisplayUtils.attachTvFocusEffect(btnExplore, 1.04f, 14f, true)
        box.addView(btnExplore)
        return box
    }

    private fun createRoundedPosterImage(w: Int, h: Int, remoteUrl: String, localPath: String): ImageView {
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(CineMaxColors.SurfaceElevated)
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(12f))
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

    private fun makeAccentBadgePill(text: String, color: Int): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 10.5f
            setTextColor(color)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = dpF(8f)
                setColor(CineMaxColors.alpha(color, 0.16f))
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.alpha(color, 0.28f))
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
        }

    private fun makeMoreActionButton(onClick: () -> Unit): FrameLayout {
        val btn = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.OptionFill)
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { onClick() }
        }
        btn.addView(TextView(this).apply {
            text = "⋮"
            textSize = 16f
            setTextColor(CineMaxColors.TextSecondary)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        })
        AnimUtils.attachPressBounce(btn)
        return btn
    }

    private fun makeDeleteIconButton(onClick: () -> Unit): FrameLayout {
        val btn = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.BadgeDangerBg)
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.BadgeDangerBorder)
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { onClick() }
        }
        btn.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_ui_trash)
            setColorFilter(CineMaxColors.BadgeDangerText)
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btn)
        return btn
    }

    private fun confirmAndDelete(rec: DownloadedVodRecord) {
        CineMaxUiKit.showConfirmDialog(
            context = this,
            title = tr("حذف التحميل", "Supprimer le téléchargement", "Delete Download"),
            message = tr(
                "هل تريد حذف «${rec.title}» من جهازك لتوفير المساحة؟",
                "Supprimer « ${rec.title} » de votre appareil ?",
                "Remove \"${rec.title}\" from your device to free up storage?"
            ),
            confirmText = tr("حذف", "Supprimer", "Delete"),
            isDestructive = true,
            onConfirm = {
                MovieDownloadManager.deleteDownloadedRecord(this, rec)
                Toast.makeText(this, getString(R.string.dl_deleted_ok), Toast.LENGTH_SHORT).show()
                renderAll()
            }
        )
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
