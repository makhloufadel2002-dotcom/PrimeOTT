package com.primeott.app.presentation.sections

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.domain.model.VodItem
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import kotlinx.coroutines.launch

/**
 * HomeShowcaseSections — أقسام العرض الفاخرة الجديدة في الرئيسية (Reyzo TV v3.7.0):
 * 1. Top 10 على Reyzo هذا الأسبوع بأرقام ضخمة متداخلة بأسلوب Netflix
 * 2. قادم قريباً مع زر «ذكّرني عند التوفر» التفاعلي المرتبط بالإشعارات المحلية
 */
object HomeShowcaseSections {

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
    private fun dpF(ctx: Context, v: Float): Float = v * ctx.resources.displayMetrics.density

    private fun tr(ctx: Context, ar: String, fr: String, en: String): String = when (SessionManager.getLanguage(ctx)) {
        "ar" -> ar
        "fr" -> fr
        else -> en
    }

    /**
     * شريط قصص Reyzo Reels العمودية (9:16) داخل الرئيسية — يفتح التريلر مباشرة عند الضغط على أي بطاقة
     */
    fun buildReelsStripView(
        context: Context,
        items: List<VodItem>,
        onReelClick: (VodItem) -> Unit
    ): View {
        val reels = items.filter { it.posterUrl.isNotBlank() }.distinctBy { it.id }.take(10)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull()
            ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 18) }
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 16), 0, dp(context, 16), dp(context, 10))
        }
        header.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_reels_clapper)
            setColorFilter(Color.parseColor("#FF3B47"))
            layoutParams = LinearLayout.LayoutParams(dp(context, 18), dp(context, 18)).apply {
                marginEnd = dp(context, 8)
            }
        })
        header.addView(TextView(context).apply {
            text = tr(context, "تريلرات سريعة • Reels", "Bandes-annonces • Reels", "Quick Trailers • Reels")
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(context).apply {
            text = tr(context, "تصفح الكل", "Voir tout", "Explore")
            setTextColor(Color.parseColor("#FF6B74"))
            textSize = 12f
            typeface = fontBold
            setOnClickListener { reels.firstOrNull()?.let(onReelClick) }
        })
        root.addView(header)

        val rv = RecyclerView(context).apply {
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(context, 14), 0, dp(context, 14), dp(context, 4))
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val ctx = parent.context
                    val card = FrameLayout(ctx).apply {
                        background = GradientDrawable().apply {
                            cornerRadius = dpF(ctx, 16f)
                            setColor(Color.parseColor("#16141C"))
                            setStroke(dp(ctx, 1), Color.parseColor("#44FF3B47"))
                        }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: Outline) {
                                outline.setRoundRect(0, 0, view.width, view.height, dpF(ctx, 16f))
                            }
                        }
                        clipToOutline = true
                        layoutParams = RecyclerView.LayoutParams(dp(ctx, 102), dp(ctx, 164)).apply {
                            marginEnd = dp(ctx, 10)
                        }
                    }
                    val iv = ImageView(ctx).apply {
                        id = android.R.id.icon
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    card.addView(iv)
                    card.addView(View(ctx).apply {
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(Color.parseColor("#22000000"), Color.TRANSPARENT, Color.parseColor("#E607060A"))
                        )
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    })
                    val playBadge = FrameLayout(ctx).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#AA0B0A10"))
                            setStroke(dp(ctx, 1), Color.parseColor("#66FFFFFF"))
                        }
                        layoutParams = FrameLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34), Gravity.CENTER)
                    }
                    playBadge.addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_wt_play)
                        setColorFilter(Color.WHITE)
                        layoutParams = FrameLayout.LayoutParams(dp(ctx, 14), dp(ctx, 14), Gravity.CENTER)
                    })
                    card.addView(playBadge)

                    val tvName = TextView(ctx).apply {
                        id = android.R.id.text1
                        setTextColor(Color.WHITE)
                        textSize = 11f
                        typeface = fontBold
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 8))
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM
                        )
                    }
                    card.addView(tvName)
                    AnimUtils.attachPressBounce(card)
                    DeviceDisplayUtils.attachTvFocusEffect(card, 1.05f, 16f, true)
                    return object : RecyclerView.ViewHolder(card) {}
                }

                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    val vod = reels[position]
                    val iv = holder.itemView.findViewById<ImageView>(android.R.id.icon)
                    val tv = holder.itemView.findViewById<TextView>(android.R.id.text1)
                    tv.text = vod.title
                    Glide.with(iv).load(vod.posterUrl).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(iv)
                    holder.itemView.setOnClickListener { onReelClick(vod) }
                }

                override fun getItemCount(): Int = reels.size
            }
        }
        root.addView(rv)
        return root
    }

    /**
     * بناء صف Top 10 بأرقام ضخمة سينمائية متداخلة على البوسترات بأسلوب Netflix
     */
    fun buildTop10SectionView(
        context: Context,
        items: List<VodItem>,
        onSeeAllClick: (() -> Unit)? = null,
        onVodClick: (VodItem) -> Unit
    ): View {
        val top10 = items.filter { it.posterUrl.isNotBlank() }.distinctBy { it.id }.take(10)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull()
            ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 18) }
        }

        // Section Header with TOP 10 badge + See All pill
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 16), 0, dp(context, 16), dp(context, 10))
        }
        val badge = TextView(context).apply {
            text = "TOP 10"
            setTextColor(Color.WHITE)
            textSize = 10f
            letterSpacing = 0.08f
            typeface = fontBold
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FF2E3B"), Color.parseColor("#B80710"))
            ).apply { cornerRadius = dpF(context, 6f) }
            setPadding(dp(context, 7), dp(context, 3), dp(context, 7), dp(context, 3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(context, 8) }
        }
        val tvTitle = TextView(context).apply {
            text = tr(context, "الأكثر مشاهدة في Reyzo اليوم", "Top 10 sur Reyzo aujourd'hui", "Top 10 Today")
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(badge)
        header.addView(tvTitle)
        if (onSeeAllClick != null) {
            val btnSeeAll = TextView(context).apply {
                text = tr(context, "عرض الكل ›", "Voir tout ›", "View All ›")
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12.5f
                typeface = fontBold
                setPadding(dp(context, 8), dp(context, 4), dp(context, 2), dp(context, 4))
                setOnClickListener { onSeeAllClick() }
            }
            header.addView(btnSeeAll)
        }
        root.addView(header)

        val rv = RecyclerView(context).apply {
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(context, 14), 0, dp(context, 14), dp(context, 4))
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            adapter = Top10Adapter(top10, fontBold, onVodClick)
        }
        root.addView(rv)
        return root
    }

    /**
     * قسم "We think you'll love this!" (Screenshots 2 & 6):
     * بطاقات عمودية سينمائية فخمة تعرض الخلفية + FEATURED SERIES/MOVIE + شعار العمل الرسمي من TMDB + شريط WATCH SERIES / WATCH MOVIE
     */
    fun buildWeThinkYoullLoveSectionView(
        context: Context,
        items: List<VodItem>,
        scope: androidx.lifecycle.LifecycleCoroutineScope,
        onVodClick: (VodItem) -> Unit
    ): View {
        val spotlight = items.filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }
            .distinctBy { it.id }
            .take(8)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull()
            ?: Typeface.DEFAULT

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 22) }
        }

        root.addView(TextView(context).apply {
            text = tr(context, "نعتقد أنك ستحب هذا!", "Vous allez adorer !", "We think you'll love this!")
            setTextColor(Color.WHITE)
            textSize = 19f
            typeface = fontBold
            setPadding(dp(context, 16), 0, dp(context, 16), dp(context, 12))
        })

        val rv = RecyclerView(context).apply {
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(context, 16), 0, dp(context, 16), dp(context, 4))
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val ctx = parent.context
                    val cardW = dp(ctx, 266)
                    val cardH = dp(ctx, 372)
                    val card = FrameLayout(ctx).apply {
                        background = GradientDrawable().apply {
                            cornerRadius = dpF(ctx, 20f)
                            setColor(Color.parseColor("#131116"))
                            setStroke(dp(ctx, 1), Color.parseColor("#24FFFFFF"))
                        }
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: Outline) {
                                outline.setRoundRect(0, 0, view.width, view.height, dpF(ctx, 20f))
                            }
                        }
                        clipToOutline = true
                        layoutParams = RecyclerView.LayoutParams(cardW, cardH).apply {
                            marginEnd = dp(ctx, 14)
                        }
                    }

                    val ivBg = ImageView(ctx).apply {
                        id = android.R.id.icon
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    }
                    card.addView(ivBg)

                    // Rich cinematic bottom vignette scrim
                    card.addView(View(ctx).apply {
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TOP_BOTTOM,
                            intArrayOf(
                                Color.parseColor("#10000000"),
                                Color.parseColor("#22000000"),
                                Color.parseColor("#C81C1612"),
                                Color.parseColor("#F5171210")
                            )
                        )
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    })

                    // Bottom Editorial Stack + Full-Width Action Bar
                    val bottomCol = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM
                        )
                    }

                    val tvKicker = TextView(ctx).apply {
                        id = android.R.id.summary
                        setTextColor(Color.parseColor("#CBD5E1"))
                        textSize = 10.5f
                        letterSpacing = 0.14f
                        typeface = fontBold
                        gravity = Gravity.CENTER
                        setPadding(dp(ctx, 14), 0, dp(ctx, 14), dp(ctx, 8))
                    }
                    bottomCol.addView(tvKicker)

                    val logoSlot = FrameLayout(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 64)).apply {
                            marginStart = dp(ctx, 18)
                            marginEnd = dp(ctx, 18)
                        }
                    }
                    val ivLogo = ImageView(ctx).apply {
                        id = android.R.id.icon1
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        visibility = View.GONE
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER)
                    }
                    val tvTitleFallback = TextView(ctx).apply {
                        id = android.R.id.text1
                        setTextColor(Color.WHITE)
                        textSize = 21f
                        typeface = fontBold
                        gravity = Gravity.CENTER
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
                    }
                    logoSlot.addView(ivLogo)
                    logoSlot.addView(tvTitleFallback)
                    bottomCol.addView(logoSlot)

                    val tvTypeTag = TextView(ctx).apply {
                        id = android.R.id.text2
                        setTextColor(Color.parseColor("#94A3B8"))
                        textSize = 11.5f
                        letterSpacing = 0.08f
                        typeface = fontReg
                        gravity = Gravity.CENTER
                        setPadding(0, dp(ctx, 4), 0, dp(ctx, 14))
                    }
                    bottomCol.addView(tvTypeTag)

                    // Subtle top divider above full-width WATCH CTA bar
                    bottomCol.addView(View(ctx).apply {
                        setBackgroundColor(Color.parseColor("#24FFFFFF"))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1))
                    })

                    val ctaBar = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setBackgroundColor(Color.parseColor("#CC141112"))
                        setPadding(dp(ctx, 16), dp(ctx, 13), dp(ctx, 16), dp(ctx, 13))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    }
                    val playCircle = FrameLayout(ctx).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.TRANSPARENT)
                            setStroke(dp(ctx, 1), Color.parseColor("#CCFFFFFF"))
                        }
                        layoutParams = LinearLayout.LayoutParams(dp(ctx, 28), dp(ctx, 28)).apply { marginEnd = dp(ctx, 11) }
                    }
                    playCircle.addView(ImageView(ctx).apply {
                        setImageResource(R.drawable.ic_wt_play)
                        setColorFilter(Color.WHITE)
                        layoutParams = FrameLayout.LayoutParams(dp(ctx, 12), dp(ctx, 12), Gravity.CENTER)
                    })
                    val tvCtaLabel = TextView(ctx).apply {
                        id = android.R.id.button1
                        setTextColor(Color.WHITE)
                        textSize = 12.5f
                        letterSpacing = 0.08f
                        typeface = fontBold
                    }
                    ctaBar.addView(playCircle)
                    ctaBar.addView(tvCtaLabel)
                    bottomCol.addView(ctaBar)

                    card.addView(bottomCol)
                    AnimUtils.attachPressBounce(card)
                    DeviceDisplayUtils.attachTvFocusEffect(card, 1.03f, 20f, true)
                    return object : RecyclerView.ViewHolder(card) {}
                }

                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    val vod = spotlight[position]
                    val ctx = holder.itemView.context
                    val ivBg = holder.itemView.findViewById<ImageView>(android.R.id.icon)
                    val ivLogo = holder.itemView.findViewById<ImageView>(android.R.id.icon1)
                    val tvTitle = holder.itemView.findViewById<TextView>(android.R.id.text1)
                    val tvKicker = holder.itemView.findViewById<TextView>(android.R.id.summary)
                    val tvType = holder.itemView.findViewById<TextView>(android.R.id.text2)
                    val tvCta = holder.itemView.findViewById<TextView>(android.R.id.button1)

                    tvKicker.text = if (vod.isSeries) {
                        tr(ctx, "مسلسل مميز", "SÉRIE VEDETTE", "FEATURED SERIES")
                    } else {
                        tr(ctx, "فيلم مميز", "FILM VEDETTE", "FEATURED MOVIE")
                    }
                    tvType.text = if (vod.isSeries) {
                        "TV  •  ★ ${vod.rating}"
                    } else {
                        "MOVIE  •  ★ ${vod.rating}"
                    }
                    tvCta.text = if (vod.isSeries) {
                        tr(ctx, "شاهد المسلسل", "REGARDER LA SÉRIE", "WATCH SERIES")
                    } else {
                        tr(ctx, "شاهد الفيلم", "REGARDER LE FILM", "WATCH MOVIE")
                    }

                    val imgUrl = vod.posterUrl.ifBlank { vod.backdropUrl }
                    Glide.with(ivBg).load(imgUrl).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(ivBg)

                    tvTitle.text = vod.title
                    tvTitle.visibility = View.VISIBLE
                    ivLogo.visibility = View.GONE
                    ivLogo.tag = vod.id

                    val cachedArt = com.primeott.app.data.repository.OttRepository.getCachedHeroArtwork(vod.id)
                    if (cachedArt != null && cachedArt.logoUrl.isNotBlank()) {
                        tvTitle.visibility = View.GONE
                        ivLogo.visibility = View.VISIBLE
                        Glide.with(ivLogo).load(cachedArt.logoUrl).diskCacheStrategy(DiskCacheStrategy.ALL).into(ivLogo)
                    } else {
                        scope.launch {
                            val art = com.primeott.app.data.repository.OttRepository.fetchHeroArtwork(vod)
                            if (ivLogo.tag == vod.id && art.logoUrl.isNotBlank()) {
                                tvTitle.visibility = View.GONE
                                ivLogo.visibility = View.VISIBLE
                                Glide.with(ivLogo).load(art.logoUrl).diskCacheStrategy(DiskCacheStrategy.ALL).into(ivLogo)
                            }
                        }
                    }

                    holder.itemView.setOnClickListener { onVodClick(vod) }
                }

                override fun getItemCount(): Int = spotlight.size
            }
        }
        root.addView(rv)
        return root
    }

    /**
     * Sculpted Cinema Poster Numeral (1..10) drawn on hardware-accelerated Canvas:
     * - Rank #1: Royal Champagne Gold metallic bevel + obsidian core + ambient halo
     * - Ranks #2-#3: Signature Reyzo Crimson metallic rim + deep obsidian core
     * - Ranks #4-#10: Architectural Brushed Platinum-Silver rim + dark smoked obsidian core
     */
    private class Top10SculptedRankView(
        context: Context,
        private val numeralTypeface: Typeface
    ) : View(context) {

        private val d = context.resources.displayMetrics.density
        private var rankNumber: Int = 1

        private val glowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        private val shadowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numeralTypeface
            textAlign = android.graphics.Paint.Align.LEFT
            style = android.graphics.Paint.Style.FILL
            color = Color.parseColor("#B8000000")
            isSubpixelText = true
        }
        private val fillPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numeralTypeface
            textAlign = android.graphics.Paint.Align.LEFT
            style = android.graphics.Paint.Style.FILL
            isSubpixelText = true
        }
        private val outerStrokePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numeralTypeface
            textAlign = android.graphics.Paint.Align.LEFT
            style = android.graphics.Paint.Style.STROKE
            strokeJoin = android.graphics.Paint.Join.ROUND
            strokeCap = android.graphics.Paint.Cap.ROUND
            isSubpixelText = true
        }
        private val innerEdgePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numeralTypeface
            textAlign = android.graphics.Paint.Align.LEFT
            style = android.graphics.Paint.Style.STROKE
            strokeJoin = android.graphics.Paint.Join.ROUND
            strokeCap = android.graphics.Paint.Cap.ROUND
            isSubpixelText = true
        }
        private val textBounds = android.graphics.Rect()

        fun setRank(rank: Int) {
            if (rankNumber != rank) {
                rankNumber = rank
                invalidate()
            }
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return

            val label = rankNumber.toString()
            val isDouble = rankNumber >= 10
            val fontSizePx = if (isDouble) 86f * d else 112f * d
            val letterScaleX = if (isDouble) 0.78f else 0.90f

            listOf(shadowPaint, fillPaint, outerStrokePaint, innerEdgePaint).forEach { p ->
                p.textSize = fontSizePx
                p.textScaleX = letterScaleX
            }

            fillPaint.getTextBounds(label, 0, label.length, textBounds)
            val textW = textBounds.width().toFloat()
            val textH = textBounds.height().toFloat()

            val drawX = (4f * d) - textBounds.left
            val baselineY = h - (8f * d) - textBounds.bottom
            val topY = baselineY - textH

            // 1. Subtle Ambient Podium Halo behind the numeral
            val haloColor = when {
                rankNumber == 1 -> Color.parseColor("#42F59E0B")
                rankNumber <= 3 -> Color.parseColor("#3EE50914")
                else -> Color.parseColor("#24E50914")
            }
            glowPaint.shader = android.graphics.RadialGradient(
                drawX + textW * 0.45f,
                topY + textH * 0.55f,
                (textH * 0.75f).coerceAtLeast(36f * d),
                intArrayOf(haloColor, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawCircle(
                drawX + textW * 0.45f,
                topY + textH * 0.55f,
                (textH * 0.75f).coerceAtLeast(36f * d),
                glowPaint
            )

            // 2. Sculpted Metallic Rim Stroke (Outer Gradient)
            val rimColors = when {
                rankNumber == 1 -> intArrayOf(
                    Color.parseColor("#FFFBEB"),
                    Color.parseColor("#FBBF24"),
                    Color.parseColor("#D97706"),
                    Color.parseColor("#78350F")
                )
                rankNumber <= 3 -> intArrayOf(
                    Color.parseColor("#FFE4E6"),
                    Color.parseColor("#FF3B47"),
                    Color.parseColor("#D60A15"),
                    Color.parseColor("#6B0810")
                )
                else -> intArrayOf(
                    Color.parseColor("#F8FAFC"),
                    Color.parseColor("#CBD5E1"),
                    Color.parseColor("#8E9AAF"),
                    Color.parseColor("#3B4254")
                )
            }
            outerStrokePaint.strokeWidth = (if (isDouble) 3.4f else 4.2f) * d
            outerStrokePaint.shader = android.graphics.LinearGradient(
                0f, topY, 0f, baselineY,
                rimColors,
                floatArrayOf(0f, 0.34f, 0.72f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )

            // 3. Solid Obsidian Brushed-Metal Core Gradient
            val coreColors = when {
                rankNumber == 1 -> intArrayOf(
                    Color.parseColor("#352B1E"),
                    Color.parseColor("#18130D"),
                    Color.parseColor("#0A0807")
                )
                rankNumber <= 3 -> intArrayOf(
                    Color.parseColor("#2B1A22"),
                    Color.parseColor("#140D13"),
                    Color.parseColor("#08070B")
                )
                else -> intArrayOf(
                    Color.parseColor("#242632"),
                    Color.parseColor("#13141C"),
                    Color.parseColor("#08090E")
                )
            }
            fillPaint.shader = android.graphics.LinearGradient(
                0f, topY, 0f, baselineY,
                coreColors,
                floatArrayOf(0f, 0.55f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )

            // 4. Inner Razor Specular Highlight Bevel
            innerEdgePaint.strokeWidth = 1.15f * d
            innerEdgePaint.shader = android.graphics.LinearGradient(
                0f, topY, 0f, topY + textH * 0.58f,
                intArrayOf(
                    Color.parseColor("#D9FFFFFF"),
                    Color.parseColor("#33FFFFFF"),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.5f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )

            // Draw layered sculpted passes
            canvas.drawText(label, drawX + 2.5f * d, baselineY + 3.5f * d, shadowPaint)
            canvas.drawText(label, drawX, baselineY, outerStrokePaint)
            canvas.drawText(label, drawX, baselineY, fillPaint)
            canvas.drawText(label, drawX, baselineY, innerEdgePaint)
        }
    }

    private class Top10Adapter(
        private val list: List<VodItem>,
        private val fontBold: Typeface,
        private val onVodClick: (VodItem) -> Unit
    ) : RecyclerView.Adapter<Top10Adapter.VH>() {

        private var numeralFontCache: Typeface? = null

        class VH(
            val container: FrameLayout,
            val rankView: Top10SculptedRankView,
            val posterFrame: FrameLayout,
            val ivPoster: ImageView,
            val tvRating: TextView
        ) : RecyclerView.ViewHolder(container)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val numeralFont = numeralFontCache ?: (
                runCatching { ResourcesCompat.getFont(ctx, R.font.reyzo_display_numeral) }.getOrNull()
                    ?: Typeface.create("sans-serif-black", Typeface.BOLD)
            ).also { numeralFontCache = it }

            // Always LTR internally so sculpted cinema numeral sits cleanly on the left behind the poster!
            val container = FrameLayout(ctx).apply {
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                clipChildren = false
                clipToPadding = false
                layoutParams = RecyclerView.LayoutParams(dp(ctx, 154), dp(ctx, 178)).apply {
                    marginEnd = dp(ctx, 12)
                }
            }

            // Sculpted Cinema Poster Numeral View
            val rankView = Top10SculptedRankView(ctx, numeralFont).apply {
                layoutParams = FrameLayout.LayoutParams(
                    dp(ctx, 74),
                    dp(ctx, 148),
                    Gravity.BOTTOM or Gravity.START
                )
            }

            // Crisp rounded poster card slightly overlapping the right edge of the sculpted numeral
            val posterFrame = FrameLayout(ctx).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(ctx, 14f)
                    setColor(Color.parseColor("#18161E"))
                    setStroke(dp(ctx, 1), Color.parseColor("#38FFFFFF"))
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(ctx, 14f))
                    }
                }
                clipToOutline = true
                elevation = dpF(ctx, 8f)
                layoutParams = FrameLayout.LayoutParams(dp(ctx, 114), dp(ctx, 168), Gravity.END or Gravity.CENTER_VERTICAL)
            }

            val ivPoster = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            posterFrame.addView(ivPoster)

            val tvRating = TextView(ctx).apply {
                textSize = 9.5f
                setTextColor(Color.parseColor("#FDE047"))
                typeface = fontBold
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#CC0A0A0F"))
                    setStroke(dp(ctx, 1), Color.parseColor("#2AFFFFFF"))
                }
                setPadding(dp(ctx, 6), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    topMargin = dp(ctx, 6)
                    marginEnd = dp(ctx, 6)
                }
            }
            posterFrame.addView(tvRating)

            container.addView(rankView)
            container.addView(posterFrame)
            AnimUtils.attachPressBounce(container)
            DeviceDisplayUtils.attachTvFocusEffect(container, 1.05f, 14f, true)
            return VH(container, rankView, posterFrame, ivPoster, tvRating)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val ctx = holder.container.context
            val vod = list[position]
            val rank = position + 1

            // Give rank #10 slightly wider canvas so both digits "10" sit crisply beside the poster
            val desiredContainerW = if (rank >= 10) dp(ctx, 168) else dp(ctx, 154)
            val desiredRankW = if (rank >= 10) dp(ctx, 90) else dp(ctx, 74)
            if (holder.container.layoutParams.width != desiredContainerW) {
                holder.container.layoutParams = holder.container.layoutParams.apply { width = desiredContainerW }
            }
            if (holder.rankView.layoutParams.width != desiredRankW) {
                holder.rankView.layoutParams = holder.rankView.layoutParams.apply { width = desiredRankW }
            }

            holder.rankView.setRank(rank)
            holder.tvRating.text = "★ ${vod.rating.ifBlank { "8.0" }}"

            Glide.with(holder.ivPoster)
                .load(vod.posterUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(holder.ivPoster)

            holder.container.setOnClickListener { onVodClick(vod) }
        }

        override fun getItemCount(): Int = list.size
    }

    /**
     * بناء صف «قادم قريباً + ذكّرني» مع تواريخ الإصدار الحقيقية وتفعيل التنبيه المحلي بضغطة واحدة
     */
    fun buildComingSoonSectionView(
        context: Context,
        items: List<VodItem>,
        onVodClick: (VodItem) -> Unit
    ): View {
        val upcoming = items.filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }.take(12)
        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull()
            ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull()
            ?: Typeface.DEFAULT

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 20) }
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 16), 0, dp(context, 16), dp(context, 10))
        }
        header.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_auth_bell)
            setColorFilter(Color.parseColor("#FBBF24"))
            layoutParams = LinearLayout.LayoutParams(dp(context, 17), dp(context, 17)).apply {
                marginEnd = dp(context, 8)
            }
        })
        header.addView(TextView(context).apply {
            text = tr(context, "قادم قريباً في السينما", "Bientôt disponible", "Coming Soon")
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        root.addView(header)

        val rv = RecyclerView(context).apply {
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(context, 14), 0, dp(context, 14), dp(context, 6))
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            adapter = ComingSoonAdapter(upcoming, fontBold, fontReg, onVodClick)
        }
        root.addView(rv)
        return root
    }

    private class ComingSoonAdapter(
        private val list: List<VodItem>,
        private val fontBold: Typeface,
        private val fontReg: Typeface,
        private val onVodClick: (VodItem) -> Unit
    ) : RecyclerView.Adapter<ComingSoonAdapter.VH>() {

        class VH(
            val card: LinearLayout,
            val ivBackdrop: ImageView,
            val tvDatePill: TextView,
            val tvTitle: TextView,
            val btnRemind: LinearLayout,
            val ivBell: ImageView,
            val tvRemindLabel: TextView
        ) : RecyclerView.ViewHolder(card)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dpF(ctx, 16f)
                    setColor(Color.parseColor("#18151E"))
                    setStroke(dp(ctx, 1), Color.parseColor("#24FFFFFF"))
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(ctx, 16f))
                    }
                }
                clipToOutline = true
                layoutParams = RecyclerView.LayoutParams(dp(ctx, 224), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = dp(ctx, 11)
                }
            }

            val imgFrame = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 122))
            }
            val iv = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            imgFrame.addView(iv)

            imgFrame.addView(View(ctx).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#CC14111A"))
                )
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 52), Gravity.BOTTOM)
            })

            val tvDate = TextView(ctx).apply {
                textSize = 10f
                setTextColor(Color.parseColor("#FDE047"))
                typeface = fontBold
                background = GradientDrawable().apply {
                    cornerRadius = 999f
                    setColor(Color.parseColor("#CC0A0A0F"))
                    setStroke(dp(ctx, 1), Color.parseColor("#44FBBF24"))
                }
                setPadding(dp(ctx, 8), dp(ctx, 3), dp(ctx, 8), dp(ctx, 3))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.START
                ).apply {
                    topMargin = dp(ctx, 8)
                    marginStart = dp(ctx, 8)
                }
            }
            imgFrame.addView(tvDate)
            card.addView(imgFrame)

            val footer = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(ctx, 10), dp(ctx, 9), dp(ctx, 10), dp(ctx, 10))
            }
            val tvTitle = TextView(ctx).apply {
                setTextColor(Color.WHITE)
                textSize = 12.5f
                typeface = fontBold
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(ctx, 8)
                }
            }

            val btnRemind = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(ctx, 9), dp(ctx, 5), dp(ctx, 9), dp(ctx, 5))
            }
            val ivBell = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_auth_bell)
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 12), dp(ctx, 12)).apply { marginEnd = dp(ctx, 4) }
            }
            val tvRemind = TextView(ctx).apply {
                textSize = 10.5f
                typeface = fontBold
            }
            btnRemind.addView(ivBell)
            btnRemind.addView(tvRemind)
            AnimUtils.attachPressBounce(btnRemind)

            footer.addView(tvTitle)
            footer.addView(btnRemind)
            card.addView(footer)

            AnimUtils.attachPressBounce(card)
            DeviceDisplayUtils.attachTvFocusEffect(card, 1.04f, 16f, true)
            return VH(card, iv, tvDate, tvTitle, btnRemind, ivBell, tvRemind)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val vod = list[position]
            val ctx = holder.card.context
            Glide.with(holder.ivBackdrop)
                .load(vod.backdropUrl.ifBlank { vod.posterUrl })
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .centerCrop()
                .into(holder.ivBackdrop)

            holder.tvDatePill.text = vod.year.ifBlank { tr(ctx, "قريباً", "Bientôt", "Soon") }
            holder.tvTitle.text = vod.title

            fun renderRemindState(reminded: Boolean) {
                if (reminded) {
                    holder.btnRemind.background = GradientDrawable().apply {
                        cornerRadius = 999f
                        setColor(Color.parseColor("#2E10B981"))
                        setStroke(dp(ctx, 1), Color.parseColor("#8834D399"))
                    }
                    holder.ivBell.setColorFilter(Color.parseColor("#34D399"))
                    holder.tvRemindLabel.setTextColor(Color.parseColor("#34D399"))
                    holder.tvRemindLabel.text = tr(ctx, "مُفعّل", "Rappel OK", "Reminded")
                } else {
                    holder.btnRemind.background = GradientDrawable().apply {
                        cornerRadius = 999f
                        setColor(Color.parseColor("#22FFFFFF"))
                        setStroke(dp(ctx, 1), Color.parseColor("#33FFFFFF"))
                    }
                    holder.ivBell.setColorFilter(Color.WHITE)
                    holder.tvRemindLabel.setTextColor(Color.WHITE)
                    holder.tvRemindLabel.text = tr(ctx, "ذكّرني", "Rappel", "Remind")
                }
            }

            renderRemindState(SessionManager.isReminded(ctx, vod.id))
            holder.btnRemind.setOnClickListener {
                val nowReminded = SessionManager.toggleRemindMe(ctx, vod)
                renderRemindState(nowReminded)
                val msg = if (nowReminded) {
                    tr(ctx, "تم تفعيل التذكير لـ «${vod.title}»", "Rappel activé pour « ${vod.title} »", "Reminder set for \"${vod.title}\"")
                } else {
                    tr(ctx, "تم إلغاء التذكير", "Rappel désactivé", "Reminder removed")
                }
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }
            holder.card.setOnClickListener { onVodClick(vod) }
        }

        override fun getItemCount(): Int = list.size
    }
}
