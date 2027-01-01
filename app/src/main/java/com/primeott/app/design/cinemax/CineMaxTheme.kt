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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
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
import com.primeott.app.presentation.common.CineMaxColors as XmlCineMaxColors

/**
 * Jetpack Compose literal port of CineMaxDesignSystem/theme/
 * (CineMaxColors.kt, CineMaxGlass.kt, CineMaxTypography.kt)
 * synced bidirectionally with XML CineMaxColors & SharedPreferences("cmx_look")
 * so theme changes (6 presets + Dark/OLED + Halo/Clean) update EVERY Compose AND XML screen instantaneously.
 */
data class CineMaxComposeAccent(
    val id: Int,
    val nameAr: String,
    val nameFr: String,
    val nameEn: String,
    val primary: Color,
    val bright: Color,
    val light: Color,
    val dark: Color,
    val haloTint: Color,
    val gradient: List<Color>,
) {
    fun localizedName(lang: String): String = when (lang) {
        "fr" -> nameFr
        "en" -> nameEn
        else -> nameAr
    }
}

object CineMaxComposeColors {

    val Cinematic = CineMaxComposeAccent(
        id = 0,
        nameAr = "سينمائي",
        nameFr = "Cinématique",
        nameEn = "Cinematic",
        primary = Color(0xFFE50914),
        bright = Color(0xFFF2232C),
        light = Color(0xFFFF6B70),
        dark = Color(0xFF8B0A12),
        haloTint = Color(0xFFFFFFFF),
        gradient = listOf(Color(0xFFFFB547), Color(0xFFFF5A36), Color(0xFFF2232C)),
    )

    val BlueNight = CineMaxComposeAccent(
        id = 1,
        nameAr = "ليل أزرق",
        nameFr = "Nuit Bleue",
        nameEn = "Blue Night",
        primary = Color(0xFF38A3FF),
        bright = Color(0xFF38A3FF),
        light = Color(0xFF86C6FF),
        dark = Color(0xFF14508A),
        haloTint = Color(0xFF04101F),
        gradient = listOf(Color(0xFF86C6FF), Color(0xFF38A3FF)),
    )

    val RoyalPurple = CineMaxComposeAccent(
        id = 2,
        nameAr = "بنفسجي ملكي",
        nameFr = "Violet Royal",
        nameEn = "Royal Purple",
        primary = Color(0xFFA07BFF),
        bright = Color(0xFFA07BFF),
        light = Color(0xFFC4ADFF),
        dark = Color(0xFF4C2FA0),
        haloTint = Color(0xFF140A28),
        gradient = listOf(Color(0xFFC4ADFF), Color(0xFFA07BFF)),
    )

    val Emerald = CineMaxComposeAccent(
        id = 3,
        nameAr = "زمردي",
        nameFr = "Émeraude",
        nameEn = "Emerald",
        primary = Color(0xFF2FCB97),
        bright = Color(0xFF2FCB97),
        light = Color(0xFF82E4C4),
        dark = Color(0xFF0F6148),
        haloTint = Color(0xFF04140E),
        gradient = listOf(Color(0xFF82E4C4), Color(0xFF2FCB97)),
    )

    val LuxuryGold = CineMaxComposeAccent(
        id = 4,
        nameAr = "ذهبي فاخر",
        nameFr = "Or Luxe",
        nameEn = "Luxury Gold",
        primary = Color(0xFFE7B04B),
        bright = Color(0xFFE7B04B),
        light = Color(0xFFF4D08B),
        dark = Color(0xFF7A5514),
        haloTint = Color(0xFF1C1204),
        gradient = listOf(Color(0xFFF4D08B), Color(0xFFE7B04B)),
    )

    val SunsetPink = CineMaxComposeAccent(
        id = 5,
        nameAr = "وردي غروب",
        nameFr = "Rose Coucher",
        nameEn = "Sunset Pink",
        primary = Color(0xFFFF5C8A),
        bright = Color(0xFFFF5C8A),
        light = Color(0xFFFF9AB7),
        dark = Color(0xFF8E2348),
        haloTint = Color(0xFF22040F),
        gradient = listOf(Color(0xFFFF9AB7), Color(0xFFFF5C8A)),
    )

    val AllAccents: List<CineMaxComposeAccent> = listOf(
        Cinematic,
        BlueNight,
        RoyalPurple,
        Emerald,
        LuxuryGold,
        SunsetPink,
    )

    // Fixed Palette Tokens
    val DarkBackground = Color(0xFF0B0B0D)
    val OledBackground = Color(0xFF000000)

