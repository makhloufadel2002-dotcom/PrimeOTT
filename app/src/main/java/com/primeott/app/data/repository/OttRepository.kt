@file:Suppress("SpellCheckingInspection")

package com.primeott.app.data.repository

import android.content.Context
import androidx.core.text.HtmlCompat
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.*
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

data class HomeCatalogSections(
    val heroItems: List<VodItem>,
    val top10Today: List<VodItem> = emptyList(),
    val trendingToday: List<VodItem>,
    val popularMovies: List<VodItem>,
    val popularTvShows: List<VodItem>,
    val awardWinners: List<VodItem> = emptyList(),
    val featuredSpotlight: List<VodItem> = emptyList(),
    val topRatedMovies: List<VodItem>,
    val topRatedTv: List<VodItem>,
    val turkishDrama: List<VodItem>,
    val koreanDrama: List<VodItem>,
    val actionMovies: List<VodItem>,
    val animeShows: List<VodItem>,
    val sciFiMovies: List<VodItem>,
    val documentaries: List<VodItem>
)

data class RoomSyncResult(
    val status: String,
    val room: WatchRoom?,
    val participants: List<RoomParticipant>,
    val messages: List<RoomChatMessage>,
    val errorMessage: String = "",
    val requirePassword: Boolean = false
)

data class HeroArtwork(
    val logoUrl: String = "",
    val cleanPosterUrl: String = ""
)

object OttRepository {

    private const val TMDB_API_KEY = com.primeott.app.core.AppConfig.TMDB_API_KEY
    private const val TMDB_POSTER_BASE = "https://image.tmdb.org/t/p/w500"
    private const val TMDB_BACKDROP_BASE = "https://image.tmdb.org/t/p/w780"

    // فلاتر "الأعمال الصادرة فعلاً" تُحسب بتاريخ اليوم بدل تاريخ ثابت
    private val RELEASED_MOVIE_FILTER: String
        get() = "primary_release_date.lte=${com.primeott.app.core.AppConfig.todayIso()}&with_release_type=4|5|6&vote_count.gte=30"
    private val RELEASED_TV_FILTER: String
        get() = "first_air_date.lte=${com.primeott.app.core.AppConfig.todayIso()}&vote_count.gte=20"

    private val favoriteChannelIds = mutableSetOf<String>()
    private val favoriteMatchIds = mutableSetOf<String>()
    private val hiddenVodKeys = java.util.Collections.synchronizedSet(HashSet<String>())
    private var cachedCategories = listOf<Category>()
    private var cachedCustomChannels = listOf<Channel>()
    private val channelCategoryNameMap = HashMap<String, String>()
    private var cachedMatches = listOf<MatchFixture>()
    @Volatile
    private var cachedHomeSections: HomeCatalogSections? = null
    @Volatile
    private var cachedComingSoonMovies: List<VodItem> = emptyList()
    @Volatile
    private var cachedHomeWatchHistory: List<WatchHistoryEntry>? = null
    @Volatile
    private var cachedHomeMyList: List<VodItem>? = null
    private val heroArtworkCache = java.util.concurrent.ConcurrentHashMap<String, HeroArtwork>()

    fun getCachedHeroArtwork(vodId: String): HeroArtwork? = heroArtworkCache[vodId]
    fun getCachedHomeSectionsOrNull(): HomeCatalogSections? = cachedHomeSections
    fun getCachedComingSoonOrNull(): List<VodItem>? = cachedComingSoonMovies.takeIf { it.isNotEmpty() }
    fun getCachedHomeWatchHistoryOrNull(): List<WatchHistoryEntry>? = cachedHomeWatchHistory
    fun getCachedHomeMyListOrNull(): List<VodItem>? = cachedHomeMyList

    /**
     * Full Splash-time preloader: prepares Home sections, Hero Banners + official TMDB title logos,
     * Coming Soon, REYZO AI picks, Continue Watching, My List, and warms Glide's image cache before
     * HomeFragment opens so the user lands directly on a populated screen with zero empty flash.
     */
    suspend fun preloadHomeExperience(
        context: Context,
        lang: String,
        onProgress: (Float) -> Unit = {}
    ) = coroutineScope {
        val appCtx = context.applicationContext
        runCatching { onProgress(0.14f) }
        val syncJob = async(Dispatchers.IO) {
            runCatching { syncWithCloudflare(lang) }
        }
        val historyJob = async(Dispatchers.IO) {
            runCatching {
                initFavorites(appCtx)
                cachedHomeWatchHistory = SessionManager.getWatchHistoryList(appCtx)
                    .filter { it.positionMs > 1000L && it.durationMs > 0L }
                cachedHomeMyList = SessionManager.getFavoriteVodList(appCtx)
            }
        }
        val sectionsJob = async(Dispatchers.IO) {
            runCatching { fetchHomeSections() }.getOrNull()
        }
        val comingSoonJob = async(Dispatchers.IO) {
            runCatching {
                val list = fetchComingSoonMovies(1)
                if (list.isNotEmpty()) cachedComingSoonMovies = list
                list
            }.getOrDefault(emptyList())
        }
        val aiJob = async(Dispatchers.IO) {
            runCatching {
                if (SessionManager.AI_ENABLED) {
                    ReyzoAiRepository.fetchPersonalizedForYou(appCtx, forceRefresh = false)
                }
            }
        }

        val sections = sectionsJob.await()
        runCatching { onProgress(0.56f) }
        if (sections != null) {
            val heroSlice = (sections.heroItems + sections.trendingToday.take(6))
                .distinctBy { it.id }
                .filter { it.posterUrl.isNotEmpty() }
                .take(5)

            // Resolve official TMDB title logos + clean posters for the top Hero Banners in parallel
            val artDeferreds = heroSlice.map { vod ->
                async(Dispatchers.IO) { vod to runCatching { fetchHeroArtwork(vod) }.getOrNull() }
            }
            val heroArtPairs = artDeferreds.map { it.await() }
            runCatching { onProgress(0.80f) }

            // Warm Glide image cache on main thread for Hero Banners, Logos, Top 10, Trending & Popular
            withContext(Dispatchers.Main) {
                runCatching {
                    val gm = com.bumptech.glide.Glide.with(appCtx)
                    heroArtPairs.forEach { (vod, art) ->
                        val poster = art?.cleanPosterUrl?.ifEmpty { vod.posterUrl } ?: vod.posterUrl
                        if (poster.isNotBlank()) {
                            gm.load(poster)
                                .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                                .preload()
                        }
                        val logo = art?.logoUrl.orEmpty()
                        if (logo.isNotBlank()) {
                            gm.load(logo)
                                .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                                .preload()
                        }
                    }
                    val firstRailUrls = (sections.trendingToday.take(6) + sections.popularMovies.take(6))
                        .distinctBy { it.id }
                        .mapNotNull { it.posterUrl.takeIf { u -> u.isNotBlank() }?.replace("/w500/", "/w342/") }
                    firstRailUrls.forEach { u ->
                        gm.load(u)
                            .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                            .preload()
                    }
                }
            }
        }

        runCatching { historyJob.await() }
        runCatching { comingSoonJob.await() }
        runCatching { syncJob.await() }
        runCatching { onProgress(1.0f) }
        runCatching { aiJob.await() }
    }

    /**
     * جلب الشعار الرسمي الأصلي للفيلم/المسلسل (Transparent Title Logo PNG) + بوستر نظيف بدون نص مكرر من TMDB
     */
    suspend fun fetchHeroArtwork(vod: VodItem): HeroArtwork = withContext(Dispatchers.IO) {
        heroArtworkCache[vod.id]?.let { return@withContext it }
        val cleanId = vod.id
            .replace("tmdb_movie_", "")
            .replace("tmdb_tv_", "")
            .replace("tmdb_", "")
            .trim()
        if (cleanId.isEmpty() || !cleanId.all { it.isDigit() }) {
            return@withContext HeroArtwork()
        }
        val mediaType = if (vod.isSeries) "tv" else "movie"
        val appLang = SessionManager.CURRENT_APP_LANG.lowercase(Locale.ROOT).take(2).ifBlank { "en" }
        val imgLangs = if (appLang == "en") "en,null" else "$appLang,en,null"
        val url = "https://api.themoviedb.org/3/$mediaType/$cleanId/images?api_key=$TMDB_API_KEY&include_image_language=$imgLangs"
        val result = try {
            val raw = fastGet(url)
            if (raw.isBlank()) {
                HeroArtwork()
            } else {
                val root = JSONObject(raw)
                val logosArr = root.optJSONArray("logos")
                var bestLogoPath = ""
                var bestLogoScore = -1.0
                if (logosArr != null) {
                    for (i in 0 until logosArr.length()) {
                        val obj = logosArr.optJSONObject(i) ?: continue
                        val fp = obj.optString("file_path", "").trim()
                        if (fp.isEmpty()) continue
                        val lang = obj.optString("iso_639_1", "")
                        val width = obj.optInt("width", 0)
                        val ratio = obj.optDouble("aspect_ratio", 1.5)
                        val votes = obj.optInt("vote_count", 0)
                        val avg = obj.optDouble("vote_average", 0.0)
                        val isPng = fp.endsWith(".png", ignoreCase = true)
                        var score = (avg * 10.0) + (votes * 2.5) + (if (isPng) 25.0 else 5.0)
                        if (lang.equals("en", ignoreCase = true)) score += 60.0
                        else if (lang.isEmpty() || lang == "null") score += 25.0
                        if (ratio in 1.15..6.5) score += 20.0
                        if (width >= 300) score += 10.0
                        if (score > bestLogoScore) {
                            bestLogoScore = score
                            bestLogoPath = fp.replace(".svg", ".png", ignoreCase = true)
                        }
                    }
                }

                // Prefer a clean textless poster (iso_639_1 == null) ONLY when we have an official title logo
                var bestCleanPosterPath = ""
                if (bestLogoPath.isNotEmpty()) {
                    val postersArr = root.optJSONArray("posters")
                    var bestPosterScore = -1.0
                    if (postersArr != null) {
                        for (i in 0 until postersArr.length()) {
                            val obj = postersArr.optJSONObject(i) ?: continue
                            val lang = obj.optString("iso_639_1", "")
                            if (lang.isNotEmpty() && lang != "null") continue
                            val fp = obj.optString("file_path", "").trim()
                            if (fp.isEmpty()) continue
                            val votes = obj.optInt("vote_count", 0)
                            val avg = obj.optDouble("vote_average", 0.0)
                            val score = avg * 10.0 + votes * 2.0
                            if (score > bestPosterScore) {
                                bestPosterScore = score
                                bestCleanPosterPath = fp
                            }
                        }
                    }
                }

                HeroArtwork(
                    logoUrl = if (bestLogoPath.isNotEmpty()) "$TMDB_POSTER_BASE$bestLogoPath" else "",
                    cleanPosterUrl = if (bestCleanPosterPath.isNotEmpty()) "$TMDB_POSTER_BASE$bestCleanPosterPath" else ""
                )
            }
        } catch (_: Exception) {
            HeroArtwork()
        }
        heroArtworkCache[vod.id] = result
        result
    }

