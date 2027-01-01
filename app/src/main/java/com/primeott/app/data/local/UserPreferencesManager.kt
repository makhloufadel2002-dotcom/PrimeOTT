package com.primeott.app.data.local

import android.content.Context

/**
 * UserPreferencesManager — يحفظ تفضيلات المستخدم من شاشة الترحيب VIP Onboarding
 * ويربطها مباشرة بـ REYZO AI ("AI Picked For You" + المحادثة) وبالتفعيل التلقائي للترجمة المفضلة.
 */
object UserPreferencesManager {

    private const val PREF_NAME = "reyzo_vip_onboarding_prefs"
    private const val KEY_ONBOARDING_DONE = "onboarding_completed_v1"
    private const val KEY_CONTENT_FOCUS = "content_focus"
    private const val KEY_SUBTITLE_LANG = "preferred_subtitle_lang"
    private const val KEY_WATCH_VIBE = "watch_vibe"
    private const val KEY_FAVORITE_GENRES = "favorite_genres"
    private const val KEY_STYLE_PREFS = "style_prefs"
    private const val KEY_QUALITY_IDX = "pref_quality_idx"
    private const val KEY_AUTO_NEXT_EP = "pref_auto_next_ep"
    private const val KEY_SHOW_FLOATING_AI = "pref_show_floating_ai"
    private const val KEY_HOME_BACKDROP = "pref_home_backdrop"
    private const val KEY_START_TAB = "pref_start_tab"
    private const val KEY_BOTTOM_BAR_STYLE = "pref_bottom_bar_style_v1"
    private const val KEY_UI_DESIGN_MODE = "pref_ui_design_mode_v1"

    const val UI_MODE_LIQUID_GLASS = "liquid_glass"
    const val UI_MODE_CLASSIC = "classic"

