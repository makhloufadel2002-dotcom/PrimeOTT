package com.primeott.app.presentation.onboarding

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.primeott.app.MainActivity
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.LiquidGlassDrawable
import com.primeott.app.presentation.common.LocaleHelper
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * WelcomeMagicActivity — شاشة انتقال سينمائية سحرية بعد إتمام تسجيل الدخول مباشرةً قبل الدخول إلى الرئيسية:
 * • تأثير بصري ساحر على الشعار الرسمي (توهج قرمزي، وميض معدني عابر، حلقات ضوئية متوسعة، وطفو ناعم)
 * • خلفية OLED مع شرارات ضوئية وأشعة شفق متحركة بـ 60fps بدون أي وزن على التطبيق
 * • رسالة "Welcome to Magic" باللغات الثلاث (العربية / الفرنسية / الإنجليزية) حسب لغة المستخدم المختارة
 */
class WelcomeMagicActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_USERNAME = "logged_username"
        const val EXTRA_IS_GUEST = "is_guest"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val animators = mutableListOf<Animator>()
    private var navigated = false
    private var canEarlySkip = false

    private lateinit var rootCanvas: FrameLayout
    private lateinit var magicStage: LinearLayout
    private lateinit var auroraView: MagicAuroraCanvasView
    private lateinit var spotlightGlow: View
    private lateinit var pulseRingInner: View
    private lateinit var pulseRingOuter: View
    private lateinit var logoGlassCard: FrameLayout
    private lateinit var lightSweep: View
    private lateinit var vipPill: LinearLayout
    private lateinit var tvMagicTitle: TextView
    private lateinit var laserBeam: View
    private lateinit var tvMagicSub: TextView
    private lateinit var loadingTrack: FrameLayout
    private lateinit var loadingFill: View

    private var loggedUsername: String = ""
    private var isGuest: Boolean = false
    private var lang: String = "ar"

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        loggedUsername = intent.getStringExtra(EXTRA_USERNAME).orEmpty()
        isGuest = intent.getBooleanExtra(EXTRA_IS_GUEST, false)
        lang = SessionManager.getLanguage(this).ifBlank { "ar" }

        buildUi()
        setContentView(rootCanvas)
        playMagicChoreography()

        mainHandler.postDelayed({ canEarlySkip = true }, 950L)
        mainHandler.postDelayed({ enterHomeWithZoom() }, 3450L)
    }

    private fun buildUi() {
        val fontBold = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_bold) }.getOrNull()
        val fontReg = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_egular) }.getOrNull()
        val fontDisplay = runCatching { ResourcesCompat.getFont(this, R.font.reyzo_brand_display) }.getOrNull()

        rootCanvas = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#05060A"))
            layoutDirection = if (lang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setOnClickListener {
                if (canEarlySkip) enterHomeWithZoom()
            }
        }

        // 1. Live GPU Magic Aurora & Floating Stardust Canvas (60fps, ultra-lightweight)
        auroraView = MagicAuroraCanvasView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        rootCanvas.addView(auroraView)

        // 2. Centered Cinematic Stage
        magicStage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(26), dp(24), dp(26), dp(24))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        // Logo Stage Frame (Spotlight + 2 Expanding Magic Rings + Obsidian Velvet Medallion + Specular Sweep)
        val logoHeroStage = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(dp(236), dp(236)).apply {
                bottomMargin = dp(18)
            }
        }

        spotlightGlow = View(this).apply {
            alpha = 0f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dpF(118f)
                colors = intArrayOf(
                    Color.parseColor("#99E50914"),
                    Color.parseColor("#30FF3B47"),
                    Color.TRANSPARENT
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(236), dp(236), Gravity.CENTER)
        }
        logoHeroStage.addView(spotlightGlow)

        fun makeMagicRing(strokeDp: Float, colorHex: String): View = View(this).apply {
            alpha = 0f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(dpF(strokeDp).toInt().coerceAtLeast(2), Color.parseColor(colorHex))
            }
            layoutParams = FrameLayout.LayoutParams(dp(138), dp(138), Gravity.CENTER)
        }
        pulseRingOuter = makeMagicRing(1.8f, "#A6E50914")
        pulseRingInner = makeMagicRing(1.4f, "#B8FFFFFF")
        logoHeroStage.addView(pulseRingOuter)
        logoHeroStage.addView(pulseRingInner)

        logoGlassCard = FrameLayout(this).apply {
            alpha = 0f
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#1E1F28"), Color.parseColor("#0D0E14"))
            ).apply {
                cornerRadius = dpF(32f)
                setStroke(dp(1), Color.parseColor("#44FFFFFF"))
            }
            elevation = dpF(20f)
            setPadding(dp(7), dp(7), dp(7), dp(7))
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(32f))
                }
            }
            clipToOutline = true
            layoutParams = FrameLayout.LayoutParams(dp(130), dp(130), Gravity.CENTER)
        }

        val ivLogo = ImageView(this).apply {
            setImageResource(R.drawable.reyzo_app_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(26f))
                }
            }
            clipToOutline = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        logoGlassCard.addView(ivLogo)

        // Specular diagonal metallic sweep beam across the logo
        lightSweep = View(this).apply {
            alpha = 0f
            rotation = 22f
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#88FFFFFF"),
                    Color.parseColor("#33FF6B73"),
                    Color.TRANSPARENT
                )
            )
            layoutParams = FrameLayout.LayoutParams(dp(58), dp(210), Gravity.CENTER)
        }
        logoGlassCard.addView(lightSweep)

        logoHeroStage.addView(logoGlassCard)
        magicStage.addView(logoHeroStage)

        // Sleek Obsidian VIP Pill with exclusive display font
        vipPill = LinearLayout(this).apply {
            alpha = 0f
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#1CE50914"))
                setStroke(dp(1), Color.parseColor("#59FF4D57"))
            }
            setPadding(dp(16), dp(6), dp(16), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        }
        vipPill.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_onb_3d_magic)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply {
                marginEnd = dp(8)
            }
        })
        vipPill.addView(TextView(this).apply {
            text = "REYZO VIP"
            textSize = 11f
            setTextColor(Color.parseColor("#FFE4E6"))
            typeface = fontDisplay ?: fontBold ?: Typeface.DEFAULT_BOLD
            letterSpacing = 0.18f
        })
        magicStage.addView(vipPill)

        // Main "Welcome to Magic" Title — localized in AR / FR / EN
        val magicTitle = when (lang) {
            "ar" -> "مرحباً بك في عالم السحر"
            "fr" -> "Bienvenue dans la Magie"
            else -> "Welcome to Magic"
        }
        tvMagicTitle = TextView(this).apply {
            alpha = 0f
            text = magicTitle
            textSize = if (lang == "ar") 30f else 31f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setShadowLayer(dpF(18f), 0f, dpF(3f), Color.parseColor("#AAE50914"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        magicStage.addView(tvMagicTitle)

        // Glowing crimson-pearl horizon beam
        laserBeam = View(this).apply {
            alpha = 0f
            scaleX = 0f
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.parseColor("#99E50914"),
                    Color.parseColor("#FFFFFFFF"),
                    Color.parseColor("#99E50914"),
                    Color.TRANSPARENT
                )
            ).apply { cornerRadius = 999f }
            layoutParams = LinearLayout.LayoutParams(dp(180), dp(3)).apply {
                bottomMargin = dp(14)
            }
        }
        magicStage.addView(laserBeam)

        // Personalized Localized Subtitle
        val displayName = loggedUsername.trim().takeIf {
            !isGuest && it.isNotBlank() && !it.equals("زائر", ignoreCase = true) && !it.equals("Guest", ignoreCase = true)
        }
        val magicSub = when (lang) {
            "ar" -> if (displayName != null) {
                "أهلاً بك يا $displayName • عالم السينما و REYZO AI جاهز لك"
            } else {
                "عالمك للسينما والبث المباشر وذكاء REYZO AI جاهز لك"
            }
            "fr" -> if (displayName != null) {
                "Ravi de vous voir, $displayName • Votre univers cinéma & IA est prêt"
            } else {
                "Votre univers cinéma, TV en direct & REYZO AI vous attend"
            }
            else -> if (displayName != null) {
                "Hello, $displayName • Your REYZO Cinema & AI universe awaits"
            } else {
                "Your cinema, live TV & REYZO AI universe awaits"
            }
        }
        tvMagicSub = TextView(this).apply {
            alpha = 0f
            text = magicSub
            textSize = 14f
            setTextColor(Color.parseColor("#E2E8F0"))
            typeface = fontReg ?: Typeface.DEFAULT
            gravity = Gravity.CENTER
            setLineSpacing(dpF(3f), 1f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(28) }
        }
        magicStage.addView(tvMagicSub)

        // Sleek frosted Liquid-Glass progress sweep indicator
        loadingTrack = FrameLayout(this).apply {
            alpha = 0f
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#24FFFFFF"))
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, 999f)
                }
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(dp(146), dp(4))
        }
        loadingFill = View(this).apply {
            pivotX = 0f
            scaleX = 0f
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#E50914"), Color.parseColor("#FF5C66"), Color.WHITE)
            ).apply { cornerRadius = 999f }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        loadingTrack.addView(loadingFill)
        magicStage.addView(loadingTrack)

        rootCanvas.addView(magicStage)
    }

    private fun playMagicChoreography() {
        val ease = FastOutSlowInInterpolator()

        // 1. Spotlight radial bloom (0 -> 900ms)
        spotlightGlow.scaleX = 0.45f
        spotlightGlow.scaleY = 0.45f
        animators.add(AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(spotlightGlow, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(spotlightGlow, View.SCALE_X, 0.45f, 1.18f),
                ObjectAnimator.ofFloat(spotlightGlow, View.SCALE_Y, 0.45f, 1.18f)
            )
            duration = 920L
            interpolator = DecelerateInterpolator(1.6f)
            start()
        })

        // 2. WOW Logo 3D Spring Entrance + slight dramatic twist settle (80 -> 800ms)
        logoGlassCard.scaleX = 0.38f
        logoGlassCard.scaleY = 0.38f
        logoGlassCard.rotation = -10f
        logoGlassCard.translationY = dpF(26f)
        animators.add(AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(logoGlassCard, View.ALPHA, 0f, 1f).apply { duration = 420L },
                ObjectAnimator.ofFloat(logoGlassCard, View.SCALE_X, 0.38f, 1.0f).apply {
                    duration = 740L
                    interpolator = OvershootInterpolator(1.35f)
                },
                ObjectAnimator.ofFloat(logoGlassCard, View.SCALE_Y, 0.38f, 1.0f).apply {
                    duration = 740L
                    interpolator = OvershootInterpolator(1.35f)
                },
                ObjectAnimator.ofFloat(logoGlassCard, View.ROTATION, -10f, 0f).apply {
                    duration = 700L
                    interpolator = DecelerateInterpolator(1.8f)
                },
                ObjectAnimator.ofFloat(logoGlassCard, View.TRANSLATION_Y, dpF(26f), 0f).apply {
                    duration = 640L
                    interpolator = ease
                }
            )
            startDelay = 80L
            start()
        })

        // 3. Gentle weightless levitation float on logo after entrance
        animators.add(ObjectAnimator.ofFloat(logoGlassCard, View.TRANSLATION_Y, 0f, -dpF(7f), 0f).apply {
            duration = 1900L
            startDelay = 820L
            repeatCount = ValueAnimator.INFINITE
            interpolator = ease
            start()
        })

        // 4. Dual Concentric Expanding Magic Shockwave Rings
        fun fireShockwave(ring: View, delayMs: Long, targetScale: Float) {
            animators.add(AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.85f, targetScale),
                    ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.85f, targetScale),
                    ObjectAnimator.ofFloat(ring, View.ALPHA, 0.85f, 0f)
                )
                duration = 1150L
                startDelay = delayMs
                interpolator = DecelerateInterpolator(1.9f)
                start()
            })
        }
        fireShockwave(pulseRingInner, 240L, 1.85f)
        fireShockwave(pulseRingOuter, 420L, 2.25f)

        // 5. Specular Metallic Light Sweep flashing across the logo
        animators.add(AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(lightSweep, View.TRANSLATION_X, -dpF(120f), dpF(165f)),
                ObjectAnimator.ofFloat(lightSweep, View.ALPHA, 0f, 0.92f, 0f)
            )
            duration = 680L
            startDelay = 520L
            interpolator = ease
            start()
        })

        // 6. VIP Pill + "Welcome to Magic" Kinetic Reveal
        vipPill.translationY = dpF(16f)
        animators.add(AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(vipPill, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(vipPill, View.TRANSLATION_Y, dpF(16f), 0f)
            )
            duration = 500L
            startDelay = 540L
            interpolator = ease
            start()
        })

        tvMagicTitle.translationY = dpF(22f)
        tvMagicTitle.scaleX = 0.92f
        tvMagicTitle.scaleY = 0.92f
        animators.add(AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(tvMagicTitle, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(tvMagicTitle, View.TRANSLATION_Y, dpF(22f), 0f),
                ObjectAnimator.ofFloat(tvMagicTitle, View.SCALE_X, 0.92f, 1f),
                ObjectAnimator.ofFloat(tvMagicTitle, View.SCALE_Y, 0.92f, 1f)
            )
            duration = 620L
            startDelay = 680L
            interpolator = DecelerateInterpolator(1.6f)
            start()
        })

        if (lang != "ar") {
            animators.add(ValueAnimator.ofFloat(0.22f, 0.04f).apply {
                duration = 720L
                startDelay = 680L
                interpolator = ease
                addUpdateListener { tvMagicTitle.letterSpacing = it.animatedValue as Float }
                start()
            })
        }

        // 7. Glowing Horizon Beam + Subtitle + Smooth Progress Bar
        animators.add(AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(laserBeam, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(laserBeam, View.SCALE_X, 0f, 1f)
            )
            duration = 520L
            startDelay = 920L
            interpolator = ease
            start()
        })

        tvMagicSub.translationY = dpF(14f)
        animators.add(AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(tvMagicSub, View.ALPHA, 0f, 0.95f),
                ObjectAnimator.ofFloat(tvMagicSub, View.TRANSLATION_Y, dpF(14f), 0f),
                ObjectAnimator.ofFloat(loadingTrack, View.ALPHA, 0f, 1f)
            )
            duration = 540L
            startDelay = 1040L
            interpolator = ease
            start()
        })

        animators.add(ObjectAnimator.ofFloat(loadingFill, View.SCALE_X, 0f, 1f).apply {
            duration = 1550L
            startDelay = 1080L
            interpolator = DecelerateInterpolator(1.2f)
            start()
        })
    }

    private fun enterHomeWithZoom() {
        if (navigated || isFinishing || isDestroyed) return
        navigated = true
        mainHandler.removeCallbacksAndMessages(null)

        val homeIntent = Intent(this, MainActivity::class.java).apply {
            putExtra("logged_username", loggedUsername)
            putExtra("is_guest", isGuest)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        magicStage.animate()
            .alpha(0f)
            .scaleX(1.10f)
            .scaleY(1.10f)
            .setDuration(260L)
            .setInterpolator(FastOutSlowInInterpolator())
            .withEndAction {
                if (!isFinishing && !isDestroyed) {
                    startActivity(homeIntent)
                    @Suppress("DEPRECATION")
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                    finish()
                }
            }
            .start()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (canEarlySkip && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) {
            enterHomeWithZoom()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        auroraView.stop()
        animators.forEach { runCatching { it.cancel() } }
        animators.clear()
        super.onDestroy()
    }
}

/**
 * MagicAuroraCanvasView — طبقة شفق سينمائي وشرارات سحرية عائمة بسرعة 60 إطار/ثانية بوزن شبه معدوم
 */
private class MagicAuroraCanvasView(context: Context) : View(context) {

    private data class Spark(
        var xFrac: Float,
        var yFrac: Float,
        val radiusDp: Float,
        val speedY: Float,
        val phase: Float,
        val isCrimson: Boolean
    )

    private val density = context.resources.displayMetrics.density
    private val sparks = List(42) {
        Spark(
            xFrac = Random.nextFloat(),
            yFrac = Random.nextFloat(),
            radiusDp = 1.2f + Random.nextFloat() * 2.6f,
            speedY = 0.045f + Random.nextFloat() * 0.085f,
            phase = Random.nextFloat() * (2f * PI.toFloat()),
            isCrimson = Random.nextFloat() < 0.42f
        )
    }

    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var progress = 0f

    private val ticker = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 6000L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            progress = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ticker.isStarted) ticker.start()
    }

    override fun onDetachedFromWindow() {
        ticker.cancel()
        super.onDetachedFromWindow()
    }

    fun stop() {
        ticker.cancel()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w * 0.5f
        val cy = h * 0.37f
        val maxR = min(w, h) * 0.72f

        // 1. Subtle rotating crimson/rose-gold magic light rays behind the logo
        val angleBase = progress * 360f
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(angleBase * 0.25f)
        for (i in 0 until 6) {
            canvas.save()
            canvas.rotate(i * 60f)
            rayPaint.shader = LinearGradient(
                0f, 0f, 0f, -maxR,
                intArrayOf(
                    if (i % 2 == 0) Color.parseColor("#28E50914") else Color.parseColor("#18FFFFFF"),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(-18f * density, -maxR, 18f * density, 0f, rayPaint)
            canvas.restore()
        }
        canvas.restore()

        // 2. Soft floating luminous stardust & rose-crimson magic embers
        val t = progress * (2f * PI.toFloat())
        for (s in sparks) {
            val y = ((s.yFrac - progress * s.speedY * 2.2f) % 1f + 1f) % 1f
            val x = s.xFrac + sin((t + s.phase).toDouble()).toFloat() * 0.018f
            val twinkle = 0.35f + 0.65f * ((sin((t * 2f + s.phase).toDouble()).toFloat() + 1f) * 0.5f)
            val edgeFade = (min(y, 1f - y) * 5f).coerceIn(0f, 1f)
            val alpha = (210f * twinkle * edgeFade).toInt().coerceIn(0, 255)

            val px = x * w
            val py = y * h
            val r = s.radiusDp * density

            // Glow halo
            sparkPaint.shader = RadialGradient(
                px, py, r * 3.2f,
                intArrayOf(
                    if (s.isCrimson) Color.argb(alpha, 255, 75, 90) else Color.argb(alpha, 255, 255, 255),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(px, py, r * 3.2f, sparkPaint)

            // Crisp bright star core
            sparkPaint.shader = null
            sparkPaint.color = Color.argb(alpha, 255, 255, 255)
            canvas.drawCircle(px, py, r * 0.7f, sparkPaint)
        }
    }
}
