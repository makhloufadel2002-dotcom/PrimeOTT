package com.primeott.app.design.cinemax

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import java.util.concurrent.CopyOnWriteArrayList

data class CineMaxAccent(
    val id: Int,
    val nameAr: String,
    val nameEn: String,
    val nameFr: String,
    val primary: Color,
    val bright: Color,
    val light: Color,
    val dark: Color,
    val haloTint: Color,
    val gradient: List<Color>,
) {
    fun localizedName(context: Context): String = when (SessionManager.getLanguage(context)) {
        "fr" -> nameFr
        "en" -> nameEn
        else -> nameAr
    }

    val name: String get() = nameAr
}

object CineMaxColors {

    private const val PREF_LOOK = "cmx_look"
    private const val KEY_OLED = "oled"
    private const val KEY_HALO = "halo"
    private const val KEY_ACC = "acc"
    private const val KEY_BAR_STYLE = "bottom_bar_style"

    // -------------------------------------------------------------------------
    // 1. Six Built-in Theme Presets (CineMax Design System)
    // -------------------------------------------------------------------------
    val Cinematic = CineMaxAccent(
        id = 0,
        nameAr = "سينمائي",
        nameEn = "Cinematic",
        nameFr = "Cinéma",
        primary = Color(0xFFE50914),
        bright = Color(0xFFF2232C),
        light = Color(0xFFFF6B70),
        dark = Color(0xFF8B0A12),
        haloTint = Color(0xFFFFFFFF),
        gradient = listOf(Color(0xFFFFB547), Color(0xFFFF5A36), Color(0xFFF2232C)),
    )

    val BlueNight = CineMaxAccent(
        id = 1,
        nameAr = "ليل أزرق",
        nameEn = "Blue Night",
        nameFr = "Nuit Bleue",
        primary = Color(0xFF38A3FF),
        bright = Color(0xFF38A3FF),
        light = Color(0xFF86C6FF),
        dark = Color(0xFF14508A),
        haloTint = Color(0xFF04101F),
        gradient = listOf(Color(0xFF86C6FF), Color(0xFF38A3FF)),
    )

    val RoyalPurple = CineMaxAccent(
        id = 2,
        nameAr = "بنفسجي ملكي",
        nameEn = "Royal Purple",
        nameFr = "Violet Royal",
        primary = Color(0xFFA07BFF),
        bright = Color(0xFFA07BFF),
        light = Color(0xFFC4ADFF),
        dark = Color(0xFF4C2FA0),
        haloTint = Color(0xFF140A28),
        gradient = listOf(Color(0xFFC4ADFF), Color(0xFFA07BFF)),
    )

    val Emerald = CineMaxAccent(
        id = 3,
        nameAr = "زمردي",
        nameEn = "Emerald",
        nameFr = "Émeraude",
        primary = Color(0xFF2FCB97),
        bright = Color(0xFF2FCB97),
        light = Color(0xFF82E4C4),
        dark = Color(0xFF0F6148),
        haloTint = Color(0xFF04140E),
        gradient = listOf(Color(0xFF82E4C4), Color(0xFF2FCB97)),
    )

    val LuxuryGold = CineMaxAccent(
        id = 4,
        nameAr = "ذهبي فاخر",
        nameEn = "Luxury Gold",
        nameFr = "Or Royal",
        primary = Color(0xFFE7B04B),
        bright = Color(0xFFE7B04B),
        light = Color(0xFFF4D08B),
        dark = Color(0xFF7A5514),
        haloTint = Color(0xFF1C1204),
        gradient = listOf(Color(0xFFF4D08B), Color(0xFFE7B04B)),
    )

    val SunsetPink = CineMaxAccent(
        id = 5,
        nameAr = "وردي غروب",
        nameEn = "Sunset Pink",
        nameFr = "Rose Crépuscule",
        primary = Color(0xFFFF5C8A),
        bright = Color(0xFFFF5C8A),
        light = Color(0xFFFF9AB7),
        dark = Color(0xFF8E2348),
        haloTint = Color(0xFF22040F),
        gradient = listOf(Color(0xFFFF9AB7), Color(0xFFFF5C8A)),
    )

