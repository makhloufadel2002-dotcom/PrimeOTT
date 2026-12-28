package com.primeott.app.data.remote

import android.content.Context
import com.primeott.app.core.AppConfig
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.presentation.friends.FriendsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

data class CloudWatchProgressItem(
    val itemId: String,
    val mediaType: String,
    val title: String,
    val posterUrl: String,
    val season: Int,
    val episode: Int,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
)

data class CommunitySubtitleBest(
    val subUrl: String,
    val label: String,
    val offsetMs: Int,
    val votes: Int
)

data class MatchPredictionEntry(
    val predHome: Int,
    val predAway: Int,
    val status: String,
    val pointsAwarded: Int
)

data class MatchCommunitySplit(
    val total: Int,
    val homePct: Int,
    val drawPct: Int,
    val awayPct: Int
)

data class PredictorLeaderEntry(
    val rank: Int,
    val username: String,
    val displayName: String,
    val avatarBase64: String,
    val isVerified: Boolean,
    val verifiedBadge: String,
    val points: Int,
    val exactHits: Int,
    val totalPreds: Int
)

data class MatchPredictionsSnapshot(
    val myPredictions: Map<String, MatchPredictionEntry> = emptyMap(),
    val community: Map<String, MatchCommunitySplit> = emptyMap(),
    val leaderboard: List<PredictorLeaderEntry> = emptyList()
)

data class NowWatchingInfo(
    val title: String,
    val type: String,
    val id: String,
    val poster: String,
    val roomCode: String,
    val updatedAt: Long
)

data class TopPickMovie(
    val id: String,
    val title: String,
    val poster: String,
    val isSeries: Boolean = false,
    val rating: String = ""
)

data class PublicProfileInfo(
    val username: String,
    val displayName: String,
    val role: String,
    val avatarBase64: String,
    val photoUri: String,
    val isVerified: Boolean,
    val verifiedBadge: String,
    val isOnline: Boolean,
    val activeRoomCode: String,
    val activeRoomTitle: String,
    val nowWatching: NowWatchingInfo?,
    val topPicks: List<TopPickMovie>,
    val moviesWatched: Int,
    val hoursWatched: Int,
    val favoriteGenre: String,
    val rankTitle: String,
    val predictionPoints: Int,
    val referralCount: Int,
    val friendsCount: Int
)

data class ReferralStatsInfo(
    val username: String,
    val referralCount: Int,
    val vipGoal: Int,
    val vipUnlocked: Boolean,
    val isVerified: Boolean,
    val verifiedBadge: String,
    val shareUrl: String,
    val inviteCode: String = username,
    val rewardDays: Int = 30,
    val isTemporaryBadge: Boolean = false,
    val daysRemaining: Int = 0,
    val invitedBy: String = "",
    val canClaimCode: Boolean = false
)

/**
 * ReyzoV4CloudManager — Unified Zero-KV client for REYZO v4.0.0 cloud features.
 */
object ReyzoV4CloudManager {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val baseUrl: String get() = AppConfig.REYZO_API_URL.trimEnd('/')
    private val ioScope = CoroutineScope(Dispatchers.IO)

    private fun authToken(context: Context): String {
        val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        return prefs.getString("auth_jwt_token", "").orEmpty()
    }

