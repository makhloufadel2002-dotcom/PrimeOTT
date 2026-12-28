package com.primeott.app.presentation.sections

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.LocaleHelper

data class StreamingFilterState(
    val sortMode: String = "POPULAR",
    val genreCode: String = "ALL",
    val yearCode: String = "ALL",
    val languageCode: String = "ALL"
) {
    fun advancedFilterCount(): Int {
        var count = 0
        if (genreCode != "ALL" && genreCode != "FAVORITES") count++
        if (yearCode != "ALL") count++
        if (languageCode != "ALL") count++
        return count
    }

    fun hasAnyActiveFilter(): Boolean =
        sortMode != "POPULAR" || genreCode != "ALL" || yearCode != "ALL" || languageCode != "ALL"
}

object StreamingProFilterUi {

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String =
        when (SessionManager.getLanguage(ctx)) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }

    fun sortOptions(ctx: Context, isSeries: Boolean, includeUpcoming: Boolean = true): List<Pair<String, String>> {
        val list = mutableListOf(
            "POPULAR" to tr(ctx, "الأكثر شعبية", "Populaires", "Popular"),
            "TRENDING" to tr(ctx, "الأكثر رواجاً", "Tendances", "Trending"),
            "TOP_RATED" to tr(ctx, "الأعلى تقييماً", "Mieux notés", "Top Rated"),
            "LATEST" to tr(ctx, "الأحدث", "Nouveautés", "Latest")
        )
        if (includeUpcoming) {
            list.add(
                "UPCOMING" to if (isSeries) {
                    tr(ctx, "يُعرض حالياً", "En cours", "On Air")
                } else {
                    tr(ctx, "قادم قريباً", "À venir", "Upcoming")
                }
            )
        }
        return list
    }

    fun genreOptions(ctx: Context, isSeries: Boolean, includeMyList: Boolean = false): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        list.add("ALL" to tr(ctx, "كل الأنواع", "Tous les genres", "All Genres"))
        if (includeMyList) {
            list.add("FAVORITES" to ctx.getString(R.string.profile_stat_favorites))
        }
        if (isSeries) {
            list.addAll(
                listOf(
                    "10759" to tr(ctx, "أكشن ومغامرة", "Action & Aventure", "Action & Adventure"),
                    "18" to tr(ctx, "دراما", "Drame", "Drama"),
                    "35" to tr(ctx, "كوميديا", "Comédie", "Comedy"),
                    "10765" to tr(ctx, "خيال علمي", "Sci-Fi & Fantastique", "Sci-Fi & Fantasy"),
                    "80" to tr(ctx, "جريمة", "Policier", "Crime"),
                    "9648" to tr(ctx, "غموض", "Mystère", "Mystery"),
                    "16" to tr(ctx, "أنيميشن", "Animation", "Animation"),
                    "10751" to tr(ctx, "عائلي", "Famille", "Family"),
                    "99" to tr(ctx, "وثائقي", "Documentaire", "Documentary")
                )
            )
        } else {
            list.addAll(
                listOf(
                    "28" to tr(ctx, "أكشن", "Action", "Action"),
                    "12" to tr(ctx, "مغامرة", "Aventure", "Adventure"),
                    "878" to tr(ctx, "خيال علمي", "Science-Fiction", "Sci-Fi"),
                    "18" to tr(ctx, "دراما", "Drame", "Drama"),
                    "53" to tr(ctx, "إثارة", "Thriller", "Thriller"),
                    "35" to tr(ctx, "كوميديا", "Comédie", "Comedy"),
                    "80" to tr(ctx, "جريمة", "Policier", "Crime"),
                    "27" to tr(ctx, "رعب", "Horreur", "Horror"),
                    "14" to tr(ctx, "فانتازيا", "Fantastique", "Fantasy"),
                    "10749" to tr(ctx, "رومانسي", "Romance", "Romance"),
                    "9648" to tr(ctx, "غموض", "Mystère", "Mystery"),
                    "16" to tr(ctx, "أنيميشن", "Animation", "Animation"),
                    "99" to tr(ctx, "وثائقي", "Documentaire", "Documentary")
                )
            )
        }
        return list
    }

    fun yearOptions(ctx: Context): List<Pair<String, String>> = listOf(
        "ALL" to tr(ctx, "كل السنوات", "Toutes", "All Years"),
        "2026" to "2026",
        "2025" to "2025",
        "2024" to "2024",
        "2023" to "2023",
        "2022" to "2022",
        "2021" to "2021",
        "2020" to "2020",
        "2020S" to "2020s",
        "2010S" to "2010–2019",
        "2000S" to "2000–2009",
        "CLASSIC" to tr(ctx, "كلاسيك <2000", "Classiques", "Classic")
    )

    fun languageOptions(ctx: Context): List<Pair<String, String>> = listOf(
        "ALL" to tr(ctx, "كل اللغات", "Toutes", "All Languages"),
        "en" to tr(ctx, "الإنجليزية", "Anglais", "English"),
        "ar" to tr(ctx, "العربية", "Arabe", "Arabic"),
        "fr" to tr(ctx, "الفرنسية", "Français", "French"),
        "ko" to tr(ctx, "الكورية", "Coréen", "Korean"),
        "ja" to tr(ctx, "اليابانية", "Japonais", "Japanese"),
        "es" to tr(ctx, "الإسبانية", "Espagnol", "Spanish"),
        "tr" to tr(ctx, "التركية", "Turc", "Turkish"),
        "hi" to tr(ctx, "الهندية", "Hindi", "Hindi"),
        "de" to tr(ctx, "الألمانية", "Allemand", "German"),
        "it" to tr(ctx, "الإيطالية", "Italien", "Italian")
    )

    fun labelForGenre(ctx: Context, isSeries: Boolean, code: String): String =
        genreOptions(ctx, isSeries, includeMyList = true).firstOrNull { it.first == code }?.second ?: code

    fun labelForYear(ctx: Context, code: String): String =
        yearOptions(ctx).firstOrNull { it.first == code }?.second ?: code

    fun labelForLanguage(ctx: Context, code: String): String =
        languageOptions(ctx).firstOrNull { it.first == code }?.second ?: code.uppercase()

    /**
     * Populates a horizontal Quick Sort + Filter pill strip (Netflix / HBO Max Obsidian style).
     */
    fun populateQuickSortStrip(
        container: LinearLayout,
        ctx: Context,
        isSeries: Boolean,
        state: StreamingFilterState,
        accentColor: Int = Color.parseColor("#E50914"),
        includeUpcoming: Boolean = true,
        onSortSelected: (String) -> Unit,
        onOpenProFilter: () -> Unit
    ) {
        container.removeAllViews()
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(ctx)

        val advCount = state.advancedFilterCount()
        val filterBtn = TextView(ctx).apply {
            text = if (advCount > 0) {
                tr(ctx, "فلاتر · $advCount", "Filtres · $advCount", "Filters · $advCount")
            } else {
                tr(ctx, "فلاتر متقدمة", "Filtres", "Filters")
            }
            textSize = 12f
            typeface = fontBold
            setTextColor(if (advCount > 0) Color.WHITE else Color.parseColor("#E2E8F0"))
            gravity = Gravity.CENTER
            setPadding(dp(13), dp(7), dp(13), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 18f * d
                if (advCount > 0) {
                    setColor(ColorUtils.setAlphaComponent(accentColor, 48))
                    setStroke(dp(1), ColorUtils.setAlphaComponent(accentColor, 220))
                } else {
                    setColor(Color.parseColor("#141925"))
                    setStroke(dp(1), Color.parseColor("#2A3346"))
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(34)
            ).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { onOpenProFilter() }
        }
        AnimUtils.attachPressBounce(filterBtn)
        container.addView(filterBtn)

        sortOptions(ctx, isSeries, includeUpcoming).forEach { (code, label) ->
            val selected = state.sortMode == code
            val pill = TextView(ctx).apply {
                text = label
                textSize = 12f
                typeface = fontBold
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#A6B3C7"))
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(7), dp(14), dp(7))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 18f * d
                    if (selected) {
                        setColor(accentColor)
                    } else {
                        setColor(Color.parseColor("#10141F"))
                        setStroke(dp(1), Color.parseColor("#222B3C"))
                    }
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(34)
                ).apply {
                    marginEnd = dp(7)
                }
                setOnClickListener {
                    if (state.sortMode != code) onSortSelected(code)
                }
            }
            AnimUtils.attachPressBounce(pill)
            container.addView(pill)
        }
    }

    /**
     * Populates dismissible Active Filter badges (Year / Language / Genre + Reset) when advanced filters are active.
     */
    fun populateActiveFiltersBar(
        scrollWrapper: HorizontalScrollView,
        container: LinearLayout,
        ctx: Context,
        isSeries: Boolean,
        state: StreamingFilterState,
        accentColor: Int = Color.parseColor("#E50914"),
        onClearGenre: () -> Unit,
        onClearYear: () -> Unit,
        onClearLanguage: () -> Unit,
        onResetAll: () -> Unit
    ) {
        container.removeAllViews()
        val hasGenreChip = state.genreCode != "ALL" && state.genreCode != "FAVORITES"
        val hasYearChip = state.yearCode != "ALL"
        val hasLangChip = state.languageCode != "ALL"

        if (!hasGenreChip && !hasYearChip && !hasLangChip) {
            scrollWrapper.visibility = View.GONE
            return
        }
        scrollWrapper.visibility = View.VISIBLE

        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(ctx)

        fun addActiveTag(label: String, onClear: () -> Unit) {
            val tag = TextView(ctx).apply {
                text = "$label  ✕"
                textSize = 11.5f
                typeface = fontBold
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(11), dp(5), dp(11), dp(5))
                background = GradientDrawable().apply {
                    cornerRadius = 15f * d
                    setColor(ColorUtils.setAlphaComponent(accentColor, 42))
                    setStroke(dp(1), ColorUtils.setAlphaComponent(accentColor, 180))
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(28)
                ).apply {
                    marginEnd = dp(7)
                }
                setOnClickListener { onClear() }
            }
            AnimUtils.attachPressBounce(tag)
            container.addView(tag)
        }

        if (hasGenreChip) {
            addActiveTag(labelForGenre(ctx, isSeries, state.genreCode), onClearGenre)
        }
        if (hasYearChip) {
            addActiveTag(labelForYear(ctx, state.yearCode), onClearYear)
        }
        if (hasLangChip) {
            addActiveTag(labelForLanguage(ctx, state.languageCode), onClearLanguage)
        }

        val resetPill = TextView(ctx).apply {
            text = tr(ctx, "إعادة تعيين", "Réinitialiser", "Reset All")
            textSize = 11.5f
            typeface = fontBold
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            setPadding(dp(11), dp(5), dp(11), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = 15f * d
                setColor(Color.parseColor("#181D2B"))
                setStroke(dp(1), Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(28)
            )
            setOnClickListener { onResetAll() }
        }
        AnimUtils.attachPressBounce(resetPill)
        container.addView(resetPill)
    }

    /**
     * Full-featured Netflix/HBO Max Obsidian Filter Bottom Sheet:
     * Sort (Popular / Trending / Top Rated / Latest / Upcoming) + Genre + Release Year + Original Language.
     */
    fun showProFilterSheet(
        ctx: Context,
        isSeries: Boolean,
        current: StreamingFilterState,
        accentColor: Int = Color.parseColor("#E50914"),
        includeUpcoming: Boolean = true,
        includeMyList: Boolean = false,
        onApply: (StreamingFilterState) -> Unit
    ) {
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        var draftSort = current.sortMode
        var draftGenre = current.genreCode
        var draftYear = current.yearCode
        var draftLang = current.languageCode

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.76f)
        }

        val sheetRoot = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    24f * d, 24f * d,
                    24f * d, 24f * d,
                    0f, 0f,
                    0f, 0f
                )
                setColor(Color.parseColor("#0B0E16"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Top crimson/accent luminous beam
        sheetRoot.addView(View(ctx).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, accentColor, Color.TRANSPARENT)
            )
            layoutParams = LinearLayout.LayoutParams(dp(120), dp(3)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
            }
        })

        // Header
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(16), dp(10))
        }
        val tvTitle = TextView(ctx).apply {
            text = tr(ctx, "تصفية وترتيب المحتوى", "Filtres & Tri", "Filter & Sort")
            textSize = 18f
            typeface = fontBold
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClose = TextView(ctx).apply {
            text = "✕"
            textSize = 15f
            typeface = fontBold
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#18FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(tvTitle)
        header.addView(btnClose)
        sheetRoot.addView(header)

        // Scrollable filter sections
        val maxBodyH = (ctx.resources.displayMetrics.heightPixels * 0.62f).toInt()
        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(4), dp(18), dp(14))
        }
        scroll.addView(body)

        val chipRefreshers = mutableListOf<() -> Unit>()

        fun addFilterSection(
            sectionTitle: String,
            items: List<Pair<String, String>>,
            columnsPerRow: Int,
            getSelected: () -> String,
            onPick: (String) -> Unit
        ) {
            body.addView(TextView(ctx).apply {
                text = sectionTitle
                textSize = 12.5f
                typeface = fontBold
                letterSpacing = 0.04f
                setTextColor(Color.parseColor("#94A3B8"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(10)
                    bottomMargin = dp(8)
                }
            })

            val viewsMap = LinkedHashMap<String, TextView>()
            val rows = items.chunked(columnsPerRow)
            rows.forEach { rowItems ->
                val rowLayout = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(7)
                    }
                }
                rowItems.forEachIndexed { idx, (code, label) ->
                    val chip = TextView(ctx).apply {
                        text = label
                        textSize = 12f
                        typeface = fontBold
                        gravity = Gravity.CENTER
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setPadding(dp(8), dp(9), dp(8), dp(9))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx < columnsPerRow - 1) marginEnd = dp(7)
                        }
                        setOnClickListener {
                            onPick(code)
                            chipRefreshers.forEach { it() }
                        }
                    }
                    viewsMap[code] = chip
                    rowLayout.addView(chip)
                }
                // Fill remaining slots in partial row for clean visual alignment
                repeat(columnsPerRow - rowItems.size) {
                    rowLayout.addView(View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                    })
                }
                body.addView(rowLayout)
            }

            val refresher = {
                val active = getSelected()
                viewsMap.forEach { (code, tv) ->
                    val isSel = code == active
                    tv.setTextColor(if (isSel) Color.WHITE else Color.parseColor("#B8C4D6"))
                    tv.background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 11f * d
                        if (isSel) {
                            setColor(ColorUtils.setAlphaComponent(accentColor, 54))
                            setStroke(dp(1), accentColor)
                        } else {
                            setColor(Color.parseColor("#131824"))
                            setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                        }
                    }
                }
            }
            chipRefreshers.add(refresher)
        }

        addFilterSection(
            sectionTitle = tr(ctx, "الترتيب حسب", "TRIER PAR", "SORT BY"),
            items = sortOptions(ctx, isSeries, includeUpcoming),
            columnsPerRow = 3,
            getSelected = { draftSort },
            onPick = { draftSort = it }
        )

        addFilterSection(
            sectionTitle = tr(ctx, "التصنيف (النوع)", "GENRE", "GENRE"),
            items = genreOptions(ctx, isSeries, includeMyList),
            columnsPerRow = 3,
            getSelected = { draftGenre },
            onPick = { draftGenre = it }
        )

        addFilterSection(
            sectionTitle = tr(ctx, "سنة الإصدار", "ANNÉE DE SORTIE", "RELEASE YEAR"),
            items = yearOptions(ctx),
            columnsPerRow = 4,
            getSelected = { draftYear },
            onPick = { draftYear = it }
        )

        addFilterSection(
            sectionTitle = tr(ctx, "اللغة الأصلية", "LANGUE ORIGINALE", "ORIGINAL LANGUAGE"),
            items = languageOptions(ctx),
            columnsPerRow = 3,
            getSelected = { draftLang },
            onPick = { draftLang = it }
        )

        // Wrap scroll in constrained container so footer always stays visible
        val scrollFrame = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                maxBodyH
            )
            addView(scroll)
        }
        sheetRoot.addView(scrollFrame)

        // Footer bar: Reset + Apply Filters
        val footer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(18))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F131E"))
            }
        }

        val btnReset = TextView(ctx).apply {
            text = tr(ctx, "إعادة تعيين", "Réinitialiser", "Reset")
            textSize = 13.5f
            typeface = fontBold
            setTextColor(Color.parseColor("#E2E8F0"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 14f * d
                setColor(Color.parseColor("#1A2030"))
                setStroke(dp(1), Color.parseColor("#2E384D"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                marginEnd = dp(10)
            }
            setOnClickListener {
                draftSort = "POPULAR"
                draftGenre = "ALL"
                draftYear = "ALL"
                draftLang = "ALL"
                chipRefreshers.forEach { it() }
            }
        }

        val btnApply = TextView(ctx).apply {
            text = tr(ctx, "تطبيق الفلاتر", "Appliquer", "Apply Filters")
            textSize = 14f
            typeface = fontBold
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 14f * d
                setColor(accentColor)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1.6f)
            setOnClickListener {
                dialog.dismiss()
                onApply(
                    StreamingFilterState(
                        sortMode = draftSort,
                        genreCode = draftGenre,
                        yearCode = draftYear,
                        languageCode = draftLang
                    )
                )
            }
        }

        AnimUtils.attachPressBounce(btnReset)
        AnimUtils.attachPressBounce(btnApply)
        footer.addView(btnReset)
        footer.addView(btnApply)
        sheetRoot.addView(footer)

        chipRefreshers.forEach { it() }

        dialog.setContentView(sheetRoot)
        AppFontManager.applyToDialog(dialog)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }
}
