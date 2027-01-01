package com.primeott.app.presentation.livetv

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.Channel
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.watch.WatchRoomUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class FootballMatchItem(
    val id: String,
    val league: String,
    val leagueCode: String,
    val homeTeam: String,
    val homeLogo: String,
    val awayTeam: String,
    val awayLogo: String,
    val homeScore: String,
    val awayScore: String,
    val state: String, // "in" (LIVE), "pre" (UPCOMING), "post" (FT)
    val statusText: String,
    val kickoffLocal: String,
    val broadcastNames: List<String> = emptyList()
)

/**
 * MatchCenterManager — مركز المباريات اليومي الفاخر والهادئ داخل Live TV:
 * • صفحة كاملة مريحة للعين بتصميم ستاد ليلي هادئ (Slate & Emerald — بدون أي أزرار حمراء مزعجة)
 * • يجلب مباريات اليوم المباشرة والقادمة مع أسماء الدوريات الحقيقية والقنوات الناقلة
 * • يربط كل مباراة بدقة مع القنوات الناقلة الحقيقية داخل قائمة Live TV مع زر «شاهد المباراة» الذي يفتح نفس القناة فوراً
 */
object MatchCenterManager {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    private var cachedMatches: List<FootballMatchItem> = emptyList()
    private var lastFetchTimeMs: Long = 0L

    private data class LeagueFeedSpec(
        val code: String,
        val defaultName: String
    )

    private val priorityLeagueFeeds = listOf(
        LeagueFeedSpec("uefa.champions", "UEFA Champions League"),
        LeagueFeedSpec("uefa.europa", "UEFA Europa League"),
        LeagueFeedSpec("eng.1", "Premier League"),
        LeagueFeedSpec("esp.1", "La Liga"),
        LeagueFeedSpec("ita.1", "Serie A"),
        LeagueFeedSpec("ger.1", "Bundesliga"),
        LeagueFeedSpec("fra.1", "Ligue 1"),
        LeagueFeedSpec("ksa.1", "Saudi Pro League"),
        LeagueFeedSpec("caf.nations", "AFCON"),
        LeagueFeedSpec("all", "Football Live")
    )

    private fun parseScoreboardFeed(
        body: String,
        fallbackLeagueCode: String,
        fallbackLeagueName: String
    ): List<FootballMatchItem> {
        if (body.isBlank()) return emptyList()
        val root = JSONObject(body)
        val events = root.optJSONArray("events") ?: return emptyList()
        val feedLeagueName = root.optJSONArray("leagues")
            ?.optJSONObject(0)
            ?.optString("name")
            ?.takeIf { it.isNotBlank() && !it.equals("Soccer", true) }
            ?: fallbackLeagueName

        val utcParser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val localFmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }

        val parsed = mutableListOf<FootballMatchItem>()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val comps = ev.optJSONArray("competitions") ?: continue
            val comp = comps.optJSONObject(0) ?: continue
            val competitors = comp.optJSONArray("competitors") ?: continue
            if (competitors.length() < 2) continue

            var homeObj = competitors.optJSONObject(0)
            var awayObj = competitors.optJSONObject(1)
            if (homeObj?.optString("homeAway") == "away") {
                val tmp = homeObj
                homeObj = awayObj
                awayObj = tmp
            }
            val hTeam = homeObj?.optJSONObject("team") ?: continue
            val aTeam = awayObj?.optJSONObject("team") ?: continue

            val statusObj = ev.optJSONObject("status")
            val statusType = statusObj?.optJSONObject("type")
            val state = statusType?.optString("state", "pre") ?: "pre"
            val shortDetail = statusType?.optString("shortDetail", "") ?: ""
            val displayClock = statusObj?.optString("displayClock", "") ?: ""

            val dateRaw = ev.optString("date", "")
            val localTime = runCatching {
                val d = utcParser.parse(dateRaw)
                if (d != null) localFmt.format(d) else ""
            }.getOrDefault("")

            val rawSlug = ev.optJSONObject("season")?.optString("slug", "").orEmpty()
            val resolvedLeague = when {
                fallbackLeagueCode != "all" -> feedLeagueName
                else -> formatLeagueName(rawSlug).takeIf { it != "Football Live" }
                    ?: ev.optJSONObject("league")?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: feedLeagueName
            }

            // استخراج القنوات الناقلة الحقيقية من بيانات ESPN (broadcasts + geoBroadcasts)
            val broadcasters = LinkedHashSet<String>()
            val bArr = comp.optJSONArray("broadcasts")
            if (bArr != null) {
                for (b in 0 until bArr.length()) {
                    val names = bArr.optJSONObject(b)?.optJSONArray("names") ?: continue
                    for (n in 0 until names.length()) {
                        val name = names.optString(n, "").trim()
                        if (name.isNotBlank()) broadcasters.add(name)
                    }
                }
            }
            val geoArr = comp.optJSONArray("geoBroadcasts")
            if (geoArr != null) {
                for (g in 0 until geoArr.length()) {
                    val media = geoArr.optJSONObject(g)?.optJSONObject("media") ?: continue
                    val shortName = media.optString("shortName", "").trim()
                    if (shortName.isNotBlank()) broadcasters.add(shortName)
                }
            }

