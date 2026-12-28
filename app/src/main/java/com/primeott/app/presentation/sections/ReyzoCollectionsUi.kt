package com.primeott.app.presentation.sections

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.data.repository.PrimeVodExtractor
import com.primeott.app.domain.model.VodItem
import com.primeott.app.domain.model.WatchHistoryEntry
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.detail.ContentDetailActivity

/**
 * واجهات Netflix / HBO الفاخرة لصفحتي Continue Watching و My List بنمط Obsidian Cinema الموحّد
 * مع فلاتر فورية (الكل / أفلام / مسلسلات)، فرز ذكي، شريط تراجع فوري (Undo)، وإدارة كاملة بدون فقدان أي وظيفة.
 */
object ReyzoCollectionsUi {

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(ctx)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    private fun obsidianCanvasBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            Color.parseColor("#FF0B0D14"),
            Color.parseColor("#FF07080D"),
            Color.parseColor("#FF05060A")
        )
    )

    private fun chipBg(d: Float, active: Boolean): GradientDrawable = GradientDrawable().apply {
        cornerRadius = 999f * d
        if (active) {
            colors = intArrayOf(Color.parseColor("#E50914"), Color.parseColor("#FF2E3B"))
            orientation = GradientDrawable.Orientation.LEFT_RIGHT
        } else {
            setColor(Color.parseColor("#14FFFFFF"))
            setStroke((1f * d).toInt().coerceAtLeast(1), Color.parseColor("#24FFFFFF"))
        }
    }

    private fun openVod(ctx: Context, vod: VodItem) {
        PrimeVodExtractor.prefetchForVod(vod)
        ctx.startActivity(Intent(ctx, ContentDetailActivity::class.java).apply {
            putExtra(ContentDetailActivity.EXTRA_VOD, vod)
        })
    }

    private fun openHistoryEntry(ctx: Context, entry: WatchHistoryEntry) {
        val vod = VodItem(
            id = entry.id,
            title = entry.title,
            category = if (entry.isSeries) "Series" else "Movie",
            rating = entry.rating,
            year = entry.year,
            posterUrl = entry.posterUrl,
            backdropUrl = entry.backdropUrl,
            streamUrls = emptyList(),
            isSeries = entry.isSeries,
            savedPositionMs = entry.positionMs,
            totalDurationMs = entry.durationMs
        )
        openVod(ctx, vod)
    }

    private fun showObsidianConfirmPopup(
        ctx: Context,
        titleText: String,
        messageText: String,
        confirmLabel: String,
        onConfirm: () -> Unit
    ) {
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(0.76f)

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            setBackgroundResource(R.drawable.bg_obsidian_popup_card)
            setPadding(dp(22), 0, dp(22), dp(20))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        card.addView(View(ctx).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#E50914"), Color.TRANSPARENT)
            ).apply { cornerRadius = dp(4).toFloat() }
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(3)).apply { bottomMargin = dp(20) }
        })
        card.addView(TextView(ctx).apply {
            text = titleText
            setTextColor(Color.WHITE)
            textSize = 18.5f
            typeface = fontBold
            gravity = Gravity.CENTER
        })
        card.addView(TextView(ctx).apply {
            text = messageText
            setTextColor(Color.parseColor("#AEB8CC"))
            textSize = 13.5f
            typeface = fontReg
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(20))
        })

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
        }
        row.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.common_cancel)
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 14f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(Color.parseColor("#16FFFFFF"))
                setStroke(dp(1), Color.parseColor("#26FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { dialog.dismiss() }
        })
        row.addView(TextView(ctx).apply {
            text = confirmLabel
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#E50914"), Color.parseColor("#FF2E3B"))
            ).apply { cornerRadius = dp(13).toFloat() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp(6)
            }
            setOnClickListener {
                dialog.dismiss()
                onConfirm()
            }
        })
        card.addView(row)
        dialog.setContentView(card)
        dialog.show()
        dialog.window?.setLayout(
            minOf((ctx.resources.displayMetrics.widthPixels * 0.88).toInt(), dp(420)),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        AppFontManager.applyToDialog(dialog)
    }

    /**
     * صفحة Continue Watching الكاملة بتصميم Netflix / HBO Obsidian الفخم
     */
    fun showContinueWatchingFullPage(
        ctx: Context,
        onChanged: () -> Unit = {}
    ) {
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val dialog = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        var filterMode = "ALL" // ALL, MOVIES, SERIES
        var sortMode = "RECENT" // RECENT, PROGRESS
        var isSelectionMode = false
        val selectedIds = mutableSetOf<String>()
        val allHistory = SessionManager.getWatchHistoryList(ctx).toMutableList()
        var lastRemovedEntry: WatchHistoryEntry? = null

        val outerFrame = FrameLayout(ctx).apply {
            background = obsidianCanvasBg()
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(16), dp(14), 0)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // Top Bar
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(6), dp(2), dp(12))
        }
        val btnBack = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(9), dp(9), dp(9), dp(9))
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            setOnClickListener { dialog.dismiss() }
        }
        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvTitle = TextView(ctx).apply {
            text = ctx.getString(R.string.home_continue_watching)
            setTextColor(Color.WHITE)
            textSize = 21f
            typeface = fontBold
        }
        val tvSubtitle = TextView(ctx).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            typeface = fontReg
        }
        titleCol.addView(tvTitle)
        titleCol.addView(tvSubtitle)

        val btnSelectMode = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_edit_select)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(9), dp(9), dp(9), dp(9))
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(8) }
        }
        val btnTrash = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_trash_bin)
            setColorFilter(Color.parseColor("#FF6B73"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#22E50914"))
                setStroke(dp(1), Color.parseColor("#55E50914"))
            }
            setPadding(dp(9), dp(9), dp(9), dp(9))
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        }
        topBar.addView(btnBack)
        topBar.addView(titleCol)
        topBar.addView(btnSelectMode)
        topBar.addView(btnTrash)
        root.addView(topBar)

        // Filter & Sort Pill Strip
        val filterRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(14))
        }
        fun makeFilterChip(label: String): TextView = TextView(ctx).apply {
            text = label
            textSize = 12.2f
            typeface = fontBold
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(7), dp(14), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
        }
        val chipAll = makeFilterChip(tr(ctx, "الكل", "Tout", "All"))
        val chipMovies = makeFilterChip(tr(ctx, "أفلام", "Films", "Movies"))
        val chipSeries = makeFilterChip(tr(ctx, "مسلسلات", "Séries", "Series"))
        val btnSort = TextView(ctx).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            typeface = fontBold
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#14FFFFFF"))
                setStroke(dp(1), Color.parseColor("#26FFFFFF"))
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
        }
        filterRow.addView(chipAll)
        filterRow.addView(chipMovies)
        filterRow.addView(chipSeries)
        filterRow.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        filterRow.addView(btnSort)
        root.addView(filterRow)

        val emptyBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(24), dp(64), dp(24), dp(24))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        emptyBox.addView(TextView(ctx).apply {
            text = tr(ctx, "لا يوجد محتوى قيد المشاهدة حالياً", "Aucun contenu en cours", "Nothing in Continue Watching")
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = fontBold
            gravity = Gravity.CENTER
        })
        emptyBox.addView(TextView(ctx).apply {
            text = tr(ctx, "ابدأ مشاهدة أي فيلم أو مسلسل وسيظهر هنا مع مؤشر التقدم تلقائياً", "Commencez un film ou une série pour reprendre ici", "Start watching any movie or series and pick up right where you left off")
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            typeface = fontReg
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })

        val rvGrid = RecyclerView(ctx).apply {
            layoutManager = GridLayoutManager(ctx, DeviceDisplayUtils.matchGridSpanCount(ctx))
            clipToPadding = false
            setPadding(0, 0, 0, dp(76))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(emptyBox)
        root.addView(rvGrid)
        outerFrame.addView(root)

        // Floating Obsidian Undo Bar
        val undoBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F5141720"))
                setStroke(dp(1), Color.parseColor("#66E50914"))
            }
            elevation = dp(10).toFloat()
            setPadding(dp(16), dp(12), dp(14), dp(12))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                setMargins(dp(18), 0, dp(18), dp(22))
            }
        }
        val tvUndoMsg = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = fontReg
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnUndo = TextView(ctx).apply {
            text = tr(ctx, "تراجع", "ANNULER", "UNDO")
            setTextColor(Color.parseColor("#FF4B55"))
            textSize = 13f
            typeface = fontBold
            setPadding(dp(12), dp(6), dp(8), dp(6))
        }
        undoBar.addView(tvUndoMsg)
        undoBar.addView(btnUndo)
        outerFrame.addView(undoBar)

        val hideUndoRunnable = Runnable {
            undoBar.animate().alpha(0f).setDuration(200L).withEndAction {
                undoBar.visibility = View.GONE
                lastRemovedEntry = null
            }.start()
        }

        fun updateFilterChips() {
            listOf(chipAll to "ALL", chipMovies to "MOVIES", chipSeries to "SERIES").forEach { (chip, code) ->
                val active = filterMode == code
                chip.background = chipBg(d, active)
                chip.setTextColor(if (active) Color.WHITE else Color.parseColor("#CBD5E1"))
            }
            btnSort.text = if (sortMode == "RECENT") {
                tr(ctx, "الأحدث ↕", "Récents ↕", "Recent ↕")
            } else {
                tr(ctx, "الأقرب للانتهاء ↕", "Progression ↕", "Progress ↕")
            }
        }

        fun filteredItems(): List<WatchHistoryEntry> {
            val base = when (filterMode) {
                "MOVIES" -> allHistory.filter { !it.isSeries }
                "SERIES" -> allHistory.filter { it.isSeries }
                else -> allHistory
            }
            return if (sortMode == "PROGRESS") {
                base.sortedByDescending { if (it.durationMs > 0) it.positionMs.toFloat() / it.durationMs else 0f }
            } else {
                base.sortedByDescending { it.updatedAt }
            }
        }

        fun refreshUi() {
            updateFilterChips()
            val shown = filteredItems()
            tvTitle.text = if (isSelectionMode) {
                if (selectedIds.isEmpty()) tr(ctx, "تحديد العناصر", "Sélectionner", "Select Items")
                else tr(ctx, "تم تحديد (${selectedIds.size})", "Sélectionnés (${selectedIds.size})", "Selected (${selectedIds.size})")
            } else {
                ctx.getString(R.string.home_continue_watching)
            }
            tvSubtitle.text = tr(
                ctx,
                "${shown.size} عمل • اضغط للاستكمال فوراً",
                "${shown.size} titre(s) • Appuyez pour reprendre",
                "${shown.size} title${if (shown.size == 1) "" else "s"} • Tap to resume"
            )
            if (shown.isEmpty()) {
                emptyBox.visibility = View.VISIBLE
                rvGrid.visibility = View.GONE
            } else {
                emptyBox.visibility = View.GONE
                rvGrid.visibility = View.VISIBLE
                rvGrid.adapter = RecentLandscapeAdapter(
                    items = shown,
                    isGridMode = true,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    onClick = { entry ->
                        if (isSelectionMode) {
                            if (!selectedIds.add(entry.id)) selectedIds.remove(entry.id)
                            refreshUi()
                        } else {
                            dialog.dismiss()
                            openHistoryEntry(ctx, entry)
                        }
                    },
                    onRemoveRequest = { entry ->
                        lastRemovedEntry = entry
                        SessionManager.deleteWatchHistoryItems(ctx, setOf(entry.id))
                        allHistory.removeAll { it.id == entry.id }
                        selectedIds.remove(entry.id)
                        onChanged()
                        refreshUi()
                        undoBar.removeCallbacks(hideUndoRunnable)
                        tvUndoMsg.text = tr(ctx, "تمت إزالة «${entry.title}»", "« ${entry.title} » retiré", "Removed \"${entry.title}\"")
                        undoBar.alpha = 0f
                        undoBar.visibility = View.VISIBLE
                        undoBar.animate().alpha(1f).setDuration(180L).start()
                        undoBar.postDelayed(hideUndoRunnable, 4200L)
                    }
                )
            }
        }

        btnUndo.setOnClickListener {
            val restore = lastRemovedEntry ?: return@setOnClickListener
            undoBar.removeCallbacks(hideUndoRunnable)
            undoBar.visibility = View.GONE
            val vod = VodItem(
                id = restore.id,
                title = restore.title,
                category = if (restore.isSeries) "Series" else "Movie",
                rating = restore.rating,
                year = restore.year,
                posterUrl = restore.posterUrl,
                backdropUrl = restore.backdropUrl,
                streamUrls = emptyList(),
                isSeries = restore.isSeries
            )
            SessionManager.saveWatchProgress(ctx, vod, restore.positionMs, restore.durationMs)
            allHistory.add(0, restore)
            lastRemovedEntry = null
            onChanged()
            refreshUi()
        }

        chipAll.setOnClickListener { filterMode = "ALL"; refreshUi() }
        chipMovies.setOnClickListener { filterMode = "MOVIES"; refreshUi() }
        chipSeries.setOnClickListener { filterMode = "SERIES"; refreshUi() }
        btnSort.setOnClickListener {
            sortMode = if (sortMode == "RECENT") "PROGRESS" else "RECENT"
            refreshUi()
        }

        btnSelectMode.setOnClickListener {
            isSelectionMode = !isSelectionMode
            selectedIds.clear()
            btnSelectMode.setColorFilter(if (isSelectionMode) Color.parseColor("#FF3B47") else Color.WHITE)
            refreshUi()
        }

        btnTrash.setOnClickListener {
            if (allHistory.isEmpty()) return@setOnClickListener
            if (isSelectionMode && selectedIds.isNotEmpty()) {
                val count = selectedIds.size
                showObsidianConfirmPopup(
                    ctx,
                    tr(ctx, "إزالة $count عناصر؟", "Retirer $count éléments ?", "Remove $count Selected?"),
                    tr(ctx, "هل تريد حذف العناصر المحددة من متابعة المشاهدة؟", "Retirer les éléments sélectionnés ?", "Remove selected titles from Continue Watching?"),
                    tr(ctx, "حذف ($count)", "Retirer ($count)", "Remove ($count)")
                ) {
                    SessionManager.deleteWatchHistoryItems(ctx, selectedIds.toSet())
                    allHistory.removeAll { selectedIds.contains(it.id) }
                    selectedIds.clear()
                    isSelectionMode = false
                    btnSelectMode.setColorFilter(Color.WHITE)
                    onChanged()
                    refreshUi()
                }
            } else {
                showObsidianConfirmPopup(
                    ctx,
                    tr(ctx, "مسح متابعة المشاهدة؟", "Effacer tout l'historique ?", "Clear Continue Watching?"),
                    tr(ctx, "سيتم مسح جميع الأفلام والمسلسلات من قائمة متابعة المشاهدة.", "Tous les films et séries seront retirés de la liste.", "All movies and series will be cleared from Continue Watching."),
                    tr(ctx, "مسح الكل", "Tout effacer", "Clear All")
                ) {
                    SessionManager.clearAllWatchHistory(ctx)
                    allHistory.clear()
                    onChanged()
                    refreshUi()
                }
            }
        }

        refreshUi()
        dialog.setContentView(outerFrame)
        dialog.window?.apply {
            WindowCompat.setDecorFitsSystemWindows(this, false)
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.parseColor("#05060A")
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        dialog.show()
        AppFontManager.applyToDialog(dialog)
    }

    /**
     * صفحة My List الكاملة (للأفلام والمسلسلات فقط) بتصميم Netflix / HBO Obsidian الفخم
     */
    fun showMyListFullPage(
        ctx: Context,
        onChanged: () -> Unit = {}
    ) {
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val dialog = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        var filterMode = "ALL" // ALL, MOVIES, SERIES
        var sortMode = "RECENT" // RECENT, RATING, TITLE
        var editRemoveMode = false
        val allList = SessionManager.getFavoriteVodList(ctx).toMutableList()
        var lastRemovedVod: VodItem? = null

        val outerFrame = FrameLayout(ctx).apply {
            background = obsidianCanvasBg()
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(16), dp(14), 0)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // Top Bar
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(6), dp(2), dp(12))
        }
        val btnBack = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            setPadding(dp(9), dp(9), dp(9), dp(9))
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
            setOnClickListener { dialog.dismiss() }
        }
        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvTitle = TextView(ctx).apply {
            text = ctx.getString(R.string.home_my_favorites)
            setTextColor(Color.WHITE)
            textSize = 21f
            typeface = fontBold
        }
        val tvSubtitle = TextView(ctx).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            typeface = fontReg
        }
        titleCol.addView(tvTitle)
        titleCol.addView(tvSubtitle)

        val btnManage = TextView(ctx).apply {
            text = tr(ctx, "تعديل", "Modifier", "Edit")
            setTextColor(Color.WHITE)
            textSize = 12.5f
            typeface = fontBold
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            setPadding(dp(14), dp(7), dp(14), dp(7))
        }
        topBar.addView(btnBack)
        topBar.addView(titleCol)
        topBar.addView(btnManage)
        root.addView(topBar)

        // Filter + Sort Row
        val filterRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(14))
        }
        fun makeChip(label: String): TextView = TextView(ctx).apply {
            text = label
            textSize = 12.2f
            typeface = fontBold
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(7), dp(14), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
        }
        val chipAll = makeChip(tr(ctx, "الكل", "Tout", "All"))
        val chipMovies = makeChip(tr(ctx, "أفلام", "Films", "Movies"))
        val chipSeries = makeChip(tr(ctx, "مسلسلات", "Séries", "Series"))
        val btnSort = TextView(ctx).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 11.5f
            typeface = fontBold
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#14FFFFFF"))
                setStroke(dp(1), Color.parseColor("#26FFFFFF"))
            }
            setPadding(dp(12), dp(7), dp(12), dp(7))
        }
        filterRow.addView(chipAll)
        filterRow.addView(chipMovies)
        filterRow.addView(chipSeries)
        filterRow.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        filterRow.addView(btnSort)
        root.addView(filterRow)

        val emptyBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(24), dp(64), dp(24), dp(24))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        emptyBox.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_mylist_add)
            setColorFilter(Color.parseColor("#FF3B47"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24E50914"))
                setStroke(dp(1), Color.parseColor("#55E50914"))
            }
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { bottomMargin = dp(16) }
        })
        emptyBox.addView(TextView(ctx).apply {
            text = tr(ctx, "قائمتك فارغة", "Votre liste est vide", "Your My List is Empty")
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = fontBold
            gravity = Gravity.CENTER
        })
        emptyBox.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.fav_empty_list)
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            typeface = fontReg
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })

        val rvGrid = RecyclerView(ctx).apply {
            layoutManager = GridLayoutManager(ctx, DeviceDisplayUtils.vodGridSpanCount(ctx))
            clipToPadding = false
            setPadding(0, 0, 0, dp(76))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(emptyBox)
        root.addView(rvGrid)
        outerFrame.addView(root)

        // Floating Obsidian Undo Bar
        val undoBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F5141720"))
                setStroke(dp(1), Color.parseColor("#66E50914"))
            }
            elevation = dp(10).toFloat()
            setPadding(dp(16), dp(12), dp(14), dp(12))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                setMargins(dp(18), 0, dp(18), dp(22))
            }
        }
        val tvUndoMsg = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = fontReg
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnUndo = TextView(ctx).apply {
            text = tr(ctx, "تراجع", "ANNULER", "UNDO")
            setTextColor(Color.parseColor("#FF4B55"))
            textSize = 13f
            typeface = fontBold
            setPadding(dp(12), dp(6), dp(8), dp(6))
        }
        undoBar.addView(tvUndoMsg)
        undoBar.addView(btnUndo)
        outerFrame.addView(undoBar)

        val hideUndoRunnable = Runnable {
            undoBar.animate().alpha(0f).setDuration(200L).withEndAction {
                undoBar.visibility = View.GONE
                lastRemovedVod = null
            }.start()
        }

        fun filteredList(): List<VodItem> {
            val base = when (filterMode) {
                "MOVIES" -> allList.filter { !it.isSeries }
                "SERIES" -> allList.filter { it.isSeries }
                else -> allList
            }
            return when (sortMode) {
                "RATING" -> base.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
                "TITLE" -> base.sortedBy { it.title.lowercase() }
                else -> base
            }
        }

        fun refreshUi() {
            listOf(chipAll to "ALL", chipMovies to "MOVIES", chipSeries to "SERIES").forEach { (chip, code) ->
                val active = filterMode == code
                chip.background = chipBg(d, active)
                chip.setTextColor(if (active) Color.WHITE else Color.parseColor("#CBD5E1"))
            }
            btnSort.text = when (sortMode) {
                "RATING" -> tr(ctx, "التقييم ★", "Note ★", "Rating ★")
                "TITLE" -> tr(ctx, "أبجدي A-Z", "Titre A-Z", "Title A-Z")
                else -> tr(ctx, "المضافة حديثاً", "Récents", "Recent")
            }
            btnManage.text = if (editRemoveMode) tr(ctx, "تم", "Terminé", "Done") else tr(ctx, "تعديل", "Modifier", "Edit")
            btnManage.background = chipBg(d, editRemoveMode)

            val shown = filteredList()
            tvSubtitle.text = tr(
                ctx,
                "${shown.size} فيلم ومسلسل في قائمتك",
                "${shown.size} film(s) et série(s) enregistrés",
                "${shown.size} saved movie${if (shown.size == 1) "" else "s"} & series"
            )

            if (shown.isEmpty()) {
                emptyBox.visibility = View.VISIBLE
                rvGrid.visibility = View.GONE
            } else {
                emptyBox.visibility = View.GONE
                rvGrid.visibility = View.VISIBLE
                rvGrid.adapter = MyListObsidianAdapter(
                    items = shown,
                    editMode = editRemoveMode,
                    onOpen = { vod ->
                        dialog.dismiss()
                        openVod(ctx, vod)
                    },
                    onRemove = { vod ->
                        lastRemovedVod = vod
                        OttRepository.toggleFavoriteVod(vod, ctx)
                        allList.removeAll { it.id == vod.id }
                        onChanged()
                        refreshUi()
                        undoBar.removeCallbacks(hideUndoRunnable)
                        tvUndoMsg.text = tr(ctx, "تمت إزالة «${vod.title}»", "« ${vod.title} » retiré", "Removed \"${vod.title}\"")
                        undoBar.alpha = 0f
                        undoBar.visibility = View.VISIBLE
                        undoBar.animate().alpha(1f).setDuration(180L).start()
                        undoBar.postDelayed(hideUndoRunnable, 4200L)
                    }
                )
            }
        }

        btnUndo.setOnClickListener {
            val restore = lastRemovedVod ?: return@setOnClickListener
            undoBar.removeCallbacks(hideUndoRunnable)
            undoBar.visibility = View.GONE
            if (!OttRepository.isVodInMyList(restore.id)) {
                OttRepository.toggleFavoriteVod(restore, ctx)
            }
            allList.add(0, restore)
            lastRemovedVod = null
            onChanged()
            refreshUi()
        }

        chipAll.setOnClickListener { filterMode = "ALL"; refreshUi() }
        chipMovies.setOnClickListener { filterMode = "MOVIES"; refreshUi() }
        chipSeries.setOnClickListener { filterMode = "SERIES"; refreshUi() }
        btnSort.setOnClickListener {
            sortMode = when (sortMode) {
                "RECENT" -> "RATING"
                "RATING" -> "TITLE"
                else -> "RECENT"
            }
            refreshUi()
        }
        btnManage.setOnClickListener {
            editRemoveMode = !editRemoveMode
            refreshUi()
        }

        refreshUi()
        dialog.setContentView(outerFrame)
        dialog.window?.apply {
            WindowCompat.setDecorFitsSystemWindows(this, false)
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.parseColor("#05060A")
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        dialog.show()
        AppFontManager.applyToDialog(dialog)
    }

    private class MyListObsidianAdapter(
        private val items: List<VodItem>,
        private val editMode: Boolean,
        private val onOpen: (VodItem) -> Unit,
        private val onRemove: (VodItem) -> Unit
    ) : RecyclerView.Adapter<MyListObsidianAdapter.VH>() {

        class VH(
            val root: LinearLayout,
            val ivPoster: ImageView,
            val tvRating: TextView,
            val tvType: TextView,
            val btnRemove: TextView,
            val tvTitle: TextView,
            val tvYear: TextView
        ) : RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val d = ctx.resources.displayMetrics.density
            fun dp(v: Int) = (v * d).toInt()
            val fontBold = AppFontManager.getBold(ctx)
            val fontReg = AppFontManager.getRegular(ctx)

            val root = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(dp(5), dp(5), dp(5), dp(12))
                }
            }

            val card = CardView(ctx).apply {
                radius = dp(15).toFloat()
                cardElevation = dp(5).toFloat()
                setCardBackgroundColor(Color.parseColor("#11141E"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(178))
            }
            val posterFrame = FrameLayout(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val ivPoster = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val bottomFade = View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#CC06070B"))
                )
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56), Gravity.BOTTOM)
            }
            val borderOverlay = View(ctx).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(15).toFloat()
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val tvType = TextView(ctx).apply {
                setTextColor(Color.WHITE)
                textSize = 9.5f
                typeface = fontBold
                background = GradientDrawable().apply {
                    cornerRadius = dp(999).toFloat()
                    setColor(Color.parseColor("#B30A0C12"))
                    setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                }
                setPadding(dp(7), dp(3), dp(7), dp(3))
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                    setMargins(dp(7), dp(7), dp(7), 0)
                }
            }
            val tvRating = TextView(ctx).apply {
                setTextColor(Color.parseColor("#FDE68A"))
                textSize = 10f
                typeface = fontBold
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(Color.parseColor("#BF090B10"))
                }
                setPadding(dp(6), dp(2), dp(6), dp(2))
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply {
                    setMargins(dp(7), 0, dp(7), dp(7))
                }
            }
            val btnRemove = TextView(ctx).apply {
                text = "✕"
                setTextColor(Color.WHITE)
                textSize = 11f
                typeface = fontBold
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#DDE50914"))
                    setStroke(dp(1), Color.parseColor("#88FFFFFF"))
                }
                layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.END).apply {
                    setMargins(dp(7), dp(7), dp(7), 0)
                }
            }
            posterFrame.addView(ivPoster)
            posterFrame.addView(bottomFade)
            posterFrame.addView(borderOverlay)
            posterFrame.addView(tvType)
            posterFrame.addView(tvRating)
            posterFrame.addView(btnRemove)
            card.addView(posterFrame)
            root.addView(card)

            val tvTitle = TextView(ctx).apply {
                setTextColor(Color.WHITE)
                textSize = 12.5f
                typeface = fontBold
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(2), dp(7), dp(2), 0)
            }
            val tvYear = TextView(ctx).apply {
                setTextColor(Color.parseColor("#8B96A9"))
                textSize = 10.8f
                typeface = fontReg
                maxLines = 1
                setPadding(dp(2), dp(1), dp(2), 0)
            }
            root.addView(tvTitle)
            root.addView(tvYear)
            return VH(root, ivPoster, tvRating, tvType, btnRemove, tvTitle, tvYear)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val vod = items[position]
            val ctx = holder.root.context
            holder.tvTitle.text = vod.title
            holder.tvYear.text = vod.year.take(4).ifBlank { if (vod.isSeries) "TV" else "Movie" }
            holder.tvType.text = if (vod.isSeries) tr(ctx, "مسلسل", "SÉRIE", "SERIES") else tr(ctx, "فيلم", "FILM", "MOVIE")
            holder.tvRating.text = "★ ${vod.rating.ifBlank { "8.0" }}"
            holder.btnRemove.visibility = if (editMode) View.VISIBLE else View.GONE
            if (vod.posterUrl.isNotBlank()) {
                Glide.with(ctx)
                    .load(vod.posterUrl)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .centerCrop()
                    .into(holder.ivPoster)
            }
            AnimUtils.attachPressBounce(holder.root)
            holder.btnRemove.setOnClickListener { onRemove(vod) }
            holder.root.setOnClickListener {
                if (editMode) onRemove(vod) else onOpen(vod)
            }
            holder.root.setOnLongClickListener {
                onRemove(vod)
                true
            }
        }
    }
}
