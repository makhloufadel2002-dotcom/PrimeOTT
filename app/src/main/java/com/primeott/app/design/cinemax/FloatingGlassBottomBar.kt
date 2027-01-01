package com.primeott.app.design.cinemax

import android.content.Context
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeott.app.data.remote.SessionManager

/**
 * The 5 PrimeOTT / Reyzo TV Navigation Tabs for FloatingGlassBottomBar (Style #2):
 * Home, Library, Live, Watch, Account — with crisp 24x24 SVG Vector icons (zero emojis).
 */
enum class ReyzoNavTab(
    val tag: String,
    val labelAr: String,
    val labelEn: String,
    val labelFr: String,
    val svgPathData: String,
) {
    Home(
        tag = "HOME",
        labelAr = "الرئيسية",
        labelEn = "Home",
        labelFr = "Accueil",
        svgPathData = CineMaxVectorIcons.PATH_HOME,
    ),
    Library(
        tag = "LIBRARY",
        labelAr = "قوائمي",
        labelEn = "Library",
        labelFr = "Biblio",
        svgPathData = CineMaxVectorIcons.PATH_LIBRARY,
    ),
    Live(
        tag = "LIVE",
        labelAr = "مباشر",
        labelEn = "Live",
        labelFr = "Direct",
        svgPathData = CineMaxVectorIcons.PATH_LIVE,
    ),
    Watch(
        tag = "ROOMS",
        labelAr = "مشاهدة",
        labelEn = "Watch",
        labelFr = "Salons",
        svgPathData = CineMaxVectorIcons.PATH_WATCH,
    ),
    Account(
        tag = "PROFILE",
        labelAr = "حسابي",
        labelEn = "Account",
        labelFr = "Compte",
        svgPathData = CineMaxVectorIcons.PATH_ACCOUNT,
    );

    fun localizedLabel(context: Context): String = when (SessionManager.getLanguage(context)) {
        "fr" -> labelFr
        "en" -> labelEn
        else -> labelAr
    }

    companion object {
        fun fromTag(tag: String): ReyzoNavTab = when (tag) {
            "HOME" -> Home
            "LIBRARY", "MOVIES", "SERIES" -> Library
            "LIVE" -> Live
            "ROOMS" -> Watch
            "PROFILE" -> Account
            else -> Home
        }
    }
}

object FloatingBarSpecs {
    val MaxWidth = 540.dp
    val OuterHorizontalPadding = 16.dp
    val InnerHorizontalPadding = 8.dp
    val Height = 64.dp
    val CornerRadius = 32.dp
    val ShadowElevation = 24.dp

    val PillVerticalPadding = 6.dp
    val PillCornerRadius = 26.dp

    const val PillAnimDurationMs = 550
    val PillBounceEasing = CubicBezierEasing(0.28f, 1.35f, 0.42f, 1.0f)

    val IconSize = 22.dp
    val LabelFontSize = 11.sp
    val BadgeSize = 15.dp
    val BadgeCornerRadius = 8.dp
    val BadgeFontSize = 9.sp
}

/**
 * 19 Bottom Bar Styles Registry (Style #2 = CineMax FloatingGlassBottomBar via ComposeView).
 */
data class BottomBarStylePreset(
    val id: Int,
    val nameAr: String,
    val nameEn: String,
    val isComposeBar: Boolean = true,
)