    private fun isGuest(context: Context): Boolean {
        val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("is_guest", false)) return true
        val userKey = FriendsManager.getCurrentUserKey(context)
        return userKey.isBlank() || userKey.startsWith("user_") || userKey == "زائر"
    }

    private fun newReq(context: Context, path: String): Request.Builder {
        val rb = Request.Builder().url("$baseUrl$path")
        val jwt = authToken(context)
        if (jwt.isNotBlank()) rb.header("Authorization", "Bearer $jwt")
        return rb
    }

    // ==================== 1. CLOUD CONTINUE WATCHING SYNC ====================
    fun syncProgressItemAsync(
        context: Context,
        itemId: String,
        mediaType: String,
        title: String,
        posterUrl: String,
        season: Int = 0,
        episode: Int = 0,
        positionMs: Long,
        durationMs: Long
    ) {
        if (isGuest(context) || itemId.isBlank() || positionMs < 5_000L) return
        val appCtx = context.applicationContext
        ioScope.launch {
            try {
                val payload = JSONObject().apply {
                    put("username", FriendsManager.getCurrentUserKey(appCtx))
                    put("email", FriendsManager.getCurrentEmail(appCtx))
                    put("itemId", itemId)
                    put("mediaType", mediaType)
                    put("title", title)
                    put("posterUrl", posterUrl)
                    put("season", season)
                    put("episode", episode)
                    put("positionMs", positionMs)
                    put("durationMs", durationMs)
                    put("updatedAt", System.currentTimeMillis())
                }
                val req = newReq(appCtx, "/api/progress/sync")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                OttRepository.okHttpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    suspend fun pullCloudWatchProgress(context: Context): List<CloudWatchProgressItem> = withContext(Dispatchers.IO) {
        if (isGuest(context)) return@withContext emptyList()
        try {
            val uEnc = URLEncoder.encode(FriendsManager.getCurrentUserKey(context), "UTF-8")
            val eEnc = URLEncoder.encode(FriendsManager.getCurrentEmail(context), "UTF-8")
            val req = newReq(context, "/api/progress?user=$uEnc&email=$eEnc&limit=30").get().build()
            OttRepository.okHttpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful || !raw.startsWith("{")) return@withContext emptyList()
                val arr = JSONObject(raw).optJSONArray("items") ?: return@withContext emptyList()
                val out = ArrayList<CloudWatchProgressItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("itemId").trim()
                    if (id.isEmpty()) continue
                    out.add(
                        CloudWatchProgressItem(
                            itemId = id,
                            mediaType = o.optString("mediaType", "movie"),
                            title = o.optString("title", ""),
                            posterUrl = o.optString("posterUrl", ""),
                            season = o.optInt("season", 0),
                            episode = o.optInt("episode", 0),
                            positionMs = o.optLong("positionMs", 0L),
                            durationMs = o.optLong("durationMs", 0L),
                            updatedAt = o.optLong("updatedAt", 0L)
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ==================== 2. SMART COMMUNITY SUBTITLES ====================
    suspend fun fetchBestCommunitySubtitle(mediaKey: String, lang: String): CommunitySubtitleBest? = withContext(Dispatchers.IO) {
        if (mediaKey.isBlank()) return@withContext null
        try {
            val idEnc = URLEncoder.encode(mediaKey, "UTF-8")
            val lEnc = URLEncoder.encode(lang.lowercase(Locale.US), "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/subtitles/best?id=$idEnc&lang=$lEnc").get().build()
            OttRepository.okHttpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful || !raw.startsWith("{")) return@withContext null
                val j = JSONObject(raw)
                if (!j.optBoolean("found", false)) return@withContext null
                val url = j.optString("subUrl", "")
                if (!url.startsWith("http")) return@withContext null
                CommunitySubtitleBest(
                    subUrl = url,
                    label = j.optString("label", "Community Sub"),
                    offsetMs = j.optInt("offsetMs", 0),
                    votes = j.optInt("votes", 1)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun reportWorkingSubtitleAsync(mediaKey: String, lang: String, subUrl: String, label: String, offsetMs: Int) {
        if (mediaKey.isBlank() || !subUrl.startsWith("http")) return
        ioScope.launch {
            try {
                val payload = JSONObject().apply {
                    put("mediaKey", mediaKey)
                    put("lang", lang.lowercase(Locale.US))
                    put("subUrl", subUrl)
                    put("label", label)
                    put("offsetMs", offsetMs)
                }
                val req = Request.Builder()
                    .url("$baseUrl/api/subtitles/report")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                OttRepository.okHttpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    // ==================== 3. MATCH PREDICTIONS & LEADERBOARD ====================
    suspend fun submitMatchPrediction(
        context: Context,
        matchId: String,
        homeTeam: String,
        awayTeam: String,
        predHome: Int,
        predAway: Int
    ): Pair<Boolean, MatchCommunitySplit?> = withContext(Dispatchers.IO) {
        if (isGuest(context)) return@withContext false to null
        try {
            val payload = JSONObject().apply {
                put("username", FriendsManager.getCurrentUserKey(context))
                put("email", FriendsManager.getCurrentEmail(context))
                put("matchId", matchId)
                put("homeTeam", homeTeam)
                put("awayTeam", awayTeam)
                put("matchLabel", "$homeTeam vs $awayTeam")
                put("predHome", predHome)
                put("predAway", predAway)
            }
            val req = newReq(context, "/api/matches/predict")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            OttRepository.okHttpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful || !raw.startsWith("{")) return@withContext false to null
                val j = JSONObject(raw)
                val c = j.optJSONObject("community")
                val split = if (c != null) {
                    MatchCommunitySplit(
                        total = c.optInt("total", 1),
                        homePct = c.optInt("homePct", 0),
                        drawPct = c.optInt("drawPct", 0),
                        awayPct = c.optInt("awayPct", 0)
                    )
                } else null
                j.optBoolean("success", false) to split
            }
        } catch (_: Exception) {
            false to null
        }
    }

    suspend fun fetchMatchPredictionsAndLeaderboard(
        context: Context,
        matchIds: List<String>
    ): MatchPredictionsSnapshot = withContext(Dispatchers.IO) {
        try {
            val uEnc = if (isGuest(context)) "" else URLEncoder.encode(FriendsManager.getCurrentUserKey(context), "UTF-8")
            val idsEnc = URLEncoder.encode(matchIds.take(35).joinToString(","), "UTF-8")
            val req = newReq(context, "/api/matches/predictions?user=$uEnc&matchIds=$idsEnc").get().build()
            OttRepository.okHttpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful || !raw.startsWith("{")) return@withContext MatchPredictionsSnapshot()
                val j = JSONObject(raw)

                val myMap = HashMap<String, MatchPredictionEntry>()
                j.optJSONObject("myPredictions")?.let { mp ->
                    val keys = mp.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val o = mp.optJSONObject(k) ?: continue
                        myMap[k] = MatchPredictionEntry(
                            predHome = o.optInt("predHome", 0),
                            predAway = o.optInt("predAway", 0),
                            status = o.optString("status", "PENDING"),
                            pointsAwarded = o.optInt("pointsAwarded", 0)
                        )
                    }
                }

                val commMap = HashMap<String, MatchCommunitySplit>()
                j.optJSONObject("community")?.let { cm ->
                    val keys = cm.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val o = cm.optJSONObject(k) ?: continue
                        commMap[k] = MatchCommunitySplit(
                            total = o.optInt("total", 0),
                            homePct = o.optInt("homePct", 0),
                            drawPct = o.optInt("drawPct", 0),
                            awayPct = o.optInt("awayPct", 0)
                        )
                    }
                }

                val lb = ArrayList<PredictorLeaderEntry>()
                val lbArr = j.optJSONArray("leaderboard")
                if (lbArr != null) {
                    for (i in 0 until lbArr.length()) {
                        val o = lbArr.optJSONObject(i) ?: continue
                        lb.add(
                            PredictorLeaderEntry(
                                rank = o.optInt("rank", i + 1),
                                username = o.optString("username", ""),
                                displayName = o.optString("displayName", o.optString("username", "")),
                                avatarBase64 = o.optString("avatarBase64", ""),
                                isVerified = o.optBoolean("isVerified", false),
                                verifiedBadge = o.optString("verifiedBadge", ""),
                                points = o.optInt("points", 0),
                                exactHits = o.optInt("exactHits", 0),
                                totalPreds = o.optInt("totalPreds", 0)
                            )
                        )
                    }
                }

                MatchPredictionsSnapshot(myMap, commMap, lb)
            }
        } catch (_: Exception) {
            MatchPredictionsSnapshot()
        }
    }

    fun resolveFinishedMatchesAsync(finished: List<Triple<String, Int, Int>>) {
        if (finished.isEmpty()) return
        ioScope.launch {
            try {
                val arr = JSONArray()
                for ((id, h, a) in finished.take(15)) {
                    arr.put(JSONObject().apply {
                        put("matchId", id)
                        put("actualHome", h)
                        put("actualAway", a)
                    })
                }
                val payload = JSONObject().apply { put("matches", arr) }
                val req = Request.Builder()
                    .url("$baseUrl/api/matches/resolve")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                OttRepository.okHttpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    // ==================== 4. PUBLIC PROFILE & RICH PRESENCE ====================
    fun updateNowWatchingAsync(
        context: Context,
        title: String,
        type: String = "movie",
        id: String = "",
        poster: String = "",
        roomCode: String = ""
    ) {
        if (isGuest(context)) return
        val appCtx = context.applicationContext
        ioScope.launch {
            try {
                val payload = JSONObject().apply {
                    put("username", FriendsManager.getCurrentUserKey(appCtx))
                    put("email", FriendsManager.getCurrentEmail(appCtx))
                    if (title.isBlank()) {
                        put("nowWatching", JSONObject.NULL)
                    } else {
                        put("nowWatching", JSONObject().apply {
                            put("title", title)
                            put("type", type)
                            put("id", id)
                            put("poster", poster)
                            put("roomCode", roomCode)
                        })
                    }
                }
                val req = newReq(appCtx, "/api/profile/presence")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                OttRepository.okHttpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun syncProfileShowcaseAsync(context: Context, topPicks: List<TopPickMovie>? = null) {
        if (isGuest(context)) return
        val appCtx = context.applicationContext
        ioScope.launch {
            try {
                val stats = SessionManager.computeCinephileStats(appCtx)
                val totalCount = stats.moviesWatched + stats.seriesWatched
                val hours = (stats.totalWatchMinutes / 60).coerceAtLeast(0)
                val rankLabel = when {
                    totalCount >= 50 -> "Cinema Legend"
                    totalCount >= 20 -> "Cinephile"
                    totalCount >= 5 -> "Movie Buff"
                    else -> "Explorer"
                }
                val payload = JSONObject().apply {
                    put("username", FriendsManager.getCurrentUserKey(appCtx))
                    put("email", FriendsManager.getCurrentEmail(appCtx))
                    put("cineStats", JSONObject().apply {
                        put("moviesWatched", totalCount)
                        put("hoursWatched", hours)
                        put("favoriteGenre", stats.badges.firstOrNull().orEmpty())
                        put("rankTitle", rankLabel)
                    })
                    if (topPicks != null) {
                        val arr = JSONArray()
                        for (p in topPicks.take(3)) {
                            arr.put(JSONObject().apply {
                                put("id", p.id)
                                put("title", p.title)
                                put("poster", p.poster)
                                put("isSeries", p.isSeries)
                                put("rating", p.rating)
                            })
                        }
                        put("topPicks", arr)
                    }
                }
                val req = newReq(appCtx, "/api/profile/presence")
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                OttRepository.okHttpClient.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    suspend fun fetchPublicProfile(username: String): PublicProfileInfo? = withContext(Dispatchers.IO) {
        val clean = username.trim().removePrefix("@").lowercase(Locale.US)
        if (clean.isEmpty()) return@withContext null
        try {
            val uEnc = URLEncoder.encode(clean, "UTF-8")
            val req = Request.Builder().url("$baseUrl/api/profile/public/$uEnc").get().build()
            OttRepository.okHttpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful || !raw.startsWith("{")) return@withContext null
                val p = JSONObject(raw).optJSONObject("profile") ?: return@withContext null
                val nwObj = p.optJSONObject("nowWatching")
                val nw = if (nwObj != null && nwObj.optString("title").isNotBlank()) {
                    NowWatchingInfo(
                        title = nwObj.optString("title"),
                        type = nwObj.optString("type", "movie"),
                        id = nwObj.optString("id", ""),
                        poster = nwObj.optString("poster", ""),
                        roomCode = nwObj.optString("roomCode", ""),
                        updatedAt = nwObj.optLong("updatedAt", 0L)
                    )
                } else null
                val picks = ArrayList<TopPickMovie>()
                p.optJSONArray("topPicks")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id")
                        val t = o.optString("title")
                        if (id.isNotBlank() && t.isNotBlank()) {
                            picks.add(TopPickMovie(id, t, o.optString("poster"), o.optBoolean("isSeries", false), o.optString("rating")))
                        }
                    }
                }
                val cs = p.optJSONObject("cineStats")
                PublicProfileInfo(
                    username = p.optString("username", clean),
                    displayName = p.optString("displayName", clean),
                    role = p.optString("role", "USER"),
                    avatarBase64 = p.optString("avatarBase64", ""),
                    photoUri = p.optString("photoUri", ""),
                    isVerified = p.optBoolean("isVerified", false),
                    verifiedBadge = p.optString("verifiedBadge", ""),
                    isOnline = p.optBoolean("isOnline", false),
                    activeRoomCode = p.optString("activeRoomCode", ""),
                    activeRoomTitle = p.optString("activeRoomTitle", ""),
                    nowWatching = nw,
                    topPicks = picks,
                    moviesWatched = cs?.optInt("moviesWatched", 0) ?: 0,
                    hoursWatched = cs?.optInt("hoursWatched", 0) ?: 0,
                    favoriteGenre = cs?.optString("favoriteGenre", "").orEmpty(),
                    rankTitle = cs?.optString("rankTitle", "").orEmpty(),
                    predictionPoints = p.optInt("predictionPoints", 0),
                    referralCount = p.optInt("referralCount", 0),
                    friendsCount = p.optInt("friendsCount", 0)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    // ==================== 5. INVITE & EARN TEMP BLUE VERIFIED BADGE ====================
    suspend fun fetchMyReferralStats(context: Context): ReferralStatsInfo? = withContext(Dispatchers.IO) {
        if (isGuest(context)) return@withContext null
        try {
            val uEnc = URLEncoder.encode(FriendsManager.getCurrentUserKey(context), "UTF-8")
            val eEnc = URLEncoder.encode(FriendsManager.getCurrentEmail(context), "UTF-8")
            val req = newReq(context, "/api/referrals/me?user=$uEnc&email=$eEnc").get().build()
            OttRepository.okHttpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful || !raw.startsWith("{")) return@withContext null
                val j = JSONObject(raw)
                if (!j.optBoolean("success", false)) return@withContext null
                val uname = j.optString("username", FriendsManager.getCurrentUserKey(context))
                ReferralStatsInfo(
                    username = uname,
                    referralCount = j.optInt("referralCount", 0),
                    vipGoal = j.optInt("referralGoal", j.optInt("vipGoal", 5)),
                    vipUnlocked = j.optBoolean("rewardUnlocked", j.optBoolean("vipUnlocked", false)),
                    isVerified = j.optBoolean("isVerified", false),
                    verifiedBadge = j.optString("verifiedBadge", ""),
                    shareUrl = j.optString("shareUrl", "https://reyzo-tv.pages.dev/?ref=$uname"),
                    inviteCode = j.optString("inviteCode", uname),
                    rewardDays = j.optInt("rewardDays", 30),
                    isTemporaryBadge = j.optBoolean("isTemporaryBadge", false),
                    daysRemaining = j.optInt("daysRemaining", 0),
                    invitedBy = j.optString("invitedBy", ""),
                    canClaimCode = j.optBoolean("canClaimCode", false)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun claimReferralCode(context: Context, rawCode: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (isGuest(context)) return@withContext false to "AUTH_REQUIRED"
        val clean = rawCode.trim().removePrefix("@")
        if (clean.length < 2) return@withContext false to "INVALID_CODE"
        try {
            val deviceId = runCatching {
                android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
            val payload = JSONObject().apply {
                put("username", FriendsManager.getCurrentUserKey(context))
                put("email", FriendsManager.getCurrentEmail(context))
                put("code", clean)
                put("deviceId", deviceId)
            }
            val req = newReq(context, "/api/referrals/claim")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            OttRepository.okHttpClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!raw.startsWith("{")) return@withContext false to "NETWORK_ERROR"
                val j = JSONObject(raw)
                if (res.isSuccessful && j.optBoolean("success", false)) {
                    true to j.optString("inviterUsername", clean)
                } else {
                    false to j.optString("code", "ERROR")
                }
            }
        } catch (_: Exception) {
            false to "NETWORK_ERROR"
        }
    }
}
