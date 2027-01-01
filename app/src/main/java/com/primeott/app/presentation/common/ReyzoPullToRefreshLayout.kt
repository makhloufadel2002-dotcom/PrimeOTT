package com.primeott.app.presentation.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom CineMax-inspired Pull-to-Refresh container for Reyzo TV (ZERO default Android spinner).
 *
 * Features:
 * - Glowing theme-colored ring with a bright orbiting dot rotating around the Reyzo "R" emblem.
 * - Live status text ("جارٍ التحديث..." -> "تم التحديث").
 * - On completion: smoothly closes the arc into a full 360° luminous ring, shows "تم التحديث",
 *   and smoothly collapses back to rest.
 * - Reacts dynamically to CineMaxColors (accentPrimary / accentLight / OLED / Dark).
 */
class ReyzoPullToRefreshLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    enum class State { IDLE, PULLING, REFRESHING, COMPLETE }

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Int): Int = (v * density).toInt()
    private fun dpF(v: Float): Float = v * density

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val triggerDistancePx = dpF(84f)
    private val maxPullPx = dpF(132f)
    private val refreshingHoldPx = dpF(86f)

    private var state = State.IDLE
    private var pullOffsetPx = 0f
    private var downX = 0f
    private var downY = 0f
    private var isDragging = false

    private var offsetAnimator: ValueAnimator? = null
    private var onRefreshListener: (() -> Unit)? = null

    private val headerContainer: LinearLayout
    private val ringView: ReyzoRefreshRingView
    private val statusText: TextView

    init {
        clipChildren = false
        clipToPadding = false

        headerContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(10), 0, dp(8))
            alpha = 0f
            visibility = View.INVISIBLE
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            )
        }

        ringView = ReyzoRefreshRingView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(50))
        }

        statusText = TextView(context).apply {
            textSize = 12f
            typeface = CineMaxUiKit.fontBold(context)
            setTextColor(CineMaxColors.TextSecondary)
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        headerContainer.addView(ringView)
        headerContainer.addView(statusText)
        addView(headerContainer)
    }

    private val themeListener: () -> Unit = {
        post {
            ringView.invalidate()
            statusText.setTextColor(
                if (state == State.COMPLETE) CineMaxColors.SuccessGreen
                else CineMaxColors.TextSecondary
            )
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        CineMaxColors.ensureLoaded(context)
        CineMaxColors.addThemeChangeListener(themeListener)
        headerContainer.bringToFront()
    }

    override fun onDetachedFromWindow() {
        CineMaxColors.removeThemeChangeListener(themeListener)
        offsetAnimator?.cancel()
        ringView.stopSpin()
        super.onDetachedFromWindow()
    }

    override fun addView(child: View?, index: Int, params: ViewGroup.LayoutParams?) {
        super.addView(child, index, params)
        if (child != null && child !== headerContainer) {
            headerContainer.bringToFront()
        }
    }

    fun setOnRefreshListener(listener: () -> Unit) {
        onRefreshListener = listener
    }

    private fun getScrollTarget(): View? {
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c !== headerContainer && c.visibility == View.VISIBLE) return c
        }
        return null
    }

    private fun canTargetScrollUp(): Boolean {
        val target = getScrollTarget() ?: return false
        return target.canScrollVertically(-1)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!isEnabled || onRefreshListener == null || state == State.REFRESHING || state == State.COMPLETE) {
            return false
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                isDragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(ev.x - downX)
                val dy = ev.y - downY
                // Only intercept clear downward pulls when target is at top & not horizontal swipe
                if (dy > touchSlop && dy > dx * 1.45f && !canTargetScrollUp()) {
                    isDragging = true
                    state = State.PULLING
                    offsetAnimator?.cancel()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!isEnabled || onRefreshListener == null) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val rawDy = (ev.y - downY).coerceAtLeast(0f)
                // Smooth rubber-band damping
                val damped = (rawDy * 0.52f).coerceIn(0f, maxPullPx)
                applyPullOffset(damped)
                val progress = (damped / triggerDistancePx).coerceIn(0f, 1f)
                ringView.setPullProgress(progress)
                statusText.setTextColor(CineMaxColors.TextSecondary)
                statusText.text = if (progress >= 1f) {
                    tr("أفلت للتحديث", "Relâcher pour actualiser", "Release to refresh")
                } else {
                    tr("اسحب للتحديث", "Tirer pour actualiser", "Pull to refresh")
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                if (pullOffsetPx >= triggerDistancePx) {
                    startRefreshing()
                } else {
                    collapseToIdle()
                }
                return true
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun applyPullOffset(offset: Float) {
        pullOffsetPx = offset
        val target = getScrollTarget()
        target?.translationY = offset

        if (offset > 1f) {
            if (headerContainer.visibility != View.VISIBLE) {
                headerContainer.visibility = View.VISIBLE
                headerContainer.bringToFront()
            }
            val frac = (offset / triggerDistancePx).coerceIn(0f, 1f)
            headerContainer.alpha = frac
            headerContainer.translationY = (offset - refreshingHoldPx) * 0.35f
        } else if (state == State.IDLE) {
            headerContainer.alpha = 0f
            headerContainer.visibility = View.INVISIBLE
        }
    }

    private fun startRefreshing() {
        state = State.REFRESHING
        statusText.setTextColor(CineMaxColors.TextPrimary)
        statusText.text = tr("جارٍ التحديث...", "Actualisation...", "Refreshing...")
        animateOffsetTo(refreshingHoldPx, 220L)
        ringView.startSpin()
        onRefreshListener?.invoke()
    }

    /**
     * Call when refresh work finishes: closes ring to 360°, shows "تم التحديث", then collapses smoothly.
     */
    fun finishRefreshing() {
        post {
            if (state != State.REFRESHING) {
                if (state != State.IDLE) collapseToIdle()
                return@post
            }
            state = State.COMPLETE
            ringView.animateToComplete {
                statusText.setTextColor(CineMaxColors.SuccessGreen)
                statusText.text = tr("تم التحديث", "Actualisé", "Updated")
                postDelayed({
                    if (state == State.COMPLETE) {
                        collapseToIdle()
                    }
                }, 620L)
            }
        }
    }

    private fun collapseToIdle() {
        offsetAnimator?.cancel()
        val start = pullOffsetPx
        if (start <= 0.5f) {
            state = State.IDLE
            ringView.stopSpin()
            applyPullOffset(0f)
            return
        }
        offsetAnimator = ValueAnimator.ofFloat(start, 0f).apply {
            duration = 280L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { va ->
                applyPullOffset(va.animatedValue as Float)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    state = State.IDLE
                    ringView.stopSpin()
                    ringView.reset()
                    applyPullOffset(0f)
                }
            })
            start()
        }
    }

    private fun animateOffsetTo(targetPx: Float, durationMs: Long) {
        offsetAnimator?.cancel()
        offsetAnimator = ValueAnimator.ofFloat(pullOffsetPx, targetPx).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { va ->
                applyPullOffset(va.animatedValue as Float)
            }
            start()
        }
    }

    private fun tr(ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(context)) {
        "fr" -> fr
        "en" -> en
        else -> ar
    }

    /**
     * Custom Canvas Ring:
     * - Soft outer glow in theme accent color
     * - Sweeping glowing arc + bright orbiting leading dot
     * - Crisp Reyzo "R" emblem centered inside
     */
    private class ReyzoRefreshRingView(context: Context) : View(context) {
        private val d = context.resources.displayMetrics.density
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * d
            color = 0x24FFFFFF
        }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.0f * d
            strokeCap = Paint.Cap.ROUND
        }
        private val dotGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val dotCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val logoTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 18f * d
            isFakeBoldText = true
            typeface = CineMaxUiKit.fontBold(context)
        }
        private val brandDrawable = runCatching {
            ContextCompat.getDrawable(context, R.drawable.ic_reyzo_r_wordmark)?.mutate()
        }.getOrNull()

        private val arcRect = RectF()
        private var pullProgress = 0f
        private var spinAngle = 0f
        private var sweepDegrees = 0f
        private var isSpinning = false
        private var isComplete = false
        private var spinAnimator: ValueAnimator? = null
        private var completeAnimator: ValueAnimator? = null

        fun setPullProgress(progress: Float) {
            isComplete = false
            isSpinning = false
            pullProgress = progress.coerceIn(0f, 1f)
            sweepDegrees = 300f * pullProgress
            spinAngle = -90f + (120f * pullProgress)
            invalidate()
        }

        fun startSpin() {
            isComplete = false
            isSpinning = true
            sweepDegrees = 250f
            completeAnimator?.cancel()
            spinAnimator?.cancel()
            spinAnimator = ValueAnimator.ofFloat(0f, 360f).apply {
                duration = 920L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { va ->
                    spinAngle = -90f + (va.animatedValue as Float)
                    invalidate()
                }
                start()
            }
        }

        fun animateToComplete(onReachedFull: () -> Unit) {
            spinAnimator?.cancel()
            isSpinning = false
            val startSweep = sweepDegrees
            completeAnimator?.cancel()
            completeAnimator = ValueAnimator.ofFloat(startSweep, 360f).apply {
                duration = 240L
                interpolator = DecelerateInterpolator(1.5f)
                addUpdateListener { va ->
                    sweepDegrees = va.animatedValue as Float
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        isComplete = true
                        sweepDegrees = 360f
                        invalidate()
                        onReachedFull()
                    }
                })
                start()
            }
        }

        fun stopSpin() {
            spinAnimator?.cancel()
            completeAnimator?.cancel()
            isSpinning = false
        }

        fun reset() {
            pullProgress = 0f
            sweepDegrees = 0f
            spinAngle = -90f
            isComplete = false
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat().coerceAtLeast(1f)
            val h = height.toFloat().coerceAtLeast(1f)
            val cx = w / 2f
            val cy = h / 2f
            val radius = (minOf(w, h) / 2f) - (5.5f * d)

            val accent = if (isComplete) CineMaxColors.SuccessGreen else CineMaxColors.accentPrimary
            val accentLight = if (isComplete) Color.parseColor("#86EFAC") else CineMaxColors.currentAccent.light

            // 1. Subtle ambient radial glow matching current theme color
            glowPaint.shader = RadialGradient(
                cx, cy, radius + (5f * d),
                intArrayOf(CineMaxColors.alpha(accent, 0.28f), CineMaxColors.alpha(accent, 0.08f), Color.TRANSPARENT),
                floatArrayOf(0.45f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius + (5f * d), glowPaint)

            // 2. Subtle inner disc & ring track
            arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawCircle(cx, cy, radius, trackPaint)

            // 3. Glowing active ring arc
            if (sweepDegrees > 1f) {
                arcPaint.shader = SweepGradient(
                    cx, cy,
                    intArrayOf(CineMaxColors.alpha(accent, 0.22f), accent, accentLight, accent),
                    floatArrayOf(0f, 0.45f, 0.85f, 1f)
                )
                canvas.save()
                canvas.rotate(spinAngle, cx, cy)
                canvas.drawArc(arcRect, 0f, sweepDegrees, false, arcPaint)
                canvas.restore()

                // 4. Orbiting luminous dot at the tip of the arc
                if (!isComplete) {
                    val tipRad = ((spinAngle + sweepDegrees) * PI / 180.0)
                    val dx = cx + (radius * cos(tipRad)).toFloat()
                    val dy = cy + (radius * sin(tipRad)).toFloat()
                    dotGlowPaint.shader = RadialGradient(
                        dx, dy, 6.5f * d,
                        intArrayOf(Color.WHITE, CineMaxColors.alpha(accentLight, 0.85f), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(dx, dy, 6.5f * d, dotGlowPaint)
                    canvas.drawCircle(dx, dy, 2.6f * d, dotCorePaint)
                }
            }

            // 5. Center Reyzo "R" Emblem (replaces CineMax "C")
            val dr = brandDrawable
            if (dr != null) {
                val iconW = (radius * 1.05f).toInt()
                val iconH = (radius * 0.82f).toInt()
                dr.setBounds(
                    (cx - iconW / 2f).toInt(),
                    (cy - iconH / 2f).toInt(),
                    (cx + iconW / 2f).toInt(),
                    (cy + iconH / 2f).toInt()
                )
                dr.draw(canvas)
            } else {
                val baseline = cy - (logoTextPaint.descent() + logoTextPaint.ascent()) / 2f
                canvas.drawText("R", cx, baseline, logoTextPaint)
            }
        }
    }
}
