package com.primeott.app.presentation.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ImageSpan
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.primeott.app.R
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
        textView.text = buildNameWithBadge(textView.context, name, isVerified, badgeType, sizeDp)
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
