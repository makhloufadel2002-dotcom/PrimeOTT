package com.primeott.app.presentation.livetv

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.Channel
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.watch.WatchRoomUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val homeTeam: String,
    val homeLogo: String,
    val awayTeam: String,
    val awayLogo: String,
    val homeScore: String,
    val awayScore: String,
    val state: String, // "in" (LIVE), "pre" (UPCOMING), "post" (FT)
    val statusText: String,
    val kickoffLocal: String
)

/**
 * MatchCenterManager — مركز المباريات اليومي داخل Live TV:
 * • يجلب مباريات اليوم المباشرة والقادمة بتوقيت جهاز المستخدم تلقائياً (الجزائر UTC+1 وغيرها)
 * • يعرض شعارات الفرق الرسمية، النتيجة المباشرة، وحالة LIVE
 * • يربط كل مباراة تلقائياً بأفضل قناة رياضية متوفرة مع زر «شاهد القناة» وزر «Watch Party» فوري
 */
object MatchCenterManager {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private var cachedMatches: List<FootballMatchItem> = emptyList()
    private var lastFetchTimeMs: Long = 0L

    suspend fun fetchTodayMatches(forceRefresh: Boolean = false): List<FootballMatchItem> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedMatches.isNotEmpty() && (now - lastFetchTimeMs) < 180_000L) {
            return@withContext cachedMatches
        }
        try {
            val req = Request.Builder()
                .url("https://site.api.espn.com/apis/site/v2/sports/soccer/all/scoreboard")
                .header("User-Agent", "Mozilla/5.0")
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() ?: "" else ""
            }
            if (body.isBlank()) return@withContext cachedMatches

            val root = JSONObject(body)
            val events = root.optJSONArray("events") ?: return@withContext emptyList()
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

                val rawSlug = ev.optJSONObject("season")?.optString("slug", "") ?: ""
                val cleanLeague = formatLeagueName(rawSlug)

                val statusLabel = when (state) {
                    "in" -> if (displayClock.isNotBlank() && displayClock != "0'") "LIVE $displayClock" else "LIVE"
                    "post" -> shortDetail.ifBlank { "FT" }
                    else -> localTime.ifBlank { shortDetail.ifBlank { "Today" } }
                }

                parsed.add(
                    FootballMatchItem(
                        id = ev.optString("id", "$i"),
                        league = cleanLeague,
                        homeTeam = hTeam.optString("shortDisplayName").ifBlank { hTeam.optString("displayName", "Home") },
                        homeLogo = hTeam.optString("logo", ""),
                        awayTeam = aTeam.optString("shortDisplayName").ifBlank { aTeam.optString("displayName", "Away") },
                        awayLogo = aTeam.optString("logo", ""),
                        homeScore = homeObj.optString("score", "0"),
                        awayScore = awayObj.optString("score", "0"),
                        state = state,
                        statusText = statusLabel,
                        kickoffLocal = localTime
                    )
                )
            }

            val sorted = parsed.sortedWith(
                compareBy<FootballMatchItem> {
                    when (it.state) {
                        "in" -> 0
                        "pre" -> 1
                        else -> 2
                    }
                }.thenBy { it.kickoffLocal }
            )
            cachedMatches = sorted
            lastFetchTimeMs = now
            sorted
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

    fun findBestSportsChannel(allChannels: List<Channel>, match: FootballMatchItem): Channel? {
        if (allChannels.isEmpty()) return null
        val priorityKeywords = listOf(
            "BEIN SPORTS 1", "BEIN SPORT 1", "BEIN 1", "BEIN SPORTS PREMIUM",
            "BEIN SPORTS", "BEIN", "SSC 1", "SSC", "CANAL+ FOOT", "CANAL+ SPORT",
            "DAZN", "RMC SPORT", "TNT SPORT", "SKY SPORTS", "KASS", "SPORT"
        )
        for (kw in priorityKeywords) {
            val found = allChannels.firstOrNull { ch ->
                ch.name.uppercase(Locale.US).contains(kw)
            }
            if (found != null) return found
        }
        return allChannels.firstOrNull()
    }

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
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull()

        val sheet = BottomSheetDialog(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            setBackgroundResource(R.drawable.wt_bg_sheet)
            setPadding(dp(18), dp(12), dp(18), dp(22))
            minimumWidth = context.resources.displayMetrics.widthPixels
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Drag handle
        root.addView(View(context).apply {
            setBackgroundResource(R.drawable.wt_bg_chat_system)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(14)
            }
        })

        // Title header + refresh button
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val iconWrap = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2EE50914"))
                setStroke(dp(1), Color.parseColor("#66FF4B55"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
        }
        iconWrap.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_match_ball)
            setColorFilter(Color.parseColor("#FF4B55"))
            layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER)
        })

        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(context).apply {
            text = tr("مركز المباريات اليومي", "Matchs du jour", "Daily Match Center")
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
        })
        titleCol.addView(TextView(context).apply {
            text = tr(
                "نتائج مباشرة بتوقيتك المحلي • اضغط لمشاهدة القناة أو فتح سهرة",
                "Scores en direct à votre heure locale • Regarder ou Watch Party",
                "Live scores in your local time • Tap to watch or start Watch Party"
            )
            setTextColor(Color.parseColor("#8D99AE"))
            textSize = 11f
            typeface = fontReg ?: Typeface.DEFAULT
        })

        val btnRefresh = FrameLayout(context).apply {
            setBackgroundResource(R.drawable.wt_bg_circle_glass)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        }
        btnRefresh.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_wt_refresh)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnRefresh)

        header.addView(iconWrap)
        header.addView(titleCol)
        header.addView(btnRefresh)
        root.addView(header)

        // Scrollable matches list container
        val maxH = (context.resources.displayMetrics.heightPixels * 0.66f).toInt()
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxH)
        }
        val listCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        scroll.addView(listCol)
        root.addView(scroll)

        fun renderMatches(force: Boolean) {
            listCol.removeAllViews()
            listCol.addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, dp(42), 0, dp(42))
                addView(ProgressBar(context).apply {
                    indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
                })
                addView(TextView(context).apply {
                    text = tr("جاري جلب جدول المباريات المباشر...", "Chargement des matchs en direct...", "Loading live fixtures...")
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12.5f
                    typeface = fontReg ?: Typeface.DEFAULT
                    setPadding(0, dp(10), 0, 0)
                })
            })

            CoroutineScope(Dispatchers.Main).launch {
                val matches = fetchTodayMatches(forceRefresh = force)
                if (!sheet.isShowing) return@launch
                listCol.removeAllViews()

                if (matches.isEmpty()) {
                    listCol.addView(TextView(context).apply {
                        text = tr(
                            "لا توجد مباريات مجدولة الآن — يمكنك تصفح القنوات الرياضية مباشرة.",
                            "Aucun match en ce moment — parcourez vos chaînes sportives.",
                            "No matches scheduled right now — browse your sports channels directly."
                        )
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 13f
                        gravity = Gravity.CENTER
                        typeface = fontReg ?: Typeface.DEFAULT
                        setPadding(dp(16), dp(36), dp(16), dp(36))
                    })
                    return@launch
                }

                matches.take(25).forEach { m ->
                    val isLive = m.state == "in"
                    val isFinished = m.state == "post"
                    val card = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundResource(if (isLive) R.drawable.wt_bg_feature_crimson else R.drawable.wt_bg_glass_card)
                        setPadding(dp(14), dp(11), dp(14), dp(11))
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(10) }
                    }

                    // Top Meta Row: League + Status Pill
                    val metaRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(9) }
                    }
                    metaRow.addView(TextView(context).apply {
                        text = m.league
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 10.5f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    metaRow.addView(TextView(context).apply {
                        text = m.statusText
                        textSize = 10f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        setTextColor(if (isLive) Color.WHITE else if (isFinished) Color.parseColor("#94A3B8") else Color.parseColor("#34D399"))
                        background = GradientDrawable().apply {
                            cornerRadius = 999f
                            setColor(
                                when {
                                    isLive -> Color.parseColor("#E50914")
                                    isFinished -> Color.parseColor("#24FFFFFF")
                                    else -> Color.parseColor("#2410B981")
                                }
                            )
                        }
                        setPadding(dp(9), dp(3), dp(9), dp(3))
                    })
                    card.addView(metaRow)

                    // Teams & Score Row (Always LTR for clean Home vs Away score alignment)
                    val teamsRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutDirection = View.LAYOUT_DIRECTION_LTR
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(10) }
                    }

                    fun buildTeamCol(name: String, logo: String, alignEnd: Boolean): LinearLayout {
                        return LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = if (alignEnd) (Gravity.END or Gravity.CENTER_VERTICAL) else (Gravity.START or Gravity.CENTER_VERTICAL)
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            val tv = TextView(context).apply {
                                text = name
                                setTextColor(Color.WHITE)
                                textSize = 12.5f
                                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                                maxLines = 1
                                ellipsize = TextUtils.TruncateAt.END
                                gravity = if (alignEnd) Gravity.END else Gravity.START
                                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                            }
                            val iv = ImageView(context).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                                    if (alignEnd) marginStart = dp(7) else marginEnd = dp(7)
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
                        text = if (m.state == "pre") "VS" else "${m.homeScore} - ${m.awayScore}"
                        setTextColor(if (isLive) Color.parseColor("#FF6B74") else Color.WHITE)
                        textSize = if (m.state == "pre") 11.5f else 15f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        minWidth = dp(52)
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        background = GradientDrawable().apply {
                            cornerRadius = dpF(8f)
                            setColor(Color.parseColor("#18FFFFFF"))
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

                    // Bottom Action Buttons: Watch Channel + Start Watch Party
                    val actionsRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val matchTitle = "${m.homeTeam} vs ${m.awayTeam}"

                    val btnWatch = TextView(context).apply {
                        text = tr("شاهد البث", "Regarder", "Watch Live")
                        setTextColor(Color.WHITE)
                        textSize = 11.5f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setBackgroundResource(R.drawable.wt_bg_btn_crimson)
                        layoutParams = LinearLayout.LayoutParams(0, dp(33), 1f).apply { marginEnd = dp(7) }
                        setOnClickListener {
                            val ch = findBestSportsChannel(allChannels, m)
                            if (ch != null) {
                                sheet.dismiss()
                                onPlayChannel(ch, matchTitle)
                            } else {
                                Toast.makeText(
                                    context,
                                    tr("جاري تحميل القنوات، حاول بعد لحظة", "Chargement des chaînes...", "Channels still loading..."),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    val btnParty = TextView(context).apply {
                        text = tr("سهرة جماعية", "Watch Party", "Watch Party")
                        setTextColor(Color.WHITE)
                        textSize = 11.5f
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        setBackgroundResource(R.drawable.wt_bg_btn_glass)
                        layoutParams = LinearLayout.LayoutParams(0, dp(33), 1f)
                        setOnClickListener {
                            val ch = findBestSportsChannel(allChannels, m)
                            if (ch != null) {
                                sheet.dismiss()
                                onStartWatchParty(ch, matchTitle)
                            } else {
                                Toast.makeText(
                                    context,
                                    tr("جاري تحميل القنوات، حاول بعد لحظة", "Chargement des chaînes...", "Channels still loading..."),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    AnimUtils.attachPressBounce(btnWatch)
                    AnimUtils.attachPressBounce(btnParty)
                    DeviceDisplayUtils.attachTvFocusEffect(btnWatch, 1.04f, 12f, true)
                    DeviceDisplayUtils.attachTvFocusEffect(btnParty, 1.04f, 12f, true)
                    actionsRow.addView(btnWatch)
                    actionsRow.addView(btnParty)
                    card.addView(actionsRow)

                    listCol.addView(card)
                }
            }
        }

        btnRefresh.setOnClickListener { renderMatches(force = true) }

        sheet.setContentView(root)
        sheet.setOnShowListener {
            val bs = sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
            if (bs != null) {
                bs.setBackgroundColor(Color.TRANSPARENT)
                BottomSheetBehavior.from(bs).apply {
                    skipCollapsed = true
                    state = BottomSheetBehavior.STATE_EXPANDED
                }
            }
            renderMatches(force = false)
        }
        sheet.show()
    }
}
