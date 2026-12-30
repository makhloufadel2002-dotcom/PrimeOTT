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
 * Part 6 (Items 22 & 23): 5 Genuinely Distinct Bottom Navigation Bar Architectures + Live Preview Picker.
 *
 * 1. OBSIDIAN_DOCK   — Matte smoked-obsidian floating capsule with graphite pill & crimson whisper bar
 * 2. LIQUID_GLASS    — Translucent frosted Liquid Glass capsule with luminous specular refraction & crystal rim
 * 3. CRIMSON_EDGE    — Edge-to-edge full-width OLED cinema bar with glowing top crimson active indicator line
 * 4. MINIMAL_ISLAND  — Compact centered minimalist floating island (icons only on inactive, label on active)
 * 5. ROYAL_HALO      — Elevated dark-velvet luxury dock with radial crimson ambient halo & glowing dot
 */
object BottomBarStyleManager {

    const val STYLE_OBSIDIAN_DOCK = "obsidian_dock"
    const val STYLE_LIQUID_GLASS = "liquid_glass"
    const val STYLE_CRIMSON_EDGE = "crimson_edge"
    const val STYLE_MINIMAL_ISLAND = "minimal_island"
    const val STYLE_ROYAL_HALO = "royal_halo"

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
            nameAr = "الزجاج السائل (Liquid Glass)",
            nameFr = "Verre Liquide (Liquid Glass)",
            nameEn = "Liquid Glass Blur",
            descAr = "زجاج شفاف ضبابي بلمعة انكسار ضوئي وإطار كريستالي ناعم",
            descFr = "Effet verre liquide translucide avec reflets lumineux et bordure cristal",
            descEn = "Translucent frosted glass with specular highlights & crystal rim"
        ),
        StyleSpec(
            id = STYLE_CRIMSON_EDGE,
            nameAr = "شريط السينما الكامل (Edge Dock)",
            nameFr = "Barre Cinéma Pleine Largeur",
            nameEn = "Crimson Edge Dock",
            descAr = "شريط OLED ممتد على كامل عرض الشاشة مع مؤشر علوي أحمر مضيء",
            descFr = "Barre OLED bord à bord avec ligne supérieure rouge lumineuse",
            descEn = "Full-width OLED cinema dock with glowing top crimson indicator"
        ),
        StyleSpec(
            id = STYLE_MINIMAL_ISLAND,
            nameAr = "جزيرة الأيقونات المينيمال",
            nameFr = "Îlot Minimaliste",
            nameEn = "Minimal Icon Island",
            descAr = "جزيرة عائمة مدمجة بأيقونات صافية مع إظهار الاسم للتبويب النشط فقط",
            descFr = "Îlot compact centré affichant le titre uniquement sur l'onglet actif",
            descEn = "Compact centered island with clean icons and active-only label"
        ),
        StyleSpec(
            id = STYLE_ROYAL_HALO,
            nameAr = "الهالة الملكية (Royal Halo)",
            nameFr = "Halo Royal Néon",
            nameEn = "Royal Neon Halo",
            descAr = "شريط مخملي داكن بهالة إضاءة قرمزية ناعمة خلف الأيقونة النشطة",
            descFr = "Dock velours sombre avec halo radial cramoisi derrière l'icône active",
            descEn = "Dark velvet floating bar with radial crimson glow & micro-dot"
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
            STYLE_LIQUID_GLASS -> LiquidGlassBarDrawable(density)
            STYLE_CRIMSON_EDGE -> CrimsonEdgeBarDrawable(density)
            STYLE_MINIMAL_ISLAND -> MinimalIslandBarDrawable(density)
            STYLE_ROYAL_HALO -> RoyalHaloBarDrawable(density)
            else -> ObsidianDockBarDrawable(density)
        }
    }

    fun createActiveIndicatorDrawable(styleId: String, density: Float): Drawable {
        return when (styleId) {
            STYLE_LIQUID_GLASS -> LiquidGlassActiveBubbleDrawable(density)
            STYLE_CRIMSON_EDGE -> CrimsonEdgeTopIndicatorDrawable(density)
            STYLE_MINIMAL_ISLAND -> MinimalIslandActiveChipDrawable(density)
            STYLE_ROYAL_HALO -> RoyalHaloRadialActiveDrawable(density)
            else -> ObsidianActivePillDrawable(density)
        }
    }

    fun activeIconTintHex(styleId: String): String = when (styleId) {
        STYLE_LIQUID_GLASS -> "#FFFFFF"
        STYLE_MINIMAL_ISLAND -> "#FFFFFF"
        STYLE_ROYAL_HALO -> "#FF4D57"
        else -> "#FF1E27"
    }

    fun inactiveIconTintHex(styleId: String): String = when (styleId) {
        STYLE_LIQUID_GLASS -> "#D8E4F5"
        STYLE_CRIMSON_EDGE -> "#94A3B8"
        STYLE_MINIMAL_ISLAND -> "#9AA5B8"
        STYLE_ROYAL_HALO -> "#A8B2C5"
        else -> "#D0D7E2"
    }

    /**
     * Applies layout margins, width, height, background, indicator drawable, and label visibility
     * directly to MainActivity's floatingBottomBar.
     */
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
            STYLE_CRIMSON_EDGE -> {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM
                lp.leftMargin = 0
                lp.rightMargin = 0
                lp.bottomMargin = 0
                floatingBottomBar.setPadding(dp(4), 0, dp(4), dp(2))
            }
            STYLE_MINIMAL_ISLAND -> {
                lp.width = if (isLarge) dp(420) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(54)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(28)
                lp.rightMargin = if (isLarge) 0 else dp(28)
                lp.bottomMargin = dp(14)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            STYLE_LIQUID_GLASS -> {
                lp.width = if (isLarge) dp(540) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(14)
                lp.rightMargin = if (isLarge) 0 else dp(14)
                lp.bottomMargin = dp(12)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            STYLE_ROYAL_HALO -> {
                lp.width = if (isLarge) dp(540) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(60)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(14)
                lp.rightMargin = if (isLarge) 0 else dp(14)
                lp.bottomMargin = dp(12)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
            else -> {
                lp.width = if (isLarge) dp(560) else ViewGroup.LayoutParams.MATCH_PARENT
                lp.height = dp(58)
                lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                lp.leftMargin = if (isLarge) 0 else dp(16)
                lp.rightMargin = if (isLarge) 0 else dp(16)
                lp.bottomMargin = dp(12)
                floatingBottomBar.setPadding(dp(6), 0, dp(6), 0)
            }
        }
        floatingBottomBar.layoutParams = lp

        // Adjust active indicator size per architecture
        val indLp = (activeIndicatorView.layoutParams as? FrameLayout.LayoutParams)
        if (indLp != null) {
            when (styleId) {
                STYLE_CRIMSON_EDGE -> {
                    indLp.width = dp(52)
                    indLp.height = dp(56)
                    indLp.gravity = Gravity.TOP or Gravity.LEFT
                }
                STYLE_MINIMAL_ISLAND -> {
                    indLp.width = dp(60)
                    indLp.height = dp(40)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                STYLE_ROYAL_HALO -> {
                    indLp.width = dp(62)
                    indLp.height = dp(50)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
                else -> {
                    indLp.width = dp(58)
                    indLp.height = dp(42)
                    indLp.gravity = Gravity.CENTER_VERTICAL or Gravity.LEFT
                }
            }
            activeIndicatorView.layoutParams = indLp
        }

        // Minimal Island shows label ONLY for active tab; others show crisp labels on all tabs
        tabLabels.forEachIndexed { idx, tv ->
            tv.visibility = if (styleId == STYLE_MINIMAL_ISLAND) {
                if (idx == activeIndex) View.VISIBLE else View.GONE
            } else {
                View.VISIBLE
            }
        }
    }

    /**
     * Live Interactive Preview Picker Sheet for Settings (Item 23).
     * Renders a REAL miniature Bottom Bar with real icons for each of the 5 designs so the user
     * can visually inspect and switch instantaneously!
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
            setBackgroundResource(R.drawable.wt_bg_sheet)
            setPadding(dp(18), dp(12), dp(18), dp(22))
        }

        root.addView(View(context).apply {
            setBackgroundResource(R.drawable.wt_bg_chat_system)
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(14)
            }
        })

        root.addView(TextView(context).apply {
            text = tr("تصميم شريط التنقل السفلي", "Style de la barre inférieure", "Bottom Navigation Bar Style")
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = fontBold
        })
        root.addView(TextView(context).apply {
            text = tr(
                "اختر الشكل المفضل لديك من بين 5 تصاميم احترافية مع معاينة حية فورية",
                "Choisissez parmi 5 styles distincts avec aperçu réel en direct",
                "Pick from 5 distinct designs with real live preview — applies immediately"
            )
            setTextColor("#94A3B8".toColorInt())
            textSize = 12f
            typeface = fontReg
            setPadding(0, dp(3), 0, dp(14))
        })

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                minOf((context.resources.displayMetrics.heightPixels * 0.62f).toInt(), dp(520))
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
            // Subtle wallpaper backdrop behind the preview bar so Liquid Glass translucency shines!
            val stage = FrameLayout(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf("#22121A".toColorInt(), "#131724".toColorInt(), "#090B10".toColorInt())
                ).apply {
                    cornerRadius = 14f * d
                }
                setPadding(
                    if (styleId == STYLE_CRIMSON_EDGE) 0 else if (styleId == STYLE_MINIMAL_ISLAND) dp(20) else dp(8),
                    dp(12),
                    if (styleId == STYLE_CRIMSON_EDGE) 0 else if (styleId == STYLE_MINIMAL_ISLAND) dp(20) else dp(8),
                    if (styleId == STYLE_CRIMSON_EDGE) 0 else dp(10)
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                clipToOutline = true
            }

            // Ambient soft crimson light behind bar to demonstrate real glass refraction
            stage.addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    gradientType = GradientDrawable.RADIAL_GRADIENT
                    gradientRadius = dp(60).toFloat()
                    colors = intArrayOf("#55E50914".toColorInt(), Color.TRANSPARENT)
                }
                layoutParams = FrameLayout.LayoutParams(dp(110), dp(46), Gravity.CENTER)
            })

            val barFrame = FrameLayout(context).apply {
                background = createBarBackgroundDrawable(styleId, d)
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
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
                    cell.addView(View(context).apply {
                        background = createActiveIndicatorDrawable(styleId, d)
                        layoutParams = FrameLayout.LayoutParams(
                            dp(if (styleId == STYLE_CRIMSON_EDGE) 44 else 52),
                            dp(if (styleId == STYLE_CRIMSON_EDGE) 46 else 36),
                            if (styleId == STYLE_CRIMSON_EDGE) Gravity.TOP or Gravity.CENTER_HORIZONTAL else Gravity.CENTER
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
                if (styleId != STYLE_MINIMAL_ISLAND || isSel) {
                    content.addView(TextView(context).apply {
                        text = label
                        setTextColor(if (isSel) actTint else inactTint)
                        textSize = 8f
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
            ALL_STYLES.forEach { spec ->
                val isSel = spec.id == selectedId
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 18f * d
                        setColor(if (isSel) "#1CE50914".toColorInt() else "#12151E".toColorInt())
                        setStroke(dp(1), if (isSel) "#B3E50914".toColorInt() else "#22FFFFFF".toColorInt())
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
                    text = tr(spec.nameAr, spec.nameFr, spec.nameEn)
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
                        setStroke(dp(1), if (isSel) "#FF6B74".toColorInt() else "#2EFFFFFF".toColorInt())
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

    // ────────────────────────── 5 DISTINCT BAR DRAWABLES ──────────────────────────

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

    /** Design 2: Liquid Glass Blur — translucent frosted glass with luminous specular top sheen & crystal rim */
    private class LiquidGlassBarDrawable(private val d: Float) : Drawable() {
        private val glass = Paint(Paint.ANTI_ALIAS_FLAG)
        private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.25f * d }
        private val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f * d; color = "#24FFFFFF".toColorInt() }
        private val r = RectF()
        private val sr = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            val rad = h / 2f
            r.set(d * 0.7f, d * 0.7f, w - d * 0.7f, h - d * 0.7f)
            glass.shader = LinearGradient(
                0f, 0f, w * 0.35f, h,
                intArrayOf("#8C2A3042".toColorInt(), "#78171B26".toColorInt(), "#8A10131C".toColorInt()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(r, rad, rad, glass)
            sr.set(d * 4f, d * 1.5f, w - d * 4f, h * 0.44f)
            sheen.shader = LinearGradient(0f, 0f, 0f, h * 0.44f, intArrayOf("#3BFFFFFF".toColorInt(), "#05FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(sr, rad, rad, sheen)
            rim.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#7AFFFFFF".toColorInt(), "#26FFFFFF".toColorInt(), "#5CFFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, rad, rad, rim)
            r.inset(1.5f * d, 1.5f * d)
            canvas.drawRoundRect(r, rad, rad, innerRim)
        }
        override fun setAlpha(a: Int) { glass.alpha = a; rim.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { glass.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class LiquidGlassActiveBubbleDrawable(private val d: Float) : Drawable() {
        private val bubble = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            bubble.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#4AFFFFFF".toColorInt(), "#24E50914".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bubble)
            rim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#8AFFFFFF".toColorInt(), "#38FFFFFF".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, rim)
        }
        override fun setAlpha(a: Int) { bubble.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bubble.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** Design 3: Crimson Edge Dock — full-width OLED bar with top hairline divider & glowing crimson top bar */
    private class CrimsonEdgeBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#22FFFFFF".toColorInt() }
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            bg.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf("#F7090A0F".toColorInt(), "#FF040507".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, bg)
            canvas.drawRect(0f, 0f, w, 1f * d, topLine)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class CrimsonEdgeTopIndicatorDrawable(private val d: Float) : Drawable() {
        private val topBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#FF1E27".toColorInt() }
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        private val br = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            glow.shader = LinearGradient(0f, 0f, 0f, h * 0.7f, intArrayOf("#44E50914".toColorInt(), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h * 0.7f, glow)
            val bw = w * 0.72f
            br.set((w - bw) / 2f, 0f, (w + bw) / 2f, 3f * d)
            canvas.drawRoundRect(br, 2f * d, 2f * d, topBar)
        }
        override fun setAlpha(a: Int) { topBar.alpha = a; glow.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { topBar.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** Design 4: Minimal Icon Island — sleek centered compact island with solid crimson active chip */
    private class MinimalIslandBarDrawable(private val d: Float) : Drawable() {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#F20D0F14".toColorInt() }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = "#24FFFFFF".toColorInt() }
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(d * 0.5f, d * 0.5f, w - d * 0.5f, h - d * 0.5f)
            canvas.drawRoundRect(r, h / 2f, h / 2f, bg)
            canvas.drawRoundRect(r, h / 2f, h / 2f, stroke)
        }
        override fun setAlpha(a: Int) { bg.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { bg.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class MinimalIslandActiveChipDrawable(private val d: Float) : Drawable() {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)
            r.set(0f, 0f, w, h)
            fill.shader = LinearGradient(0f, 0f, w, h, intArrayOf("#E50914".toColorInt(), "#B91C1C".toColorInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, h / 2f, h / 2f, fill)
        }
        override fun setAlpha(a: Int) { fill.alpha = a }
        override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** Design 5: Royal Neon Halo — dark velvet rounded rectangle with soft crimson radial aura + glowing dot */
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
}
