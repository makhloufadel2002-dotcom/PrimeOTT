package com.primeott.app.presentation.sections

import android.Manifest
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.primeott.app.MainActivity
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.databinding.FragmentHomeBinding
import com.primeott.app.databinding.FragmentSettingsBinding
import com.primeott.app.databinding.FragmentVodGridBinding
import com.primeott.app.databinding.ItemHeroBannerBinding
import com.primeott.app.databinding.ItemMatchBinding
import com.primeott.app.databinding.ItemVodCardBinding
import com.primeott.app.domain.model.MatchFixture
import com.primeott.app.domain.model.VodItem
import com.primeott.app.domain.model.WatchHistoryEntry
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.watch.WatchTogetherController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private val bannerColorCache = ConcurrentHashMap<String, Int>()

private fun optimizeCardPosterUrl(rawUrl: String): String {
    if (rawUrl.isEmpty()) return ""
    return rawUrl.replace("/w500/", "/w342/")
}

/**
 * استجابة لمس فورية وخفيفة جداً للكروت بلا ما تثقل فتح الفيلم
 */
@Suppress("ClickableViewAccessibility")
private fun attachSnappyCardTouch(view: View) {
    com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
        view = view,
        scaleOnFocus = 1.05f,
        cornerRadiusDp = 14f,
        makeFocusable = true
    )
    view.setOnTouchListener { v, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(0.96f)
                    .scaleY(0.96f)
                    .setDuration(55L)
                    .start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(85L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
        false
    }
}

/**
 * تنسيق عنوان مزدوج اللون (أبيض + أحمر سينمائي) لصفحات Movies / TV Shows / See All
 */
