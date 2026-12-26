package com.primeott.app.presentation.common

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min

/**
 * LiquidGlassDrawable — محرك أسطح سينمائية داكنة فاخرة خفيفة الوزن (GPU Canvas، صفر بطء):
 * • FROSTED_LIGHT: زجاج مدخّن داكن مموّه فاخر (Dark Smoked Frosted Blur) بدون بياض فاقع ولا زروقية
 * • CRIMSON_ACTIVE / AI_ACTIVE: توهج قرمزي / بنفسجي مخملي داكن للعناصر المختارة
 * • STUDIO_STAGE: بطاقة استوديو سينمائية مخملية داكنة بدون لمعة زجاجية (Matte Velvet Cinema Tile)
 * • AUTH_SHEET: بطاقة دخول داكنة مدخّنة مموّهة بحواف فائقة النعومة
 */
class LiquidGlassDrawable(
    private val cornerRadiusPx: Float,
    private val style: Style = Style.FROSTED_LIGHT,
    private val accentColor: Int = Color.parseColor("#E50914"),
    private val ambientColor: Int = Color.parseColor("#4C0810"),
    private val strokeWidthPx: Float = 2.0f,
    private val showBottomGlowBar: Boolean = false
) : Drawable() {

    enum class Style {
        /** بطاقة داكنة مدخّنة شفافة ومموّهة (Dark Smoked Frosted Blur — بدون أي بياض فاقع أو زروقية) */
        FROSTED_LIGHT,
        /** بطاقة مختارة بتوهج قرمزي مخملي داكن أنيق */
        CRIMSON_ACTIVE,
        /** بطاقة ذكاء اصطناعي بتوهج بنفسجي-قرمزي مخملي */
        AI_ACTIVE,
        /** بطاقة استوديو مخملية داكنة (Matte Velvet Studio Tile — بدون أي زجاج أو لمعة بيضاء) */
        STUDIO_STAGE,
        /** بطاقة شاشات الدخول والتسجيل الداكنة المدخّنة */
        AUTH_SHEET
    }

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        this.style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
    }
    private val glowBarPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    private val rectF = RectF()
    private val strokeRectF = RectF()
    private val clipPath = Path()
    private val glowBarRect = RectF()

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        val r = min(cornerRadiusPx, min(w, h) * 0.5f)

        rectF.set(0f, 0f, w, h)
        val halfStroke = strokeWidthPx * 0.5f
        strokeRectF.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)

        clipPath.reset()
        clipPath.addRoundRect(rectF, r, r, Path.Direction.CW)

        when (style) {
            Style.FROSTED_LIGHT -> {
                // Dark smoked translucent frosted obsidian (rich blurred depth, zero bright white, zero blue!)
                bodyPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#8A151216"),
                        Color.parseColor("#9C0D0B0E"),
                        Color.parseColor("#A8080709")
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.50f, 0f, max(w, h) * 0.72f,
                    intArrayOf(
                        Color.parseColor("#14FFFFFF"),
                        Color.TRANSPARENT
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#33FFFFFF"),
                        Color.parseColor("#18FFFFFF"),
                        Color.parseColor("#10FFFFFF")
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            Style.CRIMSON_ACTIVE -> {
                // Deep velvety smoked ruby glow
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w * 0.45f, h,
                    intArrayOf(
                        Color.parseColor("#B524080E"),
                        Color.parseColor("#A817060A"),
                        Color.parseColor("#B80D0608")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.16f, h * 0.25f, max(w, h) * 0.78f,
                    intArrayOf(
                        Color.parseColor("#4CE50914"),
                        Color.parseColor("#1CE50914"),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, w * 0.35f, h,
                    intArrayOf(
                        Color.parseColor("#EBFF3B47"),
                        Color.parseColor("#CCE50914"),
                        Color.parseColor("#70E50914")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            Style.AI_ACTIVE -> {
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#BA211036"),
                        Color.parseColor("#B0260B1E"),
                        Color.parseColor("#BA110918")
                    ),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.5f, 0f, max(w, h) * 0.72f,
                    intArrayOf(Color.parseColor("#458B5CF6"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#CCA78BFA"),
                        Color.parseColor("#B8EC4899"),
                        Color.parseColor("#757C3AED")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            Style.STUDIO_STAGE -> {
                // Sleek Matte-Velvet Cinema Studio Plaque (NO glass sheen, NO white glare!)
                val topMatte = ColorUtils.blendARGB(Color.parseColor("#141418"), ambientColor, 0.44f)
                val midMatte = ColorUtils.blendARGB(Color.parseColor("#0D0D11"), ambientColor, 0.24f)
                val botMatte = ColorUtils.blendARGB(Color.parseColor("#09090C"), ambientColor, 0.12f)
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w * 0.35f, h,
                    intArrayOf(topMatte, midMatte, botMatte),
                    floatArrayOf(0f, 0.54f, 1f),
                    Shader.TileMode.CLAMP
                )
                // Soft moody brand spotlight glowing gently behind the official studio logo
                auraPaint.shader = RadialGradient(
                    w * 0.50f, h * 0.52f, max(w, h) * 0.60f,
                    intArrayOf(
                        ColorUtils.setAlphaComponent(accentColor, 62),
                        ColorUtils.setAlphaComponent(accentColor, 18),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                // Refined matte studio-tinted hairline border
                rimPaint.shader = LinearGradient(
                    0f, 0f, w * 0.4f, h,
                    intArrayOf(
                        ColorUtils.setAlphaComponent(accentColor, 95),
                        ColorUtils.setAlphaComponent(accentColor, 46),
                        Color.parseColor("#1FFFFFFF")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                if (showBottomGlowBar) {
                    val barW = w * 0.38f
                    val barH = (h * 0.042f).coerceIn(2.5f, 4.5f)
                    val bx = (w - barW) * 0.5f
                    val by = h - barH - strokeWidthPx
                    glowBarRect.set(bx, by, bx + barW, by + barH)
                    glowBarPaint.shader = LinearGradient(
                        bx, by, bx + barW, by,
                        intArrayOf(
                            Color.TRANSPARENT,
                            ColorUtils.setAlphaComponent(accentColor, 175),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            }

            Style.AUTH_SHEET -> {
                // Deep smoked translucent obsidian sheet for Login & Register
                bodyPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#C8120E12"),
                        Color.parseColor("#D90A090C"),
                        Color.parseColor("#E6060608")
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.5f, 0f, max(w, h) * 0.52f,
                    intArrayOf(Color.parseColor("#24E50914"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#33FFFFFF"),
                        Color.parseColor("#1AFFFFFF"),
                        Color.parseColor("#12FFFFFF")
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        }
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val r = min(cornerRadiusPx, min(w, h) * 0.5f)

        val save = canvas.save()
        canvas.clipPath(clipPath)

        // 1. Rich dark smoked / matte velvet fill
        canvas.drawRoundRect(rectF, r, r, bodyPaint)

        // 2. Soft moody ambient glow
        canvas.drawRect(rectF, auraPaint)

        // 3. Optional subtle studio accent whisper line at bottom
        if (showBottomGlowBar && style == Style.STUDIO_STAGE) {
            canvas.drawRoundRect(glowBarRect, 999f, 999f, glowBarPaint)
        }

        canvas.restoreToCount(save)

        // 4. Clean hairline border
        canvas.drawRoundRect(strokeRectF, r, r, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        bodyPaint.alpha = alpha
        auraPaint.alpha = alpha
        rimPaint.alpha = alpha
        glowBarPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bodyPaint.colorFilter = colorFilter
        auraPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
