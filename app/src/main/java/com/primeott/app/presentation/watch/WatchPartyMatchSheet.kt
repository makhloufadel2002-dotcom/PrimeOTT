package com.primeott.app.presentation.watch

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.repository.OttRepository
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LiquidGlassDrawable
import com.primeott.app.presentation.common.LocaleHelper
import com.primeott.app.presentation.friends.FriendEntry
import com.primeott.app.presentation.friends.FriendsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/**
 * WatchPartyMatchSheet v2 — لعبة اختيار فيلم السهرة بملء الشاشة (بدون أي تعارض سحب وبدون كود يدوي!):
 * • نافذة OLED كاملة السلاسة لا تتعارض أبداً مع BottomSheetBehavior
 * • تحميل تلقائي للكتالوج عند الحاجة (لا تتعطل أبداً حتى لو لم يكتمل تحميل اللوبي بعد)
 * • عند فتحها من أيقونة صديق: مزامنة يومية تلقائية بين الصديقين بدون إدخال أي كود، وإرسال دعوة تلقائية للغرفة فور الاختيار!
 */
object WatchPartyMatchSheet {

    @SuppressLint("ClickableViewAccessibility")
    fun show(
        context: Context,
        catalog: List<MediaStreamOption>,
        partnerFriend: FriendEntry? = null,
        onLaunchParty: (MediaStreamOption) -> Unit
    ) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String): String = when (lang) {
            "ar" -> ar
            "fr" -> fr
            else -> en
        }
        fun dp(v: Int): Int = WatchRoomUtils.dp(context, v)
        fun dpF(v: Float): Float = v * context.resources.displayMetrics.density

        val fontBold = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_bold) }.getOrNull()
        val fontReg = runCatching { ResourcesCompat.getFont(context, R.font.product_sans_egular) }.getOrNull()

        val friendDisplayName = partnerFriend?.displayName?.ifBlank { partnerFriend.username }?.substringBefore(" ")
        val todayTag = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val seedInt = if (partnerFriend != null) {
            val myKey = FriendsManager.getCurrentUserKey(context).lowercase(Locale.US)
            val peerKey = partnerFriend.username.lowercase(Locale.US)
            (listOf(myKey, peerKey).sorted().joinToString("_") + "_$todayTag").hashCode()
        } else {
            Random.nextInt(10000, 99999)
        }

        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            background = com.primeott.app.presentation.common.CineMaxGlass.screenBackgroundDrawable(context)
            setPadding(dp(18), dp(42), dp(18), dp(26))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Top Header Bar (Title + Partner Badge + Close Button)
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(context).apply {
            val titleText = if (friendDisplayName != null) {
                tr("سهرة مع $friendDisplayName", "Match avec $friendDisplayName", "Match with $friendDisplayName")
            } else {
                tr("اختر فيلم السهرة", "Match de soirée", "Movie Night Match")
            }
            com.primeott.app.presentation.common.VerifiedBadgeHelper.applyNameWithBadge(
                this,
                titleText,
                partnerFriend?.isVerified == true,
                partnerFriend?.verifiedBadge,
                sizeDp = 18
            )
            setTextColor(com.primeott.app.presentation.common.CineMaxColors.TextPrimary)
            textSize = 20f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
        })
        val tvSubtitle = TextView(context).apply {
            text = if (friendDisplayName != null) {
                tr(
                    "نفس البطاقات متزامنة تلقائياً مع $friendDisplayName بدون كود",
                    "Même sélection synchronisée avec $friendDisplayName • sans code",
                    "Synced deck with $friendDisplayName • no code needed"
                )
            } else {
                tr(
                    "اسحب يميناً للإعجاب أو يساراً للتخطي",
                    "Glissez à droite pour aimer, à gauche pour passer",
                    "Swipe right to like, left to pass"
                )
            }
            setTextColor(com.primeott.app.presentation.common.CineMaxColors.TextMuted)
            textSize = 11.5f
            typeface = fontReg ?: Typeface.DEFAULT
        }
        titleCol.addView(tvSubtitle)

        val btnClose = FrameLayout(context).apply {
            background = com.primeott.app.presentation.common.CineMaxGlass.glassLightDrawable(context, 999f)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            setOnClickListener { dialog.dismiss() }
        }
        btnClose.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_wt_close)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
        })
        AnimUtils.attachPressBounce(btnClose)
        headerRow.addView(titleCol)
        headerRow.addView(btnClose)
        root.addView(headerRow)

        // 2. Main Interactive Swipe Card Stage (Takes remaining screen space cleanly!)
        val stageFrame = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { bottomMargin = dp(18) }
        }
        root.addView(stageFrame)

        // 3. Bottom Action Buttons (Pass | Instant Watch Party | Like)
        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        fun makeCircleAction(sizeDp: Int, fillHex: String, strokeHex: String, iconRes: Int, tintHex: String): FrameLayout {
            val f = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(fillHex))
                    setStroke(dp(1), Color.parseColor(strokeHex))
                }
                layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply {
                    marginStart = dp(14)
                    marginEnd = dp(14)
                }
            }
            f.addView(ImageView(context).apply {
                setImageResource(iconRes)
                setColorFilter(Color.parseColor(tintHex))
                layoutParams = FrameLayout.LayoutParams(dp(sizeDp / 2 - 4), dp(sizeDp / 2 - 4), Gravity.CENTER)
            })
            AnimUtils.attachPressBounce(f)
            DeviceDisplayUtils.attachTvFocusEffect(f, 1.10f, (sizeDp / 2).toFloat(), true)
            return f
        }

        val btnPass = makeCircleAction(56, "#29FF4D57", "#88FF4D57", R.drawable.ic_wt_close, "#FF6B74")
        val btnSuper = makeCircleAction(66, "#E50914", "#88FFFFFF", R.drawable.ic_match_flame, "#FFFFFF")
        val btnLike = makeCircleAction(56, "#2910B981", "#8810B981", R.drawable.ic_heart_filled, "#34D399")
        controlsRow.addView(btnPass)
        controlsRow.addView(btnSuper)
        controlsRow.addView(btnLike)
        root.addView(controlsRow)

        dialog.setContentView(root)
        dialog.show()

        var deck: List<MediaStreamOption> = emptyList()
        var currentIndex = 0
        val likedMovies = mutableListOf<MediaStreamOption>()
        var activeSeed = seedInt

        lateinit var renderCurrentCard: () -> Unit

        fun showWinnerView(winner: MediaStreamOption) {
            stageFrame.removeAllViews()
            controlsRow.visibility = View.GONE

            val winCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#339333EA"), Color.parseColor("#2EE50914"), Color.parseColor("#14121A"))
                ).apply {
                    cornerRadius = dpF(24f)
                    setStroke(dp(1), Color.parseColor("#66FF4B55"))
                }
                setPadding(dp(22), dp(24), dp(22), dp(22))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            winCol.addView(TextView(context).apply {
                text = if (friendDisplayName != null) {
                    tr("تم اختيار فيلم السهرة مع $friendDisplayName!", "C'EST UN MATCH AVEC $friendDisplayName !", "MATCHED WITH $friendDisplayName!")
                } else {
                    tr("تم اختيار فيلم السهرة!", "C'EST UN MATCH !", "IT'S A MATCH!")
                }
                setTextColor(Color.parseColor("#FDE047"))
                textSize = 14f
                letterSpacing = 0.06f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(14))
            })

            var selectedWinner = winner

            val posterWrap = FrameLayout(context).apply {
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(18f))
                    }
                }
                clipToOutline = true
                elevation = dpF(10f)
                layoutParams = LinearLayout.LayoutParams(dp(136), dp(196)).apply { bottomMargin = dp(10) }
            }
            val ivWin = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            posterWrap.addView(ivWin)
            winCol.addView(posterWrap)

            val tvWinTitle = TextView(context).apply {
                setTextColor(Color.WHITE)
                textSize = 18.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }
            winCol.addView(tvWinTitle)

            val tvWinMeta = TextView(context).apply {
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                typeface = fontReg ?: Typeface.DEFAULT
                setPadding(0, dp(3), 0, dp(10))
            }
            winCol.addView(tvWinMeta)

            val miniPickFrames = mutableListOf<Pair<MediaStreamOption, FrameLayout>>()

            fun bindSelectedWinner(choice: MediaStreamOption) {
                selectedWinner = choice
                Glide.with(ivWin).load(choice.posterUrl).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(ivWin)
                tvWinTitle.text = choice.title
                tvWinMeta.text = "★ ${choice.rating.ifBlank { "8.0" }}  •  ${choice.year.ifBlank { "2026" }}"
                miniPickFrames.forEach { (item, frame) ->
                    val isSelected = item.id == choice.id
                    frame.alpha = if (isSelected) 1f else 0.58f
                    frame.scaleX = if (isSelected) 1.06f else 0.96f
                    frame.scaleY = if (isSelected) 1.06f else 0.96f
                    frame.background = GradientDrawable().apply {
                        cornerRadius = dpF(10f)
                        setColor(Color.TRANSPARENT)
                        setStroke(
                            dp(if (isSelected) 2 else 1),
                            if (isSelected) Color.parseColor("#FF2E3B") else Color.parseColor("#33FFFFFF")
                        )
                    }
                }
            }

            if (likedMovies.size > 1) {
                val picksRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(12) }
                }
                likedMovies.distinctBy { it.id }.forEach { pick ->
                    val thumbWrap = FrameLayout(context).apply {
                        setPadding(dp(2), dp(2), dp(2), dp(2))
                        layoutParams = LinearLayout.LayoutParams(dp(44), dp(62)).apply {
                            marginStart = dp(5)
                            marginEnd = dp(5)
                        }
                        setOnClickListener { bindSelectedWinner(pick) }
                    }
                    val thumbImg = ImageView(context).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: Outline) {
                                outline.setRoundRect(0, 0, view.width, view.height, dpF(8f))
                            }
                        }
                        clipToOutline = true
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                    Glide.with(thumbImg).load(pick.posterUrl).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(thumbImg)
                    thumbWrap.addView(thumbImg)
                    AnimUtils.attachPressBounce(thumbWrap)
                    miniPickFrames.add(pick to thumbWrap)
                    picksRow.addView(thumbWrap)
                }
                winCol.addView(picksRow)
            }

            bindSelectedWinner(selectedWinner)

            val btnLaunch = TextView(context).apply {
                text = if (friendDisplayName != null) {
                    tr("افتح الغرفة وادعُ $friendDisplayName الآن", "Lancer et inviter $friendDisplayName", "Launch & Invite $friendDisplayName")
                } else {
                    tr("افتح غرفة Watch Party الآن", "Lancer la Watch Party", "Launch Watch Party Now")
                }
                setTextColor(Color.WHITE)
                textSize = 14.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.wt_bg_btn_crimson)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply {
                    bottomMargin = dp(8)
                }
                setOnClickListener {
                    dialog.dismiss()
                    onLaunchParty(selectedWinner)
                }
            }
            AnimUtils.attachPressBounce(btnLaunch)
            winCol.addView(btnLaunch)

            val btnReplay = TextView(context).apply {
                text = tr("اختيار فيلم آخر", "Rejouer", "Play Again")
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(6), dp(14), dp(6))
                setOnClickListener {
                    activeSeed += 7
                    deck = deck.shuffled(Random(activeSeed))
                    currentIndex = 0
                    likedMovies.clear()
                    controlsRow.visibility = View.VISIBLE
                    renderCurrentCard()
                }
            }
            winCol.addView(btnReplay)
            stageFrame.addView(winCol)
        }

        fun pickFairWinner(picks: List<MediaStreamOption>): MediaStreamOption {
            if (picks.size <= 1) return picks.first()
            // Fair unbiased random choice across ALL liked movies (never hardcoded to .last()!)
            val rng = Random(System.currentTimeMillis() xor (activeSeed.toLong() shl 16) xor picks.size.toLong())
            return picks[rng.nextInt(picks.size)]
        }

        fun advanceCard(liked: Boolean) {
            val current = deck.getOrNull(currentIndex) ?: return
            if (liked) {
                likedMovies.add(current)
                if (likedMovies.size >= 3) {
                    showWinnerView(pickFairWinner(likedMovies))
                    return
                }
            }
            currentIndex++
            if (currentIndex >= deck.size) {
                val best = if (likedMovies.isNotEmpty()) pickFairWinner(likedMovies) else deck.first()
                showWinnerView(best)
            } else {
                renderCurrentCard()
            }
        }

        renderCurrentCard = {
            stageFrame.removeAllViews()
            tvSubtitle.text = tr(
                "بطاقة ${currentIndex + 1} من ${deck.size}  •  الإعجابات: ${likedMovies.size}/3",
                "Carte ${currentIndex + 1}/${deck.size}  •  Aimés : ${likedMovies.size}/3",
                "Card ${currentIndex + 1}/${deck.size}  •  Liked: ${likedMovies.size}/3"
            )

            // Back peek card
            deck.getOrNull(currentIndex + 1)?.let { nextMovie ->
                val backCard = FrameLayout(context).apply {
                    scaleX = 0.94f
                    scaleY = 0.94f
                    translationY = dpF(12f)
                    alpha = 0.50f
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dpF(24f))
                        }
                    }
                    clipToOutline = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                val ivNext = ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                }
                Glide.with(ivNext).load(nextMovie.posterUrl).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(ivNext)
                backCard.addView(ivNext)
                stageFrame.addView(backCard)
            }

            val movie = deck[currentIndex]
            val card = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dpF(24f)
                    setColor(Color.parseColor("#16141C"))
                    setStroke(dp(1), Color.parseColor("#38FFFFFF"))
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(24f))
                    }
                }
                clipToOutline = true
                elevation = dpF(12f)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val ivPoster = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            Glide.with(ivPoster).load(movie.posterUrl).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(ivPoster)
            card.addView(ivPoster)

            card.addView(View(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#44000000"), Color.parseColor("#F008070B"))
                )
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190), Gravity.BOTTOM)
            })

            val stampLike = TextView(context).apply {
                text = "LIKE"
                setTextColor(Color.parseColor("#34D399"))
                textSize = 24f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dpF(10f)
                    setColor(Color.parseColor("#BB062E22"))
                    setStroke(dp(2), Color.parseColor("#34D399"))
                }
                setPadding(dp(16), dp(6), dp(16), dp(6))
                rotation = -14f
                alpha = 0f
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                    topMargin = dp(28)
                    marginStart = dp(22)
                }
            }
            val stampPass = TextView(context).apply {
                text = "PASS"
                setTextColor(Color.parseColor("#FF6B74"))
                textSize = 24f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dpF(10f)
                    setColor(Color.parseColor("#BB3A0810"))
                    setStroke(dp(2), Color.parseColor("#FF4D57"))
                }
                setPadding(dp(16), dp(6), dp(16), dp(6))
                rotation = 14f
                alpha = 0f
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(28)
                    marginEnd = dp(22)
                }
            }
            card.addView(stampLike)
            card.addView(stampPass)

            val infoCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(12), dp(20), dp(20))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
            }
            infoCol.addView(TextView(context).apply {
                text = "★ ${movie.rating.ifBlank { "7.9" }}  •  ${movie.subtitle.ifBlank { movie.year.ifBlank { "Cinema" } }}"
                setTextColor(Color.parseColor("#FDE047"))
                textSize = 12f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            infoCol.addView(TextView(context).apply {
                text = movie.title
                setTextColor(Color.WHITE)
                textSize = 22f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(4), 0, 0)
            })
            card.addView(infoCol)

            // Smooth conflict-free touch drag
            var downX = 0f
            var downY = 0f
            val swipeThreshold = dpF(95f)
            card.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downX
                        val dy = (event.rawY - downY) * 0.25f
                        v.translationX = dx
                        v.translationY = dy
                        v.rotation = (dx / 20f).coerceIn(-20f, 20f)
                        val progress = (abs(dx) / swipeThreshold).coerceIn(0f, 1f)
                        if (dx > 0f) {
                            stampLike.alpha = progress
                            stampPass.alpha = 0f
                        } else {
                            stampPass.alpha = progress
                            stampLike.alpha = 0f
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val dx = event.rawX - downX
                        if (abs(dx) >= swipeThreshold) {
                            val liked = dx > 0f
                            val exitX = if (liked) v.width * 1.35f else -v.width * 1.35f
                            v.animate()
                                .translationX(exitX)
                                .rotation(if (liked) 24f else -24f)
                                .alpha(0f)
                                .setDuration(200L)
                                .withEndAction { advanceCard(liked) }
                                .start()
                        } else {
                            v.animate().translationX(0f).translationY(0f).rotation(0f).setDuration(180L).start()
                            stampLike.animate().alpha(0f).setDuration(150L).start()
                            stampPass.animate().alpha(0f).setDuration(150L).start()
                        }
                        true
                    }
                    else -> false
                }
            }

            stageFrame.addView(card)
        }

        btnPass.setOnClickListener { advanceCard(liked = false) }
        btnLike.setOnClickListener { advanceCard(liked = true) }
        btnSuper.setOnClickListener {
            deck.getOrNull(currentIndex)?.let { showWinnerView(it) }
        }

        val initialPool = catalog.filter { it.posterUrl.isNotBlank() }.distinctBy { it.id }
        if (initialPool.isNotEmpty()) {
            deck = initialPool.shuffled(Random(activeSeed)).take(12)
            controlsRow.visibility = View.VISIBLE
            renderCurrentCard()
        } else {
            // Auto-fetch live trending movies so Match NEVER fails even on cold start!
            stageFrame.addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                addView(ProgressBar(context).apply {
                    indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
                })
                addView(TextView(context).apply {
                    text = tr("جاري تحضير بطاقات السهرة...", "Préparation de la sélection...", "Preparing tonight's movies...")
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 13f
                    typeface = fontReg ?: Typeface.DEFAULT
                    setPadding(0, dp(12), 0, 0)
                })
            })
            CoroutineScope(Dispatchers.Main).launch {
                val home = runCatching { OttRepository.fetchHomeSections() }.getOrNull()
                if (!dialog.isShowing) return@launch
                val fetched = ((home?.trendingToday ?: emptyList()) + (home?.popularMovies ?: emptyList()))
                    .distinctBy { it.id }
                    .filter { it.posterUrl.isNotBlank() }
                    .map { v ->
                        MediaStreamOption(
                            id = v.id,
                            title = v.title,
                            subtitle = v.category.ifBlank { "Cinema" },
                            streamUrl = "",
                            posterUrl = v.posterUrl,
                            rating = v.rating.ifBlank { "7.9" },
                            year = v.year.take(4).ifBlank { "2026" },
                            isMovie = true
                        )
                    }
                if (fetched.isNotEmpty()) {
                    deck = fetched.shuffled(Random(activeSeed)).take(12)
                    controlsRow.visibility = View.VISIBLE
                    renderCurrentCard()
                } else {
                    dialog.dismiss()
                }
            }
        }
    }
}