    val DarkSurface = Color(0xFF121215)
    val OledSurface = Color(0xFF0B0B0C)
    val DarkSheetSurface = Color(0xFF141418)
    val SurfaceElevated = Color(0xFF17171B)

    val HairlineBorder = Color(0x14FFFFFF)
    val TextPrimary = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFD4D4D8)
    val TextMuted = Color(0xFFA1A1AA)
    val TextDim = Color(0xFF71717A)

    val SuccessGreen = Color(0xFF22C55E)
    val RatingAmber = Color(0xFFFBBF24)
    val CinemanaRed = Color(0xFFE50914)
    val CeeGreen = Color(0xFF22C55E)
    val SpeedGood = Color(0xFF4ADE80)
    val SpeedMid = Color(0xFFFBBF24)
    val SpeedBad = Color(0xFFF87171)

    // Glossy White CTA Gradient (Sticky Done / Primary Auth / Allow)
    val GlossyWhiteGradient = listOf(Color(0xFFFFFFFF), Color(0xFFFCE7F3), Color(0xFFE0ECFF))
    val GlossyWhiteText = Color(0xFF0B0B0D)

    // Reactive Compose State
    var isOled: Boolean by mutableStateOf(false)
    var isHaloStyle: Boolean by mutableStateOf(true)
    var currentAccent: CineMaxComposeAccent by mutableStateOf(Cinematic)

    fun ensureLoaded(context: Context) {
        syncFromXmlState(context)
    }

    fun syncFromXmlState(context: Context? = null) {
        if (context != null) {
            XmlCineMaxColors.loadFromPrefs(context)
        }
        isOled = XmlCineMaxColors.isOled
        isHaloStyle = XmlCineMaxColors.isHaloStyle
        val idx = XmlCineMaxColors.AllAccents.indexOf(XmlCineMaxColors.currentAccent).coerceIn(0, AllAccents.lastIndex)
        currentAccent = AllAccents[idx]
    }

    fun updateOled(context: Context, oled: Boolean) {
        isOled = oled
        XmlCineMaxColors.isOled = oled
        XmlCineMaxColors.saveToPrefs(context)
    }

    fun updateHalo(context: Context, halo: Boolean) {
        isHaloStyle = halo
        XmlCineMaxColors.isHaloStyle = halo
        XmlCineMaxColors.saveToPrefs(context)
    }

    fun updateAccent(context: Context, accent: CineMaxComposeAccent) {
        currentAccent = accent
        XmlCineMaxColors.currentAccent = XmlCineMaxColors.AllAccents.getOrElse(accent.id) { XmlCineMaxColors.Cinematic }
        XmlCineMaxColors.saveToPrefs(context)
    }

    val background: Color
        get() = if (isOled) OledBackground else DarkBackground

    val surface: Color
        get() = if (isOled) OledSurface else DarkSurface

    val sheetSurface: Color
        get() = if (isOled) Color(0xFF0E0E12) else DarkSheetSurface

    val accentPrimary: Color
        get() = currentAccent.primary

    val accentBright: Color
        get() = currentAccent.bright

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
}

object CineMaxGlassTokens {
    // Floating Glass Bar (true translucent glass)
    val GlassBarGradient = listOf(Color(0xD626262C), Color(0xE0141418))
    val GlassBarBorder = Color(0x26FFFFFF)

    // Solid cohesive dark sheet background (#141418 / #0B0B0D — zero text bleed-through!)
    val SolidSheetGradient = listOf(Color(0xFA18181D), Color(0xFC111115))
    val SolidSheetBorder = Color(0x21FFFFFF)

    // Subtle translucent glass card
    val GlassLightGradient = listOf(Color(0x28FFFFFF), Color(0x0DFFFFFF), Color(0x16FFFFFF))
    val GlassLightBorder = Color(0x24FFFFFF)

    // Stronger frosted glass pill (active sliding tab pill)
    val GlassStrongGradient = listOf(Color(0x38FFFFFF), Color(0x14FFFFFF), Color(0x20FFFFFF))
    val GlassStrongBorder = Color(0x2EFFFFFF)

    val ChipCleanFill = Color(0x14FFFFFF)
    val ChipHaloBaseFill = Color(0x12FFFFFF)
    const val ChipHaloAccentAlpha = 0.14f
    const val ChipHaloBorderAlpha = 0.24f

    const val AccentGradientDarkenFraction = 0.16f
    val AccentCardBorder = Color(0x24FFFFFF)
}