private fun buildTwoToneHeaderTitle(rawTitle: String): SpannableStringBuilder {
    val clean = rawTitle.trim().uppercase()
    val words = clean.split(" ").filter { it.isNotBlank() }
    val ssb = SpannableStringBuilder()
    if (words.size >= 2) {
        val firstPart = words.dropLast(1).joinToString(" ") + " "
        val lastWord = words.last()
        ssb.append(firstPart)
        val start = ssb.length
        ssb.append(lastWord)
        ssb.setSpan(
            ForegroundColorSpan(Color.parseColor("#FF2A36")),
            start,
            ssb.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    } else {
        val half = (clean.length / 2).coerceAtLeast(2)
        ssb.append(clean.substring(0, half))
        val start = ssb.length
        ssb.append(clean.substring(half))
        ssb.setSpan(
            ForegroundColorSpan(Color.parseColor("#E50914")),
            start,
            ssb.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }
    return ssb
}

private fun extractDominantBannerColor(bitmap: Bitmap): Int {
    return try {
        val scaled = Bitmap.createScaledBitmap(bitmap, 28, 28, true)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var weightSum = 0L
        val hsv = FloatArray(3)

        for (y in 2 until 26) {
            for (x in 2 until 26) {
                val pixel = scaled.getPixel(x, y)
                Color.colorToHSV(pixel, hsv)
                val sat = hsv[1]
                val v = hsv[2]
                if (v in 0.15f..0.85f && sat >= 0.20f) {
                    val w = ((sat * 100).toLong()).coerceAtLeast(10L)
                    rSum += Color.red(pixel) * w
                    gSum += Color.green(pixel) * w
                    bSum += Color.blue(pixel) * w
                    weightSum += w
                }
            }
        }
        if (weightSum > 0L) {
            val r = (rSum / weightSum).toInt().coerceIn(0, 255)
            val g = (gSum / weightSum).toInt().coerceIn(0, 255)
            val b = (bSum / weightSum).toInt().coerceIn(0, 255)
            Color.colorToHSV(Color.rgb(r, g, b), hsv)
            hsv[1] = hsv[1].coerceIn(0.40f, 0.85f)
            hsv[2] = hsv[2].coerceIn(0.28f, 0.46f)
            Color.HSVToColor(hsv)
        } else {
            Color.parseColor("#1E3A5F")
        }
    } catch (_: Exception) {
        Color.parseColor("#1E3A5F")
    }
}

private fun applyTrueFullscreenDialog(dialog: Dialog, rootView: View) {
    dialog.window?.let { w ->
        WindowCompat.setDecorFitsSystemWindows(w, false)
        w.setBackgroundDrawableResource(R.drawable.wt_bg_screen)
        w.statusBarColor = Color.TRANSPARENT
        w.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            w.attributes = w.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }
    val initialLeft = rootView.paddingLeft
    val initialTop = rootView.paddingTop
    val initialRight = rootView.paddingRight
    val initialBottom = rootView.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        v.setPadding(
            initialLeft + bars.left,
            initialTop + bars.top,
            initialRight + bars.right,
            initialBottom + bars.bottom
        )
        insets
    }
}

private fun showLuxurySearchDialog(
    ctx: Context,
    scope: LifecycleCoroutineScope,
    filterType: String,
    onSelectVod: (VodItem) -> Unit
) {
    ReyzoSearchPage.show(ctx, scope, filterType, onSelectVod)
    return
    val d = ctx.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * d).toInt()
    val dialog = Dialog(ctx)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

    val headerFont = com.primeott.app.presentation.common.AppFontManager.getBold(ctx)
    val bodyFont = com.primeott.app.presentation.common.AppFontManager.getRegular(ctx)

    val screenW = ctx.resources.displayMetrics.widthPixels
    val screenH = ctx.resources.displayMetrics.heightPixels

    val langCode = SessionManager.getLanguage(ctx)
    fun trSearch(ar: String, fr: String, en: String): String = when (langCode) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    var activeScope = when (filterType.uppercase()) {
        "MOVIES" -> "MOVIES"
        "SERIES" -> "SERIES"
        else -> "ALL"
    }

    val searchPrefs = ctx.getSharedPreferences("reyzo_search_history", Context.MODE_PRIVATE)
    fun loadRecentQueries(): MutableList<String> {
        val raw = searchPrefs.getString("recent_terms", "").orEmpty()
        if (raw.isBlank()) return mutableListOf()
        return raw.split("||").map { it.trim() }.filter { it.length >= 2 }.distinct().take(8).toMutableList()
    }
    fun saveRecentQuery(q: String) {
        val clean = q.trim()
        if (clean.length < 2) return
        val cur = loadRecentQueries()
        cur.removeAll { it.equals(clean, ignoreCase = true) }
        cur.add(0, clean)
        searchPrefs.edit().putString("recent_terms", cur.take(8).joinToString("||")).apply()
    }
    fun clearRecentQueries() {
        searchPrefs.edit().remove("recent_terms").apply()
    }

    fun obsidianPill(fill: Int, stroke: Int, radiusDp: Float = 999f): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusDp * d
        setColor(fill)
        setStroke(dp(1).coerceAtLeast(1), stroke)
    }

    val rootCard = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(ctx)
        background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeObsidianCardBg(d, 26f, "#2EFFFFFF")
        setPadding(dp(18), dp(14), dp(18), dp(16))
    }
    com.primeott.app.presentation.common.KeyboardInsetsHelper.attachImeListener(
        targetView = rootCard,
        applySafeBottomPadding = true
    )

    // Crimson top accent bar
    rootCard.addView(View(ctx).apply {
        background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeAccentBar(d, Color.parseColor("#E50914"))
        layoutParams = LinearLayout.LayoutParams(dp(50), dp(3)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(12)
        }
    })

    // 1. Header Row (Title + REYZO AI Pill + Vector Close Button)
    val topRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, dp(12))
    }

    val tvTitle = TextView(ctx).apply {
        text = trSearch("البحث الذكي", "Recherche", "Search")
        setTextColor(Color.WHITE)
        textSize = 20f
        typeface = headerFont
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }

    val btnClose = FrameLayout(ctx).apply {
        background = obsidianPill(Color.parseColor("#1AFFFFFF"), Color.parseColor("#2AFFFFFF"))
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_ui_close_x)
            setColorFilter(Color.parseColor("#E5E7EB"))
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
        })
        setOnClickListener { dialog.dismiss() }
    }
    AnimUtils.attachPressBounce(btnClose)
    com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(btnClose, 1.08f, 18f, true)

    topRow.addView(tvTitle)
    if (SessionManager.AI_ENABLED) {
        val btnSearchAi = TextView(ctx).apply {
            text = ctx.getString(R.string.ai_title)
            setTextColor(Color.WHITE)
            textSize = 11.5f
            typeface = headerFont
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_ai_pill_glow)
            setPadding(dp(11), dp(6), dp(11), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(this, 1.05f, 16f, true)
            setOnClickListener {
                dialog.dismiss()
                ctx.startActivity(com.primeott.app.presentation.ai.ReyzoAiActivity.createIntent(ctx))
            }
        }
        topRow.addView(btnSearchAi)
    }
    topRow.addView(btnClose)
    rootCard.addView(topRow)

    // 2. Obsidian Search Input Box with Focus Highlight + Clear Button + Spinner
    val searchBoxBgNormal = obsidianPill(Color.parseColor("#181920"), Color.parseColor("#2EFFFFFF"), 15f)
    val searchBoxBgFocused = obsidianPill(Color.parseColor("#1C1D25"), Color.parseColor("#A6E50914"), 15f)
    val searchBoxRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = searchBoxBgNormal
        setPadding(dp(13), dp(4), dp(10), dp(4))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50))
    }

    val ivSearchIcon = ImageView(ctx).apply {
        setImageResource(R.drawable.ic_search)
        setColorFilter(Color.parseColor("#E50914"))
        layoutParams = LinearLayout.LayoutParams(dp(19), dp(19)).apply { marginEnd = dp(10) }
    }

    val etQuery = EditText(ctx).apply {
        hint = trSearch("ابحث عن فيلم، مسلسل، أو ممثل...", "Rechercher un film, une série...", "Search movies, series, titles...")
        setHintTextColor(Color.parseColor("#71717A"))
        setTextColor(Color.WHITE)
        textSize = 14f
        typeface = bodyFont
        background = null
        isSingleLine = true
        imeOptions = EditorInfo.IME_ACTION_SEARCH
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        setOnFocusChangeListener { _, hasFocus ->
            searchBoxRow.background = if (hasFocus) searchBoxBgFocused else searchBoxBgNormal
        }
    }

    val btnClearQuery = FrameLayout(ctx).apply {
        visibility = View.GONE
        background = obsidianPill(Color.parseColor("#24FFFFFF"), Color.parseColor("#2EFFFFFF"))
        layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(6) }
        addView(ImageView(ctx).apply {
            setImageResource(R.drawable.ic_ui_close_x)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(11), dp(11), Gravity.CENTER)
        })
        setOnClickListener {
            etQuery.setText("")
            etQuery.requestFocus()
        }
    }

    val spinner = ProgressBar(ctx).apply {
        visibility = View.GONE
        indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
        layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginStart = dp(8) }
    }

    searchBoxRow.addView(ivSearchIcon)
    searchBoxRow.addView(etQuery)
    searchBoxRow.addView(btnClearQuery)
    searchBoxRow.addView(spinner)
    rootCard.addView(searchBoxRow)

    // 3. Interactive Scope Filter Pills (All / Movies / Series)
    val scopeRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(11), 0, dp(8))
    }
    val scopeSpecs = listOf(
        "ALL" to trSearch("الكل", "Tout", "All"),
        "MOVIES" to trSearch("أفلام", "Films", "Movies"),
        "SERIES" to trSearch("مسلسلات", "Séries", "Series")
    )
    val scopeChips = LinkedHashMap<String, TextView>()
    scopeSpecs.forEachIndexed { idx, (key, label) ->
        val chip = TextView(ctx).apply {
            text = label
            textSize = 12f
            typeface = headerFont
            setPadding(dp(14), dp(6), dp(14), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { if (idx < scopeSpecs.lastIndex) marginEnd = dp(8) }
        }
        AnimUtils.attachPressBounce(chip)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(chip, 1.05f, 20f, true)
        scopeChips[key] = chip
        scopeRow.addView(chip)
    }
    rootCard.addView(scopeRow)

    fun renderScopeChips() {
        scopeChips.forEach { (key, tv) ->
            val sel = key == activeScope
            tv.setTextColor(if (sel) Color.WHITE else Color.parseColor("#A1A1AA"))
            tv.background = if (sel) {
                obsidianPill(Color.parseColor("#E50914"), Color.parseColor("#66FFFFFF"))
            } else {
                obsidianPill(Color.parseColor("#16FFFFFF"), Color.parseColor("#24FFFFFF"))
            }
        }
    }
    renderScopeChips()

    // 4. Smart Discovery Zone (Recent Searches + Quick Trending Suggestions)
    val discoveryZone = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(4), 0, dp(6))
    }

    val recentSection = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(0, 0, 0, dp(10))
    }
    val recentHeaderRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0, 0, dp(6))
    }
    recentHeaderRow.addView(TextView(ctx).apply {
        text = trSearch("عمليات البحث الأخيرة", "Recherches récentes", "Recent Searches")
        setTextColor(Color.parseColor("#A1A1AA"))
        textSize = 11.5f
        typeface = headerFont
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    })
    val btnClearRecent = TextView(ctx).apply {
        text = trSearch("مسح", "Effacer", "Clear")
        setTextColor(Color.parseColor("#FF5C66"))
        textSize = 11.5f
        typeface = headerFont
    }
    recentHeaderRow.addView(btnClearRecent)
    recentSection.addView(recentHeaderRow)

    val recentScroll = android.widget.HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
    val recentChipsRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    recentScroll.addView(recentChipsRow)
    recentSection.addView(recentScroll)
    discoveryZone.addView(recentSection)

    // Quick Discovery Chips
    discoveryZone.addView(TextView(ctx).apply {
        text = trSearch("اقتراحات سريعة", "Suggestions populaires", "Quick Discovery")
        setTextColor(Color.parseColor("#A1A1AA"))
        textSize = 11.5f
        typeface = headerFont
        setPadding(0, 0, 0, dp(6))
    })
    val quickScroll = android.widget.HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false }
    val quickChipsRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    quickScroll.addView(quickChipsRow)
    discoveryZone.addView(quickScroll)
    rootCard.addView(discoveryZone)

    // 5. Status / Results Count Banner + Results Grid
    val tvStatus = TextView(ctx).apply {
        setTextColor(Color.parseColor("#A1A1AA"))
        textSize = 12f
        typeface = bodyFont
        gravity = Gravity.START
        visibility = View.GONE
        setPadding(dp(2), dp(4), dp(2), dp(6))
    }
    rootCard.addView(tvStatus)

    val resultsList = mutableListOf<VodItem>()
    val rvResults = RecyclerView(ctx).apply {
        layoutManager = GridLayoutManager(ctx, com.primeott.app.presentation.common.DeviceDisplayUtils.vodGridSpanCount(ctx))
        visibility = View.GONE
        clipToPadding = false
        overScrollMode = View.OVER_SCROLL_NEVER
        setPadding(0, dp(2), 0, dp(6))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (screenH * 0.46f).toInt()
        )
    }
    val resultsAdapter = VodGridAdapter(resultsList, isGrid = true) { vod ->
        saveRecentQuery(etQuery.text?.toString().orEmpty())
        dialog.dismiss()
        onSelectVod(vod)
    }
    rvResults.adapter = resultsAdapter
    rootCard.addView(rvResults)

    var searchJob: Job? = null

    fun triggerSearch(q: String) {
        val clean = q.trim()
        if (clean.length < 2) {
            spinner.visibility = View.GONE
            rvResults.visibility = View.GONE
            tvStatus.visibility = View.GONE
            discoveryZone.visibility = View.VISIBLE
            return
        }
        discoveryZone.visibility = View.GONE
        searchJob?.cancel()
        searchJob = scope.launch {
            spinner.visibility = View.VISIBLE
            val found = OttRepository.searchTmdbCatalog(clean, activeScope)
            spinner.visibility = View.GONE
            resultsList.clear()
            resultsList.addAll(found)
            resultsAdapter.notifyDataSetChanged()
            if (found.isNotEmpty()) {
                tvStatus.visibility = View.VISIBLE
                tvStatus.gravity = Gravity.START
                tvStatus.text = trSearch(
                    "تم العثور على ${found.size} نتيجة لـ «$clean»",
                    "${found.size} résultats pour « $clean »",
                    "${found.size} results for \"$clean\""
                )
                rvResults.visibility = View.VISIBLE
            } else {
                rvResults.visibility = View.GONE
                tvStatus.visibility = View.VISIBLE
                tvStatus.gravity = Gravity.CENTER
                tvStatus.text = trSearch(
                    "لا توجد نتائج لـ «$clean»",
                    "Aucun résultat pour « $clean »",
                    "No results found for \"$clean\""
                )
            }
        }
    }

    fun renderRecentChips() {
        val recents = loadRecentQueries()
        recentChipsRow.removeAllViews()
        if (recents.isEmpty()) {
            recentSection.visibility = View.GONE
            return
        }
        recentSection.visibility = View.VISIBLE
        recents.forEach { term ->
            val chip = TextView(ctx).apply {
                text = term
                setTextColor(Color.parseColor("#E5E7EB"))
                textSize = 12f
                typeface = bodyFont
                background = obsidianPill(Color.parseColor("#181920"), Color.parseColor("#2BFFFFFF"))
                setPadding(dp(12), dp(6), dp(12), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(7) }
                setOnClickListener {
                    etQuery.setText(term)
                    etQuery.setSelection(term.length)
                    triggerSearch(term)
                }
            }
            AnimUtils.attachPressBounce(chip)
            recentChipsRow.addView(chip)
        }
    }

    btnClearRecent.setOnClickListener {
        clearRecentQueries()
        renderRecentChips()
    }
    renderRecentChips()

    val trendingSuggestions = listOf("Dune", "Avatar", "Inception", "Breaking Bad", "Interstellar", "Stranger Things", "Batman", "Spider-Man")
    trendingSuggestions.forEach { suggestion ->
        val chip = TextView(ctx).apply {
            text = suggestion
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = headerFont
            background = obsidianPill(Color.parseColor("#22E50914"), Color.parseColor("#59E50914"))
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(7) }
            setOnClickListener {
                etQuery.setText(suggestion)
                etQuery.setSelection(suggestion.length)
                triggerSearch(suggestion)
            }
        }
        AnimUtils.attachPressBounce(chip)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(chip, 1.05f, 20f, true)
        quickChipsRow.addView(chip)
    }

    scopeChips.forEach { (key, tv) ->
        tv.setOnClickListener {
            if (activeScope != key) {
                activeScope = key
                renderScopeChips()
                val cur = etQuery.text?.toString()?.trim().orEmpty()
                if (cur.length >= 2) triggerSearch(cur)
            }
        }
    }

    // Bottom Action Row (Cancel + Search)
    val btnsRow = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        weightSum = 2f
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) }
    }

    val btnCancel = TextView(ctx).apply {
        text = ctx.getString(R.string.common_cancel)
        setTextColor(Color.parseColor("#E5E7EB"))
        textSize = 14f
        typeface = headerFont
        gravity = Gravity.CENTER
        background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeSecondaryBtnBg(d, 13f)
        layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(6) }
        setOnClickListener { dialog.dismiss() }
    }

    val btnSearchNow = TextView(ctx).apply {
        text = trSearch("بحث", "Rechercher", "Search")
        setTextColor(Color.WHITE)
        textSize = 14f
        typeface = headerFont
        gravity = Gravity.CENTER
        background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makePrimaryBtnBg(d, Color.parseColor("#E50914"), 13f)
        layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginStart = dp(6) }
        setOnClickListener {
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(etQuery.windowToken, 0)
            val q = etQuery.text?.toString().orEmpty()
            saveRecentQuery(q)
            renderRecentChips()
            triggerSearch(q)
        }
    }
    AnimUtils.attachPressBounce(btnCancel)
    AnimUtils.attachPressBounce(btnSearchNow)
    com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(btnCancel, 1.04f, 13f, true)
    com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(btnSearchNow, 1.04f, 13f, true)

    etQuery.doAfterTextChanged { text ->
        val q = text?.toString()?.trim().orEmpty()
        btnClearQuery.visibility = if (q.isNotEmpty()) View.VISIBLE else View.GONE
        if (q.length >= 2) {
            searchJob?.cancel()
            searchJob = scope.launch {
                delay(280L)
                triggerSearch(q)
            }
        } else {
            spinner.visibility = View.GONE
            rvResults.visibility = View.GONE
            tvStatus.visibility = View.GONE
            discoveryZone.visibility = View.VISIBLE
        }
    }

    etQuery.setOnEditorActionListener { _, actionId, event ->
        if (actionId == EditorInfo.IME_ACTION_SEARCH ||
            (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER)
        ) {
            btnSearchNow.performClick()
            true
        } else false
    }

    btnsRow.addView(btnCancel)
    btnsRow.addView(btnSearchNow)
    rootCard.addView(btnsRow)

    dialog.setContentView(rootCard)
    com.primeott.app.presentation.common.AppFontManager.applyToDialog(dialog, dialog.context)
    dialog.show()
    dialog.window?.setLayout(minOf((screenW * 0.93f).toInt(), dp(540)), ViewGroup.LayoutParams.WRAP_CONTENT)
    com.primeott.app.presentation.common.ReyzoPremiumPopups.animatePopupEntrance(rootCard)
    etQuery.requestFocus()
}

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private var autoSlideJob: Job? = null
    private var heroItems: List<VodItem> = emptyList()
    private var extraSectionsContainer: LinearLayout? = null
    private var lastUserSwipeTimeMs: Long = 0L
    private var homeCatalogLoaded: Boolean = false
    private var homeCatalogLoading: Boolean = false
    private var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentHomeBinding.bind(view)
        _binding = binding
        (activity as? MainActivity)?.attachBottomBarScrollBehavior(binding.homeOnlineScrollView)
        setupOfflineOverlay(binding)
        registerHomeNetworkCallback(binding)

        val ctx = requireContext()
        val d = resources.displayMetrics.density
        val sectionTitleTypeface = ResourcesCompat.getFont(requireContext(), R.font.product_sans_bold) ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)

        binding.tvRecentHeader.typeface = sectionTitleTypeface
        binding.tvFavoritesHeader.typeface = sectionTitleTypeface
        refreshAnnouncementBanner(binding)
        view.postDelayed({ _binding?.let { refreshAnnouncementBanner(it) } }, 1500L)

        binding.rvHomeChannels.layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
        binding.rvHomeSeries.layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
        binding.rvRecentWatched.layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
        binding.rvHomeFavorites.layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)

        if (OttRepository.getCachedHomeSectionsOrNull() == null) {
            binding.rvHomeChannels.adapter = PrimeSkeletonHelper.VodSkeletonAdapter(6, isGrid = false, isSeries = false)
            binding.rvHomeSeries.adapter = PrimeSkeletonHelper.VodSkeletonAdapter(6, isGrid = false, isSeries = false)
        }

        val parentLinear = binding.rvHomeSeries.parent as? LinearLayout
        binding.tvTrendingHeader.text = getString(R.string.home_trending)
        binding.tvTrendingHeader.typeface = sectionTitleTypeface
        binding.tvPopularMoviesHeader.text = getString(R.string.home_popular_movies)
        binding.tvPopularMoviesHeader.typeface = sectionTitleTypeface

        if (parentLinear != null && extraSectionsContainer == null) {
            extraSectionsContainer = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            parentLinear.addView(extraSectionsContainer)
        }

        // إعداد الـ Hero Banner مطابقاً لتصميم الكوفر المرجعي: بطاقة وسطى عريضة مع بطاقتين جانبيتين مستقيمتين وقريبتين
        val screenWidthDp = (resources.displayMetrics.widthPixels / d).toInt()
        val sidePeekDp = if (screenWidthDp >= 600) {
            ((screenWidthDp - 330) / 2).coerceAtLeast(48)
        } else {
            46
        }
        val sidePeekPadding = (sidePeekDp * d).toInt()
        binding.heroViewPager.layoutParams = binding.heroViewPager.layoutParams.apply {
            height = (408 * d).toInt()
        }
        binding.heroViewPager.apply {
            clipToPadding = false
            clipChildren = false
            offscreenPageLimit = 3
            setPadding(sidePeekPadding, (4 * d).toInt(), sidePeekPadding, (8 * d).toInt())
            (getChildAt(0) as? RecyclerView)?.apply {
                clipToPadding = false
                clipChildren = false
                overScrollMode = RecyclerView.OVER_SCROLL_NEVER
                // منع ScrollView العمودي من سرقة لمسة السحب الأفقي للبانر (سحب فوري وسلس بإصبع واحد)
                var downX = 0f
                var downY = 0f
                addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
                    override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                        when (e.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downX = e.x
                                downY = e.y
                                rv.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dx = abs(e.x - downX)
                                val dy = abs(e.y - downY)
                                if (dy > dx * 1.35f && dy > 14f * d) {
                                    rv.parent?.requestDisallowInterceptTouchEvent(false)
                                } else {
                                    rv.parent?.requestDisallowInterceptTouchEvent(true)
                                }
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                rv.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                        }
                        return false
                    }
                })
            }
            setPageTransformer { page, position ->
                val clamped = position.coerceIn(-1.5f, 1.5f)
                val absPos = abs(clamped)
                val focus = (1f - absPos.coerceAtMost(1f))

                page.pivotX = page.width * 0.5f
                page.pivotY = page.height * 0.5f

                // كوفر سابق وقادم مستقيم وأنيق بجوار البطاقة الوسطى تماماً مثل التصميم المرجعي
                page.rotation = 0f
                page.rotationY = 0f
                page.translationY = absPos * (6f * d)
                page.translationX = -clamped * (4f * d)

                page.scaleX = 0.94f + (focus * 0.06f)
                page.scaleY = 0.88f + (focus * 0.12f)
                page.alpha = (0.60f + focus * 0.40f).coerceIn(0.55f, 1f)
                page.translationZ = focus * (14f * d)
            }
            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageScrollStateChanged(state: Int) {
                    super.onPageScrollStateChanged(state)
                    if (state == ViewPager2.SCROLL_STATE_DRAGGING) {
                        lastUserSwipeTimeMs = System.currentTimeMillis()
                    }
                }

                override fun onPageScrolled(
                    position: Int,
                    positionOffset: Float,
                    positionOffsetPixels: Int
                ) {
                    super.onPageScrolled(position, positionOffset, positionOffsetPixels)
                    if (heroItems.size > 1 && positionOffset > 0.02f) {
                        val curVod = heroItems[position % heroItems.size]
                        val nextVod = heroItems[(position + 1) % heroItems.size]
                        val c1 = bannerColorCache[curVod.id]
                        val c2 = bannerColorCache[nextVod.id]
                        if (c1 != null && c2 != null) {
                            val blended = ColorUtils.blendARGB(c1, c2, positionOffset)
                            (activity as? MainActivity)?.setAmbientColorImmediateForHome(blended)
                        }
                    }
                }

                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    updateHeroFavoriteButtonIcon(binding)
                    syncHeroPosterAmbientColor(position)
                    preloadNeighborHeroColors(position)
                }
            })
        }

        AnimUtils.attachPressBounce(binding.btnWatchFeatured)
        AnimUtils.attachPressBounce(binding.btnHeroFavorite)

        // صف منصات البث بالشعارات الرسمية الأصلية (NETFLIX / HBO Max / Disney+ / Prime / Apple TV+ / ...)
        binding.rvStreamingPlatforms.layoutManager =
            LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
        binding.rvStreamingPlatforms.adapter = StreamingPlatformsRowAdapter(
            platforms = StreamingPlatformsCatalog.allPlatforms
        ) { platform ->
            startActivity(StreamingPlatformActivity.createIntent(ctx, platform.id))
        }

        binding.rvHomeAiForYou.layoutManager =
            LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)

        loadRecentHistorySection(binding)
        loadFavoritesSection(binding)
        loadAiForYouSection(binding, forceRefresh = false)

        val homeBrandTf = com.primeott.app.presentation.common.AppFontManager.getTypefaceByRes(
            ctx,
            com.primeott.app.R.font.reyzo_brand_display
        )
        listOf(binding.tvHomeBrandEy, binding.tvHomeBrandZo, binding.tvHomeBrandTv).forEach { tv ->
            tv.tag = com.primeott.app.presentation.common.AppFontManager.TAG_KEEP_CUSTOM_FONT
            tv.typeface = homeBrandTf
        }

        AnimUtils.attachPressBounce(binding.btnHomeReels)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
            binding.btnHomeReels, scaleOnFocus = 1.08f, cornerRadiusDp = 18f, makeFocusable = true
        )
        binding.btnHomeReels.setOnClickListener {
            val activeHero = if (heroItems.isNotEmpty()) heroItems[binding.heroViewPager.currentItem % heroItems.size] else null
            startActivity(com.primeott.app.presentation.reels.TrailersReelsActivity.createIntent(ctx, activeHero))
        }

        binding.btnRefreshAiForYou.setOnClickListener {
            loadAiForYouSection(binding, forceRefresh = true)
        }

        binding.recentHeaderRow.setOnClickListener {
            showWatchHistoryFullDialog()
        }
        binding.btnClearHistory.setOnClickListener {
            showWatchHistoryFullDialog()
        }
        binding.favHeaderRow.setOnClickListener {
            showFavoritesFullDialog()
        }
        binding.btnSeeAllFavorites.setOnClickListener {
            showFavoritesFullDialog()
        }

        binding.btnHomeSearch.setOnClickListener {
            showLuxurySearchDialog(ctx, viewLifecycleOwner.lifecycleScope, "ALL") { vod ->
                openVodDetail(vod)
            }
        }

        binding.btnSeeAllMovies.setOnClickListener {
            showSeeAllInfiniteDialog(getString(R.string.home_trending), false, "")
        }

        binding.btnSeeAllSeries.setOnClickListener {
            showSeeAllInfiniteDialog(getString(R.string.home_popular_movies), false, "")
        }

        loadHomeCatalog(binding)

        binding.btnWatchFeatured.setOnClickListener {
            if (heroItems.isNotEmpty()) {
                val realIdx = binding.heroViewPager.currentItem % heroItems.size
                openVodDetail(heroItems[realIdx])
            }
        }

        binding.btnHeroFavorite.setOnClickListener {
            if (heroItems.isNotEmpty()) {
                val realIdx = binding.heroViewPager.currentItem % heroItems.size
                val vod = heroItems[realIdx]
                val nowFav = OttRepository.toggleFavoriteVod(vod, requireContext())
                updateHeroFavoriteButtonIcon(binding)
                loadFavoritesSection(binding)
                val msg = if (nowFav) getString(R.string.fav_added) else getString(R.string.fav_removed)
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun preloadNeighborHeroColors(centerPos: Int) {
        if (heroItems.isEmpty() || !isAdded) return
        listOf(centerPos - 1, centerPos + 1).forEach { pos ->
            if (pos >= 0) {
                val vod = heroItems[pos % heroItems.size]
                if (!bannerColorCache.containsKey(vod.id) && vod.posterUrl.isNotEmpty()) {
                    Glide.with(this)
                        .asBitmap()
                        .load(optimizeCardPosterUrl(vod.posterUrl))
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .into(object : CustomTarget<Bitmap>(100, 150) {
                            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                                bannerColorCache[vod.id] = extractDominantBannerColor(resource)
                            }
                            override fun onLoadCleared(placeholder: Drawable?) {}
                        })
                }
            }
        }
    }

    private fun syncHeroPosterAmbientColor(pagerPos: Int) {
        if (heroItems.isEmpty() || !isAdded) return
        val vod = heroItems[pagerPos % heroItems.size]
        val posterUrl = vod.posterUrl
        if (posterUrl.isEmpty()) return

        bannerColorCache[vod.id]?.let { cached ->
            (activity as? MainActivity)?.updateAmbientColorFromHero(cached)
            return
        }

        Glide.with(this)
            .asBitmap()
            .load(optimizeCardPosterUrl(posterUrl))
            .diskCacheStrategy(DiskCacheStrategy.ALL)
            .into(object : CustomTarget<Bitmap>(120, 180) {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    if (!isAdded) return
                    val color = extractDominantBannerColor(resource)
                    bannerColorCache[vod.id] = color
                    val currentRealIdx = (_binding?.heroViewPager?.currentItem ?: 0) % heroItems.size.coerceAtLeast(1)
                    if (heroItems.getOrNull(currentRealIdx)?.id == vod.id) {
                        (activity as? MainActivity)?.updateAmbientColorFromHero(color)
                    }
                }

                override fun onLoadCleared(placeholder: Drawable?) {}
            })
    }

    private fun updateHeroFavoriteButtonIcon(binding: FragmentHomeBinding) {
        if (heroItems.isEmpty()) return
        val realIdx = binding.heroViewPager.currentItem % heroItems.size
        val vod = heroItems[realIdx]
        val isFav = OttRepository.isChannelFavorite(vod.id)
        binding.btnHeroFavorite.setImageResource(
            if (isFav) R.drawable.ic_mylist_check else R.drawable.ic_mylist_add
        )
        binding.btnHeroFavorite.setColorFilter(
            if (isFav) Color.parseColor("#FF2E3B") else Color.WHITE
        )
    }

    private fun addHomeRowSection(
        title: String,
        items: List<VodItem>,
        isSeries: Boolean,
        filterCode: String,
        targetContainer: ViewGroup? = extraSectionsContainer
    ) {
        if (items.isEmpty()) return
        val container = targetContainer ?: return
        val rowView = layoutInflater.inflate(R.layout.item_home_section_row, container, false)

        val tvTitle = rowView.findViewById<TextView>(R.id.tvSectionRowTitle)
        val btnSeeAll = rowView.findViewById<TextView>(R.id.btnSectionRowSeeAll)
        val rvRow = rowView.findViewById<RecyclerView>(R.id.rvSectionRowItems)

        tvTitle.text = title
        tvTitle.typeface = ResourcesCompat.getFont(requireContext(), R.font.product_sans_bold) ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
        btnSeeAll.text = getString(R.string.home_see_all)
        btnSeeAll.setOnClickListener {
            showSeeAllInfiniteDialog(title, isSeries, filterCode)
        }

        rvRow.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        rvRow.adapter = VodGridAdapter(items, isGrid = false) { vod -> openVodDetail(vod) }
        container.addView(rowView)
    }

    private fun showSeeAllInfiniteDialog(
        sectionTitle: String,
        isSeries: Boolean,
        filterCode: String,
        initialItems: List<VodItem>? = null
    ) {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val dialog = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = layoutInflater.inflate(R.layout.dialog_see_all_grid, null, false)
        root.setBackgroundResource(R.drawable.wt_bg_screen)

        val btnBack = root.findViewById<ImageView>(R.id.btnSeeAllBack)
        val tvHeader = root.findViewById<TextView>(R.id.tvSeeAllHeaderTitle)
        val tvCount = root.findViewById<TextView>(R.id.tvSeeAllSubtitleCount)
        val sortContainer = root.findViewById<LinearLayout>(R.id.seeAllSortContainer)
        val btnSortDefault = root.findViewById<TextView>(R.id.btnSeeAllSortDefault)
        val btnSortTopRated = root.findViewById<TextView>(R.id.btnSeeAllSortTopRated)
        val btnSortNewest = root.findViewById<TextView>(R.id.btnSeeAllSortNewest)
        val rv = root.findViewById<RecyclerView>(R.id.rvSeeAllGrid)

        val fontBold = com.primeott.app.presentation.common.AppFontManager.getBold(ctx)
        val fontReg = com.primeott.app.presentation.common.AppFontManager.getRegular(ctx)

        btnBack.setColorFilter(Color.WHITE)
        btnBack.setOnClickListener { dialog.dismiss() }
        tvHeader.text = sectionTitle
        tvHeader.typeface = fontBold

        sortContainer.background = GradientDrawable().apply {
            cornerRadius = 999f * d
            setColor(Color.parseColor("#B812131A"))
            setStroke(dp(1), Color.parseColor("#22FFFFFF"))
        }

        val allItems = mutableListOf<VodItem>()
        val originalFixed = initialItems?.distinctBy { it.id }
        var activeSort = "POPULAR" // "POPULAR" (Default) | "TOP_RATED" | "LATEST" (Newest)
        var currentPage = 1
        var isLoadingPage = false

        fun updateCountLabel() {
            val n = allItems.size
            val lang = SessionManager.getLanguage(ctx)
            tvCount.text = when (lang) {
                "ar" -> "$n عنوان"
                "fr" -> "$n titres"
                else -> "$n titles"
            }
        }

        val activeTabBg = {
            GradientDrawable().apply {
                cornerRadius = 999f * d
                setColor(Color.parseColor("#2A2D36"))
                setStroke(dp(1), Color.parseColor("#28FFFFFF"))
            }
        }
        fun updateSortTabsUi() {
            listOf(
                "POPULAR" to btnSortDefault,
                "TOP_RATED" to btnSortTopRated,
                "LATEST" to btnSortNewest
            ).forEach { (code, tv) ->
                val sel = code == activeSort
                tv.background = if (sel) activeTabBg() else null
                tv.setTextColor(if (sel) Color.WHITE else Color.parseColor("#8A92A6"))
                tv.typeface = if (sel) fontBold else fontReg
            }
        }

        val gridLayoutManager = GridLayoutManager(ctx, com.primeott.app.presentation.common.DeviceDisplayUtils.vodGridSpanCount(ctx))
        rv.layoutManager = gridLayoutManager
        val gridAdapter = VodGridAdapter(allItems, isGrid = true) { vod ->
            openVodDetail(vod)
        }
        rv.adapter = gridAdapter

        fun loadNextPage() {
            if (originalFixed != null) {
                val sorted = when (activeSort) {
                    "TOP_RATED" -> originalFixed.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
                    "LATEST" -> originalFixed.sortedByDescending { it.year.toIntOrNull() ?: 0 }
                    else -> originalFixed
                }
                allItems.clear()
                allItems.addAll(sorted)
                gridAdapter.notifyDataSetChanged()
                updateCountLabel()
                return
            }
            if (isLoadingPage) return
            isLoadingPage = true
            viewLifecycleOwner.lifecycleScope.launch {
                val newItems = OttRepository.fetchVodCatalogPage(isSeries, currentPage, filterCode, activeSort)
                if (newItems.isNotEmpty()) {
                    val existingIds = allItems.map { it.id }.toHashSet()
                    val fresh = newItems.filter { it.id !in existingIds }
                    if (fresh.isNotEmpty()) {
                        val startPos = allItems.size
                        allItems.addAll(fresh)
                        gridAdapter.notifyItemRangeInserted(startPos, fresh.size)
                        updateCountLabel()
                    }
                    currentPage++
                }
                isLoadingPage = false
            }
        }

        fun switchSort(nextSort: String) {
            if (activeSort == nextSort) return
            activeSort = nextSort
            updateSortTabsUi()
            if (originalFixed == null) {
                allItems.clear()
                gridAdapter.notifyDataSetChanged()
                currentPage = 1
                isLoadingPage = false
            }
            loadNextPage()
        }

        btnSortDefault.setOnClickListener { switchSort("POPULAR") }
        btnSortTopRated.setOnClickListener { switchSort("TOP_RATED") }
        btnSortNewest.setOnClickListener { switchSort("LATEST") }

        rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0 && originalFixed == null) {
                    val total = gridLayoutManager.itemCount
                    val lastVisible = gridLayoutManager.findLastVisibleItemPosition()
                    if (lastVisible >= total - 6) {
                        loadNextPage()
                    }
                }
            }
        })

        updateSortTabsUi()
        loadNextPage()
        dialog.setContentView(root)
        applyTrueFullscreenDialog(dialog, root)
        com.primeott.app.presentation.common.AppFontManager.applyToDialog(dialog, dialog.context)
        dialog.show()
    }

    private fun startHeroAutoSlider(binding: FragmentHomeBinding) {
        autoSlideJob?.cancel()
        autoSlideJob = viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                delay(4800L)
                val idleLongEnough = (System.currentTimeMillis() - lastUserSwipeTimeMs) > 3800L
                if (heroItems.size > 1 && idleLongEnough && binding.heroViewPager.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
                    binding.heroViewPager.setCurrentItem(binding.heroViewPager.currentItem + 1, true)
                }
            }
        }
    }

    private fun openVodDetail(vod: VodItem) {
        com.primeott.app.data.repository.PrimeVodExtractor.prefetchForVod(vod)
        com.primeott.app.presentation.common.NavTransitions.startActivitySlideForward(
            requireContext(),
            Intent(requireContext(), ContentDetailActivity::class.java).apply {
                putExtra(ContentDetailActivity.EXTRA_VOD, vod)
            }
        )
    }

    private fun openHistoryEntryDetail(entry: WatchHistoryEntry) {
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
        com.primeott.app.data.repository.PrimeVodExtractor.prefetchForVod(vod)
        com.primeott.app.presentation.common.NavTransitions.startActivitySlideForward(
            requireContext(),
            Intent(requireContext(), ContentDetailActivity::class.java).apply {
                putExtra(ContentDetailActivity.EXTRA_VOD, vod)
            }
        )
    }

    private fun loadRecentHistorySection(binding: FragmentHomeBinding) {
        viewLifecycleOwner.lifecycleScope.launch {
            val historyList = withContext(Dispatchers.IO) {
                SessionManager.getWatchHistoryList(requireContext())
                    .filter { it.positionMs > 1000L && it.durationMs > 0L }
            }

            if (historyList.isEmpty()) {
                binding.recentHeaderRow.visibility = View.GONE
                binding.rvRecentWatched.visibility = View.GONE
                return@launch
            }
            binding.recentHeaderRow.visibility = View.VISIBLE
            binding.rvRecentWatched.visibility = View.VISIBLE
            binding.rvRecentWatched.adapter = RecentLandscapeAdapter(
                items = historyList,
                onClick = { entry -> openHistoryEntryDetail(entry) },
                onRemoveRequest = { entry ->
                    showRemoveWatchHistoryPopup(
                        titleText = homeTr("إزالة من متابعة المشاهدة؟", "Retirer de Reprendre ?", "Remove from Continue Watching?"),
                        messageText = homeTr("إزالة «${entry.title}» من سجل المشاهدة؟", "Retirer « ${entry.title} » de votre historique ?", "Remove \"${entry.title}\" from your watch history?"),
                        confirmLabel = homeTr("إزالة", "Retirer", "Remove")
                    ) {
                        SessionManager.deleteWatchHistoryItems(requireContext(), setOf(entry.id))
                        _binding?.let { loadRecentHistorySection(it) }
                    }
                }
            )
        }
    }

    private fun showRemoveWatchHistoryPopup(
        titleText: String,
        messageText: String,
        confirmLabel: String = "Remove",
        onConfirm: () -> Unit
    ) {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val mediumFont = com.primeott.app.presentation.common.AppFontManager.getBold(ctx)
        val regularFont = com.primeott.app.presentation.common.AppFontManager.getRegular(ctx)

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(ctx)
            background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeObsidianCardBg(d, 22f, "#33FFFFFF")
            setPadding((22 * d).toInt(), (16 * d).toInt(), (22 * d).toInt(), (18 * d).toInt())
        }

        card.addView(View(ctx).apply {
            background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeAccentBar(d, Color.parseColor("#E50914"))
            layoutParams = LinearLayout.LayoutParams((46 * d).toInt(), (3 * d).toInt()).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = (12 * d).toInt()
            }
        })

        val tvTitle = TextView(ctx).apply {
            text = titleText
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = mediumFont
        }

        val tvMsg = TextView(ctx).apply {
            text = messageText
            setTextColor(Color.parseColor("#B4B8C5"))
            textSize = 13.5f
            typeface = regularFont
            setPadding(0, (8 * d).toInt(), 0, (20 * d).toInt())
        }

        val btnsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            weightSum = 2f
        }

        val btnCancel = TextView(ctx).apply {
            text = getString(R.string.common_cancel)
            setTextColor(Color.parseColor("#E5E7EB"))
            textSize = 14f
            typeface = mediumFont
            gravity = Gravity.CENTER
            background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeSecondaryBtnBg(d, 13f)
            layoutParams = LinearLayout.LayoutParams(0, (44 * d).toInt(), 1f).apply {
                marginEnd = (6 * d).toInt()
            }
            setOnClickListener { dialog.dismiss() }
        }

        val btnRemove = TextView(ctx).apply {
            text = confirmLabel
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = mediumFont
            gravity = Gravity.CENTER
            background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makePrimaryBtnBg(d, Color.parseColor("#E50914"), 13f)
            layoutParams = LinearLayout.LayoutParams(0, (44 * d).toInt(), 1f).apply {
                marginStart = (6 * d).toInt()
            }
            setOnClickListener {
                dialog.dismiss()
                onConfirm()
            }
        }

        btnsRow.addView(btnCancel)
        btnsRow.addView(btnRemove)
        card.addView(tvTitle)
        card.addView(tvMsg)
        card.addView(btnsRow)

        dialog.setContentView(card)
        com.primeott.app.presentation.common.AppFontManager.applyToDialog(dialog, dialog.context)
        dialog.show()
        val widthPx = (ctx.resources.displayMetrics.widthPixels * 0.86).toInt()
        dialog.window?.setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT)
        com.primeott.app.presentation.common.ReyzoPremiumPopups.animatePopupEntrance(card)
    }

    private fun showWatchHistoryFullDialog() {
        val ctx = requireContext()
        ContinueWatchingAndMyListPages.showContinueWatchingFullPage(
            ctx = ctx,
            onOpenEntry = { entry -> openHistoryEntryDetail(entry) },
            onDataChanged = { _binding?.let { loadRecentHistorySection(it) } }
        )
    }

    private var dismissedAnnouncementText: String = ""

    private fun refreshAnnouncementBanner(binding: FragmentHomeBinding) {
        val text = SessionManager.ANNOUNCEMENT_TEXT.trim()
        if (text.isNotEmpty() && text != dismissedAnnouncementText) {
            binding.tvHomeAnnouncementText.text = text
            binding.homeAnnouncementBar.visibility = View.VISIBLE
            binding.btnDismissAnnouncement.setOnClickListener {
                dismissedAnnouncementText = text
                binding.homeAnnouncementBar.visibility = View.GONE
            }
        } else {
            binding.homeAnnouncementBar.visibility = View.GONE
        }
    }

    private fun loadFavoritesSection(binding: FragmentHomeBinding) {
        viewLifecycleOwner.lifecycleScope.launch {
            val favList = withContext(Dispatchers.IO) {
                OttRepository.initFavorites(requireContext())
                SessionManager.getFavoriteVodList(requireContext())
            }
            if (favList.isEmpty()) {
                binding.favHeaderRow.visibility = View.GONE
                binding.rvHomeFavorites.visibility = View.GONE
                return@launch
            }
            binding.favHeaderRow.visibility = View.VISIBLE
            binding.rvHomeFavorites.visibility = View.VISIBLE
            binding.rvHomeFavorites.adapter = VodGridAdapter(favList, isGrid = false) { vod ->
                openVodDetail(vod)
            }
        }
    }

    private fun loadAiForYouSection(binding: FragmentHomeBinding, forceRefresh: Boolean) {
        if (!SessionManager.AI_ENABLED) {
            binding.aiForYouHeaderRow.visibility = View.GONE
            binding.rvHomeAiForYou.visibility = View.GONE
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val ctx = context ?: return@launch
            if (forceRefresh) {
                binding.btnRefreshAiForYou.alpha = 0.45f
            }
            val recs = com.primeott.app.data.repository.ReyzoAiRepository.fetchPersonalizedForYou(ctx, forceRefresh)
            binding.btnRefreshAiForYou.alpha = 1f
            if (!isAdded || recs.isEmpty()) {
                if (binding.rvHomeAiForYou.adapter == null) {
                    binding.aiForYouHeaderRow.visibility = View.GONE
                    binding.rvHomeAiForYou.visibility = View.GONE
                }
                return@launch
            }
            val vodList = recs.map { it.toVodItem() }
            binding.aiForYouHeaderRow.visibility = View.VISIBLE
            binding.rvHomeAiForYou.visibility = View.VISIBLE
            binding.rvHomeAiForYou.adapter = VodGridAdapter(vodList, isGrid = false) { vod ->
                openVodDetail(vod)
            }
        }
    }

    private fun showFavoritesFullDialog() {
        val ctx = requireContext()
        ContinueWatchingAndMyListPages.showMyListFullPage(
            ctx = ctx,
            onOpenVod = { vod -> openVodDetail(vod) },
            onDataChanged = { _binding?.let { loadFavoritesSection(it) } }
        )
    }

    private fun homeTr(ar: String, fr: String, en: String): String {
        val ctx = context ?: return en
        return when (SessionManager.getLanguage(ctx)) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }
    }

    private fun isNetworkOnline(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN))
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }

    private fun setupOfflineOverlay(binding: FragmentHomeBinding) {
        val ctx = requireContext()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val screenWidthDp = (resources.displayMetrics.widthPixels / d).toInt()
        if (screenWidthDp >= 540) {
            binding.homeOfflineCard.layoutParams =
                (binding.homeOfflineCard.layoutParams as LinearLayout.LayoutParams).apply {
                    width = dp(440)
                }
        }

        binding.tvOfflineStatusPill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor("#2BE50914"))
            setStroke(dp(1), Color.parseColor("#7CE50914"))
        }

        binding.homeOfflineCard.background = com.primeott.app.presentation.common.LiquidGlassDrawable(
            cornerRadiusPx = dp(26).toFloat(),
            style = com.primeott.app.presentation.common.LiquidGlassDrawable.Style.AUTH_SHEET,
            strokeWidthPx = (1.15f * d).coerceAtLeast(1.5f)
        )

        binding.homeOfflineIconPod.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(44).toFloat()
            colors = intArrayOf(
                Color.parseColor("#47E50914"),
                Color.parseColor("#1CE50914"),
                Color.parseColor("#14FFFFFF")
            )
            setStroke((1.1f * d).toInt().coerceAtLeast(2), Color.parseColor("#59FF525B"))
        }

        binding.offlineReadyPreviewBox.background = com.primeott.app.presentation.common.LiquidGlassDrawable(
            cornerRadiusPx = dp(16).toFloat(),
            style = com.primeott.app.presentation.common.LiquidGlassDrawable.Style.FROSTED_LIGHT,
            strokeWidthPx = (1.0f * d).coerceAtLeast(1.2f)
        )

        binding.btnOfflineGoDownloads.setBackgroundResource(R.drawable.bg_btn_watch_now_luxury)
        binding.btnOfflineRetry.background = com.primeott.app.presentation.common.LiquidGlassDrawable(
            cornerRadiusPx = dp(16).toFloat(),
            style = com.primeott.app.presentation.common.LiquidGlassDrawable.Style.FROSTED_LIGHT,
            strokeWidthPx = (1.05f * d).coerceAtLeast(1.3f)
        )

        AnimUtils.attachPressBounce(binding.btnOfflineGoDownloads)
        AnimUtils.attachPressBounce(binding.btnOfflineRetry)
        AnimUtils.attachPressBounce(binding.offlineReadyPreviewBox)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
            binding.btnOfflineGoDownloads, scaleOnFocus = 1.04f, cornerRadiusDp = 16f, makeFocusable = true
        )
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
            binding.btnOfflineRetry, scaleOnFocus = 1.04f, cornerRadiusDp = 16f, makeFocusable = true
        )
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
            binding.offlineReadyPreviewBox, scaleOnFocus = 1.03f, cornerRadiusDp = 16f, makeFocusable = true
        )

        val openDownloads: (View) -> Unit = {
            startActivity(com.primeott.app.presentation.downloads.DownloadsActivity.createIntent(requireContext()))
        }
        binding.btnOfflineGoDownloads.setOnClickListener(openDownloads)
        binding.offlineReadyPreviewBox.setOnClickListener(openDownloads)

        binding.btnOfflineRetry.setOnClickListener {
            if (isNetworkOnline(requireContext())) {
                hideOfflineOverlay(binding)
                loadHomeCatalog(binding, forceReload = true)
                loadAiForYouSection(binding, forceRefresh = false)
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    runCatching { OttRepository.syncWithCloudflare(SessionManager.getLanguage(requireContext())) }
                }
            } else {
                // Subtle feedback pulse when still offline
                binding.homeOfflineIconPod.animate()
                    .scaleX(0.90f).scaleY(0.90f).setDuration(90L)
                    .withEndAction {
                        binding.homeOfflineIconPod.animate()
                            .scaleX(1f).scaleY(1f).setDuration(180L).start()
                    }.start()
                Toast.makeText(
                    requireContext(),
                    homeTr(
                        "لا يوجد اتصال بالإنترنت بعد — يمكنك مشاهدة تحميلاتك الآن",
                        "Toujours hors ligne — profitez de vos téléchargements",
                        "Still offline — you can watch your Downloads anytime"
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun refreshOfflineOverlayContent(binding: FragmentHomeBinding) {
        val ctx = context ?: return
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        binding.tvOfflineStatusPill.text = homeTr("بدون إنترنت", "HORS LIGNE", "OFFLINE")
        binding.tvOfflineTitle.text = homeTr(
            "لا يوجد اتصال بالإنترنت",
            "Aucune connexion Internet",
            "No Internet Connection"
        )
        binding.tvOfflineGoDownloads.text = homeTr(
            "الذهاب إلى التحميلات",
            "Aller aux téléchargements",
            "Go to Downloads"
        )
        binding.tvOfflineRetry.text = homeTr(
            "إعادة المحاولة",
            "Réessayer",
            "Try Again"
        )

        viewLifecycleOwner.lifecycleScope.launch {
            val playable = withContext(Dispatchers.IO) {
                SessionManager.getDownloadedMovies(ctx)
                    .filter { com.primeott.app.presentation.player.MovieDownloadManager.isRecordPlayable(ctx, it) }
            }
            if (!isAdded || _binding == null) return@launch

            val count = playable.size
            if (count > 0) {
                val totalBytes = playable.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
                val sizeLabel = com.primeott.app.presentation.player.MovieDownloadManager.formatBytes(totalBytes)
                binding.tvOfflineSubtitle.text = homeTr(
                    "أنت الآن غير متصل بالإنترنت، لكن لديك $count عمل محمّل جاهز للمشاهدة فوراً بدون إنترنت.",
                    "Vous êtes hors ligne, mais $count titres téléchargés sont prêts à regarder sans connexion.",
                    "You are offline right now, but $count downloaded titles are ready to watch with no internet."
                )
                binding.offlineReadyPreviewBox.visibility = View.VISIBLE
                binding.tvOfflineReadyTitle.text = homeTr(
                    "$count جاهز للمشاهدة بدون إنترنت",
                    "$count prêt(s) hors ligne",
                    "$count Ready Offline"
                )
                binding.tvOfflineReadyMeta.text = homeTr(
                    "مساحة التحميلات: $sizeLabel • اضغط للفتح",
                    "Stockage : $sizeLabel • Appuyez pour ouvrir",
                    "Storage: $sizeLabel • Tap to open"
                )

                binding.offlinePostersStrip.removeAllViews()
                playable.take(3).forEachIndexed { idx, rec ->
                    val card = CardView(ctx).apply {
                        radius = dp(8).toFloat()
                        cardElevation = dp(4).toFloat()
                        setCardBackgroundColor(Color.parseColor("#181C26"))
                        layoutParams = LinearLayout.LayoutParams(dp(34), dp(48)).apply {
                            if (idx > 0) marginStart = -dp(10)
                        }
                    }
                    val iv = ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    val localFile = rec.localPosterPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }
                    val source: Any = if (localFile != null && localFile.exists() && localFile.length() > 1024L) {
                        localFile
                    } else {
                        rec.posterUrl
                    }
                    Glide.with(this@HomeFragment)
                        .load(source)
                        .onlyRetrieveFromCache(source is String)
                        .placeholder(R.drawable.ic_ui_download_cinema)
                        .error(R.drawable.ic_ui_download_cinema)
                        .into(iv)
                    card.addView(iv)
                    binding.offlinePostersStrip.addView(card)
                }
            } else {
                binding.tvOfflineSubtitle.text = homeTr(
                    "لا يوجد اتصال بالإنترنت حالياً. اذهب إلى صفحة التحميلات لمشاهدة أفلامك ومسلسلاتك المحفوظة أو أعد المحاولة لاحقاً.",
                    "Pas de connexion Internet. Ouvrez vos téléchargements pour regarder hors ligne ou réessayez.",
                    "You have no internet connection right now. Go to Downloads to watch saved movies & series offline."
                )
                binding.offlineReadyPreviewBox.visibility = View.GONE
            }
        }
    }

    private fun showOfflineOverlay(binding: FragmentHomeBinding) {
        refreshOfflineOverlayContent(binding)
        if (binding.homeOfflineOverlay.visibility != View.VISIBLE) {
            binding.homeOfflineOverlay.alpha = 0f
            binding.homeOfflineOverlay.visibility = View.VISIBLE
            binding.homeOfflineOverlay.animate().alpha(1f).setDuration(240L).start()
        }
        binding.homeOnlineScrollView.visibility = View.INVISIBLE
    }

    private fun hideOfflineOverlay(binding: FragmentHomeBinding) {
        binding.homeOnlineScrollView.visibility = View.VISIBLE
        if (binding.homeOfflineOverlay.visibility == View.VISIBLE) {
            binding.homeOfflineOverlay.animate()
                .alpha(0f)
                .setDuration(220L)
                .withEndAction {
                    _binding?.homeOfflineOverlay?.visibility = View.GONE
                    _binding?.homeOfflineOverlay?.alpha = 1f
                }.start()
        }
    }

    private fun applyHomeCatalogSectionsToUi(
        binding: FragmentHomeBinding,
        sections: com.primeott.app.data.repository.HomeCatalogSections
    ): Boolean {
        val mergedHero = (sections.heroItems + sections.trendingToday.take(8))
            .distinctBy { it.id }
            .filter { it.posterUrl.isNotEmpty() }

        val totalItems = mergedHero.size + sections.trendingToday.size + sections.popularMovies.size
        if (totalItems == 0) {
            showOfflineOverlay(binding)
            return false
        }

        homeCatalogLoaded = true
        heroItems = mergedHero

        if (heroItems.isNotEmpty()) {
            heroItems.take(6).forEach { vod ->
                if (OttRepository.getCachedHeroArtwork(vod.id) == null) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        OttRepository.fetchHeroArtwork(vod)
                    }
                }
            }
            binding.heroViewPager.adapter = HeroBannerAdapter(heroItems, viewLifecycleOwner.lifecycleScope) { vod ->
                openVodDetail(vod)
            }
            val midStart = (Int.MAX_VALUE / 2) - ((Int.MAX_VALUE / 2) % heroItems.size)
            binding.heroViewPager.setCurrentItem(midStart, false)
            updateHeroFavoriteButtonIcon(binding)
            syncHeroPosterAmbientColor(midStart)
            preloadNeighborHeroColors(midStart)
            startHeroAutoSlider(binding)
        }

        binding.rvHomeChannels.adapter = VodGridAdapter(sections.trendingToday, isGrid = false) { vod ->
            openVodDetail(vod)
        }

        binding.rvHomeSeries.adapter = VodGridAdapter(sections.popularMovies, isGrid = false) { vod ->
            openVodDetail(vod)
        }

        // 1) Top 10 على Reyzo مباشرة تحت صف منصات البث (بقائمة TMDB مخصصة + زر عرض الكل)
        binding.homeTop10Slot.removeAllViews()
        val ctxHome = context
        if (ctxHome != null) {
            val top10Source = sections.top10Today.ifEmpty {
                (sections.trendingToday.take(7) + sections.popularMovies.take(6)).distinctBy { it.id }.take(10)
            }
            if (top10Source.isNotEmpty()) {
                val top10PageTitle = when (SessionManager.getLanguage(ctxHome)) {
                    "ar" -> "الأكثر مشاهدة اليوم (Top 10)"
                    "fr" -> "Top 10 aujourd'hui"
                    else -> "Top 10 Today"
                }
                binding.homeTop10Slot.addView(
                    HomeShowcaseSections.buildTop10SectionView(
                        context = ctxHome,
                        items = top10Source,
                        onSeeAllClick = {
                            showSeeAllInfiniteDialog(top10PageTitle, false, "TRENDING", initialItems = top10Source)
                        }
                    ) { vod ->
                        openVodDetail(vod)
                    }
                )
            }
        }

        // 5) Popular Series مباشرة بعد Popular Movies
        binding.homePopularSeriesSlot.removeAllViews()
        addHomeRowSection(
            title = getString(R.string.home_popular_tv),
            items = sections.popularTvShows,
            isSeries = true,
            filterCode = "",
            targetContainer = binding.homePopularSeriesSlot
        )

        extraSectionsContainer?.removeAllViews()
        if (ctxHome != null) {
            // Award Winners & Nominees (Screenshot 2)
            if (sections.awardWinners.isNotEmpty()) {
                addHomeRowSection(
                    title = getString(R.string.home_award_winners),
                    items = sections.awardWinners,
                    isSeries = false,
                    filterCode = "TOP_MOVIE"
                )
            }
            // "We think you'll love this!" Cinematic Spotlight Cards (Screenshots 2 & 6)
            val spotlightSource = sections.featuredSpotlight.ifEmpty {
                (sections.topRatedTv.take(4) + sections.topRatedMovies.take(4)).distinctBy { it.id }
            }
            if (spotlightSource.isNotEmpty()) {
                extraSectionsContainer?.addView(
                    HomeShowcaseSections.buildWeThinkYoullLoveSectionView(
                        context = ctxHome,
                        items = spotlightSource,
                        scope = viewLifecycleOwner.lifecycleScope
                    ) { vod ->
                        openVodDetail(vod)
                    }
                )
            }
            val reelsSource = (sections.trendingToday + sections.popularMovies)
                .distinctBy { it.id }
                .take(10)
            if (reelsSource.isNotEmpty()) {
                extraSectionsContainer?.addView(
                    HomeShowcaseSections.buildReelsStripView(ctxHome, reelsSource) { vod ->
                        startActivity(com.primeott.app.presentation.reels.TrailersReelsActivity.createIntent(ctxHome, vod))
                    }
                )
            }
        }

        val comingSoonSlot = FrameLayout(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        extraSectionsContainer?.addView(comingSoonSlot)
        val preloadedUpcoming = OttRepository.getCachedComingSoonOrNull()
        if (preloadedUpcoming != null && ctxHome != null) {
            comingSoonSlot.addView(
                HomeShowcaseSections.buildComingSoonSectionView(ctxHome, preloadedUpcoming) { vod ->
                    openVodDetail(vod)
                }
            )
        } else {
            viewLifecycleOwner.lifecycleScope.launch {
                val upcoming = runCatching {
                    OttRepository.fetchVodCatalogPage(isSeries = false, page = 1, filterCode = "", sortMode = "UPCOMING")
                }.getOrDefault(emptyList())
                val c = context
                if (isAdded && c != null && upcoming.isNotEmpty()) {
                    comingSoonSlot.removeAllViews()
                    comingSoonSlot.addView(
                        HomeShowcaseSections.buildComingSoonSectionView(c, upcoming) { vod ->
                            openVodDetail(vod)
                        }
                    )
                }
            }
        }

        addHomeRowSection(getString(R.string.home_top_movies), sections.topRatedMovies, false, "TOP_MOVIE")
        addHomeRowSection(getString(R.string.home_top_tv), sections.topRatedTv, true, "TOP_TV")
        addHomeRowSection(getString(R.string.home_turkish), sections.turkishDrama, true, "TR")
        addHomeRowSection(getString(R.string.home_korean), sections.koreanDrama, true, "KR")
        addHomeRowSection(getString(R.string.home_action), sections.actionMovies, false, "ACTION")
        addHomeRowSection(getString(R.string.home_anime), sections.animeShows, true, "ANIME")
        addHomeRowSection(getString(R.string.home_scifi), sections.sciFiMovies, false, "SCIFI")
        addHomeRowSection(getString(R.string.home_docs), sections.documentaries, false, "DOC")
        return true
    }

    private fun loadHomeCatalog(binding: FragmentHomeBinding, forceReload: Boolean = false) {
        if (homeCatalogLoading) return
        if (homeCatalogLoaded && !forceReload) {
            hideOfflineOverlay(binding)
            return
        }
        val ctx = context ?: return

        // Synchronous Frame-1 bind when Splash already preloaded Home banners & sections!
        if (!forceReload) {
            val preloaded = OttRepository.getCachedHomeSectionsOrNull()
            if (preloaded != null) {
                hideOfflineOverlay(binding)
                applyHomeCatalogSectionsToUi(binding, preloaded)
                return
            }
        }

        if (!isNetworkOnline(ctx)) {
            showOfflineOverlay(binding)
            return
        }

        homeCatalogLoading = true
        hideOfflineOverlay(binding)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val sections = OttRepository.fetchHomeSections()
                if (!isAdded || _binding == null) return@launch
                applyHomeCatalogSectionsToUi(binding, sections)
            } catch (_: Exception) {
                if (isAdded && _binding != null && !homeCatalogLoaded) {
                    showOfflineOverlay(binding)
                }
            } finally {
                homeCatalogLoading = false
            }
        }
    }

    private fun registerHomeNetworkCallback(binding: FragmentHomeBinding) {
        val ctx = context ?: return
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return
        runCatching {
            val cb = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    view?.post {
                        val b = _binding ?: return@post
                        if (isAdded && b.homeOfflineOverlay.visibility == View.VISIBLE) {
                            hideOfflineOverlay(b)
                            loadHomeCatalog(b, forceReload = true)
                            loadAiForYouSection(b, forceRefresh = false)
                            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                runCatching { OttRepository.syncWithCloudflare(SessionManager.getLanguage(requireContext())) }
                            }
                        }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                cm.registerDefaultNetworkCallback(cb)
            } else {
                val req = android.net.NetworkRequest.Builder()
                    .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(req, cb)
            }
            networkCallback = cb
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            _binding?.let {
                refreshAnnouncementBanner(it)
                loadRecentHistorySection(it)
                loadFavoritesSection(it)
                updateHeroFavoriteButtonIcon(it)
                if (it.homeOfflineOverlay.visibility == View.VISIBLE) {
                    if (isNetworkOnline(requireContext())) {
                        hideOfflineOverlay(it)
                        loadHomeCatalog(it, forceReload = true)
                    } else {
                        refreshOfflineOverlayContent(it)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        _binding?.let {
            refreshAnnouncementBanner(it)
            loadRecentHistorySection(it)
            loadFavoritesSection(it)
            updateHeroFavoriteButtonIcon(it)
            if (it.homeOfflineOverlay.visibility == View.VISIBLE) {
                if (isNetworkOnline(requireContext())) {
                    hideOfflineOverlay(it)
                    loadHomeCatalog(it, forceReload = true)
                } else {
                    refreshOfflineOverlayContent(it)
                }
            } else if (!homeCatalogLoaded && !isNetworkOnline(requireContext())) {
                showOfflineOverlay(it)
            }
        }
    }

    fun scrollToTop() {
        _binding?.homeOnlineScrollView?.smoothScrollTo(0, 0)
    }

    override fun onDestroyView() {
        networkCallback?.let { cb ->
            runCatching {
                val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                cm?.unregisterNetworkCallback(cb)
            }
        }
        networkCallback = null
        autoSlideJob?.cancel()
        extraSectionsContainer = null
        _binding = null
        super.onDestroyView()
    }
}

class RecentLandscapeAdapter(
    private val items: List<WatchHistoryEntry>,
    private val isGridMode: Boolean = false,
    private val isSelectionMode: Boolean = false,
    private val selectedIds: Set<String> = emptySet(),
    private val onClick: (WatchHistoryEntry) -> Unit,
    private val onRemoveRequest: (WatchHistoryEntry) -> Unit = {}
) : RecyclerView.Adapter<RecentLandscapeAdapter.VH>() {

    class VH(
        val root: FrameLayout,
        val cardView: CardView,
        val ivThumb: ImageView,
        val tvTypePill: TextView,
        val btnRemoveQuick: FrameLayout,
        val selectBadge: TextView,
        val playCircleWrap: FrameLayout,
        val tvTitle: TextView,
        val tvRemainingMeta: TextView,
        val tvPercentBadge: TextView,
        val progressTrack: FrameLayout,
        val progressFillView: View
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val d = ctx.resources.displayMetrics.density
        val screenW = ctx.resources.displayMetrics.widthPixels
        val cardWidthPx = if (isGridMode) {
            (screenW - (38 * d).toInt()) / 2
        } else {
            (252 * d).toInt()
        }
        val cardHeightPx = if (isGridMode) {
            (cardWidthPx * 0.62f).toInt()
        } else {
            (146 * d).toInt()
        }
        val fontBold = com.primeott.app.presentation.common.AppFontManager.getBold(ctx)
        val fontReg = com.primeott.app.presentation.common.AppFontManager.getRegular(ctx)

        val outerWrap = FrameLayout(ctx).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = ViewGroup.MarginLayoutParams(cardWidthPx, cardHeightPx).apply {
                if (isGridMode) {
                    setMargins((5 * d).toInt(), (5 * d).toInt(), (5 * d).toInt(), (10 * d).toInt())
                } else {
                    marginEnd = (12 * d).toInt()
                }
            }
        }

        val card = CardView(ctx).apply {
            radius = 18f * d
            cardElevation = 8f * d
            setCardBackgroundColor(Color.parseColor("#111217"))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val frame = FrameLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Crisp 16:9 Cinema Backdrop
        val iv = ImageView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        // 2. Dual Cinematic Gradient Scrim (subtle top vignette + deep bottom obsidian shadow)
        val scrim = View(ctx).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#6B06070B"),
                    Color.parseColor("#1006070B"),
                    Color.parseColor("#BF07080D"),
                    Color.parseColor("#F706070B")
                )
            )
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 3. Subtle Obsidian Hairline Border around card
        val glassBorder = View(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = 18f * d
                setColor(Color.TRANSPARENT)
                setStroke((1f * d).toInt().coerceAtLeast(1), Color.parseColor("#2BFFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 4. Top-Start Obsidian Type Pill
        val tvTypePill = TextView(ctx).apply {
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 9.5f
            typeface = fontBold
            letterSpacing = 0.05f
            setPadding((9 * d).toInt(), (3 * d).toInt(), (9 * d).toInt(), (3 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 20f * d
                setColor(Color.parseColor("#BF0B0C10"))
                setStroke((0.8f * d).toInt().coerceAtLeast(1), Color.parseColor("#38FFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply {
                setMargins((10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt(), 0)
            }
        }

        // 5. Top-End Quick Dismiss Circular Vector Button
        val btnRemoveQuick = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#BF0B0C10"))
                setStroke((0.8f * d).toInt().coerceAtLeast(1), Color.parseColor("#38FFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(
                (26 * d).toInt(),
                (26 * d).toInt(),
                Gravity.TOP or Gravity.END
            ).apply {
                setMargins((10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt(), 0)
            }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_ui_close_x)
                setColorFilter(Color.parseColor("#E5E7EB"))
                layoutParams = FrameLayout.LayoutParams(
                    (11 * d).toInt(),
                    (11 * d).toInt(),
                    Gravity.CENTER
                )
            })
        }

        // 6. Selection Mode Badge
        val selBadge = TextView(ctx).apply {
            text = "✓"
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold
            gravity = Gravity.CENTER
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                (26 * d).toInt(),
                (26 * d).toInt(),
                Gravity.TOP or Gravity.END
            ).apply {
                setMargins((10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt(), 0)
            }
        }

        // 7. Centered Luxury Translucent Obsidian Play Circle (Netflix / HBO Max style)
        val playCircleWrap = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#B80B0C10"))
                setStroke((1.4f * d).toInt().coerceAtLeast(1), Color.parseColor("#99FFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(
                (44 * d).toInt(),
                (44 * d).toInt(),
                Gravity.CENTER
            ).apply {
                bottomMargin = (14 * d).toInt()
            }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_ui_play_filled)
                setColorFilter(Color.WHITE)
                layoutParams = FrameLayout.LayoutParams(
                    (19 * d).toInt(),
                    (19 * d).toInt(),
                    Gravity.CENTER
                ).apply {
                    marginStart = (2 * d).toInt()
                }
            })
        }

        // 8. Bottom Luxury Metadata HUD + Glowing Crimson Progress Bar
        val bottomOverlay = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((12 * d).toInt(), 0, (12 * d).toInt(), (11 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        val tvTitle = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = if (isGridMode) 12.5f else 14f
            typeface = fontBold
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setShadowLayer(4f, 0f, 1.5f, Color.parseColor("#CC000000"))
        }

        val metaRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (2 * d).toInt()
                bottomMargin = (7 * d).toInt()
            }
        }

        val tvRemainingMeta = TextView(ctx).apply {
            setTextColor(Color.parseColor("#D4D6DE"))
            textSize = 11f
            typeface = fontReg
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvPercentBadge = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 9.5f
            typeface = fontBold
            setPadding((6 * d).toInt(), (2 * d).toInt(), (6 * d).toInt(), (2 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#33E50914"))
                setStroke((0.8f * d).toInt().coerceAtLeast(1), Color.parseColor("#88E50914"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        metaRow.addView(tvRemainingMeta)
        metaRow.addView(tvPercentBadge)

        val progressTrack = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = 4f * d
                setColor(Color.parseColor("#3DFFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (4.2f * d).toInt().coerceAtLeast(4)
            )
        }

        val progressFill = View(ctx).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#0284C7"))
            ).apply {
                cornerRadius = 4f * d
            }
            layoutParams = FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START)
        }

        progressTrack.addView(progressFill)
        bottomOverlay.addView(tvTitle)
        bottomOverlay.addView(metaRow)
        bottomOverlay.addView(progressTrack)

        frame.addView(iv)
        frame.addView(scrim)
        frame.addView(playCircleWrap)
        frame.addView(tvTypePill)
        frame.addView(btnRemoveQuick)
        frame.addView(selBadge)
        frame.addView(bottomOverlay)
        frame.addView(glassBorder)
        card.addView(frame)
        outerWrap.addView(card)

        attachSnappyCardTouch(card)
        com.primeott.app.presentation.common.DeviceDisplayUtils.attachTvFocusEffect(
            view = card,
            scaleOnFocus = 1.04f,
            cornerRadiusDp = 18f,
            makeFocusable = true
        )
        return VH(
            root = outerWrap,
            cardView = card,
            ivThumb = iv,
            tvTypePill = tvTypePill,
            btnRemoveQuick = btnRemoveQuick,
            selectBadge = selBadge,
            playCircleWrap = playCircleWrap,
            tvTitle = tvTitle,
            tvRemainingMeta = tvRemainingMeta,
            tvPercentBadge = tvPercentBadge,
            progressTrack = progressTrack,
            progressFillView = progressFill
        )
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val ctx = holder.itemView.context
        val d = ctx.resources.displayMetrics.density
        val lang = SessionManager.getLanguage(ctx)
        val screenW = ctx.resources.displayMetrics.widthPixels
        val cardWidthPx = if (isGridMode) {
            (screenW - (38 * d).toInt()) / 2
        } else {
            (252 * d).toInt()
        }
        val trackInnerWidthPx = (cardWidthPx - (24 * d).toInt()).coerceAtLeast(1)

        holder.tvTitle.text = item.title

        // Top-Start type pill (Series vs Movie)
        holder.tvTypePill.text = if (item.isSeries) {
            when (lang) {
                "ar" -> "مسلسل"
                "fr" -> "SÉRIE"
                else -> "SERIES"
            }
        } else {
            when (lang) {
                "ar" -> "فيلم"
                "fr" -> "FILM"
                else -> "MOVIE"
            }
        }

        val thumbUrl = item.backdropUrl.ifEmpty { item.posterUrl }
        val placeholder = PrimeSkeletonHelper.createCardPlaceholderDrawable(ctx, PrimeSkeletonHelper.MediaSkeletonType.MOVIE)
        if (thumbUrl.isNotEmpty()) {
            Glide.with(ctx)
                .load(thumbUrl)
                .placeholder(placeholder)
                .dontAnimate()
                .centerCrop()
                .into(holder.ivThumb)
        } else {
            holder.ivThumb.setImageDrawable(placeholder)
        }

        val posMs = item.positionMs.coerceAtLeast(0L)
        val durMs = item.durationMs.coerceAtLeast(0L)
        val ratio = if (posMs > 0L && durMs > 0L) {
            (posMs.toFloat() / durMs.toFloat()).coerceIn(0.03f, 1.0f)
        } else {
            0.08f
        }
        val pct = (ratio * 100f).toInt().coerceIn(1, 99)

        val remainingMins = if (durMs > posMs) {
            ((durMs - posMs) / 60_000L).coerceAtLeast(1L)
        } else {
            0L
        }
        holder.tvRemainingMeta.text = when {
            remainingMins >= 60L -> {
                val hrs = remainingMins / 60L
                val mins = remainingMins % 60L
                when (lang) {
                    "ar" -> "متبقي ${hrs}س ${mins}د"
                    "fr" -> "${hrs}h ${mins}m restantes"
                    else -> "${hrs}h ${mins}m left"
                }
            }
            remainingMins > 0L -> when (lang) {
                "ar" -> "متبقي $remainingMins د"
                "fr" -> "$remainingMins min restantes"
                else -> "${remainingMins}m left"
            }
            else -> when (lang) {
                "ar" -> "متابعة المشاهدة"
                "fr" -> "Reprendre"
                else -> "Continue watching"
            }
        }
        holder.tvPercentBadge.text = "$pct%"

        holder.progressFillView.layoutParams = FrameLayout.LayoutParams(
            (trackInnerWidthPx * ratio).toInt().coerceAtLeast((6 * d).toInt()),
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.START
        )

        if (isSelectionMode) {
            val isSelected = selectedIds.contains(item.id)
            holder.selectBadge.visibility = View.VISIBLE
            holder.btnRemoveQuick.visibility = View.GONE
            holder.playCircleWrap.visibility = View.GONE
            holder.selectBadge.text = if (isSelected) "✓" else ""
            holder.selectBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isSelected) Color.parseColor("#E50914") else Color.parseColor("#880E1017"))
                setStroke((1.5f * d).toInt(), Color.WHITE)
            }
            holder.ivThumb.alpha = if (isSelected) 0.65f else 1.0f
        } else {
            holder.selectBadge.visibility = View.GONE
            holder.btnRemoveQuick.visibility = View.VISIBLE
            holder.playCircleWrap.visibility = View.VISIBLE
            holder.ivThumb.alpha = 1.0f
        }

        holder.cardView.setOnClickListener { onClick(item) }
        holder.cardView.setOnLongClickListener {
            onRemoveRequest(item)
            true
        }
        holder.btnRemoveQuick.setOnClickListener {
            onRemoveRequest(item)
        }
    }
}