    val AllAccents: List<CineMaxAccent> = listOf(
        Cinematic,
        BlueNight,
        RoyalPurple,
        Emerald,
        LuxuryGold,
        SunsetPink,
    )

    // -------------------------------------------------------------------------
    // 2. Fixed Palette Tokens (Cohesive Dark #0B0B0D / #141418)
    // -------------------------------------------------------------------------
    val DarkBackground = Color(0xFF0B0B0D)
    val OledBackground = Color(0xFF000000)

    val DarkSurface = Color(0xFF121215)
    val OledSurface = Color(0xFF0B0B0C)
    val SheetSurface = Color(0xFF141418)
    val SheetScrim = Color(0xCC0B0B0D)
    val SurfaceElevated = Color(0xFF17171B)
    val CardInnerFill = Color(0xFF1C1C21)

    val HairlineBorder = Color(0x14FFFFFF)
    val SubtleBorder = Color(0x1FFFFFFF)
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFD4D4D8)
    val TextMuted = Color(0xFFA1A1AA)
    val TextDim = Color(0xFF71717A)

    val SuccessGreen = Color(0xFF22C55E)
    val IosSwitchGreen = Color(0xFF22C55E)
    val IosSwitchOffTrack = Color(0xFF2C2C32)
    val RatingAmber = Color(0xFFFBBF24)
    val DangerRed = Color(0xFFEF4444)
    val DangerBg = Color(0x1FDC2626)
    val DangerBorder = Color(0x4DDC2626)
    val DangerText = Color(0xFFFCA5A5)

    val GlossyCtaGradient = listOf(Color(0xFFFFFFFF), Color(0xFFFCE7F3), Color(0xFFE0ECFF))
    val GlossyCtaText = Color(0xFF0B0B0D)

    // -------------------------------------------------------------------------
    // 3. Reactive Theme State (Syncs Compose & XML instantaneously)
    // -------------------------------------------------------------------------
    var isOled: Boolean by mutableStateOf(false)
    var isHaloStyle: Boolean by mutableStateOf(true)
    var currentAccent: CineMaxAccent by mutableStateOf(Cinematic)
    /** Bottom navigation style 1..19 (Style #2 = CineMax FloatingGlassBottomBar via ComposeView) */
    var bottomBarStyle: Int by mutableIntStateOf(2)

    private val xmlListeners = CopyOnWriteArrayList<() -> Unit>()

    fun addThemeListener(listener: () -> Unit) {
        if (!xmlListeners.contains(listener)) xmlListeners.add(listener)
    }

    fun removeThemeListener(listener: () -> Unit) {
        xmlListeners.remove(listener)
    }

    private fun notifyListeners() {
        xmlListeners.forEach { runCatching { it.invoke() } }
    }

    fun loadFromPrefs(context: Context) {
        val prefs = context.getSharedPreferences(PREF_LOOK, Context.MODE_PRIVATE)
        isOled = prefs.getBoolean(KEY_OLED, false)
        isHaloStyle = prefs.getBoolean(KEY_HALO, true)
        val idx = prefs.getInt(KEY_ACC, 0)
        currentAccent = AllAccents.getOrElse(idx) { Cinematic }
        bottomBarStyle = prefs.getInt(KEY_BAR_STYLE, 2).coerceIn(1, 19)
    }

    fun saveToPrefs(context: Context) {
        val idx = AllAccents.indexOf(currentAccent).coerceAtLeast(0)
        context.getSharedPreferences(PREF_LOOK, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_OLED, isOled)
            .putBoolean(KEY_HALO, isHaloStyle)
            .putInt(KEY_ACC, idx)
            .putInt(KEY_BAR_STYLE, bottomBarStyle.coerceIn(1, 19))
            .apply()
        notifyListeners()
    }

    fun setAccent(context: Context, accent: CineMaxAccent) {
        currentAccent = accent
        saveToPrefs(context)
    }

    fun setOled(context: Context, oled: Boolean) {
        isOled = oled
        saveToPrefs(context)
    }

    fun setHaloStyle(context: Context, halo: Boolean) {
        isHaloStyle = halo
        saveToPrefs(context)
    }

    fun setBottomBarStyle(context: Context, styleNumber: Int) {
        bottomBarStyle = styleNumber.coerceIn(1, 19)
        saveToPrefs(context)
    }

    // -------------------------------------------------------------------------
    // 4. Dynamic Resolvers
    // -------------------------------------------------------------------------
    val background: Color
        get() = if (isOled) OledBackground else DarkBackground

    val surface: Color
        get() = if (isOled) OledSurface else DarkSurface

    val accentPrimary: Color
        get() = currentAccent.primary

    val accentBright: Color
        get() = currentAccent.bright

    val accentLight: Color
        get() = currentAccent.light

    val accentSoftTint: Color
        get() = if (currentAccent == Cinematic) Color(0xFFFCA5A5) else currentAccent.light

    val haloOrTextPrimary: Color
        get() = if (isHaloStyle) currentAccent.light else TextPrimary

    val haloOrTextMuted: Color
        get() = if (isHaloStyle) currentAccent.light else TextMuted

    val onAccentOrWhite: Color
        get() = if (isHaloStyle) currentAccent.haloTint else Color.White

    val activeControlColor: Color
        get() = if (isHaloStyle) currentAccent.primary else TextPrimary

    val onActiveControlColor: Color
        get() = if (isHaloStyle) currentAccent.haloTint else DarkBackground

    val badgeGradient: List<Color>
        get() = if (currentAccent == Cinematic) {
            listOf(currentAccent.primary, Color(0xFFF59E0B))
        } else {
            listOf(currentAccent.primary, currentAccent.light)
        }

    // XML Int color helpers for hybrid interoperability
    val accentPrimaryArgb: Int get() = accentPrimary.toArgb()
    val accentLightArgb: Int get() = accentLight.toArgb()
    val backgroundArgb: Int get() = background.toArgb()
    val surfaceArgb: Int get() = surface.toArgb()
}

