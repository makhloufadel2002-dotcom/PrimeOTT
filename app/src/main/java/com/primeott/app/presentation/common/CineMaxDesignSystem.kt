package com.primeott.app.presentation.common

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.appcompat.widget.SwitchCompat
import androidx.core.graphics.ColorUtils
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.max
import kotlin.math.min

/**
 * 100% literal native Android View implementation of CineMaxDesignSystem:
 * - CineMaxColors (6 built-in accents, Dark/OLED surfaces, Halo vs Clean logic, cmx_look prefs)
 * - CineMaxGlass (GlassBar, GlassLight, GlassStrong, HaloChip, AccentSurface, ScreenBackground + haze_noise.webp)
 * - CineMaxTypography (IBM Plex Arabic Regular/Bold exact Material3 scale)
 * - CineMaxUiKit (Settings cards/rows/switches, AppearanceSectionCard, PhoneStorageCard,
 *   SmartDownloadsCard, DownloadsSettingsBottomSheet, AuthSheet, PermissionDialog, NoticeDialog,
 *   ConfirmDialog, FeatureTooltip, Quality/Speed/Source/QuickActions Sheets)
 */
data class CineMaxAccent(
    val id: Int,
    val nameAr: String,
    val nameFr: String,
    val nameEn: String,
    val primary: Int,
    val bright: Int,
    val light: Int,
    val dark: Int,
    val haloTint: Int,
    val gradient: IntArray
) {
    fun localizedName(context: Context): String = when (SessionManager.getLanguage(context)) {
        "fr" -> nameFr
        "en" -> nameEn
        else -> nameAr
    }
}

object CineMaxColors {
    val Cinematic = CineMaxAccent(
        id = 0,
        nameAr = "سينمائي",
        nameFr = "Cinématique",
        nameEn = "Cinematic",
        primary = 0xFFE50914.toInt(),
        bright = 0xFFF2232C.toInt(),
        light = 0xFFFF6B70.toInt(),
        dark = 0xFF8B0A12.toInt(),
        haloTint = 0xFFFFFFFF.toInt(),
        gradient = intArrayOf(0xFFFFB547.toInt(), 0xFFFF5A36.toInt(), 0xFFF2232C.toInt())
    )

    val BlueNight = CineMaxAccent(
        id = 1,
        nameAr = "ليل أزرق",
        nameFr = "Nuit Bleue",
        nameEn = "Blue Night",
        primary = 0xFF38A3FF.toInt(),
        bright = 0xFF38A3FF.toInt(),
        light = 0xFF86C6FF.toInt(),
        dark = 0xFF14508A.toInt(),
        haloTint = 0xFF04101F.toInt(),
        gradient = intArrayOf(0xFF86C6FF.toInt(), 0xFF38A3FF.toInt())
    )

    val RoyalPurple = CineMaxAccent(
        id = 2,
        nameAr = "بنفسجي ملكي",
        nameFr = "Violet Royal",
        nameEn = "Royal Purple",
        primary = 0xFFA07BFF.toInt(),
        bright = 0xFFA07BFF.toInt(),
        light = 0xFFC4ADFF.toInt(),
        dark = 0xFF4C2FA0.toInt(),
        haloTint = 0xFF140A28.toInt(),
        gradient = intArrayOf(0xFFC4ADFF.toInt(), 0xFFA07BFF.toInt())
    )

    val Emerald = CineMaxAccent(
        id = 3,
        nameAr = "زمردي",
        nameFr = "Émeraude",
        nameEn = "Emerald",
        primary = 0xFF2FCB97.toInt(),
        bright = 0xFF2FCB97.toInt(),
        light = 0xFF82E4C4.toInt(),
        dark = 0xFF0F6148.toInt(),
        haloTint = 0xFF04140E.toInt(),
        gradient = intArrayOf(0xFF82E4C4.toInt(), 0xFF2FCB97.toInt())
    )

    val LuxuryGold = CineMaxAccent(
        id = 4,
        nameAr = "ذهبي فاخر",
        nameFr = "Or Luxe",
        nameEn = "Luxury Gold",
        primary = 0xFFE7B04B.toInt(),
        bright = 0xFFE7B04B.toInt(),
        light = 0xFFF4D08B.toInt(),
        dark = 0xFF7A5514.toInt(),
        haloTint = 0xFF1C1204.toInt(),
        gradient = intArrayOf(0xFFF4D08B.toInt(), 0xFFE7B04B.toInt())
    )

    val SunsetPink = CineMaxAccent(
        id = 5,
        nameAr = "وردي غروب",
        nameFr = "Rose Coucher",
        nameEn = "Sunset Pink",
        primary = 0xFFFF5C8A.toInt(),
        bright = 0xFFFF5C8A.toInt(),
        light = 0xFFFF9AB7.toInt(),
        dark = 0xFF8E2348.toInt(),
        haloTint = 0xFF22040F.toInt(),
        gradient = intArrayOf(0xFFFF9AB7.toInt(), 0xFFFF5C8A.toInt())
    )

    val AllAccents: List<CineMaxAccent> = listOf(
        Cinematic, BlueNight, RoyalPurple, Emerald, LuxuryGold, SunsetPink
    )

    // Fixed Palette Tokens (100% literal from CineMaxColors.kt)
    const val DarkBackground = 0xFF0B0B0D.toInt()
    const val OledBackground = 0xFF000000.toInt()

    const val DarkSurface = 0xFF121215.toInt()
    const val OledSurface = 0xFF0B0B0C.toInt()
    const val SurfaceElevated = 0xFF17171B.toInt()

    const val HairlineBorder = 0x0FFFFFFF
    const val TextPrimary = 0xFFF4F4F5.toInt()
    const val TextSecondary = 0xFFD4D4D8.toInt()
    const val TextMuted = 0xFFA1A1AA.toInt()
    const val TextDim = 0xFF71717A.toInt()

    const val SuccessGreen = 0xFF22C55E.toInt()
    const val RatingAmber = 0xFFFBBF24.toInt()

    const val CinemanaRed = 0xFFE50914.toInt()
    const val CeeGreen = 0xFF22C55E.toInt()
    const val CeeGreenDark = 0xFF0F2A1E.toInt()
    const val CeeGreenBorder = 0xFF166534.toInt()
    const val SpeedGood = 0xFF4ADE80.toInt()
    const val SpeedMid = 0xFFFBBF24.toInt()
    const val SpeedBad = 0xFFF87171.toInt()

    // Settings Icon Badge Colors (from AccountAndSettingsScreen.kt)
    const val BadgeRed = 0xFFE50914.toInt()
    const val BadgeBlue = 0xFF3B82F6.toInt()
    const val BadgeSky = 0xFF0EA5E9.toInt()
    const val BadgeEmerald = 0xFF10B981.toInt()
    const val BadgeTeal = 0xFF14B8A6.toInt()
    const val BadgeViolet = 0xFF8B5CF6.toInt()
    const val BadgePurple = 0xFFA855F7.toInt()
    const val BadgePink = 0xFFEC4899.toInt()
    const val BadgeSlate = 0xFF64748B.toInt()
    const val BadgeDangerBg = 0x1FDC2626
    const val BadgeDangerBorder = 0x4DDC2626
    const val BadgeDangerText = 0xFFFCA5A5.toInt()