object BottomBarStyleRegistry {
    val AllStyles: List<BottomBarStylePreset> = listOf(
        BottomBarStylePreset(1, "كلاسيك ريزو (XML)", "Classic Reyzo", isComposeBar = false),
        BottomBarStylePreset(2, "زجاج سينما ماكس العائم", "CineMax Floating Glass", isComposeBar = true),
        BottomBarStylePreset(3, "كبسولة مدمجة", "Compact Capsule", isComposeBar = true),
        BottomBarStylePreset(4, "نيون متوهج", "Neon Glow", isComposeBar = true),
        BottomBarStylePreset(5, "أسود OLED نقي", "Pure OLED Dock", isComposeBar = true),
        BottomBarStylePreset(6, "تدرج كربوني", "Carbon Gradient", isComposeBar = true),
        BottomBarStylePreset(7, "حدود مضيئة", "Accent Rim", isComposeBar = true),
        BottomBarStylePreset(8, "نقطة سفلية", "Minimal Dot", isComposeBar = true),
        BottomBarStylePreset(9, "خط علوي متحرك", "Top Line Indicator", isComposeBar = true),
        BottomBarStylePreset(10, "زجاج داكن ناعم", "Soft Smoked Glass", isComposeBar = true),
        BottomBarStylePreset(11, "أيقونات فقط", "Icons Only Dock", isComposeBar = true),
        BottomBarStylePreset(12, "كبسولة ملوّنة", "Tinted Pill", isComposeBar = true),
        BottomBarStylePreset(13, "دوك عريض", "Full Width Dock", isComposeBar = true),
        BottomBarStylePreset(14, "ظل عميق", "Deep Shadow Bar", isComposeBar = true),
        BottomBarStylePreset(15, "هالة مزدوجة", "Dual Halo Bar", isComposeBar = true),
        BottomBarStylePreset(16, "حواف حادة", "Architectural Sharp", isComposeBar = true),
        BottomBarStylePreset(17, "ساتان داكن", "Dark Satin", isComposeBar = true),
        BottomBarStylePreset(18, "تركيز دائري", "Circle Focus", isComposeBar = true),
        BottomBarStylePreset(19, "معدني مصقول", "Brushed Slate", isComposeBar = true),
    )

    fun getName(context: Context, id: Int): String {
        val preset = AllStyles.firstOrNull { it.id == id } ?: AllStyles[1]
        return if (SessionManager.getLanguage(context) == "ar") preset.nameAr else preset.nameEn
    }
}

/**
 * FloatingGlassBottomBar — Exact CineMax Style #2 (plus support for styles #3..#19).
 * Renders the frosted glass capsule, spring-sliding active pill, 5 tabs with crisp vector icons,
 * and instantaneous theme & Halo/Clean synchronization.
 */
