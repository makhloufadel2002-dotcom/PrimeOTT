package com.primeott.app.presentation.onboarding

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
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
import com.primeott.app.presentation.common.LocaleHelper

/**
 * OnboardingActivity — تجربة الترحيب التفاعلية الفاخرة VIP بعد شاشة الـ Splash مباشرة وقبل تسجيل الدخول:
 * 1. اختيار اللغة بأسلوب راقٍ مع تحديث فوري حي للواجهة (عربي / Français / English)
 * 2. تحديد الاهتمامات (أفلام، مسلسلات، بث مباشر ورياضة، أنمي، سهرات جماعية)
 * 3. اختيار لغة الترجمة المفضلة (تُطبَّق تلقائياً في المشغّل) وأجواء المشاهدة
 * 4. تعليم محرك REYZO AI ذوقك في الأفلام والمسلسلات (الأنواع + الأسلوب) ليخصّص "AI Picked For You" في الرئيسية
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

        // Subtle breathing crimson ambient glow in upper center
        ambientHalo = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dpF(190f)
                colors = intArrayOf(
                    Color.parseColor("#3BE50914"),
                    Color.parseColor("#14E50914"),
                    Color.TRANSPARENT
                )
            }
            layoutParams = FrameLayout.LayoutParams(dp(360), dp(360), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = -dp(90)
            }
        }
        rootCanvas.addView(ambientHalo)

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
            background = makeGlassPillBg("#16FFFFFF", "#2BFFFFFF", 999f)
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
            setTextColor(Color.parseColor("#9AA4B5"))
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        btnSkip = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#CBD5E1"))
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = makeGlassPillBg("#14FFFFFF", "#24FFFFFF", 999f)
            setPadding(dp(14), dp(8), dp(14), dp(8))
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
            setTextColor(Color.parseColor("#8E98AB"))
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
                    bg.colors = intArrayOf(Color.parseColor("#FF3B47"), Color.parseColor("#E50914"))
                    bg.orientation = GradientDrawable.Orientation.LEFT_RIGHT
                }
                else -> bg.setColor(Color.parseColor("#24FFFFFF"))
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

    // ==================== STEP 1: VIP WELCOME & LANGUAGE ====================
    private fun buildStep1Language() {
        // Sculpted 3D R Emblem inside glowing obsidian medallion
        val logoWrap = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF1B090E"), Color.parseColor("#FF0B0B10"))
            ).apply {
                cornerRadius = dpF(24f)
                setStroke(dp(1).coerceAtLeast(2), Color.parseColor("#66E50914"))
            }
            elevation = dpF(14f)
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(84)).apply {
                topMargin = dp(10)
                bottomMargin = dp(14)
            }
        }
        val ivLogo = ImageView(this).apply {
            setImageResource(R.drawable.ic_reyzo_r_wordmark)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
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

        data class LangCard(val code: String, val badge: String, val nativeName: String, val desc: String)
        val langs = listOf(
            LangCard("ar", "AR", "العربية", "واجهة عربية كاملة • ترجمة فورية • REYZO AI بالدارجة والفصحى"),
            LangCard("fr", "FR", "Français", "Interface fluide • Sous-titres FR • REYZO AI en français"),
            LangCard("en", "EN", "English", "Full English UI • Instant subtitles • Global REYZO AI")
        )

        langs.forEach { lang ->
            val isSel = (selectedLang == lang.code)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (isSel) makeSelectedCardBg() else makeNormalCardBg()
                setPadding(dp(16), dp(16), dp(16), dp(16))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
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

            val badgeView = TextView(this).apply {
                text = lang.badge
                textSize = 13f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isSel) Color.parseColor("#E50914") else Color.parseColor("#1EFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                    marginEnd = dp(14)
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(this).apply {
                text = lang.nativeName
                textSize = 16.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            textCol.addView(TextView(this).apply {
                text = lang.desc
                textSize = 11.5f
                setTextColor(if (isSel) Color.parseColor("#FFD7DB") else Color.parseColor("#94A3B8"))
                typeface = fontReg ?: Typeface.DEFAULT
                setPadding(0, dp(3), 0, 0)
            })

            val checkView = makeCheckCircle(isSel)

            card.addView(badgeView)
            card.addView(textCol)
            card.addView(checkView)
            AnimUtils.attachPressBounce(card)
            DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 18f, true)
            stepContentHost.addView(card)
        }
    }

    // ==================== STEP 2: CONTENT INTERESTS ====================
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

        data class FocusItem(val key: String, val badge: String, val title: String, val sub: String)
        val items = listOf(
            FocusItem(
                "movies", "4K",
                tr("الأفلام والسينما", "Films & Cinéma", "Movies & Cinema"),
                tr("أحدث الإصدارات بجودة عالية مع ترجمة فورية", "Dernières sorties 4K et classiques", "Latest blockbusters, 4K & instant subtitles")
            ),
            FocusItem(
                "series", "TV",
                tr("المسلسلات والمواسم", "Séries & Saisons", "TV Series & Shows"),
                tr("أشهر المسلسلات العالمية والعربية كاملة", "Séries cultes & plateformes mondiales", "Binge-worthy shows from top platforms")
            ),
            FocusItem(
                "live_tv", "LIVE",
                tr("البث المباشر والرياضة", "TV en Direct & Sport", "Live TV & Sports"),
                tr("قنوات رياضية وعالمية بدون تقطيع وبجودة ذكية", "Matchs en direct, beIN & chaînes monde", "Zero-freeze live channels & match days")
            ),
            FocusItem(
                "anime", "ANI",
                tr("الأنمي والرسوم المتحركة", "Animé & Animation", "Anime & Animation"),
                tr("أفضل أعمال الأنمي وأفلام العائلة", "Top animés japonais & animation", "Top Japanese anime & animated worlds")
            ),
            FocusItem(
                "watch_party", "VIP",
                tr("المشاهدة الجماعية مع الأصدقاء", "Watch Together entre amis", "Watch Parties with Friends"),
                tr("شاهد نفس الفيلم أو المباراة مع صوت ودردشة حية", "Regardez en sync avec chat vocal", "Stream together in real-time sync & voice")
            )
        )

        items.forEach { item ->
            val isSel = selectedFocus.contains(item.key)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (isSel) makeSelectedCardBg() else makeNormalCardBg()
                setPadding(dp(14), dp(13), dp(14), dp(13))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setOnClickListener {
                    if (selectedFocus.contains(item.key)) {
                        if (selectedFocus.size > 1) selectedFocus.remove(item.key)
                    } else {
                        selectedFocus.add(item.key)
                    }
                    renderStep(1, forward = true, animate = false)
                }
            }

            val iconPill = TextView(this).apply {
                text = item.badge
                textSize = 10.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dpF(12f)
                    setColor(if (isSel) Color.parseColor("#E50914") else Color.parseColor("#1FFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(36)).apply {
                    marginEnd = dp(12)
                }
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = item.title
                textSize = 14.5f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this).apply {
                text = item.sub
                textSize = 11.5f
                setTextColor(if (isSel) Color.parseColor("#FFD7DB") else Color.parseColor("#94A3B8"))
                typeface = fontReg ?: Typeface.DEFAULT
                setPadding(0, dp(2), 0, 0)
            })

            card.addView(iconPill)
            card.addView(col)
            card.addView(makeCheckCircle(isSel))
            AnimUtils.attachPressBounce(card)
            DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 16f, true)
            stepContentHost.addView(card)
        }
    }

    // ==================== STEP 3: SUBTITLES & VIEWING VIBE ====================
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

        data class SubChoice(val code: String, val tag: String, val label: String)
        val subs = listOf(
            SubChoice("ar", "AR", tr("الترجمة العربية تلقائياً", "Sous-titres Arabes (العربية)", "Arabic Subtitles (العربية)")),
            SubChoice("fr", "FR", tr("الترجمة الفرنسية (Français)", "Sous-titres Français auto", "French Subtitles (Français)")),
            SubChoice("en", "EN", tr("الترجمة الإنجليزية (English)", "Sous-titres Anglais (English)", "English Subtitles auto")),
            SubChoice("off", "OFF", tr("بدون ترجمة (الصوت الأصلي)", "Sans sous-titres (VO)", "Off — Original Audio"))
        )

        subs.forEach { s ->
            val isSel = (selectedSubLang == s.code)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (isSel) makeSelectedCardBg() else makeNormalCardBg()
                setPadding(dp(15), dp(13), dp(15), dp(13))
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

            val pill = TextView(this).apply {
                text = s.tag
                textSize = 11f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dpF(10f)
                    setColor(if (isSel) Color.parseColor("#E50914") else Color.parseColor("#1EFFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(30)).apply {
                    marginEnd = dp(12)
                }
            }

            val label = TextView(this).apply {
                text = s.label
                textSize = 14f
                setTextColor(Color.WHITE)
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            card.addView(pill)
            card.addView(label)
            card.addView(makeCheckCircle(isSel))
            AnimUtils.attachPressBounce(card)
            DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 16f, true)
            stepContentHost.addView(card)
        }

        // Watch Vibe mini section
        stepContentHost.addView(TextView(this).apply {
            text = tr("كيف تشاهد غالباً؟", "Comment regardez-vous ?", "How do you usually watch?")
            textSize = 13.5f
            setTextColor(Color.parseColor("#E2E8F0"))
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
            Triple("solo", tr("بمفردي", "En solo", "Solo"), "🎬"),
            Triple("family", tr("مع العائلة", "En famille", "Family"), "🏠"),
            Triple("friends", tr("مع الأصدقاء", "Entre amis", "Friends"), "🎉")
        )
        vibes.forEachIndexed { i, (key, title, _) ->
            val isSel = (selectedVibe == key)
            val btn = TextView(this).apply {
                text = title
                textSize = 12.5f
                setTextColor(if (isSel) Color.WHITE else Color.parseColor("#CBD5E1"))
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = if (isSel) makeActiveChipBg() else makeNormalChipBg()
                setPadding(dp(10), dp(12), dp(10), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i < vibes.lastIndex) marginEnd = dp(8)
                }
                setOnClickListener {
                    selectedVibe = key
                    renderStep(2, forward = true, animate = false)
                }
            }
            AnimUtils.attachPressBounce(btn)
            DeviceDisplayUtils.attachTvFocusEffect(btn, 1.04f, 20f, true)
            vibeRow.addView(btn)
        }
        stepContentHost.addView(vibeRow)
    }

    // ==================== STEP 4: TRAIN REYZO AI ON MOVIE & SERIES TASTE ====================
    private fun buildStep4AiMovieTaste() {
        // Glowing AI Pill Badge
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

        // 2-column crisp wrap grid of glowing genre pills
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
                        setTextColor(if (isSel) Color.WHITE else Color.parseColor("#CBD5E1"))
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

        // Style / Mood Preference Row
        stepContentHost.addView(TextView(this).apply {
            text = tr("أي أسلوب تفضّل في التوصيات؟", "Quel style de films préférez-vous ?", "Preferred recommendation style?")
            textSize = 13f
            setTextColor(Color.parseColor("#E2E8F0"))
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
                        setTextColor(if (isSel) Color.WHITE else Color.parseColor("#CBD5E1"))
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

        // Luxury Profile Summary Card
        val summaryCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF170B10"), Color.parseColor("#FF0B0B10"))
            ).apply {
                cornerRadius = dpF(20f)
                setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#4CE50914"))
            }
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

        // 3 Flagship Highlights
        val highlights = listOf(
            Pair(
                tr("سينما 4K وترجمة فورية", "Cinéma 4K & Sous-titres", "4K Cinema & Instant Subtitles"),
                tr("أكثر من 15 منصة عالمية مع تشغيل فوري سريع", "15 plateformes mondiales en lecture instantanée", "15 global streaming studios with instant playback")
            ),
            Pair(
                tr("بث مباشر ذكي بدون تقطيع", "TV Direct fluide & Auto-Qualité", "Zero-Freeze Smart Live TV"),
                tr("اختيار تلقائي للجودة حسب سرعة الإنترنت", "Qualité adaptée en direct à votre connexion", "Bandwidth-aware Auto quality & instant switching")
            ),
            Pair(
                tr("Watch Together + ✦ REYZO AI", "Watch Together + ✦ REYZO AI", "Watch Together + ✦ REYZO AI"),
                tr("سهرات جماعية بالصوت ومساعد ذكي يفهمك بأي لغة", "Soirées synchronisées & assistant IA multilingue", "Synced friend parties & multilingual AI assistant")
            )
        )
        highlights.forEach { (title, sub) ->
            val hCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeNormalCardBg()
                setPadding(dp(14), dp(11), dp(14), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#E50914"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(12) }
            }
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
                setTextColor(Color.parseColor("#94A3B8"))
                typeface = fontReg ?: Typeface.DEFAULT
            })
            hCard.addView(dot)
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
                stylePrefs = selectedStyles
            )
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

    // ==================== UI FACTORY HELPERS ====================
    private fun makeStepBadge(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 10.5f
        setTextColor(Color.parseColor("#FF5C66"))
        typeface = fontBold ?: Typeface.DEFAULT_BOLD
        letterSpacing = 0.08f
        background = makeGlassPillBg("#24E50914", "#55E50914", 999f)
        setPadding(dp(14), dp(5), dp(14), dp(5))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) }
    }

    private fun makeHeadline(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 22f
        setTextColor(Color.WHITE)
        typeface = fontBold ?: Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setLineSpacing(dpF(2f), 1f)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
    }

    private fun makeSubtitle(label: String): TextView = TextView(this).apply {
        text = label
        textSize = 13f
        setTextColor(Color.parseColor("#9AA4B5"))
        typeface = fontReg ?: Typeface.DEFAULT
        gravity = Gravity.CENTER
        setLineSpacing(dpF(3f), 1f)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(20) }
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
            } else {
                setColor(Color.TRANSPARENT)
                setStroke(dp(1).coerceAtLeast(2), Color.parseColor("#40FFFFFF"))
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
            setTextColor(Color.parseColor("#94A3B8"))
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
        setBackgroundColor(Color.parseColor("#18FFFFFF"))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1).coerceAtLeast(1)).apply {
            topMargin = dp(3)
            bottomMargin = dp(3)
        }
    }

    private fun makeNormalCardBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.parseColor("#EB161A26"), Color.parseColor("#F20C0E16"))
    ).apply {
        cornerRadius = dpF(18f)
        setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#28FFFFFF"))
    }

    private fun makeSelectedCardBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.parseColor("#40E50914"), Color.parseColor("#1CE50914"))
    ).apply {
        cornerRadius = dpF(18f)
        setStroke((1.35f * resources.displayMetrics.density).toInt().coerceAtLeast(2), Color.parseColor("#FFE50914"))
    }

    private fun makeNormalChipBg(): GradientDrawable = GradientDrawable().apply {
        cornerRadius = 999f
        setColor(Color.parseColor("#E6131722"))
        setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#2BFFFFFF"))
    }

    private fun makeActiveChipBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(Color.parseColor("#EB0B17"), Color.parseColor("#B5060F"))
    ).apply {
        cornerRadius = 999f
        setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#FF5C66"))
    }

    private fun makeAiActiveChipBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(
            ColorUtils.blendARGB(Color.parseColor("#7C3AED"), Color.parseColor("#E50914"), 0.45f),
            Color.parseColor("#C2185B")
        )
    ).apply {
        cornerRadius = 999f
        setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#99FFFFFF"))
    }

    private fun makeCrimsonCtaBg(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(Color.parseColor("#F00C18"), Color.parseColor("#B80710"))
    ).apply {
        cornerRadius = 999f
        setStroke(dp(1).coerceAtLeast(1), Color.parseColor("#66FF6B73"))
    }

    private fun makeGlassPillBg(fillHex: String, strokeHex: String, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = if (radiusDp >= 900f) 999f else dpF(radiusDp)
            setColor(Color.parseColor(fillHex))
            setStroke(dp(1).coerceAtLeast(1), Color.parseColor(strokeHex))
        }

    override fun onDestroy() {
        haloAnimator?.cancel()
        super.onDestroy()
    }
}