fun Modifier.cinemaxGlassBar(shape: Shape = RoundedCornerShape(32.dp)): Modifier =
    this
        .background(Brush.verticalGradient(CineMaxGlassTokens.GlassBarGradient), shape)
        .border(1.dp, CineMaxGlassTokens.GlassBarBorder, shape)

fun Modifier.cinemaxSolidSheet(shape: Shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)): Modifier =
    this
        .background(Brush.verticalGradient(CineMaxGlassTokens.SolidSheetGradient), shape)
        .border(1.dp, CineMaxGlassTokens.SolidSheetBorder, shape)

fun Modifier.cinemaxGlassLight(shape: Shape = RoundedCornerShape(16.dp)): Modifier =
    this
        .background(Brush.verticalGradient(CineMaxGlassTokens.GlassLightGradient), shape)
        .border(1.dp, CineMaxGlassTokens.GlassLightBorder, shape)

fun Modifier.cinemaxGlassStrong(shape: Shape = RoundedCornerShape(26.dp)): Modifier =
    this
        .background(Brush.verticalGradient(CineMaxGlassTokens.GlassStrongGradient), shape)
        .border(1.dp, CineMaxGlassTokens.GlassStrongBorder, shape)

fun Modifier.cinemaxHaloChip(shape: Shape = RoundedCornerShape(50)): Modifier {
    if (!CineMaxComposeColors.isHaloStyle) {
        return this.background(CineMaxGlassTokens.ChipCleanFill, shape)
    }
    val accent = CineMaxComposeColors.currentAccent
    return this
        .background(CineMaxGlassTokens.ChipHaloBaseFill, shape)
        .background(accent.primary.copy(alpha = CineMaxGlassTokens.ChipHaloAccentAlpha), shape)
        .border(1.dp, accent.light.copy(alpha = CineMaxGlassTokens.ChipHaloBorderAlpha), shape)
}

fun Modifier.cinemaxAccentSurface(shape: Shape = RoundedCornerShape(16.dp)): Modifier {
    if (!CineMaxComposeColors.isHaloStyle) {
        return this.cinemaxGlassStrong(shape)
    }
    val start = CineMaxComposeColors.currentAccent.primary
    val end = lerp(start, Color.Black, CineMaxGlassTokens.AccentGradientDarkenFraction)
    return this
        .background(Brush.verticalGradient(listOf(start, end)), shape)
        .border(1.dp, CineMaxGlassTokens.AccentCardBorder, shape)
}

fun Modifier.cinemaxScreenBackground(enableHaloGlow: Boolean = true): Modifier {
    val base = this.background(CineMaxComposeColors.background)
    if (!enableHaloGlow || CineMaxComposeColors.isOled || !CineMaxComposeColors.isHaloStyle) {
        return base
    }
    val glowColor = CineMaxComposeColors.currentAccent.primary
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

val ReyzoCineMaxFontFamily: FontFamily = FontFamily(
    Font(R.font.ibm_plex_arabic_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_arabic_regular, FontWeight.Medium),
    Font(R.font.ibm_plex_arabic_bold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_arabic_bold, FontWeight.Bold),
)

fun buildCineMaxTypography(fontFamily: FontFamily = ReyzoCineMaxFontFamily): Typography {
    val base = TextStyle(
        fontFamily = fontFamily,
        color = CineMaxComposeColors.TextPrimary,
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
            color = CineMaxComposeColors.TextMuted,
        ),
        labelSmall = base.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun ReyzoCineMaxTheme(
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val lang = remember(context) { SessionManager.getLanguage(context) }
    val layoutDirection = if (lang == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

    DisposableEffect(context) {
        CineMaxComposeColors.syncFromXmlState(context)
        val listener: () -> Unit = { CineMaxComposeColors.syncFromXmlState(null) }
        XmlCineMaxColors.addThemeChangeListener(listener)
        onDispose { XmlCineMaxColors.removeThemeChangeListener(listener) }
    }

    val colorScheme = darkColorScheme(
        primary = CineMaxComposeColors.accentPrimary,
        onPrimary = CineMaxComposeColors.onAccentOrWhite,
        background = CineMaxComposeColors.background,
        onBackground = CineMaxComposeColors.TextPrimary,
        surface = CineMaxComposeColors.surface,
        onSurface = CineMaxComposeColors.TextPrimary,
        surfaceVariant = CineMaxComposeColors.SurfaceElevated,
        onSurfaceVariant = CineMaxComposeColors.TextMuted,
        outline = CineMaxComposeColors.HairlineBorder,
    )

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildCineMaxTypography(ReyzoCineMaxFontFamily),
            content = content,
        )
    }
}