@Composable
fun FloatingGlassBottomBar(
    selectedTab: ReyzoNavTab,
    onSelect: (ReyzoNavTab) -> Unit,
    modifier: Modifier = Modifier,
    styleId: Int = CineMaxColors.bottomBarStyle,
    badges: Map<ReyzoNavTab, Int> = emptyMap(),
) {
    val context = LocalContext.current
    val tabs = ReyzoNavTab.entries
    val accent = CineMaxColors.accentPrimary
    val isCompact = styleId == 3
    val isFullWidth = styleId == 13
    val isIconsOnly = styleId == 11
    val isSharp = styleId == 16

    val barHeight = when {
        isCompact -> 56.dp
        isIconsOnly -> 56.dp
        else -> FloatingBarSpecs.Height
    }
    val cornerRadius = when {
        isSharp -> 14.dp
        isFullWidth -> 20.dp
        else -> FloatingBarSpecs.CornerRadius
    }
    val barShape = RoundedCornerShape(cornerRadius)
    val pillShape = RoundedCornerShape(if (isSharp) 10.dp else FloatingBarSpecs.PillCornerRadius)

    val barBgModifier = when (styleId) {
        5 -> Modifier
            .background(Color(0xF5000000), barShape)
            .border(1.dp, Color(0x1FFFFFFF), barShape)
        4, 7, 15 -> Modifier
            .background(Brush.verticalGradient(CineMaxGlassTokens.GlassBarGradient), barShape)
            .border(1.2.dp, accent.copy(alpha = 0.55f), barShape)
        6, 17, 19 -> Modifier
            .background(Brush.verticalGradient(listOf(Color(0xEB1C1E24), Color(0xF50E1014))), barShape)
            .border(1.dp, Color(0x28FFFFFF), barShape)
        else -> Modifier.cinemaxGlassBar(barShape)
    }

    Box(
        modifier = modifier
            .widthIn(max = if (isFullWidth) 700.dp else FloatingBarSpecs.MaxWidth)
            .fillMaxWidth()
            .padding(horizontal = if (isFullWidth) 8.dp else FloatingBarSpecs.OuterHorizontalPadding)
            .height(barHeight)
            .shadow(
                elevation = FloatingBarSpecs.ShadowElevation,
                shape = barShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(barShape)
            .then(barBgModifier)
            .padding(horizontal = FloatingBarSpecs.InnerHorizontalPadding),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val slotWidth = maxWidth / tabs.size
            val selectedIndex = selectedTab.ordinal
            val pillOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = tween(
                    durationMillis = FloatingBarSpecs.PillAnimDurationMs,
                    easing = FloatingBarSpecs.PillBounceEasing,
                ),
                label = "bottom_bar_pill",
            )

            // Active sliding indicator (exact CineMax frosted pill for Style #2)
            when (styleId) {
                8 -> {
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset + (slotWidth - 20.dp) / 2f)
                            .align(Alignment.BottomStart)
                            .padding(bottom = 5.dp)
                            .width(20.dp)
                            .height(3.dp)
                            .background(accent, CircleShape),
                    )
                }
                9 -> {
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset + (slotWidth - 28.dp) / 2f)
                            .align(Alignment.TopStart)
                            .padding(top = 3.dp)
                            .width(28.dp)
                            .height(3.dp)
                            .background(accent, CircleShape),
                    )
                }
                12, 15 -> {
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .padding(vertical = FloatingBarSpecs.PillVerticalPadding)
                            .background(accent.copy(alpha = 0.22f), pillShape)
                            .border(1.dp, accent.copy(alpha = 0.45f), pillShape),
                    )
                }
                18 -> {
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset + (slotWidth - 46.dp) / 2f)
                            .align(Alignment.CenterStart)
                            .size(46.dp)
                            .cinemaxGlassStrong(CircleShape),
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .offset(x = pillOffset)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .padding(vertical = FloatingBarSpecs.PillVerticalPadding)
                            .cinemaxGlassStrong(pillShape),
                    )
                }
            }

            // 5 Navigation Tabs
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val activeColor = if (CineMaxColors.isHaloStyle) {
                        CineMaxColors.accentPrimary
                    } else {
                        Color.White
                    }
                    val contentColor = if (isSelected) activeColor else CineMaxColors.TextDim
                    val icon = remember(tab, isSelected, CineMaxColors.isHaloStyle) {
                        CineMaxVectorIcons.fromPath(
                            pathData = tab.svgPathData,
                            filled = isSelected && CineMaxColors.isHaloStyle,
                            strokeWidth = if (isSelected && CineMaxColors.isHaloStyle) 1.9f else 2.15f,
                        )
                    }
                    val badgeCount = badges[tab] ?: 0
                    val tabLabel = tab.localizedLabel(context)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(tab) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tabLabel,
                                tint = contentColor,
                                modifier = Modifier.size(FloatingBarSpecs.IconSize),
                            )
                            if (badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 6.dp, y = (-4).dp)
                                        .size(FloatingBarSpecs.BadgeSize)
                                        .background(
                                            CineMaxColors.accentPrimary,
                                            RoundedCornerShape(FloatingBarSpecs.BadgeCornerRadius),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = badgeCount.coerceAtMost(9).toString(),
                                        color = Color.White,
                                        fontSize = FloatingBarSpecs.BadgeFontSize,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CineMaxFontFamily,
                                    )
                                }
                            }
                        }
                        if (!isIconsOnly) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tabLabel,
                                color = contentColor,
                                fontSize = FloatingBarSpecs.LabelFontSize,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CineMaxFontFamily,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