    // Dialog & Sheet Tokens (from AppDialogsAndSheets.kt & SourcePickerSheet.kt)
    const val DialogSurface = 0xFF141416.toInt()
    const val DialogBorder = 0x1FFFFFFF
    const val ChecklistCardFill = 0xFF1C1C1F.toInt()
    const val SheetScrimColor = 0xB3141418.toInt()
    val GlossyCtaGradient = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFCE7F3.toInt(), 0xFFE0ECFF.toInt())
    const val GlossyCtaText = 0xFF0B0B0D.toInt()

    const val NoticeUpdateColor = 0xFFF2232C.toInt()
    const val NoticeAlertColor = 0xFFEF4444.toInt()
    const val NoticeMaintenanceColor = 0xFFF59E0B.toInt()
    const val NoticeGoodNewsColor = 0xFF22C55E.toInt()
    const val NoticeInfoColor = 0xFF3B82F6.toInt()
    const val NoticeEventColor = 0xFFA855F7.toInt()
    const val TelegramBlue = 0xFF2AABEE.toInt()

    const val UnselectedCardFill = 0xFF16161A.toInt()
    const val UnselectedBorderColor = 0x14FFFFFF
    const val SelectedCardFill = 0x14FFFFFF
    const val SelectedCardBorder = 0x1FFFFFFF
    const val UnselectedOptionFill = 0x0DFFFFFF
    const val UnselectedOptionBorder = 0x12FFFFFF
    const val RadioRingUnselected = 0xFF52525B.toInt()
    const val OptionFill = 0x14FFFFFF
    const val OptionBorder = 0x1FFFFFFF
    const val ProgressTrack = 0x24FFFFFF

    @Volatile var isOled: Boolean = false
    @Volatile var isHaloStyle: Boolean = true
    @Volatile var currentAccent: CineMaxAccent = Cinematic
    @Volatile private var loaded = false

    private val themeListeners = CopyOnWriteArrayList<() -> Unit>()

    fun addThemeChangeListener(listener: () -> Unit) {
        if (!themeListeners.contains(listener)) themeListeners.add(listener)
    }

    fun removeThemeChangeListener(listener: () -> Unit) {
        themeListeners.remove(listener)
    }

    fun notifyThemeChanged() {
        themeListeners.forEach { runCatching { it() } }
    }

    fun ensureLoaded(context: Context) {
        if (!loaded) loadFromPrefs(context)
    }

    fun loadFromPrefs(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences("cmx_look", Context.MODE_PRIVATE)
        isOled = prefs.getBoolean("oled", false)
        isHaloStyle = prefs.getBoolean("halo", true)
        val idx = prefs.getInt("acc", 0)
        currentAccent = AllAccents.getOrElse(idx) { Cinematic }
        loaded = true
    }

    fun saveToPrefs(context: Context) {
        val idx = AllAccents.indexOf(currentAccent).coerceAtLeast(0)
        context.applicationContext.getSharedPreferences("cmx_look", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("oled", isOled)
            .putBoolean("halo", isHaloStyle)
            .putInt("acc", idx)
            .apply()
        notifyThemeChanged()
    }

    val background: Int get() = if (isOled) OledBackground else DarkBackground
    val surface: Int get() = if (isOled) OledSurface else DarkSurface
    val accentPrimary: Int get() = currentAccent.primary
    val accentBright: Int get() = currentAccent.bright
    val accentSoftTint: Int get() = if (currentAccent == Cinematic) 0xFFFCA5A5.toInt() else currentAccent.light
    val haloOrTextPrimary: Int get() = if (isHaloStyle) currentAccent.light else TextPrimary
    val haloOrTextMuted: Int get() = if (isHaloStyle) currentAccent.light else TextMuted
    val onAccentOrWhite: Int get() = if (isHaloStyle) currentAccent.haloTint else Color.WHITE
    val activeControlColor: Int get() = if (isHaloStyle) currentAccent.primary else TextPrimary
    val onActiveControlColor: Int get() = if (isHaloStyle) currentAccent.haloTint else DarkBackground

    fun alpha(color: Int, fraction: Float): Int =
        ColorUtils.setAlphaComponent(color, (fraction.coerceIn(0f, 1f) * 255f).toInt())

    fun darken(color: Int, fraction: Float): Int =
        ColorUtils.blendARGB(color, Color.BLACK, fraction.coerceIn(0f, 1f))
}

object CineMaxGlass {
    // Calibrated 1:1 to CineMax rendered Haze (#0B0B0D tint) + GlassBar surface (#1A1A1D -> #151517)
    private val GlassBarGradient = intArrayOf(0xF01C1C1F.toInt(), 0xF5151518.toInt())
    private const val GlassBarBorder = 0x21FFFFFF

    // Calibrated 1:1 to CineMax subtle frosted dark close button / icon pill (#242428 over #1A1A1D)
    private val GlassLightGradient = intArrayOf(0x1BFFFFFF, 0x0EFFFFFF, 0x14FFFFFF)
    private const val GlassLightBorder = 0x20FFFFFF

    private val GlassStrongGradient = intArrayOf(0x2EFFFFFF, 0x12FFFFFF, 0x1CFFFFFF)
    private const val GlassStrongBorder = 0x28FFFFFF

    private const val ChipCleanFill = 0x14FFFFFF
    private const val ChipHaloBaseFill = 0x12FFFFFF
    private const val AccentCardBorder = 0x24FFFFFF

    @Volatile private var noiseBitmap: Bitmap? = null