class HeroBannerAdapter(
    private val items: List<VodItem>,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val onClick: (VodItem) -> Unit
) : RecyclerView.Adapter<HeroBannerAdapter.VH>() {

    class VH(val binding: ItemHeroBannerBinding) : RecyclerView.ViewHolder(binding.root) {
        var boundVodId: String = ""
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemHeroBannerBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        attachSnappyCardTouch(binding.root)
        return VH(binding)
    }

    override fun getItemCount(): Int = if (items.isEmpty()) 0 else Int.MAX_VALUE

    override fun onBindViewHolder(holder: VH, position: Int) {
        if (items.isEmpty()) return
        val item = items[position % items.size]
        val ctx = holder.itemView.context
        holder.boundVodId = item.id

        holder.binding.tvHeroTitle.text = item.title
        holder.binding.tvHeroRating.text = item.rating
        holder.binding.tvHeroYear.text = item.year
        val heroNewLabel = com.primeott.app.presentation.common.ContentBadgeHelper.resolveCardNewBadge(ctx, item)
        if (!heroNewLabel.isNullOrBlank()) {
            holder.binding.tvHeroNewBadge.text = heroNewLabel
            holder.binding.tvHeroNewBadge.typeface = com.primeott.app.presentation.common.AppFontManager.getBold(ctx)
            holder.binding.tvHeroNewBadge.visibility = View.VISIBLE
        } else {
            holder.binding.tvHeroNewBadge.visibility = View.GONE
        }

        val placeholder = PrimeSkeletonHelper.createCardPlaceholderDrawable(
            ctx,
            if (item.isSeries) PrimeSkeletonHelper.MediaSkeletonType.SERIES
            else PrimeSkeletonHelper.MediaSkeletonType.MOVIE
        )

        fun applyArtwork(art: com.primeott.app.data.repository.HeroArtwork) {
            if (holder.boundVodId != item.id) return
            val posterToShow = art.cleanPosterUrl.ifEmpty { item.posterUrl }
            if (posterToShow.isNotEmpty()) {
                Glide.with(ctx)
                    .load(posterToShow)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .placeholder(placeholder)
                    .error(placeholder)
                    .dontAnimate()
                    .centerCrop()
                    .into(holder.binding.ivHeroPoster)
            }
            if (art.logoUrl.isNotEmpty()) {
                holder.binding.ivHeroLogo.visibility = View.VISIBLE
                holder.binding.tvHeroTitle.visibility = View.GONE
                Glide.with(ctx)
                    .load(art.logoUrl)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .dontAnimate()
                    .listener(object : com.bumptech.glide.request.RequestListener<Drawable> {
                        override fun onLoadFailed(
                            e: com.bumptech.glide.load.engine.GlideException?,
                            model: Any?,
                            target: com.bumptech.glide.request.target.Target<Drawable>,
                            isFirstResource: Boolean
                        ): Boolean {
                            if (holder.boundVodId == item.id) {
                                holder.binding.ivHeroLogo.visibility = View.GONE
                                holder.binding.tvHeroTitle.visibility = View.VISIBLE
                            }
                            return false
                        }

                        override fun onResourceReady(
                            resource: Drawable,
                            model: Any,
                            target: com.bumptech.glide.request.target.Target<Drawable>?,
                            dataSource: com.bumptech.glide.load.DataSource,
                            isFirstResource: Boolean
                        ): Boolean = false
                    })
                    .fitCenter()
                    .into(holder.binding.ivHeroLogo)
            } else {
                holder.binding.ivHeroLogo.visibility = View.GONE
                holder.binding.tvHeroTitle.visibility = View.VISIBLE
            }
        }

        val cachedArt = OttRepository.getCachedHeroArtwork(item.id)
        if (cachedArt != null) {
            applyArtwork(cachedArt)
        } else {
            // Immediate placeholder/poster & fallback title while official TMDB logo resolves in milliseconds
            holder.binding.ivHeroLogo.visibility = View.GONE
            holder.binding.tvHeroTitle.visibility = View.VISIBLE
            if (item.posterUrl.isNotEmpty()) {
                Glide.with(ctx)
                    .load(item.posterUrl)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .placeholder(placeholder)
                    .error(placeholder)
                    .dontAnimate()
                    .centerCrop()
                    .into(holder.binding.ivHeroPoster)
            } else {
                holder.binding.ivHeroPoster.setImageDrawable(placeholder)
            }
            scope.launch {
                val art = OttRepository.fetchHeroArtwork(item)
                if (holder.boundVodId == item.id && (art.logoUrl.isNotEmpty() || art.cleanPosterUrl.isNotEmpty())) {
                    applyArtwork(art)
                }
            }
        }
        holder.binding.root.setOnClickListener { onClick(item) }
    }
}

