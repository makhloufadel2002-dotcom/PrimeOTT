package com.primeott.app.presentation.sections

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.primeott.app.FlixVisionStandardBgDrawable
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.domain.model.VodItem
import com.primeott.app.domain.model.WatchHistoryEntry
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.common.ReyzoPremiumPopups
import com.primeott.app.presentation.detail.VectorIcons

/**
 * Flagship Netflix / HBO-grade full-screen Continue Watching & My List experiences (v4.0.1).
 * Shared cleanly by HomeFragment and ProfileSettingsActivity so every entry point uses the same
 * obsidian luxury design, filter pills, sorting, progress indicators, and one-tap Undo bar.
 */
object ContinueWatchingAndMyListPages {

    private const val FILTER_ALL = 0
    private const val FILTER_MOVIES = 1
    private const val FILTER_SERIES = 2

    private const val SORT_RECENT = 0
    private const val SORT_RATING = 1
    private const val SORT_AZ = 2

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(ctx)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    private fun dpF(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    private fun roundedBg(
        ctx: Context,
        fillColor: Int,
        radiusDp: Float,
        strokeColor: Int? = null,
        strokeDp: Float = 1f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dpF(ctx, radiusDp)
        setColor(fillColor)
        if (strokeColor != null) {
            setStroke(dp(ctx, strokeDp.toInt().coerceAtLeast(1)), strokeColor)
        }
    }

    private fun configureFullscreenDialog(dialog: Dialog, contentRoot: View) {
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#07080C")))
            clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                attributes = attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowCompat.setDecorFitsSystemWindows(this, false)
        }
        val baseTop = contentRoot.paddingTop
        val baseBottom = contentRoot.paddingBottom
        val baseStart = contentRoot.paddingStart
        val baseEnd = contentRoot.paddingEnd
        ViewCompat.setOnApplyWindowInsetsListener(contentRoot) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPaddingRelative(baseStart, baseTop + bars.top, baseEnd, baseBottom + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(contentRoot)
    }

    private fun showConfirmModal(
        ctx: Context,
        title: String,
        message: String,
        confirmLabel: String,
        onConfirm: () -> Unit
    ) {
        val d = ctx.resources.displayMetrics.density
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            background = ReyzoPremiumPopups.makeObsidianCardBg(d, 22f, "#33FFFFFF")
            setPadding(dp(ctx, 22), dp(ctx, 16), dp(ctx, 22), dp(ctx, 20))
        }
        card.addView(View(ctx).apply {
            background = ReyzoPremiumPopups.makeAccentBar(d, Color.parseColor("#E50914"))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 48), dp(ctx, 3)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(ctx, 14)
            }
        })
        card.addView(TextView(ctx).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 17.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(ctx, 8))
        })
        card.addView(TextView(ctx).apply {
            text = message
            setTextColor(Color.parseColor("#B4B8C5"))
            textSize = 13.5f
            typeface = fontReg
            gravity = Gravity.CENTER
            setLineSpacing(dpF(ctx, 2.5f), 1f)
            setPadding(0, 0, 0, dp(ctx, 18))
        })

        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val btnCancel = TextView(ctx).apply {
            text = ctx.getString(R.string.common_cancel)
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = ReyzoPremiumPopups.makeSecondaryBtnBg(d, 13f)
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 44), 1f).apply { marginEnd = dp(ctx, 10) }
            setOnClickListener { dialog.dismiss() }
        }
        val btnConfirm = TextView(ctx).apply {
            text = confirmLabel
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = ReyzoPremiumPopups.makePrimaryBtnBg(d, Color.parseColor("#E50914"), 13f)
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 44), 1f)
            setOnClickListener {
                dialog.dismiss()
                onConfirm()
            }
        }
        AnimUtils.attachPressBounce(btnCancel)
        AnimUtils.attachPressBounce(btnConfirm)
        DeviceDisplayUtils.attachTvFocusEffect(btnCancel, 1.04f, 13f, true)
        DeviceDisplayUtils.attachTvFocusEffect(btnConfirm, 1.04f, 13f, true)
        btnRow.addView(btnCancel)
        btnRow.addView(btnConfirm)
        card.addView(btnRow)

        dialog.setContentView(card)
        AppFontManager.applyToDialog(dialog, dialog.context)
        dialog.show()
        val widthPx = minOf((ctx.resources.displayMetrics.widthPixels * 0.88).toInt(), dp(ctx, 400))
        dialog.window?.setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        ReyzoPremiumPopups.animatePopupEntrance(card)
    }

    private fun formatRemainingText(ctx: Context, entry: WatchHistoryEntry): String {
        val posMs = entry.positionMs.coerceAtLeast(0L)
        val durMs = entry.durationMs.coerceAtLeast(0L)
        if (durMs <= posMs || durMs <= 0L) {
            return tr(ctx, "استئناف المشاهدة", "Reprendre", "Resume watching")
        }
        val remMins = ((durMs - posMs) / 60_000L).coerceAtLeast(1L)
        return if (remMins >= 60L) {
            val h = remMins / 60L
            val m = remMins % 60L
            tr(ctx, "متبقي ${h}س ${m}د", "${h}h ${m}min restantes", "${h}h ${m}m left")
        } else {
            tr(ctx, "متبقي ${remMins} د", "${remMins} min restantes", "${remMins}m left")
        }
    }

    private fun computePercent(entry: WatchHistoryEntry): Int {
        val pos = entry.positionMs.coerceAtLeast(0L)
        val dur = entry.durationMs.coerceAtLeast(0L)
        if (pos <= 0L || dur <= 0L) return 8
        return ((pos.toFloat() / dur.toFloat()) * 100f).toInt().coerceIn(2, 99)
    }

    /**
     * Full-screen Netflix / HBO-caliber Continue Watching Page.
     */
    fun showContinueWatchingFullPage(
        ctx: Context,
        onOpenEntry: (WatchHistoryEntry) -> Unit,
        onDataChanged: () -> Unit = {}
    ) {
        val d = ctx.resources.displayMetrics.density
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val allItems = SessionManager.getWatchHistoryList(ctx).toMutableList()
        var activeFilter = FILTER_ALL
        var isSelectionMode = false
        val selectedIds = LinkedHashSet<String>()
        var lastRemovedEntry: WatchHistoryEntry? = null
        var undoHideRunnable: Runnable? = null

        val dialog = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val overlayRoot = FrameLayout(ctx).apply {
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            background = FlixVisionStandardBgDrawable()
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val pageCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), 0)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Luxury Top Header Bar
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 4), 0, dp(ctx, 12))
        }

        val btnBack = FrameLayout(ctx).apply {
            background = roundedBg(ctx, Color.parseColor("#1AFFFFFF"), 999f, Color.parseColor("#2AFFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)).apply { marginEnd = dp(ctx, 12) }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_back_chevron)
                setColorFilter(Color.WHITE)
                layoutParams = FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER)
            })
            setOnClickListener { dialog.dismiss() }
        }
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.06f, 20f, true)

        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvHeaderTitle = TextView(ctx).apply {
            text = tr(ctx, "متابعة المشاهدة", "Reprendre la lecture", "Continue Watching")
            setTextColor(Color.WHITE)
            textSize = 21f
            typeface = fontBold
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val tvHeaderSub = TextView(ctx).apply {
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 12f
            typeface = fontReg
            setPadding(0, dp(ctx, 2), 0, 0)
        }
        titleCol.addView(tvHeaderTitle)
        titleCol.addView(tvHeaderSub)

        val btnSelectMode = FrameLayout(ctx).apply {
            background = roundedBg(ctx, Color.parseColor("#18FFFFFF"), 12f, Color.parseColor("#28FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)).apply { marginEnd = dp(ctx, 8) }
        }
        val ivSelectIcon = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_edit_select)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(ctx, 19), dp(ctx, 19), Gravity.CENTER)
        }
        btnSelectMode.addView(ivSelectIcon)
        AnimUtils.attachPressBounce(btnSelectMode)
        DeviceDisplayUtils.attachTvFocusEffect(btnSelectMode, 1.06f, 12f, true)

        val btnTrashAction = FrameLayout(ctx).apply {
            background = roundedBg(ctx, Color.parseColor("#24E50914"), 12f, Color.parseColor("#55E50914"))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40))
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_trash_bin)
                setColorFilter(Color.parseColor("#FF5C66"))
                layoutParams = FrameLayout.LayoutParams(dp(ctx, 18), dp(ctx, 18), Gravity.CENTER)
            })
        }
        AnimUtils.attachPressBounce(btnTrashAction)
        DeviceDisplayUtils.attachTvFocusEffect(btnTrashAction, 1.06f, 12f, true)

        topBar.addView(btnBack)
        topBar.addView(titleCol)
        topBar.addView(btnSelectMode)
        topBar.addView(btnTrashAction)
        pageCol.addView(topBar)

        // 2. Filter Chips Row (All / Movies / Series)
        val filterRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(ctx, 14))
        }
        val chipAll = TextView(ctx)
        val chipMovies = TextView(ctx)
        val chipSeries = TextView(ctx)
        listOf(chipAll, chipMovies, chipSeries).forEachIndexed { idx, chip ->
            chip.textSize = 12.5f
            chip.typeface = fontBold
            chip.setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
            chip.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { if (idx < 2) marginEnd = dp(ctx, 8) }
            AnimUtils.attachPressBounce(chip)
            DeviceDisplayUtils.attachTvFocusEffect(chip, 1.05f, 20f, true)
            filterRow.addView(chip)
        }
        pageCol.addView(filterRow)

        // 3. Content RecyclerView + Empty State
        val contentHost = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val rvList = RecyclerView(ctx).apply {
            layoutManager = if (DeviceDisplayUtils.isLargeScreen(ctx)) {
                GridLayoutManager(ctx, 2)
            } else {
                LinearLayoutManager(ctx, LinearLayoutManager.VERTICAL, false)
            }
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(0, dp(ctx, 2), 0, dp(ctx, 92))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val emptyStateBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(ctx, 24), dp(ctx, 40), dp(ctx, 24), dp(ctx, 40))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(FrameLayout(ctx).apply {
                background = roundedBg(ctx, Color.parseColor("#18FFFFFF"), 999f, Color.parseColor("#2AFFFFFF"))
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 64), dp(ctx, 64)).apply { bottomMargin = dp(ctx, 14) }
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_ui_play_filled)
                    setColorFilter(Color.parseColor("#E50914"))
                    layoutParams = FrameLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26), Gravity.CENTER)
                })
            })
            addView(TextView(ctx).apply {
                text = tr(ctx, "لا توجد عناصر لمتابعة المشاهدة", "Aucun titre en cours", "Nothing to continue watching")
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = fontBold
                gravity = Gravity.CENTER
            })
            addView(TextView(ctx).apply {
                text = tr(
                    ctx,
                    "الأفلام والمسلسلات التي تبدأ مشاهدتها ستظهر هنا تلقائياً لتكملها في أي وقت.",
                    "Les films et séries commencés apparaîtront ici pour reprendre là où vous vous êtes arrêté.",
                    "Movies and series you start watching will appear here so you can resume right where you left off."
                )
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 13f
                typeface = fontReg
                gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 6), 0, 0)
            })
        }

        contentHost.addView(rvList)
        contentHost.addView(emptyStateBox)
        pageCol.addView(contentHost)
        overlayRoot.addView(pageCol)

        // 4. Floating Obsidian Undo Bar
        val undoBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ReyzoPremiumPopups.makeObsidianCardBg(d, 16f, "#44FFFFFF")
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            elevation = dpF(ctx, 14f)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                marginStart = dp(ctx, 18)
                marginEnd = dp(ctx, 18)
                bottomMargin = dp(ctx, 22)
            }
        }
        val tvUndoMsg = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = fontReg
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(ctx, 10)
            }
        }
        val btnUndo = TextView(ctx).apply {
            text = tr(ctx, "تراجع", "Annuler", "UNDO")
            setTextColor(Color.parseColor("#FF4D57"))
            textSize = 13f
            typeface = fontBold
            setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            background = roundedBg(ctx, Color.parseColor("#24E50914"), 10f, Color.parseColor("#66E50914"))
        }
        undoBar.addView(tvUndoMsg)
        undoBar.addView(btnUndo)
        overlayRoot.addView(undoBar)

        // 5. Floating Selection Delete Bar
        val selectionDeleteBar = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 14.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = ReyzoPremiumPopups.makePrimaryBtnBg(d, Color.parseColor("#E50914"), 16f)
            elevation = dpF(ctx, 14f)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(ctx, 50),
                Gravity.BOTTOM
            ).apply {
                marginStart = dp(ctx, 18)
                marginEnd = dp(ctx, 18)
                bottomMargin = dp(ctx, 22)
            }
        }
        overlayRoot.addView(selectionDeleteBar)

        fun styleFilterChip(chip: TextView, label: String, selected: Boolean) {
            chip.text = label
            chip.setTextColor(if (selected) Color.WHITE else Color.parseColor("#B4B8C5"))
            chip.background = if (selected) {
                roundedBg(ctx, Color.parseColor("#E50914"), 999f, Color.parseColor("#55FFFFFF"))
            } else {
                roundedBg(ctx, Color.parseColor("#16FFFFFF"), 999f, Color.parseColor("#24FFFFFF"))
            }
        }

        fun showUndoToast(removed: WatchHistoryEntry, onRefresh: () -> Unit) {
            lastRemovedEntry = removed
            undoHideRunnable?.let { undoBar.removeCallbacks(it) }
            tvUndoMsg.text = tr(
                ctx,
                "تمت إزالة «${removed.title}»",
                "« ${removed.title} » retiré",
                "Removed \"${removed.title}\""
            )
            btnUndo.setOnClickListener {
                val restore = lastRemovedEntry ?: return@setOnClickListener
                lastRemovedEntry = null
                val restoreVod = VodItem(
                    id = restore.id,
                    title = restore.title,
                    category = if (restore.isSeries) "Series" else "Movie",
                    rating = restore.rating,
                    year = restore.year,
                    posterUrl = restore.posterUrl,
                    backdropUrl = restore.backdropUrl,
                    streamUrls = emptyList(),
                    isSeries = restore.isSeries,
                    savedPositionMs = restore.positionMs,
                    totalDurationMs = restore.durationMs
                )
                SessionManager.saveWatchProgress(ctx, restoreVod, restore.positionMs, restore.durationMs)
                allItems.clear()
                allItems.addAll(SessionManager.getWatchHistoryList(ctx))
                undoBar.visibility = View.GONE
                onDataChanged()
                onRefresh()
            }
            undoBar.alpha = 0f
            undoBar.translationY = dpF(ctx, 14f)
            undoBar.visibility = View.VISIBLE
            undoBar.animate().alpha(1f).translationY(0f).setDuration(200L).start()
            val hide = Runnable {
                undoBar.animate().alpha(0f).setDuration(180L).withEndAction {
                    undoBar.visibility = View.GONE
                }.start()
            }
            undoHideRunnable = hide
            undoBar.postDelayed(hide, 4200L)
        }

        fun refreshUi() {
            val movieCount = allItems.count { !it.isSeries }
            val seriesCount = allItems.count { it.isSeries }
            styleFilterChip(chipAll, "${tr(ctx, "الكل", "Tout", "All")} (${allItems.size})", activeFilter == FILTER_ALL)
            styleFilterChip(chipMovies, "${tr(ctx, "الأفلام", "Films", "Movies")} ($movieCount)", activeFilter == FILTER_MOVIES)
            styleFilterChip(chipSeries, "${tr(ctx, "المسلسلات", "Séries", "Series")} ($seriesCount)", activeFilter == FILTER_SERIES)

            val filtered = when (activeFilter) {
                FILTER_MOVIES -> allItems.filter { !it.isSeries }
                FILTER_SERIES -> allItems.filter { it.isSeries }
                else -> allItems.toList()
            }

            // Compute header subtitle (count + total remaining time)
            val totalRemMins = filtered.sumOf { e ->
                if (e.durationMs > e.positionMs) ((e.durationMs - e.positionMs) / 60_000L).coerceAtLeast(1L) else 0L
            }
            val remSummary = when {
                totalRemMins >= 60L -> tr(
                    ctx,
                    "متبقي ${totalRemMins / 60L}س ${totalRemMins % 60L}د",
                    "${totalRemMins / 60L}h ${totalRemMins % 60L}min restantes",
                    "${totalRemMins / 60L}h ${totalRemMins % 60L}m left"
                )
                totalRemMins > 0L -> tr(ctx, "متبقي ${totalRemMins} د", "${totalRemMins} min restantes", "${totalRemMins}m left")
                else -> ""
            }
            if (isSelectionMode) {
                tvHeaderTitle.text = if (selectedIds.isEmpty()) {
                    tr(ctx, "تحديد العناصر", "Sélectionner", "Select Titles")
                } else {
                    tr(ctx, "محدد (${selectedIds.size})", "Sélectionnés (${selectedIds.size})", "Selected (${selectedIds.size})")
                }
                tvHeaderSub.text = tr(ctx, "اضغط على العناصر لحذفها دفعة واحدة", "Touchez les titres à retirer", "Tap titles to remove together")
                btnSelectMode.background = roundedBg(ctx, Color.parseColor("#E50914"), 12f, Color.parseColor("#55FFFFFF"))
                selectionDeleteBar.visibility = if (selectedIds.isNotEmpty()) View.VISIBLE else View.GONE
                selectionDeleteBar.text = tr(
                    ctx,
                    "إزالة المحدد (${selectedIds.size})",
                    "Retirer la sélection (${selectedIds.size})",
                    "Remove Selected (${selectedIds.size})"
                )
            } else {
                tvHeaderTitle.text = tr(ctx, "متابعة المشاهدة", "Reprendre la lecture", "Continue Watching")
                tvHeaderSub.text = if (remSummary.isNotEmpty()) {
                    "${filtered.size} ${tr(ctx, "أعمال", "titres", "titles")}  •  $remSummary"
                } else {
                    "${filtered.size} ${tr(ctx, "أعمال", "titres", "titles")}"
                }
                btnSelectMode.background = roundedBg(ctx, Color.parseColor("#18FFFFFF"), 12f, Color.parseColor("#28FFFFFF"))
                selectionDeleteBar.visibility = View.GONE
            }

            if (filtered.isEmpty()) {
                rvList.visibility = View.GONE
                emptyStateBox.visibility = View.VISIBLE
            } else {
                rvList.visibility = View.VISIBLE
                emptyStateBox.visibility = View.GONE
                rvList.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                        val c = parent.context
                        val card = LinearLayout(c).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = roundedBg(c, Color.parseColor("#14151C"), 18f, Color.parseColor("#24FFFFFF"))
                            setPadding(dp(c, 10), dp(c, 10), dp(c, 12), dp(c, 10))
                            layoutParams = RecyclerView.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                bottomMargin = dp(c, 11)
                                if (DeviceDisplayUtils.isLargeScreen(c)) {
                                    marginStart = dp(c, 5)
                                    marginEnd = dp(c, 5)
                                }
                            }
                        }

                        // 16:9 Cinema Thumbnail Frame
                        val thumbFrame = FrameLayout(c).apply {
                            id = 1001
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(v: View, o: Outline) {
                                    o.setRoundRect(0, 0, v.width, v.height, dpF(c, 12f))
                                }
                            }
                            clipToOutline = true
                            background = roundedBg(c, Color.parseColor("#0B0C10"), 12f)
                            layoutParams = LinearLayout.LayoutParams(dp(c, 146), dp(c, 88)).apply {
                                marginEnd = dp(c, 12)
                            }
                        }
                        thumbFrame.addView(ImageView(c).apply {
                            id = 1002
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        })
                        thumbFrame.addView(View(c).apply {
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TOP_BOTTOM,
                                intArrayOf(Color.parseColor("#33000000"), Color.TRANSPARENT, Color.parseColor("#CC06070A"))
                            )
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        })
                        // Center translucent play circle on thumbnail
                        val playCircle = FrameLayout(c).apply {
                            id = 1003
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(Color.parseColor("#B80A0B0F"))
                                setStroke(dp(c, 1), Color.parseColor("#8CFFFFFF"))
                            }
                            layoutParams = FrameLayout.LayoutParams(dp(c, 34), dp(c, 34), Gravity.CENTER)
                            addView(ImageView(c).apply {
                                setImageResource(R.drawable.ic_ui_play_filled)
                                setColorFilter(Color.WHITE)
                                layoutParams = FrameLayout.LayoutParams(dp(c, 15), dp(c, 15), Gravity.CENTER).apply {
                                    marginStart = dp(c, 2)
                                }
                            })
                        }
                        thumbFrame.addView(playCircle)

                        // Percent badge top-start on thumbnail
                        thumbFrame.addView(TextView(c).apply {
                            id = 1004
                            setTextColor(Color.WHITE)
                            textSize = 9.5f
                            typeface = fontBold
                            background = roundedBg(c, Color.parseColor("#CC0A0B0F"), 999f, Color.parseColor("#44FFFFFF"))
                            setPadding(dp(c, 7), dp(c, 2), dp(c, 7), dp(c, 2))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.TOP or Gravity.START
                            ).apply {
                                topMargin = dp(c, 6)
                                marginStart = dp(c, 6)
                            }
                        })

                        // Bottom progress track integrated cleanly into thumbnail
                        val track = FrameLayout(c).apply {
                            id = 1005
                            setBackgroundColor(Color.parseColor("#4DFFFFFF"))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                dp(c, 4),
                                Gravity.BOTTOM
                            )
                        }
                        track.addView(View(c).apply {
                            id = 1006
                            background = GradientDrawable(
                                GradientDrawable.Orientation.LEFT_RIGHT,
                                intArrayOf(Color.parseColor("#E50914"), Color.parseColor("#FF525D"))
                            )
                            layoutParams = FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START)
                        })
                        thumbFrame.addView(track)
                        card.addView(thumbFrame)

                        // Info + Action Column
                        val infoCol = LinearLayout(c).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        infoCol.addView(TextView(c).apply {
                            id = 1007
                            setTextColor(Color.WHITE)
                            textSize = 14.5f
                            typeface = fontBold
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                        infoCol.addView(TextView(c).apply {
                            id = 1008
                            setTextColor(Color.parseColor("#A1A1AA"))
                            textSize = 11.5f
                            typeface = fontReg
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(0, dp(c, 3), 0, dp(c, 4))
                        })
                        infoCol.addView(TextView(c).apply {
                            id = 1009
                            setTextColor(Color.parseColor("#FF6B74"))
                            textSize = 11.5f
                            typeface = fontBold
                            maxLines = 1
                            setPadding(0, 0, 0, dp(c, 8))
                        })

                        val bottomActionRow = LinearLayout(c).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        val btnResumePill = LinearLayout(c).apply {
                            id = 1010
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER
                            background = roundedBg(c, Color.parseColor("#2BE50914"), 999f, Color.parseColor("#80E50914"))
                            setPadding(dp(c, 11), dp(c, 5), dp(c, 12), dp(c, 5))
                            addView(ImageView(c).apply {
                                setImageResource(R.drawable.ic_ui_play_filled)
                                setColorFilter(Color.WHITE)
                                layoutParams = LinearLayout.LayoutParams(dp(c, 11), dp(c, 11)).apply { marginEnd = dp(c, 5) }
                            })
                            addView(TextView(c).apply {
                                text = tr(c, "استئناف", "Reprendre", "Resume")
                                setTextColor(Color.WHITE)
                                textSize = 11.5f
                                typeface = fontBold
                            })
                        }
                        bottomActionRow.addView(btnResumePill)
                        bottomActionRow.addView(View(c).apply {
                            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                        })

                        val btnRemove = FrameLayout(c).apply {
                            id = 1011
                            background = roundedBg(c, Color.parseColor("#18FFFFFF"), 999f, Color.parseColor("#2AFFFFFF"))
                            layoutParams = LinearLayout.LayoutParams(dp(c, 30), dp(c, 30))
                            addView(ImageView(c).apply {
                                setImageResource(R.drawable.ic_ui_close_x)
                                setColorFilter(Color.parseColor("#D4D6DE"))
                                layoutParams = FrameLayout.LayoutParams(dp(c, 13), dp(c, 13), Gravity.CENTER)
                            })
                        }
                        bottomActionRow.addView(btnRemove)

                        val selIndicator = FrameLayout(c).apply {
                            id = 1012
                            visibility = View.GONE
                            layoutParams = LinearLayout.LayoutParams(dp(c, 26), dp(c, 26))
                        }
                        bottomActionRow.addView(selIndicator)

                        infoCol.addView(bottomActionRow)
                        card.addView(infoCol)

                        AnimUtils.attachPressBounce(card)
                        DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 18f, true)
                        return object : RecyclerView.ViewHolder(card) {}
                    }

                    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                        val entry = filtered[position]
                        val v = holder.itemView
                        val iv = v.findViewById<ImageView>(1002)
                        val playCircle = v.findViewById<View>(1003)
                        val tvPct = v.findViewById<TextView>(1004)
                        val fill = v.findViewById<View>(1006)
                        val tvTitle = v.findViewById<TextView>(1007)
                        val tvMeta = v.findViewById<TextView>(1008)
                        val tvRem = v.findViewById<TextView>(1009)
                        val btnResume = v.findViewById<View>(1010)
                        val btnRemove = v.findViewById<View>(1011)
                        val selInd = v.findViewById<FrameLayout>(1012)

                        val thumbUrl = entry.backdropUrl.ifBlank { entry.posterUrl }
                        val ph = PrimeSkeletonHelper.createCardPlaceholderDrawable(ctx, PrimeSkeletonHelper.MediaSkeletonType.MOVIE)
                        Glide.with(iv)
                            .load(thumbUrl)
                            .placeholder(ph)
                            .diskCacheStrategy(DiskCacheStrategy.ALL)
                            .transition(DrawableTransitionOptions.withCrossFade(180))
                            .centerCrop()
                            .into(iv)

                        val pct = computePercent(entry)
                        tvPct.text = "$pct%"
                        fill.layoutParams = (fill.layoutParams as FrameLayout.LayoutParams).apply {
                            width = ((dp(ctx, 146) * pct) / 100).coerceAtLeast(dp(ctx, 8))
                        }

                        tvTitle.text = entry.title
                        val typeLabel = if (entry.isSeries) tr(ctx, "مسلسل", "Série", "Series") else tr(ctx, "فيلم", "Film", "Movie")
                        val metaParts = buildList {
                            add(typeLabel)
                            if (entry.year.isNotBlank()) add(entry.year)
                            if (entry.rating.isNotBlank() && !entry.rating.equals("Soon", true)) add("★ ${entry.rating}")
                        }
                        tvMeta.text = metaParts.joinToString("  •  ")
                        tvRem.text = formatRemainingText(ctx, entry)

                        if (isSelectionMode) {
                            val isSel = selectedIds.contains(entry.id)
                            playCircle.visibility = View.GONE
                            btnResume.visibility = View.GONE
                            btnRemove.visibility = View.GONE
                            selInd.visibility = View.VISIBLE
                            selInd.removeAllViews()
                            if (isSel) {
                                selInd.background = GradientDrawable().apply {
                                    shape = GradientDrawable.OVAL
                                    setColor(Color.parseColor("#E50914"))
                                    setStroke(dp(ctx, 1), Color.WHITE)
                                }
                                selInd.addView(ImageView(ctx).apply {
                                    setImageDrawable(VectorIcons.createCheckMarkIcon(ctx, Color.WHITE))
                                    layoutParams = FrameLayout.LayoutParams(dp(ctx, 13), dp(ctx, 13), Gravity.CENTER)
                                })
                                v.background = roundedBg(ctx, Color.parseColor("#24E50914"), 18f, Color.parseColor("#99E50914"))
                            } else {
                                selInd.background = GradientDrawable().apply {
                                    shape = GradientDrawable.OVAL
                                    setColor(Color.parseColor("#22FFFFFF"))
                                    setStroke(dp(ctx, 1), Color.parseColor("#66FFFFFF"))
                                }
                                v.background = roundedBg(ctx, Color.parseColor("#14151C"), 18f, Color.parseColor("#24FFFFFF"))
                            }
                        } else {
                            playCircle.visibility = View.VISIBLE
                            btnResume.visibility = View.VISIBLE
                            btnRemove.visibility = View.VISIBLE
                            selInd.visibility = View.GONE
                            v.background = roundedBg(ctx, Color.parseColor("#14151C"), 18f, Color.parseColor("#24FFFFFF"))
                        }

                        val openAction = {
                            if (isSelectionMode) {
                                if (selectedIds.contains(entry.id)) selectedIds.remove(entry.id)
                                else selectedIds.add(entry.id)
                                refreshUi()
                            } else {
                                dialog.dismiss()
                                onOpenEntry(entry)
                            }
                        }
                        v.setOnClickListener { openAction() }
                        btnResume.setOnClickListener { openAction() }
                        btnRemove.setOnClickListener {
                            SessionManager.deleteWatchHistoryItems(ctx, setOf(entry.id))
                            allItems.removeAll { it.id == entry.id }
                            selectedIds.remove(entry.id)
                            onDataChanged()
                            refreshUi()
                            showUndoToast(entry) { refreshUi() }
                        }
                    }

                    override fun getItemCount(): Int = filtered.size
                }
            }
        }

        chipAll.setOnClickListener { activeFilter = FILTER_ALL; refreshUi() }
        chipMovies.setOnClickListener { activeFilter = FILTER_MOVIES; refreshUi() }
        chipSeries.setOnClickListener { activeFilter = FILTER_SERIES; refreshUi() }

        btnSelectMode.setOnClickListener {
            isSelectionMode = !isSelectionMode
            selectedIds.clear()
            refreshUi()
        }

        val performDeleteSelected = {
            val count = selectedIds.size
            if (count > 0) {
                showConfirmModal(
                    ctx = ctx,
                    title = tr(ctx, "إزالة $count عناصر؟", "Retirer $count titres ?", "Remove $count Selected?"),
                    message = tr(ctx, "هل تريد حذف الأعمال المحددة من متابعة المشاهدة؟", "Retirer les titres sélectionnés de votre historique ?", "Remove the selected titles from Continue Watching?"),
                    confirmLabel = tr(ctx, "إزالة ($count)", "Retirer ($count)", "Remove ($count)")
                ) {
                    SessionManager.deleteWatchHistoryItems(ctx, selectedIds.toSet())
                    allItems.removeAll { selectedIds.contains(it.id) }
                    selectedIds.clear()
                    isSelectionMode = false
                    onDataChanged()
                    refreshUi()
                }
            }
        }

        selectionDeleteBar.setOnClickListener { performDeleteSelected() }

        btnTrashAction.setOnClickListener {
            if (isSelectionMode && selectedIds.isNotEmpty()) {
                performDeleteSelected()
            } else if (allItems.isNotEmpty()) {
                showConfirmModal(
                    ctx = ctx,
                    title = tr(ctx, "مسح متابعة المشاهدة؟", "Effacer l'historique ?", "Clear Continue Watching?"),
                    message = tr(ctx, "سيتم مسح جميع الأفلام والمسلسلات من قائمة متابعة المشاهدة.", "Tous les films et séries seront retirés de la liste.", "All movies and series will be cleared from Continue Watching."),
                    confirmLabel = tr(ctx, "مسح الكل", "Tout effacer", "Clear All")
                ) {
                    SessionManager.clearAllWatchHistory(ctx)
                    allItems.clear()
                    selectedIds.clear()
                    isSelectionMode = false
                    onDataChanged()
                    refreshUi()
                }
            }
        }

        refreshUi()
        dialog.setContentView(overlayRoot)
        AppFontManager.applyToDialog(dialog, dialog.context)
        configureFullscreenDialog(dialog, pageCol)
        dialog.show()
    }

    /**
     * Full-screen Netflix / HBO-caliber My List Page (Movies & Series ONLY).
     */
    fun showMyListFullPage(
        ctx: Context,
        onOpenVod: (VodItem) -> Unit,
        onDataChanged: () -> Unit = {}
    ) {
        val d = ctx.resources.displayMetrics.density
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        OttRepository.initFavorites(ctx)
        val allFavs = SessionManager.getFavoriteVodList(ctx).toMutableList()
        var activeFilter = FILTER_ALL
        var activeSort = SORT_RECENT
        var lastRemovedVod: VodItem? = null
        var undoHideRunnable: Runnable? = null

        val dialog = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val overlayRoot = FrameLayout(ctx).apply {
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            background = FlixVisionStandardBgDrawable()
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val pageCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), 0)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Luxury Top Header
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 4), 0, dp(ctx, 12))
        }

        val btnBack = FrameLayout(ctx).apply {
            background = roundedBg(ctx, Color.parseColor("#1AFFFFFF"), 999f, Color.parseColor("#2AFFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)).apply { marginEnd = dp(ctx, 12) }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_back_chevron)
                setColorFilter(Color.WHITE)
                layoutParams = FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER)
            })
            setOnClickListener { dialog.dismiss() }
        }
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.06f, 20f, true)

        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.home_my_favorites)
            setTextColor(Color.WHITE)
            textSize = 21f
            typeface = fontBold
            maxLines = 1
        })
        val tvHeaderSub = TextView(ctx).apply {
            setTextColor(Color.parseColor("#9CA3AF"))
            textSize = 12f
            typeface = fontReg
            setPadding(0, dp(ctx, 2), 0, 0)
        }
        titleCol.addView(tvHeaderSub)

        val btnSortCycle = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold
            background = roundedBg(ctx, Color.parseColor("#18FFFFFF"), 999f, Color.parseColor("#2EFFFFFF"))
            setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8))
        }
        AnimUtils.attachPressBounce(btnSortCycle)
        DeviceDisplayUtils.attachTvFocusEffect(btnSortCycle, 1.05f, 20f, true)

        topBar.addView(btnBack)
        topBar.addView(titleCol)
        topBar.addView(btnSortCycle)
        pageCol.addView(topBar)

        // 2. Filter Chips Row (All / Movies / Series)
        val filterRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(ctx, 14))
        }
        val chipAll = TextView(ctx)
        val chipMovies = TextView(ctx)
        val chipSeries = TextView(ctx)
        listOf(chipAll, chipMovies, chipSeries).forEachIndexed { idx, chip ->
            chip.textSize = 12.5f
            chip.typeface = fontBold
            chip.setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
            chip.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { if (idx < 2) marginEnd = dp(ctx, 8) }
            AnimUtils.attachPressBounce(chip)
            DeviceDisplayUtils.attachTvFocusEffect(chip, 1.05f, 20f, true)
            filterRow.addView(chip)
        }
        pageCol.addView(filterRow)

        // 3. Responsive Poster Grid + Empty State
        val contentHost = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val spanCount = DeviceDisplayUtils.vodGridSpanCount(ctx).coerceAtLeast(3)
        val rvGrid = RecyclerView(ctx).apply {
            layoutManager = GridLayoutManager(ctx, spanCount)
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(0, dp(ctx, 2), 0, dp(ctx, 90))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val emptyStateBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(ctx, 24), dp(ctx, 40), dp(ctx, 24), dp(ctx, 40))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(FrameLayout(ctx).apply {
                background = roundedBg(ctx, Color.parseColor("#18FFFFFF"), 999f, Color.parseColor("#2AFFFFFF"))
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 64), dp(ctx, 64)).apply { bottomMargin = dp(ctx, 14) }
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_mylist_check)
                    setColorFilter(Color.parseColor("#E50914"))
                    layoutParams = FrameLayout.LayoutParams(dp(ctx, 28), dp(ctx, 28), Gravity.CENTER)
                })
            })
            addView(TextView(ctx).apply {
                text = ctx.getString(R.string.fav_empty_list)
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = fontBold
                gravity = Gravity.CENTER
            })
            addView(TextView(ctx).apply {
                text = tr(
                    ctx,
                    "أضف أفلامك ومسلسلاتك المفضلة إلى قائمتي لتجدها هنا بسرعة.",
                    "Ajoutez vos films et séries à Ma liste pour les retrouver ici rapidement.",
                    "Save movies and series to My List to access them anytime."
                )
                setTextColor(Color.parseColor("#9CA3AF"))
                textSize = 13f
                typeface = fontReg
                gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 6), 0, 0)
            })
        }

        contentHost.addView(rvGrid)
        contentHost.addView(emptyStateBox)
        pageCol.addView(contentHost)
        overlayRoot.addView(pageCol)

        // 4. Floating Obsidian Undo Bar for instant remove/undo UX
        val undoBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ReyzoPremiumPopups.makeObsidianCardBg(d, 16f, "#44FFFFFF")
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            elevation = dpF(ctx, 14f)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                marginStart = dp(ctx, 18)
                marginEnd = dp(ctx, 18)
                bottomMargin = dp(ctx, 22)
            }
        }
        val tvUndoMsg = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = fontReg
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(ctx, 10)
            }
        }
        val btnUndo = TextView(ctx).apply {
            text = tr(ctx, "تراجع", "Annuler", "UNDO")
            setTextColor(Color.parseColor("#FF4D57"))
            textSize = 13f
            typeface = fontBold
            setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
            background = roundedBg(ctx, Color.parseColor("#24E50914"), 10f, Color.parseColor("#66E50914"))
        }
        undoBar.addView(tvUndoMsg)
        undoBar.addView(btnUndo)
        overlayRoot.addView(undoBar)

        fun styleFilterChip(chip: TextView, label: String, selected: Boolean) {
            chip.text = label
            chip.setTextColor(if (selected) Color.WHITE else Color.parseColor("#B4B8C5"))
            chip.background = if (selected) {
                roundedBg(ctx, Color.parseColor("#E50914"), 999f, Color.parseColor("#55FFFFFF"))
            } else {
                roundedBg(ctx, Color.parseColor("#16FFFFFF"), 999f, Color.parseColor("#24FFFFFF"))
            }
        }

        fun showUndoBanner(removed: VodItem, onRefresh: () -> Unit) {
            lastRemovedVod = removed
            undoHideRunnable?.let { undoBar.removeCallbacks(it) }
            tvUndoMsg.text = tr(
                ctx,
                "تمت إزالة «${removed.title}» من قائمتي",
                "« ${removed.title} » retiré de Ma liste",
                "Removed \"${removed.title}\" from My List"
            )
            btnUndo.setOnClickListener {
                val restore = lastRemovedVod ?: return@setOnClickListener
                lastRemovedVod = null
                OttRepository.toggleFavoriteVod(restore, ctx)
                allFavs.clear()
                allFavs.addAll(SessionManager.getFavoriteVodList(ctx))
                undoBar.visibility = View.GONE
                onDataChanged()
                onRefresh()
            }
            undoBar.alpha = 0f
            undoBar.translationY = dpF(ctx, 14f)
            undoBar.visibility = View.VISIBLE
            undoBar.animate().alpha(1f).translationY(0f).setDuration(200L).start()
            val hide = Runnable {
                undoBar.animate().alpha(0f).setDuration(180L).withEndAction {
                    undoBar.visibility = View.GONE
                }.start()
            }
            undoHideRunnable = hide
            undoBar.postDelayed(hide, 4200L)
        }

        fun refreshGrid() {
            val movieCount = allFavs.count { !it.isSeries }
            val seriesCount = allFavs.count { it.isSeries }
            styleFilterChip(chipAll, "${tr(ctx, "الكل", "Tout", "All")} (${allFavs.size})", activeFilter == FILTER_ALL)
            styleFilterChip(chipMovies, "${tr(ctx, "الأفلام", "Films", "Movies")} ($movieCount)", activeFilter == FILTER_MOVIES)
            styleFilterChip(chipSeries, "${tr(ctx, "المسلسلات", "Séries", "Series")} ($seriesCount)", activeFilter == FILTER_SERIES)

            btnSortCycle.text = when (activeSort) {
                SORT_RATING -> tr(ctx, "التقييم ★", "Note ★", "Rating ★")
                SORT_AZ -> tr(ctx, "أ - ي", "A–Z", "A–Z")
                else -> tr(ctx, "الأحدث", "Récents", "Recent")
            }

            tvHeaderSub.text = tr(
                ctx,
                "$movieCount أفلام  •  $seriesCount مسلسلات",
                "$movieCount films  •  $seriesCount séries",
                "$movieCount Movies  •  $seriesCount Series"
            )

            val filtered = when (activeFilter) {
                FILTER_MOVIES -> allFavs.filter { !it.isSeries }
                FILTER_SERIES -> allFavs.filter { it.isSeries }
                else -> allFavs.toList()
            }
            val sorted = when (activeSort) {
                SORT_RATING -> filtered.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
                SORT_AZ -> filtered.sortedBy { it.title.lowercase() }
                else -> filtered
            }

            if (sorted.isEmpty()) {
                rvGrid.visibility = View.GONE
                emptyStateBox.visibility = View.VISIBLE
            } else {
                rvGrid.visibility = View.VISIBLE
                emptyStateBox.visibility = View.GONE
                val screenW = ctx.resources.displayMetrics.widthPixels
                val cellWidth = ((screenW - dp(ctx, 32) - (spanCount * dp(ctx, 10))) / spanCount).coerceAtLeast(dp(ctx, 92))
                val posterHeight = (cellWidth * 1.48f).toInt()

                rvGrid.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                        val c = parent.context
                        val itemCol = LinearLayout(c).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = RecyclerView.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                setMargins(dp(c, 5), 0, dp(c, 5), dp(c, 14))
                            }
                        }

                        val posterFrame = FrameLayout(c).apply {
                            background = roundedBg(c, Color.parseColor("#14151C"), 14f, Color.parseColor("#24FFFFFF"))
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(v: View, o: Outline) {
                                    o.setRoundRect(0, 0, v.width, v.height, dpF(c, 14f))
                                }
                            }
                            clipToOutline = true
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, posterHeight)
                        }
                        posterFrame.addView(ImageView(c).apply {
                            id = 2001
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        })
                        posterFrame.addView(View(c).apply {
                            background = GradientDrawable(
                                GradientDrawable.Orientation.TOP_BOTTOM,
                                intArrayOf(Color.parseColor("#44000000"), Color.TRANSPARENT, Color.parseColor("#C807080C"))
                            )
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        })

                        // Rating badge top-start
                        val ratingPill = LinearLayout(c).apply {
                            id = 2002
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            background = roundedBg(c, Color.parseColor("#CC0A0B0F"), 999f, Color.parseColor("#55FBBF24"))
                            setPadding(dp(c, 6), dp(c, 2), dp(c, 6), dp(c, 2))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.TOP or Gravity.START
                            ).apply {
                                topMargin = dp(c, 6)
                                marginStart = dp(c, 6)
                            }
                            addView(ImageView(c).apply {
                                setImageResource(R.drawable.ic_star_gold)
                                layoutParams = LinearLayout.LayoutParams(dp(c, 9), dp(c, 9)).apply { marginEnd = dp(c, 3) }
                            })
                            addView(TextView(c).apply {
                                id = 2003
                                setTextColor(Color.parseColor("#FDE68A"))
                                textSize = 9.5f
                                typeface = fontBold
                            })
                        }
                        posterFrame.addView(ratingPill)

                        // Quick remove button top-end
                        val btnQuickRemove = FrameLayout(c).apply {
                            id = 2004
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(Color.parseColor("#BF0B0C10"))
                                setStroke(dp(c, 1), Color.parseColor("#38FFFFFF"))
                            }
                            layoutParams = FrameLayout.LayoutParams(
                                dp(c, 25),
                                dp(c, 25),
                                Gravity.TOP or Gravity.END
                            ).apply {
                                topMargin = dp(c, 6)
                                marginEnd = dp(c, 6)
                            }
                            addView(ImageView(c).apply {
                                setImageResource(R.drawable.ic_ui_close_x)
                                setColorFilter(Color.WHITE)
                                layoutParams = FrameLayout.LayoutParams(dp(c, 11), dp(c, 11), Gravity.CENTER)
                            })
                        }
                        posterFrame.addView(btnQuickRemove)

                        // Bottom type badge inside poster
                        posterFrame.addView(TextView(c).apply {
                            id = 2005
                            setTextColor(Color.parseColor("#E5E7EB"))
                            textSize = 9f
                            typeface = fontBold
                            background = roundedBg(c, Color.parseColor("#BF0B0C10"), 6f, Color.parseColor("#2AFFFFFF"))
                            setPadding(dp(c, 6), dp(c, 2), dp(c, 6), dp(c, 2))
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.BOTTOM or Gravity.START
                            ).apply {
                                bottomMargin = dp(c, 6)
                                marginStart = dp(c, 6)
                            }
                        })

                        itemCol.addView(posterFrame)

                        itemCol.addView(TextView(c).apply {
                            id = 2006
                            setTextColor(Color.WHITE)
                            textSize = 12f
                            typeface = fontBold
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            setPadding(dp(c, 2), dp(c, 6), dp(c, 2), 0)
                        })
                        itemCol.addView(TextView(c).apply {
                            id = 2007
                            setTextColor(Color.parseColor("#9CA3AF"))
                            textSize = 10.5f
                            typeface = fontReg
                            maxLines = 1
                            setPadding(dp(c, 2), dp(c, 1), dp(c, 2), 0)
                        })

                        AnimUtils.attachPressBounce(itemCol)
                        DeviceDisplayUtils.attachTvFocusEffect(itemCol, 1.05f, 14f, true)
                        return object : RecyclerView.ViewHolder(itemCol) {}
                    }

                    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                        val vod = sorted[position]
                        val v = holder.itemView
                        val iv = v.findViewById<ImageView>(2001)
                        val ratingPill = v.findViewById<View>(2002)
                        val tvRating = v.findViewById<TextView>(2003)
                        val btnRem = v.findViewById<View>(2004)
                        val tvType = v.findViewById<TextView>(2005)
                        val tvTitle = v.findViewById<TextView>(2006)
                        val tvYear = v.findViewById<TextView>(2007)

                        val ph = PrimeSkeletonHelper.createCardPlaceholderDrawable(ctx, PrimeSkeletonHelper.MediaSkeletonType.MOVIE)
                        Glide.with(iv)
                            .load(vod.posterUrl.ifBlank { vod.backdropUrl })
                            .placeholder(ph)
                            .diskCacheStrategy(DiskCacheStrategy.ALL)
                            .transition(DrawableTransitionOptions.withCrossFade(180))
                            .centerCrop()
                            .into(iv)

                        if (vod.rating.isNotBlank() && !vod.rating.equals("Soon", true)) {
                            ratingPill.visibility = View.VISIBLE
                            tvRating.text = vod.rating
                        } else {
                            ratingPill.visibility = View.GONE
                        }

                        tvType.text = if (vod.isSeries) tr(ctx, "مسلسل", "SÉRIE", "SERIES") else tr(ctx, "فيلم", "FILM", "MOVIE")
                        tvTitle.text = vod.title
                        tvYear.text = vod.year.ifBlank { if (vod.isSeries) "TV" else "HD" }

                        v.setOnClickListener {
                            dialog.dismiss()
                            onOpenVod(vod)
                        }
                        btnRem.setOnClickListener {
                            OttRepository.toggleFavoriteVod(vod, ctx)
                            allFavs.removeAll { it.id == vod.id }
                            onDataChanged()
                            refreshGrid()
                            showUndoBanner(vod) { refreshGrid() }
                        }
                    }

                    override fun getItemCount(): Int = sorted.size
                }
            }
        }

        chipAll.setOnClickListener { activeFilter = FILTER_ALL; refreshGrid() }
        chipMovies.setOnClickListener { activeFilter = FILTER_MOVIES; refreshGrid() }
        chipSeries.setOnClickListener { activeFilter = FILTER_SERIES; refreshGrid() }
        btnSortCycle.setOnClickListener {
            activeSort = (activeSort + 1) % 3
            refreshGrid()
        }

        refreshGrid()
        dialog.setContentView(overlayRoot)
        AppFontManager.applyToDialog(dialog, dialog.context)
        configureFullscreenDialog(dialog, pageCol)
        dialog.show()
    }
}