            val statusLabel = when (state) {
                "in" -> if (displayClock.isNotBlank() && displayClock != "0'") "LIVE $displayClock" else "LIVE"
                "post" -> shortDetail.ifBlank { "FT" }
                else -> localTime.ifBlank { shortDetail.ifBlank { "Today" } }
            }

            parsed.add(
                FootballMatchItem(
                    id = ev.optString("id", "${fallbackLeagueCode}_$i"),
                    league = resolvedLeague,
                    leagueCode = fallbackLeagueCode,
                    homeTeam = hTeam.optString("shortDisplayName").ifBlank { hTeam.optString("displayName", "Home") },
                    homeLogo = hTeam.optString("logo", ""),
                    awayTeam = aTeam.optString("shortDisplayName").ifBlank { aTeam.optString("displayName", "Away") },
                    awayLogo = aTeam.optString("logo", ""),
                    homeScore = homeObj.optString("score", "0"),
                    awayScore = awayObj.optString("score", "0"),
                    state = state,
                    statusText = statusLabel,
                    kickoffLocal = localTime,
                    broadcastNames = broadcasters.toList()
                )
            )
        }
        return parsed
    }

    suspend fun fetchTodayMatches(forceRefresh: Boolean = false): List<FootballMatchItem> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedMatches.isNotEmpty() && (now - lastFetchTimeMs) < 150_000L) {
            return@withContext cachedMatches
        }
        try {
            val allBatches = coroutineScope {
                priorityLeagueFeeds.map { spec ->
                    async(Dispatchers.IO) {
                        withTimeoutOrNull(4500L) {
                            runCatching {
                                val req = Request.Builder()
                                    .url("https://site.api.espn.com/apis/site/v2/sports/soccer/${spec.code}/scoreboard")
                                    .header("User-Agent", "Mozilla/5.0")
                                    .build()
                                val body = httpClient.newCall(req).execute().use { resp ->
                                    if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
                                }
                                parseScoreboardFeed(body, spec.code, spec.defaultName)
                            }.getOrDefault(emptyList())
                        }.orEmpty()
                    }
                }.awaitAll()
            }

            // دمج المباريات بدون تكرار مع إعطاء الأولوية لبيانات الدوري الدقيق قبل "all"
            val mergedById = LinkedHashMap<String, FootballMatchItem>()
            for (batch in allBatches) {
                for (item in batch) {
                    val existing = mergedById[item.id]
                    if (existing == null) {
                        mergedById[item.id] = item
                    } else if (existing.broadcastNames.isEmpty() && item.broadcastNames.isNotEmpty()) {
                        mergedById[item.id] = existing.copy(broadcastNames = item.broadcastNames)
                    }
                }
            }

            val sorted = mergedById.values.sortedWith(
                compareBy<FootballMatchItem> {
                    when (it.state) {
                        "in" -> 0
                        "pre" -> 1
                        else -> 2
                    }
                }.thenBy {
                    if (it.leagueCode == "all") 1 else 0
                }.thenBy { it.kickoffLocal }
            )
            if (sorted.isNotEmpty()) {
                cachedMatches = sorted
                lastFetchTimeMs = now
            }
            sorted.ifEmpty { cachedMatches }
        } catch (_: Exception) {
            cachedMatches
        }
    }

    private fun formatLeagueName(slug: String): String {
        if (slug.isBlank()) return "Football Live"
        val cleaned = slug
            .replace(Regex("^\\d{4}(-\\d{2,4})?-"), "")
            .replace("-", " ")
            .trim()
        if (cleaned.equals("regular season", ignoreCase = true) || cleaned.isBlank()) {
            return "Football Live"
        }
        return cleaned.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { w ->
                when (w.lowercase(Locale.US)) {
                    "uefa", "caf", "fifa", "afcon" -> w.uppercase(Locale.US)
                    else -> w.replaceFirstChar { it.uppercase() }
                }
            }.ifBlank { "Football Live" }
    }

    private fun isSportsChannel(ch: Channel): Boolean {
        val up = "${ch.name} ${ch.categoryId}".uppercase(Locale.US)
        return up.contains("BEIN") || up.contains("SPORT") || up.contains("SSC") ||
            up.contains("KASS") || up.contains("CANAL+ FOOT") || up.contains("DAZN") ||
            up.contains("TNT") || up.contains("SKY") || up.contains("ARRYADIA") ||
            up.contains("RMC") || up.contains("ESPN") || up.contains("EUROSPORT") ||
            up.contains("ON TIME") || up.contains("AD SPORT") || up.contains("FOOT") ||
            up.contains("ريـاض") || up.contains("رياض")
    }

    private fun extractChannelNumber(name: String): Int {
        val m = Regex("(\\d+)").find(name)
        return m?.groupValues?.get(1)?.toIntOrNull() ?: 99
    }

    /**
     * مطابقة ذكية لكل مباراة مع القنوات الناقلة الحقيقية من قائمة Live TV لدى المستخدم:
     * 1) يطابق أسماء القنوات الرسمية القادمة من ESPN إن وُجدت في قنوات التطبيق
     * 2) يربط كل دوري بباقته الحقيقية (beIN Sports للدوريات الأوروبية/الأفريقية، SSC للدوري السعودي، AD Sports/DAZN للإيطالي...)
     * 3) يوزّع المباريات المتزامنة تلقائياً على beIN 1, 2, 3, 4... بدلاً من حصر كل المباريات في قناة واحدة!
     */
    fun resolveBroadcastChannels(
        allChannels: List<Channel>,
        match: FootballMatchItem,
        matchSlotIndex: Int
    ): List<Channel> {
        if (allChannels.isEmpty()) return emptyList()
        val picked = LinkedHashMap<String, Channel>()
        val sportsPool = allChannels.filter { isSportsChannel(it) }.ifEmpty { allChannels }

        fun findMatchingGroup(keywords: List<String>): List<Channel> {
            return sportsPool.filter { ch ->
                val up = ch.name.uppercase(Locale.US)
                keywords.any { kw -> up.contains(kw) }
            }.sortedWith(
                compareBy<Channel> { extractChannelNumber(it.name) }.thenBy { it.name.length }
            )
        }

        // 1. مطابقة مباشرة لأسماء البث الرسمية من ESPN مع قنوات التطبيق
        for (rawBroadcaster in match.broadcastNames) {
            val bw = rawBroadcaster.uppercase(Locale.US)
            val kw = when {
                bw.contains("BEIN") -> listOf("BEIN SPORT", "BEIN")
                bw.contains("CANAL") -> listOf("CANAL+ FOOT", "CANAL+ SPORT", "CANAL+")
                bw.contains("DAZN") -> listOf("DAZN")
                bw.contains("TNT") -> listOf("TNT SPORT")
                bw.contains("SKY") -> listOf("SKY SPORT")
                bw.contains("SSC") -> listOf("SSC")
                bw.contains("KASS") -> listOf("KASS")
                bw.contains("ESPN") -> listOf("ESPN")
                bw.contains("MOVISTAR") || bw.contains("LALIGA") -> listOf("MOVISTAR", "LALIGA", "BEIN")
                bw.contains("RMC") -> listOf("RMC SPORT")
                else -> emptyList()
            }
            if (kw.isNotEmpty()) {
                val grp = findMatchingGroup(kw)
                if (grp.isNotEmpty()) {
                    val chosen = grp[matchSlotIndex % grp.size]
                    picked[chosen.id] = chosen
                }
            }
            if (picked.size >= 2) break
        }

        // 2. مطابقة ذكية حسب الدوري وحقوق البث الإقليمية (الجزائر / MENA / أوروبا)
        val leagueUp = "${match.leagueCode} ${match.league}".uppercase(Locale.US)
        val leaguePriorityGroups: List<List<String>> = when {
            leagueUp.contains("KSA") || leagueUp.contains("SAUDI") -> listOf(
                listOf("SSC 1", "SSC 2", "SSC 3", "SSC EXTRA", "SSC"),
                listOf("SHAHID", "THMANYAH", "KASS"),
                listOf("BEIN SPORT", "BEIN")
            )
            leagueUp.contains("ITA") || leagueUp.contains("SERIE A") -> listOf(
                listOf("AD SPORT", "ABU DHABI SPORT", "STARZPLAY"),
                listOf("DAZN"),
                listOf("BEIN SPORT", "BEIN")
            )
            leagueUp.contains("FRA") || leagueUp.contains("LIGUE 1") -> listOf(
                listOf("BEIN SPORT", "BEIN"),
                listOf("DAZN", "CANAL+ FOOT", "CANAL+ SPORT")
            )
            leagueUp.contains("GER") || leagueUp.contains("BUNDESLIGA") -> listOf(
                listOf("BEIN SPORT", "BEIN"),
                listOf("SKY SPORT", "DAZN")
            )
            leagueUp.contains("CAF") || leagueUp.contains("AFCON") -> listOf(
                listOf("BEIN SPORTS MAX", "BEIN MAX", "BEIN SPORT", "BEIN"),
                listOf("ENTV", "TV6", "ALGERIE", "ARRYADIA")
            )
            leagueUp.contains("ENG") || leagueUp.contains("PREMIER") -> listOf(
                listOf("BEIN SPORTS 1", "BEIN SPORT 1", "BEIN SPORTS 2", "BEIN SPORT 2", "BEIN SPORT", "BEIN"),
                listOf("CANAL+ FOOT", "CANAL+ SPORT", "SKY SPORT", "TNT SPORT")
            )
            leagueUp.contains("ESP") || leagueUp.contains("LIGA") -> listOf(
                listOf("BEIN SPORTS 1", "BEIN SPORTS 3", "BEIN SPORT", "BEIN"),
                listOf("DAZN", "MOVISTAR", "CANAL+")
            )
            else -> listOf(
                listOf("BEIN SPORT", "BEIN"),
                listOf("SSC", "CANAL+ FOOT", "CANAL+ SPORT"),
                listOf("KASS", "DAZN", "TNT SPORT", "SKY SPORT", "SPORT")
            )
        }

        for (groupKeywords in leaguePriorityGroups) {
            if (picked.size >= 2) break
            val group = findMatchingGroup(groupKeywords)
            if (group.isNotEmpty()) {
                val chosen = group[matchSlotIndex % group.size]
                picked[chosen.id] = chosen
            }
        }

        if (picked.isEmpty()) {
            val fallback = sportsPool[matchSlotIndex % sportsPool.size]
            picked[fallback.id] = fallback
        }

        return picked.values.toList()
    }

    fun findBestSportsChannel(allChannels: List<Channel>, match: FootballMatchItem, matchSlotIndex: Int = 0): Channel? {
        return resolveBroadcastChannels(allChannels, match, matchSlotIndex).firstOrNull()
    }

    private enum class MatchFilter { ALL, LIVE, UPCOMING, FINISHED }

    fun showMatchCenterSheet(
        context: Context,
        allChannels: List<Channel>,
        onPlayChannel: (Channel, String) -> Unit,
        onStartWatchParty: (Channel, String) -> Unit
    ) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String): String = when (lang) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }
        fun dp(v: Int): Int = WatchRoomUtils.dp(context, v)
        fun dpF(v: Float): Float = v * context.resources.displayMetrics.density

        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull()
            ?: Typeface.DEFAULT

        // صفحة كاملة مريحة للعين بتدرّج ليلي هادئ (Slate-Indigo Stadium Palette — صفر أزرار حمراء!)
        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
            win.statusBarColor = Color.TRANSPARENT
            win.navigationBarColor = Color.parseColor("#070B14")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                win.attributes = win.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowInsetsControllerCompat(win, win.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#0B1324"),
                    Color.parseColor("#0D1628"),
                    Color.parseColor("#080D18")
                )
            )
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 1. Calm Top Bar (Back + Emerald Stadium Emblem + Title + Refresh)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val btnBack = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1AFFFFFF"))
                setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(10) }
            setOnClickListener { dialog.dismiss() }
        }
        btnBack.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_back_chevron)
            setColorFilter(Color.parseColor("#E2E8F0"))
            rotation = if (lang == "ar") 180f else 0f
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.08f, 20f, true)

        val iconWrap = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2410B981"))
                setStroke(dp(1), Color.parseColor("#5534D399"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) }
        }
        iconWrap.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_match_ball)
            setColorFilter(Color.parseColor("#34D399"))
            layoutParams = FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER)
        })

        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(context).apply {
            text = tr("مباريات اليوم", "Matchs du jour", "Today's Matches")
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 19.5f
            typeface = fontBold
        })
        titleCol.addView(TextView(context).apply {
            text = tr(
                "النتائج المباشرة والقنوات الناقلة بتوقيتك المحلي",
                "Scores en direct et chaînes de diffusion locales",
                "Live scores & broadcast channels in your local time"
            )
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11.5f
            typeface = fontReg
        })

        val btnRefresh = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1838BDF8"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
        }
        btnRefresh.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_wt_refresh)
            setColorFilter(Color.parseColor("#7DD3FC"))
            layoutParams = FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnRefresh)
        DeviceDisplayUtils.attachTvFocusEffect(btnRefresh, 1.08f, 19f, true)

        val btnLeaderboard = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24F59E0B"))
                setStroke(dp(1), Color.parseColor("#55F59E0B"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(8) }
        }
        btnLeaderboard.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_cm_trophy)
            setColorFilter(Color.parseColor("#FBBF24"))
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnLeaderboard)
        DeviceDisplayUtils.attachTvFocusEffect(btnLeaderboard, 1.08f, 19f, true)

        header.addView(btnBack)
        header.addView(iconWrap)
        header.addView(titleCol)
        header.addView(btnLeaderboard)
        header.addView(btnRefresh)
        root.addView(header)

        // 2. Calm Filter Chips Row (All | Live | Upcoming | Finished)
        var currentFilter = MatchFilter.ALL
        var loadedMatches: List<FootballMatchItem> = emptyList()
        var predictionsSnap = com.primeott.app.data.remote.MatchPredictionsSnapshot()
        val lastKnownLiveScores = HashMap<String, Pair<Int, Int>>()

        val goalAlertBanner = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#2210B981"), Color.parseColor("#180F766E"))
            ).apply {
                cornerRadius = dpF(14f)
                setStroke(dp(1), Color.parseColor("#6634D399"))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(16)
                marginEnd = dp(16)
                bottomMargin = dp(8)
            }
        }
        val tvGoalAlertText = TextView(context).apply {
            setTextColor(Color.parseColor("#ECFDF5"))
            textSize = 12.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        goalAlertBanner.addView(tvGoalAlertText)

        btnLeaderboard.setOnClickListener {
            MatchPredictionsUi.showLeaderboardDialog(
                context = context,
                leaders = predictionsSnap.leaderboard,
                onOpenUserProfile = { uname ->
                    com.primeott.app.presentation.common.PublicProfileSheet.show(context, uname)
                }
            )
        }

        val filterScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val filterRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(2), dp(16), dp(4))
        }
        filterScroll.addView(filterRow)
        root.addView(filterScroll)
        root.addView(goalAlertBanner)

        // 3. Scrollable Matches Container
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val listCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(28))
        }
        scroll.addView(listCol)
        root.addView(scroll)

        fun drawFilteredCards() {
            // Update filter pills
            filterRow.removeAllViews()
            val liveCount = loadedMatches.count { it.state == "in" }
            val upcomingCount = loadedMatches.count { it.state == "pre" }
            val finishedCount = loadedMatches.count { it.state == "post" }

            val filters = listOf(
                Triple(MatchFilter.ALL, tr("الكل", "Tout", "All"), loadedMatches.size),
                Triple(MatchFilter.LIVE, tr("مباشر الآن", "En direct", "Live"), liveCount),
                Triple(MatchFilter.UPCOMING, tr("قادمة", "À venir", "Upcoming"), upcomingCount),
                Triple(MatchFilter.FINISHED, tr("انتهت", "Terminés", "Finished"), finishedCount)
            )
            filters.forEach { (flt, label, count) ->
                val isSel = currentFilter == flt
                val pill = TextView(context).apply {
                    text = if (count > 0) "$label  ($count)" else label
                    textSize = 12f
                    typeface = fontBold
                    setTextColor(if (isSel) Color.parseColor("#ECFDF5") else Color.parseColor("#94A3B8"))
                    background = GradientDrawable().apply {
                        cornerRadius = 999f
                        setColor(Color.parseColor(if (isSel) "#2B10B981" else "#141E33"))
                        setStroke(dp(1), Color.parseColor(if (isSel) "#8034D399" else "#20FFFFFF"))
                    }
                    setPadding(dp(15), dp(7), dp(15), dp(7))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(8) }
                    setOnClickListener {
                        if (currentFilter != flt) {
                            currentFilter = flt
                            drawFilteredCards()
                        }
                    }
                }
                AnimUtils.attachPressBounce(pill)
                DeviceDisplayUtils.attachTvFocusEffect(pill, 1.04f, 18f, true)
                filterRow.addView(pill)
            }

            listCol.removeAllViews()
            val visibleMatches = when (currentFilter) {
                MatchFilter.ALL -> loadedMatches
                MatchFilter.LIVE -> loadedMatches.filter { it.state == "in" }
                MatchFilter.UPCOMING -> loadedMatches.filter { it.state == "pre" }
                MatchFilter.FINISHED -> loadedMatches.filter { it.state == "post" }
            }

            if (visibleMatches.isEmpty()) {
                val emptyBox = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(18f)
                        setColor(Color.parseColor("#111A2E"))
                        setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                    }
                    setPadding(dp(24), dp(36), dp(24), dp(36))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(18) }
                }
                emptyBox.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_match_ball)
                    setColorFilter(Color.parseColor("#64748B"))
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { bottomMargin = dp(12) }
                })
                emptyBox.addView(TextView(context).apply {
                    text = tr(
                        "لا توجد مباريات في هذا التصنيف حالياً",
                        "Aucun match dans cette catégorie pour le moment",
                        "No matches in this filter right now"
                    )
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 14f
                    typeface = fontBold
                    gravity = Gravity.CENTER
                })
                listCol.addView(emptyBox)
                return
            }

            visibleMatches.take(32).forEachIndexed { idx, m ->
                val isLive = m.state == "in"
                val isFinished = m.state == "post"
                val matchedChannels = resolveBroadcastChannels(allChannels, m, idx)
                val primaryChannel = matchedChannels.firstOrNull()
                val matchTitle = "${m.homeTeam} vs ${m.awayTeam}"

                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(18f)
                        setColor(Color.parseColor(if (isLive) "#132234" else "#101829"))
                        setStroke(
                            dp(1),
                            Color.parseColor(if (isLive) "#6634D399" else "#1EFFFFFF")
                        )
                    }
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(11) }
                }

                // A. Top Meta Row: League Badge + Calm Status Pill
                val metaRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(11) }
                }
                metaRow.addView(TextView(context).apply {
                    text = m.league
                    setTextColor(Color.parseColor("#93C5FD"))
                    textSize = 11.5f
                    typeface = fontBold
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                metaRow.addView(TextView(context).apply {
                    text = m.statusText
                    textSize = 10.5f
                    typeface = fontBold
                    setTextColor(
                        when {
                            isLive -> Color.parseColor("#6EE7B7")
                            isFinished -> Color.parseColor("#94A3B8")
                            else -> Color.parseColor("#7DD3FC")
                        }
                    )
                    background = GradientDrawable().apply {
                        cornerRadius = 999f
                        setColor(
                            when {
                                isLive -> Color.parseColor("#2A10B981")
                                isFinished -> Color.parseColor("#1CFFFFFF")
                                else -> Color.parseColor("#2038BDF8")
                            }
                        )
                        setStroke(
                            dp(1),
                            when {
                                isLive -> Color.parseColor("#6634D399")
                                isFinished -> Color.parseColor("#18FFFFFF")
                                else -> Color.parseColor("#4438BDF8")
                            }
                        )
                    }
                    setPadding(dp(10), dp(3), dp(10), dp(3))
                })
                card.addView(metaRow)

                // B. Teams & Score Row (Always LTR for symmetric scoreboard)
                val teamsRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(12) }
                }

                fun buildTeamCol(name: String, logo: String, alignEnd: Boolean): LinearLayout {
                    return LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = if (alignEnd) (Gravity.END or Gravity.CENTER_VERTICAL) else (Gravity.START or Gravity.CENTER_VERTICAL)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        val tv = TextView(context).apply {
                            text = name
                            setTextColor(Color.parseColor("#F8FAFC"))
                            textSize = 13f
                            typeface = fontBold
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            gravity = if (alignEnd) Gravity.END else Gravity.START
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        val iv = ImageView(context).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                                if (alignEnd) marginStart = dp(8) else marginEnd = dp(8)
                            }
                        }
                        if (logo.isNotBlank()) {
                            Glide.with(iv).load(logo).diskCacheStrategy(DiskCacheStrategy.ALL).into(iv)
                        } else {
                            iv.setImageResource(R.drawable.ic_match_ball)
                            iv.setColorFilter(Color.parseColor("#64748B"))
                        }
                        if (alignEnd) {
                            addView(tv)
                            addView(iv)
                        } else {
                            addView(iv)
                            addView(tv)
                        }
                    }
                }

                teamsRow.addView(buildTeamCol(m.homeTeam, m.homeLogo, alignEnd = true))
                teamsRow.addView(TextView(context).apply {
                    text = if (m.state == "pre") (m.kickoffLocal.ifBlank { "VS" }) else "${m.homeScore} - ${m.awayScore}"
                    setTextColor(if (isLive) Color.parseColor("#6EE7B7") else Color.parseColor("#F1F5F9"))
                    textSize = if (m.state == "pre") 12.5f else 16f
                    typeface = fontBold
                    gravity = Gravity.CENTER
                    minWidth = dp(58)
                    setPadding(dp(9), dp(5), dp(9), dp(5))
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(10f)
                        setColor(Color.parseColor(if (isLive) "#1E10B981" else "#162137"))
                        setStroke(dp(1), Color.parseColor(if (isLive) "#4D34D399" else "#20FFFFFF"))
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginStart = dp(8)
                        marginEnd = dp(8)
                    }
                })
                teamsRow.addView(buildTeamCol(m.awayTeam, m.awayLogo, alignEnd = false))
                card.addView(teamsRow)

                // C. Broadcast Channels Bar (القنوات الناقلة الحقيقية قابلة للضغط المباشر)
                val broadcastBar = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(11f)
                        setColor(Color.parseColor("#0B111F"))
                        setStroke(dp(1), Color.parseColor("#17FFFFFF"))
                    }
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(10) }
                }
                broadcastBar.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_wt_tv)
                    setColorFilter(Color.parseColor("#38BDF8"))
                    layoutParams = LinearLayout.LayoutParams(dp(15), dp(15)).apply { marginEnd = dp(7) }
                })
                broadcastBar.addView(TextView(context).apply {
                    text = tr("القنوات الناقلة:", "Diffusion :", "Broadcast:")
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 11f
                    typeface = fontBold
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(7) }
                })

                val chScroll = HorizontalScrollView(context).apply {
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val chPillsRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                if (matchedChannels.isNotEmpty()) {
                    matchedChannels.forEach { ch ->
                        val chChip = TextView(context).apply {
                            text = ch.name
                            textSize = 11f
                            typeface = fontBold
                            setTextColor(Color.parseColor("#E0F2FE"))
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            background = GradientDrawable().apply {
                                cornerRadius = 999f
                                setColor(Color.parseColor("#1D334A"))
                                setStroke(dp(1), Color.parseColor("#4438BDF8"))
                            }
                            setPadding(dp(9), dp(3), dp(9), dp(3))
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { marginEnd = dp(6) }
                            setOnClickListener {
                                dialog.dismiss()
                                onPlayChannel(ch, matchTitle)
                            }
                        }
                        AnimUtils.attachPressBounce(chChip)
                        chPillsRow.addView(chChip)
                    }
                } else {
                    val espnFallback = m.broadcastNames.take(2).joinToString(" • ")
                        .ifBlank { tr("القنوات الرياضية", "Chaînes Sport", "Sports Channels") }
                    chPillsRow.addView(TextView(context).apply {
                        text = espnFallback
                        textSize = 11f
                        typeface = fontReg
                        setTextColor(Color.parseColor("#CBD5E1"))
                    })
                }
                chScroll.addView(chPillsRow)
                broadcastBar.addView(chScroll)
                card.addView(broadcastBar)

                // D. Calm Action Buttons (Teal-Emerald Watch Live + Slate Glass Watch Party — ZERO red!)
                val actionsRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

                val btnWatch = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#0F766E"), Color.parseColor("#0D9488"))
                    ).apply {
                        cornerRadius = dpF(12f)
                        setStroke(dp(1), Color.parseColor("#555EEAD4"))
                    }
                    layoutParams = LinearLayout.LayoutParams(0, dp(38), 1.15f).apply { marginEnd = dp(8) }
                    setOnClickListener {
                        if (primaryChannel != null) {
                            dialog.dismiss()
                            onPlayChannel(primaryChannel, matchTitle)
                        } else {
                            Toast.makeText(
                                context,
                                tr("جاري تحميل القنوات، حاول بعد لحظة", "Chargement des chaînes...", "Channels still loading..."),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                btnWatch.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_wt_play)
                    setColorFilter(Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(dp(13), dp(13)).apply { marginEnd = dp(6) }
                })
                btnWatch.addView(TextView(context).apply {
                    text = tr("شاهد المباراة", "Regarder en direct", "Watch Live")
                    setTextColor(Color.WHITE)
                    textSize = 12f
                    typeface = fontBold
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })

                val btnParty = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(12f)
                        setColor(Color.parseColor("#18243A"))
                        setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                    }
                    layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                    setOnClickListener {
                        if (primaryChannel != null) {
                            dialog.dismiss()
                            onStartWatchParty(primaryChannel, matchTitle)
                        } else {
                            Toast.makeText(
                                context,
                                tr("جاري تحميل القنوات، حاول بعد لحظة", "Chargement des chaînes...", "Channels still loading..."),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                btnParty.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_wt_people)
                    setColorFilter(Color.parseColor("#CBD5E1"))
                    layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(6) }
                })
                btnParty.addView(TextView(context).apply {
                    text = tr("سهرة جماعية", "Watch Party", "Watch Party")
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 12f
                    typeface = fontBold
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })

                AnimUtils.attachPressBounce(btnWatch)
                AnimUtils.attachPressBounce(btnParty)
                DeviceDisplayUtils.attachTvFocusEffect(btnWatch, 1.03f, 12f, true)
                DeviceDisplayUtils.attachTvFocusEffect(btnParty, 1.03f, 12f, true)
                actionsRow.addView(btnWatch)
                actionsRow.addView(btnParty)
                card.addView(actionsRow)

                // E. Match Prediction & Community Votes Strip (v4.0.0)
                val myPred = predictionsSnap.myPredictions[m.id]
                val comm = predictionsSnap.community[m.id]
                val predRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(11f)
                        setColor(Color.parseColor("#10F59E0B"))
                        setStroke(dp(1), Color.parseColor("#2CF59E0B"))
                    }
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(8)
                    }
                }
                val predSummary = when {
                    myPred != null && myPred.status == "SCORED" -> tr(
                        "توقعك ${myPred.predHome}-${myPred.predAway} • +${myPred.pointsAwarded} نقطة",
                        "Ton pronostic ${myPred.predHome}-${myPred.predAway} • +${myPred.pointsAwarded} pts",
                        "Your pick ${myPred.predHome}-${myPred.predAway} • +${myPred.pointsAwarded} pts"
                    )
                    myPred != null -> tr(
                        "توقعك: ${myPred.predHome} - ${myPred.predAway}",
                        "Ton pronostic : ${myPred.predHome} - ${myPred.predAway}",
                        "Your pick: ${myPred.predHome} - ${myPred.predAway}"
                    )
                    comm != null && comm.total > 0 -> tr(
                        "توقعات المجتمع (${comm.total}): ${comm.homePct}% • ${comm.drawPct}% • ${comm.awayPct}%",
                        "Votes (${comm.total}) : ${comm.homePct}% • ${comm.drawPct}% • ${comm.awayPct}%",
                        "Community (${comm.total}): ${comm.homePct}% • ${comm.drawPct}% • ${comm.awayPct}%"
                    )
                    else -> tr("توقّع النتيجة واكسب نقاطاً للمتصدرين", "Pronostique le score & gagne des points", "Predict the score & climb the board")
                }
                predRow.addView(TextView(context).apply {
                    text = predSummary
                    setTextColor(Color.parseColor("#FDE68A"))
                    textSize = 11f
                    typeface = fontBold
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                })
                if (m.state != "post") {
                    val btnPred = TextView(context).apply {
                        text = if (myPred != null) tr("تعديل", "Modifier", "Edit") else tr("توقّع", "Voter", "Predict")
                        setTextColor(Color.parseColor("#0B1120"))
                        textSize = 11f
                        typeface = fontBold
                        setPadding(dp(10), dp(4), dp(10), dp(4))
                        background = GradientDrawable().apply {
                            cornerRadius = dpF(999f)
                            setColor(Color.parseColor("#F59E0B"))
                        }
                        setOnClickListener {
                            MatchPredictionsUi.showPredictScoreDialog(
                                context = context,
                                matchId = m.id,
                                homeTeam = m.homeTeam,
                                awayTeam = m.awayTeam,
                                existing = myPred
                            ) { ph, pa, split ->
                                val nextMy = predictionsSnap.myPredictions.toMutableMap()
                                nextMy[m.id] = com.primeott.app.data.remote.MatchPredictionEntry(ph, pa, "PENDING", 0)
                                val nextComm = predictionsSnap.community.toMutableMap()
                                if (split != null) nextComm[m.id] = split
                                predictionsSnap = predictionsSnap.copy(myPredictions = nextMy, community = nextComm)
                                drawFilteredCards()
                            }
                        }
                    }
                    AnimUtils.attachPressBounce(btnPred)
                    predRow.addView(btnPred)
                }
                card.addView(predRow)

                listCol.addView(card)
            }
        }

        fun loadMatches(force: Boolean) {
            listCol.removeAllViews()
            listCol.addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, dp(64), 0, dp(64))
                addView(ProgressBar(context).apply {
                    indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#10B981"))
                })
                addView(TextView(context).apply {
                    text = tr("جاري جلب جدول المباريات والقنوات الناقلة...", "Chargement des matchs et diffuseurs...", "Loading live fixtures & broadcasters...")
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 13f
                    typeface = fontReg
                    setPadding(0, dp(12), 0, 0)
                })
            })

            CoroutineScope(Dispatchers.Main).launch {
                val matches = fetchTodayMatches(forceRefresh = force)
                if (!dialog.isShowing) return@launch

                // Live Goal Alert detection across refreshes
                for (lm in matches) {
                    if (lm.state == "in") {
                        val h = lm.homeScore.toIntOrNull()
                        val a = lm.awayScore.toIntOrNull()
                        if (h != null && a != null) {
                            val prev = lastKnownLiveScores[lm.id]
                            if (prev != null && (h > prev.first || a > prev.second)) {
                                tvGoalAlertText.text = tr(
                                    "هدف مباشر! ${lm.homeTeam} $h - $a ${lm.awayTeam}",
                                    "BUT EN DIRECT ! ${lm.homeTeam} $h - $a ${lm.awayTeam}",
                                    "LIVE GOAL! ${lm.homeTeam} $h - $a ${lm.awayTeam}"
                                )
                                goalAlertBanner.visibility = View.VISIBLE
                            }
                            lastKnownLiveScores[lm.id] = h to a
                        }
                    }
                }

                // Auto-resolve any finished match predictions in D1
                val finishedTriples = matches.filter { it.state == "post" }.mapNotNull { fm ->
                    val h = fm.homeScore.toIntOrNull()
                    val a = fm.awayScore.toIntOrNull()
                    if (h != null && a != null) Triple(fm.id, h, a) else null
                }
                if (finishedTriples.isNotEmpty()) {
                    com.primeott.app.data.remote.ReyzoV4CloudManager.resolveFinishedMatchesAsync(finishedTriples)
                }

                loadedMatches = matches
                drawFilteredCards()

                // Load predictions & weekly leaderboard asynchronously and refresh cards seamlessly
                val snap = com.primeott.app.data.remote.ReyzoV4CloudManager.fetchMatchPredictionsAndLeaderboard(
                    context = context,
                    matchIds = matches.map { it.id }
                )
                if (dialog.isShowing) {
                    predictionsSnap = snap
                    drawFilteredCards()
                }
            }
        }

        btnRefresh.setOnClickListener { loadMatches(force = true) }

        dialog.setContentView(root)
        dialog.show()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        loadMatches(force = false)
    }
}
