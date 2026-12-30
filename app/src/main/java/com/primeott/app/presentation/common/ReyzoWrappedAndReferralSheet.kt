package com.primeott.app.presentation.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.ReyzoV4CloudManager
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.auth.AvatarStorageHelper
import com.primeott.app.presentation.friends.FriendsManager
import com.primeott.app.presentation.watch.WatchRoomUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * ReyzoWrappedAndReferralSheet —
 * 1) Invite & Earn VIP Referral Program bottom sheet (reyzo-tv.pages.dev/?ref=@username)
 * 2) Shareable 1080x1920 9:16 OLED "Reyzo Wrapped" Story Card PNG generator + Share Sheet.
 */
object ReyzoWrappedAndReferralSheet {

    fun showInviteAndEarnSheet(context: Context) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }
        fun dp(v: Int) = WatchRoomUtils.dp(context, v)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull() ?: Typeface.DEFAULT

        val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("is_guest", false)) {
            Toast.makeText(
                context,
                tr("سجّل دخولك أولاً للحصول على كود الدعوة الخاص بك", "Connectez-vous pour obtenir votre code d'invitation", "Sign in first to get your invite code"),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val handle = FriendsManager.getCurrentUserKey(context).trim().lowercase(Locale.US)
        val fallbackLink = if (handle.isNotEmpty()) "https://reyzo-tv.pages.dev/?ref=$handle" else "https://reyzo-tv.pages.dev/"

        val sheet = BottomSheetDialog(context)
        sheet.setOnShowListener {
            sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#111726"), Color.parseColor("#080B12"))
            ).apply {
                cornerRadii = floatArrayOf(dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(), 0f, 0f, 0f, 0f)
            }
            setPadding(dp(20), dp(12), dp(20), dp(26))
        }
        KeyboardInsetsHelper.configureBottomSheetForKeyboard(sheet, root)

        // Handle pill
        root.addView(View(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#38FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(16)
            }
        })

        // Official Blue Verified Badge Hero Halo (Vector — matches actual 30-day Blue Badge reward!)
        val heroHalo = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1F1D9BF0"))
                setStroke(dp(1), Color.parseColor("#661D9BF0"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(66), dp(66)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
            addView(android.widget.ImageView(context).apply {
                setImageResource(R.drawable.ic_verified_badge_blue)
                layoutParams = FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER)
            })
        }
        root.addView(heroHalo)

        root.addView(TextView(context).apply {
            text = tr("ادعُ أصدقاءك واحصل على التوثيق الأزرق", "Invitez vos amis & obtenez le Badge Bleu", "Invite Friends & Earn Blue Verified")
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = fontBold
            gravity = Gravity.CENTER
        })

        val tvReferralDesc = TextView(context).apply {
            text = tr(
                "تُحتسب النقطة فقط عند تسجيل صديقك حساباً جديداً داخل التطبيق باستخدام كودك. عند 5 حسابات مسجّلة تحصل على شارة التوثيق الزرقاء المؤقتة لمدة 30 يوماً.",
                "Un point est validé uniquement lorsqu'un ami crée un compte dans l'app avec votre code. À 5 inscriptions, recevez le badge vérifié bleu temporaire (30 jours).",
                "Points count only when a friend creates a real account in the app with your code. Reach 5 signups to unlock a temporary 30-day Blue Verified Badge."
            )
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            typeface = fontReg
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(6), dp(4), dp(14))
        }
        root.addView(tvReferralDesc)

        // Compact 3-Step Visual Pill Strip
        val stepsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        }
        var tvStep3RewardPill: TextView? = null
        listOf(
            tr("1. شارك الكود", "1. Partagez", "1. Share Code"),
            tr("2. يسجّل حساباً", "2. Inscription", "2. Real Signup"),
            tr("3. أزرق 30 يوم", "3. Bleu 30j", "3. Blue 30d")
        ).forEachIndexed { i, stepLabel ->
            val pillTv = TextView(context).apply {
                text = stepLabel
                setTextColor(Color.parseColor(if (i == 2) "#7DD3FC" else "#CBD5E1"))
                textSize = 10.5f
                typeface = fontBold
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(dp(6), dp(7), dp(6), dp(7))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(if (i == 2) "#1A1D9BF0" else "#10FFFFFF"))
                    setStroke(dp(1), Color.parseColor(if (i == 2) "#441D9BF0" else "#1FFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < 2) marginEnd = dp(6)
                }
            }
            if (i == 2) tvStep3RewardPill = pillTv
            stepsRow.addView(pillTv)
        }
        root.addView(stepsRow)

        // Progress Card (Blue Verified Theme)
        val progressCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#12FFFFFF"))
                setStroke(dp(1), Color.parseColor("#331D9BF0"))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val progTopRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tvCountLabel = TextView(context).apply {
            text = tr("جاري تحميل رصيد دعواتك...", "Chargement de vos parrainages...", "Loading your referral signups...")
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 13f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvCountBadge = TextView(context).apply {
            text = "0 / 5"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 12f
            typeface = fontBold
            setPadding(dp(9), dp(3), dp(9), dp(3))
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#241D9BF0"))
            }
        }
        progTopRow.addView(tvCountLabel)
        progTopRow.addView(tvCountBadge)

        val tvExpiryNote = TextView(context).apply {
            visibility = View.GONE
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 11.5f
            typeface = fontReg
            setPadding(0, dp(4), 0, 0)
        }

        val barTrack = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#20FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)).apply {
                topMargin = dp(10)
            }
        }
        val barFill = View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#1D9BF0"), Color.parseColor("#38BDF8"))
            ).apply { cornerRadius = 999f }
            layoutParams = FrameLayout.LayoutParams(dp(12), ViewGroup.LayoutParams.MATCH_PARENT)
        }
        barTrack.addView(barFill)
        progressCard.addView(progTopRow)
        progressCard.addView(tvExpiryNote)
        progressCard.addView(barTrack)
        root.addView(progressCard)

        // Personal Code Card (@username) with 1-tap Copy
        var activeInviteCode = handle
        var activeInviteUrl = fallbackLink

        val codeCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(11), dp(12), dp(11))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#0F1D9BF0"))
                setStroke(dp(1), Color.parseColor("#381D9BF0"))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val codeTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        codeTextCol.addView(TextView(context).apply {
            text = tr("كود الدعوة الخاص بك", "Votre code d'invitation", "Your Invite Code")
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10.5f
            typeface = fontReg
        })
        val tvCodeValue = TextView(context).apply {
            text = "@$handle"
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 15f
            typeface = fontBold
        }
        codeTextCol.addView(tvCodeValue)

        val btnCopyCode = TextView(context).apply {
            text = tr("نسخ الكود", "Copier", "Copy Code")
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2A1D9BF0"))
                setStroke(dp(1), Color.parseColor("#551D9BF0"))
            }
            setOnClickListener {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("ReyzoInviteCode", activeInviteCode))
                Toast.makeText(context, tr("تم نسخ الكود @$activeInviteCode ✓", "Code @$activeInviteCode copié ✓", "Code @$activeInviteCode copied ✓"), Toast.LENGTH_SHORT).show()
            }
        }
        AnimUtils.attachPressBounce(btnCopyCode)
        codeCard.addView(codeTextCol)
        codeCard.addView(btnCopyCode)
        root.addView(codeCard)

        // Share Link CTA Row
        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
        }
        val btnCopyLink = TextView(context).apply {
            text = tr("نسخ الرابط", "Copier le lien", "Copy Link")
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 13f
            typeface = fontBold
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.wt_bg_btn_glass)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("ReyzoInviteLink", activeInviteUrl))
                Toast.makeText(context, tr("تم نسخ رابط الدعوة ✓", "Lien d'invitation copié ✓", "Invite link copied ✓"), Toast.LENGTH_SHORT).show()
            }
        }
        val btnShare = TextView(context).apply {
            text = tr("مشاركة الدعوة", "Partager l'invitation", "Share Invite")
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#1D9BF0"), Color.parseColor("#0284C7"))
            ).apply { cornerRadius = dp(14).toFloat() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.35f)
            setOnClickListener {
                val shareMsg = tr(
                    "حمّل تطبيق REYZO TV مجاناً وأنشئ حسابك بكود الدعوة الخاص بي (@$activeInviteCode):\n$activeInviteUrl",
                    "Télécharge REYZO TV gratuitement et crée ton compte avec mon code d'invitation (@$activeInviteCode) :\n$activeInviteUrl",
                    "Download REYZO TV free and sign up using my invite code (@$activeInviteCode):\n$activeInviteUrl"
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                }
                context.startActivity(Intent.createChooser(sendIntent, tr("مشاركة دعوة REYZO TV", "Partager REYZO TV", "Share REYZO TV")))
            }
        }
        AnimUtils.attachPressBounce(btnCopyLink)
        AnimUtils.attachPressBounce(btnShare)
        btnRow.addView(btnCopyLink)
        btnRow.addView(btnShare)
        root.addView(btnRow)

        // Optional Claim Friend's Code section (visible ONLY for newly registered accounts that haven't claimed yet!)
        val claimContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, dp(14), 0, 0)
        }
        claimContainer.addView(TextView(context).apply {
            text = tr("هل دعاك صديق؟ أدخل كوده هنا", "Invité par un ami ? Entrez son code", "Invited by a friend? Enter their code")
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11.5f
            typeface = fontBold
            setPadding(0, 0, 0, dp(7))
        })
        val claimRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val etClaimCode = android.widget.EditText(context).apply {
            hint = "@username"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#64748B"))
            textSize = 13f
            typeface = fontReg
            setSingleLine(true)
            setBackgroundResource(R.drawable.wt_bg_pill_input)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(8) }
        }
        val btnClaimSubmit = TextView(context).apply {
            text = tr("تأكيد", "Valider", "Apply")
            setTextColor(Color.WHITE)
            textSize = 12.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.wt_bg_btn_glass)
            setPadding(dp(14), 0, dp(14), 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42))
            setOnClickListener {
                val entered = etClaimCode.text.toString().trim().removePrefix("@")
                if (entered.length < 2) {
                    Toast.makeText(context, tr("أدخل كود صديقك أولاً", "Entrez un code valide", "Enter a valid invite code"), Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                isEnabled = false
                CoroutineScope(Dispatchers.Main).launch {
                    val (ok, detail) = ReyzoV4CloudManager.claimReferralCode(context, entered)
                    isEnabled = true
                    if (ok) {
                        claimContainer.visibility = View.GONE
                        Toast.makeText(
                            context,
                            tr("تم احتساب الدعوة لصديقك @$detail ✓", "Parrainage validé pour @$detail ✓", "Invite credited to @$detail ✓"),
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        val errMsg = when (detail) {
                            "SELF_REFERRAL" -> tr("لا يمكنك استخدام كودك الشخصي", "Impossible d'utiliser votre propre code", "You cannot use your own code")
                            "ALREADY_CLAIMED" -> tr("لقد استخدمت كود دعوة مسبقاً", "Vous avez déjà validé un code", "You already claimed an invite code")
                            "DEVICE_ALREADY_USED", "DUPLICATE_IP" -> tr("تم استخدام هذا الجهاز مسبقاً في دعوة أخرى", "Cet appareil a déjà validé un parrainage", "This device already claimed a referral")
                            "ACCOUNT_TOO_OLD" -> tr("كود الدعوة متاح للحسابات الجديدة فقط (خلال 7 أيام)", "Réservé aux nouveaux comptes (7 jours max)", "Invite codes are only for new accounts (within 7 days)")
                            "CODE_NOT_FOUND" -> tr("كود الدعوة غير موجود", "Code introuvable", "Invite code not found")
                            else -> tr("تعذّر تفعيل الكود حالياً", "Impossible de valider le code", "Could not apply invite code")
                        }
                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        claimRow.addView(etClaimCode)
        claimRow.addView(btnClaimSubmit)
        claimContainer.addView(claimRow)
        root.addView(claimContainer)

        sheet.setContentView(root)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.show()

        CoroutineScope(Dispatchers.Main).launch {
            val status = ReyzoV4CloudManager.fetchMyReferralStats(context)
            if (!sheet.isShowing || status == null) return@launch
            if (status.inviteCode.isNotBlank()) {
                activeInviteCode = status.inviteCode
                tvCodeValue.text = "@$activeInviteCode"
            }
            if (status.shareUrl.isNotBlank()) {
                activeInviteUrl = status.shareUrl
            }
            val goal = status.vipGoal.coerceAtLeast(1)
            val rewardDays = status.rewardDays.coerceAtLeast(0)
            val count = status.referralCount.coerceAtLeast(0)
            val pct = if (count == 0) 0.04f else (count.toFloat() / goal.toFloat()).coerceIn(0.06f, 1f)
            tvCountBadge.text = "$count / $goal"

            tvReferralDesc.text = if (rewardDays == 0) {
                tr(
                    "تُحتسب النقطة فقط عند تسجيل صديقك حساباً جديداً داخل التطبيق باستخدام كودك. عند $goal حسابات مسجّلة تحصل على شارة التوثيق الزرقاء الدائمة.",
                    "Un point est validé uniquement lorsqu'un ami crée un compte dans l'app avec votre code. À $goal inscriptions, recevez le badge vérifié bleu permanent.",
                    "Points count only when a friend creates a real account in the app with your code. Reach $goal signups to unlock a permanent Blue Verified Badge."
                )
            } else {
                tr(
                    "تُحتسب النقطة فقط عند تسجيل صديقك حساباً جديداً داخل التطبيق باستخدام كودك. عند $goal حسابات مسجّلة تحصل على شارة التوثيق الزرقاء المؤقتة لمدة $rewardDays يوماً.",
                    "Un point est validé uniquement lorsqu'un ami crée un compte dans l'app avec votre code. À $goal inscriptions, recevez le badge vérifié bleu temporaire ($rewardDays jours).",
                    "Points count only when a friend creates a real account in the app with your code. Reach $goal signups to unlock a temporary $rewardDays-day Blue Verified Badge."
                )
            }
            tvStep3RewardPill?.text = if (rewardDays == 0) {
                tr("3. أزرق دائم", "3. Bleu ∞", "3. Blue ∞")
            } else {
                tr("3. أزرق $rewardDays يوم", "3. Bleu ${rewardDays}j", "3. Blue ${rewardDays}d")
            }

            tvCountLabel.text = if (count >= goal) {
                tr(
                    "مبروك! أكملت $count حسابات مسجّلة ✓",
                    "Bravo ! $count comptes inscrits validés ✓",
                    "Unlocked! $count verified signups ✓"
                )
            } else {
                val rem = (goal - count).coerceAtLeast(1)
                if (rewardDays == 0) {
                    tr(
                        "متبقي $rem تسجيلات للتوثيق الأزرق الدائم",
                        "Plus que $rem inscriptions pour le Badge Bleu permanent",
                        "$rem more signups for permanent Blue Verified"
                    )
                } else {
                    tr(
                        "متبقي $rem تسجيلات للتوثيق الأزرق ($rewardDays يوم)",
                        "Plus que $rem inscriptions pour le Badge Bleu (${rewardDays}j)",
                        "$rem more signups for Blue Verified (${rewardDays}d)"
                    )
                }
            }

            if (status.isTemporaryBadge && status.daysRemaining > 0) {
                tvExpiryNote.visibility = View.VISIBLE
                tvExpiryNote.text = tr(
                    "✓ شارة التوثيق الزرقاء المؤقتة مفعّلة • متبقي ${status.daysRemaining} يوماً",
                    "✓ Badge Vérifié Bleu temporaire actif • ${status.daysRemaining} jours restants",
                    "✓ Temporary Blue Verified Badge active • ${status.daysRemaining} days left"
                )
            }

            if (status.canClaimCode) {
                claimContainer.visibility = View.VISIBLE
            }

            barTrack.post {
                val trackW = barTrack.width.takeIf { it > 0 } ?: dp(260)
                val fillW = (trackW.toFloat() * pct).toInt().coerceAtLeast(dp(10))
                barFill.layoutParams = FrameLayout.LayoutParams(fillW, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }
    }

    /**
     * Generates a crisp 1080x1920 (9:16) OLED "Reyzo Wrapped" Story Card PNG
     * and launches Android's Share Sheet via FileProvider.
     */
    fun generateAndShareWrappedStoryCard(context: Context) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }

        Toast.makeText(
            context,
            tr("✨ جاري تصميم بطاقتك السينمائية (9:16)...", "✨ Création de votre carte Story (9:16)...", "✨ Rendering your 9:16 Story Card..."),
            Toast.LENGTH_SHORT
        ).show()

        CoroutineScope(Dispatchers.Main).launch {
            val file = withContext(Dispatchers.IO) {
                runCatching { renderWrappedCardPng(context) }.getOrNull()
            }
            if (file == null || !file.exists()) {
                Toast.makeText(
                    context,
                    tr("تعذّر إنشاء البطاقة حالياً", "Impossible de générer la carte", "Could not generate Story Card"),
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }

            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val handle = FriendsManager.getCurrentUserKey(context).trim().lowercase(Locale.US)
                val shareLink = if (handle.isNotEmpty()) "https://reyzo-tv.pages.dev/?ref=$handle" else "https://reyzo-tv.pages.dev/"
                val caption = tr(
                    "🎬 بطاقتي السينمائية على REYZO TV!\nحمّل التطبيق مجاناً: $shareLink",
                    "🎬 Ma carte Reyzo Wrapped sur REYZO TV !\nTélécharge l'app : $shareLink",
                    "🎬 My REYZO TV Cinephile Wrapped!\nDownload free: $shareLink"
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, caption)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(
                    Intent.createChooser(
                        intent,
                        tr("مشاركة بطاقة Reyzo Wrapped", "Partager Reyzo Wrapped", "Share Reyzo Wrapped")
                    )
                )
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    tr("تعذّر فتح قائمة المشاركة", "Erreur lors du partage", "Could not open share sheet"),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun renderWrappedCardPng(context: Context): File {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }

        val prefs = context.getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        val displayName = prefs.getString("current_display_name", null)?.takeIf { it.isNotBlank() }
            ?: prefs.getString("current_user", null)?.takeIf { it.isNotBlank() }
            ?: "Reyzo Cinephile"
        val handle = FriendsManager.getCurrentUserKey(context).trim().lowercase(Locale.US)
        val isVerified = !prefs.getBoolean("is_guest", false) && VerifiedBadgeHelper.isCurrentUserVerified(context)
        val verifiedBadge = if (isVerified) VerifiedBadgeHelper.getCurrentUserBadge(context) else ""
        val stats = SessionManager.computeCinephileStats(context)
        val topPicks = SessionManager.getFavoriteVodList(context).take(3)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull() ?: Typeface.DEFAULT

        // 1. Deep OLED Gradient Background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#0B0D14"), Color.parseColor("#130912"), Color.parseColor("#06070B")),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // 2. Ambient Cinematic Crimson & Gold Glows
        val glowTop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.5f, 340f, 560f, Color.parseColor("#55E50914"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(w * 0.5f, 340f, 560f, glowTop)

        val glowBottom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.8f, h * 0.82f, 520f, Color.parseColor("#35F59E0B"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(w * 0.8f, h * 0.82f, 520f, glowBottom)

        // Subtle outer border frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#24FFFFFF")
        }
        canvas.drawRoundRect(RectF(42f, 42f, w - 42f, h - 42f), 54f, 54f, framePaint)

        // 3. Top Header: REYZO TV + WRAPPED pill
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E50914")
            textSize = 54f
            typeface = fontBold
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("REYZO TV", w / 2f, 175f, brandPaint)

        val subPillRect = RectF(w / 2f - 210f, 204f, w / 2f + 210f, 266f)
        val subPillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#26F59E0B") }
        val subPillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#88F59E0B")
        }
        canvas.drawRoundRect(subPillRect, 999f, 999f, subPillFill)
        canvas.drawRoundRect(subPillRect, 999f, 999f, subPillStroke)
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDE68A")
            textSize = 27f
            typeface = fontBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("✦ CINEPHILE WRAPPED ✦", w / 2f, 245f, pillTextPaint)

        // 4. Centered Circular Avatar + Aura Ring
        val avatarCx = w / 2f
        val avatarCy = 465f
        val avatarRadius = 132f
        val ringColor = when {
            isVerified && verifiedBadge == "staff" -> Color.parseColor("#E50914")
            isVerified && verifiedBadge == "gold" -> Color.parseColor("#F59E0B")
            isVerified -> Color.parseColor("#1D9BF0")
            else -> Color.parseColor("#E50914")
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            color = ringColor
        }
        canvas.drawCircle(avatarCx, avatarCy, avatarRadius + 14f, ringPaint)

        val localAvatarBmp = runCatching {
            val avatarFile = AvatarStorageHelper.getLocalAvatarFile(context, handle)
            if (avatarFile.exists() && avatarFile.length() > 128L) {
                android.graphics.BitmapFactory.decodeFile(avatarFile.absolutePath)
            } else null
        }.getOrNull()

        if (localAvatarBmp != null) {
            val scaled = Bitmap.createScaledBitmap(localAvatarBmp, (avatarRadius * 2).toInt(), (avatarRadius * 2).toInt(), true)
            val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            }
            canvas.save()
            canvas.translate(avatarCx - avatarRadius, avatarCy - avatarRadius)
            canvas.drawCircle(avatarRadius, avatarRadius, avatarRadius, shaderPaint)
            canvas.restore()
        } else {
            val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    avatarCx - avatarRadius, avatarCy - avatarRadius,
                    avatarCx + avatarRadius, avatarCy + avatarRadius,
                    Color.parseColor("#E50914"), Color.parseColor("#7C3AED"), Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(avatarCx, avatarCy, avatarRadius, circleFill)
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 112f
                typeface = fontBold
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(displayName.trim().take(1).uppercase(Locale.getDefault()).ifEmpty { "R" }, avatarCx, avatarCy + 38f, initPaint)
        }

        // Verified check emblem on avatar corner if verified
        if (isVerified) {
            val badgeCx = avatarCx + avatarRadius * 0.72f
            val badgeCy = avatarCy + avatarRadius * 0.72f
            canvas.drawCircle(badgeCx, badgeCy, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B0D14") })
            canvas.drawCircle(badgeCx, badgeCy, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ringColor })
            canvas.drawText(
                "✓",
                badgeCx,
                badgeCy + 13f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 36f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // 5. Display Name + @handle + Verified Pill
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = fontBold
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(displayName.take(22), w / 2f, 695f, namePaint)

        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 32f
            typeface = fontReg
            textAlign = Paint.Align.CENTER
        }
        val handleStr = if (handle.isNotBlank()) "@$handle" else "Reyzo TV Member"
        canvas.drawText(handleStr, w / 2f, 746f, handlePaint)

        // 6. 3 Glass Stats Tiles
        val hoursText = if (stats.totalWatchMinutes >= 60) "${stats.totalWatchMinutes / 60}h" else "${stats.totalWatchMinutes}m"
        val watchedCount = stats.moviesWatched + stats.seriesWatched
        val favCount = stats.favoritesCount
        val metricItems = listOf(
            Triple(hoursText, tr("ساعات المشاهدة", "Heures vues", "Watch Time"), "#FDE047"),
            Triple("$watchedCount", tr("أفلام ومسلسلات", "Titres vus", "Watched"), "#FF6B73"),
            Triple("$favCount", tr("المفضلة", "Favoris", "Favorites"), "#7DD3FC")
        )
        val tileY = 825f
        val tileH = 220f
        val tileW = 296f
        val gap = 24f
        val startX = (w - (tileW * 3 + gap * 2)) / 2f
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#16FFFFFF") }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#2EFFFFFF")
        }

        metricItems.forEachIndexed { idx, (value, label, colorHex) ->
            val x = startX + idx * (tileW + gap)
            val rect = RectF(x, tileY, x + tileW, tileY + tileH)
            canvas.drawRoundRect(rect, 34f, 34f, cardFill)
            canvas.drawRoundRect(rect, 34f, 34f, cardStroke)

            canvas.drawText(
                value,
                x + tileW / 2f,
                tileY + 112f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(colorHex)
                    textSize = 62f
                    typeface = fontBold
                    textAlign = Paint.Align.CENTER
                }
            )
            canvas.drawText(
                label,
                x + tileW / 2f,
                tileY + 168f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    textSize = 25f
                    typeface = fontReg
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // 7. Earned Badges Section
        var cursorY = 1135f
        canvas.drawText(
            tr("✦ أوسمة السينما المكتسبة", "✦ Badges Cinéphile débloqués", "✦ Unlocked Cinema Badges"),
            w / 2f,
            cursorY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 30f
                typeface = fontBold
                textAlign = Paint.Align.CENTER
            }
        )
        cursorY += 36f
        val badgesToDraw = stats.badges.take(3).ifEmpty { listOf("🎬 Reyzo Cinephile") }
        badgesToDraw.forEach { badgeLabel ->
            val bRect = RectF(160f, cursorY, w - 160f, cursorY + 74f)
            canvas.drawRoundRect(bRect, 999f, 999f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#24E50914") })
            canvas.drawRoundRect(bRect, 999f, 999f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.parseColor("#66FF4D57")
            })
            canvas.drawText(
                badgeLabel.take(32),
                w / 2f,
                cursorY + 48f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 30f
                    typeface = fontBold
                    textAlign = Paint.Align.CENTER
                }
            )
            cursorY += 92f
        }

        // 8. Top 3 Favorite Picks (if set)
        if (topPicks.isNotEmpty()) {
            cursorY += 26f
            canvas.drawText(
                tr("⭐ أفلامي المفضلة", "⭐ Mon Top 3 Films", "⭐ My Top 3 Picks"),
                w / 2f,
                cursorY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#FDE68A")
                    textSize = 29f
                    typeface = fontBold
                    textAlign = Paint.Align.CENTER
                }
            )
            cursorY += 46f
            val summary = topPicks.take(3).joinToString("  •  ") { it.title.take(16) }
            canvas.drawText(
                summary,
                w / 2f,
                cursorY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E2E8F0")
                    textSize = 26f
                    typeface = fontReg
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // 9. Bottom Download CTA Banner
        val footerRect = RectF(96f, h - 255f, w - 96f, h - 102f)
        canvas.drawRoundRect(footerRect, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                footerRect.left, footerRect.top, footerRect.right, footerRect.bottom,
                Color.parseColor("#CC1F1218"), Color.parseColor("#CC141B2D"), Shader.TileMode.CLAMP
            )
        })
        canvas.drawRoundRect(footerRect, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.parseColor("#66E50914")
        })
        canvas.drawText(
            tr("شاهد معي مجاناً على REYZO TV", "Regarde gratuitement sur REYZO TV", "Watch free with me on REYZO TV"),
            w / 2f,
            h - 190f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 31f
                typeface = fontBold
                textAlign = Paint.Align.CENTER
            }
        )
        canvas.drawText(
            "reyzo-tv.pages.dev",
            w / 2f,
            h - 138f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7DD3FC")
                textSize = 33f
                typeface = fontBold
                textAlign = Paint.Align.CENTER
            }
        )

        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val outFile = File(dir, "reyzo_wrapped.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bmp.recycle()
        return outFile
    }
}
