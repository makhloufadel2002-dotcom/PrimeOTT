package com.primeott.app.presentation.detail

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.toColorInt
import androidx.media3.common.util.UnstableApi
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.StreamSource
import com.primeott.app.domain.model.SubtitleTrack
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.player.PrimePlayerEngine
import java.util.Locale

/**
 * Luxury Obsidian-Platinum 5-Tab Player Control Sheet (Subtitles | Style | Audio | Picture | Playback).
 * Features a segmented white-pill tab bar, luminous slate-sky selection tiles, live real-time Server &
 * CinemaScope-accurate Quality telemetry, and tactile controls across portrait & landscape fullscreen.
 */
@OptIn(UnstableApi::class)
object ReyzoPlayerSideSheet {

    enum class InitialTab { SUBTITLES, STYLE, AUDIO, PICTURE, PLAYBACK }

    data class StateSnapshot(
        val isFullscreen: Boolean,
        val subtitles: List<SubtitleTrack>,
        val selectedSubtitleId: String,
        val subtitleOffsetMs: Long,
        val subtitleSizeSp: Float,
        val subtitleColor: Int,
        val subtitleBgAlpha: Int,
        val subtitleLiftDp: Int,
        val resizeModeIndex: Int,
        val currentSpeed: Float,
        val servers: List<StreamSource>,
        val currentServerIdx: Int,
        val selectedQualityHeight: Int?
    )

