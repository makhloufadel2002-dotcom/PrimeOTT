package com.primeott.app.presentation.profile

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import com.primeott.app.design.cinemax.CineMaxAccountScreen
import com.primeott.app.design.cinemax.CineMaxColors
import com.primeott.app.design.cinemax.CineMaxTheme
import com.primeott.app.presentation.auth.ProfileSettingsBinder

class ProfileFragment : Fragment() {

    private val refreshTick = mutableIntStateOf(0)

    private val photoLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && context != null) {
            ProfileSettingsBinder.handlePickedPhoto(requireContext(), null, res.data?.data)
            refreshTick.intValue++
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        CineMaxColors.loadFromPrefs(ctx)
        return ComposeView(ctx).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CineMaxTheme {
                    CineMaxAccountScreen(
                        hostActivity = activity,
                        isStandalone = false,
                        photoPickLauncher = photoLauncher,
                        externalRefreshKey = refreshTick.intValue,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshTick.intValue++
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            refreshTick.intValue++
        }
    }

    companion object {
        fun newInstance(): ProfileFragment = ProfileFragment()
    }
}