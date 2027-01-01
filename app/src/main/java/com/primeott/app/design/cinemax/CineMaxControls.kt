package com.primeott.app.design.cinemax

import android.app.Dialog
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Large iOS-style Green Switch (#22C55E) — strictly replacing Material 3 Switch.
 */
@Composable
fun CineMaxIosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    activeTrackColor: Color = CineMaxColors.IosSwitchGreen,
) {
    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbSize = 24.dp
    val padding = 3.dp

    val trackColor by animateColorAsState(
        targetValue = if (checked) activeTrackColor else CineMaxColors.IosSwitchOffTrack,
        animationSpec = tween(220),
        label = "ios_switch_track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) (trackWidth - thumbSize - padding * 2) else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "ios_switch_thumb",
    )

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(trackColor, CircleShape)
            .border(
                width = 1.dp,
                color = if (checked) Color(0x33FFFFFF) else Color(0x1FFFFFFF),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(padding),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .background(Color.White, CircleShape),
        )
    }
}

/**
 * Rounded Pill-shaped Chip matching CineMax screenshots.
 */
@Composable
fun CineMaxPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgColor = if (selected) CineMaxColors.activeControlColor else Color(0xFF232328)
    val textColor = if (selected) {
        if (CineMaxColors.isHaloStyle) Color.White else CineMaxColors.DarkBackground
    } else {
        CineMaxColors.TextSecondary
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor, shape)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = if (selected) Color.Transparent else Color(0x1AFFFFFF),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CineMaxFontFamily,
            maxLines = 1,
        )
    }
}

/**
 * Signature CineMax Glossy White Pill CTA Button ("تم" / "سماح" / "إنشاء حساب").
 */
@Composable
fun CineMaxGlossyCtaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(CineMaxColors.GlossyCtaGradient), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = CineMaxColors.GlossyCtaText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CineMaxFontFamily,
        )
    }
}

/**
 * Reusable Settings Toggle Row with iOS Green Switch (#22C55E).
 */
@Composable
fun CineMaxToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = CineMaxColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CineMaxFontFamily,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = CineMaxColors.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    fontFamily = CineMaxFontFamily,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        CineMaxIosSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

/**
 * Reusable Settings Group Card (20.dp corners, #121215 surface, hairline border).
 */
@Composable
fun CineMaxSettingsGroupCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardShape = RoundedCornerShape(20.dp)
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                color = CineMaxColors.TextDim,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CineMaxFontFamily,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(CineMaxColors.surface, cardShape)
                .border(1.dp, CineMaxColors.HairlineBorder, cardShape),
            content = content,
        )
    }
}

@Composable
fun CineMaxSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 1.dp,
        color = CineMaxColors.HairlineBorder,
    )
}

/**
 * Reusable Settings Navigation Row with solid colored rounded-square Vector icon badge (zero emoji).
 */
