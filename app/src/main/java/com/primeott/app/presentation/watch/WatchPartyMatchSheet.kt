package com.primeott.app.presentation.watch

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.presentation.common.AnimUtils
import com.primeott.app.presentation.common.DeviceDisplayUtils
import com.primeott.app.presentation.common.LocaleHelper
import kotlin.math.abs
import kotlin.random.Random

/**
 * WatchPartyMatchSheet — لعبة اختيار فيلم السهرة التفاعلية (Swipe Match):
 * • بطاقات أفلام قابلة للسحب يميناً (إعجاب) ويساراً (تخطي) مع إمالة واقعية وختم LIKE / PASS
 * • رمز جلسة ثنائي (4 أرقام) يسمح لصديقين بسحب نفس ترتيب الأفلام بالضبط لاختيار فيلم السهرة معاً
 * • زر Match فوري لإطلاق غرفة Watch Together مباشرة بالفيلم الفائز
 */
object WatchPartyMatchSheet {

    @SuppressLint("ClickableViewAccessibility")
    fun show(
        context: Context,
        catalog: List<MediaStreamOption>,
        onLaunchParty: (MediaStreamOption) -> Unit
    ) {
        val movies = catalog.filter { it.posterUrl.isNotBlank() }.distinctBy { it.id }
        if (movies.isEmpty()) {
            val lang = SessionManager.getLanguage(context)
            val msg = when (lang) {
                "fr" -> "Chargement du catalogue en cours..."
                "en" -> "Loading movie catalog..."
                else -> "جاري تحميل قائمة الأفلام..."
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return
        }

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

        var sessionCode = Random.nextInt(1000, 9999)
        var deck = movies.shuffled(Random(sessionCode)).take(12)
        var currentIndex = 0
        val likedMovies = mutableListOf<MediaStreamOption>()

        val sheet = BottomSheetDialog(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LocaleHelper.layoutDirection(context)
            setBackgroundResource(R.drawable.wt_bg_sheet)
            setPadding(dp(20), dp(12), dp(20), dp(24))
            minimumWidth = context.resources.displayMetrics.widthPixels
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Handle Pill
        root.addView(View(context).apply {
            setBackgroundResource(R.drawable.wt_bg_chat_system)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
        })

        // Header Row: Title + Duo Code Pill
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(context).apply {
            text = tr("اختر فيلم السهرة", "Match de soirée", "Movie Night Match")
            setTextColor(Color.WHITE)
            textSize = 18.5f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
        })
        val tvSubtitle = TextView(context).apply {
            text = tr(
                "اسحب يميناً للإعجاب أو يساراً للتخطي",
                "Glissez à droite pour aimer, à gauche pour passer",
                "Swipe right to like, left to skip"
            )
            setTextColor(Color.parseColor("#8D99AE"))
            textSize = 11.5f
            typeface = fontReg ?: Typeface.DEFAULT
        }
        titleCol.addView(tvSubtitle)

        val tvCodePill = TextView(context).apply {
            text = "#$sessionCode"
            setTextColor(Color.parseColor("#F3E8FF"))
            textSize = 11.5f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#2A9333EA"))
                setStroke(dp(1), Color.parseColor("#66C084FC"))
            }
            setPadding(dp(11), dp(6), dp(11), dp(6))
        }
        AnimUtils.attachPressBounce(tvCodePill)
        headerRow.addView(titleCol)
        headerRow.addView(tvCodePill)
        root.addView(headerRow)

        // Duo Sync Mini Bar (tap to copy code or enter friend's code for identical deck!)
        val duoBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dpF(12f)
                setColor(Color.parseColor("#14FFFFFF"))
                setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
            }
            setPadding(dp(10), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val etFriendCode = EditText(context).apply {
            hint = tr("أدخل كود صديقك لمزامنة نفس البطاقات...", "Code d'un ami pour le même deck...", "Friend's code to sync deck...")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#7C889B"))
            textSize = 11.5f
            typeface = fontReg ?: Typeface.DEFAULT
            background = null
            inputType = InputType.TYPE_CLASS_NUMBER
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnSyncDeck = TextView(context).apply {
            text = tr("مزامنة", "Sync", "Sync")
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = fontBold ?: Typeface.DEFAULT_BOLD
            setBackgroundResource(R.drawable.wt_bg_btn_crimson)
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        AnimUtils.attachPressBounce(btnSyncDeck)
        duoBar.addView(etFriendCode)
        duoBar.addView(btnSyncDeck)
        root.addView(duoBar)

        // Card Stage Container
        val stageFrame = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(360)
            ).apply { bottomMargin = dp(14) }
        }
        root.addView(stageFrame)

        // Action Controls Row (Pass | Super Match | Like)
        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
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
                    marginStart = dp(12)
                    marginEnd = dp(12)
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

        val btnPass = makeCircleAction(54, "#24FF4D57", "#66FF4D57", R.drawable.ic_wt_close, "#FF6B74")
        val btnSuper = makeCircleAction(62, "#E50914", "#66FFFFFF", R.drawable.ic_match_flame, "#FFFFFF")
        val btnLike = makeCircleAction(54, "#2410B981", "#6610B981", R.drawable.ic_heart_filled, "#34D399")

        controlsRow.addView(btnPass)
        controlsRow.addView(btnSuper)
        controlsRow.addView(btnLike)
        root.addView(controlsRow)

        lateinit var renderCurrentCard: () -> Unit

        fun showWinnerView(winner: MediaStreamOption) {
            stageFrame.removeAllViews()
            controlsRow.visibility = View.GONE

            val winCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#2A9333EA"), Color.parseColor("#26E50914"), Color.parseColor("#16141B"))
                ).apply {
                    cornerRadius = dpF(22f)
                    setStroke(dp(1), Color.parseColor("#55FF4B55"))
                }
                setPadding(dp(18), dp(18), dp(18), dp(18))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            winCol.addView(TextView(context).apply {
                text = tr("تم اختيار فيلم السهرة!", "C'EST UN MATCH !", "IT'S A MATCH!")
                setTextColor(Color.parseColor("#FDE047"))
                textSize = 13.5f
                letterSpacing = 0.08f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                setPadding(0, 0, 0, dp(10))
            })

            val posterWrap = FrameLayout(context).apply {
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(16f))
                    }
                }
                clipToOutline = true
                elevation = dpF(8f)
                layoutParams = LinearLayout.LayoutParams(dp(118), dp(168)).apply { bottomMargin = dp(10) }
            }
            val ivWin = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            Glide.with(ivWin).load(winner.posterUrl).diskCacheStrategy(DiskCacheStrategy.ALL).centerCrop().into(ivWin)
            posterWrap.addView(ivWin)
            winCol.addView(posterWrap)

            winCol.addView(TextView(context).apply {
                text = winner.title
                setTextColor(Color.WHITE)
                textSize = 17f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            })

            winCol.addView(TextView(context).apply {
                text = "★ ${winner.rating.ifBlank { "8.0" }}  •  #${sessionCode}"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 11.5f
                typeface = fontReg ?: Typeface.DEFAULT
                setPadding(0, dp(3), 0, dp(14))
            })

            val btnLaunch = TextView(context).apply {
                text = tr("افتح غرفة Watch Party الآن", "Lancer la Watch Party", "Launch Watch Party Now")
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.wt_bg_btn_crimson)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply {
                    bottomMargin = dp(8)
                }
                setOnClickListener {
                    sheet.dismiss()
                    onLaunchParty(winner)
                }
            }
            AnimUtils.attachPressBounce(btnLaunch)
            winCol.addView(btnLaunch)

            val btnReplay = TextView(context).apply {
                text = tr("جولة جديدة", "Rejouer", "Play Again")
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(6), dp(12), dp(6))
                setOnClickListener {
                    sessionCode = Random.nextInt(1000, 9999)
                    tvCodePill.text = "#$sessionCode"
                    deck = movies.shuffled(Random(sessionCode)).take(12)
                    currentIndex = 0
                    likedMovies.clear()
                    controlsRow.visibility = View.VISIBLE
                    renderCurrentCard()
                }
            }
            winCol.addView(btnReplay)
            stageFrame.addView(winCol)
        }

        fun advanceCard(liked: Boolean) {
            val current = deck.getOrNull(currentIndex) ?: return
            if (liked) {
                likedMovies.add(current)
                if (likedMovies.size >= 3) {
                    showWinnerView(likedMovies.last())
                    return
                }
            }
            currentIndex++
            if (currentIndex >= deck.size) {
                val best = likedMovies.lastOrNull() ?: deck.first()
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

            // Peek card behind top card for depth
            deck.getOrNull(currentIndex + 1)?.let { nextMovie ->
                val backCard = FrameLayout(context).apply {
                    scaleX = 0.94f
                    scaleY = 0.94f
                    translationY = dpF(10f)
                    alpha = 0.55f
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dpF(22f))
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
                    cornerRadius = dpF(22f)
                    setColor(Color.parseColor("#16141C"))
                    setStroke(dp(1), Color.parseColor("#33FFFFFF"))
                }
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dpF(22f))
                    }
                }
                clipToOutline = true
                elevation = dpF(10f)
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

            // Bottom gradient scrim
            card.addView(View(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#44000000"), Color.parseColor("#EE08070B"))
                )
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(160), Gravity.BOTTOM)
            })

            // LIKE & PASS swipe stamps
            val stampLike = TextView(context).apply {
                text = "LIKE"
                setTextColor(Color.parseColor("#34D399"))
                textSize = 22f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dpF(10f)
                    setColor(Color.parseColor("#AA062E22"))
                    setStroke(dp(2), Color.parseColor("#34D399"))
                }
                setPadding(dp(14), dp(5), dp(14), dp(5))
                rotation = -14f
                alpha = 0f
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
                    topMargin = dp(24)
                    marginStart = dp(20)
                }
            }
            val stampPass = TextView(context).apply {
                text = "PASS"
                setTextColor(Color.parseColor("#FF6B74"))
                textSize = 22f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply {
                    cornerRadius = dpF(10f)
                    setColor(Color.parseColor("#AA3A0810"))
                    setStroke(dp(2), Color.parseColor("#FF4D57"))
                }
                setPadding(dp(14), dp(5), dp(14), dp(5))
                rotation = 14f
                alpha = 0f
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(24)
                    marginEnd = dp(20)
                }
            }
            card.addView(stampLike)
            card.addView(stampPass)

            // Bottom Title + Rating
            val infoCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(10), dp(18), dp(16))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
            }
            infoCol.addView(TextView(context).apply {
                text = "★ ${movie.rating.ifBlank { "7.9" }}  •  ${movie.subtitle.ifBlank { movie.year.ifBlank { "Cinema" } }}"
                setTextColor(Color.parseColor("#FDE047"))
                textSize = 11.5f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
            })
            infoCol.addView(TextView(context).apply {
                text = movie.title
                setTextColor(Color.WHITE)
                textSize = 20f
                typeface = fontBold ?: Typeface.DEFAULT_BOLD
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(3), 0, 0)
            })
            card.addView(infoCol)

            // Touch-drag swipe gesture
            var downX = 0f
            var downY = 0f
            val swipeThreshold = dpF(95f)
            card.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downX
                        val dy = (event.rawY - downY) * 0.25f
                        v.translationX = dx
                        v.translationY = dy
                        v.rotation = (dx / 22f).coerceIn(-18f, 18f)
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
                            val exitX = if (liked) v.width * 1.3f else -v.width * 1.3f
                            v.animate()
                                .translationX(exitX)
                                .rotation(if (liked) 22f else -22f)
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

        tvCodePill.setOnClickListener {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText("ReyzoMatchCode", "$sessionCode"))
            Toast.makeText(
                context,
                tr("تم نسخ كود الجلسة #$sessionCode — شاركه مع صديقك!", "Code #$sessionCode copié — partagez-le avec votre ami !", "Session code #$sessionCode copied!"),
                Toast.LENGTH_SHORT
            ).show()
        }

        btnSyncDeck.setOnClickListener {
            val entered = etFriendCode.text.toString().trim().toIntOrNull()
            if (entered == null || entered !in 1000..9999) {
                Toast.makeText(
                    context,
                    tr("أدخل رمزاً من 4 أرقام", "Entrez un code à 4 chiffres", "Enter a 4-digit code"),
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            sessionCode = entered
            tvCodePill.text = "#$sessionCode"
            deck = movies.shuffled(Random(sessionCode)).take(12)
            currentIndex = 0
            likedMovies.clear()
            controlsRow.visibility = View.VISIBLE
            etFriendCode.text.clear()
            renderCurrentCard()
            Toast.makeText(
                context,
                tr("تمت المزامنة! أنتما الآن على نفس بطاقات #$sessionCode", "Synchronisé sur le deck #$sessionCode !", "Synced to deck #$sessionCode!"),
                Toast.LENGTH_SHORT
            ).show()
        }

        btnPass.setOnClickListener { advanceCard(liked = false) }
        btnLike.setOnClickListener { advanceCard(liked = true) }
        btnSuper.setOnClickListener {
            deck.getOrNull(currentIndex)?.let { showWinnerView(it) }
        }

        renderCurrentCard()

        sheet.setContentView(root)
        sheet.setOnShowListener {
            val bs = sheet.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
            if (bs != null) {
                bs.setBackgroundColor(Color.TRANSPARENT)
                BottomSheetBehavior.from(bs).apply {
                    skipCollapsed = true
                    state = BottomSheetBehavior.STATE_EXPANDED
                }
            }
        }
        sheet.show()
    }
}
