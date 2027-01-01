package com.primeott.app.presentation.common

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.WindowCompat
import com.primeott.app.BuildConfig
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager

/**
 * Unified obsidian-luxury modal & full-screen gate builder for REYZO TV v4.0.1+:
 * - True Full-Screen Edge-to-Edge Maintenance Page (never a cramped popup)
 * - Redesigned Server Update, Announcement, Notification & Ban Modals with refined
 *   specular borders, unified Roboto typography, clean vectors, and smooth entrance motion.
 */
object ReyzoPremiumPopups {

    fun animatePopupEntrance(card: View) {
        card.alpha = 0f
        card.scaleX = 0.92f
        card.scaleY = 0.92f
        card.translationY = 18f * card.resources.displayMetrics.density
        card.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration(260L)
            .setInterpolator(OvershootInterpolator(0.85f))
            .start()
    }

    fun makeObsidianCardBg(density: Float, cornerDp: Float = 26f, strokeHex: String = "#26FFFFFF"): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#16171E"),
                Color.parseColor("#0F1016"),
                Color.parseColor("#090A0E")
            )
        ).apply {
            cornerRadius = cornerDp * density
            setStroke((1.1f * density).toInt().coerceAtLeast(1), Color.parseColor(strokeHex))
        }
    }

    fun makeSubtleSurfaceBg(density: Float, cornerDp: Float = 16f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerDp * density
            setColor(Color.parseColor("#14FFFFFF"))
            setStroke((1f * density).toInt().coerceAtLeast(1), Color.parseColor("#1FFFFFFF"))
        }
    }

    fun makeAccentBar(density: Float, accentColor: Int): GradientDrawable {
        val mid = Color.argb(235, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        val edge = Color.argb(0, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        return GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(edge, mid, mid, edge)
        ).apply {
            cornerRadius = 4f * density
        }
    }

    fun makeSecondaryBtnBg(density: Float, cornerDp: Float = 14f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerDp * density
            setColor(Color.parseColor("#1AFFFFFF"))
            setStroke((1f * density).toInt().coerceAtLeast(1), Color.parseColor("#2AFFFFFF"))
        }
    }

    fun makePrimaryBtnBg(density: Float, accentColor: Int = Color.parseColor("#E50914"), cornerDp: Float = 14f): GradientDrawable {
        val r = Color.red(accentColor)
        val g = Color.green(accentColor)
        val b = Color.blue(accentColor)
        val darker = Color.rgb((r * 0.78f).toInt(), (g * 0.78f).toInt(), (b * 0.78f).toInt())
        return GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(accentColor, darker)
        ).apply {
            cornerRadius = cornerDp * density
            setStroke((1f * density).toInt().coerceAtLeast(1), Color.parseColor("#44FFFFFF"))
        }
    }

    /**
     * Full-screen Edge-to-Edge Maintenance Page (NOT a small popup).
     */
    fun createFullScreenMaintenanceDialog(
        activity: Activity,
        message: String,
        onRetry: () -> Unit,
        onCloseApp: () -> Unit
    ): Dialog {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(activity)
        val fontReg = AppFontManager.getRegular(activity)
        val lang = SessionManager.getLanguage(activity)
        val amber = Color.parseColor("#F59E0B")

        val dialog = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        val root = FrameLayout(activity).apply {
            layoutDirection = LocaleHelper.layoutDirection(activity)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#140D06"),
                    Color.parseColor("#0B0B10"),
                    Color.parseColor("#050608")
                )
            )
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Top ambient golden/crimson spotlight aura
        val ambientGlow = View(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dp(220).toFloat()
                colors = intArrayOf(
                    Color.parseColor("#38F59E0B"),
                    Color.parseColor("#14E50914"),
                    Color.TRANSPARENT
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(420), dp(420), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = -dp(130)
            }
        }
        root.addView(ambientGlow)

        val scroll = ScrollView(activity).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(26), dp(54), dp(26), dp(36))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Centered max-width column for TV / Tablets
        val innerCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val maxW = minOf(activity.resources.displayMetrics.widthPixels - dp(48), dp(460))
            layoutParams = LinearLayout.LayoutParams(maxW, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Top Brand Emblem
        val brandRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(28) }
        }
        brandRow.addView(ImageView(activity).apply {
            setImageResource(R.drawable.ic_reyzo_r_wordmark)
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(22))
        })
        brandRow.addView(TextView(activity).apply {
            text = "EYZO TV"
            setTextColor(Color.WHITE)
            textSize = 18f
            letterSpacing = 0.10f
            typeface = fontBold
            setPadding(dp(2), 0, 0, 0)
        })
        innerCol.addView(brandRow)

        // Pulsing Maintenance Beacon
        val iconWrap = FrameLayout(activity).apply {
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(dp(116), dp(116)).apply { bottomMargin = dp(22) }
        }
        val pulseOuter = View(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1AF59E0B"))
                setStroke(dp(1), Color.parseColor("#55F59E0B"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(110), dp(110), Gravity.CENTER)
        }
        val iconCore = FrameLayout(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2EF59E0B"))
                setStroke((1.5f * d).toInt().coerceAtLeast(2), Color.parseColor("#B3F59E0B"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(78), dp(78), Gravity.CENTER)
        }
        iconCore.addView(ImageView(activity).apply {
            setImageResource(R.drawable.ic_wt_settings)
            setColorFilter(Color.parseColor("#FBBF24"))
            layoutParams = FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER)
        })
        iconWrap.addView(pulseOuter)
        iconWrap.addView(iconCore)
        innerCol.addView(iconWrap)

        val pulseAnim = ObjectAnimator.ofPropertyValuesHolder(
            pulseOuter,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 0.90f, 1.14f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.90f, 1.14f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.40f, 0.95f)
        ).apply {
            duration = 1750L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = DecelerateInterpolator()
            start()
        }

        // Status Pill
        val statusPill = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 999f * d
                setColor(Color.parseColor("#24F59E0B"))
                setStroke(dp(1), Color.parseColor("#77F59E0B"))
            }
            setPadding(dp(14), dp(6), dp(14), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        }
        statusPill.addView(View(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FBBF24"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(8) }
        })
        statusPill.addView(TextView(activity).apply {
            text = when (lang) {
                "ar" -> "صيانة مجدولة للخوادم"
                "fr" -> "MAINTENANCE SYSTÈME"
                else -> "SYSTEM MAINTENANCE"
            }
            setTextColor(Color.parseColor("#FCD34D"))
            textSize = 11.5f
            letterSpacing = 0.06f
            typeface = fontBold
        })
        innerCol.addView(statusPill)

        // Headline
        innerCol.addView(TextView(activity).apply {
            text = activity.getString(R.string.gate_maintenance_title)
            setTextColor(Color.WHITE)
            textSize = 25f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        })

        // Message Card
        val msgBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = makeSubtleSurfaceBg(d, 18f)
            setPadding(dp(20), dp(18), dp(20), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(26) }
        }
        msgBox.addView(TextView(activity).apply {
            text = message
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 14.5f
            typeface = fontReg
            setLineSpacing(dp(4).toFloat(), 1f)
            gravity = Gravity.CENTER
        })
        innerCol.addView(msgBox)

        // Primary Retry Button
        val btnRetry = TextView(activity).apply {
            text = activity.getString(R.string.gate_retry)
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = makePrimaryBtnBg(d, Color.parseColor("#E50914"), 15f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply {
                bottomMargin = dp(11)
            }
            DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 15f, true)
            setOnClickListener { onRetry() }
        }
        innerCol.addView(btnRetry)

        // Telegram / Support Button
        val tgUrl = SessionManager.TELEGRAM_CHANNEL_URL.ifBlank { "https://t.me/reyzo_official" }
        val btnSupport = TextView(activity).apply {
            text = when (lang) {
                "ar" -> "متابعة التحديثات على تيليغرام"
                "fr" -> "Suivre l'état sur Telegram"
                else -> "Check Status on Telegram"
            }
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = makeSecondaryBtnBg(d, 14f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply {
                bottomMargin = dp(10)
            }
            DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 14f, true)
            setOnClickListener {
                runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tgUrl))) }
            }
        }
        innerCol.addView(btnSupport)

        // Subtle Close App Link
        val btnClose = TextView(activity).apply {
            text = activity.getString(R.string.gate_close_app)
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            typeface = fontBold
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            DeviceDisplayUtils.attachTvFocusEffect(this, 1.04f, 10f, true)
            setOnClickListener {
                runCatching { dialog.dismiss() }
                onCloseApp()
            }
        }
        innerCol.addView(btnClose)

        // Footer version tag
        innerCol.addView(TextView(activity).apply {
            text = "v${BuildConfig.VERSION_NAME}"
            setTextColor(Color.parseColor("#55FFFFFF"))
            textSize = 11f
            typeface = AppFontManager.getNumbers(activity)
            setPadding(0, dp(18), 0, 0)
        })

        container.addView(innerCol)
        scroll.addView(container)
        root.addView(scroll)

        dialog.setContentView(root)
        dialog.window?.apply {
            WindowCompat.setDecorFitsSystemWindows(this, false)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(Color.parseColor("#050608")))
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.parseColor("#050608")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                attributes = attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        dialog.setOnDismissListener { runCatching { pulseAnim.cancel() } }
        animatePopupEntrance(innerCol)
        return dialog
    }

    /**
     * Redesigned Obsidian Luxury Modal for Update Prompt, Ban Gate, Silent-Update Prompt, etc.
     */
    fun createPremiumModalDialog(
        activity: Activity,
        iconRes: Int,
        accentColor: Int,
        badgeLabel: String,
        title: String,
        subtitleMessage: String,
        changelogText: String = "",
        primaryLabel: String,
        secondaryLabel: String? = null,
        cancelable: Boolean = false,
        onPrimary: (Dialog) -> Unit,
        onSecondary: ((Dialog) -> Unit)? = null
    ): Dialog {
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val isGlass = LiquidGlassKit.isGlassMode(activity)
        val fontBold = AppFontManager.getBold(activity)
        val fontReg = AppFontManager.getRegular(activity)
        val lang = SessionManager.getLanguage(activity)

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(cancelable)
        dialog.setCanceledOnTouchOutside(cancelable)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(if (isGlass) 0.56f else 0.76f)
        }
        if (isGlass) {
            LiquidGlassKit.applyGlassWindowBlur(dialog.window, activity)
        }

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(activity)
            background = if (isGlass) {
                LiquidGlassKit.GlassSurfaceDrawable(d, 28f, LiquidGlassKit.Surface.HYBRID, strokeWidthDp = 1.25f)
            } else {
                makeObsidianCardBg(d, 26f, "#28FFFFFF")
            }
            setPadding(dp(22), dp(0), dp(22), dp(22))
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // Top luminous accent bar
        card.addView(View(activity).apply {
            background = makeAccentBar(d, accentColor)
            layoutParams = LinearLayout.LayoutParams(dp(110), dp(3)).apply {
                bottomMargin = dp(20)
            }
        })

        // Sculpted Circular Badge
        val iconWrap = FrameLayout(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(66), dp(66)).apply { bottomMargin = dp(12) }
        }
        val iconRing = FrameLayout(activity).apply {
            background = if (isGlass) {
                LiquidGlassKit.GlassSurfaceDrawable(d, 99f, LiquidGlassKit.Surface.TINTED, tintColor = accentColor, strokeWidthDp = 1.25f, pillShape = true)
            } else {
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(38, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                    setStroke((1.3f * d).toInt().coerceAtLeast(1), Color.argb(140, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                }
            }
            layoutParams = FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
        }
        iconRing.addView(ImageView(activity).apply {
            setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
        })
        iconWrap.addView(iconRing)
        card.addView(iconWrap)

        // Category / Version Pill
        if (badgeLabel.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = badgeLabel
                setTextColor(if (isGlass) Color.WHITE else accentColor)
                textSize = 11f
                letterSpacing = 0.06f
                typeface = fontBold
                background = if (isGlass) {
                    LiquidGlassKit.GlassSurfaceDrawable(d, 99f, LiquidGlassKit.Surface.LIQUID, strokeWidthDp = 1f, pillShape = true)
                } else {
                    GradientDrawable().apply {
                        cornerRadius = 999f * d
                        setColor(Color.argb(32, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                        setStroke(dp(1), Color.argb(95, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                    }
                }
                setPadding(dp(13), dp(5), dp(13), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            })
        }

        // Title
        card.addView(TextView(activity).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 20f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        })

        // Body message
        if (subtitleMessage.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = subtitleMessage
                setTextColor(Color.parseColor("#D6DCE6"))
                textSize = 13.8f
                typeface = fontReg
                setLineSpacing(dp(3).toFloat(), 1f)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = if (changelogText.isNotBlank()) dp(14) else dp(22) }
            })
        }

        // Structured Changelog Card (if provided)
        if (changelogText.isNotBlank()) {
            val changelogBox = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = if (isGlass) {
                    LiquidGlassKit.GlassSurfaceDrawable(d, 18f, LiquidGlassKit.Surface.FROSTED, strokeWidthDp = 1f)
                } else {
                    makeSubtleSurfaceBg(d, 16f)
                }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(20) }
            }
            changelogBox.addView(TextView(activity).apply {
                text = when (lang) {
                    "ar" -> "الجديد في هذا الإصدار"
                    "fr" -> "Nouveautés de cette version"
                    else -> "What's New"
                }
                setTextColor(Color.WHITE)
                textSize = 12f
                typeface = fontBold
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            })
            val changelogScroll = ScrollView(activity).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val tvLog = TextView(activity).apply {
                text = changelogText
                setTextColor(Color.parseColor("#D6DCE6"))
                textSize = 12.5f
                typeface = fontReg
                setLineSpacing(dp(3).toFloat(), 1f)
                maxLines = 8
            }
            changelogScroll.addView(tvLog)
            changelogBox.addView(changelogScroll)
            card.addView(changelogBox)
        }

        // Primary CTA Button
        card.addView(TextView(activity).apply {
            text = primaryLabel
            setTextColor(Color.WHITE)
            textSize = 14.8f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = if (isGlass) {
                LiquidGlassKit.GlassSurfaceDrawable(d, 99f, LiquidGlassKit.Surface.TINTED, tintColor = Color.parseColor("#E50914"), strokeWidthDp = 1.2f, pillShape = true)
            } else {
                makePrimaryBtnBg(d, Color.parseColor("#E50914"), 14f)
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
            DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 14f, true)
            AnimUtils.attachPressBounce(this)
            setOnClickListener { onPrimary(dialog) }
        })

        // Secondary Button
        if (!secondaryLabel.isNullOrBlank() && onSecondary != null) {
            card.addView(TextView(activity).apply {
                text = secondaryLabel
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 13.5f
                typeface = fontBold
                gravity = Gravity.CENTER
                background = if (isGlass) {
                    LiquidGlassKit.GlassSurfaceDrawable(d, 99f, LiquidGlassKit.Surface.LIQUID, strokeWidthDp = 1.1f, pillShape = true)
                } else {
                    makeSecondaryBtnBg(d, 14f)
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply {
                    topMargin = dp(10)
                }
                DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 14f, true)
                AnimUtils.attachPressBounce(this)
                setOnClickListener { onSecondary(dialog) }
            })
        }

        dialog.setContentView(card)
        val dialogWidth = minOf((activity.resources.displayMetrics.widthPixels * 0.90).toInt(), dp(440))
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        animatePopupEntrance(card)
        return dialog
    }

    /**
     * Premium Obsidian Exit Confirmation Popup (v4.0.5 — Item 1).
     * Shown when pressing Back on the root screen instead of closing abruptly.
     */
    fun showExitConfirmDialog(activity: Activity, onExitConfirmed: () -> Unit): Dialog {
        val lang = SessionManager.getLanguage(activity)
        val title = when (lang) {
            "fr" -> "Quitter REYZO TV ?"
            "en" -> "Exit REYZO TV?"
            else -> "هل تريد الخروج من التطبيق؟"
        }
        val subtitle = when (lang) {
            "fr" -> "Voulez-vous vraiment fermer l'application maintenant ?"
            "en" -> "Are you sure you want to leave REYZO TV?"
            else -> "هل أنت متأكد أنك تريد إغلاق REYZO TV الآن؟"
        }
        val exitLabel = when (lang) {
            "fr" -> "Quitter"
            "en" -> "Exit"
            else -> "خروج"
        }
        val cancelLabel = when (lang) {
            "fr" -> "Annuler"
            "en" -> "Cancel"
            else -> "إلغاء"
        }
        val dialog = createPremiumModalDialog(
            activity = activity,
            iconRes = R.drawable.ic_auth_shield,
            accentColor = Color.parseColor("#E50914"),
            badgeLabel = "REYZO TV",
            title = title,
            subtitleMessage = subtitle,
            changelogText = "",
            primaryLabel = exitLabel,
            secondaryLabel = cancelLabel,
            cancelable = true,
            onPrimary = { dlg ->
                runCatching { dlg.dismiss() }
                onExitConfirmed()
            },
            onSecondary = { dlg ->
                runCatching { dlg.dismiss() }
            }
        )
        dialog.show()
        return dialog
    }
}
