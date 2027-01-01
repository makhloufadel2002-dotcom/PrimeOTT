package com.primeott.app.design.cinemax

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.primeott.app.presentation.common.AppStrings
import com.primeott.app.presentation.common.LocaleHelper

/**
 * Full-Screen Appearance Activity ("المظهر") — strictly Full Screen, never a Popup.
 * Matches CineMax Appearance screenshots with live reactive 6-theme palette,
 * Halo/Clean preview cards, Dark/OLED mode pills, and 19 Bottom Bar Styles selector.
 */
class CineMaxAppearanceActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        CineMaxColors.loadFromPrefs(this)
        LocaleHelper.applyLayoutDirection(this)

        setContent {
            CineMaxTheme {
                AppearanceFullScreen(onBack = { finish() })
            }
        }
    }
}

@Composable
fun AppearanceFullScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val screenTitle = AppStrings.get(context, "المظهر", "Apparence", "Appearance")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .cinemaxScreenBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Full-Screen Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .cinemaxHaloChip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = CineMaxVectorIcons.ChevronEnd,
                    contentDescription = null,
                    tint = CineMaxColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = screenTitle,
                color = CineMaxColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CineMaxFontFamily,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Main Appearance Card: Style + Mode + 6 Accent Colors
            CineMaxSettingsGroupCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Style ("الأسلوب")
                    Text(
                        text = AppStrings.get(context, "الأسلوب", "Style", "Style"),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                    Text(
                        text = AppStrings.get(
                            context,
                            "كم يظهر لون الواجهة في التطبيق",
                            "Intensité de la couleur d'accent",
                            "How much accent color appears in the app",
                        ),
                        color = CineMaxColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = CineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppearanceStylePreviewCard(
                            title = AppStrings.get(context, "هالة", "Halo", "Halo"),
                            subtitle = AppStrings.get(
                                context,
                                "اللون في المختار والعناوين والأيقونات",
                                "Couleur sur les titres, icônes et sélections",
                                "Accent on selections, titles, and icons",
                            ),
                            isHaloCard = true,
                            isSelected = CineMaxColors.isHaloStyle,
                            onClick = { CineMaxColors.setHaloStyle(context, true) },
                            modifier = Modifier.weight(1f),
                        )
                        AppearanceStylePreviewCard(
                            title = AppStrings.get(context, "صافي", "Épuré", "Clean"),
                            subtitle = AppStrings.get(
                                context,
                                "هادئ: اللون في الشارات والتقدّم فقط",
                                "Sobre : couleur sur badges et progrès",
                                "Calm: accent on badges and progress only",
                            ),
                            isHaloCard = false,
                            isSelected = !CineMaxColors.isHaloStyle,
                            onClick = { CineMaxColors.setHaloStyle(context, false) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    CineMaxSettingsDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    // Mode ("الوضع")
                    Text(
                        text = AppStrings.get(context, "الوضع", "Mode", "Mode"),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CineMaxPillChip(
                            label = AppStrings.get(context, "داكن", "Sombre", "Dark"),
                            selected = !CineMaxColors.isOled,
                            onClick = { CineMaxColors.setOled(context, false) },
                        )
                        CineMaxPillChip(
                            label = AppStrings.get(context, "أسود كامل (OLED)", "Noir pur (OLED)", "Pure Black (OLED)"),
                            selected = CineMaxColors.isOled,
                            onClick = { CineMaxColors.setOled(context, true) },
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    CineMaxSettingsDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    // Accent Color ("لون الواجهة")
                    Text(
                        text = AppStrings.get(context, "لون الواجهة", "Couleur du thème", "Interface Color"),
                        color = CineMaxColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CineMaxFontFamily,
                    )
                    Text(
                        text = AppStrings.get(
                            context,
                            "يتغيّر في التطبيق كله فوراً، والخلفية الداكنة تبقى كما هي",
                            "Change instantanément dans toute l'application",
                            "Updates immediately across the app while keeping dark surfaces",
                        ),
                        color = CineMaxColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = CineMaxFontFamily,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    CineMaxColors.AllAccents.chunked(3).forEach { rowAccents ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowAccents.forEach { accent ->
                                AccentSwatchCard(
                                    accent = accent,
                                    label = accent.localizedName(context),
                                    isSelected = accent.id == CineMaxColors.currentAccent.id,
                                    onClick = { CineMaxColors.setAccent(context, accent) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Bottom Navigation Bar Style Selector (19 Styles — Style #2 = CineMax FloatingGlassBottomBar)
            CineMaxSettingsGroupCard(
                title = AppStrings.get(
                    context,
                    "شريط التنقل السفلي (19 ستايل)",
                    "Barre de navigation (19 styles)",
                    "Bottom Navigation Bar (19 Styles)",
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = AppStrings.get(
                            context,
                            "الستايل رقم 2 هو شريط CineMax الزجاجي العائم بـ Jetpack Compose.",
                            "Le style #2 est la barre flottante CineMax en Jetpack Compose.",
                            "Style #2 is the official CineMax FloatingGlassBottomBar in Jetpack Compose.",
                        ),
                        color = CineMaxColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = CineMaxFontFamily,
                    )

                    BottomBarStyleRegistry.AllStyles.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { preset ->
                                val selected = CineMaxColors.bottomBarStyle == preset.id
                                val shape = RoundedCornerShape(14.dp)
                                val borderColor = if (selected) CineMaxColors.accentPrimary else Color(0x18FFFFFF)
                                val bgColor = if (selected) {
                                    CineMaxColors.accentPrimary.copy(alpha = 0.16f)
                                } else {
                                    Color(0xFF17171B)
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(shape)
                                        .background(bgColor, shape)
                                        .border(if (selected) 1.5.dp else 1.dp, borderColor, shape)
                                        .clickable { CineMaxColors.setBottomBarStyle(context, preset.id) }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .background(
                                                if (selected) CineMaxColors.accentPrimary else Color(0x18FFFFFF),
                                                CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${preset.id}",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = CineMaxFontFamily,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = BottomBarStyleRegistry.getName(context, preset.id),
                                        color = if (selected) CineMaxColors.TextPrimary else CineMaxColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontFamily = CineMaxFontFamily,
                                        maxLines = 1,
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AppearanceStylePreviewCard(
    title: String,
    subtitle: String,
    isHaloCard: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val previewShape = RoundedCornerShape(12.dp)
    val accent = CineMaxColors.accentPrimary

    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF16161A), shape)
            .border(
                width = if (isSelected) 1.6.dp else 1.dp,
                color = if (isSelected) accent else Color(0x18FFFFFF),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        // Miniature CineMax UI preview matching screenshot
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(previewShape)
                .background(
                    if (isHaloCard) {
                        Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), CineMaxColors.DarkBackground))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xFF0E0E11), Color(0xFF0B0B0D)))
                    },
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isHaloCard) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(10.dp)
                            .background(accent, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(6.dp)
                        .background(Color(0xCCFFFFFF), CircleShape),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(14.dp)
                        .background(if (isHaloCard) accent else Color.White, CircleShape),
                )
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(14.dp)
                        .background(Color(0x26FFFFFF), CircleShape),
                )
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(14.dp)
                        .background(Color(0x26FFFFFF), CircleShape),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color(0x22FFFFFF), CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(3.dp)
                        .background(accent, CircleShape),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = title,
            color = CineMaxColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CineMaxFontFamily,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = CineMaxColors.TextMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            fontFamily = CineMaxFontFamily,
        )
    }
}

@Composable
private fun AccentSwatchCard(
    accent: CineMaxAccent,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val previewShape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF16161A), shape)
            .border(
                width = if (isSelected) 1.6.dp else 1.dp,
                color = if (isSelected) accent.primary else Color(0x18FFFFFF),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(previewShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.dark, accent.primary.copy(alpha = 0.45f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(accent.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isSelected) CineMaxVectorIcons.Check else CineMaxVectorIcons.Play,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(accent.primary, CircleShape),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = label,
            color = CineMaxColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CineMaxFontFamily,
            maxLines = 1,
        )
    }
}