class VodFragment : Fragment() {
    companion object {
        fun newInstance(isSeries: Boolean) = VodFragment().apply {
            arguments = Bundle().apply { putBoolean("IS_SERIES", isSeries) }
        }
    }

    private val catalogList = mutableListOf<VodItem>()
    private var currentPage = 1
    private var isLoadingMore = false
    private var selectedSortMode = "POPULAR"
    private var selectedGenreCode = "ALL"
    private var selectedYearCode = "ALL"
    private var selectedLanguageCode = "ALL"
    private val usedInitialPages = mutableSetOf<Int>()

    private var vodMaintenanceOverlay: com.primeott.app.presentation.common.SectionMaintenanceOverlay? = null
    private var innerVodView: View? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val wrapper = FrameLayout(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val content = inflater.inflate(R.layout.fragment_vod_grid, wrapper, false)
        innerVodView = content
        wrapper.addView(content)
        return wrapper
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val content = innerVodView ?: view
        val binding = FragmentVodGridBinding.bind(content)
        val isSeries = arguments?.getBoolean("IS_SERIES") ?: false
        val tabTag = if (isSeries) "SERIES" else "MOVIES"
        val ctx = requireContext()

        if (view is ViewGroup) {
            vodMaintenanceOverlay = com.primeott.app.presentation.common.SectionMaintenanceOverlay(
                context = ctx,
                sectionKey = if (isSeries) SessionManager.SECTION_SERIES else SessionManager.SECTION_MOVIES,
                bottomClearanceDp = 92,
                showBackButton = false
            ).also { it.attachTo(view) }
        }

        val vodLang = SessionManager.getLanguage(ctx)
        fun vodTr(ar: String, fr: String, en: String): String = when (vodLang) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }

