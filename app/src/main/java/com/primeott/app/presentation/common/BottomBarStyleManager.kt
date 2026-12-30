package com.primeott.app.presentation.common

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.toColorInt
import androidx.core.widget.ImageViewCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.local.UserPreferencesManager
import com.primeott.app.data.remote.SessionManager
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 10 Genuinely Distinct Bottom Navigation Bar Architectures + Real Live Preview Picker.
 *
 *  1. OBSIDIAN_DOCK    — Matte smoked-obsidian floating capsule with graphite pill & crimson bar (kept)
 *  2. LIQUID_GLASS     — True Apple-style crystal Liquid Glass with specular refraction & clear glass bubble
 *  3. FROSTED_BLUR     — Dedicated smoked frosted-blur dock with misty translucent backdrop & sky-ice pill
 *  4. MINIMAL_ISLAND   — Upgraded Dynamic Island jet-black capsule with pure-white active pill & active-only label
 *  5. ROYAL_HALO       — Elevated dark-velvet luxury dock with radial crimson ambient halo & glowing dot (kept)
 *  6. CINEMA_RIBBON    — Full-width OLED cinema bar with platinum hairline & luminous top sky-white beam
 *  7. TITANIUM_SEGMENT — Brushed dark titanium capsule with sliding pure-white segment & dark inverted active icon
 *  8. AURORA_VELVET    — Midnight indigo-velvet bar with cyan-violet aurora rim & radiant active spotlight
 *  9. GOLD_MONOLITH    — Architectural matte-black geometric bar with champagne-gold trim & gold active plate
 * 10. CYBER_PRISM      — Ultra-slim dark glass rail with glowing circular crystal orb medallion around active icon
 */
object BottomBarStyleManager {

    const val STYLE_OBSIDIAN_DOCK = "obsidian_dock"
    const val STYLE_LIQUID_GLASS = "liquid_glass"
    const val STYLE_FROSTED_BLUR = "frosted_blur"
    const val STYLE_MINIMAL_ISLAND = "minimal_island"
    const val STYLE_ROYAL_HALO = "royal_halo"
    const val STYLE_CINEMA_RIBBON = "cinema_ribbon"
    const val STYLE_TITANIUM_SEGMENT = "titanium_segment"
    const val STYLE_AURORA_VELVET = "aurora_velvet"
    const val STYLE_GOLD_MONOLITH = "gold_monolith"
    const val STYLE_CYBER_PRISM = "cyber_prism"

    // Legacy alias kept for backward compatibility
    const val STYLE_CRIMSON_EDGE = STYLE_CINEMA_RIBBON

    data class StyleSpec(
        val id: String,
        val nameAr: String,
        val nameFr: String,
        val nameEn: String,
        val descAr: String,
        val descFr: String,
        val descEn: String
    )