object CineMaxGlassTokens {
    val GlassBarGradient = listOf(Color(0xE025252B), Color(0xEB121216))
    val GlassBarBorder = Color(0x26FFFFFF)

    val SheetOpaqueGradient = listOf(Color(0xFF17171C), Color(0xFF111115))
    val SheetBorder = Color(0x24FFFFFF)

    val GlassLightGradient = listOf(Color(0x2BFFFFFF), Color(0x0FFFFFFF), Color(0x18FFFFFF))
    val GlassLightBorder = Color(0x26FFFFFF)

    val GlassStrongGradient = listOf(Color(0x36FFFFFF), Color(0x14FFFFFF), Color(0x1EFFFFFF))
    val GlassStrongBorder = Color(0x30FFFFFF)

    val ChipCleanFill = Color(0x16FFFFFF)
    val ChipHaloBaseFill = Color(0x14FFFFFF)
    const val ChipHaloAccentAlpha = 0.14f
    const val ChipHaloBorderAlpha = 0.26f

    const val AccentGradientDarkenFraction = 0.16f
    val AccentCardBorder = Color(0x24FFFFFF)
}

fun Modifier.cinemaxGlassBar(shape: Shape = RoundedCornerShape(32.dp)): Modifier =
    this
        .background(
            brush = Brush.verticalGradient(CineMaxGlassTokens.GlassBarGradient),
            shape = shape,
        )
        .border(
            width = 1.dp,
            color = CineMaxGlassTokens.GlassBarBorder,
            shape = shape,
        )

fun Modifier.cinemaxSheetSurface(shape: Shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)): Modifier =
    this
        .background(
            brush = Brush.verticalGradient(CineMaxGlassTokens.SheetOpaqueGradient),
            shape = shape,
        )
        .border(
            width = 1.dp,
            color = CineMaxGlassTokens.SheetBorder,
            shape = shape,
        )

