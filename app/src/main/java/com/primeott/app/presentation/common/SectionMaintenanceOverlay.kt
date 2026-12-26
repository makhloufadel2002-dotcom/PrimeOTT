package com.primeott.app.presentation.common

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * SectionMaintenanceOverlay — واجهة صيانة REYZO OLED فاخرة بأيقونات مخصصة وهالة نبضية لكل قسم
 * مع السماح للمستخدم بالتنقل بشكل طبيعي واستخدام باقي أقسام التطبيق.
 */
class SectionMaintenanceOverlay(
    private val context: Context,
    private val sectionKey: String,
    private val bottomClearanceDp: Int = 92,
    private val showBackButton: Boolean = false,
    private val onBackClicked: (() -> Unit)? = null,
    private val onStateChanged: ((inMaintenance: Boolean) -> Unit)? = null
) {
    private data class SectionTheme(
        val iconRes: Int,
        val primaryColor: Int,
        val secondaryColor: Int,
        val topGlowColor: Int
    )

    private val d = context.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()

    private val overlayRoot: FrameLayout
    private val tvMessage: TextView
    private val btnRetry: TextView
    private val retrySpinner: ProgressBar
    private var pulseAnimator: ObjectAnimator? = null
    private var lastLocked: Boolean? = null

    private val liveListener: () -> Unit = {
        refresh()
    }

    private fun resolveTheme(): SectionTheme = when (sectionKey) {
        SessionManager.SECTION_LIVE_TV -> SectionTheme(
            iconRes = R.drawable.ic_maint_live_tv,
            primaryColor = Color.parseColor("#38BDF8"),
            secondaryColor = Color.parseColor("#0EA5E9"),
            topGlowColor = Color.parseColor("#FA071522")
        )
        SessionManager.SECTION_MOVIES -> SectionTheme(
            iconRes = R.drawable.ic_maint_movies,
            primaryColor = Color.parseColor("#FF4D57"),
            secondaryColor = Color.parseColor("#F59E0B"),
            topGlowColor = Color.parseColor("#FA1A090D")
        )
        SessionManager.SECTION_SERIES -> SectionTheme(
            iconRes = R.drawable.ic_maint_series,
            primaryColor = Color.parseColor("#A855F7"),
            secondaryColor = Color.parseColor("#6366F1"),
            topGlowColor = Color.parseColor("#FA140A22")
        )
        SessionManager.SECTION_WATCH_TOGETHER -> SectionTheme(
            iconRes = R.drawable.ic_maint_watch_together,
            primaryColor = Color.parseColor("#10B981"),
            secondaryColor = Color.parseColor("#38BDF8"),
            topGlowColor = Color.parseColor("#FA071A15")
        )
        SessionManager.SECTION_AI_ASSISTANT -> SectionTheme(
            iconRes = R.drawable.ic_maint_ai,
            primaryColor = Color.parseColor("#C084FC"),
            secondaryColor = Color.parseColor("#EC4899"),
            topGlowColor = Color.parseColor("#FA190924")
        )
        else -> SectionTheme(
            iconRes = R.drawable.ic_wt_settings,
            primaryColor = Color.parseColor("#F59E0B"),
            secondaryColor = Color.parseColor("#EF4444"),
            topGlowColor = Color.parseColor("#FA150E08")
        )
    }

    init {
        val theme = resolveTheme()
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull()
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull()
        val amberBadge = Color.parseColor("#F59E0B")

        overlayRoot = FrameLayout(context).apply {
            layoutDirection = LocaleHelper.layoutDirection(context)
            visibility = View.GONE
            isClickable = true
            isFocusable = true
            elevation = dp(18).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    theme.topGlowColor,
                    Color.parseColor("#FC060810"),
                    Color.parseColor("#FF030408")
                )
            )
            setPadding(dp(20), dp(24), dp(20), dp(bottomClearanceDp))
        }

        // Sleek Obsidian-Glass Card Container with Glowing Top Accent Beam
        val cardOuter = FrameLayout(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#131826"),
                    Color.parseColor("#0B0E17"),
                    Color.parseColor("#080A12")
                )
            ).apply {
                cornerRadius = dp(24).toFloat()
                setStroke(
                    dp(1),
                    Color.argb(
                        76,
                        Color.red(theme.primaryColor),
                        Color.green(theme.primaryColor),
                        Color.blue(theme.primaryColor)
                    )
                )
            }
            elevation = dp(16).toFloat()
            clipToOutline = true
            layoutParams = FrameLayout.LayoutParams(
                minOf((context.resources.displayMetrics.widthPixels * 0.90f).toInt(), dp(420)),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        // Thin glowing top gradient beam
        cardOuter.addView(View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, theme.primaryColor, theme.secondaryColor, Color.TRANSPARENT)
            )
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(3),
                Gravity.TOP
            )
        })

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(30), dp(24), dp(24))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Animated Double-Ring Glowing Section Emblem + Corner Wrench Mini-Badge
        val emblemBox = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                bottomMargin = dp(14)
            }
            clipChildren = false
            clipToPadding = false
        }

        val outerPulseRing = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    Color.argb(
                        24,
                        Color.red(theme.primaryColor),
                        Color.green(theme.primaryColor),
                        Color.blue(theme.primaryColor)
                    )
                )
                setStroke(
                    dp(1),
                    Color.argb(
                        85,
                        Color.red(theme.primaryColor),
                        Color.green(theme.primaryColor),
                        Color.blue(theme.primaryColor)
                    )
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(90), dp(90), Gravity.CENTER)
        }
        emblemBox.addView(outerPulseRing)

        val coreCircle = FrameLayout(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.argb(68, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor)),
                    Color.argb(38, Color.red(theme.secondaryColor), Color.green(theme.secondaryColor), Color.blue(theme.secondaryColor))
                )
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(
                    dp(1) + 1,
                    Color.argb(150, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor))
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(68), dp(68), Gravity.CENTER)
        }
        coreCircle.addView(ImageView(context).apply {
            setImageResource(theme.iconRes)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
        })
        emblemBox.addView(coreCircle)

        // Crisp floating amber wrench badge pinned cleanly at corner
        val wrenchBadge = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#181209"))
                setStroke(dp(1) + 1, amberBadge)
            }
            elevation = dp(4).toFloat()
            layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(8)
                bottomMargin = dp(8)
            }
        }
        wrenchBadge.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_maint_wrench)
            setColorFilter(amberBadge)
            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
        })
        emblemBox.addView(wrenchBadge)
        card.addView(emblemBox)

        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            outerPulseRing,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 0.94f, 1.09f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.94f, 1.09f),
            PropertyValuesHolder.ofFloat(View.ALPHA, 0.45f, 0.95f)
        ).apply {
            duration = 1750L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
        }

        // Section Pill with Live Status Dot
        val pillRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(
                    Color.argb(
                        32,
                        Color.red(theme.primaryColor),
                        Color.green(theme.primaryColor),
                        Color.blue(theme.primaryColor)
                    )
                )
                cornerRadius = dp(999).toFloat()
                setStroke(
                    dp(1),
                    Color.argb(
                        98,
                        Color.red(theme.primaryColor),
                        Color.green(theme.primaryColor),
                        Color.blue(theme.primaryColor)
                    )
                )
            }
            setPadding(dp(12), dp(5), dp(12), dp(5))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }
        pillRow.addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(theme.primaryColor)
            }
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
                marginEnd = dp(7)
            }
        })
        pillRow.addView(TextView(context).apply {
            text = resolveSectionLabel(context, sectionKey)
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
        })
        card.addView(pillRow)

        // Title
        card.addView(TextView(context).apply {
            text = context.getString(R.string.section_maint_title)
            setTextColor(Color.WHITE)
            textSize = 19.5f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })

        // Message (admin custom or localized default)
        tvMessage = TextView(context).apply {
            text = resolveMessage()
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 14f
            typeface = fontReg ?: Typeface.DEFAULT
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(4), dp(10), dp(4), dp(22))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        card.addView(tvMessage)

        // Retry button container
        val retryFrame = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            )
        }
        btnRetry = TextView(context).apply {
            text = context.getString(R.string.section_maint_retry)
            setTextColor(Color.WHITE)
            textSize = 14.5f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.wt_bg_btn_crimson)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            DeviceDisplayUtils.attachTvFocusEffect(this, scaleOnFocus = 1.03f, cornerRadiusDp = 12f, makeFocusable = true)
            setOnClickListener { triggerRefresh() }
        }
        retrySpinner = ProgressBar(context).apply {
            visibility = View.GONE
            indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
        }
        retryFrame.addView(btnRetry)
        retryFrame.addView(retrySpinner)
        card.addView(retryFrame)

        if (showBackButton) {
            card.addView(TextView(context).apply {
                text = context.getString(R.string.section_maint_back)
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 13.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.wt_bg_btn_glass)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(44)
                ).apply { topMargin = dp(10) }
                DeviceDisplayUtils.attachTvFocusEffect(this, scaleOnFocus = 1.03f, cornerRadiusDp = 12f, makeFocusable = true)
                setOnClickListener {
                    if (onBackClicked != null) {
                        onBackClicked.invoke()
                    } else {
                        (this@SectionMaintenanceOverlay.context as? Activity)?.finish()
                    }
                }
            })
        }

        cardOuter.addView(card)
        overlayRoot.addView(cardOuter)
    }

    val view: View get() = overlayRoot

    fun attachTo(host: ViewGroup) {
        if (overlayRoot.parent === host) return
        (overlayRoot.parent as? ViewGroup)?.removeView(overlayRoot)
        host.addView(
            overlayRoot,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        SessionManager.addLiveConfigListener(liveListener)
        refresh()
    }

    fun detach() {
        pulseAnimator?.cancel()
        SessionManager.removeLiveConfigListener(liveListener)
        (overlayRoot.parent as? ViewGroup)?.removeView(overlayRoot)
    }

    fun refresh(): Boolean {
        val state = SessionManager.getSectionMaintenance(sectionKey)
        val locked = state.enabled
        tvMessage.text = resolveMessage()
        overlayRoot.visibility = if (locked) View.VISIBLE else View.GONE
        if (locked) {
            overlayRoot.bringToFront()
            if (pulseAnimator?.isRunning != true) {
                pulseAnimator?.start()
            }
        } else {
            pulseAnimator?.cancel()
        }
        if (lastLocked != locked) {
            lastLocked = locked
            onStateChanged?.invoke(locked)
        }
        return locked
    }

    private fun resolveMessage(): String {
        val custom = SessionManager.getSectionMaintenance(sectionKey).message.trim()
        if (custom.isNotEmpty()) return custom
        return context.getString(R.string.section_maint_default_msg, resolveSectionLabel(context, sectionKey))
    }

    private fun triggerRefresh() {
        btnRetry.isEnabled = false
        btnRetry.text = ""
        retrySpinner.visibility = View.VISIBLE
        CoroutineScope(Dispatchers.Main).launch {
            runCatching {
                OttRepository.syncWithCloudflare(SessionManager.getLanguage(context), forceRefresh = true)
            }
            btnRetry.isEnabled = true
            btnRetry.text = context.getString(R.string.section_maint_retry)
            retrySpinner.visibility = View.GONE
            refresh()
        }
    }

    companion object {
        fun resolveSectionLabel(context: Context, sectionKey: String): String = when (sectionKey) {
            SessionManager.SECTION_LIVE_TV -> context.getString(R.string.section_name_live_tv)
            SessionManager.SECTION_MOVIES -> context.getString(R.string.section_name_movies)
            SessionManager.SECTION_SERIES -> context.getString(R.string.section_name_series)
            SessionManager.SECTION_WATCH_TOGETHER -> context.getString(R.string.section_name_watch_together)
            SessionManager.SECTION_AI_ASSISTANT -> context.getString(R.string.section_name_ai)
            else -> sectionKey
        }
    }
}