    val ALL_STYLES = listOf(
        StyleSpec(
            id = STYLE_OBSIDIAN_DOCK,
            nameAr = "كبسولة أوبسيديان الفخمة",
            nameFr = "Capsule Obsidienne",
            nameEn = "Obsidian Floating Dock",
            descAr = "تصميم عائم داكن أنيق مع شريط أحمر خفيف أسفل التبويب النشط",
            descFr = "Barre flottante sombre avec capsule active fumée et lueur rouge",
            descEn = "Matte obsidian floating capsule with smoked active pill"
        ),
        StyleSpec(
            id = STYLE_LIQUID_GLASS,
            nameAr = "الزجاج السائل الكريستالي (Liquid Glass)",
            nameFr = "Verre Liquide Cristal",
            nameEn = "Liquid Glass Crystal",
            descAr = "زجاج سائل صافي بلمعة انكسار ضوئي وحلقة كريستالية مضيئة بدون تغبيش ثقيل",
            descFr = "Verre liquide clair avec reflets spéculaires et bulle cristal active",
            descEn = "Clear Apple-style specular glass with crystal refraction & luminous active bubble"
        ),
        StyleSpec(
            id = STYLE_FROSTED_BLUR,
            nameAr = "الضباب المصنفر الفاخر (Frosted Blur)",
            nameFr = "Flou Givré Profond",
            nameEn = "Deep Frosted Blur",
            descAr = "خلفية زجاجية ضبابية ناعمة بلون داكن مدخّن مع إضاءة ثلجية للتبويب النشط",
            descFr = "Effet flou givré fumé doux avec indicateur bleu glacier",
            descEn = "Smoked matte frosted blur dock with icy luminous active pill"
        ),
        StyleSpec(
            id = STYLE_MINIMAL_ISLAND,
            nameAr = "جزيرة الأيقونات المطوّرة (Dynamic Island)",
            nameFr = "Îlot Minimaliste Pro",
            nameEn = "Minimal Icon Island Pro",
            descAr = "جزيرة سوداء أنيقة مع كبسولة بيضاء ناصعة للأيقونة النشطة فقط وتناسق فاخر",
            descFr = "Îlot noir profond avec pilule blanche éclatante sur l'onglet actif",
            descEn = "Dynamic jet-black island with crisp white active pill & active-only label"
        ),
        StyleSpec(
            id = STYLE_ROYAL_HALO,
            nameAr = "الهالة الملكية (Royal Halo)",
            nameFr = "Halo Royal Néon",
            nameEn = "Royal Neon Halo",
            descAr = "شريط مخملي داكن بهالة إضاءة قرمزية ناعمة خلف الأيقونة النشطة",
            descFr = "Dock velours sombre avec halo radial cramoisi derrière l'icône active",
            descEn = "Dark velvet floating bar with radial crimson glow & micro-dot"
        ),
        StyleSpec(
            id = STYLE_CINEMA_RIBBON,
            nameAr = "شريط السينما الكامل (Cinema Ribbon)",
            nameFr = "Ruban Cinéma OLED",
            nameEn = "Cinema Edge Ribbon",
            descAr = "شريط OLED ممتد بعرض الشاشة مع شعاع علوي أبيض سماوي نقي فوق التبويب النشط",
            descFr = "Barre OLED pleine largeur avec faisceau lumineux supérieur",
            descEn = "Full-width sleek OLED dock with radiant top indicator beam"
        ),
        StyleSpec(
            id = STYLE_TITANIUM_SEGMENT,
            nameAr = "تيتانيوم مقسّم (Titanium Segment)",
            nameFr = "Segment Titane",
            nameEn = "Titanium Segmented Bar",
            descAr = "إطار تيتانيوم معدني داكن مع شريحة بيضاء منزلقة وأيقونة داكنة عالية التباين",
            descFr = "Boîtier titane brossé avec segment blanc lumineux et icône sombre",
            descEn = "Brushed dark titanium bar with sliding white capsule & dark inverted icon"
        ),
        StyleSpec(
            id = STYLE_AURORA_VELVET,
            nameAr = "مخمل الشفق (Aurora Velvet)",
            nameFr = "Velours Aurore",
            nameEn = "Aurora Velvet Dock",
            descAr = "شريط ليلي مخملي بحافة شفق سماوي وبنفسجي وإضاءة سفلية ناعمة للنشط",
            descFr = "Dock velours nuit avec liseré aurore cyan-violet et halo actif",
            descEn = "Midnight velvet dock with cyan-violet aurora rim & soft active spotlight"
        ),
        StyleSpec(
            id = STYLE_GOLD_MONOLITH,
            nameAr = "مونوليث الذهب الملكي (Royal Gold)",
            nameFr = "Monolithe Or Royal",
            nameEn = "Royal Gold Monolith",
            descAr = "تصميم هندسي فاخر بحواف مستقيمة وإطار ذهبي شامبانيا وأيقونة ذهبية ملكية",
            descFr = "Cadre géométrique noir mat bordé d'or champagne et icône dorée",
            descEn = "Architectural matte-black geometric bar with brushed champagne-gold trim"
        ),
        StyleSpec(
            id = STYLE_CYBER_PRISM,
            nameAr = "المدار الكريستالي (Prism Orb)",
            nameFr = "Orbe Prisme",
            nameEn = "Prism Floating Orb",
            descAr = "شريط رفيع داكن يتوسّط التبويب النشط فيه حلقة دائرية مضيئة فخمة",
            descFr = "Rail sombre épuré avec médaillon circulaire lumineux sur l'icône active",
            descEn = "Slim dark rail featuring a glowing circular crystal medallion on active tab"
        )
    )

    private val styleChangeListeners = CopyOnWriteArrayList<() -> Unit>()

    fun addStyleChangeListener(listener: () -> Unit) {
        if (!styleChangeListeners.contains(listener)) styleChangeListeners.add(listener)
    }

    fun removeStyleChangeListener(listener: () -> Unit) {
        styleChangeListeners.remove(listener)
    }

    fun notifyStyleChanged() {
        styleChangeListeners.forEach { runCatching { it() } }
    }

