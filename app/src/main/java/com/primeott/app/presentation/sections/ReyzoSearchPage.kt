package com.primeott.app.presentation.sections

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Full-Screen Search Experience matching Screenshot 3:
 * - Signature obsidian-crimson atmospheric background (wt_bg_screen)
 * - Clean Search header + dark rounded search field
 * - Horizontal Genre filter pills (white active pill, dark unselected pills)
 * - "POPULAR ON REYZO" section kicker + crisp 3-column poster grid
 */
object ReyzoSearchPage {

    private data class GenrePill(val code: String, val label: String)

    fun show(
        ctx: Context,
        scope: LifecycleCoroutineScope,
        filterType: String,
        onSelectVod: (VodItem) -> Unit
    ) {
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val langCode = SessionManager.getLanguage(ctx)
        fun tr(ar: String, fr: String, en: String): String = when (langCode) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }

        val fontBold = AppFontManager.getBold(ctx)
        val fontReg = AppFontManager.getRegular(ctx)

        val dialog = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)

        fun pillBg(fill: Int, stroke: Int? = null, radiusDp: Float = 999f): GradientDrawable =
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusDp * d
                setColor(fill)
                if (stroke != null) setStroke(dp(1).coerceAtLeast(1), stroke)
            }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            setBackgroundResource(R.drawable.wt_bg_screen)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        // 1. Clean Top Header (Back + Bold "Search")
        val topBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(16), dp(10))
        }
        val btnBack = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(Color.WHITE)
            setPadding(dp(7), dp(7), dp(7), dp(7))
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(8) }
            setOnClickListener { dialog.dismiss() }
        }
        val tvTitle = TextView(ctx).apply {
            text = tr("البحث", "Recherche", "Search")
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        topBar.addView(btnBack)
        topBar.addView(tvTitle)
        root.addView(topBar)

        // 2. Dark Rounded Search Bar
        val searchBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg(Color.parseColor("#CC14151C"), Color.parseColor("#26FFFFFF"), 14f)
            setPadding(dp(14), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
                marginStart = dp(16)
                marginEnd = dp(16)
                bottomMargin = dp(12)
            }
        }
        searchBox.addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_search)
            setColorFilter(Color.parseColor("#8A92A6"))
            layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginEnd = dp(10) }
        })
        val etQuery = EditText(ctx).apply {
            hint = tr("ابحث عن أفلام ومسلسلات...", "Rechercher films et séries...", "Search movies and shows")
            setHintTextColor(Color.parseColor("#7D8597"))
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = fontReg
            background = null
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        val btnClear = TextView(ctx).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 14f
            typeface = fontBold
            gravity = Gravity.CENTER
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { etQuery.setText("") }
        }
        searchBox.addView(etQuery)
        searchBox.addView(btnClear)
        root.addView(searchBox)

        // 3. Genre Filter Pills (Screenshot 3: White active pill, dark unselected pills)
        val genres = listOf(
            GenrePill("ALL", tr("الكل", "Tout", "All")),
            GenrePill("28", tr("أكشن", "Action", "Action")),
            GenrePill("878", tr("خيال علمي", "Sci-Fi", "Sci-Fi")),
            GenrePill("18", tr("دراما", "Drame", "Drama")),
            GenrePill("53", tr("إثارة", "Thriller", "Thriller")),
            GenrePill("35", tr("كوميديا", "Comédie", "Comedy")),
            GenrePill("27", tr("رعب", "Horreur", "Horror")),
            GenrePill("16", tr("أنمي", "Anime", "Anime")),
            GenrePill("SERIES", tr("مسلسلات", "Séries", "Series"))
        )
        var activeGenre = if (filterType.equals("SERIES", true)) "SERIES" else "ALL"

        val chipsScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(16), 0, dp(16), dp(12))
            clipToPadding = false
        }
        val chipsRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        chipsScroll.addView(chipsRow)
        root.addView(chipsScroll)

        // 4. Section Kicker ("POPULAR ON REYZO")
        val tvKicker = TextView(ctx).apply {
            text = tr("الأكثر شعبية على REYZO", "POPULAIRES SUR REYZO", "POPULAR ON REYZO")
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            letterSpacing = 0.08f
            typeface = fontBold
            setPadding(dp(16), dp(2), dp(16), dp(10))
        }
        root.addView(tvKicker)

        val spinner = ProgressBar(ctx).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(18)
                bottomMargin = dp(10)
            }
        }
        root.addView(spinner)

        val tvEmpty = TextView(ctx).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 14f
            typeface = fontReg
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(24), dp(32), dp(24), dp(16))
        }
        root.addView(tvEmpty)

        // 5. Crisp 3-Column Poster Grid
        val items = mutableListOf<VodItem>()
        val spanCount = DeviceDisplayUtils.vodGridSpanCount(ctx)
        val rv = RecyclerView(ctx).apply {
            layoutManager = GridLayoutManager(ctx, spanCount)
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(10), 0, dp(10), dp(28))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val gridAdapter = VodGridAdapter(items, isGrid = true) { vod ->
            dialog.dismiss()
            onSelectVod(vod)
        }
        rv.adapter = gridAdapter
        root.addView(rv)

        var searchJob: Job? = null

        fun loadPopularOrGenre(code: String) {
            searchJob?.cancel()
            val gObj = genres.firstOrNull { it.code == code } ?: genres.first()
            tvKicker.text = if (code == "ALL") {
                tr("الأكثر شعبية على REYZO", "POPULAIRES SUR REYZO", "POPULAR ON REYZO")
            } else {
                "${gObj.label.uppercase(Locale.ROOT)} • REYZO"
            }
            tvEmpty.visibility = View.GONE
            spinner.visibility = View.VISIBLE
            searchJob = scope.launch {
                val fetched = withContext(Dispatchers.IO) {
                    when (code) {
                        "ALL" -> {
                            val cached = OttRepository.getCachedHomeSectionsOrNull()
                            val seed = if (cached != null) {
                                (cached.trendingToday + cached.popularMovies + cached.popularTvShows).distinctBy { it.id }
                            } else emptyList()
                            if (seed.size >= 12) seed else OttRepository.fetchVodCatalogPage(false, 1, "", "POPULAR")
                        }
                        "SERIES" -> OttRepository.fetchVodCatalogPage(true, 1, "", "POPULAR")
                        "16" -> OttRepository.fetchVodCatalogPage(true, 1, "ANIME", "POPULAR")
                        else -> OttRepository.fetchVodCatalogPage(false, 1, code, "POPULAR")
                    }
                }
                spinner.visibility = View.GONE
                items.clear()
                items.addAll(fetched.distinctBy { it.id })
                gridAdapter.notifyDataSetChanged()
                if (items.isEmpty()) {
                    tvEmpty.text = tr("لا توجد نتائج حالياً", "Aucun résultat", "No titles found")
                    tvEmpty.visibility = View.VISIBLE
                }
            }
        }

        fun triggerSearch(q: String) {
            val clean = q.trim()
            if (clean.length < 2) {
                loadPopularOrGenre(activeGenre)
                return
            }
            searchJob?.cancel()
            tvEmpty.visibility = View.GONE
            spinner.visibility = View.VISIBLE
            tvKicker.text = tr("نتائج البحث عن \"$clean\"", "RÉSULTATS POUR « $clean »", "RESULTS FOR \"$clean\"")
            searchJob = scope.launch {
                val found = withContext(Dispatchers.IO) {
                    OttRepository.searchTmdbCatalog(clean, if (activeGenre == "SERIES") "SERIES" else "ALL")
                }
                spinner.visibility = View.GONE
                items.clear()
                items.addAll(found.distinctBy { it.id })
                gridAdapter.notifyDataSetChanged()
                if (items.isEmpty()) {
                    tvEmpty.text = tr("لم نجد نتائج لـ \"$clean\"", "Aucun résultat pour « $clean »", "No results for \"$clean\"")
                    tvEmpty.visibility = View.VISIBLE
                }
            }
        }

        val chipViews = LinkedHashMap<String, TextView>()
        fun updateChips() {
            chipViews.forEach { (code, tv) ->
                val active = code == activeGenre
                tv.background = pillBg(
                    if (active) Color.WHITE else Color.parseColor("#B816171E"),
                    if (active) Color.WHITE else Color.parseColor("#24FFFFFF")
                )
                tv.setTextColor(if (active) Color.parseColor("#0A0A0D") else Color.parseColor("#CBD5E1"))
                tv.typeface = if (active) fontBold else fontReg
            }
        }

        genres.forEach { g ->
            val chip = TextView(ctx).apply {
                text = g.label
                textSize = 13.5f
                setPadding(dp(18), dp(8), dp(18), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(8)
                }
                setOnClickListener {
                    if (activeGenre != g.code) {
                        activeGenre = g.code
                        updateChips()
                        val q = etQuery.text?.toString()?.trim().orEmpty()
                        if (q.length >= 2) triggerSearch(q) else loadPopularOrGenre(g.code)
                    }
                }
            }
            AnimUtils.attachPressBounce(chip)
            DeviceDisplayUtils.attachTvFocusEffect(chip, 1.05f, 20f, true)
            chipViews[g.code] = chip
            chipsRow.addView(chip)
        }
        updateChips()

        etQuery.doAfterTextChanged { editable ->
            val q = editable?.toString()?.trim().orEmpty()
            btnClear.visibility = if (q.isNotEmpty()) View.VISIBLE else View.GONE
            searchJob?.cancel()
            searchJob = scope.launch {
                delay(260L)
                if (q.length >= 2) triggerSearch(q) else loadPopularOrGenre(activeGenre)
            }
        }
        etQuery.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || event?.keyCode == KeyEvent.KEYCODE_ENTER) {
                val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(etQuery.windowToken, 0)
                triggerSearch(etQuery.text?.toString().orEmpty())
                true
            } else false
        }

        loadPopularOrGenre(activeGenre)
        dialog.setContentView(root)
        dialog.window?.let { w ->
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.setBackgroundDrawableResource(R.drawable.wt_bg_screen)
            w.statusBarColor = Color.TRANSPARENT
            w.navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                w.attributes = w.attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        AppFontManager.applyToDialog(dialog, dialog.context)
        dialog.show()
    }
}