    fun isVodHidden(tmdbId: String, isSeries: Boolean): Boolean {
        val clean = tmdbId.replace("tmdb_movie_", "").replace("tmdb_tv_", "").replace("tmdb_", "").trim()
        if (clean.isEmpty()) return false
        val type = if (isSeries) "tv" else "movie"
        return hiddenVodKeys.contains("$type:$clean")
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun tmdbLanguageCode(): String = when (SessionManager.CURRENT_APP_LANG.lowercase(Locale.ROOT)) {
        "ar" -> "ar-SA"
        "fr" -> "fr-FR"
        else -> "en-US"
    }

    private fun tmdbLangParam(): String = "language=${tmdbLanguageCode()}"

    fun clearHomeCache() {
        cachedHomeSections = null
        cachedComingSoonMovies = emptyList()
    }

    fun clearLanguageDependentCaches(context: Context? = null) {
        cachedHomeSections = null
        cachedComingSoonMovies = emptyList()
        platformCatalogCache.clear()
        heroArtworkCache.clear()
        if (context != null) {
            runCatching { com.primeott.app.data.local.SmartCacheManager.clearAll(context) }
        }
    }

    fun initFavorites(context: Context) {
        if (favoriteChannelIds.isEmpty()) {
            favoriteChannelIds.addAll(SessionManager.getFavoriteIds(context))
        }
    }

    private fun cleanHtmlText(raw: String): String {
        return HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
    }

    private fun fastGet(url: String, customHeaders: Map<String, String> = emptyMap()): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
        customHeaders.forEach { (k, v) -> builder.header(k, v) }
        okHttpClient.newCall(builder.build()).execute().use { response ->
            return response.body?.string() ?: ""
        }
    }

    private fun fastPostJson(url: String, payload: JSONObject): Pair<Int, JSONObject> {
        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val req = Request.Builder().url(url).post(body).build()
        okHttpClient.newCall(req).execute().use { res ->
            val str = res.body?.string() ?: "{}"
            val json = try { JSONObject(str) } catch (_: Exception) { JSONObject() }
            return Pair(res.code, json)
        }
    }

    private fun mapTmdbGenreIdsToText(genreIds: JSONArray?, defaultCategory: String): String {
        if (genreIds == null || genreIds.length() == 0) return defaultCategory
        val names = ArrayList<String>()
        for (i in 0 until genreIds.length()) {
            val name = when (genreIds.optInt(i)) {
                28 -> "Action"
                12 -> "Adventure"
                16 -> "Animation"
                35 -> "Comedy"
                80 -> "Crime"
                99 -> "Documentary"
                18 -> "Drama"
                10751 -> "Family"
                14 -> "Fantasy"
                36 -> "History"
                27 -> "Horror"
                9648 -> "Mystery"
                10749 -> "Romance"
                878 -> "Sci-Fi"
                53 -> "Thriller"
                10752 -> "War"
                37 -> "Western"
                10759 -> "Action & Adventure"
                10765 -> "Sci-Fi & Fantasy"
                else -> ""
            }
            if (name.isNotEmpty() && !names.contains(name)) {
                names.add(name)
            }
            if (names.size >= 3) break
        }
        return if (names.isNotEmpty()) names.joinToString("  •  ") else defaultCategory
    }