fun Modifier.cinemaxGlassLight(shape: Shape = RoundedCornerShape(16.dp)): Modifier =
    this
        .background(
            brush = Brush.verticalGradient(CineMaxGlassTokens.GlassLightGradient),
            shape = shape,
        )
        .border(
            width = 1.dp,
            color = CineMaxGlassTokens.GlassLightBorder,
            shape = shape,
        )

fun Modifier.cinemaxGlassStrong(shape: Shape = RoundedCornerShape(26.dp)): Modifier =
    this
        .background(
            brush = Brush.verticalGradient(CineMaxGlassTokens.GlassStrongGradient),
            shape = shape,
        )
        .border(
            width = 1.dp,
            color = CineMaxGlassTokens.GlassStrongBorder,
            shape = shape,
        )

fun Modifier.cinemaxHaloChip(shape: Shape = RoundedCornerShape(50)): Modifier {
    if (!CineMaxColors.isHaloStyle) {
        return this.background(CineMaxGlassTokens.ChipCleanFill, shape)
    }
    val accent = CineMaxColors.currentAccent
    return this
        .background(CineMaxGlassTokens.ChipHaloBaseFill, shape)
        .background(accent.primary.copy(alpha = CineMaxGlassTokens.ChipHaloAccentAlpha), shape)
        .border(1.dp, accent.light.copy(alpha = CineMaxGlassTokens.ChipHaloBorderAlpha), shape)
}

fun Modifier.cinemaxAccentSurface(shape: Shape = RoundedCornerShape(16.dp)): Modifier {
    if (!CineMaxColors.isHaloStyle) {
        return this.cinemaxGlassStrong(shape)
    }
    val start = CineMaxColors.currentAccent.primary
    val end = lerp(start, Color.Black, CineMaxGlassTokens.AccentGradientDarkenFraction)
    return this
        .background(Brush.verticalGradient(listOf(start, end)), shape)
        .border(1.dp, CineMaxGlassTokens.AccentCardBorder, shape)
}

fun Modifier.cinemaxScreenBackground(enableHaloGlow: Boolean = true): Modifier {
    val base = this.background(CineMaxColors.background)
    if (!enableHaloGlow || CineMaxColors.isOled || !CineMaxColors.isHaloStyle) {
        return base
    }
    val glowColor = CineMaxColors.currentAccent.primary
    return base.drawBehind {
        val radius = maxOf(size.width, size.height) * 0.85f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.16f),
                    glowColor.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.5f, 0f),
                radius = radius,
            ),
        )
    }
}

val CineMaxFontFamily: FontFamily = FontFamily(
    Font(R.font.ibm_plex_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_arabic_regular, FontWeight.Medium),
    Font(R.font.ibm_plex_arabic_bold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_arabic_bold, FontWeight.Bold),
)

fun buildCineMaxTypography(): Typography {
    val base = TextStyle(
        fontFamily = CineMaxFontFamily,
        color = CineMaxColors.TextPrimary,
    )
    return Typography(
        headlineMedium = base.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
        titleLarge = base.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
        titleMedium = base.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
        bodyLarge = base.copy(fontSize = 14.sp, fontWeight = FontWeight.Normal),
        bodyMedium = base.copy(fontSize = 13.sp, fontWeight = FontWeight.Normal),
        bodySmall = base.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            color = CineMaxColors.TextMuted,
        ),
        labelSmall = base.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun CineMaxTheme(
    forceRtl: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isRtl = forceRtl ?: (SessionManager.getLanguage(context) == "ar")
    val direction = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val colorScheme = darkColorScheme(
        primary = CineMaxColors.accentPrimary,
        onPrimary = CineMaxColors.onAccentOrWhite,
        background = CineMaxColors.background,
        onBackground = CineMaxColors.TextPrimary,
        surface = CineMaxColors.surface,
        onSurface = CineMaxColors.TextPrimary,
        surfaceVariant = CineMaxColors.SurfaceElevated,
        onSurfaceVariant = CineMaxColors.TextMuted,
        outline = CineMaxColors.HairlineBorder,
    )

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildCineMaxTypography(),
            content = content,
        )
    }
}
