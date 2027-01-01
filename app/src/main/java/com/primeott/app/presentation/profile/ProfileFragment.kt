package com.primeott.app.presentation.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import com.primeott.app.design.cinemax.AccountAndSettingsComposeRoot
import com.primeott.app.design.cinemax.CineMaxComposeColors
import com.primeott.app.design.cinemax.ReyzoCineMaxTheme
import com.primeott.app.presentation.common.LocaleHelper

class ProfileFragment : Fragment() {

    private var composeViewRef: ComposeView? = null
    private val refreshTickState = mutableIntStateOf(0)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        CineMaxComposeColors.ensureLoaded(ctx)
        return ComposeView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutDirection = LocaleHelper.layoutDirection(ctx)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ReyzoCineMaxTheme {
                    AccountAndSettingsComposeRoot(
                        hostActivity = activity,
                        refreshTick = refreshTickState.intValue,
                    )
                }
            }
            composeViewRef = this
        }
    }

    override fun onResume() {
        super.onResume()
        val ctx = context ?: return
        CineMaxComposeColors.ensureLoaded(ctx)
        composeViewRef?.layoutDirection = LocaleHelper.layoutDirection(ctx)
        if (!isHidden) {
            refreshTickState.intValue++
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        val ctx = context ?: return
        if (!hidden) {
            CineMaxComposeColors.ensureLoaded(ctx)
            composeViewRef?.layoutDirection = LocaleHelper.layoutDirection(ctx)
            refreshTickState.intValue++
        }
    }

    override fun onDestroyView() {
        composeViewRef = null
        super.onDestroyView()
    }

    companion object {
        fun newInstance(): ProfileFragment = ProfileFragment()
    }
}