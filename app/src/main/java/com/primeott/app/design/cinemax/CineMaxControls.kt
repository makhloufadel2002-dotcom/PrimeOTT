package com.primeott.app.design.cinemax

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Large iOS-style Switch (#22C55E green or optional theme accent) — NEVER default Material 3 switch.
 */
@Composable
fun ReyzoIosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    checkedTrackColor: Color = CineMaxComposeColors.SuccessGreen,
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "ios_switch_thumb",
    )
    val trackBg = if (checked) checkedTrackColor else Color(0xFF34343B)

    Box(
        modifier = modifier
            .width(52.dp)
            .height(32.dp)
            .clip(CircleShape)
            .background(trackBg, CircleShape)
            .border(
                width = if (checked) 0.dp else 1.dp,
                color = if (checked) Color.Transparent else Color(0x24FFFFFF),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(28.dp)
                .shadow(4.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/**
 * Rounded Pill Chip (CircleShape) matching CineMax screenshots.
 */
@Composable
fun ReyzoPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 9.dp,
) {
    val shape = CircleShape
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.cinemaxAccentSurface(shape)
                } else {
                    Modifier
                        .background(Color(0xFF1A1A1F), shape)
                        .border(1.dp, Color(0x1FFFFFFF), shape)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else CineMaxComposeColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            fontFamily = ReyzoCineMaxFontFamily,
            maxLines = 1,
        )
    }
}

/**
 * Glossy White Pill CTA Button (used as Sticky Footer "تم / Done", Auth CTA, Allow CTA).
 */
@Composable
fun ReyzoGlossyWhiteButton(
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
            .background(Brush.horizontalGradient(CineMaxComposeColors.GlossyWhiteGradient))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = CineMaxComposeColors.GlossyWhiteText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ReyzoCineMaxFontFamily,
        )
    }
}

/**
 * Full-Screen Sub-Page Top Bar (Back circular halo button + bold Title + optional trailing action).
 */
@Composable
fun CineMaxSubPageTopBar(
    title: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val backIcon = rememberSvgIcon(
        pathData = if (isRtl) CineMaxIconPaths.CHEVRON_RIGHT else CineMaxIconPaths.CHEVRON_LEFT,
        filled = false,
        strokeWidth = 2.3f,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .cinemaxHaloChip(CircleShape)
                    .clickable(onClick = onBackClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = backIcon,
                    contentDescription = null,
                    tint = CineMaxComposeColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                color = CineMaxComposeColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ReyzoCineMaxFontFamily,
            )
        }
        trailing?.invoke()
    }
}

/**
 * Standard CineMax Bottom Sheet Frame enforcing STRICT rules:
 * - Solid dark cohesive surface (#141418) so background page text NEVER bleeds through.
 * - Drag handle (40x5 dp) on top.
 * - Optional scrollable body in the middle.
 * - White Glossy "تم / Done" button ALWAYS pinned at the BOTTOM as a Sticky Footer (OUTSIDE scroll).
 */
