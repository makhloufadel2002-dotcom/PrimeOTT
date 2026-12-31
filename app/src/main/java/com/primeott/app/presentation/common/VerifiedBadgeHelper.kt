package com.primeott.app.presentation.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ImageSpan
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import java.util.Locale

/**
 * VerifiedBadgeHelper — Telegram / Instagram style verified checkmark badge helper.
 * Supports 3 Admin-Panel controlled styles: "blue" (official), "gold" (VIP), "staff" (REYZO team).
 */
object VerifiedBadgeHelper {

    private const val PREFS_NAME = "royal_auth_prefs"
    private const val KEY_IS_VERIFIED = "current_is_verified"
    private const val KEY_VERIFIED_BADGE = "current_verified_badge"

    fun saveCurrentUserVerification(context: Context, isVerified: Boolean, badge: String?) {
        val cleanBadge = if (isVerified) normalizeBadge(badge) else ""
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_VERIFIED, isVerified)
            .putString(KEY_VERIFIED_BADGE, cleanBadge)
            .apply()
    }

    fun isCurrentUserVerified(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean("is_guest", false)) return false
        return prefs.getBoolean(KEY_IS_VERIFIED, false)
    }

    fun getCurrentUserBadge(context: Context): String {
        if (!isCurrentUserVerified(context)) return ""
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return normalizeBadge(prefs.getString(KEY_VERIFIED_BADGE, "blue"))
    }

    fun normalizeBadge(raw: String?): String {
        return when (raw?.trim()?.lowercase(Locale.US)) {
            "gold" -> "gold"
            "staff" -> "staff"
            else -> "blue"
        }
    }

    fun badgeDrawableRes(badgeType: String?): Int {
        return when (normalizeBadge(badgeType)) {
            "gold" -> R.drawable.ic_verified_badge_gold
            "staff" -> R.drawable.ic_verified_badge_staff
            else -> R.drawable.ic_verified_badge_blue
        }
    }

    fun badgeLabel(context: Context, badgeType: String?): String {
        val lang = SessionManager.getLanguage(context)
        return when (normalizeBadge(badgeType)) {
            "staff" -> when (lang) {
                "fr" -> "Équipe officielle REYZO"
                "en" -> "Official REYZO Staff"
                else -> "فريق REYZO الرسمي"
            }
            "gold" -> when (lang) {
                "fr" -> "Compte vérifié VIP"
                "en" -> "VIP Verified"
                else -> "حساب موثّق VIP"
            }
            else -> when (lang) {
                "fr" -> "Compte vérifié"
                "en" -> "Verified Account"
                else -> "حساب موثّق"
            }
        }
    }

    /**
     * Creates a crisp Telegram/Instagram style verified pill tag (e.g., "✓ Official REYZO Staff").
     */
    fun createVerifiedPillView(context: Context, badgeType: String?): TextView {
        val style = normalizeBadge(badgeType)
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val (bgHex, strokeHex, textHex) = when (style) {
            "staff" -> Triple("#28E50914", "#66E50914", "#FF8A93")
            "gold" -> Triple("#28F59E0B", "#66F59E0B", "#FCD34D")
            else -> Triple("#281D9BF0", "#661D9BF0", "#7DD3FC")
        }

        return TextView(context).apply {
            applyNameWithBadge(this, badgeLabel(context, style), true, style, sizeDp = 13)
            setTextColor(Color.parseColor(textHex))
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), dp(3), dp(9), dp(3))
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor(bgHex))
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(5)
            }
        }
    }

    /**
     * Creates a small circular verified badge overlay for avatar corners (Stories / Profile circles).
     */
    fun createCornerBadgeView(
        context: Context,
        badgeType: String?,
        sizeDp: Int = 17,
        gravity: Int = Gravity.TOP or Gravity.END
    ): ImageView {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()
        return ImageView(context).apply {
            setImageResource(badgeDrawableRes(badgeType))
            setPadding(dp(1), dp(1), dp(1), dp(1))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#06070B"))
            }
            elevation = dp(4).toFloat()
            layoutParams = FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), gravity)
        }
    }

    /**
     * Returns a clean first name for compact spaces like Watch Room avatar circles.
     */
    fun extractFirstName(fullName: CharSequence?): String {
        val trimmed = fullName?.toString()?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return trimmed.split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotBlank() } ?: trimmed
    }

    fun buildNameWithBadge(
        context: Context,
        name: CharSequence,
        isVerified: Boolean,
        badgeType: String? = "blue",
        sizeDp: Int = 16
    ): CharSequence {
        if (!isVerified) return name
        val drawable = ContextCompat.getDrawable(context, badgeDrawableRes(badgeType))?.mutate()
            ?: return name
        val px = (sizeDp * context.resources.displayMetrics.density).toInt().coerceAtLeast(12)
        drawable.setBounds(0, 0, px, px)

        val sb = SpannableStringBuilder(name)
        sb.append("\u00A0 ")
        val start = sb.length - 1
        sb.setSpan(CenteredImageSpan(drawable), start, sb.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sb
    }

    fun applyNameWithBadge(
        textView: TextView?,
        name: CharSequence,
        isVerified: Boolean,
        badgeType: String? = "blue",
        sizeDp: Int = 16
    ) {
        if (textView == null) return
        if (!isVerified) {
            textView.setCompoundDrawablesRelative(null, null, null, null)
            textView.text = name
            return
        }
        val lpWidth = textView.layoutParams?.width
        val isWrapWidth = lpWidth == null || lpWidth == ViewGroup.LayoutParams.WRAP_CONTENT
        val isSingleLineEllipsized = textView.maxLines == 1 && textView.ellipsize != null
        if (isWrapWidth && isSingleLineEllipsized) {
            val drawable = ContextCompat.getDrawable(textView.context, badgeDrawableRes(badgeType))?.mutate()
            if (drawable != null) {
                val density = textView.context.resources.displayMetrics.density
                val px = (sizeDp * density).toInt().coerceAtLeast(12)
                drawable.setBounds(0, 0, px, px)
                textView.text = name
                textView.compoundDrawablePadding = (4 * density).toInt().coerceAtLeast(3)
                textView.setCompoundDrawablesRelative(null, null, drawable, null)
                return
            }
        }
        textView.setCompoundDrawablesRelative(null, null, null, null)
        textView.text = buildNameWithBadge(textView.context, name, true, badgeType, sizeDp)
    }

    private class CenteredImageSpan(drawable: Drawable) : ImageSpan(drawable) {
        override fun draw(
            canvas: Canvas,
            text: CharSequence,
            start: Int,
            end: Int,
            x: Float,
            top: Int,
            y: Int,
            bottom: Int,
            paint: Paint
        ) {
            val d = drawable
            val fm = paint.fontMetricsInt
            val transY = y + ((fm.descent + fm.ascent) / 2) - (d.bounds.height() / 2)
            canvas.save()
            canvas.translate(x, transY.toFloat())
            d.draw(canvas)
            canvas.restore()
        }
    }
}
