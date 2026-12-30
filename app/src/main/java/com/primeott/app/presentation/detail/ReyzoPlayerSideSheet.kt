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
import android.widget.ProgressBar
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
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.player.PrimePlayerEngine
import java.util.Locale

/**
 * Flagship 5-Tab Player Drawer Sheet (Subtitles | Style | Audio | Picture | Playback).
 * Docks smoothly on the right edge in fullscreen landscape (matching Netflix/Apple/TryBox),
 * and as a bottom obsidian sheet in portrait.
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
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.45f)
            if (snapshot.isFullscreen) {
                setFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN
                )
            }
        }

        val dm = ctx.resources.displayMetrics
        val sheetW = if (snapshot.isFullscreen) {
            minOf((dm.widthPixels * 0.46f).toInt().coerceAtLeast(dp(ctx, 320)), dp(ctx, 430))
        } else {
            ViewGroup.LayoutParams.MATCH_PARENT
        }
        val sheetH = if (snapshot.isFullscreen) {
            ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            (dm.heightPixels * 0.70f).toInt()
        }

        val panel = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor("#F40D0E12".toColorInt())
                cornerRadii = if (snapshot.isFullscreen) {
                    val r = dpF(ctx, 20f)
                    floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                } else {
                    val r = dpF(ctx, 22f)
                    floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                }
                setStroke(dp(ctx, 1), "#22FFFFFF".toColorInt())
            }
            layoutParams = ViewGroup.LayoutParams(sheetW, sheetH)
        }

        // Top Header: Title + Close (×)
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 20), dp(ctx, 16), dp(ctx, 14), dp(ctx, 8))
        }
        val tvHeaderTitle = TextView(ctx).apply {
            text = tr(ctx, "الصوت والترجمة والإعدادات", "Audio & Sous-titres", "Audio & Subtitles")
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClose = TextView(ctx).apply {
            text = "✕"
            setTextColor("#CBD5E1".toColorInt())
            textSize = 17f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 36), dp(ctx, 36))
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(tvHeaderTitle)
        header.addView(btnClose)
        panel.addView(header)

        // 5-Tab Strip (Subtitles | Style | Audio | Picture | Playback) with crimson active underline
        var activeTab = initialTab
        val tabDefs = listOf(
            InitialTab.SUBTITLES to tr(ctx, "الترجمة", "Sous-titres", "Subtitles"),
            InitialTab.STYLE to tr(ctx, "المظهر", "Style", "Style"),
            InitialTab.AUDIO to tr(ctx, "الصوت", "Audio", "Audio"),
            InitialTab.PICTURE to tr(ctx, "الصورة", "Image", "Picture"),
            InitialTab.PLAYBACK to tr(ctx, "التشغيل", "Lecture", "Playback")
        )
        val tabViews = LinkedHashMap<InitialTab, Pair<TextView, View>>()
        val tabScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val tabRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(ctx, 14), 0, dp(ctx, 14), 0)
        }
        tabScroll.addView(tabRow)
        panel.addView(tabScroll)

        // Subtle divider below tabs
        panel.addView(View(ctx).apply {
            setBackgroundColor("#1AFFFFFF".toColorInt())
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
            setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 20))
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
            tabViews.forEach { (tabKey, pair) ->
                val isSel = tabKey == activeTab
                pair.first.setTextColor(if (isSel) Color.WHITE else "#8A92A6".toColorInt())
                pair.first.typeface = if (isSel) fontBold else fontReg
                pair.second.visibility = if (isSel) View.VISIBLE else View.INVISIBLE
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
            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), 0)
                setOnClickListener {
                    activeTab = tabKey
                    renderActiveTab()
                }
            }
            val tv = TextView(ctx).apply {
                text = label
                textSize = 13.5f
                setPadding(0, dp(ctx, 2), 0, dp(ctx, 8))
            }
            val underline = View(ctx).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(ctx, 2f)
                    setColor("#E50914".toColorInt())
                }
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 3))
            }
            col.addView(tv)
            col.addView(underline)
            DeviceDisplayUtils.attachTvFocusEffect(col, 1.04f, 8f, true)
            tabRow.addView(col)
            tabViews[tabKey] = tv to underline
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
            tr(ctx, "الترجمة متوقفة", "Sous-titres désactivés", "Active: Off")
        }

        // Active status + Offset subtitle (matching Screenshot 5)
        host.addView(TextView(ctx).apply {
            text = activeTitle
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontBold
        })
        host.addView(TextView(ctx).apply {
            text = "${tr(ctx, "الإزاحة", "Décalage", "Offset")} ${formatOffsetSec(offsetMs)}"
            setTextColor("#94A3B8".toColorInt())
            textSize = 11.5f
            typeface = fontReg
            setPadding(0, dp(ctx, 2), 0, dp(ctx, 10))
        })

        // Sync Controls Row: [Auto Sync]   [-0.5s] [Manual +0.0s] [+0.5s]
        val syncRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 12)
            }
        }
        val btnAutoSync = TextView(ctx).apply {
            text = tr(ctx, "مزامنة تلقائية", "Sync Auto", "Auto Sync")
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold
            background = pillBg(ctx, "#262933".toColorInt(), 18f, "#33FFFFFF".toColorInt())
            setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
            setOnClickListener { onAutoSync() }
        }
        syncRow.addView(btnAutoSync)
        syncRow.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })
        val btnMinus = TextView(ctx).apply {
            text = "-0.5s"
            setTextColor("#E2E8F0".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#1E2028".toColorInt(), 14f, "#26FFFFFF".toColorInt())
            setPadding(dp(ctx, 9), dp(ctx, 6), dp(ctx, 9), dp(ctx, 6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(ctx, 5)
            }
            setOnClickListener { onAdjustOffset(-500L) }
        }
        val tvManual = TextView(ctx).apply {
            text = "${tr(ctx, "يدوي", "Manuel", "Manual")} ${formatOffsetSec(offsetMs)}"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#262933".toColorInt(), 18f, "#33FFFFFF".toColorInt())
            setPadding(dp(ctx, 11), dp(ctx, 6), dp(ctx, 11), dp(ctx, 6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(ctx, 5)
            }
            setOnClickListener { onAdjustOffset(-offsetMs) } // tap to reset 0.0s
        }
        val btnPlus = TextView(ctx).apply {
            text = "+0.5s"
            setTextColor("#E2E8F0".toColorInt())
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#1E2028".toColorInt(), 14f, "#26FFFFFF".toColorInt())
            setPadding(dp(ctx, 9), dp(ctx, 6), dp(ctx, 9), dp(ctx, 6))
            setOnClickListener { onAdjustOffset(500L) }
        }
        syncRow.addView(btnMinus)
        syncRow.addView(tvManual)
        syncRow.addView(btnPlus)
        host.addView(syncRow)

        host.addView(View(ctx).apply {
            setBackgroundColor("#16FFFFFF".toColorInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1))
        })

        // Off row
        val offRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 4), dp(ctx, 13), dp(ctx, 4), dp(ctx, 13))
            setOnClickListener { onOff() }
        }
        offRow.addView(TextView(ctx).apply {
            text = tr(ctx, "إيقاف الترجمة", "Désactivé", "Off")
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = if (selectedId == "NONE" || selectedId.isBlank()) fontBold else fontReg
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (selectedId == "NONE" || selectedId.isBlank()) {
            offRow.addView(TextView(ctx).apply {
                text = "✓"
                setTextColor("#E50914".toColorInt())
                textSize = 16f
                typeface = fontBold
            })
        }
        host.addView(offRow)

        host.addView(View(ctx).apply {
            setBackgroundColor("#14FFFFFF".toColorInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1))
        })

        // Group subtitles by language code (primary: ar, en, fr; rest inside "More Languages")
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
                setPadding(dp(ctx, 4), dp(ctx, 12), dp(ctx, 4), dp(ctx, 12))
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
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 19)).apply {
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
                    background = pillBg(ctx, "#22FFFFFF".toColorInt(), 5f)
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 19)).apply {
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
                textSize = 15f
                typeface = if (isGroupActive) fontBold else fontReg
            })
            textCol.addView(TextView(ctx).apply {
                text = nativeSub
                setTextColor("#94A3B8".toColorInt())
                textSize = 11.5f
                typeface = fontReg
            })
            row.addView(textCol)

            if (isGroupActive) {
                row.addView(TextView(ctx).apply {
                    text = "✓"
                    setTextColor("#E50914".toColorInt())
                    textSize = 16f
                    typeface = fontBold
                    setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
                })
            }
            if (tracks.size > 1) {
                val chevron = TextView(ctx).apply {
                    text = if (expandedGroup == langCode) "⌄" else "›"
                    setTextColor("#94A3B8".toColorInt())
                    textSize = 18f
                    typeface = fontBold
                    setPadding(dp(ctx, 6), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2))
                    setOnClickListener { onExpandGroup(langCode) }
                }
                row.addView(chevron)
            }
            host.addView(row)

            // Expanded sub-files list for switching between alternative subtitle files
            if (expandedGroup == langCode && tracks.size > 1) {
                tracks.take(12).forEachIndexed { idx, track ->
                    val subActive = track.id == selectedId
                    val subRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = pillBg(
                            ctx,
                            if (subActive) "#2CE50914".toColorInt() else "#12FFFFFF".toColorInt(),
                            10f,
                            if (subActive) "#99E50914".toColorInt() else null
                        )
                        setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            marginStart = dp(ctx, 16)
                            bottomMargin = dp(ctx, 5)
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
                    if (subActive) {
                        subRow.addView(TextView(ctx).apply {
                            text = "✓"
                            setTextColor("#E50914".toColorInt())
                            textSize = 14f
                            typeface = fontBold
                        })
                    }
                    host.addView(subRow)
                }
            }

            host.addView(View(ctx).apply {
                setBackgroundColor("#12FFFFFF".toColorInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1))
            })
        }

        primaryGroups.forEach { (code, list) -> addLanguageGroupRow(code, list) }

        if (otherGroups.isNotEmpty()) {
            val btnMore = TextView(ctx).apply {
                text = if (expandedMore) {
                    tr(ctx, "إخفاء اللغات الإضافية ▲", "Masquer les langues ▲", "Hide Languages ▲")
                } else {
                    tr(ctx, "لغات أخرى (${otherGroups.size}) ▼", "Plus de langues (${otherGroups.size}) ▼", "More Languages (${otherGroups.size}) ▼")
                }
                setTextColor("#CBD5E1".toColorInt())
                textSize = 13f
                typeface = fontBold
                setPadding(dp(ctx, 4), dp(ctx, 13), dp(ctx, 4), dp(ctx, 10))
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
                topMargin = dp(ctx, 12)
            }
        }
        val btnRefresh = TextView(ctx).apply {
            text = tr(ctx, "تحديث الترجمة", "Actualiser", "Refresh")
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = pillBg(ctx, "#20232D".toColorInt(), 12f, "#28FFFFFF".toColorInt())
            setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(ctx, 6) }
            setOnClickListener { onRefresh() }
        }
        val btnLocal = TextView(ctx).apply {
            text = tr(ctx, "ملف .SRT محلي", "Fichier .SRT", "Local .SRT")
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = pillBg(ctx, "#20232D".toColorInt(), 12f, "#28FFFFFF".toColorInt())
            setPadding(dp(ctx, 12), dp(ctx, 9), dp(ctx, 12), dp(ctx, 9))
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
        // Preview banner
        val previewBox = FrameLayout(ctx).apply {
            background = pillBg(ctx, "#050608".toColorInt(), 14f, "#22FFFFFF".toColorInt())
            setPadding(dp(ctx, 16), dp(ctx, 18), dp(ctx, 16), dp(ctx, 18))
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
                textSize = 12f
                typeface = fontBold
                setPadding(0, dp(ctx, 4), 0, dp(ctx, 8))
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
                    setTextColor(if (active) Color.WHITE else "#CBD5E1".toColorInt())
                    textSize = 12.5f
                    typeface = if (active) fontBold else fontReg
                    gravity = Gravity.CENTER
                    background = pillBg(
                        ctx,
                        if (active) "#E50914".toColorInt() else "#1C1E26".toColorInt(),
                        12f,
                        if (active) "#FF4D57".toColorInt() else "#26FFFFFF".toColorInt()
                    )
                    setPadding(dp(ctx, 10), dp(ctx, 9), dp(ctx, 10), dp(ctx, 9))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) marginStart = dp(ctx, 6)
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
            background = pillBg(ctx, "#181C26".toColorInt(), 14f, "#2EFFFFFF".toColorInt())
            setPadding(dp(ctx, 14), dp(ctx, 11), dp(ctx, 14), dp(ctx, 11))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 14) }
        }
        val leftCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        leftCol.addView(TextView(ctx).apply {
            text = tr(ctx, "السيرفر الفعلي", "Serveur actif", "Active Server")
            setTextColor("#94A3B8".toColorInt())
            textSize = 10.5f
            typeface = fontReg
        })
        leftCol.addView(TextView(ctx).apply {
            text = liveServer.ifBlank { "REYZO Multi" }
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontBold
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        val qualPill = TextView(ctx).apply {
            text = liveQuality
            setTextColor(Color.WHITE)
            textSize = 11.5f
            typeface = fontBold
            background = pillBg(ctx, "#2CE50914".toColorInt(), 99f, "#99E50914".toColorInt())
            setPadding(dp(ctx, 10), dp(ctx, 5), dp(ctx, 10), dp(ctx, 5))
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
            setPadding(0, 0, 0, dp(ctx, 10))
        })

        if (tracks.isEmpty()) {
            val singleCard = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(ctx, "#20E50914".toColorInt(), 13f, "#66E50914".toColorInt())
                setPadding(dp(ctx, 14), dp(ctx, 13), dp(ctx, 14), dp(ctx, 13))
            }
            singleCard.addView(TextView(ctx).apply {
                text = tr(ctx, "الصوت الأصلي (مفعّل)", "Audio original (Actif)", "Original Audio (Active)")
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = fontBold
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            singleCard.addView(TextView(ctx).apply {
                text = "✓"
                setTextColor("#E50914".toColorInt())
                textSize = 15f
                typeface = fontBold
            })
            host.addView(singleCard)
            return
        }

        tracks.forEach { t ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(
                    ctx,
                    if (t.isSelected) "#26E50914".toColorInt() else "#14FFFFFF".toColorInt(),
                    13f,
                    if (t.isSelected) "#99E50914".toColorInt() else "#1AFFFFFF".toColorInt()
                )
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
            if (t.isSelected) {
                row.addView(TextView(ctx).apply {
                    text = "✓"
                    setTextColor("#E50914".toColorInt())
                    textSize = 16f
                    typeface = fontBold
                })
            }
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
            textSize = 12f
            typeface = fontBold
            setPadding(0, 0, 0, dp(ctx, 8))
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
                setTextColor(Color.WHITE)
                textSize = 13f
                typeface = if (active) fontBold else fontReg
                gravity = Gravity.CENTER
                background = pillBg(
                    ctx,
                    if (active) "#E50914".toColorInt() else "#1C1E26".toColorInt(),
                    12f,
                    if (active) "#FF4D57".toColorInt() else "#26FFFFFF".toColorInt()
                )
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
            textSize = 12f
            typeface = fontBold
            setPadding(0, 0, 0, dp(ctx, 6))
        })
        val sb = SeekBar(ctx).apply {
            max = 100
            progress = 70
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

        // Quick Video Quality Selector
        host.addView(TextView(ctx).apply {
            text = tr(ctx, "جودة الفيديو", "Qualité vidéo", "Video Quality")
            setTextColor("#94A3B8".toColorInt())
            textSize = 12f
            typeface = fontBold
            setPadding(0, 0, 0, dp(ctx, 8))
        })
        val qualities = engine?.getAvailableQualityTracks().orEmpty()
        val liveAutoDisplay = engine?.getLiveActualQualityDisplay()?.takeIf { it.isNotBlank() && it != "Auto" }
        val autoLabel = if (liveAutoDisplay != null) "Auto ($liveAutoDisplay)" else "Auto (Smart)"
        val options = mutableListOf<Pair<String, Int?>>(autoLabel to null)
        qualities.forEach { q ->
            if (q.height > 0 && options.none { it.second == q.height }) {
                val tier = when {
                    q.height >= 2160 -> "4K"
                    q.height >= 1080 -> "FHD"
                    q.height >= 720 -> "HD"
                    else -> "SD"
                }
                options.add("${q.height}p ($tier)" to q.height)
            }
        }
        options.forEach { (label, h) ->
            val active = selectedQualityH == h
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(
                    ctx,
                    if (active) "#26E50914".toColorInt() else "#14FFFFFF".toColorInt(),
                    12f,
                    if (active) "#99E50914".toColorInt() else "#1AFFFFFF".toColorInt()
                )
                setPadding(dp(ctx, 14), dp(ctx, 11), dp(ctx, 14), dp(ctx, 11))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(ctx, 6)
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
            if (active) {
                row.addView(TextView(ctx).apply {
                    text = "✓"
                    setTextColor("#E50914".toColorInt())
                    textSize = 15f
                    typeface = fontBold
                })
            }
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
            textSize = 12f
            typeface = fontBold
            setPadding(0, 0, 0, dp(ctx, 8))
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
                setTextColor(Color.WHITE)
                textSize = 12f
                typeface = if (active) fontBold else fontReg
                gravity = Gravity.CENTER
                background = pillBg(
                    ctx,
                    if (active) "#E50914".toColorInt() else "#1C1E26".toColorInt(),
                    10f,
                    if (active) "#FF4D57".toColorInt() else "#26FFFFFF".toColorInt()
                )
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
            textSize = 12f
            typeface = fontBold
            setPadding(0, 0, 0, dp(ctx, 8))
        })
        servers.forEachIndexed { idx, srv ->
            val active = idx == currentServerIdx
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(
                    ctx,
                    if (active) "#2AE50914".toColorInt() else "#14FFFFFF".toColorInt(),
                    13f,
                    if (active) "#B3E50914".toColorInt() else "#1CFFFFFF".toColorInt()
                )
                setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(ctx, 7)
                }
                setOnClickListener { onServer(idx, srv) }
            }
            val dot = View(ctx).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (active || srv.isDirectStream) "#22C55E".toColorInt() else "#94A3B8".toColorInt())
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
            if (active) {
                row.addView(TextView(ctx).apply {
                    text = "✓"
                    setTextColor("#E50914".toColorInt())
                    textSize = 15f
                    typeface = fontBold
                })
            }
            host.addView(row)
        }
    }
}
