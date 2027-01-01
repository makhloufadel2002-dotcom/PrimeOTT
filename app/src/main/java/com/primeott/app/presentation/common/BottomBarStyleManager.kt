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
 * 20 Genuinely Distinct Bottom Navigation Bar Architectures + Real Live Preview Picker.
 */
object BottomBarStyleManager {

    const val STYLE_LIQUID_GLASS_PRO = "liquid_glass_pro"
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
    // 10 Brand-New Luxury Designs (v4.0.9)
    const val STYLE_VELVET_CRIMSON_PILL = "velvet_crimson_pill"
    const val STYLE_APPLE_PURE_DOCK = "apple_pure_dock"
    const val STYLE_EMERALD_OBSIDIAN = "emerald_obsidian"
    const val STYLE_CARBON_NOTCH = "carbon_notch"
    const val STYLE_RUBY_GLASS = "ruby_glass"
    const val STYLE_PLATINUM_MINIMAL = "platinum_minimal"
    const val STYLE_SUNSET_AMBER = "sunset_amber"
    const val STYLE_STEALTH_DOTS = "stealth_dots"
    const val STYLE_DOUBLE_FRAME = "double_frame"
    const val STYLE_NEON_HORIZON = "neon_horizon"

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
            id = STYLE_LIQUID_GLASS_PRO,
            nameAr = "الزجاج السائل الكامل (Liquid Glass Pro)",
            nameFr = "Liquid Glass Pro (Apple)",
            nameEn = "Liquid Glass Pro Bar",
            descAr = "شريط زجاجي سائل فائق النقاء بعدسة مكبّرة شفافة ولمعة كرستالية فاخرة (بدون أزرق)",
            descFr = "Barre verre liquide pur à lentille réfractive claire et rebord prismatique",
            descEn = "Flagship Apple-style hybrid glass dock with clear magnifying liquid lens"
        ),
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
            nameAr = "الزجاج السائل الشفاف (Liquid Glass)",
            nameFr = "Verre Liquide Pur",
            nameEn = "Liquid Glass Crystal",
            descAr = "زجاج سائل نقي خفيف بدون أي لون أزرق بلمعة كريستالية صافية",
            descFr = "Verre liquide clair et léger sans teinte bleue avec reflets cristal",
            descEn = "Ultra-light pure neutral crystal liquid glass with clean specular refraction"
        ),
        StyleSpec(
            id = STYLE_FROSTED_BLUR,
            nameAr = "الضباب المصنفر الأحمر (Frosted Red)",
            nameFr = "Flou Givré Cramoisi",
            nameEn = "Deep Frosted Blur",
            descAr = "خلفية ضبابية فحمية محايدة بدون أزرق مع تركيز قرمزي أحمر فاخر",
            descFr = "Effet flou givré charbon neutre avec focus rouge cramoisi",
            descEn = "Neutral smoked frosted blur dock with bold crimson red active focus"
        ),
        StyleSpec(
            id = STYLE_MINIMAL_ISLAND,
            nameAr = "جزيرة الأيقونات المطوّرة (Dynamic Island)",
            nameFr = "Îlot Minimaliste Pro",
            nameEn = "Minimal Icon Island Pro",
            descAr = "جزيرة سوداء أنيقة مع كبسولة بيضاء ناصعة للأيقونة النشطة فقط",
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
            descAr = "شريط OLED ممتد بعرض الشاشة مع شعاع علوي مضيء فوق التبويب النشط",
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
        ),
        // ─── 10 NEW DESIGNS (v4.0.9) ───
        StyleSpec(
            id = STYLE_VELVET_CRIMSON_PILL,
            nameAr = "الكبسولة القرمزية المخملية",
            nameFr = "Pilule Cramoisie Velours",
            nameEn = "Velvet Crimson Pill",
            descAr = "كبسولة سوداء مخملية مع زر نشط أحمر قرمزي مشبع وأيقونة بيضاء ناصعة",
            descFr = "Capsule noire velours avec pilule active rouge intense et icône blanche",
            descEn = "Matte black dock with bold solid crimson active pill & crisp white icon"
        ),
        StyleSpec(
            id = STYLE_APPLE_PURE_DOCK,
            nameAr = "زجاج آبل الفضي الفاتح",
            nameFr = "Dock Verre Argent Clair",
            nameEn = "Apple Silver Frost Dock",
            descAr = "شريط زجاجي فضي ناصع بتباين فاخر مع أيقونات داكنة وتركيز أحمر قرمزي",
            descFr = "Dock verre argenté lumineux avec icônes sombres et focus rouge cramoisi",
            descEn = "Translucent pearl-silver frosted dock with crisp dark icons & crimson active pill"
        ),
        StyleSpec(
            id = STYLE_EMERALD_OBSIDIAN,
            nameAr = "الزمرد الأسود (Emerald Carbon)",
            nameFr = "Carbone Émeraude",
            nameEn = "Emerald Obsidian",
            descAr = "إطار كربوني أسود بحافة زمردية ناعمة وإضاءة خضراء ملكية للتبويب النشط",
            descFr = "Cadre carbone noir bordé d'émeraude avec focus vert lumineux",
            descEn = "Carbon-black floating bar with brushed emerald trim & jade active glow"
        ),
        StyleSpec(
            id = STYLE_CARBON_NOTCH,
            nameAr = "شريط الليزر السفلي (Carbon Notch)",
            nameFr = "Encoche Laser Carbone",
            nameEn = "Carbon Precision Notch",
            descAr = "شريط ممتد بعرض الشاشة مع نوتش ليزر أحمر سفلي وشعاع صاعد أنيق",
            descFr = "Barre pleine largeur avec encoche laser rouge inférieure et faisceau ascendant",
            descEn = "Edge-to-edge matte carbon dock with glowing crimson bottom laser notch"
        ),
        StyleSpec(
            id = STYLE_RUBY_GLASS,
            nameAr = "الزجاج الياقوتي (Ruby Smoked)",
            nameFr = "Verre Rubis Fumé",
            nameEn = "Ruby Smoked Glass",
            descAr = "زجاج داكن ياقوتي فاخر بلمعة وردية دافئة وأيقونة بيضاء متوهجة",
            descFr = "Verre fumé rubis profond avec reflets chauds et icône blanche lumineuse",
            descEn = "Deep wine-ruby translucent smoked glass with warm rose specular edge"
        ),
        StyleSpec(
            id = STYLE_PLATINUM_MINIMAL,
            nameAr = "خط البلاتين البسيط (Platinum Line)",
            nameFr = "Ligne Platine Épurée",
            nameEn = "Platinum Minimal Line",
            descAr = "تصميم فائق البساطة بحافة بلاتينية رفيعة وخط أبيض علوي بدون كبسولة ثقيلة",
            descFr = "Design ultra-minimaliste à bord platine fin et trait blanc épuré",
            descEn = "Ultra-minimal dark rail with brushed platinum hairline & pure-white active bar"
        ),
        StyleSpec(
            id = STYLE_SUNSET_AMBER,
            nameAr = "العنبر الذهبي (Sunset Amber)",
            nameFr = "Ambre Crépuscule",
            nameEn = "Sunset Amber Luxe",
            descAr = "تصميم دافئ بلون الإسبرسو الداكن مع حافة عنبرية ذهبية وتوهج دافئ",
            descFr = "Dock expresso sombre bordé d'ambre chaud avec pilule dorée",
            descEn = "Warm espresso-obsidian capsule with glowing copper-amber rim & golden pill"
        ),
        StyleSpec(
            id = STYLE_STEALTH_DOTS,
            nameAr = "النقطة الخفية (Stealth Micro-Dot)",
            nameFr = "Point Furtif Minimal",
            nameEn = "Stealth Floating Dots",
            descAr = "شريط مضغوط للأيقونات فقط بدون نصوص مزعجة مع نقطة قرمزية متوهجة أسفل النشط",
            descFr = "Barre compacte icônes seules avec point lumineux cramoisi sous l'onglet actif",
            descEn = "Icon-only stealth black capsule with a glowing crimson micro-dot indicator"
        ),
        StyleSpec(
            id = STYLE_DOUBLE_FRAME,
            nameAr = "الإطار المزدوج الفاخر (Couture)",
            nameFr = "Double Cadre Couture",
            nameEn = "Double-Bezel Couture",
            descAr = "إطار مزدوج بتفاصيل هندسية راقية مع بطاقة نشطة فضية-سوداء بارزة",
            descFr = "Double cadre architectural avec plaque active satinée en relief",
            descEn = "Architectural dual-bezel luxury frame with elevated metallic active plate"
        ),
        StyleSpec(
            id = STYLE_NEON_HORIZON,
            nameAr = "أفق القرمزي (Crimson Horizon)",
            nameFr = "Horizon Cramoisi",
            nameEn = "Crimson Horizon Arc",
            descAr = "شريط عائم عريض بخط أفق قرمزي متدرج على الحافة السفلية وهالة ضوئية ناعمة",
            descFr = "Dock flottant avec arc d'horizon cramoisi-rose lumineux sur la bordure",
            descEn = "Curved obsidian dock with glowing crimson-rose horizon arc & spotlight"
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
            STYLE_LIQUID_GLASS_PRO -> LiquidGlassKit.GlassSurfaceDrawable(
                density = density,
                cornerRadiusDp = 99f,
                surface = LiquidGlassKit.Surface.HYBRID,
                strokeWidthDp = 1.25f,
                pillShape = true
            )
            STYLE_LIQUID_GLASS -> LiquidGlassCrystalBarDrawable(density)
            STYLE_FROSTED_BLUR -> FrostedBlurBarDrawable(density)
            STYLE_MINIMAL_ISLAND -> MinimalIslandProBarDrawable(density)
            STYLE_ROYAL_HALO -> RoyalHaloBarDrawable(density)
            STYLE_CINEMA_RIBBON, "crimson_edge" -> CinemaRibbonBarDrawable(density)
            STYLE_TITANIUM_SEGMENT -> TitaniumSegmentBarDrawable(density)
            STYLE_AURORA_VELVET -> AuroraVelvetBarDrawable(density)
            STYLE_GOLD_MONOLITH -> GoldMonolithBarDrawable(density)
            STYLE_CYBER_PRISM -> CyberPrismBarDrawable(density)
            STYLE_VELVET_CRIMSON_PILL -> VelvetCrimsonPillBarDrawable(density)
            STYLE_APPLE_PURE_DOCK -> ApplePureSilverBarDrawable(density)
            STYLE_EMERALD_OBSIDIAN -> EmeraldObsidianBarDrawable(density)
            STYLE_CARBON_NOTCH -> CarbonNotchBarDrawable(density)
            STYLE_RUBY_GLASS -> RubyGlassBarDrawable(density)
            STYLE_PLATINUM_MINIMAL -> PlatinumMinimalBarDrawable(density)
            STYLE_SUNSET_AMBER -> SunsetAmberBarDrawable(density)
            STYLE_STEALTH_DOTS -> StealthDotsBarDrawable(density)
            STYLE_DOUBLE_FRAME -> DoubleFrameCoutureBarDrawable(density)
            STYLE_NEON_HORIZON -> NeonHorizonBarDrawable(density)
            else -> ObsidianDockBarDrawable(density)
        }
    }

    fun createActiveIndicatorDrawable(styleId: String, density: Float): Drawable {
        return when (styleId) {
            STYLE_LIQUID_GLASS_PRO -> LiquidGlassKit.GlassSurfaceDrawable(
                density = density,
                cornerRadiusDp = 99f,
                surface = LiquidGlassKit.Surface.LIQUID,
                strokeWidthDp = 1.35f,
                pillShape = true
            )
            STYLE_LIQUID_GLASS -> LiquidGlassCrystalBubbleDrawable(density)
            STYLE_FROSTED_BLUR -> FrostedBlurRedActivePillDrawable(density)
            STYLE_MINIMAL_ISLAND -> MinimalIslandProWhiteChipDrawable(density)
            STYLE_ROYAL_HALO -> RoyalHaloRadialActiveDrawable(density)
            STYLE_CINEMA_RIBBON, "crimson_edge" -> CinemaRibbonTopBeamDrawable(density)
            STYLE_TITANIUM_SEGMENT -> TitaniumSegmentWhitePillDrawable(density)
            STYLE_AURORA_VELVET -> AuroraVelvetActiveGlowDrawable(density)
            STYLE_GOLD_MONOLITH -> GoldMonolithActivePlateDrawable(density)
            STYLE_CYBER_PRISM -> CyberPrismOrbDrawable(density)
            STYLE_VELVET_CRIMSON_PILL -> VelvetCrimsonSolidPillDrawable(density)
            STYLE_APPLE_PURE_DOCK -> ApplePureActiveChipDrawable(density)
            STYLE_EMERALD_OBSIDIAN -> EmeraldActivePillDrawable(density)
            STYLE_CARBON_NOTCH -> CarbonNotchBottomBeamDrawable(density)
            STYLE_RUBY_GLASS -> RubyGlassActiveBubbleDrawable(density)
            STYLE_PLATINUM_MINIMAL -> PlatinumTopLineDrawable(density)
            STYLE_SUNSET_AMBER -> SunsetAmberActivePillDrawable(density)
            STYLE_STEALTH_DOTS -> StealthCrimsonDotDrawable(density)
            STYLE_DOUBLE_FRAME -> DoubleFrameActivePlateDrawable(density)
            STYLE_NEON_HORIZON -> NeonHorizonSpotlightDrawable(density)
            else -> ObsidianActivePillDrawable(density)
        }
    }

    fun activeIconTintHex(styleId: String): String = when (styleId) {
        STYLE_LIQUID_GLASS_PRO -> "#FFFFFF"
        STYLE_LIQUID_GLASS -> "#FFFFFF"
        STYLE_FROSTED_BLUR -> "#FF2A36"
        STYLE_MINIMAL_ISLAND -> "#0B0D12"
        STYLE_ROYAL_HALO -> "#FF4D57"
        STYLE_CINEMA_RIBBON, "crimson_edge" -> "#38BDF8"
        STYLE_TITANIUM_SEGMENT -> "#0B0D12"
        STYLE_AURORA_VELVET -> "#7DD3FC"
        STYLE_GOLD_MONOLITH -> "#F5D08A"
        STYLE_CYBER_PRISM -> "#38BDF8"
        STYLE_VELVET_CRIMSON_PILL -> "#FFFFFF"
        STYLE_APPLE_PURE_DOCK -> "#E50914"
        STYLE_EMERALD_OBSIDIAN -> "#34D399"
        STYLE_CARBON_NOTCH -> "#FF3B47"
        STYLE_RUBY_GLASS -> "#FFFFFF"
        STYLE_PLATINUM_MINIMAL -> "#FFFFFF"
        STYLE_SUNSET_AMBER -> "#FBBF24"
        STYLE_STEALTH_DOTS -> "#FFFFFF"
        STYLE_DOUBLE_FRAME -> "#FFFFFF"
        STYLE_NEON_HORIZON -> "#FF4D6D"
        else -> "#FF1E27"
    }

    fun inactiveIconTintHex(styleId: String): String = when (styleId) {
        STYLE_LIQUID_GLASS_PRO -> "#D2D7E0"
        STYLE_LIQUID_GLASS -> "#D6DAE2"
        STYLE_FROSTED_BLUR -> "#B4B8C4"
        STYLE_MINIMAL_ISLAND -> "#8F9BB0"
        STYLE_ROYAL_HALO -> "#A8B2C5"
        STYLE_CINEMA_RIBBON, "crimson_edge" -> "#8D99AE"
        STYLE_TITANIUM_SEGMENT -> "#A3AEBF"
        STYLE_AURORA_VELVET -> "#9AA8C7"
        STYLE_GOLD_MONOLITH -> "#9C9482"
        STYLE_CYBER_PRISM -> "#94A3B8"
        STYLE_VELVET_CRIMSON_PILL -> "#9CA3AF"
        STYLE_APPLE_PURE_DOCK -> "#4B5563"
        STYLE_EMERALD_OBSIDIAN -> "#8AA39B"
        STYLE_CARBON_NOTCH -> "#8C93A4"
        STYLE_RUBY_GLASS -> "#C7A6AE"
        STYLE_PLATINUM_MINIMAL -> "#7D8596"
        STYLE_SUNSET_AMBER -> "#A89882"
        STYLE_STEALTH_DOTS -> "#7A8191"
        STYLE_DOUBLE_FRAME -> "#8D96A8"
        STYLE_NEON_HORIZON -> "#A498A8"
        else -> "#D0D7E2"
    }

    private fun isFullWidthEdgeStyle(styleId: String): Boolean =
        styleId == STYLE_CINEMA_RIBBON || styleId == "crimson_edge" || styleId == STYLE_CARBON_NOTCH

    private fun isIconOnlyStyle(styleId: String): Boolean =
        styleId == STYLE_STEALTH_DOTS

    private fun isActiveLabelOnlyStyle(styleId: String): Boolean =
        styleId == STYLE_MINIMAL_ISLAND || styleId == STYLE_CYBER_PRISM || styleId == STYLE_PLATINUM_MINIMAL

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
        when {
            isFullWidthEdgeStyle(styleId) -> {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM
                lp.leftMargin = 0
                lp.rightMargin = 0
                lp.bottomMargin = 0
                floatingBottomBar.setPadding(dp(4), 0, dp(4), dp(2))
            }
            styleId == STYLE_MINIMAL_ISLAND || styleId == STYLE_STEALTH_DOTS -> {
                lp.width = if (isLarge) dp(420) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(54)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(26)
                lp.rightMargin = if (isLarge) 0 else dp(26)
                lp.bottomMargin = dp(14)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            styleId == STYLE_GOLD_MONOLITH || styleId == STYLE_DOUBLE_FRAME -> {
                lp.width = if (isLarge) dp(540) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(12)
                lp.rightMargin = if (isLarge) 0 else dp(12)
                lp.bottomMargin = dp(12)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            styleId == STYLE_CYBER_PRISM || styleId == STYLE_PLATINUM_MINIMAL -> {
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
            when {
                isFullWidthEdgeStyle(styleId) -> {
                    indLp.width = dp(58)
                    indLp.height = dp(58)
                    indLp.gravity = Gravity.TOP or Gravity.LEFT
                }
                styleId == STYLE_LIQUID_GLASS_PRO -> {
                    indLp.width = dp(64)
                    indLp.height = dp(46)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                styleId == STYLE_MINIMAL_ISLAND || styleId == STYLE_VELVET_CRIMSON_PILL -> {
                    indLp.width = dp(62)
                    indLp.height = dp(42)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                styleId == STYLE_CYBER_PRISM -> {
                    indLp.width = dp(46)
                    indLp.height = dp(46)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                styleId == STYLE_STEALTH_DOTS || styleId == STYLE_PLATINUM_MINIMAL -> {
                    indLp.width = dp(54)
                    indLp.height = dp(46)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                styleId == STYLE_ROYAL_HALO || styleId == STYLE_AURORA_VELVET || styleId == STYLE_NEON_HORIZON -> {
                    indLp.width = dp(64)
                    indLp.height = dp(50)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                styleId == STYLE_TITANIUM_SEGMENT || styleId == STYLE_DOUBLE_FRAME -> {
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
            tv.visibility = when {
                isIconOnlyStyle(styleId) -> View.GONE
                isActiveLabelOnlyStyle(styleId) -> if (idx == activeIndex) View.VISIBLE else View.GONE
                else -> View.VISIBLE
            }
        }
    }

    /**
     * Live Interactive Preview Picker Sheet for Settings — shows REAL live miniature bars
     * for all 21 genuinely different Bottom Bar architectures inside our Liquid Glass sheet.
     */
    fun showBottomBarPickerSheet(context: Context, onApplied: (String) -> Unit = {}) {
        val d = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val fontBold = AppFontManager.getBold(context)
        val fontReg = AppFontManager.getRegular(context)
        val glass = LiquidGlassKit.isGlassMode(context)
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) {
            "ar" -> ar; "fr" -> fr; else -> en
        }

        val (sheet, root) = LiquidGlassKit.createGlassBottomSheet(context)
        var selectedId = UserPreferencesManager.getBottomBarStyle(context)

        root.addView(
            LiquidGlassKit.makeSheetHeader(
                context = context,
                title = tr("تصميم شريط التنقل السفلي", "Style de la barre inférieure", "Bottom Navigation Bar"),
                subtitle = tr(
                    "21 تصميماً مختلفاً مع معاينة حية فورية — يتضمن الزجاج السائل الاحترافي",
                    "21 designs distincts avec aperçu en direct — inclut Liquid Glass Pro",
                    "21 distinct designs with live preview — includes Liquid Glass Pro"
                ),
                iconRes = R.drawable.ic_nav_home,
                accentHex = "#FF3B47",
                onClose = { sheet.dismiss() }
            )
        )

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                minOf((context.resources.displayMetrics.heightPixels * 0.68f).toInt(), dp(580))
            )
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
            val isEdge = isFullWidthEdgeStyle(styleId)
            val isCompact = styleId == STYLE_MINIMAL_ISLAND || styleId == STYLE_STEALTH_DOTS
            val stage = FrameLayout(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    when (styleId) {
                        STYLE_LIQUID_GLASS_PRO -> intArrayOf("#3B1620".toColorInt(), "#241928".toColorInt(), "#111218".toColorInt())
                        STYLE_LIQUID_GLASS -> intArrayOf("#2B2C32".toColorInt(), "#1A1B20".toColorInt(), "#0F1014".toColorInt())
                        STYLE_FROSTED_BLUR -> intArrayOf("#261518".toColorInt(), "#171417".toColorInt(), "#0D0B0E".toColorInt())
                        STYLE_AURORA_VELVET -> intArrayOf("#1B1938".toColorInt(), "#11182C".toColorInt(), "#090C16".toColorInt())
                        STYLE_GOLD_MONOLITH, STYLE_SUNSET_AMBER -> intArrayOf("#241E14".toColorInt(), "#151310".toColorInt(), "#0B0A08".toColorInt())
                        STYLE_EMERALD_OBSIDIAN -> intArrayOf("#11261E".toColorInt(), "#0C1814".toColorInt(), "#070D0B".toColorInt())
                        STYLE_RUBY_GLASS, STYLE_VELVET_CRIMSON_PILL, STYLE_NEON_HORIZON -> intArrayOf("#2A1118".toColorInt(), "#180B10".toColorInt(), "#0B070A".toColorInt())
                        STYLE_APPLE_PURE_DOCK -> intArrayOf("#26282E".toColorInt(), "#191B20".toColorInt(), "#101116".toColorInt())
                        else -> intArrayOf("#1E1520".toColorInt(), "#131724".toColorInt(), "#090B10".toColorInt())
                    }
                ).apply {
                    cornerRadius = 14f * d
                }
                setPadding(
                    if (isEdge) 0 else if (isCompact) dp(18) else dp(8),
                    dp(12),
                    if (isEdge) 0 else if (isCompact) dp(18) else dp(8),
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
                STYLE_LIQUID_GLASS_PRO -> "#70FF3B47"
                STYLE_LIQUID_GLASS -> "#59FFFFFF"
                STYLE_FROSTED_BLUR, STYLE_VELVET_CRIMSON_PILL, STYLE_CARBON_NOTCH, STYLE_RUBY_GLASS, STYLE_NEON_HORIZON -> "#66E50914"
                STYLE_AURORA_VELVET -> "#77A855F7"
                STYLE_GOLD_MONOLITH, STYLE_SUNSET_AMBER -> "#55F59E0B"
                STYLE_EMERALD_OBSIDIAN -> "#6610B981"
                STYLE_CYBER_PRISM -> "#6638BDF8"
                STYLE_APPLE_PURE_DOCK -> "#55E50914"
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
                        isEdge -> 48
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
                val showLabel = when {
                    isIconOnlyStyle(styleId) -> false
                    isActiveLabelOnlyStyle(styleId) -> isSel
                    else -> true
                }
                if (showLabel) {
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
                    background = when {
                        glass && isSel -> LiquidGlassKit.GlassSurfaceDrawable(
                            d, 20f, LiquidGlassKit.Surface.TINTED,
                            tintColor = "#2E1218".toColorInt(), strokeWidthDp = 1.25f
                        )
                        glass -> LiquidGlassKit.GlassSurfaceDrawable(
                            d, 20f, LiquidGlassKit.Surface.FROSTED, strokeWidthDp = 1f
                        )
                        else -> GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            if (isSel) intArrayOf("#24151A".toColorInt(), "#150D11".toColorInt())
                            else intArrayOf("#14161E".toColorInt(), "#0E1017".toColorInt())
                        ).apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = 18f * d
                            setStroke(dp(1), if (isSel) "#CCE50914".toColorInt() else "#1E2534".toColorInt())
                        }
                    }
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(10) }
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
                        setColor(if (isSel) "#E50914".toColorInt() else "#1AFFFFFF".toColorInt())
                        setStroke(dp(1), if (isSel) "#FF6B73".toColorInt() else "#2EFFFFFF".toColorInt())
                    }
                    if (isSel) {
                        addView(ImageView(context).apply {
                            setImageResource(R.drawable.ic_watched_check)
                            setColorFilter(Color.WHITE)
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
        sheet.show()
    }

    // ────────────────────────── 20 DISTINCT BAR DRAWABLES ──────────────────────────

    /** 1. Obsidian Floating Dock */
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

    /** 2. Liquid Glass Crystal — ZERO BLUE: ultra-light pure neutral water-crystal glass */
    private class LiquidGlassCrystalBarDrawable(private val d: Float) : Drawable() {
        private val glass = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topSheen = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bottomBounce = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f * d }
        private val r = RectF()
        private val sr = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = h / 2f
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            // Pure neutral transparent crystal glass — zero blue cast
            glass.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf("#30FFFFFF".toColorInt(), "#2616171C".toColorInt(), "#26FFFFFF".toColorInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(r, rad, rad, glass)
            sr.set(d * 6f, d * 1.4f, w - d * 6f, h * 0.40f)
            topSheen.shader = LinearGradient(0f, 0f, 0f, h * 0.40f, intArrayOf("#4DFFFFFF".toColorInt(), "#00FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, rad, rad, topSheen)
            sr.set(d * 10f, h * 0.70f, w - d * 10f, h - d * 1.5f)
            bottomBounce.shader = LinearGradient(0f, h * 0.70f, 0f, h, intArrayOf("#00FFFFFF".toColorInt(), "#24FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, rad, rad, bottomBounce)
            rim.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#A6FFFFFF".toColorInt(), "#38FFFFFF".toColorInt(), "#99FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
            r.inset(1.5f * d, 1.5f * d)
            innerRim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#3DFFFFFF".toColorInt(), "#10FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, innerRim)
        }
        override fun setAlpha(a: Int) { glass.alpha = a; rim.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { glass.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class LiquidGlassCrystalBubbleDrawable(private val d: Float) : Drawable() {
        private val bubble = Paint(Paint.ANTI_ALIAS_FLAG)
        private val spec = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d }
        private val r = RectF()
        private val sr = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bubble.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#4AFFFFFF".toColorInt(), "#1EFFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bubble)
            sr.set(d * 5f, d * 1.4f, w - d * 5f, h * 0.44f)
            spec.shader = LinearGradient(0f, 0f, 0f, h * 0.44f, intArrayOf("#5EFFFFFF".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, h / 2f, h / 2f, spec)
            rim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#B8FFFFFF".toColorInt(), "#38FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bubble.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bubble.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 3. Deep Frosted Blur — ZERO BLUE: neutral smoked charcoal blur with CRIMSON RED active focus */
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
            base.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#C818181D".toColorInt(), "#D90D0D11".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, base)
            mist.shader = RadialGradient(w * 0.5f, 0f, w * 0.65f, intArrayOf("#22FFFFFF".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, mist)
            rim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#45FFFFFF".toColorInt(), "#14FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
        }
        override fun setAlpha(a: Int) { base.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { base.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class FrostedBlurRedActivePillDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d; color = "#8CE50914".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#4AE50914".toColorInt(), "#1EB91C1C".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 15f * d, 15f * d, fill)
            canvas.drawRoundRect(r, 15f * d, 15f * d, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 4. Minimal Icon Island Pro */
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

    /** 5. Royal Neon Halo */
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

    /** 6. Cinema Edge Ribbon */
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

    /** 7. Titanium Segmented Bar */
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

    /** 8. Aurora Velvet Dock */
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

    /** 9. Royal Gold Monolith */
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

    /** 10. Prism Floating Orb */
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

    // ────────────────────────── 10 BRAND-NEW v4.0.9 DESIGNS ──────────────────────────

    /** 11. Velvet Crimson Pill — matte carbon bar + bold solid crimson active capsule */
    private class VelvetCrimsonPillBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d; color = "#28FFFFFF".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#F5120D10".toColorInt(), "#FA080608".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class VelvetCrimsonSolidPillDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(0f, 0f, w, h)
            fill.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#FF2633".toColorInt(), "#CC0914".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, fill)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 12. Apple Silver Frost Dock — bright translucent pearl-silver frosted capsule with crisp crimson focus */
    private class ApplePureSilverBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d; color = "#D9FFFFFF".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#E6F2F4F7".toColorInt(), "#D9DCE0E6".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class ApplePureActiveChipDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#FFFFFFFF".toColorInt() }
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#33E50914".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            canvas.drawRoundRect(r, h / 2f, h / 2f, fill)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 13. Emerald Obsidian — dark carbon capsule with brushed emerald trim & jade active highlight */
    private class EmeraldObsidianBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#F50C1411".toColorInt(), "#FA060A08".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 20f * d, 20f * d, bg)
            rim.shader = LinearGradient(0f, 0f, w, 0f, intArrayOf("#2210B981".toColorInt(), "#8834D399".toColorInt(), "#2210B981".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 20f * d, 20f * d, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class EmeraldActivePillDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#8834D399".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#3B10B981".toColorInt(), "#14059669".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 15f * d, 15f * d, fill)
            canvas.drawRoundRect(r, 15f * d, 15f * d, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 14. Carbon Precision Notch — full-width matte carbon dock with crimson bottom laser notch */
    private class CarbonNotchBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#1CFFFFFF".toColorInt() }
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#FA0B0C10".toColorInt(), "#FF050507".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, bg)
            canvas.drawRect(0f, 0f, w, 1f * d, topLine)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class CarbonNotchBottomBeamDrawable(private val d: Float) : Drawable() {
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        private val notch = Paint(Paint.ANTI_ALIAS_FLAG)
        private val br = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            glow.shader = LinearGradient(0f, h, 0f, h * 0.25f, intArrayOf("#4AE50914".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, h * 0.25f, w, h, glow)
            val bw = w * 0.62f
            br.set((w - bw) / 2f, h - 3.5f * d, (w + bw) / 2f, h)
            notch.shader = LinearGradient(br.left, 0f, br.right, 0f, intArrayOf("#B91C1C".toColorInt(), "#FF3B47".toColorInt(), "#B91C1C".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(br, 2f * d, 2f * d, notch)
        }
        override fun setAlpha(a: Int) { glow.alpha = a; notch.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { glow.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 15. Ruby Smoked Glass — deep wine-ruby translucent smoked capsule */
    private class RubyGlassBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val r = RectF()
        private val sr = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#D9290C13".toColorInt(), "#E614070B".toColorInt(), "#D9240A12".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            sr.set(d * 6f, d * 1.5f, w - d * 6f, h * 0.42f)
            sheen.shader = LinearGradient(0f, 0f, 0f, h * 0.42f, intArrayOf("#38FF9EAD".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, h / 2f, h / 2f, sheen)
            rim.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#88FF6B81".toColorInt(), "#2EFFFFFF".toColorInt(), "#88E50914".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class RubyGlassActiveBubbleDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#88FF8599".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#66E50914".toColorInt(), "#2E881337".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, fill)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 16. Platinum Minimal Line — ultra-slim transparent black rail + pure-white precision top indicator */
    private class PlatinumMinimalBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#D40A0B0E".toColorInt() }
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#5CE2E8F0".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            canvas.drawRoundRect(r, 16f * d, 16f * d, bg)
            canvas.drawRoundRect(r, 16f * d, 16f * d, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class PlatinumTopLineDrawable(private val d: Float) : Drawable() {
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val br = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val bw = w * 0.42f
            br.set((w - bw) / 2f, 1.5f * d, (w + bw) / 2f, 3.8f * d)
            canvas.drawRoundRect(br, 2f * d, 2f * d, line)
        }
        override fun setAlpha(a: Int) { line.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { line.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 17. Sunset Amber Luxe — warm espresso-black capsule with copper-amber rim & golden pill */
    private class SunsetAmberBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#F517110C".toColorInt(), "#FA0D0906".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            rim.shader = LinearGradient(0f, 0f, w, 0f, intArrayOf("#33F59E0B".toColorInt(), "#99FBBF24".toColorInt(), "#33EA580C".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class SunsetAmberActivePillDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#88FBBF24".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#40F59E0B".toColorInt(), "#18D97706".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, fill)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 18. Stealth Floating Dots — icon-only jet-black pill with glowing crimson micro-dot */
    private class StealthDotsBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#FA07080B".toColorInt() }
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#24FFFFFF".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class StealthCrimsonDotDrawable(private val d: Float) : Drawable() {
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#FF2432".toColorInt() }
        private val dr = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            glow.shader = RadialGradient(w / 2f, h - 5f * d, 14f * d, intArrayOf("#66E50914".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(w / 2f, h - 5f * d, 14f * d, glow)
            dr.set(w / 2f - 7f * d, h - 6.5f * d, w / 2f + 7f * d, h - 3.5f * d)
            canvas.drawRoundRect(dr, 99f * d, 99f * d, dot)
        }
        override fun setAlpha(a: Int) { glow.alpha = a; dot.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { dot.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 19. Double-Bezel Couture — architectural dual-bezel luxury frame with elevated active plate */
    private class DoubleFrameCoutureBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d; color = "#4AFFFFFF".toColorInt() }
        private val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f * d; color = "#24FFFFFF".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#FA14161D".toColorInt(), "#FF090A0E".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 14f * d, 14f * d, bg)
            canvas.drawRoundRect(r, 14f * d, 14f * d, outer)
            r.inset(3.2f * d, 3.2f * d)
            canvas.drawRoundRect(r, 11f * d, 11f * d, inner)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class DoubleFrameActivePlateDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d; color = "#88FFFFFF".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.6f, d * 0.6f, w - d * 0.6f, h - d * 0.6f)
            fill.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#36FFFFFF".toColorInt(), "#14FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 10f * d, 10f * d, fill)
            canvas.drawRoundRect(r, 10f * d, 10f * d, rim)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 20. Crimson Horizon Arc — curved matte obsidian dock with glowing crimson-rose horizon arc */
    private class NeonHorizonBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.7f, d * 0.7f, w - d * 0.7f, h - d * 0.7f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#F5120D14".toColorInt(), "#FA09060B".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            rim.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#22FFFFFF".toColorInt(), "#CCE50914".toColorInt(), "#CCFF4D6D".toColorInt(), "#22FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class NeonHorizonSpotlightDrawable(private val d: Float) : Drawable() {
        private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
        private val br = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            halo.shader = RadialGradient(
                w / 2f, h * 0.6f, (minOf(w, h) * 0.68f).coerceAtLeast(4f),
                intArrayOf("#59FF4D6D".toColorInt(), "#22E50914".toColorInt(), Color.TRANSPARENT),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, halo)
            val bw = w * 0.44f
            br.set((w - bw) / 2f, h - 3.2f * d, (w + bw) / 2f, h - 1f * d)
            bar.shader = LinearGradient(br.left, 0f, br.right, 0f, intArrayOf("#E50914".toColorInt(), "#FF4D6D".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(br, 2f * d, 2f * d, bar)
        }
        override fun setAlpha(a: Int) { halo.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { halo.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
