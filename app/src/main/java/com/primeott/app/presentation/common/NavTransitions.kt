package com.primeott.app.presentation.common

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.primeott.app.R

/**
 * Centralized smooth page navigation & top-bar choreography helpers (v4.0.5).
 * Ensures unified right-to-left push transitions, left-to-right pop transitions,
 * and distinct yet harmonious Top Bar entrance animations across screens.
 */
object NavTransitions {

    enum class TopBarStyle {
        HOME_GLIDE,
        LIBRARY_SWEEP,
        LIVE_PULSE,
        DETAIL_CINEMA,
        SETTINGS_RISE
    }

    fun startActivitySlideForward(context: Context, intent: Intent) {
        context.startActivity(intent)
        if (context is Activity) {
            applyForwardTransition(context)
        }
    }

    @Suppress("DEPRECATION")
    fun applyForwardTransition(activity: Activity) {
        runCatching {
            activity.overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
        }
    }

    @Suppress("DEPRECATION")
    fun applyBackTransition(activity: Activity) {
        runCatching {
            activity.overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
        }
    }

    @Suppress("DEPRECATION")
    fun applyFadeTransition(activity: Activity) {
        runCatching {
            activity.overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        }
    }

    fun finishWithSlideBack(activity: Activity) {
        activity.finish()
        applyBackTransition(activity)
    }

    /**
     * Smooth, non-jarring Top Bar entrance animations tailored per section.
     */
    fun animateTopBarEntrance(topBar: View?, style: TopBarStyle) {
        if (topBar == null) return
        val d = topBar.resources.displayMetrics.density
        topBar.animate().cancel()
        when (style) {
            TopBarStyle.HOME_GLIDE -> {
                topBar.alpha = 0f
                topBar.translationY = -10f * d
                topBar.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(320L)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .start()
            }
            TopBarStyle.LIBRARY_SWEEP -> {
                val rtl = topBar.layoutDirection == View.LAYOUT_DIRECTION_RTL
                topBar.alpha = 0f
                topBar.translationX = (if (rtl) -12f else 12f) * d
                topBar.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(290L)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .start()
            }
            TopBarStyle.LIVE_PULSE -> {
                topBar.alpha = 0f
                topBar.scaleX = 0.97f
                topBar.scaleY = 0.97f
                topBar.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(280L)
                    .setInterpolator(DecelerateInterpolator(1.5f))
                    .start()
            }
            TopBarStyle.DETAIL_CINEMA -> {
                topBar.alpha = 0f
                topBar.translationY = -8f * d
                topBar.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(80L)
                    .setDuration(300L)
                    .setInterpolator(DecelerateInterpolator(1.5f))
                    .start()
            }
            TopBarStyle.SETTINGS_RISE -> {
                topBar.alpha = 0f
                topBar.translationY = 8f * d
                topBar.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(260L)
                    .setInterpolator(FastOutSlowInInterpolator())
                    .start()
            }
        }
    }
}
