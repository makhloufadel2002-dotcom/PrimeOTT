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
 * 100% literal CineMaxDesignSystem modal & full-screen gate builder:
 * - Zero LiquidGlassKit remnants
 * - NoticeDialog / Update / Ban / Maintenance modals use exact 28dp #141416 surface + 1dp 0x1FFFFFFF border,
 *   double-ring icon, 18dp #1C1C1F info box, 52dp glossy CTA pill (#FFF -> #FCE7F3 -> #E0ECFF), IBM Plex Arabic.
 * - Exit confirmation delegates directly to CineMaxUiKit.showConfirmDialog.
 */
object ReyzoPremiumPopups {

    fun animatePopupEntrance(card: View) {
        card.alpha = 0f
        card.scaleX = 0.94f
        card.scaleY = 0.94f
        card.translationY = 14f * card.resources.displayMetrics.density
        card.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationY(0f)
            .setDuration(240L)
            .setInterpolator(OvershootInterpolator(0.75f))
            .start()
    }

    fun makeObsidianCardBg(density: Float, cornerDp: Float = 28f, strokeHex: String = "#1FFFFFFF"): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerDp * density
            setColor(CineMaxColors.DialogSurface)
            setStroke((1f * density).toInt().coerceAtLeast(1), CineMaxColors.DialogBorder)
        }
    }

    fun makeSubtleSurfaceBg(density: Float, cornerDp: Float = 18f): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerDp * density
            setColor(CineMaxColors.ChecklistCardFill)
            setStroke((1f * density).toInt().coerceAtLeast(1), CineMaxColors.HairlineBorder)
        }
    }

    fun makeAccentBar(density: Float, accentColor: Int): GradientDrawable {
        val mid = CineMaxColors.alpha(accentColor, 0.92f)
        val edge = CineMaxColors.alpha(accentColor, 0f)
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
            setColor(CineMaxColors.OptionFill)
            setStroke((1f * density).toInt().coerceAtLeast(1), CineMaxColors.OptionBorder)
        }
    }

    fun makePrimaryBtnBg(density: Float, accentColor: Int = CineMaxColors.accentPrimary, cornerDp: Float = 14f): GradientDrawable {
        val darker = CineMaxColors.darken(accentColor, 0.16f)
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(accentColor, darker)
        ).apply {
            cornerRadius = cornerDp * density
            setStroke((1f * density).toInt().coerceAtLeast(1), 0x24FFFFFF)
        }
    }

    /**
     * Full-screen Edge-to-Edge Maintenance Page styled with CineMaxDesignSystem.
     */
    fun createFullScreenMaintenanceDialog(
        activity: Activity,
        message: String,
        onRetry: () -> Unit,
        onCloseApp: () -> Unit
    ): Dialog {
        CineMaxColors.ensureLoaded(activity)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(activity)
        val fontReg = AppFontManager.getRegular(activity)
        val lang = SessionManager.getLanguage(activity)
        val amber = CineMaxColors.NoticeMaintenanceColor

        val dialog = Dialog(activity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        val root = FrameLayout(activity).apply {
            layoutDirection = LocaleHelper.layoutDirection(activity)
            background = CineMaxGlass.screenBackgroundDrawable(activity)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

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
            setPadding(dp(24), dp(52), dp(24), dp(36))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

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
            ).apply { bottomMargin = dp(26) }
        }
        brandRow.addView(ImageView(activity).apply {
            setImageResource(R.drawable.ic_reyzo_r_wordmark)
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(22))
        })
        brandRow.addView(TextView(activity).apply {
            text = "EYZO TV"
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 18f
            letterSpacing = 0.10f
            typeface = fontBold
            setPadding(dp(2), 0, 0, 0)
        })
        innerCol.addView(brandRow)

        // CineMax Double-Ring Maintenance Beacon
        val iconWrap = FrameLayout(activity).apply {
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(dp(104), dp(104)).apply { bottomMargin = dp(20) }
        }
        val pulseOuter = View(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.alpha(amber, 0.12f))
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.alpha(amber, 0.34f))
            }
            layoutParams = FrameLayout.LayoutParams(dp(100), dp(100), Gravity.CENTER)
        }
        val iconCore = FrameLayout(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.alpha(amber, 0.22f))
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.alpha(amber, 0.55f))
            }
            layoutParams = FrameLayout.LayoutParams(dp(70), dp(70), Gravity.CENTER)
        }
        iconCore.addView(ImageView(activity).apply {
            setImageResource(R.drawable.ic_wt_settings)
            setColorFilter(amber)
            layoutParams = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER)
        })
        iconWrap.addView(pulseOuter)
        iconWrap.addView(iconCore)
        innerCol.addView(iconWrap)

        val pulseAnim = ObjectAnimator.ofPropertyValuesHolder(
            pulseOuter,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 0.92f, 1.12f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.92f, 1.12f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.45f, 0.95f)
        ).apply {
            duration = 1750L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = DecelerateInterpolator()
            start()
        }

        // Status Pill
        innerCol.addView(TextView(activity).apply {
            text = when (lang) {
                "ar" -> "صيانة مجدولة للخوادم"
                "fr" -> "MAINTENANCE SYSTÈME"
                else -> "SYSTEM MAINTENANCE"
            }
            setTextColor(amber)
            textSize = 11.5f
            typeface = fontBold
            background = GradientDrawable().apply {
                cornerRadius = 999f * d
                setColor(CineMaxColors.alpha(amber, 0.14f))
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.alpha(amber, 0.28f))
            }
            setPadding(dp(14), dp(6), dp(14), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        })

        // Headline
        innerCol.addView(TextView(activity).apply {
            text = activity.getString(R.string.gate_maintenance_title)
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 23f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        })

        // CineMax 20dp Surface Message Card
        val msgBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = CineMaxGlass.surfaceCardDrawable(activity, 20f)
            setPadding(dp(20), dp(18), dp(20), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(24) }
        }
        msgBox.addView(TextView(activity).apply {
            text = message
            setTextColor(CineMaxColors.TextSecondary)
            textSize = 14f
            typeface = fontReg
            setLineSpacing(dp(4).toFloat(), 1f)
            gravity = Gravity.CENTER
        })
        innerCol.addView(msgBox)

        // CineMax 52dp Glossy CTA Retry Button
        val btnRetry = CineMaxUiKit.makeButton(
            context = activity,
            label = activity.getString(R.string.gate_retry),
            glossy = true,
            heightDp = 52
        ) { onRetry() }.apply {
            (layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(10)
            DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 26f, true)
        }
        innerCol.addView(btnRetry)

        // Telegram / Support Button
        val tgUrl = SessionManager.TELEGRAM_CHANNEL_URL.ifBlank { "https://t.me/reyzo_official" }
        val btnSupport = CineMaxUiKit.makeButton(
            context = activity,
            label = when (lang) {
                "ar" -> "متابعة التحديثات على تيليغرام"
                "fr" -> "Suivre l'état sur Telegram"
                else -> "Check Status on Telegram"
            },
            primary = false,
            heightDp = 48
        ) {
            runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tgUrl))) }
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(10)
            DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 14f, true)
        }
        innerCol.addView(btnSupport)

        // Close App Link
        val btnClose = TextView(activity).apply {
            text = activity.getString(R.string.gate_close_app)
            setTextColor(CineMaxColors.TextMuted)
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

        innerCol.addView(TextView(activity).apply {
            text = "v${BuildConfig.VERSION_NAME}"
            setTextColor(CineMaxColors.TextDim)
            textSize = 11f
            typeface = AppFontManager.getNumbers(activity)
            setPadding(0, dp(16), 0, 0)
        })

        container.addView(innerCol)
        scroll.addView(container)
        root.addView(scroll)

        dialog.setContentView(root)
        dialog.window?.apply {
            WindowCompat.setDecorFitsSystemWindows(this, false)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(CineMaxColors.background))
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = CineMaxColors.background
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
     * Literal CineMax NoticeDialog (28dp #141416 surface, 1dp 0x1FFFFFFF border, double-ring 76/58dp icon,
     * colored badge pill, 18dp #1C1C1F changelog card, 52dp glossy CTA pill).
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
        CineMaxColors.ensureLoaded(activity)
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(activity)
        val fontReg = AppFontManager.getRegular(activity)
        val lang = SessionManager.getLanguage(activity)

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(cancelable)
        dialog.setCanceledOnTouchOutside(cancelable)

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(activity)
            background = CineMaxGlass.dialogSurfaceDrawable(activity, 28f)
            setPadding(dp(22), dp(22), dp(22), dp(22))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        CineMaxUiKit.clipRounded(card, 28f)

        // CineMax Double-Ring Icon (76dp outer @ 12%, 58dp inner @ 22%)
        val iconOuter = FrameLayout(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.alpha(accentColor, 0.12f))
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.alpha(accentColor, 0.24f))
            }
            layoutParams = LinearLayout.LayoutParams(dp(76), dp(76)).apply { bottomMargin = dp(14) }
        }
        val iconInner = FrameLayout(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.alpha(accentColor, 0.22f))
                setStroke(dp(1).coerceAtLeast(1), CineMaxColors.alpha(accentColor, 0.45f))
            }
            layoutParams = FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER)
        }
        iconInner.addView(ImageView(activity).apply {
            setImageResource(iconRes)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
        })
        iconOuter.addView(iconInner)
        card.addView(iconOuter)

        // Category / Version Pill
        if (badgeLabel.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = badgeLabel
                setTextColor(accentColor)
                textSize = 11.5f
                typeface = fontBold
                background = GradientDrawable().apply {
                    cornerRadius = 999f * d
                    setColor(CineMaxColors.alpha(accentColor, 0.14f))
                    setStroke(dp(1).coerceAtLeast(1), CineMaxColors.alpha(accentColor, 0.26f))
                }
                setPadding(dp(13), dp(5), dp(13), dp(5))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            })
        }

        // Title (20sp Bold TextPrimary)
        card.addView(TextView(activity).apply {
            text = title
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 20f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        })

        // Body message (14sp TextMuted)
        if (subtitleMessage.isNotBlank()) {
            card.addView(TextView(activity).apply {
                text = subtitleMessage
                setTextColor(CineMaxColors.TextMuted)
                textSize = 14f
                typeface = fontReg
                setLineSpacing(dp(3).toFloat(), 1f)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = if (changelogText.isNotBlank()) dp(14) else dp(20) }
            })
        }

        // Structured Changelog Card (18dp #1C1C1F)
        if (changelogText.isNotBlank()) {
            val changelogBox = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                background = makeSubtleSurfaceBg(d, 18f)
                setPadding(dp(16), dp(14), dp(16), dp(14))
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
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 12.5f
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
            changelogScroll.addView(TextView(activity).apply {
                text = changelogText
                setTextColor(CineMaxColors.TextSecondary)
                textSize = 12.5f
                typeface = fontReg
                setLineSpacing(dp(3).toFloat(), 1f)
                maxLines = 8
            })
            changelogBox.addView(changelogScroll)
            card.addView(changelogBox)
        }

        // Primary 52dp Glossy CTA Button
        card.addView(
            CineMaxUiKit.makeButton(
                context = activity,
                label = primaryLabel,
                glossy = true,
                heightDp = 52
            ) { onPrimary(dialog) }.apply {
                DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 26f, true)
                AnimUtils.attachPressBounce(this)
            }
        )

        // Secondary Button
        if (!secondaryLabel.isNullOrBlank() && onSecondary != null) {
            card.addView(
                CineMaxUiKit.makeButton(
                    context = activity,
                    label = secondaryLabel,
                    primary = false,
                    heightDp = 46
                ) { onSecondary(dialog) }.apply {
                    (layoutParams as LinearLayout.LayoutParams).topMargin = dp(10)
                    DeviceDisplayUtils.attachTvFocusEffect(this, 1.03f, 14f, true)
                    AnimUtils.attachPressBounce(this)
                }
            )
        }

        dialog.setContentView(card)
        CineMaxGlass.applyDialogWindowScrim(dialog.window, activity)
        val dialogWidth = minOf((activity.resources.displayMetrics.widthPixels * 0.90).toInt(), dp(420))
        dialog.window?.setLayout(dialogWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        AppFontManager.applyToDialog(dialog, activity)
        animatePopupEntrance(card)
        return dialog
    }

    /**
     * Literal CineMax Exit Confirmation Dialog (ConfirmDialog 24dp cinemaxGlassBar).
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
        return CineMaxUiKit.showConfirmDialog(
            context = activity,
            title = title,
            message = subtitle,
            confirmText = exitLabel,
            cancelText = cancelLabel,
            isDestructive = true,
            onConfirm = onExitConfirmed
        )
    }
}
