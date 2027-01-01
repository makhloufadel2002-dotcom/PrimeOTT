package com.primeott.app.presentation.sections

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.primeott.app.R
import com.primeott.app.presentation.common.CineMaxColors
import com.primeott.app.presentation.common.CineMaxGlass
import com.primeott.app.presentation.common.CineMaxUiKit
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.common.NavTransitions

/**
 * LibraryFragment — CineMaxDesignSystem implementation combining Movies & Series tabs
 * with literal CineMax screenBackgroundDrawable and 44dp segmented pill tab bar.
 */
class LibraryFragment : Fragment() {

    private var showingSeries = false
    private var rootLayout: LinearLayout? = null
    private var switcherContainer: FrameLayout? = null
    private val containerId = View.generateViewId()

    private val themeListener: () -> Unit = {
        activity?.runOnUiThread {
            if (!isAdded || view == null) return@runOnUiThread
            refreshCineMaxChrome()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        CineMaxColors.ensureLoaded(ctx)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            background = CineMaxGlass.screenBackgroundDrawable(ctx)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        rootLayout = root

        val switcherWrap = FrameLayout(ctx).apply {
            setPadding(dp(16), dp(12), dp(16), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        switcherContainer = switcherWrap
        root.addView(switcherWrap)

        val contentFrame = FrameLayout(ctx).apply {
            id = containerId
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        root.addView(contentFrame)

        return root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        showingSeries = savedInstanceState?.getBoolean("showing_series", false) ?: false
        rebuildSegmentedSwitcher()
        selectTab(showingSeries)
        CineMaxColors.addThemeChangeListener(themeListener)
        NavTransitions.animateTopBarEntrance(
            switcherContainer,
            NavTransitions.TopBarStyle.LIBRARY_SWEEP
        )
    }

    override fun onDestroyView() {
        CineMaxColors.removeThemeChangeListener(themeListener)
        rootLayout = null
        switcherContainer = null
        super.onDestroyView()
    }

    private fun refreshCineMaxChrome() {
        val ctx = context ?: return
        rootLayout?.background = CineMaxGlass.screenBackgroundDrawable(ctx)
        rebuildSegmentedSwitcher()
    }

    private fun rebuildSegmentedSwitcher() {
        val ctx = context ?: return
        val wrap = switcherContainer ?: return
        wrap.removeAllViews()
        wrap.addView(
            CineMaxUiKit.makeSegmentedTabBar(
                context = ctx,
                tabs = listOf(getString(R.string.lib_movies), getString(R.string.lib_series)),
                selectedIndex = if (showingSeries) 1 else 0
            ) { idx ->
                selectTab(series = idx == 1)
            }
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("showing_series", showingSeries)
    }

    private fun selectTab(series: Boolean) {
        showingSeries = series

        val targetTag = if (series) "LIB_SERIES" else "LIB_MOVIES"
        val otherTag = if (series) "LIB_MOVIES" else "LIB_SERIES"

        val tx = childFragmentManager.beginTransaction()
        childFragmentManager.findFragmentByTag(otherTag)?.let { tx.hide(it) }
        var target = childFragmentManager.findFragmentByTag(targetTag)
        if (target == null) {
            target = VodFragment.newInstance(series)
            tx.add(containerId, target, targetTag)
        } else {
            tx.show(target)
        }
        tx.commitNowAllowingStateLoss()
    }

    fun scrollToTop() {
        val activeTag = if (showingSeries) "LIB_SERIES" else "LIB_MOVIES"
        (childFragmentManager.findFragmentByTag(activeTag) as? VodFragment)?.scrollToTop()
    }
}