@Composable
fun CineMaxSettingsNavRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    badgeColor: Color,
    trailingBadge: String? = null,
    onClick: () -> Unit,
) {
    val iconShape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(iconShape)
                .background(badgeColor, iconShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = CineMaxColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CineMaxFontFamily,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    color = CineMaxColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = CineMaxFontFamily,
                    maxLines = 2,
                )
            }
        }
        if (!trailingBadge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .background(Color(0x16FFFFFF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = trailingBadge,
                    color = CineMaxColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CineMaxFontFamily,
                )
            }
        }
        Icon(
            imageVector = CineMaxVectorIcons.Back,
            contentDescription = null,
            tint = CineMaxColors.TextDim,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Standard CineMax Bottom Sheet Frame:
 * - Solid dark surface (#141418) so background text NEVER bleeds through
 * - Drag handle + Header
 * - Scrollable content body
 * - Sticky Footer with White Glossy "تم / Done" button ALWAYS pinned at bottom OUTSIDE scroll
 */
@Composable
fun CineMaxBottomSheetFrame(
    title: String,
    subtitle: String? = null,
    doneText: String = "تم",
    showDoneFooter: Boolean = true,
    onDone: () -> Unit,
    onClose: (() -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 640.dp)
            .clip(sheetShape)
            .background(CineMaxColors.SheetSurface, sheetShape)
            .border(1.dp, Color(0x22FFFFFF), sheetShape)
            .navigationBarsPadding(),
    ) {
        // Drag handle
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(42.dp)
                .height(4.5.dp)
                .background(Color(0x3DFFFFFF), CircleShape),
        )
        Spacer(modifier = Modifier.height(14.dp))

        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = CineMaxColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CineMaxFontFamily,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        color = CineMaxColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = CineMaxFontFamily,
                    )
                }
            }
            if (headerAction != null) {
                headerAction()
            } else if (onClose != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x16FFFFFF), CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = CineMaxVectorIcons.Close,
                        contentDescription = null,
                        tint = CineMaxColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Scrollable Body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )

        // Sticky Footer — ALWAYS outside scroll at the bottom!
        if (showDoneFooter) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CineMaxColors.SheetSurface)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                CineMaxGlossyCtaButton(
                    text = doneText,
                    onClick = onDone,
                )
            }
        } else {
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

/**
 * Custom Reyzo Pull-to-Refresh Indicator:
 * - Glowing theme-colored ring + orbiting dot spinning around the Reyzo "R" logo
 * - Shows "جارٍ التحديث..." while refreshing
 * - Smoothly finishes with "تم التحديث" + vector check badge
 */
enum class ReyzoRefreshStage { IDLE, PULLING, REFRESHING, COMPLETED }

@Composable
fun ReyzoComposePullToRefreshIndicator(
    stage: ReyzoRefreshStage,
    pullFraction: Float = 1f,
    refreshingText: String = "جارٍ التحديث...",
    completedText: String = "تم التحديث",
    modifier: Modifier = Modifier,
) {
    if (stage == ReyzoRefreshStage.IDLE) return

    val accent = CineMaxColors.accentPrimary
    val accentLight = CineMaxColors.accentLight
    val infinite = rememberInfiniteTransition(label = "reyzo_ptr")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reyzo_ptr_orbit",
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "reyzo_ptr_glow",
    )
    val scale by animateFloatAsState(
        targetValue = if (stage == ReyzoRefreshStage.PULLING) pullFraction.coerceIn(0.65f, 1f) else 1f,
        animationSpec = tween(180),
        label = "reyzo_ptr_scale",
    )

    val isDone = stage == ReyzoRefreshStage.COMPLETED
    val ringColor = if (isDone) CineMaxColors.SuccessGreen else accent

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xEB141418), CircleShape)
            .border(1.dp, ringColor.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size((34f * scale).dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(34.dp)) {
                val stroke = 2.6.dp.toPx()
                val radius = (size.minDimension - stroke * 2f) / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Soft theme glow aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ringColor.copy(alpha = 0.32f * glowPulse),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.58f,
                    ),
                )

                // Base dim ring
                drawCircle(
                    color = ringColor.copy(alpha = 0.24f),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke),
                )

                if (isDone) {
                    drawCircle(
                        color = ringColor,
                        radius = radius,
                        center = center,
                        style = Stroke(width = stroke),
                    )
                } else {
                    val startDeg = if (stage == ReyzoRefreshStage.REFRESHING) orbitAngle else -90f
                    val sweepDeg = if (stage == ReyzoRefreshStage.REFRESHING) 245f else (pullFraction.coerceIn(0f, 1f) * 300f)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = 0.7f),
                                accentLight,
                                accent,
                            ),
                        ),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(stroke, stroke),
                        size = Size(size.width - stroke * 2f, size.height - stroke * 2f),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )

                    // Orbiting bright dot around the R logo
                    val rad = (startDeg + sweepDeg) * (PI / 180.0)
                    val dotX = center.x + (radius * cos(rad)).toFloat()
                    val dotY = center.y + (radius * sin(rad)).toFloat()
                    drawCircle(
                        color = Color.White,
                        radius = 3.1.dp.toPx(),
                        center = Offset(dotX, dotY),
                    )
                }
            }

            if (isDone) {
                Icon(
                    imageVector = CineMaxVectorIcons.Check,
                    contentDescription = null,
                    tint = CineMaxColors.SuccessGreen,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Text(
                    text = "R",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CineMaxFontFamily,
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = when (stage) {
                ReyzoRefreshStage.COMPLETED -> completedText
                ReyzoRefreshStage.REFRESHING -> refreshingText
                else -> refreshingText
            },
            color = if (isDone) CineMaxColors.SuccessGreen else CineMaxColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CineMaxFontFamily,
        )
    }
}

/**
 * Helper to host any Compose BottomSheet or ModalDialog safely from XML Activities/Fragments.
 * Uses cohesive #CC0B0B0D scrim + blur behind on Android 12+ so background text never clashes.
 */
object CineMaxComposeHost {

    private fun attachOwnersIfPossible(context: Context, view: android.view.View) {
        val act = context as? android.app.Activity ?: return
        val decor = act.window?.decorView ?: return
        (act as? LifecycleOwner)?.let { view.setViewTreeLifecycleOwner(it) }
        (act as? ViewModelStoreOwner)?.let { view.setViewTreeViewModelStoreOwner(it) }
        (act as? SavedStateRegistryOwner)?.let { view.setViewTreeSavedStateRegistryOwner(it) }
        if (view.getTag(androidx.lifecycle.runtime.R.id.view_tree_lifecycle_owner) == null) {
            (decor.getTag(androidx.lifecycle.runtime.R.id.view_tree_lifecycle_owner) as? LifecycleOwner)
                ?.let { view.setViewTreeLifecycleOwner(it) }
        }
    }

    fun showBottomSheet(
        context: Context,
        cancelable: Boolean = true,
        content: @Composable (dismiss: () -> Unit) -> Unit,
    ): BottomSheetDialog {
        CineMaxColors.loadFromPrefs(context)
        val dialog = BottomSheetDialog(context)
        dialog.setCancelable(cancelable)
        dialog.setCanceledOnTouchOutside(cancelable)

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CineMaxTheme {
                    content { dialog.dismiss() }
                }
            }
        }
        attachOwnersIfPossible(context, composeView)
        dialog.setContentView(composeView)
        dialog.setOnShowListener {
            val bs = dialog.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
            bs?.setBackgroundColor(AndroidColor.TRANSPARENT)
            if (bs != null) {
                val behavior = BottomSheetBehavior.from(bs)
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
            }
            dialog.window?.let { w ->
                w.setDimAmount(0.78f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        w.attributes.blurBehindRadius = 24
                        w.attributes = w.attributes
                    }
                }
            }
        }
        dialog.show()
        return dialog
    }

    fun showCenterDialog(
        context: Context,
        cancelable: Boolean = true,
        content: @Composable (dismiss: () -> Unit) -> Unit,
    ): Dialog {
        CineMaxColors.loadFromPrefs(context)
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(cancelable)
        dialog.setCanceledOnTouchOutside(cancelable)

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CineMaxTheme {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        content { dialog.dismiss() }
                    }
                }
            }
        }
        attachOwnersIfPossible(context, composeView)
        dialog.setContentView(composeView)
        dialog.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.CENTER)
            w.setDimAmount(0.78f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes.blurBehindRadius = 26
                    w.attributes = w.attributes
                }
            }
        }
        dialog.show()
        return dialog
    }
}
