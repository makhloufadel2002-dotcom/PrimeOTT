package com.primeott.app.presentation.sections

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.design.cinemax.CineMaxColors
import com.primeott.app.design.cinemax.CineMaxFontFamily
import com.primeott.app.design.cinemax.CineMaxTheme
import com.primeott.app.design.cinemax.CineMaxVectorIcons
import com.primeott.app.design.cinemax.cinemaxAccentSurface
import com.primeott.app.design.cinemax.cinemaxGlassBar
import com.primeott.app.design.cinemax.cinemaxHaloChip
import com.primeott.app.presentation.common.AppStrings

/**
 * Full-Screen Library Fragment (قوائمي والمكتبة) with smooth Compose sliding Focus Pill
 * between Movies (أفلام) and Series (مسلسلات) at 60/120 FPS, hosting VodFragment catalogs.
 */
class LibraryFragment : Fragment() {

    private val selectedSegmentState = mutableIntStateOf(0) // 0 = Movies, 1 = Series
    private var childContainerId: Int = View.generateViewId()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }

        val headerCompose = ComposeView(ctx).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            setContent {
                CineMaxTheme {
                    LibrarySlidingHeader(
                        selectedIndex = selectedSegmentState.intValue,
                        onSelectIndex = { idx ->
                            if (selectedSegmentState.intValue != idx) {
                                selectedSegmentState.intValue = idx
                                switchChildCatalog(idx == 1)
                            }
                        },
                    )
                }
            }
        }
        root.addView(headerCompose)

        val fragmentHost = FrameLayout(ctx).apply {
            id = childContainerId
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }
        root.addView(fragmentHost)

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val initialSeries = arguments?.getBoolean(ARG_INITIAL_SERIES, false) ?: false
        selectedSegmentState.intValue = if (initialSeries) 1 else 0
        switchChildCatalog(initialSeries)
    }

    fun selectCategory(isSeries: Boolean) {
        val targetIdx = if (isSeries) 1 else 0
        selectedSegmentState.intValue = targetIdx
        if (isAdded) {
            switchChildCatalog(isSeries)
        }
    }

    private fun switchChildCatalog(isSeries: Boolean) {
        val tag = if (isSeries) "LIB_SERIES" else "LIB_MOVIES"
        val tx = childFragmentManager.beginTransaction()
        childFragmentManager.fragments.forEach { f ->
            if (f.isVisible) tx.hide(f)
        }
        var target = childFragmentManager.findFragmentByTag(tag)
        if (target == null) {
            target = VodFragment.newInstance(isSeries)
            tx.add(childContainerId, target, tag)
        } else {
            tx.show(target)
        }
        tx.commitNowAllowingStateLoss()
    }

    companion object {
        private const val ARG_INITIAL_SERIES = "arg_initial_series"

        fun newInstance(initialSeries: Boolean = false): LibraryFragment {
            return LibraryFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_INITIAL_SERIES, initialSeries)
                }
            }
        }
    }
}

@Composable
private fun LibrarySlidingHeader(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
) {
    val context = LocalContext.current
    val title = AppStrings.get(context, "قوائمي", "Bibliothèque", "Library")
    val moviesLabel = AppStrings.get(context, "أفلام", "Films", "Movies")
    val seriesLabel = AppStrings.get(context, "مسلسلات", "Séries", "Series")
    val favCount = SessionManager.getFavoriteIds(context).size
    val historyCount = SessionManager.getWatchHistoryList(context).size
    val statsBadge = AppStrings.get(
        context,
        "$favCount مفضلة · $historyCount سجل",
        "$favCount favoris · $historyCount vus",
        "$favCount Saved · $historyCount History",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = CineMaxColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CineMaxFontFamily,
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .cinemaxHaloChip(CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = statsBadge,
                    color = CineMaxColors.haloOrTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CineMaxFontFamily,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Animated Sliding Focus Pill between Movies (أفلام) and Series (مسلسلات)
        val containerShape = CircleShape
        val pillEasing = remember { CubicBezierEasing(0.28f, 1.28f, 0.42f, 1.0f) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(containerShape)
                .cinemaxGlassBar(containerShape)
                .padding(4.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val halfWidth = maxWidth / 2f
                val pillOffset by animateDpAsState(
                    targetValue = halfWidth * selectedIndex,
                    animationSpec = tween(durationMillis = 420, easing = pillEasing),
                    label = "library_focus_pill",
                )

                // Sliding Focus Capsule
                Box(
                    modifier = Modifier
                        .offset(x = pillOffset)
                        .width(halfWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .cinemaxAccentSurface(CircleShape),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    LibrarySegmentTab(
                        label = moviesLabel,
                        icon = CineMaxVectorIcons.Film,
                        selected = selectedIndex == 0,
                        onClick = { onSelectIndex(0) },
                        modifier = Modifier.weight(1f),
                    )
                    LibrarySegmentTab(
                        label = seriesLabel,
                        icon = CineMaxVectorIcons.TvSeries,
                        selected = selectedIndex == 1,
                        onClick = { onSelectIndex(1) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LibrarySegmentTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (selected) {
        if (CineMaxColors.isHaloStyle) Color.White else CineMaxColors.TextPrimary
    } else {
        CineMaxColors.TextMuted
    }
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(17.dp),
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            fontFamily = CineMaxFontFamily,
        )
    }
}
