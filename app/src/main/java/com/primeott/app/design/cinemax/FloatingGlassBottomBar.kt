package com.primeott.app.design.cinemax

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primeott.app.data.remote.SessionManager

/**
 * Exact 5 Reyzo TV Navigation Tabs mapped to CineMax FloatingGlassBottomBar
 * (Home, Library, Live, Watch, Account) with pure SVG Vector icons (ZERO emojis).
 */
enum class ReyzoBottomTab(
    val tag: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String,
    val svgPathData: String,
) {
    Home(
        tag = "home",
        labelAr = "الرئيسية",
        labelFr = "Accueil",
        labelEn = "Home",
        svgPathData = CineMaxIconPaths.HOME,
    ),
    Library(
        tag = "library",
        labelAr = "المكتبة",
        labelFr = "Biblio",
        labelEn = "Library",
        svgPathData = CineMaxIconPaths.LIBRARY,
    ),
    Live(
        tag = "live",
        labelAr = "مباشر",
        labelFr = "Direct",
        labelEn = "Live",
        svgPathData = CineMaxIconPaths.LIVE,
    ),
    Watch(
        tag = "watch",
        labelAr = "المشاهدة",
        labelFr = "Salons",
        labelEn = "Watch",
        svgPathData = CineMaxIconPaths.WATCH_PARTY,
    ),
    Account(
        tag = "account",
        labelAr = "حسابي",
        labelFr = "Compte",
        labelEn = "Account",
        svgPathData = CineMaxIconPaths.ACCOUNT,
    );

    fun localizedLabel(lang: String): String = when (lang) {
        "fr" -> labelFr
        "en" -> labelEn
        else -> labelAr
    }

    companion object {
        fun fromTag(tag: String): ReyzoBottomTab = when (tag.lowercase()) {
            "library" -> Library
            "live" -> Live
            "watch" -> Watch
            "account", "profile" -> Account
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
 * Literal Jetpack Compose FloatingGlassBottomBar (Style #2 in BottomBarStyleManager)
 * rendered via ComposeView in MainActivity for 60/120 FPS frosted glass + sliding capsule pill.
 */
@Composable
fun FloatingGlassBottomBar(
    selectedTab: ReyzoBottomTab,
    onSelect: (ReyzoBottomTab) -> Unit,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily = ReyzoCineMaxFontFamily,
    badges: Map<ReyzoBottomTab, Int> = emptyMap(),
) {
    val context = LocalContext.current
    val lang = remember(context) { SessionManager.getLanguage(context) }
    val barShape = RoundedCornerShape(FloatingBarSpecs.CornerRadius)
    val pillShape = RoundedCornerShape(FloatingBarSpecs.PillCornerRadius)
    val tabs = ReyzoBottomTab.entries

    Box(
        modifier = modifier
            .widthIn(max = FloatingBarSpecs.MaxWidth)
            .fillMaxWidth()
            .padding(horizontal = FloatingBarSpecs.OuterHorizontalPadding)
            .height(FloatingBarSpecs.Height)
            .shadow(
                elevation = FloatingBarSpecs.ShadowElevation,
                shape = barShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(barShape)
            .cinemaxGlassBar(barShape)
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
                label = "cinemax_bottom_bar_pill",
            )

            // Sliding Frosted Active Capsule Pill (auto-mirrors in RTL via Modifier.offset!)
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .padding(vertical = FloatingBarSpecs.PillVerticalPadding)
                    .cinemaxGlassStrong(pillShape),
            )

            // 5 Navigation Tabs
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val activeColor = if (CineMaxComposeColors.isHaloStyle) {
                        CineMaxComposeColors.accentPrimary
                    } else {
                        Color.White
                    }
                    val contentColor = if (isSelected) activeColor else CineMaxComposeColors.TextDim
                    val icon = rememberSvgIcon(
                        pathData = tab.svgPathData,
                        filled = isSelected && CineMaxComposeColors.isHaloStyle,
                        strokeWidth = if (isSelected && CineMaxComposeColors.isHaloStyle) 1.9f else 2.2f,
                    )
                    val badgeCount = badges[tab] ?: 0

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
                                contentDescription = tab.localizedLabel(lang),
                                tint = contentColor,
                                modifier = Modifier.size(FloatingBarSpecs.IconSize),
                            )
                            if (badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 6.dp, y = (-4).dp)
                                        .size(FloatingBarSpecs.BadgeSize)
                                        .background(
                                            CineMaxComposeColors.accentPrimary,
                                            RoundedCornerShape(FloatingBarSpecs.BadgeCornerRadius),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = badgeCount.coerceAtMost(9).toString(),
                                        color = Color.White,
                                        fontSize = FloatingBarSpecs.BadgeFontSize,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = fontFamily,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tab.localizedLabel(lang),
                            color = contentColor,
                            fontSize = FloatingBarSpecs.LabelFontSize,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = fontFamily,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
