package com.primeott.app.presentation.onboarding

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.primeott.app.R
import com.primeott.app.data.local.UserPreferencesManager
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.ReyzoAiRepository
import com.primeott.app.presentation.auth.LoginActivity
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LiquidGlassDrawable
import com.primeott.app.presentation.common.LocaleHelper

/**
 * OnboardingActivity — تجربة الترحيب التفاعلية الفاخرة VIP بعد شاشة الـ Splash مباشرة وقبل تسجيل الدخول:
 * تصميم Liquid Glass فاتح متوهج بدون أي زروقية داكنة وخفيف الأداء على كل الأجهزة:
 * 1. اختيار اللغة بأعلام رسمية (🇩🇿 الجزائر للعربية • 🇫🇷 فرنسا للفرنسية • 🇬🇧 بريطانيا للإنجليزية) وشعار التطبيق الرسمي
 * 2. تحديد الاهتمامات بأيقونات ثلاثية الأبعاد حقيقية (أفلام، مسلسلات، بث مباشر ورياضة، أنمي، سهرات جماعية)
 * 3. اختيار لغة الترجمة المفضلة بأعلام مع شارة CC + أجواء المشاهدة
 * 4. تعليم محرك REYZO AI ذوقك في الأفلام والمسلسلات ليخصّص "AI Picked For You" في الرئيسية
 * 5. ملخص فخم لتهيئة تجربتك والانتقال السلس لشاشة الدخول
 */
class OnboardingActivity : AppCompatActivity() {

    private val totalSteps = 5
    private var currentStep = 0 // 0..4

    private var selectedLang: String = "ar"
    private val selectedFocus = LinkedHashSet<String>()
    private var selectedSubLang: String = "ar"
    private var subLangTouchedByUser: Boolean = false
    private var selectedVibe: String = "solo"
    private val selectedGenres = LinkedHashSet<String>()
    private val selectedStyles = LinkedHashSet<String>()
    private var selectedQualityIdx: Int = 0 // 0=Auto, 1=4K, 2=1080p, 3=720p
    private var autoPlayNextEp: Boolean = true
    private var showFloatingAiOrb: Boolean = true
    private var selectedHomeBg: String = "dynamic"
    private var enableSmartAlerts: Boolean = true
    private var preferredStartTab: String = "HOME"

    private lateinit var rootCanvas: FrameLayout
    private lateinit var mainContainer: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var btnBack: TextView
    private lateinit var tvStepCounter: TextView
    private lateinit var btnSkip: TextView
    private lateinit var progressRow: LinearLayout
    private lateinit var progressBars: List<View>
    private lateinit var stepScroll: ScrollView
    private lateinit var stepContentHost: LinearLayout
    private lateinit var footerWrap: LinearLayout
    private lateinit var btnNext: TextView
    private lateinit var tvFooterHint: TextView
    private lateinit var ambientHalo: View

    private var haloAnimator: ValueAnimator? = null
    private var fontBold: Typeface? = null
    private var fontReg: Typeface? = null

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpF(v: Float): Float = v * resources.displayMetrics.density