        binding.tvSectionHeader.text = buildTwoToneHeaderTitle(
            getString(if (isSeries) R.string.lib_series else R.string.lib_movies)
        )

        val gridLayoutManager = GridLayoutManager(ctx, com.primeott.app.presentation.common.DeviceDisplayUtils.vodGridSpanCount(ctx))
        binding.rvVodGrid.layoutManager = gridLayoutManager
        binding.rvVodGrid.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) {
                val targetSpan = com.primeott.app.presentation.common.DeviceDisplayUtils.vodGridSpanCount(ctx)
                if (gridLayoutManager.spanCount != targetSpan) {
                    gridLayoutManager.spanCount = targetSpan
                }
            }
        }

        val gridAdapter = VodGridAdapter(catalogList, isGrid = true) { vod ->
            com.primeott.app.data.repository.PrimeVodExtractor.prefetchForVod(vod)
            com.primeott.app.presentation.common.NavTransitions.startActivitySlideForward(
                ctx,
                Intent(ctx, ContentDetailActivity::class.java).apply {
                    putExtra(ContentDetailActivity.EXTRA_VOD, vod)
                }
            )
        }
        binding.rvVodGrid.adapter = gridAdapter
        (activity as? MainActivity)?.attachBottomBarScrollBehavior(binding.rvVodGrid)

        fun syncFirstItemAmbientColor(firstItem: VodItem?) {
            val vod = firstItem ?: return
            if (!isAdded || vod.posterUrl.isEmpty()) return

            bannerColorCache[vod.id]?.let { cached ->
                (activity as? MainActivity)?.updateAmbientColorForTab(tabTag, cached)
                return
            }

            Glide.with(this)
                .asBitmap()
                .load(optimizeCardPosterUrl(vod.posterUrl))
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .into(object : CustomTarget<Bitmap>(120, 180) {
                    override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                        if (!isAdded) return
                        val color = extractDominantBannerColor(resource)
                        bannerColorCache[vod.id] = color
                        if (catalogList.firstOrNull()?.id == vod.id) {
                            (activity as? MainActivity)?.updateAmbientColorForTab(tabTag, color)
                        }
                    }

                    override fun onLoadCleared(placeholder: Drawable?) {}
                })
        }

        fun reloadCatalogFromFirstPage() {
            isLoadingMore = true
            catalogList.clear()
            usedInitialPages.clear()
            gridAdapter.resetAnimationTracking()

            if (selectedGenreCode == "FAVORITES") {
                binding.rvVodGrid.adapter = gridAdapter
                val favItems = SessionManager.getFavoriteVodList(ctx).filter { it.isSeries == isSeries }
                if (favItems.isNotEmpty()) {
                    catalogList.addAll(favItems)
                    gridAdapter.notifyItemRangeInserted(0, favItems.size)
                    syncFirstItemAmbientColor(favItems.firstOrNull())
                } else {
                    Toast.makeText(ctx, getString(R.string.fav_empty_list), Toast.LENGTH_SHORT).show()
                }
                isLoadingMore = false
                return
            }

            binding.rvVodGrid.adapter = PrimeSkeletonHelper.VodSkeletonAdapter(
                itemCountToShow = 12,
                isGrid = true,
                isSeries = isSeries
            )

            viewLifecycleOwner.lifecycleScope.launch {
                usedInitialPages.add(1)
                val firstPageItems = withContext(Dispatchers.IO) {
                    OttRepository.fetchVodCatalogPage(
                        isSeries = isSeries,
                        page = 1,
                        filterCode = selectedGenreCode,
                        sortMode = selectedSortMode,
                        yearCode = selectedYearCode,
                        languageCode = selectedLanguageCode
                    )
                }

                binding.rvVodGrid.adapter = gridAdapter
                if (firstPageItems.isNotEmpty()) {
                    catalogList.addAll(firstPageItems)
                    gridAdapter.notifyItemRangeInserted(0, firstPageItems.size)
                    currentPage = 2
                    syncFirstItemAmbientColor(firstPageItems.firstOrNull())
                }
                isLoadingMore = false

                val bonusPage = 2
                if (firstPageItems.isNotEmpty() && usedInitialPages.add(bonusPage)) {
                    val bonusItems = withContext(Dispatchers.IO) {
                        OttRepository.fetchVodCatalogPage(
                            isSeries = isSeries,
                            page = bonusPage,
                            filterCode = selectedGenreCode,
                            sortMode = selectedSortMode,
                            yearCode = selectedYearCode,
                            languageCode = selectedLanguageCode
                        )
                    }.filter { b -> catalogList.none { it.id == b.id } }

                    if (bonusItems.isNotEmpty()) {
                        val insertStart = catalogList.size
                        catalogList.addAll(bonusItems)
                        gridAdapter.notifyItemRangeInserted(insertStart, bonusItems.size)
                    }
                }
            }
        }

        fun loadNextCatalogPage() {
            if (isLoadingMore || selectedGenreCode == "FAVORITES") return
            isLoadingMore = true
            while (usedInitialPages.contains(currentPage)) {
                currentPage++
            }
            val pageToFetch = currentPage
            usedInitialPages.add(pageToFetch)

            viewLifecycleOwner.lifecycleScope.launch {
                val pageItems = OttRepository.fetchVodCatalogPage(
                    isSeries = isSeries,
                    page = pageToFetch,
                    filterCode = selectedGenreCode,
                    sortMode = selectedSortMode,
                    yearCode = selectedYearCode,
                    languageCode = selectedLanguageCode
                ).filter { newItem -> catalogList.none { it.id == newItem.id } }

                if (pageItems.isNotEmpty()) {
                    val start = catalogList.size
                    catalogList.addAll(pageItems)
                    gridAdapter.notifyItemRangeInserted(start, pageItems.size)
                    currentPage = pageToFetch + 1
                }
                isLoadingMore = false
            }
        }

        val favChipTitle = getString(R.string.profile_stat_favorites)
        val genres = if (isSeries) {
            listOf(
                "ALL" to vodTr("الكل", "Tout", "All"),
                "FAVORITES" to favChipTitle,
                "10759" to vodTr("أكشن ومغامرة", "Action & Aventure", "Action & Adventure"),
                "16" to vodTr("أنيميشن", "Animation", "Animation"),
                "35" to vodTr("كوميديا", "Comédie", "Comedy"),
                "80" to vodTr("جريمة", "Policier", "Crime"),
                "18" to vodTr("دراما", "Drame", "Drama"),
                "9648" to vodTr("غموض", "Mystère", "Mystery"),
                "10765" to vodTr("خيال علمي", "Sci-Fi & Fantastique", "Sci-Fi & Fantasy"),
                "10751" to vodTr("عائلي", "Famille", "Family"),
                "99" to vodTr("وثائقي", "Documentaire", "Documentary"),
                "TR" to vodTr("تركي", "Turc", "Turkish"),
                "KR" to vodTr("كوري", "Coréen", "Korean")
            )
        } else {
            listOf(
                "ALL" to vodTr("الكل", "Tout", "All"),
                "FAVORITES" to favChipTitle,
                "28" to vodTr("أكشن", "Action", "Action"),
                "12" to vodTr("مغامرة", "Aventure", "Adventure"),
                "16" to vodTr("أنيميشن", "Animation", "Animation"),
                "35" to vodTr("كوميديا", "Comédie", "Comedy"),
                "80" to vodTr("جريمة", "Policier", "Crime"),
                "18" to vodTr("دراما", "Drame", "Drama"),
                "14" to vodTr("فانتازيا", "Fantastique", "Fantasy"),
                "27" to vodTr("رعب", "Horreur", "Horror"),
                "9648" to vodTr("غموض", "Mystère", "Mystery"),
                "10749" to vodTr("رومانسي", "Romance", "Romance"),
                "878" to vodTr("خيال علمي", "Science-Fiction", "Sci-Fi"),
                "53" to vodTr("إثارة", "Thriller", "Thriller"),
                "TR" to vodTr("تركي", "Turc", "Turkish"),
                "KR" to vodTr("كوري", "Coréen", "Korean")
            )
        }

        val sortOptions = if (isSeries) {
            listOf(
                "POPULAR" to vodTr("الأكثر شعبية", "Populaires", "Popular"),
                "TRENDING" to vodTr("الرائج الآن", "Tendances", "Trending"),
                "TOP_RATED" to vodTr("الأعلى تقييماً", "Mieux notées", "Top Rated"),
                "LATEST" to vodTr("الأحدث", "Nouveautés", "Latest"),
                "UPCOMING" to vodTr("يُعرض حالياً", "En cours", "On The Air")
            )
        } else {
            listOf(
                "POPULAR" to vodTr("الأكثر شعبية", "Populaires", "Popular"),
                "TRENDING" to vodTr("الرائج الآن", "Tendances", "Trending"),
                "TOP_RATED" to vodTr("الأعلى تقييماً", "Mieux notés", "Top Rated"),
                "LATEST" to vodTr("الأحدث", "Nouveautés", "Latest"),
                "UPCOMING" to vodTr("قادم قريباً", "À venir", "Upcoming")
            )
        }

        fun syncSortLabel() {
            val fState = StreamingProFilters.FilterState(
                sortMode = selectedSortMode,
                genreId = if (selectedGenreCode == "FAVORITES") "ALL" else selectedGenreCode,
                yearCode = selectedYearCode,
                languageCode = selectedLanguageCode
            )
            var activeCount = fState.refinementCount()
            if (selectedSortMode != "POPULAR") activeCount++
            val baseLabel = vodTr("الفلاتر", "Filtres", "Filters")
            binding.tvOrderFilterLabel.text = if (activeCount > 0) "$baseLabel • $activeCount" else baseLabel
        }

        // Item 19: Keep Library clean (Netflix/HBO style) — hide exposed filter strips;
        // Popular / Trending / Top Rated / Latest / Genre / Year / Language live inside the top Filters modal next to Search.
        fun renderVodProFilters() {
            binding.vodProFiltersContainer.visibility = View.GONE
            binding.vodProFiltersContainer.removeAllViews()
            syncSortLabel()
        }

        binding.rvGenreChips.layoutManager =
            LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
        binding.rvGenreChips.adapter = GenreChipsAdapter(genres, selectedGenreCode) { code ->
            selectedGenreCode = code
            renderVodProFilters()
            reloadCatalogFromFirstPage()
        }

        syncSortLabel()
        renderVodProFilters()

        binding.btnOrderFilter.setOnClickListener {
            val curState = StreamingProFilters.FilterState(
                sortMode = selectedSortMode,
                genreId = if (selectedGenreCode == "FAVORITES") "ALL" else selectedGenreCode,
                yearCode = selectedYearCode,
                languageCode = selectedLanguageCode
            )
            StreamingProFilters.showUnifiedFiltersModal(
                ctx = ctx,
                isSeries = isSeries,
                currentState = curState,
                extraSortOptions = sortOptions,
                accentColor = Color.parseColor("#E50914")
            ) { newState ->
                selectedSortMode = newState.sortMode
                selectedGenreCode = newState.genreId
                selectedYearCode = newState.yearCode
                selectedLanguageCode = newState.languageCode
                binding.rvGenreChips.adapter = GenreChipsAdapter(genres, selectedGenreCode) { code ->
                    selectedGenreCode = code
                    renderVodProFilters()
                    reloadCatalogFromFirstPage()
                }
                syncSortLabel()
                renderVodProFilters()
                reloadCatalogFromFirstPage()
            }
        }

        binding.btnVodSearch.setOnClickListener {
            showLuxurySearchDialog(
                ctx = ctx,
                scope = viewLifecycleOwner.lifecycleScope,
                filterType = if (isSeries) "SERIES" else "MOVIES"
            ) { vod ->
                com.primeott.app.data.repository.PrimeVodExtractor.prefetchForVod(vod)
                com.primeott.app.presentation.common.NavTransitions.startActivitySlideForward(
                    ctx,
                    Intent(ctx, ContentDetailActivity::class.java).apply {
                        putExtra(ContentDetailActivity.EXTRA_VOD, vod)
                    }
                )
            }
        }

        binding.rvVodGrid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0) {
                    val total = gridLayoutManager.itemCount
                    val lastVisible = gridLayoutManager.findLastVisibleItemPosition()
                    if (lastVisible >= total - 6) {
                        loadNextCatalogPage()
                    }
                }
            }
        })

        if (catalogList.isEmpty()) {
            reloadCatalogFromFirstPage()
        } else {
            syncFirstItemAmbientColor(catalogList.firstOrNull())
        }
    }

    private fun showOrderFilterPopupWindow(
        anchor: View,
        options: List<Pair<String, String>>,
        currentCode: String,
        onSelect: (String, String) -> Unit
    ) {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        val itemFont = com.primeott.app.presentation.common.AppFontManager.getBold(ctx)

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(ctx)
            background = com.primeott.app.presentation.common.ReyzoPremiumPopups.makeObsidianCardBg(d, 16f, "#38FFFFFF")
            setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt())
        }

        val popupWidth = (205 * d).toInt()
        val popup = PopupWindow(
            container,
            popupWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            isOutsideTouchable = true
            elevation = 20f * d
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        options.forEach { (code, label) ->
            val isSel = (code == currentCode)
            val tvItem = TextView(ctx).apply {
                text = label
                textSize = 13f
                typeface = itemFont
                setTextColor(if (isSel) Color.WHITE else Color.parseColor("#D4D6DE"))
                background = if (isSel) {
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 10f * d
                        setColor(Color.parseColor("#3BE50914"))
                        setStroke((1 * d).toInt(), Color.parseColor("#A6E50914"))
                    }
                } else null
                setPadding((12 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (10 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (3 * d).toInt()
                }
                setOnClickListener {
                    popup.dismiss()
                    onSelect(code, label)
                }
            }
            container.addView(tvItem)
        }

        popup.showAsDropDown(anchor, 0, (6 * d).toInt(), Gravity.END)
    }

    override fun onResume() {
        super.onResume()
        if (!isHidden) vodMaintenanceOverlay?.refresh()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) vodMaintenanceOverlay?.refresh()
    }

    fun scrollToTop() {
        val rv = (innerVodView ?: view)?.findViewById<RecyclerView>(R.id.rvVodGrid)
        rv?.smoothScrollToPosition(0)
    }

    override fun onDestroyView() {
        vodMaintenanceOverlay?.detach()
        vodMaintenanceOverlay = null
        innerVodView = null
        super.onDestroyView()
    }
}

