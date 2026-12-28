package com.primeott.app.presentation.sections

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import com.primeott.app.R

/**
 * LibraryFragment - يدمج شاشتي الأفلام والمسلسلات (VodFragment) داخل تبويب getString(R.string.nav_library_title) مع الإبقاء على الشاشتين كاملتين.
 */
class LibraryFragment : Fragment() {

    private var showingSeries = false
    private lateinit var tabMovies: TextView
    private lateinit var tabSeries: TextView
    private val containerId = View.generateViewId()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = com.primeott.app.presentation.common.AppFontManager.getBold(ctx)

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = com.primeott.app.presentation.common.LocaleHelper.layoutDirection(ctx)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Top Obsidian Cinema Segmented Switcher (Movies | Series)
        val switcherOuter = FrameLayout(ctx).apply {
            setPadding(dp(14), dp(10), dp(14), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val switcherBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 15f * d
                setColor(Color.parseColor("#10141F"))
                setStroke(dp(1), Color.parseColor("#24FFFFFF"))
            }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            )
        }

        tabMovies = TextView(ctx).apply {
            text = getString(R.string.lib_movies)
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                marginEnd = dp(4)
            }
            setOnClickListener { selectTab(series = false) }
        }

        tabSeries = TextView(ctx).apply {
            text = getString(R.string.lib_series)
            textSize = 13.5f
            typeface = fontBold
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setOnClickListener { selectTab(series = true) }
        }

        switcherBar.addView(tabMovies)
        switcherBar.addView(tabSeries)
        switcherOuter.addView(switcherBar)
        root.addView(switcherOuter)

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
        selectTab(showingSeries)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("showing_series", showingSeries)
    }

    private fun selectTab(series: Boolean) {
        showingSeries = series
        val d = resources.displayMetrics.density
        fun pillBg(active: Boolean): android.graphics.drawable.Drawable =
            android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 11.5f * d
                setColor(if (active) Color.parseColor("#E50914") else Color.TRANSPARENT)
            }

        tabMovies.background = pillBg(!series)
        tabMovies.setTextColor(if (!series) Color.WHITE else Color.parseColor("#94A3B8"))
        tabSeries.background = pillBg(series)
        tabSeries.setTextColor(if (series) Color.WHITE else Color.parseColor("#94A3B8"))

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
