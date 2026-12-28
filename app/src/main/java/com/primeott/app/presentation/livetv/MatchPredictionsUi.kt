package com.primeott.app.presentation.livetv

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.primeott.app.R
import com.primeott.app.data.remote.MatchCommunitySplit
import com.primeott.app.data.remote.MatchPredictionEntry
import com.primeott.app.data.remote.PredictorLeaderEntry
import com.primeott.app.data.remote.ReyzoV4CloudManager
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.auth.AvatarStorageHelper
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.common.VerifiedBadgeHelper
import com.primeott.app.presentation.watch.WatchRoomUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * MatchPredictionsUi — Match Night Score Predictions & Weekly Top Predictors Leaderboard (v4.0.0)
 */
object MatchPredictionsUi {

    fun showPredictScoreDialog(
        context: Context,
        matchId: String,
        homeTeam: String,
        awayTeam: String,
        existing: MatchPredictionEntry?,
        onSaved: (Int, Int, MatchCommunitySplit?) -> Unit
    ) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }
        fun dp(v: Int) = WatchRoomUtils.dp(context, v)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull() ?: Typeface.DEFAULT

        val authPrefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        if (authPrefs.getBoolean("is_guest", false)) {
            Toast.makeText(
                context,
                tr("سجّل دخولك أولاً للمشاركة في توقعات المباريات وكسب النقاط", "Connectez-vous pour pronostiquer et gagner des points", "Sign in first to predict matches & earn points"),
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        var predHome = existing?.predHome ?: 1
        var predAway = existing?.predAway ?: 0

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#0F172A"))
                setStroke(dp(1), Color.parseColor("#3334D399"))
            }
            setPadding(dp(20), dp(20), dp(20), dp(18))
            layoutParams = ViewGroup.LayoutParams(dp(330), ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        card.addView(TextView(context).apply {
            text = tr("🎯 توقّع نتيجة المباراة", "🎯 Pronostiquer le score", "🎯 Predict Match Score")
            setTextColor(Color.WHITE)
            textSize = 17.5f
            typeface = fontBold
            gravity = Gravity.CENTER
        })
        card.addView(TextView(context).apply {
            text = tr(
                "3 نقاط للنتيجة الدقيقة • 1 نقطة للفائز الصحيح",
                "3 pts score exact • 1 pt bon vainqueur",
                "3 pts exact score • 1 pt correct winner"
            )
            setTextColor(Color.parseColor("#34D399"))
            textSize = 11.5f
            typeface = fontReg
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(16))
        })

        val pickerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(18)
            }
        }

        fun makeStepper(teamName: String, initial: Int, onChange: (Int) -> Unit): LinearLayout {
            var value = initial
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = teamName
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 12.5f
                typeface = fontBold
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(dp(4), 0, dp(4), dp(8))
            })
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val tvNum = TextView(context).apply {
                text = "$value"
                setTextColor(Color.WHITE)
                textSize = 24f
                typeface = fontBold
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            }
            fun makeStepBtn(lbl: String, delta: Int) = TextView(context).apply {
                text = lbl
                setTextColor(Color.WHITE)
                textSize = 18f
                typeface = fontBold
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#1E293B"))
                    setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                setOnClickListener {
                    value = (value + delta).coerceIn(0, 15)
                    tvNum.text = "$value"
                    onChange(value)
                }
            }
            row.addView(makeStepBtn("−", -1))
            row.addView(tvNum)
            row.addView(makeStepBtn("+", 1))
            col.addView(row)
            return col
        }

        pickerRow.addView(makeStepper(homeTeam, predHome) { predHome = it })
        pickerRow.addView(TextView(context).apply {
            text = ":"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 22f
            typeface = fontBold
            setPadding(dp(6), dp(22), dp(6), 0)
        })
        pickerRow.addView(makeStepper(awayTeam, predAway) { predAway = it })
        card.addView(pickerRow)

        val btnSubmit = TextView(context).apply {
            text = tr("تأكيد التوقّع ✓", "Valider mon pronostic ✓", "Lock In Prediction ✓")
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#0F766E"), Color.parseColor("#10B981"))
            ).apply { cornerRadius = dp(14).toFloat() }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44))
        }
        AnimUtils.attachPressBounce(btnSubmit)
        btnSubmit.setOnClickListener {
            btnSubmit.isEnabled = false
            btnSubmit.text = "..."
            CoroutineScope(Dispatchers.Main).launch {
                val (ok, split) = ReyzoV4CloudManager.submitMatchPrediction(
                    context, matchId, homeTeam, awayTeam, predHome, predAway
                )
                if (ok) {
                    dialog.dismiss()
                    Toast.makeText(
                        context,
                        tr("تم حفظ توقعك: $predHome - $predAway 🎯", "Pronostic enregistré : $predHome - $predAway 🎯", "Prediction locked: $predHome - $predAway 🎯"),
                        Toast.LENGTH_SHORT
                    ).show()
                    onSaved(predHome, predAway, split)
                } else {
                    btnSubmit.isEnabled = true
                    btnSubmit.text = tr("تأكيد التوقّع ✓", "Valider mon pronostic ✓", "Lock In Prediction ✓")
                    Toast.makeText(context, tr("تعذّر حفظ التوقّع", "Erreur d'enregistrement", "Failed to save prediction"), Toast.LENGTH_SHORT).show()
                }
            }
        }
        card.addView(btnSubmit)

        dialog.setContentView(card)
        dialog.show()
    }

    fun showLeaderboardDialog(
        context: Context,
        leaders: List<PredictorLeaderEntry>,
        onOpenUserProfile: ((String) -> Unit)? = null
    ) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }
        fun dp(v: Int) = WatchRoomUtils.dp(context, v)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull() ?: Typeface.DEFAULT

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#0B1120"))
                setStroke(dp(1), Color.parseColor("#33F59E0B"))
            }
            setPadding(dp(18), dp(18), dp(18), dp(16))
            layoutParams = ViewGroup.LayoutParams(dp(345), ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val headRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        headRow.addView(TextView(context).apply {
            text = tr("🏆 متصدرو توقعات REYZO", "🏆 Top Pronostiqueurs REYZO", "🏆 REYZO Top Predictors")
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        headRow.addView(TextView(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 16f
            setPadding(dp(8), dp(4), dp(4), dp(4))
            setOnClickListener { dialog.dismiss() }
        })
        root.addView(headRow)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360))
        }
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        if (leaders.isEmpty()) {
            list.addView(TextView(context).apply {
                text = tr(
                    "كن أول من يتوقع نتائج اليوم ويتصدر القائمة! ⚽",
                    "Soyez le premier à pronostiquer et prendre la 1ère place ! ⚽",
                    "Be the first to predict today's matches and top the board! ⚽"
                )
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                typeface = fontReg
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(48), dp(12), dp(48))
            })
        } else {
            leaders.forEach { entry ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor(if (entry.rank <= 3) "#18F59E0B" else "#12FFFFFF"))
                        setStroke(dp(1), Color.parseColor(if (entry.rank == 1) "#66F59E0B" else "#16FFFFFF"))
                    }
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(8)
                    }
                    setOnClickListener {
                        if (onOpenUserProfile != null) {
                            dialog.dismiss()
                            onOpenUserProfile(entry.username)
                        }
                    }
                }

                val medal = when (entry.rank) {
                    1 -> "🥇"
                    2 -> "🥈"
                    3 -> "🥉"
                    else -> "#${entry.rank}"
                }
                row.addView(TextView(context).apply {
                    text = medal
                    setTextColor(Color.parseColor("#FCD34D"))
                    textSize = if (entry.rank <= 3) 16f else 12.5f
                    typeface = fontBold
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
                })

                val avFrame = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) }
                }
                val tvInit = TextView(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#1E293B"))
                    }
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    typeface = fontBold
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(dp(36), dp(36))
                }
                val ivPhoto = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    visibility = View.GONE
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
                    }
                    clipToOutline = true
                    layoutParams = FrameLayout.LayoutParams(dp(36), dp(36))
                }
                AvatarStorageHelper.loadBase64OrRemoteAvatar(
                    context = context,
                    userKey = entry.username.lowercase(Locale.US),
                    avatarBase64 = entry.avatarBase64,
                    ivPhoto = ivPhoto,
                    tvFallback = tvInit,
                    fallbackText = entry.displayName.take(1).uppercase(Locale.getDefault()).ifEmpty { "R" }
                )
                avFrame.addView(tvInit)
                avFrame.addView(ivPhoto)
                row.addView(avFrame)

                val nameCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                nameCol.addView(TextView(context).apply {
                    VerifiedBadgeHelper.applyNameWithBadge(this, entry.displayName, entry.isVerified, entry.verifiedBadge, sizeDp = 14)
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                    typeface = fontBold
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                nameCol.addView(TextView(context).apply {
                    text = "@${entry.username} • 🎯 ${entry.exactHits}"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 11f
                    typeface = fontReg
                })
                row.addView(nameCol)

                row.addView(TextView(context).apply {
                    text = "${entry.points} pts"
                    setTextColor(Color.parseColor("#FCD34D"))
                    textSize = 13f
                    typeface = fontBold
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(999).toFloat()
                        setColor(Color.parseColor("#24F59E0B"))
                    }
                })
                list.addView(row)
            }
        }
        scroll.addView(list)
        root.addView(scroll)

        dialog.setContentView(root)
        dialog.show()
    }
}