@Composable
fun CineMaxBottomSheetFrame(
    title: String,
    subtitle: String? = null,
    doneText: String? = "تم",
    onDone: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    headerActionText: String? = null,
    onHeaderAction: (() -> Unit)? = null,
    footerHint: String? = null,
    maxBodyHeight: Dp = 460.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .navigationBarsPadding()
            .clip(sheetShape)
            .cinemaxSolidSheet(sheetShape)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Drag Handle
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(40.dp)
                .height(5.dp)
                .background(Color(0x38FFFFFF), RoundedCornerShape(3.dp)),
        )
        Spacer(modifier = Modifier.height(14.dp))

        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = CineMaxComposeColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        color = CineMaxComposeColors.TextMuted,
                        fontSize = 12.sp,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
            }
            if (!headerActionText.isNullOrBlank() && onHeaderAction != null) {
                Text(
                    text = headerActionText,
                    color = CineMaxComposeColors.haloOrTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = ReyzoCineMaxFontFamily,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onHeaderAction)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            } else if (onClose != null) {
                val closeIcon = rememberSvgIcon(CineMaxIconPaths.CLOSE, filled = false, strokeWidth = 2.2f)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .cinemaxGlassLight(CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = closeIcon,
                        contentDescription = null,
                        tint = CineMaxComposeColors.TextPrimary,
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
                .heightIn(max = maxBodyHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )

        if (!footerHint.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = footerHint,
                color = CineMaxComposeColors.TextDim,
                fontSize = 11.5.sp,
                fontFamily = ReyzoCineMaxFontFamily,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        // STICKY WHITE FOOTER BUTTON AT BOTTOM (OUTSIDE SCROLL)
        if (!doneText.isNullOrBlank() && onDone != null) {
            Spacer(modifier = Modifier.height(16.dp))
            ReyzoGlossyWhiteButton(
                text = doneText,
                onClick = onDone,
                height = 50.dp,
            )
        }
    }
}

/**
 * Custom Reyzo Pull-to-Refresh for Compose Screens (Account & Settings):
 * Glowing theme ring + orbiting dot rotating around the Reyzo "R" emblem
 * + "جارٍ التحديث..." -> completes full 360° ring + "تم التحديث".
 */
@Composable
fun ReyzoComposePullToRefresh(
    refreshingText: String = "جارٍ التحديث...",
    doneText: String = "تم التحديث",
    pullHintText: String = "اسحب للتحديث",
    onRefresh: (onFinished: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val triggerPx = with(density) { 82.dp.toPx() }
    val maxPullPx = with(density) { 126.dp.toPx() }

    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var phase by remember { mutableStateOf(0) } // 0=idle/pulling, 1=refreshing, 2=done
    val animOffset = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "reyzo_ptr_orbit")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reyzo_ptr_angle",
    )

    val nestedConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (phase == 0 && available.y < 0f && pullOffsetPx > 0f) {
                    val consumed = available.y.coerceAtLeast(-pullOffsetPx)
                    pullOffsetPx = (pullOffsetPx + consumed).coerceAtLeast(0f)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (phase == 0 && source == NestedScrollSource.Drag && available.y > 0f) {
                    val next = (pullOffsetPx + available.y * 0.48f).coerceAtMost(maxPullPx)
                    val delta = next - pullOffsetPx
                    pullOffsetPx = next
                    return Offset(0f, delta)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (phase == 0 && pullOffsetPx > 0f) {
                    if (pullOffsetPx >= triggerPx) {
                        phase = 1
                        pullOffsetPx = triggerPx
                        onRefresh {
                            scope.launch {
                                phase = 2
                                delay(750L)
                                animOffset.snapTo(pullOffsetPx)
                                animOffset.animateTo(0f, tween(240)) {
                                    pullOffsetPx = value
                                }
                                phase = 0
                            }
                        }
                    } else {
                        animOffset.snapTo(pullOffsetPx)
                        animOffset.animateTo(0f, tween(220)) {
                            pullOffsetPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    val accent = CineMaxComposeColors.accentPrimary
    val accentLight = CineMaxComposeColors.currentAccent.light
    val displayHeightDp = with(density) { pullOffsetPx.toDp() }
    val progress = (pullOffsetPx / triggerPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedConnection),
    ) {
        // Content pushed smoothly below loader when pulled
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = displayHeightDp),
        ) {
            content()
        }

        // Custom Reyzo R Glowing Ring Loader Header
        if (pullOffsetPx > 2f || phase != 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(displayHeightDp.coerceAtLeast(1.dp))
                    .align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 2.8.dp.toPx()
                        val pad = strokePx + 3.dp.toPx()
                        val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = arcSize.width / 2f

                        // Soft theme radial glow
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                                center = center,
                                radius = size.width * 0.56f,
                            ),
                            radius = size.width * 0.56f,
                            center = center,
                        )
                        // Base subtle track
                        drawArc(
                            color = Color(0x24FFFFFF),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        val startDeg = if (phase == 1) orbitAngle else -90f
                        val sweepDeg = when (phase) {
                            2 -> 360f
                            1 -> 255f
                            else -> (progress * 300f).coerceAtLeast(24f)
                        }
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(accent, accentLight, accent),
                                center = center,
                            ),
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        // Bright orbiting dot on ring tip
                        if (phase != 2) {
                            val rad = ((startDeg + sweepDeg) * PI / 180.0)
                            val dotX = center.x + (radius * cos(rad)).toFloat()
                            val dotY = center.y + (radius * sin(rad)).toFloat()
                            drawCircle(
                                color = accentLight.copy(alpha = 0.45f),
                                radius = 5.5.dp.toPx(),
                                center = Offset(dotX, dotY),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.8.dp.toPx(),
                                center = Offset(dotX, dotY),
                            )
                        }
                    }
                    // Reyzo "R" Emblem inside ring
                    Text(
                        text = "R",
                        color = if (phase == 2) accentLight else Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ReyzoCineMaxFontFamily,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = when (phase) {
                        1 -> refreshingText
                        2 -> doneText
                        else -> if (progress >= 0.95f) refreshingText else pullHintText
                    },
                    color = if (phase == 2) CineMaxComposeColors.SuccessGreen else CineMaxComposeColors.TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = ReyzoCineMaxFontFamily,
                )
            }
        }
    }
}

