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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.primeott.app.R
import com.primeott.app.core.AppConfig
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.common.ReyzoPremiumPopups
import com.primeott.app.presentation.detail.VectorIcons

/**
 * Netflix / HBO-grade Pro Filter Engine & Obsidian UI Pickers for Streaming & Library pages (v4.0.1).
 * Supports Popular, Trending, Top Rated, Latest + Genre, Release Year, and Original Language.
 */
object StreamingProFilters {

    data class FilterState(
        val sortMode: String = "POPULAR",
        val genreId: String = "ALL",
        val yearCode: String = "ALL",
        val languageCode: String = "ALL"
    ) {
        fun hasActiveFilters(): Boolean =
            sortMode != "POPULAR" || genreId != "ALL" || yearCode != "ALL" || languageCode != "ALL"

        fun refinementCount(): Int {
            var count = 0
            if (genreId != "ALL") count++
            if (yearCode != "ALL") count++
            if (languageCode != "ALL") count++
            return count
        }
    }

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(ctx)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    private fun dpF(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    fun getSortOptions(ctx: Context): List<Pair<String, String>> = listOf(
        "POPULAR" to tr(ctx, "الأكثر شعبية", "Populaires", "Popular"),
        "TRENDING" to tr(ctx, "الرائج الآن", "Tendances", "Trending"),
        "TOP_RATED" to tr(ctx, "الأعلى تقييماً", "Mieux notés", "Top Rated"),
        "LATEST" to tr(ctx, "الأحدث", "Nouveautés", "Latest")
    )

    fun getGenreOptions(ctx: Context, isSeries: Boolean): List<Pair<String, String>> {
        return if (isSeries) {
            listOf(
                "ALL" to tr(ctx, "كل التصنيفات", "Tous les genres", "All Genres"),
                "10759" to tr(ctx, "أكشن ومغامرة", "Action & Aventure", "Action & Adventure"),
                "18" to tr(ctx, "دراما", "Drame", "Drama"),
                "35" to tr(ctx, "كوميديا", "Comédie", "Comedy"),
                "80" to tr(ctx, "جريمة", "Policier", "Crime"),
                "10765" to tr(ctx, "خيال علمي وفانتازيا", "Sci-Fi & Fantastique", "Sci-Fi & Fantasy"),
                "9648" to tr(ctx, "غموض", "Mystère", "Mystery"),
                "16" to tr(ctx, "أنيميشن", "Animation", "Animation"),
                "10751" to tr(ctx, "عائلي", "Famille", "Family"),
                "99" to tr(ctx, "وثائقي", "Documentaire", "Documentary")
            )
        } else {
            listOf(
                "ALL" to tr(ctx, "كل التصنيفات", "Tous les genres", "All Genres"),
                "28" to tr(ctx, "أكشن", "Action", "Action"),
                "12" to tr(ctx, "مغامرة", "Aventure", "Adventure"),
                "18" to tr(ctx, "دراما", "Drame", "Drama"),
                "35" to tr(ctx, "كوميديا", "Comédie", "Comedy"),
                "53" to tr(ctx, "إثارة وتشويق", "Thriller", "Thriller"),
                "878" to tr(ctx, "خيال علمي", "Science-Fiction", "Sci-Fi"),
                "14" to tr(ctx, "فانتازيا", "Fantastique", "Fantasy"),
                "80" to tr(ctx, "جريمة", "Policier", "Crime"),
                "27" to tr(ctx, "رعب", "Horreur", "Horror"),
                "10749" to tr(ctx, "رومانسي", "Romance", "Romance"),
                "9648" to tr(ctx, "غموض", "Mystère", "Mystery"),
                "16" to tr(ctx, "أنيميشن", "Animation", "Animation"),
                "10751" to tr(ctx, "عائلي", "Famille", "Family"),
                "99" to tr(ctx, "وثائقي", "Documentaire", "Documentary")
            )
        }
    }

    fun getYearOptions(ctx: Context): List<Pair<String, String>> = listOf(
        "ALL" to tr(ctx, "كل السنوات", "Toutes les années", "All Years"),
        "2026" to "2026",
        "2025" to "2025",
        "2024" to "2024",
        "2023" to "2023",
        "2022" to "2022",
        "2020_2021" to "2020 – 2021",
        "2015_2019" to "2015 – 2019",
        "2010_2014" to "2010 – 2014",
        "2000_2009" to "2000 – 2009",
        "CLASSIC" to tr(ctx, "كلاسيك (قبل 2000)", "Classiques (< 2000)", "Classic (< 2000)")
    )

    fun getLanguageOptions(ctx: Context): List<Pair<String, String>> = listOf(
        "ALL" to tr(ctx, "كل اللغات", "Toutes les langues", "All Languages"),
        "en" to tr(ctx, "الإنجليزية", "Anglais", "English"),
        "ar" to tr(ctx, "العربية", "Arabe", "Arabic"),
        "fr" to tr(ctx, "الفرنسية", "Français", "French"),
        "es" to tr(ctx, "الإسبانية", "Espagnol", "Spanish"),
        "ko" to tr(ctx, "الكورية", "Coréen", "Korean"),
        "tr" to tr(ctx, "التركية", "Turc", "Turkish"),
        "ja" to tr(ctx, "اليابانية", "Japonais", "Japanese"),
        "hi" to tr(ctx, "الهندية", "Hindi", "Hindi"),
        "de" to tr(ctx, "الألمانية", "Allemand", "German"),
        "it" to tr(ctx, "الإيطالية", "Italien", "Italian")
    )

    /**
     * Converts yearCode into exact TMDB discover date bounds (always clamped <= todayIso).
     */
    fun buildYearDateQueryParams(yearCode: String, isSeries: Boolean): String {
        if (yearCode.isBlank() || yearCode == "ALL") return ""
        val field = if (isSeries) "first_air_date" else "primary_release_date"
        val todayIso = AppConfig.todayIso()
        fun clampLte(candidate: String): String = if (candidate > todayIso) todayIso else candidate

        return when (yearCode) {
            "2026" -> "&$field.gte=2026-01-01&$field.lte=${clampLte("2026-12-31")}"
            "2025" -> "&$field.gte=2025-01-01&$field.lte=${clampLte("2025-12-31")}"
            "2024" -> "&$field.gte=2024-01-01&$field.lte=${clampLte("2024-12-31")}"
            "2023" -> "&$field.gte=2023-01-01&$field.lte=${clampLte("2023-12-31")}"
            "2022" -> "&$field.gte=2022-01-01&$field.lte=${clampLte("2022-12-31")}"
            "2020_2021" -> "&$field.gte=2020-01-01&$field.lte=2021-12-31"
            "2015_2019" -> "&$field.gte=2015-01-01&$field.lte=2019-12-31"
            "2010_2014" -> "&$field.gte=2010-01-01&$field.lte=2014-12-31"
            "2000_2009" -> "&$field.gte=2000-01-01&$field.lte=2009-12-31"
            "CLASSIC" -> "&$field.lte=1999-12-31"
            else -> {
                val yr = yearCode.toIntOrNull()
                if (yr != null && yr in 1920..2030) {
                    "&$field.gte=$yr-01-01&$field.lte=${clampLte("$yr-12-31")}"
                } else ""
            }
        }
    }

    /**
     * Renders the sleek 2-tier Netflix/HBO Pro Filter Bar inside [container]:
     * - Tier 1: Quick Sort Pills (Popular | Trending | Top Rated | Latest)
     * - Tier 2: Refinement Filter Pills (Genre | Year | Language | Reset)
     */
    fun renderFilterBar(
        ctx: Context,
        container: LinearLayout,
        isSeries: Boolean,
        state: FilterState,
        accentColor: Int,
        activeTextColor: Int = Color.WHITE,
        showGenreChip: Boolean = true,
        onStateChanged: (FilterState) -> Unit
    ) {
        container.removeAllViews()
        container.orientation = LinearLayout.VERTICAL
        container.layoutDirection = LocaleHelper.layoutDirection(ctx)

        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        fun pillBg(selected: Boolean, subtleAccent: Boolean = false): GradientDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 999f
            when {
                selected -> {
                    setColor(accentColor)
                    setStroke(dp(ctx, 1), ColorUtils.setAlphaComponent(Color.WHITE, 90))
                }
                subtleAccent -> {
                    setColor(ColorUtils.setAlphaComponent(accentColor, 46))
                    setStroke(dp(ctx, 1), ColorUtils.setAlphaComponent(accentColor, 150))
                }
                else -> {
                    setColor(Color.parseColor("#16FFFFFF"))
                    setStroke(dp(ctx, 1), Color.parseColor("#24FFFFFF"))
                }
            }
        }

        // Row 1: Sort Mode Pills (Popular / Trending / Top Rated / Latest)
        val sortScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(ctx, 16), 0, dp(ctx, 16), dp(ctx, 8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val sortRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        getSortOptions(ctx).forEachIndexed { idx, (code, label) ->
            val isSel = state.sortMode == code
            val chip = TextView(ctx).apply {
                text = label
                setTextColor(if (isSel) activeTextColor else Color.parseColor("#D4D6DE"))
                textSize = 12.5f
                typeface = if (isSel) fontBold else fontReg
                background = pillBg(selected = isSel)
                setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { if (idx < 3) marginEnd = dp(ctx, 8) }
                setOnClickListener {
                    if (state.sortMode != code) {
                        onStateChanged(state.copy(sortMode = code))
                    }
                }
            }
            AnimUtils.attachPressBounce(chip)
            DeviceDisplayUtils.attachTvFocusEffect(chip, 1.05f, 20f, true)
            sortRow.addView(chip)
        }
        sortScroll.addView(sortRow)
        container.addView(sortScroll)

        // Row 2: Refinement Filter Pills (Genre / Release Year / Language + Reset)
        val refineScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(ctx, 16), 0, dp(ctx, 16), dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val refineRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun makeDropdownPill(label: String, active: Boolean, onTap: () -> Unit): LinearLayout {
            return LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = pillBg(selected = false, subtleAccent = active)
                setPadding(dp(ctx, 12), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(ctx, 8) }
                addView(TextView(ctx).apply {
                    text = label
                    setTextColor(if (active) Color.WHITE else Color.parseColor("#B4B8C5"))
                    textSize = 12f
                    typeface = if (active) fontBold else fontReg
                    maxLines = 1
                })
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_arrow_drop_down)
                    setColorFilter(if (active) Color.WHITE else Color.parseColor("#9CA3AF"))
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 11), dp(ctx, 11)).apply {
                        marginStart = dp(ctx, 6)
                    }
                })
                AnimUtils.attachPressBounce(this)
                DeviceDisplayUtils.attachTvFocusEffect(this, 1.05f, 20f, true)
                setOnClickListener { onTap() }
            }
        }

        if (showGenreChip) {
            val genreOpts = getGenreOptions(ctx, isSeries)
            val genreActive = state.genreId != "ALL"
            val genreLabel = if (genreActive) {
                genreOpts.firstOrNull { it.first == state.genreId }?.second ?: tr(ctx, "النوع", "Genre", "Genre")
            } else {
                tr(ctx, "النوع", "Genre", "Genre")
            }
            refineRow.addView(makeDropdownPill(genreLabel, genreActive) {
                showObsidianPickerDialog(
                    ctx = ctx,
                    title = tr(ctx, "اختر التصنيف", "Choisir un genre", "Select Genre"),
                    accentColor = accentColor,
                    options = genreOpts,
                    selectedCode = state.genreId
                ) { chosen ->
                    onStateChanged(state.copy(genreId = chosen))
                }
            })
        }

        val yearOpts = getYearOptions(ctx)
        val yearActive = state.yearCode != "ALL"
        val yearLabel = if (yearActive) {
            yearOpts.firstOrNull { it.first == state.yearCode }?.second ?: tr(ctx, "السنة", "Année", "Year")
        } else {
            tr(ctx, "السنة", "Année", "Year")
        }
        refineRow.addView(makeDropdownPill(yearLabel, yearActive) {
            showObsidianPickerDialog(
                ctx = ctx,
                title = tr(ctx, "سنة الإصدار", "Année de sortie", "Release Year"),
                accentColor = accentColor,
                options = yearOpts,
                selectedCode = state.yearCode
            ) { chosen ->
                onStateChanged(state.copy(yearCode = chosen))
            }
        })

        val langOpts = getLanguageOptions(ctx)
        val langActive = state.languageCode != "ALL"
        val langLabel = if (langActive) {
            langOpts.firstOrNull { it.first == state.languageCode }?.second ?: tr(ctx, "اللغة", "Langue", "Language")
        } else {
            tr(ctx, "اللغة", "Langue", "Language")
        }
        refineRow.addView(makeDropdownPill(langLabel, langActive) {
            showObsidianPickerDialog(
                ctx = ctx,
                title = tr(ctx, "اللغة الأصلية", "Langue originale", "Original Language"),
                accentColor = accentColor,
                options = langOpts,
                selectedCode = state.languageCode
            ) { chosen ->
                onStateChanged(state.copy(languageCode = chosen))
            }
        })

        if (state.hasActiveFilters()) {
            val btnReset = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 999f
                    setColor(Color.parseColor("#24E50914"))
                    setStroke(dp(ctx, 1), Color.parseColor("#7CE50914"))
                }
                setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 11), dp(ctx, 6))
                addView(ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_ui_close_x)
                    setColorFilter(Color.parseColor("#FF6B74"))
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 10), dp(ctx, 10)).apply {
                        marginEnd = dp(ctx, 5)
                    }
                })
                addView(TextView(ctx).apply {
                    text = tr(ctx, "إعادة ضبط", "Réinitialiser", "Reset")
                    setTextColor(Color.parseColor("#FCA5A5"))
                    textSize = 11.5f
                    typeface = fontBold
                })
                AnimUtils.attachPressBounce(this)
                DeviceDisplayUtils.attachTvFocusEffect(this, 1.05f, 20f, true)
                setOnClickListener { onStateChanged(FilterState()) }
            }
            refineRow.addView(btnReset)
        }

        refineScroll.addView(refineRow)
        container.addView(refineScroll)
    }

    /**
     * Obsidian luxury option picker modal (ZERO Glass Blue) with checkmark selection and smooth entrance.
     */
    fun showObsidianPickerDialog(
        ctx: Context,
        title: String,
        accentColor: Int,
        options: List<Pair<String, String>>,
        selectedCode: String,
        onSelected: (String) -> Unit
    ) {
        val d = ctx.resources.displayMetrics.density
        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val screenW = ctx.resources.displayMetrics.widthPixels
        val screenH = ctx.resources.displayMetrics.heightPixels
        val widthPx = minOf((screenW * 0.88f).toInt(), dp(ctx, 360))

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            background = ReyzoPremiumPopups.makeObsidianCardBg(d, 24f, "#33FFFFFF")
            setPadding(dp(ctx, 18), dp(ctx, 14), dp(ctx, 18), dp(ctx, 16))
        }

        card.addView(View(ctx).apply {
            background = ReyzoPremiumPopups.makeAccentBar(d, accentColor)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 48), dp(ctx, 3)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(ctx, 12)
            }
        })

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 4), 0, dp(ctx, 4), dp(ctx, 12))
        }
        headerRow.addView(TextView(ctx).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_ui_close_x)
            setColorFilter(Color.parseColor("#A1A1AA"))
            setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 28), dp(ctx, 28))
            setOnClickListener { dialog.dismiss() }
        })
        card.addView(headerRow)

        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                minOf((screenH * 0.52f).toInt(), dp(ctx, 380))
            )
        }
        val listCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        options.forEach { (code, label) ->
            val isSel = code == selectedCode
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpF(ctx, 12f)
                    if (isSel) {
                        setColor(ColorUtils.setAlphaComponent(accentColor, 48))
                        setStroke(dp(ctx, 1), ColorUtils.setAlphaComponent(accentColor, 175))
                    } else {
                        setColor(Color.parseColor("#12FFFFFF"))
                        setStroke(dp(ctx, 1), Color.parseColor("#1AFFFFFF"))
                    }
                }
                setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(ctx, 7) }

                addView(TextView(ctx).apply {
                    text = label
                    setTextColor(if (isSel) Color.WHITE else Color.parseColor("#D4D6DE"))
                    textSize = 14f
                    typeface = if (isSel) fontBold else fontReg
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (isSel) {
                    addView(ImageView(ctx).apply {
                        setImageDrawable(VectorIcons.createCheckMarkIcon(ctx, Color.parseColor("#10B981")))
                        layoutParams = LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16))
                    })
                }
                setOnClickListener {
                    dialog.dismiss()
                    onSelected(code)
                }
            }
            DeviceDisplayUtils.attachTvFocusEffect(row, 1.03f, 12f, true)
            listCol.addView(row)
        }

        scroll.addView(listCol)
        card.addView(scroll)

        dialog.setContentView(card)
        AppFontManager.applyToDialog(dialog, dialog.context)
        dialog.show()
        dialog.window?.setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        ReyzoPremiumPopups.animatePopupEntrance(card)
    }

    /**
     * Netflix / HBO Unified Obsidian Filters Modal (v4.0.5 — Item 19).
     * Holds Sort (Popular/Trending/Top Rated/Latest/Upcoming), Genre, Release Year & Language
     * inside a clean popup triggered from the top Filters button next to Search.
     */
    fun showUnifiedFiltersModal(
        ctx: Context,
        isSeries: Boolean,
        currentState: FilterState,
        extraSortOptions: List<Pair<String, String>>? = null,
        accentColor: Int = Color.parseColor("#E50914"),
        onApply: (FilterState) -> Unit
    ) {
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(0.68f)

        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)
        val d = ctx.resources.displayMetrics.density

        var draft = currentState

        val widthPx = minOf((ctx.resources.displayMetrics.widthPixels * 0.94f).toInt(), dp(ctx, 480))
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            background = ReyzoPremiumPopups.makeObsidianCardBg(d, 24f, "#2EFFFFFF")
            setPadding(dp(ctx, 18), dp(ctx, 16), dp(ctx, 18), dp(ctx, 18))
            layoutParams = ViewGroup.LayoutParams(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Top Accent Bar
        card.addView(View(ctx).apply {
            background = ReyzoPremiumPopups.makeAccentBar(d, accentColor)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 56), dp(ctx, 3)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(ctx, 12)
            }
        })

        // Header Row: Title + Close
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(ctx, 12)
            }
        }
        header.addView(TextView(ctx).apply {
            text = tr(ctx, "تصفية المكتبة", "Filtrer la bibliothèque", "Filters")
            setTextColor(Color.WHITE)
            textSize = 17.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(ctx).apply {
            text = "✕"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 16f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34))
            setOnClickListener { dialog.dismiss() }
        })
        card.addView(header)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                minOf((ctx.resources.displayMetrics.heightPixels * 0.56f).toInt(), dp(ctx, 430))
            )
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
        }
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(body)
        card.addView(scroll)

        fun chipBg(selected: Boolean): GradientDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 999f
            if (selected) {
                setColor(accentColor)
                setStroke(dp(ctx, 1), ColorUtils.setAlphaComponent(Color.WHITE, 95))
            } else {
                setColor(Color.parseColor("#16FFFFFF"))
                setStroke(dp(ctx, 1), Color.parseColor("#24FFFFFF"))
            }
        }

        fun rebuildBody() {
            body.removeAllViews()

            fun addSection(title: String, items: List<Pair<String, String>>, activeCode: String, onPick: (String) -> Unit) {
                body.addView(TextView(ctx).apply {
                    text = title
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 11.5f
                    typeface = fontBold
                    letterSpacing = 0.04f
                    setPadding(dp(ctx, 2), dp(ctx, 4), dp(ctx, 2), dp(ctx, 8))
                })
                val rowScroll = HorizontalScrollView(ctx).apply {
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(ctx, 14) }
                }
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                items.forEach { (code, label) ->
                    val sel = code == activeCode
                    val chip = TextView(ctx).apply {
                        text = label
                        setTextColor(if (sel) Color.WHITE else Color.parseColor("#D4D8E2"))
                        textSize = 12.5f
                        typeface = if (sel) fontBold else fontReg
                        background = chipBg(sel)
                        setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(ctx, 8) }
                        setOnClickListener {
                            onPick(code)
                            rebuildBody()
                        }
                    }
                    AnimUtils.attachPressBounce(chip)
                    DeviceDisplayUtils.attachTvFocusEffect(chip, 1.04f, 18f, true)
                    row.addView(chip)
                }
                rowScroll.addView(row)
                body.addView(rowScroll)
            }

            val sorts = extraSortOptions ?: getSortOptions(ctx)
            addSection(tr(ctx, "الترتيب حسب", "Trier par", "Sort By"), sorts, draft.sortMode) {
                draft = draft.copy(sortMode = it)
            }
            addSection(tr(ctx, "التصنيف", "Genre", "Genre"), getGenreOptions(ctx, isSeries), draft.genreId) {
                draft = draft.copy(genreId = it)
            }
            addSection(tr(ctx, "سنة الإصدار", "Année de sortie", "Release Year"), getYearOptions(ctx), draft.yearCode) {
                draft = draft.copy(yearCode = it)
            }
            addSection(tr(ctx, "اللغة", "Langue", "Language"), getLanguageOptions(ctx), draft.languageCode) {
                draft = draft.copy(languageCode = it)
            }
        }

        rebuildBody()

        // Bottom Actions Row: Reset + Apply
        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 46)).apply {
                topMargin = dp(ctx, 12)
            }
        }
        val btnReset = TextView(ctx).apply {
            text = tr(ctx, "إعادة ضبط", "Réinitialiser", "Reset")
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = ReyzoPremiumPopups.makeSecondaryBtnBg(d, 14f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.9f).apply {
                marginEnd = dp(ctx, 10)
            }
            setOnClickListener {
                draft = FilterState()
                rebuildBody()
            }
        }
        val btnApply = TextView(ctx).apply {
            text = tr(ctx, "تطبيق الفلاتر", "Appliquer", "Apply Filters")
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = ReyzoPremiumPopups.makePrimaryBtnBg(d, accentColor, 14f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.4f)
            setOnClickListener {
                dialog.dismiss()
                onApply(draft)
            }
        }
        AnimUtils.attachPressBounce(btnReset)
        AnimUtils.attachPressBounce(btnApply)
        DeviceDisplayUtils.attachTvFocusEffect(btnReset, 1.03f, 14f, true)
        DeviceDisplayUtils.attachTvFocusEffect(btnApply, 1.03f, 14f, true)
        btnRow.addView(btnReset)
        btnRow.addView(btnApply)
        card.addView(btnRow)

        dialog.setContentView(card)
        AppFontManager.applyToDialog(dialog, dialog.context)
        dialog.show()
        dialog.window?.setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        ReyzoPremiumPopups.animatePopupEntrance(card)
    }
}
