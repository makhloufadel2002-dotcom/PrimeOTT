package com.primeott.app.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.primeott.app.domain.model.VodItem
import com.primeott.app.domain.model.WatchHistoryEntry
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class DownloadedVodRecord(
    val key: String,
    val vodId: String,
    val title: String,
    val posterUrl: String,
    val backdropUrl: String,
    val rating: String,
    val year: String,
    val isSeries: Boolean,
    val season: Int,
    val episode: Int,
    val qualityLabel: String,
    val localPath: String,
    val contentUri: String,
    val fileSizeBytes: Long,
    val downloadedAt: Long,
    val localPosterPath: String = "",
    val localSubtitlePath: String = "",
    val subtitleLang: String = ""
)

data class RemindMeEntry(
    val id: String,
    val title: String,
    val posterUrl: String,
    val releaseDate: String,
    val isSeries: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

data class CinephileStats(
    val totalWatchMinutes: Int,
    val moviesWatched: Int,
    val seriesWatched: Int,
    val favoritesCount: Int,
    val downloadsCount: Int,
    val remindersCount: Int,
    val badges: List<String>
)

object SessionManager {
    private const val PREF_NAME = "prime_ott_secure_prefs"
    private const val KEY_TOKEN = "session_token"
    private const val KEY_EXPIRE = "expire_date"
    private const val KEY_LANG = "app_language"
    private const val KEY_ONBOARDED = "onboarding_done_v3"
    private const val KEY_USER_NAME = "user_display_name"
    private const val KEY_FAV_IDS = "favorite_stream_ids"
    private const val KEY_FAV_IDS_CSV = "favorite_stream_ids_v2_csv"
    private const val KEY_FAV_VOD_JSON = "favorite_vod_items_v2_json"
    private const val KEY_DOWNLOADS_JSON = "downloaded_movies_v1_json"
    private const val KEY_RECENT_IDS = "recent_stream_ids"
    private const val KEY_WATCH_HISTORY_JSON = "watch_history_v2_json"
    private const val KEY_REMIND_ME_JSON = "coming_soon_reminders_v1_json"
    private const val KEY_NOTIFIED_REMINDER_IDS = "notified_reminder_ids_v1"

    const val CURRENT_APP_VERSION = 3
    const val CLOUDFLARE_API_URL = com.primeott.app.core.AppConfig.REYZO_API_URL

    var XTREAM_BASE_URL = "http://kwick.cc:8080"
    var XTREAM_USER = "Harry123"
    var XTREAM_PASS = "Alicea"

    var AD_URL = "https://www.google.com"
    var ADS_ENABLED = true
    var AD_SECONDS = 10
    var BANNER_BADGE = "LIVE"
    var BANNER_TITLE = "Real Madrid VS Barcelona"
    var BANNER_STREAM_ID = "6171"
    var HOME_BG_MODE = "dynamic" // "dynamic" (adapts to Hero Banner) | "static" (wt_bg_screen like Live & Watch Together)
    var ANNOUNCEMENT_TEXT = ""

    fun isHomeBgStatic(): Boolean = HOME_BG_MODE.equals("static", ignoreCase = true)

    fun loadCachedHomeBgMode(context: Context): String {
        val saved = context.applicationContext
            .getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
            .getString("home_bg_mode", "dynamic") ?: "dynamic"
        HOME_BG_MODE = if (saved.equals("static", ignoreCase = true)) "static" else "dynamic"
        return HOME_BG_MODE
    }

    fun saveHomeBgMode(context: Context, mode: String) {
        val clean = if (mode.trim().equals("static", ignoreCase = true)) "static" else "dynamic"
        HOME_BG_MODE = clean
        runCatching {
            context.applicationContext
                .getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
                .edit()
                .putString("home_bg_mode", clean)
                .apply()
        }
    }

    data class PanelVodServerConfig(
        val id: String,
        val name: String,
        val movieUrlTemplate: String,
        val tvUrlTemplate: String,
        val enabled: Boolean = true,
        val isDefault: Boolean = false,
        val priority: Int = 1,
        val isDirect: Boolean = false
    )

    @Volatile
    var PANEL_VOD_SERVERS: List<PanelVodServerConfig> = emptyList()

    @Volatile
    var PANEL_VOD_SERVERS_SYNCED: Boolean = false

    @Volatile
    private var cachedAppContext: Context? = null

    fun getEnabledPanelVodServers(): List<PanelVodServerConfig> {
        return PANEL_VOD_SERVERS
            .filter { it.enabled && (it.movieUrlTemplate.isNotBlank() || it.tvUrlTemplate.isNotBlank()) }
            .sortedWith(compareByDescending<PanelVodServerConfig> { it.isDefault }.thenBy { it.priority })
    }

    fun getAllowedPanelVodHosts(): List<String> {
        return PANEL_VOD_SERVERS.flatMap { srv ->
            listOf(srv.movieUrlTemplate, srv.tvUrlTemplate).mapNotNull { u ->
                runCatching { android.net.Uri.parse(u).host?.lowercase(java.util.Locale.ROOT) }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
            }
        }.distinct()
    }

    fun applyPanelVodServersJson(arr: JSONArray?, context: Context? = null) {
        if (context != null) cachedAppContext = context.applicationContext
        if (arr == null) return
        val parsed = ArrayList<PanelVodServerConfig>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name", o.optString("label", "")).trim()
            val movieTpl = o.optString("movie_url_template", o.optString("url", "")).trim()
            val tvTpl = o.optString("tv_url_template", movieTpl).trim()
            if (name.isEmpty() || (movieTpl.isEmpty() && tvTpl.isEmpty())) continue
            parsed.add(
                PanelVodServerConfig(
                    id = o.optString("id", "srv_$i"),
                    name = name,
                    movieUrlTemplate = movieTpl,
                    tvUrlTemplate = tvTpl.ifEmpty { movieTpl },
                    enabled = o.optBoolean("enabled", true),
                    isDefault = o.optBoolean("is_default", false),
                    priority = o.optInt("priority", i + 1),
                    isDirect = o.optBoolean("is_direct", false)
                )
            )
        }
        val changed = PANEL_VOD_SERVERS != parsed
        PANEL_VOD_SERVERS = parsed
        PANEL_VOD_SERVERS_SYNCED = true
        if (changed) {
            runCatching { com.primeott.app.data.repository.PrimeVodExtractor.clearCaches() }
        }
        val ctx = context?.applicationContext ?: cachedAppContext
        if (ctx != null) {
            runCatching {
                ctx.getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putString("panel_vod_servers_json", arr.toString())
                    .apply()
            }
        }
    }

    fun loadCachedPanelVodServers(context: Context) {
        cachedAppContext = context.applicationContext
        if (PANEL_VOD_SERVERS_SYNCED) return
        runCatching {
            val raw = context.applicationContext
                .getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
                .getString("panel_vod_servers_json", null)
            if (raw != null) {
                applyPanelVodServersJson(JSONArray(raw), context)
            }
        }
    }
    var REMOTE_UPDATE_VERSION = 3
    var REMOTE_UPDATE_URL = ""
    var REMOTE_UPDATE_MSG = ""
    var REMOTE_UPDATE_CHANGELOG = ""
    var FULL_APK_SHA256 = ""
    var FULL_APK_SIZE_BYTES = 0L
    var PATCH_URL = ""
    var PATCH_FROM_VERSION_CODE = 0
    var PATCH_SHA256 = ""
    var PATCH_BASE_SHA256 = ""
    var PATCH_SIZE_BYTES = 0L
    var LIVEKIT_URL = ""
    var TELEGRAM_CHANNEL_URL = "https://t.me/reyzo_official"
    var SUPPORT_URL = "https://t.me/REYZO_Support"
    var SUPPORT_EMAIL = "reyzonsupport@gmail.com"

    // Remote Admin Control (synced from reyzo-api /api/app/config)
    var MAINTENANCE_MODE = false
    var MAINTENANCE_MESSAGE = ""
    var FORCE_UPDATE = false
    var MIN_VERSION_CODE = 1
    var LATEST_VERSION_NAME = ""
    var WATCH_TOGETHER_ENABLED = true
    var REGISTRATION_ENABLED = true
    var GUEST_MODE_ENABLED = true
    var GOOGLE_SIGNIN_ENABLED = true
    var AI_ENABLED = true
    var AI_DAILY_LIMIT = 20
    @Volatile
    var REMOTE_CATALOG_VERSION = ""

    data class SectionMaintenanceState(
        val enabled: Boolean = false,
        val message: String = ""
    )

    const val SECTION_LIVE_TV = "live_tv"
    const val SECTION_MOVIES = "movies"
    const val SECTION_SERIES = "series"
    const val SECTION_WATCH_TOGETHER = "watch_together"
    const val SECTION_AI_ASSISTANT = "ai_assistant"

    private val sectionMaintenanceMap = java.util.concurrent.ConcurrentHashMap<String, SectionMaintenanceState>()
    private val liveConfigListeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    fun getSectionMaintenance(sectionKey: String): SectionMaintenanceState {
        return sectionMaintenanceMap[sectionKey] ?: SectionMaintenanceState(false, "")
    }

    fun isSectionInMaintenance(sectionKey: String): Boolean {
        return sectionMaintenanceMap[sectionKey]?.enabled == true
    }

    fun addLiveConfigListener(listener: () -> Unit) {
        if (!liveConfigListeners.contains(listener)) liveConfigListeners.add(listener)
    }

    fun removeLiveConfigListener(listener: () -> Unit) {
        liveConfigListeners.remove(listener)
    }

    fun notifyLiveConfigListeners() {
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        mainHandler.post {
            liveConfigListeners.forEach { runCatching { it() } }
        }
    }

    private val catalogSyncListeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    fun addCatalogSyncListener(listener: () -> Unit) {
        if (!catalogSyncListeners.contains(listener)) catalogSyncListeners.add(listener)
    }

    fun removeCatalogSyncListener(listener: () -> Unit) {
        catalogSyncListeners.remove(listener)
    }

    fun notifyCatalogSyncListeners() {
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        mainHandler.post {
            catalogSyncListeners.forEach { runCatching { it() } }
        }
    }

    // Live Account Status (from auth & heartbeat)
    var ACCOUNT_BANNED = false
    var ACCOUNT_BAN_REASON = ""
    var CURRENT_USER_ROLE = "USER"
    var CURRENT_APP_LANG = "ar"

    fun applyLiveConfigJson(root: JSONObject?) {
        if (root == null) return
        var sectionMaintenanceChanged = false
        root.optJSONObject("maintenance")?.let { m ->
            MAINTENANCE_MODE = m.optBoolean("enabled", false)
            MAINTENANCE_MESSAGE = m.optString("message", "")
        }
        val sectionsObj = root.optJSONObject("section_maintenance")
            ?: root.optJSONObject("maintenance")?.optJSONObject("sections")
        if (sectionsObj != null) {
            val keys = listOf(
                SECTION_LIVE_TV,
                SECTION_MOVIES,
                SECTION_SERIES,
                SECTION_WATCH_TOGETHER,
                SECTION_AI_ASSISTANT
            )
            for (k in keys) {
                val entry = sectionsObj.optJSONObject(k)
                val next = if (entry != null) {
                    SectionMaintenanceState(
                        enabled = entry.optBoolean("enabled", false),
                        message = entry.optString("message", "").trim()
                    )
                } else {
                    SectionMaintenanceState(enabled = sectionsObj.optBoolean(k, false), message = "")
                }
                val prev = sectionMaintenanceMap[k]
                if (prev != next) {
                    sectionMaintenanceMap[k] = next
                    sectionMaintenanceChanged = true
                }
            }
        }
        var updateMetaChanged = false
        root.optJSONObject("update")?.let { u ->
            FORCE_UPDATE = u.optBoolean("force", false)
            val incomingVc = u.optInt("min_version_code", 1)
            val incomingUrl = u.optString("full_apk_url", "").ifBlank { u.optString("url", "") }
            // Never let a stale D1 payload downgrade a newer release already discovered from GitHub manifest!
            if (incomingVc >= MIN_VERSION_CODE || REMOTE_UPDATE_URL.isBlank()) {
                if (incomingVc != MIN_VERSION_CODE || incomingUrl != REMOTE_UPDATE_URL) {
                    updateMetaChanged = true
                }
                MIN_VERSION_CODE = incomingVc
                REMOTE_UPDATE_VERSION = incomingVc
                val incomingVerName = u.optString("latest_version_name", "").trim()
                if (incomingVerName.isNotEmpty()) LATEST_VERSION_NAME = incomingVerName
                if (incomingUrl.isNotBlank()) REMOTE_UPDATE_URL = incomingUrl
                val incomingSha = u.optString("full_apk_sha256", "").trim().lowercase()
                if (incomingSha.isNotEmpty()) FULL_APK_SHA256 = incomingSha
                val incomingSize = u.optLong("full_apk_size_bytes", 0L).coerceAtLeast(0L)
                if (incomingSize > 0L) FULL_APK_SIZE_BYTES = incomingSize
                val incomingPatchUrl = u.optString("patch_url", "").trim()
                val incomingPatchFrom = u.optInt("patch_from_version_code", 0).coerceAtLeast(0)
                if (incomingPatchUrl.isNotEmpty() || incomingVc > MIN_VERSION_CODE) {
                    PATCH_URL = incomingPatchUrl
                    PATCH_FROM_VERSION_CODE = incomingPatchFrom
                    PATCH_SHA256 = u.optString("patch_sha256", "").trim().lowercase()
                    PATCH_BASE_SHA256 = u.optString("patch_base_sha256", "").trim().lowercase()
                    PATCH_SIZE_BYTES = u.optLong("patch_size_bytes", 0L).coerceAtLeast(0L)
                }
            }
            REMOTE_UPDATE_MSG = u.optString("message", "")
            val incomingLog = u.optString("changelog", "").trim()
            if (incomingLog.isNotEmpty()) REMOTE_UPDATE_CHANGELOG = incomingLog
        }
        if (root.has("announcement_text")) {
            ANNOUNCEMENT_TEXT = root.optString("announcement_text", "")
        }
        if (root.has("ai_enabled")) {
            AI_ENABLED = root.optBoolean("ai_enabled", true)
        }
        if (root.has("ai_daily_limit")) {
            AI_DAILY_LIMIT = root.optInt("ai_daily_limit", 20).coerceIn(1, 200)
        }
        val incomingCatVer = root.optString("catalog_version", "").trim()
        if (incomingCatVer.isNotEmpty()) {
            val savedDiskVer = com.primeott.app.data.local.SmartCacheManager.getCatalogVersion()
            val prevVer = REMOTE_CATALOG_VERSION.ifBlank { savedDiskVer }
            REMOTE_CATALOG_VERSION = incomingCatVer
            if (prevVer.isNotEmpty() && prevVer != incomingCatVer) {
                com.primeott.app.data.local.SmartCacheManager.invalidateCatalogAndVod()
                com.primeott.app.data.local.SmartCacheManager.saveCatalogVersion(incomingCatVer)
                notifyCatalogSyncListeners()
            } else if (savedDiskVer.isEmpty()) {
                com.primeott.app.data.local.SmartCacheManager.saveCatalogVersion(incomingCatVer)
            }
        }
        val tg = root.optString("telegram_channel_url", "").trim()
        if (tg.startsWith("http://") || tg.startsWith("https://")) {
            TELEGRAM_CHANNEL_URL = tg
        }
        val sup = root.optString("support_url", "").trim()
        if (sup.startsWith("http://") || sup.startsWith("https://")) {
            SUPPORT_URL = sup
        }
        val supEmail = root.optString("support_email", "").trim()
        if (supEmail.contains("@")) {
            SUPPORT_EMAIL = supEmail
        }
        root.optJSONObject("feature_flags")?.let { ff ->
            WATCH_TOGETHER_ENABLED = ff.optBoolean("watch_together_enabled", true)
            REGISTRATION_ENABLED = ff.optBoolean("registration_enabled", true)
            GUEST_MODE_ENABLED = ff.optBoolean("guest_mode_enabled", true)
            GOOGLE_SIGNIN_ENABLED = ff.optBoolean("google_signin_enabled", true)
        }
        if (sectionMaintenanceChanged || updateMetaChanged) {
            notifyLiveConfigListeners()
        }
    }

    fun isCurrentUserAdmin(context: Context): Boolean {
        val role = CURRENT_USER_ROLE.ifBlank {
            context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
                .getString("current_role", "USER") ?: "USER"
        }.uppercase()
        return role == "SUPER_ADMIN" || role == "ADMIN" || role == "MODERATOR"
    }

    /**
     * Compares two semantic version strings like "v3.1.1" and "3.1.0".
     * Returns > 0 if [remote] is newer than [local], 0 if equal, < 0 if older.
     */
    fun compareSemVer(remote: String, local: String): Int {
        val numRegex = Regex("\\d+")
        val rParts = numRegex.findAll(remote.trim()).mapNotNull { it.value.toIntOrNull() }.toList()
        val lParts = numRegex.findAll(local.trim()).mapNotNull { it.value.toIntOrNull() }.toList()
        if (rParts.isEmpty() || lParts.isEmpty()) return 0
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }

    /**
     * True only when Force Update is enabled AND the installed app versionCode is strictly lower
     * than [MIN_VERSION_CODE], while never forcing a downgrade if [currentVersionName] is already
     * strictly newer than [LATEST_VERSION_NAME].
     */
    fun needsForceUpdate(currentVersionCode: Int, currentVersionName: String): Boolean {
        if (!FORCE_UPDATE) return false
        if (MIN_VERSION_CODE <= 0 || currentVersionCode >= MIN_VERSION_CODE) return false
        val latest = LATEST_VERSION_NAME.trim()
        if (latest.isNotEmpty() && compareSemVer(currentVersionName, latest) > 0) {
            return false
        }
        return true
    }

    /**
     * Used by manual "Check for Updates" in Settings.
     * Never reports an update when the installed version already matches or exceeds both
     * [MIN_VERSION_CODE] and [LATEST_VERSION_NAME].
     */
    fun hasAvailableUpdate(currentVersionCode: Int, currentVersionName: String): Boolean {
        val latest = LATEST_VERSION_NAME.trim()
        val hasNewerName = latest.isNotEmpty() && compareSemVer(latest, currentVersionName) > 0
        val hasNewerCode = MIN_VERSION_CODE > currentVersionCode &&
            (latest.isEmpty() || compareSemVer(currentVersionName, latest) <= 0)
        return hasNewerCode || hasNewerName
    }

    const val CUSTOM_USER_AGENT = "IPTVSmartersPlayer"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isOnboardingCompleted(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONBOARDED, false)

    fun setOnboardingCompleted(context: Context, done: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONBOARDED, done).apply()
    }

    fun detectDeviceLanguage(): String {
        val sysCode = try {
            val config = android.content.res.Resources.getSystem().configuration
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N && !config.locales.isEmpty) {
                config.locales.get(0).language
            } else {
                @Suppress("DEPRECATION")
                config.locale?.language
            }
        } catch (_: Exception) {
            null
        }?.lowercase(java.util.Locale.ROOT) ?: java.util.Locale.getDefault().language.lowercase(java.util.Locale.ROOT)

        return when {
            sysCode.startsWith("ar") -> "ar"
            sysCode.startsWith("fr") -> "fr"
            else -> "en"
        }
    }

    fun getLanguage(context: Context): String {
        val saved = prefs(context).getString(KEY_LANG, null)
        val lang = if (!saved.isNullOrBlank()) saved else detectDeviceLanguage()
        CURRENT_APP_LANG = lang
        return lang
    }

    fun setLanguage(context: Context, langCode: String) {
        CURRENT_APP_LANG = langCode
        prefs(context).edit().putString(KEY_LANG, langCode).apply()
    }

    fun isGlassIconsEnabled(context: Context): Boolean =
        prefs(context).getBoolean("glass_icons_enabled", true)

    fun setGlassIconsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("glass_icons_enabled", enabled).apply()
    }

    fun getUserName(context: Context): String {
        val saved = prefs(context).getString(KEY_USER_NAME, "") ?: ""
        return if (saved.isNotBlank()) saved else "Prime User"
    }

    fun setUserName(context: Context, name: String) {
        prefs(context).edit().putString(KEY_USER_NAME, name.trim()).apply()
    }

    fun saveActivation(context: Context, token: String, expireDate: String) {
        prefs(context).edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_EXPIRE, expireDate)
            .apply()
    }

    fun clearSession(context: Context) {
        prefs(context).edit()
            .remove(KEY_TOKEN)
            .remove(KEY_EXPIRE)
            .apply()
    }

    fun getToken(context: Context): String =
        prefs(context).getString(KEY_TOKEN, "") ?: ""

    fun getExpireDate(context: Context): String =
        prefs(context).getString(KEY_EXPIRE, "Free Mode") ?: "Free Mode"

    fun getFavoriteIds(context: Context): Set<String> {
        val p = prefs(context)
        val merged = LinkedHashSet<String>()
        val csv = p.getString(KEY_FAV_IDS_CSV, null)
        if (csv != null) {
            csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { merged.add(it) }
        } else {
            p.getStringSet(KEY_FAV_IDS, emptySet())?.forEach { if (it.isNotBlank()) merged.add(it) }
        }
        getFavoriteVodList(context).forEach { if (it.id.isNotBlank()) merged.add(it.id) }
        return merged
    }

    fun saveFavoriteIds(context: Context, ids: Set<String>) {
        val clean = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs(context).edit()
            .putString(KEY_FAV_IDS_CSV, clean.joinToString(","))
            .putStringSet(KEY_FAV_IDS, HashSet(clean))
            .apply()
    }

    fun getFavoriteVodList(context: Context): List<VodItem> {
        val raw = prefs(context).getString(KEY_FAV_VOD_JSON, "[]") ?: "[]"
        val list = ArrayList<VodItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                if (id.isEmpty()) continue
                list.add(
                    VodItem(
                        id = id,
                        title = o.optString("title", "Unknown"),
                        category = o.optString("category", if (o.optBoolean("isSeries", false)) "Series" else "Movie"),
                        rating = o.optString("rating", "7.5"),
                        year = o.optString("year", "2026"),
                        posterUrl = o.optString("posterUrl", ""),
                        backdropUrl = o.optString("backdropUrl", ""),
                        description = o.optString("description", ""),
                        streamUrls = emptyList(),
                        isSeries = o.optBoolean("isSeries", false)
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    fun saveFavoriteVod(context: Context, vod: VodItem) {
        val current = getFavoriteVodList(context).toMutableList()
        current.removeAll { it.id == vod.id }
        current.add(0, vod)
        persistFavoriteVodList(context, current.take(120))
        val ids = getFavoriteIds(context).toMutableSet()
        ids.add(vod.id)
        saveFavoriteIds(context, ids)
    }

    fun removeFavoriteVod(context: Context, vodId: String) {
        val current = getFavoriteVodList(context).filterNot { it.id == vodId }
        persistFavoriteVodList(context, current)
        val ids = getFavoriteIds(context).toMutableSet()
        ids.remove(vodId)
        saveFavoriteIds(context, ids)
    }

    fun toggleFavoriteVod(context: Context, vod: VodItem): Boolean {
        val exists = getFavoriteIds(context).contains(vod.id)
        return if (exists) {
            removeFavoriteVod(context, vod.id)
            false
        } else {
            saveFavoriteVod(context, vod)
            true
        }
    }

    private fun persistFavoriteVodList(context: Context, list: List<VodItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("category", item.category)
                    put("rating", item.rating)
                    put("year", item.year)
                    put("posterUrl", item.posterUrl)
                    put("backdropUrl", item.backdropUrl.ifEmpty { item.posterUrl })
                    put("description", item.description.take(300))
                    put("isSeries", item.isSeries)
                }
            )
        }
        prefs(context).edit().putString(KEY_FAV_VOD_JSON, arr.toString()).apply()
    }

    fun getDownloadedMovies(context: Context): List<DownloadedVodRecord> {
        val raw = prefs(context).getString(KEY_DOWNLOADS_JSON, "[]") ?: "[]"
        val list = ArrayList<DownloadedVodRecord>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("key", "")
                if (key.isBlank()) continue
                list.add(
                    DownloadedVodRecord(
                        key = key,
                        vodId = o.optString("vodId", ""),
                        title = o.optString("title", ""),
                        posterUrl = o.optString("posterUrl", ""),
                        backdropUrl = o.optString("backdropUrl", ""),
                        rating = o.optString("rating", "7.5"),
                        year = o.optString("year", "2026"),
                        isSeries = o.optBoolean("isSeries", false),
                        season = o.optInt("season", 1),
                        episode = o.optInt("episode", 1),
                        qualityLabel = o.optString("qualityLabel", "HD"),
                        localPath = o.optString("localPath", ""),
                        contentUri = o.optString("contentUri", ""),
                        fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                        downloadedAt = o.optLong("downloadedAt", 0L),
                        localPosterPath = o.optString("localPosterPath", ""),
                        localSubtitlePath = o.optString("localSubtitlePath", ""),
                        subtitleLang = o.optString("subtitleLang", "")
                    )
                )
            }
        } catch (_: Exception) {}
        return list
    }

    fun saveDownloadedMovie(context: Context, record: DownloadedVodRecord) {
        val list = getDownloadedMovies(context).toMutableList()
        list.removeAll { it.key == record.key }
        list.add(0, record)
        persistDownloadedMovies(context, list.take(80))
    }

    fun removeDownloadedMovie(context: Context, key: String) {
        val remaining = getDownloadedMovies(context).filterNot { it.key == key }
        persistDownloadedMovies(context, remaining)
    }

    fun findDownloadedMovie(
        context: Context,
        vodId: String,
        isSeries: Boolean,
        season: Int = 1,
        episode: Int = 1
    ): DownloadedVodRecord? {
        val key = if (isSeries) "${vodId}_s${season}_e$episode" else "${vodId}_movie"
        return getDownloadedMovies(context).firstOrNull { it.key == key }
    }

    private fun persistDownloadedMovies(context: Context, list: List<DownloadedVodRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("key", r.key)
                    put("vodId", r.vodId)
                    put("title", r.title)
                    put("posterUrl", r.posterUrl)
                    put("backdropUrl", r.backdropUrl)
                    put("rating", r.rating)
                    put("year", r.year)
                    put("isSeries", r.isSeries)
                    put("season", r.season)
                    put("episode", r.episode)
                    put("qualityLabel", r.qualityLabel)
                    put("localPath", r.localPath)
                    put("contentUri", r.contentUri)
                    put("fileSizeBytes", r.fileSizeBytes)
                    put("downloadedAt", r.downloadedAt)
                    put("localPosterPath", r.localPosterPath)
                    put("localSubtitlePath", r.localSubtitlePath)
                    put("subtitleLang", r.subtitleLang)
                }
            )
        }
        prefs(context).edit().putString(KEY_DOWNLOADS_JSON, arr.toString()).apply()
    }

    /**
     * حفظ تقدم المشاهدة الحقيقي (Continue Watching) مع الموضع الزمني والمدة الكلية
     */
    fun saveWatchProgress(
        context: Context,
        vod: VodItem,
        positionMs: Long,
        durationMs: Long
    ) {
        val currentList = getWatchHistoryList(context).toMutableList()
        val existingIdx = currentList.indexOfFirst { it.id == vod.id }
        val safePos = if (positionMs > 1000L) positionMs else (currentList.getOrNull(existingIdx)?.positionMs ?: 0L)
        val safeDur = if (durationMs > 1000L) durationMs else (currentList.getOrNull(existingIdx)?.durationMs ?: 0L)

        if (existingIdx != -1) {
            currentList.removeAt(existingIdx)
        }

        currentList.add(
            0,
            WatchHistoryEntry(
                id = vod.id,
                title = vod.title,
                posterUrl = vod.posterUrl,
                backdropUrl = vod.backdropUrl.ifEmpty { vod.posterUrl },
                rating = vod.rating,
                year = vod.year,
                isSeries = vod.isSeries,
                positionMs = safePos,
                durationMs = safeDur,
                updatedAt = System.currentTimeMillis()
            )
        )

        persistWatchHistoryList(context, currentList.take(40))
        scheduleCloudLibraryPush(context)
        ReyzoV4CloudManager.syncProgressItemAsync(
            context = context,
            itemId = vod.id,
            mediaType = if (vod.isSeries) "tv" else "movie",
            title = vod.title,
            posterUrl = vod.posterUrl,
            positionMs = safePos,
            durationMs = safeDur
        )
        ReyzoV4CloudManager.updateNowWatchingAsync(
            context = context,
            title = vod.title,
            type = if (vod.isSeries) "tv" else "movie",
            id = vod.id,
            poster = vod.posterUrl
        )
    }

    /**
     * دمج تقدم المشاهدة السحابي القادم من D1 (Last-Write-Wins) لمزامنة جميع الأجهزة
     */
    fun mergeCloudWatchProgress(context: Context, cloudItems: List<CloudWatchProgressItem>) {
        if (cloudItems.isEmpty()) return
        val local = getWatchHistoryList(context).associateBy { it.id }.toMutableMap()
        var changed = false
        for (c in cloudItems) {
            if (c.itemId.isBlank() || c.positionMs < 5_000L) continue
            val existing = local[c.itemId]
            if (existing == null || c.updatedAt > existing.updatedAt) {
                local[c.itemId] = WatchHistoryEntry(
                    id = c.itemId,
                    title = c.title.ifBlank { existing?.title.orEmpty() },
                    posterUrl = c.posterUrl.ifBlank { existing?.posterUrl.orEmpty() },
                    backdropUrl = existing?.backdropUrl?.ifBlank { c.posterUrl } ?: c.posterUrl,
                    rating = existing?.rating ?: "7.5",
                    year = existing?.year ?: "",
                    isSeries = c.mediaType == "tv" || c.mediaType == "series" || (existing?.isSeries == true),
                    positionMs = c.positionMs,
                    durationMs = c.durationMs.coerceAtLeast(existing?.durationMs ?: 0L),
                    updatedAt = c.updatedAt
                )
                changed = true
            }
        }
        if (changed) {
            val sorted = local.values.sortedByDescending { it.updatedAt }.take(40)
            persistWatchHistoryList(context, sorted)
        }
    }

    fun getWatchHistoryList(context: Context): List<WatchHistoryEntry> {
        val raw = prefs(context).getString(KEY_WATCH_HISTORY_JSON, "[]") ?: "[]"
        val list = ArrayList<WatchHistoryEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    WatchHistoryEntry(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        posterUrl = o.optString("posterUrl"),
                        backdropUrl = o.optString("backdropUrl"),
                        rating = o.optString("rating", "7.5"),
                        year = o.optString("year", "2026"),
                        isSeries = o.optBoolean("isSeries", false),
                        positionMs = o.optLong("positionMs", 0L),
                        durationMs = o.optLong("durationMs", 0L),
                        updatedAt = o.optLong("updatedAt", 0L)
                    )
                )
            }
        } catch (e: Exception) {}
        return list
    }

    fun getSavedPositionForVod(context: Context, vodId: String): Long {
        return getWatchHistoryList(context).firstOrNull { it.id == vodId }?.positionMs ?: 0L
    }

    fun getWatchHistoryEntryForVod(context: Context, vodId: String): WatchHistoryEntry? {
        return getWatchHistoryList(context).firstOrNull { it.id == vodId }
    }

    // ── Mark as Watched (Movies, Series & Episodes) — persisted per account ──
    private const val KEY_WATCHED_CONTENT_SET = "reyzo_watched_content_keys_v1"

    fun buildEpisodeWatchedKey(seriesId: String, season: Int, episode: Int): String =
        "${seriesId}_s${season}_e${episode}"

    fun getWatchedContentKeys(context: Context): Set<String> {
        val user = getUserName(context).trim().lowercase(java.util.Locale.US).ifBlank { "guest" }
        return prefs(context).getStringSet("${KEY_WATCHED_CONTENT_SET}_$user", emptySet())
            ?.toSet() ?: emptySet()
    }

    fun isContentWatched(context: Context, contentKey: String): Boolean {
        if (contentKey.isBlank()) return false
        return getWatchedContentKeys(context).contains(contentKey)
    }

    fun markContentWatched(context: Context, contentKey: String, watched: Boolean) {
        if (contentKey.isBlank()) return
        val user = getUserName(context).trim().lowercase(java.util.Locale.US).ifBlank { "guest" }
        val updated = getWatchedContentKeys(context).toMutableSet()
        if (watched) updated.add(contentKey) else updated.remove(contentKey)
        prefs(context).edit().putStringSet("${KEY_WATCHED_CONTENT_SET}_$user", updated).apply()
    }

    fun toggleContentWatched(context: Context, contentKey: String): Boolean {
        val next = !isContentWatched(context, contentKey)
        markContentWatched(context, contentKey, next)
        return next
    }

    fun deleteWatchHistoryItems(context: Context, idsToRemove: Set<String>) {
        val remaining = getWatchHistoryList(context).filterNot { idsToRemove.contains(it.id) }
        persistWatchHistoryList(context, remaining)
    }

    fun clearAllWatchHistory(context: Context) {
        prefs(context).edit()
            .remove(KEY_WATCH_HISTORY_JSON)
            .remove(KEY_RECENT_IDS)
            .apply()
    }

    private fun persistWatchHistoryList(context: Context, list: List<WatchHistoryEntry>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("posterUrl", item.posterUrl)
                    put("backdropUrl", item.backdropUrl)
                    put("rating", item.rating)
                    put("year", item.year)
                    put("isSeries", item.isSeries)
                    put("positionMs", item.positionMs)
                    put("durationMs", item.durationMs)
                    put("updatedAt", item.updatedAt)
                }
            )
        }
        prefs(context).edit().putString(KEY_WATCH_HISTORY_JSON, arr.toString()).apply()
    }

    fun addRecentChannel(context: Context, channelId: String, name: String, streamUrl: String) {
        val current = prefs(context).getString(KEY_RECENT_IDS, "") ?: ""
        val entry = "$channelId|$name|$streamUrl"
        val items = current.split(";;").filter { it.isNotBlank() && !it.startsWith("$channelId|") }.toMutableList()
        items.add(0, entry)
        val trimmed = items.take(12).joinToString(";;")
        prefs(context).edit().putString(KEY_RECENT_IDS, trimmed).apply()
    }

    fun getRecentEntries(context: Context): List<Triple<String, String, String>> {
        val raw = prefs(context).getString(KEY_RECENT_IDS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(";;").mapNotNull { part ->
            val p = part.split("|")
            if (p.size >= 3) Triple(p[0], p[1], p[2]) else null
        }
    }

    @SuppressLint("HardwareIds")
    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN_DEV"
    }

    // =========================================================================
    // Coming Soon & Notify Me (ذكّرني عند التوفر)
    // =========================================================================
    fun getRemindMeList(context: Context): List<RemindMeEntry> {
        val raw = prefs(context).getString(KEY_REMIND_ME_JSON, "[]") ?: "[]"
        val out = ArrayList<RemindMeEntry>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                if (id.isNotEmpty()) {
                    out.add(
                        RemindMeEntry(
                            id = id,
                            title = o.optString("title", ""),
                            posterUrl = o.optString("posterUrl", ""),
                            releaseDate = o.optString("releaseDate", ""),
                            isSeries = o.optBoolean("isSeries", false),
                            addedAt = o.optLong("addedAt", 0L)
                        )
                    )
                }
            }
        }
        return out
    }

    fun isReminded(context: Context, vodId: String): Boolean {
        return getRemindMeList(context).any { it.id == vodId }
    }

    fun toggleRemindMe(context: Context, vod: VodItem): Boolean {
        val current = getRemindMeList(context).toMutableList()
        val idx = current.indexOfFirst { it.id == vod.id }
        val nowReminded = if (idx >= 0) {
            current.removeAt(idx)
            false
        } else {
            current.add(
                0,
                RemindMeEntry(
                    id = vod.id,
                    title = vod.title,
                    posterUrl = vod.posterUrl,
                    releaseDate = vod.year,
                    isSeries = vod.isSeries,
                    addedAt = System.currentTimeMillis()
                )
            )
            true
        }
        val arr = JSONArray()
        current.take(40).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("posterUrl", r.posterUrl)
                put("releaseDate", r.releaseDate)
                put("isSeries", r.isSeries)
                put("addedAt", r.addedAt)
            })
        }
        prefs(context).edit().putString(KEY_REMIND_ME_JSON, arr.toString()).apply()
        scheduleCloudLibraryPush(context)
        return nowReminded
    }

    fun checkDueRemindersAndNotify(context: Context) {
        val reminders = getRemindMeList(context)
        if (reminders.isEmpty()) return
        val notified = (prefs(context).getStringSet(KEY_NOTIFIED_REMINDER_IDS, emptySet()) ?: emptySet()).toMutableSet()
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val lang = getLanguage(context)
        var changed = false

        reminders.forEach { r ->
            if (notified.contains(r.id)) return@forEach
            val rel = r.releaseDate.trim()
            val isDue = rel.length >= 10 && rel.substring(0, 10) <= todayStr
            if (isDue) {
                notified.add(r.id)
                changed = true
                val title = when (lang) {
                    "fr" -> "Disponible maintenant : ${r.title}"
                    "en" -> "Now Available: ${r.title}"
                    else -> "متوفر الآن على Reyzo TV: ${r.title}"
                }
                val body = when (lang) {
                    "fr" -> "Le titre que vous attendiez vient de sortir. Ouvrez Reyzo TV pour le regarder !"
                    "en" -> "A title from your Coming Soon reminders is now out. Tap to watch!"
                    else -> "العمل الذي طلبت التذكير به أصبح متاحاً الآن — اضغط للمشاهدة فوراً!"
                }
                runCatching {
                    com.primeott.app.presentation.common.ReyzoNotificationCenter.postAdminNotificationIfNew(
                        ctx = context,
                        id = (r.id.hashCode() and 0x7FFF) + 50_000,
                        title = title,
                        body = body,
                        actionUrl = ""
                    )
                }
            }
        }
        if (changed) {
            prefs(context).edit().putStringSet(KEY_NOTIFIED_REMINDER_IDS, notified).apply()
        }
    }

    // =========================================================================
    // Cloud Library Sync (Favorites + Continue Watching + Reminders)
    // =========================================================================
    @Volatile
    private var lastCloudSyncPushMs = 0L

    private val syncHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    fun scheduleCloudLibraryPush(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastCloudSyncPushMs) < 10_000L) return
        val authPrefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        if (authPrefs.getBoolean("is_guest", false)) return
        val email = (authPrefs.getString("current_account_email", null)
            ?: authPrefs.getString("current_email", null) ?: "").trim().lowercase(java.util.Locale.US)
        val username = (authPrefs.getString("current_user", "") ?: "").trim()
        val jwt = (authPrefs.getString("auth_jwt_token", "") ?: "").trim()
        if (email.isBlank() || email.endsWith("@royaltv.local") || jwt.isBlank()) return

        lastCloudSyncPushMs = now
        val appCtx = context.applicationContext
        Thread {
            runCatching {
                val favsArr = JSONArray()
                getFavoriteVodList(appCtx).take(40).forEach { v ->
                    favsArr.put(JSONObject().apply {
                        put("id", v.id)
                        put("title", v.title)
                        put("posterUrl", v.posterUrl)
                        put("backdropUrl", v.backdropUrl)
                        put("rating", v.rating)
                        put("year", v.year)
                        put("isSeries", v.isSeries)
                    })
                }
                val histArr = JSONArray()
                getWatchHistoryList(appCtx).take(25).forEach { h ->
                    histArr.put(JSONObject().apply {
                        put("id", h.id)
                        put("title", h.title)
                        put("posterUrl", h.posterUrl)
                        put("backdropUrl", h.backdropUrl)
                        put("rating", h.rating)
                        put("year", h.year)
                        put("isSeries", h.isSeries)
                        put("positionMs", h.positionMs)
                        put("durationMs", h.durationMs)
                        put("updatedAt", h.updatedAt)
                    })
                }
                val payload = JSONObject().apply {
                    put("email", email)
                    put("username", username)
                    put("cloudFavorites", favsArr)
                    put("cloudHistory", histArr)
                    put("cloudSyncedAt", System.currentTimeMillis())
                }
                val req = okhttp3.Request.Builder()
                    .url("${CLOUDFLARE_API_URL}/user/profile")
                    .header("Authorization", "Bearer $jwt")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
                    .build()
                syncHttpClient.newCall(req).execute().close()
            }
        }.start()
    }

    fun mergeCloudLibraryJson(context: Context, userObj: JSONObject?) {
        if (userObj == null) return
        runCatching {
            val cloudFavs = userObj.optJSONArray("cloudFavorites")
            if (cloudFavs != null && cloudFavs.length() > 0) {
                val localIds = getFavoriteIds(context)
                for (i in 0 until cloudFavs.length()) {
                    val o = cloudFavs.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    if (id.isNotEmpty() && !localIds.contains(id)) {
                        val vod = VodItem(
                            id = id,
                            title = o.optString("title", ""),
                            category = if (o.optBoolean("isSeries", false)) "Series" else "Movie",
                            rating = o.optString("rating", "7.8"),
                            year = o.optString("year", "2026"),
                            posterUrl = o.optString("posterUrl", ""),
                            backdropUrl = o.optString("backdropUrl", ""),
                            streamUrls = emptyList(),
                            isSeries = o.optBoolean("isSeries", false)
                        )
                        toggleFavoriteVod(context, vod)
                    }
                }
            }

            val cloudHist = userObj.optJSONArray("cloudHistory")
            if (cloudHist != null && cloudHist.length() > 0) {
                val localList = getWatchHistoryList(context).toMutableList()
                val localMap = localList.associateBy { it.id }.toMutableMap()
                var changed = false
                for (i in 0 until cloudHist.length()) {
                    val o = cloudHist.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    val remoteUpdated = o.optLong("updatedAt", 0L)
                    val existing = localMap[id]
                    if (existing == null || remoteUpdated > existing.updatedAt) {
                        localMap[id] = WatchHistoryEntry(
                            id = id,
                            title = o.optString("title", ""),
                            posterUrl = o.optString("posterUrl", ""),
                            backdropUrl = o.optString("backdropUrl", ""),
                            rating = o.optString("rating", "7.8"),
                            year = o.optString("year", "2026"),
                            isSeries = o.optBoolean("isSeries", false),
                            positionMs = o.optLong("positionMs", 0L),
                            durationMs = o.optLong("durationMs", 0L),
                            updatedAt = remoteUpdated
                        )
                        changed = true
                    }
                }
                if (changed) {
                    val merged = localMap.values.sortedByDescending { it.updatedAt }.take(40)
                    persistWatchHistoryList(context, merged)
                }
            }
        }
    }

    // =========================================================================
    // Cinephile Stats & Badges (إحصائيات وشارات الملف السينمائي — Reyzo Wrapped)
    // =========================================================================
    fun computeCinephileStats(context: Context): CinephileStats {
        val history = getWatchHistoryList(context)
        val favs = getFavoriteIds(context)
        val downloads = getDownloadedMovies(context)
        val reminders = getRemindMeList(context)

        val moviesCount = history.count { !it.isSeries }
        val seriesCount = history.count { it.isSeries }

        // Sum real playback minutes (fallback 42 min per series / 95 min per movie if positionMs was 0)
        var totalMinutes = 0
        history.forEach { h ->
            val mins = (h.positionMs / 60_000L).toInt()
            totalMinutes += when {
                mins > 0 -> mins
                h.isSeries -> 42
                else -> 65
            }
        }

        val lang = getLanguage(context)
        fun tr(ar: String, fr: String, en: String): String = when (lang) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }

        val badges = mutableListOf<String>()
        if (history.size >= 5 || totalMinutes >= 180) {
            badges.add(tr("عاشق السينما", "Cinéphile", "Cinephile"))
        }
        if (seriesCount >= 2) {
            badges.add(tr("مدمن مسلسلات", "Sérievore", "Binge Watcher"))
        }
        if (downloads.isNotEmpty()) {
            badges.add(tr("مشاهد أوفلاين", "Hors-ligne Pro", "Offline Pro"))
        }
        if (favs.size >= 3) {
            badges.add(tr("ذوق رفيع", "Curateur VIP", "VIP Curator"))
        }
        if (reminders.isNotEmpty()) {
            badges.add(tr("سبّاق للعروض", "Avant-première", "Early Bird"))
        }
        if (badges.isEmpty()) {
            badges.add(tr("عضو Reyzo VIP", "Membre Reyzo", "Reyzo Member"))
        }

        return CinephileStats(
            totalWatchMinutes = totalMinutes,
            moviesWatched = moviesCount,
            seriesWatched = seriesCount,
            favoritesCount = favs.size,
            downloadsCount = downloads.size,
            remindersCount = reminders.size,
            badges = badges.take(3)
        )
    }

    data class FavoriteActorEntry(
        val id: Int,
        val name: String,
        val profileUrl: String,
        val savedAtMs: Long = System.currentTimeMillis()
    )

    private fun actorFavKey(context: Context): String {
        val user = getUserName(context).trim().lowercase(java.util.Locale.US).ifBlank { "guest" }
        return "fav_actors_v1_$user"
    }

    fun getFavoriteActors(context: Context): List<FavoriteActorEntry> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(actorFavKey(context), "[]").orEmpty()
        val list = ArrayList<FavoriteActorEntry>()
        runCatching {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optInt("id", 0)
                val name = o.optString("name", "").trim()
                if (id > 0 && name.isNotBlank()) {
                    list.add(
                        FavoriteActorEntry(
                            id = id,
                            name = name,
                            profileUrl = o.optString("profileUrl", ""),
                            savedAtMs = o.optLong("savedAtMs", 0L)
                        )
                    )
                }
            }
        }
        return list.sortedByDescending { it.savedAtMs }
    }

    fun isFavoriteActor(context: Context, actorId: Int): Boolean {
        if (actorId <= 0) return false
        return getFavoriteActors(context).any { it.id == actorId }
    }

    fun toggleFavoriteActor(context: Context, actorId: Int, name: String, profileUrl: String): Boolean {
        if (actorId <= 0) return false
        val current = getFavoriteActors(context).toMutableList()
        val existingIdx = current.indexOfFirst { it.id == actorId }
        val nowFav = if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            false
        } else {
            current.add(0, FavoriteActorEntry(actorId, name, profileUrl, System.currentTimeMillis()))
            true
        }
        val arr = org.json.JSONArray()
        current.take(80).forEach { a ->
            arr.put(org.json.JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("profileUrl", a.profileUrl)
                put("savedAtMs", a.savedAtMs)
            })
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(actorFavKey(context), arr.toString())
            .apply()
        return nowFav
    }
}