    private fun parseTmdbArrayToVodList(arr: JSONArray?, defaultCategory: String, forceSeries: Boolean? = null): List<VodItem> {
        if (arr == null) return emptyList()
        val releaseCutoff = com.primeott.app.core.AppConfig.isoDatePlusDays(7)
        val list = ArrayList<VodItem>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val tmdbId = "${obj.optInt("id", 0)}"
            if (tmdbId == "0") continue
            val posterPath = obj.optString("poster_path", "")
            if (posterPath.isEmpty() || posterPath == "null") continue
            val backdropPath = obj.optString("backdrop_path", "")
            val mediaType = obj.optString("media_type", "")
            val isTv = forceSeries ?: (mediaType == "tv" || obj.has("first_air_date") || obj.has("name"))
            if (isVodHidden(tmdbId, isTv)) continue
            val rawDate = if (isTv) obj.optString("first_air_date", "") else obj.optString("release_date", "")
            if (rawDate.isEmpty() || rawDate > releaseCutoff) continue
            val voteCount = obj.optInt("vote_count", 0)
            if (voteCount < 10) continue

            val title = if (isTv) {
                obj.optString("name").ifEmpty { obj.optString("original_name", "Series") }
            } else {
                obj.optString("title").ifEmpty { obj.optString("original_title", "Movie") }
            }
            val vote = obj.optDouble("vote_average", 7.2)
            val rating = String.format(Locale.US, "%.1f", if (vote > 0.1) vote else 7.2)
            val year = if (rawDate.length >= 4) rawDate.take(4) else "2026"
            val overview = obj.optString("overview", "")
            val posterUrl = "$TMDB_POSTER_BASE$posterPath"
            val backdropUrl = if (backdropPath.isNotEmpty() && backdropPath != "null") "$TMDB_BACKDROP_BASE$backdropPath" else posterUrl
            val genresText = mapTmdbGenreIdsToText(obj.optJSONArray("genre_ids"), defaultCategory)

            list.add(
                VodItem(
                    id = tmdbId,
                    title = title,
                    category = genresText,
                    rating = rating,
                    year = year,
                    posterUrl = posterUrl,
                    streamUrls = emptyList(),
                    isSeries = isTv,
                    description = overview,
                    backdropUrl = backdropUrl,
                    releaseDateIso = rawDate
                )
            )
        }
        return list
    }

    suspend fun fetchHomeSections(): HomeCatalogSections = coroutineScope {
        cachedHomeSections?.let { return@coroutineScope it }
        val langQ = tmdbLangParam()

        val dTrendingDay: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/trending/all/day?api_key=$TMDB_API_KEY&$langQ&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Trending")
            } catch (_: Exception) { emptyList() }
        }

        val dTrendingWeek: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/trending/all/week?api_key=$TMDB_API_KEY&$langQ&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Top 10")
            } catch (_: Exception) { emptyList() }
        }

        val dPopMovies: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val r1 = fastGet("https://api.themoviedb.org/3/movie/popular?api_key=$TMDB_API_KEY&$langQ&page=1")
                val r2 = fastGet("https://api.themoviedb.org/3/movie/now_playing?api_key=$TMDB_API_KEY&$langQ&page=1")
                val l1 = parseTmdbArrayToVodList(JSONObject(r1).optJSONArray("results"), "Movie", false)
                val l2 = parseTmdbArrayToVodList(JSONObject(r2).optJSONArray("results"), "Movie", false)
                (l1 + l2).distinctBy { it.id }
            } catch (_: Exception) { emptyList() }
        }

        val dPopTv: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val r1 = fastGet("https://api.themoviedb.org/3/tv/popular?api_key=$TMDB_API_KEY&$langQ&page=1")
                val r2 = fastGet("https://api.themoviedb.org/3/tv/on_the_air?api_key=$TMDB_API_KEY&$langQ&page=1")
                val l1 = parseTmdbArrayToVodList(JSONObject(r1).optJSONArray("results"), "TV Show", true)
                val l2 = parseTmdbArrayToVodList(JSONObject(r2).optJSONArray("results"), "TV Show", true)
                (l1 + l2).distinctBy { it.id }
            } catch (_: Exception) { emptyList() }
        }

        val dTopMovies: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/movie/top_rated?api_key=$TMDB_API_KEY&$langQ&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Top Rated", false)
            } catch (_: Exception) { emptyList() }
        }

        val dTopTv: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/tv/top_rated?api_key=$TMDB_API_KEY&$langQ&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Top Rated TV", true)
            } catch (_: Exception) { emptyList() }
        }

        val dAwards: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/discover/movie?api_key=$TMDB_API_KEY&$langQ&sort_by=vote_average.desc&vote_count.gte=4500&page=2")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Award Winners", false)
            } catch (_: Exception) { emptyList() }
        }

        val dTurkish: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/discover/tv?api_key=$TMDB_API_KEY&$langQ&with_origin_country=TR&sort_by=popularity.desc&$RELEASED_TV_FILTER&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Turkish Drama", true)
            } catch (_: Exception) { emptyList() }
        }

        val dKorean: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/discover/tv?api_key=$TMDB_API_KEY&$langQ&with_origin_country=KR&sort_by=popularity.desc&$RELEASED_TV_FILTER&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Korean Drama", true)
            } catch (_: Exception) { emptyList() }
        }

        val dAction: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/discover/movie?api_key=$TMDB_API_KEY&$langQ&with_genres=28,53&sort_by=popularity.desc&$RELEASED_MOVIE_FILTER&page=2")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Action & Thriller", false)
            } catch (_: Exception) { emptyList() }
        }

        val dAnime: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/discover/tv?api_key=$TMDB_API_KEY&$langQ&with_genres=16&with_origin_country=JP&sort_by=popularity.desc&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Anime", true)
            } catch (_: Exception) { emptyList() }
        }

        val dSciFi: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/discover/movie?api_key=$TMDB_API_KEY&$langQ&with_genres=878,14&sort_by=popularity.desc&$RELEASED_MOVIE_FILTER&page=2")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Sci-Fi & Fantasy", false)
            } catch (_: Exception) { emptyList() }
        }

        val dDocs: Deferred<List<VodItem>> = async(Dispatchers.IO) {
            try {
                val raw = fastGet("https://api.themoviedb.org/3/discover/movie?api_key=$TMDB_API_KEY&$langQ&with_genres=99&sort_by=popularity.desc&$RELEASED_MOVIE_FILTER&page=1")
                parseTmdbArrayToVodList(JSONObject(raw).optJSONArray("results"), "Documentary", false)
            } catch (_: Exception) { emptyList() }
        }

        val rawTrendingDay = dTrendingDay.await()
        val rawTrendingWeek = dTrendingWeek.await()
        val rawPopMovies = dPopMovies.await()
        val rawPopTv = dPopTv.await()
        val rawTopMovies = dTopMovies.await()
        val rawTopTv = dTopTv.await()
        val rawAwards = dAwards.await()
        val turkishDrama = dTurkish.await()
        val koreanDrama = dKorean.await()
        val rawAction = dAction.await()
        val animeShows = dAnime.await()
        val rawSciFi = dSciFi.await()
        val documentaries = dDocs.await()

        // Cross-row deduplication so every Home row has genuinely distinct TMDB covers!
        val usedIds = HashSet<String>()
        fun takeDistinct(source: List<VodItem>, fallback: List<VodItem> = emptyList(), maxCount: Int = 20): List<VodItem> {
            val fresh = source.filter { it.id !in usedIds }.distinctBy { it.id }
            val chosen = if (fresh.size >= 8) {
                fresh.take(maxCount)
            } else {
                (fresh + source.filter { it.id in usedIds } + fallback)
                    .distinctBy { it.id }
                    .take(maxCount)
            }
            chosen.take(10).forEach { usedIds.add(it.id) }
            return chosen
        }

        val top10Today = (rawTrendingDay.take(10).ifEmpty { rawTrendingWeek.take(10) }).distinctBy { it.id }.take(10)
        val heroList = (rawTrendingDay.take(6) + rawPopMovies.take(4)).distinctBy { it.id }.take(8)
        top10Today.forEach { usedIds.add(it.id) }

        val trendingDistinct = takeDistinct(rawTrendingWeek + rawTrendingDay, rawPopMovies)
        val popMoviesDistinct = takeDistinct(rawPopMovies, rawTrendingWeek)
        val popTvDistinct = takeDistinct(rawPopTv, rawTopTv)
        val awardsDistinct = takeDistinct(rawAwards, rawTopMovies)
        val topMoviesDistinct = takeDistinct(rawTopMovies, rawAwards)
        val topTvDistinct = takeDistinct(rawTopTv, rawPopTv)
        val actionDistinct = takeDistinct(rawAction, rawPopMovies)
        val scifiDistinct = takeDistinct(rawSciFi, rawPopMovies)

        // Curated high-rated spotlight cards for "We think you'll love this!" (Screenshot 2 & 6)
        val featuredSpotlight = (topTvDistinct.take(4) + awardsDistinct.take(4) + topMoviesDistinct.take(3))
            .distinctBy { it.id }
            .filter { it.backdropUrl.isNotBlank() || it.posterUrl.isNotBlank() }
            .take(8)

        val result = HomeCatalogSections(
            heroItems = heroList,
            top10Today = top10Today,
            trendingToday = trendingDistinct,
            popularMovies = popMoviesDistinct,
            popularTvShows = popTvDistinct,
            awardWinners = awardsDistinct,
            featuredSpotlight = featuredSpotlight,
            topRatedMovies = topMoviesDistinct,
            topRatedTv = topTvDistinct,
            turkishDrama = turkishDrama,
            koreanDrama = koreanDrama,
            actionMovies = actionDistinct,
            animeShows = animeShows,
            sciFiMovies = scifiDistinct,
            documentaries = documentaries
        )
        if (heroList.isNotEmpty()) {
            cachedHomeSections = result
        }
        result
    }

    suspend fun fetchVodCatalogPage(
        isSeries: Boolean,
        page: Int,
        filterCode: String = "",
        sortMode: String = "POPULAR",
        yearCode: String = "ALL",
        languageCode: String = "ALL"
    ): List<VodItem> = withContext(Dispatchers.IO) {
        try {
            val safePage = page.coerceIn(1, 500)
            val media = if (isSeries) "tv" else "movie"
            val baseReleaseFilter = if (isSeries) RELEASED_TV_FILTER else RELEASED_MOVIE_FILTER
            val langQ = tmdbLangParam()
            val hasYearFilter = yearCode.isNotBlank() && yearCode != "ALL"
            val hasLangFilter = languageCode.isNotBlank() && languageCode != "ALL"
            val hasGenreFilter = filterCode.isNotBlank() && filterCode != "ALL"

            if (!isSeries && sortMode == "UPCOMING" && !hasGenreFilter && !hasYearFilter && !hasLangFilter) {
                return@withContext fetchComingSoonMovies(safePage)
            }

            val url = if (!hasGenreFilter && !hasYearFilter && !hasLangFilter) {
                when (sortMode) {
                    "TRENDING" -> "https://api.themoviedb.org/3/trending/$media/week?api_key=$TMDB_API_KEY&$langQ&page=$safePage"
                    "TOP_RATED" -> "https://api.themoviedb.org/3/$media/top_rated?api_key=$TMDB_API_KEY&$langQ&page=$safePage"
                    "LATEST" -> {
                        val latestSort = if (isSeries) "first_air_date.desc" else "primary_release_date.desc"
                        "https://api.themoviedb.org/3/discover/$media?api_key=$TMDB_API_KEY&$langQ&sort_by=$latestSort&vote_count.gte=15&$baseReleaseFilter&page=$safePage"
                    }
                    "UPCOMING" -> "https://api.themoviedb.org/3/tv/on_the_air?api_key=$TMDB_API_KEY&$langQ&page=$safePage"
                    "NOW_PLAYING" -> if (isSeries) {
                        "https://api.themoviedb.org/3/tv/airing_today?api_key=$TMDB_API_KEY&$langQ&page=$safePage"
                    } else {
                        "https://api.themoviedb.org/3/movie/now_playing?api_key=$TMDB_API_KEY&$langQ&page=$safePage"
                    }
                    else -> "https://api.themoviedb.org/3/$media/popular?api_key=$TMDB_API_KEY&$langQ&page=$safePage"
                }
            } else {
                val dateField = if (isSeries) "first_air_date" else "primary_release_date"
                val sortParam = when (sortMode) {
                    "TOP_RATED" -> "vote_average.desc&vote_count.gte=80"
                    "LATEST", "UPCOMING" -> "${dateField}.desc&vote_count.gte=5"
                    "TRENDING" -> "popularity.desc"
                    else -> "popularity.desc"
                }
                val trendingWindow = if (sortMode == "TRENDING" && !hasYearFilter) {
                    "&$dateField.gte=${com.primeott.app.core.AppConfig.isoDatePlusDays(-180)}"
                } else ""

                val extraGenreOrLang = if (hasGenreFilter) {
                    when (filterCode) {
                        "TOP_MOVIE", "TOP_TV" -> "&vote_count.gte=200"
                        "TR" -> "&with_original_language=tr"
                        "KR" -> "&with_original_language=ko"
                        "ACTION" -> if (isSeries) "&with_genres=10759" else "&with_genres=28"
                        "ANIME" -> "&with_genres=16"
                        "SCIFI" -> if (isSeries) "&with_genres=10765" else "&with_genres=878"
                        "DOC" -> "&with_genres=99"
                        else -> "&with_genres=$filterCode"
                    }
                } else ""

                val yearParams = if (hasYearFilter) {
                    com.primeott.app.presentation.sections.StreamingProFilters.buildYearDateQueryParams(yearCode, isSeries)
                } else ""
                val effectiveDateFilter = if (hasYearFilter) yearParams else "&$baseReleaseFilter$trendingWindow"
                val langFilterParam = if (hasLangFilter && !extraGenreOrLang.contains("with_original_language=")) {
                    "&with_original_language=$languageCode"
                } else ""

                "https://api.themoviedb.org/3/discover/$media?api_key=$TMDB_API_KEY&$langQ&sort_by=$sortParam$effectiveDateFilter$extraGenreOrLang$langFilterParam&page=$safePage"
            }

            val raw = fastGet(url)
            val arr = JSONObject(raw).optJSONArray("results")
            parseTmdbArrayToVodList(arr, if (isSeries) "Series" else "Movie", isSeries)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * جلب الأفلام القادمة فعلياً في المستقبل فقط (release_date > اليوم) بدون أي أفلام صدرت مسبقاً.
     * يعرض تاريخ الإصدار الحقيقي المرتّب (مثل 18 May 2027) بدلاً من أفلام موجودة حالياً.
     */
    suspend fun fetchComingSoonMovies(page: Int = 1): List<VodItem> = withContext(Dispatchers.IO) {
        try {
            val todayIso = com.primeott.app.core.AppConfig.isoDatePlusDays(0)
            val tomorrowIso = com.primeott.app.core.AppConfig.isoDatePlusDays(1)
            val horizonIso = com.primeott.app.core.AppConfig.isoDatePlusDays(365)
            val safePage = page.coerceIn(1, 20)

            val url = "https://api.themoviedb.org/3/discover/movie?api_key=$TMDB_API_KEY&${tmdbLangParam()}" +
                "&primary_release_date.gte=$tomorrowIso" +
                "&primary_release_date.lte=$horizonIso" +
                "&sort_by=popularity.desc" +
                "&with_release_type=2|3" +
                "&include_adult=false" +
                "&page=$safePage"

            val raw = fastGet(url)
            val arr = JSONObject(raw).optJSONArray("results") ?: return@withContext emptyList()
            val out = ArrayList<VodItem>(arr.length())
            val inFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outFmt = java.text.SimpleDateFormat("dd MMM yyyy", Locale.US)

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tmdbId = "${obj.optInt("id", 0)}"
                if (tmdbId == "0") continue
                if (isVodHidden(tmdbId, false)) continue

                val rawDate = obj.optString("release_date", "").trim()
                // Strict future-only guard: never show movies already released today or earlier!
                if (rawDate.length < 10 || rawDate <= todayIso) continue

                val posterPath = obj.optString("poster_path", "")
                val backdropPath = obj.optString("backdrop_path", "")
                if ((posterPath.isEmpty() || posterPath == "null") &&
                    (backdropPath.isEmpty() || backdropPath == "null")
                ) continue

                val title = obj.optString("title").ifEmpty { obj.optString("original_title", "") }.trim()
                if (title.isEmpty()) continue

                val formattedDate = runCatching {
                    val parsed = inFmt.parse(rawDate)
                    if (parsed != null) outFmt.format(parsed) else rawDate
                }.getOrDefault(rawDate)

                val posterUrl = if (posterPath.isNotEmpty() && posterPath != "null") "$TMDB_POSTER_BASE$posterPath" else ""
                val backdropUrl = if (backdropPath.isNotEmpty() && backdropPath != "null") "$TMDB_BACKDROP_BASE$backdropPath" else posterUrl
                val genresText = mapTmdbGenreIdsToText(obj.optJSONArray("genre_ids"), "Coming Soon")

                out.add(
                    VodItem(
                        id = tmdbId,
                        title = title,
                        category = genresText,
                        rating = "Soon",
                        year = formattedDate,
                        posterUrl = posterUrl.ifBlank { backdropUrl },
                        streamUrls = emptyList(),
                        isSeries = false,
                        description = obj.optString("overview", ""),
                        backdropUrl = backdropUrl.ifBlank { posterUrl }
                    )
                )
            }
            out.distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun normalizeSearchText(raw: String): String {
        val lower = raw.trim().lowercase(java.util.Locale.ROOT)
        if (lower.isEmpty()) return ""
        val sb = StringBuilder(lower.length)
        var prevChar = '\u0000'
        var repeatCount = 0
        for (ch in lower) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                'é', 'è', 'ê', 'ë' -> 'e'
                'à', 'â', 'ä', 'á' -> 'a'
                'î', 'ï', 'í' -> 'i'
                'ô', 'ö', 'ó' -> 'o'
                'ù', 'û', 'ü', 'ú' -> 'u'
                'ç' -> 'c'
                'ñ' -> 'n'
                '\u064B', '\u064C', '\u064D', '\u064E', '\u064F', '\u0650', '\u0651', '\u0652', '\u0640' -> continue
                else -> if (ch.isLetterOrDigit() || ch == ' ') ch else ' '
            }
            if (mapped == ' ') {
                if (sb.isNotEmpty() && sb[sb.length - 1] != ' ') sb.append(' ')
                prevChar = ' '
                repeatCount = 0
            } else {
                if (mapped == prevChar) {
                    repeatCount++
                    if (repeatCount >= 2) continue // collapse spiiiderman -> spiiderman / spiderman
                } else {
                    prevChar = mapped
                    repeatCount = 1
                }
                sb.append(mapped)
            }
        }
        return sb.toString().trim()
    }

    private fun collapseAllRepeats(text: String): String {
        val sb = StringBuilder(text.length)
        var prev = '\u0000'
        for (ch in text) {
            if (ch != prev || ch == ' ') sb.append(ch)
            prev = ch
        }
        return sb.toString()
    }

    private fun levenshteinDist(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val m = a.length
        val n = b.length
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..n) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    private fun diceBigramScore(a: String, b: String): Double {
        if (a.length < 2 || b.length < 2) return if (a == b) 1.0 else 0.0
        val ba = HashSet<String>()
        for (i in 0 until a.length - 1) ba.add(a.substring(i, i + 2))
        var hits = 0
        val totalB = b.length - 1
        for (i in 0 until totalB) {
            if (ba.contains(b.substring(i, i + 2))) hits++
        }
        return (2.0 * hits) / (ba.size + totalB).coerceAtLeast(1)
    }

    private fun fuzzyTitleMatchScore(normQuery: String, candidateTitle: String): Double {
        val normTitle = normalizeSearchText(candidateTitle)
        if (normQuery.isEmpty() || normTitle.isEmpty()) return 0.0
        if (normTitle == normQuery) return 100.0
        if (normTitle.startsWith(normQuery)) return 92.0
        if (normTitle.contains(normQuery)) return 82.0

        val qNoSpace = normQuery.replace(" ", "")
        val tNoSpace = normTitle.replace(" ", "")
        if (tNoSpace.contains(qNoSpace)) return 86.0

        val qCompact = collapseAllRepeats(qNoSpace)
        val tCompact = collapseAllRepeats(tNoSpace)
        if (tCompact.contains(qCompact)) return 80.0

        val qTokens = normQuery.split(" ").filter { it.length >= 2 }
        val tTokens = normTitle.split(" ").filter { it.isNotEmpty() }
        var tokenScore = 0.0
        if (qTokens.isNotEmpty() && tTokens.isNotEmpty()) {
            var matchedSum = 0.0
            for (qt in qTokens) {
                var best = 0.0
                for (tt in tTokens) {
                    val s = when {
                        tt == qt -> 1.0
                        tt.startsWith(qt) || qt.startsWith(tt) -> 0.90
                        else -> {
                            val dist = levenshteinDist(qt, tt)
                            val maxL = maxOf(qt.length, tt.length).coerceAtLeast(1)
                            val levSim = 1.0 - (dist.toDouble() / maxL)
                            maxOf(levSim, diceBigramScore(qt, tt))
                        }
                    }
                    if (s > best) best = s
                }
                matchedSum += best
            }
            tokenScore = (matchedSum / qTokens.size) * 76.0
        }

        val fullMax = maxOf(qNoSpace.length, tNoSpace.length).coerceAtLeast(1)
        val fullLev = (1.0 - levenshteinDist(qNoSpace, tNoSpace).toDouble() / fullMax) * 72.0
        val bigram = diceBigramScore(qCompact, tCompact) * 74.0
        return maxOf(tokenScore, fullLev, bigram)
    }

    private fun buildSmartSearchQueryVariants(rawQuery: String): List<String> {
        val out = LinkedHashSet<String>()
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return emptyList()
        out.add(trimmed)

        val norm = normalizeSearchText(trimmed)
        if (norm.isNotEmpty()) out.add(norm)

        val collapsed = collapseAllRepeats(norm)
        if (collapsed.isNotEmpty()) out.add(collapsed)

        // Common glued superhero/franchise compound words & frequent misspellings
        val spacedCompound = norm
            .replace(Regex("(spider|iron|bat|super|ant|aqu|dead|cat|wonder|black|fast|dark|star|squid|money|stranger|breaking|game|harry|lord|john|aveng|trans|jurass|interst)"), "$1 ")
            .replace(Regex("\\s+"), " ").trim()
        if (spacedCompound.length >= 3) out.add(spacedCompound)

        // Common phonetic typo repairs (e.g. batmen -> batman, avengar -> avenger, strangar -> stranger, interstelar -> interstellar)
        val phoneticFixed = norm
            .replace("ph", "f")
            .replace("z", "s")
            .replace("k", "c")
        if (phoneticFixed != norm && phoneticFixed.length >= 4) out.add(phoneticFixed)

        return out.filter { it.length >= 2 }.take(4)
    }

    private fun buildFallbackStemQueries(rawQuery: String): List<String> {
        val norm = collapseAllRepeats(normalizeSearchText(rawQuery))
        if (norm.length < 3) return emptyList()
        val stems = LinkedHashSet<String>()
        val tokens = norm.split(" ").filter { it.length >= 3 }.sortedByDescending { it.length }

        // 1. Strongest token alone (helps when second word is misspelled, e.g. "stranger thingz" -> "stranger")
        if (tokens.size >= 2) {
            stems.add(tokens[0])
            if (tokens[1].length >= 4) stems.add(tokens[1])
        }
        // 2. Prefix stem of longest word (helps when ending is misspelled, e.g. "interstelar" -> "interst", "avengars" -> "aveng")
        val primary = tokens.firstOrNull() ?: norm
        if (primary.length >= 6) {
            stems.add(primary.take(primary.length - 2))
            stems.add(primary.take(4))
        } else if (primary.length in 4..5) {
            stems.add(primary.take(3))
        }
        // 3. Drop middle typo letter for single-word queries (e.g. "spidr" / "bteman")
        if (tokens.size == 1 && primary.length >= 5) {
            stems.add(primary.substring(0, 3))
        }
        return stems.filter { it.length >= 3 }.take(4)
    }

    suspend fun searchTmdbCatalog(query: String, filterType: String = "ALL"): List<VodItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        try {
            val endpoint = when (filterType) {
                "MOVIES" -> "search/movie"
                "SERIES" -> "search/tv"
                else -> "search/multi"
            }
            val forceSeriesFlag: Boolean? = when (filterType) {
                "MOVIES" -> false
                "SERIES" -> true
                else -> null
            }
            val appLang = tmdbLangParam()
            val normQuery = normalizeSearchText(trimmed)

            fun fetchQuery(qText: String, langParam: String): List<VodItem> = runCatching {
                val enc = URLEncoder.encode(qText, "UTF-8")
                val url = "https://api.themoviedb.org/3/$endpoint?api_key=$TMDB_API_KEY&$langParam&query=$enc&page=1"
                val raw = fastGet(url)
                if (raw.isBlank()) return emptyList()
                val arr = JSONObject(raw).optJSONArray("results")
                parseTmdbArrayToVodList(arr, "Search", forceSeriesFlag)
            }.getOrDefault(emptyList())

            val collected = LinkedHashMap<String, VodItem>()
            fun absorb(items: List<VodItem>) {
                for (item in items) {
                    if (filterType == "MOVIES" && item.isSeries) continue
                    if (filterType == "SERIES" && !item.isSeries) continue
                    val existing = collected[item.id]
                    if (existing == null || (existing.posterUrl.isBlank() && item.posterUrl.isNotBlank())) {
                        collected[item.id] = item
                    }
                }
            }

            // Stage 1: Parallel exact + normalized + English-fallback TMDB searches
            val primaryVariants = buildSmartSearchQueryVariants(trimmed)
            val stage1Lists = kotlinx.coroutines.coroutineScope {
                val jobs = ArrayList<kotlinx.coroutines.Deferred<List<VodItem>>>()
                jobs.add(async(Dispatchers.IO) { fetchQuery(trimmed, appLang) })
                if (!appLang.contains("en-US", ignoreCase = true)) {
                    jobs.add(async(Dispatchers.IO) { fetchQuery(trimmed, "language=en-US") })
                }
                primaryVariants.drop(1).take(2).forEach { variant ->
                    jobs.add(async(Dispatchers.IO) { fetchQuery(variant, appLang) })
                }
                jobs.map { it.await() }
            }
            stage1Lists.forEach { absorb(it) }

            // Stage 2: If few hits (likely typo/misspelling!), fire smart token/prefix fallback queries in parallel
            if (collected.size < 6) {
                val stems = buildFallbackStemQueries(trimmed)
                if (stems.isNotEmpty()) {
                    val stage2Lists = kotlinx.coroutines.coroutineScope {
                        stems.map { stem ->
                            async(Dispatchers.IO) {
                                val res = fetchQuery(stem, appLang)
                                if (res.isNotEmpty()) res else fetchQuery(stem, "language=en-US")
                            }
                        }.map { it.await() }
                    }
                    stage2Lists.forEach { absorb(it) }
                }
            }

            // Stage 3: Merge fuzzy matches from local cached Home & Platform catalogs
            val localPool = ArrayList<VodItem>()
            cachedHomeSections?.let { h ->
                localPool.addAll(h.heroItems)
                localPool.addAll(h.top10Today)
                localPool.addAll(h.trendingToday)
                localPool.addAll(h.popularMovies)
                localPool.addAll(h.popularTvShows)
                localPool.addAll(h.topRatedMovies)
                localPool.addAll(h.topRatedTv)
                localPool.addAll(h.actionMovies)
                localPool.addAll(h.animeShows)
                localPool.addAll(h.sciFiMovies)
                localPool.addAll(h.turkishDrama)
                localPool.addAll(h.koreanDrama)
            }
            platformCatalogCache.values.forEach { localPool.addAll(it) }
            localPool.forEach { item ->
                if (filterType == "MOVIES" && item.isSeries) return@forEach
                if (filterType == "SERIES" && !item.isSeries) return@forEach
                val score = fuzzyTitleMatchScore(normQuery, item.title)
                if (score >= 48.0) {
                    collected.putIfAbsent(item.id, item)
                }
            }

            // Stage 4: Rerank all candidates by Smart Fuzzy Relevance + Poster availability + Rating
            collected.values
                .sortedWith(
                    compareByDescending<VodItem> {
                        val fuzzy = fuzzyTitleMatchScore(normQuery, it.title)
                        val posterBonus = if (it.posterUrl.isNotBlank()) 12.0 else 0.0
                        val ratingBonus = (it.rating.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 10.0) * 0.8
                        fuzzy + posterBonus + ratingBonus
                    }
                )
                .take(40)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private val platformCatalogCache = java.util.concurrent.ConcurrentHashMap<String, List<VodItem>>()

    /**
     * جلب أفلام ومسلسلات كل منصة بث بدقة عالية مع دعم نظام التصفية الاحترافي
     * (Popular / Trending / Top Rated / Latest + Genre + Release Year + Language).
     */
    suspend fun fetchPlatformCatalogPage(
        platformId: String,
        isSeries: Boolean,
        page: Int,
        networkIds: String,
        providerIds: String,
        watchRegion: String = "US",
        useProviderOnlyForTv: Boolean = false,
        excludeTalkAndKids: Boolean = true,
        minVoteCount: Int = 15,
        sortMode: String = "POPULAR",
        genreId: String = "ALL",
        yearCode: String = "ALL",
        languageCode: String = "ALL"
    ): List<VodItem> = withContext(Dispatchers.IO) {
        val safePage = page.coerceIn(1, 50)
        val langCode = tmdbLanguageCode()
        val langQ = "language=$langCode"
        val cacheKey = "${langCode}_${platformId}_${if (isSeries) "tv" else "mov"}_${sortMode}_${genreId}_${yearCode}_${languageCode}_$safePage"
        platformCatalogCache[cacheKey]?.let { if (it.isNotEmpty()) return@withContext it }

        val todayIso = com.primeott.app.core.AppConfig.todayIso()
        val encNetworks = URLEncoder.encode(networkIds, "UTF-8")
        val encProviders = URLEncoder.encode(providerIds, "UTF-8")
        val withoutGenres = if (excludeTalkAndKids) "&without_genres=10767,10763,10762,10764" else ""

        val dateField = if (isSeries) "first_air_date" else "primary_release_date"
        val hasYearFilter = yearCode.isNotBlank() && yearCode != "ALL"
        val yearBounds = if (hasYearFilter) {
            com.primeott.app.presentation.sections.StreamingProFilters.buildYearDateQueryParams(yearCode, isSeries)
        } else ""
        val trendingWindow = if (sortMode == "TRENDING" && !hasYearFilter) {
            "&$dateField.gte=${com.primeott.app.core.AppConfig.isoDatePlusDays(-210)}"
        } else ""
        val dateBoundsParam = if (hasYearFilter) yearBounds else "&$dateField.lte=$todayIso$trendingWindow"

        val genreParam = if (genreId.isNotBlank() && genreId != "ALL") "&with_genres=$genreId" else ""
        val origLangParam = if (languageCode.isNotBlank() && languageCode != "ALL") "&with_original_language=$languageCode" else ""

        val effectiveMinVotes = when (sortMode) {
            "TOP_RATED" -> maxOf(minVoteCount, 60)
            "LATEST" -> minOf(minVoteCount, 5)
            else -> if (hasYearFilter || genreParam.isNotEmpty() || origLangParam.isNotEmpty()) minOf(minVoteCount, 5) else minVoteCount
        }
        val voteFilter = if (effectiveMinVotes > 0) "&vote_count.gte=$effectiveMinVotes" else ""
        val sortByParam = when (sortMode) {
            "TOP_RATED" -> "vote_average.desc"
            "LATEST" -> "$dateField.desc"
            else -> "popularity.desc"
        }

        val extraFilters = "$genreParam$origLangParam$dateBoundsParam&sort_by=$sortByParam"

        fun parseDiscover(url: String, catLabel: String): List<VodItem> {
            return runCatching {
                val raw = fastGet(url)
                if (raw.isBlank()) return emptyList()
                val arr = JSONObject(raw).optJSONArray("results")
                parseTmdbArrayToVodList(arr, catLabel, isSeries)
                    .filter { it.posterUrl.isNotBlank() }
            }.getOrDefault(emptyList())
        }

        val results: List<VodItem> = if (isSeries) {
            val primaryUrl = if (useProviderOnlyForTv || networkIds.isBlank()) {
                "https://api.themoviedb.org/3/discover/tv?api_key=$TMDB_API_KEY&$langQ" +
                    "&with_watch_providers=$encProviders&watch_region=$watchRegion&with_watch_monetization_types=flatrate" +
                    "$withoutGenres$voteFilter$extraFilters&page=$safePage"
            } else {
                "https://api.themoviedb.org/3/discover/tv?api_key=$TMDB_API_KEY&$langQ" +
                    "&with_networks=$encNetworks&with_type=4%7C2$withoutGenres$voteFilter" +
                    "$extraFilters&page=$safePage"
            }
            var list = parseDiscover(primaryUrl, "Series")
            if (list.size < 4 && providerIds.isNotBlank()) {
                val fallbackUrl = "https://api.themoviedb.org/3/discover/tv?api_key=$TMDB_API_KEY&$langQ" +
                    "&with_watch_providers=$encProviders&watch_region=$watchRegion&with_watch_monetization_types=flatrate" +
                    "$withoutGenres$extraFilters&page=$safePage"
                val extra = parseDiscover(fallbackUrl, "Series")
                list = (list + extra).distinctBy { it.id }
            }
            list
        } else {
            val regionsToTry = if (watchRegion == "SA") listOf("SA", "AE", "EG") else listOf(watchRegion)
            var list = emptyList<VodItem>()
            for (reg in regionsToTry) {
                val url = "https://api.themoviedb.org/3/discover/movie?api_key=$TMDB_API_KEY&$langQ" +
                    "&with_watch_providers=$encProviders&watch_region=$reg&with_watch_monetization_types=flatrate" +
                    "$voteFilter$extraFilters&page=$safePage"
                val found = parseDiscover(url, "Movie")
                if (found.isNotEmpty()) {
                    list = found
                    break
                }
            }
            if (list.isEmpty() && effectiveMinVotes > 0) {
                val relaxedUrl = "https://api.themoviedb.org/3/discover/movie?api_key=$TMDB_API_KEY&$langQ" +
                    "&with_watch_providers=$encProviders&watch_region=$watchRegion" +
                    "$extraFilters&page=$safePage"
                list = parseDiscover(relaxedUrl, "Movie")
            }
            list
        }

        if (results.isNotEmpty()) {
            platformCatalogCache[cacheKey] = results
        }
        return@withContext results
    }

    /**
     * بحث دقيق داخل محتوى المنصة المختارة فقط (يطابق المحمّل + يتحقق من انتماء نتائج TMDB للمنصة).
     */
    suspend fun searchPlatformCatalog(
        query: String,
        platformId: String,
        isSeries: Boolean,
        networkIds: String,
        providerIds: String,
        watchRegion: String,
        alreadyLoaded: List<VodItem>
    ): List<VodItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val langCode = tmdbLanguageCode()

        // 1. مطابقة فورية في الكتالوج المحمّل حالياً + صفحات الكاش
        val pool = LinkedHashMap<String, VodItem>()
        alreadyLoaded.forEach { pool[it.id] = it }
        for (p in 1..6) {
            platformCatalogCache["${langCode}_${platformId}_${if (isSeries) "tv" else "mov"}_$p"]?.forEach {
                pool[it.id] = it
            }
        }
        val normQ = normalizeSearchText(q)
        val localMatches = pool.values
            .map { it to fuzzyTitleMatchScore(normQ, it.title) }
            .filter { it.second >= 46.0 }
            .sortedByDescending { it.second }
            .map { it.first }

        // 2. بحث ذكي في TMDB مع التسامح مع الأخطاء الإملائية والتحقق من انتماء العمل للمنصة
        val netIdSet = networkIds.split("|", ",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        val provIdSet = providerIds.split("|", ",").mapNotNull { it.trim().toIntOrNull() }.toSet()

        val verifiedRemote = runCatching {
            val candidates = searchTmdbCatalog(q, if (isSeries) "SERIES" else "MOVIES")
                .filter { it.posterUrl.isNotBlank() }
                .take(12)

            kotlinx.coroutines.coroutineScope {
                candidates.map { candidate ->
                    async(Dispatchers.IO) {
                        if (pool.containsKey(candidate.id)) return@async candidate
                        val belongs = runCatching {
                            val type = if (isSeries) "tv" else "movie"
                            val detailRaw = fastGet(
                                "https://api.themoviedb.org/3/$type/${candidate.id}?api_key=$TMDB_API_KEY&language=$langCode&append_to_response=watch/providers"
                            )
                            val root = JSONObject(detailRaw)
                            var matched = false
                            if (isSeries && netIdSet.isNotEmpty()) {
                                val nets = root.optJSONArray("networks")
                                if (nets != null) {
                                    for (i in 0 until nets.length()) {
                                        if (netIdSet.contains(nets.optJSONObject(i)?.optInt("id", -1))) {
                                            matched = true
                                            break
                                        }
                                    }
                                }
                            }
                            if (!matched && provIdSet.isNotEmpty()) {
                                val wpResults = root.optJSONObject("watch/providers")?.optJSONObject("results")
                                val regionsToCheck = listOf(watchRegion, "US", "GB", "FR", "SA", "AE", "DZ")
                                for (reg in regionsToCheck) {
                                    val regObj = wpResults?.optJSONObject(reg) ?: continue
                                    val flatrate = regObj.optJSONArray("flatrate") ?: continue
                                    for (i in 0 until flatrate.length()) {
                                        if (provIdSet.contains(flatrate.optJSONObject(i)?.optInt("provider_id", -1))) {
                                            matched = true
                                            break
                                        }
                                    }
                                    if (matched) break
                                }
                            }
                            matched
                        }.getOrDefault(false)
                        if (belongs) candidate else null
                    }
                }.mapNotNull { it.await() }
            }
        }.getOrDefault(emptyList())

        return@withContext (localMatches + verifiedRemote).distinctBy { it.id }
    }

    suspend fun fetchMovieOrSeriesFullDetails(vod: VodItem): MovieFullDetails = withContext(Dispatchers.IO) {
        try {
            val type = if (vod.isSeries) "tv" else "movie"
            val url = "https://api.themoviedb.org/3/$type/${vod.id}?api_key=$TMDB_API_KEY&${tmdbLangParam()}&include_video_language=ar,fr,en,null&append_to_response=credits,recommendations,similar,videos,external_ids"
            val root = JSONObject(fastGet(url))

            val localizedTitle = if (vod.isSeries) {
                root.optString("name", "").ifBlank { root.optString("original_name", vod.title) }
            } else {
                root.optString("title", "").ifBlank { root.optString("original_title", vod.title) }
            }.ifBlank { vod.title }

            val originalTitle = if (vod.isSeries) {
                root.optString("original_name", "").ifBlank { localizedTitle }
            } else {
                root.optString("original_title", "").ifBlank { localizedTitle }
            }.trim()

            val imdbId = root.optString("imdb_id").ifEmpty {
                root.optJSONObject("external_ids")?.optString("imdb_id", "") ?: ""
            }

            val numSeasons = if (vod.isSeries) {
                root.optInt("number_of_seasons", 1).coerceAtLeast(1)
            } else 1

            val lastAirDateIso = if (vod.isSeries) {
                root.optString("last_air_date", "").trim().takeIf { it != "null" }.orEmpty()
            } else ""

            var latestSeasonAirDateIso = ""
            if (vod.isSeries) {
                val seasonsArr = root.optJSONArray("seasons")
                if (seasonsArr != null) {
                    var maxSeasonNum = 0
                    for (si in 0 until seasonsArr.length()) {
                        val sObj = seasonsArr.optJSONObject(si) ?: continue
                        val sNum = sObj.optInt("season_number", 0)
                        val sAir = sObj.optString("air_date", "").trim().takeIf { it != "null" }.orEmpty()
                        if (sNum > maxSeasonNum && sAir.length >= 10) {
                            maxSeasonNum = sNum
                            latestSeasonAirDateIso = sAir
                        }
                    }
                }
            }

            val crewArr = root.optJSONObject("credits")?.optJSONArray("crew") ?: JSONArray()
            val directors = LinkedHashSet<String>()
            val writers = LinkedHashSet<String>()
            for (ci in 0 until crewArr.length()) {
                val cm = crewArr.optJSONObject(ci) ?: continue
                val job = cm.optString("job", "")
                val name = cm.optString("name", "").trim()
                if (name.isEmpty()) continue
                if (job.equals("Director", true) && directors.size < 3) {
                    directors.add(name)
                } else if ((job.equals("Writer", true) || job.equals("Screenplay", true) || job.equals("Story", true)) && writers.size < 3) {
                    writers.add(name)
                }
            }
            if (vod.isSeries && directors.isEmpty()) {
                val createdBy = root.optJSONArray("created_by")
                if (createdBy != null) {
                    for (ci in 0 until minOf(createdBy.length(), 3)) {
                        val nm = createdBy.optJSONObject(ci)?.optString("name", "")?.trim().orEmpty()
                        if (nm.isNotEmpty()) directors.add(nm)
                    }
                }
            }

            val runtimeMins = if (vod.isSeries) {
                root.optJSONArray("episode_run_time")?.optInt(0, 45) ?: 45
            } else {
                root.optInt("runtime", 115)
            }
            val hours = runtimeMins / 60
            val mins = runtimeMins % 60
            val runtimeText = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"

            val genresArr = root.optJSONArray("genres") ?: JSONArray()
            val genres = ArrayList<String>()
            for (i in 0 until minOf(genresArr.length(), 3)) {
                val gName = genresArr.optJSONObject(i)?.optString("name", "") ?: ""
                if (gName.isNotEmpty()) genres.add(gName)
            }
            if (genres.isEmpty()) genres.add(vod.category.ifEmpty { "Drama" })

            val castArr = root.optJSONObject("credits")?.optJSONArray("cast") ?: JSONArray()
            val castList = ArrayList<CastMember>()
            for (i in 0 until minOf(castArr.length(), 20)) {
                val c = castArr.optJSONObject(i) ?: continue
                val profilePath = c.optString("profile_path", "")
                val profileUrl = if (profilePath.isNotEmpty() && profilePath != "null") {
                    "https://image.tmdb.org/t/p/w185$profilePath"
                } else ""
                castList.add(
                    CastMember(
                        id = "${c.optInt("id", 0)}",
                        name = c.optString("name", "Actor"),
                        character = c.optString("character", ""),
                        profileUrl = profileUrl
                    )
                )
            }

            val videosArr = root.optJSONObject("videos")?.optJSONArray("results") ?: JSONArray()
            var trailerKey = ""
            for (i in 0 until videosArr.length()) {
                val v = videosArr.optJSONObject(i) ?: continue
                if (v.optString("site").equals("YouTube", true) &&
                    (v.optString("type").equals("Trailer", true) || trailerKey.isEmpty())
                ) {
                    trailerKey = v.optString("key", "")
                    if (v.optString("type").equals("Trailer", true)) break
                }
            }

            val recArr = root.optJSONObject("recommendations")?.optJSONArray("results")
            val simArr = root.optJSONObject("similar")?.optJSONArray("results")
            val recommendedList = parseTmdbArrayToVodList(recArr, vod.category, vod.isSeries)
            val similarList = parseTmdbArrayToVodList(simArr, vod.category, vod.isSeries)

            var finalLocalizedTitle = localizedTitle
            var overview = root.optString("overview", "").trim()
            if ((overview.isBlank() || finalLocalizedTitle.isBlank()) && tmdbLanguageCode() != "en-US") {
                runCatching {
                    val enUrl = "https://api.themoviedb.org/3/$type/${vod.id}?api_key=$TMDB_API_KEY&language=en-US"
                    val enRoot = JSONObject(fastGet(enUrl))
                    val enOverview = enRoot.optString("overview", "").trim()
                    if (enOverview.isNotEmpty()) overview = enOverview
                    if (finalLocalizedTitle.isBlank()) {
                        val enTitle = if (vod.isSeries) {
                            enRoot.optString("name", "").ifBlank { enRoot.optString("original_name", "") }
                        } else {
                            enRoot.optString("title", "").ifBlank { enRoot.optString("original_title", "") }
                        }.trim()
                        if (enTitle.isNotEmpty()) finalLocalizedTitle = enTitle
                    }
                }
            }
            if (overview.isBlank()) overview = vod.description
            val backdropPath = root.optString("backdrop_path", "")
            val backdropUrl = if (backdropPath.isNotEmpty() && backdropPath != "null") "$TMDB_BACKDROP_BASE$backdropPath" else vod.posterUrl
            val releaseDateIso = if (vod.isSeries) {
                root.optString("first_air_date", "").trim()
            } else {
                root.optString("release_date", "").trim()
            }
            val tmdbStatus = root.optString("status", "").trim()

            return@withContext MovieFullDetails(
                id = vod.id,
                imdbId = imdbId,
                title = finalLocalizedTitle,
                rating = vod.rating,
                year = vod.year,
                runtimeText = runtimeText,
                genres = genres,
                overview = overview,
                posterUrl = vod.posterUrl,
                backdropUrl = backdropUrl,
                trailerYoutubeKey = trailerKey,
                cast = castList,
                recommended = recommendedList.ifEmpty { similarList },
                similar = similarList.ifEmpty { recommendedList },
                providerEmbedUrls = emptyList(),
                numberOfSeasons = numSeasons,
                releaseDateIso = releaseDateIso,
                tmdbStatus = tmdbStatus,
                originalTitle = originalTitle,
                lastAirDateIso = lastAirDateIso,
                latestSeasonAirDateIso = latestSeasonAirDateIso,
                directorNames = directors.joinToString(", "),
                writerNames = writers.joinToString(", ")
            )
        } catch (_: Exception) {
            return@withContext MovieFullDetails(
                id = vod.id,
                imdbId = "",
                title = vod.title,
                rating = vod.rating,
                year = vod.year,
                runtimeText = "1h 45m",
                genres = listOf(vod.category.ifEmpty { "Movie" }),
                overview = vod.description,
                posterUrl = vod.posterUrl,
                backdropUrl = vod.posterUrl,
                trailerYoutubeKey = "",
                cast = emptyList(),
                recommended = emptyList(),
                similar = emptyList(),
                providerEmbedUrls = emptyList(),
                numberOfSeasons = 1,
                releaseDateIso = "",
                tmdbStatus = ""
            )
        }
    }

    suspend fun fetchRealSubtitlesForMovie(
        tmdbId: String,
        imdbId: String,
        isSeries: Boolean = false,
        season: Int = 1,
        episode: Int = 1,
        forceRefresh: Boolean = false
    ): List<SubtitleTrack> = com.primeott.app.presentation.player.SubtitleEngine.fetchSubtitlesParallel(
        tmdbId = tmdbId,
        imdbId = imdbId,
        isSeries = isSeries,
        season = season,
        episode = episode,
        forceRefresh = forceRefresh
    )

    suspend fun downloadAndParseSubtitles(
        track: SubtitleTrack,
        headers: Map<String, String> = emptyMap()
    ): List<SubtitleCue> = com.primeott.app.presentation.player.SubtitleEngine.downloadAndParseSubtitle(
        track = track,
        headers = headers
    )

    fun parseSrtOrVttContent(raw: String): List<SubtitleCue> =
        com.primeott.app.presentation.player.SubtitleEngine.parseSubtitleContent(raw)

    private val bgRefreshInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val configRefreshInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * تحميل فوري من الكاش المحلي عند بدء التطبيق (0ms) بدون انتظار الشبكة
     */
    fun hydrateFromSmartCache(lang: String = SessionManager.CURRENT_APP_LANG) {
        runCatching {
            val cleanLang = lang.trim().lowercase(Locale.US).take(2).ifBlank { "ar" }
            com.primeott.app.data.local.SmartCacheManager.getConfig(cleanLang)?.let { entry ->
                applyConfigJsonString(entry.payload)
            }
            com.primeott.app.data.local.SmartCacheManager.getVodOverrides()?.let { entry ->
                applyVodOverridesJsonString(entry.payload)
            }
            com.primeott.app.data.local.SmartCacheManager.getCatalog()?.let { entry ->
                applyCatalogJsonString(entry.payload)
            }
        }
    }

    private fun applyConfigJsonString(jsonStr: String): Boolean {
        if (!jsonStr.trim().startsWith("{")) return false
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return false
        if (root.optString("status") != "success") return false

        root.optJSONObject("server")?.let { srv ->
            val host = srv.optString("host", "")
            val user = srv.optString("username", "")
            val pass = srv.optString("password", "")
            if (host.isNotBlank()) SessionManager.XTREAM_BASE_URL = host
            if (user.isNotBlank()) SessionManager.XTREAM_USER = user
            if (pass.isNotBlank()) SessionManager.XTREAM_PASS = pass
        }
        val adUrl = root.optString("ad_url", "")
        if (adUrl.isNotBlank()) SessionManager.AD_URL = adUrl
        root.optJSONObject("remote_config")?.let { rc ->
            SessionManager.ADS_ENABLED = rc.optBoolean("ads_enabled", true)
            SessionManager.AD_SECONDS = rc.optInt("ad_seconds", 10)
            SessionManager.BANNER_BADGE = rc.optString("banner_badge", SessionManager.BANNER_BADGE)
            SessionManager.BANNER_TITLE = rc.optString("banner_title", SessionManager.BANNER_TITLE)
            SessionManager.BANNER_STREAM_ID = rc.optString("banner_stream_id", "6171")
            val bgMode = rc.optString("home_bg_mode", root.optString("home_bg_mode", ""))
            if (bgMode.isNotBlank()) {
                SessionManager.HOME_BG_MODE = if (bgMode.equals("static", ignoreCase = true)) "static" else "dynamic"
            }
        }
        val topBgMode = root.optString("home_bg_mode", "")
        if (topBgMode.isNotBlank()) {
            SessionManager.HOME_BG_MODE = if (topBgMode.equals("static", ignoreCase = true)) "static" else "dynamic"
        }
        root.optJSONArray("vod_servers")?.let { vodSrvArr ->
            SessionManager.applyPanelVodServersJson(vodSrvArr)
        }

        // Remote Maintenance, Force Update, Announcement, Telegram/Support & Feature Flags
        SessionManager.applyLiveConfigJson(root)

        val matchesArr = root.optJSONArray("matches")
        if (matchesArr != null) {
            val list = mutableListOf<MatchFixture>()
            for (i in 0 until matchesArr.length()) {
                val m = matchesArr.getJSONObject(i)
                val matchId = m.optString("id", "m_$i")
                val streamId = m.optString("stream_id", "6171")
                val altId = m.optString("alt_stream_id", "6172")
                val chanName = m.optString("channel_name", "beIN SPORTS 1 FHD")
                val hlsMain = "${SessionManager.XTREAM_BASE_URL}/live/${SessionManager.XTREAM_USER}/${SessionManager.XTREAM_PASS}/$streamId.m3u8"
                val tsMain = "${SessionManager.XTREAM_BASE_URL}/live/${SessionManager.XTREAM_USER}/${SessionManager.XTREAM_PASS}/$streamId.ts"
                val hlsAlt = "${SessionManager.XTREAM_BASE_URL}/live/${SessionManager.XTREAM_USER}/${SessionManager.XTREAM_PASS}/$altId.m3u8"
                list.add(
                    MatchFixture(
                        id = matchId,
                        homeTeam = m.optString("home_team"),
                        awayTeam = m.optString("away_team"),
                        matchTime = m.optString("match_time"),
                        league = m.optString("league", "League"),
                        commentator = m.optString("commentator", "Live"),
                        status = m.optString("status", "UPCOMING"),
                        channel = Channel(streamId, "sport", chanName, "", listOf(hlsMain, tsMain, hlsAlt)),
                        homeLogo = m.optString("home_logo", ""),
                        awayLogo = m.optString("away_logo", ""),
                        homeScore = m.optString("home_score", "-"),
                        awayScore = m.optString("away_score", "-"),
                        liveMinute = m.optString("live_minute", ""),
                        stadium = m.optString("stadium", "Stadium"),
                        dayTab = m.optString("day_tab", "TODAY"),
                        leagueLogo = m.optString("league_logo", ""),
                        isFavoriteMatch = favoriteMatchIds.contains(matchId)
                    )
                )
            }
            cachedMatches = list
        }
        return true
    }

    private fun applyVodOverridesJsonString(ovJson: String): Boolean {
        if (!ovJson.trim().startsWith("{")) return false
        val ovRoot = runCatching { JSONObject(ovJson) }.getOrNull() ?: return false
        val hiddenArr = ovRoot.optJSONArray("hidden") ?: return false
        val freshHidden = HashSet<String>()
        for (i in 0 until hiddenArr.length()) {
            val h = hiddenArr.optJSONObject(i) ?: continue
            val tid = h.optString("tmdb_id", "").trim()
            val mType = h.optString("media_type", "movie").trim().lowercase(Locale.US)
            if (tid.isNotEmpty()) freshHidden.add("$mType:$tid")
        }
        if (freshHidden != hiddenVodKeys) {
            hiddenVodKeys.clear()
            hiddenVodKeys.addAll(freshHidden)
            cachedHomeSections = null
        }
        return true
    }

    private fun applyCatalogJsonString(jsonStr: String): List<Category>? {
        if (!jsonStr.trim().startsWith("{")) return null
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return null
        if (root.optString("status") != "success") return null

        val catsArr = root.optJSONArray("categories") ?: JSONArray()
        val catList = ArrayList<Category>(catsArr.length())
        for (i in 0 until catsArr.length()) {
            val c = catsArr.optJSONObject(i) ?: continue
            val catIcon = c.optString("icon_url", "")
                .ifBlank { c.optString("iconUrl", "") }
                .ifBlank { c.optString("logo", "") }
                .trim()
            catList.add(
                Category(
                    id = c.optString("id").trim(),
                    name = c.optString("name").trim(),
                    iconUrl = catIcon
                )
            )
        }

        val chArr = root.optJSONArray("channels") ?: JSONArray()
        val chList = ArrayList<Channel>(chArr.length())
        channelCategoryNameMap.clear()

        for (i in 0 until chArr.length()) {
            val ch = chArr.optJSONObject(i) ?: continue
            val srcArr = ch.optJSONArray("sources") ?: JSONArray()
            val sources = ArrayList<StreamSource>()

            for (j in 0 until srcArr.length()) {
                val s = srcArr.optJSONObject(j) ?: continue
                val lbl = s.optString("label", "Server ${j + 1}").trim().ifEmpty { "Server ${j + 1}" }
                var u = s.optString("url", "").trim()
                val qArr = s.optJSONArray("qualities")
                val qList = ArrayList<QualityOption>()
                if (qArr != null) {
                    for (k in 0 until qArr.length()) {
                        val qo = qArr.optJSONObject(k) ?: continue
                        val ql = qo.optString("label", "").trim()
                        val qu = qo.optString("url", "").trim()
                        if (ql.isNotEmpty() && qu.isNotEmpty()) {
                            qList.add(QualityOption(ql, qu))
                        }
                    }
                }
                if (u.isEmpty() && qList.isNotEmpty()) {
                    u = qList.first().url
                }
                if (u.isNotEmpty()) {
                    sources.add(StreamSource(label = lbl, url = u, qualities = qList))
                }
            }

            val chId = ch.optString("id", "ch_$i").trim()
            val catId = ch.optString("category_id", "").trim()
            val catName = ch.optString("category_name", "").trim()
            channelCategoryNameMap[chId] = catName

            val chLogo = ch.optString("logo_url", "")
                .ifBlank { ch.optString("logoUrl", "") }
                .ifBlank { ch.optString("logo", "") }
                .trim()

            val preferredServer = ch.optString("preferred_server", "")
                .ifBlank { ch.optString("preferredServer", "") }
                .trim()

            val orderedSources = prioritizeChannelSources(sources, preferredServer)

            if (orderedSources.isNotEmpty()) {
                chList.add(
                    Channel(
                        id = chId,
                        categoryId = catId,
                        name = ch.optString("name", "Channel"),
                        logoUrl = chLogo,
                        streamUrls = orderedSources.map { it.url },
                        isFavorite = favoriteChannelIds.contains(chId),
                        namedSources = orderedSources,
                        preferredServer = preferredServer
                    )
                )
            }
        }

        val ver = root.optString("catalog_version", "").trim()
        if (ver.isNotEmpty()) {
            SessionManager.REMOTE_CATALOG_VERSION = ver
            com.primeott.app.data.local.SmartCacheManager.saveCatalogVersion(ver)
        }
        cachedCustomChannels = chList
        cachedCategories = catList
        return catList
    }

    /**
     * يضع السيرفر المفضّل المحدّد للقناة من لوحة التحكم في المرتبة الأولى (#1 First Choice)
     * مع الإبقاء على باقي السيرفرات كاحتياطي تلقائي. إذا كان فارغاً يحافظ على الترتيب التلقائي الحالي.
     */
    fun prioritizeChannelSources(
        sources: List<StreamSource>,
        preferredServer: String
    ): List<StreamSource> {
        val pref = preferredServer.trim()
        if (pref.isEmpty() || sources.size <= 1) return sources
        val matchIdx = sources.indexOfFirst { it.label.trim().equals(pref, ignoreCase = true) }
            .takeIf { it >= 0 }
            ?: sources.indexOfFirst { it.url.trim().equals(pref, ignoreCase = true) }
                .takeIf { it >= 0 }
            ?: sources.indexOfFirst {
                it.label.contains(pref, ignoreCase = true) || it.url.contains(pref, ignoreCase = true)
            }
        if (matchIdx <= 0) return sources
        return listOf(sources[matchIdx]) + sources.filterIndexed { idx, _ -> idx != matchIdx }
    }

    /**
     * Ultra-lightweight Instant Sync probe against GET /api/v2/catalog-version.
     * Returns true if catalog_version changed (and catalog + VOD overrides were force-refreshed).
     */
    suspend fun checkCatalogVersionAndRefreshIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        try {
            val verUrl = "${com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')}/api/v2/catalog-version"
            val jsonStr = runCatching { fastGet(verUrl) }.getOrDefault("")
            if (!jsonStr.trim().startsWith("{")) return@withContext false
            val obj = JSONObject(jsonStr)
            val remoteVer = obj.optString("catalog_version", "").trim()
            if (remoteVer.isEmpty()) return@withContext false
            val localVer = com.primeott.app.data.local.SmartCacheManager.getCatalogVersion()
                .ifBlank { SessionManager.REMOTE_CATALOG_VERSION }
            if (localVer.isNotEmpty() && localVer == remoteVer) {
                return@withContext false
            }
            com.primeott.app.data.local.SmartCacheManager.invalidateCatalogAndVod()
            fetchLiveCategories(forceRefresh = true)
            val ovUrl = "${com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')}/api/v2/vod-overrides"
            val ovJson = runCatching { fastGet(ovUrl) }.getOrDefault("")
            if (applyVodOverridesJsonString(ovJson)) {
                com.primeott.app.data.local.SmartCacheManager.saveVodOverrides(ovJson)
            }
            SessionManager.REMOTE_CATALOG_VERSION = remoteVer
            com.primeott.app.data.local.SmartCacheManager.saveCatalogVersion(remoteVer)
            return@withContext true
        } catch (_: Exception) {
            return@withContext false
        }
    }

    suspend fun syncWithCloudflare(
        lang: String = SessionManager.CURRENT_APP_LANG,
        forceRefresh: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val cleanLang = lang.trim().lowercase(Locale.US).take(2).ifBlank { "ar" }
        val cacheMgr = com.primeott.app.data.local.SmartCacheManager

        // 1. App Config — Smart Cache (60s fresh, instant hydrate + silent background refresh if stale)
        val cachedCfg = cacheMgr.getConfig(cleanLang)
        if (cachedCfg != null) {
            applyConfigJsonString(cachedCfg.payload)
        }
        val shouldFetchConfigNow = forceRefresh || cachedCfg == null
        val shouldBgRefreshConfig = !shouldFetchConfigNow && cachedCfg != null && !cachedCfg.isFresh

        val deviceAbi = android.os.Build.SUPPORTED_ABIS.firstOrNull {
            it == "arm64-v8a" || it == "armeabi-v7a"
        } ?: "universal"

        if (shouldFetchConfigNow) {
            try {
                val primaryUrl = "${com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')}/api/app/config?lang=$cleanLang&vc=${com.primeott.app.BuildConfig.VERSION_CODE}&abi=$deviceAbi"
                val jsonStr = runCatching { fastGet(primaryUrl) }.getOrDefault("")
                if (applyConfigJsonString(jsonStr)) {
                    cacheMgr.saveConfig(cleanLang, jsonStr)
                }
            } catch (_: Exception) {}
        } else if (shouldBgRefreshConfig && configRefreshInFlight.compareAndSet(false, true)) {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                try {
                    val primaryUrl = "${com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')}/api/app/config?lang=$cleanLang&vc=${com.primeott.app.BuildConfig.VERSION_CODE}&abi=$deviceAbi"
                    val jsonStr = runCatching { fastGet(primaryUrl) }.getOrDefault("")
                    if (applyConfigJsonString(jsonStr)) {
                        cacheMgr.saveConfig(cleanLang, jsonStr)
                    }
                } catch (_: Exception) {
                } finally {
                    configRefreshInFlight.set(false)
                }
            }
        }

        // 2. Hidden VOD Overrides — Smart Cache (20s fresh, version-invalidated)
        val cachedOv = cacheMgr.getVodOverrides()
        if (cachedOv != null) {
            applyVodOverridesJsonString(cachedOv.payload)
        }
        if (forceRefresh || cachedOv == null || !cachedOv.isFresh) {
            try {
                val ovUrl = "${com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')}/api/v2/vod-overrides"
                val ovJson = runCatching { fastGet(ovUrl) }.getOrDefault("")
                if (applyVodOverridesJsonString(ovJson)) {
                    cacheMgr.saveVodOverrides(ovJson)
                }
            } catch (_: Exception) {}
        }

        // 3. Direct GitHub update-manifest.json Auto-Sync (zero-panel automatic release discovery)
        syncLatestGithubManifestIfNewer(deviceAbi, forceRefresh)
    }

    @Volatile
    private var lastGithubManifestCheckMs: Long = 0L

    private fun syncLatestGithubManifestIfNewer(deviceAbi: String, force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastGithubManifestCheckMs) < 300_000L) return
        lastGithubManifestCheckMs = now

        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val manifestUrl = "https://github.com/makhloufadel2002-dotcom/PrimeOTT/releases/latest/download/update-manifest.json"
                val raw = fastGet(manifestUrl)
                if (raw.isBlank() || !raw.trimStart().startsWith("{")) return@runCatching
                val root = JSONObject(raw)
                val remoteVc = root.optInt("version_code", 0)
                val remoteVer = root.optString("version_name", "").trim()
                val localVc = com.primeott.app.BuildConfig.VERSION_CODE
                if (remoteVc <= localVc || remoteVc < SessionManager.MIN_VERSION_CODE) return@runCatching

                val abisObj = root.optJSONObject("abis")
                val abiEntry = abisObj?.optJSONObject(deviceAbi) ?: root

                val fullUrl = abiEntry.optString("full_apk_url", "").ifBlank { root.optString("full_apk_url", "") }
                if (fullUrl.isBlank()) return@runCatching

                val manifestPatchUrl = abiEntry.optString("patch_url", "").trim()
                val needsMerge = remoteVc > SessionManager.MIN_VERSION_CODE ||
                    SessionManager.REMOTE_UPDATE_URL != fullUrl ||
                    (SessionManager.PATCH_URL.isBlank() && manifestPatchUrl.isNotBlank()) ||
                    SessionManager.FULL_APK_SHA256.isBlank()
                if (!needsMerge) return@runCatching

                SessionManager.MIN_VERSION_CODE = remoteVc
                SessionManager.REMOTE_UPDATE_VERSION = remoteVc
                if (remoteVer.isNotBlank()) SessionManager.LATEST_VERSION_NAME = remoteVer
                SessionManager.REMOTE_UPDATE_URL = fullUrl
                SessionManager.FULL_APK_SHA256 = abiEntry.optString("full_apk_sha256", "").trim().lowercase()
                SessionManager.FULL_APK_SIZE_BYTES = abiEntry.optLong("full_apk_size_bytes", 0L).coerceAtLeast(0L)
                SessionManager.PATCH_URL = abiEntry.optString("patch_url", "").trim()
                SessionManager.PATCH_FROM_VERSION_CODE = abiEntry.optInt("patch_from_version_code", 0).coerceAtLeast(0)
                SessionManager.PATCH_SHA256 = abiEntry.optString("patch_sha256", "").trim().lowercase()
                SessionManager.PATCH_BASE_SHA256 = abiEntry.optString("patch_base_sha256", "").trim().lowercase()
                SessionManager.PATCH_SIZE_BYTES = abiEntry.optLong("patch_size_bytes", 0L).coerceAtLeast(0L)
                SessionManager.notifyLiveConfigListeners()
            }
        }
    }

    suspend fun activateSubscription(code: String, deviceId: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("code", code)
                put("device_id", deviceId)
            }
            val (httpCode, json) = fastPostJson("${com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')}/api/app/activate", payload)
            if (httpCode in 200..299 && json.optString("status") == "success") {
                return@withContext Pair(true, json.optString("expire_date", "2028-12-31"))
            }
            return@withContext Pair(false, json.optString("message", "Invalid Code"))
        } catch (_: Exception) {
            return@withContext Pair(false, "Network Error")
        }
    }

    suspend fun fetchLiveCategories(forceRefresh: Boolean = false): List<Category> = withContext(Dispatchers.IO) {
        val cacheMgr = com.primeott.app.data.local.SmartCacheManager
        val cached = cacheMgr.getCatalog()

        // Instant hydration from disk if memory cache is empty
        if (cachedCategories.isEmpty() && cached != null && !forceRefresh) {
            applyCatalogJsonString(cached.payload)
        }

        // Fresh cache (< 20s and version unchanged): return immediately
        if (!forceRefresh && cached != null && cached.isFresh) {
            return@withContext cachedCategories
        }

        // Network fetch (instant sync or cold start), with offline fallback to cachedCategories
        try {
            val primaryUrl = "${com.primeott.app.core.AppConfig.REYZO_API_URL.trimEnd('/')}/api/v2/catalog"
            val jsonStr = runCatching { fastGet(primaryUrl) }.getOrDefault("")
            val parsed = applyCatalogJsonString(jsonStr)
            if (parsed != null) {
                cacheMgr.saveCatalog(jsonStr)
                return@withContext parsed
            }
        } catch (_: Exception) {}
        return@withContext cachedCategories
    }

    suspend fun fetchChannelsByCategory(categoryId: String): List<Channel> = withContext(Dispatchers.IO) {
        if (cachedCustomChannels.isEmpty()) {
            fetchLiveCategories()
        }
        if (categoryId.isEmpty() || categoryId == "ALL") {
            return@withContext cachedCustomChannels
        }

        val byId = cachedCustomChannels.filter { it.categoryId == categoryId }
        if (byId.isNotEmpty()) return@withContext byId

        val catName = cachedCategories.firstOrNull { it.id == categoryId }?.name ?: ""
        if (catName.isNotEmpty()) {
            val byName = cachedCustomChannels.filter {
                channelCategoryNameMap[it.id].equals(catName, ignoreCase = true)
            }
            if (byName.isNotEmpty()) return@withContext byName
        }

        return@withContext byId
    }

    suspend fun fetchMatchesFromCloudflare(): List<MatchFixture> = withContext(Dispatchers.IO) {
        syncWithCloudflare()
        return@withContext cachedMatches.map { it.copy(isFavoriteMatch = favoriteMatchIds.contains(it.id)) }
    }

    fun toggleFavorite(channelId: String, context: Context? = null) {
        context?.let { initFavorites(it) }
        if (favoriteChannelIds.contains(channelId)) {
            favoriteChannelIds.remove(channelId)
            context?.let { SessionManager.removeFavoriteVod(it, channelId) }
        } else {
            favoriteChannelIds.add(channelId)
        }
        context?.let { SessionManager.saveFavoriteIds(it, favoriteChannelIds) }
    }

    fun toggleFavoriteVod(vod: VodItem, context: Context): Boolean {
        initFavorites(context)
        val nowFav = if (favoriteChannelIds.contains(vod.id)) {
            favoriteChannelIds.remove(vod.id)
            SessionManager.removeFavoriteVod(context, vod.id)
            false
        } else {
            favoriteChannelIds.add(vod.id)
            SessionManager.saveFavoriteVod(context, vod)
            true
        }
        SessionManager.saveFavoriteIds(context, favoriteChannelIds)
        return nowFav
    }

    fun isChannelFavorite(channelId: String): Boolean = favoriteChannelIds.contains(channelId)

    fun toggleFavoriteMatch(matchId: String) {
        if (favoriteMatchIds.contains(matchId)) favoriteMatchIds.remove(matchId)
        else favoriteMatchIds.add(matchId)
    }

    suspend fun fetchActiveWatchRooms(): List<WatchRoom> = withContext(Dispatchers.IO) {
        try {
            val str = fastGet("${com.primeott.app.core.AppConfig.SOCIAL_API_URL}/api/watch/rooms")
            val json = JSONObject(str)
            val arr = json.optJSONArray("rooms") ?: return@withContext emptyList()
            val list = ArrayList<WatchRoom>(arr.length())
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                list.add(
                    WatchRoom(
                        roomId = r.optString("room_id"),
                        roomCode = r.optString("room_code"),
                        roomName = r.optString("room_name"),
                        roomIcon = r.optString("room_icon", "⚽"),
                        hostName = r.optString("host_name"),
                        isPrivate = r.optBoolean("is_private", false),
                        isLocked = r.optBoolean("is_locked", false),
                        contentType = r.optString("content_type", "LIVE"),
                        streamId = r.optString("stream_id", "6171"),
                        contentTitle = r.optString("content_title"),
                        contentPoster = r.optString("content_poster"),
                        participantCount = r.optInt("participant_count", 1),
                        inviteUrl = r.optString("invite_url"),
                        hostHandle = r.optString("host_handle"),
                        hostAvatarBase64 = r.optString("host_avatar"),
                        hostVerified = r.optBoolean("host_verified", false),
                        hostBadge = r.optString("host_badge", "")
                    )
                )
            }
            return@withContext list
        } catch (_: Exception) {
            return@withContext emptyList()
        }
    }

    suspend fun createWatchRoom(
        deviceId: String,
        userName: String,
        roomName: String,
        roomIcon: String,
        isPrivate: Boolean,
        password: String,
        allowGuestsControl: Boolean,
        contentType: String,
        streamId: String,
        contentTitle: String,
        contentPoster: String,
        streamUrl: String,
        userHandle: String = ""
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("device_id", deviceId)
                put("user_name", userName)
                put("user_handle", userHandle)
                put("room_name", roomName)
                put("room_icon", roomIcon)
                put("is_private", isPrivate)
                put("password", password)
                put("allow_guests_control", allowGuestsControl)
                put("content_type", contentType)
                put("stream_id", streamId)
                put("content_title", contentTitle)
                put("content_poster", contentPoster)
                put("stream_url", streamUrl)
            }
            val (code, json) = fastPostJson("${com.primeott.app.core.AppConfig.SOCIAL_API_URL}/api/watch/create", payload)
            if (code in 200..299 && json.optString("status") == "success") {
                return@withContext Pair(true, json.optString("room_code"))
            }
            return@withContext Pair(false, json.optString("message", "Error creating room"))
        } catch (_: Exception) {
            return@withContext Pair(false, "Network Error")
        }
    }

    suspend fun joinWatchRoom(
        codeOrId: String,
        deviceId: String,
        userName: String,
        password: String = "",
        userHandle: String = ""
    ): RoomSyncResult = withContext(Dispatchers.IO) {
        try {
            val cleanCode = codeOrId
                .substringAfterLast("/join/")
                .substringAfterLast("code=")
                .substringBefore("&")
                .trim()
                .uppercase()
            val payload = JSONObject().apply {
                put("room_code", cleanCode)
                put("room_id", cleanCode)
                put("device_id", deviceId)
                put("user_name", userName)
                put("user_handle", userHandle)
                put("password", password)
            }
            val (_, json) = fastPostJson("${com.primeott.app.core.AppConfig.SOCIAL_API_URL}/api/watch/join", payload)
            return@withContext parseRoomStateJson(json)
        } catch (_: Exception) {
            return@withContext RoomSyncResult("error", null, emptyList(), emptyList(), "Connection Error")
        }
    }

    suspend fun syncWatchRoom(
        roomId: String,
        deviceId: String,
        lastMessageId: Long,
        isMuted: Boolean,
        inVoice: Boolean,
        playbackUpdate: JSONObject? = null
    ): RoomSyncResult = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("room_id", roomId)
                put("device_id", deviceId)
                put("last_message_id", lastMessageId)
                put("is_muted", isMuted)
                put("in_voice", inVoice)
                if (playbackUpdate != null) put("playback_update", playbackUpdate)
            }
            val (_, json) = fastPostJson("${com.primeott.app.core.AppConfig.SOCIAL_API_URL}/api/watch/sync", payload)
            return@withContext parseRoomStateJson(json)
        } catch (_: Exception) {
            return@withContext RoomSyncResult("network_error", null, emptyList(), emptyList())
        }
    }

    suspend fun sendRoomMessage(
        roomId: String,
        deviceId: String,
        content: String,
        messageType: String = "TEXT"
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("room_id", roomId)
                put("device_id", deviceId)
                put("message_type", messageType)
                put("content", content)
            }
            val (code, _) = fastPostJson("${com.primeott.app.core.AppConfig.SOCIAL_API_URL}/api/watch/message", payload)
            return@withContext code in 200..299
        } catch (_: Exception) {
            return@withContext false
        }
    }

    suspend fun manageWatchRoom(
        roomId: String,
        deviceId: String,
        action: String,
        targetDeviceId: String = "",
        isPrivate: Boolean? = null,
        isLocked: Boolean? = null,
        password: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("room_id", roomId)
                put("device_id", deviceId)
                put("action", action)
                if (targetDeviceId.isNotEmpty()) put("target_device_id", targetDeviceId)
                if (isPrivate != null) put("is_private", isPrivate)
                if (isLocked != null) put("is_locked", isLocked)
                if (password != null) put("password", password)
            }
            val (code, _) = fastPostJson("${com.primeott.app.core.AppConfig.SOCIAL_API_URL}/api/watch/manage", payload)
            return@withContext code in 200..299
        } catch (_: Exception) {
            return@withContext false
        }
    }

    private fun parseRoomStateJson(json: JSONObject): RoomSyncResult {
        val status = json.optString("status", "error")
        if (status != "success") {
            return RoomSyncResult(
                status = status,
                room = null,
                participants = emptyList(),
                messages = emptyList(),
                errorMessage = json.optString("message", "Error"),
                requirePassword = json.optBoolean("require_password", false)
            )
        }
        val r = json.optJSONObject("room") ?: return RoomSyncResult("error", null, emptyList(), emptyList())
        val roomObj = WatchRoom(
            roomId = r.optString("room_id"),
            roomCode = r.optString("room_code"),
            roomName = r.optString("room_name"),
            roomIcon = r.optString("room_icon", "⚽"),
            hostName = r.optString("host_name"),
            isHost = r.optBoolean("is_host", false),
            isPrivate = r.optBoolean("is_private", false),
            isLocked = r.optBoolean("is_locked", false),
            allowGuestsControl = r.optBoolean("allow_guests_control", false),
            contentType = r.optString("content_type", "LIVE"),
            streamId = r.optString("stream_id", "6171"),
            contentTitle = r.optString("content_title"),
            contentPoster = r.optString("content_poster"),
            streamUrl = r.optString("stream_url"),
            isPlaying = r.optBoolean("is_playing", true),
            playbackPositionMs = r.optLong("playback_position_ms", 0L),
            syncSeq = r.optInt("sync_seq", 1),
            inviteUrl = r.optString("invite_url"),
            hostHandle = r.optString("host_handle"),
            hostAvatarBase64 = r.optString("host_avatar"),
            hostVerified = r.optBoolean("host_verified", false),
            hostBadge = r.optString("host_badge", "")
        )
        val partsArr = json.optJSONArray("participants")
        val parts = mutableListOf<RoomParticipant>()
        if (partsArr != null) {
            for (i in 0 until partsArr.length()) {
                val p = partsArr.getJSONObject(i)
                parts.add(
                    RoomParticipant(
                        deviceId = p.optString("device_id"),
                        userName = p.optString("user_name"),
                        role = p.optString("role", "MEMBER"),
                        isMuted = p.optInt("is_muted", 1) == 1,
                        inVoice = p.optInt("in_voice", 0) == 1,
                        userHandle = p.optString("user_handle"),
                        avatarBase64 = p.optString("avatar_base64").ifEmpty { p.optString("avatar_b64") },
                        isVerified = p.optBoolean("is_verified", false),
                        verifiedBadge = p.optString("verified_badge", "")
                    )
                )
            }
        }
        val messagesArray = json.optJSONArray("messages")
        val messagesList = mutableListOf<RoomChatMessage>()
        if (messagesArray != null) {
            for (i in 0 until messagesArray.length()) {
                val m = messagesArray.getJSONObject(i)
                messagesList.add(
                    RoomChatMessage(
                        id = m.optLong("id"),
                        senderId = m.optString("sender_id"),
                        senderName = m.optString("sender_name"),
                        messageType = m.optString("message_type", "TEXT"),
                        content = m.optString("content"),
                        createdAt = m.optLong("created_at"),
                        senderVerified = m.optBoolean("sender_verified", false),
                        senderBadge = m.optString("sender_badge", "")
                    )
                )
            }
        }
        return RoomSyncResult("success", roomObj, parts, messagesList)
    }

    private val trailerKeyCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * جلب مفتاح التريلر الرسمي من YouTube عبر TMDB بسرعة مع كاش في الذاكرة لـ Reyzo Reels
     */
    suspend fun fetchTrailerYoutubeKey(vodId: String, isSeries: Boolean): String = withContext(Dispatchers.IO) {
        val cleanId = vodId.filter { it.isDigit() }
        if (cleanId.isEmpty()) return@withContext ""
        val cacheKey = "${if (isSeries) "tv" else "movie"}_$cleanId"
        trailerKeyCache[cacheKey]?.let { return@withContext it }

        val media = if (isSeries) "tv" else "movie"
        try {
            val raw = fastGet("https://api.themoviedb.org/3/$media/$cleanId/videos?api_key=$TMDB_API_KEY")
            val results = JSONObject(raw).optJSONArray("results") ?: JSONArray()
            var bestKey = ""
            var bestScore = -1
            for (i in 0 until results.length()) {
                val v = results.optJSONObject(i) ?: continue
                if (!v.optString("site").equals("YouTube", true)) continue
                val key = v.optString("key", "").trim()
                if (key.isEmpty()) continue
                val type = v.optString("type", "")
                val official = v.optBoolean("official", false)
                val score = when {
                    type.equals("Trailer", true) && official -> 100
                    type.equals("Trailer", true) -> 80
                    type.equals("Teaser", true) && official -> 60
                    type.equals("Teaser", true) -> 40
                    type.equals("Clip", true) -> 20
                    else -> 10
                }
                if (score > bestScore) {
                    bestScore = score
                    bestKey = key
                }
            }
            trailerKeyCache[cacheKey] = bestKey
            bestKey
        } catch (_: Exception) {
            ""
        }
    }
}