class GenreChipsAdapter(
    private val items: List<Pair<String, String>>,
    private var selectedCode: String,
    private val onSelectGenre: (String) -> Unit
) : RecyclerView.Adapter<GenreChipsAdapter.VH>() {

    class VH(
        val chipContainer: View,
        val dotIndicator: View,
        val ivIcon: ImageView,
        val tvChip: TextView
    ) : RecyclerView.ViewHolder(chipContainer)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_genre_chip, parent, false)
        val dot = view.findViewById<View>(R.id.vChipDot)
        val icon = view.findViewById<ImageView>(R.id.ivChipIcon)
        val tv = view.findViewById<TextView>(R.id.tvChipLabel)
        return VH(view, dot, icon, tv)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (code, label) = items[position]
        val isSelected = (code == selectedCode)
        val isFavChip = (code == "FAVORITES")
        val d = holder.itemView.context.resources.displayMetrics.density

        holder.tvChip.text = label
        holder.chipContainer.isSelected = isSelected

        if (isFavChip) {
            holder.ivIcon.visibility = View.VISIBLE
            holder.ivIcon.setImageResource(R.drawable.ic_ui_mylist)
            holder.ivIcon.setColorFilter(if (isSelected) Color.WHITE else Color.parseColor("#FF3B47"))
        } else {
            holder.ivIcon.visibility = View.GONE
        }

        if (isSelected) {
            holder.dotIndicator.visibility = if (isFavChip) View.GONE else View.VISIBLE
            holder.tvChip.setTextColor(Color.WHITE)
            holder.chipContainer.elevation = 6f * d
            holder.chipContainer.animate()
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(180L)
                .setInterpolator(OvershootInterpolator(1.2f))
                .start()
        } else {
            holder.dotIndicator.visibility = View.GONE
            holder.tvChip.setTextColor(Color.parseColor("#CBD5E1"))
            holder.chipContainer.elevation = 0f
            holder.chipContainer.animate()
                .scaleX(1.0f)
                .scaleY(1.0f)
                .setDuration(150L)
                .start()
        }

        holder.chipContainer.setOnClickListener {
            if (selectedCode != code) {
                val prevCode = selectedCode
                selectedCode = code
                val prevIdx = items.indexOfFirst { it.first == prevCode }
                if (prevIdx != -1) notifyItemChanged(prevIdx)
                notifyItemChanged(position)
                onSelectGenre(code)
            }
        }
    }
}