    private fun getNoiseBitmap(context: Context): Bitmap? {
        noiseBitmap?.let { if (!it.isRecycled) return it }
        return runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.haze_noise)
        }.getOrNull()?.also { noiseBitmap = it }
    }

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    fun dpF(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    /**
     * Exact CineMax cinemaxGlassBar(shape) — 0xB834343A -> 0xAD16161A + 1dp 0x21FFFFFF border
     * with subtle tiled haze_noise.webp grain (Haze tint #0B0B0D).
     */
    fun glassBarDrawable(context: Context, cornerRadiusDp: Float = 32f, borderColor: Int = GlassBarBorder): Drawable {
        val d = context.resources.displayMetrics.density
        val noise = getNoiseBitmap(context)
        return FrostedGlassDrawable(
            density = d,
            cornerRadiusDp = cornerRadiusDp,
            gradientColors = GlassBarGradient,
            borderColor = borderColor,
            borderWidthDp = 1f,
            noiseBitmap = noise
        )
    }

    /** Exact CineMax cinemaxGlassLight(shape) */
    fun glassLightDrawable(context: Context, cornerRadiusDp: Float = 16f): Drawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, GlassLightGradient).apply {
            cornerRadius = cornerRadiusDp * d
            setStroke((1f * d).toInt().coerceAtLeast(1), GlassLightBorder)
        }
    }

    /** Exact CineMax cinemaxGlassStrong(shape) */
    fun glassStrongDrawable(context: Context, cornerRadiusDp: Float = 26f): Drawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, GlassStrongGradient).apply {
            cornerRadius = cornerRadiusDp * d
            setStroke((1f * d).toInt().coerceAtLeast(1), GlassStrongBorder)
        }
    }

    /** Exact CineMax cinemaxHaloChip(shape) */
    fun haloChipDrawable(context: Context, cornerRadiusDp: Float = 999f): Drawable {
        CineMaxColors.ensureLoaded(context)
        val d = context.resources.displayMetrics.density
        val r = cornerRadiusDp * d
        if (!CineMaxColors.isHaloStyle) {
            return GradientDrawable().apply {
                cornerRadius = r
                setColor(ChipCleanFill)
            }
        }
        val accent = CineMaxColors.currentAccent
        val blendedFill = ColorUtils.compositeColors(
            CineMaxColors.alpha(accent.primary, 0.13f),
            ChipHaloBaseFill
        )
        return GradientDrawable().apply {
            cornerRadius = r
            setColor(blendedFill)
            setStroke((1f * d).toInt().coerceAtLeast(1), CineMaxColors.alpha(accent.light, 0.22f))
        }
    }

    /** Exact CineMax cinemaxAccentSurface(shape) */
    fun accentSurfaceDrawable(context: Context, cornerRadiusDp: Float = 16f): Drawable {
        CineMaxColors.ensureLoaded(context)
        if (!CineMaxColors.isHaloStyle) {
            return glassStrongDrawable(context, cornerRadiusDp)
        }
        val d = context.resources.displayMetrics.density
        val start = CineMaxColors.currentAccent.primary
        val end = CineMaxColors.darken(start, 0.16f)
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(start, end)).apply {
            cornerRadius = cornerRadiusDp * d
            setStroke((1f * d).toInt().coerceAtLeast(1), AccentCardBorder)
        }
    }

    /** Exact CineMax surface card: 20dp radius, CineMaxColors.surface, 1dp HairlineBorder (0x0FFFFFFF) */
    fun surfaceCardDrawable(context: Context, cornerRadiusDp: Float = 20f, fillColor: Int? = null, borderColor: Int = CineMaxColors.HairlineBorder): Drawable {
        CineMaxColors.ensureLoaded(context)
        val d = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            cornerRadius = cornerRadiusDp * d
            setColor(fillColor ?: CineMaxColors.surface)
            setStroke((1f * d).toInt().coerceAtLeast(1), borderColor)
        }
    }

    /** Exact CineMax Modal Dialog surface: 28dp radius, 0xFF141416, 1dp 0x1FFFFFFF */
    fun dialogSurfaceDrawable(context: Context, cornerRadiusDp: Float = 28f, borderColor: Int = CineMaxColors.DialogBorder): Drawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable().apply {
            cornerRadius = cornerRadiusDp * d
            setColor(CineMaxColors.DialogSurface)
            setStroke((1f * d).toInt().coerceAtLeast(1), borderColor)
        }
    }

    /** Exact CineMax Glossy CTA pill: #FFFFFF -> #FCE7F3 -> #E0ECFF */
    fun glossyCtaDrawable(context: Context, cornerRadiusDp: Float = 999f): Drawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, CineMaxColors.GlossyCtaGradient).apply {
            cornerRadius = cornerRadiusDp * d
        }
    }

    /** Exact CineMax cinemaxScreenBackground(enableHaloGlow): background + top radial accent glow */
    fun screenBackgroundDrawable(context: Context, enableHaloGlow: Boolean = true): Drawable {
        CineMaxColors.ensureLoaded(context)
        return ScreenHaloBackgroundDrawable(enableHaloGlow)
    }

    fun applyDialogWindowScrim(window: Window?, context: Context) {
        if (window == null) return
        window.setBackgroundDrawableResource(android.R.color.transparent)
        // Exact CineMax SheetScrimColor (0xB3141418) feel: translucent dim keeping background softly visible
        window.setDimAmount(0.50f)
        runCatching {
            window.navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    private class ScreenHaloBackgroundDrawable(private val enableHaloGlow: Boolean) : Drawable() {
        private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

        override fun draw(canvas: Canvas) {
            val b = bounds
            val w = b.width().toFloat().coerceAtLeast(1f)
            val h = b.height().toFloat().coerceAtLeast(1f)
            basePaint.color = CineMaxColors.background
            canvas.drawRect(b, basePaint)

            if (enableHaloGlow && !CineMaxColors.isOled && CineMaxColors.isHaloStyle) {
                val glowColor = CineMaxColors.currentAccent.primary
                val radius = max(w, h) * 0.85f
                glowPaint.shader = RadialGradient(
                    w * 0.5f,
                    0f,
                    radius,
                    intArrayOf(
                        CineMaxColors.alpha(glowColor, 0.15f),
                        CineMaxColors.alpha(glowColor, 0.06f),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(b, glowPaint)
            }
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }

    private class FrostedGlassDrawable(
        private val density: Float,
        private val cornerRadiusDp: Float,
        private val gradientColors: IntArray,
        private val borderColor: Int,
        private val borderWidthDp: Float,
        private val noiseBitmap: Bitmap?
    ) : Drawable() {
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        private val noisePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 9 }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = (borderWidthDp * density).coerceAtLeast(1f)
        }
        private val rect = RectF()
        private val strokeRect = RectF()
        private val clipPath = Path()
        private var radiusPx = 0f

        init {
            if (noiseBitmap != null && !noiseBitmap.isRecycled) {
                noisePaint.shader = BitmapShader(noiseBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            }
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            radiusPx = min(cornerRadiusDp * density, min(w, h) * 0.5f)
            rect.set(0f, 0f, w, h)
            val half = borderPaint.strokeWidth * 0.5f
            strokeRect.set(half, half, w - half, h - half)
            clipPath.reset()
            clipPath.addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW)
            bodyPaint.shader = LinearGradient(0f, 0f, 0f, h, gradientColors, null, Shader.TileMode.CLAMP)
        }

        override fun draw(canvas: Canvas) {
            val save = canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawRect(rect, bodyPaint)
            if (noisePaint.shader != null) {
                canvas.drawRect(rect, noisePaint)
            }
            canvas.restoreToCount(save)
            canvas.drawRoundRect(strokeRect, radiusPx, radiusPx, borderPaint)
        }

        override fun setAlpha(alpha: Int) {
            bodyPaint.alpha = alpha
            borderPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            bodyPaint.colorFilter = colorFilter
        }

        @Suppress("OVERRIDE_DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}

object CineMaxUiKit {

    enum class NoticeType(val badgeAr: String, val badgeFr: String, val badgeEn: String, val color: Int) {
        UPDATE("تحديث جديد", "Nouvelle mise à jour", "New Update", CineMaxColors.NoticeUpdateColor),
        MAINTENANCE("صيانة", "Maintenance", "Maintenance", CineMaxColors.NoticeMaintenanceColor),
        ALERT("تنبيه", "Alerte", "Alert", CineMaxColors.NoticeAlertColor),
        GOOD_NEWS("خبر سار", "Bonne nouvelle", "Good News", CineMaxColors.NoticeGoodNewsColor),
        ANNOUNCEMENT("إعلان", "Annonce", "Announcement", CineMaxColors.NoticeInfoColor),
        EVENT("مناسبة", "Événement", "Event", CineMaxColors.NoticeEventColor);

        fun localizedBadge(context: Context): String = when (SessionManager.getLanguage(context)) {
            "fr" -> badgeFr
            "en" -> badgeEn
            else -> badgeAr
        }
    }

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    fun dpF(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(ctx)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    fun fontRegular(ctx: Context): Typeface = AppFontManager.getRegular(ctx)
    fun fontBold(ctx: Context): Typeface = AppFontManager.getBold(ctx)

    fun clipRounded(view: View, radiusDp: Float) {
        val r = radiusDp * view.resources.displayMetrics.density
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, min(r, min(v.width, v.height) * 0.5f))
            }
        }
        view.clipToOutline = true
    }

    /**
     * Exact CineMax Floating Glass Bottom Sheet (SourceSheetSpecs: 34.dp corner radius, 12.dp horizontal margin,
     * 40x5.dp drag handle 0x33FFFFFF radius 3.dp, 20.dp padding, cinemaxGlassBar + haze_noise.webp).
     */
    fun createCineMaxBottomSheet(
        context: Context,
        cornerRadiusDp: Float = 34f,
        scrollable: Boolean = false,
        cancelable: Boolean = true,
        showHandle: Boolean = true
    ): Pair<BottomSheetDialog, LinearLayout> {
        CineMaxColors.ensureLoaded(context)
        val effectiveRadius = if (cornerRadiusDp == 32f) 34f else cornerRadiusDp
        val dialog = BottomSheetDialog(context)
        dialog.setCancelable(cancelable)
        dialog.setCanceledOnTouchOutside(cancelable)

        val outerWrapper = FrameLayout(context).apply {
            setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 12))
            layoutDirection = LocaleHelper.layoutDirection(context)
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = CineMaxGlass.glassBarDrawable(context, effectiveRadius)
            setPadding(dp(context, 20), dp(context, 14), dp(context, 20), dp(context, 20))
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        clipRounded(card, effectiveRadius)

        if (showHandle) {
            card.addView(View(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(context, 3f)
                    setColor(0x33FFFFFF)
                }
                layoutParams = LinearLayout.LayoutParams(dp(context, 40), dp(context, 5)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(context, 16)
                }
            })
        }

        val contentRoot: LinearLayout
        if (scrollable) {
            val scroll = ScrollView(context).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            contentRoot = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = LocaleHelper.layoutDirection(context)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            scroll.addView(contentRoot)
            card.addView(scroll)
        } else {
            contentRoot = card
        }

        outerWrapper.addView(card)
        dialog.setContentView(outerWrapper)
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.let { bs ->
                bs.setBackgroundColor(Color.TRANSPARENT)
                bs.elevation = 0f
                (bs.parent as? View)?.setBackgroundColor(Color.TRANSPARENT)
                runCatching {
                    BottomSheetBehavior.from(bs).apply {
                        state = BottomSheetBehavior.STATE_EXPANDED
                        skipCollapsed = true
                    }
                }
            }
            CineMaxGlass.applyDialogWindowScrim(dialog.window, context)
            AppFontManager.applyToDialog(dialog, context)
        }
        KeyboardInsetsHelper.configureBottomSheetForKeyboard(dialog, outerWrapper)
        return dialog to contentRoot
    }

    /** Exact CineMax Sheet Header (18sp Bold + 12sp TextMuted + 36dp circular frosted dark close button) */
    fun makeSheetHeader(
        context: Context,
        title: String,
        subtitle: String? = null,
        onClose: (() -> Unit)? = null
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(context, 16) }

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = title
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 18f
                typeface = fontBold(context)
            })
            if (!subtitle.isNullOrBlank()) {
                col.addView(TextView(context).apply {
                    text = subtitle
                    setTextColor(CineMaxColors.TextMuted)
                    textSize = 12f
                    typeface = fontRegular(context)
                    setPadding(0, dp(context, 2), 0, 0)
                })
            }
            addView(col)

            if (onClose != null) {
                addView(TextView(context).apply {
                    text = "✕"
                    setTextColor(CineMaxColors.TextPrimary)
                    textSize = 13.5f
                    typeface = fontBold(context)
                    gravity = Gravity.CENTER
                    background = CineMaxGlass.glassLightDrawable(context, 999f)
                    layoutParams = LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply {
                        marginStart = dp(context, 12)
                    }
                    setOnClickListener { onClose() }
                })
            }
        }
    }

    /** Exact CineMax Settings Group Section (title 13sp SemiBold TextDim + 20dp surface card + 1dp HairlineBorder) */
    fun makeSettingsSection(
        context: Context,
        title: String? = null
    ): Pair<LinearLayout, LinearLayout> {
        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(context, 14) }
        }
        if (!title.isNullOrBlank()) {
            wrapper.addView(TextView(context).apply {
                text = title
                setTextColor(CineMaxColors.TextDim)
                textSize = 13f
                typeface = fontBold(context)
                setPadding(dp(context, 6), 0, dp(context, 6), dp(context, 8))
            })
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = CineMaxGlass.surfaceCardDrawable(context, 20f)
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        clipRounded(card, 20f)
        wrapper.addView(card)
        return wrapper to card
    }

    /** Exact CineMax Settings Nav Row (36dp/10dp badge icon @ 16% fill & 28% border, 15sp Bold, 12sp TextMuted, trailing badge, ‹) */
    fun makeSettingsNavRow(
        context: Context,
        title: String,
        subtitle: String? = null,
        @DrawableRes iconRes: Int? = null,
        iconText: String? = null,
        badgeColor: Int = CineMaxColors.accentPrimary,
        trailingBadge: String? = null,
        onClick: () -> Unit
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { onClick() }

            val iconBox = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(context, 10f)
                    setColor(CineMaxColors.alpha(badgeColor, 0.16f))
                    setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.alpha(badgeColor, 0.28f))
                }
                layoutParams = LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply {
                    marginEnd = dp(context, 12)
                }
            }
            if (iconRes != null) {
                iconBox.addView(ImageView(context).apply {
                    setImageResource(iconRes)
                    setColorFilter(badgeColor)
                    layoutParams = FrameLayout.LayoutParams(dp(context, 18), dp(context, 18), Gravity.CENTER)
                })
            } else if (!iconText.isNullOrBlank()) {
                iconBox.addView(TextView(context).apply {
                    text = iconText
                    textSize = 16f
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                })
            }
            addView(iconBox)

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = title
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 15f
                typeface = fontBold(context)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            if (!subtitle.isNullOrBlank()) {
                col.addView(TextView(context).apply {
                    text = subtitle
                    setTextColor(CineMaxColors.TextMuted)
                    textSize = 12f
                    typeface = fontRegular(context)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                })
            }
            addView(col)

            if (!trailingBadge.isNullOrBlank()) {
                addView(TextView(context).apply {
                    text = trailingBadge
                    setTextColor(CineMaxColors.TextSecondary)
                    textSize = 11f
                    typeface = fontRegular(context)
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(context, 8f)
                        setColor(0x14FFFFFF)
                    }
                    setPadding(dp(context, 8), dp(context, 3), dp(context, 8), dp(context, 3))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(context, 8) }
                })
            }

            addView(TextView(context).apply {
                text = if (LocaleHelper.isRtl(context)) "‹" else "›"
                setTextColor(CineMaxColors.TextDim)
                textSize = 18f
                typeface = fontBold(context)
            })
        }
    }

    /** Exact CineMax Settings Divider (1dp 0x0FFFFFFF, 14dp horizontal padding) */
    fun makeSettingsDivider(context: Context): View = View(context).apply {
        setBackgroundColor(CineMaxColors.HairlineBorder)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1).coerceAtLeast(1)).apply {
            marginStart = dp(context, 14)
            marginEnd = dp(context, 14)
        }
    }

    /** Exact CineMax Switch styling (checkedTrack = accentPrimary, uncheckedTrack = #232327) */
    fun styleSwitch(sw: SwitchCompat) {
        val thumbStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.WHITE, CineMaxColors.TextMuted)
        )
        val trackStates = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(CineMaxColors.accentPrimary, 0xFF232327.toInt())
        )
        sw.thumbTintList = thumbStates
        sw.trackTintList = trackStates
    }

    /** Exact CineMax Settings Toggle Row (14sp SemiBold, 12sp TextMuted, SwitchCompat) */
    fun makeSettingsToggleRow(
        context: Context,
        title: String,
        subtitle: String? = null,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit
    ): LinearLayout {
        val sw = SwitchCompat(context).apply {
            isChecked = checked
            styleSwitch(this)
            setOnCheckedChangeListener { _, isChecked -> onCheckedChange(isChecked) }
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { sw.isChecked = !sw.isChecked }

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(context, 12)
                }
            }
            col.addView(TextView(context).apply {
                text = title
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 14f
                typeface = fontBold(context)
            })
            if (!subtitle.isNullOrBlank()) {
                col.addView(TextView(context).apply {
                    text = subtitle
                    setTextColor(CineMaxColors.TextMuted)
                    textSize = 12f
                    typeface = fontRegular(context)
                })
            }
            addView(col)
            addView(sw)
        }
    }

    /** Exact CineMax Option Card surface (SourceSheetSpecs: 20dp radius, neutral 0x14FFFFFF selected vs 0x0DFFFFFF unselected) */
    fun makeOptionCardDrawable(
        context: Context,
        selected: Boolean,
        cornerRadiusDp: Float = 20f
    ): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dpF(context, cornerRadiusDp)
        setColor(if (selected) CineMaxColors.SelectedCardFill else CineMaxColors.UnselectedOptionFill)
        setStroke(
            dp(context, 1).coerceAtLeast(1),
            if (selected) CineMaxColors.SelectedCardBorder else CineMaxColors.UnselectedOptionBorder
        )
    }

    /** Exact CineMax 22dp Radio Indicator (SourcePickerSheet.kt: accent circle with ✓ when selected, 1.5dp #52525B hollow ring when unselected) */
    fun makeRadioIndicator(
        context: Context,
        selected: Boolean,
        accentColor: Int = CineMaxColors.accentPrimary
    ): TextView = TextView(context).apply {
        text = if (selected) "✓" else ""
        setTextColor(Color.WHITE)
        textSize = 12f
        typeface = fontBold(context)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (selected) {
                setColor(accentColor)
            } else {
                setColor(Color.TRANSPARENT)
                setStroke(dpF(context, 1.5f).toInt().coerceAtLeast(2), CineMaxColors.RadioRingUnselected)
            }
        }
        layoutParams = LinearLayout.LayoutParams(dp(context, 22), dp(context, 22)).apply {
            marginStart = dp(context, 12)
        }
    }

    /**
     * Exact CineMax Option Row (SourcePickerSheet.kt):
     * - 20dp corner radius, 14dp inner padding, 10dp spacing
     * - Selected: 0x14FFFFFF fill + 1dp 0x1FFFFFFF hairline border (NO red box!) + 22dp accent ✓ circle
     * - Unselected: 0x0DFFFFFF fill + 1dp 0x12FFFFFF border + 22dp hollow 1.5dp #52525B circle ring ○
     */
    fun makeOptionRow(
        context: Context,
        title: String,
        subtitle: String? = null,
        selected: Boolean = false,
        @DrawableRes iconRes: Int? = null,
        accentColor: Int = CineMaxColors.accentPrimary,
        onClick: () -> Unit
    ): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14))
            background = makeOptionCardDrawable(context, selected, 20f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(context, 10) }
            setOnClickListener { onClick() }

            if (iconRes != null) {
                val iconBox = FrameLayout(context).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(context, 12f)
                        setColor(if (selected) CineMaxColors.alpha(accentColor, 0.16f) else 0x0DFFFFFF)
                        setStroke(
                            dp(context, 1).coerceAtLeast(1),
                            if (selected) CineMaxColors.alpha(accentColor, 0.35f) else 0x14FFFFFF
                        )
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)).apply {
                        marginEnd = dp(context, 12)
                    }
                }
                iconBox.addView(ImageView(context).apply {
                    setImageResource(iconRes)
                    setColorFilter(if (selected) accentColor else CineMaxColors.TextPrimary)
                    layoutParams = FrameLayout.LayoutParams(dp(context, 20), dp(context, 20), Gravity.CENTER)
                })
                addView(iconBox)
            }

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = title
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 15f
                typeface = fontBold(context)
            })
            if (!subtitle.isNullOrBlank()) {
                col.addView(TextView(context).apply {
                    text = subtitle
                    setTextColor(CineMaxColors.TextMuted)
                    textSize = 12f
                    typeface = fontRegular(context)
                    setPadding(0, dp(context, 2), 0, 0)
                })
            }
            addView(col)
            addView(makeRadioIndicator(context, selected, accentColor))
        }
    }

    /** Exact CineMax Primary / Secondary / Destructive Button (48dp height, 14dp radius) */
    fun makeButton(
        context: Context,
        label: String,
        primary: Boolean = false,
        glossy: Boolean = false,
        destructive: Boolean = false,
        heightDp: Int = 48,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            textSize = if (glossy) 15f else 14f
            typeface = fontBold(context)
            gravity = Gravity.CENTER
            setPadding(dp(context, 16), 0, dp(context, 16), 0)
            when {
                glossy -> {
                    background = CineMaxGlass.glossyCtaDrawable(context, 999f)
                    setTextColor(CineMaxColors.GlossyCtaText)
                }
                destructive -> {
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(context, 14f)
                        setColor(CineMaxColors.BadgeDangerBg)
                        setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.BadgeDangerBorder)
                    }
                    setTextColor(CineMaxColors.BadgeDangerText)
                }
                primary -> {
                    background = CineMaxGlass.accentSurfaceDrawable(context, 14f)
                    setTextColor(Color.WHITE)
                }
                else -> {
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(context, 14f)
                        setColor(CineMaxColors.OptionFill)
                        setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.OptionBorder)
                    }
                    setTextColor(CineMaxColors.TextPrimary)
                }
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, heightDp)
            )
            setOnClickListener { onClick() }
        }
    }

    /** Exact CineMax Input Field (AuthSheetSpecs: 50dp height, 14dp radius, #17171B fill, 1dp 0x1FFFFFFF border) */
    fun makeInputField(
        context: Context,
        hintText: String,
        initialValue: String = "",
        isPassword: Boolean = false,
        inputType: Int = InputType.TYPE_CLASS_TEXT
    ): EditText {
        return EditText(context).apply {
            hint = hintText
            setText(initialValue)
            setTextColor(CineMaxColors.TextPrimary)
            setHintTextColor(CineMaxColors.TextDim)
            textSize = 14f
            typeface = fontRegular(context)
            isSingleLine = true
            this.inputType = if (isPassword) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                inputType
            }
            background = GradientDrawable().apply {
                cornerRadius = dpF(context, 14f)
                setColor(CineMaxColors.SurfaceElevated)
                setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.OptionBorder)
            }
            setPadding(dp(context, 14), 0, dp(context, 14), 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 50)
            )
        }
    }

    /** Exact CineMax Segmented TabBar (AuthSheetSpecs: 44dp height, pill 0x14FFFFFF + 1dp 0x1FFFFFFF, 3dp padding) */
    fun makeSegmentedTabBar(
        context: Context,
        tabs: List<String>,
        selectedIndex: Int = 0,
        onSelected: (Int) -> Unit
    ): LinearLayout {
        var currentIdx = selectedIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
        val tabViews = mutableListOf<TextView>()
        fun updateVisuals() {
            tabViews.forEachIndexed { idx, tv ->
                val sel = idx == currentIdx
                tv.background = if (sel) CineMaxGlass.accentSurfaceDrawable(context, 999f) else null
                tv.setTextColor(if (sel) Color.WHITE else CineMaxColors.TextMuted)
                tv.typeface = if (sel) fontBold(context) else fontRegular(context)
            }
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = GradientDrawable().apply {
                cornerRadius = dpF(context, 999f)
                setColor(0x14FFFFFF)
                setStroke(dp(context, 1).coerceAtLeast(1), 0x1FFFFFFF)
            }
            setPadding(dp(context, 3), dp(context, 3), dp(context, 3), dp(context, 3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 44)
            )
            tabs.forEachIndexed { idx, label ->
                val tv = TextView(context).apply {
                    text = label
                    textSize = 13f
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, dp(context, 38), 1f)
                    setOnClickListener {
                        if (currentIdx != idx) {
                            currentIdx = idx
                            updateVisuals()
                            onSelected(idx)
                        }
                    }
                }
                tabViews.add(tv)
                addView(tv)
            }
            updateVisuals()
        }
    }

    /** Exact CineMax Confirm / Destructive Glass Dialog (AppDialogsAndSheets.kt: 24dp cinemaxGlassBar, 20dp padding) */
    fun showConfirmDialog(
        context: Context,
        title: String,
        message: String,
        confirmText: String,
        cancelText: String = tr(context, "إلغاء", "Annuler", "Cancel"),
        isDestructive: Boolean = true,
        cancelable: Boolean = true,
        onConfirm: () -> Unit,
        onCancel: () -> Unit = {}
    ): Dialog {
        CineMaxColors.ensureLoaded(context)
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(cancelable)
        dialog.setCanceledOnTouchOutside(cancelable)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = CineMaxGlass.glassBarDrawable(context, 24f)
            setPadding(dp(context, 20), dp(context, 20), dp(context, 20), dp(context, 20))
        }
        clipRounded(root, 24f)

        root.addView(TextView(context).apply {
            text = title
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 17f
            typeface = fontBold(context)
        })
        root.addView(TextView(context).apply {
            text = message
            setTextColor(CineMaxColors.TextMuted)
            textSize = 13f
            typeface = fontRegular(context)
            setLineSpacing(dpF(context, 3f), 1f)
            setPadding(0, dp(context, 6), 0, dp(context, 18))
        })

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val btnCancel = TextView(context).apply {
            text = cancelText
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 13f
            typeface = fontBold(context)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dpF(context, 12f)
                setColor(0x14FFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(context, 44), 1f).apply {
                marginEnd = dp(context, 10)
            }
            setOnClickListener {
                dialog.dismiss()
                onCancel()
            }
        }
        val btnConfirm = TextView(context).apply {
            text = confirmText
            setTextColor(if (isDestructive) 0xFFFF6B70.toInt() else Color.WHITE)
            textSize = 13f
            typeface = fontBold(context)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dpF(context, 12f)
                setColor(if (isDestructive) 0x1FE50914 else CineMaxColors.accentPrimary)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(context, 44), 1f)
            setOnClickListener {
                dialog.dismiss()
                onConfirm()
            }
        }
        btnRow.addView(btnCancel)
        btnRow.addView(btnConfirm)
        root.addView(btnRow)

        val wrap = FrameLayout(context).apply {
            setPadding(dp(context, 20), 0, dp(context, 20), 0)
            addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        dialog.setContentView(wrap)
        dialog.window?.let { w ->
            CineMaxGlass.applyDialogWindowScrim(w, context)
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.CENTER)
        }
        AppFontManager.applyToDialog(dialog, context)
        dialog.show()
        return dialog
    }

    /** Exact CineMax Permission Dialog (28dp #141416, double-ring 76/58dp icon, 18dp #1C1C1F checklist, 52dp glossy CTA) */
    fun showPermissionDialog(
        context: Context,
        title: String,
        subtitle: String,
        bullets: List<String>,
        iconEmoji: String = "🔔",
        accentColor: Int = CineMaxColors.accentPrimary,
        primaryButtonText: String = tr(context, "سماح", "Autoriser", "Allow"),
        secondaryButtonText: String = tr(context, "ليس الآن", "Pas maintenant", "Not now"),
        footerHint: String = tr(context, "يمكنك تغييره متى شئت من إعدادات الهاتف", "Modifiable à tout moment dans les réglages", "You can change this anytime in phone settings"),
        onAllow: () -> Unit,
        onDismiss: () -> Unit = {}
    ): Dialog {
        CineMaxColors.ensureLoaded(context)
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = CineMaxGlass.dialogSurfaceDrawable(context, 28f, CineMaxColors.DialogBorder)
            setPadding(dp(context, 22), dp(context, 22), dp(context, 22), dp(context, 22))
        }

        // Double-ring icon (76dp / 58dp)
        val outerRing = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(CineMaxColors.alpha(accentColor, 0.14f))
                setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.alpha(accentColor, 0.25f))
            }
            layoutParams = LinearLayout.LayoutParams(dp(context, 76), dp(context, 76))
        }
        val innerCircle = TextView(context).apply {
            text = iconEmoji
            textSize = 24f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accentColor)
            }
            layoutParams = FrameLayout.LayoutParams(dp(context, 58), dp(context, 58), Gravity.CENTER)
        }
        outerRing.addView(innerCircle)
        root.addView(outerRing)

        root.addView(TextView(context).apply {
            text = title
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 22f
            typeface = fontBold(context)
            gravity = Gravity.CENTER
            setPadding(0, dp(context, 16), 0, dp(context, 8))
        })
        root.addView(TextView(context).apply {
            text = subtitle
            setTextColor(CineMaxColors.TextMuted)
            textSize = 13f
            typeface = fontRegular(context)
            gravity = Gravity.CENTER
            setLineSpacing(dpF(context, 3f), 1f)
            setPadding(0, 0, 0, dp(context, 18))
        })

        if (bullets.isNotEmpty()) {
            val checklist = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dpF(context, 18f)
                    setColor(CineMaxColors.ChecklistCardFill)
                    setStroke(dp(context, 1).coerceAtLeast(1), 0x12FFFFFF)
                }
                setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(context, 20) }
            }
            bullets.forEachIndexed { idx, line ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { if (idx < bullets.lastIndex) bottomMargin = dp(context, 12) }
                }
                row.addView(TextView(context).apply {
                    text = "✓"
                    setTextColor(accentColor)
                    textSize = 11f
                    typeface = fontBold(context)
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(CineMaxColors.alpha(accentColor, 0.20f))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(context, 20), dp(context, 20)).apply {
                        marginEnd = dp(context, 12)
                    }
                })
                row.addView(TextView(context).apply {
                    text = line
                    setTextColor(CineMaxColors.TextPrimary)
                    textSize = 14f
                    typeface = fontRegular(context)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                checklist.addView(row)
            }
            root.addView(checklist)
        }

        // 52dp Glossy CTA pill
        root.addView(makeButton(context, primaryButtonText, glossy = true, heightDp = 52) {
            dialog.dismiss()
            onAllow()
        })

        root.addView(TextView(context).apply {
            text = secondaryButtonText
            setTextColor(CineMaxColors.TextSecondary)
            textSize = 14f
            typeface = fontBold(context)
            gravity = Gravity.CENTER
            setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 8))
            setOnClickListener {
                dialog.dismiss()
                onDismiss()
            }
        })

        if (footerHint.isNotBlank()) {
            root.addView(TextView(context).apply {
                text = footerHint
                setTextColor(CineMaxColors.TextDim)
                textSize = 11f
                typeface = fontRegular(context)
                gravity = Gravity.CENTER
            })
        }

        val wrap = FrameLayout(context).apply {
            setPadding(dp(context, 18), 0, dp(context, 18), 0)
            addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        dialog.setContentView(wrap)
        dialog.window?.let { w ->
            CineMaxGlass.applyDialogWindowScrim(w, context)
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.CENTER)
        }
        AppFontManager.applyToDialog(dialog, context)
        dialog.show()
        return dialog
    }

    /** Exact CineMax Notice / Update / Maintenance / Announcement Dialog (AppDialogsAndSheets.kt) */
    fun showNoticeDialog(
        context: Context,
        type: NoticeType,
        title: String,
        body: String,
        versionLabel: String? = null,
        isForceUpdate: Boolean = false,
        primaryActionText: String = tr(context, "فتح الرابط", "Ouvrir", "Open"),
        secondaryActionText: String = tr(context, "لاحقاً", "Plus tard", "Later"),
        onPrimaryAction: () -> Unit,
        onDismiss: () -> Unit = {}
    ): Dialog {
        CineMaxColors.ensureLoaded(context)
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(!isForceUpdate)
        dialog.setCanceledOnTouchOutside(!isForceUpdate)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = CineMaxGlass.dialogSurfaceDrawable(context, 28f, CineMaxColors.alpha(type.color, 0.35f))
            setPadding(dp(context, 22), dp(context, 22), dp(context, 22), dp(context, 22))
        }

        val badgeText = if (!versionLabel.isNullOrBlank()) {
            "${type.localizedBadge(context)} · $versionLabel"
        } else {
            type.localizedBadge(context)
        }
        root.addView(TextView(context).apply {
            text = badgeText
            setTextColor(type.color)
            textSize = 12f
            typeface = fontBold(context)
            background = GradientDrawable().apply {
                cornerRadius = dpF(context, 999f)
                setColor(CineMaxColors.alpha(type.color, 0.18f))
                setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.alpha(type.color, 0.35f))
            }
            setPadding(dp(context, 12), dp(context, 4), dp(context, 12), dp(context, 4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(context, 14) }
        })

        root.addView(TextView(context).apply {
            text = title
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 18f
            typeface = fontBold(context)
            setPadding(0, 0, 0, dp(context, 8))
        })

        root.addView(TextView(context).apply {
            text = body
            setTextColor(CineMaxColors.TextSecondary)
            textSize = 14f
            typeface = fontRegular(context)
            setLineSpacing(dpF(context, 4f), 1f)
            setPadding(0, 0, 0, dp(context, 20))
        })

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        if (!isForceUpdate) {
            btnRow.addView(TextView(context).apply {
                text = secondaryActionText
                setTextColor(CineMaxColors.TextSecondary)
                textSize = 14f
                typeface = fontBold(context)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dpF(context, 14f)
                    setColor(0x14FFFFFF)
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(context, 46), 1f).apply {
                    marginEnd = dp(context, 10)
                }
                setOnClickListener {
                    dialog.dismiss()
                    onDismiss()
                }
            })
        }
        btnRow.addView(TextView(context).apply {
            text = primaryActionText
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = fontBold(context)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dpF(context, 14f)
                setColor(type.color)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(context, 46), 1f)
            setOnClickListener {
                if (!isForceUpdate) dialog.dismiss()
                onPrimaryAction()
            }
        })
        root.addView(btnRow)

        val wrap = FrameLayout(context).apply {
            setPadding(dp(context, 18), 0, dp(context, 18), 0)
            addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        dialog.setContentView(wrap)
        dialog.window?.let { w ->
            CineMaxGlass.applyDialogWindowScrim(w, context)
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.CENTER)
        }
        AppFontManager.applyToDialog(dialog, context)
        dialog.show()
        return dialog
    }

    /** Exact CineMax Feature Tooltip / Coachmark (NotificationsAndTooltip.kt: 18dp cinemaxGlassBar + accent border) */
    fun makeFeatureTooltip(
        context: Context,
        title: String,
        description: String,
        dismissText: String = tr(context, "فهمت", "Compris", "Got it"),
        onDismiss: () -> Unit
    ): LinearLayout {
        CineMaxColors.ensureLoaded(context)
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = CineMaxGlass.glassBarDrawable(
                context,
                cornerRadiusDp = 18f,
                borderColor = CineMaxColors.alpha(CineMaxColors.accentPrimary, 0.40f)
            )
            setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14))

            addView(TextView(context).apply {
                text = "💡"
                textSize = 16f
                gravity = Gravity.CENTER
                background = CineMaxGlass.haloChipDrawable(context, 999f)
                layoutParams = LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)).apply {
                    marginEnd = dp(context, 12)
                }
            })

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(context, 10)
                }
            }
            col.addView(TextView(context).apply {
                text = title
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 14f
                typeface = fontBold(context)
            })
            col.addView(TextView(context).apply {
                text = description
                setTextColor(CineMaxColors.TextMuted)
                textSize = 12f
                typeface = fontRegular(context)
            })
            addView(col)

            addView(TextView(context).apply {
                text = dismissText
                setTextColor(Color.WHITE)
                textSize = 12f
                typeface = fontBold(context)
                background = CineMaxGlass.accentSurfaceDrawable(context, 999f)
                setPadding(dp(context, 14), dp(context, 7), dp(context, 14), dp(context, 7))
                setOnClickListener { onDismiss() }
            })
        }
    }

    /**
     * Exact CineMax AppearanceSectionCard (AppearanceCards.kt):
     * 1. Style ("الأسلوب"): "هالة" vs "صافي" with 64dp mini preview + 3dp progress bar
     * 2. Mode ("الوضع"): "داكن" vs "أسود كامل (OLED)" 14dp chips
     * 3. Accent Color ("لون الواجهة"): 3x2 grid of all 6 CineMax accents with 44dp gradient preview + 22dp circle + 3dp bar
     */
    fun buildAppearanceSectionCard(
        context: Context,
        onThemeUpdated: () -> Unit
    ): LinearLayout {
        CineMaxColors.ensureLoaded(context)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        fun rebuild() {
            container.removeAllViews()
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = CineMaxGlass.surfaceCardDrawable(context, 20f)
                setPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 16))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            clipRounded(card, 20f)

            // 1. Style Section ("الأسلوب")
            card.addView(TextView(context).apply {
                text = tr(context, "الأسلوب", "Style", "Style")
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 15f
                typeface = fontBold(context)
            })
            card.addView(TextView(context).apply {
                text = tr(context, "كم يظهر لون الواجهة في التطبيق", "Intensité de la couleur d'accent", "How much accent color appears in the app")
                setTextColor(CineMaxColors.TextMuted)
                textSize = 12f
                typeface = fontRegular(context)
                setPadding(0, dp(context, 2), 0, dp(context, 12))
            })

            val styleRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(context, 20) }
            }

            fun makeStyleCard(title: String, subtitle: String, isHaloCard: Boolean, selected: Boolean): LinearLayout {
                val accent = CineMaxColors.accentPrimary
                return LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(context, 16f)
                        setColor(CineMaxColors.UnselectedCardFill)
                        setStroke(
                            if (selected) dp(context, 2) else dp(context, 1).coerceAtLeast(1),
                            if (selected) accent else CineMaxColors.UnselectedBorderColor
                        )
                    }
                    setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 12))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (isHaloCard) marginEnd = dp(context, 10)
                    }
                    setOnClickListener {
                        CineMaxColors.isHaloStyle = isHaloCard
                        CineMaxColors.saveToPrefs(context)
                        rebuild()
                        onThemeUpdated()
                    }

                    // 64dp mini preview box with 3dp bottom progress bar
                    val preview = FrameLayout(context).apply {
                        background = if (isHaloCard) {
                            GradientDrawable(
                                GradientDrawable.Orientation.TOP_BOTTOM,
                                intArrayOf(CineMaxColors.alpha(accent, 0.28f), CineMaxColors.DarkBackground)
                            ).apply { cornerRadius = dpF(context, 10f) }
                        } else {
                            GradientDrawable().apply {
                                cornerRadius = dpF(context, 10f)
                                setColor(CineMaxColors.DarkBackground)
                            }
                        }
                        setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 64))
                    }
                    val track = FrameLayout(context).apply {
                        background = GradientDrawable().apply {
                            cornerRadius = dpF(context, 99f)
                            setColor(0x1FFFFFFF)
                        }
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(context, 3),
                            Gravity.BOTTOM
                        )
                    }
                    track.addView(View(context).apply {
                        background = GradientDrawable().apply {
                            cornerRadius = dpF(context, 99f)
                            setColor(accent)
                        }
                        layoutParams = FrameLayout.LayoutParams(dp(context, 52), dp(context, 3), Gravity.START)
                    })
                    preview.addView(track)
                    addView(preview)

                    addView(TextView(context).apply {
                        text = title
                        setTextColor(CineMaxColors.TextPrimary)
                        textSize = 14f
                        typeface = fontBold(context)
                        setPadding(0, dp(context, 10), 0, dp(context, 2))
                    })
                    addView(TextView(context).apply {
                        text = subtitle
                        setTextColor(CineMaxColors.TextMuted)
                        textSize = 11f
                        typeface = fontRegular(context)
                        setLineSpacing(dpF(context, 2f), 1f)
                    })
                }
            }

            styleRow.addView(
                makeStyleCard(
                    title = tr(context, "هالة", "Halo", "Halo"),
                    subtitle = tr(context, "اللون في المختار والعناوين والأيقونات", "Couleur sur les titres et icônes", "Color on selections, headings & icons"),
                    isHaloCard = true,
                    selected = CineMaxColors.isHaloStyle
                )
            )
            styleRow.addView(
                makeStyleCard(
                    title = tr(context, "صافي", "Épuré", "Clean"),
                    subtitle = tr(context, "هادئ: اللون في الشارات والتقدّم فقط", "Calme : badges et progression", "Calm: color on badges & progress only"),
                    isHaloCard = false,
                    selected = !CineMaxColors.isHaloStyle
                )
            )
            card.addView(styleRow)

            // 2. Mode Section ("الوضع")
            card.addView(TextView(context).apply {
                text = tr(context, "الوضع", "Mode", "Mode")
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 15f
                typeface = fontBold(context)
                setPadding(0, 0, 0, dp(context, 10))
            })

            val modeRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(context, 20) }
            }

            fun makeModeChip(label: String, oledValue: Boolean, selected: Boolean): TextView {
                return TextView(context).apply {
                    text = label
                    textSize = 13f
                    typeface = fontBold(context)
                    setTextColor(if (selected) CineMaxColors.onActiveControlColor else CineMaxColors.TextPrimary)
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(context, 14f)
                        setColor(if (selected) CineMaxColors.activeControlColor else CineMaxColors.UnselectedCardFill)
                        if (!selected) setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.UnselectedBorderColor)
                    }
                    setPadding(dp(context, 16), dp(context, 10), dp(context, 16), dp(context, 10))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { if (!oledValue) marginEnd = dp(context, 10) }
                    setOnClickListener {
                        CineMaxColors.isOled = oledValue
                        CineMaxColors.saveToPrefs(context)
                        rebuild()
                        onThemeUpdated()
                    }
                }
            }

            modeRow.addView(makeModeChip(tr(context, "داكن", "Sombre", "Dark"), false, !CineMaxColors.isOled))
            modeRow.addView(makeModeChip(tr(context, "أسود كامل (OLED)", "Noir pur (OLED)", "Pure Black (OLED)"), true, CineMaxColors.isOled))
            card.addView(modeRow)

            // 3. Accent Color Section ("لون الواجهة") — 3x2 Grid
            card.addView(TextView(context).apply {
                text = tr(context, "لون الواجهة", "Couleur d'accent", "Accent Color")
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 15f
                typeface = fontBold(context)
            })
            card.addView(TextView(context).apply {
                text = tr(context, "يتغيّر في التطبيق كله فوراً، والخلفية الداكنة تبقى كما هي", "S'applique immédiatement partout", "Updates across the app immediately")
                setTextColor(CineMaxColors.TextMuted)
                textSize = 12f
                typeface = fontRegular(context)
                setPadding(0, dp(context, 2), 0, dp(context, 12))
            })

            CineMaxColors.AllAccents.chunked(3).forEachIndexed { rowIdx, rowAccents ->
                val gridRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { if (rowIdx == 0) bottomMargin = dp(context, 10) }
                }
                rowAccents.forEachIndexed { colIdx, accent ->
                    val isSel = accent.id == CineMaxColors.currentAccent.id
                    val swatch = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        background = GradientDrawable().apply {
                            cornerRadius = dpF(context, 16f)
                            setColor(CineMaxColors.UnselectedCardFill)
                            setStroke(
                                if (isSel) dp(context, 2) else dp(context, 1).coerceAtLeast(1),
                                if (isSel) accent.primary else CineMaxColors.UnselectedBorderColor
                            )
                        }
                        setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (colIdx < 2) marginEnd = dp(context, 10)
                        }
                        setOnClickListener {
                            CineMaxColors.currentAccent = accent
                            CineMaxColors.saveToPrefs(context)
                            rebuild()
                            onThemeUpdated()
                        }

                        // 44dp gradient banner + 22dp circle
                        val banner = FrameLayout(context).apply {
                            background = GradientDrawable(
                                GradientDrawable.Orientation.LEFT_RIGHT,
                                intArrayOf(accent.dark, CineMaxColors.alpha(accent.primary, 0.45f))
                            ).apply { cornerRadius = dpF(context, 10f) }
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 44))
                        }
                        banner.addView(TextView(context).apply {
                            text = if (isSel) "✓" else "▶"
                            setTextColor(Color.WHITE)
                            textSize = 10f
                            typeface = fontBold(context)
                            gravity = Gravity.CENTER
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.OVAL
                                setColor(accent.primary)
                            }
                            layoutParams = FrameLayout.LayoutParams(dp(context, 22), dp(context, 22), Gravity.CENTER)
                        })
                        addView(banner)

                        addView(View(context).apply {
                            background = GradientDrawable().apply {
                                cornerRadius = dpF(context, 99f)
                                setColor(accent.primary)
                            }
                            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 3)).apply {
                                topMargin = dp(context, 6)
                                bottomMargin = dp(context, 6)
                            }
                        })

                        addView(TextView(context).apply {
                            text = accent.localizedName(context)
                            setTextColor(CineMaxColors.TextPrimary)
                            textSize = 12f
                            typeface = fontBold(context)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        })
                    }
                    gridRow.addView(swatch)
                }
                card.addView(gridRow)
            }

            container.addView(card)
        }

        rebuild()
        return container
    }

    /** Exact CineMax PhoneStorageCard (DownloadsExtras.kt: 20dp surface card, 6dp progress bar) */
    fun buildPhoneStorageCard(
        context: Context,
        appUsedLabel: String,
        freeSpaceLabel: String,
        usedFraction: Float,
        onClick: () -> Unit
    ): LinearLayout {
        CineMaxColors.ensureLoaded(context)
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = CineMaxGlass.surfaceCardDrawable(context, 20f)
            setPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(context, 12) }
            setOnClickListener { onClick() }

            val topRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            topRow.addView(TextView(context).apply {
                text = tr(context, "مساحة الهاتف", "Stockage du téléphone", "Phone Storage")
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 15f
                typeface = fontBold(context)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            topRow.addView(TextView(context).apply {
                text = freeSpaceLabel
                setTextColor(CineMaxColors.TextMuted)
                textSize = 12f
                typeface = fontRegular(context)
            })
            addView(topRow)

            // 6dp progress bar
            val track = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(context, 99f)
                    setColor(0x1FFFFFFF)
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 6)).apply {
                    topMargin = dp(context, 10)
                    bottomMargin = dp(context, 8)
                }
            }
            clipRounded(track, 99f)
            val fill = View(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(context, 99f)
                    setColor(CineMaxColors.accentPrimary)
                }
                layoutParams = FrameLayout.LayoutParams(0, dp(context, 6))
            }
            track.addView(fill)
            track.post {
                val w = track.width
                if (w > 0) {
                    fill.layoutParams = FrameLayout.LayoutParams(
                        (w * usedFraction.coerceIn(0.03f, 1f)).toInt(),
                        dp(context, 6)
                    )
                }
            }
            addView(track)

            addView(TextView(context).apply {
                text = appUsedLabel
                setTextColor(CineMaxColors.TextDim)
                textSize = 12f
                typeface = fontRegular(context)
            })
        }
    }

    /** Exact CineMax SmartDownloadsCard (DownloadsExtras.kt: 20dp surface card, 40dp haloChip ⚡, status badge, Manage) */
    fun buildSmartDownloadsCard(
        context: Context,
        enabledCount: Int,
        summaryText: String,
        onManageClick: () -> Unit
    ): LinearLayout {
        CineMaxColors.ensureLoaded(context)
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = CineMaxGlass.surfaceCardDrawable(context, 20f)
            setPadding(dp(context, 16), dp(context, 16), dp(context, 16), dp(context, 16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(context, 14) }
            setOnClickListener { onManageClick() }

            addView(TextView(context).apply {
                text = "⚡"
                textSize = 18f
                gravity = Gravity.CENTER
                background = CineMaxGlass.haloChipDrawable(context, 12f)
                layoutParams = LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)).apply {
                    marginEnd = dp(context, 12)
                }
            })

            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(context, 8)
                }
            }
            val titleRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            titleRow.addView(TextView(context).apply {
                text = tr(context, "التحميل الذكي", "Téléchargements intelligents", "Smart Downloads")
                setTextColor(CineMaxColors.TextPrimary)
                textSize = 15f
                typeface = fontBold(context)
            })
            titleRow.addView(TextView(context).apply {
                text = if (enabledCount > 0) {
                    tr(context, "مفعّل ($enabledCount)", "Actif ($enabledCount)", "On ($enabledCount)")
                } else {
                    tr(context, "متوقف", "Désactivé", "Off")
                }
                setTextColor(if (enabledCount > 0) CineMaxColors.SuccessGreen else CineMaxColors.TextMuted)
                textSize = 11f
                typeface = fontBold(context)
                background = GradientDrawable().apply {
                    cornerRadius = dpF(context, 99f)
                    setColor(if (enabledCount > 0) CineMaxColors.alpha(CineMaxColors.SuccessGreen, 0.16f) else 0x14FFFFFF)
                }
                setPadding(dp(context, 8), dp(context, 2), dp(context, 8), dp(context, 2))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(context, 8) }
            })
            col.addView(titleRow)
            col.addView(TextView(context).apply {
                text = summaryText
                setTextColor(CineMaxColors.TextMuted)
                textSize = 12f
                typeface = fontRegular(context)
                setPadding(0, dp(context, 2), 0, 0)
            })
            addView(col)

            addView(TextView(context).apply {
                text = tr(context, "إدارة", "Gérer", "Manage")
                setTextColor(CineMaxColors.haloOrTextPrimary)
                textSize = 13f
                typeface = fontBold(context)
            })
        }
    }

    /** Exact CineMax DownloadsSettingsBottomSheet (DownloadsExtras.kt + cmx_dl prefs) */
    fun showDownloadsSettingsBottomSheet(
        context: Context,
        onSaved: () -> Unit = {}
    ): BottomSheetDialog {
        val prefs = context.getSharedPreferences("cmx_dl", Context.MODE_PRIVATE)
        var wifiOnly = prefs.getBoolean("wifi_only", true)
        var parallelCount = prefs.getInt("par", 2).coerceIn(1, 3)
        var defaultQuality = prefs.getString("dq", "auto") ?: "auto"
        var dlArSubs = prefs.getBoolean("subs", true)
        var dlEnSubs = prefs.getBoolean("subs_en", false)
        var saveToGallery = prefs.getString("dest", "app") == "gallery"
        var autoNext = prefs.getBoolean("next", true)
        var deleteWatched = prefs.getBoolean("delw", false)
        var nightOnly = prefs.getBoolean("night", false)
        var watchWhileDl = prefs.getBoolean("stream", true)

        fun persist() {
            prefs.edit()
                .putBoolean("wifi_only", wifiOnly)
                .putInt("par", parallelCount)
                .putString("dq", defaultQuality)
                .putBoolean("subs", dlArSubs)
                .putBoolean("subs_en", dlEnSubs)
                .putString("dest", if (saveToGallery) "gallery" else "app")
                .putBoolean("next", autoNext)
                .putBoolean("delw", deleteWatched)
                .putBoolean("night", nightOnly)
                .putBoolean("stream", watchWhileDl)
                .apply()
        }

        val (sheet, root) = createCineMaxBottomSheet(context, cornerRadiusDp = 32f, scrollable = true)
        root.addView(
            makeSheetHeader(
                context,
                title = tr(context, "إعدادات التحميلات", "Paramètres de téléchargement", "Download Settings"),
                onClose = { sheet.dismiss() }
            )
        )

        // Section 1: الشبكة
        val (netWrap, netCard) = makeSettingsSection(context, tr(context, "الشبكة", "Réseau", "Network"))
        netCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "التحميل عبر Wi-Fi فقط", "Télécharger en Wi-Fi uniquement", "Download on Wi-Fi only"),
            checked = wifiOnly
        ) { wifiOnly = it; persist() })
        netCard.addView(makeSettingsDivider(context))

        val parBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14))
        }
        parBox.addView(TextView(context).apply {
            text = tr(context, "عدد التحميلات في نفس الوقت", "Téléchargements simultanés", "Simultaneous downloads")
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 14f
            typeface = fontBold(context)
            setPadding(0, 0, 0, dp(context, 8))
        })
        val parRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val parChips = mutableListOf<TextView>()
        fun refreshPar() {
            parChips.forEachIndexed { idx, tv ->
                val sel = (idx + 1) == parallelCount
                tv.background = if (sel) CineMaxGlass.accentSurfaceDrawable(context, 12f) else GradientDrawable().apply {
                    cornerRadius = dpF(context, 12f)
                    setColor(CineMaxColors.OptionFill)
                    setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.OptionBorder)
                }
                tv.setTextColor(if (sel) Color.WHITE else CineMaxColors.TextSecondary)
            }
        }
        listOf(1, 2, 3).forEach { cnt ->
            val chip = TextView(context).apply {
                text = "$cnt"
                textSize = 14f
                typeface = fontBold(context)
                gravity = Gravity.CENTER
                setPadding(0, dp(context, 8), 0, dp(context, 8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (cnt < 3) marginEnd = dp(context, 8)
                }
                setOnClickListener {
                    parallelCount = cnt
                    persist()
                    refreshPar()
                }
            }
            parChips.add(chip)
            parRow.addView(chip)
        }
        refreshPar()
        parBox.addView(parRow)
        netCard.addView(parBox)
        root.addView(netWrap)

        // Section 2: الجودة والترجمة
        val (qualWrap, qualCard) = makeSettingsSection(context, tr(context, "الجودة والترجمة", "Qualité et sous-titres", "Quality & Subtitles"))
        val qualBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14))
        }
        qualBox.addView(TextView(context).apply {
            text = tr(context, "الجودة الافتراضية", "Qualité par défaut", "Default Quality")
            setTextColor(CineMaxColors.TextPrimary)
            textSize = 14f
            typeface = fontBold(context)
            setPadding(0, 0, 0, dp(context, 8))
        })
        val qualOptions = listOf(
            "auto" to tr(context, "تلقائي", "Auto", "Auto"),
            "1080p" to "1080p",
            "720p" to "720p",
            "480p" to "480p"
        )
        val qualRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val qualChips = mutableListOf<Pair<String, TextView>>()
        fun refreshQual() {
            qualChips.forEach { (key, tv) ->
                val sel = key == defaultQuality
                tv.background = if (sel) CineMaxGlass.accentSurfaceDrawable(context, 12f) else GradientDrawable().apply {
                    cornerRadius = dpF(context, 12f)
                    setColor(CineMaxColors.OptionFill)
                    setStroke(dp(context, 1).coerceAtLeast(1), CineMaxColors.OptionBorder)
                }
                tv.setTextColor(if (sel) Color.WHITE else CineMaxColors.TextSecondary)
            }
        }
        qualOptions.forEachIndexed { idx, (key, label) ->
            val tv = TextView(context).apply {
                text = label
                textSize = 12.5f
                typeface = fontBold(context)
                gravity = Gravity.CENTER
                setPadding(dp(context, 6), dp(context, 8), dp(context, 6), dp(context, 8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < qualOptions.lastIndex) marginEnd = dp(context, 6)
                }
                setOnClickListener {
                    defaultQuality = key
                    persist()
                    refreshQual()
                }
            }
            qualChips.add(key to tv)
            qualRow.addView(tv)
        }
        refreshQual()
        qualBox.addView(qualRow)
        qualCard.addView(qualBox)
        qualCard.addView(makeSettingsDivider(context))
        qualCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "تحميل الترجمة العربية", "Télécharger sous-titres arabes", "Download Arabic subtitles"),
            checked = dlArSubs
        ) { dlArSubs = it; persist() })
        qualCard.addView(makeSettingsDivider(context))
        qualCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "تحميل الترجمة الإنجليزية", "Télécharger sous-titres anglais", "Download English subtitles"),
            checked = dlEnSubs
        ) { dlEnSubs = it; persist() })
        root.addView(qualWrap)

        // Section 3: التخزين
        val (storWrap, storCard) = makeSettingsSection(context, tr(context, "التخزين", "Stockage", "Storage"))
        storCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "حفظ نسخة في الاستوديو", "Enregistrer une copie dans la galerie", "Save a copy to Gallery"),
            subtitle = tr(context, "تبقى في التطبيق أيضاً", "Reste aussi dans l'application", "Also stays inside the app"),
            checked = saveToGallery
        ) { saveToGallery = it; persist() })
        root.addView(storWrap)

        // Section 4: التحميل الذكي
        val (smartWrap, smartCard) = makeSettingsSection(context, tr(context, "التحميل الذكي", "Téléchargements intelligents", "Smart Downloads"))
        smartCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "تحميل الحلقة التالية", "Télécharger l'épisode suivant", "Download next episode"),
            subtitle = tr(context, "حين تنهي حلقة محمّلة تبدأ التالية بالتحميل تلقائياً", "Lance le suivant après visionnage", "Auto-downloads next episode when finished"),
            checked = autoNext
        ) { autoNext = it; persist() })
        smartCard.addView(makeSettingsDivider(context))
        smartCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "حذف ما شاهدته", "Supprimer les épisodes vus", "Delete watched downloads"),
            subtitle = tr(context, "تُحذف الحلقة المحمّلة بعد أن تنهيها لتوفير المساحة", "Libère de l'espace automatiquement", "Removes finished downloads to free space"),
            checked = deleteWatched
        ) { deleteWatched = it; persist() })
        smartCard.addView(makeSettingsDivider(context))
        smartCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "التحميل ليلاً", "Télécharger la nuit", "Download at night only"),
            checked = nightOnly
        ) { nightOnly = it; persist() })
        smartCard.addView(makeSettingsDivider(context))
        smartCard.addView(makeSettingsToggleRow(
            context,
            title = tr(context, "المشاهدة أثناء التحميل", "Regarder pendant le téléchargement", "Watch while downloading"),
            checked = watchWhileDl
        ) { watchWhileDl = it; persist() })
        root.addView(smartWrap)

        // Done CTA ("تم")
        root.addView(makeButton(context, tr(context, "تم", "Terminé", "Done"), primary = true, heightDp = 48) {
            persist()
            sheet.dismiss()
            onSaved()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).topMargin = dp(context, 4)
        })

        sheet.show()
        return sheet
    }
}