/**
 * Helper to attach Lifecycle / SavedState owners so ComposeView works seamlessly inside Dialog / BottomSheetDialog
 * launched from XML Activities or Fragments.
 */
private fun attachComposeOwnersIfNeeded(context: Context, view: ComposeView) {
    var cur: Context? = context
    while (cur is android.content.ContextWrapper) {
        if (cur is LifecycleOwner) {
            view.setViewTreeLifecycleOwner(cur)
        }
        if (cur is ViewModelStoreOwner) {
            view.setViewTreeViewModelStoreOwner(cur)
        }
        if (cur is SavedStateRegistryOwner) {
            view.setViewTreeSavedStateRegistryOwner(cur)
        }
        cur = cur.baseContext
    }
}

/**
 * Launch ANY Jetpack Compose Bottom Sheet from XML Activities/Fragments with solid dark scrim & 60/120 FPS animation.
 */
fun showCineMaxComposeBottomSheet(
    context: Context,
    cancelable: Boolean = true,
    content: @Composable (dismiss: () -> Unit) -> Unit,
): BottomSheetDialog {
    val dialog = BottomSheetDialog(context, com.google.android.material.R.style.Theme_Design_BottomSheetDialog)
    dialog.setCancelable(cancelable)
    dialog.setCanceledOnTouchOutside(cancelable)

    val composeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        attachComposeOwnersIfNeeded(context, this)
        setContent {
            ReyzoCineMaxTheme {
                content { dialog.dismiss() }
            }
        }
    }
    dialog.setContentView(composeView)
    dialog.setOnShowListener {
        val sheet = dialog.findViewById<android.view.View>(com.google.android.material.R.id.design_bottom_sheet)
        sheet?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        if (sheet != null) {
            val behavior = BottomSheetBehavior.from(sheet)
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true
        }
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.76f)
        }
    }
    dialog.show()
    return dialog
}

/**
 * Launch ANY Jetpack Compose Center Modal Dialog from XML Activities/Fragments.
 */
fun showCineMaxComposeDialog(
    context: Context,
    cancelable: Boolean = true,
    showImmediately: Boolean = true,
    content: @Composable (dismiss: () -> Unit) -> Unit,
): Dialog {
    val dialog = Dialog(context)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.setCancelable(cancelable)
    dialog.setCanceledOnTouchOutside(cancelable)

    val composeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        attachComposeOwnersIfNeeded(context, this)
        setContent {
            ReyzoCineMaxTheme {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    content { dialog.dismiss() }
                }
            }
        }
    }
    dialog.setContentView(composeView)
    dialog.window?.apply {
        setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setGravity(Gravity.CENTER)
        addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        setDimAmount(0.78f)
    }
    if (showImmediately) {
        dialog.show()
    }
    return dialog
}