    interface Callbacks {
        fun onSelectSubtitleOff()
        fun onSelectSubtitleTrack(track: SubtitleTrack)
        fun onRefreshSubtitles(onDone: (List<SubtitleTrack>) -> Unit)
        fun onPickLocalSubtitle()
        fun onChangeSubtitleOffset(newOffsetMs: Long)
        fun onAutoSyncSubtitle(): Long
        fun onUpdateSubtitleStyle(sizeSp: Float, color: Int, bgAlpha: Int, liftDp: Int)
        fun onSelectResizeMode(index: Int)
        fun onChangeBrightness(fraction: Float)
        fun onSelectSpeed(speed: Float)
        fun onSelectServer(index: Int, server: StreamSource)
        fun onSelectQualityHeight(height: Int?)
    }

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(ctx)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    private fun dpF(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    private fun pillBg(ctx: Context, fill: Int, radiusDp: Float, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(ctx, radiusDp)
            setColor(fill)
            if (stroke != null) setStroke(dp(ctx, 1), stroke)
        }

    private fun optionCardBg(ctx: Context, active: Boolean, radiusDp: Float = 16f): android.graphics.drawable.Drawable {
        val d = ctx.resources.displayMetrics.density
        val lg = com.primeott.app.presentation.common.LiquidGlassKit
        if (lg.isGlassMode(ctx)) {
            return if (active) {
                com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, radiusDp, com.primeott.app.presentation.common.LiquidGlassKit.Surface.TINTED, tintColor = "#3B141A".toColorInt(), strokeWidthDp = 1.2f)
            } else {
                com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, radiusDp, com.primeott.app.presentation.common.LiquidGlassKit.Surface.FROSTED, strokeWidthDp = 0.95f)
            }
        }
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (active) intArrayOf("#24151A".toColorInt(), "#150D11".toColorInt())
            else intArrayOf("#16171E".toColorInt(), "#101116".toColorInt())
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpF(ctx, radiusDp)
            setStroke(
                dp(ctx, 1),
                if (active) "#CCE50914".toColorInt() else "#22FFFFFF".toColorInt()
            )
        }
    }

    private fun buildCheckBadge(ctx: Context, fontBold: Typeface): View = FrameLayout(ctx).apply {
        val d = ctx.resources.displayMetrics.density
        val lg = com.primeott.app.presentation.common.LiquidGlassKit
        layoutParams = LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24)).apply {
            marginStart = dp(ctx, 8)
        }
        background = if (lg.isGlassMode(ctx)) {
            com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 99f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.TINTED, tintColor = "#E50914".toColorInt(), strokeWidthDp = 1f, pillShape = true)
        } else {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor("#E50914".toColorInt())
            }
        }
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_watched_check)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(ctx, 13), dp(ctx, 13), Gravity.CENTER)
        })
    }

    private fun languageFlagDrawable(langCode: String): Int {
        val code = langCode.lowercase(Locale.ROOT)
        return when {
            code.startsWith("ar") -> R.drawable.ic_flag_dz
            code.startsWith("fr") -> R.drawable.ic_flag_fr
            code.startsWith("en") -> R.drawable.ic_flag_gb
            else -> 0
        }
    }

    private fun formatOffsetSec(offsetMs: Long): String {
        val sec = offsetMs / 1000.0
        return String.format(Locale.US, "%+.1fs", sec)
    }

    fun show(
        activity: AppCompatActivity,
        engine: PrimePlayerEngine?,
        initialTab: InitialTab,
        snapshot: StateSnapshot,
        callbacks: Callbacks
    ): Dialog {
        val ctx: Context = activity
        val d = ctx.resources.displayMetrics.density
        val lg = com.primeott.app.presentation.common.LiquidGlassKit
        val isGlass = lg.isGlassMode(ctx)
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(if (isGlass) 0.48f else 0.56f)
            if (snapshot.isFullscreen) {
                setFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN
                )
            }
        }
        if (isGlass) {
            lg.applyGlassWindowBlur(dialog.window, ctx)
        }

        val dm = ctx.resources.displayMetrics
        val sheetW = if (snapshot.isFullscreen) {
            minOf((dm.widthPixels * 0.46f).toInt().coerceAtLeast(dp(ctx, 330)), dp(ctx, 440))
        } else {
            ViewGroup.LayoutParams.MATCH_PARENT
        }
        val sheetH = if (snapshot.isFullscreen) {
            ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            (dm.heightPixels * 0.72f).toInt()
        }

        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = when {
                isGlass -> com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 26f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.HYBRID, strokeWidthDp = 1.25f)
                snapshot.isFullscreen -> GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf("#FA111218".toColorInt(), "#FF06070A".toColorInt())
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    val r = dpF(ctx, 24f)
                    cornerRadii = floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                    setStroke(dp(ctx, 1), "#26FFFFFF".toColorInt())
                }
                else -> androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.wt_bg_sheet)
            }
            layoutParams = ViewGroup.LayoutParams(sheetW, sheetH)
        }

        // Sleek drag pill in portrait
        if (!snapshot.isFullscreen) {
            panel.addView(View(ctx).apply {
                background = pillBg(ctx, "#55FFFFFF".toColorInt(), 99f)
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 42), dp(ctx, 4)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = dp(ctx, 10)
                    bottomMargin = dp(ctx, 4)
                }
            })
        }

        // Top Header: Title + Circular Liquid Glass Close Button
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 16), dp(ctx, 10))
        }
        val tvHeaderTitle = TextView(ctx).apply {
            text = tr(ctx, "إعدادات المشغّل", "Contrôles du lecteur", "Player Controls")
            setTextColor(Color.WHITE)
            textSize = 18.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClose = FrameLayout(ctx).apply {
            background = if (isGlass) {
                com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 99f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.LIQUID, strokeWidthDp = 1f, pillShape = true)
            } else {
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor("#1AFFFFFF".toColorInt())
                    setStroke(dp(ctx, 1), "#2AFFFFFF".toColorInt())
                }
            }
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34))
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_wt_close)
                setColorFilter("#E2E8F0".toColorInt())
                layoutParams = FrameLayout.LayoutParams(dp(ctx, 14), dp(ctx, 14), Gravity.CENTER)
            })
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(tvHeaderTitle)
        header.addView(btnClose)
        panel.addView(header)

        // Liquid Glass Segmented Pill Tab Bar
        var activeTab = initialTab
        val tabDefs = listOf(
            InitialTab.SUBTITLES to tr(ctx, "الترجمة", "Sous-titres", "Subtitles"),
            InitialTab.STYLE to tr(ctx, "المظهر", "Style", "Style"),
            InitialTab.AUDIO to tr(ctx, "الصوت", "Audio", "Audio"),
            InitialTab.PICTURE to tr(ctx, "الصورة", "Image", "Picture"),
            InitialTab.PLAYBACK to tr(ctx, "التشغيل", "Lecture", "Playback")
        )
        val tabViews = LinkedHashMap<InitialTab, TextView>()
        val tabScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(ctx, 16), dp(ctx, 2), dp(ctx, 16), dp(ctx, 12))
            clipToPadding = false
        }
        val tabContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = if (isGlass) {
                com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 99f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.FROSTED, strokeWidthDp = 1f, pillShape = true)
            } else {
                pillBg(ctx, "#14161D".toColorInt(), 99f, "#22FFFFFF".toColorInt())
            }
            setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4))
        }
        tabScroll.addView(tabContainer)
        panel.addView(tabScroll)

        // Subtle divider below tabs
        panel.addView(View(ctx).apply {
            setBackgroundColor("#16FFFFFF".toColorInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1))
        })

        // Scrollable Tab Body Container
        val bodyScroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val bodyHost = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 24))
        }
        bodyScroll.addView(bodyHost)
        panel.addView(bodyScroll)

        // Local mutable UI state mirroring snapshot
        var curSubtitles = snapshot.subtitles
        var curSelectedSubId = snapshot.selectedSubtitleId
        var curOffsetMs = snapshot.subtitleOffsetMs
        var curSizeSp = snapshot.subtitleSizeSp
        var curColor = snapshot.subtitleColor
        var curBgAlpha = snapshot.subtitleBgAlpha
        var curLiftDp = snapshot.subtitleLiftDp
        var curResizeIdx = snapshot.resizeModeIndex
        var curSpeed = snapshot.currentSpeed
        var curQualityH = snapshot.selectedQualityHeight
        var expandedMoreLangs = false
        var expandedLangGroup: String? = null

        fun renderActiveTab() {
            tabViews.forEach { (tabKey, tv) ->
                val isSel = tabKey == activeTab
                tv.setTextColor(if (isSel) "#0B0D12".toColorInt() else "#94A3B8".toColorInt())
                tv.typeface = if (isSel) fontBold else fontReg
                tv.background = if (isSel) {
                    pillBg(ctx, Color.WHITE, 99f)
                } else {
                    null
                }
            }
            bodyHost.removeAllViews()
            when (activeTab) {
                InitialTab.SUBTITLES -> buildSubtitlesTab(
                    ctx, fontBold, fontReg, bodyHost,
                    subtitles = curSubtitles,
                    selectedId = curSelectedSubId,
                    offsetMs = curOffsetMs,
                    expandedMore = expandedMoreLangs,
                    expandedGroup = expandedLangGroup,
                    onToggleMore = {
                        expandedMoreLangs = !expandedMoreLangs
                        renderActiveTab()
                    },
                    onExpandGroup = { lang ->
                        expandedLangGroup = if (expandedLangGroup == lang) null else lang
                        renderActiveTab()
                    },
                    onOff = {
                        curSelectedSubId = "NONE"
                        callbacks.onSelectSubtitleOff()
                        renderActiveTab()
                    },
                    onSelectTrack = { track ->
                        curSelectedSubId = track.id
                        callbacks.onSelectSubtitleTrack(track)
                        renderActiveTab()
                    },
                    onAutoSync = {
                        curOffsetMs = callbacks.onAutoSyncSubtitle()
                        renderActiveTab()
                    },
                    onAdjustOffset = { deltaMs ->
                        curOffsetMs = (curOffsetMs + deltaMs).coerceIn(-60_000L, 60_000L)
                        callbacks.onChangeSubtitleOffset(curOffsetMs)
                        renderActiveTab()
                    },
                    onRefresh = {
                        callbacks.onRefreshSubtitles { fresh ->
                            curSubtitles = fresh
                            renderActiveTab()
                        }
                    },
                    onPickLocal = {
                        dialog.dismiss()
                        callbacks.onPickLocalSubtitle()
                    }
                )
                InitialTab.STYLE -> buildStyleTab(
                    ctx, fontBold, fontReg, bodyHost,
                    sizeSp = curSizeSp,
                    color = curColor,
                    bgAlpha = curBgAlpha,
                    liftDp = curLiftDp
                ) { ns, nc, na, nl ->
                    curSizeSp = ns; curColor = nc; curBgAlpha = na; curLiftDp = nl
                    callbacks.onUpdateSubtitleStyle(ns, nc, na, nl)
                    renderActiveTab()
                }
                InitialTab.AUDIO -> buildAudioTab(ctx, fontBold, fontReg, bodyHost, engine) {
                    renderActiveTab()
                }
                InitialTab.PICTURE -> buildPictureTab(
                    ctx, fontBold, fontReg, bodyHost, engine,
                    resizeIdx = curResizeIdx,
                    selectedQualityH = curQualityH,
                    onResize = { idx ->
                        curResizeIdx = idx
                        callbacks.onSelectResizeMode(idx)
                        renderActiveTab()
                    },
                    onBrightness = { frac -> callbacks.onChangeBrightness(frac) },
                    onQuality = { h ->
                        curQualityH = h
                        callbacks.onSelectQualityHeight(h)
                        renderActiveTab()
                    }
                )
                InitialTab.PLAYBACK -> buildPlaybackTab(
                    ctx, fontBold, fontReg, bodyHost, engine,
                    currentSpeed = curSpeed,
                    servers = snapshot.servers,
                    currentServerIdx = snapshot.currentServerIdx,
                    onSpeed = { sp ->
                        curSpeed = sp
                        callbacks.onSelectSpeed(sp)
                        renderActiveTab()
                    },
                    onServer = { idx, srv ->
                        dialog.dismiss()
                        callbacks.onSelectServer(idx, srv)
                    }
                )
            }
        }

        tabDefs.forEach { (tabKey, label) ->
            val pill = TextView(ctx).apply {
                text = label
                textSize = 12.5f
                gravity = Gravity.CENTER
                setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8))
                setOnClickListener {
                    activeTab = tabKey
                    renderActiveTab()
                }
            }
            DeviceDisplayUtils.attachTvFocusEffect(pill, 1.04f, 99f, true)
            tabContainer.addView(pill)
            tabViews[tabKey] = pill
        }

        renderActiveTab()

        // Live real-time listener: refreshes Audio/Picture/Playback immediately when ExoPlayer updates tracks/resolution
        val liveListener = object : androidx.media3.common.Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                panel.post {
                    if (dialog.isShowing && (activeTab == InitialTab.AUDIO || activeTab == InitialTab.PICTURE || activeTab == InitialTab.PLAYBACK)) {
                        renderActiveTab()
                    }
                }
            }
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                panel.post {
                    if (dialog.isShowing && (activeTab == InitialTab.PICTURE || activeTab == InitialTab.PLAYBACK)) {
                        renderActiveTab()
                    }
                }
            }
        }
        val boundExo = engine?.player
        boundExo?.addListener(liveListener)
        dialog.setOnDismissListener {
            runCatching { boundExo?.removeListener(liveListener) }
        }

        dialog.setContentView(panel)
        AppFontManager.applyToDialog(dialog, dialog.context)
        dialog.show()
        dialog.window?.apply {
            setLayout(sheetW, sheetH)
            setGravity(if (snapshot.isFullscreen) Gravity.END else Gravity.BOTTOM)
        }
        panel.translationX = if (snapshot.isFullscreen) dpF(ctx, 80f) else 0f
        panel.translationY = if (snapshot.isFullscreen) 0f else dpF(ctx, 60f)
        panel.alpha = 0f
        panel.animate().translationX(0f).translationY(0f).alpha(1f).setDuration(200L).start()
        return dialog
    }

    private fun buildSubtitlesTab(
        ctx: Context,
        fontBold: Typeface,
        fontReg: Typeface,
        host: LinearLayout,
        subtitles: List<SubtitleTrack>,
        selectedId: String,
        offsetMs: Long,
        expandedMore: Boolean,
        expandedGroup: String?,
        onToggleMore: () -> Unit,
        onExpandGroup: (String) -> Unit,
        onOff: () -> Unit,
        onSelectTrack: (SubtitleTrack) -> Unit,
        onAutoSync: () -> Unit,
        onAdjustOffset: (Long) -> Unit,
        onRefresh: () -> Unit,
        onPickLocal: () -> Unit
    ) {
        val activeTrack = subtitles.firstOrNull { it.id == selectedId }
        val activeTitle = if (activeTrack != null) {
            tr(ctx, "مفعّل: ${activeTrack.languageLabel}", "Actif : ${activeTrack.languageLabel}", "Active: ${activeTrack.languageLabel}")
        } else {
            tr(ctx, "الترجمة متوقفة", "Sous-titres désactivés", "Subtitles Off")
        }

        // Compact Status + Timing Sync Card
        val syncCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = optionCardBg(ctx, active = false, radiusDp = 16f)
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 14)
            }
        }
        val statusHeader = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 10)
            }
        }
        statusHeader.addView(TextView(ctx).apply {
            text = activeTitle
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        statusHeader.addView(TextView(ctx).apply {
            text = "${tr(ctx, "الإزاحة", "Décalage", "Sync")} ${formatOffsetSec(offsetMs)}"
            setTextColor("#38BDF8".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#1E38BDF8".toColorInt(), 99f, "#4438BDF8".toColorInt())
            setPadding(dp(ctx, 9), dp(ctx, 3), dp(ctx, 9), dp(ctx, 3))
        })
        syncCard.addView(statusHeader)

        val syncRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val btnAutoSync = TextView(ctx).apply {
            text = tr(ctx, "مزامنة تلقائية", "Sync Auto", "Auto Sync")
            setTextColor("#0B0D12".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, Color.WHITE, 99f)
            setPadding(dp(ctx, 12), dp(ctx, 7), dp(ctx, 12), dp(ctx, 7))
            setOnClickListener { onAutoSync() }
        }
        syncRow.addView(btnAutoSync)
        syncRow.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        val btnMinus = TextView(ctx).apply {
            text = "-0.5s"
            setTextColor("#E2E8F0".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#1C2230".toColorInt(), 12f, "#2B3448".toColorInt())
            setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(ctx, 5)
            }
            setOnClickListener { onAdjustOffset(-500L) }
        }
        val tvManual = TextView(ctx).apply {
            text = formatOffsetSec(offsetMs)
            setTextColor(Color.WHITE)
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#182132".toColorInt(), 12f, "#4038BDF8".toColorInt())
            setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(ctx, 5)
            }
            setOnClickListener { onAdjustOffset(-offsetMs) }
        }
        val btnPlus = TextView(ctx).apply {
            text = "+0.5s"
            setTextColor("#E2E8F0".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#1C2230".toColorInt(), 12f, "#2B3448".toColorInt())
            setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            setOnClickListener { onAdjustOffset(500L) }
        }
        syncRow.addView(btnMinus)
        syncRow.addView(tvManual)
        syncRow.addView(btnPlus)
        syncCard.addView(syncRow)
        host.addView(syncCard)

        // Off Card
        val isOff = selectedId == "NONE" || selectedId.isBlank()
        val offRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = optionCardBg(ctx, isOff, 14f)
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 8)
            }
            setOnClickListener { onOff() }
        }
        offRow.addView(TextView(ctx).apply {
            text = tr(ctx, "إيقاف الترجمة", "Désactivé", "Off")
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = if (isOff) fontBold else fontReg
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (isOff) offRow.addView(buildCheckBadge(ctx, fontBold))
        host.addView(offRow)

        // Group subtitles by language code
        val grouped = LinkedHashMap<String, MutableList<SubtitleTrack>>()
        subtitles.forEach { t ->
            val key = t.languageCode.lowercase(Locale.ROOT).take(2).ifBlank { "un" }
            grouped.getOrPut(key) { mutableListOf() }.add(t)
        }

        val primaryOrder = listOf("ar", "en", "fr")
        val primaryGroups = primaryOrder.mapNotNull { code -> grouped[code]?.let { code to it } }
        val otherGroups = grouped.entries.filter { it.key !in primaryOrder }.map { it.key to it.value }

        fun addLanguageGroupRow(langCode: String, tracks: List<SubtitleTrack>) {
            val isGroupActive = tracks.any { it.id == selectedId }
            val displayName = when (langCode) {
                "ar" -> "Arabic"
                "en" -> "English"
                "fr" -> "Français"
                else -> tracks.first().languageLabel.ifBlank { langCode.uppercase(Locale.ROOT) }
            }
            val nativeSub = when (langCode) {
                "ar" -> "العربية · ${tracks.size} files"
                "fr" -> "Français · ${tracks.size} fichiers"
                else -> "${tracks.size} files"
            }

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = optionCardBg(ctx, isGroupActive, 14f)
                setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(ctx, 8)
                }
                setOnClickListener {
                    if (tracks.size == 1) {
                        onSelectTrack(tracks.first())
                    } else if (!isGroupActive) {
                        onSelectTrack(tracks.first())
                    } else {
                        onExpandGroup(langCode)
                    }
                }
            }
            val flagRes = languageFlagDrawable(langCode)
            if (flagRes != 0) {
                row.addView(ImageView(ctx).apply {
                    setImageResource(flagRes)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 28), dp(ctx, 20)).apply {
                        marginEnd = dp(ctx, 12)
                    }
                })
            } else {
                row.addView(TextView(ctx).apply {
                    text = langCode.uppercase(Locale.ROOT)
                    setTextColor("#E2E8F0".toColorInt())
                    textSize = 10f
                    typeface = fontBold
                    gravity = Gravity.CENTER
                    background = pillBg(ctx, "#202736".toColorInt(), 6f, "#2E3950".toColorInt())
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 28), dp(ctx, 20)).apply {
                        marginEnd = dp(ctx, 12)
                    }
                })
            }

            val textCol = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(ctx).apply {
                text = displayName
                setTextColor(Color.WHITE)
                textSize = 14.5f
                typeface = if (isGroupActive) fontBold else fontReg
            })
            textCol.addView(TextView(ctx).apply {
                text = nativeSub
                setTextColor("#94A3B8".toColorInt())
                textSize = 11.5f
                typeface = fontReg
            })
            row.addView(textCol)

            if (isGroupActive) row.addView(buildCheckBadge(ctx, fontBold))
            if (tracks.size > 1) {
                val chevron = TextView(ctx).apply {
                    text = if (expandedGroup == langCode) "⌄" else "›"
                    setTextColor("#94A3B8".toColorInt())
                    textSize = 19f
                    typeface = fontBold
                    setPadding(dp(ctx, 8), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2))
                    setOnClickListener { onExpandGroup(langCode) }
                }
                row.addView(chevron)
            }
            host.addView(row)

            if (expandedGroup == langCode && tracks.size > 1) {
                tracks.take(12).forEachIndexed { idx, track ->
                    val subActive = track.id == selectedId
                    val subRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = optionCardBg(ctx, subActive, 12f)
                        setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            marginStart = dp(ctx, 14)
                            bottomMargin = dp(ctx, 6)
                        }
                        setOnClickListener { onSelectTrack(track) }
                    }
                    subRow.addView(TextView(ctx).apply {
                        text = "#${idx + 1} · ${track.languageLabel}"
                        setTextColor(Color.WHITE)
                        textSize = 12.5f
                        typeface = if (subActive) fontBold else fontReg
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    if (subActive) subRow.addView(buildCheckBadge(ctx, fontBold))
                    host.addView(subRow)
                }
            }
        }

        primaryGroups.forEach { (code, list) -> addLanguageGroupRow(code, list) }

        if (otherGroups.isNotEmpty()) {
            val btnMore = TextView(ctx).apply {
                text = if (expandedMore) {
                    tr(ctx, "إخفاء اللغات الإضافية ▲", "Masquer les langues ▲", "Hide Languages ▲")
                } else {
                    tr(ctx, "لغات أخرى (${otherGroups.size}) ▼", "Plus de langues (${otherGroups.size}) ▼", "More Languages (${otherGroups.size}) ▼")
                }
                setTextColor("#7DD3FC".toColorInt())
                textSize = 12.5f
                typeface = fontBold
                gravity = Gravity.CENTER
                background = pillBg(ctx, "#141925".toColorInt(), 12f, "#243047".toColorInt())
                setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(ctx, 4)
                    bottomMargin = dp(ctx, 8)
                }
                setOnClickListener { onToggleMore() }
            }
            host.addView(btnMore)
            if (expandedMore) {
                otherGroups.forEach { (code, list) -> addLanguageGroupRow(code, list) }
            }
        }

        // Bottom utility pills: Refresh Subtitles + Load Local .SRT/.VTT
        val utilRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 8)
            }
        }
        val btnRefresh = TextView(ctx).apply {
            text = tr(ctx, "تحديث الترجمة", "Actualiser", "Refresh")
            setTextColor(Color.WHITE)
            textSize = 12.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = pillBg(ctx, "#181D2B".toColorInt(), 14f, "#2A3347".toColorInt())
            setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(ctx, 6) }
            setOnClickListener { onRefresh() }
        }
        val btnLocal = TextView(ctx).apply {
            text = tr(ctx, "ملف .SRT محلي", "Fichier .SRT", "Local .SRT")
            setTextColor("#0B0D12".toColorInt())
            textSize = 12.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = pillBg(ctx, Color.WHITE, 14f)
            setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 11))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(ctx, 6) }
            setOnClickListener { onPickLocal() }
        }
        utilRow.addView(btnRefresh)
        utilRow.addView(btnLocal)
        host.addView(utilRow)
    }

    private fun buildStyleTab(
        ctx: Context,
        fontBold: Typeface,
        fontReg: Typeface,
        host: LinearLayout,
        sizeSp: Float,
        color: Int,
        bgAlpha: Int,
        liftDp: Int,
        onUpdate: (Float, Int, Int, Int) -> Unit
    ) {
        // Cinema Preview Stage
        val previewBox = FrameLayout(ctx).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf("#0E131F".toColorInt(), "#06080D".toColorInt())
            ).apply {
                cornerRadius = dpF(ctx, 16f)
                setStroke(dp(ctx, 1), "#26FFFFFF".toColorInt())
            }
            setPadding(dp(ctx, 16), dp(ctx, 20), dp(ctx, 16), dp(ctx, 20))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 16)
            }
        }
        previewBox.addView(TextView(ctx).apply {
            text = tr(ctx, "معاينة شكل الترجمة على الشاشة", "Aperçu des sous-titres à l'écran", "Subtitle appearance preview")
            setTextColor(color)
            textSize = sizeSp.coerceIn(13f, 24f)
            typeface = fontBold
            gravity = Gravity.CENTER
            background = if (bgAlpha > 0) pillBg(ctx, Color.argb(bgAlpha, 0, 0, 0), 8f) else null
            setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        })
        host.addView(previewBox)

        fun addChipGroup(title: String, items: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) {
            host.addView(TextView(ctx).apply {
                text = title
                setTextColor("#94A3B8".toColorInt())
                textSize = 11.5f
                typeface = fontBold
                setPadding(dp(ctx, 2), dp(ctx, 4), 0, dp(ctx, 8))
            })
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(ctx, 14)
                }
            }
            items.forEachIndexed { idx, (label, active) ->
                val chip = TextView(ctx).apply {
                    text = label
                    setTextColor(if (active) "#0B0D12".toColorInt() else "#CBD5E1".toColorInt())
                    textSize = 12.5f
                    typeface = if (active) fontBold else fontReg
                    gravity = Gravity.CENTER
                    background = if (active) pillBg(ctx, Color.WHITE, 12f)
                    else pillBg(ctx, "#141824".toColorInt(), 12f, "#222A3B".toColorInt())
                    setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) marginStart = dp(ctx, 7)
                    }
                    setOnClickListener { onPick(idx) }
                }
                row.addView(chip)
            }
            host.addView(row)
        }

        val sizes = listOf(14f, 16f, 19f, 22f)
        addChipGroup(
            tr(ctx, "حجم الخط", "Taille", "Font Size"),
            listOf("S" to (sizeSp <= 14.5f), "M" to (sizeSp in 14.6f..17.5f), "L" to (sizeSp in 17.6f..20.5f), "XL" to (sizeSp > 20.5f))
        ) { idx -> onUpdate(sizes[idx], color, bgAlpha, liftDp) }

        val colors = listOf(Color.WHITE, "#FDE047".toColorInt(), "#38BDF8".toColorInt(), "#4ADE80".toColorInt())
        addChipGroup(
            tr(ctx, "لون النص", "Couleur", "Text Color"),
            listOf(
                tr(ctx, "أبيض", "Blanc", "White") to (color == colors[0]),
                tr(ctx, "أصفر", "Jaune", "Yellow") to (color == colors[1]),
                tr(ctx, "سماوي", "Cyan", "Cyan") to (color == colors[2]),
                tr(ctx, "أخضر", "Vert", "Green") to (color == colors[3])
            )
        ) { idx -> onUpdate(sizeSp, colors[idx], bgAlpha, liftDp) }

        val alphas = listOf(0, 140, 220)
        addChipGroup(
            tr(ctx, "خلفية الترجمة", "Fond", "Background"),
            listOf(
                tr(ctx, "شفاف", "Aucun", "None") to (bgAlpha == 0),
                tr(ctx, "نصف داكن", "Semi", "Semi") to (bgAlpha in 1..180),
                tr(ctx, "داكن", "Solide", "Solid") to (bgAlpha > 180)
            )
        ) { idx -> onUpdate(sizeSp, color, alphas[idx], liftDp) }

        val lifts = listOf(0, 18, 36)
        addChipGroup(
            tr(ctx, "ارتفاع الترجمة", "Position", "Vertical Position"),
            listOf(
                tr(ctx, "أسفل", "Bas", "Low") to (liftDp <= 8),
                tr(ctx, "وسط", "Moyen", "Mid") to (liftDp in 9..26),
                tr(ctx, "مرتفع", "Haut", "High") to (liftDp > 26)
            )
        ) { idx -> onUpdate(sizeSp, color, bgAlpha, lifts[idx]) }
    }

    private fun addLiveStreamInfoBanner(
        ctx: Context,
        fontBold: Typeface,
        fontReg: Typeface,
        host: LinearLayout,
        engine: PrimePlayerEngine?,
        fallbackServerName: String
    ) {
        val liveServer = engine?.getLiveActualServerName()?.ifBlank { fallbackServerName } ?: fallbackServerName
        val liveQuality = engine?.getLiveActualQualityDisplay()?.ifBlank { "Auto" } ?: "Auto"

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf("#162033".toColorInt(), "#111622".toColorInt())
            ).apply {
                cornerRadius = dpF(ctx, 16f)
                setStroke(dp(ctx, 1), "#4438BDF8".toColorInt())
            }
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 16) }
        }
        val leftCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        leftCol.addView(TextView(ctx).apply {
            text = tr(ctx, "السيرفر الفعلي الآن", "Serveur actif", "Active Server")
            setTextColor("#94A3B8".toColorInt())
            textSize = 10.5f
            typeface = fontReg
        })
        leftCol.addView(TextView(ctx).apply {
            text = liveServer.ifBlank { "REYZO Multi" }
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = fontBold
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        val qualPill = TextView(ctx).apply {
            text = liveQuality
            setTextColor("#0B0D12".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#38BDF8".toColorInt(), 99f)
            setPadding(dp(ctx, 11), dp(ctx, 5), dp(ctx, 11), dp(ctx, 5))
        }
        card.addView(leftCol)
        card.addView(qualPill)
        host.addView(card)
    }

    private fun buildAudioTab(
        ctx: Context,
        fontBold: Typeface,
        fontReg: Typeface,
        host: LinearLayout,
        engine: PrimePlayerEngine?,
        onPicked: () -> Unit
    ) {
        val tracks = engine?.getAvailableAudioTracks().orEmpty()
        host.addView(TextView(ctx).apply {
            text = when {
                tracks.size <= 1 -> tr(
                    ctx,
                    "مسار صوتي واحد متوفر في هذا المصدر",
                    "1 seule piste audio disponible dans cette source",
                    "1 audio track available in this source"
                )
                else -> tr(
                    ctx,
                    "المسارات الصوتية المتوفرة (${tracks.size})",
                    "Pistes audio disponibles (${tracks.size})",
                    "Available Audio Tracks (${tracks.size})"
                )
            }
            setTextColor("#94A3B8".toColorInt())
            textSize = 12f
            typeface = fontBold
            setPadding(dp(ctx, 2), 0, 0, dp(ctx, 10))
        })

        if (tracks.isEmpty()) {
            val singleCard = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = optionCardBg(ctx, active = true, radiusDp = 15f)
                setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13))
            }
            singleCard.addView(TextView(ctx).apply {
                text = tr(ctx, "الصوت الأصلي (مفعّل)", "Audio original (Actif)", "Original Audio (Active)")
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = fontBold
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            singleCard.addView(buildCheckBadge(ctx, fontBold))
            host.addView(singleCard)
            return
        }

        tracks.forEach { t ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = optionCardBg(ctx, t.isSelected, 15f)
                setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(ctx, 8)
                }
                setOnClickListener {
                    if (t.groupIndex >= 0) {
                        engine?.selectAudioTrack(t)
                        onPicked()
                    }
                }
            }
            row.addView(TextView(ctx).apply {
                text = t.label
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = if (t.isSelected) fontBold else fontReg
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (t.isSelected) row.addView(buildCheckBadge(ctx, fontBold))
            host.addView(row)
        }
    }

    private fun buildPictureTab(
        ctx: Context,
        fontBold: Typeface,
        fontReg: Typeface,
        host: LinearLayout,
        engine: PrimePlayerEngine?,
        resizeIdx: Int,
        selectedQualityH: Int?,
        onResize: (Int) -> Unit,
        onBrightness: (Float) -> Unit,
        onQuality: (Int?) -> Unit
    ) {
        addLiveStreamInfoBanner(ctx, fontBold, fontReg, host, engine, "")

        host.addView(TextView(ctx).apply {
            text = tr(ctx, "مقياس العرض", "Format d'image", "Aspect Ratio")
            setTextColor("#94A3B8".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            setPadding(dp(ctx, 2), 0, 0, dp(ctx, 8))
        })
        val modes = listOf(
            tr(ctx, "مناسب", "Ajuster", "Fit"),
            tr(ctx, "ملء", "Étirer", "Stretch"),
            tr(ctx, "تكبير", "Zoom", "Zoom")
        )
        val modeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 16)
            }
        }
        modes.forEachIndexed { idx, label ->
            val active = idx == resizeIdx
            modeRow.addView(TextView(ctx).apply {
                text = label
                setTextColor(if (active) "#0B0D12".toColorInt() else Color.WHITE)
                textSize = 13f
                typeface = if (active) fontBold else fontReg
                gravity = Gravity.CENTER
                background = if (active) pillBg(ctx, Color.WHITE, 12f)
                else pillBg(ctx, "#141824".toColorInt(), 12f, "#222A3B".toColorInt())
                setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(ctx, 8)
                }
                setOnClickListener { onResize(idx) }
            })
        }
        host.addView(modeRow)

        // Brightness slider
        host.addView(TextView(ctx).apply {
            text = tr(ctx, "السطوع", "Luminosité", "Brightness")
            setTextColor("#94A3B8".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            setPadding(dp(ctx, 2), 0, 0, dp(ctx, 6))
        })
        val sb = SeekBar(ctx).apply {
            max = 100
            progress = 70
            progressTintList = android.content.res.ColorStateList.valueOf("#38BDF8".toColorInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 16)
            }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) onBrightness((progress / 100f).coerceIn(0.08f, 1f))
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        host.addView(sb)

        // Quick Video Quality Selector (CinemaScope width+height accurate!)
        host.addView(TextView(ctx).apply {
            text = tr(ctx, "جودة الفيديو", "Qualité vidéo", "Video Quality")
            setTextColor("#94A3B8".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            setPadding(dp(ctx, 2), 0, 0, dp(ctx, 8))
        })
        val qualities = engine?.getAvailableQualityTracks().orEmpty()
        val liveAutoDisplay = engine?.getLiveActualQualityDisplay()?.takeIf { it.isNotBlank() && it != "Auto" }
        val autoLabel = if (liveAutoDisplay != null) "Auto ($liveAutoDisplay)" else "Auto (Smart)"
        val options = mutableListOf<Triple<String, String, Int?>>(Triple(autoLabel, "AUTO", null))
        qualities.forEach { q ->
            val (effH, tier) = engine?.classifyResolution(q.width, q.height) ?: (q.height to "FHD")
            if (effH > 0 && options.none { it.third == effH }) {
                val shortTier = when {
                    effH >= 2160 -> "4K"
                    effH >= 1440 -> "2K"
                    effH >= 1080 -> "FHD"
                    effH >= 720 -> "HD"
                    else -> "SD"
                }
                options.add(Triple("${effH}p ($tier)", shortTier, effH))
            }
        }
        options.forEach { (label, badge, h) ->
            val active = selectedQualityH == h
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = optionCardBg(ctx, active, 14f)
                setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(ctx, 7)
                }
                setOnClickListener { onQuality(h) }
            }
            row.addView(TextView(ctx).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = if (active) fontBold else fontReg
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(ctx).apply {
                text = badge
                setTextColor(if (active) "#0B0D12".toColorInt() else "#CBD5E1".toColorInt())
                textSize = 10f
                typeface = fontBold
                background = pillBg(
                    ctx,
                    if (active) "#38BDF8".toColorInt() else "#1C2230".toColorInt(),
                    99f
                )
                setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3))
            })
            if (active) row.addView(buildCheckBadge(ctx, fontBold))
            host.addView(row)
        }
    }

    private fun buildPlaybackTab(
        ctx: Context,
        fontBold: Typeface,
        fontReg: Typeface,
        host: LinearLayout,
        engine: PrimePlayerEngine?,
        currentSpeed: Float,
        servers: List<StreamSource>,
        currentServerIdx: Int,
        onSpeed: (Float) -> Unit,
        onServer: (Int, StreamSource) -> Unit
    ) {
        val fallbackName = servers.getOrNull(currentServerIdx)?.label.orEmpty()
        addLiveStreamInfoBanner(ctx, fontBold, fontReg, host, engine, fallbackName)

        host.addView(TextView(ctx).apply {
            text = tr(ctx, "سرعة التشغيل", "Vitesse de lecture", "Playback Speed")
            setTextColor("#94A3B8".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            setPadding(dp(ctx, 2), 0, 0, dp(ctx, 8))
        })
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val speedRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 18)
            }
        }
        speeds.forEachIndexed { idx, sp ->
            val active = kotlin.math.abs(currentSpeed - sp) < 0.05f
            val lbl = if (sp == 1.0f) "1x" else if (sp == 2.0f) "2x" else "${sp}x"
            speedRow.addView(TextView(ctx).apply {
                text = lbl
                setTextColor(if (active) "#0B0D12".toColorInt() else Color.WHITE)
                textSize = 12f
                typeface = if (active) fontBold else fontReg
                gravity = Gravity.CENTER
                background = if (active) pillBg(ctx, Color.WHITE, 11f)
                else pillBg(ctx, "#141824".toColorInt(), 11f, "#222A3B".toColorInt())
                setPadding(dp(ctx, 6), dp(ctx, 9), dp(ctx, 6), dp(ctx, 9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(ctx, 5)
                }
                setOnClickListener { onSpeed(sp) }
            })
        }
        host.addView(speedRow)

        // Verified Working Servers Section
        host.addView(TextView(ctx).apply {
            text = tr(
                ctx,
                "السيرفرات المدعومة (${servers.size})",
                "Serveurs disponibles (${servers.size})",
                "Supported Servers (${servers.size})"
            )
            setTextColor("#94A3B8".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            setPadding(dp(ctx, 2), 0, 0, dp(ctx, 8))
        })
        servers.forEachIndexed { idx, srv ->
            val active = idx == currentServerIdx
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = optionCardBg(ctx, active, 15f)
                setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(ctx, 8)
                }
                setOnClickListener { onServer(idx, srv) }
            }
            val dot = View(ctx).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (active || srv.isDirectStream) "#22C55E".toColorInt() else "#64748B".toColorInt())
                }
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 8), dp(ctx, 8)).apply { marginEnd = dp(ctx, 10) }
            }
            row.addView(dot)
            row.addView(TextView(ctx).apply {
                text = srv.label.ifBlank { "Server ${idx + 1}" }
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = if (active) fontBold else fontReg
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (active) row.addView(buildCheckBadge(ctx, fontBold))
            host.addView(row)
        }
    }
}