class VodGridAdapter(
    private val items: List<VodItem>,
    private val isGrid: Boolean = false,
    private val onClick: (VodItem) -> Unit
) : RecyclerView.Adapter<VodGridAdapter.VH>() {

    class VH(val binding: ItemVodCardBinding) : RecyclerView.ViewHolder(binding.root)

    private var lastAnimatedPosition = -1

    fun resetAnimationTracking() {
        lastAnimatedPosition = -1
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val b = ItemVodCardBinding.inflate(LayoutInflater.from(ctx), parent, false)
        val d = ctx.resources.displayMetrics.density

        if (isGrid) {
            b.root.layoutParams = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (194 * d).toInt()
            ).apply {
                val m = (5.5f * d).toInt()
                setMargins(m, m, m, m)
            }
        } else {
            b.root.layoutParams = ViewGroup.MarginLayoutParams(
                (124 * d).toInt(),
                (196 * d).toInt()
            ).apply {
                val mH = (5.5f * d).toInt()
                val mV = (4 * d).toInt()
                setMargins(mH, mV, mH, mV)
            }
        }

        attachSnappyCardTouch(b.root)
        return VH(b)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val ctx = holder.itemView.context
        holder.binding.tvVodTitle.text = item.title
        holder.binding.tvVodMeta.text = item.rating.ifEmpty { "7.5" }
        holder.binding.tvVodYear.text = item.year.ifEmpty { "2026" }

        // Item 30: Small TV Show indicator on all TV series cards
        holder.binding.llTvShowIndicator.visibility = if (item.isSeries) View.VISIBLE else View.GONE

        // Item 32: Deterministic New Movie / New Series pure-white pill badge
        val newLabel = com.primeott.app.presentation.common.ContentBadgeHelper.resolveCardNewBadge(ctx, item)
        if (newLabel != null) {
            holder.binding.tvVodNewBadge.text = newLabel
            holder.binding.tvVodNewBadge.visibility = View.VISIBLE
        } else {
            holder.binding.tvVodNewBadge.visibility = View.GONE
        }

        // Item 8: Subtle Watched check dot on previously watched titles
        val isWatched = SessionManager.isContentWatched(ctx, item.id)
        holder.binding.vodWatchedIndicator.visibility = if (isWatched) View.VISIBLE else View.GONE

        val skeletonDrawable = PrimeSkeletonHelper.createCardPlaceholderDrawable(
            ctx,
            if (item.isSeries) PrimeSkeletonHelper.MediaSkeletonType.SERIES
            else PrimeSkeletonHelper.MediaSkeletonType.MOVIE
        )

        val fastPosterUrl = optimizeCardPosterUrl(item.posterUrl)
        if (fastPosterUrl.isNotEmpty()) {
            Glide.with(ctx)
                .load(fastPosterUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .placeholder(skeletonDrawable)
                .error(skeletonDrawable)
                .dontAnimate()
                .centerCrop()
                .into(holder.binding.ivPoster)
        } else {
            holder.binding.ivPoster.setImageDrawable(skeletonDrawable)
        }

        if (position > lastAnimatedPosition) {
            lastAnimatedPosition = position
            val v = holder.binding.root
            v.animate().cancel()
            v.alpha = 0f
            v.translationY = 14f * ctx.resources.displayMetrics.density
            val staggerDelay = ((position % 6) * 35L).coerceAtMost(180L)
            v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(staggerDelay)
                .setDuration(230L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            holder.binding.root.alpha = 1f
            holder.binding.root.translationY = 0f
        }

        holder.binding.root.setOnClickListener { onClick(item) }
    }
}

class ScheduleFragment : Fragment() {
    private var controller: WatchTogetherController? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.activity_watch_room, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        controller = WatchTogetherController(
            hostContext = requireContext(),
            rootView = view,
            hostActivity = activity,
            isStandaloneActivity = false
        ).also { it.init() }
    }

    override fun onDestroyView() {
        controller?.release()
        controller = null
        super.onDestroyView()
    }

    companion object {
        fun newInstance(): ScheduleFragment = ScheduleFragment()
    }
}

