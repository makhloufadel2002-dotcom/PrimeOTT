package com.primeott.app.design.cinemax

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ScrollView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.primeott.app.presentation.common.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure Compose Pull-to-Refresh container using the custom Reyzo loader:
 * glowing theme ring + orbiting dot around R logo + "جارٍ التحديث..." -> "تم التحديث".
 */
@Composable
fun ReyzoPullToRefreshBox(
    onRefresh: suspend () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf(ReyzoRefreshStage.IDLE) }
    var pullDistance by remember { mutableFloatStateOf(0f) }
    val thresholdPx = 140f

    val refreshingLabel = AppStrings.get(context, "جارٍ التحديث...", "Actualisation...", "Refreshing...")
    val completedLabel = AppStrings.get(context, "تم التحديث", "Mis à jour", "Updated")

    fun triggerRefresh() {
        if (stage == ReyzoRefreshStage.REFRESHING) return
        scope.launch {
            stage = ReyzoRefreshStage.REFRESHING
            pullDistance = thresholdPx
            runCatching { onRefresh() }
            delay(450L)
            stage = ReyzoRefreshStage.COMPLETED
            delay(900L)
            stage = ReyzoRefreshStage.IDLE
            pullDistance = 0f
        }
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.Drag && available.y > 0f && stage != ReyzoRefreshStage.REFRESHING) {
                    pullDistance = (pullDistance + available.y * 0.55f).coerceIn(0f, thresholdPx * 1.4f)
                    if (pullDistance > 18f) {
                        stage = ReyzoRefreshStage.PULLING
                    }
                    return Offset(0f, available.y * 0.5f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (stage == ReyzoRefreshStage.PULLING) {
                    if (pullDistance >= thresholdPx * 0.85f) {
                        triggerRefresh()
                    } else {
                        stage = ReyzoRefreshStage.IDLE
                        pullDistance = 0f
                    }
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
    ) {
        content()

        AnimatedVisibility(
            visible = stage != ReyzoRefreshStage.IDLE,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp),
        ) {
            ReyzoComposePullToRefreshIndicator(
                stage = stage,
                pullFraction = (pullDistance / thresholdPx).coerceIn(0f, 1f),
                refreshingText = refreshingLabel,
                completedText = completedLabel,
            )
        }
    }
}

/**
 * Lightweight transparent Pull-to-Refresh wrapper for XML ScrollViews (used on HomeFragment
 * without modifying Home's layout, styling, or ambient background).
 */
object ReyzoScrollViewPullToRefresh {

    @SuppressLint("ClickableViewAccessibility")
    fun wrap(
        context: Context,
        scrollView: ScrollView,
        scopeProvider: () -> CoroutineScope,
        onRefresh: suspend () -> Unit,
    ): FrameLayout {
        val stageState = mutableStateOf(ReyzoRefreshStage.IDLE)
        val fractionState = mutableFloatStateOf(0f)

        val wrapper = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            clipChildren = false
            clipToPadding = false
        }

        scrollView.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        wrapper.addView(scrollView)

        val d = context.resources.displayMetrics.density
        val overlayCompose = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL,
            ).apply {
                topMargin = (14 * d).toInt()
            }
            elevation = 18f * d
            setContent {
                CineMaxTheme {
                    val refreshingText = AppStrings.get(context, "جارٍ التحديث...", "Actualisation...", "Refreshing...")
                    val completedText = AppStrings.get(context, "تم التحديث", "Mis à jour", "Updated")
                    AnimatedVisibility(
                        visible = stageState.value != ReyzoRefreshStage.IDLE,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                    ) {
                        ReyzoComposePullToRefreshIndicator(
                            stage = stageState.value,
                            pullFraction = fractionState.floatValue,
                            refreshingText = refreshingText,
                            completedText = completedText,
                        )
                    }
                }
            }
        }
        wrapper.addView(overlayCompose)

        var downY = 0f
        var trackingPull = false
        val triggerThresholdPx = 88f * d

        scrollView.setOnTouchListener { v, event ->
            if (stageState.value == ReyzoRefreshStage.REFRESHING || stageState.value == ReyzoRefreshStage.COMPLETED) {
                return@setOnTouchListener false
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = event.rawY
                    trackingPull = (v.scrollY == 0)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (v.scrollY == 0) {
                        if (!trackingPull) {
                            trackingPull = true
                            downY = event.rawY
                        }
                        val dy = event.rawY - downY
                        if (dy > 20f * d) {
                            stageState.value = ReyzoRefreshStage.PULLING
                            fractionState.floatValue = ((dy - 20f * d) / triggerThresholdPx).coerceIn(0f, 1f)
                        } else if (stageState.value == ReyzoRefreshStage.PULLING) {
                            stageState.value = ReyzoRefreshStage.IDLE
                            fractionState.floatValue = 0f
                        }
                    } else {
                        trackingPull = false
                        if (stageState.value == ReyzoRefreshStage.PULLING) {
                            stageState.value = ReyzoRefreshStage.IDLE
                            fractionState.floatValue = 0f
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val shouldRefresh = trackingPull &&
                        stageState.value == ReyzoRefreshStage.PULLING &&
                        fractionState.floatValue >= 0.85f
                    trackingPull = false
                    if (shouldRefresh) {
                        scopeProvider().launch {
                            stageState.value = ReyzoRefreshStage.REFRESHING
                            fractionState.floatValue = 1f
                            runCatching { onRefresh() }
                            delay(500L)
                            stageState.value = ReyzoRefreshStage.COMPLETED
                            delay(950L)
                            stageState.value = ReyzoRefreshStage.IDLE
                            fractionState.floatValue = 0f
                        }
                    } else if (stageState.value == ReyzoRefreshStage.PULLING) {
                        stageState.value = ReyzoRefreshStage.IDLE
                        fractionState.floatValue = 0f
                    }
                }
            }
            false
        }

        return wrapper
    }
}
