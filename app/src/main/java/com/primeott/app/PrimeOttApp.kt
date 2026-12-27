package com.primeott.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.common.ReyzoNotificationCenter
import com.primeott.app.presentation.friends.FriendsManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

class PrimeOttApp : Application() {
    private var startedActivityCount = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )
    private var foregroundPresenceActive = false

    private val appPresenceRunnable = object : Runnable {
        override fun run() {
            if (!foregroundPresenceActive || startedActivityCount <= 0) return
            appScope.launch {
                runCatching {
                    val authPrefs = getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
                    if (authPrefs.getBoolean("session_active", false) && !authPrefs.getBoolean("is_guest", false)) {
                        FriendsManager.sendLivePulse(this@PrimeOttApp)
                    }
                }
            }
            mainHandler.postDelayed(this, 18_000L)
        }
    }

    private fun startGlobalPresence() {
        if (foregroundPresenceActive) return
        foregroundPresenceActive = true
        mainHandler.removeCallbacks(appPresenceRunnable)
        mainHandler.postDelayed(appPresenceRunnable, 300L)
    }

    private fun stopGlobalPresence() {
        foregroundPresenceActive = false
        mainHandler.removeCallbacks(appPresenceRunnable)
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(base))
    }

    override fun onCreate() {
        super.onCreate()
        val lang = SessionManager.getLanguage(this)
        Locale.setDefault(Locale(lang))
        // Only apply AppCompat locales when actually different so Android 12+ never triggers a spurious restart!
        val currentTags = runCatching { AppCompatDelegate.getApplicationLocales().toLanguageTags() }.getOrDefault("")
        if (!currentTags.equals(lang, ignoreCase = true)) {
            runCatching { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang)) }
        }

        runCatching { com.primeott.app.presentation.common.AppFontManager.installOnApplication(this) }
        runCatching { com.primeott.app.data.local.SmartCacheManager.init(this) }
        runCatching { com.primeott.app.data.repository.OttRepository.hydrateFromSmartCache(lang) }
        runCatching { com.primeott.app.presentation.player.MovieDownloadManager.restorePersistedTasks(this) }
        runCatching { ReyzoNotificationCenter.ensureChannels(this) }
        runCatching { ReyzoNotificationCenter.schedulePeriodicWorker(this) }

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                val wasBackground = startedActivityCount == 0
                startedActivityCount++
                if (wasBackground) {
                    runCatching { ReyzoNotificationCenter.onAppForegrounded(this@PrimeOttApp) }
                    startGlobalPresence()
                }
            }
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0 && !activity.isChangingConfigurations) {
                    stopGlobalPresence()
                    FriendsManager.sendOfflineAsync(this@PrimeOttApp)
                    runCatching { ReyzoNotificationCenter.onAppBackgrounded(this@PrimeOttApp) }
                }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