class MatchesAdapter(
    private val matches: List<MatchFixture>,
    private val onWatchClick: (MatchFixture) -> Unit,
    private val onCardDetailsClick: (MatchFixture) -> Unit,
    private val onFavClick: (MatchFixture) -> Unit,
    private val onNotifyClick: (MatchFixture) -> Unit
) : RecyclerView.Adapter<MatchesAdapter.VH>() {
    class VH(val binding: ItemMatchBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemMatchBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = matches.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val m = matches[position]
        val b = holder.binding
        b.tvHomeTeam.text = m.homeTeam
        b.tvAwayTeam.text = m.awayTeam
        b.tvLeagueTitle.text = m.league
        b.tvMatchInfo.text = "${m.channel.name} | ${m.commentator}"
        b.tvScoreOrTime.text = if (m.status == "UPCOMING") m.matchTime else "${m.homeScore} - ${m.awayScore}"
        b.btnFavMatch.text = if (m.isFavoriteMatch) "★" else "☆"
        b.btnFavMatch.setOnClickListener { onFavClick(m) }
        b.btnNotifyMatch.setOnClickListener { onNotifyClick(m) }
        b.btnWatchMatch.setOnClickListener { onWatchClick(m) }
        b.root.setOnClickListener { onCardDetailsClick(m) }
    }
}

class SettingsFragment : Fragment() {
    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && isAdded) {
            Toast.makeText(requireContext(), "Microphone Ready!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentSettingsBinding.bind(view)
        val ctx = requireContext()
        val devId = SessionManager.getDeviceId(ctx)
        binding.etSettingsUserName.setText(SessionManager.getUserName(ctx))
        binding.tvDeviceId.text = "Device ID: $devId | Status: ${SessionManager.getExpireDate(ctx)}"

        binding.btnSaveProfileName.setOnClickListener {
            val n = binding.etSettingsUserName.text.toString().trim()
            if (n.isNotEmpty()) {
                SessionManager.setUserName(ctx, n)
                Toast.makeText(ctx, "Saved!", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnActivateCode.setOnClickListener {
            val code = binding.etActivationCode.text.toString().trim()
            if (code.isEmpty()) return@setOnClickListener
            viewLifecycleOwner.lifecycleScope.launch {
                val (ok, msg) = OttRepository.activateSubscription(code, devId)
                if (ok) {
                    SessionManager.saveActivation(ctx, "TOKEN_$code", msg)
                    binding.tvDeviceId.text = "Device ID: $devId | Active: $msg"
                }
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            }
        }

        binding.btnLogoutSession.setOnClickListener {
            SessionManager.clearSession(ctx)
            binding.tvDeviceId.text = "Device ID: $devId | Free Mode"
        }

        binding.btnChangeAppLanguage.setOnClickListener {
            val languageOptions = arrayOf("العربية (RTL)", "Français", "English")
            val codes = arrayOf("ar", "fr", "en")
            AlertDialog.Builder(ctx)
                .setTitle("Language")
                .setItems(languageOptions) { _, which ->
                    SessionManager.setLanguage(ctx, codes[which])
                    LocaleHelper.applyLayoutDirection(requireActivity())
                    requireActivity().recreate()
                }
                .show()
        }

        binding.btnCheckMicPermission.setOnClickListener {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(ctx, "Microphone Ready!", Toast.LENGTH_SHORT).show()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
}