    fun getDisplayName(context: Context, styleId: String = UserPreferencesManager.getBottomBarStyle(context)): String {
        val spec = ALL_STYLES.firstOrNull { it.id == styleId } ?: ALL_STYLES.first()
        return when (SessionManager.getLanguage(context)) {
            "ar" -> spec.nameAr
            "fr" -> spec.nameFr
            else -> spec.nameEn
        }
    }

    fun createBarBackgroundDrawable(styleId: String, density: Float): Drawable {
        return when (styleId) {
            STYLE_LIQUID_GLASS -> LiquidGlassCrystalBarDrawable(density)
            STYLE_FROSTED_BLUR -> FrostedBlurBarDrawable(density)
            STYLE_MINIMAL_ISLAND -> MinimalIslandProBarDrawable(density)
            STYLE_ROYAL_HALO -> RoyalHaloBarDrawable(density)
            STYLE_CINEMA_RIBBON, "crimson_edge" -> CinemaRibbonBarDrawable(density)
            STYLE_TITANIUM_SEGMENT -> TitaniumSegmentBarDrawable(density)
            STYLE_AURORA_VELVET -> AuroraVelvetBarDrawable(density)
            STYLE_GOLD_MONOLITH -> GoldMonolithBarDrawable(density)
            STYLE_CYBER_PRISM -> CyberPrismBarDrawable(density)
            else -> ObsidianDockBarDrawable(density)
        }
    }

    fun createActiveIndicatorDrawable(styleId: String, density: Float): Drawable {
        return when (styleId) {
            STYLE_LIQUID_GLASS -> LiquidGlassCrystalBubbleDrawable(density)
            STYLE_FROSTED_BLUR -> FrostedBlurActivePillDrawable(density)
            STYLE_MINIMAL_ISLAND -> MinimalIslandProWhiteChipDrawable(density)
            STYLE_ROYAL_HALO -> RoyalHaloRadialActiveDrawable(density)
            STYLE_CINEMA_RIBBON, "crimson_edge" -> CinemaRibbonTopBeamDrawable(density)
            STYLE_TITANIUM_SEGMENT -> TitaniumSegmentWhitePillDrawable(density)
            STYLE_AURORA_VELVET -> AuroraVelvetActiveGlowDrawable(density)
            STYLE_GOLD_MONOLITH -> GoldMonolithActivePlateDrawable(density)
            STYLE_CYBER_PRISM -> CyberPrismOrbDrawable(density)
            else -> ObsidianActivePillDrawable(density)
        }
    }

    fun activeIconTintHex(styleId: String): String = when (styleId) {
        STYLE_LIQUID_GLASS -> "#FFFFFF"
        STYLE_FROSTED_BLUR -> "#38BDF8"
        STYLE_MINIMAL_ISLAND -> "#0B0D12"
        STYLE_ROYAL_HALO -> "#FF4D57"
        STYLE_CINEMA_RIBBON, "crimson_edge" -> "#38BDF8"
        STYLE_TITANIUM_SEGMENT -> "#0B0D12"
        STYLE_AURORA_VELVET -> "#7DD3FC"
        STYLE_GOLD_MONOLITH -> "#F5D08A"
        STYLE_CYBER_PRISM -> "#38BDF8"
        else -> "#FF1E27"
    }

    fun inactiveIconTintHex(styleId: String): String = when (styleId) {
        STYLE_LIQUID_GLASS -> "#E2ECFA"
        STYLE_FROSTED_BLUR -> "#B8C6DB"
        STYLE_MINIMAL_ISLAND -> "#8F9BB0"
        STYLE_ROYAL_HALO -> "#A8B2C5"
        STYLE_CINEMA_RIBBON, "crimson_edge" -> "#8D99AE"
        STYLE_TITANIUM_SEGMENT -> "#A3AEBF"
        STYLE_AURORA_VELVET -> "#9AA8C7"
        STYLE_GOLD_MONOLITH -> "#9C9482"
        STYLE_CYBER_PRISM -> "#94A3B8"
        else -> "#D0D7E2"
    }

