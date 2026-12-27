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

        // Section Header with Flame icon + TOP 10 badge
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
            text = tr(context, "الأكثر مشاهدة في Reyzo اليوم", "Top 10 sur Reyzo aujourd'hui", "Top 10 on Reyzo Today")
            setTextColor(Color.WHITE)
            textSize = 16.5f
            typeface = fontBold
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(badge)
        header.addView(tvTitle)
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

    private class Top10Adapter(
        private val list: List<VodItem>,
        private val fontBold: Typeface,
        private val onVodClick: (VodItem) -> Unit
    ) : RecyclerView.Adapter<Top10Adapter.VH>() {

        class VH(
            val container: FrameLayout,
            val tvRank: TextView,
            val ivPoster: ImageView,
            val tvRating: TextView
        ) : RecyclerView.ViewHolder(container)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            // Always LTR internally so giant number sits cleanly on the left behind/overlapping the poster!
            val container = FrameLayout(ctx).apply {
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                clipChildren = false
                clipToPadding = false
                layoutParams = RecyclerView.LayoutParams(dp(ctx, 144), dp(ctx, 174)).apply {
                    marginEnd = dp(ctx, 10)
                }
            }

            // Giant Netflix-style cinema rank numeral
            val tvRank = TextView(ctx).apply {
                textSize = 84f
                typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
                setTextColor(Color.parseColor("#E61C1C24"))
                setShadowLayer(dpF(ctx, 4f), 0f, 0f, Color.parseColor("#FFE50914"))
                includeFontPadding = false
                gravity = Gravity.BOTTOM or Gravity.START
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.START
                ).apply {
                    bottomMargin = -dp(ctx, 10)
                }
            }

            // Rounded poster card shifted slightly right to overlap numeral
            val posterFrame = FrameLayout(ctx).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(ctx, 13f)
                    setColor(Color.parseColor("#18161E"))
                    setStroke(dp(ctx, 1), Color.parseColor("#2AFFFFFF"))
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(ctx, 13f))
                    }
                }
                clipToOutline = true
                elevation = dpF(ctx, 6f)
                layoutParams = FrameLayout.LayoutParams(dp(ctx, 112), dp(ctx, 166), Gravity.END or Gravity.CENTER_VERTICAL)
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

            container.addView(tvRank)
            container.addView(posterFrame)
            AnimUtils.attachPressBounce(container)
            DeviceDisplayUtils.attachTvFocusEffect(container, 1.05f, 14f, true)
            return VH(container, tvRank, ivPoster, tvRating)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val vod = list[position]
            val rank = position + 1
            holder.tvRank.text = "$rank"
            holder.tvRank.textSize = if (rank >= 10) 68f else 84f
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
