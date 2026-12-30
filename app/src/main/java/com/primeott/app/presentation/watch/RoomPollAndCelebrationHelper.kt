package com.primeott.app.presentation.watch

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.LocaleHelper
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * RoomPollAndCelebrationHelper — Live Watch Room Movie Polls & Goal Celebrations (v4.0.0)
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
     * Launches a gentle, non-intrusive celebratory burst across the Watch Room overlay
     * when someone hits ⚽ GOAL! or 🎉 Celebration.
     */
    fun spawnGoalCelebrationBurst(overlay: FrameLayout?, context: Context, bannerText: String = "⚽ GOAL!!") {
        if (overlay == null) return
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val width = overlay.width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
        val height = overlay.height.takeIf { it > 0 } ?: dp(260)

        // Subtle floating GOAL pill at top
        val pill = TextView(context).apply {
            text = bannerText
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(16), dp(7), dp(16), dp(7))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#CC10B981"), Color.parseColor("#CC0F766E"))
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
        overlay.addView(pill)
        pill.animate().alpha(1f).translationY(dp(6).toFloat()).setDuration(240).withEndAction {
            pill.animate().alpha(0f).setStartDelay(1900).setDuration(350).withEndAction {
                overlay.removeView(pill)
            }.start()
        }.start()

        // Gentle celebratory icons floating upward
        val emojis = listOf("⚽", "🔥", "🎉", "⭐", "⚽", "🔥", "🏆", "⚽")
        emojis.forEachIndexed { idx, emo ->
            val tv = TextView(context).apply {
                text = emo
                textSize = Random.nextInt(18, 28).toFloat()
                alpha = 0.92f
                val startX = (width * (0.12f + (idx * 0.105f))).coerceIn(dp(16).toFloat(), (width - dp(40)).toFloat())
                translationX = startX
                translationY = height.toFloat()
            }
            overlay.addView(tv)
            val animY = ObjectAnimator.ofFloat(tv, View.TRANSLATION_Y, height.toFloat(), dp(12).toFloat()).apply {
                duration = Random.nextLong(1400L, 2100L)
                startDelay = idx * 85L
            }
            val animA = ObjectAnimator.ofFloat(tv, View.ALPHA, 0.95f, 0f).apply {
                duration = 600L
                startDelay = animY.startDelay + animY.duration - 550L
            }
            animY.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    overlay.removeView(tv)
                }
            })
            animY.start()
            animA.start()
        }
    }

    /**
     * Opens a live 20-second interactive Room Movie Poll sheet.
     * Supports live remote votes via [onVoteUpdate] and auto-selects winner on finish.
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
        private val barViews = ArrayList<TextView>()
        private val countViews = ArrayList<TextView>()
        private var tvCountdown: TextView? = null
        private var tvTotalVoters: TextView? = null
        private var myVotedIdx: Int = -1

        private fun formatOptionVotes(count: Int, lang: String): String = when (lang) {
            "ar" -> when (count) {
                0 -> "0 صوت"
                1 -> "صوت واحد (1)"
                2 -> "صوتان (2)"
                in 3..10 -> "$count أصوات"
                else -> "$count صوت"
            }
            "fr" -> if (count <= 1) "$count vote" else "$count votes"
            else -> if (count == 1) "1 vote" else "$count votes"
        }

        private fun formatTotalVoters(total: Int, lang: String): String = when (lang) {
            "ar" -> "👥 $total مصوّت"
            "fr" -> if (total <= 1) "👥 $total votant" else "👥 $total votants"
            else -> if (total == 1) "👥 1 voter" else "👥 $total voters"
        }

        fun show() {
            val lang = SessionManager.getLanguage(context)
            fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }
            fun dp(v: Int) = WatchRoomUtils.dp(context, v)

            val dlg = BottomSheetDialog(context)
            dlg.setOnShowListener {
                dlg.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
                    ?.setBackgroundColor(Color.TRANSPARENT)
            }
            sheet = dlg

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = LocaleHelper.layoutDirection(context)
                background = GradientDrawable().apply {
                    cornerRadii = floatArrayOf(dp(24).toFloat(), dp(24).toFloat(), dp(24).toFloat(), dp(24).toFloat(), 0f, 0f, 0f, 0f)
                    setColor(Color.parseColor("#0D1322"))
                }
                setPadding(dp(18), dp(16), dp(18), dp(24))
            }

            val head = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(12))
            }
            head.addView(TextView(context).apply {
                text = tr("📊 تصويت فيلم السهرة", "📊 Sondage Film de la soirée", "📊 Room Movie Night Poll")
                setTextColor(Color.WHITE)
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            tvTotalVoters = TextView(context).apply {
                text = formatTotalVoters(0, lang)
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#1F38BDF8"))
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(6)
                }
            }
            head.addView(tvTotalVoters)
            tvCountdown = TextView(context).apply {
                text = "20s"
                setTextColor(Color.parseColor("#FCD34D"))
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#24F59E0B"))
                }
            }
            head.addView(tvCountdown)
            root.addView(head)

            barViews.clear()
            countViews.clear()
            options.forEachIndexed { idx, opt ->
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor("#14FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#22FFFFFF"))
                    }
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(8)
                    }
                    setOnClickListener {
                        myVotedIdx = idx
                        onLocalVote(idx)
                        registerVote(localVoterId.ifBlank { "__me__" }, idx)
                    }
                }
                val tvTitle = TextView(context).apply {
                    text = "${idx + 1}. ${opt.title}"
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                val tvCnt = TextView(context).apply {
                    text = formatOptionVotes(0, lang)
                    setTextColor(Color.parseColor("#7DD3FC"))
                    textSize = 12.5f
                    typeface = Typeface.DEFAULT_BOLD
                }
                barViews.add(tvTitle)
                countViews.add(tvCnt)
                card.addView(tvTitle)
                card.addView(tvCnt)
                AnimUtils.attachPressBounce(card)
                root.addView(card)
            }

            dlg.setContentView(root)
            dlg.setOnDismissListener { timer?.cancel() }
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
                        tr("🏆 الفيلم الفائز بالتصويت: ${winner.title}", "🏆 Gagnant du sondage : ${winner.title}", "🏆 Poll Winner: ${winner.title}"),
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
            val totalVoters = votesByUser.size
            val counts = IntArray(options.size)
            votesByUser.values.forEach { if (it in options.indices) counts[it]++ }
            tvTotalVoters?.text = formatTotalVoters(totalVoters, lang)
            for (i in options.indices) {
                countViews.getOrNull(i)?.text = formatOptionVotes(counts[i], lang)
                val parent = countViews.getOrNull(i)?.parent as? View
                val isSelected = (i == myVotedIdx)
                parent?.background = GradientDrawable().apply {
                    cornerRadius = WatchRoomUtils.dp(context, 14).toFloat()
                    setColor(Color.parseColor(if (isSelected) "#2CE50914" else "#14FFFFFF"))
                    setStroke(WatchRoomUtils.dp(context, 1), Color.parseColor(if (isSelected) "#E50914" else "#22FFFFFF"))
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
