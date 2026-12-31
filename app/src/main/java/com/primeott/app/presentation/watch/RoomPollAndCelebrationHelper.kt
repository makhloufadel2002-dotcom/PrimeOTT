package com.primeott.app.presentation.watch

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.AppFontManager
import com.primeott.app.presentation.common.LocaleHelper
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * RoomPollAndCelebrationHelper — Luxury Zero-Emoji Watch Room Movie Polls & Goal Celebrations (v4.0.9)
 * 100% real-time via RoomHubDO WebSocket broadcast (ZERO KV writes!).
 */
object RoomPollAndCelebrationHelper {

    data class PollOption(
        val id: String,
        val title: String,
        val poster: String,
        val isMovie: Boolean = true
    )

    /**
     * Launches a sleek vector-icon celebratory burst across the Watch Room overlay
     * when someone hits GOAL! (zero raw Unicode emojis).
     */
    fun spawnGoalCelebrationBurst(overlay: FrameLayout?, context: Context, bannerText: String = "GOAL!!") {
        if (overlay == null) return
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val width = overlay.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
        val height = overlay.height.takeIf { it > 0 } ?: dp(260)
        val cleanBanner = bannerText.replace("⚽", "").replace("🎉", "").trim().ifBlank { "GOAL!!" }

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#E610B981"), Color.parseColor("#E6047857"))
            ).apply {
                cornerRadius = 999f
                setStroke(dp(1), Color.parseColor("#99FFFFFF"))
            }
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply { topMargin = dp(18) }
        }
        pill.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_match_ball)
            setColorFilter(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) }
        })
        pill.addView(TextView(context).apply {
            text = cleanBanner
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = AppFontManager.getBold(context)
        })

        overlay.addView(pill)
        pill.animate().alpha(1f).translationY(dp(6).toFloat()).setDuration(240).withEndAction {
            pill.animate().alpha(0f).setStartDelay(1900).setDuration(350).withEndAction {
                overlay.removeView(pill)
            }.start()
        }.start()

        val iconResList = listOf(
            R.drawable.ic_match_ball,
            R.drawable.ic_react_fire,
            R.drawable.ic_react_clap,
            R.drawable.ic_match_ball,
            R.drawable.ic_react_fire,
            R.drawable.ic_react_heart,
            R.drawable.ic_match_ball,
            R.drawable.ic_react_clap
        )
        iconResList.forEachIndexed { idx, resId ->
            val sz = dp(Random.nextInt(22, 32))
            val iv = ImageView(context).apply {
                setImageResource(resId)
                if (resId == R.drawable.ic_match_ball) setColorFilter(Color.parseColor("#6EE7B7"))
                alpha = 0.94f
                layoutParams = FrameLayout.LayoutParams(sz, sz)
                val startX = (width * (0.12f + (idx * 0.105f))).coerceIn(dp(16).toFloat(), (width - dp(40)).toFloat())
                translationX = startX
                translationY = height.toFloat()
            }
            overlay.addView(iv)
            val animY = ObjectAnimator.ofFloat(iv, View.TRANSLATION_Y, height.toFloat(), dp(12).toFloat()).apply {
                duration = Random.nextLong(1400L, 2100L)
                startDelay = idx * 85L
            }
            val animA = ObjectAnimator.ofFloat(iv, View.ALPHA, 0.95f, 0f).apply {
                duration = 600L
                startDelay = animY.startDelay + animY.duration - 550L
            }
            animY.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    overlay.removeView(iv)
                }
            })
            animY.start()
            animA.start()
        }
    }

    /**
     * Luxury 20-second interactive Room Movie Poll sheet with movie posters,
     * live animated percentage fill bars, crimson-obsidian aesthetic, and zero emojis.
     */
    class LivePollSession(
        private val context: Context,
        val pollId: String,
        val options: List<PollOption>,
        private val isHost: Boolean,
        private val localVoterId: String = "__me__",
        private val onLocalVote: (Int) -> Unit,
        private val onWinnerSelected: (PollOption) -> Unit
    ) {
        private val votesByUser = HashMap<String, Int>()
        private var sheet: BottomSheetDialog? = null
        private var timer: CountDownTimer? = null
        private val optionCards = ArrayList<FrameLayout>()
        private val progressFills = ArrayList<View>()
        private val countViews = ArrayList<TextView>()
        private val percentViews = ArrayList<TextView>()
        private val checkBadges = ArrayList<FrameLayout>()
        private var tvCountdown: TextView? = null
        private var tvTotalVoters: TextView? = null
        private var myVotedIdx: Int = -1

        private fun formatOptionVotes(count: Int, lang: String): String = when (lang) {
            "ar" -> when (count) {
                0 -> "0 صوت"
                1 -> "صوت واحد"
                2 -> "صوتان"
                in 3..10 -> "$count أصوات"
                else -> "$count صوت"
            }
            "fr" -> if (count <= 1) "$count vote" else "$count votes"
            else -> if (count == 1) "1 vote" else "$count votes"
        }

        private fun formatTotalVoters(total: Int, lang: String): String = when (lang) {
            "ar" -> "$total مصوّت"
            "fr" -> if (total <= 1) "$total votant" else "$total votants"
            else -> if (total == 1) "1 voter" else "$total voters"
        }

        fun show() {
            val lang = SessionManager.getLanguage(context)
            fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }
            fun dp(v: Int) = WatchRoomUtils.dp(context, v)
            val fontBold = AppFontManager.getBold(context)
            val fontReg = AppFontManager.getRegular(context)

            val dlg = BottomSheetDialog(context)
            dlg.setOnShowListener {
                val bs = dlg.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
                bs?.setBackgroundColor(Color.TRANSPARENT)
                if (bs != null) {
                    BottomSheetBehavior.from(bs).apply {
                        skipCollapsed = true
                        state = BottomSheetBehavior.STATE_EXPANDED
                    }
                }
            }
            sheet = dlg

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = LocaleHelper.layoutDirection(context)
                setBackgroundResource(R.drawable.wt_bg_sheet)
                setPadding(dp(18), dp(12), dp(18), dp(24))
            }

            // Sleek handle
            root.addView(View(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#3DFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(14)
                }
            })

            // Luxury Header Row
            val head = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(14))
            }
            val emblem = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) }
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.parseColor("#4AE50914"), Color.parseColor("#1AE50914"))
                ).apply {
                    cornerRadius = dp(13).toFloat()
                    setStroke(dp(1), Color.parseColor("#66E50914"))
                }
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_match_flame)
                    setColorFilter(Color.parseColor("#FF4D57"))
                    layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                })
            }
            head.addView(emblem)

            val titleCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            titleCol.addView(TextView(context).apply {
                text = tr("تصويت فيلم السهرة", "Sondage Film de la soirée", "Movie Night Poll")
                setTextColor(Color.WHITE)
                textSize = 17.5f
                typeface = fontBold
            })
            titleCol.addView(TextView(context).apply {
                text = tr("اضغط لاختيار الفيلم الذي تود مشاهدته الآن", "Touchez un film pour voter en direct", "Tap a movie below to cast your live vote")
                setTextColor(Color.parseColor("#8D99AE"))
                textSize = 11.5f
                typeface = fontReg
                setPadding(0, dp(2), 0, 0)
            })
            head.addView(titleCol)

            // Right Status Pills Column (Voters + Countdown)
            val pillsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val votersPill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(9), dp(5), dp(9), dp(5))
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#1AFFFFFF"))
                    setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(6)
                }
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_wt_people)
                    setColorFilter(Color.parseColor("#CBD5E1"))
                    layoutParams = LinearLayout.LayoutParams(dp(12), dp(12)).apply { marginEnd = dp(4) }
                })
                tvTotalVoters = TextView(context).apply {
                    text = formatTotalVoters(0, lang)
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 11f
                    typeface = fontBold
                }
                addView(tvTotalVoters)
            }
            pillsRow.addView(votersPill)

            tvCountdown = TextView(context).apply {
                text = "20s"
                setTextColor(Color.parseColor("#FDE68A"))
                textSize = 12f
                typeface = fontBold
                setPadding(dp(10), dp(5), dp(10), dp(5))
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#2AF59E0B"))
                    setStroke(dp(1), Color.parseColor("#66F59E0B"))
                }
            }
            pillsRow.addView(tvCountdown)
            head.addView(pillsRow)
            root.addView(head)

            optionCards.clear()
            progressFills.clear()
            countViews.clear()
            percentViews.clear()
            checkBadges.clear()

            options.forEachIndexed { idx, opt ->
                val cardWrap = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(10)
                    }
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#161822"), Color.parseColor("#10121A"))
                    ).apply {
                        cornerRadius = dp(16).toFloat()
                        setStroke(dp(1), Color.parseColor("#24FFFFFF"))
                    }
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(16).toFloat())
                        }
                    }
                    clipToOutline = true
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        myVotedIdx = idx
                        onLocalVote(idx)
                        registerVote(localVoterId.ifBlank { "__me__" }, idx)
                    }
                }

                // Animated Vote Percentage Fill Layer
                val fillBar = View(context).apply {
                    layoutParams = FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START)
                    background = GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf(Color.parseColor("#38E50914"), Color.parseColor("#14E50914"))
                    )
                }
                cardWrap.addView(fillBar)

                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(11), dp(10), dp(13), dp(10))
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }

                // Movie Poster Thumbnail
                val posterFrame = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(58)).apply { marginEnd = dp(12) }
                    background = GradientDrawable().apply {
                        cornerRadius = dp(9).toFloat()
                        setColor(Color.parseColor("#1D202D"))
                    }
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(9).toFloat())
                        }
                    }
                    clipToOutline = true
                }
                val ivPoster = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
                if (opt.poster.isNotBlank()) {
                    Glide.with(context).load(opt.poster).centerCrop().into(ivPoster)
                } else {
                    ivPoster.setImageResource(R.drawable.ic_wt_movie)
                    ivPoster.setPadding(dp(10), dp(10), dp(10), dp(10))
                    ivPoster.setColorFilter(Color.parseColor("#64748B"))
                }
                posterFrame.addView(ivPoster)
                row.addView(posterFrame)

                val txtCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(10)
                    }
                }
                txtCol.addView(TextView(context).apply {
                    text = opt.title
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    typeface = fontBold
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                })
                val tvCnt = TextView(context).apply {
                    text = formatOptionVotes(0, lang)
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 11.5f
                    typeface = fontReg
                    setPadding(0, dp(3), 0, 0)
                }
                txtCol.addView(tvCnt)
                row.addView(txtCol)

                val rightCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                }
                val tvPct = TextView(context).apply {
                    text = "0%"
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 13.5f
                    typeface = fontBold
                }
                val checkBadge = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { topMargin = dp(4) }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#18FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                    }
                }
                rightCol.addView(tvPct)
                rightCol.addView(checkBadge)
                row.addView(rightCol)

                cardWrap.addView(row)
                optionCards.add(cardWrap)
                progressFills.add(fillBar)
                countViews.add(tvCnt)
                percentViews.add(tvPct)
                checkBadges.add(checkBadge)

                AnimUtils.attachPressBounce(cardWrap)
                root.addView(cardWrap)
            }

            dlg.setContentView(root)
            dlg.setOnDismissListener { timer?.cancel() }
            AppFontManager.applyToDialog(dlg, context)
            dlg.show()

            timer = object : CountDownTimer(20_000L, 1000L) {
                override fun onTick(ms: Long) {
                    tvCountdown?.text = "${(ms / 1000L).coerceAtLeast(1)}s"
                }

                override fun onFinish() {
                    val counts = IntArray(options.size)
                    votesByUser.values.forEach { if (it in options.indices) counts[it]++ }
                    val bestIdx = counts.indices.maxByOrNull { counts[it] } ?: 0
                    val winner = options[bestIdx]
                    dlg.dismiss()
                    Toast.makeText(
                        context,
                        tr("الفيلم الفائز بالتصويت: ${winner.title}", "Gagnant du sondage : ${winner.title}", "Poll Winner: ${winner.title}"),
                        Toast.LENGTH_LONG
                    ).show()
                    if (isHost) {
                        onWinnerSelected(winner)
                    }
                }
            }.start()
        }

        fun registerVote(voterId: String, optionIndex: Int) {
            if (optionIndex !in options.indices) return
            val cleanVoter = voterId.trim().lowercase(java.util.Locale.US).ifBlank { "__me__" }
            votesByUser[cleanVoter] = optionIndex
            val lang = SessionManager.getLanguage(context)
            val totalVoters = votesByUser.size.coerceAtLeast(1)
            val counts = IntArray(options.size)
            votesByUser.values.forEach { if (it in options.indices) counts[it]++ }
            tvTotalVoters?.text = formatTotalVoters(votesByUser.size, lang)

            val dp16 = WatchRoomUtils.dp(context, 16).toFloat()
            val dp1 = WatchRoomUtils.dp(context, 1)
            val dp12 = WatchRoomUtils.dp(context, 12)

            for (i in options.indices) {
                val cnt = counts[i]
                val pct = ((cnt * 100f) / totalVoters).toInt().coerceIn(0, 100)
                val isSelected = (i == myVotedIdx)

                countViews.getOrNull(i)?.apply {
                    text = formatOptionVotes(cnt, lang)
                    setTextColor(Color.parseColor(if (isSelected) "#FCA5A5" else "#94A3B8"))
                }
                percentViews.getOrNull(i)?.apply {
                    text = "$pct%"
                    setTextColor(Color.parseColor(if (isSelected) "#FF4D57" else "#E2E8F0"))
                }
                optionCards.getOrNull(i)?.let { card ->
                    card.background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isSelected) intArrayOf(Color.parseColor("#241218"), Color.parseColor("#140B10"))
                        else intArrayOf(Color.parseColor("#161822"), Color.parseColor("#10121A"))
                    ).apply {
                        cornerRadius = dp16
                        setStroke(dp1, Color.parseColor(if (isSelected) "#CCE50914" else "#24FFFFFF"))
                    }
                    val fill = progressFills.getOrNull(i)
                    if (fill != null) {
                        fill.background = GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            if (isSelected) intArrayOf(Color.parseColor("#4AE50914"), Color.parseColor("#1AE50914"))
                            else intArrayOf(Color.parseColor("#24FFFFFF"), Color.parseColor("#0AFFFFFF"))
                        )
                        card.post {
                            val targetW = ((card.width * pct) / 100f).toInt()
                            val lp = fill.layoutParams
                            lp.width = targetW
                            fill.layoutParams = lp
                        }
                    }
                }
                checkBadges.getOrNull(i)?.let { badge ->
                    badge.removeAllViews()
                    badge.background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(if (isSelected) "#E50914" else "#18FFFFFF"))
                        setStroke(dp1, Color.parseColor(if (isSelected) "#FF6B73" else "#33FFFFFF"))
                    }
                    if (isSelected) {
                        badge.addView(ImageView(context).apply {
                            setImageResource(R.drawable.ic_watched_check)
                            setColorFilter(Color.WHITE)
                            layoutParams = FrameLayout.LayoutParams(dp12, dp12, Gravity.CENTER)
                        })
                    }
                }
            }
        }

        fun dismiss() {
            timer?.cancel()
            sheet?.dismiss()
        }
    }

    fun encodePollStartPayload(pollId: String, options: List<PollOption>): JSONObject {
        val arr = JSONArray()
        options.forEach { o ->
            arr.put(JSONObject().apply {
                put("id", o.id)
                put("title", o.title)
                put("poster", o.poster)
                put("isMovie", o.isMovie)
            })
        }
        return JSONObject().apply {
            put("pollId", pollId)
            put("options", arr)
        }
    }

    fun parsePollOptions(data: JSONObject): List<PollOption> {
        val arr = data.optJSONArray("options") ?: return emptyList()
        val out = ArrayList<PollOption>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optString("title").trim()
            if (t.isNotEmpty()) {
                out.add(PollOption(o.optString("id"), t, o.optString("poster"), o.optBoolean("isMovie", true)))
            }
        }
        return out
    }
}
