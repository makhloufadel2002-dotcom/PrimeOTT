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
 * LiquidGlassDrawable — محرك زجاج سائل فاخر خفيف الوزن (iOS 26 / VisionOS Liquid Glass)
 * مرسوم بالكامل على GPU Canvas مع تخزين مؤقت للـ Shaders بدون أي بطء أو استهلاك للذاكرة على الهاتف والتلفاز.
 */
class LiquidGlassDrawable(
    private val cornerRadiusPx: Float,
    private val style: Style = Style.FROSTED_LIGHT,
    private val accentColor: Int = Color.parseColor("#E50914"),
    private val ambientColor: Int = Color.parseColor("#4C0810"),
    private val strokeWidthPx: Float = 2.6f,
    private val showBottomGlowBar: Boolean = false
) : Drawable() {

    enum class Style {
        /** زجاج سائل فاتح شفاف متعادل (بدون أي زروقية داكنة) يبرز لمعان الخلفية */
        FROSTED_LIGHT,
        /** زجاج سائل قرمزي متوهج للعناصر المختارة */
        CRIMSON_ACTIVE,
        /** زجاج سائل متوهج بلون بنفسجي/قرمزي لعناصر الذكاء الاصطناعي */
        AI_ACTIVE,
        /** زجاج سائل سينمائي فاخر لبطاقات المنصات العالمية مع هالة لونية لكل منصة */
        STUDIO_STAGE,
        /** زجاج سائل فاتح أنيق للبطاقات الرئيسية كبطاقة تسجيل الدخول */
        AUTH_SHEET
    }

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        this.style = Paint.Style.STROKE
        strokeWidth = strokeWidthPx
    }
    private val innerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        this.style = Paint.Style.STROKE
        strokeWidth = (strokeWidthPx * 0.55f).coerceAtLeast(1f)
    }
    private val glowBarPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

    private val rectF = RectF()
    private val strokeRectF = RectF()
    private val innerStrokeRectF = RectF()
    private val clipPath = Path()
    private val sheenPath = Path()
    private val glowBarRect = RectF()

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        val r = min(cornerRadiusPx, min(w, h) * 0.5f)

        rectF.set(0f, 0f, w, h)
        val halfStroke = strokeWidthPx * 0.5f
        strokeRectF.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
        val innerInset = strokeWidthPx + 0.8f
        innerStrokeRectF.set(innerInset, innerInset, w - innerInset, h - innerInset)

        clipPath.reset()
        clipPath.addRoundRect(rectF, r, r, Path.Direction.CW)

        // Curved liquid-glass upper specular meniscus reflection
        sheenPath.reset()
        sheenPath.moveTo(0f, 0f)
        sheenPath.lineTo(w, 0f)
        sheenPath.lineTo(w, h * 0.34f)
        sheenPath.quadTo(w * 0.50f, h * 0.52f, 0f, h * 0.36f)
        sheenPath.close()

        when (style) {
            Style.FROSTED_LIGHT -> {
                // Pure neutral luminous crystal liquid glass (ZERO bluish tint!)
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w * 0.25f, h,
                    intArrayOf(
                        Color.parseColor("#3BFFFFFF"),
                        Color.parseColor("#21FFFFFF"),
                        Color.parseColor("#16FFFFFF")
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.16f, 0f, max(w, h) * 0.72f,
                    intArrayOf(
                        Color.parseColor("#24FFFFFF"),
                        Color.TRANSPARENT
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                sheenPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.50f,
                    intArrayOf(
                        Color.parseColor("#33FFFFFF"),
                        Color.parseColor("#0CFFFFFF"),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, w * 0.2f, h,
                    intArrayOf(
                        Color.parseColor("#A8FFFFFF"),
                        Color.parseColor("#38FFFFFF"),
                        Color.parseColor("#5CFFFFFF")
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                innerRimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.45f,
                    intArrayOf(Color.parseColor("#40FFFFFF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }

            Style.CRIMSON_ACTIVE -> {
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w * 0.35f, h,
                    intArrayOf(
                        Color.parseColor("#6EE50914"),
                        Color.parseColor("#3EE50914"),
                        Color.parseColor("#26FFFFFF")
                    ),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.18f, h * 0.15f, max(w, h) * 0.75f,
                    intArrayOf(
                        Color.parseColor("#54FF3B47"),
                        Color.TRANSPARENT
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                sheenPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.48f,
                    intArrayOf(
                        Color.parseColor("#42FFFFFF"),
                        Color.parseColor("#12FFFFFF"),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, w * 0.2f, h,
                    intArrayOf(
                        Color.parseColor("#E0FF8A92"),
                        Color.parseColor("#CCE50914"),
                        Color.parseColor("#99FF6B73")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                innerRimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.45f,
                    intArrayOf(Color.parseColor("#55FFFFFF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }

            Style.AI_ACTIVE -> {
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#687C3AED"),
                        Color.parseColor("#4CE50914"),
                        Color.parseColor("#28FFFFFF")
                    ),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.5f, 0f, max(w, h) * 0.7f,
                    intArrayOf(Color.parseColor("#45C084FC"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                sheenPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.48f,
                    intArrayOf(Color.parseColor("#3DFFFFFF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#D8E9D5FF"),
                        Color.parseColor("#B8EC4899"),
                        Color.parseColor("#88FFFFFF")
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                innerRimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.45f,
                    intArrayOf(Color.parseColor("#4AFFFFFF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }

            Style.STUDIO_STAGE -> {
                val topGlass = ColorUtils.blendARGB(
                    Color.parseColor("#34FFFFFF"),
                    ColorUtils.setAlphaComponent(accentColor, 95),
                    0.34f
                )
                val midGlass = ColorUtils.blendARGB(
                    Color.parseColor("#1DFFFFFF"),
                    ColorUtils.setAlphaComponent(ambientColor, 175),
                    0.58f
                )
                val botGlass = ColorUtils.blendARGB(
                    Color.parseColor("#16FFFFFF"),
                    Color.parseColor("#B80A0A0F"),
                    0.62f
                )
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w * 0.35f, h,
                    intArrayOf(topGlass, midGlass, botGlass),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP
                )
                // Studio aura spotlight glowing directly behind the official logo
                auraPaint.shader = RadialGradient(
                    w * 0.50f, h * 0.56f, max(w, h) * 0.62f,
                    intArrayOf(
                        ColorUtils.setAlphaComponent(accentColor, 118),
                        ColorUtils.setAlphaComponent(accentColor, 36),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                sheenPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.52f,
                    intArrayOf(
                        Color.parseColor("#3EFFFFFF"),
                        Color.parseColor("#12FFFFFF"),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.54f, 1f),
                    Shader.TileMode.CLAMP
                )
                val brightAccent = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.35f)
                rimPaint.shader = LinearGradient(
                    0f, 0f, w * 0.45f, h,
                    intArrayOf(
                        Color.parseColor("#B8FFFFFF"),
                        ColorUtils.setAlphaComponent(brightAccent, 130),
                        ColorUtils.setAlphaComponent(accentColor, 200)
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP
                )
                innerRimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.45f,
                    intArrayOf(Color.parseColor("#4DFFFFFF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                if (showBottomGlowBar) {
                    val barW = w * 0.52f
                    val barH = (h * 0.045f).coerceIn(3f, 6f)
                    val bx = (w - barW) * 0.5f
                    val by = h - barH - strokeWidthPx * 0.8f
                    glowBarRect.set(bx, by, bx + barW, by + barH)
                    glowBarPaint.shader = LinearGradient(
                        bx, by, bx + barW, by,
                        intArrayOf(
                            Color.TRANSPARENT,
                            ColorUtils.setAlphaComponent(brightAccent, 235),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
            }

            Style.AUTH_SHEET -> {
                bodyPaint.shader = LinearGradient(
                    0f, 0f, w * 0.2f, h,
                    intArrayOf(
                        Color.parseColor("#2BFFFFFF"),
                        Color.parseColor("#17FFFFFF"),
                        Color.parseColor("#12FFFFFF")
                    ),
                    floatArrayOf(0f, 0.46f, 1f),
                    Shader.TileMode.CLAMP
                )
                auraPaint.shader = RadialGradient(
                    w * 0.5f, 0f, max(w, h) * 0.55f,
                    intArrayOf(Color.parseColor("#26E50914"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                sheenPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.22f,
                    intArrayOf(Color.parseColor("#26FFFFFF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                rimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#88FFFFFF"),
                        Color.parseColor("#2BFFFFFF"),
                        Color.parseColor("#42FFFFFF")
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                innerRimPaint.shader = LinearGradient(
                    0f, 0f, 0f, h * 0.25f,
                    intArrayOf(Color.parseColor("#30FFFFFF"), Color.TRANSPARENT),
                    null,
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

        // 1. Translucent frosted glass fill
        canvas.drawRoundRect(rectF, r, r, bodyPaint)

        // 2. Ambient luminous glow / studio aura
        canvas.drawRect(rectF, auraPaint)

        // 3. Curved top liquid-glass specular sheen
        canvas.drawPath(sheenPath, sheenPaint)

        // 4. Optional glowing studio horizon bar at bottom
        if (showBottomGlowBar && style == Style.STUDIO_STAGE) {
            canvas.drawRoundRect(glowBarRect, 999f, 999f, glowBarPaint)
        }

        canvas.restoreToCount(save)

        // 5. Crisp inner glass top highlight
        canvas.drawRoundRect(innerStrokeRectF, (r - strokeWidthPx).coerceAtLeast(1f), (r - strokeWidthPx).coerceAtLeast(1f), innerRimPaint)

        // 6. Prismatic outer liquid-glass rim border
        canvas.drawRoundRect(strokeRectF, r, r, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        bodyPaint.alpha = alpha
        auraPaint.alpha = alpha
        sheenPaint.alpha = alpha
        rimPaint.alpha = alpha
        innerRimPaint.alpha = alpha
        glowBarPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bodyPaint.colorFilter = colorFilter
        auraPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
