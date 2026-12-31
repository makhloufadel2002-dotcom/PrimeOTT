package com.primeott.app.presentation.onboarding

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.lifecycleScope
import com.primeott.app.BuildConfig
import com.primeott.app.MainActivity
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.databinding.ActivitySplashBinding
import com.primeott.app.presentation.auth.LoginActivity
import com.primeott.app.presentation.common.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * SplashActivity — دخلة سينمائية احترافية لتطبيق REYZO تعمل بسلاسة على الهواتف والتابلت وAndroid TV.
 * تقوم بتهيئة الكاش الذكي في الخلفية وتنتقل بسلاسة تامة إلى MainActivity أو LoginActivity.
 */
class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private val mainHandler = Handler(Looper.getMainLooper())
    private var navigated = false
    private val animators = mutableListOf<android.animation.Animator>()
    private var splashMediaPlayer: android.media.MediaPlayer? = null
    private var loaderProgressAnimator: ValueAnimator? = null
    private var currentLoaderFraction: Float = 0f

    companion object {
        private val startupSoundPlayedOnce = java.util.concurrent.atomic.AtomicBoolean(false)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Prevent restarting the app when returning from Home/Launcher while an existing task or MainActivity is alive
        val isLauncherIntent = intent?.action == Intent.ACTION_MAIN &&
            (intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true ||
                intent?.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) == true)
        if (!isTaskRoot && isLauncherIntent) {
            finish()
            return
        }
        if (MainActivity.isAlive && isLauncherIntent) {
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
            })
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
            finish()
            return
        }

        // Immersive edge-to-edge pitch-black cinema canvas
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupCinemaDrawables()
        val brandDisplayTf = com.primeott.app.presentation.common.AppFontManager.getTypefaceByRes(this, com.primeott.app.R.font.reyzo_brand_display)
        binding.tvSplashBrandRey.tag = com.primeott.app.presentation.common.AppFontManager.TAG_KEEP_CUSTOM_FONT
        binding.tvSplashBrandZo.tag = com.primeott.app.presentation.common.AppFontManager.TAG_KEEP_CUSTOM_FONT
        binding.tvSplashBrandRey.typeface = brandDisplayTf
        binding.tvSplashBrandZo.typeface = brandDisplayTf
        binding.tvSplashVersion.text = "REYZO  •  v${BuildConfig.VERSION_NAME}"
        playStartupChimeOnce()

        // Preload Home banners, TMDB title logos, sections, AI picks, and config during Splash
        OttRepository.initFavorites(this)
        val lang = SessionManager.getLanguage(this)
        var introMinimumReached = false
        var preloadCompleted = false

        fun maybeProceed() {
            if (introMinimumReached && preloadCompleted) {
                animateRedLoaderTo(1.0f, 180L)
                mainHandler.postDelayed({ launchNextScreen() }, 190L)
            }
        }

        animateRedLoaderTo(0.18f, 380L)

        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                OttRepository.preloadHomeExperience(applicationContext, lang) { stage ->
                    mainHandler.post {
                        if (!isFinishing && !isDestroyed) {
                            animateRedLoaderTo(stage.coerceIn(0.18f, 0.96f), 320L)
                        }
                    }
                }
            }
            mainHandler.post {
                preloadCompleted = true
                animateRedLoaderTo(0.96f, 220L)
                maybeProceed()
            }
        }

        playCinemaIntroChoreography()

        mainHandler.postDelayed({
            introMinimumReached = true
            if (!preloadCompleted) {
                animateRedLoaderTo(0.84f, 450L)
            }
            maybeProceed()
        }, 1650L)

        // Hard safety ceiling so slow/offline networks never stall Splash
        mainHandler.postDelayed({
            animateRedLoaderTo(1.0f, 150L)
            launchNextScreen()
        }, 3300L)
    }

    private fun playStartupChimeOnce() {
        if (!startupSoundPlayedOnce.compareAndSet(false, true)) return
        runCatching {
            val mp = android.media.MediaPlayer.create(applicationContext, com.primeott.app.R.raw.reyzo_splash_chime)
                ?: return
            splashMediaPlayer = mp
            mp.setVolume(0.55f, 0.55f)
            mp.setOnCompletionListener { player ->
                runCatching { player.release() }
                if (splashMediaPlayer === player) splashMediaPlayer = null
            }
            mp.setOnErrorListener { player, _, _ ->
                runCatching { player.release() }
                if (splashMediaPlayer === player) splashMediaPlayer = null
                true
            }
            mp.start()
        }
    }

    private fun animateRedLoaderTo(targetFraction: Float, durationMs: Long) {
        val clamped = targetFraction.coerceIn(currentLoaderFraction, 1f)
        val track = binding.splashRedProgressTrack
        val fill = binding.splashRedProgressFill
        val runAnim = {
            val trackW = track.width.takeIf { it > 0 } ?: (188 * resources.displayMetrics.density).toInt()
            val startF = currentLoaderFraction
            loaderProgressAnimator?.cancel()
            loaderProgressAnimator = ValueAnimator.ofFloat(startF, clamped).apply {
                duration = durationMs
                interpolator = FastOutSlowInInterpolator()
                addUpdateListener { va ->
                    val f = va.animatedValue as Float
                    currentLoaderFraction = f
                    val lp = fill.layoutParams
                    lp.width = (trackW * f).toInt().coerceAtLeast((6 * resources.displayMetrics.density).toInt())
                    fill.layoutParams = lp
                }
                start()
            }
        }
        if (track.width == 0) {
            track.post { if (!isFinishing && !isDestroyed) runAnim() }
        } else {
            runAnim()
        }
    }

    private fun setupCinemaDrawables() {
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        // 1. Deep radial crimson cinema spotlight
        binding.splashAmbientGlow.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(180).toFloat()
            colors = intArrayOf(
                Color.parseColor("#88E50914"),
                Color.parseColor("#2EE50914"),
                Color.TRANSPARENT
            )
        }

        // 1b. Horizontal anamorphic cinema lens flare streak
        binding.splashAnamorphicFlare.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#55E50914"),
                Color.parseColor("#E6FFFFFF"),
                Color.parseColor("#FFFF4D57"),
                Color.parseColor("#55E50914"),
                Color.TRANSPARENT
            )
        )

        // 2. Expanding concentric crimson & champagne-gold energy halo rings
        fun makePulseRing(strokeDp: Float, colorHex: String) = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke((strokeDp * d).toInt().coerceAtLeast(2), Color.parseColor(colorHex))
        }
        binding.splashGoldAuraRing.background = makePulseRing(1.2f, "#99FDE68A")
        binding.splashPulseRingOuter.background = makePulseRing(2.0f, "#9CE50914")
        binding.splashPulseRingInner.background = makePulseRing(1.5f, "#CCFF4D57")

        // 3. Rounded squircle outline for sculpted R emblem card
        binding.splashLogoCard.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(28).toFloat())
            }
        }
        binding.splashLogoCard.clipToOutline = true

        // 4. Specular diagonal light-sweep gleam bar
        binding.splashLightSweep.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#78FFFFFF"),
                Color.TRANSPARENT
            )
        )

        // 5. Laser-red glowing horizon beam under REYZO
        binding.splashLaserBeam.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#99E50914"),
                Color.parseColor("#FFFF3B47"),
                Color.parseColor("#99E50914"),
                Color.TRANSPARENT
            )
        ).apply {
            cornerRadius = dp(4).toFloat()
        }

        // 6. Luxury Red Bottom Loader Track, Fill & Sweeping Shimmer
        binding.splashRedProgressTrack.background = GradientDrawable().apply {
            setColor(Color.parseColor("#24FFFFFF"))
            cornerRadius = dp(99).toFloat()
        }
        binding.splashRedProgressTrack.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(99).toFloat())
            }
        }
        binding.splashRedProgressFill.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                Color.parseColor("#B91C1C"),
                Color.parseColor("#E50914"),
                Color.parseColor("#FF4D57")
            )
        ).apply {
            cornerRadius = dp(99).toFloat()
        }
        binding.splashRedProgressShimmer.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#88FFFFFF"),
                Color.TRANSPARENT
            )
        )
    }

    private fun playCinemaIntroChoreography() {
        val d = resources.displayMetrics.density
        val fastOutSlowIn = FastOutSlowInInterpolator()

        // Stage 1: Radial spotlight blooms with breathing heartbeat (0ms -> 950ms)
        binding.splashAmbientGlow.scaleX = 0.48f
        binding.splashAmbientGlow.scaleY = 0.48f
        val glowAnim = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.splashAmbientGlow, View.ALPHA, 0f, 0.96f),
                ObjectAnimator.ofFloat(binding.splashAmbientGlow, View.SCALE_X, 0.48f, 1.24f),
                ObjectAnimator.ofFloat(binding.splashAmbientGlow, View.SCALE_Y, 0.48f, 1.24f)
            )
            duration = 950L
            interpolator = DecelerateInterpolator(1.7f)
            start()
        }
        animators.add(glowAnim)

        // Stage 2: Sculpted R emblem 3D perspective tilt-to-flat arrival synced with Beat 1 -> Beat 2
        binding.splashLogoCard.cameraDistance = 9000f * d
        binding.splashLogoCard.rotationX = 24f
        binding.splashLogoCard.scaleX = 0.52f
        binding.splashLogoCard.scaleY = 0.52f
        binding.splashLogoCard.translationY = 22f * d
        val logoAnim = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.splashLogoCard, View.ALPHA, 0f, 1f).apply { duration = 380L },
                ObjectAnimator.ofFloat(binding.splashLogoCard, View.ROTATION_X, 24f, 0f).apply {
                    duration = 680L
                    interpolator = DecelerateInterpolator(2.0f)
                },
                ObjectAnimator.ofFloat(binding.splashLogoCard, View.SCALE_X, 0.52f, 1.0f).apply {
                    duration = 700L
                    interpolator = OvershootInterpolator(1.32f)
                },
                ObjectAnimator.ofFloat(binding.splashLogoCard, View.SCALE_Y, 0.52f, 1.0f).apply {
                    duration = 700L
                    interpolator = OvershootInterpolator(1.32f)
                },
                ObjectAnimator.ofFloat(binding.splashLogoCard, View.TRANSLATION_Y, 22f * d, 0f).apply {
                    duration = 620L
                    interpolator = fastOutSlowIn
                }
            )
            startDelay = 60L
            start()
        }
        animators.add(logoAnim)

        // Stage 2b: Anamorphic cinema lens flare slices across on Beat 2 (t=430ms)
        val flareAnim = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.splashAnamorphicFlare, View.SCALE_X, 0.05f, 1.15f),
                ObjectAnimator.ofFloat(binding.splashAnamorphicFlare, View.ALPHA, 0f, 0.95f, 0f)
            )
            duration = 620L
            startDelay = 420L
            interpolator = DecelerateInterpolator(1.8f)
            start()
        }
        animators.add(flareAnim)

        // Stage 3: Triple concentric energy pulse rings ripple outward on Beat 2 impact
        fun fireRing(view: View, delayMs: Long, targetScale: Float) {
            val ringSet = AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(view, View.SCALE_X, 0.85f, targetScale),
                    ObjectAnimator.ofFloat(view, View.SCALE_Y, 0.85f, targetScale),
                    ObjectAnimator.ofFloat(view, View.ALPHA, 0.80f, 0f)
                )
                duration = 960L
                startDelay = delayMs
                interpolator = DecelerateInterpolator(1.85f)
                start()
            }
            animators.add(ringSet)
        }
        fireRing(binding.splashPulseRingInner, 410L, 1.68f)
        fireRing(binding.splashPulseRingOuter, 520L, 2.02f)
        fireRing(binding.splashGoldAuraRing, 630L, 2.30f)

        // Stage 4: Specular metallic light sweep across the sculpted R (460ms -> 1040ms)
        val sweepAnim = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.splashLightSweep, View.TRANSLATION_X, -110f * d, 200f * d),
                ObjectAnimator.ofFloat(binding.splashLightSweep, View.ALPHA, 0f, 0.92f, 0f)
            )
            duration = 580L
            startDelay = 460L
            interpolator = fastOutSlowIn
            start()
        }
        animators.add(sweepAnim)

        // Stage 5: Kinetic REYZO wordmark reveal with scale pop + tightening letter-spacing
        binding.splashWordmarkRow.translationY = 16f * d
        binding.splashWordmarkRow.scaleX = 0.92f
        binding.splashWordmarkRow.scaleY = 0.92f
        val trackingAnim = ValueAnimator.ofFloat(0.42f, 0.14f).apply {
            duration = 620L
            startDelay = 490L
            interpolator = fastOutSlowIn
            addUpdateListener { va ->
                val spacing = va.animatedValue as Float
                binding.tvSplashBrandRey.letterSpacing = spacing
                binding.tvSplashBrandZo.letterSpacing = spacing
            }
            start()
        }
        animators.add(trackingAnim)

        val wordmarkAnim = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.splashWordmarkRow, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(binding.splashWordmarkRow, View.SCALE_X, 0.92f, 1f),
                ObjectAnimator.ofFloat(binding.splashWordmarkRow, View.SCALE_Y, 0.92f, 1f),
                ObjectAnimator.ofFloat(binding.splashWordmarkRow, View.TRANSLATION_Y, 16f * d, 0f)
            )
            duration = 560L
            startDelay = 490L
            interpolator = fastOutSlowIn
            start()
        }
        animators.add(wordmarkAnim)

        // Stage 6: Laser-red horizon beam shoots out from center (740ms -> 1220ms)
        val beamAnim = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.splashLaserBeam, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(binding.splashLaserBeam, View.SCALE_X, 0f, 1f)
            )
            duration = 480L
            startDelay = 740L
            interpolator = fastOutSlowIn
            start()
        }
        animators.add(beamAnim)

        // Stage 7: Tagline, Red Bottom Loader & version watermark fade in (820ms -> 1320ms)
        binding.tvSplashTagline.translationY = 10f * d
        val taglineAnim = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(binding.tvSplashTagline, View.ALPHA, 0f, 0.92f),
                ObjectAnimator.ofFloat(binding.tvSplashTagline, View.TRANSLATION_Y, 10f * d, 0f),
                ObjectAnimator.ofFloat(binding.splashRedProgressTrack, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(binding.tvSplashVersion, View.ALPHA, 0f, 0.72f)
            )
            duration = 440L
            startDelay = 820L
            interpolator = fastOutSlowIn
            start()
        }
        animators.add(taglineAnim)

        // Stage 8: Continuous glossy crimson sheen traveling across bottom red loader
        val shimmerAnim = ObjectAnimator.ofFloat(
            binding.splashRedProgressShimmer,
            View.TRANSLATION_X,
            -60f * d,
            210f * d
        ).apply {
            duration = 1050L
            startDelay = 850L
            repeatCount = ValueAnimator.INFINITE
            interpolator = fastOutSlowIn
            start()
        }
        animators.add(shimmerAnim)
    }

    private fun launchNextScreen() {
        if (navigated || isFinishing || isDestroyed) return
        navigated = true

        val prefs = getSharedPreferences("royal_auth_prefs", Context.MODE_PRIVATE)
        val hasSession = prefs.getBoolean("session_active", false) &&
            !prefs.getString("current_user", "").isNullOrEmpty()

        val targetCls = when {
            hasSession -> MainActivity::class.java
            !com.primeott.app.data.local.UserPreferencesManager.isOnboardingCompleted(this) -> OnboardingActivity::class.java
            else -> LoginActivity::class.java
        }
        val nextIntent = Intent(this, targetCls).apply {
            if (hasSession) {
                putExtra("logged_username", prefs.getString("current_user", "") ?: "")
                putExtra("is_guest", prefs.getBoolean("is_guest", false))
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            } else {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        }

        // Smooth cinema zoom-fade exit transition
        binding.splashBottomLoaderGroup.animate().alpha(0f).setDuration(180L).start()
        binding.splashBrandContainer.animate()
            .alpha(0f)
            .scaleX(1.06f)
            .scaleY(1.06f)
            .setDuration(220L)
            .withEndAction {
                if (!isFinishing && !isDestroyed) {
                    startActivity(nextIntent)
                    @Suppress("DEPRECATION")
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                    finish()
                }
            }
            .start()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { loaderProgressAnimator?.cancel() }
        loaderProgressAnimator = null
        animators.forEach { runCatching { it.cancel() } }
        animators.clear()
        runCatching {
            splashMediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        splashMediaPlayer = null
        super.onDestroy()
    }
}