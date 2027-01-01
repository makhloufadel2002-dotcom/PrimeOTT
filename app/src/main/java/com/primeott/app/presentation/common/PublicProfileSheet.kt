package com.primeott.app.presentation.common

import android.content.Context
import android.content.Intent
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
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.res.ResourcesCompat
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.primeott.app.R
import com.primeott.app.data.remote.ReyzoV4CloudManager
import com.primeott.app.data.remote.SessionManager
import com.primeott.app.data.remote.TopPickMovie
import com.primeott.app.presentation.auth.AvatarStorageHelper
import com.primeott.app.presentation.detail.ContentDetailActivity
import com.primeott.app.presentation.watch.WatchRoomActivity
import com.primeott.app.presentation.watch.WatchRoomUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * PublicProfileSheet — Cinematic OLED Public Profile Card + Rich Presence ("Now Watching")
 * + Top 3 Favorite Movies showcase & editor (REYZO TV v4.0.0).
 */
object PublicProfileSheet {

    fun show(
        context: Context,
        username: String,
        fallbackDisplayName: String = username,
        onJoinRoom: ((String) -> Unit)? = null
    ) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }
        fun dp(v: Int) = WatchRoomUtils.dp(context, v)
        val d = context.resources.displayMetrics.density
        val lg = LiquidGlassKit
        val isGlass = lg.isGlassMode(context)
        val fontBold = AppFontManager.getBold(context)
        val fontReg = AppFontManager.getRegular(context)

        val (sheet, root) = lg.createGlassBottomSheet(context)

        val contentBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        contentBox.addView(ProgressBar(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                topMargin = dp(32)
                bottomMargin = dp(32)
            }
        })
        root.addView(contentBox)
        sheet.show()

        CoroutineScope(Dispatchers.Main).launch {
            val profile = ReyzoV4CloudManager.fetchPublicProfile(username)
            if (!sheet.isShowing) return@launch
            contentBox.removeAllViews()

            if (profile == null) {
                contentBox.addView(TextView(context).apply {
                    text = tr("تعذّر تحميل ملف @$username", "Impossible de charger @$username", "Could not load @$username")
                    setTextColor(Color.parseColor("#A3AEBF"))
                    textSize = 14f
                    typeface = fontReg
                    setPadding(0, dp(28), 0, dp(28))
                })
                return@launch
            }

            // Top-end floating glass close button aligned over avatar header
            val topBar = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val closeBtn = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.END or Gravity.TOP)
                background = if (isGlass) {
                    com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 99f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.LIQUID, strokeWidthDp = 1f, pillShape = true)
                } else {
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#1AFFFFFF"))
                        setStroke(dp(1), Color.parseColor("#2AFFFFFF"))
                    }
                }
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_wt_close)
                    setColorFilter(Color.parseColor("#E2E8F0"))
                    layoutParams = FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER)
                })
                AnimUtils.attachPressBounce(this)
                setOnClickListener { sheet.dismiss() }
            }

            // 1. Centered Avatar with luminous refractive aura ring
            val auraColor = when {
                profile.isVerified && profile.verifiedBadge == "staff" -> "#E50914"
                profile.isVerified && profile.verifiedBadge == "gold" -> "#F59E0B"
                profile.isVerified -> "#1D9BF0"
                profile.isOnline -> "#10B981"
                else -> "#64748B"
            }
            val avFrame = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(86), dp(86), Gravity.CENTER_HORIZONTAL).apply {
                    topMargin = dp(4)
                    bottomMargin = dp(10)
                }
            }
            avFrame.addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setStroke(dp(2), Color.parseColor(auraColor))
                    setColor(Color.parseColor("#18FFFFFF"))
                }
                layoutParams = FrameLayout.LayoutParams(dp(86), dp(86))
            })
            val tvInit = TextView(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#22252E"))
                }
                setTextColor(Color.WHITE)
                textSize = 26f
                typeface = fontBold
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER)
            }
            val ivPhoto = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                visibility = View.GONE
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
                }
                clipToOutline = true
                layoutParams = FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER)
            }
            AvatarStorageHelper.loadBase64OrRemoteAvatar(
                context = context,
                userKey = profile.username.lowercase(Locale.US),
                avatarBase64 = profile.avatarBase64,
                ivPhoto = ivPhoto,
                tvFallback = tvInit,
                fallbackText = profile.displayName.take(1).uppercase(Locale.getDefault()).ifEmpty { "R" }
            )
            avFrame.addView(tvInit)
            avFrame.addView(ivPhoto)
            topBar.addView(avFrame)
            topBar.addView(closeBtn)
            contentBox.addView(topBar)

            // 2. Name + Verified Badge + Handle + Online Status Pill
            contentBox.addView(TextView(context).apply {
                VerifiedBadgeHelper.applyNameWithBadge(this, profile.displayName, profile.isVerified, profile.verifiedBadge, sizeDp = 20)
                setTextColor(Color.WHITE)
                textSize = 20f
                typeface = fontBold
                gravity = Gravity.CENTER
            })
            val statusRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(6))
            }
            statusRow.addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (profile.isOnline) "#10B981" else "#64748B"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) }
            })
            val onlineLabel = if (profile.isOnline) tr("متصل الآن", "En ligne", "Online") else tr("غير متصل", "Hors ligne", "Offline")
            statusRow.addView(TextView(context).apply {
                text = "@${profile.username}  •  $onlineLabel"
                setTextColor(Color.parseColor(if (profile.isOnline) "#34D399" else "#9AA4B5"))
                textSize = 12.5f
                typeface = fontReg
            })
            contentBox.addView(statusRow)
            if (profile.isVerified) {
                contentBox.addView(VerifiedBadgeHelper.createVerifiedPillView(context, profile.verifiedBadge))
            }

            // 3. Frosted Liquid Glass Stats Strip (Movies | Hours | Predictions | Friends)
            val statsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                background = if (isGlass) {
                    com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 20f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.FROSTED, strokeWidthDp = 1f)
                } else {
                    GradientDrawable().apply {
                        cornerRadius = dp(18).toFloat()
                        setColor(Color.parseColor("#14FFFFFF"))
                        setStroke(dp(1), Color.parseColor("#1FFFFFFF"))
                    }
                }
                setPadding(dp(8), dp(14), dp(8), dp(14))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(14)
                    bottomMargin = dp(14)
                }
            }
            fun addStat(value: String, label: String, showDivider: Boolean) {
                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(context).apply {
                    text = value
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    typeface = fontBold
                })
                col.addView(TextView(context).apply {
                    text = label
                    setTextColor(Color.parseColor("#9AA4B5"))
                    textSize = 10.5f
                    typeface = fontReg
                    setPadding(0, dp(2), 0, 0)
                })
                statsRow.addView(col)
                if (showDivider) {
                    statsRow.addView(View(context).apply {
                        setBackgroundColor(Color.parseColor("#1AFFFFFF"))
                        layoutParams = LinearLayout.LayoutParams(1, dp(26)).apply { gravity = Gravity.CENTER_VERTICAL }
                    })
                }
            }
            addStat("${profile.moviesWatched}", tr("مشاهدة", "Vus", "Watched"), true)
            addStat("${profile.hoursWatched}h", tr("ساعات", "Heures", "Hours"), true)
            addStat("${profile.predictionPoints}", tr("توقعات", "Pronos", "Predict"), true)
            addStat("${profile.friendsCount}", tr("أصدقاء", "Amis", "Friends"), false)
            contentBox.addView(statsRow)

            // 4. Rich Presence "Now Watching" Card (Zero Emojis — crisp vector icon + tinted glass)
            val activeRoomCode = profile.activeRoomCode.ifBlank { profile.nowWatching?.roomCode.orEmpty() }
            val nwTitle = profile.activeRoomTitle.ifBlank { profile.nowWatching?.title.orEmpty() }
            if (nwTitle.isNotBlank()) {
                val nwCard = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    background = if (isGlass) {
                        com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 18f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.TINTED, tintColor = Color.parseColor("#3B141A"), strokeWidthDp = 1.1f)
                    } else {
                        GradientDrawable(
                            GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(Color.parseColor("#24E50914"), Color.parseColor("#181A22"))
                        ).apply {
                            cornerRadius = dp(16).toFloat()
                            setStroke(dp(1), Color.parseColor("#4CE50914"))
                        }
                    }
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(14)
                    }
                }
                nwCard.addView(FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) }
                    background = com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 11f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.TINTED, tintColor = Color.parseColor("#E50914"), strokeWidthDp = 0.9f)
                    addView(ImageView(context).apply {
                        setImageResource(if (activeRoomCode.isNotBlank()) R.drawable.ic_wt_tv else R.drawable.ic_wt_movie)
                        setColorFilter(Color.WHITE)
                        layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER)
                    })
                })
                val nwCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
                }
                nwCol.addView(TextView(context).apply {
                    text = if (activeRoomCode.isNotBlank()) {
                        tr("في غرفة مشاهدة الآن", "En salle Watch Together", "In a Watch Room Now")
                    } else {
                        tr("يشاهد الآن على Reyzo TV", "Regarde sur Reyzo TV", "Watching Now on Reyzo TV")
                    }
                    setTextColor(Color.parseColor("#FF858D"))
                    textSize = 11f
                    typeface = fontBold
                })
                nwCol.addView(TextView(context).apply {
                    text = nwTitle
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    typeface = fontBold
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                nwCard.addView(nwCol)

                if (activeRoomCode.isNotBlank()) {
                    val btnJoin = lg.makeGlassButton(
                        context = context,
                        label = tr("انضم", "Rejoindre", "Join"),
                        tinted = true,
                        tintHex = "#E50914",
                        iconRes = R.drawable.ic_wt_play,
                        heightDp = 36
                    ) {
                        sheet.dismiss()
                        if (onJoinRoom != null) onJoinRoom(activeRoomCode)
                        else context.startActivity(Intent(context, WatchRoomActivity::class.java).apply {
                            putExtra(WatchRoomActivity.EXTRA_ROOM_CODE, activeRoomCode)
                        })
                    }
                    btnJoin.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
                    nwCard.addView(btnJoin)
                }
                contentBox.addView(nwCard)
            }

            // 5. Top 3 Favorite Movies Showcase (Vector Star Icon — ZERO emoji!)
            if (profile.topPicks.isNotEmpty()) {
                val topHeader = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(10)
                    }
                }
                topHeader.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_star_gold)
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(7) }
                })
                topHeader.addView(TextView(context).apply {
                    text = tr("أفضل اختياراته السينمائية", "Son Top 3 Cinéma", "Top 3 Favorite Picks")
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                    typeface = fontBold
                })
                contentBox.addView(topHeader)

                val picksRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                profile.topPicks.take(3).forEachIndexed { idx, pick ->
                    val itemCol = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (idx < 2) marginEnd = dp(8)
                        }
                        AnimUtils.attachPressBounce(this)
                        setOnClickListener {
                            sheet.dismiss()
                            val vodItem = com.primeott.app.domain.model.VodItem(
                                id = pick.id,
                                title = pick.title,
                                category = if (pick.isSeries) "Series" else "Movies",
                                rating = pick.rating.ifBlank { "7.5" },
                                year = "",
                                posterUrl = pick.poster,
                                streamUrls = emptyList(),
                                isSeries = pick.isSeries,
                                description = "",
                                backdropUrl = pick.poster
                            )
                            val detailIntent = Intent(context, ContentDetailActivity::class.java).apply {
                                putExtra(ContentDetailActivity.EXTRA_VOD, vodItem)
                                putExtra("VOD_ID", pick.id)
                                putExtra("VOD_TITLE", pick.title)
                                putExtra("VOD_POSTER", pick.poster)
                                putExtra("VOD_IS_SERIES", pick.isSeries)
                                if (context !is android.app.Activity) {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            }
                            runCatching { context.startActivity(detailIntent) }
                        }
                    }
                    val iv = ImageView(context).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
                        }
                        clipToOutline = true
                        setBackgroundColor(Color.parseColor("#20222A"))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(136))
                    }
                    if (pick.poster.startsWith("http")) {
                        Glide.with(context).load(pick.poster).centerCrop().into(iv)
                    }
                    itemCol.addView(iv)
                    itemCol.addView(TextView(context).apply {
                        text = pick.title
                        setTextColor(Color.parseColor("#E2E8F0"))
                        textSize = 11f
                        typeface = fontBold
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        gravity = Gravity.CENTER
                        setPadding(dp(2), dp(6), dp(2), 0)
                    })
                    picksRow.addView(itemCol)
                }
                contentBox.addView(picksRow)
            }
        }
    }

    /**
     * Lets the signed-in user choose up to 3 favorite movies from their Favorites / Watch History
     * to showcase on their public REYZO profile card — 100% Liquid Glass!
     */
    fun showTopPicksEditor(context: Context) {
        val lang = SessionManager.getLanguage(context)
        fun tr(ar: String, fr: String, en: String) = when (lang) { "ar" -> ar; "fr" -> fr; else -> en }
        fun dp(v: Int) = WatchRoomUtils.dp(context, v)
        val d = context.resources.displayMetrics.density
        val lg = LiquidGlassKit
        val isGlass = lg.isGlassMode(context)
        val fontBold = AppFontManager.getBold(context)

        val candidates = ArrayList<TopPickMovie>()
        val seen = HashSet<String>()
        SessionManager.getFavoriteVodList(context).forEach { v ->
            if (seen.add(v.id)) candidates.add(TopPickMovie(v.id, v.title, v.posterUrl, v.isSeries, v.rating))
        }
        SessionManager.getWatchHistoryList(context).forEach { h ->
            if (seen.add(h.id)) candidates.add(TopPickMovie(h.id, h.title, h.posterUrl, h.isSeries, h.rating))
        }
        if (candidates.isEmpty()) {
            Toast.makeText(
                context,
                tr("أضف أفلاماً إلى المفضلة أولاً لتعرض أفضل 3 منها في ملفك الشخصي", "Ajoutez d'abord des films en favoris pour choisir votre Top 3", "Add movies to Favorites first to pick your Top 3"),
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val selected = LinkedHashSet<String>()
        val (sheet, root) = lg.createGlassBottomSheet(context)
        root.addView(
            lg.makeSheetHeader(
                context = context,
                title = tr("اختر أفضل 3 أفلام لملفك العام", "Choisis ton Top 3 Cinéma", "Choose Your Top 3 Picks"),
                subtitle = tr("تظهر اختياراتك في بطاقة ملفك الشخصي للأصدقاء", "Affiché sur ta carte profil publique", "Showcased on your public profile card"),
                iconRes = R.drawable.ic_star_gold,
                accentHex = "#F59E0B",
                onClose = { sheet.dismiss() }
            )
        )

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(330))
        }
        val listCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val rowViews = HashMap<String, LinearLayout>()

        fun refreshRowStates() {
            rowViews.forEach { (id, row) ->
                val isSel = selected.contains(id)
                row.background = when {
                    isGlass && isSel -> com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 16f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.TINTED, tintColor = Color.parseColor("#3B141A"), strokeWidthDp = 1.2f)
                    isGlass -> com.primeott.app.presentation.common.LiquidGlassKit.GlassSurfaceDrawable(d, 16f, com.primeott.app.presentation.common.LiquidGlassKit.Surface.FROSTED, strokeWidthDp = 0.95f)
                    else -> GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.parseColor(if (isSel) "#28E50914" else "#12FFFFFF"))
                        setStroke(dp(1), Color.parseColor(if (isSel) "#E50914" else "#1EFFFFFF"))
                    }
                }
            }
        }

        candidates.take(25).forEach { item ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
                AnimUtils.attachPressBounce(this)
                setOnClickListener {
                    if (selected.contains(item.id)) {
                        selected.remove(item.id)
                    } else if (selected.size < 3) {
                        selected.add(item.id)
                    } else {
                        Toast.makeText(context, tr("الحد الأقصى 3 أفلام", "Maximum 3 titres", "Max 3 picks"), Toast.LENGTH_SHORT).show()
                    }
                    refreshRowStates()
                }
            }
            val iv = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(8).toFloat()) }
                }
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(52)).apply { marginEnd = dp(12) }
            }
            if (item.poster.startsWith("http")) Glide.with(context).load(item.poster).centerCrop().into(iv)
            row.addView(iv)
            row.addView(TextView(context).apply {
                text = item.title
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = fontBold
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            rowViews[item.id] = row
            listCol.addView(row)
        }
        refreshRowStates()
        scroll.addView(listCol)
        root.addView(scroll)

        root.addView(
            lg.makeGlassButton(
                context = context,
                label = tr("حفظ في ملفي العام", "Enregistrer mon Top 3", "Save to Public Profile"),
                tinted = true,
                tintHex = "#E50914"
            ) {
                val chosen = candidates.filter { selected.contains(it.id) }.take(3)
                ReyzoV4CloudManager.syncProfileShowcaseAsync(context, topPicks = chosen)
                sheet.dismiss()
                Toast.makeText(context, tr("تم تحديث ملفك السينمائي العام", "Top 3 enregistré sur ton profil", "Public profile Top 3 updated"), Toast.LENGTH_SHORT).show()
            }.apply {
                (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
            }
        )
        sheet.show()
    }
}