    fun applyToMainBar(
        context: Context,
        floatingBottomBar: FrameLayout,
        activeIndicatorView: FrameLayout,
        tabLabels: List<TextView>,
        activeIndex: Int
    ) {
        val styleId = UserPreferencesManager.getBottomBarStyle(context)
        val d = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val isLarge = DeviceDisplayUtils.isLargeScreen(context)

        floatingBottomBar.background = createBarBackgroundDrawable(styleId, d)
        activeIndicatorView.background = createActiveIndicatorDrawable(styleId, d)

        val lp = (floatingBottomBar.layoutParams as? FrameLayout.LayoutParams) ?: return
        when (styleId) {
            STYLE_CINEMA_RIBBON, "crimson_edge" -> {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM
                lp.leftMargin = 0
                lp.rightMargin = 0
                lp.bottomMargin = 0
                floatingBottomBar.setPadding(dp(4), 0, dp(4), dp(2))
            }
            STYLE_MINIMAL_ISLAND -> {
                lp.width = if (isLarge) dp(440) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(56)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(24)
                lp.rightMargin = if (isLarge) 0 else dp(24)
                lp.bottomMargin = dp(14)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            STYLE_GOLD_MONOLITH -> {
                lp.width = if (isLarge) dp(540) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(12)
                lp.rightMargin = if (isLarge) 0 else dp(12)
                lp.bottomMargin = dp(12)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            STYLE_CYBER_PRISM -> {
                lp.width = if (isLarge) dp(520) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(58)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(16)
                lp.rightMargin = if (isLarge) 0 else dp(16)
                lp.bottomMargin = dp(14)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            else -> {
                lp.width = if (isLarge) dp(550) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(14)
                lp.rightMargin = if (isLarge) 0 else dp(14)
                lp.bottomMargin = dp(12)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
        }
        floatingBottomBar.layoutParams = lp

        val indLp = (activeIndicatorView.layoutParams as? FrameLayout.LayoutParams)
        if (indLp != null) {
            when (styleId) {
                STYLE_CINEMA_RIBBON, "crimson_edge" -> {
                    indLp.width = dp(56)
                    indLp.height = dp(58)
                    indLp.gravity = Gravity.TOP or Gravity.LEFT
                }
                STYLE_MINIMAL_ISLAND -> {
                    indLp.width = dp(62)
                    indLp.height = dp(42)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                STYLE_CYBER_PRISM -> {
                    indLp.width = dp(46)
                    indLp.height = dp(46)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                STYLE_ROYAL_HALO, STYLE_AURORA_VELVET -> {
                    indLp.width = dp(64)
                    indLp.height = dp(50)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                STYLE_TITANIUM_SEGMENT -> {
                    indLp.width = dp(62)
                    indLp.height = dp(44)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                else -> {
                    indLp.width = dp(60)
                    indLp.height = dp(44)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
            }
            activeIndicatorView.layoutParams = indLp
        }

        tabLabels.forEachIndexed { idx, tv ->
            tv.visibility = if (styleId == STYLE_MINIMAL_ISLAND || styleId == STYLE_CYBER_PRISM) {
                if (idx == activeIndex) View.VISIBLE else View.GONE
            } else {
                View.VISIBLE
            }
        }
    }

    /**
     * Live Interactive Preview Picker Sheet for Settings — shows REAL live miniature bars
     * for all 10 genuinely different Bottom Bar architectures.
     */
    fun showBottomBarPickerSheet(context: Context, onApplied: (String) -> Unit = {}) {
        val d = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(context)
        val fontReg = AppFontManager.getRegular(context)
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) {
            "ar" -> ar; "fr" -> fr; else -> en
        }

        val sheet = BottomSheetDialog(context)
        var selectedId = UserPreferencesManager.getBottomBarStyle(context)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf("#FA0D1119".toColorInt(), "#FC07090F".toColorInt())
            ).apply {
                val r = 26f * d
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(dp(1), "#26FFFFFF".toColorInt())
            }
            setPadding(dp(18), dp(12), dp(18), dp(22))
        }

        root.addView(View(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = 99f * d
                setColor("#44FFFFFF".toColorInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(14)
            }
        })

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(context).apply {
            text = tr("تصميم شريط التنقل السفلي", "Style de la barre inférieure", "Bottom Navigation Bar")
            setTextColor(Color.WHITE)
            textSize = 18.5f
            typeface = fontBold
        })
        titleCol.addView(TextView(context).apply {
            text = tr(
                "10 تصاميم مختلفة كلياً مع معاينة حية فورية — جرّب واختر المفضل لديك",
                "10 designs distincts avec aperçu réel en direct — application immédiate",
                "10 genuinely distinct designs with real live preview — applies instantly"
            )
            setTextColor("#94A3B8".toColorInt())
            textSize = 12f
            typeface = fontReg
            setPadding(0, dp(3), 0, 0)
        })
        headerRow.addView(titleCol)
        headerRow.addView(TextView(context).apply {
            text = "✕"
            setTextColor("#E2E8F0".toColorInt())
            textSize = 14f
            typeface = fontBold
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor("#1C2230".toColorInt())
                setStroke(dp(1), "#2A3346".toColorInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(10) }
            setOnClickListener { sheet.dismiss() }
        })
        root.addView(headerRow)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                minOf((context.resources.displayMetrics.heightPixels * 0.68f).toInt(), dp(580))
            ).apply { topMargin = dp(14) }
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
        }
        val listHost = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listHost)
        root.addView(scroll)

        val previewIcons = listOf(
            R.drawable.ic_nav_home to context.getString(R.string.nav_home),
            R.drawable.ic_nav_movies to context.getString(R.string.nav_library),
            R.drawable.ic_nav_live_tv to context.getString(R.string.nav_live),
            R.drawable.ic_nav_events to context.getString(R.string.nav_watch),
            R.drawable.ic_nav_profile to context.getString(R.string.nav_account)
        )

        fun buildLiveMiniPreview(styleId: String): View {
            val isEdge = styleId == STYLE_CINEMA_RIBBON || styleId == "crimson_edge"
            val isMinimal = styleId == STYLE_MINIMAL_ISLAND
            val stage = FrameLayout(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    when (styleId) {
                        STYLE_LIQUID_GLASS -> intArrayOf("#2B3D5E".toColorInt(), "#1A2238".toColorInt(), "#111626".toColorInt())
                        STYLE_FROSTED_BLUR -> intArrayOf("#1F2A40".toColorInt(), "#151B2B".toColorInt(), "#0C1018".toColorInt())
                        STYLE_AURORA_VELVET -> intArrayOf("#1B1938".toColorInt(), "#11182C".toColorInt(), "#090C16".toColorInt())
                        STYLE_GOLD_MONOLITH -> intArrayOf("#241E14".toColorInt(), "#151310".toColorInt(), "#0B0A08".toColorInt())
                        else -> intArrayOf("#1E1520".toColorInt(), "#131724".toColorInt(), "#090B10".toColorInt())
                    }
                ).apply {
                    cornerRadius = 14f * d
                }
                setPadding(
                    if (isEdge) 0 else if (isMinimal) dp(18) else dp(8),
                    dp(12),
                    if (isEdge) 0 else if (isMinimal) dp(18) else dp(8),
                    if (isEdge) 0 else dp(10)
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                clipToOutline = true
            }

            // Ambient soft glow orb behind bar to demonstrate real glass/blur/transparency
            val orbColor = when (styleId) {
                STYLE_LIQUID_GLASS -> "#8860A5FA"
                STYLE_FROSTED_BLUR -> "#6638BDF8"
                STYLE_AURORA_VELVET -> "#77A855F7"
                STYLE_GOLD_MONOLITH -> "#55EAB308"
                STYLE_CYBER_PRISM -> "#6638BDF8"
                else -> "#44E50914"
            }
            stage.addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    gradientType = GradientDrawable.RADIAL_GRADIENT
                    gradientRadius = dp(65).toFloat()
                    colors = intArrayOf(orbColor.toColorInt(), Color.TRANSPARENT)
                }
                layoutParams = FrameLayout.LayoutParams(dp(120), dp(48), Gravity.CENTER)
            })

            val barFrame = FrameLayout(context).apply {
                background = createBarBackgroundDrawable(styleId, d)
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50))
                setPadding(dp(4), 0, dp(4), 0)
            }

            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                weightSum = 5f
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }

            val actTint = activeIconTintHex(styleId).toColorInt()
            val inactTint = inactiveIconTintHex(styleId).toColorInt()

            previewIcons.forEachIndexed { idx, (iconRes, label) ->
                val isSel = idx == 0
                val cell = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                }
                if (isSel) {
                    val indW = when {
                        isEdge -> 46
                        styleId == STYLE_CYBER_PRISM -> 38
                        else -> 54
                    }
                    val indH = when {
                        isEdge -> 48
                        styleId == STYLE_CYBER_PRISM -> 38
                        else -> 38
                    }
                    cell.addView(View(context).apply {
                        background = createActiveIndicatorDrawable(styleId, d)
                        layoutParams = FrameLayout.LayoutParams(
                            dp(indW),
                            dp(indH),
                            if (isEdge) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.CENTER
                        )
                    })
                }
                val content = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
                content.addView(ImageView(context).apply {
                    setImageResource(iconRes)
                    ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(if (isSel) actTint else inactTint))
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
                })
                val hideInactiveLabel = styleId == STYLE_MINIMAL_ISLAND || styleId == STYLE_CYBER_PRISM
                if (!hideInactiveLabel || isSel) {
                    content.addView(TextView(context).apply {
                        text = label
                        setTextColor(if (isSel) actTint else inactTint)
                        textSize = 7.8f
                        typeface = fontBold
                        maxLines = 1
                        setPadding(0, dp(2), 0, 0)
                    })
                }
                cell.addView(content)
                row.addView(cell)
            }

            barFrame.addView(row)
            stage.addView(barFrame)
            return stage
        }

        fun rebuildList() {
            listHost.removeAllViews()
            ALL_STYLES.forEachIndexed { idx, spec ->
                val isSel = spec.id == selectedId
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        if (isSel) intArrayOf("#1D2A40".toColorInt(), "#121A2B".toColorInt())
                        else intArrayOf("#131722".toColorInt(), "#0F121B".toColorInt())
                    ).apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 18f * d
                        setStroke(dp(1), if (isSel) "#9938BDF8".toColorInt() else "#1E2534".toColorInt())
                    }
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(12) }
                    setOnClickListener {
                        selectedId = spec.id
                        UserPreferencesManager.setBottomBarStyle(context, spec.id)
                        notifyStyleChanged()
                        onApplied(spec.id)
                        rebuildList()
                    }
                }

                val titleRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val txtCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                txtCol.addView(TextView(context).apply {
                    text = "${idx + 1}. ${tr(spec.nameAr, spec.nameFr, spec.nameEn)}"
                    setTextColor(Color.WHITE)
                    textSize = 14.5f
                    typeface = fontBold
                })
                txtCol.addView(TextView(context).apply {
                    text = tr(spec.descAr, spec.descFr, spec.descEn)
                    setTextColor("#94A3B8".toColorInt())
                    textSize = 11.5f
                    typeface = fontReg
                    setPadding(0, dp(2), 0, 0)
                })
                titleRow.addView(txtCol)

                val badge = FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isSel) "#38BDF8".toColorInt() else "#1AFFFFFF".toColorInt())
                        setStroke(dp(1), if (isSel) "#7DD3FC".toColorInt() else "#2EFFFFFF".toColorInt())
                    }
                    if (isSel) {
                        addView(ImageView(context).apply {
                            setImageResource(R.drawable.ic_watched_check)
                            setColorFilter("#0B0D12".toColorInt())
                            layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                        })
                    }
                }
                titleRow.addView(badge)

                card.addView(titleRow)
                card.addView(buildLiveMiniPreview(spec.id))

                AnimUtils.attachPressBounce(card)
                DeviceDisplayUtils.attachTvFocusEffect(card, 1.02f, 18f, true)
                listHost.addView(card)
            }
        }

        rebuildList()

        sheet.setContentView(root)
        sheet.behavior.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
        sheet.setOnShowListener {
            sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)
        }
        AppFontManager.applyToDialog(sheet, context)
        sheet.show()
    }

    // ────────────────────────── 10 DISTINCT BAR DRAWABLES ──────────────────────────

    /** 1. Obsidian Floating Dock (KEPT AS-IS) */
    private class ObsidianDockBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = h / 2f
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#F5111216".toColorInt(), "#FA08090C".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, bg)
            stroke.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#2BFFFFFF".toColorInt(), "#12FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, stroke)
        }
        override fun setAlpha(a: Int) { bg.alpha = a; stroke.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class ObsidianActivePillDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#E50914".toColorInt() }
        private val r = RectF()
        private val br = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(0f, 0f, w, h)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#E02B2E38".toColorInt(), "#E01F2129".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, fill)
            val bw = w * 0.34f
            br.set((w - bw) / 2f, h - 3.2f * d, (w + bw) / 2f, h - 1.2f * d)
            canvas.drawRoundRect(br, 2f * d, 2f * d, bar)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 2. Liquid Glass Crystal — pure Apple-style transparent water-glass with specular gleam & refractive bevel */
    private class LiquidGlassCrystalBarDrawable(private val d: Float) : Drawable() {
        private val glass = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topSheen = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bottomBounce = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d }
        private val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f * d }
        private val r = RectF()
        private val sr = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = h / 2f
            r.set(d * 0.7f, d * 0.7f, w - d * 0.7f, h - d * 0.7f)
            // Crystal-clear translucent liquid tint (lets underlying content shimmer through)
            glass.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf("#59DCEEFF".toColorInt(), "#381B2538".toColorInt(), "#4D93C5FD".toColorInt()),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(r, rad, rad, glass)
            // Top curved liquid specular highlight
            sr.set(d * 6f, d * 1.4f, w - d * 6f, h * 0.42f)
            topSheen.shader = LinearGradient(0f, 0f, 0f, h * 0.42f, intArrayOf("#66FFFFFF".toColorInt(), "#00FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, rad, rad, topSheen)
            // Subtle bottom caustic bounce light
            sr.set(d * 10f, h * 0.68f, w - d * 10f, h - d * 1.6f)
            bottomBounce.shader = LinearGradient(0f, h * 0.68f, 0f, h, intArrayOf("#00FFFFFF".toColorInt(), "#2EBAE6FD".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, rad, rad, bottomBounce)
            // Bright prismatic crystal outer rim
            rim.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#CCFFFFFF".toColorInt(), "#4D7DD3FC".toColorInt(), "#B3FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
            r.inset(1.7f * d, 1.7f * d)
            innerRim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#4DFFFFFF".toColorInt(), "#14FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, innerRim)
        }
        override fun setAlpha(a: Int) { glass.alpha = a; rim.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { glass.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class LiquidGlassCrystalBubbleDrawable(private val d: Float) : Drawable() {
        private val bubble = Paint(Paint.ANTI_ALIAS_FLAG)
        private val spec = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val r = RectF()
        private val sr = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bubble.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#66FFFFFF".toColorInt(), "#2E38BDF8".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bubble)
            sr.set(d * 5f, d * 1.5f, w - d * 5f, h * 0.45f)
            spec.shader = LinearGradient(0f, 0f, 0f, h * 0.45f, intArrayOf("#70FFFFFF".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, h / 2f, h / 2f, spec)
            rim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#CCFFFFFF".toColorInt(), "#55BAE6FD".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bubble.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bubble.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 3. Deep Frosted Blur — standalone smoked matte frosted dock with icy blue active pill */
    private class FrostedBlurBarDrawable(private val d: Float) : Drawable() {
        private val base = Paint(Paint.ANTI_ALIAS_FLAG)
        private val mist = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = 22f * d
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            base.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#BF1A2130".toColorInt(), "#CC111622".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, base)
            mist.shader = RadialGradient(w * 0.5f, 0f, w * 0.65f, intArrayOf("#28FFFFFF".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, mist)
            rim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#48FFFFFF".toColorInt(), "#14FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
        }
        override fun setAlpha(a: Int) { base.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { base.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class FrostedBlurActivePillDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#5538BDF8".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#3838BDF8".toColorInt(), "#1A0284C7".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 15f * d, 15f * d, fill)
            canvas.drawRoundRect(r, 15f * d, 15f * d, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 4. Minimal Icon Island Pro — Dynamic jet-black capsule with pure-white high-contrast active pill */
    private class MinimalIslandProBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#FA0B0D12".toColorInt(), "#FF050609".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            stroke.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#3DFFFFFF".toColorInt(), "#14FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, stroke)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class MinimalIslandProWhiteChipDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(0f, 0f, w, h)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#FFFFFFFF".toColorInt(), "#FFE6ECF5".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, fill)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 5. Royal Neon Halo (KEPT AS-IS) */
    private class RoyalHaloBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = 20f * d
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#F514121C".toColorInt(), "#FA0A0910".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, bg)
            stroke.shader = LinearGradient(0f, 0f, w, 0f, intArrayOf("#18E50914".toColorInt(), "#5CE50914".toColorInt(), "#18E50914".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, stroke)
        }
        override fun setAlpha(a: Int) { bg.alpha = a; stroke.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class RoyalHaloRadialActiveDrawable(private val d: Float) : Drawable() {
        private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#FF3B47".toColorInt() }
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            halo.shader = RadialGradient(
                w / 2f, h * 0.44f, (minOf(w, h) * 0.62f).coerceAtLeast(4f),
                intArrayOf("#66E50914".toColorInt(), "#1CE50914".toColorInt(), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, halo)
            canvas.drawCircle(w / 2f, h - 3.5f * d, 2.3f * d, dot)
        }
        override fun setAlpha(a: Int) { halo.alpha = a; dot.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { halo.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 6. NEW: Cinema Edge Ribbon — full-width OLED dock with radiant sky-white top beam */
    private class CinemaRibbonBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#24FFFFFF".toColorInt() }
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#F80A0C12".toColorInt(), "#FF040508".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, bg)
            canvas.drawRect(0f, 0f, w, 1f * d, topLine)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class CinemaRibbonTopBeamDrawable(private val d: Float) : Drawable() {
        private val topBar = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        private val br = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            glow.shader = LinearGradient(0f, 0f, 0f, h * 0.72f, intArrayOf("#3D38BDF8".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h * 0.72f, glow)
            val bw = w * 0.68f
            br.set((w - bw) / 2f, 0f, (w + bw) / 2f, 3f * d)
            topBar.shader = LinearGradient((w - bw) / 2f, 0f, (w + bw) / 2f, 0f, intArrayOf("#7DD3FC".toColorInt(), Color.WHITE, "#7DD3FC".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(br, 2f * d, 2f * d, topBar)
        }
        override fun setAlpha(a: Int) { topBar.alpha = a; glow.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { topBar.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 7. NEW: Titanium Segmented Bar — brushed dark titanium bar with luminous sliding white segment */
    private class TitaniumSegmentBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = 18f * d
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#F5202530".toColorInt(), "#F814171F".toColorInt(), "#F51D212B".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, bg)
            rim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#4DFFFFFF".toColorInt(), "#1AFFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class TitaniumSegmentWhitePillDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(0f, 0f, w, h)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#FFFFFFFF".toColorInt(), "#FFDCE4F0".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 14f * d, 14f * d, fill)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 8. NEW: Aurora Velvet Dock — midnight indigo-velvet bar with cyan-violet aurora rim */
    private class AuroraVelvetBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.3f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = h / 2f
            r.set(d * 0.7f, d * 0.7f, w - d * 0.7f, h - d * 0.7f)
            bg.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#F211162B".toColorInt(), "#F50D1020".toColorInt(), "#F217122B".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, bg)
            rim.shader = LinearGradient(0f, 0f, w, 0f, intArrayOf("#8838BDF8".toColorInt(), "#88818CF8".toColorInt(), "#88C084FC".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class AuroraVelvetActiveGlowDrawable(private val d: Float) : Drawable() {
        private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
        private val br = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            halo.shader = RadialGradient(
                w / 2f, h * 0.5f, (minOf(w, h) * 0.65f).coerceAtLeast(4f),
                intArrayOf("#5538BDF8".toColorInt(), "#26818CF8".toColorInt(), Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, halo)
            val bw = w * 0.36f
            br.set((w - bw) / 2f, h - 3.2f * d, (w + bw) / 2f, h - 1f * d)
            bar.shader = LinearGradient(br.left, 0f, br.right, 0f, intArrayOf("#38BDF8".toColorInt(), "#C084FC".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(br, 2f * d, 2f * d, bar)
        }
        override fun setAlpha(a: Int) { halo.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { halo.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 9. NEW: Royal Gold Monolith — sharp matte-black architectural frame with champagne-gold trim */
    private class GoldMonolithBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = 11f * d
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#FA12110E".toColorInt(), "#FF090806".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, bg)
            rim.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#8CE5C17B".toColorInt(), "#38C8A252".toColorInt(), "#8CE5C17B".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class GoldMonolithActivePlateDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#99F5D08A".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#33F5D08A".toColorInt(), "#14C8A252".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 9f * d, 9f * d, fill)
            canvas.drawRoundRect(r, 9f * d, 9f * d, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 10. NEW: Prism Floating Orb — slim translucent dark rail with glowing circular orb around active tab */
    private class CyberPrismBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#2CFFFFFF".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val vPad = 6f * d
            val railH = (h - vPad * 2f).coerceAtLeast(12f)
            r.set(d * 0.5f, vPad, w - d * 0.5f, h - vPad)
            bg.shader = LinearGradient(0f, vPad, 0f, h - vPad, intArrayOf("#EB111622".toColorInt(), "#F2090C14".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, railH / 2f, railH / 2f, bg)
            canvas.drawRoundRect(r, railH / 2f, railH / 2f, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class CyberPrismOrbDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d }
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val cx = w / 2f
            val cy = h / 2f
            val rad = (minOf(w, h) / 2f) - d
            fill.shader = RadialGradient(cx, cy * 0.8f, rad.coerceAtLeast(4f), intArrayOf("#4438BDF8".toColorInt(), "#EB0F172A".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, rad, fill)
            rim.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#CC7DD3FC".toColorInt(), "#5538BDF8".toColorInt(), "#CCFFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, rad, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