    fun isOnboardingCompleted(context: Context): Boolean {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ONBOARDING_DONE, false)
    }

    fun setOnboardingCompleted(context: Context, completed: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ONBOARDING_DONE, completed)
            .apply()
    }

    fun saveOnboardingProfile(
        context: Context,
        contentFocus: Set<String>,
        subtitleLang: String,
        watchVibe: String,
        favoriteGenres: Set<String>,
        stylePrefs: Set<String>,
        preferredQualityIdx: Int = 0,
        autoPlayNextEpisode: Boolean = true,
        showFloatingAiOrb: Boolean = true,
        homeBackdrop: String = "dynamic",
        preferredStartTab: String = "HOME"
    ) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ONBOARDING_DONE, true)
            .putStringSet(KEY_CONTENT_FOCUS, contentFocus.toSet())
            .putString(KEY_SUBTITLE_LANG, subtitleLang.trim().lowercase())
            .putString(KEY_WATCH_VIBE, watchVibe.trim().lowercase())
            .putStringSet(KEY_FAVORITE_GENRES, favoriteGenres.toSet())
            .putStringSet(KEY_STYLE_PREFS, stylePrefs.toSet())
            .putInt(KEY_QUALITY_IDX, preferredQualityIdx.coerceIn(0, 3))
            .putBoolean(KEY_AUTO_NEXT_EP, autoPlayNextEpisode)
            .putBoolean(KEY_SHOW_FLOATING_AI, showFloatingAiOrb)
            .putString(KEY_HOME_BACKDROP, if (homeBackdrop == "static") "static" else "dynamic")
            .putString(KEY_START_TAB, preferredStartTab.uppercase())
            .apply()
    }

    fun getPreferredQualityIdx(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt(KEY_QUALITY_IDX, 0)

    fun isAutoPlayNextEpisode(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_NEXT_EP, true)

    fun setAutoPlayNextEpisode(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_NEXT_EP, enabled).apply()
    }

    fun isShowFloatingAiOrb(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_FLOATING_AI, true)

    fun setShowFloatingAiOrb(context: Context, show: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_SHOW_FLOATING_AI, show).apply()
    }

    fun getHomeBackdropPref(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_HOME_BACKDROP, "dynamic") ?: "dynamic"

    fun setHomeBackdropPref(context: Context, mode: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_HOME_BACKDROP, if (mode == "static") "static" else "dynamic")
            .apply()
    }

    fun getPreferredStartTab(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getString(KEY_START_TAB, "HOME") ?: "HOME"

    fun setPreferredStartTab(context: Context, tab: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_START_TAB, tab.uppercase())
            .apply()
    }

    fun getBottomBarStyle(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BOTTOM_BAR_STYLE, "liquid_glass_pro") ?: "liquid_glass_pro"

    fun setBottomBarStyle(context: Context, styleId: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_BOTTOM_BAR_STYLE, styleId)
            .apply()
    }

    fun getUiDesignMode(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_UI_DESIGN_MODE, UI_MODE_LIQUID_GLASS) ?: UI_MODE_LIQUID_GLASS

    fun setUiDesignMode(context: Context, mode: String) {
        val clean = if (mode == UI_MODE_CLASSIC) UI_MODE_CLASSIC else UI_MODE_LIQUID_GLASS
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_UI_DESIGN_MODE, clean)
            .apply()
    }

    fun isLiquidGlassMode(context: Context): Boolean =
        getUiDesignMode(context) == UI_MODE_LIQUID_GLASS

    fun getContentFocus(context: Context): Set<String> {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_CONTENT_FOCUS, emptySet())
            .orEmpty()
    }

    fun setContentFocus(context: Context, focus: Set<String>) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CONTENT_FOCUS, focus.toSet())
            .apply()
    }

    /** Returns "ar", "fr", "en", or "off" (empty string if user hasn't explicitly configured yet). */
    fun getPreferredSubtitleLang(context: Context): String {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SUBTITLE_LANG, "")
            .orEmpty()
            .trim()
            .lowercase()
    }

    fun getWatchVibe(context: Context): String {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WATCH_VIBE, "")
            .orEmpty()
            .trim()
            .lowercase()
    }

    fun getFavoriteGenres(context: Context): Set<String> {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_FAVORITE_GENRES, emptySet())
            .orEmpty()
    }

    fun setFavoriteGenres(context: Context, genres: Set<String>) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_FAVORITE_GENRES, genres.toSet())
            .apply()
    }

    fun getStylePrefs(context: Context): Set<String> {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_STYLE_PREFS, emptySet())
            .orEmpty()
    }

    /**
     * يحوّل اختيارات المستخدم إلى إشارات ذوق منظّمة يفهمها محرك REYZO AI مباشرة
     * لتوليد توصيات Home ("AI Picked For You") ومحادثات AI مخصّصة من أول ثانية.
     */
    fun buildAiTasteSignals(context: Context): List<String> {
        val signals = ArrayList<String>()

        val genreNames = getFavoriteGenres(context).mapNotNull { key ->
            when (key) {
                "action" -> "Action & Adventure"
                "scifi" -> "Sci-Fi & Futuristic"
                "thriller" -> "Crime & Thriller"
                "comedy" -> "Comedy"
                "drama" -> "Drama"
                "horror" -> "Horror & Mystery"
                "romance" -> "Romance"
                "anime" -> "Anime"
                "documentary" -> "Documentary & True Story"
                "family" -> "Family & Animation"
                else -> null
            }
        }
        if (genreNames.isNotEmpty()) {
            signals.add("User preferred genres: ${genreNames.joinToString(", ")}")
        }

        val focusNames = getContentFocus(context).mapNotNull { key ->
            when (key) {
                "movies" -> "Movies"
                "series" -> "TV Series"
                "live_tv" -> "Live TV & Sports"
                "anime" -> "Anime"
                "watch_party" -> "Group Watch Parties"
                else -> null
            }
        }
        if (focusNames.isNotEmpty()) {
            signals.add("User content focus: ${focusNames.joinToString(", ")}")
        }

        val styleNames = getStylePrefs(context).mapNotNull { key ->
            when (key) {
                "latest" -> "Latest 2023-2025 hits"
                "classics" -> "Top-rated masterpieces (8.0+)"
                "mind_bending" -> "Mind-bending plot twists"
                "hidden_gems" -> "Underrated hidden gems"
                else -> null
            }
        }
        if (styleNames.isNotEmpty()) {
            signals.add("Preferred movie style: ${styleNames.joinToString(", ")}")
        }

        when (getWatchVibe(context)) {
            "family" -> signals.add("Audience vibe: Family-friendly safe picks")
            "friends" -> signals.add("Audience vibe: Fun & gripping movies for watching with friends")
            "solo" -> signals.add("Audience vibe: Immersive solo cinema")
        }

        return signals
    }

    fun getTasteFingerprint(context: Context): String {
        return buildAiTasteSignals(context).joinToString("|")
    }
}
