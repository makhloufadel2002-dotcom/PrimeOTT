package com.primeott.app.presentation.downloads

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import com.primeott.app.data.remote.DownloadedVodRecord
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.design.cinemax.CineMaxComposeColors
import com.primeott.app.design.cinemax.DownloadsComposeScreen
import com.primeott.app.design.cinemax.ReyzoCineMaxTheme
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.common.CineMaxColors
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.player.MovieDownloadManager

/**
 * Full-Screen Downloads Page hosted in Jetpack Compose (ComposeView)
 * matching CineMaxDesignSystem 1:1 (Phone Storage Card, Smart Downloads Card,
 * Active/Completed Downloads, and Compose Downloads Settings Bottom Sheet).
 */
class DownloadsActivity : AppCompatActivity() {

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, DownloadsActivity::class.java)
    }

    private val refreshTickState = mutableIntStateOf(0)

    private val themeListener: () -> Unit = {
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                window.navigationBarColor = CineMaxComposeColors.background.toArgb()
                refreshTickState.intValue++
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CineMaxColors.ensureLoaded(this)
        CineMaxComposeColors.ensureLoaded(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = CineMaxComposeColors.background.toArgb()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.decorView.layoutDirection = LocaleHelper.layoutDirection(this)

        MovieDownloadManager.restorePersistedTasks(this)
        syncDownloadPrefsFromLegacyIfNeeded()

        val composeView = ComposeView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutDirection = LocaleHelper.layoutDirection(this@DownloadsActivity)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ReyzoCineMaxTheme {
                    DownloadsComposeScreen(
                        onBackClick = { finish() },
                        onPlayOffline = { rec -> openOfflinePlayback(rec) },
                        refreshTick = refreshTickState.intValue,
                    )
                }
            }
        }
        setContentView(composeView)
        CineMaxColors.addThemeChangeListener(themeListener)
    }

    override fun onResume() {
        super.onResume()
        CineMaxColors.ensureLoaded(this)
        CineMaxComposeColors.ensureLoaded(this)
        window.navigationBarColor = CineMaxComposeColors.background.toArgb()
        refreshTickState.intValue++
    }

    override fun onDestroy() {
        CineMaxColors.removeThemeChangeListener(themeListener)
        super.onDestroy()
    }

    private fun syncDownloadPrefsFromLegacyIfNeeded() {
        val cmx = getSharedPreferences("cmx_dl", Context.MODE_PRIVATE)
        val legacy = getSharedPreferences("prime_ott_prefs", Context.MODE_PRIVATE)
        if (!cmx.contains("wifi_only") && legacy.contains("dl_wifi_only")) {
            cmx.edit()
                .putBoolean("wifi_only", legacy.getBoolean("dl_wifi_only", true))
                .putString("dq", legacy.getString("dl_pref_quality", "auto") ?: "auto")
                .apply()
        }
    }

    private fun openOfflinePlayback(rec: DownloadedVodRecord) {
        val playableUri = MovieDownloadManager.getPlayableUriForRecord(this, rec)
        if (playableUri == null) {
            val lang = SessionManager.getLanguage(this)
            val msg = when (lang) {
                "fr" -> "Fichier introuvable sur l'appareil"
                "en" -> "Downloaded file not found"
                else -> "الملف غير موجود على الجهاز"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            refreshTickState.intValue++
            return
        }
        val vod = VodItem(
            id = rec.vodId,
            title = rec.title,
            category = if (rec.isSeries) "Series" else "Movie",
            rating = rec.rating,
            year = rec.year,
            posterUrl = rec.localPosterPath.ifBlank { rec.posterUrl },
            backdropUrl = rec.localPosterPath.ifBlank { rec.backdropUrl },
            streamUrls = emptyList(),
            isSeries = rec.isSeries
        )
        startActivity(Intent(this, ContentDetailActivity::class.java).apply {
            putExtra(ContentDetailActivity.EXTRA_VOD, vod)
            putExtra("offline_local_uri", playableUri)
            putExtra("offline_quality_label", rec.qualityLabel)
            putExtra("offline_subtitle_path", rec.localSubtitlePath)
            putExtra("offline_subtitle_lang", rec.subtitleLang)
            putExtra("offline_season", rec.season)
            putExtra("offline_episode", rec.episode)
        })
    }
}
