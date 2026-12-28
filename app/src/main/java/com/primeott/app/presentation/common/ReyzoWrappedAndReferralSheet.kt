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
                tr("سجّل دخولك أولاً للحصول على رابط الدعوة الخاص بك", "Connectez-vous pour obtenir votre lien d'invitation", "Sign in first to get your invite link"),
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
                intArrayOf(Color.parseColor("#131722"), Color.parseColor("#080B12"))
            ).apply {
                cornerRadii = floatArrayOf(dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(), dp(26).toFloat(), 0f, 0f, 0f, 0f)
            }
            setPadding(dp(20), dp(12), dp(20), dp(26))
        }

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

        // Gold hero emblem
        root.addView(TextView(context).apply {
            text = "🎁"
            textSize = 34f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24F59E0B"))
                setStroke(dp(1), Color.parseColor("#66F59E0B"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
        })

        root.addView(TextView(context).apply {
            text = tr("ادعُ أصدقاءك واكسب شارة VIP الذهبية", "Invitez vos amis & gagnez le badge VIP Or", "Invite Friends & Earn Gold VIP")
            setTextColor(Color.WHITE)
            textSize = 18.5f
            typeface = fontBold
            gravity = Gravity.CENTER
        })

        root.addView(TextView(context).apply {
            text = tr(
                "شارك رابط تحميل REYZO TV الخاص بك — كل تحميل من رابطك يُحتسب تلقائياً وتقترب أكثر من شارة VIP الذهبية!",
                "Partagez votre lien REYZO TV — chaque téléchargement est compté automatiquement pour débloquer votre badge VIP Or !",
                "Share your personal REYZO TV link — every download counts automatically toward your Gold VIP badge!"
            )
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12.5f
            typeface = fontReg
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(16))
        })

        // Progress card
        val progressCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#14FFFFFF"))
                setStroke(dp(1), Color.parseColor("#33F59E0B"))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        }
        val tvCountLabel = TextView(context).apply {
            text = tr("جاري تحميل رصيد دعواتك...", "Chargement de vos invitations...", "Loading your referral progress...")
            setTextColor(Color.parseColor("#FDE68A"))
            textSize = 13.5f
            typeface = fontBold
        }
        val barTrack = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#24FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)).apply {
                topMargin = dp(10)
            }
        }
        val barFill = View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#E50914"))
            ).apply { cornerRadius = 999f }
            layoutParams = FrameLayout.LayoutParams(dp(16), ViewGroup.LayoutParams.MATCH_PARENT)
        }
        barTrack.addView(barFill)
        progressCard.addView(tvCountLabel)
        progressCard.addView(barTrack)
        root.addView(progressCard)

        // Personal URL box
        val tvLinkBox = TextView(context).apply {
            text = fallbackLink
            setTextColor(Color.parseColor("#7DD3FC"))
            textSize = 12.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#1038BDF8"))
                setStroke(dp(1), Color.parseColor("#4438BDF8"))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        }
        root.addView(tvLinkBox)

        var activeInviteUrl = fallbackLink

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
        }
        val btnCopy = TextView(context).apply {
            text = tr("نسخ الرابط", "Copier le lien", "Copy Link")
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.wt_bg_btn_glass)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(8) }
            setOnClickListener {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("ReyzoInvite", activeInviteUrl))
                Toast.makeText(context, tr("تم نسخ رابط الدعوة ✓", "Lien d'invitation copié ✓", "Invite link copied ✓"), Toast.LENGTH_SHORT).show()
            }
        }
        val btnShare = TextView(context).apply {
            text = tr("مشاركة مع الأصدقاء ✦", "Partager aux amis ✦", "Share with Friends ✦")
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.wt_bg_btn_crimson)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.35f)
            setOnClickListener {
                val shareMsg = tr(
                    "🎬 حمّل تطبيق REYZO TV مجاناً لمشاهدة الأفلام والمسلسلات والقنوات المباشرة مع الأصدقاء!\n$activeInviteUrl",
                    "🎬 Télécharge REYZO TV gratuitement pour regarder films, séries et chaînes TV entre amis !\n$activeInviteUrl",
                    "🎬 Download REYZO TV free for movies, series, Live TV & Watch Together with friends!\n$activeInviteUrl"
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareMsg)
                }
                context.startActivity(Intent.createChooser(sendIntent, tr("مشاركة رابط REYZO TV", "Partager REYZO TV", "Share REYZO TV")))
            }
        }
        AnimUtils.attachPressBounce(btnCopy)
        AnimUtils.attachPressBounce(btnShare)
        btnRow.addView(btnCopy)
        btnRow.addView(btnShare)
        root.addView(btnRow)

        sheet.setContentView(root)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.show()

        CoroutineScope(Dispatchers.Main).launch {
            val status = ReyzoV4CloudManager.fetchMyReferralStats(context)
            if (!sheet.isShowing || status == null) return@launch
            if (status.shareUrl.isNotBlank()) {
                activeInviteUrl = status.shareUrl
                tvLinkBox.text = activeInviteUrl
            }
            val goal = status.vipGoal.coerceAtLeast(1)
            val pct = (status.referralCount.toFloat() / goal.toFloat()).coerceIn(0.06f, 1f)
            tvCountLabel.text = if (status.vipUnlocked || status.referralCount >= goal) {
                tr(
                    "🏆 مبروك! (${status.referralCount}/$goal) — أنت مؤهل لشارة VIP الذهبية!",
                    "🏆 Bravo ! (${status.referralCount}/$goal) — Éligible au badge VIP Or !",
                    "🏆 Congrats! (${status.referralCount}/$goal) — Gold VIP Unlocked!"
                )
            } else {
                tr(
                    "🎯 دعوت ${status.referralCount} من أصل $goal أصدقاء لفتح شارة VIP الذهبية",
                    "🎯 ${status.referralCount} sur $goal amis invités pour le badge VIP Or",
                    "🎯 ${status.referralCount} / $goal friends invited to unlock Gold VIP"
                )
            }
            barTrack.post {
                val trackW = barTrack.width.takeIf { it > 0 } ?: dp(260)
                val fillW = (trackW.toFloat() * pct).toInt().coerceAtLeast(dp(14))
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