    private fun tr(ar: String, fr: String, en: String): String = when (selectedLang) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge luxury OLED canvas matching Watch Together & Live TV
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        fontBold = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_bold) }.getOrNull()
        fontReg = runCatching { ResourcesCompat.getFont(this, R.font.product_sans_egular) }.getOrNull()

        selectedLang = SessionManager.getLanguage(this).ifBlank { "ar" }
        selectedSubLang = selectedLang
        selectedFocus.add("movies")
        selectedFocus.add("series")
        selectedGenres.add("action")
        selectedGenres.add("scifi")
        selectedStyles.add("latest")

        buildRootLayout()
        setContentView(rootCanvas)
        startAmbientHaloAnimation()
        renderStep(stepIndex = 0, forward = true, animate = false)
    }

    private fun buildRootLayout() {
        rootCanvas = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.wt_bg_screen)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Static frosted ambient light-refraction orbs behind Liquid Glass cards (0 FPS overhead during scroll)
        val ambientBackdrop = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRenderEffect(RenderEffect.createBlurEffect(64f, 64f, Shader.TileMode.CLAMP))
            }
        }

        // Upper breathing crimson spotlight orb
        ambientHalo = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dpF(210f)
                colors = intArrayOf(
                    Color.parseColor("#52E50914"),
                    Color.parseColor("#1FE50914"),
                    Color.TRANSPARENT
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(400), dp(400), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = -dp(110)
            }
        }
        ambientBackdrop.addView(ambientHalo)

        // Warm moody crimson-wine ambient blur orbs behind dark smoked frosted cards
        val midOrb = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dpF(175f)
                colors = intArrayOf(
                    Color.parseColor("#2EE50914"),
                    Color.parseColor("#14991B26"),
                    Color.TRANSPARENT
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(350), dp(350), Gravity.CENTER_VERTICAL or Gravity.END).apply {
                marginEnd = -dp(110)
            }
        }
        ambientBackdrop.addView(midOrb)

        val lowerLeftOrb = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dpF(160f)
                colors = intArrayOf(
                    Color.parseColor("#29C8102E"),
                    Color.parseColor("#0F7C1D2A"),
                    Color.TRANSPARENT
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(320), dp(320), Gravity.BOTTOM or Gravity.START).apply {
                marginStart = -dp(115)
                bottomMargin = dp(35)
            }
        }
        ambientBackdrop.addView(lowerLeftOrb)
        rootCanvas.addView(ambientBackdrop)

        val maxW = if (DeviceDisplayUtils.isLargeScreen(this)) dp(540) else ViewGroup.LayoutParams.MATCH_PARENT
        mainContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(maxW, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL)
            setPadding(dp(20), dp(14), dp(20), dp(16))
        }

        ViewCompat.setOnApplyWindowInsetsListener(mainContainer) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(
                dp(20) + sys.left,
                dp(14) + sys.top,
                dp(20) + sys.right,
                dp(16) + sys.bottom
            )
            insets
        }

        // 1. Top Navigation Bar (Back + Step Counter + Skip)
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
        }

        btnBack = TextView(this).apply {
            text = "‹"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = makeFrostedPillBg()
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            setOnClickListener {
                if (currentStep > 0) {
                    renderStep(currentStep - 1, forward = false, animate = true)
                }
            }
        }
        AnimUtils.attachPressBounce(btnBack)
        DeviceDisplayUtils.attachTvFocusEffect(btnBack, 1.08f, 19f, true)

        tvStepCounter = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        btnSkip = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = makeFrostedPillBg()
            setPadding(dp(15), dp(8), dp(15), dp(8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34))
            setOnClickListener { finishOnboardingAndGoToLogin(skipped = true) }
        }
        AnimUtils.attachPressBounce(btnSkip)
        DeviceDisplayUtils.attachTvFocusEffect(btnSkip, 1.06f, 17f, true)

        topBar.addView(btnBack)
        topBar.addView(tvStepCounter)
        topBar.addView(btnSkip)
        mainContainer.addView(topBar)

        // 2. 5-Segment Luxury Crimson Progress Bar
        progressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5)).apply {
                topMargin = dp(12)
                bottomMargin = dp(10)
            }
        }
        val bars = ArrayList<View>(totalSteps)
        for (i in 0 until totalSteps) {
            val seg = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    if (i < totalSteps - 1) marginEnd = dp(6)
                }
            }
            bars.add(seg)
            progressRow.addView(seg)
        }
        progressBars = bars
        mainContainer.addView(progressRow)

        // 3. Scrollable Step Body
        stepScroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        stepContentHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(8), 0, dp(18))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        stepScroll.addView(stepContentHost)
        mainContainer.addView(stepScroll)

        // 4. Sticky Luxury Crimson Footer CTA
        footerWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(8), 0, dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        tvFooterHint = TextView(this).apply {
            textSize = 11.5f
            setTextColor(Color.parseColor("#B8C2D4"))
            typeface = fontReg ?: Typeface.DEFAULT
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        btnNext = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = makeCrimsonCtaBg()
            elevation = dpF(8f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
            setOnClickListener {
                if (currentStep < totalSteps - 1) {
                    renderStep(currentStep + 1, forward = true, animate = true)
                } else {
                    finishOnboardingAndGoToLogin(skipped = false)
                }
            }
        }
        AnimUtils.attachPressBounce(btnNext)
        DeviceDisplayUtils.attachTvFocusEffect(btnNext, 1.03f, 26f, true)

        footerWrap.addView(tvFooterHint)
        footerWrap.addView(btnNext)
        mainContainer.addView(footerWrap)

        rootCanvas.addView(mainContainer)
    }

    private fun startAmbientHaloAnimation() {
        haloAnimator?.cancel()
        haloAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3200L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                ambientHalo.scaleX = 0.94f + 0.14f * f
                ambientHalo.scaleY = 0.94f + 0.14f * f
                ambientHalo.alpha = 0.72f + 0.28f * f
            }
            start()
        }
    }

    private fun applyLiveLayoutDirection() {
        val dir = if (selectedLang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        mainContainer.layoutDirection = dir
        stepContentHost.layoutDirection = dir
        btnBack.text = if (selectedLang == "ar") "›" else "‹"
    }

    private fun updateChromeTexts() {
        applyLiveLayoutDirection()
        btnBack.visibility = if (currentStep > 0) View.VISIBLE else View.INVISIBLE
        btnSkip.visibility = if (currentStep < totalSteps - 1) View.VISIBLE else View.INVISIBLE
        btnSkip.text = tr("تخطي", "Passer", "Skip")
        tvStepCounter.text = "${currentStep + 1} / $totalSteps"

        progressBars.forEachIndexed { idx, seg ->
            val bg = GradientDrawable().apply { cornerRadius = 999f }
            when {
                idx < currentStep -> bg.setColor(Color.parseColor("#E50914"))
                idx == currentStep -> {
                    bg.colors = intArrayOf(Color.parseColor("#FF4B55"), Color.parseColor("#E50914"))
                    bg.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                }
                else -> bg.setColor(Color.parseColor("#2EFFFFFF"))
            }
            seg.background = bg
        }

        btnNext.text = when (currentStep) {
            totalSteps - 1 -> tr("ابدأ تجربتك في REYZO  ←", "Commencer sur REYZO  →", "Start Your REYZO Experience  →")
            else -> tr("متابعة  ←", "Continuer  →", "Continue  →")
        }

        tvFooterHint.text = when (currentStep) {
            0 -> tr("يمكنك تغيير اللغة في أي وقت من الإعدادات", "Modifiable à tout moment dans les paramètres", "You can change language anytime in Settings")
            1 -> tr("اختر ما يناسبك — يمكنك اختيار أكثر من خيار", "Sélectionnez un ou plusieurs choix", "Select one or multiple interests")
            2 -> tr("سيقوم المشغّل بتفعيل ترجمتك المفضلة تلقائياً", "Vos sous-titres préférés seront activés automatiquement", "The player will auto-select your preferred subtitles")
            3 -> tr("✦ هذه الاختيارات تُدرّب REYZO AI ليقترح لك أفضل الأفلام في الرئيسية", "✦ Vos choix calibrent REYZO AI pour votre écran d'accueil", "✦ Your picks train REYZO AI for \"AI Picked For You\" on Home")
            else -> tr("تم تجهيز ملفك الذكي بنجاح — سجّل الدخول أو جرّب كضيف", "Profil IA calibré — connectez-vous ou essayez en invité", "Your AI profile is calibrated — sign in or try Guest mode")
        }
    }

    private fun renderStep(stepIndex: Int, forward: Boolean, animate: Boolean) {
        currentStep = stepIndex.coerceIn(0, totalSteps - 1)
        updateChromeTexts()
        stepScroll.scrollTo(0, 0)

        stepContentHost.removeAllViews()
        when (currentStep) {
            0 -> buildStep1Language()
            1 -> buildStep2Interests()
            2 -> buildStep3SubtitlesAndVibe()
            3 -> buildStep4AiMovieTaste()
            4 -> buildStep5VipReadySummary()
        }

        if (animate) {
            val slideFrom = dpF(if (forward) 32f else -32f) * (if (selectedLang == "ar") -1f else 1f)
            stepContentHost.alpha = 0f
            stepContentHost.translationX = slideFrom
            stepContentHost.scaleX = 0.97f
            stepContentHost.scaleY = 0.97f
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(stepContentHost, View.ALPHA, 0f, 1f),
                    ObjectAnimator.ofFloat(stepContentHost, View.TRANSLATION_X, slideFrom, 0f),
                    ObjectAnimator.ofFloat(stepContentHost, View.SCALE_X, 0.97f, 1f),
                    ObjectAnimator.ofFloat(stepContentHost, View.SCALE_Y, 0.97f, 1f)
                )
                duration = 280L
                interpolator = DecelerateInterpolator(1.6f)
                start()
            }
        }
    }

    // ==================== STEP 1: VIP WELCOME & LANGUAGE (OFFICIAL FLAGS + APP LOGO) ====================
    private fun buildStep1Language() {
        // Official REYZO App Logo inside luminous Liquid-Glass frame (refined compact proportion)
        val logoWrap = FrameLayout(this).apply {
            background = LiquidGlassDrawable(
                cornerRadiusPx = dpF(22f),
                style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
                strokeWidthPx = dpF(1.25f)
            )
            elevation = dpF(12f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(dp(74), dp(74)).apply {
                topMargin = dp(4)
                bottomMargin = dp(10)
            }
        }
        val ivLogo = ImageView(this).apply {
            setImageResource(R.drawable.reyzo_app_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dpF(19f))
                }
            }
            clipToOutline = true
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        logoWrap.addView(ivLogo)
        stepContentHost.addView(logoWrap)

        // VIP Pill Badge
        stepContentHost.addView(makeStepBadge(tr("✦  أهلاً بك في عالم REYZO VIP", "✦  BIENVENUE SUR REYZO VIP", "✦  WELCOME TO REYZO VIP")))

        stepContentHost.addView(
            makeHeadline(
                tr("اختر لغتك المفضلة", "Choisissez votre langue", "Choose Your Language")
            )
        )
        stepContentHost.addView(
            makeSubtitle(
                tr(
                    "دعنا نخصّص لك تجربة سينمائية وبث مباشر وذكاء اصطناعي على مقاسك بالضبط.",
                    "Personnalisons votre cinéma, TV en direct et REYZO AI selon vos envies.",
                    "Let us tailor your cinema, live TV & REYZO AI experience just for you."
                )
            )
        )

        data class LangCard(
            val code: String,
            @DrawableRes val flagRes: Int,
            val nativeName: String,
            val desc: String
        )
        val langs = listOf(
            LangCard("ar", R.drawable.ic_flag_dz, "العربية", "واجهة عربية كاملة • ترجمة فورية • REYZO AI"),
            LangCard("fr", R.drawable.ic_flag_fr, "Français", "Interface fluide • Sous-titres FR • REYZO AI"),
            LangCard("en", R.drawable.ic_flag_gb, "English", "Full English UI • Instant subtitles • REYZO AI")
        )

        langs.forEach { lang ->
            val isSel = (selectedLang == lang.code)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (isSel) makeSelectedCardBg(18f) else makeNormalCardBg(18f)
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(9) }
                setOnClickListener {
                    if (selectedLang != lang.code) {
                        selectedLang = lang.code
                        SessionManager.setLanguage(this@OnboardingActivity, lang.code)
                        if (!subLangTouchedByUser) {
                            selectedSubLang = lang.code
                        }
                        renderStep(0, forward = true, animate = false)
                    }
                }
            }

            // Crisp Official Circular Country Flag inside dark smoked obsidian halo
            val flagPod = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSel) Color.parseColor("#4DE50914") else Color.parseColor("#80161318"))
                    setStroke(dp(1).coerceAtLeast(1), if (isSel) Color.parseColor("#B8FF4D57") else Color.parseColor("#29FFFFFF"))
                }
                setPadding(dp(3), dp(3), dp(3), dp(3))
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginEnd = dp(12)
                }
            }
            flagPod.addView(ImageView(this).apply {
                setImageResource(lang.flagRes)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            })

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(this).apply {
                text = lang.nativeName
                textSize = 15.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            textCol.addView(TextView(this).apply {
                text = lang.desc
                textSize = 11f
                setTextColor(if (isSel) Color.parseColor("#FFE4E6") else Color.parseColor("#CBD5E1"))
                typeface = fontReg ?: Typeface.DEFAULT
                setPadding(0, dp(2), 0, 0)
            })

            card.addView(flagPod)
            card.addView(textCol)
            card.addView(makeCheckCircle(isSel))
            AnimUtils.attachPressBounce(card)
            DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 18f, true)
            stepContentHost.addView(card)
        }
    }

    // ==================== STEP 2: CONTENT INTERESTS (REAL 3D STUDIO ICONS + LIQUID GLASS) ====================
    private fun buildStep2Interests() {
        stepContentHost.addView(makeStepBadge(tr("اهتماماتك", "VOS CENTRES D'INTÉRÊT", "YOUR INTERESTS")))
        stepContentHost.addView(
            makeHeadline(
                tr("بماذا تهتم أكثر في REYZO؟", "Que préférez-vous regarder ?", "What Do You Love Watching?")
            )
        )
        stepContentHost.addView(
            makeSubtitle(
                tr(
                    "اختر المحتوى الذي تفضّله لنرتّب لك تجربة مخصّصة بالكامل.",
                    "Sélectionnez vos univers favoris pour une expérience sur mesure.",
                    "Pick your favorite entertainment modes so REYZO adapts to you."
                )
            )
        )

        data class FocusItem(
            val key: String,
            @DrawableRes val iconRes: Int,
            val title: String,
            val sub: String
        )
        val items = listOf(
            FocusItem(
                "movies", R.drawable.ic_onb_3d_movies,
                tr("الأفلام والسينما", "Films & Cinéma", "Movies & Cinema"),
                tr("أحدث الإصدارات بجودة 4K مع ترجمة فورية", "Dernières sorties 4K & sous-titres instantanés", "Latest blockbusters, 4K & instant subtitles")
            ),
            FocusItem(
                "series", R.drawable.ic_onb_3d_series,
                tr("المسلسلات والمواسم", "Séries & Saisons", "TV Series & Shows"),
                tr("أشهر المسلسلات العالمية والعربية كاملة", "Séries cultes & plateformes mondiales", "Binge-worthy shows from top platforms")
            ),
            FocusItem(
                "live_tv", R.drawable.ic_onb_3d_sports,
                tr("البث المباشر والرياضة", "TV en Direct & Sport", "Live TV & Sports"),
                tr("قنوات رياضية وعالمية بدون تقطيع وبجودة ذكية", "Matchs en direct, beIN & chaînes monde", "Zero-freeze live channels & match days")
            ),
            FocusItem(
                "anime", R.drawable.ic_onb_3d_anime,
                tr("الأنمي والرسوم المتحركة", "Animé & Animation", "Anime & Animation"),
                tr("أفضل أعمال الأنمي وأفلام العائلة", "Top animés japonais & animation", "Top Japanese anime & animated worlds")
            ),
            FocusItem(
                "watch_party", R.drawable.ic_onb_3d_vip,
                tr("المشاهدة الجماعية مع الأصدقاء", "Watch Together entre amis", "Watch Parties with Friends"),
                tr("شاهد نفس الفيلم أو المباراة مع صوت ودردشة حية", "Regardez en sync avec chat vocal", "Stream together in real-time sync & voice")
            )
        )

        items.forEach { item ->
            val isSel = selectedFocus.contains(item.key)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (isSel) makeSelectedCardBg(15f) else makeNormalCardBg(15f)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(7) }
                setOnClickListener {
                    if (selectedFocus.contains(item.key)) {
                        if (selectedFocus.size > 1) selectedFocus.remove(item.key)
                    } else {
                        selectedFocus.add(item.key)
                    }
                    renderStep(1, forward = true, animate = false)
                }
            }

            // Compact 3D icon pod so all 5 options + start screen fit cleanly on screen
            val iconPod = make3dIconPod(item.iconRes, isSel, sizeDp = 36, padDp = 5)

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = item.title
                textSize = 13.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this).apply {
                text = item.sub
                textSize = 10.5f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setTextColor(if (isSel) Color.parseColor("#FFE4E6") else Color.parseColor("#CBD5E1"))
                typeface = fontReg ?: Typeface.DEFAULT
                setPadding(0, dp(1), 0, 0)
            })

            card.addView(iconPod)
            card.addView(col)
            card.addView(makeCheckCircle(isSel))
            AnimUtils.attachPressBounce(card)
            DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 15f, true)
            stepContentHost.addView(card)
        }

        // Default Launch Screen (Home / Library / Live TV) — compact row
        stepContentHost.addView(TextView(this).apply {
            text = tr("الشاشة الافتراضية عند فتح التطبيق", "Écran d'ouverture par défaut", "Default Opening Screen")
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
                bottomMargin = dp(6)
            }
        })
        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        listOf(
            "HOME" to tr("الرئيسية", "Accueil", "Home"),
            "LIBRARY" to tr("المكتبة", "Bibliothèque", "Library"),
            "LIVE" to tr("البث المباشر", "Live TV", "Live TV")
        ).forEachIndexed { i, (key, title) ->
            val isSel = preferredStartTab == key
            val pill = TextView(this).apply {
                text = title
                textSize = 12f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = if (isSel) makeSelectedCardBg(12f) else makeNormalCardBg(12f)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < 2) marginEnd = dp(8)
                }
                setOnClickListener {
                    preferredStartTab = key
                    renderStep(1, forward = true, animate = false)
                }
            }
            AnimUtils.attachPressBounce(pill)
            tabRow.addView(pill)
        }
        stepContentHost.addView(tabRow)
    }

    // ==================== STEP 3: SUBTITLES (FLAGS + CC BADGE) & VIEWING VIBE (3D ICONS) ====================
    private fun buildStep3SubtitlesAndVibe() {
        stepContentHost.addView(makeStepBadge(tr("الترجمة وأسلوب المشاهدة", "SOUS-TITRES & AMBIANCE", "SUBTITLES & VIBE")))
        stepContentHost.addView(
            makeHeadline(
                tr("ما هي لغة الترجمة المفضلة لديك؟", "Langue de sous-titres préférée ?", "Preferred Subtitle Language?")
            )
        )
        stepContentHost.addView(
            makeSubtitle(
                tr(
                    "سنبحث عنها ونفعّلها تلقائياً عند تشغيل أي فيلم أو مسلسل.",
                    "Nous l'activerons automatiquement sur vos films et séries.",
                    "We'll automatically load & enable your chosen subtitles on every movie."
                )
            )
        )

        data class SubChoice(
            val code: String,
            @DrawableRes val iconRes: Int,
            val showCcBadge: Boolean,
            val label: String
        )
        val subs = listOf(
            SubChoice("ar", R.drawable.ic_flag_dz, true, tr("الترجمة العربية تلقائياً", "Sous-titres Arabes (العربية)", "Arabic Subtitles (العربية)")),
            SubChoice("fr", R.drawable.ic_flag_fr, true, tr("الترجمة الفرنسية (Français)", "Sous-titres Français auto", "French Subtitles (Français)")),
            SubChoice("en", R.drawable.ic_flag_gb, true, tr("الترجمة الإنجليزية (English)", "Sous-titres Anglais (English)", "English Subtitles auto")),
            SubChoice("off", R.drawable.ic_onb_3d_audio, false, tr("بدون ترجمة (الصوت الأصلي)", "Sans sous-titres (VO)", "Off — Original Audio"))
        )

        subs.forEach { s ->
            val isSel = (selectedSubLang == s.code)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (isSel) makeSelectedCardBg() else makeNormalCardBg()
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(9) }
                setOnClickListener {
                    subLangTouchedByUser = true
                    selectedSubLang = s.code
                    renderStep(2, forward = true, animate = false)
                }
            }

            // Flag / 3D Headphone icon with subtle crisp CC badge for subtitle languages
            val iconWrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                    marginEnd = dp(13)
                }
            }
            val podBg = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    shape = if (s.showCcBadge) GradientDrawable.OVAL else GradientDrawable.RECTANGLE
                    if (!s.showCcBadge) cornerRadius = dpF(13f)
                    setColor(if (isSel) Color.parseColor("#4DE50914") else Color.parseColor("#80161318"))
                    setStroke(dp(1).coerceAtLeast(1), if (isSel) Color.parseColor("#B8FF4D57") else Color.parseColor("#29FFFFFF"))
                }
                setPadding(dp(if (s.showCcBadge) 3 else 6), dp(if (s.showCcBadge) 3 else 6), dp(if (s.showCcBadge) 3 else 6), dp(if (s.showCcBadge) 3 else 6))
                layoutParams = FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER)
            }
            podBg.addView(ImageView(this).apply {
                setImageResource(s.iconRes)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            })
            iconWrap.addView(podBg)

            if (s.showCcBadge) {
                val ccTag = TextView(this).apply {
                    text = "CC"
                    textSize = 7.5f
                    setTextColor(Color.WHITE)
                    typeface = fontBold ?: Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    background = GradientDrawable().apply {
                        cornerRadius = dpF(5f)
                        setColor(if (isSel) Color.parseColor("#FFE50914") else Color.parseColor("#E614141A"))
                        setStroke(dp(1), Color.parseColor("#AAFFFFFF"))
                    }
                    setPadding(dp(4), dp(1), dp(4), dp(1))
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM or Gravity.END
                    )
                }
                iconWrap.addView(ccTag)
            }

            val label = TextView(this).apply {
                text = s.label
                textSize = 14f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            card.addView(iconWrap)
            card.addView(label)
            card.addView(makeCheckCircle(isSel))
            AnimUtils.attachPressBounce(card)
            DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 20f, true)
            stepContentHost.addView(card)
        }

        // Watch Vibe mini section with real 3D icons inside Liquid Glass tiles
        stepContentHost.addView(TextView(this).apply {
            text = tr("كيف تشاهد غالباً؟", "Comment regardez-vous ?", "How do you usually watch?")
            textSize = 13.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(9)
            }
        })

        val vibeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val vibes = listOf(
            Triple("solo", tr("بمفردي", "En solo", "Solo"), R.drawable.ic_onb_3d_solo),
            Triple("family", tr("مع العائلة", "En famille", "Family"), R.drawable.ic_onb_3d_family),
            Triple("friends", tr("مع الأصدقاء", "Entre amis", "Friends"), R.drawable.ic_onb_3d_friends)
        )
        vibes.forEachIndexed { i, (key, title, iconRes) ->
            val isSel = (selectedVibe == key)
            val vibeCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = if (isSel) makeSelectedCardBg(18f) else makeNormalCardBg(18f)
                setPadding(dp(8), dp(11), dp(8), dp(11))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < vibes.lastIndex) marginEnd = dp(8)
                }
                setOnClickListener {
                    selectedVibe = key
                    renderStep(2, forward = true, animate = false)
                }
            }
            vibeCard.addView(ImageView(this).apply {
                setImageResource(iconRes)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                    bottomMargin = dp(5)
                }
            })
            vibeCard.addView(TextView(this).apply {
                text = title
                textSize = 12f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
            })
            AnimUtils.attachPressBounce(vibeCard)
            DeviceDisplayUtils.attachTvFocusEffect(vibeCard, 1.04f, 18f, true)
            vibeRow.addView(vibeCard)
        }
        stepContentHost.addView(vibeRow)

        // Default Streaming Quality (real app-wide quality preference!)
        stepContentHost.addView(TextView(this).apply {
            text = tr("جودة التشغيل الافتراضية", "Qualité vidéo par défaut", "Default Streaming Quality")
            textSize = 13f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
                bottomMargin = dp(8)
            }
        })
        val qRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        listOf(
            0 to tr("تلقائي ذكي", "Auto", "Smart Auto"),
            1 to "4K UHD",
            2 to "1080p FHD",
            3 to "720p HD"
        ).forEachIndexed { idx, (qVal, label) ->
            val isSel = selectedQualityIdx == qVal
            val chip = TextView(this).apply {
                text = label
                textSize = 11.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = if (isSel) makeSelectedCardBg(14f) else makeNormalCardBg(14f)
                setPadding(dp(4), dp(10), dp(4), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < 3) marginEnd = dp(6)
                }
                setOnClickListener {
                    selectedQualityIdx = qVal
                    renderStep(2, forward = true, animate = false)
                }
            }
            AnimUtils.attachPressBounce(chip)
            qRow.addView(chip)
        }
        stepContentHost.addView(qRow)

        // Auto-Play Next Episode toggle card
        val autoNextCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = if (autoPlayNextEp) makeSelectedCardBg(16f) else makeNormalCardBg(16f)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            }
            setOnClickListener {
                autoPlayNextEp = !autoPlayNextEp
                renderStep(2, forward = true, animate = false)
            }
        }
        val autoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        autoCol.addView(TextView(this).apply {
            text = tr("التشغيل التلقائي للحلقة التالية", "Lecture auto de l'épisode suivant", "Auto-Play Next Episode")
            textSize = 13.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
        })
        autoCol.addView(TextView(this).apply {
            text = tr("الانتقال تلقائياً للحلقة الموالية في المسلسلات", "Enchaîner automatiquement les épisodes", "Automatically play the next episode in series")
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = fontReg ?: Typeface.DEFAULT
        })
        autoNextCard.addView(autoCol)
        autoNextCard.addView(makeCheckCircle(autoPlayNextEp))
        stepContentHost.addView(autoNextCard)
    }

    // ==================== STEP 4: TRAIN REYZO AI ON MOVIE & SERIES TASTE ====================
    private fun buildStep4AiMovieTaste() {
        val aiBadge = TextView(this).apply {
            text = tr("✦  تخصيص ذكاء REYZO AI", "✦  CALIBRATION REYZO AI", "✦  PERSONALIZE REYZO AI")
            textSize = 11.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            setBackgroundResource(R.drawable.bg_ai_pill_glow)
            setPadding(dp(15), dp(6), dp(15), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        stepContentHost.addView(aiBadge)

        stepContentHost.addView(
            makeHeadline(
                tr("ما نوع الأفلام والمسلسلات التي تعشقها؟", "Quels genres adorez-vous ?", "What Movie & Series Genres Do You Love?")
            )
        )
        stepContentHost.addView(
            makeSubtitle(
                tr(
                    "سيرسل REYZO اختياراتك مباشرة إلى الذكاء الاصطناعي ليعرض لك في الصفحة الرئيسية أفلاماً ومسلسلات تناسب ذوقك 100%.",
                    "REYZO AI utilisera vos goûts pour remplir \"Sélectionné pour vous\" sur l'accueil.",
                    "Your picks feed directly into REYZO AI so Home's \"AI Picked For You\" matches your exact taste."
                )
            )
        )

        val genres = listOf(
            "action" to tr("أكشن ومغامرة", "Action & Aventure", "Action & Adventure"),
            "scifi" to tr("خيال علمي وفضاء", "Sci-Fi & Espace", "Sci-Fi & Space"),
            "thriller" to tr("جريمة وإثارة", "Crime & Thriller", "Crime & Thriller"),
            "comedy" to tr("كوميديا", "Comédie", "Comedy"),
            "drama" to tr("دراما وقصص مؤثرة", "Drame", "Drama"),
            "horror" to tr("رعب وغموض", "Horreur & Mystère", "Horror & Mystery"),
            "romance" to tr("رومانسي", "Romance", "Romance"),
            "anime" to tr("أنمي", "Animé", "Anime"),
            "documentary" to tr("وثائقي وقصص حقيقية", "Documentaire", "Documentary"),
            "family" to tr("عائلي وكرتون", "Famille & Kids", "Family & Kids")
        )

        var idx = 0
        while (idx < genres.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            for (col in 0..1) {
                if (idx < genres.size) {
                    val (key, label) = genres[idx]
                    val isSel = selectedGenres.contains(key)
                    val chip = TextView(this).apply {
                        text = if (isSel) "✓  $label" else label
                        textSize = 12.5f
                        setTextColor(Color.WHITE)
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        maxLines = 1
                        background = if (isSel) makeActiveChipBg() else makeNormalChipBg()
                        setPadding(dp(10), dp(12), dp(10), dp(12))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (col == 0) marginEnd = dp(8)
                        }
                        setOnClickListener {
                            if (selectedGenres.contains(key)) {
                                if (selectedGenres.size > 1) selectedGenres.remove(key)
                            } else {
                                selectedGenres.add(key)
                            }
                            renderStep(3, forward = true, animate = false)
                        }
                    }
                    AnimUtils.attachPressBounce(chip)
                    DeviceDisplayUtils.attachTvFocusEffect(chip, 1.04f, 20f, true)
                    row.addView(chip)
                    idx++
                }
            }
            stepContentHost.addView(row)
        }

        stepContentHost.addView(TextView(this).apply {
            text = tr("أي أسلوب تفضّل في التوصيات؟", "Quel style de films préférez-vous ?", "Preferred recommendation style?")
            textSize = 13f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(8)
            }
        })

        val styles = listOf(
            "latest" to tr("أحدث الإصدارات", "Nouveautés 2024-26", "Latest Hits"),
            "classics" to tr("أعلى التقييمات +8", "Chef-d'œuvres 8.0+", "Top Rated 8.0+"),
            "mind_bending" to tr("نهايات صادمة وذكية", "Scénarios à twists", "Mind-Bending"),
            "hidden_gems" to tr("جواهر مخفية", "Pépites cachées", "Hidden Gems")
        )
        var sIdx = 0
        while (sIdx < styles.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            for (col in 0..1) {
                if (sIdx < styles.size) {
                    val (key, label) = styles[sIdx]
                    val isSel = selectedStyles.contains(key)
                    val chip = TextView(this).apply {
                        text = if (isSel) "✦  $label" else label
                        textSize = 11.5f
                        setTextColor(Color.WHITE)
                        typeface = fontBold ?: Typeface.DEFAULT_BOLD
                        gravity = Gravity.CENTER
                        maxLines = 1
                        background = if (isSel) makeAiActiveChipBg() else makeNormalChipBg()
                        setPadding(dp(8), dp(10), dp(8), dp(10))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (col == 0) marginEnd = dp(8)
                        }
                        setOnClickListener {
                            if (selectedStyles.contains(key)) {
                                selectedStyles.remove(key)
                            } else {
                                selectedStyles.add(key)
                            }
                            renderStep(3, forward = true, animate = false)
                        }
                    }
                    AnimUtils.attachPressBounce(chip)
                    DeviceDisplayUtils.attachTvFocusEffect(chip, 1.04f, 18f, true)
                    row.addView(chip)
                    sIdx++
                }
            }
            stepContentHost.addView(row)
        }

        // Real App Customization Controls (Home Backdrop + Floating AI Button + Alerts)
        stepContentHost.addView(TextView(this).apply {
            text = tr("تخصيص مظهر التطبيق والذكاء الاصطناعي", "Apparence de l'application & IA", "App Experience & Controls")
            textSize = 13f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(12)
                bottomMargin = dp(8)
            }
        })

        // 1. Home Backdrop Mode (Dynamic vs Obsidian Static)
        val bgRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        listOf(
            "dynamic" to tr("خلفية متغيرة حسب الفيلم", "Fond dynamique cinéma", "Dynamic Cinema Backdrop"),
            "static" to tr("خلفية داكنة فاخرة ثابتة", "Fond obsidienne fixe", "Obsidian Static Backdrop")
        ).forEachIndexed { idx, (key, title) ->
            val isSel = selectedHomeBg == key
            val pill = TextView(this).apply {
                text = title
                textSize = 11.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = if (isSel) makeSelectedCardBg(14f) else makeNormalCardBg(14f)
                setPadding(dp(8), dp(10), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx == 0) marginEnd = dp(8)
                }
                setOnClickListener {
                    selectedHomeBg = key
                    renderStep(3, forward = true, animate = false)
                }
            }
            AnimUtils.attachPressBounce(pill)
            bgRow.addView(pill)
        }
        stepContentHost.addView(bgRow)

        fun addAppToggleRow(title: String, sub: String, active: Boolean, onToggle: () -> Unit) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (active) makeSelectedCardBg(16f) else makeNormalCardBg(16f)
                setPadding(dp(13), dp(10), dp(13), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
                setOnClickListener { onToggle() }
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = title
                textSize = 13f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this).apply {
                text = sub
                textSize = 11f
                setTextColor(Color.parseColor("#CBD5E1"))
                typeface = fontReg ?: Typeface.DEFAULT
            })
            card.addView(col)
            card.addView(makeCheckCircle(active))
            stepContentHost.addView(card)
        }

        addAppToggleRow(
            tr("زر المساعد الذكي العائم (REYZO AI)", "Bouton flottant REYZO AI", "Floating REYZO AI Button"),
            tr("إظهار زر REYZO AI السريع في الشاشات الرئيسية", "Afficher l'accès rapide REYZO AI à l'écran", "Show quick-access REYZO AI orb across tabs"),
            showFloatingAiOrb
        ) {
            showFloatingAiOrb = !showFloatingAiOrb
            renderStep(3, forward = true, animate = false)
        }

        addAppToggleRow(
            tr("تنبيهات المباريات والإصدارات الجديدة", "Alertes matchs & nouveautés", "Live Matches & New Release Alerts"),
            tr("إشعارك عند انطلاق المباريات أو توفر أفلام جديدة", "Être averti des matchs et nouvelles sorties", "Get notified for live matches & fresh drops"),
            enableSmartAlerts
        ) {
            enableSmartAlerts = !enableSmartAlerts
            renderStep(3, forward = true, animate = false)
        }
    }

    // ==================== STEP 5: VIP PERSONALIZED READY SUMMARY ====================
    private fun buildStep5VipReadySummary() {
        val badge = TextView(this).apply {
            text = tr("✦  تم تجهيز REYZO AI لك بنجاح", "✦  VOTRE REYZO AI EST PRÊT", "✦  YOUR REYZO AI IS CALIBRATED")
            textSize = 11.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            setBackgroundResource(R.drawable.bg_ai_pill_glow)
            setPadding(dp(16), dp(7), dp(16), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(14)
            }
        }
        stepContentHost.addView(badge)

        stepContentHost.addView(
            makeHeadline(
                tr("أهلاً بك في تجربتك السينمائية الخاصة", "Votre cinéma personnalisé est prêt", "Your Personal Cinema Is Ready")
            )
        )
        stepContentHost.addView(
            makeSubtitle(
                tr(
                    "تعرّف REYZO AI على ذوقك وسيبدأ فوراً في اقتراح أفضل الأفلام والمسلسلات وتجهيز ترجمتك المفضلة.",
                    "REYZO AI connaît désormais vos goûts et préparera votre accueil personnalisé.",
                    "REYZO AI now knows your exact taste and will curate your Home picks & subtitles automatically."
                )
            )
        )

        // Luminous Liquid Glass Profile Summary Card
        val summaryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = LiquidGlassDrawable(
                cornerRadiusPx = dpF(22f),
                style = LiquidGlassDrawable.Style.CRIMSON_ACTIVE,
                strokeWidthPx = dpF(1.25f)
            )
            setPadding(dp(18), dp(16), dp(18), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        val langLabel = when (selectedLang) {
            "ar" -> "العربية"
            "fr" -> "Français"
            else -> "English"
        }
        val subLabel = when (selectedSubLang) {
            "ar" -> tr("العربية (تلقائي)", "Arabe (auto)", "Arabic (auto)")
            "fr" -> tr("الفرنسية (تلقائي)", "Français (auto)", "French (auto)")
            "en" -> tr("الإنجليزية (تلقائي)", "Anglais (auto)", "English (auto)")
            else -> tr("الصوت الأصلي", "Version Originale", "Original Audio")
        }
        val genreSummary = selectedGenres.take(4).joinToString(" • ") { g ->
            when (g) {
                "action" -> tr("أكشن", "Action", "Action")
                "scifi" -> tr("خيال علمي", "Sci-Fi", "Sci-Fi")
                "thriller" -> tr("إثارة", "Thriller", "Thriller")
                "comedy" -> tr("كوميديا", "Comédie", "Comedy")
                "drama" -> tr("دراما", "Drame", "Drama")
                "horror" -> tr("رعب", "Horreur", "Horror")
                "romance" -> tr("رومانسي", "Romance", "Romance")
                "anime" -> tr("أنمي", "Animé", "Anime")
                "documentary" -> tr("وثائقي", "Doc", "Documentary")
                else -> tr("عائلي", "Famille", "Family")
            }
        }

        summaryCard.addView(makeSummaryRow(tr("اللغة", "Langue", "Language"), langLabel))
        summaryCard.addView(makeSummaryDivider())
        summaryCard.addView(makeSummaryRow(tr("الترجمة المفضلة", "Sous-titres", "Auto Subtitles"), subLabel))
        summaryCard.addView(makeSummaryDivider())
        summaryCard.addView(makeSummaryRow(tr("ذوق REYZO AI", "Goûts REYZO AI", "REYZO AI Taste"), genreSummary))
        stepContentHost.addView(summaryCard)

        // 3 Flagship Highlights with Real 3D Icons
        val highlights = listOf(
            Triple(
                R.drawable.ic_onb_3d_movies,
                tr("سينما 4K وترجمة فورية", "Cinéma 4K & Sous-titres", "4K Cinema & Instant Subtitles"),
                tr("أكثر من 15 منصة عالمية مع تشغيل فوري سريع", "15 plateformes mondiales en lecture instantanée", "15 global streaming studios with instant playback")
            ),
            Triple(
                R.drawable.ic_onb_3d_sports,
                tr("بث مباشر ذكي بدون تقطيع", "TV Direct fluide & Auto-Qualité", "Zero-Freeze Smart Live TV"),
                tr("اختيار تلقائي للجودة حسب سرعة الإنترنت", "Qualité adaptée en direct à votre connexion", "Bandwidth-aware Auto quality & instant switching")
            ),
            Triple(
                R.drawable.ic_onb_3d_magic,
                tr("Watch Together + ✦ REYZO AI", "Watch Together + ✦ REYZO AI", "Watch Together + ✦ REYZO AI"),
                tr("سهرات جماعية بالصوت ومساعد ذكي يفهمك بأي لغة", "Soirées synchronisées & assistant IA multilingue", "Synced friend parties & multilingual AI assistant")
            )
        )
        highlights.forEach { (iconRes, title, sub) ->
            val hCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeNormalCardBg(18f)
                setPadding(dp(13), dp(11), dp(13), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val iconPod = make3dIconPod(iconRes, selected = false, sizeDp = 40, padDp = 6)
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = title
                textSize = 13.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this).apply {
                text = sub
                textSize = 11f
                setTextColor(Color.parseColor("#DCE3F0"))
                typeface = fontReg ?: Typeface.DEFAULT
            })
            hCard.addView(iconPod)
            hCard.addView(col)
            stepContentHost.addView(hCard)
        }
    }

    private fun finishOnboardingAndGoToLogin(skipped: Boolean) {
        SessionManager.setLanguage(this, selectedLang)
        if (skipped) {
            UserPreferencesManager.setOnboardingCompleted(this, true)
        } else {
            UserPreferencesManager.saveOnboardingProfile(
                context = this,
                contentFocus = selectedFocus,
                subtitleLang = selectedSubLang,
                watchVibe = selectedVibe,
                favoriteGenres = selectedGenres,
                stylePrefs = selectedStyles,
                preferredQualityIdx = selectedQualityIdx,
                autoPlayNextEpisode = autoPlayNextEp,
                showFloatingAiOrb = showFloatingAiOrb,
                homeBackdrop = selectedHomeBg,
                preferredStartTab = preferredStartTab
            )
            SessionManager.saveHomeBgMode(this, selectedHomeBg)
            runCatching {
                com.primeott.app.presentation.common.ReyzoNotificationCenter.setMasterEnabled(this, enableSmartAlerts)
            }
            ReyzoAiRepository.invalidateForYouCache(this)
        }

        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    // ==================== LIQUID GLASS UI FACTORY HELPERS ====================
    private fun make3dIconPod(
        @DrawableRes iconRes: Int,
        selected: Boolean,
        sizeDp: Int = 46,
        padDp: Int = 7
    ): FrameLayout {
        val pod = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dpF(14f)
                setColor(if (selected) Color.parseColor("#4DE50914") else Color.parseColor("#80161318"))
                setStroke(dp(1).coerceAtLeast(1), if (selected) Color.parseColor("#B8FF4D57") else Color.parseColor("#26FFFFFF"))
            }
            setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
                marginEnd = dp(13)
            }
        }
        pod.addView(ImageView(this).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        })
        return pod
    }

    private fun makeStepBadge(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 10f
        setTextColor(Color.parseColor("#FFD2D6"))
        typeface = fontBold ?: Typeface.DEFAULT_BOLD
        letterSpacing = 0.08f
        background = LiquidGlassDrawable(
            cornerRadiusPx = 999f,
            style = LiquidGlassDrawable.Style.CRIMSON_ACTIVE,
            strokeWidthPx = dpF(1f)
        )
        setPadding(dp(12), dp(4), dp(12), dp(4))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
    }

    private fun makeHeadline(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 19.5f
        setTextColor(Color.WHITE)
        typeface = fontBold ?: Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setLineSpacing(dpF(1f), 1f)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(4) }
    }

    private fun makeSubtitle(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 12f
        setTextColor(Color.parseColor("#CBD5E1"))
        typeface = fontReg ?: Typeface.DEFAULT
        gravity = Gravity.CENTER
        setLineSpacing(dpF(2f), 1f)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) }
    }

    private fun makeCheckCircle(selected: Boolean): TextView = TextView(this).apply {
        text = if (selected) "✓" else ""
        textSize = 12f
        setTextColor(Color.WHITE)
        typeface = fontBold ?: Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (selected) {
                setColor(Color.parseColor("#E50914"))
                setStroke(dp(1), Color.parseColor("#99FFFFFF"))
            } else {
                setColor(Color.parseColor("#18FFFFFF"))
                setStroke(dp(1).coerceAtLeast(2), Color.parseColor("#66FFFFFF"))
            }
        }
        layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
            marginStart = dp(10)
        }
    }

    private fun makeSummaryRow(k: String, v: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(6), 0, dp(6))
        addView(TextView(this@OnboardingActivity).apply {
            text = k
            textSize = 12f
            setTextColor(Color.parseColor("#FFE4E6"))
            typeface = fontReg ?: Typeface.DEFAULT
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(10)
            }
        })
        addView(TextView(this@OnboardingActivity).apply {
            text = v
            textSize = 12.5f
            setTextColor(Color.WHITE)
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
    }

    private fun makeSummaryDivider(): View = View(this).apply {
        setBackgroundColor(Color.parseColor("#2EFFFFFF"))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1).coerceAtLeast(1)).apply {
            topMargin = dp(3)
            bottomMargin = dp(3)
        }
    }

    private fun makeNormalCardBg(radiusDp: Float = 20f): Drawable = LiquidGlassDrawable(
        cornerRadiusPx = dpF(radiusDp),
        style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
        strokeWidthPx = dpF(1.25f)
    )

    private fun makeSelectedCardBg(radiusDp: Float = 20f): Drawable = LiquidGlassDrawable(
        cornerRadiusPx = dpF(radiusDp),
        style = LiquidGlassDrawable.Style.CRIMSON_ACTIVE,
        strokeWidthPx = dpF(1.35f)
    )

    private fun makeNormalChipBg(): Drawable = LiquidGlassDrawable(
        cornerRadiusPx = 999f,
        style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
        strokeWidthPx = dpF(1.15f)
    )

    private fun makeActiveChipBg(): Drawable = LiquidGlassDrawable(
        cornerRadiusPx = 999f,
        style = LiquidGlassDrawable.Style.CRIMSON_ACTIVE,
        strokeWidthPx = dpF(1.3f)
    )

    private fun makeAiActiveChipBg(): Drawable = LiquidGlassDrawable(
        cornerRadiusPx = 999f,
        style = LiquidGlassDrawable.Style.AI_ACTIVE,
        strokeWidthPx = dpF(1.3f)
    )

    private fun makeFrostedPillBg(): Drawable = LiquidGlassDrawable(
        cornerRadiusPx = 999f,
        style = LiquidGlassDrawable.Style.FROSTED_LIGHT,
        strokeWidthPx = dpF(1.1f)
    )

    private fun makeCrimsonCtaBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(Color.parseColor("#F50F1C"), Color.parseColor("#B80710"))
    ).apply {
        cornerRadius = 999f
        setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#88FF8A92"))
    }

    override fun onDestroy() {
        haloAnimator?.cancel()
        super.onDestroy()
    }
}
